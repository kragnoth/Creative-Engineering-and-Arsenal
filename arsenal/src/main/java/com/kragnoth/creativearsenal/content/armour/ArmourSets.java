package com.kragnoth.creativearsenal.content.armour;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.creativearsenal.CreativeArsenal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Suit set bonuses, all from data/<ns>/arsenal/armour_sets/<suit>.json (reloadable with /reload):
 * <pre>{"bonuses": [{"pieces": 4, "when": "always" | "dark" | "in_water",
 *   "attributes": [{"attribute": "minecraft:movement_speed", "amount": 0.1, "operation": "add_multiplied_base"}],
 *   "effects": [{"effect": "minecraft:night_vision", "amplifier": 0}], "immune": ["minecraft:poison"],
 *   "lifesteal": 0.1, "gun_reload": 0.8, "gun_spread": 0.75}]}</pre>
 * A bonus applies while the player wears at least "pieces" pieces of that suit. Attributes are transient modifiers,
 * effects are refreshed quietly, immunities block the effect, lifesteal heals a share of damage dealt (melee and
 * guns), gun_reload / gun_spread scale reload time and spread for Arsenal guns.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class ArmourSets {
    private ArmourSets() {}

    record Attr(Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {}

    record Eff(Holder<MobEffect> effect, int amplifier) {}

    /** suits: for an undersuit bonus, the armour it must be worn under (at least "pieces" of one of them); empty =
     *  always. cheatDeath: ticks between saves from a killing blow (the relic shroud), 0 = none. */
    record Bonus(int pieces, String when, List<Attr> attributes, List<Eff> effects, Set<Identifier> immune, float lifesteal,
            float gunReload, float gunSpread, List<String> suits, int cheatDeath) {}

    private static final Map<String, List<Bonus>> SETS = new HashMap<>();
    /** Undersuit bonuses by cloth (data/<ns>/arsenal/undersuits/<cloth>.json); "pieces" counts the suit worn over it. */
    private static final Map<String, List<Bonus>> UNDERSUIT_SETS = new HashMap<>();

    /** What a player has active right now (server side, refreshed every 10 ticks). */
    record Active(Set<Identifier> modifiers, Set<Identifier> immune, float lifesteal, float gunReload, float gunSpread,
            int cheatDeath) {}

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static final Active NONE = new Active(Set.of(), Set.of(), 0.0F, 1.0F, 1.0F, 0);

    @SubscribeEvent
    public static void listeners(AddServerReloadListenersEvent event) {
        event.addListener(CreativeArsenal.id("armour_sets"), new SimpleJsonResourceReloadListener<JsonElement>(ExtraCodecs.JSON, FileToIdConverter.json("arsenal/armour_sets")) {
            @Override
            protected void apply(Map<Identifier, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                SETS.clear();
                files.forEach((id, json) -> {
                    try {
                        SETS.put(id.getPath(), parse(json.getAsJsonObject()));
                    } catch (RuntimeException e) {
                        CreativeArsenal.LOGGER.error("Armour set {}: {}", id, e.getMessage());
                    }
                });
                CreativeArsenal.LOGGER.info("Armour sets: {} suits", SETS.size());
            }
        });
        event.addListener(CreativeArsenal.id("undersuits"), new SimpleJsonResourceReloadListener<JsonElement>(ExtraCodecs.JSON, FileToIdConverter.json("arsenal/undersuits")) {
            @Override
            protected void apply(Map<Identifier, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                UNDERSUIT_SETS.clear();
                files.forEach((id, json) -> {
                    try {
                        UNDERSUIT_SETS.put(id.getPath(), parse(json.getAsJsonObject()));
                    } catch (RuntimeException e) {
                        CreativeArsenal.LOGGER.error("Undersuit {}: {}", id, e.getMessage());
                    }
                });
            }
        });
    }

    private static List<Bonus> parse(JsonObject o) {
        List<Bonus> out = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("bonuses")) {
            JsonObject b = e.getAsJsonObject();
            List<Attr> attrs = new ArrayList<>();
            for (JsonElement a : array(b, "attributes")) {
                JsonObject ao = a.getAsJsonObject();
                var holder = BuiltInRegistries.ATTRIBUTE.get(attributeId(ao.get("attribute").getAsString()))
                        .orElseThrow(() -> new IllegalArgumentException("unknown attribute " + ao.get("attribute")));
                attrs.add(new Attr(holder, ao.get("amount").getAsDouble(), operation(str(ao, "operation", "add_value"))));
            }
            List<Eff> effs = new ArrayList<>();
            for (JsonElement a : array(b, "effects")) {
                JsonObject ao = a.getAsJsonObject();
                var holder = BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(ao.get("effect").getAsString()))
                        .orElseThrow(() -> new IllegalArgumentException("unknown effect " + ao.get("effect")));
                effs.add(new Eff(holder, ao.has("amplifier") ? ao.get("amplifier").getAsInt() : 0));
            }
            Set<Identifier> immune = new HashSet<>();
            for (JsonElement a : array(b, "immune")) {
                immune.add(Identifier.parse(a.getAsString()));
            }
            List<String> suits = new ArrayList<>();
            for (JsonElement a : array(b, "suits")) {
                suits.add(a.getAsString());
            }
            out.add(new Bonus(b.has("pieces") ? b.get("pieces").getAsInt() : (suits.isEmpty() ? 4 : 2), str(b, "when", "always"), attrs, effs,
                    immune, num(b, "lifesteal", 0.0F), num(b, "gun_reload", 1.0F), num(b, "gun_spread", 1.0F), suits,
                    b.has("cheat_death") ? b.get("cheat_death").getAsInt() : 0));
        }
        return out;
    }

    /** Vanilla dropped the "generic." / "player." / "zombie." prefixes in 1.21.2; packs written for 1.21.1 still load. */
    private static Identifier attributeId(String s) {
        Identifier id = Identifier.parse(s);
        return id.getNamespace().equals("minecraft") ? id.withPath(p -> p.replaceFirst("^(generic|player|zombie)\\.", "")) : id;
    }

    private static JsonArray array(JsonObject o, String key) {
        return o.has(key) ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) ? o.get(key).getAsString() : def;
    }

    private static float num(JsonObject o, String key, float def) {
        return o.has(key) ? o.get(key).getAsFloat() : def;
    }

    private static AttributeModifier.Operation operation(String s) {
        return switch (s) {
            case "add_multiplied_base" -> AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
            case "add_multiplied_total" -> AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            default -> AttributeModifier.Operation.ADD_VALUE;
        };
    }

    /** Pieces of each suit the player wears. */
    public static Map<String, Integer> worn(Player p) {
        Map<String, Integer> n = new HashMap<>();
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (p.getItemBySlot(slot).getItem() instanceof SuitArmorItem s) {
                n.merge(s.suit, 1, Integer::sum);
            }
        }
        return n;
    }

    private static boolean holds(Player p, String when) {
        return switch (when) {
            case "dark" -> p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 7;
            case "in_water" -> p.isInWater();
            default -> true;
        };
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide() || p.tickCount % 10 != 0) {
            return;
        }
        refresh(p);
    }

    /** Whether an undersuit bonus file is loaded for this cloth (game tests). */
    public static boolean hasUndersuit(String cloth) {
        return UNDERSUIT_SETS.containsKey(cloth);
    }

    /** Applies every bonus the player qualifies for now and lifts the ones they no longer do. */
    public static void refresh(Player p) {
        Acc acc = new Acc();
        Map<String, Integer> worn = worn(p);
        for (var e : worn.entrySet()) {
            List<Bonus> bonuses = SETS.get(e.getKey());
            if (bonuses == null) {
                continue;
            }
            for (int i = 0; i < bonuses.size(); i++) {
                Bonus b = bonuses.get(i);
                if (e.getValue() >= b.pieces() && holds(p, b.when())) {
                    acc.apply(p, b, "set/" + e.getKey() + "/" + i);
                }
            }
        }
        String cloth = CuriosPresent.LOADED ? CuriosCompat.wornCloth(p).orElse(null) : null;
        List<Bonus> under = cloth == null ? null : UNDERSUIT_SETS.get(cloth);
        if (under != null) {
            for (int i = 0; i < under.size(); i++) {
                Bonus b = under.get(i);
                boolean fits = b.suits().isEmpty() || b.suits().stream().anyMatch(s -> worn.getOrDefault(s, 0) >= b.pieces());
                if (fits && holds(p, b.when())) {
                    acc.apply(p, b, "undersuit/" + cloth + "/" + i);
                }
            }
        }
        Active old = ACTIVE.getOrDefault(p.getUUID(), NONE);
        for (Identifier id : old.modifiers()) {
            if (!acc.mods.contains(id)) {
                BuiltInRegistries.ATTRIBUTE.listElements().forEach(h -> {
                    AttributeInstance inst = p.getAttribute(h);
                    if (inst != null) {
                        inst.removeModifier(id);
                    }
                });
            }
        }
        ACTIVE.put(p.getUUID(), new Active(acc.mods, acc.immune, acc.lifesteal, acc.reload, acc.spread, acc.cheatDeath));
    }

    /** What the bonuses add up to this refresh. */
    private static final class Acc {
        final Set<Identifier> mods = new HashSet<>();
        final Set<Identifier> immune = new HashSet<>();
        float lifesteal = 0.0F;
        float reload = 1.0F;
        float spread = 1.0F;
        int cheatDeath = 0;

        void apply(Player p, Bonus b, String key) {
            for (int j = 0; j < b.attributes().size(); j++) {
                Attr a = b.attributes().get(j);
                AttributeInstance inst = p.getAttribute(a.attribute());
                if (inst == null) {
                    continue;
                }
                Identifier id = CreativeArsenal.id(key + "/" + j);
                inst.addOrUpdateTransientModifier(new AttributeModifier(id, a.amount(), a.op()));
                mods.add(id);
            }
            for (Eff f : b.effects()) {
                MobEffectInstance cur = p.getEffect(f.effect());
                if (cur == null || cur.getDuration() < 300 || cur.getAmplifier() != f.amplifier()) {
                    p.addEffect(new MobEffectInstance(f.effect(), 400, f.amplifier(), true, false, true));
                }
            }
            immune.addAll(b.immune());
            lifesteal += b.lifesteal();
            reload *= b.gunReload();
            spread *= b.gunSpread();
            if (b.cheatDeath() > 0) {
                cheatDeath = cheatDeath == 0 ? b.cheatDeath() : Math.min(cheatDeath, b.cheatDeath());
            }
        }
    }

    /**
     * The relic shroud: a killing blow leaves the wearer at half a heart, unseen for a few seconds and blinked a short
     * way off (as an enderman would), then not again until the cooldown has passed.
     */
    @SubscribeEvent
    public static void lastBreath(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)) {
            return;
        }
        int cooldown = active(p).cheatDeath();
        if (cooldown <= 0 || event.getNewDamage() < p.getHealth() + p.getAbsorptionAmount()) {
            return;
        }
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        if (data.getLongOr("creative_arsenal_shroud_ready", 0L) > now) {
            return;
        }
        data.putLong("creative_arsenal_shroud_ready", now + cooldown);
        event.setNewDamage(Math.max(0.0F, p.getHealth() + p.getAbsorptionAmount() - 1.0F));
        p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 100, 0, false, false, true));
        p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 60, 3, false, false, true));
        double x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        for (int i = 0; i < 16; i++) {
            double x = x0 + (p.getRandom().nextDouble() - 0.5) * 16.0;
            double y = Math.max(p.level().getMinY(), y0 + p.getRandom().nextInt(9) - 4);
            double z = z0 + (p.getRandom().nextDouble() - 0.5) * 16.0;
            if (p.randomTeleport(x, y, z, true)) {
                break;
            }
        }
        p.level().playSound(null, x0, y0, z0, net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT, net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 0.6F);
        p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("creative_arsenal.shroud.saved"));
    }

    private static Active active(Player p) {
        return ACTIVE.getOrDefault(p.getUUID(), NONE);
    }

    /** Multiplier on an Arsenal gun's reload time for this player (Trench Kit: below 1). */
    public static float reloadScale(Player p) {
        return p.level().isClientSide() ? 1.0F : active(p).gunReload();
    }

    /** Multiplier on an Arsenal gun's spread for this player. */
    public static float spreadScale(Player p) {
        return p.level().isClientSide() ? 1.0F : active(p).gunSpread();
    }

    @SubscribeEvent
    public static void effectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide()) {
            var key = event.getEffectInstance().getEffect().unwrapKey();
            if (key.isPresent() && active(p).immune().contains(key.get().identifier())) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        }
    }

    @SubscribeEvent
    public static void damage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof Player p && !p.level().isClientSide() && event.getEntity() != p) {
            float share = active(p).lifesteal();
            if (share > 0.0F && event.getHealthDamage() > 0.0F) {
                p.heal(event.getHealthDamage() * share);
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE.remove(event.getEntity().getUUID());
    }
}
