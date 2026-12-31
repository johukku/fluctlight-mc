package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CavalryOrbit;
import com.fluctlight.mc.core.legion.CavalryPosture;
import com.fluctlight.mc.core.legion.FocusChoice;
import com.fluctlight.mc.core.legion.ForceBalance;
import com.fluctlight.mc.core.legion.FormationDoctrine;
import com.fluctlight.mc.core.legion.FormationLayout;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.LineStandoff;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.RingLayout;
import com.fluctlight.mc.core.legion.VolleyDrill;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntToDoubleFunction;
import java.util.function.ToDoubleFunction;

/**
 * Where each soldier of one squad stands: the wall of shields across the way to the enemy, the halberds between and
 * behind them, the shooters behind those, the great blades on the wings, the riders beside each other, and the one beat
 * they all keep. Everyone reports for itself and reads off its own place; whoever falls silent has left the line. How
 * close they stand and how far anyone may leave it is a matter of the {@link FormationDoctrine}.
 *
 * The line turns as a whole and never faster than its ends can walk. It goes toward an enemy on foot, and toward none on
 * a horse: those come by themselves. How near it goes is told in {@link LineStandoff}: in the end all the way.
 *
 * It also knows how many of them there are against how many, see {@link ForceBalance}. Black iron closes into a ring
 * when it is the stronger side, and picks off whoever has strayed when it is the weaker one; for the white riders it
 * keeps the circle on which they ride around the enemy, and the place at which all of them strike.
 */
final class LegionLine {
    static final double STIRRUP = 1.9;
    /** Riders farther apart than this do not wait for each other. */
    static final double RIDERS_WITHIN = 12.0;
    private static final double MARCH = 2.4;
    /** The slowest one sets the pace, but nobody waits longer than this for someone who does not come. */
    private static final long WAITS_FOR_SLOWEST = 80L;
    /** A line whose people are this far from it is drawn up anew where they are. */
    private static final double SCATTERED = 6.0;
    private static final long REDRESS = 20L;
    /** With horses on their way there is no time for that. */
    private static final long REDRESS_IN_HASTE = 5L;
    /** Degrees per tick: those on the outside walk that fast without falling behind. */
    private static final double TURN = 2.0;
    /** Hooves are heard from here. */
    private static final double HEARS = 32.0;
    /** A horse that will pass the end of the line this close is still an affair of the line. */
    private static final double PASSES_WITHIN = 6.0;
    /** So long after the last word of a halberd that stands the line stays as it is. */
    private static final long HEDGE_STANDS = 3L;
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
            sortBy(m -> m.getX() * rightX + m.getZ() * rightZ);
        }

        /** The same in a ring. Whoever stands near the first place is the first, a little to either side of it. */
        void sortAround(double x, double z, double first) {
            double before = first - Math.PI / Math.max(1, count);
            sortBy(m -> {
                double angle = (Math.atan2(m.getZ() - z, m.getX() - x) - before) % (2.0 * Math.PI);
                return angle < 0.0 ? angle + 2.0 * Math.PI : angle;
            });
        }

        private void sortBy(ToDoubleFunction<Mob> key) {
            for (int i = 1; i < count; i++) {
                Mob m = who[i];
                long h = heardAt[i];
                boolean r = ready[i];
                double at = key.applyAsDouble(m);
                int j = i - 1;
                while (j >= 0 && key.applyAsDouble(who[j]) > at) {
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

    private FormationDoctrine doctrine = FormationDoctrine.DEFAULT;
    private final Row shields = new Row();
    private final Row halberds = new Row();
    private final Row bolts = new Row();
    private final Row reserves = new Row();
    private final Row riders = new Row();
    /** All who sit on a horse, whether they are in line for a charge or not. Nobody changes places here. */
    private final Row troop = new Row();
    private long heardAt;

    private ForceBalance balance = ForceBalance.EVEN;
    private boolean black;
    /** How many of its side were on a horse at the last count. */
    private int ownRiders;
    private long countAt = NEVER;
    /** Everyone on the other side, as of the last count. Some of them may have fallen since. */
    private final List<LivingEntity> foes = new ArrayList<>();
    private LivingEntity focus;
    private long focusAt = NEVER;

    private FormationLayout layout = new FormationLayout(doctrine.profile(), 0, 0, 0, 0, true);
    private RingLayout ring = new RingLayout(doctrine.profile(), 0, 0, 0, 0);
    /** Where the first place of the ring is. It does not turn with the enemy: it looks everywhere as it is. */
    private double ringFrom;
    private boolean drawnUp;
    /** Whether shields stand in front, or only shooters. */
    private boolean walled;
    private long joinedAt = NEVER;
    /** The middle of the front row, or of the ring. */
    private double x;
    private double z;
    private double faceX = 1.0;
    private double faceZ;
    private long dressAt;
    private long turnedAt = NEVER;

    // What was reported since the line was last dressed: where the enemies are, the near ones counting for more
    private double foesX;
    private double foesZ;
    private double foesWeight;
    private double onFootX;
    private double onFootZ;
    private double onFoot = Double.MAX_VALUE;

    /** Whether it was hand to hand when the line was last dressed. */
    private boolean locked;
    /** Since when it has stood still for a volley that is due, and since when for someone who is not in place yet. */
    private long haltsSince = NEVER;
    private long waitsSince = NEVER;

    /** Horses on their way here, as of the last dressing: how far the nearest one was. */
    private double hooves = Double.MAX_VALUE;
    private LegionConduct hedgeAgainst;
    private long hedgeAt = NEVER;

    private long knockedAt = NEVER;
    private Mob knocker;
    private long readySince = NEVER;

    private double startX;
    private double startZ;
    private double headingX = 1.0;
    private double headingZ;
    private long ridersDressAt;
    private long hornAt = NEVER;
    /** Where the riders strike, all of them. */
    private LivingEntity breach;
    private long breachAt = NEVER;

    // The circle on which they ride around the enemy
    private double roundX;
    private double roundZ;
    private double roundRadius = 18.0;
    private double roundAngle;
    private int roundWay = 1;
    private long roundAt = NEVER;
    private long roundLookAt = NEVER;
    private long roundTurnedAt = NEVER;

    LegionLine(long now) {
        heardAt = now;
    }

    boolean isDeserted(long now) {
        return now - heardAt > DESERTED;
    }

    FormationDoctrine doctrine() {
        return doctrine;
    }

    FormationDoctrine.Profile profile() {
        return doctrine.profile();
    }

    // ---- How many against how many --------------------------------------------------------------------

    ForceBalance balance() {
        return balance;
    }

    /** How the riders of this squad go about it. Black iron has no drill for horses: they go for whoever everyone goes for. */
    CavalryPosture posture() {
        return black ? CavalryPosture.SPEARHEAD_FOCUS : CavalryPosture.of(balance);
    }

    /** Everyone on the other side as of the last count, the fallen included. */
    List<LivingEntity> foes() {
        return foes;
    }

    private void count(LegionConduct who, long now) {
        if (now < countAt) {
            return;
        }
        countAt = now + ForceBalance.COUNT_EVERY;
        black = who.soldier.homeland() == NationId.ORDVARG;
        double sumX = 0.0;
        double sumZ = 0.0;
        int n = 0;
        for (Row row : new Row[]{shields, halberds, bolts, reserves, troop}) {
            for (int i = 0; i < row.count; i++) {
                sumX += row.who[i].getX();
                sumZ += row.who[i].getZ();
                n++;
            }
        }
        LegionField.Count count = LegionField.of((ServerLevel) who.soldier.level())
                .count(who, n == 0 ? who.soldier.getX() : sumX / n, n == 0 ? who.soldier.getZ() : sumZ / n, foes);
        ownRiders = count.riders();
        balance = ForceBalance.weigh(balance, count.own(), foes.size());
    }

    private static final long FOCUS_EVERY = 10L;

    /** The one enemy everybody deals with first, while the squad is the weaker side; null if there is none for this soldier. */
    LivingEntity focusFor(LegionConduct who, long now) {
        if (doctrine != FormationDoctrine.DEFEAT_IN_DETAIL) {
            focus = null;
            return null;
        }
        if (now >= focusAt || focus != null && !focus.isAlive()) {
            focusAt = now + FOCUS_EVERY;
            focus = pickFocus();
        }
        return focus != null && who.isFoe(focus) && !who.hasRefused(focus, now) ? focus : null;
    }

    private LivingEntity pickFocus() {
        List<LivingEntity> there = foes.stream().filter(f -> f.isAlive() && !f.isRemoved()).toList();
        double[] fx = new double[there.size()];
        double[] fz = new double[there.size()];
        boolean[] running = new boolean[there.size()];
        for (int i = 0; i < fx.length; i++) {
            fx[i] = there.get(i).getX();
            fz[i] = there.get(i).getZ();
            running[i] = LegionArms.isRunning(there.get(i));
        }
        int best = FocusChoice.pick(fx, fz, running, fx.length, x, z, there.indexOf(focus));
        return best < 0 ? null : there.get(best);
    }

    // ---- The rows -------------------------------------------------------------------------------------

    void reportShield(LegionConduct who, LivingEntity enemy, Vec3 at, long now) {
        report(shields, who, true, enemy, at, now);
    }

    void reportHalberd(LegionConduct who, LivingEntity enemy, Vec3 at, long now) {
        report(halberds, who, true, enemy, at, now);
    }

    void reportReserve(LegionConduct who, LivingEntity enemy, Vec3 at, long now) {
        report(reserves, who, true, enemy, at, now);
    }

    /** @param loaded whether it could shoot as soon as the shields are out of the way */
    void reportBolt(LegionConduct who, boolean loaded, LivingEntity enemy, Vec3 at, long now) {
        report(bolts, who, loaded, enemy, at, now);
        if (!bolts.isAnyoneReady()) {
            readySince = NEVER;
        } else if (readySince == NEVER) {
            readySince = now;
        }
    }

    private void report(Row row, LegionConduct who, boolean ready, LivingEntity enemy, Vec3 at, long now) {
        heardAt = now;
        count(who, now);
        boolean changed = row.report(who.soldier, ready, now);
        if (changed) {
            joinedAt = now;
        }
        double d = square(at.x - who.soldier.getX()) + square(at.z - who.soldier.getZ());
        double weight = 1.0 / (1.0 + d);
        foesX += at.x * weight;
        foesZ += at.z * weight;
        foesWeight += weight;
        if (d < onFoot && !(enemy.getVehicle() instanceof WarhorseEntity)) {
            onFoot = d;
            onFootX = at.x;
            onFootZ = at.z;
        }
        dress(changed, who, now);
    }

    /** No longer in the line: it has a banner to carry, or someone to look after. */
    void leave(Mob mob) {
        shields.remove(mob);
        halberds.remove(mob);
        bolts.remove(mob);
        reserves.remove(mob);
    }

    int shields() {
        return shields.count;
    }

    int bolts() {
        return bolts.count;
    }

    /** Whether there is a line to hold at all, and not one soldier who has only itself. */
    boolean isHeld() {
        return shields.count > 0 && shields.count + halberds.count + bolts.count + reserves.count > 1;
    }

    boolean isRing() {
        return doctrine == FormationDoctrine.RING_FORMATION;
    }

    /** Where someone looks who stands in this place: where the line does, or away from the middle of the ring. */
    double faceX(HerdTactics.Spot place) {
        double d = Math.hypot(place.x - x, place.z - z);
        return isRing() && d > 0.2 ? (place.x - x) / d : faceX;
    }

    double faceZ(HerdTactics.Spot place) {
        double d = Math.hypot(place.x - x, place.z - z);
        return isRing() && d > 0.2 ? (place.z - z) / d : faceZ;
    }

    /** The middle of the ring, where the banner belongs. False if there is no ring. */
    boolean middle(HerdTactics.Spot out) {
        out.x = x;
        out.z = z;
        return drawnUp && isRing();
    }

    /** Where the line looks. */
    double faceX() {
        return faceX;
    }

    double faceZ() {
        return faceZ;
    }

    private void dress(boolean changed, LegionConduct who, long now) {
        if (now - knockedAt < VolleyDrill.CLOSES_AT + 4L || isHedgeUp(now) || now < dressAt && !changed) {
            return; // nobody changes places while bolts are flying, or with a horse upon them
        }
        shields.dismissTheSilent(now);
        halberds.dismissTheSilent(now);
        bolts.dismissTheSilent(now);
        reserves.dismissTheSilent(now);
        Row front = shields.count > 0 ? shields : bolts;
        if (front.count == 0) {
            drawnUp = false;
            forgetFoes();
            return;
        }
        FormationDoctrine wanted = black ? FormationDoctrine.against(balance, shields.count) : FormationDoctrine.DEFAULT;
        if (wanted != doctrine) {
            drawnUp &= !isRing() && wanted != FormationDoctrine.RING_FORMATION;
            doctrine = wanted;
        }
        layout = new FormationLayout(profile(), shields.count, halberds.count, bolts.count, reserves.count, opens());
        if (isRing()) {
            closeRing(who, now);
            return;
        }
        double meanX = front.meanX();
        double meanZ = front.meanZ();
        if (walled != (front == shields) || square(meanX - x) + square(meanZ - z) > SCATTERED * SCATTERED) {
            walled = front == shields;
            drawnUp = false;
        }
        if (!drawnUp) {
            x = meanX;
            z = meanZ;
        }
        LegionConduct rider = listen(who);
        dressAt = now + (rider == null ? REDRESS : REDRESS_IN_HASTE);
        WarhorseEntity steed = rider == null ? null : rider.soldier.steed();
        if (steed != null) {
            turn(steed.getX(), steed.getZ(), now);
        } else if (doctrine != FormationDoctrine.DEFEAT_IN_DETAIL || !turnToTheMost(now)) {
            turn(foesX / foesWeight, foesZ / foesWeight, now);
        }
        advance(front, rider != null, now);
        forgetFoes();
        drawnUp = true;
        shields.sortAlong(rightX(), rightZ());
        halberds.sortAlong(rightX(), rightZ());
        bolts.sortAlong(rightX(), rightZ());
        reserves.sortAlong(rightX(), rightZ());
    }

    /** The wall looks where most of them are; the one who has strayed is the business of the others. */
    private boolean turnToTheMost(long now) {
        double sumX = 0.0;
        double sumZ = 0.0;
        int n = 0;
        for (LivingEntity foe : foes) {
            if (foe.isAlive() && foe != focus) {
                sumX += foe.getX();
                sumZ += foe.getZ();
                n++;
            }
        }
        if (n > 0) {
            turn(sumX / n, sumZ / n, now);
        }
        return n > 0;
    }

    /** Around the middle of all of them. It opens nowhere, stays where it is while there are horses, and walks as a whole. */
    private void closeRing(LegionConduct who, long now) {
        int n = shields.count + halberds.count + bolts.count + reserves.count;
        double meanX = 0.0;
        double meanZ = 0.0;
        for (Row row : new Row[]{shields, halberds, bolts, reserves}) {
            if (row.count > 0) {
                meanX += row.meanX() * row.count / n;
                meanZ += row.meanZ() * row.count / n;
            }
        }
        walled = true;
        double foeX = foesX / foesWeight;
        double foeZ = foesZ / foesWeight;
        if (!drawnUp || square(meanX - x) + square(meanZ - z) > SCATTERED * SCATTERED) {
            x = meanX;
            z = meanZ;
            ringFrom = Math.atan2(foeZ - z, foeX - x);
            drawnUp = false;
        }
        ring = new RingLayout(profile(), shields.count, halberds.count, bolts.count, reserves.count);
        LegionConduct rider = listen(who);
        dressAt = now + (rider == null ? REDRESS : REDRESS_IN_HASTE);
        turnedAt = now;
        double dx = (rider == null ? foeX : rider.soldier.getX()) - x;
        double dz = (rider == null ? foeZ : rider.soldier.getZ()) - z;
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > 0.5) {
            faceX = dx / d;
            faceZ = dz / d;
        }
        locked = false;
        if (onFoot != Double.MAX_VALUE) {
            dx = onFootX - x;
            dz = onFootZ - z;
            d = Math.sqrt(dx * dx + dz * dz);
            double before = d - ring.shieldRadius();
            locked = before <= LineStandoff.LOCKED_WITHIN;
            double step = !drawnUp || rider != null || !mayGoOn(isClosed(), now) ? 0.0
                    : Math.min(MARCH, before - LineStandoff.keep(black, true, bolts.count > 0, ownRiders, before));
            if (step > 0.3) {
                x += dx / d * step;
                z += dz / d * step;
            }
        }
        forgetFoes();
        drawnUp = true;
        sortAround(shields, ring::shieldAngle);
        sortAround(halberds, ring::halberdAngle);
        sortAround(bolts, ring::shooterAngle);
        sortAround(reserves, ring::reserveAngle);
    }

    private void sortAround(Row row, IntToDoubleFunction angle) {
        if (row.count > 1) {
            row.sortAround(x, z, ringFrom + angle.applyAsDouble(0));
        }
    }

    /** The slowest one sets the pace here, too. */
    private boolean isClosed() {
        for (int i = 0; i < shields.count; i++) {
            double angle = ringFrom + ring.shieldAngle(i);
            if (square(shields.who[i].getX() - x - Math.cos(angle) * ring.shieldRadius())
                    + square(shields.who[i].getZ() - z - Math.sin(angle) * ring.shieldRadius()) > 3.0 * 3.0) {
                return false;
            }
        }
        return true;
    }

    private void forgetFoes() {
        foesX = foesZ = foesWeight = 0.0;
        onFoot = Double.MAX_VALUE;
    }

    /** Only tower shields make way for a volley. Bows shoot from beside the wall. */
    private boolean opens() {
        return doctrine != FormationDoctrine.DEFEAT_IN_DETAIL && hasTowerShields();
    }

    /** Whether the shooters shoot in volleys, on the knock of the shields. In a ring, after one who has strayed, or once the wall is at blows, everyone shoots when it can. */
    boolean isVolleyDrill() {
        return !isRing() && doctrine != FormationDoctrine.DEFEAT_IN_DETAIL && !(locked && shields.count > 0);
    }

    private boolean hasTowerShields() {
        return shields.count == 0 || shields.who[0] instanceof RetainerEntity first && first.legionClass() == LegionClass.OBSIDIAN_VANGUARD;
    }

    /** The nearest horse that is ridden at this line, or is about to be. Null if there is none. */
    private LegionConduct listen(LegionConduct who) {
        LegionConduct nearest = null;
        hooves = Double.MAX_VALUE;
        for (LegionConduct c : LegionField.of((ServerLevel) who.soldier.level()).chargers()) {
            WarhorseEntity steed = c.soldier.steed();
            double d = Math.hypot(steed.getX() - x, steed.getZ() - z);
            if (d < HEARS && d < hooves && c.soldier.chargeStage() != CavalryCharge.Stage.HALTED && who.isFoe(c.soldier)
                    && isRiddenAtLine(steed, PASSES_WITHIN)) {
                hooves = d;
                nearest = c;
            }
        }
        return nearest;
    }

    /** Whether this horse, going on as it does, meets the line or passes its ends no farther away than this. */
    boolean isRiddenAtLine(WarhorseEntity steed, double aside) {
        double yaw = Math.toRadians(steed.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        double dx = x - steed.getX();
        double dz = z - steed.getZ();
        double half = isRing() ? ring.shieldRadius() : layout.halfFront();
        return dx * fx + dz * fz > 0.0 && Math.abs(fx * dz - fz * dx) < half + aside;
    }

    /** All of them at once, around the middle of the formation, and no faster than its ends can follow. */
    private void turn(double toX, double toZ, long now) {
        double back = drawnUp ? layout.depth() / 2.0 : 0.0;
        double middleX = x - faceX * back;
        double middleZ = z - faceZ * back;
        double dx = toX - middleX;
        double dz = toZ - middleZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double most = drawnUp ? Math.toRadians(TURN * Math.min(now - turnedAt, REDRESS)) : Math.PI;
        turnedAt = now;
        if (distance <= 0.5) {
            return;
        }
        double by = Mth.clamp(Math.atan2(faceX * dz - faceZ * dx, faceX * dx + faceZ * dz), -most, most);
        double cos = Math.cos(by);
        double sin = Math.sin(by);
        double was = faceX;
        faceX = was * cos - faceZ * sin;
        faceZ = was * sin + faceZ * cos;
        x = middleX + faceX * back;
        z = middleZ + faceZ * back;
    }

    /** Toward the nearest enemy on foot, step by step. */
    private void advance(Row front, boolean charged, long now) {
        double dx = onFootX - x;
        double dz = onFootZ - z;
        double distance = onFoot == Double.MAX_VALUE ? 0.0 : Math.sqrt(dx * dx + dz * dz);
        locked = onFoot != Double.MAX_VALUE && distance <= LineStandoff.LOCKED_WITHIN;
        if (!drawnUp && front == shields && bolts.count > 0) {
            // In front of the shooters, wherever the shields have been until now
            double ahead = Math.max(0.0, (bolts.meanX() - x) * faceX + (bolts.meanZ() - z) * faceZ + profile().shooterRowOffset());
            if (onFoot != Double.MAX_VALUE) {
                ahead = Math.min(ahead, Math.max(0.0, distance - LineStandoff.AT_ARMS));
            }
            x += faceX * ahead;
            z += faceZ * ahead;
        } else if (drawnUp && !charged && dx * faceX + dz * faceZ > 0.0 && mayGoOn(isDressed(front), now)
                && !huntsStray() && !haltsForVolley(distance, now)) {
            double step = Math.min(MARCH, distance - LineStandoff.keep(black, front == shields, bolts.count > 0, ownRiders, distance));
            if (step > 0.3) {
                x += dx / distance * step;
                z += dz / distance * step;
            }
        }
    }

    /** Whether everyone is in place, or those who are not have been waited for long enough. */
    private boolean mayGoOn(boolean inPlace, long now) {
        if (inPlace) {
            waitsSince = NEVER;
            return true;
        }
        if (waitsSince == NEVER) {
            waitsSince = now;
        }
        if (now - waitsSince < WAITS_FOR_SLOWEST) {
            return false;
        }
        waitsSince = now;
        return true;
    }

    /** One of them has strayed so near that the others deal with them from here: until that is done the wall stays. */
    private boolean huntsStray() {
        if (doctrine != FormationDoctrine.DEFEAT_IN_DETAIL || focus == null || !focus.isAlive() || focus.getVehicle() instanceof WarhorseEntity
                || Math.hypot(focus.getX() - x, focus.getZ() - z) > profile().reserveLeashRadius() + STRAY_REACHED) {
            return false;
        }
        for (LivingEntity foe : foes) {
            if (foe != focus && foe.isAlive() && foe.distanceToSqr(focus) < STRAYED * STRAYED) {
                return false;
            }
        }
        return true;
    }

    /** This far from every friend someone is a stray, and this much farther than their leash the hunters strike. */
    private static final double STRAYED = 5.0;
    private static final double STRAY_REACHED = 4.0;

    /** On the way in the crossbows still have their turn: the line stands for a moment when a volley is due, and then goes on. */
    private boolean haltsForVolley(double distance, long now) {
        if (!black || bolts.count == 0 || shields.count == 0 || !isVolleyDrill() || !LineStandoff.isWithinVolley(distance)
                || !profile().isVolleyDue(drillAge(now))) {
            haltsSince = NEVER;
            return false;
        }
        if (haltsSince == NEVER) {
            haltsSince = now;
        }
        return now - haltsSince < LineStandoff.HALTS_FOR;
    }

    /** Whether it is hand to hand, with no horses about: nobody hangs back at the edge of their place any more. */
    boolean isPressing(long now) {
        return locked && !hearsHooves() && !isHedgeUp(now);
    }

    /** The slowest one sets the pace. */
    private boolean isDressed(Row row) {
        for (int i = 0; i < row.count; i++) {
            double side = row == shields ? layout.shieldSide(i) : layout.shooterSide(i);
            if (square(row.who[i].getX() - x - rightX() * side) + square(row.who[i].getZ() - z - rightZ() * side) > 3.0 * 3.0) {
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

    private boolean place(double side, double back, HerdTactics.Spot out) {
        out.x = x + rightX() * side - faceX * back;
        out.z = z + rightZ() * side - faceZ * back;
        return true;
    }

    private boolean around(double radius, double angle, HerdTactics.Spot out) {
        out.x = x + Math.cos(ringFrom + angle) * radius;
        out.z = z + Math.sin(ringFrom + angle) * radius;
        return true;
    }

    /** @return false if it has no place in the wall */
    boolean shieldPlace(Mob mob, HerdTactics.Spot out) {
        int i = shields.indexOf(mob);
        return isPlaced(i, layout.shields()) && isRing() ? around(ring.shieldRadius(), ring.shieldAngle(i), out)
                : isPlaced(i, layout.shields()) && place(layout.shieldSide(i), 0.0, out);
    }

    /** @return false if there is no wall for it to stand behind */
    boolean halberdPlace(Mob mob, HerdTactics.Spot out) {
        int i = halberds.indexOf(mob);
        return isPlaced(i, layout.halberds()) && isRing() ? around(ring.halberdRadius(), ring.halberdAngle(i), out)
                : isPlaced(i, layout.halberds()) && shields.count > 0 && place(layout.halberdSide(i), profile().halberdRowOffset(), out);
    }

    boolean boltPlace(Mob mob, HerdTactics.Spot out) {
        return boltPlace(mob, 0, out);
    }

    /** @param lean in a ring, half as many places to the side as this: from there it may see past the one in front of it */
    boolean boltPlace(Mob mob, int lean, HerdTactics.Spot out) {
        int i = bolts.indexOf(mob);
        return isPlaced(i, layout.shooters()) && isRing()
                ? around(ring.innerRadius(), ring.shooterAngle(i) + lean * Math.PI / Math.max(1, ring.posts()), out)
                : isPlaced(i, layout.shooters()) && place(layout.shooterSide(i), shields.count == 0 ? 0.0 : profile().shooterRowOffset(), out);
    }

    /** @return false if there is no wall for it to stand beside */
    boolean reservePlace(Mob mob, HerdTactics.Spot out) {
        int i = reserves.indexOf(mob);
        return isPlaced(i, layout.reserves()) && isRing() ? around(ring.innerRadius(), ring.reserveAngle(i), out)
                : isPlaced(i, layout.reserves()) && shields.count > 0 && place(layout.reserveSide(i), profile().halberdRowOffset(), out);
    }

    /** Whoever came while nobody could change places waits for the next dressing. */
    private boolean isPlaced(int i, int places) {
        return drawnUp && i >= 0 && i < places;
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

    // ---- Against horses -------------------------------------------------------------------------------

    /**
     * Whether someone in this place of a ring stands on the side from which the horse comes: all of those set their
     * points against it, and the others keep the back free.
     */
    boolean isOnItsSide(HerdTactics.Spot place, WarhorseEntity steed) {
        double dx = steed.getX() - x;
        double dz = steed.getZ() - z;
        double d = Math.max(1.0e-3, Math.sqrt(dx * dx + dz * dz));
        return (faceX(place) * dx + faceZ(place) * dz) / d >= ITS_SIDE;
    }

    private static final double ITS_SIDE = Math.cos(Math.toRadians(110.0));

    /** Whether horses were on their way here when the line was last dressed. */
    boolean hearsHooves() {
        return hooves < HEARS;
    }

    /** One halberd goes down, or still stands. All the others follow it, and the line stays where it is. */
    void keepHedge(LegionConduct against, long now) {
        hedgeAgainst = against;
        hedgeAt = now;
    }

    boolean isHedgeUp(long now) {
        return now - hedgeAt <= HEDGE_STANDS;
    }

    /** Against whom the hedge goes down; null if nobody has called for it. */
    LegionConduct hedgeAgainst(long now) {
        return isHedgeUp(now) && hedgeAgainst != null && hedgeAgainst.isCharging() ? hedgeAgainst : null;
    }

    // ---- The drill ------------------------------------------------------------------------------------

    /**
     * Whether everything is in place for the next volley. Not everyone has to be: the slow ones miss this one. But while
     * soldiers still fall in there is none, for they could not take their places; and a wall that would still be open when
     * the horses are here stays shut.
     */
    boolean isDrillDue(long now) {
        return isVolleyDrill() && profile().isVolleyDue(drillAge(now)) && drawnUp && bolts.count > 0 && now - joinedAt >= REDRESS
                && !isHedgeUp(now) && !profile().bracesAt(hooves - CavalryCharge.TOP_SPEED * REDRESS_IN_HASTE)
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

    /** Everyone on a horse, in every tick in which it fights: also between two charges, and in the middle of one. */
    void rideWith(LegionConduct who, long now) {
        heardAt = now;
        troop.report(who.soldier, true, now);
        troop.dismissTheSilent(now);
        count(who, now);
    }

    int troop() {
        return troop.count;
    }

    int troopPlace(Mob mob) {
        return Math.max(0, troop.indexOf(mob));
    }

    private static final long BREACH_STANDS = 100L;

    /** Where the riders have agreed to strike. Null if that was a while ago, or there is nobody any more. */
    LivingEntity breach(long now) {
        return breach != null && breach.isAlive() && !breach.isRemoved() && now - breachAt <= BREACH_STANDS ? breach : null;
    }

    void agreeOn(LivingEntity where, long now) {
        breach = where;
        breachAt = now;
    }

    /** So close to each other enemies are one crowd, and are ridden around together. */
    private static final double CROWD = 12.0;
    private static final long LOOKS_ROUND = 10L;
    private static final long TURNS_ABOUT_AGAIN = 40L;

    /** Lets the circle go on, once a tick, and looks now and then whether it is still around the enemy. */
    void rideRound(LivingEntity foe, long now) {
        if (now >= roundLookAt) {
            roundLookAt = now + LOOKS_ROUND;
            double sumX = 0.0;
            double sumZ = 0.0;
            int n = 0;
            for (LivingEntity f : foes) {
                if (f.isAlive() && f.distanceToSqr(foe) <= CROWD * CROWD) {
                    sumX += f.getX();
                    sumZ += f.getZ();
                    n++;
                }
            }
            roundX = n == 0 ? foe.getX() : sumX / n;
            roundZ = n == 0 ? foe.getZ() : sumZ / n;
            double spread = 0.0;
            for (LivingEntity f : foes) {
                if (f.isAlive() && f.distanceToSqr(foe) <= CROWD * CROWD) {
                    spread = Math.max(spread, Math.hypot(f.getX() - roundX, f.getZ() - roundZ));
                }
            }
            roundRadius = CavalryOrbit.radius(posture(), spread);
        }
        if (now - roundAt > SILENT) {
            roundAngle = troop.count == 0 ? 0.0 : Math.atan2(troop.meanZ() - roundZ, troop.meanX() - roundX);
        } else if (now > roundAt) {
            roundAngle = CavalryOrbit.wrap(roundAngle + roundWay * CavalryOrbit.turning(roundRadius) * (now - roundAt));
        }
        roundAt = now;
        if (posture() == CavalryPosture.CLUSTER_SKIRMISH && bolts.count > 0) {
            double from = CavalryOrbit.wrap(roundAngle - Math.atan2(bolts.meanZ() - roundZ, bolts.meanX() - roundX));
            if (Math.abs(from) > CavalryOrbit.BESIDE_THE_BOWS) {
                roundWay = from > 0.0 ? -1 : 1; // back to where the bows reach
            }
        }
    }

    /** Where this one rides now, on its way around. */
    void rein(Mob mob, double fromX, double fromZ, CavalryOrbit.Rein out) {
        double wanted = roundAngle + CavalryOrbit.offset(posture(), troopPlace(mob), troop.count, roundRadius);
        CavalryOrbit.steer(fromX - roundX, fromZ - roundZ, roundRadius, wanted, roundWay, out);
    }

    /** Whether this one is about where it should be on its way around. False as long as nobody rides around anyone. */
    boolean isRoundPlace(Mob mob, double fromX, double fromZ) {
        double wanted = roundAngle + CavalryOrbit.offset(posture(), troopPlace(mob), troop.count, roundRadius);
        return roundAt != NEVER && Math.abs(CavalryOrbit.wrap(wanted - Math.atan2(fromZ - roundZ, fromX - roundX))) <= ABOUT_THERE;
    }

    private static final double ABOUT_THERE = Math.toRadians(40.0);

    /** The middle of the riders, when they last drew up. */
    double startX() {
        return startX;
    }

    double startZ() {
        return startZ;
    }

    /** There is no way on: all of them the other way round. */
    void turnAbout(long now) {
        if (now - roundTurnedAt >= TURNS_ABOUT_AGAIN) {
            roundTurnedAt = now;
            roundWay = -roundWay;
        }
    }

    /** How many places to the right of the middle this one rides in the line of the riders; may be half a one. */
    double riderWing(Mob mob) {
        int i = riders.indexOf(mob);
        return i < 0 ? 0.0 : i - (riders.count - 1) / 2.0;
    }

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
