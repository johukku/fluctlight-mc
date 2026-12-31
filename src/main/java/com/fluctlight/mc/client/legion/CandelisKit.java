package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.LegionClass;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.Map;

/**
 * Bodies, plates and arms of the white lamps, hung on the bones of {@link LegionRig}. Three shapes that can be told
 * apart from far away: the lancer is all wings, plume and streaming cloak; the vigil shield is a bare head above a
 * tall drop of white wood; the bell archer is a pointed hood with a lamp swaying over it. The standard-bearer, wherever
 * the banner itself may be, is an open face under a golden fan.
 *
 * <p>Plates lie over what they protect like shells: each one is a little larger than the one below it, never the same
 * size, so that no two faces fight for the same place.
 */
final class CandelisKit {
    /** How many faces and heads of hair there are to choose from. */
    private static final int FACES = 4;

    private final Map<String, PartDefinition> bones;
    private final SkinAtlas skin;

    private CandelisKit(Map<String, PartDefinition> bones, SkinAtlas skin) {
        this.bones = bones;
        this.skin = skin;
    }

    static void dress(LegionClass c, Map<String, PartDefinition> bones, SkinAtlas skin) {
        CandelisKit kit = new CandelisKit(bones, skin);
        switch (c) {
            case VIGIL_SHIELD -> kit.vigilShield();
            case BELL_ARCHER -> kit.bellArcher();
            case STANDARD_BEARER -> kit.standardBearer();
            default -> kit.lancer();
        }
    }

    // ---- The lancer -----------------------------------------------------------------------------------

    private void lancer() {
        cloak(6, new int[]{3, 3, 4, 4, 5}, 5);
        faces();
        helmet();
        cuirass();
        on("hips", "fauld", PartPose.ZERO, box(-3.5f, -1.6f, -2.5f, 7, 3, 5, 0.50f, 0.2f, 0.32f));
        on("hips", "belt", PartPose.ZERO, box(-3.5f, -2.6f, -2.5f, 7, 2, 5, 0.22f, 0.0f, 0.0f));
        for (int side = -1; side <= 1; side += 2) {
            plateArm(side);
            plateLeg(side);
            pauldron(side);
        }
        on("pauldron_l", "haute", PartPose.offsetAndRotation(-1.6f, -1.2f, 0.0f, 0.0f, 0.0f, 0.18f), box(-0.5f, -2.6f, -2.0f, 1, 3, 4, 0.1f));
        on("tabard", "cloth", PartPose.ZERO, box(-2.5f, 0.2f, -0.9f, 5, 6, 1, 0.0f, 0.0f, -0.3f));
        on("tabard_2", "cloth", PartPose.ZERO, box(-2.5f, -0.1f, -0.9f, 5, 6, 1, -0.05f, 0.35f, -0.34f));
        on("tasset_b", "skirt", PartPose.ZERO, box(-3.5f, 0.2f, -0.4f, 7, 6, 1, 0.0f, 0.0f, -0.2f));
        longsword(true);
        lance();
    }

    private void helmet() {
        on("head", "skull", PartPose.ZERO, box(-3.5f, -8.2f, -3.5f, 7, 4, 7, 0.22f));
        on("head", "nape", PartPose.ZERO, box(-3.5f, -4.1f, -1.2f, 7, 4, 5, 0.15f));
        on("head", "tail", PartPose.offsetAndRotation(0.0f, -0.9f, 2.6f, 0.42f, 0.0f, 0.0f), box(-3.5f, 0.0f, -1.0f, 7, 1, 3, 0.3f, 0.05f, 0.1f));
        on("head", "comb", PartPose.ZERO, box(-0.5f, -9.1f, -3.9f, 1, 1, 8, 0.12f));
        int rosette = 0;
        int wing = 0;
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "_r" : "_l";
            on("head", "rosette" + s, PartPose.offset(3.95f * side, -4.5f, 0.0f), side < 0
                    ? box(-0.5f, -1.0f, -1.0f, 1, 2, 2, 0.05f) : again(rosette, -0.5f, -1.0f, -1.0f, 1, 2, 2, 0.05f, true));
            rosette = side < 0 ? skin.mark() : rosette;
            // A flame of thin metal over each ear, swept back
            on("head", "wing" + s, PartPose.offsetAndRotation(4.0f * side, -5.2f, 0.4f, 0.62f, 0.16f * side, 0.10f * side), side < 0
                    ? box(-0.5f, -4.5f, 0.0f, 1, 5, 6, -0.28f, 0.0f, 0.0f) : again(wing, -0.5f, -4.5f, 0.0f, 1, 5, 6, -0.28f, 0.0f, 0.0f, true));
            wing = side < 0 ? skin.mark() : wing;
        }
        on("visor", "plate", PartPose.ZERO, box(-3.5f, -0.9f, -4.9f, 7, 4, 1, 0.32f, 0.2f, 0.1f));
        // The lower half comes to an edge in front, like the bow of a ship
        on("visor", "prow", PartPose.offsetAndRotation(0.0f, 1.15f, -3.7f, -0.08f, 0.0f, 0.0f), CubeListBuilder.create())
                .addOrReplaceChild("edge", box(-2.0f, 0.0f, -2.0f, 4, 3, 4, 0.0f), PartPose.rotation(0.0f, (float) Math.PI / 4.0f, 0.0f));
        on("visor", "chin", PartPose.offsetAndRotation(0.0f, 3.1f, -4.4f, 0.25f, 0.0f, 0.0f), box(-2.5f, 0.0f, -0.4f, 5, 1, 3, 0.2f));
        on("visor", "cheek_r", PartPose.ZERO, box(-4.0f, -0.9f, -4.6f, 1, 4, 5, 0.0f, 0.12f, 0.0f));
        on("visor", "cheek_l", PartPose.ZERO, again(skin.mark(), 3.0f, -0.9f, -4.6f, 1, 4, 5, 0.0f, 0.12f, 0.0f, true));
        on("crest", "socket", PartPose.ZERO, box(-0.5f, -2.2f, -0.6f, 1, 2, 2, 0.15f));
        // A long white tail of horsehair that rises, bends over and falls to the shoulders
        PartDefinition plume = on("crest", "plume", PartPose.offsetAndRotation(0.0f, -1.7f, 0.2f, -0.30f, 0.0f, 0.0f), box(-0.5f, -3.0f, -1.0f, 1, 3, 2, 0.25f, 0.1f, 0.1f));
        PartDefinition arch = plume.addOrReplaceChild("arch", box(-1.0f, -1.5f, -0.4f, 2, 3, 4, 0.0f), PartPose.offsetAndRotation(0.0f, -3.2f, -0.2f, 0.10f, 0.0f, 0.0f));
        PartDefinition fall = arch.addOrReplaceChild("fall", box(-1.0f, -1.5f, 0.0f, 2, 3, 5, -0.12f), PartPose.offsetAndRotation(0.0f, 0.1f, 3.3f, -0.62f, 0.0f, 0.0f));
        fall.addOrReplaceChild("end", box(-0.5f, -1.5f, 0.0f, 1, 3, 6, 0.10f, -0.2f, 0.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.6f, -0.62f, 0.0f, 0.0f));
    }

    private void cuirass() {
        on("chest", "cuirass", PartPose.ZERO, box(-4.0f, -11.0f, -2.5f, 8, 6, 5, 0.25f));
        on("chest", "waist", PartPose.ZERO, box(-3.5f, -5.4f, -2.0f, 7, 4, 4, 0.22f));
        // Two halves that meet in a ridge
        on("chest", "breast_r", PartPose.offsetAndRotation(0.0f, -10.4f, -3.5f, 0.05f, 0.30f, 0.0f), box(-4.0f, 0.0f, 0.0f, 4, 6, 1, 0.0f));
        on("chest", "breast_l", PartPose.offsetAndRotation(0.0f, -10.4f, -3.5f, 0.05f, -0.30f, 0.0f), again(skin.mark(), 0.0f, 0.0f, 0.0f, 4, 6, 1, 0.0f, true));
        on("chest", "emblem", PartPose.offset(0.0f, -8.2f, -3.7f), box(-1.0f, -1.5f, -0.5f, 2, 3, 1, 0.1f));
        on("chest", "gorget", PartPose.ZERO, box(-2.5f, -12.6f, -2.5f, 5, 2, 5, 0.55f, 0.1f, 0.5f));
        on("chest", "collar", PartPose.ZERO, box(-3.0f, -11.7f, -3.0f, 6, 1, 6, 0.25f, 0.1f, 0.05f));
        on("chest", "clasp_r", PartPose.offset(-3.3f, -10.9f, -2.9f), box(-1.0f, -1.0f, -0.5f, 2, 2, 1, -0.1f));
        on("chest", "clasp_l", PartPose.offset(3.3f, -10.9f, -2.9f), again(skin.mark(), -1.0f, -1.0f, -0.5f, 2, 2, 1, -0.1f, true));
        on("chest", "mantle", PartPose.offsetAndRotation(0.0f, -11.9f, 1.6f, -0.35f, 0.0f, 0.0f), box(-5.0f, -0.5f, -0.6f, 10, 2, 2, 0.0f));
    }

    private int upperArm;
    private int couter;
    private int elbowDisc;
    private int vambrace;
    private int cuff;
    private int gauntlet;

    private void plateArm(int side) {
        String s = side < 0 ? "_r" : "_l";
        boolean m = side > 0;
        upperArm = sided("arm" + s, "rerebrace", PartPose.ZERO, upperArm, m, -1.5f, -1.0f, -1.5f, 3, 6, 3, 0.0f);
        couter = sided("forearm" + s, "couter", PartPose.ZERO, couter, m, -1.5f, -1.2f, -1.5f, 3, 2, 3, 0.42f);
        elbowDisc = sided("forearm" + s, "disc", PartPose.offsetAndRotation(1.9f * side, -0.1f, 0.3f, 0.2f, 0.0f, 0.0f), elbowDisc, m, -0.5f, -1.5f, -1.5f, 1, 3, 3, -0.05f);
        vambrace = sided("forearm" + s, "vambrace", PartPose.ZERO, vambrace, m, -1.5f, 0.4f, -1.5f, 3, 4, 3, 0.12f);
        cuff = sided("forearm" + s, "cuff", PartPose.ZERO, cuff, m, -1.5f, 2.3f, -1.5f, 3, 2, 3, 0.5f);
        gauntlet = sided("hand" + s, "gauntlet", PartPose.ZERO, gauntlet, m, -1.5f, -1.4f, -1.5f, 3, 3, 3, 0.2f);
    }

    private int dome;
    private int cap;
    private int lame;
    private int lame2;

    private void pauldron(int side) {
        String s = side < 0 ? "_r" : "_l";
        boolean m = side > 0;
        PartPose tilt = PartPose.offsetAndRotation(0.4f * side, 0.2f, 0.0f, 0.0f, 0.0f, 0.24f * side);
        dome = sided("pauldron" + s, "dome", tilt, dome, m, -2.0f, -1.4f, -2.5f, 4, 3, 5, 0.25f, 0.1f, 0.0f);
        cap = sided("pauldron" + s, "cap", tilt, cap, m, -1.5f, -2.3f, -1.5f, 3, 1, 3, 0.15f, 0.0f, 0.4f);
        lame = sided("pauldron" + s, "lame", PartPose.offsetAndRotation(0.7f * side, 1.4f, 0.0f, 0.0f, 0.0f, 0.12f * side), lame, m, -2.0f, -0.2f, -2.0f, 4, 2, 4, 0.22f);
        lame2 = sided("pauldron" + s, "lame_2", PartPose.offsetAndRotation(0.5f * side, 3.0f, 0.0f, 0.0f, 0.0f, 0.04f * side), lame2, m, -1.5f, -0.1f, -1.5f, 3, 2, 3, 0.38f);
    }

    private int cuisse;
    private int poleyn;
    private int kneeWing;
    private int greave;
    private int sabaton;
    private int toe;
    private int tasset;

    private void plateLeg(int side) {
        String s = side < 0 ? "_r" : "_l";
        boolean m = side > 0;
        cuisse = sided("thigh" + s, "cuisse", PartPose.ZERO, cuisse, m, -2.0f, -0.4f, -2.0f, 4, 7, 4, -0.08f);
        poleyn = sided("shin" + s, "poleyn", PartPose.ZERO, poleyn, m, -1.5f, -1.5f, -2.2f, 3, 3, 4, 0.40f, 0.1f, 0.12f);
        kneeWing = sided("shin" + s, "wing", PartPose.offsetAndRotation(2.1f * side, -0.1f, 0.2f, 0.0f, -0.2f * side, 0.0f), kneeWing, m, -0.5f, -1.5f, -1.0f, 1, 3, 3, -0.2f, 0.0f, 0.0f);
        greave = sided("shin" + s, "greave", PartPose.ZERO, greave, m, -1.5f, 1.2f, -1.8f, 3, 5, 4, 0.12f, 0.0f, 0.0f);
        sabaton = sided("foot" + s, "sabaton", PartPose.ZERO, sabaton, m, -1.5f, -0.5f, -3.4f, 3, 2, 5, 0.18f, 0.0f, 0.15f);
        toe = sided("foot" + s, "toe", PartPose.ZERO, toe, m, -1.0f, 0.5f, -5.0f, 2, 1, 2, 0.05f, 0.0f, 0.0f);
        tasset = sided("tasset" + s, "plate", PartPose.offsetAndRotation(0.3f * side, 0.2f, 0.0f, 0.0f, 0.0f, -0.10f * side), tasset, m, -0.5f, 0.0f, -2.0f, 1, 5, 4, 0.0f, 0.0f, 0.3f);
    }

    /** Four faces, whole heads of them, one inside every helmet and under every hood. */
    private void faces() {
        for (int i = 0; i < FACES; i++) {
            on("head", "face_" + i, PartPose.ZERO, box(-3.0f, -7.0f, -3.0f, 6, 7, 6, 0.0f));
        }
    }

    // ---- The vigil shield -----------------------------------------------------------------------------

    private void vigilShield() {
        cloak(6, new int[]{2, 2, 3, 3, 0}, 4);
        faces();
        hair();
        on("chest", "coat", PartPose.ZERO, box(-4.0f, -11.0f, -2.5f, 8, 11, 5, 0.1f));
        on("chest", "emblem", PartPose.offset(0.0f, -7.8f, -2.8f), box(-1.0f, -1.5f, -0.5f, 2, 3, 1, -0.1f));
        // The coif thrown back: a roll of mail around the neck
        on("chest", "coif", PartPose.ZERO, box(-3.5f, -12.4f, -3.0f, 7, 2, 6, 0.35f));
        on("chest", "hood", PartPose.offsetAndRotation(0.0f, -11.6f, 3.0f, 0.25f, 0.0f, 0.0f), box(-3.0f, 0.0f, -1.0f, 6, 4, 2, 0.15f));
        on("hips", "belt", PartPose.ZERO, box(-4, -2.4f, -2.5f, 8, 2, 5, 0.32f));
        for (int side = -1; side <= 1; side += 2) {
            plateArm(side);
            lightLeg(side);
            String s = side < 0 ? "_r" : "_l";
            dome = sided("pauldron" + s, "dome", PartPose.offsetAndRotation(0.2f * side, 0.4f, 0.0f, 0.0f, 0.0f, 0.22f * side), dome, side > 0, -2.0f, -1.5f, -2.0f, 4, 3, 4, 0.2f);
            tasset = sided("tasset" + s, "side", PartPose.offsetAndRotation(0.1f * side, 0.0f, 0.0f, 0.0f, 0.0f, -0.09f * side), tasset, side > 0, -0.5f, 0.0f, -2.5f, 1, 11, 5, -0.1f, 0.0f, 0.1f);
        }
        skirt(11);
        longsword(false);
        on("hand_r", "weapon", LegionRig.TIPPED, CubeListBuilder.create());
        swordParts(bones.get("hand_r").getChild("weapon"));
        dropShield();
    }

    private void hair() {
        for (int i = 0; i < FACES; i++) {
            CubeListBuilder all = box(-3.0f, -7.2f, -3.0f, 6, 5, 6, 0.4f);
            switch (i) {
                case 0 -> skin.box(all, -3.0f, -2.6f, 0.6f, 6, 3, 3, 0.3f); // to the nape
                case 1 -> skin.box(all, -3.5f, -3.0f, 0.4f, 7, 7, 3, 0.2f); // long and loose
                case 2 -> {
                    skin.box(all, -1.0f, -6.6f, 3.2f, 2, 2, 2, 0.2f); // tied at the back
                    skin.box(all, -1.0f, -5.0f, 4.2f, 2, 8, 2, 0.0f);
                }
                default -> skin.box(all, -2.0f, -8.6f, -1.6f, 4, 2, 5, 0.2f); // brushed up
            }
            on("head", "hair_" + i, PartPose.ZERO, all);
        }
    }

    /** Four panels that go with the thighs; the front one is split in two lengths. */
    private void skirt(int length) {
        on("tabard", "cloth", PartPose.ZERO, box(-3.5f, 0.0f, -1.0f, 7, 6, 1, 0.1f, 0.0f, -0.2f));
        on("tabard_2", "cloth", PartPose.ZERO, box(-3.5f, -0.1f, -1.0f, 7, length - 6, 1, 0.05f, 0.35f, -0.24f));
        on("tasset_b", "skirt", PartPose.ZERO, box(-3.5f, 0.0f, 0.0f, 7, length, 1, 0.1f, 0.0f, -0.2f));
    }

    private int trouser;
    private int boot;
    private int shoe;

    private void lightLeg(int side) {
        String s = side < 0 ? "_r" : "_l";
        boolean m = side > 0;
        trouser = sided("thigh" + s, "trouser", PartPose.ZERO, trouser, m, -2.0f, -0.4f, -2.0f, 4, 7, 4, -0.15f);
        boot = sided("shin" + s, "boot", PartPose.ZERO, boot, m, -1.5f, -0.6f, -1.8f, 3, 7, 4, 0.12f, 0.0f, 0.0f);
        shoe = sided("foot" + s, "vamp", PartPose.ZERO, shoe, m, -1.5f, -0.5f, -3.6f, 3, 2, 5, 0.16f, 0.0f, 0.15f);
    }

    /** Taller than its bearer's chest, bent like a leaf, with a window to look through. */
    private void dropShield() {
        PartDefinition shield = on("hand_l", "shield", PartPose.ZERO, CubeListBuilder.create());
        float top = LegionRig.SHIELD_FOOT - 23.0f;
        shield.addOrReplaceChild("board", box(-3.0f, top, -2.6f, 6, 23, 1, 0.0f), PartPose.ZERO);
        shield.addOrReplaceChild("board_r", box(-4.0f, top, 0.0f, 4, 23, 1, 0.0f), PartPose.offsetAndRotation(-3.0f, 0.0f, -2.6f, 0.0f, 0.36f, 0.0f));
        shield.addOrReplaceChild("board_l", again(skin.mark(), 0.0f, top, 0.0f, 4, 23, 1, 0.0f, true), PartPose.offsetAndRotation(3.0f, 0.0f, -2.6f, 0.0f, -0.36f, 0.0f));
        shield.addOrReplaceChild("emblem", box(-1.0f, -1.0f, -3.1f, 2, 3, 1, 0.1f), PartPose.ZERO);
        shield.addOrReplaceChild("strap", box(-2.5f, -1.0f, -1.7f, 5, 1, 1, 0.0f), PartPose.ZERO);
    }

    // ---- The bell archer ------------------------------------------------------------------------------

    private void bellArcher() {
        cloak(6, new int[]{2, 2, 3, 0, 0}, 3);
        faces();
        on("head", "hood", PartPose.ZERO, box(-3.5f, -7.8f, -3.6f, 7, 8, 7, 0.1f));
        // The bag of the hood sinks down behind the head, step by step
        on("head", "peak", PartPose.ZERO, box(-3.0f, -7.2f, 3.2f, 6, 6, 2, 0.12f));
        on("head", "point", PartPose.ZERO, box(-2.0f, -6.2f, 5.0f, 4, 5, 1, 0.08f));
        on("head", "tip", PartPose.ZERO, box(-1.0f, -4.6f, 6.0f, 2, 4, 1, 0.0f));
        on("chest", "coat", PartPose.ZERO, box(-3.5f, -11.0f, -2.0f, 7, 11, 4, 0.2f));
        on("chest", "scarf", PartPose.ZERO, box(-3.5f, -12.2f, -2.6f, 7, 2, 5, 0.3f));
        on("chest", "strap", PartPose.offsetAndRotation(0.0f, -5.8f, -2.4f, 0.0f, 0.0f, 0.62f), box(-0.5f, -6.0f, -0.5f, 1, 12, 1, 0.05f, 0.0f, -0.2f));
        on("hips", "belt", PartPose.ZERO, box(-3.5f, -2.2f, -2.0f, 7, 2, 4, 0.40f));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "_r" : "_l";
            boolean m = side > 0;
            upperArm = sided("arm" + s, "sleeve", PartPose.ZERO, upperArm, m, -1.5f, -1.4f, -1.5f, 3, 7, 3, 0.12f);
            cuff = sided("forearm" + s, "cuffed", PartPose.ZERO, cuff, m, -1.5f, -0.4f, -1.5f, 3, 3, 3, 0.25f);
            vambrace = sided("forearm" + s, "bracer", PartPose.ZERO, vambrace, m, -1.5f, 1.4f, -1.5f, 3, 4, 3, 0.02f);
            gauntlet = sided("hand" + s, "glove", PartPose.ZERO, gauntlet, m, -1.5f, -1.4f, -1.5f, 3, 3, 3, -0.08f);
            dome = sided("pauldron" + s, "cape", PartPose.offsetAndRotation(0.0f, 0.3f, 0.0f, 0.0f, 0.0f, 0.30f * side), dome, m, -2.0f, -1.2f, -2.0f, 4, 3, 4, 0.15f);
            lightLeg(side);
            tasset = sided("tasset" + s, "side", PartPose.offsetAndRotation(-0.3f * side, 0.0f, 0.0f, 0.0f, 0.0f, -0.14f * side), tasset, m, -0.5f, 0.0f, -2.0f, 1, 8, 4, -0.1f, 0.0f, 0.2f);
        }
        on("tasset_b", "skirt", PartPose.ZERO, box(-3.5f, 0.0f, 0.0f, 7, 9, 1, 0.0f, 0.0f, -0.2f));
        PartDefinition bell = on("hips", "bell", PartPose.offset(-4.4f, -0.4f, -1.6f), box(-0.5f, 0.0f, -0.5f, 1, 1, 1, -0.1f));
        bell.addOrReplaceChild("body", skin.box(skin.box(CubeListBuilder.create(), -1.0f, 0.0f, -1.0f, 2, 2, 2, 0.0f), -1.5f, 2.0f, -1.5f, 3, 1, 3, -0.1f), PartPose.offset(0.0f, 0.9f, 0.0f));
        pack();
        longsword(true);
        bow();
    }

    /** What a bell archer carries for the others: arrows, the poles of a stretcher, and a lamp to find the way home. */
    private void pack() {
        PartDefinition back = on("chest", "back", PartPose.offsetAndRotation(0.0f, -6.0f, 4.0f, 0.10f, 0.0f, 0.0f), CubeListBuilder.create());
        PartDefinition quiver = back.addOrReplaceChild("quiver", box(-1.5f, -5.0f, -1.5f, 3, 9, 3, 0.0f), PartPose.offsetAndRotation(-2.2f, 0.6f, 0.4f, 0.0f, 0.0f, -0.40f));
        quiver.addOrReplaceChild("arrows", box(-1.5f, -7.6f, -1.5f, 3, 3, 3, -0.25f, 0.0f, -0.25f), PartPose.ZERO);
        back.addOrReplaceChild("roll", box(-5.0f, -1.5f, -1.0f, 10, 3, 3, 0.0f), PartPose.offsetAndRotation(0.0f, 4.0f, 0.0f, 0.0f, 0.0f, 0.06f));
        PartDefinition staff = back.addOrReplaceChild("staff", box(-0.5f, -9.0f, -0.5f, 1, 14, 1, 0.0f), PartPose.offsetAndRotation(3.2f, -3.0f, 0.6f, -0.10f, 0.0f, 0.13f));
        int pole = skin.mark();
        staff.addOrReplaceChild("foot", again(pole, -0.5f, 0.0f, -0.5f, 1, 14, 1, -0.02f, false), PartPose.offset(0.0f, 4.8f, 0.0f));
        staff.addOrReplaceChild("crook", box(-0.5f, -0.5f, -4.0f, 1, 1, 4, -0.05f), PartPose.offsetAndRotation(0.0f, -8.8f, 0.4f, -0.25f, 0.0f, 0.0f));
        lantern(staff, "lamp", PartPose.offset(0.0f, -8.2f, -3.2f));
        back.addOrReplaceChild("pole", again(pole, -0.5f, -7.0f, -0.5f, 1, 14, 1, 0.1f, false), PartPose.offsetAndRotation(1.4f, -1.0f, 0.4f, 0.0f, 0.0f, 0.13f));
    }

    private void bow() {
        PartDefinition bow = on("hand_l", "bow", PartPose.ZERO, box(-0.5f, -2.0f, -0.5f, 1, 4, 1, 0.12f));
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "_u" : "_l";
            // Out and forward first, then back at the tips
            CubeListBuilder inner = side < 0 ? box(-0.5f, -5.0f, -0.5f, 1, 5, 1, 0.0f) : again(skin.mark(), -0.5f, 0.0f, -0.5f, 1, 5, 1, 0.0f, false);
            PartDefinition limb = bow.addOrReplaceChild("limb" + s, inner, PartPose.offsetAndRotation(0.0f, 1.8f * side, 0.0f, 0.62f * side, 0.0f, 0.0f));
            limb.addOrReplaceChild("tip", side < 0 ? box(-0.5f, -4.0f, -0.5f, 1, 4, 1, -0.15f, 0.0f, -0.15f)
                    : skin.box(CubeListBuilder.create(), -0.5f, 0.0f, -0.5f, 1, 4, 1, -0.15f, 0.0f, -0.15f), PartPose.offsetAndRotation(0.0f, 4.8f * side, 0.0f, -0.57f * side, 0.0f, 0.0f));
            bow.addOrReplaceChild("string" + s, side < 0 ? box(-0.5f, 0.0f, -0.5f, 1, 10, 1, -0.38f, 0.1f, -0.38f)
                    : skin.box(CubeListBuilder.create(), -0.5f, -10.0f, -0.5f, 1, 10, 1, -0.38f, 0.1f, -0.38f), PartPose.offset(0.0f, 9.8f * side, 3.0f));
        }
        PartDefinition arrow = on("hand_r", "arrow", LegionRig.TIPPED, box(-0.5f, -13.0f, -0.5f, 1, 13, 1, -0.3f, 0.0f, -0.3f));
        arrow.addOrReplaceChild("head", box(-0.5f, -14.5f, -0.5f, 1, 2, 1, -0.1f), PartPose.ZERO);
    }

    // ---- The standard-bearer --------------------------------------------------------------------------

    /**
     * Whoever carries the banner has no hand left for a visor, and has to be known by everybody: so the helmet stays
     * open, and across it stands a fan of white horsehair and gold.
     */
    private void standardBearer() {
        cloak(6, new int[]{3, 3, 3, 4, 0}, 4);
        faces();
        on("head", "skull", PartPose.ZERO, box(-3.5f, -8.2f, -3.5f, 7, 4, 7, 0.22f));
        on("head", "nape", PartPose.ZERO, box(-3.5f, -4.1f, -0.8f, 7, 5, 5, 0.17f, 0.15f, 0.0f));
        on("head", "flap_r", PartPose.ZERO, box(-4.0f, -4.4f, -2.7f, 1, 4, 2, -0.05f, 0.1f, 0.1f));
        on("head", "flap_l", PartPose.ZERO, again(skin.mark(), 3.0f, -4.4f, -2.7f, 1, 4, 2, -0.05f, 0.1f, 0.1f, true));
        on("head", "stem", PartPose.ZERO, box(-1.0f, -9.4f, -1.0f, 2, 1, 2, 0.1f));
        // Twice the texels, so that the outer edge can be round
        on("head", "fan", PartPose.ZERO, box(-13.0f, -20.4f, -0.5f, 26, 16, 1, -6.5f, -4.0f, -0.3f));
        // Seen from the side the fan would be a line; this is the thick of it
        on("head", "brush", PartPose.ZERO, box(-1.0f, -14.0f, -1.5f, 2, 6, 3, -0.3f, 0.0f, -0.2f));

        on("chest", "coat", PartPose.ZERO, box(-4.0f, -11.0f, -2.5f, 8, 11, 5, 0.1f));
        on("chest", "gorget", PartPose.ZERO, box(-2.5f, -12.6f, -2.5f, 5, 2, 5, 0.75f, 0.1f, 0.7f));
        // A short cape over both shoulders, with the harness coming out below it
        on("chest", "capelet", PartPose.ZERO, box(-5.0f, -11.6f, -3.0f, 10, 4, 6, 0.15f, 0.1f, 0.2f));
        on("chest", "emblem", PartPose.offset(0.0f, -9.6f, -3.5f), box(-1.0f, -1.5f, -0.5f, 2, 3, 1, 0.1f));
        on("chest", "strap_a", PartPose.offsetAndRotation(0.4f, -3.8f, -2.75f, 0.0f, 0.0f, 0.72f), box(-0.5f, -5.0f, -0.5f, 1, 10, 1, 0.1f, 0.0f, -0.25f));
        on("chest", "strap_b", PartPose.offsetAndRotation(-3.1f, -4.6f, -2.80f, 0.0f, 0.0f, -0.08f), again(skin.mark(), -0.5f, -5.0f, -0.5f, 1, 10, 1, 0.08f, -0.6f, -0.25f, false));
        on("hips", "belt", PartPose.ZERO, box(-4, -2.4f, -2.5f, 8, 2, 5, 0.32f));
        // The cup that takes the weight of the pole
        on("hips", "cup", PartPose.offset(-2.9f, -0.2f, -4.4f), box(-1.5f, -1.5f, -1.5f, 3, 3, 3, -0.1f));
        lantern(bones.get("hips"), "lamp", PartPose.offsetAndRotation(3.0f, -1.5f, -4.4f, 0.0f, 0.35f, 0.0f));
        for (int side = -1; side <= 1; side += 2) {
            plateArm(side);
            lightLeg(side);
            String s = side < 0 ? "_r" : "_l";
            dome = sided("pauldron" + s, "cape", PartPose.offsetAndRotation(0.1f * side, 0.5f, 0.0f, 0.0f, 0.0f, 0.26f * side), dome, side > 0, -2.0f, -1.5f, -2.5f, 4, 4, 5, 0.12f);
            tasset = sided("tasset" + s, "side", PartPose.offsetAndRotation(0.1f * side, 0.0f, 0.0f, 0.0f, 0.0f, -0.09f * side), tasset, side > 0, -0.5f, 0.0f, -2.5f, 1, 10, 5, -0.1f, 0.0f, 0.1f);
        }
        skirt(10);
        longsword(false);
        on("hand_r", "weapon", LegionRig.TIPPED, CubeListBuilder.create());
        swordParts(bones.get("hand_r").getChild("weapon"));
    }

    // ---- What they share ------------------------------------------------------------------------------

    /**
     * Cloth in lengths, each a middle and two sides that are bent around the body. The front of a box is the lining,
     * its back is what the world sees.
     */
    private void cloak(int middle, int[] sides, int lengths) {
        for (int i = 0; i < lengths; i++) {
            float thin = -0.30f + 0.015f * i;
            on("cloak_" + i, "middle", PartPose.ZERO, box(-middle / 2.0f, 0.0f, 0.0f, middle, 5, 1, 0.03f * i, -0.10f, thin));
            if (sides[i] > 0) {
                float turn = 0.52f - 0.05f * i;
                float edge = middle / 2.0f - 0.12f;
                on("cloak_" + i, "side_r", PartPose.offsetAndRotation(-edge, 0.0f, 0.0f, 0.0f, turn * -1.0f, 0.045f), box(-sides[i], 0.0f, 0.0f, sides[i], 5, 1, 0.0f, -0.10f, thin - 0.01f));
                on("cloak_" + i, "side_l", PartPose.offsetAndRotation(edge, 0.0f, 0.0f, 0.0f, turn, -0.045f), again(skin.mark(), 0.0f, 0.0f, 0.0f, sides[i], 5, 1, 0.0f, -0.10f, thin - 0.01f, true));
            }
        }
    }

    private int blade;
    private int guard;
    private int grip;
    private int pommel;

    /** A sword at the left hip, and for those whose hands are full of something else also the one they draw. */
    private void longsword(boolean drawn) {
        PartDefinition scabbard = on("hips", "scabbard", PartPose.offsetAndRotation(5.0f, -1.4f, -0.8f, 0.62f, 0.0f, -0.10f), box(-0.5f, 0.0f, -1.0f, 1, 16, 2, 0.12f));
        if (drawn) {
            PartDefinition hilt = scabbard.addOrReplaceChild("hilt", CubeListBuilder.create(), PartPose.rotation((float) Math.PI, 0.0f, 0.0f));
            hiltParts(hilt, 0.0f);
            swordParts(on("hand_r", "sword", LegionRig.TIPPED, CubeListBuilder.create()));
        }
    }

    private void swordParts(PartDefinition sword) {
        hiltParts(sword, -1.8f);
        sword.addOrReplaceChild("blade", box(-0.5f, -19.0f, -1.0f, 1, 17, 2, -0.22f, 0.0f, -0.05f), PartPose.ZERO);
        sword.addOrReplaceChild("point", box(-0.5f, -20.6f, -0.5f, 1, 2, 1, -0.24f, 0.0f, 0.1f), PartPose.ZERO);
    }

    private void hiltParts(PartDefinition to, float at) {
        boolean first = guard == 0;
        CubeListBuilder cross = first ? box(-0.5f, at - 0.5f, -3.0f, 1, 1, 6, 0.1f) : again(guard, -0.5f, at - 0.5f, -3.0f, 1, 1, 6, 0.1f, false);
        guard = first ? skin.mark() : guard;
        to.addOrReplaceChild("guard", cross, PartPose.ZERO);
        CubeListBuilder hold = first ? box(-0.5f, at + 0.5f, -0.5f, 1, 4, 1, 0.02f) : again(grip, -0.5f, at + 0.5f, -0.5f, 1, 4, 1, 0.02f, false);
        grip = first ? skin.mark() : grip;
        to.addOrReplaceChild("grip", hold, PartPose.ZERO);
        CubeListBuilder end = first ? box(-1.0f, at + 4.3f, -1.0f, 2, 1, 2, -0.2f, 0.1f, -0.2f) : again(pommel, -1.0f, at + 4.3f, -1.0f, 2, 1, 2, -0.2f, 0.1f, -0.2f, false);
        pommel = first ? skin.mark() : pommel;
        to.addOrReplaceChild("pommel", end, PartPose.ZERO);
    }

    /** Three and a half blocks of white wood and gold, thickest before the hand, with a small lamp under the point. */
    private void lance() {
        PartDefinition lance = on("hand_r", "weapon", LegionRig.TIPPED, box(-0.5f, -3.0f, -0.5f, 1, 7, 1, 0.12f));
        lance.addOrReplaceChild("butt", box(-1.0f, 3.6f, -1.0f, 2, 10, 2, 0.05f, 0.0f, 0.05f), PartPose.ZERO);
        lance.addOrReplaceChild("shoe", box(-1.0f, 13.0f, -1.0f, 2, 2, 2, 0.2f, 0.0f, 0.2f), PartPose.ZERO);
        lance.addOrReplaceChild("vamplate", box(-3.0f, -3.4f, -3.0f, 6, 1, 6, 0.1f), PartPose.ZERO);
        lance.addOrReplaceChild("cone", box(-2.0f, -5.4f, -2.0f, 4, 2, 4, 0.12f), PartPose.ZERO);
        lance.addOrReplaceChild("cone_2", box(-1.5f, -7.4f, -1.5f, 3, 2, 3, 0.05f), PartPose.ZERO);
        lance.addOrReplaceChild("shaft", box(-1.0f, -20.0f, -1.0f, 2, 13, 2, 0.08f, 0.0f, 0.08f), PartPose.ZERO);
        lance.addOrReplaceChild("shaft_2", box(-1.0f, -32.8f, -1.0f, 2, 13, 2, -0.18f, 0.0f, -0.18f), PartPose.ZERO);
        lance.addOrReplaceChild("ring", box(-1.0f, -20.4f, -1.0f, 2, 1, 2, 0.25f, 0.0f, 0.25f), PartPose.ZERO);
        lance.addOrReplaceChild("ring_2", again(skin.mark(), -1.0f, -33.2f, -1.0f, 2, 1, 2, 0.12f, 0.0f, 0.12f, false), PartPose.ZERO);
        lance.addOrReplaceChild("head", box(-1.0f, -36.0f, -1.0f, 2, 3, 2, 0.0f, 0.0f, 0.0f), PartPose.ZERO);
        lance.addOrReplaceChild("point", box(-0.5f, -39.0f, -0.5f, 1, 3, 1, 0.08f, 0.0f, 0.08f), PartPose.ZERO);
        lance.addOrReplaceChild("arm", box(-0.5f, -31.0f, -3.0f, 1, 1, 3, -0.2f, -0.2f, 0.0f), PartPose.ZERO);
        lantern(lance, "lantern", PartPose.offset(0.0f, -30.5f, -2.8f));
        PartDefinition stub = on("hand_r", "stub", LegionRig.TIPPED, box(-0.5f, -2.0f, -0.5f, 1, 6, 1, 0.12f));
        stub.addOrReplaceChild("splinters", box(-1.0f, -8.0f, -1.0f, 2, 6, 2, 0.05f, 0.0f, 0.05f), PartPose.ZERO);
    }

    private void lantern(PartDefinition to, String name, PartPose at) {
        PartDefinition lamp = to.addOrReplaceChild(name, box(-0.5f, 0.0f, -0.5f, 1, 1, 1, -0.15f), at);
        lamp.addOrReplaceChild("cap", box(-1.5f, 0.8f, -1.5f, 3, 1, 3, 0.0f), PartPose.ZERO);
        lamp.addOrReplaceChild("flame", box(-1.0f, 1.8f, -1.0f, 2, 3, 2, 0.12f, 0.0f, 0.12f), PartPose.ZERO);
        lamp.addOrReplaceChild("base", box(-1.5f, 4.8f, -1.5f, 3, 1, 3, -0.15f, 0.0f, -0.15f), PartPose.ZERO);
    }

    private PartDefinition on(String bone, String name, PartPose pose, CubeListBuilder boxes) {
        return bones.get(bone).addOrReplaceChild(name, boxes, pose);
    }

    private CubeListBuilder box(float x, float y, float z, int w, int h, int d, float grow) {
        return skin.box(CubeListBuilder.create(), x, y, z, w, h, d, grow);
    }

    private CubeListBuilder box(float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ) {
        return skin.box(CubeListBuilder.create(), x, y, z, w, h, d, growX, growY, growZ);
    }

    private CubeListBuilder again(int mark, float x, float y, float z, int w, int h, int d, float grow, boolean mirror) {
        return again(mark, x, y, z, w, h, d, grow, grow, grow, mirror);
    }

    private CubeListBuilder again(int mark, float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ, boolean mirror) {
        return skin.reuse(mark).again(CubeListBuilder.create(), x, y, z, w, h, d, growX, growY, growZ, mirror);
    }

    private int sided(String bone, String name, PartPose pose, int mark, boolean mirror, float x, float y, float z, int w, int h, int d, float grow) {
        return sided(bone, name, pose, mark, mirror, x, y, z, w, h, d, grow, grow, grow);
    }

    /** The right one gets a picture of its own, the left one is its mirror image. */
    private int sided(String bone, String name, PartPose pose, int mark, boolean mirror, float x, float y, float z, int w, int h, int d,
                      float growX, float growY, float growZ) {
        if (mirror) {
            on(bone, name, pose, again(mark, x, y, z, w, h, d, growX, growY, growZ, true));
            return mark;
        }
        on(bone, name, pose, box(x, y, z, w, h, d, growX, growY, growZ));
        return skin.mark();
    }
}
