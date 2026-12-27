package com.kragnoth.creativearsenal.demo;

import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativearsenal.registry.ModSuits;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Dev test kits for the Arsenal:
 *   /test gun <gun>       that gun, unloaded, with three loads of its ammunition and anything else it needs
 *                         (diesel for the Gatling, bones for the Ossuary Repeater, a full Backtank for air guns)
 *   /test guns <group>    a kit for every gun in a group: tier0..tier4, relic, split / kitbashed (moving parts or one
 *                         model), or a type (pistol, rifle, shotgun,
 *                         automatic, pneumatic, fuel, explosive, scoped, muzzle_loader, magazine, one_at_a_time)
 *   /test guns list       print the groups and their guns
 *   /test armed <mob> <gun> [count]   summon mobs ahead holding the gun, loaded (armed-mob AI)
 *   /test raiders [count]        illagers ahead in random mech suits with random guns, standing still to look at (10)
 *   /test raiders live [count]   the same with their AI on: they walk, and fight you in survival
 *   /test raiders clear          remove them again
 */
public final class ArsenalTestCommands {
    private ArsenalTestCommands() {}

    private static Map<String, Predicate<GunItem>> groups() {
        Map<String, Predicate<GunItem>> g = new LinkedHashMap<>();
        g.put("tier0", inList(ModArsenal.PIPE_PISTOL, ModArsenal.FLINTLOCK_PISTOL, ModArsenal.MUSKET, ModArsenal.BLUNDERBUSS, ModArsenal.SCRAP_SHOTGUN));
        g.put("tier1", inList(ModArsenal.SIX_SHOT_REVOLVER, ModArsenal.LEVER_RIFLE, ModArsenal.COACH_GUN, ModArsenal.BRASS_AIR_RIFLE,
                ModArsenal.RIVET_PISTOL, ModArsenal.FLARE_PISTOL));
        g.put("tier2", inList(ModArsenal.BOLT_ACTION_RIFLE, ModArsenal.PUMP_SHOTGUN, ModArsenal.AUTOLOADING_PISTOL, ModArsenal.TRENCH_SMG,
                ModArsenal.KEROSENE_FLAMETHROWER, ModArsenal.GRENADE_LAUNCHER));
        g.put("tier3", inList(ModArsenal.MARKSMAN_RIFLE, ModArsenal.LIGHT_MACHINE_GUN, ModArsenal.DRUM_SHOTGUN, ModArsenal.MAGNUM_REVOLVER,
                ModArsenal.HARPOON_GUN, ModArsenal.ROCKET_TUBE));
        g.put("tier4", inList(ModArsenal.DIESEL_GATLING, ModArsenal.ANTI_MATERIEL_RIFLE, ModArsenal.NAPALM_PROJECTOR));
        g.put("relic", inList(ModArsenal.THE_PENITENT, ModArsenal.CHOIR_RIFLE, ModArsenal.THE_CENSER, ModArsenal.OSSUARY_REPEATER,
                ModArsenal.THE_FLAYED_GOD, ModArsenal.SHARD_CULLER, ModArsenal.LIGHTNING_FORK, ModArsenal.BLASPHEMY));
        g.put("s42", inList(ModArsenal.REVOLVING_CARBINE, ModArsenal.BUNTLINE, ModArsenal.RIVET_DRILL, ModArsenal.PUNT_GUN, ModArsenal.GRANDLE_VOLLEY_GUN, ModArsenal.TRENCH_PIKE, ModArsenal.HAMMER_LAUNCHER, ModArsenal.FAN_PISTOL, ModArsenal.RIVET_DRIVER, ModArsenal.KILN_MORTAR, ModArsenal.DRUM_MORTAR, ModArsenal.TRUSS_LINE_THROWER, ModArsenal.SPARK_CASTER, ModArsenal.GILDED_GLORY, ModArsenal.COGLOADER, ModArsenal.COIL_REPEATER, ModArsenal.THUNDERHEAD_VOLLEY_GUN, ModArsenal.FIELD_GUN));
        g.put("new_relics", inList(ModArsenal.THE_FLAYED_GOD, ModArsenal.SHARD_CULLER, ModArsenal.LIGHTNING_FORK, ModArsenal.BLASPHEMY));
        // split into moving parts (gun_parts.json, drawn by GunItemModel) vs kitbashed (one model, not split yet)
        g.put("split", inList(ModArsenal.FLINTLOCK_PISTOL, ModArsenal.MUSKET, ModArsenal.BLUNDERBUSS, ModArsenal.SCRAP_SHOTGUN,
                ModArsenal.SIX_SHOT_REVOLVER, ModArsenal.LEVER_RIFLE, ModArsenal.COACH_GUN, ModArsenal.BRASS_AIR_RIFLE, ModArsenal.RIVET_PISTOL,
                ModArsenal.FLARE_PISTOL, ModArsenal.BOLT_ACTION_RIFLE, ModArsenal.PUMP_SHOTGUN, ModArsenal.AUTOLOADING_PISTOL,
                ModArsenal.TRENCH_SMG, ModArsenal.KEROSENE_FLAMETHROWER, ModArsenal.GRENADE_LAUNCHER));
        g.put("kitbashed", g.get("split").negate());   // includes the new relics
        g.put("pistol", gun -> gun.stats().draw() <= 5);
        g.put("rifle", inList(ModArsenal.MUSKET, ModArsenal.LEVER_RIFLE, ModArsenal.BRASS_AIR_RIFLE, ModArsenal.BOLT_ACTION_RIFLE,
                ModArsenal.MARKSMAN_RIFLE, ModArsenal.ANTI_MATERIEL_RIFLE, ModArsenal.CHOIR_RIFLE, ModArsenal.OSSUARY_REPEATER,
                ModArsenal.LIGHTNING_FORK));
        g.put("shotgun", gun -> gun.stats().pellets() > 1 && gun.stats().shot() == GunStats.Shot.BALL);
        g.put("automatic", gun -> gun.stats().isAuto());
        g.put("pneumatic", gun -> gun.stats().air() > 0);
        g.put("fuel", gun -> gun.stats().report() == GunStats.Report.FUEL || gun.stats().fuel() != null);
        g.put("explosive", gun -> gun.stats().shot() == GunStats.Shot.GRENADE || gun.stats().shot() == GunStats.Shot.ROCKET);
        g.put("scoped", gun -> gun.stats().zoom() > 0);
        g.put("muzzle_loader", gun -> gun.stats().reloadStyle() == GunStats.Reload.MUZZLE);
        g.put("magazine", gun -> gun.stats().reloadStyle() == GunStats.Reload.MAGAZINE);
        g.put("one_at_a_time", gun -> gun.stats().reloadStyle() == GunStats.Reload.ROUNDS);
        return g;
    }

    @SafeVarargs
    private static Predicate<GunItem> inList(DeferredHolder<Item, ? extends GunItem>... guns) {
        List<Item> items = new ArrayList<>();
        for (var g : guns) {
            items.add(g.get());
        }
        return items::contains;
    }

    private static List<GunItem> allGuns() {
        List<GunItem> out = new ArrayList<>();
        for (var holder : ModArsenal.ITEMS.getEntries()) {
            if (holder.get() instanceof GunItem gun) {
                out.add(gun);
            }
        }
        return out;
    }

    private static String id(Item item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath();
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("test").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("gun").then(Commands.argument("gun", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(allGuns().stream().map(ArsenalTestCommands::id), b))
                        .executes(ArsenalTestCommands::giveOne)))
                .then(Commands.literal("guns").then(Commands.argument("group", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                java.util.stream.Stream.concat(groups().keySet().stream(), java.util.stream.Stream.of("list", "all")), b))
                        .executes(ArsenalTestCommands::giveGroup)))
                .then(Commands.literal("armed").then(Commands.argument("mob", StringArgumentType.string())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ARMABLE, b))
                        .then(Commands.argument("gun", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(allGuns().stream().map(ArsenalTestCommands::id), b))
                                .executes(c -> armed(c, 3))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 12))
                                        .executes(c -> armed(c, IntegerArgumentType.getInteger(c, "count")))))))
                .then(Commands.literal("raiders").executes(c -> raiders(c, 10, false))
                        .then(Commands.literal("clear").executes(ArsenalTestCommands::clearRaiders))
                        .then(Commands.literal("live").executes(c -> raiders(c, 10, true))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 40))
                                        .executes(c -> raiders(c, IntegerArgumentType.getInteger(c, "count"), true))))
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 40))
                                .executes(c -> raiders(c, IntegerArgumentType.getInteger(c, "count"), false)))));
    }

    /** Mobs worth arming for a test (any goal-driven mob works; a modded one goes in quotes: "modid:mob"). */
    private static final List<String> ARMABLE = List.of("zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton", "bogged",
            "pillager", "vindicator", "evoker", "witch", "zombified_piglin");

    /**
     * /test armed <mob> <gun> [count]: summons mobs six blocks ahead, each holding the gun loaded. They shoot you in
     * survival (or anything they target). Mob Rules can do the same by rule: /mobrules apply "creative_arsenal:armed_raiders" @e[...].
     */
    private static int armed(CommandContext<CommandSourceStack> c, int count) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String mobName = StringArgumentType.getString(c, "mob");
        var typeId = net.minecraft.resources.Identifier.parse(mobName.contains(":") ? mobName : "minecraft:" + mobName);
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(typeId).orElse(null);
        GunItem gun = allGuns().stream().filter(g -> id(g).equals(StringArgumentType.getString(c, "gun"))).findFirst().orElse(null);
        if (type == null || gun == null) {
            c.getSource().sendFailure(net.minecraft.network.chat.Component.literal(type == null ? "No mob " + typeId : "No gun " + StringArgumentType.getString(c, "gun")));
            return 0;
        }
        var level = p.level();
        var look = p.getLookAngle().multiply(1, 0, 1).normalize();
        var side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x);
        int made = 0;
        for (int i = 0; i < count; i++) {
            var e = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (!(e instanceof net.minecraft.world.entity.Mob mob)) {
                c.getSource().sendFailure(net.minecraft.network.chat.Component.literal(typeId + " is not a mob that can hold a gun"));
                return 0;
            }
            var at = p.position().add(look.scale(6)).add(side.scale((i - (count - 1) / 2.0) * 1.5));
            mob.snapTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), net.minecraft.world.entity.EntitySpawnReason.COMMAND, null);
            ItemStack stack = new ItemStack(gun);
            GunItem.setLoaded(stack, gun.stats().capacity());
            mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack);
            mob.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0.0F);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            made++;
        }
        int n = made;
        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("Armed " + n + " " + typeId.getPath() + " with " + id(gun)
                + (p.isCreative() ? " (switch to survival to be shot at)" : "")), false);
        return made;
    }

    private static final String RAIDER_TAG = "creative_arsenal_test_raider";
    private static final EquipmentSlot[] SUIT_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** No illusioners: they are strong enough, and their copies would be armed too. Evokers get no gun: it only shows while they cast. */
    private static final List<EntityType<? extends AbstractIllager>> RAIDERS = List.of(EntityType.PILLAGER, EntityType.VINDICATOR,
            EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.EVOKER, EntityType.PILLAGER,
            EntityType.VINDICATOR, EntityType.PILLAGER, EntityType.VINDICATOR);

    /**
     * /test raiders [live] [count]: rows of five, facing you. Suits and guns are shuffled and dealt out, so none comes twice
     * before all were used. Look at one to read what it wears. The armour only shows with a Mob Rules that draws it.
     */
    private static int raiders(CommandContext<CommandSourceStack> c, int count, boolean live) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = p.level();
        List<String> suits = new ArrayList<>(ModSuits.ITEMS.keySet());
        List<GunItem> guns = new ArrayList<>(allGuns());
        Collections.shuffle(suits);
        Collections.shuffle(guns);
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 side = new Vec3(-look.z, 0, look.x);
        int made = 0;
        for (int i = 0; i < count; i++) {
            AbstractIllager mob = RAIDERS.get(i % RAIDERS.size()).create(level, EntitySpawnReason.COMMAND);
            if (mob == null) {                           // peaceful, or the type is turned off
                continue;
            }
            int inRow = Math.min(5, count - i / 5 * 5);
            Vec3 at = p.position().add(look.scale(6 + i / 5 * 4)).add(side.scale((i % 5 - (inRow - 1) / 2.0) * 3));
            float facing = p.getYRot() + 180;
            mob.snapTo(at.x, ground(level, at), at.z, facing, 0);
            mob.setYBodyRot(facing);
            mob.setYHeadRot(facing);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.COMMAND, null);
            String suit = suits.get(i % suits.size());
            for (int k = 0; k < 4; k++) {
                hold(mob, SUIT_SLOTS[k], new ItemStack(ModSuits.ITEMS.get(suit).get(k).get()));
            }
            var name = Component.literal(suit);
            if (mob.getType() == EntityType.EVOKER) {
                hold(mob, EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            } else {
                GunItem gun = guns.get(i % guns.size());
                ItemStack stack = new ItemStack(gun);
                GunItem.setLoaded(stack, gun.stats().capacity());
                hold(mob, EquipmentSlot.MAINHAND, stack);
                name.append(" + " + id(gun));
                mob.setAggressive(!live);                // weapon out; vindicators hide it otherwise
            }
            mob.setCustomName(name);
            mob.setNoAi(!live);
            mob.setPersistenceRequired();
            mob.addTag(RAIDER_TAG);
            if (level.addFreshEntity(mob)) {
                made++;
            }
        }
        if (made == 0) {
            c.getSource().sendFailure(Component.literal("No raiders appeared. Is the difficulty peaceful?"));
            return 0;
        }
        int n = made;
        c.getSource().sendSuccess(() -> Component.literal(n + " raiders" + (live ? (p.isCreative() ? " (switch to survival to be shot at)" : "")
                : " standing still") + ". Look at one for its suit and gun; /test raiders clear removes them."), false);
        return made;
    }

    private static void hold(Mob mob, EquipmentSlot slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0.0F);
    }

    /** The floor nearest the given height, up to four blocks away; mobs without AI do not fall. */
    private static double ground(ServerLevel level, Vec3 at) {
        for (int dy : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4}) {
            BlockPos pos = BlockPos.containing(at.x, at.y + dy, at.z);
            double floor = level.getBlockFloorHeight(pos);
            if (floor > -1 && floor < 1 && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return pos.getY() + floor;
            }
        }
        return at.y;
    }

    private static int clearRaiders(CommandContext<CommandSourceStack> c) {
        var found = c.getSource().getLevel().getEntitiesOfClass(AbstractIllager.class,
                AABB.ofSize(c.getSource().getPosition(), 256, 256, 256), m -> m.entityTags().contains(RAIDER_TAG));
        found.forEach(AbstractIllager::discard);
        c.getSource().sendSuccess(() -> Component.literal("Removed " + found.size() + " test raiders."), false);
        return found.size();
    }

    private static int giveOne(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "gun");
        for (GunItem gun : allGuns()) {
            if (id(gun).equals(name)) {
                kit(p, gun);
                return 1;
            }
        }
        c.getSource().sendFailure(Component.literal("No gun '" + name + "'. Try /test guns list"));
        return 0;
    }

    private static int giveGroup(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "group");
        if (name.equals("list")) {
            groups().forEach((k, pred) -> p.sendSystemMessage(Component.literal(k + ": ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(String.join(", ", allGuns().stream().filter(pred).map(ArsenalTestCommands::id).toList()))
                            .withStyle(ChatFormatting.GRAY))));
            return 1;
        }
        Predicate<GunItem> pred = name.equals("all") ? g -> true : groups().get(name);
        if (pred == null) {
            c.getSource().sendFailure(Component.literal("No group '" + name + "'. Try /test guns list"));
            return 0;
        }
        List<GunItem> guns = allGuns().stream().filter(pred).toList();
        guns.forEach(g -> kit(p, g));
        p.sendSystemMessage(Component.literal("Gave " + guns.size() + " test kits (" + name + ").").withStyle(ChatFormatting.GREEN));
        return guns.size();
    }

    /** The gun, three loads of its standard ammunition, and whatever else it needs to fire. */
    private static void kit(ServerPlayer p, GunItem gun) {
        GunStats s = gun.stats();
        List<ItemStack> give = new ArrayList<>();
        give.add(new ItemStack(gun));
        Item ammo = s.ammo().get();
        int count = s.perItem() > 1 ? 3 : Math.max(8, s.capacity() * 3);
        while (count > 0) {
            int n = Math.min(count, ammo.getDefaultMaxStackSize());
            give.add(new ItemStack(ammo, n));
            count -= n;
        }
        if (s.fuel() != null) {
            give.add(new ItemStack(s.fuel().get(), 3));
        }
        if (s.regrowFrom() != null) {
            give.add(new ItemStack(s.regrowFrom().get(), 32));
        }
        if (s.air() > 0 && BacktankUtil.getAllWithAir(p).isEmpty()) {
            ItemStack tank = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("create", "copper_backtank")));
            tank.set(AllDataComponents.BACKTANK_AIR, BacktankUtil.maxAir(tank));
            give.add(tank);
            p.sendSystemMessage(Component.literal("Wear the Backtank: air guns draw from it.").withStyle(ChatFormatting.AQUA));
        }
        for (ItemStack st : give) {
            if (!p.getInventory().add(st)) {
                p.drop(st, false);
            }
        }
        p.sendSystemMessage(Component.literal("Kit: ").withStyle(ChatFormatting.GRAY).append(Component.translatable(gun.getDescriptionId()))
                .append(Component.literal(" + " + id(ammo) + (s.fuel() != null ? " + " + id(s.fuel().get()) : "")
                        + (s.regrowFrom() != null ? " + bones" : "") + "  [" + s.reloadStyle().name().toLowerCase() + " reload]")
                        .withStyle(ChatFormatting.GRAY)));
    }
}
