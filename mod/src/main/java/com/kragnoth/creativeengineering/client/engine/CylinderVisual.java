package com.kragnoth.creativeengineering.client.engine;

import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_X;
import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_Y;
import static com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity.PIVOT_Z;

import com.kragnoth.creativeengineering.content.engine.DieselCylinderBlockEntity;
import com.simibubi.create.foundation.render.AnimatedVisual;
import com.simibubi.create.foundation.render.PartsVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;

/** Instanced rocker arm (GPU, near-free at scale), the way Create animates its steam engine linkage. */
public class CylinderVisual extends PartsVisual<DieselCylinderBlockEntity> implements AnimatedVisual {
    private final TransformedInstance rocker;

    public CylinderVisual(VisualizationContext ctx, DieselCylinderBlockEntity be, float partialTick) {
        super(ctx, be, partialTick);
        rocker = part(CEPartials.CYLINDER_ROCKER);
        animate(partialTick);
    }

    @Override
    public void animate(float pt) {
        float a = blockEntity.rockerAngle(pt);
        if (!changed(a)) {
            return;   // stopped or frozen: no per-frame work
        }
        place(rocker)
                .center()
                .rotateYDegrees(DieselCylinderBlockEntity.yRot(blockState))
                .rotateXDegrees(45)
                .uncenter()
                .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
                .rotateZDegrees(a)
                .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
                .setChanged();
    }

    /** The head leans well out of the block. */
    @Override
    protected float reach() {
        return 2;
    }
}
