package com.fluctlight.mc.core.legion;

/**
 * One charge with the lance, from the line to the line: form up, lower the visor, trot, gallop, strike, ride through,
 * wheel around, and again. The first man takes the whole thrust, whoever stands beside the way a sweep of the shaft,
 * whoever stands in it the horse itself, and nobody stops in the crowd. The lance stays whole through all of that. Only a halberd that stands in front breaks it, and
 * ends the charge there and then.
 *
 * Holds the clock and the rules. Where the horse goes and who is hit is found out elsewhere.
 */
public final class CavalryCharge {
    public enum Stage { IDLE, FORM, VISOR, TROT, GALLOP, IMPACT, BREAKTHROUGH, REFORM, HALTED }

    /** What becomes of someone the horse reaches. */
    public enum Contact {
        NONE,
        /** The first one of this pass takes the point. */
        IMPALE,
        /** Any later one of the same pass takes the shaft. */
        SWEEP,
        /** There is no lance, only the horse. */
        KNOCK_DOWN,
        HALTED
    }

    public static final long FORM_MAX = 60L;
    /** A second and a half between the visors and the first step: everyone can see what is coming. */
    public static final long VISOR_TICKS = 30L;
    public static final long TROT_TICKS = 20L;
    /** From the trot to full speed. */
    public static final long GALLOP_RAMP = 40L;
    public static final long GALLOP_MAX = 140L;
    public static final long IMPACT_TICKS = 6L;
    public static final long BREAKTHROUGH_MAX = 80L;
    /** To wheel around and come together. Long enough to be seen, too short for anyone to come after them. */
    public static final long REFORM_TICKS = 60L;
    public static final long HALTED_TICKS = 60L;
    public static final int MAX_CHARGES = 6;

    /** Blocks per tick: 12.4 in a second. */
    public static final double TOP_SPEED = 0.62;
    public static final double TROT_SPEED = 0.24;
    /** Slower than this a lance only pushes. */
    public static final double PIERCING_SPEED = 0.36;
    public static final double TURN_AT_TOP = 3.0;
    public static final double TURN_AT_REST = 14.0;
    /** So far from the last enemy it stops riding on and turns. */
    public static final double CLEAR_DISTANCE = 18.0;
    public static final double KNOCK_RADIUS = 2.2;
    public static final float LANCE_DAMAGE = 18.0f;
    /** What is left of that for those who only get the shaft. */
    public static final float SWEEP_SHARE = 0.5f;
    /** From the saddle, with the whole arm and the whole shaft: from center to center, and only on the side it goes to. */
    public static final double SWEEP_REACH = 4.2;
    /** Someone the rider only passes has to be a little nearer: neither of the two rides straight. */
    public static final double PASSING_REACH = 3.8;
    /** The same with the sword, leaning out of the saddle. */
    public static final double SWORD_REACH = 2.9;
    /** What a sweep does without any speed. */
    public static final float PASSING_LEAST = 4.5f;
    /** Whoever is this little across to the other side is still in the way of the shaft. */
    private static final double ACROSS = 0.6;
    /** Half a ton at a gallop, for those it only throws aside... */
    public static final float TRAMPLE_DAMAGE = 5.0f;
    /** ...and for those who stand against it with a shield: they do not give way, and take all of it. */
    public static final float TRAMPLE_SHIELD_DAMAGE = 8.0f;

    public static final double BRACE_RANGE = 12.0;
    public static final long BRACE_SET = 8L;
    public static final double BRACE_HALF_ANGLE = 25.0;

    private static final long NEVER = Long.MIN_VALUE / 2;

    private Stage stage = Stage.IDLE;
    private long stageAt;
    private long gallopAt;
    private long shatteredAt = NEVER;
    private boolean lanceSpent;
    private boolean pierced;
    private int charges;

    /**
     * Starts to form up, unless a charge is under way, the lance is gone, or the horse has had enough. It counts as a
     * charge only once the horse sets off: standing in line tires nobody.
     */
    public boolean begin(long now) {
        if (stage != Stage.IDLE || lanceSpent || charges >= MAX_CHARGES) {
            return false;
        }
        pierced = false;
        enter(Stage.FORM, now);
        return true;
    }

    /**
     * Lets time pass. Call it once per tick.
     *
     * @param inLine       whether those to the left and right are ready
     * @param laneOpen     whether the ground ahead can be ridden on
     * @param foesAhead    whether anyone to strike is still ahead
     * @param fromFoes     distance to the nearest enemy, for the way out
     */
    public Stage step(long now, boolean inLine, boolean laneOpen, boolean foesAhead, double fromFoes) {
        long age = now - stageAt;
        switch (stage) {
            case FORM -> {
                if (inLine || age >= FORM_MAX) {
                    enter(Stage.VISOR, now);
                }
            }
            case VISOR -> {
                if (age >= VISOR_TICKS && laneOpen) {
                    charges++;
                    enter(Stage.TROT, now);
                } else if (age >= VISOR_TICKS) {
                    enter(Stage.REFORM, now);
                }
            }
            case TROT -> {
                if (!laneOpen) {
                    enter(Stage.REFORM, now);
                } else if (age >= TROT_TICKS) {
                    enter(Stage.GALLOP, now);
                }
            }
            case GALLOP -> {
                if (!laneOpen) {
                    enter(Stage.REFORM, now);
                } else if (!foesAhead || age >= GALLOP_MAX) {
                    enter(Stage.BREAKTHROUGH, now);
                }
            }
            case IMPACT -> {
                if (age >= IMPACT_TICKS) {
                    enter(Stage.BREAKTHROUGH, now);
                }
            }
            case BREAKTHROUGH -> {
                if (!laneOpen || fromFoes >= CLEAR_DISTANCE || age >= BREAKTHROUGH_MAX) {
                    enter(Stage.REFORM, now);
                }
            }
            case HALTED -> {
                if (age >= HALTED_TICKS) {
                    enter(Stage.REFORM, now);
                }
            }
            case REFORM -> {
                if (age >= REFORM_TICKS) {
                    if (charges < MAX_CHARGES) {
                        lanceSpent = false; // couched again, or someone hands up a new one
                    } else {
                        spendLance(now); // the horse is done: from here on it is the sword
                    }
                    enter(Stage.IDLE, now);
                }
            }
            case IDLE -> {
                // Came back from a saved world, or lost its horse, or was boxed in: with the sword in hand.
                if (lanceSpent && charges < MAX_CHARGES) {
                    enter(Stage.REFORM, now);
                }
            }
        }
        return stage;
    }

    /**
     * The lance, or the horse if there is none, reaches someone. That nobody is reached twice in one pass is up to
     * whoever asks.
     *
     * @param speed  how fast it really is, in blocks per tick
     * @param braced whether that one has a halberd standing against it, see {@link #isBracedAgainst}
     */
    public Contact meet(long now, double speed, boolean braced) {
        if (stage != Stage.TROT && stage != Stage.GALLOP && stage != Stage.IMPACT && stage != Stage.BREAKTHROUGH) {
            return Contact.NONE;
        }
        if (braced) {
            halt(now);
            return Contact.HALTED;
        }
        if (!tramples(speed)) {
            return Contact.NONE;
        }
        if (lanceSpent) {
            return Contact.KNOCK_DOWN;
        }
        if (pierced) {
            return Contact.SWEEP;
        }
        pierced = true;
        enter(Stage.IMPACT, now);
        return Contact.IMPALE;
    }

    /**
     * The shaft reaches someone beside the way, whether the point has found anyone before or not. The point stays free
     * for whoever stands in it.
     */
    public Contact sweep(double speed) {
        boolean rides = stage == Stage.TROT || stage == Stage.GALLOP || stage == Stage.IMPACT || stage == Stage.BREAKTHROUGH;
        return rides && !lanceSpent && tramples(speed) ? Contact.SWEEP : Contact.NONE;
    }

    /** Horse and rider stand. The lance breaks, and nowhere else. A second halberd does not make it any longer. */
    public void halt(long now) {
        if (stage != Stage.HALTED) {
            spendLance(now);
            enter(Stage.HALTED, now);
        }
    }

    /** Thinks better of it: the lance goes up, and that is all. */
    public void breakOff(long now) {
        if (stage != Stage.IDLE && stage != Stage.REFORM) {
            enter(Stage.REFORM, now);
        }
    }

    /** Time stood still for so long: what it was in the middle of goes on where it was. */
    public void postpone(long ticks) {
        stageAt += ticks;
        gallopAt += ticks;
        if (shatteredAt != NEVER) {
            shatteredAt += ticks;
        }
    }

    /** Lost the horse, or the war is over. The next horse is a fresh one; a broken lance stays broken until the next reforming. */
    public void reset() {
        stage = Stage.IDLE;
        pierced = false;
        charges = 0;
    }

    private void spendLance(long now) {
        if (!lanceSpent) {
            lanceSpent = true;
            shatteredAt = now;
        }
    }

    private void enter(Stage next, long now) {
        if (next == Stage.GALLOP || next == Stage.IMPACT && stage == Stage.TROT) {
            gallopAt = now;
        }
        stage = next;
        stageAt = now;
    }

    public Stage stage() {
        return stage;
    }

    public long stageAge(long now) {
        return now - stageAt;
    }

    /** Whether the lance has found someone in this pass. */
    public boolean hasPierced() {
        return pierced;
    }

    public boolean isLanceSpent() {
        return lanceSpent;
    }

    /** For one that was spent when the world was saved. */
    public void setLanceSpent(boolean spent) {
        lanceSpent = spent;
    }

    public int chargesRidden() {
        return charges;
    }

    /** For a horse that was already tired when the world was saved. */
    public void setChargesRidden(int ridden) {
        charges = Math.max(0, Math.min(MAX_CHARGES, ridden));
    }

    /** Whether this horse will never charge again, however many lances there are. */
    public boolean isSpent() {
        return charges >= MAX_CHARGES;
    }

    /** Whether the hand is on its way from the broken shaft to the sword. */
    public boolean isDrawing(long now) {
        return now - shatteredAt < WeaponBeat.SWORD_DRAW.duration();
    }

    /** From the visor until it is through on the other side. */
    public boolean isCommitted() {
        return switch (stage) {
            case VISOR, TROT, GALLOP, IMPACT, BREAKTHROUGH, HALTED -> true;
            case IDLE, FORM, REFORM -> false;
        };
    }

    /** How fast the horse should be by now, in blocks per tick. Whoever strikes early goes on gathering speed; nothing leaps. */
    public double paceWanted(long now) {
        long age = stageAge(now);
        return switch (stage) {
            case TROT -> TROT_SPEED * Math.min(1.0, (age + 1.0) / TROT_TICKS);
            case GALLOP, IMPACT, BREAKTHROUGH ->
                    TROT_SPEED + (TOP_SPEED - TROT_SPEED) * smooth((double) (now - gallopAt) / GALLOP_RAMP);
            case REFORM -> TROT_SPEED;
            case IDLE, FORM, VISOR, HALTED -> 0.0;
        };
    }

    /** Degrees per tick a horse can turn at this speed. */
    public static double turnRate(double speed) {
        double share = speed > 0.0 ? Math.min(1.0, speed / TOP_SPEED) : 0.0;
        return TURN_AT_REST + (TURN_AT_TOP - TURN_AT_REST) * share;
    }

    /** Whether a horse this fast throws over whoever stands in its way, and a lance on it does more than push. */
    public static boolean tramples(double speed) {
        return speed >= PIERCING_SPEED;
    }

    /** What the horse itself does to someone it runs into at this speed, a lance or none. */
    public static float trampleDamage(double speed, boolean shield) {
        float most = shield ? TRAMPLE_SHIELD_DAMAGE : TRAMPLE_DAMAGE;
        return tramples(speed) ? (float) (most * Math.min(1.0, speed / TOP_SPEED)) : 0.0f;
    }

    /**
     * Whether a sweep to this side finds someone.
     *
     * @param side   see {@link WeaponBeat#side}
     * @param along  how far ahead of the rider they are, less than 0 if behind
     * @param beside how far to the right, less than 0 if to the left
     * @param wide   how much of them there is beyond the width of a man
     */
    public static boolean isSwept(int side, double along, double beside, double wide) {
        double out = beside * side;
        double reach = SWEEP_REACH + Math.max(0.0, wide);
        return side != 0 && out >= -ACROSS && along * along + beside * beside <= reach * reach
                && Math.toDegrees(Math.atan2(Math.max(0.0, out), along)) <= WeaponBeat.sweepTo(side).halfArc();
    }

    /**
     * To which side the lance goes: where more of them are. If there are as many on both, to that of the one the charge
     * is for.
     *
     * @param right      how many the sweep would find on the right
     * @param markBeside how far to the right the one the charge is for is, or was last
     * @return 1 for the right, -1 for the left
     */
    public static int sweepSide(int right, int left, double markBeside) {
        return right != left ? right > left ? 1 : -1 : markBeside >= 0.0 ? 1 : -1;
    }

    /** What the lance does to someone it reaches like this. What the horse does comes on top, see {@link #trampleDamage}. */
    public static float damageOf(Contact contact, double speed) {
        return switch (contact) {
            case IMPALE -> lanceDamage(speed);
            case SWEEP -> lanceDamage(speed) * SWEEP_SHARE;
            case NONE, KNOCK_DOWN, HALTED -> 0.0f;
        };
    }

    /**
     * What the shaft does to someone whom the rider only passes: between two charges, on the way around or away. As hard
     * as in a charge at the same speed; slower than that there is still the arm behind it.
     */
    public static float passingDamage(double speed) {
        float share = (float) Math.max(0.0, Math.min(1.0, speed / TOP_SPEED));
        return Math.max(PASSING_LEAST, LANCE_DAMAGE * SWEEP_SHARE * share);
    }

    /**
     * To which side a passing blow goes at someone, or 0 if the shaft does not find them.
     *
     * @param along  how far ahead of the rider they will be when it lands
     * @param beside how far to the right
     */
    public static int passingSide(double along, double beside, double wide) {
        int side = beside >= 0.0 ? 1 : -1;
        double reach = PASSING_REACH + Math.max(0.0, wide);
        return along * along + beside * beside <= reach * reach && isSwept(side, along, beside, wide) ? side : 0;
    }

    /** What a full thrust does at this speed. Only the speed counts. */
    public static float lanceDamage(double speed) {
        return tramples(speed) ? (float) (LANCE_DAMAGE * Math.min(1.0, speed / TOP_SPEED)) : 0.0f;
    }

    /**
     * Whether a halberd that stands stops someone who comes from there.
     *
     * @param facingX where the halberdier faces, any length
     * @param toX     from the halberdier to the horse
     */
    public static boolean isBracedAgainst(boolean set, double facingX, double facingZ, double toX, double toZ) {
        double f = Math.sqrt(facingX * facingX + facingZ * facingZ);
        double t = Math.sqrt(toX * toX + toZ * toZ);
        if (!set || f < 1e-6 || t < 1e-6) {
            return false;
        }
        return (facingX * toX + facingZ * toZ) / (f * t) >= Math.cos(Math.toRadians(BRACE_HALF_ANGLE)) - 1e-9;
    }

    private static double smooth(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }
}
