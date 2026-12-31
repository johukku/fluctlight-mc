package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Morale;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.Opportunity;
import com.fluctlight.mc.core.social.OrderGate;
import com.fluctlight.mc.core.social.SoulSurge;
import com.fluctlight.mc.core.social.SquadRank;
import com.fluctlight.mc.server.FluctlightServerHandler;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * How a member of a squad behaves in a fight: holds together and shoots past its friends, falls back and rallies,
 * goes after the one who killed its captain, or walks away for good. Which of these it is follows from its
 * {@link MoraleStance}; nothing here looks at what kind of captain it had.
 */
public final class SquadConduct {
    private static final double FALL_BACK = 12.0;
    private static final double RALLIED_WITHIN = 3.0;
    private static final double CORNERED_SQ = 4.0 * 4.0;
    private static final double SIGHT_SQ = 24.0 * 24.0;
    private static final double STRAYED_SQ = 11.0 * 11.0;
    private static final double EARSHOT = 32.0;
    private static final long FOE_KNOWN_FOR = 100L;
    private static final long CULPRIT_KNOWN_FOR = 300L;
    private static final long ROUT_MAX = 300L;
    /** One too badly hurt to go back stays out of it for so long, then sees to itself. */
    private static final long RECOVERY_MAX = 600L;
    /** Falling back twice within this time is still the same danger. */
    private static final long SAME_FIGHT = 1200L;
    private static final long WALK_AWAY = 200L;
    private static final long CHARGE_COOLDOWN = 300L;
    private static final long COMRADE_SEEN_FOR = 60L;
    private static final int COMRADES = 6;
    private static final long MISSED_FOR = 1200L;

    private final Mob mob;
    private final Sighting foe = new Sighting();
    private final Sighting culprit = new Sighting();
    private final Sighting captain = new Sighting();
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    // Whom it saw lately, and whether they were running
    private final Mob[] comrades = new Mob[COMRADES];
    private final long[] comradeSeenAt = new long[COMRADES];
    private final boolean[] comradeRan = new boolean[COMRADES];
    private int comradeCursor;
    private int metCursor;
    private int glanceAt;

    private long foeLookAt;
    private long culpritLookAt;
    private long captainLookAt;
    private long chargeReadyAt;

    private String fallenCaptain = "";
    private double rallyX;
    private double rallyY;
    private double rallyZ;
    private long routedAt;
    private long fight;
    private long fightUntil;
    private long rallyReachedAt;
    private boolean atRally;
    private boolean hasRally;
    private long rallyChosenAt;
    private long provokedUntil;
    private long missedSince = -1L;
    private long meetAt;
    private long walkAwayUntil;
    private double musterX;
    private double musterY;
    private double musterZ;
    private long musterUntil;

    SquadConduct(Mob mob) {
        this.mob = mob;
    }

    // ---- Perception -----------------------------------------------------------------------------------

    /** Someone of its squad is around. Whether it sees them is another matter: one look per step. */
    void meet(Mob mate, long now) {
        if (metCursor++ != glanceAt || Ecology.kindOf(mob) != CollectiveKind.SQUAD) {
            return;
        }
        if (ServerTickBudgets.hasLineOfSightBudgeted(mob, mate, false) != Sight.VISIBLE) {
            return;
        }
        int slot = -1;
        for (int i = 0; i < COMRADES; i++) {
            if (comrades[i] == mate) {
                slot = i;
            }
        }
        if (slot < 0) {
            slot = comradeCursor;
            comradeCursor = (comradeCursor + 1) % COMRADES;
        }
        comrades[slot] = mate;
        comradeSeenAt[slot] = now;
        comradeRan[slot] = SocietyDirector.life(mate).squad().isRunning(now);
    }

    void forgetMates() {
        java.util.Arrays.fill(comrades, null);
    }

    /** Visibly on the run. */
    boolean isRunning(long now) {
        return (SocietyDirector.heart(mob).allegiance.stance == MoraleStance.ROUTED && !atRally) || now < walkAwayUntil;
    }

    void meetCaptain(SocietyDirector director, FluctlightState s, Collective group, long now) {
        glanceAt = metCursor == 0 ? 0 : (glanceAt + 1) % metCursor;
        metCursor = 0;
        if (group.kind != CollectiveKind.SQUAD) {
            return;
        }
        Allegiance a = s.allegiance;
        boolean leads = isSelf(a.commanderMost, a.commanderLeast);
        if (captain.visible() || leads || !a.hasCommander() || a.commanderLost || missedSince < 0L) {
            missedSince = now;
        } else if (now - missedSince > MISSED_FOR) {
            a.forgetCommander(); // never came back; nobody knows why
            captain.forget();
        }
        long most = group.leaderMost();
        long least = group.leaderLeast();
        if (!group.hasLeader() || a.isCommander(most, least) || (a.hasCommander() && !a.commanderLost) || now < meetAt) {
            return;
        }
        meetAt = now + 40L;
        if (isSelf(most, least)) {
            a.follow(most, least);
        } else if (((ServerLevel) mob.level()).getEntity(new UUID(most, least)) instanceof Mob leader
                && mob.distanceToSqr(leader) <= SIGHT_SQ) {
            director.glance(mob, leader, now + 20L, () -> {
                if (s.allegiance.isIn(group.idMost, group.idLeast)) {
                    follow(s, leader);
                }
            });
        }
    }

    private boolean isSelf(long most, long least) {
        UUID own = mob.getUUID();
        return most == own.getMostSignificantBits() && least == own.getLeastSignificantBits();
    }

    /** Follows someone it sees from now on. What it thinks of a captain it never met shows in the first look at them. */
    private void follow(FluctlightState s, Mob leader) {
        UUID id = leader.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        s.allegiance.follow(most, least);
        // Still what any two of their kinds are to each other: nothing has happened between them yet
        float strangers = FluctlightServerHandler.baselineLambda(mob, leader);
        if (Math.abs(s.getLambda(most, least) - strangers) < 0.02f || (s.findSlot(most, least) < 0 && s.findArchiveSlot(most, least) < 0)) {
            FluctlightState theirs = SocietyDirector.heart(leader);
            float regard = Morale.regardFor(theirs.warmth, theirs.boldness);
            s.forceSetLambda(most, least, regard, regard);
        }
    }

    /** What it can tell about the moment, for its morale. */
    void describe(FluctlightState s, Morale.Scene scene, long now) {
        scene.clear();
        Allegiance a = s.allegiance;
        scene.groupDeficit = a.groupXCurr;
        int seen = 0;
        int running = 0;
        for (int i = 0; i < COMRADES; i++) {
            if (comrades[i] == null) {
                continue;
            }
            if (!comrades[i].isAlive() || comrades[i].isRemoved() || now - comradeSeenAt[i] > COMRADE_SEEN_FOR) {
                comrades[i] = null; // the dead would keep each other in memory
                continue;
            }
            seen++;
            running += comradeRan[i] ? 1 : 0;
        }
        scene.fleeingShare = seen == 0 ? 0.0f : (float) running / seen;
        if (a.hasCommander()) {
            scene.commanderLambda = s.getLambda(a.commanderMost, a.commanderLeast);
            scene.commanderNear = !a.commanderLost && captain.knownWithin(now, 100L) && mob.distanceToSqr(captain.x, captain.y, captain.z) < 256.0;
        }
        scene.atRally = atRally || WarBanners.isNear(mob);
    }

    /** It saw one of its squad fall. If it also sees who did it, it will know them. */
    void sawFall(SocietyDirector director, LivingEntity dead, LivingEntity killer, boolean commander, long now) {
        if (commander) {
            captain.forget();
            fallenCaptain = dead.getName().getString();
            fallBackFrom(dead.getX(), dead.getY(), dead.getZ(), mob.getX(), mob.getZ());
        }
        if (killer != null && killer != mob && killer.isAlive() && !mob.isAlliedTo(killer)
                && !isComrade(SocietyDirector.heart(mob), killer)) {
            director.glance(mob, killer, now + 40L, () -> {
                UUID id = killer.getUUID();
                culprit.look(Sight.VISIBLE, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                        killer.getX(), killer.getY(), killer.getZ(), 0.0, 0.0, killer.level().getGameTime());
                if (commander) {
                    // Everyone who saw both comes to think of the same place
                    fallBackFrom(killer.getX(), dead.getY(), killer.getZ(), dead.getX(), dead.getZ());
                }
            });
        }
    }

    private void fallBackFrom(double dangerX, double y, double dangerZ, double fromX, double fromZ) {
        HerdTactics.away(fromX, fromZ, dangerX, dangerZ, FALL_BACK, spot);
        rallyX = spot.x;
        rallyY = y;
        rallyZ = spot.z;
        hasRally = true;
        rallyChosenAt = mob.level().getGameTime();
    }

    /** Hit. One that has fallen back does not stand and take it: it shoots back, or goes farther. */
    void onHurt(LivingEntity attacker, long now) {
        if (attacker != null && now < walkAwayUntil) {
            if (now - rallyChosenAt > 20L) {
                fallBackFrom(attacker.getX(), mob.getY(), attacker.getZ(), mob.getX(), mob.getZ());
            }
            return;
        }
        if (attacker == null || !atRally || SocietyDirector.heart(mob).allegiance.stance != MoraleStance.ROUTED) {
            return;
        }
        provokedUntil = now + 60L;
        if (!foe.visible() && now - rallyChosenAt > 40L) {
            atRally = false;
            routedAt = now;
            fallBackFrom(attacker.getX(), mob.getY(), attacker.getZ(), mob.getX(), mob.getZ());
        }
    }

    void hear(Observation what, Mob caller, long now) {
        FluctlightState s = SocietyDirector.heart(mob);
        UUID id = caller.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (!s.allegiance.belongs() || !s.allegiance.sharesGroupWith(SocietyDirector.heart(caller).allegiance)) {
            return;
        }
        if (what.kind == Observation.Kind.RALLY) {
            if (s.allegiance.stance != MoraleStance.AVENGING) {
                musterX = what.x;
                musterY = what.y;
                musterZ = what.z;
                musterUntil = now + 100L;
                rallyX = what.x;
                rallyY = what.y;
                rallyZ = what.z;
                hasRally = true;
                rallyChosenAt = now;
            }
            // Someone leads again. That soothes, but whether they are liked is for later days to tell
            s.allegiance.grief *= 0.7f;
            SocietyDirector.of((ServerLevel) mob.level()).glance(mob, caller, now + 40L, () -> follow(s, caller));
        } else if (heeds(s, s.getLambda(most, least), what.seq, now)) {
            musterX = what.x;
            musterY = what.y;
            musterZ = what.z;
            musterUntil = now + 100L;
        }
    }

    /** Whether it comes when the captain calls to the charge. Whoever is before its eyes has a say in that. */
    private boolean heeds(FluctlightState s, float callerLambda, int order, long now) {
        LegionConduct soldier = LegionConduct.of(mob);
        if (soldier != null) {
            return soldier.weighs(s, callerLambda, order, now);
        }
        LivingEntity target = mob.getTarget();
        UUID id = target == null ? null : target.getUUID();
        return OrderGate.obeys(s, callerLambda, id == null ? 0.0f : s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits()));
    }

    // ---- What becomes of it ---------------------------------------------------------------------------

    void onChange(SocietyDirector director, ServerLevel level, FluctlightState s, Morale.Change change, long now) {
        LegionConduct soldier = LegionConduct.of(mob);
        if (soldier != null) {
            soldier.noteChange(change, now);
        }
        switch (change) {
            case ROUTED -> {
                routedAt = now;
                if (now >= fightUntil) {
                    fight = now;
                }
                fightUntil = now + SAME_FIGHT;
                atRally = false;
                if (!hasRally || now - rallyChosenAt > 200L) {
                    Sighting from = foe.known() ? foe : captain;
                    fallBackFrom(from.known() ? from.x : mob.getX() - 1.0, mob.getY(),
                            from.known() ? from.z : mob.getZ(), mob.getX(), mob.getZ());
                }
                SocialVoice.SQUAD_ROUT.utter(mob);
            }
            case RALLIED -> {
                atRally = false;
                hasRally = false;
                fightUntil = now + SAME_FIGHT;
                if (s.allegiance.overcame(s.allegiance.groupLeast ^ fight)) {
                    SocietyDirector.remember(level, s, FactType.RALLIED, "");
                }
            }
            case SWORE -> {
                atRally = false;
                hasRally = false;
                if (s.allegiance.stance == MoraleStance.AVENGING) {
                    Cortex.of(mob).kindle(SoulSurge.Cause.AVENGING, null, now);
                    SocialVoice.SQUAD_VENGEANCE.utter(mob);
                    SocietyDirector.remember(level, s, FactType.SWORE_VENGEANCE, fallenCaptain);
                }
            }
            case DESERTED -> {
                walkAwayUntil = now + WALK_AWAY;
                routedAt = now;
                Sighting from = foe.known() ? foe : culprit;
                fallBackFrom(from.known() ? from.x : mob.getX() - 1.0, mob.getY(),
                        from.known() ? from.z : mob.getZ(), mob.getX(), mob.getZ());
                SocialVoice.SQUAD_DESERTION.utter(mob);
                SocietyDirector.remember(level, s, FactType.LEFT_THE_GROUP, "");
                director.leave(mob, s);
                SocietyDirector.life(mob).stayAlone(now);
            }
            case SETTLED -> culprit.forget();
            default -> {
            }
        }
    }

    // ---- What the body does ---------------------------------------------------------------------------

    /**
     * Whether the squad has something to do for this body now. Called in every goal pass; also keeps track of the
     * enemy, because vanilla forgets its target the moment another goal takes over.
     */
    public boolean wants(ServerLevel level, FluctlightState s, long now) {
        if (now < walkAwayUntil) {
            return true;
        }
        Allegiance a = s.allegiance;
        if (!a.belongs() || a.kind != CollectiveKind.SQUAD || Ecology.kindOf(mob) != CollectiveKind.SQUAD) {
            return false;
        }
        lookAround(level, s, now);
        elect(level, s, now);
        LegionConduct soldier = LegionConduct.of(mob);
        if (soldier != null && (soldier.isStandingAside(now) || soldier.errand().wants(level, s, now))) {
            return true;
        }
        return switch (a.stance) {
            case ROUTED -> !atRally || now - rallyReachedAt < RECOVERY_MAX;
            case AVENGING -> resolve(level, culprit, CULPRIT_KNOWN_FOR, now) != null || resolve(level, foe, FOE_KNOWN_FOR, now) != null;
            default -> resolve(level, foe, FOE_KNOWN_FOR, now) != null || now < musterUntil && !isAt(musterX, musterY, musterZ, 6.0)
                    || hasStrayed(now);
        };
    }

    public void perform(ServerLevel level, FluctlightState s, long now) {
        BodyController body = BodyController.of(mob);
        Allegiance a = s.allegiance;
        if (now < walkAwayUntil) {
            body.spare(mob.getTarget());
            if (body.walkTo(rallyX, rallyY, rallyZ, 1.1, 2.0, PathLane.COMPANION, now) == MindActionResult.BLOCKED) {
                walkAwayUntil = now; // no way farther: on its own from here
            }
            return;
        }
        LegionConduct soldier = LegionConduct.of(mob);
        if (soldier != null && soldier.isStandingAside(now)) {
            soldier.standAside(now);
            return;
        }
        if (soldier != null && soldier.errand().isUnderWay()) {
            soldier.errand().perform(level, now);
            return;
        }
        LivingEntity enemy = a.stance == MoraleStance.AVENGING ? resolve(level, culprit, CULPRIT_KNOWN_FOR, now) : null;
        Sighting where = enemy != null ? culprit : foe;
        if (enemy == null) {
            enemy = resolve(level, foe, FOE_KNOWN_FOR, now);
        }
        if (a.stance == MoraleStance.ROUTED) {
            boolean cornered = enemy != null && foe.visible() && atRally
                    && (mob.distanceToSqr(enemy) < CORNERED_SQ || now < provokedUntil);
            if (!cornered) {
                fallBack(body, now);
                return;
            }
        }
        if (enemy != null) {
            body.engage(enemy);
            body.combat().attack(enemy, new Vec3(where.expectedX(now), where.y, where.expectedZ(now)), 1.0,
                    PathLane.COMPANION, CombatActuator.Purpose.NONE, now);
            Cortex.of(mob).riding().joinIn(enemy, now);
            charge(level, s, where, now);
            return;
        }
        if (now < musterUntil) {
            body.walkTo(musterX, musterY, musterZ, 1.0, 5.0, PathLane.COMPANION, now);
        } else if (hasStrayed(now)) {
            body.lookAt(captain, 20.0f, 20.0f, now);
            body.walkTo(captain, 0.9, 6.0, PathLane.AMBIENT, now);
        }
    }

    private void fallBack(BodyController body, long now) {
        body.spare(mob.getTarget());
        body.combat().standDown();
        if (!atRally) {
            if (!hasRally) { // running since before the world was loaded
                routedAt = now;
                fallBackFrom(foe.known() ? foe.x : mob.getX() - 1.0, mob.getY(), foe.known() ? foe.z : mob.getZ(), mob.getX(), mob.getZ());
            }
            MindActionResult way = body.walkTo(rallyX, rallyY, rallyZ, 1.2, RALLIED_WITHIN, PathLane.URGENT, now);
            // As far as it gets is far enough
            atRally = way == MindActionResult.SUCCEEDED || way == MindActionResult.BLOCKED || now - routedAt > ROUT_MAX;
            rallyReachedAt = now;
            return;
        }
        body.halt();
        if (foe.known()) {
            body.lookAt(foe, 20.0f, 20.0f, now);
        }
    }

    /** The captain gives the word now and then; whether they come is up to them. */
    private void charge(ServerLevel level, FluctlightState s, Sighting where, long now) {
        if (s.allegiance.role != CollectiveRole.LEADER || now < chargeReadyAt || !where.visible()) {
            return;
        }
        chargeReadyAt = now + CHARGE_COOLDOWN;
        announce(level, s, Observation.Kind.CHARGE, SocialVoice.SQUAD_CHARGE, now);
    }

    private void announce(ServerLevel level, FluctlightState s, Observation.Kind kind, SocialVoice voice, long now) {
        SocietyDirector director = SocietyDirector.of(level);
        Collective group = director.groupOf(s);
        if (group == null) {
            return;
        }
        UUID id = mob.getUUID();
        director.call(mob, Observation.seen(kind, id.getMostSignificantBits(), id.getLeastSignificantBits(), group.nextCall(),
                0L, 0L, mob.getX(), mob.getY(), mob.getZ(), now, 100L, 1), voice, EARSHOT, group.kind.maxMembers(), true, now);
    }

    /** A squad that knows its captain is dead finds a new one: among those who held out or came together again. */
    private void elect(ServerLevel level, FluctlightState s, long now) {
        Allegiance a = s.allegiance;
        if (!a.commanderLost && a.hasCommander() || !(atRally || a.stance == MoraleStance.HOLDING)) {
            return;
        }
        Collective group = SocietyDirector.of(level).groupOf(s);
        if (group == null || group.size() < 2 || group.hasLeader()) {
            return;
        }
        boolean officer = mob.getType().is(Ecology.SQUAD_OFFICERS);
        if (!officer && mob instanceof PatrollingMonster p && !p.canBeLeader()) {
            return; // nobody follows a beast, or a witch
        }
        UUID id = mob.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        Opportunity lead = group.board.open(CollectiveRole.LEADER, 0L, 0L, 0, group.epoch(), now, 40L, 100L);
        if (lead == null) {
            return;
        }
        if (!lead.isHeldBy(most, least)) {
            group.board.offer(lead, most, least, SquadRank.bid(s, officer), group.epoch(), now);
            return;
        }
        group.setLeader(most, least);
        a.role = CollectiveRole.LEADER;
        a.follow(most, least);
        a.grief = FluctlightMath.clamp01(a.grief * 0.7f);
        if (!officer && mob instanceof PatrollingMonster p) {
            p.setPatrolLeader(true); // an officer needs no such sign
        }
        announce(level, s, Observation.Kind.RALLY, SocialVoice.SQUAD_RALLY, now);
    }

    // ---- Eyes -----------------------------------------------------------------------------------------

    private void lookAround(ServerLevel level, FluctlightState s, long now) {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive() && !isComrade(s, target)) {
            UUID id = target.getUUID();
            if (!foe.is(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
                foe.forget();
                foeLookAt = now;
            }
            if (!foe.known() && now >= foeLookAt) {
                foeLookAt = now + look(foe, target, now);
            }
        } else if (foe.known() && !foe.knownWithin(now, 2L * FOE_KNOWN_FOR)) {
            foe.forget();
        }
        if (culprit.known() && !culprit.knownWithin(now, CULPRIT_KNOWN_FOR)) {
            culprit.forget();
        }
        if (foe.known() && now >= foeLookAt) {
            foeLookAt = now + look(foe, level.getEntity(new UUID(foe.most, foe.least)), now);
        }
        if (culprit.known() && now >= culpritLookAt) {
            culpritLookAt = now + look(culprit, level.getEntity(new UUID(culprit.most, culprit.least)), now);
        }
        Allegiance a = s.allegiance;
        if (a.hasCommander() && !a.commanderLost && now >= captainLookAt
                && !a.isCommander(mob.getUUID().getMostSignificantBits(), mob.getUUID().getLeastSignificantBits())) {
            UUID id = new UUID(a.commanderMost, a.commanderLeast);
            net.minecraft.world.entity.Entity chief = level.getEntity(id);
            long next = look(captain, chief, id, now);
            captainLookAt = now + (next == 2L ? 2L : 20L);
            if (captain.visible() && chief instanceof Mob m && !a.sharesGroupWith(SocietyDirector.heart(m).allegiance)) {
                a.forgetCommander(); // turned its back on them, and they see it
                captain.forget();
            }
        }
    }

    private boolean isComrade(FluctlightState s, LivingEntity e) {
        return e instanceof Mob m && s.allegiance.sharesGroupWith(SocietyDirector.heart(m).allegiance);
    }

    private long look(Sighting who, net.minecraft.world.entity.Entity e, long now) {
        return e == null ? look(who, null, new UUID(who.most, who.least), now) : look(who, e, e.getUUID(), now);
    }

    /** @return ticks until the next look */
    private long look(Sighting who, net.minecraft.world.entity.Entity e, UUID id, long now) {
        Sight sight = e instanceof LivingEntity living && living.isAlive() && mob.distanceToSqr(e) <= SIGHT_SQ
                ? ServerTickBudgets.hasLineOfSightBudgeted(mob, e, false) : Sight.HIDDEN;
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (sight == Sight.VISIBLE) {
            Vec3 v = e.getKnownMovement();
            who.look(sight, most, least, e.getX(), e.getY(), e.getZ(), v.x, v.z, now);
        } else {
            who.look(sight, most, least, 0.0, 0.0, 0.0, 0.0, 0.0, now);
        }
        return sight == Sight.UNKNOWN ? 2L : 10L;
    }

    private LivingEntity resolve(ServerLevel level, Sighting who, long within, long now) {
        return who.knownWithin(now, within) && level.getEntity(new UUID(who.most, who.least)) instanceof LivingEntity e
                && e.isAlive() && mob.canAttack(e) && mayFight(e) ? e : null;
    }

    /** A soldier asks the treaties again and again: when peace is made, the fight is over. */
    private boolean mayFight(LivingEntity e) {
        LegionConduct soldier = LegionConduct.of(mob);
        return soldier == null || soldier.isFoe(e);
    }

    private boolean hasStrayed(long now) {
        return captain.seenWithin(now, 100L) && mob.distanceToSqr(captain.x, captain.y, captain.z) > STRAYED_SQ;
    }

    private boolean isAt(double x, double y, double z, double within) {
        return mob.distanceToSqr(x, y, z) <= within * within;
    }

    /** Whether it means to fight, as far as its squad is concerned: neither running nor on its way home. */
    public boolean isSteady(long now) {
        return now >= walkAwayUntil && SocietyDirector.heart(mob).allegiance.stance != MoraleStance.ROUTED;
    }

    // ---- For tests and tools --------------------------------------------------------------------------

    public boolean isAtRally() {
        return atRally;
    }

    public boolean hasWalkedAway(long now) {
        return now < walkAwayUntil;
    }

    public Vec3 rallyPlace() {
        return new Vec3(rallyX, rallyY, rallyZ);
    }
}
