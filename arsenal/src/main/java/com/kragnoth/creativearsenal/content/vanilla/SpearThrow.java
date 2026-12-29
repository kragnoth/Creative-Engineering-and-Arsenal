package com.kragnoth.creativearsenal.content.vanilla;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Sneak and hold use with a spear in the main hand to aim it, let go to throw, like a trident. Let go early and it stays.
 * Without sneaking it is still vanilla's charge. The spear itself carries a mark while it is aimed, so that everybody sees the raised arm.
 */
public final class SpearThrow {
    public static final TagKey<Item> THROWABLE = TagKey.create(Registries.ITEM, CreativeArsenal.id("throwable_spears"));
    /** As long as an item can be held in use. */
    public static final int USE_DURATION = 72000;
    private static final float POWER = TridentItem.PROJECTILE_SHOOT_POWER;

    private SpearThrow() {}

    public static boolean aimed(ItemStack stack) {
        return stack.has(ModArsenal.AIMED.get());
    }

    public static void use(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack spear = event.getItemStack();
        if (!spear.is(THROWABLE) || player.isUsingItem()) return;
        spear.remove(ModArsenal.AIMED.get());
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || player.isSpectator()
                || !VanillaConfig.THROW_SPEARS.get() || player.getCooldowns().isOnCooldown(spear)) return;
        event.setCanceled(true);
        if (spear.nextDamageWillBreak()) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        spear.set(ModArsenal.AIMED.get(), Unit.INSTANCE);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        event.setCancellationResult(InteractionResult.CONSUME);
    }

    public static void release(LivingEntityUseItemEvent.Stop event) {
        ItemStack spear = event.getItem();
        if (!aimed(spear)) return;
        event.setCanceled(true);
        spear.remove(ModArsenal.AIMED.get());
        if (USE_DURATION - event.getDuration() < TridentItem.THROW_THRESHOLD_TIME || spear.nextDamageWillBreak()) return;
        if (event.getEntity() instanceof Player player && player.level() instanceof ServerLevel level) hurl(level, player, spear);
    }

    /** As hard as a fully charged jab. */
    private static void hurl(ServerLevel level, Player player, ItemStack spear) {
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        player.awardStat(Stats.ITEM_USED.get(spear.getItem()));
        spear.hurtWithoutBreaking(1, player);
        ThrownSpear thrown = Projectile.spawnProjectileFromRotation((world, owner, stack) -> {
            ThrownSpear entity = new ThrownSpear(world, owner, stack);
            entity.setBaseDamage(damage);
            if (player.hasInfiniteMaterials()) entity.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            return entity;
        }, level, spear.consumeAndReturn(1, player), player, 0.0F, POWER, 1.0F);
        level.playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
