package com.kragnoth.creativeengineering.client.storage;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.simibubi.create.AllPartialModels.Partial;
import com.simibubi.create.content.fluids.FluidTransportBehaviour.AttachmentTypes.ComponentPartials;
import com.simibubi.create.content.fluids.PipeAttachmentModel;
import com.simibubi.create.content.fluids.PipeModelData;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/** Create's pipe model (arms, rims, drains, brackets and junction casings in the chunk mesh) with steel parts. */
public class SteelPipeModel extends PipeAttachmentModel {
    private static final Map<ComponentPartials, Map<Direction, Partial>> PARTS = new EnumMap<>(ComponentPartials.class);
    private static final Partial CASING = Partial.of(CreativeEngineering.id("block/steel_pipe/casing"));

    static {
        for (ComponentPartials kind : ComponentPartials.values()) {
            Map<Direction, Partial> m = new EnumMap<>(Direction.class);
            for (Direction d : Direction.values()) {
                m.put(d, Partial.of(CreativeEngineering.id("block/steel_pipe/" + kind.name().toLowerCase(Locale.ROOT) + "/" + d.getSerializedName())));
            }
            PARTS.put(kind, m);
        }
    }

    public SteelPipeModel(BlockStateModel original) {
        super(original, true);
    }

    public static void init() {
        // loading the class creates the partials
    }

    @Override
    protected void addParts(PipeModelData data, RandomSource random, List<BlockStateModelPart> parts) {
        for (Direction side : Direction.values()) {
            for (ComponentPartials kind : data.attachments().get(side.get3DDataValue()).partials) {
                add(PARTS.get(kind).get(side), parts);
            }
        }
        addBracket(data, random, parts);
        if (data.encased()) {
            add(CASING, parts);
        }
    }

    private static void add(Partial partial, List<BlockStateModelPart> parts) {
        BlockStateModelPart part = partial.get();
        if (part != null) {
            parts.add(part);
        }
    }
}
