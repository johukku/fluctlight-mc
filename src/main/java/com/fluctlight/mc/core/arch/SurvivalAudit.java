package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchAudit.Gate;
import com.fluctlight.mc.core.arch.ArchAudit.House;
import com.fluctlight.mc.core.arch.ArchAudit.Report;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Whether a place is worth coming back to every day. {@link ArchAudit} asks whether a building stands; this one asks how
 * much of the ground is built over, whether anybody has thought about the rest of it, whether every room is furnished
 * and lit, and whether one still gets everywhere once the furniture is in. It walks through the finished blocks and the
 * fixtures, and takes nobody's word for it.
 */
public final class SurvivalAudit {
    /** Share of a town under roofs. */
    public static final double LEAST_BUILT = 0.50;
    /** The widest square of floor, indoors or out, on which there is nothing at all. */
    public static final int MOST_EMPTY = 10;
    /** So far somebody walks along a wall before something changes. */
    public static final int MOST_BLANK_RUN = 8;
    /** Square blocks of floor for each thing that stands in a room. */
    public static final int FLOOR_PER_FIXTURE = 12;
    /** What no monster comes out of is 1; somebody who lives there wants to see the table as well. */
    public static final int LEAST_LIGHT = 1;
    public static final int LEAST_LIGHT_IN_ROOMS = 4;
    private static final int GROUND_ZONE = 12;
    /** A wall is looked at in bands as tall as somebody is. */
    private static final int BAND = 3;
    private static final int SIGHT_MARGIN = 2;

    /** Free space somebody can enter, above its floor. */
    public record Room(String name, Box box) {
    }

    private final ArchBlueprint plan;
    private final ArchGrid grid;
    private final Box box;
    private final int wide;
    private final int deep;
    private final int tall;
    private final Map<Long, Fixture> fixtures = new HashMap<>();
    private final List<Gate> gates = new ArrayList<>();
    private byte[] light;
    private BitSet reached;

    private SurvivalAudit(ArchBlueprint plan, ArchGrid grid) {
        this.plan = plan;
        this.grid = grid;
        box = grid.bounds().grow(SIGHT_MARGIN);
        wide = box.width();
        deep = box.depth();
        tall = box.height() + 3;
        for (Fixture f : plan.fixtures()) {
            FixtureAudit.places(f).forEach(at -> fixtures.put(key(at[0], at[1], at[2]), f));
        }
    }

    /**
     * Every gate there is for a place people live in.
     *
     * @param lot   the ground that counts
     * @param built least share of it that has to lie under a roof; 0 for what is no town
     */
    public static Report audit(ArchBlueprint plan, ArchGrid grid, List<House> houses, List<Room> rooms, Box lot, double built) {
        List<Gate> all = new ArrayList<>(ArchAudit.auditHouses(plan, grid, houses, built > 0.0 ? ArchAudit.MOST_BLANK_HOUSE : ArchAudit.MOST_BLANK).gates());
        SurvivalAudit a = new SurvivalAudit(plan, grid);
        if (built > 0.0) {
            a.built(houses, lot, built);
        }
        a.kindle();
        a.wander();
        a.empty(lot);
        a.runs();
        a.rooms(rooms);
        a.ways();
        FixtureAudit.Report inside = FixtureAudit.audit(plan, grid);
        a.most("floating fixtures", inside.floating().size(), 0, few(inside.floating()));
        a.adrift();
        a.most("buried fixtures", inside.buried().size(), 0, few(inside.buried()));
        a.most("fixtures in the way", inside.intruding().size(), 0, few(inside.intruding()));
        a.most("fixture quads", inside.quads(), FixtureAudit.MOST_QUADS, inside.count() + " fixtures");
        all.addAll(a.gates);
        return new Report(plan.name(), List.copyOf(all));
    }

    private static String few(List<Fixture> those) {
        return those.isEmpty() ? "" : those.subList(0, Math.min(6, those.size())).toString();
    }

    private void most(String name, double value, double limit, String note) {
        gates.add(new Gate(name, value, limit, true, note));
    }

    private void least(String name, double value, double limit, String note) {
        gates.add(new Gate(name, value, limit, false, note));
    }

    // ---- What is there --------------------------------------------------------------------------------

    private static long key(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y + 1024 & 0xFFFL;
    }

    private int index(int x, int y, int z) {
        return ((x - box.x0()) * deep + z - box.z0()) * tall + y - box.y0();
    }

    private boolean isInside(int x, int y, int z) {
        return x >= box.x0() && x < box.x1() && z >= box.z0() && z < box.z1() && y >= box.y0() && y < box.y0() + tall;
    }

    private Voxels.Body body(int x, int y, int z) {
        Voxels.Body b = grid.body(x, y, z);
        return b != Voxels.Body.AIR ? b : y < plan.site().surface(x, z) && !grid.isDugOut(x, y, z) ? Voxels.Body.FULL : b;
    }

    /** Neither stone nor furniture is in the way. */
    private boolean isFree(int x, int y, int z) {
        Fixture f = fixtures.get(key(x, y, z));
        return body(x, y, z) == Voxels.Body.AIR && (f == null || !f.kind().inTheWay());
    }

    private boolean isFloor(int x, int y, int z) {
        Voxels.Body b = body(x, y, z);
        return b == Voxels.Body.FULL || b == Voxels.Body.STEP;
    }

    private boolean stands(int x, int y, int z) {
        return isFloor(x, y - 1, z) && isFree(x, y, z) && isFree(x, y + 1, z);
    }

    // ---- How much of the ground is built over ---------------------------------------------------------

    /** A column counts if it belongs to a house and really has a roof over it, whatever the drawing says. */
    private void built(List<House> houses, Box lot, double share) {
        int roofed = 0;
        for (int x = lot.x0(); x < lot.x1(); x++) {
            for (int z = lot.z0(); z < lot.z1(); z++) {
                for (House h : houses) {
                    Box b = h.box();
                    if (x >= b.x0() && x < b.x1() && z >= b.z0() && z < b.z1() && hasRoof(x, z, b)) {
                        roofed++;
                        break;
                    }
                }
            }
        }
        int all = lot.width() * lot.depth();
        least("built over", (double) roofed / all, Math.max(share, LEAST_BUILT), roofed + " of " + all + " m2 in " + houses.size() + " houses");
    }

    private boolean hasRoof(int x, int z, Box house) {
        for (int y = house.y1() - 1; y >= house.y0() + 2; y--) {
            if (Cell.isMass(grid.cell(x, y, z))) {
                return true;
            }
        }
        return false;
    }

    // ---- Floors with nothing on them ------------------------------------------------------------------

    private void empty(Box lot) {
        int worst = 0;
        String where = "";
        int w = lot.width();
        int d = lot.depth();
        for (int y = box.y0() + 1; y < box.y1(); y++) {
            int[] above = new int[d + 1];
            for (int i = 0; i < w; i++) {
                int[] row = new int[d + 1];
                for (int j = 0; j < d; j++) {
                    int x = lot.x0() + i;
                    int z = lot.z0() + j;
                    boolean bare = grid.cell(x, y - 1, z) != Cell.NONE && stands(x, y, z) && !fixtures.containsKey(key(x, y, z)) && reached.get(index(x, y, z));
                    row[j + 1] = bare ? 1 + Math.min(above[j], Math.min(above[j + 1], row[j])) : 0;
                    if (row[j + 1] > worst) {
                        worst = row[j + 1];
                        where = "up to " + x + " " + y + " " + z;
                    }
                }
                above = row;
            }
        }
        most("empty floor", worst, MOST_EMPTY, where);
    }

    // ---- Walls along which nothing happens ------------------------------------------------------------

    /** In every band as tall as a person, as far as the columns of a flat wall stay the same one after the other. */
    private void runs() {
        Box b = grid.bounds();
        int worst = 0;
        String where = "";
        for (int axis = 0; axis < 2; axis++) {
            int p0 = axis == 0 ? b.x0() : b.z0();
            int p1 = axis == 0 ? b.x1() : b.z1();
            int a0 = axis == 0 ? b.z0() : b.x0();
            int a1 = axis == 0 ? b.z1() : b.x1();
            for (int plane = p0; plane < p1; plane++) {
                for (int way = -1; way <= 1; way += 2) {
                    int[] feet = new int[a1 - a0];
                    for (int a = a0; a < a1; a++) {
                        feet[a - a0] = Integer.MIN_VALUE;
                    }
                    int[] near = new int[a1 - a0];
                    Arrays.fill(near, Integer.MIN_VALUE);
                    for (int y = b.y0(); y + BAND <= b.y1(); y++) {
                        int run = 0;
                        long last = 0L;
                        for (int a = a0; a < a1; a++) {
                            int x = axis == 0 ? plane : a;
                            int z = axis == 0 ? a : plane;
                            int ox = axis == 0 ? x + way : x;
                            int oz = axis == 0 ? z : z + way;
                            if (isInside(ox, y, oz) && reached.get(index(ox, y, oz))) {
                                near[a - a0] = y; // somebody stands there and looks up
                            } else if (body(ox, y, oz) != Voxels.Body.AIR) {
                                near[a - a0] = Integer.MIN_VALUE;
                            }
                            boolean seen = near[a - a0] != Integer.MIN_VALUE && y - near[a - a0] <= GROUND_ZONE - BAND;
                            long now = seen ? pattern(x, y, z, ox, oz) : 0L;
                            run = now == 0L ? 0 : now == last ? run + 1 : 1;
                            last = now;
                            if (run > worst) {
                                worst = run;
                                where = "up to " + x + " " + y + " " + z + (axis == 0 ? way > 0 ? " facing east" : " facing west" : way > 0 ? " facing south" : " facing north");
                            }
                        }
                    }
                }
            }
        }
        most("blank run", worst, MOST_BLANK_RUN, where);
    }

    /** What a column of the band is made of, or 0 if something stands out of it, hangs on it or opens in it. */
    private long pattern(int x, int y, int z, int ox, int oz) {
        long out = 1L;
        for (int i = 0; i < BAND; i++) {
            if (grid.body(x, y + i, z) != Voxels.Body.FULL || grid.isHue(x, y + i, z) || body(ox, y + i, oz) != Voxels.Body.AIR || fixtures.containsKey(key(ox, y + i, oz))) {
                return 0L;
            }
            out = out * 1031L + grid.cell(x, y + i, z);
        }
        return out;
    }

    // ---- Light ----------------------------------------------------------------------------------------

    /** As in the game: one less for every block, and nothing through whole blocks that are not of glass. */
    private void kindle() {
        light = new byte[wide * deep * tall];
        int[] queue = new int[wide * deep * tall];
        int head = 0;
        int tail = 0;
        for (int level = 15; level > 0; level--) {
            int due = tail;
            for (int x = box.x0(); x < box.x1(); x++) {
                for (int z = box.z0(); z < box.z1(); z++) {
                    for (int y = box.y0(); y < box.y1(); y++) {
                        int i = index(x, y, z);
                        if (light[i] == 0 && glow(x, y, z) == level) {
                            light[i] = (byte) level;
                            queue[tail++] = i;
                        }
                    }
                }
            }
            // All that is as bright as this is in the queue now: what was lit from brighter places, and what glows by itself
            for (; head < tail && (head < due || light[queue[head]] == level); head++) {
                int i = queue[head];
                int y = i % tall + box.y0();
                int z = i / tall % deep + box.z0();
                int x = i / tall / deep + box.x0();
                for (int side = 0; side < 6; side++) {
                    int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
                    int ny = y + (side == 2 ? 1 : side == 3 ? -1 : 0);
                    int nz = z + (side == 4 ? 1 : side == 5 ? -1 : 0);
                    if (isInside(nx, ny, nz) && light[index(nx, ny, nz)] == 0 && light[i] > 1 && isClear(nx, ny, nz)) {
                        light[index(nx, ny, nz)] = (byte) (light[i] - 1);
                        queue[tail++] = index(nx, ny, nz);
                    }
                }
            }
        }
    }

    private int glow(int x, int y, int z) {
        Fixture f = fixtures.get(key(x, y, z));
        if (f != null) {
            return f.kind().light();
        }
        BlockRole role = Cell.role(grid.cell(x, y, z));
        return role == BlockRole.LAMP ? 15 : role == BlockRole.MOLTEN ? 3 : 0;
    }

    private boolean isClear(int x, int y, int z) {
        Fixture f = fixtures.get(key(x, y, z));
        return f != null ? !f.kind().isOpaque() : body(x, y, z) != Voxels.Body.FULL || grid.isGlass(x, y, z);
    }

    private int lightAt(int x, int y, int z) {
        return light[index(x, y, z)];
    }

    /** Whatever leans on something that leans on something must come to stone in the end: two things cannot carry each other. */
    private void adrift() {
        Map<Long, Fixture> open = new HashMap<>(fixtures);
        List<Long> held = new ArrayList<>();
        int[][] around = {{0, -1, 0}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};
        for (Fixture f : plan.fixtures()) {
            for (int[] at : FixtureAudit.places(f)) {
                for (int[] d : around) {
                    if (body(at[0] + d[0], at[1] + d[1], at[2] + d[2]) != Voxels.Body.AIR && open.remove(key(at[0], at[1], at[2])) != null) {
                        held.add(key(at[0], at[1], at[2]));
                    }
                }
            }
        }
        while (!held.isEmpty()) {
            long at = held.remove(held.size() - 1);
            int x = (int) (at >> 38);
            int z = (int) (at << 26 >> 38);
            int y = (int) (at & 0xFFFL) - 1024;
            for (int[] d : around) {
                long next = key(x + d[0], y + d[1], z + d[2]);
                if (open.remove(next) != null) {
                    held.add(next);
                }
            }
        }
        List<Fixture> lost = plan.fixtures().stream().filter(f -> FixtureAudit.places(f).stream().allMatch(at -> open.containsKey(key(at[0], at[1], at[2])))).toList();
        most("fixtures adrift", lost.size(), 0, few(lost));
    }

    // ---- With the furniture in place ------------------------------------------------------------------

    private void wander() {
        reached = new BitSet(wide * deep * tall);
        int[] stack = new int[wide * deep * tall];
        int depth = 0;
        for (int[] e : plan.vows().entries()) {
            if (isInside(e[0], e[1], e[2]) && stands(e[0], e[1], e[2]) && !reached.get(index(e[0], e[1], e[2]))) {
                reached.set(index(e[0], e[1], e[2]));
                stack[depth++] = index(e[0], e[1], e[2]);
            }
        }
        while (depth > 0) {
            int i = stack[--depth];
            int y = i % tall + box.y0();
            int z = i / tall % deep + box.z0();
            int x = i / tall / deep + box.x0();
            boolean canRise = isFree(x, y + 2, z);
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                for (int ny = canRise ? y + 1 : y; ny >= y - 1; ny--) {
                    if (!isInside(nx, ny, nz) || !isInside(nx, ny + 2, nz) || !stands(nx, ny, nz) || ny < y && !isFree(nx, y + 1, nz)) {
                        continue;
                    }
                    if (!reached.get(index(nx, ny, nz))) {
                        reached.set(index(nx, ny, nz));
                        stack[depth++] = index(nx, ny, nz);
                    }
                    break;
                }
            }
        }
    }

    private void rooms(List<Room> rooms) {
        int vacant = 0;
        int dark = 0;
        int shut = 0;
        double sparsest = Double.MAX_VALUE;
        long floor = 0;
        long things = 0;
        StringBuilder empty = new StringBuilder();
        StringBuilder unlit = new StringBuilder();
        StringBuilder closed = new StringBuilder();
        String bare = "";
        BitSet named = new BitSet(wide * deep * tall);
        for (Room r : rooms) {
            Box b = r.box();
            int n = 0;
            int gloomy = 0;
            int been = 0;
            for (int x = b.x0(); x < b.x1(); x++) {
                for (int z = b.z0(); z < b.z1(); z++) {
                    for (int y = b.y0(); y < b.y1(); y++) {
                        named.set(index(x, y, z));
                        Fixture f = fixtures.get(key(x, y, z));
                        n += f != null && f.x() == x && f.y() == y && f.z() == z ? 1 : 0;
                        if (reached.get(index(x, y, z))) {
                            been++;
                            gloomy += lightAt(x, y, z) < LEAST_LIGHT_IN_ROOMS ? 1 : 0;
                        }
                    }
                }
            }
            int ground = b.width() * b.depth();
            floor += ground;
            things += n;
            double per = n * (double) FLOOR_PER_FIXTURE / ground;
            if (per < sparsest) {
                sparsest = per;
                bare = r.name() + ": " + n + " on " + ground + " m2";
            }
            if (n == 0) {
                vacant++;
                empty.append(r.name()).append("; ");
            }
            if (gloomy > 0) {
                dark++;
                unlit.append(r.name()).append(" (").append(gloomy).append("); ");
            }
            if (been * 5 < ground) {
                shut++;
                closed.append(r.name()).append(" (").append(been).append(" of ").append(ground).append("); ");
            }
        }
        int nameless = 0;
        String first = "";
        for (int i = reached.nextSetBit(0); i >= 0; i = reached.nextSetBit(i + 1)) {
            int y = i % tall + box.y0();
            int z = i / tall % deep + box.z0();
            int x = i / tall / deep + box.x0();
            int cell = grid.cell(x, y - 1, z);
            if (Cell.role(cell) == BlockRole.FLOOR && Cell.shape(cell) == BlockShape.FULL && !named.get(i) && isHemmedIn(x, y, z) && nameless++ == 0) {
                first = "such as " + x + " " + y + " " + z;
            }
        }
        least("fixtures per 12 m2", rooms.isEmpty() ? 1.0 : sparsest, 1.0,
                bare + "; all in all " + things + " on " + floor + " m2 in " + rooms.size() + " rooms");
        most("empty rooms", vacant, 0, empty.toString());
        most("dark rooms", dark, 0, unlit.toString());
        most("rooms shut", shut, 0, closed.toString());
        most("nameless rooms", nameless, 0, first);
    }

    /** Under a ceiling and between walls, and not on a walk between two houses. */
    private boolean isHemmedIn(int x, int y, int z) {
        boolean roof = false;
        for (int up = 2; up < 12 && !roof; up++) {
            roof = body(x, y + up, z) != Voxels.Body.AIR;
        }
        int walls = 0;
        for (int side = 0; side < 4; side++) {
            boolean wall = false;
            for (int far = 1; far < 16 && !wall; far++) {
                int nx = x + (side == 0 ? far : side == 1 ? -far : 0);
                int nz = z + (side == 2 ? far : side == 3 ? -far : 0);
                wall = body(nx, y, nz) == Voxels.Body.FULL && body(nx, y + 1, nz) != Voxels.Body.AIR;
            }
            walls += wall ? 1 : 0;
        }
        return roof && walls == 4;
    }

    /** Nothing may come out of the dark on a way, high or low; and no place on the map may be cut off by a cupboard. */
    private void ways() {
        int dark = 0;
        int all = 0;
        String first = "";
        for (int i = reached.nextSetBit(0); i >= 0; i = reached.nextSetBit(i + 1)) {
            int y = i % tall + box.y0();
            int z = i / tall % deep + box.z0();
            int x = i / tall / deep + box.x0();
            if (!grid.isWay(x, y - 1, z)) {
                continue;
            }
            all++;
            if (light[i] < LEAST_LIGHT && dark++ % 8 == 0) {
                first += "; " + x + " " + y + " " + z;
            }
        }
        most("dark ways", dark, 0, dark + " of " + all + first);
        int lost = 0;
        StringBuilder note = new StringBuilder(plan.routes().nodes().size() + " places with everything in them");
        for (RouteGraph.Node n : plan.routes().nodes()) {
            if (!isInside(n.x(), n.y(), n.z()) || !reached.get(index(n.x(), n.y(), n.z()))) {
                lost++;
                note.append("; not ").append(n.name());
            }
        }
        for (ArchBlueprint.Door door : plan.vows().doors()) {
            if (!reached.get(index(door.x1(), door.y1(), door.z1()))) {
                lost++;
                note.append("; not behind ").append(door.name());
            }
        }
        most("places cut off", lost, 0, note.toString());
    }
}
