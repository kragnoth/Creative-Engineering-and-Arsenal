package com.kragnoth.creativeengineering.client.petroleum;

import com.kragnoth.creativeengineering.client.engine.CEPartials;
import com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlockEntity;
import com.kragnoth.creativeengineering.content.petroleum.PumpjackRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels.Partial;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.lib.render.CachedBuffers;
import dev.engine_room.flywheel.lib.transform.PoseTransformStack;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Fallback when Flywheel instancing is off: the bearing's beam and linkage, drawn the classic way. */
public class BeamBearingRenderer implements BlockEntityRenderer<BeamBearingBlockEntity, BeamBearingRenderer.State> {
    public static class State extends BlockEntityRenderState {
        /** Null when the Flywheel visual draws the beam. */
        @Nullable PumpjackRig rig;
        PumpjackRig.@Nullable Pose pose;
        Direction facing = Direction.SOUTH;
    }

    public BeamBearingRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BeamBearingBlockEntity be, State state, float pt, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, state, pt, camera, breaking);
        state.rig = null;
        state.pose = null;
        if (KineticBlockEntityRenderer.hasVisual(be)) {
            return;
        }
        PumpjackRig rig = be.rig();
        state.rig = rig;
        state.pose = rig.pose(be.crankAngle(rig, pt));
        state.facing = be.facing();
    }

    @Override
    public void submit(State state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
        PumpjackRig rig = state.rig;
        PumpjackRig.Pose p = state.pose;
        if (rig == null || p == null) {
            return;
        }
        Direction f = state.facing;
        int light = state.lightCoords;
        float s = rig.headScale();
        draw(CEPartials.PUMPJACK_SADDLE, light, ms, collector, t -> PumpjackPoser.onBeam(t, f, p, 0, 0, 1));
        for (int i = 0; i < rig.a() + rig.b(); i++) {
            float dz = -16 * rig.a() + 16 * i;
            draw(CEPartials.PUMPJACK_BEAM, light, ms, collector, t -> PumpjackPoser.beamPiece(t, f, p, dz, rig.beamScale()));
        }
        draw(CEPartials.PUMPJACK_HORSEHEAD, light, ms, collector, t -> PumpjackPoser.onBeam(t, f, p, -6 * s, 16 * rig.b(), s));
        draw(CEPartials.PUMPJACK_EQUALIZER, light, ms, collector, t -> PumpjackPoser.onBeam(t, f, p, 0, -16 * rig.a(), 1));
        if (rig.gearbox() != null) {
            for (float x : PumpjackPoser.PITMAN_X) {
                bar(CEPartials.PUMPJACK_PITMAN, light, ms, collector, f, x, p.pinY(), p.pinZ(), p.rearY(), p.rearZ());
            }
        }
        if (rig.well() != null) {
            float z = 8 + 16 * rig.b(), top = PumpjackPoser.rodTop(p);
            bar(CEPartials.PUMPJACK_ROD, light, ms, collector, f, 8, p.rodBottom(), z, top, z);
            draw(CEPartials.PUMPJACK_BRIDLE, light, ms, collector,
                    t -> PumpjackPoser.face(t, f).translate(0, top * PumpjackPoser.P, z * PumpjackPoser.P));
        }
    }

    /** A pitman arm or the rod: as many 16 px segments as its length needs. */
    private static void bar(Partial part, int light, PoseStack ms, SubmitNodeCollector collector, Direction f, float x,
            float y0, float z0, float y1, float z1) {
        int n = PumpjackPoser.segments(y0, z0, y1, z1);
        for (int i = 0; i < n; i++) {
            int segment = i;
            draw(part, light, ms, collector, t -> PumpjackPoser.segment(t, f, x, y0, z0, y1, z1, segment, n));
        }
    }

    private static void draw(Partial part, int light, PoseStack ms, SubmitNodeCollector collector, Consumer<PoseTransformStack> pose) {
        ms.pushPose();
        pose.accept(TransformStack.of(ms));
        CachedBuffers.part(part.get()).light(light).submit(ms, collector);
        ms.popPose();
    }

    /** Beam ends, cranks and rod reach far past the block. */
    @Override
    public AABB getRenderBoundingBox(BeamBearingBlockEntity be) {
        return be.createRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
