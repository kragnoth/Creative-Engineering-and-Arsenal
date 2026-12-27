package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.IllagerRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.illager.AbstractIllager.IllagerArmPose;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * How a held gun looks on a player in third person (and to everyone else): the arm is raised to point where the head
 * looks, so the gun always looks held and aimed instead of hanging at the side. Illagers get the same. Poses, added to vanilla's
 * {@code HumanoidModel.ArmPose} through NeoForge's enum extension (META-INF/enumextensions.json names the fields
 * below): one arm out for pistols, both hands for long guns. {@link GunRecoil.Hands#getArmPose} picks between them.
 * The item models' third-person display transforms assume the arm is raised, so this is what makes them sit right.
 * Written from scratch (Iron's Artifice read for the idea only).
 *
 * <p>Angles are radians, offsets are model pixels. Tune with the constants below.
 */
public final class GunArmPoses {
    private GunArmPoses() {}

    /** The holding arm is raised nearly level: -PI/2 is straight ahead; a touch less keeps the elbow natural. */
    private static final float ARM_LEVEL = -1.5F;
    /** Long guns: the shooting arm a hair higher than level, as if braced against the shoulder. */
    private static final float SHOOTING_LIFT = 0.1F;
    /** Long guns: how far the support arm swings across the body toward the fore-end. */
    private static final float SUPPORT_CROSS = 0.8F;
    /** Long guns: the support arm reaches this many pixels forward, toward the fore-end. */
    private static final float SUPPORT_FORWARD = 3.0F;
    /** Reloading: the arms drop to a working pose, the gun held low across the chest (not aimed). */
    private static final float WORK_ARM = -0.75F;
    private static final float WORK_SUPPORT = -0.95F;
    private static final float WORK_INWARD = 0.35F;
    private static final float RAM_SUPPORT = -1.75F;
    private static final float RAM_CROSS = 0.55F;
    private static final float RAM_STROKE = 0.35F;
    /** Crouching tips the vanilla body and arms forward; undo that much so the gun doesn't dive. */
    private static final float CROUCH_COUNTER = 0.4F;

    // constructor: two-handed, leaves the other arm alone (it is posed here), the pose
    public static final EnumProxy<HumanoidModel.ArmPose> ONE_HAND = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false,
            humanoid(GunArmPoses::oneHand));
    public static final EnumProxy<HumanoidModel.ArmPose> TWO_HAND = new EnumProxy<>(HumanoidModel.ArmPose.class, true, true,
            humanoid(GunArmPoses::twoHand));
    public static final EnumProxy<HumanoidModel.ArmPose> HEAVY = new EnumProxy<>(HumanoidModel.ArmPose.class, true, true,
            humanoid(GunArmPoses::heavy));

    /**
     * Heavy guns (hold "heavy": gatlings, field guns, volley guns) are carried under the arm at the hip, the body turned
     * side-on toward the target, like Scorched Guns' minigun carry (read for the idea only). Their models keep Scorched
     * Guns' third-person pitch (about 67 degrees), which levels the barrel with the arm this low. The body turn is
     * HeavyCarry (a render-time body yaw); the arms take the head's yaw, so the barrel still points where the head looks.
     */
    public static final float HEAVY_BODY_TURN = 45.0F;           // degrees, toward the gun side
    private static final float HEAVY_ARM = (float) Math.toRadians(-22.0);   // with the ~67 degree model pitch: barrel level (tools/stylekit/gun_muzzles.py checks)
    private static final float HEAVY_SUPPORT = (float) Math.toRadians(-45.0);
    private static final float HEAVY_SUPPORT_CROSS = (float) Math.toRadians(75.0);
    private static final float HEAVY_PITCH_FOLLOW = 1.0F;        // how much of the head's pitch the carry follows

    public static HumanoidModel.ArmPose of(GunStats.Hold hold) {
        return switch (hold) {
            case ONE_HAND -> ONE_HAND.getValue();
            case HEAVY -> HEAVY.getValue();
            default -> TWO_HAND.getValue();
        };
    }

    /** The reload of the gun being held, or null when neither hand is reloading one. */
    private record Working(GunStats stats, GunAnim.Reload reload) {
        static @Nullable Working of(ArmedEntityRenderState entity) {
            Working main = of(entity.getMainHandItemStack());
            return main != null ? main : of(entity.getUseItemStackForArm(entity.mainArm.getOpposite()));
        }

        private static @Nullable Working of(ItemStack stack) {
            Minecraft mc = Minecraft.getInstance();
            if (!(stack.getItem() instanceof GunItem gun) || !GunItem.isReloading(stack) || mc.level == null) {
                return null;
            }
            float now = mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            GunAnim.Reload reload = GunAnim.reloadOf(stack, gun.stats(), now);
            return reload.active() ? new Working(gun.stats(), reload) : null;
        }
    }

    /** 0 aiming .. 1 fully in the reload working pose (the same timing the gun itself follows). */
    private static float working(ArmedEntityRenderState entity) {
        Working working = Working.of(entity);
        return working == null ? 0.0F : GunAnim.arms(working.stats(), working.reload());
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Kept for the resource-reload hook (nothing cached any more). */
    public static void clearCache() {}

    /** The parts a pose moves: an illager has them too, but its model is no HumanoidModel. */
    private record Body(ModelPart head, ModelPart rightArm, ModelPart leftArm, boolean crouching) {
        ModelPart arm(HumanoidArm side) {
            return side == HumanoidArm.RIGHT ? rightArm : leftArm;
        }
    }

    private static IArmPoseTransformer humanoid(Pose pose) {
        return (model, entity, side) -> pose.apply(new Body(model.head, model.rightArm, model.leftArm, entity.isCrouching), entity, side);
    }

    private interface Pose {
        void apply(Body body, ArmedEntityRenderState entity, HumanoidArm side);
    }

    /** Whether an illager in this pose has its gun out: not with folded arms, casting or cheering. */
    public static boolean illagerHolds(IllagerArmPose pose) {
        return pose == IllagerArmPose.NEUTRAL || pose == IllagerArmPose.ATTACKING || pose == IllagerArmPose.BOW_AND_ARROW;
    }

    /**
     * The same grips for illagers (IllagerModelGunMixin, after the model's own animation). Vanilla would swing the gun like
     * an axe or let it hang.
     */
    public static void illager(ModelPart head, ModelPart rightArm, ModelPart leftArm, IllagerRenderState state) {
        if (!(state.getMainHandItemStack().getItem() instanceof GunItem gun) || !illagerHolds(state.armPose)) {
            return;
        }
        // undo the axe or bow pose: both arms as when walking or riding
        float swing = Mth.cos(state.walkAnimationPos * 0.6662F) * state.walkAnimationSpeed;
        rightArm.setRotation(state.isRiding ? -(float) Math.PI / 5.0F : -swing, 0.0F, 0.0F);
        leftArm.setRotation(state.isRiding ? -(float) Math.PI / 5.0F : swing, 0.0F, 0.0F);
        Body body = new Body(head, rightArm, leftArm, false);
        switch (gun.stats().hold()) {
            case ONE_HAND -> oneHand(body, state, state.mainArm);
            case HEAVY -> heavy(body, state, state.mainArm);
            default -> twoHand(body, state, state.mainArm);
        }
        AnimationUtils.bobArms(rightArm, leftArm, state.ageInTicks);
    }

    /** Pistols and revolvers: the holding arm out toward the look direction, the other arm left to vanilla. */
    private static void oneHand(Body model, ArmedEntityRenderState entity, HumanoidArm side) {
        ModelPart holding = model.arm(side);
        holding.yRot = model.head().yRot;
        holding.xRot = ARM_LEVEL + model.head().xRot;
        float w = working(entity);
        if (w > 0.0F) {                                               // reloading: arm bent low, gun in front of the chest
            holding.xRot = lerp(holding.xRot, WORK_ARM, w);
            holding.yRot = lerp(holding.yRot, side == HumanoidArm.RIGHT ? -WORK_INWARD : WORK_INWARD, w);
        }
        if (model.crouching()) {
            holding.xRot -= CROUCH_COUNTER;
        }
    }

    /** Rifles, shotguns, heavy and fuel guns: both hands on the gun, the support arm crossing to the fore-end. */
    private static void twoHand(Body model, ArmedEntityRenderState entity, HumanoidArm side) {
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart shooting = model.arm(side);
        ModelPart support = model.arm(right ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
        shooting.yRot = model.head().yRot;
        shooting.xRot = -(float) Math.PI / 2.0F + SHOOTING_LIFT + model.head().xRot;
        support.yRot = (right ? SUPPORT_CROSS : -SUPPORT_CROSS) + model.head().yRot;
        support.xRot = ARM_LEVEL + model.head().xRot;
        support.z -= SUPPORT_FORWARD;
        float w = working(entity);
        if (w > 0.0F) {                                               // reloading: both arms low, gun across the chest
            shooting.xRot = lerp(shooting.xRot, WORK_ARM, w);
            shooting.yRot = lerp(shooting.yRot, right ? -WORK_INWARD : WORK_INWARD, w);
            support.xRot = lerp(support.xRot, WORK_SUPPORT, w);
            support.yRot = lerp(support.yRot, right ? SUPPORT_CROSS : -SUPPORT_CROSS, w);
            Working working = Working.of(entity);
            float up = working == null ? 0.0F : GunAnim.upright(working.stats(), working.reload());
            if (up > 0.0F) {                                          // muzzle-loader: the free hand at the muzzle, ramming
                support.xRot = lerp(support.xRot, RAM_SUPPORT + RAM_STROKE * GunAnim.ramrod(working.stats(), working.reload()), up);
                support.yRot = lerp(support.yRot, right ? RAM_CROSS : -RAM_CROSS, up);
            }
        }
        if (model.crouching()) {
            shooting.xRot -= CROUCH_COUNTER;
            support.xRot -= CROUCH_COUNTER;
        }
    }

    /** Heavy guns: the gun arm low at the hip, the support arm across the body onto the barrel shroud. */
    private static void heavy(Body model, ArmedEntityRenderState entity, HumanoidArm side) {
        boolean right = side == HumanoidArm.RIGHT;
        ModelPart gunArm = model.arm(side);
        ModelPart support = model.arm(right ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
        float pitch = model.head().xRot * HEAVY_PITCH_FOLLOW;
        gunArm.yRot = model.head().yRot;
        gunArm.xRot = HEAVY_ARM + pitch;
        support.yRot = model.head().yRot + (right ? HEAVY_SUPPORT_CROSS : -HEAVY_SUPPORT_CROSS);
        support.xRot = HEAVY_SUPPORT + pitch * 0.5F;
        float w = working(entity);
        if (w > 0.0F) {
            support.xRot = lerp(support.xRot, WORK_SUPPORT, w);
        }
        if (model.crouching()) {
            gunArm.xRot -= CROUCH_COUNTER;
            support.xRot -= CROUCH_COUNTER;
        }
    }
}
