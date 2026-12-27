package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * How firing looks (replacing the vanilla use dip, see ItemInHandRendererGunMixin). First person: each shot snaps the gun
 * back toward the camera and tips the muzzle up with a little sideways sway, then it settles over a few ticks; the view
 * climbs by the gun's recoil spread over a few frames instead of in one jump. Third person: see GunArmPoses (every gun
 * is held raised and aimed where the player looks: pistols one-handed, long guns two-handed). Written from scratch (Scorched Guns read for the
 * idea only).
 */
public final class GunRecoil {
    private GunRecoil() {}

    private static float shotAt = -100.0F;      // client game time of the last shot
    private static float strength;              // that gun's recoil (degrees)
    private static float sway;                  // -1..1, this shot's sideways twist
    private static float cameraLeft, cameraYawLeft;

    /** A shot from the local player: start the hand kick and queue the view climb. */
    static void shot(Player player, GunStats s) {
        var level = player.level();
        shotAt = level.getGameTime();
        strength = s.recoil();
        sway = player.getRandom().nextFloat() * 2.0F - 1.0F;
        cameraLeft += s.recoil();
        cameraYawLeft += sway * s.recoil() * 0.4F;
    }

    /** Ticks since the local player's last shot at this client time (game time + partial tick); huge if none yet. */
    static float sinceShot(float now) {
        return shotAt < 0.0F ? GunAnim.NO_SHOT : now - shotAt;
    }

    /** 0..1: rises over the first tick after a shot, then decays. */
    private static float kick(float partial) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return 0.0F;
        }
        float t = level.getGameTime() + partial - shotAt;
        if (t < 0.0F || t > 12.0F) {
            return 0.0F;
        }
        return t < 1.0F ? t : (float) Math.exp(-(t - 1.0F) / 2.2F);
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent event) {
            GunItem.clientShot = GunRecoil::shot;
        }

        @SubscribeEvent
        public static void extensions(RegisterClientExtensionsEvent event) {
            event.registerItem(new Hands(), ModArsenal.ITEMS.getEntries().stream()
                    .map(e -> e.get()).filter(i -> i instanceof GunItem).toArray(net.minecraft.world.item.Item[]::new));
        }
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    public static final class Frame {
        /** The view climb, eased in over about three ticks. */
        @SubscribeEvent
        public static void frame(RenderFrameEvent.Pre event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null || cameraLeft <= 0.01F && Math.abs(cameraYawLeft) <= 0.01F) {
                cameraLeft = 0.0F;
                cameraYawLeft = 0.0F;
                return;
            }
            float f = Math.min(1.0F, event.getPartialTick().getRealtimeDeltaTicks() * 0.45F);
            float pitch = cameraLeft * f;
            float yaw = cameraYawLeft * f;
            cameraLeft -= pitch;
            cameraYawLeft -= yaw;
            player.setXRot(player.getXRot() - pitch);
            player.setYRot(player.getYRot() + yaw);
        }
    }

    /** First-person placement plus kick; third-person two-handed aim for long guns. */
    static final class Hands implements IClientItemExtensions {
        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial,
                float equip, float swing) {
            int side = arm == HumanoidArm.RIGHT ? 1 : -1;
            pose.translate(side * 0.56F, -0.52F + equip * -0.6F, -0.72F);   // vanilla's resting hand position, no swing
            if (stack != player.getMainHandItem()) {
                return true;
            }
            if (GunParts.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()) == null
                    && stack.getItem() instanceof GunItem gun) {            // unsplit guns: reload motion on the hand
                GunAnim.hand(pose, gun.stats(), GunAnim.reloadOf(stack, gun.stats(), player.level().getGameTime() + partial), side);
            }
            float k = kick(partial);
            if (k <= 0.0F) {
                return true;
            }
            float scale = Math.min(strength, 16.0F) / 8.0F;
            pose.translate(0.0F, 0.0F, 0.10F * k * scale);                  // driven back into the shoulder
            pose.translate(0.0F, -0.05F, 0.15F);                            // tip about the grip, not the muzzle
            pose.mulPose(Axis.XP.rotationDegrees(strength * 1.3F * k));     // muzzle rises
            pose.mulPose(Axis.YP.rotationDegrees(side * sway * strength * 0.35F * k));
            pose.mulPose(Axis.ZP.rotationDegrees(sway * strength * 0.25F * k));
            pose.translate(0.0F, 0.05F, -0.15F);
            return true;
        }

        /**
         * Third-person arm pose (GunArmPoses), for the local player and everyone else. The main hand gets the gun's own
         * grip (one hand or two); a gun in the offhand is always held out one-handed, since two-handed poses only work
         * from the main hand.
         */
        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            if (!(stack.getItem() instanceof GunItem gun)) {
                return null;
            }
            return GunArmPoses.of(hand == InteractionHand.MAIN_HAND ? gun.stats().hold() : GunStats.Hold.ONE_HAND);
        }
    }
}
