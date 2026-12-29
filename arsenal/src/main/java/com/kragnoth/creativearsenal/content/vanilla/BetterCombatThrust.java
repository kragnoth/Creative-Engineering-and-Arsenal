package com.kragnoth.creativearsenal.content.vanilla;

import com.kragnoth.creativearsenal.CreativeArsenal;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;

/**
 * Better Combat's move for a planted thrust: the weapon's own first move, straight ahead and with our animation. Better Combat
 * is optional and not on our classpath, so its classes are found by name.
 */
public final class BetterCombatThrust {
    public static final String ANIMATION = "creative_arsenal:spear_planted_thrust";
    private static boolean broken;

    private BetterCombatThrust() {}

    /** The same net.bettercombat.api.AttackHand with another attack in it, or null if that didn't work. */
    public static Object of(Object hand) {
        if (broken) return null;
        try {
            RecordComponent[] parts = hand.getClass().getRecordComponents();
            Object[] values = new Object[parts.length];
            int attack = -1;
            for (int i = 0; i < parts.length; i++) {
                values[i] = parts[i].getAccessor().invoke(hand);
                if (parts[i].getName().equals("attack")) attack = i;
            }
            Object attributes = get(hand, "attributes");
            values[attack] = thrust(((Object[]) get(attributes, "attacks"))[0]);
            Class<?>[] types = Arrays.stream(parts).map(RecordComponent::getType).toArray(Class<?>[]::new);
            return hand.getClass().getConstructor(types).newInstance(values);
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            CreativeArsenal.LOGGER.warn("Better Combat has changed: planted spear thrusts look like other jabs", e);
            return null;
        }
    }

    private static Object thrust(Object jab) throws ReflectiveOperationException {
        for (Constructor<?> all : jab.getClass().getConstructors()) {
            if (all.getParameterCount() == 11) {
                return all.newInstance(get(jab, "conditions"), get(jab, "hitbox"), 1.0, get(jab, "movementSpeedMultiplier"), get(jab, "rangeMultiplier"),
                        get(jab, "angle"), get(jab, "upswing"), ANIMATION, get(jab, "swingSound"), get(jab, "impactSound"), get(jab, "trailParticles"));
            }
        }
        throw new NoSuchMethodException("Attack with 11 parts");
    }

    private static Object get(Object from, String name) throws ReflectiveOperationException {
        return from.getClass().getMethod(name).invoke(from);
    }
}
