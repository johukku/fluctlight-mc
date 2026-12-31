package com.fluctlight.mc.core.legion;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What each {@link WeaponBeat} looks like: angles of the joints over time. The blow lands in the picture when it lands
 * on the server, because every key is placed around the hit ticks of the beat itself: whoever changes the time table
 * changes the movement with it.
 *
 * <p>A cut is fastest at its hit tick, a thrust is longest at it. Both begin with a movement the other way that can be
 * read from a distance, and end with the weight of the weapon.
 */
public final class WeaponPose {
    /** Radians, as the model parts use them, on top of the resting pose. */
    public static final class Joints {
        public float rightArmX, rightArmY, rightArmZ, rightElbow;
        public float leftArmX, leftArmY, leftArmZ, leftElbow;
        public float chestX, chestY, chestZ;
        /**
         * Where the weapon points, in the space of the whole body and not of the hand: x up (negative) and down, y to
         * the right (positive) and to the left, z turned about its own length.
         */
        public float weaponX, weaponY, weaponZ;
        /** Pixels the body sinks and moves forward. */
        public float sink, lunge;
        /** Pixels the shield is lifted off its place. */
        public float shieldLift;
        /** 0 slack to 1 fully drawn: the string of a bow, or of a crossbow. */
        public float draw;
        /** 0 to 1: the fingers of the right hand are on the string. */
        public float nock;
        /** 0 to 1: how far the string hand has jumped back after the shot. */
        public float release;
        /** How much of the resting pose of the arms remains, 0 to 1. */
        public float rest = 1.0f;

        public void clear() {
            rightArmX = rightArmY = rightArmZ = rightElbow = leftArmX = leftArmY = leftArmZ = leftElbow = 0.0f;
            chestX = chestY = chestZ = weaponX = weaponY = weaponZ = sink = lunge = 0.0f;
            shieldLift = draw = nock = release = 0.0f;
            rest = 1.0f;
        }
    }

    /** How one key goes over into the next. */
    private enum Ease {
        /** Fastest in the middle, at rest at both ends. */
        SWING,
        /** Faster and faster, and then it hits something. */
        STRIKE,
        /** Fast at once, then slower and slower. */
        JOLT
    }

    private static final int RIGHT = 0;
    private static final int LEFT = 4;
    private static final int CHEST = 8;
    private static final int WEAPON = 11;
    private static final int SINK = 14;
    private static final int LUNGE = 15;
    private static final int SHIELD = 16;
    private static final int DRAW = 17;
    private static final int NOCK = 18;
    private static final int RELEASE = 19;
    private static final int REST = 20;
    private static final int CHANNELS = 21;

    /** Ticks into {@link WeaponBeat#SWORD_DRAW} at which the hand closes around the hilt. */
    public static final float GRASP = WeaponBeat.SWORD_DRAW.duration() * 0.42f;

    private static final Map<WeaponBeat, List<Key>> CLIPS = new EnumMap<>(WeaponBeat.class);

    static {
        for (WeaponBeat beat : WeaponBeat.values()) {
            CLIPS.put(beat, keys(beat));
        }
    }

    private WeaponPose() {
    }

    /** @param age ticks since the beat began, with the partial tick */
    public static void sample(WeaponBeat beat, float age, Joints out) {
        out.clear();
        List<Key> keys = CLIPS.get(beat);
        if (keys.isEmpty() || !(age >= 0.0f)) {
            return;
        }
        Key last = keys.get(keys.size() - 1);
        if (age >= last.at) {
            write(last, last, 0.0f, out);
            return;
        }
        for (int i = 1; i < keys.size(); i++) {
            Key b = keys.get(i);
            if (age < b.at) {
                Key a = keys.get(i - 1);
                write(a, b, ease(b.ease, (age - a.at) / (b.at - a.at)), out);
                return;
            }
        }
    }

    /** Whether the sword has left its place at the hip, during {@link WeaponBeat#SWORD_DRAW}. */
    public static boolean isSwordInHand(float age) {
        return age >= GRASP;
    }

    private static List<Key> keys(WeaponBeat beat) {
        List<Key> k = new ArrayList<>();
        if (beat == WeaponBeat.NONE) {
            return k;
        }
        float hit = beat.firstHit();
        float end = beat.duration();
        k.add(new Key(0.0f, Ease.SWING));
        switch (beat) {
            case LANCE_IMPACT -> {
                // The shaft breaks in the first instant; the shoulder is thrown back and the rider rides it out
                k.add(new Key(hit + 1.6f, Ease.JOLT).right(0.75f, 0.35f, 0.35f, 0.45f).chest(-0.34f, 0.42f, -0.06f).weapon(-0.55f, 0.35f, 0.3f).body(0.8f, -1.5f));
                k.add(new Key(end * 0.55f, Ease.SWING).right(0.20f, 0.10f, 0.12f, 0.15f).chest(0.10f, 0.08f, 0.0f).weapon(-0.15f, 0.1f, 0.1f).body(0.2f, 0.4f));
                k.add(new Key(end, Ease.SWING));
            }
            case LANCE_THRUST -> {
                // Drawn back under the arm, and then the whole upper body goes out over the horse's neck with it
                k.add(new Key(hit - 0.9f, Ease.SWING).right(0.80f, 0.0f, 0.24f, -1.75f).chest(-0.06f, 0.46f, 0.0f).weapon(0.03f, -0.10f, 0.0f).body(0.0f, -0.4f).rest(0.0f));
                k.add(new Key(hit, Ease.STRIKE).right(-1.12f, -0.12f, 0.08f, -0.14f).chest(0.30f, -0.40f, 0.0f).weapon(0.09f, -0.06f, 0.0f).body(0.6f, 2.4f).rest(0.0f));
                k.add(new Key(hit + 2.2f, Ease.SWING).right(-1.02f, -0.10f, 0.08f, -0.24f).chest(0.27f, -0.36f, 0.0f).weapon(0.10f, -0.05f, 0.0f).body(0.6f, 2.1f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case LANCE_SWEEP_RIGHT -> {
                // Up across the body over the left shoulder, high above the horse's head, and slantwise down through the right
                k.add(new Key(hit - 0.9f, Ease.SWING).right(-2.00f, -0.75f, 0.10f, -0.95f).chest(-0.08f, -0.55f, -0.06f).weapon(-1.30f, -0.60f, -0.3f).body(-0.4f, -0.8f).rest(0.0f));
                k.add(new Key(hit + 1.9f, Ease.SWING).right(-0.75f, 0.85f, 0.55f, -0.22f).chest(0.22f, 0.70f, 0.10f).weapon(0.32f, 1.75f, 0.4f).body(1.0f, 1.2f).rest(0.0f));
                k.add(new Key(hit + 3.6f, Ease.JOLT).right(-0.55f, 0.95f, 0.60f, -0.32f).chest(0.20f, 0.78f, 0.12f).weapon(0.42f, 2.10f, 0.45f).body(0.9f, 0.9f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case LANCE_SWEEP_LEFT -> {
                // Up over the right shoulder, and slantwise down past the other side of the neck; back it goes the way it came, over the top
                k.add(new Key(hit - 0.9f, Ease.SWING).right(-2.10f, 0.50f, 0.35f, -1.00f).chest(-0.10f, 0.60f, 0.06f).weapon(-1.30f, 0.60f, 0.3f).body(-0.4f, -0.8f).rest(0.0f));
                k.add(new Key(hit + 1.9f, Ease.SWING).right(-0.95f, -1.05f, 0.05f, -0.22f).chest(0.22f, -0.78f, -0.08f).weapon(0.32f, -1.75f, -0.4f).body(1.0f, 1.2f).rest(0.0f));
                k.add(new Key(hit + 3.4f, Ease.JOLT).right(-0.85f, -1.15f, 0.05f, -0.30f).chest(0.20f, -0.86f, -0.10f).weapon(0.42f, -2.05f, -0.45f).body(0.9f, 0.9f).rest(0.0f));
                k.add(new Key(end - 1.9f, Ease.SWING).right(-1.30f, 0.20f, 0.28f, -0.80f).chest(0.05f, 0.12f, 0.0f).weapon(-1.02f, 0.50f, 0.1f).body(0.2f, 0.2f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case SWORD_DRAW -> {
                // Across the body to the left hip, and out along the scabbard
                k.add(new Key(GRASP, Ease.SWING).right(-0.62f, -0.95f, -0.10f, -1.25f).chest(0.10f, -0.42f, 0.05f).weapon(2.35f, -0.25f, 0.0f).rest(0.0f));
                k.add(new Key(end * 0.80f, Ease.SWING).right(-1.25f, -0.10f, 0.30f, -0.45f).chest(0.0f, 0.18f, 0.0f).weapon(-0.35f, 0.35f, 0.0f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case LONGSWORD_SLASH -> {
                // From above the right shoulder down to the left
                k.add(new Key(hit - 1.8f, Ease.SWING).right(-2.20f, 0.45f, 0.30f, -1.05f).left(0.25f, 0.0f, -0.35f, -0.7f).chest(-0.10f, 0.58f, 0.06f).weapon(-1.90f, 0.55f, 0.35f).body(0.4f, -1.2f).rest(0.0f));
                k.add(new Key(hit + 1.8f, Ease.SWING).right(-0.70f, -0.95f, 0.05f, -0.30f).left(0.45f, 0.0f, -0.45f, -0.9f).chest(0.24f, -0.62f, -0.05f).weapon(0.75f, -1.15f, 0.55f).body(1.8f, 3.2f).rest(0.0f));
                k.add(new Key(hit + 5.0f, Ease.SWING).right(-0.62f, -1.00f, 0.05f, -0.35f).left(0.40f, 0.0f, -0.40f, -0.9f).chest(0.22f, -0.66f, -0.05f).weapon(0.85f, -1.25f, 0.5f).body(1.7f, 3.0f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case GLADIUS_STAB -> {
                // Low, past the edge of the shield
                k.add(new Key(hit - 2.4f, Ease.SWING).right(0.72f, 0.0f, 0.14f, -1.85f).chest(0.05f, 0.46f, 0.0f).weapon(0.05f, 0.0f, 0.0f).body(1.2f, -1.2f).rest(0.0f));
                k.add(new Key(hit, Ease.STRIKE).right(-1.28f, -0.22f, 0.0f, -0.16f).chest(0.20f, -0.46f, 0.0f).weapon(0.04f, -0.04f, 0.6f).body(2.2f, 4.2f).rest(0.0f));
                k.add(new Key(hit + 2.0f, Ease.SWING).right(-1.18f, -0.18f, 0.0f, -0.30f).chest(0.17f, -0.40f, 0.0f).weapon(0.05f, -0.02f, 0.9f).body(2.0f, 3.8f).rest(0.0f));
                k.add(new Key(hit + 6.0f, Ease.SWING).right(0.35f, 0.0f, 0.14f, -1.40f).chest(0.04f, 0.10f, 0.0f).weapon(-0.05f, 0.0f, 0.1f).body(0.8f, 0.6f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case HALBERD_THRUST -> {
                // The whole body pushes; the left hand only guides
                k.add(new Key(hit - 3.2f, Ease.SWING).right(0.55f, 0.0f, 0.32f, -1.45f).chest(-0.04f, 0.62f, 0.0f).weapon(0.02f, -0.12f, 0.0f).body(1.4f, -2.2f).rest(0.0f));
                k.add(new Key(hit, Ease.STRIKE).right(-0.98f, -0.15f, 0.10f, -0.22f).chest(0.22f, -0.30f, 0.0f).weapon(0.02f, -0.06f, 0.0f).body(2.6f, 5.5f).rest(0.0f));
                k.add(new Key(hit + 3.0f, Ease.SWING).right(-0.90f, -0.12f, 0.10f, -0.32f).chest(0.20f, -0.26f, 0.0f).weapon(0.05f, -0.05f, 0.5f).body(2.6f, 5.2f).rest(0.0f));
                k.add(new Key(hit + 10.0f, Ease.SWING).right(0.20f, 0.0f, 0.28f, -1.10f).chest(0.02f, 0.32f, 0.0f).weapon(-0.25f, -0.08f, 0.0f).body(1.0f, 0.0f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case HALBERD_BRACE -> {
                // Down on the rear foot, the butt against the ground, the point where a horse's chest will be
                k.add(new Key(end * 0.45f, Ease.SWING).right(-0.70f, 0.10f, 0.30f, -0.55f).chest(0.10f, 0.35f, 0.0f).weapon(-1.05f, 0.0f, 0.0f).body(2.0f, -0.5f).rest(0.0f));
                k.add(new Key(end, Ease.STRIKE).right(0.16f, 0.12f, 0.22f, -0.30f).chest(0.24f, 0.48f, 0.0f).weapon(-0.52f, -0.02f, 0.0f).body(4.0f, 0.6f).rest(0.0f));
            }
            case CLEAVE -> {
                // Lifted off the shoulder, hauled round behind the head, and then nothing can stop it
                k.add(new Key(hit * 0.40f, Ease.SWING).right(-1.95f, 0.25f, 0.20f, -1.05f).chest(-0.16f, 0.45f, 0.04f).weapon(-2.05f, 0.35f, 0.2f).body(0.6f, -1.2f).rest(0.0f));
                k.add(new Key(hit - 2.8f, Ease.SWING).right(-1.90f, 0.75f, 0.30f, -0.95f).chest(-0.12f, 0.95f, 0.10f).weapon(-0.85f, 2.25f, 1.1f).body(2.2f, -2.0f).rest(0.0f));
                k.add(new Key(hit + 2.8f, Ease.SWING).right(-1.10f, -0.95f, 0.10f, -0.20f).chest(0.30f, -0.92f, -0.08f).weapon(0.30f, -2.05f, 1.35f).body(3.4f, 4.2f).rest(0.0f));
                k.add(new Key(hit + 7.0f, Ease.JOLT).right(-0.80f, -1.15f, 0.10f, -0.35f).chest(0.36f, -1.10f, -0.10f).weapon(0.62f, -2.45f, 1.45f).body(3.2f, 3.8f).rest(0.0f));
                k.add(new Key(end - 8.0f, Ease.SWING).right(-0.60f, -0.55f, 0.10f, -0.70f).chest(0.28f, -0.50f, 0.0f).weapon(0.55f, -1.20f, 0.6f).body(2.0f, 1.4f).rest(0.0f));
                k.add(new Key(end, Ease.SWING));
            }
            case SHIELD_TAP -> {
                int[] taps = beat.hitTicks();
                float from = 0.0f;
                for (int tap : taps) {
                    k.add(new Key((from + tap) * 0.5f, Ease.SWING).shield(3.0f).chest(-0.06f, 0.0f, 0.0f).body(-0.3f, 0.0f));
                    k.add(new Key(tap, Ease.STRIKE).chest(0.10f, 0.0f, 0.0f).body(1.1f, 0.0f));
                    from = tap;
                }
                k.add(new Key(end, Ease.SWING));
            }
            case CROSSBOW_SHOT -> {
                // Down on one knee, and off before the breath is out
                k.add(new Key(hit - 1.0f, Ease.SWING).right(-0.92f, -0.30f, 0.20f, -1.22f).chest(0.10f, 0.32f, 0.0f).weapon(0.0f, 0.0f, 0.0f).body(4.0f, 0.4f).draw(1.0f, 0.0f).rest(0.0f));
                k.add(new Key(hit, Ease.STRIKE).right(-0.94f, -0.30f, 0.20f, -1.20f).chest(0.12f, 0.32f, 0.0f).weapon(0.01f, 0.0f, 0.0f).body(4.0f, 0.6f).draw(1.0f, 0.0f).rest(0.0f));
                k.add(new Key(hit + 1.0f, Ease.JOLT).right(-0.70f, -0.25f, 0.26f, -1.60f).chest(-0.06f, 0.44f, 0.0f).weapon(-0.30f, 0.05f, 0.0f).body(4.0f, -0.8f).rest(0.0f));
                k.add(new Key(hit + 5.0f, Ease.SWING).right(-0.88f, -0.30f, 0.20f, -1.28f).chest(0.12f, 0.32f, 0.0f).weapon(0.03f, 0.0f, 0.0f).body(4.0f, 0.3f).rest(0.0f));
                k.add(new Key(end, Ease.SWING).draw(1.0f, 0.0f));
            }
            case BOW_SHOT -> {
                k.add(new Key(hit * 0.30f, Ease.SWING).chest(0.0f, 0.75f, 0.0f).body(0.4f, -0.4f).draw(0.0f, 1.0f).rest(0.0f));
                k.add(new Key(hit * 0.78f, Ease.SWING).chest(-0.04f, 1.02f, 0.0f).body(0.8f, -0.6f).draw(1.0f, 1.0f).rest(0.0f));
                k.add(new Key(hit, Ease.SWING).chest(-0.05f, 1.05f, 0.0f).body(0.9f, -0.6f).draw(1.0f, 1.0f).rest(0.0f));
                k.add(new Key(hit + 1.0f, Ease.JOLT).chest(-0.02f, 1.10f, 0.0f).body(0.8f, -0.5f).draw(0.0f, 1.0f).release(1.0f).rest(0.0f));
                k.add(new Key(hit + 3.0f, Ease.SWING).chest(0.0f, 0.95f, 0.0f).body(0.6f, -0.4f).draw(0.0f, 0.6f).release(1.0f).rest(0.1f));
                k.add(new Key(end, Ease.SWING));
            }
            case NONE -> {
            }
        }
        return k;
    }

    private static float ease(Ease how, float t) {
        return switch (how) {
            case SWING -> t * t * (3.0f - 2.0f * t);
            case STRIKE -> t * t;
            case JOLT -> 1.0f - (1.0f - t) * (1.0f - t);
        };
    }

    private static void write(Key a, Key b, float t, Joints out) {
        float[] v = new float[CHANNELS];
        for (int i = 0; i < CHANNELS; i++) {
            v[i] = a.v[i] + (b.v[i] - a.v[i]) * t;
        }
        out.rightArmX = v[RIGHT];
        out.rightArmY = v[RIGHT + 1];
        out.rightArmZ = v[RIGHT + 2];
        out.rightElbow = v[RIGHT + 3];
        out.leftArmX = v[LEFT];
        out.leftArmY = v[LEFT + 1];
        out.leftArmZ = v[LEFT + 2];
        out.leftElbow = v[LEFT + 3];
        out.chestX = v[CHEST];
        out.chestY = v[CHEST + 1];
        out.chestZ = v[CHEST + 2];
        out.weaponX = v[WEAPON];
        out.weaponY = v[WEAPON + 1];
        out.weaponZ = v[WEAPON + 2];
        out.sink = v[SINK];
        out.lunge = v[LUNGE];
        out.shieldLift = v[SHIELD];
        out.draw = v[DRAW];
        out.nock = v[NOCK];
        out.release = v[RELEASE];
        out.rest = v[REST];
    }

    /** All joints at one moment. Whatever is not mentioned is at rest. */
    private static final class Key {
        final float at;
        final Ease ease;
        final float[] v = new float[CHANNELS];

        Key(float at, Ease ease) {
            this.at = at;
            this.ease = ease;
            v[REST] = 1.0f;
        }

        Key right(float x, float y, float z, float elbow) {
            return set(RIGHT, x, y, z, elbow);
        }

        Key left(float x, float y, float z, float elbow) {
            return set(LEFT, x, y, z, elbow);
        }

        Key chest(float x, float y, float z) {
            return set(CHEST, x, y, z);
        }

        Key weapon(float x, float y, float z) {
            return set(WEAPON, x, y, z);
        }

        Key body(float sink, float lunge) {
            return set(SINK, sink, lunge);
        }

        Key shield(float lift) {
            return set(SHIELD, lift);
        }

        Key draw(float draw, float nock) {
            return set(DRAW, draw, nock);
        }

        Key release(float release) {
            return set(RELEASE, release);
        }

        Key rest(float rest) {
            return set(REST, rest);
        }

        private Key set(int from, float... values) {
            System.arraycopy(values, 0, v, from, values.length);
            return this;
        }
    }
}
