package com.kragnoth.creativeengineering.content.blastfurnace;

import static com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity.FUEL;
import static com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity.IN;
import static com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity.METAL;
import static com.kragnoth.creativeengineering.content.blastfurnace.BlastFurnaceBlockEntity.SLAG;

import com.kragnoth.creativeengineering.content.shared.MachineItems;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * The whole furnace as four slots, the same on every face and the side-less query (spec section 0, tarbound T1-T3):
 * 0 iron in (insert only), 1 fuel (insert only), 2 metal out (extract only), 3 slag out (extract only).
 * Totals across bricks; iron and fuel are split evenly over all of them. Holds nothing itself: every move goes through
 * the bricks' own journaled slots, so an aborted transaction leaves no trace.
 */
final class BlastFurnaceAutomation implements ResourceHandler<ItemResource> {
    private final BlastFurnaceBlockEntity be;

    BlastFurnaceAutomation(BlastFurnaceBlockEntity be) {
        this.be = be;
    }

    private List<BlastFurnaceBlockEntity> parts() {
        return be.parts();
    }

    @Override
    public int size() {
        return 4;
    }

    /** The first kind found in the bricks. */
    @Override
    public ItemResource getResource(int slot) {
        for (BlastFurnaceBlockEntity p : parts()) {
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
        for (BlastFurnaceBlockEntity p : parts()) {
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

    /** Input slots only: iron with a recipe / fuel, and only the kind that's already in there. */
    @Override
    public boolean isValid(int slot, ItemResource resource) {
        if (resource.isEmpty()) {
            return false;
        }
        ItemStack stack = resource.toStack();
        boolean ok = slot == IN ? be.recipeFor(stack).isPresent() : slot == FUEL && BlastFuel.unitsOf(stack) > 0;
        if (!ok) {
            return false;
        }
        ItemResource current = getResource(slot);
        return current.isEmpty() || current.equals(resource);
    }

    @Override
    public int insert(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if ((slot != IN && slot != FUEL) || amount <= 0 || !isValid(slot, resource)) {
            return 0;
        }
        return MachineItems.spread(parts().stream().map(BlastFurnaceBlockEntity::ownItems).toList(), slot, resource, amount, tx);
    }

    @Override
    public int extract(int slot, ItemResource resource, int amount, TransactionContext tx) {
        if ((slot != METAL && slot != SLAG) || amount <= 0 || resource.isEmpty() || !resource.equals(getResource(slot))) {
            return 0;
        }
        int got = 0;
        for (BlastFurnaceBlockEntity p : parts()) {
            got += p.ownItems().extract(slot, resource, amount - got, tx);
            if (got >= amount) {
                break;
            }
        }
        return got;
    }
}
