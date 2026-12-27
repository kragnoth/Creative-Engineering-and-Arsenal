package com.kragnoth.creativeengineering.content.drinks;

import net.minecraft.world.item.Item;

/**
 * A bottle of one of the drinks (docs/fermentation-spec.md, docs/distilling-spec.md). It is food that is always
 * drinkable; the drink animation, sound and effects come from its consumable component and the empty glass bottle from
 * its use remainder (ModItems.drink). 250 mB a bottle: Create's Spout fills it and the Item Drain empties it.
 * The liquid layer is tinted with the drink's fluid colour (client).
 */
public class DrinkItem extends Item {
    public final String fluid;

    public DrinkItem(String fluid, Properties p) {
        super(p);
        this.fluid = fluid;
    }
}
