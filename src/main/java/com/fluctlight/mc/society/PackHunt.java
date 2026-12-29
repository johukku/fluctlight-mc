package com.fluctlight.mc.society;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.social.Appetite;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.HuntPlan;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.Opportunity;
import com.fluctlight.mc.core.social.OrderGate;
import com.fluctlight.mc.core.social.PreyRules;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * One wild hunter's part in the hunts of its pack. It hunts when hungry, together with whoever is there, one animal
 * at a time, and never one that {@link PreyRules} protects.
 */
public final class PackHunt {
    private static final double SIGHT_SQ = 24.0 * 24.0;
    private static final double DRIVER_RING = 7.0;
    private static final double FLANK_RING = 6.0;
    private static final double SPOOKED_SQ = 0.08 * 0.08;
    private static final double EARSHOT = 24.0;
    private static final int SEATS = 4;
    private static final int PENDING = -1;
    private static final int NO_SEAT = -2;
    private static final long KNOWN_FOR = 80L;
    private static final float SPARED = 0.25f;
    private static final double PROWL = 12.0;
    /** How long it waits for prey to come by before it goes looking. */
    private static final long PATIENCE = 100L;

    private final Mob mob;
    private final Sighting quarry = new Sighting();
    private final PreyRules.Candidate candidate = new PreyRules.Candidate();

    private LivingEntity prospect;
    private int adultsAround;
    private long prospectUntil;
    private long scoutAt;
    private long lookAt;
    private long checkAt;

    private Observation call;
    private int refusedHunt = -1;
    private long refusedPack;
    private int blocked;

    private double feastX;
    private double feastY;
    private double feastZ;
    private long feastUntil;
    private double prowlX;
    private double prowlZ;
    private long prowlAt;
    private long prowlUntil;
    private boolean active;

    PackHunt(Mob mob) {
        this.mob = mob;
    }

    boolean isAfter(LivingEntity prey) {
        UUID id = prey.getUUID();
        return active && Ecology.isWildHunter(mob) && quarry.knownWithin(mob.level().getGameTime(), KNOWN_FOR)
                && quarry.is(id.getMostSignificantBits(), id.getLeastSignificantBits());
    }

    /** Looks over the animals around for one worth hunting. Costs no raycast. */
    public void scout(List<LivingEntity> around, FluctlightState s, long now) {
        if (!Appetite.isHungry(s) || mob.isBaby()) {
            return;
        }
        float best = 0.0f;
        LivingEntity found = null;
        for (int i = 0; i < around.size(); i++) {
            LivingEntity e = around.get(i);
            if (e == mob || !e.isAlive() || !Ecology.isPredatorOf(mob, e) || isDear(s, e)) {
                continue;
            }
            Ecology.describe(mob, e, around, candidate);
            candidate.fenced = e instanceof Mob m && SocietyDirector.life(m).isKnownToBeKept(now);
            if (PreyRules.isProtected(candidate)) {
                continue;
            }
            float score = PreyRules.score(candidate);
            if (score > best) {
                best = score;
                found = e;
                adultsAround = candidate.adultsAround;
            }
        }
        if (found != null) {
            prospect = found;
            prospectUntil = now + 30L;
        }
    }

    private static boolean isDear(FluctlightState s, LivingEntity e) {
        UUID id = e.getUUID();
        return s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits()) > SPARED;
    }

    /**
     * Whether vanilla must not send this animal after that one. While its own mind governs, hunting is its business
     * alone; far from any player vanilla may hunt for a hungry one.
     */
    public static boolean refuses(ServerLevel level, Mob hunter, LivingEntity target, boolean governed, long now) {
        if (!Ecology.isPredatorOf(hunter, target) || target == hunter.getLastHurtByMob()) {
            return false;
        }
        return governed || !Appetite.isHungry(SocietyDirector.heart(hunter))
                || SocietyDirector.of(level).adultsAround(target) <= PreyRules.LAST_PAIR
                || SocietyDirector.life(hunter).pack().isForbidden(level, target, now);
    }

    /** Vanilla asks once and then never lets go: an animal that got a name or a leash since is let go here. */
    void revoke(ServerLevel level, long now) {
        LivingEntity target = mob.getTarget();
        if (target != null && refuses(level, mob, target, false, now)) {
            mob.setTarget(null);
        }
    }

    /** Name, leash, love, fence...: looked at again before and during every hunt. */
    private boolean isForbidden(ServerLevel level, LivingEntity prey, long now) {
        Ecology.describe(mob, prey, List.of(), candidate);
        candidate.adultsAround = PreyRules.LAST_PAIR + 1; // how many there are was counted when it was chosen
        if (PreyRules.isProtected(candidate)) {
            return true;
        }
        return prey instanceof Mob m && SocietyDirector.life(m).isKept(level, now);
    }

    void hear(Observation what) {
        call = what;
    }

    void feastAt(LivingEntity prey, long now) {
        feastX = prey.getX();
        feastY = prey.getY();
        feastZ = prey.getZ();
        feastUntil = now + 100L;
        drop();
    }

    void onResult(MindActionResult result, long now) {
        if (result == MindActionResult.BLOCKED && ++blocked >= 3 && mob.level() instanceof ServerLevel level) {
            // Out of reach for this one. The others may still try
            Collective pack = SocietyDirector.of(level).groupOf(SocietyDirector.heart(mob));
            if (pack != null) {
                refusedHunt = pack.hunt.number();
                refusedPack = pack.idLeast;
                giveBackSeat(pack);
                if (pack.board.countTaken(CollectiveRole.VANGUARD, now) + pack.board.countTaken(CollectiveRole.FLANKER, now) == 0) {
                    pack.hunt.giveUp(now);
                }
            }
            drop();
        }
    }

    private void giveBackSeat(Collective pack) {
        pack.board.releaseAll(mob.getUUID().getMostSignificantBits(), mob.getUUID().getLeastSignificantBits());
    }

    private void drop() {
        active = false;
        blocked = 0;
        prospect = null;
        call = null;
        quarry.forget();
    }

    /** @return true if the prey moved enough for a new thought */
    boolean perceive(ServerLevel level, FluctlightState s, MindPercept in, SocialCue cue, long now) {
        if (now < feastUntil) {
            cue.suggest(SocialAct.SHARE_KILL).goTo(feastX, feastY, feastZ, 2.5).lookAt(feastX, feastY, feastZ);
            return false;
        }
        Collective pack = SocietyDirector.of(level).groupOf(s);
        if (pack == null || !Appetite.isHungry(s) || in.hp < 0.4f || in.vanillaCombat) {
            if (active && pack != null) {
                giveBackSeat(pack);
            }
            drop();
            return false;
        }
        HuntPlan plan = pack.hunt;
        if (plan.isIdle(now)) {
            pack.board.close(CollectiveRole.VANGUARD);
            pack.board.close(CollectiveRole.FLANKER);
            active = false;
            seek(level, s, pack, now);
        }
        if (!plan.isHunting(now) || (refusedHunt == plan.number() && refusedPack == pack.idLeast)) {
            active = false;
            return false;
        }
        return join(level, s, pack, cue, now);
    }

    /** Hungry, and nothing in sight: the pack does not lie down but goes to look elsewhere. */
    void prowl(FluctlightState s, MindPercept in, SocialCue cue, long now) {
        Collective pack = mob.level() instanceof ServerLevel level ? SocietyDirector.of(level).groupOf(s) : null;
        if (pack == null || !Appetite.isHungry(s) || in.hp < 0.4f || in.vanillaCombat || !pack.hunt.isIdle(now)
                || prospect != null && now < prospectUntil) {
            prowlAt = now + PATIENCE;
            return;
        }
        if (now < prowlAt) {
            return;
        }
        if (now >= prowlUntil || mob.distanceToSqr(prowlX, mob.getY(), prowlZ) < 9.0) {
            double way = pack.hunt.trail(mob.getRandom().nextDouble(), now);
            prowlX = mob.getX() + PROWL * Math.cos(way);
            prowlZ = mob.getZ() + PROWL * Math.sin(way);
            prowlUntil = now + 160L;
        }
        cue.suggest(SocialAct.PROWL).goTo(prowlX, mob.getY(), prowlZ, 2.5);
    }

    void onTrailLost(long now) {
        prowlUntil = now;
        if (mob.level() instanceof ServerLevel level) {
            Collective pack = SocietyDirector.of(level).groupOf(SocietyDirector.heart(mob));
            if (pack != null) {
                pack.hunt.leaveTrail();
            }
        }
    }

    /** Found something: the hunt begins with the one who really sees it. */
    private void seek(ServerLevel level, FluctlightState s, Collective pack, long now) {
        if (prospect == null || now >= prospectUntil || now < scoutAt || !prospect.isAlive()
                || !OrderGate.obeys(s, 0.0f, 0.0f)) { // its mind is on something else
            prospect = now >= prospectUntil ? null : prospect;
            return;
        }
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, prospect, false);
        scoutAt = now + (sight == Sight.UNKNOWN ? 1L : 20L);
        if (sight != Sight.VISIBLE || adultsAround <= PreyRules.LAST_PAIR || isForbidden(level, prospect, now)) {
            return;
        }
        UUID id = prospect.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (!pack.hunt.begin(most, least, now)) {
            return;
        }
        see(prospect, now);
        pack.hunt.driveFrom(Math.atan2(mob.getZ() - prospect.getZ(), mob.getX() - prospect.getX()));
        UUID own = mob.getUUID();
        Opportunity lead = pack.board.open(CollectiveRole.VANGUARD, most, least, 0, pack.epoch(), now, 0L, 600L);
        if (lead != null) {
            pack.board.offer(lead, own.getMostSignificantBits(), own.getLeastSignificantBits(), 1.0f, pack.epoch(), now);
        }
        SocietyDirector.of(level).call(mob, Observation.seen(Observation.Kind.PREY, own.getMostSignificantBits(),
                own.getLeastSignificantBits(), pack.nextCall(), most, least, prospect.getX(), prospect.getY(), prospect.getZ(),
                now, 200L, 1), SocialVoice.PACK_CALL, EARSHOT, SEATS, true, now);
    }

    private void see(LivingEntity prey, long now) {
        UUID id = prey.getUUID();
        Vec3 v = prey.getKnownMovement();
        quarry.look(Sight.VISIBLE, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                prey.getX(), prey.getY(), prey.getZ(), v.x, v.z, now);
    }

    private boolean join(ServerLevel level, FluctlightState s, Collective pack, SocialCue cue, long now) {
        HuntPlan plan = pack.hunt;
        long most = plan.preyMost();
        long least = plan.preyLeast();
        if (!(level.getEntity(new UUID(most, least)) instanceof LivingEntity prey) || !prey.isAlive()) {
            plan.giveUp(now);
            drop();
            return false;
        }
        if (!active) {
            // Only one who saw the prey itself, or heard the call, knows that there is a hunt at all
            boolean knows = quarry.is(most, least) || (call != null && call.isFresh(now));
            if (!knows || !OrderGate.obeys(s, 0.0f, s.getLambda(most, least))) {
                return false;
            }
            active = true;
            blocked = 0;
        }
        boolean moved = false;
        if (now >= lookAt) {
            Sight sight = mob.distanceToSqr(prey) > SIGHT_SQ ? Sight.HIDDEN
                    : ServerTickBudgets.hasLineOfSightBudgeted(mob, prey, false);
            lookAt = now + (sight == Sight.UNKNOWN ? 2L : 5L);
            if (sight == Sight.VISIBLE) {
                see(prey, now);
                plan.sighted(now);
                moved = true;
                if (now >= checkAt) {
                    checkAt = now + 10L;
                    if (isDear(s, prey) || isForbidden(level, prey, now)) {
                        plan.giveUp(now); // someone put a leash on it, or it ran home
                        drop();
                        return true;
                    }
                }
            } else {
                quarry.look(sight, most, least, 0.0, 0.0, 0.0, 0.0, 0.0, now);
            }
        }
        if (!quarry.knownWithin(now, KNOWN_FOR)) {
            if (call == null || !call.isFresh(now)) {
                active = false;
                return moved;
            }
            cue.suggest(SocialAct.TRACK_PREY).goTo(call.matterX(6.0), call.y, call.matterZ(6.0), 2.0);
            return moved;
        }
        int seat = takeSeat(pack, s, most, least, now);
        if (seat == NO_SEAT) {
            active = false;
            return moved; // enough others are after it
        }
        s.allegiance.role = seat == 0 ? CollectiveRole.VANGUARD : CollectiveRole.FLANKER;
        if (plan.phase(now) == HuntPlan.Phase.ENCIRCLE) {
            encircle(pack, seat, cue, now);
        }
        if (plan.phase(now) == HuntPlan.Phase.CLOSE) {
            cue.suggest(SocialAct.SEIZE_PREY).goTo(quarry.expectedX(now), quarry.y, quarry.expectedZ(now), 1.0)
                    .lookAt(quarry.expectedX(now), quarry.y + 0.6, quarry.expectedZ(now));
            if (quarry.visible()) {
                cue.about(most, least);
            }
        }
        return moved;
    }

    /** 0 for the one who drives, then those who go around; PENDING while the others are still being asked. */
    private int takeSeat(Collective pack, FluctlightState s, long most, long least, long now) {
        UUID own = mob.getUUID();
        long m = own.getMostSignificantBits();
        long l = own.getLeastSignificantBits();
        Opportunity held = pack.board.heldBy(m, l, now);
        if (held != null && held.subjectMost == most && held.subjectLeast == least) {
            return held.role == CollectiveRole.VANGUARD ? 0 : 1 + pack.board.seatOf(held);
        }
        boolean open = false;
        for (int seat = 0; seat < SEATS; seat++) {
            CollectiveRole role = seat == 0 ? CollectiveRole.VANGUARD : CollectiveRole.FLANKER;
            Opportunity duty = pack.board.open(role, most, least, Math.max(0, seat - 1), pack.epoch(), now, 4L, 600L);
            if (duty == null) {
                break;
            }
            if (duty.isHeldBy(m, l)) {
                return seat;
            }
            if (!duty.isTaken()) {
                open = true;
                pack.board.offer(duty, m, l, s.boldness + 0.2f * s.willTrait
                        - 0.03f * (float) mob.distanceToSqr(quarry.x, quarry.y, quarry.z) / 16.0f, pack.epoch(), now);
                if (duty.isHeldBy(m, l)) {
                    return seat;
                }
                break; // one place at a time
            }
        }
        return open ? PENDING : NO_SEAT;
    }

    private void encircle(Collective pack, int seat, SocialCue cue, long now) {
        HuntPlan plan = pack.hunt;
        double px = quarry.expectedX(now);
        double pz = quarry.expectedZ(now);
        double ring = seat == 0 ? DRIVER_RING : FLANK_RING;
        double angle = HuntPlan.bearing(plan.driverBearing(), seat == PENDING ? SEATS - 1 : seat);
        double x = px + Math.cos(angle) * ring;
        double z = pz + Math.sin(angle) * ring;
        double dx = mob.getX() - x;
        double dz = mob.getZ() - z;
        double toPrey = Math.sqrt(mob.distanceToSqr(quarry.x, quarry.y, quarry.z));
        if (seat != PENDING && dx * dx + dz * dz < 2.5 * 2.5 || (seat == 0 && toPrey <= ring)) {
            plan.inPlace(seat);
        }
        boolean runs = quarry.headingX * quarry.headingX + quarry.headingZ * quarry.headingZ > SPOOKED_SQ && toPrey < 8.0;
        int hunters = pack.board.countTaken(CollectiveRole.VANGUARD, now) + pack.board.countTaken(CollectiveRole.FLANKER, now);
        // The others need a moment to come around
        boolean complete = plan.countInPlace() >= hunters && (pack.size() <= 1 || plan.age(now) >= 40L);
        plan.ready(complete, runs || toPrey < 3.0, now);
        SocialAct act = seat == 0 ? SocialAct.DRIVE_PREY : SocialAct.CIRCLE_PREY;
        cue.suggest(act).lookAt(px, quarry.y + 0.6, pz);
        if (seat != 0 || toPrey > ring) {
            cue.goTo(x, quarry.y, z, 1.5);
        }
    }
}
