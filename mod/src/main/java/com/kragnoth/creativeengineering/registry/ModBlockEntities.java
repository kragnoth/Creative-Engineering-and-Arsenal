package com.kragnoth.creativeengineering.registry;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity;
import com.kragnoth.creativeengineering.content.cokeoven.CokeOvenBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    private ModBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreativeEngineering.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CokeOvenBlockEntity>> COKE_OVEN =
            BLOCK_ENTITIES.register("coke_oven", () -> new BlockEntityType<>(
                    (pos, state) -> new CokeOvenBlockEntity(ModBlockEntities.COKE_OVEN.get(), pos, state),
                    ModBlocks.COKE_OVEN_BRICKS.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlastFurnaceBlockEntity>> BLAST_FURNACE =
            BLOCK_ENTITIES.register("blast_furnace", () -> new BlockEntityType<>(
                    (pos, state) -> new BlastFurnaceBlockEntity(ModBlockEntities.BLAST_FURNACE.get(), pos, state),
                    ModBlocks.BLAST_FURNACE_BRICKS.get()));


    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity>> DIESEL_ENGINE =
            BLOCK_ENTITIES.register("diesel_engine", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity(ModBlockEntities.DIESEL_ENGINE.get(), pos, state),
                    ModBlocks.DIESEL_CRANKCASE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity>> STEEL_PIPE =
            BLOCK_ENTITIES.register("steel_pipe", () -> new BlockEntityType<>(
                    (pos, state) -> new com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity(ModBlockEntities.STEEL_PIPE.get(), pos, state),
                    ModBlocks.STEEL_PIPE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.distilling.TapBlockEntity>> TAP =
            BLOCK_ENTITIES.register("tap", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.distilling.TapBlockEntity(ModBlockEntities.TAP.get(), pos, state),
                    ModBlocks.TAP.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.storage.SteelTankBlockEntity>> STEEL_TANK =
            BLOCK_ENTITIES.register("steel_tank", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.storage.SteelTankBlockEntity(ModBlockEntities.STEEL_TANK.get(), pos, state),
                    ModBlocks.STEEL_TANK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity>> DISTILLING_TANK =
            BLOCK_ENTITIES.register("distilling_tank", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity(ModBlockEntities.DISTILLING_TANK.get(), pos, state),
                    ModBlocks.DISTILLING_TANK.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity>> FERMENTING_VAT =
            BLOCK_ENTITIES.register("fermenting_vat", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity(ModBlockEntities.FERMENTING_VAT.get(), pos, state),
                    ModBlocks.FERMENTING_VAT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity>> DIESEL_CYLINDER =
            BLOCK_ENTITIES.register("diesel_cylinder", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity(ModBlockEntities.DIESEL_CYLINDER.get(), pos, state),
                    ModBlocks.DIESEL_CYLINDER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.engine.FlywheelBlockEntity>> DIESEL_FLYWHEEL =
            BLOCK_ENTITIES.register("diesel_flywheel", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.engine.FlywheelBlockEntity(ModBlockEntities.DIESEL_FLYWHEEL.get(), pos, state),
                    ModBlocks.DIESEL_FLYWHEEL.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.engine.DrivePulleyBlockEntity>> DRIVE_PULLEY =
            BLOCK_ENTITIES.register("drive_pulley", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.engine.DrivePulleyBlockEntity(ModBlockEntities.DRIVE_PULLEY.get(), pos, state),
                    ModBlocks.DRIVE_PULLEY.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity>> PUMPJACK =
            BLOCK_ENTITIES.register("pumpjack", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity(ModBlockEntities.PUMPJACK.get(), pos, state),
                    ModBlocks.PUMPJACK.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlockEntity>> BEAM_BEARING =
            BLOCK_ENTITIES.register("walking_beam_bearing", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlockEntity(ModBlockEntities.BEAM_BEARING.get(), pos, state),
                    ModBlocks.BEAM_BEARING.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity>> WELLHEAD =
            BLOCK_ENTITIES.register("wellhead", () -> new BlockEntityType<>(
                    (pos, state) -> new com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity(ModBlockEntities.WELLHEAD.get(), pos, state),
                    ModBlocks.WELLHEAD.get()));

    /** Same compact view on every face and on the side-less query (spec section 0, tarbound-compat T1/T5). */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, COKE_OVEN.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, COKE_OVEN.get(), (be, side) -> be.automationFluids());
        event.registerBlockEntity(Capabilities.Item.BLOCK, BLAST_FURNACE.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.Item.BLOCK, FERMENTING_VAT.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, DIESEL_ENGINE.get(), (be, side) -> be.sideFluids(side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, FERMENTING_VAT.get(), (be, side) -> be.automationFluids());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, DISTILLING_TANK.get(), (be, side) -> be.automationFluids());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, STEEL_TANK.get(), (be, side) -> be.capability());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TAP.get(), (be, side) -> be.frontHandler(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, DISTILLING_TANK.get(), (be, side) -> be.automationItems());
        // the Wellhead: drain-only, every face (pipes connect anywhere; it pushes into them by itself)
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, WELLHEAD.get(), (be, side) -> be.output());
        // the Oil Can holds 1 B of lubricant: a Spout fills it, it can be dipped in any tank
        event.registerItem(Capabilities.Fluid.ITEM, (stack, ctx) -> com.kragnoth.creativeengineering.content.petroleum.OilCanItem.handler(ctx),
                ModItems.OIL_CAN.get());
    }
}
