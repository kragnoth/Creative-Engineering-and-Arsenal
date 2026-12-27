package com.kragnoth.creativearsenal.client.arsenal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kragnoth.creativearsenal.CreativeArsenal;
import java.io.Reader;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;

/**
 * Tracer looks from assets/creative_arsenal/arsenal/tracers.json (a resource pack can override it; F3+T reloads it).
 * The file documents its own fields. A missing or broken file falls back to one plain warm streak.
 */
public final class TracerStyles {
    private TracerStyles() {}

    static final Identifier FILE = CreativeArsenal.id("arsenal/tracers.json");

    /** One look. Colours are {r, g, b, a}. */
    record Style(float[] glowHead, float[] glowTail, float[] core, float width, float coreWidth, float length, int fade,
                 float[] flashColour, float flashSize, int flashTicks,
                 boolean bolt, float jitter, float segment, int branches, int linger) {
        Style scaled(float w, float l, float a) {
            return new Style(alpha(glowHead, a), alpha(glowTail, a), alpha(core, a), width * w, coreWidth * w, length * l, fade,
                    flashColour, flashSize, flashTicks, bolt, jitter, segment, branches, linger);
        }

        private static float[] alpha(float[] c, float a) {
            return new float[] {c[0], c[1], c[2], c[3] * a};
        }
    }

    static final Style FALLBACK = new Style(new float[] {1, 0.85F, 0.45F, 0.5F}, new float[] {0.9F, 0.5F, 0.2F, 0},
            new float[] {1, 0.97F, 0.85F, 1}, 0.07F, 0.02F, 6, 3, new float[] {1, 0.85F, 0.5F, 0.9F}, 0.35F, 2, false, 0, 1, 0, 0);

    private static Map<String, Style> styles = new HashMap<>();
    private static Map<String, String> byReport = new HashMap<>();
    private static Map<Identifier, String> byGun = new HashMap<>();
    private static float[] pellets = {0.55F, 0.45F, 0.65F};
    private static float[] heavy = {1.5F, 1.3F, 1.0F};

    /** The style for a shot: by gun, else by its report (black_powder, cartridge, pneumatic, fuel); pellets and heavy rounds scaled. */
    static Style forShot(Identifier gun, String report, boolean sparse, boolean heavyRound) {
        Style s = styles.get(byGun.getOrDefault(gun, byReport.getOrDefault(report, "cartridge")));
        if (s == null) {
            s = FALLBACK;
        }
        if (sparse) {
            s = s.scaled(pellets[0], pellets[1], pellets[2]);
        } else if (heavyRound) {
            s = s.scaled(heavy[0], heavy[1], heavy[2]);
        }
        return s;
    }

    static Style named(String name) {
        return styles.getOrDefault(name, FALLBACK);
    }

    static void load(JsonObject root) {
        Map<String, Style> st = new HashMap<>();
        JsonObject list = root.getAsJsonObject("styles");
        for (var e : list.entrySet()) {
            st.put(e.getKey(), style(e.getValue().getAsJsonObject()));
        }
        Map<String, String> rep = new HashMap<>();
        for (var e : root.getAsJsonObject("by_report").entrySet()) {
            rep.put(e.getKey().toUpperCase(Locale.ROOT), e.getValue().getAsString());
        }
        Map<Identifier, String> gun = new HashMap<>();
        for (var e : root.getAsJsonObject("by_gun").entrySet()) {
            gun.put(Identifier.parse(e.getKey()), e.getValue().getAsString());
        }
        styles = st;
        byReport = rep;
        byGun = gun;
        pellets = scale(root.getAsJsonObject("pellets"), pellets);
        heavy = scale(root.getAsJsonObject("heavy"), heavy);
    }

    private static float[] scale(JsonObject o, float[] dflt) {
        if (o == null) {
            return dflt;
        }
        return new float[] {f(o, "width", dflt[0]), f(o, "length", dflt[1]), f(o, "alpha", dflt[2])};
    }

    private static Style style(JsonObject o) {
        JsonArray glow = o.getAsJsonArray("glow");
        JsonObject flash = o.getAsJsonObject("flash");
        return new Style(colour(glow.get(0)), colour(glow.get(1)), colour(o.get("core")), f(o, "width", 0.07F), f(o, "core_width", 0.02F),
                f(o, "length", 6), (int) f(o, "fade", 3),
                flash == null ? new float[] {0, 0, 0, 0} : colour(flash.get("colour")), flash == null ? 0 : f(flash, "size", 0.35F),
                flash == null ? 0 : (int) f(flash, "ticks", 2),
                o.has("bolt") && o.get("bolt").getAsBoolean(), f(o, "jitter", 0.3F), f(o, "segment", 0.7F), (int) f(o, "branches", 0),
                (int) f(o, "linger", 0));
    }

    private static float f(JsonObject o, String k, float d) {
        return o.has(k) ? o.get(k).getAsFloat() : d;
    }

    private static float[] colour(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.size() > 3 ? a.get(3).getAsFloat() : 1};
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Reload {
        @SubscribeEvent
        public static void register(AddClientReloadListenersEvent event) {
            event.addListener(CreativeArsenal.id("tracer_styles"), new SimplePreparableReloadListener<JsonObject>() {
                @Override
                protected JsonObject prepare(ResourceManager manager, ProfilerFiller profiler) {
                    var res = manager.getResource(FILE);
                    if (res.isEmpty()) {
                        return null;
                    }
                    try (Reader r = res.get().openAsReader()) {
                        return JsonParser.parseReader(r).getAsJsonObject();
                    } catch (Exception e) {
                        CreativeArsenal.LOGGER.warn("Bad {}: {}", FILE, e.toString());
                        return null;
                    }
                }

                @Override
                protected void apply(JsonObject root, ResourceManager manager, ProfilerFiller profiler) {
                    if (root == null) {
                        return;
                    }
                    try {
                        load(root);
                    } catch (Exception e) {
                        CreativeArsenal.LOGGER.warn("Bad {}: {}", FILE, e.toString());
                    }
                }
            });
        }
    }
}
