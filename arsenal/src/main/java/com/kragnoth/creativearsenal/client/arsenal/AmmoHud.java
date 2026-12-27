package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.AmmoSearch;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * The ammo counter (bottom right, only with a gun in the main hand): the round in the gun with its icon, loaded /
 * capacity, rounds of that type carried (inventory and backpacks), fuel or Backtank air if the gun uses them, and while
 * reloading what the hands are doing with a progress bar (a ROUNDS reload counts the rounds going in).
 */
public final class AmmoHud {
    private AmmoHud() {}

    private static final int BAR = 64;
    private static long cachedAt = -1;
    private static ItemStack cachedGun = ItemStack.EMPTY;
    private static Item cachedType;
    private static int cachedCarried, cachedFuel, cachedAir;

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Register {
        @SubscribeEvent
        public static void layers(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.HOTBAR, CreativeArsenal.id("ammo_counter"), AmmoHud::render);
        }
    }

    /** Inventory searches once per tick, not per frame. */
    private static void refresh(Player player, ItemStack gun, GunStats s) {
        long now = player.level().getGameTime();
        if (now == cachedAt && ItemStack.matches(gun, cachedGun)) {
            return;
        }
        cachedAt = now;
        cachedGun = gun.copy();
        Item type = GunItem.loaded(gun) > 0 ? gun.getOrDefault(ModArsenal.AMMO_TYPE.get(), s.ammo().get()) : null;
        if (type == null) {
            type = GunItem.chooseAmmo(player, gun);
        }
        if (type == null) {
            type = gun.getOrDefault(ModArsenal.AMMO_TYPE.get(), s.ammo().get());
        }
        Item counted = type;
        cachedType = type;
        cachedCarried = AmmoSearch.count(player, st -> st.is(counted));
        cachedFuel = s.fuel() == null ? 0 : AmmoSearch.count(player, st -> st.is(s.fuel().get()));
        cachedAir = 0;
        if (s.air() > 0) {
            for (ItemStack tank : BacktankUtil.getAllWithAir(player)) {
                cachedAir += BacktankUtil.getAir(tank);
            }
        }
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator()) {
            return;
        }
        ItemStack gun = player.getMainHandItem();
        if (!(gun.getItem() instanceof GunItem item)) {
            return;
        }
        GunStats s = item.stats();
        refresh(player, gun, s);
        Font font = mc.font;
        int right = g.guiWidth() - 6;
        int y = g.guiHeight() - 6;
        int loaded = GunItem.loaded(gun);
        boolean creative = player.getAbilities().instabuild;

        // bottom up: reload status, extra supplies, carried rounds, loaded / capacity
        List<Component> lines = new ArrayList<>();
        Long at = gun.get(ModArsenal.RELOAD_AT.get());
        Integer len = gun.get(ModArsenal.RELOAD_LEN.get());
        if (at != null && len != null && len > 0) {
            float now = player.level().getGameTime() + delta.getGameTimeDeltaPartialTick(true);
            float step = Math.clamp(1.0F - (at - now) / len, 0.0F, 1.0F);
            float frac = s.reloadStyle() == GunStats.Reload.ROUNDS
                    ? Math.clamp((loaded + step) / s.capacity(), 0.0F, 1.0F) : step;
            y -= 4;
            g.fill(right - BAR - 1, y - 1, right + 1, y + 3, 0xC0101010);
            g.fill(right - BAR, y, right - BAR + Math.round(BAR * frac), y + 2, 0xFFE0A030);
            y -= font.lineHeight + 1;
            Component what = s.reloadStyle() == GunStats.Reload.ROUNDS
                    ? Component.translatable("hud.creative_arsenal.gun.reload.rounds", loaded, s.capacity())
                    : Component.translatable("hud.creative_arsenal.gun.reload." + s.reloadStyle().name().toLowerCase(Locale.ROOT));
            text(g, font, what.copy().withStyle(ChatFormatting.GOLD), right, y);
        } else if (loaded == 0) {
            y -= font.lineHeight + 1;
            Component hint = cachedCarried > 0 || creative
                    ? Component.translatable("hud.creative_arsenal.gun.empty", ArsenalKeys.RELOAD.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("hud.creative_arsenal.gun.no_ammo").withStyle(ChatFormatting.RED);
            text(g, font, hint, right, y);
        }
        if (s.fuel() != null) {
            lines.add(Component.translatable("hud.creative_arsenal.gun.carried", name(s.fuel().get()), cachedFuel)
                    .withStyle(cachedFuel > 0 ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        if (s.air() > 0) {
            lines.add(Component.translatable("hud.creative_arsenal.gun.air", cachedAir / s.air())
                    .withStyle(cachedAir >= s.air() || creative ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        lines.add(Component.translatable("hud.creative_arsenal.gun.carried", name(cachedType), cachedCarried)
                .withStyle(cachedCarried > 0 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
        for (Component line : lines) {
            y -= font.lineHeight + 1;
            text(g, font, line, right, y);
        }

        // big line: icon, loaded / capacity (magazine out shows as such)
        y -= 18;
        ChatFormatting colour = loaded == 0 ? ChatFormatting.RED : loaded * 4 <= s.capacity() ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
        Component count = Component.literal(loaded + " / " + s.capacity()).withStyle(colour, ChatFormatting.BOLD);
        int w = font.width(count);
        g.pose().pushMatrix();
        g.pose().translate(right, y + 4);
        g.pose().scale(1.5F, 1.5F);
        g.text(font, count, -w, 0, 0xFFFFFFFF, true);
        g.pose().popMatrix();
        g.item(new ItemStack(cachedType), right - Math.round(w * 1.5F) - 20, y + 1);
    }

    private static Component name(Item item) {
        return Component.translatable(item.getDescriptionId());
    }

    private static void text(GuiGraphicsExtractor g, Font font, Component c, int right, int y) {
        g.text(font, c, right - font.width(c), y, 0xFFFFFFFF, true);
    }
}
