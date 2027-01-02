package com.fluctlight.mc.core.atmos;

import com.fluctlight.mc.core.arch.Frame;
import com.fluctlight.mc.core.frontier.FrontierGround;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.fluctlight.mc.core.village.SpoolVillage;

import java.util.List;
import java.util.Set;

/** Where in the gorge something smokes, rings or strikes. The one place where the atmosphere knows coordinates. */
public final class Landmarks {
    /** Mouth of a chimney: the middle of it, and the height at which the smoke comes out. */
    public record Chimney(double x, double y, double z, boolean burning) {
    }

    private static final double PLAIN = FrontierGround.PLAIN;
    /** From the drawings of the two gates, whose fronts look south on paper, into the land. */
    private static final Frame WHITE = Frame.HERE.move(-FrontierPlan.GATE_FRONT - 40, FrontierGround.PLAIN, 0).turn(3);
    private static final Frame BLACK = Frame.HERE.move(FrontierPlan.GATE_FRONT + 92, FrontierGround.PLAIN, 0).turn(1);

    /** Water of the river, and the last height at which its mist is seen. */
    public static final double RIVER = 63.0;
    public static final double MIST = 110.0;

    /** In the belfry of the white gate. */
    public static final double[] WHITE_BELL = at(WHITE, -46, 106, 14);
    /** In the core of the furnace, behind the three slits. */
    public static final double[] GREAT_HAMMER = at(BLACK, 0, 80, -8);
    /** Mouth of the black gate. */
    public static final double[] FURNACE_MOUTH = at(BLACK, 0, 2, 92);
    /** Walk of the white wall, along which somebody rides now and then. */
    public static final double[] WHITE_WALK = at(WHITE, 0, 37, 0);

    /** Square of the village with its bell, and the smithy. */
    public static final double[] VILLAGE = inVillage(0, 0);
    public static final double[] SMITHY = inVillage(24, -12);
    public static final double VILLAGE_REACH = 72.0;
    private static final Set<String> OPEN_HOUSES = Set.of("inn", "smithy", "hall");
    private static final String NOBODY = "empty house";

    /** Four on the black gate. One is cold: somebody has to sweep it. */
    public static final Chimney[] CHIMNEYS = {chimney(-29, 161, false), chimney(-10, 168, true), chimney(10, 168, true), chimney(29, 168, true)};

    private Landmarks() {
    }

    /** Every pane in the village. Takes a moment: ask once, and not on the thread that draws. */
    public static List<LitWindow> windows() {
        return LitWindow.of(SpoolVillage.draw().fixtures(), SpoolVillage.houses(), OPEN_HOUSES, NOBODY, FrontierPlan.VILLAGE_X, FrontierGround.PLAIN, FrontierPlan.VILLAGE_Z);
    }

    private static double[] at(Frame f, int x, int y, int z) {
        return new double[]{f.worldX(x, z) + 0.5, f.worldY(y), f.worldZ(x, z) + 0.5};
    }

    private static Chimney chimney(int x, int top, boolean burning) {
        // The middle of a chimney is a corner of four blocks, and smoke comes from a little below the rim
        double[] m = at(BLACK, x, top - 2, -20);
        return new Chimney(m[0], m[1], m[2], burning);
    }

    private static double[] inVillage(int x, int z) {
        return new double[]{FrontierPlan.VILLAGE_X + x + 0.5, PLAIN + 1.0, FrontierPlan.VILLAGE_Z + z + 0.5};
    }
}
