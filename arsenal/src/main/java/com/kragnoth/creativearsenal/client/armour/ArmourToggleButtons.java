package com.kragnoth.creativearsenal.client.armour;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.ArmourVisibility;
import com.kragnoth.creativearsenal.content.armour.CuriosCompat;
import com.kragnoth.creativearsenal.content.armour.CuriosPresent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import top.theillusivec4.curios.api.client.ICuriosScreen;

/**
 * A little check box on the corner of each armour slot in the player's inventory (survival and creative): ticked = the
 * piece in that slot is drawn on you, unticked = hidden (ArmourVisibility). Works for any item worn there. Not shown
 * when the server config turns the feature off.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class ArmourToggleButtons {
    private ArmourToggleButtons() {}

    private static final String[] NAMES = {"head", "chest", "legs", "feet"};

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        var screen = event.getScreen();
        if (!(screen instanceof InventoryScreen) && !(screen instanceof CreativeModeInventoryScreen) && !isCurios(screen)) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            event.addListener(new Box(i));
        }
    }

    /** With its side panel open, Curios puts a screen of its own in place of the inventory, with the same armour slots. */
    private static boolean isCurios(Screen screen) {
        return CuriosPresent.LOADED && screen instanceof ICuriosScreen;
    }

    /** Follow the armour slots every frame (recipe book shifts, creative tabs hide them). */
    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) {
            return;
        }
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        for (var child : screen.children()) {
            if (child instanceof Box box) {
                Slot slot = find(screen, box.index, creative);
                box.visible = slot != null && ArmourVisibility.clientAllowed();
                if (slot != null) {
                    box.setX(screen.getLeftPos() + slot.x - 1);
                    box.setY(screen.getTopPos() + slot.y - 1);
                }
            }
        }
    }

    /** The boxes themselves, over the items in the slots and under the carried item and the tooltips. */
    @SubscribeEvent
    public static void foreground(ScreenEvent.Render.Foreground event) {
        for (var child : event.getScreen().children()) {
            if (child instanceof Box box && box.visible) {
                box.draw(event.getGuiGraphics());
            }
        }
    }

    private static Slot find(AbstractContainerScreen<?> screen, int i, boolean creative) {
        if (screen instanceof CreativeModeInventoryScreen c && !c.isInventoryOpen()) {
            return null;   // an item tab: its hotbar slots have the numbers looked for below
        }
        for (Slot s : screen.getMenu().slots) {
            if (s.container instanceof Inventory && s.isActive() && s.getContainerSlot() == (creative ? 5 + i : 39 - i)) {
                return s;
            }
        }
        return null;
    }

    static final class Box extends AbstractButton {
        final int index;

        Box(int index) {
            super(0, 0, 7, 7, Component.empty());
            this.index = index;
            this.visible = false;
        }

        private boolean shown() {
            var p = Minecraft.getInstance().player;
            return p == null || !ArmourVisibility.hidden(p, ArmourVisibility.SLOTS[index]);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            ClientPacketDistributor.sendToServer(new ArmourVisibility.Toggle(index));
        }

        /** Draws nothing: widgets come before the slots, so the armour icon would cover the box. See {@link #foreground}. */
        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
            setTooltip(Tooltip.create(Component.translatable("creative_arsenal.equipment." + (shown() ? "shown" : "hidden"),
                    Component.translatable("creative_arsenal.equipment.slot." + NAMES[index]))));
        }

        void draw(GuiGraphicsExtractor g) {
            int x = getX(), y = getY();
            g.fill(x, y, x + 7, y + 7, isHovered() ? 0xFFFFFFFF : 0xFF373737);
            g.fill(x + 1, y + 1, x + 6, y + 6, 0xFF8B8B8B);
            if (shown()) {   // a check mark
                int c = 0xFF2F7D32;
                g.fill(x + 1, y + 3, x + 2, y + 4, c);
                g.fill(x + 2, y + 4, x + 3, y + 5, c);
                g.fill(x + 3, y + 3, x + 4, y + 4, c);
                g.fill(x + 4, y + 2, x + 5, y + 3, c);
                g.fill(x + 5, y + 1, x + 6, y + 2, c);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            out.add(NarratedElementType.TITLE, Component.translatable("creative_arsenal.equipment." + (shown() ? "shown" : "hidden"),
                    Component.translatable("creative_arsenal.equipment.slot." + NAMES[index])));
        }
    }
}
