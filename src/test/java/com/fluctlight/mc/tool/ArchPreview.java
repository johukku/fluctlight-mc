package com.fluctlight.mc.tool;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchChunk;
import com.fluctlight.mc.core.arch.ArchCompiler;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.frontier.FrontierPlan;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.world.arch.FixtureTable;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Site;
import com.fluctlight.mc.core.arch.VoxelRay;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import com.fluctlight.mc.core.village.SpoolVillage;
import com.fluctlight.mc.core.legion.BattlePlan;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.world.arch.StoneTable;
import com.fluctlight.mc.world.valley.ValleyGrid;
import com.fluctlight.mc.world.valley.ValleyLayout;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

/**
 * Looks at the great buildings without starting the game, from where somebody could stand: eye height of a person or of
 * a rider, never from the air. One ray per quarter of a pixel, the textures of the game, a low sun with shadows, or the
 * night with every lamp there is, or rain. Run by {@code gradlew archPreview}; the pictures are written to
 * build/preview/arch. Arguments name the pictures that are wanted, all of them if there are none.
 */
public final class ArchPreview {
    /** {@code -Darch.draft=true}: a quarter of the size, for somebody who is still trying things out. */
    private static final boolean DRAFT = Boolean.getBoolean("arch.draft");
    private static final int WIDE = DRAFT ? 800 : 1280;
    private static final int TALL = DRAFT ? 450 : 720;
    private static final int RAYS = DRAFT ? 1 : 4;
    private static final double SIGHT = 70.0;
    private static final double ON_FOOT = 1.62;
    private static final double MOUNTED = 2.6;
    private static final Set<String> UNKNOWN = new TreeSet<>();
    private static final Map<String, int[]> TEXTURES = new ConcurrentHashMap<>();
    private static final int[] MISSING = new int[0];
    private static final Map<String, Integer> PLAIN = Map.of("figure_white", 0xE9E6DA, "figure_black", 0x1D1B22, "figure_gold", 0xD9B043, "figure_red", 0x9E2A22,
            "horse_white", 0xCFC6B4, "horse_black", 0x3A322E, "grass_land", 0x6F8F4A, "rock_land", 0x77736B, "gravel_land", 0x8F867A, "water", 0x3C6488);

    enum Weather {
        MORNING, NIGHT, RAIN
    }

    /** What stands at a place: the name of a block state, or null for air. */
    interface World {
        String at(int x, int y, int z);

        int surface(int x, int z);

        int water(int x, int z);

        /** Nothing but land outside of this. */
        Box box();
    }

    /** x0 y0 z0 x1 y1 z1 */
    private record Figure(double[] box, String colour) {
    }

    private final World world;
    private final Map<Long, List<Figure>> figures = new HashMap<>();
    private final BitSet crowd = new BitSet();
    /** Somebody stands outside of the building. */
    private boolean strayed;
    private byte[] light;
    private double[] sun = normal(0.45, 0.55, 0.70);
    private Weather weather = Weather.MORNING;
    /** How far anybody sees: the twelve chunks of an ordinary game, or as good as for ever. */
    private double seen = 900.0;

    /** One bit for every cube of eight blocks a side that has anything in it, and one for every block. */
    private final BitSet coarse = new BitSet();
    private final BitSet fine = new BitSet();
    private final Box near;
    private final int nearTall;

    ArchPreview(World world) {
        this.world = world;
        Box b = world.box();
        near = new Box(Math.floorDiv(b.x0(), 8) * 8, Math.floorDiv(b.y0(), 8) * 8, Math.floorDiv(b.z0(), 8) * 8, Math.floorDiv(b.x1() + 7, 8) * 8,
                Math.floorDiv(b.y1() + 7, 8) * 8, Math.floorDiv(b.z1() + 7, 8) * 8);
        nearTall = near.height();
        for (int x = near.x0(); x < near.x1(); x++) {
            for (int z = near.z0(); z < near.z1(); z++) {
                for (int y = near.y0(); y < near.y1(); y++) {
                    if (world.at(x, y, z) != null) {
                        fine.set(bit(x, y, z));
                        coarse.set(brick(x, y, z));
                    }
                }
            }
        }
    }

    private int bit(int x, int y, int z) {
        return ((x - near.x0()) * near.depth() + z - near.z0()) * nearTall + y - near.y0();
    }

    private int brick(int x, int y, int z) {
        return ((x - near.x0() >> 3) * (near.depth() >> 3) + (z - near.z0() >> 3)) * (nearTall >> 3) + (y - near.y0() >> 3);
    }

    private boolean isAir(int x, int y, int z) {
        return near.contains(x, y, z) ? !fine.get(bit(x, y, z)) : y >= world.surface(x, z);
    }

    // ---- Which pictures there are ---------------------------------------------------------------------

    public static void main(String[] args) throws IOException {
        File folder = new File("build/preview/arch");
        folder.mkdirs();
        Shots shots = new Shots(folder, args);
        for (ArchBlueprint plan : plans()) {
            if (shots.wants(plan.name())) {
                shots.of(plan);
            }
        }
        for (String region : List.of("FrontierWest", "FrontierGate", "FrontierGorge", "FrontierEast")) {
            if (only(args, region)) {
                shots.frontier(region);
            }
        }
        if (shots.wants("Legacy")) {
            shots.legacy();
        }
        if (!UNKNOWN.isEmpty()) {
            System.out.println("No colour for " + UNKNOWN);
        }
    }

    /** These are large: only for somebody who has asked. */
    private static boolean only(String[] args, String region) {
        return java.util.Arrays.stream(args).anyMatch(a -> a.split(":")[0].equals(region));
    }

    private static List<ArchBlueprint> plans() {
        List<ArchBlueprint> all = new ArrayList<>(MonumentalKit.all());
        all.add(SpoolVillage.draw());
        return all;
    }

    private record Shots(File folder, String[] only) {
        boolean wants(String name) {
            if (only.length == 0) {
                return true;
            }
            for (String o : only) {
                if (name.startsWith(o.split(":")[0])) {
                    return true;
                }
            }
            return false;
        }

        private boolean wantsShot(String name, String shot) {
            boolean named = false;
            for (String o : only) {
                String[] both = o.split(":");
                if (name.startsWith(both[0]) && both.length > 1) {
                    named = true;
                    if (both[1].equals(shot)) {
                        return true;
                    }
                }
            }
            return !named;
        }

        void of(ArchBlueprint plan) throws IOException {
            ArchPreview p = new ArchPreview(worldOf(plan));
            Views.stage(plan.name(), p);
            for (Views.View v : Views.of(plan.name())) {
                if (wantsShot(plan.name(), v.name())) {
                    p.weather = v.weather();
                    p.sun = v.sun();
                    p.shoot(new File(folder, plan.name() + "_" + v.name() + ".png"), v.eye(), v.look(), v.sight());
                }
            }
        }

        /** Everything at once, as it stands in the world, and no farther than twelve chunks. */
        void frontier(String region) throws IOException {
            ArchPreview p = new ArchPreview(worldOf(switch (region) {
                case "FrontierWest" -> new Box(-576, 48, -416, -272, 336, -176);
                case "FrontierGorge" -> new Box(-208, 48, -160, 208, 336, 160);
                case "FrontierGate" -> new Box(-576, 48, -192, -304, 336, 64);
                default -> new Box(336, 48, -176, 624, 336, 64);
            }));
            p.seen = 192.0;
            Views.stage(region, p);
            for (Views.View v : Views.of(region)) {
                if (wantsShot(region, v.name())) {
                    p.weather = v.weather();
                    p.sun = v.sun();
                    p.shoot(new File(folder, region + "_" + v.name() + ".png"), v.eye(), v.look(), v.sight());
                }
            }
        }

        void legacy() throws IOException {
            of(new ArchPreview(worldOf(ValleyLayout.get())));
        }

        private void of(ArchPreview p) throws IOException {
            Views.stage("LegacyValleyLayout", p);
            for (Views.View v : Views.of("LegacyValleyLayout")) {
                if (wantsShot("Legacy", v.name())) {
                    p.weather = v.weather();
                    p.sun = v.sun();
                    p.shoot(new File(folder, "LegacyValleyLayout_" + v.name() + ".png"), v.eye(), v.look(), v.sight());
                }
            }
        }
    }

    static World worldOf(ArchBlueprint plan) {
        ArchGrid grid = ArchGrid.build(plan);
        Site site = plan.site();
        boolean gate = plan.name().endsWith("GrandGate");
        Map<Integer, String> names = new ConcurrentHashMap<>();
        Map<Long, String> set = new HashMap<>();
        for (Fixture f : plan.fixtures()) {
            FixtureTable.of(f).forEach(p -> set.put(key(f.x() + p.dx(), f.y() + p.dy(), f.z() + p.dz()), p.state()));
        }
        return new World() {
            @Override
            public String at(int x, int y, int z) {
                String fixture = set.get(key(x, y, z));
                if (fixture != null) {
                    return fixture;
                }
                int cell = grid.cell(x, y, z);
                if (cell != 0) {
                    String name = names.computeIfAbsent(cell, StoneTable::state);
                    return name.equals("air") ? null : name;
                }
                return y < site.surface(x, z) ? gate && y == -1 && x >= -24 && x < 24 ? "gravel_land" : land(site, x, y, z) : y < site.water(x, z) ? "water" : null;
            }

            @Override
            public int surface(int x, int z) {
                return Math.max(site.surface(x, z), site.water(x, z));
            }

            @Override
            public int water(int x, int z) {
                return site.water(x, z);
            }

            @Override
            public Box box() {
                return plan.bounds();
            }
        };
    }

    private static World worldOf(Box region) {
        FrontierPlan plan = FrontierPlan.get();
        Site site = plan.ground();
        short[] cells = new short[region.width() * region.height() * region.depth()];
        List<ArchCompiler> compilers = plan.works().stream().map(ArchCompiler::new).toList();
        IntStream.range(region.x0() >> 4, region.x1() >> 4).parallel().forEach(cx -> {
            for (int cz = region.z0() >> 4; cz < region.z1() >> 4; cz++) {
                for (ArchCompiler c : compilers) {
                    Box b = c.plan().bounds();
                    if (cx * 16 >= b.x1() || cx * 16 + 16 <= b.x0() || cz * 16 >= b.z1() || cz * 16 + 16 <= b.z0()) {
                        continue;
                    }
                    ArchChunk chunk = c.chunk(cx, cz);
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            for (int y = Math.max(region.y0(), b.y0()); y < Math.min(region.y1(), b.y1()); y++) {
                                int cell = chunk.cell(x, y, z);
                                if (cell != 0) {
                                    cells[((cx * 16 + x - region.x0()) * region.depth() + cz * 16 + z - region.z0()) * region.height() + y - region.y0()] = (short) cell;
                                }
                            }
                        }
                    }
                }
            }
        });
        Map<Integer, String> names = new ConcurrentHashMap<>();
        Map<Long, String> set = new HashMap<>();
        for (ArchBlueprint w : plan.works()) {
            for (Fixture f : w.fixtures()) {
                if (region.contains(f.x(), f.y(), f.z())) {
                    FixtureTable.of(f).forEach(q -> set.put(key(f.x() + q.dx(), f.y() + q.dy(), f.z() + q.dz()), q.state()));
                }
            }
        }
        return new World() {
            @Override
            public String at(int x, int y, int z) {
                String fixture = set.get(key(x, y, z));
                if (fixture != null) {
                    return fixture;
                }
                int cell = region.contains(x, y, z) ? cells[((x - region.x0()) * region.depth() + z - region.z0()) * region.height() + y - region.y0()] : 0;
                if (cell != 0) {
                    String name = names.computeIfAbsent(cell, StoneTable::state);
                    return name.equals("air") ? null : name;
                }
                return y < site.surface(x, z) ? land(site, x, y, z) : y < site.water(x, z) ? "water" : null;
            }

            @Override
            public int surface(int x, int z) {
                return Math.max(site.surface(x, z), site.water(x, z));
            }

            @Override
            public int water(int x, int z) {
                return site.water(x, z);
            }

            @Override
            public Box box() {
                return region;
            }
        };
    }

    private static String land(Site site, int x, int y, int z) {
        int s = site.surface(x, z);
        int drop = Math.max(Math.max(s - site.surface(x + 1, z), s - site.surface(x - 1, z)), Math.max(s - site.surface(x, z + 1), s - site.surface(x, z - 1)));
        return site.water(x, z) > s ? "gravel_land" : y < s - 2 || drop >= 2 ? "rock_land" : "grass_land";
    }

    private static World worldOf(ValleyGrid grid) {
        return new World() {
            @Override
            public String at(int x, int y, int z) {
                String state = grid.at(x, y, z);
                return state == null ? y < 0 ? "grass_land" : null : ValleyGrid.isAir(state) ? null : state;
            }

            @Override
            public int surface(int x, int z) {
                return 0;
            }

            @Override
            public int water(int x, int z) {
                return Integer.MIN_VALUE;
            }

            @Override
            public Box box() {
                return new Box(-ValleyGrid.HALF, ValleyGrid.LOWEST, -ValleyGrid.HALF, ValleyGrid.HALF + 1, ValleyGrid.HIGHEST + 1, ValleyGrid.HALF + 1);
            }
        };
    }

    // ---- People ---------------------------------------------------------------------------------------

    private void put(double x0, double y0, double z0, double x1, double y1, double z1, String colour) {
        Figure f = new Figure(new double[]{x0, y0, z0, x1, y1, z1}, colour);
        for (int x = (int) Math.floor(x0); x <= (int) Math.floor(x1); x++) {
            for (int y = (int) Math.floor(y0); y <= (int) Math.floor(y1); y++) {
                for (int z = (int) Math.floor(z0); z <= (int) Math.floor(z1); z++) {
                    figures.computeIfAbsent(key(x, y, z), k -> new ArrayList<>()).add(f);
                    if (near.contains(x, y, z)) {
                        crowd.set(bit(x, y, z));
                    } else {
                        strayed = true;
                    }
                }
            }
        }
    }

    /** 1.8 blocks tall, as everybody is. */
    void person(double x, double y, double z, boolean white) {
        String body = white ? "figure_white" : "figure_black";
        put(x - 0.16, y, z - 0.14, x + 0.16, y + 0.75, z + 0.14, body);
        put(x - 0.30, y + 0.75, z - 0.18, x + 0.30, y + 1.45, z + 0.18, body);
        put(x - 0.20, y + 1.45, z - 0.20, x + 0.20, y + 1.85, z + 0.20, white ? "figure_gold" : "figure_red");
    }

    void rider(double x, double y, double z, double fx, double fz, boolean white) {
        double lx = Math.abs(fx) > Math.abs(fz) ? 0.95 : 0.32;
        double lz = Math.abs(fx) > Math.abs(fz) ? 0.32 : 0.95;
        String horse = white ? "horse_white" : "horse_black";
        put(x - lx, y + 0.75, z - lz, x + lx, y + 1.5, z + lz, horse);
        put(x - lx, y, z - lz, x - lx + 0.25, y + 0.75, z - lz + 0.25, horse);
        put(x + lx - 0.25, y, z + lz - 0.25, x + lx, y + 0.75, z + lz, horse);
        double hx = x + Math.signum(fx) * lx * (lx > lz ? 1 : 0);
        double hz = z + Math.signum(fz) * lz * (lz > lx ? 1 : 0);
        put(hx - 0.18, y + 1.3, hz - 0.18, hx + 0.18, y + 2.1, hz + 0.18, horse);
        person(x, y + 1.0, z, white);
    }

    /** One side of a real battle, as the muster would place it. */
    void army(NationId nation, int soldiers, int abreast, double x, double y, double z, double fx, double fz) {
        boolean white = nation == NationId.CANDELIS;
        for (BattlePlan.Squad squad : BattlePlan.of(nation, soldiers, abreast)) {
            for (BattlePlan.Post post : squad.posts()) {
                double px = x + fx * post.forward() - fz * post.side();
                double pz = z + fz * post.forward() + fx * post.side();
                if (isRider(post.arm())) {
                    rider(px, y, pz, fx, fz, white);
                } else {
                    person(px, y, pz, white);
                }
            }
        }
    }

    private static boolean isRider(LegionClass arm) {
        return arm.mounted();
    }

    // ---- Light ----------------------------------------------------------------------------------------

    private static boolean glows(String block) {
        return block.endsWith("froglight") || block.equals("shroomlight") || block.equals("glowstone") || block.endsWith("lantern") || block.equals("soul_fire")
                || block.equals("sea_lantern") || block.equals("magma_block") || block.equals("wall_torch") || block.equals("campfire") || block.contains("candle");
    }

    /** As in the game: fifteen at the lamp, one less for every block. */
    private void kindle() {
        Box b = world.box().grow(16);
        int wide = b.width();
        int deep = b.depth();
        int tall = b.height() + 16;
        light = new byte[wide * deep * tall];
        ArrayDeque<int[]> open = new ArrayDeque<>();
        Box own = world.box();
        for (int x = own.x0(); x < own.x1(); x++) {
            for (int z = own.z0(); z < own.z1(); z++) {
                for (int y = own.y0(); y < own.y1(); y++) {
                    String s = world.at(x, y, z);
                    if (s != null && glows(block(s))) {
                        light[lightIndex(b, x, y, z, deep, tall)] = 15;
                        open.add(new int[]{x, y, z});
                    }
                }
            }
        }
        while (!open.isEmpty()) {
            int[] at = open.poll();
            int l = light[lightIndex(b, at[0], at[1], at[2], deep, tall)];
            for (int i = 0; i < 6 && l > 1; i++) {
                int x = at[0] + (i == 0 ? 1 : i == 1 ? -1 : 0);
                int y = at[1] + (i == 2 ? 1 : i == 3 ? -1 : 0);
                int z = at[2] + (i == 4 ? 1 : i == 5 ? -1 : 0);
                if (x < b.x0() || x >= b.x1() || z < b.z0() || z >= b.z1() || y < b.y0() || y >= b.y0() + tall) {
                    continue;
                }
                int n = lightIndex(b, x, y, z, deep, tall);
                if (light[n] < l - 1) {
                    String s = world.at(x, y, z);
                    light[n] = (byte) (l - 1);
                    if (s == null || boxes(s) != CUBE || s.contains("glass")) {
                        open.add(new int[]{x, y, z});
                    }
                }
            }
        }
    }

    private static int lightIndex(Box b, int x, int y, int z, int deep, int tall) {
        return ((x - b.x0()) * deep + z - b.z0()) * tall + y - b.y0();
    }

    private double lampAt(int x, int y, int z) {
        Box b = world.box().grow(16);
        int tall = b.height() + 16;
        if (x < b.x0() || x >= b.x1() || z < b.z0() || z >= b.z1() || y < b.y0() || y >= b.y0() + tall) {
            return 0.0;
        }
        return Math.pow(0.84, 15 - light[lightIndex(b, x, y, z, b.depth(), tall)]) - 0.073;
    }

    // ---- One picture ----------------------------------------------------------------------------------

    /** One picture, in the weather and by the sun that are wanted. */
    void shoot(File file, double[] eye, double[] look, double sight, Weather weather, double[] sun) throws IOException {
        this.weather = weather;
        this.sun = normal(sun[0], sun[1], sun[2]);
        shoot(file, eye, look, sight);
    }

    private void shoot(File file, double[] eye, double[] look, double sight) throws IOException {
        if (light == null) {
            kindle();
        }
        double[] ahead = normal(look[0] - eye[0], look[1] - eye[1], look[2] - eye[2]);
        double[] right = normal(-ahead[2], 0.0, ahead[0]);
        double[] up = {right[1] * ahead[2] - right[2] * ahead[1], right[2] * ahead[0] - right[0] * ahead[2], right[0] * ahead[1] - right[1] * ahead[0]};
        double scale = Math.tan(Math.toRadians(sight / 2.0)) / (TALL / 2.0);
        int[] pixels = new int[WIDE * TALL];
        IntStream.range(0, TALL).parallel().forEach(py -> {
            double[] sum = new double[3];
            for (int px = 0; px < WIDE; px++) {
                sum[0] = sum[1] = sum[2] = 0.0;
                for (int s = 0; s < RAYS; s++) {
                    double a = (px + (RAYS == 1 ? 0.5 : s % 2 == 0 ? 0.25 : 0.75) - WIDE / 2.0) * scale;
                    double b = (TALL / 2.0 - py - (RAYS == 1 ? 0.5 : s < 2 ? 0.25 : 0.75)) * scale;
                    double[] d = normal(ahead[0] + right[0] * a + up[0] * b, ahead[1] + right[1] * a + up[1] * b, ahead[2] + right[2] * a + up[2] * b);
                    double[] c = colour(eye, d, scale);
                    for (int i = 0; i < 3; i++) {
                        sum[i] += Math.min(1.0, c[i]) / RAYS;
                    }
                }
                if (weather == Weather.RAIN) {
                    rain(px, py, sum);
                }
                pixels[py * WIDE + px] = pack(sum);
            }
        });
        BufferedImage image = new BufferedImage(WIDE, TALL, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, WIDE, TALL, pixels, 0, WIDE);
        ImageIO.write(image, "png", file);
        System.out.println(file.getPath());
    }

    private static void rain(int px, int py, double[] c) {
        int lane = (px * 7 + py) / 9;
        long h = lane * 73428767L ^ ((py + lane * 37L) / 46) * 9122569L;
        h = (h ^ h >>> 13) * 0x5DEECE66DL;
        if ((h >>> 24 & 63) == 0 && Math.floorMod(py + lane * 37, 46) < 30) {
            for (int i = 0; i < 3; i++) {
                c[i] = c[i] * 0.85 + 0.10;
            }
        }
    }

    private double[] sky(double[] d) {
        double h = Math.max(0.0, d[1]);
        return switch (weather) {
            case MORNING -> new double[]{0.78 - 0.42 * h, 0.83 - 0.28 * h, 0.90 - 0.06 * h};
            case NIGHT -> new double[]{0.050 - 0.03 * h, 0.060 - 0.03 * h, 0.105 - 0.03 * h};
            case RAIN -> new double[]{0.47 - 0.12 * h, 0.50 - 0.12 * h, 0.54 - 0.11 * h};
        };
    }

    private double[] colour(double[] eye, double[] d, double pixel) {
        return colour(eye, d, pixel, 0.0, 3);
    }

    /** @param gone so far the ray has come already, through windows */
    private double[] colour(double[] eye, double[] d, double pixel, double gone, int panes) {
        double[] sky = sky(d);
        Hit hit = cast(eye, d, Math.min(900.0, seen) - gone, false);
        if (hit == null) {
            return sky;
        }
        double[] at = {eye[0] + d[0] * hit.t, eye[1] + d[1] * hit.t, eye[2] + d[2] * hit.t};
        String block = block(hit.state);
        double[] c = texture(block, at, hit, (hit.t + gone) * pixel);
        if (panes > 0 && block.contains("glass")) {
            double[] through = {at[0] + d[0] * 1.01, at[1] + d[1] * 1.01, at[2] + d[2] * 1.01};
            double[] behind = colour(through, d, pixel, gone + hit.t + 1.01, panes - 1);
            double clear = block.contains("stained") ? 0.75 : 0.95;
            double film = weather == Weather.NIGHT ? 0.03 : 0.22;
            double[] tint = block.contains("stained") ? c : new double[]{1.0, 1.0, 1.0};
            for (int i = 0; i < 3; i++) {
                c[i] = behind[i] * clear * (0.25 + 1.1 * tint[i]) + c[i] * film;
            }
            return c;
        }
        int ax = (int) Math.floor(at[0] + hit.n[0] * 0.01);
        int ay = (int) Math.floor(at[1] + hit.n[1] * 0.01);
        int az = (int) Math.floor(at[2] + hit.n[2] * 0.01);
        boolean glows = glows(block);
        double open = glows ? 1.0 : corners(at, hit, ax, ay, az);
        double lit = 0.0;
        if (weather == Weather.MORNING && !glows) {
            lit = Math.max(0.0, hit.n[0] * sun[0] + hit.n[1] * sun[1] + hit.n[2] * sun[2]);
            if (lit > 0.0) {
                double[] off = {at[0] + hit.n[0] * 2e-3, at[1] + hit.n[1] * 2e-3, at[2] + hit.n[2] * 2e-3};
                lit = cast(off, sun, 420.0, true) != null ? 0.0 : lit;
            }
        }
        double side = 0.90 + 0.10 * hit.n[1] - 0.06 * Math.abs(hit.n[0]);
        // How much of the sky is above: straight up and slanting out of the wall
        double roof = glows ? 1.0 : skyAbove(at, hit);
        double r;
        double g;
        double b;
        if (glows) {
            double f = weather == Weather.NIGHT ? 1.25 : 1.05;
            r = g = b = f;
        } else if (weather == Weather.NIGHT) {
            double lamp = lampAt(ax, ay, az);
            double moon = 0.17 * side * (0.45 + 0.55 * roof);
            r = open * (moon * 0.85 + 1.15 * lamp);
            g = open * (moon * 0.95 + 0.88 * lamp);
            b = open * (moon * 1.35 + 0.52 * lamp);
        } else {
            double ambient = (weather == Weather.RAIN ? 0.74 : 0.50) * side * (0.35 + 0.65 * roof);
            double lamp = lampAt(ax, ay, az) * (1.0 - 0.8 * roof);
            r = open * (ambient * 0.94 + 0.92 * lit + 0.70 * lamp);
            g = open * (ambient * 0.98 + 0.84 * lit + 0.55 * lamp);
            b = open * (ambient * 1.08 + 0.70 * lit + 0.33 * lamp);
        }
        c[0] *= r;
        c[1] *= g;
        c[2] *= b;
        double haze = seen < 900.0 ? Math.max(0.0, Math.min(1.0, (hit.t + gone - 0.66 * seen) / (0.34 * seen)))
                : 1.0 - Math.exp(-(hit.t + gone) / (weather == Weather.RAIN ? 420.0 : 1500.0));
        double[] far = sky(new double[]{d[0], 0.0, d[2]});
        for (int i = 0; i < 3; i++) {
            c[i] = c[i] * (1.0 - haze) + far[i] * haze;
        }
        return c;
    }

    private double skyAbove(double[] at, Hit hit) {
        int free = 0;
        double[][] ways = {{hit.n[0] * 0.5, 1.0, hit.n[2] * 0.5}, {hit.n[0] * 1.5 + hit.n[2] * 0.6, 1.0, hit.n[2] * 1.5 + hit.n[0] * 0.6},
                {hit.n[0] * 1.5 - hit.n[2] * 0.6, 1.0, hit.n[2] * 1.5 - hit.n[0] * 0.6}};
        double[] off = {at[0] + hit.n[0] * 2e-3, at[1] + Math.max(hit.n[1], 0.0) * 2e-3, at[2] + hit.n[2] * 2e-3};
        if (hit.n[1] < 0) {
            return 0.15;
        }
        for (double[] w : ways) {
            free += cast(off, normal(w[0], w[1], w[2]), 110.0, true) == null ? 1 : 0;
        }
        return free / 3.0;
    }

    /** Darker in corners, as the game draws it. */
    private double corners(double[] at, Hit hit, int ax, int ay, int az) {
        int axis = hit.n[0] != 0 ? 0 : hit.n[1] != 0 ? 1 : 2;
        double fu = axis == 0 ? at[2] - Math.floor(at[2]) : at[0] - Math.floor(at[0]);
        double fv = axis == 1 ? at[2] - Math.floor(at[2]) : at[1] - Math.floor(at[1]);
        double dark = 0.0;
        for (int i = 0; i < 4; i++) {
            int su = (i & 1) == 0 ? -1 : 1;
            int sv = (i & 2) == 0 ? -1 : 1;
            double weight = (su < 0 ? 1.0 - fu : fu) * (sv < 0 ? 1.0 - fv : fv);
            boolean one = axis == 0 ? solid(ax, ay, az + su) : solid(ax + su, ay, az);
            boolean two = axis == 1 ? solid(ax, ay, az + sv) : solid(ax, ay + sv, az);
            boolean both = one && two || (axis == 0 ? solid(ax, ay + sv, az + su) : axis == 1 ? solid(ax + su, ay, az + sv) : solid(ax + su, ay + sv, az));
            dark += weight * ((one ? 1 : 0) + (two ? 1 : 0) + (both ? 1 : 0)) / 3.0;
        }
        return 1.0 - 0.50 * dark;
    }

    private boolean solid(int x, int y, int z) {
        String s = isAir(x, y, z) ? null : world.at(x, y, z);
        return s != null && !block(s).equals("water") && boxes(s) == CUBE;
    }

    // ---- Stone ----------------------------------------------------------------------------------------

    private static String block(String state) {
        int i = state.indexOf('[');
        return i < 0 ? state : state.substring(0, i);
    }

    private static double[] texture(String block, double[] at, Hit hit, double footprint) {
        Integer plain = PLAIN.get(block);
        if (plain != null) {
            double grain = footprint > 0.5 ? 1.0 : 0.95 + 0.1 * ((int) Math.floor(at[0] * 4) * 31 + (int) Math.floor(at[1] * 4) * 17 + (int) Math.floor(at[2] * 4) * 57 & 7) / 7.0;
            return new double[]{(plain >> 16 & 255) / 255.0 * grain, (plain >> 8 & 255) / 255.0 * grain, (plain & 255) / 255.0 * grain};
        }
        int[] t = TEXTURES.computeIfAbsent(block, ArchPreview::load);
        if (t == MISSING) {
            synchronized (UNKNOWN) {
                UNKNOWN.add(block);
            }
            return new double[]{1.0, 0.0, 1.0};
        }
        int rgb;
        if (footprint > 0.35) {
            rgb = t[256];
        } else {
            double u = hit.n[0] != 0 ? at[2] : at[0];
            double v = hit.n[1] != 0 ? at[2] : -at[1];
            int tu = (int) Math.floor((u - Math.floor(u)) * 16.0) & 15;
            int tv = (int) Math.floor((v - Math.floor(v)) * 16.0) & 15;
            if (block.endsWith("lantern") && !block.startsWith("sea")) {
                // The body of a lantern is in a corner of its picture, six by nine
                tu = Math.max(0, Math.min(5, tu - 5));
                tv = Math.max(0, Math.min(8, tv - 7)) + (hit.n[1] != 0 ? 7 : 0);
            }
            rgb = t[tv * 16 + tu] >>> 24 < 128 ? t[256] : t[tv * 16 + tu];
        }
        return new double[]{(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0};
    }

    /** The texture of the game, and its mean after it. */
    private static int[] load(String block) {
        if (block.indexOf(':') > 0) {
            return read("/assets/" + block.replace(":", "/textures/block/") + ".png", block);
        }
        String b = block.replace("waxed_", "").replaceAll("_pane$", "");
        String root = b.replaceAll("_(slab|stairs|wall|fence|fence_gate|pane)$", "");
        for (String name : new String[]{b, b + "_side", b + "_top", root, root + "s", root + "_side", root + "_planks", b.replace("smooth_quartz", "quartz_block_bottom"),
                root.replace("smooth_quartz", "quartz_block_bottom"), root.replace("quartz", "quartz_block_side"), b.replace("smooth_sandstone", "sandstone_top"),
                b.replace("water_cauldron", "cauldron_side"), b.replace("soul_fire", "soul_fire_0"),
                b.replace("magma_block", "magma"), b.replace("_carpet", "_wool"), b.replace("_bed", "_wool"), b.replace("_wood", "_log"), root.replaceAll("_wall_banner$", "_wool"),
                b + "_lit", b.replace("wall_torch", "torch"), b + "_front", b + "_side1", b + "_base", b.replace("campfire", "campfire_fire"), b.replace("chipped_anvil", "anvil"),
                b.replace("carved_pumpkin", "pumpkin_side"), b.replaceAll("_trapdoor$", "_planks"), b.replaceAll("_door$", "_planks"), b.replace("short_grass", "short_grass"),
                b.replace("wheat", "wheat_stage7"), b.replaceAll("^potted_", ""), b.replace("decorated_pot", "terracotta"), b.replace("bell", "gold_block")}) {
            int[] found = read("/assets/minecraft/textures/block/" + name + ".png", name);
            if (found != MISSING) {
                return found;
            }
        }
        return MISSING;
    }

    private static int[] read(String path, String name) {
            try (InputStream in = ArchPreview.class.getResourceAsStream(path)) {
                if (in == null) {
                    return MISSING;
                }
                BufferedImage image = ImageIO.read(in);
                int[] out = new int[257];
                long red = 0;
                long green = 0;
                long blue = 0;
                int n = 0;
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = image.getRGB(x, y);
                        out[y * 16 + x] = argb;
                        if (argb >>> 24 > 127) {
                            red += argb >> 16 & 255;
                            green += argb >> 8 & 255;
                            blue += argb & 255;
                            n++;
                        }
                    }
                }
                n = Math.max(1, n);
                out[256] = (int) (red / n) << 16 | (int) (green / n) << 8 | (int) (blue / n);
                if (name.startsWith("water") || name.contains("grass") || name.contains("leaves") && !name.contains("azalea") && !name.contains("cherry") || name.contains("fern")) {
                    return tinted(out);
                }
                return out;
            } catch (IOException e) {
                throw new IllegalStateException(name, e);
            }
    }

    private static int[] tinted(int[] t) {
        for (int i = 0; i < t.length; i++) {
            t[i] = (t[i] >> 16 & 255) * 0x7A / 255 << 16 | (t[i] >> 8 & 255) * 0xBD / 255 << 8 | (t[i] & 255) * 0x52 / 255;
        }
        return t;
    }

    // ---- Rays -----------------------------------------------------------------------------------------

    private record Hit(double t, double[] n, String state) {
    }

    private static long key(int x, int y, int z) {
        return (x + 4096L) << 40 | (y + 4096L) << 20 | z + 4096L;
    }

    private static final double[][] NORMALS = {{-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}};

    private Hit cast(double[] o, double[] d, double far, boolean shadow) {
        Hit[] found = {null};
        Box b = world.box();
        VoxelRay.cast(o[0], o[1], o[2], d[0], d[1], d[2], 0.0, far, (x, y, z, t, side) -> {
            if (y >= b.y1()) {
                return d[1] >= 0.0;
            }
            boolean air = isAir(x, y, z);
            if (air && !(near.contains(x, y, z) ? crowd.get(bit(x, y, z)) : strayed)) {
                return false;
            }
            List<Figure> people = figures.get(key(x, y, z));
            Hit best = null;
            if (people != null) {
                for (Figure f : people) {
                    best = nearer(best, slab(o, d, f.box, 0, 0, 0, f.colour));
                }
            }
            String state = air ? null : world.at(x, y, z);
            if (state != null && !(shadow && state.startsWith("water"))) {
                double[][] boxes = boxes(state);
                if (boxes == CUBE) {
                    if (side >= 0 && isHole(state, o, d, t, side)) {
                        return false;
                    }
                    if (side >= 0) {
                        best = nearer(best, new Hit(t, NORMALS[side * 2 + (d[side] > 0 ? 0 : 1)], state));
                    } else if (!shadow) {
                        best = nearer(best, new Hit(0.0, new double[]{-d[0], -d[1], -d[2]}, state));
                    }
                } else {
                    for (double[] box : boxes) {
                        best = nearer(best, slab(o, d, box, x, y, z, state));
                    }
                }
            }
            found[0] = best;
            return best != null;
        });
        return found[0];
    }

    /** A grating is a whole block to a horse, and mostly holes to the light. */
    private static boolean isHole(String state, double[] o, double[] d, double t, int side) {
        if (!state.endsWith("grate")) {
            return false;
        }
        double u = o[side == 0 ? 2 : 0] + d[side == 0 ? 2 : 0] * t;
        double v = side == 1 ? o[2] + d[2] * t : -o[1] - d[1] * t;
        int tu = (int) Math.floor((u - Math.floor(u)) * 16.0) & 15;
        int tv = (int) Math.floor((v - Math.floor(v)) * 16.0) & 15;
        return TEXTURES.computeIfAbsent(state, ArchPreview::load)[tv * 16 + tu] >>> 24 < 128;
    }

    private static Hit nearer(Hit a, Hit b) {
        return a == null || b != null && b.t < a.t ? b : a;
    }

    private static Hit slab(double[] o, double[] d, double[] box, int x, int y, int z, String state) {
        double near = -1e9;
        double far = 1e9;
        int axis = 1;
        int[] cell = {x, y, z};
        for (int i = 0; i < 3; i++) {
            double div = d[i] == 0.0 ? 1e-12 : d[i];
            double a = (cell[i] + box[i] - o[i]) / div;
            double b = (cell[i] + box[i + 3] - o[i]) / div;
            if (Math.min(a, b) > near) {
                near = Math.min(a, b);
                axis = i;
            }
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far && near > 0.0 ? new Hit(near, NORMALS[axis * 2 + (d[axis] > 0 ? 0 : 1)], state) : null;
    }

    private static final double[][] CUBE = {{0, 0, 0, 1, 1, 1}};
    private static final Map<String, double[][]> BOXES = new ConcurrentHashMap<>();

    private static double[][] boxes(String state) {
        return BOXES.computeIfAbsent(state, ArchPreview::shape);
    }

    private static double[][] shape(String state) {
        String b = block(state);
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
        if (b.endsWith("carpet")) {
            return new double[][]{{0, 0, 0, 1, 0.07, 1}};
        }
        if (b.endsWith("_bed")) {
            return new double[][]{{0, 0.19, 0, 1, 0.56, 1}};
        }
        if (b.endsWith("candle")) {
            return state.contains("candles=1") ? new double[][]{{0.44, 0, 0.44, 0.56, 0.45, 0.56}}
                    : new double[][]{{0.28, 0, 0.3, 0.4, 0.42, 0.42}, {0.58, 0, 0.26, 0.7, 0.36, 0.38}, {0.3, 0, 0.6, 0.42, 0.3, 0.72}, {0.56, 0, 0.58, 0.68, 0.5, 0.7}};
        }
        if (b.equals("chain") && !state.contains("axis=y") && state.contains("axis=")) {
            return state.contains("axis=x") ? new double[][]{{0, 0.44, 0.44, 1, 0.56, 0.56}} : new double[][]{{0.44, 0.44, 0, 0.56, 0.56, 1}};
        }
        if (b.equals("chain")) {
            return new double[][]{{0.44, 0, 0.44, 0.56, 1, 0.56}};
        }
        if (b.endsWith("trapdoor")) {
            return state.contains("open=true") ? against(state, 0.19, 0, 1) : state.contains("half=top") ? new double[][]{{0, 0.81, 0, 1, 1, 1}} : new double[][]{{0, 0, 0, 1, 0.19, 1}};
        }
        if (b.equals("ladder") || b.endsWith("_wall_banner")) {
            return against(state, 0.1, 0, 1);
        }
        if (b.equals("tripwire_hook") || b.equals("lever")) {
            return new double[][]{{0.4, 0.3, 0.4, 0.6, 0.7, 0.6}};
        }
        if (b.endsWith("_door")) {
            return new double[][]{{0, 0, 0.42, 1, 1, 0.58}};
        }
        if (b.startsWith("potted_")) {
            return new double[][]{{0.3, 0, 0.3, 0.7, 0.38, 0.7}, {0.4, 0.38, 0.4, 0.6, 0.9, 0.6}};
        }
        if (b.equals("lectern") || b.equals("grindstone") || b.endsWith("anvil") || b.equals("bell") || b.equals("decorated_pot")) {
            return new double[][]{{0.15, 0, 0.15, 0.85, 0.9, 0.85}};
        }
        if (b.equals("stonecutter") || b.equals("campfire") || b.equals("cake")) {
            return new double[][]{{0.03, 0, 0.03, 0.97, b.equals("campfire") ? 0.4 : 0.55, 0.97}};
        }
        if (b.equals("wall_torch")) {
            return new double[][]{{0.43, 0.2, 0.43, 0.57, 0.85, 0.57}};
        }
        if (b.equals("cornflower") || b.equals("poppy") || b.equals("dandelion") || b.equals("oxeye_daisy") || b.equals("short_grass") || b.equals("wheat") || b.equals("cobweb")) {
            return new double[][]{{0.35, 0, 0.35, 0.65, 0.6, 0.65}};
        }
        if (b.endsWith("_rod")) {
            return new double[][]{{0.42, 0, 0.42, 0.58, 1, 0.58}};
        }
        if (b.endsWith("_gate")) {
            return new double[][]{{0.42, 0.3, 0, 0.58, 0.95, 1}};
        }
        if (b.equals("iron_bars")) {
            List<double[]> bars = new ArrayList<>();
            boolean x = state.contains("east=true") || state.contains("west=true");
            for (int i = 0; i < 4; i++) {
                double a = 0.06 + 0.25 * i;
                bars.add(x ? new double[]{a, 0, 0.44, a + 0.12, 1, 0.56} : new double[]{0.44, 0, a, 0.56, 1, a + 0.12});
            }
            return bars.toArray(double[][]::new);
        }
        boolean wall = b.endsWith("_wall");
        if (wall || b.endsWith("_fence") || b.endsWith("_bars") || b.endsWith("_pane")) {
            double r = wall ? 0.25 : b.endsWith("_fence") ? 0.125 : 0.06;
            double a = wall ? 0.19 : r / 1.5;
            double h = wall && !state.contains("tall") ? 0.875 : 1.0;
            List<double[]> out = new ArrayList<>();
            out.add(new double[]{0.5 - r, 0, 0.5 - r, 0.5 + r, 1, 0.5 + r});
            if (held(state, "north")) {
                out.add(new double[]{0.5 - a, 0, 0, 0.5 + a, h, 0.5});
            }
            if (held(state, "south")) {
                out.add(new double[]{0.5 - a, 0, 0.5, 0.5 + a, h, 1});
            }
            if (held(state, "west")) {
                out.add(new double[]{0, 0, 0.5 - a, 0.5, h, 0.5 + a});
            }
            if (held(state, "east")) {
                out.add(new double[]{0.5, 0, 0.5 - a, 1, h, 0.5 + a});
            }
            return out.toArray(double[][]::new);
        }
        return CUBE;
    }

    /** A thin board on the wall behind it. */
    private static double[][] against(String state, double thick, double y0, double y1) {
        return new double[][]{state.contains("facing=east") ? new double[]{0, y0, 0, thick, y1, 1} : state.contains("facing=west") ? new double[]{1 - thick, y0, 0, 1, y1, 1}
                : state.contains("facing=south") ? new double[]{0, y0, 0, 1, y1, thick} : new double[]{0, y0, 1 - thick, 1, y1, 1}};
    }

    private static boolean held(String state, String side) {
        return state.contains(side + "=true") || state.contains(side + "=low") || state.contains(side + "=tall");
    }

    private static int pack(double[] c) {
        int out = 0;
        for (double v : c) {
            // A little lift in the shadows, as a screen has it
            out = out << 8 | (int) (255.0 * Math.pow(Math.max(0.0, Math.min(1.0, v)), 0.88));
        }
        return out;
    }

    private static double[] normal(double x, double y, double z) {
        double l = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / l, y / l, z / l};
    }

    /** From where each building is looked at, and who stands there to measure it by. */
    private static final class Views {
        private static final double[] FROM_SOUTH_EAST = normal(0.55, 0.60, 0.62);
        private static final double[] FROM_SOUTH_WEST = normal(-0.50, 0.55, 0.62);

        record View(String name, double[] eye, double[] look, double sight, Weather weather, double[] sun) {
        }

        private static View day(String name, double x, double y, double z, double lx, double ly, double lz) {
            return new View(name, new double[]{x, y, z}, new double[]{lx, ly, lz}, SIGHT, Weather.MORNING, FROM_SOUTH_EAST);
        }

        private static View as(View v, String name, Weather w) {
            return new View(name, v.eye, v.look, v.sight, w, v.sun);
        }

        static void stage(String name, ArchPreview p) {
            switch (name) {
                case "WhiteCurtainWall", "BlackCurtainWall" -> {
                    boolean white = name.startsWith("White");
                    p.army(white ? NationId.CANDELIS : NationId.ORDVARG, 60, 3, 60, 0, 44, 0, 1);
                    int walk = white ? 37 : 44;
                    for (int x = -30; x < 200; x += 9) {
                        p.person(x, walk, 2.5, white);
                    }
                }
                case "BlackGrandGate" -> {
                    p.army(NationId.ORDVARG, 300, 5, 0, 0, 108, 0, 1);
                    for (int x = -20; x <= 20; x += 5) {
                        p.person(x, 40, 32.5, false);
                    }
                }
                case "FrontierWest" -> {
                    for (int[] at : FrontierPlan.neighbours()) {
                        p.person(at[0] + 0.5, at[1], at[2] + 0.5, (at[0] & 1) == 0);
                    }
                }
                case "FrontierGorge" -> {
                    p.army(NationId.CANDELIS, 300, 9, -36, 144, 0, 1, 0);
                    p.army(NationId.ORDVARG, 300, 12, 36, 144, 0, -1, 0);
                }
                case "FrontierGate" -> p.army(NationId.CANDELIS, 300, 9, -400, 144, 0, 1, 0);
                case "FrontierEast" -> p.army(NationId.ORDVARG, 300, 5, 440, 144, 0, -1, 0);
                case "WhiteGrandGate" -> {
                    p.army(NationId.CANDELIS, 300, 3, 0, 0, 66, 0, 1);
                    for (int x = -24; x <= 24; x += 6) {
                        p.person(x, 58.5, 18, true);
                    }
                }
                case "SpoolVillage" -> {
                    for (double[] at : new double[][]{{-9, 0, 17}, {-10, 0, 17.6}, {-14, 0, -15}, {14.5, 0, -6}, {-30, 0, 1}, {-52, 0, -1}, {-3, 4, 9.5}, {-4, 12, 2}, {40, 0, 34.5}, {46, 0, 33}, {-18, -4, 47}, {-9, 0, -23.5},
                            {24, 0, 27}, {26, 1, 14}}) {
                        p.person(at[0], at[1], at[2], false);
                    }
                }
                case "CanopyBridgePrototype" -> {
                    p.army(NationId.CANDELIS, 300, 9, -36, 144, 0, 1, 0);
                    p.army(NationId.ORDVARG, 300, 12, 36, 144, 0, -1, 0);
                    for (int i = 0; i < 24; i++) {
                        p.person(70 - 6 * i, 96, 5.5 - i % 3, i % 2 == 0);
                        p.person(84 + i % 4 * 2, 64, 150 - 4 * i, false);
                    }
                    p.person(46, 64, 132, false);
                }
                default -> {
                    p.army(NationId.CANDELIS, 300, 3, -70, 0, 0.5, 1, 0);
                    for (int x = -8; x <= 8; x += 4) {
                        p.person(x, ValleyLayout.HEIGHT, 1.5, x < 0);
                    }
                }
            }
        }

        static List<View> of(String name) {
            List<View> out = new ArrayList<>();
            switch (name) {
                case "FrontierWest" -> {
                    int[] a = FrontierPlan.awakening();
                    int vx = FrontierPlan.VILLAGE_X;
                    int vz = FrontierPlan.VILLAGE_Z;
                    View first = day("awakening", a[0] + 0.5, a[1] + ON_FOOT, a[2] + 0.5, vx - 110, 206, vz);
                    out.add(first);
                    out.add(as(first, "awakeningnight", Weather.NIGHT));
                    out.add(day("square", vx + 2.5, 144 + ON_FOOT, vz - 17.5, vx - 12, 150, vz + 30));
                    out.add(day("dais", vx + 0.5, 156 + ON_FOOT, vz + 4.5, vx + 30, 156, vz + 24));
                    out.add(day("westlane", vx - 22, 144 + ON_FOOT, vz + 0.5, vx - 110, 190, vz));
                    out.add(day("fromeast", vx + 76, 144 + ON_FOOT, vz + 4, vx - 60, 176, vz));
                }
                case "FrontierGate" -> {
                    View front = day("front", -330, 144 + ON_FOOT, 30, -500, 218, -4);
                    out.add(front);
                    out.add(as(front, "night", Weather.NIGHT));
                    out.add(day("yard", -424, 144 + ON_FOOT, -30, -478, 156, -66));
                }
                case "FrontierGorge" -> {
                    View rim = day("rim", -176, 144 + ON_FOOT, 100, -20, 150, -20);
                    out.add(rim);
                    out.add(as(rim, "rimnight", Weather.NIGHT));
                    out.add(day("battle", -90, 144 + MOUNTED, 60, 30, 152, -10));
                    out.add(day("bank", -60, 64 + ON_FOOT, 148, 10, 130, 10));
                }
                case "FrontierEast" -> {
                    out.add(day("field", 400, 144 + ON_FOOT, 40, 560, 226, -10));
                    out.add(as(day("", 400, 144 + ON_FOOT, 40, 560, 226, -10), "night", Weather.NIGHT));
                }
                case "WhiteCurtainWall", "BlackCurtainWall" -> {
                    int walk = name.startsWith("White") ? 37 : 44;
                    View far = day("200m", 200, ON_FOOT, 30, 0, 30, 20);
                    out.add(far);
                    out.add(day("front200m", 90, ON_FOOT, 200, 90, 24, 0));
                    out.add(day("50m", 62, ON_FOOT, 62, 10, 27, 0));
                    out.add(day("12m", 60, ON_FOOT, 26, 50, 9, 8));
                    out.add(day("tower", 34, ON_FOOT, 120, 2, 40, 0));
                    out.add(day("walkway", 120, walk + ON_FOOT, -1, 0, walk + 3, 0));
                    out.add(day("rear", 70, ON_FOOT, -60, 10, 24, 0));
                    out.add(as(day("", 62, ON_FOOT, 62, 10, 27, 0), "night", Weather.NIGHT));
                    out.add(as(far, "rain", Weather.RAIN));
                }
                case "BlackGrandGate" -> {
                    View far = day("200m", 0, ON_FOOT, 200, 0, 56, 0);
                    out.add(far);
                    out.add(day("side200m", 130, ON_FOOT, 170, 0, 48, 0));
                    out.add(day("50m", 30, MOUNTED, 124, -6, 42, 40));
                    out.add(day("12m", 30, ON_FOOT, 90, 70, 20, 60));
                    out.add(day("court", 8, MOUNTED, 54, -8, 24, -10));
                    out.add(day("bridge", 22, 40 + ON_FOOT, 44.5, -24, 36, 10));
                    out.add(day("roof", 40, 132 + ON_FOOT, -7, 4, 146, -20));
                    out.add(day("mapRoom", 47, 64 + ON_FOOT, -12, 38, 65, -2));
                    out.add(day("barracks", 47, 20 + ON_FOOT, -12, 35, 21.5, -3));
                    out.add(day("furnace", 47, 78 + ON_FOOT, -12, 37, 79, -2));
                    out.add(day("forge", -47, ON_FOOT, -11, -40, 0.8, 0));
                    out.add(day("ballista", 53, 28 + ON_FOOT, 44, 68, 29, 55));
                    out.add(day("bolts", 53, 40 + ON_FOOT, 44, 68, 41, 55));
                    out.add(day("winch", 54, 56 + ON_FOOT, 46, 69, 59, 51));
                    out.add(day("armory", 52, ON_FOOT, 44, 66, 1, 56));
                    out.add(day("city", -60, ON_FOOT, -130, 0, 52, -20));
                    out.add(as(far, "night", Weather.NIGHT));
                    out.add(as(far, "rain", Weather.RAIN));
                }
                case "WhiteGrandGate" -> {
                    View far = day("200m", 0, ON_FOOT, 200, 0, 56, 0);
                    out.add(far);
                    out.add(day("side200m", 120, ON_FOOT, 160, 0, 52, 0));
                    out.add(day("50m", 34, MOUNTED, 72, -4, 42, 10));
                    out.add(day("12m", 44, ON_FOOT, 42, 30, 20, 12));
                    out.add(day("passage", 6, MOUNTED, 30, -4, 20, -32));
                    out.add(day("gallery", -26, 58 + ON_FOOT, 17, 30, 60, 18));
                    out.add(day("roof", 20, 84 + ON_FOOT, 16, -22, 104, -4));
                    out.add(day("city", -50, ON_FOOT, -110, 0, 48, -20));
                    out.add(day("sky", 24, 98 + ON_FOOT, 10, -40, 112, 6));
                    out.add(day("chapel", 52, 16 + ON_FOOT, 8.5, 44.5, 18.5, 20));
                    out.add(day("stable", -36.5, ON_FOOT, 13.5, -52, 0.8, 18));
                    out.add(day("tack", -51, 16 + ON_FOOT, 11, -40, 16.5, 16));
                    out.add(day("ready", -53.5, 37 + ON_FOOT, 8.6, -41, 38, 18));
                    out.add(day("yard", -36, ON_FOOT, 39, -58, 0.5, 58));
                    out.add(day("flank", -128, ON_FOOT, 92, -30, 62, 0));
                    out.add(as(far, "night", Weather.NIGHT));
                    out.add(as(far, "rain", Weather.RAIN));
                }
                case "SpoolVillage" -> {
                    out.add(day("spawn", 9.5, ON_FOOT, 18.5, -110, 30, 0));
                    out.add(day("square", 17, ON_FOOT, -17, -10, 9, 12));
                    out.add(day("innfront", -2, ON_FOOT, 17, 18, 6, 15));
                    out.add(day("westlane", -88, ON_FOOT, 0.5, 0, 9, 0));
                    out.add(day("lanehome", -22, ON_FOOT, 1.5, -60, 5, -2));
                    out.add(day("innwindow", 20.5, 5 + ON_FOOT, 19.8, -60, 10, 3));
                    out.add(day("bell", 4.5, 12 + ON_FOOT, 4.5, -60, 6, -12));
                    out.add(day("smithy", 11, ON_FOOT, -14, 24, 3, -11));
                    out.add(day("water", 24, ON_FOOT, -23.5, -6, 5, -24));
                    out.add(day("rows", 26, ON_FOOT, 36.2, 50, 5, 33));
                    out.add(day("rowsback", 60, ON_FOOT, 34, 40, 6, 33));
                    out.add(day("alley", 1.5, ON_FOOT, 21, -1, -3, 42));
                    out.add(day("hollow", -8, -4 + ON_FOOT, 46, -30, 1, 48));
                    out.add(day("hollowback", -40, -2 + ON_FOOT, 50, -10, 3, 44));
                    out.add(day("mill", 62, ON_FOOT, -20, 54, 3, -31));
                    out.add(day("common", 29.3, 1 + ON_FOOT, 9, 18, 3, 16));
                    out.add(day("hallroom", -8, ON_FOOT, -26.5, -8, 3, -39));
                    out.add(day("forge", 20, ON_FOOT, -10, 27, 1.5, -12));
                    out.add(day("cottage", -35.5, ON_FOOT, -6.5, -35.5, 1, -13));
                    out.add(day("empty", -38, ON_FOOT, -24, -45, 3, -32));
                    out.add(day("east", 82, ON_FOOT, -3, 30, 7, 2));
                    out.add(as(day("", 9.5, ON_FOOT, 18.5, -110, 30, 0), "night", Weather.NIGHT));
                    out.add(as(day("", 26, ON_FOOT, 36.2, 50, 5, 33), "rowsnight", Weather.NIGHT));
                    out.add(as(day("", 17, ON_FOOT, -17, -10, 9, 12), "squarerain", Weather.RAIN));
                }
                case "CanopyBridgePrototype" -> {
                    View far = day("200m", 88, 64 + ON_FOOT, 180, 0, 104, 0);
                    out.add(far);
                    out.add(day("far", 40, 64.5 + ON_FOOT, 400, 0, 112, 0));
                    out.add(day("front200m", 0, 64.5 + ON_FOOT, 200, 0, 112, 0));
                    out.add(day("50m", 90, 64 + MOUNTED, 162, 24, 104, 100));
                    out.add(day("12m", 42, 64 + ON_FOOT, 158, 62, 74, 120));
                    out.add(day("underbridge", 42, 64 + ON_FOOT, 70, -24, 104, -20));
                    out.add(day("slits", 30, 64 + ON_FOOT, 50, 4, 140, 20));
                    out.add(day("oldroad", 40, 96 + MOUNTED, 3, -70, 103, 0));
                    out.add(day("pierwalk", 61, 96 + ON_FOOT, 28, 59.5, 97.5, 90));
                    out.add(day("square", 74, 144 + MOUNTED, 34, 10, 147, -6));
                    out.add(day("approach", 180, 144 + MOUNTED, 8, 0, 150, 0));
                    out.add(day("seam", 34, 144 + MOUNTED, 38, -4, 170, 116));
                    out.add(day("river", 4, 64 + ON_FOOT, 330, 0, 140, 0));
                    out.add(as(day("", 4, 64 + ON_FOOT, 330, 0, 140, 0), "rivernight", Weather.NIGHT));
                    out.add(day("whitetower", -20, 144 + ON_FOOT, 60, -60, 176, 127));
                    out.add(day("blacktower", 20, 144 + ON_FOOT, 60, 60, 172, 127));
                    out.add(day("top", -60, 160 + ON_FOOT, 111, -20, 144, 0));
                    out.add(as(far, "night", Weather.NIGHT));
                    out.add(as(day("", 42, 64 + ON_FOOT, 70, -24, 104, -20), "nightunder", Weather.NIGHT));
                    out.add(as(far, "rain", Weather.RAIN));
                }
                default -> {
                    // The valley of v0.7, its gates 38 blocks to either side of a river
                    int road = ValleyLayout.HEIGHT;
                    View far = day("200m", -200, ON_FOOT, 0.5, 0, 20, 0.5);
                    out.add(far);
                    out.add(day("side200m", 0, ON_FOOT, 200, 0, 20, 0));
                    out.add(day("white50m", 10, road + ON_FOOT, 0.5, -38, road + 12, 0));
                    out.add(day("black50m", -10, road + ON_FOOT, 0.5, 38, road + 12, 0));
                    out.add(day("white12m", -25, road + ON_FOOT, 2, -38, road + 7, -3));
                    out.add(day("underbridge", 3, 3 + ON_FOOT, 16, 0, road - 1, 0));
                    out.add(as(far, "night", Weather.NIGHT));
                    out.add(as(far, "rain", Weather.RAIN));
                }
            }
            return out;
        }
    }
}
