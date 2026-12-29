package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;

/** Arsenal client hooks: the renderer of rounds in flight, and scopes zoom while sneaking with a scoped gun in the main hand. */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class ArsenalClient {
    private ArsenalClient() {}

    /** Grenade, rocket and harpoon rounds are drawn as their item; balls and heavy rounds draw nothing (their trace is TracerRenderer). */
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModArsenal.BULLET.get(), BulletRenderer::new);
        event.registerEntityRenderer(ModArsenal.THROWN_SPEAR.get(), com.kragnoth.creativearsenal.client.vanilla.ThrownSpearRenderer::new);
    }

    @SubscribeEvent
    public static void scope(ComputeFovModifierEvent event) {
        var player = event.getPlayer();
        ItemStack held = player.getMainHandItem();
        if (player == Minecraft.getInstance().player && player.isShiftKeyDown() && held.getItem() instanceof GunItem gun && gun.stats().zoom() > 0) {
            event.setNewFovModifier(event.getFovModifier() * gun.stats().zoom());
        }
    }
}
