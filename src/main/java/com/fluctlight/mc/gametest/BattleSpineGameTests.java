package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.FormationDoctrine;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.Blow;
import com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.Watch;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.society.BattleMuster;
import com.fluctlight.mc.society.LegionConduct;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.BLOWS;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.assertNobodyHurtTheirOwn;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.flatDistance;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.lanceBlows;
import static com.fluctlight.mc.gametest.WhiteKnightsAndBlackLegionGameTests.told;

/**
 * What a battle is made of: horses that come again and again, and a line that waits for them. All of it needs more room
 * than the arena has, and takes place on the open land beside it.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BattleSpineGameTests {
    /** Blocks to the west of the arena, beyond the fields of the other tests. */
    private static final int FIELD = 1100;
    private static final int CHUNKS = 5;

    private BattleSpineGameTests() {
    }

    // ---- The field ------------------------------------------------------------------------------------

    /** East is where the line looks; the riders come from there. */
    private record Field(Arena a, BlockPos middle) {
        static Field open(Arena a) {
            return new Field(a, BannerAndBattleGameTests.openLand(a, FIELD, CHUNKS, true));
        }

        void close() {
            BannerAndBattleGameTests.openLand(a, FIELD, CHUNKS, false);
        }

        Vec3 at(double east, double south) {
            return new Vec3(middle.getX() + 0.5 + east, middle.getY(), middle.getZ() + 0.5 + south);
        }

        /** With a fixed, unremarkable character, and looking east or west. */
        RetainerEntity soldier(LegionClass c, double east, double south, boolean looksEast) {
            RetainerEntity soldier = ModEntities.typeOf(c).create(a.level);
            stand(soldier, at(east, south), looksEast);
            a.test.assertTrue(a.level.addFreshEntity(soldier), "no " + c);
            Arena.heart(soldier).initTemperament(0.7f, 0.4f, 0.2f, 0.5f);
            soldier.outfit();
            return soldier;
        }

        RetainerEntity knight(double east, double south, boolean looksEast) {
            RetainerEntity knight = soldier(LegionClass.LAMPBEARER_LANCER, east, south, looksEast);
            WarhorseEntity horse = knight.summonSteed(a.level);
            a.test.assertTrue(horse != null && knight.getVehicle() == horse, "the knight has no horse");
            Arena.heart(horse).initTemperament(0.7f, 0.4f, 0.2f, 0.5f);
            stand(horse, at(east, south), looksEast);
            stand(knight, knight.position(), looksEast);
            return knight;
        }

        /** Shields, halberds behind them, crossbows behind those, a cleaver on either wing: one squad from the start. */
        List<RetainerEntity> line(int shields, int halberds, int crossbows, int cleavers) {
            List<RetainerEntity> all = new ArrayList<>();
            row(all, LegionClass.OBSIDIAN_VANGUARD, shields, 0.0, 1.2);
            row(all, LegionClass.IRONGATE_HALBERDIER, halberds, -1.5, 1.2);
            row(all, LegionClass.SILENT_VOLLEY, crossbows, -3.0, 2.2);
            row(all, LegionClass.OBSIDIAN_CLEAVER, cleavers, -1.5, 6.0);
            BattleMuster.enroll(a.level, all);
            return all;
        }

        private void row(List<RetainerEntity> all, LegionClass c, int count, double east, double apart) {
            for (int i = 0; i < count; i++) {
                all.add(soldier(c, east, (i - (count - 1) / 2.0) * apart, true));
            }
        }
    }

    private static void stand(Mob mob, Vec3 at, boolean looksEast) {
        float yaw = looksEast ? -90.0f : 90.0f;
        mob.moveTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    /** So that the fight lasts as long as the test wants to look at it. */
    private static void harden(RetainerEntity soldier, double health) {
        soldier.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        soldier.setHealth((float) health);
    }

    private static List<RetainerEntity> of(List<RetainerEntity> all, LegionClass c) {
        return all.stream().filter(s -> s.legionClass() == c).toList();
    }

    /** How far it is from its place in the line; -1 if it has none. */
    private static double astray(Arena a, RetainerEntity soldier) {
        Vec3 post = LegionConduct.of(soldier).post(a.level, a.level.getGameTime());
        return post == null ? -1.0 : flatDistance(post, soldier.position());
    }

    private static boolean stands(Arena a, RetainerEntity soldier) {
        return soldier.isAlive() && !LegionConduct.of(soldier).isDown(a.level.getGameTime());
    }

    // ---- The riders -----------------------------------------------------------------------------------

    /** The stages of a whole pass, in this order. */
    private static final List<CavalryCharge.Stage> PASS = List.of(CavalryCharge.Stage.VISOR, CavalryCharge.Stage.TROT, CavalryCharge.Stage.GALLOP,
            CavalryCharge.Stage.IMPACT, CavalryCharge.Stage.BREAKTHROUGH, CavalryCharge.Stage.REFORM);

    /** How often it has ridden the whole of it, one after another. */
    private static int passes(Watch w) {
        int passes = 0;
        int next = 0;
        for (CavalryCharge.Stage stage : w.stages) {
            if (stage == PASS.get(next)) {
                if (++next == PASS.size()) {
                    passes++;
                    next = 0;
                }
            } else if (next > 0) {
                next = stage == PASS.getFirst() ? 1 : 0;
            }
        }
        return passes;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "spine_cycle", timeoutTicks = 1600)
    public static void whiteCavalryChargesThroughReformsAndChargesAgain(GameTestHelper test) {
        Arena a = WhiteKnightsAndBlackLegionGameTests.stage(test, 1600L);
        Field field = Field.open(a);
        List<RetainerEntity> foes = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            RetainerEntity foe = field.soldier(LegionClass.OBSIDIAN_CLEAVER, 0.0, (i - 1.5) * 2.0, true);
            foe.setNoAi(true);
            harden(foe, 400.0);
            foes.add(foe);
        }
        List<RetainerEntity> knights = List.of(field.knight(24.0, -1.0, false), field.knight(24.0, 1.0, false));
        BattleMuster.enroll(a.level, knights);
        Watch[] watches = knights.stream().map(k -> new Watch(a, k)).toArray(Watch[]::new);
        long[] slowSince = {-1L, -1L};
        a.doneWhen(() -> {
            boolean done = true;
            for (int i = 0; i < watches.length; i++) {
                Watch w = watches[i];
                w.look();
                RetainerEntity knight = w.who;
                String tale = told(watches);
                test.assertTrue(knight.isAlive() && knight.steed() != null, "no longer in the saddle: " + tale);
                test.assertFalse(knight.isLanceSpent() || w.was(CavalryCharge.Stage.HALTED), "lost the lance with no halberd there: " + tale);
                test.assertTrue(w.lastBeat(WeaponBeat.LONGSWORD_SLASH) < 0L && w.lastBeat(WeaponBeat.SWORD_DRAW) < 0L, "took to the sword: " + tale);
                // Among them it rides, and never stands to trade blows
                double nearest = foes.stream().mapToDouble(f -> flatDistance(f.position(), knight.position())).min().orElse(99.0);
                if (nearest > 5.0 || w.pace > 0.15) {
                    slowSince[i] = -1L;
                } else if (slowSince[i] < 0L) {
                    slowSince[i] = w.now;
                }
                test.assertTrue(slowSince[i] < 0L || w.now - slowSince[i] < 10L, "stands among them: " + tale);
                if (w.stage() == CavalryCharge.Stage.REFORM && w.stageAge() == 0L && w.stages.get(w.stages.size() - 2) == CavalryCharge.Stage.BREAKTHROUGH) {
                    test.assertTrue(nearest >= CavalryCharge.CLEAR_DISTANCE - 3.0, String.format("came about %.1f from them: %s", nearest, tale));
                }
                done &= passes(w) >= 2 && w.stages.lastIndexOf(CavalryCharge.Stage.GALLOP) > w.stages.lastIndexOf(CavalryCharge.Stage.REFORM);
            }
            assertNobodyHurtTheirOwn(test);
            if (!done) {
                return false;
            }
            // Three times down the field by now: the point once in every pass, and nobody twice in the same one
            for (Watch w : watches) {
                long began = Long.MIN_VALUE;
                for (int i = 0; i <= w.stages.size(); i++) {
                    if (i < w.stages.size() && w.stages.get(i) != CavalryCharge.Stage.VISOR) {
                        continue;
                    }
                    long from = began;
                    long to = i < w.stages.size() ? w.stagesAt.get(i) : Long.MAX_VALUE;
                    List<Blow> pass = lanceBlows(w.who).stream().filter(b -> b.at() >= from && b.at() < to).toList();
                    test.assertTrue(pass.stream().map(Blow::victim).distinct().count() == pass.size(), "struck twice in one pass: " + told(w));
                    test.assertTrue(pass.stream().filter(b -> b.beat() == WeaponBeat.LANCE_THRUST).count() <= 1L, "two points in one pass: " + told(w));
                    began = to;
                }
                test.assertTrue(lanceBlows(w.who).stream().filter(b -> b.beat() == WeaponBeat.LANCE_THRUST).count() >= 2L, "missed: " + told(w));
            }
            field.close();
            return true;
        }, () -> told(watches));
    }

    // ---- The line -------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "spine_line", timeoutTicks = 900)
    public static void antiCavalryLineHoldsItsRanksAgainstTheCharge(GameTestHelper test) {
        Arena a = WhiteKnightsAndBlackLegionGameTests.stage(test, 900L);
        Field field = Field.open(a);
        List<RetainerEntity> line = field.line(4, 3, 3, 2);
        line.forEach(s -> harden(s, 200.0));
        List<RetainerEntity> knights = List.of(field.knight(26.0, -1.0, false), field.knight(26.0, 1.0, false));
        BattleMuster.enroll(a.level, knights);
        knights.forEach(k -> harden(k, 200.0));
        Watch[] watches = knights.stream().map(k -> new Watch(a, k)).toArray(Watch[]::new);
        double[] most = new double[line.size()];
        long[] astraySince = new long[line.size()];
        long[] began = {0L};
        int[] together = {0};
        long[] haltedAt = {-1L};
        a.doneWhen(() -> {
            for (Watch w : watches) {
                w.look();
            }
            long now = a.level.getGameTime();
            if (test.getTick() < 60L) {
                began[0] = now;
                return false; // time to fall in
            }
            for (int i = 0; i < line.size(); i++) {
                RetainerEntity s = line.get(i);
                if (stands(a, s)) {
                    double off = astray(a, s);
                    test.assertTrue(off >= 0.0, "has no place in the line: " + s.legionClass() + ", " + told(watches));
                    most[i] = Math.max(most[i], off);
                    double leash = s.legionClass() == LegionClass.OBSIDIAN_CLEAVER ? FormationDoctrine.DEFAULT.profile().reserveLeashRadius() : 1.0;
                    // The places move at once when the line turns, and those who stand in them need a moment
                    if (off <= leash + 0.75) {
                        astraySince[i] = now;
                    }
                    test.assertTrue(now - Math.max(astraySince[i], began[0]) <= 30L && flatDistance(s.position(), field.at(0.0, 0.0)) < 12.0,
                            String.format("%s strayed %.1f from its place at %d: %s", s.legionClass(), off, now, told(watches)));
                } else {
                    astraySince[i] = now;
                }
            }
            int braced = (int) of(line, LegionClass.IRONGATE_HALBERDIER).stream().filter(RetainerEntity::isBraceActive).count();
            together[0] = Math.max(together[0], braced);
            if (haltedAt[0] < 0L && List.of(watches).stream().anyMatch(w -> w.stage() == CavalryCharge.Stage.HALTED)) {
                haltedAt[0] = now;
                test.assertTrue(braced >= 2, braced + " halberds against the charge: " + told(watches));
                assertRanked(test, line, LegionConduct.of(line.getFirst()).lineFacing(a.level, now));
            }
            assertNobodyHurtTheirOwn(test);
            if (haltedAt[0] < 0L || now - haltedAt[0] < 200L) {
                return false;
            }
            test.assertValueEqual(together[0], 3, "halberds that stood together");
            field.close();
            return true;
        }, () -> "halted at " + haltedAt[0] + ", braced " + together[0] + ", strayed " + Arrays.toString(most) + ", " + told(watches));
    }


    /** Shields before halberds before crossbows, as the line looks. */
    private static void assertRanked(GameTestHelper test, List<RetainerEntity> line, Vec3 facing) {
        double shields = depth(line, LegionClass.OBSIDIAN_VANGUARD, facing);
        double halberds = depth(line, LegionClass.IRONGATE_HALBERDIER, facing);
        double bolts = depth(line, LegionClass.SILENT_VOLLEY, facing);
        test.assertTrue(shields > halberds + 0.5 && halberds > bolts + 0.5,
                String.format("the ranks are mixed up: shields %.1f, halberds %.1f, crossbows %.1f", shields - bolts, halberds - bolts, 0.0));
    }

    private static double depth(List<RetainerEntity> line, LegionClass c, Vec3 facing) {
        return of(line, c).stream().mapToDouble(s -> s.getX() * facing.x + s.getZ() * facing.z).average().orElse(Double.NaN);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "spine_counter", timeoutTicks = 900)
    public static void halberdHaltsTheLancerAndTheCleaverStrikesAndReturns(GameTestHelper test) {
        Arena a = WhiteKnightsAndBlackLegionGameTests.stage(test, 900L);
        Field field = Field.open(a);
        List<RetainerEntity> line = field.line(3, 3, 0, 2);
        line.forEach(s -> harden(s, 200.0));
        List<RetainerEntity> cleavers = of(line, LegionClass.OBSIDIAN_CLEAVER);
        RetainerEntity knight = field.knight(24.0, 0.0, false);
        harden(knight, 400.0);
        WarhorseEntity horse = knight.steed();
        horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        horse.setHealth(400.0f);
        Watch w = new Watch(a, knight);
        long[] haltedAt = {-1L};
        RetainerEntity[] striker = new RetainerEntity[1];
        long[] backSince = {-1L};
        double leash = FormationDoctrine.DEFAULT.profile().reserveLeashRadius();
        a.doneWhen(() -> {
            w.look();
            if (haltedAt[0] < 0L) {
                test.assertFalse(w.was(CavalryCharge.Stage.IMPACT), "the charge went home: " + told(w));
                if (w.stage() != CavalryCharge.Stage.HALTED) {
                    return false;
                }
                haltedAt[0] = w.now;
                test.assertTrue(knight.isLanceSpent() && lanceBlows(knight).isEmpty(), "the lance is whole, or struck first: " + told(w));
                return false;
            }
            for (RetainerEntity cleaver : cleavers) {
                double off = astray(a, cleaver);
                test.assertTrue(!stands(a, cleaver) || off >= 0.0 && off <= leash + 1.0,
                        String.format("a cleaver %.1f away from its place: %s", off, told(w)));
            }
            if (striker[0] == null) {
                for (Blow b : BLOWS) {
                    if (b.at() >= haltedAt[0] && b.beat() == WeaponBeat.CLEAVE && (b.victim() == knight || b.victim() == horse)) {
                        test.assertTrue(b.at() - haltedAt[0] <= CavalryCharge.HALTED_TICKS, "came too late: " + told(w));
                        striker[0] = (RetainerEntity) b.attacker();
                    }
                }
                return false;
            }
            // Back in its place, and it stays there while the horse is somewhere else
            boolean gone = flatDistance(horse.position(), field.at(0.0, 0.0)) > leash + 6.0;
            double off = astray(a, striker[0]);
            if (!gone || off < 0.0 || off > 1.2) {
                backSince[0] = -1L;
            } else if (backSince[0] < 0L) {
                backSince[0] = w.now;
            }
            if (backSince[0] < 0L || w.now - backSince[0] < 20L) {
                return false;
            }
            field.close();
            return true;
        }, () -> "halted at " + haltedAt[0] + ", struck by " + striker[0] + ", back since " + backSince[0] + ", cleavers "
                + cleavers.stream().map(c -> String.format("%.1f", astray(a, c))).toList() + ", " + told(w));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "spine_doctrine", timeoutTicks = 400)
    public static void everySquadIsDrilledAgainstCavalryAndNeverAgainstChampions(GameTestHelper test) {
        Arena a = WhiteKnightsAndBlackLegionGameTests.stage(test, 400L);
        Field field = Field.open(a);
        test.assertTrue(FormationDoctrine.DEFAULT == FormationDoctrine.ANTI_CAVALRY && FormationDoctrine.ANTI_CHAMPION.isReserved()
                && !FormationDoctrine.ANTI_CAVALRY.isReserved(), "the wrong drill");
        List<RetainerEntity> black = field.line(3, 2, 2, 1);
        List<RetainerEntity> white = new ArrayList<>(List.of(field.soldier(LegionClass.VIGIL_SHIELD, 30.0, -1.0, false),
                field.soldier(LegionClass.VIGIL_SHIELD, 30.0, 1.0, false), field.soldier(LegionClass.BELL_ARCHER, 33.0, 0.0, false)));
        BattleMuster.enroll(a.level, white);
        // As much of a champion as anyone can be: alone, on foot, and hard to bring down
        RetainerEntity champion = field.soldier(LegionClass.VIGIL_SHIELD, 12.0, 0.0, false);
        champion.setNoAi(true);
        harden(champion, 1000.0);
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            for (List<RetainerEntity> side : List.of(black, white)) {
                for (RetainerEntity s : side) {
                    if (s.isAlive()) {
                        test.assertValueEqual(LegionConduct.of(s).doctrine(a.level, now), FormationDoctrine.ANTI_CAVALRY, "drill of " + s.legionClass());
                    }
                }
            }
            if (test.getTick() < 200L) {
                return false;
            }
            test.assertTrue(black.stream().filter(RetainerEntity::isAlive).anyMatch(s -> astray(a, s) >= 0.0), "nobody stands in line");
            field.close();
            return true;
        }, () -> told());
    }
}
