package com.kragnoth.creativearsenal.gametest;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Armour suits and undersuits. Dev only. */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class SuitPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private SuitPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, SuitPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, SuitPlaytests.class);
    }

    // ---- armour suits (0.27.0)

    /** Every suit has four pieces; full sets give their data-driven bonuses, and taking a piece off lifts them. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void armourSetBonuses(PlaytestHelper h) {
        h.removeBarriers();
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        for (var e : com.kragnoth.creativearsenal.registry.ModSuits.ITEMS.entrySet()) {
            h.assertTrue(e.getValue().size() == 4, e.getKey() + " has " + e.getValue().size() + " pieces");
        }
        var trench = com.kragnoth.creativearsenal.registry.ModSuits.ITEMS.get("trench_kit");
        net.minecraft.world.entity.EquipmentSlot[] slots = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            p.setItemSlot(slots[i], new ItemStack(trench.get(i).get()));
        }
        com.kragnoth.creativearsenal.content.armour.ArmourSets.refresh(p);
        float reload = com.kragnoth.creativearsenal.content.armour.ArmourSets.reloadScale(p);
        h.assertTrue(Math.abs(reload - 0.8F) < 0.01F, "trench kit reload scale " + reload);
        double speed = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        p.setItemSlot(slots[3], ItemStack.EMPTY);
        com.kragnoth.creativearsenal.content.armour.ArmourSets.refresh(p);
        double after = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        h.assertTrue(after < speed, "speed bonus not lifted: " + speed + " -> " + after);
        h.assertTrue(Math.abs(com.kragnoth.creativearsenal.content.armour.ArmourSets.reloadScale(p) - 1.0F) < 0.01F, "reload bonus not lifted");
        var foundry = com.kragnoth.creativearsenal.registry.ModSuits.ITEMS.get("foundry_plate");
        for (int i = 0; i < 4; i++) {
            p.setItemSlot(slots[i], new ItemStack(foundry.get(i).get()));
        }
        com.kragnoth.creativearsenal.content.armour.ArmourSets.refresh(p);
        // the Foundry Plate is a lava suit: no lava or fire damage for a player or a mob wearing all four pieces
        float hp = p.getHealth();
        p.hurtServer(h.getLevel(), p.damageSources().lava(), 4.0F);
        p.hurtServer(h.getLevel(), p.damageSources().inFire(), 4.0F);
        h.assertTrue(p.getHealth() == hp, "foundry plate let lava through: " + hp + " -> " + p.getHealth());
        var z = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
        for (int i = 0; i < 4; i++) {
            z.setItemSlot(slots[i], new ItemStack(foundry.get(i).get()));
        }
        float zhp = z.getHealth();
        z.hurtServer(h.getLevel(), z.damageSources().lava(), 4.0F);
        h.assertTrue(z.getHealth() == zhp, "foundry plate on a zombie let lava through");
        z.setItemSlot(slots[0], ItemStack.EMPTY);
        z.hurtServer(h.getLevel(), z.damageSources().lava(), 4.0F);
        h.assertTrue(z.getHealth() < zhp, "lava suit immunity without the helmet");
        ItemStack helmet = new ItemStack(foundry.get(0).get());
        h.assertTrue(helmet.has(net.minecraft.core.component.DataComponents.DAMAGE_RESISTANT) && !helmet.canBeHurtBy(p.damageSources().lava()), "foundry pieces burn as items");
        h.succeed();
    }

    /** Every made suit and undersuit has a recipe (the Fogwalker and the shroud are found only), every undersuit a
     *  bonus file; with Curios, an olive undersuit tightens guns and loses that when taken off. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void armourAndUndersuits(PlaytestHelper h) {
        var rm = h.getLevel().recipeAccess();
        java.util.List<String> missing = new java.util.ArrayList<>();
        java.util.List<String> ids = new java.util.ArrayList<>();
        com.kragnoth.creativearsenal.registry.ModSuits.ITEMS.forEach((suit, items) -> items.forEach(i -> ids.add(i.getId().getPath())));
        com.kragnoth.creativearsenal.registry.ModSuits.UNDERSUITS.values().forEach(i -> ids.add(i.getId().getPath()));
        for (String id : ids) {
            if (id.startsWith("fogwalker_") || id.equals("shroud_undersuit")) {
                continue;
            }
            if (rm.byKey(Playtests.recipe(CreativeArsenal.id("crafting/" + id))).isEmpty() && rm.byKey(Playtests.recipe(CreativeArsenal.id("sequenced_assembly/" + id))).isEmpty()) {
                missing.add(id);
            }
        }
        h.assertTrue(missing.isEmpty(), "no recipe for " + missing);
        for (String cloth : com.kragnoth.creativearsenal.registry.ModSuits.CLOTHS) {
            h.assertTrue(com.kragnoth.creativearsenal.content.armour.ArmourSets.hasUndersuit(cloth), "no bonuses for undersuit " + cloth);
        }
        if (com.kragnoth.creativearsenal.content.armour.CuriosPresent.LOADED) {
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            var olive = new ItemStack(com.kragnoth.creativearsenal.registry.ModSuits.UNDERSUITS.get("olive").get());
            if (com.kragnoth.creativearsenal.content.armour.CuriosCompat.equipBody(p, olive)) {
                com.kragnoth.creativearsenal.content.armour.ArmourSets.refresh(p);
                float spread = com.kragnoth.creativearsenal.content.armour.ArmourSets.spreadScale(p);
                h.assertTrue(Math.abs(spread - 0.95F) < 0.01F, "olive undersuit spread " + spread);
                com.kragnoth.creativearsenal.content.armour.CuriosCompat.equipBody(p, ItemStack.EMPTY);
                com.kragnoth.creativearsenal.content.armour.ArmourSets.refresh(p);
                h.assertTrue(Math.abs(com.kragnoth.creativearsenal.content.armour.ArmourSets.spreadScale(p) - 1.0F) < 0.01F, "undersuit bonus not lifted");
            }
        }
        h.succeed();
    }
}
