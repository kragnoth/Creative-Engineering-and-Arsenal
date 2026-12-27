package com.kragnoth.creativeengineering.content.blastfurnace;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import com.kragnoth.creativeengineering.content.shared.MachineItems;
import com.kragnoth.creativeengineering.content.shared.MachineRecipes;
import com.kragnoth.creativeengineering.registry.ModBlockEntities;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.kragnoth.creativeengineering.util.Slots;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * One Blast Furnace Brick (docs/steelworks-spec.md 4). Bricks stack like Create's fluid tanks (1-3 wide, 1-6 tall).
 * Like the coke oven, each brick keeps its own items: input (iron), fuel, metal out, slag out, plus two smelting slots.
 *
 * <ul>
 *   <li>Heat: at least one heated Blaze Burner under the bottom layer (passive heat is not enough). Speed is the
 *       average over the footprint: heated x1, superheated x2.</li>
 *   <li>Air blast: encased fans next to the bottom layer, blowing in. With none, iron becomes cast iron; with any,
 *       steel. Each fan past the first adds +25% speed (4 counted).</li>
 *   <li>Fuel: each item burns its recipe's iron units of fuel, from the data map blast_furnace_fuel
 *       (coke 2, charcoal 1, coal 0.5). It is split evenly over the bricks (Kragnoth, 2026-12-25): inserts spread it,
 *       each item is burnt from the fullest brick, and {@link #levelFuel} evens it out after bricks joined. Any fuel or
 *       part-used item in the furnace can smelt any brick's iron. Superheating saves up to a third: {@link #fuelSaving}.</li>
 *   <li>Slag: a bonus. When its slot is full, new slag is voided; it never stops the furnace.</li>
 * </ul>
 */
public class BlastFurnaceBlockEntity extends SmartBlockEntity implements IMultiBlockEntityContainer.Inventory, IHaveGoggleInformation,
        com.kragnoth.creativeengineering.content.shared.MachineReadout {
    public static final int MAX_WIDTH = 3;
    public static final int MAX_HEIGHT = 6;
    public static final int WORK_SLOTS = 2;
    public static final int IN = 0, FUEL = 1, METAL = 2, SLAG = 3;
    private static final int CHECK_TICKS = 20;
    /** Fuel units are floats: this much short still counts as paid. */
    private static final float ROUNDING = 1e-3F;
    /** Part of its fuel a fully superheated furnace saves (heat 2 on average; a lit burner everywhere is heat 1 and saves none). */
    private static final float SUPERHEATED_SAVING = 1 / 3F;

    protected BlockPos controller;
    protected BlockPos lastKnownPos;
    protected boolean updateConnectivity;
    protected int width = 1;
    protected int height = 1;

    protected final MachineItems own = new MachineItems(4, this::setChanged) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            super.onContentsChanged(index, previousContents);
            if (index == METAL) {
                outputChanged();
            }
        }
    };
    protected final MachineItems work = new MachineItems(WORK_SLOTS, 1, this::setChanged);
    protected final float[] progress = new float[WORK_SLOTS];
    protected float fuelCredit;

    // controller only
    protected float heat;
    protected int fans;
    protected int checkTimer;
    /** For the goggles: the update packet has no items, so the client can't tell these by itself. */
    private int shownBusy;
    private boolean shownStarved;
    /** Tick (and iron units) of the last start that failed for lack of fuel: the other bricks needn't count again. */
    private long starvedAt = -1;
    private float starvedUnits;

    private final BlastFurnaceAutomation automation = new BlastFurnaceAutomation(this);

    public BlastFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(this).setInsertionHandler((t, side, simulate) -> {
            ItemStack rest = Slots.insert(automation, IN, t.stack, simulate);
            return rest.getCount() == t.stack.getCount() ? Slots.insert(automation, FUEL, t.stack, simulate) : rest;
        }));
    }

    // ------------------------------------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (lastKnownPos == null) {
            lastKnownPos = getBlockPos();
        } else if (!lastKnownPos.equals(worldPosition)) {
            removeController(true);
            lastKnownPos = worldPosition;
            return;
        }
        if (updateConnectivity) {
            updateConnectivity = false;
            if (level != null && !level.isClientSide() && isController()) {
                ConnectivityHandler.formMulti(this);
            }
        }
        if (level == null || level.isClientSide()) {
            return;
        }
        if (isController() && ++checkTimer >= CHECK_TICKS) {
            checkTimer = 0;
            refreshHeatAndAir();
            refreshWorking();
            levelFuel();
        }
        BlastFurnaceBlockEntity c = getControllerBE();
        if (c != null && c.heat > 0) {
            smelt(c);
        }
    }

    private void smelt(BlastFurnaceBlockEntity c) {
        float speed = c.speed();
        boolean air = c.fans > 0;
        for (int i = 0; i < WORK_SLOTS; i++) {
            if (work.getStack(i).isEmpty()) {
                ItemStack in = own.getStack(IN);
                Optional<RecipeHolder<BlastSmeltingRecipe>> r = recipeFor(in);
                if (r.isEmpty() || !payFuel(c, c.fuelCost(r.get().value()))) {
                    continue;
                }
                work.setStack(i, own.takeStack(IN, 1));
                progress[i] = 0;
            }
            Optional<RecipeHolder<BlastSmeltingRecipe>> r = recipeFor(work.getStack(i));
            if (r.isEmpty()) {
                if (own.insertStack(METAL, work.getStack(i), true).isEmpty()) {
                    own.insertStack(METAL, work.takeStack(i, 1), false);
                }
                continue;
            }
            BlastSmeltingRecipe recipe = r.get().value();
            progress[i] = Math.min(progress[i] + speed, recipe.time());
            if (progress[i] < recipe.time()) {
                continue;
            }
            ItemStack result = recipe.result(air);
            if (!own.insertStack(METAL, result, true).isEmpty()) {
                continue; // metal output full: this slot waits
            }
            own.insertStack(METAL, result, false);
            if (recipe.slagChance() > 0 && level.getRandom().nextFloat() < recipe.slagChance()) {
                own.insertStack(SLAG, new ItemStack(ModItems.SLAG.get()), false); // full slag slot: voided
            }
            work.setStack(i, ItemStack.EMPTY);
            progress[i] = 0;
        }
    }

    /**
     * Pays {@code units} from the whole furnace: what is left of items already burnt first, in whatever brick, then new
     * items, each from the brick that has most. Burns nothing if there isn't enough for this iron.
     */
    private boolean payFuel(BlastFurnaceBlockEntity c, float units) {
        if (c.starvedAt == level.getGameTime() && units >= c.starvedUnits) {
            return false;
        }
        List<BlastFurnaceBlockEntity> ps = parts();
        // full slots: no more can be added, so fuel too weak to pay in one go (packs) must be burnt bit by bit
        boolean full = ps.stream().allMatch(p -> p.own.getStack(FUEL).getCount() >= p.own.getStack(FUEL).getMaxStackSize());
        if (fuelUnits(ps) < units - ROUNDING && !full) {
            c.starvedAt = level.getGameTime();
            c.starvedUnits = units;
            return false;
        }
        float credit = 0;
        for (BlastFurnaceBlockEntity p : ps) {
            credit += p.fuelCredit;
        }
        while (credit < units - ROUNDING) {
            BlastFurnaceBlockEntity from = null;
            int most = 0;
            for (BlastFurnaceBlockEntity p : ps) {
                ItemStack fuel = p.own.getStack(FUEL);
                if (BlastFuel.unitsOf(fuel) > 0 && (fuel.getCount() > most || fuel.getCount() == most && p == this)) {
                    from = p;
                    most = fuel.getCount();
                }
            }
            if (from == null) {
                return false;
            }
            float per = BlastFuel.unitsOf(from.own.getStack(FUEL));
            from.own.takeStack(FUEL, 1);
            fuelCredit += per;
            credit += per;
        }
        float left = units - takeCredit(units);
        for (BlastFurnaceBlockEntity p : ps) {
            if (left > 0) {
                left -= p.takeCredit(left);
            }
        }
        return true;
    }

    private float takeCredit(float most) {
        float t = Math.min(fuelCredit, most);
        if (t > 0) {
            fuelCredit -= t;
            setChanged();
        }
        return Math.max(0, t);
    }

    /** Iron units these bricks can still smelt: fuel items and what is left of burnt ones. */
    private static float fuelUnits(List<BlastFurnaceBlockEntity> ps) {
        float n = 0;
        for (BlastFurnaceBlockEntity p : ps) {
            ItemStack fuel = p.own.getStack(FUEL);
            n += p.fuelCredit + fuel.getCount() * BlastFuel.unitsOf(fuel);
        }
        return n;
    }

    /**
     * Controller: evens the fuel out over the bricks, one more each in the first few when it doesn't divide. Only needed
     * after bricks joined or something put fuel into one of them directly. Two furnaces with different fuels can become
     * one: a slot holds one kind, so then the first kind is spread over its own and the empty bricks.
     */
    private void levelFuel() {
        ItemResource kind = automation.getResource(FUEL);
        if (kind.isEmpty()) {
            return;
        }
        List<BlastFurnaceBlockEntity> ps = new ArrayList<>();
        int sum = 0, least = Integer.MAX_VALUE, most = 0;
        for (BlastFurnaceBlockEntity p : parts()) {
            ItemStack fuel = p.own.getStack(FUEL);
            if (fuel.isEmpty() || kind.matches(fuel)) {
                ps.add(p);
                sum += fuel.getCount();
                least = Math.min(least, fuel.getCount());
                most = Math.max(most, fuel.getCount());
            }
        }
        if (most - least <= 1) {
            return;
        }
        int each = sum / ps.size(), extra = sum % ps.size();
        for (BlastFurnaceBlockEntity p : ps) {
            int n = each + (extra-- > 0 ? 1 : 0);
            if (p.own.getStack(FUEL).getCount() != n) {
                p.own.setStack(FUEL, n == 0 ? ItemStack.EMPTY : kind.toStack(n));
            }
        }
    }

    /** Heat (passive doesn't count) averaged over the footprint, and fans blowing into the bottom layer. */
    protected void refreshHeatAndAir() {
        float oldHeat = heat, total = 0;
        int oldFans = fans;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos below = worldPosition.offset(x, -1, z);
                float h = BoilerHeater.findHeat(level, below, level.getBlockState(below));
                total += h >= 1 ? h : 0;
            }
        }
        heat = total / (width * width);
        int n = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos p = worldPosition.offset(x, 0, z);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos side = p.relative(d);
                    if (level.getBlockEntity(side) instanceof EncasedFanBlockEntity fan
                            && fan.getAirFlowDirection() == d.getOpposite()) {
                        n++;
                    }
                }
            }
        }
        fans = n;
        if (heat != oldHeat || fans != oldFans) {
            sendData(); // LIT / WORKING are set right after, in refreshWorking()
        }
    }

    /** Effective speed: heat x air bonus (+25% per fan after the first, up to 4 fans). */
    public float speed() {
        BlastFurnaceBlockEntity c = getControllerBE();
        if (c == null || c.heat <= 0) {
            return 0;
        }
        return c.heat * (c.fans <= 1 ? 1F : 1F + 0.25F * (Math.min(c.fans, 4) - 1));
    }

    /** Hot blast (Kragnoth, 2026-12-25): the part of its fuel this furnace saves, rising evenly with its average heat past a lit burner's. */
    public float fuelSaving() {
        BlastFurnaceBlockEntity c = getControllerBE();
        return c == null ? 0 : SUPERHEATED_SAVING * Math.clamp(c.heat - 1, 0F, 1F);
    }

    /** Fuel units one iron takes at the heat the furnace has now; paid when the iron starts. */
    private float fuelCost(BlastSmeltingRecipe r) {
        return r.ironUnits() * (1 - fuelSaving());
    }

    public int fans() {
        BlastFurnaceBlockEntity c = getControllerBE();
        return c == null ? 0 : c.fans;
    }

    protected void refreshWorking() {
        boolean busy = false;
        if (heat > 0) {
            outer:
            for (BlastFurnaceBlockEntity p : parts()) {
                for (int i = 0; i < WORK_SLOTS; i++) {
                    if (!p.work.getStack(i).isEmpty()) {
                        busy = true;
                        break outer;
                    }
                }
            }
        }
        boolean w = busy;
        forEachPart(p -> {
            p.setState(BlastFurnaceBlock.WORKING, w);
            p.setState(BlastFurnaceBlock.LIT, heat > 0);
        });
        int slots = slotUse()[0];
        boolean starved = heat > 0 && automationBlocker(List.of()) != null;
        if (slots != shownBusy || starved != shownStarved) {
            shownBusy = slots;
            shownStarved = starved;
            sendData();
        }
    }

    private void setState(net.minecraft.world.level.block.state.properties.BooleanProperty prop, boolean value) {
        BlockState st = getBlockState();
        if (st.hasProperty(prop) && st.getValue(prop) != value) {
            level.setBlock(worldPosition, st.setValue(prop, value), Block.UPDATE_CLIENTS);
        }
    }

    private final RecipeManager.CachedCheck<SingleRecipeInput, BlastSmeltingRecipe> lastRecipe = RecipeManager.createCheck(ModRecipes.BLAST_SMELTING_TYPE.get());

    protected Optional<RecipeHolder<BlastSmeltingRecipe>> recipeFor(ItemStack stack) {
        return MachineRecipes.find(level, ModRecipes.BLAST_SMELTING_TYPE.get(), new SingleRecipeInput(stack), lastRecipe);
    }

    // ------------------------------------------------------------------------------------------------ parts & views

    public List<BlastFurnaceBlockEntity> parts() {
        BlastFurnaceBlockEntity c = getControllerBE();
        List<BlastFurnaceBlockEntity> out = new ArrayList<>();
        if (c == null || level == null) {
            out.add(this);
            return out;
        }
        for (int y = 0; y < c.height; y++) {
            for (int x = 0; x < c.width; x++) {
                for (int z = 0; z < c.width; z++) {
                    BlastFurnaceBlockEntity p = ConnectivityHandler.partAt(ModBlockEntities.BLAST_FURNACE.get(), level,
                            c.worldPosition.offset(x, y, z));
                    if (p != null) {
                        out.add(p);
                    }
                }
            }
        }
        return out;
    }

    private void forEachPart(java.util.function.Consumer<BlastFurnaceBlockEntity> action) {
        parts().forEach(action);
    }

    public MachineItems ownItems() {
        return own;
    }

    public MachineItems workItems() {
        return work;
    }

    public void resetProgress() {
        Arrays.fill(progress, 0F);
        setChanged();
    }

    public ResourceHandler<ItemResource> automationItems() {
        return automation;
    }

    public int[] slotUse() {
        int busy = 0;
        List<BlastFurnaceBlockEntity> ps = parts();
        for (BlastFurnaceBlockEntity p : ps) {
            for (int i = 0; i < WORK_SLOTS; i++) {
                if (!p.work.getStack(i).isEmpty()) {
                    busy++;
                }
            }
        }
        return new int[]{busy, ps.size() * WORK_SLOTS};
    }

    public float averageProgress() {
        float sum = 0;
        int n = 0;
        for (BlastFurnaceBlockEntity p : parts()) {
            for (int i = 0; i < WORK_SLOTS; i++) {
                ItemStack s = p.work.getStack(i);
                int t = s.isEmpty() ? 0 : p.recipeFor(s).map(r -> r.value().time()).orElse(0);
                if (t > 0) {
                    sum += Math.min(1F, p.progress[i] / t);
                    n++;
                }
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    /** Why this furnace can't make {@code expectedOutputs} now, or null (goggles, Jade, Tarbound T7). */
    @Nullable
    public Component automationBlocker(List<ItemStack> expectedOutputs) {
        BlastFurnaceBlockEntity c = getControllerBE();
        if (c == null || c.heat <= 0) {
            return Component.translatable("creativeengineering.blast_furnace.blocker.no_heat");
        }
        boolean wantsSteel = expectedOutputs.stream().anyMatch(s -> s.is(ModItems.STEEL_INGOT.get()));
        if (wantsSteel && c.fans == 0) {
            return Component.translatable("creativeengineering.blast_furnace.blocker.no_air");
        }
        ItemResource iron = automation.getResource(IN);
        float fuel = iron.isEmpty() ? 0 : fuelUnits(parts());
        if (!iron.isEmpty() && (fuel <= 0 || fuel < recipeFor(iron.toStack()).map(r -> c.fuelCost(r.value())).orElse(0F) - ROUNDING)) {
            return Component.translatable("creativeengineering.blast_furnace.blocker.no_fuel");
        }
        return null;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        BlastFurnaceBlockEntity c = getControllerBE();
        if (c == null) {
            return false;
        }
        tooltip.add(Component.literal("    ").append(Component.translatable("block.creativeengineering.blast_furnace_bricks")));
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.coke_oven.size", c.width, c.width, c.height)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.blast_furnace.air." + (c.fans > 0 ? "on" : "off"), c.fans)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.blast_furnace.speed", String.format("%.2f", speed()))).withStyle(ChatFormatting.GRAY));
        if (fuelSaving() > 0) {
            tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.blast_furnace.saving", Math.round(fuelSaving() * 100))).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.blast_furnace.slots", c.shownBusy, c.parts().size() * WORK_SLOTS)).withStyle(ChatFormatting.GRAY));
        Component b = c.heat > 0 && c.shownStarved ? Component.translatable("creativeengineering.blast_furnace.blocker.no_fuel") : automationBlocker(List.of());
        if (b != null) {
            tooltip.add(Component.literal("     ").append(b).withStyle(ChatFormatting.RED));
        }
        return true;
    }

    @Override
    public Component readoutStatus() {
        return com.kragnoth.creativeengineering.content.shared.MachineReadout.status(automationBlocker(List.of()), slotUse()[0] > 0);
    }

    @Override
    public Float readoutProgress() {
        return slotUse()[0] > 0 ? averageProgress() : null;
    }

    @Override
    public int readoutOutput() {
        return automation.getAmountAsInt(METAL);
    }

    // ------------------------------------------------------------------------------------------------ multiblock

    /** The comparator signal is the whole machine's: tells the comparators beside every brick, not just this one's. */
    private void outputChanged() {
        if (level == null || level.isClientSide()) {
            return;
        }
        for (BlastFurnaceBlockEntity p : parts()) {
            level.updateNeighbourForOutputSignal(p.worldPosition, p.getBlockState().getBlock());
        }
    }

    /** Block broken or replaced: drops this brick's own items; the block entity goes before the split so it isn't counted. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null || level.isClientSide()) {
            return;
        }
        if (fuelCredit > 0) {   // the rest of an item that's burning: the other bricks go on using it
            for (BlastFurnaceBlockEntity p : parts()) {
                if (p != this) {
                    p.fuelCredit += fuelCredit;
                    fuelCredit = 0;
                    p.setChanged();
                    break;
                }
            }
        }
        own.dropAll(level, pos);
        work.dropAll(level, pos);
        level.removeBlockEntity(pos);
        ConnectivityHandler.splitMulti(this);
    }

    public void updateConnectivitySoon() {
        updateConnectivity = true;
    }

    @Override
    public boolean isController() {
        return controller == null || worldPosition.equals(controller);
    }

    @Override
    @SuppressWarnings("unchecked")
    public BlastFurnaceBlockEntity getControllerBE() {
        if (isController()) {
            return this;
        }
        return level != null && level.getBlockEntity(controller) instanceof BlastFurnaceBlockEntity c ? c : null;
    }

    @Override
    public BlockPos getController() {
        return isController() ? worldPosition : controller;
    }

    @Override
    public void setController(BlockPos controller) {
        if (level != null && level.isClientSide() && !isVirtual()) {
            return;
        }
        if (controller.equals(this.controller)) {
            return;
        }
        this.controller = controller;
        invalidateCapabilities();
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level == null || level.isClientSide()) {
            return;
        }
        updateConnectivity = true;
        controller = null;
        width = 1;
        height = 1;
        checkTimer = CHECK_TICKS;   // its heat and air may be from an earlier shape
        invalidateCapabilities();
        setChanged();
        sendData();
    }

    @Override public BlockPos getLastKnownPos() { return lastKnownPos; }
    @Override public void preventConnectivityUpdate() { updateConnectivity = false; }

    @Override
    public void notifyMultiUpdated() {
        invalidateCapabilities();
        checkTimer = CHECK_TICKS;
        setChanged();
        outputChanged();
        sendData();
    }

    @Override public Direction.Axis getMainConnectionAxis() { return Direction.Axis.Y; }
    @Override public int getMaxLength(Direction.Axis longAxis, int width) { return MAX_HEIGHT; }
    @Override public int getMaxWidth() { return MAX_WIDTH; }
    @Override public int getHeight() { return height; }
    @Override public void setHeight(int height) { this.height = height; }
    @Override public int getWidth() { return width; }
    @Override public void setWidth(int width) { this.width = width; }
    @Override public boolean hasInventory() { return true; }

    @Override
    protected void write(ValueOutput tag, boolean clientPacket) {
        if (updateConnectivity) {
            tag.putBoolean("Uninitialized", true);
        }
        if (lastKnownPos != null) {
            tag.store("LastKnownPos", BlockPos.CODEC, lastKnownPos);
        }
        if (!isController()) {
            tag.store("Controller", BlockPos.CODEC, controller);
        } else {
            tag.putInt("Width", width);
            tag.putInt("Height", height);
            tag.putFloat("Heat", heat);
            tag.putInt("Fans", fans);
            if (clientPacket) {
                tag.putInt("Busy", shownBusy);
                tag.putBoolean("Starved", shownStarved);
            }
        }
        if (!clientPacket) {
            own.serialize(tag.child("Items"));
            work.serialize(tag.child("Work"));
            tag.putFloat("FuelCredit", fuelCredit);
            for (int i = 0; i < WORK_SLOTS; i++) {
                tag.putFloat("Progress" + i, progress[i]);
            }
        }
        super.write(tag, clientPacket);
    }

    @Override
    protected void read(ValueInput tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        updateConnectivity = tag.getBooleanOr("Uninitialized", false);
        lastKnownPos = tag.read("LastKnownPos", BlockPos.CODEC).orElse(null);
        BlockPos oldController = controller;
        controller = tag.read("Controller", BlockPos.CODEC).orElse(null);
        if (clientPacket) {
            com.kragnoth.creativeengineering.content.shared.CTRefresh.onClientController(this, oldController, controller);
        }
        if (isController()) {
            width = Math.max(1, tag.getIntOr("Width", 0));
            height = Math.max(1, tag.getIntOr("Height", 0));
            heat = tag.getFloatOr("Heat", 0f);
            fans = tag.getIntOr("Fans", 0);
            shownBusy = tag.getIntOr("Busy", 0);
            shownStarved = tag.getBooleanOr("Starved", false);
        }
        if (!clientPacket) {
            own.deserialize(tag.childOrEmpty("Items"));
            work.deserialize(tag.childOrEmpty("Work"));
            fuelCredit = tag.getFloatOr("FuelCredit", 0f);
            for (int i = 0; i < WORK_SLOTS; i++) {
                progress[i] = tag.getFloatOr("Progress" + i, 0f);
            }
        }
    }
}
