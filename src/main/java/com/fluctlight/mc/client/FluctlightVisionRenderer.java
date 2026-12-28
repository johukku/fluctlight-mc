package com.fluctlight.mc.client;

import com.fluctlight.mc.core.SoulArchetype;
import com.fluctlight.mc.network.FluctlightSyncPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * Renders Fluctlight Vision in 3D space:
 * - Synaptic Tethers (3D Bezier curves colored by λ sign & pulsing with target deficit x_j)
 * - Chest Core diamond indicator colored by self deficit x_i
 * - Fracture Ring (crimson jagged ring) / Stigma Halo (golden ring)
 * - Minimal billboard tag (λ value + archetype + [PRESERVED] mark)
 */
public final class FluctlightVisionRenderer {
    private static final int TETHER_SEGMENTS = 14;
    private static final long STALE_MS = 5000L;
    private static final double LABEL_DIST_SQ = 24.0 * 24.0;

    private FluctlightVisionRenderer() {
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return;
        }
        boolean visionOn = FluctlightClientState.isVisionEnabled();
        boolean hasVfx = !FluctlightClientState.activeVfx().isEmpty();
        if (!visionOn && !hasVfx) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float time = (level.getGameTime() + partial) * 0.15f;
        long now = System.currentTimeMillis();

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lineBuf = buffers.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        PoseStack.Pose linePose = poseStack.last();
        Matrix4f mat = linePose.pose();

        // Always render dramatic 3D fracture / crystallization VFX (even when Vision is OFF)
        if (hasVfx) {
            renderRewriteVfx(level, lineBuf, linePose, mat, partial, time);
        }

        if (!visionOn) {
            buffers.endBatch(RenderType.lines());
            poseStack.popPose();
            return;
        }

        for (Map.Entry<Integer, FluctlightClientState.SyncedMobView> entry : FluctlightClientState.views().entrySet()) {
            FluctlightClientState.SyncedMobView view = entry.getValue();
            if (now - view.lastUpdateMs() > STALE_MS) {
                FluctlightClientState.views().remove(entry.getKey());
                continue;
            }
            Entity mob = level.getEntity(view.entityId());
            if (mob == null || !mob.isAlive()) {
                continue;
            }

            Vec3 mobPos = mob.getPosition(partial);
            double coreY = mobPos.y + mob.getBbHeight() * 0.62;
            float baseCore = Math.max(0.48f, mob.getBbWidth() * 0.72f);
            float coreSize = baseCore + 0.10f * view.x() * Mth.sin(time * (1.2f + 2.5f * view.x()));

            // Chest Core outer wireframe + equator ring (clearly visible outside mob torso)
            int cr = Mth.clamp((int) (40 + 215 * view.x()), 0, 255);
            int cg = Mth.clamp((int) (230 * (1.0f - view.x() * 0.85f)), 0, 255);
            int cb = Mth.clamp((int) (255 * (1.0f - view.x())), 0, 255);
            drawOctahedron(lineBuf, linePose, mat, (float) mobPos.x, (float) coreY, (float) mobPos.z,
                    coreSize, cr, cg, cb, 255);
            drawRing(lineBuf, linePose, mat, (float) mobPos.x, (float) coreY, (float) mobPos.z,
                    baseCore * 0.92f, 12, false, time * 1.4f, cr, cg, cb, 240);

            // Fracture Ring (jagged crimson)
            if (view.fractureCount() > 0) {
                float fracRadius = Math.max(0.62f, mob.getBbWidth() * 0.90f);
                drawRing(lineBuf, linePose, mat, (float) mobPos.x, (float) coreY, (float) mobPos.z,
                        fracRadius, 12, true, time, 255, 42, 72, 245);
            }

            // Stigma Halo (golden crystal ring above head)
            if (view.stigmaLevel() > 0) {
                float haloY = (float) (mobPos.y + mob.getBbHeight() + 0.28);
                drawRing(lineBuf, linePose, mat, (float) mobPos.x, haloY, (float) mobPos.z,
                        0.34f + 0.06f * view.stigmaLevel(), 16, false, time, 255, 224, 110, 240);
            }

            // Synaptic Tethers
            float bestLambda = 0.0f;
            for (FluctlightSyncPayload.LinkEntry link : view.links()) {
                if (Math.abs(link.lambda()) > Math.abs(bestLambda)) {
                    bestLambda = link.lambda();
                }
                if (Math.abs(link.lambda()) < 0.15f) {
                    continue;
                }
                Entity target = level.getEntity(link.targetEntityId());
                if (target == null || !target.isAlive()) {
                    continue;
                }
                Vec3 tPos = target.getPosition(partial);
                double ty = tPos.y + target.getBbHeight() * 0.62;
                boolean positive = link.lambda() > 0.0f;
                float intensity = Mth.clamp(Math.abs(link.lambda()), 0.15f, 1.0f);
                float pulse = 0.5f + 0.5f * Mth.sin(time * (1.8f + 3.0f * link.targetX()));

                int lr, lg, lb, la;
                if (positive) {
                    lr = (int) Mth.lerp(pulse * link.targetX(), 59, 255);
                    lg = (int) Mth.lerp(pulse * link.targetX(), 232, 215);
                    lb = (int) Mth.lerp(pulse * link.targetX(), 255, 100);
                    la = (int) Mth.clamp(120 + 130 * intensity, 0, 255);
                } else {
                    lr = 255;
                    lg = (int) (30 * (1.0f - link.targetX()));
                    lb = (int) (60 * (1.0f - link.targetX() * 0.5f));
                    la = (int) Mth.clamp(130 + 125 * intensity, 0, 255);
                }

                drawBezierTether(lineBuf, linePose, mat,
                        (float) mobPos.x, (float) coreY, (float) mobPos.z,
                        (float) tPos.x, (float) ty, (float) tPos.z,
                        !positive, link.targetX(), time,
                        lr, lg, lb, la);
            }
        }

        buffers.endBatch(RenderType.lines());

        // Minimal billboard labels within 24m
        Font font = mc.font;
        for (FluctlightClientState.SyncedMobView view : FluctlightClientState.views().values()) {
            Entity mob = level.getEntity(view.entityId());
            if (mob == null || !mob.isAlive()) {
                continue;
            }
            if (mob.distanceToSqr(cam.x, cam.y, cam.z) > LABEL_DIST_SQ) {
                continue;
            }
            float bestLambda = 0.0f;
            for (FluctlightSyncPayload.LinkEntry link : view.links()) {
                if (Math.abs(link.lambda()) > Math.abs(bestLambda)) {
                    bestLambda = link.lambda();
                }
            }
            Vec3 mobPos = mob.getPosition(partial);
            SoulArchetype arch = view.archetype();
            String label = String.format("λ %+.2f | x %.2f [%s]%s",
                    bestLambda,
                    view.x(),
                    arch.tag(),
                    view.stigmaLevel() > 0 ? " ★" : "");

            poseStack.pushPose();
            poseStack.translate(mobPos.x, mobPos.y + mob.getBbHeight() + 0.62, mobPos.z);
            poseStack.mulPose(event.getCamera().rotation());
            poseStack.scale(0.025f, -0.025f, 0.025f);
            float halfW = font.width(label) * 0.5f;
            font.drawInBatch(label, -halfW, 0.0f, arch.colorArgb(), false,
                    poseStack.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x70000000, 0xF000F0);
            font.drawInBatch(label, -halfW, 0.0f, arch.colorArgb(), false,
                    poseStack.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            poseStack.popPose();
        }

        buffers.endBatch();
        poseStack.popPose();
    }

    private static void renderRewriteVfx(
            ClientLevel level, VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float partial, float time
    ) {
        long gameTime = level.getGameTime();
        for (FluctlightClientState.ActiveRewriteVfx vfx : FluctlightClientState.activeVfx()) {
            float age = (gameTime - vfx.startGameTime()) + partial;
            if (age >= FluctlightClientState.REWRITE_VFX_DURATION_TICKS) {
                FluctlightClientState.activeVfx().remove(vfx);
                continue;
            }
            if (age < 0.0f) {
                age = 0.0f;
            }
            float progress = Mth.clamp(age / (float) FluctlightClientState.REWRITE_VFX_DURATION_TICKS, 0.0f, 1.0f);
            float fade = 1.0f - progress;
            int alpha = Mth.clamp((int) (255 * fade), 0, 255);

            Entity mob = level.getEntity(vfx.entityId());
            Vec3 srcPos = mob != null
                    ? mob.getPosition(partial).add(0.0, mob.getBbHeight() * 0.62, 0.0)
                    : new Vec3(vfx.x(), vfx.y(), vfx.z());
            float headTopY = mob != null
                    ? (float) (mob.getPosition(partial).y + mob.getBbHeight())
                    : (float) (vfx.y() + 0.8);

            Entity target = vfx.targetEntityId() >= 0 ? level.getEntity(vfx.targetEntityId()) : null;
            Vec3 dstPos = target != null
                    ? target.getPosition(partial).add(0.0, target.getBbHeight() * 0.62, 0.0)
                    : null;

            if (vfx.crystallized()) {
                // Rising golden stigma rings (1 to 3 stacked rings)
                int rings = Math.max(1, Math.min(3, vfx.stigmaLevel()));
                for (int rIdx = 0; rIdx < rings; rIdx++) {
                    float ry = headTopY + 0.25f + rIdx * 0.22f + progress * 0.9f;
                    float rad = 0.35f + rIdx * 0.14f + progress * 0.35f;
                    drawRing(buf, pose, mat, (float) srcPos.x, ry, (float) srcPos.z,
                            rad, 18, false, time * 1.8f + rIdx, 255, 224, 96, alpha);
                }

                // Golden double-helix beam between mob and target
                if (dstPos != null) {
                    drawDoubleHelix(buf, pose, mat,
                            (float) srcPos.x, (float) srcPos.y, (float) srcPos.z,
                            (float) dstPos.x, (float) dstPos.y, (float) dstPos.z,
                            progress, time, alpha);
                }
            } else {
                // Expanding double crimson shockwave rings around chest core
                float rad1 = 0.45f + progress * 2.8f;
                float rad2 = 0.25f + progress * 1.9f;
                drawRing(buf, pose, mat, (float) srcPos.x, (float) srcPos.y, (float) srcPos.z,
                        rad1, 20, true, time * 2.5f, 255, 28, 60, alpha);
                drawRing(buf, pose, mat, (float) srcPos.x, (float) srcPos.y, (float) srcPos.z,
                        rad2, 16, true, -time * 2.0f, 180, 0, 32, alpha);

                // Tether snapping from midpoint in jagged crimson lightning
                if (dstPos != null) {
                    drawSnappingTether(buf, pose, mat,
                            (float) srcPos.x, (float) srcPos.y, (float) srcPos.z,
                            (float) dstPos.x, (float) dstPos.y, (float) dstPos.z,
                            progress, time, alpha);
                }
            }
        }
    }

    private static void drawDoubleHelix(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float progress, float time, int alpha
    ) {
        int segs = 20;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4f) return;
        float nx = dx / len, ny = dy / len, nz = dz / len;
        // Orthonormal basis perpendicular to (nx, ny, nz)
        float ux = Math.abs(ny) < 0.9f ? -nz : 0.0f;
        float uy = Math.abs(ny) < 0.9f ? 0.0f : nz;
        float uz = Math.abs(ny) < 0.9f ? nx : -ny;
        float uLen = Mth.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= uLen; uy /= uLen; uz /= uLen;
        float vx = ny * uz - nz * uy;
        float vy = nz * ux - nx * uz;
        float vz = nx * uy - ny * ux;

        float radius = 0.22f * (1.0f - 0.35f * progress);
        for (int strand = 0; strand < 2; strand++) {
            float phase = strand * Mth.PI;
            float prevX = 0, prevY = 0, prevZ = 0;
            for (int i = 0; i <= segs; i++) {
                float t = i / (float) segs;
                float env = Mth.sin(t * Mth.PI);
                float ang = t * Mth.TWO_PI * 2.5f - time * 3.0f + phase;
                float r = radius * env;
                float px = x0 + dx * t + (ux * Mth.cos(ang) + vx * Mth.sin(ang)) * r;
                float py = y0 + dy * t + (uy * Mth.cos(ang) + vy * Mth.sin(ang)) * r;
                float pz = z0 + dz * t + (uz * Mth.cos(ang) + vz * Mth.sin(ang)) * r;
                if (i > 0) {
                    emitLine(buf, pose, mat, prevX, prevY, prevZ, px, py, pz, 255, 224, 96, alpha);
                }
                prevX = px; prevY = py; prevZ = pz;
            }
        }
    }

    private static void drawSnappingTether(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float progress, float time, int alpha
    ) {
        // Each half retracts away from the midpoint (0.5 -> 0.0 and 0.5 -> 1.0)
        float halfEnd = Mth.clamp(0.48f * (1.0f - progress * 0.85f), 0.06f, 0.48f);
        drawJaggedSegment(buf, pose, mat, x0, y0, z0, x1, y1, z1, 0.0f, halfEnd, time, alpha);
        drawJaggedSegment(buf, pose, mat, x0, y0, z0, x1, y1, z1, 1.0f - halfEnd, 1.0f, time + 1.7f, alpha);
    }

    private static void drawJaggedSegment(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float tStart, float tEnd, float time, int alpha
    ) {
        int segs = 7;
        float prevX = 0, prevY = 0, prevZ = 0;
        for (int i = 0; i <= segs; i++) {
            float f = i / (float) segs;
            float t = Mth.lerp(f, tStart, tEnd);
            float jitter = (i == 0 || i == segs) ? 0.0f : (i % 2 == 0 ? 0.16f : -0.16f);
            float px = Mth.lerp(t, x0, x1) + jitter * Mth.cos(time * 4.0f + i);
            float py = Mth.lerp(t, y0, y1) + jitter;
            float pz = Mth.lerp(t, z0, z1) + jitter * Mth.sin(time * 4.0f + i);
            if (i > 0) {
                emitLine(buf, pose, mat, prevX, prevY, prevZ, px, py, pz, 255, 24, 56, alpha);
            }
            prevX = px; prevY = py; prevZ = pz;
        }
    }

    private static void drawBezierTether(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x2, float y2, float z2,
            boolean jagged, float targetX, float time,
            int r, int g, int b, int a
    ) {
        float mx = (x0 + x2) * 0.5f;
        float mz = (z0 + z2) * 0.5f;
        float arc = jagged ? -0.35f : 0.75f + 0.35f * targetX;
        float my = (y0 + y2) * 0.5f + arc;

        float prevX = x0, prevY = y0, prevZ = z0;
        for (int i = 1; i <= TETHER_SEGMENTS; i++) {
            float t = i / (float) TETHER_SEGMENTS;
            float inv = 1.0f - t;
            float bx = inv * inv * x0 + 2.0f * inv * t * mx + t * t * x2;
            float by = inv * inv * y0 + 2.0f * inv * t * my + t * t * y2;
            float bz = inv * inv * z0 + 2.0f * inv * t * mz + t * t * z2;

            float waveAmp = (jagged ? 0.14f : 0.04f + 0.12f * targetX) * Mth.sin(t * Mth.PI);
            if (jagged) {
                float spike = (i % 2 == 0 ? 1.0f : -1.0f) * waveAmp;
                by += spike;
                bx += spike * 0.4f * Mth.cos(time * 2.0f + i);
            } else {
                by += Mth.sin(time * 2.5f + t * 8.0f) * waveAmp;
            }

            emitLine(buf, pose, mat, prevX, prevY, prevZ, bx, by, bz, r, g, b, a);
            prevX = bx;
            prevY = by;
            prevZ = bz;
        }
    }

    private static void drawRing(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float cx, float cy, float cz, float radius, int segs,
            boolean jagged, float time, int r, int g, int b, int a
    ) {
        float prevX = 0, prevY = 0, prevZ = 0;
        for (int i = 0; i <= segs; i++) {
            float ang = (i / (float) segs) * Mth.TWO_PI + time * (jagged ? -0.35f : 0.25f);
            float rad = jagged ? radius + ((i % 2 == 0) ? 0.09f : -0.05f) : radius;
            float px = cx + Mth.cos(ang) * rad;
            float py = cy + (jagged ? Mth.sin(ang * 3.0f) * 0.04f : 0.0f);
            float pz = cz + Mth.sin(ang) * rad;
            if (i > 0) {
                emitLine(buf, pose, mat, prevX, prevY, prevZ, px, py, pz, r, g, b, a);
            }
            prevX = px;
            prevY = py;
            prevZ = pz;
        }
    }

    private static void drawOctahedron(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float cx, float cy, float cz, float s,
            int r, int g, int b, int a
    ) {
        emitLine(buf, pose, mat, cx, cy + s, cz, cx + s, cy, cz, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy + s, cz, cx - s, cy, cz, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy + s, cz, cx, cy, cz + s, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy + s, cz, cx, cy, cz - s, r, g, b, a);

        emitLine(buf, pose, mat, cx, cy - s, cz, cx + s, cy, cz, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy - s, cz, cx - s, cy, cz, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy - s, cz, cx, cy, cz + s, r, g, b, a);
        emitLine(buf, pose, mat, cx, cy - s, cz, cx, cy, cz - s, r, g, b, a);
    }

    private static void emitLine(
            VertexConsumer buf, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int r, int g, int b, int a
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5f ? dx / len : 0.0f;
        float ny = len > 1e-5f ? dy / len : 1.0f;
        float nz = len > 1e-5f ? dz / len : 0.0f;

        buf.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
        buf.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz);
    }
}
