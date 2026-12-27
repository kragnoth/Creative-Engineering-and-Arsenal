package com.kragnoth.creativearsenal.mixin.client;

import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A successful item use drops the held item and raises it again (the crossbow-shot dip). Guns skip it: firing shows
 * our recoil instead (client/arsenal/GunRecoil).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererGunMixin {
    @Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
    private void creative_arsenal$noGunDip(InteractionHand hand, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.getItemInHand(hand).getItem() instanceof GunItem) {
            ci.cancel();
        }
    }
}
