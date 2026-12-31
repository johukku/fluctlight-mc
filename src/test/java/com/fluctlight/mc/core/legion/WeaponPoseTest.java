package com.fluctlight.mc.core.legion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is seen is what hits: the picture of every blow is held against the time table that the server deals it by. */
class WeaponPoseTest {
    private static final float STEP = 0.05f;
    /** Pixels, as in the model. */
    private static final double UPPER_ARM = 6.0;
    private static final double FOREARM = 5.5;
    private static final double BLADE = 20.0;

    @ParameterizedTest
    @EnumSource(value = WeaponBeat.class, names = {"LONGSWORD_SLASH", "CLEAVE", "LANCE_SWEEP_RIGHT", "LANCE_SWEEP_LEFT"})
    void cutIsFastestWhenItHits(WeaponBeat beat) {
        assertEquals(beat.firstHit(), ageOfFastestTip(beat), 1.0, beat + " cuts at another time than it hits");
    }

    @ParameterizedTest
    @EnumSource(value = WeaponBeat.class, names = {"GLADIUS_STAB", "HALBERD_THRUST", "LANCE_THRUST"})
    void thrustIsLongestWhenItHits(WeaponBeat beat) {
        double longest = Double.NEGATIVE_INFINITY;
        double start = -tip(sample(beat, 0.0f))[2];
        float at = -1.0f;
        for (float age = 0.0f; age < beat.duration(); age += STEP) {
            double reach = -tip(sample(beat, age))[2];
            if (reach > longest) {
                longest = reach;
                at = age;
            }
        }
        assertEquals(beat.firstHit(), at, 1.0, beat + " is out at another time than it hits");
        assertTrue(longest > start + 6.0, beat + " hardly moves");
    }

    /** Drawn up across the body, down through everyone on its side, and out behind them: one slanting line, not a push. */
    @ParameterizedTest
    @EnumSource(value = WeaponBeat.class, names = {"LANCE_SWEEP_RIGHT", "LANCE_SWEEP_LEFT"})
    void aSweepComesFromHighOnTheOtherSideOrTheShoulderAndGoesLowOnItsOwn(WeaponBeat beat) {
        int side = beat.side();
        double highest = 0.0;
        for (float age = 0.0f; age < beat.firstHit(); age += STEP) {
            highest = Math.min(highest, sample(beat, age).weaponX);
        }
        assertTrue(highest < -1.1, beat + " is not drawn up: " + highest);
        int[] hits = beat.hitTicks();
        for (int i = 1; i < hits.length; i++) {
            WeaponPose.Joints j = sample(beat, hits[i]);
            assertTrue(j.weaponY * side > 0.6, beat + " strikes to the wrong side at " + hits[i] + ": " + j.weaponY);
            assertTrue(Math.abs(tip(j)[0]) > BLADE / 2.0, beat + " does not reach out at " + hits[i]);
            assertTrue(j.weaponX > sample(beat, hits[i - 1]).weaponX + 0.2, beat + " does not come down at " + hits[i]);
        }
        WeaponPose.Joints after = sample(beat, hits[hits.length - 1] + 2.0f);
        assertTrue(after.weaponY * side > 1.6 && after.weaponX > 0.3, beat + " stops short: " + after.weaponY + ", " + after.weaponX);
    }

    /** The horse looks ahead between the hands: whenever the shaft is over the neck, it is well above it. */
    @ParameterizedTest
    @EnumSource(value = WeaponBeat.class, names = {"LANCE_SWEEP_RIGHT", "LANCE_SWEEP_LEFT"})
    void aSweepIsClearOfTheNeckOnBothSides(WeaponBeat beat) {
        float before = 0.0f;
        for (float age = STEP; age < beat.duration(); age += STEP) {
            WeaponPose.Joints j = sample(beat, age);
            if (j.rest < 0.5f && Math.abs(j.weaponY) < 0.35f || before * j.weaponY < 0.0f) {
                assertTrue(j.weaponX < -0.5f, beat + " goes through the neck at " + age + ": " + j.weaponX);
            }
            // It is carried on the right, and comes down to there on the right
            if (j.rest >= 0.5f && age > beat.duration() / 2.0f) {
                assertTrue(j.weaponY >= 0.0f, beat + " comes back across the neck at " + age);
            }
            before = j.weaponY;
        }
    }

    @Test
    void lanceJoltsAtOnce() {
        assertEquals(WeaponBeat.LANCE_IMPACT.firstHit(), ageOfFastestTip(WeaponBeat.LANCE_IMPACT), 1.0);
    }

    @Test
    void shieldKnocksAtEveryTap() {
        for (int tap : WeaponBeat.SHIELD_TAP.hitTicks()) {
            assertEquals(0.0f, sample(WeaponBeat.SHIELD_TAP, tap).shieldLift, 1e-4f, "the foot is not on the ground at tick " + tap);
            assertTrue(sample(WeaponBeat.SHIELD_TAP, tap - 1.0f).shieldLift > 1.0f, "it does not come from above");
            float falling = sample(WeaponBeat.SHIELD_TAP, tap - 0.5f).shieldLift - sample(WeaponBeat.SHIELD_TAP, tap - 0.01f).shieldLift;
            float before = sample(WeaponBeat.SHIELD_TAP, tap - 1.0f).shieldLift - sample(WeaponBeat.SHIELD_TAP, tap - 0.51f).shieldLift;
            assertTrue(falling > before, "it slows down before it knocks");
        }
    }

    @ParameterizedTest
    @EnumSource(value = WeaponBeat.class, names = {"BOW_SHOT", "CROSSBOW_SHOT"})
    void stringIsLetGoWhenTheShotLeaves(WeaponBeat beat) {
        assertEquals(1.0f, sample(beat, beat.firstHit()).draw, 1e-3f, "not drawn at the shot");
        assertEquals(0.0f, sample(beat, beat.firstHit() + 1.0f).draw, 1e-3f, "still drawn after the shot");
    }

    @ParameterizedTest
    @EnumSource(WeaponBeat.class)
    void movesWithoutJumps(WeaponBeat beat) throws IllegalAccessException {
        float[] before = values(sample(beat, 0.0f));
        for (float age = STEP; age <= beat.duration() + 3.0f; age += STEP) {
            float[] now = values(sample(beat, age));
            for (int i = 0; i < now.length; i++) {
                assertTrue(Float.isFinite(now[i]), beat + " at " + age);
                assertTrue(Math.abs(now[i] - before[i]) < 0.35f, beat + " jumps at " + age + ", joint " + i + ": " + before[i] + " to " + now[i]);
            }
            float rest = sample(beat, age).rest;
            assertTrue(rest >= 0.0f && rest <= 1.0f, beat + " at " + age);
            before = now;
        }
    }

    @ParameterizedTest
    @EnumSource(WeaponBeat.class)
    void beginsAndEndsAtRest(WeaponBeat beat) throws IllegalAccessException {
        assertAtRest(beat, 0.0f);
        if (beat != WeaponBeat.HALBERD_BRACE) {
            assertAtRest(beat, beat.duration());
            assertAtRest(beat, beat.duration() + 100.0f);
        }
        assertAtRest(beat, -1.0f);
        assertAtRest(beat, Float.NaN);
    }

    @Test
    void braceStandsUntilItIsLetGo() throws IllegalAccessException {
        float[] set = values(sample(WeaponBeat.HALBERD_BRACE, WeaponBeat.HALBERD_BRACE.duration()));
        float[] later = values(sample(WeaponBeat.HALBERD_BRACE, 500.0f));
        for (int i = 0; i < set.length; i++) {
            assertEquals(set[i], later[i], 1e-6f);
        }
        WeaponPose.Joints j = sample(WeaponBeat.HALBERD_BRACE, CavalryCharge.BRACE_SET);
        assertTrue(j.weaponX < -0.2f && j.weaponX > -0.9f, "the point is not where a horse's chest is");
        assertTrue(j.sink > 3.0f, "the body does not go down behind it");
    }

    @Test
    void swordChangesPlacesOnlyOnce() {
        assertFalse(WeaponPose.isSwordInHand(0.0f));
        assertTrue(WeaponPose.isSwordInHand(WeaponBeat.SWORD_DRAW.duration()));
        assertTrue(WeaponPose.GRASP > 1.0f && WeaponPose.GRASP < WeaponBeat.SWORD_DRAW.duration() - 1.0f);
    }

    private static void assertAtRest(WeaponBeat beat, float age) throws IllegalAccessException {
        WeaponPose.Joints j = sample(beat, age);
        assertEquals(1.0f, j.rest, 1e-5f, beat + " at " + age);
        if (beat == WeaponBeat.CROSSBOW_SHOT) {
            j.draw = 0.0f; // it ends spanned again
        }
        j.rest = 0.0f;
        for (float v : values(j)) {
            assertEquals(0.0f, v, 1e-5f, beat + " at " + age);
        }
    }

    private static WeaponPose.Joints sample(WeaponBeat beat, float age) {
        WeaponPose.Joints out = new WeaponPose.Joints();
        WeaponPose.sample(beat, age, out);
        return out;
    }

    private static float[] values(WeaponPose.Joints j) throws IllegalAccessException {
        Field[] fields = WeaponPose.Joints.class.getFields();
        float[] out = new float[fields.length];
        for (int i = 0; i < fields.length; i++) {
            assertFalse(Modifier.isStatic(fields[i].getModifiers()));
            out[i] = fields[i].getFloat(j);
        }
        return out;
    }

    private static float ageOfFastestTip(WeaponBeat beat) {
        // A sword is carried low, a greatsword on the shoulder
        double carried = beat == WeaponBeat.LONGSWORD_SLASH ? 0.66 : beat == WeaponBeat.CLEAVE ? -2.32 : 0.0;
        double fastest = 0.0;
        float at = -1.0f;
        double[] before = tip(sample(beat, 0.0f), carried);
        for (float age = STEP; age < beat.duration(); age += STEP) {
            double[] now = tip(sample(beat, age), carried);
            double speed = Math.sqrt(sq(now[0] - before[0]) + sq(now[1] - before[1]) + sq(now[2] - before[2]));
            if (speed > fastest) {
                fastest = speed;
                at = age - STEP / 2.0f;
            }
            before = now;
        }
        assertTrue(fastest / STEP > 4.0, beat + " hardly moves");
        return at;
    }

    /** Where the point of the weapon is: chest, shoulder, elbow and hand, turned as the model turns its parts. */
    private static double[] tip(WeaponPose.Joints j) {
        return tip(j, 0.0);
    }

    /** @param carried how the weapon points while nothing happens; the movement away from there must not outrun the blow */
    private static double[] tip(WeaponPose.Joints j, double carried) {
        double[] arm = turn(turnX(new double[]{0.0, FOREARM, 0.0}, j.rightElbow - 0.42 * j.rest, UPPER_ARM),
                j.rightArmX + 0.12 * j.rest, j.rightArmY, j.rightArmZ + 0.20 * j.rest);
        double[] hand = turn(new double[]{arm[0] - 5.5, arm[1] - 10.0, arm[2]}, j.chestX, j.chestY, j.chestZ);
        // The weapon is aimed in the space of the whole body: up and down first, then to the side
        double pitch = j.weaponX + carried * j.rest;
        double up = Math.sin(pitch) * BLADE;
        double out = -Math.cos(pitch) * BLADE;
        return new double[]{hand[0] + Math.sin(j.weaponY) * out, hand[1] + up + j.sink, hand[2] + Math.cos(j.weaponY) * out - j.lunge};
    }

    private static double[] turnX(double[] v, double x, double below) {
        return new double[]{v[0], Math.cos(x) * v[1] - Math.sin(x) * v[2] + below, Math.sin(x) * v[1] + Math.cos(x) * v[2]};
    }

    /** About x, then y, then z. */
    private static double[] turn(double[] v, double x, double y, double z) {
        double[] a = turnX(v, x, 0.0);
        double[] b = {Math.cos(y) * a[0] + Math.sin(y) * a[2], a[1], -Math.sin(y) * a[0] + Math.cos(y) * a[2]};
        return new double[]{Math.cos(z) * b[0] - Math.sin(z) * b[1], Math.sin(z) * b[0] + Math.cos(z) * b[1], b[2]};
    }

    private static double sq(double v) {
        return v * v;
    }
}
