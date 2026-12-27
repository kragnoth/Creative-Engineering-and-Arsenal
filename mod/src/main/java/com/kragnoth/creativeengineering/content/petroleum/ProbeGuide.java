package com.kragnoth.creativeengineering.content.petroleum;

import com.kragnoth.creativeengineering.CreativeEngineering;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Server to the player who thumped: draw a guide line from here towards the nearest vein (Kragnoth, 2026-12-25). Carries
 * the heading and the same rough distance the probe's message gives, not the vein's position. The client stops the line
 * at the edge of its loaded chunks (client/petroleum/ProbeGuideRenderer); nothing here loads a chunk.
 *
 * @param from     the block that was thumped
 * @param heading  radians, atan2(dz, dx)
 * @param distance blocks, rounded to 8; 0 when this chunk has the vein (clears an earlier line)
 */
public record ProbeGuide(BlockPos from, float heading, int distance) implements CustomPacketPayload {
    public static final Type<ProbeGuide> TYPE = new Type<>(CreativeEngineering.id("probe_guide"));
    public static final StreamCodec<ByteBuf, ProbeGuide> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ProbeGuide::from,
            ByteBufCodecs.FLOAT, ProbeGuide::heading,
            ByteBufCodecs.VAR_INT, ProbeGuide::distance,
            ProbeGuide::new);

    public static ProbeGuide found(BlockPos from) {
        return new ProbeGuide(from, 0, 0);
    }

    public static ProbeGuide towards(BlockPos from, ChunkPos vein) {
        int dx = vein.getMiddleBlockX() - from.getX(), dz = vein.getMiddleBlockZ() - from.getZ();
        int rough = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 8) * 8;
        return new ProbeGuide(from, (float) Math.atan2(dz, dx), Math.max(8, rough));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = CreativeEngineering.MODID)
    static final class Network {
        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            // the handler only runs on a client, so the client class is never loaded on a dedicated server
            event.registrar("1").playToClient(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(
                    () -> com.kragnoth.creativeengineering.client.petroleum.ProbeGuideRenderer.show(msg)));
        }
    }
}
