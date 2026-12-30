package com.fluctlight.mc.ai.body;

import com.fluctlight.mc.ai.MobEmergenceHooks;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.IntentCommand;
import com.fluctlight.mc.core.mind.DyadAct;
import com.fluctlight.mc.core.mind.DyadPercept;
import com.fluctlight.mc.core.mind.DyadPolicy;
import com.fluctlight.mc.core.mind.PathLane;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.society.LegionConduct;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A mob riding a mob: two minds, one pair of legs. Lives in the rider's {@link Cortex}, because vanilla gives
 * the rider the reins; the mount never writes to the legs itself. {@link DyadPolicy} settles what they do, from
 * both hearts separately; this class only looks and acts.
 *
 * A spider lets its goals rest while someone rides it. A ravager does not: with a raider on its back vanilla leaves
 * both of them the legs. So while the rider {@link #leads leads}, the ravager's own goal keeps its body quiet.
 *
 * Only pairs listed here are directed. Players, boats, minecarts, stacks and every other ride stay vanilla.
 */
public final class RidingDirector {
    private record Pair(Class<? extends Mob> mount, Class<? extends Mob> rider) {
    }

    private static final List<Pair> VERIFIED = new ArrayList<>();
    private static final long THINK = 5L;
    private static final long FRESH_WOUND = 100L;
    /** Goals are asked every other tick. */
    private static final long REINS = 4L;

    static {
        verify(Spider.class, Skeleton.class);
        verify(Spider.class, Stray.class);
        verify(Spider.class, Bogged.class);
        verify(Ravager.class, Pillager.class);
        verify(Ravager.class, Vindicator.class);
        verify(Ravager.class, Evoker.class);
        verify(WarhorseEntity.class, RetainerEntity.class);
    }

    private final Mob rider;
    private final DyadPolicy policy = new DyadPolicy();
    private final DyadPercept percept = new DyadPercept();
    private DyadAct act = DyadAct.LEAVE;
    /** What the two hearts settled on, before a drill has its say. */
    private DyadAct settled = DyadAct.LEAVE;
    private long thinkAt;
    private Mob mount;
    private LivingEntity riderFoe;
    private LivingEntity mountFoe;
    private long warnedAt = Long.MIN_VALUE / 2;
    private UUID partedFrom;
    private long reinsUntil;

    RidingDirector(Mob rider) {
        this.rider = rider;
    }

    /** Adds a pair (subclasses included) whose bodies are known to work together under this director. */
    public static void verify(Class<? extends Mob> mount, Class<? extends Mob> rider) {
        VERIFIED.add(new Pair(mount, rider));
    }

    /**
     * The animal below this one, if the two are a verified pair and nobody else is involved.
     *
     * Neither a spider nor a ravager has rules of its own for who holds the reins (1.21.1): the first passenger does,
     * unless the mount has no AI. A player or a second rider never gets past this, and a raid stays all vanilla.
     */
    public static Mob mountOf(Mob rider) {
        if (!(rider.getVehicle() instanceof Mob mount) || mount.isPassenger() || rider.isVehicle()
                || mount.getPassengers().size() != 1 || mount.getControllingPassenger() != rider
                || (rider instanceof Raider raider && raider.hasActiveRaid())) {
            return null;
        }
        for (Pair pair : VERIFIED) {
            if (pair.mount.isInstance(mount) && pair.rider.isInstance(rider)) {
                return mount;
            }
        }
        return null;
    }

    public static boolean isCarrying(Mob mob) {
        return mob.getFirstPassenger() instanceof Mob rider && mountOf(rider) == mob;
    }

    public static boolean isInPair(Mob mob) {
        return mob.isPassenger() ? mountOf(mob) != null : isCarrying(mob);
    }

    public DyadAct act() {
        return act;
    }

    /** The rider's goal moves the legs of both in this tick. */
    public void takeReins(long now) {
        reinsUntil = now + REINS;
    }

    /** Whether a goal of this mod leads the pair. Otherwise a ravager may charge as vanilla would have it. */
    private boolean leads(long now) {
        return now < reinsUntil;
    }

    /** Whether this one carries a rider who leads, and therefore keeps still itself. */
    public static boolean isLed(Mob mount, long now) {
        return isCarrying(mount) && Cortex.of((Mob) mount.getFirstPassenger()).riding().leads(now);
    }

    /** The one below strikes whatever its rider fights as soon as that is close, if it has nothing against it. */
    public void joinIn(LivingEntity foe, long now) {
        Mob below = mountOf(rider);
        if (below != null && !(below instanceof WarhorseEntity) && lambda(Cortex.of(below).state(), foe) <= TacticalMind.SPARED_LAMBDA
                && !Cortex.of(below).mustYieldBody(IntentCommand.VANILLA_DEFAULT)) {
            BodyController.of(below).strike(foe, now);
        }
    }

    /** The mount burns, drowns, is leashed...: neither of the two minds may steer now. */
    public boolean isOutOfControl() {
        return mount != null && percept.outOfControl;
    }

    /** Whether these two parted in anger moments ago. */
    public boolean forbids(Entity vehicle, long now) {
        return vehicle.getUUID().equals(partedFrom) && !policy.mayRide(now);
    }

    // ---- Settling -------------------------------------------------------------------------------------

    /** What the pair does now. LEAVE means that vanilla or the rider's own peaceful intent goes on. */
    public DyadAct consider(ServerLevel level, long now) {
        Mob current = mountOf(rider);
        if (current != mount) {
            mount = current;
            thinkAt = 0L;
        }
        if (mount == null) {
            act = settled = DyadAct.LEAVE;
            return act;
        }
        LegionConduct soldier = LegionConduct.of(rider);
        if (now >= thinkAt) {
            thinkAt = now + THINK;
            perceive(level, soldier, now);
            act = settled = policy.decide(percept, now);
        }
        if (soldier != null) {
            act = soldier.together(settled, percept.outOfControl, now);
            if (act.fights() && !soldier.isCharging() && !soldier.isFoe(act == DyadAct.FIGHT_FOR_MOUNT ? mountFoe : riderFoe)) {
                act = DyadAct.LEAVE; // fallen, or peace was made
            }
        }
        return act;
    }

    private void perceive(ServerLevel level, LegionConduct soldier, long now) {
        FluctlightState rs = Cortex.of(rider).state();
        FluctlightState ms = Cortex.of(mount).state();
        percept.clear();
        percept.mountToRider = lambda(ms, rider);
        percept.riderToMount = lambda(rs, mount);
        percept.outOfControl = Cortex.of(mount).mustYieldBody(IntentCommand.VANILLA_DEFAULT)
                || Cortex.of(rider).mustYieldBody(IntentCommand.VANILLA_DEFAULT);

        riderFoe = Cortex.of(rider).foeAtHeart(level, now);
        mountFoe = Cortex.of(mount).foeAtHeart(level, now);
        percept.riderFoeIsVanilla = riderFoe == null;
        if (riderFoe == null && rider.getTarget() != null && rider.getTarget().isAlive() && rider.getTarget() != mountFoe) {
            riderFoe = rider.getTarget();
            // Whom a soldier fights is its own affair: the horse is asked, and not left to do as vanilla would
            percept.riderFoeIsVanilla = soldier == null || !soldier.meansIt(riderFoe, now);
        }
        percept.riderHasFoe = riderFoe != null;
        percept.mountHasFoe = mountFoe != null;
        if (riderFoe != null) {
            percept.riderTargetsMount = riderFoe == mount;
            percept.mountToRiderFoe = lambda(ms, riderFoe);
            percept.riderFoeHurtMount = mount.getLastHurtByMob() == riderFoe
                    && mount.tickCount - mount.getLastHurtByMobTimestamp() < FRESH_WOUND;
        }
        if (mountFoe != null) {
            percept.mountTargetsRider = mountFoe == rider;
            percept.riderToMountFoe = lambda(rs, mountFoe);
        }
        percept.sameFoe = riderFoe != null && riderFoe == mountFoe;
    }

    private static float lambda(FluctlightState s, LivingEntity other) {
        return s.getLambda(other.getUUID().getMostSignificantBits(), other.getUUID().getLeastSignificantBits());
    }

    // ---- Acting ---------------------------------------------------------------------------------------

    /** Carries the act out for one tick. The rider's goal holds the body. */
    public void perform(ServerLevel level, long now) {
        if (mount == null) {
            return;
        }
        LegionConduct soldier = act.fights() ? LegionConduct.of(rider) : null;
        if (soldier != null) {
            ride(level, soldier, act == DyadAct.FIGHT_FOR_MOUNT ? mountFoe : riderFoe, now);
            return;
        }
        switch (act) {
            case FIGHT_FOR_RIDER -> fight(riderFoe, Cortex.of(rider), now);
            case FIGHT_FOR_MOUNT -> fight(mountFoe, Cortex.of(mount), now);
            case REFUSE -> refuse(now);
            case WARN -> warn(now);
            case BUCK_OFF -> buckOff(level, now);
            case LEAVE -> {
            }
        }
    }

    /** A lancer. Once the visor is down the pair rides on to the other side, whether the enemy is still there or not. */
    private void ride(ServerLevel level, LegionConduct soldier, LivingEntity foe, long now) {
        BodyController body = BodyController.of(rider);
        if (soldier.isFoe(foe)) {
            body.engage(foe);
            boolean guards = act == DyadAct.FIGHT_FOR_RIDER && Cortex.of(rider).foeAtHeart(level, now) == foe
                    && Cortex.of(rider).state().command() == IntentCommand.PROTECT_ALLY;
            body.combat().attack(foe, foe.position(), 1.1, PathLane.COMPANION,
                    guards ? CombatActuator.Purpose.GUARD : CombatActuator.Purpose.NONE, now);
        } else if (soldier.isCharging()) {
            soldier.rideOn(level, now);
        } else {
            thinkAt = 0L;
            body.combat().standDown();
            body.halt();
        }
    }

    private void fight(LivingEntity foe, Cortex cause, long now) {
        BodyController body = BodyController.of(rider);
        if (foe == null || !foe.isAlive()) {
            thinkAt = 0L;
            body.combat().standDown();
            body.halt();
            return;
        }
        FluctlightState rs = Cortex.of(rider).state();
        body.engage(foe);
        if (act == DyadAct.FIGHT_FOR_RIDER && rs.command() == IntentCommand.STALK_AND_BETRAY) {
            MobEmergenceHooks.stalk(rider, rs, foe, foe.position(), now);
        } else {
            CombatActuator.Purpose purpose = act == DyadAct.FIGHT_FOR_RIDER && !percept.riderFoeIsVanilla
                    ? CombatActuator.Purpose.GUARD : CombatActuator.Purpose.NONE;
            body.combat().attack(foe, foe.position(), 1.1, PathLane.COMPANION, purpose, now);
        }
        body.combat().moveInUnison(DyadPolicy.inUnison(percept));
        // The mount bites whatever comes close enough, unless it likes them
        FluctlightState ms = Cortex.of(mount).state();
        if (body.combat().isFighting(foe, now) && lambda(ms, foe) <= TacticalMind.SPARED_LAMBDA
                && BodyController.of(mount).strike(foe, now) && cause.mob() == mount) {
            if (ms.command() == IntentCommand.PROTECT_ALLY) {
                ms.helpedCount++;
            } else {
                ms.harmedCount++;
            }
        }
    }

    /** No step and no shot. The weapon is down; the two look past each other. */
    private void refuse(long now) {
        BodyController body = BodyController.of(rider);
        body.combat().standDown();
        body.halt();
        LivingEntity bone = riderFoe != null && riderFoe != mount ? riderFoe : mountFoe;
        boolean toBone = bone != null && bone != rider && ((now / 30L) & 1L) == 0L;
        if (toBone) {
            body.lookAt(bone, 20.0f, 20.0f);
        } else {
            Vec3 ahead = Vec3.directionFromRotation(0.0f, mount.yBodyRot);
            body.lookAt(rider.getX() + ahead.x, rider.getY() - 0.4, rider.getZ() + ahead.z, 20.0f, 30.0f);
        }
        if (bone != null && bone != rider) {
            Vec3 away = BodyController.of(mount).awayFrom(bone.getX(), bone.getZ());
            BodyController.of(mount).lookAt(mount.getX() + away.x * 4.0, mount.getEyeY(), mount.getZ() + away.z * 4.0, 15.0f, 15.0f);
        }
    }

    private void warn(long now) {
        BodyController body = BodyController.of(rider);
        body.combat().standDown();
        body.halt();
        if (now - warnedAt > DyadPolicy.WARNING * 2L) {
            warnedAt = now;
            mount.playAmbientSound();
        }
        // Shakes its head
        double angle = Math.toRadians(mount.yBodyRot + 90.0 + (((now / 4L) & 1L) == 0L ? 40.0 : -40.0));
        BodyController.of(mount).lookAt(mount.getX() + Math.cos(angle) * 3.0, mount.getEyeY(),
                mount.getZ() + Math.sin(angle) * 3.0, 40.0f, 20.0f);
    }

    /**
     * Throws the rider off, but only onto safe ground: a floor below the place where vanilla would set them down,
     * room to stand, no fire, no lava, no drop, and the same one step further where the push leads.
     */
    private void buckOff(ServerLevel level, long now) {
        BodyController body = BodyController.of(rider);
        body.combat().standDown();
        body.halt();
        act = DyadAct.REFUSE;
        thinkAt = 0L;
        Vec3 side = mount.onGround() ? safeSide(level) : null;
        if (side == null) {
            policy.reportBuckOff(false, now);
            return;
        }
        Mob former = mount;
        rider.stopRiding();
        boolean parted = !rider.isPassenger(); // another mod may have forbidden it
        policy.reportBuckOff(parted, now);
        if (!parted) {
            return;
        }
        partedFrom = former.getUUID();
        former.playAmbientSound();
        rider.setDeltaMovement(side.x * 0.28, 0.12, side.z * 0.28);
        rider.hurtMarked = true;
        body.disengage();
        body.spare(former);
        BodyController.of(former).spare(rider);
        body.combat().truce(former, now + DyadPolicy.TRUCE);
        BodyController.of(former).combat().truce(rider, now + DyadPolicy.TRUCE);
        act = DyadAct.LEAVE;
        mount = null;
    }

    /** The direction in which the rider can get off, or null if there is none. */
    private Vec3 safeSide(ServerLevel level) {
        Vec3 landing = mount.getDismountLocationForPassenger(rider);
        double drop = landing.y - mount.getY() + 0.6;
        double floor = SafeGround.floorAt(level, rider, rider, landing.x, landing.y, landing.z, drop);
        if (Double.isNaN(floor) || !level.noBlockCollision(rider, rider.getDimensions(rider.getPose()).makeBoundingBox(landing))) {
            return null;
        }
        // To the side first, then behind, ahead last
        for (int i = 0; i < 8; i++) {
            double turn = 90.0 + ((i & 1) == 0 ? 1 : -1) * ((i + 1) / 2) * 45.0;
            double angle = Math.toRadians(mount.yBodyRot + 90.0 + turn);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            if (!Double.isNaN(SafeGround.floorAt(level, rider, rider, landing.x + dx * 1.5, floor, landing.z + dz * 1.5, 1.2))
                    && !Double.isNaN(SafeGround.floorAt(level, rider, rider, landing.x + dx * 2.5, floor, landing.z + dz * 2.5, 1.2))) {
                return new Vec3(dx, 0.0, dz);
            }
        }
        return null;
    }
}
