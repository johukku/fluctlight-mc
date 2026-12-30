package com.fluctlight.mc.client.legion;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.HashMap;
import java.util.Map;

/**
 * The bones that every soldier has, and nothing on them. Both armies hang their bodies and plates on these; whoever
 * moves the bones need not know what hangs there. Pixels, y down, the soles at 24, the face toward -z, the right hand
 * at -x. Legs of 14 and a head of 8 make a figure of four and a half heads, taller and slimmer than a player.
 *
 * <p>Some parts have a meaning by their name. {@link LegionModel} shows and hides them, and a kit may leave out any:
 * <ul>
 * <li>{@code hand_r/weapon}: the main arm (lance, halberd, greatsword, crossbow, the sword of those who have no
 *     other). {@code hand_r/sword}: the sidearm of those who have one; {@code hips/scabbard/hilt} is the same sword
 *     while it is not in the hand. {@code hand_r/stub}: what is left of a lance just after it broke.</li>
 * <li>{@code hand_l/shield}: its outside toward -z, its top toward -y, its foot {@link #SHIELD_FOOT} below the hand.
 *     {@code hand_l/bow}: stave upright along y, bending toward +z, with {@code string_u} and {@code string_l} hinged
 *     at the ends of the limbs. {@code hand_r/arrow}: shown while the bow is drawn.</li>
 * <li>{@code hand_r/weapon/string}: the string of a crossbow, moved back along the stock by 3 when it is spanned;
 *     {@code hand_r/weapon/bolt}: seen while it is.</li>
 * <li>{@code chest/slung}: the main arm on the back while the sidearm is in the hand.</li>
 * <li>{@code head/face_N}: one of them is shown, chosen by the individual and tinted with its skin;
 *     {@code head/hair_N}: likewise, tinted with its hair. Any number of each, from 0 on.</li>
 * <li>{@code lantern} under a weapon: always hangs down.</li>
 * </ul>
 * Weapons are easiest built standing upright, point toward -y, edge toward -z, inside a part that is tipped forward
 * with {@link #TIPPED}: the grip then goes through the fist, the point toward -z, the edge toward +y.
 */
public final class LegionRig {
    public static final float HIPS = 10.0f;
    public static final float THIGH = 7.0f;
    /** From the knee to the sole; the ankle is {@link #ANKLE} above it. */
    public static final float SHIN = 7.0f;
    public static final float ANKLE = 1.5f;
    public static final float UPPER_ARM = 6.0f;
    public static final float FOREARM = 5.5f;
    /** Length of one of the five pieces of the cloak. */
    public static final float CLOAK = 4.6f;
    /** From the grip of a long shaft to its butt: this far above the ground is the hand that rests on it. */
    public static final float SHAFT_BUTT = 15.0f;
    public static final float SHIELD_FOOT = 13.0f;
    public static final PartPose TIPPED = PartPose.rotation((float) Math.PI / 2.0f, 0.0f, 0.0f);

    private LegionRig() {
    }

    /**
     * Bones by name: hips, chest, head, visor, crest, arm_r, forearm_r, hand_r, pauldron_r (and _l), thigh_r, shin_r,
     * foot_r (and _l), tabard, tabard_2, tasset_r, tasset_l, tasset_b, cloak_0 to cloak_4.
     */
    public static Map<String, PartDefinition> build(MeshDefinition mesh) {
        Map<String, PartDefinition> bones = new HashMap<>();
        PartDefinition hips = bone(bones, mesh.getRoot(), "hips", 0.0f, HIPS, 0.0f);
        PartDefinition chest = bone(bones, hips, "chest", 0.0f, 0.0f, 0.0f);
        PartDefinition head = bone(bones, chest, "head", 0.0f, -11.5f, 0.0f);
        // Hinged at the temples: turning it by a negative angle lifts the face plate over the brow
        bone(bones, head, "visor", 0.0f, -4.5f, 0.0f);
        bone(bones, head, "crest", 0.0f, -8.0f, 0.0f);
        for (int side = -1; side <= 1; side += 2) {
            String s = side < 0 ? "_r" : "_l";
            PartDefinition arm = bone(bones, chest, "arm" + s, 5.5f * side, -10.0f, 0.0f);
            PartDefinition forearm = bone(bones, arm, "forearm" + s, 0.0f, UPPER_ARM, 0.0f);
            // In the middle of the fist; the grip of a weapon goes through it, the point toward -z
            bone(bones, forearm, "hand" + s, 0.0f, FOREARM, 0.0f);
            bone(bones, chest, "pauldron" + s, 5.5f * side, -11.0f, 0.0f);
            PartDefinition thigh = bone(bones, hips, "thigh" + s, 2.1f * side, 0.0f, 0.0f);
            PartDefinition shin = bone(bones, thigh, "shin" + s, 0.0f, THIGH, 0.0f);
            bone(bones, shin, "foot" + s, 0.0f, SHIN - ANKLE, 0.0f);
            bone(bones, hips, "tasset" + s, 4.0f * side, -0.5f, 0.0f);
        }
        PartDefinition tabard = bone(bones, hips, "tabard", 0.0f, -0.5f, -2.4f);
        bone(bones, tabard, "tabard_2", 0.0f, 6.0f, 0.0f);
        bone(bones, hips, "tasset_b", 0.0f, -0.5f, 2.4f);
        PartDefinition above = chest;
        for (int i = 0; i < 5; i++) {
            above = i == 0 ? bone(bones, above, "cloak_0", 0.0f, -11.4f, 2.7f) : bone(bones, above, "cloak_" + i, 0.0f, CLOAK, 0.0f);
        }
        return bones;
    }

    private static PartDefinition bone(Map<String, PartDefinition> bones, PartDefinition parent, String name, float x, float y, float z) {
        PartDefinition made = parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));
        bones.put(name, made);
        return made;
    }
}
