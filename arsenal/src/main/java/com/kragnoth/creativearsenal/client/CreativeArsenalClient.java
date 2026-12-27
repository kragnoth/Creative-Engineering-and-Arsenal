package com.kragnoth.creativearsenal.client;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.client.armour.UndersuitRenderer;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import com.simibubi.create.foundation.lib.lang.FontHelper;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class CreativeArsenalClient {
    private CreativeArsenalClient() {}

    @SubscribeEvent
    static void clientSetup(FMLClientSetupEvent event) {
        // Create's "Hold [Shift]" item descriptions, as in the base mod
        event.enqueueWork(() -> ModArsenal.ITEMS.getEntries().forEach(holder -> {
            Item item = holder.get();
            TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
        }));
        // undersuits are worn in Curios' body slot; its renderer is only touched when Curios is installed
        if (ModList.get().isLoaded("curios")) {
            event.enqueueWork(UndersuitRenderer::register);
        }
    }
}
