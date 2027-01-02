package com.fluctlight.mc.core.arch;

import java.util.ArrayList;
import java.util.List;

/**
 * The drawing board. A draft can be handed on moved, turned or mirrored, and whatever is drawn on that one lands in the
 * right place of this one: blocks, ways, doors and all.
 */
public final class Draft {
    private static final int SKIN = 9;
    private static final int LAMPS = 4;

    /** What the stone of a body does at a place, in the frame of the draft. */
    @FunctionalInterface
    public interface Masonry {
        BlockRole at(int x, int y, int z);

        static Masonry of(BlockRole role) {
            return (x, y, z) -> role;
        }

        /** Plinth, plain wall, belts; counted from the given height. */
        static Masonry courses(int foot) {
            return (x, y, z) -> ReliefSheet.course(Math.max(0, y - foot));
        }
    }

    private final List<Part> parts;
    private final RouteGraph.Builder routes;
    private final List<ArchBlueprint.Lane> lanes;
    private final List<ArchBlueprint.Door> doors;
    private final List<ArchBlueprint.Front> fronts;
    private final List<int[]> entries;
    private final List<Fixture> fixtures;
    private final Frame frame;
    private final ArchStyle style;
    private final String tag;
    /** In front of names that begin with a slash. */
    private final String root;

    public Draft(ArchStyle style) {
        this(new ArrayList<>(), new RouteGraph.Builder(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), Frame.HERE, style, "", "");
    }

    private Draft(List<Part> parts, RouteGraph.Builder routes, List<ArchBlueprint.Lane> lanes, List<ArchBlueprint.Door> doors,
                  List<ArchBlueprint.Front> fronts, List<int[]> entries, List<Fixture> fixtures, Frame frame, ArchStyle style, String tag, String root) {
        this.parts = parts;
        this.routes = routes;
        this.lanes = lanes;
        this.doors = doors;
        this.fronts = fronts;
        this.entries = entries;
        this.fixtures = fixtures;
        this.frame = frame;
        this.style = style;
        this.tag = tag;
        this.root = root;
    }

    private Draft with(Frame f, ArchStyle s, String t) {
        return new Draft(parts, routes, lanes, doors, fronts, entries, fixtures, f, s, t, root);
    }

    public Draft move(int x, int y, int z) {
        return with(frame.move(x, y, z), style, tag);
    }

    public Draft turn(int quarters) {
        return with(frame.turn(quarters), style, tag);
    }

    public Draft mirror() {
        return with(frame.mirror(), style, tag);
    }

    public Draft in(ArchStyle other) {
        return with(frame, other, tag);
    }

    /** A whole building of its own among others: even names that begin with a slash stay inside it. */
    public Draft under(String building) {
        return new Draft(parts, routes, lanes, doors, fronts, entries, fixtures, frame, style, building + "/", building + "/");
    }

    /** Names of places get this in front of them. */
    public Draft named(String part) {
        return with(frame, style, tag + part + "/");
    }

    // ---- Stone ----------------------------------------------------------------------------------------

    private Draft add(Part.Phase phase, Box box, Part.Brush brush) {
        parts.add(Part.of(phase, box, frame, brush));
        return this;
    }

    public Draft mass(Box box, Solid body, Masonry masonry) {
        ArchStyle s = style;
        return add(Part.Phase.MASS, box, (x, y, z, was) -> body.holds(x, y, z) ? Cell.of(masonry.at(x, y, z), s) : Part.Brush.KEEP);
    }

    public Draft mass(Box box, Masonry masonry) {
        return mass(box, Solid.all(), masonry);
    }

    /** Takes a body away again before the walls get their relief. For passages use {@link #carve}. */
    public Draft cut(Box box, Solid body) {
        return add(Part.Phase.MASS, box, (x, y, z, was) -> body.holds(x, y, z) ? Cell.NONE : Part.Brush.KEEP);
    }

    /** On a wall whose plane is z = 0 and that looks toward positive z; u runs along x, v from the height of the draft. */
    public Draft relief(ReliefSheet sheet) {
        ArchStyle s = style;
        Box box = new Box(sheet.from(), 0, sheet.shallowest() - SKIN, sheet.to(), sheet.height(), sheet.farthest());
        return add(Part.Phase.MASS, box, (x, y, z, was) -> layer(sheet, x, y, z, was, s));
    }

    /** The same on a plane so far out from the middle of the draft. */
    public Draft relief(ReliefSheet sheet, int plane) {
        move(0, 0, plane).relief(sheet);
        return this;
    }

    /**
     * On a diagonal wall that looks toward positive x and positive z: the blocks with x + z below the plane are its body.
     *
     * @param plane an even number
     */
    public Draft diagonal(ReliefSheet sheet, int plane) {
        if ((plane & 1) != 0) {
            throw new IllegalArgumentException("a diagonal wall goes by pairs of blocks: " + plane);
        }
        ArchStyle s = style;
        int half = plane / 2;
        int deep = sheet.shallowest() - SKIN;
        int far = sheet.farthest();
        Box box = new Box(half + deep + sheet.from(), 0, half + deep - sheet.to(), half + far + sheet.to() + 1, sheet.height(), half + far - sheet.from() + 1);
        return add(Part.Phase.MASS, box, (x, y, z, was) -> {
            int u = Math.floorDiv(x - z, 2);
            return u < sheet.from() || u >= sheet.to() ? Part.Brush.KEEP : layer(sheet, u, y, Math.floorDiv(x + z - plane, 2), was, s);
        });
    }

    /** Puts stone in front of the plane, and changes what is behind it; but it never fills a hollow there. */
    private static int layer(ReliefSheet sheet, int u, int v, int out, int was, ArchStyle s) {
        BlockRole role = sheet.role(u, v);
        if (role == BlockRole.NONE || out < 0 && Cell.isVoid(was)) {
            return Part.Brush.KEEP;
        }
        int depth = sheet.depth(u, v);
        if (out >= depth) {
            return out >= 0 ? Part.Brush.KEEP : Cell.NONE;
        }
        // Thin walls have two faces: what the other side has set into the stone stays there
        if (out < depth - 2 && !Cell.isVoid(was) && (Cell.role(was).isVeneer() || Cell.role(was) == BlockRole.LAMP)) {
            return Part.Brush.KEEP;
        }
        if (role.isVeneer() && out < depth - 1) {
            boolean lit = role != BlockRole.MOLTEN && out == depth - 2 && Math.floorMod(v, LAMPS) == 1 && Math.floorMod(u, LAMPS) == 1;
            role = lit ? BlockRole.LAMP : BlockRole.RECESS;
        }
        return out >= Math.min(0, depth) - SKIN ? Cell.of(role, s) : Part.Brush.KEEP;
    }

    /** Open for ever. */
    public Draft carve(Box box, Solid body) {
        return add(Part.Phase.CARVE, box, (x, y, z, was) -> body.holds(x, y, z) ? Cell.CLEAR : Part.Brush.KEEP);
    }

    public Draft carve(Box box) {
        return carve(box, Solid.all());
    }

    /** Another stone wherever there is one. */
    public Draft paint(Box box, Solid where, Masonry masonry) {
        return add(Part.Phase.PAINT, box, (x, y, z, was) -> Cell.isMass(was) && where.holds(x, y, z) ? Cell.withRole(was, masonry.at(x, y, z)) : Part.Brush.KEEP);
    }

    public Draft paint(Box box, BlockRole role) {
        return paint(box, Solid.all(), Masonry.of(role));
    }

    /** What is put into carved space on purpose. */
    @FunctionalInterface
    public interface Fitting {
        /** @return a cell, or a negative number for nothing */
        int at(int x, int y, int z);
    }

    public Draft fit(Box box, Fitting fitting) {
        return add(Part.Phase.FIT, box, (x, y, z, was) -> fitting.at(x, y, z));
    }

    public Draft fit(Box box, BlockRole role) {
        return fit(box, role, BlockShape.FULL);
    }

    public Draft fit(Box box, BlockRole role, BlockShape shape) {
        int cell = cell(role, shape);
        return fit(box, (x, y, z) -> cell);
    }

    /** Only where there is nothing yet. */
    public Draft fill(Box box, Solid body, BlockRole role) {
        int cell = cell(role, BlockShape.FULL);
        return add(Part.Phase.FIT, box, (x, y, z, was) -> Cell.isVoid(was) && body.holds(x, y, z) ? cell : Part.Brush.KEEP);
    }

    /** A cell in the style of this draft. */
    public int cell(BlockRole role, BlockShape shape) {
        return Cell.of(role, shape, style);
    }

    // ---- Ways and promises ----------------------------------------------------------------------------

    public Draft place(String name, int x, int y, int z, RouteGraph.Layer layer) {
        routes.node(tag + name, frame.worldX(x, z), frame.worldY(y), frame.worldZ(x, z), layer);
        return this;
    }

    /** Both places belong to this draft, unless the name begins with a slash. */
    public Draft way(String a, String b, RouteGraph.Layer layer, int width, int headroom, boolean mountable) {
        routes.join(full(a), full(b), layer, width, headroom, mountable);
        return this;
    }

    private String full(String name) {
        return name.startsWith("/") ? root + name.substring(1) : tag + name;
    }

    public Draft lane(String name, int x0, int z0, int x1, int z1, int y, int height) {
        Box b = frame.world(new Box(x0, y, z0, x1, y + 1, z1));
        lanes.add(new ArchBlueprint.Lane(tag + name, b.x0(), b.z0(), b.x1(), b.z1(), b.y0(), height));
        return this;
    }

    public Draft door(String name, int outX, int outY, int outZ, int inX, int inY, int inZ) {
        doors.add(new ArchBlueprint.Door(tag + name, frame.worldX(outX, outZ), frame.worldY(outY), frame.worldZ(outX, outZ),
                frame.worldX(inX, inZ), frame.worldY(inY), frame.worldZ(inX, inZ)));
        return this;
    }

    public Draft front(ArchBlueprint.Front front) {
        fronts.add(front);
        return this;
    }

    public Draft entry(int x, int y, int z) {
        entries.add(new int[]{frame.worldX(x, z), frame.worldY(y), frame.worldZ(x, z)});
        return this;
    }

    /** What people have put there after the masons left; see {@link Fixture}. It looks toward the given side. */
    public Draft furnish(FixtureKind kind, int x, int y, int z, ArchBlueprint.Side facing, int tint) {
        fixtures.add(new Fixture(kind, x, y, z, facing, tint).in(frame));
        return this;
    }

    public Draft furnish(FixtureKind kind, int x, int y, int z, ArchBlueprint.Side facing) {
        return furnish(kind, x, y, z, facing, Fixture.PLAIN);
    }

    /** Takes away again what was set up in this box so far: somebody breaks a door into a wall with a window in it. */
    public Draft strip(Box box) {
        Box b = frame.world(box);
        fixtures.removeIf(f -> FixtureAudit.places(f).stream().anyMatch(at -> b.contains(at[0], at[1], at[2])));
        return this;
    }

    public ArchStyle style() {
        return style;
    }

    public ArchBlueprint finish(String name, Box bounds, Site site, ArchBlueprint.Side face, int[] faceArea, ArchBlueprint.Approach approach) {
        return new ArchBlueprint(name, style, bounds, site, List.copyOf(parts), routes.build(),
                new ArchBlueprint.Vows(face, faceArea, approach, List.copyOf(lanes), List.copyOf(doors), List.copyOf(fronts), List.copyOf(entries)), List.copyOf(fixtures));
    }
}
