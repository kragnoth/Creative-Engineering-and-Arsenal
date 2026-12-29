package com.kragnoth.creativearsenal.gametest;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.ArmourSets;
import com.kragnoth.creativearsenal.content.armour.CuriosCompat;
import com.kragnoth.creativearsenal.content.armour.CuriosPresent;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativearsenal.registry.ModSuits;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What each suit and undersuit does for its wearer, the Foundry Plate in real lava, and the ways to put a suit on. Dev
 * only. The mock player isn't ticked, so armour's own attributes never reach it: what refresh changes is the set bonus.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class SuitEffectPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private SuitEffectPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, SuitEffectPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, SuitEffectPlaytests.class);
    }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static ItemStack piece(String suit, int i) {
        return new ItemStack(ModSuits.ITEMS.get(suit).get(i).get());
    }

    /** Dresses it in the first n pieces of a suit and nothing else. */
    private static void wear(LivingEntity e, String suit, int n) {
        for (int i = 0; i < 4; i++) {
            e.setItemSlot(SLOTS[i], i < n ? piece(suit, i) : ItemStack.EMPTY);
        }
        if (e instanceof Player p) {
            ArmourSets.refresh(p);
        }
    }

    private static Player player(PlaytestHelper h) {
        h.removeBarriers();
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absoluteVec(new Vec3(4.5, 3.0, 4.5)));
        return p;
    }

    /** One attribute a set changes for a player, by how much, from how many pieces on. */
    private record Gain(String suit, int pieces, Holder<Attribute> attribute, double amount) {}

    /** docs/arsenal-spec.md "Armour suits"; a walking speed of 0.1 makes 5% 0.005. */
    private static final List<Gain> GAINS = List.of(
            new Gain("scrapwright_rig", 4, Attributes.ARMOR, 2), new Gain("scrapwright_rig", 4, Attributes.ARMOR_TOUGHNESS, 0.5),
            new Gain("prospectors_kit", 2, Attributes.MINING_EFFICIENCY, 2), new Gain("prospectors_kit", 4, Attributes.BLOCK_BREAK_SPEED, 0.2),
            new Gain("prospectors_kit", 4, Attributes.LUCK, 1),
            new Gain("millwright_harness", 4, Attributes.BLOCK_INTERACTION_RANGE, 1.5), new Gain("millwright_harness", 4, Attributes.ENTITY_INTERACTION_RANGE, 0.5),
            new Gain("millwright_harness", 4, Attributes.STEP_HEIGHT, 0.4),
            new Gain("foundry_plate", 2, Attributes.BURNING_TIME, -0.75), new Gain("foundry_plate", 4, Attributes.KNOCKBACK_RESISTANCE, 0.2),
            new Gain("foundry_plate", 4, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.5), new Gain("foundry_plate", 4, Attributes.MOVEMENT_SPEED, -0.008),
            new Gain("refinery_hazard_suit", 4, Attributes.BURNING_TIME, -0.5),
            new Gain("salvage_diver", 2, Attributes.OXYGEN_BONUS, 2), new Gain("salvage_diver", 4, Attributes.OXYGEN_BONUS, 10),
            new Gain("salvage_diver", 4, Attributes.WATER_MOVEMENT_EFFICIENCY, 0.6), new Gain("salvage_diver", 4, Attributes.SUBMERGED_MINING_SPEED, 0.8),
            new Gain("trench_kit", 4, Attributes.MOVEMENT_SPEED, 0.005), new Gain("fogwalker", 4, Attributes.MOVEMENT_SPEED, 0.005),
            new Gain("penitents_cage", 4, Attributes.MAX_HEALTH, -4));

    /** Each suit's attribute bonuses come with its second or fourth piece, go with any piece taken off, and never touch another. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void suitBonusesComeAndGo(PlaytestHelper h) {
        Player p = player(h);
        List<Holder<Attribute>> watched = GAINS.stream().map(Gain::attribute).distinct().toList();
        Map<Holder<Attribute>, Double> bare = new java.util.HashMap<>();
        watched.forEach(a -> bare.put(a, p.getAttributeValue(a)));
        for (String suit : GAINS.stream().map(Gain::suit).distinct().toList()) {
            for (int off = -1; off < 6; off++) {          // all on; without each piece in turn; two on; none
                int count = off < 0 ? 4 : off < 4 ? 3 : off == 4 ? 2 : 0;
                wear(p, suit, off < 4 ? 4 : count);
                if (off >= 0 && off < 4) {
                    p.setItemSlot(SLOTS[off], ItemStack.EMPTY);
                    ArmourSets.refresh(p);
                }
                for (Holder<Attribute> a : watched) {
                    double want = GAINS.stream().filter(g -> g.suit().equals(suit) && g.attribute().equals(a) && count >= g.pieces()).mapToDouble(Gain::amount).sum();
                    double got = p.getAttributeValue(a) - bare.get(a);
                    h.assertTrue(Math.abs(got - want) < 1.0E-4, suit + " with " + count + " pieces: " + a.getRegisteredName() + " changed by " + got + ", expected " + want);
                }
            }
        }
        h.succeed();
    }

    /** A bonus follows the armour through the player's own tick, which is what refreshes it in play. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void playerTickRefreshesBonuses(PlaytestHelper h) {
        Player p = player(h);
        double bare = p.getAttributeValue(Attributes.STEP_HEIGHT);
        for (int n : new int[] {4, 3}) {
            for (int i = 0; i < 4; i++) {
                p.setItemSlot(SLOTS[i], i < n ? piece("millwright_harness", i) : ItemStack.EMPTY);
            }
            net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(p);   // tickCount 0: a refresh tick
            double gain = p.getAttributeValue(Attributes.STEP_HEIGHT) - bare;
            h.assertTrue(Math.abs(gain - (n == 4 ? 0.4 : 0.0)) < 1.0E-4, n + " pieces after a tick: step height changed by " + gain);
        }
        h.succeed();
    }

    /** Effects a suit keeps off don't take on its wearer, and do as soon as it has a piece too few. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void suitsKeepEffectsOff(PlaytestHelper h) {
        record Ward(String suit, int pieces, List<Holder<MobEffect>> effects) {}
        Player p = player(h);
        for (Ward w : List.of(new Ward("refinery_hazard_suit", 2, List.of(MobEffects.POISON, MobEffects.NAUSEA)),
                new Ward("refinery_hazard_suit", 4, List.of(MobEffects.HUNGER, MobEffects.WITHER)),
                new Ward("fogwalker", 4, List.of(MobEffects.DARKNESS, MobEffects.BLINDNESS)),
                new Ward("night_choir", 2, List.of(MobEffects.DARKNESS)))) {
            for (Holder<MobEffect> effect : w.effects()) {
                for (int n : new int[] {w.pieces(), w.pieces() - 1}) {
                    wear(p, w.suit(), n);
                    p.removeAllEffects();
                    p.addEffect(new MobEffectInstance(effect, 200));
                    h.assertTrue(p.hasEffect(effect) == (n < w.pieces()), effect.getRegisteredName() + (n < w.pieces() ? " kept off by " : " took despite ")
                            + n + " pieces of " + w.suit());
                }
            }
        }
        h.succeed();
    }

    /** The Fogwalker gives night vision, only as a full set. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void fogwalkerSeesInTheDark(PlaytestHelper h) {
        Player p = player(h);
        wear(p, "fogwalker", 3);
        h.assertTrue(!p.hasEffect(MobEffects.NIGHT_VISION), "night vision with three pieces");
        wear(p, "fogwalker", 4);
        h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION), "no night vision with all four");
        h.succeed();
    }

    /** The Penitent's Cage heals 12% of what its wearer deals, by hand and by gun, and nothing with a piece off. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void penitentDrinks(PlaytestHelper h) {
        Player p = player(h);
        var z = ArsenalPlaytests.zombie(h, new BlockPos(4, 3, 8));
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        for (int n : new int[] {4, 3}) {
            wear(p, "penitents_cage", n);
            for (boolean gun : new boolean[] {false, true}) {
                p.setHealth(5.0F);
                z.setHealth(200.0F);
                z.invulnerableTime = 0;
                var source = gun ? new com.kragnoth.creativearsenal.content.arsenal.BulletEntity(h.getLevel(), p, 20.0F,
                        com.kragnoth.creativearsenal.content.arsenal.GunStats.Shot.BALL).source(z) : p.damageSources().playerAttack(p);
                z.hurtServer(h.getLevel(), source, 20.0F);
                float dealt = 200.0F - z.getHealth(), healed = p.getHealth() - 5.0F;
                h.assertTrue(dealt > 5.0F, "dealt only " + dealt);
                h.assertTrue(Math.abs(healed - (n == 4 ? 0.12F * dealt : 0.0F)) < 0.01F, n + " pieces, " + (gun ? "gun: " : "hand: ") + dealt + " dealt healed " + healed);
            }
        }
        h.succeed();
    }

    /** The Night Choir is faster and hits harder in the dark (inside the floor) and not in the light (by glowstone). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void nightChoirWakesInTheDark(PlaytestHelper h) {
        Player p = player(h);
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED), attack = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
        h.setBlock(new BlockPos(8, 3, 8), Blocks.GLOWSTONE);
        h.succeedWhen(() -> {
            for (boolean dark : new boolean[] {true, false}) {
                for (int n : new int[] {4, 3}) {
                    p.setPos(h.absoluteVec(dark ? new Vec3(4.5, 1.0, 4.5) : new Vec3(9.5, 3.0, 8.5)));
                    wear(p, "night_choir", n);
                    boolean on = dark && n == 4;
                    double faster = p.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed, harder = p.getAttributeValue(Attributes.ATTACK_DAMAGE) - attack;
                    h.assertTrue(Math.abs(faster - (on ? 0.01 : 0)) < 1.0E-4 && Math.abs(harder - (on ? 2 : 0)) < 1.0E-4, n + " pieces, "
                            + (dark ? "dark" : "light") + " (" + h.getLevel().getMaxLocalRawBrightness(p.blockPosition()) + "): speed +" + faster + ", attack +" + harder);
                }
            }
        });
    }

    /** The Trench Kit's 20% off is on the gun's real timer; its spread tightens with the second piece and again with the fourth. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void trenchKitReloadsFaster(PlaytestHelper h) {
        Player p = player(h);
        p.getInventory().setItem(9, new ItemStack(ModArsenal.PISTOL_ROUND.get(), 20));
        for (int[] want : new int[][] {{1, 40, 10000}, {2, 40, 8500}, {4, 32, 7225}}) {   // pieces, ticks (40 bare), spread
            wear(p, "trench_kit", want[0]);
            ItemStack gun = new ItemStack(ModArsenal.AUTOLOADING_PISTOL.get());
            p.getInventory().setItem(0, gun);
            h.assertTrue(GunItem.startReload(p, gun), "no reload");
            long ticks = gun.get(ModArsenal.RELOAD_AT.get()) - h.getLevel().getGameTime();
            h.assertTrue(ticks == want[1], want[0] + " pieces: reloads in " + ticks + " ticks, expected " + want[1]);
            h.assertTrue(Math.abs(ArmourSets.spreadScale(p) - want[2] / 10000.0F) < 1.0E-3F, want[0] + " pieces: spread x" + ArmourSets.spreadScale(p));
        }
        h.succeed();
    }

    // ---- Foundry Plate in lava. Husks, which don't burn in daylight, in pits in the floor.

    private static LivingEntity husk(PlaytestHelper h, int x, int z, int pieces) {
        var husk = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x + 0.5, 2.0, z + 0.5));
        for (int i = 0; i < 4; i++) {
            husk.setItemSlot(SLOTS[i], i >= 4 - pieces ? piece("foundry_plate", i) : ItemStack.EMPTY);
        }
        return husk;
    }

    /** Two seconds in lava: nothing in the whole suit, not even alight afterwards; hurt and alight without the helmet. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void foundryPlateStandsInLava(PlaytestHelper h) {
        h.setBlock(new BlockPos(4, 2, 4), Blocks.LAVA);
        h.setBlock(new BlockPos(11, 2, 4), Blocks.LAVA);
        LivingEntity suited = husk(h, 4, 4, 4), bare = husk(h, 11, 4, 3);
        h.runAfterDelay(40, () -> {
            h.assertTrue(suited.isInLava() && bare.isInLava(), "not in the lava: " + suited.isInLava() + ", " + bare.isInLava());
            h.assertTrue(suited.getHealth() == suited.getMaxHealth(), "lava hurt the full suit: " + suited.getHealth());
            h.assertTrue(bare.getHealth() < bare.getMaxHealth() && bare.isOnFire(), "lava spared three pieces: " + bare.getHealth());
            Vec3 dry = h.absoluteVec(new Vec3(7.5, 3.0, 9.5));
            suited.teleportTo(dry.x, dry.y, dry.z);
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(!suited.isInLava() && !suited.isOnFire() && suited.getHealth() == suited.getMaxHealth(),
                    "out of the lava: alight " + suited.isOnFire() + ", health " + suited.getHealth());
            h.succeed();
        });
    }

    /** One step of the game's own lava movement carries a full suit lavaSuitSpeed times as far on as three pieces. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void foundryPlateWadesFaster(PlaytestHelper h) {
        for (int x = 3; x <= 5; x++) {
            h.setBlock(new BlockPos(x, 2, 4), Blocks.LAVA);
            h.setBlock(new BlockPos(x, 2, 8), Blocks.LAVA);
        }
        LivingEntity suited = husk(h, 4, 4, 4), bare = husk(h, 4, 8, 3);
        h.runAfterDelay(5, () -> {
            for (double speed : new double[] {1.75, 1.0, 3.0}) {
                RoundEffectPlaytests.with(ArsenalConfig.LAVA_SUIT_SPEED, speed, () -> {
                    double[] left = new double[2];
                    for (int i = 0; i < 2; i++) {
                        LivingEntity e = i == 0 ? suited : bare;
                        h.assertTrue(e.isInLava(), "not in the lava");
                        e.setPos(h.absoluteVec(new Vec3(4.5, 2.0, i == 0 ? 4.5 : 8.5)));
                        Vec3 push = h.absoluteVec(new Vec3(1, 0, 0)).subtract(h.absoluteVec(Vec3.ZERO)).scale(0.1);
                        e.setDeltaMovement(push);
                        e.travel(Vec3.ZERO);
                        left[i] = e.getDeltaMovement().horizontalDistance();
                    }
                    h.assertTrue(left[1] > 0.01 && Math.abs(left[0] / left[1] - speed) < 0.01, "at lavaSuitSpeed " + speed + " keeps "
                            + left[0] + " of its motion, " + left[1] + " without the helmet");
                });
            }
            h.succeed();
        });
    }

    // ---- undersuits, in Curios' body slot

    private static void under(PlaytestHelper h, Player p, String cloth) {
        ItemStack stack = cloth == null ? ItemStack.EMPTY : new ItemStack(ModSuits.UNDERSUITS.get(cloth).get());
        h.assertTrue(CuriosCompat.equipBody(p, stack), "the player has no Curios body slot");
        h.assertTrue(CuriosCompat.wornCloth(p).equals(java.util.Optional.ofNullable(cloth)), "wears " + CuriosCompat.wornCloth(p) + ", put on " + cloth);
        ArmourSets.refresh(p);
    }

    /** Each undersuit's attribute alone, and the second one it gives only under two pieces of its own suit. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void undersuitAttributes(PlaytestHelper h) {
        record Under(String cloth, String suit, Holder<Attribute> attribute, double amount) {}
        h.assertTrue(CuriosPresent.LOADED, "Curios is missing from the test run");
        Player p = player(h);
        for (Under u : List.of(new Under("canvas", null, Attributes.BLOCK_BREAK_SPEED, 0.05), new Under("canvas", "prospectors_kit", Attributes.LUCK, 1),
                new Under("dark", null, Attributes.SNEAKING_SPEED, 0.1),
                new Under("leather", null, Attributes.ARMOR, 1), new Under("leather", "scrapwright_rig", Attributes.ARMOR_TOUGHNESS, 1),
                new Under("oilskin", null, Attributes.BLOCK_INTERACTION_RANGE, 0.5), new Under("oilskin", "millwright_harness", Attributes.ENTITY_INTERACTION_RANGE, 0.5),
                new Under("quilted", null, Attributes.BURNING_TIME, -0.2), new Under("quilted", "foundry_plate", Attributes.KNOCKBACK_RESISTANCE, 0.05),
                new Under("rubber", "refinery_hazard_suit", Attributes.OXYGEN_BONUS, 1), new Under("rubber", "salvage_diver", Attributes.OXYGEN_BONUS, 1),
                new Under("sackcloth", "penitents_cage", Attributes.MAX_HEALTH, 2), new Under("shroud", null, Attributes.ARMOR_TOUGHNESS, 1))) {
            for (int n : new int[] {0, 1, 2}) {
                String suit = u.suit() == null ? "trench_kit" : u.suit();       // the Trench Kit changes none of these
                under(h, p, null);
                wear(p, suit, n);
                double without = p.getAttributeValue(u.attribute());
                under(h, p, u.cloth());
                double gain = p.getAttributeValue(u.attribute()) - without, want = u.suit() == null || n == 2 ? u.amount() : 0.0;
                h.assertTrue(Math.abs(gain - want) < 1.0E-4, u.cloth() + " under " + n + " pieces of " + suit + ": " + u.attribute().getRegisteredName()
                        + " changed by " + gain + ", expected " + want);
                under(h, p, null);
                h.assertTrue(Math.abs(p.getAttributeValue(u.attribute()) - without) < 1.0E-4, u.cloth() + " off: its bonus stayed");
            }
        }
        h.succeed();
    }

    /** What undersuits do besides attributes: the dark's night vision, the olive's reload, rubber and shroud wards, sackcloth's healing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void undersuitEffects(PlaytestHelper h) {
        h.assertTrue(CuriosPresent.LOADED, "Curios is missing from the test run");
        Player p = player(h);
        for (String suit : List.of("fogwalker", "night_choir")) {
            for (int n : new int[] {1, 2}) {
                wear(p, suit, n);
                p.removeAllEffects();
                under(h, p, "dark");
                h.assertTrue(p.hasEffect(MobEffects.NIGHT_VISION) == (n == 2), "dark undersuit under " + n + " pieces of " + suit + ": " + p.getActiveEffects());
            }
        }
        for (int n : new int[] {1, 2}) {
            wear(p, "trench_kit", n);
            under(h, p, "olive");
            h.assertTrue(Math.abs(ArmourSets.reloadScale(p) - (n == 2 ? 0.95F : 1.0F)) < 1.0E-3F, "olive under " + n + " pieces: reload x" + ArmourSets.reloadScale(p));
        }
        wear(p, "trench_kit", 0);
        for (var ward : Map.of("rubber", MobEffects.NAUSEA, "shroud", MobEffects.DARKNESS).entrySet()) {
            for (String cloth : new String[] {ward.getKey(), null}) {
                p.removeAllEffects();
                under(h, p, cloth);
                p.addEffect(new MobEffectInstance(ward.getValue(), 200));
                h.assertTrue(p.hasEffect(ward.getValue()) == (cloth == null), ward.getValue().getRegisteredName() + " with " + cloth + " on: " + p.getActiveEffects());
            }
        }
        var z = ArsenalPlaytests.zombie(h, new BlockPos(4, 3, 8));
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        z.setHealth(200.0F);
        p.removeAllEffects();
        under(h, p, "sackcloth");
        p.setHealth(5.0F);
        z.hurtServer(h.getLevel(), p.damageSources().playerAttack(p), 100.0F);
        float dealt = 200.0F - z.getHealth(), healed = p.getHealth() - 5.0F;
        h.assertTrue(dealt > 50.0F && Math.abs(healed - 0.02F * dealt) < 0.01F, "sackcloth: " + dealt + " dealt healed " + healed);
        h.succeed();
    }

    // ---- putting it on

    /** A dispenser puts every piece of every suit on an armour stand before it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void dispenserDresses(PlaytestHelper h) {
        BlockPos at = new BlockPos(5, 3, 5);
        h.setBlock(at, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.UP));
        var stand = h.spawn(EntityType.ARMOR_STAND, new Vec3(5.5, 4.0, 5.5));
        DispenserBlockEntity dispenser = h.getBlockEntity(at);
        for (String suit : ModSuits.ITEMS.keySet()) {
            for (int i = 0; i < 4; i++) {
                ItemStack piece = piece(suit, i);
                dispenser.setItem(0, piece.copy());
                h.getBlockState(at).tick(h.getLevel(), h.absolutePos(at), h.getLevel().getRandom());
                h.assertTrue(ItemStack.matches(piece, stand.getItemBySlot(SLOTS[i])) && dispenser.getItem(0).isEmpty(),
                        "the stand wears " + stand.getItemBySlot(SLOTS[i]) + ", the dispenser holds " + dispenser.getItem(0) + ", not " + piece);
                stand.setItemSlot(SLOTS[i], ItemStack.EMPTY);
            }
        }
        h.succeed();
    }

    /** Using a piece in hand puts it on in its own slot, and swaps it with what was there. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void useInHandDresses(PlaytestHelper h) {
        Player p = player(h);
        for (String suit : ModSuits.ITEMS.keySet()) {
            for (int i = 0; i < 4; i++) {
                ItemStack before = p.getItemBySlot(SLOTS[i]).copy();
                ItemStack piece = piece(suit, i);
                p.setItemInHand(InteractionHand.MAIN_HAND, piece.copy());
                var result = p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                h.assertTrue(ItemStack.matches(piece, p.getItemBySlot(SLOTS[i])), "using " + piece + " put on " + p.getItemBySlot(SLOTS[i]));
                h.assertTrue(result instanceof net.minecraft.world.InteractionResult.Success s && s.heldItemTransformedTo() != null
                        && ItemStack.matches(before, s.heldItemTransformedTo()), "using " + piece + " over " + before + " gave " + result);
            }
        }
        h.succeed();
    }

    /** The pieces' own protection is the table in docs/arsenal-spec.md. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void suitProtection(PlaytestHelper h) {
        record Row(String suit, int[] armour, double toughness, double knockback) {}
        for (Row r : List.of(new Row("scrapwright_rig", new int[] {1, 4, 3, 1}, 0, 0), new Row("prospectors_kit", new int[] {2, 4, 4, 1}, 0, 0),
                new Row("millwright_harness", new int[] {2, 5, 5, 2}, 1, 0), new Row("foundry_plate", new int[] {3, 8, 6, 3}, 2.5, 0.15),
                new Row("refinery_hazard_suit", new int[] {3, 7, 6, 3}, 2, 0.05), new Row("salvage_diver", new int[] {2, 5, 4, 2}, 1, 0),
                new Row("trench_kit", new int[] {2, 6, 5, 2}, 1, 0), new Row("fogwalker", new int[] {3, 7, 6, 3}, 2, 0),
                new Row("penitents_cage", new int[] {3, 8, 6, 3}, 3, 0.1), new Row("night_choir", new int[] {3, 7, 6, 3}, 3, 0))) {
            for (int i = 0; i < 4; i++) {
                double[] got = new double[3];
                piece(r.suit(), i).forEachModifier(SLOTS[i], (attribute, modifier) -> {
                    int k = attribute.equals(Attributes.ARMOR) ? 0 : attribute.equals(Attributes.ARMOR_TOUGHNESS) ? 1 : attribute.equals(Attributes.KNOCKBACK_RESISTANCE) ? 2 : -1;
                    if (k >= 0) {
                        got[k] += modifier.amount();
                    }
                });
                h.assertTrue(got[0] == r.armour()[i] && Math.abs(got[1] - r.toughness()) < 1.0E-4 && Math.abs(got[2] - r.knockback()) < 1.0E-4,
                        piece(r.suit(), i) + ": armour " + got[0] + ", toughness " + got[1] + ", knockback resistance " + got[2]);
            }
        }
        h.succeed();
    }
}
