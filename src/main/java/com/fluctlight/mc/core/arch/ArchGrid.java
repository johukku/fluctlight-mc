package com.fluctlight.mc.core.arch;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** A whole building in memory, put together from its chunks. */
public final class ArchGrid implements Voxels {
    private final Box box;
    private final int wide;
    private final int tall;
    private final int deep;
    private final short[] cells;

    private ArchGrid(Box box) {
        this.box = box;
        wide = box.width();
        tall = box.height();
        deep = box.depth();
        cells = new short[wide * tall * deep];
    }

    /** All chunks a blueprint touches, by rows. */
    public static List<int[]> chunksOf(ArchBlueprint plan) {
        List<int[]> out = new ArrayList<>();
        Box b = plan.bounds();
        for (int cx = Math.floorDiv(b.x0(), 16); cx <= Math.floorDiv(b.x1() - 1, 16); cx++) {
            for (int cz = Math.floorDiv(b.z0(), 16); cz <= Math.floorDiv(b.z1() - 1, 16); cz++) {
                out.add(new int[]{cx, cz});
            }
        }
        return out;
    }

    /** Built one chunk after the other in the given order, or by many at once. */
    public static ArchGrid build(ArchBlueprint plan, List<int[]> order, boolean together) {
        ArchGrid grid = new ArchGrid(plan.bounds());
        ArchCompiler compiler = new ArchCompiler(plan);
        IntStream all = IntStream.range(0, order.size());
        (together ? all.parallel() : all).forEach(i -> grid.take(compiler.chunk(order.get(i)[0], order.get(i)[1])));
        return grid;
    }

    public static ArchGrid build(ArchBlueprint plan) {
        return build(plan, chunksOf(plan), true);
    }

    private void take(ArchChunk c) {
        int wx = c.chunkX() * 16;
        int wz = c.chunkZ() * 16;
        for (int x = Math.max(wx, box.x0()); x < Math.min(wx + 16, box.x1()); x++) {
            for (int z = Math.max(wz, box.z0()); z < Math.min(wz + 16, box.z1()); z++) {
                System.arraycopy(c.cells(), ((x - wx) * 16 + z - wz) * tall, cells, index(x, box.y0(), z), tall);
            }
        }
    }

    private int index(int x, int y, int z) {
        return ((x - box.x0()) * deep + z - box.z0()) * tall + y - box.y0();
    }

    public int cell(int x, int y, int z) {
        return box.contains(x, y, z) ? cells[index(x, y, z)] : Cell.NONE;
    }

    public long count() {
        long n = 0;
        for (short c : cells) {
            n += Cell.isVoid(c) ? 0 : 1;
        }
        return n;
    }

    @Override
    public Box bounds() {
        return box;
    }

    @Override
    public Body body(int x, int y, int z) {
        return bodyOf(cell(x, y, z));
    }

    static Body bodyOf(int cell) {
        if (Cell.isVoid(cell)) {
            return Body.AIR;
        }
        return switch (Cell.role(cell).kind()) {
            case LIQUID -> Body.WATER;
            case THIN -> Body.THIN;
            default -> switch (Cell.shape(cell)) {
                case FULL, AXIS_X, AXIS_Y, AXIS_Z, SLAB_TOP, EAVE_NORTH, EAVE_EAST, EAVE_SOUTH, EAVE_WEST -> Body.FULL;
                case THIN_X, THIN_Z -> Body.THIN;
                default -> Body.STEP;
            };
        };
    }

    @Override
    public int stone(int x, int y, int z) {
        int cell = cell(x, y, z);
        return Cell.isVoid(cell) ? 0 : Cell.role(cell).ordinal() * 4 + Cell.style(cell).ordinal() + 1;
    }

    @Override
    public boolean isAccent(int x, int y, int z) {
        BlockRole role = Cell.role(cell(x, y, z));
        return role == BlockRole.ACCENT || role == BlockRole.LAMP;
    }

    @Override
    public boolean isHue(int x, int y, int z) {
        return Cell.role(cell(x, y, z)).isHue();
    }

    @Override
    public boolean isGlass(int x, int y, int z) {
        return Cell.role(cell(x, y, z)).isGlass();
    }

    @Override
    public boolean isHot(int x, int y, int z) {
        return Cell.role(cell(x, y, z)) == BlockRole.MOLTEN;
    }

    @Override
    public boolean isWay(int x, int y, int z) {
        return Cell.role(cell(x, y, z)).isPaving();
    }

    @Override
    public boolean isDugOut(int x, int y, int z) {
        return cell(x, y, z) == Cell.CLEAR;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ArchGrid g && g.box.equals(box) && java.util.Arrays.equals(g.cells, cells);
    }

    @Override
    public int hashCode() {
        return java.util.Arrays.hashCode(cells);
    }
}
