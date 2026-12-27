package com.kragnoth.creativeengineering.client.petroleum;

import com.kragnoth.creativeengineering.client.engine.CEPartials;
import com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticRenderState;
import com.simibubi.create.foundation.lib.render.CachedBuffers;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Fallback when Flywheel instancing is off: Create's shaft plus the cranks. */
public class PumpjackRenderer extends KineticBlockEntityRenderer<PumpjackBlockEntity> {
    public static class State extends KineticRenderState {
        Direction facing = Direction.SOUTH;
        float crank, throwPx;
    }

    public PumpjackRenderer(BlockEntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public KineticRenderState createRenderState() {
        return new State();
    }

    @Override
    protected BlockState getRenderedBlockState(PumpjackBlockEntity be) {
        return shaft(getRotationAxisOf(be));
    }

    @Override
    public void extractRenderState(PumpjackBlockEntity be, KineticRenderState kinetic, float pt, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, kinetic, pt, camera, breaking);
        if (kinetic.visualized) {
            return;
        }
        State state = (State) kinetic;
        var rig = be.rig();
        state.facing = be.facing();
        state.crank = be.crankAngle(pt);
        state.throwPx = rig == null ? 4 : rig.crankR();
    }

    @Override
    public void submit(KineticRenderState kinetic, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
        if (kinetic.visualized) {
            return;
        }
        super.submit(kinetic, ms, collector, camera);
        State state = (State) kinetic;
        ms.pushPose();
        PumpjackPoser.crank(TransformStack.of(ms), state.facing, state.crank, state.throwPx);
        CachedBuffers.part(CEPartials.PUMPJACK_CRANK.get()).light(state.lightCoords).submit(ms, collector);
        ms.popPose();
    }

    /** The cranks swing past the block. */
    @Override
    public AABB getRenderBoundingBox(PumpjackBlockEntity be) {
        return be.createRenderBoundingBox();
    }
}
