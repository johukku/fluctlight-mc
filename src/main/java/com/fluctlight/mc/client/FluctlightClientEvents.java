package com.fluctlight.mc.client;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.client.legion.BattleLights;
import com.fluctlight.mc.client.legion.LegionClientSetup;
import com.fluctlight.mc.client.legion.VillagerLiveryLayer;
import com.fluctlight.mc.core.GestureState;
import com.fluctlight.mc.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.Iterator;
import java.util.Map;

public final class FluctlightClientEvents {
    private static final double GESTURE_CUE_RANGE_SQ = 20.0 * 20.0;

    private FluctlightClientEvents() {
    }

    @EventBusSubscriber(modid = FluctlightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.TOSSED_ITEM.get(), ThrownItemRenderer::new);
            LegionClientSetup.registerRenderers(event);
        }

        @SubscribeEvent
        public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            LegionClientSetup.registerLayers(event);
        }

        @SubscribeEvent
        public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
            LegionClientSetup.addLayers(event);
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(LegionClientSetup::registerItemProperties);
        }

        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            event.register(FluctlightKeybinds.TOGGLE_VISION);
        }
    }

    @EventBusSubscriber(modid = FluctlightMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBus {
        private static boolean wasSneaking;
        private static boolean wasScreenOpen;

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            while (FluctlightKeybinds.TOGGLE_VISION.consumeClick()) {
                boolean enabled = FluctlightClientState.toggleVision();
                if (mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.translatable(enabled ? "message.flickermark.vision_on" : "message.flickermark.vision_off"),
                            true
                    );
                }
            }

            ClientLevel level = mc.level;
            if (level == null || mc.player == null) {
                return;
            }
            long gameTime = level.getGameTime();

            // Life Record dismissal (Sneak / ESC screen open / timeout)
            FluctlightClientState.ActiveLifeRecord record = FluctlightClientState.activeLifeRecord();
            boolean sneaking = mc.player.isShiftKeyDown();
            boolean screenOpen = mc.screen != null;
            if (record != null) {
                long age = gameTime - record.startGameTime();
                // Only a fresh press closes it: whoever was already sneaking or in a screen must still see it
                boolean pressed = (sneaking && !wasSneaking) || (screenOpen && !wasScreenOpen);
                if (age >= FluctlightClientState.LIFE_RECORD_DURATION_TICKS || (age >= 15 && pressed)) {
                    FluctlightClientState.dismissLifeRecord();
                }
            }
            wasSneaking = sneaking;
            wasScreenOpen = screenOpen;

            // Subtle ambient gesture cues (diegetic, low-noise)
            renderAmbientGestureCues(mc, level, gameTime);

            // Lamps, embers, splinters and dust of the armies
            BattleLights.tick(mc, level, gameTime);

            // Periodic cleanup of unloaded/dead synced mob views (supports differential sync)
            if ((gameTime & 31L) == 0L) {
                Iterator<Map.Entry<Integer, FluctlightClientState.SyncedMobView>> it =
                        FluctlightClientState.views().entrySet().iterator();
                while (it.hasNext()) {
                    Entity e = level.getEntity(it.next().getKey());
                    if (e == null || !e.isAlive()) {
                        it.remove();
                    }
                }
            }
        }

        private static void renderAmbientGestureCues(Minecraft mc, ClientLevel level, long gameTime) {
            if (mc.isPaused()) {
                return;
            }
            for (FluctlightClientState.SyncedMobView view : FluctlightClientState.views().values()) {
                GestureState gesture = view.gesture();
                if (gesture == GestureState.CALM) {
                    continue;
                }
                int phase = (int) ((gameTime + view.entityId()) & 0x7FFFFFFF);
                switch (gesture) {
                    case RESCUE_HESITATE -> {
                        if (phase % 6 != 0) continue;
                        Entity mob = level.getEntity(view.entityId());
                        if (mob == null || !mob.isAlive() || mc.player.distanceToSqr(mob) > GESTURE_CUE_RANGE_SQ) continue;
                        level.addParticle(ParticleTypes.WHITE_ASH,
                                mob.getX() + (level.random.nextDouble() - 0.5) * 0.3,
                                mob.getY() + mob.getBbHeight() + 0.15,
                                mob.getZ() + (level.random.nextDouble() - 0.5) * 0.3,
                                0.0, 0.015, 0.0);
                    }
                    case AVERTING -> {
                        if (phase % 14 != 0) continue;
                        Entity mob = level.getEntity(view.entityId());
                        if (mob == null || !mob.isAlive() || mc.player.distanceToSqr(mob) > GESTURE_CUE_RANGE_SQ) continue;
                        level.addParticle(ParticleTypes.ASH,
                                mob.getX() + (level.random.nextDouble() - 0.5) * 0.35,
                                mob.getY() + mob.getBbHeight() + 0.1,
                                mob.getZ() + (level.random.nextDouble() - 0.5) * 0.35,
                                0.0, -0.01, 0.0);
                    }
                    case NIGHT_VIGIL -> {
                        if (phase % 16 != 0) continue;
                        Entity mob = level.getEntity(view.entityId());
                        if (mob == null || !mob.isAlive() || mc.player.distanceToSqr(mob) > GESTURE_CUE_RANGE_SQ) continue;
                        level.addParticle(ParticleTypes.WHITE_ASH,
                                mob.getX() + (level.random.nextDouble() - 0.5) * 0.3,
                                mob.getY() + mob.getBbHeight() * 0.85,
                                mob.getZ() + (level.random.nextDouble() - 0.5) * 0.3,
                                0.0, 0.02, 0.0);
                    }
                    case FAREWELL_GIFT -> {
                        if (phase % 6 != 0) continue;
                        Entity mob = level.getEntity(view.entityId());
                        if (mob == null || !mob.isAlive() || mc.player.distanceToSqr(mob) > GESTURE_CUE_RANGE_SQ) continue;
                        level.addParticle(ParticleTypes.END_ROD,
                                mob.getX() + (level.random.nextDouble() - 0.5) * 0.45,
                                mob.getY() + mob.getBbHeight() * 0.55,
                                mob.getZ() + (level.random.nextDouble() - 0.5) * 0.45,
                                0.0, 0.015, 0.0);
                    }
                    default -> {
                    }
                }
            }
        }

        @SubscribeEvent
        public static void onRenderLevelStage(RenderLevelStageEvent event) {
            FluctlightVisionRenderer.render(event);
        }

        @SubscribeEvent
        public static void onRenderGui(RenderGuiEvent.Post event) {
            FluctlightHudOverlay.render(event.getGuiGraphics(), event.getPartialTick());
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            FluctlightClientState.clear();
            BattleLights.clear();
            VillagerLiveryLayer.clear();
        }

        @SubscribeEvent
        public static void onLeave(EntityLeaveLevelEvent event) {
            if (event.getLevel().isClientSide() && event.getEntity() instanceof Villager) {
                VillagerLiveryLayer.forget(event.getEntity().getId());
            }
        }
    }
}
