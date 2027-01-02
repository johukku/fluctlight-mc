package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.atmos.Landmarks;
import com.fluctlight.mc.core.atmos.LitWindow;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.phys.Vec3;

import java.util.BitSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Windows that are lit one after the other when the sun goes. Only the glass shines; no block is ever changed. */
final class DuskWindows {
    private static final int RGB = 0xFFC873;
    private static final float BRIGHT = 0.52f;
    private static final int MOST = 2_000;
    /** So many panes are looked at in one tick, in turn, whether they are still there. */
    private static final int LOOKS = 24;
    private static final float OFF = 0.08f;

    private static CompletableFuture<List<LitWindow>> drawn;
    private static List<LitWindow> windows = List.of();
    private static final BitSet THERE = new BitSet();
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
    private static int next;

    private DuskWindows() {
    }

    static void reset() {
        THERE.clear();
        next = 0;
    }

    static void tick(ClientLevel level, Vec3 eye) {
        if (drawn == null) {
            drawn = CompletableFuture.supplyAsync(Landmarks::windows, Util.backgroundExecutor()).exceptionally(e -> {
                FluctlightMod.LOGGER.warn("The windows of the village stay dark", e);
                return List.of();
            });
        }
        if (windows.isEmpty()) {
            windows = drawn.getNow(List.of());
        }
        int n = Math.min(MOST, windows.size());
        for (int i = 0; i < Math.min(LOOKS, n); i++) {
            next = next + 1 < n ? next + 1 : 0;
            LitWindow w = windows.get(next);
            AT.set(w.x(), w.y(), w.z());
            THERE.set(next, level.hasChunkAt(AT) && level.getBlockState(AT).getBlock() instanceof IronBarsBlock);
        }
    }

    static void draw(ClientLevel level, Camera camera) {
        if (THERE.isEmpty()) {
            return;
        }
        Vec3 eye = camera.getPosition();
        long day = level.getDayTime();
        BufferBuilder buffer = null;
        for (int i = THERE.nextSetBit(0); i >= 0 && i < windows.size(); i = THERE.nextSetBit(i + 1)) {
            LitWindow w = windows.get(i);
            float glow = w.glow(day);
            if (glow <= 0.0f) {
                continue;
            }
            float x = (float) (w.x() - eye.x);
            float y = (float) (w.y() - eye.y);
            float z = (float) (w.z() - eye.z);
            int alpha = (int) (255.0f * BRIGHT * glow * Glow.through(Math.sqrt(x * x + y * y + z * z)));
            if (alpha <= 2) {
                continue;
            }
            if (buffer == null) {
                buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            }
            // On the side one looks at it from
            int colour = alpha << 24 | RGB;
            if (w.alongX()) {
                float at = z + 0.5f + (z + 0.5f < 0.0f ? OFF : -OFF);
                buffer.addVertex(x, y, at).setColor(colour);
                buffer.addVertex(x + 1.0f, y, at).setColor(colour);
                buffer.addVertex(x + 1.0f, y + 1.0f, at).setColor(colour);
                buffer.addVertex(x, y + 1.0f, at).setColor(colour);
            } else {
                float at = x + 0.5f + (x + 0.5f < 0.0f ? OFF : -OFF);
                buffer.addVertex(at, y, z).setColor(colour);
                buffer.addVertex(at, y, z + 1.0f).setColor(colour);
                buffer.addVertex(at, y + 1.0f, z + 1.0f).setColor(colour);
                buffer.addVertex(at, y + 1.0f, z).setColor(colour);
            }
        }
        MeshData mesh = buffer == null ? null : buffer.build();
        if (mesh == null) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
