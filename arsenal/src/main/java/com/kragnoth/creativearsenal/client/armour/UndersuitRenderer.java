package com.kragnoth.creativearsenal.client.armour;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.UndersuitItem;
import com.kragnoth.creativearsenal.registry.ModSuits;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Draws a worn undersuit as a thin skin-tight layer (vanilla 64x64 skin layout, textures/models/undersuit/<cloth>.png,
 * made by tools/stylekit/make_undersuits.py). The face is left clear in the texture, so the player's own face shows
 * through the hood. Only touched when Curios is installed.
 */
public final class UndersuitRenderer implements ICurioRenderer {
    public static void register() {
        for (var item : ModSuits.UNDERSUITS.values()) {
            ICurioRenderer.register(item.get(), UndersuitRenderer::new);
        }
    }

    @Override
    public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(ItemStack stack, SlotContext ctx, PoseStack pose,
            SubmitNodeCollector collector, int light, S state, RenderLayerParent<S, M> parent, EntityRendererProvider.Context context,
            float yRotation, float xRotation) {
        if (!(stack.getItem() instanceof UndersuitItem suit) || !(parent.getModel() instanceof HumanoidModel<?> worn)
                || !(state instanceof HumanoidRenderState humanoid)) {
            return;
        }
        var tex = CreativeArsenal.id("textures/models/undersuit/" + suit.cloth + ".png");
        collector.submitModel(UndersuitModel.on(worn), humanoid, pose, RenderTypes.armorCutoutNoCull(tex), light, OverlayTexture.NO_OVERLAY,
                state.outlineColor, null);
    }
}
