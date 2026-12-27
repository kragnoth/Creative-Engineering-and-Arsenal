package com.kragnoth.creativeengineering.content.fermenting;

import com.kragnoth.creativeengineering.content.shared.MachineItems;
import com.kragnoth.creativeengineering.content.shared.MachineReadout;
import com.kragnoth.creativeengineering.content.shared.MachineRecipes;
import com.kragnoth.creativeengineering.content.shared.MachineTank;
import com.kragnoth.creativeengineering.content.shared.RunningBatch;
import com.kragnoth.creativeengineering.registry.ModBlocks;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.kragnoth.creativeengineering.util.Slots;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * One Fermenting Vat block (docs/fermentation-spec.md). Any box of vats 1..3 wide and 1..4 tall forms one vat (own
 * flood-fill forming, like the blast furnace); the min corner is the controller and runs it.
 * <ul>
 *   <li>Storage stays in each block (nothing to merge or lose when a vat is split): one ingredient slot, an input tank
 *       and a product tank. Automation and buckets see the whole vat as one: 1 item slot (insert) and 2 tanks
 *       (0 = input, fill only; 1 = product, drain only), the same from every side.</li>
 *   <li>Heat under the bottom layer, averaged over the footprint: none 0, passive (campfire, smouldering Blaze Burner)
 *       x1, lit Blaze Burner x2, superheated x3. Needs some heat to work.</li>
 *   <li>Batches: one recipe at a time, run as many times at once as the vat has blocks (and ingredients allow). A
 *       running batch survives any change of shape: see {@link RunningBatch} and {@link #joinBatches}.</li>
 * </ul>
 */
public class FermentingVatBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, MachineReadout,
        com.kragnoth.creativeengineering.content.shared.FormedTank {
    public static final int MAX_WIDTH = 3, MAX_HEIGHT = 4, TANK_PER_BLOCK = 2000;
    private static final int CHECK_TICKS = 20;

    @Nullable protected BlockPos controller;
    protected int sx = 1, sy = 1, sz = 1;
    protected boolean recheck = true;

    protected final MachineItems slot = new MachineItems(1, this::contentsChanged);
    protected final MachineTank input = new MachineTank(TANK_PER_BLOCK, this::contentsChanged);
    protected final MachineTank product = new MachineTank(TANK_PER_BLOCK, this::contentsChanged);

    // controller only
    protected final RunningBatch batch = new RunningBatch();
    protected float speed;
    protected int checkTimer;
    private boolean shownRunning;

    private final VatItems items = new VatItems();
    private final VatFluids fluids = new VatFluids();

    public FermentingVatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new DirectBeltInputBehaviour(this).setInsertionHandler((t, side, sim) -> Slots.insert(items, 0, t.stack, sim)));
    }

    private void contentsChanged() {
        setChanged();
        sendData();
    }

    /** Block broken or replaced: drops what only this block holds (its fluid is lost, as before). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !level.isClientSide()) {
            dropContents(pos);
            passOnBatch();
        }
    }

    /** Called on a block that is going: a neighbour carries on with the batch, or keeps it until the shape is whole again. */
    private void passOnBatch() {
        for (Direction d : RunningBatch.HEIRS) {
            BlockPos n = worldPosition.relative(d);
            if (level.isLoaded(n) && level.getBlockEntity(n) instanceof FermentingVatBlockEntity o && o.batch.canTake(batch)) {
                o.batch.take(batch);
                o.setChanged();
                return;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ forming

    public void requestRecheck() {
        recheck = true;
    }

    public boolean isController() {
        return worldPosition.equals(controller);
    }

    @Nullable
    public FermentingVatBlockEntity controllerBE() {
        if (controller == null || level == null) {
            return null;
        }
        if (isController()) {
            return this;
        }
        return level.getBlockEntity(controller) instanceof FermentingVatBlockEntity c && c.isController() ? c : null;
    }

    public List<FermentingVatBlockEntity> members() {
        FermentingVatBlockEntity c = controllerBE();
        List<FermentingVatBlockEntity> out = new ArrayList<>();
        if (c == null) {
            out.add(this);
            return out;
        }
        for (int x = 0; x < c.sx; x++) {
            for (int y = 0; y < c.sy; y++) {
                for (int z = 0; z < c.sz; z++) {
                    if (level.getBlockEntity(c.worldPosition.offset(x, y, z)) instanceof FermentingVatBlockEntity m) {
                        out.add(m);
                    }
                }
            }
        }
        return out;
    }

    private void checkStructure() {
        Block vat = ModBlocks.FERMENTING_VAT.get();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(worldPosition);
        seen.add(worldPosition);
        int cap = MAX_WIDTH * MAX_WIDTH * MAX_HEIGHT;
        boolean tooBig = false;
        while (!queue.isEmpty() && !tooBig) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) {
                    continue;
                }
                if (!isVirtual() && !level.isLoaded(n)) {
                    return;
                }
                if (level.getBlockState(n).is(vat)) {
                    seen.add(n);
                    queue.add(n);
                    if (seen.size() > cap) {
                        tooBig = true;
                        break;
                    }
                }
            }
        }
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        List<FermentingVatBlockEntity> found = new ArrayList<>();
        for (BlockPos p : seen) {
            if (level.getBlockEntity(p) instanceof FermentingVatBlockEntity be) {
                found.add(be);
                be.recheck = false;
            }
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        int dx = x1 - x0 + 1, dy = y1 - y0 + 1, dz = z1 - z0 + 1;
        boolean valid = !tooBig && found.size() == seen.size() && dx * dy * dz == seen.size()
                && dx <= MAX_WIDTH && dz <= MAX_WIDTH && dy <= MAX_HEIGHT;
        if (!valid) {   // a shape that isn't a box: every block works alone
            found.forEach(m -> {
                m.setController(m.worldPosition, 1, 1, 1);
                m.joinBatches();
            });
            return;
        }
        BlockPos min = new BlockPos(x0, y0, z0);
        for (FermentingVatBlockEntity m : found) {
            m.setController(min, dx, dy, dz);
        }
        if (level.getBlockEntity(min) instanceof FermentingVatBlockEntity c) {
            c.joinBatches();
        }
    }

    /**
     * Controller: takes over the batch an earlier controller left in its block. Batches of the same recipe join; when
     * two vats with different recipes became one, the second waits in its block until the first is done.
     */
    private void joinBatches() {
        for (FermentingVatBlockEntity m : members()) {
            if (batch.canTake(m.batch)) {
                batch.take(m.batch);
                m.setChanged();
            }
        }
        setWorking(!batch.idle());
    }

    private void setController(BlockPos c, int x, int y, int z) {
        boolean changed = !c.equals(controller) || sx != x || sy != y || sz != z;
        controller = c;
        sx = x; sy = y; sz = z;
        if (changed) {
            invalidateCapabilities();
            BlockPos rel = worldPosition.subtract(c);
            boolean top = rel.getY() == y - 1, bottom = rel.getY() == 0;
            boolean valve = top && rel.getX() == x / 2 && rel.getZ() == z / 2;   // one pressure valve, top middle
            BlockState st = getBlockState()
                    .setValue(FermentingVatBlock.TOP, top).setValue(FermentingVatBlock.BOTTOM, bottom)
                    .setValue(FermentingVatBlock.VALVE, valve);
            if (st != getBlockState()) {
                level.setBlock(worldPosition, st, Block.UPDATE_CLIENTS);
            }
            checkTimer = CHECK_TICKS;   // look at the heat under the new shape on the next tick
        }
        setChanged();
        sendData();
    }

    // ------------------------------------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (recheck && (!level.isClientSide() || isVirtual())) {
            recheck = false;
            checkStructure();
        }
        if (level.isClientSide() || !isController()) {
            return;
        }
        if (++checkTimer >= CHECK_TICKS) {
            checkTimer = 0;
            refreshHeat();
        }
        if (speed <= 0) {
            return;
        }
        FermentingRecipe r = recipe(batch.recipe());
        if (r == null) {
            batch.clear();
            joinBatches();
            if (batch.idle()) {
                startBatch();
            }
            return;
        }
        if (batch.advance(speed, r.time())) {
            // all at once, unless the vat has become too small for that: then what fits, and the rest once there's room
            int each = r.result().amount();
            int n = Math.min(batch.count(), fillProduct(r.result().create().copyWithAmount(each * batch.count()), true) / each);
            if (n > 0) {
                fillProduct(r.result().create().copyWithAmount(each * n), false);
                batch.finish(n);
                if (batch.idle()) {
                    setWorking(false);
                }
            }
        }
        setChanged();
    }

    private void refreshHeat() {
        float total = 0;
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                BlockPos below = worldPosition.offset(x, -1, z);
                float h = BoilerHeater.findHeat(level, below, level.getBlockState(below));
                total += h < 0 ? 0 : h >= 2 ? 3 : h >= 1 ? 2 : 1;
            }
        }
        float newSpeed = total / (sx * sz);
        boolean running = !batch.idle(), changed = newSpeed != speed || running || shownRunning;
        speed = newSpeed;
        shownRunning = running;
        if (changed) {   // goggles show a batch's progress
            sendData();
        }
    }

    @Nullable
    private FermentingRecipe recipe(@Nullable Identifier id) {
        return MachineRecipes.byId(level, id, FermentingRecipe.class);
    }

    private void startBatch() {
        List<FermentingVatBlockEntity> ms = members();
        for (RecipeHolder<FermentingRecipe> h : MachineRecipes.all(level, ModRecipes.FERMENTING_TYPE.get())) {
            FermentingRecipe r = h.value();
            int n = ms.size();
            for (SizedIngredient need : r.ingredients()) {
                n = Math.min(n, countItems(ms, need) / need.count());
            }
            FluidStack fluid = inputFluid(ms);
            if (fluid.isEmpty() || !r.fluid().ingredient().test(fluid)) {
                continue;
            }
            n = Math.min(n, totalInput(ms, fluid) / r.fluid().amount());
            if (n <= 0) {
                continue;
            }
            int room = fillProduct(r.result().create().copyWithAmount(Integer.MAX_VALUE / 2), true);
            n = Math.min(n, room / r.result().amount());
            if (n <= 0) {
                continue;
            }
            for (SizedIngredient need : r.ingredients()) {
                takeItems(ms, need, need.count() * n);
            }
            drainInput(ms, fluid.copyWithAmount(r.fluid().amount() * n));
            batch.start(h.id().identifier(), n);
            setWorking(true);
            return;
        }
    }

    private void setWorking(boolean on) {
        for (FermentingVatBlockEntity m : members()) {
            BlockState s = m.getBlockState();
            if (s.getValue(FermentingVatBlock.WORKING) != on) {
                level.setBlock(m.worldPosition, s.setValue(FermentingVatBlock.WORKING, on), Block.UPDATE_CLIENTS);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ storage helpers

    private static int countItems(List<FermentingVatBlockEntity> ms, SizedIngredient need) {
        int n = 0;
        for (FermentingVatBlockEntity m : ms) {
            ItemStack s = m.slot.getStack(0);
            if (!s.isEmpty() && need.ingredient().test(s)) {
                n += s.getCount();
            }
        }
        return n;
    }

    private static void takeItems(List<FermentingVatBlockEntity> ms, SizedIngredient need, int count) {
        for (FermentingVatBlockEntity m : ms) {
            ItemStack s = m.slot.getStack(0);
            if (count > 0 && !s.isEmpty() && need.ingredient().test(s)) {
                count -= m.slot.takeStack(0, count).getCount();
            }
        }
    }

    private static FluidStack inputFluid(List<FermentingVatBlockEntity> ms) {
        for (FermentingVatBlockEntity m : ms) {
            if (!m.input.isEmpty()) {
                return m.input.getFluid();
            }
        }
        return FluidStack.EMPTY;
    }

    private static int totalInput(List<FermentingVatBlockEntity> ms, FluidStack kind) {
        int n = 0;
        for (FermentingVatBlockEntity m : ms) {
            if (FluidStack.isSameFluidSameComponents(m.input.getFluid(), kind)) {
                n += m.input.getFluidAmount();
            }
        }
        return n;
    }

    private static void drainInput(List<FermentingVatBlockEntity> ms, FluidStack want) {
        int left = want.getAmount();
        for (FermentingVatBlockEntity m : ms) {
            if (left > 0) {
                left -= m.input.drain(want.copyWithAmount(left), false).getAmount();
            }
        }
    }

    private int fillProduct(FluidStack stack, boolean simulate) {
        int done = 0;
        try (Transaction tx = Slots.open()) {
            for (FermentingVatBlockEntity m : members()) {
                if (done < stack.getAmount()) {
                    done += m.product.insert(0, FluidResource.of(stack), stack.getAmount() - done, tx);
                }
            }
            if (!simulate) {
                tx.commit();
            }
        }
        return done;
    }

    // ------------------------------------------------------------------------------------------------ views

    public ResourceHandler<ItemResource> automationItems() {
        return items;
    }

    public ResourceHandler<FluidResource> automationFluids() {
        return fluids;
    }

    /** Empty-hand use: hands the ingredients back. */
    public List<ItemStack> takeAllItems() {
        List<ItemStack> out = new ArrayList<>();
        for (FermentingVatBlockEntity m : members()) {
            ItemStack s = m.slot.getStack(0);
            if (!s.isEmpty()) {
                out.add(s.copy());
                m.slot.setStack(0, ItemStack.EMPTY);
            }
        }
        return out;
    }

    private void dropContents(BlockPos pos) {
        slot.dropAll(level, pos);
    }

    private boolean usedByAnyRecipe(ItemStack s) {
        return level != null && MachineRecipes.all(level, ModRecipes.FERMENTING_TYPE.get()).stream()
                .anyMatch(h -> h.value().usesItem(s));
    }

    private boolean fluidUsedByAnyRecipe(FluidStack f) {
        return level != null && MachineRecipes.all(level, ModRecipes.FERMENTING_TYPE.get()).stream()
                .anyMatch(h -> h.value().fluid().ingredient().test(f));
    }

    /** The vat's contents for display: 0 = input, 1 = product. One stack per fluid: joined vats can hold several. */
    public List<FluidStack> tankFluids(int t) {
        List<FluidStack> out = new ArrayList<>();
        for (FermentingVatBlockEntity m : members()) {
            FluidStack f = (t == 0 ? m.input : m.product).getFluid();
            if (f.isEmpty()) {
                continue;
            }
            out.stream().filter(o -> FluidStack.isSameFluidSameComponents(o, f)).findFirst()
                    .ifPresentOrElse(o -> o.grow(f.getAmount()), () -> out.add(f.copy()));
        }
        return out;
    }

    private int tankAmount(int t) {
        return tankFluids(t).stream().mapToInt(FluidStack::getAmount).sum();
    }

    public int tankCapacity() {
        return TANK_PER_BLOCK * members().size();
    }

    /** The whole vat as one item slot: insert ingredients only (each block's slot holds one kind). */
    private final class VatItems implements ResourceHandler<ItemResource> {
        @Override public int size() { return 1; }

        @Override
        public ItemResource getResource(int i) {
            for (FermentingVatBlockEntity m : members()) {
                if (!m.slot.getResource(0).isEmpty()) {
                    return m.slot.getResource(0);
                }
            }
            return ItemResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int i) {
            ItemResource kind = getResource(0);
            long n = 0;
            for (FermentingVatBlockEntity m : members()) {
                if (!kind.isEmpty() && kind.equals(m.slot.getResource(0))) {
                    n += m.slot.getAmountAsLong(0);
                }
            }
            return n;
        }

        @Override public long getCapacityAsLong(int i, ItemResource r) { return 64L * members().size(); }
        @Override public boolean isValid(int i, ItemResource r) { return !r.isEmpty() && usedByAnyRecipe(r.toStack()); }

        @Override
        public int insert(int i, ItemResource res, int amount, TransactionContext tx) {
            if (amount <= 0 || !isValid(i, res)) {
                return 0;
            }
            int done = 0;
            for (FermentingVatBlockEntity m : members()) {   // top up matching slots, then empty ones
                if (done < amount && res.equals(m.slot.getResource(0))) {
                    done += m.slot.insert(0, res, amount - done, tx);
                }
            }
            for (FermentingVatBlockEntity m : members()) {
                if (done < amount && m.slot.getResource(0).isEmpty()) {
                    done += m.slot.insert(0, res, amount - done, tx);
                }
            }
            return done;
        }

        @Override public int extract(int i, ItemResource res, int amount, TransactionContext tx) { return 0; }
    }

    /** The whole vat as two tanks: 0 = input (fill only, recipe fluids), 1 = product (drain only). */
    private final class VatFluids implements ResourceHandler<FluidResource> {
        private MachineTank tank(FermentingVatBlockEntity m, int t) {
            return t == 0 ? m.input : m.product;
        }

        @Override public int size() { return 2; }

        @Override
        public FluidResource getResource(int t) {
            for (FermentingVatBlockEntity m : members()) {
                if (!tank(m, t).isEmpty()) {
                    return tank(m, t).getResource(0);
                }
            }
            return FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int t) {
            FluidResource kind = getResource(t);
            long n = 0;
            for (FermentingVatBlockEntity m : members()) {
                if (!kind.isEmpty() && kind.equals(tank(m, t).getResource(0))) {
                    n += tank(m, t).getAmountAsLong(0);
                }
            }
            return n;
        }

        @Override public long getCapacityAsLong(int t, FluidResource r) { return tankCapacity(); }
        @Override public boolean isValid(int t, FluidResource r) { return t == 0 && !r.isEmpty() && fluidUsedByAnyRecipe(r.toStack(1)); }

        @Override
        public int insert(int t, FluidResource res, int amount, TransactionContext tx) {
            if (amount <= 0 || !isValid(t, res)) {
                return 0;
            }
            int done = 0;
            for (FermentingVatBlockEntity m : members()) {
                if (done < amount) {
                    done += m.input.insert(0, res, amount - done, tx);
                }
            }
            return done;
        }

        @Override
        public int extract(int t, FluidResource res, int amount, TransactionContext tx) {
            if (t != 1 || res.isEmpty() || amount <= 0) {
                return 0;
            }
            int done = 0;
            for (FermentingVatBlockEntity m : members()) {
                if (done < amount) {
                    done += m.product.extract(0, res, amount - done, tx);
                }
            }
            return done;
        }
    }

    // ------------------------------------------------------------------------------------------------ info

    public float speed() {
        FermentingVatBlockEntity c = controllerBE();
        return c == null ? 0 : c.speed;
    }

    public float progressFraction() {
        FermentingVatBlockEntity c = controllerBE();
        FermentingRecipe r = c == null ? null : c.recipe(c.batch.recipe());
        return r == null ? -1 : Math.min(1F, c.batch.progress() / r.time());
    }

    @Nullable
    public FermentingRecipe activeRecipe() {
        FermentingVatBlockEntity c = controllerBE();
        return c == null ? null : c.recipe(c.batch.recipe());
    }

    public int batchCount() {
        FermentingVatBlockEntity c = controllerBE();
        return c == null ? 0 : c.batch.count();
    }

    public int[] size() {
        FermentingVatBlockEntity c = controllerBE();
        return c == null ? new int[]{1, 1, 1} : new int[]{c.sx, c.sy, c.sz};
    }

    @Nullable
    public Component blocker() {
        FermentingVatBlockEntity c = controllerBE();
        if (c == null) {
            return null;
        }
        if (c.speed <= 0) {
            return Component.translatable("creativeengineering.vat.blocker.no_heat");
        }
        if (c.batch.idle() && tankFluids(0).isEmpty()) {
            return Component.translatable("creativeengineering.vat.blocker.no_fluid");
        }
        if (c.batch.idle() && items.getResource(0).isEmpty()) {
            return Component.translatable("creativeengineering.vat.blocker.no_items");
        }
        if (c.batch.idle()) {
            return Component.translatable("creativeengineering.vat.blocker.no_recipe");
        }
        return null;
    }

    @Override
    public Component readoutStatus() {
        return MachineReadout.status(blocker(), progressFraction() >= 0);
    }

    @Override
    public Float readoutProgress() {
        float p = progressFraction();
        return p < 0 ? null : p;
    }

    @Override
    public int readoutOutput() {
        return tankAmount(1);
    }

    @Override
    public Float readoutTank() {
        return (float) tankAmount(1) / tankCapacity();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        int[] s = size();
        tooltip.add(Component.literal("    ").append(Component.translatable("block.creativeengineering.fermenting_vat")));
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.coke_oven.size", s[0], s[2], s[1])).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.vat.heat", String.format("%.2f", speed()))).withStyle(ChatFormatting.GRAY));
        for (int t = 0; t < 2; t++) {
            List<FluidStack> fluids = tankFluids(t);
            for (FluidStack f : fluids.isEmpty() ? List.of(FluidStack.EMPTY) : fluids) {
                Component name = f.isEmpty() ? Component.translatable("creativeengineering.vat.empty") : f.getHoverName();
                tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.vat.tank." + t, name,
                        f.getAmount(), tankCapacity())).withStyle(ChatFormatting.GRAY));
            }
        }
        float p = progressFraction();
        if (p >= 0) {
            tooltip.add(Component.literal("     ").append(Component.translatable("creativeengineering.vat.progress",
                    batchCount(), Math.round(p * 100))).withStyle(ChatFormatting.GOLD));
        }
        Component b = blocker();
        if (b != null) {
            tooltip.add(Component.literal("     ").append(b).withStyle(ChatFormatting.RED));
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ save / sync

    @Override
    protected void write(ValueOutput tag, boolean clientPacket) {
        if (controller != null) {
            tag.store("Controller", BlockPos.CODEC, controller);
        }
        tag.putIntArray("Size", new int[]{sx, sy, sz});
        slot.serialize(tag.child("Item"));
        input.serialize(tag.child("Input"));
        product.serialize(tag.child("Product"));
        tag.putFloat("Speed", speed);
        batch.write(tag);
        super.write(tag, clientPacket);
    }

    @Override
    protected void read(ValueInput tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        BlockPos old = controller;
        int oldSize = sx * 100 + sy * 10 + sz;
        controller = tag.read("Controller", BlockPos.CODEC).orElse(null);
        int[] s = tag.getIntArray("Size").orElse(new int[0]);
        if (s.length == 3) {
            sx = s[0]; sy = s[1]; sz = s[2];
        }
        slot.deserialize(tag.childOrEmpty("Item"));
        input.deserialize(tag.childOrEmpty("Input"));
        product.deserialize(tag.childOrEmpty("Product"));
        speed = tag.getFloatOr("Speed", 0f);
        batch.read(tag);
        if (clientPacket && level != null && oldSize != sx * 100 + sy * 10 + sz) {
            old = null;   // same controller, new size: still a new picture for every block
        }
        if (clientPacket && level != null && !java.util.Objects.equals(old, controller)) {
            // connected textures depend on which vat this block belongs to: re-render
            com.kragnoth.creativeengineering.content.shared.CTRefresh.onClientController(this, old, controller);
        }
    }

    /** Client-safe: the formed vat's controller this block belongs to (for connected textures). */
    @Nullable
    public BlockPos controllerPos() {
        return controller;
    }
}
