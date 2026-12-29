package com.fluctlight.mc.society;

import com.fluctlight.mc.ai.VillagerEmergenceHooks;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.MindPolicy;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.Sighting;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.mind.Waypoint;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.SocialAct;
import com.fluctlight.mc.core.social.SocialCue;
import com.fluctlight.mc.core.social.VillageDefense;
import com.fluctlight.mc.server.ServerTickBudgets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * One of a village: cries out when a monster comes, runs behind a golem, or is the golem. There is no group behind
 * this and no register of who lives where; whoever hears the cry answers it. Only ever against monsters: what
 * happens between people and a village stays with vanilla.
 */
final class VillageLife {
    private static final long ALARM = 120L;
    /** One cry in so long, and whoever heard one just now does not add another. */
    private static final long CALL_COOLDOWN = 100L;
    private static final long LOOK_OUT = 20L;
    private static final long FOE_REMEMBERED = 120L;
    private static final long REFUGE_REMEMBERED = 60L;
    private static final long NO_WAY = 60L;
    private static final long FOLLOW_UP = 5L;
    private static final double PLACE = 3.5;
    /** From here on it is far enough for someone who only heard about it. */
    private static final double FAR = 12.0;

    private final Mob mob;
    private final CoverSense cover;
    private final VillageToss toss;
    private BlockPos threshold;
    private long escapeUntil;
    private long homeBlockedUntil;
    private long relievedUntil;
    private double reliefX;
    private double reliefZ;
    private final Sighting foe = new Sighting();
    private final HerdTactics.Spot spot = new HerdTactics.Spot();
    private final Waypoint shelter = new Waypoint();

    // What frightens it
    private long alarmUntil;
    private long callReadyAt;
    private long lookOutAt;
    private double dangerX;
    private double dangerY;
    private double dangerZ;
    /** The one it saw itself, for a guardian that comes to its cry to look for. */
    private Mob menace;

    // Someone to run to
    private IronGolem refuge;
    private long refugeLookAt;
    private long refugeSeenAt = Long.MIN_VALUE / 2;
    private double refugeX;
    private double refugeY;
    private double refugeZ;
    private long refugeBlockedUntil;

    // The guardian's part
    private Mob caller;
    private double wardX;
    private double wardY;
    private double wardZ;
    private boolean harmed;
    private long foeUntil;
    private long foeLookAt;
    private long identifyAt;
    private VillageDefense.Answer last = VillageDefense.Answer.NONE;
    private long nextMoveAt;
    private boolean stirred;

    VillageLife(Mob mob) {
        this.mob = mob;
        cover = new CoverSense(mob);
        toss = SocietyDirector.life(mob).toss();
    }

    // ---- Who is who -----------------------------------------------------------------------------------

    /** Whether the village would stand up to this one: a monster, or a wild animal that is after one of its people. */
    static boolean isMenace(LivingEntity e) {
        if (!(e instanceof Mob m) || !m.isAlive() || Ecology.isOfVillage(m) || (m instanceof TamableAnimal pet && pet.isTame())) {
            return false;
        }
        return m instanceof Enemy ? !(m instanceof NeutralMob) || isAfterVillage(m)
                : m instanceof NeutralMob && !m.getType().is(Ecology.HERDING) && isAfterVillage(m);
    }

    private static boolean isAfterVillage(Mob m) {
        return m.getTarget() != null && Ecology.isOfVillage(m.getTarget());
    }

    private boolean guards() {
        return mob.getType().is(Ecology.VILLAGE_GUARDIANS);
    }

    boolean isAlarmed(long now) {
        return now < alarmUntil;
    }

    double dangerX() {
        return dangerX;
    }

    double dangerZ() {
        return dangerZ;
    }

    double dangerY() {
        return dangerY;
    }

    // ---- Eyes and ears --------------------------------------------------------------------------------

    /** One look around together with the observation step. Raycasts only where there is something to look at. */
    void lookAround(SocietyDirector director, List<LivingEntity> around, long now) {
        if (guards()) {
            return;
        }
        Mob nearest = null;
        double best = VillageDefense.WITNESS * VillageDefense.WITNESS;
        IronGolem golem = null;
        double golemAt = Double.MAX_VALUE;
        for (int i = 0; i < around.size(); i++) {
            LivingEntity e = around.get(i);
            double d = e.distanceToSqr(mob);
            if (e instanceof IronGolem g && d < golemAt && g.getTarget() != mob) {
                golem = g;
                golemAt = d;
            } else if (d <= best && isMenace(e)) {
                nearest = (Mob) e;
                best = d;
            }
        }
        if (toss != null) {
            toss.observe(around, now);
        }
        if (nearest != null && (now >= lookOutAt || nearest != menace && best <= 64.0)) {
            lookOutAt = now + LOOK_OUT;
            Mob seen = nearest;
            director.glance(mob, seen, now + LOOK_OUT, () -> cry(director, seen, mob.level().getGameTime()));
        }
        if (golem != null && now >= refugeLookAt && (nearest != null || isAlarmed(now))) {
            refugeLookAt = now + LOOK_OUT;
            IronGolem seen = golem;
            director.glance(mob, seen, now + LOOK_OUT, () -> {
                refuge = seen;
                refugeSeenAt = mob.level().getGameTime();
                refugeX = seen.getX();
                refugeY = seen.getY();
                refugeZ = seen.getZ();
            });
        }
    }

    /** It knows of a monster right here: frightened itself, and lets the others know. */
    void cry(SocietyDirector director, Mob monster, long now) {
        menace = monster;
        alarm(monster.getX(), monster.getY(), monster.getZ(), now);
        if (now < callReadyAt) {
            return;
        }
        callReadyAt = now + CALL_COOLDOWN;
        UUID own = mob.getUUID();
        UUID id = monster.getUUID();
        director.callVillage(mob, Observation.seen(Observation.Kind.DANGER, own.getMostSignificantBits(), own.getLeastSignificantBits(),
                (int) now, id.getMostSignificantBits(), id.getLeastSignificantBits(), monster.getX(), monster.getY(), monster.getZ(),
                now, ALARM, 1), VillageDefense.EARSHOT, now);
    }

    private void alarm(double x, double y, double z, long now) {
        if (!isAlarmed(now)) {
            escapeUntil = now + 5L;
            relievedUntil = 0L;
        }
        alarmUntil = now + ALARM;
        dangerX = x;
        dangerY = y;
        dangerZ = z;
    }

    /** A cry from the village. People take cover at once; a guardian goes and looks. */
    void hear(Observation what, Mob from, long now) {
        callReadyAt = Math.max(callReadyAt, now + CALL_COOLDOWN);
        if (!isAlarmed(now) || !guards() && menace == null) {
            alarm(what.matterX(VillageDefense.CONTACT), what.y, what.matterZ(VillageDefense.CONTACT), now);
        }
        if (guards() && !foe.known()) {
            alarmUntil = now + ALARM;
            caller = from;
            wardX = what.x;
            wardY = what.y;
            wardZ = what.z;
            identifyAt = now;
        }
    }

    // ---- The guardian ---------------------------------------------------------------------------------

    /** Whether it knows about this one already and needs no other look to go on. */
    boolean isDealingWith(Mob monster, long now) {
        UUID id = monster.getUUID();
        return harmed && now < foeUntil && foe.is(id.getMostSignificantBits(), id.getLeastSignificantBits()) && foe.seenWithin(now, 20L);
    }

    /** It saw who hurt one of the village, or was hurt itself. */
    void sawHarm(LivingEntity victim, Mob monster, long now) {
        if (guards() && mob.canAttack(monster) && (!foe.known() || isWorse(victim, monster))) {
            take(monster, true, victim.getX(), victim.getY(), victim.getZ(), now);
        }
    }

    private boolean isWorse(LivingEntity victim, Mob monster) {
        UUID id = monster.getUUID();
        if (foe.is(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
            return true;
        }
        double held = VillageDefense.urgency(harmed, Math.sqrt(mob.distanceToSqr(foe.x, foe.y, foe.z)), flat(foe.x, foe.z, wardX, wardZ));
        return VillageDefense.urgency(true, mob.distanceTo(monster), monster.distanceTo(victim)) > held;
    }

    private void take(Mob monster, boolean drewBlood, double x, double y, double z, long now) {
        UUID id = monster.getUUID();
        long most = id.getMostSignificantBits();
        long least = id.getLeastSignificantBits();
        harmed = drewBlood || harmed && foe.is(most, least);
        Vec3 v = monster.getKnownMovement();
        foe.look(Sight.VISIBLE, most, least, monster.getX(), monster.getY(), monster.getZ(), v.x, v.z, now);
        foeUntil = now + FOE_REMEMBERED;
        foeLookAt = now + FOLLOW_UP;
        wardX = x;
        wardY = y;
        wardZ = z;
        alarm(monster.getX(), monster.getY(), monster.getZ(), now);
    }

    private void letGo() {
        foe.forget();
        harmed = false;
    }

    /** The foe it is dealing with, as long as it keeps seeing them. */
    private Mob follow(ServerLevel level, long now) {
        if (!foe.known()) {
            return null;
        }
        if (now >= foeUntil || !(level.getEntity(new UUID(foe.most, foe.least)) instanceof Mob m) || !m.isAlive() || !mob.canAttack(m)) {
            letGo();
            return null;
        }
        if (now >= foeLookAt) {
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, m, false);
            foeLookAt = now + (sight == Sight.UNKNOWN ? 1L : FOLLOW_UP);
            Vec3 v = m.getKnownMovement();
            foe.look(sight, foe.most, foe.least, m.getX(), m.getY(), m.getZ(), v.x, v.z, now);
            // One that has left the village alone and is gone from it is no longer its business
            if (sight == Sight.VISIBLE && (isAfterVillage(m) || flat(m.getX(), m.getZ(), wardX, wardZ) <= VillageDefense.EARSHOT)) {
                foeUntil = now + FOE_REMEMBERED;
            }
        }
        return m;
    }

    /** Came to a cry, or has someone before it: looks who it is about. */
    private Mob identify(long now) {
        if (now < identifyAt) {
            return null;
        }
        identifyAt = now + FOLLOW_UP;
        Mob suspect = null;
        boolean blood = false;
        double x = wardX;
        double y = wardY;
        double z = wardZ;
        if (isAlarmed(now) && caller != null && caller.isAlive()) {
            VillageLife theirs = SocietyDirector.life(caller).village();
            LivingEntity attacker = caller.getLastHurtByMob();
            if (attacker != null && isMenace(attacker)) {
                suspect = (Mob) attacker;
                blood = true;
            } else if (theirs != null && theirs.menace != null && isMenace(theirs.menace)) {
                suspect = theirs.menace;
            }
        }
        if (suspect == null && mob instanceof SnowGolem && mob.getTarget() instanceof Enemy) {
            // Chosen the vanilla way; from here on it looks past its friends before it throws
            suspect = (Mob) mob.getTarget();
            x = mob.getX();
            y = mob.getY();
            z = mob.getZ();
        }
        if (suspect == null || !mob.canAttack(suspect) || mob.distanceToSqr(suspect) > VillageDefense.REFUGE * VillageDefense.REFUGE) {
            return null;
        }
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, suspect, false);
        if (sight != Sight.VISIBLE) {
            identifyAt = sight == Sight.UNKNOWN ? now + 1L : identifyAt;
            return null;
        }
        take(suspect, blood, x, y, z, now);
        return suspect;
    }

    // ---- What it does ---------------------------------------------------------------------------------

    /** Fills in what the village suggests to this one, if anything. */
    void answer(ServerLevel level, SocialCue cue, IntentCommand drive, long now) {
        if (guards()) {
            stand(level, cue, now);
        } else {
            stirred = false;
            boolean alarmed = isAlarmed(now);
            if (!alarmed && alarmUntil != 0L) {
                alarmUntil = 0L;
                threshold = null;
                cover.forget();
                if (menace != null && !menace.isAlive()) {
                    UUID own = mob.getUUID();
                    SocietyDirector.of(level).callVillage(mob, Observation.seen(Observation.Kind.ALL_CLEAR,
                            own.getMostSignificantBits(), own.getLeastSignificantBits(), (int) now, 0L, 0L,
                            mob.getX(), mob.getY(), mob.getZ(), now, 40L, 1), VillageDefense.EARSHOT, now);
                }
                menace = null;
            }
            // A civilian never turns PROTECT_ALLY into a melee charge, even before a cry reaches it.
            cue.civilian = alarmed || toss != null;
            if (toss != null && drive != IntentCommand.STALK_AND_BETRAY) {
                Villager villager = (Villager) mob;
                if (alarmed) {
                    throughDoor(level, villager);
                    if (villager.getVillagerData().getProfession() == VillagerProfession.NONE) {
                        cue.haste = 1.1f;
                    }
                }
                boolean behind = hasRefuge(now) && mob.distanceToSqr(refugeX, refugeY, refugeZ) < 16.0
                        && flat(mob.getX(), mob.getZ(), dangerX, dangerZ) > flat(refugeX, refugeZ, dangerX, dangerZ);
                if ((!alarmed || now >= escapeUntil && menace != null)
                        && toss.suggest(level, cue, alarmed ? menace : null, behind || cover.isThere(), drive, now)) {
                    return;
                }
            }
            if (alarmed) {
                takeCover(level, cue, now);
            } else if (now < relievedUntil) {
                cue.suggest(SocialAct.RELIEF).lookAt(reliefX, mob.getEyeY(), reliefZ);
            }
        }
    }

    /** Whether this must not wait for the next regular thought. */
    boolean stirred() {
        return stirred;
    }

    private void stand(ServerLevel level, SocialCue cue, long now) {
        Mob monster = follow(level, now);
        if (monster == null) {
            monster = identify(now);
        }
        VillageDefense.Answer answer = VillageDefense.Answer.NONE;
        if (monster != null) {
            double x = foe.expectedX(now);
            double z = foe.expectedZ(now);
            answer = VillageDefense.decide(harmed, mob instanceof SnowGolem, Math.sqrt(mob.distanceToSqr(x, foe.y, z)), flat(x, z, wardX, wardZ));
            if (answer == VillageDefense.Answer.ENGAGE) {
                cue.suggest(SocialAct.STAND_GROUND).lookAt(x, foe.y + 0.7, z).goTo(x, foe.y, z, 0.0).about(foe.most, foe.least);
            } else if (answer == VillageDefense.Answer.INTERPOSE) {
                HerdTactics.guardPost(wardX, wardZ, x, z, false, 0.0, 0.0, mob.getX(), mob.getZ(), spot);
                cue.suggest(SocialAct.STAND_GROUND).lookAt(x, foe.y + 0.7, z).goTo(spot.x, wardY, spot.z, 1.0);
            }
        } else if (isAlarmed(now) && caller != null && mob.distanceToSqr(wardX, wardY, wardZ) > PLACE * PLACE) {
            cue.suggest(SocialAct.STAND_GROUND).lookAt(dangerX, dangerY + 0.7, dangerZ).goTo(wardX, wardY, wardZ, PLACE);
        }
        stirred = answer != last || (answer == VillageDefense.Answer.ENGAGE && now >= nextMoveAt);
        if (stirred) {
            nextMoveAt = now + FOLLOW_UP;
        }
        last = answer;
    }

    void relief(Observation what, long now) {
        // A distant call never cancels danger seen here.
        relievedUntil = now + 30L;
        reliefX = what.x;
        reliefZ = what.z;
    }

    private void throughDoor(ServerLevel level, Villager villager) {
        BlockPos feet = mob.blockPosition();
        if (level.getBlockState(feet).is(BlockTags.WOODEN_DOORS)) {
            threshold = feet;
        } else if (threshold != null && mob.distanceToSqr(Vec3.atCenterOf(threshold)) >= 1.25) {
            VillagerEmergenceHooks.closeBehind(level, villager, threshold, dangerX, dangerZ);
            threshold = null;
        }
    }

    private boolean home(ServerLevel level, SocialCue cue, long now) {
        if (now < homeBlockedUntil || !(mob instanceof Villager villager)) {
            return false;
        }
        GlobalPos home = villager.getBrain().getMemory(MemoryModuleType.HOME).orElse(null);
        if (home == null || !home.dimension().equals(level.dimension()) || !level.hasChunkAt(home.pos())) {
            return false;
        }
        Vec3 bed = Vec3.atBottomCenterOf(home.pos());
        if (mob.distanceToSqr(bed) > 24 * 24 || (bed.x - mob.getX()) * (dangerX - mob.getX())
                + (bed.z - mob.getZ()) * (dangerZ - mob.getZ()) >= 0.0) {
            return false;
        }
        hide(cue, bed.x, bed.y, bed.z);
        return true;
    }

    private void hide(SocialCue cue, double x, double y, double z) {
        cue.sheltered = true;
        cue.exit(x, y, z);
        if (mob.distanceToSqr(x, y, z) <= 2.25) {
            cue.suggest(SocialAct.LOOK_UP);
        } else {
            cue.suggest(SocialAct.EVADE).goTo(x, y, z, 1.2);
        }
    }

    private void takeCover(ServerLevel level, SocialCue cue, long now) {
        cue.lookAt(dangerX, dangerY + 0.7, dangerZ);
        if (hasRefuge(now)) {
            TacticalMind.behind(refugeX, refugeZ, dangerX, dangerZ, MindPolicy.SHELTER_DISTANCE, shelter);
            cue.sheltered = true;
            cue.exit(shelter.x, refugeY, shelter.z); // fear of its own takes the same way
            if (mob.distanceToSqr(shelter.x, refugeY, shelter.z) <= 4.0) {
                cue.suggest(SocialAct.LOOK_UP);
            } else {
                cue.suggest(SocialAct.EVADE).goTo(shelter.x, refugeY, shelter.z, 1.2);
            }
        } else if (cue.hasExit) {
            cue.remembered = true;
            cue.suggest(SocialAct.EVADE).goTo(cue.exitX, cue.exitY, cue.exitZ, 1.2);
        } else if (home(level, cue, now)) {
            return;
        } else if (cover.seek(level, dangerX, dangerY + 1.5, dangerZ, now)) {
            hide(cue, cover.x(), cover.y(), cover.z());
        } else if (flat(mob.getX(), mob.getZ(), dangerX, dangerZ) < FAR) {
            HerdTactics.away(mob.getX(), mob.getZ(), dangerX, dangerZ, 8.0, spot);
            cue.suggest(SocialAct.EVADE).goTo(spot.x, mob.getY(), spot.z, 1.5);
        } else {
            cue.suggest(SocialAct.LOOK_UP);
        }
    }

    private boolean hasRefuge(long now) {
        return refuge != null && refuge.isAlive() && now - refugeSeenAt <= REFUGE_REMEMBERED && now >= refugeBlockedUntil
                && VillageDefense.isRefuge(mob.getX(), mob.getZ(), refugeX, refugeZ, SocietyDirector.share(refuge), dangerX, dangerZ);
    }

    /** Temporarily skip the refuge whose path just failed. */
    void refugeBlocked(long now) {
        if (hasRefuge(now)) {
            refugeBlockedUntil = now + NO_WAY;
        } else if (cover.isFound()) {
            cover.blocked(now + NO_WAY);
        } else {
            homeBlockedUntil = now + NO_WAY;
        }
    }

    private static double flat(double ax, double az, double bx, double bz) {
        return Math.sqrt((ax - bx) * (ax - bx) + (az - bz) * (az - bz));
    }

    // ---- For tests and tools --------------------------------------------------------------------------

    boolean isAfter(Entity e) {
        UUID id = e.getUUID();
        return foe.is(id.getMostSignificantBits(), id.getLeastSignificantBits());
    }
}
