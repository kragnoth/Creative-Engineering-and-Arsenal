package com.kragnoth.creativearsenal.gametest;

import static com.kragnoth.creativearsenal.gametest.ArsenalPlaytests.shooter;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.vanilla.BetterCombatThrust;
import com.kragnoth.creativearsenal.content.vanilla.MaceSlam;
import com.kragnoth.creativearsenal.content.vanilla.PlantedThrust;
import com.kragnoth.creativearsenal.content.vanilla.SpearThrow;
import com.kragnoth.creativearsenal.content.vanilla.ThrownSpear;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Vanilla's mace and spears as this mod changes them. Dev only. */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class VanillaWeaponPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private VanillaWeaponPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, VanillaWeaponPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, VanillaWeaponPlaytests.class);
    }

    /** A player looking along +z with this in hand, rested. */
    private static Player holding(PlaytestHelper h, ItemStack weapon) {
        Player p = shooter(h);
        p.setPos(p.position().add(0, 1, 0));   // on the floor, not in it
        p.setYRot(0);
        p.setXRot(0);
        p.setYHeadRot(0);
        p.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        rest(p);
        return p;
    }

    private static void rest(Player p) {
        Vec3 at = p.position();
        for (int i = 0; i < 60; i++) {
            p.tick();
        }
        p.setPos(at);
        p.fallDistance = 0;
    }

    private static Mob pig(PlaytestHelper h, Player p, double side, double ahead) {
        Mob pig = EntityType.PIG.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        pig.setNoAi(true);
        pig.snapTo(p.getX() + side, p.getY(), p.getZ() + ahead, 0, 0);
        h.getLevel().addFreshEntity(pig);
        return pig;
    }

    private static ItemStack enchanted(PlaytestHelper h, Item item, ResourceKey<Enchantment> what, int level) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(what), level);
        return stack;
    }

    /** Sneaks, holds use for this long and lets go. */
    private static void aimAndRelease(PlaytestHelper h, Player p, int ticks) {
        p.setShiftKeyDown(true);
        InteractionResult result = CommonHooks.onItemRightClick(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        h.assertTrue(result == InteractionResult.CONSUME && p.isUsingItem(), "doesn't aim: " + result);
        h.assertTrue(p.getMainHandItem().getUseAnimation() == ItemUseAnimation.TRIDENT, "not held like a trident");
        Vec3 at = p.position();
        for (int i = 0; i < ticks; i++) {
            p.tick();
        }
        p.setPos(at);
        p.releaseUsingItem();
        h.assertTrue(!SpearThrow.aimed(p.getMainHandItem()), "still marked as aimed");
    }

    private static ThrownSpear hurl(PlaytestHelper h, Player p) {
        aimAndRelease(h, p, 12);
        List<ThrownSpear> thrown = h.getLevel().getEntitiesOfClass(ThrownSpear.class, p.getBoundingBox().inflate(6));
        h.assertTrue(thrown.size() == 1, thrown.size() + " spears in the air");
        h.assertTrue(!SpearThrow.aimed(thrown.getFirst().spear()), "flies with the mark of aiming");
        return thrown.getFirst();
    }

    private static int spears(Player p) {
        return p.getInventory().countItem(Items.IRON_SPEAR);
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void maceSlamsWithoutAFall(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.MACE));
        Mob hit = pig(h, p, 0, 1.5), near = pig(h, p, 1.5, 1.5);
        p.attack(hit);
        h.assertTrue(near.getDeltaMovement().y > 0.5, "a charged hit doesn't slam: " + near.getDeltaMovement());
        h.assertTrue(hit.getHealth() == 4, "6 damage without a fall, not " + (10 - hit.getHealth()));
        near.setDeltaMovement(Vec3.ZERO);
        hit.setHealth(10);
        hit.invulnerableTime = 0;
        p.attack(hit);
        h.assertTrue(hit.getHealth() < 10 && near.getDeltaMovement().y < 0.1, "a hit without charge slams");
        // Better Combat: one swing, several targets, each with the full charge
        rest(p);
        MaceSlam.swing(new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(p, hit));
        h.assertTrue(!MaceSlam.slams(p), "slams twice in one tick");
        h.succeed();
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void maceStillSmashesFromAFall(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.MACE));
        Mob hit = pig(h, p, 0, 1.5);
        hit.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        hit.setHealth(100);
        p.fallDistance = 3;
        p.attack(hit);
        h.assertTrue(hit.getHealth() <= 100 - 6 - 12, "a fall of 3 gives 12 more, health " + hit.getHealth());
        h.succeed();
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void spearsJabUpClose(PlaytestHelper h) {
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        Player p = holding(h, spear);
        p.setPos(p.position().add(0.1, 0, 0));   // a step, or it would be a planted thrust
        p.tick();
        p.setXRot(35);
        Mob close = pig(h, p, 0, 0.9);
        spear.get(DataComponents.PIERCING_WEAPON).attack(p, EquipmentSlot.MAINHAND);
        h.assertTrue(close.getHealth() == 4, "a pig one block away has " + close.getHealth() + " health left, not 4");
        h.assertTrue(p.cannotAttackWithItem(spear, 0), "jabs without any charge");
        h.succeed();
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void spearIsThrownAndPickedUp(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.IRON_SPEAR));
        Mob pig = pig(h, p, 0, 3);
        pig.setPos(pig.getX(), p.getEyeY() - 0.4, pig.getZ());
        pig.setNoGravity(true);
        ThrownSpear spear = hurl(h, p);
        h.assertTrue(p.getMainHandItem().isEmpty(), "still in hand");
        h.succeedWhen(() -> {
            h.assertTrue(pig.getHealth() == 4, "the pig has " + pig.getHealth() + " health left, not 4");
            h.assertTrue(spear.isAlive() && spears(p) == 0, "gone before it was picked up");
            spear.playerTouch(p);
            h.assertTrue(spears(p) == 1 && !spear.isAlive(), "not picked up yet");
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void spearsWithoutSneakingStayInHand(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.IRON_SPEAR));
        h.assertTrue(CommonHooks.onItemRightClick(p, InteractionHand.MAIN_HAND) == null && spears(p) == 1, "thrown without sneaking");
        p.setShiftKeyDown(true);
        p.getCooldowns().addCooldown(p.getMainHandItem(), 20);
        h.assertTrue(CommonHooks.onItemRightClick(p, InteractionHand.MAIN_HAND) == null, "aimed during a cooldown");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        h.assertTrue(CommonHooks.onItemRightClick(p, InteractionHand.MAIN_HAND) == null, "throws a sword");
        h.succeed();
    }

    /** Let go early, or another slot: the spear stays, and is a plain spear again. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void aimingCanBeStopped(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.IRON_SPEAR));
        aimAndRelease(h, p, 5);
        h.assertTrue(spears(p) == 1, "thrown after 5 ticks");
        ItemStack spear = p.getMainHandItem();
        Mob close = pig(h, p, 0, 2);
        close.setPos(close.getX(), p.getEyeY() - 0.4, close.getZ());
        p.setShiftKeyDown(true);
        CommonHooks.onItemRightClick(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
        for (int i = 0; i < 20; i++) {
            p.setDeltaMovement(0, 0, 0.4);
            p.tick();
        }
        h.assertTrue(close.getHealth() == 10, "charges while it is aimed");
        p.getInventory().setSelectedSlot((p.getInventory().getSelectedSlot() + 1) % 9);
        p.tick();
        h.assertTrue(!p.isUsingItem() && !SpearThrow.aimed(spear) && spears(p) == 1, "another slot leaves it aimed");
        h.assertTrue(spear.getUseAnimation() == ItemUseAnimation.SPEAR, "no plain spear any more");
        h.succeed();
    }

    /** Back to its owner, who has no room at first. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void loyalSpearComesBack(PlaytestHelper h) {
        Player p = holding(h, enchanted(h, Items.IRON_SPEAR, Enchantments.LOYALTY, 3));
        ThrownSpear spear = hurl(h, p);
        for (int i = 0; i < 36; i++) {
            p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        }
        int[] refused = {0};
        h.succeedWhen(() -> {
            if (refused[0] < 5 && spear.isNoPhysics() && spear.distanceTo(p) < 3) {
                spear.playerTouch(p);
                h.assertTrue(spear.isAlive() && spears(p) == 0, "lost with a full inventory");
                if (++refused[0] == 5) p.getInventory().setItem(3, ItemStack.EMPTY);
            }
            h.assertTrue(refused[0] == 5, "not back yet");
            spear.playerTouch(p);
            h.assertTrue(spears(p) == 1 && !spear.isAlive(), "not caught");
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void loyalSpearOfTheDeadDrops(PlaytestHelper h) {
        Player p = holding(h, enchanted(h, Items.IRON_SPEAR, Enchantments.LOYALTY, 1));
        ThrownSpear spear = hurl(h, p);
        AABB around = p.getBoundingBox().inflate(30);
        p.setHealth(0);
        h.succeedWhen(() -> {
            int dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(Items.IRON_SPEAR)).size();
            h.assertTrue(!spear.isAlive() && dropped == 1, dropped + " dropped");
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void thrownSpearIsSaved(PlaytestHelper h) {
        Player p = holding(h, enchanted(h, Items.DIAMOND_SPEAR, Enchantments.LOYALTY, 2));
        ThrownSpear spear = hurl(h, p);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
        spear.saveWithoutId(out);
        ThrownSpear loaded = new ThrownSpear(ModArsenal.THROWN_SPEAR.get(), h.getLevel());
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), out.buildResult()));
        h.assertTrue(ItemStack.isSameItemSameComponents(loaded.spear(), spear.spear()) && loaded.spear().is(Items.DIAMOND_SPEAR), "came back as " + loaded.spear());
        h.succeed();
    }

    /** Half a second of standing still, and no longer than you stand. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void standingStillThrustsHarder(PlaytestHelper h) {
        Player p = holding(h, new ItemStack(Items.IRON_SPEAR));
        still(p);
        h.assertTrue(PlantedThrust.ready(p), "not planted after standing still");
        h.assertTrue(Math.abs(jab(h, p) - 9) < 0.01, "planted: " + jab(h, p) + ", not 6 and a half more");
        p.setPos(p.position().add(0.1, 0, 0));
        p.tick();
        h.assertTrue(!PlantedThrust.ready(p), "still planted after a step");
        h.assertTrue(Math.abs(jab(h, p) - 6) < 0.01, "after a step: " + jab(h, p) + ", not 6");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        still(p);
        h.assertTrue(!PlantedThrust.ready(p), "swords do it too");
        h.succeed();
    }

    /** Lets the player stand; the floor of the test must not count as falling. */
    private static void still(Player p) {
        Vec3 at = p.position();
        for (int i = 0; i < PlantedThrust.SET + 30; i++) {
            p.tick();
            p.setPos(at.x, p.getY(), at.z);
        }
    }

    private static float jab(PlaytestHelper h, Player p) {
        Mob pig = pig(h, p, 0, 2);
        pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        pig.setHealth(100);
        pig.hurtServer(h.getLevel(), h.getLevel().damageSources().source(net.minecraft.world.damagesource.DamageTypes.SPEAR, p, p), 6);
        pig.discard();
        return 100 - pig.getHealth();
    }

    /** With Better Combat installed: our moves for vanilla's spears are the ones it uses, and none reaches further than before. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void betterCombatKnowsSpears(PlaytestHelper h) throws ReflectiveOperationException {
        if (net.neoforged.fml.ModList.get().isLoaded("bettercombat")) {
            var find = Class.forName("net.bettercombat.logic.WeaponRegistry").getMethod("getAttributes", ItemStack.class);
            Object moves = find.invoke(null, new ItemStack(Items.IRON_SPEAR));
            h.assertTrue(moves != null, "Better Combat has no moves for a spear");
            Object[] attacks = (Object[]) moves.getClass().getMethod("attacks").invoke(moves);
            h.assertTrue(attacks.length == 3, attacks.length + " moves, not 3");
            Player p = holding(h, new ItemStack(Items.IRON_SPEAR));
            var pick = Class.forName("net.bettercombat.logic.PlayerAttackHelper").getMethod("getCurrentAttack", Player.class, int.class);
            still(p);
            h.assertTrue(pick.invoke(null, p, 1).toString().contains(BetterCombatThrust.ANIMATION), "no planted thrust: " + pick.invoke(null, p, 1));
            p.setPos(p.position().add(0.1, 0, 0));
            p.tick();
            h.assertTrue(!pick.invoke(null, p, 1).toString().contains(BetterCombatThrust.ANIMATION), "planted thrust while walking");
            CreativeArsenal.LOGGER.info("Better Combat checked: {}", moves);
        }
        h.succeed();
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void spearEnchantments(PlaytestHelper h) {
        var all = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (Item item : List.of(Items.WOODEN_SPEAR, Items.NETHERITE_SPEAR, Items.TRIDENT)) {
            ItemStack stack = new ItemStack(item);
            for (var key : List.of(Enchantments.LOYALTY, Enchantments.IMPALING, Enchantments.CHANNELING)) {
                h.assertTrue(all.getOrThrow(key).value().canEnchant(stack), item + " can't have " + key.identifier());
            }
            h.assertTrue(all.getOrThrow(Enchantments.RIPTIDE).value().canEnchant(stack) == (item == Items.TRIDENT), item + ": Riptide");
        }
        h.assertTrue(!all.getOrThrow(Enchantments.LOYALTY).value().canEnchant(new ItemStack(Items.IRON_SWORD)), "a loyal sword");
        h.assertTrue(!new ItemStack(Items.TRIDENT).is(SpearThrow.THROWABLE), "tridents have a throw of their own");
        h.succeed();
    }

    /** Thunder for a moment within one tick, so no other test sees it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void channelingCallsLightning(PlaytestHelper h) {
        Player p = holding(h, enchanted(h, Items.IRON_SPEAR, Enchantments.CHANNELING, 1));
        ThrownSpear spear = hurl(h, p);
        Mob pig = pig(h, p, 0, 3);
        while (!h.getLevel().canSeeSky(pig.blockPosition())) {
            pig.setPos(pig.getX(), pig.getY() + 4, pig.getZ());   // out through the playground's roof
            h.assertTrue(pig.getY() < 300, "no sky");
        }
        AABB around = pig.getBoundingBox().inflate(2);
        h.getLevel().setRainLevel(1);
        h.getLevel().setThunderLevel(1);
        try {
            EnchantmentHelper.doPostAttackEffectsWithItemSource(h.getLevel(), pig, h.getLevel().damageSources().trident(spear, p), spear.getWeaponItem());
        } finally {
            h.getLevel().setRainLevel(0);
            h.getLevel().setThunderLevel(0);
        }
        var bolts = h.getLevel().getEntitiesOfClass(LightningBolt.class, around);
        bolts.forEach(bolt -> bolt.discard());
        h.assertTrue(bolts.size() == 1, bolts.size() + " bolts");
        h.succeed();
    }
}
