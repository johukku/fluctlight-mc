package com.fluctlight.mc.society;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.EscapeMemory;
import com.fluctlight.mc.core.social.EscapeTracker;
import com.fluctlight.mc.core.social.HerdStyle;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Morale;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.ObservationLog;
import com.fluctlight.mc.core.social.Opportunity;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;

import java.util.UUID;

/**
 * What one mob knows and does as part of its group: whom it is with, what it heard, how it got away. Fills the
 * {@link SocialCue} of its mind; the mind decides whether to follow it.
 */
public final class SocialLife {
    /** One that grazes notices a hunter late; one that keeps watch sees it from afar. */
    private static final double GRAZING_SIGHT = 7.0;
    private static final double WATCHING_SIGHT = 16.0;
    private static final double ALARM_RADIUS = 10.0;
    private static final double EARSHOT = 10.0;
    private static final int EARS = 4;
    private static final int HOPS = 2;
    private static final long ALARM_TICKS = 80L;
    private static final long CALL_COOLDOWN = 100L;
    private static final int GLIMPSES = 3;
    /** How far from the one who calls the danger usually is. */
    private static final double USUAL_DISTANCE = 8.0;
    /** The start of one that scatters. */
    private static final double START = 0.30;
    private static final double START_HOP = 0.22;
    private static final double FAR = 14.0;
    private static final double YOUNG_RADIUS = 10.0;
    private static final double STRAYED = 9.0;
    private static final long SHIFT = 240L;
    private static final long LOST_AFTER = 200L;

    private final Mob mob;
    private final ObservationLog known;
    private final PackHunt pack;
    private final SquadConduct squad;
    private final KinGuard kin;
    private final VexBond vex;
    private final VillagerEcho echo;
    private VillageLife village;
    private VillageToss toss;
    private final DreadSense dread;
    private MonsterConduct conduct;
    private boolean conductKnown;
    private HerdStyle style;
    private final EscapeTracker flight = new EscapeTracker();
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    // Whom it is with
    private int counted;
    private double sumX;
    private double sumY;
    private double sumZ;
    private int company;
    private double centerX;
    private double centerY;
    private double centerZ;
    private long companyAt = Long.MIN_VALUE / 2;
    private long aloneUntil;
    private double youngDistance;
    private Mob youngNoticed;

    // What it heard and has yet to make sense of
    private Observation heard;
    private Mob heardFrom;
    private long heardLookAt;
    private int glimpses;
    private long lookUpUntil;
    private double lookX;
    private double lookZ;

    // The danger it knows of
    private long alarmUntil;
    private long callReadyAt;
    private double dangerX;
    private double dangerY;
    private double dangerZ;
    private EscapeMemory.Route route;
    private long routeAt;
    private boolean evading;
    private double evadeX;
    private double evadeZ;
    private int evadeTurn;
    private int deadEnds;
    private long blockedAt;
    private long toleratesUntil;
    private long ordeal;
    private BlockPos lastBlock;

    // Standing for someone
    private Mob young;
    private double youngX;
    private double youngY;
    private double youngZ;
    private long youngSeenAt = Long.MIN_VALUE / 2;
    private long youngLookAt;
    private boolean guarded;
    private long guardianLookAt;
    private boolean seesGuardian;

    // Behind a fence?
    private boolean kept;
    private BlockPos keptAt = BlockPos.ZERO;
    private long keptUntil;

    // Keeping watch
    private long watchedUntil = Long.MIN_VALUE / 2;

    public SocialLife(Mob mob) {
        this.mob = mob;
        UUID id = mob.getUUID();
        known = new ObservationLog(id.getMostSignificantBits(), id.getLeastSignificantBits());
        pack = new PackHunt(mob);
        squad = new SquadConduct(mob);
        kin = new KinGuard(mob);
        dread = new DreadSense(mob);
        vex = mob instanceof Vex v ? new VexBond(v) : null;
        echo = mob instanceof ZombieVillager z ? new VillagerEcho(z) : null;
    }

    public PackHunt pack() {
        return pack;
    }

    public SquadConduct squad() {
        return squad;
    }

    KinGuard kin() {
        return kin;
    }

    /**
     * How one of a kind with ways of its own goes about it; null for everyone else, and for those who only wage war
     * where there is to be none.
     */
    public MonsterConduct conduct() {
        if (!conductKnown) {
            conductKnown = true;
            conduct = MonsterConduct.of(mob);
        }
        return conduct == null || conduct.isWarlike() && FluctlightConfig.warScale() == FluctlightConfig.WarScale.OFF ? null : conduct;
    }

    /** What a warden near it does to it. */
    public DreadSense dread() {
        return dread;
    }

    public VillageToss toss() {
        if (toss == null && mob instanceof Villager villager) {
            toss = new VillageToss(villager);
        }
        return toss;
    }

    public void omitPreview(CompoundTag tag) {
        if (toss != null) {
            toss.omitPreview(tag);
        }
    }

    public void interruptToss() {
        if (toss != null) {
            toss.interrupt();
        }
    }

    public void actOnToss(ServerLevel level, boolean holds, long now) {
        if (toss != null) {
            toss.act(level, holds, now);
        }
    }

    /** Its part in a village, or null if it has none. */
    VillageLife village() {
        if (!Ecology.isOfVillage(mob)) {
            return null;
        }
        if (village == null) {
            village = new VillageLife(mob);
        }
        return village;
    }

    /** What ties a vex to its summoner; null for everyone else. */
    VexBond vex() {
        return vex;
    }

    /** Null for everyone but a zombie villager. */
    VillagerEcho echo() {
        return echo;
    }

    private HerdStyle style() {
        if (style == null) {
            style = Ecology.herdStyleOf(mob);
        }
        return style;
    }

    private long most() {
        return mob.getUUID().getMostSignificantBits();
    }

    private long least() {
        return mob.getUUID().getLeastSignificantBits();
    }

    // ---- Company --------------------------------------------------------------------------------------

    void beginCompany() {
        counted = 0;
        sumX = 0.0;
        sumY = 0.0;
        sumZ = 0.0;
        youngNoticed = null;
        youngDistance = YOUNG_RADIUS;
    }

    void meet(Mob mate, long now) {
        counted++;
        sumX += mate.getX();
        sumY += mate.getY();
        sumZ += mate.getZ();
        double d = mate.distanceTo(mob);
        if (mate.isBaby() && d < youngDistance && !isInGoodHands(mate, now)) {
            youngDistance = d;
            youngNoticed = mate;
        }
        squad.meet(mate, now);
    }

    /** Whether someone else already stands for that young one. */
    private boolean isInGoodHands(Mob little, long now) {
        if (mob.isBaby() || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        Collective group = SocietyDirector.of(level).groupOf(SocietyDirector.heart(mob));
        UUID id = little.getUUID();
        Opportunity duty = group == null ? null
                : group.board.takenFor(CollectiveRole.GUARDIAN, id.getMostSignificantBits(), id.getLeastSignificantBits(), now);
        return duty != null && !duty.isHeldBy(most(), least());
    }

    void endCompany(long now) {
        company = counted;
        if (company > 0) {
            // The rough middle of the bleating and trampling around, not who stands where
            centerX = Observation.roughly(sumX / company);
            centerY = sumY / company;
            centerZ = Observation.roughly(sumZ / company);
            companyAt = now;
        }
    }

    /** Whether it has not met any of its own for so long that they are no longer the ones it lives with. */
    boolean hasLostTheOthers(long now) {
        return company == 0 && now - companyAt > LOST_AFTER;
    }

    /** Has turned its back on the others: joins nobody for a while. */
    void stayAlone(long now) {
        aloneUntil = now + 2400L;
    }

    public long aloneUntil() {
        return aloneUntil;
    }

    // ---- What the mind asks ---------------------------------------------------------------------------

    /** How far away it would notice a hunter. */
    public double predatorSight(FluctlightState s) {
        return s.allegiance.role == CollectiveRole.SENTINEL ? WATCHING_SIGHT : GRAZING_SIGHT;
    }

    /** Whether people keep this animal behind a fence. Remembered for a while; shorter if it is free, it may be going home. */
    boolean isKept(ServerLevel level, long now) {
        BlockPos at = mob.blockPosition();
        if (now >= keptUntil || (!kept && at.distSqr(keptAt) > 36.0)) {
            kept = Ecology.isFencedIn(level, mob);
            keptAt = at;
            keptUntil = now + (kept ? 600L : 100L);
        }
        return kept;
    }

    boolean isKnownToBeKept(long now) {
        return kept && now < keptUntil;
    }

    /** Whether that one threatens someone this animal would stand up for. Costs no raycast. */
    public boolean isAfterMyKin(LivingEntity other, long now) {
        return kin.wardOf(other, now) != null;
    }

    /** Whether it is visibly after this one. */
    public boolean isHunting(LivingEntity prey) {
        return pack.isAfter(prey);
    }

    /**
     * Fills in what the group suggests. Runs after the senses, in every pass.
     *
     * @param doing what this animal has been doing until now
     * @return true if this must not wait for the next regular thought
     */
    public boolean perceive(ServerLevel level, FluctlightState s, MindPercept in, MindIntent doing, long now) {
        SocialCue cue = in.social;
        SocialAct before = cue.act;
        cue.clear();
        VillageLife ours = village();
        if (in.mustYield()) {
            if (ours != null && ours.isAlarmed(now) && !in.inBodilyDanger() && !in.heldByOwner()) {
                trackFlight(level, s, in, false, now); // back at work, but still finding out whether it is safe here
            } else {
                flight.abort();
            }
            evading = false;
            layDownDuty(level, s);
            return before != SocialAct.NONE;
        }
        trackFlight(level, s, in, doing == MindIntent.RETREAT, now);
        if (in.threat.knownWithin(now, 60L) && now >= alarmUntil) {
            knowExit(level, s, in, cue, now);
        }
        boolean moved = false;
        if (mob.getType().is(Ecology.HERDING)) {
            if (mob.isVehicle() || mob.isPassenger()) {
                evading = false; // whoever is on its back decides where the two of them go
            } else {
                herd(level, s, in, cue, now);
                moved = cue.act == SocialAct.STAND_GROUND && kin.stirred();
            }
        } else if (ours != null) {
            if (ours.isAlarmed(now) && !cue.hasExit) {
                dangerX = ours.dangerX();
                dangerY = ours.dangerY();
                dangerZ = ours.dangerZ();
                exitBy(recall(level, s, now), cue);
            }
            ours.answer(level, cue, in.drive, now);
            moved = ours.stirred();
        } else if (kin.answer(level, s, in, cue, now)) {
            moved = kin.stirred();
        } else if (Ecology.isWildHunter(mob) && !mob.isBaby()) {
            moved = pack.perceive(level, s, in, cue, now);
            if (cue.act == SocialAct.NONE) {
                regroup(cue, now);
            }
            if (cue.act == SocialAct.NONE) {
                pack.prowl(s, in, cue, now);
            }
        }
        return moved || cue.act != before;
    }

    private void layDownDuty(ServerLevel level, FluctlightState s) {
        if (s.allegiance.role == CollectiveRole.SENTINEL || s.allegiance.role == CollectiveRole.GUARDIAN) {
            s.allegiance.role = CollectiveRole.FOLLOWER;
            Collective group = SocietyDirector.of(level).groupOf(s);
            if (group != null) {
                group.board.releaseAll(most(), least());
            }
        }
    }

    /** The body reports how the last command went. */
    public void onResult(MindDecision d, MindActionResult result, long now) {
        if (d.intent == MindIntent.HUNT) {
            pack.onResult(result, now);
        }
        if (d.reason == MindReason.PROWLING && result == MindActionResult.BLOCKED) {
            pack.onTrailLost(now);
        }
        if (d.intent != MindIntent.RETREAT) {
            return;
        }
        if (result == MindActionResult.BLOCKED) {
            evading = false;
            if (d.reason == MindReason.SHELTERING_BEHIND && village != null) {
                village.refugeBlocked(now);
                return;
            }
            if (d.reason == MindReason.KNOWN_WAY_OUT) {
                if (route != null) {
                    SocietyDirector.heart(mob).escapes.blocked(route);
                    route = null;
                    routeAt = now + 60L;
                }
                return;
            }
            evadeTurn = evadeTurn == 0 ? 1 : (evadeTurn == 1 ? -1 : 0);
            blockedAt = now;
            if (++deadEnds >= 3) {
                // No way left, and still alive: whatever keeps it in keeps the hunter out
                deadEnds = 0;
                toleratesUntil = now + 400L;
                flight.abort(); // a corner is no way out
            }
        } else if (result == MindActionResult.SUCCEEDED) {
            evading = false;
            evadeTurn = 0;
            routeAt = Math.min(routeAt, now);
        }
    }

    // ---- What reaches it ------------------------------------------------------------------------------

    /** A call. It means nothing yet: only one who sees the others run has reason to run. */
    void hear(Observation what, Mob caller, long now) {
        if (!known.accept(what, now)) {
            return;
        }
        if (conduct() != null && conduct().hear((ServerLevel) mob.level(), what, caller, now)) {
            return;
        }
        switch (what.kind) {
            case DANGER -> {
                VillageLife ours = village();
                if (ours != null) {
                    ours.hear(what, caller, now);
                    return;
                }
                if (now < alarmUntil) {
                    return; // knows already
                }
                heard = what;
                heardFrom = caller;
                heardLookAt = now;
                glimpses = 0;
                lookUpUntil = now + style().lookUpTicks();
                lookX = what.matterX(USUAL_DISTANCE);
                lookZ = what.matterZ(USUAL_DISTANCE);
            }
            case ALL_CLEAR -> {
                VillageLife ours = village();
                if (ours != null) {
                    ours.relief(what, now);
                }
            }
            case PREY -> pack.hear(what);
            case RALLY, CHARGE -> squad.hear(what, caller, now);
            default -> {
            }
        }
    }

    /** It saw someone die that belonged to it. */
    void sawDeath(SocietyDirector director, LivingEntity dead, LivingEntity killer, long now) {
        FluctlightState s = SocietyDirector.heart(mob);
        UUID id = dead.getUUID();
        boolean commander = s.allegiance.isCommander(id.getMostSignificantBits(), id.getLeastSignificantBits());
        Morale.witnessDeath(s, id.getMostSignificantBits(), id.getLeastSignificantBits());
        SocietyDirector.remember((ServerLevel) mob.level(), s, FactType.SAW_COMRADE_FALL, dead.getName().getString());
        Collective group = director.groupOf(s);
        if (group != null) {
            group.remove(id.getMostSignificantBits(), id.getLeastSignificantBits());
        }
        if (s.allegiance.belongs() && s.allegiance.kind == CollectiveKind.SQUAD) {
            squad.sawFall(director, dead, killer, commander, now);
        }
        if (vex != null) {
            vex.sawDeath(director, s, dead, killer, now);
        }
        if (conduct() != null) {
            conduct().sawFall((ServerLevel) mob.level(), dead, killer, commander, now);
        }
    }

    /** It saw one of its own get away: that way must be a good one. */
    private void sawEscape(EscapeMemory.Route way, long now) {
        SocietyDirector.heart(mob).escapes.learn(way.world, way.gateX, way.gateY, way.gateZ, way.safeX, way.safeY, way.safeZ, true, now);
    }

    // ---- Getting away ---------------------------------------------------------------------------------

    private void trackFlight(ServerLevel level, FluctlightState s, MindPercept in, boolean running, long now) {
        if (mob.isPassenger() || mob.isLeashed() || now < toleratesUntil) {
            flight.abort();
            return;
        }
        if (running) {
            flight.flee(mob.getX(), mob.getZ(), now);
        }
        if (!flight.isFleeing()) {
            return;
        }
        if (in.threat.seenWithin(now, 5L) && mob.distanceToSqr(in.threat.x, in.threat.y, in.threat.z) < ALARM_RADIUS * ALARM_RADIUS) {
            flight.stillInDanger(now); // cornered is not escaped
        }
        BlockPos at = mob.blockPosition();
        if (!at.equals(lastBlock)) {
            lastBlock = at;
            if (Ecology.isGap(level, at)) {
                flight.passGap(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            }
        }
        if (flight.settle(Ecology.worldId(level), mob.getX(), mob.getY(), mob.getZ(), s.escapes, now)) {
            SocietyDirector.remember(level, s, FactType.FOUND_WAY_OUT, "");
            s.allegiance.overcame(ordeal);
            shareEscape(level, s, now);
        }
    }

    private void shareEscape(ServerLevel level, FluctlightState s, long now) {
        EscapeMemory.Route way = s.escapes.latest();
        if (way == null || !s.allegiance.belongs()) {
            return;
        }
        SocietyDirector director = SocietyDirector.of(level);
        director.forMates(mob, 12.0, 3, mate -> director.glance(mate, mob, now + 20L,
                () -> SocietyDirector.life(mate).sawEscape(way, now)));
    }

    /** The way out it would take from the danger it knows of. Thinks it over again now and then. */
    private EscapeMemory.Route recall(ServerLevel level, FluctlightState s, long now) {
        if (now >= routeAt) {
            routeAt = now + 10L;
            route = s.escapes.recall(Ecology.worldId(level), mob.getX(), mob.getY(), mob.getZ(), dangerX, dangerZ, now);
        }
        return route;
    }

    /** Any animal in danger remembers its ways out, herd or not. */
    private void knowExit(ServerLevel level, FluctlightState s, MindPercept in, SocialCue cue, long now) {
        dangerX = in.threat.x;
        dangerY = in.threat.y;
        dangerZ = in.threat.z;
        exitBy(recall(level, s, now), cue);
    }

    private void exitBy(EscapeMemory.Route way, SocialCue cue) {
        if (way != null) {
            boolean gate = way.gateAhead(mob.getX(), mob.getZ());
            cue.exit(gate ? way.gateX : way.safeX, gate ? way.gateY : way.safeY, gate ? way.gateZ : way.safeZ);
        }
    }

    // ---- Life in the herd -----------------------------------------------------------------------------

    private void herd(ServerLevel level, FluctlightState s, MindPercept in, SocialCue cue, long now) {
        SocietyDirector director = SocietyDirector.of(level);
        Collective group = director.groupOf(s);
        considerCall(director, group, now);
        boolean onKin = in.threatOnKin || (in.threatOnSelf && kin.isResolved(now));
        if (in.threatOnSelf || onKin) {
            toleratesUntil = 0L;
        }
        if (deadEnds > 0 && now - blockedAt > 200L) {
            deadEnds = 0;
        }
        cue.tolerates = now < toleratesUntil;
        if ((in.threatIsPredator || onKin) && in.threat.seenWithin(now, 30L) && !cue.tolerates) {
            double d = Math.sqrt(mob.distanceToSqr(in.threat.x, in.threat.y, in.threat.z));
            if (d > ALARM_RADIUS && !in.threatOnSelf && !onKin && now >= alarmUntil) {
                // Far off and minding its own business: does not let it out of its sight
                cue.suggest(SocialAct.KEEP_WATCH).lookAt(in.threat.x, in.threat.y + 0.7, in.threat.z);
                return;
            }
            boolean news = now >= alarmUntil;
            alarm(group, in.threat.x, in.threat.y, in.threat.z, now);
            if (now >= callReadyAt) {
                callReadyAt = now + CALL_COOLDOWN;
                int seq = group != null ? group.nextCall() : (int) now;
                if (news) {
                    ordeal = least() * 31L + seq;
                }
                director.call(mob, Observation.seen(Observation.Kind.DANGER, most(), least(), seq,
                        in.threat.most, in.threat.least, in.threat.x, in.threat.y, in.threat.z, now, ALARM_TICKS, HOPS),
                        SocialVoice.HERD_ALARM, EARSHOT, EARS, false, now);
            }
        }
        if (now < alarmUntil && !cue.tolerates) {
            answerAlarm(level, s, in, group, cue, now);
            return;
        }
        evading = false;
        if (guarded) {
            guarded = false;
            if (young != null && young.isAlive()) {
                SocietyDirector.remember(level, s, FactType.SHIELDED_YOUNG, "");
            }
        }
        young = null;
        if (now < lookUpUntil) {
            cue.suggest(SocialAct.LOOK_UP).lookAt(lookX, mob.getEyeY(), lookZ);
            return;
        }
        if (!keepWatch(s, group, cue, now)) {
            regroup(cue, now);
        }
    }

    private void alarm(Collective group, double x, double y, double z, long now) {
        if (now >= alarmUntil) {
            evading = false;
            evadeTurn = 0;
            routeAt = now;
            if (group != null) {
                group.board.releaseAll(most(), least()); // the watch is over
            }
        }
        boolean news = now >= alarmUntil;
        alarmUntil = now + ALARM_TICKS;
        dangerX = x;
        dangerY = y;
        dangerZ = z;
        if (news && style() == HerdStyle.SCATTER) {
            startUp(now);
        }
    }

    /** The first jump of one that scatters: off at once, each its own way. */
    private void startUp(long now) {
        HerdTactics.fanOut(mob.getX(), mob.getZ(), dangerX, dangerZ, style().fanAngle(least()), START, spot);
        Cortex.of(mob).leap(spot.x - mob.getX(), START_HOP, spot.z - mob.getZ(), now);
    }

    /** Heard a call: looks for the one who called. Behind a wall it stays a bleat from somewhere. */
    private void considerCall(SocietyDirector director, Collective group, long now) {
        if (heard == null || now < heardLookAt) {
            return;
        }
        if (!heard.isFresh(now) || now < alarmUntil || !heardFrom.isAlive()) {
            forgetCall();
            return;
        }
        switch (ServerTickBudgets.hasLineOfSightBudgeted(mob, heardFrom, false)) {
            case VISIBLE -> {
                Observation o = heard;
                forgetCall();
                ordeal = o.sourceLeast * 31L + o.seq;
                alarm(group, o.matterX(USUAL_DISTANCE), o.y, o.matterZ(USUAL_DISTANCE), now);
                if (o.mayBePassedOn(now) && now >= callReadyAt) {
                    callReadyAt = now + CALL_COOLDOWN;
                    director.call(mob, o, SocialVoice.HERD_ALARM, EARSHOT, EARS, false, now);
                }
            }
            case HIDDEN -> {
                heardLookAt = now + style().glimpseTicks();
                if (++glimpses >= GLIMPSES) {
                    forgetCall();
                }
            }
            case UNKNOWN -> heardLookAt = now + 1L;
        }
    }

    private void forgetCall() {
        heard = null;
        heardFrom = null;
    }

    private void answerAlarm(ServerLevel level, FluctlightState s, MindPercept in, Collective group, SocialCue cue, long now) {
        EscapeMemory.Route way = recall(level, s, now);
        if (way == null && mob.isBaby() && group != null) {
            way = wayOfGuardian(level, group, now);
        }
        exitBy(way, cue);
        cue.fan = style().fanAngle(least());
        cue.haste = style().haste();
        boolean guards = style().shieldsYoung() && !mob.isBaby() && group != null && guard(level, s, group, way, cue, now);
        // The one who shields a young one, or whoever else has it in it, may go further than standing there
        if (kin.answer(level, s, in, cue, now) || guards) {
            evading = false;
            return;
        }
        if (kin.hasItInIt(s, in) && !in.threat.knownWithin(now, ALARM_TICKS)) {
            // Only heard of it: turns to see for itself what frightens the others
            evading = false;
            cue.suggest(SocialAct.LOOK_UP).lookAt(dangerX, dangerY + 0.7, dangerZ);
            return;
        }
        double dx = mob.getX() - dangerX;
        double dz = mob.getZ() - dangerZ;
        if (way == null && !evading && dx * dx + dz * dz >= FAR * FAR) {
            cue.suggest(SocialAct.LOOK_UP).lookAt(dangerX, dangerY + 0.7, dangerZ);
            return;
        }
        if (way != null) {
            evading = false;
            cue.suggest(SocialAct.EVADE).goTo(cue.exitX, cue.exitY, cue.exitZ, 1.2);
            cue.remembered = true;
            return;
        }
        if (!evading) {
            evading = true;
            HerdTactics.fanOut(mob.getX(), mob.getZ(), dangerX, dangerZ, evadeTurn * Math.PI / 3.0 + cue.fan, style().run(), spot);
            evadeX = spot.x;
            evadeZ = spot.z;
        }
        cue.suggest(SocialAct.EVADE).goTo(evadeX, mob.getY(), evadeZ, 1.5);
    }

    /** A young one that knows no way of its own goes where the grown one beside it would go. */
    private EscapeMemory.Route wayOfGuardian(ServerLevel level, Collective group, long now) {
        Opportunity duty = group.board.takenFor(CollectiveRole.GUARDIAN, most(), least(), now);
        if (duty == null || !(level.getEntity(new UUID(duty.holderMost(), duty.holderLeast())) instanceof Mob guardian)
                || guardian.distanceToSqr(mob) > 36.0) {
            return null;
        }
        if (now >= guardianLookAt) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, guardian, false);
            guardianLookAt = now + (sight == Sight.UNKNOWN ? 1L : 10L);
            seesGuardian = sight == Sight.VISIBLE || (sight == Sight.UNKNOWN && seesGuardian);
        }
        if (!seesGuardian) {
            return null;
        }
        return SocietyDirector.heart(guardian).escapes.recall(Ecology.worldId(level),
                mob.getX(), mob.getY(), mob.getZ(), dangerX, dangerZ, now);
    }

    /** One grown animal per young one stays between it and the danger. Whoever is best placed, and willing. */
    private boolean guard(ServerLevel level, FluctlightState s, Collective group, EscapeMemory.Route way, SocialCue cue, long now) {
        if (SocietyDirector.share(mob) < 0.5f) {
            group.board.releaseAll(most(), least());
            return false;
        }
        if (young == null || !young.isAlive() || young.level() != level || now - youngSeenAt > 40L) {
            young = youngNoticed;
        }
        if (young == null || !young.isAlive()) {
            return false;
        }
        UUID id = young.getUUID();
        Opportunity others = group.board.takenFor(CollectiveRole.GUARDIAN, id.getMostSignificantBits(), id.getLeastSignificantBits(), now);
        if (others != null && !others.isHeldBy(most(), least())) {
            young = null;
            return false; // in good hands; there may be another one
        }
        if (now >= youngLookAt) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, young, false);
            youngLookAt = now + (sight == Sight.UNKNOWN ? 1L : 5L);
            if (sight == Sight.VISIBLE) {
                youngSeenAt = now;
                youngX = young.getX();
                youngY = young.getY();
                youngZ = young.getZ();
            }
        }
        if (now - youngSeenAt > 40L) {
            return false;
        }
        Opportunity duty = group.board.open(CollectiveRole.GUARDIAN, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                0, group.epoch(), now, 4L, 200L);
        if (duty == null) {
            return false;
        }
        if (!duty.isHeldBy(most(), least())) {
            float bond = s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits());
            double d = mob.distanceToSqr(youngX, youngY, youngZ);
            group.board.offer(duty, most(), least(),
                    (float) (s.warmth + 0.5f * s.boldness + bond - 0.08 * Math.sqrt(d)), group.epoch(), now);
            return false;
        }
        s.allegiance.role = CollectiveRole.GUARDIAN;
        guarded = true;
        HerdTactics.guardPost(youngX, youngZ, dangerX, dangerZ, way != null, cue.exitX, cue.exitZ,
                mob.getX(), mob.getZ(), spot);
        cue.suggest(SocialAct.SHIELD_YOUNG).goTo(spot.x, youngY, spot.z, 0.8).lookAt(dangerX, dangerY + 0.7, dangerZ);
        return true;
    }

    /** Whom it stands for right now, for others to see. */
    public Mob ward() {
        return guarded ? young : null;
    }

    private boolean keepWatch(FluctlightState s, Collective group, SocialCue cue, long now) {
        if (group == null || mob.isBaby() || group.size() < 2) {
            return false;
        }
        int seats = group.watchSeats();
        for (int seat = 0; seat < seats; seat++) {
            Opportunity duty = group.board.open(CollectiveRole.SENTINEL, 0L, 0L, seat, group.epoch(), now, 20L, SHIFT);
            if (duty == null) {
                return false;
            }
            if (duty.isHeldBy(most(), least())) {
                s.allegiance.role = CollectiveRole.SENTINEL;
                watchedUntil = now;
                // Looks outward, from side to side
                double base = company > 0 ? Math.atan2(mob.getZ() - centerZ, mob.getX() - centerX) : mob.getId();
                double angle = base + 1.1 * Math.sin(now / 40L * 1.3);
                cue.suggest(SocialAct.KEEP_WATCH).lookAt(mob.getX() + 6.0 * Math.cos(angle), mob.getEyeY() + 0.4,
                        mob.getZ() + 6.0 * Math.sin(angle));
                return true;
            }
            if (!duty.isTaken()) {
                float rested = (float) Math.min(1.0, (now - watchedUntil) / 1200.0);
                group.board.offer(duty, most(), least(), 0.5f * s.curiosityTrait + 0.2f * s.boldness + rested, group.epoch(), now);
            }
        }
        if (s.allegiance.role == CollectiveRole.SENTINEL) {
            s.allegiance.role = CollectiveRole.FOLLOWER;
        }
        return false;
    }

    private void regroup(SocialCue cue, long now) {
        if (company > 0 && now - companyAt <= 60L
                && mob.distanceToSqr(centerX, centerY, centerZ) > STRAYED * STRAYED) {
            cue.suggest(SocialAct.REGROUP).goTo(centerX, centerY, centerZ, 5.0);
        }
    }

    // ---- For tests and tools --------------------------------------------------------------------------

    public boolean isAlarmed(long now) {
        return now < alarmUntil || (village != null && village.isAlarmed(now));
    }

    /** Whether it guards a village against that one right now. */
    public boolean isGuardingAgainst(Entity foe) {
        return village != null && village.isAfter(foe);
    }

    public static SocialLife of(Mob mob) {
        return Cortex.of(mob).society();
    }

    static boolean isAlive(Entity e) {
        return e instanceof LivingEntity living && living.isAlive() && !living.isRemoved();
    }
}
