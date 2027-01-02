package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.core.atmos.FarEchoes;
import com.fluctlight.mc.core.atmos.GorgeWeather;
import com.fluctlight.mc.core.atmos.Landmarks;
import com.fluctlight.mc.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Bells, hammers and hooves that are really somewhere, and take their time to arrive. Each has the tick at which it is
 * due; they are played through the same door as every other sound, so the hush after a fallen banner covers them too.
 */
final class FarSound {
    private static final float IN_BATTLE = 0.3f;
    private static final double BELL_REACH = 384.0;
    private static final double HAMMER_REACH = 320.0;
    private static final double SMITH_REACH = 64.0;
    private static final double HOOF_REACH = 128.0;
    private static final double CHAIN_REACH = 64.0;
    private static final int HOOFBEATS = 16;
    private static final int HOOF_PACE = 7;

    private static long bell;
    private static long rung = Long.MIN_VALUE;
    private static long hammer;
    private static long smith;
    private static long hoof;
    private static int beats;
    private static double rider;
    private static long chain;
    private static Depths depths;
    private static long nextDepths;

    private FarSound() {
    }

    static void reset() {
        bell = hammer = smith = hoof = chain = nextDepths = 0L;
        rung = Long.MIN_VALUE;
        beats = 0;
        depths = null;
    }

    static void tick(ClientLevel level, Vec3 ear, float share, boolean battle) {
        long now = level.getGameTime();
        float loud = share * (battle ? IN_BATTLE : 1.0f);
        RandomSource random = level.random;
        if (now >= bell) {
            bell(level, ear, loud, now);
        }
        if (now >= hammer) {
            long due = FarEchoes.nextHammer(now);
            if (due == now) {
                // It is heavy enough for two sounds: the beam that goes up, and the block that comes down
                play(ModSounds.FRONTIER_HAMMER.get(), SoundSource.BLOCKS, Landmarks.GREAT_HAMMER, ear, loud, HAMMER_REACH, 0);
                play(ModSounds.FRONTIER_HAMMER_FALL.get(), SoundSource.BLOCKS, Landmarks.GREAT_HAMMER, ear, loud, HAMMER_REACH, 4);
                due = FarEchoes.nextHammer(now + 1L);
            }
            hammer = due;
        }
        if (now >= smith) {
            long due = FarEchoes.nextSmith(now);
            if (due == now) {
                if (GorgeWeather.night(level.getDayTime()) < 0.3f) {
                    play(ModSounds.FRONTIER_SMITH.get(), SoundSource.BLOCKS, Landmarks.SMITHY, ear, loud * 0.5f, SMITH_REACH, 0);
                }
                due = FarEchoes.nextSmith(now + 1L);
            }
            smith = due;
        }
        if (now >= hoof) {
            hooves(ear, loud, now, random);
        }
        if (now >= chain) {
            if (chain != 0L) {
                play(ModSounds.FRONTIER_CHAIN.get(), SoundSource.AMBIENT, Landmarks.FURNACE_MOUTH, ear, loud * 0.6f, CHAIN_REACH, 0);
            }
            chain = now + 140L + random.nextInt(460);
        }
        if (now >= nextDepths && GorgeWeather.side(ear.x) > -0.2) {
            // Somebody may have turned it off in the meantime, and on again
            nextDepths = now + 200L;
            if (depths != null && !depths.isStopped() && Minecraft.getInstance().getSoundManager().isActive(depths)) {
                return;
            }
            depths = new Depths();
            Minecraft.getInstance().getSoundManager().play(depths);
        }
    }

    private static void bell(ClientLevel level, Vec3 ear, float loud, long now) {
        long sun = level.getDayTime();
        int wait = FarEchoes.untilBell(sun);
        if (wait == 0 && sun != rung) {
            // Somebody may have stopped the sun: then the bell rings once and not for ever
            rung = sun;
            play(ModSounds.FRONTIER_BELL.get(), SoundSource.BLOCKS, Landmarks.WHITE_BELL, ear, loud, BELL_REACH, 0);
            play(ModSounds.FRONTIER_BELL_TAIL.get(), SoundSource.BLOCKS, Landmarks.WHITE_BELL, ear, loud * 0.7f, BELL_REACH, 3);
        }
        // ...or have moved it
        bell = now + Math.max(1, Math.min(wait, 40));
    }

    /** Somebody rides along the top of the white wall. There is nobody there. */
    private static void hooves(Vec3 ear, float loud, long now, RandomSource random) {
        if (hoof == 0L || beats == 0 && Math.abs(ear.x - Landmarks.WHITE_WALK[0]) > HOOF_REACH) {
            hoof = now + 600L + random.nextInt(1_400);
            return;
        }
        if (beats == 0) {
            beats = HOOFBEATS;
            rider = ear.z - 56.0;
        }
        rider += 7.0;
        AT[0] = Landmarks.WHITE_WALK[0];
        AT[1] = Landmarks.WHITE_WALK[1];
        AT[2] = rider;
        play(ModSounds.FRONTIER_HOOF.get(), SoundSource.NEUTRAL, AT, ear, loud * 0.6f, HOOF_REACH, 0);
        hoof = --beats > 0 ? now + HOOF_PACE : now + 1_800L + random.nextInt(2_400);
    }

    private static final double[] AT = new double[3];

    private static void play(SoundEvent sound, SoundSource source, double[] at, Vec3 ear, float volume, double reach, int after) {
        double d = ear.distanceTo(new Vec3(at[0], at[1], at[2]));
        if (d >= reach || volume <= 0.0f) {
            return;
        }
        Minecraft.getInstance().getSoundManager().playDelayed(
                new SimpleSoundInstance(sound, source, volume, 1.0f, SoundInstance.createUnseededRandom(), at[0], at[1], at[2]), FarEchoes.delay(d) + after);
    }

    /** What the black land sounds like from below. Comes and goes with the colour of the air. */
    private static final class Depths extends AbstractTickableSoundInstance {
        private static final float LOUDEST = 0.15f;

        Depths() {
            super(ModSounds.FRONTIER_DEPTHS.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.0f;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (GorgeTint.land() == null) {
                stop();
                return;
            }
            double side = GorgeTint.now();
            float want = LOUDEST * (float) ((side + 1.0) / 2.0) * GorgeTint.share(GorgeTint.strength()) * (GorgeAtmosphere.isBattle() ? IN_BATTLE : 1.0f);
            volume += (want - volume) * 0.03f;
            if (side < -0.6 && volume < 0.002f || want == 0.0f && volume < 0.002f) {
                stop();
            }
        }
    }
}
