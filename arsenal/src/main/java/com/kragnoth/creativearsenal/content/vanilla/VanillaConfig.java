package com.kragnoth.creativearsenal.content.vanilla;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What this mod changes about vanilla's own weapons (config/creative_arsenal-startup.toml). Read once, when the game starts. */
public final class VanillaConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue MACE_SLAM;
    public static final ModConfigSpec.BooleanValue SPEARS_ON_FOOT;
    public static final ModConfigSpec.BooleanValue THROW_SPEARS;
    public static final ModConfigSpec.BooleanValue PLANTED_THRUST;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("vanillaWeapons");
        MACE_SLAM = b.comment("A fully charged mace hit knocks back everything around its target without a fall. Extra damage still takes a fall.")
                .define("maceSlam", true);
        SPEARS_ON_FOOT = b.comment("Spears hit like the sword of their material, also up close, and their charge works at walking speed.",
                        "Mobs with spears hit harder too. Must be the same on the server and its players.")
                .define("spearsOnFoot", true);
        THROW_SPEARS = b.comment("Sneak and hold use with a spear, then let go to throw it. For every item in the tag creative_arsenal:throwable_spears.")
                .define("throwSpears", true);
        PLANTED_THRUST = b.comment("Half a second of standing still with a spear makes its jabs do half as much damage again and push harder, until you move.")
                .define("plantedThrust", true);
        b.pop();
        SPEC = b.build();
    }

    private VanillaConfig() {}
}
