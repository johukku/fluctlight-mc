package com.fluctlight.mc.tool;

import com.fluctlight.mc.client.legion.WarhorseModel;
import com.fluctlight.mc.tool.SkinPainter.Texel;
import net.minecraft.client.model.geom.ModelPart;

import java.io.IOException;

import static com.fluctlight.mc.tool.SkinPainter.argb;
import static com.fluctlight.mc.tool.SkinPainter.shade;

/** Paints the white warhorse and what it wears: coat, plates, cloth, the light of its lamp and the mud of a long day. */
public final class SteedPainter {
    private static final int LEFT = 1;
    private static final int UP = 2;
    private static final int DOWN = 3;
    private static final int FRONT = 4;
    private static final int BACK = 5;

    private static final int GOLD = argb(255, 244, 198, 92);
    private static final int GOLD_LIGHT = argb(255, 255, 234, 158);
    private static final int GOLD_BRIGHT = argb(255, 252, 206, 98);
    private static final int GOLD_DARK = argb(255, 206, 152, 62);
    /** White in the shade: where the sky still reaches it, halfway, and in the folds. */
    private static final int LIT = argb(255, 239, 246, 255);
    private static final int HALF = argb(255, 222, 232, 252);
    private static final int SHADOW = argb(255, 178, 196, 234);
    private static final int LINING = argb(255, 238, 214, 150);

    private SteedPainter() {
    }

    public static void main(String[] args) throws IOException {
        ModelPart horse = WarhorseModel.createBodyLayer().bakeRoot();
        ModelPart armor = WarhorseModel.createArmorLayer().bakeRoot();
        String at = "entity/legion/white_warhorse";
        SkinPainter.save(SkinPainter.paint(horse, 128, 128, t -> inShade(t, coat(t))), at + ".png");
        SkinPainter.save(SkinPainter.paint(horse, 128, 128, t -> mud(t, coat(t))), at + "_mud.png");
        SkinPainter.save(SkinPainter.paint(armor, 128, 128, t -> inShade(t, dress(t))), at + "_barding.png");
        SkinPainter.save(SkinPainter.paint(armor, 128, 128, t -> mud(t, dress(t))), at + "_barding_mud.png");
        SkinPainter.save(SkinPainter.paint(armor, 128, 128, SteedPainter::glow), at + "_barding_glow.png");
    }

    private static String leaf(Texel t) {
        String name = t.part.substring(t.part.lastIndexOf('/') + 1);
        return name.endsWith("_l") || name.endsWith("_r") ? name.substring(0, name.length() - 2) : name;
    }

    // ------------------------------------------------------------------ the sides

    /**
     * The game lights the left and right of everything least, and an even white turns to an even grey there. So the
     * whites of the sides are drawn once more between a clear white and the blue of the sky, with the shape in it:
     * bright where an edge meets the light, deep where one form lies behind another. Gold, skin and eyes stay warm.
     */
    private static int inShade(Texel t, int color) {
        int red = color >> 16 & 255;
        int blue = color & 255;
        if (t.side > LEFT || color >>> 24 == 0 || Math.min(red, blue) < 0xA8 || red - (color >> 8 & 255) > 0x08) {
            return color;
        }
        String part = leaf(t);
        float light = clamp(((color >> 8 & 255) - 208) / 44.0f);
        if (part.startsWith("cloth") || part.startsWith("hem")) {
            light = light * 1.7f - 0.30f; // broad bright folds with narrow valleys
        }
        light += form(t, part);
        return light < 0.5f ? blend(SHADOW, HALF, light * 2.0f) : blend(HALF, LIT, light * 2.0f - 1.0f);
    }

    /** What the shape adds to the light of a side, from about -0.5 to 0.3. */
    private static float form(Texel t, String part) {
        // 0 at the edge that looks ahead, 1 at the one behind
        float back = (t.i + 0.5f) / t.columns;
        back = t.side == LEFT ? 1.0f - back : back;
        float down = (t.j + 0.5f) / t.rows;
        boolean top = t.j == 0;
        if (part.startsWith("cloth")) {
            return top ? -0.45f : 0.0f; // the plates throw their shadow on it
        }
        if (part.startsWith("hem") || part.startsWith("feather")) {
            return 0.05f;
        }
        if (part.startsWith("fall")) {
            return t.j % 3 == 1 ? -0.40f : 0.10f;
        }
        if (part.startsWith("mane") || part.startsWith("tail") || part.equals("dock")) {
            return 0.15f - 0.30f * down - (Math.floorMod(part.startsWith("mane") ? t.j : t.i, 3) == 1 ? 0.22f : 0.0f);
        }
        if (part.startsWith("neck") || part.equals("skull") || part.equals("cheek") || part.equals("nose")) {
            // The groove between the muscle of the neck and the throat
            return 0.10f - 0.40f * bump(back, 0.26f, 0.12f) - 0.15f * down;
        }
        if (part.startsWith("crinet")) {
            // Round like the neck beneath: light along the crest, fading toward the throat and under the next lame
            return (top ? -0.10f : 0.22f) - 0.75f * clamp(0.75f - back) - (t.j == t.rows - 2 ? 0.12f : 0.0f);
        }
        return switch (part) {
            // One long muscle in front, another behind it, and the hollow between them
            case "forearm", "gaskin_flesh", "thigh_flesh", "knee", "hock" ->
                    0.15f - 0.45f * bump(back, 0.62f, 0.14f) - 0.25f * clamp(back - 0.75f) - (t.box == 0 ? 0.20f * down : 0.0f);
            case "shoulder", "haunch", "barrel", "chest", "croup", "buttocks" -> top ? 0.20f : 0.05f - 0.35f * down;
            default -> top ? 0.70f : 0.05f - 0.30f * clamp(down - 0.45f);
        };
    }

    private static float bump(float at, float middle, float width) {
        float d = (at - middle) / width;
        return (float) Math.exp(-d * d);
    }

    // ------------------------------------------------------------------ the horse

    private static int coat(Texel t) {
        String part = leaf(t);
        if (part.startsWith("mane") || part.startsWith("fall") || part.startsWith("tail") || part.equals("dock") || part.equals("forelock")) {
            return hair(t, part);
        }
        if (part.startsWith("feather")) {
            return feather(t);
        }
        if (part.startsWith("horn")) {
            return hornOfHoof(t);
        }
        if (part.equals("eye")) {
            return eye(t);
        }
        // Skin shows dark through the thin hair of face and joints, as in every white horse
        float grey = 0.0f;
        switch (part) {
            case "croup", "rump", "haunch", "buttocks", "thigh_flesh", "shoulder", "barrel" -> grey = 0.10f * dapple(t);
            case "neck_low" -> grey = 0.05f * dapple(t);
            case "knee", "hock" -> grey = 0.05f + 0.16f * clamp((t.y - 17.0f) / 6.0f);
            case "pastern" -> grey = 0.24f;
            case "forearm", "gaskin_flesh" -> grey = 0.07f * clamp((t.y - 11.0f) / 6.0f);
            default -> {
            }
        }
        if (t.side == DOWN) {
            grey += 0.10f;
        }
        int color = argb(255, 246, 246, 247);
        if (part.equals("muzzle") || part.equals("jawbone") && t.z < -20.5f) {
            float pink = part.equals("muzzle") ? 0.75f : 0.55f;
            color = blend(color, argb(255, 196, 168, 170), pink);
            if (part.equals("muzzle") && t.side <= LEFT && t.i == (t.side == LEFT ? 0 : t.columns - 1) + (t.side == LEFT ? 1 : -1) && t.j == 1) {
                return argb(255, 62, 48, 54); // nostril
            }
            if (part.equals("muzzle") && t.side == FRONT) {
                color = blend(color, argb(255, 150, 122, 128), t.j == t.rows - 1 ? 0.6f : 0.15f);
            }
        } else if (part.equals("nose")) {
            grey += 0.10f * clamp((-t.z - 20.0f) / 4.0f);
        } else if (part.equals("cheek") && t.isEdge()) {
            grey += 0.06f;
        } else if (part.equals("skull") && t.side <= LEFT && t.j >= 1 && t.j <= 3) {
            grey += 0.10f;
        } else if (part.equals("ear_shell") && t.side == FRONT && !(t.j == t.rows - 1)) {
            return argb(255, 214, 196, 196);
        }
        if (part.equals("breast") && t.side == FRONT && (t.i == t.columns / 2 || t.i == t.columns / 2 - 1)) {
            grey += 0.10f; // the groove between the breast muscles
        }
        return blend(color, argb(255, 128, 134, 150), grey);
    }

    /** Light rings on a darker ground, larger toward the croup. */
    private static float dapple(Texel t) {
        float u = (t.side <= LEFT ? t.z : t.x) / 2.9f;
        float v = (t.side == UP ? t.z : t.y) / 2.7f;
        float row = (float) Math.floor(v);
        float shifted = u + (((int) row & 1) == 0 ? 0.0f : 0.5f);
        float du = shifted - (float) Math.floor(shifted) - 0.5f;
        float dv = v - row - 0.5f;
        return clamp((du * du + dv * dv) * 4.0f - 0.25f);
    }

    private static int hair(Texel t, String part) {
        boolean fall = part.startsWith("fall");
        boolean sheet = part.startsWith("mane") && t.box == 1;
        // Strands run down the tail, out of the crest, and from there down the side of the neck
        boolean lying = fall || part.startsWith("mane") && t.side != FRONT && t.side != BACK;
        int strand = lying ? t.j : t.i;
        int along = lying ? t.i : t.j;
        int seed = Math.floorMod(strand * 7 + part.hashCode(), 8);
        float tone = 0.94f + 0.08f * (Math.floorMod(seed * 5, 8) / 7.0f) + 0.03f * (float) Math.sin(along * 0.9f + strand);
        if (fall || sheet) {
            // Both sides of a sheet have the same outline; its tips are in front, or away from the crest
            int fromRoot = (t.side == LEFT) == fall ? along : t.columns - 1 - along;
            int cut = new int[]{0, 1, 0, 2, 1, 0, 3, 1}[seed];
            if (t.side > LEFT || fromRoot >= t.columns - (sheet ? Math.min(cut, 1) : cut)) {
                return 0;
            }
            tone -= 0.05f * fromRoot / t.columns;
        }
        if (part.equals("tail_end") && t.box == 1 && t.side != UP && t.side != DOWN && t.j == t.rows - 1 && (t.i & 1) == 0) {
            return 0;
        }
        return argb(255, 246 * tone, 249 * tone, 254 * tone);
    }

    private static int feather(Texel t) {
        if (t.side == DOWN || t.side != UP && t.j == t.rows - 1 && (t.i + t.side) % 2 == 0) {
            return 0;
        }
        float tone = 0.90f + 0.10f * ((t.i * 5 + t.side) % 3) / 2.0f - 0.03f * t.j;
        return argb(255, 246 * tone, 246 * tone, 249 * tone);
    }

    private static int hornOfHoof(Texel t) {
        float tone = 0.9f + 0.15f * t.noise(3);
        if (t.side == DOWN) {
            tone = 0.6f;
        } else if (t.box == 0) {
            tone *= 1.12f;
        } else if ((t.i & 1) == 0) {
            tone *= 0.92f;
        }
        return argb(255, 132 * tone, 130 * tone, 138 * tone);
    }

    private static int eye(Texel t) {
        if (t.side > LEFT) {
            return argb(255, 74, 66, 76);
        }
        if (t.j == 0) {
            // The light of the sky in a dark brown eye
            boolean front = t.side == LEFT ? t.i == t.columns - 1 : t.i == 0;
            return front ? argb(255, 120, 104, 110) : argb(255, 34, 24, 26);
        }
        return argb(255, 24, 16, 20);
    }

    // ------------------------------------------------------------------ what it wears

    private static int dress(Texel t) {
        String part = leaf(t);
        if (part.startsWith("cloth") || part.startsWith("hem")) {
            return cloth(t, part);
        }
        if (part.startsWith("leather") || part.equals("strap")) {
            return part.startsWith("leather") && t.i % 4 == 3 ? GOLD : argb(255, 196, 176, 144);
        }
        if (part.equals("iron")) {
            return stirrup(t);
        }
        if (part.startsWith("horn")) {
            return gold(t, (t.i + t.j) % 2 == 0);
        }
        if (part.equals("bit") || part.equals("saddle_knob")) {
            return gold(t, t.isEdge());
        }
        if (part.equals("noseband")) {
            boolean ring = t.side <= LEFT || t.side == UP || t.side == DOWN;
            return ring ? gold(t, false) : 0;
        }
        if (part.equals("lantern")) {
            return lantern(t);
        }
        if (part.startsWith("crinet")) {
            return neckPlate(t);
        }
        if (part.startsWith("saddle")) {
            return saddle(t, part);
        }
        return plate(t, part);
    }

    private static int gold(Texel t, boolean bright) {
        // Upright sides get half the light of the sky, and gold would turn to brown there
        int color = bright ? GOLD_LIGHT : t.side <= LEFT ? GOLD_BRIGHT : GOLD;
        if (t.side == DOWN) {
            color = GOLD_DARK;
        }
        // A gleam that runs along the rim
        return shade(color, 0.98f + 0.03f * (float) Math.sin((t.side <= LEFT ? t.z : t.x) * 0.9f + t.y * 0.5f));
    }

    /** Polished white steel with a broad soft light across it, a gold rim, and a rivet here and there. */
    private static int steel(float along, float down) {
        // A bright band a third of the way down, a cool reflection of the ground below it
        float band = (float) Math.exp(-Math.pow((down - 0.30f - 0.10f * along) / 0.16f, 2.0));
        float ground = (float) Math.exp(-Math.pow((down - 0.80f) / 0.14f, 2.0));
        float tone = 0.93f + 0.09f * band - 0.10f * clamp(down - 0.45f) + 0.03f * ground;
        return argb(255, 247 * tone, 250 * tone, 255 * Math.min(1.0f, tone + 0.02f));
    }

    private static int plate(Texel t, String part) {
        boolean thin = t.rows == 1 || t.columns == 1;
        if (thin) {
            // Only rims that hang down or look forward are gilded, so that the white stays the master
            boolean gilded = t.side == DOWN || t.rows > 1 && t.j == t.rows - 1;
            return gilded ? gold(t, true) : argb(255, 244, 247, 252);
        }
        boolean across = part.endsWith("slope") || part.equals("crupper_spine") || part.equals("chanfron_brow") || part.equals("chanfron_nose");
        boolean outside = across ? t.side == UP : part.equals("crupper_back") ? t.side == BACK
                : part.startsWith("peytral_front") || part.startsWith("peytral_boss") || part.startsWith("peytral_wing") ? t.side == FRONT
                : t.side == LEFT || t.side == 0;
        if (!outside) {
            return argb(255, 176, 180, 190);
        }
        if (part.equals("chanfron_cheek") && t.j >= 1 && t.j <= 2) {
            // Looks out through a hole in the plate
            int fromFront = t.side == LEFT ? t.columns - 1 - t.i : t.i;
            if (fromFront >= 1 && fromFront <= 2) {
                return 0;
            }
        }
        // In the drawing down is away from the spine
        float along = (t.i + 0.5f) / t.columns;
        float down = (t.j + 0.5f) / t.rows;
        if (part.endsWith("slope")) {
            down = (Math.abs(t.x) - 2.0f) / 3.6f;
            along = (t.j + 0.5f) / t.rows;
            int outward = t.x > 0.0f ? t.i : t.columns - 1 - t.i;
            if (outward == t.columns - 1) {
                return gold(t, true);
            }
            return shade(steel(along, down), t.j == 0 || t.j == t.rows - 1 ? 0.90f : 1.0f);
        }
        int color = steel(along, down);
        if (part.equals("chanfron_nose") || part.equals("chanfron_brow")) {
            float middle = Math.abs(t.x);
            return middle < 0.6f ? gold(t, true) : shade(color, middle < 1.4f ? 1.0f : 0.94f);
        }
        if (part.equals("crupper_spine")) {
            return t.i == t.columns / 2 ? gold(t, true) : color;
        }
        if (part.equals("peytral_boss")) {
            // A shield with a point
            boolean rim = t.i == 0 || t.i == t.columns - 1 || t.j == t.rows - 1 && t.box == 1;
            return rim ? gold(t, true) : color;
        }
        if (t.j == t.rows - 1) {
            return gold(t, false);
        }
        if (t.j == t.rows - 2 && (t.i == 0 || t.i == t.columns - 1)) {
            return gold(t, false);
        }
        if (t.j == t.rows - 3 && t.i > 0 && t.i < t.columns - 1 && t.i % 3 == 1) {
            return GOLD_BRIGHT; // rivets
        }
        // A dark seam where the next plate lies on top, a light one where this edge stands free
        return shade(color, t.j == 0 ? 0.88f : t.i == 0 || t.i == t.columns - 1 ? 0.93f : 1.0f);
    }

    private static int neckPlate(Texel t) {
        if (t.side >= FRONT && t.side == BACK || t.side == UP || t.side == DOWN) {
            return 0;
        }
        if (t.j == t.rows - 1) {
            return gold(t, false);
        }
        return steel((t.i + 0.5f) / t.columns, (t.j + 0.5f) / t.rows);
    }

    private static int saddle(Texel t, String part) {
        if (part.equals("saddle_seat") && t.side == UP) {
            return shade(argb(255, 236, 226, 208), t.isEdge() ? 0.95f : 1.0f);
        }
        boolean high = part.equals("saddle_pommel") || part.equals("saddle_cantle") || part.equals("saddle_wing");
        boolean trim = high ? t.side == UP || t.j == 0 && t.side >= FRONT
                : part.equals("saddle_skirt") && (t.side == DOWN || t.j == t.rows - 1);
        if (trim) {
            return gold(t, true);
        }
        float seam = t.isEdge() && t.rows > 1 && t.columns > 1 ? 0.90f : 1.0f;
        return shade(argb(255, 250, 247, 240), seam * 0.98f);
    }

    private static int stirrup(Texel t) {
        boolean hole = (t.side == FRONT || t.side == BACK) && !t.isEdge();
        return hole ? 0 : gold(t, t.side == UP);
    }

    private static int lantern(Texel t) {
        if (t.side == FRONT && !t.isEdge()) {
            return argb(255, 255, 244, 200);
        }
        return gold(t, t.j == 0);
    }

    private static int cloth(Texel t, String part) {
        boolean hem = part.startsWith("hem");
        boolean front = part.endsWith("bib");
        boolean rear = part.endsWith("train");
        boolean outside = front ? t.side == FRONT : rear ? t.side == BACK : t.x > 0.0f ? t.side == LEFT : t.side == 0;
        float along = front || rear ? Math.abs(t.x) : t.z;
        float fold = (float) Math.sin(along * 1.75f + (hem ? 0.25f : 0.0f) + (front ? 0.6f : 0.0f));
        int tooth = Math.floorMod((int) Math.floor(along), 4);
        if (hem && t.j == t.rows - 1 && tooth == 0) {
            return 0;
        }
        if (!outside) {
            return shade(LINING, 0.92f + 0.07f * -fold);
        }
        if ((part.equals("cloth_f") || part.equals("cloth_h")) && t.j >= 1) {
            int lamp = lampSign(t.side == LEFT ? t.i - t.columns / 2 : t.columns - 1 - t.i - t.columns / 2, t.j - 1);
            if (lamp != 0) {
                return lamp;
            }
        }
        float tone = 0.965f + 0.05f * fold - (hem ? 0.015f : 0.0f);
        if (hem) {
            if (t.j == t.rows - 1 || t.j == t.rows - 2 && tooth == 0) {
                return shade(t.side <= LEFT ? GOLD_BRIGHT : GOLD, tone + 0.05f);
            }
        }
        return argb(255, 253 * tone, 252 * tone, 248 * tone);
    }

    /** A small flame in its lamp, the sign of the white lamps, three wide and four high. */
    private static int lampSign(int x, int y) {
        if (Math.abs(x) > 1 || y > 3) {
            return 0;
        }
        if (x == 0) {
            return y == 0 ? GOLD_BRIGHT : y == 3 ? GOLD_DARK : argb(255, 255, 246, 214);
        }
        return y == 1 || y == 2 ? GOLD_BRIGHT : 0;
    }

    // ------------------------------------------------------------------ light and mud

    private static int glow(Texel t) {
        if (leaf(t).equals("lantern") && t.side == FRONT && !t.isEdge()) {
            return argb(255, 255, 214, 130);
        }
        // The horn burns down like a candle, to be known by night from any side
        if (leaf(t).equals("horn_tip")) {
            return argb(255, 255, 222, 150);
        }
        return 0;
    }

    /** Thrown up by the hooves: thick at the fetlocks, in splashes as high as the belly. */
    private static int mud(Texel t, int below) {
        if ((below >>> 24) < 128) {
            return 0;
        }
        float height = 24.0f - t.y;
        float splash = t.noise(11) * 0.3f + 0.7f * coarse(t);
        float much = 1.10f - height / 9.5f + (splash - 0.5f) * 0.7f;
        if (much <= 0.12f) {
            return 0;
        }
        int alpha = Math.round(235 * clamp(much));
        float tone = 0.92f + 0.16f * t.noise(12);
        // Ash on top of earth: greyer the higher it flew
        int earth = blend(argb(255, 86, 68, 52), argb(255, 122, 110, 98), clamp(height / 11.0f));
        return shade(earth, tone) & 0xFFFFFF | alpha << 24;
    }

    private static float coarse(Texel t) {
        int h = (int) Math.floor((t.x + t.z) / 1.8f) * 73856093 ^ (int) Math.floor(t.y / 2.6f) * 19349663;
        h = (h ^ h >>> 13) * 1274126177;
        return (h >>> 8 & 255) / 255.0f;
    }

    private static int blend(int a, int b, float t) {
        return PreviewStage.mix(a, b, clamp(t));
    }

    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
