package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.TacticalMind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.society.AquaticConduct;
import com.fluctlight.mc.society.MonsterConduct;
import com.fluctlight.mc.society.MonumentAndDeepConduct;
import com.fluctlight.mc.society.SkyConduct;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.GlowSquid;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Those of the sky, the sea, the monument and the deep. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SkySeaAndDeepGameTests {
    private static final double MIDDLE = 10.5;

    private SkySeaAndDeepGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    private static <C extends MonsterConduct> C conduct(Mob mob, Class<C> kind) {
        return kind.cast(Cortex.of(mob).society().conduct());
    }

    private static <E extends Mob> E lifted(Arena a, E mob, double y) {
        mob.moveTo(mob.getX(), a.at(0, y, 0).y, mob.getZ(), mob.getYRot(), 0.0f);
        return mob;
    }

    /** A basin on the floor, with walls of glass and water up to this height. */
    private static void basin(GameTestHelper test, int x0, int z0, int x1, int z1, int top) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = Arena.GROUND; y <= top; y++) {
                    test.setBlock(new BlockPos(x, y, z), rim ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
    }

    private static double bearing(LivingEntity center, LivingEntity who) {
        return TacticalMind.angleTo(center.getX(), center.getZ(), who.getX(), who.getZ());
    }

    private static double headOff(Mob mob, LivingEntity who) {
        double yaw = Math.toDegrees(Mth.atan2(who.getZ() - mob.getZ(), who.getX() - mob.getX())) - 90.0;
        return Math.abs(Mth.wrapDegrees(yaw - mob.yHeadRot));
    }

    private static boolean remembers(Mob mob, FactType type) {
        FluctlightState s = Arena.heart(mob);
        for (int i = 0; i < s.factCount; i++) {
            if (s.factTypes[i] == type.id()) {
                return true;
            }
        }
        return false;
    }

    /** One after the other, and none before the first one could have told it. */
    private static void checkWave(GameTestHelper test, long origin, long[] at, int first, int last) {
        for (long t : at) {
            if (t - origin < first || t - origin > last) {
                test.fail("no wave: began at " + origin + ", reached the others at " + Arrays.toString(at));
            }
        }
        if (Arrays.stream(at).distinct().count() < 2) {
            test.fail("all at once: " + Arrays.toString(at));
        }
    }

    // ---- Sky ------------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "beeAlarm", timeoutTicks = 200)
    public static void beeAlarmRipplesToNearbyHiveMates(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        Mob culprit = a.dummy(EntityType.IRON_GOLEM, 10.5, 16.5);
        Mob bystander = a.dummy(EntityType.COW, 8.5, 8.5);
        Bee victim = lifted(a, a.mob(EntityType.BEE, 10.5, 13.5), 3.5);
        List<Bee> hive = List.of(lifted(a, a.mob(EntityType.BEE, 11.5, 12.5), 3.5), lifted(a, a.mob(EntityType.BEE, 14.5, 10.5), 3.5),
                lifted(a, a.mob(EntityType.BEE, 7.5, 9.5), 3.5), lifted(a, a.mob(EntityType.BEE, 6.5, 2.5), 3.5));
        long[] rose = new long[hive.size()];
        long[] struck = {Long.MAX_VALUE};
        test.runAtTickTime(14L, () -> {
            Arena.strike(victim, culprit, 1.0f);
            culprit.setLastHurtMob(victim); // as every real blow does
            struck[0] = a.level.getGameTime();
        });
        a.doneWhen(() -> {
            for (int i = 0; i < rose.length; i++) {
                LivingEntity target = hive.get(i).getTarget();
                if (target != null && (target != culprit || a.level.getGameTime() < struck[0])) {
                    test.fail("goes for one who did nothing: " + target);
                }
                rose[i] = rose[i] == 0L && target == culprit ? a.level.getGameTime() : rose[i];
            }
            if (victim.getTarget() == bystander || Arrays.stream(rose).anyMatch(t -> t == 0L)) {
                return false;
            }
            checkWave(test, struck[0], rose, 3, 7);
            return true;
        }, () -> "struck at " + struck[0] + ", rose at " + Arrays.toString(rose));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "batRoost", timeoutTicks = 200)
    public static void batRoostScattersInWaveOnStartle(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        ServerPlayer someone = a.level.players().getFirst();
        Vec3 stand = a.at(5.6, Arena.GROUND, 14.5);
        someone.moveTo(stand.x, stand.y, stand.z);
        double[][] beams = {{11.5, 14.5}, {13.5, 15.5}, {15.5, 11.5}, {18.5, 16.5}};
        List<Bat> roost = Arrays.stream(beams).map(b -> {
            test.setBlock(new BlockPos((int) b[0], 6, (int) b[1]), Blocks.STONE);
            Bat bat = lifted(a, a.mob(EntityType.BAT, b[0], b[1]), 5.05);
            bat.setResting(true);
            return bat;
        }).toList();
        boolean[] wasStill = new boolean[1];
        test.runAtTickTime(60L, () -> {
            wasStill[0] = roost.stream().allMatch(Bat::isResting);
            someone.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        });
        long[] at = new long[roost.size()];
        double[] flown = new double[roost.size()];
        a.doneWhen(() -> {
            for (int i = 0; i < at.length; i++) {
                at[i] = conduct(roost.get(i), SkyConduct.Roost.class).rousedAt();
                flown[i] = Math.max(flown[i], roost.get(i).position().distanceTo(a.at(beams[i][0], 5.05, beams[i][1])));
                if (roost.get(i).isInWall()) {
                    test.fail("bat " + i + " is in a wall");
                }
            }
            if (test.getTick() < 60L && Arrays.stream(at).anyMatch(t -> t >= 0L)) {
                test.fail("up before anything happened: " + Arrays.toString(at));
            }
            long first = at[0];
            if (Arrays.stream(at).anyMatch(t -> t < 0L) || a.level.getGameTime() < first + 28L) {
                return false;
            }
            checkWave(test, first, Arrays.copyOfRange(at, 1, at.length), 3, 8);
            for (int i = 0; i < beams.length; i++) {
                if (flown[i] < 1.5) {
                    test.fail("bat " + i + " never left");
                }
            }
            return wasStill[0];
        }, () -> "at rest " + wasStill[0] + ", roused at " + Arrays.toString(at));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "parrotAlert", timeoutTicks = 200)
    public static void parrotAlertsOnNearbyMonster(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        Parrot lookout = a.mob(EntityType.PARROT, 9.5, 9.5);
        Parrot other = a.mob(EntityType.PARROT, 7.5, 7.5);
        SkyConduct.Lookout eyes = conduct(lookout, SkyConduct.Lookout.class);
        SkyConduct.Lookout others = conduct(other, SkyConduct.Lookout.class);
        Mob[] zombie = new Mob[1];
        test.runAtTickTime(60L, () -> {
            if (eyes.warnings() + others.warnings() > 0) {
                test.fail("cried wolf");
            }
            zombie[0] = a.dummy(EntityType.ZOMBIE, 15.5, 14.5);
        });
        double[] off = {360.0, 360.0};
        a.doneWhen(() -> {
            if (zombie[0] == null) {
                return false;
            }
            off[0] = eyes.staresAt() == zombie[0] ? Math.min(off[0], headOff(lookout, zombie[0])) : off[0];
            off[1] = others.staresAt() == zombie[0] ? Math.min(off[1], headOff(other, zombie[0])) : off[1];
            return eyes.warnings() + others.warnings() > 0 && off[0] < 25.0 && off[1] < 25.0;
        }, () -> "warnings " + eyes.warnings() + " and " + others.warnings() + ", heads off by " + Arrays.toString(off));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "phantomPack", timeoutTicks = 900, skyAccess = true)
    public static void phantomPackStaggersSwoopAngles(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 900L;
        Mob cow = a.dummy(EntityType.COW, MIDDLE, MIDDLE);
        // All from the same side, all at the same time
        List<Phantom> pack = List.of(lifted(a, a.mob(EntityType.PHANTOM, 3.5, 8.5), 14.0),
                lifted(a, a.mob(EntityType.PHANTOM, 3.5, 10.5), 15.0), lifted(a, a.mob(EntityType.PHANTOM, 3.5, 12.5), 16.0));
        List<SkyConduct.Wing> wings = pack.stream().map(p -> conduct(p, SkyConduct.Wing.class)).toList();
        // Without prey they would fly to an anchor that nobody has set; and after each dive, vanilla looks for prey anew
        pack.forEach(p -> p.setTarget(cow));
        a.eachTick(() -> pack.stream().filter(p -> p.isAlive() && p.getTarget() == null).forEach(p -> p.setTarget(cow)));
        int[] counted = new int[3];
        long[] last = {-1L};
        double[] lastFrom = new double[1];
        int[] apart = new int[1];
        StringBuilder log = new StringBuilder();
        boolean[] shot = new boolean[1];
        a.doneWhen(() -> {
            for (int i = 0; i < 3 && !shot[0]; i++) {
                SkyConduct.Wing w = wings.get(i);
                if (w.dives() == counted[i]) {
                    continue;
                }
                counted[i] = w.dives();
                double turned = Math.toDegrees(Math.abs(TacticalMind.wrap(w.divedFrom() - lastFrom[0])));
                log.append(" #").append(i).append('@').append(w.divedAt()).append(" from ").append(Math.round(Math.toDegrees(w.divedFrom())));
                if (last[0] >= 0L && w.divedAt() - last[0] < 20L) {
                    test.fail("two at a time:" + log);
                }
                apart[0] += last[0] >= 0L && turned > 30.0 ? 1 : 0;
                last[0] = w.divedAt();
                lastFrom[0] = w.divedFrom();
            }
            for (int i = 0; i < 3 && !shot[0] && apart[0] >= 3 && Arrays.stream(counted).allMatch(n -> n >= 1); i++) {
                Phantom next = pack.get((i + 1) % 3);
                if (next.distanceTo(pack.get(i)) < 18.0 && next.hasLineOfSight(pack.get(i))) {
                    shot[0] = true;
                    Arena.strike(pack.get(i), cow, 1000.0f);
                }
            }
            return shot[0] && wings.stream().anyMatch(w -> w.isScattering(a.level.getGameTime()));
        }, () -> "dives" + log + ", from another side " + apart[0] + ", shot down " + shot[0] + ", cow " + cow.getHealth()
                + pack.stream().map(p -> " " + p.position().subtract(a.at(0, 0, 0)) + " after " + p.getTarget()).toList());
    }

    // ---- Water ----------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "fishSchool", timeoutTicks = 200)
    public static void fishSchoolScattersInPhaseWaveAndPufferfishHolds(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        basin(test, 7, 7, 20, 20, 6);
        Mob culprit = a.dummy(EntityType.COW, 5.5, 13.5);
        Mob victim = lifted(a, a.mob(EntityType.COD, 11.5, 13.5), 4.0);
        List<Mob> school = List.of(lifted(a, a.mob(EntityType.COD, 12.5, 12.5), 4.0), lifted(a, a.mob(EntityType.SALMON, 13.5, 14.5), 4.0),
                lifted(a, a.mob(EntityType.TROPICAL_FISH, 14.5, 12.5), 4.0), lifted(a, a.mob(EntityType.COD, 18.5, 15.0), 4.0));
        Pufferfish puffer = lifted(a, a.mob(EntityType.PUFFERFISH, 13.5, 11.5), 4.0);
        AquaticConduct.School stands = conduct(puffer, AquaticConduct.School.class);
        long[] at = new long[school.size()];
        Vec3[] from = new Vec3[school.size() + 1];
        test.runAtTickTime(14L, () -> {
            for (int i = 0; i < school.size(); i++) {
                from[i] = school.get(i).position();
            }
            Arena.strike(victim, culprit, 0.5f);
        });
        boolean[] puffed = new boolean[1];
        double[] strayed = new double[1];
        int[] dry = new int[school.size()];
        double[] darted = new double[school.size()];
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            if (stands.holdsGround(now)) {
                from[school.size()] = from[school.size()] == null ? puffer.position() : from[school.size()];
                strayed[0] = Math.max(strayed[0], puffer.position().distanceTo(from[school.size()]));
                puffed[0] |= puffer.getPuffState() == Pufferfish.STATE_FULL;
            }
            for (int i = 0; i < at.length; i++) {
                at[i] = conduct(school.get(i), AquaticConduct.School.class).rousedAt();
                darted[i] = from[i] == null ? 0.0 : Math.max(darted[i], school.get(i).position().distanceTo(from[i]));
                dry[i] = a.level.getFluidState(school.get(i).blockPosition()).is(FluidTags.WATER) ? 0 : dry[i] + 1;
                if (dry[i] > 10) { // they break the surface by themselves now and then, but none stays out of it
                    test.fail("out of the water: " + school.get(i));
                }
            }
            long first = conduct(victim, AquaticConduct.School.class).rousedAt();
            if (first < 0L || now < first + 32L || !puffed[0]) {
                return false;
            }
            checkWave(test, first, at, 3, 8);
            for (int i = 0; i < at.length; i++) {
                if (darted[i] < 1.0) {
                    test.fail("did not dart: " + school.get(i));
                }
            }
            if (strayed[0] > 1.2) {
                test.fail("the pufferfish ran, by " + strayed[0]);
            }
            return true;
        }, () -> "roused at " + Arrays.toString(at) + ", puffed up " + puffed[0] + ", state " + puffer.getPuffState());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "axolotlAndTurtle", timeoutTicks = 400)
    public static void axolotlBondsWithPlayerAndTurtleGuardsHatchling(GameTestHelper test) {
        Arena a = new Arena(test);
        basin(test, 11, 9, 20, 20, 4);
        Axolotl axolotl = lifted(a, a.mob(EntityType.AXOLOTL, 15.5, 14.5), 3.0);
        Mob named = lifted(a, a.dummy(EntityType.COD, 15.5, 13.5), 3.0);
        named.setCustomName(Component.literal("Biscuit"));
        Drowned drowned = lifted(a, a.dummy(EntityType.DROWNED, 17.5, 16.5), 2.0);
        ServerPlayer friend = new FakePlayer(a.level, new GameProfile(UUID.randomUUID(), "swimmer"));
        Vec3 beside = a.at(13.5, 2.0, 17.5);
        friend.moveTo(beside.x, beside.y, beside.z);

        Turtle hatchling = a.mob(EntityType.TURTLE, 5.5, 12.5);
        hatchling.setBaby(true);
        hatchling.setNoAi(true);
        Turtle mother = a.mob(EntityType.TURTLE, 3.5, 14.5);
        Turtle aunt = a.mob(EntityType.TURTLE, 3.5, 10.5);
        Mob zombie = a.dummy(EntityType.ZOMBIE, 9.0, 12.5);

        boolean[] fought = new boolean[1];
        boolean[] guarded = new boolean[1];
        a.eachTick(() -> {
            if (axolotl.getTarget() == named) {
                test.fail("hunts one that has a name");
            }
            if (!fought[0] && axolotl.getTarget() == drowned && Arena.isHurt(drowned)) {
                fought[0] = true;
                if (Arena.lambda(axolotl, friend) > 0.1f) {
                    test.fail("fond of them before anything has happened");
                }
                drowned.hurt(a.level.damageSources().playerAttack(friend), 2.0f);
                test.runAfterDelay(20L, () -> drowned.hurt(a.level.damageSources().playerAttack(friend), 1000.0f));
            }
            double before = zombie.distanceTo(hatchling);
            guarded[0] |= mother.distanceTo(zombie) < before - 0.5 && mother.distanceTo(hatchling) < 2.5
                    && Math.abs(TacticalMind.wrap(bearing(hatchling, mother) - bearing(hatchling, zombie))) < Math.toRadians(50.0)
                    && conduct(aunt, AquaticConduct.Matriarch.class).isGuarding(a.level.getGameTime());
        });
        a.doneWhen(() -> guarded[0] && Arena.lambda(axolotl, friend) >= 0.4f
                        && remembers(axolotl, FactType.FOUGHT_SIDE_BY_SIDE),
                () -> "guarded " + guarded[0] + ", mother at " + mother.position().subtract(a.at(0, 0, 0)) + ", fought " + fought[0]
                        + ", bond " + Arena.lambda(axolotl, friend) + ", after " + axolotl.getTarget());
    }

    /** The rest of the water: ink, a light in the dark, good company, and a pod that stands together. */
    @GameTest(template = Arena.TEMPLATE, batch = "squidInk", timeoutTicks = 300)
    public static void squidInkRipplesAndGlowSquidSeeksTheLight(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        basin(test, 5, 5, 20, 20, 7);
        Mob lamp = lifted(a, a.dummy(EntityType.DROWNED, 9.5, 18.5), 4.0);
        lamp.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LANTERN));
        GlowSquid curious = lifted(a, a.mob(EntityType.GLOW_SQUID, 17.5, 18.0), 4.0);
        double before = curious.distanceTo(lamp);
        Mob culprit = a.dummy(EntityType.COW, 3.5, 8.5);
        Squid victim = lifted(a, a.mob(EntityType.SQUID, 7.5, 8.5), 4.0);
        Squid other = lifted(a, a.mob(EntityType.SQUID, 10.5, 7.5), 4.0);
        double[] nearest = {before};
        double[] farthest = new double[1];
        boolean[] struck = new boolean[1];
        long[] at = new long[2];
        a.doneWhen(() -> {
            nearest[0] = Math.min(nearest[0], curious.distanceTo(lamp));
            if (!struck[0] && test.getTick() >= 15L) {
                struck[0] = true;
                Arena.strike(victim, culprit, 1.0f);
            }
            at[0] = conduct(victim, AquaticConduct.Jet.class).rousedAt();
            at[1] = conduct(other, AquaticConduct.Jet.class).rousedAt();
            if (at[0] < 0L || at[1] < 0L || a.level.getGameTime() < at[1] + 20L) {
                return false;
            }
            if (at[1] - at[0] < 3L || at[1] - at[0] > 8L || conduct(other, AquaticConduct.Jet.class).inks() != 1) {
                test.fail("no ripple: " + Arrays.toString(at) + ", ink " + conduct(other, AquaticConduct.Jet.class).inks()
                        + " at " + other.position().subtract(a.at(0, 0, 0)));
            }
            farthest[0] = Math.max(farthest[0], other.distanceTo(culprit));
            return farthest[0] > 9.0 && nearest[0] < before - 2.0;
        }, () -> "light " + nearest[0] + " of " + before + ", roused at " + Arrays.toString(at) + ", as far as " + farthest[0]);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "dolphinPod", timeoutTicks = 400)
    public static void dolphinPodRejoicesWithASwimmerAndStandsTogether(GameTestHelper test) {
        Arena a = new Arena(test);
        basin(test, 3, 3, 20, 20, 7);
        ServerPlayer swimmer = a.level.players().getFirst();
        Vec3 water = a.at(7.5, 4.0, 7.5);
        swimmer.moveTo(water.x, water.y, water.z);
        Dolphin first = lifted(a, a.mob(EntityType.DOLPHIN, 10.5, 9.5), 4.0);
        Dolphin second = lifted(a, a.mob(EntityType.DOLPHIN, 14.5, 14.5), 4.0);
        Drowned drowned = lifted(a, a.dummy(EntityType.DROWNED, 17.5, 9.5), 3.0);
        boolean[] glad = new boolean[2];
        boolean[] struck = new boolean[1];
        a.doneWhen(() -> {
            swimmer.baseTick(); // a fake player does not notice that it is wet
            glad[0] |= conduct(first, AquaticConduct.Pod.class).isGlad();
            glad[1] |= conduct(second, AquaticConduct.Pod.class).isGlad();
            if (!struck[0] && glad[0] && glad[1] && Arena.lambda(first, swimmer) > 0.3f) {
                struck[0] = true;
                Arena.strike(first, drowned, 1.0f);
            }
            return struck[0] && first.getTarget() == drowned && second.getTarget() == drowned;
        }, () -> "glad " + Arrays.toString(glad) + ", bonds " + Arena.lambda(first, swimmer) + " " + Arena.lambda(second, swimmer)
                + ", after " + first.getTarget() + " and " + second.getTarget());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "frogAmbush", timeoutTicks = 300)
    public static void frogsWatchTheirPreyAndHopAwayFromAGiant(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 300L;
        Frog frog = a.mob(EntityType.FROG, 12.5, 12.5);
        AquaticConduct.Ambusher eyes = conduct(frog, AquaticConduct.Ambusher.class);
        Slime slime = a.dummy(EntityType.SLIME, 16.5, 16.5); // of the smallest size: food
        slime.setSize(1, true);
        boolean[] watched = new boolean[1];
        Mob[] giant = new Mob[1];
        Frog[] second = new Frog[1];
        double[] from = new double[1];
        Vec3[] spot = new Vec3[1];
        double[] far = new double[2];
        a.doneWhen(() -> {
            watched[0] |= eyes.prey() == slime && headOff(frog, slime) < 15.0;
            if (watched[0] && giant[0] == null) {
                double x = frog.getX() - a.at(0, 0, 0).x;
                double z = frog.getZ() - a.at(0, 0, 0).z;
                // From the side of the wall, so that there is somewhere to go
                double outX = Math.signum(x - MIDDLE) * 3.0;
                double outZ = Math.signum(z - MIDDLE) * 3.0;
                second[0] = a.mob(EntityType.FROG, x - outX, z - outZ);
                giant[0] = a.dummy(EntityType.HUSK, Mth.clamp(x + outX, 1.5, 19.5), Mth.clamp(z + outZ, 1.5, 19.5));
                from[0] = frog.distanceTo(giant[0]);
                spot[0] = second[0].position();
            }
            if (giant[0] == null) {
                return false;
            }
            slime.discard(); // whoever has its tongue out does not hop
            far[0] = Math.max(far[0], frog.distanceTo(giant[0]));
            far[1] = Math.max(far[1], second[0].position().distanceTo(spot[0])); // each to a side of its own
            return conduct(second[0], AquaticConduct.Ambusher.class).rousedAt() >= 0L && far[0] > from[0] + 1.5 && far[1] > 1.2;
        }, () -> "watched " + watched[0] + ", away from " + Arrays.toString(from) + " to " + Arrays.toString(far) + ", roused at " + eyes.rousedAt());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "allayComfort", timeoutTicks = 400)
    public static void allayStaysAboveAWoundedFriendAndSings(GameTestHelper test) {
        Arena a = new Arena(test);
        ServerPlayer liked = a.level.players().getFirst();
        Allay allay = lifted(a, a.mob(EntityType.ALLAY, 5.5, 5.5), 4.0);
        allay.getBrain().setMemory(MemoryModuleType.LIKED_PLAYER, liked.getUUID());
        Mob cow = a.dummy(EntityType.COW, 13.5, 13.5);
        Arena.inject(allay, cow, 0.6f);
        cow.setHealth(80.0f);
        a.doneWhen(() -> conduct(allay, SkyConduct.Companion.class).songs() >= 2 && allay.distanceTo(cow) < 4.0
                        && Arena.lambda(allay, liked) > 0.4f,
                () -> "songs " + conduct(allay, SkyConduct.Companion.class).songs() + ", distance " + allay.distanceTo(cow)
                        + ", bond " + Arena.lambda(allay, liked));
    }

    // ---- The monument and the deep --------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "garrison", timeoutTicks = 1000)
    public static void guardiansFollowElderCommanderAndReactToElderDeath(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 1000L;
        basin(test, 1, 4, 20, 20, 7);
        ElderGuardian elder = lifted(a, a.mob(EntityType.ELDER_GUARDIAN, 5.5, 17.5), 3.5);
        List<Guardian> garrison = List.of(lifted(a, a.mob(EntityType.GUARDIAN, 5.5, 9.5), 4.0),
                lifted(a, a.mob(EntityType.GUARDIAN, 6.5, 11.5), 4.0), lifted(a, a.mob(EntityType.GUARDIAN, 5.5, 13.5), 4.0));
        Arena.heart(garrison.get(0)).willTrait = 0.98f;
        Arena.heart(garrison.get(1)).willTrait = 0.95f;
        Arena.heart(garrison.get(2)).willTrait = 0.15f;
        List<MonumentAndDeepConduct.Garrison> posts = garrison.stream().map(g -> conduct(g, MonumentAndDeepConduct.Garrison.class)).toList();
        Mob[] intruder = new Mob[1];
        Mob killer = a.dummy(EntityType.IRON_GOLEM, 16.5, 17.5);
        test.runAtTickTime(80L, () -> {
            for (Guardian g : garrison) {
                UUID id = elder.getUUID();
                if (!Arena.heart(g).allegiance.sharesGroupWith(Arena.heart(elder).allegiance)
                        || !Arena.heart(g).allegiance.isCommander(id.getMostSignificantBits(), id.getLeastSignificantBits())) {
                    test.fail("does not follow the elder: " + g.position().subtract(a.at(0, 0, 0)));
                }
            }
            if (Arena.heart(elder).allegiance.role != CollectiveRole.LEADER) {
                test.fail("an elder that leads nobody");
            }
            intruder[0] = lifted(a, a.dummy(EntityType.AXOLOTL, 11.5, 11.5), 4.0);
        });
        double[] spread = new double[1];
        long[] fellAt = {-1L};
        boolean[] seen = new boolean[3];
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            if (intruder[0] == null) {
                return false;
            }
            if (fellAt[0] < 0L) {
                double widest = 0.0;
                for (Guardian g : garrison) {
                    for (Guardian h : garrison) {
                        widest = Math.max(widest, Math.toDegrees(Math.abs(TacticalMind.wrap(bearing(intruder[0], g) - bearing(intruder[0], h)))));
                    }
                }
                spread[0] = Math.max(spread[0], widest);
                if (spread[0] > 100.0 && Arena.isHurt(intruder[0])) {
                    fellAt[0] = now;
                    intruder[0].discard();
                    Arena.strike(elder, killer, 10000.0f);
                }
                return false;
            }
            seen[0] |= posts.get(0).isAvenging(now) && garrison.get(0).getTarget() == killer;
            seen[1] |= posts.get(1).isAvenging(now) && garrison.get(1).getTarget() == killer;
            seen[2] |= posts.get(2).isRouted(now) && Arena.heart(garrison.get(2)).allegiance.stance == MoraleStance.ROUTED;
            if (posts.get(2).isRouted(now) && garrison.get(2).getTarget() != null) {
                test.fail("fights while it runs");
            }
            for (Guardian g : garrison) {
                if (!a.level.getFluidState(g.blockPosition()).is(FluidTags.WATER)) {
                    test.fail("out of the water: " + g.position().subtract(a.at(0, 0, 0)));
                }
            }
            return seen[0] && seen[1] && seen[2] && !posts.get(2).isRouted(now)
                    && Arena.heart(garrison.get(2)).allegiance.stance == MoraleStance.HOLDING;
        }, () -> "spread " + spread[0] + ", elder fell at " + fellAt[0] + ", avenging, avenging, routed: " + Arrays.toString(seen)
                + ", now " + a.level.getGameTime() + " " + Arena.heart(garrison.get(2)).allegiance.stance + " alive " + garrison.get(2).isAlive());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "wardenDread", timeoutTicks = 700)
    public static void wardenKeepsBrainIntactAndRadiatesDreadToNearbyMobs(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        Warden warden = a.mob(EntityType.WARDEN, 14.5, 14.5);
        warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 1200L);
        Cow cow = a.mob(EntityType.COW, 9.5, 12.5);
        Mob piglet = a.mob(EntityType.PIG, 13.5, 8.5);
        Mob spider = a.mob(EntityType.CAVE_SPIDER, 9.5, 16.5);
        List<Mob> timid = List.of(cow, piglet, spider);
        timid.forEach(m -> Arena.heart(m).boldness = 0.15f);
        double[] nearest = timid.stream().mapToDouble(m -> m.distanceTo(warden)).toArray();
        double[] farthest = new double[3];
        float[] threat = new float[3];
        Mob golem = a.dummy(EntityType.IRON_GOLEM, 17.5, 17.5);
        boolean[] headFirst = new boolean[1];
        boolean[] hunted = new boolean[1];
        test.runAtTickTime(200L, () -> {
            Arena.inject(warden, golem, 1.0f); // whoever tries to make it fond of someone
            if (Arena.lambda(warden, golem) > 0.1f) {
                test.fail("a warden that can be talked round: " + Arena.lambda(warden, golem));
            }
            warden.increaseAngerAt(golem, 150, false);
        });
        a.eachTick(() -> {
            if (Cortex.of(warden).governs() || Cortex.canLead(warden)) {
                test.fail("someone else has the warden's body");
            }
            for (int i = 0; i < 3; i++) {
                farthest[i] = Math.max(farthest[i], timid.get(i).distanceTo(warden));
                threat[i] = Math.max(threat[i], Arena.heart(timid.get(i)).threatRaw);
            }
            // The golem, or one of the others that bumped into it before: that is for its Brain to decide
            headFirst[0] |= warden.getEntityAngryAt().filter(who -> headOff(warden, who) < 20.0).isPresent();
            hunted[0] |= warden.getTarget() != null;
        });
        a.doneWhen(() -> {
            boolean room = true;
            for (int i = 0; i < 3; i++) {
                room &= threat[i] > 0.3f && farthest[i] > nearest[i] + 2.5;
            }
            // It roars, comes and strikes all by itself
            return room && headFirst[0] && hunted[0] && (Arena.isHurt(golem) || timid.stream().anyMatch(Arena::isHurt));
        }, () -> "threat " + Arrays.toString(threat) + ", were at " + Arrays.toString(nearest) + ", got as far as " + Arrays.toString(farthest)
                + ", head " + headFirst[0] + ", hunted " + hunted[0] + ", golem hurt " + Arena.isHurt(golem));
    }

    /** Wings, fins and Brains lead themselves. */
    @GameTest(template = Arena.TEMPLATE, batch = "nobodyOnFoot", timeoutTicks = 200)
    public static void noneOfThemIsLedByTheLegs(GameTestHelper test) {
        Arena a = new Arena(test);
        for (EntityType<? extends Mob> type : List.<EntityType<? extends Mob>>of(EntityType.BEE, EntityType.PARROT, EntityType.BAT, EntityType.ALLAY,
                EntityType.PHANTOM, EntityType.COD, EntityType.SALMON, EntityType.TROPICAL_FISH, EntityType.PUFFERFISH, EntityType.SQUID,
                EntityType.GLOW_SQUID, EntityType.DOLPHIN, EntityType.AXOLOTL, EntityType.TURTLE, EntityType.FROG, EntityType.TADPOLE,
                EntityType.GUARDIAN, EntityType.ELDER_GUARDIAN, EntityType.WARDEN)) {
            Mob mob = a.dummy(type, MIDDLE, MIDDLE);
            if (Cortex.canLead(mob) || Cortex.of(mob).society().conduct() == null) {
                test.fail(type + " is led by the legs, or has no ways of its own");
            }
        }
        a.done();
    }
}
