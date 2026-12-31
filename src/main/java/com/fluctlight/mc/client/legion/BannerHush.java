package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.concurrent.CompletableFuture;

/**
 * For half a second after a great banner has slipped from somebody's hands, the field around it sounds far away. Only
 * sounds that begin in that time are turned down, each for itself; no volume setting is ever touched, so there is
 * nothing to put back.
 */
@EventBusSubscriber(modid = FluctlightMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public final class BannerHush {
    private static final float FAR_AWAY = 0.15f;
    private static final String ITS_OWN_VOICE = "legion.banner_";

    /** The falls that have had their silence. A banner may fall again only after it has stood. */
    private static final IntSet HEARD = new IntOpenHashSet();
    private static ClientLevel field;
    private static int left;

    private BannerHush() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != field) {
            field = mc.level;
            HEARD.clear();
            left = 0;
        }
        if (field == null || mc.player == null || mc.isPaused()) {
            return;
        }
        if (left > 0) {
            left--;
        }
        for (IntIterator i = HEARD.iterator(); i.hasNext(); ) {
            if (!(field.getEntity(i.nextInt()) instanceof BattleBannerEntity banner) || banner.isPlanted()) {
                i.remove();
            }
        }
        double reach = BannerDuty.HUSH_RADIUS;
        AABB around = mc.player.getBoundingBox().inflate(reach);
        for (BattleBannerEntity banner : field.getEntitiesOfClass(BattleBannerEntity.class, around, b -> !b.isPlanted())) {
            if (banner.fallAge(field.getGameTime()) < BannerDuty.HUSH_TICKS && banner.distanceToSqr(mc.player) <= reach * reach
                    && HEARD.add(banner.getId())) {
                left = BannerDuty.HUSH_TICKS;
            }
        }
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (left > 0 && sound != null && belongsToTheField(sound)) {
            event.setSound(new Distant(sound));
        }
    }

    /** What goes on for longer than the hush, or is not in the world at all, keeps its voice. */
    private static boolean belongsToTheField(SoundInstance sound) {
        if (sound instanceof TickableSoundInstance || sound instanceof Distant || sound.isLooping() || sound.isRelative()) {
            return false;
        }
        ResourceLocation name = sound.getLocation();
        if (name.getNamespace().equals(FluctlightMod.MOD_ID) && name.getPath().startsWith(ITS_OWN_VOICE)) {
            return false;
        }
        return switch (sound.getSource()) {
            case MASTER, MUSIC, RECORDS, VOICE -> false;
            default -> true;
        };
    }

    /** Another sound, heard from far off. */
    private record Distant(SoundInstance near) implements SoundInstance {
        @Override
        public ResourceLocation getLocation() {
            return near.getLocation();
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager manager) {
            return near.resolve(manager);
        }

        @Override
        public Sound getSound() {
            return near.getSound();
        }

        @Override
        public SoundSource getSource() {
            return near.getSource();
        }

        @Override
        public boolean isLooping() {
            return near.isLooping();
        }

        @Override
        public boolean isRelative() {
            return near.isRelative();
        }

        @Override
        public int getDelay() {
            return near.getDelay();
        }

        /** A volume above one only carries farther, it is no louder, so it is cut before it is turned down. */
        @Override
        public float getVolume() {
            return Math.min(1.0f, near.getVolume()) * FAR_AWAY;
        }

        @Override
        public float getPitch() {
            return near.getPitch();
        }

        @Override
        public double getX() {
            return near.getX();
        }

        @Override
        public double getY() {
            return near.getY();
        }

        @Override
        public double getZ() {
            return near.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return near.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return near.canStartSilent();
        }

        @Override
        public boolean canPlaySound() {
            return near.canPlaySound();
        }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary buffers, Sound sound, boolean looping) {
            return near.getStream(buffers, sound, looping);
        }
    }
}
