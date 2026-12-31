package com.fluctlight.mc.core.legion;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sixty against sixty on a flat field, to see whether the rules of the charge give a game worth playing. Everything
 * about the horse, the lance, the halberd and the blows comes from the real classes. What the rules leave open is
 * modelled as plainly as possible and the same for both sides: vanilla armor, shields that sometimes parry from the
 * front, and men who run when too many fall beside them. The order of the results means something, the digits do not.
 */
final class CavalrySkirmishSim {
    /** White is always 12 lancers and 48 shields, black is always 60 men. */
    enum Setup {
        FRONT_AGAINST_HALBERDS(12, 20, false),
        FLANK_AGAINST_HALBERDS(12, 20, true),
        FRONT_WITHOUT_HALBERDS(12, 0, false),
        /** For comparison: the same field and the same halberds, but the riders stayed at home and nobody replaces them. */
        NO_HORSES(0, 20, false);

        final int riders;
        final int halberds;
        final boolean flank;

        Setup(int riders, int halberds, boolean flank) {
            this.riders = riders;
            this.halberds = halberds;
            this.flank = flank;
        }
    }

    /** Sums over all trials. */
    static final class Tally {
        int trials;
        int whiteWins;
        int impaled;
        int swept;
        int thrownDown;
        int halted;
        int fallenWhite;
        int fallenBlack;
        int mostChargesOfOneHorse;
        int mostImpaledInOneCharge;

        @Override
        public String toString() {
            double n = trials;
            return String.format("white wins %d/%d, per battle: impaled %.1f, swept %.1f, thrown down %.1f, halted %.1f, fallen %.1f / %.1f",
                    whiteWins, trials, impaled / n, swept / n, thrownDown / n, halted / n, fallenWhite / n, fallenBlack / n);
        }
    }

    private static final int SIDE = 60;
    private static final int SHIELDS = 48;
    private static final int LONGEST = 2400;
    /** A side that has less than this left has lost the field. */
    private static final int BEATEN = SIDE / 4;

    private static final double MARCH = 0.20;
    private static final double SPACING = 1.5;
    private static final double SIGHT_HALF_ANGLE = 70.0;
    private static final double TURN_ON_FOOT = 12.0;
    private static final long LIES = 40L;
    private static final double PARRY = 0.4;
    private static final double NEIGHBOURHOOD = 5.0;

    private final Random random;
    private final Setup setup;
    private final Tally tally;
    private final List<Fighter> white = new ArrayList<>();
    private final List<Fighter> black = new ArrayList<>();
    private final List<Fighter> riders = new ArrayList<>();
    private long now;

    private static final class Fighter {
        final LegionClass arm;
        final List<Fighter> friends;
        final List<Fighter> foes;
        double x;
        double z;
        /** Where it faces. */
        double fx;
        double fz;
        double health = LegionClass.HEALTH;
        double courage;
        boolean gone;
        boolean fallen;
        long liesUntil;
        WeaponBeat beat = WeaponBeat.NONE;
        long beatAt;
        long readyAt;
        long looksAt;
        Fighter foe;
        Fighter crowding;
        /** Sees a horse coming and has no eyes for anything else. */
        boolean alarmed;

        CavalryCharge charge;
        double speed;
        boolean fightsWithSword;
        int impaledNow;

        Fighter(LegionClass arm, List<Fighter> friends, List<Fighter> foes, double x, double z, double fx, double fz) {
            this.arm = arm;
            this.friends = friends;
            this.foes = foes;
            this.x = x;
            this.z = z;
            this.fx = fx;
            this.fz = fz;
        }

        boolean rides() {
            return charge != null && !fightsWithSword;
        }
    }

    private CavalrySkirmishSim(Setup setup, long seed, Tally tally) {
        this.setup = setup;
        this.random = new Random(seed);
        this.tally = tally;
        // Black stands in three ranks along x and looks toward -z. The halberds are the front rank.
        for (int i = 0; i < SIDE; i++) {
            int file = i % 20;
            int rank = i / 20;
            add(black, white, i < setup.halberds ? LegionClass.IRONGATE_HALBERDIER : LegionClass.OBSIDIAN_VANGUARD,
                    (file - 9.5) * SPACING, rank * SPACING, 0.0, -1.0);
        }
        double whiteFront = setup.flank || setup.riders == 0 ? -24.0 : -52.0;
        for (int i = 0; i < SHIELDS; i++) {
            add(white, black, LegionClass.VIGIL_SHIELD, (i % 16 - 7.5) * SPACING, whiteFront - (i / 16) * SPACING, 0.0, 1.0);
        }
        for (int i = 0; i < setup.riders; i++) {
            Fighter rider = setup.flank
                    ? add(white, black, LegionClass.LAMPBEARER_LANCER, -58.0 - (i / 3) * 4.0, 1.5 + (i % 3 - 1) * 1.9, 1.0, 0.0)
                    : add(white, black, LegionClass.LAMPBEARER_LANCER, (i - 5.5) * 1.9, -42.0, 0.0, 1.0);
            rider.charge = new CavalryCharge();
            riders.add(rider);
        }
    }

    static Tally run(Setup setup, int trials, long seed) {
        Tally tally = new Tally();
        for (int i = 0; i < trials; i++) {
            tally.trials++;
            if (new CavalrySkirmishSim(setup, seed * 31L + i, tally).fight()) {
                tally.whiteWins++;
            }
        }
        return tally;
    }

    private Fighter add(List<Fighter> own, List<Fighter> foes, LegionClass arm, double x, double z, double fx, double fz) {
        Fighter f = new Fighter(arm, own, foes, x + (random.nextDouble() - 0.5) * 0.3, z + (random.nextDouble() - 0.5) * 0.3, fx, fz);
        f.courage = 0.7 + random.nextDouble() * 0.6;
        f.looksAt = random.nextInt(10);
        own.add(f);
        return f;
    }

    /** Whether white holds the field. */
    private boolean fight() {
        for (now = 0; now < LONGEST; now++) {
            for (Fighter f : black) {
                braceOrStand(f);
            }
            boolean inLine = true;
            for (Fighter r : riders) {
                inLine &= r.gone || r.fightsWithSword || r.charge.stage() != CavalryCharge.Stage.REFORM && r.charge.stage() != CavalryCharge.Stage.HALTED;
            }
            for (Fighter r : riders) {
                if (!r.gone && r.rides()) {
                    ride(r, inLine);
                }
            }
            // Neither side always strikes first.
            for (int i = 0; i < SIDE; i++) {
                int k = (now & 1L) == 0L ? i : SIDE - 1 - i;
                if (k < white.size()) {
                    onFoot(white.get(k));
                }
                onFoot(black.get(k));
            }
            int whiteLeft = left(white);
            int blackLeft = left(black);
            if (whiteLeft < BEATEN || blackLeft < BEATEN) {
                return whiteLeft >= blackLeft;
            }
        }
        return left(white) > left(black);
    }

    private static int left(List<Fighter> side) {
        int n = 0;
        for (Fighter f : side) {
            if (!f.gone) {
                n++;
            }
        }
        return n;
    }

    // ---- the halberd ----

    /** When a horse comes, it no longer thrusts: it turns there and stands. It only sees what is in front of it, and cannot turn once it stands. */
    private void braceOrStand(Fighter f) {
        f.alarmed = false;
        if (f.arm != LegionClass.IRONGATE_HALBERDIER || f.gone || now < f.liesUntil) {
            return;
        }
        boolean braced = f.beat == WeaponBeat.HALBERD_BRACE;
        if (!braced && !f.beat.isOver(now - f.beatAt)) {
            return;
        }
        Fighter horse = null;
        double nearest = CavalryCharge.BRACE_RANGE * CavalryCharge.BRACE_RANGE;
        for (Fighter r : riders) {
            if (r.gone || !r.rides() || !isRidingDown(r)) {
                continue;
            }
            double dx = r.x - f.x;
            double dz = r.z - f.z;
            double d = dx * dx + dz * dz;
            if (d < nearest && r.fx * dx + r.fz * dz < 0.0 && isWithin(f, dx, dz, SIGHT_HALF_ANGLE)) {
                nearest = d;
                horse = r;
            }
        }
        f.alarmed = horse != null;
        if (horse != null && !braced) {
            turn(f, horse.x - f.x, horse.z - f.z, TURN_ON_FOOT);
            if (isWithin(f, horse.x - f.x, horse.z - f.z, 10.0)) {
                start(f, WeaponBeat.HALBERD_BRACE);
            }
        } else if (horse == null && braced) {
            start(f, WeaponBeat.NONE);
        }
    }

    private static boolean isRidingDown(Fighter r) {
        return switch (r.charge.stage()) {
            case TROT, GALLOP, IMPACT, BREAKTHROUGH -> true;
            default -> false;
        };
    }

    private boolean isSet(Fighter f) {
        return f.beat == WeaponBeat.HALBERD_BRACE && now - f.beatAt >= CavalryCharge.BRACE_SET && now >= f.liesUntil;
    }

    // ---- the horse ----

    private void ride(Fighter r, boolean inLine) {
        CavalryCharge charge = r.charge;
        Fighter near = null;
        double nearest = Double.MAX_VALUE;
        double sumX = 0.0;
        double sumZ = 0.0;
        int count = 0;
        boolean ahead = false;
        for (Fighter foe : r.foes) {
            if (foe.gone) {
                continue;
            }
            double dx = foe.x - r.x;
            double dz = foe.z - r.z;
            double d = dx * dx + dz * dz;
            sumX += dx;
            sumZ += dz;
            count++;
            ahead |= dx * r.fx + dz * r.fz > 0.0 && Math.abs(dx * r.fz - dz * r.fx) < 6.0;
            if (d < nearest) {
                nearest = d;
                near = foe;
            }
        }
        if (near == null) {
            return;
        }
        if (charge.stage() == CavalryCharge.Stage.IDLE) {
            if (charge.isSpent() || !hasLane(r, sumX / count, sumZ / count)) {
                r.fightsWithSword = true;
                return;
            }
            charge.begin(now);
        }
        CavalryCharge.Stage stage = charge.step(now, inLine, true, ahead, Math.sqrt(nearest));
        double turnRate = CavalryCharge.turnRate(r.speed);
        switch (stage) {
            case FORM, VISOR -> {
                if (charge.chargesRidden() > 0) { // the first time they are already drawn up
                    turn(r, sumX, sumZ, turnRate);
                }
                r.impaledNow = 0;
            }
            case TROT, GALLOP -> {
                Fighter mark = markAhead(r);
                if (mark != null) {
                    turn(r, mark.x - r.x, mark.z - r.z, turnRate);
                }
            }
            case REFORM -> {
                if (nearest < 32.0 * 32.0) {
                    turn(r, r.x - near.x, r.z - near.z, turnRate);
                } else {
                    turn(r, sumX, sumZ, turnRate);
                }
            }
            default -> {
            }
        }
        r.speed = stage == CavalryCharge.Stage.REFORM && nearest >= 32.0 * 32.0 ? 0.0 : charge.paceWanted(now);
        r.x += r.fx * r.speed;
        r.z += r.fz * r.speed;
        tally.mostChargesOfOneHorse = Math.max(tally.mostChargesOfOneHorse, charge.chargesRidden());
        if (isRidingDown(r)) {
            strike(r);
        }
    }

    private void strike(Fighter r) {
        double reach = LegionClass.IRONGATE_HALBERDIER.reach();
        for (Fighter foe : r.foes) {
            double dx = r.x - foe.x;
            double dz = r.z - foe.z;
            if (!foe.gone && isSet(foe) && dx * dx + dz * dz <= reach * reach && r.fx * dx + r.fz * dz < 0.0
                    && CavalryCharge.isBracedAgainst(true, foe.fx, foe.fz, dx, dz)
                    && r.charge.meet(now, r.speed, true) == CavalryCharge.Contact.HALTED) {
                tally.halted++;
                r.speed = 0.0;
                frighten(r, 0.02);
                return;
            }
        }
        for (Fighter foe : r.foes) {
            double dx = r.x - foe.x;
            double dz = r.z - foe.z;
            if (foe.gone || now < foe.liesUntil || dx * dx + dz * dz > CavalryCharge.KNOCK_RADIUS * CavalryCharge.KNOCK_RADIUS) {
                continue;
            }
            CavalryCharge.Contact contact = r.charge.meet(now, r.speed, false);
            if (contact == CavalryCharge.Contact.NONE) {
                return;
            }
            foe.liesUntil = now + LIES;
            start(foe, WeaponBeat.NONE);
            if (contact == CavalryCharge.Contact.IMPALE) {
                tally.impaled++;
                tally.mostImpaledInOneCharge = Math.max(tally.mostImpaledInOneCharge, ++r.impaledNow);
            } else if (contact == CavalryCharge.Contact.SWEEP) {
                tally.swept++;
            } else {
                tally.thrownDown++;
            }
            hurt(foe, CavalryCharge.damageOf(contact, r.speed));
            foe.courage -= 0.10;
            frighten(foe, 0.02);
        }
    }

    /** Own men between the horse and the enemy close the lane. */
    private static boolean hasLane(Fighter r, double toX, double toZ) {
        double far = Math.sqrt(toX * toX + toZ * toZ);
        for (Fighter friend : r.friends) {
            if (friend.gone || friend == r || friend.rides()) {
                continue;
            }
            double dx = friend.x - r.x;
            double dz = friend.z - r.z;
            double along = (dx * toX + dz * toZ) / far;
            if (along > 0.0 && along < far - 6.0 && Math.abs(dx * toZ - dz * toX) / far < 1.5) {
                return false;
            }
        }
        return true;
    }

    private static Fighter markAhead(Fighter r) {
        Fighter best = null;
        double nearest = 15.0 * 15.0;
        for (Fighter foe : r.foes) {
            double dx = foe.x - r.x;
            double dz = foe.z - r.z;
            double d = dx * dx + dz * dz;
            if (!foe.gone && d < nearest && isWithin(r, dx, dz, 20.0)) {
                nearest = d;
                best = foe;
            }
        }
        return best;
    }

    // ---- everyone who fights on foot, and riders who are left with the sword ----

    private void onFoot(Fighter f) {
        if (f.gone || f.rides() || now < f.liesUntil || f.alarmed) {
            return;
        }
        if (now >= f.looksAt || f.foe == null || f.foe.gone) {
            lookAround(f);
            f.looksAt = now + 10L;
        }
        Fighter foe = f.foe;
        if (foe == null) {
            return;
        }
        double dx = foe.x - f.x;
        double dz = foe.z - f.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        long age = now - f.beatAt;
        if (!f.beat.isOver(age)) {
            if (f.beat.isHitTick(age) && distance <= f.arm.reach() + 0.4 && isWithin(f, dx, dz, f.beat.halfArc())) {
                strikeWithHand(f, foe, dx, dz);
            }
            return;
        }
        turn(f, dx, dz, TURN_ON_FOOT);
        if (distance <= f.arm.reach()) {
            if (now >= f.readyAt && isWithin(f, dx, dz, 15.0)) {
                start(f, f.arm.blow());
                f.readyAt = now + f.beat.duration() + random.nextInt(9);
            }
            return;
        }
        boolean holdsTheLine = f.friends == black && distance > 9.0 && now < 600L;
        if (!holdsTheLine) {
            double pace = f.charge == null ? MARCH : CavalryCharge.TROT_SPEED;
            f.x += dx / distance * pace;
            f.z += dz / distance * pace;
            if (f.crowding != null) {
                double cx = f.x - f.crowding.x;
                double cz = f.z - f.crowding.z;
                double c = Math.sqrt(cx * cx + cz * cz);
                if (c > 1e-3 && c < 1.0) {
                    f.x += cx / c * 0.12;
                    f.z += cz / c * 0.12;
                }
            }
        }
    }

    private void lookAround(Fighter f) {
        double nearest = Double.MAX_VALUE;
        f.foe = null;
        for (Fighter foe : f.foes) {
            if (foe.gone) {
                continue;
            }
            double dx = foe.x - f.x;
            double dz = foe.z - f.z;
            double d = dx * dx + dz * dz;
            if (foe.rides() && d > 16.0 && foe.charge.stage() != CavalryCharge.Stage.HALTED) {
                d += 1.0e6; // nobody runs after a horse while there is anyone else; one that stands is another matter
            }
            if (d < nearest) {
                nearest = d;
                f.foe = foe;
            }
        }
        nearest = 4.0;
        f.crowding = null;
        for (Fighter friend : f.friends) {
            if (friend.gone || friend == f) {
                continue;
            }
            double dx = friend.x - f.x;
            double dz = friend.z - f.z;
            double d = dx * dx + dz * dz;
            if (d < nearest) {
                nearest = d;
                f.crowding = friend;
            }
        }
    }

    private void strikeWithHand(Fighter f, Fighter foe, double dx, double dz) {
        boolean guards = foe.arm.carriesShield() && now >= foe.liesUntil && isWithin(foe, -dx, -dz, 60.0);
        if (guards && random.nextDouble() < PARRY) {
            return;
        }
        hurt(foe, f.arm == LegionClass.IRONGATE_HALBERDIER ? 7.0 : 6.0);
    }

    private void hurt(Fighter f, double damage) {
        if (f.gone) {
            return;
        }
        if (damage <= 0.0) {
            return;
        }
        // Vanilla armor without toughness.
        double kept = Math.max(LegionClass.ARMOR * 0.2, LegionClass.ARMOR - damage / 2.0) / 25.0;
        f.health -= damage * (1.0 - kept);
        if (f.health <= 0.0) {
            f.gone = true;
            f.fallen = true;
            if (f.friends == white) {
                tally.fallenWhite++;
            } else {
                tally.fallenBlack++;
            }
            frighten(f, 0.10);
        }
    }

    /** Those beside it saw what happened. */
    private static void frighten(Fighter f, double fear) {
        for (Fighter friend : f.friends) {
            double dx = friend.x - f.x;
            double dz = friend.z - f.z;
            if (!friend.gone && dx * dx + dz * dz < NEIGHBOURHOOD * NEIGHBOURHOOD) {
                friend.courage -= fear;
                if (friend.courage <= 0.0) {
                    friend.gone = true; // runs
                }
            }
        }
    }

    // ---- small things ----

    private void start(Fighter f, WeaponBeat beat) {
        f.beat = beat;
        f.beatAt = now;
    }

    private static boolean isWithin(Fighter f, double dx, double dz, double halfAngle) {
        double d = Math.sqrt(dx * dx + dz * dz);
        return d < 1e-6 || (f.fx * dx + f.fz * dz) / d >= Math.cos(Math.toRadians(halfAngle));
    }

    private static void turn(Fighter f, double dx, double dz, double most) {
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d < 1e-6) {
            return;
        }
        double cross = f.fx * dz - f.fz * dx;
        double dot = f.fx * dx + f.fz * dz;
        double by = Math.max(-Math.toRadians(most), Math.min(Math.toRadians(most), Math.atan2(cross, dot)));
        double c = Math.cos(by);
        double s = Math.sin(by);
        double x = f.fx * c - f.fz * s;
        f.fz = f.fx * s + f.fz * c;
        f.fx = x;
    }
}
