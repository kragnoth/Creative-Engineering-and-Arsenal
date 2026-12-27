package com.kragnoth.creativearsenal.mixin.client;

import com.kragnoth.creativearsenal.client.arsenal.GunArmPoses;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.illager.IllagerModel;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Illagers hold guns the way players do (GunArmPoses): their model is not a HumanoidModel, so arm poses never reach it. */
@Mixin(IllagerModel.class)
public abstract class IllagerModelGunMixin {
    @Shadow @Final private ModelPart head;
    @Shadow @Final private ModelPart rightArm;
    @Shadow @Final private ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/IllagerRenderState;)V", at = @At("TAIL"))
    private void creative_arsenal$holdGun(IllagerRenderState state, CallbackInfo ci) {
        GunArmPoses.illager(head, rightArm, leftArm, state);
    }
}
