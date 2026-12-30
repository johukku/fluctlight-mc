package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.VolleyDrill;
import com.fluctlight.mc.core.social.HerdTactics;
import net.minecraft.world.entity.Mob;

/**
 * Where each soldier of one squad stands: the wall of shields across the way to the enemy, the crossbows behind it,
 * the riders beside each other, and the one beat they all keep. Everyone reports for itself and reads off its own
 * place; whoever falls silent has left the line.
 *
 * A wall opens in the middle only. The left half steps to the left and the right half to the right, half a pace each:
 * one shooter looks through the gap, the others past the two ends.
 */
final class LegionLine {
    /** Shoulder to shoulder. */
    static final double SHOULDER = 1.1;
    static final double STIRRUP = 1.9;
    /** Riders farther apart than this do not wait for each other. */
    static final double RIDERS_WITHIN = 12.0;
    private static final double BEHIND = 1.4;
    /** From an open wall's last shield to the first shooter beside it. */
    private static final double PAST_THE_END = 1.6;
    private static final double SHOOTERS_APART = 1.3;
    private static final double SHOOTING_DISTANCE = 11.0;
    private static final double SHOOTING_LIMIT = 17.0;
    private static final double AT_ARMS = 2.0;
    private static final double MARCH = 2.4;
    /** A line whose people are this far from it is drawn up anew where they are. */
    private static final double SCATTERED = 6.0;
    private static final long REDRESS = 20L;
    private static final long SILENT = 30L;
    private static final long DESERTED = 600L;
    private static final long NEVER = Long.MIN_VALUE / 2;
    private static final long HORN_PAUSE = 100L;

    /** Those of one kind, from left to right. */
    private static final class Row {
        final Mob[] who = new Mob[12];
        final long[] heardAt = new long[12];
        final boolean[] ready = new boolean[12];
        int count;

        int indexOf(Mob mob) {
            for (int i = 0; i < count; i++) {
                if (who[i] == mob) {
                    return i;
                }
            }
            return -1;
        }

        /** @return whether it is new here, or -1 as a place if there is no room */
        boolean report(Mob mob, boolean isReady, long now) {
            int i = indexOf(mob);
            boolean news = i < 0;
            if (news) {
                if (count == who.length) {
                    return false;
                }
                i = count++;
                who[i] = mob;
            }
            heardAt[i] = now;
            ready[i] = isReady;
            return news;
        }

        boolean dismissTheSilent(long now) {
            int kept = 0;
            for (int i = 0; i < count; i++) {
                if (who[i].isAlive() && !who[i].isRemoved() && now - heardAt[i] <= SILENT) {
                    who[kept] = who[i];
                    heardAt[kept] = heardAt[i];
                    ready[kept] = ready[i];
                    kept++;
                }
            }
            boolean fewer = kept < count;
            while (count > kept) {
                who[--count] = null;
            }
            return fewer;
        }

        void remove(Mob mob) {
            int i = indexOf(mob);
            if (i >= 0) {
                heardAt[i] = NEVER;
            }
        }

        /** Nobody crosses the way of another on the way to its place. */
        void sortAlong(double rightX, double rightZ) {
            for (int i = 1; i < count; i++) {
                Mob m = who[i];
                long h = heardAt[i];
                boolean r = ready[i];
                double at = m.getX() * rightX + m.getZ() * rightZ;
                int j = i - 1;
                while (j >= 0 && who[j].getX() * rightX + who[j].getZ() * rightZ > at) {
                    who[j + 1] = who[j];
                    heardAt[j + 1] = heardAt[j];
                    ready[j + 1] = ready[j];
                    j--;
                }
                who[j + 1] = m;
                heardAt[j + 1] = h;
                ready[j + 1] = r;
            }
        }

        boolean isAnyoneReady() {
            for (int i = 0; i < count; i++) {
                if (ready[i]) {
                    return true;
                }
            }
            return false;
        }

        boolean isEveryoneReady() {
            for (int i = 0; i < count; i++) {
                if (!ready[i]) {
                    return false;
                }
            }
            return count > 0;
        }

        double meanX() {
            double sum = 0.0;
            for (int i = 0; i < count; i++) {
                sum += who[i].getX();
            }
            return sum / count;
        }

        double meanZ() {
            double sum = 0.0;
            for (int i = 0; i < count; i++) {
                sum += who[i].getZ();
            }
            return sum / count;
        }
    }

    private final Row shields = new Row();
    private final Row bolts = new Row();
    private final Row riders = new Row();
    private long heardAt;

    private boolean drawnUp;
    private double x;
    private double z;
    private double faceX = 1.0;
    private double faceZ;
    private long dressAt;
    private long knockedAt = NEVER;
    private Mob knocker;
    private long readySince = NEVER;

    private double startX;
    private double startZ;
    private double headingX = 1.0;
    private double headingZ;
    private long ridersDressAt;
    private long hornAt = NEVER;

    LegionLine(long now) {
        heardAt = now;
    }

    boolean isDeserted(long now) {
        return now - heardAt > DESERTED;
    }

    // ---- The wall -------------------------------------------------------------------------------------

    void reportShield(Mob mob, double foeX, double foeZ, long now) {
        dress(shields.report(mob, true, now), foeX, foeZ, now);
    }

    /** @param loaded whether it could shoot as soon as the shields are out of the way */
    void reportBolt(Mob mob, boolean loaded, double foeX, double foeZ, long now) {
        dress(bolts.report(mob, loaded, now), foeX, foeZ, now);
        if (!bolts.isAnyoneReady()) {
            readySince = NEVER;
        } else if (readySince == NEVER) {
            readySince = now;
        }
    }

    /** No longer in the wall: thrown over, or busy with someone. */
    void leave(Mob mob) {
        shields.remove(mob);
        bolts.remove(mob);
    }

    int shields() {
        return shields.count;
    }

    int bolts() {
        return bolts.count;
    }

    /** Where the line looks. */
    double faceX() {
        return faceX;
    }

    double faceZ() {
        return faceZ;
    }

    private void dress(boolean changed, double foeX, double foeZ, long now) {
        heardAt = now;
        if (now - knockedAt < VolleyDrill.CLOSES_AT + 4L || now < dressAt && !changed) {
            return; // nobody changes places while bolts are flying
        }
        dressAt = now + REDRESS;
        shields.dismissTheSilent(now);
        bolts.dismissTheSilent(now);
        Row front = shields.count > 0 ? shields : bolts;
        if (front.count == 0) {
            drawnUp = false;
            return;
        }
        double meanX = front.meanX();
        double meanZ = front.meanZ();
        if (drawnUp && square(meanX - x) + square(meanZ - z) > SCATTERED * SCATTERED) {
            drawnUp = false;
        }
        if (!drawnUp) {
            x = meanX;
            z = meanZ;
        }
        double dx = foeX - x;
        double dz = foeZ - z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.5) {
            faceX = dx / distance;
            faceZ = dz / distance;
        }
        if (!drawnUp && front == shields && bolts.count > 0) {
            // In front of the crossbows, wherever the shields have been until now
            double ahead = Math.max(0.0, (bolts.meanX() - x) * faceX + (bolts.meanZ() - z) * faceZ + BEHIND);
            ahead = Math.min(ahead, Math.max(0.0, distance - AT_ARMS));
            x += faceX * ahead;
            z += faceZ * ahead;
        } else if (drawnUp && isDressed(front)) {
            double keep = bolts.count == 0 ? AT_ARMS : distance > SHOOTING_LIMIT ? SHOOTING_DISTANCE : distance;
            double step = Math.min(MARCH, distance - keep);
            if (step > 0.3) {
                x += faceX * step;
                z += faceZ * step;
            }
        }
        drawnUp = true;
        shields.sortAlong(rightX(), rightZ());
        bolts.sortAlong(rightX(), rightZ());
    }

    /** The slowest one sets the pace. */
    private boolean isDressed(Row row) {
        for (int i = 0; i < row.count; i++) {
            double off = row == shields ? shieldOffset(i) : laneOffset(i);
            if (square(row.who[i].getX() - x - rightX() * off) + square(row.who[i].getZ() - z - rightZ() * off) > 3.0 * 3.0) {
                return false;
            }
        }
        return true;
    }

    private double rightX() {
        return -faceZ;
    }

    private double rightZ() {
        return faceX;
    }

    private double shieldOffset(int i) {
        return (i - (shields.count - 1) / 2.0) * SHOULDER;
    }

    /** The middle one behind the gap, the others past the left and the right end of the wall. Nobody crosses over. */
    private double laneOffset(int i) {
        int n = shields.count;
        double gap = n == 0 ? 0.0 : (n / 2 - n / 2.0) * SHOULDER;
        int middle = (bolts.count - 1) / 2;
        if (i == middle) {
            return gap;
        }
        double end = n == 0 ? SHOOTERS_APART : (n - 1) / 2.0 * SHOULDER + VolleyDrill.HALF_STEP + PAST_THE_END;
        if (i > middle) {
            return end + (i - middle - 1) * SHOOTERS_APART;
        }
        return (n == 1 ? gap - SHOOTERS_APART : -end) - (middle - i - 1) * SHOOTERS_APART;
    }

    /** @return false if it has no place in the wall */
    boolean shieldPlace(Mob mob, HerdTactics.Spot out) {
        int i = shields.indexOf(mob);
        if (i < 0 || !drawnUp) {
            return false;
        }
        out.x = x + rightX() * shieldOffset(i);
        out.z = z + rightZ() * shieldOffset(i);
        return true;
    }

    boolean boltPlace(Mob mob, HerdTactics.Spot out) {
        int i = bolts.indexOf(mob);
        if (i < 0 || !drawnUp) {
            return false;
        }
        double back = shields.count == 0 ? 0.0 : BEHIND;
        out.x = x + rightX() * laneOffset(i) - faceX * back;
        out.z = z + rightZ() * laneOffset(i) - faceZ * back;
        return true;
    }

    /** To which side this shield steps when the wall opens. */
    void openingStep(Mob mob, HerdTactics.Spot out) {
        int side = shields.indexOf(mob) < shields.count / 2 ? -1 : 1;
        out.x = rightX() * side * VolleyDrill.HALF_STEP;
        out.z = rightZ() * side * VolleyDrill.HALF_STEP;
    }

    int rankOf(Mob mob) {
        return VolleyDrill.rankOf(Math.max(0, bolts.indexOf(mob)));
    }

    // ---- The drill ------------------------------------------------------------------------------------

    /** Whether everything is in place for the next volley. Not everyone has to be: the slow ones miss this one. */
    boolean isDrillDue(long now) {
        return VolleyDrill.isOver(drillAge(now)) && drawnUp && bolts.count > 0
                && (bolts.isEveryoneReady() || readySince != NEVER && now - readySince > REDRESS);
    }

    void knock(Mob first, long now) {
        knockedAt = now;
        knocker = first;
        readySince = NEVER;
    }

    long drillAge(long now) {
        return now - knockedAt;
    }

    boolean isKnocker(Mob mob) {
        return knocker == mob;
    }

    // ---- The riders -----------------------------------------------------------------------------------

    void reportRider(Mob mob, boolean ready, double foeX, double foeZ, long now) {
        heardAt = now;
        boolean changed = riders.report(mob, ready, now);
        if (!changed && now < ridersDressAt) {
            return;
        }
        ridersDressAt = now + REDRESS;
        riders.dismissTheSilent(now);
        startX = riders.meanX();
        startZ = riders.meanZ();
        double dx = foeX - startX;
        double dz = foeZ - startZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.5) {
            headingX = dx / distance;
            headingZ = dz / distance;
        }
        riders.sortAlong(-headingZ, headingX);
    }

    void dismissRider(Mob mob) {
        riders.remove(mob);
        riders.dismissTheSilent(mob.level().getGameTime());
    }

    int riders() {
        return riders.count;
    }

    boolean areRidersReady() {
        return riders.isEveryoneReady();
    }

    boolean riderPlace(Mob mob, HerdTactics.Spot out) {
        int i = riders.indexOf(mob);
        if (i < 0) {
            return false;
        }
        double off = (i - (riders.count - 1) / 2.0) * STIRRUP;
        out.x = startX - headingZ * off;
        out.z = startZ + headingX * off;
        return true;
    }

    double headingX() {
        return headingX;
    }

    double headingZ() {
        return headingZ;
    }

    /** One horn for all of them. */
    boolean claimHorn(long now) {
        if (now - hornAt < HORN_PAUSE) {
            return false;
        }
        hornAt = now;
        return true;
    }

    private static double square(double v) {
        return v * v;
    }
}
