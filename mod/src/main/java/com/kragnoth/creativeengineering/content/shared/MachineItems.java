package com.kragnoth.creativeengineering.content.shared;

import com.kragnoth.creativeengineering.util.Slots;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * One block's own item slots. Journaled by NeoForge's base class: inside a transaction only the stacks change, and
 * {@code changed} runs once the outermost transaction has committed. Saved in the 1.21.1 ItemStackHandler layout
 * ({@code Size}, {@code Items} with {@code Slot}), so old worlds load.
 */
public class MachineItems extends ItemStacksResourceHandler {
    private final int slotLimit;
    private final Runnable changed;

    public MachineItems(int slots, Runnable changed) {
        this(slots, Integer.MAX_VALUE, changed);
    }

    public MachineItems(int slots, int slotLimit, Runnable changed) {
        super(slots);
        this.slotLimit = slotLimit;
        this.changed = changed;
    }

    @Override
    protected int getCapacity(int index, ItemResource resource) {
        return Math.min(slotLimit, super.getCapacity(index, resource));
    }

    @Override
    protected void onContentsChanged(int index, ItemStack previousContents) {
        changed.run();
    }

    /** What the slot holds. Read only: change it through the methods below. */
    public ItemStack getStack(int slot) {
        return stacks.get(slot);
    }

    /** Overwrites a slot at once (not part of any transaction: machine ticks and hand use only). */
    public void setStack(int slot, ItemStack stack) {
        Slots.set(this, slot, stack);
    }

    /** @return what didn't fit */
    public ItemStack insertStack(int slot, ItemStack stack, boolean simulate) {
        return Slots.insert(this, slot, stack, simulate);
    }

    /** @return what came out */
    public ItemStack takeStack(int slot, int amount) {
        return Slots.extract(this, slot, amount, false);
    }

    /**
     * Puts items into one slot of a multiblock's bricks: fills the emptiest up to one level, so the bricks end up even; a
     * remainder goes one each. Nothing is taken from a brick that has more already.
     *
     * @return how many went in
     */
    public static int spread(List<MachineItems> bricks, int slot, ItemResource resource, int amount, TransactionContext tx) {
        List<MachineItems> ps = bricks.stream().filter(p -> {
            ItemResource r = p.getResource(slot);
            return r.isEmpty() || r.equals(resource);   // another kind only after two machines were joined
        }).sorted(Comparator.comparingInt(p -> p.getAmountAsInt(slot))).toList();
        long total = amount;
        for (MachineItems p : ps) {
            total += p.getAmountAsInt(slot);
        }
        int n = ps.size();
        while (n > 1 && ps.get(n - 1).getAmountAsInt(slot) > total / n) {
            total -= ps.get(--n).getAmountAsInt(slot);   // already above the level: gets none
        }
        int done = 0;
        for (int i = 0; i < n; i++) {
            MachineItems p = ps.get(i);
            long want = total / n + (i < total % n ? 1 : 0) - p.getAmountAsInt(slot);
            if (want > 0 && done < amount) {
                done += p.insert(slot, resource, (int) Math.min(want, amount - done), tx);
            }
        }
        return done;
    }

    /** Drops everything into the world; the slots are empty afterwards, so a handler kept by someone can't take it again. */
    public void dropAll(Level level, BlockPos pos) {
        for (int i = 0; i < size(); i++) {
            ItemStack stack = getStack(i).copy();
            if (!stack.isEmpty()) {
                setStack(i, ItemStack.EMPTY);
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
            }
        }
    }

    @Override
    public void serialize(ValueOutput output) {
        ValueOutput.TypedOutputList<ItemStackWithSlot> list = output.list("Items", ItemStackWithSlot.CODEC);
        for (int i = 0; i < size(); i++) {
            if (!getStack(i).isEmpty()) {
                list.add(new ItemStackWithSlot(i, getStack(i)));
            }
        }
        output.putInt("Size", size());
    }

    @Override
    public void deserialize(ValueInput input) {
        for (int i = 0; i < size(); i++) {
            stacks.set(i, ItemStack.EMPTY);
        }
        for (ItemStackWithSlot s : input.listOrEmpty("Items", ItemStackWithSlot.CODEC)) {
            if (s.isValidInContainer(size())) {
                stacks.set(s.slot(), s.stack());
            }
        }
    }
}
