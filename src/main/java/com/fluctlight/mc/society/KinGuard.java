package com.fluctlight.mc.society;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindPercept;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.social.HerdStyle;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.KinDefense;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * One large animal standing up for its own: a cow for her herd, a polar bear for her cub. Only ever against other
 * mobs. What people do to animals is between them, and vanilla has its own answer to people near a cub.
 */
final class KinGuard {
    private static final long HARM_REMEMBERED = 100L;
    private static final long RESOLVED = 100L;
    private static final long LITTLE_REMEMBERED = 60L;
    private static final long SEEN_JUST_NOW = 40L;
    private static final long FOLLOW_UP = 5L;

    private final Mob mob;
    private final Sighting ward = new Sighting();
    private final HerdTactics.Spot spot = new HerdTactics.Spot();

    /** The nearest young one that is its business. */
    private Mob little;
    private long littleUntil;
    /** Who hurt whom, as far as it saw that itself. */
    private UUID culprit;
    private LivingEntity hurt;
    private long harmUntil;

    private LivingEntity kin;
    private long wardLookAt;
    private long resolvedUntil;
    private KinDefense.Answer last = KinDefense.Answer.NONE;
    private long nextMoveAt;
    private boolean stirred;

    KinGuard(Mob mob) {
        this.mob = mob;
    }

    // ---- Whose business it is -------------------------------------------------------------------------

    /** Remembers the nearest young one among those around. Costs no raycast. */
    void lookAfter(List<LivingEntity> around, long now) {
        if (!Ecology.defendsKin(mob)) {
            return;
        }
        double best = KinDefense.RADIUS * KinDefense.RADIUS;
        for (int i = 0; i < around.size(); i++) {
            if (around.get(i) instanceof Mob m && m.isBaby() && isKin(m) && m.distanceToSqr(mob) <= best) {
                best = m.distanceToSqr(mob);
                little = m;
                littleUntil = now + LITTLE_REMEMBERED;
            }
        }
    }

    private boolean isKin(LivingEntity other) {
        if (other == mob || other.getType() != mob.getType() || !other.isAlive()) {
            return false;
        }
        return Ecology.isTerritorial(mob) ? other.isBaby()
                : SocietyDirector.heart(mob).allegiance.sharesGroupWith(SocietyDirector.heart((Mob) other).allegiance);
    }

    /** It saw with its own eyes how that one hurt one of its own. */
    boolean sawHarm(LivingEntity victim, Mob attacker, long now) {
        if (!Ecology.defendsKin(mob) || !isKin(victim) || attacker.getType() == mob.getType()) {
            return false;
        }
        culprit = attacker.getUUID();
        hurt = victim;
        harmUntil = now + HARM_REMEMBERED;
        return true;
    }

    private boolean hasHarmed(LivingEntity foe, long now) {
        return now < harmUntil && foe.getUUID().equals(culprit);
    }

    /** The one of its own that this stranger threatens, or null. Costs no raycast, so it is not yet knowledge. */
    LivingEntity wardOf(LivingEntity other, long now) {
        if (!(other instanceof Mob foe) || foe.getType() == mob.getType() || !Ecology.defendsKin(mob)) {
            return null;
        }
        if (hasHarmed(foe, now) && isInReach(hurt, foe, KinDefense.RADIUS)) {
            return hurt;
        }
        LivingEntity target = foe.getTarget();
        if (target != null && isKin(target) && isInReach(target, foe, KinDefense.RADIUS)) {
            return target;
        }
        if (now < littleUntil && isInReach(little, foe, Ecology.isTerritorial(mob) ? KinDefense.WARN_RADIUS : KinDefense.CROWDING)
                && isUnwelcome(foe)) {
            return little;
        }
        return null;
    }

    private boolean isInReach(LivingEntity one, Mob foe, double radius) {
        return one != null && one.isAlive() && one.level() == mob.level() && one.distanceToSqr(foe) <= radius * radius
                && one.distanceToSqr(mob) <= KinDefense.RADIUS * KinDefense.RADIUS;
    }

    /** Whose mere presence near a young one is too much. */
    private boolean isUnwelcome(Mob foe) {
        if (Ecology.isTerritorial(mob)) {
            return Ecology.isWildHunter(foe) || (foe instanceof Enemy && !(foe instanceof NeutralMob));
        }
        return Ecology.isWildHunter(foe) && foe.getType().is(Ecology.PACK_HUNTERS);
    }

    // ---- What it does ---------------------------------------------------------------------------------

    /** Whether it has made up its mind to stand, so that a bite does not make it run at once. */
    boolean isResolved(long now) {
        return now < resolvedUntil;
    }

    boolean hasItInIt(FluctlightState s, MindPercept in) {
        return Ecology.isTerritorial(mob) ? !mob.isBaby() && in.hp >= KinDefense.BEAR_HEALTHY
                : KinDefense.stands(Ecology.herdStyleOf(mob), mob.isBaby(), s.boldness, in.hp);
    }

    /** @return true if it stands up for someone now; the cue tells how */
    boolean answer(ServerLevel level, FluctlightState s, MindPercept in, SocialCue cue, long now) {
        KinDefense.Answer answer = weigh(level, s, in, cue, now);
        stirred = answer != last || (answer.isContact() && now >= nextMoveAt);
        if (stirred) {
            nextMoveAt = now + FOLLOW_UP;
        }
        last = answer;
        return answer != KinDefense.Answer.NONE;
    }

    /** Whether the last answer must not wait for the next regular thought. */
    boolean stirred() {
        return stirred;
    }

    private KinDefense.Answer weigh(ServerLevel level, FluctlightState s, MindPercept in, SocialCue cue, long now) {
        if (!Ecology.defendsKin(mob) || !hasItInIt(s, in) || !in.threat.seenWithin(now, SEEN_JUST_NOW)
                || !(level.getEntity(new UUID(in.threat.most, in.threat.least)) instanceof Mob foe) || !foe.isAlive()) {
            resolvedUntil = 0L;
            return KinDefense.Answer.NONE;
        }
        double foeX = in.threat.expectedX(now);
        double foeZ = in.threat.expectedZ(now);
        double toSelf = distance(foeX, in.threat.y, foeZ, mob.getX(), mob.getY(), mob.getZ());
        LivingEntity threatened = wardOf(foe, now);
        double toWard;
        if (threatened != null) {
            kin = threatened;
            if (!seesWard(now)) {
                return KinDefense.Answer.NONE;
            }
            toWard = distance(foeX, in.threat.y, foeZ, ward.x, ward.y, ward.z);
        } else if (isResolved(now) && in.threatOnSelf) {
            toWard = toSelf; // it turned on the defender
        } else {
            return KinDefense.Answer.NONE;
        }
        boolean pet = foe instanceof TamableAnimal t && t.isTame();
        boolean harmed = hasHarmed(foe, now) || mob.getLastHurtByMob() == foe;
        KinDefense.Answer answer = Ecology.isTerritorial(mob)
                ? KinDefense.ofBear(toWard, harmed || threatened != null && foe.getTarget() == threatened, pet)
                : KinDefense.ofHerd(toWard, toSelf, harmed, pet);
        if (answer == KinDefense.Answer.NONE) {
            return answer;
        }
        if (threatened != null) {
            resolvedUntil = now + RESOLVED;
        }
        cue.suggest(SocialAct.STAND_GROUND).lookAt(foeX, in.threat.y + 0.7, foeZ);
        if (answer.isContact()) {
            cue.goTo(foeX, in.threat.y, foeZ, 0.0).about(in.threat.most, in.threat.least);
            cue.gentle = answer == KinDefense.Answer.SHOVE;
        } else {
            HerdTactics.guardPost(ward.x, ward.z, foeX, foeZ, false, 0.0, 0.0, mob.getX(), mob.getZ(), spot);
            cue.goTo(spot.x, ward.y, spot.z, 1.0);
            cue.warns = answer == KinDefense.Answer.WARN;
        }
        return answer;
    }

    private boolean seesWard(long now) {
        UUID id = kin.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        if (now >= wardLookAt || !ward.is(most, least)) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, kin, false);
            wardLookAt = now + (sight == Sight.UNKNOWN ? 1L : 5L);
            if (sight == Sight.VISIBLE) {
                Vec3 v = kin.getKnownMovement();
                ward.look(sight, most, least, kin.getX(), kin.getY(), kin.getZ(), v.x, v.z, now);
            } else {
                ward.look(sight, most, least, 0.0, 0.0, 0.0, 0.0, 0.0, now);
            }
        }
        // A young one that runs behind its defender for a moment is not gone
        return ward.knownWithin(now, SEEN_JUST_NOW);
    }

    private static double distance(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = ax - bx;
        double dy = ay - by;
        double dz = az - bz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
