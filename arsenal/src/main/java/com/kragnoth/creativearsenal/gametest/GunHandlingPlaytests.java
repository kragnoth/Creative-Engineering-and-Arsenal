package com.kragnoth.creativearsenal.gametest;

import static com.kragnoth.creativearsenal.gametest.ArsenalPlaytests.carried;
import static com.kragnoth.creativearsenal.gametest.ArsenalPlaytests.shooter;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import com.kragnoth.creativearsenal.content.arsenal.BulletEntity;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativeengineering.content.petroleum.Lubrication;
import com.kragnoth.creativeengineering.content.petroleum.OilCanItem;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Guns in a player's hands: ammunition used up, reloads of every kind, saving, oil. Dev only. Everything happens inside
 * one tick (reload timers are wound forward by {@link #step}), so no other test and no daylight can get in between.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class GunHandlingPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private GunHandlingPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, GunHandlingPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, GunHandlingPlaytests.class);
    }

    // ---- helpers

    /** Puts the gun in the first hotbar slot and selects it. */
    private static ItemStack hold(Player p, Item gun, int loaded) {
        ItemStack stack = new ItemStack(gun);
        if (loaded > 0) {
            GunItem.setLoaded(stack, loaded);
        }
        p.getInventory().setSelectedSlot(0);
        p.getInventory().setItem(0, stack);
        return stack;
    }

    /** Puts n of an item in the main inventory, from slot 9 on, in stacks as large as it allows. */
    private static void carry(Player p, Item item, int n) {
        for (int slot = 9; n > 0; slot++) {
            if (p.getInventory().getItem(slot).isEmpty()) {
                int count = Math.min(n, new ItemStack(item).getMaxStackSize());
                p.getInventory().setItem(slot, new ItemStack(item, count));
                n -= count;
            }
        }
    }

    /** Winds the running reload step's timer forward to now and ticks the inventory as the game does. */
    private static void step(PlaytestHelper h, Player p, ItemStack gun) {
        gun.set(ModArsenal.RELOAD_AT.get(), h.getLevel().getGameTime());
        p.getInventory().tick();
    }

    /** Runs a started reload to its end; returns the steps it took. */
    private static int finish(PlaytestHelper h, Player p, ItemStack gun) {
        int steps = 0;
        while (GunItem.isReloading(gun)) {
            step(h, p, gun);
            h.assertTrue(++steps <= 200, gun + " never finishes its reload");
        }
        return steps;
    }

    private static InteractionResult pull(PlaytestHelper h, Player p, ItemStack gun) {
        return gun.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
    }

    private static List<BulletEntity> shotsOf(PlaytestHelper h, Player p) {
        return h.getLevel().getEntitiesOfClass(BulletEntity.class, p.getBoundingBox().inflate(6), b -> b.getOwner() == p);
    }

    private static Player creative(PlaytestHelper h) {
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 3.0, 2.5)));
        return p;
    }

    private static ItemStack rounds(Item type, int n) {
        return new ItemStack(type, n);
    }

    // ---- ammunition in survival and creative

    /** Eight shells carried are eight shots with the real trigger: six, reload, two, then nothing more comes out. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void survivalShootsItsAmmoAway(PlaytestHelper h) {
        Player p = shooter(h);
        Item shell = ModArsenal.SHOTGUN_SHELL.get();
        ItemStack gun = hold(p, ModArsenal.PUMP_SHOTGUN.get(), 0);
        carry(p, shell, 8);
        int shots = 0;
        for (int magazine : new int[] {6, 2}) {
            pull(h, p, gun);
            h.assertTrue(GunItem.isReloading(gun), "an empty trigger pull did not start a reload");
            finish(h, p, gun);
            h.assertTrue(GunItem.loaded(gun) == magazine, "loaded " + GunItem.loaded(gun) + ", expected " + magazine);
            h.assertTrue(carried(p, shell) + shots + magazine == 8, "after loading " + magazine + ": " + carried(p, shell) + " shells still carried");
            for (int i = 0; i < magazine; i++) {
                pull(h, p, gun);
                shots++;
            }
            h.assertTrue(GunItem.loaded(gun) == 0, GunItem.loaded(gun) + " left after " + magazine + " trigger pulls");
        }
        int pellets = GunItem.stats(gun).pellets();
        h.assertTrue(shotsOf(h, p).size() == 8 * pellets, "8 shells made " + shotsOf(h, p).size() + " pellets");
        pull(h, p, gun);
        h.assertTrue(!GunItem.isReloading(gun) && GunItem.loaded(gun) == 0 && carried(p, shell) == 0, "reloading with nothing left");
        h.assertTrue(shotsOf(h, p).size() == 8 * pellets, "an empty gun fired");
        h.assertTrue(gun.getDamageValue() == 8, "8 shots wore it by " + gun.getDamageValue());
        h.succeed();
    }

    /**
     * In creative guns fill up without spending ammunition or fuel, need no air and don't wear, whether rifle rounds are
     * carried or not: without any, a one-at-a-time gun used to stop after its first round.
     */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void creativeSpendsNothing(PlaytestHelper h) {
        Player p = creative(h);
        ItemStack empty = hold(p, ModArsenal.LEVER_RIFLE.get(), 0);
        h.assertTrue(GunItem.startReload(p, empty), "no reload in creative without ammunition");
        int steps = finish(h, p, empty), room = GunItem.stats(empty).capacity();
        h.assertTrue(GunItem.loaded(empty) == room && steps == room, "without ammunition: " + GunItem.loaded(empty) + " of " + room + " rounds in " + steps + " steps");
        carry(p, ModArsenal.RIFLE_ROUND.get(), 3);
        for (Item type : new Item[] {ModArsenal.LEVER_RIFLE.get(), ModArsenal.DIESEL_GATLING.get(), ModArsenal.HARPOON_GUN.get()}) {
            ItemStack gun = hold(p, type, 0);
            h.assertTrue(GunItem.startReload(p, gun), type + ": no reload in creative");
            finish(h, p, gun);
            h.assertTrue(GunItem.loaded(gun) == GunItem.stats(gun).capacity(), type + ": loaded " + GunItem.loaded(gun));
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), type + ": did not fire");
            h.assertTrue(gun.getDamageValue() == 0, type + ": wore in creative");
        }
        h.assertTrue(carried(p, ModArsenal.RIFLE_ROUND.get()) == 3, "creative used up carried rounds");
        h.succeed();
    }

    /** A pneumatic shot takes its air from the worn Backtank; with less than one shot's air left it stays loaded. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void airGunDrainsBacktank(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = hold(p, ModArsenal.BRASS_AIR_RIFLE.get(), 10);
        int air = GunItem.stats(gun).air();
        ItemStack tank = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("create", "copper_backtank")));
        tank.set(AllDataComponents.BACKTANK_AIR, 2 * air + air - 1);
        p.setItemSlot(EquipmentSlot.CHEST, tank);
        for (int shot = 1; shot <= 2; shot++) {
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "no shot " + shot + " with air in the tank");
            int left = BacktankUtil.getAir(p.getItemBySlot(EquipmentSlot.CHEST));
            h.assertTrue(left == (3 - shot) * air - 1, left + " air left after shot " + shot);
        }
        h.assertTrue(!GunItem.fire(h.getLevel(), p, gun) && GunItem.loaded(gun) == 8, "fired on too little air");
        h.assertTrue(BacktankUtil.getAir(p.getItemBySlot(EquipmentSlot.CHEST)) == air - 1, "a failed shot used air");
        h.succeed();
    }

    // ---- ammunition inside carried containers (a shulker box and a bundle stand in for a backpack: same capability)

    private static int inBox(Player p, int slot, Item item) {
        return p.getInventory().getItem(slot).getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream()
                .filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Loose rounds go first, then those in a carried box, which really loses them and keeps the rest; also in the offhand. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void ammoLeavesCarriedBox(PlaytestHelper h) {
        Item round = ModArsenal.RIFLE_ROUND.get();
        for (int slot : new int[] {20, Inventory.SLOT_OFFHAND}) {
            Player p = shooter(h);
            ItemStack gun = hold(p, ModArsenal.LEVER_RIFLE.get(), 0);
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(rounds(round, 5), new ItemStack(Items.DIRT, 3), rounds(round, 6))));
            p.getInventory().setItem(slot, box);
            p.getInventory().setItem(9, rounds(round, 2));
            h.assertTrue(GunItem.startReload(p, gun), "slot " + slot + ": no reload");
            finish(h, p, gun);
            h.assertTrue(GunItem.loaded(gun) == 8, "slot " + slot + ": loaded " + GunItem.loaded(gun));
            h.assertTrue(carried(p, round) == 0, "slot " + slot + ": loose rounds not used first");
            h.assertTrue(p.getInventory().getItem(slot).is(Items.SHULKER_BOX) && inBox(p, slot, round) == 5 && inBox(p, slot, Items.DIRT) == 3,
                    "slot " + slot + ": box holds " + inBox(p, slot, round) + " rounds (expected 5) and " + inBox(p, slot, Items.DIRT) + " dirt");
        }
        h.succeed();
    }

    /** A bundle's rounds are used up to the last one; the Gatling finds its belt and its diesel in boxes too. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void ammoLeavesBundleAndFuelLeavesBox(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = hold(p, ModArsenal.AUTOLOADING_PISTOL.get(), 0);
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        var in = new BundleContents.Mutable(BundleContents.EMPTY);
        h.assertTrue(in.tryInsert(rounds(ModArsenal.PISTOL_ROUND.get(), 11)) == 11, "bundle refused the rounds");
        bundle.set(DataComponents.BUNDLE_CONTENTS, in.toImmutable());
        p.getInventory().setItem(15, bundle);
        for (int[] want : new int[][] {{8, 3}, {3, 0}}) {
            h.assertTrue(GunItem.reload(p, gun) == want[0], "loaded " + GunItem.loaded(gun) + ", expected " + want[0]);
            int left = p.getInventory().getItem(15).getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).itemCopyStream()
                    .mapToInt(ItemStack::getCount).sum();
            h.assertTrue(p.getInventory().getItem(15).is(Items.BUNDLE) && left == want[1], "bundle holds " + left + " rounds, expected " + want[1]);
            GunItem.setLoaded(gun, 0);
        }
        h.assertTrue(GunItem.reload(p, gun) == 0, "loaded from an empty bundle");

        Player q = shooter(h);
        ItemStack gatling = hold(q, ModArsenal.DIESEL_GATLING.get(), 0);
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(rounds(ModArsenal.DIESEL_CANISTER.get(), 2),
                rounds(ModArsenal.RIFLE_ROUND.get(), 64), rounds(ModArsenal.RIFLE_ROUND.get(), 64))));
        q.getInventory().setItem(20, box);
        h.assertTrue(GunItem.reload(q, gatling) == 120, "belt from a box: " + GunItem.loaded(gatling));
        h.assertTrue(inBox(q, 20, ModArsenal.RIFLE_ROUND.get()) == 8 && inBox(q, 20, ModArsenal.DIESEL_CANISTER.get()) == 1,
                "box holds " + inBox(q, 20, ModArsenal.RIFLE_ROUND.get()) + " rounds, " + inBox(q, 20, ModArsenal.DIESEL_CANISTER.get()) + " diesel");
        h.succeed();
    }

    /** The search goes one level deep: rounds in a bundle in a box are left alone. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void ammoSearchIsOneLevelDeep(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = hold(p, ModArsenal.AUTOLOADING_PISTOL.get(), 0);
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        var in = new BundleContents.Mutable(BundleContents.EMPTY);
        in.tryInsert(rounds(ModArsenal.PISTOL_ROUND.get(), 10));
        bundle.set(DataComponents.BUNDLE_CONTENTS, in.toImmutable());
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(bundle)));
        p.getInventory().setItem(20, box);
        ItemStack before = box.copy();
        h.assertTrue(!GunItem.startReload(p, gun) && GunItem.reload(p, gun) == 0, "took rounds two levels deep");
        h.assertTrue(ItemStack.matches(before, p.getInventory().getItem(20)), "the box changed");
        h.succeed();
    }

    // ---- reloads of every kind

    /** Every gun, empty, timed: fills to capacity in the steps its style has and spends exactly the items that takes, plus one fuel. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void everyGunReloadsForItsPrice(PlaytestHelper h) {
        List<String> bad = new ArrayList<>();
        for (var entry : ModArsenal.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GunItem type)) {
                continue;
            }
            GunStats s = type.stats();
            Player p = shooter(h);
            ItemStack gun = hold(p, type, 0);
            Item ammo = s.ammo().get();
            int price = s.capacity() / s.perItem();
            carry(p, ammo, price + 2);
            if (s.fuel() != null) {
                carry(p, s.fuel().get(), 2);
            }
            boolean started = GunItem.startReload(p, gun);
            int steps = finish(h, p, gun);
            int wantSteps = s.reloadStyle() == GunStats.Reload.ROUNDS ? s.capacity() : 1;
            int fuel = s.fuel() == null ? 1 : carried(p, s.fuel().get());
            if (!started || GunItem.loaded(gun) != s.capacity() || carried(p, ammo) != 2 || steps != wantSteps || fuel != 1) {
                bad.add(entry.getId().getPath() + ": loaded " + GunItem.loaded(gun) + "/" + s.capacity() + " in " + steps + "/" + wantSteps
                        + " steps, " + carried(p, ammo) + "/2 left, fuel " + fuel + "/1");
            }
        }
        h.assertTrue(bad.isEmpty(), String.join("; ", bad));
        h.succeed();
    }

    /** With fewer rounds than fit, a reload takes them all, adds them to what's in and ends. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void partialReloadTakesTheRest(PlaytestHelper h) {
        record Case(Item gun, Item ammo, int loaded, int carried) {}
        for (Case c : List.of(new Case(ModArsenal.LEVER_RIFLE.get(), ModArsenal.RIFLE_ROUND.get(), 2, 3),
                new Case(ModArsenal.AUTOLOADING_PISTOL.get(), ModArsenal.PISTOL_ROUND.get(), 4, 2),
                new Case(ModArsenal.SCRAP_SHOTGUN.get(), ModArsenal.GRAPESHOT.get(), 0, 1),
                new Case(ModArsenal.DIESEL_GATLING.get(), ModArsenal.RIFLE_ROUND.get(), 10, 50))) {
            Player p = shooter(h);
            ItemStack gun = hold(p, c.gun(), c.loaded());
            carry(p, c.ammo(), c.carried());
            carry(p, ModArsenal.DIESEL_CANISTER.get(), 1);
            h.assertTrue(GunItem.startReload(p, gun), c.gun() + ": no reload");
            finish(h, p, gun);
            h.assertTrue(GunItem.loaded(gun) == c.loaded() + c.carried() && carried(p, c.ammo()) == 0,
                    c.gun() + ": " + GunItem.loaded(gun) + " loaded, " + carried(p, c.ammo()) + " left");
            h.assertTrue(!GunItem.startReload(p, gun), c.gun() + ": reloads from nothing");
        }
        h.succeed();
    }

    /** Selecting another hotbar slot mid-reload stops it: nothing lost, what went in stays, and it doesn't go on by itself. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void otherSlotStopsReload(PlaytestHelper h) {
        record Case(Item gun, Item ammo, int loaded, int steps, int after) {}
        for (Case c : List.of(new Case(ModArsenal.LEVER_RIFLE.get(), ModArsenal.RIFLE_ROUND.get(), 2, 2, 4),       // one at a time
                new Case(ModArsenal.AUTOLOADING_PISTOL.get(), ModArsenal.PISTOL_ROUND.get(), 5, 0, 5),              // magazine
                new Case(ModArsenal.SCRAP_SHOTGUN.get(), ModArsenal.GRAPESHOT.get(), 1, 0, 1),                      // muzzle-loader
                new Case(ModArsenal.GRENADE_LAUNCHER.get(), ModArsenal.GRENADE_ROUND.get(), 0, 0, 0))) {            // fixed
            Player p = shooter(h);
            ItemStack gun = hold(p, c.gun(), c.loaded());
            carry(p, c.ammo(), 10);
            h.assertTrue(GunItem.startReload(p, gun), c.gun() + ": no reload");
            for (int i = 0; i < c.steps(); i++) {
                step(h, p, gun);
            }
            p.getInventory().tick();
            h.assertTrue(GunItem.isReloading(gun), c.gun() + ": stopped while held");
            p.getInventory().setSelectedSlot(1);
            p.getInventory().tick();
            h.assertTrue(!GunItem.isReloading(gun), c.gun() + ": still reloading in another slot");
            p.getInventory().setSelectedSlot(0);
            p.getInventory().tick();
            h.assertTrue(!GunItem.isReloading(gun) && !gun.has(ModArsenal.MAG_OUT.get()), c.gun() + ": picked the reload up again");
            h.assertTrue(GunItem.loaded(gun) == c.after() && carried(p, c.ammo()) == 10 - (c.after() - c.loaded()),
                    c.gun() + ": " + GunItem.loaded(gun) + " loaded, " + carried(p, c.ammo()) + " carried");
        }
        h.succeed();
    }

    /** The trigger mid-reload: a muzzle-loader refuses, a one-at-a-time gun fires what went in, a magazine gun its chambered round. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void triggerMidReload(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack scrap = hold(p, ModArsenal.SCRAP_SHOTGUN.get(), 1);
        carry(p, ModArsenal.GRAPESHOT.get(), 5);
        GunItem.startReload(p, scrap);
        h.assertTrue(pull(h, p, scrap) == InteractionResult.FAIL && GunItem.isReloading(scrap) && GunItem.loaded(scrap) == 1
                && shotsOf(h, p).isEmpty(), "a muzzle-loader fired mid-reload");

        Player q = shooter(h);
        ItemStack lever = hold(q, ModArsenal.LEVER_RIFLE.get(), 1);
        carry(q, ModArsenal.RIFLE_ROUND.get(), 5);
        GunItem.startReload(q, lever);
        step(h, q, lever);
        pull(h, q, lever);
        h.assertTrue(!GunItem.isReloading(lever) && GunItem.loaded(lever) == 1 && carried(q, ModArsenal.RIFLE_ROUND.get()) == 4
                && shotsOf(h, q).size() == 1, "lever rifle: " + GunItem.loaded(lever) + " loaded, " + shotsOf(h, q).size() + " shots");

        Player r = shooter(h);
        ItemStack pistol = hold(r, ModArsenal.AUTOLOADING_PISTOL.get(), 5);
        carry(r, ModArsenal.PISTOL_ROUND.get(), 5);
        GunItem.startReload(r, pistol);
        pull(h, r, pistol);
        h.assertTrue(!GunItem.isReloading(pistol) && GunItem.loaded(pistol) == 0 && carried(r, ModArsenal.PISTOL_ROUND.get()) == 5
                && shotsOf(h, r).size() == 1, "pistol: " + GunItem.loaded(pistol) + " loaded, " + shotsOf(h, r).size() + " shots");
        h.succeed();
    }

    /** Sneaking, the trigger tops a part-empty gun up instead of firing; on a scoped gun sneaking aims, so it fires. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void sneakTopsUpUnlessScoped(PlaytestHelper h) {
        Player p = shooter(h);
        p.setShiftKeyDown(true);
        carry(p, ModArsenal.RIFLE_ROUND.get(), 20);
        ItemStack lever = hold(p, ModArsenal.LEVER_RIFLE.get(), 3);
        pull(h, p, lever);
        h.assertTrue(GunItem.isReloading(lever) && GunItem.loaded(lever) == 3 && shotsOf(h, p).isEmpty(), "sneak-use did not top up the lever rifle");
        ItemStack marksman = hold(p, ModArsenal.MARKSMAN_RIFLE.get(), 3);
        pull(h, p, marksman);
        h.assertTrue(!GunItem.isReloading(marksman) && GunItem.loaded(marksman) == 2 && shotsOf(h, p).size() == 1, "a scoped gun did not fire while sneaking");
        h.succeed();
    }

    // ---- saving. A gun has no lubrication of its own: oil restores its condition, so that is what has to be kept.

    private static ItemStack usedGun(Player p) {
        ItemStack gun = new ItemStack(ModArsenal.AUTOLOADING_PISTOL.get());
        gun.setDamageValue(400);
        GunItem.oil(gun, OilCanItem.full(), p);
        GunItem.setLoaded(gun, 5);
        gun.set(ModArsenal.AMMO_TYPE.get(), ModArsenal.PISTOL_ROUND.get());
        return gun;
    }

    /** The rounds, their type and the oiled condition survive the item's save format and the network. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void usedGunSurvivesSaving(PlaytestHelper h) {
        ItemStack gun = usedGun(h.makeMockPlayer(GameType.SURVIVAL));
        int worn = gun.getDamageValue();
        h.assertTrue(worn > 0 && worn < 400, "not a worn and oiled gun: " + worn);
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack saved = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, gun).getOrThrow()).getOrThrow();
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(buf, gun);
        ItemStack sent = ItemStack.STREAM_CODEC.decode(buf);
        for (ItemStack got : List.of(saved, sent)) {
            String how = got == saved ? "saved: " : "sent: ";
            h.assertTrue(GunItem.loaded(got) == 5, how + GunItem.loaded(got) + " rounds");
            h.assertTrue(got.get(ModArsenal.AMMO_TYPE.get()) == ModArsenal.PISTOL_ROUND.get(), how + "round type lost");
            h.assertTrue(got.getDamageValue() == worn, how + "condition " + got.getDamageValue() + ", was " + worn);
            h.assertTrue(ItemStack.matches(gun, got), how + "something else changed: " + got.getComponentsPatch());
        }
        h.succeed();
    }

    private static Player rejoin(PlaytestHelper h, Player p) {
        var access = h.getLevel().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, access);
        p.saveWithoutId(out);
        Player back = h.makeMockPlayer(GameType.SURVIVAL);
        back.load(TagValueInput.create(ProblemReporter.DISCARDING, access, out.buildResult()));
        return back;
    }

    /** A player who leaves and rejoins has the same gun in hand; one who left mid-reload finds no round lost or doubled. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void usedGunSurvivesRejoining(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = usedGun(p);
        p.getInventory().setSelectedSlot(0);
        p.getInventory().setItem(0, gun);
        carry(p, ModArsenal.PISTOL_ROUND.get(), 20);
        Player idle = rejoin(h, p);
        h.assertTrue(idle != p && ItemStack.matches(gun, idle.getMainHandItem()), "came back with " + idle.getMainHandItem());

        h.assertTrue(GunItem.startReload(p, gun), "no reload");
        for (boolean finishes : new boolean[] {true, false}) {
            Player back = rejoin(h, p);
            ItemStack theirs = back.getMainHandItem();
            h.assertTrue(theirs != gun && GunItem.isReloading(theirs), "reload lost");
            if (finishes) {
                finish(h, back, theirs);
            } else {
                back.getInventory().setSelectedSlot(1);
                back.getInventory().tick();
            }
            int inGun = GunItem.loaded(theirs), loose = carried(back, ModArsenal.PISTOL_ROUND.get());
            h.assertTrue(inGun == (finishes ? 8 : 5) && inGun + loose == 25, (finishes ? "finished: " : "cancelled: ") + inGun + " loaded, " + loose + " carried");
        }
        h.succeed();
    }

    // ---- oil

    /** The config sets what a dose restores; the can's last dose works, less than a dose doesn't, creative costs no oil. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void oilDoseFollowsConfigAndCan(PlaytestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack gun = new ItemStack(ModArsenal.MARKSMAN_RIFLE.get());   // 900
        for (double share : new double[] {0.5, 0.1}) {
            gun.setDamageValue(800);
            RoundEffectPlaytests.with(ArsenalConfig.OIL_REPAIR, share, () -> h.assertTrue(GunItem.oil(gun, OilCanItem.full(), p), "not oiled"));
            h.assertTrue(gun.getDamageValue() == 800 - Math.round(900 * share), "at " + share + " a dose left " + gun.getDamageValue() + " wear");
        }
        ItemStack can = OilCanItem.full();
        int doses = 0;
        do {
            gun.setDamageValue(800);
            doses++;
            h.assertTrue(doses <= 100, "the can never runs dry");
        } while (GunItem.oil(gun, can, p));
        h.assertTrue(doses - 1 == OilCanItem.CAPACITY / Lubrication.DOSE && gun.getDamageValue() == 800, (doses - 1) + " doses from a full can");
        h.assertTrue(OilCanItem.amount(can) == 0 && can.is(ModItems.OIL_CAN.get()) && can.getCount() == 1, "the emptied can is " + can);
        ItemStack full = OilCanItem.full();
        h.assertTrue(GunItem.oil(gun, full, creative(h)) && OilCanItem.amount(full) == OilCanItem.CAPACITY, "creative used up oil");
        h.succeed();
    }
}
