package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.LegionClass;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bodies, plates and arms of the black iron, hung on the bones of {@link LegionRig}: volcanic glass in layers, a high
 * pointed collar, and a visor without a face. Everything that exists on both sides is built once, for the left side,
 * and mirrored with the same picture; the painter finds the mirrored ones by the {@code _r} in their path.
 *
 * <p>Points, curved edges and torn hems are cut out of thin plates by the texture, so a plate here is often larger
 * than what is seen of it.
 */
final class OrdvargKit {
    private static final PartPose HERE = PartPose.ZERO;

    private final Map<String, PartDefinition> bones;
    private final SkinAtlas skin;
    /** Places on the texture, in order, of what is being built, for building the same thing once more. */
    private final List<Integer> marks = new ArrayList<>();
    /** The next mark to take instead of a new place, or -1. */
    private int replay = -1;

    /** Position and size in texels; the growth on each side makes the real size from it. */
    private record Box(float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ) {
        /** To a place between two texels. */
        Box moved(float byX, float byY, float byZ) {
            return new Box(x + byX, y + byY, z + byZ, w, h, d, growX, growY, growZ);
        }
    }

    private OrdvargKit(Map<String, PartDefinition> bones, SkinAtlas skin) {
        this.bones = bones;
        this.skin = skin;
    }

    static void dress(LegionClass c, Map<String, PartDefinition> bones, SkinAtlas skin) {
        OrdvargKit kit = new OrdvargKit(bones, skin);
        switch (c) {
            case OBSIDIAN_VANGUARD -> kit.vanguard();
            case IRONGATE_HALBERDIER -> kit.halberdier();
            case OBSIDIAN_CLEAVER -> kit.cleaver();
            case SILENT_VOLLEY -> kit.volley();
            case STANDARD_BEARER -> kit.standardBearer();
            default -> throw new IllegalArgumentException(c.key());
        }
    }

    // ---- The four ---------------------------------------------------------------------------------------

    /** A wall with a man in it. */
    private void vanguard() {
        PartDefinition shield = one("hand_l", "shield", HERE);
        shield(shield);
        gladius(one("hand_r", "weapon", HERE));
        body(0.0f);
        face();

        PartDefinition head = bones.get("head");
        one(head, "dome", HERE, box(-4, -8, -4, 8, 2, 8, 0.35f));
        one(head, "hind", HERE, box(-4, -6, -2, 8, 6, 6, 0.25f));
        both(head, "cheek", HERE, box(3, -6, -4, 1, 6, 2, 0.3f));
        one(head, "crown", HERE, box(-3, -10, -3, 6, 2, 6, 0.3f, -0.35f, 0.3f));
        one("crest", "ridge", HERE, box(-1, -2, -4, 2, 2, 8, -0.4f, 0.0f, 0.5f));
        visor(-0.24f, 5, -5.05f);

        collar(0.36f);
        one("chest", "cuirass", HERE, box(-4, -11, -2, 8, 7, 4, 0.7f, 0.45f, 0.75f));
        both(bones.get("chest"), "prow", at(0, -10.6f, -3.75f, 0.10f, -0.26f, 0), box(0, 0, 0, 4, 6, 1, 0.1f, 0.0f, 0.0f));
        one("chest", "belly", HERE, box(-4, -4, -2, 8, 3, 4, 0.45f, 0.2f, 0.5f));
        one("chest", "belt", HERE, box(-4, -1, -2, 8, 2, 4, 0.6f, 0.0f, 0.65f));

        // Three lames, each under the one above, and an upright plate that guards the neck
        both("pauldron", "lame_low", at(0.6f, 0, 0, 0, 0, 0.34f), box(0, 0, -3, 4, 4, 6, -0.1f, 0.0f, -0.1f));
        both("pauldron", "lame_mid", at(0.2f, -0.2f, 0, 0, 0, 0.30f), box(-2, -2, -3, 6, 4, 6, 0.35f, 0.0f, 0.4f));
        both("pauldron", "lame_top", at(0, -0.4f, 0, 0, 0, 0.22f), box(-3, -3, -3, 6, 2, 6, 0.3f, 0.2f, 0.1f));
        both("pauldron", "guard", at(-1.2f, -2.8f, 0, 0, 0, 0.42f), box(0, -3, -3, 1, 3, 6, -0.25f, 0.0f, 0.0f));

        both("tasset", "hip_plate", at(0.3f, 0, 0, 0, 0, -0.20f), box(0, 0, -3, 1, 6, 6, -0.1f, 0.0f, -0.1f));
        both("tasset", "thigh_plate", at(-3.4f, 0, -2.9f, -0.10f, 0, 0), box(0, 0, -1, 4, 5, 1, -0.1f));
        one("tabard", "cloth", HERE, box(-2, 0, 0, 3, 6, 1, 0.3f, 0.1f, -0.35f).moved(0.5f, 0, 0));
        one("tabard_2", "hem", HERE, box(-2, 0, 0, 3, 4, 1, 0.3f, 0.0f, -0.35f).moved(0.5f, 0, 0));
        one("tasset_b", "rump", at(0, 0, 0.5f, 0.12f, 0, 0), box(-3, 0, 0, 6, 4, 1, 0.4f, 0.0f, -0.1f));

        // Too heavy to fly: three lengths of felt
        one("cloak_0", "cape", HERE, box(-5, 0, 0, 10, 5, 1, -0.1f, -0.1f, -0.2f));
        one("cloak_1", "cape_mid", HERE, box(-5, 0, 0, 10, 5, 1, 0.2f, -0.1f, -0.25f));
        one("cloak_2", "cape_hem", HERE, box(-5, 0, 0, 10, 5, 1, 0.5f, -0.1f, -0.3f));
    }

    /** A gate post: narrow, ridged, and as tall as he can be made. */
    private void halberdier() {
        halberd(one("hand_r", "weapon", HERE));
        body(-0.2f);
        face();

        PartDefinition head = bones.get("head");
        one(head, "dome", HERE, box(-4, -8, -4, 8, 2, 8, 0.05f, 0.3f, 0.2f));
        one(head, "hind", HERE, box(-4, -6, -2, 8, 6, 6, 0.0f, 0.1f, 0.15f));
        both(head, "cheek", HERE, box(3, -6, -4, 1, 6, 2, 0.1f, 0.2f, 0.2f));
        one(head, "tail", at(0, -1.2f, 3.6f, 0.55f, 0, 0), box(-3, 0, 0, 6, 3, 1, 0.3f, 0.0f, -0.2f));
        one("crest", "fin", HERE, sized(-0.35f, -7, -5, 0.7f, 7.4f, 12, 1, 8, 12));
        one("crest", "fin_core", HERE, sized(-0.3f, -5.0f, 2.6f, 0.6f, 5.0f, 0.8f, 1, 5, 1), sized(-0.3f, -6.9f, 5.2f, 0.6f, 1.7f, 0.8f, 1, 2, 1));
        both(bones.get("crest"), "wing", at(3.4f, 1.6f, 0.5f, -0.35f, 0.25f, 0.20f), sized(0, -4, -1.5f, 0.5f, 5, 4, 1, 5, 4));
        visor(-0.52f, 5, -5.9f);

        collar(0.16f);
        one("chest", "cuirass", HERE, box(-4, -11, -2, 8, 6, 4, 0.2f, 0.4f, 0.5f));
        both(bones.get("chest"), "prow", at(0, -10.9f, -3.7f, 0.06f, -0.42f, 0), box(0, 0, 0, 4, 7, 1, 0.15f, 0.0f, 0.0f));
        one("chest", "belly", HERE, box(-4, -5, -2, 8, 4, 4, -0.1f, 0.2f, 0.35f));
        one("chest", "belt", HERE, box(-4, -1, -2, 8, 1, 4, 0.35f, 0.15f, 0.5f));

        both("pauldron", "lame_low", at(0, 0, 0, 0, 0, 0.06f), box(-1, 1, -2, 3, 4, 4, 0.2f, 0.0f, 0.4f));
        both("pauldron", "lame_top", at(0, 0, 0, 0, 0, 0.30f), box(-2, -2, -2, 4, 3, 5, 0.3f, 0.2f, 0.1f).moved(0, 0, -0.5f));
        both("pauldron", "shard", at(1.7f, -1.2f, 0, 0, 0, 0.38f), sized(-0.4f, -5, -2.5f, 0.6f, 6, 5, 1, 6, 5));

        // A skirt of plates, two rows, the lower one under the upper one
        both("tasset", "skirt_low", at(0.25f, 3.4f, 0, 0, 0, -0.24f), box(-1, 0, -3, 1, 5, 5, 0.0f).moved(0, 0, 0.5f));
        both("tasset", "hip_plate", at(0.4f, 0, 0, 0, 0, -0.20f), box(-1, 0, -3, 1, 4, 6, 0.15f));
        both("tasset", "skirt_front", at(-3.7f, 3.4f, -2.5f, -0.16f, 0, 0), box(0, 0, -1, 4, 5, 1, -0.15f, 0.0f, -0.1f));
        both("tasset", "thigh_plate", at(-3.7f, 0, -2.7f, -0.14f, 0, 0), box(0, 0, -1, 4, 4, 1, 0.1f, 0.0f, -0.05f));
        one("tasset_b", "skirt_back", at(0, 3.4f, 0.4f, 0.16f, 0, 0), box(-3, 0, 0, 6, 5, 1, 0.5f, 0.0f, -0.1f));
        one("tasset_b", "rump", at(0, 0, 0.2f, 0.14f, 0, 0), box(-3, 0, 0, 6, 4, 1, 0.9f, 0.0f, 0.0f));
        one("tabard", "cloth", at(0, 0, -0.5f, 0, 0, 0), box(-1, 0, 0, 2, 6, 1, -0.05f, 0.1f, -0.35f));
        one("tabard_2", "hem", at(0, 0, -0.5f, 0, 0, 0), box(-1, 0, 0, 2, 5, 1, -0.05f, 0.0f, -0.35f));
    }

    /** All of it above the belt, and the sword longer than the man. */
    private void cleaver() {
        greatsword(one("hand_r", "weapon", HERE));
        body(0.0f);
        face();

        PartDefinition head = bones.get("head");
        one(head, "dome", HERE, box(-4, -8, -4, 8, 2, 8, 0.4f, 0.0f, 0.4f));
        one(head, "hind", HERE, box(-4, -6, -2, 8, 6, 6, 0.3f, 0.0f, 0.3f));
        both(head, "cheek", HERE, box(3, -6, -4, 1, 6, 2, 0.35f, 0.0f, 0.3f));
        one(head, "tail", at(0, -1.4f, 3.7f, 0.70f, 0, 0), box(-4, 0, 0, 8, 3, 1, 0.3f, 0.0f, -0.2f));
        one(head, "crown", HERE, box(-3, -9, -3, 6, 1, 7, 0.4f, 0.0f, 0.2f));
        one(head, "keel", at(0, -8.6f, -4.4f, 0.10f, 0, 0), box(-1, -1, 0, 2, 2, 8, -0.2f, 0.0f, 0.2f));
        one(head, "brow", at(0, -7.5f, -4.3f, -0.42f, 0, 0), box(-4, 0, -1, 8, 2, 1, 0.5f, 0.0f, -0.1f));
        // Out, then up and forward, like those of a bull
        PartDefinition[] horn = both(head, "horn", at(4.0f, -6.4f, -1.4f, 0, 0.18f, 0.12f), box(0, -1, -1, 4, 3, 3, 0.0f, -0.1f, -0.1f).moved(0, -0.5f, -0.5f));
        horn = both(horn, "horn_mid", at(3.6f, 0, 0, 0, 0.35f, -0.85f), box(0, -1, -1, 4, 2, 2, 0.0f, 0.1f, 0.1f));
        both(horn, "horn_tip", at(3.7f, 0, 0, 0, 0.35f, -0.60f), box(0, -1, -1, 4, 1, 1, 0.0f, 0.1f, 0.1f).moved(0, 0.5f, 0.5f));
        visor(-0.32f, 5, -5.2f);

        collar(0.44f);
        one("chest", "cuirass", HERE, box(-4, -11, -2, 8, 5, 4, 0.8f, 0.45f, 0.9f));
        both(bones.get("chest"), "prow", at(0, -10.7f, -3.9f, 0.22f, -0.24f, 0), box(0, 0, 0, 5, 5, 1, 0.0f));
        one("chest", "belt", HERE, box(-4, -2, -2, 8, 2, 4, 0.35f, 0.0f, 0.4f));

        // The shoulder that goes first carries more iron than the one that carries the sword
        side(1, "pauldron", "great_low", at(1.2f, 0.2f, 0, 0, 0, 0.42f), box(1, 0, -3, 4, 5, 7, 0.0f).moved(0, 0, -0.5f));
        side(1, "pauldron", "great_mid", at(0.4f, -0.4f, 0, 0, 0, 0.36f), box(-2, -2, -4, 8, 4, 8, 0.1f));
        side(1, "pauldron", "great_top", at(0, -0.6f, 0, 0, 0, 0.26f), box(-3, -4, -3, 7, 3, 6, 0.3f));
        side(1, "pauldron", "great_guard", at(-0.8f, -3.6f, 0, 0, 0, 0.35f), box(0, -4, -4, 1, 4, 8, -0.2f, 0.0f, 0.0f));
        for (int i = 0; i < 3; i++) {
            // Shards as they came out of the mountain, the middle one the tallest
            side(1, "pauldron", "spike_" + i, at(3.6f + 0.4f * (i & 1), -2.6f, 2.8f * (i - 1), 0.22f * (1 - i), 0.5f, 0.62f), box(-1, -4 - 2 * (i & 1), -1, 2, 4 + 2 * (i & 1), 2, -0.25f, 0.0f, -0.25f));
            side(1, "pauldron", "spike_tip_" + i, at(4.3f + 1.15f * (i & 1) + 1.9f, -5.7f - 1.6f * (i & 1), (2.8f + 0.9f) * (i - 1), 0.22f * (1 - i), 0.5f, 0.62f), box(-1, -1, -1, 1, 2, 1, -0.05f).moved(0.5f, 0, 0.5f));
        }
        side(-1, "pauldron", "lame_low", at(0.4f, 0, 0, 0, 0, 0.14f), box(-1, 1, -3, 5, 3, 6, 0.0f));
        side(-1, "pauldron", "lame_top", at(0, 0, 0, 0, 0, 0.26f), box(-2, -2, -3, 6, 3, 6, 0.35f));

        both("tasset", "side_cloth", at(0.35f, 0, 0, 0, 0, -0.10f), box(0, 0, -2, 1, 9, 5, -0.3f, 0.0f, 0.1f).moved(0, 0, -0.5f));
        one("tabard", "cloth", HERE, box(-3, 0, 0, 6, 6, 1, 0.0f, 0.1f, -0.35f));
        one("tabard_2", "hem", HERE, box(-3, 0, 0, 6, 7, 1, 0.0f, 0.0f, -0.35f));
        one("tasset_b", "train", at(0, 0, 0.1f, 0.05f, 0, 0), box(-4, 0, 0, 8, 11, 1, 0.2f, 0.0f, -0.35f));
    }

    /** Little iron, much gear. */
    private void volley() {
        PartDefinition weapon = one("hand_r", "weapon", HERE);
        crossbow(weapon);
        one(weapon, "string", at(0, -0.95f, -6.3f, 0, 0, 0));
        both(weapon.getChild("string"), "cord", at(0, 0, 0, 0, 0.36f, 0), sized(0, 0, 0, 6.6f, 0.25f, 0.25f, 7, 1, 1));
        PartDefinition bolt = one(weapon, "bolt", at(0, -1.0f, 0, 0, 0, 0));
        one(bolt, "quarrel", LegionRig.TIPPED, sized(-0.25f, -11.2f, -0.25f, 0.5f, 8.0f, 0.5f, 1, 8, 1));
        replay = 0;
        crossbow(one("chest", "slung", at(-1.0f, -5.5f, 7.0f, 1.45f, 0, 0.6f)));
        replay = -1;

        marks.clear();
        dirk(one("hand_r", "sword", LegionRig.TIPPED), true);
        PartDefinition scabbard = one("hips", "scabbard", at(4.9f, -0.4f, -0.6f, 0.62f, 0, -0.06f), box(0, 0, -1, 1, 8, 2, -0.05f, 0.0f, -0.05f));
        replay = 0;
        dirk(one(scabbard, "hilt", at(0.5f, -2.2f, 0, 0, 0, 0)), false);
        replay = -1;

        body(-0.1f);
        face();
        PartDefinition head = bones.get("head");
        one(head, "dome", HERE, box(-4, -8, -4, 8, 2, 8, 0.0f, 0.1f, 0.1f));
        // Leaning forward, like the hood it was made after
        one(head, "peak", at(0, -8.0f, 0.4f, 0.11f, 0, 0), box(-3, -2, -4, 6, 3, 7, -0.1f, -0.1f, 0.0f));
        one(head, "keel", at(0, -9.6f, 0.6f, 0.15f, 0, 0), box(-1, -1, -4, 2, 2, 7, -0.35f, 0.0f, 0.3f));
        one(head, "hind", HERE, box(-4, -6, -2, 8, 6, 6, -0.05f, 0.0f, 0.05f));
        both(head, "cheek", HERE, box(3, -6, -4, 1, 6, 2, 0.05f, 0.0f, 0.1f));
        one(head, "tail", at(0, -1.0f, 3.4f, 0.80f, 0, 0), box(-4, 0, 0, 8, 4, 1, 0.0f, 0.0f, -0.2f));
        visor(-0.38f, 4, -5.3f);

        collar(0.10f);
        one("chest", "cuirass", HERE, box(-4, -10, -2, 8, 5, 4, 0.15f, 0.2f, 0.4f));
        one("chest", "belt", HERE, box(-4, -2, -2, 8, 2, 4, 0.35f, -0.2f, 0.4f));
        one("chest", "strap", at(0, -7.2f, -2.62f, 0, 0, 0.72f), box(-6, -1, 0, 11, 1, 1, 0.0f, 0.15f, -0.3f));
        // The red cloth lies over both shoulders and falls behind
        one("chest", "mantle", HERE, box(-4, -12, -2, 8, 2, 4, 1.0f, 0.1f, 0.95f));
        both("pauldron", "drape", at(0.1f, 0, 0, 0, 0, 0.20f), box(-2, -1, -2, 4, 4, 5, 0.45f, 0.2f, 0.4f).moved(0, 0, -0.5f));
        one("cloak_0", "cape", at(0, 0, 0.3f, 0, 0, 0), box(-4, 0, 0, 8, 5, 1, 0.6f, -0.1f, -0.3f));
        one("cloak_1", "cape_hem", at(0, 0, 0.3f, 0, 0, 0), box(-4, 0, 0, 8, 4, 1, 0.7f, 0.1f, -0.3f));

        // What he carries: a box of bolts, and the great wheel that spans the bow, looking over the right shoulder
        PartDefinition pack = one("chest", "pack", at(1.6f, -8.0f, 3.9f, 0, 0, 0.16f), box(-3, -2, 0, 6, 9, 3, 0.0f));
        one(pack, "fletching", at(0, -2, 1.5f, 0, 0, 0), sized(-2.5f, -3.2f, -1.0f, 5, 3.4f, 0.4f, 10, 7, 1), sized(-2.5f, -2.6f, 0.4f, 5, 3.4f, 0.4f, 10, 7, 1));
        PartDefinition wheel = one("chest", "wheel", at(-4.9f, -13.2f, 4.6f, 0.06f, 0.22f, 0.2f), sized(-3.5f, -3.5f, -0.4f, 7, 7, 0.8f, 14, 14, 1));
        one(wheel, "hub", HERE, box(-1, -1, -1, 2, 2, 2, -0.1f, -0.1f, 0.1f));
        one(wheel, "axle", at(0, 0, 0.6f, 0, 0, 0), box(0, 0, 0, 1, 8, 1, 0.0f).moved(-0.5f, 0, -0.5f));

        both("tasset", "side_cloth", at(0.3f, 0, 0, 0, 0, -0.16f), box(0, 0, -2, 1, 6, 5, -0.15f, 0.0f, 0.1f).moved(0, 0, -0.5f));
        one("tabard", "cloth", HERE, box(-3, 0, 0, 6, 6, 1, 0.8f, 0.0f, -0.25f));
        one("tabard_2", "hem", HERE, box(-2, 0, 0, 4, 2, 1, 0.0f, 0.0f, -0.35f));
        one("tasset_b", "rump", at(0, 0, 0.1f, 0.10f, 0, 0), box(-3, 0, 0, 6, 7, 1, 0.9f, 0.0f, -0.25f));
    }

    /** The gatehouse on two legs: a flat helmet between two towers, and on the side of the pole a shoulder to lean it on. */
    private void standardBearer() {
        gladius(one("hand_r", "weapon", HERE));
        body(0.1f);
        face();

        PartDefinition head = bones.get("head");
        one(head, "dome", HERE, box(-4, -8, -4, 8, 2, 8, 0.2f, 0.0f, 0.25f));
        one(head, "hind", HERE, box(-4, -6, -2, 8, 6, 6, 0.15f, 0.0f, 0.2f));
        both(head, "cheek", HERE, box(3, -6, -4, 1, 6, 2, 0.2f, 0.0f, 0.25f));
        one(head, "lintel", HERE, box(-4, -10, -4, 8, 2, 8, -0.1f, 0.0f, -0.05f));
        // Two towers beside it, and between them nothing: that gap is seen from the other side of a field
        both(head, "tower", at(3.9f, 0, 0.2f, 0, 0, 0.05f), box(-1, -14, -2, 2, 9, 4, 0.1f, 0.0f, -0.2f));
        both(head, "battlement", at(3.9f, 0, 0.2f, 0, 0, 0.05f), box(-1, -15, -2, 2, 1, 4, 0.3f, 0.1f, 0.0f));
        visor(-0.30f, 5, -5.1f);
        // Torn off old banners, one for each that has fallen
        both(head, "strip", at(3.9f, -13.2f, 1.9f, 0.30f, 0.10f, 0.06f), box(-1, 0, 0, 2, 14, 1, 0.2f, 0.0f, -0.4f));
        one(head, "strip_mid", at(0, -9.6f, 3.9f, 0.26f, 0, 0), box(-2, 0, 0, 4, 12, 1, 0.1f, 0.0f, -0.4f));

        collar(0.24f);
        one("chest", "cuirass", HERE, box(-4, -11, -2, 8, 7, 4, 0.5f, 0.45f, 0.65f));
        both(bones.get("chest"), "prow", at(0, -10.6f, -3.6f, 0.10f, -0.28f, 0), box(0, 0, 0, 4, 6, 1, 0.05f, 0.0f, 0.0f));
        one("chest", "belly", HERE, box(-4, -4, -2, 8, 3, 4, 0.35f, 0.2f, 0.45f));
        one("chest", "belt", HERE, box(-4, -1, -2, 8, 2, 4, 0.5f, 0.0f, 0.6f));
        one("chest", "strap", at(0.3f, -5.2f, -4.1f, 0.06f, 0, -0.80f), box(-6, -1, 0, 12, 1, 1, 0.0f, 0.2f, -0.3f));
        one("hips", "cup", at(-2.9f, -0.2f, -4.4f, 0, 0, 0), box(-2, -1, -2, 3, 3, 3, -0.1f).moved(0.5f, -0.5f, 0.5f));

        side(-1, "pauldron", "great_low", at(1.0f, 0.2f, 0, 0, 0, 0.38f), box(1, 0, -3, 4, 5, 7, -0.1f).moved(0, 0, -0.5f));
        side(-1, "pauldron", "great_mid", at(0.3f, -0.4f, 0, 0, 0, 0.32f), box(-2, -2, -4, 7, 4, 8, 0.1f));
        side(-1, "pauldron", "great_top", at(0, -0.6f, 0, 0, 0, 0.24f), box(-3, -4, -3, 6, 3, 6, 0.3f));
        side(-1, "pauldron", "great_guard", at(-0.8f, -3.4f, 0, 0, 0, 0.35f), box(0, -3, -4, 1, 3, 8, -0.2f, 0.0f, 0.0f));
        side(1, "pauldron", "lame_low", at(0.2f, 0, 0, 0, 0, 0.10f), box(-1, 1, -2, 3, 4, 4, 0.25f, 0.0f, 0.5f));
        side(1, "pauldron", "lame_top", at(0, 0, 0, 0, 0, 0.26f), box(-2, -2, -2, 4, 3, 5, 0.4f, 0.2f, 0.3f).moved(0, 0, -0.5f));
        side(1, "pauldron", "strip_a", at(2.6f, 1.6f, -1.4f, 0, 0, -0.04f), box(0, 0, -1, 1, 9, 2, -0.35f, 0.0f, 0.1f));
        side(1, "pauldron", "strip_b", at(2.7f, 1.2f, 1.3f, 0, 0, 0.02f), box(0, 0, -1, 1, 7, 2, -0.35f, 0.0f, 0.1f));

        both("tasset", "hip_plate", at(0.3f, 0, 0, 0, 0, -0.20f), box(0, 0, -3, 1, 5, 6, -0.1f, 0.0f, -0.1f));
        both("tasset", "side_cloth", at(0.0f, 0, 0, 0, 0, -0.10f), box(0, 0, -2, 1, 11, 5, -0.3f, 0.0f, 0.0f).moved(0, 0, -0.5f));
        both("tasset", "thigh_plate", at(-3.4f, 0, -2.8f, -0.10f, 0, 0), box(0, 0, -1, 4, 5, 1, -0.1f));
        one("tabard", "cloth", HERE, box(-2, 0, 0, 3, 6, 1, 0.3f, 0.1f, -0.35f).moved(0.5f, 0, 0));
        one("tabard_2", "hem", HERE, box(-2, 0, 0, 3, 6, 1, 0.3f, 0.0f, -0.35f).moved(0.5f, 0, 0));
        one("tasset_b", "train", at(0, 0, 0.4f, 0.06f, 0, 0), box(-4, 0, 0, 8, 10, 1, 0.1f, 0.0f, -0.35f));

        one("cloak_0", "cape", HERE, box(-4, 0, 0, 8, 5, 1, 0.2f, -0.1f, -0.3f));
        one("cloak_1", "rag", HERE, box(-4, 0, 0, 8, 5, 1, 0.3f, -0.1f, -0.33f));
        one("cloak_2", "rag_low", HERE, box(-4, 0, 0, 8, 5, 1, 0.4f, -0.1f, -0.36f));
        one("cloak_3", "rag_hem", HERE, box(-4, 0, 0, 8, 5, 1, 0.5f, -0.1f, -0.38f));
    }

    // ---- What all of them have --------------------------------------------------------------------------

    /** Limbs and what is worn directly on them. */
    private void body(float bulk) {
        one("chest", "torso", HERE, box(-4, -11, -2, 8, 11, 4, bulk * 0.5f, 0.3f, 0.0f));
        both("thigh", "limb", HERE, box(-2, 0, -2, 4, 7, 4, -0.12f + bulk * 0.5f, 0.0f, -0.05f));
        both("thigh", "cuisse", HERE, box(-2, 1, -2, 4, 5, 2, 0.15f + bulk * 0.5f, 0.0f, 0.3f));
        both("shin", "greave", HERE, box(-2, 0, -2, 4, 6, 4, bulk * 0.6f, 0.0f, 0.05f));
        both("shin", "keel", at(0, 0.6f, -1.55f, 0, 0.785f, 0), box(-1, 0, -1, 2, 5, 2, -0.1f, 0.0f, -0.1f));
        both("shin", "knee", at(0, -0.1f, -2.35f, -0.25f, 0, 0.785f), box(-1, -1, -1, 2, 2, 1, 0.25f, 0.25f, 0.1f));
        both("foot", "sabaton", HERE, box(-2, -1, -4, 4, 2, 6, 0.1f + bulk * 0.3f, 0.0f, 0.0f).moved(0, 0.5f, 0));
        both("foot", "toe", at(0, 0.5f, -4.0f, 0, 0.785f, 0), box(-1, 0, -1, 2, 1, 2, 0.0f));

        both("arm", "sleeve", HERE, box(-2, -1, -2, 4, 7, 4, -0.3f + bulk * 0.3f, 0.0f, -0.25f));
        both("forearm", "elbow", at(0, 0.2f, 1.5f, 0, 0, 0.785f), box(-1, -1, -1, 2, 2, 2, 0.15f, 0.15f, -0.1f));
        both("forearm", "vambrace", HERE, box(-2, 0, -2, 4, 5, 4, -0.15f + bulk * 0.3f, 0.0f, -0.1f));
        both("forearm", "cuff", HERE, box(-2, 2, -2, 4, 2, 4, 0.25f + bulk * 0.3f, 0.0f, 0.3f));
        both("hand", "fist", HERE, box(-1, -1, -2, 3, 3, 3, 0.15f).moved(-0.5f, -0.5f, 0.5f));
    }

    /** Behind the visor there is always somebody. Three of them, with three kinds of brows and beards. */
    private void face() {
        PartDefinition head = bones.get("head");
        for (int i = 0; i < 3; i++) {
            one(head, "face_" + i, HERE, box(-4, -7, -4, 8, 7, 1, -0.45f, 0.0f, 0.0f).moved(0, 0, 0.45f));
        }
        for (int i = 0; i < 3; i++) {
            one(head, "hair_" + i, HERE, box(-4, -7, -4, 8, 7, 1, -0.38f, 0.05f, 0.0f).moved(0, 0, 0.38f));
        }
    }

    /**
     * Two plates that meet in a prow, two more above them, and between them a gap through which the furnace is seen.
     *
     * @param sweep how far the plates are turned back from the middle, as a negative angle
     * @param width of one of them
     * @param front where the prow is
     */
    private void visor(float sweep, int width, float front) {
        PartDefinition visor = bones.get("visor");
        one(visor, "slit", HERE, box(-3, -2, -4, 6, 3, 1, 0.1f, 0.0f, -0.3f).moved(0, 0, -0.4f));
        both(visor, "upper", at(0, -0.45f, front, 0.16f, sweep, 0), box(0, -2, 0, width, 2, 1, 0.0f, -0.1f, 0.0f));
        both(visor, "jaw", at(0, 0.25f, front, -0.10f, sweep, 0), box(0, 0, 0, width, 5, 1, 0.0f, 0.0f, -0.05f));
    }

    /** Shards that stand around the neck as high as the eyes. */
    private void collar(float open) {
        PartDefinition chest = bones.get("chest");
        one(chest, "collar_back", at(0, -10.6f, 2.9f, -open - 0.12f, 0, 0), box(-5, -9, 0, 10, 9, 1, 0.0f, 0.0f, -0.2f));
        both(chest, "collar", at(4.0f, -10.6f, 0.2f, 0, 0, open + 0.10f), box(0, -8, -3, 1, 8, 6, -0.2f, 0.0f, 0.0f));
        both(chest, "bevor", at(0, -10.8f, -3.9f, 0.20f + open * 0.4f, -0.38f, 0), box(0, -2, 0, 4, 3, 1, 0.15f, 0.0f, -0.15f));
    }

    // ---- Arms -------------------------------------------------------------------------------------------

    private void shield(PartDefinition shield) {
        one(shield, "board", at(0, 0, -2.4f, 0, 0, 0), box(-3, -11, -1, 6, 22, 1, 0.0f));
        both(shield, "wing", at(3.0f, 0, -2.4f, 0, -0.36f, 0), box(0, -11, -1, 4, 22, 1, 0.0f));
        one(shield, "spine", at(0, 0, -3.4f, 0, 0.785f, 0), box(-1, -9, -1, 2, 18, 2, -0.35f, 0.0f, -0.35f));
        one(shield, "boss", at(0, -1.5f, -3.5f, 0, 0, 0.785f), box(-2, -2, -1, 4, 4, 1, 0.1f), box(-1, -1, -2, 2, 2, 1, 0.1f));
        one(shield, "foot", at(0, 11, -2.4f, 0, 0, 0), box(-2, -1, -1, 4, 2, 1, 0.0f, 0.0f, 0.25f), box(-1, 1, -1, 2, 1, 1, -0.3f, 0.0f, 0.0f));
        one(shield, "grip", at(0, 0, -1.0f, 0, 0, 0), box(-3, -1, -1, 6, 2, 1, -0.2f));
    }

    private void gladius(PartDefinition weapon) {
        PartDefinition up = one(weapon, "gladius", LegionRig.TIPPED);
        one(up, "blade", HERE, sized(-0.35f, -14.5f, -1.4f, 0.7f, 12.0f, 2.8f, 1, 18, 4));
        one(up, "guard", HERE, box(-1, -3, -2, 2, 1, 4, -0.1f, 0.1f, 0.1f));
        one(up, "grip", HERE, box(-1, -2, -1, 2, 5, 2, -0.45f, 0.0f, -0.4f));
        one(up, "pommel", at(0, 3.2f, 0, 0.785f, 0, 0), box(-1, -1, -1, 2, 2, 2, -0.15f));
    }

    private void halberd(PartDefinition weapon) {
        PartDefinition up = one(weapon, "halberd", LegionRig.TIPPED);
        one(up, "moon", HERE, sized(-0.35f, -25.5f, -7.4f, 0.7f, 11.0f, 7.0f, 1, 22, 14));
        one(up, "point", HERE, sized(-0.35f, -31.5f, -1.5f, 0.7f, 9.0f, 3.0f, 1, 18, 6));
        // Seen along the edge, a cut out plate has no walls; these are inside, so that there is iron from every side
        one(up, "point_core", HERE, sized(-0.3f, -31.0f, -0.25f, 0.6f, 9.0f, 0.5f, 1, 9, 1));
        one(up, "moon_core", HERE, sized(-0.3f, -25.0f, -3.6f, 0.6f, 10.0f, 1.0f, 1, 10, 1));
        one(up, "fluke", HERE, sized(-0.35f, -22.5f, 0.6f, 0.7f, 6.0f, 5.0f, 1, 12, 10));
        one(up, "socket", HERE, box(-1, -23, -1, 2, 7, 2, -0.1f, 0.0f, -0.05f));
        CubeListBuilder pole = CubeListBuilder.create();
        place(pole, 1, box(-1, -17, -1, 1, 15, 1, 0.12f, 0.0f, 0.12f).moved(0.5f, 0, 0.5f));
        skin.again(pole, -0.5f, -2.0f, -0.5f, 1, 15, 1, 0.12f, 0.0f, 0.12f, false);
        up.addOrReplaceChild("pole", pole, HERE);
        one(up, "ring", HERE, box(-1, 11, -1, 2, 2, 2, -0.15f, 0.0f, -0.15f));
        one(up, "butt", at(0, 13, 0, 0, 0.785f, 0), box(-1, 0, -1, 2, 2, 2, -0.45f, 0.0f, -0.45f));
    }

    private void greatsword(PartDefinition weapon) {
        PartDefinition up = one(weapon, "greatsword", LegionRig.TIPPED);
        one(up, "slab", HERE, sized(-0.4f, -31.0f, -4.0f, 0.8f, 27.0f, 5.8f, 1, 54, 12));
        one(up, "back", HERE, box(-1, -25, 1, 2, 21, 1, -0.3f, 0.0f, 0.1f));
        one(up, "guard", HERE, box(-1, -4, -3, 2, 1, 5, 0.1f, 0.2f, 0.2f));
        one(up, "grip", HERE, box(-1, -3, -1, 2, 10, 2, -0.35f, 0.0f, -0.35f));
        one(up, "pommel", at(0, 7.6f, 0, 0.785f, 0, 0), box(-1, -1, -1, 2, 2, 2, 0.0f, 0.1f, 0.1f));
    }

    /** Built twice, once in the hand and once on the back. The string and the bolt only move with the one in the hand. */
    private void crossbow(PartDefinition weapon) {
        PartDefinition up = one(weapon, "crossbow", LegionRig.TIPPED);
        one(up, "stock", HERE, box(-1, -9, -1, 2, 11, 2, -0.1f, 0.0f, -0.1f));
        one(up, "butt", at(0, 1.6f, 0, -0.16f, 0, 0), box(-1, 0, -2, 2, 5, 3, -0.2f, 0.0f, 0.0f));
        PartDefinition[] limb = both(up, "limb", at(0.6f, -8.2f, 0.2f, 0, 0, 0.20f), box(0, -1, -1, 4, 2, 2, 0.0f, -0.25f, -0.3f));
        both(limb, "limb_tip", at(3.8f, 0, 0, 0, 0, 0.42f), box(0, -1, -1, 3, 1, 1, 0.2f, 0.05f, 0.1f).moved(0, 0.5f, 0.5f));
        one(up, "stirrup", HERE, box(-2, -12, 0, 4, 3, 1, -0.1f, 0.0f, -0.2f).moved(0, 0, -0.5f));
        both(up, "windlass", at(1.0f, 3.2f, -0.2f, 0, 0, 0), sized(0, -2.25f, -2.25f, 0.5f, 4.5f, 4.5f, 1, 9, 9));
        one(up, "tiller", HERE, box(-1, -5, -2, 1, 5, 1, -0.2f, 0.0f, 0.0f).moved(0.5f, 2.0f, -0.2f));
    }

    /** @param drawn with its blade, or only what looks out of the scabbard */
    private void dirk(PartDefinition to, boolean drawn) {
        one(to, "guard", HERE, box(-1, -2, -2, 2, 1, 3, -0.2f, 0.0f, 0.0f).moved(0, 0, 0.5f));
        one(to, "grip", at(0, -1.5f, 0, drawn ? 0.0f : (float) Math.PI, 0, 0), box(-1, 0, -1, 2, 4, 2, -0.5f, 0.0f, -0.45f));
        if (drawn) {
            one(to, "blade", HERE, sized(-0.3f, -12.0f, -1.0f, 0.6f, 10.2f, 2.0f, 1, 15, 3));
        }
    }

    // ---- Tools ------------------------------------------------------------------------------------------

    private static PartPose at(float x, float y, float z, float turnX, float turnY, float turnZ) {
        return PartPose.offsetAndRotation(x, y, z, turnX, turnY, turnZ);
    }

    private static Box box(float x, float y, float z, int w, int h, int d, float grow) {
        return new Box(x, y, z, w, h, d, grow, grow, grow);
    }

    private static Box box(float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ) {
        return new Box(x, y, z, w, h, d, growX, growY, growZ);
    }

    /** A box of any size with a picture of any size on it: twice the texels for edges that have to curve. */
    private static Box sized(float x, float y, float z, float w, float h, float d, int texelsX, int texelsY, int texelsZ) {
        return new Box(x + (w - texelsX) / 2.0f, y + (h - texelsY) / 2.0f, z + (d - texelsZ) / 2.0f, texelsX, texelsY, texelsZ,
                (w - texelsX) / 2.0f, (h - texelsY) / 2.0f, (d - texelsZ) / 2.0f);
    }

    private PartDefinition one(String bone, String name, PartPose pose, Box... boxes) {
        return one(bones.get(bone), name, pose, boxes);
    }

    private PartDefinition one(PartDefinition to, String name, PartPose pose, Box... boxes) {
        CubeListBuilder cubes = CubeListBuilder.create();
        for (Box b : boxes) {
            place(cubes, 1, b);
        }
        return to.addOrReplaceChild(name, cubes, pose);
    }

    /** On the bones of both sides. */
    private void both(String bone, String name, PartPose pose, Box... boxes) {
        both(new PartDefinition[]{bones.get(bone + "_r"), bones.get(bone + "_l")}, name, name, pose, boxes);
    }

    /** To both sides of the middle of one part. */
    private PartDefinition[] both(PartDefinition to, String name, PartPose pose, Box... boxes) {
        return both(new PartDefinition[]{to, to}, name + "_r", name + "_l", pose, boxes);
    }

    private PartDefinition[] both(PartDefinition[] to, String name, PartPose pose, Box... boxes) {
        return both(to, name, name, pose, boxes);
    }

    private PartDefinition[] both(PartDefinition[] to, String nameRight, String nameLeft, PartPose pose, Box... boxes) {
        CubeListBuilder left = CubeListBuilder.create();
        CubeListBuilder right = CubeListBuilder.create();
        for (Box b : boxes) {
            place(left, 1, b);
            again(right, -1, b);
        }
        return new PartDefinition[]{to[0].addOrReplaceChild(nameRight, right, mirrored(pose)), to[1].addOrReplaceChild(nameLeft, left, pose)};
    }

    /** On one side only, but described as if it were the left one. */
    private void side(int sign, String bone, String name, PartPose pose, Box box) {
        CubeListBuilder cubes = CubeListBuilder.create();
        place(cubes, sign, box);
        bones.get(bone + (sign < 0 ? "_r" : "_l")).addOrReplaceChild(name, cubes, sign < 0 ? mirrored(pose) : pose);
    }

    private static PartPose mirrored(PartPose p) {
        return PartPose.offsetAndRotation(-p.x, p.y, p.z, p.xRot, -p.yRot, -p.zRot);
    }

    private void place(CubeListBuilder to, int sign, Box b) {
        if (replay >= 0) {
            skin.reuse(marks.get(replay++));
        } else {
            skin.box(CubeListBuilder.create(), 0, 0, 0, b.w, b.h, b.d, 0);
            marks.add(skin.mark());
        }
        again(to, sign, b);
    }

    private void again(CubeListBuilder to, int sign, Box b) {
        skin.again(to, sign < 0 ? -b.x - b.w : b.x, b.y, b.z, b.w, b.h, b.d, b.growX, b.growY, b.growZ, sign < 0);
    }
}
