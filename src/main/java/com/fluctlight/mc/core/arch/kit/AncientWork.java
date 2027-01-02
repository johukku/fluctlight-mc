package com.fluctlight.mc.core.arch.kit;

import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.ReliefSheet;
import com.fluctlight.mc.core.arch.Solid;

/**
 * How the third dynasty built, before there were two nations: tuff, and around every opening great stones of light and
 * dark in turn, one biting into the other. What is left of it lies at the feet of what the others put on top.
 */
final class AncientWork {
    /** From the middle of one niche to the middle of the next. */
    static final int BAY = 16;

    private AncientWork() {
    }

    static BlockRole course(int v) {
        return Math.floorMod(v, ReliefSheet.COURSE) == ReliefSheet.COURSE - 1 ? BlockRole.ANCIENT_BELT : BlockRole.ANCIENT_WALL;
    }

    static ReliefSheet masonry(int u0, int u1, int tall) {
        ReliefSheet s = ReliefSheet.masonry(u0, u1, tall);
        for (int v = 0; v < tall; v++) {
            s.fit(u0, u1, v, v + 1, course(v));
        }
        return s;
    }

    /** Great stones up the edge of an opening: three long, two long, each two courses high. */
    static void jamb(ReliefSheet s, int edge, int way, int v0, int v1, int to) {
        for (int v = v0; v < v1; v += 2) {
            boolean light = Math.floorMod(v, 4) < 2;
            int length = light ? 3 : 2;
            s.rect(way > 0 ? edge : edge - length, v, way > 0 ? edge + length : edge, Math.min(v1, v + 2), to, light ? BlockRole.ANCIENT_LIGHT : BlockRole.ANCIENT_DARK);
        }
    }

    /** The stones of an arch, fanned out around its middle; an odd number, so that there is one at the top. */
    static void voussoirs(ReliefSheet s, int middle, int half, int thick, int spring, int stones, int to) {
        ReliefSheet.Stencil inside = ReliefSheet.round(middle, half, spring, half);
        ReliefSheet.Stencil outside = ReliefSheet.round(middle, half + thick, spring, half + thick);
        for (int parity = 0; parity < 2; parity++) {
            int which = parity;
            s.stroke(middle - half - thick, spring, middle + half + thick, spring + half + thick, (u, v) -> outside.covers(u, v) && !inside.covers(u, v)
                            && ((int) (Math.atan2(v - spring, u - middle) / Math.PI * stones) & 1) == which, (u, v, was) -> to,
                    which == 0 ? BlockRole.ANCIENT_LIGHT : BlockRole.ANCIENT_DARK);
        }
    }

    /** A blind arch of human measure, two steps deep. */
    static void niche(ReliefSheet s, int middle, int half, int foot, int spring) {
        voussoirs(s, middle, half, 2, spring, 9, 1);
        jamb(s, middle + half, 1, foot, spring, 1);
        jamb(s, middle - half, -1, foot, spring, 1);
        s.arch(middle, half, foot, spring, half, -1, null);
        s.arch(middle, half - 1, foot, spring, half - 1, -3, null);
        s.rect(middle - half, foot, middle + half, foot + 1, 1, BlockRole.ANCIENT_LIGHT);
    }

    /** The long side of a pier; the niches stand on multiples of the bay, the buttresses between them. */
    static ReliefSheet pier(int u0, int u1, int tall, int seed) {
        ReliefSheet s = masonry(u0, u1, tall);
        s.ledge(u0, 0, u1, 9, 1, null);
        for (int c = Math.ceilDiv(u0 - BAY / 2, BAY) * BAY; c - BAY / 2 < u1; c += BAY) {
            niche(s, c, 4, 10, 30);
            for (int v = 0; v < tall - 4; v++) {
                s.ledge(c + BAY / 2 - 2, v, c + BAY / 2 + 2, v + 1, v < 20 ? 4 : v < 34 ? 3 : 2, v == 19 || v == 33 ? BlockRole.ANCIENT_LIGHT : course(v));
            }
        }
        s.ledge(u0, tall - 4, u1, tall - 2, 3, BlockRole.ANCIENT_LIGHT);
        s.ledge(u0, tall - 2, u1, tall, 2, BlockRole.ANCIENT_DARK);
        return s.moss(seed);
    }

    /** One side of the foot of a tower. */
    static ReliefSheet foot(int flat, int tall, int seed) {
        ReliefSheet s = masonry(-flat, flat, tall);
        s.ledge(-flat, 0, flat, 9, 1, null);
        niche(s, 0, Math.max(2, flat - 5), 10, 28);
        jamb(s, flat, -1, 9, tall - 4, 1);
        jamb(s, -flat, 1, 9, tall - 4, 1);
        s.ledge(-flat, tall - 4, flat, tall, 2, BlockRole.ANCIENT_LIGHT);
        return s.moss(seed);
    }

    static ReliefSheet footCorner(int half, int tall, int seed) {
        ReliefSheet s = masonry(-half, half, tall);
        s.ledge(-half, 0, half, 9, 1, null).rect(1 - half, 12, half - 1, 32, -1, BlockRole.ANCIENT_DARK).ledge(-half, tall - 4, half, tall, 1, BlockRole.ANCIENT_LIGHT);
        return s.moss(seed);
    }

    /** A passage from south to north under a round arch, a block wider between its ribs. */
    static Solid ribbed(double half, double spring, int pitch, int rib) {
        return (x, y, z) -> {
            double r = Math.floorMod((int) Math.floor(z), pitch) < rib ? half : half + 1.0;
            return Solid.vault(r, spring, r).distance(x, y, z);
        };
    }
}
