package com.kragnoth.creativeengineering.client.engine;

import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_X;
import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_Y;
import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_Z;

import com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.lib.render.CachedBuffers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Fallback when Flywheel instancing is off: draws the rocker the classic way. Skips itself when the visual is active. */
public class CylinderRenderer implements BlockEntityRenderer<DieselCylinderBlockEntity, CylinderRenderer.State> {
    public static class State extends BlockEntityRenderState {
        boolean visualized;
        float yRot, rocker;
    }

    public CylinderRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DieselCylinderBlockEntity be, State state, float pt, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, pt, camera, breaking);
        state.visualized = KineticBlockEntityRenderer.hasVisual(be);
        state.yRot = DieselCylinderBlockEntity.yRot(be.getBlockState());
        state.rocker = be.rockerAngle(pt);
    }

    @Override
    public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.visualized) {
            return;
        }
        CachedBuffers.part(CEPartials.CYLINDER_ROCKER.get())
                .center()
                .rotateYDegrees(state.yRot)
                .rotateXDegrees(45)
                .uncenter()
                .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
                .rotateZDegrees(state.rocker)
                .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
                .light(state.lightCoords)
                .submit(ms, collector);
    }
}
