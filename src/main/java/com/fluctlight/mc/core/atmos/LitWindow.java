package com.fluctlight.mc.core.atmos;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;

import java.util.List;
import java.util.Set;

/**
 * One pane of glass with people behind it.
 *
 * @param alongX whether the pane runs from west to east, so that one looks through it to the north or the south
 * @param late   ticks after dusk, see {@link DuskHours#late}; {@link #SECRET} where nobody is supposed to live
 */
public record LitWindow(int x, int y, int z, boolean alongX, int late) {
    public static final int SECRET = -1;
    /** Who keeps a house open for others has a light before everybody else. */
    private static final int EARLY = DuskHours.SPAN / 12;

    /**
     * All panes of a village, moved to where it stands.
     *
     * @param open   names of the houses that are lit first
     * @param nobody name of the empty house
     */
    public static List<LitWindow> of(List<Fixture> fixtures, List<ArchAudit.House> houses, Set<String> open, String nobody, int dx, int dy, int dz) {
        return fixtures.stream().filter(f -> f.kind() == FixtureKind.PANE).map(f -> {
            int x = f.x() + dx;
            int y = f.y() + dy;
            int z = f.z() + dz;
            String house = houses.stream().filter(h -> h.box().grow(1).contains(f.x(), h.box().y0(), f.z())).map(ArchAudit.House::name).findFirst().orElse("");
            int late = DuskHours.late(x, y, z);
            return new LitWindow(x, y, z, f.facing() == ArchBlueprint.Side.NORTH || f.facing() == ArchBlueprint.Side.SOUTH,
                    house.equals(nobody) ? SECRET : open.contains(house) ? late % EARLY : late);
        }).toList();
    }

    /** How bright, 0 to 1. */
    public float glow(long dayTime) {
        return late == SECRET ? DuskHours.secret(dayTime) : DuskHours.glow(dayTime, late);
    }
}
