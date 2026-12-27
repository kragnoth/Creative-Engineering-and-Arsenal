package com.kragnoth.creativearsenal.content.arsenal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;

/**
 * One gun's numbers (docs/arsenal-spec.md section 3). Built with {@link #of}: only what differs from the defaults
 * needs setting. These Java values are the fallback: data/<ns>/arsenal/guns/<gun>.json (GunData) overrides them on
 * every datapack load. Damage is per projectile in half-hearts; velocity in blocks per tick; spread in vanilla bow units.
 */
public final class GunStats {
    public enum Report { BLACK_POWDER, CARTRIDGE, PNEUMATIC, FUEL }

    /**
     * How a gun reloads, which decides whether it can fire mid-reload (and what that costs):
     * ROUNDS one at a time (tube / gate / break-action: firing stops the reload, keeping what went in);
     * MAGAZINE swap (the old magazine comes out first, one round stays chambered: firing drops the old magazine's
     * rounds at your feet); MUZZLE loading (a half-rammed charge can't fire); FIXED feed (tank, belt, single-shot
     * launcher: no firing until done).
     */
    public enum Reload { ROUNDS, MAGAZINE, MUZZLE, FIXED }

    /** What leaves the barrel. */
    public enum Shot {
        BALL, FLAME, FLARE, GRENADE,
        /** passes through up to three mobs */ PIERCE,
        /** pulls a mob to the shooter, or the shooter to a block */ HARPOON,
        /** straight, fast, a big burst */ ROCKET,
        /** burning gel: sets everything near the hit alight */ NAPALM,
        /** a lingering cloud of blinding, weakening smoke */ GAS
    }

    /** How the holder carries it in third person (client/arsenal/GunArmPoses): one arm out, or both hands on it. */
    /** ONE_HAND pistols, TWO_HAND rifles and shotguns at the shoulder, HEAVY carried at the hip, body turned (gatlings, field guns). */
    public enum Hold { ONE_HAND, TWO_HAND, HEAVY }

    /** Below this fraction of condition a gun can misfire; it never breaks. */
    public static final float WORN = 0.2F;

    Supplier<? extends Item> ammo;   // GunData may swap it from JSON
    int perItem = 1;
    int capacity = 1;
    int pellets = 1;
    float damage = 6.0F;
    float velocity = 5.0F;
    float spread = 2.0F;
    int reloadTicks = 40;
    int cooldown = 10;
    float recoil = 5.0F;
    boolean auto;
    int air;
    Report report = Report.CARTRIDGE;
    Shot shot = Shot.BALL;
    Supplier<? extends Item> fuel;
    int spinUp;
    int draw = 10;
    Reload reloadStyle = Reload.FIXED;
    Hold hold;
    float zoom;
    boolean slowsWhileFiring;
    Supplier<? extends Item> regrowFrom;
    ReloadSounds sounds;
    // relic traits (0 = none): see the builder methods below
    float lifesteal;
    float cullBelow;
    int chainJumps;
    float chainRange;
    float chainFalloff;
    int lingerTicks;
    float lingerRadius;
    float hunger;
    float bayonet;   // extra melee damage while held (a fitted bayonet)
    float[] muzzle;  // third-person muzzle from the eyes: forward, right, drop (blocks); null = GunItem's default
    volatile List<Supplier<MobEffectInstance>> onHit = new ArrayList<>();

    private GunStats(Supplier<? extends Item> ammo) {
        this.ammo = ammo;
    }

    public static GunStats of(Supplier<? extends Item> ammo) {
        return new GunStats(ammo);
    }

    /** Rounds held; one ammo item loads one round unless {@link #perItem} says otherwise. */
    public GunStats capacity(int n) { capacity = n; return this; }
    /** Rounds one ammo item gives (a fuel canister fills a flamethrower). */
    public GunStats perItem(int n) { perItem = n; return this; }
    public GunStats pellets(int n) { pellets = n; return this; }
    public GunStats damage(float d) { damage = d; return this; }
    public GunStats velocity(float v) { velocity = v; return this; }
    public GunStats spread(float s) { spread = s; return this; }
    public GunStats reload(int ticks) { reloadTicks = ticks; return this; }
    public GunStats cooldown(int ticks) { cooldown = ticks; return this; }
    public GunStats recoil(float deg) { recoil = deg; return this; }
    /** Hold use to keep firing every cooldown ticks. */
    public GunStats auto() { auto = true; return this; }
    /** Air drawn from a worn Create backtank per shot (pneumatic guns). */
    public GunStats air(int perShot) { air = perShot; return this; }
    public GunStats report(Report r) { report = r; return this; }
    public GunStats shot(Shot s) { shot = s; return this; }
    /** Each reload also burns one of these (the Diesel Gatling's diesel). */
    public GunStats fuel(Supplier<? extends Item> item) { fuel = item; return this; }
    public GunStats reloads(Reload style) { reloadStyle = style; return this; }
    /** Third-person grip; unset, quick-draw guns are one-handed and the rest two-handed. */
    public GunStats holds(Hold h) { hold = h; return this; }
    /** Ticks after the gun comes to hand before it can fire (pistols quick, heavy weapons slow). */
    public GunStats draw(int ticks) { draw = ticks; return this; }
    /** Ticks of holding use before an automatic gun starts firing (the gatling spins up). */
    public GunStats spinUp(int ticks) { spinUp = ticks; return this; }
    /** Field-of-view multiplier while sneaking (a scope); scoped guns don't top up on sneak-use. */
    public GunStats zoom(float fov) { zoom = fov; return this; }
    /** Slows the shooter while an automatic hold is firing. */
    public GunStats slowsWhileFiring() { slowsWhileFiring = true; return this; }
    /** Refills itself one round at a time from this item in the inventory (the Ossuary Repeater's bones). */
    public GunStats regrowFrom(Supplier<? extends Item> item) { regrowFrom = item; return this; }
    /** Relic: every hit heals the shooter by this fraction of the damage it really dealt (after armour). */
    public GunStats lifesteal(float fraction) { lifesteal = fraction; return this; }
    /** Relic: a hit that leaves a mob (not a player, not a boss) at or below this fraction of its health kills it. */
    public GunStats cullBelow(float fraction) { cullBelow = fraction; return this; }
    /** Relic: a hit arcs on to up to {@code jumps} more mobs within {@code range} blocks, each for {@code falloff} of the last. */
    public GunStats chain(int jumps, float range, float falloff) { chainJumps = jumps; chainRange = range; chainFalloff = falloff; return this; }
    /** Relic: a grenade burst leaves a cloud of this radius for this many ticks, carrying the gun's on-hit effects. */
    public GunStats lingers(float radius, int ticks) { lingerRadius = radius; lingerTicks = ticks; return this; }
    /** Each shot costs the shooter this much food exhaustion (vanilla: 4 exhaustion = one hunger point). */
    public GunStats hunger(float exhaustion) { hunger = exhaustion; return this; }
    /** A fitted bayonet: this much extra melee damage while the gun is in the main hand. */
    public GunStats bayonet(float damage) { bayonet = damage; return this; }
    /** The reload's sound set (by mechanism); unset, it follows the reload style. */
    public GunStats sounds(ReloadSounds set) { sounds = set; return this; }
    /** An effect every hit applies. */
    public GunStats onHit(Holder<MobEffect> effect, int ticks, int amplifier) {
        onHit.add(() -> new MobEffectInstance(effect, ticks, amplifier));
        return this;
    }

    public Supplier<? extends Item> ammo() { return ammo; }
    public int perItem() { return perItem; }
    public int capacity() { return capacity; }
    public int pellets() { return pellets; }
    public float damage() { return damage; }
    public float velocity() { return velocity; }
    public float spread() { return spread; }
    public int reloadTicks() { return reloadTicks; }
    public int cooldown() { return cooldown; }
    public float recoil() { return recoil; }
    public boolean isAuto() { return auto; }
    public int air() { return air; }
    public Report report() { return report; }
    public Shot shot() { return shot; }
    public Supplier<? extends Item> fuel() { return fuel; }
    public int spinUp() { return spinUp; }
    public int draw() { return draw; }
    public Reload reloadStyle() { return reloadStyle; }
    /** ROUNDS guns insert one round per this many ticks. */
    public int perRoundTicks() { return Math.max(5, reloadTicks / Math.max(1, capacity)); }

    /** Everything this gun loads: #creative_arsenal:ammo/<its standard round>; round variants join that tag. */
    public net.minecraft.tags.TagKey<Item> ammoTag() {
        return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, com.kragnoth.creativearsenal.CreativeArsenal
                .id("ammo/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(ammo.get()).getPath()));
    }
    public float zoom() { return zoom; }
    public boolean isSlowing() { return slowsWhileFiring; }
    /** Quick-draw guns are the pistols and revolvers: held one-handed. */
    public boolean isPistol() { return draw <= 5; }
    public Hold hold() { return hold != null ? hold : isPistol() ? Hold.ONE_HAND : Hold.TWO_HAND; }
    public Supplier<? extends Item> regrowFrom() { return regrowFrom; }
    public List<Supplier<MobEffectInstance>> onHitEffects() { return onHit; }
    public ReloadSounds sounds() { return sounds != null ? sounds : ReloadSounds.defaultFor(this); }
    public float lifesteal() { return lifesteal; }
    public float cullBelow() { return cullBelow; }
    public int chainJumps() { return chainJumps; }
    public float hunger() { return hunger; }
    public float bayonet() { return bayonet; }
    public float[] muzzle() { return muzzle; }
    /** True if this gun has any relic trait (they show on the tooltip). */
    public boolean hasRelicTraits() { return lifesteal > 0 || cullBelow > 0 || chainJumps > 0 || lingerTicks > 0 || hunger > 0; }
}
