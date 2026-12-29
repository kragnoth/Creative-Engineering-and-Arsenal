package com.kragnoth.creativearsenal.registry;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.BulletEntity;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.component.DataComponentType;
import com.kragnoth.creativearsenal.content.vanilla.ThrownSpear;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Arsenal (docs/arsenal-spec.md): guns, ammunition, the bullet. Kept in its own registers and its own
 * creative tab so the whole module can be lifted out or held back. IDs are save-facing (dev/SAVE_FORMAT.md).
 */
public final class ModArsenal {
    private ModArsenal() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreativeArsenal.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CreativeArsenal.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, CreativeArsenal.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreativeArsenal.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, CreativeArsenal.MODID);

    // ---- reload sounds (Scorched Guns' set, tools/stylekit/import_sg_sounds.py; sets in ReloadSounds)
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_RUSTLE = sound("rustle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_INSERT = sound("insert");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_PUMP = sound("pump");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_HISS = sound("hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_METAL = sound("metal");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_MAG_OUT = sound("mag_out");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_MAG_IN = sound("mag_in");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_BOLT_PULL = sound("bolt_pull");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_BOLT_RELEASE = sound("bolt_release");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_BREAK_OPEN = sound("break_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_LEVER = sound("lever");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_RACK = sound("rack");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_SLIDE = sound("slide");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_CYLINDER_OPEN = sound("cylinder_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_CYLINDER_CLOSE = sound("cylinder_close");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_HAMMER = sound("hammer");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_TUBE_LOAD = sound("tube_load");
    public static final DeferredHolder<SoundEvent, SoundEvent> SND_CANISTER = sound("canister");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register("gun." + name, () -> SoundEvent.createVariableRangeEvent(CreativeArsenal.id("gun." + name)));
    }

    /** Rounds in the gun. Condition is the stack's ordinary damage value. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> LOADED =
            COMPONENTS.registerComponentType("gun_loaded", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** How long a player has stood still. Not saved, not sent: both sides count for themselves. */
    public static final java.util.function.Supplier<net.neoforged.neoforge.attachment.AttachmentType<com.kragnoth.creativearsenal.content.vanilla.PlantedThrust.Feet>> FEET =
            com.kragnoth.creativearsenal.content.armour.ArmourVisibility.ATTACHMENTS.register("feet",
                    () -> net.neoforged.neoforge.attachment.AttachmentType.builder(com.kragnoth.creativearsenal.content.vanilla.PlantedThrust.Feet::new).build());

    /** On a spear while its holder aims to throw it. Not saved. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.util.Unit>> AIMED =
            COMPONENTS.registerComponentType("spear_aimed", b -> b.networkSynchronized(net.minecraft.util.Unit.STREAM_CODEC).ignoreSwapAnimation());

    /** Game time a timed reload finishes (present only while reloading). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> RELOAD_AT =
            COMPONENTS.registerComponentType("gun_reload_at", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    /** Length in ticks of the current reload step (present with gun_reload_at): the HUD's progress bar. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RELOAD_LEN =
            COMPONENTS.registerComponentType("gun_reload_len", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** Game time the whole reload began (present with gun_reload_at; one-at-a-time reloads restart the step timer per round): the reload animation eases in from it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> RELOAD_BEGAN =
            COMPONENTS.registerComponentType("gun_reload_began", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    /** Rounds in a magazine that's out of the gun during a MAGAZINE reload (back to the gun if cancelled). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MAG_OUT =
            COMPONENTS.registerComponentType("gun_mag_out", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** The round type in the magazine (and the one a top-up continues). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Item>> AMMO_TYPE =
            COMPONENTS.registerComponentType("gun_ammo_type", b -> b.persistent(net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec())
                    .networkSynchronized(ByteBufCodecs.registry(Registries.ITEM)));

    public static final ResourceKey<DamageType> BULLET_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, CreativeArsenal.id("bullet"));
    /** A fast round an enderman did not see coming: the same as bullet, but not tagged minecraft:is_projectile (so no
     *  teleport dodge). Only ever used against endermen (BulletEntity.source). */
    public static final ResourceKey<DamageType> BULLET_UNSEEN_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, CreativeArsenal.id("bullet_unseen"));

    public static final DeferredHolder<EntityType<?>, EntityType<BulletEntity>> BULLET = ENTITIES.register("bullet",
            () -> EntityType.Builder.<BulletEntity>of(BulletEntity::new, MobCategory.MISC).sized(0.15F, 0.15F)
                    .clientTrackingRange(6).updateInterval(1).noSave().build(ResourceKey.create(Registries.ENTITY_TYPE, CreativeArsenal.id("bullet"))));
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownSpear>> THROWN_SPEAR = ENTITIES.register("thrown_spear",
            () -> EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F)
                    .clientTrackingRange(4).updateInterval(20).build(ResourceKey.create(Registries.ENTITY_TYPE, CreativeArsenal.id("thrown_spear"))));

    // ---- ammunition (first pass: creative tab only; recipes come last, docs/arsenal-spec.md section 4)
    /** Tier 0 / relic muzzle-loader charge: gunpowder, a ball and a paper cartridge. */
    public static final DeferredItem<Item> POWDER_AND_BALL = ammo("powder_and_ball", 32);
    public static final DeferredItem<Item> GRAPESHOT = ammo("grapeshot", 32);
    public static final DeferredItem<Item> PISTOL_ROUND = ammo("pistol_round", 64);
    public static final DeferredItem<Item> RIFLE_ROUND = ammo("rifle_round", 64);
    public static final DeferredItem<Item> SHOTGUN_SHELL = ammo("shotgun_shell", 32);
    public static final DeferredItem<Item> RIVET = ammo("rivet", 64);
    public static final DeferredItem<Item> FLARE = ammo("flare", 16);
    public static final DeferredItem<Item> GRENADE_ROUND = ammo("grenade_round", 16);
    /** One fill of the Kerosene Flamethrower. */
    public static final DeferredItem<Item> KEROSENE_CANISTER = ammo("kerosene_canister", 4);
    public static final DeferredItem<Item> MAGNUM_ROUND = ammo("magnum_round", 32);
    public static final DeferredItem<Item> HEAVY_ROUND = ammo("heavy_round", 16);
    public static final DeferredItem<Item> HARPOON_BOLT = ammo("harpoon_bolt", 16);
    public static final DeferredItem<Item> ROCKET = ammo("rocket", 8);
    /** One fill of the Napalm Projector (heavy oil + gasoline gel). */
    public static final DeferredItem<Item> NAPALM_CANISTER = ammo("napalm_canister", 4);
    /** Burned once per Diesel Gatling belt. */
    public static final DeferredItem<Item> DIESEL_CANISTER = ammo("diesel_canister", 4);
    /** The Censer's fuel. */
    public static final DeferredItem<Item> INCENSE = ammo("incense", 8);

    private static DeferredItem<Item> ammo(String id, int stack) {
        return ITEMS.registerSimpleItem(id, p -> p.stacksTo(stack));
    }

    private static DeferredItem<GunItem> gun(String id, int condition, GunStats stats) {
        return ITEMS.registerItem(id, p -> new GunItem(stats, p.durability(condition)));
    }

    private static DeferredItem<GunItem> relic(String id, GunStats stats) {
        return ITEMS.registerItem(id, p -> new GunItem(stats, p.durability(1500).rarity(net.minecraft.world.item.Rarity.EPIC)));
    }

    // ---- tier 0: scavenger (no blueprint). Black powder.
    /** A length of fluid pipe on a plank grip with a flint striker: one shot, a slow reload, a hard kick. */
    public static final DeferredItem<GunItem> PIPE_PISTOL = gun("pipe_pistol", 120, GunStats.of(POWDER_AND_BALL).reloads(GunStats.Reload.MUZZLE).draw(5)
            .damage(7).velocity(4.5F).spread(3.5F).reload(50).cooldown(12).recoil(7).report(GunStats.Report.BLACK_POWDER));
    public static final DeferredItem<GunItem> FLINTLOCK_PISTOL = gun("flintlock_pistol", 200, GunStats.of(POWDER_AND_BALL).reloads(GunStats.Reload.MUZZLE).draw(5)
            .damage(9).velocity(5).spread(2).reload(45).cooldown(12).recoil(7).report(GunStats.Report.BLACK_POWDER));
    public static final DeferredItem<GunItem> MUSKET = gun("musket", 250, GunStats.of(POWDER_AND_BALL).reloads(GunStats.Reload.MUZZLE)
            .damage(14).velocity(7).spread(0.8F).reload(70).cooldown(20).recoil(10).report(GunStats.Report.BLACK_POWDER));
    public static final DeferredItem<GunItem> BLUNDERBUSS = gun("blunderbuss", 220, GunStats.of(GRAPESHOT).reloads(GunStats.Reload.MUZZLE)
            .pellets(8).damage(2.5F).velocity(3.5F).spread(12).reload(60).cooldown(20).recoil(12).report(GunStats.Report.BLACK_POWDER));
    public static final DeferredItem<GunItem> SCRAP_SHOTGUN = gun("scrap_shotgun", 160, GunStats.of(GRAPESHOT).reloads(GunStats.Reload.MUZZLE)
            .capacity(2).pellets(6).damage(2.5F).velocity(3.5F).spread(10).reload(70).cooldown(10).recoil(10).report(GunStats.Report.BLACK_POWDER));

    // ---- tier 1: frontier (brass). Cartridges, Create air, flares.
    public static final DeferredItem<GunItem> SIX_SHOT_REVOLVER = gun("six_shot_revolver", 400, GunStats.of(PISTOL_ROUND).reloads(GunStats.Reload.ROUNDS).draw(5)
            .capacity(6).damage(7).velocity(5).spread(2).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.REVOLVER).reload(60).cooldown(8).recoil(5));
    public static final DeferredItem<GunItem> LEVER_RIFLE = gun("lever_rifle", 450, GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.ROUNDS)
            .capacity(8).damage(10).velocity(7).spread(1).reload(80).cooldown(14).recoil(6));
    public static final DeferredItem<GunItem> COACH_GUN = gun("coach_gun", 400, GunStats.of(SHOTGUN_SHELL).reloads(GunStats.Reload.ROUNDS)
            .capacity(2).pellets(7).damage(3).velocity(4).spread(9).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BREAK_ACTION).reload(45).cooldown(8).recoil(10));
    public static final DeferredItem<GunItem> BRASS_AIR_RIFLE = gun("brass_air_rifle", 450, GunStats.of(RIVET).reloads(GunStats.Reload.MAGAZINE)
            .capacity(10).damage(6).velocity(5.5F).spread(0.8F).reload(40).cooldown(12).recoil(2).air(2).report(GunStats.Report.PNEUMATIC));
    public static final DeferredItem<GunItem> RIVET_PISTOL = gun("rivet_pistol", 450, GunStats.of(RIVET).reloads(GunStats.Reload.MAGAZINE).draw(5)
            .capacity(16).damage(3.5F).velocity(4).spread(3).reload(40).cooldown(4).recoil(1.5F).auto().air(1).report(GunStats.Report.PNEUMATIC));
    public static final DeferredItem<GunItem> FLARE_PISTOL = gun("flare_pistol", 300, GunStats.of(FLARE).draw(5)
            .damage(3).velocity(2).spread(1).reload(30).cooldown(10).recoil(4).shot(GunStats.Shot.FLARE));

    // ---- tier 2: workshop (blister steel). Repeaters, automatic fire, fuel, grenades.
    public static final DeferredItem<GunItem> BOLT_ACTION_RIFLE = gun("bolt_action_rifle", 600, GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.ROUNDS)
            .capacity(5).damage(16).velocity(8).spread(0.5F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BOLT).reload(70).cooldown(22).recoil(9));
    public static final DeferredItem<GunItem> PUMP_SHOTGUN = gun("pump_shotgun", 600, GunStats.of(SHOTGUN_SHELL).reloads(GunStats.Reload.ROUNDS)
            .capacity(6).pellets(8).damage(3.5F).velocity(4).spread(8).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.TUBE).reload(80).cooldown(16).recoil(11));
    public static final DeferredItem<GunItem> AUTOLOADING_PISTOL = gun("autoloading_pistol", 600, GunStats.of(PISTOL_ROUND).reloads(GunStats.Reload.MAGAZINE).draw(5)
            .capacity(8).damage(6).velocity(5).spread(2).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.PISTOL_MAG).reload(40).cooldown(5).recoil(4));
    public static final DeferredItem<GunItem> TRENCH_SMG = gun("trench_smg", 700, GunStats.of(PISTOL_ROUND).reloads(GunStats.Reload.MAGAZINE)
            .capacity(24).damage(4.5F).velocity(4.5F).spread(4).reload(55).cooldown(2).recoil(1.8F).auto());
    public static final DeferredItem<GunItem> KEROSENE_FLAMETHROWER = gun("kerosene_flamethrower", 900, GunStats.of(KEROSENE_CANISTER).draw(20)
            .capacity(80).perItem(80).pellets(2).damage(1.5F).velocity(0.8F).spread(6).reload(50).cooldown(1).recoil(0).auto()
            .report(GunStats.Report.FUEL).shot(GunStats.Shot.FLAME));
    public static final DeferredItem<GunItem> GRENADE_LAUNCHER = gun("grenade_launcher", 500, GunStats.of(GRENADE_ROUND)
            .damage(8).velocity(1.4F).spread(0.5F).reload(45).cooldown(20).recoil(8).shot(GunStats.Shot.GRENADE));

    // ---- tier 3: foundry (steel). Kitbashed models (tools/stylekit/kitbash.py, picked for fit).
    public static final DeferredItem<GunItem> MARKSMAN_RIFLE = gun("marksman_rifle", 900, GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.MAGAZINE)
            .capacity(10).damage(13).velocity(9).spread(0.3F).reload(70).cooldown(10).recoil(6).zoom(0.35F));
    public static final DeferredItem<GunItem> LIGHT_MACHINE_GUN = gun("light_machine_gun", 900, GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.MAGAZINE).draw(20)
            .capacity(50).damage(7).velocity(7).spread(3).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.HEAVY_MAG).reload(110).cooldown(3).recoil(2.5F).auto().slowsWhileFiring());
    public static final DeferredItem<GunItem> DRUM_SHOTGUN = gun("drum_shotgun", 900, GunStats.of(SHOTGUN_SHELL).reloads(GunStats.Reload.MAGAZINE)
            .capacity(12).pellets(7).damage(3.5F).velocity(4).spread(8).reload(100).cooldown(7).recoil(9));
    public static final DeferredItem<GunItem> MAGNUM_REVOLVER = gun("magnum_revolver", 900, GunStats.of(MAGNUM_ROUND).reloads(GunStats.Reload.ROUNDS).draw(5)
            .capacity(6).damage(15).velocity(6).spread(1.5F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.REVOLVER).reload(60).cooldown(12).recoil(11));
    public static final DeferredItem<GunItem> HARPOON_GUN = gun("harpoon_gun", 900, GunStats.of(HARPOON_BOLT)
            .damage(8).velocity(2.6F).spread(0.3F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.HARPOON).reload(40).cooldown(15).recoil(5).air(4).report(GunStats.Report.PNEUMATIC).shot(GunStats.Shot.HARPOON));
    public static final DeferredItem<GunItem> ROCKET_TUBE = gun("rocket_tube", 900, GunStats.of(ROCKET).draw(20)
            .damage(10).velocity(1.6F).spread(0.3F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.ROCKET).reload(70).cooldown(25).recoil(12).shot(GunStats.Shot.ROCKET));

    // ---- tier 4: refinery (oil-chain parts).
    /** Six barrels on a diesel engine: spins up for a second, then eats a belt; each reload burns a diesel canister. */
    public static final DeferredItem<GunItem> DIESEL_GATLING = gun("diesel_gatling", 1200, GunStats.of(RIFLE_ROUND).draw(20)
            .capacity(120).damage(6).velocity(7).spread(4).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BELT).reload(140).cooldown(1).recoil(1).auto().spinUp(20).fuel(DIESEL_CANISTER).slowsWhileFiring());
    public static final DeferredItem<GunItem> ANTI_MATERIEL_RIFLE = gun("anti_materiel_rifle", 1200, GunStats.of(HEAVY_ROUND).reloads(GunStats.Reload.MAGAZINE).draw(20)
            .capacity(4).damage(28).velocity(11).spread(0.2F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.HEAVY_MAG).reload(90).cooldown(30).recoil(16).shot(GunStats.Shot.PIERCE).zoom(0.25F));
    public static final DeferredItem<GunItem> NAPALM_PROJECTOR = gun("napalm_projector", 1200, GunStats.of(NAPALM_CANISTER).draw(20)
            .capacity(60).perItem(60).pellets(2).damage(2).velocity(1.0F).spread(5).reload(60).cooldown(2).recoil(0).auto()
            .report(GunStats.Report.FUEL).shot(GunStats.Shot.NAPALM));

    // ---- relics: found, never crafted. Occult effects.
    public static final DeferredItem<GunItem> THE_PENITENT = relic("the_penitent", GunStats.of(GRAPESHOT).reloads(GunStats.Reload.MUZZLE)
            .pellets(10).damage(3).velocity(3.5F).spread(11).reload(55).cooldown(20).recoil(12).report(GunStats.Report.BLACK_POWDER)
            .onHit(net.minecraft.world.effect.MobEffects.WITHER, 60, 1));
    public static final DeferredItem<GunItem> CHOIR_RIFLE = relic("choir_rifle", GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.ROUNDS)
            .capacity(8).damage(11).velocity(8).spread(0.6F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BOLT).reload(70).cooldown(12).recoil(6)
            .onHit(net.minecraft.world.effect.MobEffects.GLOWING, 200, 0));
    public static final DeferredItem<GunItem> THE_CENSER = relic("the_censer", GunStats.of(INCENSE).draw(20)
            .capacity(40).perItem(40).damage(0).velocity(0.7F).spread(4).reload(50).cooldown(8).recoil(0).auto()
            .report(GunStats.Report.FUEL).shot(GunStats.Shot.GAS));
    public static final DeferredItem<GunItem> OSSUARY_REPEATER = relic("ossuary_repeater", GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.MAGAZINE)
            .capacity(10).damage(9).velocity(7).spread(1.2F).reload(60).cooldown(8).recoil(5).regrowFrom(() -> net.minecraft.world.item.Items.BONE));

    // ---- the seed-42 kitbash guns (Kragnoth 2026-11-23). Their stats live only in data/creative_arsenal/arsenal/guns/<id>.json
    //      (GunData); the builder here is a bare placeholder until the datapack loads. Durability follows the tier.
    public static final DeferredItem<GunItem> REVOLVING_CARBINE = gun("revolving_carbine", 400, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> BUNTLINE = gun("buntline", 400, GunStats.of(PISTOL_ROUND));
    public static final DeferredItem<GunItem> RIVET_DRILL = gun("rivet_drill", 450, GunStats.of(RIVET));
    public static final DeferredItem<GunItem> PUNT_GUN = gun("punt_gun", 600, GunStats.of(GRAPESHOT));
    public static final DeferredItem<GunItem> GRANDLE_VOLLEY_GUN = gun("grandle_volley_gun", 600, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> TRENCH_PIKE = gun("trench_pike", 600, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> HAMMER_LAUNCHER = gun("hammer_launcher", 600, GunStats.of(GRENADE_ROUND));
    public static final DeferredItem<GunItem> FAN_PISTOL = gun("fan_pistol", 600, GunStats.of(PISTOL_ROUND));
    public static final DeferredItem<GunItem> RIVET_DRIVER = gun("rivet_driver", 900, GunStats.of(RIVET));
    public static final DeferredItem<GunItem> KILN_MORTAR = gun("kiln_mortar", 900, GunStats.of(NAPALM_CANISTER));
    public static final DeferredItem<GunItem> DRUM_MORTAR = gun("drum_mortar", 900, GunStats.of(GRENADE_ROUND));
    public static final DeferredItem<GunItem> TRUSS_LINE_THROWER = gun("truss_line_thrower", 900, GunStats.of(HARPOON_BOLT));
    public static final DeferredItem<GunItem> SPARK_CASTER = gun("spark_caster", 900, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> GILDED_GLORY = gun("gilded_glory", 900, GunStats.of(SHOTGUN_SHELL));
    public static final DeferredItem<GunItem> COGLOADER = gun("cogloader", 900, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> COIL_REPEATER = gun("coil_repeater", 900, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> THUNDERHEAD_VOLLEY_GUN = gun("thunderhead_volley_gun", 1200, GunStats.of(RIFLE_ROUND));
    public static final DeferredItem<GunItem> FIELD_GUN = gun("field_gun", 1200, GunStats.of(GRENADE_ROUND));

    // ---- relics from the seed-42 kitbash batch (Kragnoth 2026-11-23): one occult trait each
    /** A rotary that drinks: every hit mends its bearer for a quarter of the damage, and every shot leaves them hungrier. */
    public static final DeferredItem<GunItem> THE_FLAYED_GOD = relic("the_flayed_god", GunStats.of(RIFLE_ROUND).draw(20)
            .capacity(60).damage(5).velocity(7).spread(3.5F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BELT)
            .reload(100).cooldown(2).recoil(1.5F).auto().spinUp(15).slowsWhileFiring().lifesteal(0.25F).hunger(0.6F));
    /** Heavy shards that pierce three mobs; anything left at or below 30% health is culled outright. */
    public static final DeferredItem<GunItem> SHARD_CULLER = relic("shard_culler", GunStats.of(HEAVY_ROUND).draw(20)
            .capacity(20).damage(9).velocity(8).spread(1.2F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BELT)
            .reload(80).cooldown(8).recoil(5).shot(GunStats.Shot.PIERCE).cullBelow(0.3F));
    /** A two-pronged rifle whose hits arc on to three more mobs within five blocks, each jump at 60%. */
    public static final DeferredItem<GunItem> LIGHTNING_FORK = relic("lightning_fork", GunStats.of(RIFLE_ROUND).reloads(GunStats.Reload.ROUNDS)
            .capacity(5).damage(12).velocity(9).spread(0.5F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.BOLT)
            .reload(60).cooldown(20).recoil(8).chain(3, 5.0F, 0.6F));
    /** A skull-drummed hand mortar: one lobbed grenade whose burst leaves a cloud of rot and darkness. */
    public static final DeferredItem<GunItem> BLASPHEMY = relic("blasphemy", GunStats.of(GRENADE_ROUND).draw(5).holds(GunStats.Hold.ONE_HAND)
            .capacity(1).damage(4).velocity(1.4F).spread(1.0F).sounds(com.kragnoth.creativearsenal.content.arsenal.ReloadSounds.ROCKET)
            .reload(50).cooldown(20).recoil(14).report(GunStats.Report.BLACK_POWDER).shot(GunStats.Shot.GRENADE).lingers(3.0F, 140)
            .onHit(net.minecraft.world.effect.MobEffects.WITHER, 80, 0).onHit(net.minecraft.world.effect.MobEffects.DARKNESS, 120, 0));

    // ---- crafting (0.25.2): nitro, dies, casings, gun parts, blueprints
    public static final DeferredItem<Item> NITRO_CHARGE = ITEMS.registerSimpleItem("nitro_charge", p -> p.stacksTo(16));
    public static final DeferredItem<Item> CASING = ITEMS.registerSimpleItem("casing");
    public static final DeferredItem<Item> HEAVY_CASING = ITEMS.registerSimpleItem("heavy_casing");
    public static final DeferredItem<Item> CASING_DIE = ITEMS.registerSimpleItem("casing_die", p -> p.stacksTo(1));
    public static final DeferredItem<Item> RIVET_DIE = ITEMS.registerSimpleItem("rivet_die", p -> p.stacksTo(1));
    public static final DeferredItem<Item> EMPTY_CANISTER = ITEMS.registerSimpleItem("empty_canister", p -> p.stacksTo(16));
    public static final DeferredItem<Item> GUN_STOCK = ITEMS.registerSimpleItem("gun_stock");
    public static final DeferredItem<Item> IRON_BARREL = ITEMS.registerSimpleItem("iron_barrel");
    public static final DeferredItem<Item> BLISTER_STEEL_BARREL = ITEMS.registerSimpleItem("blister_steel_barrel");
    public static final DeferredItem<Item> STEEL_BARREL = ITEMS.registerSimpleItem("steel_barrel");
    public static final DeferredItem<Item> BRASS_MECHANISM = ITEMS.registerSimpleItem("brass_mechanism");
    public static final DeferredItem<Item> STEEL_MECHANISM = ITEMS.registerSimpleItem("steel_mechanism");
    /** Transitional items of the sequenced-assembly recipes (Create shows the progress on them). */
    public static final DeferredItem<Item> INCOMPLETE_FIREARM = ITEMS.registerItem("incomplete_firearm", p -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(p.stacksTo(1)));
    public static final DeferredItem<Item> INCOMPLETE_CARTRIDGE = ITEMS.registerItem("incomplete_cartridge", p -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(p));
    public static final DeferredItem<Item> INCOMPLETE_BLUEPRINT = ITEMS.registerItem("incomplete_blueprint", p -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(p.stacksTo(1)));
    /** Tier blueprints: the last step of every gun's assembly holds one in a Deployer (kept, never used up). */
    public static final DeferredItem<Item> FRONTIER_BLUEPRINT = blueprint("frontier_blueprint", net.minecraft.world.item.Rarity.UNCOMMON);
    public static final DeferredItem<Item> WORKSHOP_BLUEPRINT = blueprint("workshop_blueprint", net.minecraft.world.item.Rarity.UNCOMMON);
    public static final DeferredItem<Item> FOUNDRY_BLUEPRINT = blueprint("foundry_blueprint", net.minecraft.world.item.Rarity.RARE);
    public static final DeferredItem<Item> REFINERY_BLUEPRINT = blueprint("refinery_blueprint", net.minecraft.world.item.Rarity.RARE);
    /** One blueprint per relic gun, found only. */
    public static final DeferredItem<Item> THE_PENITENT_BLUEPRINT = blueprint("the_penitent_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> CHOIR_RIFLE_BLUEPRINT = blueprint("choir_rifle_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> THE_CENSER_BLUEPRINT = blueprint("the_censer_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> OSSUARY_REPEATER_BLUEPRINT = blueprint("ossuary_repeater_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> THE_FLAYED_GOD_BLUEPRINT = blueprint("the_flayed_god_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> SHARD_CULLER_BLUEPRINT = blueprint("shard_culler_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> LIGHTNING_FORK_BLUEPRINT = blueprint("lightning_fork_blueprint", net.minecraft.world.item.Rarity.EPIC);
    public static final DeferredItem<Item> BLASPHEMY_BLUEPRINT = blueprint("blasphemy_blueprint", net.minecraft.world.item.Rarity.EPIC);

    private static DeferredItem<Item> blueprint(String id, net.minecraft.world.item.Rarity rarity) {
        return ITEMS.registerSimpleItem(id, p -> p.stacksTo(1).rarity(rarity));
    }

    public static List<DeferredItem<? extends Item>> craftingOrder() {
        return List.of(NITRO_CHARGE, CASING, HEAVY_CASING, CASING_DIE, RIVET_DIE, EMPTY_CANISTER, GUN_STOCK, IRON_BARREL,
                BLISTER_STEEL_BARREL, STEEL_BARREL, BRASS_MECHANISM, STEEL_MECHANISM, FRONTIER_BLUEPRINT, WORKSHOP_BLUEPRINT,
                FOUNDRY_BLUEPRINT, REFINERY_BLUEPRINT, THE_PENITENT_BLUEPRINT, CHOIR_RIFLE_BLUEPRINT, THE_CENSER_BLUEPRINT, OSSUARY_REPEATER_BLUEPRINT, THE_FLAYED_GOD_BLUEPRINT, SHARD_CULLER_BLUEPRINT, LIGHTNING_FORK_BLUEPRINT, BLASPHEMY_BLUEPRINT);
    }

    public static List<DeferredItem<? extends Item>> tabOrder() {
        return List.of(PIPE_PISTOL, FLINTLOCK_PISTOL, MUSKET, BLUNDERBUSS, SCRAP_SHOTGUN,
                SIX_SHOT_REVOLVER, LEVER_RIFLE, COACH_GUN, BRASS_AIR_RIFLE, RIVET_PISTOL, FLARE_PISTOL,
                BOLT_ACTION_RIFLE, PUMP_SHOTGUN, AUTOLOADING_PISTOL, TRENCH_SMG, KEROSENE_FLAMETHROWER, GRENADE_LAUNCHER,
                MARKSMAN_RIFLE, LIGHT_MACHINE_GUN, DRUM_SHOTGUN, MAGNUM_REVOLVER, HARPOON_GUN, ROCKET_TUBE,
                DIESEL_GATLING, ANTI_MATERIEL_RIFLE, NAPALM_PROJECTOR,
                THE_PENITENT, CHOIR_RIFLE, THE_CENSER, OSSUARY_REPEATER, THE_FLAYED_GOD, SHARD_CULLER, LIGHTNING_FORK, BLASPHEMY,
                REVOLVING_CARBINE, BUNTLINE, RIVET_DRILL, PUNT_GUN, GRANDLE_VOLLEY_GUN, TRENCH_PIKE, HAMMER_LAUNCHER, FAN_PISTOL, RIVET_DRIVER, KILN_MORTAR, DRUM_MORTAR, TRUSS_LINE_THROWER, SPARK_CASTER, GILDED_GLORY, COGLOADER, COIL_REPEATER, THUNDERHEAD_VOLLEY_GUN, FIELD_GUN,
                POWDER_AND_BALL, GRAPESHOT, PISTOL_ROUND, RIFLE_ROUND, MAGNUM_ROUND, HEAVY_ROUND, SHOTGUN_SHELL, RIVET, FLARE,
                GRENADE_ROUND, ROCKET, HARPOON_BOLT, KEROSENE_CANISTER, NAPALM_CANISTER, DIESEL_CANISTER, INCENSE);
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("arsenal", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.creative_arsenal.arsenal"))
            .icon(() -> PIPE_PISTOL.get().getDefaultInstance())
            .withTabsBefore(com.kragnoth.creativeengineering.registry.ModCreativeTabs.MAIN.getId())
            .displayItems((params, out) -> {
                tabOrder().forEach(i -> out.accept(i.get()));
                craftingOrder().forEach(i -> out.accept(i.get()));
                ModSuits.tabOrder().forEach(i -> out.accept(i.get()));
            })
            .build());

    public static void register(IEventBus modBus) {
        ModSuits.init();   // armour suits add their materials and items to the registers below
        com.kragnoth.creativearsenal.content.armour.ArmourVisibility.ATTACHMENTS.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        SOUNDS.register(modBus);
    }
}
