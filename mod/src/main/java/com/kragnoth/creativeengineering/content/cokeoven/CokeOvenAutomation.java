package com.kragnoth.creativeengineering.content.cokeoven;

import com.kragnoth.creativeengineering.content.shared.MachineItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The whole oven as two slots (docs/tarbound-compat.md T1-T3), the same on every face and on the side-less query:
 * <ul>
 *   <li>slot 0, input: insert only. Takes only items with a coking recipe, one kind of input per oven at a time,
 *       spread evenly across the bricks. Reads as the total of that input.</li>
 *   <li>slot 1, output: extract only. Reads as the total of the first output kind found; extracting pulls it from
 *       whichever bricks hold it.</li>
 * </ul>
 * Inputs can never be pulled back out, so funnels and autocrafters can't drain the coal you just fed in. Holds nothing
 * itself: every move goes through the bricks' own journaled slots, so an aborted transaction leaves no trace.
 */
final class CokeOvenAutomation implements ResourceHandler<ItemResource> {
    private final CokeOvenBlockEntity be;

    CokeOvenAutomation(CokeOvenBlockEntity be) {
        this.be = be;
    }

    private List<CokeOvenBlockEntity> parts() {
        return be.parts();
    }

    @Override
    public int size() {
        return 2;
    }

    /** The first kind found in the bricks. */
    @Override
    public ItemResource getResource(int slot) {
        for (CokeOvenBlockEntity p : parts()) {
            ItemResource r = p.ownItems().getResource(slot);
            if (!r.isEmpty()) {
                return r;
            }
        }
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int slot) {
        ItemResource kind = getResource(slot);
        long total = 0;
        for (CokeOvenBlockEntity p : parts()) {
            if (!kind.isEmpty() && kind.equals(p.ownItems().getResource(slot))) {
                total += p.ownItems().getAmountAsLong(slot);
            }
        }
        return total;
    }

    @Override
    public long getCapacityAsLong(int slot, ItemResource resource) {
        return 64L * parts().size();
    }

    /** Input slot only: items with a coking recipe, and only the kind that's already in there. */
    @Override
    public boolean isValid(int slot, ItemResource resource) {
        if (slot != 0 || resource.isEmpty() || be.recipeFor(resource.toStack()).isEmpty()) {
            return false;
        }
        ItemResource current = getResource(0);
        return current.isEmpty() || current.equals(resource);
    }

    @Override
    public int insert(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (slot != 0 || amount <= 0 || !isValid(slot, resource)) {
            return 0;
        }
        // Spread evenly, so every brick's coking slots stay fed.
        return MachineItems.spread(parts().stream().map(CokeOvenBlockEntity::ownItems).toList(), slot, resource, amount, tx);
    }

    @Override
    public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if (slot != 1 || amount <= 0 || resource.isEmpty() || !resource.equals(getResource(slot))) {
            return 0;
        }
        int got = 0;
        for (CokeOvenBlockEntity p : parts()) {
            got += p.ownItems().extract(slot, resource, amount - got, tx);
            if (got >= amount) {
                break;
            }
        }
        return got;
    }

    /** Whether some brick could still take {@code result} into its output slot. */
    boolean canAcceptOutput(ItemStack result) {
        for (CokeOvenBlockEntity p : parts()) {
            if (p.ownItems().insertStack(1, result, true).getCount() < result.getCount()) {
                return true;
            }
        }
        return false;
    }
}
