package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.body.BodyController;
import com.fluctlight.mc.ai.body.CombatActuator;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * How a monster of the night fights in its own way, alone or with others of its kind. Whom it is after is for vanilla
 * to decide, or for a call that it answers: a call says that there is someone, and only who then sees them with its
 * own eyes joins in. Each kind has a subclass of its own.
 */
public abstract class MonsterConduct {
    private static final double SIGHT = 32.0;
    private static final long LOOK_AGAIN = 8L;
    private static final long CALL_PAUSE = 200L;
    private static final long ANSWERS_FOR = 100L;
    private static final long PEEK_AGAIN = 15L;
    private static final double USUAL_DISTANCE = 8.0;
    /** One it only knows from a call is forgotten when it has not seen them for so long. */
    private static final long LOSES_INTEREST = 160L;

    protected final Mob mob;
    protected final BodyController body;
    protected final Sighting foe = new Sighting();
    protected final HerdTactics.Spot spot = new HerdTactics.Spot();
    /** Others of its kind it could call, as of the last look around. */
    protected int mates;

    private Muster muster;
    private long lookAt;
    private boolean spotted;
    private int calls;

    private Observation heard;
    private Mob heardFrom;
    private long answerUntil;
    private long peekAt;
    private UUID joined;
    private long joinedAt;

    protected MonsterConduct(Mob mob) {
        this.mob = mob;
        this.body = BodyController.of(mob);
    }

    /** The conduct of this one's kind, or null if it has none. */
    static MonsterConduct of(Mob mob) {
        if (mob instanceof RetainerEntity soldier) {
            return new LegionConduct(soldier);
        }
        EntityType<?> type = mob.getType();
        if (type.is(Ecology.HORDE_MEMBERS)) {
            return new HordeConduct(mob);
        }
        if (type.is(Ecology.ARCHER_SQUAD)) {
            return new ArcherConduct(mob);
        }
        if (type.is(Ecology.AMBUSH_HUNTERS)) {
            return new ArachnidConduct(mob);
        }
        if (type == EntityType.SLIME && mob instanceof Slime slime) {
            return new SlimeConduct(slime);
        }
        if (type == EntityType.SILVERFISH) {
            return new SilverfishConduct(mob);
        }
        if (mob instanceof Breeze breeze) {
            return new BreezeConduct(breeze);
        }
        MonsterConduct wild = SkyConduct.of(mob);
        wild = wild != null ? wild : AquaticConduct.of(mob);
        return wild != null ? wild : MonumentAndDeepConduct.of(mob);
    }

    // ---- What each kind has to say --------------------------------------------------------------------

    /** Whether it fights this one in its own way right now. Otherwise vanilla does. */
    protected abstract boolean engages(ServerLevel level, LivingEntity enemy, long now);

    /** One tick of that. */
    protected abstract void fight(ServerLevel level, LivingEntity enemy, Vec3 at, CombatActuator.Purpose purpose, long now);

    /** Whether that one is of those it calls and answers. */
    protected abstract boolean isMate(Mob other);

    protected abstract double earshot();

    /** It has just caught sight of someone it is after. */
    protected void onSpotted(ServerLevel level, LivingEntity enemy, long now) {
    }

    /** Whether it would go for this one only because others do. */
    protected boolean accepts(LivingEntity enemy) {
        return true;
    }

    /** Someone else it sees around it. */
    protected void notice(LivingEntity other) {
    }

    /** Heard one of its own. By default it turns its head and comes to see. */
    protected void onCall(ServerLevel level, Observation what, Mob caller, long now) {
    }

    /** It was hurt. */
    void hurt(ServerLevel level, LivingEntity attacker, long now) {
    }

    /** After goals and Brain, right before the body moves. For those whose bodies are led in another way. */
    public void afterGoals(ServerLevel level, long now) {
    }

    /** Head only, instead of {@link #afterGoals}: something else has its body, an order to sit for example. */
    public void whileHeld(ServerLevel level, long now) {
    }

    /** Whether it is an affair of war, and stays away where there is to be none. */
    protected boolean isWarlike() {
        return true;
    }

    /** Whether its legs are led from here when it is after someone or has heard something. */
    protected boolean leadsLegs() {
        return true;
    }

    /** One whose legs are not led from here: whether vanilla's own goals keep away from the body for now. */
    protected boolean claimsBody(ServerLevel level, long now) {
        return false;
    }

    /** Whether it is busy with something of its own right now that no passing mood of its heart interrupts. */
    public boolean isSteering(long now) {
        return false;
    }

    /** How far it looks around. More than usual costs a search of its own. */
    protected double reach() {
        return 16.0;
    }

    /** Whether it would take notice of the death of this one, whatever they were to each other. */
    protected boolean mourns(Mob dead) {
        return false;
    }

    /** It saw one of its own die. */
    protected void sawFall(ServerLevel level, LivingEntity dead, LivingEntity killer, boolean commander, long now) {
    }

    /** Whom it goes for when something in it wants to go for this one: that one, another, or null for nobody. */
    protected LivingEntity chooses(LivingEntity wanted, long now) {
        return wanted;
    }

    /** Asked before any mob gets a target, whoever chose it. */
    public static LivingEntity choose(Mob mob, LivingEntity wanted, long now) {
        MonsterConduct conduct = SocietyDirector.life(mob).conduct();
        return conduct == null ? wanted : conduct.chooses(wanted, now);
    }

    /** Whether nothing makes it turn back once it is after someone. */
    protected boolean isRelentless() {
        return false;
    }

    // ---- Asked by the goal ----------------------------------------------------------------------------

    /** Whether this body has something to do that vanilla would do differently. Asked in every pass. */
    public final boolean wants(ServerLevel level, FluctlightState s, long now) {
        if (!leadsLegs()) {
            return !mob.isPassenger() && claimsBody(level, now);
        }
        if (mob.isPassenger() || mob.isVehicle()) {
            return false; // two on one pair of legs are the business of RidingDirector
        }
        LivingEntity enemy = quarry(s);
        track(level, enemy, now);
        if (enemy == null) {
            return isAnswering(level, now);
        }
        heard = null;
        return engages(level, enemy, now);
    }

    public final void perform(ServerLevel level, FluctlightState s, long now) {
        LivingEntity enemy = quarry(s);
        if (enemy != null) {
            boolean grudge = isMeant(s, enemy, IntentCommand.STALK_AND_BETRAY);
            fight(level, enemy, new Vec3(foe.expectedX(now), foe.y, foe.expectedZ(now)),
                    grudge ? CombatActuator.Purpose.BETRAY : CombatActuator.Purpose.NONE, now);
        } else if (heard != null) {
            double x = heard.matterX(USUAL_DISTANCE);
            double z = heard.matterZ(USUAL_DISTANCE);
            body.lookAt(x, mob.getEyeY(), z, 20.0f, 20.0f);
            if (body.walkTo(x, heard.y, z, 1.0, 3.0, PathLane.COMPANION, now) == MindActionResult.BLOCKED) {
                heard = null;
            }
        }
    }

    /**
     * Whether its own heart may not interrupt this. A grudge against the very one it fights is no other matter, and
     * some do not know what fleeing is.
     */
    public final boolean outweighs(FluctlightState s) {
        LivingEntity enemy = quarry(s);
        return enemy != null && (isMeant(s, enemy, IntentCommand.STALK_AND_BETRAY)
                || s.command() == IntentCommand.FLEE && isRelentless());
    }

    /** Whether it is after someone. Then neither curiosity nor good company holds it up, whoever leads the fight. */
    public final boolean isBusy(FluctlightState s) {
        return quarry(s) != null;
    }

    private static boolean isMeant(FluctlightState s, LivingEntity who, IntentCommand command) {
        return s.command() == command && s.targetUuidMost == who.getUUID().getMostSignificantBits()
                && s.targetUuidLeast == who.getUUID().getLeastSignificantBits();
    }

    // ---- Eyes -----------------------------------------------------------------------------------------

    private LivingEntity quarry(FluctlightState s) {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && target.level() == mob.level() && mob.canAttack(target)
                && !spares(s, target) ? target : null;
    }

    /** Whether it leaves this one alone, although something in it chose them as a target. */
    protected boolean spares(FluctlightState s, LivingEntity target) {
        return lambda(s, target) > TacticalMind.SPARED_LAMBDA;
    }

    protected static float lambda(FluctlightState s, LivingEntity who) {
        return s.getLambda(who.getUUID().getMostSignificantBits(), who.getUUID().getLeastSignificantBits());
    }

    private void track(ServerLevel level, LivingEntity enemy, long now) {
        if (enemy == null) {
            foe.forget();
            spotted = false;
            joined = null;
            return;
        }
        UUID id = enemy.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (!foe.is(most, least)) {
            foe.forget();
            spotted = false;
            lookAt = now;
        }
        if (now >= lookAt) {
            Sight sight = mob.distanceToSqr(enemy) <= SIGHT * SIGHT
                    ? ServerTickBudgets.hasLineOfSightBudgeted(mob, enemy, !spotted) : Sight.HIDDEN;
            // The way they went between two looks. A blow that knocks them back for a moment is not where they are going
            long since = now - foe.seenAt;
            boolean followed = foe.seenAt >= 0L && since > 0L && since <= 2L * LOOK_AGAIN;
            double vx = followed ? (enemy.getX() - foe.x) / since : 0.0;
            double vz = followed ? (enemy.getZ() - foe.z) / since : 0.0;
            foe.look(sight, most, least, enemy.getX(), enemy.getY(), enemy.getZ(), vx, vz, now);
            lookAt = now + (sight == Sight.UNKNOWN ? 1L : LOOK_AGAIN);
            if (sight == Sight.VISIBLE && !spotted) {
                spotted = true;
                onSpotted(level, enemy, now);
            }
        }
        if (id.equals(joined) && now - Math.max(foe.seenAt, joinedAt) > LOSES_INTEREST && enemy != mob.getLastHurtByMob()) {
            joined = null;
            body.spare(enemy);
        }
    }

    /** One look around, whatever it is doing. */
    final void lookAround(List<LivingEntity> around, long now) {
        mates = 0;
        beginNotice();
        double within = earshot() * earshot();
        for (int i = 0; i < around.size(); i++) {
            LivingEntity other = around.get(i);
            if (other == mob || !other.isAlive()) {
                continue;
            }
            if (other instanceof Mob m && isMate(m) && other.distanceToSqr(mob) <= within) {
                mates++;
            }
            notice(other);
        }
        endNotice(now);
    }

    protected void beginNotice() {
    }

    protected void endNotice(long now) {
    }

    // ---- Together -------------------------------------------------------------------------------------

    /** Takes its place among those after the same one. */
    protected final Muster muster(ServerLevel level, Muster.Kind kind, LivingEntity enemy, long now) {
        if (muster == null || !muster.isFor(kind, enemy) || muster.isOver(now) || !muster.hasRoomFor(mob)) {
            muster = SocietyDirector.of(level).muster(kind, enemy, mob, now);
        }
        muster.report(mob, bearingFrom(enemy), gazeOf(enemy), now);
        return muster;
    }

    protected final double bearingFrom(LivingEntity enemy) {
        return TacticalMind.angleTo(enemy.getX(), enemy.getZ(), mob.getX(), mob.getZ());
    }

    /** Where someone looks, on the ground plane. Also right for one who looks straight up. */
    protected static double gazeOf(LivingEntity who) {
        return Math.toRadians(who.getYHeadRot() + 90.0f);
    }

    protected final double distanceTo(LivingEntity enemy) {
        double dx = enemy.getX() - mob.getX();
        double dz = enemy.getZ() - mob.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Left- or right-handed, for life. */
    protected final int handedness() {
        return (mob.getUUID().getLeastSignificantBits() & 1L) == 0L ? 1 : -1;
    }

    /** Calls its own kind, if none of them has done so just now. */
    protected final boolean call(ServerLevel level, Muster together, LivingEntity about, Observation.Kind kind, SocialVoice voice,
                                 int hops, long now) {
        if (mates == 0 || !together.mayCall(now, CALL_PAUSE)) {
            return false;
        }
        UUID id = mob.getUUID();
        UUID subject = about.getUUID();
        SocietyDirector.of(level).callAmong(mob, Observation.seen(kind, id.getMostSignificantBits(), id.getLeastSignificantBits(), ++calls,
                subject.getMostSignificantBits(), subject.getLeastSignificantBits(), about.getX(), about.getY(), about.getZ(),
                now, ANSWERS_FOR, hops), voice, earshot(), Muster.Kind.HORDE.max, now, this::isMate);
        return true;
    }

    /** @return false if such a call means nothing to it */
    final boolean hear(ServerLevel level, Observation what, Mob caller, long now) {
        if (!isMate(caller)) {
            return false;
        }
        onCall(level, what, caller, now);
        if (leadsLegs() && mob.getTarget() == null && !mob.isPassenger()) {
            Cortex.of(mob).hearken(caller.getX(), caller.getEyeY(), caller.getZ(), false, true, now);
            heard = what;
            heardFrom = caller;
            answerUntil = now + ANSWERS_FOR;
            peekAt = now;
        }
        return true;
    }

    private boolean isAnswering(ServerLevel level, long now) {
        if (heard == null) {
            return false;
        }
        LivingEntity about = heardFrom.isAlive() ? heardFrom.getTarget() : null;
        if (now >= answerUntil || about == null || !mayJoin(about)) {
            heard = null;
            heardFrom = null;
            return false;
        }
        if (now >= peekAt) {
            peekAt = now + PEEK_AGAIN;
            SocietyDirector.of(level).glance(mob, about, now + PEEK_AGAIN, () -> join(about, level.getGameTime()));
        }
        return true;
    }

    private boolean mayJoin(LivingEntity about) {
        return about != mob && about.isAlive() && mob.canAttack(about) && !(about instanceof Mob m && isMate(m))
                && lambda(SocietyDirector.heart(mob), about) <= TacticalMind.SPARED_LAMBDA && accepts(about);
    }

    /** It sees them now, and makes the matter its own. */
    protected final void join(LivingEntity about, long now) {
        if (mob.isAlive() && mob.getTarget() == null && mayJoin(about) && body.join(about)) {
            joined = about.getUUID();
            joinedAt = now;
        }
    }
}
