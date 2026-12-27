package com.kragnoth.creativeengineering.client.engine;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.simibubi.create.AllPartialModels.Partial;

/**
 * Moving parts drawn outside the block model (as Create's AllPartialModels). Created early so they get baked. Renderers
 * draw the {@link Partial}; Flywheel visuals take the same model's {@link Partial#flywheel()}.
 */
public final class CEPartials {
    /** The flywheel model (built lying along X), spun by Create's rotating visual. */
    public static final Partial FLYWHEEL = Partial.of(CreativeEngineering.id("block/diesel_flywheel"));
    /** Crankshaft through the crankcase (built along X): shaft, crank webs and pin, end stubs. */
    public static final Partial CRANKSHAFT = Partial.of(CreativeEngineering.id("block/diesel_crankshaft"));
    /** Distilling Tank dressing (content/distilling/Plumbing part names -> models). */
    public static final java.util.Map<String, Partial> STILL = java.util.stream.Stream.of(
            "distilling_tank_collar", "distilling_tank_gauge", "distilling_tank_valve", "distilling_tank_outlet")
            .collect(java.util.stream.Collectors.toMap(n -> n, n -> Partial.of(CreativeEngineering.id("block/" + n))));
    public static final Partial CYLINDER_ROCKER = Partial.of(CreativeEngineering.id("block/diesel_cylinder_rocker"));

    /** Pumpjack linkage (docs/petroleum-spec.md): cranks (gearbox); on the Walking Beam Bearing the beam pieces, saddle,
     *  horsehead, equalizer, pitman and rod segments (16 px each, repeated) and the bridle. */
    public static final Partial PUMPJACK_CRANK = Partial.of(CreativeEngineering.id("block/pumpjack_crank"));
    public static final Partial PUMPJACK_BEAM = Partial.of(CreativeEngineering.id("block/pumpjack_beam"));
    public static final Partial PUMPJACK_HORSEHEAD = Partial.of(CreativeEngineering.id("block/pumpjack_horsehead"));
    public static final Partial PUMPJACK_EQUALIZER = Partial.of(CreativeEngineering.id("block/pumpjack_equalizer"));
    public static final Partial PUMPJACK_SADDLE = Partial.of(CreativeEngineering.id("block/pumpjack_saddle"));
    public static final Partial PUMPJACK_PITMAN = Partial.of(CreativeEngineering.id("block/pumpjack_pitman"));
    public static final Partial PUMPJACK_ROD = Partial.of(CreativeEngineering.id("block/pumpjack_rod"));
    public static final Partial PUMPJACK_BRIDLE = Partial.of(CreativeEngineering.id("block/pumpjack_bridle"));

    private CEPartials() {}

    public static void init() {
        // loading the class creates the partials
    }
}
