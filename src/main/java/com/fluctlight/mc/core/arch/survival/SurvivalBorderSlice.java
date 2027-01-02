package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.RouteGraph;
import com.fluctlight.mc.core.arch.RouteGraph.Layer;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.village.VillageCloth;

/**
 * Everything one crosses on the way from one nation to the other, close enough together for an evening's walk: the town,
 * the white gate behind it, the bridge, and the black gate. The road runs straight through all of it along z = 0.
 *
 * (0, 0, 0) is the middle of the bridge, on the height of the road. West is negative.
 */
public final class SurvivalBorderSlice {
    public static final String NAME = "SurvivalBorderSlice";
    /** Where the middle of each gate's foremost wall stands. */
    static final int WHITE = -22;
    static final int BLACK = 23;
    /** The north-western corner of the town. */
    public static final int TOWN_X = -92;
    public static final int TOWN_Z = -DenseTownBlock.STREET;
    public static final int WEST_END = TOWN_X;
    public static final int EAST_END = BLACK + 22;
    public static final Box BOUNDS = new Box(WEST_END, -16, -32, EAST_END + 1, 42, 32);

    private SurvivalBorderSlice() {
    }

    public static Works draw() {
        return draw(DenseTownBlock.CLOTH);
    }

    public static Works draw(VillageCloth cloth) {
        Works.Ledger ledger = new Works.Ledger();
        Draft d = new Draft(ArchStyle.FRONTIER);
        Craft c = new Craft(d, cloth, ledger);
        DenseTownBlock.raise(c.under("town").move(TOWN_X, 0, TOWN_Z));
        TwoTierStoneBridge.raise(c.under("bridge"));
        CompactWhiteGatehouse.raise(c.under("white gate").at(WHITE, 0, 0, Side.EAST));
        CompactBlackGatehouse.raise(c.under("black gate").at(BLACK, 0, 0, Side.WEST));
        c.way(Layer.ROAD, 4, 6, true, "town/east end", "white gate/town side");
        c.way(Layer.ROAD, 7, 6, true, "white gate/field", "bridge/west head");
        c.way(Layer.ROAD, 7, 6, true, "bridge/east head", "black gate/field");
        d.entry(WEST_END, 0, 0).entry(EAST_END, 0, 0);
        ArchBlueprint plan = d.finish(NAME, BOUNDS, Site.flat(0), Side.SOUTH, new int[]{WEST_END, EAST_END, 0, 26}, new ArchBlueprint.Approach(WEST_END - 40.5, 1.62, 0.5, 0.0, 0.5));
        return Works.of(plan, BOUNDS, 0.0, ledger);
    }

    /** Who gets where, for whoever wants to send somebody through. */
    public static RouteGraph routes() {
        return draw().plan().routes();
    }
}
