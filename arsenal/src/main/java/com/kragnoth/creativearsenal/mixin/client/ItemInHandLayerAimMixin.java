package com.kragnoth.creativearsenal.mixin.client;

import com.kragnoth.creativearsenal.content.vanilla.SpearThrow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A raised arm turns what it holds around, so an aimed spear is flipped to point ahead, as the trident's throwing model does. */
@Mixin(ItemInHandLayer.class)
abstract class ItemInHandLayerAimMixin {
    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void creativearsenal$pointAhead(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
            PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo info) {
        if (SpearThrow.aimed(stack)) pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
    }
}
