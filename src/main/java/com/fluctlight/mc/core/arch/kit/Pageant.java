package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Draft;
import com.fluctlight.mc.core.arch.Draft.Masonry;
import com.fluctlight.mc.core.arch.Solid;

/**
 * What a nation puts on its walls once the walls are good enough: banners as tall as a house, chains, spires that swing
 * out at the foot. The signs on the banners are those of the great banners the standard bearers carry: a broken ring of
 * light with a lamp in it, and a gate with two beams across its grate.
 */
public final class Pageant {
    private static final int LINK = 7;

    /** The ring of light, open at the upper right, and the lamp inside. # gold, o white. */
    private static final String[] RING = {
            "...##...",
            ".####...",
            "##......",
            "#..oo..#",
            "#.o##o.#",
            "#.o##o.#",
            "#..##..#",
            "##.oo.##",
            ".######.",
            "...##..."};
    /** Gable, arch, and the grate in front of the furnace, with two beams from tower to tower. # copper, o soot, + red. */
    private static final String[] GATE = {
            "oooooooo",
            "ooo##ooo",
            "oo#oo#oo",
            "o#oooo#o",
            "########",
            "#oo++oo#",
            "#oo++oo#",
            "########",
            "#oo++oo#",
            "#oo++oo#",
            "oooooooo"};
    private static final String[] MIDDLE_RING = {".###..", "#.....", "#.oo.#", "#.oo.#", "#....#", ".####.", "..##.."};
    private static final String[] MIDDLE_GATE = {"oo##oo", "o#oo#o", "######", "#o++o#", "######", "#o++o#", "oooooo"};
    private static final String[] SMALL_RING = {".#..", "#..#", "#oo#", ".##."};
    private static final String[] SMALL_GATE = {"o##o", "#oo#", "####", "o++o", "####", "o++o", "oooo"};

    private Pageant() {
    }

    /**
     * A banner in front of a wall that looks toward positive z, hung from a beam of stone with an arm at either end. It
     * is drawn last, so that it may hang in front of something carved.
     *
     * @param c      where its middle is: between the blocks c - 1 and c
     * @param top    height of the beam, which is one course thick
     * @param half   half of the width of the cloth
     * @param length from the beam to the tips
     * @param z      the one layer the cloth is in
     * @param wall   the first layer of the arms; they go from the wall to the cloth
     */
    static void banner(Draft d, int c, int top, int half, int length, int z, int wall) {
        boolean white = d.style() == ArchStyle.CANDELIS;
        int beam = d.cell(BlockRole.TRIM, BlockShape.FULL);
        d.fit(new Box(c - half - 2, top, z, c + half + 2, top + 1, z + 1), (x, y, zz) -> beam);
        for (int x : new int[]{c - half - 1, c + half}) {
            d.fit(new Box(x, top, Math.min(wall, z), x + 1, top + 1, z), (xx, y, zz) -> beam);
        }
        int hem = top - length;
        int cloth = d.cell(BlockRole.CLOTH, BlockShape.FULL);
        int mark = d.cell(BlockRole.CLOTH_MARK, BlockShape.FULL);
        int deep = d.cell(BlockRole.CLOTH_DEEP, BlockShape.FULL);
        d.fit(new Box(c - half, hem, z, c + half, top, z + 1), (x, y, zz) -> {
            int across = x >= c ? x - c : c - 1 - x;
            int up = y - hem;
            // White ends in two tails, black in three strands
            int cut = white ? Math.min(half, 6) - 1 - across : (int) (1.6 * Math.min(across, half - 1 - across));
            if (up < cut || up < 0) {
                return -1;
            }
            if (across == half - 1 || white && up < cut + 1) {
                return mark;
            }
            char sign = sign(white, x - c, top - 1 - y, half, length);
            if (sign != 0) {
                return sign == '#' ? mark : sign == 'o' ? deep : cloth;
            }
            return white && half > 7 && across == half - 2 ? deep : cloth;
        });
    }

    /** @param down courses below the beam */
    private static char sign(boolean white, int x, int down, int half, int length) {
        if (half >= 8) {
            double s = 11.0 / half;
            double px = (x + 0.5) * s;
            double py = (down - length * 0.42) * s;
            return white ? ring(px, py) : gate(px, py);
        }
        String[] rows = half >= 5 ? white ? RING : GATE : half == 4 ? white ? MIDDLE_RING : MIDDLE_GATE : white ? SMALL_RING : SMALL_GATE;
        int wide = rows[0].length() / 2;
        // Once or twice as tall as it is drawn would be a smear; a second sign further down is a long banner's due
        int first = half >= 5 ? 4 : 3;
        int pitch = Math.max(rows.length + 6, 18);
        int row = down - first;
        if (row < 0 || x < -wide || x >= wide) {
            return 0;
        }
        int at = row % pitch;
        if (at >= rows.length || row / pitch > 0 && row / pitch * pitch + rows.length + half + 4 > length) {
            return 0;
        }
        char c = rows[at].charAt(x + wide);
        return c == '.' ? 0 : c;
    }

    /** The wheel of light in the measure of the real cloth, eleven to either side. */
    private static char ring(double x, double y) {
        double r = Math.hypot(x, y);
        boolean broken = x > 2.2 && y < -2.2 && x + y > -2.4 && x + y < 2.4;
        if (r > 5.9 && r < 7.7) {
            return broken ? 0 : '#';
        }
        double turn = Math.atan2(y, x) / (2.0 * Math.PI) * 8.0;
        double off = Math.abs(turn - Math.round(turn)) / 8.0 * 2.0 * Math.PI * r;
        if (r >= 7.5 && r < 9.0 && off < 0.7) {
            return broken ? 0 : '#';
        }
        double across = Math.abs(x);
        if (y > -4.6 && y < 4.2 && across < 2.7) {
            boolean frame = y < -3.4 ? across < 0.9 : y < -2.0 ? across < 2.0 : y > 3.0 || across > 1.9;
            return frame ? '#' : y < -2.0 ? 0 : 'o';
        }
        return 0;
    }

    /** The gate with its two beams, in the same measure, on a field of soot. */
    private static char gate(double x, double y) {
        double across = Math.abs(x);
        if (y > 9.0 || y < -11.0 || across > 8.9) {
            return 0;
        }
        if (y > 7.6 || across > 7.7) {
            return 'o';
        }
        if (y > 6.4) {
            return '#';
        }
        if (across > 5.4) {
            return y > -5.4 || y > -7.4 && (across > 7.0 || across < 6.3) ? '#' : 'o';
        }
        double arch = y < 0.0 ? Math.hypot(x, y * 0.85) : across;
        if (arch > 5.4) {
            double gable = -9.6 + across * 0.55;
            return y > gable && y < gable + 1.5 ? '#' : 'o';
        }
        if (arch > 4.2 || Math.abs(y + 1.6) < 0.8 || Math.abs(y - 2.9) < 0.8) {
            return '#';
        }
        return across < 1.6 ? '+' : 'o';
    }

    /**
     * Links five wide and seven tall, every other one seen from its edge, in front of a wall that looks toward positive
     * z. The first link goes around whatever holds it at the top.
     */
    static void chain(Draft d, int c, int top, int length, int z) {
        int link = d.cell(BlockRole.CHAIN, BlockShape.FULL);
        d.fit(new Box(c - 2, top - length, z - 1, c + 3, top, z + 2), (x, y, zz) -> {
            int down = top - 1 - y;
            int n = down / (LINK - 1);
            int v = down % (LINK - 1);
            boolean flat = (n & 1) == 0;
            boolean here = flat ? zz == z && (Math.abs(x - c) == 2 || v == 0 || v == LINK - 2) && Math.abs(x - c) + (v == 0 || v == LINK - 2 ? 1 : 0) <= 2
                    : x == c && (zz != z || v == 0 || v == LINK - 2);
            return here ? link : -1;
        });
    }

    /**
     * A roof that swings out at the foot and runs into a needle, with a rod at the tip for the lightning.
     *
     * @param foot where it stands
     * @param half half of its width there, and below it
     * @param cut  how much of an octagon it is: 0 a square, 0.586 a regular one
     */
    static void spire(Draft d, int x, int z, int foot, int height, double half, double cut, BlockRole role) {
        int tip = foot + height;
        Solid body = Solid.spire(y -> 0.9 + (half - 0.9) * Math.pow(Math.max(0.0, (height - y) / height), 1.35), cut).at(x, foot, z);
        int r = (int) Math.ceil(half) + 1;
        d.mass(new Box(x - r, foot, z - r, x + r, tip, z + r), body, Masonry.of(role));
        d.mass(new Box(x - 1, tip, z - 1, x + 1, tip + 2, z + 1), Masonry.of(BlockRole.ACCENT));
        d.fit(new Box(x, tip + 2, z, x + 1, tip + 4, z + 1), BlockRole.ROD);
    }
}
