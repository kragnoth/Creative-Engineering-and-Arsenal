package com.kragnoth.creativearsenal.client.vanilla;

import com.kragnoth.creativearsenal.content.vanilla.ThrownSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** Draws the spear's own in-hand picture, point first. The point is in the top left corner of the picture. */
public final class ThrownSpearRenderer extends EntityRenderer<ThrownSpear, ThrownSpearRenderer.State> {
    private static final float LENGTH = 1.7F;   // as large as in a player's hand
    private static final float BEHIND = 0.9F;   // the shaft trails, so only the point goes into what it hits
    private final ItemModelResolver models;

    public ThrownSpearRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getItemModelResolver();
    }

    public static final class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw, pitch;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ThrownSpear spear, State state, float partial) {
        super.extractRenderState(spear, state, partial);
        state.yaw = spear.getYRot(partial);
        state.pitch = spear.getXRot(partial);
        models.updateForNonLiving(state.item, spear.spear(), ItemDisplayContext.NONE, spear);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(state.yaw - 90));
        pose.mulPose(Axis.ZP.rotationDegrees(state.pitch));
        pose.translate(-BEHIND, 0, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-135));
        pose.scale(LENGTH, LENGTH, LENGTH / 2);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
