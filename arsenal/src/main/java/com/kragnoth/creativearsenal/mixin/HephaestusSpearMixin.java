package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.content.vanilla.SpearTuning;
import com.kragnoth.creativearsenal.content.vanilla.VanillaConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hephaestus' Tools gives its swords 3 damage over the material and its spears none. Now both, so its own sums and tooltip are right. */
@Pseudo
@Mixin(targets = "com.titammods.hephaestus_tools.tools.item.ModifiableItem", remap = false)
abstract class HephaestusSpearMixin {
    @Inject(method = "getAttackDamageBonus()F", at = @At("RETURN"), cancellable = true, remap = false)
    private void creativearsenal$spear(CallbackInfoReturnable<Float> info) {
        if (VanillaConfig.SPEARS_ON_FOOT.get() && getClass().getName().endsWith("ToolItems$SpearItem")) info.setReturnValue(info.getReturnValue() + SpearTuning.MORE_DAMAGE);
    }
}
