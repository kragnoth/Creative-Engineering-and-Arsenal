package com.kragnoth.creativeengineering.client.engine;

import com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticRenderState;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Fallback (no Flywheel instancing): spins only the crankshaft partial, not the whole crankcase. */
public class CrankshaftRenderer extends KineticBlockEntityRenderer<DieselEngineBlockEntity> {
    public CrankshaftRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void extractModel(DieselEngineBlockEntity be, KineticRenderState state) {
        state.renderBlockModel = false;
        state.partial = CEPartials.CRANKSHAFT.get();
        // built along X: as modelled is SOUTH for submitPartial, EAST is a quarter turn about Y (onto Z)
        boolean z = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z;
        state.partialFacing = z ? Direction.EAST : Direction.SOUTH;
    }
}
