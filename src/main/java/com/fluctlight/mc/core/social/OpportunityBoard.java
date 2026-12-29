package com.fluctlight.mc.core.social;

/**
 * The duties of one group that are open or taken right now. Prevents that two members do the same job; it does not
 * order anyone to do it.
 */
public final class OpportunityBoard {
    private static final int SIZE = 8;

    private final Opportunity[] slots = new Opportunity[SIZE];

    public OpportunityBoard() {
        for (int i = 0; i < SIZE; i++) {
            slots[i] = new Opportunity();
        }
    }

    /**
     * Opens a duty, or returns the one that is already open for the same role, matter and seat.
     *
     * @param seat   number among equal duties, from 0
     * @param window how long offers are collected before one is chosen
     * @return null if there are too many duties at once
     */
    public Opportunity open(CollectiveRole role, long subjectMost, long subjectLeast, int seat, int epoch,
                            long now, long window, long term) {
        settle(now);
        Opportunity free = null;
        int seen = 0;
        for (Opportunity o : slots) {
            if (!o.open) {
                free = free == null ? o : free;
            } else if (o.role == role && o.epoch == epoch && o.subjectMost == subjectMost && o.subjectLeast == subjectLeast
                    && seen++ == seat) {
                return o;
            }
        }
        if (free != null) {
            free.begin(role, subjectMost, subjectLeast, epoch, now, now + window, now + window + term);
        }
        return free;
    }

    /** Offers to do this. Holding a duty already, one is not given a second. */
    public void offer(Opportunity duty, long most, long least, float aptitude, int epoch, long now) {
        settle(now);
        if (duty.open && duty.epoch == epoch && !duty.isTaken() && heldBy(most, least, now) == null) {
            duty.offer(most, least, aptitude);
            settle(now);
        }
    }

    /** Declines, or gives back what was taken. */
    public void decline(Opportunity duty, long most, long least) {
        duty.withdraw(most, least);
    }

    /** Whatever this member stood in for is open again at once. */
    public void releaseAll(long most, long least) {
        for (Opportunity o : slots) {
            if (o.open) {
                o.withdraw(most, least);
            }
        }
    }

    public Opportunity heldBy(long most, long least, long now) {
        settle(now);
        for (Opportunity o : slots) {
            if (o.isHeldBy(most, least)) {
                return o;
            }
        }
        return null;
    }

    /** Its number among the equal duties, as in {@link #open}. */
    public int seatOf(Opportunity duty) {
        int seat = 0;
        for (Opportunity o : slots) {
            if (o == duty) {
                break;
            }
            if (o.open && o.role == duty.role && o.epoch == duty.epoch
                    && o.subjectMost == duty.subjectMost && o.subjectLeast == duty.subjectLeast) {
                seat++;
            }
        }
        return seat;
    }

    /** Who does this for that one, or null. */
    public Opportunity takenFor(CollectiveRole role, long subjectMost, long subjectLeast, long now) {
        settle(now);
        for (Opportunity o : slots) {
            if (o.open && o.isTaken() && o.role == role && o.subjectMost == subjectMost && o.subjectLeast == subjectLeast) {
                return o;
            }
        }
        return null;
    }

    public int countTaken(CollectiveRole role, long now) {
        settle(now);
        int n = 0;
        for (Opportunity o : slots) {
            if (o.open && o.role == role && o.isTaken()) {
                n++;
            }
        }
        return n;
    }

    /** Ends every duty of this role. */
    public void close(CollectiveRole role) {
        for (Opportunity o : slots) {
            if (o.role == role) {
                o.open = false;
            }
        }
    }

    public void clear() {
        for (Opportunity o : slots) {
            o.open = false;
        }
    }

    /** Lets what is over lapse, and gives each ripe duty to its best offer, unless that one already has one. */
    private void settle(long now) {
        for (Opportunity o : slots) {
            o.lapse(now);
        }
        for (Opportunity o : slots) {
            if (!o.isRipe(now)) {
                continue;
            }
            boolean busy = false;
            for (Opportunity other : slots) {
                busy |= other.isHeldBy(o.bestMost(), o.bestLeast());
            }
            if (busy) {
                o.askAgain(now);
            } else {
                o.award();
            }
        }
    }
}
