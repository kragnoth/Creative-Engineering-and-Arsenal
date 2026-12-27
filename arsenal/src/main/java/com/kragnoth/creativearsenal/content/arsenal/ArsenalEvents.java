package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;

/** Arsenal game-bus hooks (server): draw time when a gun comes into the main hand. */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class ArsenalEvents {
    private ArsenalEvents() {}

    @SubscribeEvent
    public static void drawn(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND && event.getEntity() instanceof Player p) {
            draw(p, event.getFrom(), event.getTo());
        }
    }

    /**
     * A gun just brought to hand can't fire for its draw time (pistols quick, heavy weapons slow), so swapping
     * between loaded guns is a choice, not a way round reloading. Only a change of item counts: the loaded-count
     * component changes on every shot and must not trigger it.
     */
    public static void draw(Player p, ItemStack from, ItemStack to) {
        if (to.getItem() instanceof GunItem gun && from.getItem() != to.getItem()) {
            p.getCooldowns().addCooldown(to, gun.stats().draw());
        }
    }
}
