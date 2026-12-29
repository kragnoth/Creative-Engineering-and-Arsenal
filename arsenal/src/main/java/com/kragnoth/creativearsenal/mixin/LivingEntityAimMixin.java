package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class LivingEntityAimMixin {
    @Shadow
    protected ItemStack useItem;

    /** Also when it ends without letting go: another slot, death, a menu. */
    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void creativearsenal$lower(CallbackInfo info) {
        if (!useItem.isEmpty()) useItem.remove(ModArsenal.AIMED.get());
    }
}
