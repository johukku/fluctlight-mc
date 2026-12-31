package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.legion.TreatyLedger;
import com.fluctlight.mc.core.legion.VisorPolicy;
import com.fluctlight.mc.core.legion.VolleyDrill;
import com.fluctlight.mc.core.legion.WeaponBeat;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.entity.legion.RealmBolt;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * White lamps against black iron. What is checked is what everyone can see: the stage of a charge, visors, beats,
 * weapons in hands, and who hurt whom. Soldiers that only have to stand somewhere have no mind of their own.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WhiteKnightsAndBlackLegionGameTests {
    private static final double SIDE = 21.0;

    private WhiteKnightsAndBlackLegionGameTests() {
    }

    // ---- Who hurt whom --------------------------------------------------------------------------------

    /** @param beat what the attacker was doing at that moment; NONE for everyone who is no soldier */
    record Blow(long at, LivingEntity victim, Entity attacker, Entity direct, WeaponBeat beat, float raw, float taken) {
        boolean by(Entity who) {
            return attacker == who;
        }

        @Override
        public String toString() {
            return at + ": " + name(attacker) + (direct == attacker ? "" : " with " + name(direct)) + " hurt " + name(victim)
                    + String.format(" by %.1f (%.1f) in %s", raw, taken, beat);
        }
    }

    /** Every wound since the test began. Tests run one after another. */
    static final List<Blow> BLOWS = new ArrayList<>();
    private static boolean listening;

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide() || event.getNewDamage() <= 0.0f) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        BLOWS.add(new Blow(event.getEntity().level().getGameTime(), event.getEntity(), attacker, event.getSource().getDirectEntity(),
                attacker instanceof RetainerEntity soldier ? soldier.weaponBeat() : WeaponBeat.NONE, event.getOriginalDamage(), event.getNewDamage()));
    }

    private static List<Blow> blowsOn(LivingEntity victim) {
        return BLOWS.stream().filter(b -> b.victim == victim).toList();
    }

    /** All that the lance of this knight did: every wound that was none of its sword. */
    static List<Blow> lanceBlows(RetainerEntity knight) {
        return BLOWS.stream().filter(b -> b.by(knight) && b.beat != WeaponBeat.LONGSWORD_SLASH).toList();
    }

    private static NationId nationOf(Entity e) {
        return e instanceof LivingEntity living ? RealmTreaties.nationOf(living) : NationId.NONE;
    }

    static void assertNobodyHurtTheirOwn(GameTestHelper test) {
        for (Blow b : BLOWS) {
            NationId side = nationOf(b.attacker);
            test.assertFalse(side != NationId.NONE && side == nationOf(b.victim), "hurt their own: " + b);
        }
    }

    // ---- The cast -------------------------------------------------------------------------------------

    static Arena stage(GameTestHelper test, long timeout) {
        RealmTreaties.ledger().reset();
        if (!listening) {
            NeoForge.EVENT_BUS.addListener(WhiteKnightsAndBlackLegionGameTests::onDamage);
            listening = true;
        }
        BLOWS.clear();
        Arena a = new Arena(test);
        a.timeout = timeout;
        return a;
    }

    private static RetainerEntity soldier(Arena a, LegionClass c, double x, double z) {
        RetainerEntity soldier = a.mob(ModEntities.typeOf(c), x, z);
        soldier.outfit();
        return soldier;
    }

    /** One that lives, turns and fights, but does not leave its place unless it is thrown. */
    private static RetainerEntity posted(Arena a, LegionClass c, double x, double z) {
        RetainerEntity soldier = soldier(a, c, x, z);
        soldier.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        return soldier;
    }

    /** Someone who only stands there and can take a lot. */
    private static RetainerEntity sturdy(Arena a, LegionClass c, double x, double z) {
        RetainerEntity soldier = a.dummy(ModEntities.typeOf(c), x, z);
        soldier.outfit();
        return soldier;
    }

    private static RetainerEntity knight(Arena a, double x, double z) {
        RetainerEntity knight = soldier(a, LegionClass.LAMPBEARER_LANCER, x, z);
        WarhorseEntity horse = knight.summonSteed(a.level);
        a.test.assertTrue(horse != null && knight.getVehicle() == horse, "the knight has no horse");
        Arena.heart(horse).initTemperament(0.7f, 0.4f, 0.2f, 0.5f);
        return knight;
    }

    /** The longest way through the arena runs from corner to corner, and past the onlooker; 22 blocks from one end to the other. */
    private static Vec3 onLane(double way) {
        double d = way * Mth.SQRT_OF_TWO / 2.0;
        return new Vec3(2.5 + d, Arena.GROUND, 18.5 - d);
    }

    private static void face(Arena a, Mob mob, double x, double z) {
        Vec3 p = a.at(x, Arena.GROUND, z);
        float yaw = (float) (Mth.atan2(p.z - mob.getZ(), p.x - mob.getX()) * Mth.RAD_TO_DEG) - 90.0f;
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    private static void put(Arena a, Mob mob, double x, double z) {
        mob.getNavigation().stop();
        mob.setDeltaMovement(Vec3.ZERO);
        Vec3 p = a.at(x, Arena.GROUND, z);
        mob.moveTo(p.x, p.y, p.z, mob.getYRot(), 0.0f);
    }

    /** Horse and rider at one end of the lane, looking down on it. */
    private static void lineUp(Arena a, RetainerEntity knight, double way) {
        Vec3 from = onLane(way);
        Vec3 to = onLane(way + 10.0);
        put(a, knight.steed(), from.x, from.z);
        face(a, knight.steed(), to.x, to.z);
        face(a, knight, to.x, to.z);
    }

    /** For good: what the test is about does not fade while it runs. */
    static void bond(Mob self, LivingEntity other, float lambda) {
        UUID id = other.getUUID();
        Arena.heart(self).forceSetLastingLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), lambda);
    }

    static double flatDistance(Vec3 a, Vec3 b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static boolean isNearWall(Arena a, Entity e, double margin) {
        Vec3 p = a.test.relativeVec(e.position());
        return Math.min(Math.min(p.x, p.z), Math.min(SIDE - p.x, SIDE - p.z)) < margin;
    }

    static String name(Entity e) {
        return e == null ? "nobody" : e.getType().toShortString() + "#" + e.getId();
    }

    // ---- What a soldier does --------------------------------------------------------------------------

    /** Follows one soldier and writes down everything that changes. Entities move before the tests look, so its clock is theirs. */
    static final class Watch {
        final Arena a;
        final RetainerEntity who;
        final List<CavalryCharge.Stage> stages = new ArrayList<>();
        final List<Long> stagesAt = new ArrayList<>();
        final List<WeaponBeat> beats = new ArrayList<>();
        /** When the beats began, as everyone is told. */
        final List<Long> beatsAt = new ArrayList<>();
        final List<String> story = new ArrayList<>();
        long now = Long.MIN_VALUE;
        /** Since when the visor and the halberd are as they are. */
        long visorAt;
        long braceAt;
        private boolean visor;
        private boolean brace;
        private boolean spent;
        /** How far it, or the horse under it, came in this tick and in the one before. */
        double pace;
        double paceBefore;
        private Vec3 at;

        Watch(Arena a, RetainerEntity who) {
            this.a = a;
            this.who = who;
            visor = who.isVisorDown();
            brace = who.isBraceActive();
            spent = who.isLanceSpent();
            visorAt = braceAt = a.level.getGameTime();
            at = who.getRootVehicle().position();
            stages.add(who.chargeStage());
            stagesAt.add(visorAt);
        }

        /** Once in every tick; more often does no harm. */
        void look() {
            long time = a.level.getGameTime();
            if (time == now) {
                return;
            }
            now = time;
            Vec3 p = who.getRootVehicle().position();
            paceBefore = pace;
            pace = flatDistance(p, at);
            at = p;
            if (who.chargeStage() != stage()) {
                stages.add(who.chargeStage());
                stagesAt.add(now);
                note(String.format("%s at %.2f", who.chargeStage(), pace));
            }
            if (who.isVisorDown() != visor) {
                visor = !visor;
                visorAt = now;
                note(visor ? "visor down" : "visor up");
            }
            if (who.isBraceActive() != brace) {
                brace = !brace;
                braceAt = now;
                note(brace ? "braced" : "brace over");
            }
            if (who.isLanceSpent() != spent) {
                spent = !spent;
                note(spent ? "lance spent" : "new lance");
            }
            // NONE counts only as the end of a blow that was broken off
            if (who.weaponBeat() != WeaponBeat.NONE || !beats.isEmpty() && beats.getLast() != WeaponBeat.NONE) {
                long began = now - who.beatAge(now);
                if (beats.isEmpty() || beats.getLast() != who.weaponBeat() || beatsAt.getLast() != began) {
                    beats.add(who.weaponBeat());
                    beatsAt.add(began);
                    note(who.weaponBeat() + " since " + began);
                }
            }
        }

        private void note(String what) {
            story.add(now + " " + what);
        }

        /** It was put somewhere else: that is no pace. */
        void wasMoved() {
            at = who.getRootVehicle().position();
        }

        CavalryCharge.Stage stage() {
            return stages.getLast();
        }

        boolean was(CavalryCharge.Stage stage) {
            return stages.contains(stage);
        }

        /** When it last came to this stage; -1 if it never did. */
        long lastAt(CavalryCharge.Stage stage) {
            int i = stages.lastIndexOf(stage);
            return i < 0 ? -1L : stagesAt.get(i);
        }

        long stageAge() {
            return now - stagesAt.getLast();
        }

        /** When a beat of this kind last began; -1 if there was none. */
        long lastBeat(WeaponBeat beat) {
            int i = beats.lastIndexOf(beat);
            return i < 0 ? -1L : beatsAt.get(i);
        }

        @Override
        public String toString() {
            Vec3 p = a.test.relativeVec(who.position());
            return String.format("[%s at (%.1f %.1f %.1f) hp %.1f pace %.2f %s, visor %s%s%s, beat %s, holds %s%s; story %s]", name(who),
                    p.x, p.y, p.z, who.getHealth(), pace, who.chargeStage(), who.isVisorDown() ? "down" : "up",
                    who.isBraceActive() ? ", braced" : "", who.isLanceSpent() ? ", lance spent" : "", who.weaponBeat(),
                    who.getMainHandItem().getItem(), who.isAlive() ? "" : ", dead: " + who.getRemovalReason(),
                    story.subList(Math.max(0, story.size() - 24), story.size()));
        }
    }

    static String told(Watch... watches) {
        return List.of(watches) + ", wounds " + BLOWS.subList(Math.max(0, BLOWS.size() - 12), BLOWS.size());
    }

    // ---- The charge -----------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "legion_charge", timeoutTicks = 900)
    public static void whiteKnightDropsVisorChargesAndRidesThroughWithAWholeLance(GameTestHelper test) {
        Arena a = stage(test, 900L);
        Vec3 start = onLane(0.5);
        RetainerEntity knight = knight(a, start.x, start.z);
        WarhorseEntity horse = knight.steed();
        Watch w = new Watch(a, knight);
        RetainerEntity[] foe = new RetainerEntity[1];
        long[] struck = {-1L};
        a.doneWhen(() -> {
            w.look();
            test.assertTrue(knight.isAlive() && knight.getVehicle() == horse, "the knight is no longer in the saddle: " + told(w));
            if (foe[0] == null) {
                test.assertFalse(knight.isVisorDown(), "hides its face with nobody to fight: " + told(w));
                test.assertTrue(knight.getMainHandItem().is(ModItems.LAMPBEARER_LANCE.get()) && !knight.isLanceSpent(), "has no lance: " + told(w));
                if (test.getTick() >= 20L) {
                    lineUp(a, knight, 0.5);
                    w.wasMoved();
                    Vec3 there = onLane(14.0);
                    foe[0] = sturdy(a, LegionClass.OBSIDIAN_CLEAVER, there.x, there.z);
                }
                return false;
            }
            if (struck[0] < 0L) {
                test.assertTrue(lanceBlows(knight).isEmpty() || w.was(CavalryCharge.Stage.IMPACT), "a lance blow out of nothing: " + told(w));
                if (!w.was(CavalryCharge.Stage.IMPACT)) {
                    return false;
                }
                struck[0] = w.now;
                long visor = w.lastAt(CavalryCharge.Stage.VISOR);
                long trot = w.lastAt(CavalryCharge.Stage.TROT);
                long gallop = w.lastAt(CavalryCharge.Stage.GALLOP);
                test.assertTrue(visor >= 0L && visor < trot && trot < gallop && gallop < struck[0], "the stages are out of order: " + told(w));
                test.assertTrue(knight.isVisorDown() && trot - w.visorAt >= CavalryCharge.VISOR_TICKS - 2L,
                        "rode off without the warning, " + (trot - w.visorAt) + " ticks after the visor: " + told(w));
                test.assertTrue(Math.max(w.pace, w.paceBefore) >= CavalryCharge.PIERCING_SPEED - 0.02, "too slow to pierce: " + told(w));
                return false;
            }
            // Through him and on: the lance stays whole, the horse does not stop, and nobody reaches for a sword
            long since = w.now - struck[0];
            test.assertFalse(knight.isLanceSpent(), "the lance broke on someone without a halberd: " + told(w));
            test.assertTrue(knight.getMainHandItem().is(ModItems.LAMPBEARER_LANCE.get()) && w.lastBeat(WeaponBeat.SWORD_DRAW) < 0L,
                    "drew the sword with a whole lance: " + told(w));
            test.assertFalse(w.stage() == CavalryCharge.Stage.HALTED, "was halted by someone without a halberd: " + told(w));
            if (since <= CavalryCharge.IMPACT_TICKS) {
                test.assertTrue(w.pace > 0.3 || isNearWall(a, horse, 3.0), "the horse stopped in the crowd: " + told(w));
            }
            List<Blow> pierced = lanceBlows(knight);
            test.assertTrue(pierced.size() <= 1, "struck the same one twice in one pass: " + told(w));
            return w.was(CavalryCharge.Stage.BREAKTHROUGH) && w.lastAt(CavalryCharge.Stage.REFORM) > struck[0]
                    && pierced.size() == 1 && pierced.getFirst().victim == foe[0] && pierced.getFirst().beat == WeaponBeat.LANCE_THRUST
                    && pierced.getFirst().raw >= CavalryCharge.lanceDamage(CavalryCharge.PIERCING_SPEED) - 0.01f
                    && Math.abs(pierced.getFirst().at - struck[0]) <= 2L;
        }, () -> "struck at " + struck[0] + ", " + told(w));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_brace", timeoutTicks = 900)
    public static void blackHalberdierBracesAndStopsFrontalCavalryCharge(GameTestHelper test) {
        Arena a = stage(test, 900L);
        Vec3 start = onLane(1.0);
        Vec3 there = onLane(18.5);
        RetainerEntity knight = knight(a, start.x, start.z);
        lineUp(a, knight, 1.0);
        WarhorseEntity horse = knight.steed();
        RetainerEntity halberdier = posted(a, LegionClass.IRONGATE_HALBERDIER, there.x, there.z);
        face(a, halberdier, start.x, start.z);
        Watch w = new Watch(a, knight);
        Watch h = new Watch(a, halberdier);
        long[] haltedAt = {-1L};
        Vec3[] haltedWhere = new Vec3[1];
        a.doneWhen(() -> {
            w.look();
            h.look();
            test.assertTrue(halberdier.isAlive(), "the halberdier fell: " + told(w, h));
            test.assertFalse(w.was(CavalryCharge.Stage.IMPACT), "the charge went home: " + told(w, h));
            test.assertTrue(lanceBlows(knight).isEmpty(), "impaled behind its own halberd: " + told(w, h));
            if (haltedAt[0] < 0L) {
                if (w.stage() != CavalryCharge.Stage.HALTED) {
                    return false;
                }
                haltedAt[0] = w.now;
                haltedWhere[0] = horse.position();
                long planted = h.lastBeat(WeaponBeat.HALBERD_BRACE);
                test.assertTrue(w.was(CavalryCharge.Stage.TROT), "halted before it rode: " + told(w, h));
                test.assertTrue(halberdier.isBraceActive() && h.braceAt < haltedAt[0], "halted by a halberd that did not stand: " + told(w, h));
                test.assertTrue(planted >= 0L && h.braceAt - planted >= CavalryCharge.BRACE_SET, "stood without planting it first: " + told(w, h));
                test.assertTrue(horse.distanceTo(halberdier) < 6.0f, "halted by something else: " + told(w, h));
                return false;
            }
            long since = w.now - haltedAt[0];
            test.assertTrue(flatDistance(horse.position(), haltedWhere[0]) < 1.5, "rode on through the halberd: " + told(w, h));
            test.assertTrue(since < 5L || w.pace < 0.1, "the horse does not stand: " + told(w, h));
            test.assertTrue(knight.isLanceSpent(), "the lance is whole after that: " + told(w, h));
            return since >= 25L;
        }, () -> "halted at " + haltedAt[0] + ", " + told(w, h));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_flank", timeoutTicks = 900)
    public static void flankingWhiteCavalryBreaksInfantryLine(GameTestHelper test) {
        Arena a = stage(test, 900L);
        RetainerEntity knight = knight(a, 3.0, 18.0);
        lineUp(a, knight, 0.5);
        Watch w = new Watch(a, knight);
        // A line that looks the wrong way: two set halberds, and behind them living men who cannot get away in time
        List<RetainerEntity> line = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Vec3 p = onLane(12.0 + 1.7 * i);
            boolean set = i < 2;
            RetainerEntity man = set ? sturdy(a, LegionClass.IRONGATE_HALBERDIER, p.x, p.z) : posted(a, LegionClass.OBSIDIAN_CLEAVER, p.x, p.z);
            face(a, man, p.x + 7.0, p.z + 7.0);
            man.setBraceActive(set);
            line.add(man);
        }
        double floor = a.at(0.0, Arena.GROUND, 0.0).y;
        Set<RetainerEntity> thrown = new HashSet<>();
        boolean[] set = {false};
        long[] struck = {-1L};
        a.doneWhen(() -> {
            w.look();
            test.assertFalse(w.stage() == CavalryCharge.Stage.HALTED, "halted by halberds that look elsewhere: " + told(w));
            if (struck[0] < 0L && w.was(CavalryCharge.Stage.IMPACT)) {
                struck[0] = w.now;
                test.assertTrue(set[0], "the halberds were not set: " + told(w));
            }
            if (struck[0] < 0L) {
                set[0] = line.get(0).isBraceActive() && line.get(1).isBraceActive(); // the horse may be upon them in the same tick as the lance
                return false;
            }
            for (RetainerEntity man : line) {
                // Off its feet, and in the air for all to see; who has no mind has no weight either, and only wants to fly
                LegionConduct theirs = LegionConduct.of(man);
                if (theirs != null && theirs.isDown(w.now) && (man.getDeltaMovement().y > 0.05 || man.getY() > floor + 0.05)) {
                    thrown.add(man);
                }
            }
            // The point for the first one; whoever gets the shaft after that gets it once
            List<Blow> pierced = lanceBlows(knight).stream().filter(b -> b.at <= struck[0] + 20L).toList();
            test.assertTrue(pierced.stream().map(Blow::victim).distinct().count() == pierced.size(), "struck twice in one pass: " + told(w));
            test.assertTrue(pierced.stream().filter(b -> b.beat == WeaponBeat.LANCE_THRUST).count() <= 1L, "two points: " + told(w));
            if (pierced.isEmpty() || w.now < struck[0] + 20L) {
                return false;
            }
            test.assertTrue(pierced.getFirst().beat == WeaponBeat.LANCE_THRUST && !knight.isLanceSpent(), "not with the point: " + told(w));
            LivingEntity victim = pierced.getFirst().victim;
            // One by the lance, and at least two more on the ground, one of them out of a mind that wanted to stand
            return line.contains(victim) && thrown.stream().filter(man -> man != victim).count() >= 2L
                    && thrown.stream().anyMatch(man -> man != victim && !man.isNoAi());
        }, () -> "struck at " + struck[0] + ", thrown " + thrown.stream().map(e -> name(e)).toList() + ", " + told(w));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_dear", timeoutTicks = 900)
    public static void knightSparesTheOneItHoldsDear(GameTestHelper test) {
        Arena a = stage(test, 900L);
        Vec3 there = onLane(18.0);
        RetainerEntity knight = knight(a, 3.0, 18.0);
        lineUp(a, knight, 0.5);
        RetainerEntity dear = sturdy(a, LegionClass.OBSIDIAN_CLEAVER, there.x, there.z);
        bond(knight, dear, 0.80f);
        Watch w = new Watch(a, knight);
        long[] hatedAt = {-1L};
        long[] lovedAt = {-1L};
        a.doneWhen(() -> {
            w.look();
            test.assertTrue(blowsOn(dear).isEmpty(), "hurt the one it holds dear: " + told(w));
            test.assertFalse(w.was(CavalryCharge.Stage.IMPACT), "charged home: " + told(w));
            float regard = Arena.lambda(knight, dear);
            if (hatedAt[0] < 0L) {
                test.assertTrue(regard >= VisorPolicy.TRUST, "love faded to " + regard + ": " + told(w));
                test.assertFalse(knight.isVisorDown() || w.was(CavalryCharge.Stage.VISOR) || w.was(CavalryCharge.Stage.TROT),
                        "rides against the one it holds dear: " + told(w));
                if (test.getTick() >= 120L) {
                    // Nothing but its heart held it back
                    hatedAt[0] = w.now;
                    lineUp(a, knight, 0.5);
                    w.wasMoved();
                    bond(knight, dear, -0.60f);
                }
                return false;
            }
            if (lovedAt[0] < 0L) {
                if (w.was(CavalryCharge.Stage.TROT)) {
                    lovedAt[0] = w.now;
                    bond(knight, dear, 0.80f);
                }
                return false;
            }
            long since = w.now - lovedAt[0];
            test.assertTrue(regard >= VisorPolicy.TRUST, "love faded to " + regard + ": " + told(w));
            test.assertFalse(since > 30L && (w.stage() == CavalryCharge.Stage.TROT || w.stage() == CavalryCharge.Stage.GALLOP),
                    "did not break off: " + told(w));
            test.assertFalse(since > 100L && knight.isVisorDown(), "still hides its face: " + told(w));
            test.assertFalse(knight.isLanceSpent(), "broke its lance on nobody: " + told(w));
            return since >= 120L;
        }, () -> "hated at " + hatedAt[0] + ", loved again at " + lovedAt[0] + ", " + told(w));
    }

    // ---- The black drill ------------------------------------------------------------------------------

    private static boolean isOneSquad(List<Watch> soldiers) {
        Allegiance first = Arena.heart(soldiers.getFirst().who).allegiance;
        return soldiers.stream().allMatch(w -> Arena.heart(w.who).allegiance.belongs() && Arena.heart(w.who).allegiance.sharesGroupWith(first));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_volley", timeoutTicks = 1200)
    public static void obsidianShieldWallAndVolleyCrossbowAvoidFriendlyFire(GameTestHelper test) {
        Arena a = stage(test, 1200L);
        List<Watch> wall = new ArrayList<>();
        List<Watch> ranks = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            wall.add(new Watch(a, soldier(a, LegionClass.OBSIDIAN_VANGUARD, 6.5, 9.95 + 1.1 * i)));
        }
        for (int i = 0; i < 3; i++) {
            ranks.add(new Watch(a, soldier(a, LegionClass.SILENT_VOLLEY, 5.1, 7.8 + 2.7 * i)));
        }
        List<Watch> all = new ArrayList<>(wall);
        all.addAll(ranks);
        RetainerEntity[] enemy = new RetainerEntity[1];
        Set<Integer> bolts = new HashSet<>();
        Map<Entity, Long> shots = new HashMap<>();
        a.doneWhen(() -> {
            all.forEach(Watch::look);
            long now = a.level.getGameTime();
            if (enemy[0] == null) {
                test.assertTrue(BLOWS.isEmpty(), "hurt with nobody to fight: " + told(wall, ranks));
                // Comes once they are one squad: until then everyone keeps a time of its own
                if (isOneSquad(all)) {
                    for (int i = 0; i < 2; i++) {
                        put(a, wall.get(i).who, 6.5, 9.95 + 1.1 * i);
                    }
                    for (int i = 0; i < 3; i++) {
                        put(a, ranks.get(i).who, 5.1, 7.8 + 2.7 * i);
                    }
                    enemy[0] = sturdy(a, LegionClass.BELL_ARCHER, 17.0, 10.5);
                    for (Watch w : all) {
                        face(a, w.who, 17.0, 10.5);
                        w.wasMoved();
                        w.who.setTarget(enemy[0]);
                    }
                }
                return false;
            }
            long tap = wall.stream().mapToLong(w -> w.lastBeat(WeaponBeat.SHIELD_TAP)).max().orElse(-1L);
            for (RealmBolt bolt : a.level.getEntitiesOfClass(RealmBolt.class, test.getBounds().inflate(4.0))) {
                if (!bolts.add(bolt.getId())) {
                    continue;
                }
                Entity shooter = bolt.getOwner();
                test.assertTrue(ranks.stream().anyMatch(w -> w.who == shooter), "a bolt of " + name(shooter) + ": " + told(wall, ranks));
                // Never past closed shields, and never without the two knocks: the wall is near, and they wait for it
                test.assertTrue(tap >= 0L && VolleyDrill.isOpen(now - tap), "shot at " + now + " without an open wall, last knock at " + tap
                        + ": " + told(wall, ranks));
                shots.forEach((other, at) -> test.assertTrue(other == shooter || now - at >= VolleyDrill.RANK_GAP - 2L,
                        "two ranks shot at once: " + told(wall, ranks)));
                shots.put(shooter, now);
            }
            for (Blow b : BLOWS) {
                test.assertTrue(b.victim == enemy[0], "a friend was hurt: " + told(wall, ranks));
            }
            return bolts.size() >= 3 && shots.size() >= 2 && !blowsOn(enemy[0]).isEmpty();
        }, () -> (enemy[0] == null ? "never became one squad, " : "") + bolts.size() + " bolts by "
                + shots.size() + " shooters, " + told(wall, ranks));
    }

    private static String told(List<Watch> some, List<Watch> others) {
        List<Watch> all = new ArrayList<>(some);
        all.addAll(others);
        return told(all.toArray(Watch[]::new));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_cleave", timeoutTicks = 600)
    public static void obsidianCleaverWindupAndRecoverySyncsWithWeaponBeat(GameTestHelper test) {
        Arena a = stage(test, 600L);
        RetainerEntity cleaver = posted(a, LegionClass.OBSIDIAN_CLEAVER, 10.5, 10.5);
        RetainerEntity left = sturdy(a, LegionClass.BELL_ARCHER, 12.6, 9.8);
        RetainerEntity right = sturdy(a, LegionClass.BELL_ARCHER, 12.6, 11.2);
        // Within reach as well, but further away: nobody turns around for it
        RetainerEntity behind = sturdy(a, LegionClass.BELL_ARCHER, 7.4, 10.5);
        face(a, cleaver, 12.5, 10.5);
        Watch w = new Watch(a, cleaver);
        a.doneWhen(() -> {
            w.look();
            test.assertTrue(blowsOn(behind).isEmpty(), "hit someone behind its back: " + told(w));
            for (int i = 0; i < w.beats.size(); i++) {
                WeaponBeat beat = w.beats.get(i);
                test.assertValueEqual(beat, WeaponBeat.CLEAVE, "beat of a cleaver");
                test.assertTrue(i == 0 || w.beatsAt.get(i) - w.beatsAt.get(i - 1) >= beat.duration(),
                        "struck again before it had recovered: " + told(w));
            }
            for (Blow b : BLOWS) {
                test.assertTrue(b.by(cleaver), "who was that? " + told(w));
                test.assertTrue(w.beatsAt.stream().anyMatch(began -> Math.abs(b.at - began - WeaponBeat.CLEAVE.firstHit()) <= 1L),
                        "hurt when the blade was elsewhere: " + told(w));
            }
            // Two whole blows, to see that it does not hurry
            int done = 0;
            for (long began : w.beatsAt) {
                if (w.now - began < WeaponBeat.CLEAVE.duration()) {
                    continue;
                }
                done++;
                for (RetainerEntity victim : List.of(left, right)) {
                    long hits = blowsOn(victim).stream().filter(b -> b.at >= began && b.at < began + WeaponBeat.CLEAVE.duration()).count();
                    test.assertValueEqual(hits, 1L, "blows on " + name(victim) + " in the swing of " + began + " " + told(w));
                }
            }
            return done >= 2;
        }, () -> told(w));
    }

    // ---- Faces ----------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "legion_visor", timeoutTicks = 700)
    public static void blackSoldierLiftsVisorForTrustedFriendOnly(GameTestHelper test) {
        Arena a = stage(test, 700L);
        RetainerEntity soldier = posted(a, LegionClass.IRONGATE_HALBERDIER, 13.5, 13.5);
        Mob friend = a.dummy(EntityType.VILLAGER, 16.0, 13.5);
        face(a, soldier, 16.0, 13.5);
        face(a, friend, 13.5, 13.5);
        bond(soldier, friend, 0.20f);
        Watch w = new Watch(a, soldier);
        long[] trustedAt = {-1L};
        long[] liftedAt = {-1L};
        long[] hidAt = {-1L};
        RetainerEntity[] officer = new RetainerEntity[1];
        a.doneWhen(() -> {
            w.look();
            face(a, soldier, 16.0, 13.5); // idle eyes wander; whom it looks at is not the question here
            if (trustedAt[0] < 0L) {
                test.assertTrue(soldier.isVisorDown(), "shows its face to someone it hardly knows: " + told(w));
                if (test.getTick() >= 100L) {
                    trustedAt[0] = w.now;
                    bond(soldier, friend, 0.70f);
                }
                return false;
            }
            float trust = Arena.lambda(soldier, friend);
            test.assertTrue(trust >= VisorPolicy.TRUST, "trust faded to " + trust + ": " + told(w));
            if (liftedAt[0] < 0L) {
                if (!soldier.isVisorDown()) {
                    liftedAt[0] = w.now;
                }
                return false;
            }
            if (officer[0] == null) {
                test.assertFalse(soldier.isVisorDown(), "hides again although nothing has changed: " + told(w));
                if (w.now >= liftedAt[0] + 40L) {
                    officer[0] = sturdy(a, LegionClass.OBSIDIAN_VANGUARD, 13.5, 17.5);
                }
                return false;
            }
            if (hidAt[0] < 0L) {
                hidAt[0] = soldier.isVisorDown() ? w.now : -1L;
                return false;
            }
            test.assertTrue(soldier.isVisorDown(), "shows its face before an officer: " + told(w));
            return w.now >= hidAt[0] + 40L;
        }, () -> "trusted at " + trustedAt[0] + ", lifted at " + liftedAt[0] + ", officer " + name(officer[0]) + ", trust "
                + Arena.lambda(soldier, friend) + ", " + told(w));
    }

    // ---- Horses ---------------------------------------------------------------------------------------

    private static String tell(Arena a, WarhorseEntity horse) {
        Vec3 p = a.test.relativeVec(horse.position());
        return String.format("%s at (%.1f %.1f) hp %.1f %s%s%s", name(horse), p.x, p.z, horse.getHealth(), horse.gait(),
                horse.isGuarding() ? ", guarding" : "", horse.isAlive() ? "" : ", dead");
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_riderless", timeoutTicks = 700)
    public static void riderlessWarhorseGuardsFallenKnight(GameTestHelper test) {
        Arena a = stage(test, 700L);
        RetainerEntity knight = knight(a, 10.5, 10.5);
        WarhorseEntity horse = knight.steed(); // they know each other well enough from the start
        RetainerEntity killer = sturdy(a, LegionClass.OBSIDIAN_CLEAVER, 19.0, 10.5);
        Vec3[] grave = new Vec3[1];
        long[] fellAt = {-1L};
        long[] guardsSince = {-1L};
        RetainerEntity[] intruder = new RetainerEntity[1];
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            test.assertTrue(horse.isAlive(), "the horse is dead: " + tell(a, horse) + ", " + told());
            if (fellAt[0] < 0L) {
                test.assertFalse(horse.isGuarding(), "guards a rider that sits in the saddle");
                if (test.getTick() >= 5L) {
                    fellAt[0] = now;
                    grave[0] = knight.position();
                    Arena.strike(knight, killer, 1000.0f);
                    test.assertFalse(knight.isAlive(), "survived that");
                }
                return false;
            }
            if (guardsSince[0] < 0L) {
                if (horse.isGuarding()) {
                    guardsSince[0] = now;
                }
                return false;
            }
            test.assertTrue(flatDistance(horse.position(), grave[0]) <= 5.0, "left its rider: " + tell(a, horse));
            test.assertTrue(horse.isGuarding(), "gave up its watch: " + tell(a, horse));
            if (now < guardsSince[0] + 60L) {
                return false;
            }
            if (intruder[0] == null) {
                if (horse.gait() != WarhorseEntity.Gait.REAR) {
                    Vec3 p = test.relativeVec(horse.position());
                    intruder[0] = sturdy(a, LegionClass.OBSIDIAN_CLEAVER, p.x < 10.5 ? p.x + 2.0 : p.x - 2.0, p.z);
                }
                return false;
            }
            return horse.gait() == WarhorseEntity.Gait.REAR || BLOWS.stream().anyMatch(b -> b.by(horse) && b.victim == intruder[0]);
        }, () -> "fell at " + fellAt[0] + ", guards since " + guardsSince[0] + ", intruder " + name(intruder[0]) + ", " + tell(a, horse)
                + ", " + told());
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_egg", timeoutTicks = 200)
    public static void eggSpawnedLancerIsMountedAndArmed(GameTestHelper test) {
        Arena a = stage(test, 200L);
        RetainerEntity knight = ModEntities.LAMPBEARER_LANCER.get().spawn(a.level, test.absolutePos(new BlockPos(10, Arena.GROUND, 10)),
                MobSpawnType.SPAWN_EGG);
        test.assertTrue(knight != null, "nothing came out of the egg");
        a.eachTick(() -> {
            // Counted anew every tick: a second horse would come out of the first tick of its rider
            List<WarhorseEntity> horses = a.level.getEntitiesOfClass(WarhorseEntity.class, test.getBounds().inflate(4.0));
            test.assertValueEqual(horses.size(), 1, "horses");
            test.assertTrue(knight.isAlive() && knight.getVehicle() == horses.getFirst() && knight.steed() == horses.getFirst(),
                    "is not in the saddle");
            test.assertValueEqual(horses.getFirst().getPassengers().size(), 1, "riders of one horse");
            test.assertTrue(knight.getMainHandItem().is(ModItems.LAMPBEARER_LANCE.get()), "holds " + knight.getMainHandItem());
            test.assertValueEqual(knight.nation(), NationId.CANDELIS, "nation");
            test.assertFalse(knight.isLanceSpent() || knight.isVisorDown(),
                    "lance spent " + knight.isLanceSpent() + ", visor down " + knight.isVisorDown());
        });
        test.runAtTickTime(60L, a::done);
    }

    // ---- What a world remembers -----------------------------------------------------------------------

    private static CompoundTag saved(Entity e) {
        CompoundTag tag = new CompoundTag();
        e.saveWithoutId(tag);
        return tag;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "legion_saved", timeoutTicks = 400)
    public static void savedKnightKeepsItsState(GameTestHelper test) {
        Arena a = stage(test, 400L);
        RetainerEntity spent = soldier(a, LegionClass.LAMPBEARER_LANCER, 4.5, 4.5);
        spent.setNation(NationId.TIDEMARE);
        spent.setLanceSpent(true);
        RetainerEntity whole = soldier(a, LegionClass.LAMPBEARER_LANCER, 4.5, 16.5);
        RetainerEntity[] back = new RetainerEntity[2];
        RetainerEntity knight = knight(a, 12.5, 10.5);
        WarhorseEntity horse = knight.steed();
        horse.setNation(NationId.SWAIN);
        WarhorseEntity[] again = new WarhorseEntity[1];
        long[] loadedAt = {-1L, -1L};
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            if (loadedAt[0] < 0L) {
                if (test.getTick() < 5L) {
                    return false;
                }
                loadedAt[0] = now;
                CompoundTag[] tags = {saved(spent), saved(whole)};
                spent.discard();
                whole.discard();
                for (int i = 0; i < 2; i++) {
                    back[i] = ModEntities.LAMPBEARER_LANCER.get().create(a.level);
                    back[i].load(tags[i]);
                    a.level.addFreshEntity(back[i]);
                }
                RetainerEntity killer = sturdy(a, LegionClass.OBSIDIAN_CLEAVER, 19.5, 10.5);
                Arena.strike(knight, killer, 1000.0f);
                killer.discard(); // nobody else shall find an enemy here
                return false;
            }
            test.assertValueEqual(back[0].nation(), NationId.TIDEMARE, "nation after loading");
            test.assertValueEqual(back[1].nation(), NationId.CANDELIS, "nation of the other one after loading");
            // For a while: whoever thinks for it must know it, too
            test.assertTrue(back[0].isLanceSpent() && back[0].getMainHandItem().is(ModItems.LAMPBEARER_LONGSWORD.get()),
                    "the broken lance has mended itself, it holds " + back[0].getMainHandItem() + " " + (now - loadedAt[0]) + " ticks later");
            test.assertTrue(!back[1].isLanceSpent() && back[1].getMainHandItem().is(ModItems.LAMPBEARER_LANCE.get()),
                    "the other one has lost its lance and holds " + back[1].getMainHandItem() + " " + (now - loadedAt[0]) + " ticks later");
            if (again[0] == null) {
                if (!horse.isGuarding()) {
                    return false;
                }
                loadedAt[1] = now;
                CompoundTag tag = saved(horse);
                horse.discard();
                again[0] = ModEntities.WHITE_WARHORSE.get().create(a.level);
                again[0].load(tag);
                a.level.addFreshEntity(again[0]);
            }
            test.assertTrue(again[0].isAlive() && again[0].isGuarding(), "forgot whom it guards: " + tell(a, again[0]));
            test.assertValueEqual(again[0].nation(), NationId.SWAIN, "nation of the horse after loading");
            return now >= loadedAt[1] + 40L;
        }, () -> "loaded at " + loadedAt[0] + " and " + loadedAt[1] + ", " + tell(a, horse) + ", knight " + name(knight)
                + (knight.isAlive() ? " alive" : " dead"));
    }

    // ---- Treaties -------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "legion_treaty", timeoutTicks = 300)
    public static void treatyChangeInFlightMakesBoltHarmless(GameTestHelper test) {
        Arena a = stage(test, 300L);
        RetainerEntity shooter = sturdy(a, LegionClass.SILENT_VOLLEY, 4.5, 10.5);
        RetainerEntity target = sturdy(a, LegionClass.BELL_ARCHER, 15.5, 10.5);
        face(a, shooter, 15.5, 10.5);
        TreatyLedger ledger = RealmTreaties.ledger();
        RealmBolt[] bolt = new RealmBolt[2];
        long[] shotAt = {-1L, -1L};
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            try {
                if (bolt[0] == null) {
                    bolt[0] = RealmBolt.shoot(shooter, target, 1.6f, 0.0f);
                    shotAt[0] = now;
                    return false;
                }
                if (bolt[1] == null) {
                    // In war it hits and hurts: the next one flies the same way
                    if (blowsOn(target).isEmpty() || now < shotAt[0] + 40L) {
                        return false;
                    }
                    test.assertTrue(blowsOn(target).getFirst().by(shooter), "hurt by someone else: " + told());
                    BLOWS.clear();
                    bolt[1] = RealmBolt.shoot(shooter, target, 1.6f, 0.0f);
                    shotAt[1] = now;
                    return false;
                }
                if (now == shotAt[1] + 1L) {
                    test.assertTrue(!bolt[1].isRemoved() && bolt[1].distanceTo(target) > 4.0f, "too late to prove anything: it flies "
                            + bolt[1].distanceTo(target) + " blocks away");
                    ledger.set(NationId.CANDELIS, NationId.ORDVARG, TreatyLedger.Stance.PEACE);
                }
                test.assertTrue(BLOWS.isEmpty(), "the war was over: " + told());
                if (now < shotAt[1] + 60L) {
                    return false;
                }
                // It did reach him, and let him be
                test.assertTrue(bolt[1].isSpent(), "never met anyone, now at " + test.relativeVec(bolt[1].position()));
                ledger.reset();
                return true;
            } catch (RuntimeException e) {
                ledger.reset();
                throw e;
            }
        }, () -> {
            ledger.reset();
            return "first shot at " + shotAt[0] + ", second at " + shotAt[1] + ", target with " + target.getHealth()
                    + " health, first bolt " + (bolt[0] == null ? "-" : test.relativeVec(bolt[0].position())) + ", " + told();
        });
    }

    // ---- Everything together --------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "legion_skirmish", timeoutTicks = 600)
    public static void mixedWhiteVsBlackSkirmishRunsCleanly(GameTestHelper test) {
        Arena a = stage(test, 600L);
        List<RetainerEntity> all = new ArrayList<>();
        all.add(knight(a, 2.5, 5.5));
        all.add(knight(a, 2.5, 15.5));
        all.add(soldier(a, LegionClass.VIGIL_SHIELD, 5.0, 9.0));
        all.add(soldier(a, LegionClass.VIGIL_SHIELD, 5.0, 12.0));
        all.add(soldier(a, LegionClass.BELL_ARCHER, 3.0, 9.0));
        all.add(soldier(a, LegionClass.BELL_ARCHER, 3.0, 12.0));
        all.add(soldier(a, LegionClass.OBSIDIAN_VANGUARD, 15.5, 10.5));
        all.add(soldier(a, LegionClass.IRONGATE_HALBERDIER, 15.5, 7.5));
        all.add(soldier(a, LegionClass.IRONGATE_HALBERDIER, 15.5, 13.5));
        all.add(soldier(a, LegionClass.OBSIDIAN_CLEAVER, 16.5, 5.0));
        all.add(soldier(a, LegionClass.SILENT_VOLLEY, 18.0, 9.5));
        all.add(soldier(a, LegionClass.SILENT_VOLLEY, 18.0, 11.5));
        List<Watch> watches = all.stream().map(s -> new Watch(a, s)).toList();
        List<Entity> cast = new ArrayList<>(all);
        List<WarhorseEntity> horses = List.of(all.get(0).steed(), all.get(1).steed());
        cast.addAll(horses);
        a.doneWhen(() -> {
            watches.forEach(Watch::look);
            for (Entity e : a.level.getAllEntities()) {
                test.assertTrue(!(e instanceof RetainerEntity || e instanceof WarhorseEntity) || cast.contains(e), name(e) + " came out of nowhere");
            }
            for (WarhorseEntity horse : horses) {
                test.assertTrue(horse.getPassengers().size() <= 1, "two riders on " + tell(a, horse) + ": " + told(watches.toArray(Watch[]::new)));
            }
            assertNobodyHurtTheirOwn(test);
            Map<UUID, NationId> sides = new HashMap<>();
            for (Watch w : watches) {
                RetainerEntity s = w.who;
                if (!s.isAlive()) {
                    continue;
                }
                test.assertTrue(Double.isFinite(s.getX() + s.getY() + s.getZ()) && test.getBounds().inflate(1.5).contains(s.position()),
                        "left the field: " + told(w));
                LivingEntity foe = s.getLastHurtByMob();
                test.assertFalse(foe != null && nationOf(foe) == s.nation(), "bears a grudge against its own: " + told(w));
                Allegiance g = Arena.heart(s).allegiance;
                if (g.belongs()) {
                    NationId side = sides.putIfAbsent(new UUID(g.groupMost, g.groupLeast), s.nation());
                    test.assertTrue(side == null || side == s.nation(), "one squad of two nations: " + told(w));
                }
                // Whoever begins the same blow again and again before it is over never gets to strike
                int last = w.beats.size() - 1;
                test.assertFalse(last > 0 && w.beats.get(last) == w.beats.get(last - 1) && w.beatsAt.get(last) > w.beatsAt.get(last - 1)
                        && w.beatsAt.get(last) - w.beatsAt.get(last - 1) < w.beats.get(last).duration(), "stuck in a beat: " + told(w));
                test.assertFalse(w.stage() != CavalryCharge.Stage.IDLE && w.stage() != CavalryCharge.Stage.REFORM
                        && w.stageAge() > CavalryCharge.GALLOP_MAX + 20L, "stuck in a charge: " + told(w));
            }
            if (test.getTick() < 400L) {
                return false;
            }
            boolean white = BLOWS.stream().anyMatch(b -> nationOf(b.attacker) == NationId.CANDELIS && nationOf(b.victim) == NationId.ORDVARG);
            boolean black = BLOWS.stream().anyMatch(b -> nationOf(b.attacker) == NationId.ORDVARG && nationOf(b.victim) == NationId.CANDELIS);
            return white && black;
        }, () -> told(watches.toArray(Watch[]::new)));
    }
}
