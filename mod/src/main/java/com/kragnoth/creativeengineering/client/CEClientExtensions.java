package com.kragnoth.creativeengineering.client;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.registry.ModFluids;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.CustomFluidRenderer;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.client.fluid.FluidTintSources;

/** Still / flowing textures and tint of our fluids (1.21.1: IClientFluidTypeExtensions; a FluidModel per fluid now). */
@EventBusSubscriber(modid = CreativeEngineering.MODID, value = Dist.CLIENT)
public final class CEClientExtensions {
    /**
     * Placed in the world our fluids are opaque, as in 1.21.1 (no render layer was set, so solid). The layer is picked
     * from the texture now, which would make everything on water's textures see-through, crude oil too. In tanks and
     * pipes the tint's alpha still counts.
     */
    private static final CustomFluidRenderer OPAQUE = (renderer, fluid, level, pos, output, state) -> {
        renderer.tesselate(level, pos, layer -> output.getBuilder(ChunkSectionLayer.SOLID), state, fluid);
        return true;
    };

    private CEClientExtensions() {}

    /** Drawn by tools/stylekit/new_art_rest.py, no tint. */
    private static FluidModel.Unbaked ownTextures(String name) {
        return new FluidModel.Unbaked(new Material(CreativeEngineering.id("block/" + name + "_still")),
                new Material(CreativeEngineering.id("block/" + name + "_flow")), null, (FluidTintSource) null, OPAQUE);
    }

    @SubscribeEvent
    static void registerFluidModels(RegisterFluidModelsEvent event) {
        event.register(ownTextures("creosote"), ModFluids.CREOSOTE, ModFluids.FLOWING_CREOSOTE);
        // water's texture tinted this dark has no surface left to see
        event.register(ownTextures("crude_oil"), ModFluids.CRUDE_OIL.source, ModFluids.CRUDE_OIL.flowing);
        Material waterStill = new Material(Identifier.withDefaultNamespace("block/water_still"));
        Material waterFlow = new Material(Identifier.withDefaultNamespace("block/water_flow"));
        for (ModFluids.Tinted f : ModFluids.ALL) {
            if (f == ModFluids.CRUDE_OIL) {
                continue;
            }
            event.register(new FluidModel.Unbaked(waterStill, waterFlow, null, FluidTintSources.constant(f.tint), OPAQUE),
                    f.source, f.flowing);
        }
    }
}
