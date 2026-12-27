package com.kragnoth.creativearsenal.mixin;

import com.kragnoth.creativearsenal.content.armour.LavaSuit;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A full lava suit walks and swims through lava faster: after vanilla's lava move (which halves the motion every
 * tick), the horizontal motion is scaled by the server config lavaSuitSpeed (synced, so players' own clients agree).
 * Same hook point Create uses for its netherite diving boots; the two stack harmlessly.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityLavaSuitMixin extends Entity {
    private LivingEntityLavaSuitMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Inject(method = "travelInLava(Lnet/minecraft/world/phys/Vec3;DZD)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
                    shift = At.Shift.AFTER, ordinal = 0))
    private void creative_arsenal$lavaSuit(Vec3 travel, double gravity, boolean falling, double oldY, CallbackInfo ci) {
        if (LavaSuit.wearsFull((LivingEntity) (Object) this)) {
            double k = ArsenalConfig.lavaSuitSpeed();
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.x * k, v.y, v.z * k);
        }
    }
}
