package com.kragnoth.creativearsenal.client;

import java.util.ArrayList;
import java.util.List;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.lib.lang.FontHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** The Oil Can is the base mod's; that it also oils guns is told from here, as one more entry under its [Ctrl] controls. */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class OilCanGunTooltip {
    private OilCanGunTooltip() {}

    /** Create puts its lines in at 1 too: going first leaves ours right below them. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void tooltip(ItemTooltipEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.getItemStack().is(ModItems.OIL_CAN.get()) || mc.hasShiftDown() || !mc.hasControlDown()) {
            return;
        }
        FontHelper.Palette palette = FontHelper.Palette.STANDARD_CREATE;
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.creative_arsenal.oil_can.control").withStyle(ChatFormatting.GRAY));
        lines.addAll(TooltipHelper.cutStringTextComponent(I18n.get("tooltip.creative_arsenal.oil_can.action"), palette.primary(), palette.highlight(), 1));
        event.getToolTip().addAll(1, lines);
    }
}
