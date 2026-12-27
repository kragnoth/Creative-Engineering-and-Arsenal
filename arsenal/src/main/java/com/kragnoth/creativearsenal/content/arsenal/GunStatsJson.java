package com.kragnoth.creativearsenal.content.arsenal;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;

/**
 * Gun stats to and from JSON (data/<ns>/arsenal/guns/<gun>.json; see GunData). Every key is optional: a file only
 * needs what it changes. Keys, lower_snake_case: ammo, per_item, capacity, pellets, damage, velocity, spread,
 * reload_ticks, cooldown, recoil, auto, air, report (black_powder / cartridge / pneumatic / fuel), shot (ball, flame,
 * flare, grenade, pierce, harpoon, rocket, napalm, gas), fuel, spin_up, draw, reload_style (rounds / magazine / muzzle
 * / fixed), hold (one_hand / two_hand), zoom, slows_while_firing, regrow_from, reload_sounds (a ReloadSounds set name),
 * on_hit [{effect, ticks, amplifier}] (replaces the list), lifesteal, cull_below, chain {jumps, range, falloff},
 * lingers {radius, ticks}, hunger, bayonet. null takes fuel, hold, regrow_from,
 * reload_sounds, chain, lingers or muzzle away. Item and effect ids are full ids ("minecraft:bone").
 */
public final class GunStatsJson {
    private GunStatsJson() {}

    /** Every key, null where the gun has none of it: GunData reads this back to undo what a pack set. */
    public static JsonObject write(GunStats s) {
        JsonObject o = new JsonObject();
        o.addProperty("ammo", id(s.ammo));
        o.addProperty("per_item", s.perItem);
        o.addProperty("capacity", s.capacity);
        o.addProperty("pellets", s.pellets);
        o.addProperty("damage", s.damage);
        o.addProperty("velocity", s.velocity);
        o.addProperty("spread", s.spread);
        o.addProperty("reload_ticks", s.reloadTicks);
        o.addProperty("cooldown", s.cooldown);
        o.addProperty("recoil", s.recoil);
        o.addProperty("auto", s.auto);
        o.addProperty("air", s.air);
        o.addProperty("report", lower(s.report));
        o.addProperty("shot", lower(s.shot));
        o.add("fuel", s.fuel == null ? JsonNull.INSTANCE : new JsonPrimitive(id(s.fuel)));
        o.addProperty("spin_up", s.spinUp);
        o.addProperty("draw", s.draw);
        o.addProperty("reload_style", lower(s.reloadStyle));
        o.add("hold", s.hold == null ? JsonNull.INSTANCE : new JsonPrimitive(lower(s.hold)));
        o.addProperty("zoom", s.zoom);
        o.addProperty("slows_while_firing", s.slowsWhileFiring);
        o.add("regrow_from", s.regrowFrom == null ? JsonNull.INSTANCE : new JsonPrimitive(id(s.regrowFrom)));
        if (s.sounds == null) {
            o.add("reload_sounds", JsonNull.INSTANCE);
        } else if ( ReloadSounds.nameOf(s.sounds) != null) {
            o.addProperty("reload_sounds", ReloadSounds.nameOf(s.sounds));
        }
        JsonArray hits = new JsonArray();
        for (Supplier<MobEffectInstance> sup : s.onHit) {
            MobEffectInstance e = sup.get();
            JsonObject h = new JsonObject();
            h.addProperty("effect", e.getEffect().unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:glowing"));
            h.addProperty("ticks", e.getDuration());
            h.addProperty("amplifier", e.getAmplifier());
            hits.add(h);
        }
        o.add("on_hit", hits);
        o.addProperty("lifesteal", s.lifesteal);
        o.addProperty("cull_below", s.cullBelow);
        if (s.chainJumps > 0) {
            JsonObject c = new JsonObject();
            c.addProperty("jumps", s.chainJumps);
            c.addProperty("range", s.chainRange);
            c.addProperty("falloff", s.chainFalloff);
            o.add("chain", c);
        } else {
            o.add("chain", JsonNull.INSTANCE);
        }
        if (s.lingerTicks > 0) {
            JsonObject l = new JsonObject();
            l.addProperty("radius", s.lingerRadius);
            l.addProperty("ticks", s.lingerTicks);
            o.add("lingers", l);
        } else {
            o.add("lingers", JsonNull.INSTANCE);
        }
        o.addProperty("hunger", s.hunger);
        o.addProperty("bayonet", s.bayonet);
        if (s.muzzle != null) {
            var a = new com.google.gson.JsonArray();
            for (float f : s.muzzle) {
                a.add(f);
            }
            o.add("muzzle", a);
        } else {
            o.add("muzzle", JsonNull.INSTANCE);
        }
        return o;
    }

    /** Apply what the object sets; anything it leaves out stays as it is. Throws IllegalArgumentException on a bad value. */
    public static void read(GunStats s, JsonObject o) {
        // keys starting with '_' are notes (e.g. "_comment") and are ignored
        if (o.has("ammo")) {
            s.ammo = item(o, "ammo");
        }
        if (o.has("per_item")) s.perItem = o.get("per_item").getAsInt();
        if (o.has("capacity")) s.capacity = o.get("capacity").getAsInt();
        if (o.has("pellets")) s.pellets = o.get("pellets").getAsInt();
        if (o.has("damage")) s.damage = o.get("damage").getAsFloat();
        if (o.has("velocity")) s.velocity = o.get("velocity").getAsFloat();
        if (o.has("spread")) s.spread = o.get("spread").getAsFloat();
        if (o.has("reload_ticks")) s.reloadTicks = o.get("reload_ticks").getAsInt();
        if (o.has("cooldown")) s.cooldown = o.get("cooldown").getAsInt();
        if (o.has("recoil")) s.recoil = o.get("recoil").getAsFloat();
        if (o.has("auto")) s.auto = o.get("auto").getAsBoolean();
        if (o.has("air")) s.air = o.get("air").getAsInt();
        if (o.has("report")) s.report = upper(GunStats.Report.class, o, "report");
        if (o.has("shot")) s.shot = upper(GunStats.Shot.class, o, "shot");
        if (o.has("fuel")) s.fuel = o.get("fuel").isJsonNull() ? null : item(o, "fuel");
        if (o.has("spin_up")) s.spinUp = o.get("spin_up").getAsInt();
        if (o.has("draw")) s.draw = o.get("draw").getAsInt();
        if (o.has("reload_style")) s.reloadStyle = upper(GunStats.Reload.class, o, "reload_style");
        if (o.has("hold")) s.hold = o.get("hold").isJsonNull() ? null : upper(GunStats.Hold.class, o, "hold");
        if (o.has("zoom")) s.zoom = o.get("zoom").getAsFloat();
        if (o.has("slows_while_firing")) s.slowsWhileFiring = o.get("slows_while_firing").getAsBoolean();
        if (o.has("regrow_from")) s.regrowFrom = o.get("regrow_from").isJsonNull() ? null : item(o, "regrow_from");
        if (none(o, "reload_sounds")) {
            s.sounds = null;
        } else if (o.has("reload_sounds")) {
            ReloadSounds set = ReloadSounds.BY_NAME.get(o.get("reload_sounds").getAsString());
            if (set == null) {
                throw new IllegalArgumentException("unknown reload_sounds " + o.get("reload_sounds") + " (one of " + ReloadSounds.BY_NAME.keySet() + ")");
            }
            s.sounds = set;
        }
        if (o.has("on_hit")) {
            // a new list, swapped in whole: in single player the other thread may be reading the old one
            List<Supplier<MobEffectInstance>> hits = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("on_hit")) {
                JsonObject h = e.getAsJsonObject();
                Identifier id = Identifier.parse(h.get("effect").getAsString());
                var effect = BuiltInRegistries.MOB_EFFECT.get(id)
                        .orElseThrow(() -> new IllegalArgumentException("unknown effect " + id));
                int ticks = h.has("ticks") ? h.get("ticks").getAsInt() : 100;
                int amp = h.has("amplifier") ? h.get("amplifier").getAsInt() : 0;
                hits.add(() -> new MobEffectInstance(effect, ticks, amp));
            }
            s.onHit = hits;
        }
        if (o.has("lifesteal")) s.lifesteal = o.get("lifesteal").getAsFloat();
        if (o.has("cull_below")) s.cullBelow = o.get("cull_below").getAsFloat();
        if (none(o, "chain")) {
            s.chainJumps = 0;
            s.chainRange = s.chainFalloff = 0;
        } else if (o.has("chain")) {
            JsonObject c = o.getAsJsonObject("chain");
            s.chainJumps = c.get("jumps").getAsInt();
            s.chainRange = c.get("range").getAsFloat();
            s.chainFalloff = c.get("falloff").getAsFloat();
        }
        if (none(o, "lingers")) {
            s.lingerRadius = 0;
            s.lingerTicks = 0;
        } else if (o.has("lingers")) {
            JsonObject l = o.getAsJsonObject("lingers");
            s.lingerRadius = l.get("radius").getAsFloat();
            s.lingerTicks = l.get("ticks").getAsInt();
        }
        if (o.has("hunger")) s.hunger = o.get("hunger").getAsFloat();
        if (o.has("bayonet")) s.bayonet = o.get("bayonet").getAsFloat();
        if (none(o, "muzzle")) {
            s.muzzle = null;
        } else if (o.has("muzzle")) {
            var a = o.getAsJsonArray("muzzle");
            s.muzzle = new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
        }
    }

    /** The key is there and says null. */
    private static boolean none(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonNull();
    }

    private static String id(Supplier<? extends Item> item) {
        return BuiltInRegistries.ITEM.getKey(item.get()).toString();
    }

    private static Supplier<Item> item(JsonObject o, String key) {
        Identifier id = Identifier.parse(o.get(key).getAsString());
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            throw new IllegalArgumentException("unknown item " + id + " for " + key);
        }
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return () -> item;
    }

    private static String lower(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    private static <E extends Enum<E>> E upper(Class<E> type, JsonObject o, String key) {
        String v = o.get(key).getAsString();
        try {
            return Enum.valueOf(type, v.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("bad " + key + " '" + v + "'");
        }
    }
}
