package com.kragnoth.creativearsenal.content.vanilla;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.SwingAnimation;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * Spears for people without a horse. Vanilla's hit nothing closer than two blocks, do three damage less than a sword at
 * half its speed or less, and refuse to jab until fully charged. Their reach stays as it is.
 */
public final class SpearTuning {
    /** What a sword has over a spear of the same material. */
    private static final double MORE_DAMAGE = 3;
    /** Jabs per second, for every material: about two thirds of a sword's damage over time, for one and a half blocks more reach. */
    private static final double SPEED = 1.1;
    /** Below this a jab does next to nothing but would still push its target. */
    private static final float LEAST_CHARGE = 0.5F;
    /** Blocks per second. Walking is 4.3; vanilla asks for 4.6. */
    private static final float CHARGE_SPEED = 3.5F;

    private SpearTuning() {}

    /** Every item made the way vanilla makes its spears, other mods' too. */
    public static void modify(ModifyDefaultComponentsEvent event) {
        if (!VanillaConfig.SPEARS_ON_FOOT.get()) return;
        event.modifyMatching((item, components) -> components.has(DataComponents.KINETIC_WEAPON) && components.has(DataComponents.PIERCING_WEAPON)
                && components.has(DataComponents.ATTACK_RANGE) && components.has(DataComponents.MINIMUM_ATTACK_CHARGE), (components, context, item) -> tune(components));
    }

    private static void tune(DataComponentMap.Builder spear) {
        AttackRange range = spear.get(DataComponents.ATTACK_RANGE);
        spear.set(DataComponents.ATTACK_RANGE, new AttackRange(0, range.maxReach(), 0, range.maxCreativeReach(), range.hitboxMargin(), range.mobFactor()));
        spear.set(DataComponents.MINIMUM_ATTACK_CHARGE, Math.min(LEAST_CHARGE, spear.get(DataComponents.MINIMUM_ATTACK_CHARGE)));
        spear.set(DataComponents.SWING_ANIMATION, new SwingAnimation(SwingAnimationType.STAB, (int) (20 / SPEED)));

        KineticWeapon charge = spear.get(DataComponents.KINETIC_WEAPON);
        Optional<KineticWeapon.Condition> hurts = charge.damageConditions().map(c -> new KineticWeapon.Condition(c.maxDurationTicks(), c.minSpeed(), Math.min(c.minRelativeSpeed(), CHARGE_SPEED)));
        spear.set(DataComponents.KINETIC_WEAPON, new KineticWeapon(charge.contactCooldownTicks(), charge.delayTicks(), charge.dismountConditions(),
                charge.knockbackConditions(), hurts, charge.forwardMovement(), charge.damageMultiplier(), charge.sound(), charge.hitSound()));

        ItemAttributeModifiers old = spear.get(DataComponents.ATTRIBUTE_MODIFIERS);
        if (old == null) return;
        List<ItemAttributeModifiers.Entry> entries = old.modifiers().stream().map(SpearTuning::tune).toList();
        spear.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(entries));
    }

    private static ItemAttributeModifiers.Entry tune(ItemAttributeModifiers.Entry entry) {
        AttributeModifier modifier = entry.modifier();
        double amount;
        if (entry.attribute().is(Attributes.ATTACK_DAMAGE) && modifier.is(Item.BASE_ATTACK_DAMAGE_ID)) amount = modifier.amount() + MORE_DAMAGE;
        else if (entry.attribute().is(Attributes.ATTACK_SPEED) && modifier.is(Item.BASE_ATTACK_SPEED_ID)) amount = SPEED - 4;
        else return entry;
        return new ItemAttributeModifiers.Entry(entry.attribute(), new AttributeModifier(modifier.id(), amount, modifier.operation()), entry.slot(), entry.display());
    }
}
