package com.kragnoth.creativearsenal.content.vanilla;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.MaceItem;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * A charged mace hit slams the ground without a fall. The charge is gone by the time the mace hears of the hit, so it is
 * looked up when the attack begins. Better Combat hits several targets with one swing, all in one tick: that is one slam.
 */
public final class MaceSlam {
    /** Game time of each player's last charged swing that has not slammed yet, or of the slam, negative. */
    private static final Map<Player, Long> SWINGS = new WeakHashMap<>();

    private MaceSlam() {}

    public static void swing(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(player.getMainHandItem().getItem() instanceof MaceItem)) return;
        long now = player.level().getGameTime();
        if (player.getAttackStrengthScale(0.5F) > 0.9F && !Long.valueOf(-now).equals(SWINGS.get(player))) SWINGS.put(player, now);
    }

    /** Whether this hit slams. True once for each charged swing. */
    public static boolean slams(LivingEntity attacker) {
        if (!VanillaConfig.MACE_SLAM.get() || !(attacker instanceof Player player) || MaceItem.canSmashAttack(player)) return false;
        long now = player.level().getGameTime();
        return SWINGS.replace(player, now, -now);
    }
}
