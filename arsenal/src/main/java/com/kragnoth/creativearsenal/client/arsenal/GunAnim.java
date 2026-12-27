package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.content.arsenal.ReloadSounds;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Vector3fc;

/**
 * The motion of a gun's parts, as pure functions of time (nothing is stored, so it can never desync). Two things drive
 * it: ticks since the local player's last shot (fire: hammer falls and re-cocks, bolt / slide / pump cycles), and the
 * gun's timed reload read from the stack ({@link Reload}). Reloads are animated by mechanism (the gun's
 * {@link ReloadSounds} set, so what you see matches what you hear):
 * <ul>
 * <li>magazine: the gun cants, the magazine drops out, a fresh one is slammed home, the bolt / slide is racked;</li>
 * <li>revolver: rolled over, the cylinder swings out and turns a chamber per round, swings back in;</li>
 * <li>lever and tube: rolled to show the loading gate, a push per round; a tube gun pumps when done;</li>
 * <li>bolt: rolled, bolt held back while rounds go in, then run home;</li>
 * <li>break-action and single-shot: the muzzle drops open, a push per round, snapped shut;</li>
 * <li>muzzle-loader: raised muzzle-up, powder poured, three ramrod strokes, lowered, hammer drawn back;</li>
 * <li>fuel tank: lowered and turned, the canister twisted off and on.</li>
 * </ul>
 * Distances are model pixels, 16 to a block; the muzzle points to -z, so the back of the gun is +z; +X rotation lifts
 * the muzzle. Roll directions are a guess until seen in game: flip {@link #ROLL_SIGN} if guns roll the wrong way.
 * Written from scratch (Scorched Guns read for the idea only).
 */
final class GunAnim {
    private GunAnim() {}

    /** 0..1..: no shot yet / long ago is a very large value. */
    static final float NO_SHOT = 1000.0F;
    /** +1 rolls the gun's right side (+x) up toward the holder; -1 the other way. */
    static final float ROLL_SIGN = 1.0F;

    /**
     * Where the gun is in its reload. {@code step}: 0..1 through the current timed step (the whole reload, or one round
     * for one-at-a-time guns), -1 when not reloading. {@code since}: ticks since the whole reload began. {@code loaded}:
     * rounds in the gun now. {@code lastStep}: this round fills it (one-at-a-time), so the gun closes up as it ends.
     */
    record Reload(float step, float since, int loaded, boolean lastStep) {
        static final Reload IDLE = new Reload(-1.0F, 0.0F, 0, false);

        boolean active() {
            return step >= 0.0F;
        }
    }

    private static float ease(float x) {
        x = Math.max(0.0F, Math.min(1.0F, x));
        return x * x * (3.0F - 2.0F * x);
    }

    /** 0 before a, 1 after b, eased between. */
    private static float ramp(float t, float a, float b) {
        return ease((t - a) / (b - a));
    }

    /** 0 outside a..b, a single smooth hump inside. */
    private static float bump(float t, float a, float b) {
        return t <= a || t >= b ? 0.0F : (float) Math.sin(Math.PI * (t - a) / (b - a));
    }

    private static void px(PoseStack pose, float x, float y, float z) {
        pose.translate(x / 16.0F, y / 16.0F, z / 16.0F);
    }

    private static boolean magazine(GunStats s) {
        return s.reloadStyle() == GunStats.Reload.MAGAZINE;
    }

    /** How far into the one-at-a-time loading pose: eased in from the start, out over the last round. */
    private static float held(Reload r) {
        float in = ramp(r.since(), 0.0F, 5.0F);
        return r.lastStep() ? in * (1.0F - ramp(r.step(), 0.65F, 0.95F)) : in;
    }

    /** Whole-reload pose for a single timed step: in over [0, a], out over [b, c]. */
    private static float window(float p, float a, float b, float c) {
        return ramp(p, 0.0F, a) - ramp(p, b, c);
    }

    /** The reload state of a gun stack at client time {@code now} (from its synced components, so any player's gun). */
    static Reload reloadOf(net.minecraft.world.item.ItemStack stack, GunStats s, float now) {
        Long at = stack.get(com.kragnoth.creativearsenal.registry.ModArsenal.RELOAD_AT.get());
        Integer len = stack.get(com.kragnoth.creativearsenal.registry.ModArsenal.RELOAD_LEN.get());
        if (at == null || len == null || len <= 0) {
            return Reload.IDLE;
        }
        Long began = stack.get(com.kragnoth.creativearsenal.registry.ModArsenal.RELOAD_BEGAN.get());
        int loaded = com.kragnoth.creativearsenal.content.arsenal.GunItem.loaded(stack);
        float step = Math.max(0.0F, Math.min(1.0F, 1.0F - (at - now) / len));
        float since = began == null ? 100.0F : Math.max(0.0F, now - began);
        return new Reload(step, since, loaded, s.reloadStyle() == GunStats.Reload.ROUNDS && loaded + 1 >= s.capacity());
    }

    // ---- the whole gun ----

    /** Third person: the arms drop by about 43 degrees to reload (GunArmPoses), so the gun is tipped back up by this much. */
    private static final float LIFT = 20.0F;
    private static final float LIFT_MUZZLE = 45.0F;                   // muzzle-loaders: on top of their own 55, upright

    /** 0..1: how far the arms are in the reload working pose: in over 4 ticks, out as the reload ends. */
    static float arms(GunStats s, Reload r) {
        if (!r.active()) {
            return 0.0F;
        }
        float in = ramp(r.since(), 0.0F, 4.0F);
        return s.reloadStyle() != GunStats.Reload.ROUNDS || r.lastStep() ? in * (1.0F - ramp(r.step(), 0.90F, 1.0F)) : in;
    }

    /** 0..1: how far a muzzle-loader is stood upright. */
    static float upright(GunStats s, Reload r) {
        return r.active() && s.reloadStyle() == GunStats.Reload.MUZZLE ? window(r.step(), 0.15F, 0.80F, 0.92F) : 0.0F;
    }

    /** 0..1: three strokes of the ramrod down a muzzle-loader's barrel. */
    static float ramrod(GunStats s, Reload r) {
        float p = r.step();
        return r.active() && s.reloadStyle() == GunStats.Reload.MUZZLE && p > 0.38F && p < 0.78F
                ? (float) Math.abs(Math.sin(Math.PI * 3.0F * (p - 0.38F) / 0.40F)) : 0.0F;
    }

    /**
     * The whole gun's motion while reloading. First person ({@code grip} null): about the middle of the gun. Third
     * person: about {@code grip}, the point in the holding hand (blocks, model space), so the gun never leaves it.
     */
    static void gun(PoseStack pose, GunStats s, Reload r, @org.jspecify.annotations.Nullable Vector3fc grip) {
        if (!r.active()) {
            return;
        }
        float p = r.step();
        ReloadSounds m = s.sounds();
        float pitch = 0.0F, roll = 0.0F, yaw = 0.0F, dy = 0.0F, dz = 0.0F, pivotZ = 8.0F;
        switch (s.reloadStyle()) {
            case MAGAZINE -> {
                float env = (float) Math.sin(Math.PI * p);
                float slam = bump(p, 0.78F, 0.90F);
                roll = -18.0F * env;                                  // canted so the magazine well opens to the side
                pitch = -8.0F * env + 3.0F * slam;                    // muzzle dips, then kicks as the magazine seats
            }
            case ROUNDS -> {
                float h = held(r);
                float push = bump(p, 0.30F, 0.55F);                   // a round pressed home
                if (m == ReloadSounds.REVOLVER) {
                    roll = 35.0F * h;
                    pitch = 12.0F * h;
                    dz = 0.6F * push;
                } else if (m == ReloadSounds.BOLT) {
                    roll = -22.0F * h;
                    pitch = 6.0F * h;
                    dy = -0.7F * push;                                // thumbed down into the magazine
                } else if (m == ReloadSounds.TUBE) {
                    roll = -30.0F * h;                                // port under the receiver turned to the loading hand
                    pitch = -10.0F * h;                               // muzzle down and forward, held low
                    dy = -2.0F * h;
                    dz = 0.8F * push;
                    pivotZ = 9.0F;                                    // turn about the middle of the gun, not the stock
                } else if (m == ReloadSounds.BREAK_ACTION) {
                    pitch = -30.0F * h;                               // muzzle drops: the action broken open
                    dz = 0.6F * push;
                    pivotZ = 12.5F;                                   // about the breech hinge (the muzzle end is near z 6.5)
                    if (r.lastStep()) {
                        pitch += 4.0F * bump(p, 0.90F, 1.0F);         // snapped shut
                    }
                } else {                                              // lever and any other loading gate
                    roll = -30.0F * h;
                    pitch = 8.0F * h;
                    dz = 0.7F * push;
                    if (r.lastStep()) {
                        pitch -= 6.0F * bump(p, 0.85F, 0.97F);        // the lever worked
                    }
                }
            }
            case MUZZLE -> {
                float up = upright(s, r);
                pitch = 55.0F * up;                                   // stood muzzle-up
                dy = -3.0F * up;
                dz = 2.0F * up;
                roll = 6.0F * (float) Math.sin(p * 60.0F) * bump(p, 0.15F, 0.36F);   // shaking the powder in
                dy -= 1.2F * ramrod(s, r);                                  // three ramrod strokes
                pitch += 3.0F * bump(p, 0.93F, 1.0F);                 // hammer drawn back against the thumb
            }
            case FIXED -> {
                if (m == ReloadSounds.TANK || m == ReloadSounds.BELT) {
                    float down = window(p, 0.20F, 0.80F, 0.95F);
                    dy = -3.0F * down;
                    roll = 25.0F * down;
                    pitch = -10.0F * down;
                    yaw = 8.0F * (float) Math.sin(p * 40.0F) * bump(p, 0.38F, 0.68F);   // canister twisted off and on
                    dy -= 1.0F * bump(p, 0.48F, 0.58F);
                } else {                                              // single shot: break open, round in, shut
                    float open = window(p, 0.20F, 0.75F, 0.88F);
                    pitch = -35.0F * open + 4.0F * bump(p, 0.88F, 0.97F);
                    dz = 0.7F * bump(p, 0.42F, 0.58F);
                    if (m == ReloadSounds.ROCKET || m == ReloadSounds.HARPOON) {
                        pitch = 15.0F * open;                         // muzzle-loaded tube: raised, slid in from the front
                        dz = -1.2F * bump(p, 0.35F, 0.65F);
                    }
                }
            }
        }
        float pivotX = 8.0F, pivotY = 4.0F;
        if (grip != null) {
            pivotX = grip.x() * 16.0F;
            pivotY = grip.y() * 16.0F;
            pivotZ = grip.z() * 16.0F;
            dy = 0.0F;                                                // the hand stays closed on it
            dz = 0.0F;
            if (s.reloadStyle() == GunStats.Reload.MUZZLE) {
                pitch += LIFT_MUZZLE * upright(s, r);
            } else if (s.hold() != GunStats.Hold.HEAVY) {             // a heavy gun's arm stays at the hip
                pitch += LIFT * arms(s, r);
            }
        }
        px(pose, pivotX, pivotY, pivotZ);
        px(pose, 0.0F, dy, dz);
        pose.mulPose(Axis.ZP.rotationDegrees(ROLL_SIGN * roll));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        px(pose, -pivotX, -pivotY, -pivotZ);
    }

    // ---- the round going in ----

    /**
     * Where each split gun takes a round (model pixels): the port it goes into and the offset it comes from.
     * One-at-a-time guns show a round per step; break-action / single-shot guns one round mid-reload; muzzle-loaders
     * the ball going down the muzzle. Picked from the models' bounds, so tune here if a round misses its port.
     */
    /** {@code level}: the round keeps lying along the gun, nose to the muzzle, instead of turning to its path. */
    private record Port(float x, float y, float z, float fromX, float fromY, float fromZ, boolean noseOut, boolean level) {
        Port(float x, float y, float z, float fromX, float fromY, float fromZ) {
            this(x, y, z, fromX, fromY, fromZ, false, false);
        }
    }

    /** Guns whose loaded round stays in sight at its port (the launcher's grenade sits on the muzzle until fired). */
    private static final java.util.Set<String> SHOWS_LOADED = java.util.Set.of("grenade_launcher");

    private static final java.util.Map<String, Port> PORTS = java.util.Map.ofEntries(
            java.util.Map.entry("pump_shotgun", new Port(8.0F, 1.6F, 11.5F, 0.0F, -5.0F, 2.0F)),     // up into the port under the receiver
            java.util.Map.entry("lever_rifle", new Port(8.8F, 3.0F, 13.0F, 5.0F, -1.0F, 2.0F)),      // the loading gate on the right side
            java.util.Map.entry("bolt_action_rifle", new Port(8.0F, 4.6F, 10.8F, 0.0F, 5.0F, 0.0F)), // down into the open action
            java.util.Map.entry("six_shot_revolver", new Port(8.0F, 5.0F, 13.1F, 0.0F, 1.0F, 5.0F)), // the top chamber, from behind (drum is swung out)
            java.util.Map.entry("coach_gun", new Port(8.0F, 4.0F, 12.5F, 0.0F, 2.0F, 5.0F)),         // into the open breech
            java.util.Map.entry("flare_pistol", new Port(8.0F, 4.5F, 12.5F, 0.0F, 2.0F, 5.0F)),
            java.util.Map.entry("grenade_launcher", new Port(8.0F, 3.55F, 6.0F, 0.0F, 4.0F, 0.0F, false, true)),   // laid along the top of the front rail
            java.util.Map.entry("magnum_revolver", new Port(8.0F, 4.6F, 12.6F, 0.0F, 1.0F, 5.0F)),  // kitbashed: top chamber of the cylinder
            java.util.Map.entry("choir_rifle", new Port(8.0F, 5.0F, 11.5F, 0.0F, 5.0F, 0.0F)),      // down into the action
            java.util.Map.entry("pipe_pistol", new Port(8.0F, 4.3F, 2.8F, 0.0F, 3.0F, -3.0F)),      // down the pipe
            java.util.Map.entry("harpoon_gun", new Port(8.0F, 3.0F, -3.0F, 0.0F, 1.0F, -6.0F, true, false)),   // into the front, barb out
            java.util.Map.entry("lightning_fork", new Port(8.0F, 5.6F, 8.8F, 0.0F, 5.0F, 0.0F)),     // relic: down into the action, bolt held open
            java.util.Map.entry("blasphemy", new Port(8.0F, 3.0F, 3.6F, 0.0F, 1.5F, -6.0F, true, false)),   // relic mortar: dropped in the muzzle, nose out
            java.util.Map.entry("rocket_tube", new Port(8.0F, 3.2F, -2.5F, 0.0F, 1.0F, -6.0F, true, false)),   // slid into the front of the tube
            java.util.Map.entry("flintlock_pistol", new Port(8.0F, 4.5F, 3.0F, 0.0F, 3.0F, -3.0F)),  // down the muzzle
            java.util.Map.entry("musket", new Port(8.0F, 4.5F, 0.5F, 0.0F, 3.0F, -3.0F)),
            java.util.Map.entry("blunderbuss", new Port(8.0F, 4.5F, 1.8F, 0.0F, 3.0F, -3.0F)),
            java.util.Map.entry("scrap_shotgun", new Port(8.0F, 4.5F, 2.1F, 0.0F, 3.0F, -3.0F)));

    /** 0..1 along a round's path into the gun right now, or -1 if no round is in view. */
    private static float roundPath(GunStats s, Reload r) {
        if (!r.active()) {
            return -1.0F;
        }
        float p = r.step();
        float a, b;
        switch (s.reloadStyle()) {
            case ROUNDS -> { a = 0.05F; b = 0.45F; }                  // every step is a round
            case MUZZLE -> { a = 0.20F; b = 0.38F; }                  // ball and wad go down before the ramrod
            case FIXED -> { a = 0.30F; b = 0.55F; }
            default -> { return -1.0F; }
        }
        return p < a || p > b ? -1.0F : ramp(p, a, b * 0.92F + a * 0.08F);
    }

    /** Whether a round shows right now (so the caller can skip resolving its model). */
    static boolean showsRound(String gunId, GunStats s, Reload r) {
        return roundAt(gunId, s, r) >= 0.0F;
    }

    /** 0..1 along the round's path into this gun's port, 1 while it sits there in sight, -1 when none shows. */
    private static float roundAt(String gunId, GunStats s, Reload r) {
        Port port = PORTS.get(gunId);
        float u = port == null ? -1.0F : roundPath(s, r);
        if (u < 0.0F && port != null && SHOWS_LOADED.contains(gunId)) {
            boolean inAlready = r.active() && s.reloadStyle() != GunStats.Reload.ROUNDS && r.step() > 0.5F;
            if (r.loaded() > 0 || inAlready) {
                u = 1.0F;                                             // seated, until it's fired
            }
        }
        return u;
    }

    /**
     * Moves the pose to where the round is now and returns true, or returns false when no round shows. The round is
     * drawn by the caller (GunItemModel) as the gun's ammo item. For the revolver the port follows the swung-out drum.
     */
    static boolean round(PoseStack pose, String gunId, GunStats s, Reload r, boolean flatSprite) {
        float u = roundAt(gunId, s, r);
        if (u < 0.0F) {
            return false;
        }
        Port port = PORTS.get(gunId);
        float left = 1.0F - u;
        float x = port.x() + port.fromX() * left, y = port.y() + port.fromY() * left, z = port.z() + port.fromZ() * left;
        if (s.sounds() == ReloadSounds.REVOLVER) {
            float out = held(r);
            x -= 2.6F * out * ROLL_SIGN;
            y -= 0.8F * out;
        }
        px(pose, x, y, z);
        float len = (float) Math.sqrt(port.fromX() * port.fromX() + port.fromY() * port.fromY() + port.fromZ() * port.fromZ());
        if (len > 0.0F && !port.level()) {                            // lie along the way it travels
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(port.fromX(), port.fromZ())));
            pose.mulPose(Axis.XP.rotation((float) -Math.asin(port.fromY() / len)));
            if (port.noseOut()) {
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));        // goes on tail first, nose pointing back out
            }
        }
        if (flatSprite) {
            pose.mulPose(Axis.YP.rotationDegrees(90.0F));             // the flat item sprite seen from the side
        }                                                             // (3D rounds: their fixed display points the nose in)
        pose.scale(0.3F, 0.3F, 0.3F);
        return true;
    }

    /** False while a part is out of the gun and out of sight (the old magazine, after it has dropped away). */
    static boolean visible(String role, GunStats s, Reload r) {
        return !(role.equals("mag") && magazine(s) && r.active() && r.step() >= 0.30F && r.step() < 0.55F);
    }

    // ---- moving parts ----

    /** Moves one part about its own pivot. sinceShot is ticks since the local shot (NO_SHOT: none). */
    static void part(PoseStack pose, String role, GunParts.Part part, GunStats s, float sinceShot, Reload r) {
        switch (role) {
            case "hammer" -> hammer(pose, part, s, sinceShot, r);
            case "bolt", "slide" -> px(pose, 0.0F, 0.0F, boltBack(role, s, sinceShot, r));
            case "mag" -> mag(pose, part, s, r);
            case "drum" -> drum(pose, part, s, r);
            case "barrels" -> barrels(pose, part, s, sinceShot);
            default -> { }
        }
    }

    /** How far back a bolt / slide / pump fore-end sits, in pixels. */
    private static float boltBack(String role, GunStats s, float sinceShot, Reload r) {
        float travel = role.equals("bolt") && !s.isAuto() ? 4.0F : 3.0F;
        float back = 0.0F;
        if (sinceShot < 30.0F) {
            back = fireCycle(sinceShot, s, role.equals("slide") || s.cooldown() <= 12);
        }
        if (r.active()) {
            float p = r.step();
            if (magazine(s)) {                                        // racked once the new magazine is in
                back = Math.max(back, ramp(p, 0.82F, 0.90F) - ramp(p, 0.90F, 0.98F));
            } else if (s.reloadStyle() == GunStats.Reload.ROUNDS) {
                if (s.sounds() == ReloadSounds.BOLT) {
                    back = Math.max(back, held(r));                   // held open while it's fed, run home at the end
                } else if (s.sounds() == ReloadSounds.TUBE && r.lastStep()) {
                    back = Math.max(back, bump(p, 0.70F, 1.0F));      // pumped once it's full
                }
            }
        }
        return back * travel;
    }

    /** The hammer: falls with a shot and is re-cocked; a muzzle-loader's stays down until the end of its reload. */
    private static void hammer(PoseStack pose, GunParts.Part part, GunStats s, float t, Reload r) {
        float down = t < 14.0F ? ramp(t, 0.0F, 0.8F) - ramp(t, 5.0F, 13.0F) : 0.0F;
        if (r.active() && s.reloadStyle() == GunStats.Reload.MUZZLE) {
            down = Math.max(down, 1.0F - ramp(r.step(), 0.90F, 0.98F));   // drawn back to cocked last
        }
        if (down <= 0.0F) {
            return;
        }
        px(pose, part.centerX(), part.bounds()[1], part.centerZ());
        pose.mulPose(Axis.XP.rotationDegrees(-38.0F * down));         // top falls toward the muzzle
        px(pose, -part.centerX(), -part.bounds()[1], -part.centerZ());
    }

    /** Revolver cylinder: swings out to the side on its crane, turns one chamber per round loaded, swings back in. */
    private static void drum(PoseStack pose, GunParts.Part part, GunStats s, Reload r) {
        if (!r.active() || s.reloadStyle() != GunStats.Reload.ROUNDS) {
            return;
        }
        float out = held(r);
        float turn = 60.0F * (r.loaded() + ramp(r.step(), 0.55F, 0.85F));
        px(pose, -2.6F * out * ROLL_SIGN, -0.8F * out, 0.0F);         // out of the frame, below the barrel line
        px(pose, part.centerX(), part.centerY(), part.centerZ());
        pose.mulPose(Axis.ZP.rotationDegrees(turn * out));
        px(pose, -part.centerX(), -part.centerY(), -part.centerZ());
    }

    /**
     * A Gatling's barrel ring turns one barrel (60 degrees) per shot, eased between shots, so sustained fire reads as a
     * steady spin. The barrels are identical, so wherever it stops looks the same: no state needed.
     */
    private static void barrels(PoseStack pose, GunParts.Part part, GunStats s, float sinceShot) {
        if (sinceShot >= 30.0F) {
            return;
        }
        float per = Math.max(1.0F, s.cooldown());
        float turn = 60.0F * ease(Math.min(1.0F, sinceShot / per));
        px(pose, part.centerX(), part.centerY(), 0.0F);
        pose.mulPose(Axis.ZP.rotationDegrees(turn));
        px(pose, -part.centerX(), -part.centerY(), 0.0F);
    }

    /** How far back (0..1) a bolt or slide is this long after a shot. Self-loading guns cycle at once; others are worked by hand. */
    private static float fireCycle(float t, GunStats s, boolean quick) {
        if (quick) {
            return ramp(t, 0.0F, 1.0F) - ramp(t, 1.0F, 3.5F);
        }
        float span = Math.min(14.0F, Math.max(6.0F, s.cooldown() * 0.8F));
        float a = span * 0.25F, b = span * 0.55F, c = span * 0.7F;   // delay, back, hold, forward
        return ramp(t, a, b) - ramp(t, c, span);
    }

    /** Magazine reload: drops straight out, is out of sight, then rises and seats hard. */
    private static void mag(PoseStack pose, GunParts.Part part, GunStats s, Reload r) {
        if (!r.active() || !magazine(s)) {
            return;
        }
        float reload = r.step();
        float drop = Math.max(7.0F, part.height() + 3.0F);
        float off;
        if (reload < 0.30F) {
            float u = ramp(reload, 0.0F, 0.30F);
            off = drop * 1.6F * u;
            px(pose, part.centerX(), part.bounds()[4], part.centerZ());
            pose.mulPose(Axis.XP.rotationDegrees(22.0F * u));        // swings out as it falls
            px(pose, -part.centerX(), -part.bounds()[4], -part.centerZ());
        } else if (reload >= 0.55F && reload < 0.80F) {
            float u = (reload - 0.55F) / 0.25F;
            off = drop * (1.0F - u * u * u);                         // quickens into the well
        } else {
            off = 0.0F;
        }
        px(pose, 0.0F, -off, 0.0F);
    }

    // ---- guns with no split model: the first-person hand only ----

    /**
     * For guns not split into parts (the kitbashed ones): the same reload motion, coarser, applied to the first-person
     * hand (block units, before the item's display transform). Called from GunRecoil.Hands.
     */
    static void hand(PoseStack pose, GunStats s, Reload r, int side) {
        if (!r.active()) {
            return;
        }
        float p = r.step();
        float env, pitch, roll, dy, dz = 0.0F;
        switch (s.reloadStyle()) {
            case ROUNDS -> {
                env = held(r);
                pitch = 8.0F;
                roll = -30.0F;
                dz = 0.03F * bump(p, 0.30F, 0.55F);
            }
            case MUZZLE -> {
                env = window(p, 0.15F, 0.80F, 0.92F);
                pitch = 50.0F;
                roll = 0.0F;
            }
            case FIXED -> {
                env = window(p, 0.20F, 0.80F, 0.95F);
                pitch = s.sounds() == ReloadSounds.ROCKET || s.sounds() == ReloadSounds.HARPOON ? 15.0F : -25.0F;
                roll = 20.0F;
            }
            default -> {                                              // MAGAZINE
                env = (float) Math.sin(Math.PI * p);
                pitch = -8.0F + 4.0F * bump(p, 0.78F, 0.90F);
                roll = -18.0F;
            }
        }
        dy = -0.10F * env;
        pose.translate(0.0F, dy, dz);
        pose.mulPose(Axis.ZP.rotationDegrees(side * ROLL_SIGN * roll * env));
        pose.mulPose(Axis.XP.rotationDegrees(pitch * env));
    }
}
