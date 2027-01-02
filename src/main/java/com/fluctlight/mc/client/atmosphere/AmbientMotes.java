package com.fluctlight.mc.client.atmosphere;

import com.fluctlight.mc.client.atmosphere.AtmosphereConfig.Strength;
import com.fluctlight.mc.core.atmos.GorgeWeather;
import com.fluctlight.mc.core.atmos.Landmarks;
import com.fluctlight.mc.core.atmos.Wind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * What floats in the air: golden dust in the west, mist over the river in the morning, ash in the east, sparks before
 * the black gate. All of it is made near the camera, for the game makes nothing farther away.
 */
final class AmbientMotes {
    private static final int MOST = 24;
    private static final double AROUND = 22.0;
    private static final double NEAR_MOUTH = 72.0;
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();
    /** Parts of a mote that were left over in the last tick. */
    private static float left;

    private AmbientMotes() {
    }

    static void tick(ClientLevel level, Vec3 eye, Strength strength, boolean battle) {
        AT.set(eye.x, eye.y, eye.z);
        if (!level.canSeeSky(AT)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        RandomSource random = level.random;
        double side = GorgeWeather.side(eye.x);
        long day = Math.floorMod(level.getDayTime(), (long) GorgeWeather.DAY);
        float night = GorgeWeather.night(day);
        float much = (strength == Strength.FULL ? 1.0f : 0.35f) * (battle ? 0.3f : 1.0f) * (1.0f - level.getRainLevel(1.0f));
        double wind = Wind.strength(level.getGameTime());
        double way = Wind.angle(level.getGameTime());
        double windX = Math.cos(way) * wind;
        double windZ = Math.sin(way) * wind;

        boolean evening = day > 10_500 && day < 13_200;
        float dust = (float) Math.max(0.0, -side) * (1.0f - night) * (evening ? 9.0f : 4.0f);
        float ash = (float) Math.max(0.0, side) * 6.0f;
        boolean morning = day < 2_500 || day > 22_300;
        float mist = morning && eye.y < Landmarks.MIST && Math.abs(eye.x) < 110.0 ? 1.5f : 0.0f;
        double toMouth = Math.hypot(eye.x - Landmarks.FURNACE_MOUTH[0], eye.z - Landmarks.FURNACE_MOUTH[2]);
        float sparks = toMouth < NEAR_MOUTH ? 4.0f * (float) (1.0 - toMouth / NEAR_MOUTH) : 0.0f;
        double toSquare = Math.hypot(eye.x - Landmarks.VILLAGE[0], eye.z - Landmarks.VILLAGE[2]);
        float petals = toSquare < Landmarks.VILLAGE_REACH ? 0.35f * (1.0f - night) : 0.0f;

        float all = (dust + ash + mist + sparks + petals) * much + left;
        int now = Math.min(MOST, (int) all);
        left = Math.min(1.0f, all - (int) all);
        float sum = dust + ash + mist + sparks + petals;
        for (int i = 0; i < now; i++) {
            float pick = random.nextFloat() * sum;
            double x = eye.x + spread(random, AROUND);
            double y = eye.y + spread(random, 9.0) + 2.0;
            double z = eye.z + spread(random, AROUND);
            if ((pick -= dust) < 0.0f) {
                dust(mc, level, random, x, y, z, windX, windZ, evening);
            } else if ((pick -= ash) < 0.0f) {
                plain(level, random.nextInt(4) == 0 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, x, y + 3.0, z, windX * 0.05, windZ * 0.05);
            } else if ((pick -= mist) < 0.0f) {
                mist(mc, level, random, x, Landmarks.RIVER + 0.5 + random.nextDouble() * 6.0, z, windX, windZ);
            } else if (pick - sparks < 0.0f) {
                spark(mc, level, random, x, y - 2.0, z, windX, windZ);
            } else {
                plain(level, ParticleTypes.CHERRY_LEAVES, x, y + 4.0, z, windX * 0.1, windZ * 0.1);
            }
        }
    }

    private static boolean isOpen(ClientLevel level, double x, double y, double z) {
        return level.isEmptyBlock(AT.set(x, y, z));
    }

    private static void plain(ClientLevel level, SimpleParticleType what, double x, double y, double z, double dx, double dz) {
        if (isOpen(level, x, y, z)) {
            level.addParticle(what, x, y, z, dx, 0.0, dz);
        }
    }

    private static void dust(Minecraft mc, ClientLevel level, RandomSource random, double x, double y, double z, double windX, double windZ, boolean evening) {
        if (!isOpen(level, x, y, z)) {
            return;
        }
        Particle mote = mc.particleEngine.createParticle(ParticleTypes.END_ROD, x, y, z, windX * 0.03 + spread(random, 0.006), 0.008 + random.nextDouble() * 0.006,
                windZ * 0.03 + spread(random, 0.006));
        if (mote != null) {
            mote.setColor(1.0f, (evening ? 0.74f : 0.90f) + random.nextFloat() * 0.08f, evening ? 0.38f : 0.66f);
            if (mote instanceof SimpleAnimatedParticle glowing) {
                glowing.setFadeColor(evening ? 0xE08A30 : 0xF2DFAE);
            }
            mote.scale(0.22f + 0.16f * random.nextFloat());
            mote.setLifetime(60 + random.nextInt(50));
        }
    }

    private static void mist(Minecraft mc, ClientLevel level, RandomSource random, double x, double y, double z, double windX, double windZ) {
        if (!isOpen(level, x, y, z)) {
            return;
        }
        Particle puff = mc.particleEngine.createParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, windX * 0.02, 0.002, windZ * 0.02);
        if (puff != null) {
            puff.setColor(0.93f, 0.95f, 0.97f);
            puff.scale(2.2f + random.nextFloat());
            puff.setLifetime(70 + random.nextInt(40));
        }
    }

    private static void spark(Minecraft mc, ClientLevel level, RandomSource random, double x, double y, double z, double windX, double windZ) {
        if (!isOpen(level, x, y, z)) {
            return;
        }
        // Three of ten have had enough of rising
        double up = random.nextInt(10) < 3 ? -0.02 : 0.03 + random.nextDouble() * 0.03;
        Particle ember = mc.particleEngine.createParticle(ParticleTypes.SMALL_FLAME, x, y, z, windX * 0.04 + spread(random, 0.01), up, windZ * 0.04 + spread(random, 0.01));
        if (ember != null) {
            ember.setColor(1.0f, 0.46f + random.nextFloat() * 0.2f, 0.18f);
            ember.scale(0.35f + random.nextFloat() * 0.25f);
            ember.setLifetime(30 + random.nextInt(40));
        }
    }

    private static double spread(RandomSource random, double by) {
        return (random.nextDouble() * 2.0 - 1.0) * by;
    }
}
