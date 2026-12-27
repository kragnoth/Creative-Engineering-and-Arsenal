package com.kragnoth.creativeengineering.client.petroleum;

import com.kragnoth.creativeengineering.client.engine.CEPartials;
import com.kragnoth.creativeengineering.content.petroleum.BeamBearingBlockEntity;
import com.kragnoth.creativeengineering.content.petroleum.PumpjackRig;
import com.simibubi.create.AllPartialModels.Partial;
import com.simibubi.create.foundation.render.AnimatedVisual;
import com.simibubi.create.foundation.render.PartsVisual;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.TransformedInstance;
import java.util.function.Consumer;
import net.minecraft.core.Direction;

/**
 * Walking Beam Bearing: the beam (one piece per block of rear arm + reach), saddle, horsehead (scaled with the reach),
 * equalizer, the two pitman arms down to the gearbox's crank pins and the polished rod into the well, posed from the rig
 * while the crank turns. Instances beyond what the rig needs are parked (zero transform).
 */
public class BeamBearingVisual extends PartsVisual<BeamBearingBlockEntity> implements AnimatedVisual {
    private final TransformedInstance saddle, horsehead, equalizer, bridle;
    private final TransformedInstance[] beam;
    private final TransformedInstance[][] pitman;
    private final TransformedInstance[] rod;
    private PumpjackRig posed;

    public BeamBearingVisual(VisualizationContext ctx, BeamBearingBlockEntity be, float pt) {
        super(ctx, be, pt);
        saddle = part(CEPartials.PUMPJACK_SADDLE);
        horsehead = part(CEPartials.PUMPJACK_HORSEHEAD);
        equalizer = part(CEPartials.PUMPJACK_EQUALIZER);
        bridle = part(CEPartials.PUMPJACK_BRIDLE);
        beam = parts(CEPartials.PUMPJACK_BEAM, PumpjackRig.MAX_A + PumpjackRig.MAX_B);
        pitman = new TransformedInstance[][]{parts(CEPartials.PUMPJACK_PITMAN, PumpjackPoser.MAX_SEGMENTS),
                parts(CEPartials.PUMPJACK_PITMAN, PumpjackPoser.MAX_SEGMENTS)};
        rod = parts(CEPartials.PUMPJACK_ROD, PumpjackPoser.MAX_SEGMENTS);
        animate(pt);
    }

    private TransformedInstance[] parts(Partial model, int count) {
        TransformedInstance[] out = new TransformedInstance[count];
        for (int i = 0; i < count; i++) {
            out[i] = part(model);
        }
        return out;
    }

    @Override
    public void animate(float pt) {
        PumpjackRig rig = blockEntity.rig();
        float theta = blockEntity.crankAngle(rig, pt);
        Direction f = blockEntity.facing();
        boolean sameRig = rig.equals(posed);
        if (!changed(theta, f.ordinal()) && sameRig) {
            return;   // stopped
        }
        posed = rig;
        PumpjackRig.Pose p = rig.pose(theta);
        float s = rig.headScale();
        PumpjackPoser.onBeam(place(saddle), f, p, 0, 0, 1).setChanged();
        int pieces = rig.a() + rig.b();
        for (int i = 0; i < pieces; i++) {
            PumpjackPoser.beamPiece(place(beam[i]), f, p, -16 * rig.a() + 16 * i, rig.beamScale()).setChanged();
        }
        park(beam, pieces);
        PumpjackPoser.onBeam(place(horsehead), f, p, -6 * s, 16 * rig.b(), s).setChanged();
        PumpjackPoser.onBeam(place(equalizer), f, p, 0, -16 * rig.a(), 1).setChanged();
        for (int side = 0; side < 2; side++) {
            int n = rig.gearbox() == null ? 0 : PumpjackPoser.segments(p.pinY(), p.pinZ(), p.rearY(), p.rearZ());
            for (int i = 0; i < n; i++) {
                PumpjackPoser.segment(place(pitman[side][i]), f, PumpjackPoser.PITMAN_X[side], p.pinY(), p.pinZ(), p.rearY(), p.rearZ(), i, n).setChanged();
            }
            park(pitman[side], n);
        }
        float z = 8 + 16 * rig.b(), top = PumpjackPoser.rodTop(p);
        int n = rig.well() == null ? 0 : PumpjackPoser.segments(p.rodBottom(), z, top, z);
        for (int i = 0; i < n; i++) {
            PumpjackPoser.segment(place(rod[i]), f, 8, p.rodBottom(), z, top, z, i, n).setChanged();
        }
        park(rod, n);
        if (rig.well() != null) {
            PumpjackPoser.face(place(bridle), f).translate(0, top * PumpjackPoser.P, z * PumpjackPoser.P).setChanged();
        } else {
            bridle.setZeroTransform().setChanged();
        }
    }

    private static void park(TransformedInstance[] parts, int from) {
        for (int i = from; i < parts.length; i++) {
            parts[i].setZeroTransform().setChanged();
        }
    }

    /** Beam ends, cranks and rod reach far past the block (PumpjackRig's limits). */
    @Override
    protected float reach() {
        return 12;
    }

    @Override
    public void collectCrumblingInstances(Consumer<Instance> consumer) {
        consumer.accept(saddle);
    }
}
