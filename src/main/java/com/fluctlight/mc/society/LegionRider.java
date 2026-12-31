package com.fluctlight.mc.society;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CavalryCharge.Contact;
import com.fluctlight.mc.core.legion.CavalryCharge.Stage;
import com.fluctlight.mc.core.legion.Deed;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.OrderRefusal;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModSounds;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * A lancer in the saddle: keeps the clock of its {@link CavalryCharge}, holds the reins, and finds out whom the lance and
 * the horse have reached. It strikes in passing and never stops for anyone: through them, clear of them on the other side,
 * around, together again, and back. Only if it is boxed in does it take the sword, and only until it has cut its way out.
 *
 * The horse has moved by the time its rider thinks: what is looked at is the way it came in this very tick, and the
 * reins are for the next one.
 */
final class LegionRider {
    private static final double TOO_CLOSE = 7.0;
    private static final double FARTHEST = 40.0;
    private static final double SWORD_WITHIN = 6.5;
    private static final long JOINING = 6L;
    private static final float FACING = 8.0f;
    private static final double IN_PLACE = 1.2;
    private static final long UNSEATED = 40L;
    private static final long UNLED = 3L;
    /** So far to the side of the way the point still finds someone. */
    private static final double LANCE_BESIDE = 1.5;
    /** Whoever is this far behind already is not worth the shaft. */
    private static final double SWEPT_BEHIND = 0.8;
    private static final double OTHER_WITHIN = 8.0;
    private static final double AVOIDS_POINT = 6.0;
    private static final long GAINS_FOR = 70L;
    /** The least it needs for a charge that pierces. */
    private static final double GAINS = 10.5;
    /** This far from the nearest enemy it feels free to turn around and come together with the others. */
    private static final double RALLIES_AT = 16.0;
    private static final double RIDE_OFF = 0.44;
    private static final double TURNS_ABOUT = 0.15;
    /** Ways out, as degrees from straight away from the enemy, in the order in which they are tried. */
    private static final float[] WAYS_OUT = {0.0f, 45.0f, -45.0f, 90.0f, -90.0f};
    /** Found no way out: it fights for so long before it looks again. */
    private static final long BOXED_IN = 30L;
    private static final double SWORD_PACE = 0.34;
    private static final long PASSES_FOR = 18L;
    private static final double BESIDE = 1.3;
    private static final long RELENTS_FOR = 60L;
    /** Pace on the way back to its own. */
    private static final double TURNS_BACK = 0.34;
    private static final long SCOUTS = 5L;
    /** So far to the side of the way someone still counts as standing before the lance. */
    private static final double OPPOSITE = 4.0;
    /** How tired its horse is, for the next time the world is opened. */
    private static final String TAG_CHARGES = "flickermark_charges";
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final LegionConduct self;
    private final RetainerEntity soldier;
    private final CavalryCharge charge = new CavalryCharge();
    private final HerdTactics.Spot spot = new HerdTactics.Spot();
    /** Whom the horse has thrown over, and whom the lance has struck, in this pass. Nobody gets either twice. */
    private final IntSet thrown = new IntOpenHashSet();
    private final IntSet struck = new IntOpenHashSet();

    private WarhorseEntity horse;
    /** The one the lance is meant for. */
    private LivingEntity mark;
    private long ledAt = NEVER;
    private boolean inLine;
    private boolean laneOpen = true;
    private boolean foesAhead;
    private double fromFoes;

    private long drawAt = NEVER;
    private long gainsUntil = NEVER;
    private int wayOut;
    private long boxedUntil = NEVER;
    private long passesUntil = NEVER;
    private int passSide = 1;
    private long relentedUntil = NEVER;
    private float veerYaw;
    private double veerPace;
    private long scoutAt;

    LegionRider(LegionConduct self) {
        this.self = self;
        soldier = self.soldier;
    }

    CavalryCharge charge() {
        return charge;
    }

    /** From the visor on, or with the sword among them. Standing in line everyone may still see who it is. */
    boolean hidesFace(long now) {
        return charge.isCommitted() || soldier.isLanceSpent() && self.menaceDistance(now) < TOO_CLOSE;
    }

    /** @return whether there was anything to think better of */
    boolean relent(long now) {
        if (charge.stage() != Stage.FORM && !charge.isCommitted() || charge.stage() == Stage.HALTED) {
            return false;
        }
        charge.breakOff(now);
        mark = null;
        relentedUntil = now + RELENTS_FOR;
        veerPace = 0.0;
        if (horse != null) {
            veerYaw = horse.getYRot() + (soldier.getRandom().nextBoolean() ? 50.0f : -50.0f);
        }
        return true;
    }

    /** Turns the horse around and rides back the way it came, away from this one. */
    void turnBack(LivingEntity from, long now) {
        if (charge.stage() != Stage.HALTED) {
            charge.breakOff(now);
        }
        mark = null;
        gainsUntil = passesUntil = NEVER;
        relentedUntil = now + OrderRefusal.STANDS_DOWN;
        veerPace = TURNS_BACK;
        if (horse != null) {
            veerYaw = yaw(horse, 2.0 * horse.getX() - from.getX(), 2.0 * horse.getZ() - from.getZ());
        }
    }

    /** What the horse does for a while after its rider has thought better of it. */
    private void veer(WarhorseEntity steed, long now) {
        boolean turned = Mth.degreesDifferenceAbs(steed.getYRot(), veerYaw) < 60.0f;
        double pace = !turned ? Math.min(veerPace, 0.12) : steed.isLaneOpen(3.0 + steed.pace() * 6.0) ? veerPace : 0.0;
        steed.gallop(veerYaw, pace, now);
    }

    /** Someone dear among those the lance is lowered at: looked for every few ticks, from the first moment to the last. */
    private boolean seesFriendAhead(ServerLevel level, WarhorseEntity steed, LivingEntity at, long now) {
        if (now < scoutAt || at == null) {
            return false;
        }
        scoutAt = now + SCOUTS;
        RetainerEntity dear = self.dearOnTheWay(level, steed.position(), at.position(), OPPOSITE, now);
        if (dear == null) {
            return false;
        }
        self.refuse(dear, now);
        return true;
    }

    // ---- The reins ------------------------------------------------------------------------------------

    /** @param enemy null if there is nobody left to fight; a charge that is under way goes on all the same */
    void fight(ServerLevel level, WarhorseEntity steed, LivingEntity enemy, long now) {
        settleOn(steed);
        ledAt = now;
        if (steed.isRearing(now)) {
            return;
        }
        LivingEntity foe = self.isFoe(enemy) ? enemy : null;
        if (now >= relentedUntil && isAiming() && seesFriendAhead(level, steed, mark == null ? foe : mark, now)) {
            veer(steed, now);
            return;
        }
        if (mark != null && mark.isAlive() && !self.isFoe(mark) && isAiming()) {
            relent(now); // peace, or its heart
        }
        switch (charge.stage()) {
            case FORM -> formUp(level, steed, foe, now);
            case VISOR -> stand(steed, foe, now);
            case TROT, GALLOP, IMPACT, BREAKTHROUGH -> ride(steed, foe, now);
            case HALTED -> strikeInPassing(level, steed, now);
            case IDLE, REFORM -> between(level, steed, foe, now);
        }
    }

    private boolean isAiming() {
        return switch (charge.stage()) {
            case FORM, VISOR, TROT, GALLOP -> true;
            default -> false;
        };
    }

    private void between(ServerLevel level, WarhorseEntity steed, LivingEntity foe, long now) {
        if (now < relentedUntil) {
            veer(steed, now);
            return;
        }
        if (foe == null) {
            steed.gallop(steed.getYRot(), 0.0, now);
            return;
        }
        double d = Math.sqrt(steed.distanceToSqr(foe));
        boolean idle = charge.stage() == Stage.IDLE;
        if (idle && charge.isSpent()) {
            takeSword(now); // the horse has had enough
            swordRide(level, steed, foe, d, now);
            return;
        }
        boolean couches = !soldier.isLanceSpent();
        if (couches && idle && d >= TOO_CLOSE && d <= FARTHEST && seesFriendAhead(level, steed, foe, now)) {
            veer(steed, now);
            return;
        }
        if (couches && d > FARTHEST) {
            self.body.walkTo(foe.getX(), foe.getY(), foe.getZ(), 1.2, FARTHEST - 8.0, PathLane.COMPANION, now);
            return;
        }
        if (!couches) {
            strikeInPassing(level, steed, now);
        }
        double nearest = Math.min(d, self.menaceDistance(now));
        if (rideOut(steed, foe, nearest, idle ? GAINS : RALLIES_AT, now)) {
            return;
        }
        if (couches) {
            if (idle && d >= TOO_CLOSE && charge.begin(now)) {
                mark = foe;
                formUp(level, steed, foe, now);
                return;
            }
            if (nearest >= TOO_CLOSE) {
                fallIn(level, steed, foe, true, now); // comes about with the others, and holds nobody up
                return;
            }
            takeSword(now); // boxed in
        }
        if (d < SWORD_WITHIN || now < passesUntil) {
            swordRide(level, steed, foe, d, now);
        } else {
            fallIn(level, steed, foe, true, now);
        }
    }

    /**
     * Away from them, by whichever way is open, until there is room to come about.
     *
     * @return false if there is room enough, or no way out for now
     */
    private boolean rideOut(WarhorseEntity steed, LivingEntity foe, double nearest, double enough, long now) {
        if (nearest >= enough) {
            gainsUntil = boxedUntil = NEVER;
            return false;
        }
        if (now < boxedUntil) {
            return false;
        }
        if (gainsUntil == NEVER) {
            gainsUntil = now + GAINS_FOR;
            wayOut = 0;
        }
        float away = yaw(steed, 2.0 * steed.getX() - foe.getX(), 2.0 * steed.getZ() - foe.getZ());
        float heading = away + WAYS_OUT[wayOut];
        float off = Mth.degreesDifferenceAbs(steed.getYRot(), heading);
        if (off < 20.0f && !steed.isLaneOpen(3.0 + steed.pace() * 6.0)) {
            wayOut++;
        }
        if (now >= gainsUntil || wayOut == WAYS_OUT.length) {
            gainsUntil = NEVER;
            boxedUntil = now + BOXED_IN;
            return false;
        }
        steed.gallop(away + WAYS_OUT[wayOut], off < 75.0f ? RIDE_OFF : TURNS_ABOUT, now);
        return true;
    }

    private void takeSword(long now) {
        if (soldier.isLanceSpent()) {
            return;
        }
        soldier.setLanceSpent(true);
        charge.setLanceSpent(true);
        drawSword(now);
    }

    private void drawSword(long now) {
        drawAt = NEVER;
        soldier.startBeat(WeaponBeat.SWORD_DRAW, now);
        self.sound(ModSounds.LEGION_SWORD_DRAW, 0.8f);
    }

    /** Rides past close by, strikes, and turns only when it is through. */
    private void swordRide(ServerLevel level, WarhorseEntity steed, LivingEntity foe, double distance, long now) {
        strikeInPassing(level, steed, now);
        boolean open = steed.isLaneOpen(2.5 + steed.pace() * 5.0);
        if (now < passesUntil && open) {
            steed.gallop(steed.getYRot(), SWORD_PACE, now);
            return;
        }
        passesUntil = NEVER;
        double dx = foe.getX() - steed.getX();
        double dz = foe.getZ() - steed.getZ();
        float direct = LegionConduct.yawOf(dx, dz);
        boolean ahead = Mth.degreesDifferenceAbs(steed.getYRot(), direct) < 60.0f;
        if (distance < 2.4 && ahead) {
            passesUntil = now + PASSES_FOR;
            passSide = -passSide;
            steed.gallop(steed.getYRot(), SWORD_PACE, now);
            return;
        }
        if (distance > 0.1) {
            dx += -dz / distance * BESIDE * passSide;
            dz += (foe.getX() - steed.getX()) / distance * BESIDE * passSide;
        }
        steed.gallop(LegionConduct.yawOf(dx, dz), ahead && open ? SWORD_PACE : 0.12, now);
    }

    /** Into line with the others, or to where it stands if it is alone. */
    private boolean fallIn(ServerLevel level, WarhorseEntity steed, LivingEntity foe, boolean ready, long now) {
        LegionLine line = self.line(level, now);
        line.reportRider(soldier, ready, foe.getX(), foe.getZ(), now);
        float heading = yaw(steed, foe.getX(), foe.getZ());
        if (line.riders() > 1 && line.riderPlace(soldier, spot)) {
            double left = Math.hypot(spot.x - steed.getX(), spot.z - steed.getZ());
            if (left <= LegionLine.RIDERS_WITHIN) {
                heading = LegionConduct.yawOf(line.headingX(), line.headingZ());
                if (left > IN_PLACE) {
                    self.body.walkTo(spot.x, steed.getY(), spot.z, 1.1, IN_PLACE * 0.5, PathLane.COMPANION, now);
                    return false;
                }
            }
        }
        steed.gallop(heading, 0.0, now);
        return Mth.degreesDifferenceAbs(steed.getYRot(), heading) <= FACING;
    }

    private void formUp(ServerLevel level, WarhorseEntity steed, LivingEntity foe, long now) {
        if (foe != null) {
            mark = foe;
        }
        if (mark == null || !mark.isAlive() || steed.distanceToSqr(mark) < 3.0 * 3.0) {
            charge.breakOff(now); // nobody left, or they did not wait for it
            return;
        }
        boolean ready = fallIn(level, steed, mark, inLine, now);
        LegionLine line = self.line(level, now);
        line.reportRider(soldier, ready, mark.getX(), mark.getZ(), now);
        if (ready && !steed.isLaneOpen(Math.min(6.0, steed.distanceTo(mark) - 1.0))) {
            charge.breakOff(now);
            return;
        }
        inLine = ready;
        foesAhead = true;
    }

    private void stand(WarhorseEntity steed, LivingEntity foe, long now) {
        if (mark == null || !mark.isAlive()) {
            mark = foe;
            if (mark == null) {
                charge.breakOff(now);
                return;
            }
        }
        float heading = yaw(steed, mark.getX(), mark.getZ());
        steed.gallop(heading, 0.0, now);
        laneOpen = Mth.degreesDifferenceAbs(steed.getYRot(), heading) > FACING
                || steed.isLaneOpen(Math.min(6.0, steed.distanceTo(mark) - 1.0));
    }

    private void ride(WarhorseEntity steed, LivingEntity foe, long now) {
        boolean aims = isAiming();
        if (aims && (mark == null || !mark.isAlive()) && foe != null && ahead(steed, foe) > 4.0) {
            mark = foe;
        }
        float heading = steed.getYRot();
        double look = 3.0 + steed.pace() * 8.0;
        foesAhead = aims && mark != null && mark.isAlive() && ahead(steed, mark) > 0.0;
        if (foesAhead) {
            double d = Math.sqrt(steed.distanceToSqr(mark));
            LivingEntity mover = mark.getRootVehicle() instanceof LivingEntity below ? below : mark;
            double soon = Math.min(15.0, d / Math.max(0.2, steed.pace()));
            heading = yaw(steed, mark.getX() + (mover.getX() - mover.xo) * soon, mark.getZ() + (mover.getZ() - mover.zo) * soon);
            look = Math.min(look, d - 1.0);
        }
        steed.gallop(heading + aroundFriends(steed), charge.paceWanted(now), now);
        laneOpen = steed.isLaneOpen(look);
        fromFoes = Math.min(self.menaceDistance(now), mark == null ? CavalryCharge.CLEAR_DISTANCE : Math.sqrt(steed.distanceToSqr(mark)));
    }

    /** One of its own on foot in the way: a little to the side. */
    private float aroundFriends(WarhorseEntity steed) {
        double yaw = Math.toRadians(steed.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        for (int i = 0; i < self.companySize(); i++) {
            RetainerEntity mate = self.companion(i);
            if (mate == null || mate.isPassenger()) {
                continue;
            }
            double dx = mate.getX() - steed.getX();
            double dz = mate.getZ() - steed.getZ();
            double along = dx * fx + dz * fz;
            double beside = fx * dz - fz * dx;
            if (along > 0.0 && along < 6.0 && Math.abs(beside) < 1.3) {
                return beside > 0.0 ? -16.0f : 16.0f; // positive is to the right, as yaw is
            }
        }
        return 0.0f;
    }

    private static double ahead(WarhorseEntity steed, LivingEntity who) {
        double yaw = Math.toRadians(steed.getYRot());
        return -Math.sin(yaw) * (who.getX() - steed.getX()) + Math.cos(yaw) * (who.getZ() - steed.getZ());
    }

    private static float yaw(WarhorseEntity steed, double x, double z) {
        return LegionConduct.yawOf(x - steed.getX(), z - steed.getZ());
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    private void settleOn(WarhorseEntity steed) {
        if (steed == horse) {
            return;
        }
        boolean remounts = horse != null || steed == null;
        horse = steed;
        charge.reset();
        if (remounts) {
            soldier.getPersistentData().remove(TAG_CHARGES); // the next horse is a fresh one
        } else {
            charge.setChargesRidden(soldier.getPersistentData().getInt(TAG_CHARGES));
        }
        charge.setLanceSpent(soldier.isLanceSpent());
        mark = null;
        inLine = false;
        thrown.clear();
        struck.clear();
        drawAt = gainsUntil = boxedUntil = passesUntil = relentedUntil = NEVER;
        soldier.setChargeStage(Stage.IDLE);
    }

    /** Whoever leads its body: who was reached, and what time it is. */
    void tend(ServerLevel level, WarhorseEntity steed, long now) {
        settleOn(steed);
        if (steed == null) {
            return;
        }
        if (soldier.isLanceSpent() != charge.isLanceSpent()) {
            charge.setLanceSpent(soldier.isLanceSpent());
        }
        Stage before = charge.stage();
        if (now - ledAt > UNLED) {
            if (before == Stage.FORM || charge.isCommitted() && before != Stage.HALTED) {
                charge.breakOff(now); // nobody holds the reins any more
            }
            if (now < relentedUntil && !steed.isRearing(now)) {
                veer(steed, now);
            }
        }
        if (before == Stage.HALTED) {
            steed.gallop(steed.getYRot(), 0.0, now);
        }
        reach(level, steed, now);
        LegionLine line = self.line(level, now);
        boolean together = inLine && charge.stageAge(now) >= JOINING && line.areRidersReady();
        charge.step(now, together, laneOpen, foesAhead, fromFoes);
        if (soldier.isLanceSpent() != charge.isLanceSpent()) {
            soldier.setLanceSpent(charge.isLanceSpent());
        }
        Stage stage = charge.stage();
        if (stage != soldier.chargeStage()) {
            enter(level, steed, stage, line, now);
        }
        if (drawAt != NEVER && now >= drawAt && self.isFree(now)) {
            drawSword(now);
        }
    }

    private void enter(ServerLevel level, WarhorseEntity steed, Stage stage, LegionLine line, long now) {
        soldier.setChargeStage(stage);
        switch (stage) {
            case VISOR -> {
                mark = choose(level, steed, line);
                thrown.clear();
                struck.clear();
                inLine = false;
                laneOpen = true;
                self.deeds().add(Deed.CHARGED, now);
                self.hideFace(now);
                LegionField.of(level).rideOut(self);
                if (line.claimHorn(now)) {
                    self.sound(ModSounds.LEGION_HORN, 2.0f);
                }
            }
            case GALLOP -> {
                if (!soldier.isLanceSpent()) {
                    self.sound(ModSounds.LEGION_LANCE_COUCH, 0.8f);
                }
            }
            case TROT -> soldier.getPersistentData().putInt(TAG_CHARGES, charge.chargesRidden());
            case REFORM -> {
                line.dismissRider(soldier);
                mark = null;
                inLine = false;
                foesAhead = false;
                laneOpen = true;
            }
            default -> {
            }
        }
    }

    /**
     * Whom the lance is for: the one straight ahead, but rather someone beside a halberd that waits for it. If they
     * all look its way there is no one else, and it rides all the same.
     */
    private LivingEntity choose(ServerLevel level, WarhorseEntity steed, LegionLine line) {
        LivingEntity primary = mark;
        if (primary == null) {
            return null;
        }
        boolean several = line.riders() > 1;
        double hx = several ? line.headingX() : primary.getX() - steed.getX();
        double hz = several ? line.headingZ() : primary.getZ() - steed.getZ();
        double length = Math.max(1e-6, Math.sqrt(hx * hx + hz * hz));
        LivingEntity best = primary;
        double least = cost(steed, primary, primary, hx / length, hz / length);
        for (RetainerEntity other : level.getEntitiesOfClass(RetainerEntity.class, primary.getBoundingBox().inflate(OTHER_WITHIN, 3.0, OTHER_WITHIN),
                e -> e != primary && self.isFoe(e))) {
            double cost = cost(steed, other, primary, hx / length, hz / length);
            if (cost < least && steed.distanceToSqr(other) >= TOO_CLOSE * TOO_CLOSE) {
                least = cost;
                best = other;
            }
        }
        return best;
    }

    private static double cost(WarhorseEntity steed, LivingEntity who, LivingEntity primary, double hx, double hz) {
        double dx = who.getX() - steed.getX();
        double dz = who.getZ() - steed.getZ();
        boolean waits = who instanceof RetainerEntity r && r.legionClass() == LegionClass.IRONGATE_HALBERDIER
                && Mth.degreesDifferenceAbs(who.getYRot(), LegionConduct.yawOf(-dx, -dz)) < 40.0f;
        return Math.abs(hx * dz - hz * dx) + 0.3 * who.distanceTo(primary) + (waits ? AVOIDS_POINT : 0.0);
    }

    // ---- Whom the horse reaches -----------------------------------------------------------------------

    private void reach(ServerLevel level, WarhorseEntity steed, long now) {
        Stage stage = charge.stage();
        if (stage != Stage.TROT && stage != Stage.GALLOP && stage != Stage.IMPACT && stage != Stage.BREAKTHROUGH) {
            return;
        }
        double yaw = Math.toRadians(steed.getYRot());
        double fx = -Math.sin(yaw);
        double fz = Math.cos(yaw);
        AABB way = steed.getBoundingBox().minmax(steed.getBoundingBox().move(steed.xo - steed.getX(), 0.0, steed.zo - steed.getZ()));
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, way.inflate(4.2, 1.0, 4.2),
                e -> e != soldier && e != steed && e.isAlive());
        if (near.isEmpty()) {
            return;
        }
        for (LivingEntity e : near) {
            LegionConduct point = e instanceof Mob m ? LegionConduct.of(m) : null;
            if (point != null && point.isBracedAgainst(steed) && ahead(steed, e) > 0.0 && point.soldier.isWithinMeleeAttackRange(steed)
                    && self.isFoe(e) && charge.meet(now, steed.pace(), true) == Contact.HALTED) {
                runUpon(point, steed, now);
                return;
            }
        }
        if (!charge.isLanceSpent()) {
            wieldLance(near, steed, fx, fz, now);
        }
        if (!CavalryCharge.tramples(steed.pace())) {
            return;
        }
        for (LivingEntity e : near) {
            double wx = e.getX() - steed.xo;
            double wz = e.getZ() - steed.zo;
            double came = Math.max(0.0, (steed.getX() - steed.xo) * fx + (steed.getZ() - steed.zo) * fz);
            double along = Mth.clamp(wx * fx + wz * fz, 0.0, came);
            double beside = fx * wz - fz * wx;
            double dx = wx - fx * along;
            double dz = wz - fz * along;
            if (e.isPassenger() || e instanceof WarhorseEntity || thrown.contains(e.getId())
                    || dx * dx + dz * dz > CavalryCharge.KNOCK_RADIUS * CavalryCharge.KNOCK_RADIUS || !self.isFoe(e)) {
                continue;
            }
            thrown.add(e.getId());
            LegionConduct.knockDown(e, fx, fz, beside >= 0.0 ? 1 : -1, now);
        }
        strikeInPassing(level, steed, now);
    }

    /**
     * The point for the first one straight ahead, the shaft for all whom it passes after that. A blow begins while they
     * are still out of reach: when it lands, the horse has brought them there.
     */
    private void wieldLance(List<LivingEntity> near, WarhorseEntity steed, double fx, double fz, long now) {
        WeaponBeat beat = soldier.weaponBeat();
        if (beat.isPassing() && !soldier.isBeatOver(now)) {
            if (beat.isHitTick(soldier.beatAge(now))) {
                land(beat, near, steed, fx, fz, now);
            }
            return;
        }
        if (!CavalryCharge.tramples(steed.pace()) || !self.isFree(now)) {
            return;
        }
        boolean beside = false;
        for (LivingEntity e : near) {
            if (!mayStrike(e, steed)) {
                continue;
            }
            double along = along(e, fx, fz);
            double off = Math.abs(beside(e, fx, fz));
            if (!charge.hasPierced() && along > 0.0 && off <= LANCE_BESIDE) {
                if (along - steed.pace() * WeaponBeat.LANCE_THRUST.firstHit() <= soldier.reach()) {
                    soldier.startBeat(WeaponBeat.LANCE_THRUST, now);
                }
                return; // the point is for this one, and nothing else is begun before
            }
            double then = along - steed.pace() * WeaponBeat.LANCE_SWEEP.firstHit();
            beside |= then > -SWEPT_BEHIND && then * then + off * off <= soldier.reach() * soldier.reach();
        }
        if (beside) {
            soldier.startBeat(WeaponBeat.LANCE_SWEEP, now);
        }
    }

    private void land(WeaponBeat beat, List<LivingEntity> near, WarhorseEntity steed, double fx, double fz, long now) {
        LivingEntity first = null;
        double least = Double.MAX_VALUE;
        for (LivingEntity e : near) {
            double along = along(e, fx, fz);
            double off = Math.abs(beside(e, fx, fz));
            if (!mayStrike(e, steed) || !soldier.isWithinMeleeAttackRange(e)) {
                continue;
            }
            if (beat == WeaponBeat.LANCE_SWEEP) {
                if (Math.toDegrees(Math.atan2(off, along)) <= beat.halfArc()) {
                    strike(e, steed, now);
                }
            } else if (along > 0.0 && along < least && off <= LANCE_BESIDE) {
                least = along;
                first = e;
            }
        }
        if (first != null) {
            strike(first, steed, now);
        }
    }

    private void strike(LivingEntity victim, WarhorseEntity steed, long now) {
        if (!self.sees(victim, now)) {
            return;
        }
        float damage = CavalryCharge.damageOf(charge.meet(now, steed.pace(), false), steed.pace());
        if (damage <= 0.0f) {
            return;
        }
        struck.add(victim.getId());
        soldier.setBlowDamage(damage);
        self.hurt(victim);
        soldier.setBlowDamage(0.0f);
        soldier.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.7f);
    }

    private boolean mayStrike(LivingEntity e, WarhorseEntity steed) {
        if (e instanceof WarhorseEntity || struck.contains(e.getId()) || !self.isFoe(e)) {
            return false;
        }
        LegionConduct theirs = e instanceof Mob m ? LegionConduct.of(m) : null;
        return theirs == null || !theirs.isBracedAgainst(steed);
    }

    /** How far ahead of the rider, and how far to the right. */
    private double along(LivingEntity e, double fx, double fz) {
        return (e.getX() - soldier.getX()) * fx + (e.getZ() - soldier.getZ()) * fz;
    }

    private double beside(LivingEntity e, double fx, double fz) {
        return fx * (e.getZ() - soldier.getZ()) - fz * (e.getX() - soldier.getX());
    }

    /** Upon a halberd that stands. */
    private void runUpon(LegionConduct point, WarhorseEntity steed, long now) {
        steed.rearUp(now);
        soldier.setLanceSpent(true);
        self.sound(ModSounds.LEGION_LANCE_SHATTER, 1.0f);
        self.stagger(UNSEATED, now);
        soldier.startBeat(WeaponBeat.LANCE_IMPACT, now);
        drawAt = now + UNSEATED;
        point.receive(steed, soldier, now);
    }

    /** With the sword at whoever it will be beside when the blow lands. */
    private void strikeInPassing(ServerLevel level, WarhorseEntity steed, long now) {
        if (!soldier.isLanceSpent() || drawAt != NEVER || !self.isRested(now)) {
            return;
        }
        double yaw = Math.toRadians(steed.getYRot());
        double way = steed.pace() * WeaponBeat.LONGSWORD_SLASH.firstHit();
        double x = steed.getX() - Math.sin(yaw) * way;
        double z = steed.getZ() + Math.cos(yaw) * way;
        double reach = soldier.reach() - 0.3;
        AABB there = new AABB(x - reach, steed.getY() - 1.0, z - reach, x + reach, steed.getY() + 2.5, z + reach);
        LivingEntity best = null;
        double nearest = reach * reach;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, there, e -> e != soldier && e != steed && self.isFoe(e))) {
            double dx = e.getX() + (e.getX() - e.xo) * 3.0 - x;
            double dz = e.getZ() + (e.getZ() - e.zo) * 3.0 - z;
            double d = dx * dx + dz * dz + (e instanceof WarhorseEntity ? 1.0 : 0.0); // rather the man than the horse
            if (d < nearest) {
                nearest = d;
                best = e;
            }
        }
        if (best != null) {
            self.begin(WeaponBeat.LONGSWORD_SLASH, best, now);
        }
    }
}
