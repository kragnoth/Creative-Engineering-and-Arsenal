package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.content.arsenal.BulletEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * Rounds in flight. Ones with a 3D item model (the Grenade Round) fly nose first along their path, like an arrow;
 * flat-sprite rounds (rocket, harpoon bolt) keep the camera-facing sprite; balls and heavy rounds draw nothing (their
 * trace is TracerRenderer). The 3D models stand nose up (+y), so the nose is turned onto the flight direction.
 */
public final class BulletRenderer extends ThrownItemRenderer<BulletEntity> {
    private static final float SCALE = 0.75F;

    private static final class State extends ThrownItemRenderState {
        float yRot, xRot;
        boolean solid;
    }

    private final ItemModelResolver items;

    public BulletRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, 0.35F, false);
        items = ctx.getItemModelResolver();
    }

    @Override
    public ThrownItemRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BulletEntity bullet, ThrownItemRenderState state, float partial) {
        super.extractRenderState(bullet, state, partial);
        State s = (State) state;
        s.yRot = Mth.lerp(partial, bullet.yRotO, bullet.getYRot());
        s.xRot = Mth.lerp(partial, bullet.xRotO, bullet.getXRot());
        s.solid = !state.item.isEmpty() && GunItemModel.solid(state.item);
        if (s.solid) {
            items.updateForNonLiving(state.item, bullet.getItem(), ItemDisplayContext.NONE, bullet);
        }
    }

    @Override
    public void submit(ThrownItemRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.item.isEmpty() || state.ageInTicks < 2.0F && state.distanceToCameraSq < 12.25) {
            return;   // nothing to draw, or in the shooter's face on its first frames
        }
        State s = (State) state;
        if (!s.solid) {
            super.submit(state, pose, collector, camera);
            return;
        }
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(s.yRot));             // as arrows do
        pose.mulPose(Axis.XP.rotationDegrees(90.0F - s.xRot));     // nose (+y) onto the path
        pose.scale(SCALE, SCALE, SCALE);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
