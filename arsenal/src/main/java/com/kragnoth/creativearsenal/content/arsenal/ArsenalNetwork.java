package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Arsenal packets: the Reload key (client to server); shots, trace ends and relic arcs (server to nearby clients). */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class ArsenalNetwork {
    private ArsenalNetwork() {}

    /** Most entries per packet. Both sides keep to it: anything written but not read makes the client drop the connection. */
    private static final int MAX_ROUNDS = 64, MAX_ENDS = 4096, MAX_POINTS = 32;

    /** "Reload the gun in my main hand." */
    public record Reload() implements CustomPacketPayload {
        public static final Type<Reload> TYPE = new Type<>(CreativeArsenal.id("reload"));
        public static final StreamCodec<ByteBuf, Reload> CODEC = StreamCodec.unit(new Reload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * A trigger pull's traced rounds (balls and heavy rounds), sent once: the client flies its own copy of each with the
     * server's physics and draws a glowing ribbon (client/arsenal/TracerRenderer). {@code gun} picks the style
     * (assets/creative_arsenal/arsenal/tracers.json, by gun, else by {@code report}); {@code muzzle} is where the
     * shot visibly leaves the gun (GunItem.gunMuzzle); {@code sparse}: shotgun pellets; {@code heavy}: piercing rounds.
     */
    public record Shot(int shooter, Identifier gun, byte report, boolean sparse, boolean heavy, Vec3 muzzle, float converge, int[] ids, Vec3[] from, Vec3[] velocity)
            implements CustomPacketPayload {
        public static final Type<Shot> TYPE = new Type<>(CreativeArsenal.id("shot"));
        public static final StreamCodec<FriendlyByteBuf, Shot> CODEC = StreamCodec.of(
                (buf, t) -> {
                    buf.writeVarInt(t.shooter);
                    buf.writeIdentifier(t.gun);
                    buf.writeByte(t.report).writeBoolean(t.sparse).writeBoolean(t.heavy);
                    writeVec(buf, t.muzzle);
                    buf.writeFloat(t.converge);
                    int n = Math.min(t.ids.length, MAX_ROUNDS);
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        buf.writeVarInt(t.ids[i]);
                        writeVec(buf, t.from[i]);
                        buf.writeFloat((float) t.velocity[i].x).writeFloat((float) t.velocity[i].y).writeFloat((float) t.velocity[i].z);
                    }
                },
                buf -> {
                    int shooter = buf.readVarInt();
                    Identifier gun = buf.readIdentifier();
                    byte report = buf.readByte();
                    boolean sparse = buf.readBoolean(), heavy = buf.readBoolean();
                    Vec3 muzzle = readVec(buf);
                    float converge = buf.readFloat();
                    int n = Math.min(buf.readVarInt(), MAX_ROUNDS);
                    int[] ids = new int[n];
                    Vec3[] from = new Vec3[n], vel = new Vec3[n];
                    for (int i = 0; i < n; i++) {
                        ids[i] = buf.readVarInt();
                        from[i] = readVec(buf);
                        vel[i] = new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat());
                    }
                    return new Shot(shooter, gun, report, sparse, heavy, muzzle, converge, ids, from, vel);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Rounds that stopped this server tick, batched: the client cuts each trace exactly where its round ended. */
    public record TraceEnd(int[] ids, Vec3[] at) implements CustomPacketPayload {
        public static final Type<TraceEnd> TYPE = new Type<>(CreativeArsenal.id("trace_end"));
        public static final StreamCodec<FriendlyByteBuf, TraceEnd> CODEC = StreamCodec.of(
                (buf, t) -> {
                    int n = Math.min(t.ids.length, MAX_ENDS);
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        buf.writeVarInt(t.ids[i]);
                        writeVec(buf, t.at[i]);
                    }
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), MAX_ENDS);
                    int[] ids = new int[n];
                    Vec3[] at = new Vec3[n];
                    for (int i = 0; i < n; i++) {
                        ids[i] = buf.readVarInt();
                        at[i] = readVec(buf);
                    }
                    return new TraceEnd(ids, at);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** A relic arc (Lightning Fork): a bolt drawn through these points in order, lingering a moment. */
    public record Arc(Vec3[] points) implements CustomPacketPayload {
        public static final Type<Arc> TYPE = new Type<>(CreativeArsenal.id("arc"));
        public static final StreamCodec<FriendlyByteBuf, Arc> CODEC = StreamCodec.of(
                (buf, t) -> {
                    int n = Math.min(t.points.length, MAX_POINTS);
                    buf.writeVarInt(n);
                    for (int i = 0; i < n; i++) {
                        writeVec(buf, t.points[i]);
                    }
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), MAX_POINTS);
                    Vec3[] pts = new Vec3[n];
                    for (int i = 0; i < n; i++) {
                        pts[i] = readVec(buf);
                    }
                    return new Arc(pts);
                });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static void writeVec(FriendlyByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x).writeDouble(v.y).writeDouble(v.z);
    }

    private static Vec3 readVec(FriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Reload.TYPE, Reload.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            Player p = ctx.player();
            if (p.getMainHandItem().getItem() instanceof GunItem) {
                GunItem.startReload(p, p.getMainHandItem());
            }
        }));
        // the handlers only run on a client, so the client class is never loaded on a dedicated server
        registrar.playToClient(Shot.TYPE, Shot.CODEC, (msg, ctx) -> ctx.enqueueWork(
                () -> com.kragnoth.creativearsenal.client.arsenal.TracerRenderer.shot(msg)));
        registrar.playToClient(TraceEnd.TYPE, TraceEnd.CODEC, (msg, ctx) -> ctx.enqueueWork(
                () -> com.kragnoth.creativearsenal.client.arsenal.TracerRenderer.ended(msg)));
        registrar.playToClient(GunData.Sync.TYPE, GunData.Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(msg::apply));
        registrar.playToClient(Arc.TYPE, Arc.CODEC, (msg, ctx) -> ctx.enqueueWork(
                () -> com.kragnoth.creativearsenal.client.arsenal.TracerRenderer.arc(msg)));
    }
}
