package com.kragnoth.creativeengineering.client.petroleum;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.petroleum.ProbeGuide;
import com.simibubi.create.foundation.lib.outliner.Outliner;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The Seismic Probe's guide: a line along the ground with chevrons and an arrowhead, in Create's outliner like the track
 * placement preview. It ends at the vein's rough distance or at the first chunk this client doesn't have, whichever
 * comes first, and only ever reads chunks that are already here.
 */
@EventBusSubscriber(modid = CreativeEngineering.MODID, value = Dist.CLIENT)
public final class ProbeGuideRenderer {
    private ProbeGuideRenderer() {}

    private static final int TICKS = 200, STEP = 2, CHEVRON = 8, GROW = 4;
    private static final int COLOUR = 0xF2B84B;
    private static final double HOVER = 0.2;

    @Nullable
    private static ProbeGuide guide;
    @Nullable
    private static Level shownIn;
    private static int age;

    public static void show(ProbeGuide g) {
        guide = g.distance() > 0 ? g : null;   // 0: standing on the vein, so clear the old line
        shownIn = Minecraft.getInstance().level;
        age = 0;
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (guide == null) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null || level != shownIn || age > TICKS) {
            guide = null;
            shownIn = null;
            return;
        }
        if (!Minecraft.getInstance().isPaused()) {
            age++;
        }
        draw(level, guide, Math.min(guide.distance(), age * GROW));
    }

    private static void draw(Level level, ProbeGuide g, int length) {
        double dx = Mth.cos(g.heading()), dz = Mth.sin(g.heading());
        double x0 = g.from().getX() + 0.5, z0 = g.from().getZ() + 0.5;
        // thumped in a cave: keep the line at that level instead of up on the surface
        Double start = ground(level, x0, z0);
        Double flat = start != null && start > g.from().getY() + 4 ? (Double) (g.from().getY() + 1.0) : null;
        Vec3 prev = null, before = null;
        for (int d = 0; d <= length; d += STEP) {
            double x = x0 + dx * d, z = z0 + dz * d;
            Double y = ground(level, x, z);
            if (y == null) {
                break;   // the edge of the loaded chunks
            }
            Vec3 at = new Vec3(x, (flat != null ? flat : y) + HOVER, z);
            if (prev != null) {
                line("probe_line_" + d, prev, at);
                if (d > STEP && (d - STEP) % CHEVRON == 0) {   // one step behind, so none sits under the arrowhead
                    arrow("probe_chevron_" + d, prev, dx, dz, 0.6);
                }
            }
            before = prev;
            prev = at;
        }
        if (before != null) {
            arrow("probe_head", prev.add(dx * 0.5, 0, dz * 0.5), dx, dz, 1.4);
        }
    }

    private static void arrow(String key, Vec3 tip, double dx, double dz, double size) {
        Vec3 back = tip.subtract(dx * size, 0, dz * size), side = new Vec3(-dz * size, 0, dx * size);
        line(key + "_l", tip, back.add(side));
        line(key + "_r", tip, back.subtract(side));
    }

    private static void line(String key, Vec3 a, Vec3 b) {
        Outliner.getInstance().showLine(key, a, b).colored(COLOUR).disableLineNormals().lineWidth(1 / 8F);
    }

    /** Top of the ground here, looking through trees; null where the chunk isn't loaded on this client. */
    @Nullable
    private static Double ground(Level level, double x, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(bx), SectionPos.blockToSectionCoord(bz));
        if (chunk == null) {
            return null;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(bx, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, bx & 15, bz & 15), bz);
        for (int i = 0; i < 48 && p.getY() > level.getMinY(); i++, p.move(0, -1, 0)) {
            BlockState s = chunk.getBlockState(p);
            boolean tree = s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS);
            if (!tree && (s.blocksMotion() || !s.getFluidState().isEmpty())) {
                break;
            }
        }
        return p.getY() + 1.0;
    }
}
