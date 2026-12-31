package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.GreatBannerModel;
import com.fluctlight.mc.core.legion.NationId;

import java.io.IOException;

/**
 * Paints the two great banners. The white one: a lamp in the hub of a wheel, gold on white. The black one: a gate of
 * iron on black, with the rags of older banners sewn to its sides. The same cloth is used for the thing in the hand.
 */
public final class BannerPainter {
    private static final int SIZE = 128;
    private static final float TAU = (float) (Math.PI * 2.0);
    /** Where the middle of the sign is, from the upper edge of the cloth, in pixels. */
    private static final float SIGN = 13.5f;

    private BannerPainter() {
    }

    public static void main(String[] args) throws IOException {
        var root = GreatBannerModel.createBodyLayer().bakeRoot();
        String path = "entity/legion/";
        SkinPainter.save(SkinPainter.paint(root, SIZE, SIZE, t -> white(t)), path + "candelis_great_banner.png");
        SkinPainter.save(SkinPainter.paint(root, SIZE, SIZE, t -> glow(t)), path + "candelis_great_banner_glow.png");
        SkinPainter.save(SkinPainter.paint(root, SIZE, SIZE, t -> black(t)), path + "ordvarg_great_banner.png");
    }

    private static String leaf(SkinPainter.Texel t) {
        return t.part.substring(t.part.lastIndexOf('/') + 1);
    }

    /** A bar of any size: a band of light along its middle, the lid bright and the bottom dark. */
    private static float round(SkinPainter.Texel t, float light) {
        if (t.side == 2) {
            return light + 0.16f;
        }
        if (t.side == 3) {
            return light - 0.22f;
        }
        float u = (t.i + 0.5f) / t.columns;
        return light + 0.10f - 0.28f * (2.0f * u - 0.8f) * (2.0f * u - 0.8f) + 0.05f * (t.noise(3) - 0.5f);
    }

    // ---- The white one --------------------------------------------------------------------------------

    private static int white(SkinPainter.Texel t) {
        if (t.part.startsWith("cloth_")) {
            return whiteCloth(t.x, t.y + GreatBannerModel.BAR, t.side == 5);
        }
        return switch (leaf(t)) {
            case "pole" -> {
                float up = -t.y;
                if (up > 3.5f && up < 13.5f) {
                    yield KnightPainter.ramp(KnightPainter.NAVY, (t.j + t.i) % 3 == 0 ? 0.75f : 0.45f); // where the hands go
                }
                boolean ring = Math.abs(up - 14.0f) < 0.6f || Math.abs(up - 31.0f) < 1.1f || up > 48.0f && up < 49.1f;
                yield ring ? KnightPainter.ramp(KnightPainter.GOLD, round(t, 0.62f)) : KnightPainter.ramp(KnightPainter.PLATE, round(t, 0.76f) - (t.j % 9 == 4 ? 0.06f : 0.0f));
            }
            case "bar" -> t.isEdge() && (t.i == 0 || t.i == t.columns - 1) || Math.abs(Math.abs(t.x) - 7.0f) < 0.6f
                    ? KnightPainter.ramp(KnightPainter.GOLD, round(t, 0.62f)) : KnightPainter.ramp(KnightPainter.PLATE, 0.82f - (t.side == 3 ? 0.3f : 0.0f));
            case "shoe", "clamp", "knob_r", "knob_l", "base", "roof", "cap", "tip", "post_0", "post_1", "post_2", "post_3" ->
                    KnightPainter.ramp(KnightPainter.GOLD, round(t, 0.64f));
            case "cord_r", "cord_l" -> KnightPainter.ramp(KnightPainter.GOLD, t.i % 2 == 0 ? 0.70f : 0.46f);
            case "tassel_r", "tassel_l" -> t.j == 0 ? KnightPainter.ramp(KnightPainter.GOLD, 0.85f) : t.j == 1 ? KnightPainter.ramp(KnightPainter.NAVY, 0.5f)
                    : t.side == 3 ? KnightPainter.ramp(KnightPainter.GOLD, 0.3f) : KnightPainter.ramp(KnightPainter.GOLD, (t.i % 2 == 0 ? 0.72f : 0.52f) - 0.02f * t.j);
            case "flame" -> flame(t);
            default -> 0; // the rags of the other one
        };
    }

    private static int flame(SkinPainter.Texel t) {
        return KnightPainter.ramp(KnightPainter.FLAME, t.side == 2 ? 0.9f : 0.58f + 0.18f * t.j);
    }

    private static int glow(SkinPainter.Texel t) {
        if (leaf(t).equals("flame")) {
            return flame(t);
        }
        if (t.part.startsWith("cloth_") && lantern(t.x, t.y + GreatBannerModel.BAR - SIGN) == 2) {
            return 0xFF5A3E14; // the thread of the flame, just enough to be found at night
        }
        return 0;
    }

    /**
     * @param x    from the middle, in pixels
     * @param y    from the bar downward, in pixels
     * @param back whether it is looked at from behind
     */
    static int whiteCloth(float x, float y, boolean back) {
        float across = Math.abs(x);
        // Two tails: the hem rises toward the middle
        float hem = 23.6f + 5.9f * Math.min(1.0f, across / 5.6f) - 1.2f * Math.max(0.0f, across - 5.6f) / 5.4f;
        if (y > hem) {
            return 0;
        }
        float light = folds(x, y, 0.055f) - (back ? 0.05f : 0.0f);
        if (across > 10.0f || y > hem - 1.05f || y < 0.55f) {
            return KnightPainter.ramp(KnightPainter.GOLD, 0.60f + 0.9f * (light - 0.88f) + ((int) (y * 2.0f) % 2 == 0 ? 0.08f : -0.04f));
        }
        if (across > 8.9f && across < 9.4f || y > hem - 2.1f && y < hem - 1.6f || y > 1.5f && y < 2.0f && across < 9.4f) {
            return KnightPainter.ramp(KnightPainter.NAVY, 0.72f);
        }
        int sign = wheel(x, y - SIGN);
        int lamp = lantern(x, y - SIGN);
        if (lamp == 2) {
            return KnightPainter.ramp(KnightPainter.FLAME, 0.62f + 0.05f * (y - SIGN));
        }
        if (lamp == 3) {
            return KnightPainter.ramp(KnightPainter.NAVY, 0.62f);
        }
        if (sign == 1 || lamp == 1) {
            float lit = 0.52f + 0.9f * (light - 0.88f) - 0.018f * (x + y - SIGN);
            return KnightPainter.ramp(KnightPainter.GOLD, lit);
        }
        // Small flames in the corners where nothing else is
        if (y > 22.0f && Math.abs(across - 6.6f) < 0.9f - 0.45f * Math.abs(y - 24.6f) + 0.3f) {
            return KnightPainter.ramp(KnightPainter.GOLD, 0.56f);
        }
        return KnightPainter.ramp(KnightPainter.CLOTH, light);
    }

    private static float folds(float x, float y, float depth) {
        float wave = (float) Math.sin(x * 0.95f + 0.8f * Math.sin(y * 0.16f) + 0.5f);
        float second = (float) Math.sin(x * 2.1f - y * 0.10f + 1.9f);
        float fold = depth * wave + depth * 0.45f * second;
        // Under the bar the cloth is gathered, further down it opens
        return 0.90f + (fold < 0.0f ? 1.7f : 0.8f) * fold - 0.05f * Math.max(0.0f, 1.0f - y / 3.0f);
    }

    /** Eight spokes that end in the rim, with small knobs outside. */
    private static int wheel(float x, float y) {
        float r = (float) Math.hypot(x, y);
        if (r > 6.3f && r < 7.6f) {
            return 1;
        }
        float turn = (float) Math.atan2(y, x) / TAU * 8.0f;
        float off = Math.abs(turn - Math.round(turn)) / 8.0f * TAU * r;
        return r > 3.0f && r <= 6.4f && off < 0.42f || r >= 7.5f && r < 8.7f && off < 0.62f ? 1 : 0;
    }

    /** @return 1 for its metal, 2 for its light, 3 for the dark behind it, 0 beside it */
    private static int lantern(float x, float y) {
        float across = Math.abs(x);
        if (y < -4.6f || y > 4.2f) {
            return 0;
        }
        if (y < -3.4f) {
            return across < 0.55f ? 1 : 0;
        }
        if (y < -2.0f) {
            return across < 1.0f + (y + 3.4f) * 1.4f ? 1 : 0;
        }
        if (y > 3.0f) {
            return across < 2.6f ? 1 : 0;
        }
        if (across > 2.1f) {
            return across < 2.6f ? 1 : 0;
        }
        float half = y > 1.0f ? 1.5f - 0.5f * (y - 1.0f) * (y - 1.0f) * 0.4f : 1.5f * (float) Math.pow(Math.max(0.0f, (y + 2.0f) / 3.0f), 1.2);
        return across < half ? 2 : 3;
    }

    // ---- The black one --------------------------------------------------------------------------------

    private static int black(SkinPainter.Texel t) {
        if (t.part.startsWith("cloth_")) {
            return blackCloth(t.x, t.y + GreatBannerModel.BAR, t.side == 5);
        }
        return switch (leaf(t)) {
            case "pole" -> {
                float up = -t.y;
                if (up > 3.5f && up < 13.5f) {
                    yield LegionnairePainter.ramp(LegionnairePainter.RED, (t.j + t.i) % 3 == 0 ? 0.25f : 0.5f);
                }
                boolean ring = Math.abs(up - 14.0f) < 0.6f || t.j % 11 == 5;
                yield ring ? LegionnairePainter.ramp(LegionnairePainter.COPPER, round(t, 0.46f)) : LegionnairePainter.ramp(LegionnairePainter.QUILT, round(t, 0.40f));
            }
            case "bar" -> t.i % 6 == 2 ? LegionnairePainter.ramp(LegionnairePainter.COPPER, round(t, 0.5f)) : LegionnairePainter.ramp(LegionnairePainter.QUILT, 0.42f + (t.side == 2 ? 0.2f : 0.0f));
            case "shoe", "clamp", "knob_r", "knob_l", "sill" -> LegionnairePainter.ramp(LegionnairePainter.COPPER, round(t, 0.50f));
            case "post_r", "post_l" -> t.j == 0 || t.side == 2 ? LegionnairePainter.ramp(LegionnairePainter.COPPER, 0.62f) : LegionnairePainter.ramp(LegionnairePainter.GLASS, round(t, 0.45f));
            case "cord_r", "cord_l" -> LegionnairePainter.ramp(LegionnairePainter.STEEL, t.i % 2 == 0 ? 0.52f : 0.16f); // a chain
            case "spike" -> LegionnairePainter.ramp(LegionnairePainter.STEEL, t.j < 2 ? 0.8f : 0.45f);
            case "grate" -> grate(t);
            case "strip_r", "strip_l" -> strip(t);
            default -> 0;
        };
    }

    private static int grate(SkinPainter.Texel t) {
        if (t.side != 4 && t.side != 5) {
            return LegionnairePainter.ramp(LegionnairePainter.STEEL, 0.3f);
        }
        boolean bar = t.i % 3 == 0;
        boolean beam = t.j == 3 || t.j == 8;
        if (t.j < 2 && !bar) {
            return 0;
        }
        return beam ? LegionnairePainter.ramp(LegionnairePainter.COPPER, 0.62f) : bar ? LegionnairePainter.ramp(LegionnairePainter.STEEL, t.j == 0 ? 0.75f : 0.45f) : 0;
    }

    private static int strip(SkinPainter.Texel t) {
        boolean flat = t.side == 4 || t.side == 5;
        float y = t.j * 0.5f;
        float in = Math.abs(t.i - 2.5f + 0.9f * (float) Math.sin(y * 0.5f + t.x));
        float half = y < 12.0f ? 2.9f : 2.9f - (y - 12.0f) * 0.19f;
        if (flat && in > half || y > 21.0f + 3.0f * noise(t.i, 3, 5)) {
            return 0;
        }
        if (!flat && (y > 12.0f || t.side == 3)) {
            return 0;
        }
        return LegionnairePainter.ramp(LegionnairePainter.RED, 0.62f + 0.16f * (float) Math.sin(t.i * 1.2f + y * 0.35f) - 0.012f * y);
    }

    /** @see #whiteCloth */
    static int blackCloth(float x, float y, boolean back) {
        float across = Math.abs(x);
        int column = Math.round(x * 2.0f - 0.5f);
        // Torn in strands, each as wide as two or three threads
        float strand = noise(Math.floorDiv(column, 3), 1, 11);
        float hem = 24.0f + 5.6f * strand - 1.6f * noise(column, 2, 11) - (across > 9.6f ? 2.0f : 0.0f);
        boolean gap = Math.floorMod(column, 7) == Math.floorMod(Math.floorDiv(column, 7) * 5, 7) && y > 18.0f + 5.0f * noise(Math.floorDiv(column, 7), 3, 11);
        if (y > hem || gap) {
            return 0;
        }
        for (float[] hole : HOLES) {
            float d = (float) Math.hypot((x - hole[0]) * hole[3], y - hole[1]) + 0.5f * noise(column, Math.round(y * 2.0f), 12);
            if (d < hole[2]) {
                return 0;
            }
            if (d < hole[2] + 0.6f) {
                return LegionnairePainter.ramp(LegionnairePainter.QUILT, 0.62f); // a singed edge
            }
        }
        float light = folds(x, y, 0.09f) - 0.88f;
        if (y < 0.55f) {
            return LegionnairePainter.ramp(LegionnairePainter.COPPER, 0.5f + light);
        }
        // Crimson along both sides, sewn on by hand
        if (across > 8.4f) {
            boolean stitch = across < 8.9f && (int) (y * 2.0f) % 4 == 0;
            return stitch ? LegionnairePainter.ramp(LegionnairePainter.COPPER, 0.55f) : LegionnairePainter.ramp(LegionnairePainter.RED, 0.60f + 1.6f * light - 0.008f * y);
        }
        int gate = gate(x, y - SIGN);
        if (gate == 1) {
            return LegionnairePainter.ramp(LegionnairePainter.COPPER, 0.66f + 1.1f * light - 0.012f * (x + y - SIGN));
        }
        if (gate == 2) {
            return LegionnairePainter.ramp(LegionnairePainter.STEEL, 0.62f + 1.1f * light - 0.012f * (x + y - SIGN));
        }
        if (gate == 3) {
            return LegionnairePainter.ramp(LegionnairePainter.RED, 0.42f + 0.05f * (y - SIGN));
        }
        return LegionnairePainter.ramp(LegionnairePainter.QUILT, 0.26f + 1.7f * light - (back ? 0.05f : 0.0f));
    }

    /** Where arrows went through: place, size, and how narrow. */
    private static final float[][] HOLES = {{-6.4f, 21.6f, 0.9f, 1.4f}, {5.2f, 23.2f, 1.2f, 1.0f}, {7.2f, 5.0f, 0.8f, 1.6f}};

    /** An arch with towers, the grate half down in it, and behind it the glow of the furnace. 1 copper, 2 iron, 3 dark red. */
    private static int gate(float x, float y) {
        float across = Math.abs(x);
        float bottom = 7.6f;
        if (y > bottom || y < -9.2f) {
            return 0;
        }
        if (y > bottom - 1.0f) {
            return across < 7.6f ? 1 : 0;
        }
        // Two towers with teeth
        if (across > 5.2f) {
            float top = across > 6.0f && across < 6.7f ? -6.2f : -7.0f;
            return across < 7.5f && y > top ? y < -5.0f || y > -4.4f ? 1 : 0 : 0;
        }
        float arch = y < 0.0f ? (float) Math.hypot(x, y * 0.85f) : across;
        if (y < 0.0f && arch > 5.2f) {
            // The gable over the arch
            float gable = -8.8f + across * 0.55f;
            return y > gable && y < gable + 1.2f ? 1 : 0;
        }
        if (arch > 4.2f) {
            return 1;
        }
        float bar = Math.abs(across - Math.round(across / 1.6f) * 1.6f);
        boolean point = y > 4.0f && bar > 0.45f - (y - 4.0f) * 0.25f;
        if (y < 5.4f && bar < 0.45f && !point) {
            return 2;
        }
        if (Math.abs(y + 1.6f) < 0.4f || Math.abs(y - 1.8f) < 0.4f) {
            return 2;
        }
        return 3;
    }

    private static float noise(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0f;
    }

    /** For whoever begins with a whole banner. */
    static int texel(NationId nation, SkinPainter.Texel t) {
        return nation == NationId.ORDVARG ? black(t) : white(t);
    }

    /** For whoever weaves the cloth somewhere else. */
    static int cloth(NationId nation, float x, float y, boolean back) {
        return nation == NationId.ORDVARG ? blackCloth(x, y, back) : whiteCloth(x, y, back);
    }
}
