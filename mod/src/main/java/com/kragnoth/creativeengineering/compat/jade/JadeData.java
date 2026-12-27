package com.kragnoth.creativeengineering.compat.jade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.fluids.FluidStack;

/** Texts and fluids in the tag Jade sends from the server half of a provider to the tooltip half. */
final class JadeData {
    private JadeData() {}

    static void putText(CompoundTag d, String key, Component text, HolderLookup.Provider reg) {
        d.store(key, ComponentSerialization.CODEC, reg.createSerializationContext(NbtOps.INSTANCE), text);
    }

    /** The text under {@code key}, or null. */
    static Component text(CompoundTag d, String key, HolderLookup.Provider reg) {
        return d.read(key, ComponentSerialization.CODEC, reg.createSerializationContext(NbtOps.INSTANCE)).orElse(null);
    }

    static void putFluid(CompoundTag d, String key, FluidStack fluid, HolderLookup.Provider reg) {
        d.store(key, FluidStack.CODEC, reg.createSerializationContext(NbtOps.INSTANCE), fluid);
    }

    static FluidStack fluid(CompoundTag d, String key, HolderLookup.Provider reg) {
        return d.read(key, FluidStack.CODEC, reg.createSerializationContext(NbtOps.INSTANCE)).orElse(FluidStack.EMPTY);
    }

    /** The item's plain name, without a stack's own changes (old Item.getDescription). */
    static Component itemName(Item item) {
        return Component.translatable(item.getDescriptionId());
    }
}
