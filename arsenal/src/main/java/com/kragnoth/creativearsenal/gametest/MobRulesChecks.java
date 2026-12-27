package com.kragnoth.creativearsenal.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.SuitArmorItem;
import com.kragnoth.creativearsenal.content.arsenal.GunAttackGoal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.registry.ModSuits;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.mobrules.RuleEngine;
import com.kragnoth.mobrules.RuleManager;
import com.kragnoth.mobrules.rule.MobContext;
import com.kragnoth.mobrules.rule.Rule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;

/**
 * What MobRulesPlaytests checks; only loaded when Mob Rules is there. Chances, distances and drop rates are read from the
 * rule files, so tuning them breaks no test. Picks from lists use a fixed seed.
 */
final class MobRulesChecks {
    private static final String ARMS = "creative_arsenal_arms", ARMOUR = "creative_arsenal_armour";
    private static final EquipmentSlot[] SUIT = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Enough picks to meet the rarest entry of a list (1 in 14). */
    private static final int PICKS = 300;

    private MobRulesChecks() {}

    // ---- reading the rules

    /** The ids of our rule files, as Mob Rules found them. */
    private static List<String> ids() {
        return RuleManager.sourceIds().stream().filter(s -> s.startsWith(CreativeArsenal.MODID + ":")).sorted().toList();
    }

    private static Rule rule(PlaytestHelper h, String id) {
        Rule r = RuleManager.get(id);
        h.assertTrue(r != null, id + " is not loaded; errors: " + RuleManager.errors());
        return r;
    }

    private static List<Rule> group(PlaytestHelper h, String group) {
        List<Rule> out = ids().stream().map(id -> rule(h, id)).filter(r -> group.equals(r.group)).toList();
        h.assertTrue(!out.isEmpty(), "no rules in group " + group);
        return out;
    }

    private static JsonObject json(Rule r) {
        return RuleManager.source(r.id.toString()).getAsJsonObject();
    }

    private static List<String> strings(JsonElement list) {
        List<String> out = new ArrayList<>();
        list.getAsJsonArray().forEach(e -> out.add(e.getAsString()));
        return out;
    }

    private static List<EntityType<?>> mobs(PlaytestHelper h, Rule r) {
        List<EntityType<?>> out = new ArrayList<>();
        for (String id : strings(json(r).getAsJsonObject("conditions").get("mobs"))) {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id));
            h.assertTrue(type.isPresent(), r.id + ": no mob " + id);
            out.add(type.get());
        }
        return out;
    }

    /** A mob outside the world. */
    private static Mob mob(PlaytestHelper h, EntityType<?> type) {
        if (type.create(h.getLevel(), EntitySpawnReason.COMMAND) instanceof Mob m) {
            m.setPos(h.absolutePos(new BlockPos(4, 3, 4)).getCenter());
            return m;
        }
        throw new IllegalStateException(type + " is not a mob");
    }

    private static String item(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    // ---- the checks

    static void everyRuleLoads(PlaytestHelper h) {
        List<String> ours = RuleManager.errors().stream().filter(e -> e.contains(CreativeArsenal.MODID)).toList();
        h.assertTrue(ours.isEmpty(), "rules with errors: " + ours);
        int guns = group(h, ARMS).size(), armour = group(h, ARMOUR).size();
        h.assertTrue(guns == 4 && armour == 8 && ids().size() == 12, guns + " gun and " + armour + " armour rules of " + ids().size() + ", expected 4 and 8 of 12");
        for (String id : ids()) {
            h.assertTrue(!mobs(h, rule(h, id)).contains(EntityType.ILLUSIONER), id + " equips illusioners: they are strong enough, and copy themselves");
        }
        h.succeed();
    }

    /** Whether a rule, its chance aside, takes a mob that spawned like this. The mob isn't added to the world. */
    private static boolean takes(PlaytestHelper h, Rule r, EntityType<?> type, EntitySpawnReason reason, double fromSpawn, double y) {
        ServerLevel level = h.getLevel();
        JsonObject sure = json(r).deepCopy();
        sure.getAsJsonObject("conditions").addProperty("chance", 1.0);
        Rule certain = Rule.parse(r.id, sure, level.registryAccess());
        Mob m = mob(h, type);
        // the spawn type can only be set by spawning for real or by loading a saved mob
        CompoundTag saved = new CompoundTag();
        saved.putString("neoforge:spawn_type", reason.name());
        m.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        h.assertTrue(m.getSpawnType() == reason, "spawn type not set: " + m.getSpawnType());
        BlockPos spawn = level.getRespawnData().pos();
        m.setPos(spawn.getX() + 0.5 + fromSpawn, y, spawn.getZ() + 0.5);
        return certain.conditions.test(new MobContext(m, level));
    }

    static void rulesPickTheirMobs(PlaytestHelper h) {
        for (String id : ids()) {
            Rule r = rule(h, id);
            JsonObject c = json(r).getAsJsonObject("conditions");
            double min = c.has("distance_from_spawn") ? c.getAsJsonObject("distance_from_spawn").get("min").getAsDouble() : 0;
            double top = c.has("height") ? c.getAsJsonObject("height").get("max").getAsDouble() : 200;
            Set<String> reasons = new HashSet<>(strings(c.get("spawn_types")));
            for (EntityType<?> type : mobs(h, r)) {
                for (EntitySpawnReason reason : EntitySpawnReason.values()) {
                    boolean want = reasons.contains(reason.name().toLowerCase(java.util.Locale.ROOT));
                    h.assertTrue(takes(h, r, type, reason, min + 50, top - 5) == want, id + ", " + type + ", " + reason + ": expected " + want);
                }
                EntitySpawnReason some = EntitySpawnReason.valueOf(reasons.iterator().next().toUpperCase(java.util.Locale.ROOT));
                h.assertTrue(min == 0 || !takes(h, r, type, some, min - 50, top - 5), id + " takes " + type + " too close to world spawn");
                h.assertTrue(!c.has("height") || !takes(h, r, type, some, min + 50, top + 5), id + " takes " + type + " too high up");
                h.assertTrue(!takes(h, r, EntityType.CREEPER, some, min + 50, top - 5), id + " takes creepers");
            }
        }
        h.succeed();
    }

    static void gunRulesArmTheirMobs(PlaytestHelper h) {
        for (Rule r : group(h, ARMS)) {
            JsonObject eq = json(r).getAsJsonObject("equipment");
            Set<String> listed = new TreeSet<>();
            eq.getAsJsonArray("mainhand").forEach(e -> listed.add(e.getAsJsonObject().get("item").getAsString()));
            float drop = eq.getAsJsonObject("drop_chance").get("mainhand").getAsFloat();
            for (EntityType<?> type : mobs(h, r)) {
                Mob m = mob(h, type);
                m.getRandom().setSeed(42);
                Set<String> got = new TreeSet<>();
                for (int i = 0; i < PICKS; i++) {
                    RuleEngine.applyRules(m, r);
                    h.assertTrue(m.getMainHandItem().getItem() instanceof GunItem, r.id + " gave " + type + " " + m.getMainHandItem());
                    got.add(item(m.getMainHandItem()));
                }
                h.assertTrue(got.equals(listed), r.id + " gave " + type + " " + got + ", listed are " + listed);
                h.assertTrue(m.getDropChances().byEquipment(EquipmentSlot.MAINHAND) == drop, r.id + ", " + type + ": wrong drop chance");
                if (json(r).has("add_tags")) {
                    for (String tag : strings(json(r).get("add_tags"))) {
                        h.assertTrue(tag.equals(GunAttackGoal.MARKSMAN) || tag.equals(GunAttackGoal.ROOKIE), r.id + ": the gun goal knows no tag " + tag);
                        h.assertTrue(m.entityTags().contains(tag), r.id + ": " + type + " has no tag " + tag);
                    }
                }
            }
        }
        h.succeed();
    }

    /** Head, chest, legs and feet as one line of item ids. */
    private static String worn(Mob m) {
        StringBuilder out = new StringBuilder();
        for (EquipmentSlot slot : SUIT) {
            out.append(item(m.getItemBySlot(slot))).append('|');
        }
        return out.toString();
    }

    static void armourRulesDressTheirMobs(PlaytestHelper h) {
        for (Rule r : group(h, ARMOUR)) {
            JsonObject eq = json(r).getAsJsonObject("equipment");
            Set<String> listed = new TreeSet<>();
            for (JsonElement e : eq.getAsJsonArray("sets")) {
                StringBuilder line = new StringBuilder();
                for (EquipmentSlot slot : SUIT) {
                    JsonObject piece = e.getAsJsonObject().getAsJsonObject(slot.getName());
                    line.append(piece == null ? "" : piece.get("item").getAsString()).append('|');
                }
                listed.add(line.toString());
            }
            for (EntityType<?> type : mobs(h, r)) {
                Mob m = mob(h, type);
                m.getRandom().setSeed(42);
                Set<String> got = new TreeSet<>();
                for (int i = 0; i < PICKS; i++) {
                    for (EquipmentSlot slot : SUIT) {
                        m.setItemSlot(slot, ItemStack.EMPTY);
                    }
                    RuleEngine.applyRules(m, r);
                    got.add(worn(m));
                    Set<String> suits = new HashSet<>();
                    for (EquipmentSlot slot : SUIT) {
                        ItemStack piece = m.getItemBySlot(slot);
                        if (!piece.isEmpty()) {
                            h.assertTrue(piece.getItem() instanceof SuitArmorItem && m.getEquipmentSlotForItem(piece) == slot, r.id + ": " + piece + " in " + slot);
                            suits.add(((SuitArmorItem) piece.getItem()).suit);
                        }
                    }
                    h.assertTrue(suits.size() == 1, r.id + " mixes suits: " + suits);
                }
                h.assertTrue(got.equals(listed), r.id + " gave " + type + " " + got + ", listed are " + listed);
                for (EquipmentSlot slot : SUIT) {
                    h.assertTrue(m.getDropChances().byEquipment(slot) == eq.getAsJsonObject("drop_chance").get(slot.getName()).getAsFloat(),
                            r.id + ", " + type + ": wrong drop chance for " + slot);
                }
                h.assertTrue(m.getMainHandItem().isEmpty(), r.id + " put something in the hand of " + type);
            }
        }
        h.succeed();
    }

    /** A pig so far from the mob, which wears a pumpkin so that daylight can't burn it. */
    private static LivingEntity target(PlaytestHelper h, Mob m, int away) {
        h.removeBarriers();
        if (m.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
        }
        var pig = h.spawn(EntityType.PIG, new BlockPos(4, 3, 2 + away));
        pig.setNoAi(true);
        return pig;
    }

    private static void shoots(PlaytestHelper h, Mob m, LivingEntity pig) {
        h.runAfterDelay(2, () -> {
            h.assertTrue(m.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof GunAttackGoal), "no gun goal on " + m);
            m.setTarget(pig);
        });
        h.succeedWhen(() -> h.assertTrue(pig.getHealth() < pig.getMaxHealth(), m + " never hit the pig with " + m.getMainHandItem()));
    }

    static void armedByRuleShoots(PlaytestHelper h, String name, int away) {
        Rule r = rule(h, CreativeArsenal.id(name).toString());
        Mob m = (Mob) h.spawn(mobs(h, r).getFirst(), new BlockPos(4, 3, 2));
        LivingEntity pig = target(h, m, away);
        m.getRandom().setSeed(42);
        RuleEngine.applyRules(m, r);
        shoots(h, m, pig);
    }

    static void gunAndArmourTogether(PlaytestHelper h) {
        Rule gun = rule(h, CreativeArsenal.id("armed_zombies").toString()), armour = rule(h, CreativeArsenal.id("armour_scrapwright_rig").toString());
        Mob m = h.spawn(EntityType.ZOMBIE, new BlockPos(4, 3, 2));
        m.getRandom().setSeed(42);
        RuleEngine.applyRules(m, armour);
        String dressed = worn(m);
        m.getRandom().setSeed(42);
        List<String> applied = RuleEngine.applyRules(m, gun);
        h.assertTrue(applied.contains(gun.id.toString()) && applied.contains(armour.id.toString()), "applied: " + applied);
        h.assertTrue(worn(m).equals(dressed) && dressed.contains("scrapwright_rig"), "armour " + dressed + " became " + worn(m));
        h.assertTrue(m.getMainHandItem().getItem() instanceof GunItem, "no gun but " + m.getMainHandItem());
        // the engine applies one rule of a group to a mob: these two must be in different ones
        h.assertTrue(!gun.group.equals(armour.group) && !gun.stop && !armour.stop, "one rule keeps the other out");
        shoots(h, m, target(h, m, 6));
    }

    static void captainKeepsBanner(PlaytestHelper h) {
        Rule r = rule(h, CreativeArsenal.id("armour_raiders").toString());
        for (EntityType<?> type : mobs(h, r)) {
            Mob m = mob(h, type);
            m.getRandom().setSeed(42);
            m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.WHITE_BANNER));   // as Raid.setLeader does
            m.setDropChance(EquipmentSlot.HEAD, 2.0F);
            for (int i = 0; i < PICKS; i++) {
                RuleEngine.applyRules(m, r);
            }
            h.assertTrue(m.getItemBySlot(EquipmentSlot.HEAD).is(Items.WHITE_BANNER), type + " wears " + worn(m));
            h.assertTrue(m.getDropChances().byEquipment(EquipmentSlot.HEAD) == 2.0F, type + ": the banner may not drop");
            h.assertTrue(m.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SuitArmorItem, type + " got no chestplate: " + worn(m));
        }
        h.succeed();
    }

    static void suitsDoMobsNoHarm(PlaytestHelper h) {
        h.removeBarriers();
        Map<Mob, Float> most = new HashMap<>();
        List<Rule> rules = new ArrayList<>(group(h, ARMOUR));
        rules.sort(Comparator.comparing(r -> r.id.toString()));
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            JsonObject set = json(r).getAsJsonObject("equipment").getAsJsonArray("sets").get(0).getAsJsonObject();
            String first = set.getAsJsonObject(set.has("head") ? "head" : "chest").get("item").getAsString();
            h.assertTrue(BuiltInRegistries.ITEM.getValue(Identifier.parse(first)) instanceof SuitArmorItem, r.id + ": " + first + " is no suit piece");
            String suit = ((SuitArmorItem) BuiltInRegistries.ITEM.getValue(Identifier.parse(first))).suit;
            Mob m = (Mob) h.spawn(mobs(h, r).getFirst(), new BlockPos(2 + 3 * (i % 4), 3, 3 + 5 * (i / 4)));
            m.setNoAi(true);
            most.put(m, m.getMaxHealth());
            for (int s = 0; s < SUIT.length; s++) {
                m.setItemSlot(SUIT[s], new ItemStack(ModSuits.ITEMS.get(suit).get(s).get()));
            }
        }
        h.runAfterDelay(80, () -> {
            most.forEach((m, max) -> {
                h.assertTrue(m.isAlive() && m.getMaxHealth() == max && m.getHealth() == max, m + ": " + m.getHealth() + " of " + m.getMaxHealth() + ", was " + max);
                h.assertTrue(m.getArmorValue() > 0, m + " is not protected");
            });
            h.succeed();
        });
    }
}
