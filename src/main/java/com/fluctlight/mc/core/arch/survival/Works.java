package com.fluctlight.mc.core.arch.survival;

import com.fluctlight.mc.core.arch.ArchAudit;
import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureAudit;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.SurvivalAudit;
import com.fluctlight.mc.core.arch.SurvivalAudit.Room;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A finished drawing together with what an auditor of a place to live in has to know: which houses there are, which
 * rooms one can enter, and on which ground all of that is counted.
 *
 * @param lot   the ground that belongs to it, as far as people walk
 * @param built share of the lot that has to lie under a roof, or 0 where nobody asks
 */
public record Works(ArchBlueprint plan, Box lot, double built, List<ArchAudit.House> houses, List<Room> rooms) {
    /** What is put up by the yard, without a look at what the neighbours have built there. */
    private static final Set<FixtureKind> TRIMMINGS = EnumSet.of(FixtureKind.FLOWER_BOX, FixtureKind.TRAPDOOR_OPEN, FixtureKind.LEAVES);

    /** Collects while somebody draws. */
    static final class Ledger {
        final List<ArchAudit.House> houses = new ArrayList<>();
        final List<Room> rooms = new ArrayList<>();
    }

    /** The drawing as it is handed over: shutters and flower boxes that ended up in somebody's wall are taken down again. */
    static Works of(ArchBlueprint plan, Box lot, double built, Ledger ledger) {
        ArchGrid grid = ArchGrid.build(plan);
        Set<Long> taken = new HashSet<>();
        for (Fixture f : plan.fixtures()) {
            if (!TRIMMINGS.contains(f.kind())) {
                FixtureAudit.places(f).forEach(at -> taken.add(key(at[0], at[1], at[2])));
            }
        }
        List<Fixture> kept = new ArrayList<>();
        for (Fixture f : plan.fixtures()) {
            boolean free = Cell.isVoid(grid.cell(f.x(), f.y(), f.z())) && (f.y() >= plan.site().surface(f.x(), f.z()) || grid.isDugOut(f.x(), f.y(), f.z()));
            boolean held = f.kind() != FixtureKind.TRAPDOOR_OPEN || Cell.isMass(grid.cell(f.x() - f.dx(), f.y(), f.z() - f.dz()));
            if (!TRIMMINGS.contains(f.kind()) || free && held && taken.add(key(f.x(), f.y(), f.z()))) {
                kept.add(f);
            }
        }
        ArchBlueprint swept = new ArchBlueprint(plan.name(), plan.style(), plan.bounds(), plan.site(), plan.parts(), plan.routes(), plan.vows(), List.copyOf(kept));
        return new Works(swept, lot, built, List.copyOf(ledger.houses), List.copyOf(ledger.rooms));
    }

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y + 1024 & 0xFFFL;
    }

    /** Every gate there is for a place people live in. */
    public ArchAudit.Report audit(ArchGrid grid) {
        return SurvivalAudit.audit(plan, grid, houses, rooms, lot, built);
    }

    /** Feet beside every real bed: so many people can live there. */
    public List<int[]> beds() {
        List<int[]> out = new ArrayList<>();
        for (Fixture f : plan.fixtures()) {
            if (f.kind() == FixtureKind.BED) {
                out.add(new int[]{f.x(), f.y(), f.z()});
            }
        }
        return out;
    }

    /** The one bell, or null where nobody meets. */
    public int[] bell() {
        return plan.fixtures().stream().filter(f -> f.kind() == FixtureKind.BELL).map(f -> new int[]{f.x(), f.y(), f.z()}).findFirst().orElse(null);
    }
}
