package com.fluctlight.mc.client.legion;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.fluctlight.mc.client.legion.WarhorseSkin.box;

/**
 * The bones, the flesh and the armor of the white warhorse. Flesh and armor are two trees with the same bones, one
 * sheet each. Pixels, y down, the soles at 24, the head toward -z.
 */
final class WarhorseShape {
    /** Where the trunk turns, and its two ends: y and z in the whole model. */
    static final float BODY_Y = 7.0f;
    static final float BODY_Z = 0.0f;
    static final float FORE_Y = 6.0f;
    static final float FORE_Z = -4.0f;
    static final float HIND_Y = 5.0f;
    static final float HIND_Z = 5.0f;

    /** Shoulder joint, then the lengths down to the knee and to the fetlock. */
    static final float ARM_Y = 7.0f;
    static final float ARM_Z = -8.2f;
    static final float ARM = 10.0f;
    static final float SHANK = 4.2f;
    /** Hip joint, then the lengths to the stifle, the hock and the fetlock, and how they hang at rest, in degrees. */
    static final float HIP_Y = 5.5f;
    static final float HIP_Z = 9.5f;
    static final float THIGH = 6.58f;
    static final float GASKIN = 6.16f;
    static final float CANNON = 5.2f;
    static final float THIGH_REST = -24.2f;
    static final float GASKIN_REST = 43.0f;
    static final float CANNON_REST = -3.3f;
    /** From the fetlock down to the sole and forward to the toe. */
    static final float SOLE = 2.8f;
    static final float TOE = 2.4f;

    /** Hinges of the cloth in front of the forelegs and behind the hind legs. */
    static final float BIB_Y = 7.8f;
    static final float BIB_Z = -14.6f;
    static final float TRAIN_Y = 8.4f;
    static final float TRAIN_Z = 14.6f;

    record Bone(String name, String parent, float x, float y, float z, float rx, float ry, float rz) {
    }

    static final List<Bone> BONES = new ArrayList<>();
    static final List<Bone> CLOTH = new ArrayList<>();

    static {
        BONES.add(new Bone("body", null, 0.0f, BODY_Y, BODY_Z, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("fore", "body", 0.0f, FORE_Y, FORE_Z, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("hind", "body", 0.0f, HIND_Y, HIND_Z, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("neck_0", "fore", 0.0f, 6.0f, -9.0f, 18.0f, 0.0f, 0.0f));
        BONES.add(new Bone("neck_1", "neck_0", 0.0f, -6.5f, 0.0f, 12.0f, 0.0f, 0.0f));
        BONES.add(new Bone("neck_2", "neck_1", 0.0f, -5.3f, 0.0f, 18.0f, 0.0f, 0.0f));
        BONES.add(new Bone("head", "neck_2", 0.0f, -4.2f, 0.0f, 2.0f, 0.0f, 0.0f));
        BONES.add(new Bone("jaw", "head", 0.0f, 1.2f, -2.5f, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("mane_0", "neck_0", 0.0f, -1.0f, 4.4f, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("mane_1", "neck_1", 0.0f, -1.0f, 3.8f, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("mane_2", "neck_2", 0.0f, -0.5f, 3.0f, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("mane_3", "head", 0.0f, -2.3f, 0.6f, 0.0f, 0.0f, 0.0f));
        BONES.add(new Bone("tail_0", "hind", 0.0f, 2.8f, 13.0f, 42.0f, 0.0f, 0.0f));
        BONES.add(new Bone("tail_1", "tail_0", 0.0f, 3.0f, 0.0f, -22.0f, 0.0f, 0.0f));
        BONES.add(new Bone("tail_2", "tail_1", 0.0f, 4.4f, 0.0f, -14.0f, 0.0f, 0.0f));
        BONES.add(new Bone("tail_3", "tail_2", 0.0f, 4.4f, 0.0f, -4.0f, 0.0f, 0.0f));
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "_l" : "_r";
            BONES.add(new Bone("ear" + s, "head", 1.6f * side, -2.3f, -0.2f, -14.0f, 0.0f, 12.0f * side));
            BONES.add(new Bone("arm" + s, "fore", 3.7f * side, ARM_Y, ARM_Z, 0.0f, 0.0f, 0.0f));
            BONES.add(new Bone("shank" + s, "arm" + s, 0.0f, ARM, 0.0f, 0.0f, 0.0f, 0.0f));
            BONES.add(new Bone("forehoof" + s, "shank" + s, 0.0f, SHANK, 0.0f, 0.0f, 0.0f, 0.0f));
            BONES.add(new Bone("thigh" + s, "hind", 3.5f * side, HIP_Y, HIP_Z, THIGH_REST, 0.0f, 0.0f));
            BONES.add(new Bone("gaskin" + s, "thigh" + s, 0.0f, THIGH, 0.0f, GASKIN_REST - THIGH_REST, 0.0f, 0.0f));
            BONES.add(new Bone("cannon" + s, "gaskin" + s, 0.0f, GASKIN, 0.0f, CANNON_REST - GASKIN_REST, 0.0f, 0.0f));
            BONES.add(new Bone("hindhoof" + s, "cannon" + s, 0.0f, CANNON, 0.0f, -CANNON_REST, 0.0f, 0.0f));

            CLOTH.add(new Bone("bib" + s, "fore", 0.0f, BIB_Y, BIB_Z, -3.0f, -6.0f * side, 0.0f));
            CLOTH.add(new Bone("bib_hem" + s, "bib" + s, 0.0f, 5.6f, 0.0f, 0.0f, 0.0f, 0.0f));
            CLOTH.add(new Bone("skirt_f" + s, "fore", 6.3f * side, 8.6f, -8.6f, 0.0f, 0.0f, -14.0f * side));
            CLOTH.add(new Bone("skirt_f_hem" + s, "skirt_f" + s, 0.0f, 4.7f, 0.0f, 0.0f, 0.0f, 0.0f));
            CLOTH.add(new Bone("skirt_m" + s, "body", 6.4f * side, 9.6f, 0.4f, 0.0f, 0.0f, -11.0f * side));
            CLOTH.add(new Bone("skirt_h" + s, "hind", 6.2f * side, 8.2f, 9.6f, 0.0f, 0.0f, -14.0f * side));
            CLOTH.add(new Bone("skirt_h_hem" + s, "skirt_h" + s, 0.0f, 4.7f, 0.0f, 0.0f, 0.0f, 0.0f));
            CLOTH.add(new Bone("train" + s, "hind", 0.0f, TRAIN_Y, TRAIN_Z, 4.0f, 10.0f * side, 0.0f));
            CLOTH.add(new Bone("train_hem" + s, "train" + s, 0.0f, 5.6f, 0.0f, 0.0f, 0.0f, 0.0f));
            CLOTH.add(new Bone("stirrup" + s, "body", 6.9f * side, 4.6f, 0.8f, 0.0f, 0.0f, -13.0f * side));
            CLOTH.add(new Bone("rein" + s, "body", 1.6f * side, -1.0f, -3.4f, 0.0f, 0.0f, 0.0f));
            CLOTH.add(new Bone("rein_far" + s, "body", 1.6f * side, -1.0f, -3.4f, 0.0f, 0.0f, 0.0f));
        }
    }

    private WarhorseShape() {
    }

    private static Map<String, PartDefinition> skeleton(WarhorseSkin skin, PartDefinition root, boolean cloth) {
        Map<String, PartDefinition> bones = new HashMap<>();
        List<Bone> all = new ArrayList<>(BONES);
        if (cloth) {
            all.addAll(CLOTH);
        }
        for (Bone b : all) {
            PartDefinition made = skin.part(b.parent == null ? root : bones.get(b.parent), b.name, b.x, b.y, b.z, b.rx, b.ry, b.rz);
            bones.put(b.name, made);
            switch (b.name) {
                case "body" -> skin.origin(made, BODY_Y, BODY_Z);
                case "fore" -> skin.origin(made, FORE_Y, FORE_Z);
                case "hind" -> skin.origin(made, HIND_Y, HIND_Z);
                default -> {
                }
            }
        }
        return bones;
    }

    /** The bones of a finished tree, by name. */
    static Map<String, ModelPart> find(ModelPart root, List<Bone> which, Map<String, ModelPart> found) {
        for (Bone b : which) {
            found.put(b.name, (b.parent == null ? root : found.get(b.parent)).getChild(b.name));
        }
        return found;
    }

    static void flesh(WarhorseSkin skin, PartDefinition root) {
        Map<String, PartDefinition> b = skeleton(skin, root, false);
        PartDefinition body = b.get("body");
        skin.part(body, "barrel", 0, 0, 0, 0, 0, 0, box(-3.4f, 2.0f, -6.0f, 3.4f, 12.8f, 6.0f),
                box(-4.9f, 3.9f, -5.6f, 4.9f, 11.8f, 5.6f), box(-5.7f, 5.0f, -5.4f, 5.7f, 10.2f, 5.4f));
        PartDefinition fore = b.get("fore");
        skin.part(fore, "chest", 0, 0, 0, 0, 0, 0, box(-3.4f, 1.8f, -12.2f, 3.4f, 13.4f, -4.0f),
                box(-5.0f, 3.9f, -12.0f, 5.0f, 12.2f, -4.2f));
        skin.part(fore, "withers", 0, 1.6f, -5.2f, -7, 0, 0, box(-2.4f, -1.0f, -3.2f, 2.4f, 1.6f, 3.6f));
        skin.part(fore, "breast", 0, 8.0f, -12.2f, -9, 0, 0, box(-4.2f, -3.6f, -1.7f, 4.2f, 1.8f, 1.0f));
        PartDefinition hind = b.get("hind");
        skin.part(hind, "croup", 0, 0, 0, 0, 0, 0, box(-3.4f, 1.6f, 4.0f, 3.4f, 11.6f, 12.2f),
                box(-5.0f, 3.7f, 4.0f, 5.0f, 11.0f, 12.0f));
        skin.part(hind, "rump", 0, 2.0f, 8.4f, -9, 0, 0, box(-2.4f, -0.9f, -4.6f, 2.4f, 1.0f, 4.6f));
        skin.part(hind, "buttocks", 0, 6.0f, 11.5f, 7, 0, 0, box(-4.3f, -2.6f, -1.0f, 4.3f, 4.2f, 2.3f));
        skin.pair(s -> {
            skin.part(fore, "shoulder" + s, 4.7f, 7.4f, -8.8f, -20, 0, 0, box(-1.0f, -3.0f, -2.8f, 1.1f, 4.6f, 2.8f));
            skin.part(hind, "haunch" + s, 4.6f, 7.0f, 8.2f, -10, 0, 0, box(-1.0f, -1.3f, -3.6f, 1.0f, 3.6f, 3.6f));
        });
        neckAndHead(skin, b);
        skin.pair(s -> legs(skin, b, s));
        skin.part(b.get("tail_0"), "dock", 0, 0, 0, 0, 0, 0, box(-1.0f, -0.6f, -1.0f, 1.0f, 3.4f, 1.0f));
        skin.part(b.get("tail_1"), "tail_top", 0, 0, 0, 0, 0, 0, box(-1.7f, -0.6f, -1.3f, 1.7f, 4.8f, 1.4f));
        skin.part(b.get("tail_2"), "tail_mid", 0, 0, 0, 0, 0, 0, box(-2.3f, -0.6f, -1.6f, 2.3f, 4.9f, 1.8f));
        skin.part(b.get("tail_3"), "tail_end", 0, 0, 0, 0, 0, 0, box(-1.8f, -0.4f, -1.3f, 1.8f, 4.0f, 1.4f), box(-1.5f, 3.4f, -0.9f, 1.5f, 7.0f, 1.0f));
    }

    private static void neckAndHead(WarhorseSkin skin, Map<String, PartDefinition> b) {
        skin.part(b.get("neck_0"), "neck_low", 0, 0, 0, 0, 0, 0, box(-3.5f, -7.0f, -4.8f, 3.5f, 2.6f, 4.6f));
        skin.part(b.get("neck_1"), "neck_mid", 0, 0, 0, 0, 0, 0, box(-2.9f, -6.0f, -4.2f, 2.9f, 1.4f, 4.0f));
        skin.part(b.get("neck_2"), "neck_high", 0, 0, 0, 0, 0, 0, box(-2.4f, -4.6f, -3.2f, 2.4f, 1.2f, 3.2f));
        PartDefinition head = b.get("head");
        skin.part(head, "skull", 0, 0, 0, 0, 0, 0, box(-2.3f, -2.6f, -4.8f, 2.3f, 2.2f, 1.6f));
        skin.part(head, "nose", 0, -0.7f, -4.4f, 5, 0, 0, box(-1.7f, -1.7f, -4.8f, 1.7f, 1.7f, 0.4f));
        skin.part(head, "muzzle", 0, -0.1f, -9.0f, 9, 0, 0, box(-1.6f, -1.6f, -1.9f, 1.6f, 1.5f, 0.8f));
        skin.pair(s -> {
            skin.part(head, "cheek" + s, 1.5f, 1.4f, -1.8f, 8, 0, 0, box(-0.9f, -2.0f, -2.2f, 1.0f, 2.3f, 2.0f));
            skin.part(head, "eye" + s, 2.3f, -0.8f, -3.3f, 3, 6, 0, box(-0.4f, -0.9f, -1.0f, 0.45f, 0.9f, 1.0f));
            skin.part(b.get("ear" + s), "ear_shell" + s, 0, 0, 0, 0, 0, 0, box(-0.8f, -2.4f, -0.5f, 0.8f, 0.4f, 0.5f), box(-0.45f, -3.8f, -0.35f, 0.45f, -2.2f, 0.35f));
        });
        skin.part(b.get("jaw"), "jawbone", 0, 0, 0, -6, 0, 0, box(-1.2f, -0.3f, -6.8f, 1.2f, 1.2f, 0.5f), box(-1.0f, 0.6f, -6.6f, 1.0f, 1.7f, -4.6f));

        // The crest: two short pieces to each bone, turned a little toward the next one, so that the arch has no steps
        crest(skin, b.get("mane_0"), "low", 1.0f, 2.6f, 5.8f, 0, 4);
        crest(skin, b.get("mane_1"), "mid", 0.8f, 2.4f, 5.2f, -3, 5);
        crest(skin, b.get("mane_2"), "high", 0.7f, 2.0f, 4.4f, -4, 6);
        // On its left side the mane falls over the neck plates
        fall(skin, b.get("mane_0"), "low", 0.7f, 4.6f, 5.8f, 2.0f, 8.0f);
        fall(skin, b.get("mane_1"), "mid", 0.6f, 3.9f, 5.4f, 1.6f, 7.0f);
        fall(skin, b.get("mane_2"), "high", 0.5f, 3.2f, 4.6f, 1.4f, 6.0f);
        skin.part(b.get("mane_3"), "forelock", 0, 0, 0, 18, 0, 0, box(-0.8f, -0.8f, -3.2f, 0.8f, 0.4f, 0.8f));
    }

    private static void fall(WarhorseSkin skin, PartDefinition mane, String s, float from, float to, float up, float down, float length) {
        skin.part(mane, "mane_over_" + s, from, 0, 0.9f, 0, 7, 0, box(0.0f, -up, -0.1f, to - from, down, 0.1f));
        skin.part(mane, "fall_" + s, to, 0, 0.4f, 0, 0, 0, box(-0.1f, -up, -length, 0.1f, down, 0.0f));
    }

    private static void crest(WarhorseSkin skin, PartDefinition mane, String s, float half, float high, float length, float lower, float upper) {
        skin.part(mane, "mane_foot_" + s, 0, 0, 0, lower, 0, 0, box(-half, -length / 2.0f, -1.0f, half, 1.4f, 1.3f),
                box(-0.1f, -length / 2.0f, 0.8f, 0.1f, 1.6f, 0.8f + high));
        skin.part(mane, "mane_top_" + s, 0, -length / 2.0f + 0.2f, 0, upper, 0, 0, box(-half, -length / 2.0f - 0.2f, -1.0f, half, 0.2f, 1.3f),
                box(-0.1f, -length / 2.0f - 0.5f, 0.8f, 0.1f, 0.2f, 0.8f + high));
    }

    private static void legs(WarhorseSkin skin, Map<String, PartDefinition> b, String s) {
        skin.part(b.get("arm" + s), "forearm" + s, 0, 0, 0, 0, 0, 0, box(-1.9f, 0.6f, -2.2f, 1.6f, 6.0f, 2.5f), box(-1.5f, 5.0f, -1.8f, 1.5f, 9.2f, 1.7f));
        skin.part(b.get("shank" + s), "knee" + s, 0, 0, 0, 0, 0, 0, box(-1.45f, -1.2f, -1.7f, 1.45f, 1.1f, 1.4f), box(-1.05f, 0.8f, -1.0f, 1.05f, 4.6f, 1.2f));
        hoof(skin, b.get("forehoof" + s), s);
        skin.part(b.get("thigh" + s), "thigh_flesh" + s, 0, 0, 0, 0, 0, 0, box(-2.0f, 0.4f, -2.8f, 1.9f, 7.4f, 4.2f));
        skin.part(b.get("gaskin" + s), "gaskin_flesh" + s, 0, 0, 0, 0, 0, 0, box(-1.7f, -1.4f, -2.4f, 1.8f, 3.4f, 2.4f), box(-1.3f, 3.0f, -1.4f, 1.3f, 6.2f, 1.7f));
        skin.part(b.get("cannon" + s), "hock" + s, 0, 0, 0, 0, 0, 0, box(-1.4f, -1.4f, -1.5f, 1.4f, 1.4f, 2.0f), box(-1.1f, 1.0f, -1.1f, 1.1f, 5.6f, 1.3f));
        hoof(skin, b.get("hindhoof" + s), "_h" + s);
    }

    private static void hoof(WarhorseSkin skin, PartDefinition bone, String s) {
        skin.part(bone, "feather" + s, 0, 0, 0, 0, 0, 0, box(-1.6f, -0.9f, -1.2f, 1.6f, 1.7f, 1.9f));
        skin.part(bone, "pastern" + s, 0, 0, 0, -32, 0, 0, box(-1.1f, -0.6f, -1.0f, 1.1f, 2.0f, 1.2f));
        skin.part(bone, "horn" + s, 0, 0, 0, 0, 0, 0, box(-1.5f, 1.1f, -2.0f, 1.5f, 2.0f, 1.2f), box(-1.75f, 1.8f, -2.4f, 1.75f, 2.8f, 1.4f));
    }

    static void armor(WarhorseSkin skin, PartDefinition root) {
        Map<String, PartDefinition> b = skeleton(skin, root, true);
        chanfron(skin, b);
        // Neck plates: each lame starts under the next one and stands off at its lower edge. Open along throat and crest
        skin.part(b.get("neck_0"), "crinet_0", 0, -1.0f, 0, 0, 0, 0, box(-4.3f, -1.2f, -5.0f, 4.3f, 1.8f, 4.4f));
        skin.part(b.get("neck_0"), "crinet_1", 0, -4.0f, 0, 0, 0, 0, box(-4.0f, -1.6f, -4.9f, 4.0f, 2.0f, 4.3f));
        skin.part(b.get("neck_1"), "crinet_2", 0, -1.4f, 0, 0, 0, 0, box(-3.6f, -1.3f, -4.4f, 3.6f, 2.0f, 3.9f));
        skin.part(b.get("neck_1"), "crinet_3", 0, -4.2f, 0, 0, 0, 0, box(-3.3f, -1.3f, -4.2f, 3.3f, 1.9f, 3.7f));
        skin.part(b.get("neck_2"), "crinet_4", 0, -1.6f, 0, 0, 0, 0, box(-3.05f, -1.6f, -3.4f, 3.05f, 1.8f, 3.1f));

        PartDefinition fore = b.get("fore");
        skin.part(fore, "peytral_front", 0, 6.6f, -14.0f, -12, 0, 0, box(-4.6f, -3.0f, -0.7f, 4.6f, 3.0f, 0.3f));
        skin.part(fore, "peytral_boss", 0, 6.9f, -14.7f, -12, 0, 0, box(-2.4f, -3.4f, -0.6f, 2.4f, 2.4f, 0.2f), box(-1.5f, 2.4f, -0.6f, 1.5f, 3.9f, 0.2f));
        skin.part(fore, "lantern", 0, 6.8f, -15.6f, -12, 0, 0, box(-1.3f, -1.9f, -0.5f, 1.3f, 1.9f, 0.4f));
        PartDefinition hind = b.get("hind");
        PartDefinition body = b.get("body");
        // Over the back the plates lie as on a barrel: flat, slanting, almost upright. The slant is what catches the light
        skin.part(hind, "crupper_spine", 0, 0.9f, 9.2f, -5, 0, 0, box(-2.3f, -0.5f, -4.0f, 2.3f, 0.4f, 4.4f));
        skin.part(hind, "crupper_back", 0, 5.2f, 14.2f, 14, 0, 0, box(-4.6f, -2.6f, -0.2f, 4.6f, 3.0f, 0.6f));
        skin.pair(s -> {
            skin.part(fore, "peytral_slope" + s, 2.6f, 1.7f, -8.6f, 0, 0, 42, box(-0.4f, -0.3f, -3.6f, 4.2f, 0.4f, 4.2f));
            skin.part(fore, "peytral_wing" + s, 5.2f, 6.7f, -13.7f, -6, -36, 0, box(-1.4f, -3.0f, -0.5f, 2.2f, 3.0f, 0.4f));
            skin.part(fore, "peytral_side" + s, 5.7f, 3.9f, -8.4f, 0, 0, -15, box(-0.3f, 0.0f, -4.2f, 0.4f, 6.0f, 4.0f));
            skin.part(body, "flanchard" + s, 5.7f, 4.4f, 0.4f, 0, 0, -13, box(-0.3f, 0.0f, -4.2f, 0.4f, 6.0f, 4.4f));
            skin.part(hind, "crupper_slope" + s, 2.0f, 1.2f, 9.0f, 0, 0, 42, box(-0.2f, -0.3f, -4.2f, 4.6f, 0.4f, 4.6f));
            skin.part(hind, "crupper_side" + s, 5.5f, 3.9f, 9.4f, 0, 0, -14, box(-0.3f, 0.0f, -4.4f, 0.4f, 5.6f, 4.4f));
            cloth(skin, b, s);
        });
        saddle(skin, b);
    }

    private static void chanfron(WarhorseSkin skin, Map<String, PartDefinition> b) {
        PartDefinition head = b.get("head");
        skin.part(head, "chanfron_brow", 0, -2.8f, -2.2f, 3, 0, 0, box(-2.6f, -0.4f, -2.8f, 2.6f, 0.5f, 2.6f));
        skin.part(head, "chanfron_nose", 0, -2.6f, -4.8f, 7, 0, 0, box(-2.0f, -0.3f, -4.4f, 2.0f, 0.5f, 0.3f));
        skin.part(head, "horn_base", 0, -3.3f, -3.0f, 32, 0, 0, box(-0.8f, -1.0f, -0.8f, 0.8f, 0.4f, 0.8f));
        skin.part(head, "horn_mid", 0, -4.2f, -3.6f, 32, 0, 0, box(-0.5f, -2.0f, -0.5f, 0.5f, 0.2f, 0.5f));
        skin.part(head, "horn_tip", 0, -5.9f, -4.7f, 32, 0, 0, box(-0.25f, -2.0f, -0.25f, 0.25f, 0.2f, 0.25f));
        skin.part(head, "noseband", 0, -0.2f, -7.6f, 5, 0, 0, box(-1.95f, -1.9f, -0.5f, 1.95f, 2.4f, 0.4f));
        skin.pair(s -> {
            skin.part(head, "chanfron_cheek" + s, 2.4f, -2.6f, -2.4f, 3, 0, -5, box(-0.2f, 0.0f, -2.6f, 0.3f, 5.0f, 2.4f));
            skin.part(head, "chanfron_rim" + s, 1.8f, -2.3f, -4.8f, 7, 6, 0, box(-0.1f, 0.0f, -4.0f, 0.4f, 1.6f, 0.2f));
            skin.part(head, "bit" + s, 1.9f, 1.2f, -7.8f, 0, 0, 0, box(-0.1f, -0.8f, -0.8f, 0.4f, 0.8f, 0.8f));
        });
    }

    private static void saddle(WarhorseSkin skin, Map<String, PartDefinition> b) {
        PartDefinition body = b.get("body");
        skin.part(body, "saddle_seat", 0, 0, 0, 0, 0, 0, box(-3.2f, 1.3f, -2.2f, 3.2f, 3.2f, 6.0f));
        skin.part(body, "saddle_pommel", 0, 2.0f, -2.6f, 8, 0, 0, box(-3.0f, -3.6f, -0.6f, 3.0f, 1.2f, 0.6f));
        skin.part(body, "saddle_knob", 0, -1.9f, -2.9f, 8, 0, 0, box(-1.0f, -0.9f, -0.8f, 1.0f, 0.5f, 0.8f));
        skin.part(body, "saddle_cantle", 0, 2.2f, 6.2f, -12, 0, 0, box(-3.6f, -5.4f, -0.6f, 3.6f, 1.0f, 0.6f));
        skin.pair(s -> {
            skin.part(body, "saddle_wing" + s, 3.5f, 2.2f, 5.8f, -12, 28, 0, box(-0.4f, -3.4f, -2.4f, 0.4f, 1.0f, 0.4f));
            skin.part(body, "saddle_flap" + s, 2.9f, 1.8f, 0.8f, 0, 0, 42, box(-0.2f, -0.3f, -3.0f, 4.4f, 0.4f, 3.4f));
            skin.part(body, "saddle_skirt" + s, 6.1f, 4.4f, 0.8f, 0, 0, -13, box(0.0f, 0.0f, -1.9f, 0.5f, 4.2f, 1.9f));
            skin.part(b.get("stirrup" + s), "strap" + s, 0, 0, 0, 0, 0, 0, box(0.0f, 0.0f, -0.5f, 0.3f, 5.6f, 0.5f));
            skin.part(b.get("stirrup" + s), "iron" + s, 0, 5.4f, 0, 0, 0, 0, box(-1.35f, 0.0f, -0.4f, 1.35f, 2.8f, 0.4f));
        });
    }

    private static void cloth(WarhorseSkin skin, Map<String, PartDefinition> b, String s) {
        skin.part(b.get("bib" + s), "cloth_bib" + s, 0, 0, 0, 0, 0, 0, box(0.0f, 0.0f, -0.1f, 6.2f, 5.6f, 0.1f));
        skin.part(b.get("bib_hem" + s), "hem_bib" + s, 0, 0, 0, 0, 0, 0, box(0.0f, 0.0f, -0.1f, 6.5f, 4.4f, 0.1f));
        // Turned a quarter, so that the sheet needs no empty corner on the texture
        skin.part(b.get("skirt_f" + s), "cloth_f" + s, 0, 0, 0, 0, 90, 0, box(-4.6f, 0.0f, -0.1f, 5.0f, 4.8f, 0.1f));
        skin.part(b.get("skirt_f_hem" + s), "hem_f" + s, 0, 0, 0, 0, 90, 0, box(-5.0f, 0.0f, -0.1f, 5.4f, 4.6f, 0.1f));
        skin.part(b.get("skirt_m" + s), "hem_m" + s, 0, 0, 0, 0, 90, 0, box(-4.4f, 0.0f, -0.1f, 4.4f, 4.0f, 0.1f));
        skin.part(b.get("skirt_h" + s), "cloth_h" + s, 0, 0, 0, 0, 90, 0, box(-5.0f, 0.0f, -0.1f, 4.6f, 4.8f, 0.1f));
        skin.part(b.get("skirt_h_hem" + s), "hem_h" + s, 0, 0, 0, 0, 90, 0, box(-5.4f, 0.0f, -0.1f, 5.0f, 4.6f, 0.1f));
        skin.part(b.get("train" + s), "cloth_train" + s, 0, 0, 0, 0, 0, 0, box(0.0f, 0.0f, -0.1f, 6.2f, 5.6f, 0.1f));
        skin.part(b.get("train_hem" + s), "hem_train" + s, 0, 0, 0, 0, 0, 0, box(0.0f, 0.0f, -0.1f, 6.5f, 4.4f, 0.1f));
        skin.part(b.get("rein" + s), "leather" + s, 0, 0, 0, 0, 0, 0, box(-0.12f, -0.27f, -8.0f, 0.12f, 0.27f, 0.0f));
        skin.part(b.get("rein_far" + s), "leather_far" + s, 0, 0, 0, 0, 0, 0, box(-0.12f, -0.27f, -8.0f, 0.12f, 0.27f, 0.0f));
    }
}
