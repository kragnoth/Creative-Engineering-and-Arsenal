package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

/**
 * Gives any goal-driven mob that holds a gun the {@link GunAttackGoal}: when it enters the world (goals are not saved,
 * so on every load) and whenever a gun is put in its main hand. How the mob got the gun does not matter: Mob Rules
 * (data/creative_arsenal/mobrules ships default armed-mob rules for it), another mod, a datapack or /summon.
 * Mobs run by the newer "brain" AI instead of goals (villagers, piglins) are left alone.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class MobGuns {
    private MobGuns() {}

    /** Runs before the mob's own attack goals (zombie melee is 2, skeleton bow / melee 4, illager crossbow 3). */
    private static final int PRIORITY = 1;

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob mob && mob.getMainHandItem().getItem() instanceof GunItem) {
            arm(mob);
        }
    }

    @SubscribeEvent
    public static void equipped(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND && !event.getEntity().level().isClientSide() && event.getEntity() instanceof Mob mob
                && event.getTo().getItem() instanceof GunItem) {
            arm(mob);
        }
    }

    static void arm(Mob mob) {
        boolean has = mob.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof GunAttackGoal);
        if (!has) {
            mob.goalSelector.addGoal(PRIORITY, new GunAttackGoal(mob));
        }
    }
}
