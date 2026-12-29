package com.kragnoth.creativearsenal.content.vanilla;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Stand still for a moment with a spear and your jabs come from the whole body: more damage and a harder push, until you move.
 * That brings a spear level with the sword of its material, which keeps its damage while walking.
 */
public final class PlantedThrust {
    /** Ticks without a step. */
    public static final int SET = 10;
    public static final float DAMAGE = 1.5F;
    private static final double PUSH = 0.4;
    /** Blocks in one tick, squared. Sneaking is 0.065 a tick. */
    private static final double STEP = 0.01 * 0.01;

    private PlantedThrust() {}

    /** Where a player last was and for how long. Not saved. */
    public static final class Feet {
        private Vec3 at = Vec3.ZERO;
        private int still;
    }

    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Feet feet = player.getData(ModArsenal.FEET);
        Vec3 now = player.position();
        boolean still = now.subtract(feet.at).horizontalDistanceSqr() < STEP && player.onGround() && !player.isPassenger() && !player.isUsingItem();
        feet.still = still ? Math.min(feet.still + 1, SET) : 0;
        feet.at = now;
    }

    public static boolean ready(Player player) {
        return VanillaConfig.PLANTED_THRUST.get() && player.getMainHandItem().is(SpearThrow.THROWABLE) && player.getData(ModArsenal.FEET).still >= SET;
    }

    private static boolean thrust(DamageSource source) {
        return source.getEntity() instanceof Player player && source.getDirectEntity() == player
                && (source.is(DamageTypes.SPEAR) || source.is(DamageTypes.PLAYER_ATTACK)) && ready(player);
    }

    public static void harder(LivingIncomingDamageEvent event) {
        if (thrust(event.getSource())) event.setAmount(event.getAmount() * DAMAGE);
    }

    public static void push(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() <= 0 || !thrust(event.getSource()) || !(event.getEntity().level() instanceof ServerLevel level)) return;
        LivingEntity target = event.getEntity();
        Vec3 look = event.getSource().getEntity().getLookAngle();
        target.knockback(PUSH, -look.x, -look.z);
        level.playSound(null, target, SoundEvents.TRIDENT_HIT, event.getSource().getEntity().getSoundSource(), 0.8F, 0.8F);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 8, 0.2, 0.2, 0.2, 0.3);
    }
}
