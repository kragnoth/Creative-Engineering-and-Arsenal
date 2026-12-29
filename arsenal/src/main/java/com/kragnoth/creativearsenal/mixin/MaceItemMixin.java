package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.content.vanilla.MaceSlam;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MaceItem.class)
abstract class MaceItemMixin {
    @Shadow
    private static void knockback(Level level, Entity attacker, Entity entity) {}

    @Inject(method = "hurtEnemy", at = @At("HEAD"))
    private void creativearsenal$slam(ItemStack mace, LivingEntity mob, LivingEntity attacker, CallbackInfo info) {
        if (!MaceSlam.slams(attacker)) return;
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.MACE_SMASH_GROUND, attacker.getSoundSource(), 1.0F, 1.0F);
        knockback(attacker.level(), attacker, mob);
    }
}
