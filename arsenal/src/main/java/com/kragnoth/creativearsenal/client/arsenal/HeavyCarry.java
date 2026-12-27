package com.kragnoth.creativearsenal.client.arsenal;

import com.google.common.reflect.TypeToken;
import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Heavy guns are carried side-on: while one is in the main hand the body is drawn turned GunArmPoses.HEAVY_BODY_TURN
 * degrees toward the gun side (render only: the turn is noted when the entity's render state is extracted and applied
 * to that state just before it is drawn, so the inventory's own body angle is turned too). The arms follow the head,
 * so the barrel still points where the wearer looks.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class HeavyCarry {
    private HeavyCarry() {}

    /** Degrees still to turn; taken off the state once applied, so drawing a state twice turns it once. */
    private static final ContextKey<Float> TURN = new ContextKey<>(CreativeArsenal.id("heavy_carry_turn"));

    private static float turnFor(LivingEntity e) {
        if (e instanceof AbstractIllager illager && !GunArmPoses.illagerHolds(illager.getArmPose())) {
            return 0.0F;                                 // arms folded, casting or cheering: the gun is not out
        }
        if (e.getMainHandItem().getItem() instanceof GunItem gun && gun.stats().hold() == GunStats.Hold.HEAVY
                && !GunItem.isReloading(e.getMainHandItem()) && !(e.getVehicle() instanceof LivingEntity)) {   // a rider's body follows the mount
            return e.getMainArm() == HumanoidArm.RIGHT ? GunArmPoses.HEAVY_BODY_TURN : -GunArmPoses.HEAVY_BODY_TURN;
        }
        return 0.0F;
    }

    @SubscribeEvent
    static void extract(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() {}, (entity, state) -> {
            float turn = turnFor(entity);
            state.setRenderData(TURN, turn == 0.0F ? null : turn);
        });
    }

    @SubscribeEvent
    static void pre(RenderLivingEvent.Pre<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Float turn = state.getRenderData(TURN);
        if (turn != null) {
            state.setRenderData(TURN, null);
            state.bodyRot += turn;
            state.yRot = Mth.wrapDegrees(state.yRot - turn);   // head yaw is relative to the body
        }
    }
}
