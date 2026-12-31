package com.fluctlight.mc.tool;

import com.fluctlight.mc.core.legion.NationId;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;

/**
 * Forges the arms that players can hold: shapes, colors and the way they lie in the hand come from the same lines of
 * code, so that a blade and its picture can never drift apart. Writes the item models and their textures into the
 * resources; run it again after every change. {@code LegionAssetsTest} looks after the result.
 */
public final class ArmsPainter {
    private static final String MODELS = "src/main/resources/assets/flickermark/models/item/";
    private static final String MOD = "flickermark:item/";

    // Dark to light. The shadows lean to blue, the lights to the color of the lamp
    static final int[] WHITE = {0x39435C, 0x66728E, 0x98A3B8, 0xC5CCD8, 0xE6E9EE, 0xF8F8F6, 0xFFFFFF};
    static final int[] GOLD = {0x4A260C, 0x7E4A14, 0xB4761F, 0xDDA136, 0xF7C95A, 0xFFE795, 0xFFFAD8};
    static final int[] LAMP = {0xC0660F, 0xF0982A, 0xFFC24A, 0xFFDF7C, 0xFFF3B8, 0xFFFFF0};
    static final int[] STEEL = {0x272D3D, 0x485066, 0x737D94, 0xA2ABBE, 0xCDD4DF, 0xEEF1F5, 0xFFFFFF};
    static final int[] NAVY = {0x0D1226, 0x182040, 0x27325C, 0x3B4A7C, 0x5D6DA0};
    static final int[] OBSIDIAN = {0x07060B, 0x0F0D16, 0x191622, 0x262132, 0x3A3349, 0x574D6B, 0x857A9B};
    static final int[] IRON = {0x0C0C11, 0x17181E, 0x25262E, 0x373943, 0x50535F, 0x757986, 0xA7ACB8};
    static final int[] COPPER = {0x34130A, 0x642712, 0x964322, 0xC26536, 0xE08D58, 0xF8BD8D, 0xFFE4C6};
    static final int[] LEATHER = {0x1A0C0B, 0x331614, 0x52241E, 0x74382B, 0x99553F};
    static final int[] RUNE = {0x5A0608, 0xA01210, 0xE22A16, 0xFF5C2C, 0xFF9E62, 0xFFDDB0};

    /** Signs of the mountain folk, five wide and seven high. */
    private static final String[][] RUNES = {
            {"..#..", ".##..", "#.#..", "..#.#", "..##.", "..#..", "..#.."},
            {"#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "....."},
            {"..#..", ".#.#.", "#...#", ".#.#.", "..#..", ".#.#.", "#...#"},
            {"#....", "#.##.", "##..#", "#.##.", "#....", "#....", "#...."},
            {"#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."},
            {".###.", "#....", ".##..", "...#.", ".##..", "#....", ".###."}
    };

    private ArmsPainter() {
    }

    public static void main(String[] args) throws IOException {
        lance();
        longsword();
        vigilShield();
        obsidianShield();
        halberd();
        cleaver();
        crossbow();
        realmBolt();
        greatBanner(NationId.CANDELIS);
        greatBanner(NationId.ORDVARG);
        for (String soldier : new String[]{"lampbearer_lancer", "vigil_shield", "bell_archer", "obsidian_vanguard", "irongate_halberdier",
                "obsidian_cleaver", "silent_volley", "white_warhorse",
                "candelis_standard_bearer", "ordvarg_standard_bearer"}) {
            JsonObject egg = new JsonObject();
            egg.addProperty("parent", "minecraft:item/template_spawn_egg");
            write(soldier + "_spawn_egg", egg);
        }
    }

    // ---- The white arms -------------------------------------------------------------------------------

    private static void lance() throws IOException {
        Forge f = new Forge("lampbearer_lance", 2);
        // Butt: a counterweight, because three and a half meters of ash have to balance in one hand
        f.rod(-16.0, -15.0, 0.75, s -> cylinder(GOLD, s, 0.62f));
        f.rod(-15.0, -14.0, 1.25, s -> cylinder(GOLD, s, s.j == 0 ? 0.95f : 0.62f));
        f.rod(-14.0, -10.0, 1.0, ArmsPainter::lanceShaft);
        f.rod(-10.0, -9.25, 1.25, s -> cylinder(GOLD, s, 0.72f));
        f.rod(-9.25, -5.25, 0.75, s -> wrap(s, NAVY, GOLD));
        // The plate that keeps the hand: ring upon ring, open like a flower toward the hand
        double[][] bell = {{-5.25, -4.75, 3.25}, {-4.75, -4.0, 3.0}, {-4.0, -3.0, 2.5}, {-3.0, -1.75, 2.0}, {-1.75, 0.0, 1.5}};
        for (double[] ring : bell) {
            boolean rim = ring[2] == 3.25;
            f.octagon(ring[0], ring[1], ring[2], s -> bellPlate(s, ring[2], rim));
        }
        f.rod(0.0, 0.75, 1.25, s -> cylinder(GOLD, s, 0.8f));
        f.rod(0.75, 9.0, 1.0, ArmsPainter::lanceShaft);
        f.rod(9.0, 9.75, 1.25, s -> cylinder(GOLD, s, 0.7f));
        f.rod(9.75, 19.5, 0.75, ArmsPainter::lanceShaft);
        // The lamp: a flame behind four bars, right below the point
        f.rod(19.5, 20.0, 1.0, s -> cylinder(GOLD, s, 0.6f));
        f.rod(20.0, 20.5, 1.5, s -> cylinder(GOLD, s, 0.78f));
        f.rod(20.5, 23.5, 1.0, s -> flame(s)).glow();
        for (int cx = -1; cx <= 1; cx += 2) {
            for (int cz = -1; cz <= 1; cz += 2) {
                double x = 8.0 + 1.25 * cx;
                double z = 8.0 + 1.25 * cz;
                f.box(x - 0.25, 20.5, z - 0.25, x + 0.25, 23.5, z + 0.25, s -> ramp(GOLD, s.j < 2 ? 0.9f : 0.62f, s));
            }
        }
        f.rod(23.5, 24.0, 1.5, s -> cylinder(GOLD, s, 0.85f));
        f.rod(24.0, 24.75, 1.0, s -> cylinder(GOLD, s, 0.6f));
        // The point
        f.rod(24.75, 27.0, 0.75, s -> point(s));
        f.rod(27.0, 29.5, 0.5, s -> point(s));
        f.rod(29.5, 32.0, 0.25, s -> ramp(STEEL, 0.95f - 0.08f * (s.j % 2), s));

        Hold display = new Hold()
                .hand("thirdperson_righthand", 38, 0, 0, 1.15, -7.0, 0.0, -1.5, 1.0)
                .hand("firstperson_righthand", -52, 8, 0, 0.66, -7.0, 1.0, -1.0, 1.0)
                .put("ground", 0, 0, 90, 0, 2, 0, 0.45)
                .put("fixed", 0, 180, -45, 0, 0, 0, 0.8)
                .put("head", 0, 0, 0, 0, 14, 0, 1.0);
        f.write(display);
        JsonObject item = twoFaced("lampbearer_lance", "lampbearer_lance_in_hand", null);
        JsonArray overrides = new JsonArray();
        // Whoever sits in a saddle holds it as a rider does
        overrides.add(override("flickermark:mounted", 1.0, null, 0.0, "lampbearer_lance_couched"));
        item.add("overrides", overrides);
        write("lampbearer_lance", item);
        write("lampbearer_lance_couched", twoFaced("lampbearer_lance", "lampbearer_lance_in_hand", new Hold()
                .hand("thirdperson_righthand", -14, 4, 0, 1.15, -7.0, 0.0, -1.5, 2.0)
                .hand("firstperson_righthand", -84, 8, 0, 0.66, -7.0, 0.0, -1.0, 1.0)));

        Canvas c = new Canvas();
        c.along(2, 4, 1, (a, x) -> tone(GOLD, 0.62f - 0.2f * x));
        c.along(5, 7, 1, (a, x) -> tone(WHITE, 0.75f - 0.2f * x));
        c.along(8, 12, 1, (a, x) -> tone(NAVY, a % 3 == 0 ? 0.95f : 0.45f - 0.2f * x));
        c.along(13, 14, 5, (a, x) -> tone(GOLD, 0.72f - 0.075f * x));
        c.along(15, 16, 4, (a, x) -> tone(WHITE, 0.82f - 0.09f * x));
        c.along(17, 18, 3, (a, x) -> tone(WHITE, 0.72f - 0.1f * x));
        c.along(19, 20, 2, (a, x) -> tone(GOLD, 0.68f - 0.12f * x));
        c.along(21, 41, 1, (a, x) -> spiral(a, x));
        // The lantern is drawn wider than it is, or nobody would know it for one
        c.along(42, 43, 3, (a, x) -> tone(GOLD, 0.66f - 0.1f * x));
        c.along(44, 50, 3, (a, x) -> Math.abs(x) == 3 ? tone(GOLD, 0.14f) : tone(LAMP, 1.0f - 0.28f * Math.abs(x) - 0.06f * Math.abs(a - 47)));
        c.along(51, 52, 3, (a, x) -> tone(GOLD, 0.7f - 0.1f * x));
        c.along(53, 60, 1, (a, x) -> a > 57 && x != 0 ? 0 : tone(STEEL, 0.8f - 0.3f * x));
        c.outline(0x241C2C);
        c.save("lampbearer_lance");
    }

    private static int lanceShaft(Spot s) {
        int around = s.around();
        // Two bands, half a turn apart
        int turn = Math.floorMod(around + s.rowFromTop(), s.columns * 2);
        if (turn < 2) {
            return ramp(GOLD, turn == 0 ? 0.92f : 0.66f, s);
        }
        // The band lies on the white and throws a line of shadow under it
        float t = turn == 2 ? 0.52f : 0.86f;
        return tone(WHITE, t - 0.1f * s.sideways() * s.sideways() + (s.i == 1 ? 0.12f : 0.0f));
    }

    private static int spiral(int a, int x) {
        int turn = Math.floorMod(a - x, 8);
        if (turn < 2) {
            return tone(GOLD, 0.8f - 0.15f * x);
        }
        return tone(WHITE, (turn == 2 ? 0.55f : 0.86f) - 0.18f * x);
    }

    private static int bellPlate(Spot s, double radius, boolean rim) {
        if (s.side == Spot.UP || s.side == Spot.DOWN) {
            double r = Math.hypot(s.x - 8.0, s.z - 8.0);
            if (s.side == Spot.DOWN && r < radius - 0.7) {
                return ramp(WHITE, (float) (0.25 + 0.1 * r), s);
            }
            if (r > radius - 0.75) {
                return ramp(GOLD, 0.82f, s);
            }
            // Fluted like a shell
            double angle = Math.atan2(s.z - 8.0, s.x - 8.0);
            return ramp(WHITE, 0.8f + 0.12f * (float) Math.cos(angle * 8.0), s);
        }
        if (rim) {
            return ramp(GOLD, 0.75f - 0.2f * Math.abs(s.sideways()), s);
        }
        // Fluted on the outside too, and dark where the next ring begins
        float flute = s.i % 3 == 1 ? 0.12f : s.i % 3 == 2 ? -0.08f : 0.0f;
        return tone(WHITE, 0.84f + flute - (s.j == s.rows - 1 ? 0.3f : 0.0f));
    }

    private static int flame(Spot s) {
        float up = 1.0f - (s.j + 0.5f) / s.rows;
        float heart = 1.0f - Math.abs(s.sideways()) * (0.35f + 0.5f * up);
        return ramp(LAMP, 0.35f + 0.7f * heart - 0.25f * up, s);
    }

    private static int point(Spot s) {
        // Ground from both sides to a ridge
        return ramp(STEEL, (s.i < s.columns / 2.0f ? 0.95f : 0.62f) - (s.j == s.rows - 1 ? 0.2f : 0.0f), s);
    }

    private static void longsword() throws IOException {
        Forge f = new Forge("lampbearer_longsword", 2);
        f.rod(-10.5, -10.0, 0.5, s -> cylinder(GOLD, s, 0.6f));
        f.box(7.0, -10.0, 7.25, 9.0, -8.0, 8.75, s -> s.isEdge() ? ramp(GOLD, 0.78f, s) : ramp(GOLD, 0.45f, s));
        f.box(7.5, -9.5, 7.1, 8.5, -8.5, 8.9, s -> ramp(LAMP, s.i == 0 && s.j == 0 ? 1.0f : 0.72f, s)).glow();
        f.rod(-8.0, -7.5, 0.75, s -> cylinder(GOLD, s, 0.85f));
        f.box(7.5, -7.5, 7.5, 8.5, -0.5, 8.5, s -> wrap(s, WHITE, GOLD));

        // The guard is a pair of wings, folded back over the hand
        Sketch guard = new Sketch(0.0, -3.0, 32, 11, 2);
        String[] wing = {
                "...........#####",
                ".......#########",
                "...#############",
                ".###############",
                "######..########",
                "####....########",
                "###......#######",
                "##.........#####",
                "#............###",
                "................",
                "................"
        };
        guard.paint((x, y) -> wing[y].charAt(x < 16 ? x : 31 - x) == '#' ? 1 : 0);
        guard.shade((x, y, d) -> {
            int fromMiddle = x < 16 ? 15 - x : x - 16;
            if (d.distance() < 1.0f) {
                return tone(GOLD, d.lit() > 0.2f ? 0.95f : 0.3f);
            }
            return tone(GOLD, (fromMiddle + y * 2) % 4 == 0 ? 0.36f : (fromMiddle + y * 2) % 4 == 1 ? 0.8f : 0.6f);
        });
        f.plate(guard, 7.25, 8.75, null);
        f.box(7.0, -0.5, 6.9, 9.0, 1.75, 9.1, s -> s.isEdge() ? ramp(GOLD, 0.85f, s) : ramp(GOLD, 0.4f, s));
        f.box(7.5, 0.0, 6.7, 8.5, 1.25, 9.3, s -> ramp(LAMP, s.j == 0 ? 1.0f : 0.65f, s)).glow();

        Sketch blade = new Sketch(6.25, 1.75, 7, 54, 2);
        blade.paint((x, y) -> Math.abs(x - 3) <= (y < 3 ? 0 : y < 9 ? 1 : y < 20 ? 2 : 3) ? 1 : 0);
        blade.shade((x, y, d) -> {
            int off = x - 3;
            if (off == 0 && y > 14) {
                // Words of the lamp, too small to read, run up the fuller
                return y > 26 && (y * 7 / 3 + y / 5) % 3 != 0 ? tone(GOLD, 0.85f, x, y) : tone(STEEL, 0.42f, x, y);
            }
            if (Math.abs(off) == 1) {
                return tone(STEEL, (off < 0 ? 0.62f : 0.82f) + (y > 14 ? 0.0f : 0.05f), x, y);
            }
            boolean gleam = Math.floorMod(y + off, 19) < 3;
            return tone(STEEL, (off < 0 ? 0.92f : 0.7f) + (gleam ? 0.2f : 0.0f), x, y);
        });
        f.plate(blade, 7.75, 8.25, null);
        f.raise(blade, (x, y) -> Math.abs(x - 3) <= 1 && y > 8, 7.75, 8.25, 0.2, null);

        f.write(new Hold()
                .hand("thirdperson_righthand", 12, 90, 0, 0.85, -4.0, 0.0, -1.5, 1.0)
                .hand("firstperson_righthand", -16, 112, 0, 0.56, -4.0, 0.5, -1.5, -1.0)
                .put("ground", 0, 0, 90, 0, 2, 0, 0.5)
                .put("fixed", 0, 180, -45, 0, 0, 0, 0.7)
                .put("head", 0, 0, 0, 0, 14, 0, 1.0));
        write("lampbearer_longsword", twoFaced("lampbearer_longsword", "lampbearer_longsword_in_hand", null));

        Canvas c = new Canvas();
        c.along(1, 4, 2, (a, x) -> Math.abs(x) + Math.abs(a - 3) < 2 ? tone(LAMP, 0.9f) : tone(GOLD, 0.65f - 0.13f * x));
        c.along(5, 13, 1, (a, x) -> tone(a % 4 == 1 ? GOLD : WHITE, 0.7f - 0.2f * x));
        for (int across = -11; across <= 11; across++) {
            int bend = Math.abs(across) > 8 ? -2 : Math.abs(across) > 5 ? -1 : 0;
            int thick = Math.abs(across) > 9 ? 1 : 2;
            for (int a = 15 + bend; a <= 15 + bend + thick; a++) {
                c.at(a, across, tone(GOLD, 0.7f - 0.03f * across + (a == 15 + bend + thick ? 0.15f : -0.12f)));
            }
        }
        c.along(14, 18, 2, (a, x) -> Math.abs(x) <= 1 && a > 14 && a < 18 ? tone(LAMP, 1.0f - 0.2f * Math.abs(x)) : tone(GOLD, 0.6f - 0.12f * x));
        c.along(19, 60, 3, (a, x) -> {
            if (Math.abs(x) > (60 - a) * 0.5f) {
                return 0;
            }
            if (x == 0 && a < 48) {
                return tone(GOLD, a % 6 < 4 ? 0.8f : 0.55f);
            }
            float t = x < 0 ? 0.98f : 0.62f;
            return tone(STEEL, t - (Math.abs(x) == 1 ? 0.14f : 0.0f) + (Math.floorMod(a, 17) < 2 ? 0.15f : 0.0f));
        });
        c.outline(0x232A40);
        c.save("lampbearer_longsword");
    }

    /** Half the width of the drop at this height, in model units; the foot is at 0 and the top at 28. */
    private static double drop(double h) {
        if (h > 21.0) {
            double up = (h - 21.0) / 7.0;
            return 7.0 * Math.sqrt(Math.max(0.0, 1.0 - up * up * 0.94));
        }
        return 7.0 * Math.pow(Math.max(0.0, h / 21.0), 0.62);
    }

    private static void vigilShield() throws IOException {
        Forge f = new Forge("vigil_shield", 2);
        Sketch face = new Sketch(1.0, -6.0, 28, 56, 2);
        IntBinaryOperator window = (x, y) -> y >= 13 && y <= 17 && x >= 8 && x <= 19 ? 1 : 0;
        face.paint((x, y) -> {
            double h = (55.5 - y) / 2.0;
            boolean slit = window.applyAsInt(x, y) == 1 && (x - 8) % 4 != 3;
            return Math.abs(x - 13.5) / 2.0 < drop(h) && !slit ? 1 : 0;
        });
        Sketch outline = new Sketch(1.0, -6.0, 28, 56, 2);
        outline.paint((x, y) -> Math.abs(x - 13.5) / 2.0 < drop((55.5 - y) / 2.0) ? 1 : 0);
        face.shade((x, y, d) -> {
            Edge o = outline.edge(x, y);
            // The light follows the curve of the whole rim, not every step of its pixels
            float lit = 0.6f * (13.5f - x) / 14.0f + 0.8f * (22.0f - y) / 28.0f;
            if (o.distance() < 2.0f) {
                boolean rivet = y % 8 == 4 && o.distance() >= 1.0f && o.distance() < 1.4f;
                return tone(GOLD, rivet ? 1.0f : (o.distance() < 1.0f ? 0.68f : 0.5f) + 0.28f * lit);
            }
            if (o.distance() < 3.0f) {
                return tone(WHITE, 0.45f - 0.12f * lit);
            }
            boolean frame = y >= 11 && y <= 19 && x >= 6 && x <= 21;
            if (frame) {
                boolean outer = y == 11 || y == 19 || x == 6 || x == 21;
                return tone(GOLD, outer ? (y == 11 || x == 6 ? 0.92f : 0.45f) : 0.66f, x, y);
            }
            int gold = lampSign(x, y);
            if (gold > 0) {
                return gold == 2 ? tone(LAMP, 0.85f, x, y) : tone(GOLD, 0.72f + (lampSign(x, y - 1) == 0 ? 0.2f : 0.0f), x, y);
            }
            if (lampSign(x, y - 1) > 0 || lampSign(x - 1, y) > 0) {
                return tone(WHITE, 0.5f, x, y);
            }
            // White lacquer over beaten steel: a light that runs down the ridge, small dents, chips along the seams
            float ridge = Math.abs(x - 13.5f);
            float t = 0.9f - 0.012f * ridge * ridge * 0.45f - 0.004f * y;
            t += 0.1f * (value(x * 0.16f, y * 0.13f, 5) - 0.5f) + (x < 14 ? 0.06f : -0.05f);
            if (x == 13 || x == 14) {
                t += x == 13 ? 0.08f : -0.12f;
            }
            if (grain(x, y, 9) > 0.985f) {
                t -= 0.3f;
            }
            return tone(WHITE, t);
        });
        face.reverse((x, y, d) -> {
            Edge o = outline.edge(x, y);
            if (o.distance() < 2.0f) {
                return tone(GOLD, o.distance() < 1.0f ? 0.46f : 0.34f);
            }
            if (y >= 11 && y <= 19 && x >= 6 && x <= 21) {
                return tone(IRON, 0.55f, x, y);
            }
            // Ash boards, lined with navy cloth where the arm rests
            if (y >= 22 && y <= 38 && Math.abs(x - 13.5) < 7) {
                boolean seam = y == 22 || y == 38 || Math.abs(x - 13.5) > 6;
                return tone(seam ? GOLD : NAVY, seam ? 0.5f : 0.45f + 0.25f * (value(x * 0.5f, y * 0.4f, 3) - 0.5f), x, y);
            }
            float t = 0.52f + 0.2f * (value(x * 0.9f, y * 0.12f, 2) - 0.5f) - (x % 5 == 0 ? 0.22f : 0.0f);
            return tone(new int[]{0x4A3A2C, 0x6B5540, 0x8D7358, 0xB09574, 0xD0B794}, t, x, y);
        });
        Turn left = new Turn('y', 22.5, 4.5, 0.0, 7.5);
        Turn right = new Turn('y', -22.5, 11.5, 0.0, 7.5);
        f.panel(face, 7, 21, 7.5, 8.25, null);
        f.panel(face, 0, 7, 7.5, 8.25, left);
        f.panel(face, 21, 28, 7.5, 8.25, right);
        Selection rim = (x, y) -> outline.edge(x, y).distance() < 2.0f;
        f.raise(face, (x, y) -> x >= 7 && x < 21 && (rim.test(x, y) || lampSign(x, y) > 0 || (y >= 11 && y <= 19 && x >= 6 && x <= 21)), 7.5, 7.5, 0.45, null);
        f.raise(face, (x, y) -> x < 7 && rim.test(x, y), 7.5, 7.5, 0.45, left);
        f.raise(face, (x, y) -> x >= 21 && rim.test(x, y), 7.5, 7.5, 0.45, right);
        f.box(7.25, 5.75, 6.7, 8.75, 7.75, 7.1, s -> ramp(LAMP, 1.0f - 0.25f * Math.abs(s.sideways()) - 0.12f * s.j, s)).glow();
        straps(f, 8.25, GOLD);

        Hold display = new Hold()
                .shield("thirdperson_righthand", -18, -90, -90, 0.95, 1.0, 0.0, -1.0)
                .put("firstperson_righthand", 0, 14, 4, 2.0, -1.5, -4.0, 0.8)
                .put("ground", 0, 0, 0, 0, 4, 0, 0.45)
                .put("fixed", 0, 0, 0, 0, 0, -2, 0.75)
                .put("head", 0, 180, 0, 0, 10, 0, 1.0);
        f.write(display);
        shieldItem("vigil_shield");

        Canvas c = new Canvas();
        for (int y = 0; y < 30; y++) {
            for (int x = 0; x < 24; x++) {
                double h = (29.5 - y) / 30.0 * 28.0;
                double half = drop(h) * 1.5;
                double off = Math.abs(x + 0.5 - 12.0);
                if (off >= half) {
                    continue;
                }
                boolean edge = off + 1.0 >= half || drop((30.5 - y) / 30.0 * 28.0) * 1.5 <= off || drop((28.5 - y) / 30.0 * 28.0) * 1.5 <= off;
                int color;
                if (edge) {
                    color = tone(GOLD, 0.72f - 0.018f * (x - 12) - 0.012f * y);
                } else if (y >= 7 && y <= 11 && x >= 6 && x <= 17) {
                    boolean slit = y >= 8 && y <= 10 && x >= 7 && x <= 16 && (x - 7) % 3 != 2;
                    color = slit ? 0xFF1A2036 : tone(GOLD, y == 7 ? 0.95f : y == 11 ? 0.45f : 0.7f);
                } else if (x >= 8 && x <= 15 && y >= 13 && y < 13 + SMALL_LAMP.length && SMALL_LAMP[y - 13].charAt(x - 8) != '.') {
                    color = switch (SMALL_LAMP[y - 13].charAt(x - 8)) {
                        case 'g' -> tone(GOLD, x < 12 ? 0.62f : 0.42f);
                        case 'd' -> tone(GOLD, 0.12f);
                        case 'l' -> tone(LAMP, 0.16f);
                        default -> tone(LAMP, y > 19 ? 0.72f : 0.5f);
                    };
                } else {
                    float near = (float) (half - off);
                    color = tone(WHITE, (x < 12 ? 0.98f : 0.74f) - 0.006f * y - (near < 2.0f ? x < 12 ? 0.16f : 0.2f : 0.0f));
                }
                c.set(x + 4, y + 1, color);
            }
        }
        c.outline(0x2A2236);
        c.save("vigil_shield");
    }

    /** The same lamp in the few pixels of the inventory: gold, dark bars, light, and the flame in it. */
    private static final String[] SMALL_LAMP = {
            "...dd...",
            "..d..d..",
            "...dd...",
            ".gggggg.",
            "dddddddd",
            ".dlffld.",
            ".dlffld.",
            ".dffffd.",
            ".dlffld.",
            "dddddddd",
            "..gggg.."
    };

    /** The lamp on the shield of the vigil: 1 where there is gold, 2 where there is light. */
    private static int lampSign(int x, int y) {
        int dx = x < 14 ? 13 - x : x - 14;
        int dy = y - 22;
        if (dy < 0 || dy > 24 || dx > 5) {
            return 0;
        }
        String[] half = {"1", "11", "1", "111", "1111", "2.11", "22.1", "22.1", "22.1", "22.1", "2.11", "1111", "111", "1", "11", "1", "1", "111", "1", "1", "11", "1", "1", "1", "1"};
        String row = half[dy];
        return dx < row.length() && row.charAt(dx) != '.' ? row.charAt(dx) - '0' : 0;
    }

    private static void straps(Forge f, double back, int[] metal) {
        f.box(5.0, 9.5, back, 6.0, 11.0, back + 1.5, s -> ramp(LEATHER, 0.55f, s));
        f.box(10.0, 9.5, back, 11.0, 11.0, back + 1.5, s -> ramp(LEATHER, 0.55f, s));
        f.box(5.0, 9.5, back + 1.5, 11.0, 11.0, back + 2.0, s -> s.i % 5 == 2 && s.rows > 1 && s.j == 1 ? ramp(metal, 0.85f, s) : ramp(LEATHER, 0.7f - 0.2f * s.j, s));
        f.box(6.0, 4.5, back, 6.75, 5.5, back + 1.75, s -> ramp(metal, 0.5f, s));
        f.box(9.25, 4.5, back, 10.0, 5.5, back + 1.75, s -> ramp(metal, 0.5f, s));
        f.box(6.0, 4.5, back + 1.25, 10.0, 5.5, back + 2.25, s -> s.i % 3 == 0 ? ramp(LEATHER, 0.25f, s) : ramp(LEATHER, 0.75f - 0.25f * s.j, s));
    }

    private static void shieldItem(String name) throws IOException {
        JsonObject item = twoFaced(name, name + "_in_hand", null);
        JsonArray overrides = new JsonArray();
        overrides.add(override("minecraft:blocking", 1.0, null, 0.0, name + "_blocking"));
        item.add("overrides", overrides);
        write(name, item);
        write(name + "_blocking", twoFaced(name, name + "_in_hand", new Hold()
                .put("thirdperson_righthand", 41, -38, 3, 2, 0.4, -0.3, 0.95)
                .put("firstperson_righthand", 0, 4, 0, -4.0, -0.5, -4.0, 0.85)));
    }

    // ---- The black arms -------------------------------------------------------------------------------

    /** The loophole for a crossbow: a narrow upright slit, wider at its foot. */
    private static boolean loophole(int x, int y, int grown) {
        int dx = Math.min(Math.abs(x - 14), Math.abs(x - 15));
        return y >= 7 - grown && y <= 20 + grown && dx <= grown || y >= 17 - grown && y <= 20 + grown && dx <= 1 + grown;
    }

    private static boolean tower(int x, int y) {
        int cut = 7;
        int dx = Math.min(x, 29 - x);
        int dy = Math.min(y, 55 - y);
        return dx >= 0 && dy >= 0 && dx + dy >= cut;
    }

    private static void obsidianShield() throws IOException {
        Forge f = new Forge("obsidian_shield", 2);
        Sketch outline = new Sketch(0.5, -6.0, 30, 56, 2);
        outline.paint((x, y) -> tower(x, y) ? 1 : 0);
        Selection band = (x, y) -> (y >= 13 && y <= 15 || y >= 40 && y <= 42) && !loophole(x, y, 2);
        Selection spine = (x, y) -> x >= 13 && x <= 16;
        Sketch face = new Sketch(0.5, -6.0, 30, 56, 2);
        face.paint((x, y) -> tower(x, y) && !loophole(x, y, 0) ? 1 : 0);
        face.shade((x, y, d) -> {
            Edge o = outline.edge(x, y);
            if (o.distance() < 2.0f) {
                return tone(IRON, 0.5f + 0.35f * o.lit() + (o.distance() < 1.0f ? 0.1f : -0.08f), x, y);
            }
            if (loophole(x, y, 2)) {
                boolean inner = loophole(x, y, 1);
                boolean light = !loophole(x - 1, y - 1, inner ? 1 : 2) || !loophole(x, y - 1, inner ? 1 : 2);
                return inner ? tone(RUNE, 0.12f) : tone(COPPER, light ? 0.85f : 0.42f);
            }
            if (spine.test(x, y)) {
                float t = x == 13 ? 0.72f : x == 14 ? 0.55f : x == 15 ? 0.36f : 0.2f;
                return tone(IRON, t + ((y + 2) % 9 == 0 ? -0.2f : 0.0f), x, y);
            }
            if (band.test(x, y)) {
                boolean rivet = x % 6 == 4 && (y == 14 || y == 41);
                float t = y == 13 || y == 40 ? 0.78f : y == 15 || y == 42 ? 0.24f : 0.5f;
                float worn = 0.22f * (value(x * 0.4f, y * 0.7f, 8) - 0.5f);
                return tone(COPPER, rivet ? 0.98f : t + worn, x, y);
            }
            return facets(x, y, 6.5f, 21);
        });
        face.reverse((x, y, d) -> {
            Edge o = outline.edge(x, y);
            if (o.distance() < 2.0f || band.test(x, y)) {
                return tone(IRON, 0.38f + 0.2f * o.lit() + (x % 6 == 4 && band.test(x, y) ? 0.25f : 0.0f), x, y);
            }
            if (loophole(x, y, 2)) {
                return tone(IRON, loophole(x, y, 1) ? 0.3f : 0.62f);
            }
            if (y >= 29 && y <= 43 && x >= 7 && x <= 22) {
                boolean seam = y == 29 || y == 43 || x == 7 || x == 22;
                return tone(LEATHER, (seam ? 0.75f : 0.4f) + 0.2f * (value(x * 0.5f, y * 0.5f, 6) - 0.5f));
            }
            return tone(OBSIDIAN, 0.34f + 0.2f * (value(x * 0.15f, y * 0.9f, 4) - 0.5f) - (y % 8 == 0 ? 0.18f : 0.0f), x, y);
        });
        Turn left = new Turn('y', 22.5, 4.0, 0.0, 7.5);
        Turn right = new Turn('y', -22.5, 12.0, 0.0, 7.5);
        f.panel(face, 7, 23, 7.5, 8.5, null);
        f.panel(face, 0, 7, 7.5, 8.5, left);
        f.panel(face, 23, 30, 7.5, 8.5, right);
        Selection proud = (x, y) -> outline.edge(x, y).distance() < 2.0f || band.test(x, y);
        f.raise(face, (x, y) -> x >= 7 && x < 23 && (proud.test(x, y) || loophole(x, y, 2)), 7.5, 7.5, 0.5, null);
        f.raise(face, (x, y) -> x < 7 && proud.test(x, y), 7.5, 7.5, 0.5, left);
        f.raise(face, (x, y) -> x >= 23 && proud.test(x, y), 7.5, 7.5, 0.5, right);
        f.raise(face, (x, y) -> spine.test(x, y) && !proud.test(x, y) && !loophole(x, y, 2), 7.5, 7.5, 0.9, null);
        // The embers glow along both sides of the slit; through the slit itself one can see
        for (int side = -1; side <= 1; side += 2) {
            double x = side < 0 ? 7.5 : 8.45;
            f.box(x, 13.5, 7.55, x + 0.05, 18.5, 8.4, s -> ramp(RUNE, 0.42f + 0.2f * s.noise(2) + 0.02f * s.j, s)).glow();
        }
        f.box(7.0, 11.5, 7.55, 9.0, 11.55, 8.4, s -> ramp(RUNE, 0.6f, s)).glow();
        Sketch embers = new Sketch(0.5, -6.0, 30, 56, 2);
        embers.paint((x, y) -> loophole(x, y, 1) && !loophole(x, y, 0) ? 1 : 0);
        embers.shade((x, y, d) -> tone(RUNE, 0.12f + 0.022f * (y - 6) + 0.3f * (value(x * 0.7f, y * 0.45f, 6) - 0.35f)));
        f.sign(embers, 6.97, 6.97);
        straps(f, 8.5, COPPER);
        f.write(new Hold()
                .shield("thirdperson_righthand", -18, -90, -90, 0.95, 1.0, 0.0, -1.0)
                .put("firstperson_righthand", 0, 14, 4, 2.0, -1.5, -4.0, 0.8)
                .put("ground", 0, 0, 0, 0, 4, 0, 0.45)
                .put("fixed", 0, 0, 0, 0, 0, -2, 0.75)
                .put("head", 0, 180, 0, 0, 10, 0, 1.0));
        shieldItem("obsidian_shield");

        Canvas c = new Canvas();
        for (int y = 0; y < 30; y++) {
            for (int x = 0; x < 20; x++) {
                int dx = Math.min(x, 19 - x);
                int dy = Math.min(y, 29 - y);
                if (dx + dy < 4) {
                    continue;
                }
                int color;
                if (dx + dy < 5 || dx == 0 || dy == 0) {
                    color = tone(IRON, x + y < 24 ? 0.78f : 0.42f);
                } else if (x >= 8 && x <= 11 && y >= 6 && y <= 14 || x >= 7 && x <= 12 && y >= 12 && y <= 15) {
                    boolean slit = (x == 9 || x == 10) && y >= 7 && y <= 14 || x >= 8 && x <= 11 && y >= 13 && y <= 14;
                    color = slit ? tone(RUNE, 0.35f + 0.07f * (y - 6)) : tone(COPPER, x + y < 19 ? 0.72f : 0.4f);
                } else if (y == 8 || y == 9 || y == 21 || y == 22) {
                    boolean upper = y == 8 || y == 21;
                    color = x % 4 == 1 && upper ? tone(COPPER, 1.0f) : tone(COPPER, upper ? 0.68f : 0.32f);
                } else if (x == 9 || x == 10) {
                    color = tone(IRON, x == 9 ? 0.72f : 0.25f);
                } else {
                    color = facets(x + 40, y, 4.5f, 33);
                }
                c.set(x + 6, y + 1, color);
            }
        }
        c.outline(0x050408);
        c.save("obsidian_shield");
    }

    private static void halberd() throws IOException {
        Forge f = new Forge("irongate_halberd", 2);
        f.rod(-16.0, -14.5, 0.25, s -> ramp(IRON, 0.85f - 0.1f * s.j, s));
        f.rod(-14.5, -12.5, 0.75, s -> cylinder(IRON, s, s.j == 0 ? 0.85f : 0.5f));
        double[][] shaft = {{-12.5, -4.0}, {4.0, 18.0}};
        for (double[] part : shaft) {
            f.rod(part[0], part[1], 0.5, s -> ramp(OBSIDIAN, 0.55f - 0.2f * s.i + 0.25f * (value(s.around() * 2.0f, (float) s.y * 0.6f, 7) - 0.5f), s));
        }
        f.rod(-4.0, 4.0, 0.6, s -> wrap(s, LEATHER, COPPER));
        for (double ring : new double[]{-12.5, -4.5, 4.0, 11.0}) {
            f.rod(ring, ring + 0.5, 0.75, s -> cylinder(COPPER, s, 0.7f));
        }
        // Long straps run down the shaft, so that a sword cannot cut the head off
        f.box(7.25, 12.5, 7.75, 8.75, 18.0, 8.25, s -> ramp(IRON, 0.7f - (s.j % 5 == 2 ? 0.35f : 0.0f), s));
        f.box(7.25, 18.0, 7.25, 8.75, 27.0, 8.75, s -> s.j % 6 < 1 ? ramp(COPPER, 0.8f, s) : s.j % 6 == 1 ? ramp(COPPER, 0.4f, s)
                : ramp(IRON, 0.62f - 0.15f * s.i + (s.j % 6 == 4 && s.i == 1 ? 0.4f : 0.0f), s));
        f.rod(27.0, 27.75, 1.0, s -> cylinder(COPPER, s, 0.72f));

        // The half moon, and behind it the hook that takes a rider by the shoulder
        Sketch head = new Sketch(0.0, 14.5, 33, 34, 2);
        head.paint((x, y) -> {
            double px = 0.25 + x * 0.5;
            double py = 14.5 + (33.5 - y) * 0.5;
            double outer = Math.hypot(px - 8.2, py - 22.75);
            double inner = Math.hypot((px - 6.6) * 0.92, py - 22.75);
            boolean moon = px > 9.2 && outer < 7.55 && inner > 5.3;
            boolean neck = px > 8.0 && px < 13.0 && Math.abs(py - 22.75) < 1.4 + Math.max(0.0, px - 10.5) * 0.5;
            boolean hook = px < 8.0 && px > 1.6 && py < 24.4 - (8.0 - px) * 0.12 - Math.pow((8.0 - px) / 6.4, 2) * 2.2
                    && py > 22.0 - Math.pow((8.0 - px) / 6.4, 2) * 3.2;
            return moon || neck || hook ? 1 : 0;
        });
        head.shade((x, y, d) -> {
            double px = 0.25 + x * 0.5;
            double py = 14.5 + (33.5 - y) * 0.5;
            double outer = Math.hypot(px - 8.2, py - 22.75);
            if (px > 9.2 && outer > 6.55) {
                // Ground to a bright edge, and never quite clean
                return tone(IRON, 0.95f - (grain(x, y, 4) > 0.9f ? 0.3f : 0.0f), x, y);
            }
            if (px > 9.2 && outer > 6.0) {
                return tone(IRON, 0.3f, x, y);
            }
            if (d.distance() < 1.0f) {
                return tone(IRON, 0.55f + 0.35f * d.lit(), x, y);
            }
            if (px > 9.2 && Math.abs(outer - 5.5) < 0.3) {
                return tone(COPPER, 0.7f, x, y);
            }
            return tone(IRON, 0.36f + 0.25f * (value(x * 0.35f, y * 0.35f, 12) - 0.5f), x, y);
        });
        f.plate(head, 7.75, 8.25, null);
        f.raise(head, (x, y) -> {
            double px = 0.25 + x * 0.5;
            double py = 14.5 + (33.5 - y) * 0.5;
            return px > 8.5 && Math.hypot(px - 8.2, py - 22.75) <= 6.0 || px < 8.0 && px > 4.5;
        }, 7.75, 8.25, 0.2, null);
        Sketch spike = new Sketch(7.0, 27.75, 4, 8, 2);
        spike.paint((x, y) -> y >= 5 || x == 1 || x == 2 ? 1 : 0);
        spike.shade((x, y, d) -> tone(IRON, (x < 2 ? 1.0f : 0.68f) - (y == 7 ? 0.25f : 0.0f)));
        f.plate(spike, 7.65, 8.35, null);
        f.write(new Hold()
                .hand("thirdperson_righthand", 58, 90, 0, 1.12, 0.0, 0.0, -1.5, 1.0)
                .hand("firstperson_righthand", -26, 112, 0, 0.9, 0.0, 1.0, -2.0, -2.0)
                .put("ground", 0, 0, 90, 0, 2, 0, 0.45)
                .put("fixed", 0, 180, -45, 0, 0, 0, 0.8)
                .put("head", 0, 0, 0, 0, 14, 0, 1.0));
        write("irongate_halberd", twoFaced("irongate_halberd", "irongate_halberd_in_hand", null));

        Canvas c = new Canvas();
        c.along(0, 3, 1, (a, x) -> tone(IRON, 0.8f - 0.25f * x));
        c.along(4, 34, 1, (a, x) -> a > 12 && a < 22 ? tone(LEATHER, a % 3 == 0 ? 0.3f : 0.9f - 0.2f * x)
                : a == 12 || a == 22 || a == 30 ? tone(COPPER, 0.75f - 0.2f * x) : tone(OBSIDIAN, 0.72f - 0.2f * x));
        for (int a = 24; a <= 60; a++) {
            for (int x = -14; x <= 16; x++) {
                double r = Math.hypot(a - 42, x);
                double hollow = Math.hypot(a - 42, (x + 3.0) * 0.95);
                boolean moon = x > 2 && r < 13.6 && hollow > 10.0;
                boolean neck = x > 0 && x < 12 && Math.abs(a - 42) < 3;
                if (moon || neck) {
                    c.at(a, x, r > 11.9 ? tone(IRON, 1.0f) : r > 10.6 ? tone(IRON, 0.7f) : moon && r > 9.2 ? tone(COPPER, 0.6f) : tone(IRON, 0.42f));
                }
                double back = -x / 12.0;
                if (x < 0 && x > -12 && a < 45 - back * back * 5 && a > 40 - back * back * 7) {
                    c.at(a, x, tone(IRON, a > 42 - back * back * 5 ? 0.9f : 0.45f));
                }
            }
        }
        c.along(33, 51, 1, (a, x) -> a % 5 == 0 ? tone(COPPER, 0.85f - 0.2f * x) : tone(IRON, 0.68f - 0.2f * x));
        c.along(52, 53, 2, (a, x) -> tone(COPPER, 0.75f - 0.12f * x));
        c.along(54, 60, 1, (a, x) -> a > 57 && x != 0 ? 0 : tone(IRON, 0.95f - 0.25f * x));
        c.outline(0x0A090D);
        c.save("irongate_halberd");
    }

    private static void cleaver() throws IOException {
        Forge f = new Forge("obsidian_cleaver", 2);
        f.rod(-16.0, -14.5, 1.0, s -> s.isEdge() ? ramp(COPPER, 0.85f, s) : ramp(COPPER, 0.35f, s));
        f.box(7.4, -14.5, 7.4, 8.6, -5.5, 8.6, s -> wrap(s, LEATHER, IRON));
        f.rod(-10.25, -9.75, 0.85, s -> cylinder(COPPER, s, 0.7f));
        Sketch guard = new Sketch(3.0, -6.0, 20, 6, 2);
        guard.paint((x, y) -> (y >= 1 || x < 4 || x > 15) && (y < 5 || x > 2 && x < 17) && !(y == 5 && (x < 5 || x > 14)) ? 1 : 0);
        guard.shade((x, y, d) -> tone(IRON, 0.5f + 0.4f * d.lit() + ((x == 6 || x == 13) && y == 3 ? 0.45f : 0.0f), x, y));
        f.plate(guard, 7.0, 9.0, null);

        // As long as a man, one edge only, the point where the back ends
        Sketch blade = new Sketch(4.0, -3.0, 17, 70, 2);
        blade.paint((x, y) -> {
            double belly = 12.0 + 4.6 * Math.pow(Math.max(0.0, (62.0 - y) / 62.0), 0.8);
            if (y < 16) {
                belly = Math.min(belly, 1.5 + y * 0.96);
            }
            boolean notch = y > 60 && x > 10 && x > 10 + (y - 60) * 0.0;
            boolean chip = y == 33 && x >= 14 || (y == 34 || y == 32) && x >= 15 || y == 47 && x >= 13;
            return x < belly && !notch && !chip ? 1 : 0;
        });
        blade.shade((x, y, d) -> {
            int back = x;
            double edge = d.toward(1, 0);
            if (back < 3) {
                boolean rivet = back == 1 && y % 8 == 5;
                return rivet ? tone(COPPER, 1.0f, x, y) : tone(COPPER, (back == 0 ? 0.68f : back == 1 ? 0.5f : 0.28f) + 0.16f * (value(x * 0.5f, y * 0.35f, 3) - 0.5f), x, y);
            }
            if (y < 60 && (edge < 3.0 || y < 17 && d.distance() < 2.5f)) {
                // Knapped, not ground: the edge catches light in short flakes
                float flake = value(y * 0.45f, x * 0.8f, 14);
                return tone(OBSIDIAN, d.distance() < 1.0f ? 0.98f - 0.25f * flake : 0.5f + 0.45f * flake, x, y);
            }
            return facets(x, y, 5.5f, 61);
        });
        f.plate(blade, 7.75, 8.25, null);
        f.raise(blade, (x, y) -> x <= 10 && !(y < 17 && blade.edge(x, y).distance() < 2.5f), 7.75, 8.25, 0.35, null);
        f.raise(blade, (x, y) -> x < 3 && y > 3, 7.4, 8.6, 0.2, null);
        Sketch words = new Sketch(5.75, 0.5, 5, 48, 2);
        words.paint((x, y) -> y % 9 < 7 && y / 9 < 5 && RUNES[y / 9][y % 9].charAt(x) == '#' ? 1 : 0);
        words.shade((x, y, d) -> tone(RUNE, 0.45f + 0.1f * (4 - y / 9) * 0.5f + 0.25f * value(x * 0.9f, y * 0.5f, 17), x, y));
        f.sign(words, 7.35, 8.65);
        f.write(new Hold()
                .hand("thirdperson_righthand", 52, 90, 0, 0.85, -8.5, 0.0, -1.5, 1.0)
                .hand("firstperson_righthand", -24, 114, 0, 0.72, -9.0, 1.0, -3.0, -2.0)
                .put("ground", 0, 0, 90, 0, 2, 0, 0.45)
                .put("fixed", 0, 180, -45, 0, 0, 0, 0.8)
                .put("head", 0, 0, 0, 0, 14, 0, 1.0));
        write("obsidian_cleaver", twoFaced("obsidian_cleaver", "obsidian_cleaver_in_hand", null));

        Canvas c = new Canvas();
        c.along(0, 2, 2, (a, x) -> tone(COPPER, 0.75f - 0.12f * x));
        c.along(3, 15, 1, (a, x) -> a == 9 ? tone(COPPER, 0.8f) : tone(LEATHER, a % 3 == 0 ? 0.25f : 0.85f - 0.2f * x));
        c.along(16, 18, 7, (a, x) -> Math.abs(x) == 5 && a == 17 ? tone(COPPER, 0.95f) : tone(IRON, 0.75f - 0.05f * x - (a == 16 ? 0.25f : 0.0f)));
        for (int a = 19; a <= 56; a++) {
            for (int x = -5; x <= 9; x++) {
                double belly = Math.min(4.6 + (a - 19) * 0.12, (56 - a) * 0.9 - 4.5);
                if (x > belly) {
                    continue;
                }
                int color;
                if (x <= -4) {
                    color = a % 6 == 1 && x == -5 ? tone(COPPER, 1.0f) : tone(COPPER, x == -5 ? 0.72f : 0.42f);
                } else if (x > belly - 1.1) {
                    color = tone(OBSIDIAN, a % 7 < 2 ? 0.8f : 1.0f);
                } else if (x > belly - 2.2) {
                    color = tone(OBSIDIAN, 0.72f);
                } else {
                    // Three of the signs, small: a stem with a different branch each
                    int step = Math.floorMod(a - 22, 9);
                    int sign = Math.floorDiv(a - 22, 9);
                    boolean branch = sign == 0 ? x == step - 1 || x == 3 - step : sign == 1 ? step == 2 && Math.abs(x) <= 2 || step == 4 && x == 2 : x == 6 - step;
                    boolean rune = a >= 22 && a < 48 && step < 7 && x >= -2 && x <= 2 && (x == 0 && step < 6 || branch);
                    color = rune ? tone(RUNE, x == 0 ? 0.8f : 0.5f) : facets(a, x + 20, 5.0f, 71);
                }
                c.at(a, x, color);
            }
        }
        c.outline(0x050408);
        c.save("obsidian_cleaver");
    }

    // ---- The crossbow ---------------------------------------------------------------------------------

    private static void crossbow() throws IOException {
        String name = "silent_crossbow";
        Hold display = new Hold()
                .put("thirdperson_righthand", -84, 0, -17, 0.8, 1.2, -2.6, 0.85)
                .put("firstperson_righthand", -84, 0, 4, 0.5, 4.2, -2.0, 0.68)
                .put("ground", -90, 0, 0, 0, 2, 0, 0.5)
                .put("fixed", 0, 180, -45, 0, 0, 0, 0.8)
                .put("head", -90, 0, 0, 0, 14, 0, 1.0);
        String[] variants = {"", "_pulling_0", "_pulling_1", "_pulling_2", "_arrow", "_firework"};
        float[] pulls = {0.0f, 0.3f, 0.7f, 1.0f, 1.0f, 1.0f};
        int[] loads = {0, 0, 0, 0, 1, 2};
        for (int i = 0; i < variants.length; i++) {
            crossbowInHand(name + variants[i], pulls[i], loads[i], i, display);
            crossbowSprite(name + variants[i], pulls[i], loads[i]);
            JsonObject item = twoFaced(name + variants[i], name + variants[i] + "_in_hand", null);
            if (i == 0) {
                JsonArray overrides = new JsonArray();
                overrides.add(override("minecraft:pulling", 1.0, null, 0.0, name + "_pulling_0"));
                overrides.add(override("minecraft:pulling", 1.0, "minecraft:pull", 0.58, name + "_pulling_1"));
                overrides.add(override("minecraft:pulling", 1.0, "minecraft:pull", 1.0, name + "_pulling_2"));
                overrides.add(override("minecraft:charged", 1.0, null, 0.0, name + "_arrow"));
                overrides.add(override("minecraft:charged", 1.0, "minecraft:firework", 1.0, name + "_firework"));
                item.add("overrides", overrides);
            }
            write(name + variants[i], item);
        }
    }

    /** Where the bow stands, half a pixel fine: how far its arm has come back at this distance from the middle. */
    private static double limb(double across, float pull) {
        double reach = 9.0 - 1.6 * pull;
        double t = across / reach;
        return t > 1.0 ? Double.NaN : 14.0 - (1.6 + 3.6 * pull) * Math.pow(t, 1.8);
    }

    private static void crossbowInHand(String name, float pull, int load, int stage, Hold display) throws IOException {
        Forge f = new Forge(name, 2);
        // The stock: black wood with a rail of copper, deeper where the cheek lies
        f.box(7.0, -4.0, 6.75, 9.0, 15.0, 8.25, s -> s.side == Spot.SOUTH && (s.i == 1 || s.i == 2) ? ramp(COPPER, s.i == 1 ? 0.62f : 0.35f, s)
                : ramp(OBSIDIAN, 0.5f + 0.25f * (value((float) s.y * 0.35f, s.i + s.side * 9.0f, 5) - 0.5f) + (s.i == 0 ? 0.12f : 0.0f), s));
        f.box(6.75, -4.0, 5.5, 9.25, 1.0, 8.0, s -> crossbowStock(s));
        f.box(7.0, -8.0, 4.75, 9.0, -4.0, 7.75, s -> crossbowStock(s));
        f.box(6.75, -8.5, 4.5, 9.25, -8.0, 8.0, s -> ramp(COPPER, 0.62f - 0.25f * s.sideways() * s.sideways(), s));
        for (double band : new double[]{3.0, 10.5}) {
            f.box(6.75, band, 6.5, 9.25, band + 1.0, 8.35, s -> ramp(IRON, s.j == 0 ? 0.8f : 0.45f, s));
        }
        // The lever that lets go
        f.box(7.75, -5.5, 5.0, 8.25, 1.0, 5.5, s -> ramp(COPPER, 0.6f, s)).turn('x', 22.5, 8.0, 1.0, 5.5);
        // A foot goes through the stirrup when the windlass is not enough
        Sketch stirrup = new Sketch(5.5, 15.0, 10, 7, 2);
        stirrup.paint((x, y) -> y < 2 && x > 0 && x < 9 || y >= 1 && (x < 2 || x > 7) ? 1 : 0);
        stirrup.shade((x, y, d) -> tone(IRON, 0.55f + 0.4f * d.lit(), x, y));
        f.plate(stirrup, 7.0, 7.75, null);

        Sketch bow = new Sketch(-1.5, 7.5, 38, 14, 2);
        bow.paint((x, y) -> {
            double across = Math.abs(x + 0.5 - 19.0) / 2.0;
            double at = limb(across, pull);
            double py = 14.5 - (y + 0.5) / 2.0;
            double half = 1.0 - 0.055 * across;
            return !Double.isNaN(at) && Math.abs(py - at + 0.6) < half ? 1 : 0;
        });
        bow.shade((x, y, d) -> {
            double across = Math.abs(x + 0.5 - 19.0) / 2.0;
            if (across > 7.6 - 1.6 * pull) {
                return tone(COPPER, 0.6f + 0.3f * d.lit(), x, y);
            }
            boolean lashed = (int) (across * 2) % 5 == 4;
            return lashed ? tone(LEATHER, 0.6f + 0.2f * d.lit(), x, y) : tone(IRON, 0.45f + 0.4f * d.lit(), x, y);
        });
        f.plate(bow, 7.0, 8.0, null);

        // The string, from tip to tip or to the claw
        double tip = 9.0 - 1.6 * pull - 0.5;
        double tipY = limb(tip, pull) - 0.6;
        double nock = pull == 0.0f ? tipY : tipY - 9.0 * pull;
        Sketch string = new Sketch(-1.5, -2.5, 38, 34, 2);
        string.paint((x, y) -> {
            double across = Math.abs(x + 0.5 - 19.0) / 2.0;
            double py = 14.5 - (y + 0.5) / 2.0;
            double at = nock + (tipY - nock) * across / tip;
            double slope = Math.abs(tipY - nock) / tip;
            return across <= tip + 0.25 && Math.abs(py - at) <= 0.26 * Math.max(1.0, slope) ? 1 : 0;
        });
        string.shade((x, y, d) -> tone(new int[]{0x6E6257, 0xB3A694, 0xE3D8C6}, 0.75f - 0.3f * ((x + y) % 2), x, y));
        f.sheet(string, 8.4, 8.6);

        // The windlass: a drum across the stock, two cranks, and cords that take the string back
        f.box(5.75, -3.5, 8.25, 10.25, -2.0, 9.75, s -> s.i % 3 == 0 ? ramp(IRON, 0.75f, s) : ramp(IRON, 0.32f + 0.15f * (s.j % 2), s));
        double turn = new double[]{0.0, 22.5, 45.0, -45.0, 0.0, 0.0}[stage];
        for (int side = -1; side <= 1; side += 2) {
            double x = side < 0 ? 5.0 : 10.25;
            f.box(x, -3.25, 8.5, x + 0.75, 0.75, 9.25, s -> ramp(COPPER, 0.72f - 0.06f * s.j, s)).turn('x', turn * side, 8.0, -2.75, 9.0);
            double grip = side < 0 ? 3.5 : 11.0;
            f.box(grip, -0.25, 8.4, grip + 1.5, 0.75, 9.4, s -> ramp(LEATHER, 0.7f - 0.2f * s.j, s)).turn('x', turn * side, 8.0, -2.75, 9.0);
        }
        if (stage >= 1 && stage <= 3) {
            for (double x : new double[]{7.0, 8.5}) {
                f.box(x, -2.0, 8.65, x + 0.5, nock, 8.9, s -> ramp(LEATHER, 0.95f - 0.4f * (s.j % 2), s));
            }
        }
        if (load == 1) {
            f.box(7.75, nock, 8.5, 8.25, 15.5, 9.0, s -> ramp(OBSIDIAN, 0.62f - 0.15f * s.i, s));
            f.box(7.5, 15.5, 8.25, 8.5, 17.0, 9.25, s -> ramp(COPPER, 0.9f - 0.12f * s.j, s));
            f.box(7.75, 17.0, 8.5, 8.25, 18.5, 9.0, s -> ramp(COPPER, 0.95f, s));
            f.box(7.0, nock + 0.5, 8.7, 9.0, nock + 3.0, 8.8, s -> ramp(RUNE, 0.35f - 0.05f * s.j, s));
            f.box(7.95, nock + 0.5, 8.5, 8.05, nock + 3.0, 9.75, s -> ramp(RUNE, 0.4f - 0.05f * s.j, s));
        } else if (load == 2) {
            f.box(7.75, nock, 8.5, 8.25, 9.0, 9.0, s -> ramp(new int[]{0x6B5540, 0x8D7358, 0xD0B794}, 0.6f, s));
            f.box(7.0, 9.0, 8.25, 9.0, 15.0, 10.25, s -> s.j % 4 < 2 ? ramp(RUNE, 0.4f, s) : ramp(WHITE, 0.8f, s));
            f.box(7.5, 15.0, 8.75, 8.5, 16.5, 9.75, s -> ramp(COPPER, 0.7f, s));
        }
        f.write(display);
    }

    private static int crossbowStock(Spot s) {
        if (s.isEdge() && s.columns > 2 && s.rows > 3) {
            return ramp(OBSIDIAN, s.i == 0 || s.j == 0 ? 0.8f : 0.3f, s);
        }
        if ((s.side == Spot.WEST || s.side == Spot.EAST) && s.columns > 4 && s.i == s.columns / 2 && s.j % 3 == 1) {
            return ramp(COPPER, 0.85f, s);
        }
        return ramp(OBSIDIAN, 0.45f + 0.3f * (value((float) s.y * 0.35f, s.i + s.side * 9.0f, 5) - 0.5f), s);
    }

    private static void crossbowSprite(String name, float pull, int load) throws IOException {
        Canvas c = new Canvas();
        // Drawn with the front to the upper right, and turned over at the end: the game's own points to the upper left
        int nock = Math.round(41 - 22 * pull);
        double reach = 16.0 - 2.5 * pull;
        for (int step = 0; step <= 200; step++) {
            // The string first, everything else lies on it
            double t = step / 200.0;
            double tipA = 47.0 - (6.0 + 9.0 * pull);
            c.near(nock + (tipA - nock) * t, reach * t, tone(new int[]{0x8D8272, 0xD8CDBA}, 0.9f));
            c.near(nock + (tipA - nock) * t, -reach * t, tone(new int[]{0x8D8272, 0xE8DECC}, 0.9f));
        }
        c.along(2, 5, 2, (a, x) -> tone(COPPER, 0.7f - 0.12f * x));
        c.along(6, 16, 3, (a, x) -> Math.abs(x) == 3 && a > 14 ? 0 : tone(OBSIDIAN, 0.72f - 0.1f * x));
        c.along(17, 51, 2, (a, x) -> a == 27 || a == 28 || a == 43 || a == 44 ? tone(IRON, 0.85f - 0.12f * x)
                : x == 0 ? tone(COPPER, 0.5f) : tone(OBSIDIAN, 0.74f - 0.13f * x));
        for (int step = -400; step <= 400; step++) {
            double t = step / 400.0;
            double a = 48.0 - (6.0 + 9.0 * pull) * Math.pow(Math.abs(t), 1.8);
            boolean end = Math.abs(t) > 0.86;
            int[] metal = end ? COPPER : IRON;
            c.near(a, reach * t, tone(metal, t < 0 ? 0.8f : 0.6f));
            c.near(a + 1.3, reach * t, tone(metal, t < 0 ? 0.98f : 0.8f));
            if (Math.abs(t) < 0.7) {
                c.near(a - 1.3, reach * t, tone(metal, 0.35f));
            }
        }
        c.along(52, 57, 4, (a, x) -> a > 55 || Math.abs(x) > 2 ? tone(IRON, a > 56 ? 0.9f : 0.62f - 0.05f * x) : 0);
        // The crank
        int crank = Math.round(pull * 4.0f);
        c.along(17, 19, 5, (a, x) -> tone(IRON, a == 18 ? 0.8f : 0.45f));
        for (int side = -1; side <= 1; side += 2) {
            c.at(18 + crank, 7 * side, tone(COPPER, 0.9f));
            c.at(17 + crank, 7 * side, tone(COPPER, 0.6f));
            c.at(17 + crank, 8 * side, tone(LEATHER, 0.9f));
            c.at(18 + crank, 8 * side, tone(LEATHER, 0.6f));
        }
        if (load == 1) {
            c.along(nock, 55, 0, (a, x) -> tone(IRON, 0.95f));
            c.along(nock + 1, nock + 6, 1, (a, x) -> tone(RUNE, 0.45f - 0.15f * x));
            c.along(55, 58, 1, (a, x) -> tone(COPPER, 0.95f - 0.15f * x));
            c.along(59, 61, 0, (a, x) -> tone(COPPER, 1.0f));
        } else if (load == 2) {
            c.along(nock, 40, 0, (a, x) -> tone(new int[]{0x8D7358, 0xD0B794}, 0.9f));
            c.along(40, 55, 2, (a, x) -> tone(a % 6 < 3 ? RUNE : WHITE, 0.62f - 0.1f * x));
            c.along(56, 59, 1, (a, x) -> tone(COPPER, 0.85f - 0.1f * x));
        }
        c.outline(0x060509);
        c.flip();
        c.save(name);
    }

    // ---- The great banners ----------------------------------------------------------------------------

    /** What a soldier carries, a quarter smaller, because a model may not be larger; the hand that holds it makes up for that. */
    private static void greatBanner(NationId nation) throws IOException {
        boolean white = nation == NationId.CANDELIS;
        String name = nation.key() + "_great_banner";
        int[] metal = white ? GOLD : COPPER;
        double k = 0.75;
        double bar = -16.0 + 52.0 * k;
        Forge f = new Forge(name, 2);
        f.rod(-16.0, -13.5, 0.8, s -> cylinder(metal, s, 0.62f));
        f.rod(-13.5, -6.0, 0.65, s -> wrap(s, white ? NAVY : LEATHER, metal));
        f.rod(-6.0, -5.5, 0.8, s -> cylinder(metal, s, 0.72f));
        // In two lengths, for a strip as high as the whole texture would leave no room for the bar
        f.rod(-5.5, 10.5, 0.65, s -> cylinder(white ? WHITE : IRON, s, white ? 0.82f : 0.42f));
        f.rod(10.5, 26.5, 0.65, s -> cylinder(white ? WHITE : IRON, s, white ? 0.82f : 0.42f));
        f.box(-1.0, bar - 0.5, 6.8, 17.0, bar + 0.5, 7.8, s -> (s.i + 1) % 9 < 2 && s.columns > 3 ? ramp(metal, 0.72f, s) : ramp(white ? WHITE : IRON, (white ? 0.85f : 0.45f) - 0.15f * s.j, s));
        f.box(7.0, bar - 1.0, 6.65, 9.0, bar + 1.0, 8.9, s -> ramp(metal, s.isEdge() ? 0.72f : 0.55f, s));
        for (int side = -1; side <= 1; side += 2) {
            double end = 8.0 + 9.4 * side;
            f.box(end - 0.75, bar - 0.75, 6.6, end + 0.75, bar + 0.75, 8.1, s -> ramp(metal, s.isEdge() ? 0.66f : 0.85f, s));
            // The cords that carry the ends of the bar
            f.box(side < 0 ? -1.2 : 8.0, 26.0, 7.5, side < 0 ? 8.0 : 17.2, 26.3, 7.8, s -> ramp(white ? GOLD : IRON, s.i % 2 == 0 ? 0.75f : 0.4f, s)).turn('z', -22.5 * side, 8.0, 26.15, 7.65);
            if (white) {
                f.box(end - 0.5, bar - 7.5, 6.85, end + 0.5, bar - 0.75, 7.85, s -> s.j < 2 ? ramp(GOLD, 0.9f, s) : s.j == 2 ? ramp(NAVY, 0.5f, s) : ramp(GOLD, 0.68f - 0.18f * s.i, s));
            } else {
                int salt = 41 + side;
                Sketch rag = new Sketch(end - 1.0, bar - 17.5, 4, 34, 2);
                rag.paint((x, y) -> y < 20 + 14 * grain(x, 3, salt) ? 1 : 0);
                rag.shade((x, y, d) -> BannerPainter.cloth(nation, 9.6f, 2.0f + (y + x * 3) % 28 * 0.6f, false));
                f.sheet(rag, 7.3, 7.4);
            }
        }
        // The same cloth as the one on the field, thread for thread
        Sketch cloth = new Sketch(8.0 - 8.25, bar - 22.5, 33, 45, 2);
        IntBinaryOperator thread = (x, y) -> BannerPainter.cloth(nation, (x - 16) / 2.0f / (float) k, (y + 0.5f) / 2.0f / (float) k, false);
        cloth.paint((x, y) -> thread.applyAsInt(x, y) >>> 24);
        cloth.shade((x, y, d) -> thread.applyAsInt(x, y));
        f.sheet(cloth, 6.55, 6.7);
        if (white) {
            f.rod(26.5, 27.25, 1.5, s -> cylinder(GOLD, s, 0.7f));
            f.rod(27.25, 29.5, 0.75, ArmsPainter::flame).glow();
            for (int c = 0; c < 4; c++) {
                double x = 8.0 + ((c & 1) == 0 ? -1.15 : 1.15);
                double z = 8.0 + (c < 2 ? -1.15 : 1.15);
                f.box(x - 0.25, 27.25, z - 0.25, x + 0.25, 29.5, z + 0.25, s -> ramp(GOLD, s.j < 2 ? 0.9f : 0.6f, s));
            }
            f.rod(29.5, 30.25, 1.6, s -> cylinder(GOLD, s, 0.8f));
            f.rod(30.25, 31.0, 0.85, s -> cylinder(GOLD, s, 0.6f));
            f.rod(31.0, 32.0, 0.35, s -> ramp(GOLD, 0.95f, s));
        } else {
            f.box(4.0, 26.5, 7.2, 12.0, 27.25, 8.8, s -> ramp(COPPER, 0.66f - 0.15f * s.j, s));
            Sketch grate = new Sketch(4.75, 27.25, 13, 8, 2);
            grate.paint((x, y) -> x % 3 == 0 || y == 3 || y == 6 ? y > 1 || x % 3 == 0 ? 1 : 0 : 0);
            grate.shade((x, y, d) -> tone(y == 3 || y == 6 ? COPPER : IRON, y == 0 ? 1.0f : 0.72f));
            f.sheet(grate, 7.75, 8.25);
            f.rod(27.25, 32.0, 0.35, s -> ramp(IRON, s.j < 2 ? 1.0f : 0.7f, s));
            for (int side = -1; side <= 1; side += 2) {
                double x = 8.0 + 3.5 * side;
                f.box(x - 0.6, 27.25, 7.4, x + 0.6, 31.0, 8.6, s -> s.j == 0 || s.side == Spot.UP ? ramp(COPPER, 0.8f, s) : ramp(OBSIDIAN, 0.65f - 0.2f * s.i, s));
            }
        }
        f.write(new Hold()
                .hand("thirdperson_righthand", 68, 0, 0, 1.3333, -8.0, 0.0, -1.5, 1.0)
                .hand("firstperson_righthand", -4, 158, 0, 0.5, -6.0, 2.0, 0.5, -5.0)
                .put("ground", 0, 0, 90, 0, 2, 0, 0.45)
                .put("fixed", 0, 0, 0, 0, 0, 0, 0.6)
                .put("head", 0, 0, 0, 0, 14, 0, 1.0));
        write(name, twoFaced(name, name + "_in_hand", null));

        // In the inventory it stands upright, all cloth: a pole would be a line like any other
        Canvas c = new Canvas();
        for (int y = 1; y < 31; y++) {
            c.set(15, y, tone(white ? WHITE : IRON, white ? 0.95f : 0.75f));
            c.set(16, y, tone(white ? WHITE : IRON, white ? 0.6f : 0.42f));
        }
        for (int y = 7; y < 27; y++) {
            for (int x = 6; x < 26; x++) {
                c.set(x, y, iconCloth(white, x - 15.5f, y - 7));
            }
        }
        for (int x = 4; x < 28; x++) {
            c.set(x, 5, tone(metal, x % 5 == 0 ? 0.95f : 0.75f));
            c.set(x, 6, tone(metal, 0.45f));
        }
        for (int y = 7; y < 13; y++) {
            for (int x : new int[]{4, 27}) {
                c.set(x, y, white ? tone(GOLD, y == 8 ? 0.3f : 0.7f) : tone(RUNE, 0.35f - 0.03f * y));
            }
        }
        if (white) {
            for (int y = 0; y < 5; y++) {
                for (int x = 14; x < 18; x++) {
                    c.set(x, y, y == 0 && (x == 14 || x == 17) ? 0 : y == 0 || y == 4 ? tone(GOLD, 0.8f) : tone(LAMP, x == 14 || x == 17 ? 0.35f : 0.9f));
                }
            }
        } else {
            for (int y = 0; y < 5; y++) {
                for (int x = 12; x < 20; x++) {
                    c.set(x, y, y == 4 || y == 2 ? tone(COPPER, 0.65f) : x == 12 || x == 19 || x % 3 == 0 ? tone(IRON, 0.85f) : 0);
                }
            }
        }
        c.outline(white ? 0x232A40 : 0x0A090D);
        c.save(name);
    }

    private static final String[] WHEEL_ICON = {
            "...######...",
            "..#..##..#..",
            ".#...##...#.",
            "#....OO....#",
            "#...OOOO...#",
            "####OLLO####",
            "####OLLO####",
            "#...OOOO...#",
            "#...####...#",
            ".#...##...#.",
            "..#..##..#..",
            "...######..."};
    private static final String[] GATE_ICON = {
            ".....##.....",
            "...##..##...",
            "#.#..##..#.#",
            "###.####.###",
            "##.#I##I#.##",
            "##.IrIIrI.##",
            "##.IIIIII.##",
            "##.IrIIrI.##",
            "##.IrIIrI.##",
            "##.IIIIII.##",
            "##.rrrrrr.##",
            "############"};

    private static int iconCloth(boolean white, float x, int y) {
        float across = Math.abs(x);
        float hem = white ? 14.5f + Math.min(4.5f, across * 0.6f) : 14.0f + 6.0f * grain((int) (x + 20.0f) / 2, 5, 43);
        if (y > hem) {
            return 0;
        }
        char sign = y >= 2 && y < 14 && across < 6.0f ? (white ? WHEEL_ICON : GATE_ICON)[y - 2].charAt((int) (x + 6.0f)) : '.';
        float fold = 0.08f * (float) Math.sin(x * 1.1f + 0.6f);
        if (white) {
            return switch (sign) {
                case '#' -> tone(GOLD, 0.62f - 0.02f * (x + y - 8));
                case 'O' -> tone(LAMP, 0.4f);
                case 'L' -> tone(LAMP, 0.95f);
                default -> across > 9.0f || y > hem - 1.0f ? tone(GOLD, 0.7f) : across > 7.8f && across < 9.0f ? tone(NAVY, 0.75f) : tone(WHITE, 0.86f + fold);
            };
        }
        return switch (sign) {
            case '#' -> tone(COPPER, 0.62f - 0.02f * (x + y - 8));
            case 'I' -> tone(IRON, 0.9f);
            case 'r' -> tone(RUNE, 0.12f);
            default -> across > 7.0f ? tone(RUNE, 0.26f + fold) : tone(IRON, 0.22f + fold);
        };
    }

    private static void realmBolt() throws IOException {
        BufferedImage out = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        // Laid out like the game's arrow: seen from the side in the first five rows, from behind in the next five
        for (int x = 0; x < 16; x++) {
            if (x >= 1 && x < 13) {
                out.setRGB(x, 2, tone(OBSIDIAN, x % 4 == 0 ? 0.95f : 0.72f));
            }
        }
        int[][] vane = {{1, 0}, {2, 0}, {3, 0}, {2, 1}, {3, 1}, {4, 1}, {2, 3}, {3, 3}, {4, 3}, {1, 4}, {2, 4}, {3, 4}};
        for (int[] p : vane) {
            out.setRGB(p[0], p[1], tone(RUNE, p[1] == 0 || p[1] == 4 ? 0.12f : 0.3f));
        }
        out.setRGB(5, 2, tone(COPPER, 0.7f));
        out.setRGB(11, 2, tone(COPPER, 0.55f));
        out.setRGB(12, 1, tone(COPPER, 0.7f));
        out.setRGB(12, 2, tone(COPPER, 0.95f));
        out.setRGB(12, 3, tone(COPPER, 0.4f));
        out.setRGB(13, 1, tone(COPPER, 0.95f));
        out.setRGB(13, 2, tone(COPPER, 1.0f));
        out.setRGB(13, 3, tone(COPPER, 0.55f));
        out.setRGB(14, 2, tone(COPPER, 0.9f));
        out.setRGB(15, 2, tone(COPPER, 0.75f));
        for (int i = 0; i < 5; i++) {
            out.setRGB(i, 5 + i, tone(RUNE, i == 2 ? 0.5f : 0.22f));
            out.setRGB(4 - i, 5 + i, tone(RUNE, i == 2 ? 0.5f : 0.22f));
        }
        out.setRGB(2, 7, tone(OBSIDIAN, 0.9f));
        SkinPainter.save(out, "entity/legion/realm_bolt.png");
    }

    // ---- Materials ------------------------------------------------------------------------------------

    static int tone(int[] ramp, float t) {
        int at = Math.round(Math.max(0.0f, Math.min(1.0f, t)) * (ramp.length - 1));
        return 0xFF000000 | ramp[at];
    }

    /** With a trace of dithering between two steps, so that wide plates do not look like contour lines. */
    static int tone(int[] ramp, float t, int x, int y) {
        float[] bayer = {-0.36f, 0.12f, 0.36f, -0.12f};
        return tone(ramp, t + bayer[(y & 1) * 2 + (x & 1)] * 0.55f / (ramp.length - 1));
    }

    private static int ramp(int[] ramp, float t, Spot s) {
        return tone(ramp, t, s.i, s.j);
    }

    private static int cylinder(int[] ramp, Spot s, float t) {
        if (s.side == Spot.UP || s.side == Spot.DOWN) {
            return tone(ramp, t - (s.isEdge() ? 0.0f : 0.18f));
        }
        return tone(ramp, t + 0.12f - 0.3f * s.sideways() * s.sideways());
    }

    /** A grip: strips of leather that run around it, with a wire in the furrow. */
    private static int wrap(Spot s, int[] leather, int[] wire) {
        int turn = Math.floorMod(s.around() + s.rowFromTop(), 4);
        return turn == 0 ? ramp(wire, 0.62f, s) : ramp(leather, turn == 1 ? 0.82f : turn == 2 ? 0.62f : 0.4f, s);
    }

    /** Volcanic glass: flat flakes at all angles, bright along one side of every break. */
    static int facets(int x, int y, float size, int salt) {
        float best = 99.0f;
        float second = 99.0f;
        int cell = 0;
        float bx = 0.0f;
        float by = 0.0f;
        int cx = (int) Math.floor(x / size);
        int cy = (int) Math.floor(y / size);
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                float px = (cx + i + 0.15f + 0.7f * grain(cx + i, cy + j, salt)) * size;
                float py = (cy + j + 0.15f + 0.7f * grain(cx + i, cy + j, salt + 1)) * size;
                float d = (float) Math.hypot(x - px, y - py);
                if (d < best) {
                    second = best;
                    best = d;
                    cell = (cx + i) * 31 + cy + j;
                    bx = x - px;
                    by = y - py;
                } else {
                    second = Math.min(second, d);
                }
            }
        }
        float t = 0.2f + 0.32f * grain(cell, 7, salt + 2);
        float slope = grain(cell, 9, salt + 3) - 0.5f;
        t += slope * 0.05f * (bx - by);
        if (second - best < 0.9f) {
            t += bx + by < 0.0f ? 0.36f : -0.12f;
        }
        return tone(OBSIDIAN, t, x, y);
    }

    static float grain(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0f;
    }

    /** Smooth noise from 0 to 1. */
    static float value(float x, float y, int salt) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        fx = fx * fx * (3.0f - 2.0f * fx);
        fy = fy * fy * (3.0f - 2.0f * fy);
        float top = grain(ix, iy, salt) * (1.0f - fx) + grain(ix + 1, iy, salt) * fx;
        float low = grain(ix, iy + 1, salt) * (1.0f - fx) + grain(ix + 1, iy + 1, salt) * fx;
        return top * (1.0f - fy) + low * fy;
    }

    // ---- Files ----------------------------------------------------------------------------------------

    /** A drawing in the inventory, the real thing everywhere else. */
    private static JsonObject twoFaced(String sprite, String inHand, Hold hold) {
        JsonObject out = new JsonObject();
        out.addProperty("loader", "neoforge:separate_transforms");
        out.addProperty("gui_light", "front");
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", MOD + inHand);
        out.add("textures", textures);
        JsonObject base = new JsonObject();
        base.addProperty("parent", MOD + inHand);
        if (hold != null) {
            base.add("display", hold.json);
        }
        out.add("base", base);
        JsonObject perspectives = new JsonObject();
        JsonObject gui = new JsonObject();
        gui.addProperty("parent", "minecraft:item/generated");
        JsonObject layer = new JsonObject();
        layer.addProperty("layer0", MOD + sprite);
        gui.add("textures", layer);
        perspectives.add("gui", gui);
        out.add("perspectives", perspectives);
        return out;
    }

    private static JsonObject override(String first, double value, String second, double other, String model) {
        JsonObject predicate = new JsonObject();
        predicate.addProperty(first, value);
        if (second != null) {
            predicate.addProperty(second, other);
        }
        JsonObject out = new JsonObject();
        out.add("predicate", predicate);
        out.addProperty("model", MOD + model);
        return out;
    }

    private static void write(String name, JsonObject model) throws IOException {
        File file = new File(MODELS + name + ".json");
        file.getParentFile().mkdirs();
        StringBuilder text = new StringBuilder();
        lay(text, model, 0);
        Files.writeString(file.toPath(), text.append('\n'));
    }

    /** Pretty, except that whatever fits on a line stays on one. */
    private static void lay(StringBuilder text, com.google.gson.JsonElement e, int depth) {
        String flat = e.toString();
        if (!e.isJsonObject() && !e.isJsonArray() || depth > 0 && flat.length() < 120 || depth > 1 && e.isJsonObject() && e.getAsJsonObject().has("from")) {
            text.append(flat.replace(",\"", ", \"").replace("\":", "\": "));
            return;
        }
        String indent = "  ".repeat(depth + 1);
        boolean object = e.isJsonObject();
        text.append(object ? "{" : "[");
        boolean first = true;
        if (object) {
            for (Map.Entry<String, com.google.gson.JsonElement> m : e.getAsJsonObject().entrySet()) {
                text.append(first ? "\n" : ",\n").append(indent).append('"').append(m.getKey()).append("\": ");
                lay(text, m.getValue(), depth + 1);
                first = false;
            }
        } else {
            for (com.google.gson.JsonElement m : e.getAsJsonArray()) {
                text.append(first ? "\n" : ",\n").append(indent);
                lay(text, m, depth + 1);
                first = false;
            }
        }
        text.append('\n').append("  ".repeat(depth)).append(object ? "}" : "]");
    }

    // ---- The tools ------------------------------------------------------------------------------------

    /** One texel of one side of a box. */
    static final class Spot {
        static final int WEST = 0;
        static final int EAST = 1;
        static final int DOWN = 2;
        static final int UP = 3;
        static final int NORTH = 4;
        static final int SOUTH = 5;

        int side;
        /** From the upper left corner of this side, as seen from outside. */
        int i, j, columns, rows;
        /** Middle of the texel in model units. */
        double x, y, z;
        int density;

        boolean isEdge() {
            return i == 0 || j == 0 || i == columns - 1 || j == rows - 1;
        }

        /** -1 at the left edge, 1 at the right one. */
        float sideways() {
            return columns < 2 ? 0.0f : 2.0f * i / (columns - 1) - 1.0f;
        }

        /** Column counted once around the whole box, for whatever winds around it. */
        int around() {
            int[] order = {1, 3, 0, 0, 0, 2};
            return order[side] * columns + i;
        }

        int rowFromTop() {
            return (int) Math.floor((32.0 - y) * density);
        }

        float noise(int salt) {
            return grain((int) Math.floor(x * 4.0) + side * 57, (int) Math.floor(y * 4.0) + (int) Math.floor(z * 4.0) * 91, salt);
        }
    }

    private interface Brush {
        int paint(Spot s);
    }

    private interface Selection {
        boolean test(int x, int y);
    }

    private interface Shader {
        int paint(int x, int y, Edge d);
    }

    /**
     * How far a pixel is from the rim of its shape and to which side the rim lies.
     *
     * @param lit 1 where the bevel looks to the upper left, -1 where it looks away from the light
     */
    private record Edge(float distance, float lit, Sketch of, int x, int y) {
        /** Pixels to the rim in one direction. */
        double toward(int dx, int dy) {
            int n = 0;
            while (n < 64 && of.solid(x + dx * (n + 1), y + dy * (n + 1))) {
                n++;
            }
            return n;
        }
    }

    /** A drawing on squared paper that is cut out of sheet metal. Columns run toward +x, rows down from the top. */
    private static final class Sketch {
        private final double x0;
        private final double y0;
        private final int width;
        private final int height;
        private final int density;
        private final boolean[] solid;
        private final int[] front;
        private final int[] back;

        Sketch(double x0, double y0, int width, int height, int density) {
            this.x0 = x0;
            this.y0 = y0;
            this.width = width;
            this.height = height;
            this.density = density;
            solid = new boolean[width * height];
            front = new int[width * height];
            back = new int[width * height];
        }

        void paint(IntBinaryOperator shape) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    solid[y * width + x] = shape.applyAsInt(x, y) != 0;
                }
            }
        }

        boolean solid(int x, int y) {
            return x >= 0 && y >= 0 && x < width && y < height && solid[y * width + x];
        }

        /** This part without its empty margins; null if nothing is left. */
        int[] trim(int left, int right, int top, int bottom) {
            int[] out = {right, left, bottom, top};
            for (int y = top; y < bottom; y++) {
                for (int x = left; x < right; x++) {
                    if (solid(x, y)) {
                        out[0] = Math.min(out[0], x);
                        out[1] = Math.max(out[1], x + 1);
                        out[2] = Math.min(out[2], y);
                        out[3] = Math.max(out[3], y + 1);
                    }
                }
            }
            return out[0] < out[1] ? out : null;
        }

        void shade(Shader shader) {
            fill(front, shader);
            fill(back, shader);
        }

        void reverse(Shader shader) {
            fill(back, shader);
        }

        private void fill(int[] target, Shader shader) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    target[y * width + x] = solid(x, y) ? shader.paint(x, y, edge(x, y)) : 0;
                }
            }
        }

        Edge edge(int x, int y) {
            float best = 9.0f;
            float dx = 0.0f;
            float dy = 0.0f;
            for (int j = -8; j <= 8; j++) {
                for (int i = -8; i <= 8; i++) {
                    if (!solid(x + i, y + j)) {
                        float d = (float) Math.hypot(i, j) - 1.0f;
                        if (d < best - 0.01f) {
                            best = d;
                            dx = 0.0f;
                            dy = 0.0f;
                        }
                        if (d < best + 0.42f) {
                            dx += i;
                            dy += j;
                        }
                    }
                }
            }
            float n = (float) Math.hypot(dx, dy);
            return new Edge(Math.max(0.0f, best), n < 1e-3f ? 0.0f : (-0.6f * dx - 0.8f * dy) / n, this, x, y);
        }
    }

    private record Turn(char axis, double angle, double x, double y, double z) {
    }

    /** A rectangle of texels that will find its place on the texture. */
    private static final class Patch {
        private final int width;
        private final int height;
        private final int[] argb;
        private int u;
        private int v;
        /** Its texels lie there in reverse: the back of a blade is the mirror image of its front. */
        private boolean mirrored;

        Patch(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    /** Part of a patch as one side of a box wears it. Texture coordinates may run backward. */
    private record Face(Patch patch, double u0, double v0, double u1, double v1) {
    }

    private static final class Piece {
        private final double[] from;
        private final double[] to;
        private final Face[] faces = new Face[6];
        private Turn turn;
        private boolean glow;

        Piece(double x0, double y0, double z0, double x1, double y1, double z1) {
            from = new double[]{x0, y0, z0};
            to = new double[]{x1, y1, z1};
        }

        Piece turn(char axis, double angle, double x, double y, double z) {
            turn = angle == 0.0 ? null : new Turn(axis, angle, x, y, z);
            return this;
        }

        /** Shines by itself, whatever the light of the place. */
        Piece glow() {
            glow = true;
            return this;
        }
    }

    /** Collects the boxes of one weapon, lays out their texture and writes both. */
    private static final class Forge {
        private static final int SIZE = 64;
        private static final String[] SIDES = {"west", "east", "down", "up", "north", "south"};

        private final String name;
        private final int density;
        private final List<Piece> pieces = new ArrayList<>();
        private final List<Patch> patches = new ArrayList<>();

        Forge(String name, int density) {
            this.name = name;
            this.density = density;
        }

        /** A square bar around the long axis. */
        Piece rod(double y0, double y1, double half, Brush brush) {
            return box(8.0 - half, y0, 8.0 - half, 8.0 + half, y1, 8.0 + half, brush);
        }

        /** As round as two boxes can be. */
        void octagon(double y0, double y1, double radius, Brush brush) {
            double narrow = Math.round(radius * 0.55 * density) / (double) density;
            box(8.0 - radius, y0, 8.0 - narrow, 8.0 + radius, y1, 8.0 + narrow, brush);
            // A hair lower, or the two tops would fight for the same place
            box(8.0 - narrow, y0 + 0.02, 8.0 - radius, 8.0 + narrow, y1 - 0.02, 8.0 + radius, brush);
            double middle = Math.round((radius + narrow) * 0.5 * density) / (double) density;
            if (middle > narrow && middle < radius) {
                box(8.0 - middle, y0 + 0.01, 8.0 - middle, 8.0 + middle, y1 - 0.01, 8.0 + middle, brush);
            }
        }

        Piece box(double x0, double y0, double z0, double x1, double y1, double z1, Brush brush) {
            Piece p = new Piece(x0, y0, z0, x1, y1, z1);
            double[] size = {x1 - x0, y1 - y0, z1 - z0};
            for (int side = 0; side < 6; side++) {
                double across = side < 2 ? size[2] : size[0];
                double down = side == 2 || side == 3 ? size[2] : size[1];
                Spot s = new Spot();
                s.side = side;
                s.density = density;
                s.columns = Math.max(1, (int) Math.round(across * density));
                s.rows = Math.max(1, (int) Math.round(down * density));
                int[] argb = new int[s.columns * s.rows];
                for (s.j = 0; s.j < s.rows; s.j++) {
                    for (s.i = 0; s.i < s.columns; s.i++) {
                        double a = (s.i + 0.5) / s.columns;
                        double b = (s.j + 0.5) / s.rows;
                        s.x = side == Spot.WEST ? x0 : side == Spot.EAST ? x1 : side == Spot.NORTH ? x1 - a * size[0] : x0 + a * size[0];
                        s.y = side == Spot.DOWN ? y0 : side == Spot.UP ? y1 : y1 - b * size[1];
                        s.z = switch (side) {
                            case Spot.WEST -> z0 + a * size[2];
                            case Spot.EAST -> z1 - a * size[2];
                            case Spot.DOWN -> z1 - b * size[2];
                            case Spot.UP -> z0 + b * size[2];
                            case Spot.NORTH -> z0;
                            default -> z1;
                        };
                        argb[s.j * s.columns + s.i] = brush.paint(s);
                    }
                }
                Patch patch = patch(s.columns, s.rows, argb);
                p.faces[side] = new Face(patch, 0, 0, patch.width, patch.height);
            }
            pieces.add(p);
            return p;
        }

        private Patch patch(int width, int height, int[] argb) {
            Patch made = new Patch(width, height, argb);
            patches.add(made);
            return made;
        }

        /** Cuts the whole sketch out of a sheet that lies between these two depths. */
        void plate(Sketch s, double z0, double z1, Turn turn) {
            panel(s, 0, s.width, z0, z1, turn);
        }

        /** The same for some of its columns, so that the rest can be bent away. */
        void panel(Sketch s, int left, int right, double z0, double z1, Turn turn) {
            // In tiles: a long blade would not fit the texture in one piece
            for (int top = 0; top < s.height; top += 48) {
                for (int from = left; from < right; from += 28) {
                    int[] tile = s.trim(from, Math.min(right, from + 28), top, Math.min(s.height, top + 48));
                    if (tile != null) {
                        sides(s, tile[0], tile[1], tile[2], tile[3], z0, z1, turn, faces(s, tile[0], tile[1], tile[2], tile[3], z0, z1, turn));
                    }
                }
            }
        }

        /** Only the two faces: a string, a sign. */
        void sheet(Sketch s, double z0, double z1) {
            faces(s, 0, s.width, 0, s.height, z0, z1, null);
        }

        /** Signs that glow on both sides of a blade; only in front if both depths are the same. */
        void sign(Sketch s, double z0, double z1) {
            int[] part = s.trim(0, s.width, 0, s.height);
            faces(s, part[0], part[1], part[2], part[3], z0, z1, null);
            Piece made = pieces.get(pieces.size() - 1).glow();
            if (z0 == z1) {
                patches.remove(made.faces[Spot.SOUTH].patch());
                made.faces[Spot.SOUTH] = null;
            }
        }

        private Patch[] faces(Sketch s, int left, int right, int top, int bottom, double z0, double z1, Turn turn) {
            int w = right - left;
            int h = bottom - top;
            int[] north = new int[w * h];
            int[] south = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    north[y * w + w - 1 - x] = s.front[(top + y) * s.width + left + x];
                    south[y * w + x] = s.back[(top + y) * s.width + left + x];
                }
            }
            Patch a = patch(w, h, north);
            Patch b = patch(w, h, south);
            double d = s.density;
            Piece p = new Piece(s.x0 + left / d, s.y0 + (s.height - bottom) / d, z0, s.x0 + right / d, s.y0 + (s.height - top) / d, z1);
            p.faces[Spot.NORTH] = new Face(a, 0, 0, w, h);
            p.faces[Spot.SOUTH] = new Face(b, 0, 0, w, h);
            p.turn = turn;
            pieces.add(p);
            return new Patch[]{a, b};
        }

        /** The thickness of the metal, wherever the shape ends. Colored like the pixel it belongs to. */
        private void sides(Sketch s, int left, int right, int top, int bottom, double z0, double z1, Turn turn, Patch[] on) {
            for (int side = 0; side < 4; side++) {
                boolean flat = side == Spot.UP || side == Spot.DOWN;
                int dx = side == Spot.WEST ? -1 : side == Spot.EAST ? 1 : 0;
                int dy = side == Spot.UP ? -1 : side == Spot.DOWN ? 1 : 0;
                int lines = flat ? bottom - top : right - left;
                int length = flat ? right - left : bottom - top;
                for (int line = 0; line < lines; line++) {
                    int start = -1;
                    for (int k = 0; k <= length; k++) {
                        int x = flat ? left + k : left + line;
                        int y = flat ? top + line : top + k;
                        boolean open = k < length && s.solid(x, y) && !s.solid(x + dx, y + dy);
                        if (open && start < 0) {
                            start = k;
                        } else if (!open && start >= 0) {
                            strip(s, side, flat ? left + start : x, flat ? left + k : x + 1, flat ? y : top + start, flat ? y + 1 : top + k,
                                    left, right, top, z0, z1, turn, on[0]);
                            start = -1;
                        }
                    }
                }
            }
        }

        private void strip(Sketch s, int side, int x0, int x1, int y0, int y1, int left, int right, int top, double z0, double z1, Turn turn, Patch on) {
            double d = s.density;
            Piece p = new Piece(s.x0 + x0 / d, s.y0 + (s.height - y1) / d, z0, s.x0 + x1 / d, s.y0 + (s.height - y0) / d, z1);
            // The patch shows the front as seen from the front, so its columns run toward -x
            p.faces[side] = new Face(on, right - x0, y0 - top, right - x1, y1 - top);
            p.turn = turn;
            pieces.add(p);
        }

        /** Lifts some pixels of a sketch off the sheet, on the front and (if it is thicker than nothing) on the back. */
        void raise(Sketch s, Selection which, double z0, double z1, double by, Turn turn) {
            boolean both = z1 > z0;
            boolean[] taken = new boolean[s.width * s.height];
            Selection in = (x, y) -> s.solid(x, y) && which.test(x, y);
            for (int y = 0; y < s.height; y++) {
                for (int x = 0; x < s.width; x++) {
                    if (taken[y * s.width + x] || !in.test(x, y)) {
                        continue;
                    }
                    int x1 = x;
                    while (x1 < s.width && in.test(x1, y) && !taken[y * s.width + x1]) {
                        x1++;
                    }
                    int y1 = y + 1;
                    while (y1 < s.height && y1 - y < 40 && row(in, taken, s.width, x, x1, y1)) {
                        y1++;
                    }
                    for (int j = y; j < y1; j++) {
                        for (int i = x; i < x1; i++) {
                            taken[j * s.width + i] = true;
                        }
                    }
                    raised(s, in, x, x1, y, y1, z0 - by, both ? z1 + by : z0, both, turn);
                }
            }
        }

        private boolean row(Selection in, boolean[] taken, int width, int x0, int x1, int y) {
            for (int x = x0; x < x1; x++) {
                if (!in.test(x, y) || taken[y * width + x]) {
                    return false;
                }
            }
            return true;
        }

        private void raised(Sketch s, Selection in, int x0, int x1, int y0, int y1, double z0, double z1, boolean both, Turn turn) {
            int w = x1 - x0;
            int h = y1 - y0;
            int[] north = new int[w * h];
            int[] south = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    north[y * w + w - 1 - x] = s.front[(y0 + y) * s.width + x0 + x];
                    south[y * w + x] = s.back[(y0 + y) * s.width + x0 + x];
                }
            }
            Patch a = patch(w, h, north);
            double d = s.density;
            Piece p = new Piece(s.x0 + x0 / d, s.y0 + (s.height - y1) / d, z0, s.x0 + x1 / d, s.y0 + (s.height - y0) / d, z1);
            p.faces[Spot.NORTH] = new Face(a, 0, 0, w, h);
            if (both) {
                p.faces[Spot.SOUTH] = new Face(patch(w, h, south), 0, 0, w, h);
            }
            if (open(in, x0, x1, y0 - 1, y0)) {
                p.faces[Spot.UP] = new Face(a, w, 0, 0, 1);
            }
            if (open(in, x0, x1, y1, y1 + 1)) {
                p.faces[Spot.DOWN] = new Face(a, w, h - 1, 0, h);
            }
            if (open(in, x0 - 1, x0, y0, y1)) {
                p.faces[Spot.WEST] = new Face(a, w, 0, w - 1, h);
            }
            if (open(in, x1, x1 + 1, y0, y1)) {
                p.faces[Spot.EAST] = new Face(a, 1, 0, 0, h);
            }
            p.turn = turn;
            pieces.add(p);
        }

        private boolean open(Selection in, int x0, int x1, int y0, int y1) {
            for (int y = y0; y < y1; y++) {
                for (int x = x0; x < x1; x++) {
                    if (!in.test(x, y)) {
                        return true;
                    }
                }
            }
            return false;
        }

        void write(Hold hold) throws IOException {
            BufferedImage skin = layOut();
            String file = name + "_in_hand";
            SkinPainter.save(skin, "item/" + file + ".png");
            JsonObject model = new JsonObject();
            JsonObject textures = new JsonObject();
            textures.addProperty("skin", MOD + file);
            textures.addProperty("particle", MOD + file);
            model.add("textures", textures);
            JsonArray elements = new JsonArray();
            for (Piece p : pieces) {
                elements.add(json(p));
            }
            model.add("elements", elements);
            model.add("display", hold.json);
            ArmsPainter.write(file, model);
            System.out.println(name + ": " + pieces.size() + " boxes");
        }

        private JsonObject json(Piece p) {
            JsonObject out = new JsonObject();
            out.add("from", numbers(p.from));
            out.add("to", numbers(p.to));
            if (p.turn != null) {
                JsonObject turn = new JsonObject();
                turn.add("origin", numbers(p.turn.x(), p.turn.y(), p.turn.z()));
                turn.addProperty("axis", String.valueOf(p.turn.axis()));
                turn.addProperty("angle", p.turn.angle());
                out.add("rotation", turn);
            }
            if (p.glow) {
                JsonObject light = new JsonObject();
                light.addProperty("block_light", 15);
                light.addProperty("sky_light", 15);
                out.add("neoforge_data", light);
            }
            JsonObject faces = new JsonObject();
            for (int side = 0; side < 6; side++) {
                Face f = p.faces[side];
                if (f != null) {
                    Patch at = f.patch();
                    double k = 16.0 / SIZE;
                    double u0 = at.mirrored ? at.width - f.u0() : f.u0();
                    double u1 = at.mirrored ? at.width - f.u1() : f.u1();
                    JsonObject face = new JsonObject();
                    face.add("uv", numbers((at.u + u0) * k, (at.v + f.v0()) * k, (at.u + u1) * k, (at.v + f.v1()) * k));
                    face.addProperty("texture", "#skin");
                    faces.add(SIDES[side], face);
                }
            }
            out.add("faces", faces);
            return out;
        }

        /** Large patches first; whoever finds its own texels already there uses them. */
        private BufferedImage layOut() {
            int[] sheet = new int[SIZE * SIZE];
            boolean[] used = new boolean[SIZE * SIZE];
            List<Patch> order = new ArrayList<>(patches);
            order.sort(Comparator.comparingInt((Patch p) -> -p.width * p.height).thenComparingInt(p -> -p.height));
            int filled = 0;
            for (Patch p : order) {
                if (!find(p, sheet, used, true, false) && !find(p, sheet, used, true, true)) {
                    if (!find(p, sheet, used, false, false)) {
                        throw new IllegalStateException(name + ": no room for " + p.width + "x" + p.height + ", " + filled + " of " + SIZE * SIZE + " taken");
                    }
                    for (int y = 0; y < p.height; y++) {
                        for (int x = 0; x < p.width; x++) {
                            int at = (p.v + y) * SIZE + p.u + x;
                            sheet[at] = p.argb[y * p.width + x];
                            used[at] = true;
                            filled++;
                        }
                    }
                }
            }
            // What nobody uses takes the color of the whole: far away the texture is averaged, holes would eat the edges
            long[] sum = new long[4];
            for (int i = 0; i < sheet.length; i++) {
                if (used[i] && sheet[i] >>> 24 != 0) {
                    sum[0] += sheet[i] >> 16 & 255;
                    sum[1] += sheet[i] >> 8 & 255;
                    sum[2] += sheet[i] & 255;
                    sum[3]++;
                }
            }
            int common = 0xFF000000 | (int) (sum[0] / sum[3]) << 16 | (int) (sum[1] / sum[3]) << 8 | (int) (sum[2] / sum[3]);
            BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < sheet.length; i++) {
                out.setRGB(i % SIZE, i / SIZE, used[i] ? sheet[i] : common);
            }
            System.out.println(name + ": " + filled + " of " + SIZE * SIZE + " texels");
            return out;
        }

        private boolean find(Patch p, int[] sheet, boolean[] used, boolean painted, boolean mirrored) {
            for (int v = 0; v + p.height <= SIZE; v++) {
                for (int u = 0; u + p.width <= SIZE; u++) {
                    if (fits(p, sheet, used, u, v, painted, mirrored)) {
                        p.mirrored = mirrored;
                        p.u = u;
                        p.v = v;
                        return true;
                    }
                }
            }
            return false;
        }

        private boolean fits(Patch p, int[] sheet, boolean[] used, int u, int v, boolean painted, boolean mirrored) {
            for (int y = 0; y < p.height; y++) {
                for (int x = 0; x < p.width; x++) {
                    int at = (v + y) * SIZE + u + x;
                    if (painted ? !used[at] || sheet[at] != p.argb[y * p.width + (mirrored ? p.width - 1 - x : x)] : used[at]) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    private static JsonArray numbers(double... values) {
        JsonArray out = new JsonArray();
        for (double v : values) {
            double r = Math.round(v * 10000.0) / 10000.0;
            out.add(r == Math.rint(r) ? new JsonPrimitive((long) r) : new JsonPrimitive(r));
        }
        return out;
    }

    /** How it lies in the hand, on the ground and in a frame. */
    private static final class Hold {
        private final JsonObject json = new JsonObject();

        Hold put(String where, double rx, double ry, double rz, double x, double y, double z, double scale) {
            JsonObject at = new JsonObject();
            at.add("rotation", numbers(rx, ry, rz));
            at.add("translation", numbers(x, y, z));
            at.add("scale", numbers(scale, scale, scale));
            json.add(where, at);
            return this;
        }

        /** Turned and sized like this, and moved so that the grip at height y on the long axis comes to lie at the given place. */
        Hold hand(String where, double rx, double ry, double rz, double scale, double grip, double x, double y, double z) {
            return grip(where, rx, ry, rz, scale, new double[]{0.0, grip - 8.0, 0.0}, x, y, z);
        }

        /** The same for a shield: the hand is behind it, at the bar. */
        Hold shield(String where, double rx, double ry, double rz, double scale, double x, double y, double z) {
            return grip(where, rx, ry, rz, scale, new double[]{0.0, -3.0, 2.0}, x, y, z);
        }

        private Hold grip(String where, double rx, double ry, double rz, double scale, double[] point, double x, double y, double z) {
            org.joml.Vector3f p = new org.joml.Vector3f((float) point[0], (float) point[1], (float) point[2]).mul((float) scale);
            p.rotate(new org.joml.Quaternionf().rotationXYZ((float) Math.toRadians(rx), (float) Math.toRadians(ry), (float) Math.toRadians(rz)));
            return put(where, rx, ry, rz, x - p.x, y - p.y, z - p.z, scale);
        }
    }

    /** The drawing for the inventory, 32 pixels square. Long arms lie from the lower left to the upper right. */
    private static final class Canvas {
        private static final int SIZE = 32;
        private int[] argb = new int[SIZE * SIZE];

        interface Stroke {
            int paint(int along, int across);
        }

        void set(int x, int y, int color) {
            if (x >= 0 && y >= 0 && x < SIZE && y < SIZE && color >>> 24 != 0) {
                argb[y * SIZE + x] = color;
            }
        }

        /** @param along 0 in the lower left corner to 62 in the upper right one; across is negative on the side of the light */
        void at(int along, int across, int color) {
            if ((along + across & 1) == 0) {
                set((along + across) / 2, SIZE - 1 - (along - across) / 2, color);
            }
        }

        void near(double along, double across, int color) {
            set((int) Math.round((along + across) / 2.0), SIZE - 1 - (int) Math.round((along - across) / 2.0), color);
        }

        void along(int from, int to, int half, Stroke stroke) {
            for (int a = from; a <= to; a++) {
                for (int x = -half; x <= half; x++) {
                    at(a, x, stroke.paint(a, x));
                }
            }
        }

        /** A dark line around everything, so that white reads on a light slot and black on a dark one. */
        void outline(int color) {
            int[] before = Arrays.copyOf(argb, argb.length);
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (before[y * SIZE + x] == 0 && (full(before, x - 1, y) || full(before, x + 1, y) || full(before, x, y - 1) || full(before, x, y + 1))) {
                        argb[y * SIZE + x] = 0xFF000000 | color;
                    }
                }
            }
        }

        private static boolean full(int[] argb, int x, int y) {
            return x >= 0 && y >= 0 && x < SIZE && y < SIZE && argb[y * SIZE + x] != 0;
        }

        void flip() {
            int[] turned = new int[argb.length];
            for (int i = 0; i < argb.length; i++) {
                turned[i / SIZE * SIZE + SIZE - 1 - i % SIZE] = argb[i];
            }
            argb = turned;
        }

        void save(String name) throws IOException {
            BufferedImage out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
            out.setRGB(0, 0, SIZE, SIZE, argb, 0, SIZE);
            File file = new File("src/main/resources/assets/flickermark/textures/item/" + name + ".png");
            ImageIO.write(out, "png", file);
        }
    }
}
