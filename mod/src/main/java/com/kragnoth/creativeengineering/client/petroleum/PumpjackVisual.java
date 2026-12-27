package com.kragnoth.creativeengineering.client.petroleum;

import com.kragnoth.creativeengineering.client.engine.CEPartials;
import com.kragnoth.creativeengineering.content.petroleum.PumpjackBlockEntity;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.RotatingVisual;
import com.simibubi.create.foundation.render.AnimatedVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import dev.engine_room.flywheel.lib.model.Models;
import net.minecraft.core.Direction;

/** Crank Gearbox: Create's shaft through it and the counterweighted cranks, turning at a quarter of the shaft. */
public class PumpjackVisual extends RotatingVisual<PumpjackBlockEntity> implements AnimatedVisual {
    private final TransformedInstance crank;

    public PumpjackVisual(VisualizationContext ctx, PumpjackBlockEntity be, float pt) {
        super(ctx, be, pt, Direction.UP, Direction.get(Direction.AxisDirection.POSITIVE, KineticBlockEntityRenderer.getRotationAxisOf(be)),
                Models.partial(AllPartialModels.SHAFT.flywheel()));
        crank = part(CEPartials.PUMPJACK_CRANK);
        animate(pt);
    }

    @Override
    public void animate(float pt) {
        float a = blockEntity.crankAngle(pt);
        var rig = blockEntity.rig();
        float throwPx = rig == null ? 4 : rig.crankR();
        if (!changed(a, throwPx)) {
            return;   // stopped
        }
        PumpjackPoser.crank(place(crank), blockEntity.facing(), a, throwPx).setChanged();
    }

    /** The cranks and their counterweights swing past the block. */
    @Override
    protected float reach() {
        return 3;
    }
}
