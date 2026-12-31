package com.fluctlight.mc.tool;

import com.fluctlight.mc.world.valley.ValleyGrid;
import com.fluctlight.mc.world.valley.ValleyLayout;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.IntStream;

/**
 * Looks at the valley of the two gates without starting the game: follows one ray per pixel through the layout, with
 * average block colours, a low sun and its shadows. Run by {@code gradlew valleyPreview}; the pictures are written to
 * build/preview.
 */
public final class ValleyPreview {
    private static final int WIDE = 1280;
    private static final int TALL = 720;
    private double[] sun = normal(0.1, 0.62, 0.66);
    private static final double FAR = 260.0;

    private static final Map<String, Integer> COLOURS = new HashMap<>();
    private static final TreeSet<String> UNKNOWN = new TreeSet<>();

    static {
        String[] table = {
                "grass_block 7DA14E", "short_grass 86AB55", "fern 6E9449", "dirt 866043", "coarse_dirt 77553B", "podzol 5B3F18", "packed_mud 8E6B4F",
                "clay A0A6B3", "stone 7E7E7E", "andesite 888889", "polished_andesite 848786", "diorite BDBCBD", "polished_diorite C1C1C3",
                "calcite DFE0DC", "smooth_stone 9F9F9F", "stone_bricks 7A7A7A", "chiseled_stone_bricks 787778", "mossy_stone_bricks 737969",
                "mossy_cobblestone 6E765F", "quartz_bricks EBE6E0", "smooth_quartz ECE6DF", "quartz ECE6DF", "quartz_pillar ECE7E0", "chiseled_quartz_block E8E3DA",
                "gold_block F7D33E", "glowstone FFE7A0", "yellow_stained_glass F5DC5A", "yellow_stained_glass_pane F5DC5A", "lantern FFC060",
                "lightning_rod C56F53", "deepslate 505053", "cobbled_deepslate 4D4D51", "polished_deepslate 484849", "deepslate_bricks 474747",
                "cracked_deepslate_bricks 414141", "deepslate_tiles 373738", "deepslate_tile 373738", "cracked_deepslate_tiles 353535", "tuff 6C6D67",
                "blackstone 2A2429", "polished_blackstone 353139", "polished_blackstone_bricks 302B32", "polished_blackstone_brick 302B32",
                "cracked_polished_blackstone_bricks 2C262C", "chiseled_polished_blackstone 36313A", "obsidian 0F0B19", "crying_obsidian 280A46",
                "shroomlight FF9A50", "red_stained_glass E0301C", "red_wool A12722", "red_nether_bricks 460709", "red_nether_brick 460709",
                "crimson_planks 653147", "iron_bars 888B87", "soul_lantern 7FE0E0", "soul_fire 6FE8EC", "soul_soil 4C3A2F",
                "birch_planks C0AF79", "birch C0AF79", "stripped_birch_log C5B076", "birch_log D8D7D2", "birch_leaves 80A755", "hay_block A68A26",
                "water_cauldron 4A494A", "waxed_cut_copper C06C50", "dark_oak_log 3C2E1A", "dark_oak 432B14", "dead_bush 6B4F29", "water 3F6FB8",
                "oxeye_daisy C8CDA0", "azure_bluet B9CBA0", "lily_of_the_valley A9C98C", "figure_white F4F4FF", "figure_black 15131C"};
        for (String line : table) {
            String[] both = line.split(" ");
            COLOURS.put(both[0], Integer.parseInt(both[1], 16));
        }
    }

    private final ValleyGrid grid;
    private final Map<Long, String> figures = new HashMap<>();

    private ValleyPreview(ValleyGrid grid) {
        this.grid = grid;
        // A few people, to see how large it all is
        for (int row = 0; row < 3; row++) {
            for (int z = -9; z <= 9; z += 2) {
                for (int up = 0; up < 2; up++) {
                    figures.put(key(-ValleyLayout.LINE - 2 * row + 2, ValleyLayout.HEIGHT + up, z), "figure_white");
                    figures.put(key(ValleyLayout.LINE + 2 * row - 2, ValleyLayout.HEIGHT + up, z), "figure_black");
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        ValleyPreview view = new ValleyPreview(ValleyLayout.get());
        File folder = new File("build/preview");
        folder.mkdirs();
        String only = args.length > 0 ? args[0] : "";
        view.sun = normal(0.30, 0.55, 0.62);
        view.shoot(only, "whole", folder, 12, 48, 98, 0, 15, 0, 62);
        view.shoot(only, "white", folder, 12, 24, 26, -38, 22, 0, 62);
        view.shoot(only, "stables", folder, -17, 14, 27, -34, 11, 19, 60);
        view.sun = normal(-0.50, 0.60, 0.55);
        view.shoot(only, "black", folder, -12, 22, 26, 38, 18, 0, 58);
        view.shoot(only, "bridge", folder, 2, 5, 34, 0, 9, 0, 62);
        view.shoot(only, "rider", folder, -24, 12, 3, 40, 17, 0, 66);
        if (!UNKNOWN.isEmpty()) {
            System.out.println("No colour for " + UNKNOWN);
        }
    }

    private void shoot(String only, String name, File folder, double x, double y, double z, double tx, double ty, double tz, double angle) throws IOException {
        if (!only.isEmpty() && !only.contains(name)) {
            return;
        }
        double[] ahead = normal(tx - x, ty - y, tz - z);
        double[] right = normal(-ahead[2], 0.0, ahead[0]);
        double[] up = {right[1] * ahead[2] - right[2] * ahead[1], right[2] * ahead[0] - right[0] * ahead[2], right[0] * ahead[1] - right[1] * ahead[0]};
        double scale = Math.tan(Math.toRadians(angle / 2.0)) / (WIDE / 2.0);
        BufferedImage image = new BufferedImage(WIDE, TALL, BufferedImage.TYPE_INT_RGB);
        int[] pixels = new int[WIDE * TALL];
        IntStream.range(0, TALL).parallel().forEach(py -> {
            for (int px = 0; px < WIDE; px++) {
                double a = (px + 0.5 - WIDE / 2.0) * scale;
                double b = (TALL / 2.0 - py - 0.5) * scale;
                double[] d = normal(ahead[0] + right[0] * a + up[0] * b, ahead[1] + right[1] * a + up[1] * b, ahead[2] + right[2] * a + up[2] * b);
                pixels[py * WIDE + px] = colour(new double[]{x + 0.5, y, z + 0.5}, d);
            }
        });
        image.setRGB(0, 0, WIDE, TALL, pixels, 0, WIDE);
        File file = new File(folder, "valley_" + name + ".png");
        ImageIO.write(image, "png", file);
        System.out.println(file.getAbsolutePath());
    }

    private int colour(double[] from, double[] d) {
        double[] sky = {0.62 - 0.25 * d[1], 0.74 - 0.18 * d[1], 0.90};
        Hit hit = cast(from, d, false);
        if (hit == null) {
            return pack(sky);
        }
        String block = ValleyGrid.block(hit.state);
        double[] c = base(block);
        double[] at = {from[0] + d[0] * hit.t, from[1] + d[1] * hit.t, from[2] + d[2] * hit.t};
        if (!glows(block)) {
            double lit = Math.max(0.0, hit.nx * sun[0] + hit.ny * sun[1] + hit.nz * sun[2]);
            double[] off = {at[0] + hit.nx * 1e-3, at[1] + hit.ny * 1e-3, at[2] + hit.nz * 1e-3};
            if (lit > 0.0 && cast(off, sun, true) != null) {
                lit = 0.0;
            }
            double shade = 0.42 + 0.16 * hit.ny + 0.72 * lit;
            // A little unrest, for the texture that is not there
            double grain = 0.95 + 0.1 * (((int) Math.floor(at[0] * 4 + 1e-3) * 31 + (int) Math.floor(at[1] * 4 + 1e-3) * 17 + (int) Math.floor(at[2] * 4 + 1e-3) * 57 & 7) / 7.0);
            for (int i = 0; i < 3; i++) {
                c[i] *= shade * grain;
            }
        }
        double haze = Math.min(0.35, hit.t / FAR * 0.5);
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] * (1.0 - haze) + sky[i] * haze;
        }
        return pack(c);
    }

    private record Hit(double t, double nx, double ny, double nz, String state) {
    }

    private static long key(int x, int y, int z) {
        return (x + 512L) << 40 | (y + 512L) << 20 | z + 512L;
    }

    /** What the world has there: the valley, and flat grass around it. */
    private String at(int x, int y, int z) {
        String figure = figures.get(key(x, y, z));
        if (figure != null) {
            return figure;
        }
        String state = grid.at(x, y, z);
        return state != null ? state : y < 0 ? "grass_block" : ValleyGrid.AIR;
    }

    private Hit cast(double[] o, double[] d, boolean shadow) {
        int[] cell = {(int) Math.floor(o[0]), (int) Math.floor(o[1]), (int) Math.floor(o[2])};
        int[] step = new int[3];
        double[] next = new double[3];
        double[] each = new double[3];
        for (int i = 0; i < 3; i++) {
            step[i] = d[i] > 0 ? 1 : -1;
            each[i] = d[i] == 0.0 ? 1e9 : Math.abs(1.0 / d[i]);
            next[i] = d[i] == 0.0 ? 1e9 : ((d[i] > 0 ? cell[i] + 1 : cell[i]) - o[i]) / d[i];
        }
        double t = 0.0;
        while (t < FAR) {
            if (cell[1] > ValleyGrid.HIGHEST && d[1] >= 0.0) {
                return null;
            }
            if (cell[1] <= ValleyGrid.HIGHEST) {
                String state = at(cell[0], cell[1], cell[2]);
                if (!ValleyGrid.isAir(state) && !(shadow && (ValleyGrid.isPlant(state) || ValleyGrid.isWater(state)))) {
                    Hit hit = inside(state, cell, o, d);
                    if (hit != null) {
                        return hit;
                    }
                }
            }
            int axis = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            t = next[axis];
            next[axis] += each[axis];
            cell[axis] += step[axis];
        }
        return null;
    }

    private static Hit inside(String state, int[] cell, double[] o, double[] d) {
        Hit best = null;
        for (double[] box : boxes(state)) {
            double near = -1e9;
            double far = 1e9;
            int axis = 1;
            for (int i = 0; i < 3; i++) {
                double a = (cell[i] + box[i] - o[i]) / (d[i] == 0.0 ? 1e-12 : d[i]);
                double b = (cell[i] + box[i + 3] - o[i]) / (d[i] == 0.0 ? 1e-12 : d[i]);
                if (Math.min(a, b) > near) {
                    near = Math.min(a, b);
                    axis = i;
                }
                far = Math.min(far, Math.max(a, b));
            }
            if (near <= far && near > 0.0 && (best == null || near < best.t)) {
                double s = d[axis] > 0 ? -1 : 1;
                best = new Hit(near, axis == 0 ? s : 0, axis == 1 ? s : 0, axis == 2 ? s : 0, state);
            }
        }
        return best;
    }

    private static final double[][] CUBE = {{0, 0, 0, 1, 1, 1}};

    private static double[][] boxes(String state) {
        String b = ValleyGrid.block(state);
        if (b.startsWith("figure")) {
            return new double[][]{{0.2, 0, 0.2, 0.8, 0.9, 0.8}};
        }
        if (b.endsWith("_slab") && !state.contains("type=double")) {
            return state.contains("type=top") ? new double[][]{{0, 0.5, 0, 1, 1, 1}} : new double[][]{{0, 0, 0, 1, 0.5, 1}};
        }
        if (b.endsWith("_stairs")) {
            boolean top = state.contains("half=top");
            double[] flat = top ? new double[]{0, 0.5, 0, 1, 1, 1} : new double[]{0, 0, 0, 1, 0.5, 1};
            double lo = top ? 0 : 0.5;
            double[] back = state.contains("facing=east") ? new double[]{0.5, lo, 0, 1, lo + 0.5, 1}
                    : state.contains("facing=west") ? new double[]{0, lo, 0, 0.5, lo + 0.5, 1}
                    : state.contains("facing=south") ? new double[]{0, lo, 0.5, 1, lo + 0.5, 1} : new double[]{0, lo, 0, 1, lo + 0.5, 0.5};
            return new double[][]{flat, back};
        }
        if (ValleyGrid.isPlant(state)) {
            return new double[][]{{0.35, 0, 0.35, 0.65, 0.6, 0.65}};
        }
        if (b.equals("lantern") || b.equals("soul_lantern")) {
            return new double[][]{{0.3, 0, 0.3, 0.7, 0.55, 0.7}, {0.46, 0.55, 0.46, 0.54, 1, 0.54}};
        }
        if (b.endsWith("_rod")) {
            return new double[][]{{0.42, 0, 0.42, 0.58, 1, 0.58}};
        }
        if (b.endsWith("_gate")) {
            return new double[][]{{0.42, 0.3, 0, 0.58, 0.95, 1}};
        }
        boolean wall = b.endsWith("_wall");
        if (wall || b.endsWith("_fence") || b.endsWith("_bars") || b.endsWith("_pane")) {
            double r = wall ? 0.25 : b.endsWith("_fence") ? 0.125 : 0.06;
            double a = wall ? 0.19 : r / 1.5;
            double h = wall && !state.contains("tall") ? 0.875 : 1.0;
            boolean post = !wall || state.contains("up=true");
            return new double[][]{post ? new double[]{0.5 - r, 0, 0.5 - r, 0.5 + r, 1, 0.5 + r} : new double[6],
                    held(state, "north") ? new double[]{0.5 - a, 0, 0, 0.5 + a, h, 0.5} : new double[6],
                    held(state, "south") ? new double[]{0.5 - a, 0, 0.5, 0.5 + a, h, 1} : new double[6],
                    held(state, "west") ? new double[]{0, 0, 0.5 - a, 0.5, h, 0.5 + a} : new double[6],
                    held(state, "east") ? new double[]{0.5, 0, 0.5 - a, 1, h, 0.5 + a} : new double[6]};
        }
        return CUBE;
    }

    private static boolean held(String state, String side) {
        return state.contains(side + "=true") || state.contains(side + "=low") || state.contains(side + "=tall");
    }

    private static boolean glows(String block) {
        return block.equals("glowstone") || block.equals("shroomlight") || block.equals("soul_fire") || block.endsWith("lantern")
                || block.equals("red_stained_glass") || block.startsWith("yellow_stained");
    }

    private static double[] base(String block) {
        Integer rgb = COLOURS.get(block);
        if (rgb == null) {
            String root = block.replaceAll("_(slab|stairs|wall|fence|fence_gate)$", "");
            rgb = COLOURS.getOrDefault(root, COLOURS.get(root + "s"));
        }
        if (rgb == null) {
            synchronized (UNKNOWN) {
                UNKNOWN.add(block);
            }
            rgb = 0xFF00FF;
        }
        return new double[]{(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
    }

    private static int pack(double[] c) {
        int out = 0;
        for (double v : c) {
            out = out << 8 | (int) (255.0 * Math.max(0.0, Math.min(1.0, v)));
        }
        return out;
    }

    private static double[] normal(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }
}
