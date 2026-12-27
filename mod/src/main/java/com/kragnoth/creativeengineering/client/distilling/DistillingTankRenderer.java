package com.kragnoth.creativeengineering.client.distilling;

import com.kragnoth.creativeengineering.client.engine.CEPartials;
import com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity;
import com.kragnoth.creativeengineering.content.distilling.Plumbing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.lib.render.CachedBuffers;
import java.util.List;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Fallback when Flywheel instancing is off: draws the same dressing as DistillingTankVisual. */
public class DistillingTankRenderer implements BlockEntityRenderer<DistillingTankBlockEntity, DistillingTankRenderer.State> {
    public static class State extends BlockEntityRenderState {
        List<Plumbing.Part> parts = List.of();
    }

    public DistillingTankRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DistillingTankBlockEntity be, State state, float pt, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, pt, camera, breaking);
        state.parts = KineticBlockEntityRenderer.hasVisual(be) ? List.of() : be.greebles();
    }

    @Override
    public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Plumbing.Part p : state.parts) {
            var model = CEPartials.STILL.get(p.model());
            if (model != null) {
                CachedBuffers.part(model.get()).rotateCentered(AngleHelper.rad(-p.yRot()), Direction.UP)
                        .light(state.lightCoords).submit(ms, collector);
            }
        }
    }
}
