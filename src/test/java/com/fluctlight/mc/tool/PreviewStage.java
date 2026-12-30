package com.fluctlight.mc.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

import java.awt.image.BufferedImage;
import java.util.function.BiConsumer;

/**
 * One view of a scene: takes the very quads the game would send to the graphics card and draws them with a depth
 * buffer and the two lamps that light entities in the game. Orthographic, so that proportions can be measured.
 */
final class PreviewStage {
    private static final int OVERSAMPLE = 3;
    // com.mojang.blaze3d.platform.Lighting, 1.21.1
    private static final float[] LAMP_0 = unit(0.2f, 1.0f, -0.7f);
    private static final float[] LAMP_1 = unit(-0.2f, 1.0f, 0.7f);

    private final int width;
    private final int height;
    private final int[] color;
    private final float[] depth;
    private final Matrix4f view;
    private final boolean night;

    /**
     * @param yaw    degrees; 0 looks into the face, 90 at its right side, 180 at its back
     * @param pitch  degrees from above
     * @param center height in blocks that is in the middle of the picture
     * @param span   blocks from the lower to the upper edge
     */
    PreviewStage(int width, int height, float yaw, float pitch, float center, float span, boolean night) {
        this.width = width * OVERSAMPLE;
        this.height = height * OVERSAMPLE;
        this.night = night;
        color = new int[this.width * this.height];
        depth = new float[this.width * this.height];
        java.util.Arrays.fill(depth, Float.NEGATIVE_INFINITY);
        for (int y = 0; y < this.height; y++) {
            float t = (float) y / this.height;
            int sky = night ? mix(0xFF10131C, 0xFF1D2230, t) : mix(0xFF7F8FA0, 0xFF5E6A5C, t);
            java.util.Arrays.fill(color, y * this.width, (y + 1) * this.width, sky);
        }
        float scale = this.height / span;
        // World: +y up, the figure looks toward -z. Screen: x right, y down, z toward the viewer
        view = new Matrix4f().translate(this.width / 2.0f, this.height / 2.0f, 0.0f).scale(scale, -scale, scale)
                .rotateX((float) Math.toRadians(pitch)).rotateY((float) Math.toRadians(180.0f + yaw))
                .translate(0.0f, -center, 0.0f);
    }

    /** Something drawn in world coordinates (blocks, y up). */
    void world(BufferedImage texture, boolean glowing, BiConsumer<PoseStack, VertexConsumer> draw) {
        PoseStack poses = new PoseStack();
        draw.accept(poses, new Quads(texture, glowing));
    }

    /** An entity model whose feet are at this place, just as LivingEntityRenderer sets it up; it looks toward -z. */
    void entity(BufferedImage texture, double x, double y, double z, boolean glowing, BiConsumer<PoseStack, VertexConsumer> draw) {
        world(texture, glowing, (poses, quads) -> {
            poses.translate(x, y, z);
            poses.scale(-1.0f, -1.0f, 1.0f);
            poses.translate(0.0f, -1.501f, 0.0f);
            draw.accept(poses, quads);
        });
    }

    BufferedImage develop() {
        int w = width / OVERSAMPLE;
        int h = height / OVERSAMPLE;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                for (int j = 0; j < OVERSAMPLE; j++) {
                    for (int i = 0; i < OVERSAMPLE; i++) {
                        int c = color[(y * OVERSAMPLE + j) * width + x * OVERSAMPLE + i];
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                    }
                }
                int n = OVERSAMPLE * OVERSAMPLE;
                out.setRGB(x, y, r / n << 16 | g / n << 8 | b / n);
            }
        }
        return out;
    }

    private final class Quads implements VertexConsumer {
        private final BufferedImage texture;
        private final boolean glowing;
        private final float[][] v = new float[4][];
        private int n;

        Quads(BufferedImage texture, boolean glowing) {
            this.texture = texture;
            this.glowing = glowing;
        }

        @Override
        public void addVertex(float x, float y, float z, int argb, float u, float w, int overlay, int light, float nx, float ny, float nz) {
            org.joml.Vector3f p = view.transformPosition(x, y, z, new org.joml.Vector3f());
            float shade = glowing ? 1.0f : Math.min(1.0f, 0.4f + 0.6f * Math.max(0.0f, dot(LAMP_0, nx, ny, nz)) + 0.6f * Math.max(0.0f, dot(LAMP_1, nx, ny, nz)));
            if (night && !glowing) {
                shade *= 0.32f;
            }
            v[n++] = new float[]{p.x, p.y, p.z, u, w, shade, Float.intBitsToFloat(argb)};
            if (n == 4) {
                n = 0;
                int tint = argb;
                triangle(v[0], v[1], v[2], tint);
                triangle(v[0], v[2], v[3], tint);
            }
        }

        private void triangle(float[] a, float[] b, float[] c, int tint) {
            float area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
            if (Math.abs(area) < 1e-6f) {
                return;
            }
            int x0 = Math.max(0, (int) Math.floor(Math.min(a[0], Math.min(b[0], c[0]))));
            int x1 = Math.min(width - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
            int y0 = Math.max(0, (int) Math.floor(Math.min(a[1], Math.min(b[1], c[1]))));
            int y1 = Math.min(height - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    float px = x + 0.5f;
                    float py = y + 0.5f;
                    float wb = ((px - a[0]) * (c[1] - a[1]) - (py - a[1]) * (c[0] - a[0])) / area;
                    float wc = ((b[0] - a[0]) * (py - a[1]) - (b[1] - a[1]) * (px - a[0])) / area;
                    float wa = 1.0f - wb - wc;
                    if (wa < 0.0f || wb < 0.0f || wc < 0.0f) {
                        continue;
                    }
                    int at = y * width + x;
                    float z = wa * a[2] + wb * b[2] + wc * c[2];
                    if (z < depth[at]) {
                        continue;
                    }
                    int texel = texel(wa * a[3] + wb * b[3] + wc * c[3], wa * a[4] + wb * b[4] + wc * c[4]);
                    int alpha = (texel >>> 24) * (tint >>> 24) / 255;
                    if (alpha < 26) {
                        continue; // cutout, as in the game
                    }
                    float shade = wa * a[5] + wb * b[5] + wc * c[5];
                    int lit = 0xFF000000 | channel(texel, tint, 16, shade) << 16 | channel(texel, tint, 8, shade) << 8 | channel(texel, tint, 0, shade);
                    color[at] = alpha >= 250 ? lit : mix(color[at], lit, alpha / 255.0f);
                    if (alpha >= 250) {
                        depth[at] = z;
                    }
                }
            }
        }

        private int texel(float u, float w) {
            if (texture == null) {
                return 0xFFB0B0B0;
            }
            int x = Math.max(0, Math.min(texture.getWidth() - 1, (int) Math.floor(u * texture.getWidth())));
            int y = Math.max(0, Math.min(texture.getHeight() - 1, (int) Math.floor(w * texture.getHeight())));
            return texture.getRGB(x, y);
        }

        // The model code only uses the call above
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

    private static int channel(int texel, int tint, int shift, float shade) {
        return Math.min(255, Math.round((texel >> shift & 255) * (tint >> shift & 255) / 255.0f * shade));
    }

    static int mix(int a, int b, float t) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out = out << 8 | Math.round((a >> shift & 255) * (1.0f - t) + (b >> shift & 255) * t);
        }
        return out;
    }

    private static float dot(float[] l, float x, float y, float z) {
        return l[0] * x + l[1] * y + l[2] * z;
    }

    private static float[] unit(float x, float y, float z) {
        float n = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / n, y / n, z / n};
    }
}
