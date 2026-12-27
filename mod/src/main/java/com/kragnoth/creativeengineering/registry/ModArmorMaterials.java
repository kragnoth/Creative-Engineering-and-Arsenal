package com.kragnoth.creativeengineering.registry;

import com.kragnoth.creativeengineering.CreativeEngineering;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;

/**
 * Armour materials of the ordinary armour (docs/steelworks-spec.md 6a); the suits' are in ModSuits. Worn look:
 * assets/creativeengineering/equipment/<name>.json and textures/entity/equipment/humanoid*&#47;<name>.png
 */
public final class ModArmorMaterials {
    private ModArmorMaterials() {}

    /** Blister steel: 17 total defence (iron 15, diamond 20), toughness 1. Durability factor 22 (iron 15, diamond 33). */
    public static final int BLISTER_STEEL_DURABILITY = 22;

    public static final ArmorMaterial BLISTER_STEEL = new ArmorMaterial(BLISTER_STEEL_DURABILITY,
            Map.of(ArmorType.BOOTS, 2, ArmorType.LEGGINGS, 6, ArmorType.CHESTPLATE, 7, ArmorType.HELMET, 2, ArmorType.BODY, 6),
            10, SoundEvents.ARMOR_EQUIP_IRON, 1.0F, 0.0F, ModTiers.BLISTER_STEEL_INGOTS,
            ResourceKey.create(EquipmentAssets.ROOT_ID, CreativeEngineering.id("blister_steel")));
}
