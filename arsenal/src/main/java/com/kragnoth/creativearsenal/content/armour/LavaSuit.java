package com.kragnoth.creativearsenal.content.armour;

import com.kragnoth.creativearsenal.CreativeArsenal;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Lava suits (the Foundry Plate): any living thing (player, mob, NPC) wearing an item from the
 * creative_arsenal:lava_suit tag in every armour slot takes no damage from lava, fire or hot floors, does not stay
 * alight, moves faster through lava (mixin LivingEntityLavaSuitMixin, config lavaSuitSpeed) and sees further in it
 * (client LavaSuitView, config lavaSuitView). Packs add other suits to the tag.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class LavaSuit {
    private LavaSuit() {}

    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, CreativeArsenal.id("lava_suit"));
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static boolean wearsFull(LivingEntity e) {
        for (EquipmentSlot s : SLOTS) {
            if (!e.getItemBySlot(s).is(TAG)) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void noBurns(LivingIncomingDamageEvent event) {
        LivingEntity e = event.getEntity();
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && wearsFull(e)) {
            event.setCanceled(true);
            e.clearFire();
        }
    }
}
