package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Bullet tracers, muzzle flashes and relic arcs, drawn as glowing geometry (no particles). The server sends one
 * {@link ArsenalNetwork.Shot} per trigger pull; each traced round is flown here with the server's own physics (move by
 * velocity, then velocity x 0.99 and 0.012 gravity; 60 ticks), stopped at the first block it meets, and cut exactly
 * where the server says it ended ({@link ArsenalNetwork.TraceEnd}). Each round is a camera-facing ribbon: a soft wide
 * glow fading from head to tail plus a thin bright core, added onto the scene so crossing streaks brighten. The round
 * flies from the eye so it hits the crosshair; the drawn streak runs from the gun's muzzle and meets it where the
 * crosshair's line hits (see streak: the FPS-standard split of eye trace for hits, muzzle for the visual). Bolt styles (Lightning Fork, its arcs) are jagged lightning along the whole path that re-kinks
 * every two ticks, then stays and flickers for a moment after it lands. Looks: {@link TracerStyles} (tracers.json).
 * Written from scratch (Scorched Guns and Iron's Artifice read for the idea only).
 */
public final class TracerRenderer {
    private TracerRenderer() {}

    /** Physics of traced rounds; must match BulletEntity (BALL / PIERCE). */
    private static final double DRAG = 0.99, GRAVITY = 0.012;
    private static final int LIFE = 60;
    /** Nothing is drawn nearer the camera than this; it fades in over the next block and a half. */
    private static final double NEAR = 0.8, NEAR_FADE = 1.5;
    private static final int MAX_TRACES = 512;

    private static final class Trace {
        final ArsenalNetwork.Shot shot;
        final TracerStyles.Style style;
        final Vec3 offset;          // gun muzzle minus true spawn point, faded out by the aim point (streak)
        final long seed;
        Vec3 pos, prev, vel;
        double travelled;
        int age, endAge = -1;
        final List<Vec3> path = new ArrayList<>();   // bolt styles: every point it passed through

        final Vec3 origin;          // where the round really started (the shooter's eye)

        Trace(ArsenalNetwork.Shot shot, TracerStyles.Style style, Vec3 from, Vec3 vel, long seed) {
            this.shot = shot;
            this.style = style;
            this.origin = from;
            this.offset = shot.muzzle().subtract(from);
            this.pos = this.prev = from;
            this.vel = vel;
            this.seed = seed;
            path.add(shot.muzzle());
        }

        boolean ended() {
            return endAge >= 0;
        }

        void end(Vec3 at) {
            if (!ended()) {
                prev = pos;
                pos = at;
                endAge = 0;
                path.add(at);
            } else if (endAge == 0) {
                pos = at;               // the server's exact end wins over our own block stop
                path.set(path.size() - 1, at);
            }
        }

        int fadeTicks() {
            return style.bolt() ? style.linger() : Math.max(1, style.fade());
        }
    }

    private record Bolt(Vec3[] points, TracerStyles.Style style, long seed, int[] age) {}

    private record Flash(Vec3 at, Vec3 dir, TracerStyles.Style style, long seed, int[] age) {}

    private static final Map<Integer, Trace> TRACES = new HashMap<>();
    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static final List<Flash> FLASHES = new ArrayList<>();
    private static final Random RANDOM = new Random();

    // ---- packets

    public static void shot(ArsenalNetwork.Shot shot) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && shot.shooter() == mc.player.getId() && mc.options.getCameraType().isFirstPerson()) {
            // our own shot in first person: the gun is drawn close to the camera, so start there, not at the
            // third-person muzzle the server worked out
            var cam = mc.gameRenderer.getMainCamera();
            Vec3 fp = com.kragnoth.creativearsenal.content.arsenal.GunItem.firstPersonMuzzle(mc.player, cam.position(),
                    mc.player.getLookAngle());
            shot = new ArsenalNetwork.Shot(shot.shooter(), shot.gun(), shot.report(), shot.sparse(), shot.heavy(), fp, shot.converge(), shot.ids(),
                    shot.from(), shot.velocity());
        }
        String report = GunStats.Report.values()[Math.floorMod(shot.report(), GunStats.Report.values().length)].name().toUpperCase(Locale.ROOT);
        TracerStyles.Style style = TracerStyles.forShot(shot.gun(), report, shot.sparse(), shot.heavy());
        for (int i = 0; i < shot.ids().length && TRACES.size() < MAX_TRACES; i++) {
            TRACES.put(shot.ids()[i], new Trace(shot, style, shot.from()[i], shot.velocity()[i], RANDOM.nextLong()));
        }
        if (style.flashTicks() > 0 && shot.ids().length > 0) {
            FLASHES.add(new Flash(shot.muzzle(), shot.velocity()[0].normalize(), TracerStyles.forShot(shot.gun(), report, false, false),
                    RANDOM.nextLong(), new int[] {0}));
        }
    }

    public static void ended(ArsenalNetwork.TraceEnd end) {
        for (int i = 0; i < end.ids().length; i++) {
            Trace t = TRACES.get(end.ids()[i]);
            if (t != null) {
                t.end(end.at()[i]);
            }
        }
    }

    public static void arc(ArsenalNetwork.Arc arc) {
        if (arc.points().length > 1) {
            BOLTS.add(new Bolt(arc.points(), TracerStyles.named("arc"), RANDOM.nextLong(), new int[] {0}));
        }
    }

    // ---- flight

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = mc.level;
            if (level == null) {
                TRACES.clear();
                BOLTS.clear();
                FLASHES.clear();
                return;
            }
            if (mc.isPaused()) {
                return;
            }
            for (Iterator<Trace> it = TRACES.values().iterator(); it.hasNext(); ) {
                Trace t = it.next();
                t.age++;
                if (t.ended()) {
                    t.prev = t.pos;
                    if (++t.endAge > t.fadeTicks()) {
                        it.remove();
                    }
                    continue;
                }
                Vec3 next = t.pos.add(t.vel);
                HitResult hit = level.clip(new ClipContext(t.pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                t.prev = t.pos;
                if (hit.getType() != HitResult.Type.MISS) {
                    t.travelled += t.pos.distanceTo(hit.getLocation());
                    t.pos = hit.getLocation();
                    t.endAge = 0;
                    t.path.add(t.pos);
                    continue;
                }
                t.travelled += t.vel.length();
                t.pos = next;
                t.vel = t.vel.scale(DRAG).add(0, -GRAVITY, 0);
                t.path.add(t.pos);
                if (t.age > LIFE) {
                    t.endAge = 0;
                }
            }
            BOLTS.removeIf(b -> ++b.age()[0] > b.style().linger());
            FLASHES.removeIf(f -> ++f.age()[0] > f.style().flashTicks());
        }

        @SubscribeEvent
        public static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
            if (TRACES.isEmpty() && BOLTS.isEmpty() && FLASHES.isEmpty()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
            PoseStack pose = event.getPoseStack();
            var buffers = mc.renderBuffers().bufferSource();
            VertexConsumer out = buffers.getBuffer(TracerRenderType.GLOW);
            Matrix4f m = pose.last().pose();
            Draw d = new Draw(out, m, cam, NEAR, NEAR_FADE);
            for (Trace t : TRACES.values()) {
                if (t.style.bolt()) {
                    boltTrace(d, t, partial);
                } else {
                    streak(d, t, partial);
                }
            }
            for (Bolt b : BOLTS) {
                float life = (b.age()[0] + partial) / Math.max(1, b.style().linger());
                bolt(d, List.of(b.points()), b.style(), b.seed() + b.age()[0] / 2, flicker(b.seed(), b.age()[0], life));
            }
            Draw close = new Draw(out, m, cam, 0.35, 0.35);   // flashes may sit just past the first-person gun
            for (Flash f : FLASHES) {
                flash(close, f, partial);
            }
            buffers.endBatch(TracerRenderType.GLOW);
        }
    }

    // ---- drawing

    /**
     * A streak, drawn the way Source draws tracers (UTIL_Tracer from the muzzle attachment to the end of the eye
     * trace) and Quake 3 its rail trail (from the muzzle point): the round really flies from the eye along the
     * crosshair, and the drawn streak runs from the gun's muzzle and converges on the round exactly where the
     * crosshair's line hits (the server's aim trace, {@code converge} blocks out). The muzzle offset fades with
     * distance flown, not time: the drawn line is the straight muzzle-to-aim-point line, moving only forward, never
     * drawn behind the muzzle. Shrinks away once the round stops.
     */
    private static void streak(Draw d, Trace t, float partial) {
        Vec3 dir = t.vel.lengthSqr() > 1.0E-6 ? t.vel.normalize() : new Vec3(0, 0, 1);
        Vec3 headTrue = t.ended() ? t.pos : t.prev.lerp(t.pos, partial);
        double s = headTrue.subtract(t.origin).dot(dir);
        double conv = Math.max(t.offset.length() + 1.0, t.shot.converge());
        double len = Math.min(t.style.length(), s);
        float fade = 1.0F;
        if (t.ended()) {
            float p = Math.min(1.0F, (t.endAge + partial) / t.fadeTicks());
            len *= 1.0 - p;
            fade = 1.0F - p * p;
        }
        if (len < 0.02) {
            return;
        }
        Vec3 head = headTrue.add(t.offset.scale(Math.max(0.0, 1.0 - s / conv)));
        Vec3 tailTrue = headTrue.subtract(dir.scale(len));
        Vec3 tail = tailTrue.add(t.offset.scale(Math.max(0.0, 1.0 - (s - len) / conv)));
        var st = t.style;
        d.ribbon(tail, head, st.width(), st.glowTail(), st.glowHead(), fade);
        d.ribbon(tail.lerp(head, 0.35), head, st.coreWidth(), transparent(st.core()), st.core(), fade);
    }

    /** A bolt-style round: lightning along the whole path so far; after it lands, the whole bolt stays and flickers. */
    private static void boltTrace(Draw d, Trace t, float partial) {
        List<Vec3> pts = new ArrayList<>(t.path);
        if (!t.ended()) {
            pts.add(t.prev.lerp(t.pos, partial));
        }
        float alpha = 1.0F;
        if (t.ended()) {
            alpha = flicker(t.seed, t.endAge, (t.endAge + partial) / Math.max(1, t.style.linger()));
        }
        bolt(d, pts, t.style, t.seed + t.age / 2, alpha);
    }

    /** Lightning through points: kinked every 'segment' blocks by up to 'jitter', with a few short forks. */
    private static void bolt(Draw d, List<Vec3> points, TracerStyles.Style s, long seed, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        Random r = new Random(seed);
        List<Vec3> path = new ArrayList<>();
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i), b = points.get(i + 1);
            int n = Math.max(1, (int) Math.ceil(a.distanceTo(b) / Math.max(0.1F, s.segment())));
            for (int k = 0; k < n; k++) {
                Vec3 p = a.lerp(b, k / (double) n);
                boolean anchor = k == 0;
                path.add(anchor ? p : p.add(kink(r, s.jitter())));
            }
        }
        path.add(points.get(points.size() - 1));
        for (int i = 0; i + 1 < path.size(); i++) {
            d.ribbon(path.get(i), path.get(i + 1), s.width(), s.glowHead(), s.glowTail(), alpha);
            d.ribbon(path.get(i), path.get(i + 1), s.coreWidth(), s.core(), s.core(), alpha);
        }
        for (int f = 0; f < s.branches() && path.size() > 3; f++) {   // forks off the main bolt
            int at = 1 + r.nextInt(path.size() - 2);
            Vec3 from = path.get(at);
            Vec3 along = path.get(at + 1).subtract(from);
            for (int k = 0; k < 2; k++) {
                Vec3 to = from.add(along.scale(0.7)).add(kink(r, s.jitter() * 1.6F));
                d.ribbon(from, to, s.width() * 0.6F, s.glowHead(), transparent(s.glowTail()), alpha * 0.8F);
                d.ribbon(from, to, s.coreWidth() * 0.6F, s.core(), transparent(s.core()), alpha * 0.8F);
                from = to;
            }
        }
    }

    /** A muzzle flash: a short burst of crossed glowing blades along the shot and round it. */
    private static void flash(Draw d, Flash f, float partial) {
        var s = f.style();
        float p = (f.age()[0] + partial) / Math.max(1, s.flashTicks());
        float a = Math.max(0.0F, 1.0F - p);
        if (a <= 0.0F) {
            return;
        }
        Random r = new Random(f.seed());
        float size = s.flashSize() * (0.8F + 0.4F * r.nextFloat());
        Vec3 c = f.at();
        d.ribbon(c, c.add(f.dir().scale(size * 1.4)), size * 0.5F, s.flashColour(), transparent(s.flashColour()), a);
        Vec3 side = f.dir().cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(f.dir()).normalize();
        double turn = r.nextDouble() * Math.PI;
        for (int k = 0; k < 3; k++) {
            double ang = turn + k * Math.PI / 3;
            Vec3 spoke = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang))).scale(size * 0.6);
            d.ribbon(c.subtract(spoke), c.add(spoke), size * 0.18F, s.flashColour(), s.flashColour(), a * 0.8F);
        }
    }

    /** Lightning's flash-and-flicker: full at first, then stuttering on and off as it fades. */
    private static float flicker(long seed, int age, float life) {
        if (life >= 1.0F) {
            return 0.0F;
        }
        float base = 1.0F - life * life;
        boolean dark = age > 2 && new Random(seed ^ (age * 0x9E3779B97F4A7C15L)).nextFloat() < 0.35F;
        return dark ? base * 0.25F : base;
    }

    private static Vec3 kink(Random r, float j) {
        return new Vec3((r.nextFloat() - 0.5F) * 2 * j, (r.nextFloat() - 0.5F) * 2 * j, (r.nextFloat() - 0.5F) * 2 * j);
    }

    private static float[] transparent(float[] c) {
        return new float[] {c[0], c[1], c[2], 0.0F};
    }

    /** Quad output: ribbons face the camera; anything right at the camera fades out. */
    private record Draw(VertexConsumer out, Matrix4f m, Vec3 cam, double near, double nearFade) {
        void ribbon(Vec3 a, Vec3 b, float width, float[] ca, float[] cb, float alpha) {
            Vec3 along = b.subtract(a);
            if (along.lengthSqr() < 1.0E-8) {
                return;
            }
            Vec3 mid = a.add(b).scale(0.5);
            Vec3 side = along.cross(cam.subtract(mid));
            if (side.lengthSqr() < 1.0E-8) {
                return;
            }
            side = side.normalize().scale(width / 2.0F);
            float na = near(a) * alpha, nb = near(b) * alpha;
            vertex(a.subtract(side), ca, na);
            vertex(a.add(side), ca, na);
            vertex(b.add(side), cb, nb);
            vertex(b.subtract(side), cb, nb);
        }

        private float near(Vec3 p) {
            double dist = p.distanceTo(cam);
            return (float) Math.max(0.0, Math.min(1.0, (dist - near) / nearFade));
        }

        private void vertex(Vec3 p, float[] c, float a) {
            out.addVertex(m, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(c[0], c[1], c[2], c[3] * a);
        }
    }
}
