package com.kragnoth.creativearsenal.client.arsenal;

import com.kragnoth.creativearsenal.CreativeArsenal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;

/**
 * The split gun models (models/item/part/GUN/body.json and GUN/ROLE.json), listed from the generated
 * {@link GunPartTable}. The guns that have an entry are drawn by {@link GunItemModel}, which loads and bakes these
 * models as dependencies of the gun's item definition.
 */
public final class GunParts {
    /** One moving part: its model and bounds in model pixels (from x, y, z, then to x, y, z). */
    public record Part(Identifier model, float[] bounds) {
        float height() { return bounds[4] - bounds[1]; }
        float length() { return bounds[5] - bounds[2]; }
        float centerX() { return (bounds[0] + bounds[3]) / 2.0F; }
        float centerY() { return (bounds[1] + bounds[4]) / 2.0F; }
        float centerZ() { return (bounds[2] + bounds[5]) / 2.0F; }
    }

    /** One gun: its still body and its moving parts by role (hammer, bolt, drum, mag, slide). */
    public record Entry(Identifier body, Map<String, Part> parts) {}

    private static final Map<String, Entry> GUNS = new HashMap<>();

    static {
        for (var gun : GunPartTable.PARTS.entrySet()) {
            Map<String, Part> parts = new HashMap<>();
            for (var role : gun.getValue().entrySet()) {
                parts.put(role.getKey(), new Part(CreativeArsenal.id("item/part/" + gun.getKey() + "/" + role.getKey()), role.getValue()));
            }
            GUNS.put(gun.getKey(), new Entry(CreativeArsenal.id("item/part/" + gun.getKey() + "/body"), parts));
        }
    }

    private GunParts() {}

    /** The gun's parts by its item id path (e.g. "six_shot_revolver"), or null if it is not split. */
    public static Entry get(String gunId) {
        return GUNS.get(gunId);
    }

    public static List<String> ids() {
        return List.copyOf(GUNS.keySet());
    }

    /** Nothing to do since 26.1.2 (the item definitions pull the models in); CEClient still calls it. */
    public static void init() {}
}
