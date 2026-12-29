package com.kragnoth.creativearsenal.content.armour;

import net.neoforged.fml.ModList;

/** Apart from {@link CuriosCompat}: asking that class loads it, and without Curios it can't be loaded. */
public final class CuriosPresent {
    public static final boolean LOADED = ModList.get() != null && ModList.get().isLoaded("curios");

    private CuriosPresent() {}
}
