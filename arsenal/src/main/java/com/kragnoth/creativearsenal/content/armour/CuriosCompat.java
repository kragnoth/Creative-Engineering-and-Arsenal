package com.kragnoth.creativearsenal.content.armour;

import com.kragnoth.creativearsenal.registry.ModSuits;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** Everything that touches Curios. Only loaded when Curios is installed (check {@link #LOADED} first). */
public final class CuriosCompat {
    private CuriosCompat() {}

    public static final boolean LOADED = net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("curios");

    /** Common setup: every undersuit is a curio (its slot, body, comes from the curios:body item tag). */
    public static void init() {
        for (var item : ModSuits.UNDERSUITS.values()) {
            CuriosApi.registerCurio(item.get(), new ICurioItem() {
                @Override
                public boolean canEquip(SlotContext ctx, ItemStack stack) {
                    return true;
                }
            });
        }
    }

    /** The cloth of the undersuit a player wears, if any. */
    public static Optional<String> wornCloth(Player p) {
        return CuriosApi.getCuriosInventory(p).flatMap(inv -> inv.findFirstCurio(s -> s.getItem() instanceof UndersuitItem))
                .map(r -> ((UndersuitItem) r.stack().getItem()).cloth);
    }

    /** Puts a stack in the first body slot (game tests); false if the entity has no Curios body slot. */
    public static boolean equipBody(Player p, ItemStack stack) {
        return CuriosApi.getCuriosInventory(p).flatMap(inv -> {
            if (inv.getStacksHandler("body").isEmpty()) {
                inv.reset();   // Curios makes the slots when a player joins; a mock player never does
            }
            return inv.getStacksHandler("body");
        }).map(h -> {
            if (h.getSlots() < 1) {
                return false;
            }
            h.getStacks().setStackInSlot(0, stack);
            return true;
        }).orElse(false);
    }
}
