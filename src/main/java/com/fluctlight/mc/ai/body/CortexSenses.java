package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.ai.WolfCompanionDirector;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.society.Ecology;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Fills a {@link MindPercept}. Real entity positions stop here: they reach the mind only through
 * {@link Sighting}, after a successful look or as a coarse sound. Each sense has its own deadline and asks
 * again soon if the server had no raycast left.
 */
final class CortexSenses {
    private static final double PARTNER_SIGHT_SQ = 32.0 * 32.0;
    private static final double FOCUS_SIGHT_SQ = 24.0 * 24.0;
    private static final double THREAT_SIGHT_SQ = 16.0 * 16.0;
    private static final double PERSON_RADIUS = 10.0;
    private static final double HEARING_SQ = 10.0 * 10.0;
    private static final double MOVING_SQ = 0.01;
    private static final long RETRY = 2L;
    private static final long SEEN_JUST_NOW = 12L;
    private static final long THREAT_FRESH = 60L;
    private static final long THREAT_FORGOTTEN = 100L;
    private static final long PROTECTOR_FORGOTTEN = 100L;
    private static final int UNATTENDED_AFTER = 100;
    /** Whoever was out of sight for so long is a surprise again. */
    private static final long SURPRISE_AFTER = 40L;
    private static final double STARTLING_SQ = 8.0 * 8.0;
    /** What the sight of a threat tells about whom it is after. */
    private static final int THREAT_BITS = 32 | 64;

    private final Mob mob;
    private long partnerAt;
    private long focusAt;
    private long personAt;
    private long threatAt;
    private int noticedId = -1;
    private long noticedUntil;
    private int protectorId = -1;
    private long protectorUntil;
    private long protectorAt;
    /** Shadow thinking only gets the raycasts that nobody who really acts needed this tick. */
    private boolean shadow;
    /** A threat has just come into view. Stays until the mind takes notice of it. */
    private boolean surprised;
    private long surpriseMost;
    private long surpriseLeast;
    private long surprisedAt = Long.MIN_VALUE / 2;

    CortexSenses(Mob mob) {
        this.mob = mob;
    }

    /**
     * @return true if something changed that must not wait for the next regular thought. A threat that comes into view
     *         is not among it: nobody reacts to that at once, see {@link #takeSurprise}
     */
    boolean sense(ServerLevel level, FluctlightState s, BodyTraits traits, MindPercept in, long now) {
        int before = reflexes(in);
        surprised = false;
        senseBody(level, s, traits, in, now);
        sensePartner(level, s, in, now);
        senseFocus(level, s, in, now);
        sensePerson(level, in, now);
        senseThreat(level, s, in, now);
        if (in.drive == IntentCommand.FLEE || in.threat.known()) {
            senseProtector(level, s, in, now);
        }
        int changed = reflexes(in) ^ before;
        return (surprised ? changed & ~THREAT_BITS : changed) != 0;
    }

    /** Whether a threat came into view just now, once for each time. */
    boolean takeSurprise() {
        boolean news = surprised;
        surprised = false;
        return news;
    }

    boolean observe(ServerLevel level, FluctlightState s, BodyTraits traits, MindPercept in, long now) {
        shadow = true;
        try {
            return sense(level, s, traits, in, now);
        } finally {
            shadow = false;
        }
    }

    private static int reflexes(MindPercept in) {
        return (in.inBodilyDanger() ? 1 : 0)
                | (in.heldByOwner() ? 2 : 0)
                | (in.inLove ? 4 : 0)
                | (in.vanillaDuty ? 8 : 0)
                | (in.vanillaCombat ? 16 : 0)
                | (in.threatHarmedWard ? 32 : 0)
                | (in.threatOnSelf ? 64 : 0)
                | in.scene.ordinal() << 8
                | in.drive.ordinal() << 12;
    }

    // ---- Own body and duties --------------------------------------------------------------------------

    static boolean isBurning(Mob mob) {
        return mob.isOnFire() && !mob.fireImmune();
    }

    static boolean isSuffocating(Mob mob) {
        DamageSource last = mob.getLastDamageSource();
        return (last != null && last.is(DamageTypes.IN_WALL)) || (mob.isInWater() && mob.getAirSupply() < mob.getMaxAirSupply() / 3);
    }

    static boolean isHurtBySurroundings(Mob mob) {
        DamageSource last = mob.getLastDamageSource();
        return last != null && last.is(DamageTypeTags.PANIC_ENVIRONMENTAL_CAUSES);
    }

    private void senseBody(ServerLevel level, FluctlightState s, BodyTraits traits, MindPercept in, long now) {
        in.x = mob.getX();
        in.y = mob.getY();
        in.z = mob.getZ();
        in.hp = mob.getHealth() / Math.max(1.0f, mob.getMaxHealth());
        in.tame = mob instanceof TamableAnimal pet && pet.isTame();
        in.drive = s.isCommandExpired(now) ? IntentCommand.VANILLA_DEFAULT : s.command();
        senseHold(in, in.drive);
        in.unattended = mob.getNoActionTime() >= UNATTENDED_AFTER;
        in.canStroll = traits.canStroll;
        in.canFight = traits.canFight;
        in.night = !level.isDay();
        in.scene = mob instanceof Wolf wolf ? WolfCompanionDirector.scene(wolf, s, now) : in.scene;
        in.vanillaCombat = isInVanillaCombat(s, in);

        Vec3 lure = in.drive == IntentCommand.INVESTIGATE_CURIOSITY ? MobEmergenceHooks.resolvePrismTarget(level, mob) : null;
        in.hasLure = lure != null;
        if (lure != null) {
            in.lureX = lure.x;
            in.lureY = lure.y;
            in.lureZ = lure.z;
        }
        in.hasHome = s.hasHome;
        in.homeX = s.homeX;
        in.homeY = s.homeY;
        in.homeZ = s.homeZ;
    }

    /**
     * Everything that takes the body away from the mind at once. Costs no raycast, so it is asked every tick.
     */
    void senseHold(MindPercept in, IntentCommand drive) {
        in.burning = isBurning(mob);
        in.inLava = mob.isInLava();
        in.suffocating = isSuffocating(mob);
        in.hurtBySurroundings = isHurtBySurroundings(mob);
        in.orderedToSit = mob instanceof TamableAnimal pet && pet.isTame() && pet.isOrderedToSit();
        in.leashed = mob.isLeashed();
        // Two minds that know how to share one pair of legs are not held by the ride: RidingDirector settles it
        in.riding = (mob.isPassenger() || mob.isVehicle()) && !RidingDirector.isInPair(mob);
        in.inLove = mob instanceof Animal animal && animal.isInLove();
        in.vanillaDuty = isOnDuty(drive);
    }

    /** Trading, sleeping, working, restocking, looking for a workplace, breeding, panicking... */
    private boolean isOnDuty(IntentCommand drive) {
        if (mob.isSleeping() || (mob instanceof AbstractVillager v && v.isTrading())) {
            return true;
        }
        // Hostile Brain species keep the v0.3 interruptions of their fights and hunts
        if (mob instanceof Enemy || !Cortex.of(mob).body().isBrainDriven()) {
            return false;
        }
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.IS_PANICKING) || brain.hasMemoryValue(MemoryModuleType.IS_TEMPTED)
                || brain.hasMemoryValue(MemoryModuleType.BREED_TARGET)
                || brain.hasMemoryValue(MemoryModuleType.POTENTIAL_JOB_SITE)) {
            return true;
        }
        Activity activity = brain.getActiveNonCoreActivity().orElse(Activity.IDLE);
        if (activity == Activity.REST) {
            // Malice or devotion keeps some awake, but BodyController never turns them back on their way to bed
            return drive != IntentCommand.STALK_AND_BETRAY && drive != IntentCommand.PROTECT_ALLY;
        }
        if ((activity == Activity.WORK || activity == Activity.PANIC) && mob instanceof AbstractVillager
                && Cortex.of(mob).society().isAlarmed(mob.level().getGameTime())) {
            return false; // no work now, and panic only knows away: the mind knows where the golem stands
        }
        return activity != Activity.IDLE && activity != Activity.MEET;
    }

    private boolean isInVanillaCombat(FluctlightState s, MindPercept in) {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || !in.canFight || in.drive == IntentCommand.FLEE) {
            return false;
        }
        UUID id = target.getUUID();
        return !(in.drive == IntentCommand.STALK_AND_BETRAY
                && id.getMostSignificantBits() == s.targetUuidMost && id.getLeastSignificantBits() == s.targetUuidLeast);
    }

    // ---- Others ---------------------------------------------------------------------------------------

    void sensePartner(ServerLevel level, FluctlightState s, MindPercept in, long now) {
        if (s.partnerUuidMost == 0L && s.partnerUuidLeast == 0L) {
            if (in.partner.known()) {
                in.partner.forget();
            }
            return;
        }
        if (now < partnerAt) {
            return;
        }
        Entity partner = level.getPlayerByUUID(new UUID(s.partnerUuidMost, s.partnerUuidLeast));
        Sight sight = look(partner, PARTNER_SIGHT_SQ, false);
        observe(in.partner, partner, s.partnerUuidMost, s.partnerUuidLeast, sight, now);
        boolean heard = false;
        if (sight != Sight.VISIBLE && isAudible(partner)) {
            heard = true;
            in.partner.hear(s.partnerUuidMost, s.partnerUuidLeast, partner.getX(), partner.getY(), partner.getZ(), now);
        }
        if (sight == Sight.VISIBLE || heard) {
            in.partnerMoving = isMoving(partner);
        } else if (sight == Sight.HIDDEN) {
            in.partnerMoving = false;
        }
        partnerAt = now + (sight == Sight.UNKNOWN ? RETRY : (sight == Sight.HIDDEN ? 5L : 10L));
    }

    private void senseFocus(ServerLevel level, FluctlightState s, MindPercept in, long now) {
        in.focusIsPartner = s.isPartnerUuid(s.targetUuidMost, s.targetUuidLeast);
        if (in.focusIsPartner || in.drive == IntentCommand.VANILLA_DEFAULT
                || (s.targetUuidMost == 0L && s.targetUuidLeast == 0L)) {
            if (in.focusOther.known()) {
                in.focusOther.forget();
            }
            focusAt = 0L;
            return;
        }
        if (now < focusAt && in.focusOther.is(s.targetUuidMost, s.targetUuidLeast)) {
            return;
        }
        Entity target = level.getEntity(new UUID(s.targetUuidMost, s.targetUuidLeast));
        Sight sight = look(target, FOCUS_SIGHT_SQ, false);
        observe(in.focusOther, target, s.targetUuidMost, s.targetUuidLeast, sight, now);
        focusAt = now + (sight == Sight.UNKNOWN ? RETRY : (in.drive == IntentCommand.STALK_AND_BETRAY ? 5L : 10L));
    }

    private void sensePerson(ServerLevel level, MindPercept in, long now) {
        if (now < personAt) {
            return;
        }
        Player nearest = level.getNearestPlayer(mob, PERSON_RADIUS);
        if (nearest == null) {
            if (in.person.known()) {
                in.person.forget();
            }
            personAt = now + 10L;
            return;
        }
        UUID id = nearest.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (in.partner.is(most, least)) {
            in.person.copyFrom(in.partner); // one look for both, with its real age
            personAt = now + 5L;
            return;
        }
        Sight sight = look(nearest, PERSON_RADIUS * PERSON_RADIUS, false);
        observe(in.person, nearest, most, least, sight, now);
        personAt = now + (sight == Sight.UNKNOWN ? RETRY : 20L);
    }

    // ---- Threats --------------------------------------------------------------------------------------

    /** Remembers the nearest candidate that looks dangerous; whether it is really seen is checked later. */
    void notice(List<LivingEntity> candidates, float dangerRadius, double predatorSight, long now) {
        double best = Double.MAX_VALUE;
        int before = now < noticedUntil ? noticedId : -1;
        double distanceSq = 0.0;
        for (int i = 0; i < candidates.size(); i++) {
            if (!(candidates.get(i) instanceof Mob other) || other == mob || !other.isAlive()) {
                continue;
            }
            boolean hunting = isAfter(other, mob);
            boolean hostile = other instanceof Enemy && !(other instanceof NeutralMob);
            boolean predator = Ecology.isPredatorOf(other, mob);
            boolean onKin = Cortex.of(mob).society().isAfterMyKin(other, now);
            double d = other.distanceToSqr(mob);
            double reach = hunting || onKin ? 12.0 : (predator ? predatorSight : dangerRadius);
            if (predator && hunting) {
                reach = Math.max(reach, predatorSight);
            }
            double urgency = onKin ? d * 0.1 : d; // whoever is after a calf matters more than one who stands around
            if ((hunting || hostile || predator || onKin) && d <= reach * reach && urgency < best) {
                best = urgency;
                noticedId = other.getId();
                noticedUntil = now + 30L;
                distanceSq = d;
            }
        }
        if (best < Double.MAX_VALUE && noticedId != before && (before == -1 || distanceSq <= STARTLING_SQ)) {
            threatAt = Math.min(threatAt, now); // look there now, not when it is time for the next look
        }
    }

    void beware(LivingEntity who, long now) {
        noticedId = who.getId();
        noticedUntil = now + 60L;
        threatAt = now;
    }

    /** Whether someone is visibly after this one: by its vanilla target, or on a hunt of its pack. */
    private static boolean isAfter(Mob other, LivingEntity prey) {
        return other.getTarget() == prey || Cortex.of(other).society().isHunting(prey);
    }

    /** Remembers the friend most worth running to; whether they are really seen is checked when it matters. */
    void noticeProtector(List<LivingEntity> candidates, FluctlightState s, long now) {
        if (!TacticalMind.seeksProtection(s)) {
            return;
        }
        float best = 0.0f;
        for (int i = 0; i < candidates.size(); i++) {
            LivingEntity other = candidates.get(i);
            float lambda = s.getLambda(other.getUUID().getMostSignificantBits(), other.getUUID().getLeastSignificantBits());
            if (other == mob || !other.isAlive() || lambda <= TacticalMind.PROTECTOR_LAMBDA) {
                continue;
            }
            float score = TacticalMind.protectorScore(lambda, strengthOf(other),
                    other.getHealth() / Math.max(1.0f, other.getMaxHealth()), mob.distanceTo(other));
            if (score > best) {
                best = score;
                protectorId = other.getId();
                protectorUntil = now + 60L;
            }
        }
    }

    /** 0 for a hen, about half for a player or a wolf, 1 for an iron golem. */
    private static float strengthOf(LivingEntity e) {
        double bite = e.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? e.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0.0;
        return (float) Math.min(1.0, e.getMaxHealth() / 60.0 + bite / 20.0 + (e instanceof Player ? 0.2 : 0.0));
    }

    void senseProtector(ServerLevel level, FluctlightState s, MindPercept in, long now) {
        if (now < protectorAt) {
            return;
        }
        if (!TacticalMind.seeksProtection(s)) {
            in.protector.forget();
            protectorAt = now + 20L;
            return;
        }
        Entity candidate = now < protectorUntil ? level.getEntity(protectorId) : null;
        if (candidate == null) {
            if (!in.protector.knownWithin(now, PROTECTOR_FORGOTTEN) || !isAlive(level, in.protector)) {
                in.protector.forget();
            }
            protectorAt = now + 5L;
            return;
        }
        Sight sight = look(candidate, FOCUS_SIGHT_SQ, false);
        UUID id = candidate.getUUID();
        // Someone new behind a wall does not replace the one whose place is known
        if (sight == Sight.VISIBLE || in.protector.is(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
            observe(in.protector, candidate, id.getMostSignificantBits(), id.getLeastSignificantBits(), sight, now);
        }
        protectorAt = now + (sight == Sight.UNKNOWN ? RETRY : 10L);
    }

    /** A bite, or the sight of someone bitten: tells who and roughly where. */
    void onHarm(MindPercept in, LivingEntity victim, LivingEntity attacker, long now) {
        UUID id = attacker.getUUID();
        boolean same = in.threat.is(id.getMostSignificantBits(), id.getLeastSignificantBits());
        if (!same && in.threatHarmedWard && in.threat.visible() && victim != mob) {
            return; // busy with another attacker right now
        }
        if (!same) {
            in.threatOnSelf = false;
            in.threatOnWard = false;
            in.threatHarmedWard = false;
        }
        in.threatIsPredator = Ecology.isPredatorOf(attacker, mob);
        in.threatOnKin = Cortex.of(mob).society().isAfterMyKin(attacker, now);
        hearAttacker(in.threat, victim, attacker, now);
        if (victim == mob) {
            in.threatOnSelf = true;
        } else {
            in.threatOnWard = true;
            in.threatHarmedWard = true;
        }
        threatAt = now;
    }

    /** The scream comes from the victim; only a close attacker is betrayed by its own noise. */
    static void hearAttacker(Sighting sighting, LivingEntity victim, LivingEntity attacker, long now) {
        UUID id = attacker.getUUID();
        Entity source = attacker.distanceToSqr(victim) <= 36.0 ? attacker : victim;
        sighting.hear(id.getMostSignificantBits(), id.getLeastSignificantBits(),
                source.getX(), source.getY(), source.getZ(), now);
    }

    private void senseThreat(ServerLevel level, FluctlightState s, MindPercept in, long now) {
        if (now < threatAt) {
            return;
        }
        LivingEntity ward = visibleWard(level, in, now);
        LivingEntity threat = pickThreat(level, in, ward, now);
        if (threat == null) {
            if (!in.threat.knownWithin(now, THREAT_FORGOTTEN) || !isAlive(level, in.threat)) {
                in.threat.forget();
                in.threatIsPredator = false;
                in.threatOnKin = false;
                in.threatOnSelf = false;
                in.threatOnWard = false;
                in.threatHarmedWard = false;
            }
            threatAt = now + 5L;
            return;
        }
        UUID id = threat.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (!in.threat.is(most, least)) {
            in.threatOnSelf = false;
            in.threatOnWard = false;
            in.threatHarmedWard = false;
        }
        in.threatIsPredator = Ecology.isPredatorOf(threat, mob);
        in.threatOnKin = Cortex.of(mob).society().isAfterMyKin(threat, now);
        Sight sight = look(threat, THREAT_SIGHT_SQ, in.threatHarmedWard);
        if (sight == Sight.VISIBLE) {
            surprised = isSurprise(in.threat, most, least, now);
        }
        observe(in.threat, threat, most, least, sight, now);
        if (sight == Sight.VISIBLE) {
            LivingEntity prey = threat instanceof Mob hunter ? hunter.getTarget() : null;
            in.threatOnSelf = prey == mob || mob.getLastHurtByMob() == threat
                    || (in.threatIsPredator && threat instanceof Mob hunter && isAfter(hunter, mob));
            boolean harmed = ward != null && ward.getLastHurtByMob() == threat;
            in.threatHarmedWard = harmed || (in.threatHarmedWard && ward == null);
            in.threatOnWard = in.threatHarmedWard || (ward != null && prey == ward);
        }
        threatAt = now + (sight == Sight.UNKNOWN ? RETRY : (in.threatHarmedWard ? 5L : 10L));
    }

    private boolean isSurprise(Sighting known, long most, long least, long now) {
        if (known.is(most, least) && known.seenAt >= 0L && now - known.seenAt < SURPRISE_AFTER) {
            return false;
        }
        if (most == surpriseMost && least == surpriseLeast && now - surprisedAt < SURPRISE_AFTER) {
            return false;
        }
        surpriseMost = most;
        surpriseLeast = least;
        surprisedAt = now;
        return true;
    }

    private LivingEntity visibleWard(ServerLevel level, MindPercept in, long now) {
        Sighting ward = in.drive == IntentCommand.PROTECT_ALLY && in.focus().known() ? in.focus() : in.partner;
        return ward.seenWithin(now, SEEN_JUST_NOW) && BodyController.resolve(level, ward) instanceof LivingEntity living ? living : null;
    }

    private LivingEntity pickThreat(ServerLevel level, MindPercept in, LivingEntity ward, long now) {
        if (in.threat.knownWithin(now, THREAT_FRESH) && (in.threatOnWard || in.threatOnSelf)
                && BodyController.resolve(level, in.threat) instanceof LivingEntity current && current.isAlive()) {
            return current;
        }
        if (ward != null && isFoe(ward.getLastHurtByMob())) {
            return ward.getLastHurtByMob();
        }
        LivingEntity own = mob.getLastHurtByMob();
        if (own != null && own.isAlive() && own != mob) {
            return own;
        }
        return now < noticedUntil && level.getEntity(noticedId) instanceof LivingEntity noticed && noticed.isAlive()
                ? noticed : null;
    }

    private boolean isFoe(LivingEntity e) {
        return e != null && e.isAlive() && e != mob && !mob.isAlliedTo(e);
    }

    private static boolean isAlive(ServerLevel level, Sighting s) {
        return BodyController.resolve(level, s) instanceof LivingEntity living && living.isAlive();
    }

    // ---- Eyes and ears --------------------------------------------------------------------------------

    private Sight look(Entity target, double rangeSq, boolean urgent) {
        if (target == null || !target.isAlive() || target.isSpectator()
                || mob.distanceToSqr(target) > rangeSq) {
            return Sight.HIDDEN;
        }
        return shadow ? ServerTickBudgets.hasLineOfSightLeftover(mob, target)
                : ServerTickBudgets.hasLineOfSightBudgeted(mob, target, urgent);
    }

    static void observe(Sighting sighting, Entity target, long most, long least, Sight sight, long now) {
        if (sight == Sight.VISIBLE) {
            Vec3 heading = target.getKnownMovement();
            sighting.look(sight, most, least, target.getX(), target.getY(), target.getZ(), heading.x, heading.z, now);
        } else {
            sighting.look(sight, most, least, 0.0, 0.0, 0.0, 0.0, 0.0, now);
        }
    }

    private boolean isAudible(Entity e) {
        return e != null && e.isAlive() && !e.isSpectator() && !e.isShiftKeyDown() && isMoving(e)
                && mob.distanceToSqr(e) <= HEARING_SQ;
    }

    /** Players move client-side: getDeltaMovement() stays near zero on the server. */
    private static boolean isMoving(Entity e) {
        Vec3 v = e instanceof ServerPlayer player ? player.getKnownMovement() : e.getDeltaMovement();
        return v.horizontalDistanceSqr() > MOVING_SQ;
    }
}
