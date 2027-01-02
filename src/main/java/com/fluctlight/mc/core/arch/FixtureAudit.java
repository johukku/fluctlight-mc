package com.fluctlight.mc.core.arch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Walks through the furnished building: nothing may hang in the air, stick in a wall, stand in a door or on a way, or
 * cost more to draw than a chunk can pay.
 */
public final class FixtureAudit {
    public static final int MOST_QUADS = 2500;
    public static final int MOST_BEDS = 8;
    private static final int DOOR_HEAD = 2;

    /**
     * @param floating  hang in the air
     * @param buried    stand where there is stone, or where something else stands already
     * @param intruding stand in a doorway or on a way through the building
     * @param quads     most faces in any one chunk
     */
    public record Report(String name, int count, List<Fixture> floating, List<Fixture> buried, List<Fixture> intruding, int quads, int beds, int bells) {
        public boolean passes() {
            return floating.isEmpty() && buried.isEmpty() && intruding.isEmpty() && quads <= MOST_QUADS;
        }

        @Override
        public String toString() {
            return "%s: %d fixtures, %s%n  floating %s%n  buried %s%n  intruding %s%n  quads in the worst chunk %d, beds %d, bells %d".formatted(name, count,
                    passes() ? "passes" : "FAILS", few(floating), few(buried), few(intruding), quads, beds, bells);
        }

        private static String few(List<Fixture> those) {
            return those.size() + (those.isEmpty() ? "" : " " + those.subList(0, Math.min(8, those.size())));
        }
    }

    private FixtureAudit() {
    }

    public static Report audit(ArchBlueprint plan, ArchGrid grid) {
        Map<Long, Fixture> taken = new HashMap<>();
        List<Fixture> buried = new ArrayList<>();
        for (Fixture f : plan.fixtures()) {
            for (int[] at : places(f)) {
                boolean free = Cell.isVoid(grid.cell(at[0], at[1], at[2])) && (at[1] >= plan.site().surface(at[0], at[2]) || grid.isDugOut(at[0], at[1], at[2]));
                if (taken.putIfAbsent(key(at[0], at[1], at[2]), f) != null || !free) {
                    buried.add(f);
                }
            }
        }
        List<Fixture> floating = new ArrayList<>();
        List<Fixture> intruding = new ArrayList<>();
        Map<Long, Integer> quads = new HashMap<>();
        int beds = 0;
        int bells = 0;
        for (Fixture f : plan.fixtures()) {
            if (!isHeld(plan, grid, taken, f)) {
                floating.add(f);
            }
            if (f.kind().inTheWay() && places(f).stream().anyMatch(at -> isOnAWay(plan, at))) {
                intruding.add(f);
            }
            quads.merge(key(f.x() >> 4, 0, f.z() >> 4), f.kind().quads(), Integer::sum);
            beds += f.kind() == FixtureKind.BED ? 1 : 0;
            bells += f.kind() == FixtureKind.BELL ? 1 : 0;
        }
        return new Report(plan.name(), plan.fixtures().size(), floating, buried, intruding, quads.values().stream().mapToInt(i -> i).max().orElse(0), beds, bells);
    }

    /** Every block the thing takes. */
    public static List<int[]> places(Fixture f) {
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{f.x(), f.y(), f.z()});
        if (f.kind().isLong()) {
            out.add(new int[]{f.x() + f.dx(), f.y(), f.z() + f.dz()});
        }
        if (f.kind().isTall()) {
            out.add(new int[]{f.x(), f.y() + 1, f.z()});
        }
        if (f.kind() == FixtureKind.BUNK) {
            out.add(new int[]{f.x(), f.y() + 1, f.z()});
            out.add(new int[]{f.x() + f.dx(), f.y() + 1, f.z() + f.dz()});
        }
        return out;
    }

    private static boolean isHeld(ArchBlueprint plan, ArchGrid grid, Map<Long, Fixture> taken, Fixture f) {
        return switch (f.kind().on()) {
            case FLOOR -> holds(plan, grid, taken, f, 0, -1, 0);
            case WALL -> holds(plan, grid, taken, f, -f.dx(), 0, -f.dz());
            case CEILING -> holds(plan, grid, taken, f, 0, 1, 0);
            case ANY -> places(f).stream().anyMatch(at -> {
                for (int[] d : new int[][]{{0, -1, 0}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    Fixture other = taken.get(key(at[0] + d[0], at[1] + d[1], at[2] + d[2]));
                    if (isStone(plan, grid, at[0] + d[0], at[1] + d[1], at[2] + d[2]) || other != null && other != f) {
                        return true;
                    }
                }
                return false;
            });
        };
    }

    private static boolean holds(ArchBlueprint plan, ArchGrid grid, Map<Long, Fixture> taken, Fixture f, int dx, int dy, int dz) {
        int x = f.x() + dx;
        int y = f.y() + dy;
        int z = f.z() + dz;
        return isStone(plan, grid, x, y, z) || taken.containsKey(key(x, y, z));
    }

    private static boolean isStone(ArchBlueprint plan, ArchGrid grid, int x, int y, int z) {
        int cell = grid.cell(x, y, z);
        return Cell.isMass(cell) || cell == Cell.NONE && y < plan.site().surface(x, z);
    }

    private static boolean isOnAWay(ArchBlueprint plan, int[] at) {
        for (ArchBlueprint.Door d : plan.vows().doors()) {
            if (at[0] >= Math.min(d.x0(), d.x1()) && at[0] <= Math.max(d.x0(), d.x1()) && at[2] >= Math.min(d.z0(), d.z1()) && at[2] <= Math.max(d.z0(), d.z1())
                    && at[1] >= Math.min(d.y0(), d.y1()) && at[1] < Math.max(d.y0(), d.y1()) + DOOR_HEAD) {
                return true;
            }
        }
        for (ArchBlueprint.Lane l : plan.vows().lanes()) {
            if (at[0] >= l.x0() && at[0] < l.x1() && at[2] >= l.z0() && at[2] < l.z1() && at[1] >= l.y() && at[1] < l.y() + l.height()) {
                return true;
            }
        }
        for (RouteGraph.Edge e : plan.routes().edges()) {
            if (e.from() < e.to() && isNear(plan.routes().node(e.from()), plan.routes().node(e.to()), at)) {
                return true;
            }
        }
        return false;
    }

    /** On the line between two places on the same floor, or right beside it. */
    private static boolean isNear(RouteGraph.Node a, RouteGraph.Node b, int[] at) {
        if (a.y() != b.y() || at[1] < a.y() || at[1] >= a.y() + DOOR_HEAD) {
            return false;
        }
        double dx = b.x() - a.x();
        double dz = b.z() - a.z();
        double t = ((at[0] - a.x()) * dx + (at[2] - a.z()) * dz) / Math.max(1.0e-9, dx * dx + dz * dz);
        t = Math.max(0.0, Math.min(1.0, t));
        return Math.max(Math.abs(a.x() + t * dx - at[0]), Math.abs(a.z() + t * dz - at[2])) < 1.0;
    }

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y + 1024 & 0xFFFL;
    }
}
