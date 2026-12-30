package com.fluctlight.mc.society;

import com.fluctlight.mc.core.social.ArachnidTactics;
import com.fluctlight.mc.core.social.HordeTactics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.Arrays;
import java.util.UUID;

/**
 * Those of one kind who are after the same one right now. Nobody founds it and nobody leads it: whoever fights says
 * so every tick, and whoever falls silent is no longer part of it. All it does is to share out the ground around the
 * target, and to see to it that not everybody calls at once.
 */
final class Muster {
    enum Kind {
        HORDE(16),
        ARCHERS(6),
        AMBUSH(8),
        SWARM(16);

        final int max;

        Kind(int max) {
            this.max = max;
        }
    }

    private static final long SILENT = 30L;
    private static final long OVER = 200L;
    private static final long RETHINK = 20L;
    /** Two archers this far apart hit neither each other nor the same shield. */
    private static final double ARCHERS_APART = Math.toRadians(28.0);

    private final Kind kind;
    private final UUID quarry;
    private final Mob[] members;
    private final long[] heardAt;
    private final double[] bearings;
    private final double[] slots;
    private final boolean[] ready;
    private int count;
    private long lastHeard;
    private long solveAt;
    private long callReadyAt = Long.MIN_VALUE / 2;

    Muster(Kind kind, LivingEntity quarry, long now) {
        this.kind = kind;
        this.quarry = quarry.getUUID();
        members = new Mob[kind.max];
        heardAt = new long[kind.max];
        bearings = new double[kind.max];
        slots = new double[kind.max];
        ready = new boolean[kind.max];
        lastHeard = now;
    }

    boolean isFor(Kind kind, LivingEntity quarry) {
        return this.kind == kind && this.quarry.equals(quarry.getUUID());
    }

    boolean isOver(long now) {
        return now - lastHeard > OVER;
    }

    boolean hasRoomFor(Mob mob) {
        return count < kind.max || indexOf(mob) >= 0;
    }

    /**
     * Takes part for this moment.
     *
     * @param bearing where it stands, seen from the target
     * @param gaze    where the target looks
     */
    void report(Mob mob, double bearing, double gaze, long now) {
        lastHeard = now;
        int at = indexOf(mob);
        if (at < 0) {
            dismissTheSilent(now);
            if (count == kind.max) {
                return;
            }
            at = count++;
            members[at] = mob;
            slots[at] = bearing;
            ready[at] = false;
            solveAt = now;
        }
        heardAt[at] = now;
        bearings[at] = bearing;
        if (now >= solveAt) {
            dismissTheSilent(now);
            solveAt = now + RETHINK;
            switch (kind) {
                case HORDE, SWARM -> HordeTactics.surround(bearings, count, slots);
                case ARCHERS -> HordeTactics.fan(bearings, count, ARCHERS_APART, slots);
                case AMBUSH -> ArachnidTactics.ambush(gaze, bearings, count, slots);
            }
        }
    }

    private void dismissTheSilent(long now) {
        int kept = 0;
        for (int i = 0; i < count; i++) {
            if (now - heardAt[i] <= SILENT && members[i].isAlive()) {
                members[kept] = members[i];
                heardAt[kept] = heardAt[i];
                bearings[kept] = bearings[i];
                ready[kept] = ready[i];
                slots[kept++] = slots[i];
            }
        }
        if (kept < count) {
            Arrays.fill(members, kept, count, null); // the dead are not kept in memory
            count = kept;
            solveAt = now;
        }
    }

    int size() {
        return count;
    }

    /** From where this one should come. */
    double slotOf(Mob mob, double otherwise) {
        int at = indexOf(mob);
        return at < 0 ? otherwise : slots[at];
    }

    /** The how manieth it is around the target. */
    int placeOf(Mob mob) {
        int at = indexOf(mob);
        int place = 0;
        for (int i = 0; at >= 0 && i < count; i++) {
            place += slots[i] < slots[at] || slots[i] == slots[at] && i < at ? 1 : 0;
        }
        return place;
    }

    /** Says whether it is where it wants to be, and learns whether all of them are. */
    boolean isEveryoneReady(Mob mob, boolean itself) {
        boolean all = true;
        for (int i = 0; i < count; i++) {
            ready[i] = members[i] == mob ? itself : ready[i];
            all &= ready[i];
        }
        return all;
    }

    /** One call for all of them, then silence for a while. */
    boolean mayCall(long now, long pause) {
        if (now < callReadyAt) {
            return false;
        }
        callReadyAt = now + pause;
        return true;
    }

    private int indexOf(Mob mob) {
        for (int i = 0; i < count; i++) {
            if (members[i] == mob) {
                return i;
            }
        }
        return -1;
    }
}
