package com.fluctlight.mc.core.arch;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns a blueprint into blocks, one chunk at a time and any chunk first.
 *
 * <ol>
 * <li>Bodies with the relief of their walls, in the order they were drawn; then everything that is carved, which nothing
 * can close again except what is fitted into it on purpose.</li>
 * <li>The sweep: what hangs in the air is tied to the nearest wall, or taken away if there is no wall to tie it to.
 * Water gets a bed wherever it would run out.</li>
 * </ol>
 *
 * The sweep looks over the edge of the chunk, but only so far that two neighbours always come to the same conclusion
 * about the same stone. Nothing depends on what was asked before, so threads may ask in any order.
 */
public final class ArchCompiler {
    private static final int SIZE = ArchChunk.SIZE;
    /** Larger than this, a loose piece is a mistake in the drawing, and the audit is meant to find it. */
    static final int LOOSE = 8;
    /** So far a loose piece may be from the wall it is tied to. */
    static final int REACH = 7;
    // A piece of the largest size, tied to a piece of the largest size, has to fit between the chunk and the edge of the window
    private static final int AROUND = 2;
    private static final int WINDOW = (2 * AROUND + 1) * SIZE;
    private static final int KEPT = 160;
    private static final int[][] TIES = {{0, -1, 0}, {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 1, 0}};

    private final ArchBlueprint plan;
    private final int y0;
    private final int tall;
    private final Part[] parts;
    /** Chunks before the sweep: each is needed by all of its neighbours. */
    private final Map<Long, short[]> rough = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, short[]> eldest) {
            return size() > KEPT;
        }
    };

    public ArchCompiler(ArchBlueprint plan) {
        this.plan = plan;
        this.y0 = plan.bounds().y0();
        this.tall = plan.bounds().height();
        List<Part> inOrder = new ArrayList<>();
        for (Part.Phase phase : Part.Phase.values()) {
            plan.parts().stream().filter(p -> p.phase() == phase).forEach(inOrder::add);
        }
        this.parts = inOrder.toArray(Part[]::new);
    }

    public ArchBlueprint plan() {
        return plan;
    }

    /** The finished chunk. The same for everyone who asks. */
    public ArchChunk chunk(int cx, int cz) {
        return new ArchChunk(cx, cz, y0, tall, sweep(cx, cz));
    }

    // ---- Bodies, relief, carving, fittings ------------------------------------------------------------

    private short[] rough(int cx, int cz) {
        long key = (long) cx << 32 | cz & 0xFFFFFFFFL;
        synchronized (rough) {
            short[] known = rough.get(key);
            if (known != null) {
                return known;
            }
        }
        short[] cells = lay(cx, cz);
        synchronized (rough) {
            rough.put(key, cells);
        }
        return cells;
    }

    private short[] lay(int cx, int cz) {
        short[] cells = new short[SIZE * SIZE * tall];
        int wx = cx * SIZE;
        int wz = cz * SIZE;
        Box b = plan.bounds();
        int fromX = Math.max(wx, b.x0());
        int toX = Math.min(wx + SIZE, b.x1());
        int fromZ = Math.max(wz, b.z0());
        int toZ = Math.min(wz + SIZE, b.z1());
        for (Part p : parts) {
            Box w = p.world();
            int x1 = Math.min(toX, w.x1());
            int z1 = Math.min(toZ, w.z1());
            int from = Math.max(y0, w.y0());
            int to = Math.min(y0 + tall, w.y1());
            Frame f = p.frame();
            for (int x = Math.max(fromX, w.x0()); x < x1; x++) {
                for (int z = Math.max(fromZ, w.z0()); z < z1; z++) {
                    int lx = f.localX(x, z);
                    int lz = f.localZ(x, z);
                    int column = ((x - wx) * SIZE + z - wz) * tall - y0;
                    for (int y = from; y < to; y++) {
                        int now = p.brush().at(lx, f.localY(y), lz, cells[column + y]);
                        if (now >= 0) {
                            cells[column + y] = turned(now, f);
                        }
                    }
                }
            }
        }
        return cells;
    }

    private static short turned(int cell, Frame f) {
        BlockShape shape = Cell.shape(cell);
        BlockShape there = shape.turned(f);
        return shape == there ? (short) cell : Cell.of(Cell.role(cell), there, Cell.style(cell));
    }

    // ---- The sweep ------------------------------------------------------------------------------------

    private short[] sweep(int cx, int cz) {
        short[] own = rough(cx, cz);
        boolean any = false;
        for (short c : own) {
            any |= c != Cell.NONE;
        }
        Window w = new Window(cx - AROUND, cz - AROUND);
        if (!any && !w.hasAnything()) {
            return own.clone();
        }
        w.hold();
        w.tie();
        short[] out = w.middle();
        seal(w, out);
        return out;
    }

    /** The chunk and everything around it that might concern it. */
    private final class Window {
        private final int x0;
        private final int z0;
        private final short[][] around = new short[(2 * AROUND + 1) * (2 * AROUND + 1)][];
        private final short[] cells = new short[WINDOW * WINDOW * tall];
        private final boolean[] held = new boolean[cells.length];
        private int[] stack = new int[4096];
        private int depth;

        Window(int cx, int cz) {
            x0 = cx * SIZE;
            z0 = cz * SIZE;
            for (int i = 0; i <= 2 * AROUND; i++) {
                for (int j = 0; j <= 2 * AROUND; j++) {
                    short[] c = rough(cx + i, cz + j);
                    around[i * (2 * AROUND + 1) + j] = c;
                    for (int x = 0; x < SIZE; x++) {
                        System.arraycopy(c, x * SIZE * tall, cells, ((i * SIZE + x) * WINDOW + j * SIZE) * tall, SIZE * tall);
                    }
                }
            }
        }

        boolean hasAnything() {
            for (short c : cells) {
                if (c != Cell.NONE) {
                    return true;
                }
            }
            return false;
        }

        private int index(int x, int y, int z) {
            return (x * WINDOW + z) * tall + y;
        }

        private void push(int i) {
            held[i] = true;
            if (depth == stack.length) {
                stack = Arrays.copyOf(stack, 2 * depth);
            }
            stack[depth++] = i;
        }

        /** From the land up: whatever touches it, and whatever touches that. What goes on past the window counts as held. */
        void hold() {
            for (int x = 0; x < WINDOW; x++) {
                for (int z = 0; z < WINDOW; z++) {
                    boolean edge = x == 0 || z == 0 || x == WINDOW - 1 || z == WINDOW - 1;
                    int ground = edge ? tall : Math.min(tall, Math.max(1, plan.site().surface(x0 + x, z0 + z) - y0 + 1));
                    int i = index(x, 0, z);
                    for (int y = 0; y < ground; y++) {
                        if (!held[i + y] && Cell.isMass(cells[i + y])) {
                            push(i + y);
                            flood();
                        }
                    }
                }
            }
        }

        private void flood() {
            int row = WINDOW * tall;
            while (depth > 0) {
                int i = stack[--depth];
                int y = i % tall;
                int column = i / tall;
                int z = column % WINDOW;
                int x = column / WINDOW;
                if (y > 0) {
                    reach(i - 1);
                }
                if (y < tall - 1) {
                    reach(i + 1);
                }
                if (z > 0) {
                    reach(i - tall);
                }
                if (z < WINDOW - 1) {
                    reach(i + tall);
                }
                if (x > 0) {
                    reach(i - row);
                }
                if (x < WINDOW - 1) {
                    reach(i + row);
                }
            }
        }

        private void reach(int i) {
            if (!held[i] && Cell.isMass(cells[i])) {
                push(i);
            }
        }

        /** Loose pieces, always in the same order, whoever looks at them. */
        void tie() {
            boolean[] seen = new boolean[cells.length];
            List<int[]> ties = new ArrayList<>();
            for (int i = 0; i < cells.length; i++) {
                if (held[i] || seen[i] || !Cell.isMass(cells[i])) {
                    continue;
                }
                List<int[]> piece = piece(i, seen);
                if (!isSmall(piece)) {
                    continue;
                }
                piece.sort((a, b) -> a[1] != b[1] ? a[1] - b[1] : a[0] != b[0] ? a[0] - b[0] : a[2] - b[2]);
                int[] tie = nearestTie(piece);
                if (tie == null) {
                    piece.forEach(p -> ties.add(new int[]{index(p[0], p[1], p[2]), Cell.NONE}));
                    continue;
                }
                int[] way = TIES[tie[3]];
                int like = Cell.withRole(cells[index(tie[0], tie[1], tie[2])], BlockRole.TRIM);
                for (int n = 1; n < tie[4]; n++) {
                    ties.add(new int[]{index(tie[0] + n * way[0], tie[1] + n * way[1], tie[2] + n * way[2]), Cell.of(BlockRole.TRIM, Cell.style(like))});
                }
            }
            ties.forEach(t -> cells[t[0]] = (short) t[1]);
        }

        private List<int[]> piece(int start, boolean[] seen) {
            List<int[]> out = new ArrayList<>();
            ArrayDeque<int[]> open = new ArrayDeque<>();
            seen[start] = true;
            open.add(new int[]{start / tall / WINDOW, start % tall, start / tall % WINDOW});
            while (!open.isEmpty()) {
                int[] at = open.poll();
                out.add(at);
                for (int[] d : TIES) {
                    int x = at[0] + d[0];
                    int y = at[1] + d[1];
                    int z = at[2] + d[2];
                    if (x < 0 || z < 0 || y < 0 || x >= WINDOW || z >= WINDOW || y >= tall) {
                        continue;
                    }
                    int i = index(x, y, z);
                    if (!seen[i] && Cell.isMass(cells[i])) {
                        seen[i] = true;
                        open.add(new int[]{x, y, z});
                    }
                }
            }
            return out;
        }

        private static boolean isSmall(List<int[]> piece) {
            int[] low = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
            int[] high = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (int[] p : piece) {
                for (int k = 0; k < 3; k++) {
                    low[k] = Math.min(low[k], p[k]);
                    high[k] = Math.max(high[k], p[k]);
                }
            }
            return high[0] - low[0] < LOOSE && high[2] - low[2] < LOOSE;
        }

        /** Block of the piece, direction and distance to the nearest stone that is held, not through anything carved. */
        private int[] nearestTie(List<int[]> piece) {
            int[] best = null;
            for (int[] p : piece) {
                for (int way = 0; way < TIES.length; way++) {
                    int[] d = TIES[way];
                    for (int n = 1; n < (best == null ? REACH + 1 : best[4]); n++) {
                        int x = p[0] + n * d[0];
                        int y = p[1] + n * d[1];
                        int z = p[2] + n * d[2];
                        if (x < 0 || z < 0 || y < 0 || x >= WINDOW || z >= WINDOW || y >= tall) {
                            break;
                        }
                        int i = index(x, y, z);
                        if (held[i]) {
                            best = new int[]{p[0], p[1], p[2], way, n};
                            break;
                        }
                        if (cells[i] != Cell.NONE) {
                            break;
                        }
                    }
                }
            }
            return best;
        }

        int at(int x, int y, int z) {
            return y < 0 || y >= tall ? Cell.NONE : cells[index(x + AROUND * SIZE, y, z + AROUND * SIZE)];
        }

        boolean isLand(int x, int y, int z) {
            return y + y0 < plan.site().surface(x0 + AROUND * SIZE + x, z0 + AROUND * SIZE + z);
        }

        short[] middle() {
            short[] out = new short[SIZE * SIZE * tall];
            for (int x = 0; x < SIZE; x++) {
                System.arraycopy(cells, index(x + AROUND * SIZE, 0, AROUND * SIZE), out, x * SIZE * tall, SIZE * tall);
            }
            return out;
        }
    }

    /** No water without something beside and below it. */
    private void seal(Window w, short[] out) {
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                for (int y = 0; y < tall; y++) {
                    if (!Cell.isVoid(w.at(x, y, z)) || w.at(x, y, z) == Cell.NONE && w.isLand(x, y, z)) {
                        continue;
                    }
                    int wet = water(w.at(x, y + 1, z)) ? w.at(x, y + 1, z) : water(w.at(x + 1, y, z)) ? w.at(x + 1, y, z)
                            : water(w.at(x - 1, y, z)) ? w.at(x - 1, y, z) : water(w.at(x, y, z + 1)) ? w.at(x, y, z + 1)
                            : water(w.at(x, y, z - 1)) ? w.at(x, y, z - 1) : Cell.NONE;
                    if (wet != Cell.NONE && y0 + y >= plan.site().water(w.x0 + AROUND * SIZE + x, w.z0 + AROUND * SIZE + z)) {
                        out[(x * SIZE + z) * tall + y] = Cell.withRole(wet, BlockRole.BED);
                    }
                }
            }
        }
    }

    private static boolean water(int cell) {
        return Cell.role(cell) == BlockRole.WATER;
    }
}
