package com.kragnoth.creativeengineering.registry;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlock;
import com.kragnoth.creativeengineering.content.cokeoven.CokeOvenBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocks. IDs are save-facing: see dev/SAVE_FORMAT.md before renaming anything. */
public final class ModBlocks {
    private ModBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreativeEngineering.MODID);

    /** Tier 1 storage block. Same toughness as a block of iron. */
    public static final DeferredBlock<Block> BLISTER_STEEL_BLOCK = BLOCKS.registerSimpleBlock("blister_steel_block", () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL));

    /** Tier 2: forms a coke oven with its neighbours (1-3 wide, 1-3 tall). Smokes while working, embers while heated. */
    public static final DeferredBlock<CokeOvenBlock> COKE_OVEN_BRICKS = BLOCKS.registerBlock("coke_oven_bricks", p -> new CokeOvenBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .requiresCorrectToolForDrops()
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.STONE));

    /** Tier 3: stacks into a blast furnace (1-3 wide, up to 6 tall). Cast iron without air, steel with fans blowing in. */
    public static final DeferredBlock<BlastFurnaceBlock> BLAST_FURNACE_BRICKS = BLOCKS.registerBlock("blast_furnace_bricks", p -> new BlastFurnaceBlock(p), () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY)
                    .requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.DEEPSLATE_BRICKS));
    // Creosote-treated timber (coke-oven creosote, applied with a Spout or a bucket)
    public static final DeferredBlock<Block> TREATED_PLANKS = BLOCKS.registerSimpleBlock("treated_planks", () -> BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(2.5F, 4.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> TREATED_STAIRS = BLOCKS.registerBlock("treated_stairs", p -> new net.minecraft.world.level.block.StairBlock(TREATED_PLANKS.get().defaultBlockState(),
                    p), () -> BlockBehaviour.Properties.ofFullCopy(TREATED_PLANKS.get()));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> TREATED_SLAB = BLOCKS.registerBlock("treated_slab", p -> new net.minecraft.world.level.block.SlabBlock(p), () -> BlockBehaviour.Properties.ofFullCopy(TREATED_PLANKS.get()));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> TREATED_LOG = BLOCKS.registerBlock("treated_log", p -> new net.minecraft.world.level.block.RotatedPillarBlock(p), () -> BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .strength(2.5F, 4.0F).sound(SoundType.WOOD));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> TREATED_WOOD = BLOCKS.registerBlock("treated_wood", p -> new net.minecraft.world.level.block.RotatedPillarBlock(p), () -> BlockBehaviour.Properties.ofFullCopy(TREATED_LOG.get()));
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.timber.TreatedBeamBlock> TREATED_BEAM = BLOCKS.registerBlock("treated_beam", p -> new com.kragnoth.creativeengineering.content.timber.TreatedBeamBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_BROWN).strength(2.5F, 5.0F).sound(SoundType.WOOD).noOcclusion());

    // Module 1, diesel engine (docs/engines-spec.md)
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock> DIESEL_CRANKCASE = BLOCKS.registerBlock("diesel_crankcase", p -> new com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock(p), () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(4.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock> DIESEL_CYLINDER = BLOCKS.registerBlock("diesel_cylinder", p -> new com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock(p), () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(4.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion());
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.engine.DieselFlywheelBlock> DIESEL_FLYWHEEL = BLOCKS.registerBlock("diesel_flywheel", p -> new com.kragnoth.creativeengineering.content.engine.DieselFlywheelBlock(p), () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(4.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion());

    /** Drive Pulley: small end of a Drive Belt from the flywheel (4x speed). */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.engine.DrivePulleyBlock> DRIVE_PULLEY = BLOCKS.registerBlock("drive_pulley", p -> new com.kragnoth.creativeengineering.content.engine.DrivePulleyBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion());

    /** Campfire Stands: Create scaffolding frames holding a campfire (passive heat on a full block). */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.heat.CampfireStandBlock> ANDESITE_CAMPFIRE_STAND = stand("andesite", MapColor.STONE);
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.heat.CampfireStandBlock> BRASS_CAMPFIRE_STAND = stand("brass", MapColor.TERRACOTTA_YELLOW);
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.heat.CampfireStandBlock> COPPER_CAMPFIRE_STAND = stand("copper", MapColor.COLOR_ORANGE);

    private static DeferredBlock<com.kragnoth.creativeengineering.content.heat.CampfireStandBlock> stand(String metal, MapColor color) {
        return BLOCKS.registerBlock(metal + "_campfire_stand", com.kragnoth.creativeengineering.content.heat.CampfireStandBlock::new,
                () -> BlockBehaviour.Properties.of().mapColor(color).strength(2F, 6F).sound(SoundType.SCAFFOLDING).noOcclusion()
                        .lightLevel(com.kragnoth.creativeengineering.content.heat.CampfireStandBlock::light));
    }

    /** Chemistry: Distilling Tank (docs/distilling-spec.md). */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.distilling.DistillingTankBlock> DISTILLING_TANK = BLOCKS.registerBlock("distilling_tank", p -> new com.kragnoth.creativeengineering.content.distilling.DistillingTankBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE).requiresCorrectToolForDrops().strength(2.5F, 6.0F).sound(SoundType.COPPER).noOcclusion());

    /** Steel Pipe (Create's pipe, steel, no window) and the Distilling Tank's Tap. */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.storage.SteelPipeBlock> STEEL_PIPE = BLOCKS.registerBlock("steel_pipe", p -> new com.kragnoth.creativeengineering.content.storage.SteelPipeBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).forceSolidOn().strength(1.5F).sound(SoundType.COPPER).noOcclusion());
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.distilling.TapBlock> TAP = BLOCKS.registerBlock("tap", p -> new com.kragnoth.creativeengineering.content.distilling.TapBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD).strength(1.5F).sound(SoundType.COPPER).noOcclusion());

    /** Steel Storage Tank: Create's fluid tank in the Distilling Tank's steel (content/storage). */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.storage.SteelTankBlock> STEEL_TANK = BLOCKS.registerBlock("steel_tank", p -> new com.kragnoth.creativeengineering.content.storage.SteelTankBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> true));

    /** Chemistry: Fermenting Vat (docs/fermentation-spec.md). */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlock> FERMENTING_VAT = BLOCKS.registerBlock("fermenting_vat", p -> new com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlock(p), () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(2.5F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion());

    /** Petroleum (docs/petroleum-spec.md): the Pumpjack's Crank Gearbox, Walking Beam Bearing (on a built column) and the Wellhead: separate blocks. */
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.petroleum.PumpjackBlock> PUMPJACK = BLOCKS.registerBlock("pumpjack",
            p -> new com.kragnoth.creativeengineering.content.petroleum.PumpjackBlock(p), ModBlocks::pumpjackProps);
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlock> BEAM_BEARING = BLOCKS.registerBlock("walking_beam_bearing",
            p -> new com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlock(p), ModBlocks::pumpjackProps);
    public static final DeferredBlock<com.kragnoth.creativeengineering.content.petroleum.WellheadBlock> WELLHEAD = BLOCKS.registerBlock("wellhead",
            p -> new com.kragnoth.creativeengineering.content.petroleum.WellheadBlock(p), ModBlocks::pumpjackProps);

    /** Asphalt (heavy oil + gravel + sand, heated mixing): a road surface you move faster on (docs/petroleum-spec.md). */
    public static final float ASPHALT_SPEED = 1.25F;
    public static final DeferredBlock<Block> ASPHALT = BLOCKS.registerBlock("asphalt",
            p -> new Block(p), ModBlocks::asphaltProps);
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> ASPHALT_SLAB = BLOCKS.registerBlock("asphalt_slab",
            p -> new net.minecraft.world.level.block.SlabBlock(p), ModBlocks::asphaltProps);
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> ASPHALT_STAIRS = BLOCKS.registerBlock("asphalt_stairs",
            p -> new net.minecraft.world.level.block.StairBlock(ASPHALT.get().defaultBlockState(), p), ModBlocks::asphaltProps);

    private static BlockBehaviour.Properties asphaltProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(1.5F, 6.0F)
                .sound(SoundType.STONE).speedFactor(ASPHALT_SPEED);
    }

    private static BlockBehaviour.Properties pumpjackProps() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(3.5F, 6.0F)
                .sound(SoundType.NETHERITE_BLOCK).noOcclusion();
    }

    public static final DeferredBlock<Block> CAST_IRON_BLOCK = BLOCKS.registerSimpleBlock("cast_iron_block", () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL));
    public static final DeferredBlock<Block> STEEL_BLOCK = BLOCKS.registerSimpleBlock("steel_block", () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).requiresCorrectToolForDrops().strength(6.0F, 7.0F).sound(SoundType.METAL));

    public static final DeferredBlock<Block> COKE_BLOCK = BLOCKS.registerSimpleBlock("coke_block", () -> BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.STONE));
}
