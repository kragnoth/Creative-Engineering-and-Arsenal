package com.kragnoth.creativearsenal.content.arsenal;
import com.kragnoth.creativeengineering.util.Slots;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Finds ammunition (or fuel, or bones) on a player, in vanilla's arrow order and then inside carried containers:
 * offhand, hotbar, the rest of the inventory, then any carried item that exposes NeoForge's item-handler capability
 * (Sophisticated Backpacks and most storage mods' items), one level deep. Rounds are taken through the container's
 * own handler, so its filters and rules apply. Runs only when a reload starts, never every tick.
 */
public final class AmmoSearch {
    private AmmoSearch() {}

    /** One place a matching stack sits: directly in the inventory, or in a slot of a carried container. */
    public record Found(ItemStack stack, ResourceHandler<ItemResource> handler, int slot) {
        public ItemStack take(int n) {
            return handler == null ? stack.split(n) : Slots.extract(handler, slot, n, false);
        }
    }

    /** A non-empty stack and its player inventory slot. */
    private record Carried(ItemStack stack, int slot) {}

    private static List<Carried> ordered(Player p) {
        Inventory inv = p.getInventory();
        List<Carried> out = new ArrayList<>();
        if (!p.getOffhandItem().isEmpty()) {
            out.add(new Carried(p.getOffhandItem(), Inventory.SLOT_OFFHAND));
        }
        for (int i = 0; i < inv.getNonEquipmentItems().size(); i++) {      // the hotbar comes first
            ItemStack st = inv.getNonEquipmentItems().get(i);
            if (!st.isEmpty()) {
                out.add(new Carried(st, i));
            }
        }
        return out;
    }

    /** Every matching stack, in priority order (direct stacks first, then containers). */
    public static List<Found> all(Player p, Predicate<ItemStack> want) {
        List<Carried> carried = ordered(p);
        List<Found> out = new ArrayList<>();
        for (Carried c : carried) {
            if (want.test(c.stack())) {
                out.add(new Found(c.stack(), null, -1));
            }
        }
        for (Carried c : carried) {
            // the access writes the container's new contents back into the player's slot
            ResourceHandler<ItemResource> h = c.stack().getCapability(Capabilities.Item.ITEM, ItemAccess.forPlayerSlot(p, c.slot()));
            if (h == null) {
                continue;
            }
            for (int i = 0; i < Slots.slots(h); i++) {
                ItemStack in = Slots.stack(h, i);
                if (!in.isEmpty() && want.test(in)) {
                    out.add(new Found(in, h, i));
                }
            }
        }
        return out;
    }

    public static int count(Player p, Predicate<ItemStack> want) {
        return all(p, want).stream().mapToInt(f -> f.stack().getCount()).sum();
    }

    /** Takes one item; true if one was taken. */
    public static boolean takeOne(Player p, Predicate<ItemStack> want) {
        for (Found f : all(p, want)) {
            if (!f.take(1).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Counts per item type, in the order each type was first found. */
    public static Map<Item, Integer> byType(Player p, Predicate<ItemStack> want) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (Found f : all(p, want)) {
            out.merge(f.stack().getItem(), f.stack().getCount(), Integer::sum);
        }
        return out;
    }
}
