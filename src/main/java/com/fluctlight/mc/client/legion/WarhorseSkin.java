package com.fluctlight.mc.client.legion;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Builds the parts of the horse from corners in fractions of a pixel, and finds them their places on a
 * {@link SkinAtlas}. A shape is described twice: the first time only its sizes are written down, so that the tall
 * boxes can be placed before the low ones and little of the sheet is lost.
 */
final class WarhorseSkin {
    /** Anything thinner is a sheet of cloth or hair: two sides, no rim. */
    private static final float SHEET = 0.35f;

    private final List<int[]> sizes = new ArrayList<>();
    private final Map<PartDefinition, float[]> origins = new IdentityHashMap<>();
    private SkinAtlas atlas;
    private int[] marks;
    private int next;
    private float flip = 1.0f;

    private WarhorseSkin() {
    }

    static LayerDefinition layer(int width, int height, BiConsumer<WarhorseSkin, PartDefinition> shape) {
        WarhorseSkin skin = new WarhorseSkin();
        shape.accept(skin, new MeshDefinition().getRoot());
        skin.settle(width, height);
        MeshDefinition mesh = new MeshDefinition();
        shape.accept(skin, mesh.getRoot());
        return LayerDefinition.create(mesh, width, height);
    }

    private void settle(int width, int height) {
        atlas = new SkinAtlas(width, height);
        marks = new int[sizes.size()];
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < marks.length; i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingInt(i -> -sizes.get(i)[1] - sizes.get(i)[2]));
        for (int i : order) {
            int[] s = sizes.get(i);
            atlas.box(CubeListBuilder.create(), 0.0f, 0.0f, 0.0f, s[0], s[1], s[2], 0.0f);
            marks[i] = atlas.mark();
        }
        next = 0;
    }

    /** The children of this part are placed by coordinates of the whole model instead of its own. */
    void origin(PartDefinition part, float y, float z) {
        origins.put(part, new float[]{y, z});
    }

    /** Describe the left half (+x); the right one gets the same boxes and the same picture, mirrored. */
    void pair(Consumer<String> half) {
        int first = next;
        half.accept("_l");
        next = first;
        flip = -1.0f;
        half.accept("_r");
        flip = 1.0f;
    }

    /**
     * @param rx degrees, as are the others
     * @param boxes each from one corner to the other, x y z x y z, relative to the pivot
     */
    PartDefinition part(PartDefinition parent, String name, float x, float y, float z, float rx, float ry, float rz, float[]... boxes) {
        CubeListBuilder cubes = CubeListBuilder.create();
        for (float[] b : boxes) {
            add(cubes, b);
        }
        float[] o = origins.getOrDefault(parent, new float[2]);
        return parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(x * flip, y - o[0], z - o[1],
                (float) Math.toRadians(rx), (float) Math.toRadians(ry) * flip, (float) Math.toRadians(rz) * flip));
    }

    private void add(CubeListBuilder to, float[] b) {
        int w = texels(b[3] - b[0]);
        int h = texels(b[4] - b[1]);
        int d = texels(b[5] - b[2]);
        int number = next++;
        if (atlas == null) {
            if (number == sizes.size()) {
                sizes.add(new int[]{w, h, d});
            }
            return;
        }
        float growX = (b[3] - b[0] - w) / 2.0f;
        float growY = (b[4] - b[1] - h) / 2.0f;
        float growZ = (b[5] - b[2] - d) / 2.0f;
        float left = flip > 0.0f ? b[0] : -b[3];
        atlas.reuse(marks[number]).again(to, left + growX, b[1] + growY, b[2] + growZ, w, h, d, growX, growY, growZ, flip < 0.0f);
    }

    private static int texels(float length) {
        return length < SHEET ? 0 : Math.max(1, Math.round(length));
    }

    static float[] box(float x0, float y0, float z0, float x1, float y1, float z1) {
        return new float[]{x0, y0, z0, x1, y1, z1};
    }
}
