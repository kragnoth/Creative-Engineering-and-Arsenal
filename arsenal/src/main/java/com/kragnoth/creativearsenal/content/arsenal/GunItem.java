package com.kragnoth.creativearsenal.content.arsenal;


import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A gun (docs/arsenal-spec.md). Use with rounds loaded: fire (automatic guns keep firing while use is held). Use when
 * empty: hold to reload from the inventory. Pneumatic guns also draw air from a worn Create backtank per shot.
 * Condition is the stack's damage bar: each shot wears it, worn guns misfire, it never breaks (the Oil Can restores
 * it in a later pass). Written from scratch for this mod; Scorched Guns was only read for ideas.
 */
public class GunItem extends Item {
    private static final int HOLD = 72000;
    private final GunStats stats;

    public GunItem(GunStats stats, Properties props) {
        super(props);
        this.stats = stats;
    }

    public GunStats stats() {
        return stats;
    }

    public static GunStats stats(ItemStack gun) {
        return ((GunItem) gun.getItem()).stats;
    }

    public static int loaded(ItemStack gun) {
        return gun.getOrDefault(ModArsenal.LOADED.get(), 0);
    }

    public static void setLoaded(ItemStack gun, int n) {
        gun.set(ModArsenal.LOADED.get(), n);
    }

    /** Fraction of condition left, 0..1. */
    public static float condition(ItemStack gun) {
        return gun.getMaxDamage() <= 0 ? 1.0F : 1.0F - (float) gun.getDamageValue() / gun.getMaxDamage();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack gun = player.getItemInHand(hand);
        if (isReloading(gun) && !interruptReload(player, gun)) {
            return InteractionResult.FAIL;   // hands busy (muzzle-loader, fixed feed, or nothing loaded)
        }
        boolean topUp = player.isShiftKeyDown() && stats.zoom == 0 && loaded(gun) < stats.capacity;
        if (loaded(gun) > 0 && !topUp) {
            if (stats.spinUp > 0) {                   // the barrels spin up first; onUseTick fires
                player.startUsingItem(hand);
                return InteractionResult.CONSUME;
            }
            shoot(level, player, gun);
            if (stats.auto && loaded(gun) > 0) {
                player.startUsingItem(hand);          // keep firing in onUseTick while held
            } else {
                player.getCooldowns().addCooldown(gun, stats.cooldown);
            }
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {                    // an empty trigger pull (or sneak-use) starts a reload
            startReload(player, gun);
        }
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------------------------------------ timed reload
    public static boolean isReloading(ItemStack gun) {
        return gun.has(ModArsenal.RELOAD_AT.get());
    }

    /**
     * Starts a reload (the Reload key, or an empty trigger pull): the gun is busy for its reload time while it sits in
     * the main hand, then loads. Switching away cancels it and keeps what was already loaded. Returns false (with a
     * dry click) if there is nothing to load.
     */
    public static boolean startReload(Player player, ItemStack gun) {
        GunStats s = stats(gun);
        Level level = player.level();
        if (isReloading(gun) || loaded(gun) >= s.capacity) {
            return false;
        }
        boolean free = player.getAbilities().instabuild;
        if (!free && (chooseAmmo(player, gun) == null || s.fuel != null && AmmoSearch.count(player, st -> st.is(s.fuel.get())) == 0)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 1.6F);
            return false;
        }
        if (s.reloadStyle == GunStats.Reload.MAGAZINE && loaded(gun) > 1) {   // old magazine out, one round chambered
            gun.set(ModArsenal.MAG_OUT.get(), loaded(gun) - 1);
            setLoaded(gun, 1);
        }
        setTimer(gun, level, playerTicks(player, s.reloadStyle == GunStats.Reload.ROUNDS ? s.perRoundTicks() : s.reloadTicks));
        gun.set(ModArsenal.RELOAD_BEGAN.get(), level.getGameTime());
        ReloadSounds.play(player, s.sounds().start());
        return true;
    }

    /** The next reload step finishes in this many ticks (the HUD reads both components for its progress bar). */
    /** A player's reload time after armour set bonuses (Trench Kit). */
    private static int playerTicks(Player player, int ticks) {
        return Math.max(1, Math.round(ticks * com.kragnoth.creativearsenal.content.armour.ArmourSets.reloadScale(player)));
    }

    private static void setTimer(ItemStack gun, Level level, int ticks) {
        gun.set(ModArsenal.RELOAD_AT.get(), level.getGameTime() + ticks);
        gun.set(ModArsenal.RELOAD_LEN.get(), ticks);
    }

    private static void clearTimer(ItemStack gun) {
        gun.remove(ModArsenal.RELOAD_AT.get());
        gun.remove(ModArsenal.RELOAD_LEN.get());
        gun.remove(ModArsenal.RELOAD_BEGAN.get());
    }

    /**
     * Pulling the trigger mid-reload (spec 1a). ROUNDS guns stop loading and fire what's in. MAGAZINE guns drop the
     * old magazine (its rounds land at the shooter's feet, recoverable) to fire the chambered round. MUZZLE and FIXED
     * guns can't. Returns true if the gun may now fire. Both sides call it; only the server drops rounds.
     */
    public static boolean interruptReload(Player player, ItemStack gun) {
        GunStats s = stats(gun);
        if (!isReloading(gun) || loaded(gun) <= 0) {
            return false;
        }
        switch (s.reloadStyle) {
            case ROUNDS -> {
                clearTimer(gun);
                return true;
            }
            case MAGAZINE -> {
                Integer out = gun.remove(ModArsenal.MAG_OUT.get());
                clearTimer(gun);
                if (out != null && out > 0 && !player.level().isClientSide()) {
                    Item type = gun.getOrDefault(ModArsenal.AMMO_TYPE.get(), s.ammo.get());
                    dropAtFeet(player, new ItemStack(type, out));
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(),
                            SoundSource.PLAYERS, 0.6F, 1.4F);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Rounds on the ground at the shooter's feet, ready to pick back up. */
    private static void dropAtFeet(Player player, ItemStack stack) {
        var e = new net.minecraft.world.entity.item.ItemEntity(player.level(), player.getX(), player.getY() + 0.2, player.getZ(), stack);
        e.setDefaultPickUpDelay();
        player.level().addFreshEntity(e);
    }

    /** Server tick of a carried gun: finish or cancel a timed reload. */
    private static void tickReload(ItemStack gun, Level level, Player player, boolean selected) {
        Long at = gun.get(ModArsenal.RELOAD_AT.get());
        if (at == null) {
            return;
        }
        GunStats s = stats(gun);
        if (!selected) {                              // switched away: reload abandoned, old magazine re-seated
            clearTimer(gun);
            Integer out = gun.remove(ModArsenal.MAG_OUT.get());
            if (out != null) {
                setLoaded(gun, loaded(gun) + out);
            }
            return;
        }
        if (level.getGameTime() < at) {
            Integer len = gun.get(ModArsenal.RELOAD_LEN.get());   // halfway through a whole-gun reload: the mid sound
            if (s.reloadStyle != GunStats.Reload.ROUNDS && len != null && level.getGameTime() == at - len / 2) {
                ReloadSounds.play(player, s.sounds().mid());
            }
            return;
        }
        if (s.reloadStyle == GunStats.Reload.ROUNDS) {  // one round in; schedule the next while there's room and ammo
            int got = reload(player, gun, 1);
            if (got > 0) {
                ReloadSounds.play(player, s.sounds().round());
            }
            if (got > 0 && loaded(gun) < s.capacity && (player.getAbilities().instabuild || chooseAmmo(player, gun) != null)) {
                setTimer(gun, level, playerTicks(player, s.perRoundTicks()));
            } else {
                clearTimer(gun);
                if (loaded(gun) > 0) {
                    ReloadSounds.play(player, s.sounds().end());   // closed up and ready
                }
            }
            return;
        }
        clearTimer(gun);
        Integer out = gun.remove(ModArsenal.MAG_OUT.get());   // tactical reload: the old magazine's rounds are kept
        if (out != null && out > 0) {
            ItemStack back = new ItemStack(gun.getOrDefault(ModArsenal.AMMO_TYPE.get(), s.ammo.get()), out);
            if (!player.getInventory().add(back)) {
                dropAtFeet(player, back);
            }
        }
        if (reload(player, gun) > 0) {
            ReloadSounds.play(player, s.sounds().end());
        }
    }

    /** One trigger pull: the server spawns the shot, the client kicks the view. */
    private void shoot(Level level, Player player, ItemStack gun) {
        if (level.isClientSide()) {
            if (!stats.auto || loaded(gun) > 0) {
                kick(player);
            }
        } else {
            fire((ServerLevel) level, player, gun);
        }
    }

    /** A firing hold counts down from HOLD; a reload hold from reloadTicks, which is always far smaller. */
    private static boolean firingHold(int remaining) {
        return remaining > HOLD / 2;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack gun, int remaining) {
        if (!stats.auto || !(entity instanceof Player player) || !firingHold(remaining)) {
            return;
        }
        if (loaded(gun) <= 0) {
            player.releaseUsingItem();
            return;
        }
        int held = HOLD - remaining;
        if (held < stats.spinUp) {
            if (!level.isClientSide() && held % 4 == 0) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MINECART_RIDING, SoundSource.PLAYERS,
                        0.25F, 0.6F + 0.8F * held / stats.spinUp);
            }
            return;
        }
        if (stats.slowsWhileFiring && !level.isClientSide()) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 6, 1, false, false, false));
        }
        if (held > 0 && (held - stats.spinUp) % Math.max(1, stats.cooldown) == 0) {
            shoot(level, player, gun);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack gun, Level level, LivingEntity entity, int remaining) {
        if (entity instanceof Player player && firingHold(remaining)) {
            player.getCooldowns().addCooldown(gun, stats.cooldown);
        }
        return false;
    }

    @Override
    public int getUseDuration(ItemStack gun, LivingEntity entity) {
        return stats.auto || stats.spinUp > 0 ? HOLD : 0;    // the only hold is an automatic burst; reloads are timed
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack gun) {
        return ItemUseAnimation.NONE;
    }

    /**
     * Which ammunition a reload uses (docs: "choosing ammo"): the offhand if it holds a round this gun takes; else the
     * type already in the gun (a top-up never mixes); else the type last loaded; else the type carried in the greatest
     * number, so specials aren't spent on a routine reload. Searches the inventory and carried containers. Null: none.
     */
    public static Item chooseAmmo(Player player, ItemStack gun) {
        GunStats s = stats(gun);
        var takes = s.ammoTag();
        ItemStack off = player.getOffhandItem();
        if (off.is(takes)) {
            return off.getItem();
        }
        var counts = AmmoSearch.byType(player, st -> st.is(takes));
        if (counts.isEmpty()) {
            return null;
        }
        Item last = gun.getOrDefault(ModArsenal.AMMO_TYPE.get(), loaded(gun) > 0 ? s.ammo.get() : null);
        if (last != null && counts.containsKey(last)) {
            return last;
        }
        if (loaded(gun) > 0) {
            return null;                              // the loaded type ran out: don't mix
        }
        return counts.entrySet().stream().max(java.util.Map.Entry.comparingByValue()).get().getKey();
    }

    /**
     * Loads up to capacity now (a timed reload calls this when it finishes). One item gives perItem rounds and is only
     * spent when they all fit (a canister goes into an empty flamethrower), except that an empty gun always takes one.
     * A gun with fuel (the Diesel Gatling) also burns one fuel item per reload. Returns rounds loaded.
     */
    public static int reload(Player player, ItemStack gun) {
        return reload(player, gun, Integer.MAX_VALUE);
    }

    /** As reload, loading at most max rounds (a ROUNDS gun inserts one at a time). */
    public static int reload(Player player, ItemStack gun, int max) {
        GunStats s = stats(gun);
        int room = Math.min(max, s.capacity - loaded(gun));
        if (room <= 0) {
            return 0;
        }
        if (player.getAbilities().instabuild) {
            setLoaded(gun, loaded(gun) + room);
            return room;
        }
        if (s.fuel != null && AmmoSearch.count(player, st -> st.is(s.fuel.get())) == 0) {
            return 0;
        }
        Item type = chooseAmmo(player, gun);
        if (type == null) {
            return 0;
        }
        int got = 0;
        while (got + s.perItem <= room || (got == 0 && loaded(gun) == 0)) {
            if (!AmmoSearch.takeOne(player, st -> st.is(type))) {
                break;
            }
            got += s.perItem;
        }
        got = Math.min(got, room);
        if (got > 0 && s.fuel != null) {
            AmmoSearch.takeOne(player, st -> st.is(s.fuel.get()));
        }
        if (got > 0) {
            gun.set(ModArsenal.AMMO_TYPE.get(), type);
        }
        setLoaded(gun, loaded(gun) + got);
        return got;
    }

    /** The Ossuary Repeater: every 3 seconds in a player's inventory, a bone becomes a round. */
    @Override
    public void inventoryTick(ItemStack gun, ServerLevel level, net.minecraft.world.entity.Entity entity,
            net.minecraft.world.entity.@org.jspecify.annotations.Nullable EquipmentSlot slot) {
        if (!(entity instanceof Player player)) {
            return;
        }
        tickReload(gun, level, player, slot == net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        if (stats.regrowFrom == null || level.getGameTime() % 60 != 0 || loaded(gun) >= stats.capacity) {
            return;
        }
        if (AmmoSearch.takeOne(player, st -> st.is(stats.regrowFrom.get()))) {
            setLoaded(gun, loaded(gun) + 1);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SKELETON_STEP, SoundSource.PLAYERS, 0.4F, 1.4F);
        }
    }

    /** Air in the worn backtank(s), Create's own accounting. */
    private static boolean takeAir(Player player, int amount) {
        if (amount <= 0 || player.getAbilities().instabuild) {
            return true;
        }
        for (ItemStack tank : BacktankUtil.getAllWithAir(player)) {
            if (BacktankUtil.getAir(tank) >= amount) {
                BacktankUtil.consumeAir(player, tank, amount);
                return true;
            }
        }
        return false;
    }

    /** Server side: spend a round, wear the gun, then shoot (or misfire). Returns true if anything left the barrel. */
    public static boolean fire(ServerLevel level, Player player, ItemStack gun) {
        GunStats s = stats(gun);
        if (loaded(gun) <= 0) {
            return false;
        }
        Vec3 muzzle = player.getEyePosition().add(player.getLookAngle().scale(0.6)).add(0, -0.1, 0);
        if (!takeAir(player, s.air)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.5F, 2.0F);
            level.sendParticles(ParticleTypes.CLOUD, muzzle.x, muzzle.y, muzzle.z, 2, 0.02, 0.02, 0.02, 0.0);
            return false;                             // no air: the round stays
        }
        setLoaded(gun, loaded(gun) - 1);
        float cond = condition(gun);
        if (gun.isDamageableItem() && !player.getAbilities().instabuild) {
            gun.setDamageValue(Math.min(gun.getDamageValue() + 1, gun.getMaxDamage() - 1));   // wears, never breaks
        }
        if (cond < GunStats.WORN && level.getRandom().nextFloat() < (GunStats.WORN - cond) * 2.0F) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 0.7F);
            level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 6, 0.05, 0.05, 0.05, 0.01);
            return false;
        }
        discharge(level, player, gun, s, muzzle, gunMuzzle(player, player.getLookAngle(), s), player.getXRot(), player.getYRot(),
                com.kragnoth.creativearsenal.content.armour.ArmourSets.spreadScale(player));
        if (s.hunger > 0.0F && !player.getAbilities().instabuild) {
            player.causeFoodExhaustion(s.hunger);                         // The Flayed God feeds on its bearer
        }
        return true;
    }

    // ---- armed mobs (GunAttackGoal): unlimited ammo, no wear, reloads on the gun's own timer

    /** A mob fires at its target: aimed a little above far targets for the round's drop and ahead of moving ones. */
    public static void fireAsMob(ServerLevel level, net.minecraft.world.entity.Mob mob, ItemStack gun, LivingEntity target, float spreadScale) {
        GunStats s = stats(gun);
        Vec3 eye = mob.getEyePosition();
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
        double t = eye.distanceTo(at) / Math.max(0.3, s.velocity);
        at = at.add(0, 0.5 * BulletEntity.gravityOf(s.shot) * t * t, 0).add(target.getDeltaMovement().scale(t * 0.5));
        Vec3 dir = at.subtract(eye).normalize();
        float yRot = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        float xRot = (float) Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, dir.y))));
        setLoaded(gun, loaded(gun) - 1);
        discharge(level, mob, gun, s, eye.add(dir.scale(0.6)).add(0, -0.1, 0), gunMuzzle(mob, dir, s), xRot, yRot, spreadScale);
    }

    /** A mob starts reloading (the timer is on the gun, so the reload animation shows on it as for a player). */
    public static void mobStartReload(ServerLevel level, net.minecraft.world.entity.Mob mob, ItemStack gun) {
        if (isReloading(gun)) {
            return;
        }
        GunStats s = stats(gun);
        setTimer(gun, level, s.reloadStyle == GunStats.Reload.ROUNDS ? s.perRoundTicks() : s.reloadTicks);
        gun.set(ModArsenal.RELOAD_BEGAN.get(), level.getGameTime());
        ReloadSounds.play(mob, s.sounds().start());
    }

    /** Advances a mob's reload; true while it is still reloading. */
    public static boolean mobTickReload(ServerLevel level, net.minecraft.world.entity.Mob mob, ItemStack gun) {
        Long at = gun.get(ModArsenal.RELOAD_AT.get());
        if (at == null) {
            return false;
        }
        GunStats s = stats(gun);
        long now = level.getGameTime();
        if (now < at) {
            Integer len = gun.get(ModArsenal.RELOAD_LEN.get());
            if (s.reloadStyle != GunStats.Reload.ROUNDS && len != null && now == at - len / 2) {
                ReloadSounds.play(mob, s.sounds().mid());
            }
            return true;
        }
        if (s.reloadStyle == GunStats.Reload.ROUNDS) {
            setLoaded(gun, loaded(gun) + 1);
            ReloadSounds.play(mob, s.sounds().round());
            if (loaded(gun) < s.capacity) {
                setTimer(gun, level, s.perRoundTicks());
                return true;
            }
        } else {
            setLoaded(gun, s.capacity);
        }
        clearTimer(gun);
        ReloadSounds.play(mob, s.sounds().end());
        return false;
    }

    /**
     * The shot itself, for players and armed mobs alike: every pellet as a round (on-hit effects, relic traits), one
     * tracer packet for the trigger pull, and the report (sound, smoke). {@code muzzle} is where the rounds really start
     * (at the eye, so they land where the shooter aims); {@code gunMuzzle} is where the shot visibly leaves the gun.
     */
    public static void discharge(ServerLevel level, LivingEntity shooter, ItemStack gun, GunStats s, Vec3 muzzle, Vec3 gunMuzzle,
            float xRot, float yRot, float spreadScale) {
        List<BulletEntity> traced = new java.util.ArrayList<>();
        Object volley = s.pellets > 1 ? new Object() : null;
        for (int i = 0; i < s.pellets; i++) {
            BulletEntity b = new BulletEntity(level, shooter, s.damage, s.shot);
            s.onHit.forEach(e -> b.addHitEffect(e.get()));
            b.setRelicTraits(s);
            b.setVolley(volley);
            b.sweepFrom(shooter.getEyePosition());
            b.setPos(muzzle);
            b.shootFromRotation(shooter, xRot, yRot, 0.0F, s.velocity, s.spread * spreadScale);
            level.addFreshEntity(b);
            if (s.shot == GunStats.Shot.BALL || s.shot == GunStats.Shot.PIERCE) {
                traced.add(b);
            }
        }
        sendShot(shooter, gun, gunMuzzle, aimDistance(level, shooter, muzzle, Vec3.directionFromRotation(xRot, yRot)), s, traced);
        report(level, shooter, gunMuzzle, s);
    }

    /** How far the crosshair's line hits: the first block or entity along the aim from the eye (capped). */
    static final double AIM_RANGE = 96.0, AIM_MISS = 48.0;

    static float aimDistance(ServerLevel level, LivingEntity shooter, Vec3 eye, Vec3 dir) {
        Vec3 end = eye.add(dir.scale(AIM_RANGE));
        var block = level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, shooter));
        double best = block.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? AIM_MISS : block.getLocation().distanceTo(eye);
        var box = shooter.getBoundingBox().expandTowards(dir.scale(best)).inflate(1.0);
        var hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, shooter, eye, eye.add(dir.scale(best)), box,
                e -> !e.isSpectator() && e.isPickable() && e != shooter, 0.3F);
        if (hit != null) {
            best = Math.min(best, hit.getLocation().distanceTo(eye));
        }
        return (float) best;
    }

    /** The held gun's muzzle out in front of the shoulder: the arm follows the look, so the drop and side offsets
     *  turn with it. */
    /** Fallback muzzle offset (blocks from the eyes: forward, right, drop) for a gun with no "muzzle" in its JSON. */
    private static final double MUZZLE_FORWARD = 0.9, MUZZLE_SIDE = 0.3, MUZZLE_DROP = 0.25;

    /** Where the shot visibly leaves the gun as other players see it (and in third person). */
    static Vec3 gunMuzzle(LivingEntity player) {
        return gunMuzzle(player, player.getLookAngle(), stats(player.getMainHandItem()));
    }

    /**
     * As {@link #gunMuzzle(LivingEntity)}, along a given aim. Each gun's JSON carries its real third-person muzzle
     * ("muzzle": forward, right, drop from the eyes, worked out from its model and hold by
     * tools/stylekit/gun_muzzles.py), so tracers and the muzzle puff leave the barrel's end, not the chest.
     */
    static Vec3 gunMuzzle(LivingEntity player, Vec3 look, GunStats s) {
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() > 1.0E-6 ? right.normalize() : Vec3.ZERO;
        Vec3 up = right.cross(look);
        double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1.0 : 1.0;
        float[] m = s != null ? s.muzzle() : null;
        double fwd = m != null ? m[0] : MUZZLE_FORWARD, sd = m != null ? m[1] : MUZZLE_SIDE, drop = m != null ? m[2] : MUZZLE_DROP;
        return player.getEyePosition().add(look.scale(fwd)).add(right.scale(sd * side)).add(up.scale(-drop));
    }

    /** The muzzle as the shooter sees it in first person (the gun is drawn close to the camera there). */
    public static Vec3 firstPersonMuzzle(LivingEntity player, Vec3 eye, Vec3 look) {
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        right = right.lengthSqr() > 1.0E-6 ? right.normalize() : Vec3.ZERO;
        Vec3 up = right.cross(look);
        double side = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? -1.0 : 1.0;
        return eye.add(look.scale(MUZZLE_FORWARD)).add(right.scale(MUZZLE_SIDE * side)).add(up.scale(-MUZZLE_DROP));
    }

    /** One packet for the whole trigger pull: the client flies and draws every traced round itself (TracerRenderer). */
    private static void sendShot(LivingEntity player, ItemStack gun, Vec3 gunMuzzle, float converge, GunStats s, List<BulletEntity> traced) {
        if (traced.isEmpty() || !ArsenalConfig.tracers()) {
            return;
        }
        int n = traced.size();
        int[] ids = new int[n];
        Vec3[] from = new Vec3[n], vel = new Vec3[n];
        for (int i = 0; i < n; i++) {
            ids[i] = traced.get(i).getId();
            from[i] = traced.get(i).position();
            vel[i] = traced.get(i).getDeltaMovement();
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new ArsenalNetwork.Shot(player.getId(),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun.getItem()), (byte) s.report.ordinal(), s.pellets > 1,
                s.shot == GunStats.Shot.PIERCE, gunMuzzle, converge, ids, from, vel));
    }

    private static void report(ServerLevel level, LivingEntity player, Vec3 at, GunStats s) {
        double x = player.getX(), y = player.getY(), z = player.getZ();
        switch (s.report) {
            case BLACK_POWDER -> {
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55F, 1.7F);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);   // one powder cloud; the flash is TracerRenderer's
            }
            case CARTRIDGE -> {
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, s.shot == GunStats.Shot.GRENADE ? 0.5F : 0.35F,
                        s.shot == GunStats.Shot.GRENADE ? 1.2F : 2.0F);
            }
            case PNEUMATIC -> {
                level.playSound(null, x, y, z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.45F, 1.9F);
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
            case FUEL -> {
                if (level.getRandom().nextInt(4) == 0) {
                    level.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.35F, 1.4F);
                }
            }
        }
    }

    /** Set by the client (GunRecoil): the hand kick and view climb of a local shot. */
    public static java.util.function.BiConsumer<Player, GunStats> clientShot = (p, s) -> {};

    /** Client side: recoil (client/arsenal/GunRecoil). */
    private void kick(Player player) {
        clientShot.accept(player, stats);
    }

    // ---- oiling: the Oil Can's second job (one 50 mB dose of lubricant restores part of the gun's condition)

    /** Oils a worn gun from a can: true if anything happened. Server config oilRepairPerDose sets how much a dose restores. */
    public static boolean oil(ItemStack gun, ItemStack can, Player player) {
        if (!(gun.getItem() instanceof GunItem) || !can.is(com.kragnoth.creativeengineering.registry.ModItems.OIL_CAN.get())
                || gun.getDamageValue() <= 0) {
            return false;
        }
        var tank = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.handler(
                net.neoforged.neoforge.transfer.access.ItemAccess.forStack(can));   // drains this very stack
        int dose = com.kragnoth.creativeengineering.content.petroleum.Lubrication.DOSE;
        boolean free = player != null && player.getAbilities().instabuild;
        if (!free && com.kragnoth.creativeengineering.util.Slots.fluid(tank, 0).getAmount() < dose) {
            if (player != null && !player.level().isClientSide()) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("creativeengineering.oil_can.empty"));
            }
            return false;
        }
        int restore = Math.max(1, (int) Math.round(gun.getMaxDamage() * ArsenalConfig.oilRepair()));
        gun.setDamageValue(Math.max(0, gun.getDamageValue() - restore));
        if (!free) {
            com.kragnoth.creativeengineering.util.Slots.drain(tank, dose, false);
        }
        if (player != null) {
            player.playSound(SoundEvents.HONEY_BLOCK_SLIDE, 0.8F, 1.3F);
        }
        return true;
    }

    /** Oil Can on the cursor, right-clicked onto this gun's slot. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack gun, ItemStack carried, net.minecraft.world.inventory.Slot slot,
            net.minecraft.world.inventory.ClickAction action, Player player, net.minecraft.world.entity.SlotAccess access) {
        return action == net.minecraft.world.inventory.ClickAction.SECONDARY && slot.allowModification(player) && oil(gun, carried, player);
    }

    /** This gun on the cursor, right-clicked onto an Oil Can's slot. */
    @Override
    public boolean overrideStackedOnOther(ItemStack gun, net.minecraft.world.inventory.Slot slot, net.minecraft.world.inventory.ClickAction action,
            Player player) {
        return action == net.minecraft.world.inventory.ClickAction.SECONDARY && slot.allowModification(player) && oil(gun, slot.getItem(), player);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();   // no bob on every shot (component change)
    }

    private static Component name(Item item) {
        return Component.translatable(item.getDescriptionId());
    }

    @Override
    public void appendHoverText(ItemStack gun, TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> tip, TooltipFlag flag) {
        tip.accept(Component.translatable("tooltip.creative_arsenal.gun.loaded", loaded(gun), stats.capacity).withStyle(ChatFormatting.GRAY));
        Item type = gun.get(ModArsenal.AMMO_TYPE.get());
        tip.accept(Component.translatable("tooltip.creative_arsenal.gun.ammo", name(type != null && loaded(gun) > 0 ? type : stats.ammo.get()))
                .withStyle(ChatFormatting.GRAY));
        if (stats.air > 0) {
            tip.accept(Component.translatable("tooltip.creative_arsenal.gun.air").withStyle(ChatFormatting.GRAY));
        }
        if (stats.fuel != null) {
            tip.accept(Component.translatable("tooltip.creative_arsenal.gun.fuel", name(stats.fuel.get())).withStyle(ChatFormatting.GRAY));
        }
        if (stats.regrowFrom != null) {
            tip.accept(Component.translatable("tooltip.creative_arsenal.gun.regrow", name(stats.regrowFrom.get())).withStyle(ChatFormatting.GRAY));
        }
        if (stats.zoom > 0) {
            tip.accept(Component.translatable("tooltip.creative_arsenal.gun.scope").withStyle(ChatFormatting.GRAY));
        }
        tip.accept(Component.translatable("tooltip.creative_arsenal.gun.reload." + stats.reloadStyle.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.DARK_GRAY));
        float c = condition(gun);
        tip.accept(Component.translatable("tooltip.creative_arsenal.gun.condition", Math.round(c * 100))
                .withStyle(c < GunStats.WORN ? ChatFormatting.RED : ChatFormatting.GRAY));
    }
}
