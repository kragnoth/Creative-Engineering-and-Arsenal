package com.kragnoth.creativeengineering.client.engine;

import com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.KineticRenderState;
import com.simibubi.create.content.kinetics.chainConveyor.ChainRenderer;
import com.simibubi.create.foundation.lib.render.CachedBuffers;
import com.simibubi.create.foundation.lib.render.SuperByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Flywheel / Drive Sprocket renderer (0.11.2, Kragnoth: "the belts are a bit stretchy... use Create's chains?").
 * The wheels spin as instanced visuals (this renderer's super is the fallback when instancing is off). The flywheel end
 * also draws the Drive Chain every frame with Create's own chain-conveyor chain (ChainRenderer:
 * vanilla chain texture on crossed strips, repeating, so it never stretches), laid along the loop round both wheels
 * and running at the wheels' surface speed. Cosmetic: it passes through blocks.
 */
public class DriveBeltRenderer extends KineticBlockEntityRenderer<BeltWheelBlockEntity> {
    public DriveBeltRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    /** One straight piece of chain: its start and turn (block space), how far round the loop it starts and how long it is (blocks). */
    private record Run(Vector3f from, Quaternionf turn, float start, float length) {}

    /** What a chain's shape depends on: the way to the other wheel in the wheel plane (pixels) and both radii. */
    private record Shape(boolean alongX, float ow, float oy, float r1, float r2) {}

    /** A chain this frame: its pieces and how far the links have moved (blocks). */
    private record Chain(List<Run> runs, float shift) {}

    /** Shapes drawn so far. A world has a handful; the renderer and this map are new after every resource reload. */
    private final Map<Shape, List<Run>> shapes = new HashMap<>();

    public static class State extends KineticRenderState {
        final List<Chain> chains = new ArrayList<>();
        @Nullable BlockStateModelPart wheel;
        boolean big, alongX;
    }

    @Override
    public KineticRenderState createRenderState() {
        return new State();
    }

    /** The wheel is a partial turned onto the block's axis, drawn in {@link #submit}. */
    @Override
    protected void extractModel(BeltWheelBlockEntity be, KineticRenderState kinetic) {
        State state = (State) kinetic;
        state.renderBlockModel = false;
        state.big = be.isBig();
        state.alongX = BeltWheelBlockEntity.axis(be.getBlockState()) == Direction.Axis.X;
        state.wheel = (state.big ? CEPartials.FLYWHEEL : AllPartialModels.COGWHEEL).get();
    }

    @Override
    public void extractRenderState(BeltWheelBlockEntity be, KineticRenderState kinetic, float pt, Vec3 camera,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(be, kinetic, pt, camera, breaking);
        State state = (State) kinetic;
        state.chains.clear();
        for (BlockPos pp : be.partners()) {
            BeltWheelBlockEntity other = be.partnerAt(pp);
            if (other == null || be.getBlockPos().compareTo(pp) > 0) {
                continue;   // each chain is drawn by one end: the lower position
            }
            BlockPos partner = other.getBlockPos();
            boolean alongX = state.alongX;
            // offset to the other wheel in the wheel plane (w across the axis, y up), pixels
            float ow = (alongX ? partner.getZ() - be.getBlockPos().getZ() : partner.getX() - be.getBlockPos().getX()) * 16F;
            float oy = (partner.getY() - be.getBlockPos().getY()) * 16F;
            float r1 = be.chainRadius();
            List<Run> runs = shapes.computeIfAbsent(new Shape(alongX, ow, oy, r1, other.chainRadius()), DriveBeltRenderer::runs);

            // chain travel (px along the loop) = this wheel's surface travel. Create turns a wheel by +angle about the
            // positive axis; in this plane that is clockwise for X and anticlockwise for Z, and the loop is walked clockwise
            // round this wheel (a rotation keeps that). Same clock as the wheels, so the links stay in the teeth.
            double angle = getRenderTime(be.getLevel(), pt) * be.getSpeed() * 3.0 / 10 / 180 * Math.PI;
            double sigma = alongX ? -1 : 1, walk = -1;
            double travel = sigma * walk * angle * r1;
            state.chains.add(new Chain(runs, (float) (((travel % 16) + 16) % 16) / 16F));
        }
    }

    private static List<Run> runs(Shape shape) {
        float dist = (float) Math.hypot(shape.ow, shape.oy), uw = shape.ow / dist, uy = shape.oy / dist;
        List<float[]> loop = loop(shape.r1, shape.r2, dist);
        for (float[] p : loop) {   // the loop is built with the other wheel straight "up": turn it to point at it
            float w = p[0], y = p[1];
            p[0] = uy * w + uw * y;
            p[1] = -uw * w + uy * y;
        }
        List<Run> out = new ArrayList<>();
        float pos = 0;
        for (int i = 0; i < loop.size(); i++) {
            float[] a = loop.get(i), b = loop.get((i + 1) % loop.size());
            float len = (float) Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (len < 1e-3F) {
                continue;
            }
            Vector3f from = toBlock(a[0], a[1], shape.alongX), dir = toBlock(b[0], b[1], shape.alongX).sub(from).normalize();
            out.add(new Run(from, new Quaternionf().rotationTo(0, 1, 0, dir.x, dir.y, dir.z), pos / 16F, len / 16F));
            pos += len;
        }
        return List.copyOf(out);
    }

    @Override
    public void submit(KineticRenderState kinetic, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
        State state = (State) kinetic;
        if (!state.visualized) {
            SuperByteBuffer wheel = CachedBuffers.part(state.wheel)
                    .light(state.lightCoords).color(state.tint)
                    .rotateCentered(state.angle, state.axis);
            if (state.big) {   // flywheel model is built along X
                if (!state.alongX) {
                    wheel.rotateCentered(AngleHelper.rad(90), Direction.UP);
                }
            } else if (state.alongX) {   // sprocket = Create's small cogwheel, modelled upright (Y): lay it onto the block's axis
                wheel.rotateCentered(AngleHelper.rad(-90), Direction.SOUTH);
            } else {
                wheel.rotateCentered(AngleHelper.rad(90), Direction.EAST);
            }
            wheel.submit(ms, collector);
        }
        for (Chain chain : state.chains) {
            for (Run run : chain.runs) {
                ms.pushPose();
                ms.translate(run.from.x, run.from.y, run.from.z);
                ms.mulPose(run.turn);
                ChainRenderer.submit(ms, collector, run.start - chain.shift, run.length, state.lightCoords, state.lightCoords, false);
                ms.popPose();
            }
        }
    }

    private static Vector3f toBlock(float w, float y, boolean alongX) {
        float bw = 0.5F + w / 16, by = 0.5F + y / 16;
        return alongX ? new Vector3f(0.5F, by, bw) : new Vector3f(bw, by, 0.5F);
    }

    /**
     * The chain as a closed loop in the wheel plane, in pixels from this wheel's centre, with the other wheel at
     * (0, dy) above it: wrap round this wheel's far side, straight run, wrap round the other's far side, straight run
     * back. Each point is {w, y, normal w, normal y}; the caller turns it toward the real other wheel.
     */
    static List<float[]> loop(float r1, float r2, float dy) {
        float s = Math.signum(dy), ny = (r1 - r2) / dy, nw = (float) Math.sqrt(Math.max(0, 1 - ny * ny));
        double aPlus = Math.atan2(ny, nw), aMinus = Math.atan2(ny, -nw);
        double away = Math.atan2(-s, 0), toward = Math.atan2(s, 0);
        List<float[]> pts = new ArrayList<>();
        arc(pts, 0, 0, r1, aPlus, aMinus, away, r1 > 12 ? 24 : 10);
        arc(pts, 0, dy, r2, aMinus, aPlus, toward, r2 > 12 ? 24 : 10);
        return pts;
    }

    private static void arc(List<float[]> pts, float cw, float cy, float r, double from, double to, double via, int steps) {
        double span = norm(to - from), viaSpan = norm(via - from);
        if (viaSpan > span) {
            span -= 2 * Math.PI;   // go the other way round, through 'via'
        }
        for (int i = 0; i <= steps; i++) {
            double a = from + span * i / steps;
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            pts.add(new float[]{cw + r * cos, cy + r * sin, cos, sin});
        }
    }

    private static double norm(double a) {
        a %= 2 * Math.PI;
        return a < 0 ? a + 2 * Math.PI : a;
    }

    /** Chained wheels reach into other sections; an unchained one is still culled by its box. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(BeltWheelBlockEntity be) {
        AABB box = new AABB(be.getBlockPos()).inflate(1.5);
        for (BlockPos p : be.partners()) {
            box = box.minmax(new AABB(p).inflate(1.5));
        }
        return box;
    }
}
