package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CavalryCharge.Stage;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.gametest.BattleSpineGameTests.Field;
import com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.Blow;
import com.fluctlight.mc.server.ServerTickBudgets;
import com.fluctlight.mc.society.BattleMuster;
import com.fluctlight.mc.society.LegionConduct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.fluctlight.mc.gametest.BattleSpineGameTests.harden;
import static com.fluctlight.mc.gametest.BattleSpineGameTests.of;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.BLOWS;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.assertNobodyHurtTheirOwn;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.flatDistance;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.stage;

/** Lines that go in, riders who strike whomever they pass, and armies in which nobody is forgotten. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PushAndScaleGameTests {
    /** Blocks to the west of the arena, beyond the fields of all other tests. */
    private static final int WIDE_FIELD = 1700;

    private PushAndScaleGameTests() {
    }

    /** Someone who only stands there, and can take a lot. */
    private static RetainerEntity post(Field field, LegionClass c, double east, double south) {
        RetainerEntity soldier = field.soldier(c, east, south, false);
        soldier.setNoAi(true);
        harden(soldier, 1000.0);
        return soldier;
    }

    private static double gap(List<RetainerEntity> some, List<RetainerEntity> others) {
        return some.stream().filter(LivingEntity::isAlive).mapToDouble(s -> others.stream().filter(LivingEntity::isAlive)
                .mapToDouble(o -> flatDistance(s.position(), o.position())).min().orElse(99.0)).min().orElse(99.0);
    }

    // ---- The line goes in -----------------------------------------------------------------------------

    /** Crossbows alive, no horse anywhere: the wall shoots on its way, and then goes in. */
    @GameTest(template = Arena.TEMPLATE, batch = "push_black", timeoutTicks = 900)
    public static void blackLineWithLiveCrossbowsMarchesIntoMelee(GameTestHelper test) {
        Arena a = stage(test, 900L);
        Field field = Field.open(a);
        List<RetainerEntity> black = field.line(4, 2, 3, 1);
        black.forEach(s -> harden(s, 400.0));
        List<RetainerEntity> white = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            white.add(post(field, LegionClass.VIGIL_SHIELD, 24.0, (i - 4.5) * 1.2));
        }
        List<RetainerEntity> shields = of(black, LegionClass.OBSIDIAN_VANGUARD);
        List<RetainerEntity> bolts = of(black, LegionClass.SILENT_VOLLEY);
        Set<LivingEntity> shot = new HashSet<>();
        a.doneWhen(() -> {
            for (RetainerEntity s : bolts) {
                if (s.weaponBeat() == WeaponBeat.CROSSBOW_SHOT) {
                    shot.add(s);
                }
            }
            assertNobodyHurtTheirOwn(test);
            test.assertTrue(bolts.stream().allMatch(LivingEntity::isAlive), "the crossbows are gone");
            boolean shieldsStrike = BLOWS.stream().filter(b -> shields.contains((Object) b.attacker())).map(Blow::attacker).distinct().count() >= 3L;
            boolean pointsStrike = BLOWS.stream().anyMatch(b -> b.beat() == WeaponBeat.HALBERD_THRUST);
            if (!shieldsStrike || !pointsStrike || gap(shields, white) > 3.0) {
                return false;
            }
            test.assertTrue(shot.size() >= 2, "only " + shot.size() + " shot on the way in");
            field.close();
            return true;
        }, () -> String.format("the shields are %.1f away, %d have shot, %s", gap(shields, white), shot.size(), BLOWS.stream().limit(20).toList()));
    }

    /** The white line waits for its riders within bowshot, and goes in once they are gone. */
    @GameTest(template = Arena.TEMPLATE, batch = "push_white", timeoutTicks = 1200)
    public static void whiteLineWaitsForItsRidersAndThenGoesIn(GameTestHelper test) {
        Arena a = stage(test, 1200L);
        Field field = Field.open(a);
        List<RetainerEntity> white = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            white.add(field.soldier(LegionClass.VIGIL_SHIELD, 0.0, (i - 1.5) * 1.2, true));
        }
        for (int i = 0; i < 3; i++) {
            white.add(field.soldier(LegionClass.BELL_ARCHER, -3.0, (i - 1.0) * 1.8, true));
        }
        BattleMuster.enroll(a.level, white);
        white.forEach(s -> harden(s, 400.0));
        List<RetainerEntity> riders = List.of(field.knight(-6.0, 25.0, true), field.knight(-6.0, 28.0, true));
        riders.forEach(r -> {
            r.setNoAi(true);
            r.steed().setNoAi(true);
        });
        List<RetainerEntity> black = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            black.add(post(field, LegionClass.OBSIDIAN_VANGUARD, 26.0, (i - 3.5) * 1.2));
        }
        List<RetainerEntity> shields = of(white, LegionClass.VIGIL_SHIELD);
        double[] nearest = {99.0};
        long[] goneAt = {-1L};
        a.doneWhen(() -> {
            assertNobodyHurtTheirOwn(test);
            double gap = gap(shields, black);
            if (goneAt[0] < 0L) {
                nearest[0] = Math.min(nearest[0], gap);
                test.assertTrue(gap >= 8.0, String.format("did not wait for the riders: %.1f away", gap));
                if (test.getTick() < 400L) {
                    return false;
                }
                test.assertTrue(gap <= 13.0, String.format("waits out of bowshot: %.1f away", gap));
                riders.forEach(r -> {
                    r.steed().discard();
                    r.discard();
                });
                goneAt[0] = test.getTick();
                return false;
            }
            if (BLOWS.stream().filter(b -> shields.contains((Object) b.attacker())).map(Blow::attacker).distinct().count() < 2L) {
                return false;
            }
            field.close();
            return true;
        }, () -> String.format("waited at %.1f, riders gone at %d, now %.1f away", nearest[0], goneAt[0], gap(shields, black)));
    }

    // ---- Whom a rider passes --------------------------------------------------------------------------

    private static final double LANE = 14.0;
    private static final double PACE = 0.44;

    /**
     * Four horses run side by side, led by the test: one past enemies with the lance, one past enemies with the sword,
     * one between two charges, one with nobody near. The arms do their work, and the horses run as if nothing was there.
     */
    @GameTest(template = Arena.TEMPLATE, batch = "push_passing", timeoutTicks = 400)
    public static void ridersStrikeWhomeverTheyPassAndRideOnAsBefore(GameTestHelper test) {
        Arena a = stage(test, 400L);
        Field field = Field.open(a);
        List<RetainerEntity> knights = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            RetainerEntity knight = field.knight(-30.0, (i - 1.5) * LANE, true);
            knight.targetSelector.removeAllGoals(g -> true); // rides for nobody in particular
            harden(knight, 400.0);
            knights.add(knight);
        }
        RetainerEntity lance = knights.get(0);
        RetainerEntity sword = knights.get(1);
        RetainerEntity between = knights.get(2);
        RetainerEntity free = knights.get(3);
        List<List<RetainerEntity>> posts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            double z = (i - 1.5) * LANE;
            double out = i == 1 ? 2.1 : 2.8;
            posts.add(List.of(post(field, LegionClass.OBSIDIAN_CLEAVER, -8.0, z + out), post(field, LegionClass.OBSIDIAN_CLEAVER, 6.0, z - out)));
        }
        double[] off = {0.0};
        Set<Stage> struckIn = new HashSet<>();
        int[] seen = {0};
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            if (test.getTick() == 2L) {
                // After its last charge: before that it would be handed another lance on the way
                sword.setLanceSpent(true);
                LegionConduct.of(sword).charge().setChargesRidden(CavalryCharge.MAX_CHARGES);
            }
            if (test.getTick() == 22L) {
                LegionConduct.of(between).charge().begin(now);
                LegionConduct.of(between).charge().breakOff(now);
            }
            // From the first tick, or they stroll out of their lanes
            knights.forEach(k -> k.steed().gallop(-90.0f, test.getTick() >= 20L ? PACE : 0.0, now));
            for (int i = 0; i < 3; i++) {
                off[0] = Math.max(off[0], Math.abs(knights.get(i).getX() - free.getX()));
                off[0] = Math.max(off[0], Math.abs(knights.get(i).getZ() - field.at(0.0, (i - 1.5) * LANE).z));
            }
            for (; seen[0] < BLOWS.size(); seen[0]++) {
                Blow b = BLOWS.get(seen[0]);
                int lane = knights.indexOf(b.attacker());
                test.assertTrue(lane >= 0 && posts.get(lane).contains((Object) b.victim()), "not one it passes: " + b);
                boolean right = b.victim().getZ() > knights.get(lane).getZ(); // they ride east
                test.assertTrue(b.beat() == (lane == 1 ? WeaponBeat.LONGSWORD_SLASH : WeaponBeat.sweepTo(right ? 1 : -1)), "with the wrong arm, or to the wrong side: " + b);
                if (lane == 2) {
                    struckIn.add(between.chargeStage());
                }
            }
            if (free.getX() < field.at(14.0, 0.0).x) {
                return false;
            }
            for (int i = 0; i < 3; i++) {
                RetainerEntity knight = knights.get(i);
                for (RetainerEntity post : posts.get(i)) {
                    test.assertTrue(BLOWS.stream().filter(b -> b.attacker() == knight && b.victim() == post).count() == 1L,
                            "rider " + i + " passed " + WhiteKnightsAndBlackLegionGameTests.name(post) + ": " + BLOWS);
                }
            }
            test.assertTrue(struckIn.contains(Stage.REFORM), "not between two charges, but in " + struckIn);
            test.assertTrue(off[0] < 0.05, String.format("the blows moved the horses by %.3f", off[0]));
            field.close();
            return true;
        }, () -> String.format("off by %.3f, in %s, %s", off[0], struckIn, BLOWS));
    }

    // ---- Armies ---------------------------------------------------------------------------------------

    private static final class Muster {
        final Map<RetainerEntity, Vec3> from = new HashMap<>();
        final Set<RetainerEntity> stirred = new HashSet<>();

        void look() {
            from.forEach((s, at) -> {
                if (!s.isAlive() || flatDistance(s.position(), at) > 4.0 || s.weaponBeat().firstHit() >= 0) {
                    stirred.add(s);
                }
            });
        }

        List<String> idle() {
            return from.keySet().stream().filter(s -> !stirred.contains(s)).map(s -> s.legionClass() + " of " + s.nation() + " at " + s.blockPosition()).toList();
        }
    }

    @GameTest(template = Arena.TEMPLATE, batch = "scale_company", timeoutTicks = 1200)
    public static void nobodyIsForgottenInABattleOfNinetySix(GameTestHelper test) {
        army(test, 48, 5, 600L, 1200L);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "scale_army", timeoutTicks = 1200)
    public static void threeHundredAgainstThreeHundred(GameTestHelper test) {
        army(test, 300, 8, 700L, 1200L);
    }

    /** By command, on open land. Everybody takes part, the budgets grow and stay caps, and all of it can be taken away again. */
    private static void army(GameTestHelper test, int each, int chunks, long lasts, long timeout) {
        Arena a = stage(test, timeout);
        BlockPos at = BannerAndBattleGameTests.openLand(a, WIDE_FIELD, chunks, true);
        Vec3 here = Vec3.atBottomCenterOf(at);
        Muster muster = new Muster();
        long[] began = {0L};
        long[] last = {0L};
        List<Double> times = new ArrayList<>();
        int[] most = new int[4];
        double[] wide = {0.0};
        a.doneWhen(() -> {
            long nanos = System.nanoTime();
            if (test.getTick() < 20L) {
                return false;
            }
            FluctlightConfig.PerformanceTier tier = FluctlightConfig.performanceTier();
            if (muster.from.isEmpty()) {
                int standing = BannerAndBattleGameTests.run("fmark battle start candelis " + each + " vs ordvarg " + each + " at " + at.getX() + " " + at.getY() + " " + at.getZ(),
                        BannerAndBattleGameTests.director(a.level, here));
                test.assertTrue(standing == 2 * each, standing + " of " + 2 * each + " stand there");
                BannerAndBattleGameTests.cast(a.level).forEach(e -> {
                    if (e instanceof RetainerEntity s) {
                        muster.from.put(s, s.position());
                        wide[0] = Math.max(wide[0], Math.abs(s.getZ() - here.z));
                    }
                });
                test.assertTrue(muster.from.size() == 2 * each && wide[0] * 2.0 >= Math.min(9, Math.sqrt(each / 4.0)) * 12.0, "drawn up only " + 2.0 * wide[0] + " wide");
                began[0] = test.getTick();
                last[0] = System.nanoTime();
                FluctlightMod.LOGGER.info("[army] {} against {} drawn up in {} ms, {} wide", each, each, (last[0] - nanos) / 1_000_000L, Math.round(2.0 * wide[0]));
                return false;
            }
            times.add((nanos - last[0]) / 1.0e6);
            muster.look();
            assertNobodyHurtTheirOwn(test);
            most[0] = Math.max(most[0], ServerTickBudgets.losPerTick());
            most[1] = Math.max(most[1], ServerTickBudgets.pathfindsPerTick());
            most[2] = Math.max(most[2], ServerTickBudgets.lod0UpdatesPerTick());
            most[3] = Math.max(most[3], ServerTickBudgets.floorChecksPerTick());
            last[0] = System.nanoTime();
            long since = test.getTick() - began[0];
            if (since % 100L == 0L) {
                tell(muster, times, since);
            }
            if (since < lasts) {
                return false;
            }
            test.assertTrue(most[0] > tier.lineOfSight && most[1] > tier.pathfinds && most[2] > tier.lod0, "no relief: " + Arrays.toString(most));
            test.assertTrue(most[0] <= 320 && most[1] <= 30 && most[2] <= 120 && most[3] <= 480, "no caps any more: " + Arrays.toString(most));
            List<String> idle = muster.idle();
            test.assertTrue(idle.size() <= each / 10, idle.size() + " never did anything: " + idle.stream().limit(12).toList());
            for (NationId nation : List.of(NationId.CANDELIS, NationId.ORDVARG)) {
                long struck = BLOWS.stream().map(Blow::attacker).filter(e -> e instanceof RetainerEntity s && s.nation() == nation).distinct().count();
                test.assertTrue(struck >= each / 5, "only " + struck + " of " + nation + " struck anyone");
            }
            BannerAndBattleGameTests.run("fmark battle clear", BannerAndBattleGameTests.director(a.level, here));
            test.assertTrue(BannerAndBattleGameTests.cast(a.level).isEmpty(), "someone was left on the field");
            BannerAndBattleGameTests.openLand(a, WIDE_FIELD, chunks, false);
            return true;
        }, () -> "idle " + muster.idle().size() + ", budgets " + Arrays.toString(most));
    }

    private static void tell(Muster muster, List<Double> times, long since) {
        double[] sorted = times.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        Map<String, Integer> alive = new HashMap<>();
        muster.from.keySet().stream().filter(LivingEntity::isAlive).forEach(s -> alive.merge(s.nation() + (s.steed() != null ? " mounted" : ""), 1, Integer::sum));
        long passing = BLOWS.stream().filter(b -> b.beat().isSweep() || b.beat() == WeaponBeat.LONGSWORD_SLASH && b.attacker().isPassenger()).count();
        FluctlightMod.LOGGER.info("[army] tick {}: {} idle, {} alive, {} blows ({} from the saddle); ms per tick mean {}, median {}, 95% {}, worst {}", since,
                muster.idle().size(), alive, BLOWS.size(), passing, String.format("%.1f", Arrays.stream(sorted).average().orElse(0.0)),
                String.format("%.1f", sorted[sorted.length / 2]), String.format("%.1f", sorted[(int) (sorted.length * 0.95)]), String.format("%.1f", sorted[sorted.length - 1]));
        times.clear();
    }
}
