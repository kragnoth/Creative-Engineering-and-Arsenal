package com.kragnoth.creativeengineering.client.ct;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.client.storage.SteelPipeModel;
import com.kragnoth.creativeengineering.registry.ModBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankModel;
import com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour;
import com.simibubi.create.foundation.model.CTBlockStateModel;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Wraps every blockstate model of the furnace bricks in Create's connected texture model and gives the steel pipe and tank Create's own models. */
@EventBusSubscriber(modid = CreativeEngineering.MODID, value = Dist.CLIENT)
public final class CEConnectedTextures {
    private CEConnectedTextures() {}

    @SubscribeEvent
    static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        connect(models, ModBlocks.COKE_OVEN_BRICKS.get(), new FurnaceCTBehaviour("coke_oven_bricks"));
        connect(models, ModBlocks.BLAST_FURNACE_BRICKS.get(), new FurnaceCTBehaviour("blast_furnace_bricks"));
        connect(models, ModBlocks.FERMENTING_VAT.get(), new VatCTBehaviour());
        connect(models, ModBlocks.DISTILLING_TANK.get(), new VatCTBehaviour("vat_tank"));
        // steel pipe: arms / rims / drains drawn like Create's pipe, in steel
        wrap(models, ModBlocks.STEEL_PIPE.get(), m -> m instanceof SteelPipeModel ? m : new SteelPipeModel(m));
        // steel storage tank: Create's own tank model on the steel sheets
        wrap(models, ModBlocks.STEEL_TANK.get(), m -> m instanceof FluidTankModel ? m : new FluidTankModel(m,
                VatCTBehaviour.shift("vat_tank"), VatCTBehaviour.shift("vat_tank_top"), VatCTBehaviour.shift("vat_tank_inner")));
    }

    private static void connect(Map<BlockState, BlockStateModel> models, Block block, ConnectedTextureBehaviour behaviour) {
        wrap(models, block, m -> m instanceof CTBlockStateModel ? m : new CTBlockStateModel(m, behaviour));
    }

    private static void wrap(Map<BlockState, BlockStateModel> models, Block block, UnaryOperator<BlockStateModel> wrapper) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            models.computeIfPresent(state, (s, model) -> wrapper.apply(model));
        }
    }
}
