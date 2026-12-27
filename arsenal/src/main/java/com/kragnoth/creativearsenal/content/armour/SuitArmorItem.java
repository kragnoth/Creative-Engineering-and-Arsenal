package com.kragnoth.creativearsenal.content.armour;

import net.minecraft.world.item.Item;

/** One piece of a kitbashed armour suit (its armour properties come from ModSuits); the suit id ties it to its worn model and its set bonuses. */
public class SuitArmorItem extends Item {
    public final String suit;

    public SuitArmorItem(String suit, Properties properties) {
        super(properties);
        this.suit = suit;
    }
}
