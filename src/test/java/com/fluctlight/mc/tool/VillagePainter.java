package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.BannerStandModel;
import com.fluctlight.mc.client.legion.GreatBannerModel;
import com.fluctlight.mc.core.legion.NationId;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Map;

/**
 * Paints what villages have to do with nations: the mast, the banners that nobody has taken down and somebody has torn,
 * the ribbons on their coats, and the two things they hand to those who pass through.
 */
public final class VillagePainter {
    private static final int[] WOOD = {0x2A1D14, 0x4A3423, 0x6B4D33, 0x8A6847, 0xA98560, 0xC4A47E};
    private static final int[] IRON = {0x17181E, 0x25262E, 0x3C3E49, 0x585B69, 0x7D8190, 0xA9ADBA};
    private static final int[] ROPE = {0x5A4630, 0x7E6646, 0xA38A62, 0xC4AC82};
    private static final int[] PAPER = {0x8A6F48, 0xB99A69, 0xD9C08E, 0xEBD9AE, 0xF8EDCE};

    private VillagePainter() {
    }

    public static void main(String[] args) throws IOException {
        SkinPainter.save(SkinPainter.paint(BannerStandModel.createBodyLayer().bakeRoot(), 64, 64, VillagePainter::mast), "entity/legion/banner_stand.png");
        ModelPart cloth = GreatBannerModel.createBodyLayer().bakeRoot();
        for (NationId nation : new NationId[]{NationId.CANDELIS, NationId.ORDVARG}) {
            SkinPainter.save(SkinPainter.paint(cloth, 128, 128, t -> torn(nation, t)), "entity/legion/" + nation.key() + "_great_banner_torn.png");
            SkinPainter.save(SkinPainter.paint(villager(), 64, 64, t -> ribbon(nation, t)), "entity/villager/livery_" + nation.key() + ".png");
        }
        SkinPainter.save(icon(WRIT, Map.of('o', PAPER[0], 'b', PAPER[1], 'c', PAPER[2], 'd', PAPER[3], 'e', PAPER[4],
                'i', 0x5B4A3A, 'r', 0x7E1C1E, 'R', 0xB8322E, 'L', 0xE66A56)), "item/relief_writ.png");
        SkinPainter.save(icon(FOLDED, Map.of('o', 0x4A557C, 'b', 0xA6B3D2, 'c', 0xCBD4E6, 'd', 0xEAECEE, 'e', 0xFFFFFC,
                'g', 0xB07A2A, 'G', 0xF0CB72, 't', 0x1E2B52, 'T', 0x425A92)), "item/folded_banner.png");
        SkinPainter.save(icon(FOLDED, Map.of('o', 0x0E0C11, 'b', 0x1F1C24, 'c', 0x2E2A35, 'd', 0x423D4A, 'e', 0x5C5666,
                'g', 0x781A20, 'G', 0xCF5B4A, 't', 0x5A2520, 'T', 0xC87350)), "item/folded_banner_ordvarg.png");
    }

    static ModelPart villager() {
        return LayerDefinition.create(VillagerModel.createBodyModel(), 64, 64).bakeRoot();
    }

    /** One of these colors: 0 the first, 1 the last. */
    private static int ramp(int[] colors, float at) {
        return 0xFF000000 | colors[Math.max(0, Math.min(colors.length - 1, (int) (at * colors.length)))];
    }

    private static String leaf(SkinPainter.Texel t) {
        return t.part.substring(t.part.lastIndexOf('/') + 1);
    }

    // ---- The mast -------------------------------------------------------------------------------------

    private static int mast(SkinPainter.Texel t) {
        String part = leaf(t);
        // The left edge is in the light, the right one is not; the top always is
        float light = t.side == 2 ? 0.85f : t.side == 3 ? 0.15f : 0.62f - 0.22f * t.i / Math.max(1, t.columns - 1) + 0.10f * (t.noise(5) - 0.5f);
        if (part.startsWith("pole_")) {
            // Long grain, a knot here and there, and darker where the weather gets in
            float grain = noise(t.i + t.side * 5, (t.j + 3 * t.i) / 7, 7);
            boolean knot = noise(t.i + t.side * 3, t.j / 2, 9) > 0.965f;
            return knot ? ramp(WOOD, 0.1f) : ramp(WOOD, light + 0.24f * (grain - 0.5f) - (-t.y < 12.0f ? 0.12f : 0.0f));
        }
        if (part.startsWith("band_") || part.equals("shoe") || part.equals("plate") || part.equals("pulley") || part.equals("cleat")) {
            boolean rivet = part.equals("shoe") && t.side != 2 && t.side != 3 && (t.j == 1 || t.j == t.rows - 2) && t.i == 1
                    || part.equals("plate") && t.side == 2 && (t.i == 1 || t.i == t.columns - 2) && (t.j == 1 || t.j == t.rows - 2);
            return ramp(IRON, rivet ? 0.95f : light - 0.08f + (t.j == 0 && t.side != 3 ? 0.18f : 0.0f));
        }
        if (part.equals("knob")) {
            return ramp(IRON, light + (t.isEdge() ? -0.05f : 0.2f));
        }
        if (part.equals("rope")) {
            return ramp(ROPE, (t.i + t.j) % 3 == 0 ? 0.2f : 0.65f);
        }
        // White wool: the village dyes it
        if (t.side != 4 && t.side != 5) {
            return 0xFFD8D8D8;
        }
        int weave = 226 + (int) (22.0f * t.noise(2)) - (t.j == 0 || t.j == t.rows - 1 ? 34 : 0);
        return 0xFF000000 | weave << 16 | weave << 8 | weave;
    }

    // ---- What is left of a banner ---------------------------------------------------------------------

    /** Three long cuts, and one corner gone: x, y from the bar, and where it ends, in pixels. */
    private static final float[][] CUTS = {{-6.5f, 9.0f, -2.0f, 30.0f, 1.3f}, {2.5f, 4.0f, 7.5f, 19.0f, 0.9f}, {0.5f, 17.0f, 3.5f, 30.0f, 1.5f}};

    private static int torn(NationId nation, SkinPainter.Texel t) {
        int whole = BannerPainter.texel(nation, t);
        if (!t.part.startsWith("cloth_") || whole == 0) {
            return whole;
        }
        float x = t.x;
        float y = t.y + GreatBannerModel.BAR;
        float rag = 1.4f * noise(Math.round(x * 2.0f), 0, 21) + 0.8f * noise(Math.round(x * 2.0f), Math.round(y * 2.0f), 22);
        float gone = Math.min(26.0f - 1.6f * Math.max(0.0f, x - 1.0f) - rag - y, 100.0f);
        for (float[] cut : CUTS) {
            float along = (y - cut[1]) / (cut[3] - cut[1]);
            if (along > 0.0f && along < 1.0f) {
                float middle = cut[0] + (cut[2] - cut[0]) * along;
                gone = Math.min(gone, Math.abs(x - middle) - cut[4] * (float) Math.sqrt(along) - 0.35f * rag + 0.5f);
            }
        }
        if (gone < 0.0f) {
            return 0;
        }
        // Dirt, and the edges are frayed and dark
        return SkinPainter.shade(whole, gone < 0.7f ? 0.52f : 0.80f - 0.10f * noise(Math.round(x), Math.round(y), 23));
    }

    // ---- The ribbon -----------------------------------------------------------------------------------

    /** From the right shoulder to the left hip, and a knot there with two loose ends. */
    private static int ribbon(NationId nation, SkinPainter.Texel t) {
        if (!leaf(t).equals("jacket")) {
            return 0;
        }
        boolean black = nation == NationId.ORDVARG;
        int[] main = black ? new int[]{0x16141A, 0x221F27, 0x312C38} : new int[]{0xC9CFDD, 0xE6E8EC, 0xF8F6F0};
        int[] trim = black ? new int[]{0x781A20, 0xA5312E} : new int[]{0xB07A2A, 0xE0B250};
        float at;
        if (t.side == 4 || t.side == 5) {
            at = t.x - (-3.3f + 0.53f * t.y);
            if (t.y > 14.6f) {
                return 0;
            }
        } else if (t.side == 2) {
            at = t.x + 3.4f;
        } else if (t.side == 1) {
            // Over the hip, with the knot and its ends below
            if (t.y > 14.4f && t.y < 20.0f) {
                float end = Math.abs(t.z) - 0.9f;
                return Math.abs(end) < 0.62f && t.y < 18.6f + (t.z < 0.0f ? 1.2f : 0.0f) ? color(t.z < 0.0f ? main : trim, t) : 0;
            }
            at = (t.y - 13.0f) * 0.95f;
            if (Math.abs(t.z) < 1.2f && Math.abs(at) < 1.9f) {
                return color(trim, t);
            }
        } else {
            return 0;
        }
        if (Math.abs(at) > 1.7f) {
            return 0;
        }
        return at > 0.62f ? color(trim, t) : color(main, t);
    }

    private static int color(int[] shades, SkinPainter.Texel t) {
        return 0xFF000000 | shades[Math.min(shades.length - 1, (int) (t.noise(31) * shades.length))];
    }

    private static float noise(int x, int y, int salt) {
        int h = x * 374761393 + y * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65535.0f;
    }

    // ---- In the hand ----------------------------------------------------------------------------------

    private static final String[] WRIT = {
            "................",
            "...oooooooooo...",
            "..oeeeeeeeeeco..",
            "..obddddddddbo..",
            "...oeeeeeeeco...",
            "...oeiiieiico...",
            "...oedddddddo...",
            "...oeiieiiico...",
            "...oedddddddo...",
            "...oeiiiieeco...",
            "...oedddddddo...",
            "...oeddddrrro...",
            "..oeeeeerLRRro..",
            "..obccccrRRRro..",
            "...ooooooRrr....",
            ".........r.r....",
    };

    private static final String[] FOLDED = {
            "................",
            "................",
            "................",
            "......tT........",
            "...oooTtoooooo..",
            "..oeeetTeeeeeco.",
            "..oedddTtddddco.",
            ".oGgGgtTGgGgGgo.",
            ".oeeeeeTteeeeco.",
            ".oedddtTdddddco.",
            ".oGgGgGTtGgGgGo.",
            ".oedddtTdddddbo.",
            ".obccccTtccccbo.",
            "..oooootTooooo..",
            "......T..t......",
            "................",
    };

    private static BufferedImage icon(String[] rows, Map<Character, Integer> colors) {
        BufferedImage out = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                Integer c = colors.get(rows[y].charAt(x));
                out.setRGB(x, y, c == null ? 0 : 0xFF000000 | c);
            }
        }
        return out;
    }
}
