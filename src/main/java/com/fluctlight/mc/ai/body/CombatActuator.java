package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.Backline;
import com.fluctlight.mc.core.mind.DyadPolicy;
import com.fluctlight.mc.core.mind.FireLane;
import com.fluctlight.mc.core.mind.FlankMemory;
import com.fluctlight.mc.core.mind.MindActionResult;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.Sight;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.mind.Waypoint;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.HerdTactics;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.mixin.AbstractSkeletonInvoker;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.society.Ecology;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Fights with what the species really has: bow, crossbow, potions, snowballs, or its own teeth. Owned by the
 * {@link BodyController} and called every tick while an intent to fight lasts.
 *
 * Never shoots through a friend: lowers the weapon, steps aside, then shoots. Remembers for a while which way
 * around an opponent did not work ({@link FlankMemory}). Whom to fight is not decided here.
 */
public final class CombatActuator {
    /** What a hit stands for in the life of this animal. */
    public enum Purpose { GUARD, BETRAY, NONE }

    /** A new species with a weapon of its own needs an entry in {@link #of} and a case in {@link #operate}. */
    private enum Kit {
        MELEE(0.0),
        BOW(15.0),
        CROSSBOW(8.0),
        POTION(10.0),
        THROWN(10.0),
        /** Vanilla casts by itself as long as there is a target; all that is left to do is to stand in the right place. */
        SPELL(Backline.FAR);

        final double range;

        Kit(double range) {
            this.range = range;
        }

        static Kit of(Mob mob, BodyController body) {
            if (mob instanceof SpellcasterIllager && !(mob instanceof RangedAttackMob)) {
                return SPELL;
            }
            if (!(mob instanceof RangedAttackMob) || mob instanceof WitherBoss || body.usesAttackMemory()) {
                return MELEE; // Brain attackers and the wither have a complete fight of their own
            }
            if (mob instanceof CrossbowAttackMob && mob.isHolding(i -> i.getItem() instanceof CrossbowItem)) {
                return CROSSBOW;
            }
            if (mob.isHolding(i -> i.getItem() instanceof BowItem)) {
                return BOW;
            }
            if (mob instanceof Witch) {
                return POTION;
            }
            return mob instanceof SnowGolem || mob instanceof Llama
                    || (mob instanceof Drowned && mob.getMainHandItem().is(Items.TRIDENT)) ? THROWN : MELEE;
        }
    }

    private enum Step { NONE, CLEAR_LANE, BACK_OFF, CIRCLE, POST }

    private static final int FULL_DRAW = 20;
    private static final int DEFAULT_INTERVAL = 40;
    /** A trident is raised for this long before it flies. */
    private static final long TRIDENT_RAISED = 12L;
    private static final double TOO_CLOSE = 4.0;
    /** Four hearts of snow keep a little more room, and do not wait before the next step back. */
    private static final double TOO_CLOSE_FOR_SNOW = 6.0;
    private static final double SPLASH_RADIUS = 4.0;
    private static final long SIGHT_INTERVAL = 5L;
    private static final long LANE_INTERVAL = 3L;
    private static final long STEP_TIMEOUT = 40L;
    private static final long FLANK_TIMEOUT = 80L;
    private static final long FLANK_PAUSE = 60L;
    private static final long HOLD_PATIENCE = 100L;
    private static final double COMRADE_RADIUS = 6.0;
    private static final int MAX_COMRADES = 4;

    private final Mob mob;
    private final BodyController body;
    private final FlankMemory memory = new FlankMemory();
    private final Waypoint waypoint = new Waypoint();
    private final double[] comrades = new double[MAX_COMRADES];

    private UUID foeId;
    private Purpose purpose = Purpose.NONE;
    private long engagedAt;
    private long attackedAt = Long.MIN_VALUE / 2;

    private boolean sees;
    private long sightAt;

    private long cooldownUntil;
    private long aimUntil;
    /** The weapon in use was drawn by this controller; the fighting stance was taken by it. */
    private boolean raised;
    private boolean inStance;
    private boolean laneBlocked;
    private long laneAt;
    private long heldSince = -1L;

    private Step step = Step.NONE;
    private double stepX;
    private double stepY;
    private double stepZ;
    private int stepSide;
    private double stepBearing;
    private long stepUntil;
    private long stepRetryAt;
    private long nextCircleAt;
    private long nextBackOffAt;
    private boolean inUnison;
    private int shots;
    private int hits;

    private boolean flanking;
    private int flankSide;
    private double flankWanted;
    private double flankBearing;
    private long flankUntil;
    private long flankReadyAt;
    private long scoutAt;

    private UUID watchedId;
    private long watchedAt;
    private long watchedSince = -1L;

    private UUID truceWith;
    private long truceUntil;
    private long distractedUntil = Long.MIN_VALUE / 2;

    CombatActuator(Mob mob, BodyController body) {
        this.mob = mob;
        this.body = body;
    }

    /**
     * Fights someone for one tick.
     *
     * @param at where the attacker believes them to be
     * @return BLOCKED only if there is no way to them; waiting, aiming and stepping aside are RUNNING
     */
    public MindActionResult attack(LivingEntity foe, Vec3 at, double speed, PathLane lane, Purpose purpose, long now) {
        MindActionResult other = face(foe, at, purpose, now);
        if (other != null) {
            return other;
        }
        ServerLevel level = (ServerLevel) mob.level();
        LegionConduct soldier = LegionConduct.of(mob);
        if (soldier != null) {
            return soldier.lead(level, foe, at, speed, purpose, now); // has a drill of its own
        }
        Kit kit = Kit.of(mob, body);
        if (isDistracted(now)) {
            if (kit == Kit.MELEE) {
                body.closeIn(foe, at, speed, lane, now);
            } else {
                lower();
            }
            return MindActionResult.RUNNING; // neither blow nor shot, and the opponent stays the same
        }
        if (kit == Kit.SPELL) {
            return keepBack(level, foe, at, speed, lane, now);
        }
        // A splash that would always hit a friend too: after a while bare hands are the better idea. Not in a squad:
        // there the friend beside the enemy is the one whose part that is
        boolean givesUp = kit == Kit.POTION && heldSince >= 0L && now - heldSince >= HOLD_PATIENCE && !isInSquad();
        return kit == Kit.MELEE || givesUp ? brawl(level, foe, at, speed, lane, now)
                : shoot(level, kit, foe, at, speed, lane, now);
    }

    /** Turns to someone it is going to fight. Returns what else there is to say if there will be no fight now. */
    private MindActionResult face(LivingEntity foe, Vec3 at, Purpose purpose, long now) {
        if (!foe.isAlive() || !(mob.level() instanceof ServerLevel)) {
            standDown();
            return MindActionResult.TARGET_LOST;
        }
        if (foe.getUUID().equals(truceWith) && now < truceUntil) {
            standDown();
            body.halt();
            return MindActionResult.RUNNING;
        }
        if (!foe.getUUID().equals(foeId)) {
            standDown();
            foeId = foe.getUUID();
            engagedAt = now;
            sightAt = 0L;
        }
        this.purpose = purpose;
        attackedAt = now;
        body.lookAt(at.x, at.y + foe.getEyeHeight(), at.z, 30.0f, 30.0f);
        return null;
    }

    /**
     * Fights hand to hand for one tick, by a way that someone else has thought of: those who come together have shared
     * out the sides among them already.
     *
     * @param way where to go next, or null for straight at them
     * @return BLOCKED if there is no such way, SUCCEEDED once it is as near to its end as walking gets it
     */
    public MindActionResult press(LivingEntity foe, Vec3 at, HerdTactics.Spot way, double speed, PathLane lane, Purpose purpose, long now) {
        MindActionResult other = face(foe, at, purpose, now);
        if (other != null) {
            return other;
        }
        step = Step.NONE;
        flanking = false;
        takeStance();
        if (body.strike(foe, now)) { // also breaks off a blow while it is distracted
            credit();
        }
        if (way == null || isDistracted(now)) {
            return body.closeIn(foe, at, speed, lane, now);
        }
        MindActionResult walk = body.walkTo(way.x, at.y, way.z, speed, 0.7, lane, now);
        return walk == MindActionResult.BUDGET_WAIT ? MindActionResult.RUNNING : walk;
    }

    /**
     * Goes on striking for one tick and moves sideways around the other meanwhile, face to face: the last steps of
     * those who make room for each other.
     */
    public void pressAround(LivingEntity foe, Vec3 at, HerdTactics.Spot place, double speed, PathLane lane, Purpose purpose, long now) {
        if (face(foe, at, purpose, now) != null) {
            return;
        }
        step = Step.NONE;
        flanking = false;
        takeStance();
        if (body.strike(foe, now)) {
            credit();
        }
        if (isDistracted(now) || !ServerTickBudgets.tryConsumeFloorChecks(2)
                || body.sidle(place.x, place.z, foe, speed, now) == MindActionResult.BLOCKED) {
            body.closeIn(foe, at, speed, lane, now);
        }
    }

    /** Stands there for one tick and shows what it is about to do. */
    public void threaten(LivingEntity foe, Vec3 at, long now) {
        if (face(foe, at, Purpose.NONE, now) == null) {
            takeStance();
            body.halt();
        }
    }

    private void takeStance() {
        if (!inStance) {
            inStance = true;
            mob.setAggressive(true); // nobody sees it coming otherwise
        }
    }

    /**
     * Goes to a place nearby, sideways or backwards if need be, and goes on shooting meanwhile. A friend in the line of
     * fire and an enemy at arm's length come first.
     *
     * @return false if it does not go there
     */
    public boolean stepTo(ServerLevel level, double x, double z, LivingEntity foe, long now) {
        if (foeId == null || step == Step.CLEAR_LANE || step == Step.BACK_OFF) {
            return false;
        }
        waypoint.x = x;
        waypoint.z = z;
        if (!beginStep(level, Step.POST, 0, foe, now)) {
            return false;
        }
        nextCircleAt = now + 50L;
        return true;
    }

    /** How many arrows it has let fly in its life, for whoever wants to know whether that was another one. */
    public int shotsFired() {
        return shots;
    }

    /** How many of its shots have hurt the one they were meant for. */
    public int hitsLanded() {
        return hits;
    }

    /** Whether the pause after the last shot is still on. */
    public boolean isReloading(long now) {
        return now < cooldownUntil;
    }

    /** Neither strikes nor shoots until then. */
    void distract(long until) {
        distractedUntil = Math.max(distractedUntil, until);
    }

    public boolean isDistracted(long now) {
        return now < distractedUntil;
    }

    private boolean isInSquad() {
        var allegiance = Cortex.of(mob).state().allegiance;
        return allegiance.belongs() && allegiance.kind == CollectiveKind.SQUAD;
    }

    /** Vanilla has the body for a moment and gives it back: the opponent stays the same. */
    void rest() {
        lower();
        step = Step.NONE;
    }

    /** Lowers the weapon and forgets the current opponent, but not what was learned. */
    public void standDown() {
        lower();
        step = Step.NONE;
        flanking = false;
        heldSince = -1L;
        aimUntil = 0L;
        inUnison = false;
        foeId = null;
    }

    /** Called after everything else in a tick: an intent that no longer fights does not keep aiming. */
    public void settle(long now) {
        if (foeId != null && attackedAt != now) {
            standDown();
        }
    }

    /** Whether the one who carries this shooter moves with it as one. */
    void moveInUnison(boolean on) {
        inUnison = on;
    }

    /** Whether it fights anyone right now. */
    boolean isEngaged(long now) {
        return foeId != null && now - attackedAt <= 20L;
    }

    public boolean isFighting(LivingEntity foe, long now) {
        return foe.getUUID().equals(foeId) && now - attackedAt <= 20L;
    }

    /** Whether the weapon is being drawn or loaded. */
    public boolean isAiming() {
        return raised && mob.isUsingItem();
    }

    public boolean isMakingRoom() {
        return step == Step.CLEAR_LANE;
    }

    /** Whether a friend stands in the way of the next shot. */
    public boolean isHoldingFire() {
        return laneBlocked;
    }

    public void truce(LivingEntity with, long until) {
        truceWith = with.getUUID();
        truceUntil = until;
        standDown();
    }

    /**
     * Whether a grudge is content with watching for now. The clock starts once the victim is near, and it is not
     * reset by short interruptions, so nobody is stared at forever.
     */
    public boolean stillWatches(LivingEntity victim, FluctlightState s, long now) {
        UUID id = victim.getUUID();
        int patience = TacticalMind.stalkPatienceTicks(s.boldness,
                s.getLambda(id.getMostSignificantBits(), id.getLeastSignificantBits()));
        if (patience <= 0) {
            return false;
        }
        if (!id.equals(watchedId) || now - watchedAt > 200L) {
            watchedId = id;
            watchedSince = -1L;
        }
        watchedAt = now;
        if (watchedSince < 0L && mob.distanceToSqr(victim) <= 64.0) {
            watchedSince = now;
        }
        return watchedSince < 0L || now - watchedSince < patience;
    }

    // ---- What came of it ------------------------------------------------------------------------------

    /** An arrow, a potion... of this animal really hurt someone. */
    public void onProjectileHit(LivingEntity victim, long now) {
        if (victim.getUUID().equals(foeId) && now - attackedAt <= 100L) {
            hits++;
            credit();
        }
    }

    /** A raised shield stopped the attack: next time from the other side. */
    public void onShieldBlock(LivingEntity blocker, long now) {
        UUID id = blocker.getUUID();
        if (!id.equals(foeId)) {
            return;
        }
        int side = flankSide != 0 ? flankSide : undecided();
        memory.failed(FlankMemory.Cause.GUARD, side, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                blocker.getX(), blocker.getZ(), bearingFrom(blocker), now);
        flanking = false;
        flankReadyAt = now;
        scoutAt = now;
        nextCircleAt = now;
    }

    private void credit() {
        FluctlightState s = Cortex.of(mob).state();
        switch (purpose) {
            case GUARD -> s.helpedCount++;
            case BETRAY -> s.harmedCount++;
            case NONE -> {
            }
        }
    }

    // ---- From afar ------------------------------------------------------------------------------------

    private MindActionResult shoot(ServerLevel level, Kit kit, LivingEntity foe, Vec3 at, double speed, PathLane lane, long now) {
        look(foe, now, false);
        double distance = mob.distanceTo(foe);
        if (!sees || distance > kit.range) {
            step = Step.NONE;
            laneBlocked = false;
            if (kit != Kit.CROSSBOW) {
                lower();
            }
            MindActionResult way = body.walkTo(at.x, at.y, at.z, speed, sees ? kit.range * 0.8 : 1.0, lane, now);
            return way == MindActionResult.BLOCKED ? way : MindActionResult.RUNNING;
        }
        body.halt();
        continueStep(foe, now);
        if (step == Step.CLEAR_LANE) {
            return MindActionResult.RUNNING;
        }
        if (now >= laneAt && holdsForFriend(level, kit, foe, now)) {
            return MindActionResult.RUNNING;
        }
        boolean fragile = mob instanceof SnowGolem;
        if (step == Step.NONE && distance < (fragile ? TOO_CLOSE_FOR_SNOW : TOO_CLOSE) && now >= nextBackOffAt) {
            nextBackOffAt = now + (fragile ? 5L : 30L);
            TacticalMind.behind(mob.getX(), mob.getZ(), foe.getX(), foe.getZ(), 3.0, waypoint);
            beginStep(level, Step.BACK_OFF, 0, foe, now);
        } else if (step == Step.NONE && kit == Kit.BOW && now < cooldownUntil && now >= nextCircleAt) {
            circle(level, foe, now);
        }
        operate(level, kit, foe, distance, now);
        return MindActionResult.RUNNING;
    }

    /** Neither within reach of the enemy nor out of range of its own spells, and otherwise still: spells need calm. */
    private MindActionResult keepBack(ServerLevel level, LivingEntity foe, Vec3 at, double speed, PathLane lane, long now) {
        look(foe, now, false);
        switch (Backline.decide(mob.distanceTo(foe), sees)) {
            case CLOSE_UP -> {
                step = Step.NONE;
                MindActionResult way = body.walkTo(at.x, at.y, at.z, speed, sees ? Backline.POST : 1.0, lane, now);
                return way == MindActionResult.BLOCKED ? way : MindActionResult.RUNNING;
            }
            case STEP_BACK -> {
                body.halt();
                if (step == Step.NONE && now >= nextBackOffAt) {
                    nextBackOffAt = now + 5L;
                    backOff(level, foe, Backline.STEP, now);
                }
            }
            case HOLD -> body.halt();
        }
        continueStep(foe, now);
        return MindActionResult.RUNNING;
    }

    /** Straight back, or past the side of the foe if there is a wall behind. */
    private void backOff(ServerLevel level, LivingEntity foe, double length, long now) {
        TacticalMind.behind(mob.getX(), mob.getZ(), foe.getX(), foe.getZ(), length, waypoint);
        if (beginStep(level, Step.BACK_OFF, 0, foe, now)) {
            return;
        }
        int side = choose(undecided(), foe, now);
        for (int tries = 0; tries < 2; tries++) {
            TacticalMind.sidestep(mob.getX(), mob.getZ(), foe.getX(), foe.getZ(), side, length, waypoint);
            if (beginStep(level, Step.BACK_OFF, side, foe, now)) {
                return;
            }
            side = -side;
        }
    }

    private void operate(ServerLevel level, Kit kit, LivingEntity foe, double distance, long now) {
        if (!mob.canAttack(foe) || foe.isPassengerOfSameVehicle(mob)) {
            lower();
            return;
        }
        switch (kit) {
            case BOW -> {
                if (!mob.isUsingItem()) {
                    if (now >= cooldownUntil) {
                        mob.startUsingItem(ProjectileUtil.getWeaponHoldingHand(mob, i -> i instanceof BowItem));
                        raise();
                    }
                } else if (mob.getTicksUsingItem() >= FULL_DRAW && isClearNow(level, kit, foe, now)) {
                    float power = BowItem.getPowerForTime(mob.getTicksUsingItem());
                    mob.stopUsingItem();
                    raised = false;
                    ((RangedAttackMob) mob).performRangedAttack(foe, power);
                    shots++;
                    cooldownUntil = now + bowInterval(level);
                }
            }
            case CROSSBOW -> operateCrossbow(level, foe, now);
            case POTION -> {
                if (mob instanceof Witch witch && now >= cooldownUntil && !witch.isDrinkingPotion() && isClearNow(level, kit, foe, now)) {
                    throwPotion(level, witch, foe);
                    cooldownUntil = now + 60L;
                }
            }
            case THROWN -> {
                if (mob instanceof Drowned && !isTridentRaised(now)) {
                    return;
                }
                if (now >= cooldownUntil && isClearNow(level, kit, foe, now)) {
                    ((RangedAttackMob) mob).performRangedAttack(foe, (float) Math.max(0.1, Math.min(1.0, distance / kit.range)));
                    shots++;
                    cooldownUntil = now + (mob instanceof SnowGolem ? 20L : DEFAULT_INTERVAL);
                    if (mob instanceof Drowned) {
                        lower(); // the arm goes down with the throw
                    }
                }
            }
            case MELEE, SPELL -> {
            }
        }
    }

    /** Raises it in time for the next throw, so that it is ready no later than it would be without that. */
    private boolean isTridentRaised(long now) {
        if (!raised) {
            if (now >= cooldownUntil - TRIDENT_RAISED) {
                aimUntil = now + TRIDENT_RAISED;
                mob.startUsingItem(InteractionHand.MAIN_HAND);
                raise();
            }
            return false;
        }
        return now >= aimUntil;
    }

    private void operateCrossbow(ServerLevel level, LivingEntity foe, long now) {
        CrossbowAttackMob shooter = (CrossbowAttackMob) mob;
        var hand = ProjectileUtil.getWeaponHoldingHand(mob, i -> i instanceof CrossbowItem);
        if (CrossbowItem.isCharged(mob.getItemInHand(hand))) {
            if (aimUntil == 0L) {
                aimUntil = now + 20L + mob.getRandom().nextInt(20);
            } else if (now >= aimUntil && shooter.getTarget() == foe && isClearNow(level, Kit.CROSSBOW, foe, now)) {
                // The bolt flies at getTarget(), whoever is passed here
                ((RangedAttackMob) mob).performRangedAttack(foe, 1.0f);
                aimUntil = 0L;
            }
        } else if (!mob.isUsingItem()) {
            aimUntil = 0L;
            mob.startUsingItem(hand);
            shooter.setChargingCrossbow(true);
            raise();
        } else if (mob.getTicksUsingItem() >= CrossbowItem.getChargeDuration(mob.getUseItem(), mob)) {
            mob.releaseUsingItem();
            shooter.setChargingCrossbow(false);
            raised = false;
        }
    }

    /**
     * The witch's own attack takes every raider for a friend to heal and does not know that harming potions
     * are good for the undead. Against those two she throws what really hurts.
     */
    private void throwPotion(ServerLevel level, Witch witch, LivingEntity foe) {
        Holder<Potion> potion;
        if (foe.isInvertedHealAndHarm()) {
            potion = Potions.HEALING;
        } else if (foe instanceof Raider) {
            potion = Potions.HARMING;
        } else {
            witch.performRangedAttack(foe, 1.0f);
            return;
        }
        Vec3 v = foe.getDeltaMovement();
        double dx = foe.getX() + v.x - witch.getX();
        double dy = foe.getEyeY() - 1.1 - witch.getY();
        double dz = foe.getZ() + v.z - witch.getZ();
        ThrownPotion thrown = new ThrownPotion(level, witch);
        thrown.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, potion));
        thrown.setXRot(thrown.getXRot() + 20.0f);
        thrown.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 0.75f, 8.0f);
        witch.playSound(SoundEvents.WITCH_THROW, 1.0f, 0.8f + witch.getRandom().nextFloat() * 0.4f);
        level.addFreshEntity(thrown);
    }

    private long bowInterval(ServerLevel level) {
        if (mob instanceof AbstractSkeleton) {
            AbstractSkeletonInvoker own = (AbstractSkeletonInvoker) mob;
            return level.getDifficulty() == Difficulty.HARD ? own.fluctlight$hardAttackInterval() : own.fluctlight$attackInterval();
        }
        return DEFAULT_INTERVAL;
    }

    private void raise() {
        raised = true;
        inStance = true;
        mob.setAggressive(true);
    }

    /** Lowers a weapon that this controller raised. Never touches what vanilla or the witch is using. */
    private void lower() {
        laneBlocked = false;
        if (inStance) {
            inStance = false; // also between two shots, when nothing is drawn
            mob.setAggressive(false);
        }
        if (!raised) {
            return;
        }
        raised = false;
        if (mob.isUsingItem()) {
            mob.stopUsingItem();
        }
        if (mob instanceof CrossbowAttackMob shooter) {
            shooter.setChargingCrossbow(false);
        }
    }

    /** The last look before the shot: eyes and lane are asked anew, never taken from memory. */
    private boolean isClearNow(ServerLevel level, Kit kit, LivingEntity foe, long now) {
        return look(foe, now, true) == Sight.VISIBLE && !holdsForFriend(level, kit, foe, now);
    }

    private Sight look(LivingEntity foe, long now, boolean fresh) {
        if (!fresh && now < sightAt) {
            return Sight.UNKNOWN;
        }
        Sight sight = ServerTickBudgets.hasLineOfSightBudgeted(mob, foe, true);
        if (sight != Sight.UNKNOWN) {
            sees = sight == Sight.VISIBLE;
            sightAt = now + SIGHT_INTERVAL;
        }
        return sight;
    }

    // ---- Friends in the way ---------------------------------------------------------------------------

    /** Lowers the weapon and starts to step aside if the shot would hit a friend. */
    private boolean holdsForFriend(ServerLevel level, Kit kit, LivingEntity foe, long now) {
        laneAt = now + LANE_INTERVAL;
        LivingEntity friend = friendAtRisk(level, kit, foe);
        if (friend == null) {
            laneBlocked = false;
            heldSince = -1L;
            return false;
        }
        if (kit != Kit.CROSSBOW) {
            lower(); // a crossbow can stay loaded while the shooter walks
        }
        laneBlocked = true;
        if (heldSince < 0L) {
            heldSince = now;
        }
        if (now >= stepRetryAt) {
            stepRetryAt = now + 10L;
            sidestepAround(level, kit, friend, foe, now);
        }
        return true;
    }

    private LivingEntity friendAtRisk(ServerLevel level, Kit kit, LivingEntity foe) {
        Vec3 from = mob.getEyePosition();
        Vec3 to = new Vec3(foe.getX(), foe.getY(0.5), foe.getZ());
        AABB box = new AABB(from, to).inflate(2.0);
        if (kit == Kit.POTION) {
            box = box.minmax(foe.getBoundingBox().inflate(SPLASH_RADIUS, 2.0, SPLASH_RADIUS));
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            if (e == mob || e == foe || e.getRootVehicle() == mob.getRootVehicle() || !isSpared(e)) {
                continue;
            }
            boolean splashed = kit == Kit.POTION && e.distanceToSqr(foe) < SPLASH_RADIUS * SPLASH_RADIUS;
            if (splashed || FireLane.isBlockedBy(from.x, from.y, from.z, to.x, to.y, to.z,
                    e.getX(), e.getY(), e.getY() + e.getBbHeight(), e.getZ(), laneWidth(level, kit, e))) {
                return e;
            }
        }
        return null;
    }

    private double laneWidth(ServerLevel level, Kit kit, LivingEntity friend) {
        return FireLane.halfWidth(mob.distanceTo(friend), inaccuracy(level, kit), friend.getBbWidth(), mob instanceof SnowGolem);
    }

    /** How far from the line vanilla lets each of them go (1.21.1). Weapons of mobs are the worse the easier the world is. */
    private double inaccuracy(ServerLevel level, Kit kit) {
        return switch (kit) {
            case BOW, CROSSBOW -> 14.0 - 4.0 * level.getDifficulty().getId();
            case POTION -> 8.0;
            case THROWN -> mob instanceof SnowGolem ? 12.0 : mob instanceof Llama ? 10.0 : 14.0 - 4.0 * level.getDifficulty().getId();
            case MELEE, SPELL -> 0.0;
        };
    }

    /** Whether no shot of its own may endanger this one. */
    public boolean spares(LivingEntity e) {
        return isSpared(e);
    }

    /** Friends, the one to protect, the village of a golem, and those whom the animal below the shooter holds dear. */
    private boolean isSpared(LivingEntity e) {
        FluctlightState s = Cortex.of(mob).state();
        long most = e.getUUID().getMostSignificantBits();
        long least = e.getUUID().getLeastSignificantBits();
        return s.getLambda(most, least) > TacticalMind.SPARED_LAMBDA
                || (e instanceof Mob mate && s.allegiance.sharesGroupWith(Cortex.of(mate).state().allegiance))
                || Ecology.isWardOf(mob, e)
                || Ecology.fightsBeside(mob, e)
                || mob instanceof RetainerEntity && RealmTreaties.isSpared(mob, e)
                || (s.command() == IntentCommand.PROTECT_ALLY && s.targetUuidMost == most && s.targetUuidLeast == least)
                || (mob.getControlledVehicle() instanceof Mob mount
                        && Cortex.of(mount).state().getLambda(most, least) >= DyadPolicy.GUARDED);
    }

    private void sidestepAround(ServerLevel level, Kit kit, LivingEntity friend, LivingEntity foe, long now) {
        double x = mob.getX();
        double z = mob.getZ();
        int side = choose(FireLane.clearSide(x, z, foe.getX(), foe.getZ(), friend.getX(), friend.getZ(), undecided()), foe, now);
        for (int tries = 0; tries < 2; tries++) {
            double length = FireLane.stepLength(x, z, foe.getX(), foe.getZ(), friend.getX(), friend.getZ(), side,
                    laneWidth(level, kit, friend));
            TacticalMind.sidestep(x, z, foe.getX(), foe.getZ(), side, length, waypoint);
            if (beginStep(level, Step.CLEAR_LANE, side, foe, now)) {
                return;
            }
            side = -side;
        }
    }

    // ---- Small steps ----------------------------------------------------------------------------------

    /** A moving target is harder to hit; a pair that trusts each other uses the whole width. */
    private void circle(ServerLevel level, LivingEntity foe, long now) {
        nextCircleAt = now + 50L;
        int side = choose(stepSide != 0 ? stepSide : undecided(), foe, now);
        TacticalMind.sidestep(mob.getX(), mob.getZ(), foe.getX(), foe.getZ(), side, inUnison ? 3.0 : 1.5, waypoint);
        beginStep(level, Step.CIRCLE, side, foe, now);
    }

    /** Toward {@link #waypoint}, if the ground there is safe. */
    private boolean beginStep(ServerLevel level, Step kind, int side, LivingEntity foe, long now) {
        double y = SafeGround.stepTo(level, body.legs(), waypoint.x, waypoint.z);
        if (Double.isNaN(y)) {
            if (side != 0) {
                failed(side, foe, bearingFrom(foe), now);
            }
            return false;
        }
        step = kind;
        stepX = waypoint.x;
        stepY = y;
        stepZ = waypoint.z;
        stepSide = side;
        stepBearing = bearingFrom(foe);
        stepUntil = now + STEP_TIMEOUT;
        return true;
    }

    private void continueStep(LivingEntity foe, long now) {
        if (step == Step.NONE) {
            return;
        }
        double dx = stepX - mob.getX();
        double dz = stepZ - mob.getZ();
        double left = dx * dx + dz * dz;
        if (left < 0.16 || now >= stepUntil) {
            if (left > 1.0 && stepSide != 0) {
                failed(stepSide, foe, stepBearing, now);
            }
            step = Step.NONE;
            return;
        }
        if (mob.isPassenger()) {
            mob.getMoveControl().setWantedPosition(stepX, stepY, stepZ, 1.0); // no mount walks sideways
        } else if (body.sidle(stepX, stepZ, foe, 1.0, now) == MindActionResult.BLOCKED) {
            if (stepSide != 0) {
                failed(stepSide, foe, stepBearing, now);
            }
            step = Step.NONE;
        }
    }

    // ---- At close quarters ----------------------------------------------------------------------------

    private MindActionResult brawl(ServerLevel level, LivingEntity foe, Vec3 at, double speed, PathLane lane, long now) {
        step = Step.NONE;
        if (mob instanceof AbstractIllager && !inStance) {
            inStance = true;
            mob.setAggressive(true); // nobody sees the axe coming otherwise
        }
        if (body.strike(foe, now)) {
            credit();
        }
        if (!flanking && now >= scoutAt) {
            scoutAt = now + 10L;
            planFlank(level, foe, now);
        }
        if (flanking && continueFlank(foe, speed, lane, now)) {
            return MindActionResult.RUNNING;
        }
        MindActionResult way = body.closeIn(foe, at, speed, lane, now);
        if (way != MindActionResult.BLOCKED) {
            return MindActionResult.RUNNING;
        }
        // No way straight ahead: try around one side, and the other one next time
        double own = bearingFrom(foe);
        failed(0, foe, own, now);
        if (now < flankReadyAt) {
            return MindActionResult.BLOCKED;
        }
        int side = choose(undecided(), foe, now);
        beginFlank(side, TacticalMind.wrap(own + side * Math.PI / 2.0), own, now);
        return MindActionResult.RUNNING;
    }

    /** Joins a fight from the side where nobody stands yet, and gets behind a shield. */
    private void planFlank(ServerLevel level, LivingEntity foe, long now) {
        if (now < flankReadyAt || mob.distanceToSqr(foe) > 14.0 * 14.0) {
            return;
        }
        double own = bearingFrom(foe);
        UUID id = foe.getUUID();
        double wanted;
        if (memory.isGuarded(id.getMostSignificantBits(), id.getLeastSignificantBits(), now)) {
            Vec3 facing = foe.getLookAngle();
            wanted = Math.atan2(-facing.z, -facing.x);
        } else {
            wanted = TacticalMind.pincerAngle(own, comrades, countComrades(level, foe, now));
        }
        if (!TacticalMind.onStation(own, wanted)) {
            beginFlank(choose(TacticalMind.shorterSide(own, wanted, undecided()), foe, now), wanted, own, now);
        }
    }

    private void beginFlank(int side, double wanted, double own, long now) {
        flanking = true;
        flankSide = side;
        flankWanted = wanted;
        flankBearing = own;
        flankUntil = now + FLANK_TIMEOUT;
        flankReadyAt = flankUntil + FLANK_PAUSE;
    }

    /** @return false once the way around is over, for whatever reason: then straight ahead */
    private boolean continueFlank(LivingEntity foe, double speed, PathLane lane, long now) {
        double own = bearingFrom(foe);
        if (now >= flankUntil || TacticalMind.onStation(own, flankWanted)) {
            flanking = false;
            return false;
        }
        TacticalMind.around(foe.getX(), foe.getZ(), own, flankWanted, flankSide, 2.5 + foe.getBbWidth() * 0.5, waypoint);
        if (body.walkTo(waypoint.x, foe.getY(), waypoint.z, speed, 0.8, lane, now) == MindActionResult.BLOCKED) {
            failed(flankSide, foe, flankBearing, now);
            flanking = false;
            return false;
        }
        return true;
    }

    /** Whoever was there first keeps the place; only friends are comrades. */
    private int countComrades(ServerLevel level, LivingEntity foe, long now) {
        FluctlightState s = Cortex.of(mob).state();
        int n = 0;
        for (Mob other : level.getEntitiesOfClass(Mob.class, foe.getBoundingBox().inflate(COMRADE_RADIUS), LivingEntity::isAlive)) {
            if (n >= MAX_COMRADES) {
                break;
            }
            if (other == mob || other == foe
                    || (s.getLambda(other.getUUID().getMostSignificantBits(), other.getUUID().getLeastSignificantBits())
                            < TacticalMind.COMRADE_LAMBDA && !s.allegiance.sharesGroupWith(Cortex.of(other).state().allegiance))) {
                continue;
            }
            CombatActuator theirs = BodyController.of(other).combat();
            boolean first = theirs.isFighting(foe, now)
                    ? theirs.engagedAt < engagedAt || (theirs.engagedAt == engagedAt && other.getId() < mob.getId())
                    : other.getTarget() == foe;
            if (first) {
                comrades[n++] = TacticalMind.angleTo(foe.getX(), foe.getZ(), other.getX(), other.getZ());
            }
        }
        return n;
    }

    // ---- Sides ----------------------------------------------------------------------------------------

    private double bearingFrom(LivingEntity foe) {
        return TacticalMind.angleTo(foe.getX(), foe.getZ(), mob.getX(), mob.getZ());
    }

    /** Left- or right-handed, for life. */
    private int undecided() {
        return (mob.getUUID().getLeastSignificantBits() & 1L) == 0L ? 1 : -1;
    }

    private int choose(int preferred, LivingEntity foe, long now) {
        UUID id = foe.getUUID();
        return memory.choose(preferred, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                foe.getX(), foe.getZ(), bearingFrom(foe), now);
    }

    private void failed(int side, LivingEntity foe, double bearing, long now) {
        UUID id = foe.getUUID();
        memory.failed(FlankMemory.Cause.WAY, side, id.getMostSignificantBits(), id.getLeastSignificantBits(),
                foe.getX(), foe.getZ(), bearing, now);
    }
}
