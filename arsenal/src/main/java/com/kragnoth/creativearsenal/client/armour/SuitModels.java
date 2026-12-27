package com.kragnoth.creativearsenal.client.armour;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.armour.SuitArmorItem;
import com.kragnoth.creativearsenal.registry.ModSuits;
import java.io.Reader;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Worn models of the armour suits, built at resource load from assets/creative_arsenal/armour/<suit>.json
 * (written by tools/stylekit/armour_kit.py export): for each slot, one child ModelPart per cube under the vanilla
 * bone it rides, posed with the cube's offset and ZYX rotation, box UVs into the suit atlas
 * (textures/entity/equipment/humanoid*&#47;<suit>.png, named by equipment/<suit>.json). Resource packs can replace both.
 * Each is handed out through NeoForge's armour model hook, following the pose of the vanilla armour model it stands in for.
 */
@EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
public final class SuitModels {
    private SuitModels() {}

    /** What a worn piece's model is made for: the vanilla armour model it replaces (one per kind of wearer) gives its pose. */
    private record Key(String suit, EquipmentSlot slot, boolean baby, HumanoidModel<?> leader) {}

    private record Shape(JsonArray cubes, int texW, int texH) {}

    private static final Map<String, Map<EquipmentSlot, Shape>> SHAPES = new HashMap<>();
    private static final Map<Key, FollowingModel> MODELS = new HashMap<>();
    /**
     * Baby zombies, piglins and so on have their own proportions since 26.1 (1.21.1 shrank the grown-up armour): per
     * bone, what maps the grown-up body box onto the baby one of HumanoidModel.createBabyArmorMesh.
     */
    private static final Map<String, PartPose> BABY = Map.of(
            "head", new PartPose(0.0F, 1.0F, -0.5F, 0, 0, 0, 1.125F, 1.0F, 1.0F),
            "body", new PartPose(0.0F, -3.0F, 0.0F, 0, 0, 0, 0.75F, 5 / 12F, 0.75F),
            "right_arm", new PartPose(0.5F, 5 / 6F, -0.03F, 0, 0, 0, 0.5F, 5 / 12F, 0.75F),
            "left_arm", new PartPose(-0.5F, 5 / 6F, -0.03F, 0, 0, 0, 0.5F, 5 / 12F, 0.75F),
            "right_leg", new PartPose(0.5F, -0.2F, -0.5F, 0, 0, 0, 0.75F, 4.1F / 12F, 0.75F),
            "left_leg", new PartPose(-0.5F, -0.2F, -0.5F, 0, 0, 0, 0.75F, 4.1F / 12F, 0.75F));
    private static final String[] BONES = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final Map<String, EquipmentSlot> SLOTS = Map.of("head", EquipmentSlot.HEAD, "chest", EquipmentSlot.CHEST,
            "legs", EquipmentSlot.LEGS, "feet", EquipmentSlot.FEET);

    @SubscribeEvent
    public static void reload(AddClientReloadListenersEvent event) {
        event.addListener(CreativeArsenal.id("suit_models"), (ResourceManagerReloadListener) SuitModels::load);
    }

    private static void load(ResourceManager rm) {
        com.kragnoth.creativearsenal.client.arsenal.GunArmPoses.clearCache();   // gun models may have changed too
        UndersuitModel.clear();
        MODELS.clear();
        SHAPES.clear();
        for (ModSuits.Spec spec : ModSuits.SPECS) {
            var id = CreativeArsenal.id("armour/" + spec.id() + ".json");
            var res = rm.getResource(id);
            if (res.isEmpty()) {
                CreativeArsenal.LOGGER.warn("Armour model {} missing", id);
                continue;
            }
            try (Reader r = res.get().openAsReader()) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                JsonArray size = o.getAsJsonArray("texture");
                Map<EquipmentSlot, Shape> bySlot = new EnumMap<>(EquipmentSlot.class);
                for (var e : o.getAsJsonObject("slots").entrySet()) {
                    bySlot.put(SLOTS.get(e.getKey()), new Shape(e.getValue().getAsJsonArray(), size.get(0).getAsInt(), size.get(1).getAsInt()));
                }
                SHAPES.put(spec.id(), bySlot);
                bySlot.values().forEach(s -> build(s, false));   // a broken file is reported here, not while drawing
            } catch (Exception ex) {
                CreativeArsenal.LOGGER.error("Armour model {}: {}", id, ex.toString());
            }
        }
    }

    private static ModelPart build(Shape shape, boolean baby) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> bones = new HashMap<>();
        for (String b : BONES) {
            PartDefinition bone = root.addOrReplaceChild(b, CubeListBuilder.create(), PartPose.ZERO);
            if (b.equals("head")) {
                bone.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
            }
            bones.put(b, baby ? bone.addOrReplaceChild("fit", CubeListBuilder.create(), BABY.get(b)) : bone);
        }
        int n = 0;
        for (JsonElement el : shape.cubes()) {
            JsonObject c = el.getAsJsonObject();
            float[] pv = floats(c, "pivot");
            float[] rot = floats(c, "rot");
            float[] o = floats(c, "o");
            float[] s = floats(c, "s");
            float[] g = floats(c, "g");
            float[] uv = floats(c, "uv");
            CubeListBuilder box = CubeListBuilder.create().texOffs((int) uv[0], (int) uv[1]).mirror(c.get("mirror").getAsBoolean())
                    .addBox(o[0], o[1], o[2], s[0], s[1], s[2], new CubeDeformation(g[0], g[1], g[2]));
            bones.get(c.get("bone").getAsString()).addOrReplaceChild("c" + n++, box,
                    PartPose.offsetAndRotation(pv[0], pv[1], pv[2], rot[0], rot[1], rot[2]));
        }
        return LayerDefinition.create(mesh, shape.texW(), shape.texH()).bakeRoot();
    }

    private static float[] floats(JsonObject o, String key) {
        JsonArray a = o.getAsJsonArray(key);
        float[] f = new float[a.size()];
        for (int i = 0; i < f.length; i++) {
            f[i] = a.get(i).getAsFloat();
        }
        return f;
    }

    @SubscribeEvent
    public static void extensions(RegisterClientExtensionsEvent event) {
        Item[] items = ModSuits.ITEMS.values().stream().flatMap(l -> l.stream()).map(d -> (Item) d.get()).toArray(Item[]::new);
        event.registerItem(new IClientItemExtensions() {
            @Override
            public Model<?> getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType layer, Model original) {
                boolean baby = layer == EquipmentClientInfo.LayerType.HUMANOID_BABY;
                if (!baby && layer != EquipmentClientInfo.LayerType.HUMANOID && layer != EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS) {
                    return original;
                }
                Equippable worn = stack.get(DataComponents.EQUIPPABLE);
                if (worn != null && stack.getItem() instanceof SuitArmorItem s && original instanceof HumanoidModel<?> leader) {
                    var bySlot = SHAPES.get(s.suit);
                    Shape shape = bySlot == null ? null : bySlot.get(worn.slot());
                    if (shape != null) {
                        return MODELS.computeIfAbsent(new Key(s.suit, worn.slot(), baby, leader), k -> new FollowingModel(build(shape, k.baby()), k.leader()));
                    }
                }
                return original;
            }

            /** Babies wear the same cubes, so the same texture: vanilla would look for a separate one in humanoid_baby. */
            @Override
            public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type, EquipmentClientInfo.Layer layer, Identifier usual) {
                return type == EquipmentClientInfo.LayerType.HUMANOID_BABY ? layer.getTextureLocation(EquipmentClientInfo.LayerType.HUMANOID) : usual;
            }
        }, items);
    }
}
