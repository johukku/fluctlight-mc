package com.fluctlight.mc.core.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint.Approach;
import com.fluctlight.mc.core.arch.ArchBlueprint.Door;
import com.fluctlight.mc.core.arch.ArchBlueprint.Front;
import com.fluctlight.mc.core.arch.ArchBlueprint.Lane;
import com.fluctlight.mc.core.arch.ArchBlueprint.Side;
import com.fluctlight.mc.core.arch.ArchBlueprint.Vows;
import com.fluctlight.mc.core.arch.Voxels.Body;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Measures a building instead of admiring it. One failed gate is enough to turn it down. It works on finished blocks
 * and on what the blueprint promised, never on how the blocks came about, so it judges any building the same way.
 */
public final class ArchAudit {
    public static final double MOST_SEAMS = 0.25;
    public static final int LEAST_LAYERS = 12;
    public static final double LEAST_RELIEF = 4.0;
    public static final double LEAST_SCREEN = 0.45;
    public static final int MOST_BLANK = 9;
    public static final double MOST_ACCENT = 0.01;
    /** Less, and it is a grey building again; more, and it is a fair. */
    public static final double LEAST_COLOUR = 0.03;
    public static final double MOST_COLOUR = 0.12;
    /** Share of the colour that lies about in crumbs. Not none: a merlon may hide all but the corner of a banner. */
    public static final double MOST_CRUMBS = 0.05;
    /** Houses are made of more than one thing. */
    public static final double MOST_SEAMS_HOUSE = 0.45;
    public static final int MOST_BLANK_HOUSE = 4;
    public static final int MOST_FACES_MEAN = 4_000;
    public static final int MOST_FACES = 12_000;
    /** As high as somebody looks at a wall without raising the head. */
    private static final int GROUND_ZONE = 12;
    private static final int WINDOW_WIDE = 32;
    private static final int WINDOW_TALL = 24;
    /** So many blocks of a window have to be equally deep to count as a layer. */
    private static final int LAYER = 8;
    /** Degrees from the lower to the upper edge of the screen, as the game has it. */
    private static final double SIGHT = 70.0;
    private static final int RIDER_WIDE = 3;
    /** A patch of colour is so wide both ways, or a line at least so long. */
    private static final int PATCH = 3;
    private static final int LINE = 6;
    /** Two houses with no more than this between them are neighbours. */
    private static final int ALLEY = 10;
    /** A room, not a cupboard. */
    private static final int ROOM = 12;

    /** One measurement against one limit. */
    public record Gate(String name, double value, double limit, boolean atMost, String note) {
        public boolean passed() {
            return atMost ? value <= limit : value >= limit;
        }
    }

    public record Report(String name, List<Gate> gates) {
        public boolean passed() {
            return gates.stream().allMatch(Gate::passed);
        }

        public Gate gate(String gate) {
            return gates.stream().filter(g -> g.name.equals(gate)).findFirst().orElseThrow(() -> new IllegalArgumentException(gate));
        }

        public List<String> failures() {
            return gates.stream().filter(g -> !g.passed()).map(Gate::name).toList();
        }

        @Override
        public String toString() {
            StringBuilder out = new StringBuilder(name).append(passed() ? ": PASS" : ": FAIL").append('\n');
            for (Gate g : gates) {
                out.append(String.format(Locale.ROOT, "  %-5s %-22s %10.3f %s %-9.3f %s%n", g.passed() ? "ok" : "FAIL", g.name, g.value,
                        g.atMost ? "<=" : ">=", g.limit, g.note));
            }
            return out.toString();
        }
    }

    private final Voxels voxels;
    private final Site site;
    private final Vows vows;
    private final Box box;
    private final Box land;
    private final List<Gate> gates = new ArrayList<>();
    private BitSet reached;

    private ArchAudit(Voxels voxels, Site site, Vows vows) {
        this.voxels = voxels;
        this.site = site;
        this.vows = vows;
        this.box = voxels.bounds();
        this.land = box.grow(6);
    }

    /** All gates, those included that only a blueprint can be asked about. */
    public static Report audit(ArchBlueprint plan, ArchGrid grid) {
        ArchAudit a = new ArchAudit(grid, plan.site(), plan.vows());
        a.measure();
        a.routes(plan.routes());
        a.chunks(plan, grid);
        return new Report(plan.name(), List.copyOf(a.gates));
    }

    /** What can be said of a building that exists only as blocks. */
    public static Report audit(String name, Voxels voxels, Site site, Vows vows) {
        ArchAudit a = new ArchAudit(voxels, site, vows);
        a.measure();
        return new Report(name, List.copyOf(a.gates));
    }

    /**
     * One house of a village.
     *
     * @param box   everything that belongs to it, eaves and all
     * @param ridge height of its roof
     */
    public record House(String name, Box box, int ridge) {
    }

    /** For places where people live. Nobody asks whether they are impressive, but every house is looked at by itself. */
    public static Report auditHouses(ArchBlueprint plan, ArchGrid grid, List<House> houses) {
        return auditHouses(plan, grid, houses, MOST_BLANK_HOUSE);
    }

    /** @param blank the largest bare square of wall, which may be larger on a gate than on a cottage */
    static Report auditHouses(ArchBlueprint plan, ArchGrid grid, List<House> houses, int blank) {
        ArchAudit a = new ArchAudit(grid, plan.site(), plan.vows());
        a.houses(houses);
        a.blanks(blank);
        a.floating();
        a.walk();
        a.doors();
        a.hotFloor();
        if (!plan.vows().lanes().isEmpty()) {
            a.ride();
        }
        a.faces();
        a.routes(plan.routes());
        a.chunks(plan, grid);
        return new Report(plan.name(), List.copyOf(a.gates));
    }

    private void houses(List<House> houses) {
        double worst = 0.0;
        String where = "";
        for (House h : houses) {
            for (Side side : Side.values()) {
                Elevation e = new Elevation(side, h.box);
                double s = e.seams(0, 0, e.wide, h.box.height());
                if (s > worst) {
                    worst = s;
                    where = h.name + " from the " + side.name().toLowerCase(Locale.ROOT);
                }
            }
        }
        most("seams", worst, MOST_SEAMS_HOUSE, where + ", " + houses.size() + " houses");
        int same = 0;
        StringBuilder note = new StringBuilder();
        for (int i = 0; i < houses.size(); i++) {
            for (int j = 0; j < i; j++) {
                House a = houses.get(i);
                House b = houses.get(j);
                if (a.ridge == b.ridge && gap(a.box.x0(), a.box.x1(), b.box.x0(), b.box.x1()) <= ALLEY && gap(a.box.z0(), a.box.z1(), b.box.z0(), b.box.z1()) <= ALLEY) {
                    same++;
                    note.append(a.name).append(" and ").append(b.name).append("; ");
                }
            }
        }
        most("equal ridges", same, 0, note.toString());
    }

    private static int gap(int a0, int a1, int b0, int b1) {
        return Math.max(0, Math.max(a0 - b1, b0 - a1));
    }

    private void measure() {
        seams();
        colour();
        layers();
        screen();
        blanks(MOST_BLANK);
        floating();
        walk();
        doors();
        hotFloor();
        ride();
        flanks();
        faces();
    }

    private void most(String name, double value, double limit, String note) {
        gates.add(new Gate(name, value, limit, true, note));
    }

    private void least(String name, double value, double limit, String note) {
        gates.add(new Gate(name, value, limit, false, note));
    }

    // ---- What is there --------------------------------------------------------------------------------

    private boolean isLand(int x, int y, int z) {
        return y < site.surface(x, z) && !voxels.isDugOut(x, y, z);
    }

    private Body body(int x, int y, int z) {
        Body b = box.contains(x, y, z) ? voxels.body(x, y, z) : Body.AIR;
        return b != Body.AIR ? b : isLand(x, y, z) ? Body.FULL : y < site.water(x, z) ? Body.WATER : Body.AIR;
    }

    private boolean isStone(int x, int y, int z) {
        Body b = box.contains(x, y, z) ? voxels.body(x, y, z) : Body.AIR;
        return b != Body.AIR && b != Body.WATER;
    }

    private boolean isFloor(int x, int y, int z) {
        Body b = body(x, y, z);
        return b == Body.FULL || b == Body.STEP;
    }

    // ---- 1: One stone per wall ------------------------------------------------------------------------

    /** How a side of the building looks from far away: the first stone behind every place, and how deep it lies. */
    private final class Elevation {
        final Side side;
        final int wide;
        final int[] depth;
        final int[] stone;
        final boolean[] accent;
        final boolean[] hue;

        Elevation(Side side) {
            this(side, ArchAudit.this.box);
        }

        Elevation(Side side, Box box) {
            this.side = side;
            boolean alongX = side == Side.NORTH || side == Side.SOUTH;
            wide = alongX ? box.width() : box.depth();
            int far = alongX ? box.depth() : box.width();
            depth = new int[wide * box.height()];
            stone = new int[depth.length];
            accent = new boolean[depth.length];
            hue = new boolean[depth.length];
            Arrays.fill(depth, -1);
            for (int u = 0; u < wide; u++) {
                for (int v = 0; v < box.height(); v++) {
                    for (int d = 0; d < far; d++) {
                        int x = alongX ? box.x0() + u : side == Side.WEST ? box.x0() + d : box.x1() - 1 - d;
                        int z = alongX ? side == Side.NORTH ? box.z0() + d : box.z1() - 1 - d : box.z0() + u;
                        int y = box.y0() + v;
                        if (isLand(x, y, z)) {
                            break;
                        }
                        if (isStone(x, y, z)) {
                            int i = v * wide + u;
                            depth[i] = d;
                            stone[i] = voxels.stone(x, y, z);
                            accent[i] = voxels.isAccent(x, y, z);
                            hue[i] = voxels.isHue(x, y, z);
                            break;
                        }
                    }
                }
            }
        }

        /** Share of neighbours on the same plane that are of different stone. */
        double seams(int u0, int v0, int u1, int v1) {
            int pairs = 0;
            int seams = 0;
            for (int v = v0; v < v1; v++) {
                for (int u = u0; u < u1; u++) {
                    int i = v * wide + u;
                    if (depth[i] < 0) {
                        continue;
                    }
                    if (u + 1 < u1 && depth[i + 1] == depth[i]) {
                        pairs++;
                        seams += stone[i + 1] != stone[i] ? 1 : 0;
                    }
                    if (v + 1 < v1 && depth[i + wide] == depth[i]) {
                        pairs++;
                        seams += stone[i + wide] != stone[i] ? 1 : 0;
                    }
                }
            }
            return pairs == 0 ? 0.0 : (double) seams / pairs;
        }
    }

    private void seams() {
        double worst = 0.0;
        double worstWindow = 0.0;
        StringBuilder note = new StringBuilder();
        long seen = 0;
        long accent = 0;
        for (Side side : Side.values()) {
            Elevation e = new Elevation(side);
            double s = e.seams(0, 0, e.wide, box.height());
            worst = Math.max(worst, s);
            note.append(side.name().charAt(0)).append(String.format(Locale.ROOT, " %.3f  ", s));
            for (int i = 0; i < e.depth.length; i++) {
                seen += e.depth[i] >= 0 ? 1 : 0;
                accent += e.accent[i] ? 1 : 0;
            }
            if (side == vows.face()) {
                for (int u = 0; u + WINDOW_WIDE <= e.wide; u += 8) {
                    for (int v = 0; v + WINDOW_TALL <= box.height(); v += 8) {
                        if (covered(e, u, v) >= 0.6) {
                            worstWindow = Math.max(worstWindow, e.seams(u, v, u + WINDOW_WIDE, v + WINDOW_TALL));
                        }
                    }
                }
            }
        }
        most("seams", worst, MOST_SEAMS, note.append(String.format(Locale.ROOT, "(worst 32x24 window of the main side %.3f)", worstWindow)).toString());
        most("accent", seen == 0 ? 0.0 : (double) accent / seen, MOST_ACCENT, accent + " of " + seen + " visible blocks");
    }

    /** The main side has to be worth looking at from afar, and up close its colour has to be something: a banner, a window. */
    private void colour() {
        Elevation e = new Elevation(vows.face());
        int tall = e.depth.length / e.wide;
        int seen = 0;
        int hue = 0;
        int plain = 0;
        for (int i = 0; i < e.depth.length; i++) {
            seen += e.depth[i] >= 0 ? 1 : 0;
            hue += e.hue[i] ? 1 : 0;
            plain += e.hue[i] && !e.accent[i] ? 1 : 0;
        }
        double share = seen == 0 ? 0.0 : (double) hue / seen;
        least("colour", share, LEAST_COLOUR, hue + " of " + seen + " blocks of the main side");
        most("loud colour", share, MOST_COLOUR, "");
        int crumbs = 0;
        String first = "";
        boolean[] known = new boolean[e.hue.length];
        int[] stack = new int[e.hue.length];
        for (int start = 0; start < e.hue.length; start++) {
            if (!e.hue[start] || known[start]) {
                continue;
            }
            int depth = 0;
            stack[depth++] = start;
            known[start] = true;
            int u0 = e.wide;
            int u1 = 0;
            int v0 = tall;
            int v1 = 0;
            int n = 0;
            boolean solid = false;
            while (depth > 0) {
                int i = stack[--depth];
                int u = i % e.wide;
                int v = i / e.wide;
                u0 = Math.min(u0, u);
                u1 = Math.max(u1, u);
                v0 = Math.min(v0, v);
                v1 = Math.max(v1, v);
                n += e.accent[i] ? 0 : 1;
                solid |= isSolid(e, u, v, tall);
                for (int du = -1; du <= 1; du++) {
                    for (int dv = -1; dv <= 1; dv++) {
                        int next = (v + dv) * e.wide + u + du;
                        if (u + du >= 0 && u + du < e.wide && v + dv >= 0 && v + dv < tall && e.hue[next] && !known[next]) {
                            known[next] = true;
                            stack[depth++] = next;
                        }
                    }
                }
            }
            if (!solid && Math.max(u1 - u0, v1 - v0) + 1 < LINE && n > 0) {
                crumbs += n;
                first = first.isEmpty() ? ", such as at " + u0 + " " + (v0 + box.y0()) + " from the edge" : first;
            }
        }
        most("colour patch", plain == 0 ? 0.0 : (double) crumbs / plain, MOST_CRUMBS, crumbs + " of " + plain + " blocks of cloth, glass and fire are crumbs" + first);
    }

    private static boolean isSolid(Elevation e, int u, int v, int tall) {
        if (u + PATCH > e.wide || v + PATCH > tall) {
            return false;
        }
        for (int i = 0; i < PATCH * PATCH; i++) {
            if (!e.hue[(v + i / PATCH) * e.wide + u + i % PATCH]) {
                return false;
            }
        }
        return true;
    }

    // ---- 2: Depth -------------------------------------------------------------------------------------

    private double covered(Elevation e, int u, int v) {
        int n = 0;
        for (int dv = 0; dv < WINDOW_TALL; dv++) {
            for (int du = 0; du < WINDOW_WIDE; du++) {
                n += e.depth[(v + dv) * e.wide + u + du] >= 0 ? 1 : 0;
            }
        }
        return (double) n / (WINDOW_TALL * WINDOW_WIDE);
    }

    /** In windows of 32 by 24 all over the main side: the middle one of them counts, not the best one. */
    private void layers() {
        Elevation e = new Elevation(vows.face());
        boolean alongX = vows.face() == Side.NORTH || vows.face() == Side.SOUTH;
        int shift = alongX ? box.x0() : box.z0();
        int[] area = vows.faceArea();
        List<Integer> layers = new ArrayList<>();
        List<Double> reliefs = new ArrayList<>();
        for (int u = Math.max(0, area[0] - shift); u + WINDOW_WIDE <= Math.min(e.wide, area[1] - shift); u += 4) {
            for (int v = Math.max(0, area[2] - box.y0()); v + WINDOW_TALL <= Math.min(box.height(), area[3] - box.y0()); v += 4) {
                if (covered(e, u, v) < 0.6) {
                    continue;
                }
                int[] depths = new int[WINDOW_WIDE * WINDOW_TALL];
                int n = 0;
                for (int dv = 0; dv < WINDOW_TALL; dv++) {
                    for (int du = 0; du < WINDOW_WIDE; du++) {
                        int d = e.depth[(v + dv) * e.wide + u + du];
                        if (d >= 0) {
                            depths[n++] = d;
                        }
                    }
                }
                Arrays.sort(depths, 0, n);
                int kinds = 0;
                for (int i = 0; i < n; ) {
                    int j = i;
                    while (j < n && depths[j] == depths[i]) {
                        j++;
                    }
                    kinds += j - i >= LAYER ? 1 : 0;
                    i = j;
                }
                layers.add(kinds);
                reliefs.add((double) depths[(int) (0.95 * (n - 1))] - depths[(int) (0.05 * (n - 1))]);
            }
        }
        Collections.sort(layers);
        Collections.sort(reliefs);
        boolean none = layers.isEmpty();
        least("depth layers", none ? 0 : layers.get(layers.size() / 2), LEAST_LAYERS,
                none ? "no window of that size is covered" : "middle of " + layers.size() + " windows; least " + layers.getFirst() + ", most " + layers.getLast());
        least("relief", none ? 0 : reliefs.get(reliefs.size() / 2), LEAST_RELIEF, "blocks between the near and the far twentieth of a window");
    }

    // ---- 3: Size --------------------------------------------------------------------------------------

    /** How much of the height of a screen the building takes, seen from the approach without raising the head. */
    public static double screenShare(Voxels voxels, Site site, Approach a, int tall) {
        int wide = tall * 16 / 9;
        double scale = Math.tan(Math.toRadians(SIGHT / 2.0)) / (tall / 2.0);
        double length = Math.hypot(a.lookX() - a.x(), a.lookZ() - a.z());
        double fx = (a.lookX() - a.x()) / length;
        double fz = (a.lookZ() - a.z()) / length;
        Box b = voxels.bounds();
        int top = tall;
        int bottom = -1;
        for (int py = 0; py < tall; py++) {
            double up = (tall / 2.0 - py - 0.5) * scale;
            boolean hit = false;
            for (int px = 0; px < wide && !hit; px++) {
                double right = (px + 0.5 - wide / 2.0) * scale;
                double dx = fx - fz * right;
                double dz = fz + fx * right;
                double l = Math.sqrt(dx * dx + up * up + dz * dz);
                double from = VoxelRay.enter(b, a.x(), a.y(), a.z(), dx / l, up / l, dz / l);
                if (Double.isNaN(from)) {
                    continue;
                }
                boolean[] stone = {false};
                // The land may be in the way long before the building begins
                VoxelRay.cast(a.x(), a.y(), a.z(), dx / l, up / l, dz / l, 0.0, 420.0, (x, y, z, way, side) -> {
                    if (b.contains(x, y, z) && voxels.body(x, y, z) != Body.AIR && voxels.body(x, y, z) != Body.WATER) {
                        stone[0] = true;
                        return true;
                    }
                    return y < site.surface(x, z) && !voxels.isDugOut(x, y, z) || y > b.y1() && a.y() > b.y1();
                });
                hit = stone[0];
            }
            if (hit) {
                top = Math.min(top, py);
                bottom = Math.max(bottom, py);
            }
        }
        return bottom < top ? 0.0 : (bottom - top + 1) / (double) tall;
    }

    private void screen() {
        Approach a = vows.approach();
        double away = Math.hypot(a.lookX() - a.x(), a.lookZ() - a.z());
        least("screen at 200 m", screenShare(voxels, site, a, 180), LEAST_SCREEN, String.format(Locale.ROOT, "eye at %.0f/%.1f/%.0f, %.0f m from the middle", a.x(), a.y(), a.z(), away));
    }

    // ---- 4: Something to measure oneself by -----------------------------------------------------------

    /** The largest flat square of wall below 12 blocks above whatever one stands on, inside and outside. */
    private void blanks(int most) {
        int worst = 0;
        String where = "";
        for (int axis = 0; axis < 2; axis++) {
            int from = axis == 0 ? box.x0() : box.z0();
            int to = axis == 0 ? box.x1() : box.z1();
            int a0 = axis == 0 ? box.z0() : box.x0();
            int a1 = axis == 0 ? box.z1() : box.x1();
            int[] run = new int[a1 - a0 + 1];
            int[] above = new int[a1 - a0 + 1];
            for (int plane = from; plane < to; plane++) {
                for (int way = -1; way <= 1; way += 2) {
                    Arrays.fill(above, 0);
                    int[] feet = new int[a1 - a0];
                    Arrays.fill(feet, Integer.MIN_VALUE);
                    for (int y = box.y0(); y < box.y1(); y++) {
                        int diagonal = 0;
                        for (int a = a0; a < a1; a++) {
                            int x = axis == 0 ? plane : a;
                            int z = axis == 0 ? a : plane;
                            int ox = axis == 0 ? x + way : x;
                            int oz = axis == 0 ? z : z + way;
                            boolean open = body(ox, y, oz) == Body.AIR;
                            if (!open) {
                                feet[a - a0] = Integer.MIN_VALUE;
                            } else if (feet[a - a0] == Integer.MIN_VALUE) {
                                feet[a - a0] = isFloor(ox, y - 1, oz) ? y : Integer.MIN_VALUE + 1;
                            }
                            boolean flat = open && feet[a - a0] > Integer.MIN_VALUE + 1 && y - feet[a - a0] < GROUND_ZONE
                                    && box.contains(x, y, z) && voxels.body(x, y, z) == Body.FULL && !voxels.isHue(x, y, z);
                            int i = a - a0 + 1;
                            int was = above[i];
                            run[i] = flat ? 1 + Math.min(diagonal, Math.min(above[i], run[i - 1])) : 0;
                            diagonal = was;
                            if (run[i] > worst) {
                                worst = run[i];
                                where = "up to " + x + " " + y + " " + z + (axis == 0 ? way > 0 ? " facing east" : " facing west" : way > 0 ? " facing south" : " facing north");
                            }
                        }
                        System.arraycopy(run, 0, above, 0, run.length);
                    }
                }
            }
        }
        most("blank wall", worst, most, where);
    }

    // ---- 5: Nothing hangs in the air ------------------------------------------------------------------

    private void floating() {
        int w = box.width();
        int d = box.depth();
        int h = box.height();
        BitSet held = new BitSet(w * d * h);
        int[] stack = new int[1 << 16];
        int depth = 0;
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                int ground = Math.min(h, site.surface(box.x0() + x, box.z0() + z) - box.y0() + 1);
                for (int y = 0; y < ground; y++) {
                    int i = (x * d + z) * h + y;
                    if (isStone(box.x0() + x, box.y0() + y, box.z0() + z)) {
                        held.set(i);
                        if (depth == stack.length) {
                            stack = Arrays.copyOf(stack, 2 * depth);
                        }
                        stack[depth++] = i;
                    }
                }
            }
        }
        int[][] sides = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (depth > 0) {
            int i = stack[--depth];
            int y = i % h;
            int z = i / h % d;
            int x = i / h / d;
            for (int[] s : sides) {
                int nx = x + s[0];
                int ny = y + s[1];
                int nz = z + s[2];
                if (nx < 0 || ny < 0 || nz < 0 || nx >= w || ny >= h || nz >= d) {
                    continue;
                }
                int n = (nx * d + nz) * h + ny;
                if (!held.get(n) && isStone(box.x0() + nx, box.y0() + ny, box.z0() + nz)) {
                    held.set(n);
                    if (depth == stack.length) {
                        stack = Arrays.copyOf(stack, 2 * depth);
                    }
                    stack[depth++] = n;
                }
            }
        }
        int loose = 0;
        int spilling = 0;
        String first = "";
        String drop = "";
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                for (int y = box.y0(); y < box.y1(); y++) {
                    if (isStone(x, y, z) && !held.get(((x - box.x0()) * d + z - box.z0()) * h + y - box.y0()) && loose++ == 0) {
                        first = "such as " + x + " " + y + " " + z;
                    }
                    if (voxels.body(x, y, z) == Body.WATER) {
                        for (int[] s : sides) {
                            if (s[1] <= 0 && !isBank(body(x + s[0], y + s[1], z + s[2])) && spilling++ == 0) {
                                drop = "such as " + x + " " + y + " " + z;
                            }
                        }
                    }
                }
            }
        }
        most("floating blocks", loose, 0, first);
        most("floating water", spilling, 0, drop);
    }

    private static boolean isBank(Body b) {
        return b == Body.FULL || b == Body.WATER;
    }

    // ---- 6: Every floor can be reached ----------------------------------------------------------------

    private int index(int x, int y, int z) {
        return ((x - land.x0()) * land.depth() + z - land.z0()) * (land.height() + 4) + y - land.y0();
    }

    private boolean isInside(int x, int y, int z) {
        return x >= land.x0() && x < land.x1() && z >= land.z0() && z < land.z1() && y >= land.y0() && y < land.y1() + 3;
    }

    private boolean stands(int x, int y, int z) {
        return isFloor(x, y - 1, z) && body(x, y, z) == Body.AIR && body(x, y + 1, z) == Body.AIR;
    }

    /** Everywhere somebody on foot gets to from outside, one block up or down at a time. */
    private BitSet wander(List<int[]> from) {
        BitSet seen = new BitSet();
        int[] stack = new int[1 << 16];
        int depth = 0;
        int tall = land.height() + 4;
        for (int[] e : from) {
            if (isInside(e[0], e[1], e[2]) && stands(e[0], e[1], e[2]) && !seen.get(index(e[0], e[1], e[2]))) {
                seen.set(index(e[0], e[1], e[2]));
                stack[depth++] = index(e[0], e[1], e[2]);
            }
        }
        while (depth > 0) {
            int i = stack[--depth];
            int y = i % tall + land.y0();
            int z = i / tall % land.depth() + land.z0();
            int x = i / tall / land.depth() + land.x0();
            boolean canRise = body(x, y + 2, z) == Body.AIR;
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                for (int ny = canRise ? y + 1 : y; ny >= y - 1; ny--) {
                    if (!isInside(nx, ny, nz) || !stands(nx, ny, nz) || ny < y && body(nx, y + 1, nz) != Body.AIR) {
                        continue;
                    }
                    int n = index(nx, ny, nz);
                    if (!seen.get(n)) {
                        seen.set(n);
                        if (depth == stack.length) {
                            stack = Arrays.copyOf(stack, 2 * depth);
                        }
                        stack[depth++] = n;
                    }
                    break;
                }
            }
        }
        return seen;
    }

    private void walk() {
        reached = wander(vows.entries());
        long floors = 0;
        long been = 0;
        String first = "";
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                for (int y = box.y0() + 1; y <= box.y1(); y++) {
                    if (voxels.isWay(x, y - 1, z) && stands(x, y, z)) {
                        floors++;
                        if (reached.get(index(x, y, z))) {
                            been++;
                        } else if (first.isEmpty()) {
                            first = "; not " + x + " " + y + " " + z;
                        }
                    }
                }
            }
        }
        least("floors on foot", floors == 0 ? 0.0 : (double) been / floors, 1.0, been + " of " + floors + first);
    }

    private void doors() {
        int dead = 0;
        StringBuilder note = new StringBuilder(vows.doors().size() + " doors");
        for (Door door : vows.doors()) {
            boolean passes = reached.get(index(door.x0(), door.y0(), door.z0())) && reached.get(index(door.x1(), door.y1(), door.z1()));
            if (!passes || !leadsSomewhere(door)) {
                dead++;
                note.append("; ").append(door.name()).append(passes ? " ends at once" : " is shut");
            }
        }
        most("dead doors", dead, 0, note.toString());
    }

    /** Behind the door there is more than a cupboard: enough floor under a roof, without going out again. */
    private boolean leadsSomewhere(Door door) {
        BitSet seen = new BitSet();
        int[] stack = new int[4096];
        int depth = 0;
        int tall = land.height() + 4;
        int start = index(door.x1(), door.y1(), door.z1());
        seen.set(start);
        stack[depth++] = start;
        int roofed = 0;
        while (depth > 0 && roofed < ROOM) {
            int i = stack[--depth];
            int y = i % tall + land.y0();
            int z = i / tall % land.depth() + land.z0();
            int x = i / tall / land.depth() + land.x0();
            boolean roof = false;
            for (int up = 2; up < 24 && !roof; up++) {
                roof = body(x, y + up, z) != Body.AIR;
            }
            if (!roof) {
                continue;
            }
            roofed++;
            for (int side = 0; side < 4; side++) {
                int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
                int nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
                for (int ny = y + 1; ny >= y - 1; ny--) {
                    int n = isInside(nx, ny, nz) ? index(nx, ny, nz) : 0;
                    if (isInside(nx, ny, nz) && reached.get(n) && !seen.get(n) && depth < stack.length) {
                        seen.set(n);
                        stack[depth++] = n;
                    }
                }
            }
        }
        return roofed >= ROOM;
    }

    /** Fire is for looking at. Whoever plans a way in the game shuns every block that touches it, and an army would bend around it. */
    private void hotFloor() {
        int hot = 0;
        String first = "";
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                for (int y = box.y0(); y < box.y1(); y++) {
                    if (voxels.isHot(x, y, z) && isTrodden(x, y, z) && hot++ == 0) {
                        first = "such as " + x + " " + y + " " + z;
                    }
                }
            }
        }
        most("hot floor", hot, 0, first);
    }

    private boolean isTrodden(int x, int y, int z) {
        for (int i = 0; i < 27; i++) {
            int nx = x + i % 3 - 1;
            int ny = y + i / 3 % 3 - 1;
            int nz = z + i / 9 - 1;
            if (isInside(nx, ny, nz) && reached.get(index(nx, ny, nz))) {
                return true;
            }
        }
        return false;
    }

    /** Three abreast and so high, over every block of every lane, on a floor without a step. */
    private void ride() {
        long all = 0;
        long good = 0;
        int lowest = Integer.MAX_VALUE;
        String first = "";
        for (Lane lane : vows.lanes()) {
            boolean[][] free = new boolean[lane.x1() - lane.x0()][lane.z1() - lane.z0()];
            lowest = Math.min(lowest, lane.height());
            for (int x = lane.x0(); x < lane.x1(); x++) {
                for (int z = lane.z0(); z < lane.z1(); z++) {
                    boolean ok = body(x, lane.y() - 1, z) == Body.FULL;
                    for (int up = 0; up < lane.height() && ok; up++) {
                        ok = body(x, lane.y() + up, z) == Body.AIR;
                    }
                    free[x - lane.x0()][z - lane.z0()] = ok;
                    if (!ok && first.isEmpty()) {
                        first = "; " + lane.name() + " blocked at " + x + " " + z;
                    }
                }
            }
            for (int x = 0; x + RIDER_WIDE <= free.length; x++) {
                for (int z = 0; z + RIDER_WIDE <= free[0].length; z++) {
                    boolean fits = true;
                    for (int i = 0; i < RIDER_WIDE * RIDER_WIDE && fits; i++) {
                        fits = free[x + i / RIDER_WIDE][z + i % RIDER_WIDE];
                    }
                    all++;
                    good += fits ? 1 : 0;
                }
            }
        }
        least("roads on horseback", all == 0 ? 0.0 : (double) good / all, 1.0, vows.lanes().size() + " lanes, free up to " + (all == 0 ? 0 : lowest) + first);
    }

    private void flanks() {
        int open = 0;
        int all = 0;
        for (Front f : vows.fronts()) {
            for (int a = f.from(); a < f.to(); a++) {
                if (a >= f.openFrom() && a < f.openTo()) {
                    continue;
                }
                all++;
                boolean closed = false;
                for (int off = -f.within(); off <= f.within() && !closed; off++) {
                    int x = f.alongX() ? a : f.at() + off;
                    int z = f.alongX() ? f.at() + off : a;
                    closed = true;
                    for (int up = 0; up < f.height() && closed; up++) {
                        closed = body(x, f.y() + up, z) == Body.FULL;
                    }
                }
                open += closed ? 0 : 1;
            }
        }
        most("open flank", all == 0 ? 1.0 : (double) open / all, 0.0, open + " of " + all + " blocks of the front have no wall");
    }

    // ---- What a screen has to draw --------------------------------------------------------------------

    private void faces() {
        int cx0 = Math.floorDiv(box.x0(), 16);
        int cz0 = Math.floorDiv(box.z0(), 16);
        int across = Math.floorDiv(box.z1() - 1, 16) - cz0 + 1;
        int[] faces = new int[(Math.floorDiv(box.x1() - 1, 16) - cx0 + 1) * across];
        boolean[] used = new boolean[faces.length];
        for (int x = box.x0(); x < box.x1(); x++) {
            for (int z = box.z0(); z < box.z1(); z++) {
                int c = (Math.floorDiv(x, 16) - cx0) * across + Math.floorDiv(z, 16) - cz0;
                for (int y = box.y0(); y < box.y1(); y++) {
                    if (!isStone(x, y, z)) {
                        continue;
                    }
                    used[c] = true;
                    int pane = voxels.isGlass(x, y, z) ? voxels.stone(x, y, z) : 0;
                    faces[c] += sees(x + 1, y, z, pane) + sees(x - 1, y, z, pane) + sees(x, y + 1, z, pane) + sees(x, y - 1, z, pane) + sees(x, y, z + 1, pane) + sees(x, y, z - 1, pane);
                }
            }
        }
        long sum = 0;
        int chunks = 0;
        int worst = 0;
        for (int i = 0; i < faces.length; i++) {
            if (used[i]) {
                chunks++;
                sum += faces[i];
                worst = Math.max(worst, faces[i]);
            }
        }
        most("faces per chunk", chunks == 0 ? 0 : (double) sum / chunks, MOST_FACES_MEAN, chunks + " chunks");
        most("faces in one chunk", worst, MOST_FACES, "");
    }

    /** Glass hides nothing but the next pane of the same glass. */
    private int sees(int x, int y, int z, int pane) {
        return body(x, y, z) != Body.FULL || voxels.isGlass(x, y, z) && voxels.stone(x, y, z) != pane ? 1 : 0;
    }

    // ---- Only for blueprints --------------------------------------------------------------------------

    /** The map of ways tells the truth: every place on it exists, and every way is as high and as wide as it says. */
    private void routes(RouteGraph graph) {
        int wrong = 0;
        StringBuilder note = new StringBuilder(graph.nodes().size() + " places, " + graph.edges().size() + " ways");
        for (RouteGraph.Node n : graph.nodes()) {
            if (!isInside(n.x(), n.y(), n.z()) || !reached.get(index(n.x(), n.y(), n.z()))) {
                wrong++;
                note.append("; nobody gets to ").append(n.name());
            }
        }
        for (RouteGraph.Edge e : graph.edges()) {
            if (e.mountable() && e.from() < e.to() && !rides(graph.node(e.from()), graph.node(e.to()), e)) {
                wrong++;
                note.append("; no horse from ").append(graph.node(e.from()).name()).append(" to ").append(graph.node(e.to()).name());
            }
        }
        most("false routes", wrong, 0, note.toString());
    }

    private boolean rides(RouteGraph.Node a, RouteGraph.Node b, RouteGraph.Edge e) {
        int steps = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
        int high = Math.max(5, e.headroom());
        for (int i = 0; i <= steps; i++) {
            double t = steps == 0 ? 0.0 : (double) i / steps;
            int x = (int) Math.round(a.x() + t * (b.x() - a.x()));
            int z = (int) Math.round(a.z() + t * (b.z() - a.z()));
            int y = (int) Math.round(a.y() + t * (b.y() - a.y()));
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int up = 0; up < high; up++) {
                        if (body(x + dx, y + up, z + dz) != Body.AIR) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** By rows, backwards, from the middle out, and by many threads in no order at all: always the same building. */
    private void chunks(ArchBlueprint plan, ArchGrid grid) {
        List<int[]> rows = ArchGrid.chunksOf(plan);
        List<int[]> back = new ArrayList<>(rows);
        Collections.reverse(back);
        List<int[]> out = new ArrayList<>(rows);
        out.sort((a, b) -> Integer.compare(a[0] * a[0] + a[1] * a[1], b[0] * b[0] + b[1] * b[1]));
        List<int[]> any = new ArrayList<>(rows);
        Collections.shuffle(any, new Random(480L));
        int differ = 0;
        differ += ArchGrid.build(plan, rows, false).equals(grid) ? 0 : 1;
        differ += ArchGrid.build(plan, back, false).equals(grid) ? 0 : 1;
        differ += ArchGrid.build(plan, out, true).equals(grid) ? 0 : 1;
        differ += ArchGrid.build(plan, any, true).equals(grid) ? 0 : 1;
        most("chunk orders differ", differ, 0, rows.size() + " chunks in 4 orders");
    }
}
