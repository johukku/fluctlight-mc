package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.CavalryCharge.Stage;
import com.fluctlight.mc.core.legion.CavalryPosture;
import com.fluctlight.mc.core.legion.FormationDoctrine;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.gametest.BattleSpineGameTests.Field;
import com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.Blow;
import com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.Watch;
import com.fluctlight.mc.society.BattleMuster;
import com.fluctlight.mc.society.LegionConduct;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.fluctlight.mc.gametest.BattleSpineGameTests.astray;
import static com.fluctlight.mc.gametest.BattleSpineGameTests.harden;
import static com.fluctlight.mc.gametest.BattleSpineGameTests.of;
import static com.fluctlight.mc.gametest.BattleSpineGameTests.stands;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.BLOWS;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.assertNobodyHurtTheirOwn;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.flatDistance;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.stage;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.told;

/**
 * What a squad makes of being many or few, and what a lance and a horse do to more than one at a time. On the same open
 * land as {@link BattleSpineGameTests}.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForceBalanceDoctrineGameTests {
    private ForceBalanceDoctrineGameTests() {
    }

    /** Someone who only stands there, and can take a lot. */
    private static RetainerEntity post(Field field, LegionClass c, double east, double south) {
        RetainerEntity soldier = field.soldier(c, east, south, true);
        soldier.setNoAi(true);
        harden(soldier, 400.0);
        return soldier;
    }

    private static Watch[] watch(Arena a, List<RetainerEntity> soldiers) {
        return soldiers.stream().map(s -> new Watch(a, s)).toArray(Watch[]::new);
    }

    private static Vec3 middleOf(List<? extends LivingEntity> all) {
        return new Vec3(all.stream().mapToDouble(LivingEntity::getX).average().orElse(0.0), 0.0,
                all.stream().mapToDouble(LivingEntity::getZ).average().orElse(0.0));
    }

    private static double bearing(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(to.z - from.z, to.x - from.x));
    }

    private static double between(double a, double b) {
        double d = Math.abs(a - b) % 360.0;
        return d > 180.0 ? 360.0 - d : d;
    }

    /** The widest gap between these bearings, all the way around. */
    private static double widestGap(double[] bearings) {
        double[] sorted = bearings.clone();
        Arrays.sort(sorted);
        double widest = 0.0;
        for (int i = 0; i < sorted.length; i++) {
            widest = Math.max(widest, i + 1 < sorted.length ? sorted[i + 1] - sorted[i] : sorted[0] + 360.0 - sorted[i]);
        }
        return widest;
    }

    // ---- The lance and the horse ----------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "balance_sweep_right", timeoutTicks = 600)
    public static void theLanceSweepsEveryoneOnTheRight(GameTestHelper test) {
        sweepsTo(test, 1);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "balance_sweep_left", timeoutTicks = 600)
    public static void theLanceSweepsEveryoneOnTheLeft(GameTestHelper test) {
        sweepsTo(test, -1);
    }

    /** One in the way takes the point; behind that one there are three beside the way, and one sweep to their side is for all of them. */
    private static void sweepsTo(GameTestHelper test, int side) {
        Arena a = stage(test, 600L);
        Field field = Field.open(a);
        RetainerEntity first = post(field, LegionClass.OBSIDIAN_CLEAVER, 9.0, 0.0);
        List<RetainerEntity> beside = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            beside.add(post(field, LegionClass.OBSIDIAN_CLEAVER, 1.0 - 1.3 * i, -2.9 * side)); // north is to the right of who rides west
        }
        RetainerEntity knight = field.knight(27.0, 0.0, false);
        field.onTheHills(LegionClass.VIGIL_SHIELD, 3);
        Watch w = new Watch(a, knight);
        WeaponBeat wanted = WeaponBeat.sweepTo(side);
        int[] seen = {0};
        a.doneWhen(() -> {
            if (!field.begin(List.of(knight))) {
                return false;
            }
            w.look();
            for (; seen[0] < BLOWS.size(); seen[0]++) {
                Blow b = BLOWS.get(seen[0]);
                if (b.attacker() == knight && b.beat().isSweep()) {
                    double yaw = Math.toRadians(knight.steed().getYRot());
                    double right = -Math.sin(yaw) * (b.victim().getZ() - knight.getZ()) - Math.cos(yaw) * (b.victim().getX() - knight.getX());
                    test.assertTrue(right * b.beat().side() > -1.0, String.format("%s, but they are %.1f to the right: %s", b, right, told(w)));
                }
            }
            test.assertFalse(w.was(Stage.HALTED) || knight.isLanceSpent(), "lost the lance: " + told(w));
            if (!w.was(Stage.REFORM)) {
                return false;
            }
            long out = w.stagesAt.get(w.stages.indexOf(Stage.REFORM));
            List<Blow> pass = BLOWS.stream().filter(b -> b.attacker() == knight && b.at() <= out).toList();
            test.assertTrue(pass.stream().map(Blow::victim).distinct().count() == pass.size(), "struck twice in one pass: " + told(w));
            test.assertTrue(pass.stream().anyMatch(b -> b.victim() == first && b.beat() == WeaponBeat.LANCE_THRUST), "not with the point: " + told(w));
            List<Blow> swept = pass.stream().filter(b -> beside.contains((Object) b.victim())).toList();
            test.assertTrue(swept.size() >= 2 && swept.stream().allMatch(b -> b.beat() == wanted), swept.size() + " swept to the side of " + wanted + ": " + told(w));
            test.assertTrue(swept.getLast().at() - swept.getFirst().at() <= 2L, "not in one sweep: " + told(w));
            field.close();
            return true;
        }, () -> told(w));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "balance_trample", timeoutTicks = 600)
    public static void aGallopingHorseBreaksIntoAWallOfShields(GameTestHelper test) {
        Arena a = stage(test, 600L);
        Field field = Field.open(a);
        List<RetainerEntity> wall = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            RetainerEntity shield = post(field, LegionClass.OBSIDIAN_VANGUARD, 0.0, (i - 1) * 1.1);
            shield.setShieldRaised(true);
            wall.add(shield);
        }
        RetainerEntity knight = field.knight(26.0, 0.0, false);
        WarhorseEntity horse = knight.steed();
        field.onTheHills(LegionClass.VIGIL_SHIELD, 2);
        Watch w = new Watch(a, knight);
        a.doneWhen(() -> {
            if (!field.begin(List.of(knight))) {
                return false;
            }
            w.look();
            test.assertFalse(w.was(Stage.HALTED), "shields alone do not stop a horse: " + told(w));
            if (!w.was(Stage.REFORM)) {
                return false;
            }
            long out = w.stagesAt.get(w.stages.indexOf(Stage.REFORM));
            List<Blow> trampled = BLOWS.stream().filter(b -> b.attacker() == horse && b.at() <= out).toList();
            test.assertTrue(trampled.size() >= 2 && trampled.stream().allMatch(b -> wall.contains((Object) b.victim())), "ran over " + trampled + ": " + told(w));
            test.assertTrue(trampled.stream().map(Blow::victim).distinct().count() == trampled.size(), "ran over the same one twice: " + told(w));
            float least = CavalryCharge.trampleDamage(CavalryCharge.PIERCING_SPEED, true);
            test.assertTrue(trampled.stream().allMatch(b -> b.raw() >= least - 0.01f && b.raw() <= CavalryCharge.TRAMPLE_SHIELD_DAMAGE + 0.01f),
                    "not with the weight of a horse on a shield: " + trampled);
            test.assertTrue(wall.stream().allMatch(s -> s.getHealth() < s.getMaxHealth()), "someone was left out: " + told(w));
            field.close();
            return true;
        }, () -> told(w));
    }

    /** The same wall, with one point in it. */
    @GameTest(template = Arena.TEMPLATE, batch = "balance_trample_braced", timeoutTicks = 600)
    public static void noWeightGetsPastABracedHalberd(GameTestHelper test) {
        Arena a = stage(test, 600L);
        Field field = Field.open(a);
        List<RetainerEntity> wall = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            RetainerEntity shield = post(field, LegionClass.OBSIDIAN_VANGUARD, 0.0, (i - 0.5) * 2.0);
            shield.setShieldRaised(true);
            wall.add(shield);
        }
        RetainerEntity point = post(field, LegionClass.IRONGATE_HALBERDIER, 0.0, 0.0);
        point.setBraceActive(true);
        RetainerEntity knight = field.knight(26.0, 0.0, false);
        WarhorseEntity horse = knight.steed();
        field.onTheHills(LegionClass.VIGIL_SHIELD, 2);
        Watch w = new Watch(a, knight);
        long[] haltedAt = {-1L};
        a.doneWhen(() -> {
            if (!field.begin(List.of(knight))) {
                return false;
            }
            w.look();
            test.assertFalse(w.was(Stage.BREAKTHROUGH) && haltedAt[0] < 0L, "rode through a point: " + told(w));
            if (haltedAt[0] < 0L && w.stage() == Stage.HALTED) {
                haltedAt[0] = w.now;
            }
            test.assertTrue(BLOWS.stream().noneMatch(b -> b.attacker() == horse || b.attacker() == knight && b.at() <= haltedAt[0] + 10L),
                    "someone was ridden down all the same: " + told(w));
            if (haltedAt[0] < 0L || w.now - haltedAt[0] < 30L) {
                return false;
            }
            field.close();
            return true;
        }, () -> "halted at " + haltedAt[0] + ", " + told(w));
    }

    // ---- The white riders -----------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "balance_spearhead", timeoutTicks = 600)
    public static void asManyAsTheyAreTheRidersStrikeAtOnePlace(GameTestHelper test) {
        Arena a = stage(test, 600L);
        Field field = Field.open(a);
        // One wing of the line has a point, the other has none
        List<RetainerEntity> line = List.of(post(field, LegionClass.IRONGATE_HALBERDIER, 0.0, -3.0), post(field, LegionClass.OBSIDIAN_VANGUARD, 0.0, -1.5),
                post(field, LegionClass.OBSIDIAN_VANGUARD, 0.0, 1.5), post(field, LegionClass.OBSIDIAN_VANGUARD, 0.0, 3.0));
        line.getFirst().setBraceActive(true);
        List<RetainerEntity> knights = List.of(field.knight(26.0, -2.5, false), field.knight(26.0, 0.0, false), field.knight(26.0, 2.5, false));
        BattleMuster.enroll(a.level, knights);
        Watch[] watches = watch(a, knights);
        Set<LivingEntity> agreed = new HashSet<>();
        a.doneWhen(() -> {
            if (!field.begin(knights)) {
                return false;
            }
            for (Watch w : watches) {
                w.look();
                LegionConduct c = LegionConduct.of(w.who);
                test.assertValueEqual(c.posture(a.level, w.now), CavalryPosture.SPEARHEAD_FOCUS, "posture");
                test.assertFalse(w.was(Stage.HALTED), "rode at the point: " + told(watches));
                if (w.stage() == Stage.TROT && w.stageAge() == 0L) {
                    LivingEntity breach = c.breach(a.level, w.now);
                    test.assertTrue(breach != null, "nobody has said where: " + told(watches));
                    agreed.add(breach);
                }
            }
            if (!Arrays.stream(watches).allMatch(w -> w.was(Stage.REFORM))) {
                return false;
            }
            test.assertTrue(agreed.size() == 1 && !agreed.contains(line.getFirst()), "they strike at " + agreed + ": " + told(watches));
            long[] setOff = Arrays.stream(watches).mapToLong(w -> w.stagesAt.get(w.stages.indexOf(Stage.TROT))).sorted().toArray();
            test.assertTrue(setOff[2] - setOff[0] <= 10L, "not together: " + told(watches));
            assertNobodyHurtTheirOwn(test);
            field.close();
            return true;
        }, () -> "at " + agreed + ", " + told(watches));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "balance_encircle", timeoutTicks = 1600)
    public static void manyRidersComeInFromAllSidesAgainAndAgain(GameTestHelper test) {
        Arena a = stage(test, 1600L);
        Field field = Field.open(a);
        List<RetainerEntity> foes = List.of(post(field, LegionClass.OBSIDIAN_CLEAVER, 0.0, -1.0), post(field, LegionClass.OBSIDIAN_CLEAVER, 0.0, 1.0));
        foes.forEach(f -> harden(f, 1000.0));
        List<RetainerEntity> knights = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            knights.add(field.knight(24.0, (i - 1.5) * 2.5, false));
        }
        BattleMuster.enroll(a.level, knights);
        Watch[] watches = watch(a, knights);
        Vec3 middle = middleOf(foes);
        List<Double> from = new ArrayList<>();
        int[] charges = new int[4];
        long[] around = {0L, 0L};
        a.doneWhen(() -> {
            if (!field.begin(knights)) {
                return false;
            }
            for (int i = 0; i < watches.length; i++) {
                Watch w = watches[i];
                w.look();
                if (test.getTick() > 60L) {
                    test.assertValueEqual(LegionConduct.of(w.who).posture(a.level, w.now), CavalryPosture.DISPERSED_ENCIRCLE, "posture");
                }
                test.assertTrue(w.who.isAlive() && w.who.steed() != null && !w.who.isLanceSpent(), "worse off than before: " + told(watches));
                if (w.stage() == Stage.TROT && w.stageAge() == 0L) {
                    charges[i]++;
                    from.add(bearing(middle, w.who.position()));
                }
            }
            if (test.getTick() > 300L && Arrays.stream(watches).filter(w -> !w.who.chargeStage().equals(Stage.GALLOP)).count() >= 3) {
                around[0]++;
                double gap = widestGap(knights.stream().mapToDouble(k -> bearing(middle, k.position())).toArray());
                around[1] += gap <= 200.0 ? 1 : 0;
            }
            assertNobodyHurtTheirOwn(test);
            if (Arrays.stream(charges).anyMatch(n -> n < 3)) {
                return false;
            }
            double gap = widestGap(from.stream().mapToDouble(Double::doubleValue).toArray());
            test.assertTrue(gap <= 120.0, String.format("a side of %.0f degrees from which nobody ever comes: %s", gap, from));
            test.assertTrue(around[1] >= around[0] * 0.6, "they ride in one heap, " + around[1] + " of " + around[0] + ": " + told(watches));
            field.close();
            return true;
        }, () -> "charges " + Arrays.toString(charges) + " from " + from + ", around " + Arrays.toString(around) + ", " + told(watches));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "balance_cluster", timeoutTicks = 700)
    public static void fewRidersKeepTogetherAndOutOfReach(GameTestHelper test) {
        Arena a = stage(test, 700L);
        Field field = Field.open(a);
        List<RetainerEntity> black = field.line(5, 5, 0, 0);
        black.forEach(s -> harden(s, 400.0));
        List<RetainerEntity> white = new ArrayList<>(List.of(field.knight(22.0, -1.5, false), field.knight(22.0, 1.5, false),
                field.soldier(LegionClass.BELL_ARCHER, 24.0, -5.0, false), field.soldier(LegionClass.BELL_ARCHER, 24.0, 5.0, false)));
        BattleMuster.enroll(a.level, white);
        List<RetainerEntity> knights = white.subList(0, 2);
        List<RetainerEntity> archers = white.subList(2, 4);
        Watch[] watches = watch(a, knights);
        long[] ticks = new long[4]; // looked at, out of reach, close together, on the side of the bows
        a.doneWhen(() -> {
            if (!field.begin(white)) {
                return false;
            }
            long now = a.level.getGameTime();
            for (Watch w : watches) {
                w.look();
                if (test.getTick() > 60L) {
                    test.assertValueEqual(LegionConduct.of(w.who).posture(a.level, now), CavalryPosture.CLUSTER_SKIRMISH, "posture");
                }
                test.assertTrue(w.who.isAlive() && w.who.steed() != null && !w.was(Stage.HALTED), "rode into the points: " + told(watches));
            }
            if (test.getTick() < 120L) {
                return false;
            }
            Vec3 middle = middleOf(black);
            ticks[0]++;
            ticks[1] += knights.stream().allMatch(k -> flatDistance(k.position(), middle) >= 10.0) ? 1 : 0;
            ticks[2] += flatDistance(knights.get(0).position(), knights.get(1).position()) <= 10.0 ? 1 : 0;
            double bows = bearing(middle, middleOf(archers));
            ticks[3] += knights.stream().allMatch(k -> between(bearing(middle, k.position()), bows) <= 120.0) ? 1 : 0;
            assertNobodyHurtTheirOwn(test);
            if (ticks[0] < 400L) {
                return false;
            }
            for (int i = 1; i < ticks.length; i++) {
                test.assertTrue(ticks[i] >= 300L, "out of reach, together, beside the bows: " + Arrays.toString(ticks) + ", " + told(watches));
            }
            field.close();
            return true;
        }, () -> Arrays.toString(ticks) + ", " + told(watches));
    }

    // ---- The black line -------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "balance_ring", timeoutTicks = 1200)
    public static void manyCloseIntoARingThatLooksEverywhere(GameTestHelper test) {
        Arena a = stage(test, 1200L);
        Field field = Field.open(a);
        List<RetainerEntity> black = field.line(4, 4, 2, 2);
        black.forEach(s -> harden(s, 400.0));
        List<RetainerEntity> knights = List.of(field.knight(26.0, -1.0, false), field.knight(26.0, 1.0, false));
        BattleMuster.enroll(a.level, knights);
        Watch[] watches = watch(a, knights);
        List<RetainerEntity> outside = new ArrayList<>(of(black, LegionClass.OBSIDIAN_VANGUARD));
        outside.addAll(of(black, LegionClass.IRONGATE_HALBERDIER));
        long[] closed = {0L};
        int[] together = {0};
        String[] shape = {""};
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            for (Watch w : watches) {
                w.look();
            }
            if (test.getTick() < 60L) {
                return false;
            }
            for (RetainerEntity s : black) {
                test.assertValueEqual(LegionConduct.of(s).doctrine(a.level, now), FormationDoctrine.RING_FORMATION, "drill of " + s.legionClass());
            }
            together[0] = Math.max(together[0], (int) black.stream().filter(RetainerEntity::isBraceActive).count());
            assertNobodyHurtTheirOwn(test);
            if (black.stream().allMatch(s -> stands(a, s) && astray(a, s) >= 0.0 && astray(a, s) <= 1.2)) {
                Vec3 middle = middleOf(of(black, LegionClass.OBSIDIAN_VANGUARD));
                double[] bearings = outside.stream().mapToDouble(s -> bearing(middle, s.position())).toArray();
                double gap = widestGap(bearings);
                double worst = outside.stream().filter(s -> !s.isBraceActive() && s.weaponBeat() == WeaponBeat.NONE)
                        .mapToDouble(s -> between(s.getYRot() + 90.0, bearing(middle, s.position()))).max().orElse(0.0);
                double shields = of(black, LegionClass.OBSIDIAN_VANGUARD).stream().mapToDouble(s -> flatDistance(middle, s.position())).min().orElse(0.0);
                double inside = black.stream().filter(s -> !outside.contains(s)).mapToDouble(s -> flatDistance(middle, s.position())).max().orElse(99.0);
                shape[0] = String.format("gap %.0f, off %.0f, shields at %.1f, the others within %.1f", gap, worst, shields, inside);
                if (gap <= 75.0 && worst <= 40.0 && inside < shields - 0.5) {
                    closed[0]++;
                }
            }
            if (closed[0] < 60L || together[0] < 2) {
                return false;
            }
            field.close();
            return true;
        }, () -> "closed for " + closed[0] + ", braced together " + together[0] + ", last " + shape[0] + ", "
                + black.stream().map(s -> String.format("%s %.1f", s.legionClass(), astray(a, s))).toList() + ", " + told(watches));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "balance_detail", timeoutTicks = 1600)
    public static void fewDealWithOneAfterTheOther(GameTestHelper test) {
        Arena a = stage(test, 1600L);
        Field field = Field.open(a);
        List<RetainerEntity> black = field.line(3, 1, 2, 2);
        black.forEach(s -> harden(s, 400.0));
        for (int i = 0; i < 10; i++) {
            post(field, LegionClass.VIGIL_SHIELD, 24.0 + i % 2 * 1.5, (i - 4.5) * 1.5);
        }
        List<RetainerEntity> strays = List.of(post(field, LegionClass.BELL_ARCHER, 9.0, 9.0), post(field, LegionClass.BELL_ARCHER, 11.0, -11.0));
        strays.forEach(s -> harden(s, 60.0));
        List<RetainerEntity> shields = of(black, LegionClass.OBSIDIAN_VANGUARD);
        List<LivingEntity> inTurn = new ArrayList<>();
        long[] astraySince = new long[shields.size()];
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            assertNobodyHurtTheirOwn(test);
            if (test.getTick() < 60L) {
                return false;
            }
            LivingEntity focus = LegionConduct.of(black.getFirst()).focus(a.level, now);
            for (RetainerEntity s : black) {
                test.assertValueEqual(LegionConduct.of(s).doctrine(a.level, now), FormationDoctrine.DEFEAT_IN_DETAIL, "drill of " + s.legionClass());
                test.assertTrue(LegionConduct.of(s).focus(a.level, now) == focus, "everyone for themselves: " + told());
            }
            if (focus != null && !inTurn.contains(focus)) {
                inTurn.add(focus);
            }
            if (test.getTick() > 160L) {
                for (int i = 0; i < astraySince.length; i++) {
                    // The places move at once when the wall turns, and those who stand in them need a moment
                    if (astraySince[i] == 0L || astray(a, shields.get(i)) <= 1.8) {
                        astraySince[i] = now;
                    }
                    test.assertTrue(now - astraySince[i] <= 30L, String.format("a shield %.1f from its place: %s", astray(a, shields.get(i)), told()));
                }
            }
            if (strays.stream().anyMatch(LivingEntity::isAlive)) {
                return false;
            }
            test.assertTrue(inTurn.size() >= 2 && strays.containsAll(inTurn.subList(0, 2)), "not the strays first: " + inTurn);
            for (RetainerEntity stray : strays) {
                Set<LegionClass> by = new HashSet<>();
                BLOWS.stream().filter(b -> b.victim() == stray && b.attacker() instanceof RetainerEntity).forEach(b -> by.add(((RetainerEntity) b.attacker()).legionClass()));
                test.assertTrue(by.size() >= 2 && !by.contains(LegionClass.OBSIDIAN_VANGUARD), "only " + by + " dealt with " + stray + ": " + told());
            }
            field.close();
            return true;
        }, () -> "in turn " + inTurn + ", strays " + strays.stream().map(LivingEntity::getHealth).toList() + ", "
                + black.stream().map(s -> String.format("%s %.1f", s.legionClass(), astray(a, s))).toList() + ", " + told());
    }
}
