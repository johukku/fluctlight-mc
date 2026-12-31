package com.fluctlight.mc.client.legion;

import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModItems;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

/**
 * The river of lamps and the wall of embers: what a battle at night looks like from the next hill. Particles only, on
 * this client only; no block is lit, no chunk is built anew, and the server never hears of it.
 */
public final class BattleLights {
    /** As far as the soldiers themselves are drawn. */
    private static final double SIGHT_SQ = 160.0 * 160.0;
    /** Splinters and dust are too small to be seen from further away. */
    private static final double DETAIL_SQ = 64.0 * 64.0;
    /** The nearest of them carry a light, the others do without. */
    private static final int MAX_LIGHTS = 32;
    private static final int MAX_DUSTY_HORSES = 16;
    /** Particles in one tick; a broken lance may ask for its own share on top. */
    private static final int BUDGET = 40;
    private static final int MAX_BURSTS = 3;

    private static final long CLOCK_SLIP = 40L;
    private static final long LOOK_AROUND = 5L;
    private static final long LOOK_AT_THE_SKY = 20L;
    /** The furnace behind the black shields breathes once in three seconds, all of them nearly together. */
    private static final long BREATH = 60L;
    private static final long EXHALE = 22L;
    /** Lamps fade in between these two light levels: gold needs the dark. */
    private static final float DUSK = 9.0f;
    private static final float DARK = 4.0f;
    /** From the hand to the lantern under the point. */
    private static final double LANTERN = 1.9;
    /** How fast a lance comes down, in parts of the way per tick. */
    private static final float COUCHING = 0.07f;

    private static final Int2ObjectMap<Watched> WATCHED = new Int2ObjectOpenHashMap<>();
    /** Nearest first. */
    private static final List<Watched> SOLDIERS = new ArrayList<>();
    private static final List<WarhorseEntity> HORSES = new ArrayList<>();
    /** By entity id: when its hooves may next throw something. */
    private static final Int2LongMap NEXT_HOOF = new Int2LongOpenHashMap();

    private static ClientLevel world;
    private static long nextLook;
    private static long lastTick;
    private static int budget;
    private static int bursts;

    /** What has to be remembered about one soldier from tick to tick. */
    private static final class Watched {
        private final RetainerEntity who;
        private boolean lanceSpent;
        private boolean braced;
        private float couch;
        /** 0 by day to 1 in the dark. */
        private float night;
        private long nextSky;
        private long nextMote;
        private double distanceSq;

        Watched(RetainerEntity who) {
            this.who = who;
            // Whatever was broken before we came does not break again before our eyes
            lanceSpent = who.isLanceSpent();
            braced = who.isBraceActive();
            couch = isLevel(who) ? 1.0f : 0.0f;
        }
    }

    private BattleLights() {
    }

    /** Once per client tick while a world is shown. */
    public static void tick(Minecraft mc, ClientLevel level, long now) {
        if (mc.isPaused() || now == lastTick && level == world) {
            return;
        }
        // A new world, or a clock that was set back: every deadline from before is void. A step or two back is only the
        // server putting our clock right, which it does every second, and nothing may be forgotten for that
        if (level != world || now < lastTick - CLOCK_SLIP) {
            clear();
            world = level;
        }
        lastTick = now;
        ParticleStatus wanted = mc.options.particles().get();
        if (wanted == ParticleStatus.MINIMAL) {
            clear();
            return;
        }
        budget = wanted == ParticleStatus.DECREASED ? BUDGET / 3 : BUDGET;
        bursts = 0;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        if (now >= nextLook) {
            nextLook = now + LOOK_AROUND;
            lookAround(level, eye);
        }
        if (SOLDIERS.isEmpty() && HORSES.isEmpty()) {
            return;
        }
        boolean sparse = wanted == ParticleStatus.DECREASED;
        int lights = 0;
        for (Watched w : SOLDIERS) {
            if (w.who.isRemoved()) {
                continue;
            }
            watch(mc, level, w, sparse);
            if (lights < MAX_LIGHTS && glow(mc, level, w, now, sparse)) {
                lights++;
            }
        }
        for (WarhorseEntity horse : HORSES) {
            hoofDust(mc, level, horse, now, sparse);
        }
    }

    public static void clear() {
        WATCHED.clear();
        SOLDIERS.clear();
        HORSES.clear();
        NEXT_HOOF.clear();
        world = null;
        nextLook = 0L;
        lastTick = 0L;
    }

    /** The only walk over all entities, and not even one per tick. */
    private static void lookAround(ClientLevel level, Vec3 eye) {
        SOLDIERS.clear();
        HORSES.clear();
        for (Entity entity : level.entitiesForRendering()) {
            if (!entity.isAlive() || entity.isInvisible()) {
                continue;
            }
            if (entity instanceof RetainerEntity soldier) {
                double distance = soldier.distanceToSqr(eye);
                if (distance < SIGHT_SQ) {
                    Watched w = WATCHED.get(soldier.getId());
                    if (w == null || w.who != soldier) {
                        w = new Watched(soldier);
                        WATCHED.put(soldier.getId(), w);
                    }
                    w.distanceSq = distance;
                    SOLDIERS.add(w);
                }
            } else if (entity instanceof WarhorseEntity horse && horse.distanceToSqr(eye) < DETAIL_SQ) {
                HORSES.add(horse);
            }
        }
        SOLDIERS.sort(Comparator.comparingDouble(w -> w.distanceSq));
        if (HORSES.size() > MAX_DUSTY_HORSES) {
            HORSES.sort(Comparator.comparingDouble(h -> h.distanceToSqr(eye)));
            HORSES.subList(MAX_DUSTY_HORSES, HORSES.size()).clear();
        }
        // At worst one hoof strikes too early
        if (HORSES.isEmpty() || NEXT_HOOF.size() > 4 * MAX_DUSTY_HORSES) {
            NEXT_HOOF.clear();
        }
        if (WATCHED.size() > SOLDIERS.size()) {
            Iterator<Watched> it = WATCHED.values().iterator();
            while (it.hasNext()) {
                Watched w = it.next();
                if (w.who.isRemoved() || w.who.distanceToSqr(eye) >= SIGHT_SQ) {
                    it.remove();
                }
            }
        }
    }

    // ---- What happens once ----------------------------------------------------------------------------

    private static void watch(Minecraft mc, ClientLevel level, Watched w, boolean sparse) {
        if (!w.who.isHeldStill()) {
            w.couch = Mth.approach(w.couch, isLevel(w.who) ? 1.0f : 0.0f, COUCHING);
        }
        boolean spent = w.who.isLanceSpent();
        // Laid down for the sword it is whole: it breaks on a halberd only
        if (spent && !w.lanceSpent && w.who.chargeStage() == CavalryCharge.Stage.HALTED && w.distanceSq < DETAIL_SQ && bursts < MAX_BURSTS) {
            bursts++;
            shatter(mc, level, w, sparse ? 3 : 1);
        }
        w.lanceSpent = spent;
        boolean braced = w.who.isBraceActive();
        if (braced && !w.braced && w.distanceSq < DETAIL_SQ && bursts < MAX_BURSTS) {
            bursts++;
            plant(mc, level, w.who, sparse ? 3 : 1);
        }
        w.braced = braced;
    }

    /** The lance goes to pieces: white wood, bits of the lance itself, and the light of its lamp. */
    private static void shatter(Minecraft mc, ClientLevel level, Watched w, int thinnedBy) {
        RandomSource random = level.random;
        Vec3 ahead = Vec3.directionFromRotation(0.0f, w.who.yBodyRot);
        Vec3 at = lanceAt(w, LANTERN * 0.7);
        ParticleOptions wood = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BIRCH_LOG.defaultBlockState());
        ParticleOptions lance = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.LAMPBEARER_LANCE.get()));
        for (int i = 0; i < 22; i += thinnedBy) {
            double along = random.nextDouble() * 1.4 - 0.7;
            double speed = 0.10 + random.nextDouble() * 0.22;
            mc.particleEngine.createParticle(i % 2 == 0 ? wood : lance,
                    at.x + ahead.x * along, at.y + spread(random, 0.15), at.z + ahead.z * along,
                    ahead.x * speed + spread(random, 0.16), 0.08 + random.nextDouble() * 0.2, ahead.z * speed + spread(random, 0.16));
        }
        for (int i = 0; i < 18; i += thinnedBy) {
            Particle spark = mc.particleEngine.createParticle(i % 3 == 0 ? ParticleTypes.CRIT : ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                    ahead.x * 0.5 + spread(random, 1.6), random.nextDouble() * 1.1, ahead.z * 0.5 + spread(random, 1.6));
            if (spark != null) {
                spark.setColor(1.0f, 0.72f + random.nextFloat() * 0.2f, 0.28f);
                spark.setLifetime(6 + random.nextInt(8));
            }
        }
        for (int i = 0; i < 7; i += thinnedBy) {
            mote(mc, random, at, new Vec3(ahead.x * 0.08 + spread(random, 0.12), 0.03 + random.nextDouble() * 0.08, ahead.z * 0.08 + spread(random, 0.12)), 0.9f, 22);
        }
    }

    /** Iron on stone: the butt of a halberd is set against a charge. */
    private static void plant(Minecraft mc, ClientLevel level, RetainerEntity who, int thinnedBy) {
        RandomSource random = level.random;
        Vec3 ahead = Vec3.directionFromRotation(0.0f, who.yBodyRot);
        double x = who.getX() - ahead.x * 0.45 - ahead.z * 0.3;
        double z = who.getZ() - ahead.z * 0.45 + ahead.x * 0.3;
        for (int i = 0; i < 8; i += thinnedBy) {
            Particle spark = mc.particleEngine.createParticle(ParticleTypes.ELECTRIC_SPARK, x, who.getY() + 0.06, z,
                    spread(random, 0.9), 0.3 + random.nextDouble() * 0.5, spread(random, 0.9));
            if (spark != null) {
                spark.setColor(1.0f, 0.55f + random.nextFloat() * 0.2f, 0.25f);
                spark.setLifetime(5 + random.nextInt(5));
            }
        }
        BlockState ground = level.getBlockState(who.getOnPos());
        if (ground.getRenderShape() != RenderShape.INVISIBLE) {
            for (int i = 0; i < 5; i += thinnedBy) {
                mc.particleEngine.createParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), x, who.getY() + 0.05, z,
                        spread(random, 0.1), 0.08, spread(random, 0.1));
            }
        }
    }

    // ---- What goes on all night -----------------------------------------------------------------------

    /** @return whether this one counts as a source of light, even if it lets go of nothing in this very tick */
    private static boolean glow(Minecraft mc, ClientLevel level, Watched w, long now, boolean sparse) {
        RetainerEntity who = w.who;
        boolean lamp = who.legionClass() == LegionClass.LAMPBEARER_LANCER || who.legionClass() == LegionClass.BELL_ARCHER || who.bannerNation() == NationId.CANDELIS;
        boolean furnace = who.homeland() == NationId.ORDVARG && (who.isVisorDown() || behindShield(who));
        if (!lamp && !furnace) {
            return false;
        }
        if (now >= w.nextSky) {
            w.nextSky = now + LOOK_AT_THE_SKY;
            w.night = darkness(level, who);
        }
        if (w.night <= 0.0f || !who.isAlive()) {
            return false;
        }
        if (now < w.nextMote || budget <= 0) {
            return true;
        }
        if (lamp) {
            w.nextMote = now + trail(mc, level, w) * (sparse ? 3L : 1L);
        } else {
            w.nextMote = now + breathe(mc, level, w, now) * (sparse ? 2L : 1L);
        }
        return true;
    }

    /** Drops one golden mote where the lamp is now. @return ticks until the next one */
    private static long trail(Minecraft mc, ClientLevel level, Watched w) {
        RetainerEntity who = w.who;
        RandomSource random = level.random;
        double dx = who.getX() - who.xo;
        double dz = who.getZ() - who.zo;
        double pace = Math.sqrt(dx * dx + dz * dz);
        Vec3 at;
        if (who.bannerNation() == NationId.CANDELIS) {
            // The one on top of the great banner, over the heads of all the others
            at = beside(who, 0.4, 4.6, 0.45);
        } else if (who.legionClass() == LegionClass.BELL_ARCHER) {
            // The lamp on the staff, over the left shoulder
            at = beside(who, -0.25, 1.85, -0.05);
        } else if (w.lanceSpent) {
            // The lance is gone; the small lamp on the horse's breast is left
            at = who.getVehicle() instanceof WarhorseEntity horse ? beside(horse, 0.0, 1.15, 1.05) : beside(who, 0.0, 1.1, 0.3);
        } else {
            at = lanceAt(w, LANTERN).subtract(0.0, 0.22, 0.0);
        }
        // Left behind, but not standing in the air like a nail
        Vec3 drift = new Vec3(dx * 0.12 + spread(random, 0.012), 0.006 + random.nextDouble() * 0.012, dz * 0.12 + spread(random, 0.012));
        // From the next hill a mote has to be larger to be a light at all
        float size = (0.42f + 0.16f * random.nextFloat() + (float) Math.sqrt(w.distanceSq) / 110.0f) * (0.5f + 0.5f * w.night);
        mote(mc, random, at, drift, size, pace > 0.3 ? 26 : 18);
        budget--;
        if (pace > 0.3) {
            return w.distanceSq < 48.0 * 48.0 ? 1L : 2L;
        }
        return pace > 0.05 ? 4L : 9L + random.nextInt(5);
    }

    private static void mote(Minecraft mc, RandomSource random, Vec3 at, Vec3 drift, float size, int life) {
        Particle mote = mc.particleEngine.createParticle(ParticleTypes.END_ROD, at.x + spread(random, 0.08), at.y + spread(random, 0.08), at.z + spread(random, 0.08),
                drift.x, drift.y, drift.z);
        if (mote == null) {
            return;
        }
        // Dust would be as dark as the night around it; this one shines by itself, and only its color has to be ours
        mote.setColor(1.0f, 0.76f + random.nextFloat() * 0.14f, 0.34f + random.nextFloat() * 0.18f);
        if (mote instanceof SimpleAnimatedParticle glowing) {
            glowing.setFadeColor(0xD9772B);
        }
        mote.scale(size);
        mote.setLifetime(life + random.nextInt(10));
    }

    private static boolean behindShield(RetainerEntity who) {
        return who.legionClass().carriesShield() && who.isShieldRaised();
    }

    /** Dull red air from the visor, and from behind the shield. @return ticks until the next one */
    private static long breathe(Minecraft mc, ClientLevel level, Watched w, long now) {
        RetainerEntity who = w.who;
        // Nearly in step: a wall that breathes like one animal is worse than twenty men
        long at = Math.floorMod(now + who.getId() % 7, BREATH);
        if (at >= EXHALE) {
            return BREATH - at;
        }
        RandomSource random = level.random;
        double swell = Math.sin(Math.PI * at / EXHALE);
        Vec3 from;
        if (behindShield(who) && (!who.isVisorDown() || random.nextBoolean())) {
            double edge = random.nextBoolean() ? 0.42 : -0.42;
            from = beside(who, edge, 0.5 + random.nextDouble() * 1.0, 0.55);
        } else {
            Vec3 face = Vec3.directionFromRotation(0.0f, who.yHeadRot);
            double side = spread(random, 0.22);
            from = new Vec3(who.getX() + face.x * 0.34 - face.z * side, who.getEyeY() + 0.02, who.getZ() + face.z * 0.34 + face.x * side);
        }
        Vec3 out = Vec3.directionFromRotation(0.0f, who.yBodyRot);
        Particle ember = mc.particleEngine.createParticle(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z,
                out.x * 0.012 + spread(random, 0.006), 0.004 + random.nextDouble() * 0.01, out.z * 0.012 + spread(random, 0.006));
        if (ember != null) {
            float heat = (float) (0.55 + 0.45 * swell) * (0.6f + 0.4f * w.night);
            ember.setColor(heat, heat * 0.42f, heat * 0.26f);
            ember.scale((float) (0.45 + 0.35 * swell) + (float) Math.sqrt(w.distanceSq) / 160.0f);
            ember.setLifetime(10 + random.nextInt(9));
        }
        budget--;
        return 3L;
    }

    /** What twelve hundred pounds of horse throw behind them. */
    private static void hoofDust(Minecraft mc, ClientLevel level, WarhorseEntity horse, long now, boolean sparse) {
        if (budget <= 0 || horse.isRemoved() || horse.isHeldStill() || horse.gait() != WarhorseEntity.Gait.GALLOP || !horse.onGround() || now < NEXT_HOOF.get(horse.getId())) {
            return;
        }
        // Not quite even, so that the horses of a line do not strike together
        NEXT_HOOF.put(horse.getId(), now + (sparse ? 4L : 1L) + level.random.nextInt(2));
        BlockPos under = horse.getOnPos();
        BlockState ground = level.getBlockState(under);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        RandomSource random = level.random;
        Vec3 hoof = beside(horse, spread(random, 0.7), 0.08, -0.7 + spread(random, 0.4));
        Vec3 back = Vec3.directionFromRotation(0.0f, horse.yBodyRot).scale(-0.09);
        mc.particleEngine.createParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), hoof.x, hoof.y, hoof.z,
                back.x * 1.6, 0.16 + random.nextDouble() * 0.12, back.z * 1.6);
        int earth = ground.getMapColor(level, under).col;
        Vec3 color = Vec3.fromRGB24(earth).lerp(new Vec3(0.72, 0.68, 0.60), 0.45);
        Particle dust = mc.particleEngine.createParticle(new DustParticleOptions(color.toVector3f(), 1.7f + random.nextFloat()),
                hoof.x, hoof.y + 0.1, hoof.z, back.x, 0.05, back.z);
        if (dust != null) {
            dust.setLifetime(12 + random.nextInt(12));
        }
        budget -= 2;
    }

    // ---- Where things are -----------------------------------------------------------------------------

    private static boolean isLevel(RetainerEntity who) {
        return LegionPose.isLevel(who.isPassenger(), who.isLanceSpent(), who.chargeStage());
    }

    /** A place on the shaft, so many blocks before the hand: upright at rest, level in the charge. */
    private static Vec3 lanceAt(Watched w, double before) {
        float c = w.couch * w.couch * (3.0f - 2.0f * w.couch);
        double rise = Math.toRadians(Mth.lerp(c, 84.0, 0.0));
        Vec3 hand = beside(w.who, 0.42, Mth.lerp(c, 1.05, 1.2), 0.3);
        Vec3 ahead = Vec3.directionFromRotation(0.0f, w.who.yBodyRot);
        double flat = Math.cos(rise) * before;
        return hand.add(ahead.x * flat, Math.sin(rise) * before, ahead.z * flat);
    }

    /** Relative to a body: blocks to its right, above its feet, and ahead of it. */
    private static Vec3 beside(LivingEntity body, double right, double up, double forward) {
        Vec3 ahead = Vec3.directionFromRotation(0.0f, body.yBodyRot);
        return new Vec3(body.getX() - ahead.z * right + ahead.x * forward, body.getY() + up, body.getZ() + ahead.x * right + ahead.z * forward);
    }

    /** The sky of the client's own clock: the level itself only knows the light of noon. */
    private static float darkness(ClientLevel level, LivingEntity who) {
        BlockPos at = BlockPos.containing(who.getX(), who.getEyeY(), who.getZ());
        float sky = level.getBrightness(LightLayer.SKY, at) * level.getSkyDarken(1.0f);
        float light = Math.max(sky, level.getBrightness(LightLayer.BLOCK, at));
        return Mth.clamp((DUSK - light) / (DUSK - DARK), 0.0f, 1.0f);
    }

    private static double spread(RandomSource random, double width) {
        return (random.nextDouble() - 0.5) * width;
    }
}
