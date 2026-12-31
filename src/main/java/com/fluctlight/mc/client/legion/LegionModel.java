package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.legion.WeaponPose;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The body of a soldier. The renderer fills in a {@link LegionPose}, and so can anyone who only has a picture in mind.
 *
 * <p>Feet and hands are put where they have to be, and knees and elbows follow: a sole stays on the ground while the
 * body moves over it, a left hand stays on the shaft that the right one moves. Weapons and shields are aimed in the
 * space of the whole body, so that a lance stands upright however the arm that holds it swings.
 */
public class LegionModel extends HierarchicalModel<RetainerEntity> {
    private static final float RAD = (float) Math.PI / 180.0f;
    private static final float TAU = (float) Math.PI * 2.0f;
    private static final float SOLE = 24.0f;
    /** Share of a stride that a foot is on the ground. */
    private static final float STANCE = 0.58f;
    /** How far a lifted visor is turned over the brow. */
    private static final float VISOR_LIFT = 1.22f;
    /** Heads are built in whole pixels and shown a little smaller: that makes a hero of a doll. */
    private static final float HEAD = 0.9f;
    /** The cup on the belt in which the foot of a great banner rests, from the hips. */
    private static final Vector3f SLING = new Vector3f(-2.9f, 0.4f, -4.6f);
    /** Where the pole is held, from its foot upward. */
    private static final float LOWER_GRIP = 5.5f;
    private static final float UPPER_GRIP = 11.0f;
    private static final int[] SKINS = {0xFFFFE9DC, 0xFFF7D9C4, 0xFFE6BE9E, 0xFFCB9A74, 0xFFA57450, 0xFF7C5238};
    private static final int[] HAIRS = {0xFFF1E3C2, 0xFFD9B877, 0xFFA8713F, 0xFF6A4227, 0xFF3A2A24, 0xFFC9CCD6, 0xFF9E4A2C, 0xFF24222C};

    private final ModelPart root;
    private final ModelPart hips;
    private final ModelPart chest;
    private final ModelPart head;
    private final ModelPart visor;
    private final ModelPart slit;
    private final ModelPart crest;
    private final ModelPart tabard;
    private final ModelPart tabard2;
    private final ModelPart tassetBack;
    private final Side right;
    private final Side left;
    private final ModelPart[] cloak = new ModelPart[5];
    private final HemStitch hem;
    private final List<ModelPart> faces = new ArrayList<>();
    private final List<ModelPart> hairs = new ArrayList<>();

    private final ModelPart weapon;
    private final ModelPart sword;
    private final ModelPart stub;
    private final ModelPart arrow;
    private final ModelPart bolt;
    private final ModelPart weaponString;
    private final ModelPart weaponLantern;
    private final ModelPart shield;
    private final ModelPart bow;
    private final ModelPart limbUpper;
    private final ModelPart limbLower;
    private final ModelPart stringUpper;
    private final ModelPart stringLower;
    private final ModelPart scabbard;
    private final ModelPart hilt;
    private final ModelPart slung;

    private final WeaponPose.Joints joints = new WeaponPose.Joints();
    private LegionPose prepared;
    private int face = -1;
    private int hair = -1;
    private int skinTint = -1;
    private int hairTint = -1;

    // Where the hips and the chest are while a pose is being made, in the space of the whole body
    private final Quaternionf hipsTurn = new Quaternionf();
    private final Quaternionf chestTurn = new Quaternionf();
    private final Vector3f hipsAt = new Vector3f();

    // The foot of the great banner, and how its pole is turned, in the same space
    private final Vector3f bannerAt = new Vector3f();
    private final Quaternionf bannerTurn = new Quaternionf();
    private final BannerPose bannerPose = new BannerPose();

    /** One arm and one leg. */
    private static final class Side {
        /** -1 for the right side, 1 for the left one. */
        final int sign;
        final ModelPart arm;
        final ModelPart forearm;
        final ModelPart hand;
        final ModelPart pauldron;
        final ModelPart thigh;
        final ModelPart shin;
        final ModelPart foot;
        final ModelPart tasset;

        Side(ModelPart hips, ModelPart chest, int sign) {
            this.sign = sign;
            String s = sign < 0 ? "_r" : "_l";
            arm = child(chest, "arm" + s);
            forearm = child(arm, "forearm" + s);
            hand = child(forearm, "hand" + s);
            pauldron = child(chest, "pauldron" + s);
            thigh = child(hips, "thigh" + s);
            shin = child(thigh, "shin" + s);
            foot = child(shin, "foot" + s);
            tasset = child(hips, "tasset" + s);
        }
    }

    /** Angles of an arm: shoulder and elbow. */
    private static final class Arm {
        float x;
        float y;
        float z;
        float elbow;

        void set(float x, float y, float z, float elbow) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.elbow = elbow;
        }

        void toward(Arm other, float share) {
            x += (other.x - x) * share;
            y += (other.y - y) * share;
            z += (other.z - z) * share;
            elbow += (other.elbow - elbow) * share;
        }

        void apply(Side side) {
            side.arm.setRotation(x, y, z);
            side.forearm.xRot = elbow;
        }
    }

    /** Where a weapon points: up and down, to the side, and turned about itself. */
    private static final class Aim {
        float pitch;
        float yaw;
        float roll;

        void set(float pitch, float yaw, float roll) {
            this.pitch = pitch;
            this.yaw = yaw;
            this.roll = roll;
        }

        void toward(float pitch, float yaw, float roll, float share) {
            this.pitch += (pitch - this.pitch) * share;
            this.yaw += (yaw - this.yaw) * share;
            this.roll += (roll - this.roll) * share;
        }

        Quaternionf turn() {
            return new Quaternionf().rotationYXZ(yaw, pitch, roll);
        }
    }

    public LegionModel(ModelPart root) {
        this.root = root;
        hips = child(root, "hips");
        chest = child(hips, "chest");
        head = child(chest, "head");
        visor = child(head, "visor");
        slit = child(visor, "slit");
        crest = child(head, "crest");
        tabard = child(hips, "tabard");
        tabard2 = child(tabard, "tabard_2");
        tassetBack = child(hips, "tasset_b");
        right = new Side(hips, chest, -1);
        left = new Side(hips, chest, 1);
        ModelPart above = chest;
        for (int i = 0; i < cloak.length; i++) {
            above = child(above, "cloak_" + i);
            cloak[i] = above;
        }
        // Whoever has no cloak has the cloth in front mended
        HemStitch behind = new HemStitch(new ModelPart[]{root, hips, chest}, cloak);
        hem = behind.isEmpty() ? new HemStitch(new ModelPart[]{root, hips}, tabard, tabard2) : behind;
        while (head.hasChild("face_" + faces.size())) {
            faces.add(head.getChild("face_" + faces.size()));
        }
        while (head.hasChild("hair_" + hairs.size())) {
            hairs.add(head.getChild("hair_" + hairs.size()));
        }
        weapon = child(right.hand, "weapon");
        sword = child(right.hand, "sword");
        stub = child(right.hand, "stub");
        arrow = child(right.hand, "arrow");
        bolt = child(weapon, "bolt");
        weaponString = child(weapon, "string");
        weaponLantern = child(weapon, "lantern");
        shield = child(left.hand, "shield");
        bow = child(left.hand, "bow");
        limbUpper = child(bow, "limb_u");
        limbLower = child(bow, "limb_l");
        stringUpper = child(bow, "string_u");
        stringLower = child(bow, "string_l");
        scabbard = child(hips, "scabbard");
        hilt = child(scabbard, "hilt");
        slung = child(chest, "slung");
    }

    public static LayerDefinition createBodyLayer(LegionClass c) {
        return createBodyLayer(c, c.nation());
    }

    /** For those that both armies have, the one that serves this nation. */
    public static LayerDefinition createBodyLayer(LegionClass c, NationId homeland) {
        MeshDefinition mesh = new MeshDefinition();
        Map<String, PartDefinition> bones = LegionRig.build(mesh);
        SkinAtlas skin = new SkinAtlas(128, 128);
        if (homeland == NationId.CANDELIS) {
            CandelisKit.dress(c, bones, skin);
        } else {
            OrdvargKit.dress(c, bones, skin);
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** That part, or one that nobody sees if this kit has none. */
    private static ModelPart child(ModelPart parent, String name) {
        return parent.hasChild(name) ? parent.getChild(name) : new ModelPart(List.of(), Map.of());
    }

    // ---- The pose -------------------------------------------------------------------------------------

    /** Puts every bone where this pose wants it. */
    public void pose(LegionPose p) {
        root.getAllParts().forEach(ModelPart::resetPose);
        boolean carrying = p.banner != NationId.NONE;
        WeaponBeat beat = carrying || p.beat != WeaponBeat.HALBERD_BRACE && p.beat.isOver((long) p.beatAge) ? WeaponBeat.NONE : p.beat;
        float brace = carrying ? 0.0f : p.brace;
        if (beat == WeaponBeat.HALBERD_BRACE) {
            brace = Math.max(brace, clamp01(p.beatAge / beat.duration()));
        }
        if (beat == WeaponBeat.HALBERD_BRACE || beat == WeaponBeat.NONE && brace > 0.0f) {
            WeaponPose.sample(WeaponBeat.HALBERD_BRACE, brace * WeaponBeat.HALBERD_BRACE.duration(), joints);
        } else {
            WeaponPose.sample(beat, p.beatAge, joints);
        }
        float low = carrying ? smooth(p.bannerLift / 90.0f) : 0.0f;
        float knee = p.riding ? 0.0f : Math.max(p.kneel, low);
        if (knee > 0.0f) {
            joints.sink += 5.6f * knee;
            joints.chestX += 0.62f * knee;
        }
        if (carrying) {
            joints.chestY += 0.30f * (1.0f - low); // the left shoulder comes forward, or its hand would not get there
        }
        boolean sideArm = holdsSidearm(p, beat);
        float walk = p.riding ? 0.0f : clamp01(p.limbSwingAmount * 1.6f);
        float stride = p.limbSwing * 0.6662f / TAU;
        float phase = (p.individual & 255) * 0.37f;
        float breath = Mth.sin(p.ageInTicks * 0.072f + phase);

        trunk(p, walk, stride, phase, breath);
        if (p.riding) {
            straddle(p);
        } else {
            step(right, p, walk, stride);
            step(left, p, walk, stride + 0.5f);
        }
        arms(p, beat, brace, sideArm, walk, stride, breath);
        head.yRot = p.headYaw * RAD - chest.yRot - hips.yRot + 0.03f * Mth.sin(p.ageInTicks * 0.023f + phase);
        head.xRot = p.headPitch * RAD - (chest.xRot + hips.xRot) * 0.85f;
        head.zRot = -chest.zRot * 0.6f;
        head.xScale = head.yScale = head.zScale = HEAD;
        visor.xRot = -(1.0f - p.visor) * VISOR_LIFT;
        plates(p);
        scabbard.xRot += 0.72f * knee; // its end would be in the ground
        cloth(p, walk);
        show(p, beat, sideArm);
    }

    private void trunk(LegionPose p, float walk, float stride, float phase, float breath) {
        float cos = Mth.cos(stride * TAU);
        float sin = Mth.sin(stride * TAU);
        boolean heavy = p.homeland == NationId.ORDVARG;
        if (p.riding) {
            // Forward over the withers when it gets fast; the back swallows what the saddle does
            hips.y -= p.bounce;
            hips.z += p.seatBack;
            hips.xRot = -0.05f + 0.14f * p.haste + 0.45f * p.seatPitch;
            chest.xRot = 0.03f + 0.26f * p.haste - 0.35f * p.seatPitch + 0.03f * p.bounce + joints.chestX;
            chest.yRot = joints.chestY - 0.10f * p.couch;
            chest.zRot = joints.chestZ;
        } else {
            float guard = shieldUp(p);
            float idle = 1.0f - walk;
            hips.y += walk * (0.95f + (heavy ? 0.65f : 0.45f) * Mth.cos(stride * 2.0f * TAU)) + 0.25f + joints.sink + guard * 1.2f;
            hips.z -= joints.lunge;
            hips.x += -(heavy ? 0.75f : 0.5f) * walk * sin + 0.35f * idle * Mth.sin(p.ageInTicks * 0.017f + phase);
            hips.yRot = -0.12f * walk * cos;
            hips.zRot = (heavy ? 0.045f : 0.03f) * walk * sin;
            hips.xRot = 0.05f * walk;
            chest.xRot = 0.07f * walk * walk + 0.013f * breath + guard * 0.10f + joints.chestX;
            chest.yRot = 0.24f * walk * cos + joints.chestY;
            chest.zRot = -hips.zRot * 1.3f + joints.chestZ;
        }
        hipsAt.set(hips.x, hips.y, hips.z);
        hipsTurn.rotationZYX(hips.zRot, hips.yRot, hips.xRot);
        chestTurn.set(hipsTurn).mul(new Quaternionf().rotationZYX(chest.zRot, chest.yRot, chest.xRot));
    }

    /** One leg on foot: the sole goes back with the ground, is lifted heel first, and comes down on the heel. */
    private void step(Side side, LegionPose p, float walk, float stride) {
        float u = stride - Mth.floor(stride);
        float reach = 6.6f * walk;
        float z;
        float lift = 0.0f;
        float tilt;
        if (u < STANCE) {
            float s = u / STANCE;
            z = -reach + 2.0f * reach * s;
            float heel = Math.max(0.0f, (s - 0.72f) / 0.28f);
            float strike = Math.max(0.0f, 1.0f - s / 0.18f);
            tilt = 0.62f * heel * heel - 0.30f * strike;
        } else {
            float s = (u - STANCE) / (1.0f - STANCE);
            z = reach - 2.0f * reach * smooth(s);
            lift = (1.3f + 2.4f * walk) * Mth.sin((float) Math.PI * Math.min(1.0f, s * 1.08f)) * walk;
            tilt = 0.62f * (1.0f - smooth(Math.min(1.0f, s * 1.6f))) - 0.30f * smooth(s);
        }
        tilt *= walk;
        lift += Math.max(0.0f, tilt) * 4.2f + Math.max(0.0f, -tilt) * 1.4f;
        float still = 1.0f - walk;
        float spread = joints.sink * 0.75f + shieldUp(p) * 1.6f;
        float standZ = side.sign < 0 ? 0.7f * still + spread * 1.1f - joints.lunge * 0.05f : -0.7f * still - spread * 0.9f - joints.lunge * 1.55f;
        float x = side.sign * (2.25f + 0.35f * still + joints.sink * 0.12f) + hips.x * 0.35f * walk;
        // The rear heel leaves the ground when the body goes down over it
        float kneel = side.sign < 0 ? clamp01((joints.sink - 2.0f) / 2.0f) : 0.0f;
        tilt += kneel * 0.75f;
        lift += kneel * 3.4f;
        Vector3f to = new Vector3f(x, SOLE - LegionRig.ANKLE - lift, z + standZ);
        Vector3f hip = hipsTurn.transform(new Vector3f(side.thigh.x, side.thigh.y, side.thigh.z)).add(hipsAt);
        Quaternionf back = new Quaternionf(hipsTurn).conjugate();
        Vector3f way = back.transform(to.sub(hip));
        Vector3f knee = back.transform(new Vector3f(side.sign * (0.12f + 0.06f * still), 0.0f, -1.0f));
        Arm leg = bend(way, LegionRig.THIGH, LegionRig.SHIN - LegionRig.ANKLE, 1, knee);
        side.thigh.setRotation(leg.x, leg.y, leg.z);
        side.shin.xRot = leg.elbow;
        aimFoot(side, tilt, -side.sign * (0.10f + 0.12f * still));
    }

    /** Hips open around a broad back, feet in the stirrups, the heel a little lower than the toes. */
    private void straddle(LegionPose p) {
        Quaternionf back = new Quaternionf(hipsTurn).conjugate();
        for (Side side : new Side[]{right, left}) {
            // The stirrups hang from the horse, so they go where the saddle goes
            Vector3f to = new Vector3f(side.sign * 6.9f, 4.9f, -1.2f).rotateX(p.seatPitch)
                    .add(new Vector3f(side.sign * 1.2f, 4.8f + 0.2f * p.bounce, 1.4f + 1.6f * p.haste).rotateX(p.seatPitch * 0.3f)).add(hipsAt);
            Vector3f hip = hipsTurn.transform(new Vector3f(side.thigh.x, side.thigh.y, side.thigh.z)).add(hipsAt);
            Arm leg = bend(back.transform(to.sub(hip)), LegionRig.THIGH, LegionRig.SHIN - LegionRig.ANKLE, 1, back.transform(new Vector3f(side.sign * 0.45f, 0.0f, -1.0f)));
            side.thigh.setRotation(leg.x, leg.y, leg.z);
            side.shin.xRot = leg.elbow;
            aimFoot(side, -0.16f, -side.sign * 0.22f);
        }
    }

    private void aimFoot(Side side, float pitch, float yaw) {
        Quaternionf leg = new Quaternionf(hipsTurn)
                .mul(new Quaternionf().rotationZYX(side.thigh.zRot, side.thigh.yRot, side.thigh.xRot))
                .rotateX(side.shin.xRot);
        turnTo(side.foot, leg, new Quaternionf().rotationYXZ(yaw, pitch, 0.0f));
    }

    // ---- Arms and what they hold ----------------------------------------------------------------------

    private static float shieldUp(LegionPose p) {
        return p.legionClass.carriesShield() && p.banner == NationId.NONE ? p.shield : 0.0f;
    }

    /** Both hands on the pole, its foot in the sling, and the sling on the belt: on foot and in the saddle alike. */
    private void carryBanner(LegionPose p, float walk, float swing, float breath) {
        float low = smooth(p.bannerLift / 90.0f);
        Vector3f sling = hipsTurn.transform(new Vector3f(SLING)).add(hipsAt);
        // From the ground it comes up beside the right knee, foot first
        Vector3f below = p.riding ? new Vector3f(sling).add(-3.0f, 1.0f, 1.0f) : new Vector3f(-6.4f, SOLE - 5.6f, 1.2f);
        bannerAt.set(sling).lerp(below, low);
        float ahead = p.bannerLift * RAD + (0.05f + 0.03f * walk + 0.006f * breath + 0.05f * p.haste) * (1.0f - low);
        bannerTurn.rotationZ((-0.055f + 0.02f * swing) * (1.0f - low)).rotateX(ahead);
        Vector3f lower = bannerTurn.transform(new Vector3f(0.0f, -LOWER_GRIP, 0.0f)).add(bannerAt);
        Vector3f upper = bannerTurn.transform(new Vector3f(0.0f, -UPPER_GRIP, 0.0f)).add(bannerAt);
        reach(right, lower, new Vector3f(-0.9f, 0.35f, 0.5f)).apply(right);
        reach(left, upper, new Vector3f(0.7f, 0.8f, 0.1f)).apply(left);
        // Fists around the pole and not beside it
        turnTo(right.hand, handFrame(right), new Quaternionf(bannerTurn).rotateX(-(float) Math.PI / 2.0f + 0.5f));
        turnTo(left.hand, handFrame(left), new Quaternionf(bannerTurn).rotateX(-(float) Math.PI / 2.0f + 0.5f));
    }

    /** From the space of the whole body to the foot of the banner that this soldier holds. */
    public void toBanner(PoseStack poses) {
        poses.translate(bannerAt.x / 16.0f, bannerAt.y / 16.0f, bannerAt.z / 16.0f);
        poses.mulPose(bannerTurn);
    }

    /** What the cloth of that banner does. Whatever blows into the cloak from the front blows into it as well. */
    public BannerPose bannerPose(LegionPose p) {
        BannerPose b = bannerPose;
        b.nation = p.banner;
        b.time = p.windTime;
        b.place = p.windPlace;
        b.push = p.cloak == null ? p.haste : clamp01((p.cloak.pitch(1, p.partialTick) + p.cloak.pitch(0, p.partialTick) - 0.25f) * 0.9f);
        b.rush = 0.0f;
        b.lying = 0.0f;
        b.hang = BannerPose.hang(p.bannerLift * RAD, SOLE - bannerAt.y + (p.riding ? 16.0f : 0.0f));
        return b;
    }

    private void arms(LegionPose p, WeaponBeat beat, float brace, boolean sideArm, float walk, float stride, float breath) {
        if (p.banner != NationId.NONE) {
            carryBanner(p, walk, Mth.cos(stride * TAU) * walk, breath);
            return;
        }
        LegionClass c = p.legionClass;
        float rest = joints.rest;
        float swing = Mth.cos(stride * TAU) * walk;
        Arm r = new Arm();
        Arm l = new Arm();
        Aim w = new Aim();
        Aim s = new Aim();
        // Hanging at ease
        r.set(0.04f + 0.62f * swing, 0.0f, 0.10f + 0.012f * breath, -0.22f - 0.38f * walk + 0.16f * swing);
        l.set(0.04f - 0.62f * swing, 0.0f, -0.10f - 0.012f * breath, -0.22f - 0.38f * walk - 0.16f * swing);
        w.set(0.7f, 0.1f, 0.0f);
        boolean shieldArm = c.carriesShield();
        boolean bothHands = false;
        float leftGrip = 0.0f;

        if (c == LegionClass.LAMPBEARER_LANCER) {
            if (sideArm) {
                r.set(-0.42f + 0.18f * swing, 0.12f, 0.24f, -1.05f);
                w.set(-1.12f + 0.05f * breath, 0.22f, 0.0f);
            } else {
                holdUpright(r, w, p, walk, swing, breath);
            }
            if (p.riding) {
                // The reins end here: low over the pommel, wherever that is now
                Vector3f fist = new Vector3f(1.0f, -3.6f, -6.3f).rotateX(p.seatPitch).add(hipsAt);
                l = reach(left, fist, new Vector3f(0.75f, 0.6f, 0.5f));
            } else {
                Arm onHilt = reach(left, new Vector3f(6.6f + hips.x, hips.y - 2.4f, -2.6f), new Vector3f(0.7f, 0.0f, 0.9f));
                l.toward(onHilt, 1.0f - 0.85f * walk);
            }
        } else if (c == LegionClass.IRONGATE_HALBERDIER) {
            holdUpright(r, w, p, walk, swing, breath);
            bothHands = true;
            leftGrip = 9.0f;
        } else if (c == LegionClass.VIGIL_SHIELD || c == LegionClass.STANDARD_BEARER) {
            r.set(0.12f + 0.40f * swing, 0.0f, 0.20f, -0.42f - 0.2f * walk);
            w.set(0.54f + 0.08f * swing, 0.14f, 0.0f);
            r.x -= 0.25f * p.shield;
            r.elbow -= 0.65f * p.shield;
            w.toward(-0.75f, 0.12f, 0.0f, p.shield);
        } else if (c == LegionClass.OBSIDIAN_VANGUARD) {
            r.set(0.30f + 0.22f * swing, 0.0f, 0.16f, -1.12f);
            w.set(-0.12f, 0.0f, 0.0f);
        } else if (c == LegionClass.OBSIDIAN_CLEAVER) {
            r = reach(right, new Vector3f(-5.6f + hips.x, hips.y - 5.6f + 0.25f * breath, hips.z - 5.6f + swing * 0.5f), new Vector3f(-0.8f, 0.7f, 0.2f));
            w.set(-2.32f + 0.02f * breath, -0.05f, 0.0f);
            bothHands = true;
            leftGrip = -3.6f;
        } else if (c == LegionClass.SILENT_VOLLEY) {
            if (sideArm) {
                r.set(0.30f, 0.0f, 0.16f, -1.12f);
                w.set(-0.12f, 0.0f, 0.0f);
            } else {
                r = reach(right, new Vector3f(-3.9f + hips.x, hips.y - 3.4f + 0.2f * breath, hips.z - 4.6f), new Vector3f(-0.8f, 0.5f, 0.4f));
                w.set(-0.62f, -0.62f + 0.05f * swing, 0.0f);
                bothHands = true;
                leftGrip = 6.0f;
            }
        } else if (c == LegionClass.BELL_ARCHER) {
            l.set(-0.12f - 0.25f * swing, 0.0f, -0.16f, -0.42f);
            if (sideArm) {
                r.set(-0.30f + 0.18f * swing, 0.0f, 0.18f, -0.9f);
                w.set(-0.7f, 0.1f, 0.0f);
            }
        }
        s.set(0.30f, -0.25f, 0.0f);

        // What the beat does comes on top
        if (p.riding && beat == WeaponBeat.LONGSWORD_SLASH) {
            joints.weaponY += 0.55f * (1.0f - rest); // past the horse's neck, not through it
        }
        r.set(r.x * rest + joints.rightArmX, r.y * rest + joints.rightArmY, r.z * rest + joints.rightArmZ, r.elbow * rest + joints.rightElbow);
        float reins = p.riding && beat.isSweep() ? 1.0f : rest; // the left hand has the horse, whatever the right one does
        l.set(l.x * reins + joints.leftArmX, l.y * reins + joints.leftArmY, l.z * reins + joints.leftArmZ, l.elbow * reins + joints.leftElbow);
        w.set(w.pitch * rest + joints.weaponX, w.yaw * rest + joints.weaponY, w.roll * rest + joints.weaponZ);

        if (shieldArm && !p.unarmed) {
            holdShield(l, s, p, walk, swing, breath);
        }
        if (c == LegionClass.BELL_ARCHER && beat == WeaponBeat.BOW_SHOT) {
            drawBow(p, r, l, s, 1.0f - rest);
        }
        if (beat == WeaponBeat.SWORD_DRAW) {
            // Whatever the horse does, the hand finds the hilt
            Vector3f at = hipsTurn.transform(new Vector3f(scabbard.x - 0.3f, scabbard.y - 2.0f, scabbard.z - 1.6f)).add(hipsAt);
            r.toward(reach(right, at, new Vector3f(-0.6f, 0.7f, -0.2f)), smooth(1.4f - Math.abs(p.beatAge - WeaponPose.GRASP) / 1.1f));
        }
        if (p.unarmed && p.kneel > 0.0f) {
            // Both hands go down to what lies there
            r.toward(reach(right, new Vector3f(-3.4f, SOLE - 6.0f, hips.z - 7.5f), new Vector3f(-0.8f, 0.3f, 0.6f)), p.kneel);
            l.toward(reach(left, new Vector3f(1.8f, SOLE - 6.0f, hips.z - 9.0f), new Vector3f(0.8f, 0.3f, 0.6f)), p.kneel);
        }
        r.apply(right);
        Quaternionf aim = w.turn();
        turnTo(right.hand, handFrame(right), aim);
        if (bothHands && !p.unarmed) {
            float held = c == LegionClass.IRONGATE_HALBERDIER ? Math.max(1.0f - rest, brace) : 1.0f;
            Vector3f grip = aim.transform(new Vector3f(0.0f, 0.0f, -leftGrip)).add(handAt(right));
            l.toward(reach(left, grip, new Vector3f(0.7f, 0.8f, 0.2f)), smooth(held));
        }
        l.apply(left);
        if (shieldArm || c == LegionClass.BELL_ARCHER) {
            turnTo(left.hand, handFrame(left), s.turn());
        } else if (bothHands) {
            left.hand.xRot = 0.0f;
        }
        strings();
        if (weapon.hasChild("lantern")) {
            // A lamp hangs down, whatever the shaft does
            Quaternionf shaft = new Quaternionf(aim).mul(new Quaternionf().rotationZYX(weapon.zRot, weapon.yRot, weapon.xRot));
            turnTo(weaponLantern, shaft, new Quaternionf().rotationZYX(0.08f * swing, 0.0f, 0.05f * breath + 0.35f * p.couch));
        }
    }

    /** A long shaft: its butt on the ground, or beside the stirrup, or the whole of it under the arm. */
    private void holdUpright(Arm r, Aim w, LegionPose p, float walk, float swing, float breath) {
        if (p.riding) {
            Arm up = reach(right, new Vector3f(-9.6f, hips.y - 1.2f, -4.4f), new Vector3f(-0.8f, 0.3f, 0.8f));
            r.set(up.x, up.y, up.z, up.elbow);
            w.set(-1.53f + 0.03f * p.bounce, 0.30f, 0.0f);
            float c = smooth(p.couch);
            Arm under = new Arm();
            under.set(0.42f - 0.03f * p.bounce, 0.0f, 0.20f, -1.72f);
            r.toward(under, c);
            // The hand gives way to the stride, so that the point stays at the chest of a man on foot
            w.toward(0.078f + 0.0235f * p.bounce, -0.09f, 0.0f, c);
            return;
        }
        float lifted = walk * (1.8f + 0.5f * swing);
        Arm up = reach(right, new Vector3f(-8.8f, SOLE - LegionRig.SHAFT_BUTT - lifted, -3.4f + swing), new Vector3f(-0.8f, 0.3f, 0.8f));
        r.set(up.x, up.y, up.z, up.elbow);
        w.set(-1.55f + 0.07f * walk + 0.05f * swing + 0.004f * breath, 0.10f, 0.0f);
        if (p.couch > 0.0f) {
            float c = smooth(p.couch);
            Arm under = new Arm();
            under.set(0.42f + 0.05f * swing, 0.0f, 0.20f, -1.80f);
            r.toward(under, c);
            w.toward(-0.02f, -0.09f, 0.0f, c);
        }
    }

    /** The shield is where it should be, and the arm goes there. */
    private void holdShield(Arm l, Aim s, LegionPose p, float walk, float swing, float breath) {
        boolean tower = p.legionClass == LegionClass.OBSIDIAN_VANGUARD;
        float up = p.shield;
        float ground = SOLE - LegionRig.SHIELD_FOOT;
        Vector3f low = tower ? new Vector3f(6.4f, ground - 1.6f * walk, -4.6f - 0.4f * swing) : new Vector3f(7.4f, 9.2f - 0.4f * swing + 0.1f * breath, -2.6f - 1.1f * swing);
        Vector3f high = tower ? new Vector3f(2.8f, ground, -7.4f) : new Vector3f(3.6f, 5.8f, -7.2f);
        Vector3f at = low.lerp(high, smooth(up)).add(0.0f, -joints.shieldLift, -joints.lunge * (0.7f + 0.3f * up));
        l.set(0.0f, 0.0f, 0.0f, 0.0f);
        l.toward(reach(left, at, new Vector3f(0.5f, 0.5f, 0.9f)), 1.0f);
        s.set(tower ? 0.03f : 0.05f, tower ? -0.42f : -0.95f, 0.0f);
        s.toward(-0.03f, tower ? -0.02f : -0.14f, 0.0f, smooth(up));
        s.pitch += joints.shieldLift * 0.02f;
    }

    /** The left hand goes out to where the eyes look, the right one brings the string to the cheek. */
    private void drawBow(LegionPose p, Arm r, Arm l, Aim s, float raised) {
        float pitch = p.headPitch * RAD;
        float yaw = p.headYaw * RAD;
        Quaternionf look = new Quaternionf().rotationYXZ(yaw, pitch, 0.0f);
        Vector3f eye = new Vector3f(0.6f, -2.0f + joints.sink, 0.0f);
        Vector3f bowAt = look.transform(new Vector3f(1.4f, 1.4f, -14.6f)).add(eye);
        l.toward(reach(left, bowAt, new Vector3f(0.8f, 0.5f, 0.0f)), raised);
        s.toward(pitch, yaw, -0.16f, raised);
        float draw = joints.draw;
        Vector3f nock = look.transform(new Vector3f(1.2f - 1.4f * draw, 1.4f - 0.2f * draw, -11.4f + 8.4f * draw - 2.0f * joints.release)).add(eye);
        float onString = joints.nock;
        if (onString > 0.0f) {
            r.toward(reach(right, nock, new Vector3f(-0.9f, -0.15f, 0.7f)), onString);
        }
    }

    /** The limbs of a bow give way, and its strings go to the fingers that hold them. */
    private void strings() {
        float half = Math.abs(stringUpper.y);
        if (half <= 0.0f) {
            return;
        }
        float give = 0.20f * joints.draw;
        flex(limbUpper, stringUpper, -give);
        flex(limbLower, stringLower, give);
        float angle = (float) Math.atan2(joints.draw * 8.4f - (stringUpper.z - stringUpper.getInitialPose().z), Math.abs(stringUpper.y));
        stringUpper.xRot = angle;
        stringLower.xRot = -angle;
        stringUpper.yScale = stringLower.yScale = Math.abs(stringUpper.y) / half / Mth.cos(angle);
    }

    private static void flex(ModelPart limb, ModelPart string, float by) {
        limb.xRot += by;
        Vector3f tip = new Vector3f(0.0f, string.y - limb.y, string.z - limb.z).rotateX(by);
        string.setPos(string.x, limb.y + tip.y, limb.z + tip.z);
    }

    private boolean holdsSidearm(LegionPose p, WeaponBeat beat) {
        return switch (p.legionClass) {
            case LAMPBEARER_LANCER -> (p.lanceSpent || beat == WeaponBeat.LONGSWORD_SLASH) && beat != WeaponBeat.LANCE_IMPACT
                    && (beat != WeaponBeat.SWORD_DRAW || WeaponPose.isSwordInHand(p.beatAge));
            case BELL_ARCHER -> beat == WeaponBeat.LONGSWORD_SLASH;
            case SILENT_VOLLEY -> beat == WeaponBeat.GLADIUS_STAB;
            default -> false;
        };
    }

    private void show(LegionPose p, WeaponBeat beat, boolean sideArm) {
        LegionClass c = p.legionClass;
        boolean broken = c == LegionClass.LAMPBEARER_LANCER && (p.lanceSpent || beat == WeaponBeat.LANCE_IMPACT || beat == WeaponBeat.SWORD_DRAW);
        weapon.visible = !sideArm && !broken;
        stub.visible = broken && !sideArm && (beat == WeaponBeat.LANCE_IMPACT || beat == WeaponBeat.SWORD_DRAW && p.beatAge < 1.5f);
        sword.visible = sideArm;
        hilt.visible = !sideArm;
        slung.visible = sideArm;
        arrow.visible = beat == WeaponBeat.BOW_SHOT && joints.nock > 0.5f && joints.release <= 0.0f;
        boolean spanned = beat != WeaponBeat.CROSSBOW_SHOT || joints.draw > 0.5f;
        bolt.visible = spanned;
        // Behind a lifted visor nobody looks out: the glow would be a second pair of eyes on the brow
        slit.visible = p.visor >= 0.5f;
        if (p.unarmed || p.banner != NationId.NONE) {
            for (ModelPart arm : new ModelPart[]{weapon, stub, sword, arrow, shield, bow}) {
                arm.visible = false;
            }
            hilt.visible = slung.visible = true;
        } else {
            shield.visible = bow.visible = true;
        }
        weaponString.z += beat == WeaponBeat.CROSSBOW_SHOT ? 3.0f * joints.draw : 3.0f;

        int who = p.individual ^ p.individual >>> 16;
        face = faces.isEmpty() ? -1 : Math.floorMod(who, faces.size());
        hair = hairs.isEmpty() ? -1 : Math.floorMod(who >>> 3, hairs.size());
        skinTint = SKINS[Math.floorMod(who >>> 6, SKINS.length)];
        hairTint = HAIRS[Math.floorMod(who >>> 9, HAIRS.length)];
        faces.forEach(f -> f.visible = false);
        hairs.forEach(h -> h.visible = false);
        boolean openFaced = c == LegionClass.STANDARD_BEARER && p.homeland == NationId.CANDELIS;
        if (c.visored() && !openFaced && p.visor > 0.98f) {
            face = -1;
        }
    }

    // ---- Plates and cloth -----------------------------------------------------------------------------

    /** Shoulder plates give way to the arms, the plates on the hips to the thighs; none of them goes all the way. */
    private void plates(LegionPose p) {
        for (Side side : new Side[]{right, left}) {
            float raised = Math.max(0.0f, -side.arm.xRot - 1.1f);
            side.pauldron.xRot = Mth.clamp(side.arm.xRot * 0.38f, -0.75f, 0.30f);
            side.pauldron.zRot = Mth.clamp(side.arm.zRot * 0.45f, -0.6f, 0.6f) - side.sign * 0.22f * raised;
            side.pauldron.yRot = side.arm.yRot * 0.25f;
            side.tasset.xRot = p.riding ? side.thigh.xRot * 0.72f : Mth.clamp(side.thigh.xRot * 0.7f, -1.1f, 0.45f);
            side.tasset.zRot = side.thigh.zRot * (p.riding ? 0.95f : 0.8f);
            side.tasset.yRot = p.riding ? side.thigh.yRot * 0.5f : 0.0f;
        }
        crest.xRot = p.cloak == null ? 0.0f : Mth.clamp(p.cloak.pitch(0, p.partialTick) * 0.35f, -0.1f, 0.5f);
        scabbard.xRot += p.riding ? 0.45f : Mth.clamp(left.thigh.xRot * 0.35f, -0.35f, 0.35f);
        scabbard.zRot += p.riding ? -0.30f : 0.0f;
    }

    private void cloth(LegionPose p, float walk) {
        float forward = Math.min(right.thigh.xRot, left.thigh.xRot);
        float backward = Math.max(right.thigh.xRot, left.thigh.xRot);
        if (p.riding) {
            tabard.xRot = -1.18f;
            tabard2.xRot = 0.75f;
            tassetBack.xRot = 0.95f;
        } else {
            float knee = forward < right.thigh.xRot ? left.shin.xRot : right.shin.xRot;
            tabard.xRot = Math.min(-0.03f, forward * 0.92f);
            tabard2.xRot = Mth.clamp(knee * 0.75f - tabard.xRot * 0.15f, 0.0f, 1.2f);
            tassetBack.xRot = Math.max(0.05f, backward * 0.85f);
        }
        // What the cloth may not go through: the back, the legs behind it, and the croup of the horse
        float lean = chest.xRot + hips.xRot;
        float heel = Math.max(0.0f, Math.max(calf(right), calf(left)));
        float hang = -lean * 0.8f;
        float above = 0.0f;
        for (int i = 0; i < cloak.length; i++) {
            float want = p.cloak != null ? p.cloak.pitch(i, p.partialTick) : i == 0 ? 0.95f * p.haste : 0.10f * p.haste;
            float total = above + want + (i == 0 ? hang : 0.0f);
            float least = p.riding ? CROUP[i] - lean : (i == 0 ? 0.05f : i == 1 ? 0.03f : Math.max(0.0f, heel * (i - 1) / 3.0f) - lean * 0.5f);
            total = i == 0 ? Math.max(total, 0.04f) : total;
            total = softMax(total, least);
            cloak[i].xRot = total - above;
            above = total;
            if (p.cloak != null) {
                cloak[i].zRot = p.cloak.roll(i, p.partialTick);
            }
        }
        cloak[0].zRot -= chest.zRot * 0.7f;
        cloak[0].yRot = -chest.yRot * 0.35f;
    }

    /** Least angles from the vertical for each length of the cloak over saddle and croup. */
    private static final float[] CROUP = {0.10f, 0.22f, 0.62f, 1.18f, 1.30f};

    private float calf(Side side) {
        return side.thigh.xRot * 0.45f + (side.thigh.xRot + side.shin.xRot) * 0.55f;
    }

    // ---- Limbs ----------------------------------------------------------------------------------------

    /** The angles with which the hand of that side is at this place, given in the space of the whole body. */
    private Arm reach(Side side, Vector3f to, Vector3f elbow) {
        Vector3f shoulder = chestTurn.transform(new Vector3f(side.arm.getInitialPose().x, side.arm.getInitialPose().y, side.arm.getInitialPose().z)).add(hipsAt);
        Quaternionf back = new Quaternionf(chestTurn).conjugate();
        return bend(back.transform(new Vector3f(to).sub(shoulder)), LegionRig.UPPER_ARM, LegionRig.FOREARM, -1, back.transform(new Vector3f(elbow)));
    }

    /**
     * Two lengths with a hinge between them.
     *
     * @param way  from the upper joint to where the end should be
     * @param sign 1 for a knee, -1 for an elbow
     * @param pole where the hinge should look
     */
    private static Arm bend(Vector3f way, float upper, float lower, int sign, Vector3f pole) {
        float distance = Mth.clamp(way.length(), Math.abs(upper - lower) + 1.2f, (upper + lower) * 0.998f);
        float hinge = (float) Math.PI - (float) Math.acos(Mth.clamp((upper * upper + lower * lower - distance * distance) / (2.0f * upper * lower), -1.0f, 1.0f));
        Vector3f end = new Vector3f(0.0f, upper + lower * Mth.cos(hinge), sign * lower * Mth.sin(hinge)).normalize();
        Vector3f middle = new Vector3f(0.0f, 1.0f, 0.0f).sub(new Vector3f(end).mul(end.y)).normalize();
        Vector3f wantedEnd = way.length() < 1e-3f ? new Vector3f(0.0f, 1.0f, 0.0f) : new Vector3f(way).normalize();
        Vector3f wantedMiddle = new Vector3f(pole).sub(new Vector3f(wantedEnd).mul(pole.dot(wantedEnd)));
        if (wantedMiddle.lengthSquared() < 1e-6f) {
            wantedMiddle.set(wantedEnd.z, 0.0f, -wantedEnd.x + 1e-3f);
        }
        wantedMiddle.normalize();
        Matrix3f from = new Matrix3f(end, middle, new Vector3f(end).cross(middle));
        Matrix3f onto = new Matrix3f(wantedEnd, wantedMiddle, new Vector3f(wantedEnd).cross(wantedMiddle));
        Vector3f angles = angles(onto.mul(from.transpose()));
        Arm out = new Arm();
        out.set(angles.x, angles.y, angles.z, sign * hinge);
        return out;
    }

    /** How the forearm of this side is turned in the space of the whole body. */
    private Quaternionf handFrame(Side side) {
        return new Quaternionf(chestTurn)
                .mul(new Quaternionf().rotationZYX(side.arm.zRot, side.arm.yRot, side.arm.xRot))
                .rotateX(side.forearm.xRot);
    }

    private Vector3f handAt(Side side) {
        Quaternionf arm = new Quaternionf().rotationZYX(side.arm.zRot, side.arm.yRot, side.arm.xRot);
        Vector3f at = new Vector3f(0.0f, LegionRig.FOREARM, 0.0f).rotateX(side.forearm.xRot).add(0.0f, LegionRig.UPPER_ARM, 0.0f);
        arm.transform(at).add(side.arm.x, side.arm.y, side.arm.z);
        return chestTurn.transform(at).add(hipsAt);
    }

    /** Turns a part so that, below a parent turned like this, it is turned as wanted. */
    private static void turnTo(ModelPart part, Quaternionf parent, Quaternionf wanted) {
        Vector3f angles = angles(new Matrix3f().set(new Quaternionf(parent).conjugate().mul(wanted)));
        part.setRotation(angles.x, angles.y, angles.z);
    }

    /** The angles a model part needs for this turn. The library's own way from a quaternion is wrong about x once y is not small. */
    private static Vector3f angles(Matrix3f turn) {
        return new Vector3f((float) Math.atan2(turn.m12, turn.m22), (float) Math.asin(Mth.clamp(-turn.m02, -1.0f, 1.0f)), (float) Math.atan2(turn.m01, turn.m00));
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    private static float smooth(float v) {
        float t = clamp01(v);
        return t * t * (3.0f - 2.0f * t);
    }

    /** The larger of the two, without a corner where they meet. */
    private static float softMax(float a, float b) {
        float d = a - b;
        return 0.5f * (a + b + Mth.sqrt(d * d + 0.006f));
    }

    // ---- For the game ---------------------------------------------------------------------------------

    /** What the next {@link #setupAnim} shows; the renderer hands it over just before. */
    void prepare(LegionPose pose) {
        prepared = pose;
    }

    @Override
    public void setupAnim(RetainerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        LegionPose p = prepared;
        if (p == null) {
            return;
        }
        p.limbSwing = limbSwing;
        p.limbSwingAmount = limbSwingAmount;
        p.ageInTicks = ageInTicks;
        p.headYaw = netHeadYaw;
        p.headPitch = headPitch;
        pose(p);
    }

    /** Faces and hair are painted light and take their color from the individual. */
    @Override
    public void renderToBuffer(PoseStack poses, VertexConsumer buffer, int light, int overlay, int color) {
        root.render(poses, buffer, light, overlay, color);
        if (face < 0 && hair < 0) {
            return;
        }
        poses.pushPose();
        root.translateAndRotate(poses);
        hips.translateAndRotate(poses);
        chest.translateAndRotate(poses);
        head.translateAndRotate(poses);
        tinted(face < 0 ? null : faces.get(face), skinTint, poses, buffer, light, overlay, color);
        tinted(hair < 0 ? null : hairs.get(hair), hairTint, poses, buffer, light, overlay, color);
        poses.popPose();
    }

    /** One row of stitches in this color along the hem of the cloak. */
    public void renderHem(PoseStack poses, VertexConsumer buffer, int light, int overlay, int color) {
        hem.render(poses, buffer, light, overlay, 0xFF000000 | color);
    }

    private static void tinted(ModelPart part, int tint, PoseStack poses, VertexConsumer buffer, int light, int overlay, int color) {
        if (part != null) {
            part.visible = true;
            part.render(poses, buffer, light, overlay, FastColor.ARGB32.multiply(tint, color));
            part.visible = false;
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }
}
