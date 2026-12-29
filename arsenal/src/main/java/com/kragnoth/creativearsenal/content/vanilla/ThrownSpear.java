package com.kragnoth.creativearsenal.content.vanilla;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import java.util.Collection;
import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A spear in flight. Behaves like a thrown trident, looks like the spear it is, and waits to be picked up however long it takes. */
public final class ThrownSpear extends AbstractArrow {
    private static final EntityDataAccessor<ItemStack> SPEAR = SynchedEntityData.defineId(ThrownSpear.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Byte> LOYALTY = SynchedEntityData.defineId(ThrownSpear.class, EntityDataSerializers.BYTE);
    private static final int TICKS_IN_GROUND = 4;

    private double damage = 1;
    private boolean dealtDamage;
    private boolean returning;

    public ThrownSpear(EntityType<? extends ThrownSpear> type, Level level) {
        super(type, level);
    }

    public ThrownSpear(Level level, LivingEntity owner, ItemStack spear) {
        super(ModArsenal.THROWN_SPEAR.get(), owner, level, spear, null);
        show();
    }

    private void show() {
        ItemStack spear = getPickupItemStackOrigin();
        entityData.set(SPEAR, spear.copy());
        if (level() instanceof ServerLevel server) entityData.set(LOYALTY, (byte) Mth.clamp(EnchantmentHelper.getTridentReturnToOwnerAcceleration(server, spear, this), 0, 127));
    }

    public ItemStack spear() {
        return entityData.get(SPEAR);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(SPEAR, ItemStack.EMPTY);
        data.define(LOYALTY, (byte) 0);
    }

    @Override
    public void setBaseDamage(double damage) {
        super.setBaseDamage(damage);
        this.damage = damage;
    }

    @Override
    public void tick() {
        if (inGroundTime > TICKS_IN_GROUND) dealtDamage = true;
        int loyalty = entityData.get(LOYALTY);
        Entity owner = getOwner();
        if (loyalty > 0 && (dealtDamage || isNoPhysics()) && owner != null) {
            if (!owner.isAlive() || owner.isSpectator()) {
                if (level() instanceof ServerLevel server && pickup == Pickup.ALLOWED) spawnAtLocation(server, getPickupItem(), 0.1F);
                discard();
                return;
            }
            setNoPhysics(true);
            Vec3 way = owner.getEyePosition().subtract(position());
            setPosRaw(getX(), getY() + way.y * 0.015 * loyalty, getZ());
            setDeltaMovement(getDeltaMovement().scale(0.95).add(way.normalize().scale(0.05 * loyalty)));
            if (!returning) playSound(SoundEvents.TRIDENT_RETURN, 10.0F, 1.0F);
            returning = true;
        }
        super.tick();
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to) {
        return dealtDamage ? null : super.findHitEntity(from, to);
    }

    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
        EntityHitResult hit = findHitEntity(from, to);
        return hit == null ? List.of() : List.of(hit);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity target = hit.getEntity(), owner = getOwner();
        DamageSource source = damageSources().trident(this, owner == null ? this : owner);
        float amount = (float) damage;
        if (level() instanceof ServerLevel server) amount = EnchantmentHelper.modifyDamage(server, getWeaponItem(), target, source, amount);
        dealtDamage = true;
        if (target.hurtOrSimulate(source, amount)) {
            if (target.is(EntityType.ENDERMAN)) return;
            if (level() instanceof ServerLevel server) {
                EnchantmentHelper.doPostAttackEffectsWithItemSourceOnBreak(server, target, source, getWeaponItem(), item -> kill(server));
            }
            if (target instanceof LivingEntity mob) {
                doKnockback(mob, source);
                doPostHurtEffects(mob);
                if (owner instanceof LivingEntity thrower) getWeaponItem().getItem().hurtEnemy(getWeaponItem(), mob, thrower);   // what the spear itself does
            }
        }
        deflect(ProjectileDeflection.REVERSE, target, this.owner, false);
        setDeltaMovement(getDeltaMovement().multiply(0.02, 0.2, 0.02));
        playSound(SoundEvents.SPEAR_HIT.value(), 1.0F, 1.0F);
    }

    @Override
    protected void hitBlockEnchantmentEffects(ServerLevel level, BlockHitResult hit, ItemStack weapon) {
        BlockState state = level.getBlockState(hit.getBlockPos());
        EnchantmentHelper.onHitBlock(level, weapon, getOwner() instanceof LivingEntity living ? living : null, this, null,
                hit.getBlockPos().clampLocationWithin(hit.getLocation()), state, item -> kill(level));
    }

    @Override
    public ItemStack getWeaponItem() {
        return getPickupItemStackOrigin();
    }

    @Override
    protected boolean tryPickup(Player player) {
        return super.tryPickup(player) || isNoPhysics() && ownedBy(player) && player.getInventory().add(getPickupItem());
    }

    @Override
    public void playerTouch(Player player) {
        if (ownedBy(player) || getOwner() == null) super.playerTouch(player);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.IRON_SPEAR);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    /** Arrows vanish after a minute. A spear is somebody's weapon. */
    @Override
    protected void tickDespawn() {
        if (pickup != Pickup.ALLOWED) super.tickDespawn();
    }

    @Override
    protected float getWaterInertia() {
        return 0.99F;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("DealtDamage", dealtDamage);
        output.putDouble("SpearDamage", damage);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        dealtDamage = input.getBooleanOr("DealtDamage", false);
        damage = input.getDoubleOr("SpearDamage", 1);
        show();
    }
}
