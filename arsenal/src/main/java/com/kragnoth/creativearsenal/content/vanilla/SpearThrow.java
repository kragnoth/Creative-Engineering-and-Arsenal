package com.kragnoth.creativearsenal.content.vanilla;

import com.kragnoth.creativearsenal.CreativeArsenal;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Sneak and use a spear in the main hand to throw it. Without sneaking it is still vanilla's charge. */
public final class SpearThrow {
    public static final TagKey<Item> THROWABLE = TagKey.create(Registries.ITEM, CreativeArsenal.id("throwable_spears"));
    private static final int COOLDOWN = 20;
    private static final float POWER = 2.5F;

    private SpearThrow() {}

    public static void use(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack spear = event.getItemStack();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || player.isSpectator()
                || !spear.is(THROWABLE) || !VanillaConfig.THROW_SPEARS.get()) return;
        event.setCanceled(true);
        if (player.getCooldowns().isOnCooldown(spear) || spear.nextDamageWillBreak()) {
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.level() instanceof ServerLevel level) hurl(level, player, spear);
    }

    /** As hard as a jab right now: a spear that was just used hits less. */
    private static void hurl(ServerLevel level, Player player, ItemStack spear) {
        float charge = player.getAttackStrengthScale(0.5F);
        double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.2F + charge * charge * 0.8F);
        player.awardStat(Stats.ITEM_USED.get(spear.getItem()));
        player.getCooldowns().addCooldown(spear, COOLDOWN);
        spear.hurtWithoutBreaking(1, player);
        ThrownSpear thrown = Projectile.spawnProjectileFromRotation((world, owner, stack) -> {
            ThrownSpear entity = new ThrownSpear(world, owner, stack);
            entity.setBaseDamage(damage);
            if (player.hasInfiniteMaterials()) entity.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            return entity;
        }, level, spear.consumeAndReturn(1, player), player, 0.0F, POWER, 1.0F);
        player.resetAttackStrengthTicker();
        level.playSound(null, thrown, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
