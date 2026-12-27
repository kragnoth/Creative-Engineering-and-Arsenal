package com.kragnoth.creativeengineering.content.shared;

import java.util.function.Supplier;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Lets automation take from a handler but never put anything in. The handler is looked up on every call, as the
 * multiblock's controller can change. The journaling is the wrapped handler's own.
 */
public class OutputOnly<T extends Resource> implements ResourceHandler<T> {
    private final Supplier<? extends ResourceHandler<T>> from;

    public OutputOnly(Supplier<? extends ResourceHandler<T>> from) {
        this.from = from;
    }

    @Override public int size() { return from.get().size(); }
    @Override public T getResource(int index) { return from.get().getResource(index); }
    @Override public long getAmountAsLong(int index) { return from.get().getAmountAsLong(index); }
    @Override public long getCapacityAsLong(int index, T resource) { return from.get().getCapacityAsLong(index, resource); }
    @Override public boolean isValid(int index, T resource) { return false; }
    @Override public int insert(int index, T resource, int amount, TransactionContext tx) { return 0; }

    @Override
    public int extract(int index, T resource, int amount, TransactionContext tx) {
        return from.get().extract(index, resource, amount, tx);
    }
}
