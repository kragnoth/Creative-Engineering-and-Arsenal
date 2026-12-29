package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.content.vanilla.SpearThrow;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An aimed spear is held like a trident, and doesn't charge at anybody. */
@Mixin(ItemStack.class)
abstract class ItemStackAimMixin {
    @Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
    private void creativearsenal$aim(CallbackInfoReturnable<ItemUseAnimation> info) {
        if (SpearThrow.aimed((ItemStack) (Object) this)) info.setReturnValue(ItemUseAnimation.TRIDENT);
    }

    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private void creativearsenal$hold(LivingEntity user, CallbackInfoReturnable<Integer> info) {
        if (SpearThrow.aimed((ItemStack) (Object) this)) info.setReturnValue(SpearThrow.USE_DURATION);
    }

    @Inject(method = "onUseTick", at = @At("HEAD"), cancellable = true)
    private void creativearsenal$noCharge(Level level, LivingEntity user, int left, CallbackInfo info) {
        if (SpearThrow.aimed((ItemStack) (Object) this)) info.cancel();
    }
}
