package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

import static com.fluctlight.mc.client.legion.WarhorseGait.mix;
import static com.fluctlight.mc.client.legion.WarhorseGait.rad;
import static com.fluctlight.mc.client.legion.WarhorseGait.smooth;
import static com.fluctlight.mc.client.legion.WarhorseGait.wave;

/**
 * The white warhorse and its five pieces of armor. The hooves are led and the legs follow them, so that a hoof on the
 * ground stays there whatever the back does. The armor is a second tree with the same bones and a sheet of its own.
 */
public class WarhorseModel extends HierarchicalModel<WarhorseEntity> {
    /** The place on the saddle where the rider sits, from the middle of the horse. */
    private static final float SEAT_Y = 1.3f;
    private static final float SEAT_Z = 2.0f;
    /** Height of the upper half of the cloth before and behind the legs. */
    private static final float CLOTH = 5.6f;

    private final ModelPart root;
    private final ModelPart armor;
    private final Map<String, ModelPart> bones = new HashMap<>();
    private final Map<String, ModelPart> plates = new HashMap<>();
    private final WarhorseGait gait = new WarhorseGait();
    private SteedPose next = new SteedPose();

    // Of the leg solved last: angles against the ground, and the points that push the cloth away
    private final float[] knee = new float[2];
    private final float[] fetlock = new float[2];

    public WarhorseModel(ModelPart root) {
        this.root = root;
        this.armor = createArmorLayer().bakeRoot();
        WarhorseShape.find(root, WarhorseShape.BONES, bones);
        WarhorseShape.find(armor, WarhorseShape.BONES, plates);
        WarhorseShape.find(armor, WarhorseShape.CLOTH, plates);
    }

    /** The horse itself: {@code white_warhorse.png}. */
    public static LayerDefinition createBodyLayer() {
        return WarhorseSkin.layer(128, 128, WarhorseShape::flesh);
    }

    /** Plates, cloth, saddle and bridle: {@code white_warhorse_barding.png}. */
    public static LayerDefinition createArmorLayer() {
        return WarhorseSkin.layer(128, 128, WarhorseShape::armor);
    }

    /** Blocks covered by one stride at this speed (0 to 1). Whoever counts strides divides the way by this. */
    public static float strideLength(float speed) {
        return WarhorseGait.strideLength(speed);
    }

    /** How far the saddle is above its resting place, in pixels. */
    public static float seatLift(SteedPose p) {
        WarhorseGait g = new WarhorseGait().set(p);
        float y = SEAT_Y - WarhorseShape.BODY_Y;
        float z = SEAT_Z - WarhorseShape.BODY_Z;
        return y - (y * Mth.cos(g.pitch) - z * Mth.sin(g.pitch)) - g.down;
    }

    /** How far the saddle is behind its resting place, in pixels. */
    public static float seatShift(SteedPose p) {
        WarhorseGait g = new WarhorseGait().set(p);
        float y = SEAT_Y - WarhorseShape.BODY_Y;
        float z = SEAT_Z - WarhorseShape.BODY_Z;
        return y * Mth.sin(g.pitch) + z * Mth.cos(g.pitch) - z + g.back;
    }

    /** How the saddle leans, in radians, positive with the pommel down, as in {@code ModelPart.xRot}. */
    public static float seatPitch(SteedPose p) {
        return new WarhorseGait().set(p).pitch;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** Everything the horse wears, posed together with it. */
    public ModelPart armor() {
        return armor;
    }

    /** The pose for the next {@link #setupAnim}. */
    public void prepare(SteedPose p) {
        next = p;
    }

    @Override
    public void setupAnim(WarhorseEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        next.headYaw = netHeadYaw;
        next.headPitch = headPitch;
        pose(next);
    }

    /** Puts every bone where this pose wants it. */
    public void pose(SteedPose p) {
        bones.values().forEach(ModelPart::resetPose);
        plates.values().forEach(ModelPart::resetPose);
        gait.set(p);
        ModelPart body = bones.get("body");
        body.y += gait.down;
        body.z += gait.back;
        body.xRot = gait.pitch;
        body.zRot = gait.roll;
        body.yRot = gait.yaw;
        bones.get("fore").xRot = gait.foreBend;
        bones.get("hind").xRot = gait.hindBend;
        for (int side = 1; side >= -1; side -= 2) {
            foreleg(side, p);
            hindLeg(side, p);
        }
        neck(p);
        tail(p);
        for (WarhorseShape.Bone b : WarhorseShape.BONES) {
            plates.get(b.name()).copyFrom(bones.get(b.name()));
        }
        skirts(p);
        plates.get("stirrup_l").xRot = plates.get("stirrup_r").xRot = -gait.pitch * 0.7f;
        for (int side = 1; side >= -1; side -= 2) {
            rein(side, p);
        }
    }

    private void foreleg(int side, SteedPose p) {
        String s = side > 0 ? "_l" : "_r";
        gait.hoof(side > 0 ? WarhorseGait.FORE_LEFT : WarhorseGait.FORE_RIGHT, -10.4f, p);
        float toeY = gait.toeY;
        float toeZ = gait.toeZ;
        float tilt = gait.tilt;
        if (side < 0 && p.guardShare() > 0.0f) {
            // Paws the ground: up, forward, down and a long scrape back
            float t = p.ageInTicks / 34.0f;
            t -= (float) Math.floor(t);
            float still = (1.0f - gait.going) * (1.0f - p.rear) * p.guardShare();
            float lifted = smooth(t, 0.30f, 0.42f) * (1.0f - smooth(t, 0.56f, 0.66f));
            float forward = smooth(t, 0.36f, 0.60f) * (1.0f - smooth(t, 0.64f, 0.95f));
            toeY -= 5.0f * lifted * still;
            toeZ += (2.4f - 7.0f * forward) * still;
            tilt += rad(12.0f + 45.0f * lifted * (1.0f - forward)) * still;
        }
        ModelPart arm = bones.get("arm" + s);
        // The shoulder blade glides over the ribs with the leg
        float glide = Mth.clamp((toeZ + 2.4f - WarhorseShape.ARM_Z) * 0.28f, -2.4f, 2.4f) * gait.going;
        arm.z += glide;
        float jointY = WarhorseShape.ARM_Y;
        float jointZ = WarhorseShape.ARM_Z + glide;
        float parent = gait.pitch + gait.foreBend;
        float footY = toeY - (WarhorseShape.SOLE * Mth.cos(tilt) + WarhorseShape.TOE * Mth.sin(tilt));
        float footZ = toeZ - (WarhorseShape.SOLE * Mth.sin(tilt) - WarhorseShape.TOE * Mth.cos(tilt));
        float[] joint = inModel(jointY, jointZ, WarhorseShape.FORE_Y, WarhorseShape.FORE_Z, gait.foreBend);
        float a = WarhorseShape.ARM;
        float b = WarhorseShape.SHANK;
        float dy = footY - joint[0];
        float dz = footZ - joint[1];
        float d = Mth.clamp(Mth.sqrt(dy * dy + dz * dz), a - b + 0.4f, a + b - 0.005f);
        float aim = (float) Mth.atan2(dz, dy);
        float upper = aim - arc((a * a + d * d - b * b) / (2.0f * a * d));
        float lower = aim + arc((b * b + d * d - a * a) / (2.0f * b * d));
        if (p.rear > 0.0f) {
            // Strikes at the air, one foreleg after the other
            float beat = p.ageInTicks * 0.42f + (side > 0 ? 0.0f : 2.4f);
            float strike = 0.5f + 0.5f * Mth.sin(beat);
            float raised = parent + rad(-58.0f - 22.0f * strike);
            upper = mix(upper, raised, p.rear);
            lower = mix(lower, raised + rad(108.0f - 66.0f * strike), p.rear);
            tilt = mix(tilt, raised + rad(150.0f - 78.0f * strike), p.rear);
        }
        arm.xRot = upper - parent;
        bones.get("shank" + s).xRot = lower - upper;
        bones.get("forehoof" + s).xRot = tilt - lower;
        knee[0] = joint[0] + a * Mth.cos(upper);
        knee[1] = joint[1] + a * Mth.sin(upper);
        fetlock[0] = knee[0] + b * Mth.cos(lower);
        fetlock[1] = knee[1] + b * Mth.sin(lower);
        push("bib", s, WarhorseShape.BIB_Y, WarhorseShape.BIB_Z, WarhorseShape.FORE_Y, WarhorseShape.FORE_Z, gait.foreBend, joint, -1.0f, p);
    }

    private void hindLeg(int side, SteedPose p) {
        String s = side > 0 ? "_l" : "_r";
        gait.hoof(side > 0 ? WarhorseGait.HIND_LEFT : WarhorseGait.HIND_RIGHT, 8.3f, p);
        float toeY = gait.toeY;
        float toeZ = gait.toeZ - 1.0f * p.rear * side;
        float tilt = gait.tilt;
        float footY = toeY - (WarhorseShape.SOLE * Mth.cos(tilt) + WarhorseShape.TOE * Mth.sin(tilt));
        float footZ = toeZ - (WarhorseShape.SOLE * Mth.sin(tilt) - WarhorseShape.TOE * Mth.cos(tilt));
        float glide = Mth.clamp((toeZ + 2.4f - WarhorseShape.HIP_Z) * 0.12f, -1.2f, 1.2f) * gait.going;
        ModelPart thigh = bones.get("thigh" + s);
        thigh.z += glide;
        float parent = gait.pitch + gait.hindBend;
        float[] joint = inModel(WarhorseShape.HIP_Y, WarhorseShape.HIP_Z + glide, WarhorseShape.HIND_Y, WarhorseShape.HIND_Z, gait.hindBend);
        // Stifle and hock can only bend together: thigh and cannon stay parallel, as in a living horse, and count as one bone
        float turn = rad(WarhorseShape.CANNON_REST - WarhorseShape.THIGH_REST);
        float along = WarhorseShape.THIGH + WarhorseShape.CANNON * Mth.cos(turn);
        float across = WarhorseShape.CANNON * Mth.sin(turn);
        float e = Mth.sqrt(along * along + across * across);
        float skew = (float) Mth.atan2(across, along);
        float g = WarhorseShape.GASKIN;
        float dy = footY - joint[0];
        float dz = footZ - joint[1];
        float d = Mth.clamp(Mth.sqrt(dy * dy + dz * dz), e - g + 0.8f, e + g - 0.05f);
        float open = arc((d * d - e * e - g * g) / (2.0f * e * g));
        float upper = (float) Mth.atan2(dz, dy) - skew - (float) Mth.atan2(g * Mth.sin(open), e + g * Mth.cos(open));
        float middle = upper + skew + open;
        float lower = upper + turn;
        thigh.xRot = upper - parent;
        bones.get("gaskin" + s).xRot = middle - upper;
        bones.get("cannon" + s).xRot = lower - middle;
        bones.get("hindhoof" + s).xRot = tilt - lower;
        knee[0] = joint[0] + WarhorseShape.THIGH * Mth.cos(upper) + g * Mth.cos(middle);
        knee[1] = joint[1] + WarhorseShape.THIGH * Mth.sin(upper) + g * Mth.sin(middle);
        fetlock[0] = knee[0] + WarhorseShape.CANNON * Mth.cos(lower);
        fetlock[1] = knee[1] + WarhorseShape.CANNON * Mth.sin(lower);
        push("train", s, WarhorseShape.TRAIN_Y, WarhorseShape.TRAIN_Z, WarhorseShape.HIND_Y, WarhorseShape.HIND_Z, gait.hindBend, joint, 1.0f, p);
    }

    /** Where a point of the forehand or the croup is, once the trunk has moved. */
    private float[] inModel(float y, float z, float hingeY, float hingeZ, float bend) {
        float c = Mth.cos(bend);
        float s = Mth.sin(bend);
        float y1 = hingeY + (y - hingeY) * c - (z - hingeZ) * s - WarhorseShape.BODY_Y;
        float z1 = hingeZ + (y - hingeY) * s + (z - hingeZ) * c - WarhorseShape.BODY_Z;
        c = Mth.cos(gait.pitch);
        s = Mth.sin(gait.pitch);
        return new float[]{WarhorseShape.BODY_Y + y1 * c - z1 * s + gait.down, WarhorseShape.BODY_Z + y1 * s + z1 * c + gait.back};
    }

    /** Half a cloth in front of a foreleg or behind a hind leg: hangs down, unless the leg lifts it. */
    private void push(String cloth, String s, float y, float z, float hingeY, float hingeZ, float bend, float[] joint, float away, SteedPose p) {
        float[] hinge = inModel(y, z, hingeY, hingeZ, bend);
        float parent = gait.pitch + bend;
        float flutter = Mth.sin(p.ageInTicks * 0.21f + (s.equals("_l") ? 0.0f : 1.3f)) * (0.03f + 0.07f * p.speed);
        // The wind of the ride presses the front cloth to the chest and carries the rear one off
        float free = away < 0.0f ? -0.05f - 0.10f * gait.gallop * gait.going + flutter : 0.07f + 0.50f * p.speed * gait.going + flutter;
        float upper = lifted(hinge, joint, away, free);
        plates.get(cloth + s).xRot = upper - parent;
        // The lower half falls again, unless the shank carries it on
        hinge[0] += CLOTH * Mth.cos(upper);
        hinge[1] += CLOTH * Mth.sin(upper);
        plates.get(cloth + "_hem" + s).xRot = lifted(hinge, joint, away, mix(upper, free, 0.8f)) - upper;
    }

    /** How far a piece of cloth on this hinge must swing out to lie on the leg instead of in it. */
    private float lifted(float[] hinge, float[] joint, float away, float free) {
        float angle = free;
        for (int i = 1; i <= 8; i++) {
            boolean above = i <= 4;
            float[] from = above ? joint : knee;
            float[] to = above ? knee : fetlock;
            float t = above ? i / 4.0f : (i - 5) / 3.0f;
            float dy = to[0] - from[0];
            float dz = to[1] - from[1];
            // On the skin, not in the bone
            float thick = 3.0f / Mth.sqrt(dy * dy + dz * dz);
            float y = mix(from[0], to[0], t) - away * dz * thick - hinge[0];
            float z = mix(from[1], to[1], t) + away * dy * thick - hinge[1];
            float out = z * away;
            if (out <= 0.0f) {
                continue;
            }
            float far = Mth.sqrt(y * y + z * z);
            float reached = smooth(far, 1.0f, 3.0f) * (1.0f - smooth(far, CLOTH + 2.5f, CLOTH + 5.5f)) * smooth(y, -4.0f, -1.2f);
            float wanted = mix(free * away, Math.min(1.5f, (float) Mth.atan2(out, y)), reached);
            angle = away * Math.max(angle * away, wanted);
        }
        return angle;
    }

    private void neck(SteedPose p) {
        float going = gait.going;
        float gallop = gait.gallop * going;
        float guard = p.guardShare() * (1.0f - going) * (1.0f - p.rear);
        float calm = (1.0f - going) * (1.0f - p.rear) * (1.0f - guard);
        // Reaches out while the forelegs carry, comes up as the hind legs gather
        float pump = wave(gait.stride - 0.46f);
        float nod = wave(2.0f * gait.stride - 0.55f);
        float breath = Mth.sin(p.ageInTicks * 0.045f);
        float low = rad(17.0f + 7.0f * pump) * gallop + rad(2.5f * nod) * gait.walk * going - rad(3.0f) * gait.trot * going
                + rad(1.2f * breath) * calm + rad(46.0f) * guard - gait.pitch * (0.55f - 0.25f * p.rear);
        float high = rad(5.0f + 4.0f * pump) * gallop + rad(1.5f * nod) * gait.walk * going + rad(4.0f) * gait.trot * going
                + rad(9.0f) * p.rear + rad(8.0f) * guard;
        float face = -rad(20.0f + 5.0f * pump) * gallop - rad(2.0f * nod) * gait.walk * going + rad(1.5f * breath) * calm
                + rad(14.0f) * p.rear - rad(34.0f) * guard;
        float yaw = rad(Mth.clamp(p.headYaw, -65.0f, 65.0f));
        float pitch = rad(Mth.clamp(p.headPitch, -30.0f, 35.0f)) * (1.0f - 0.6f * gallop);
        if (guard > 0.0f) {
            yaw += rad(9.0f) * Mth.sin(p.ageInTicks * 0.07f) * guard;
        }
        ModelPart n0 = bones.get("neck_0");
        ModelPart n1 = bones.get("neck_1");
        ModelPart n2 = bones.get("neck_2");
        ModelPart head = bones.get("head");
        n0.xRot += low + pitch * 0.25f;
        n1.xRot += high * 0.5f + pitch * 0.15f;
        n2.xRot += high * 0.5f + pitch * 0.15f;
        head.xRot += face + pitch * 0.45f;
        n0.yRot = yaw * 0.28f;
        n1.yRot = yaw * 0.26f;
        n2.yRot = yaw * 0.22f;
        head.yRot = yaw * 0.24f;
        bones.get("jaw").xRot = rad(3.0f) * gallop + rad(16.0f) * p.rear * (0.6f + 0.4f * Mth.sin(p.ageInTicks * 0.3f));

        for (int side = 1; side >= -1; side -= 2) {
            ModelPart ear = bones.get(side > 0 ? "ear_l" : "ear_r");
            // A flick now and then, never both ears at once
            float when = p.ageInTicks * (side > 0 ? 0.023f : 0.031f) + (side > 0 ? 0.0f : 0.4f);
            when -= (float) Math.floor(when);
            float flick = Mth.sin(smooth(when, 0.0f, 0.18f) * Mth.PI * 2.0f) * calm;
            float laid = Math.max(guard, Math.max(p.rear, 0.55f * gallop));
            ear.xRot -= rad(48.0f) * laid - rad(14.0f) * flick;
            ear.yRot += rad(26.0f) * flick * side;
            ear.zRot += rad(6.0f) * laid * side;
        }
        for (int i = 0; i < 4; i++) {
            ModelPart mane = bones.get("mane_" + i);
            float ripple = Mth.sin(p.ageInTicks * (0.10f + 0.45f * gallop) - i * 1.1f);
            mane.zRot = ripple * rad(1.5f + 5.0f * gallop) - rad(5.0f) * gallop;
            mane.xRot += (rad(6.0f) + ripple * rad(3.0f)) * gallop * (i == 3 ? -1.0f : 1.0f);
        }
    }

    private void tail(SteedPose p) {
        float gallop = gait.gallop * gait.going;
        float trot = gait.trot * gait.going;
        float swish = Mth.sin(p.ageInTicks * 0.055f) + 0.5f * Mth.sin(p.ageInTicks * 0.137f + 1.0f);
        float beat = wave(gait.stride - 0.2f);
        bones.get("tail_0").xRot += rad(34.0f + 8.0f * beat) * gallop + rad(14.0f) * trot - gait.pitch * 0.85f + rad(34.0f) * p.rear;
        for (int i = 1; i < 4; i++) {
            ModelPart piece = bones.get("tail_" + i);
            float later = i * 0.8f;
            piece.xRot += rad(7.0f * wave(gait.stride - 0.2f - i * 0.13f) + (i == 1 ? 14.0f : 8.0f)) * gallop;
            piece.zRot = rad(4.0f) * Mth.sin(p.ageInTicks * 0.055f - later) * (1.0f - gallop) + rad(3.0f) * swish * (1.0f - gallop)
                    + rad(6.0f) * Mth.sin(p.ageInTicks * 0.35f - later) * gallop;
        }
        bones.get("tail_0").zRot = rad(4.0f) * swish;
    }

    private void skirts(SteedPose p) {
        float going = gait.going;
        float gallop = gait.gallop * going;
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "_l" : "_r";
            float other = side > 0 ? 0.0f : 0.5f;
            String[] names = {"skirt_f", "skirt_m", "skirt_h"};
            for (int i = 0; i < 3; i++) {
                ModelPart cloth = plates.get(names[i] + s);
                float step = wave(gait.stride - other - i * 0.18f) * going;
                float air = Mth.sin(p.ageInTicks * (0.07f + 0.30f * gallop) - i * 1.4f + other * 3.0f);
                float flare = rad(3.0f + 6.0f * gallop) * step + rad(1.2f + 3.0f * gallop) * air + rad(17.0f) * gallop + rad(4.0f) * gait.trot * going;
                cloth.zRot -= Math.max(-rad(7.0f), flare) * side - gait.roll * 0.8f;
                // Plumb while the horse is not: hangs straight in a rear, trails in a gallop
                cloth.xRot = -gait.pitch * 0.8f + rad(7.0f) * gallop + rad(2.5f) * step;
                if (i != 1) {
                    ModelPart hem = plates.get(names[i] + "_hem" + s);
                    hem.zRot = (rad(4.0f - 16.0f * gallop) + rad(3.0f + 9.0f * gallop) * wave(gait.stride - other - i * 0.18f - 0.15f) * going
                            - rad(1.0f + 3.0f * gallop) * Mth.sin(p.ageInTicks * (0.07f + 0.30f * gallop) - i * 1.4f + other * 3.0f - 0.9f)) * side;
                    hem.xRot = rad(5.0f) * gallop + rad(2.0f) * step;
                }
            }
        }
    }

    /** Two straps from the bit to the pommel, or to the hands of the rider, sagging in the middle. */
    private void rein(int side, SteedPose p) {
        String s = side > 0 ? "_l" : "_r";
        PoseStack stack = new PoseStack();
        for (String bone : new String[]{"fore", "neck_0", "neck_1", "neck_2", "head"}) {
            bones.get(bone).translateAndRotate(stack);
        }
        Matrix4f place = stack.last().pose();
        Vector3f bit = place.transformPosition(new Vector3f(2.6f * side, 1.2f, -7.6f).div(16.0f)).mul(16.0f);
        // Relative to the trunk, like the pivots of the straps
        Vector3f hand = p.ridden ? new Vector3f(1.0f * side, -10.4f, -4.2f) : new Vector3f(1.3f * side, -8.2f, -3.4f);
        Vector3f middle = new Vector3f(hand).lerp(bit, 0.45f);
        middle.y += p.ridden ? 0.9f : 1.6f;
        middle.x = side * Math.max(5.1f, Math.abs(middle.x));
        strap(plates.get("rein" + s), hand, middle);
        strap(plates.get("rein_far" + s), middle, bit);
    }

    private static void strap(ModelPart part, Vector3f from, Vector3f to) {
        float x = to.x - from.x;
        float y = to.y - from.y;
        float z = to.z - from.z;
        float flat = Mth.sqrt(x * x + z * z);
        part.setPos(from.x, from.y, from.z);
        part.yRot = (float) Mth.atan2(-x, -z);
        part.xRot = (float) Mth.atan2(y, flat);
        part.zScale = Mth.sqrt(flat * flat + y * y) / 8.0f;
    }

    private static float arc(float cosine) {
        return (float) Math.acos(Mth.clamp(cosine, -1.0f, 1.0f));
    }
}
