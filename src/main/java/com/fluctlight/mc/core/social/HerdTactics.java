package com.fluctlight.mc.core.social;

/** Where to stand and where to run. Plain geometry on the ground plane. */
public final class HerdTactics {
    /** A guardian stands this close to the young one. */
    public static final double POST = 1.8;
    /** Room left free on both sides of the young one's way out. */
    public static final double CORRIDOR = 1.2;

    public static final class Spot {
        public double x;
        public double z;
    }

    private HerdTactics() {
    }

    /** Straight away from the danger. */
    public static void away(double x, double z, double dangerX, double dangerZ, double distance, Spot out) {
        double dx = x - dangerX;
        double dz = z - dangerZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        out.x = x + (len > 1e-3 ? dx / len : 1.0) * distance;
        out.z = z + (len > 1e-3 ? dz / len : 0.0) * distance;
    }

    /** Away from the danger, but this far to the side of straight away. */
    public static void fanOut(double x, double z, double dangerX, double dangerZ, double turn, double distance, Spot out) {
        double dx = x - dangerX;
        double dz = z - dangerZ;
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        away(x, z, x - (dx * cos - dz * sin), z - (dx * sin + dz * cos), distance, out);
    }

    /**
     * Between the danger and the young one, but never in its way out: then to the side of it on which the guardian
     * already is.
     */
    public static void guardPost(double youngX, double youngZ, double dangerX, double dangerZ, boolean hasExit,
                                 double exitX, double exitZ, double ownX, double ownZ, Spot out) {
        double dx = dangerX - youngX;
        double dz = dangerZ - youngZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        double ux = len > 1e-3 ? dx / len : 1.0;
        double uz = len > 1e-3 ? dz / len : 0.0;
        double reach = Math.min(POST, len * 0.5);
        out.x = youngX + ux * reach;
        out.z = youngZ + uz * reach;
        if (!hasExit) {
            return;
        }
        double ex = exitX - youngX;
        double ez = exitZ - youngZ;
        double el = Math.sqrt(ex * ex + ez * ez);
        if (el < 1e-3) {
            return;
        }
        ex /= el;
        ez /= el;
        double along = (out.x - youngX) * ex + (out.z - youngZ) * ez;
        double across = (out.z - youngZ) * ex - (out.x - youngX) * ez;
        if (along <= 0.0 || Math.abs(across) >= CORRIDOR) {
            return;
        }
        double own = (ownZ - youngZ) * ex - (ownX - youngX) * ez;
        double side = own >= 0.0 ? CORRIDOR : -CORRIDOR;
        out.x = youngX + ex * along - ez * side;
        out.z = youngZ + ez * along + ex * side;
    }
}
