package com.kragnoth.creativearsenal.registry;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.SuitArmorItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The ten armour suits (docs/arsenal-spec.md "Armour suits"), kitbashed by tools/stylekit/armour_kit.py from the picks
 * in dev/armour/suits.json. Each is an ArmorMaterial plus four items; the worn model is built from
 * assets/creative_arsenal/armour/<suit>.json (client/armour/SuitModels), set bonuses come from the datapack
 * (data/creative_arsenal/arsenal/armour_sets/<suit>.json, content/armour/ArmourSets).
 */
public final class ModSuits {
    private ModSuits() {}

    /** defence helmet / chest / legs / boots, toughness, knockback resistance, enchantability, durability factor. */
    public record Spec(String id, int head, int chest, int legs, int feet, float toughness, float knockback, int enchant,
            int durability, Holder<SoundEvent> sound, TagKey<Item> repair, Rarity rarity) {}

    private static TagKey<Item> tag(String t) {
        return TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.parse(t));
    }

    public static final List<Spec> SPECS = List.of(
            // the ladder: one suit per gun tier
            new Spec("scrapwright_rig", 1, 4, 3, 1, 0.0F, 0.0F, 12, 12, SoundEvents.ARMOR_EQUIP_CHAIN, tag("c:ingots/iron"), Rarity.COMMON),
            new Spec("prospectors_kit", 2, 4, 4, 1, 0.0F, 0.0F, 18, 15, SoundEvents.ARMOR_EQUIP_GOLD, tag("c:ingots/brass"), Rarity.COMMON),
            new Spec("millwright_harness", 2, 5, 5, 2, 1.0F, 0.0F, 15, 20, SoundEvents.ARMOR_EQUIP_IRON, tag("c:ingots/blister_steel"), Rarity.UNCOMMON),
            new Spec("foundry_plate", 3, 8, 6, 3, 2.5F, 0.15F, 9, 30, SoundEvents.ARMOR_EQUIP_NETHERITE, tag("c:ingots/steel"), Rarity.RARE),
            new Spec("refinery_hazard_suit", 3, 7, 6, 3, 2.0F, 0.05F, 12, 28, SoundEvents.ARMOR_EQUIP_IRON, tag("c:ingots/steel"), Rarity.RARE),
            // specialists
            new Spec("salvage_diver", 2, 5, 4, 2, 1.0F, 0.0F, 12, 18, SoundEvents.ARMOR_EQUIP_TURTLE, tag("c:ingots/brass"), Rarity.UNCOMMON),
            new Spec("trench_kit", 2, 6, 5, 2, 1.0F, 0.0F, 14, 22, SoundEvents.ARMOR_EQUIP_IRON, tag("c:ingots/blister_steel"), Rarity.UNCOMMON),
            new Spec("fogwalker", 3, 7, 6, 3, 2.0F, 0.0F, 20, 30, SoundEvents.ARMOR_EQUIP_LEATHER, tag("c:ingots/steel"), Rarity.EPIC),
            // relics
            new Spec("penitents_cage", 3, 8, 6, 3, 3.0F, 0.1F, 22, 33, SoundEvents.ARMOR_EQUIP_CHAIN, tag("creative_arsenal:repairs_penitents_cage"), Rarity.EPIC),
            new Spec("night_choir", 3, 7, 6, 3, 3.0F, 0.0F, 25, 33, SoundEvents.ARMOR_EQUIP_NETHERITE, tag("creative_arsenal:repairs_night_choir"), Rarity.EPIC));

    /** Suits whose pieces survive lava and fire as items (like netherite); the immunity itself is the
     *  creative_arsenal:lava_suit tag (content/armour/LavaSuit). */
    public static final java.util.Set<String> FIREPROOF = java.util.Set.of("foundry_plate");

    private static Item.Properties fireproof(String suit, Item.Properties p) {
        return FIREPROOF.contains(suit) ? p.fireResistant() : p;
    }

    public static final Map<String, ArmorMaterial> MATERIALS = new LinkedHashMap<>();
    public static final Map<String, List<DeferredItem<SuitArmorItem>>> ITEMS = new LinkedHashMap<>();
    private static final String[] PIECE = {"helmet", "chestplate", "leggings", "boots"};
    private static final ArmorType[] TYPE = {ArmorType.HELMET, ArmorType.CHESTPLATE, ArmorType.LEGGINGS, ArmorType.BOOTS};

    static {
        for (Spec s : SPECS) {
            var mat = new ArmorMaterial(s.durability(), Map.of(ArmorType.HELMET, s.head(), ArmorType.CHESTPLATE, s.chest(),
                    ArmorType.LEGGINGS, s.legs(), ArmorType.BOOTS, s.feet(), ArmorType.BODY, s.chest()),
                    s.enchant(), s.sound(), s.toughness(), s.knockback(), s.repair(),
                    ResourceKey.create(EquipmentAssets.ROOT_ID, CreativeArsenal.id(s.id())));
            MATERIALS.put(s.id(), mat);
            List<DeferredItem<SuitArmorItem>> items = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                ArmorType type = TYPE[i];
                items.add(ModArsenal.ITEMS.registerItem(s.id() + "_" + PIECE[i],
                        p -> new SuitArmorItem(s.id(), fireproof(s.id(), p.humanoidArmor(mat, type).rarity(s.rarity())))));
            }
            ITEMS.put(s.id(), items);
        }
    }

    // ---- undersuits (worn in Curios' body slot) and the cloths they and the armour recipes use
    /** One undersuit per cloth; "shroud" is the relic one (end city loot only). */
    public static final String[] CLOTHS = {"leather", "canvas", "olive", "oilskin", "quilted", "rubber", "dark", "sackcloth", "shroud"};
    public static final Map<String, DeferredItem<com.kragnoth.creativearsenal.content.armour.UndersuitItem>> UNDERSUITS = new LinkedHashMap<>();
    public static final DeferredItem<Item> CANVAS = ModArsenal.ITEMS.registerSimpleItem("canvas");
    public static final DeferredItem<Item> OILSKIN = ModArsenal.ITEMS.registerSimpleItem("oilskin");
    public static final DeferredItem<Item> RUBBER_SHEET = ModArsenal.ITEMS.registerSimpleItem("rubber_sheet");
    /** Transitional item of the armour assembly lines. */
    public static final DeferredItem<Item> INCOMPLETE_ARMOUR = ModArsenal.ITEMS.registerItem("incomplete_armour", p -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(p.stacksTo(1)));

    static {
        for (String cloth : CLOTHS) {
            UNDERSUITS.put(cloth, ModArsenal.ITEMS.registerItem(cloth + "_undersuit", p -> new com.kragnoth.creativearsenal.content.armour.UndersuitItem(
                    cloth, p.stacksTo(1).rarity(cloth.equals("shroud") ? Rarity.EPIC : Rarity.COMMON))));
        }
    }

    /** Loads the class (registers everything); called from ModArsenal.register before the registers are attached. */
    public static void init() {}

    public static List<DeferredItem<? extends Item>> tabOrder() {
        List<DeferredItem<? extends Item>> out = new ArrayList<>();
        ITEMS.values().forEach(out::addAll);
        out.addAll(UNDERSUITS.values());
        out.add(CANVAS);
        out.add(OILSKIN);
        out.add(RUBBER_SHEET);
        return out;
    }
}
