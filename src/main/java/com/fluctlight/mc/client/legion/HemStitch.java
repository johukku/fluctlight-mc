package com.fluctlight.mc.client.legion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * One row of running stitches along the lower edge of a cloth, in the yarn of the village that mended it. Where the
 * edge is, the model itself says: the stitches go through the lowest piece of cloth that has a body, and move with it.
 */
final class HemStitch {
    /** Any picture will do that is white in the middle; the yarn has the color. */
    static final ResourceLocation YARN = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** In pixels: how long a stitch is seen, and how long the yarn is on the other side of the cloth. */
    private static final float STITCH = 1.0f;
    private static final float GAP = 0.55f;
    private static final float THICK = 0.42f;
    /** Above the lower edge. */
    private static final float UP = 0.75f;
    /** How far the yarn stands out of the cloth. */
    private static final float OUT = 0.07f;

    /** One piece of the lowest length of the cloth, as it lies in the space of its own bone. */
    private record Edge(ModelPart part, Bounds at) {
    }

    private final ModelPart[] bones;
    private final List<Edge> edges = new ArrayList<>();

    /**
     * @param above  the bones that carry the cloth, from the root downward
     * @param cloths the lengths of the cloth from top to bottom, each a child of the one before
     */
    HemStitch(ModelPart[] above, ModelPart... cloths) {
        int last = cloths.length - 1;
        while (last > 0 && pieces(cloths[last]).isEmpty()) {
            last--;
        }
        bones = new ModelPart[above.length + last + 1];
        System.arraycopy(above, 0, bones, 0, above.length);
        System.arraycopy(cloths, 0, bones, above.length, last + 1);
        for (String name : pieces(cloths[last])) {
            ModelPart piece = cloths[last].getChild(name);
            Bounds b = new Bounds();
            piece.visit(new PoseStack(), (pose, path, index, cube) -> {
                if (path.isEmpty()) {
                    cube.compile(new PoseStack().last(), b, 0, 0, -1);
                }
            });
            edges.add(new Edge(piece, b));
        }
    }

    boolean isEmpty() {
        return edges.isEmpty();
    }

    /** Names of the pieces of cloth that hang directly from this bone. */
    private static List<String> pieces(ModelPart bone) {
        List<String> out = new ArrayList<>();
        bone.visit(new PoseStack(), (pose, path, index, cube) -> {
            if (path.lastIndexOf('/') == 0 && !path.startsWith("/cloak_") && !path.startsWith("/tabard_") && !out.contains(path.substring(1))) {
                out.add(path.substring(1));
            }
        });
        return out;
    }

    void render(PoseStack poses, VertexConsumer buffer, int light, int overlay, int color) {
        poses.pushPose();
        for (ModelPart bone : bones) {
            if (!bone.visible) {
                poses.popPose();
                return;
            }
            bone.translateAndRotate(poses);
        }
        for (Edge e : edges) {
            if (!e.part.visible) {
                continue;
            }
            poses.pushPose();
            e.part.translateAndRotate(poses);
            Bounds b = e.at;
            int count = Math.max(1, Math.round((b.maxX - b.minX) / (STITCH + GAP)));
            float each = (b.maxX - b.minX) / count;
            float half = 0.5f * STITCH * Math.min(1.0f, each / (STITCH + GAP));
            for (int i = 0; i < count; i++) {
                float middle = b.minX + (i + 0.5f) * each;
                box(poses.last(), buffer, middle - half, b.maxY - UP - THICK, b.minZ - OUT, middle + half, b.maxY - UP, b.maxZ + OUT, light, overlay, color);
            }
            poses.popPose();
        }
        poses.popPose();
    }

    /** In pixels. */
    private static void box(PoseStack.Pose pose, VertexConsumer to, float x0, float y0, float z0, float x1, float y1, float z1, int light, int overlay, int color) {
        x0 /= 16.0f;
        y0 /= 16.0f;
        z0 /= 16.0f;
        x1 /= 16.0f;
        y1 /= 16.0f;
        z1 /= 16.0f;
        quad(pose, to, light, overlay, color, 0, 0, -1, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        quad(pose, to, light, overlay, color, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(pose, to, light, overlay, color, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(pose, to, light, overlay, color, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
        quad(pose, to, light, overlay, color, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(pose, to, light, overlay, color, 1, 0, 0, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer to, int light, int overlay, int color, float nx, float ny, float nz, float... at) {
        Vector3f normal = pose.transformNormal(nx, ny, nz, new Vector3f());
        Vector3f corner = new Vector3f();
        for (int i = 0; i < 12; i += 3) {
            pose.pose().transformPosition(at[i], at[i + 1], at[i + 2], corner);
            to.addVertex(corner.x, corner.y, corner.z, color, 0.5f, 0.5f, overlay, light, normal.x, normal.y, normal.z);
        }
    }

    /** Listens to a box being drawn, and only remembers how large it is, in pixels. */
    private static final class Bounds implements VertexConsumer {
        float minX = Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        float maxZ = -Float.MAX_VALUE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            minX = Math.min(minX, x * 16.0f);
            maxX = Math.max(maxX, x * 16.0f);
            maxY = Math.max(maxY, y * 16.0f);
            minZ = Math.min(minZ, z * 16.0f);
            maxZ = Math.max(maxZ, z * 16.0f);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
