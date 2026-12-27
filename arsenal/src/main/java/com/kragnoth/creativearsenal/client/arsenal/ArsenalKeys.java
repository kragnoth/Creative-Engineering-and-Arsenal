package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalNetwork;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** Arsenal keys: Reload (default R, rebindable under Controls > Creative Engineering). */
public final class ArsenalKeys {
    private ArsenalKeys() {}

    /** Its name is the lang key key.category.creative_arsenal.main. */
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(CreativeArsenal.id("main"));

    public static final KeyMapping RELOAD = new KeyMapping("key.creative_arsenal.reload", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.registerCategory(CATEGORY);
            event.register(RELOAD);
        }
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Tick {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            var player = Minecraft.getInstance().player;
            while (RELOAD.consumeClick()) {
                if (player != null && player.getMainHandItem().getItem() instanceof GunItem) {
                    ClientPacketDistributor.sendToServer(new ArsenalNetwork.Reload());
                }
            }
        }
    }
}
