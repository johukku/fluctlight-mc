package com.fluctlight.mc.society;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightConfig.CortexMode;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.Appetite;
import com.fluctlight.mc.core.social.Collective;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.KinDefense;
import com.fluctlight.mc.core.social.Morale;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.core.social.Observation;
import com.fluctlight.mc.core.social.SquadRank;
import com.fluctlight.mc.entity.legion.Stillness;
import com.fluctlight.mc.core.social.VillageDefense;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.world.SpatialMobGrid;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * All groups of one world, and the only way anything passes between their members: a call takes time to arrive, and a
 * death counts for those who really saw it. Runs on what the mobs' own observation steps deliver; it never searches
 * the world.
 *
 * Groups live in server memory. Each member carries the id of its group, so after a reload the group is there again
 * as soon as the first member thinks.
 */
public final class SocietyDirector {
    private static final int GLANCES_PER_TICK = 4;
    private static final int DELIVERIES_PER_TICK = 4;
    private static final int MINDS_PER_TICK = 2;
    private static final int MAX_WAITING = 256;
    private static final double WITNESS_RADIUS = 16.0;
    private static final float DEAR = 0.30f;
    /** A group no larger than this would rather be part of a larger one. */
    private static final int SCATTERED = 2;
    /** Long enough to answer within the 20 ticks in which the dead lie there. */
    private static final long DEATH_VISIBLE = 18L;
    private static final long HOP = 6L;
    private static final int VILLAGERS_LISTENING = 8;

    private static final Map<ResourceKey<Level>, SocietyDirector> WORLDS = new HashMap<>();

    private record Glance(Mob looker, LivingEntity subject, long until, Runnable onSeen) {
    }

    private record Call(Mob caller, Mob receiver, Observation what, long dueAt) {
    }

    private final ServerLevel level;
    private final Map<UUID, Collective> groups = new HashMap<>();
    private final List<Glance> glances = new ArrayList<>();
    private final List<Call> calls = new ArrayList<>();
    private final List<LivingEntity> buffer = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
    private final List<LivingEntity> afar = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
    private final List<Collective> order = new ArrayList<>();
    private final List<Muster> musters = new ArrayList<>();
    private final Morale.Scene scene = new Morale.Scene();
    private final Random rng = new Random();
    private SpatialMobGrid grid;
    private int cursor;

    private SocietyDirector(ServerLevel level) {
        this.level = level;
    }

    public static SocietyDirector of(ServerLevel level) {
        SocietyDirector d = WORLDS.get(level.dimension());
        if (d == null || d.level != level) {
            d = new SocietyDirector(level);
            WORLDS.put(level.dimension(), d);
        }
        return d;
    }

    public static void clearLevel(ResourceKey<Level> dimension) {
        WORLDS.remove(dimension);
        LegionField.clearLevel(dimension);
        Stillness.clearLevel(dimension);
    }

    public static void clearAll() {
        WORLDS.clear();
        LegionField.clearAll();
        Stillness.clearAll();
    }

    /** How many soldiers there are in all worlds together, as far as anyone has counted lately. */
    public static int soldiersUnderArms() {
        return LegionField.underArms();
    }

    static FluctlightState heart(Mob mob) {
        return mob.getData(FluctlightAttachments.FLUCTLIGHT);
    }

    static SocialLife life(Mob mob) {
        return Cortex.of(mob).society();
    }

    static int day(ServerLevel level) {
        return (int) (level.getDayTime() / 24000L);
    }

    // ---- Groups ---------------------------------------------------------------------------------------

    /** The group this one belongs to, or null. */
    public Collective groupOf(FluctlightState s) {
        return s.allegiance.belongs() ? groups.get(new UUID(s.allegiance.groupMost, s.allegiance.groupLeast)) : null;
    }

    private Collective revive(Allegiance a, long now) {
        return groups.computeIfAbsent(new UUID(a.groupMost, a.groupLeast), id -> {
            Collective back = new Collective(a.groupMost, a.groupLeast, a.kind);
            back.gatherUntil(now + Collective.SILENT_AFTER);
            return back;
        });
    }

    /**
     * One look around, together with the observation step of the math core and before it.
     *
     * @param around what that step found within 16 blocks
     */
    public void observe(Mob mob, FluctlightState s, List<LivingEntity> around, float dtSec, long now) {
        SocialLife life = life(mob);
        CollectiveKind kind = Ecology.kindOf(mob);
        life.kin().lookAfter(around, now);
        lookAfterOwn(mob, s, life, around, now);
        if (Ecology.isWildHunter(mob)) {
            Appetite.pass(s, dtSec);
            life.pack().revoke(level, now);
        }
        Allegiance a = s.allegiance;
        if (a.belongs() && !a.kind.isSpontaneous()) {
            return; // someone founded it, and they look after it
        }
        if (kind == null || a.belongs() && a.kind != kind) {
            if (a.belongs()) {
                leave(mob, s);
            }
            if (kind == null) {
                return;
            }
        }
        Collective own = a.belongs() ? revive(a, now) : null;
        Collective other = null;
        double otherDistance = Double.MAX_VALUE;
        Collective neighbor = null;
        boolean loner = false;
        boolean banner = false;
        boolean turncoat = false;
        life.beginCompany();
        float suffering = 0.0f;
        int company = 0;
        for (int i = 0; i < around.size(); i++) {
            if (!(around.get(i) instanceof Mob o) || o == mob || !o.isAlive() || Ecology.kindOf(o) != kind
                    || (kind != CollectiveKind.SQUAD && o.getType() != mob.getType())) {
                continue;
            }
            FluctlightState os = heart(o);
            if (!RealmTreaties.serveTogether(mob, o)) {
                turncoat |= a.role != CollectiveRole.LEADER && a.belongs() && os.allegiance.sharesGroupWith(a);
                continue;
            }
            if (own != null && os.allegiance.sharesGroupWith(a)) {
                company++;
                suffering += os.x;
                life.meet(o, now);
                continue;
            }
            double d = o.distanceTo(mob);
            if (d > kind.joinRadius()) {
                continue;
            }
            banner |= carriesBanner(o);
            Collective theirs = groupOf(os);
            if (theirs == null) {
                loner |= !os.allegiance.belongs();
            } else if (theirs != own && !theirs.isFull() && !theirs.isBroken() && !theirs.isGathering(now)) {
                neighbor = theirs;
                if (d < otherDistance && isWorthJoining(s, own, theirs, now)) {
                    other = theirs;
                    otherDistance = d;
                }
            }
        }
        if (own != null && company + 1 > SCATTERED) {
            other = null;
        }
        life.endCompany(now);
        if (own != null && kind != CollectiveKind.SQUAD && !own.isGathering(now) && life.hasLostTheOthers(now)) {
            other = neighbor; // was led away, or lost its way: at home where it lives now
        }
        if (turncoat && own != null) {
            leave(mob, s); // serves someone else now
            return;
        }
        if (own != null && own.isBroken()) {
            leave(mob, s);
            life.stayAlone(now);
            return;
        }
        boolean captain = kind == CollectiveKind.SQUAD && carriesBanner(mob);
        boolean officer = kind == CollectiveKind.SQUAD && mob.getType().is(Ecology.SQUAD_OFFICERS);
        // An officer keeps the squad it leads, also after the world was loaded again
        boolean leads = captain || officer && a.belongs() && a.role == CollectiveRole.LEADER;
        if (other != null && !captain && now >= life.aloneUntil()) {
            if (own != null) {
                leave(mob, s);
            }
            own = join(mob, s, other, now);
        } else if (own == null && now >= life.aloneUntil()
                && (kind == CollectiveKind.SQUAD ? SquadRank.founds(captain, officer, banner, neighbor != null, loner) : loner || kind.minToForm() <= 1)) {
            UUID id = new UUID(rng.nextLong(), rng.nextLong());
            Collective founded = new Collective(id.getMostSignificantBits(), id.getLeastSignificantBits(), kind);
            groups.put(id, founded);
            own = join(mob, s, founded, now);
            leads = kind == CollectiveKind.SQUAD;
        }
        if (own == null) {
            return;
        }
        UUID id = mob.getUUID();
        if (!own.report(id.getMostSignificantBits(), id.getLeastSignificantBits(), s, !mob.isBaby(), now)) {
            leave(mob, s);
            return;
        }
        if (leads && !own.hasLeader()) {
            own.setLeader(id.getMostSignificantBits(), id.getLeastSignificantBits());
        }
        assignRole(mob, s, own, now);
        a.beginObservation();
        a.observeGroup(Morale.groupDeficit(company == 0 ? 0.0f : suffering / company, a.losses, company));
        if (company > 0) {
            a.inCompany(0.03f * dtSec);
        }
        life.squad().meetCaptain(this, s, own, now);
        if (kind == CollectiveKind.PACK) {
            life.pack().scout(around, s, now);
        }
    }

    /** Ties that are no group: a village, a caravan, a summoner, a memory. */
    private void lookAfterOwn(Mob mob, FluctlightState s, SocialLife life, List<LivingEntity> around, long now) {
        VillageLife village = life.village();
        if (village != null && isMinded()) {
            village.lookAround(this, around, now);
        }
        if (mob instanceof WanderingTrader trader) {
            Caravan.lookAround(this, trader, around, now);
        }
        if (life.vex() != null) {
            life.vex().step(level, s, now);
        }
        if (life.echo() != null) {
            life.echo().lookAround(this, around, now);
        }
        if (life.conduct() != null) {
            double reach = life.conduct().reach();
            if (reach > WITNESS_RADIUS && grid != null) {
                grid.queryNearby(mob, reach, afar);
                life.conduct().lookAround(afar, now);
            } else {
                life.conduct().lookAround(around, now);
            }
        }
    }

    /** Whether the people and golems of a village are led by their own minds. Otherwise nobody would answer a cry. */
    private static boolean isMinded() {
        return FluctlightConfig.cortexMode() == CortexMode.REPLACE;
    }

    /** Small and scattered groups grow together; a squad follows its captain and nobody else. */
    private static boolean isWorthJoining(FluctlightState s, Collective own, Collective theirs, long now) {
        if (own == null) {
            return theirs.kind != CollectiveKind.SQUAD || theirs.hasLeader();
        }
        if (own.isGathering(now)) {
            return false;
        }
        if (own.kind == CollectiveKind.SQUAD) {
            // The last one of a squad, once it has come to terms with that; also an officer with nobody left to lead
            return own.size() <= 1 && (!own.hasLeader() || s.allegiance.role == CollectiveRole.LEADER) && theirs.hasLeader()
                    && s.allegiance.stance == MoraleStance.HOLDING && s.allegiance.grief < 0.12f;
        }
        if (own.size() > SCATTERED || own.size() + theirs.size() > own.kind.maxMembers()) {
            return false;
        }
        return theirs.size() > own.size() || (theirs.size() == own.size()
                && (theirs.idMost < own.idMost || (theirs.idMost == own.idMost && theirs.idLeast < own.idLeast)));
    }

    private static boolean carriesBanner(Mob mob) {
        return mob instanceof PatrollingMonster p && p.isPatrolLeader();
    }

    private Collective join(Mob mob, FluctlightState s, Collective group, long now) {
        s.allegiance.join(group.idMost, group.idLeast, group.kind, mob.isBaby() ? Allegiance.BORN_INTO : Allegiance.NEWCOMER);
        return group;
    }

    /** Founds a group of a kind that does not form by itself, and leads it from now on. */
    Collective found(Mob mob, FluctlightState s, CollectiveKind kind, long now) {
        leave(mob, s);
        UUID id = new UUID(rng.nextLong(), rng.nextLong());
        Collective founded = new Collective(id.getMostSignificantBits(), id.getLeastSignificantBits(), kind);
        groups.put(id, founded);
        join(mob, s, founded, now);
        keep(mob, s, true, now);
        return founded;
    }

    /** Follows someone into the group they lead, if there is room. */
    boolean enlist(Mob mob, FluctlightState s, Mob leader, float regard, long now) {
        if (!RealmTreaties.serveTogether(mob, leader)) {
            return false;
        }
        Allegiance theirs = heart(leader).allegiance;
        Collective group = theirs.belongs() ? revive(theirs, now) : null;
        UUID own = mob.getUUID();
        if (group == null || group.isBroken() || group.isFull() && !group.contains(own.getMostSignificantBits(), own.getLeastSignificantBits())) {
            return false;
        }
        if (!s.allegiance.sharesGroupWith(theirs)) {
            leave(mob, s);
            join(mob, s, group, now);
        }
        UUID id = leader.getUUID();
        s.allegiance.follow(id.getMostSignificantBits(), id.getLeastSignificantBits());
        if (s.findSlot(id.getMostSignificantBits(), id.getLeastSignificantBits()) < 0
                || Math.abs(s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits())) < Math.abs(regard)) {
            s.forceSetLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), regard, regard);
        }
        keep(mob, s, false, now);
        return true;
    }

    /** A member of a founded group says that it is still there. */
    void keep(Mob mob, FluctlightState s, boolean leads, long now) {
        Collective group = revive(s.allegiance, now);
        UUID id = mob.getUUID();
        if (!group.report(id.getMostSignificantBits(), id.getLeastSignificantBits(), s, !mob.isBaby(), now)) {
            leave(mob, s);
            return;
        }
        if (leads && !group.isLeader(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
            group.setLeader(id.getMostSignificantBits(), id.getLeastSignificantBits());
        }
        s.allegiance.role = leads ? CollectiveRole.LEADER : CollectiveRole.FOLLOWER;
    }

    void leave(Mob mob, FluctlightState s) {
        Collective group = groupOf(s);
        if (group != null) {
            UUID id = mob.getUUID();
            group.remove(id.getMostSignificantBits(), id.getLeastSignificantBits());
        }
        s.allegiance.leave();
        life(mob).squad().forgetMates();
    }

    private static void assignRole(Mob mob, FluctlightState s, Collective group, long now) {
        UUID id = mob.getUUID();
        var duty = group.board.heldBy(id.getMostSignificantBits(), id.getLeastSignificantBits(), now);
        boolean leads = group.isLeader(id.getMostSignificantBits(), id.getLeastSignificantBits());
        if (!leads && duty != null) {
            s.allegiance.role = duty.role;
        } else if (group.kind == CollectiveKind.SQUAD) {
            s.allegiance.role = SquadRank.roleOf(leads, mob.getType().is(Ecology.SQUAD_VANGUARD));
        } else {
            s.allegiance.role = leads ? CollectiveRole.LEADER : CollectiveRole.FOLLOWER;
        }
    }

    /** Right after the core step, whose deficit the morale of a squad depends on. */
    public void afterStep(Mob mob, FluctlightState s, float dtSec, long now) {
        if (!s.allegiance.belongs() || s.allegiance.kind != CollectiveKind.SQUAD || Ecology.kindOf(mob) == null) {
            return;
        }
        SquadConduct squad = life(mob).squad();
        squad.describe(s, scene, now);
        Morale.Change change = Morale.step(s, scene, dtSec, rng);
        if (change != Morale.Change.NONE) {
            squad.onChange(this, level, s, change, now);
        }
    }

    /** Those of a kind who are after the same one, as far as there is room for one more. */
    Muster muster(Muster.Kind kind, LivingEntity quarry, Mob mob, long now) {
        musters.removeIf(m -> m.isOver(now));
        for (int i = 0; i < musters.size(); i++) {
            Muster m = musters.get(i);
            if (m.isFor(kind, quarry) && m.hasRoomFor(mob)) {
                return m;
            }
        }
        Muster founded = new Muster(kind, quarry, now);
        musters.add(founded);
        return founded;
    }

    // ---- What is seen ---------------------------------------------------------------------------------

    /** Someone may have seen something: it did if it really has the subject in view, as soon as there is a raycast left. */
    void glance(Mob looker, LivingEntity subject, long until, Runnable onSeen) {
        if (glances.size() < ServerTickBudgets.inBattle(MAX_WAITING)) {
            glances.add(new Glance(looker, subject, until, onSeen));
        }
    }

    /** Who is within this distance, the nearest first. */
    List<LivingEntity> around(LivingEntity who, double radius) {
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        if (grid != null) {
            grid.queryNearby(who, radius, near);
        }
        return near;
    }

    /** Members of the same group within this distance, the nearest first. */
    void forMates(Mob mob, double radius, int max, Consumer<Mob> action) {
        if (grid == null) {
            return;
        }
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        grid.queryNearby(mob, radius, near);
        Allegiance own = heart(mob).allegiance;
        for (int i = 0, n = 0; i < near.size() && n < max; i++) {
            if (near.get(i) instanceof Mob mate && own.sharesGroupWith(heart(mate).allegiance)) {
                action.accept(mate);
                n++;
            }
        }
    }

    /** A death happened. Those who belonged to the dead or held them dear and were looking know it now; nobody else. */
    public void onDeath(LivingEntity dead, LivingEntity killer, long now) {
        if (grid == null) {
            return;
        }
        UUID id = dead.getUUID();
        Allegiance theirs = dead instanceof Mob m ? heart(m).allegiance : null;
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        MonsterConduct own = dead instanceof Mob m ? life(m).conduct() : null;
        grid.queryNearby(dead, own != null ? Math.max(WITNESS_RADIUS, own.reach()) : WITNESS_RADIUS, near);
        for (int i = 0; i < near.size(); i++) {
            if (!(near.get(i) instanceof Mob witness) || witness == dead || witness == killer) {
                continue;
            }
            FluctlightState s = heart(witness);
            boolean comrade = theirs != null && s.allegiance.belongs() && s.allegiance.sharesGroupWith(theirs);
            boolean dear = s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits()) >= DEAR;
            boolean kin = own != null && life(witness).conduct() != null && life(witness).conduct().mourns((Mob) dead);
            if (comrade || dear || kin) {
                glance(witness, dead, now + DEATH_VISIBLE, () -> life(witness).sawDeath(this, dead, killer, level.getGameTime()));
            }
        }
        if (killer instanceof Mob hunter && Ecology.isPredatorOf(hunter, dead)) {
            feast(hunter, dead, now);
        }
    }

    /** One kill feeds everyone who came along, and that is the end of the hunt. */
    private void feast(Mob hunter, LivingEntity prey, long now) {
        FluctlightState s = heart(hunter);
        Appetite.eat(s);
        life(hunter).pack().feastAt(prey, now);
        Collective pack = groupOf(s);
        if (pack != null) {
            pack.hunt.killed(now);
            pack.board.close(CollectiveRole.VANGUARD);
            pack.board.close(CollectiveRole.FLANKER);
            s.allegiance.overcame(pack.idLeast ^ pack.hunt.number() ^ prey.getUUID().getLeastSignificantBits());
            grid.queryNearby(hunter, WITNESS_RADIUS, buffer);
            for (int i = 0; i < buffer.size(); i++) {
                if (buffer.get(i) instanceof Mob mate && mate != hunter && heart(mate).allegiance.sharesGroupWith(s.allegiance)) {
                    if (life(mate).pack().isAfter(prey)) {
                        eatAlong(mate, prey, pack);
                    } else {
                        glance(mate, prey, now + DEATH_VISIBLE, () -> eatAlong(mate, prey, pack));
                    }
                }
            }
        }
        SocialVoice.PACK_FEAST.utter(hunter);
    }

    private void eatAlong(Mob mate, LivingEntity prey, Collective pack) {
        FluctlightState s = heart(mate);
        Appetite.eat(s);
        s.allegiance.overcame(pack.idLeast ^ pack.hunt.number() ^ prey.getUUID().getLeastSignificantBits());
        life(mate).pack().feastAt(prey, level.getGameTime());
    }

    /** Someone was wounded. In a fight of its squad, it will think of the squad when it hurts. */
    public void onHurt(Mob victim, LivingEntity attacker, float share, long now) {
        FluctlightState s = heart(victim);
        if (s.allegiance.belongs() && s.allegiance.kind == CollectiveKind.SQUAD) {
            s.allegiance.woundedOnDuty(share);
        }
        if (Ecology.kindOf(victim) == CollectiveKind.SQUAD) {
            life(victim).squad().onHurt(attacker, now); // also one that has just left
        }
        if (attacker instanceof Mob foe && foe != victim && grid != null
                && (victim.getType().is(Ecology.HERD_STALWART) || Ecology.isTerritorial(victim))) {
            rouse(victim, foe, now);
        }
        if (attacker instanceof Mob foe && foe != victim && grid != null && Ecology.isOfVillage(victim) && isMinded()
                && VillageLife.isMenace(foe)) {
            alarmVillage(victim, foe, now);
        }
        if (attacker != victim && life(victim).conduct() != null) {
            life(victim).conduct().hurt(level, attacker, now);
        }
    }

    /** One of a village was hurt: it cries out, and the guardians who see it happen need no other word. */
    private void alarmVillage(Mob victim, Mob foe, long now) {
        VillageLife own = life(victim).village();
        own.cry(this, foe, now);
        own.sawHarm(victim, foe, now);
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        grid.queryNearby(victim, VillageDefense.EARSHOT, near);
        for (LivingEntity e : near) {
            if (e instanceof Mob guardian && guardian.getType().is(Ecology.VILLAGE_GUARDIANS)
                    && !life(guardian).village().isDealingWith(foe, now)) {
                glance(guardian, foe, now + DEATH_VISIBLE, () -> life(guardian).village().sawHarm(victim, foe, level.getGameTime()));
            }
        }
    }

    /** Those who would stand up for the victim do so if they really see who it was. */
    private void rouse(Mob victim, Mob foe, long now) {
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        grid.queryNearby(victim, KinDefense.RADIUS, near);
        for (LivingEntity e : near) {
            if (e instanceof Mob witness && witness.getType() == victim.getType() && Ecology.defendsKin(witness)) {
                glance(witness, foe, now + DEATH_VISIBLE, () -> {
                    if (life(witness).kin().sawHarm(victim, foe, level.getGameTime())) {
                        Cortex.of(witness).beware(foe, level.getGameTime());
                    }
                });
            }
        }
    }

    /** Grown animals of a kind around one of them, itself included. */
    int adultsAround(LivingEntity animal) {
        if (grid == null) {
            return 0;
        }
        List<LivingEntity> near = new ArrayList<>(SpatialMobGrid.MAX_CANDIDATES);
        grid.queryNearby(animal, WITNESS_RADIUS, near);
        int n = animal.isBaby() ? 0 : 1;
        for (LivingEntity e : near) {
            n += e.getType() == animal.getType() && !e.isBaby() ? 1 : 0;
        }
        return n;
    }

    // ---- What is heard --------------------------------------------------------------------------------

    /**
     * Calls out. Everyone of its kind (or its group) within earshot hears it a moment later, the nearest first; what
     * they make of it is up to them.
     *
     * @param known    what the caller itself knows
     * @param groupOnly whether strangers of the same kind take no notice
     */
    void call(Mob caller, Observation known, SocialVoice voice, double earshot, int receivers, boolean groupOnly, long now) {
        Allegiance own = heart(caller).allegiance;
        call(caller, known, voice, earshot, receivers, now, receiver ->
                own.belongs() && own.sharesGroupWith(heart(receiver).allegiance)
                        || !groupOnly && receiver.getType() == caller.getType());
    }

    /** A cry that everyone of the village within earshot understands, people and golems. */
    void callVillage(Mob caller, Observation known, double earshot, long now) {
        call(caller, known, known.kind == Observation.Kind.ALL_CLEAR ? SocialVoice.RELIEF : SocialVoice.VILLAGE_ALARM,
                earshot, VILLAGERS_LISTENING, now, Ecology::isOfVillage);
    }

    /** A call that only those understand who are told so, whether or not they belong together. */
    void callAmong(Mob caller, Observation known, SocialVoice voice, double earshot, int receivers, long now,
                   Predicate<Mob> understands) {
        call(caller, known, voice, earshot, receivers, now, understands);
    }

    private void call(Mob caller, Observation known, SocialVoice voice, double earshot, int receivers, long now,
                      Predicate<Mob> understands) {
        voice.utter(caller);
        if (grid == null || !known.mayBePassedOn(now) || calls.size() >= ServerTickBudgets.inBattle(MAX_WAITING)) {
            return;
        }
        Observation sound = known.calledFrom(caller.getX(), caller.getY(), caller.getZ());
        grid.queryNearby(caller, earshot, buffer);
        int n = 0;
        for (int i = 0; i < buffer.size() && n < receivers; i++) {
            if (!(buffer.get(i) instanceof Mob receiver) || receiver == caller) {
                continue;
            }
            if (understands.test(receiver)) {
                calls.add(new Call(caller, receiver, sound, now + HOP + n));
                n++;
            }
        }
    }

    // ---- Every tick -----------------------------------------------------------------------------------

    public void useGrid(SpatialMobGrid grid) {
        this.grid = grid;
    }

    public void tick(long now) {
        int looked = 0;
        int most = ServerTickBudgets.inBattle(GLANCES_PER_TICK);
        for (int i = 0; i < glances.size() && looked < most; ) {
            Glance g = glances.get(i);
            if (now > g.until || !g.looker.isAlive() || g.looker.level() != level) {
                glances.remove(i);
                continue;
            }
            Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(g.looker, g.subject, true);
            if (sight == Sight.UNKNOWN) {
                break; // no raycast left in this tick
            }
            looked++;
            glances.remove(i);
            if (sight == Sight.VISIBLE) {
                g.onSeen.run();
            }
        }
        int delivered = 0;
        most = ServerTickBudgets.inBattle(DELIVERIES_PER_TICK);
        for (int i = 0; i < calls.size() && delivered < most; ) {
            Call c = calls.get(i);
            if (now < c.dueAt) {
                i++;
                continue;
            }
            calls.remove(i); // whoever passes it on at once adds to the end
            delivered++;
            if (c.receiver.isAlive() && c.receiver.level() == level) {
                life(c.receiver).hear(c.what, c.caller, now);
            }
        }
        feel(now);
    }

    private void feel(long now) {
        if (cursor >= order.size()) {
            groups.values().removeIf(g -> g.size() == 0);
            order.clear();
            order.addAll(groups.values());
            cursor = 0;
        }
        int minds = ServerTickBudgets.inBattle(MINDS_PER_TICK);
        for (int n = 0; n < minds && cursor < order.size(); n++) {
            order.get(cursor++).feel(now, rng);
        }
    }

    static void remember(ServerLevel level, FluctlightState s, FactType type, String subject) {
        s.recordEpisode(type, day(level), subject, true);
    }

    static float share(LivingEntity e) {
        return FluctlightMath.clamp01(e.getHealth() / Math.max(1.0f, e.getMaxHealth()));
    }
}
