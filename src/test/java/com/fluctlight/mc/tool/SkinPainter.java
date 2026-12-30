package com.fluctlight.mc.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * Paints the texture of a model by asking, for every texel, what is there: which part, which side, where on that side
 * and where on the body. Plates get their highlights and cloth its folds from the shape itself.
 */
final class SkinPainter {
    /** One texel of one side of one box. */
    static final class Texel {
        /** Path of the part, bones included: {@code hips/chest/cuirass}. */
        String part;
        /** Number of the box within the part. */
        int box;
        /** Which way this side looks: one of -x +x -y +y -z +z as 0 to 5. In the model +y is down and -z is the front. */
        int side;
        /** Column and row on this side, from its upper left corner as seen from outside, and how many there are. */
        int i, j, columns, rows;
        /** Middle of the texel in the resting pose, in pixels, in the same axes as the model (soles at y 24). */
        float x, y, z;

        boolean isEdge() {
            return i == 0 || j == 0 || i == columns - 1 || j == rows - 1;
        }

        /** Steady noise from 0 to 1 for this place; another salt gives another pattern. */
        float noise(int salt) {
            int h = (int) (x * 4.0f) * 374761393 + (int) (y * 4.0f) * 668265263 + (int) (z * 4.0f) * 1274126177 + salt * 1103515245 + side * 7919;
            h = (h ^ h >>> 13) * 1274126177;
            return ((h ^ h >>> 16) & 0xFFFF) / 65535.0f;
        }
    }

    /** @return the color as ARGB; 0 leaves the texel empty */
    interface Brush {
        int paint(Texel at);
    }

    private SkinPainter() {
    }

    static BufferedImage paint(ModelPart root, int width, int height, Brush brush) {
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        root.visit(new PoseStack(), (pose, path, index, cube) -> cube.compile(pose, new Collector(out, path, index, brush), 0, 0, -1));
        return out;
    }

    static void save(BufferedImage image, String path) throws IOException {
        File file = new File("src/main/resources/assets/flickermark/textures/" + path);
        file.getParentFile().mkdirs();
        ImageIO.write(image, "png", file);
        System.out.println(file);
    }

    static int argb(int a, float r, float g, float b) {
        return a << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    /** A color made lighter (above 1) or darker. */
    static int shade(int argb, float by) {
        return argb(argb >>> 24, (argb >> 16 & 255) * by, (argb >> 8 & 255) * by, (argb & 255) * by);
    }

    private static int clamp(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }

    private static final class Collector implements VertexConsumer {
        private final BufferedImage out;
        private final Texel t = new Texel();
        private final Brush brush;
        private final float[][] v = new float[4][];
        private int n;

        Collector(BufferedImage out, String path, int index, Brush brush) {
            this.out = out;
            this.brush = brush;
            t.part = path.startsWith("/") ? path.substring(1) : path;
            t.box = index;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float w, int overlay, int light, float nx, float ny, float nz) {
            v[n++] = new float[]{x * 16.0f, y * 16.0f, z * 16.0f, u * out.getWidth(), w * out.getHeight()};
            if (n < 4) {
                return;
            }
            n = 0;
            float ax = Math.abs(nx);
            float ay = Math.abs(ny);
            float az = Math.abs(nz);
            t.side = ax >= ay && ax >= az ? (nx < 0 ? 0 : 1) : ay >= az ? (ny < 0 ? 2 : 3) : nz < 0 ? 4 : 5;
            // Vertices come as (u2,v1) (u1,v1) (u1,v2) (u2,v2), or the other way round when mirrored
            float u0 = Math.min(v[0][3], v[1][3]);
            float u1 = Math.max(v[0][3], v[1][3]);
            float w0 = Math.min(v[0][4], v[2][4]);
            float w1 = Math.max(v[0][4], v[2][4]);
            float[] origin = at(u0, w0);
            float[] right = at(u1, w0);
            float[] down = at(u0, w1);
            t.columns = Math.round(u1 - u0);
            t.rows = Math.round(w1 - w0);
            for (t.j = 0; t.j < t.rows; t.j++) {
                for (t.i = 0; t.i < t.columns; t.i++) {
                    float s = (t.i + 0.5f) / t.columns;
                    float r = (t.j + 0.5f) / t.rows;
                    t.x = origin[0] + (right[0] - origin[0]) * s + (down[0] - origin[0]) * r;
                    t.y = origin[1] + (right[1] - origin[1]) * s + (down[1] - origin[1]) * r;
                    t.z = origin[2] + (right[2] - origin[2]) * s + (down[2] - origin[2]) * r;
                    int px = Math.round(u0) + t.i;
                    int py = Math.round(w0) + t.j;
                    if (px >= 0 && py >= 0 && px < out.getWidth() && py < out.getHeight()) {
                        out.setRGB(px, py, brush.paint(t));
                    }
                }
            }
        }

        private float[] at(float u, float w) {
            for (float[] p : v) {
                if (Math.abs(p[3] - u) < 1e-3f && Math.abs(p[4] - w) < 1e-3f) {
                    return p;
                }
            }
            return v[0];
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            throw new UnsupportedOperationException();
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float w) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int w) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int w) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
