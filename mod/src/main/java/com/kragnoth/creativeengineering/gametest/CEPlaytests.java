package com.kragnoth.creativeengineering.gametest;

import com.kragnoth.creativeengineering.CreativeEngineering;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import com.kragnoth.creativeengineering.content.cokeoven.CokeOvenBlock;
import com.kragnoth.creativeengineering.content.cokeoven.CokeOvenBlockEntity;
import com.kragnoth.creativeengineering.registry.ModBlocks;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.kragnoth.creativeengineering.util.Slots;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlock;
import com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity;
import com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity;
import com.kragnoth.creativeengineering.content.distilling.TapBlock;
import com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity;
import com.kragnoth.creativeengineering.content.metalworking.DieBehaviour;
import com.kragnoth.creativeengineering.content.shared.MachineItems;
import com.kragnoth.creativeengineering.registry.ModFluids;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Headless playtests (dev only; excluded from the jar): ./gradlew runGameTestServer
 * They check the automation contract (docs/steelworks-spec.md section 0) through the same capability hoppers and
 * Create's funnels use. Template: data/creativeengineering/structure/gametest/playground.nbt (dev/make_gametest_template.py).
 */
@EventBusSubscriber(modid = CreativeEngineering.MODID)
public final class CEPlaytests {
    private static final String PLAYGROUND = "gametest/playground";

    private CEPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, CEPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, CEPlaytests.class);
    }

    /** Builds a size x size x size oven with its bottom layer at y=3 and fire under every column. */
    private static void oven(PlaytestHelper h, int size, boolean heat) {
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                if (heat) {
                    h.setBlock(new BlockPos(4 + x, 2, 4 + z), Blocks.MAGMA_BLOCK);
                }
                for (int y = 0; y < size; y++) {
                    h.setBlock(new BlockPos(4 + x, 3 + y, 4 + z), ModBlocks.COKE_OVEN_BRICKS.get());
                }
            }
        }
    }

    private static ResourceHandler<ItemResource> items(PlaytestHelper h, BlockPos rel, Direction side) {
        return h.getLevel().getCapability(Capabilities.Item.BLOCK, h.absolutePos(rel), side);
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void cokeOvenForms2x2x2(PlaytestHelper h) {
        open(h);
        oven(h, 2, false);
        h.succeedWhen(() -> {
            CokeOvenBlockEntity be = (CokeOvenBlockEntity) h.getBlockEntity(new BlockPos(5, 4, 5));
            h.assertTrue(be.getControllerBE() != null && be.getControllerBE().getWidth() == 2
                    && be.getControllerBE().getHeight() == 2, "2x2x2 oven did not form");
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void cokeOvenInputIsInsertOnly(PlaytestHelper h) {
        open(h);
        oven(h, 1, false);
        h.runAfterDelay(5, () -> {
            ResourceHandler<ItemResource> view = items(h, new BlockPos(4, 3, 4), Direction.NORTH);
            h.assertTrue(view != null && Slots.slots(view) == 2, "compact two-slot view missing");
            h.assertTrue(Slots.insert(view, 0, new ItemStack(Items.COBBLESTONE), false).getCount() == 1, "took a non-recipe item");
            h.assertTrue(Slots.insert(view, 0, new ItemStack(Items.COAL, 8), false).isEmpty(), "refused coal");
            h.assertTrue(Slots.extract(view, 0, 64, false).isEmpty(), "input could be extracted");
            h.assertTrue(items(h, new BlockPos(4, 3, 4), null) != null, "no side-less view");
            h.succeed();
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void cokeOvenMakesCokeAndLights(PlaytestHelper h) {
        open(h);
        oven(h, 1, true);
        h.runAfterDelay(5, () -> Slots.insert(items(h, new BlockPos(4, 3, 4), Direction.UP), 0, new ItemStack(Items.COAL, 4), false));
        h.succeedWhen(() -> {
            h.assertBlockProperty(new BlockPos(4, 3, 4), CokeOvenBlock.LIT, true);
            ItemStack out = Slots.stack(items(h, new BlockPos(4, 3, 4), Direction.DOWN), 1);
            h.assertTrue(out.is(ModItems.COAL_COKE.get()) && out.getCount() == 4, "expected 4 coke, got " + out);
        });
    }

    /** A 1x1x1 oven holds 1000 mB; 8 coal make 2000 mB. It must keep coking (creosote vents, never stalls). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 2400)
    public static void cokeOvenVentsInsteadOfStalling(PlaytestHelper h) {
        open(h);
        oven(h, 1, true);
        h.runAfterDelay(5, () -> Slots.insert(items(h, new BlockPos(4, 3, 4), Direction.UP), 0, new ItemStack(Items.COAL, 8), false));
        h.succeedWhen(() -> {
            ItemStack out = Slots.stack(items(h, new BlockPos(4, 3, 4), Direction.DOWN), 1);
            h.assertTrue(out.getCount() == 8, "oven stalled at " + out.getCount() + " coke");
        });
    }

    /**
     * Vanilla walls every test structure in barrier blocks before the test runs; they get in the way when the tests
     * are run in runClient as live demonstrations (Kragnoth, 2026-11-22), and nothing here needs containing. Every
     * test strips them first.
     */
    private static void open(PlaytestHelper h) {
        h.removeBarriers();
    }

    private static net.minecraft.world.level.block.Block block(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse(id));
    }

    /**
     * Diesel engine fires up: one crankcase (output east) with one cylinder, a Create Fluid Tank of creosote against
     * its north side, a Create Creative Motor at the front as the starter (read-only: not connected), a Create shaft
     * on the back. Expect: running, output shaft at 64 RPM, stress capacity, cylinder RUNNING, creosote burning.
     */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void dieselEngineStartsAndDrivesShaft(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 5);
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
        h.setBlock(cc.above().south(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.SOUTH));
        h.setBlock(cc.north(), block("create:fluid_tank"));
        h.setBlock(cc.east(), block("create:shaft").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.X));
        h.runAfterDelay(2, () -> {
            var tank = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(cc.north()), Direction.SOUTH);
            h.assertTrue(tank != null, "no tank capability");
            Slots.fill(tank, new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get(), 4000),
                    false);
            h.setBlock(cc.west(), block("create:creative_motor").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
        });
        h.succeedWhen(() -> {
            var shaft = (com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(cc.east());
            h.assertTrue(Math.abs(shaft.getSpeed()) == 64, "output shaft turning at " + shaft.getSpeed());
            var engine = (com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity) h.getBlockEntity(cc);
            h.assertTrue(engine.calculateAddedStressCapacity() > 0, "engine gives no stress capacity");
            h.assertBlockProperty(cc.above().south(), com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.RUNNING, true);
            var tank = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(cc.north()), Direction.SOUTH);
            h.assertTrue(Slots.fluid(tank, 0).getAmount() < 4000, "no creosote burnt");
        });
    }

    /** A cylinder added while the engine runs joins in (RUNNING set, capacity up) within the 1 s rescan. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void dieselCylinderAddedWhileRunningJoins(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 5);
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
        h.setBlock(cc.above().south(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.SOUTH));
        h.setBlock(cc.north(), block("create:fluid_tank"));
        h.runAfterDelay(2, () -> {
            Slots.fill(h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(cc.north()), Direction.SOUTH),
                    new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get(), 4000), false);
            h.setBlock(cc.west(), block("create:creative_motor").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
        });
        h.runAfterDelay(80, () -> h.setBlock(cc.above().north(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.NORTH)));
        h.runAfterDelay(130, () -> h.succeedWhen(() -> {
            h.assertBlockProperty(cc.above().north(), com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.RUNNING, true);
            var engine = (com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity) h.getBlockEntity(cc);
            h.assertTrue(engine.cylinderCount() == 2, "engine counts " + engine.cylinderCount() + " cylinders");
        }));
    }

    /** 2x2x2 vat over campfires forms one vat; water + sugar cane ferments to ethanol, all four batches at once. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void fermentingVatFormsAndFerments(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 2, 4);
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                h.setBlock(base.offset(x, 0, z), net.minecraft.world.level.block.Blocks.CAMPFIRE);
                for (int y = 1; y <= 2; y++) {
                    h.setBlock(base.offset(x, y, z), ModBlocks.FERMENTING_VAT.get());
                }
            }
        }
        BlockPos vat = base.above();
        h.runAfterDelay(5, () -> {
            var level = h.getLevel();
            var fl = level.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(vat.above().east()), Direction.UP);
            h.assertTrue(fl != null && Slots.capacity(fl, 0) == 8 * 2000, "vat did not form as 2x2x2");
            Slots.fill(fl, new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                    false);
            var it = level.getCapability(Capabilities.Item.BLOCK, h.absolutePos(vat.south()), Direction.NORTH);
            var rest = Slots.insert(it, 0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SUGAR_CANE, 16), false);
            h.assertTrue(rest.isEmpty(), "vat refused sugar cane");
            h.assertTrue(Slots.insert(it, 0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE), true).getCount() == 1,
                    "vat took a non-ingredient");
        });
        h.succeedWhen(() -> {
            var fl = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(vat), Direction.UP);
            var out = Slots.fluid(fl, 1);
            h.assertTrue(out.getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.ETHANOL.source.get() && out.getAmount() == 1000,
                    "product " + out.getAmount() + " " + out.getFluid());
            h.assertTrue(Slots.fluid(fl, 0).isEmpty(), "water left over");
        });
    }

    /** A lit Campfire Stand under a vat is passive heat (x1); doused, the vat has none. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void campfireStandHeatsVat(PlaytestHelper h) {
        open(h);
        BlockPos stand = new BlockPos(4, 2, 4);
        h.setBlock(stand, ModBlocks.COPPER_CAMPFIRE_STAND.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.FIRE, com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.CAMPFIRE)
                .setValue(com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.LIT, true));
        h.setBlock(stand.above(), ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(40, () -> {
            var vat = (com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity) h.getBlockEntity(stand.above());
            h.assertTrue(vat.speed() == 1F, "lit stand gave heat " + vat.speed());
            h.setBlock(stand, h.getBlockState(stand).setValue(com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.LIT, false));
        });
        h.runAfterDelay(80, () -> h.succeedWhen(() -> {
            var vat = (com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity) h.getBlockEntity(stand.above());
            h.assertTrue(vat.speed() == 0F, "doused stand still gives heat " + vat.speed());
        }));
    }

    /** Stands are fan catalysts: air passes through; lit campfire = smoking, lit soul = haunting, unlit / empty = neither. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void campfireStandIsFanCatalyst(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(4, 2, 4);
        var base = ModBlocks.BRASS_CAMPFIRE_STAND.get().defaultBlockState();
        var FIRE = com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.FIRE;
        var LIT = com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.LIT;
        h.assertTrue(base.is(com.simibubi.create.content.kinetics.fan.AirCurrent.FAN_TRANSPARENT), "stand blocks fans");
        Object[][] cases = {
                {com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.CAMPFIRE, true, true, false},
                {com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.SOUL, true, false, true},
                {com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.CAMPFIRE, false, false, false},
                {com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.NONE, false, false, false}};
        for (Object[] c : cases) {
            h.setBlock(p, base.setValue(FIRE, (com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire) c[0]).setValue(LIT, (Boolean) c[1]));
            BlockPos abs = h.absolutePos(p);
            var type = com.simibubi.create.content.kinetics.fan.processing.FanProcessingType.getAt(h.getLevel(), abs);
            h.assertTrue(type instanceof com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes.SmokingType == (Boolean) c[2],
                    "smoking wrong for " + c[0] + " lit=" + c[1]);
            h.assertTrue(type instanceof com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes.HauntingType == (Boolean) c[3],
                    "haunting wrong for " + c[0] + " lit=" + c[1]);
        }
        h.succeed();
    }

    /** No pump: a crankcase pulls fuel out of a tank through a 3-pipe run into its reservoir, and the engine starts. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void crankcasePullsFuelThroughPipes(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 6);
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
        h.setBlock(cc.above().south(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.SOUTH));
        var pipe = block("create:fluid_pipe").defaultBlockState();
        for (var prop : new net.minecraft.world.level.block.state.properties.BooleanProperty[]{
                net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST,
                net.minecraft.world.level.block.state.properties.BlockStateProperties.UP, net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN}) {
            pipe = pipe.setValue(prop, false);
        }
        pipe = pipe.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, true)
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, true);
        for (int z = 1; z <= 3; z++) {
            h.setBlock(cc.north(z), pipe);
        }
        BlockPos tank = cc.north(4);
        h.setBlock(tank, block("create:fluid_tank"));
        h.runAfterDelay(2, () -> {
            Slots.fill(h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(tank), Direction.SOUTH),
                    new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get(), 4000), false);
            h.setBlock(cc.west(), block("create:creative_motor").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
        });
        h.runAfterDelay(60, () -> h.succeedWhen(() -> {
            var engine = (com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity) h.getBlockEntity(cc);
            h.assertTrue(engine.reservoirFluid().getAmount() > 0, "reservoir empty: nothing pulled through the pipes");
            h.assertBlockProperty(cc.above().south(), com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.RUNNING, true);
        }));
    }

    private static BlockPos beltRig(PlaytestHelper h, BlockPos fly, BlockPos pulley, BlockPos motorAt, Direction motorFacing) {
        var ax = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
        h.setBlock(fly, ModBlocks.DIESEL_FLYWHEEL.get().defaultBlockState().setValue(ax, Direction.Axis.X));
        h.setBlock(pulley, ModBlocks.DRIVE_PULLEY.get().defaultBlockState().setValue(ax, Direction.Axis.X));
        h.setBlock(motorAt, block("create:creative_motor").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, motorFacing));
        return motorAt;
    }

    /** Drive Belt: motor on the flywheel's shaft; the belted pulley 4 blocks up turns at 4x. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveBeltQuadruplesSpeed(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), pulley = fly.above(4);
        beltRig(h, fly, pulley, fly.west(), Direction.EAST);
        h.runAfterDelay(2, () -> h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                h.getLevel(), h.absolutePos(fly), h.absolutePos(pulley)), "belt refused"));
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            float in = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(fly)).getSpeed();
            float out = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(pulley)).getSpeed();
            h.assertTrue(in != 0 && out == in * 4, "flywheel " + in + " rpm, pulley " + out + " rpm");
        }));
    }

    /** Driving the pulley turns the flywheel at a quarter of its speed. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveBeltReverseQuarters(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), pulley = fly.above(3);
        beltRig(h, fly, pulley, pulley.east(), Direction.WEST);
        h.runAfterDelay(2, () -> com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                h.getLevel(), h.absolutePos(pulley), h.absolutePos(fly)));
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            float in = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(pulley)).getSpeed();
            float out = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(fly)).getSpeed();
            h.assertTrue(in != 0 && out * 4 == in, "pulley " + in + " rpm, flywheel " + out + " rpm");
        }));
    }

    /** Breaking the pulley drops the belt, frees the flywheel, and the pulley side stops. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveBeltDropsWhenWheelBroken(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), pulley = fly.above(2);
        beltRig(h, fly, pulley, fly.west(), Direction.EAST);
        h.runAfterDelay(2, () -> h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                h.getLevel(), h.absolutePos(fly), h.absolutePos(pulley)), "chain refused at a 2 block gap"));
        h.runAfterDelay(10, () -> h.destroyBlock(pulley));
        h.runAfterDelay(14, () -> h.succeedWhen(() -> {
            h.assertItemEntityPresent(com.kragnoth.creativeengineering.registry.ModItems.DRIVE_BELT.get(), pulley, 5);   // it falls
            var w = (com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity) h.getBlockEntity(fly);
            h.assertFalse(w.hasBelt(), "flywheel still thinks it has a belt");
            h.assertTrue(w.getSpeed() != 0, "flywheel lost its motor drive");
        }));
    }

    /** A block entity's data, then the block lifted out without breaking it, as a contraption does. */
    private static CompoundTag lift(PlaytestHelper h, BlockPos at) {
        CompoundTag tag = h.getBlockEntity(at).saveWithFullMetadata(h.getLevel().registryAccess());
        h.getLevel().removeBlockEntity(h.absolutePos(at));
        h.setBlock(at, Blocks.AIR);
        return tag;
    }

    /** Sets a lifted block down turned by {@code t} about {@code pivot}, as a contraption does. */
    private static void setDown(PlaytestHelper h, BlockPos at, BlockState state, CompoundTag tag, BlockPos pivot,
            com.simibubi.create.content.contraptions.StructureTransform t) {
        BlockPos to = t.apply(at.subtract(pivot));
        h.getLevel().setBlockAndUpdate(to, t.apply(state));
        BlockEntity be = h.getLevel().getBlockEntity(to);
        tag.putInt("x", to.getX());
        tag.putInt("y", to.getY());
        tag.putInt("z", to.getZ());
        be.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
        t.apply(be);
    }

    private static int driveBeltsOnGround(PlaytestHelper h, BlockPos near) {
        return h.getEntities(net.minecraft.world.entity.EntityType.ITEM, near, 12).stream().map(e -> e.getItem())
                .filter(i -> i.is(com.kragnoth.creativeengineering.registry.ModItems.DRIVE_BELT.get())).mapToInt(i -> i.getCount()).sum();
    }

    /** Two chained wheels on a contraption that comes down a quarter turn round are still chained to each other. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveChainTurnsWithItsWheels(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), sprocket = fly.south(3);
        beltRig(h, fly, sprocket, fly.west(), Direction.EAST);
        h.setBlock(fly.west(), Blocks.AIR);
        h.runAfterDelay(2, () -> {
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                    h.getLevel(), h.absolutePos(fly), h.absolutePos(sprocket)), "chain refused");
            BlockState f = h.getBlockState(fly), s = h.getBlockState(sprocket);
            CompoundTag ft = lift(h, fly), st = lift(h, sprocket);
            var turn = new com.simibubi.create.content.contraptions.StructureTransform(h.absolutePos(fly), Direction.Axis.Y,
                    net.minecraft.world.level.block.Rotation.CLOCKWISE_90, net.minecraft.world.level.block.Mirror.NONE);
            setDown(h, fly, f, ft, fly, turn);
            setDown(h, sprocket, s, st, fly, turn);
            BlockPos there = turn.apply(sprocket.subtract(fly));
            h.runAfterDelay(40, () -> {
                var w = (com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity) h.getBlockEntity(fly);
                h.assertTrue(w.partnerAt(there) != null, "the chain came off; on the ground: " + driveBeltsOnGround(h, fly));
                h.assertTrue(driveBeltsOnGround(h, fly) == 0, "a chain dropped as well");
                h.succeed();
            });
        });
    }

    /** A contraption that carries off one of two chained wheels breaks the chain: one chain drops, not one per wheel. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveChainDropsOnceWhenOneWheelMoves(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), sprocket = fly.south(3);
        beltRig(h, fly, sprocket, fly.west(), Direction.EAST);
        h.setBlock(fly.west(), Blocks.AIR);
        h.runAfterDelay(2, () -> {
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                    h.getLevel(), h.absolutePos(fly), h.absolutePos(sprocket)), "chain refused");
            BlockState s = h.getBlockState(sprocket);
            CompoundTag st = lift(h, sprocket);
            h.runAfterDelay(25, () -> setDown(h, sprocket, s, st, sprocket,
                    new com.simibubi.create.content.contraptions.StructureTransform(h.absolutePos(sprocket.above(2)), Direction.Axis.Y,
                            net.minecraft.world.level.block.Rotation.NONE, net.minecraft.world.level.block.Mirror.NONE)));
            h.runAfterDelay(60, () -> {
                var a = (com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity) h.getBlockEntity(fly);
                var b = (com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity) h.getBlockEntity(sprocket.above(2));
                h.assertFalse(a.hasBelt() || b.hasBelt(), "a wheel still thinks it has a chain");
                h.assertTrue(driveBeltsOnGround(h, fly) == 1, "chains on the ground: " + driveBeltsOnGround(h, fly));
                h.succeed();
            });
        });
    }

    /** A lying treated beam in a turned schematic lies the other way: its run along X becomes one along Z and back. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void treatedBeamTurns(PlaytestHelper h) {
        var X = com.simibubi.create.content.decoration.girder.GirderBlock.X;
        var Z = com.simibubi.create.content.decoration.girder.GirderBlock.Z;
        BlockState s = ModBlocks.TREATED_BEAM.get().defaultBlockState().setValue(X, true).setValue(Z, false);
        BlockState turned = s.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        h.assertTrue(turned.getValue(Z) && !turned.getValue(X), "turned: " + turned);
        BlockState back = turned.rotate(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90);
        h.assertTrue(back.getValue(X) && !back.getValue(Z), "and back: " + back);
        h.succeed();
    }

    /** A structure or contraption that turns a pumpjack turns the beam bearing with it, or the rig would stop. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void beamBearingTurnsWithItsRig(PlaytestHelper h) {
        var facing = com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlock.FACING;
        BlockState s = ModBlocks.BEAM_BEARING.get().defaultBlockState().setValue(facing, Direction.SOUTH);
        h.assertTrue(s.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(facing) == Direction.WEST, "not turned");
        h.assertTrue(s.mirror(net.minecraft.world.level.block.Mirror.LEFT_RIGHT).getValue(facing) == Direction.NORTH, "not mirrored");
        h.succeed();
    }

    /** Chains go anywhere in the wheels' plane: flywheel to a sprocket 3 blocks to the side at the same height = 4x. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveChainSideways(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 3, 3), sprocket = fly.south(3);
        beltRig(h, fly, sprocket, fly.west(), Direction.EAST);
        h.runAfterDelay(2, () -> h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                h.getLevel(), h.absolutePos(fly), h.absolutePos(sprocket)), "sideways chain refused"));
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            float in = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(fly)).getSpeed();
            float out = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(sprocket)).getSpeed();
            h.assertTrue(in != 0 && out == in * 4, "flywheel " + in + " rpm, sprocket " + out + " rpm");
        }));
    }

    /** Sprocket to sprocket on a diagonal is 1:1; a sprocket out of the plane is refused. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveChainSprocketToSprocket(PlaytestHelper h) {
        open(h);
        var ax = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
        BlockPos a = new BlockPos(5, 2, 2), b = a.offset(0, 2, 3), off = a.offset(1, 2, 3);
        for (BlockPos p : new BlockPos[]{a, b, off}) {
            h.setBlock(p, ModBlocks.DRIVE_PULLEY.get().defaultBlockState().setValue(ax, Direction.Axis.X));
        }
        h.setBlock(a.west(), block("create:creative_motor").defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.EAST));
        h.runAfterDelay(2, () -> {
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.linkProblem(
                    h.getLevel(), h.absolutePos(a), h.absolutePos(off)) != null, "out-of-plane chain accepted");
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                    h.getLevel(), h.absolutePos(a), h.absolutePos(b)), "diagonal sprocket chain refused");
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            float in = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(a)).getSpeed();
            float out = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(b)).getSpeed();
            h.assertTrue(in != 0 && out == in, "sprocket " + in + " rpm, other sprocket " + out + " rpm");
        }));
    }

    /** A sprocket relays: flywheel -> sprocket A (4x) -> sprocket B (1:1); a third chain on A is refused. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void driveChainRelay(PlaytestHelper h) {
        open(h);
        var ax = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS;
        BlockPos fly = new BlockPos(5, 2, 2), a = fly.south(3), b = a.offset(0, 3, 2), c = a.offset(0, 0, 3);
        beltRig(h, fly, a, fly.west(), Direction.EAST);
        for (BlockPos p : new BlockPos[]{b, c}) {
            h.setBlock(p, ModBlocks.DRIVE_PULLEY.get().defaultBlockState().setValue(ax, Direction.Axis.X));
        }
        h.runAfterDelay(2, () -> {
            var L = h.getLevel();
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(L, h.absolutePos(fly), h.absolutePos(a)), "first chain refused");
            h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(L, h.absolutePos(a), h.absolutePos(b)), "relay chain refused");
            h.assertTrue("taken".equals(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.linkProblem(
                    L, h.absolutePos(a), h.absolutePos(c))), "third chain on one wheel accepted");
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            float in = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(fly)).getSpeed();
            float out = ((com.simibubi.create.content.kinetics.base.KineticBlockEntity) h.getBlockEntity(b)).getSpeed();
            h.assertTrue(in != 0 && out == in * 4, "flywheel " + in + " rpm, relayed sprocket " + out + " rpm");
        }));
    }

    /** A 1x1x3 Distilling Tank on a campfire splits hooch (water on level 1, vodka on level 2, pushed into a Steel Storage Tank beside it, which gets a coupling). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void distillingTankSplitsHooch(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 2, 5);
        h.setBlock(base, net.minecraft.world.level.block.Blocks.CAMPFIRE);
        for (int y = 1; y <= 3; y++) {
            h.setBlock(base.above(y), ModBlocks.DISTILLING_TANK.get());
        }
        BlockPos boiler = base.above(), lvl1 = base.above(2), lvl2 = base.above(3);
        var hooch = new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.HOOCH.source.get(), 1000);
        h.runAfterDelay(5, () -> {
            var L = h.getLevel();
            var in = L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(boiler), Direction.NORTH);
            h.assertTrue(Slots.fill(in, hooch, false) == 1000, "boiler refused hooch");
            var up = L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(lvl2), Direction.NORTH);
            h.assertTrue(Slots.fill(up, hooch, true) == 0, "a fraction level took input");
            h.assertBlockProperty(lvl2, com.kragnoth.creativeengineering.content.distilling.DistillingTankBlock.VALVE, true);
            // pump-free outlet: a Create fluid tank touching level 2 fills with the vodka
            h.setBlock(lvl2.east(), ModBlocks.STEEL_TANK.get());
        });
        h.runAfterDelay(30, () -> h.succeedWhen(() -> {
            var L = h.getLevel();
            var w = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(lvl1), Direction.NORTH), 0);
            var v = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(lvl2), Direction.NORTH), 0);
            h.assertTrue(w.getFluid() == net.minecraft.world.level.material.Fluids.WATER && w.getAmount() >= 150, "level 1: " + w.getAmount() + " " + w.getFluid());
            var out = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(lvl2.east()), Direction.WEST), 0);
            var col = (com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity) h.getBlockEntity(lvl2);
            h.assertTrue(col.greebles().stream().anyMatch(p -> p.model().equals("distilling_tank_outlet")), "no coupling drawn where the tank touches level 2");
            h.assertTrue(out.getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.VODKA.source.get() && out.getAmount() >= 100,
                    "storage tank beside level 2: " + out.getAmount() + " " + out.getFluid());
        }));
    }

    /** Like Create tanks: placing one vat on top of a 2x2 vat places the whole 2x2 layer (4 items used). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 60)
    public static void vatPlacesWholeLayer(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 2, 4);
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                h.setBlock(base.offset(x, 0, z), ModBlocks.FERMENTING_VAT.get());
            }
        }
        h.runAfterDelay(5, () -> {
            var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            var stack = new net.minecraft.world.item.ItemStack(com.kragnoth.creativeengineering.registry.ModItems.FERMENTING_VAT.get(), 8);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            BlockPos on = h.absolutePos(base.offset(1, 0, 1));
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            for (int x = 0; x < 2; x++) {
                for (int z = 0; z < 2; z++) {
                    h.assertBlockPresent(ModBlocks.FERMENTING_VAT.get(), base.offset(x, 1, z));
                }
            }
            h.assertTrue(player.getMainHandItem().getCount() == 4, "used " + (8 - player.getMainHandItem().getCount()) + " vats, expected 4");
            h.succeed();
        });
    }

    /** The /test rundistill demo really runs: pumped hooch distils into the water and vodka storage tanks. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void distillDemoRuns(PlaytestHelper h) {
        open(h);
        BlockPos o = new BlockPos(4, 2, 4);
        com.kragnoth.creativeengineering.demo.DemoCommands.buildDistiller(h.getLevel(), h.absolutePos(o));
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            var L = h.getLevel();
            var w = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(com.kragnoth.creativeengineering.demo.DemoCommands.WATER_TANK)), Direction.UP), 0);
            var v = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(com.kragnoth.creativeengineering.demo.DemoCommands.VODKA_TANK)), Direction.UP), 0);
            var src = L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(-1, 1, 2)), Direction.EAST);
            var pump = h.getBlockEntity(o.offset(1, 1, 2));
            var boiler = L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(2, 1, 2)), Direction.WEST);
            String diag = " | creative tank " + (src == null ? "none" : Slots.fluid(src, 0).getAmount() + " " + Slots.fluid(src, 0).getFluid())
                    + " | pump " + (pump instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k ? k.getSpeed() + " rpm" : String.valueOf(pump))
                    + " | boiler " + (boiler == null ? "none" : Slots.fluid(boiler, 0).getAmount() + " " + Slots.fluid(boiler, 0).getFluid());
            if (h.getBlockEntity(o.offset(2, 1, 2)) instanceof com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity t) {
                var b = t.blocker();
                diag += " | size " + java.util.Arrays.toString(t.size()) + " heat " + t.speed() + " progress " + t.progressFraction()
                        + " blocker " + (b == null ? "none" : b.getString()) + " | L1 " + t.layerFluid(1).getAmount() + " " + t.layerFluid(1).getFluid()
                        + " L2 " + t.layerFluid(2).getAmount() + " " + t.layerFluid(2).getFluid();
                var wcap = L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(4, 2, 2)), Direction.WEST);
                diag += " | water tank block " + L.getBlockState(h.absolutePos(o.offset(4, 2, 2))) + " cap " + (wcap == null ? "null" : Slots.capacity(wcap, 0))
                        + " | L1 east neighbour of (3,2,2): " + L.getBlockState(h.absolutePos(o.offset(3, 2, 2))).getBlock();
            }
            h.assertTrue(w.getFluid() == net.minecraft.world.level.material.Fluids.WATER && w.getAmount() >= 150, "water tank: " + w.getAmount() + " " + w.getFluid() + diag);
            h.assertTrue(v.getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.VODKA.source.get() && v.getAmount() >= 100,
                    "vodka tank: " + v.getAmount() + " " + v.getFluid());
        }));
    }

    private static BlockState steelPipe(Direction... open) {
        BlockState s = ModBlocks.STEEL_PIPE.get().defaultBlockState();
        for (Direction d : Direction.values()) {
            s = s.setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(d), java.util.List.of(open).contains(d));
        }
        return s;
    }

    /** A Tap on level 2 gravity-feeds through Steel Pipe: the tank at its height fills, the one above it doesn't. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void tapGravityFeeds(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(3, 2, 5);
        h.setBlock(base, net.minecraft.world.level.block.Blocks.CAMPFIRE);
        for (int y = 1; y <= 3; y++) {
            h.setBlock(base.above(y), ModBlocks.DISTILLING_TANK.get());
        }
        BlockPos lvl2 = base.above(3), tap = lvl2.east(), junction = tap.east(), low = junction.east(), riser = junction.above(), high = riser.above();
        h.setBlock(tap, ModBlocks.TAP.get().defaultBlockState().setValue(com.kragnoth.creativeengineering.content.distilling.TapBlock.FACING, Direction.EAST));
        h.setBlock(low, ModBlocks.STEEL_TANK.get());
        h.setBlock(high, ModBlocks.STEEL_TANK.get());
        h.setBlock(junction, steelPipe(Direction.WEST, Direction.EAST, Direction.UP));
        h.setBlock(riser, steelPipe(Direction.DOWN, Direction.UP));
        h.runAfterDelay(5, () -> Slots.fill(h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(base.above()), Direction.NORTH),
                    new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.HOOCH.source.get(), 1000), false));
        h.runAfterDelay(30, () -> h.succeedWhen(() -> {
            var L = h.getLevel();
            var lo = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(low), Direction.WEST), 0);
            var hi = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(high), Direction.DOWN), 0);
            h.assertTrue(lo.getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.VODKA.source.get() && lo.getAmount() >= 100,
                    "tank at the tap's height: " + lo.getAmount() + " " + lo.getFluid());
            h.assertTrue(hi.isEmpty(), "tank above the tap got " + hi.getAmount() + " " + hi.getFluid());
        }));
    }

    // ------------------------------------------------------------------------------------------------ petroleum
    private static final String PJ = "com.kragnoth.creativeengineering.content.petroleum";

    private static net.minecraft.world.level.block.state.BlockState create(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("create", id)).defaultBlockState();
    }

    /**
     * Crank Gearbox at g facing south with a creative motor on its east side, a column of industrial iron `height`
     * high `a` blocks on with a Walking Beam Bearing on top; returns the column's base.
     */
    private static BlockPos pumpjack(PlaytestHelper h, BlockPos g, int a, int height) {
        h.setBlock(g, ModBlocks.PUMPJACK.get().defaultBlockState().setValue(com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING, Direction.SOUTH));
        h.setBlock(g.east(), create("creative_motor").setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.WEST));
        BlockPos base = g.south(a);
        for (int y = 0; y < height; y++) {
            h.setBlock(base.above(y), create("industrial_iron_block"));
        }
        h.setBlock(base.above(height), ModBlocks.BEAM_BEARING.get().defaultBlockState().setValue(com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlock.FACING, Direction.SOUTH));
        return base;
    }

    /** The smallest rig (column 2, rear arm 1, reach 1): returns where its Wellhead goes. */
    private static BlockPos pumpjack(PlaytestHelper h, BlockPos g) {
        return pumpjack(h, g, 1, 2).south();
    }

    private static com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity wellhead(PlaytestHelper h, BlockPos rel) {
        return (com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity) h.getBlockEntity(rel);
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void pumpjackDrawsCrudeIntoTank(PlaytestHelper h) {
        open(h);
        BlockPos well = pumpjack(h, new BlockPos(4, 2, 3));
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        net.minecraft.world.level.ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(h.absolutePos(well));
        com.kragnoth.creativeengineering.content.petroleum.OilVeins.force(chunk, 60);
        h.setBlock(well.east(), ModBlocks.STEEL_TANK.get());   // straight off the wellhead's side
        h.runAfterDelay(160, () -> h.succeedWhen(() -> {
            var t = Slots.fluid(h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(well.east()), Direction.WEST), 0);
            h.assertTrue(t.getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.CRUDE_OIL.source.get() && t.getAmount() >= 10,
                    "tank by the wellhead: " + t.getAmount() + " " + t.getFluid());
            com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(chunk);
        }));
    }

    /** The probe's guide line points at the vein chunk's middle and gives only the rough distance. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void probeGuidePointsAtTheVein(PlaytestHelper h) {
        BlockPos from = new BlockPos(8, 64, 8);
        var east = com.kragnoth.creativeengineering.content.petroleum.ProbeGuide.towards(from, new net.minecraft.world.level.ChunkPos(3, 0));
        h.assertTrue(Math.abs(east.heading()) < 0.01F && east.distance() == 48, "east: " + east);
        var north = com.kragnoth.creativeengineering.content.petroleum.ProbeGuide.towards(from, new net.minecraft.world.level.ChunkPos(0, -2));
        h.assertTrue(Math.abs(north.heading() + Math.PI / 2) < 0.01 && north.distance() == 32, "north: " + north);
        h.succeed();
    }

    /** No vein: the overworld well source is water (data/creativeengineering/well_sources/water.json). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void pumpjackWithoutVeinDrawsWater(PlaytestHelper h) {
        open(h);
        BlockPos well = pumpjack(h, new BlockPos(4, 2, 3));
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        net.minecraft.world.level.ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(h.absolutePos(well));
        com.kragnoth.creativeengineering.content.petroleum.OilVeins.force(chunk, 0);
        h.runAfterDelay(120, () -> h.succeedWhen(() -> {
            var w = wellhead(h, well);
            h.assertTrue(w.tank().getFluid().getFluid() == net.minecraft.world.level.material.Fluids.WATER && w.tank().getFluidAmount() > 0,
                    "dry-of-oil well gave " + w.tank().getFluidAmount() + " " + w.tank().getFluid().getFluid());
            com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(chunk);
        }));
    }

    /** A Wellhead with no Pumpjack, and a Pumpjack with nothing in front, both do nothing (no magic). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void wellheadNeedsAPumpjack(PlaytestHelper h) {
        open(h);
        BlockPos lone = new BlockPos(9, 2, 9);
        h.setBlock(lone, ModBlocks.WELLHEAD.get());
        BlockPos g = new BlockPos(4, 2, 3);
        pumpjack(h, g);
        h.runAfterDelay(100, () -> h.succeedWhen(() -> {
            h.assertTrue(wellhead(h, lone).tank().isEmpty(), "lone wellhead pumped " + wellhead(h, lone).tank().getFluidAmount());
            var pj = (com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity) h.getBlockEntity(g);
            h.assertTrue(pj.getSpeed() != 0 && pj.rig() != null && pj.rig().well() == null, "pumpjack should turn with nothing to stroke");
            h.assertTrue(pj.calculateStressApplied() == com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity.IDLE_SU_PER_RPM, "idle stress");
        }));
    }

    /** Reach 2 past the post doubles the stroke: twice the draw and twice the stress of the short rig. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void longReachDoublesStroke(PlaytestHelper h) {
        open(h);
        BlockPos g = new BlockPos(4, 2, 2);
        BlockPos well = pumpjack(h, g, 1, 2).south(2);
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        net.minecraft.world.level.ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(h.absolutePos(well));
        com.kragnoth.creativeengineering.content.petroleum.OilVeins.force(chunk, 40);
        h.runAfterDelay(60, () -> h.succeedWhen(() -> {
            var pj = (com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity) h.getBlockEntity(g);
            var w = wellhead(h, well);
            h.assertTrue(pj.rig() != null && pj.rig().b() == 2 && pj.rig().stroke() == 2F, "rig " + pj.rig());
            float expected = 40 * pj.power() * 2;
            h.assertTrue(Math.abs(w.pumpRate() - expected) < 0.01F, "draw " + w.pumpRate() + " expected " + expected);
            h.assertTrue(pj.calculateStressApplied() == 2 * com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity.SU_PER_RPM, "stress " + pj.calculateStressApplied());
            com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(chunk);
        }));
    }

    /** Reach 6 on a 2-high column would swing the horsehead into the well: it refuses to run until the column is 5 high. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void longReachNeedsATallColumn(PlaytestHelper h) {
        open(h);
        BlockPos g = new BlockPos(2, 1, 1);
        BlockPos base = pumpjack(h, g, 1, 2);
        BlockPos well = base.south(6);
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        h.runAfterDelay(40, () -> {
            var pj = (com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity) h.getBlockEntity(g);
            h.assertTrue(pj.rig() != null && pj.rig().b() == 6 && pj.rig().tooShort(), "2-high column with reach 6 should be too short: " + pj.rig());
            h.assertTrue(wellhead(h, well).pumpRate() == 0, "too-short rig pumped " + wellhead(h, well).pumpRate());
            for (int y = 2; y < 5; y++) {   // raise the column: move the bearing up
                h.setBlock(base.above(y), create("industrial_iron_block"));
            }
            h.setBlock(base.above(5), ModBlocks.BEAM_BEARING.get().defaultBlockState().setValue(com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlock.FACING, Direction.SOUTH));
            h.runAfterDelay(40, () -> h.succeedWhen(() -> {
                var r = pj.rig();
                h.assertTrue(r != null && r.h() == 5 && !r.tooShort() && r.stroke() == 6F, "5-high column rig " + r);
                h.assertTrue(wellhead(h, well).pumpRate() > 0, "tall rig should pump");
            }));
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void seismicProbeFindsVein(PlaytestHelper h) {
        open(h);
        BlockPos here = h.absolutePos(new BlockPos(4, 1, 4));
        net.minecraft.world.level.ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(here);
        com.kragnoth.creativeengineering.content.petroleum.OilVeins.force(chunk, 42);
        var msg = com.kragnoth.creativeengineering.content.petroleum.SeismicProbeItem.report(h.getLevel(), here);
        com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(chunk);
        h.assertTrue(msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                && tc.getKey().equals("creativeengineering.probe.here") && String.valueOf(tc.getArgs()[0]).equals("42"), "probe said " + msg.getString());
        h.succeed();
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void crudeDistilsIntoThreeFuels(PlaytestHelper h) {
        open(h);
        var r = h.getLevel().recipeAccess().byKey(Playtests.recipe("distilling/crude_oil")).orElseThrow().value();
        var d = (com.kragnoth.creativeengineering.content.distilling.DistillingRecipe) r;
        h.assertTrue(d.fractions().size() == 4 && d.minHeight() == 5 && d.heat() == 2, "crude recipe shape");
        h.assertTrue(d.fractions().get(0).create().getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.HEAVY_OIL.source.get()
                && d.fractions().get(3).create().getFluid() == com.kragnoth.creativeengineering.registry.ModFluids.GASOLINE.source.get(), "fraction order");
        h.succeed();
    }

    /** The /test runrefinery demo really runs: pumped crude distils into the diesel, kerosene and gasoline tanks. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void refineryDemoRuns(PlaytestHelper h) {
        open(h);
        BlockPos o = new BlockPos(3, 1, 3);
        com.kragnoth.creativeengineering.demo.DemoCommands.buildRefinery(h.getLevel(), h.absolutePos(o));
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            var L = h.getLevel();
            String diag = "";
            if (h.getBlockEntity(o.offset(3, 1, 2)) instanceof com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity t) {
                var b = t.blocker();
                diag = " | heat " + t.speed() + " blocker " + (b == null ? "none" : b.getString()) + " boiler " + t.layerFluid(0).getAmount()
                        + " " + t.layerFluid(0).getFluid();
            }
            if (h.getBlockEntity(o) instanceof com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity pj) {
                diag += " | pumpjack " + pj.getSpeed() + " rpm";
            }
            if (h.getBlockEntity(o.offset(0, 0, 2)) instanceof com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity w) {
                diag += " | wellhead " + w.yieldRate() + " mB/s, tank " + w.tank().getFluidAmount();
            }
            for (var e : java.util.List.of(
                    java.util.Map.entry(com.kragnoth.creativeengineering.demo.DemoCommands.HEAVY_TANK, com.kragnoth.creativeengineering.registry.ModFluids.HEAVY_OIL),
                    java.util.Map.entry(com.kragnoth.creativeengineering.demo.DemoCommands.DIESEL_TANK, com.kragnoth.creativeengineering.registry.ModFluids.DIESEL),
                    java.util.Map.entry(com.kragnoth.creativeengineering.demo.DemoCommands.KEROSENE_TANK, com.kragnoth.creativeengineering.registry.ModFluids.KEROSENE),
                    java.util.Map.entry(com.kragnoth.creativeengineering.demo.DemoCommands.GASOLINE_TANK, com.kragnoth.creativeengineering.registry.ModFluids.GASOLINE))) {
                var f = Slots.fluid(L.getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(e.getKey())), Direction.UP), 0);
                h.assertTrue(f.getFluid() == e.getValue().source.get() && f.getAmount() >= 20, e.getValue().name + " tank: " + f.getAmount() + " " + f.getFluid() + diag);
            }
            com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(net.minecraft.world.level.ChunkPos.containing(h.absolutePos(o.offset(0, 0, 2))));
        }));
    }

    /** Kragnoth: past 16 RPM the crude stopped climbing. The same demo with the motor turned up to 128 RPM must still run. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void refineryRunsFast(PlaytestHelper h) {
        open(h);
        BlockPos o = new BlockPos(3, 1, 3);
        com.kragnoth.creativeengineering.demo.DemoCommands.buildRefinery(h.getLevel(), h.absolutePos(o));
        h.runAfterDelay(5, () -> {
            var m = (com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) h.getBlockEntity(o.offset(1, 0, 0));
            m.generatedSpeed.setValue(128);
        });
        h.runAfterDelay(40, () -> h.succeedWhen(() -> {
            var pj = (com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity) h.getBlockEntity(o);
            var w = (com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity) h.getBlockEntity(o.offset(0, 0, 2));
            String diag = " | pumpjack " + pj.getSpeed() + " rpm overstressed " + pj.isOverStressed() + " | wellhead tank " + w.tank().getFluidAmount();
            if (h.getBlockEntity(o.offset(3, 1, 2)) instanceof com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity t) {
                var b = t.blocker();
                diag += " | boiler " + t.layerFluid(0).getAmount() + " blocker " + (b == null ? "none" : b.getString())
                        + " L1 " + t.layerFluid(1).getAmount() + " L2 " + t.layerFluid(2).getAmount() + " L3 " + t.layerFluid(3).getAmount();
            }
            var f = Slots.fluid(h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(o.offset(com.kragnoth.creativeengineering.demo.DemoCommands.GASOLINE_TANK)), Direction.UP), 0);
            h.assertTrue(f.getAmount() >= 300, "gasoline tank at 128 RPM: " + f.getAmount() + diag);
            com.kragnoth.creativeengineering.content.petroleum.OilVeins.unforce(net.minecraft.world.level.ChunkPos.containing(h.absolutePos(o.offset(0, 0, 2))));
        }));
    }

    /** Every drink bottle drinks like a potion: its buff plus nausea, and the glass bottle back. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void drinkBottlesApplyEffects(PlaytestHelper h) {
        open(h);
        for (var e : ModItems.DRINKS.entrySet()) {
            var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack bottle = new ItemStack(e.getValue().get());
            ItemStack left = bottle.finishUsingItem(h.getLevel(), player);
            h.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.NAUSEA), e.getKey() + ": no nausea");
            h.assertTrue(player.getActiveEffects().size() >= 2, e.getKey() + ": no buff, effects " + player.getActiveEffects());
            boolean bottleBack = left.is(Items.GLASS_BOTTLE) || player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE));
            h.assertTrue(bottleBack, e.getKey() + ": no glass bottle back, got " + left);
        }
        var rm = h.getLevel().recipeAccess();
        h.assertTrue(rm.byKey(Playtests.recipe("filling/vodka_bottle")).isPresent() && rm.byKey(Playtests.recipe("emptying/wine_bottle")).isPresent(),
                "spout / drain recipes");
        h.succeed();
    }

    /** An Oil Can dose on a Create machine cuts its share of the network's stress by a quarter, and asphalt is quick. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void oilCanLubricatesMachines(PlaytestHelper h) {
        open(h);
        BlockPos g = new BlockPos(4, 2, 3);
        pumpjack(h, g, 1, 2);   // a turning gearbox with nothing to stroke: 2 SU/RPM
        h.runAfterDelay(20, () -> {
            var pj = (com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity) h.getBlockEntity(g);
            float before = pj.getOrCreateNetwork().calculateStress();
            var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack can = com.kragnoth.creativeengineering.content.petroleum.OilCanItem.full();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, can);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(g)), Direction.UP, h.absolutePos(g), false);
            var result = can.useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
            float after = pj.getOrCreateNetwork().calculateStress();
            h.assertTrue(result.consumesAction(), "oil can use: " + result);
            h.assertTrue(com.kragnoth.creativeengineering.content.petroleum.Lubrication.isLubricated(pj), "not lubricated");
            h.assertTrue(before > 0 && Math.abs(after - before * 0.75F) < 0.01F, "stress " + before + " -> " + after);
            h.assertTrue(com.kragnoth.creativeengineering.content.petroleum.OilCanItem.amount(player.getMainHandItem()) == 950, "can should hold 950 mB");
            h.assertTrue(ModBlocks.ASPHALT.get().getSpeedFactor() > 1, "asphalt speeds you up");
            h.succeed();
        });
    }

    /** 0.21.0 polish: slag crushes into gravel, asphalt takes slag, and the distilling kit needs no Blaze Burner or brass. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void polishedRecipesLoad(PlaytestHelper h) {
        open(h);
        var rm = h.getLevel().recipeAccess();
        h.assertTrue(rm.byKey(Playtests.recipe("crushing/slag")).isPresent(), "slag crushing recipe");
        h.assertTrue(new ItemStack(ModItems.SLAG.get()).is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                CreativeEngineering.id("asphalt_aggregate"))), "slag is asphalt aggregate");
        for (String id : new String[] {"crafting/distilling_tank", "crafting/tap"}) {
            var r = rm.byKey(Playtests.recipe(id)).orElseThrow().value();
            h.assertFalse(r.placementInfo().isImpossibleToPlace(), id + " has an ingredient nothing matches");
            for (var ing : r.placementInfo().ingredients()) {
                for (ItemStack st : ing.items().map(net.minecraft.world.item.ItemStack::new).toArray(net.minecraft.world.item.ItemStack[]::new)) {
                    h.assertTrue(!st.is(Items.AIR) && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().contains("blaze_burner")
                            && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().contains("brass"), id + " still needs " + st);
                }
            }
        }
        h.succeed();
    }

    // ------------------------------------------------------------------------------------------------ transfers and splitting (26.1.2)

    /** Every item and all the creosote of a coke oven, brick by brick. */
    private static String contents(CokeOvenBlockEntity oven) {
        StringBuilder out = new StringBuilder("creosote " + oven.creosoteTank().getFluidAmount());
        for (CokeOvenBlockEntity p : oven.parts()) {
            out.append(" | ").append(p.getBlockPos().toShortString());
            for (var slots : java.util.List.of(p.ownItems(), p.workItems())) {
                for (int i = 0; i < slots.size(); i++) {
                    out.append(' ').append(slots.getStack(i));
                }
            }
        }
        return out.toString();
    }

    /** Puts 300 coal in and takes 60 coke and 2000 mB of creosote out: more than any one brick holds. */
    private static void moveThroughOven(PlaytestHelper h, Transaction tx) {
        BlockPos brick = new BlockPos(5, 4, 5);
        var items = items(h, brick, Direction.NORTH);
        var fluids = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(brick), Direction.NORTH);
        int in = items.insert(0, ItemResource.of(Items.COAL), 300, tx);
        int out = items.extract(1, ItemResource.of(ModItems.COAL_COKE.get()), 60, tx);
        int creosote = fluids.extract(FluidResource.of(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get()), 2000, tx);
        h.assertTrue(in == 300 && out == 60 && creosote == 2000, "moved " + in + " coal, " + out + " coke, " + creosote + " mB creosote");
    }

    /** An aborted transaction over a 2x2x2 oven leaves every brick as it was; the same moves committed do go through. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void abortedTransactionLeavesOvenUnchanged(PlaytestHelper h) {
        open(h);
        oven(h, 2, false);
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(new BlockPos(5, 4, 5));
            h.assertTrue(be.parts().size() == 8, "2x2x2 oven did not form: " + be.parts().size() + " bricks");
            be.parts().get(1).ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 40));
            be.parts().get(6).ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 40));
            be.creosoteTank().fill(new net.neoforged.neoforge.fluids.FluidStack(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get(), 3000), false);
            Slots.insert(items(h, new BlockPos(5, 4, 5), Direction.UP), 0, new ItemStack(Items.COAL, 20), false);
            String before = contents(be);
            try (Transaction tx = Transaction.openRoot()) {
                moveThroughOven(h, tx);
                h.assertFalse(before.equals(contents(be)), "the open transaction shows no change");
            }
            h.assertTrue(before.equals(contents(be)), "aborted, but the oven changed: " + before + " -> " + contents(be));
            try (Transaction tx = Transaction.openRoot()) {
                moveThroughOven(h, tx);
                tx.commit();
            }
            var view = items(h, new BlockPos(5, 4, 5), Direction.NORTH);
            h.assertTrue(view.getAmountAsInt(0) == 320 && view.getAmountAsInt(1) == 20 && be.creosoteTank().getFluidAmount() == 1000,
                    "committed, but the oven holds " + contents(be));
            h.succeed();
        });
    }

    /** The same for a 2x2x2 vat: 200 sugar cane and 5000 mB of water, aborted, leave nothing behind. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void abortedTransactionLeavesVatUnchanged(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            var items = items(h, base.above(), Direction.NORTH);
            var fluids = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(base.above()), Direction.NORTH);
            var water = FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
            h.assertTrue(Slots.capacity(fluids, 0) == 8 * 2000, "vat did not form as 2x2x2");
            for (boolean commit : new boolean[] {false, true}) {
                try (Transaction tx = Transaction.openRoot()) {
                    int in = items.insert(0, ItemResource.of(Items.SUGAR_CANE), 200, tx);
                    int filled = fluids.insert(water, 5000, tx);
                    h.assertTrue(in == 200 && filled == 5000, "vat took " + in + " sugar cane, " + filled + " mB");
                    h.assertTrue(items.getAmountAsInt(0) == 200 && fluids.getAmountAsInt(0) == 5000, "the open transaction shows no change");
                    if (commit) {
                        tx.commit();
                    }
                }
                h.assertTrue(items.getAmountAsInt(0) == (commit ? 200 : 0) && fluids.getAmountAsInt(0) == (commit ? 5000 : 0),
                        (commit ? "committed" : "aborted") + ", but the vat holds " + items.getAmountAsInt(0) + " items, " + fluids.getAmountAsInt(0) + " mB");
            }
            h.succeed();
        });
    }

    /** A wellhead's outlet only gives: 3000 mB drawn and aborted stay in the well's tank, committed they leave it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void abortedTransactionLeavesWellheadUnchanged(PlaytestHelper h) {
        open(h);
        BlockPos well = new BlockPos(5, 3, 5);
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        h.runAfterDelay(5, () -> {
            com.kragnoth.creativeengineering.content.petroleum.WellheadBlockEntity be = h.getBlockEntity(well);
            var crude = com.kragnoth.creativeengineering.registry.ModFluids.CRUDE_OIL.source.get();
            h.assertTrue(be.tank().fill(new net.neoforged.neoforge.fluids.FluidStack(crude, 5000), false) == 5000, "tank refused crude");
            var out = be.output();
            for (boolean commit : new boolean[] {false, true}) {
                try (Transaction tx = Transaction.openRoot()) {
                    h.assertTrue(out.insert(FluidResource.of(crude), 100, tx) == 0, "the outlet took fluid");
                    int drawn = out.extract(FluidResource.of(crude), 3000, tx);
                    h.assertTrue(drawn == 3000 && be.tank().getFluidAmount() == 2000, "drew " + drawn + " mB, tank " + be.tank().getFluidAmount());
                    if (commit) {
                        tx.commit();
                    }
                }
                var left = be.tank().getFluid();
                h.assertTrue(left.is(crude) && left.getAmount() == (commit ? 2000 : 5000),
                        (commit ? "committed" : "aborted") + ", but the tank holds " + left.getAmount() + " mB " + left.getFluid());
            }
            h.succeed();
        });
    }

    /** Filling and draining a crankcase's fuel reservoir through its side face: aborted nothing changes, committed it does. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void abortedTransactionLeavesReservoirUnchanged(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 5);
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
        h.runAfterDelay(5, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity be = h.getBlockEntity(cc);
            var tank = h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(cc), Direction.NORTH);
            var fuel = FluidResource.of(com.kragnoth.creativeengineering.registry.ModFluids.CREOSOTE.get());
            h.assertTrue(tank != null && be.reservoirFluid().isEmpty(), "no empty reservoir on the side face");
            // empty: fill 600; then with 600 in: drain 250
            for (boolean fill : new boolean[] {true, false}) {
                int before = fill ? 0 : 600, during = fill ? 600 : 350;
                for (boolean commit : new boolean[] {false, true}) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int moved = fill ? tank.insert(fuel, 600, tx) : tank.extract(fuel, 250, tx);
                        h.assertTrue(moved == (fill ? 600 : 250) && be.reservoirFluid().getAmount() == during,
                                "moved " + moved + " mB, reservoir " + be.reservoirFluid().getAmount());
                        if (commit) {
                            tx.commit();
                        }
                    }
                    int now = be.reservoirFluid().getAmount();
                    h.assertTrue(now == (commit ? during : before),
                            (fill ? "fill " : "drain ") + (commit ? "committed" : "aborted") + ", but the reservoir holds " + now + " mB");
                }
            }
            h.succeed();
        });
    }

    private static void cube(PlaytestHelper h, BlockPos base, net.minecraft.world.level.block.Block block) {
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
            h.setBlock(p.immutable(), block);
        }
    }

    /** All of an item on the ground in the test, plus what the machine at each position of the cube holds. */
    private static int countAll(PlaytestHelper h, BlockPos base, net.minecraft.world.item.Item item) {
        int n = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds(), e -> e.isAlive() && e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        java.util.Set<Object> seen = new java.util.HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
            var be = h.getBlockEntity(p);
            var own = new java.util.ArrayList<com.kragnoth.creativeengineering.content.shared.MachineItems>();
            if (be instanceof CokeOvenBlockEntity o) {
                own.addAll(java.util.List.of(o.ownItems(), o.workItems()));
            } else if (be instanceof com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity f) {
                own.addAll(java.util.List.of(f.ownItems(), f.workItems()));
            } else if (be instanceof com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity v && !seen.contains(v)) {
                seen.addAll(v.members());   // a vat shows its blocks' slots only as one
                n += v.automationItems().getResource(0).is(item) ? v.automationItems().getAmountAsInt(0) : 0;
            }
            for (var slots : own) {
                for (int i = 0; i < slots.size(); i++) {
                    n += slots.getStack(i).is(item) ? slots.getStack(i).getCount() : 0;
                }
            }
        }
        return n;
    }

    /** Breaks the controller brick, then another one, and counts every item at once and again after the rest has re-formed. */
    private static void breakTwoBricks(PlaytestHelper h, BlockPos base, java.util.Map<net.minecraft.world.item.Item, Integer> expected) {
        java.util.function.Consumer<String> check = when -> expected.forEach((item, count) -> {
            int now = countAll(h, base, item);
            h.assertTrue(now == count, when + ": " + now + " of " + count + " " + item);
        });
        check.accept("before breaking");
        h.destroyBlock(base);
        check.accept("controller broken");
        h.runAfterDelay(25, () -> {
            check.accept("re-formed without the controller");
            h.destroyBlock(base.offset(1, 1, 1));
            check.accept("second brick broken");
        });
        h.runAfterDelay(50, () -> {
            check.accept("re-formed again");
            h.succeed();
        });
    }

    /** Breaking bricks of a coke oven neither loses nor duplicates an item, waiting, coking or finished. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void breakingOvenBricksKeepsItems(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 8, "2x2x2 oven did not form: " + be.parts().size() + " bricks");
            h.assertTrue(Slots.insert(items(h, base, Direction.UP), 0, new ItemStack(Items.COAL, 64), false).isEmpty(), "refused coal");
            for (CokeOvenBlockEntity p : be.parts()) {
                p.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 10));
                p.workItems().setStack(0, new ItemStack(Items.COAL));
            }
            breakTwoBricks(h, base, java.util.Map.of(Items.COAL, 72, ModItems.COAL_COKE.get(), 80));
        });
    }

    /** The same for a blast furnace: iron, fuel, metal, slag and what's being smelted. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void breakingFurnaceBricksKeepsItems(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 8, "2x2x2 furnace did not form: " + be.parts().size() + " bricks");
            for (var p : be.parts()) {
                p.ownItems().setStack(0, new ItemStack(Items.IRON_INGOT, 7));
                p.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 6));
                p.ownItems().setStack(2, new ItemStack(ModItems.STEEL_INGOT.get(), 5));
                p.ownItems().setStack(3, new ItemStack(ModItems.SLAG.get(), 4));
                p.workItems().setStack(1, new ItemStack(Items.IRON_INGOT));
            }
            breakTwoBricks(h, base, java.util.Map.of(Items.IRON_INGOT, 64, ModItems.COAL_COKE.get(), 48, ModItems.STEEL_INGOT.get(), 40,
                    ModItems.SLAG.get(), 32));
        });
    }

    /** The same for a vat, whose blocks each keep their share of the ingredients. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void breakingVatBlocksKeepsItems(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.members().size() == 8, "2x2x2 vat did not form: " + be.members().size() + " blocks");
            try (Transaction tx = Transaction.openRoot()) {   // fills all eight slots
                h.assertTrue(items(h, base, Direction.UP).insert(0, ItemResource.of(Items.SUGAR_CANE), 500, tx) == 500, "refused sugar cane");
                tx.commit();
            }
            breakTwoBricks(h, base, java.util.Map.of(Items.SUGAR_CANE, 500));
        });
    }

    // ------------------------------------------------------------------------------------------------ machines (W5)

    private static final int IRON = BlastFurnaceBlockEntity.IN, FUEL = BlastFurnaceBlockEntity.FUEL, METAL = BlastFurnaceBlockEntity.METAL,
            SLAG = BlastFurnaceBlockEntity.SLAG;

    /** A creative Blaze Burner, lit for good: heat x1 for furnace and oven, x2 for vat and column. */
    private static void burner(PlaytestHelper h, BlockPos pos) {
        burner(h, pos, com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED);
    }

    private static void burner(PlaytestHelper h, BlockPos pos, com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel heat) {
        h.setBlock(pos, create("blaze_burner").setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL, heat));
        com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity b = h.getBlockEntity(pos);
        b.isCreative = true;
        b.setChanged();
    }

    private static void motor(PlaytestHelper h, BlockPos pos, Direction facing) {
        h.setBlock(pos, create("creative_motor").setValue(BlockStateProperties.FACING, facing));
    }

    private static ResourceHandler<FluidResource> fluids(PlaytestHelper h, BlockPos rel, Direction side) {
        return h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(rel), side);
    }

    private static FluidStack hooch(int mb) {
        return new FluidStack(ModFluids.HOOCH.source.get(), mb);
    }

    private static FluidStack water(int mb) {
        return new FluidStack(Fluids.WATER, mb);
    }

    private static void assertFluid(PlaytestHelper h, String what, FluidStack got, Fluid fluid, int mb) {
        h.assertTrue(got.getAmount() == mb && (mb == 0 || got.getFluid() == fluid), what + ": " + got.getAmount() + " " + got.getFluid()
                + ", expected " + mb + " " + fluid);
    }

    /** What a chunk save writes for the block entity there. */
    private static CompoundTag saved(PlaytestHelper h, BlockPos rel) {
        BlockEntity be = h.getBlockEntity(rel);
        return be.saveWithFullMetadata(h.getLevel().registryAccess());
    }

    /**
     * Unloads the block entities and puts new ones read from this NBT in their place, as a chunk does when it unloads and
     * loads again. Whatever isn't saved is gone afterwards.
     */
    private static void reload(PlaytestHelper h, Map<BlockPos, CompoundTag> tags) {
        var level = h.getLevel();
        for (BlockPos rel : tags.keySet()) {
            BlockEntity old = h.getBlockEntity(rel);
            old.onChunkUnloaded();
            level.removeBlockEntity(h.absolutePos(rel));
        }
        tags.forEach((rel, tag) -> {
            BlockPos pos = h.absolutePos(rel);
            BlockEntity be = BlockEntity.loadStatic(pos, level.getBlockState(pos), tag, level.registryAccess());
            h.assertTrue(be != null, "could not load " + tag);
            level.setBlockEntity(be);
        });
    }

    private static void reload(PlaytestHelper h, BlockPos from, BlockPos to) {
        Map<BlockPos, CompoundTag> tags = new LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            tags.put(p.immutable(), saved(h, p.immutable()));
        }
        reload(h, tags);
    }

    // ---- blast furnace

    /** Passive heat does nothing and burns no fuel; a lit burner and no fan make cast iron, one charcoal per iron. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void blastFurnaceNeedsABurnerAndMakesCastIron(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        h.setBlock(p.below(), Blocks.CAMPFIRE);
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            h.assertTrue(Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(), "refused iron");
            h.assertTrue(Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(Items.CHARCOAL, 2), false).isEmpty(), "refused charcoal");
        });
        h.runAfterDelay(60, () -> {   // three heat checks later
            var view = items(h, p, Direction.UP);
            h.assertTrue(view.getAmountAsInt(IRON) == 2 && view.getAmountAsInt(FUEL) == 2, "a campfire started it: " + view.getAmountAsInt(IRON)
                    + " iron, " + view.getAmountAsInt(FUEL) + " charcoal left");
            h.assertBlockProperty(p, BlastFurnaceBlock.LIT, false);
            burner(h, p.below());
            h.succeedWhen(() -> {   // both smelting slots at once: 200 ticks
                var v = items(h, p, Direction.DOWN);
                ItemStack out = Slots.stack(v, METAL);
                h.assertTrue(out.is(ModItems.CAST_IRON_INGOT.get()) && out.getCount() == 2, "expected 2 cast iron, got " + out);
                h.assertTrue(v.getAmountAsInt(IRON) == 0 && v.getAmountAsInt(FUEL) == 0, "left over: " + v.getAmountAsInt(IRON) + " iron, "
                        + v.getAmountAsInt(FUEL) + " charcoal");
            });
        });
    }

    /** A turning fan blowing into the side makes steel; a fan that stands still doesn't count. 2 coke smelt exactly 4 iron. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void blastFurnaceMakesSteelWithATurningFan(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below());
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(p.north(), create("encased_fan").setValue(BlockStateProperties.FACING, Direction.SOUTH));
        motor(h, p.north(2), Direction.SOUTH);
        h.setBlock(p.south(), create("encased_fan").setValue(BlockStateProperties.FACING, Direction.NORTH));   // no motor
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 4), false);
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 2), false);
        });
        h.runAfterDelay(40, () -> h.succeedWhen(() -> {   // two rounds of 200 ticks
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.fans() == 1, "counts " + be.fans() + " fans, one is turning");
            ItemStack out = Slots.stack(items(h, p, Direction.DOWN), METAL);
            h.assertTrue(out.is(ModItems.STEEL_INGOT.get()) && out.getCount() == 4, "expected 4 steel, got " + out);
            h.assertTrue(items(h, p, Direction.DOWN).getAmountAsInt(FUEL) == 0, "coke left over");
        }));
    }

    /** The four slots stay apart on every face: iron and fuel only in, metal and slag only out, one kind of iron at a time. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void blastFurnaceAutomationKeepsSlotsApart(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            be.ownItems().setStack(METAL, new ItemStack(ModItems.STEEL_INGOT.get(), 9));
            be.ownItems().setStack(SLAG, new ItemStack(ModItems.SLAG.get(), 8));
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 3), coke = new ItemStack(ModItems.COAL_COKE.get(), 3);
            for (Direction side : new Direction[] {Direction.UP, Direction.DOWN, Direction.NORTH, null}) {
                var view = items(h, p, side);
                h.assertTrue(view != null && Slots.slots(view) == 4, "no four-slot view on " + side);
                h.assertTrue(Slots.insert(view, IRON, coke, true).getCount() == 3, "coke went into the iron slot, " + side);
                h.assertTrue(Slots.insert(view, FUEL, iron, true).getCount() == 3, "iron went into the fuel slot, " + side);
                h.assertTrue(Slots.insert(view, METAL, new ItemStack(ModItems.STEEL_INGOT.get()), true).getCount() == 1, "metal slot took an item, " + side);
                h.assertTrue(Slots.insert(view, SLAG, new ItemStack(ModItems.SLAG.get()), true).getCount() == 1, "slag slot took an item, " + side);
                h.assertTrue(Slots.extract(view, METAL, 64, true).getCount() == 9 && Slots.extract(view, SLAG, 64, true).getCount() == 8,
                        "outputs can't be taken on " + side);
            }
            var view = items(h, p, Direction.NORTH);
            h.assertTrue(Slots.insert(view, IRON, iron, false).isEmpty() && Slots.insert(view, FUEL, coke, false).isEmpty(), "refused iron or coke");
            h.assertTrue(Slots.extract(view, IRON, 64, true).isEmpty() && Slots.extract(view, FUEL, 64, true).isEmpty(), "inputs could be taken out");
            h.assertTrue(Slots.insert(view, IRON, new ItemStack(Items.RAW_IRON), true).getCount() == 1, "raw iron mixed in with ingots");
            h.succeed();
        });
    }

    /** With the metal slot full the smelted iron waits in its slot and comes out later; a full slag slot stops nothing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void blastFurnaceWaitsForRoomAndVoidsOnlySlag(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below());
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            be.ownItems().setStack(METAL, new ItemStack(ModItems.CAST_IRON_INGOT.get(), 64));
            be.ownItems().setStack(SLAG, new ItemStack(ModItems.SLAG.get(), 64));
            Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.RAW_IRON, 2), false);
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(Items.CHARCOAL, 2), false);
        });
        h.runAfterDelay(300, () -> {   // smelted by about tick 220
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            var view = items(h, p, Direction.DOWN);
            h.assertTrue(be.slotUse()[0] == 2 && be.averageProgress() == 1F, be.slotUse()[0] + " slots waiting at progress " + be.averageProgress());
            h.assertTrue(view.getAmountAsInt(METAL) == 64, "metal slot holds " + view.getAmountAsInt(METAL));
            h.assertTrue(Slots.extract(view, METAL, 64, false).getCount() == 64, "could not empty the metal slot");
        });
        h.runAfterDelay(320, () -> h.succeedWhen(() -> {
            var view = items(h, p, Direction.DOWN);
            h.assertTrue(view.getAmountAsInt(METAL) == 2 && view.getAmountAsInt(SLAG) == 64, "after making room: " + view.getAmountAsInt(METAL)
                    + " metal, " + view.getAmountAsInt(SLAG) + " slag");
        }));
    }

    /** Fuel anywhere in the furnace feeds all its iron: two iron in two bricks, the coke put in as one stack. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void blastFurnaceSharesFuelBetweenBricks(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(p.above(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.parts().size() == 2, "1x1x2 furnace did not form: " + be.parts().size() + " bricks");
            for (int i = 0; i < 2; i++) {   // one by one, like a hopper: each goes to the emptiest brick
                Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT), false);
            }
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 2), false);
            burner(h, p.below());
        });
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            var view = items(h, p, Direction.DOWN);
            h.assertTrue(view.getAmountAsInt(METAL) == 2, "made " + view.getAmountAsInt(METAL) + " of 2 cast iron; left: " + view.getAmountAsInt(IRON)
                    + " iron, " + view.getAmountAsInt(FUEL) + " coke, blocker " + be.automationBlocker(java.util.List.of()));
        }));
    }

    /** Saved and loaded mid-smelt: the furnace stays formed, keeps its progress and the half coke already paid for. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void blastFurnaceSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below());
        h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(p.above(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT), false);
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get()), false);
        });
        h.runAfterDelay(120, () -> {
            BlastFurnaceBlockEntity before = h.getBlockEntity(p);
            float progress = before.averageProgress();
            h.assertTrue(before.slotUse()[0] == 1 && progress > 0.3F && progress < 0.7F, "should be half way: " + progress);
            ((BlastFurnaceBlockEntity) h.getBlockEntity(p.above())).ownItems().setStack(SLAG, new ItemStack(ModItems.SLAG.get(), 7));
            reload(h, p, p.above());
            BlastFurnaceBlockEntity after = h.getBlockEntity(p), top = h.getBlockEntity(p.above());
            h.assertTrue(after != before && after.parts().size() == 2 && top.getControllerBE() == after, "loaded furnace fell apart");
            h.assertTrue(after.averageProgress() == progress && after.speed() == 1F, "progress " + progress + " -> " + after.averageProgress()
                    + ", speed " + after.speed());
            var view = items(h, p.above(), Direction.UP);
            h.assertTrue(view.getAmountAsInt(SLAG) == 7 && view.getAmountAsInt(FUEL) == 0, "loaded " + view.getAmountAsInt(SLAG) + " slag, "
                    + view.getAmountAsInt(FUEL) + " coke");
            // no coke left: only the other half of the first one can smelt this
            Slots.insert(view, IRON, new ItemStack(Items.IRON_INGOT), false);
        });
        h.runAfterDelay(140, () -> h.succeedWhen(() -> {
            ItemStack out = Slots.stack(items(h, p, Direction.DOWN), METAL);
            h.assertTrue(out.is(ModItems.CAST_IRON_INGOT.get()) && out.getCount() == 2, "expected 2 cast iron, got " + out);
        }));
    }

    // ---- coke oven

    /** The creosote every oven in the 2x2x2 cube shows, each oven counted once. */
    private static int creosote(PlaytestHelper h, BlockPos base) {
        var tanks = java.util.Collections.<Object>newSetFromMap(new java.util.IdentityHashMap<>());
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
            BlockEntity be = h.getBlockEntity(p);
            if (be instanceof CokeOvenBlockEntity o && tanks.add(o.creosoteTank())) {
                n += o.creosoteTank().getFluidAmount();
            }
        }
        return n;
    }

    /** Fills a 2x2x2 oven with {@code mb}, breaks its controller, expects {@code left} in the other seven bricks, then repairs it. */
    private static void breakOvenWithCreosote(PlaytestHelper h, int mb, int left) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 8, "2x2x2 oven did not form: " + be.parts().size() + " bricks");
            h.assertTrue(be.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), mb), false) == mb, "oven refused creosote");
            h.destroyBlock(base);
            h.assertTrue(creosote(h, base) == left, "controller broken: " + creosote(h, base) + " mB, expected " + left);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(creosote(h, base) == left, "re-formed without it: " + creosote(h, base) + " mB, expected " + left);
            h.setBlock(base, ModBlocks.COKE_OVEN_BRICKS.get());
        });
        h.runAfterDelay(25, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base.offset(1, 1, 1));
            h.assertTrue(be.parts().size() == 8 && be.creosoteTank().getCapacity() == 8000, "repaired oven has " + be.parts().size() + " bricks, "
                    + be.creosoteTank().getCapacity() + " mB of room");
            h.assertTrue(creosote(h, base) == left, "repaired: " + creosote(h, base) + " mB, expected " + left);
            h.succeed();
        });
    }

    /** 5000 mB fit in the seven bricks left when the controller goes: none of it is lost or doubled. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void cokeOvenKeepsCreosoteWhenBroken(PlaytestHelper h) {
        breakOvenWithCreosote(h, 5000, 5000);
    }

    /** A full oven loses the broken brick's 1000 mB and nothing more, also after the rest has re-formed. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void fullCokeOvenKeepsCreosoteWhenBroken(PlaytestHelper h) {
        breakOvenWithCreosote(h, 8000, 7000);
    }

    /** Two ovens joined by a brick between them become one with the creosote and coke of both. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void cokeOvensMergeCreosote(PlaytestHelper h) {
        open(h);
        BlockPos low = new BlockPos(5, 3, 5), high = low.above(2);
        h.setBlock(low, ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(high, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity a = h.getBlockEntity(low), b = h.getBlockEntity(high);
            a.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 800), false);
            b.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 600), false);
            a.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 11));
            b.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 6));
            h.setBlock(low.above(), ModBlocks.COKE_OVEN_BRICKS.get());
        });
        h.runAfterDelay(15, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(high);
            h.assertTrue(be.parts().size() == 3 && be.creosoteTank().getCapacity() == 3000, "1x1x3 oven did not form: " + be.parts().size() + " bricks");
            for (BlockPos p : new BlockPos[] {low, low.above(), high}) {
                assertFluid(h, "creosote at " + p.toShortString(), Slots.fluid(fluids(h, p, Direction.NORTH), 0), ModFluids.CREOSOTE.get(), 1400);
                h.assertTrue(items(h, p, Direction.NORTH).getAmountAsInt(1) == 17, "coke: " + items(h, p, Direction.NORTH).getAmountAsInt(1));
            }
            h.succeed();
        });
    }

    /** Saved and loaded mid-coking: 2x2x2 oven, coal in four different bricks, 3000 mB of creosote. It finishes on time. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 560)
    public static void cokeOvenSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        for (BlockPos p : BlockPos.betweenClosed(base.below(), base.offset(1, -1, 1))) {
            burner(h, p.immutable());
        }
        cube(h, base, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base);
            be.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 3000), false);
            for (int i = 0; i < 4; i++) {
                Slots.insert(items(h, base, Direction.UP), 0, new ItemStack(Items.COAL), false);
            }
        });
        h.runAfterDelay(200, () -> {
            CokeOvenBlockEntity before = h.getBlockEntity(base);
            float progress = before.averageProgress();
            h.assertTrue(before.slotUse()[0] == 4 && progress > 0.3F && progress < 0.7F, before.slotUse()[0] + " slots, should be half way: " + progress);
            reload(h, base, base.offset(1, 1, 1));
            CokeOvenBlockEntity after = h.getBlockEntity(base);
            h.assertTrue(after != before && after.parts().size() == 8, "loaded oven has " + after.parts().size() + " bricks");
            for (CokeOvenBlockEntity p : after.parts()) {
                h.assertTrue(p.getControllerBE() == after, "brick at " + p.getBlockPos().toShortString() + " lost its controller");
            }
            h.assertTrue(after.slotUse()[0] == 4 && after.averageProgress() == progress, "progress " + progress + " -> " + after.averageProgress());
            h.assertTrue(after.creosoteTank().getFluidAmount() == 3000 && after.creosoteTank().getCapacity() == 8000, "creosote "
                    + after.creosoteTank().getFluidAmount() + " / " + after.creosoteTank().getCapacity());
        });
        h.runAfterDelay(220, () -> h.succeedWhen(() -> {   // done near tick 410; started over it would be 600
            var out = Slots.stack(items(h, base.offset(1, 1, 1), Direction.DOWN), 1);
            h.assertTrue(out.is(ModItems.COAL_COKE.get()) && out.getCount() == 4, "expected 4 coke, got " + out);
            assertFluid(h, "creosote", Slots.fluid(fluids(h, base, Direction.NORTH), 0), ModFluids.CREOSOTE.get(), 4000);
        }));
    }

    // ---- fermenting vat

    /** A lit burner is x2: one 400-tick batch takes 200. It uses 4 potatoes and 250 mB, and leaves what's too little for another. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void vatFermentsTwiceAsFastOverABurner(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(5, 3, 5);
        burner(h, vat.below());
        h.setBlock(vat, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            h.assertTrue(Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 5), false).isEmpty(), "refused potatoes");
            h.assertTrue(Slots.fill(fluids(h, vat, Direction.UP), water(300), false) == 300, "refused water");
        });
        h.runAfterDelay(170, () -> h.assertTrue(Slots.fluid(fluids(h, vat, Direction.UP), 1).isEmpty(), "done too early"));   // due at tick 220
        h.runAfterDelay(280, () -> {
            assertFluid(h, "product", Slots.fluid(fluids(h, vat, Direction.UP), 1), ModFluids.HOOCH.source.get(), 250);
            assertFluid(h, "water left", Slots.fluid(fluids(h, vat, Direction.UP), 0), Fluids.WATER, 50);
            h.assertTrue(items(h, vat, Direction.UP).getAmountAsInt(0) == 1, "potatoes left: " + items(h, vat, Direction.UP).getAmountAsInt(0));
            FermentingVatBlockEntity be = h.getBlockEntity(vat);
            h.assertTrue(be.batchCount() == 0, "still working on " + be.batchCount() + " batches");
            h.succeed();
        });
    }

    /** Breaking one block of a 2x2x2 vat takes its own 2000 mB and no more; the rest works alone, and joins up again with all of it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void vatSplitsAndRejoinsWithItsFluid(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            h.assertTrue(Slots.fill(fluids(h, base, Direction.UP), water(12000), false) == 12000, "vat refused water");   // six blocks full
            h.destroyBlock(base);
        });
        h.runAfterDelay(10, () -> {
            int sum = 0;
            for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
                if (!p.equals(base)) {
                    h.assertTrue(Slots.capacity(fluids(h, p, Direction.UP), 0) == 2000, "block at " + p.toShortString() + " isn't on its own");
                    sum += Slots.fluid(fluids(h, p, Direction.UP), 0).getAmount();
                }
            }
            h.assertTrue(sum == 10000, "seven blocks hold " + sum + " mB, expected 10000");
            h.setBlock(base, ModBlocks.FERMENTING_VAT.get());
        });
        h.runAfterDelay(15, () -> {
            for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
                h.assertTrue(Slots.capacity(fluids(h, p, Direction.UP), 0) == 16000, "vat did not form again");
                assertFluid(h, "vat at " + p.toShortString(), Slots.fluid(fluids(h, p, Direction.UP), 0), Fluids.WATER, 10000);
            }
            h.succeed();
        });
    }

    /** Five high is one too many: every block works alone until the top one goes. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void vatTooTallWorksAsSingleBlocks(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(5, 3, 5);
        for (int y = 0; y < 5; y++) {
            h.setBlock(vat.above(y), ModBlocks.FERMENTING_VAT.get());
        }
        h.runAfterDelay(5, () -> {
            for (int y = 0; y < 5; y++) {
                h.assertTrue(Slots.capacity(fluids(h, vat.above(y), Direction.UP), 0) == 2000, "a vat five high formed");
            }
            h.destroyBlock(vat.above(4));
        });
        h.runAfterDelay(10, () -> {
            h.assertTrue(Slots.capacity(fluids(h, vat, Direction.UP), 0) == 4 * 2000, "four high did not form: "
                    + Slots.capacity(fluids(h, vat, Direction.UP), 0) + " mB of room");
            h.succeed();
        });
    }

    /** A block added on the low side while a batch ferments: the batch still ends as 250 mB of hooch. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void vatGrownMidBatchKeepsTheBatch(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(6, 3, 5);
        h.setBlock(vat.below(), Blocks.CAMPFIRE);
        h.setBlock(vat.west().below(), Blocks.CAMPFIRE);
        h.setBlock(vat, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 4), false);
            Slots.fill(fluids(h, vat, Direction.UP), water(250), false);
        });
        h.runAfterDelay(100, () -> {
            FermentingVatBlockEntity be = h.getBlockEntity(vat);
            h.assertTrue(be.batchCount() == 1 && items(h, vat, Direction.UP).getAmountAsInt(0) == 0, "no batch started");
            h.setBlock(vat.west(), ModBlocks.FERMENTING_VAT.get());
        });
        h.runAfterDelay(110, () -> h.succeedWhen(() -> {   // due at tick 420
            h.assertTrue(Slots.capacity(fluids(h, vat, Direction.UP), 0) == 4000, "2x1x1 vat did not form");
            FermentingVatBlockEntity be = h.getBlockEntity(vat);
            FluidStack out = Slots.fluid(fluids(h, vat, Direction.UP), 1);
            h.assertTrue(out.getFluid() == ModFluids.HOOCH.source.get() && out.getAmount() == 250, "product " + out.getAmount() + " " + out.getFluid()
                    + ", batches running " + be.batchCount());
        }));
    }

    /** Saved and loaded mid-batch: size, both batches, their progress and the leftovers stay; it ends as 500 mB of hooch. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 560)
    public static void vatSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(5, 3, 5), other = vat.east();
        for (BlockPos p : new BlockPos[] {vat, other}) {
            h.setBlock(p.below(), Blocks.CAMPFIRE);
            h.setBlock(p, ModBlocks.FERMENTING_VAT.get());
        }
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 9), false);
            Slots.fill(fluids(h, vat, Direction.UP), water(700), false);
        });
        h.runAfterDelay(200, () -> {
            FermentingVatBlockEntity before = h.getBlockEntity(vat);
            float progress = before.progressFraction();
            h.assertTrue(before.batchCount() == 2 && progress > 0.3F && progress < 0.7F, before.batchCount() + " batches, should be half way: " + progress);
            reload(h, vat, other);
            FermentingVatBlockEntity after = h.getBlockEntity(vat), second = h.getBlockEntity(other);
            h.assertTrue(after != before && second.controllerBE() == after && after.members().size() == 2, "loaded vat fell apart");
            h.assertTrue(after.batchCount() == 2 && after.progressFraction() == progress && after.speed() == 1F, after.batchCount() + " batches, progress "
                    + progress + " -> " + after.progressFraction() + ", speed " + after.speed());
        });
        h.runAfterDelay(220, () -> h.succeedWhen(() -> {   // due at tick 420; started over it would be 600
            assertFluid(h, "product", Slots.fluid(fluids(h, other, Direction.UP), 1), ModFluids.HOOCH.source.get(), 500);
            assertFluid(h, "water left", Slots.fluid(fluids(h, other, Direction.UP), 0), Fluids.WATER, 200);
            h.assertTrue(items(h, other, Direction.UP).getAmountAsInt(0) == 1, "potatoes left: " + items(h, other, Direction.UP).getAmountAsInt(0));
        }));
    }

    // ---- distilling column and taps

    /** A 1 x 1 column of the given height with its boiler at {@code boiler}. */
    private static void column(PlaytestHelper h, BlockPos boiler, int height) {
        for (int y = 0; y < height; y++) {
            h.setBlock(boiler.above(y), ModBlocks.DISTILLING_TANK.get());
        }
    }

    /** What the column's levels hold, boiler first; hooch gives water, then vodka. */
    private static void assertLevels(PlaytestHelper h, BlockPos boiler, int hooch, int water, int vodka) {
        DistillingTankBlockEntity be = h.getBlockEntity(boiler);
        assertFluid(h, "boiler", be.layerFluid(0), ModFluids.HOOCH.source.get(), hooch);
        assertFluid(h, "level 1", be.layerFluid(1), Fluids.WATER, water);
        assertFluid(h, "level 2", be.layerFluid(2), ModFluids.VODKA.source.get(), vodka);
    }

    /** Hooch has two fractions, so two high does nothing with it; a third level starts it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void columnNeedsALevelPerFraction(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        h.setBlock(boiler.below(), Blocks.CAMPFIRE);
        column(h, boiler, 2);
        h.runAfterDelay(5, () -> h.assertTrue(Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(250), false) == 250, "boiler refused hooch"));
        h.runAfterDelay(60, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.speed() == 1F && be.batchCount() == 0, "two high: heat " + be.speed() + ", " + be.batchCount() + " batches");
            assertLevels(h, boiler, 250, 0, 0);
            h.setBlock(boiler.above(2), ModBlocks.DISTILLING_TANK.get());
        });
        h.runAfterDelay(80, () -> h.succeedWhen(() -> assertLevels(h, boiler, 0, 150, 100)));
    }

    /** Crude stays put on a campfire; on a lit burner 300 mB split into exactly 60 / 90 / 75 / 75. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void crudeNeedsABlazeBurner(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        h.setBlock(boiler.below(), Blocks.CAMPFIRE);
        column(h, boiler, 5);
        h.runAfterDelay(5, () -> h.assertTrue(Slots.fill(fluids(h, boiler, Direction.NORTH), new FluidStack(ModFluids.CRUDE_OIL.source.get(), 300), false) == 300,
                "boiler refused crude"));
        h.runAfterDelay(60, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.speed() == 1F && be.batchCount() == 0, "on a campfire: heat " + be.speed() + ", " + be.batchCount() + " batches");
            assertFluid(h, "boiler", be.layerFluid(0), ModFluids.CRUDE_OIL.source.get(), 300);
            burner(h, boiler.below());
        });
        h.runAfterDelay(80, () -> h.succeedWhen(() -> {   // three batches of 50 ticks
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            assertFluid(h, "boiler", be.layerFluid(0), ModFluids.CRUDE_OIL.source.get(), 0);
            assertFluid(h, "level 1", be.layerFluid(1), ModFluids.HEAVY_OIL.source.get(), 60);
            assertFluid(h, "level 2", be.layerFluid(2), ModFluids.DIESEL.source.get(), 90);
            assertFluid(h, "level 3", be.layerFluid(3), ModFluids.KEROSENE.source.get(), 75);
            assertFluid(h, "level 4", be.layerFluid(4), ModFluids.GASOLINE.source.get(), 75);
        }));
    }

    /** The top level broken mid-batch: the batch waits, pours nothing, and comes out whole once the level is back. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void columnShortenedMidBatchLosesNothing(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        h.setBlock(boiler.below(), Blocks.CAMPFIRE);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(250), false));
        h.runAfterDelay(60, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.batchCount() == 1, "no batch started");
            h.destroyBlock(boiler.above(2));
        });
        h.runAfterDelay(280, () -> {   // was due at tick 220
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.size()[1] == 2 && be.batchCount() == 1, be.size()[1] + " high, " + be.batchCount() + " batches waiting");
            assertLevels(h, boiler, 0, 0, 0);
            h.setBlock(boiler.above(2), ModBlocks.DISTILLING_TANK.get());
        });
        h.runAfterDelay(285, () -> h.succeedWhen(() -> assertLevels(h, boiler, 0, 150, 100)));
    }

    /** A second stack put against the low side mid-batch: the batch still comes out as 150 water and 100 vodka. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void columnWidenedMidBatchKeepsTheBatch(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(6, 3, 5);
        h.setBlock(boiler.below(), Blocks.CAMPFIRE);
        h.setBlock(boiler.west().below(), Blocks.CAMPFIRE);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(250), false));
        h.runAfterDelay(60, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.batchCount() == 1, "no batch started");
            column(h, boiler.west(), 3);
        });
        h.runAfterDelay(70, () -> h.succeedWhen(() -> {   // due at tick 220
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.size()[0] == 2, "column did not widen");
            assertLevels(h, boiler, 0, 150, 100);
        }));
    }

    /**
     * Residue waiting in the boiler can still be taken out after the column was widened on its low side. No built-in
     * recipe leaves residue (packs can), so the column is loaded from a save that has some.
     */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void columnWidenedKeepsItsResidue(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(6, 3, 5);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> {
            MachineItems residue = new MachineItems(1, () -> {});
            residue.setStack(0, new ItemStack(ModItems.SLAG.get(), 5));
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, h.getLevel().registryAccess());
            residue.serialize(out);
            CompoundTag tag = saved(h, boiler);
            tag.put("Residue", out.buildResult());
            reload(h, Map.of(boiler, tag));
            var view = items(h, boiler, Direction.NORTH);
            h.assertTrue(view != null && view.getAmountAsInt(0) == 5, "residue was not loaded");
            column(h, boiler.west(), 3);
        });
        h.runAfterDelay(15, () -> {
            for (BlockPos p : new BlockPos[] {boiler, boiler.west()}) {
                var view = items(h, p, Direction.NORTH);
                h.assertTrue(view != null && Slots.stack(view, 0).is(ModItems.SLAG.get()) && view.getAmountAsInt(0) == 5, "residue at " + p.toShortString()
                        + ": " + (view == null ? "no view" : view.getAmountAsInt(0)));
            }
            h.succeed();
        });
    }

    /** Saved and loaded mid-batch: size, heat, progress and every level's fluid stay, and both batches come out whole. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void columnSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        h.setBlock(boiler.below(), Blocks.CAMPFIRE);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(500), false));
        h.runAfterDelay(320, () -> {   // the first batch is out (tick 220), the second is half way
            DistillingTankBlockEntity before = h.getBlockEntity(boiler);
            float progress = before.progressFraction();
            h.assertTrue(before.batchCount() == 1 && progress > 0.3F && progress < 0.7F, before.batchCount() + " batches, should be half way: " + progress);
            assertLevels(h, boiler, 0, 150, 100);
            reload(h, boiler, boiler.above(2));
            DistillingTankBlockEntity after = h.getBlockEntity(boiler), top = h.getBlockEntity(boiler.above(2));
            h.assertTrue(after != before && top.controllerBE() == after && top.layer() == 2 && after.size()[1] == 3, "loaded column fell apart");
            h.assertTrue(after.batchCount() == 1 && after.progressFraction() == progress && after.speed() == 1F, after.batchCount() + " batches, progress "
                    + progress + " -> " + after.progressFraction() + ", speed " + after.speed());
            assertLevels(h, boiler, 0, 150, 100);
        });
        h.runAfterDelay(330, () -> h.succeedWhen(() -> assertLevels(h, boiler, 0, 300, 200)));
    }

    /** Steel tank with 4000 mB of water, a tap on its east side; returns the tap's place. What's behind the tap is up to the test. */
    private static BlockPos tapOnTank(PlaytestHelper h, BlockPos source) {
        h.setBlock(source, ModBlocks.STEEL_TANK.get());
        h.setBlock(source.east(), ModBlocks.TAP.get().defaultBlockState().setValue(TapBlock.FACING, Direction.EAST));
        h.runAfterDelay(5, () -> h.assertTrue(Slots.fill(fluids(h, source, Direction.WEST), water(4000), false) == 4000, "source refused water"));
        return source.east();
    }

    private static int amount(PlaytestHelper h, BlockPos tank) {
        return Slots.fluid(fluids(h, tank, Direction.UP), 0).getAmount();
    }

    /** A click closes the tap and another opens it; a redstone signal holds an open tap shut. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void tapClosesByHandAndRedstone(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(4, 3, 5), tap = tapOnTank(h, source), target = tap.east();
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        int[] held = new int[1];
        h.runAfterDelay(30, () -> {
            held[0] = amount(h, target);
            h.assertTrue(held[0] > 0, "open tap poured nothing");
            h.assertBlockProperty(tap, TapBlock.FLOWING, true);
            h.useBlock(tap);
            h.assertBlockProperty(tap, TapBlock.OPEN, false);
        });
        h.runAfterDelay(70, () -> {
            h.assertTrue(amount(h, target) == held[0], "closed tap poured " + (amount(h, target) - held[0]) + " mB");
            h.assertBlockProperty(tap, TapBlock.FLOWING, false);
            h.setBlock(tap.above(), Blocks.REDSTONE_BLOCK);
            h.useBlock(tap);
            h.assertBlockProperty(tap, TapBlock.OPEN, true);
        });
        h.runAfterDelay(110, () -> {
            h.assertTrue(amount(h, target) == held[0], "powered tap poured " + (amount(h, target) - held[0]) + " mB");
            h.setBlock(tap.above(), Blocks.AIR);
        });
        h.runAfterDelay(115, () -> h.succeedWhen(() -> {
            h.assertTrue(amount(h, target) > held[0], "tap stayed shut after the signal went");
            h.assertTrue(amount(h, source) + amount(h, target) == 4000, "source " + amount(h, source) + " + target " + amount(h, target) + " mB, not 4000");
        }));
    }

    /** Two tanks at the tap's height share what it pours evenly, and nothing is lost on the way. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void tapSharesBetweenTwoTanks(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(4, 3, 6), tap = tapOnTank(h, source), junction = tap.east();
        h.setBlock(junction.north(), ModBlocks.STEEL_TANK.get());
        h.setBlock(junction.south(), ModBlocks.STEEL_TANK.get());
        h.setBlock(junction, steelPipe(Direction.WEST, Direction.NORTH, Direction.SOUTH));
        h.runAfterDelay(60, () -> h.succeedWhen(() -> {
            int a = amount(h, junction.north()), b = amount(h, junction.south()), left = amount(h, source);
            h.assertTrue(a == b && a >= 100, "north got " + a + " mB, south " + b);
            h.assertTrue(a + b + left == 4000, "source " + left + " + " + a + " + " + b + " mB, not 4000");
        }));
    }

    /** A tap on the boiler pours nothing: undistilled hooch can't be drained. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void tapLeavesTheBoilerAlone(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(4, 3, 5), tap = boiler.east(), target = tap.east();
        column(h, boiler, 3);
        h.setBlock(tap, ModBlocks.TAP.get().defaultBlockState().setValue(TapBlock.FACING, Direction.EAST));
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        h.runAfterDelay(5, () -> h.assertTrue(Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(1000), false) == 1000, "boiler refused hooch"));
        h.runAfterDelay(60, () -> {
            h.assertTrue(amount(h, target) == 0, "the tap drained " + amount(h, target) + " mB from the boiler");
            assertLevels(h, boiler, 1000, 0, 0);
            h.succeed();
        });
    }

    /** With its tank broken the tap has nowhere to pour, so the source keeps every drop from then on. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void tapStopsWhenItsTankIsBroken(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(4, 3, 5), tap = tapOnTank(h, source), target = tap.east();
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        int[] held = new int[1];
        h.runAfterDelay(20, () -> {
            h.assertTrue(amount(h, target) > 0, "open tap poured nothing");
            h.destroyBlock(target);
            held[0] = amount(h, source);
        });
        h.runAfterDelay(100, () -> {
            h.assertTrue(amount(h, source) == held[0], "the tap poured " + (held[0] - amount(h, source)) + " mB into a tank that's gone");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------------ changes of shape (W8)

    /** Fuel in each brick, and the check that no brick has two more than another. */
    private static java.util.List<Integer> fuelPerBrick(PlaytestHelper h, BlastFurnaceBlockEntity be, int total) {
        var fuel = be.parts().stream().map(p -> p.ownItems().getStack(FUEL).getCount()).toList();
        h.assertTrue(fuel.stream().mapToInt(i -> i).sum() == total, "fuel per brick " + fuel + ", expected " + total + " in all");
        h.assertTrue(java.util.Collections.max(fuel) - java.util.Collections.min(fuel) <= 1, "fuel isn't even: " + fuel);
        return fuel;
    }

    /** A stack put in at once is shared out: 8 per brick, so a 2x2x2 oven cokes 32 at a time and a furnace smelts in every brick. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void stacksAreSharedOutOverTheBricks(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(3, 3, 3), furnace = new BlockPos(7, 3, 7);
        cube(h, oven, ModBlocks.COKE_OVEN_BRICKS.get());
        cube(h, furnace, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity o = h.getBlockEntity(oven);
            BlastFurnaceBlockEntity f = h.getBlockEntity(furnace);
            h.assertTrue(o.parts().size() == 8 && f.parts().size() == 8, "2x2x2 machines did not form");
            h.assertTrue(Slots.insert(items(h, oven, Direction.UP), 0, new ItemStack(Items.COAL, 64), false).isEmpty(), "refused coal");
            h.assertTrue(Slots.insert(items(h, furnace, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 64), false).isEmpty(), "refused iron");
            var coal = o.parts().stream().map(p -> p.ownItems().getStack(0).getCount()).toList();
            var iron = f.parts().stream().map(p -> p.ownItems().getStack(IRON).getCount()).toList();
            h.assertTrue(coal.stream().allMatch(n -> n == 8), "coal per brick " + coal);
            h.assertTrue(iron.stream().allMatch(n -> n == 8), "iron per brick " + iron);
            for (BlockPos p : BlockPos.betweenClosed(oven.below(), oven.offset(1, -1, 1))) {
                burner(h, p.immutable());
            }
        });
        h.runAfterDelay(60, () -> {
            CokeOvenBlockEntity o = h.getBlockEntity(oven);
            h.assertTrue(o.slotUse()[0] == 32, o.slotUse()[0] + " of 32 coal coking");
            h.succeed();
        });
    }

    /** 16 coke in a 2x2x2 furnace are 2 per brick; 3 more go one each; an aborted insert changes nothing; smelting keeps it even. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void blastFurnaceSplitsFuelEvenly(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 8, "2x2x2 furnace did not form: " + be.parts().size() + " bricks");
            var view = items(h, base, Direction.UP);
            Slots.insert(view, FUEL, new ItemStack(ModItems.COAL_COKE.get(), 16), false);
            h.assertTrue(fuelPerBrick(h, be, 16).stream().allMatch(n -> n == 2), "16 coke: " + fuelPerBrick(h, be, 16));
            try (Transaction tx = Transaction.openRoot()) {
                h.assertTrue(view.insert(FUEL, ItemResource.of(ModItems.COAL_COKE.get()), 11, tx) == 11, "refused 11 coke");
                fuelPerBrick(h, be, 27);
            }
            h.assertTrue(fuelPerBrick(h, be, 16).stream().allMatch(n -> n == 2), "an aborted insert changed " + fuelPerBrick(h, be, 16));
            Slots.insert(view, FUEL, new ItemStack(ModItems.COAL_COKE.get(), 2), false);
            Slots.insert(view, FUEL, new ItemStack(ModItems.COAL_COKE.get()), false);   // like a hopper
            h.assertTrue(fuelPerBrick(h, be, 19).stream().filter(n -> n == 3).count() == 3, "19 coke: " + fuelPerBrick(h, be, 19));
            for (int i = 0; i < 8; i++) {
                Slots.insert(view, IRON, new ItemStack(Items.IRON_INGOT), false);
            }
            for (BlockPos p : BlockPos.betweenClosed(base.below(), base.offset(1, -1, 1))) {
                burner(h, p.immutable());
            }
        });
        h.runAfterDelay(60, () -> {   // all eight smelting: eight iron units are exactly four coke
            BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.slotUse()[0] == 8, be.slotUse()[0] + " of 8 iron smelting");
            fuelPerBrick(h, be, 15);
        });
        h.runAfterDelay(70, () -> h.succeedWhen(() -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            int made = items(h, base, Direction.DOWN).getAmountAsInt(METAL);
            h.assertTrue(made == 8, "made " + made + " of 8 cast iron");
            fuelPerBrick(h, be, 15);
        }));
    }

    /** One coke for three bricks with an iron each smelts two; two coal (half an iron each) smelt the third. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void blastFurnaceUsesFewerFuelThanBricks(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below());
        for (int y = 0; y < 3; y++) {
            h.setBlock(p.above(y), ModBlocks.BLAST_FURNACE_BRICKS.get());
        }
        h.runAfterDelay(5, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.parts().size() == 3, "1x1x3 furnace did not form: " + be.parts().size() + " bricks");
            for (int i = 0; i < 3; i++) {
                Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT), false);
            }
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get()), false);
        });
        h.runAfterDelay(300, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            var view = items(h, p, Direction.UP);
            h.assertTrue(view.getAmountAsInt(METAL) == 2 && view.getAmountAsInt(IRON) == 1 && view.getAmountAsInt(FUEL) == 0, "one coke made "
                    + view.getAmountAsInt(METAL) + ", left " + view.getAmountAsInt(IRON) + " iron, " + view.getAmountAsInt(FUEL) + " coke");
            h.assertTrue(be.automationBlocker(java.util.List.of()) != null, "doesn't say that it needs fuel");
            Slots.insert(view, FUEL, new ItemStack(Items.COAL), false);
        });
        h.runAfterDelay(310, () -> {
            var view = items(h, p, Direction.UP);
            h.assertTrue(view.getAmountAsInt(FUEL) == 1 && view.getAmountAsInt(IRON) == 1, "burnt a coal that can't smelt an iron alone");
            Slots.insert(view, FUEL, new ItemStack(Items.COAL), false);
        });
        h.runAfterDelay(320, () -> h.succeedWhen(() -> {
            var view = items(h, p, Direction.UP);
            h.assertTrue(view.getAmountAsInt(METAL) == 3 && view.getAmountAsInt(FUEL) == 0, "made " + view.getAmountAsInt(METAL) + " of 3, "
                    + view.getAmountAsInt(FUEL) + " coal left");
        }));
    }

    /** Superheated, one coke smelts three iron and is used up exactly; on a lit burner it smelts two (test above). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void superheatedBlastFurnaceSavesFuel(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below(), com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.SEETHING);
        for (int y = 0; y < 2; y++) {
            h.setBlock(p.above(y), ModBlocks.BLAST_FURNACE_BRICKS.get());
        }
        // after its first look at the heat, so no iron starts at the ordinary price
        h.runAfterDelay(30, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.parts().size() == 2, "1x1x2 furnace did not form: " + be.parts().size() + " bricks");
            h.assertTrue(Math.abs(be.fuelSaving() - 1 / 3F) < 0.001F, "saves " + be.fuelSaving() + ", expected a third");
            Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get()), false);
            for (int i = 0; i < 4; i++) {
                Slots.insert(items(h, p, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT), false);
            }
        });
        h.runAfterDelay(350, () -> {
            var view = items(h, p, Direction.UP);
            h.assertTrue(view.getAmountAsInt(METAL) == 3 && view.getAmountAsInt(IRON) == 1 && view.getAmountAsInt(FUEL) == 0, "one coke made "
                    + view.getAmountAsInt(METAL) + " of 3, left " + view.getAmountAsInt(IRON) + " iron, " + view.getAmountAsInt(FUEL) + " coke");
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.automationBlocker(java.util.List.of()) != null, "doesn't say that it needs fuel for the fourth");
            h.succeed();
        });
    }

    /** The saving follows the average heat: half the burners superheated saves a sixth, all just lit saves nothing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void blastFurnaceFuelSavingFollowsItsHeat(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        for (BlockPos b : BlockPos.betweenClosed(p, p.offset(1, 1, 1))) {
            h.setBlock(b.immutable(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        }
        for (int x = 0; x < 2; x++) {
            for (int z = 0; z < 2; z++) {
                burner(h, p.offset(x, -1, z));
            }
        }
        h.runAfterDelay(50, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.parts().size() == 8, "2x2x2 furnace did not form: " + be.parts().size() + " bricks");
            h.assertTrue(be.speed() > 0 && be.fuelSaving() == 0, "lit burners: speed " + be.speed() + ", saves " + be.fuelSaving());
            for (int z = 0; z < 2; z++) {
                burner(h, p.offset(0, -1, z), com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.SEETHING);
            }
        });
        h.runAfterDelay(100, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(Math.abs(be.fuelSaving() - 1 / 6F) < 0.001F, "half superheated saves " + be.fuelSaving() + ", expected a sixth");
            h.succeed();
        });
    }

    /** Bricks added to a brick with 11 coke get their share of it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void blastFurnaceLevelsFuelWhenItGrows(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        h.setBlock(p.above(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, p.above(), Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 11), false);
            h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
            h.setBlock(p.above(2), ModBlocks.BLAST_FURNACE_BRICKS.get());
        });
        h.runAfterDelay(40, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(p);
            h.assertTrue(be.parts().size() == 3, "1x1x3 furnace did not form: " + be.parts().size() + " bricks");
            fuelPerBrick(h, be, 11);
            h.succeed();
        });
    }

    /** Laid on its side by a contraption an oven's bricks come back loose, the old controller with all the creosote. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void movedCokeOvenKeepsItsCreosote(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 6000), false) == 6000, "oven refused creosote");
            Map<BlockPos, CompoundTag> tags = new LinkedHashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
                CompoundTag tag = saved(h, p.immutable());   // what Create's Contraption does to it
                tag.remove("Controller");
                tag.store("LastKnownPos", BlockPos.CODEC, BlockPos.ZERO.below(Integer.MAX_VALUE - 1));
                tags.put(p.immutable(), tag);
            }
            reload(h, tags);
        });
        h.runAfterDelay(40, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base.offset(1, 1, 1));
            h.assertTrue(be.parts().size() == 8 && creosote(h, base) == 6000 && be.creosoteTank().getCapacity() == 8000, be.parts().size() + " bricks, "
                    + creosote(h, base) + " of 6000 mB, room for " + be.creosoteTank().getCapacity());
            h.succeed();
        });
    }

    /** The same as the full coke oven: a full 2x2x2 steel tank loses the broken block's share and nothing more. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void fullSteelTankKeepsFluidWhenBroken(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 3, 4);
        cube(h, base, ModBlocks.STEEL_TANK.get());
        int[] each = new int[1];
        java.util.function.IntSupplier held = () -> {
            var tanks = java.util.Collections.<Object>newSetFromMap(new java.util.IdentityHashMap<>());
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 1, 1))) {
                com.kragnoth.creativeengineering.content.storage.SteelTankBlockEntity t = h.getBlockEntity(p.immutable());
                if (t != null && tanks.add(t.getControllerBE())) {
                    n += t.getControllerBE().getTankInventory().getFluidAmount();
                }
            }
            return n;
        };
        h.runAfterDelay(5, () -> {
            var view = fluids(h, base, Direction.UP);
            each[0] = Slots.capacity(view, 0) / 8;
            h.assertTrue(Slots.fill(view, water(each[0] * 8), false) == each[0] * 8, "tank refused water");
            h.destroyBlock(base);
            h.assertTrue(held.getAsInt() == each[0] * 7, "controller broken: " + held.getAsInt() + " mB, expected " + each[0] * 7);
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(held.getAsInt() == each[0] * 7, "re-formed without it: " + held.getAsInt() + " mB, expected " + each[0] * 7);
            h.succeed();
        });
    }

    /** Two vats with a batch each joined by a block between them: both batches come out, once each. */
    private static void joinVats(PlaytestHelper h, Item second, Fluid secondProduct) {
        open(h);
        BlockPos a = new BlockPos(4, 3, 5), mid = a.east(), b = a.east(2);
        for (BlockPos p : new BlockPos[] {a, mid, b}) {
            h.setBlock(p.below(), Blocks.CAMPFIRE);
        }
        h.setBlock(a, ModBlocks.FERMENTING_VAT.get());
        h.setBlock(b, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, a, Direction.UP), 0, new ItemStack(Items.POTATO, 4), false);
            Slots.insert(items(h, b, Direction.UP), 0, new ItemStack(second, 4), false);
            Slots.fill(fluids(h, a, Direction.UP), water(250), false);
            Slots.fill(fluids(h, b, Direction.UP), water(250), false);
        });
        h.runAfterDelay(100, () -> {
            for (BlockPos p : new BlockPos[] {a, b}) {
                h.assertTrue(((FermentingVatBlockEntity) h.getBlockEntity(p)).batchCount() == 1, "no batch started at " + p.toShortString());
            }
            h.setBlock(mid, ModBlocks.FERMENTING_VAT.get());
        });
        java.util.function.ToIntFunction<Fluid> made = f -> {
            int n = 0;
            for (BlockPos p : new BlockPos[] {a, mid, b}) {
                CompoundTag product = saved(h, p).getCompoundOrEmpty("Product").getCompoundOrEmpty("Fluid");
                if (product.getStringOr("id", "").equals(net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(f).toString())) {
                    n += product.getIntOr("amount", 0);
                }
            }
            return n;
        };
        Fluid first = ModFluids.HOOCH.source.get();
        h.runAfterDelay(110, () -> h.assertTrue(Slots.capacity(fluids(h, mid, Direction.UP), 0) == 6000, "3x1x1 vat did not form"));
        h.runAfterDelay(780, () -> {   // together due near tick 405, one after the other near 710
            int x = made.applyAsInt(first), y = made.applyAsInt(secondProduct);
            FermentingVatBlockEntity be = h.getBlockEntity(mid);
            h.assertTrue(first == secondProduct ? x == 500 : x == 250 && y == 250, "made " + x + " of the first and " + y + " of the second");
            h.assertTrue(be.batchCount() == 0, be.batchCount() + " batches still running");
            h.succeed();
        });
    }

    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void vatsJoinedMidBatchKeepBothBatches(PlaytestHelper h) {
        joinVats(h, Items.POTATO, ModFluids.HOOCH.source.get());
    }

    /** Different recipes can't run at once: the second batch waits its turn. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void vatsWithDifferentRecipesFinishBoth(PlaytestHelper h) {
        joinVats(h, Items.APPLE, ModFluids.CIDER.source.get());
    }

    /** The controller of a two-block vat broken mid-batch: the other block finishes both batches, also after a reload. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void vatFinishesTheBatchWithoutItsController(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(5, 3, 5), other = vat.east();
        for (BlockPos p : new BlockPos[] {vat, other}) {
            h.setBlock(p.below(), Blocks.CAMPFIRE);
            h.setBlock(p, ModBlocks.FERMENTING_VAT.get());
        }
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 8), false);
            Slots.fill(fluids(h, vat, Direction.UP), water(500), false);
        });
        h.runAfterDelay(100, () -> {
            h.assertTrue(((FermentingVatBlockEntity) h.getBlockEntity(vat)).batchCount() == 2, "no two batches started");
            h.destroyBlock(vat);
        });
        h.runAfterDelay(110, () -> {
            h.assertTrue(((FermentingVatBlockEntity) h.getBlockEntity(other)).batchCount() == 2, "the batches went with the controller");
            reload(h, other, other);
        });
        h.runAfterDelay(120, () -> h.succeedWhen(() ->
                assertFluid(h, "product", Slots.fluid(fluids(h, other, Direction.UP), 1), ModFluids.HOOCH.source.get(), 500)));
    }

    /** A new boiler put under a running column: it takes the batch over, and the levels count from the new bottom. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void columnGrownDownwardsKeepsTheBatch(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 4, 5), low = boiler.below();
        h.setBlock(low, Blocks.CAMPFIRE);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(250), false));
        h.runAfterDelay(60, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(boiler);
            h.assertTrue(be.batchCount() == 1, "no batch started");
            h.setBlock(low.below(), Blocks.CAMPFIRE);
            h.setBlock(low, ModBlocks.DISTILLING_TANK.get());
        });
        h.runAfterDelay(70, () -> h.succeedWhen(() -> {
            DistillingTankBlockEntity be = h.getBlockEntity(low);
            h.assertTrue(be.size()[1] == 4, "column did not grow: " + be.size()[1] + " high");
            assertLevels(h, low, 0, 150, 100);
        }));
    }

    /** A crankcase added at the output end of a running engine: it runs on from there, with no new start. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void engineGrownAtTheOutputKeepsRunning(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 5);
        BlockState crankcase = ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST);
        h.setBlock(cc, crankcase);
        h.setBlock(cc.above().south(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.SOUTH));
        h.setBlock(cc.north(), block("create:fluid_tank"));
        h.setBlock(cc.east(2), block("create:shaft").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        h.runAfterDelay(2, () -> {
            Slots.fill(fluids(h, cc.north(), Direction.SOUTH), new FluidStack(ModFluids.CREOSOTE.get(), 4000), false);
            motor(h, cc.west(), Direction.EAST);
        });
        h.runAfterDelay(80, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(cc);
            h.assertTrue(e.isRunning(), "engine did not start");
            h.setBlock(cc.west(), Blocks.AIR);   // no starter: only the engine itself can keep it going
        });
        h.runAfterDelay(100, () -> h.setBlock(cc.east(), crankcase));
        h.runAfterDelay(200, () -> {   // past Create's own check of who turns what
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity old = h.getBlockEntity(cc), now = h.getBlockEntity(cc.east());
            h.assertTrue(now.isController() && now.isRunning() && now.cylinderCount() == 1, "new output end: running " + now.isRunning() + ", "
                    + now.cylinderCount() + " cylinders");
            h.assertTrue(!old.isRunning(), "the old output end still counts as running");
            com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft = h.getBlockEntity(cc.east(2));
            h.assertTrue(Math.abs(shaft.getSpeed()) == 64 && now.calculateAddedStressCapacity() > 0, "output shaft turns at " + shaft.getSpeed());
            h.succeed();
        });
    }

    /** A crankcase stops drawing from a tank the moment it's broken, like the tap. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void crankcaseStopsWhenItsTankIsBroken(PlaytestHelper h) {
        open(h);
        BlockPos cc = new BlockPos(5, 3, 5);
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
        h.setBlock(cc.north(), ModBlocks.STEEL_TANK.get());
        int[] held = new int[1];
        h.runAfterDelay(2, () -> Slots.fill(fluids(h, cc.north(), Direction.SOUTH), new FluidStack(ModFluids.CREOSOTE.get(), 4000), false));
        h.runAfterDelay(20, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(cc);
            h.destroyBlock(cc.north());
            held[0] = e.reservoirFluid().getAmount();
            h.assertTrue(held[0] > 0 && held[0] < 1000, "reservoir holds " + held[0] + " mB");
        });
        h.runAfterDelay(70, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(cc);
            h.assertTrue(e.reservoirFluid().getAmount() == held[0], "drew " + (e.reservoirFluid().getAmount() - held[0]) + " mB from a tank that's gone");
            h.succeed();
        });
    }

    /** And a wellhead stops pushing into it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void wellheadStopsWhenItsTankIsBroken(PlaytestHelper h) {
        open(h);
        BlockPos well = new BlockPos(5, 3, 5), target = well.east();
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        int[] held = new int[1];
        h.runAfterDelay(5, () -> wellhead(h, well).tank().fill(water(8000), false));
        h.runAfterDelay(25, () -> {
            h.assertTrue(amount(h, target) > 0, "wellhead pushed nothing");
            h.destroyBlock(target);
            held[0] = wellhead(h, well).tank().getFluidAmount();
            h.assertTrue(held[0] > 0, "wellhead is empty already");
        });
        h.runAfterDelay(80, () -> {
            int now = wellhead(h, well).tank().getFluidAmount();
            h.assertTrue(now == held[0], "pushed " + (held[0] - now) + " mB into a tank that's gone");
            h.succeed();
        });
    }

    // ---- press dies

    private static final BlockPos DEPOT = new BlockPos(5, 3, 5), PRESS = DEPOT.above(2);

    /** A Mechanical Press over a depot; a motor at PRESS.north() facing south turns it at 16 RPM (a stroke is 120 ticks). */
    private static void press(PlaytestHelper h) {
        h.setBlock(DEPOT, create("depot"));
        h.setBlock(PRESS, create("mechanical_press").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
    }

    /** A right-click on the press as the game sends it to mods: the event the dies listen to. */
    private static void clickPress(PlaytestHelper h, Player player, ItemStack held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockPos at = h.absolutePos(PRESS);
        var event = net.neoforged.neoforge.common.CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, at,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.SOUTH, at, false));
        h.assertTrue(event.isCanceled() && event.getCancellationResult().consumesAction(), "the press ignored a click with " + held);
    }

    private static int onDepot(PlaytestHelper h, Item item) {
        var view = items(h, DEPOT, Direction.UP);
        int n = 0;
        for (int i = 0; i < view.size(); i++) {
            n += view.getResource(i).is(item) ? view.getAmountAsInt(i) : 0;
        }
        return n;
    }

    private static ItemStack fittedDie(PlaytestHelper h) {
        com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity press = h.getBlockEntity(PRESS);
        return press.getBehaviour(DieBehaviour.TYPE).getDie();
    }

    /** Under a Gear Die steel ingots stay ingots (no sheets either); under a Rod Die three of them become six rods. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1000)
    public static void rodDiePressesSteelRods(PlaytestHelper h) {
        open(h);
        press(h);
        motor(h, PRESS.north(), Direction.SOUTH);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.runAfterDelay(5, () -> {
            clickPress(h, player, new ItemStack(ModItems.GEAR_DIE.get()));
            h.assertTrue(Slots.insert(items(h, DEPOT, Direction.UP), 0, new ItemStack(ModItems.STEEL_INGOT.get(), 3), false).isEmpty(), "depot refused steel");
        });
        h.runAfterDelay(180, () -> {   // more than a whole stroke
            h.assertTrue(onDepot(h, ModItems.STEEL_INGOT.get()) == 3, "a Gear Die pressed ingots: " + onDepot(h, ModItems.STEEL_INGOT.get()) + " left");
            clickPress(h, player, new ItemStack(ModItems.ROD_DIE.get()));
        });
        h.runAfterDelay(200, () -> h.succeedWhen(() -> {   // three strokes
            int rods = onDepot(h, ModItems.STEEL_ROD.get()), ingots = onDepot(h, ModItems.STEEL_INGOT.get()), sheets = onDepot(h, ModItems.STEEL_SHEET.get());
            h.assertTrue(rods == 6 && ingots == 0 && sheets == 0, rods + " rods, " + ingots + " ingots, " + sheets + " sheets on the depot");
        }));
    }

    /** Fitting uses one die, a second die hands the first back, sneaking takes it out, and a broken press drops its die once. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void pressDieSwapsAndComesOut(PlaytestHelper h) {
        open(h);
        press(h);
        motor(h, PRESS.north(), Direction.SOUTH);
        Item rod = ModItems.ROD_DIE.get(), gear = ModItems.GEAR_DIE.get();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.runAfterDelay(5, () -> {
            clickPress(h, player, new ItemStack(rod, 2));
            h.assertTrue(player.getMainHandItem().getCount() == 1 && fittedDie(h).is(rod) && fittedDie(h).getCount() == 1, "fitted " + fittedDie(h)
                    + ", hand " + player.getMainHandItem());
            player.getInventory().clearContent();
            clickPress(h, player, new ItemStack(gear));
            h.assertTrue(fittedDie(h).is(gear) && player.getInventory().countItem(rod) == 1 && player.getInventory().countItem(gear) == 0,
                    "swap: fitted " + fittedDie(h) + ", back " + player.getInventory().countItem(rod) + " rod and "
                            + player.getInventory().countItem(gear) + " gear dies");
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            clickPress(h, player, ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            h.assertTrue(fittedDie(h).isEmpty() && player.getInventory().countItem(gear) == 1, "removal: fitted " + fittedDie(h) + ", back "
                    + player.getInventory().countItem(gear));
            Slots.insert(items(h, DEPOT, Direction.UP), 0, new ItemStack(ModItems.STEEL_INGOT.get()), false);
        });
        h.runAfterDelay(200, () -> {   // without a die it is Create's press again
            h.assertTrue(onDepot(h, ModItems.STEEL_SHEET.get()) == 1, "no die, but the depot holds " + onDepot(h, ModItems.STEEL_SHEET.get()) + " sheets, "
                    + onDepot(h, ModItems.STEEL_INGOT.get()) + " ingots");
            clickPress(h, player, new ItemStack(rod));
            h.destroyBlock(PRESS);
            int dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds(),
                    e -> e.isAlive() && e.getItem().is(rod)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == 1, "broken press dropped " + dropped + " rod dies");
            h.succeed();
        });
    }

    /** The fitted die is saved with the press and still decides what it makes. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void pressDieSurvivesReload(PlaytestHelper h) {
        open(h);
        press(h);
        h.runAfterDelay(5, () -> {
            clickPress(h, h.makeMockPlayer(GameType.SURVIVAL), new ItemStack(ModItems.GEAR_DIE.get()));
            BlockEntity before = h.getBlockEntity(PRESS);
            reload(h, PRESS, PRESS);
            h.assertTrue(h.getBlockEntity(PRESS) != before && fittedDie(h).is(ModItems.GEAR_DIE.get()), "loaded press has " + fittedDie(h));
            motor(h, PRESS.north(), Direction.SOUTH);
            Slots.insert(items(h, DEPOT, Direction.UP), 0, new ItemStack(ModItems.STEEL_SHEET.get(), 2), false);
        });
        h.runAfterDelay(20, () -> h.succeedWhen(() -> h.assertTrue(onDepot(h, ModItems.STEEL_GEAR.get()) == 2 && onDepot(h, ModItems.STEEL_SHEET.get()) == 0,
                onDepot(h, ModItems.STEEL_GEAR.get()) + " gears, " + onDepot(h, ModItems.STEEL_SHEET.get()) + " sheets on the depot")));
    }

    // ------------------------------------------------------------------------------------------------ Create around the machines (W10)

    /** All of an item lying on the ground in the test. */
    private static int ground(PlaytestHelper h, Item item) {
        return h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, h.getBounds(), e -> e.isAlive() && e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** All of an item in the slots a block shows to automation. */
    private static int inside(PlaytestHelper h, BlockPos pos, Item item) {
        var view = items(h, pos, Direction.UP);
        int n = 0;
        for (int i = 0; i < view.size(); i++) {
            n += view.getResource(i).is(item) ? view.getAmountAsInt(i) : 0;
        }
        return n;
    }

    private static void drop(PlaytestHelper h, ItemStack stack, Vec3 at) {
        h.spawnItem(stack.getItem(), at).setItem(stack);
    }

    /** Sets a motor's speed at that tick, once Create knows it. Call it from the test itself, not from a delayed step. */
    private static void rpm(PlaytestHelper h, BlockPos motor, int tick, int rpm) {
        h.runAfterDelay(tick, () -> ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) h.getBlockEntity(motor)).generatedSpeed.setValue(rpm));
    }

    private static BlockState funnel(Direction facing, boolean extracting) {
        return create("andesite_funnel").setValue(BlockStateProperties.FACING, facing)
                .setValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.EXTRACTING, extracting);
    }

    /** Three blocks of a machine on top of each other, a funnel that takes items in on top and one that pulls them out at the upper side. */
    private static void funnelTower(PlaytestHelper h, BlockPos base, net.minecraft.world.level.block.Block machine) {
        for (int y = 0; y < 3; y++) {
            h.setBlock(base.above(y), machine);
        }
        h.setBlock(base.above(3), funnel(Direction.UP, false));
        h.setBlock(base.above(2).east(), funnel(Direction.EAST, true));   // two up, so what it drops falls clear of it
    }

    private static Vec3 overFunnel(BlockPos base) {
        return Vec3.atBottomCenterOf(base.above(4));
    }

    private static final com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel SEETHING =
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.SEETHING;

    /** Coal dropped on a funnel is coked, a second funnel hands out the coke and never the coal. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void cokeOvenWorksThroughFunnels(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5);
        burner(h, base.below(), SEETHING);
        funnelTower(h, base, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(10, () -> drop(h, new ItemStack(Items.COAL, 4), overFunnel(base)));
        h.runAfterDelay(60, () -> h.assertTrue(ground(h, Items.COAL) == 0 && ground(h, ModItems.COAL_COKE.get()) == 0,
                ground(h, Items.COAL) + " coal and " + ground(h, ModItems.COAL_COKE.get()) + " coke outside while it cokes"));
        h.runAfterDelay(61, () -> h.succeedWhen(() -> {
            h.assertTrue(ground(h, ModItems.COAL_COKE.get()) == 4, ground(h, ModItems.COAL_COKE.get()) + " of 4 coke came out");
            h.assertTrue(ground(h, Items.COAL) == 0 && inside(h, base, Items.COAL) == 0, "coal left over");
            assertFluid(h, "creosote", Slots.fluid(fluids(h, base, Direction.NORTH), 0), ModFluids.CREOSOTE.get(), 1000);
        }));
    }

    /** One funnel feeds iron and fuel, one takes metal and slag, and neither iron nor fuel comes back out. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void blastFurnaceWorksThroughFunnels(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5);
        burner(h, base.below());
        funnelTower(h, base, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.runAfterDelay(10, () -> {
            ((BlastFurnaceBlockEntity) h.getBlockEntity(base)).ownItems().setStack(SLAG, new ItemStack(ModItems.SLAG.get(), 2));   // iron leaves none
            drop(h, new ItemStack(Items.IRON_INGOT, 4), overFunnel(base));
        });
        h.runAfterDelay(60, () -> {   // no fuel yet: all of it waits inside
            h.assertTrue(inside(h, base, Items.IRON_INGOT) == 4, inside(h, base, Items.IRON_INGOT) + " of 4 iron inside");
            drop(h, new ItemStack(ModItems.COAL_COKE.get(), 2), overFunnel(base));
        });
        h.runAfterDelay(100, () -> h.succeedWhen(() -> {
            h.assertTrue(ground(h, ModItems.CAST_IRON_INGOT.get()) == 4 && ground(h, ModItems.SLAG.get()) == 2,
                    "out came " + ground(h, ModItems.CAST_IRON_INGOT.get()) + " cast iron and " + ground(h, ModItems.SLAG.get()) + " slag");
            h.assertTrue(ground(h, Items.IRON_INGOT) == 0 && ground(h, ModItems.COAL_COKE.get()) == 0, "the funnel took iron or fuel out");
        }));
    }

    /** Ingredients go into a vat through a funnel, and one that pulls can't have them back. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void vatFunnelsOnlyPutIn(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5);
        funnelTower(h, base, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(10, () -> drop(h, new ItemStack(Items.POTATO, 4), overFunnel(base)));
        h.runAfterDelay(100, () -> {
            h.assertTrue(inside(h, base, Items.POTATO) == 4 && ground(h, Items.POTATO) == 0, inside(h, base, Items.POTATO) + " potatoes inside, "
                    + ground(h, Items.POTATO) + " outside, expected 4 and 0");
            h.succeed();
        });
    }

    // ---- belts

    /** A Create belt between two places in a row, turning so that it carries towards {@code to}; its motor is beside {@code from}. */
    private static void belt(PlaytestHelper h, BlockPos from, BlockPos to, Direction towards) {
        Direction side = towards.getClockWise();
        BlockState shaft = create("shaft").setValue(BlockStateProperties.AXIS, side.getAxis());
        h.setBlock(from, shaft);
        h.setBlock(to, shaft);
        com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem.createBelts(h.getLevel(), h.absolutePos(from), h.absolutePos(to));
        motor(h, from.relative(side), side.getOpposite());
        rpm(h, from.relative(side), 2, 64);
        h.runAfterDelay(6, () -> {
            com.simibubi.create.content.kinetics.belt.BeltBlockEntity b = h.getBlockEntity(from);
            h.assertTrue(b != null && b.getSpeed() != 0, "the belt doesn't turn");
            if (b.getMovementFacing() != towards) {
                ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) h.getBlockEntity(from.relative(side))).generatedSpeed.setValue(-64);
            }
        });
    }

    private static int onBelt(PlaytestHelper h, BlockPos belt, Item item) {
        com.simibubi.create.content.kinetics.belt.BeltBlockEntity b = h.getBlockEntity(belt);
        return b.getControllerBE().getInventory().getTransportedItems().stream().filter(t -> t.stack.is(item)).mapToInt(t -> t.stack.getCount()).sum();
    }

    private static void putOnBelt(PlaytestHelper h, BlockPos belt, ItemStack stack) {
        h.assertTrue(Slots.insert(items(h, belt, Direction.UP), 0, stack, false).isEmpty(), "the belt refused " + stack);
    }

    /** A belt that runs into a full oven keeps the rest of its coal: nothing is dropped or lost, and it goes in once there's room. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void beltWaitsAtAFullCokeOven(PlaytestHelper h) {
        open(h);
        BlockPos from = new BlockPos(3, 3, 5), oven = from.east(3);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());   // cold: its 64 stay in the slot
        belt(h, from, from.east(2), Direction.EAST);
        h.runAfterDelay(15, () -> putOnBelt(h, from, new ItemStack(Items.COAL, 64)));
        h.runAfterDelay(80, () -> putOnBelt(h, from, new ItemStack(Items.COAL, 10)));
        h.runAfterDelay(180, () -> {
            h.assertTrue(inside(h, oven, Items.COAL) == 64 && onBelt(h, from, Items.COAL) == 10 && ground(h, Items.COAL) == 0, inside(h, oven, Items.COAL)
                    + " coal in the oven, " + onBelt(h, from, Items.COAL) + " on the belt, " + ground(h, Items.COAL) + " on the ground, expected 64, 10 and 0");
            ((CokeOvenBlockEntity) h.getBlockEntity(oven)).ownItems().takeStack(0, 20);
        });
        h.runAfterDelay(185, () -> h.succeedWhen(() -> h.assertTrue(inside(h, oven, Items.COAL) == 54 && onBelt(h, from, Items.COAL) == 0,
                inside(h, oven, Items.COAL) + " coal in the oven, " + onBelt(h, from, Items.COAL) + " on the belt")));
    }

    /** One belt brings a blast furnace both iron and fuel, each into its own slot. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void beltFeedsABlastFurnace(PlaytestHelper h) {
        open(h);
        BlockPos from = new BlockPos(3, 3, 5), furnace = from.east(3);
        h.setBlock(furnace, ModBlocks.BLAST_FURNACE_BRICKS.get());
        belt(h, from, from.east(2), Direction.EAST);
        h.runAfterDelay(15, () -> putOnBelt(h, from, new ItemStack(Items.IRON_INGOT, 5)));
        h.runAfterDelay(60, () -> putOnBelt(h, from, new ItemStack(ModItems.COAL_COKE.get(), 3)));
        h.runAfterDelay(70, () -> h.succeedWhen(() -> {
            var view = items(h, furnace, Direction.UP);
            h.assertTrue(Slots.stack(view, IRON).is(Items.IRON_INGOT) && view.getAmountAsInt(IRON) == 5 && Slots.stack(view, FUEL).is(ModItems.COAL_COKE.get())
                    && view.getAmountAsInt(FUEL) == 3, "iron slot " + Slots.stack(view, IRON) + ", fuel slot " + Slots.stack(view, FUEL));
        }));
    }

    /** A belt brings a vat its ingredients. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void beltFeedsAVat(PlaytestHelper h) {
        open(h);
        BlockPos from = new BlockPos(3, 3, 5), vat = from.east(3);
        h.setBlock(vat, ModBlocks.FERMENTING_VAT.get());
        belt(h, from, from.east(2), Direction.EAST);
        h.runAfterDelay(15, () -> putOnBelt(h, from, new ItemStack(Items.POTATO, 7)));
        h.runAfterDelay(20, () -> h.succeedWhen(() -> h.assertTrue(inside(h, vat, Items.POTATO) == 7 && ground(h, Items.POTATO) == 0,
                inside(h, vat, Items.POTATO) + " of 7 potatoes inside, " + ground(h, Items.POTATO) + " on the ground")));
    }

    // ---- mechanical arms

    /**
     * A Mechanical Arm that takes from and brings to the given places in this order, with its targets loaded from its save
     * (a player's are sent by their client). Its cogwheel is at {@code arm.west()}, a motor below that.
     */
    private static void arm(PlaytestHelper h, BlockPos arm, java.util.List<BlockPos> take, java.util.List<BlockPos> bring) {
        h.setBlock(arm, create("mechanical_arm"));
        h.setBlock(arm.west(), create("cogwheel").setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        h.runAfterDelay(2, () -> {
            var points = new java.util.ArrayList<CompoundTag>();
            for (BlockPos p : take) {
                points.add(armPoint(h, arm, p, "TAKE"));
            }
            for (BlockPos p : bring) {
                points.add(armPoint(h, arm, p, "DEPOSIT"));
            }
            CompoundTag tag = saved(h, arm);
            tag.store("InteractionPoints", CompoundTag.CODEC.listOf(), points);
            tag.putInt("ScrollValue", 2);   // prefer the first target: taking turns, it would put fuel on an empty depot
            reload(h, Map.of(arm, tag));
            motor(h, arm.west().below(), Direction.UP);
        });
        rpm(h, arm.west().below(), 5, 128);
    }

    private static CompoundTag armPoint(PlaytestHelper h, BlockPos arm, BlockPos target, String mode) {
        BlockPos at = h.absolutePos(target);
        var point = com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.create(h.getLevel(), at, h.getLevel().getBlockState(at));
        h.assertTrue(point != null, "an arm can't use " + h.getBlockState(target));
        CompoundTag tag = point.serialize(h.absolutePos(arm));
        tag.putString("Mode", mode);
        return tag;
    }

    /** One arm loads coal from a depot into an oven and brings the coke to another depot. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void armServesACokeOven(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(6, 3, 5), arm = oven.west(2), coal = arm.north(2), coke = arm.south(2);
        burner(h, oven.below(), SEETHING);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(oven.above(), ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(coal, create("depot"));
        h.setBlock(coke, create("depot"));
        arm(h, arm, java.util.List.of(coal, oven.above()), java.util.List.of(oven, coke));   // in at one brick, out at the other
        h.runAfterDelay(10, () -> Slots.insert(items(h, coal, Direction.UP), 0, new ItemStack(Items.COAL, 4), false));
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            h.assertTrue(inside(h, coke, ModItems.COAL_COKE.get()) == 4, inside(h, coke, ModItems.COAL_COKE.get()) + " of 4 coke on the depot");
            h.assertTrue(inside(h, coal, Items.COAL) == 0 && inside(h, oven, Items.COAL) == 0 && inside(h, coke, Items.COAL) == 0, "coal left over");
        }));
    }

    /** One arm loads iron and fuel from two depots into a blast furnace and brings the metal to others (a depot takes nothing more while it holds something). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 800)
    public static void armServesABlastFurnace(PlaytestHelper h) {
        open(h);
        BlockPos furnace = new BlockPos(6, 3, 5), arm = furnace.west(2), iron = arm.north(2), fuel = iron.east();
        BlockPos[] metal = {arm.south(2), arm.south(2).east(), arm.south(2).west(), arm.south(3)};   // it smelts two at a time
        burner(h, furnace.below());
        h.setBlock(furnace, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(furnace.above(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(iron, create("depot"));
        h.setBlock(fuel, create("depot"));
        var bring = new java.util.ArrayList<>(java.util.List.of(furnace));
        for (BlockPos p : metal) {
            h.setBlock(p, create("depot"));
            bring.add(p);
        }
        arm(h, arm, java.util.List.of(iron, fuel, furnace.above()), bring);
        h.runAfterDelay(10, () -> {
            Slots.insert(items(h, iron, Direction.UP), 0, new ItemStack(Items.IRON_INGOT, 4), false);
            Slots.insert(items(h, fuel, Direction.UP), 0, new ItemStack(ModItems.COAL_COKE.get(), 2), false);
        });
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            int made = 0;
            for (BlockPos p : metal) {
                made += inside(h, p, ModItems.CAST_IRON_INGOT.get());
            }
            h.assertTrue(made == 4, made + " of 4 cast iron on the depots");
            h.assertTrue(inside(h, iron, Items.IRON_INGOT) == 0 && inside(h, fuel, ModItems.COAL_COKE.get()) == 0
                    && inside(h, furnace, ModItems.COAL_COKE.get()) == 0, "iron or fuel left over");
        }));
    }

    // ---- comparators

    /** A comparator at {@code pos} that reads the block on the given side. */
    private static void comparator(PlaytestHelper h, BlockPos pos, Direction reads) {
        h.setBlock(pos, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, reads));
    }

    private static int signal(PlaytestHelper h, BlockPos comparator) {
        return ((net.minecraft.world.level.block.entity.ComparatorBlockEntity) h.getBlockEntity(comparator)).getOutputSignal();
    }

    /** Half an output slot is 8 of 15 for oven and furnace, and 0 once it's emptied; what goes in doesn't count. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void comparatorsReadTheOutput(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(5, 3, 4), furnace = new BlockPos(5, 3, 8);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(furnace, ModBlocks.BLAST_FURNACE_BRICKS.get());
        comparator(h, oven.east(), Direction.WEST);
        comparator(h, furnace.east(), Direction.WEST);
        java.util.function.BiConsumer<Integer, String> check = (n, when) -> h.assertTrue(signal(h, oven.east()) == n && signal(h, furnace.east()) == n,
                when + ": oven " + signal(h, oven.east()) + ", furnace " + signal(h, furnace.east()) + ", expected " + n);
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, oven, Direction.UP), 0, new ItemStack(Items.COAL, 64), false);
            Slots.insert(items(h, furnace, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 64), false);
        });
        h.runAfterDelay(15, () -> {
            check.accept(0, "only input");
            ((CokeOvenBlockEntity) h.getBlockEntity(oven)).ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 32));
            ((BlastFurnaceBlockEntity) h.getBlockEntity(furnace)).ownItems().setStack(METAL, new ItemStack(ModItems.STEEL_INGOT.get(), 32));
        });
        h.runAfterDelay(25, () -> {
            check.accept(8, "half full");
            Slots.extract(items(h, oven, Direction.DOWN), 1, 64, false);
            Slots.extract(items(h, furnace, Direction.DOWN), METAL, 64, false);
        });
        h.runAfterDelay(35, () -> {
            check.accept(0, "emptied");
            h.succeed();
        });
    }

    /** Comparators on two opposite corners of a 2x2x1 machine whose controller brick gets a full stack of output: a quarter of its room. */
    private static void comparatorsOnTwoBricks(PlaytestHelper h, net.minecraft.world.level.block.Block brick, java.util.function.Consumer<BlockPos> fill) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), near = base.west(), far = base.offset(2, 0, 1);
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 0, 1))) {
            h.setBlock(p.immutable(), brick);
        }
        comparator(h, near, Direction.EAST);
        comparator(h, far, Direction.WEST);
        h.runAfterDelay(10, () -> fill.accept(base));
        h.runAfterDelay(50, () -> {
            h.assertTrue(signal(h, near) == 4, "beside the brick that made it: " + signal(h, near) + ", expected 4");
            h.assertTrue(signal(h, far) == 4, "beside another brick: " + signal(h, far) + ", expected 4");
            h.succeed();
        });
    }

    /** The signal is the whole oven's, so coke in one brick reaches a comparator beside any other. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void comparatorReadsTheOvenFromAnyBrick(PlaytestHelper h) {
        comparatorsOnTwoBricks(h, ModBlocks.COKE_OVEN_BRICKS.get(), base -> {
            CokeOvenBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 4, "2x2x1 oven did not form");
            be.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 64));
        });
    }

    /** The same for a blast furnace's metal. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void comparatorReadsTheFurnaceFromAnyBrick(PlaytestHelper h) {
        comparatorsOnTwoBricks(h, ModBlocks.BLAST_FURNACE_BRICKS.get(), base -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.parts().size() == 4, "2x2x1 furnace did not form");
            be.ownItems().setStack(METAL, new ItemStack(ModItems.STEEL_INGOT.get(), 64));
        });
    }

    /** Comparators on two sides of a 2x2x1 steel tank agree: between 0 and 15 when half full, 15 when full, 0 when empty. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void comparatorsReadASteelTank(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), a = base.west(), b = base.offset(2, 0, 1);
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 0, 1))) {
            h.setBlock(p.immutable(), ModBlocks.STEEL_TANK.get());
        }
        comparator(h, a, Direction.EAST);
        comparator(h, b, Direction.WEST);
        h.runAfterDelay(5, () -> {
            var view = fluids(h, base, Direction.UP);
            Slots.fill(view, water(Slots.capacity(view, 0) / 2), false);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(signal(h, a) == signal(h, b) && signal(h, a) > 0 && signal(h, a) < 15, "half full: " + signal(h, a) + " and " + signal(h, b));
            Slots.fill(fluids(h, base, Direction.UP), water(100000), false);
        });
        h.runAfterDelay(25, () -> {
            h.assertTrue(signal(h, a) == 15 && signal(h, b) == 15, "full: " + signal(h, a) + " and " + signal(h, b));
            Slots.drain(fluids(h, base, Direction.UP), 100000, false);
        });
        h.runAfterDelay(35, () -> {
            h.assertTrue(signal(h, a) == 0 && signal(h, b) == 0, "empty: " + signal(h, a) + " and " + signal(h, b));
            h.succeed();
        });
    }

    // ---- buckets by hand

    /** Right-clicks with the item in the hand of a player who has nothing else. */
    private static void click(PlaytestHelper h, BlockPos pos, Player player, ItemStack held) {
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        h.useBlock(pos, player);
    }

    private static void assertHas(PlaytestHelper h, Player player, Item item, int n) {
        h.assertTrue(player.getInventory().countItem(item) == n, "the player has " + player.getInventory().countItem(item) + " " + item + ", expected " + n);
    }

    /** One of two buckets is filled with creosote for exactly 1000 mB; less than that fills none and stays in the oven. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void bucketTakesCreosoteFromTheOven(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(5, 3, 5);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(oven.above(), ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(10, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(oven);
            h.assertTrue(be.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 1900), false) == 1900, "oven refused creosote");
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            click(h, oven.above(), player, new ItemStack(Items.BUCKET, 2));
            assertHas(h, player, ModFluids.CREOSOTE_BUCKET.get(), 1);
            assertHas(h, player, Items.BUCKET, 1);
            h.assertTrue(be.creosoteTank().getFluidAmount() == 900, "oven keeps " + be.creosoteTank().getFluidAmount() + " mB, expected 900");
            click(h, oven.above(), player, new ItemStack(Items.BUCKET));
            assertHas(h, player, ModFluids.CREOSOTE_BUCKET.get(), 0);
            assertHas(h, player, Items.BUCKET, 1);
            h.assertTrue(be.creosoteTank().getFluidAmount() == 900, "a refused bucket left " + be.creosoteTank().getFluidAmount() + " mB");
            h.succeed();
        });
    }

    /** A vat run by hand: potatoes and a water bucket in, an empty bucket back, and a bucket of hooch out. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void vatRunsOnBucketsByHand(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(1, 0, 1);
        for (BlockPos p : BlockPos.betweenClosed(base, corner)) {
            burner(h, p.below(), SEETHING);
            h.setBlock(p.immutable(), ModBlocks.FERMENTING_VAT.get());
        }
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.runAfterDelay(10, () -> {
            click(h, corner, player, new ItemStack(Items.POTATO, 16));
            assertHas(h, player, Items.POTATO, 0);
            click(h, corner, player, new ItemStack(Items.WATER_BUCKET));
            assertHas(h, player, Items.WATER_BUCKET, 0);
            assertHas(h, player, Items.BUCKET, 1);
            click(h, base, player, new ItemStack(Items.BUCKET));   // water that's in can't come out again
            assertHas(h, player, Items.WATER_BUCKET, 0);
        });
        h.runAfterDelay(300, () -> {   // four batches at once at x3: due near tick 165
            assertFluid(h, "product", Slots.fluid(fluids(h, base, Direction.UP), 1), ModFluids.HOOCH.source.get(), 1000);
            click(h, corner, player, new ItemStack(Items.BUCKET));
            assertHas(h, player, ModFluids.HOOCH.source.get().getBucket(), 1);
            assertHas(h, player, Items.BUCKET, 0);
            h.assertTrue(Slots.fluid(fluids(h, base, Direction.UP), 1).isEmpty(), "the bucket is full, but the vat kept its hooch");
            h.succeed();
        });
    }

    /** Buckets of hooch go into the boiler and a bucket of water comes off level 1; 800 mB of vodka don't fill one. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 700)
    public static void columnRunsOnBucketsByHand(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        for (BlockPos p : new BlockPos[] {boiler, boiler.east()}) {
            burner(h, p.below(), SEETHING);
            column(h, p, 3);
        }
        Item hoochBucket = ModFluids.HOOCH.source.get().getBucket();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        h.runAfterDelay(10, () -> {
            for (int i = 0; i < 2; i++) {
                click(h, boiler.east(), player, new ItemStack(hoochBucket));
                assertHas(h, player, hoochBucket, 0);
                assertHas(h, player, Items.BUCKET, 1);
            }
        });
        h.runAfterDelay(500, () -> {   // eight batches, two at a time, at x3: due near tick 300
            assertLevels(h, boiler, 0, 1200, 800);
            click(h, boiler.above(), player, new ItemStack(Items.BUCKET));
            assertHas(h, player, Items.WATER_BUCKET, 1);
            click(h, boiler.above(2), player, new ItemStack(Items.BUCKET));
            assertHas(h, player, Items.BUCKET, 1);
            assertLevels(h, boiler, 0, 200, 800);
            h.succeed();
        });
    }

    /** A column one block wide makes enough of the first fraction to fill a bucket by hand, and goes on after that. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void narrowColumnFillsABucket(PlaytestHelper h) {
        open(h);
        BlockPos boiler = new BlockPos(5, 3, 5);
        burner(h, boiler.below(), SEETHING);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(1000), false));
        h.runAfterDelay(350, () -> {   // four batches of 67 ticks
            assertLevels(h, boiler, 0, 600, 400);
            Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(1000), false);
        });
        h.runAfterDelay(700, () -> {
            assertLevels(h, boiler, 0, 1200, 800);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            click(h, boiler.above(), player, new ItemStack(Items.BUCKET));
            assertHas(h, player, Items.WATER_BUCKET, 1);
            assertLevels(h, boiler, 0, 200, 800);
            h.succeed();
        });
    }

    /** As on Create's tank, buckets work on a steel tank in creative only; in survival it leaves bucket and tank alone. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void bucketsOnASteelTank(PlaytestHelper h) {
        open(h);
        BlockPos tank = new BlockPos(5, 3, 5);
        h.setBlock(tank, ModBlocks.STEEL_TANK.get());
        h.runAfterDelay(5, () -> {
            click(h, tank, h.makeMockPlayer(GameType.CREATIVE), new ItemStack(Items.WATER_BUCKET));
            h.assertTrue(amount(h, tank) == 1000, "a water bucket put in " + amount(h, tank) + " mB");
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            click(h, tank, player, new ItemStack(Items.WATER_BUCKET));
            assertHas(h, player, Items.WATER_BUCKET, 1);
            h.assertTrue(amount(h, tank) == 1000, "in survival the tank went to " + amount(h, tank) + " mB");
            click(h, tank, h.makeMockPlayer(GameType.CREATIVE), new ItemStack(Items.BUCKET));
            h.assertTrue(amount(h, tank) == 0, "an empty bucket left " + amount(h, tank) + " mB");
            h.succeed();
        });
    }

    // ---- pumps

    /** Pipe, Mechanical Pump, pipe from {@code from} to the block four further; the pump's cogwheel and motor are on its right. */
    private static void pump(PlaytestHelper h, BlockPos from, Direction to) {
        BlockState pipe = create("fluid_pipe");
        for (Direction d : Direction.values()) {
            pipe = pipe.setValue(net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(d), d.getAxis() == to.getAxis());
        }
        BlockPos pump = from.relative(to, 2), cog = pump.relative(to.getClockWise());
        h.setBlock(from.relative(to), pipe);
        h.setBlock(pump.relative(to), pipe);
        h.setBlock(pump, create("mechanical_pump").setValue(BlockStateProperties.FACING, to));
        h.setBlock(cog, create("cogwheel").setValue(BlockStateProperties.AXIS, to.getAxis()));
        motor(h, cog.relative(to), to.getOpposite());   // 16 RPM: 8 mB a tick
    }

    /** A pump empties the oven's creosote into a tank to the last drop. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1000)
    public static void pumpTakesCreosoteFromTheOven(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(3, 3, 5), tank = oven.east(4);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());
        h.setBlock(oven.above(), ModBlocks.COKE_OVEN_BRICKS.get());   // the pipe is on one brick, both share the tank
        h.setBlock(tank, ModBlocks.STEEL_TANK.get());
        h.runAfterDelay(5, () -> {
            ((CokeOvenBlockEntity) h.getBlockEntity(oven)).creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 2000), false);
            pump(h, oven, Direction.EAST);
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            assertFluid(h, "tank", Slots.fluid(fluids(h, tank, Direction.UP), 0), ModFluids.CREOSOTE.get(), 2000);
            h.assertTrue(Slots.fluid(fluids(h, oven, Direction.UP), 0).isEmpty(), "creosote doubled");
        }));
    }

    /** One pump brings a vat its water and another takes the hooch away: all of both, and never the water. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void vatRunsBetweenTwoPumps(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(1, 3, 5), vat = source.east(4), target = vat.east(5);
        h.setBlock(source, ModBlocks.STEEL_TANK.get());
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        for (BlockPos p : BlockPos.betweenClosed(vat, vat.offset(1, 0, 1))) {
            burner(h, p.below(), SEETHING);
            h.setBlock(p.immutable(), ModBlocks.FERMENTING_VAT.get());
        }
        h.runAfterDelay(5, () -> {
            Slots.fill(fluids(h, source, Direction.UP), water(1000), false);
            h.assertTrue(Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 16), false).isEmpty(), "vat refused potatoes");
            pump(h, source, Direction.EAST);
            pump(h, vat.east(), Direction.EAST);
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            assertFluid(h, "target", Slots.fluid(fluids(h, target, Direction.UP), 0), ModFluids.HOOCH.source.get(), 1000);
            h.assertTrue(amount(h, source) == 0 && inside(h, vat, Items.POTATO) == 0, amount(h, source) + " mB of water and " + inside(h, vat, Items.POTATO)
                    + " potatoes left over");
        }));
    }

    /** One pump fills a column's boiler and another takes the vodka off its level; the water stays on its own. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 900)
    public static void columnRunsBetweenTwoPumps(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(1, 3, 5), boiler = source.east(4), target = boiler.above(2).east(4);
        h.setBlock(source, ModBlocks.STEEL_TANK.get());
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        burner(h, boiler.below(), SEETHING);
        column(h, boiler, 3);
        h.runAfterDelay(5, () -> {
            Slots.fill(fluids(h, source, Direction.UP), hooch(500), false);
            pump(h, source, Direction.EAST);
            pump(h, boiler.above(2), Direction.EAST);
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            assertFluid(h, "target", Slots.fluid(fluids(h, target, Direction.UP), 0), ModFluids.VODKA.source.get(), 200);
            h.assertTrue(amount(h, source) == 0, amount(h, source) + " mB of hooch left over");
            assertLevels(h, boiler, 0, 300, 0);
        }));
    }

    /** A pump fills a crankcase's reservoir to its 1000 mB and no further: the rest stays in the tank. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 800)
    public static void pumpFillsACrankcase(PlaytestHelper h) {
        open(h);
        BlockPos tank = new BlockPos(3, 3, 5), cc = tank.east(4);
        h.setBlock(tank, ModBlocks.STEEL_TANK.get());
        h.setBlock(cc, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.NORTH));
        h.runAfterDelay(5, () -> {
            Slots.fill(fluids(h, tank, Direction.UP), new FluidStack(ModFluids.CREOSOTE.get(), 4000), false);
            pump(h, tank, Direction.EAST);
        });
        h.runAfterDelay(200, () -> h.succeedWhen(() -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(cc);
            h.assertTrue(e.reservoirFluid().getAmount() == 1000 && amount(h, tank) == 3000, "reservoir " + e.reservoirFluid().getAmount() + " mB, tank "
                    + amount(h, tank) + " mB, expected 1000 and 3000");
        }));
    }

    /** A pump empties a wellhead into a tank to the last drop. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1200)
    public static void pumpEmptiesAWellhead(PlaytestHelper h) {
        open(h);
        BlockPos well = new BlockPos(3, 3, 5), tank = well.east(4);
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        h.setBlock(tank, ModBlocks.STEEL_TANK.get());
        h.runAfterDelay(5, () -> {
            wellhead(h, well).tank().fill(water(3000), false);
            pump(h, well, Direction.EAST);
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> h.assertTrue(amount(h, tank) == 3000 && wellhead(h, well).tank().isEmpty(), "tank " + amount(h, tank)
                + " mB, wellhead " + wellhead(h, well).tank().getFluidAmount() + " mB, expected 3000 and 0")));
    }

    // ---- press dies on belts, on the ground and from deployers

    /** Two steel ingots on a belt under a press with a Rod Die leave it as four rods. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1000)
    public static void rodDiePressesOnABelt(PlaytestHelper h) {
        open(h);
        h.setBlock(PRESS, create("mechanical_press").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        motor(h, PRESS.north(), Direction.SOUTH);
        belt(h, DEPOT.west(), DEPOT.east(), Direction.EAST);
        h.runAfterDelay(15, () -> {
            clickPress(h, h.makeMockPlayer(GameType.SURVIVAL), new ItemStack(ModItems.ROD_DIE.get()));
            putOnBelt(h, DEPOT.west(), new ItemStack(ModItems.STEEL_INGOT.get(), 2));
        });
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {
            int rods = ground(h, ModItems.STEEL_ROD.get()), ingots = ground(h, ModItems.STEEL_INGOT.get()) + onBelt(h, DEPOT, ModItems.STEEL_INGOT.get());
            h.assertTrue(rods == 4 && ingots == 0 && ground(h, ModItems.STEEL_SHEET.get()) == 0, rods + " of 4 rods off the belt, " + ingots
                    + " ingots left, " + ground(h, ModItems.STEEL_SHEET.get()) + " sheets");
        }));
    }

    /** Ingots dropped on the ground under the press become rods too. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 1000)
    public static void rodDiePressesDroppedItems(PlaytestHelper h) {
        open(h);
        h.setBlock(DEPOT, Blocks.STONE);
        h.setBlock(PRESS, create("mechanical_press").setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        motor(h, PRESS.north(), Direction.SOUTH);
        h.runAfterDelay(5, () -> {
            clickPress(h, h.makeMockPlayer(GameType.SURVIVAL), new ItemStack(ModItems.ROD_DIE.get()));
            drop(h, new ItemStack(ModItems.STEEL_INGOT.get(), 3), Vec3.atBottomCenterOf(DEPOT.above()));
        });
        h.runAfterDelay(20, () -> h.succeedWhen(() -> {   // three strokes
            int rods = ground(h, ModItems.STEEL_ROD.get()), ingots = ground(h, ModItems.STEEL_INGOT.get()), sheets = ground(h, ModItems.STEEL_SHEET.get());
            h.assertTrue(rods == 6 && ingots == 0 && sheets == 0, rods + " of 6 rods, " + ingots + " ingots, " + sheets + " sheets on the ground");
        }));
    }

    private static final BlockPos DEPLOYER = PRESS.west(2);

    /** A Deployer two blocks from the press, with one of the item in its hand from tick 5 on. */
    private static void deployer(PlaytestHelper h, Item held) {
        h.setBlock(DEPLOYER, create("deployer").setValue(BlockStateProperties.FACING, Direction.EAST)
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));   // shaft up and down
        h.runAfterDelay(5, () -> {
            h.assertTrue(Slots.insert(items(h, DEPLOYER, Direction.UP), 0, new ItemStack(held), false).isEmpty(), "deployer refused " + held);
            motor(h, DEPLOYER.below(), Direction.UP);
        });
        rpm(h, DEPLOYER.below(), 8, 128);
    }

    /** A deployer fits its die into an empty press and has none left; the press then makes rods. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 600)
    public static void deployerFitsADie(PlaytestHelper h) {
        open(h);
        press(h);
        Item rod = ModItems.ROD_DIE.get();
        deployer(h, rod);
        h.runAfterDelay(80, () -> {
            h.assertTrue(fittedDie(h).is(rod) && inside(h, DEPLOYER, rod) == 0, "fitted " + fittedDie(h) + ", deployer holds " + inside(h, DEPLOYER, rod));
            motor(h, PRESS.north(), Direction.SOUTH);
            Slots.insert(items(h, DEPOT, Direction.UP), 0, new ItemStack(ModItems.STEEL_INGOT.get()), false);
        });
        h.runAfterDelay(85, () -> h.succeedWhen(() -> h.assertTrue(onDepot(h, ModItems.STEEL_ROD.get()) == 2, onDepot(h, ModItems.STEEL_ROD.get())
                + " of 2 rods on the depot")));
    }

    /** In the deployer, a die it has just taken out and not yet put with its leftovers included. */
    private static int inDeployer(PlaytestHelper h, Item item) {
        com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity be = h.getBlockEntity(DEPLOYER);
        var inventory = be.getPlayer().getInventory();
        int n = inside(h, DEPLOYER, item);
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            n += i != inventory.getSelectedSlot() && inventory.getItem(i).is(item) ? inventory.getItem(i).getCount() : 0;
        }
        return n;
    }

    /** A deployer that swaps a die keeps the old one as a leftover and stops: always one of each, and the new die stays in. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void deployerSwapLosesNoDie(PlaytestHelper h) {
        open(h);
        press(h);
        Item rod = ModItems.ROD_DIE.get(), gear = ModItems.GEAR_DIE.get();
        boolean[] swapped = new boolean[1];
        deployer(h, rod);
        h.runAfterDelay(4, () -> clickPress(h, h.makeMockPlayer(GameType.SURVIVAL), new ItemStack(gear)));
        for (int t = 6; t <= 150; t++) {
            h.runAfterDelay(t, () -> {
                for (Item die : new Item[] {rod, gear}) {
                    int n = inDeployer(h, die) + (fittedDie(h).is(die) ? fittedDie(h).getCount() : 0) + ground(h, die);
                    h.assertTrue(n == 1, n + " " + die + " in all, expected 1");
                }
                h.assertTrue(!swapped[0] || fittedDie(h).is(rod), "the deployer took its die out again");
                swapped[0] |= fittedDie(h).is(rod);
            });
        }
        h.runAfterDelay(155, () -> {
            h.assertTrue(swapped[0], "the deployer never fitted its die");
            h.assertTrue(inside(h, DEPLOYER, gear) == 1, "the old die can't be taken from the deployer");
            Slots.extract(items(h, DEPLOYER, Direction.UP), 0, 1, false);
            h.assertTrue(inside(h, DEPLOYER, gear) == 0, "a funnel can't take the old die");
            h.assertTrue(Slots.insert(items(h, DEPLOYER, Direction.UP), items(h, DEPLOYER, Direction.UP).size() - 1, new ItemStack(rod), false).isEmpty(), "refused a second rod die");
        });
        h.runAfterDelay(250, () -> {   // holds what's fitted already
            h.assertTrue(fittedDie(h).is(rod) && inside(h, DEPLOYER, rod) == 1, "fitted " + fittedDie(h) + ", deployer holds " + inside(h, DEPLOYER, rod) + " rod dies");
            h.succeed();
        });
    }

    // ---- heat, fans and the campfire stand

    /** A turning fan blows through a stand at a depot: lit it smokes a potato, with soul fire it haunts sand, unlit it does nothing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void fanBlowsThroughCampfireStands(PlaytestHelper h) {
        open(h);
        var FIRE = com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.FIRE;
        var LIT = com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.LIT;
        var campfire = com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.CAMPFIRE;
        var stand = ModBlocks.BRASS_CAMPFIRE_STAND.get().defaultBlockState();
        BlockPos lit = new BlockPos(5, 3, 3), soul = lit.south(3), unlit = lit.south(6);
        h.setBlock(lit, stand.setValue(FIRE, campfire).setValue(LIT, true));
        h.setBlock(soul, stand.setValue(FIRE, com.kragnoth.creativeengineering.content.heat.CampfireStandBlock.Fire.SOUL).setValue(LIT, true));
        h.setBlock(unlit, stand.setValue(FIRE, campfire).setValue(LIT, false));
        for (BlockPos p : new BlockPos[] {lit, soul, unlit}) {
            h.setBlock(p.east(), create("depot"));
            h.setBlock(p.west(), create("encased_fan").setValue(BlockStateProperties.FACING, Direction.EAST));
            motor(h, p.west(2), Direction.EAST);
        }
        h.runAfterDelay(10, () -> {
            Slots.insert(items(h, lit.east(), Direction.UP), 0, new ItemStack(Items.POTATO), false);
            Slots.insert(items(h, soul.east(), Direction.UP), 0, new ItemStack(Items.SAND), false);
            Slots.insert(items(h, unlit.east(), Direction.UP), 0, new ItemStack(Items.POTATO), false);
        });
        h.runAfterDelay(300, () -> {   // 150 ticks of air each
            h.assertTrue(inside(h, lit.east(), Items.BAKED_POTATO) == 1, "lit stand: no baked potato");
            h.assertTrue(inside(h, soul.east(), Items.SOUL_SAND) == 1, "soul stand: no soul sand");
            h.assertTrue(inside(h, unlit.east(), Items.POTATO) == 1, "unlit stand: the potato is gone or baked");
            h.succeed();
        });
    }

    /** Superheated, an oven cokes twice as fast: 400 ticks take 200. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void superheatedCokeOvenIsTwiceAsFast(PlaytestHelper h) {
        open(h);
        BlockPos oven = new BlockPos(5, 3, 5);
        burner(h, oven.below(), SEETHING);
        h.setBlock(oven, ModBlocks.COKE_OVEN_BRICKS.get());
        float[] at = new float[1];
        h.runAfterDelay(30, () -> Slots.insert(items(h, oven, Direction.UP), 0, new ItemStack(Items.COAL), false));
        h.runAfterDelay(50, () -> at[0] = ((CokeOvenBlockEntity) h.getBlockEntity(oven)).averageProgress());
        h.runAfterDelay(150, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(oven);
            float done = be.averageProgress() - at[0];
            h.assertTrue(be.heatSpeed() == 2 && Math.abs(done - 0.5F) < 0.02F, "heat x" + be.heatSpeed() + ", " + done + " of the coal in 100 ticks, expected 0.5");
            h.succeed();
        });
    }

    /** Superheated, a vat and a column are three times as fast: a batch of 400 ticks takes 134, one of 200 takes 67. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void superheatedVatAndColumnAreThreeTimesAsFast(PlaytestHelper h) {
        open(h);
        BlockPos vat = new BlockPos(4, 3, 5), boiler = new BlockPos(8, 3, 5);
        burner(h, vat.below(), SEETHING);
        burner(h, boiler.below(), SEETHING);
        h.setBlock(vat, ModBlocks.FERMENTING_VAT.get());
        column(h, boiler, 3);
        h.runAfterDelay(40, () -> {
            h.assertTrue(((FermentingVatBlockEntity) h.getBlockEntity(vat)).speed() == 3 && ((DistillingTankBlockEntity) h.getBlockEntity(boiler)).speed() == 3,
                    "vat x" + ((FermentingVatBlockEntity) h.getBlockEntity(vat)).speed() + ", column x" + ((DistillingTankBlockEntity) h.getBlockEntity(boiler)).speed());
            Slots.insert(items(h, vat, Direction.UP), 0, new ItemStack(Items.POTATO, 4), false);
            Slots.fill(fluids(h, vat, Direction.UP), water(250), false);
            Slots.fill(fluids(h, boiler, Direction.NORTH), hooch(250), false);
        });
        h.runAfterDelay(90, () -> assertLevels(h, boiler, 0, 0, 0));   // still at it
        h.runAfterDelay(125, () -> {   // due near 108; at x2 it would be 140
            assertLevels(h, boiler, 0, 150, 100);
            h.assertTrue(Slots.fluid(fluids(h, vat, Direction.UP), 1).isEmpty(), "the vat was done too early");
        });
        h.runAfterDelay(205, () -> {   // due near 175; at x2 it would be 240
            assertFluid(h, "vat", Slots.fluid(fluids(h, vat, Direction.UP), 1), ModFluids.HOOCH.source.get(), 250);
            h.succeed();
        });
    }

    /** Each turning fan after the first makes a blast furnace a quarter faster, up to four; a fifth adds nothing, a stopped one doesn't count. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void moreFansMakeTheBlastFurnaceFaster(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(6, 3, 6);
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(1, 0, 1))) {
            burner(h, p.below());
            h.setBlock(p.immutable(), ModBlocks.BLAST_FURNACE_BRICKS.get());
        }
        record Fan(BlockPos at, Direction blows) {}
        var fans = java.util.List.of(new Fan(base.west(), Direction.EAST), new Fan(base.west().south(), Direction.EAST), new Fan(base.north(), Direction.SOUTH),
                new Fan(base.north().east(), Direction.SOUTH), new Fan(base.east(2), Direction.WEST));
        for (Fan f : fans) {
            h.setBlock(f.at(), create("encased_fan").setValue(BlockStateProperties.FACING, f.blows()));
        }
        float[] speeds = {1, 1, 1.25F, 1.5F, 1.75F, 1.75F};
        for (int n = 0; n <= fans.size(); n++) {
            int turning = n;
            h.runAfterDelay(50 + 50 * n, () -> {
                BlastFurnaceBlockEntity be = h.getBlockEntity(base);
                h.assertTrue(be.fans() == turning && be.speed() == speeds[turning], turning + " fans turn: counts " + be.fans() + ", speed x" + be.speed()
                        + ", expected x" + speeds[turning]);
                if (turning < fans.size()) {
                    Fan f = fans.get(turning);
                    motor(h, f.at().relative(f.blows().getOpposite()), f.blows());
                } else {
                    h.setBlock(fans.get(0).at().west(), Blocks.AIR);   // down to four, then three
                    h.setBlock(fans.get(1).at().west(), Blocks.AIR);
                }
            });
        }
        h.runAfterDelay(350, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(base);
            h.assertTrue(be.fans() == 3 && be.speed() == 1.5F, "two fans stopped: counts " + be.fans() + ", speed x" + be.speed() + ", expected x1.5");
            h.succeed();
        });
    }

    // ---- 3x3 footprints

    /** 3x3 of superheated burners at y=2 and {@code height} layers of the block on them. */
    private static void threeByThree(PlaytestHelper h, BlockPos base, int height, net.minecraft.world.level.block.Block block) {
        for (BlockPos p : BlockPos.betweenClosed(base, base.offset(2, 0, 2))) {
            burner(h, p.below(), SEETHING);
            for (int y = 0; y < height; y++) {
                h.setBlock(p.above(y), block);
            }
        }
    }

    /** The biggest oven, 27 bricks: 108 coal coke at once and their creosote fills its tank exactly. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 500)
    public static void biggestCokeOvenUsesEveryBrick(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(2, 2, 2);
        threeByThree(h, base, 3, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(10, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(corner);
            h.assertTrue(be.parts().size() == 27 && be.getControllerBE() == h.getBlockEntity(base), "3x3x3 oven did not form: " + be.parts().size() + " bricks");
            for (int i = 0; i < 108; i++) {
                h.assertTrue(Slots.insert(items(h, corner, Direction.UP), 0, new ItemStack(Items.COAL), false).isEmpty(), "refused coal " + i);
            }
        });
        h.runAfterDelay(300, () -> {   // one round of 200 ticks; a brick left out would need a second
            h.assertTrue(inside(h, corner, ModItems.COAL_COKE.get()) == 108, "expected 108 coke, got " + inside(h, corner, ModItems.COAL_COKE.get()));
            assertFluid(h, "creosote", Slots.fluid(fluids(h, corner, Direction.UP), 0), ModFluids.CREOSOTE.get(), 27000);
            h.succeed();
        });
    }

    /** A 3x3x3 blast furnace: its heat is the average of what's under it, a cold spot counts as nothing, and fuel reaches every brick. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void threeWideBlastFurnaceAveragesItsHeat(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(2, 2, 2);
        threeByThree(h, base, 3, ModBlocks.BLAST_FURNACE_BRICKS.get());
        h.setBlock(base.offset(1, -1, 1), Blocks.STONE);
        h.runAfterDelay(50, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(corner);
            h.assertTrue(be.parts().size() == 27, "3x3x3 furnace did not form: " + be.parts().size() + " bricks");
            h.assertTrue(Math.abs(be.speed() - 16 / 9F) < 0.001F, "eight superheated burners of nine: x" + be.speed() + ", expected x1.78");
            h.assertTrue(Slots.insert(items(h, corner, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 54), false).isEmpty(), "refused fuel");
            h.assertTrue(fuelPerBrick(h, be, 54).stream().allMatch(n -> n == 2), "not two coke in every brick");
            h.succeed();
        });
    }

    /** The biggest vat, 3x3x4: 36 batches at once. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void biggestVatUsesEveryBlock(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(2, 3, 2);
        threeByThree(h, base, 4, ModBlocks.FERMENTING_VAT.get());
        h.runAfterDelay(40, () -> {
            FermentingVatBlockEntity be = h.getBlockEntity(corner);
            h.assertTrue(be.members().size() == 36 && be.tankCapacity() == 72000, "3x3x4 vat did not form: " + be.members().size() + " blocks");
            for (int n : new int[] {64, 64, 16}) {
                h.assertTrue(Slots.insert(items(h, corner, Direction.UP), 0, new ItemStack(Items.POTATO, n), false).isEmpty(), "refused potatoes");
            }
            h.assertTrue(Slots.fill(fluids(h, corner, Direction.UP), water(9000), false) == 9000, "refused water");
        });
        h.runAfterDelay(250, () -> {   // due near tick 175; a second round would end near 310
            assertFluid(h, "product", Slots.fluid(fluids(h, corner, Direction.UP), 1), ModFluids.HOOCH.source.get(), 9000);
            h.assertTrue(inside(h, corner, Items.POTATO) == 0, inside(h, corner, Items.POTATO) + " potatoes left");
            h.succeed();
        });
    }

    /** A 3x3 column runs nine batches at once. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void threeWideColumnRunsNineBatches(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(2, 0, 2);
        threeByThree(h, base, 3, ModBlocks.DISTILLING_TANK.get());
        h.runAfterDelay(40, () -> {
            DistillingTankBlockEntity be = h.getBlockEntity(corner);
            h.assertTrue(be.size()[0] == 3 && be.size()[1] == 3 && be.size()[2] == 3, "3x3x3 column did not form");
            h.assertTrue(Slots.fill(fluids(h, corner, Direction.NORTH), hooch(2250), false) == 2250, "boiler refused hooch");
        });
        h.runAfterDelay(150, () -> {   // due near tick 108; a second round would end near 175
            assertLevels(h, corner, 0, 1350, 900);
            h.succeed();
        });
    }

    // ---- steel tanks split and merge

    /** What the steel tanks among these blocks hold together, whatever they formed. */
    private static int tankTotal(PlaytestHelper h, BlockPos from, BlockPos to) {
        var tanks = java.util.Collections.<Object>newSetFromMap(new java.util.IdentityHashMap<>());
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            if (h.getBlockEntity(p) instanceof com.kragnoth.creativeengineering.content.storage.SteelTankBlockEntity t && tanks.add(t.getControllerBE())) {
                n += t.getControllerBE().getTankInventory().getFluidAmount();
            }
        }
        return n;
    }

    /** Taking out the middle of a tank five high leaves two that hold all of it between them; putting it back joins them again. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void tallSteelTankSplitsAndRejoins(PlaytestHelper h) {
        open(h);
        BlockPos low = new BlockPos(5, 3, 5), mid = low.above(2), high = low.above(4);
        for (int y = 0; y < 5; y++) {
            h.setBlock(low.above(y), ModBlocks.STEEL_TANK.get());
        }
        int[] held = new int[1];
        h.runAfterDelay(5, () -> {
            held[0] = Slots.capacity(fluids(h, high, Direction.UP), 0) / 5 * 3;   // fits in the four that stay
            h.assertTrue(Slots.fill(fluids(h, high, Direction.UP), water(held[0]), false) == held[0] && amount(h, low) == held[0], "tank did not form or fill");
            h.destroyBlock(mid);
            h.assertTrue(tankTotal(h, low, high) == held[0], "split: " + tankTotal(h, low, high) + " mB of " + held[0]);
        });
        h.runAfterDelay(20, () -> {
            h.assertTrue(amount(h, low) + amount(h, high) == held[0], "two tanks: " + amount(h, low) + " + " + amount(h, high) + " mB of " + held[0]);
            h.assertTrue(amount(h, low.above()) == amount(h, low) && amount(h, high.below()) == amount(h, high), "the halves did not form");
            h.setBlock(mid, ModBlocks.STEEL_TANK.get());
        });
        h.runAfterDelay(35, () -> {
            h.assertTrue(amount(h, low) == held[0] && amount(h, high) == held[0], "joined: " + amount(h, low) + " mB of " + held[0]);
            h.succeed();
        });
    }

    /** A full 3x3x3 steel tank loses the share of the block taken from its middle and nothing more. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void biggestSteelTankKeepsFluidWhenHollowed(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(5, 3, 5), corner = base.offset(2, 2, 2);
        for (BlockPos p : BlockPos.betweenClosed(base, corner)) {
            h.setBlock(p.immutable(), ModBlocks.STEEL_TANK.get());
        }
        int[] each = new int[1];
        h.runAfterDelay(5, () -> {
            var view = fluids(h, corner, Direction.UP);
            each[0] = ((com.kragnoth.creativeengineering.content.storage.SteelTankBlockEntity) h.getBlockEntity(corner)).getCapacityMultiplier();
            h.assertTrue(Slots.capacity(view, 0) == each[0] * 27, "3x3x3 tank did not form: room for " + Slots.capacity(view, 0));
            h.assertTrue(Slots.fill(view, water(each[0] * 27), false) == each[0] * 27, "tank refused water");
            h.destroyBlock(base.offset(1, 1, 1));
            h.assertTrue(tankTotal(h, base, corner) == each[0] * 26, "hollowed: " + tankTotal(h, base, corner) + " mB, expected " + each[0] * 26);
        });
        h.runAfterDelay(30, () -> {
            h.assertTrue(tankTotal(h, base, corner) == each[0] * 26, "formed again: " + tankTotal(h, base, corner) + " mB, expected " + each[0] * 26);
            h.succeed();
        });
    }

    /** Two blocks of the given kind on each other, at each of the two corners. */
    private static void pillars(PlaytestHelper h, net.minecraft.world.level.block.Block block, BlockPos... corners) {
        for (BlockPos p : corners) {
            h.setBlock(p, block);
            h.setBlock(p.above(), block);
        }
    }

    /** Two full steel tanks 1x1x2 on a square's corners become one 2x2x2 tank with the water of both when the other corners are filled. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void steelTanksMergeSideways(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(5, 3, 5), b = a.offset(1, 0, 1);
        pillars(h, ModBlocks.STEEL_TANK.get(), a, b);
        int[] each = new int[1];
        h.runAfterDelay(5, () -> {
            each[0] = Slots.capacity(fluids(h, a, Direction.UP), 0);
            Slots.fill(fluids(h, a, Direction.UP), water(each[0]), false);
            Slots.fill(fluids(h, b, Direction.UP), water(each[0]), false);
            h.assertTrue(tankTotal(h, a, b.above()) == each[0] * 2, "tanks refused water");
            pillars(h, ModBlocks.STEEL_TANK.get(), a.east(), a.south());
        });
        h.runAfterDelay(20, () -> {
            var view = fluids(h, b.above(), Direction.UP);
            h.assertTrue(Slots.capacity(view, 0) == each[0] * 4, "2x2x2 tank did not form: room for " + Slots.capacity(view, 0));
            assertFluid(h, "merged tank", Slots.fluid(view, 0), Fluids.WATER, each[0] * 2);
            h.succeed();
        });
    }

    /** Tanks with different fluids stay apart when the square is filled, and both keep what they had. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void steelTanksWithDifferentFluidsStayApart(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(5, 3, 5), b = a.offset(1, 0, 1);
        pillars(h, ModBlocks.STEEL_TANK.get(), a, b);
        h.runAfterDelay(5, () -> {
            Slots.fill(fluids(h, a, Direction.UP), water(9000), false);
            Slots.fill(fluids(h, b, Direction.UP), new FluidStack(ModFluids.CREOSOTE.get(), 7000), false);
            pillars(h, ModBlocks.STEEL_TANK.get(), a.east(), a.south());
        });
        h.runAfterDelay(20, () -> {
            assertFluid(h, "first tank", Slots.fluid(fluids(h, a, Direction.UP), 0), Fluids.WATER, 9000);
            assertFluid(h, "second tank", Slots.fluid(fluids(h, b, Direction.UP), 0), ModFluids.CREOSOTE.get(), 7000);
            h.assertTrue(tankTotal(h, a, b.above()) == 16000, tankTotal(h, a, b.above()) + " mB in all, expected 16000");
            h.succeed();
        });
    }

    // ---- other machines merge

    /** The same for coke ovens: creosote, coke, and coal that is waiting or half coked. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void cokeOvensMergeSideways(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(5, 3, 5), b = a.offset(1, 0, 1);
        burner(h, a.below());
        pillars(h, ModBlocks.COKE_OVEN_BRICKS.get(), a, b);
        h.runAfterDelay(5, () -> {
            CokeOvenBlockEntity one = h.getBlockEntity(a), two = h.getBlockEntity(b);
            h.assertTrue(one.parts().size() == 2 && two.parts().size() == 2, "1x1x2 ovens did not form");
            one.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 1500), false);
            two.creosoteTank().fill(new FluidStack(ModFluids.CREOSOTE.get(), 1900), false);
            one.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 11));
            two.ownItems().setStack(1, new ItemStack(ModItems.COAL_COKE.get(), 6));
            Slots.insert(items(h, a, Direction.UP), 0, new ItemStack(Items.COAL, 10), false);   // five per brick: eight start, two wait
            Slots.insert(items(h, b, Direction.UP), 0, new ItemStack(Items.COAL, 5), false);   // cold: all wait
        });
        float[] progress = new float[1];
        h.runAfterDelay(105, () -> {
            progress[0] = ((CokeOvenBlockEntity) h.getBlockEntity(a)).averageProgress();
            h.assertTrue(progress[0] > 0.1F && ((CokeOvenBlockEntity) h.getBlockEntity(a)).slotUse()[0] == 8, "not all eight coking: " + progress[0]);
            pillars(h, ModBlocks.COKE_OVEN_BRICKS.get(), a.east(), a.south());
        });
        h.runAfterDelay(107, () -> {
            CokeOvenBlockEntity be = h.getBlockEntity(b.above());
            h.assertTrue(be.parts().size() == 8 && be.creosoteTank().getCapacity() == 8000, "2x2x2 oven did not form: " + be.parts().size() + " bricks");
            assertFluid(h, "creosote", be.creosoteTank().getFluid(), ModFluids.CREOSOTE.get(), 3400);
            h.assertTrue(items(h, a, Direction.UP).getAmountAsInt(1) == 17, items(h, a, Direction.UP).getAmountAsInt(1) + " of 17 coke");
            h.assertTrue(countAll(h, a, Items.COAL) == 15, countAll(h, a, Items.COAL) + " of 15 coal");
            float left = be.averageProgress() * be.slotUse()[0];   // the waiting coal may have started too, at 0
            h.assertTrue(left > progress[0] * 8 - 0.05F, "progress of the eight that were coking: " + left + " in all, was " + progress[0] * 8);
            h.succeed();
        });
    }

    /** And for blast furnaces: iron, fuel, metal and slag of both are in the big one, the fuel spread out. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void blastFurnacesMergeSideways(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(5, 3, 5), b = a.offset(1, 0, 1);
        pillars(h, ModBlocks.BLAST_FURNACE_BRICKS.get(), a, b);
        h.runAfterDelay(5, () -> {
            for (BlockPos p : new BlockPos[] {a, b}) {
                BlastFurnaceBlockEntity be = h.getBlockEntity(p);
                h.assertTrue(be.parts().size() == 2, "1x1x2 furnace did not form");
                be.ownItems().setStack(IRON, new ItemStack(Items.IRON_INGOT, 7));
                be.ownItems().setStack(METAL, new ItemStack(ModItems.STEEL_INGOT.get(), 5));
                be.ownItems().setStack(SLAG, new ItemStack(ModItems.SLAG.get(), 3));
                Slots.insert(items(h, p, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 13), false);
            }
            pillars(h, ModBlocks.BLAST_FURNACE_BRICKS.get(), a.east(), a.south());
        });
        h.runAfterDelay(50, () -> {
            BlastFurnaceBlockEntity be = h.getBlockEntity(b.above());
            h.assertTrue(be.parts().size() == 8, "2x2x2 furnace did not form: " + be.parts().size() + " bricks");
            var view = items(h, b, Direction.UP);
            h.assertTrue(view.getAmountAsInt(IRON) == 14 && view.getAmountAsInt(METAL) == 10 && view.getAmountAsInt(SLAG) == 6, "iron " + view.getAmountAsInt(IRON)
                    + ", metal " + view.getAmountAsInt(METAL) + ", slag " + view.getAmountAsInt(SLAG) + ", expected 14, 10 and 6");
            fuelPerBrick(h, be, 26);
            h.succeed();
        });
    }

    /** Two vats with a different product each, joined: both can still be drained, unmixed and to the last drop. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 400)
    public static void joinedVatGivesUpBothProducts(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(4, 3, 5), mid = a.east(), b = a.east(2);
        for (BlockPos p : new BlockPos[] {a, b}) {
            burner(h, p.below(), SEETHING);
            h.setBlock(p, ModBlocks.FERMENTING_VAT.get());
        }
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, a, Direction.UP), 0, new ItemStack(Items.POTATO, 4), false);
            Slots.insert(items(h, b, Direction.UP), 0, new ItemStack(Items.APPLE, 4), false);
            Slots.fill(fluids(h, a, Direction.UP), water(250), false);
            Slots.fill(fluids(h, b, Direction.UP), water(250), false);
        });
        h.runAfterDelay(220, () -> {   // due near tick 160
            assertFluid(h, "first vat", Slots.fluid(fluids(h, a, Direction.UP), 1), ModFluids.HOOCH.source.get(), 250);
            assertFluid(h, "second vat", Slots.fluid(fluids(h, b, Direction.UP), 1), ModFluids.CIDER.source.get(), 250);
            h.setBlock(mid, ModBlocks.FERMENTING_VAT.get());
        });
        h.runAfterDelay(230, () -> {
            var view = fluids(h, mid, Direction.UP);
            h.assertTrue(Slots.capacity(view, 0) == 6000, "3x1x1 vat did not form");
            var shown = ((com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity) h.getBlockEntity(mid)).tankFluids(1);
            h.assertTrue(shown.size() == 2 && shown.stream().allMatch(f -> f.getAmount() == 250), "goggles and Jade show " + shown + ", expected 250 of each");
            Map<Fluid, Integer> out = new LinkedHashMap<>();
            for (int i = 0; i < 4; i++) {   // as a pump that takes whatever is there
                FluidStack got = Slots.drain(view, 10000, false);
                if (!got.isEmpty()) {
                    out.merge(got.getFluid(), got.getAmount(), Integer::sum);
                }
            }
            h.assertTrue(out.equals(Map.of(ModFluids.HOOCH.source.get(), 250, ModFluids.CIDER.source.get(), 250)), "drained " + out);
            h.succeed();
        });
    }

    /** Two distilling columns joined by a third between them: each level holds, and gives out, what both had. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void joinedColumnsKeepTheirFractions(PlaytestHelper h) {
        open(h);
        BlockPos a = new BlockPos(4, 3, 5), mid = a.east(), b = a.east(2);
        for (BlockPos p : new BlockPos[] {a, b}) {
            burner(h, p.below(), SEETHING);
            column(h, p, 3);
        }
        h.runAfterDelay(5, () -> {
            Slots.fill(fluids(h, a, Direction.NORTH), hooch(250), false);
            Slots.fill(fluids(h, b, Direction.NORTH), hooch(350), false);   // 100 too little for a batch
        });
        h.runAfterDelay(150, () -> {
            assertLevels(h, a, 0, 150, 100);
            assertLevels(h, b, 100, 150, 100);
            column(h, mid, 3);
        });
        h.runAfterDelay(170, () -> {
            h.assertTrue(((DistillingTankBlockEntity) h.getBlockEntity(mid)).size()[0] == 3, "3x1x3 column did not form");
            assertLevels(h, a, 100, 300, 200);
            assertFluid(h, "drained through the middle", Slots.drain(fluids(h, mid.above(), Direction.NORTH), 1000, false), Fluids.WATER, 300);
            assertLevels(h, a, 100, 0, 200);
            h.succeed();
        });
    }

    // ---- saving and loading

    /** Saved and loaded while it pours: tank, tap and target pick up where they were, and no fluid goes missing. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void tapPoursOnAfterReload(PlaytestHelper h) {
        open(h);
        BlockPos source = new BlockPos(4, 3, 5), tap = tapOnTank(h, source), target = tap.east();
        h.setBlock(target, ModBlocks.STEEL_TANK.get());
        int[] held = new int[1];
        h.runAfterDelay(30, () -> {
            held[0] = amount(h, target);
            h.assertTrue(held[0] > 0, "open tap poured nothing");
            BlockEntity before = h.getBlockEntity(tap);
            reload(h, source, target);
            h.assertTrue(h.getBlockEntity(tap) != before && amount(h, target) == held[0] && amount(h, source) == 4000 - held[0], "loaded with "
                    + amount(h, source) + " + " + amount(h, target) + " mB, saved " + (4000 - held[0]) + " + " + held[0]);
        });
        h.runAfterDelay(35, () -> h.succeedWhen(() -> {
            h.assertTrue(amount(h, target) >= held[0] + 500, "poured only " + (amount(h, target) - held[0]) + " mB since");
            h.assertTrue(amount(h, source) + amount(h, target) == 4000, amount(h, source) + " + " + amount(h, target) + " mB, not 4000");
        }));
    }

    /** A wellhead keeps its oil over a reload, and still pushes it out afterwards. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void wellheadKeepsItsOilOverAReload(PlaytestHelper h) {
        open(h);
        BlockPos well = new BlockPos(5, 3, 5);
        Fluid crude = ModFluids.CRUDE_OIL.source.get();
        h.setBlock(well, ModBlocks.WELLHEAD.get());
        h.runAfterDelay(5, () -> {
            wellhead(h, well).tank().fill(new FluidStack(crude, 1234), false);
            BlockEntity before = h.getBlockEntity(well);
            reload(h, well, well);
            h.assertTrue(h.getBlockEntity(well) != before, "not reloaded");
            assertFluid(h, "loaded wellhead", wellhead(h, well).tank().getFluid(), crude, 1234);
            h.setBlock(well.east(), ModBlocks.STEEL_TANK.get());
        });
        h.runAfterDelay(10, () -> h.succeedWhen(() -> {
            assertFluid(h, "tank beside it", Slots.fluid(fluids(h, well.east(), Direction.UP), 0), crude, 1234);
            h.assertTrue(wellhead(h, well).tank().isEmpty(), "the oil doubled");
        }));
    }

    /** A running engine is loaded running, with the fuel it had, and turns its shaft without being started again. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 300)
    public static void engineRunsOnAfterReload(PlaytestHelper h) {
        open(h);
        BlockPos out = new BlockPos(7, 3, 5), front = out.west();
        for (BlockPos p : new BlockPos[] {out, front}) {
            h.setBlock(p, ModBlocks.DIESEL_CRANKCASE.get().defaultBlockState()
                    .setValue(com.kragnoth.creativeengineering.content.engine.DieselCrankcaseBlock.HORIZONTAL_FACING, Direction.EAST));
            h.setBlock(p.above().south(), ModBlocks.DIESEL_CYLINDER.get().defaultBlockState()
                    .setValue(com.kragnoth.creativeengineering.content.engine.DieselCylinderBlock.FACING, Direction.SOUTH));
        }
        h.setBlock(out.north(), ModBlocks.STEEL_TANK.get());
        h.setBlock(out.east(), create("shaft").setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        int[] fuel = new int[1];
        h.runAfterDelay(2, () -> {
            Slots.fill(fluids(h, out.north(), Direction.UP), new FluidStack(ModFluids.CREOSOTE.get(), 4000), false);
            motor(h, front.west(), Direction.EAST);
        });
        h.runAfterDelay(80, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(out);
            h.assertTrue(e.isRunning() && e.cylinderCount() == 2, "engine did not start on two cylinders");
            h.setBlock(front.west(), Blocks.AIR);   // no starter and no tank: only what is saved can keep it going
            h.setBlock(out.north(), Blocks.AIR);
        });
        h.runAfterDelay(100, () -> {
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity before = h.getBlockEntity(out);
            fuel[0] = before.reservoirFluid().getAmount();
            reload(h, front, out);
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(out);
            h.assertTrue(e != before && e.isRunning() && fuel[0] > 0, "loaded engine: running " + e.isRunning() + ", saved with " + fuel[0] + " mB");
            assertFluid(h, "reservoir", e.reservoirFluid(), ModFluids.CREOSOTE.get(), fuel[0]);
        });
        h.runAfterDelay(200, () -> {   // past Create's own check of who turns what
            com.kragnoth.creativeengineering.content.engine.DieselEngineBlockEntity e = h.getBlockEntity(out);
            com.simibubi.create.content.kinetics.base.KineticBlockEntity shaft = h.getBlockEntity(out.east());
            h.assertTrue(e.isRunning() && e.cylinderCount() == 2 && e.calculateAddedStressCapacity() > 0, "running " + e.isRunning() + ", " + e.cylinderCount()
                    + " cylinders, " + e.calculateAddedStressCapacity() + " SU per RPM");
            h.assertTrue(Math.abs(shaft.getSpeed()) == 64, "output shaft turns at " + shaft.getSpeed());
            int now = e.reservoirFluid().getAmount();
            h.assertTrue(now < fuel[0] && now > fuel[0] - 100, "burnt " + (fuel[0] - now) + " mB in 5 s, expected about 20");
            h.succeed();
        });
    }

    /** A drive belt is still on both wheels after a reload, passes on a change of speed, and drops one belt when it goes. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void driveBeltSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos fly = new BlockPos(5, 2, 5), pulley = fly.above(4);
        BlockPos motor = beltRig(h, fly, pulley, fly.west(), Direction.EAST);
        h.runAfterDelay(3, () -> h.assertTrue(com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity.link(
                h.getLevel(), h.absolutePos(fly), h.absolutePos(pulley)), "belt refused"));
        h.runAfterDelay(15, () -> {
            Map<BlockPos, CompoundTag> tags = new LinkedHashMap<>();
            tags.put(fly, saved(h, fly));
            tags.put(pulley, saved(h, pulley));
            reload(h, tags);
            com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity a = h.getBlockEntity(fly), b = h.getBlockEntity(pulley);
            h.assertTrue(a.isChainedTo(h.absolutePos(pulley)) && b.isChainedTo(h.absolutePos(fly)), "the belt wasn't saved on both wheels");
        });
        h.runAfterDelay(20, () -> ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) h.getBlockEntity(motor)).generatedSpeed.setValue(32));
        h.runAfterDelay(80, () -> {   // past the wheels' own check of their partners
            com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity a = h.getBlockEntity(fly), b = h.getBlockEntity(pulley);
            h.assertTrue(Math.abs(a.getSpeed()) == 32 && b.getSpeed() == a.getSpeed() * 4, "flywheel " + a.getSpeed() + " rpm, pulley " + b.getSpeed() + " rpm");
            h.assertTrue(ground(h, ModItems.DRIVE_BELT.get()) == 0, "the belt fell off");
            h.destroyBlock(pulley);
        });
        h.runAfterDelay(140, () -> {
            h.assertTrue(ground(h, ModItems.DRIVE_BELT.get()) == 1, ground(h, ModItems.DRIVE_BELT.get()) + " belts dropped, expected 1");
            h.assertFalse(((com.kragnoth.creativeengineering.content.engine.BeltWheelBlockEntity) h.getBlockEntity(fly)).hasBelt(), "flywheel still has a belt");
            h.succeed();
        });
    }

    /** Oil on a machine is saved to the tick, and it still takes a quarter less stress after loading. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 200)
    public static void lubricationSurvivesReload(PlaytestHelper h) {
        open(h);
        BlockPos g = new BlockPos(4, 2, 3);
        pumpjack(h, g, 1, 2);
        float[] dry = new float[1];
        h.runAfterDelay(20, () -> {
            com.simibubi.create.content.kinetics.base.KineticBlockEntity be = h.getBlockEntity(g);
            dry[0] = be.getOrCreateNetwork().calculateStress();
            h.assertTrue(dry[0] > 0 && com.kragnoth.creativeengineering.content.petroleum.Lubrication.apply(be), "not lubricated, stress " + dry[0]);
            long left = com.kragnoth.creativeengineering.content.petroleum.Lubrication.remaining(be);
            reload(h, g, g);
            com.simibubi.create.content.kinetics.base.KineticBlockEntity now = h.getBlockEntity(g);
            h.assertTrue(now != be && left > 0 && com.kragnoth.creativeengineering.content.petroleum.Lubrication.remaining(now) == left, "loaded with "
                    + com.kragnoth.creativeengineering.content.petroleum.Lubrication.remaining(now) + " ticks of oil, saved with " + left);
        });
        h.runAfterDelay(60, () -> {
            com.simibubi.create.content.kinetics.base.KineticBlockEntity be = h.getBlockEntity(g);
            float oiled = be.getOrCreateNetwork().calculateStress();
            h.assertTrue(Math.abs(oiled - dry[0] * 0.75F) < 0.01F, "stress " + dry[0] + " dry, " + oiled + " oiled and loaded");
            h.succeed();
        });
    }

    private static net.minecraft.world.item.context.UseOnContext clickOn(PlaytestHelper h, Player player, BlockPos at, Direction face) {
        BlockPos on = h.absolutePos(at);
        return new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on).relative(face, 0.5), face, on, false));
    }

    /** Create's brackets go on a Steel Pipe, reach its model data, and come off again with the wrench. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void steelPipeTakesBrackets(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(4, 3, 4);
        h.setBlock(p, steelPipe(Direction.NORTH, Direction.SOUTH));
        h.runAfterDelay(3, () -> {
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(create("wooden_bracket").getBlock()));
            player.getMainHandItem().useOn(clickOn(h, player, p, Direction.UP));
            com.simibubi.create.foundation.blockEntity.SmartBlockEntity be = h.getBlockEntity(p);
            var data = com.simibubi.create.content.fluids.PipeModelData.of(be);
            h.assertTrue(data != null && data.bracket() != null, "no bracket on the pipe");
            h.assertTrue(player.getMainHandItem().isEmpty(), "the bracket wasn't used up");
            var context = clickOn(h, player, p, Direction.UP);
            var pipe = (com.kragnoth.creativeengineering.content.storage.SteelPipeBlock) ModBlocks.STEEL_PIPE.get();
            h.assertTrue(pipe.onWrenched(h.getBlockState(p), context).consumesAction(), "the wrench did nothing");
            h.assertTrue(com.simibubi.create.content.fluids.PipeModelData.of(be).bracket() == null, "the bracket is still on");
            h.assertTrue(player.getInventory().countItem(create("wooden_bracket").getBlock().asItem()) == 1, "the bracket wasn't handed back");
            h.assertBlockPresent(ModBlocks.STEEL_PIPE.get(), p);
            h.assertFalse(pipe.onWrenched(h.getBlockState(p), clickOn(h, player, p, Direction.UP)).consumesAction(), "the wrench makes glass");
            h.succeed();
        });
    }

    /** Clicking the top of a 2x2 steel tank places the whole next layer, as Create's tank does. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 60)
    public static void steelTankPlacesWholeLayer(PlaytestHelper h) {
        open(h);
        BlockPos base = new BlockPos(4, 2, 4);
        BlockPos.betweenClosed(base, base.offset(1, 0, 1)).forEach(p -> h.setBlock(p.immutable(), ModBlocks.STEEL_TANK.get()));
        h.runAfterDelay(5, () -> {
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STEEL_TANK.get(), 8));
            player.getMainHandItem().useOn(clickOn(h, player, base.offset(1, 0, 1), Direction.UP));
            BlockPos.betweenClosed(base.above(), base.offset(1, 1, 1)).forEach(p -> h.assertBlockPresent(ModBlocks.STEEL_TANK.get(), p.immutable()));
            h.assertTrue(player.getMainHandItem().getCount() == 4, "used " + (8 - player.getMainHandItem().getCount()) + " tanks, expected 4");
            h.succeed();
        });
    }

    /** A steam engine takes a steel tank as its boiler, and contraptions carry one as a tank with its fluid. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void steelTankIsABoilerAndRides(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(4, 3, 4);
        h.setBlock(p, ModBlocks.STEEL_TANK.get());
        h.setBlock(p.above(), create("steam_engine").setValue(BlockStateProperties.ATTACH_FACE,
                net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        h.runAfterDelay(5, () -> {
            com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity engine = h.getBlockEntity(p.above());
            h.assertTrue(engine.isValid() && engine.getTank() == h.getBlockEntity(p), "the engine doesn't take the tank");
            h.setBlock(p.above(), Blocks.AIR);
        });
        h.runAfterDelay(15, () -> {
            h.assertTrue(Slots.fill(fluids(h, p, Direction.UP), water(3000), false) == 3000, "tank refused water");
            BlockState state = h.getBlockState(p);
            var type = com.simibubi.create.api.contraption.storage.fluid.MountedFluidStorageType.REGISTRY.get(state.getBlock());
            h.assertTrue(type != null && type.mount(h.getLevel(), state, h.absolutePos(p), h.getBlockEntity(p)) != null, "a contraption carries no fluid");
            h.assertTrue(com.simibubi.create.api.behaviour.movement.MovementBehaviour.REGISTRY.get(state.getBlock()) != null, "no movement behaviour");
            h.succeed();
        });
    }

    /**
     * A goggle line's arguments, or null if it isn't shown. It is asked of a client's copy of the block, which knows only what
     * the update packet holds; the copy takes the block's place, so nothing after this can rely on what was in it.
     */
    private static Object[] goggleLine(PlaytestHelper h, BlockPos at, String key) {
        BlockEntity server = h.getBlockEntity(at);
        CompoundTag packet = server.getUpdateTag(h.getLevel().registryAccess());
        BlockEntity client = server.getType().create(server.getBlockPos(), server.getBlockState());
        client.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), packet));
        h.getLevel().removeBlockEntity(server.getBlockPos());
        h.getLevel().setBlockEntity(client);
        java.util.List<net.minecraft.network.chat.Component> tooltip = new java.util.ArrayList<>();
        ((com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation) client).addToGoggleTooltip(tooltip, false);
        for (var line : tooltip) {
            for (var part : line.getSiblings()) {
                if (part.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals(key)) {
                    return t.getArgs();
                }
            }
        }
        return null;
    }

    /** The goggles count a blast furnace's busy slots, and say so when the iron has no fuel. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void blastFurnaceGogglesKnowItsSlots(PlaytestHelper h) {
        open(h);
        BlockPos fuelled = new BlockPos(3, 3, 5), starved = new BlockPos(7, 3, 5);
        for (BlockPos p : new BlockPos[] {fuelled, starved}) {
            burner(h, p.below());
            h.setBlock(p, ModBlocks.BLAST_FURNACE_BRICKS.get());
        }
        h.runAfterDelay(5, () -> {
            Slots.insert(items(h, fuelled, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 8), false);
            Slots.insert(items(h, fuelled, Direction.UP), FUEL, new ItemStack(ModItems.COAL_COKE.get(), 8), false);
            Slots.insert(items(h, starved, Direction.UP), IRON, new ItemStack(Items.IRON_INGOT, 8), false);
        });
        h.runAfterDelay(60, () -> {
            String slots = "creativeengineering.blast_furnace.slots", noFuel = "creativeengineering.blast_furnace.blocker.no_fuel";
            int busy = ((BlastFurnaceBlockEntity) h.getBlockEntity(fuelled)).slotUse()[0];
            Object[] shown = goggleLine(h, fuelled, slots);
            h.assertTrue(busy > 0 && shown[0].equals(busy), "goggles show " + shown[0] + " busy slots of " + busy);
            h.assertTrue(goggleLine(h, starved, noFuel) != null, "goggles don't say that there is no fuel");
            h.succeed();
        });
    }

    /** The goggles count a coke oven's busy slots. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 120)
    public static void cokeOvenGogglesKnowItsSlots(PlaytestHelper h) {
        open(h);
        BlockPos p = new BlockPos(5, 3, 5);
        burner(h, p.below());
        h.setBlock(p, ModBlocks.COKE_OVEN_BRICKS.get());
        h.runAfterDelay(5, () -> Slots.insert(items(h, p, Direction.UP), 0, new ItemStack(Items.COAL, 16), false));
        h.runAfterDelay(60, () -> {
            int busy = ((CokeOvenBlockEntity) h.getBlockEntity(p)).slotUse()[0];
            Object[] shown = goggleLine(h, p, "creativeengineering.coke_oven.slots");
            h.assertTrue(busy > 0 && shown[0].equals(busy), "goggles show " + shown[0] + " busy slots of " + busy);
            h.succeed();
        });
    }
}
