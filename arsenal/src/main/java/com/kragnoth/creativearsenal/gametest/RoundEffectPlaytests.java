package com.kragnoth.creativearsenal.gametest;

import static com.kragnoth.creativearsenal.gametest.ArsenalPlaytests.shooter;
import static com.kragnoth.creativearsenal.gametest.ArsenalPlaytests.zombie;

import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import com.kragnoth.creativearsenal.content.arsenal.BulletEntity;
import com.kragnoth.creativearsenal.content.arsenal.GunAttackGoal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativeengineering.gametest.GameTest;
import com.kragnoth.creativeengineering.gametest.PlaytestHelper;
import com.kragnoth.creativeengineering.gametest.Playtests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What each kind of round does where it lands, and the server config behind it. Dev only. Rounds are flown by hand, dead
 * straight, inside one tick ({@link #fly}): no spread, and nothing but the round can hurt or light a target meanwhile.
 * Targets stand on the floor's top (y 3).
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class RoundEffectPlaytests {
    private static final String PLAYGROUND = "gametest/playground";
    /** Lets the light, the mobs' ground contact and chunk sections settle before a round is flown. */
    private static final int SETTLE = 5;
    /** The same for rounds the server flies itself: right after the start a new round may not tick yet. */
    private static final int AIRBORNE = 20;

    private RoundEffectPlaytests() {}

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        Playtests.functions(event, RoundEffectPlaytests.class);
    }

    @SubscribeEvent
    public static void instances(RegisterGameTestsEvent event) {
        Playtests.instances(event, RoundEffectPlaytests.class);
    }

    // ---- helpers

    /** Runs the check with a config value and puts the old one back at once: tests share one server, side by side. */
    static <T> void with(ModConfigSpec.ConfigValue<T> config, T value, Runnable check) {
        T old = config.get();
        config.set(value);
        try {
            check.run();
        } finally {
            config.set(old);
        }
    }

    /** As {@link #with}, at the normal player damage (gunDamageConfigScales doubles it for everyone while it runs). */
    private static void atNormalDamage(Runnable check) {
        with(ArsenalConfig.PLAYER_GUN_DAMAGE, 1.0, check);
    }

    private static BulletEntity round(PlaytestHelper h, LivingEntity shooter, Item gun) {
        GunStats s = ((GunItem) gun).stats();
        BulletEntity b = new BulletEntity(h.getLevel(), shooter, s.damage(), s.shot());
        s.onHitEffects().forEach(e -> b.addHitEffect(e.get()));
        b.setRelicTraits(s);
        return b;
    }

    /** Flies one of the gun's rounds from a point toward another until it is spent. */
    private static void fly(PlaytestHelper h, LivingEntity shooter, Item gun, Vec3 from, Vec3 to) {
        BulletEntity b = round(h, shooter, gun);
        Vec3 start = h.absoluteVec(from), way = h.absoluteVec(to).subtract(start);
        b.setPos(start);
        b.shoot(way.x, way.y, way.z, ((GunItem) gun).stats().velocity(), 0.0F);
        for (int i = 0; i < 40 && !b.isRemoved(); i++) {
            b.tick();
        }
        h.assertTrue(b.isRemoved(), gun + ": the round hit nothing");
    }

    private static Zombie tough(PlaytestHelper h, BlockPos pos) {
        Zombie z = zombie(h, pos);
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        z.setHealth(200.0F);
        return z;
    }

    private static float lost(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    /** A wall two blocks high, its face at z 10. */
    private static void wall(PlaytestHelper h, net.minecraft.world.level.block.Block block) {
        h.setBlock(new BlockPos(8, 3, 10), block);
        h.setBlock(new BlockPos(8, 4, 10), block);
    }

    private static final Vec3 BEFORE_WALL = new Vec3(8.5, 4.4, 9.0), WALL = new Vec3(8.5, 4.4, 10.5);

    // ---- grenades and rockets

    /** Bursts at the wall hurt what stands beside it: a grenade within 5 blocks, a rocket further, neither beyond. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void burstsHurtByReach(PlaytestHelper h) {
        Player p = shooter(h);
        wall(h, Blocks.OBSIDIAN);
        Zombie beside = tough(h, new BlockPos(10, 3, 9));
        Zombie away = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(8.5, 3.0, 3.0));   // 6 from the burst: 5 is a grenade's reach, 7 a rocket's
        away.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(net.minecraft.world.item.Items.CARVED_PUMPKIN));
        h.runAfterDelay(SETTLE, () -> atNormalDamage(() -> {
            h.assertTrue(lost(beside) == 0 && lost(away) == 0, "hurt before the shot");
            fly(h, p, ModArsenal.GRENADE_LAUNCHER.get(), BEFORE_WALL, WALL);
            float grenade = lost(beside);
            h.assertTrue(grenade > 0, "the grenade's burst did not hurt the zombie beside it");
            h.assertTrue(lost(away) == 0, "the grenade reached 6 blocks");
            beside.setHealth(200.0F);
            beside.invulnerableTime = 0;
            fly(h, p, ModArsenal.ROCKET_TUBE.get(), BEFORE_WALL, WALL);
            h.assertTrue(lost(beside) > grenade, "a rocket (" + lost(beside) + ") is no stronger than a grenade (" + grenade + ")");
            h.assertTrue(lost(away) > 0, "the rocket did not reach 6 blocks");
            h.succeed();
        }));
    }

    /** explosivesBreakBlocks: off, a rocket spares a dirt wall (grenades: grenadeSparesBlocksByDefault); on, both break it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void explosivesConfigBreaksBlocks(PlaytestHelper h) {
        Player p = shooter(h);
        BlockPos hit = new BlockPos(8, 4, 10);
        h.runAfterDelay(SETTLE, () -> {
            wall(h, Blocks.DIRT);
            with(ArsenalConfig.EXPLOSIVES_BREAK_BLOCKS, false, () -> fly(h, p, ModArsenal.ROCKET_TUBE.get(), BEFORE_WALL, WALL));
            h.assertTrue(h.getBlockState(hit).is(Blocks.DIRT), "a rocket broke the wall with explosivesBreakBlocks off");
            for (Item gun : new Item[] {ModArsenal.GRENADE_LAUNCHER.get(), ModArsenal.ROCKET_TUBE.get()}) {
                wall(h, Blocks.DIRT);
                with(ArsenalConfig.EXPLOSIVES_BREAK_BLOCKS, true, () -> fly(h, p, gun, BEFORE_WALL, WALL));
                h.assertTrue(h.getBlockState(hit).isAir(), gun + " spared the wall with explosivesBreakBlocks on");
            }
            h.succeed();
        });
    }

    // ---- fire

    /** Flame and flares set what they hit alight, 4 and 6 seconds, and hurt it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void flameAndFlareIgnite(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie flamed = zombie(h, new BlockPos(4, 3, 8)), flared = zombie(h, new BlockPos(11, 3, 8));
        h.runAfterDelay(SETTLE, () -> {
            h.assertTrue(!flamed.isOnFire() && !flared.isOnFire(), "alight before the shot");
            fly(h, p, ModArsenal.KEROSENE_FLAMETHROWER.get(), new Vec3(4.5, 4.0, 7.0), new Vec3(4.5, 4.0, 8.5));
            fly(h, p, ModArsenal.FLARE_PISTOL.get(), new Vec3(11.5, 4.0, 6.0), new Vec3(11.5, 4.0, 8.5));
            h.assertTrue(flamed.getRemainingFireTicks() == 80 && lost(flamed) > 0, "flame: " + flamed.getRemainingFireTicks() + " ticks of fire, " + lost(flamed) + " damage");
            h.assertTrue(flared.getRemainingFireTicks() == 120 && lost(flared) > 0, "flare: " + flared.getRemainingFireTicks() + " ticks of fire, " + lost(flared) + " damage");
            h.succeed();
        });
    }

    /** Napalm lights everything within two blocks of where it lands, not what stands further off. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void napalmSplashes(PlaytestHelper h) {
        Player p = shooter(h);
        wall(h, Blocks.STONE);
        Zombie near = zombie(h, new BlockPos(9, 3, 9)), far = zombie(h, new BlockPos(12, 3, 9));
        h.runAfterDelay(SETTLE, () -> {
            h.assertTrue(!near.isOnFire() && !far.isOnFire(), "alight before the shot");
            fly(h, p, ModArsenal.NAPALM_PROJECTOR.get(), BEFORE_WALL.subtract(0.3, 0, 0), WALL.subtract(0.3, 0, 0));
            h.assertTrue(near.getRemainingFireTicks() == 100, "beside the splash: " + near.getRemainingFireTicks() + " ticks of fire");
            h.assertTrue(!far.isOnFire(), "napalm splashed 3 blocks");
            h.succeed();
        });
    }

    /** fireSpreads: flame and flares light the block they hit only when it is on. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void fireConfigLightsBlocks(PlaytestHelper h) {
        Player p = shooter(h);
        BlockPos before = new BlockPos(8, 3, 9);
        Vec3 from = new Vec3(8.5, 3.5, 9.2), to = new Vec3(8.5, 3.5, 10.5);
        h.runAfterDelay(SETTLE, () -> {
            wall(h, Blocks.OAK_PLANKS);
            for (Item gun : new Item[] {ModArsenal.KEROSENE_FLAMETHROWER.get(), ModArsenal.FLARE_PISTOL.get()}) {
                with(ArsenalConfig.FIRE_SPREADS, false, () -> fly(h, p, gun, from, to));
                h.assertTrue(h.getBlockState(before).isAir(), gun + " lit a block with fireSpreads off");
                with(ArsenalConfig.FIRE_SPREADS, true, () -> fly(h, p, gun, from, to));
                h.assertTrue(h.getBlockState(before).getBlock() instanceof BaseFireBlock, gun + " lit nothing with fireSpreads on");
                h.setBlock(before, Blocks.AIR);
            }
            h.succeed();
        });
    }

    // ---- solid rounds

    /** A heavy round goes through three mobs in a line, hits each once and stops; an ordinary one stops at the first. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void heavyRoundStopsAtThree(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie[] line = new Zombie[4];
        for (int i = 0; i < 4; i++) {
            line[i] = tough(h, new BlockPos(4, 3, 5 + 2 * i));
        }
        Vec3 from = new Vec3(4.5, 4.2, 2.5), to = new Vec3(4.5, 4.2, 12.5);
        h.runAfterDelay(SETTLE, () -> atNormalDamage(() -> {
            fly(h, p, ModArsenal.MUSKET.get(), from, to);
            h.assertTrue(lost(line[0]) > 0 && lost(line[1]) == 0, "a musket ball: " + lost(line[0]) + ", " + lost(line[1]));
            line[0].setHealth(200.0F);
            fly(h, p, ModArsenal.ANTI_MATERIEL_RIFLE.get(), from, to);
            float damage = ModArsenal.ANTI_MATERIEL_RIFLE.get().stats().damage();
            for (int i = 0; i < 3; i++) {
                h.assertTrue(lost(line[i]) > damage / 2 && lost(line[i]) <= damage, "zombie " + (i + 1) + " lost " + lost(line[i]) + " to one round of " + damage);
            }
            h.assertTrue(lost(line[3]) == 0, "went through three and hit a fourth");
            h.succeed();
        }));
    }

    /** Pellets that land in the same tick all count: four do four times the damage of one. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void everyPelletCounts(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = tough(h, new BlockPos(4, 3, 6));
        h.runAfterDelay(SETTLE, () -> atNormalDamage(() -> {
            Vec3 from = new Vec3(4.5, 4.2, 4.5), to = new Vec3(4.5, 4.2, 6.5);
            fly(h, p, ModArsenal.PUMP_SHOTGUN.get(), from, to);
            float one = lost(z);
            h.assertTrue(one > 0, "the first pellet did nothing");
            for (int i = 0; i < 3; i++) {
                fly(h, p, ModArsenal.PUMP_SHOTGUN.get(), from, to);
            }
            h.assertTrue(Math.abs(lost(z) - 4 * one) < 0.01F, "one pellet " + one + ", four " + lost(z));
            h.succeed();
        }));
    }

    private static void fire(PlaytestHelper h, Player p, Item item, LivingEntity at) {
        ItemStack gun = new ItemStack(item);
        GunItem.setLoaded(gun, 1);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at.position().add(0, 1.4, 0));
        h.assertTrue(GunItem.fire(h.getLevel(), p, gun), item + " misfired");
    }

    /** A shotgun blast is one hit: hurt once, for what its pellets would do one by one, armour included. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void blastIsOneHit(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = tough(h, new BlockPos(4, 3, 3));
        z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
        int[] hits = {0}, marked = {0};
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> count = e -> {
            if (e.getEntity() == z) {
                hits[0]++;
                marked[0] = e.getSource().getDirectEntity().getPersistentData().getIntOr(com.kragnoth.creativearsenal.content.arsenal.Blast.PELLETS, 0);
            }
        };
        int pellets = ModArsenal.PUMP_SHOTGUN.get().stats().pellets();
        float[] one = {0};
        h.runAfterDelay(AIRBORNE, () -> {
            fly(h, p, ModArsenal.PUMP_SHOTGUN.get(), new Vec3(4.5, 4.4, 2.6), new Vec3(4.5, 4.4, 3.5));
            one[0] = lost(z);
            h.assertTrue(one[0] > 0, "a single pellet did nothing");
            z.setHealth(200.0F);
            p.setPos(h.absoluteVec(new Vec3(4.5, 3.0, 2.8)));
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(count);
            fire(h, p, ModArsenal.PUMP_SHOTGUN.get(), z);
        });
        h.runAfterDelay(AIRBORNE + 5, () -> {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(count);
            h.assertTrue(hits[0] == 1, "hurt " + hits[0] + " times");
            h.assertTrue(marked[0] == pellets, "marked as " + marked[0] + " pellets");
            h.assertTrue(Math.abs(lost(z) - pellets * one[0]) < 0.05F, "one pellet " + one[0] + ", a blast of " + pellets + ": " + lost(z));
            h.succeed();
        });
    }

    /** A mob pressed against the shooter is hit, however close it stands. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 80)
    public static void pointBlankHits(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = tough(h, new BlockPos(4, 3, 7));
        double[] distances = {0.05, 0.25, 0.5, 0.75, 0.9, 1.1};
        for (int i = 0; i < distances.length; i++) {
            double distance = distances[i];
            h.runAfterDelay(AIRBORNE + 6 * i, () -> {
                z.setHealth(200.0F);
                z.setDeltaMovement(Vec3.ZERO);
                p.setPos(z.position().add(0, 0, -distance));
                fire(h, p, ModArsenal.MUSKET.get(), z);
            });
            h.runAfterDelay(AIRBORNE + 6 * i + 4, () -> h.assertTrue(lost(z) > 0, "missed from " + distance + " blocks: shooter " + p.position() + ", zombie " + z.getBoundingBox()));
        }
        h.runAfterDelay(AIRBORNE + 6 * distances.length, h::succeed);
    }

    /** Whoever stands in the shooter's back is not hit by a shot the other way. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void pointBlankSparesBehind(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie behind = tough(h, new BlockPos(4, 3, 5)), ahead = tough(h, new BlockPos(4, 3, 8));
        h.runAfterDelay(AIRBORNE, () -> {
            p.setPos(behind.position().add(0, 0, 0.1));
            fire(h, p, ModArsenal.MUSKET.get(), ahead);
        });
        h.runAfterDelay(AIRBORNE + 5, () -> {
            h.assertTrue(lost(behind) == 0 && lost(ahead) > 0, "behind lost " + lost(behind) + ", ahead " + lost(ahead));
            h.succeed();
        });
    }

    /** Nobody is shot through a wall they lean on. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void pointBlankStopsAtWall(PlaytestHelper h) {
        Player p = shooter(h);
        wall(h, Blocks.IRON_BARS);
        h.setBlock(new BlockPos(8, 2, 10), Blocks.STONE);
        for (int y = 3; y < 5; y++) {
            for (int x : new int[] {7, 9}) {
                h.setBlock(new BlockPos(x, y, 10), Blocks.OBSIDIAN);
            }
        }
        Zombie z = tough(h, new BlockPos(8, 3, 10));
        z.setPos(h.absoluteVec(new Vec3(8.5, 3.0, 10.9)));
        p.setPos(h.absoluteVec(new Vec3(8.5, 3.0, 10.1)));
        h.runAfterDelay(AIRBORNE, () -> {
            p.setPos(h.absoluteVec(new Vec3(8.5, 3.0, 10.1)));
            z.setPos(h.absoluteVec(new Vec3(8.5, 3.0, 10.9)));
            fire(h, p, ModArsenal.MUSKET.get(), z);
        });
        h.runAfterDelay(AIRBORNE + 5, () -> {
            h.assertTrue(lost(z) == 0, "hit through the bars");
            h.succeed();
        });
    }

    /** A harpoon in a wall hauls its shooter toward it and forgets the fall (mobs: harpoonReelsMobIn). */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void harpoonHaulsShooterToWall(PlaytestHelper h) {
        Player p = shooter(h);
        wall(h, Blocks.STONE);
        p.setPos(h.absoluteVec(new Vec3(8.5, 3.0, 3.5)));
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 12;
        fly(h, p, ModArsenal.HARPOON_GUN.get(), new Vec3(8.5, 4.4, 4.0), WALL);
        Vec3 pull = p.getDeltaMovement(), way = h.absoluteVec(WALL).subtract(p.position()).normalize();
        h.assertTrue(pull.dot(way) > 1.0, "hauled by " + pull + ", the wall is toward " + way);
        h.assertTrue(p.fallDistance == 0, "fall distance kept: " + p.fallDistance);
        h.succeed();
    }

    // ---- effects on hit

    /** The Penitent withers, the Choir Rifle marks with glowing, the Rivet Drill slows; a musket ball does none of it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 40)
    public static void hitsApplyTheGunsEffect(PlaytestHelper h) {
        record Case(Item gun, Holder<MobEffect> effect) {}
        Player p = shooter(h);
        Zombie z = tough(h, new BlockPos(4, 3, 6));
        h.runAfterDelay(SETTLE, () -> {
            Vec3 from = new Vec3(4.5, 4.2, 4.5), to = new Vec3(4.5, 4.2, 6.5);
            fly(h, p, ModArsenal.MUSKET.get(), from, to);
            h.assertTrue(z.getActiveEffects().isEmpty(), "a musket ball gave " + z.getActiveEffects());
            for (Case c : java.util.List.of(new Case(ModArsenal.THE_PENITENT.get(), MobEffects.WITHER),
                    new Case(ModArsenal.CHOIR_RIFLE.get(), MobEffects.GLOWING), new Case(ModArsenal.RIVET_DRILL.get(), MobEffects.SLOWNESS))) {
                fly(h, p, c.gun(), from, to);
                h.assertTrue(z.hasEffect(c.effect()) && z.getActiveEffects().size() == 1, c.gun() + " gave " + z.getActiveEffects());
                z.removeAllEffects();
            }
            h.succeed();
        });
    }

    /** The Censer's smoke blinds and weakens the mob standing in it. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 100)
    public static void censerSmokeBlindsAndWeakens(PlaytestHelper h) {
        Player p = shooter(h);
        Zombie z = tough(h, new BlockPos(4, 3, 7));
        h.runAfterDelay(SETTLE, () -> {
            fly(h, p, ModArsenal.THE_CENSER.get(), new Vec3(4.5, 4.0, 5.5), new Vec3(4.5, 4.0, 7.5));
            h.succeedWhen(() -> h.assertTrue(z.hasEffect(MobEffects.BLINDNESS) && z.hasEffect(MobEffects.WEAKNESS), "in the smoke: " + z.getActiveEffects()));
        });
    }

    // ---- config: who may shoot, and how hard

    /** mobsUseGuns: a mob with a gun and a target shoots only while it is on. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void mobsUseGunsConfig(PlaytestHelper h) {
        Zombie z = zombie(h, new BlockPos(4, 3, 4));
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 3, 9));
        z.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModArsenal.PIPE_PISTOL.get()));
        GunAttackGoal goal = new GunAttackGoal(z);
        with(ArsenalConfig.MOBS_USE_GUNS, true, () -> {
            h.assertTrue(!goal.canUse(), "shoots with no target");
            z.setTarget(pig);
            h.assertTrue(goal.canUse(), "mobsUseGuns on, but it won't shoot");
        });
        with(ArsenalConfig.MOBS_USE_GUNS, false, () -> h.assertTrue(!goal.canUse() && !goal.canContinueToUse(), "mobsUseGuns off, but it shoots"));
        h.succeed();
    }

    /** mobGunDamage scales mobs' guns against anything, mobVsPlayer on this difficulty only against players. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void mobGunDamageConfig(PlaytestHelper h) {
        Zombie z = zombie(h, new BlockPos(4, 3, 4));
        Player victim = h.makeMockPlayer(GameType.SURVIVAL);
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 3, 9));
        BulletEntity b = round(h, z, ModArsenal.MUSKET.get());
        var perDifficulty = ArsenalConfig.MOB_VS_PLAYER[h.getLevel().getDifficulty().getId()];
        with(ArsenalConfig.MOB_GUN_DAMAGE, 2.0, () -> {
            for (double share : new double[] {0.25, 0.0, 1.0}) {
                with(perDifficulty, share, () -> {
                    for (LivingEntity target : new LivingEntity[] {victim, pig}) {
                        target.setHealth(target.getMaxHealth());
                        target.invulnerableTime = 0;
                        target.hurtServer(h.getLevel(), b.source(target), 4.0F);
                        float want = 4.0F * 2.0F * (target == victim ? (float) share : 1.0F);
                        h.assertTrue(Math.abs(lost(target) - want) < 0.01F, (target == victim ? "player" : "pig") + " at mobVsPlayer " + share
                                + " lost " + lost(target) + ", expected " + want);
                    }
                });
            }
        });
        h.succeed();
    }

    /** endermanDodge: at 1 they dodge every round, at 0 none. */
    @GameTest(template = PLAYGROUND, timeoutTicks = 20)
    public static void endermanDodgeConfig(PlaytestHelper h) {
        var e = h.spawnWithNoFreeWill(EntityType.ENDERMAN, new BlockPos(4, 3, 7));
        BulletEntity b = round(h, shooter(h), ModArsenal.MUSKET.get());
        for (double chance : new double[] {1.0, 0.0}) {
            with(ArsenalConfig.ENDERMAN_DODGE, chance, () -> {
                for (int i = 0; i < 50; i++) {
                    h.assertTrue(b.source(e).is(ModArsenal.BULLET_UNSEEN_DAMAGE) == (chance == 0.0), "endermanDodge " + chance + ": wrong at round " + i);
                }
            });
        }
        h.succeed();
    }
}
