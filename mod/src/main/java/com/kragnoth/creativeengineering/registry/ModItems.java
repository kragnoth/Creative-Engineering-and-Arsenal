package com.kragnoth.creativeengineering.registry;

import com.kragnoth.creativeengineering.CreativeEngineering;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Items. IDs are save-facing: see dev/SAVE_FORMAT.md before renaming anything. */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreativeEngineering.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, CreativeEngineering.MODID);
    /** The fluid an Oil Can holds. */
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> CAN_FLUID =
            COMPONENTS.registerComponentType("can_fluid", b -> b.persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
                    .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC));
    /** Petroleum byproducts (docs/petroleum-spec.md): paraffin wax (waxes copper like honeycomb, makes candles) and the Oil Can. */
    public static final DeferredItem<com.kragnoth.creativeengineering.content.petroleum.ParaffinWaxItem> PARAFFIN_WAX = ITEMS.registerItem("paraffin_wax", p -> new com.kragnoth.creativeengineering.content.petroleum.ParaffinWaxItem(p));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.petroleum.OilCanItem> OIL_CAN = ITEMS.registerItem("oil_can", p -> new com.kragnoth.creativeengineering.content.petroleum.OilCanItem(p.stacksTo(1)));

    // Tier 1: cementation (press iron + carbon in a basin, then bulk-blast it)
    /** Gunpowder chemistry: sulfur from heavy oil, niter from a niter bed. */
    public static final DeferredItem<Item> SULFUR = ITEMS.registerSimpleItem("sulfur");
    public static final DeferredItem<Item> NITER = ITEMS.registerSimpleItem("niter");
    public static final DeferredItem<Item> CARBON_PACKED_IRON = ITEMS.registerSimpleItem("carbon_packed_iron");
    public static final DeferredItem<Item> BLISTER_STEEL_INGOT = ITEMS.registerSimpleItem("blister_steel_ingot");
    public static final DeferredItem<Item> BLISTER_STEEL_NUGGET = ITEMS.registerSimpleItem("blister_steel_nugget");
    public static final DeferredItem<Item> BLISTER_STEEL_SHEET = ITEMS.registerSimpleItem("blister_steel_sheet");
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BLISTER_STEEL_BLOCK =
            ITEMS.registerSimpleBlockItem(ModBlocks.BLISTER_STEEL_BLOCK);

    // Tier 2: coking
    public static final DeferredItem<Item> COAL_COKE = ITEMS.registerSimpleItem("coal_coke");
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COKE_OVEN_BRICKS =
            ITEMS.registerSimpleBlockItem(ModBlocks.COKE_OVEN_BRICKS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COKE_BLOCK =
            ITEMS.registerSimpleBlockItem(ModBlocks.COKE_BLOCK);

    // Tier 3: blast furnace
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BLAST_FURNACE_BRICKS = ITEMS.registerSimpleBlockItem(ModBlocks.BLAST_FURNACE_BRICKS);
    public static final DeferredItem<Item> CAST_IRON_INGOT = ITEMS.registerSimpleItem("cast_iron_ingot");
    public static final DeferredItem<Item> CAST_IRON_NUGGET = ITEMS.registerSimpleItem("cast_iron_nugget");
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CAST_IRON_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CAST_IRON_BLOCK);
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");
    public static final DeferredItem<Item> STEEL_NUGGET = ITEMS.registerSimpleItem("steel_nugget");
    public static final DeferredItem<Item> STEEL_SHEET = ITEMS.registerSimpleItem("steel_sheet");
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_BLOCK);
    public static final DeferredItem<Item> SLAG = ITEMS.registerSimpleItem("slag");
    // Treated timber
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_PLANKS = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_PLANKS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_STAIRS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_SLAB);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_LOG = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_LOG);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_WOOD = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_WOOD);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TREATED_BEAM = ITEMS.registerSimpleBlockItem(ModBlocks.TREATED_BEAM);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ANDESITE_CAMPFIRE_STAND = ITEMS.registerSimpleBlockItem(ModBlocks.ANDESITE_CAMPFIRE_STAND);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BRASS_CAMPFIRE_STAND = ITEMS.registerSimpleBlockItem(ModBlocks.BRASS_CAMPFIRE_STAND);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> COPPER_CAMPFIRE_STAND = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_CAMPFIRE_STAND);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRIVE_PULLEY = ITEMS.registerSimpleBlockItem(ModBlocks.DRIVE_PULLEY);
    public static final DeferredItem<com.kragnoth.creativeengineering.content.engine.DriveBeltItem> DRIVE_BELT = ITEMS.registerItem("drive_belt",
            p -> new com.kragnoth.creativeengineering.content.engine.DriveBeltItem(p));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.petroleum.SeismicProbeItem> SEISMIC_PROBE = ITEMS.registerItem("seismic_probe",
            p -> new com.kragnoth.creativeengineering.content.petroleum.SeismicProbeItem(p.durability(64)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> PUMPJACK = ITEMS.registerSimpleBlockItem(ModBlocks.PUMPJACK);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BEAM_BEARING = ITEMS.registerSimpleBlockItem(ModBlocks.BEAM_BEARING);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> WELLHEAD = ITEMS.registerSimpleBlockItem(ModBlocks.WELLHEAD);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ASPHALT = ITEMS.registerSimpleBlockItem(ModBlocks.ASPHALT);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ASPHALT_SLAB = ITEMS.registerSimpleBlockItem(ModBlocks.ASPHALT_SLAB);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ASPHALT_STAIRS = ITEMS.registerSimpleBlockItem(ModBlocks.ASPHALT_STAIRS);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> STEEL_PIPE = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_PIPE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TAP = ITEMS.registerSimpleBlockItem(ModBlocks.TAP);
    public static final DeferredItem<com.simibubi.create.content.fluids.tank.FluidTankItem> STEEL_TANK = ITEMS.registerItem("steel_tank",
            p -> new com.simibubi.create.content.fluids.tank.FluidTankItem(ModBlocks.STEEL_TANK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.shared.LayerPlacingBlockItem> DISTILLING_TANK = ITEMS.registerItem("distilling_tank",
            p -> new com.kragnoth.creativeengineering.content.shared.LayerPlacingBlockItem(ModBlocks.DISTILLING_TANK.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.shared.LayerPlacingBlockItem> FERMENTING_VAT = ITEMS.registerItem("fermenting_vat",
            p -> new com.kragnoth.creativeengineering.content.shared.LayerPlacingBlockItem(ModBlocks.FERMENTING_VAT.get(), p.useBlockDescriptionPrefix()));
    // Diesel engine
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DIESEL_CRANKCASE = ITEMS.registerSimpleBlockItem(ModBlocks.DIESEL_CRANKCASE);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DIESEL_CYLINDER = ITEMS.registerSimpleBlockItem(ModBlocks.DIESEL_CYLINDER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DIESEL_FLYWHEEL = ITEMS.registerSimpleBlockItem(ModBlocks.DIESEL_FLYWHEEL);

    // Metalworking: press dies and what they make
    public static final DeferredItem<Item> ROD_DIE = ITEMS.registerSimpleItem("rod_die", p -> p.stacksTo(16));
    public static final DeferredItem<Item> GEAR_DIE = ITEMS.registerSimpleItem("gear_die", p -> p.stacksTo(16));
    public static final DeferredItem<Item> STEEL_ROD = ITEMS.registerSimpleItem("steel_rod");
    public static final DeferredItem<Item> STEEL_GEAR = ITEMS.registerSimpleItem("steel_gear");

    // Blister steel gear: iron < blister steel < diamond. Attack values follow vanilla's iron set.
    public static final DeferredItem<Item> BLISTER_STEEL_SWORD = ITEMS.registerItem("blister_steel_sword",
            p -> new ShearForged.Plain(p.sword(ModTiers.BLISTER_STEEL, 3.0F, -2.4F)));
    public static final DeferredItem<Item> BLISTER_STEEL_PICKAXE = ITEMS.registerItem("blister_steel_pickaxe",
            p -> new ShearForged.Plain(p.pickaxe(ModTiers.BLISTER_STEEL, 1.0F, -2.8F)));
    public static final DeferredItem<AxeItem> BLISTER_STEEL_AXE = ITEMS.registerItem("blister_steel_axe", ShearForged.Axe::new);
    public static final DeferredItem<ShovelItem> BLISTER_STEEL_SHOVEL = ITEMS.registerItem("blister_steel_shovel", ShearForged.Shovel::new);
    public static final DeferredItem<HoeItem> BLISTER_STEEL_HOE = ITEMS.registerItem("blister_steel_hoe", ShearForged.Hoe::new);

    public static final DeferredItem<Item> BLISTER_STEEL_HELMET = armor("blister_steel_helmet", ArmorType.HELMET);
    public static final DeferredItem<Item> BLISTER_STEEL_CHESTPLATE = armor("blister_steel_chestplate", ArmorType.CHESTPLATE);
    public static final DeferredItem<Item> BLISTER_STEEL_LEGGINGS = armor("blister_steel_leggings", ArmorType.LEGGINGS);
    public static final DeferredItem<Item> BLISTER_STEEL_BOOTS = armor("blister_steel_boots", ArmorType.BOOTS);

    private static DeferredItem<Item> armor(String name, ArmorType type) {
        return ITEMS.registerItem(name, p -> new ShearForged.Plain(p.humanoidArmor(ModArmorMaterials.BLISTER_STEEL, type)));
    }

    // ------------------------------------------------------------------------------------------------ drinks
    /**
     * A bottle (250 mB) of each alcoholic drink: fermented drinks give a light buff and a little nausea, distilled
     * spirits a stronger buff and more of it. Drink it like a potion; it leaves the glass bottle.
     */
    public static final java.util.Map<String, DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem>> DRINKS = new java.util.LinkedHashMap<>();
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> HOOCH_BOTTLE = drink("hooch", 1, e(net.minecraft.world.effect.MobEffects.STRENGTH, 1200, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 200, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> WINE_BOTTLE = drink("wine", 2, e(net.minecraft.world.effect.MobEffects.REGENERATION, 200, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 100, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> CIDER_BOTTLE = drink("cider", 2, e(net.minecraft.world.effect.MobEffects.SPEED, 1200, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 100, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> MEAD_BOTTLE = drink("mead", 3, e(net.minecraft.world.effect.MobEffects.ABSORPTION, 2400, 0), e(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 100, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> ALE_BOTTLE = drink("ale", 3, e(net.minecraft.world.effect.MobEffects.HASTE, 1800, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 100, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> VODKA_BOTTLE = drink("vodka", 0, e(net.minecraft.world.effect.MobEffects.RESISTANCE, 1200, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 300, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> BRANDY_BOTTLE = drink("brandy", 0, e(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 1800, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 300, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> WHISKEY_BOTTLE = drink("whiskey", 0, e(net.minecraft.world.effect.MobEffects.STRENGTH, 900, 1), e(net.minecraft.world.effect.MobEffects.NAUSEA, 300, 0));
    public static final DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> APPLEJACK_BOTTLE = drink("applejack", 0, e(net.minecraft.world.effect.MobEffects.SPEED, 900, 1), e(net.minecraft.world.effect.MobEffects.JUMP_BOOST, 900, 0), e(net.minecraft.world.effect.MobEffects.NAUSEA, 300, 0));

    private static java.util.function.Supplier<net.minecraft.world.effect.MobEffectInstance> e(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int amp) {
        return () -> new net.minecraft.world.effect.MobEffectInstance(effect, ticks, amp);
    }

    @SafeVarargs
    private static DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> drink(String fluid, int nutrition,
                                                                                                 java.util.function.Supplier<net.minecraft.world.effect.MobEffectInstance>... effects) {
        DeferredItem<com.kragnoth.creativeengineering.content.drinks.DrinkItem> item = ITEMS.registerItem(fluid + "_bottle", p -> {
            var food = new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationModifier(0.1F).alwaysEdible().build();
            // the drink animation, sound and 32 ticks are vanilla's default drink
            var drink = net.minecraft.world.item.component.Consumables.defaultDrink();
            for (var effect : effects) {
                drink.onConsume(new net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect(effect.get()));
            }
            return new com.kragnoth.creativeengineering.content.drinks.DrinkItem(fluid,
                    p.stacksTo(16).food(food, drink.build()).usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));
        });
        DRINKS.put(fluid, item);
        return item;
    }

    /** Every item, in creative-tab order. */
    public static List<DeferredItem<? extends Item>> tabOrder() {
        return List.of(CARBON_PACKED_IRON, BLISTER_STEEL_NUGGET, BLISTER_STEEL_INGOT, BLISTER_STEEL_SHEET, BLISTER_STEEL_BLOCK,
                BLISTER_STEEL_SWORD, BLISTER_STEEL_PICKAXE, BLISTER_STEEL_AXE, BLISTER_STEEL_SHOVEL, BLISTER_STEEL_HOE,
                BLISTER_STEEL_HELMET, BLISTER_STEEL_CHESTPLATE, BLISTER_STEEL_LEGGINGS, BLISTER_STEEL_BOOTS,
                COKE_OVEN_BRICKS, COAL_COKE, COKE_BLOCK, com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE_BUCKET, com.kragnoth.creativeengineering.registry.ModFluids.PLANT_OIL.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.ETHANOL.bucket, com.kragnoth.creativeengineering.registry.ModFluids.HOOCH.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.WINE.bucket, com.kragnoth.creativeengineering.registry.ModFluids.CIDER.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.MEAD.bucket, com.kragnoth.creativeengineering.registry.ModFluids.ALE.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.VODKA.bucket, com.kragnoth.creativeengineering.registry.ModFluids.BRANDY.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.WHISKEY.bucket, com.kragnoth.creativeengineering.registry.ModFluids.APPLEJACK.bucket,
                HOOCH_BOTTLE, WINE_BOTTLE, CIDER_BOTTLE, MEAD_BOTTLE, ALE_BOTTLE, VODKA_BOTTLE, BRANDY_BOTTLE, WHISKEY_BOTTLE, APPLEJACK_BOTTLE,
                com.kragnoth.creativeengineering.registry.ModFluids.CRUDE_OIL.bucket, com.kragnoth.creativeengineering.registry.ModFluids.DIESEL.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.KEROSENE.bucket, com.kragnoth.creativeengineering.registry.ModFluids.GASOLINE.bucket,
                com.kragnoth.creativeengineering.registry.ModFluids.HEAVY_OIL.bucket, com.kragnoth.creativeengineering.registry.ModFluids.LUBRICANT.bucket,
                PARAFFIN_WAX, SULFUR, NITER, OIL_CAN, ASPHALT, ASPHALT_SLAB, ASPHALT_STAIRS,
                BLAST_FURNACE_BRICKS, CAST_IRON_NUGGET, CAST_IRON_INGOT, CAST_IRON_BLOCK,
                STEEL_NUGGET, STEEL_INGOT, STEEL_SHEET, STEEL_BLOCK, SLAG,
                ROD_DIE, GEAR_DIE, STEEL_ROD, STEEL_GEAR,
                TREATED_LOG, TREATED_WOOD, TREATED_PLANKS, TREATED_STAIRS, TREATED_SLAB, TREATED_BEAM,
                DIESEL_CRANKCASE, DIESEL_CYLINDER, DIESEL_FLYWHEEL, DRIVE_PULLEY, DRIVE_BELT, FERMENTING_VAT, DISTILLING_TANK, TAP, STEEL_PIPE, STEEL_TANK, SEISMIC_PROBE, PUMPJACK, BEAM_BEARING, WELLHEAD,
            ANDESITE_CAMPFIRE_STAND, BRASS_CAMPFIRE_STAND, COPPER_CAMPFIRE_STAND);
    }

    /** Blister steel gear carries a one-line "shear-forged" flavour tooltip. */
    static final class ShearForged {
        private ShearForged() {}

        static void flavour(Consumer<Component> tooltip) {
            tooltip.accept(Component.translatable("tooltip.creativeengineering.shear_forged").withStyle(ChatFormatting.GRAY));
        }

        /** Sword, pickaxe and armour: all they do is in their properties. */
        static final class Plain extends Item {
            Plain(Properties p) { super(p); }
            @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> t, TooltipFlag f) { flavour(t); }
        }
        static final class Axe extends AxeItem {
            Axe(Properties p) { super(ModTiers.BLISTER_STEEL, 6.0F, -3.1F, p); }
            @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> t, TooltipFlag f) { flavour(t); }
        }
        static final class Shovel extends ShovelItem {
            Shovel(Properties p) { super(ModTiers.BLISTER_STEEL, 1.5F, -3.0F, p); }
            @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> t, TooltipFlag f) { flavour(t); }
        }
        static final class Hoe extends HoeItem {
            Hoe(Properties p) { super(ModTiers.BLISTER_STEEL, -2.0F, -1.0F, p); }
            @Override public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> t, TooltipFlag f) { flavour(t); }
        }
    }
}
