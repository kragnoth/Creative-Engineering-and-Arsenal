package com.kragnoth.creativearsenal.gametest;


import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import com.kragnoth.creativearsenal.content.arsenal.BulletEntity;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Arsenal (docs/arsenal-spec.md, build order step 1): reloading, firing, wear. Dev only. */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class ArsenalPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private ArsenalPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, ArsenalPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, ArsenalPlaytests.class);
    }

    static Player shooter(PlaytestHelper h) {
        h.removeBarriers();
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Vec3 at = h.absoluteVec(new Vec3(4.5, 2.0, 2.5));
        p.setPos(at.x, at.y, at.z);
        return p;
    }

    /** Holding use on an empty Pipe Pistol loads one Powder and Ball from the inventory. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void pipePistolReloads(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.PIPE_PISTOL.get());
        p.getInventory().add(new ItemStack(ModArsenal.POWDER_AND_BALL.get(), 3));
        h.assertTrue(GunItem.reload(p, gun) == 1, "loaded more or less than one round");
        h.assertTrue(GunItem.loaded(gun) == 1, "gun not loaded");
        h.assertTrue(GunItem.reload(p, gun) == 0, "loaded past capacity");
        int left = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack st = p.getInventory().getItem(i);
            left += st.is(ModArsenal.POWDER_AND_BALL.get()) ? st.getCount() : 0;
        }
        h.assertTrue(left == 2, "reload did not spend exactly one round (" + left + " left)");
        ItemStack empty = new ItemStack(ModArsenal.PIPE_PISTOL.get());
        Player broke = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(GunItem.reload(broke, empty) == 0 && GunItem.loaded(empty) == 0, "reloaded with no ammunition");
        h.succeed();
    }

    /** A loaded Pipe Pistol shot at a zombie hurts it, spends the round and wears the gun. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void pipePistolHitsTarget(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = zombie(h, new BlockPos(4, 2, 5));   // near: at 7 blocks its spread can miss a zombie
        ItemStack gun = new ItemStack(ModArsenal.PIPE_PISTOL.get());
        GunItem.setLoaded(gun, 1);
        h.runAfterDelay(10, () -> {
            p.lookAt(EntityAnchorArgument.Anchor.EYES, z.position().add(0, z.getBbHeight() * 0.6, 0));
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "a new gun misfired");
            h.assertTrue(GunItem.loaded(gun) == 0, "round not spent");
            h.assertTrue(gun.getDamageValue() == 1, "gun did not wear");
            h.assertTrue(!h.getLevel().getEntitiesOfClass(BulletEntity.class, z.getBoundingBox().inflate(16)).isEmpty(), "no bullet in flight");
            h.succeedWhen(() -> h.assertTrue(z.getHealth() < z.getMaxHealth(), "zombie not hit"));
        });
    }

    /** A worn-out gun stops at 1 condition point and keeps working (or misfiring): it never breaks. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void wornGunNeverBreaks(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.PIPE_PISTOL.get());
        gun.setDamageValue(gun.getMaxDamage() - 1);
        for (int i = 0; i < 10; i++) {
            GunItem.setLoaded(gun, 1);
            GunItem.fire(h.getLevel(), p, gun);
            h.assertTrue(!gun.isEmpty() && gun.getDamageValue() == gun.getMaxDamage() - 1, "worn gun broke or over-wore");
            h.assertTrue(GunItem.loaded(gun) == 0, "misfire kept the round");
        }
        h.assertTrue(h.getLevel().recipeAccess().byKey(Playtests.recipe(CreativeArsenal.id("crafting/pipe_pistol"))).isPresent()
                && h.getLevel().recipeAccess().byKey(Playtests.recipe(CreativeArsenal.id("crafting/powder_and_ball"))).isPresent(), "arsenal recipes missing");
        h.succeed();
    }

    /** A shotgun shot puts every pellet in the air. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void pumpShotgunFiresPellets(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.PUMP_SHOTGUN.get());
        GunItem.setLoaded(gun, 6);
        int before = h.getLevel().getEntitiesOfClass(BulletEntity.class, p.getBoundingBox().inflate(8)).size();
        h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "shotgun misfired");
        int pellets = h.getLevel().getEntitiesOfClass(BulletEntity.class, p.getBoundingBox().inflate(8)).size() - before;
        h.assertTrue(pellets == GunItem.stats(gun).pellets(), "expected " + GunItem.stats(gun).pellets() + " pellets, got " + pellets);
        h.assertTrue(GunItem.loaded(gun) == 5, "shell not spent");
        h.succeed();
    }

    /** A pneumatic gun with no Backtank hisses and keeps its round. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void pneumaticNeedsAir(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.RIVET_PISTOL.get());
        GunItem.setLoaded(gun, 4);
        h.assertTrue(!GunItem.fire(h.getLevel(), p, gun), "fired with no air");
        h.assertTrue(GunItem.loaded(gun) == 4 && gun.getDamageValue() == 0, "spent a round or wore with no air");
        h.succeed();
    }

    /** A kerosene canister fills an empty flamethrower in one go, and isn't spent into a full one. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void canisterFillsFlamethrower(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.KEROSENE_FLAMETHROWER.get());
        p.getInventory().add(new ItemStack(ModArsenal.KEROSENE_CANISTER.get(), 2));
        h.assertTrue(GunItem.reload(p, gun) == 80 && GunItem.loaded(gun) == 80, "canister did not fill it");
        h.assertTrue(GunItem.reload(p, gun) == 0, "spent a canister into a full tank");
        GunItem.setLoaded(gun, 30);
        h.assertTrue(GunItem.reload(p, gun) == 0, "spent a canister into a part-full tank");
        h.assertTrue(p.getInventory().countItem(ModArsenal.KEROSENE_CANISTER.get()) == 1, "wrong canister count");
        h.succeed();
    }

    /** A grenade bursts on a wall and (server default) leaves the wall standing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void grenadeSparesBlocksByDefault(PlaytestHelper h) {
        Player p = shooter(h);
        BlockPos wall = new BlockPos(4, 2, 6);
        h.setBlock(wall, net.minecraft.world.level.block.Blocks.STONE);
        ItemStack gun = new ItemStack(ModArsenal.GRENADE_LAUNCHER.get());
        GunItem.setLoaded(gun, 1);
        p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(h.absolutePos(wall)));
        h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "launcher misfired");
        h.runAfterDelay(40, () -> {
            h.assertTrue(h.getLevel().getEntitiesOfClass(BulletEntity.class, p.getBoundingBox().inflate(16)).isEmpty(), "grenade still in flight");
            h.assertBlockPresent(net.minecraft.world.level.block.Blocks.STONE, wall);
            h.succeed();
        });
    }

    /** A standing zombie in a pumpkin: it can't burn in daylight, so only the shot can hurt it. */
    static Zombie zombie(PlaytestHelper h, BlockPos pos) {
        Zombie z = h.spawnWithNoFreeWill(EntityType.ZOMBIE, pos);
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.CARVED_PUMPKIN));
        return z;
    }

    private static void aim(Player p, PlaytestHelper h, Vec3 relTarget) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, h.absoluteVec(relTarget));
    }

    /** An anti-materiel round passes through a line of three zombies and hurts all of them. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void heavyRoundPierces(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie[] line = new Zombie[3];
        for (int i = 0; i < 3; i++) {
            line[i] = zombie(h, new BlockPos(4, 2, 5 + 2 * i));
        }
        ItemStack gun = new ItemStack(ModArsenal.ANTI_MATERIEL_RIFLE.get());
        GunItem.setLoaded(gun, 1);
        h.runAfterDelay(10, () -> {
            aim(p, h, new Vec3(4.5, 3.5, 9.5));   // the floor's top is at 3
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "rifle misfired");
            h.succeedWhen(() -> {
                for (Zombie z : line) {
                    h.assertTrue(z.getHealth() < z.getMaxHealth(), "a zombie in the line was not hit; health: "
                            + line[0].getHealth() + ", " + line[1].getHealth() + ", " + line[2].getHealth());
                }
            });
        });
    }

    /** A harpoon reels the mob it hits toward the shooter. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void harpoonReelsMobIn(PlaytestHelper h) {
        Player p = shooter(h);
        var z = h.spawn(EntityType.PIG, new BlockPos(4, 3, 9));   // no-AI mobs can't be moved at all: a pig can (y 3: above the floor)
        Vec3 up = h.absoluteVec(new Vec3(4.5, 3.0, 2.5));
        p.setPos(up.x, up.y, up.z);
        ItemStack gun = new ItemStack(ModArsenal.HARPOON_GUN.get());
        GunItem.setLoaded(gun, 1);
        p.getAbilities().instabuild = true;            // air from nowhere for the test
        h.runAfterDelay(10, () -> {
            double before = z.distanceTo(p);
            p.lookAt(EntityAnchorArgument.Anchor.EYES, z.position().add(0, z.getBbHeight() * 0.6, 0));
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "harpoon misfired");
            var bolts = h.getLevel().getEntitiesOfClass(BulletEntity.class, p.getBoundingBox().inflate(4));
            h.assertTrue(!bolts.isEmpty() && bolts.get(0).getOwner() == p && bolts.get(0).shot() == com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot.HARPOON,
                    "bolt owner/shot wrong: " + (bolts.isEmpty() ? "none" : bolts.get(0).getOwner() + " " + bolts.get(0).shot()));
            h.succeedWhen(() -> h.assertTrue(z.distanceTo(p) < before - 1.0, "pig was not reeled in (" + z.distanceTo(p) + " of " + before + ", hp " + z.getHealth() + ", v " + z.getDeltaMovement() + ")"));
        });
    }

    /** The Diesel Gatling won't take a belt without a diesel canister, and burns one per reload. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void gatlingBurnsDiesel(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.DIESEL_GATLING.get());
        p.getInventory().add(new ItemStack(ModArsenal.RIFLE_ROUND.get(), 64));
        p.getInventory().add(new ItemStack(ModArsenal.RIFLE_ROUND.get(), 64));
        h.assertTrue(GunItem.reload(p, gun) == 0, "loaded a belt with no diesel");
        p.getInventory().add(new ItemStack(ModArsenal.DIESEL_CANISTER.get(), 2));
        h.assertTrue(GunItem.reload(p, gun) == 120, "belt not loaded");
        h.assertTrue(p.getInventory().countItem(ModArsenal.DIESEL_CANISTER.get()) == 1, "diesel not burned");
        h.succeed();
    }

    /** The Ossuary Repeater turns carried bones into rounds over time. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 140)
    public static void ossuaryRegrowsFromBones(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.OSSUARY_REPEATER.get());
        p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.BONE, 4));
        h.succeedWhen(() -> {
            gun.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            h.assertTrue(GunItem.loaded(gun) >= 1, "no round grown yet");
            h.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.BONE) < 4, "bone not spent");
        });
    }

    /** The Censer leaves a lingering cloud. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void censerLeavesCloud(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.THE_CENSER.get());
        GunItem.setLoaded(gun, 1);
        aim(p, h, new Vec3(4.5, 1.0, 6.5));
        h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "censer misfired");
        h.succeedWhen(() -> h.assertTrue(!h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                p.getBoundingBox().inflate(12)).isEmpty(), "no smoke cloud"));
    }

    /** The Reload key's timed reload: switching away cancels it; held in hand, it loads after the reload time. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void timedReloadFinishesOrCancels(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.MUSKET.get());
        p.getInventory().add(new ItemStack(ModArsenal.POWDER_AND_BALL.get(), 3));
        h.assertTrue(GunItem.startReload(p, gun) && GunItem.isReloading(gun), "reload did not start");
        gun.inventoryTick(h.getLevel(), p, null);          // switched away
        h.assertTrue(!GunItem.isReloading(gun) && GunItem.loaded(gun) == 0, "switching away did not cancel the reload");
        h.assertTrue(GunItem.startReload(p, gun), "reload did not restart");
        h.succeedWhen(() -> {
            gun.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            h.assertTrue(GunItem.loaded(gun) == 1 && !GunItem.isReloading(gun), "musket not loaded yet");
            h.assertTrue(p.getInventory().countItem(ModArsenal.POWDER_AND_BALL.get()) == 2, "wrong ammo spent");
        });
    }

    /** Ammo in the offhand is loaded first (vanilla's arrow order). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void offhandAmmoFirst(PlaytestHelper h) {
        Player p = shooter(h);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(ModArsenal.RIFLE_ROUND.get(), 5));
        p.getInventory().setItem(9, new ItemStack(ModArsenal.RIFLE_ROUND.get(), 10));   // (add() would top up the offhand)
        ItemStack gun = new ItemStack(ModArsenal.LEVER_RIFLE.get());
        h.assertTrue(GunItem.reload(p, gun) == 8, "lever rifle not filled");
        h.assertTrue(p.getOffhandItem().isEmpty(), "offhand rounds not used first");
        h.assertTrue(GunItem.stats(gun).ammoTag() != null && gun.get(ModArsenal.AMMO_TYPE.get()) == ModArsenal.RIFLE_ROUND.get(), "loaded type not remembered");
        h.succeed();
    }

    /** A gun brought to hand can't fire for its draw time; a shot (component change) does not restart it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void drawTimeOnSwitch(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.LIGHT_MACHINE_GUN.get());
        com.kragnoth.creativearsenal.content.arsenal.ArsenalEvents.draw(p, ItemStack.EMPTY, gun);
        h.assertTrue(p.getCooldowns().isOnCooldown(gun), "no draw time");
        Player q = shooter(h);
        ItemStack fired = gun.copy();
        GunItem.setLoaded(fired, 3);
        com.kragnoth.creativearsenal.content.arsenal.ArsenalEvents.draw(q, gun, fired);
        h.assertTrue(!q.getCooldowns().isOnCooldown(gun), "a shot restarted the draw");
        h.succeed();
    }

    static int carried(Player p, net.minecraft.world.item.Item what) {
        return p.getInventory().countItem(what);
    }

    /** A round-at-a-time gun loads one round per step and can stop to fire with what went in. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void roundsReloadStopsToFire(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.LEVER_RIFLE.get());
        GunItem.setLoaded(gun, 2);
        gun.set(ModArsenal.AMMO_TYPE.get(), ModArsenal.RIFLE_ROUND.get());
        p.getInventory().setItem(9, new ItemStack(ModArsenal.RIFLE_ROUND.get(), 20));
        h.assertTrue(GunItem.startReload(p, gun), "reload did not start");
        h.succeedWhen(() -> {
            gun.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            h.assertTrue(GunItem.loaded(gun) >= 4, "rounds not going in one at a time");
            h.assertTrue(GunItem.isReloading(gun), "reload finished too early");
            int had = GunItem.loaded(gun);
            h.assertTrue(GunItem.interruptReload(p, gun) && !GunItem.isReloading(gun), "could not stop to fire");
            h.assertTrue(GunItem.loaded(gun) == had && carried(p, ModArsenal.RIFLE_ROUND.get()) == 20 - (had - 2), "rounds lost on stopping");
        });
    }

    /** A magazine gun fires its chambered round mid-reload by dropping the old magazine at the shooter's feet. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void magazineDropsToFire(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.AUTOLOADING_PISTOL.get());
        GunItem.setLoaded(gun, 5);
        gun.set(ModArsenal.AMMO_TYPE.get(), ModArsenal.PISTOL_ROUND.get());
        p.getInventory().setItem(9, new ItemStack(ModArsenal.PISTOL_ROUND.get(), 20));
        h.assertTrue(GunItem.startReload(p, gun) && GunItem.loaded(gun) == 1, "old magazine not out (one chambered)");
        h.assertTrue(GunItem.interruptReload(p, gun) && GunItem.loaded(gun) == 1, "could not fire the chambered round");
        h.succeedWhen(() -> {
            int dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(4)).stream()
                    .filter(e -> e.getItem().is(ModArsenal.PISTOL_ROUND.get())).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == 4, "the old magazine's 4 rounds were not dropped (" + dropped + ")");
        });
    }

    /** A finished magazine reload keeps the old magazine's rounds; switching away mid-reload re-seats it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void magazineTacticalReload(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.AUTOLOADING_PISTOL.get());
        GunItem.setLoaded(gun, 5);
        gun.set(ModArsenal.AMMO_TYPE.get(), ModArsenal.PISTOL_ROUND.get());
        p.getInventory().setItem(9, new ItemStack(ModArsenal.PISTOL_ROUND.get(), 20));
        GunItem.startReload(p, gun);
        gun.inventoryTick(h.getLevel(), p, null);
        h.assertTrue(GunItem.loaded(gun) == 5 && !GunItem.isReloading(gun), "cancelled reload did not re-seat the magazine");
        GunItem.startReload(p, gun);
        h.succeedWhen(() -> {
            gun.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            h.assertTrue(GunItem.loaded(gun) == 8, "not reloaded to 8");
            h.assertTrue(carried(p, ModArsenal.PISTOL_ROUND.get()) == 17, "rounds lost or duplicated (" + carried(p, ModArsenal.PISTOL_ROUND.get()) + ")");
        });
    }

    /** A muzzle-loader can't fire mid-reload. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void muzzleLoaderCannotInterrupt(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.SCRAP_SHOTGUN.get());
        GunItem.setLoaded(gun, 1);
        p.getInventory().setItem(9, new ItemStack(ModArsenal.GRAPESHOT.get(), 4));
        h.assertTrue(GunItem.startReload(p, gun), "reload did not start");
        h.assertTrue(!GunItem.interruptReload(p, gun) && GunItem.isReloading(gun), "a muzzle-loader fired mid-reload");
        h.succeed();
    }

    /** The HUD's reload timer: start sets the step length beside the finish time; finishing clears both. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void reloadTimerForHud(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.AUTOLOADING_PISTOL.get());
        p.getInventory().setItem(9, new ItemStack(ModArsenal.PISTOL_ROUND.get(), 20));
        long now = h.getLevel().getGameTime();
        h.assertTrue(GunItem.startReload(p, gun), "reload did not start");
        Integer len = gun.get(ModArsenal.RELOAD_LEN.get());
        h.assertTrue(len != null && len == GunItem.stats(gun).reloadTicks() && gun.get(ModArsenal.RELOAD_AT.get()) == now + len, "no step length");
        h.succeedWhen(() -> {
            gun.inventoryTick(h.getLevel(), p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            h.assertTrue(GunItem.loaded(gun) == 8, "not loaded yet");
            h.assertTrue(!gun.has(ModArsenal.RELOAD_AT.get()) && !gun.has(ModArsenal.RELOAD_LEN.get()), "timer left behind");
        });
    }

    /** Every gun has a reload sound set with a finishing sound (a per-round one for ROUNDS guns), all registered. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void everyGunHasReloadSounds(PlaytestHelper h) {
        for (var entry : ModArsenal.tabOrder()) {
            if (!(entry.get() instanceof GunItem gun)) {
                continue;
            }
            var set = gun.stats().sounds();
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun).getPath();
            h.assertTrue(set != null && set.start() != null && set.end() != null, name + ": no start / end sound");
            if (gun.stats().reloadStyle() == com.kragnoth.creativearsenal.content.arsenal.GunStats.Reload.ROUNDS) {
                h.assertTrue(set.round() != null, name + ": no per-round sound");
            }
        }
        h.assertTrue(ModArsenal.SOUNDS.getEntries().stream().allMatch(e -> net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                .containsKey(e.getId())), "a sound is not registered");
        h.succeed();
    }

    /** Quick-draw guns are held one-handed, the rest two-handed; an explicit grip wins; the pose is chosen from the stats. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void gunGripsFollowStats(PlaytestHelper h) {
        for (var entry : ModArsenal.tabOrder()) {
            if (!(entry.get() instanceof GunItem gun)) {
                continue;
            }
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gun).getPath();
            var expected = gun.stats().isPistol() ? com.kragnoth.creativearsenal.content.arsenal.GunStats.Hold.ONE_HAND
                    : com.kragnoth.creativearsenal.content.arsenal.GunStats.Hold.TWO_HAND;
            if (gun.stats().hold() == com.kragnoth.creativearsenal.content.arsenal.GunStats.Hold.HEAVY) {
                continue;   // heavy guns are set to the hip carry in their JSON ("hold": "heavy")
            }
            h.assertTrue(gun.stats().hold() == expected, name + ": grip does not follow draw time");
        }
        h.succeed();
    }

    /** Balls and heavy rounds are drawn as a trace only (no item); the shot and end packets survive the wire; the flight matches the client's. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void tracersReplaceNuggets(PlaytestHelper h) {
        for (var shot : new com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot[] {
                com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot.BALL,
                com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot.PIERCE}) {
            BulletEntity b = new BulletEntity(h.getLevel(), h.makeMockPlayer(GameType.SURVIVAL), 5.0F, shot);
            h.assertTrue(b.getItem().isEmpty(), shot + " round is still drawn as an item");
        }
        var shot = new com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.Shot(42,
                net.minecraft.resources.Identifier.parse("creative_arsenal:pump_shotgun"), (byte) 1, true, false, new Vec3(1.5, 2.0, -3.25), 12.5F,
                new int[] {7, 8}, new Vec3[] {new Vec3(1, 2, 3), new Vec3(1, 2, 3.5)}, new Vec3[] {new Vec3(0, 0, 4), new Vec3(0.25, 0, 4)});
        var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.Shot.CODEC.encode(buf, shot);
        var got = com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.Shot.CODEC.decode(buf);
        h.assertTrue(got.gun().equals(shot.gun()) && got.sparse() && java.util.Arrays.equals(got.ids(), shot.ids())
                && got.from()[1].equals(shot.from()[1]) && got.velocity()[1].distanceTo(shot.velocity()[1]) < 1.0E-5
                && got.muzzle().equals(shot.muzzle()) && got.shooter() == 42 && got.converge() == 12.5F, "shot packet changed on the wire");
        var end = new com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.TraceEnd(new int[] {7}, new Vec3[] {new Vec3(4, 5, 6)});
        buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.TraceEnd.CODEC.encode(buf, end);
        var gotEnd = com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork.TraceEnd.CODEC.decode(buf);
        h.assertTrue(gotEnd.ids()[0] == 7 && gotEnd.at()[0].equals(end.at()[0]), "trace end changed on the wire");
        // the client flies traced rounds itself (TracerRenderer: move, then velocity x 0.99 and 0.012 gravity): the server must match
        BulletEntity round = new BulletEntity(h.getLevel(), h.makeMockPlayer(GameType.SURVIVAL), 5.0F,
                com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot.BALL);
        Vec3 start = h.absoluteVec(new Vec3(4.5, 8.0, 1.5));
        round.setPos(start);
        round.setDeltaMovement(0, 0, 0.5);
        Vec3 p = start, v = new Vec3(0, 0, 0.5);
        for (int i = 0; i < 3; i++) {
            round.tick();
            p = p.add(v);
            v = v.scale(0.99).add(0, -0.012, 0);
        }
        h.assertTrue(round.position().distanceTo(p) < 1.0E-6, "server round flight no longer matches the client tracer");
        h.succeed();
    }

    // ---- relics (seed-42 batch): one test per trait ----

    /** A relic's round fired dead straight (no spread) at a point, carrying the gun's traits and on-hit effects. */
    private static void relicShot(PlaytestHelper h, Player p, net.minecraft.world.item.Item item, Vec3 relTarget) {
        GunStats s = ((GunItem) item).stats();
        aim(p, h, relTarget);
        var b = new com.kragnoth.creativearsenal.content.arsenal.BulletEntity(h.getLevel(), p, s.damage(), s.shot());
        s.onHitEffects().forEach(e -> b.addHitEffect(e.get()));
        b.setRelicTraits(s);
        b.setPos(p.getEyePosition());
        b.shootFromRotation(p, p.getXRot(), p.getYRot(), 0.0F, s.velocity(), 0.0F);
        h.getLevel().addFreshEntity(b);
    }

    /** Endermen no longer shrug off fast rounds (each dodges only 25% of the time); grenades are still always dodged. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void endermenCanBeShot(PlaytestHelper h) {
        Player p = shooter(h);
        var e = h.spawnWithNoFreeWill(EntityType.ENDERMAN, new BlockPos(4, 2, 7));
        var ball = new com.kragnoth.creativearsenal.content.arsenal.BulletEntity(h.getLevel(), p, 6.0F, GunStats.Shot.BALL);
        var grenade = new com.kragnoth.creativearsenal.content.arsenal.BulletEntity(h.getLevel(), p, 6.0F, GunStats.Shot.GRENADE);
        int unseen = 0;
        for (int i = 0; i < 40; i++) {
            if (ball.source(e).is(ModArsenal.BULLET_UNSEEN_DAMAGE)) {
                unseen++;
            }
            h.assertTrue(grenade.source(e).is(ModArsenal.BULLET_DAMAGE), "a grenade got past the enderman's dodge");
        }
        h.assertTrue(unseen > 15 && unseen < 40, "fast rounds landed " + unseen + "/40 times (expect about 30)");
        h.assertTrue(!ball.source(zombie(h, new BlockPos(2, 2, 7))).is(ModArsenal.BULLET_UNSEEN_DAMAGE),
                "only endermen get the unseen round");
        float before = e.getHealth();
        DamageSource hit;
        do {
            hit = ball.source(e);
        } while (!hit.is(ModArsenal.BULLET_UNSEEN_DAMAGE));
        e.invulnerableTime = 0;
        e.hurtServer(h.getLevel(), hit, 6.0F);
        h.assertTrue(e.getHealth() < before, "the unseen round did not hurt the enderman");
        h.succeed();
    }

    /** FoodData shows its exhaustion only in what it saves. */
    private static float exhaustion(Player p) {
        var saved = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);
        p.getFoodData().addAdditionalSaveData(saved);
        return saved.buildResult().getFloatOr("foodExhaustionLevel", 0.0F);
    }

    /** The Flayed God mends its bearer when it hits, and every shot makes them hungrier. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void flayedGodDrinksAndHungers(PlaytestHelper h) {
        Player p = shooter(h);
        p.setHealth(8.0F);
        Zombie z = zombie(h, new BlockPos(4, 2, 7));
        ItemStack gun = new ItemStack(ModArsenal.THE_FLAYED_GOD.get());
        GunItem.setLoaded(gun, 5);
        h.runAfterDelay(10, () -> {
            float hungerBefore = exhaustion(p);
            aim(p, h, new Vec3(4.5, 3.0, 7.5));
            h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "flayed god misfired");
            h.assertTrue(exhaustion(p) > hungerBefore, "no hunger cost");
            relicShot(h, p, ModArsenal.THE_FLAYED_GOD.get(), new Vec3(4.5, 3.0, 7.5));
            h.succeedWhen(() -> {
                h.assertTrue(z.getHealth() < z.getMaxHealth(), "zombie not hit");
                h.assertTrue(p.getHealth() > 8.0F, "shooter not mended");
            });
        });
    }

    /** Shard Culler: a hit that leaves a mob at or below 30% health kills it; a player at low health is spared. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void shardCullerCullsTheWeak(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = zombie(h, new BlockPos(4, 2, 7));
        z.setHealth(12.0F);                     // one 9-damage shard leaves it near 15%: culled, though the shard alone would not kill
        h.runAfterDelay(10, () -> {
            relicShot(h, p, ModArsenal.SHARD_CULLER.get(), new Vec3(4.5, 3.0, 7.5));
            h.succeedWhen(() -> h.assertTrue(!z.isAlive(), "weakened zombie was not culled"));
        });
    }

    /** Lightning Fork: one hit arcs on to the zombies standing near the first. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void lightningForkArcs(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie first = zombie(h, new BlockPos(4, 2, 7));
        Zombie second = zombie(h, new BlockPos(6, 2, 8));
        Zombie third = zombie(h, new BlockPos(2, 2, 8));
        h.runAfterDelay(10, () -> {
            relicShot(h, p, ModArsenal.LIGHTNING_FORK.get(), new Vec3(4.5, 3.0, 7.5));
            h.succeedWhen(() -> {
                h.assertTrue(first.getHealth() < first.getMaxHealth(), "first zombie not hit");
                h.assertTrue(second.getHealth() < second.getMaxHealth() && third.getHealth() < third.getMaxHealth(), "the arc did not jump");
                h.assertTrue(p.getHealth() == p.getMaxHealth(), "the arc struck its shooter");
            });
        });
    }

    /** Blasphemy's burst leaves a cloud carrying its rot (wither). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void blasphemyLeavesRot(PlaytestHelper h) {
        Player p = shooter(h);
        ItemStack gun = new ItemStack(ModArsenal.BLASPHEMY.get());
        GunItem.setLoaded(gun, 1);
        aim(p, h, new Vec3(4.5, 1.0, 7.5));
        h.assertTrue(GunItem.fire(h.getLevel(), p, gun), "blasphemy misfired");
        h.succeedWhen(() -> h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class,
                p.getBoundingBox().inflate(14)).stream().anyMatch(c -> c.getOwner() == p && c.getRadius() > 2.6F),
                "no rot cloud"));
    }

    // ---- gun data (data/<ns>/arsenal/guns/<gun>.json)

    /** Every gun's stats survive JSON and back unchanged (what GunData and the client sync rely on). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void gunStatsRoundTripJson(PlaytestHelper h) {
        for (var entry : ModArsenal.ITEMS.getEntries()) {
            if (entry.get() instanceof GunItem gun) {
                var before = com.kragnoth.creativearsenal.content.arsenal.GunStatsJson.write(gun.stats());
                com.kragnoth.creativearsenal.content.arsenal.GunStatsJson.read(gun.stats(), before.deepCopy());
                var after = com.kragnoth.creativearsenal.content.arsenal.GunStatsJson.write(gun.stats());
                h.assertTrue(before.equals(after), entry.getId() + " changed through JSON: " + before + " -> " + after);
            }
        }
        h.succeed();
    }

    /**
     * Dev only: with CE_EXPORT_GUN_JSON set to a folder, writes every gun's current stats there as gun data files (run
     * `CE_EXPORT_GUN_JSON=... ./gradlew runGameTestServer`, then copy them into data/creative_arsenal/arsenal/guns).
     */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void exportGunJson(PlaytestHelper h) {
        String dir = System.getenv("CE_EXPORT_GUN_JSON");
        if (dir != null && !dir.isBlank()) {
            var gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();
            try {
                java.nio.file.Files.createDirectories(java.nio.file.Path.of(dir));
                for (var entry : ModArsenal.ITEMS.getEntries()) {
                    if (entry.get() instanceof GunItem gun) {
                        java.nio.file.Files.writeString(java.nio.file.Path.of(dir, entry.getId().getPath() + ".json"),
                                gson.toJson(com.kragnoth.creativearsenal.content.arsenal.GunStatsJson.write(gun.stats())) + "\n");
                    }
                }
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }
        h.succeed();
    }

    /** The seed-42 guns get their stats from JSON (Spark Caster: redstone, arcs) and every one of them fires. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void s42GunsLoadFromJsonAndFire(PlaytestHelper h) {
        Player p = shooter(h);
        GunStats spark = ModArsenal.SPARK_CASTER.get().stats();
        h.assertTrue(spark.ammo().get() == net.minecraft.world.item.Items.REDSTONE && spark.chainJumps() == 2, "Spark Caster did not take its JSON");
        for (var gun : java.util.List.of(ModArsenal.REVOLVING_CARBINE, ModArsenal.BUNTLINE, ModArsenal.RIVET_DRILL, ModArsenal.PUNT_GUN,
                ModArsenal.GRANDLE_VOLLEY_GUN, ModArsenal.TRENCH_PIKE, ModArsenal.HAMMER_LAUNCHER, ModArsenal.FAN_PISTOL, ModArsenal.RIVET_DRIVER,
                ModArsenal.KILN_MORTAR, ModArsenal.DRUM_MORTAR, ModArsenal.TRUSS_LINE_THROWER, ModArsenal.SPARK_CASTER, ModArsenal.GILDED_GLORY,
                ModArsenal.COGLOADER, ModArsenal.COIL_REPEATER, ModArsenal.THUNDERHEAD_VOLLEY_GUN, ModArsenal.FIELD_GUN)) {
            ItemStack stack = new ItemStack(gun.get());
            GunItem.setLoaded(stack, 1);
            if (gun.get().stats().air() > 0) {
                ItemStack tank = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("create", "copper_backtank")));
                tank.set(com.simibubi.create.AllDataComponents.BACKTANK_AIR,
                        com.simibubi.create.content.equipment.armor.BacktankUtil.maxAir(tank));
                p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, tank);
            }
            aim(p, h, new Vec3(4.5, 2.5, 8.5));
            h.assertTrue(GunItem.fire(h.getLevel(), p, stack), gun.getId() + " did not fire");
        }
        h.succeed();
    }

    /** The Trench Pike's bayonet adds +6 melee damage in the main hand. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void trenchPikeBayonet(PlaytestHelper h) {
        double[] extra = {0};
        new ItemStack(ModArsenal.TRENCH_PIKE.get()).forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) {
                extra[0] += mod.amount();
            }
        });
        h.assertTrue(extra[0] >= 6.0, "no bayonet damage (" + extra[0] + ")");
        h.succeed();
    }

    // ---- crafting (0.25.2)

    /** An Oil Can dose restores a quarter of a worn gun's condition and costs 50 mB; a dry can does nothing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void oilCanRepairsGun(PlaytestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack gun = new ItemStack(ModArsenal.MUSKET.get());
        gun.setDamageValue(gun.getMaxDamage() - 1);
        ItemStack can = new ItemStack(com.kragnoth.creativeengineering.registry.ModItems.OIL_CAN.get());
        h.assertFalse(GunItem.oil(gun, can, p), "a dry can oiled the gun");
        var tank = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.handler(net.neoforged.neoforge.transfer.access.ItemAccess.forStack(can));
        com.kragnoth.creativeengineering.util.Slots.fill(tank, new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.LUBRICANT.source.get(), 1000), false);
        int before = gun.getDamageValue();
        h.assertTrue(GunItem.oil(gun, can, p), "oiling failed");
        int restored = before - gun.getDamageValue();
        int want = (int) Math.round(gun.getMaxDamage() * 0.25);
        h.assertTrue(Math.abs(restored - want) <= 1, "restored " + restored + ", wanted " + want);
        int left = com.kragnoth.creativeengineering.util.Slots.fluid(
                com.kragnoth.creativeengineering.content.petroleum.OilCanItem.handler(net.neoforged.neoforge.transfer.access.ItemAccess.forStack(can)), 0).getAmount();
        h.assertTrue(left == 950, "can holds " + left + " mB after one dose");
        gun.setDamageValue(0);
        h.assertFalse(GunItem.oil(gun, can, p), "oiled a gun in perfect condition");
        h.succeed();
    }

    /** Right-clicking a worn gun's slot with an Oil Can on the cursor, or the other way round, takes exactly one dose from that can. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void oilingAGunCostsOneDose(PlaytestHelper h) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        int dose = com.kragnoth.creativeengineering.content.petroleum.Lubrication.DOSE;
        var bench = new net.minecraft.world.SimpleContainer(1);
        var slot = new net.minecraft.world.inventory.Slot(bench, 0, 0, 0);
        for (boolean canOnCursor : new boolean[] {true, false}) {
            ItemStack gun = new ItemStack(ModArsenal.MUSKET.get());
            gun.setDamageValue(gun.getMaxDamage() - 1);
            ItemStack can = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.full();
            int before = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.amount(can);
            bench.setItem(0, canOnCursor ? gun : can);
            boolean used = canOnCursor
                    ? gun.overrideOtherStackedOnMe(can, slot, net.minecraft.world.inventory.ClickAction.SECONDARY, p, net.minecraft.world.entity.SlotAccess.of(() -> can, st -> {}))
                    : gun.overrideStackedOnOther(slot, net.minecraft.world.inventory.ClickAction.SECONDARY, p);
            String how = canOnCursor ? "can on the cursor" : "gun on the cursor";
            h.assertTrue(used && gun.getDamageValue() < gun.getMaxDamage() - 1, how + ": gun not oiled");
            int after = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.amount(can);
            h.assertTrue(can.getCount() == 1 && before - after == dose, how + ": can went from " + before + " to " + after + " mB");
            h.assertTrue(bench.getItem(0) == (canOnCursor ? gun : can), how + ": the slot's stack was replaced");
        }
        h.succeed();
    }

    /** Every gun has a recipe (tier 0 at the crafting table, the rest by sequenced assembly), and so does every round. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void everyGunAndRoundHasARecipe(PlaytestHelper h) {
        var rm = h.getLevel().recipeAccess();
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (var holder : ModArsenal.ITEMS.getEntries()) {
            String id = holder.getId().getPath();
            boolean gun = holder.get() instanceof GunItem;
            boolean ammo = java.util.Set.of("powder_and_ball", "grapeshot", "pistol_round", "rifle_round", "shotgun_shell", "rivet", "flare",
                    "grenade_round", "kerosene_canister", "magnum_round", "heavy_round", "harpoon_bolt", "rocket", "napalm_canister",
                    "diesel_canister", "incense").contains(id);
            if (!gun && !ammo) {
                continue;
            }
            boolean found = false;
            for (String kind : new String[] {"crafting", "sequenced_assembly", "die_pressing", "deploying", "filling", "mixing"}) {
                found |= rm.byKey(Playtests.recipe(CreativeArsenal.id(kind + "/" + id))).isPresent();
            }
            if (!found) {
                missing.add(id);
            }
        }
        h.assertTrue(missing.isEmpty(), "no recipe for " + missing);
        h.succeed();
    }

    /** The blueprint loot tables load and roll blueprints. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void blueprintLootRolls(PlaytestHelper h) {
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                CreativeArsenal.id("chests/blueprints_relic"));
        var table = h.getLevel().getServer().reloadableRegistries().getLootTable(key);
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(h.getLevel())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.ZERO)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        var drops = table.getRandomItems(params);
        h.assertTrue(!drops.isEmpty() && drops.get(0).is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                CreativeArsenal.id("blueprints"))), "relic table rolled " + drops);
        h.succeed();
    }

    /** Every gun's JSON carries its third-person muzzle (tools/stylekit/gun_muzzles.py): ahead of the eyes, right side. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void everyGunHasAMuzzle(PlaytestHelper h) {
        java.util.List<String> bad = new java.util.ArrayList<>();
        for (var holder : ModArsenal.ITEMS.getEntries()) {
            if (holder.get() instanceof GunItem) {
                float[] m = GunItem.stats(new ItemStack(holder.get())).muzzle();
                if (m == null || m[0] < 0.5F || m[0] > 4.0F || m[1] < 0.0F || Math.abs(m[2]) > 1.5F) {
                    bad.add(holder.getId().getPath() + "=" + java.util.Arrays.toString(m));
                }
            }
        }
        h.assertTrue(bad.isEmpty(), "muzzles missing or odd: " + bad);
        h.succeed();
    }

    // ---- armed mobs

    /** A zombie handed an empty gun picks up the gun goal, reloads it, and shoots the target it is set on. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void armedZombieReloadsAndShoots(PlaytestHelper h) {
        h.removeBarriers();
        var pig = h.spawn(EntityType.PIG, new BlockPos(4, 2, 9));
        pig.setNoAi(true);
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        ItemStack gun = new ItemStack(ModArsenal.PIPE_PISTOL.get());
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, gun);
        h.runAfterDelay(2, () -> {
            h.assertTrue(z.goalSelector.getAvailableGoals().stream().anyMatch(
                    w -> w.getGoal() instanceof com.kragnoth.creativearsenal.content.arsenal.GunAttackGoal), "zombie has no gun goal");
            GunItem.setLoaded(z.getMainHandItem(), 0);   // starts empty: it must reload first
            z.setTarget(pig);
        });
        h.succeedWhen(() -> h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the zombie never shot the pig"));
    }

    /** The damage config multiplies gun hits: at playerGunDamage 2 a musket ball kills a full-health zombie it would only wound. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void gunDamageConfigScales(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = zombie(h, new BlockPos(4, 2, 7));
        var cfg = com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig.PLAYER_GUN_DAMAGE;
        double old = cfg.get();
        cfg.set(2.0);
        h.runAfterDelay(10, () -> relicShot(h, p, ModArsenal.MUSKET.get(), new Vec3(4.5, 3.0, 7.5)));   // 14 damage, x2
        h.succeedWhen(() -> {
            h.assertTrue(!z.isAlive(), "doubled musket ball did not kill the zombie");
            cfg.set(old);
        });
    }
}
