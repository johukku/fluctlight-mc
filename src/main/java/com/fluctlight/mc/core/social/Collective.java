package com.fluctlight.mc.core.social;

import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.RewriteEvent;

import java.util.Random;

/**
 * A group as a being of its own: a herd, a pack, a squad, later a town or a legion. It has the same kind of mind as
 * each of its members, fed by what the members report about themselves when they meet.
 *
 * It holds no orders and no map of the truth. It decides how many keep watch and whether it holds together; what
 * anyone does about that is up to them ({@link OpportunityBoard}, {@link OrderGate}).
 */
public final class Collective {
    /** A member that gave no sign of life for this long is no longer counted. */
    public static final long SILENT_AFTER = 200L;

    public final long idMost;
    public final long idLeast;
    public final CollectiveKind kind;
    public final FluctlightState mind = new FluctlightState();
    public final OpportunityBoard board = new OpportunityBoard();
    public final HuntPlan hunt = new HuntPlan();

    /** The group this group belongs to, if any: a squad of a legion, a house of a guild. Not saved: no kind uses it yet. */
    public long parentMost;
    public long parentLeast;

    private final int max;
    private final long[] most;
    private final long[] least;
    private final long[] seenAt;
    private final float[] deficit;
    private final float[] bond;
    private final float[] boldness;
    private final float[] warmth;
    private final float[] curiosity;
    private final float[] will;
    private final boolean[] adult;
    private int size;

    private long leaderMost;
    private long leaderLeast;
    private int epoch = 1;
    private int calls;
    private long feltAt = Long.MIN_VALUE;
    private boolean broken;
    private long gatheringUntil = Long.MIN_VALUE;

    public Collective(long idMost, long idLeast, CollectiveKind kind) {
        this.idMost = idMost;
        this.idLeast = idLeast;
        this.kind = kind;
        max = kind.maxMembers();
        most = new long[max];
        least = new long[max];
        seenAt = new long[max];
        deficit = new float[max];
        bond = new float[max];
        boldness = new float[max];
        warmth = new float[max];
        curiosity = new float[max];
        will = new float[max];
        adult = new boolean[max];
        mind.initialized = true;
    }

    // ---- Members --------------------------------------------------------------------------------------

    /**
     * A member lets the group know how it is. The first report makes it one.
     *
     * @return false if the group is full or has fallen apart
     */
    public boolean report(long m, long l, FluctlightState s, boolean isAdult, long now) {
        if (broken) {
            return false;
        }
        int i = indexOf(m, l);
        if (i < 0) {
            if (size >= max) {
                return false;
            }
            i = size++;
            most[i] = m;
            least[i] = l;
        }
        seenAt[i] = now;
        deficit[i] = s.x;
        bond[i] = s.allegiance.groupLambda;
        boldness[i] = s.boldness;
        warmth[i] = s.warmth;
        curiosity[i] = s.curiosityTrait;
        will[i] = s.willTrait;
        adult[i] = isAdult;
        return true;
    }

    /** Died or left. Its duties are open again, and if it led, nobody does until someone is chosen. */
    public void remove(long m, long l) {
        int i = indexOf(m, l);
        if (i >= 0) {
            drop(i);
        }
    }

    private void drop(int i) {
        board.releaseAll(most[i], least[i]);
        if (isLeader(most[i], least[i])) {
            leaderMost = 0L;
            leaderLeast = 0L;
        }
        int last = --size;
        most[i] = most[last];
        least[i] = least[last];
        seenAt[i] = seenAt[last];
        deficit[i] = deficit[last];
        bond[i] = bond[last];
        boldness[i] = boldness[last];
        warmth[i] = warmth[last];
        curiosity[i] = curiosity[last];
        will[i] = will[last];
        adult[i] = adult[last];
    }

    public boolean contains(long m, long l) {
        return indexOf(m, l) >= 0;
    }

    private int indexOf(long m, long l) {
        for (int i = 0; i < size; i++) {
            if (most[i] == m && least[i] == l) {
                return i;
            }
        }
        return -1;
    }

    /** Members are still turning up after a reload: how many it is counts for nothing before that. */
    public void gatherUntil(long until) {
        gatheringUntil = until;
    }

    public boolean isGathering(long now) {
        return now < gatheringUntil;
    }

    public int size() {
        return size;
    }

    public boolean isFull() {
        return size >= max;
    }

    public int adults() {
        int n = 0;
        for (int i = 0; i < size; i++) {
            n += adult[i] ? 1 : 0;
        }
        return n;
    }

    // ---- Leadership -----------------------------------------------------------------------------------

    public void setLeader(long m, long l) {
        leaderMost = m;
        leaderLeast = l;
    }

    public boolean hasLeader() {
        return leaderMost != 0L || leaderLeast != 0L;
    }

    public boolean isLeader(long m, long l) {
        return hasLeader() && leaderMost == m && leaderLeast == l;
    }

    public long leaderMost() {
        return leaderMost;
    }

    public long leaderLeast() {
        return leaderLeast;
    }

    /** Changes when the group is no longer the one it was: whatever was agreed on before is void. */
    public int epoch() {
        return epoch;
    }

    /** Running number for a report that starts in this group. */
    public int nextCall() {
        return ++calls;
    }

    /** The bond that held it together broke; its members go their own ways. */
    public boolean isBroken() {
        return broken;
    }

    // ---- The mind of the group ------------------------------------------------------------------------

    /** How many should keep their heads up: more eyes for a large herd, and for an uneasy one. */
    public int watchSeats() {
        int seats = (size > 8 ? 2 : 1) + (mind.x >= 0.35f ? 1 : 0);
        return Math.min(seats, Math.max(0, adults() - 1));
    }

    /**
     * One step of the collective mind if it is time. The members' state is its body: their mean suffering is its
     * wound, and its bond to itself is what they feel for the group.
     *
     * @return the event if the group hardened or fell apart just now
     */
    public RewriteEvent feel(long now, Random rng) {
        if (feltAt != Long.MIN_VALUE && now - feltAt < kind.stepTicks()) {
            return null;
        }
        float dt = feltAt == Long.MIN_VALUE ? kind.stepTicks() / 20.0f : Math.min(10.0f, (now - feltAt) / 20.0f);
        feltAt = now;
        for (int i = size - 1; i >= 0; i--) {
            if (now - seenAt[i] > SILENT_AFTER) {
                drop(i);
            }
        }
        if (size == 0 || broken) {
            return null;
        }
        mind.boldness = mean(boldness);
        mind.warmth = mean(warmth);
        mind.curiosityTrait = mean(curiosity);
        mind.willTrait = mean(will);
        mind.temperamentInitialized = true;
        float suffering = mean(deficit);
        float unity = FluctlightMath.clamp(0.5f + 0.5f * mean(bond), -1.0f, 1.0f);
        mind.beginObservationWindow();
        mind.markObserved(idMost, idLeast, -1, unity, suffering);
        int self = mind.findSlot(idMost, idLeast);
        if (self >= 0) {
            mind.baselineLambda[self] = unity; // it drifts to where its members are
        }
        // Undiluted, like the deficit of a beacon: its mood is how its members are
        mind.beaconDeficit = suffering;
        RewriteEvent event = FluctlightMath.step(mind, 0.0f, 0.0f, dt, 0, rng);
        if (event != null && !event.crystallized()) {
            broken = true;
            epoch++;
            board.clear();
            hunt.giveUp(now);
        }
        return event;
    }

    /** What the group is to itself: near 1 it is one, near 0 a crowd. */
    public float unity() {
        return mind.getLambda(idMost, idLeast);
    }

    private float mean(float[] v) {
        float sum = 0.0f;
        for (int i = 0; i < size; i++) {
            sum += v[i];
        }
        return size == 0 ? 0.0f : sum / size;
    }
}
