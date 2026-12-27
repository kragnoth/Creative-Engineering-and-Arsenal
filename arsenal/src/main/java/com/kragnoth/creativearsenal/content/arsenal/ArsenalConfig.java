package com.kragnoth.creativearsenal.content.arsenal;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Arsenal server settings (config/creative_arsenal-server.toml, for every world). */
public final class ArsenalConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue EXPLOSIVES_BREAK_BLOCKS;
    public static final ModConfigSpec.BooleanValue FIRE_SPREADS;
    public static final ModConfigSpec.BooleanValue TRACERS;
    public static final ModConfigSpec.BooleanValue MOBS_USE_GUNS;
    public static final ModConfigSpec.DoubleValue MOB_SPREAD;
    public static final ModConfigSpec.DoubleValue MOB_FIRE_DELAY;
    public static final ModConfigSpec.DoubleValue OIL_REPAIR;
    public static final ModConfigSpec.DoubleValue ENDERMAN_DODGE;
    public static final ModConfigSpec.BooleanValue ALLOW_HIDING;
    public static final ModConfigSpec.DoubleValue LAVA_SUIT_SPEED;
    public static final ModConfigSpec.DoubleValue LAVA_SUIT_VIEW;
    public static final ModConfigSpec.DoubleValue PLAYER_GUN_DAMAGE;
    public static final ModConfigSpec.DoubleValue MOB_GUN_DAMAGE;
    public static final ModConfigSpec.DoubleValue[] MOB_VS_PLAYER = new ModConfigSpec.DoubleValue[4];   // by Difficulty.getId()

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("arsenal");
        EXPLOSIVES_BREAK_BLOCKS = b.comment("Grenades and rockets break blocks. Off: they hurt and knock back entities only.")
                .define("explosivesBreakBlocks", false);
        FIRE_SPREADS = b.comment("Flamethrowers and flares set blocks alight. Off: they only burn what they hit.")
                .define("fireSpreads", false);
        TRACERS = b.comment("Fast rounds draw a glowing trace through the air (sent to nearby players each tick). Off: no trace.")
                .define("tracers", true);
        MOBS_USE_GUNS = b.comment("Mobs holding a gun shoot it (any mob with goal-based AI: zombies, skeletons, illagers, most modded mobs).",
                        "How they get one is up to the pack: Mob Rules (Creative Arsenal ships default rules for it), another mod, or commands.")
                .define("mobsUseGuns", true);
        MOB_SPREAD = b.comment("Multiplies armed mobs' spread (1 = as on Normal; lower is more accurate). Difficulty and mob tags scale it further.")
                .defineInRange("mobSpread", 1.0, 0.0, 10.0);
        MOB_FIRE_DELAY = b.comment("Multiplies armed mobs' time between shots (1 = as on Normal; higher shoots slower).")
                .defineInRange("mobFireDelay", 1.0, 0.1, 10.0);
        OIL_REPAIR = b.comment("How much of a gun's condition one Oil Can dose (50 mB of lubricant) restores (0.25 = a quarter).",
                        "Oil a gun by holding the Oil Can on the cursor and right-clicking the gun in an inventory (or the other way round).")
                .defineInRange("oilRepairPerDose", 0.25, 0.0, 1.0);
        ENDERMAN_DODGE = b.comment("Chance an enderman teleports away from a fast round (balls, shot, cartridges, heavy rounds) instead of being hit.",
                        "Vanilla endermen dodge every projectile: 1.0 keeps that. Rockets, grenades, harpoons, flares and flame are always dodged.")
                .defineInRange("endermanDodge", 0.25, 0.0, 1.0);
        b.pop();
        b.comment("Gun damage. Every multiplier covers everything a gun does: direct hits, pellets, grenade and rocket bursts,",
                "relic arcs and the rest. Guns ignore vanilla's own difficulty scaling: these settings replace it.").push("damage");
        PLAYER_GUN_DAMAGE = b.comment("Multiplies damage from players' guns (against anything).")
                .defineInRange("playerGunDamage", 1.0, 0.0, 100.0);
        MOB_GUN_DAMAGE = b.comment("Multiplies damage from mobs' guns (against anything).")
                .defineInRange("mobGunDamage", 1.0, 0.0, 100.0);
        String[] names = {"Peaceful", "Easy", "Normal", "Hard"};
        double[] dflt = {0.0, 0.5, 1.0, 1.5};   // vanilla's mob-damage-to-players scale (vanilla Easy also adds 1 point; this is a flat 50%)
        for (int i = 0; i < 4; i++) {
            MOB_VS_PLAYER[i] = b.comment("On " + names[i] + ": multiplies damage from mobs' guns to players (after mobGunDamage).")
                    .defineInRange("mobVsPlayer" + names[i], dflt[i], 0.0, 100.0);
        }
        b.pop();
        b.push("equipment");
        ALLOW_HIDING = b.comment("Players may hide any worn equipment slot (head, chest, legs, feet; armour from any mod, elytra, heads)",
                        "with the check boxes on the inventory's armour slots. Cosmetic only: hidden items still protect.",
                        "false: no boxes, and everything shows for everyone.")
                .define("allowHidingEquipment", true);
        LAVA_SUIT_SPEED = b.comment("A full lava suit (every worn armour piece in the item tag creative_arsenal:lava_suit; the Foundry Plate)",
                        "is immune to lava, fire and hot floors and moves this many times faster through lava (vanilla 1.0).")
                .defineInRange("lavaSuitSpeed", 1.75, 1.0, 4.0);
        LAVA_SUIT_VIEW = b.comment("How far (blocks) a full lava suit's wearer sees with their head in lava (vanilla: about 1, 3 with fire resistance).")
                .defineInRange("lavaSuitView", 20.0, 1.0, 64.0);
        b.pop();
        SPEC = b.build();
    }

    private ArsenalConfig() {}

    public static boolean explosivesBreakBlocks() {
        try {
            return EXPLOSIVES_BREAK_BLOCKS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static boolean fireSpreads() {
        try {
            return FIRE_SPREADS.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static boolean tracers() {
        try {
            return TRACERS.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean mobsUseGuns() {
        try {
            return MOBS_USE_GUNS.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static double mobSpread() {
        try {
            return MOB_SPREAD.get();
        } catch (IllegalStateException e) {
            return 1.0;
        }
    }

    public static double mobFireDelay() {
        try {
            return MOB_FIRE_DELAY.get();
        } catch (IllegalStateException e) {
            return 1.0;
        }
    }

    /** The multiplier for gun damage from this shooter to this target (1 if configs aren't loaded). */
    public static float gunDamage(net.minecraft.world.entity.Entity shooter, net.minecraft.world.entity.Entity target) {
        try {
            if (shooter instanceof net.minecraft.world.entity.player.Player) {
                return PLAYER_GUN_DAMAGE.get().floatValue();
            }
            if (shooter instanceof net.minecraft.world.entity.LivingEntity) {
                double m = MOB_GUN_DAMAGE.get();
                if (target instanceof net.minecraft.world.entity.player.Player) {
                    m *= MOB_VS_PLAYER[target.level().getDifficulty().getId()].get();
                }
                return (float) m;
            }
            return 1.0F;
        } catch (IllegalStateException e) {
            return 1.0F;
        }
    }

    public static double oilRepair() {
        try {
            return OIL_REPAIR.get();
        } catch (IllegalStateException e) {
            return 0.25;
        }
    }

    public static float endermanDodge() {
        try {
            return ENDERMAN_DODGE.get().floatValue();
        } catch (IllegalStateException e) {
            return 0.25F;
        }
    }

    public static double lavaSuitSpeed() {
        try {
            return LAVA_SUIT_SPEED.get();
        } catch (IllegalStateException e) {
            return 1.75;
        }
    }

    public static float lavaSuitView() {
        try {
            return LAVA_SUIT_VIEW.get().floatValue();
        } catch (IllegalStateException e) {
            return 20.0F;
        }
    }
}
