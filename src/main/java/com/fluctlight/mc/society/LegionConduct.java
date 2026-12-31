package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.FluctlightOverrideGoal;
import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.ai.body.SafeGround;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CavalryPosture;
import com.fluctlight.mc.core.legion.Deed;
import com.fluctlight.mc.core.legion.DeedLog;
import com.fluctlight.mc.core.legion.ForceBalance;
import com.fluctlight.mc.core.legion.FormationDoctrine;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.OrderRefusal;
import com.fluctlight.mc.core.legion.RelationPolicy;
import com.fluctlight.mc.core.legion.VisorPolicy;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.mind.DyadAct;
import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.GazeEase;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Morale;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.core.social.OrderGate;
import com.fluctlight.mc.entity.legion.RealmBolt;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * How a soldier of one of the realms fights. Whether it stands alone, in its squad or sits on a horse, everyone who
 * leads its body in a fight ends up in {@link #lead}; what each arm does there is told in {@link LegionArms} and, for
 * the charge, in {@link LegionRider}.
 *
 * A blow is begun once and then runs by the clock of its {@link WeaponBeat}: whom it hurts is decided in the very tick
 * in which it lands, by where everyone is then, what the treaties say then, and whether there is a wall between them.
 */
public final class LegionConduct extends MonsterConduct {
    static final long STAGGERED = 30L;
    static final double KNOCK_ASIDE = 0.42;
    private static final double KNOCK_UP = 0.24;

    private static final int COMPANY = 12;
    private static final int STRANGERS = 6;
    private static final double STRANGER_WITHIN = 8.0;
    private static final long KNOWN_FOR = 100L;
    /** What it saw so short a time ago still counts when there is no raycast left for another look. */
    private static final long SEEN_JUST_NOW = 6L;
    /** Whoever has not been told to fight for longer than this has stopped. */
    private static final long LED = 2L;
    /** So long before it lands a blow has its direction. Whoever steps aside then is missed. */
    private static final int AIM_IS_SET = 3;
    private static final long REST = 5L;
    private static final double SIDLES_WITHIN = 3.2;
    private static final double ON_THE_SPOT = 0.45;
    private static final double HALF_PACE = 0.55;
    private static final long PATIENCE = 20L;
    /** Half a body, the bolt, and what a drilled shooter is off by. An open wall leaves a little more than that. */
    private static final double DRILLED_LANE = 0.72;

    private static final long VISOR_INTERVAL = 5L;
    private static final long FACE_HIDDEN_FOR = 30L;
    private static final double VIEW_CONE = Math.cos(Math.toRadians(60.0));
    private static final long GREETING = 36L;
    private static final long GREETING_PAUSE = 500L;
    private static final long LEASE_INTERVAL = 40L;
    private static final float DEEP_HATRED = -0.30f;
    /** So far back goes one on foot who will not fight. */
    private static final double STEPS_ASIDE = 7.0;

    final RetainerEntity soldier;
    private final LegionArms arms;
    private final LegionRider rider;
    private LegionLine ownLine;
    private final LegionArms bannerArms;
    private final BannerErrand errand;
    private final OrderRefusal refusal = new OrderRefusal();
    private final DeedLog deeds = new DeedLog();
    /** Number of the last order it has heard; of its own ones if it has no squad. */
    private int order;
    private double asideX;
    private double asideZ;
    private boolean carried;

    // Whom it is with, as of the last look around
    private final RetainerEntity[] company = new RetainerEntity[COMPANY];
    private int companySize;
    private final LivingEntity[] strangers = new LivingEntity[STRANGERS];
    private int strangerCount;
    private LivingEntity menace;
    /** The dearest of those who serve the enemy, if anyone there is dear to it at all. */
    private LivingEntity across;

    // The fight
    private long ledAt = Long.MIN_VALUE / 2;
    private LivingEntity opponent;
    private CombatActuator.Purpose purpose = CombatActuator.Purpose.NONE;
    private UUID sawWho;
    private long sawAt = Long.MIN_VALUE / 2;
    private long staggeredUntil = Long.MIN_VALUE / 2;

    // The blow under way
    private LivingEntity aimed;
    private float aimYaw;
    private long nextBlowAt;
    private long steppedAt = Long.MIN_VALUE / 2;
    private boolean kneels;
    private double bestLeft;
    private long betterAt;
    private long triedAt = Long.MIN_VALUE / 2;

    // Face
    private long visorAt;
    private long hidesUntil = Long.MIN_VALUE / 2;
    /** To whom it shows the face it hides from others. */
    private UUID trusted;
    private LivingEntity dearest;
    private UUID greeted;
    private long greetedAt = Long.MIN_VALUE / 2;
    private long leaseAt;

    LegionConduct(RetainerEntity soldier) {
        super(soldier);
        this.soldier = soldier;
        rider = soldier.legionClass().mounted() ? new LegionRider(this) : null;
        arms = LegionArms.of(this);
        bannerArms = LegionArms.withBanner(this);
        errand = new BannerErrand(this);
    }

    /** Null for everyone who is no soldier. */
    public static LegionConduct of(Mob mob) {
        return mob instanceof RetainerEntity && SocietyDirector.life(mob).conduct() instanceof LegionConduct own ? own : null;
    }

    // ---- What makes it one of its kind ----------------------------------------------------------------

    /** Soldiers defend themselves also where nobody wages war; only squads are not formed there. */
    @Override
    protected boolean isWarlike() {
        return false;
    }

    /** Nobody in particular: what passes between soldiers passes within their squad. */
    @Override
    protected boolean isMate(Mob other) {
        return false;
    }

    @Override
    protected double earshot() {
        return 16.0;
    }

    @Override
    protected boolean spares(FluctlightState s, LivingEntity target) {
        return !isFoe(target);
    }

    @Override
    protected LivingEntity chooses(LivingEntity wanted, long now) {
        RelationPolicy.Relation relation = RealmTreaties.relation(mob, wanted);
        boolean mayBe = relation == RelationPolicy.Relation.HOSTILE
                || relation == RelationPolicy.Relation.NEUTRAL && RealmTreaties.nationOf(wanted) == NationId.NONE;
        return mayBe && !turnsFrom(wanted, now) ? wanted : null;
    }

    /** It has said no to this one, or stands aside for a moment and is after nobody who has not struck it. */
    private boolean turnsFrom(LivingEntity wanted, long now) {
        UUID id = wanted.getUUID();
        return refusal.standsDown(now) && wanted != mob.getLastHurtByMob()
                || refusal.holds(id.getMostSignificantBits(), id.getLeastSignificantBits(), order, lambda(SocietyDirector.heart(mob), wanted), now);
    }

    @Override
    void hurt(ServerLevel level, LivingEntity attacker, long now) {
        if (attacker != null && RealmTreaties.isHostile(mob, attacker)) {
            refusal.rouse();
        }
    }

    @Override
    protected boolean engages(ServerLevel level, LivingEntity enemy, long now) {
        if (isHeard(soldier, enemy) && !foe.knownWithin(now, HEARD_AGAIN)) {
            UUID id = enemy.getUUID();
            foe.hear(id.getMostSignificantBits(), id.getLeastSignificantBits(), enemy.getX(), enemy.getY(), enemy.getZ(), now);
        }
        return foe.knownWithin(now, KNOWN_FOR);
    }

    // ---- In a great battle ----------------------------------------------------------------------------

    /** Hundreds of people in iron are heard long before they are seen, and nobody loses them for being a few rows farther back. */
    private static final double HEARD_FROM = 128.0;
    private static final double MARCHES_FROM = 96.0;
    private static final long HEARD_AGAIN = 20L;

    /** Whether this enemy is one of so many that a soldier knows where to go without seeing them. */
    public static boolean isHeard(RetainerEntity soldier, LivingEntity enemy) {
        return enemy instanceof RetainerEntity && soldier.level() instanceof ServerLevel level && soldier.distanceToSqr(enemy) <= HEARD_FROM * HEARD_FROM
                && LegionField.of(level).isGreatBattle() && RealmTreaties.isOpposed(soldier, enemy);
    }

    /** Whom someone goes for who sees no enemy, while a great battle goes on right before or beside it. Null if there is none. */
    public static LivingEntity towardTheNoise(RetainerEntity soldier) {
        if (!(soldier.level() instanceof ServerLevel level)) {
            return null;
        }
        LegionField field = LegionField.of(level);
        return field.battles().holds(soldier.getX(), soldier.getZ(), level.getGameTime()) && field.isGreatBattle()
                ? field.nearestOpponent(soldier, MARCHES_FROM) : null;
    }

    /** Somebody who serves a realm has come into this world. */
    public static void report(RetainerEntity soldier) {
        if (soldier.level() instanceof ServerLevel level) {
            LegionField.of(level).expect();
        }
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now) {
        body.combat().attack(enemy, at, 1.0, PathLane.COMPANION, purpose, now);
    }

    /** In a war, hatred of an enemy is no reason to leave the line and stalk them. */
    @Override
    public boolean isSteering(long now) {
        if (isCharging() || soldier.isBraceActive() || !soldier.isBeatOver(now)) {
            return true;
        }
        FluctlightState s = SocietyDirector.heart(mob);
        LivingEntity target = mob.getTarget();
        return s.command() == IntentCommand.STALK_AND_BETRAY && target != null && target.isAlive()
                && RealmTreaties.nationOf(target) != NationId.NONE && isFoe(target);
    }

    // ---- Friend and foe -------------------------------------------------------------------------------

    /**
     * Whether it would hurt this one right now. An enemy by treaty, a monster, someone who attacked; and of those who
     * serve nobody also one with whom its own heart has a score to settle.
     */
    public boolean isFoe(LivingEntity who) {
        if (who == null || !who.isAlive() || who.level() != mob.level() || !mob.canAttack(who)) {
            return false;
        }
        RelationPolicy.Relation relation = RealmTreaties.relation(mob, who);
        if (relation != RelationPolicy.Relation.NEUTRAL) {
            return relation == RelationPolicy.Relation.HOSTILE;
        }
        FluctlightState s = SocietyDirector.heart(mob);
        float lambda = lambda(s, who);
        if (lambda > RelationPolicy.SPARED || RealmTreaties.nationOf(who) != NationId.NONE) {
            return false;
        }
        return lambda < DEEP_HATRED || mob.getTarget() == who && !s.isCommandExpired(mob.level().getGameTime())
                && s.command() == IntentCommand.PROTECT_ALLY || s.allegiance.stance == MoraleStance.AVENGING && mob.getTarget() == who;
    }

    /** Whether one of its own, or someone it would never hurt, stands between it and them. */
    boolean isLaneClear(ServerLevel level, LivingEntity target) {
        Vec3 from = mob.getEyePosition();
        Vec3 to = new Vec3(target.getX(), target.getY(0.5), target.getZ());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.5), LivingEntity::isAlive)) {
            if (e == mob || e == target || e.getRootVehicle() == mob.getRootVehicle() || e.getRootVehicle() == target.getRootVehicle()) {
                continue;
            }
            boolean drilled = e instanceof RetainerEntity && RealmTreaties.isSpared(mob, e);
            boolean dear = drilled || body.combat().spares(e) || !(e instanceof Animal || e instanceof AmbientCreature) && !isFoe(e);
            double half = drilled ? DRILLED_LANE : FireLane.halfWidth(mob.distanceTo(e), 2.0, e.getBbWidth(), false);
            if (dear && FireLane.isBlockedBy(from.x, from.y, from.z, to.x, to.y, to.z,
                    e.getX(), e.getY(), e.getY() + e.getBbHeight(), e.getZ(), half)) {
                return false;
            }
        }
        return true;
    }

    // ---- Orders ---------------------------------------------------------------------------------------

    /**
     * Whether it goes where its captain sends it. Who stands on the other side counts as much as who calls: if there is
     * someone it trusts, the answer is no, whatever the order.
     *
     * @param number of the order within its squad
     */
    boolean weighs(FluctlightState s, float callerLambda, int number, long now) {
        order = number;
        LivingEntity before = across != null && isInSight(across) ? across : mob.getTarget();
        float regard = before == null || !before.isAlive() ? 0.0f : lambda(s, before);
        if (!OrderRefusal.refuses(s, callerLambda, regard)) {
            deeds.add(Deed.HEEDED, "", OrderGate.score(s, callerLambda, regard), now);
            return true;
        }
        if (regard >= VisorPolicy.TRUST) {
            refuse(before, callerLambda, now);
        } else {
            deeds.add(Deed.UNMOVED, "", OrderGate.score(s, callerLambda, regard), now);
        }
        return false;
    }

    /**
     * Someone who serves the enemy and whom it would not hurt, before its eyes and on the way from here to there.
     *
     * @param aside so far to either side of that way they still count
     */
    RetainerEntity dearOnTheWay(ServerLevel level, Vec3 from, Vec3 to, double aside, long now) {
        FluctlightState s = SocietyDirector.heart(mob);
        RetainerEntity best = null;
        float most = RelationPolicy.SPARED;
        for (RetainerEntity e : level.getEntitiesOfClass(RetainerEntity.class, new AABB(from, to).inflate(aside, 3.0, aside),
                e -> e != mob && e.isAlive() && flatDistanceSqr(e, from, to) <= aside * aside)) {
            float lambda = lambda(s, e);
            UUID id = e.getUUID();
            boolean dear = lambda >= VisorPolicy.TRUST
                    || refusal.holds(id.getMostSignificantBits(), id.getLeastSignificantBits(), order, lambda, now);
            if (dear && lambda > most && RealmTreaties.isOpposed(mob, e) && isInSight(e)) {
                most = lambda;
                best = e;
            }
        }
        return best;
    }

    private static double flatDistanceSqr(Entity e, Vec3 from, Vec3 to) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double length = dx * dx + dz * dz;
        double t = length < 1.0e-6 ? 0.0 : Mth.clamp(((e.getX() - from.x) * dx + (e.getZ() - from.z) * dz) / length, 0.0, 1.0);
        return Mth.lengthSquared(from.x + t * dx - e.getX(), from.z + t * dz - e.getZ());
    }

    /** Without a raycast left the benefit of the doubt goes to the friend. */
    private boolean isInSight(LivingEntity who) {
        return who.isAlive() && who.level() == mob.level()
                && ServerTickBudgets.hasLineOfSightBudgeted(mob, who, true) != Sight.HIDDEN;
    }

    void refuse(LivingEntity dear, long now) {
        Allegiance a = SocietyDirector.heart(mob).allegiance;
        refuse(dear, a.hasCommander() ? SocietyDirector.heart(mob).getLambda(a.commanderMost, a.commanderLeast) : 0.0f, now);
    }

    /** Lowers its weapon, turns around, and is not to be turned back by the same words. */
    private void refuse(LivingEntity dear, float callerLambda, long now) {
        FluctlightState s = SocietyDirector.heart(mob);
        UUID id = dear.getUUID();
        refusal.refuse(id.getMostSignificantBits(), id.getLeastSignificantBits(), order, now);
        deeds.add(Deed.REFUSED, dear.getName().getString(), OrderGate.score(s, callerLambda, lambda(s, dear)), now);
        dropBlow(now);
        if (mob.getTarget() != null) {
            body.spare(mob.getTarget());
        }
        HerdTactics.away(mob.getX(), mob.getZ(), dear.getX(), dear.getZ(), STEPS_ASIDE, spot);
        asideX = spot.x;
        asideZ = spot.z;
        if (rider != null && soldier.steed() != null) {
            rider.turnBack(dear, now);
        }
        showFace(now);
        soldier.playAmbientSound();
    }

    /** Has refused a moment ago and takes no part. On a horse the reins see to that. */
    boolean isStandingAside(long now) {
        return refusal.standsDown(now);
    }

    void standAside(long now) {
        if (mob.isPassenger()) {
            return;
        }
        body.combat().standDown();
        if (body.walkTo(asideX, mob.getY(), asideZ, 0.9, 1.5, PathLane.COMPANION, now) != MindActionResult.RUNNING) {
            body.halt();
        }
    }

    /** Whether it holds to a no it has said to going for this one. */
    public boolean hasRefused(LivingEntity who, long now) {
        UUID id = who.getUUID();
        return refusal.holds(id.getMostSignificantBits(), id.getLeastSignificantBits(), order, lambda(SocietyDirector.heart(mob), who), now);
    }

    /** Whether it strikes this one in passing, without a second thought: an enemy, and nobody it would think twice about. */
    boolean strikesInPassing(LivingEntity who, long now) {
        return isFoe(who) && lambda(SocietyDirector.heart(mob), who) < VisorPolicy.TRUST && !hasRefused(who, now);
    }

    void noteChange(Morale.Change change, long now) {
        switch (change) {
            case ROUTED -> deeds.add(Deed.ROUTED, now);
            case RALLIED -> deeds.add(WarBanners.isNear(mob) ? Deed.RALLIED_AT_BANNER : Deed.RALLIED, now);
            case SWORE -> deeds.add(Deed.SWORE, now);
            case DESERTED -> deeds.add(Deed.DESERTED, now);
            default -> {
            }
        }
    }

    /** What it has done of late. */
    public DeedLog deeds() {
        return deeds;
    }

    BannerErrand errand() {
        return errand;
    }

    private LegionArms arms() {
        return soldier.carriesBanner() ? bannerArms : arms;
    }

    /** It has just taken hold of a banner, or lost one: whatever its hands were doing before is over. */
    private void tendBanner(long now) {
        boolean carries = soldier.carriesBanner();
        if (carries == carried) {
            return;
        }
        carried = carries;
        (carries ? arms : bannerArms).drop(now);
        dropBlow(now);
        if (mob.level() instanceof ServerLevel level) {
            line(level, now).leave(mob);
        }
        kneel(false);
        if (!carries) {
            deeds.add(Deed.LOST_BANNER, now);
        }
    }

    /** Time stood still for so long. */
    public void postpone(long ticks) {
        if (rider != null) {
            rider.charge().postpone(ticks);
        }
        nextBlowAt += ticks;
        staggeredUntil += ticks;
    }

    // ---- Eyes -----------------------------------------------------------------------------------------

    @Override
    protected void beginNotice() {
        across = null;
        Arrays.fill(company, null);
        Arrays.fill(strangers, null);
        companySize = 0;
        strangerCount = 0;
        menace = null;
    }

    /** The nearest come first. */
    @Override
    protected void notice(LivingEntity other) {
        if (other instanceof WarhorseEntity) {
            return;
        }
        if (other instanceof RetainerEntity mate && RealmTreaties.serveTogether(mob, mate)) {
            if (companySize < COMPANY) {
                company[companySize++] = mate;
            }
            return;
        }
        if (other instanceof RetainerEntity && RealmTreaties.isOpposed(mob, other)) {
            FluctlightState s = SocietyDirector.heart(mob);
            if (lambda(s, other) >= VisorPolicy.TRUST && (across == null || lambda(s, other) > lambda(s, across))) {
                across = other;
            }
        }
        if (strangerCount < STRANGERS && other.distanceToSqr(mob) < STRANGER_WITHIN * STRANGER_WITHIN) {
            strangers[strangerCount++] = other;
        }
        if (menace == null && isFoe(other)) {
            menace = other;
        }
    }

    /** Whether its lance is lowered at this one. */
    boolean isAimingAt(LivingEntity who) {
        return rider != null && rider.isAimingAt(who);
    }

    int companySize() {
        return companySize;
    }

    /** One of its side nearby, or null if that one has died or gone since. */
    RetainerEntity companion(int i) {
        RetainerEntity mate = company[i];
        return mate != null && mate.isAlive() && !mate.isRemoved() && mate.level() == mob.level() ? mate : null;
    }

    int strangerCount() {
        return strangerCount;
    }

    /** Someone near who is not of its side, or null if it would not hurt them now. */
    LivingEntity foeNearby(int i) {
        LivingEntity other = strangers[i];
        return other != null && !other.isRemoved() && isFoe(other) ? other : null;
    }

    /** Distance to the nearest enemy it knows of. */
    double menaceDistance(long now) {
        double nearest = Double.MAX_VALUE;
        if (menace != null && isFoe(menace)) {
            nearest = Math.sqrt(mob.distanceToSqr(menace));
        }
        if (isLed(now) && opponent != null && opponent.isAlive()) {
            nearest = Math.min(nearest, Math.sqrt(mob.distanceToSqr(opponent)));
        }
        return nearest;
    }

    /** Whether there is nothing but air between them. Without a raycast left, a look of moments ago has to do. */
    boolean sees(LivingEntity who, long now) {
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, who, true);
        if (sight == Sight.VISIBLE) {
            sawWho = who.getUUID();
            sawAt = now;
            return true;
        }
        boolean remembered = who.getUUID().equals(sawWho) && now - sawAt <= SEEN_JUST_NOW;
        if (sight == Sight.HIDDEN && remembered) {
            sawAt = Long.MIN_VALUE / 2;
        }
        return sight == Sight.UNKNOWN && (remembered
                || foe.is(who.getUUID().getMostSignificantBits(), who.getUUID().getLeastSignificantBits()) && foe.seenWithin(now, SEEN_JUST_NOW));
    }

    // ---- Led by whoever leads its body ----------------------------------------------------------------

    /**
     * Fights someone for one tick. {@link CombatActuator} hands every fight of a soldier over to this.
     *
     * @param at where it believes them to be
     */
    public MindActionResult lead(ServerLevel level, LivingEntity enemy, Vec3 at, double speed, CombatActuator.Purpose purpose, long now) {
        if (!isFoe(enemy) && !isCharging()) {
            body.spare(enemy);
            body.halt();
            return MindActionResult.TARGET_LOST; // peace was made, or it has thought better of it
        }
        ledAt = now;
        opponent = enemy;
        this.purpose = purpose;
        mob.setAggressive(true);
        if (isStaggered(now) || soldier.isBraceActive()) {
            body.hold(now);
            return MindActionResult.RUNNING;
        }
        WarhorseEntity steed = soldier.steed();
        if (rider != null && steed != null) {
            rider.fight(level, steed, enemy, now);
        } else {
            arms().fight(level, enemy, at, speed, now);
        }
        return MindActionResult.RUNNING;
    }

    /** One tick of a charge that goes on although there is nobody left to fight. */
    public void rideOn(ServerLevel level, long now) {
        ledAt = now;
        if (rider != null && soldier.steed() != null && !isStaggered(now)) {
            rider.fight(level, soldier.steed(), null, now);
        }
    }

    /**
     * What horse and rider do together, given what the two hearts have settled on. Nobody pulls up in the middle of a
     * charge because the first enemy fell; but if one of the two will not have it, the lance goes up.
     */
    public DyadAct together(DyadAct settled, boolean outOfControl, long now) {
        if (outOfControl || !settled.fights() && settled != DyadAct.LEAVE) {
            relent(now);
            return settled;
        }
        if (isCharging()) {
            return DyadAct.FIGHT_FOR_RIDER;
        }
        return SocietyDirector.life(mob).squad().isSteady(now) ? settled : DyadAct.LEAVE;
    }

    /** Whether the one it is after is its own affair and not that of any passing beast: soldiers choose by treaty. */
    public boolean meansIt(LivingEntity target, long now) {
        FluctlightState s = SocietyDirector.heart(mob);
        return isFoe(target) && !(s.command() == IntentCommand.FLEE && !s.isCommandExpired(now));
    }

    /** Thinks better of the charge. */
    void relent(long now) {
        if (rider != null && rider.relent(now)) {
            showFace(now);
        }
    }

    boolean isLed(long now) {
        return now - ledAt <= LED;
    }

    /** The line of its squad; one of its own if it has none. */
    LegionLine line(ServerLevel level, long now) {
        Allegiance a = SocietyDirector.heart(mob).allegiance;
        if (a.belongs() && a.kind == CollectiveKind.SQUAD) {
            return LegionField.of(level).lineOf(a.groupMost, a.groupLeast, now);
        }
        if (ownLine == null) {
            ownLine = new LegionLine(now);
        }
        return ownLine;
    }

    boolean leadsSquad() {
        Allegiance a = SocietyDirector.heart(mob).allegiance;
        return a.belongs() && a.role == CollectiveRole.LEADER;
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    @Override
    public void afterGoals(ServerLevel level, long now) {
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive() && RealmTreaties.isSpared(mob, target)) {
            body.spare(target);
        }
        tendBanner(now);
        errand.tend(now);
        followThrough(level, now);
        if (rider != null) {
            rider.tend(level, soldier.steed(), now);
        }
        arms().tend(level, now);
        settle(level, now);
        tendVisor(now);
        tendLease(level, now);
    }

    /** It burns, drowns or is held: no weapon, no drill, but the clocks go on. */
    @Override
    public void whileHeld(ServerLevel level, long now) {
        tendBanner(now);
        errand.giveUp(now);
        dropBlow(now);
        relent(now);
        if (rider != null) {
            rider.tend(level, soldier.steed(), now);
        }
        arms().drop(now);
        kneel(false);
        settle(level, now);
        tendVisor(now);
    }

    private void settle(ServerLevel level, long now) {
        if (isLed(now)) {
            return;
        }
        opponent = null;
        if (mob.isAggressive()) {
            mob.setAggressive(false);
        }
        arms().rest(now);
        kneel(false);
    }

    private void tendLease(ServerLevel level, long now) {
        if (now >= leaseAt && (isLed(now) || isCharging())) {
            leaseAt = now + LEASE_INTERVAL;
            LegionField.of(level).battles().renew(mob.getX(), mob.getZ(), now);
        }
    }

    /** Whether minds here go on thinking although nobody is near, because there is a battle. */
    public static boolean isInBattle(ServerLevel level, Mob mob, double playerDistanceSq, long now) {
        return (mob instanceof RetainerEntity || mob instanceof WarhorseEntity)
                && playerDistanceSq <= BattleLease.SEEN_FROM * BattleLease.SEEN_FROM
                && LegionField.of(level).battles().holds(mob.getX(), mob.getZ(), now);
    }

    // ---- Blows ----------------------------------------------------------------------------------------

    boolean isFree(long now) {
        return soldier.isBeatOver(now) && !isStaggered(now);
    }

    /** Whether it could begin another blow. */
    boolean isRested(long now) {
        return isFree(now) && now >= nextBlowAt && !body.combat().isDistracted(now);
    }

    /** @return whether it begins now; it does not if another one is still under way */
    boolean begin(WeaponBeat beat, LivingEntity at, long now) {
        if (!isFree(now)) {
            return false;
        }
        aimed = at;
        aimYaw = at == null ? mob.getYRot() : yawTo(at.getX(), at.getZ());
        nextBlowAt = now + beat.duration() + REST + mob.getRandom().nextInt(4);
        soldier.startBeat(beat, now);
        if (beat == WeaponBeat.CLEAVE) {
            sound(ModSounds.LEGION_CLEAVE_WINDUP, 1.0f);
            for (int i = 0; i < companySize; i++) {
                RetainerEntity mate = companion(i);
                LegionConduct theirs = mate == null ? null : of(mate);
                if (theirs != null) {
                    theirs.makeRoomFor(this, now);
                }
            }
        }
        return true;
    }

    /** Ends a blow that has not landed yet. One that has is paid for to the end. */
    void dropBlow(long now) {
        WeaponBeat beat = soldier.weaponBeat();
        if (beat != WeaponBeat.NONE && !beat.isOver(soldier.beatAge(now)) && beat != WeaponBeat.SWORD_DRAW
                && (beat.firstHit() < 0 || soldier.beatAge(now) < beat.firstHit())) {
            soldier.startBeat(WeaponBeat.NONE, now);
        }
        aimed = null;
    }

    private void followThrough(ServerLevel level, long now) {
        WeaponBeat beat = soldier.weaponBeat();
        long age = soldier.beatAge(now);
        if (beat == WeaponBeat.NONE || beat.isOver(age)) {
            aimed = null;
            return;
        }
        if (beat == WeaponBeat.LANCE_IMPACT || beat.isPassing()) {
            return; // that is between the horse and the lance, see LegionRider
        }
        if (aimed != null && age < beat.firstHit()) {
            if (age <= beat.firstHit() - AIM_IS_SET) {
                aimYaw = yawTo(aimed.getX(), aimed.getZ());
            }
            if (age == beat.firstHit() - 2L) {
                sees(aimed, now); // in case there is no raycast left when it matters
            }
        }
        if (aimed != null && !mob.isPassenger()) {
            turnTo(aimYaw, 40.0f);
        }
        if (!beat.isHitTick(age)) {
            return;
        }
        switch (beat) {
            case LONGSWORD_SLASH, GLADIUS_STAB, HALBERD_THRUST -> {
                if (aimed != null && canReach(aimed, beat) && sees(aimed, now)) {
                    hurt(aimed);
                }
            }
            case CLEAVE -> cleave(level, now);
            case SHIELD_TAP -> sound(ModSounds.LEGION_SHIELD_TAP, 0.8f);
            case CROSSBOW_SHOT, BOW_SHOT -> loose(level, beat, now);
            default -> {
            }
        }
    }

    private boolean canReach(LivingEntity who, WeaponBeat beat) {
        return isFoe(who) && mob.isWithinMeleeAttackRange(who) && (mob.isPassenger() || isInArc(who, beat.halfArc()));
    }

    private boolean isInArc(LivingEntity who, double halfArc) {
        return Mth.degreesDifferenceAbs(aimYaw, yawTo(who.getX(), who.getZ())) <= halfArc;
    }

    /** One that is already known to be in reach, in sight, and an enemy. */
    boolean hurt(LivingEntity who) {
        float before = who.getHealth() + who.getAbsorptionAmount();
        FluctlightOverrideGoal.safeAttack(mob, who);
        boolean hurt = who.getHealth() + who.getAbsorptionAmount() < before - 1e-3f;
        if (hurt && who == opponent) {
            FluctlightState s = SocietyDirector.heart(mob);
            s.helpedCount += purpose == CombatActuator.Purpose.GUARD ? 1 : 0;
            s.harmedCount += purpose == CombatActuator.Purpose.BETRAY ? 1 : 0;
        }
        return hurt;
    }

    /** One blow for everyone in front, and no shield holds it. */
    private void cleave(ServerLevel level, long now) {
        sound(ModSounds.LEGION_CLEAVE, 1.2f);
        double reach = soldier.reach() + 1.0;
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach, 1.0, reach),
                e -> e != mob && canReach(e, WeaponBeat.CLEAVE));
        for (LivingEntity e : near) {
            if (!sees(e, now)) {
                continue;
            }
            hurt(e);
            LegionConduct theirs = e instanceof Mob m ? of(m) : null;
            if (theirs != null && theirs.soldier.isShieldRaised() && theirs.isTurnedTo(mob, 90.0)) {
                theirs.breakGuard(now);
            } else if (e instanceof Player player && player.isBlocking()) {
                player.disableShield();
            }
        }
    }

    private void loose(ServerLevel level, WeaponBeat beat, long now) {
        boolean bow = beat == WeaponBeat.BOW_SHOT;
        boolean clear = aimed != null && isFoe(aimed) && sees(aimed, now) && isLaneClear(level, aimed);
        if (clear) {
            RealmBolt.shoot(soldier, aimed, bow ? 1.9f : 2.8f, bow ? 2.5f : 1.0f);
            if (!bow) {
                sound(ModSounds.LEGION_VOLLEY, 1.0f);
            }
        } else {
            soldier.startBeat(WeaponBeat.NONE, now); // takes the finger off the trigger until the next turn
        }
        arms().loosed(clear, now);
    }

    // ---- What others do to it -------------------------------------------------------------------------

    boolean isStaggered(long now) {
        return now < staggeredUntil;
    }

    /** Loses its footing: no blow, no guard and no drill for so long. Its place in the line is kept for it. */
    void stagger(long ticks, long now) {
        staggeredUntil = Math.max(staggeredUntil, now + ticks);
        body.stagger(now + ticks);
        dropBlow(now);
        arms().drop(now);
        kneel(false);
    }

    /** The shield is torn aside. */
    private void breakGuard(long now) {
        stagger(STAGGERED, now);
        soldier.playSound(SoundEvents.SHIELD_BREAK, 0.9f, 0.9f);
    }

    boolean isTurnedTo(LivingEntity who, double halfAngle) {
        return Mth.degreesDifferenceAbs(mob.getYHeadRot(), yawTo(who.getX(), who.getZ())) <= halfAngle;
    }

    /**
     * Someone who stands in the way of a horse is thrown to the side, and has other things to do for a while than to
     * strike. What the weight of the horse does to them is up to its rider, see {@link LegionRider}.
     */
    static void knockDown(LivingEntity who, double aheadX, double aheadZ, int side, long now) {
        LegionConduct theirs = who instanceof Mob m ? of(m) : null;
        // A tower shield set against it slides instead of falling
        boolean stands = theirs != null && theirs.soldier.isShieldRaised()
                && Mth.degreesDifferenceAbs(who.getYHeadRot(), yawOf(-aheadX, -aheadZ)) < 60.0f;
        long ticks = stands ? STAGGERED / 3L : STAGGERED;
        if (theirs != null) {
            theirs.stagger(ticks, now);
        } else if (who instanceof Mob m) {
            BodyController.of(m).stagger(now + ticks);
            who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) ticks, 3, false, false));
        } else {
            who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) ticks, 2, false, false));
        }
        double push = KNOCK_ASIDE * (stands ? 0.5 : 1.0);
        who.push(-aheadZ * side * push + aheadX * 0.12, stands ? 0.0 : KNOCK_UP, aheadX * side * push + aheadZ * 0.12);
        who.hurtMarked = true;
    }

    /** A cleaver beside it draws back: one step out of the way, once. */
    private void makeRoomFor(LegionConduct cleaver, long now) {
        double dx = mob.getX() - cleaver.mob.getX();
        double dz = mob.getZ() - cleaver.mob.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d > cleaver.soldier.reach() || d < 1e-3 || now - steppedAt < 40L || soldier.isBraceActive() || !isFree(now) || mob.isPassenger()
                || Mth.degreesDifferenceAbs(cleaver.aimYaw, yawOf(dx, dz)) > 100.0f) {
            return;
        }
        // Out to the side, not into the enemy
        int side = Mth.degreesDifference(cleaver.aimYaw, yawOf(dx, dz)) >= 0.0f ? 1 : -1;
        double yaw = Math.toRadians(cleaver.aimYaw + side * 125.0f);
        steppedAt = now;
        body.nudge(-Math.sin(yaw) * 0.32, 0.0, Math.cos(yaw) * 0.32);
    }

    // ---- The charge, as others see it -----------------------------------------------------------------

    /** Null for those who fight on foot. */
    public CavalryCharge charge() {
        return rider == null ? null : rider.charge();
    }

    /** On a horse, and between the visor and the other side. */
    public boolean isCharging() {
        return rider != null && rider.charge().isCommitted() && mob.isAlive() && !mob.isRemoved() && soldier.steed() != null;
    }

    /** Whether a halberd of this one stands against someone who comes from there. */
    boolean isBracedAgainst(LivingEntity who) {
        double yaw = Math.toRadians(mob.getYRot());
        return CavalryCharge.isBracedAgainst(soldier.isBraceActive(), -Math.sin(yaw), Math.cos(yaw),
                who.getX() - mob.getX(), who.getZ() - mob.getZ());
    }

    /** The horse has run upon the point. */
    void receive(WarhorseEntity steed, LivingEntity up, long now) {
        LivingEntity first = mob.isWithinMeleeAttackRange(steed) ? steed : up;
        if (isFoe(first) && sees(first, now)) {
            FluctlightOverrideGoal.safeAttack(mob, first);
        }
        arms().receivedCharge(now);
    }

    // ---- Legs -----------------------------------------------------------------------------------------

    /**
     * Goes to a place, the last steps sideways or backwards with its face to the enemy.
     *
     * @return whether it stands there
     */
    boolean goTo(double x, double z, LivingEntity facing, double speed, long now) {
        double dx = x - mob.getX();
        double dz = z - mob.getZ();
        double left = Math.sqrt(dx * dx + dz * dz);
        if (left <= ON_THE_SPOT) {
            body.hold(now);
            if (left > 0.12 && now - steppedAt >= 6L) {
                steppedAt = now;
                body.nudge(dx * 0.42, 0.0, dz * 0.42); // what is left of the way, friction considered
            }
            return true;
        }
        if (shuffles(dx, dz, left, now)) {
            return false;
        }
        if (left <= SIDLES_WITHIN && facing != null && ServerTickBudgets.tryConsumeFloorChecks(2)
                && body.sidle(x, z, facing, Math.min(1.0, speed), now) != MindActionResult.BLOCKED) {
            return false;
        }
        body.walkTo(x, mob.getY(), z, speed, ON_THE_SPOT, PathLane.COMPANION, now);
        return false;
    }

    /** Its legs do not get it to its place, however near: then half a step at a time. */
    private boolean shuffles(double dx, double dz, double left, long now) {
        if (left > SIDLES_WITHIN || left < bestLeft - 0.1 || now - triedAt > PATIENCE) {
            bestLeft = left;
            betterAt = now;
        }
        triedAt = now;
        if (now - betterAt < PATIENCE || now - steppedAt < 8L || !ServerTickBudgets.tryConsumeFloorChecks(1)) {
            return false;
        }
        double part = Math.min(1.0, HALF_PACE / left);
        if (Double.isNaN(SafeGround.stepTo((ServerLevel) mob.level(), mob, mob.getX() + dx * part, mob.getZ() + dz * part))) {
            return false;
        }
        steppedAt = now;
        body.hold(now);
        body.nudge(dx * part * 0.42, 0.0, dz * part * 0.42);
        return true;
    }

    /** Comes up to someone until they are this far away, and stops there. */
    void approach(LivingEntity enemy, Vec3 at, double within, double speed, long now) {
        double dx = at.x - mob.getX();
        double dz = at.z - mob.getZ();
        double d = Math.sqrt(dx * dx + dz * dz);
        if (d <= within) {
            body.hold(now);
            return;
        }
        if (d - within <= 1.6 && ServerTickBudgets.tryConsumeFloorChecks(2)) {
            double part = (d - within + 0.45) / d;
            if (body.sidle(mob.getX() + dx * part, mob.getZ() + dz * part, enemy, 1.0, now) != MindActionResult.BLOCKED) {
                return;
            }
        }
        if (body.walkTo(at.x, at.y, at.z, speed, Math.max(0.6, within - 0.4), PathLane.COMPANION, now) == MindActionResult.SUCCEEDED) {
            body.sidle(at.x, at.z, enemy, 1.0, now); // the way ends where the ground does; the rest is a step
        }
    }

    /** Gives ground, face to the enemy. */
    boolean backOff(LivingEntity enemy, double length, double speed, long now) {
        HerdTactics.away(mob.getX(), mob.getZ(), enemy.getX(), enemy.getZ(), length, spot);
        return ServerTickBudgets.tryConsumeFloorChecks(2) && body.sidle(spot.x, spot.z, enemy, speed, now) != MindActionResult.BLOCKED;
    }

    void kneel(boolean down) {
        if (down == kneels) {
            return;
        }
        kneels = down;
        if (down) {
            sound(ModSounds.LEGION_KNEEL, 0.6f);
        }
        soldier.setPose(down ? Pose.CROUCHING : Pose.STANDING);
    }

    void turnTo(float yaw, float step) {
        mob.setYRot(Mth.approachDegrees(mob.getYRot(), yaw, step));
        mob.yBodyRot = mob.getYRot();
    }

    float yawTo(double x, double z) {
        return yawOf(x - mob.getX(), z - mob.getZ());
    }

    static float yawOf(double dx, double dz) {
        return (float) Math.toDegrees(Mth.atan2(dz, dx)) - 90.0f;
    }

    void sound(Supplier<SoundEvent> what, float volume) {
        soldier.playSound(what.get(), volume, 0.95f + mob.getRandom().nextFloat() * 0.1f);
    }

    // ---- Face -----------------------------------------------------------------------------------------

    /** Down it goes, at once. */
    void hideFace(long now) {
        hidesUntil = now + FACE_HIDDEN_FOR;
        moveVisor(true);
    }

    private void showFace(long now) {
        hidesUntil = Long.MIN_VALUE / 2;
        visorAt = Math.max(visorAt, now + 2L * FACE_HIDDEN_FOR); // long enough for everyone to see why
        if (soldier.nation() != NationId.ORDVARG) {
            moveVisor(false);
        }
    }

    private void moveVisor(boolean down) {
        if (!soldier.legionClass().visored() || soldier.isVisorDown() == down) {
            return;
        }
        soldier.setVisorDown(down);
        sound(down ? ModSounds.LEGION_VISOR_CLOSE : ModSounds.LEGION_VISOR_OPEN, 0.7f);
    }

    private void tendVisor(long now) {
        boolean calm = !isLed(now) && !isCharging();
        LivingEntity other = calm ? faceToFace() : null;
        if (now >= visorAt) {
            visorAt = now + VISOR_INTERVAL;
            if (soldier.legionClass().visored()) {
                boolean fights = rider != null && soldier.steed() != null ? rider.hidesFace(now) : !calm;
                if (fights) {
                    hidesUntil = now + FACE_HIDDEN_FOR;
                }
                trusted = !soldier.isVisorDown() && other != null ? other.getUUID() : null;
                float trust = other == null ? Float.NEGATIVE_INFINITY : lambda(SocietyDirector.heart(mob), other);
                moveVisor(VisorPolicy.isDown(soldier.nation(), soldier.isVisorDown(), fights || now < hidesUntil, isWatched(), trust));
            }
        }
        if (calm) {
            greet(dearest, now);
        }
    }

    /** A superior is around. */
    private boolean isWatched() {
        Allegiance a = SocietyDirector.heart(mob).allegiance;
        for (int i = 0; i < companySize; i++) {
            RetainerEntity mate = companion(i);
            if (mate == null || mate.distanceToSqr(mob) > VisorPolicy.OFFICER_NEAR * VisorPolicy.OFFICER_NEAR) {
                continue;
            }
            UUID id = mate.getUUID();
            if (mate.legionClass().officer() || a.belongs() && a.isCommander(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whom it stands face to face with: of those before its eyes the one that means the most to it. Once it has shown
     * its face to someone, it need not go on staring at them for that.
     */
    private LivingEntity faceToFace() {
        FluctlightState s = SocietyDirector.heart(mob);
        LivingEntity best = null;
        float most = Float.NEGATIVE_INFINITY;
        float mostNear = Float.NEGATIVE_INFINITY;
        dearest = null;
        double yaw = Math.toRadians(mob.getYHeadRot());
        for (int i = 0; i < strangerCount; i++) {
            LivingEntity other = strangers[i];
            if (!other.isAlive() || other.isSpectator() || other.level() != mob.level()) {
                continue;
            }
            double dx = other.getX() - mob.getX();
            double dz = other.getZ() - mob.getZ();
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > VisorPolicy.FACE_TO_FACE) {
                continue;
            }
            float lambda = lambda(s, other);
            if (lambda > mostNear) {
                mostNear = lambda;
                dearest = other;
            }
            boolean before = d < 0.1 || (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / d >= VIEW_CONE;
            if (lambda > most && (before || other.getUUID().equals(trusted))) {
                most = lambda;
                best = other;
            }
        }
        return best;
    }

    /** White nods to whoever comes near, black only looks at those it trusts. */
    private void greet(LivingEntity other, long now) {
        if (other == null) {
            return;
        }
        boolean white = soldier.nation() != NationId.ORDVARG;
        float lambda = lambda(SocietyDirector.heart(mob), other);
        if (isFoe(other) || !(white ? other instanceof Player && lambda > DEEP_HATRED : lambda >= VisorPolicy.TRUST_KEPT)) {
            return;
        }
        long age = now - greetedAt;
        if (age >= GREETING) {
            if (other.getUUID().equals(greeted) && age < (lambda >= VisorPolicy.TRUST ? GREETING_PAUSE / 5L : GREETING_PAUSE)
                    || ServerTickBudgets.hasLineOfSightBudgeted(mob, other, false) != Sight.VISIBLE) {
                return;
            }
            greeted = other.getUUID();
            greetedAt = now;
            age = 0L;
        }
        if (other.getUUID().equals(greeted)) {
            double low = white && age >= 12L && age < 20L ? mob.distanceTo(other) * 0.45 : 0.0;
            body.gaze(other.getX(), other.getEyeY() - low, other.getZ(), GazeEase.Urgency.CALL);
        }
    }

    // ---- For tests and tools --------------------------------------------------------------------------

    /** Whether it is thrown off its feet right now. */
    public boolean isDown(long now) {
        return isStaggered(now);
    }

    public boolean isKneeling() {
        return kneels;
    }

    /** What its squad has been drilled for. */
    public FormationDoctrine doctrine(ServerLevel level, long now) {
        return line(level, now).doctrine();
    }

    /** What its squad made of the numbers at the last count. */
    public ForceBalance balance(ServerLevel level, long now) {
        return line(level, now).balance();
    }

    /** How the riders of its squad go about it. */
    public CavalryPosture posture(ServerLevel level, long now) {
        return line(level, now).posture();
    }

    /** The enemy its squad deals with first, null if there is none or it would not touch them. */
    public LivingEntity focus(ServerLevel level, long now) {
        return line(level, now).focusFor(this, now);
    }

    /** Where the riders of its squad have agreed to strike. */
    public LivingEntity breach(ServerLevel level, long now) {
        return line(level, now).breach(now);
    }

    /** Its place in the line on foot at the moment, at its own height. Null if it has none. */
    public Vec3 post(ServerLevel level, long now) {
        LegionLine line = line(level, now);
        HerdTactics.Spot place = new HerdTactics.Spot();
        boolean has = line.shieldPlace(mob, place) || line.halberdPlace(mob, place) || line.boltPlace(mob, place) || line.reservePlace(mob, place);
        return has ? new Vec3(place.x, mob.getY(), place.z) : null;
    }

    /** Where it looks when it stands in its place. */
    public Vec3 outlook(ServerLevel level, long now) {
        LegionLine line = line(level, now);
        Vec3 post = post(level, now);
        HerdTactics.Spot place = new HerdTactics.Spot();
        if (post != null) {
            place.x = post.x;
            place.z = post.z;
        }
        return post == null ? null : new Vec3(line.faceX(place), 0.0, line.faceZ(place));
    }

    /** Where the line on foot of its squad looks. */
    public Vec3 lineFacing(ServerLevel level, long now) {
        LegionLine line = line(level, now);
        return new Vec3(line.faceX(), 0.0, line.faceZ());
    }

    /** Ticks since the first knock of the drill its squad is in. */
    public long drillAge(ServerLevel level, long now) {
        return line(level, now).drillAge(now);
    }
}
