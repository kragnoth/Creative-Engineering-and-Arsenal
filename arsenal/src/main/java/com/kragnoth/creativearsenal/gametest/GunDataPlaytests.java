package com.kragnoth.creativearsenal.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.content.arsenal.GunStatsJson;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Gun stats going to JSON and back, and the shot packets' limits. Dev only. */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class GunDataPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private GunDataPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, GunDataPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, GunDataPlaytests.class);
    }

    // ---- gun data

    /** What a pack can give a gun that has none of it; no gun ships with these very values. */
    private static final String EXTRAS = """
            {"chain": {"jumps": 7, "range": 3.5, "falloff": 0.25}, "lingers": {"radius": 1.5, "ticks": 77},
             "fuel": "minecraft:coal", "regrow_from": "minecraft:stick", "hold": "heavy", "muzzle": [1.25, 0.5, 0.75],
             "reload_sounds": "%s", "on_hit": [{"effect": "minecraft:levitation", "ticks": 33, "amplifier": 2}]}""";

    /** The stats' own fields, whatever GunStatsJson makes of them: that is what is under test. */
    private static List<Field> fields() {
        List<Field> out = Arrays.stream(GunStats.class.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers())).toList();
        out.forEach(f -> f.setAccessible(true));
        return out;
    }

    private static Map<Field, Object> raw(GunStats stats) {
        Map<Field, Object> out = new LinkedHashMap<>();
        try {
            for (Field f : fields()) {
                out.put(f, f.get(stats));
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private static void restore(GunStats stats, Map<Field, Object> raw) {
        try {
            for (var e : raw.entrySet()) {
                e.getKey().set(stats, e.getValue());
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The values in comparable form: reading JSON makes new suppliers, lists and arrays of the same things. */
    private static Map<String, String> values(GunStats stats) {
        Map<String, String> out = new LinkedHashMap<>();
        raw(stats).forEach((f, v) -> out.put(f.getName(), switch (v) {
            case Supplier<?> s -> String.valueOf(s.get());
            case List<?> l -> l.stream().map(s -> String.valueOf(((Supplier<?>) s).get())).toList().toString();
            case float[] a -> Arrays.toString(a);
            case null -> "none";
            default -> v.toString();
        }));
        return out;
    }

    /** Sets the extras, sees that they took, reads back what was written before; returns the fields that didn't come back. */
    private static String undo(PlaytestHelper h, String name, GunStats stats) {
        Map<String, String> before = values(stats);
        JsonObject written = GunStatsJson.write(stats).deepCopy();
        String sounds = new com.google.gson.JsonPrimitive("belt").equals(written.get("reload_sounds")) ? "harpoon" : "belt";
        JsonObject extras = JsonParser.parseString(EXTRAS.formatted(sounds)).getAsJsonObject();
        GunStatsJson.read(stats, extras);
        Map<String, String> changed = values(stats);
        for (String f : List.of("chainJumps", "chainRange", "chainFalloff", "lingerRadius", "lingerTicks", "fuel", "regrowFrom", "muzzle", "sounds", "onHit")) {
            h.assertTrue(!changed.get(f).equals(before.get(f)), name + ": the file did not set " + f + ", still " + before.get(f));
        }
        h.assertTrue(changed.get("hold").equals("HEAVY"), name + ": the file did not set hold");
        GunStatsJson.read(stats, written);
        StringBuilder left = new StringBuilder();
        values(stats).forEach((f, v) -> {
            if (!v.equals(before.get(f))) {
                left.append(' ').append(f).append(' ').append(v).append(" (was ").append(before.get(f)).append(')');
            }
        });
        return left.isEmpty() ? "" : name + ":" + left + "; ";
    }

    /**
     * A pack that gave a gun a chain, a lingering cloud, fuel, regrowth, a grip, a muzzle, reload sounds and hit effects leaves
     * nothing behind when the gun goes back to its JSON from before: first bare stats with none of these, then every gun.
     * Guns' stats are shared by all tests, so their own fields are put back whatever happens, within this tick.
     */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void gunDataResetsFully(PlaytestHelper h) {
        StringBuilder bad = new StringBuilder(undo(h, "bare stats", GunStats.of(ModArsenal.RIFLE_ROUND)));
        for (var entry : ModArsenal.ITEMS.getEntries()) {
            if (entry.get() instanceof GunItem gun) {
                Map<Field, Object> own = raw(gun.stats());
                try {
                    bad.append(undo(h, entry.getId().getPath(), gun.stats()));
                } finally {
                    restore(gun.stats(), own);
                }
            }
        }
        h.assertTrue(bad.isEmpty(), "left over after the reset: " + bad);
        h.succeed();
    }

    // ---- packets

    /** Encodes and decodes; bytes left unread would make the client drop the connection. */
    private static <T> T sent(PlaytestHelper h, String what, StreamCodec<FriendlyByteBuf, T> codec, T packet) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        codec.encode(buf, packet);
        T got = codec.decode(buf);
        h.assertTrue(buf.readableBytes() == 0, what + ": " + buf.readableBytes() + " bytes left unread");
        return got;
    }

    /** n different points, exact as floats too. */
    private static Vec3[] points(int n, double x) {
        Vec3[] out = new Vec3[n];
        for (int i = 0; i < n; i++) {
            out[i] = new Vec3(x + i, i * 0.5, -i);
        }
        return out;
    }

    private static int[] ids(int n) {
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            out[i] = 1000 + 3 * i;
        }
        return out;
    }

    /** Shots, trace ends and arcs at their limit, one over and far over: read to the last byte, the first 64 / 4096 / 32 kept. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void packetsKeepToTheirLimits(PlaytestHelper h) {
        for (int n : new int[] {64, 65, 200}) {
            var shot = new ArsenalNetwork.Shot(42, CreativeArsenal.id("punt_gun"), (byte) 1, true, false, new Vec3(1.5, 2.5, 3.5), 12.5F, ids(n), points(n, 100), points(n, -7));
            var got = sent(h, n + " rounds", ArsenalNetwork.Shot.CODEC, shot);
            h.assertTrue(got.shooter() == 42 && got.gun().equals(shot.gun()) && got.report() == 1 && got.sparse() && !got.heavy()
                    && got.muzzle().equals(shot.muzzle()) && got.converge() == 12.5F, n + " rounds: the shot itself changed: " + got);
            h.assertTrue(Arrays.equals(got.ids(), ids(64)) && Arrays.equals(got.from(), points(64, 100)) && Arrays.equals(got.velocity(), points(64, -7)),
                    n + " rounds: got " + got.ids().length + ", or not the first 64");
        }
        for (int n : new int[] {4096, 4097, 5000}) {
            var got = sent(h, n + " trace ends", ArsenalNetwork.TraceEnd.CODEC, new ArsenalNetwork.TraceEnd(ids(n), points(n, 100)));
            h.assertTrue(Arrays.equals(got.ids(), ids(4096)) && Arrays.equals(got.at(), points(4096, 100)), n + " trace ends: got " + got.ids().length + ", or not the first 4096");
        }
        for (int n : new int[] {32, 33, 100}) {
            var got = sent(h, n + " arc points", ArsenalNetwork.Arc.CODEC, new ArsenalNetwork.Arc(points(n, 100)));
            h.assertTrue(Arrays.equals(got.points(), points(32, 100)), n + " arc points: got " + got.points().length + ", or not the first 32");
        }
        h.succeed();
    }
}
