package com.kragnoth.creativearsenal.client.arsenal;

import com.google.common.base.Suppliers;
import com.kragnoth.creativearsenal.CreativeArsenal;
import com.kragnoth.creativearsenal.content.arsenal.GunItem;
import com.kragnoth.creativearsenal.content.arsenal.GunStats;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Item model type {@code creative_arsenal:gun}: draws a split gun (see {@link GunParts}) from its body and moving
 * parts, in every place an item is drawn: hand, third person, other players, the ground, frames and the inventory.
 * The item definition is {@code {"type": "creative_arsenal:gun", "gun": "creative_arsenal:musket"}}; the display
 * transforms, GUI light and particle come from models/item/GUN.json. Every piece is one layer of the item's render
 * state, posed by {@link GunAnim} (fire, and reloads by mechanism) after the display transform.
 * Written from scratch (Scorched Guns read for the idea only).
 */
final class GunItemModel implements ItemModel {
    /** Baked quads of one piece. */
    private record Piece(QuadCollection quads, Supplier<Vector3fc[]> extents, boolean animated) {
        static Piece bake(ModelBaker baker, Identifier id) {
            ResolvedModel model = baker.getModel(id);
            QuadCollection quads = model.bakeTopGeometry(model.getTopTextureSlots(), baker, BlockModelRotation.IDENTITY);
            return new Piece(quads, Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(quads.getAll())), quads.hasMaterialFlag(2));
        }
    }

    /** Corners of a box a little over a slot wide, centred once the layer's half block offset is taken off (see {@link #spillsFromSlot}). */
    private static final Vector3fc[] OVER_SLOT = {new Vector3f(-0.2F, -0.2F, -0.2F), new Vector3f(1.2F, 1.2F, 1.2F)};

    private final String id;
    private final GunParts.Entry gun;
    private final Piece body;
    private final Map<String, Piece> parts;
    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final Supplier<Boolean> spillsFromSlot = Suppliers.memoize(this::spillsFromSlot);

    private GunItemModel(String id, GunParts.Entry gun, Piece body, Map<String, Piece> parts, ModelRenderProperties properties,
            Matrix4fc transformation) {
        this.id = id;
        this.gun = gun;
        this.body = body;
        this.parts = parts;
        this.properties = properties;
        this.transformation = transformation;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver, ItemDisplayContext context,
            @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        GunStats stats = stack.getItem() instanceof GunItem g ? g.stats() : null;
        boolean held = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        float sinceShot = GunAnim.NO_SHOT;
        GunAnim.Reload reload = GunAnim.Reload.IDLE;
        Minecraft mc = Minecraft.getInstance();
        if (stats != null && held && mc.level != null) {
            float now = mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            if (context.firstPerson()) {
                sinceShot = GunRecoil.sinceShot(now);     // the local player's shot, so only drawn in the local first person view
            }
            reload = GunAnim.reloadOf(stack, stats, now);
        }
        if (held) {
            output.setAnimated();
        }
        PoseStack pose = new PoseStack();
        pose.mulPose(transformation);
        if (stats != null) {
            GunAnim.gun(pose, stats, reload, held && !context.firstPerson() && reload.active() ? grip(context) : null);
        }
        layer(output, stack, context, body, pose);
        for (var part : gun.parts().entrySet()) {
            if (stats != null && !GunAnim.visible(part.getKey(), stats, reload)) {
                continue;
            }
            pose.pushPose();
            if (stats != null) {
                GunAnim.part(pose, part.getKey(), part.getValue(), stats, sinceShot, reload);
            }
            layer(output, stack, context, parts.get(part.getKey()), pose);
            pose.popPose();
        }
        if (stats != null && held) {
            round(output, stack, stats, reload, resolver, context, level, owner, pose);
        }
        if (context == ItemDisplayContext.GUI && spillsFromSlot.get()) {
            output.newLayer().setExtents(() -> OVER_SLOT);
        }
    }

    /** The point of the gun that sits in the hand in third person: where the display transform puts the hand's origin. */
    private Vector3f grip(ItemDisplayContext context) {
        PoseStack display = new PoseStack();
        properties.transforms().getTransform(context).apply(context.leftHand(), display.last());
        display.mulPose(transformation);
        return display.last().pose().invert(new Matrix4f()).transformPosition(new Vector3f());
    }

    private void layer(ItemStackRenderState output, ItemStack stack, ItemDisplayContext context, Piece piece, PoseStack pose) {
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        if (stack.hasFoil()) {
            layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
            output.setAnimated();
            output.appendModelIdentityElement(ItemStackRenderState.FoilType.STANDARD);
        }
        layer.setExtents(piece.extents);
        layer.setLocalTransform(pose.last().pose());
        properties.applyToLayer(layer, context);
        layer.prepareQuadList().addAll(piece.quads.getAll());
        if (piece.animated) {
            output.setAnimated();
        }
    }

    /** The round going in (or seated), drawn as the ammo item. */
    private void round(ItemStackRenderState output, ItemStack stack, GunStats stats, GunAnim.Reload reload, ItemModelResolver resolver,
            ItemDisplayContext context, @Nullable ClientLevel level, @Nullable ItemOwner owner, PoseStack pose) {
        if (!reload.active()) {
            reload = new GunAnim.Reload(-1.0F, 0.0F, GunItem.loaded(stack), false);
        }
        if (!GunAnim.showsRound(id, stats, reload)) {
            return;
        }
        ItemStack ammo = new ItemStack(stack.getOrDefault(ModArsenal.AMMO_TYPE.get(), stats.ammo().get()));
        ItemStackRenderState round = new ItemStackRenderState();
        resolver.updateForTopItem(round, ammo, ItemDisplayContext.FIXED, level, owner, 0);
        pose.pushPose();
        if (GunAnim.round(pose, id, stats, reload, !solid(round))) {
            ItemStackRenderState.LayerRenderState layer = output.newLayer();
            properties.applyToLayer(layer, context);
            layer.setLocalTransform(pose.last().pose());
            layer.setupSpecialModel(RoundRenderer.INSTANCE, round);
        }
        pose.popPose();
    }

    /** True for a 3D item model, false for a flat sprite (which is lit from the front in the GUI). */
    static boolean solid(ItemStackRenderState item) {
        return item.usesBlockLight();
    }

    /**
     * A GUI item is cropped to its slot unless its box is over 16 pixels wide or high ("oversized_in_gui"). Some guns
     * are smaller than that but sit off centre and stick out of the slot: these get a bigger box, so nothing is cut off.
     */
    private boolean spillsFromSlot() {
        PoseStack.Pose pose = new PoseStack.Pose();
        ItemTransform gui = properties.transforms().getTransform(ItemDisplayContext.GUI);
        gui.apply(false, pose);
        Matrix4f m = pose.pose().mul(transformation, new Matrix4f());
        Vector3f p = new Vector3f();
        boolean out = false;
        for (Vector3fc v : body.extents.get()) {
            m.transformPosition(v, p);
            out |= Math.abs(p.x) > 0.5F || Math.abs(p.y) > 0.5F;
        }
        for (Piece piece : parts.values()) {
            for (Vector3fc v : piece.extents.get()) {
                m.transformPosition(v, p);
                out |= Math.abs(p.x) > 0.5F || Math.abs(p.y) > 0.5F;
            }
        }
        return out;
    }

    /** Draws another item's render state inside this one. */
    private static final class RoundRenderer implements SpecialModelRenderer<ItemStackRenderState> {
        static final RoundRenderer INSTANCE = new RoundRenderer();

        @Override
        public void submit(@Nullable ItemStackRenderState round, PoseStack pose, SubmitNodeCollector collector, int light, int overlay,
                boolean foil, int outline) {
            if (round != null) {
                round.submit(pose, collector, light, overlay, outline);
            }
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {}

        @Override
        public @Nullable ItemStackRenderState extractArgument(ItemStack stack) {
            return null;
        }
    }

    record Unbaked(Identifier gun) implements ItemModel.Unbaked {
        static final MapCodec<Unbaked> CODEC = Identifier.CODEC.fieldOf("gun").xmap(Unbaked::new, Unbaked::gun)
                .validate(u -> GunParts.get(u.gun.getPath()) != null ? DataResult.success(u)
                        : DataResult.error(() -> "No split parts for gun " + u.gun + " (GunPartTable)"));

        private Identifier base() {
            return gun.withPrefix("item/");
        }

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            GunParts.Entry entry = GunParts.get(gun.getPath());
            resolver.markDependency(base());
            resolver.markDependency(entry.body());
            entry.parts().values().forEach(p -> resolver.markDependency(p.model()));
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            GunParts.Entry entry = GunParts.get(gun.getPath());
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel base = baker.getModel(base());
            Map<String, Piece> parts = new HashMap<>();
            entry.parts().forEach((role, p) -> parts.put(role, Piece.bake(baker, p.model())));
            return new GunItemModel(gun.getPath(), entry, Piece.bake(baker, entry.body()), parts,
                    ModelRenderProperties.fromResolvedModel(baker, base, base.getTopTextureSlots()), transformation);
        }
    }

    @EventBusSubscriber(modid = CreativeArsenal.MODID, value = Dist.CLIENT)
    static final class Register {
        @SubscribeEvent
        static void types(RegisterItemModelsEvent event) {
            event.register(CreativeArsenal.id("gun"), Unbaked.CODEC);
        }
    }
}
