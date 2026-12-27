package com.kragnoth.creativearsenal.content.armour;

import net.minecraft.world.item.Item;

/**
 * A suit of cloth worn under armour, in Curios' body slot (CuriosCompat; Curios is optional: without it undersuits
 * cannot be worn). Drawn on the player as a thin layer that leaves the face showing (client/armour/UndersuitRenderer);
 * its small bonuses, alone and under its matching armour, come from data/<ns>/arsenal/undersuits/<cloth>.json.
 */
public class UndersuitItem extends Item {
    public final String cloth;

    public UndersuitItem(String cloth, Properties properties) {
        super(properties);
        this.cloth = cloth;
    }
}
