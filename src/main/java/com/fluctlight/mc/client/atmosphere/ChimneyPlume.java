package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.core.atmos.GorgeWeather;
import com.fluctlight.mc.core.atmos.Landmarks;
import com.fluctlight.mc.core.atmos.PlumeShape;
import com.fluctlight.mc.core.atmos.Wind;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Smoke that is still there two hundred blocks away, where particles have long been given up. */
final class ChimneyPlume {
    private static final ResourceLocation PUFF = ResourceLocation.withDefaultNamespace("textures/particle/big_smoke_3.png");
    private static final float THICK = 0.62f;
    private static final AABB[] ROOM = new AABB[Landmarks.CHIMNEYS.length];

    static {
        for (int i = 0; i < ROOM.length; i++) {
            Landmarks.Chimney c = Landmarks.CHIMNEYS[i];
            ROOM[i] = new AABB(c.x() - 52.0, c.y() - 4.0, c.z() - 52.0, c.x() + 52.0, c.y() + PlumeShape.TALL + 10.0, c.z() + 52.0);
        }
    }

    private ChimneyPlume() {
    }

    static void draw(ClientLevel level, Camera camera, Frustum frustum, float partial) {
        Vec3 eye = camera.getPosition();
        BufferBuilder buffer = null;
        for (int i = 0; i < ROOM.length; i++) {
            Landmarks.Chimney c = Landmarks.CHIMNEYS[i];
            // Without its chunk the chimney is not there either
            if (c.burning() && Glow.through(Math.max(0.0, Math.hypot(eye.x - c.x(), eye.z - c.z()) - 30.0)) > 0.0f && level.hasChunk((int) c.x() >> 4, (int) c.z() >> 4)
                    && frustum.isVisible(ROOM[i])) {
                if (buffer == null) {
                    buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                }
                plume(buffer, level, camera, c, i, level.getGameTime() % 1_000_000L + partial);
            }
        }
        MeshData mesh = buffer == null ? null : buffer.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, PUFF);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static void plume(BufferBuilder buffer, ClientLevel level, Camera camera, Landmarks.Chimney c, int chimney, double now) {
        Vec3 eye = camera.getPosition();
        double way = Wind.angle(level.getGameTime());
        double wind = Wind.strength(now);
        float night = GorgeWeather.night(level.getDayTime());
        float[] haze = RenderSystem.getShaderFogColor();
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        // The oldest first: the others stand in front of it for whoever looks up from the ground
        int oldest = 0;
        for (int p = 1; p < PlumeShape.PUFFS; p++) {
            oldest = PlumeShape.age(p, now, chimney) > PlumeShape.age(oldest, now, chimney) ? p : oldest;
        }
        for (int n = 0; n < PlumeShape.PUFFS; n++) {
            int puff = Math.floorMod(oldest - n, PlumeShape.PUFFS);
            double age = PlumeShape.age(puff, now, chimney);
            double off = PlumeShape.drift(age, wind);
            // Each goes its own way a little, or the whole would be a stack of plates
            double own = puff * 2.4;
            float x = (float) (c.x() + Math.cos(way) * off + Math.cos(own) * 3.0 * age - eye.x);
            float y = (float) (c.y() + PlumeShape.height(age) - eye.y);
            float z = (float) (c.z() + Math.sin(way) * off + Math.sin(own) * 3.0 * age - eye.z);
            float clear = Glow.through(Math.sqrt(x * x + y * y + z * z));
            float alpha = THICK * (float) PlumeShape.density(age) * clear;
            if (alpha < 0.01f) {
                continue;
            }
            float lit = night * (float) Math.max(0.0, 1.0 - age / PlumeShape.LIT);
            float grey = (0.30f + 0.16f * (float) age) * (1.0f - 0.72f * night);
            int colour = pack(mix(clear, haze[0], grey * 1.03f + 0.62f * lit), mix(clear, haze[1], grey * 0.98f + 0.24f * lit), mix(clear, haze[2], grey * 0.95f + 0.10f * lit), alpha);
            float r = (float) PlumeShape.width(age) * 0.5f;
            quad(buffer, x, y, z, left, up, r, puff, colour);
        }
    }

    private static void quad(BufferBuilder b, float x, float y, float z, Vector3f left, Vector3f up, float r, int puff, int colour) {
        // The same puff four ways round
        float u = (puff & 1) == 0 ? 0.0f : 1.0f;
        float v = (puff & 2) == 0 ? 0.0f : 1.0f;
        corner(b, x, y, z, left, up, -r, -r, u, 1.0f - v, colour);
        corner(b, x, y, z, left, up, -r, r, u, v, colour);
        corner(b, x, y, z, left, up, r, r, 1.0f - u, v, colour);
        corner(b, x, y, z, left, up, r, -r, 1.0f - u, 1.0f - v, colour);
    }

    private static void corner(BufferBuilder b, float x, float y, float z, Vector3f left, Vector3f up, float l, float h, float u, float v, int colour) {
        b.addVertex(x + left.x() * l + up.x() * h, y + left.y() * l + up.y() * h, z + left.z() * l + up.z() * h).setUv(u, v).setColor(colour);
    }

    private static float mix(float t, float a, float b) {
        return a + (b - a) * t;
    }

    private static int pack(float r, float g, float b, float a) {
        return channel(a) << 24 | channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(float c) {
        return Math.max(0, Math.min(255, (int) (c * 255.0f)));
    }
}
