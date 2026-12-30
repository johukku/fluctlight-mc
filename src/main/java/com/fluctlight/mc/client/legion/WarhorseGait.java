package com.fluctlight.mc.client.legion;

/**
 * How a horse goes: when each hoof comes down, how long it stays, how high it swings, and what the trunk does
 * meanwhile. A hoof on the ground moves back exactly as fast as the horse moves on, so nothing slides. Angles in
 * radians, lengths in pixels, one stride is 1.
 */
final class WarhorseGait {
    static final int FORE_LEFT = 0;
    static final int FORE_RIGHT = 1;
    static final int HIND_LEFT = 2;
    static final int HIND_RIGHT = 3;

    private static final float WALK_STRIDE = 1.7f;
    private static final float TROT_STRIDE = 2.4f;
    private static final float GALLOP_STRIDE = 3.6f;
    /** From toe to heel. */
    private static final float HOOF = 3.8f;
    private static final float TAU = (float) (Math.PI * 2.0);

    // When each hoof comes down: four beats, then diagonal pairs, then hind, hind and fore, fore, and all four in the air
    private static final float[] WALK_FALL = {0.25f, 0.75f, 0.0f, 0.5f};
    private static final float[] TROT_FALL = {0.5f, 1.0f, 0.0f, 0.5f};
    private static final float[] GALLOP_FALL = {0.24f, 1.40f, 0.0f, 0.14f};

    /** Shares of the three gaits, and how much the horse is on its way at all. */
    float walk;
    float trot;
    float gallop;
    float going;
    float stride;

    /** The trunk against its resting place: down, back, nose down. */
    float down;
    float back;
    float pitch;
    /** The forehand and the croup bend against the trunk: nose down, tail up. */
    float foreBend;
    float hindBend;
    float roll;
    float yaw;

    /** The hoof asked for last: where its toe is in the whole model, and how far the sole is turned back. */
    float toeY;
    float toeZ;
    float tilt;
    /** 1 while it swings, 0 on the ground. */
    float air;

    static float strideLength(float speed) {
        float trotting = smooth(speed, 0.24f, 0.36f);
        float galloping = smooth(speed, 0.46f, 0.64f);
        return mix(mix(WALK_STRIDE, TROT_STRIDE, trotting), GALLOP_STRIDE, galloping);
    }

    WarhorseGait set(SteedPose p) {
        float trotting = smooth(p.speed, 0.24f, 0.36f);
        gallop = smooth(p.speed, 0.46f, 0.64f);
        trot = trotting * (1.0f - gallop);
        walk = (1.0f - trotting) * (1.0f - gallop);
        going = smooth(p.speed, 0.0f, 0.05f) * (1.0f - p.rear);
        stride = p.stride - (float) Math.floor(p.stride);
        trunk(p);
        return this;
    }

    private void trunk(SteedPose p) {
        float breath = (float) Math.sin(p.ageInTicks * 0.09f);
        float w = walk * going;
        float t = trot * going;
        float g = gallop * going;
        // Highest in the moments when no hoof, or only the stiff middle of a step, carries the horse
        down = 0.35f * going + 0.75f * g + 0.10f * breath * (1.0f - going)
                + 0.30f * w * wave(2.0f * stride - 0.35f)
                + 0.95f * t * wave(2.0f * (stride - 0.21f))
                - 1.60f * g * wave(stride - 0.84f);
        pitch = rad(0.8f) * w * wave(2.0f * stride - 0.1f) - rad(5.0f) * g * wave(stride - 0.06f);
        // Gathered in the air, stretched while the hind legs push
        foreBend = rad(3.0f) * g * wave(stride - 0.86f);
        hindBend = -rad(8.0f) * g * wave(stride - 0.90f) + rad(1.0f) * w * wave(2.0f * stride);
        roll = rad(1.1f) * w * wave(stride - 0.05f);
        yaw = rad(1.0f) * w * wave(stride - 0.3f);
        back = 0.0f;
        if (p.rear > 0.0f) {
            // Rises around its hips, which sink and come forward a little over the hocks
            float up = p.rear * (rad(-50.0f) + rad(3.0f) * (float) Math.sin(p.ageInTicks * 0.32f));
            float hipY = WarhorseShape.HIP_Y - WarhorseShape.BODY_Y;
            float hipZ = WarhorseShape.HIP_Z - WarhorseShape.BODY_Z;
            float c = (float) Math.cos(up);
            float s = (float) Math.sin(up);
            down += hipY - (hipY * c - hipZ * s) + 2.6f * p.rear;
            back += hipZ - (hipY * s + hipZ * c) - 0.5f * p.rear;
            pitch += up;
        }
    }

    /** Where a hoof is, for a horse that stands with this toe at the given place along its body. */
    void hoof(int leg, float standZ, SteedPose p) {
        boolean hind = leg >= HIND_LEFT;
        float fall = walk * WALK_FALL[leg] + trot * TROT_FALL[leg] + gallop * GALLOP_FALL[leg];
        float duty = walk * 0.58f + trot * 0.42f + gallop * 0.24f;
        float length = strideLength(p.speed) * 16.0f;
        float reach = duty * length;
        float lift = hind ? walk * 2.4f + trot * 4.2f + gallop * 6.0f : walk * 3.0f + trot * 5.4f + gallop * 6.8f;
        float fold = rad(hind ? walk * 42.0f + trot * 60.0f + gallop * 85.0f : walk * 55.0f + trot * 78.0f + gallop * 105.0f);
        float center = hind ? walk * 7.4f + trot * 7.0f + gallop * 4.6f : walk * -8.4f + trot * -9.5f + gallop * -11.0f;
        float u = stride - fall;
        u -= (float) Math.floor(u);
        float push = rad(38.0f);
        float y = 24.0f;
        float z;
        float turned;
        if (u < duty) {
            float s = u / duty;
            z = center - reach / 2.0f + reach * s;
            turned = push * smooth(s, 0.62f, 1.0f);
            air = 0.0f;
        } else {
            float s = (u - duty) / (1.0f - duty);
            // Leaves and meets the ground at the speed of the ground, folds high early and reaches out late
            float run = length * (1.0f - duty) * 0.62f;
            float s2 = s * s;
            float s3 = s2 * s;
            z = center + reach / 2.0f * (4.0f * s3 - 6.0f * s2 + 1.0f) + run * (2.0f * s3 - 3.0f * s2 + s);
            y -= lift * (float) Math.pow(Math.sin(Math.PI * Math.pow(s, 0.85f)), 1.25);
            turned = mix(push, fold, smooth(s, 0.0f, 0.32f));
            turned = mix(turned, -rad(14.0f), smooth(s, 0.40f, 0.86f));
            turned = mix(turned, 0.0f, smooth(s, 0.88f, 1.0f));
            air = 1.0f;
        }
        // At rest one hind leg takes its turn to be idle, on the tip of its hoof
        float idle = 0.0f;
        if (hind) {
            float turn = (float) Math.sin(p.ageInTicks * 0.011f) * (leg == HIND_LEFT ? 1.0f : -1.0f);
            idle = smooth(turn, 0.45f, 0.75f) * (1.0f - going) * (1.0f - p.rear) * (1.0f - p.guardShare());
        }
        toeY = mix(24.0f, y, going);
        // Coming down heel first, the heel is the lower end
        toeY -= HOOF * Math.max(0.0f, (float) -Math.sin(mix(0.0f, turned, going)));
        toeZ = mix(standZ - 1.2f * idle, z, going);
        tilt = mix(rad(34.0f) * idle, turned, going);
        air *= going;
    }

    /** From 1 through -1 and back while the argument grows by one. */
    static float wave(float t) {
        return (float) Math.cos(t * TAU);
    }

    static float smooth(float v, float from, float to) {
        float t = Math.max(0.0f, Math.min(1.0f, (v - from) / (to - from)));
        return t * t * (3.0f - 2.0f * t);
    }

    static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }
}
