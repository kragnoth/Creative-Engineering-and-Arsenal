package com.kragnoth.creativearsenal.client.armour;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.LavaSuit;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** A full lava suit's visor: clear view in lava (config lavaSuitView) and no fire overlay on the screen. */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class LavaSuitView {
    private LavaSuitView() {}

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        if (event.getType() == FogType.LAVA && event.getCamera().entity() instanceof LivingEntity e && !e.isSpectator()
                && LavaSuit.wearsFull(e)) {
            event.setNearPlaneDistance(-4.0F);
            event.setFarPlaneDistance(ArsenalConfig.lavaSuitView());
            event.getFogData().skyEnd = ArsenalConfig.lavaSuitView();
            event.getFogData().cloudEnd = ArsenalConfig.lavaSuitView();
        }
    }

    @SubscribeEvent
    public static void noFireOverlay(RenderBlockScreenEffectEvent event) {
        if (event.getOverlayType() == RenderBlockScreenEffectEvent.OverlayType.FIRE && LavaSuit.wearsFull(event.getPlayer())) {
            event.setCanceled(true);
        }
    }
}
