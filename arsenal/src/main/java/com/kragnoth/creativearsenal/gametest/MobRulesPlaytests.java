package com.kragnoth.creativearsenal.gametest;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Our rules for Mob Rules (data/creative_arsenal/mobrules), run by Mob Rules itself. Not registered without that mod. Dev
 * only. The checks are in MobRulesChecks, so that nothing here names a class of Mob Rules: this class is always loaded.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class MobRulesPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private MobRulesPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        if (ModList.get().isLoaded("mobrules")) {
            Playtests.functions(event, MobRulesPlaytests.class);
        }
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded("mobrules")) {
            Playtests.instances(event, MobRulesPlaytests.class);
        }
    }

    /** Every rule file is read without an error, and guns and armour are two groups. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void everyRuleLoads(PlaytestHelper h) {
        MobRulesChecks.everyRuleLoads(h);
    }

    /** Each rule takes its own mobs with its own spawn types, far enough out and deep enough, and nothing else. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void rulesPickTheirMobs(PlaytestHelper h) {
        MobRulesChecks.rulesPickTheirMobs(h);
    }

    /** Each gun rule puts every gun it lists, and no other, in the hands of each of its mobs, with its drop chance and tags. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void gunRulesArmTheirMobs(PlaytestHelper h) {
        MobRulesChecks.gunRulesArmTheirMobs(h);
    }

    /** Each armour rule dresses its mobs in every set it lists, pieces of one suit in their own slots, with its drop chances. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void armourRulesDressTheirMobs(PlaytestHelper h) {
        MobRulesChecks.armourRulesDressTheirMobs(h);
    }

    /** A skeleton armed by its rule gets the gun goal and hits what it aims at. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void skeletonArmedByRuleShoots(PlaytestHelper h) {
        MobRulesChecks.armedByRuleShoots(h, "armed_skeletons", 7);
    }

    /** The same for a pillager, which has its own crossbow goal. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void raiderArmedByRuleShoots(PlaytestHelper h) {
        MobRulesChecks.armedByRuleShoots(h, "armed_raiders", 11);
    }

    /** A mob with a gun and armour from two rules keeps both, and still fires. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void gunAndArmourTogether(PlaytestHelper h) {
        MobRulesChecks.gunAndArmourTogether(h);
    }

    /** A raid or patrol captain dressed by the raider rule keeps the banner on its head, and still drops it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void captainKeepsBanner(PlaytestHelper h) {
        MobRulesChecks.captainKeepsBanner(h);
    }

    /** Every suit is harmless to the mob its rule gives it to: no health lost, none of its maximum. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void suitsDoMobsNoHarm(PlaytestHelper h) {
        MobRulesChecks.suitsDoMobsNoHarm(h);
    }
}
