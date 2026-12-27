package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.registry.ModArsenal;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * What a gun sounds like while it reloads, by mechanism. {@code start} plays when the reload begins, {@code mid} halfway
 * through a whole-gun reload (the new magazine seating, the ramrod), {@code round} on each round of a ROUNDS reload, and
 * {@code end} when the gun is ready (slide, bolt, lever, pump, cylinder). Any of them may be null. Sounds are Scorched
 * Guns' reload set (tools/stylekit/import_sg_sounds.py).
 */
public record ReloadSounds(Supplier<SoundEvent> start, Supplier<SoundEvent> mid, Supplier<SoundEvent> round, Supplier<SoundEvent> end) {
    /** Powder poured, ball rammed, hammer drawn back. */
    public static final ReloadSounds MUZZLE = new ReloadSounds(ModArsenal.SND_RUSTLE, ModArsenal.SND_METAL, null, ModArsenal.SND_HAMMER);
    /** Cylinder swings out, a round per chamber, cylinder snaps shut. */
    public static final ReloadSounds REVOLVER = new ReloadSounds(ModArsenal.SND_CYLINDER_OPEN, null, ModArsenal.SND_INSERT, ModArsenal.SND_CYLINDER_CLOSE);
    /** Rounds through the loading gate, then the lever. */
    public static final ReloadSounds LEVER = new ReloadSounds(ModArsenal.SND_RUSTLE, null, ModArsenal.SND_INSERT, ModArsenal.SND_LEVER);
    /** Bolt back, rounds pressed in, bolt home. */
    public static final ReloadSounds BOLT = new ReloadSounds(ModArsenal.SND_BOLT_PULL, null, ModArsenal.SND_INSERT, ModArsenal.SND_BOLT_RELEASE);
    /** Shells into the tube, then a pump. */
    public static final ReloadSounds TUBE = new ReloadSounds(ModArsenal.SND_RUSTLE, null, ModArsenal.SND_INSERT, ModArsenal.SND_PUMP);
    /** Barrels break open, shells in, snapped shut. */
    public static final ReloadSounds BREAK_ACTION = new ReloadSounds(ModArsenal.SND_BREAK_OPEN, null, ModArsenal.SND_INSERT, ModArsenal.SND_CYLINDER_CLOSE);
    /** Single-shot break-open (flare pistol, grenade launcher): open, round in, shut. */
    public static final ReloadSounds SINGLE = new ReloadSounds(ModArsenal.SND_BREAK_OPEN, ModArsenal.SND_INSERT, null, ModArsenal.SND_CYLINDER_CLOSE);
    /** Magazine out, new one in, slide released. */
    public static final ReloadSounds PISTOL_MAG = new ReloadSounds(ModArsenal.SND_MAG_OUT, ModArsenal.SND_MAG_IN, null, ModArsenal.SND_SLIDE);
    /** Magazine out, new one in, charging handle racked. */
    public static final ReloadSounds RIFLE_MAG = new ReloadSounds(ModArsenal.SND_MAG_OUT, ModArsenal.SND_MAG_IN, null, ModArsenal.SND_RACK);
    /** Heavy magazine or box, then the big bolt. */
    public static final ReloadSounds HEAVY_MAG = new ReloadSounds(ModArsenal.SND_MAG_OUT, ModArsenal.SND_MAG_IN, null, ModArsenal.SND_BOLT_RELEASE);
    /** Air gun magazine, then the valve charges. */
    public static final ReloadSounds AIR_MAG = new ReloadSounds(ModArsenal.SND_MAG_OUT, ModArsenal.SND_MAG_IN, null, ModArsenal.SND_HISS);
    /** A bolt slid down the barrel, the air valve charges. */
    public static final ReloadSounds HARPOON = new ReloadSounds(ModArsenal.SND_RUSTLE, ModArsenal.SND_INSERT, null, ModArsenal.SND_HISS);
    /** A rocket slid into the tube. */
    public static final ReloadSounds ROCKET = new ReloadSounds(ModArsenal.SND_RUSTLE, ModArsenal.SND_TUBE_LOAD, null, ModArsenal.SND_METAL);
    /** Canister unscrewed, new one on, pressure up. */
    public static final ReloadSounds TANK = new ReloadSounds(ModArsenal.SND_METAL, ModArsenal.SND_CANISTER, null, ModArsenal.SND_HISS);
    /** Belt box swapped, belt fed, cocked. */
    public static final ReloadSounds BELT = new ReloadSounds(ModArsenal.SND_METAL, ModArsenal.SND_MAG_IN, null, ModArsenal.SND_RACK);

    /** Every named set, for gun JSON ("reload_sounds": "revolver"). */
    public static final java.util.Map<String, ReloadSounds> BY_NAME = java.util.Map.ofEntries(
            java.util.Map.entry("muzzle", MUZZLE), java.util.Map.entry("revolver", REVOLVER), java.util.Map.entry("lever", LEVER),
            java.util.Map.entry("bolt", BOLT), java.util.Map.entry("tube", TUBE), java.util.Map.entry("break_action", BREAK_ACTION),
            java.util.Map.entry("single", SINGLE), java.util.Map.entry("pistol_mag", PISTOL_MAG), java.util.Map.entry("rifle_mag", RIFLE_MAG),
            java.util.Map.entry("heavy_mag", HEAVY_MAG), java.util.Map.entry("air_mag", AIR_MAG), java.util.Map.entry("harpoon", HARPOON),
            java.util.Map.entry("rocket", ROCKET), java.util.Map.entry("tank", TANK), java.util.Map.entry("belt", BELT));

    public static String nameOf(ReloadSounds set) {
        for (var e : BY_NAME.entrySet()) {
            if (e.getValue() == set) {
                return e.getKey();
            }
        }
        return null;
    }

    /** The set a gun uses when its stats don't name one. */
    static ReloadSounds defaultFor(GunStats s) {
        return switch (s.reloadStyle) {
            case MUZZLE -> MUZZLE;
            case ROUNDS -> LEVER;
            case MAGAZINE -> s.air > 0 ? AIR_MAG : RIFLE_MAG;
            case FIXED -> s.perItem > 1 ? TANK : SINGLE;
        };
    }

    public static void play(net.minecraft.world.entity.LivingEntity player, Supplier<SoundEvent> sound) {
        if (sound != null) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound.get(), SoundSource.PLAYERS, 0.8F,
                    0.95F + player.getRandom().nextFloat() * 0.1F);
        }
    }
}
