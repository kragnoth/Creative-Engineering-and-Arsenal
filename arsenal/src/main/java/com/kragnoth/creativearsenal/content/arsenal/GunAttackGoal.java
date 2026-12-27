package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How any goal-driven mob uses a gun it holds (MobGuns attaches it). It keeps the gun's natural range (shotguns and
 * flamers close in, rifles hang back, explosives never fire point-blank), needs a clear line of sight, aims a little
 * above far targets for the round's drop, fires with the gun's own rate (automatics in bursts, the Gatling spins up
 * first) and reloads on the gun's own timer: the reload is written to the gun as for players, so the reload animation
 * and sounds show on the mob. Mobs never run out of ammo and their guns never wear. Accuracy and rate follow the world
 * difficulty, the server config (mobSpread, mobFireDelay) and two mob tags a rule can add: "creative_arsenal.marksman"
 * (sharper, faster) and "creative_arsenal.rookie" (wilder, slower).
 */
public final class GunAttackGoal extends Goal {
    public static final String MARKSMAN = "creative_arsenal.marksman";
    public static final String ROOKIE = "creative_arsenal.rookie";
    /** Automatics fire this many shots, then pause. */
    private static final int BURST = 6;
    private static final int BURST_PAUSE = 30;

    private final Mob mob;
    private int cooldown;
    private int burstLeft;
    private int spinning;
    private int seeTime;
    private int repath;

    public GunAttackGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private ItemStack gun() {
        return mob.getMainHandItem();
    }

    @Override
    public boolean canUse() {
        LivingEntity t = mob.getTarget();
        return ArsenalConfig.mobsUseGuns() && gun().getItem() instanceof GunItem && t != null && t.isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mob.setAggressive(true);
        cooldown = 20;                                   // a beat to bring it up
        burstLeft = BURST;
        if (GunItem.loaded(gun()) <= 0 && !GunItem.isReloading(gun())) {
            GunItem.setLoaded(gun(), GunItem.stats(gun()).capacity());   // mobs spawn with it loaded
        }
    }

    @Override
    public void stop() {
        mob.setAggressive(false);
        mob.getNavigation().stop();
        spinning = 0;
        seeTime = 0;
    }

    /** The distance this gun wants: close for spread and fire, far for rifles. */
    static double preferredRange(GunStats s) {
        return switch (s.shot()) {
            case FLAME, NAPALM, GAS -> 5.0;
            case GRENADE, ROCKET -> 14.0;
            case HARPOON -> 10.0;
            default -> s.pellets() > 1 ? 6.0 : s.zoom() > 0 ? 22.0 : s.isPistol() ? 9.0 : s.isAuto() ? 12.0 : 16.0;
        };
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        ItemStack gun = gun();
        if (target == null || !(gun.getItem() instanceof GunItem) || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        GunStats s = GunItem.stats(gun);
        double dist = mob.distanceTo(target);
        boolean sees = mob.getSensing().hasLineOfSight(target);
        seeTime = sees ? seeTime + 1 : 0;
        double want = preferredRange(s);
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        // keep the gun's range: close in when far or blind, hold still when in range and sighted, back off when crowded
        if (--repath <= 0) {
            repath = 10;
            if (!sees || dist > want * 1.25) {
                mob.getNavigation().moveTo(target, 1.0);
            } else if (dist < want * 0.45 && s.shot() != GunStats.Shot.FLAME && s.shot() != GunStats.Shot.NAPALM) {
                Vec3 away = mob.position().add(mob.position().subtract(target.position()).normalize().scale(4.0));
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.1);
            } else {
                mob.getNavigation().stop();
            }
        }
        if (GunItem.mobTickReload(level, mob, gun)) {
            return;                                      // busy reloading
        }
        if (GunItem.loaded(gun) <= 0) {
            GunItem.mobStartReload(level, mob, gun);
            return;
        }
        if (!sees || seeTime < 5 || dist > Math.max(want * 2.2, 24.0)) {
            spinning = 0;
            return;
        }
        if (s.shot() == GunStats.Shot.GRENADE || s.shot() == GunStats.Shot.ROCKET) {
            if (dist < 5.0) {
                return;                                  // never at its own feet
            }
        }
        if (s.spinUp() > 0 && spinning < s.spinUp()) {
            spinning++;
            return;
        }
        if (--cooldown > 0) {
            return;
        }
        GunItem.fireAsMob(level, mob, gun, target, spreadScale());
        int base = Math.max(1, Math.round(s.cooldown() * rateScale()));
        if (s.isAuto()) {
            cooldown = base;
            if (--burstLeft <= 0) {
                burstLeft = BURST;
                cooldown = Math.round(BURST_PAUSE * rateScale());
                spinning = 0;
            }
        } else {
            cooldown = base + mob.getRandom().nextInt(base + 10);   // not a metronome
        }
    }

    private float spreadScale() {
        double d = switch (mob.level().getDifficulty()) {
            case PEACEFUL, EASY -> 3.0;
            case NORMAL -> 2.0;
            case HARD -> 1.3;
        };
        if (mob.entityTags().contains(MARKSMAN)) {
            d *= 0.45;
        } else if (mob.entityTags().contains(ROOKIE)) {
            d *= 1.6;
        }
        return (float) (d * ArsenalConfig.mobSpread());
    }

    private float rateScale() {
        double r = mob.level().getDifficulty() == Difficulty.HARD ? 1.0 : mob.level().getDifficulty() == Difficulty.NORMAL ? 1.4 : 2.0;
        if (mob.entityTags().contains(MARKSMAN)) {
            r *= 0.8;
        } else if (mob.entityTags().contains(ROOKIE)) {
            r *= 1.4;
        }
        return (float) (r * ArsenalConfig.mobFireDelay());
    }
}
