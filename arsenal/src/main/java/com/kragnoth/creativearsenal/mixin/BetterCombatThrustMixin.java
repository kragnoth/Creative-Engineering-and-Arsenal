package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.content.vanilla.BetterCombatThrust;
import com.kragnoth.creativearsenal.content.vanilla.PlantedThrust;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only there with Better Combat installed. */
@Pseudo
@Mixin(targets = "net.bettercombat.logic.PlayerAttackHelper", remap = false)
abstract class BetterCombatThrustMixin {
    @Inject(method = "getCurrentAttack", at = @At("RETURN"), cancellable = true, remap = false)
    private static void creativearsenal$planted(Player player, int combo, CallbackInfoReturnable<Object> info) {
        if (info.getReturnValue() == null || !PlantedThrust.ready(player)) return;
        Object thrust = BetterCombatThrust.of(info.getReturnValue());
        if (thrust != null) info.setReturnValue(thrust);
    }
}
