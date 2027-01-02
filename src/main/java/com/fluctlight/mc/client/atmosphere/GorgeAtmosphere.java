package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.client.atmosphere.AtmosphereConfig.Strength;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Air, light and distance of the gorge, all of it on the screen of one player and none of it in the world. Anywhere but
 * in the frontier it does nothing.
 */
public final class GorgeAtmosphere {
    /** So many closed visors within this reach are a battle. */
    private static final int MANY = 12;
    private static final double REACH_SQ = 112.0 * 112.0;
    private static final long EVERY = 30L;

    private static ClientLevel here;
    private static long nextLook;
    private static boolean battle;

    private GorgeAtmosphere() {
    }

    static boolean isBattle() {
        return battle;
    }

    @EventBusSubscriber(modid = FluctlightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ModBus {
        @SubscribeEvent
        public static void onRegisterEffects(RegisterDimensionSpecialEffectsEvent event) {
            event.register(GorgeTint.FRONTIER, new FrontierEffects());
        }
    }

    @EventBusSubscriber(modid = FluctlightMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static final class GameBus {
        @SubscribeEvent
        public static void onFog(ViewportEvent.RenderFog event) {
            GorgeTint.haze(event);
        }

        @SubscribeEvent
        public static void onFogColor(ViewportEvent.ComputeFogColor event) {
            GorgeTint.tint(event);
        }

        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            ClientLevel level = GorgeTint.land();
            if (level != here) {
                here = level;
                nextLook = 0L;
                battle = false;
                FarSound.reset();
                DuskWindows.reset();
            }
            if (level == null || mc.player == null || mc.isPaused() || !level.tickRateManager().runsNormally()) {
                return;
            }
            Strength strength = GorgeTint.strength();
            if (strength == Strength.OFF) {
                return;
            }
            Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
            long now = level.getGameTime();
            if (now >= nextLook || now < nextLook - EVERY) {
                nextLook = now + EVERY;
                battle = look(level, eye);
            }
            AmbientMotes.tick(level, eye, strength, battle);
            FarSound.tick(level, eye, GorgeTint.share(strength), battle);
            DuskWindows.tick(level, eye);
        }

        @SubscribeEvent
        public static void onRender(RenderLevelStageEvent event) {
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
                return;
            }
            ClientLevel level = GorgeTint.land();
            if (level == null || ShaderPacks.inUse()) {
                return;
            }
            Strength strength = GorgeTint.strength();
            if (strength == Strength.OFF) {
                return;
            }
            DuskWindows.draw(level, event.getCamera());
            if (strength == Strength.FULL) {
                ChimneyPlume.draw(level, event.getCamera(), event.getFrustum(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
            }
        }
    }

    private static boolean look(ClientLevel level, Vec3 eye) {
        int closed = 0;
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof RetainerEntity soldier && soldier.isVisorDown() && !soldier.isHeldStill() && soldier.distanceToSqr(eye) < REACH_SQ && ++closed >= MANY) {
                return true;
            }
        }
        return false;
    }
}
