package com.kragnoth.creativearsenal.client.armour;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** The undersuit's skin-tight body, in the pose of the wearer's own model. No Curios types here (see UndersuitRenderer). */
final class UndersuitModel extends FollowingModel {
    private static final Map<HumanoidModel<?>, UndersuitModel> BY_WEARER = new HashMap<>();

    private UndersuitModel(ModelPart root, HumanoidModel<?> wearer) {
        super(root, wearer);
    }

    static UndersuitModel on(HumanoidModel<?> wearer) {
        return BY_WEARER.computeIfAbsent(wearer, w -> new UndersuitModel(layer().bakeRoot(), w));
    }

    /** Entity models are rebuilt on a resource reload: forget the old ones. */
    static void clear() {
        BY_WEARER.clear();
    }

    @Override
    public void setupAnim(HumanoidRenderState state) {
        super.setupAnim(state);
        // hidden parts of the wearer do not hide the suit
        head.visible = body.visible = rightArm.visible = leftArm.visible = rightLeg.visible = leftLeg.visible = true;
        hat.visible = false;
    }

    private static LayerDefinition layer() {
        CubeDeformation body = new CubeDeformation(0.3F);
        MeshDefinition mesh = HumanoidModel.createMesh(body, 0.0F);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, new CubeDeformation(0.55F)),
                PartPose.ZERO).addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4, 12, 4, body),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4, 12, 4, body),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
