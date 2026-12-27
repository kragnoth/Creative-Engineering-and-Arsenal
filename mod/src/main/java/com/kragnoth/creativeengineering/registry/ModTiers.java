package com.kragnoth.creativeengineering.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/** Tool materials (docs/steelworks-spec.md 6a). */
public final class ModTiers {
    private ModTiers() {}

    /** What repairs blister steel tools and armour. */
    static final TagKey<Item> BLISTER_STEEL_INGOTS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "ingots/blister_steel"));

    /**
     * Blister steel: between iron and diamond, shear-forged edge tools. Mines at iron level.
     * Iron is 250 uses / 6.0 speed / +2.0 damage / 14 enchantability; diamond 1561 / 8.0 / +3.0 / 10.
     */
    public static final ToolMaterial BLISTER_STEEL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL,
            500, 6.5F, 2.5F, 12, BLISTER_STEEL_INGOTS);
}
