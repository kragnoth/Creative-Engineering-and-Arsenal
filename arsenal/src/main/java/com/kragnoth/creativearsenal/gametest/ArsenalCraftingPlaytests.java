package com.kragnoth.creativearsenal.gametest;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.registry.ModSuits;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Guns, suits and ammunition made through their real recipes: at the crafting table, and on an assembly line with a real
 * Deployer and Mechanical Press (their own recipe search and their own handling of what they hold). Dev only.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class ArsenalCraftingPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private ArsenalCraftingPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, ArsenalCraftingPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, ArsenalCraftingPlaytests.class);
    }

    private static Item item(String id) {
        Identifier key = id.contains(":") ? Identifier.parse(id) : CreativeArsenal.id(id);
        Item item = BuiltInRegistries.ITEM.getValue(key);
        if (item == Items.AIR) {
            throw new IllegalArgumentException("no item " + key);
        }
        return item;
    }

    // ---- crafting table

    /** Lays "AB/ C" out on the table (a space is an empty square) and checks what comes out; key: "A=item, B=item". */
    private static void craft(PlaytestHelper h, String result, int count, String rows, String key) {
        Map<Character, Item> items = new java.util.HashMap<>();
        for (String k : key.split(", ")) {
            items.put(k.charAt(0), item(k.substring(2)));
        }
        String[] row = rows.split("/");
        int width = 0;
        for (String r : row) {
            width = Math.max(width, r.length());
        }
        List<ItemStack> grid = new ArrayList<>();
        for (String r : row) {
            for (int x = 0; x < width; x++) {
                char c = x < r.length() ? r.charAt(x) : ' ';
                grid.add(c == ' ' ? ItemStack.EMPTY : new ItemStack(items.get(c)));
            }
        }
        CraftingInput input = CraftingInput.of(width, row.length, grid);
        var recipe = h.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel());
        h.assertTrue(recipe.isPresent(), result + ": the table makes nothing of " + rows + " with " + key);
        ItemStack made = recipe.get().value().assemble(input);
        h.assertTrue(made.is(item(result)) && made.getCount() == count, result + ": the table makes " + made);
    }

    /** The scavenger guns, which need no blueprint, their parts and their black powder ammunition. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void scavengerGunsAtTheTable(PlaytestHelper h) {
        craft(h, "gun_stock", 1, "  P/PPP/P", "P=minecraft:oak_planks");
        craft(h, "iron_barrel", 1, "SSS", "S=create:iron_sheet");
        craft(h, "pipe_pistol", 1, "PIF/ W", "P=create:fluid_pipe, I=minecraft:iron_ingot, F=minecraft:flint, W=minecraft:oak_planks");
        craft(h, "flintlock_pistol", 1, "BMF/ W", "B=iron_barrel, M=minecraft:iron_nugget, F=minecraft:flint, W=minecraft:oak_planks");
        craft(h, "musket", 1, "BBM/  S", "B=iron_barrel, M=minecraft:flint_and_steel, S=gun_stock");
        craft(h, "blunderbuss", 1, "CBM/  S", "C=minecraft:copper_ingot, B=iron_barrel, M=minecraft:flint, S=gun_stock");
        craft(h, "scrap_shotgun", 1, "BBM/ S", "B=create:fluid_pipe, M=minecraft:flint_and_steel, S=gun_stock");
        craft(h, "powder_and_ball", 4, "GNP", "G=minecraft:gunpowder, N=minecraft:iron_nugget, P=minecraft:paper");
        craft(h, "grapeshot", 4, "GNP", "G=minecraft:gunpowder, N=minecraft:gravel, P=minecraft:paper");
        h.succeed();
    }

    /** The Scrapwright Rig, which needs no blueprint, and every undersuit but the relic one. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void scrapwrightAndUndersuitsAtTheTable(PlaytestHelper h) {
        String metal = "S=create:iron_sheet, L=minecraft:leather";
        craft(h, "scrapwright_rig_helmet", 1, "SLS/S S", metal);
        craft(h, "scrapwright_rig_chestplate", 1, "L L/SLS/SSS", metal);
        craft(h, "scrapwright_rig_leggings", 1, "SLS/S S/L L", metal);
        craft(h, "scrapwright_rig_boots", 1, "S S/L L", metal);
        for (String[] cloth : new String[][] {{"leather", "minecraft:leather"}, {"canvas", "canvas"}, {"oilskin", "oilskin"},
                {"rubber", "rubber_sheet"}, {"sackcloth", "minecraft:wheat"}}) {
            craft(h, cloth[0] + "_undersuit", 1, "CSC/CCC/C C", "C=" + cloth[1] + ", S=minecraft:string");
        }
        craft(h, "quilted_undersuit", 1, "CWC/WCW/C C", "C=canvas, W=minecraft:white_wool");
        craft(h, "dark_undersuit", 1, "UDI", "U=canvas_undersuit, D=minecraft:black_dye, I=minecraft:ink_sac");
        craft(h, "olive_undersuit", 1, "UD", "U=canvas_undersuit, D=minecraft:green_dye");
        h.succeed();
    }

    // ---- assembly line

    private static final BlockPos DEPLOYER = new BlockPos(5, 5, 5), PRESS = new BlockPos(9, 5, 5);

    /** Sets a Deployer and a Press up and runs the check once the Deployer has its hand. */
    private static void line(PlaytestHelper h, Runnable check) {
        var deployer = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("create", "deployer"));
        h.setBlock(DEPLOYER, deployer.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        h.setBlock(PRESS, BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("create", "mechanical_press")));
        h.runAfterDelay(5, () -> {
            check.run();
            h.succeed();
        });
    }

    private static SequencedAssemblyRecipe assembly(PlaytestHelper h, String id) {
        var holder = h.getLevel().recipeAccess().byKey(Playtests.recipe(CreativeArsenal.id("sequenced_assembly/" + id)));
        h.assertTrue(holder.isPresent() && holder.get().value() instanceof SequencedAssemblyRecipe, "no assembly recipe for " + id);
        return (SequencedAssemblyRecipe) holder.get().value();
    }

    private static ItemStack first(net.minecraft.world.item.crafting.Ingredient ingredient, int count) {
        return new ItemStack(ingredient.items().findFirst().orElseThrow(), count);
    }

    /** The assembly's id if the Deployer, holding this, would work on the stack; null if it wouldn't. */
    private static String deploys(DeployerBlockEntity deployer, ItemStack held, ItemStack on) {
        deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, held);
        var recipe = deployer.getRecipe(on);
        return recipe == null ? null : recipe.id().identifier().getPath().replace("sequenced_assembly/", "");
    }

    /** Which of these can't be begun: the first part, held by a Deployer over the bare base item, doesn't start them. */
    private static void begins(PlaytestHelper h, List<String> ids) {
        DeployerBlockEntity deployer = h.getBlockEntity(DEPLOYER);
        List<String> bad = new ArrayList<>();
        for (String id : ids) {
            SequencedAssemblyRecipe recipe = assembly(h, id);
            var step = (DeployerApplicationRecipe) recipe.getSequence().getFirst().getRecipe();
            String got = deploys(deployer, first(step.getRequiredHeldItem(), 1), first(recipe.getIngredient(), 1));
            if (!id.equals(got)) {
                bad.add(id + (got == null ? "" : " (makes " + got + ")"));
            }
        }
        h.assertTrue(bad.isEmpty(), bad.size() + " of " + ids.size() + " can't be started in a Deployer: " + String.join(", ", bad));
    }

    /**
     * Runs an assembly from its second step to the end: every step finds this recipe, one of each part held is used up,
     * the blueprint on the last step is not, and no other blueprint will do. Returns what comes off the line.
     */
    private static ItemStack finishes(PlaytestHelper h, String id, String blueprint) {
        DeployerBlockEntity deployer = h.getBlockEntity(DEPLOYER);
        MechanicalPressBlockEntity press = h.getBlockEntity(PRESS);
        SequencedAssemblyRecipe recipe = assembly(h, id);
        int steps = recipe.getSequence().size() * recipe.getLoops();
        ItemStack work = recipe.getTransitionalItem().copyWithCount(1);
        work.set(AllDataComponents.SEQUENCED_ASSEMBLY.get(),
                new SequencedAssemblyRecipe.SequencedAssembly(CreativeArsenal.id("sequenced_assembly/" + id), 1, 1.0F / steps));
        for (int i = 1; i < steps; i++) {
            String at = id + " step " + (i + 1) + ": ";
            List<ItemStack> out = new ArrayList<>();
            if (recipe.getSequence().get(i % recipe.getSequence().size()).getRecipe() instanceof DeployerApplicationRecipe step) {
                boolean last = i == steps - 1 && blueprint != null;
                if (last) {
                    Item other = item(blueprint.equals("frontier_blueprint") ? "workshop_blueprint" : "frontier_blueprint");
                    h.assertTrue(deploys(deployer, new ItemStack(other), work) == null, at + "works with " + other);
                }
                ItemStack part = last ? new ItemStack(item(blueprint)) : first(step.getRequiredHeldItem(), 1);
                if (!last && part.getMaxStackSize() > 1) {
                    part.setCount(2);
                }
                int had = part.getCount();
                h.assertTrue(id.equals(deploys(deployer, part, work)), at + "the Deployer does nothing with " + part);
                TransportedItemStack onBelt = new TransportedItemStack(work);
                var belt = new TransportedItemStackHandlerBehaviour(deployer, (distance, function) ->
                        function.apply(onBelt).getOutputs().forEach(t -> out.add(t.stack)));
                BeltDeployerCallbacks.activate(onBelt, belt, deployer, deployer.getRecipe(work).value());
                ItemStack held = deployer.getPlayer().getMainHandItem();
                if (part.isDamageableItem()) {          // a Deployer wears a tool instead (the Trench Pike's sword), as in Create
                    h.assertTrue(held.getCount() == had && held.getDamageValue() == 1, at + "the Deployer holds " + held + " worn by " + held.getDamageValue());
                } else {
                    h.assertTrue(held.getCount() == (last ? had : had - 1), at + "the Deployer holds " + held + ", had " + had);
                }
            } else {
                h.assertTrue(press.tryProcessOnBelt(new TransportedItemStack(work), out, false), at + "the Press does nothing");
            }
            h.assertTrue(out.size() == 1, at + "made " + out);
            work = out.getFirst();
            var progress = work.get(AllDataComponents.SEQUENCED_ASSEMBLY.get());
            h.assertTrue(i == steps - 1 ? progress == null : progress != null && progress.step() == i + 1, at + "left " + work + " at " + progress);
        }
        deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return work;
    }

    /** Every gun but the scavengers' and the relics, by its tier's blueprint. */
    private static final Map<String, List<String>> GUNS = Map.of(
            "frontier_blueprint", List.of("six_shot_revolver", "lever_rifle", "coach_gun", "brass_air_rifle", "rivet_pistol", "flare_pistol",
                    "revolving_carbine", "buntline", "rivet_drill"),
            "workshop_blueprint", List.of("bolt_action_rifle", "pump_shotgun", "autoloading_pistol", "trench_smg", "kerosene_flamethrower", "grenade_launcher",
                    "punt_gun", "grandle_volley_gun", "trench_pike", "hammer_launcher", "fan_pistol"),
            "foundry_blueprint", List.of("marksman_rifle", "light_machine_gun", "drum_shotgun", "magnum_revolver", "harpoon_gun", "rocket_tube",
                    "rivet_driver", "kiln_mortar", "drum_mortar", "truss_line_thrower", "spark_caster", "gilded_glory", "cogloader", "coil_repeater"),
            "refinery_blueprint", List.of("diesel_gatling", "anti_materiel_rifle", "napalm_projector", "thunderhead_volley_gun", "field_gun"));
    private static final List<String> RELICS = List.of("the_penitent", "choir_rifle", "the_censer", "ossuary_repeater", "the_flayed_god",
            "shard_culler", "lightning_fork", "blasphemy");
    private static final Map<String, String> SUITS = Map.of("prospectors_kit", "frontier_blueprint", "salvage_diver", "frontier_blueprint",
            "millwright_harness", "workshop_blueprint", "trench_kit", "workshop_blueprint", "foundry_plate", "foundry_blueprint",
            "refinery_hazard_suit", "refinery_blueprint", "penitents_cage", "the_penitent_blueprint", "night_choir", "choir_rifle_blueprint");
    private static final Map<String, Integer> ROUNDS = Map.of("pistol_round", 4, "rifle_round", 3, "magnum_round", 2, "shotgun_shell", 3,
            "flare", 2, "heavy_round", 2, "grenade_round", 1, "rocket", 1);
    private static final List<String> PIECES = List.of("_helmet", "_chestplate", "_leggings", "_boots");

    /** Many guns start from the same kind of barrel: the part a Deployer holds decides which one it begins. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void deployerStartsEveryGun(PlaytestHelper h) {
        List<String> ids = new ArrayList<>(RELICS);
        GUNS.values().forEach(ids::addAll);
        line(h, () -> begins(h, ids));
    }

    /** The same as {@link #deployerStartsEveryGun}: eight suits share each leather piece. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void deployerStartsEverySuit(PlaytestHelper h) {
        List<String> ids = new ArrayList<>();
        SUITS.keySet().forEach(suit -> PIECES.forEach(piece -> ids.add(suit + piece)));
        line(h, () -> begins(h, ids));
    }

    /** The same as {@link #deployerStartsEveryGun}: rounds share casings, blueprints paper. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void deployerStartsEveryRoundAndBlueprint(PlaytestHelper h) {
        List<String> ids = new ArrayList<>(ROUNDS.keySet());
        ids.add("frontier_blueprint");
        ids.add("workshop_blueprint");
        line(h, () -> begins(h, ids));
    }

    /** Once started, every gun is finished on the line with its tier's blueprint (a relic's own), which stays in the Deployer. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void lineFinishesEveryGun(PlaytestHelper h) {
        Map<String, String> blueprints = new java.util.TreeMap<>();
        GUNS.forEach((blueprint, guns) -> guns.forEach(gun -> blueprints.put(gun, blueprint)));
        RELICS.forEach(gun -> blueprints.put(gun, gun + "_blueprint"));
        line(h, () -> blueprints.forEach((gun, blueprint) -> {
            ItemStack made = finishes(h, gun, blueprint);
            h.assertTrue(made.is(item(gun)) && made.getCount() == 1 && made.getItem() instanceof GunItem && GunItem.loaded(made) == 0
                    && made.getDamageValue() == 0, gun + ": the line made " + made);
        }));
    }

    /** As {@link #lineFinishesEveryGun}, for the four pieces of every suit made with a blueprint. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void lineFinishesEverySuit(PlaytestHelper h) {
        line(h, () -> SUITS.forEach((suit, blueprint) -> {
            for (int i = 0; i < 4; i++) {
                ItemStack made = finishes(h, suit + PIECES.get(i), blueprint);
                h.assertTrue(made.is(ModSuits.ITEMS.get(suit).get(i).get()) && made.getCount() == 1, suit + PIECES.get(i) + ": the line made " + made);
            }
        }));
    }

    /** Rounds come off the line in their numbers, and the two researched blueprints as one each. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void lineFinishesRoundsAndBlueprints(PlaytestHelper h) {
        Map<String, Integer> want = new java.util.TreeMap<>(ROUNDS);
        want.put("frontier_blueprint", 1);
        want.put("workshop_blueprint", 1);
        line(h, () -> want.forEach((id, count) -> {
            ItemStack made = finishes(h, id, null);
            h.assertTrue(made.is(item(id)) && made.getCount() == count, id + ": the line made " + made + ", expected " + count);
        }));
    }
}
