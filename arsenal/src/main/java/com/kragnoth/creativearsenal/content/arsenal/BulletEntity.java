package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What leaves a barrel, by {@link GunStats.Shot}:
 * <ul>
 * <li>BALL: a fast round, swept hit test each tick (it can't tunnel through a mob), slight drop, short life.</li>
 * <li>FLAME: a short-lived tongue of burning fuel; sets what it hits alight; drawn as flame particles.</li>
 * <li>FLARE: slow, bright, arcing; ignites what it hits.</li>
 * <li>GRENADE: lobbed; bursts on impact (blocks only break if the server config allows).</li>
 * <li>PIERCE: a heavy round that passes through up to three mobs.</li>
 * <li>HARPOON: pulls the mob it hits to the shooter, or the shooter to the block it hits.</li>
 * <li>ROCKET: straight and fast with a smoke trail; a large burst.</li>
 * <li>NAPALM: burning gel; everything within two blocks of the hit catches fire.</li>
 * <li>GAS: a slow puff that leaves a cloud of blinding, weakening smoke where it lands.</li>
 * </ul>
 * Rounds ignore hurt-cooldown frames, so flame and automatic fire all land; pellets of one shot land as one hit ({@link Blast}). Not saved with the chunk.
 */
public class BulletEntity extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<Byte> SHOT = SynchedEntityData.defineId(BulletEntity.class, EntityDataSerializers.BYTE);
    private float damage = 5.0F;
    private final List<MobEffectInstance> hitEffects = new ArrayList<>();
    private final Set<Integer> pierced = new HashSet<>();
    private float lifesteal, cullBelow, chainRange, chainFalloff, lingerRadius;   // relic traits (GunStats), server only
    private int chainJumps, lingerTicks;
    private Object volley;      // shared by the pellets of one trigger pull (Blast); null: this round lands alone
    private Vec3 sweepFrom;     // the shooter's eye, until the first tick

    public BulletEntity(EntityType<? extends BulletEntity> type, Level level) {
        super(type, level);
    }

    public BulletEntity(Level level, LivingEntity shooter, float damage, GunStats.Shot shot) {
        this(ModArsenal.BULLET.get(), level);
        setOwner(shooter);
        this.damage = damage;
        entityData.set(SHOT, (byte) shot.ordinal());
    }

    public float damage() {
        return damage;
    }

    public void addHitEffect(MobEffectInstance effect) {
        hitEffects.add(effect);
    }

    /** Carry the firing gun's relic traits (lifesteal, cull, chain arc, lingering cloud). */
    public void setRelicTraits(GunStats s) {
        lifesteal = s.lifesteal;
        cullBelow = s.cullBelow;
        chainJumps = s.chainJumps;
        chainRange = s.chainRange;
        chainFalloff = s.chainFalloff;
        lingerRadius = s.lingerRadius;
        lingerTicks = s.lingerTicks;
    }

    void setVolley(Object volley) {
        this.volley = volley;
    }

    /** The round starts a little in front of the eye; what stands between the two, or around either, is hit as well. */
    void sweepFrom(Vec3 eye) {
        sweepFrom = eye;
    }

    public GunStats.Shot shot() {
        return GunStats.Shot.values()[entityData.get(SHOT)];
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SHOT, (byte) 0);
    }

    private int life() {
        return switch (shot()) {
            case BALL, PIERCE -> 60;
            case FLAME, NAPALM -> 14;
            case GAS -> 20;
            case FLARE, GRENADE, HARPOON, ROCKET -> 100;
        };
    }

    private double gravity() {
        return gravityOf(shot());
    }

    /** Downward pull per tick for a kind of round (armed mobs aim above far targets by it). */
    public static double gravityOf(GunStats.Shot shot) {
        return switch (shot) {
            case BALL, PIERCE -> 0.012;
            case FLAME -> -0.004;   // hot: drifts up
            case NAPALM -> 0.02;    // gel: arcs down
            case GAS -> -0.002;
            case FLARE, HARPOON -> 0.025;
            case GRENADE -> 0.05;
            case ROCKET -> 0.003;
        };
    }

    @Override
    public void tick() {
        super.tick();
        HitResult hit = pointBlank();
        if (hit == null) {
            hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        }
        while (hit.getType() != HitResult.Type.MISS) {
            onHit(hit);
            if (isRemoved()) {
                traceEnd(hit.getLocation());   // the trace stops exactly at what it hit
                return;
            }
            // A heavy round flies 11 blocks a tick, so what stands behind the mob it went through is in this same step.
            // Server only: the client keeps no list of pierced mobs and would find the same one again.
            if (shot() != GunStats.Shot.PIERCE || level().isClientSide()) {
                break;
            }
            hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        }
        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        double drag = switch (shot()) {
            case FLAME, NAPALM -> 0.9;
            case GAS -> 0.85;
            default -> 0.99;
        };
        setDeltaMovement(v.scale(drag).add(0, -gravity(), 0));
        updateRotation();
        if (level().isClientSide()) {
            trail();
        }
        if (tickCount > life()) {
            if (!level().isClientSide()) {
                switch (shot()) {
                    case GRENADE -> burst(2.5F);
                    case ROCKET -> burst(3.5F);
                    case GAS -> gas();
                    default -> {}
                }
                traceEnd(position());
            }
            discard();
        }
    }

    /**
     * The mob pressed against the muzzle, or null. The sweep along the flight only finds boxes it enters, and this
     * mob's box already contains the start.
     */
    private HitResult pointBlank() {
        Vec3 eye = sweepFrom;
        sweepFrom = null;
        if (eye == null || level().clip(new ClipContext(eye, position(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
            return null;
        }
        EntityHitResult nearest = null;
        double distance = Double.MAX_VALUE;
        for (Entity e : level().getEntities(this, new AABB(eye, position()), this::canHitEntity)) {
            if (e == getOwner()) {
                continue;
            }
            boolean around = e.getBoundingBox().contains(eye);
            if (around && (e.getX() - eye.x) * getDeltaMovement().x + (e.getZ() - eye.z) * getDeltaMovement().z <= 0) {
                continue;       // the shot goes away from it: a friend in the same spot, a mob at the shooter's back
            }
            Vec3 at = around ? eye : e.getBoundingBox().clip(eye, position()).orElse(position());
            if (at.distanceToSqr(eye) < distance) {
                distance = at.distanceToSqr(eye);
                nearest = new EntityHitResult(e, at);
            }
        }
        return nearest;
    }

    /** Balls and heavy rounds are drawn by the client's tracer (ArsenalNetwork.Shot); tell it where this one stopped. */
    private void traceEnd(Vec3 at) {
        if (level() instanceof ServerLevel sl && (shot() == GunStats.Shot.BALL || shot() == GunStats.Shot.PIERCE)) {
            TracerNet.ended(sl, getId(), at);
        }
    }

    private void trail() {
        switch (shot()) {
            case FLAME -> {
                for (int i = 0; i < 2; i++) {
                    level().addParticle(ParticleTypes.FLAME, getRandomX(0.3), getRandomY(), getRandomZ(0.3), 0, 0.01, 0);
                }
                if (random.nextInt(3) == 0) {
                    level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0.02, 0);
                }
            }
            case FLARE -> {
                level().addParticle(ParticleTypes.FIREWORK, getX(), getY(), getZ(), 0, 0, 0);
                level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            }
            case GRENADE -> level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            case ROCKET -> {
                level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 0, 0.01, 0);
                level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            }
            case NAPALM -> {
                level().addParticle(ParticleTypes.FLAME, getRandomX(0.3), getRandomY(), getRandomZ(0.3), 0, 0, 0);
                if (random.nextInt(2) == 0) {
                    level().addParticle(ParticleTypes.LAVA, getX(), getY(), getZ(), 0, 0, 0);
                }
            }
            case GAS -> {
                for (int i = 0; i < 2; i++) {
                    level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getRandomX(0.5), getRandomY(), getRandomZ(0.5), 0, 0.005, 0);
                }
            }
            case HARPOON -> level().addParticle(ParticleTypes.CRIT, getX(), getY(), getZ(), 0, 0, 0);
            default -> {}
        }
    }

    private DamageSource source() {
        return new DamageSource(level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(ModArsenal.BULLET_DAMAGE), this, getOwner());
    }

    /**
     * The damage for hitting this target. Endermen dodge projectiles by teleporting (vanilla, from the
     * minecraft:is_projectile tag). Slow, visible ones (rockets, grenades, harpoons, flares, flame) still are; a fast
     * round (ball, shot, cartridges, heavy rounds) only is with chance ArsenalConfig endermanDodge, otherwise it
     * lands as bullet_unseen, which is the same damage without the projectile tag.
     */
    public DamageSource source(Entity target) {
        boolean fast = shot() == GunStats.Shot.BALL || shot() == GunStats.Shot.PIERCE;
        if (fast && target instanceof net.minecraft.world.entity.monster.EnderMan && random.nextFloat() >= ArsenalConfig.endermanDodge()) {
            return new DamageSource(level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                    .getOrThrow(ModArsenal.BULLET_UNSEEN_DAMAGE), this, getOwner());
        }
        return source();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        Entity target = result.getEntity();
        if (shot() == GunStats.Shot.GAS) {
            gas();
            discard();
            return;
        }
        if (volley != null) {
            Blast.add(volley, target, this);
        } else {
            strike(sl, target, 1);
        }
        switch (shot()) {
            case FLAME -> target.igniteForSeconds(4.0F);
            case FLARE -> target.igniteForSeconds(6.0F);
            case GRENADE -> burst(2.5F);
            case ROCKET -> burst(3.5F);
            case NAPALM -> splash(result.getLocation());
            case HARPOON -> {
                Entity owner = getOwner();
                if (owner != null) {   // reel the mob in
                    var pull = owner.position().subtract(target.position()).normalize().scale(1.7).add(0, 0.4, 0);
                    target.setDeltaMovement(pull);
                    target.hurtMarked = true;
                }
            }
            case PIERCE -> {
                pierced.add(target.getId());
                if (pierced.size() < 3) {
                    return;            // keeps flying
                }
            }
            default -> {}
        }
        discard();
    }

    /** The hit itself, with the damage of this many pellets. */
    void strike(ServerLevel sl, Entity target, int pellets) {
        damage *= pellets;
        getPersistentData().putInt(Blast.PELLETS, pellets);
        target.invulnerableTime = 0;
        float before = target instanceof LivingEntity l0 ? l0.getHealth() : 0.0F;
        target.hurtServer(sl, source(target), damage);
        if (target instanceof LivingEntity living) {
            hitEffects.forEach(e -> living.addEffect(new MobEffectInstance(e)));
            relicHit(living, Math.max(0.0F, before - living.getHealth()));
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        Vec3 p = result.getLocation();
        switch (shot()) {
            case BALL -> {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(result.getBlockPos())), p.x, p.y, p.z, 6, 0.05, 0.05, 0.05, 0.1);
                sl.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 2, 0.02, 0.02, 0.02, 0.01);
            }
            case FLAME, FLARE -> {
                BlockPos fire = result.getBlockPos().relative(result.getDirection());
                if (ArsenalConfig.fireSpreads() && sl.isEmptyBlock(fire) && BaseFireBlock.canBePlacedAt(sl, fire, result.getDirection())) {
                    sl.setBlockAndUpdate(fire, BaseFireBlock.getState(sl, fire));
                }
                sl.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 4, 0.1, 0.1, 0.1, 0.01);
            }
            case GRENADE -> burst(2.5F);
            case ROCKET -> burst(3.5F);
            case NAPALM -> splash(p);
            case GAS -> gas();
            case PIERCE -> sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, sl.getBlockState(result.getBlockPos())), p.x, p.y, p.z, 10, 0.1, 0.1, 0.1, 0.15);
            case HARPOON -> {
                Entity owner = getOwner();
                if (owner != null) {   // haul the shooter to the anchor point
                    var pull = p.subtract(owner.position()).normalize().scale(1.6).add(0, 0.4, 0);
                    owner.setDeltaMovement(pull);
                    owner.hurtMarked = true;
                    owner.fallDistance = 0;
                }
                sl.sendParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 8, 0.1, 0.1, 0.1, 0.2);
            }
        }
        discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !pierced.contains(target.getId());
    }

    /** Napalm: everything within two blocks catches fire; blocks only if the server allows fire to spread. */
    private void splash(Vec3 at) {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.0))) {
            e.igniteForSeconds(5.0F);
        }
        sl.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 14, 0.8, 0.2, 0.8, 0.02);
        sl.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 4, 0.5, 0.1, 0.5, 0.0);
        if (ArsenalConfig.fireSpreads()) {
            BlockPos c = BlockPos.containing(at);
            for (BlockPos q : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
                if (sl.isEmptyBlock(q) && BaseFireBlock.canBePlacedAt(sl, q, net.minecraft.core.Direction.UP) && random.nextInt(3) == 0) {
                    sl.setBlockAndUpdate(q, BaseFireBlock.getState(sl, q));
                }
            }
        }
    }

    // ---- relic traits ----

    /** The relic traits of one hit: drink (lifesteal), cull the weak, arc on to the next mob. */
    private void relicHit(LivingEntity target, float dealt) {
        if (!(level() instanceof ServerLevel sl)) {
            return;
        }
        if (lifesteal > 0.0F && dealt > 0.0F && getOwner() instanceof LivingEntity owner && owner.isAlive()) {
            owner.heal(dealt * lifesteal);
            sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x8C050A, 1.2F),
                    target.getX(), target.getY(0.6), target.getZ(), 6, 0.25, 0.3, 0.25, 0.0);
        }
        if (cullBelow > 0.0F && target.isAlive() && cullable(target) && target.getHealth() <= target.getMaxHealth() * cullBelow) {
            target.invulnerableTime = 0;
            target.hurtServer(sl, source(target), target.getHealth() + target.getAbsorptionAmount() + 1.0F);
            sl.sendParticles(ParticleTypes.SOUL, target.getX(), target.getY(0.6), target.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK,
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.6F);
        }
        if (chainJumps > 0) {
            arc(sl, target);
        }
    }

    /** Culling spares players and bosses. */
    private static boolean cullable(LivingEntity e) {
        return !(e instanceof net.minecraft.world.entity.player.Player) && !e.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    /** Lightning Fork: the hit arcs to the nearest unstruck mob in range, again and again, each jump weaker. */
    private void arc(ServerLevel sl, LivingEntity first) {
        Set<Integer> struck = new HashSet<>(pierced);
        struck.add(first.getId());
        LivingEntity from = first;
        float hit = damage;
        List<Vec3> path = new ArrayList<>();
        path.add(first.position().add(0, first.getBbHeight() * 0.6, 0));
        Entity owner = getOwner();
        for (int i = 0; i < chainJumps; i++) {
            hit *= chainFalloff;
            LivingEntity src = from;
            LivingEntity next = sl.getEntitiesOfClass(LivingEntity.class, src.getBoundingBox().inflate(chainRange),
                    e -> e.isAlive() && !struck.contains(e.getId()) && e != owner && !(e instanceof net.minecraft.world.entity.player.Player)
                            && !(e instanceof net.minecraft.world.entity.TamableAnimal t && owner != null && t.isOwnedBy(owner instanceof LivingEntity lo ? lo : null))
                            && e.distanceToSqr(src) <= chainRange * chainRange)
                    .stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(src))).orElse(null);
            if (next == null) {
                break;
            }
            struck.add(next.getId());
            path.add(next.position().add(0, next.getBbHeight() * 0.6, 0));
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, next.getX(), next.getY(0.6), next.getZ(), 3, 0.15, 0.2, 0.15, 0.05);
            next.invulnerableTime = 0;
            next.hurtServer(sl, source(next), hit);
            from = next;
        }
        if (path.size() > 1 && ArsenalConfig.tracers()) {             // the arc, drawn as a lingering bolt (TracerRenderer)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(first, new ArsenalNetwork.Arc(path.toArray(new Vec3[0])));
        }
        if (from != first) {                                           // it arced: a crack of thunder at the first strike
            sl.playSound(null, first.getX(), first.getY(), first.getZ(), net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT,
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1.4F + random.nextFloat() * 0.2F);
        }
    }

    /** Blasphemy: after the burst, a lingering cloud of rot and darkness (it spares no one, its wielder included). */
    private void linger() {
        if (lingerTicks <= 0) {
            return;
        }
        AreaEffectCloud cloud = new AreaEffectCloud(level(), getX(), getY(), getZ());
        if (getOwner() instanceof LivingEntity owner) {
            cloud.setOwner(owner);
        }
        cloud.setRadius(lingerRadius);
        cloud.setDuration(lingerTicks);
        cloud.setRadiusPerTick(-lingerRadius / lingerTicks / 2.0F);
        cloud.setWaitTime(5);
        cloud.setCustomParticle(ParticleTypes.SOUL);
        hitEffects.forEach(e -> cloud.addEffect(new MobEffectInstance(e)));
        level().addFreshEntity(cloud);
    }

    /** The Censer: a lingering cloud of blinding, weakening incense smoke. */
    private void gas() {
        AreaEffectCloud cloud = new AreaEffectCloud(level(), getX(), getY(), getZ());
        if (getOwner() instanceof LivingEntity owner) {
            cloud.setOwner(owner);
        }
        cloud.setRadius(2.5F);
        cloud.setDuration(100);
        cloud.setRadiusPerTick(-0.01F);
        cloud.setCustomParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE);
        cloud.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60));
        cloud.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
        hitEffects.forEach(e -> cloud.addEffect(new MobEffectInstance(e)));
        level().addFreshEntity(cloud);
    }

    /** Grenade / rocket burst: entity damage and knockback always; blocks only if the server allows it. */
    private void burst(float power) {
        level().explode(this, source(), null, getX(), getY(), getZ(), power, false,
                ArsenalConfig.explosivesBreakBlocks() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        linger();
    }

    @Override
    public ItemStack getItem() {
        return switch (shot()) {
            case GRENADE -> new ItemStack(ModArsenal.GRENADE_ROUND.get());
            case ROCKET -> new ItemStack(ModArsenal.ROCKET.get());
            case HARPOON -> new ItemStack(ModArsenal.HARPOON_BOLT.get());
            default -> ItemStack.EMPTY;   // balls and heavy rounds draw only a trace (client TracerRenderer, from ArsenalNetwork.Shot); flame, napalm, flare and gas are particles
        };
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putByte("Shot", entityData.get(SHOT));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloatOr("Damage", 0f);
        entityData.set(SHOT, tag.getByteOr("Shot", (byte) 0));
    }
}
