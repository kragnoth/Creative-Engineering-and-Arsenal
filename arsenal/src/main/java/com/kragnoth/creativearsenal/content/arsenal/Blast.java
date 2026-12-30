package com.kragnoth.creativearsenal.content.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The pellets of one trigger pull that reach the same target in the same tick. They land together at the end of the
 * tick as one hit with their damage added up, so whatever answers a hit (thorns, mobs that call for help) answers once.
 * Armour and shove still come out as they would pellet by pellet.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID)
public final class Blast {
    /** In the round's persistent data: how many pellets a hit stands for. For mods whose bonuses count or roll per hit. */
    public static final String PELLETS = "creative_arsenal:pellets";

    private static final List<Blast> PENDING = new ArrayList<>();
    private static Blast landing;

    private final Object volley;
    private final Entity target;
    private final BulletEntity round;
    private int pellets;

    private Blast(Object volley, Entity target, BulletEntity round) {
        this.volley = volley;
        this.target = target;
        this.round = round;
    }

    /** A pellet reached the target. {@code volley} is shared by all rounds of one trigger pull. */
    static void add(Object volley, Entity target, BulletEntity round) {
        for (Blast blast : PENDING) {
            if (blast.volley == volley && blast.target == target) {
                blast.pellets++;
                return;
            }
        }
        Blast blast = new Blast(volley, target, round);
        blast.pellets = 1;
        PENDING.add(blast);
    }

    // Early, so other mods that act at the end of the tick already see the hit
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void land(LevelTickEvent.Post event) {
        if (PENDING.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Blast> due = PENDING.stream().filter(b -> b.round.level() == level).toList();
        PENDING.removeAll(due);
        for (Blast blast : due) {
            if (blast.target.isRemoved() || blast.target.level() != level) {
                continue;
            }
            landing = blast;
            try {
                blast.round.strike(level, blast.target, blast.pellets);
            } finally {
                landing = null;
            }
        }
    }

    /** Armour is weaker against big hits, so it is asked about a single pellet. */
    @SubscribeEvent
    public static void armour(LivingIncomingDamageEvent event) {
        Blast blast = landing;
        if (blast == null || blast.pellets == 1 || event.getEntity() != blast.target || event.getSource().getDirectEntity() != blast.round) {
            return;
        }
        LivingEntity target = event.getEntity();
        int pellets = blast.pellets;
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> {
            float damage = container.getNewDamage();
            float each = damage / pellets;
            float through = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(target, each, container.getSource(),
                    target.getArmorValue(), (float) target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS));
            return reduction <= 0.0F ? reduction : damage - through * pellets;
        });
    }

    /** Every knock halves the speed so far and adds its own: 1, 1.5, 1.75 times one pellet's and so on, up to twice. */
    @SubscribeEvent
    public static void shove(LivingKnockBackEvent event) {
        if (landing != null && event.getEntity() == landing.target) {
            event.setStrength(event.getStrength() * (float) (2.0 - Math.pow(0.5, landing.pellets - 1)));
        }
    }

    @SubscribeEvent
    public static void clear(ServerStoppedEvent event) {
        PENDING.clear();
    }
}
