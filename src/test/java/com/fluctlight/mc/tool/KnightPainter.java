package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.LegionModel;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;

import java.io.IOException;

/**
 * Paints the white lamps: enamelled plate with gold rims, white cloth with a golden lining, and what war adds to them.
 * Every class gets its skin, a {@code _glow} for whatever shines at night, a {@code _mud} that rises from the hem, and
 * a {@code _filigree} of golden seams whose alpha says from which level on they are seen.
 */
public final class KnightPainter {
    static final LegionClass[] WHITE = {LegionClass.LAMPBEARER_LANCER, LegionClass.VIGIL_SHIELD, LegionClass.BELL_ARCHER, LegionClass.STANDARD_BEARER};
    private static final int SIZE = 128;

    // From the deepest shadow to the brightest light
    static final int[] PLATE = {0x28304A, 0x586690, 0x8A9AC0, 0xB8C5DE, 0xE0E4EA, 0xF8F6F0, 0xFFFFFC};
    static final int[] GOLD = {0x3E200C, 0x7A4818, 0xB07A2A, 0xD6A344, 0xF0CB72, 0xFFE9A8, 0xFFF9DC};
    static final int[] CLOTH = {0x4A557C, 0x7C8AB2, 0xA6B3D2, 0xCBD4E6, 0xEAECEE, 0xFBF9F3, 0xFFFFFC};
    static final int[] LINING = {0x6A4218, 0xA0702E, 0xC89A4C, 0xE0BA70, 0xEFD396, 0xF8E6B8, 0xFFF4D6};
    static final int[] NAVY = {0x070A18, 0x121A34, 0x1E2B52, 0x2E4072, 0x425A92, 0x6480B4, 0x9AB2D8};
    static final int[] LEATHER = {0x180D0A, 0x34201A, 0x523628, 0x74503A, 0x966C4E, 0xB48B68, 0xD0AC88};
    private static final int[] STEEL = {0x20242E, 0x4A5262, 0x78828F, 0xA4ADB8, 0xC8CFD6, 0xE4E9EC, 0xFFFFFF};
    private static final int[] MAIL = {0x1E2430, 0x3E4656, 0x626C7E, 0x8892A2, 0xAAB3BF, 0xC8CED6, 0xE6EAEE};
    private static final int[] SKIN = {0x8A5A50, 0xB98074, 0xDCA698, 0xF0C6B6, 0xFBDDCF, 0xFFEBE0, 0xFFF6F0};
    private static final int[] HAIR = {0x3C3834, 0x6E6962, 0x9A948C, 0xBEB8AF, 0xDCD7CE, 0xF2EEE6, 0xFFFFFF};
    static final int[] FLAME = {0xD8701C, 0xF09A30, 0xFFC24E, 0xFFD97A, 0xFFEBA8, 0xFFF6D2, 0xFFFFF4};

    /** Whose skin is being painted. */
    private static LegionClass bearer = LegionClass.LAMPBEARER_LANCER;

    private KnightPainter() {
    }

    public static void main(String[] args) throws IOException {
        for (LegionClass c : WHITE) {
            String path = "entity/legion/" + c.key(NationId.CANDELIS);
            SkinPainter.save(paint(c, KnightPainter::inShade), path + ".png");
            SkinPainter.save(paint(c, KnightPainter::glow), path + "_glow.png");
            SkinPainter.save(paint(c, KnightPainter::mud), path + "_mud.png");
            SkinPainter.save(paint(c, KnightPainter::seams), path + "_filigree.png");
        }
    }

    private static java.awt.image.BufferedImage paint(LegionClass c, SkinPainter.Brush brush) {
        bearer = c;
        return SkinPainter.paint(LegionModel.createBodyLayer(c, NationId.CANDELIS).bakeRoot(), SIZE, SIZE, brush);
    }

    // ---- What is where --------------------------------------------------------------------------------

    /**
     * The game lights the left and right of everything least, and a warm white in half light is a dirty grey. So the
     * whites there lean to the blue of the sky, which the eye takes for white in the shade.
     */
    private static int inShade(SkinPainter.Texel t) {
        int color = skin(t);
        String leaf = leaf(t);
        if (t.side > 1 || leaf.startsWith("face_") || leaf.startsWith("hair_")) {
            return color;
        }
        int red = color >> 16 & 255;
        int blue = color & 255;
        return Math.min(red, blue) < 0xB0 || red - blue > 0x18 ? color : PreviewStage.mix(color, 0xFFF1F6FF, 0.72f);
    }

    private static int skin(SkinPainter.Texel t) {
        String leaf = leaf(t);
        String above = above(t);
        if (above.startsWith("cloak_")) {
            return cloak(t, above.charAt(6) - '0');
        }
        if (leaf.startsWith("face_")) {
            return face(t, leaf.charAt(5) - '0');
        }
        if (leaf.startsWith("hair_")) {
            return hair(t, leaf.charAt(5) - '0');
        }
        return switch (leaf) {
            // Plate with a golden rim below
            case "dome" -> dome(t);
            case "cap" -> above.startsWith("pauldron") ? ramp(PLATE, plateLight(t) + 0.04f) : gold(t, 0.66f);
            case "lame", "lame_2" -> upright(t) && t.j == t.rows - 1 ? ramp(PLATE, plateLight(t) - 0.26f) : ramp(PLATE, plateLight(t) + 0.03f);
            case "cuirass" -> cuirass(t);
            case "breast_r", "breast_l" -> breast(t);
            case "fauld" -> fauld(t);
            case "waist" -> waist(t);
            case "gorget" -> rimmed(t, plateLight(t), true, false);
            case "collar" -> t.side == 2 ? ramp(PLATE, 0.5f) : ramp(PLATE, plateLight(t) - 0.10f);
            case "haute", "plate" -> above.equals("visor") ? visor(t) : rimmed(t, plateLight(t), leaf.equals("haute"), !leaf.equals("haute"));
            case "rerebrace" -> t.j < 2 && t.side != 2 ? mail(t) : ramp(PLATE, plateLight(t) - 0.05f);
            case "couter", "poleyn" -> rimmed(t, plateLight(t) + 0.05f, false, true);
            case "disc" -> disc(t);
            case "vambrace" -> engraved(t);
            case "cuff" -> rimmed(t, plateLight(t), false, true);
            case "gauntlet" -> gauntlet(t);
            case "cuisse" -> cuisse(t);
            case "greave" -> engraved(t);
            case "sabaton", "toe" -> sabaton(t);
            case "wing" -> above.equals("head") ? headWing(t) : rimmed(t, plateLight(t), true, false);
            // The helmet
            case "skull" -> skull(t);
            case "nape" -> nape(t);
            case "tail" -> rimmed(t, plateLight(t), false, true);
            case "comb", "rosette_r", "rosette_l", "socket", "ring", "ring_2", "shoe", "guard", "pommel", "clasp_r", "clasp_l", "base", "boss" -> gold(t, 0.66f);
            case "wing_r", "wing_l" -> headWing(t);
            case "fan" -> fan(t);
            case "brush" -> t.j < 1 ? gold(t, 0.70f) : ramp(CLOTH, 0.86f + (t.i % 2 == 0 ? 0.08f : -0.14f) - 0.03f * t.j);
            case "flap_r", "flap_l" -> rimmed(t, plateLight(t), false, true);
            case "stem", "cup" -> gold(t, 0.62f);
            case "capelet" -> capelet(t);
            case "edge" -> prow(t);
            case "chin", "cheek_r", "cheek_l" -> visorSide(t);
            case "plume", "arch", "fall", "end" -> plume(t);
            // Cloth
            case "cloth", "skirt", "side" -> tabard(t);
            case "coat" -> coat(t);
            case "mantle" -> mantle(t);
            case "belt" -> belt(t);
            case "coif", "hood" -> above.equals("head") ? hood(t) : mail(t);
            case "peak", "point" -> above.equals("weapon") || above.equals("sword") ? blade(t) : hoodBack(t);
            case "scarf", "cape" -> leaf.equals("cape") ? cape(t) : ramp(NAVY, clothLight(t, 1.7f, 0.12f) - 0.28f);
            case "sleeve", "cuffed" -> sleeve(t, leaf);
            case "trouser" -> ramp(NAVY, clothLight(t, 1.3f, 0.10f) - 0.40f);
            case "boot", "vamp", "bracer", "glove", "strap", "quiver" -> leather(t);
            case "strap_a", "strap_b" -> t.side == 4 && t.j % 4 == 1 ? gold(t, 0.62f) : leather(t);
            // Arms
            case "blade" -> blade(t);
            case "grip" -> ramp(LEATHER, t.j % 2 == 0 ? 0.55f : 0.30f);
            case "scabbard" -> scabbard(t);
            case "emblem" -> emblem(t);
            case "flame" -> ramp(FLAME, 0.55f + 0.45f * (1.0f - Math.abs(v(t) - 0.55f) * 2.0f));
            case "lantern", "lamp", "arm", "crook" -> gold(t, 0.5f);
            case "weapon", "stub" -> ramp(LEATHER, (t.j + t.i) % 3 == 0 ? 0.62f : 0.36f);
            case "vamplate", "cone", "cone_2" -> vamplate(t, leaf);
            case "butt", "shaft", "shaft_2", "head", "splinters" -> shaft(t, leaf);
            case "board", "board_r", "board_l" -> shieldBoard(t, leaf.equals("board"));
            case "arrows" -> ramp(CLOTH, t.noise(3) * 0.7f + 0.2f);
            case "arrow" -> ramp(LEATHER, 0.8f);
            case "roll" -> ramp(CLOTH, clothLight(t, 1.0f, 0.1f) - 0.12f);
            case "staff", "foot", "pole" -> ramp(LEATHER, 0.55f + 0.2f * t.noise(4));
            case "tip" -> above.equals("head") ? hoodBack(t) : ramp(PLATE, 0.75f + 0.1f * t.noise(5));
            case "bow", "limb_u", "limb_l" -> ramp(PLATE, 0.75f + 0.1f * t.noise(5));
            case "string_u", "string_l" -> 0xFFF4EED8;
            case "body", "bell" -> gold(t, 0.7f);
            default -> 0xFFFF00FF;
        };
    }

    private static String leaf(SkinPainter.Texel t) {
        return t.part.substring(t.part.lastIndexOf('/') + 1);
    }

    private static String above(SkinPainter.Texel t) {
        int cut = t.part.lastIndexOf('/');
        int before = t.part.lastIndexOf('/', cut - 1);
        return cut < 0 ? "" : t.part.substring(before + 1, cut);
    }

    // ---- Light ----------------------------------------------------------------------------------------

    private static float u(SkinPainter.Texel t) {
        return (t.i + 0.5f) / t.columns;
    }

    private static float v(SkinPainter.Texel t) {
        return (t.j + 0.5f) / t.rows;
    }

    private static boolean upright(SkinPainter.Texel t) {
        return t.side != 2 && t.side != 3;
    }

    /** How bright a bent plate is here: a band of light a little off the middle, a cold edge, a few scratches. */
    private static float plateLight(SkinPainter.Texel t) {
        float l;
        if (t.side == 2) {
            l = 0.93f - 0.05f * Math.abs(u(t) - 0.5f);
        } else if (t.side == 3) {
            l = 0.52f;
        } else {
            float u = u(t);
            float band = (u - 0.36f) / 0.20f;
            // Left and right get so little light in the game that a plate there may not be dark by itself as well
            float falling = t.side < 2 ? 0.15f : 0.27f;
            l = (t.side < 2 ? 0.84f : 0.80f) + 0.16f * (float) Math.exp(-band * band) - falling * sq(2.0f * u - 1.0f) * (u > 0.5f ? 1.0f : 0.35f) + 0.09f * (0.5f - v(t));
        }
        l += 0.05f * (t.noise(1) - 0.5f);
        if (t.noise(2) > 0.965f) {
            l -= 0.14f;
        }
        return l;
    }

    private static float clothLight(SkinPainter.Texel t, float folds, float depth) {
        if (t.side == 3) {
            return 0.45f;
        }
        float across = t.side == 0 || t.side == 1 ? t.z : t.x;
        float wave = (float) Math.sin(across * folds + 0.9f * Math.sin(t.y * 0.31f) + 0.4f);
        float second = (float) Math.sin(across * folds * 2.3f + t.y * 0.22f + 1.7f);
        // Crests stay white and only the valleys fall into the cold: deep folds must not make the cloth grey
        float fold = depth * wave + depth * 0.45f * second;
        return 0.87f + (fold < 0.0f ? 2.2f : 0.9f) * fold + 0.03f * (t.noise(6) - 0.5f);
    }

    private static float sq(float v) {
        return v * v;
    }

    static int ramp(int[] colors, float light) {
        float at = Math.max(0.0f, Math.min(0.9999f, light)) * (colors.length - 1);
        int i = (int) at;
        return PreviewStage.mix(0xFF000000 | colors[i], 0xFF000000 | colors[i + 1], at - i);
    }

    private static int gold(SkinPainter.Texel t, float light) {
        float l = light + (t.side == 2 ? 0.20f : t.side == 3 ? -0.30f : 0.10f * (0.5f - v(t)));
        // A gleam that runs along a rim, not a chessboard
        float along = t.side == 0 || t.side == 1 ? t.z * 0.9f + t.y * 0.5f : t.x * 0.9f + t.y * 0.5f;
        l += 0.13f * (float) Math.sin(along + 0.8f);
        return ramp(GOLD, l + 0.05f * (t.noise(9) - 0.5f));
    }

    // ---- Plate ----------------------------------------------------------------------------------------

    private static int rimmed(SkinPainter.Texel t, float light, boolean top, boolean bottom) {
        if (upright(t) && t.rows > 1 && (bottom && t.j == t.rows - 1 || top && t.j == 0)) {
            return gold(t, 0.66f);
        }
        if (upright(t) && bottom && t.j == t.rows - 2 && t.rows > 2) {
            light -= 0.10f; // the shadow line above the rim
        }
        return ramp(PLATE, light);
    }

    private static int engraved(SkinPainter.Texel t) {
        float l = plateLight(t);
        boolean outside = t.side == 0 && t.x < 0 || t.side == 1 && t.x > 0;
        if (t.side == 4 && t.i == t.columns / 2 && t.j > 0) {
            return gold(t, 0.52f);
        }
        if (outside && t.j % 2 == 1) {
            l -= 0.13f;
        }
        return ramp(PLATE, l);
    }

    private static int dome(SkinPainter.Texel t) {
        if (upright(t) && t.j == t.rows - 1) {
            return gold(t, 0.68f);
        }
        float l = plateLight(t);
        if (t.side == 2) {
            return ramp(PLATE, l);
        }
        return ramp(PLATE, l + (t.j == 0 ? 0.08f : 0.0f));
    }

    private static int cuirass(SkinPainter.Texel t) {
        if (t.side == 5) {
            // A spine of light down the back, mostly under the cloak
            return ramp(PLATE, plateLight(t) - 0.06f - (t.i == t.columns / 2 ? 0.12f : 0.0f));
        }
        return rimmed(t, plateLight(t) - 0.04f, false, true);
    }

    private static int breast(SkinPainter.Texel t) {
        if (t.side == 4) {
            float toward = 1.0f - Math.abs(t.x) / 4.0f;
            float l = 0.82f + 0.14f * toward - 0.10f * v(t) + (t.x < 0.0f ? 0.03f : -0.03f);
            if (t.j == t.rows - 1) {
                return gold(t, 0.64f);
            }
            if (t.j == 0) {
                return gold(t, 0.58f);
            }
            // Flutes that fan out from the middle of the waist
            if (((int) (Math.abs(t.x) * 1.0f + t.j * 0.34f)) % 2 == 1) {
                l -= 0.09f;
            }
            return ramp(PLATE, l);
        }
        return ramp(PLATE, plateLight(t));
    }

    private static int fauld(SkinPainter.Texel t) {
        if (!upright(t)) {
            return ramp(PLATE, plateLight(t));
        }
        if (t.j == t.rows - 1) {
            return gold(t, 0.62f);
        }
        return ramp(PLATE, plateLight(t) - (t.j % 2 == 1 ? 0.16f : 0.0f));
    }

    private static int waist(SkinPainter.Texel t) {
        return upright(t) ? ramp(PLATE, plateLight(t) - (t.j % 2 == 0 ? 0.02f : 0.22f)) : ramp(PLATE, 0.5f);
    }

    private static int disc(SkinPainter.Texel t) {
        boolean face = t.side == 0 || t.side == 1;
        return face && t.i == 1 && t.j == 1 ? gold(t, 0.75f) : ramp(PLATE, plateLight(t) + (t.isEdge() ? 0.04f : -0.08f));
    }

    private static int gauntlet(SkinPainter.Texel t) {
        if (!upright(t)) {
            return ramp(PLATE, plateLight(t) - 0.08f);
        }
        return ramp(PLATE, plateLight(t) - (t.j == 1 ? 0.20f : 0.02f) - (t.j == 2 && t.i % 2 == 0 ? 0.12f : 0.0f));
    }

    private static int cuisse(SkinPainter.Texel t) {
        if (!upright(t)) {
            return ramp(PLATE, 0.45f);
        }
        if (t.side == 5 || t.x < 0 && t.side == 1 || t.x > 0 && t.side == 0) {
            return mail(t);
        }
        float l = plateLight(t) - 0.03f;
        if (t.side == 4 && t.i == 1) {
            l += 0.06f;
        }
        return ramp(PLATE, t.j == 4 ? l - 0.16f : l);
    }

    private static int sabaton(SkinPainter.Texel t) {
        float l = plateLight(t);
        if (t.side == 2) {
            return ramp(PLATE, l - (t.j % 2 == 0 ? 0.15f : 0.0f));
        }
        if (t.side == 3) {
            return ramp(LEATHER, 0.2f);
        }
        return upright(t) && t.j == t.rows - 1 && t.rows > 1 ? ramp(PLATE, l - 0.30f) : ramp(PLATE, l);
    }

    private static int mail(SkinPainter.Texel t) {
        float l = 0.60f + ((t.i + t.j) % 2 == 0 ? 0.06f : -0.07f) + 0.07f * (float) Math.sin(t.x * 0.9f + t.z) - 0.10f * v(t);
        return ramp(MAIL, t.side == 3 ? 0.2f : l + 0.08f * (t.noise(8) - 0.5f));
    }

    // ---- The helmet -----------------------------------------------------------------------------------

    private static int skull(SkinPainter.Texel t) {
        float l = plateLight(t) + 0.02f;
        if (t.side == 4 && t.j == t.rows - 1) {
            return gold(t, 0.66f);
        }
        if (t.side == 2) {
            return ramp(PLATE, 0.95f - 0.05f * Math.abs(t.x));
        }
        if (upright(t) && t.j == t.rows - 1) {
            l -= 0.12f;
        }
        return ramp(PLATE, l);
    }

    private static int nape(SkinPainter.Texel t) {
        if (t.side == 5 && t.j % 2 == 1) {
            return ramp(PLATE, plateLight(t) - 0.18f);
        }
        return ramp(PLATE, plateLight(t) - 0.04f);
    }

    private static int visor(SkinPainter.Texel t) {
        if (t.side == 4) {
            if (t.j == 1) {
                return t.i == t.columns / 2 ? gold(t, 0.7f) : 0xFF0C0E16;
            }
            if (t.j == 0) {
                return gold(t, 0.70f);
            }
            float l = 0.90f - 0.05f * Math.abs(t.x) - (t.j == 2 ? 0.0f : 0.05f);
            return ramp(PLATE, l);
        }
        return t.side == 5 ? 0xFF2A2420 : ramp(PLATE, plateLight(t));
    }

    private static int prow(SkinPainter.Texel t) {
        if (t.side == 2) {
            return ramp(PLATE, 0.98f);
        }
        if (!upright(t)) {
            return ramp(PLATE, 0.4f);
        }
        // One flank catches the light, the other does not: that is what makes the edge
        float l = (t.x > 0.0f ? 0.84f : 0.97f) - 0.05f * t.j;
        return ramp(PLATE, l);
    }

    private static int visorSide(SkinPainter.Texel t) {
        boolean outside = t.side == 0 && t.x < 0 || t.side == 1 && t.x > 0;
        if (outside && t.j == 0) {
            return gold(t, 0.62f);
        }
        if (outside && t.side < 2 && t.j > 1 && Math.abs(t.z + 2.5f) < 1.1f) {
            return ramp(PLATE, (t.j + t.i) % 2 == 0 ? 0.26f : 0.80f); // breaths
        }
        return ramp(PLATE, plateLight(t) - (outside && t.j == t.rows - 1 ? 0.12f : 0.0f));
    }

    /** Three feathers of metal: the corners between them are cut away. */
    private static int headWing(SkinPainter.Texel t) {
        if (t.side == 0 || t.side == 1) {
            int back = t.side == 0 ? t.i : t.columns - 1 - t.i;
            back = t.z > 0 ? Math.round(t.z - 0.9f) : back;
            boolean gone = t.j == 0 && back < 4 || t.j == 1 && back < 2 || t.j == 2 && back < 1 || t.j == 3 && back > 4 || t.j == 4 && back > 2;
            if (gone) {
                return 0;
            }
            boolean outer = t.j == 0 || t.j == 1 && back < 4 || t.j == 2 && back < 2 || t.j == 3 && back < 1;
            return outer ? gold(t, 0.72f) : ramp(PLATE, 0.96f - (back % 2 == 0 ? 0.12f : 0.0f));
        }
        return 0;
    }

    /** Half a wheel of horsehair, every strand from the hub outward, with a golden band and golden tips. */
    private static int fan(SkinPainter.Texel t) {
        if (t.side != 4 && t.side != 5) {
            return 0;
        }
        float x = t.x;
        float y = t.y - FAN_HUB;
        float r = (float) Math.sqrt(x * x + y * y);
        float turn = (float) Math.atan2(x, -y);
        // Cut like the edge of a shell
        float edge = 6.2f + 0.25f * (float) Math.cos(turn * 14.0f);
        if (r > edge || y > 0.4f || r < 0.6f) {
            return 0;
        }
        if (r > edge - 0.75f || r > 3.3f && r < 4.0f) {
            return gold(t, r > 5.0f ? 0.72f : 0.60f);
        }
        float strand = (float) Math.sin(turn * 14.0f);
        return ramp(CLOTH, 0.86f + 0.13f * strand - (r < 3.3f ? 0.14f : 0.0f));
    }

    /** Height of the middle of the fan, on the crown of the head. */
    private static final float FAN_HUB = -10.2f;

    private static int capelet(SkinPainter.Texel t) {
        if (!upright(t)) {
            return ramp(CLOTH, t.side == 3 ? 0.45f : 0.95f);
        }
        if (t.j == t.rows - 1) {
            return gold(t, 0.64f);
        }
        return ramp(CLOTH, clothLight(t, 1.3f, 0.06f) - (t.j == t.rows - 2 ? 0.10f : 0.0f));
    }

    private static int plume(SkinPainter.Texel t) {
        float strand = (float) Math.sin((t.x + t.z * 0.6f) * 2.6f + t.y * 1.1f);
        float l = 0.86f + 0.10f * strand + 0.08f * (t.noise(12) - 0.5f);
        if (leaf(t).equals("end") && t.y > -5.8f) {
            return gold(t, 0.72f); // dipped in gold
        }
        if (t.side < 2) {
            // Barbs that sweep back from the quill, with a gap now and then
            int barb = Math.floorMod(t.i + 2 * t.j, 3);
            l += barb == 0 ? -0.26f : barb == 1 ? 0.10f : -0.04f;
        }
        return ramp(CLOTH, t.side == 3 ? 0.55f : l);
    }

    // ---- Cloth ----------------------------------------------------------------------------------------

    private static int cloak(SkinPainter.Texel t, int length) {
        float depth = 0.05f + 0.022f * length;
        boolean archer = bearer == LegionClass.BELL_ARCHER;
        int last = bearer == LegionClass.LAMPBEARER_LANCER ? 4 : archer ? 2 : 3;
        if (t.side == 4) {
            return archer ? ramp(NAVY, clothLight(t, 1.15f, depth) - 0.38f) : ramp(LINING, clothLight(t, 1.15f, depth) - 0.18f);
        }
        boolean hem = length == last && t.j == t.rows - 1;
        float l = clothLight(t, 1.15f, depth) + 0.02f;
        if (hem) {
            return archer ? ramp(NAVY, 0.52f) : gold(t, 0.62f);
        }
        int crest = t.side == 5 && !archer ? crest(t.x, t.y - 4.0f) : 0;
        if (crest != 0) {
            return crest == 1 ? gold(t, 0.50f) : 0xFFFFF0B4;
        }
        return ramp(CLOTH, l);
    }

    /** The sign of the white lamps, a flame in a broken ring: 1 for its metal, 2 for its light. */
    private static final String[] CREST = {
            "...##...",
            "#..##..#",
            "#.####.#",
            "#.#OO#.#",
            "#.#OO#.#",
            "#..##..#",
            ".#....#.",
            "..####..",
            "...##...",
            "...##...",
            "..####.."};

    private static int crest(float x, float y) {
        int i = (int) Math.floor(x + 4.0f);
        int j = (int) Math.floor(y);
        if (i < 0 || i > 7 || j < 0 || j >= CREST.length) {
            return 0;
        }
        char c = CREST[j].charAt(i);
        return c == '#' ? 1 : c == '.' ? 0 : 2;
    }

    private static int tabard(SkinPainter.Texel t) {
        float l = clothLight(t, 1.4f, 0.07f);
        boolean archer = bearer == LegionClass.BELL_ARCHER;
        boolean inside = leaf(t).equals("side") && (t.side == 1 && t.x < 0 || t.side == 0 && t.x > 0) || leaf(t).equals("skirt") && t.side == 4;
        if (inside) {
            return archer ? ramp(NAVY, l - 0.36f) : ramp(LINING, l - 0.2f);
        }
        boolean wide = t.columns > 2;
        boolean seam = wide && (t.i == 0 || t.i == t.columns - 1);
        boolean hem = upright(t) && t.j == t.rows - 1 && !above(t).equals("tabard");
        if (hem || seam && !archer) {
            return archer ? ramp(NAVY, 0.52f) : gold(t, 0.58f);
        }
        if (above(t).equals("tabard_2") && t.side == 4 && bearer == LegionClass.VIGIL_SHIELD && t.j == t.rows - 3 && t.i % 2 == 1) {
            return gold(t, 0.50f);
        }
        return ramp(CLOTH, l - 0.05f * v(t));
    }

    private static int coat(SkinPainter.Texel t) {
        return ramp(CLOTH, clothLight(t, 1.2f, 0.06f));
    }

    private static int mantle(SkinPainter.Texel t) {
        return upright(t) && t.j == t.rows - 1 ? gold(t, 0.62f) : ramp(CLOTH, clothLight(t, 1.5f, 0.10f));
    }

    private static int belt(SkinPainter.Texel t) {
        return t.side == 4 && Math.abs(t.x) < 1.0f ? gold(t, 0.72f) : ramp(LEATHER, 0.42f + (t.j == 0 ? 0.14f : 0.0f));
    }

    private static int hood(SkinPainter.Texel t) {
        if (t.side == 4 && t.i > 0 && t.i < t.columns - 1 && t.j > 1 && t.j < t.rows) {
            return t.j == 2 && (t.i == 1 || t.i == t.columns - 2) ? ramp(NAVY, 0.4f) : 0;
        }
        if (t.side == 4) {
            return ramp(NAVY, 0.45f);
        }
        return ramp(CLOTH, clothLight(t, 1.1f, 0.07f));
    }

    private static int hoodBack(SkinPainter.Texel t) {
        return ramp(CLOTH, t.side == 3 ? 0.70f : clothLight(t, 1.1f, 0.05f) - 0.03f);
    }

    private static int cape(SkinPainter.Texel t) {
        if (bearer == LegionClass.STANDARD_BEARER) {
            return upright(t) && t.j == t.rows - 1 ? gold(t, 0.62f) : ramp(CLOTH, clothLight(t, 1.5f, 0.05f));
        }
        return upright(t) && t.j == t.rows - 1 ? ramp(NAVY, 0.5f) : ramp(CLOTH, clothLight(t, 1.5f, 0.08f));
    }

    private static int sleeve(SkinPainter.Texel t, String leaf) {
        return leaf.equals("cuffed") && upright(t) && t.j == t.rows - 1 ? ramp(NAVY, 0.5f) : ramp(CLOTH, clothLight(t, 1.8f, 0.07f) - 0.02f);
    }

    private static int leather(SkinPainter.Texel t) {
        return ramp(LEATHER, 0.45f + 0.12f * (0.5f - v(t)) + 0.12f * (t.noise(14) - 0.5f) + (t.isEdge() ? 0.08f : 0.0f));
    }

    // ---- Skin and hair --------------------------------------------------------------------------------

    private static final int[] IRIS = {0xFF3E6C9A, 0xFF6A4A2C, 0xFF4C7A58, 0xFF5A5E78};

    private static int face(SkinPainter.Texel t, int who) {
        float l = 0.90f - 0.06f * v(t);
        if (t.side == 4) {
            boolean eye = t.i == 1 || t.i == 4;
            if (t.j == 3 && eye) {
                return 0xFF2A2230;
            }
            if (t.j == 4 && eye) {
                return IRIS[who];
            }
            if (t.j == 2 && (eye || t.i == 0 && who % 2 == 0 || t.i == 5 && who % 2 == 0)) {
                return 0xFFB08E7C; // brows, a little darker than the skin
            }
            if (t.j == 5 && t.i == (who % 2 == 0 ? 2 : 3)) {
                return ramp(SKIN, 0.46f);
            }
            if (t.j == 4 && (t.i == 0 || t.i == 5)) {
                l -= 0.12f;
            }
        }
        return ramp(SKIN, t.side == 3 ? 0.3f : l);
    }

    private static int hair(SkinPainter.Texel t, int who) {
        if (t.box == 0) {
            if (t.side == 3) {
                return 0;
            }
            if (t.side == 4 && t.j > 1 && !(t.j == 2 && (t.i + who) % 3 == 0) && !(t.i == 0 || t.i == 5)) {
                return 0;
            }
        }
        float across = t.side == 0 || t.side == 1 ? t.z : t.x;
        return ramp(HAIR, 0.72f + 0.16f * (float) Math.sin(across * 2.7f + t.y * 0.25f + who) - 0.14f * v(t));
    }

    // ---- Arms -----------------------------------------------------------------------------------------

    private static int blade(SkinPainter.Texel t) {
        boolean flat = t.side == 0 || t.side == 1;
        return ramp(STEEL, flat ? (t.i == 0 ? 0.95f : 0.62f) + 0.08f * (0.5f - v(t)) : 0.9f);
    }

    private static int scabbard(SkinPainter.Texel t) {
        return t.j == 0 || t.j == t.rows - 1 || t.j == 5 ? gold(t, 0.64f) : ramp(PLATE, 0.78f - (t.i % 2) * 0.1f);
    }

    private static int emblem(SkinPainter.Texel t) {
        return t.side == 4 ? t.j == 1 ? 0xFFFFF4C0 : gold(t, 0.85f) : gold(t, 0.6f);
    }

    private static int shaft(SkinPainter.Texel t, String leaf) {
        if (leaf.equals("splinters") && t.j < 4 && t.noise(21) > 0.25f + t.j * 0.18f) {
            return 0;
        }
        if (leaf.equals("head")) {
            return gold(t, 0.7f);
        }
        int around = switch (t.side) {
            case 4 -> t.i;
            case 1 -> 2 + t.i;
            case 5 -> 4 + t.i;
            default -> 6 + t.i;
        };
        if (upright(t) && Math.floorMod(around + t.j, 8) < 2) {
            return gold(t, 0.66f);
        }
        return ramp(PLATE, 0.86f + 0.08f * (t.noise(20) - 0.5f) - (t.i % 2) * 0.05f);
    }

    private static int vamplate(SkinPainter.Texel t, String leaf) {
        if (leaf.equals("vamplate") && (upright(t) || t.isEdge())) {
            return gold(t, 0.66f);
        }
        return ramp(PLATE, plateLight(t));
    }

    /** A drop: round above, drawn out to a point below, with a barred window and the flame in its bowl. */
    private static int shieldBoard(SkinPainter.Texel t, boolean middle) {
        float across = Math.abs(t.x - 5.5f);
        across = middle ? across : 3.0f + (across - 3.0f) / 0.936f;
        float y = t.y - 11.5f;
        float half = y < -5.0f ? 7.2f - 0.16f * sq(y + 5.0f) : y < 1.0f ? 7.2f : 7.2f * (1.0f - (float) Math.pow((y - 1.0f) / 12.6f, 1.7));
        if (across > half) {
            return 0;
        }
        boolean front = t.side == 4;
        if (across > half - 1.25f || y < -9.0f || !upright(t)) {
            return front || !upright(t) ? gold(t, 0.62f) : ramp(PLATE, 0.45f);
        }
        if (middle && y > -7.0f && y < -5.0f && across < 2.6f) {
            return across < 0.0f ? gold(t, 0.6f) : 0;
        }
        if (!front) {
            return ramp(LEATHER, 0.56f + ((int) (t.x + 40.0f) % 2 == 0 ? 0.08f : -0.04f) + 0.08f * (t.noise(17) - 0.5f));
        }
        if (middle && y > -8.0f && y < -4.0f && across < 3.6f) {
            return gold(t, y < -7.0f ? 0.72f : 0.52f);
        }
        int crest = middle ? crest(t.x - 5.5f, y + 3.0f) : 0;
        if (crest != 0) {
            return gold(t, 0.55f);
        }
        float light = 0.95f - 0.035f * across - 0.008f * y;
        return ramp(PLATE, light - ((int) (across + 0.5f) % 3 == 2 ? 0.05f : 0.0f) + 0.03f * (t.noise(18) - 0.5f));
    }

    // ---- Light, mud and seams -------------------------------------------------------------------------

    private static int glow(SkinPainter.Texel t) {
        String leaf = leaf(t);
        if (leaf.equals("flame")) {
            return skin(t);
        }
        if (leaf.equals("emblem") && t.side == 4) {
            return t.j == 1 ? 0xFFFFE9A0 : 0xFF6A4A1C;
        }
        return 0;
    }

    private static int mud(SkinPainter.Texel t) {
        String leaf = leaf(t);
        if (t.part.contains("/hand_r") || t.part.contains("/shield") && t.side == 4 && t.y < 14.0f || leaf.startsWith("face_") || leaf.startsWith("hair_")) {
            return 0;
        }
        float ragged = 3.2f * (t.noise(30) - 0.5f) + 2.2f * (float) Math.sin(t.x * 0.9f + t.z * 0.6f) + 1.2f * (float) Math.sin(t.x * 2.1f - t.z);
        float depth = (t.y + ragged - 12.0f) / 9.0f;
        float a = Math.max(0.0f, Math.min(1.0f, depth));
        if (a < 0.15f && t.noise(31) > 0.93f) {
            a = 0.55f; // splashes higher up
        }
        if (a <= 0.05f) {
            return 0;
        }
        float n = t.noise(32);
        if (t.part.contains("/shield") && shieldBoard(t, leaf.equals("board")) == 0) {
            return 0;
        }
        if (skin(t) == 0) {
            return 0; // nothing there for it to stick to
        }
        int color = PreviewStage.mix(0xFF3B2F26, n > 0.5f ? 0xFF6E6257 : 0xFF54463A, n);
        return Math.round(a * 235.0f) << 24 | color & 0xFFFFFF;
    }

    /** Where cells of broken porcelain would meet; the farther from the heart, the later they are seen. */
    private static int seams(SkinPainter.Texel t) {
        String leaf = leaf(t);
        if (leaf.startsWith("face_") || leaf.startsWith("hair_") || leaf.equals("flame") || above(t).startsWith("cloak_") || t.part.contains("/crest/") || leaf.equals("fan") || leaf.equals("brush") || above(t).equals("weapon")) {
            return 0;
        }
        float from = (float) Math.sqrt(sq(Math.abs(t.x) - 2.0f) + sq(t.y - 2.0f) + sq(t.z + 2.0f) * 0.5f);
        int alpha = from < 6.0f ? 0xFF : from < 10.5f ? 0xAA : 0x55;
        boolean cloth = bearer == LegionClass.BELL_ARCHER || leaf.equals("coat") || leaf.equals("cloth") || leaf.equals("skirt") || leaf.equals("side");
        float first = 99.0f;
        float second = 99.0f;
        float[] near = new float[3];
        float[] next = new float[3];
        float cell = 8.0f;
        int cx = (int) Math.floor(t.x / cell);
        int cy = (int) Math.floor(t.y / cell);
        int cz = (int) Math.floor(t.z / cell);
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                for (int c = -1; c <= 1; c++) {
                    float px = (cx + a + hash(cx + a, cy + b, cz + c, 1)) * cell;
                    float py = (cy + b + hash(cx + a, cy + b, cz + c, 2)) * cell;
                    float pz = (cz + c + hash(cx + a, cy + b, cz + c, 3)) * cell;
                    float d = (float) Math.sqrt(sq(px - t.x) + sq(py - t.y) + sq(pz - t.z));
                    if (d < first) {
                        second = first;
                        first = d;
                        System.arraycopy(near, 0, next, 0, 3);
                        System.arraycopy(new float[]{px, py, pz}, 0, near, 0, 3);
                    } else if (d < second) {
                        second = d;
                        System.arraycopy(new float[]{px, py, pz}, 0, next, 0, 3);
                    }
                }
            }
        }
        // How fast that changes along this side of the box: where a break lies almost in the side itself, the whole of it
        // would be gold, and a seam should be one texel wide
        float[] at = {t.x, t.y, t.z};
        float slope = 0.0f;
        for (int axis = 0; axis < 3; axis++) {
            slope += axis == t.side / 2 ? 0.0f : sq((at[axis] - next[axis]) / second - (at[axis] - near[axis]) / first);
        }
        slope = (float) Math.sqrt(slope);
        float width = (second - first) / Math.max(slope, 1e-3f);
        if (slope < 0.70f || width > (cloth ? 0.30f : 0.36f) || leaf.equals("plate") && above(t).equals("visor") && t.side == 4 && t.j < 2) {
            return 0;
        }
        return ramp(GOLD, 0.70f + 0.10f * (float) Math.sin(t.x * 0.8f + t.y * 0.6f + t.z * 0.7f)) & 0xFFFFFF | alpha << 24;
    }

    private static float hash(int x, int y, int z, int salt) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177 + salt * 1103515245;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0f;
    }
}
