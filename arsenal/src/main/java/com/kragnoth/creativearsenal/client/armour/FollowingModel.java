package com.kragnoth.creativearsenal.client.armour;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.neoforged.neoforge.client.ClientHooks;

/**
 * A model that takes its pose from another one. Models are posed when they are drawn, long after they were submitted,
 * so copying the pose at submit time (what 1.21.1 did) is undone by setupAnim. This runs the leader's own setupAnim
 * instead: a zombie's raised arms, an armour stand's pose and mods' animations all carry over.
 */
class FollowingModel extends HumanoidModel<HumanoidRenderState> {
    private final HumanoidModel<?> leader;

    FollowingModel(ModelPart root, HumanoidModel<?> leader) {
        super(root);
        this.leader = leader;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void setupAnim(HumanoidRenderState state) {
        ((HumanoidModel<HumanoidRenderState>) leader).setupAnim(state);   // the state this entity's renderer made for that model
        ClientHooks.copyModelProperties(leader, this);
    }
}
