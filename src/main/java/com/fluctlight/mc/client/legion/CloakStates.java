package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CloakChain;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the client remembers of one soldier from tick to tick: how its cloak hangs, and how far it is with things that
 * take a moment, like lowering a visor or a lance. The server only says that they are down. Kept as long as the
 * soldier itself, and moved on only when somebody looks at it.
 */
final class CloakStates {
    /** Within this distance the cloth is moved on every tick, in blocks. */
    static final double NEAR = 32.0;
    /** Farther away than this nobody can tell a cloak that moves from one that is only bent. */
    static final double FAR = 80.0;

    private static final float VISOR_TICKS = 6.0f;
    private static final float COUCH_TICKS = 16.0f;
    private static final float SHIELD_TICKS = 5.0f;
    private static final float KNEEL_TICKS = 6.0f;
    /** After a longer pause than this there is nothing to catch up with. */
    private static final int LOST = 20;
    /** Farther than this in one tick is no walking. */
    private static final double LEAP = 3.0;

    private static final Map<RetainerEntity, CloakStates> SOLDIERS = new WeakHashMap<>();

    private final CloakChain chain = new CloakChain();
    private boolean hanging = true;
    private int tick = Integer.MIN_VALUE;
    private double x;
    private double y;
    private double z;
    private float yaw;
    private float visor;
    private float visorBefore;
    private float couch;
    private float couchBefore;
    private float shield;
    private float shieldBefore;
    private float brace;
    private float braceBefore;
    private float kneel;
    private float kneelBefore;
    /** Ticks for which this one has been held still, all told: they do not count for whatever moves the body. */
    private int stood;

    private CloakStates() {
    }

    static CloakStates of(RetainerEntity soldier) {
        return SOLDIERS.computeIfAbsent(soldier, s -> new CloakStates());
    }

    /** Fills in whatever takes time. */
    void write(RetainerEntity soldier, float partialTick, double distance, LegionPose p) {
        follow(soldier, distance);
        // The body of one that is held still has arrived; only the cloth goes on
        float body = soldier.isHeldStill() ? 1.0f : partialTick;
        p.visor = smooth(Mth.lerp(body, visorBefore, visor));
        p.couch = Mth.lerp(body, couchBefore, couch);
        p.shield = Mth.lerp(body, shieldBefore, shield);
        p.brace = Mth.lerp(body, braceBefore, brace);
        p.kneel = smooth(Mth.lerp(body, kneelBefore, kneel));
        p.cloak = distance < FAR ? chain : null;
        p.partialTick = distance < NEAR ? partialTick : 1.0f;
    }

    /** Ticks this soldier has lived and moved: what it does by itself, like breathing, is counted from them. */
    float age(RetainerEntity soldier, float partialTick) {
        return soldier.tickCount - stood + (soldier.isHeldStill() ? 1.0f : partialTick);
    }

    private void follow(RetainerEntity soldier, double distance) {
        int passed = soldier.tickCount - tick;
        // From farther away it is enough to look every other tick
        if (passed == 0 || passed == 1 && distance >= NEAR && passed(soldier) == 0) {
            return;
        }
        boolean fresh = tick == Integer.MIN_VALUE || passed < 0 || passed > LOST;
        Entity body = soldier.getVehicle() != null ? soldier.getVehicle() : soldier;
        double dx = soldier.getX() - x;
        double dy = soldier.getY() - y;
        double dz = soldier.getZ() - z;
        float turned = Mth.wrapDegrees(soldier.yBodyRot - yaw);
        tick = soldier.tickCount;
        x = soldier.getX();
        y = soldier.getY();
        z = soldier.getZ();
        yaw = soldier.yBodyRot;
        int ticks = fresh ? 1 : passed;
        if (soldier.isHeldStill() && !fresh) {
            stood += passed;
        } else {
            ease(soldier, fresh, ticks);
        }
        if (fresh || dx * dx + dz * dz > LEAP * LEAP * ticks * ticks) {
            chain.settle();
            hanging = true;
            return;
        }
        if (distance >= FAR) {
            hanging = false;
            return;
        }
        if (!hanging) {
            chain.settle();
            hanging = true;
        }
        float heading = body.getVisualRotationYInDegrees() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(heading);
        double cos = Mth.cos(heading);
        double ahead = (-sin * dx + cos * dz) / ticks;
        double aside = (cos * dx + sin * dz) / ticks;
        long now = soldier.level().getGameTime();
        double wind = strength(now);
        double from = now * 0.0007;
        double windX = Math.cos(from) * wind;
        double windZ = Math.sin(from) * wind;
        // A wind in the face lifts the cloth just as riding does
        double against = Math.max(0.0, sin * windX - cos * windZ);
        double toRight = -cos * windX - sin * windZ;
        int steps = distance < NEAR ? ticks : 1;
        for (int i = 0; i < steps; i++) {
            chain.step(ahead + 0.07 * against, aside, dy / ticks, turned / ticks, Mth.clamp(toRight, -1.0, 1.0));
        }
    }

    /** 0 on every other tick, not the same one for everybody. */
    private static int passed(RetainerEntity soldier) {
        return soldier.tickCount + soldier.getId() & 1;
    }

    private void ease(RetainerEntity soldier, boolean fresh, int ticks) {
        long now = soldier.level().getGameTime();
        WeaponBeat beat = soldier.weaponBeat();
        CavalryCharge.Stage stage = soldier.chargeStage();
        float down = soldier.isVisorDown() ? 1.0f : 0.0f;
        float level = soldier.isPassenger() && (stage == CavalryCharge.Stage.GALLOP || stage == CavalryCharge.Stage.IMPACT) ? 1.0f : 0.0f;
        float raised = soldier.isShieldRaised() || soldier.legionClass() == LegionClass.OBSIDIAN_VANGUARD && beat == WeaponBeat.SHIELD_TAP && !soldier.isBeatOver(now)
                ? 1.0f : 0.0f;
        float set = soldier.isBraceActive() || beat == WeaponBeat.HALBERD_BRACE && soldier.beatAge(now) <= beat.duration() ? 1.0f : 0.0f;
        float knee = soldier.isCrouching() ? 1.0f : 0.0f;
        if (fresh) {
            kneelBefore = kneel = knee;
            visorBefore = visor = down;
            couchBefore = couch = level;
            shieldBefore = shield = raised;
            braceBefore = brace = set;
            return;
        }
        kneelBefore = toward(kneel, knee, (ticks - 1) / KNEEL_TICKS);
        kneel = toward(kneelBefore, knee, 1.0f / KNEEL_TICKS);
        visorBefore = toward(visor, down, (ticks - 1) / VISOR_TICKS);
        visor = toward(visorBefore, down, 1.0f / VISOR_TICKS);
        couchBefore = toward(couch, level, (ticks - 1) / COUCH_TICKS);
        couch = toward(couchBefore, level, 1.0f / COUCH_TICKS);
        shieldBefore = toward(shield, raised, (ticks - 1) / SHIELD_TICKS);
        shield = toward(shieldBefore, raised, 1.0f / SHIELD_TICKS);
        float braceTicks = WeaponBeat.HALBERD_BRACE.duration();
        braceBefore = toward(brace, set, (ticks - 1) / braceTicks);
        brace = toward(braceBefore, set, 1.0f / braceTicks);
    }

    /** How hard the wind blows, 0 to 1. The same for everyone: the cloaks of a whole line move together. */
    static double strength(double now) {
        double t = now % 1_000_000.0;
        double gusts = 0.45 + 0.30 * Math.sin(t * 0.017) + 0.17 * Math.sin(t * 0.053 + 1.3) + 0.08 * Math.sin(t * 0.21 + 0.7);
        return Mth.clamp(gusts, 0.0, 1.0);
    }

    /** The clock of the wind, small enough to be exact between two ticks. */
    static float time(long now, float partialTick) {
        return now % 48_000L + partialTick;
    }

    /** Gusts arrive here a little later than over there. */
    static float place(double x, double z) {
        return (float) Mth.positiveModulo(x * 0.55 + z * 0.35, Math.PI * 2.0);
    }

    private static float toward(float from, float to, float step) {
        return from + Mth.clamp(to - from, -step, step);
    }

    private static float smooth(float t) {
        return t * t * (3.0f - 2.0f * t);
    }
}
