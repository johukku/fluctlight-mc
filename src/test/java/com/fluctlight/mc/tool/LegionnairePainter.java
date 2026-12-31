package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.LegionModel;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import net.minecraft.client.model.geom.ModelPart;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Paints the black iron: volcanic glass that breaks into facets, red copper, dark red cloth. Four pictures for every
 * class: the body, what glows on it, the copper with which old cracks were mended, and what the field leaves on it.
 *
 * <p>Glass is almost black here, and what shows its shape is the light on its edges: every plate has a bright upper
 * edge, and the larger ones a single streak across. Otherwise nothing of the shape would be left on a night screen.
 */
public final class LegionnairePainter {
    /** Alpha of a mended crack: seen from the first, the second or only from the third mark on. */
    private static final int[] FROM_LEVEL = {255, 170, 85};

    /** The sides of a box in the order in which the game builds them. */
    private static final int[] FACE_ORDER = {2, 3, 0, 4, 1, 5};

    static final int[] GLASS = {0x0B0A0F, 0x16151D, 0x272634, 0x5C5C78, 0xD2D6EE};
    static final int[] COPPER = {0x2C1214, 0x5A2520, 0x8E4230, 0xC87350, 0xFFC79A};
    static final int[] RED = {0x23070D, 0x4A0E16, 0x781A20, 0xA5312E, 0xCF5B4A};
    static final int[] QUILT = {0x17141B, 0x29252F, 0x3D3844, 0x57515F, 0x7A7382};
    private static final int[] CHAIN = {0x15141B, 0x2C2B36, 0x4B4A59, 0x74738A, 0xA6A6BE};
    private static final int[] LEATHER = {0x1A1012, 0x33201D, 0x51342B, 0x744E3C, 0x99704F};
    static final int[] STEEL = {0x3A3947, 0x62627A, 0x9393AE, 0xC3C5DA, 0xF2F4FF};
    static final int[] EMBER = {0x2A0A08, 0x7A1E0C, 0xD2521A, 0xFF9A3C, 0xFFE09A};

    /** Plates that are cut out by their picture and thin from front to back. */
    private static final Map<String, Cut> FLAT = new HashMap<>();
    /** The same, thin from side to side; the columns run from the front to the back. */
    private static final Map<String, Cut> UPRIGHT = new HashMap<>();

    private static final Set<String> CLOTH = Set.of("cloth", "hem", "cape", "cape_mid", "cape_hem", "side_cloth", "train", "mantle", "drape",
            "strip", "strip_mid", "strip_a", "strip_b", "rag", "rag_low", "rag_hem");

    /** What is at a column and a row of a plate: a letter, '.' where there is nothing. */
    private interface Shape {
        char at(int a, int b);
    }

    private record Cut(int columns, int rows, Shape shape) {
        char at(int a, int b) {
            return a < 0 || b < 0 || a >= columns || b >= rows ? '.' : shape.at(a, b);
        }

        static Cut drawn(String... rows) {
            return new Cut(rows[0].length(), rows.length, (a, b) -> rows[b].charAt(a));
        }
    }

    /** One texel as the plate sees it: mirrored parts have been turned back, so that both sides are painted alike. */
    private static final class Spot {
        String name;
        String path;
        /** 0 inner side, 1 outer side, then up, down, front, back; for parts in the middle right and left. */
        int side;
        /** Column from the inner edge or from the front, and row from above. */
        int a, b, columns, rows;
        float x, y, z;
        char cut = 'o';

        boolean isLid() {
            return side == 2 || side == 3;
        }

        float noise(int salt) {
            return hash(Math.round(x * 4.0f), Math.round(y * 4.0f), Math.round(z * 4.0f), salt + side * 31);
        }
    }

    static {
        // Shards around the neck; the points are the first thing that is seen above the shield wall
        FLAT.put("collar_back", Cut.drawn(
                "h........h",
                "ho......oh",
                "oo......oo",
                "ooo....ooo",
                "oooo..oooo",
                "oooooooooo",
                "oooooooooo",
                "oooooooooo",
                "oooooooooo"));
        UPRIGHT.put("collar", Cut.drawn(
                ".....h",
                "..h..h",
                "..h.ho",
                "h.ohoo",
                "h.oooo",
                "ohoooo",
                "oooooo",
                "oooooo"));
        FLAT.put("silent_volley/collar_back", Cut.drawn(
                "..........",
                "..........",
                "..........",
                "h........h",
                "ho......oh",
                "oohh..hhoo",
                "oooohhoooo",
                "oooooooooo",
                "oooooooooo"));
        UPRIGHT.put("silent_volley/collar", Cut.drawn(
                "......",
                "......",
                ".....h",
                "...h.h",
                ".h.hho",
                ".hhooo",
                "oooooo",
                "oooooo"));
        FLAT.put("jaw", Cut.drawn(
                "kkkkk",
                "hovov",
                "hovov",
                "hoooo",
                "coo.."));
        FLAT.put("irongate_halberdier/jaw", Cut.drawn(
                "kkkkk",
                "hoooo",
                "hovoo",
                "covoo",
                "cooo."));
        FLAT.put("obsidian_cleaver/jaw", Cut.drawn(
                "kkkkk",
                "ovovo",
                "ovovo",
                "h.hoh",
                "..h.h"));
        // The grate is down
        FLAT.put("ordvarg_standard_bearer/jaw", Cut.drawn(
                "ccccc",
                "hvovo",
                "hvovo",
                "ccccc",
                "hvov."));
        // What the years have left of a red cloak
        FLAT.put("rag", Cut.drawn(
                "oooooooo",
                "oooooooo",
                "ooo.oooo",
                "ooo.oooo",
                "ooo.oo.o"));
        FLAT.put("rag_low", Cut.drawn(
                "ooo.oo.o",
                "oo..oo.o",
                "oo.ooo.o",
                "oo.oo..o",
                "oo.oo..o"));
        FLAT.put("rag_hem", Cut.drawn(
                "oo.oo..o",
                "oo.o...o",
                ".o.o...o",
                ".o.o....",
                "...o...."));
        FLAT.put("silent_volley/jaw", Cut.drawn(
                "kkkk",
                "hooo",
                "hoov",
                "hovo",
                "hoo."));
        UPRIGHT.put("fin", Cut.drawn(
                "..........hh",
                "........hhoh",
                "......hhooo.",
                "....hhookoo.",
                "..hhookooo..",
                ".hookooookh.",
                "hoookoookooh",
                "cccccccccccc"));
        UPRIGHT.put("wing", Cut.drawn(
                "...h",
                "..ho",
                ".hoo",
                "hooo",
                "cccc"));
        UPRIGHT.put("shard", Cut.drawn(
                "....h",
                "...ho",
                "..hoo",
                ".hooo",
                "hoooo",
                "ccccc"));
        FLAT.put("stirrup", Cut.drawn(
                "cccc",
                "c..c",
                "c..c"));
        FLAT.put("board", new Cut(6, 22, LegionnairePainter::board));
        FLAT.put("wing_plate", new Cut(4, 22, LegionnairePainter::wing));
        UPRIGHT.put("moon", new Cut(14, 22, LegionnairePainter::moon));
        UPRIGHT.put("fluke", new Cut(10, 12, LegionnairePainter::fluke));
        UPRIGHT.put("point", new Cut(6, 18, (a, b) -> spear(a - 2.5f, b, 3.0f, 11)));
        UPRIGHT.put("gladius_blade", new Cut(4, 18, (a, b) -> b == 0 && a != 1 && a != 2 ? '.' : a == 0 || a == 3 || b == 0 ? 'e' : a == 1 ? 'k' : 'o'));
        UPRIGHT.put("dirk_blade", new Cut(3, 15, (a, b) -> b < 2 && a != 1 ? '.' : a == 1 && b > 1 ? 'k' : 'e'));
        UPRIGHT.put("slab", new Cut(12, 54, LegionnairePainter::slab));
        UPRIGHT.put("windlass", new Cut(9, 9, (a, b) -> gear(a - 4.0f, b - 4.0f, 4.4f, 4)));
        FLAT.put("wheel", new Cut(14, 14, (a, b) -> gear(a - 6.5f, b - 6.5f, 7.0f, 6)));
        FLAT.put("fletching", new Cut(10, 7, (a, b) -> a % 3 == 2 || b == 0 && a % 3 == 0 || b < (a / 3 * 5 % 3) ? '.' : b < 4 ? 'q' : 'w'));
    }

    private LegionnairePainter() {
    }

    public static void main(String[] args) throws IOException {
        for (LegionClass c : LegionClass.values()) {
            if (c.nation() == NationId.CANDELIS || args.length > 0 && !c.key(NationId.ORDVARG).startsWith(args[0])) {
                continue;
            }
            ModelPart root = LegionModel.createBodyLayer(c, NationId.ORDVARG).bakeRoot();
            String path = "entity/legion/" + c.key(NationId.ORDVARG);
            SkinPainter.save(paint(c, root, LegionnairePainter::body), path + ".png");
            SkinPainter.save(paint(c, root, LegionnairePainter::glow), path + "_glow.png");
            SkinPainter.save(paint(c, root, LegionnairePainter::filigree), path + "_filigree.png");
            SkinPainter.save(paint(c, root, LegionnairePainter::mud), path + "_mud.png");
        }
    }

    private interface Layer {
        int paint(Spot s);
    }

    /**
     * Nothing is painted where the body itself has been cut away. The side of a texel is counted and not measured: a
     * plate that stands at an angle, or a weapon that lies in the hand, still has its own front.
     */
    private static BufferedImage paint(LegionClass c, ModelPart root, Layer layer) {
        int[] faces = {-1};
        return SkinPainter.paint(root, 128, 128, t -> {
            if (t.i == 0 && t.j == 0) {
                faces[0]++;
            }
            Spot s = spot(c, t, FACE_ORDER[faces[0] % 6]);
            return s.cut == '.' ? 0 : layer.paint(s);
        });
    }

    // ---- Where a texel is ---------------------------------------------------------------------------------

    private static Spot spot(LegionClass c, SkinPainter.Texel t, int side) {
        Spot s = new Spot();
        s.path = c.key(NationId.ORDVARG) + "/" + t.part;
        // Weapons have a right and a left of their own, whichever hand holds them
        String own = t.part;
        for (String held : new String[]{"/weapon/", "/sword/", "/shield/", "/slung/"}) {
            int at = own.indexOf(held);
            own = at < 0 ? own : own.substring(at + held.length());
        }
        boolean mirrored = false;
        for (String part : own.split("/")) {
            mirrored |= part.endsWith("_r");
        }
        s.name = t.part.substring(t.part.lastIndexOf('/') + 1);
        if (s.name.endsWith("_r") || s.name.endsWith("_l")) {
            s.name = s.name.substring(0, s.name.length() - 2);
        }
        s.name = switch (s.name) {
            case "wing" -> t.part.contains("shield") ? "wing_plate" : "wing";
            case "butt" -> t.part.contains("halberd") ? "butt_spike" : "butt";
            case "blade" -> t.part.contains("gladius") ? "gladius_blade" : "dirk_blade";
            default -> s.name;
        };
        s.x = mirrored ? -t.x : t.x;
        s.y = t.y;
        s.z = t.z;
        s.side = side;
        s.columns = t.columns;
        s.rows = t.rows;
        s.a = s.side == 0 || s.side == 5 ? t.columns - 1 - t.i : t.i;
        s.b = t.j;
        s.cut = cut(s, c, t);
        return s;
    }

    private static char cut(Spot s, LegionClass c, SkinPainter.Texel t) {
        Cut flat = FLAT.getOrDefault(c.key(NationId.ORDVARG) + "/" + s.name, FLAT.get(s.name));
        if (flat != null) {
            return switch (s.side) {
                case 0 -> flat.at(0, s.b);
                case 1 -> flat.at(flat.columns - 1, s.b);
                case 2 -> flat.at(t.i, 0);
                case 3 -> flat.at(t.i, flat.rows - 1);
                default -> flat.at(s.a, s.b);
            };
        }
        Cut upright = UPRIGHT.getOrDefault(c.key(NationId.ORDVARG) + "/" + s.name, UPRIGHT.get(s.name));
        if (upright != null) {
            return switch (s.side) {
                case 4 -> upright.at(0, s.b);
                case 5 -> upright.at(upright.columns - 1, s.b);
                case 2 -> upright.at(upright.columns - 1 - t.j, 0);
                case 3 -> upright.at(upright.columns - 1 - t.j, upright.rows - 1);
                default -> upright.at(s.a, s.b);
            };
        }
        int torn = switch (s.name) {
            case "hem" -> 3;
            case "train" -> 5;
            case "side_cloth" -> 3;
            case "strip", "strip_mid" -> 5;
            case "strip_a", "strip_b" -> 3;
            case "cape_hem" -> c == LegionClass.SILENT_VOLLEY ? 3 : 1;
            default -> 0;
        };
        if (torn > 0) {
            if (s.isLid()) {
                return s.side == 3 ? '.' : 'o';
            }
            int column = s.columns == 1 ? 0 : s.a;
            int missing = (int) (hash(column, s.name.hashCode(), c.id(), 5) * (torn + 0.99f));
            return s.b >= s.rows - missing ? '.' : 'o';
        }
        return 'o';
    }

    // ---- Shapes -------------------------------------------------------------------------------------------

    private static char board(int a, int b) {
        return b == 0 || b == 21 ? 'c' : b == 1 || b == 20 ? 'k' : gate(Math.abs(a - 2.5f), b);
    }

    private static char wing(int a, int b) {
        int fromEnd = Math.min(b, 21 - b);
        if (a > fromEnd) {
            return '.';
        }
        return a == fromEnd || a == 3 ? 'c' : a == fromEnd - 1 ? 'k' : gate(3.5f + a, b);
    }

    /** The sign of the gate over the whole width of the shield: a gable, and its reflection under the boss. */
    private static char gate(float out, int b) {
        int over = b - Math.round(3.0f + out * 0.75f);
        if (over == 0) {
            return 'c';
        }
        if (over == 1) {
            return 'g';
        }
        return b - Math.round(18.0f - out * 0.75f) == 0 ? 'C' : 'o';
    }

    /** Half a disc whose back is bitten out twice, so that only a neck holds it on the shaft. */
    private static char moon(int a, int b) {
        float out = (13.0f - a) * 0.5f;
        float up = (b - 10.5f) * 0.5f;
        float edge = 5.55f - (float) Math.hypot(out - 1.1f, up);
        if (edge < 0.0f) {
            return '.';
        }
        float bite = (float) Math.hypot(out + 0.7f, Math.abs(up) - 3.35f);
        if (bite < 2.55f) {
            return '.';
        }
        if (edge < 0.65f) {
            return 'e';
        }
        if (edge < 1.15f) {
            return 'E';
        }
        return Math.abs(edge - 2.2f) < 0.28f ? 'c' : 'o';
    }

    private static char fluke(int a, int b) {
        float middle = 3.0f + a * a * 0.075f;
        float half = Math.max(0.51f, (10.0f - a) * 0.40f);
        float off = Math.abs(b - middle);
        return off > half ? '.' : off > half - 1.0f ? 'e' : 'E';
    }

    private static char spear(float off, int b, float widest, int widestRow) {
        float half = b <= widestRow ? widest * (0.10f + 0.90f * b / widestRow) : widest * (1.0f - 0.75f * (b - widestRow) / (18.0f - widestRow));
        float in = half - Math.abs(off);
        return in < 0.0f ? '.' : in < 1.0f ? 'e' : b > 14 ? 'o' : 'E';
    }

    /** One edge, a clipped point with a barb behind it, runes along the middle. */
    private static char slab(int a, int b) {
        int back = b < 10 ? 1 + b : b < 13 ? 11 : 10;
        if (a > back) {
            return '.';
        }
        boolean chipped = b == 17 || b == 31 || b == 32 || b == 44;
        int edge = b > 47 ? Math.min(3, b - 47) : chipped ? 1 : 0;
        if (a < edge) {
            return '.';
        }
        if (a == edge) {
            return b > 47 ? 'h' : 'e';
        }
        if (a == edge + 1 && b < 48) {
            return 'E';
        }
        if (a == back) {
            return 'h';
        }
        int along = b - 11;
        if (along >= 0 && along < 35 && a >= 4 && a <= 8) {
            char c = RUNES[along / 7 % RUNES.length][along % 7 < 5 ? along % 7 : 5].charAt(a - 4);
            if (c == '#') {
                return 'R';
            }
        }
        return a == 9 ? 'k' : 'o';
    }

    private static final String[][] RUNES = {
            {"#...#", "##.#.", "#.#..", "#..#.", "#...#", "....."},
            {"..#..", ".###.", "#.#.#", "..#..", "..#..", "....."},
            {"#.##.", "##..#", "#..#.", "#.#..", "##...", "....."},
            {"###..", "..##.", "...##", "..#..", "###..", "....."},
            {"#...#", ".#.#.", "..#..", ".#.#.", "#...#", "....."}};

    private static char gear(float x, float y, float radius, int spokes) {
        float r = (float) Math.hypot(x, y);
        double turn = Math.atan2(y, x) / (2.0 * Math.PI) * spokes * 2.0;
        double tooth = turn - Math.floor(turn);
        if (r > radius || r > radius - radius * 0.16f && tooth > 0.5) {
            return '.';
        }
        if (r > radius * 0.62f) {
            return r > radius * 0.82f ? 'C' : 'c';
        }
        if (r < radius * 0.28f) {
            return 'c';
        }
        double spoke = Math.atan2(y, x) / Math.PI * spokes / 2.0;
        return Math.abs(spoke - Math.round(spoke)) * r < radius * 0.10f ? 'w' : '.';
    }

    // ---- The body -----------------------------------------------------------------------------------------

    private static int body(Spot s) {
        switch (s.cut) {
            case 'c':
                return copper(s, 0.0f);
            case 'C':
                return copper(s, -0.18f);
            case 'h':
                return ramp(GLASS, 0.72f);
            case 'k':
                return ramp(GLASS, 0.10f);
            case 'v':
                return 0xFF0B0A10;
            case 'r':
                return copper(s, 0.22f);
            case 'e':
                return ramp(STEEL, 0.78f + 0.2f * s.noise(4));
            case 'E':
                return ramp(STEEL, 0.36f + 0.16f * s.noise(4));
            case 'R':
                return ramp(RED, 0.85f);
            case 'g':
                return ramp(EMBER, 0.25f);
            case 'q':
                return ramp(RED, 0.45f + 0.3f * s.noise(6));
            case 'w':
                return ramp(LEATHER, 0.45f + 0.25f * s.noise(6));
            default:
                break;
        }
        if (s.name.startsWith("face_")) {
            return faceOf(s);
        }
        if (s.name.startsWith("hair_")) {
            return hairOf(s);
        }
        if (CLOTH.contains(s.name)) {
            return cloth(s);
        }
        boolean light = s.path.startsWith("silent_volley");
        switch (s.name) {
            case "slit":
                return s.side == 4 && s.b > 0 ? ramp(EMBER, (s.b == 1 ? 0.42f : 0.2f) - 0.05f * Math.abs(s.a - 2.5f)) : 0xFF0B0A10;
            case "torso":
                return light ? quilt(s) : chain(s);
            case "sleeve":
            case "limb":
                return light ? quilt(s) : chain(s);
            case "fist":
                return s.side == 1 || s.side == 2 ? glass(s, s.b == s.rows - 1 ? -0.14f : 0.0f) : ramp(LEATHER, 0.30f + 0.2f * s.noise(8));
            case "grip":
                return ramp(LEATHER, (s.a + s.b & 1) == 0 ? 0.52f : 0.24f);
            case "stock":
            case "butt":
            case "tiller":
                return ramp(LEATHER, 0.22f + 0.18f * s.noise(8) + (s.b % 5 == 0 ? 0.12f : 0.0f));
            case "pole":
                return s.b == 3 || s.b == 9 ? copper(s, -0.1f) : ramp(QUILT, 0.34f + 0.25f * s.noise(8) + (s.a == 0 ? 0.12f : 0.0f));
            case "strap":
                return s.a % 4 == 1 ? copper(s, 0.0f) : ramp(LEATHER, 0.42f);
            case "scabbard":
                return s.b == 0 || s.b >= s.rows - 2 ? copper(s, 0.0f) : ramp(LEATHER, 0.20f + 0.1f * s.noise(8));
            case "quarrel":
                return s.b < 2 ? ramp(STEEL, 0.7f) : ramp(LEATHER, 0.5f);
            case "moon_core", "point_core":
                return ramp(STEEL, 0.62f + 0.2f * s.noise(4));
            case "cord":
                return ramp(LEATHER, 0.9f);
            case "belt":
                return belt(s);
            case "pack":
                return pack(s);
            case "guard":
            case "pommel":
            case "boss":
            case "foot":
            case "ring":
            case "butt_spike":
            case "socket":
            case "hub":
            case "axle":
            case "elbow":
            case "ridge":
            case "cup":
            case "battlement":
                return s.path.contains("pauldron") ? glass(s, 0.0f) : copper(s, 0.0f);
            default:
                return plate(s);
        }
    }

    /** Glass with what is riveted on it. */
    private static int plate(Spot s) {
        boolean wall = !s.isLid();
        boolean last = wall && s.b == s.rows - 1;
        String kind = s.path.substring(0, s.path.indexOf('/'));
        switch (s.name) {
            case "lame_low", "lame_mid", "lame_top", "great_low", "great_mid", "great_top" -> {
                if (last) {
                    return kind.equals("irongate_halberdier") || s.name.equals("great_mid") ? glass(s, 0.20f) : copper(s, -0.04f);
                }
                boolean studs = kind.equals("obsidian_vanguard") ? !s.name.equals("lame_mid") : s.name.equals("great_top");
                if (studs && wall && s.b == s.rows - 2 && s.a % 2 == 1) {
                    return copper(s, 0.26f);
                }
            }
            case "cuff" -> {
                if (wall && s.b == 0) {
                    return kind.equals("obsidian_vanguard") ? copper(s, 0.0f) : glass(s, 0.22f);
                }
            }
            case "knee" -> {
                if (s.side == 4 && (s.a == 0 || s.b == 0)) {
                    return copper(s, 0.05f);
                }
            }
            case "hip_plate", "thigh_plate", "skirt_low", "skirt_front", "skirt_back", "rump" -> {
                if (last && s.name.startsWith("skirt")) {
                    return copper(s, -0.06f);
                }
                if (wall && s.b == 1 && !s.name.startsWith("skirt") && s.columns > 3 && s.a == s.columns - 1) {
                    return copper(s, 0.12f);
                }
            }
            case "prow" -> {
                if (s.side == 4 && s.b == 0) {
                    return copper(s, 0.05f);
                }
            }
            case "cuirass" -> {
                if (s.side == 5 && (s.a == 3 || s.a == 4)) {
                    return glass(s, s.a == 3 ? 0.22f : -0.18f);
                }
            }
            case "belly" -> {
                if (wall && s.b == s.rows - 1) {
                    return glass(s, -0.2f);
                }
                if (s.side == 4 && s.b == 1 && (s.a == 1 || s.a == 6)) {
                    return copper(s, 0.2f);
                }
            }
            case "greave" -> {
                if (s.side == 5 && s.a > 0 && s.a < s.columns - 1) {
                    return s.b == 1 || s.b == 4 ? ramp(LEATHER, 0.55f) : chain(s);
                }
            }
            case "vambrace" -> {
                if (s.side == 0) {
                    return s.b == 1 || s.b == 3 ? ramp(LEATHER, 0.55f) : glass(s, -0.08f);
                }
            }
            case "sabaton" -> {
                if (s.side == 3) {
                    return ramp(LEATHER, 0.08f);
                }
                int from = s.side == 2 ? s.b : s.a;
                if (s.side != 4 && s.side != 5) {
                    return glass(s, from % 2 == 0 ? 0.10f : -0.10f);
                }
            }
            case "dome", "peak", "brow" -> {
                if (wall && last) {
                    return s.name.equals("dome") && kind.equals("obsidian_vanguard") ? copper(s, 0.0f) : glass(s, -0.12f);
                }
            }
            case "upper" -> {
                if (s.side == 4 && s.b == s.rows - 1) {
                    return glass(s, 0.26f);
                }
            }
            case "tail" -> {
                if (last) {
                    return copper(s, -0.05f);
                }
                return glass(s, s.b % 2 == 0 ? 0.08f : -0.12f);
            }
            case "spike_tip_0", "spike_tip_1", "spike_tip_2" -> {
                return glass(s, 0.40f);
            }
            case "spike_0", "spike_1", "spike_2" -> {
                return last ? copper(s, 0.0f) : glass(s, 0.24f - 0.08f * s.b);
            }
            case "tower" -> {
                // An arrow slit in each of its walls
                if (s.side == 1 && (s.a == 1 || s.a == 2) && s.b > 2 && s.b < 6) {
                    return s.a == 1 ? 0xFF0B0A10 : glass(s, 0.22f);
                }
                if (wall && s.b == 6) {
                    return copper(s, -0.05f);
                }
            }
            case "lintel" -> {
                if (s.side == 4 && s.b == 1) {
                    return s.a % 2 == 0 ? copper(s, 0.15f) : glass(s, -0.1f);
                }
            }
            case "toe" -> {
                return glass(s, 0.16f);
            }
            case "horn", "horn_mid", "horn_tip" -> {
                if (s.name.equals("horn") && s.a == 0 && !s.isLid() && s.side > 3) {
                    return copper(s, 0.0f);
                }
                return glass(s, s.name.equals("horn_tip") ? 0.34f : s.name.equals("horn_mid") ? 0.18f : 0.04f);
            }
            default -> {
            }
        }
        return glass(s, 0.0f);
    }

    /**
     * Broken glass: slanted facets that hardly differ, the edges bright, and across a larger plate one streak of light
     * from edge to edge. Never a single bright texel: that would look like dust and not like glass.
     */
    private static int glass(Spot s, float more) {
        int id = s.name.hashCode() * 31 + s.side * 7;
        boolean falling = hash(id, 2, 0, 71) < 0.5f;
        int along = falling ? s.a + s.b : s.a + s.rows - 1 - s.b;
        int longest = s.columns + s.rows - 2;
        boolean large = !s.name.equals("hind") && !s.name.startsWith("collar") && s.columns >= 4 && s.rows >= 4 && s.columns + s.rows >= 10 && !s.isLid();
        int streak = Math.round(longest * (0.34f + 0.32f * hash(id, 3, 0, 71)));
        float v = 0.25f + more;
        if (large) {
            // Before the streak one facet, after it another
            v += along < streak ? 0.05f : -0.05f;
            if (along == streak) {
                v += 0.30f;
            } else if (along == streak + 1) {
                v += 0.17f;
            }
        }
        if (s.isLid()) {
            v += s.side == 2 ? 0.14f : -0.16f;
        } else {
            v += (0.5f - (s.b + 0.5f) / s.rows) * 0.14f;
            if (s.b == 0 && s.rows > 2) {
                v += 0.30f;
            } else if (s.b == s.rows - 1 && s.rows > 2) {
                v -= 0.10f;
            }
        }
        return ramp(GLASS, v);
    }

    private static int copper(Spot s, float more) {
        float v = 0.50f + (s.noise(2) - 0.5f) * 0.26f + more;
        if (!s.isLid()) {
            v += s.b == 0 ? 0.10f : 0.0f;
        } else {
            v += s.side == 2 ? 0.14f : -0.16f;
        }
        return ramp(COPPER, v);
    }

    private static int cloth(Spot s) {
        float across = s.side < 2 ? s.z : s.x;
        float fold = (float) Math.sin(across * 1.9f + Math.sin(s.y * 0.45f) * 0.8f);
        float v = 0.40f + 0.20f * fold + (s.noise(7) - 0.5f) * 0.12f;
        boolean cape = s.path.startsWith("obsidian_vanguard") && s.name.startsWith("cape");
        if (cape) {
            v -= 0.10f;
            if (s.name.equals("cape") && s.b == 0) {
                return copper(s, 0.05f);
            }
        }
        boolean lowest = s.name.equals("hem") || s.name.equals("cape_hem") || s.name.equals("train") || s.name.equals("side_cloth");
        if (lowest && !s.isLid()) {
            v -= 0.22f * Math.max(0.0f, (s.b + 1.0f) / s.rows - 0.35f);
        }
        if (s.name.equals("cloth") && s.side == 4 && s.path.startsWith("obsidian_vanguard") && s.b == 3 && s.a == s.columns / 2) {
            return copper(s, 0.1f);
        }
        if (s.side == 2) {
            v += 0.10f;
        }
        return ramp(RED, v);
    }

    /** Rows of rings, each row lying the other way: seen as rows, not as squares. */
    private static int chain(Spot s) {
        float v = (s.b & 1) == 0 ? 0.40f : 0.26f;
        v += (s.a + (s.b >> 1)) % 3 == 0 ? -0.08f : 0.0f;
        return ramp(CHAIN, v - (s.isLid() ? 0.1f : 0.0f));
    }

    private static int quilt(Spot s) {
        boolean seam = !s.isLid() && s.a % 3 == 2;
        boolean stitch = s.b % 3 == 1;
        return ramp(QUILT, (seam ? 0.16f : 0.46f) + (stitch && !seam ? 0.12f : 0.0f) + (s.noise(9) - 0.5f) * 0.10f);
    }

    private static int belt(Spot s) {
        if (s.side == 4 && (s.a == s.columns / 2 || s.a == s.columns / 2 - 1)) {
            return copper(s, 0.15f);
        }
        return ramp(LEATHER, 0.32f + 0.15f * s.noise(8));
    }

    private static int pack(Spot s) {
        if (!s.isLid() && (s.b == 0 || s.b == s.rows - 1)) {
            return copper(s, -0.05f);
        }
        if (!s.isLid() && (s.b == 3 || s.b == 6)) {
            return s.side == 5 && s.a == s.columns / 2 ? copper(s, 0.2f) : ramp(LEATHER, 0.62f);
        }
        return s.side == 2 ? 0xFF120D10 : ramp(LEATHER, 0.26f + 0.16f * s.noise(8) - (s.a == 0 || s.a == s.columns - 1 ? 0.12f : 0.0f));
    }

    // ---- The one inside -----------------------------------------------------------------------------------

    // Light, because the model gives them the skin of the individual. Rows from the brow to the chin
    private static final String[][] FACES = {
            {"ssssssss", "sdssssds", "swpddpws", "sbbnnbbs", "ssdnnlds", "sdmmmmds", "ddssssdd"},
            {"dssssssd", "ssddddss", "slpddplx", "dbbnnbxd", "dDsnnxDd", "dDmmmmDd", "DddssddD"},
            {"ssssssss", "ssssssss", "sDpsspDs", "sbbnnbbs", "sssnnsss", "sssmmdss", "dsssssd" + "d"}};
    private static final String[][] HAIRS = {
            {"........", ".###.##.", "........", "........", "........", "........", "........"},
            {"........", ".##..##.", "........", "........", "#......#", "#+####+#", "+#+##+#+"},
            {"##.#.###", "#..##..#", "........", "........", "........", "+......+", "+++..+++"}};

    private static int faceOf(Spot s) {
        if (s.side != 4) {
            return SkinPainter.argb(255, 196, 184, 180);
        }
        return switch (FACES[s.name.charAt(5) - '0'][s.b].charAt(s.a)) {
            case 'l' -> 0xFFFFFFFF;
            case 'd' -> 0xFFDCCFCA;
            case 'D' -> 0xFFB7A29C;
            case 'w' -> 0xFFFDFDFF;
            case 'p' -> 0xFF2C2430;
            case 'b' -> 0xFFC49A9A;
            case 'n' -> 0xFFE6D2C8;
            case 'm' -> 0xFFA9706A;
            case 'x' -> 0xFFE59A90;
            default -> 0xFFF4EDEA;
        };
    }

    private static int hairOf(Spot s) {
        if (s.side != 4) {
            return 0;
        }
        return switch (HAIRS[s.name.charAt(5) - '0'][s.b].charAt(s.a)) {
            case '#' -> ramp(new int[]{0x9A9A9A, 0xC8C8C8, 0xF4F4F4}, s.noise(12));
            case '+' -> 0xFF8E8E8E;
            default -> 0;
        };
    }

    // ---- What glows ---------------------------------------------------------------------------------------

    private static int glow(Spot s) {
        if (s.name.equals("slit")) {
            if (s.side != 4 || s.b == 0) {
                return 0;
            }
            return ember((s.b == 1 ? 0.74f : 0.40f) - 0.09f * Math.abs(s.a - 2.5f));
        }
        if (s.cut == 'R') {
            return alpha(ramp(new int[]{0x8E120E, 0xE22A1C, 0xFF7A4A}, 0.35f + 0.5f * s.noise(13)), 255);
        }
        // The furnace shows through the seam of the breastplate, and between the two chevrons of the shield
        boolean broad = s.path.startsWith("obsidian_vanguard") || s.path.startsWith("obsidian_cleaver") || s.path.startsWith("ordvarg_standard_bearer");
        if (broad && s.name.equals("prow") && s.side == 4 && s.a == 0 && s.b > 0 && s.b < 4) {
            return ember(0.44f - 0.08f * s.b);
        }
        if (s.cut == 'g') {
            return ember(0.36f + 0.16f * s.noise(15));
        }
        return 0;
    }

    /** Light is added to what is there, so what glows less is darker and not thinner. */
    private static int ember(float v) {
        return 0xFF000000 | ramp(EMBER, v);
    }

    // ---- What was mended ----------------------------------------------------------------------------------

    private static int filigree(Spot s) {
        int level = switch (s.name) {
            case "cuirass", "prow" -> 0;
            case "lame_top", "lame_low", "great_mid", "board", "vambrace" -> 1;
            case "lame_mid", "great_low", "wing_plate", "fin", "greave", "cuisse", "hind", "skirt_back" -> 2;
            default -> -1;
        };
        boolean broad = s.columns >= 4 && s.rows >= 4 && !s.isLid() && s.side != 0;
        if (level < 0 || !broad || s.cut == 'e' || s.cut == 'E' || s.cut == 'R' || s.cut == 'c') {
            return 0;
        }
        int id = s.path.hashCode() * 31 + s.side;
        boolean front = s.side == 4 && (s.name.equals("board") || s.name.equals("prow") || s.name.equals("cuirass") || s.name.endsWith("_top")) || s.side == 1 && s.name.equals("lame_low");
        if (!front && hash(id, 1, 1, 91) < 0.45f || !onVein(s, id)) {
            return 0;
        }
        return alpha(ramp(COPPER, 0.60f + 0.16f * hash(id, s.b, 2, 91)), FROM_LEVEL[level]);
    }

    /** One crack from the upper to the lower edge, a texel wide and joined from row to row, and a branch that dies away. */
    private static boolean onVein(Spot s, int id) {
        int at = 1 + (int) (hash(id, 0, 3, 91) * (s.columns - 2));
        int fork = 1 + (int) (hash(id, 0, 4, 91) * (s.rows - 2));
        int turn = at < s.columns / 2 ? 1 : -1;
        for (int row = 0; row <= s.b; row++) {
            int step = hash(id, row, 5, 91) < 0.42f ? hash(id, row / 3, 6, 91) < 0.5f ? -1 : 1 : 0;
            int next = Math.max(0, Math.min(s.columns - 1, at + step));
            if (row == s.b && (s.a == at || s.a == next)) {
                return true;
            }
            int out = row - fork;
            if (row == s.b && s.columns >= 6 && s.rows >= 6 && out >= 0 && out < 3 && s.a == at + turn * (out + 1)) {
                return true;
            }
            at = next;
        }
        return false;
    }

    // ---- What the field leaves ----------------------------------------------------------------------------

    private static int mud(Spot s) {
        if (s.name.startsWith("face_") || s.name.startsWith("hair_") || s.name.equals("slit")) {
            return 0;
        }
        float height = 24.0f - s.y;
        float reach = CLOTH.contains(s.name) ? 11.0f : 8.0f;
        float patch = facet(s.x, s.y, s.z, 2.4f, 57)[0];
        float much = (reach - height) / reach + (patch - 0.5f) * 0.55f + (s.noise(17) - 0.5f) * 0.25f;
        if (much > 0.12f) {
            float wet = Math.min(1.0f, much);
            return alpha(ramp(new int[]{0x6E5D4A, 0x54432F, 0x3A2C1E}, wet), Math.round(90 + 140 * wet));
        }
        // Pale ash settles in patches on whatever looks up
        return s.side == 2 && patch > 0.55f ? alpha(0x8F8B86, 105) : 0;
    }

    // ---- Tools --------------------------------------------------------------------------------------------

    /** @return the brightness of the facet around this place, 0 to 1, and how far the ridge to the next one is */
    private static float[] facet(float x, float y, float z, float size, int salt) {
        int cx = (int) Math.floor(x / size);
        int cy = (int) Math.floor(y / size);
        int cz = (int) Math.floor(z / size);
        float nearest = 1e9f;
        float second = 1e9f;
        float tone = 0.0f;
        for (int i = cx - 1; i <= cx + 1; i++) {
            for (int j = cy - 1; j <= cy + 1; j++) {
                for (int k = cz - 1; k <= cz + 1; k++) {
                    float dx = (i + hash(i, j, k, salt)) * size - x;
                    float dy = (j + hash(i, j, k, salt + 1)) * size - y;
                    float dz = (k + hash(i, j, k, salt + 2)) * size - z;
                    float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d < nearest) {
                        second = nearest;
                        nearest = d;
                        tone = hash(i, j, k, salt + 3);
                    } else if (d < second) {
                        second = d;
                    }
                }
            }
        }
        return new float[]{tone, second - nearest};
    }

    private static float hash(int x, int y, int z, int salt) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177 + salt * 1103515245;
        h = (h ^ h >>> 13) * 1274126177;
        h = (h ^ h >>> 16) * 668265263;
        return ((h ^ h >>> 15) & 0xFFFF) / 65535.0f;
    }

    static int ramp(int[] colors, float v) {
        float at = Math.max(0.0f, Math.min(1.0f, v)) * (colors.length - 1);
        int i = Math.min(colors.length - 2, (int) at);
        return PreviewStage.mix(colors[i], colors[i + 1], at - i);
    }

    private static int alpha(int color, int alpha) {
        return color & 0xFFFFFF | alpha << 24;
    }
}
