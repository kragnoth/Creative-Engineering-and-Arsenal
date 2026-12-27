package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the tracers: where traced rounds stopped, gathered over a tick and sent as one {@link ArsenalNetwork.TraceEnd}
 * per level to the players near any of them. Rounds that just hit a block need it least (the client's copy stops at the
 * same block), but sending every end keeps a trace from ever overshooting what the server saw.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class TracerNet {
    private TracerNet() {}

    /** Players further than this from every end in the batch are not sent it (their trace has long faded or never showed). */
    private static final double RANGE = 192.0;
    private static final Map<ResourceKey<Level>, List<Object[]>> ENDS = new HashMap<>();

    static void ended(ServerLevel level, int id, Vec3 at) {
        if (ArsenalConfig.tracers()) {
            ENDS.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(new Object[] {id, at});
        }
    }

    @SubscribeEvent
    public static void flush(ServerTickEvent.Post event) {
        if (ENDS.isEmpty()) {
            return;
        }
        for (var entry : ENDS.entrySet()) {
            ServerLevel level = event.getServer().getLevel(entry.getKey());
            List<Object[]> list = entry.getValue();
            if (level == null || list.isEmpty()) {
                continue;
            }
            int[] ids = new int[list.size()];
            Vec3[] at = new Vec3[list.size()];
            for (int i = 0; i < ids.length; i++) {
                ids[i] = (Integer) list.get(i)[0];
                at[i] = (Vec3) list.get(i)[1];
            }
            var packet = new ArsenalNetwork.TraceEnd(ids, at);
            for (ServerPlayer p : level.players()) {
                for (Vec3 v : at) {
                    if (p.distanceToSqr(v) < RANGE * RANGE) {
                        PacketDistributor.sendToPlayer(p, packet);
                        break;
                    }
                }
            }
        }
        ENDS.clear();
    }
}
