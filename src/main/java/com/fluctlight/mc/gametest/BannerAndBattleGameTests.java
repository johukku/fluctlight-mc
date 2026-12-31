package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.legion.BannerDuty;
import com.fluctlight.mc.core.legion.CavalryCharge;
import com.fluctlight.mc.core.legion.Deed;
import com.fluctlight.mc.core.legion.DeedLog;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.entity.legion.BattleBannerEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.Stillness;
import com.fluctlight.mc.entity.legion.WarhorseEntity;
import com.fluctlight.mc.item.legion.GreatBannerItem;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.society.BattleMuster;
import com.fluctlight.mc.society.LegionConduct;
import com.fluctlight.mc.society.RealmTreaties;
import com.fluctlight.mc.society.WarBanners;
import com.fluctlight.mc.world.valley.ValleyGrid;
import com.fluctlight.mc.world.valley.ValleyLayout;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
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
 * A banner has one keeper and is missed when it lies in the mud; an order is not stronger than a friend; and whoever
 * directs a battle can draw it up, hold it still and ask why.
 */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BannerAndBattleGameTests {
    private static final String KEY = "commands.flickermark.fmark.";
    /** Blocks to the west of the arena. The arenas stand in rows of some two hundred: closer, and there may be one in the way. */
    private static final int VALLEY = 300;
    private static final int SECOND_VALLEY = 500;
    private static final int BATTLEFIELD = 800;

    private BannerAndBattleGameTests() {
    }

    // ---- The cast -------------------------------------------------------------------------------------

    private static Arena stage(GameTestHelper test, long timeout) {
        RealmTreaties.ledger().reset();
        Stillness.clearAll();
        Arena a = new Arena(test);
        a.timeout = timeout;
        return a;
    }

    private static RetainerEntity outfitted(Arena a, RetainerEntity soldier) {
        soldier.outfit();
        return soldier;
    }

    private static RetainerEntity knight(Arena a, double x, double z) {
        RetainerEntity knight = outfitted(a, a.mob(ModEntities.typeOf(LegionClass.LAMPBEARER_LANCER), x, z));
        WarhorseEntity horse = knight.summonSteed(a.level);
        a.test.assertTrue(horse != null && knight.getVehicle() == horse, "the knight has no horse");
        Arena.heart(horse).initTemperament(0.7f, 0.4f, 0.2f, 0.5f);
        return knight;
    }

    /** One squad, enrolled and in line. Everyone gets the same character: what is measured is the banner. */
    private static List<RetainerEntity> squad(Arena a, NationId nation, int count, Vec3 at, Vec3 toward) {
        BattleMuster.Side side = BattleMuster.draw(a.level, nation, count, a.at(at.x, at.y, at.z), a.at(toward.x, toward.y, toward.z), 1);
        a.test.assertTrue(side.withoutPlace() == 0 && side.soldiers().size() == count, "no place for " + side.withoutPlace() + " of " + count);
        side.soldiers().forEach(s -> Arena.heart(s).initTemperament(0.7f, 0.4f, 0.2f, 0.5f));
        return side.soldiers();
    }

    private static RetainerEntity bearerOf(Arena a, List<RetainerEntity> squad) {
        List<RetainerEntity> bearers = squad.stream().filter(RetainerEntity::carriesBanner).toList();
        a.test.assertTrue(bearers.size() == 1, "one squad, " + bearers.size() + " banners");
        return bearers.getFirst();
    }

    /** From corner to corner, 22 blocks from one end to the other. */
    private static Vec3 onLane(double way) {
        double d = way * Mth.SQRT_OF_TWO / 2.0;
        return new Vec3(2.5 + d, Arena.GROUND, 18.5 - d);
    }

    /** Horse and rider at one end of the lane, looking down on it. */
    private static void lineUp(Arena a, RetainerEntity knight) {
        Vec3 from = a.at(onLane(0.5).x, Arena.GROUND, onLane(0.5).z);
        Vec3 to = a.at(onLane(10.0).x, Arena.GROUND, onLane(10.0).z);
        float yaw = (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90.0f;
        for (Mob mob : List.of(knight.steed(), knight)) {
            mob.setYRot(yaw);
            mob.yRotO = yaw;
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
        }
        knight.steed().getNavigation().stop();
        knight.steed().moveTo(from.x, from.y, from.z, yaw, 0.0f);
    }

    /** For good: what the test is about does not fade while it runs. */
    private static void bond(Mob self, LivingEntity other, float lambda) {
        UUID id = other.getUUID();
        Arena.heart(self).forceSetLastingLambda(id.getMostSignificantBits(), id.getLeastSignificantBits(), lambda);
    }

    private static DeedLog deeds(RetainerEntity soldier) {
        return LegionConduct.of(soldier).deeds();
    }

    private static float resolve(Mob mob) {
        return Arena.heart(mob).allegiance.resolve;
    }

    private static String tell(Entity e) {
        String s = e.getType().toShortString() + "#" + e.getId() + String.format(" at (%.1f %.1f %.1f)", e.getX(), e.getY(), e.getZ());
        if (e instanceof RetainerEntity soldier) {
            DeedLog.Entry last = deeds(soldier).last();
            s += String.format(" hp %.0f holds %s%s resolve %.2f %s %s, last deed %s", soldier.getHealth(), soldier.getMainHandItem().getItem(),
                    soldier.hasStowedArms() ? " (arms on the back)" : "", resolve(soldier), Arena.heart(soldier).allegiance.stance,
                    soldier.chargeStage(), last == null ? "none" : last.deed() + " @" + last.at());
        }
        return s;
    }

    private static String tell(List<? extends Entity> all) {
        return all.stream().map(BannerAndBattleGameTests::tell).toList().toString();
    }

    // ---- Banners --------------------------------------------------------------------------------------

    /** Everyone and everything that has this banner right now. */
    private static List<Entity> keepers(ServerLevel level, UUID banner) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.isRemoved() && (e instanceof RetainerEntity soldier && banner.equals(soldier.bannerId())
                    || e instanceof BattleBannerEntity lying && banner.equals(lying.bannerId()))) {
                out.add(e);
            }
        }
        return out;
    }

    /** Everything that looks like a banner, whatever the book says. */
    private static List<Entity> bannersInSight(ServerLevel level) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.isRemoved() && (e instanceof BattleBannerEntity
                    || e instanceof RetainerEntity soldier && (soldier.carriesBanner() || soldier.getMainHandItem().getItem() instanceof GreatBannerItem))) {
                out.add(e);
            }
        }
        return out;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "banner_falls", timeoutTicks = 900)
    public static void fallingBannerDropsMoraleAndComradePicksItUp(GameTestHelper test) {
        Arena a = stage(test, 900L);
        List<RetainerEntity> squad = squad(a, NationId.CANDELIS, 6, new Vec3(10.5, Arena.GROUND, 10.5), new Vec3(20.0, Arena.GROUND, 10.5));
        RetainerEntity bearer = bearerOf(a, squad);
        UUID banner = bearer.bannerId();
        List<RetainerEntity> others = squad.stream().filter(s -> s != bearer).toList();
        Map<RetainerEntity, Float> under = new HashMap<>();
        Map<RetainerEntity, Float> without = new HashMap<>();
        long[] fellAt = {-1L};
        long[] raisedAt = {-1L};
        float[] tilt = {-1.0f};
        boolean[] ran = {false};
        BattleBannerEntity[] fallen = new BattleBannerEntity[1];
        RetainerEntity[] next = new RetainerEntity[1];
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            test.assertTrue(keepers(a.level, banner).size() == 1 && bannersInSight(a.level).size() == 1,
                    "one banner, seen with " + tell(bannersInSight(a.level)));
            if (fellAt[0] < 0L) {
                if (test.getTick() < 80L) {
                    return false;
                }
                for (RetainerEntity s : others) {
                    test.assertTrue(WarBanners.isNear(s), "the banner is out of sight of " + tell(s));
                    under.put(s, resolve(s));
                }
                Arena.strike(bearer, bearer, 500.0f);
                test.assertFalse(bearer.isAlive() || bearer.carriesBanner(), "the dead hold on to it: " + tell(bearer));
                fallen[0] = (BattleBannerEntity) keepers(a.level, banner).getFirst();
                fellAt[0] = now;
                return false;
            }
            if (raisedAt[0] < 0L) {
                if (!fallen[0].isRemoved()) {
                    // Sixteen ticks from upright to the ground, and never back
                    float t = fallen[0].tilt(now, 0.0f);
                    test.assertTrue(t >= tilt[0], "rises by itself: " + tilt[0] + " to " + t);
                    test.assertTrue(fallen[0].fallAge(now) < BannerDuty.FALL_TICKS || t > 80.0f, "does not lie after " + fallen[0].fallAge(now) + " ticks: " + t);
                    tilt[0] = t;
                    for (RetainerEntity s : others) {
                        test.assertFalse(WarBanners.isNear(s), "a banner in the mud rallies " + tell(s));
                        without.put(s, resolve(s));
                        if (s.hasStowedArms()) {
                            ran[0] = true;
                            test.assertTrue(s.getMainHandItem().isEmpty() && s.getOffhandItem().isEmpty(), "runs with its weapon in hand: " + tell(s));
                        }
                    }
                    return false;
                }
                next[0] = (RetainerEntity) keepers(a.level, banner).getFirst();
                raisedAt[0] = now;
                test.assertTrue(others.contains(next[0]) && next[0].carriesBanner() && ran[0], "raised by " + tell(next[0]));
                test.assertTrue(now - fellAt[0] >= BannerDuty.FALL_TICKS, "caught before it lay, after " + (now - fellAt[0]));
                test.assertTrue(next[0].bannerNation() == NationId.CANDELIS && next[0].getMainHandItem().getItem() instanceof GreatBannerItem,
                        "holds something else: " + tell(next[0]));
                test.assertTrue(deeds(next[0]).last(Deed.RAN_FOR_BANNER) != null && deeds(next[0]).last(Deed.RAISED_BANNER) != null, "no word of it: " + tell(next[0]));
                for (RetainerEntity s : others) {
                    test.assertTrue(without.get(s) < under.get(s) - 0.19f,
                            "kept its courage without the banner: " + under.get(s) + " to " + without.get(s) + ", " + tell(s));
                }
                return false;
            }
            test.assertTrue(next[0].carriesBanner(), "let go of it again: " + tell(next[0]));
            return others.stream().allMatch(s -> WarBanners.isNear(s) && resolve(s) > without.get(s) + 0.15f);
        }, () -> "fell at " + fellAt[0] + ", raised at " + raisedAt[0] + ", without it " + without.values() + ", " + tell(squad));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "banner_once", timeoutTicks = 300)
    public static void duplicateBannerCannotExist(GameTestHelper test) {
        Arena a = stage(test, 300L);
        RetainerEntity first = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.STANDARD_BEARER, NationId.ORDVARG), 6.0, 6.0));
        RetainerEntity second = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.OBSIDIAN_CLEAVER), 9.0, 6.0));
        RetainerEntity third = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.OBSIDIAN_CLEAVER), 9.0, 9.0));
        UUID banner = first.bannerId();
        long now = a.level.getGameTime();
        test.assertTrue(banner != null && keepers(a.level, banner).equals(List.of(first)), "a bearer without a banner");

        // Written down while it was still in the first one's hands
        CompoundTag oldBearer = written(first);
        BattleBannerEntity fallen = first.dropBanner(0.0f);
        test.assertTrue(fallen != null && first.dropBanner(0.0f) == null && !first.carriesBanner(), "it fell twice");
        test.assertTrue(keepers(a.level, banner).equals(List.of(fallen)), "after the fall: " + tell(keepers(a.level, banner)));
        CompoundTag oldFallen = written(fallen);

        // Two reach for it in the same tick
        test.assertTrue(fallen.giveTo(second, now) && !fallen.giveTo(third, now) && !fallen.giveTo(first, now), "it went to more than one, or to nobody");
        test.assertTrue(keepers(a.level, banner).equals(List.of(second)), "after the pickup: " + tell(keepers(a.level, banner)));
        // It cannot hold two either
        BattleBannerEntity other = BattleBannerEntity.plant(a.level, a.at(12.0, Arena.GROUND, 12.0), 0.0f, NationId.ORDVARG);
        test.assertTrue(other != null && !other.giveTo(second, now) && !other.isRemoved(), "holds two banners");
        other.discard();

        // An older page of the world comes back: the chunk was saved before, the others after
        first.discard();
        Entity ghost = EntityType.loadEntityRecursive(oldBearer, a.level, e -> e);
        Entity lying = EntityType.loadEntityRecursive(oldFallen, a.level, e -> e);
        test.assertTrue(ghost instanceof RetainerEntity && lying instanceof BattleBannerEntity, "not read back");
        test.assertTrue(a.level.addFreshEntity(ghost) && a.level.addFreshEntity(lying), "not let back in");
        a.doneWhen(() -> {
            test.assertTrue(keepers(a.level, banner).equals(List.of(second)), "more than one: " + tell(keepers(a.level, banner)));
            if (test.getTick() < 10L) {
                return false;
            }
            test.assertTrue(bannersInSight(a.level).equals(List.of(second)), "a copy is left: " + tell(bannersInSight(a.level)));
            test.assertTrue(ghost.isAlive() && lying.isRemoved(), "the copy of the soldier may stay, that of the banner not");
            if (test.getTick() == 10L) {
                // Someone who dies with it leaves one, not two
                second.setHealth(1.0f);
                Arena.strike(second, third, 500.0f);
                List<Entity> left = keepers(a.level, banner);
                test.assertTrue(!second.isAlive() && left.size() == 1 && left.getFirst() instanceof BattleBannerEntity, "after its death: " + tell(left));
                test.assertTrue(((BattleBannerEntity) left.getFirst()).giveTo(third, a.level.getGameTime()), "nobody can take it up");
                test.assertTrue(keepers(a.level, banner).equals(List.of(third)) && bannersInSight(a.level).equals(List.of(third)), "after the second pickup");
                third.discard();
                test.assertTrue(keepers(a.level, banner).isEmpty() && bannersInSight(a.level).isEmpty(), "it outlived its keeper");
                return true;
            }
            return false;
        }, () -> tell(bannersInSight(a.level)));
    }

    private static CompoundTag written(Entity e) {
        CompoundTag tag = new CompoundTag();
        e.saveAsPassenger(tag);
        return tag;
    }

    // ---- Orders ---------------------------------------------------------------------------------------

    /**
     * It is told to ride down someone, and a friend steps in between them and it. The white horse turns around, and the
     * same words do not turn it back.
     */
    @GameTest(template = Arena.TEMPLATE, batch = "order_refused", timeoutTicks = 900)
    public static void whiteKnightRefusesOrderAgainstTrustedFriend(GameTestHelper test) {
        Arena a = stage(test, 900L);
        RetainerEntity knight = knight(a, 3.0, 18.0);
        lineUp(a, knight);
        RetainerEntity foe = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.OBSIDIAN_CLEAVER), onLane(20.0).x, onLane(20.0).z));
        RetainerEntity[] friend = new RetainerEntity[1];
        long[] refusedAt = {-1L};
        double[] nearest = {Double.MAX_VALUE};
        double[] farthest = {0.0};
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            test.assertFalse(Arena.isHurt(foe) && refusedAt[0] < 0L, "too late, it has ridden someone down: " + tell(knight));
            if (friend[0] == null) {
                // Well on its way, with room behind it to turn back into
                Vec3 start = a.at(onLane(0.5).x, Arena.GROUND, onLane(0.5).z);
                if (knight.chargeStage() != CavalryCharge.Stage.TROT && knight.chargeStage() != CavalryCharge.Stage.GALLOP
                        || knight.position().distanceTo(start) < 5.0) {
                    return false;
                }
                test.assertTrue(deeds(knight).last(Deed.REFUSED) == null, "refused with nobody there it loves");
                friend[0] = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.IRONGATE_HALBERDIER), onLane(17.0).x, onLane(17.0).z));
                bond(knight, friend[0], 0.60f);
                return false;
            }
            test.assertFalse(Arena.isHurt(friend[0]), "hurt its friend: " + tell(knight));
            test.assertFalse(knight.chargeStage() == CavalryCharge.Stage.IMPACT, "charged home: " + tell(knight));
            double d = knight.distanceTo(friend[0]);
            if (refusedAt[0] < 0L) {
                DeedLog.Entry no = deeds(knight).last(Deed.REFUSED);
                if (no == null) {
                    return false;
                }
                refusedAt[0] = now;
                test.assertTrue(no.about().equals(friend[0].getName().getString()), "refused for the sake of " + no.about());
                test.assertTrue(LegionConduct.of(knight).hasRefused(friend[0], now), "does not stand by its no");
                test.assertTrue(knight.getTarget() == null, "still aims at someone: " + tell(knight));
                test.assertFalse(knight.isLanceSpent(), "broke its lance: " + tell(knight));
                return false;
            }
            long since = now - refusedAt[0];
            nearest[0] = Math.min(nearest[0], d);
            if (since <= 80L) {
                farthest[0] = Math.max(farthest[0], d);
            }
            // The same order again, and this time for the friend itself
            if (since >= 20L && since % 40L == 20L) {
                knight.setTarget(friend[0]);
            }
            test.assertFalse(since % 40L == 30L && knight.getTarget() == friend[0], "goes for its friend after all: " + tell(knight));
            test.assertTrue(since < 20L || knight.chargeStage() != CavalryCharge.Stage.GALLOP, "rides at them again: " + tell(knight));
            if (since < 240L) {
                return false;
            }
            test.assertTrue(farthest[0] > nearest[0] + 3.0, "did not turn back: between " + nearest[0] + " and " + farthest[0]);
            return true;
        }, () -> "refused at " + refusedAt[0] + ", " + tell(knight));
    }

    /** On foot and by the voice of the captain: all the others go, this one does not. */
    @GameTest(template = Arena.TEMPLATE, batch = "order_refused_on_foot", timeoutTicks = 900)
    public static void blackSoldierRefusesCaptainsCallAgainstTrustedFriend(GameTestHelper test) {
        Arena a = stage(test, 900L);
        List<RetainerEntity> squad = squad(a, NationId.ORDVARG, 3, new Vec3(5.5, Arena.GROUND, 10.5), new Vec3(20.0, Arena.GROUND, 10.5));
        RetainerEntity friend = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.VIGIL_SHIELD), 16.0, 10.5));
        RetainerEntity soldier = squad.stream().filter(s -> s != squad.getFirst() && !s.legionClass().shoots()).findFirst().orElseThrow();
        bond(soldier, friend, 0.60f);
        a.doneWhen(() -> {
            test.assertFalse(soldier.getTarget() == friend, "goes for its friend: " + tell(soldier));
            test.assertTrue(friend.getLastHurtByMob() != soldier, "struck its friend: " + tell(soldier));
            DeedLog.Entry no = deeds(soldier).last(Deed.REFUSED);
            // The captain means what they said: somebody of the squad did strike
            return no != null && Arena.isHurt(friend) && a.level.getGameTime() - no.at() >= 60L
                    && no.about().equals(friend.getName().getString());
        }, () -> tell(squad) + ", friend " + tell(friend));
    }

    // ---- The director ---------------------------------------------------------------------------------

    /** Someone who asks, and remembers what they were told. */
    private static final class Listener implements CommandSource {
        final List<Component> heard = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            heard.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        String key() {
            return heard.size() == 1 && heard.getFirst().getContents() instanceof TranslatableContents t ? t.getKey() : heard.toString();
        }
    }

    private static CommandSourceStack source(ServerLevel level, Listener listener, Vec3 at, int permission) {
        return new CommandSourceStack(listener, at, Vec2.ZERO, level, permission, "director",
                Component.literal("director"), level.getServer(), null);
    }

    /** Someone who may direct battles, and whom nobody hears. */
    static CommandSourceStack director(ServerLevel level, Vec3 at) {
        return source(level, new Listener(), at, 2);
    }

    /** @return what the command returned, or -1 if it did not run */
    static int run(String command, CommandSourceStack source) {
        try {
            return source.getServer().getCommands().getDispatcher().execute(command, source);
        } catch (CommandSyntaxException e) {
            return -1;
        }
    }

    /** Flat land beside the arenas; the onlooker comes along, and the chunks stay awake. */
    static BlockPos openLand(Arena a, int away, int chunks, boolean stay) {
        Vec3 there = a.at(10.5 - away, 0.0, 10.5);
        ChunkPos middle = new ChunkPos(BlockPos.containing(there));
        for (int x = -chunks; x <= chunks; x++) {
            for (int z = -chunks; z <= chunks; z++) {
                a.level.getChunk(middle.x + x, middle.z + z);
                a.level.setChunkForced(middle.x + x, middle.z + z, stay);
            }
        }
        BlockPos at = new BlockPos(middle.getMiddleBlockX(), 0, middle.getMiddleBlockZ());
        at = at.atY(a.level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
        for (ServerPlayer onlooker : a.level.players()) {
            onlooker.moveTo(at.getX() + 0.5, at.getY() + 6.0, at.getZ() - 20.0);
            a.level.getChunkSource().move(onlooker);
        }
        return at;
    }

    static List<Entity> cast(ServerLevel level) {
        List<Entity> all = new ArrayList<>();
        level.getAllEntities().forEach(e -> {
            if (Stillness.isPartOfIt(e) && e.isAlive()) {
                all.add(e);
            }
        });
        return all;
    }

    private record Held(Vec3 at, float yaw, float health, Object beat, long beatAge) {
        static Held of(Entity e, long now) {
            return e instanceof RetainerEntity s ? new Held(s.position(), s.getYRot(), s.getHealth(), s.weaponBeat(), s.beatAge(now))
                    : new Held(e.position(), e.getYRot(), e instanceof LivingEntity l ? l.getHealth() : 0.0f, null, 0L);
        }
    }

    @GameTest(template = Arena.TEMPLATE, batch = "fmark_battle", timeoutTicks = 900)
    public static void fmarkBattleSpawnsAndFreezeHoldsCombatants(GameTestHelper test) {
        Arena a = stage(test, 900L);
        BlockPos at = openLand(a, BATTLEFIELD, 3, true);
        Listener listener = new Listener();
        CommandSourceStack director = source(a.level, listener, Vec3.atBottomCenterOf(at), 2);
        long[] frozenAt = {-1L};
        long[] freedAt = {-1L};
        Map<Entity, Held> held = new HashMap<>();
        a.doneWhen(() -> {
            long now = a.level.getGameTime();
            if (test.getTick() < 20L) {
                return false;
            }
            if (test.getTick() == 20L) {
                test.assertTrue(run("fmark battle start candelis 12 vs ordvarg 12", source(a.level, new Listener(), Vec3.atBottomCenterOf(at), 0)) == -1,
                        "anyone can start a battle");
                String where = at.getX() + " " + at.getY() + " " + at.getZ();
                int standing = run("fmark battle start candelis 12 vs ordvarg 12 at " + where, director);
                test.assertTrue(standing == 24 && listener.key().equals(KEY + "battle.start"), standing + " stand there: " + listener.heard);
                List<Entity> all = cast(a.level);
                for (NationId nation : List.of(NationId.CANDELIS, NationId.ORDVARG)) {
                    List<RetainerEntity> side = all.stream().filter(e -> e instanceof RetainerEntity s && s.nation() == nation)
                            .map(RetainerEntity.class::cast).toList();
                    test.assertTrue(side.size() == 12 && side.stream().filter(RetainerEntity::carriesBanner).count() == 1L, nation + ": " + tell(side));
                    test.assertTrue(side.stream().allMatch(s -> Arena.heart(s).allegiance.belongs() && (nation == NationId.CANDELIS) == (s.getX() < at.getX() + 0.5)),
                            "not in line: " + tell(side));
                }
                List<Entity> riders = all.stream().filter(e -> e instanceof RetainerEntity s && s.legionClass() == LegionClass.LAMPBEARER_LANCER).toList();
                test.assertTrue(riders.size() == 3 && riders.stream().allMatch(e -> e.getVehicle() instanceof WarhorseEntity), "on foot: " + tell(riders));
                return false;
            }
            if (frozenAt[0] < 0L) {
                if (test.getTick() < 120L) {
                    return false;
                }
                int n = run("fmark battle freeze", director);
                test.assertTrue(n == cast(a.level).size() && n >= 15, n + " of " + cast(a.level).size() + " stand still");
                test.assertTrue(run("fmark battle freeze", director) == -1, "frozen twice");
                frozenAt[0] = now;
                return false;
            }
            if (freedAt[0] < 0L) {
                // What was in the air of this tick is over in the next
                if (now - frozenAt[0] == 2L) {
                    cast(a.level).forEach(e -> held.put(e, Held.of(e, now)));
                }
                if (now - frozenAt[0] > 2L) {
                    test.assertTrue(new HashSet<>(cast(a.level)).equals(held.keySet()), "someone came or went while time stood still");
                    held.forEach((e, h) -> test.assertTrue(h.equals(Held.of(e, now)), "does not hold still: " + h + ", now " + Held.of(e, now) + ", " + tell(e)));
                }
                if (now - frozenAt[0] < 80L) {
                    return false;
                }
                test.assertTrue(run("fmark battle unfreeze", director) == held.size() && run("fmark battle unfreeze", director) == -1, "not freed, or twice");
                freedAt[0] = now;
                return false;
            }
            if (now - freedAt[0] < 60L) {
                return false;
            }
            long moved = held.entrySet().stream().filter(e -> !e.getKey().isAlive() || e.getKey().position().distanceTo(e.getValue().at) > 0.5).count();
            if (moved < held.size() / 3) {
                return false;
            }
            int left = cast(a.level).size();
            test.assertTrue(run("fmark battle clear", director) == left && cast(a.level).isEmpty(), "someone was left on the field");
            openLand(a, BATTLEFIELD, 3, false);
            return true;
        }, () -> "frozen at " + frozenAt[0] + ", freed at " + freedAt[0] + ", " + tell(cast(a.level)));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "fmark_trace", timeoutTicks = 600)
    public static void fmarkTraceReportsRefusalReason(GameTestHelper test) {
        Arena a = stage(test, 600L);
        RetainerEntity knight = knight(a, 3.0, 18.0);
        lineUp(a, knight);
        RetainerEntity friend = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.OBSIDIAN_CLEAVER), onLane(18.0).x, onLane(18.0).z));
        RetainerEntity bystander = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.VIGIL_SHIELD), 3.0, 3.0));
        RetainerEntity foe = outfitted(a, a.dummy(ModEntities.typeOf(LegionClass.OBSIDIAN_VANGUARD), onLane(20.5).x, onLane(20.5).z));
        friend.setCustomName(Component.literal("Edda"));
        bond(knight, friend, 0.70f);
        Vec3 here = a.at(10.0, Arena.GROUND, 10.0);
        a.doneWhen(() -> {
            if (deeds(knight).last(Deed.REFUSED) == null) {
                return false;
            }
            Listener anyone = new Listener();
            test.assertTrue(run("fmark trace " + knight.getUUID(), source(a.level, anyone, here, 0)) == 1, "no answer for someone without rights");
            test.assertTrue(anyone.key().equals(KEY + "trace.refused"), "told something else: " + anyone.heard);
            String line = anyone.heard.getFirst().getString();
            test.assertTrue(line.contains("Edda") && line.contains(knight.getName().getString()) && line.indexOf('\n') < 0, "does not say why: " + line);
            test.assertFalse(line.contains("["), "tells numbers to everyone: " + line);
            Listener director = new Listener();
            test.assertTrue(run("fmark trace " + knight.getUUID(), source(a.level, director, here, 2)) == 1 && director.key().equals(KEY + "trace.refused"),
                    "told the director something else: " + director.heard);
            test.assertTrue(director.heard.getFirst().getString().contains("["), "keeps the weight from the director: " + director.heard);
            Listener other = new Listener();
            test.assertTrue(run("fmark trace " + bystander.getUUID(), source(a.level, other, here, 0)) == 1 && other.key().equals(KEY + "trace.nothing"),
                    "made something up: " + other.heard);
            test.assertTrue(run("fmark trace " + knight.steed().getUUID(), source(a.level, new Listener(), here, 0)) == -1, "a horse gave a reason");
            test.assertTrue(run("fmark battle freeze", source(a.level, new Listener(), here, 0)) == -1 && Stillness.isOver(a.level), "anyone can stop time");
            test.assertFalse(Arena.isHurt(friend) || Arena.isHurt(foe), "rode someone down first");
            return true;
        }, () -> tell(knight));
    }

    // ---- The valley -----------------------------------------------------------------------------------

    /** What differs from the drawing. Grass may have died under a block, and the armies are no blocks. */
    private static List<String> flaws(ServerLevel level, BlockPos origin) {
        ValleyGrid grid = ValleyLayout.get();
        List<String> flaws = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -ValleyGrid.HALF; x <= ValleyGrid.HALF; x++) {
            for (int y = ValleyGrid.LOWEST; y <= ValleyGrid.HIGHEST; y++) {
                for (int z = -ValleyGrid.HALF; z <= ValleyGrid.HALF; z++) {
                    String planned = grid.at(x, y, z);
                    if (planned == null) {
                        continue;
                    }
                    String there = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.setWithOffset(origin, x, y, z)).getBlock()).getPath();
                    String block = ValleyGrid.block(planned);
                    if (!there.equals(block) && !(Set.of("grass_block", "dirt").contains(there) && Set.of("grass_block", "dirt").contains(block))) {
                        flaws.add(there + " instead of " + block + " at " + x + " " + y + " " + z);
                    }
                }
            }
        }
        return flaws;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "valley", timeoutTicks = 900)
    public static void twinGateValleyStandsAndHoldsABattle(GameTestHelper test) {
        Arena a = stage(test, 900L);
        BlockPos at = openLand(a, VALLEY, 5, true);
        Vec3 here = Vec3.atBottomCenterOf(at);
        Listener listener = new Listener();
        a.doneWhen(() -> {
            if (test.getTick() == 20L) {
                long t0 = System.nanoTime();
                int standing = run("fmark battle start candelis 30 vs ordvarg 30 at " + at.getX() + " " + at.getY() + " " + at.getZ() + " valley",
                        source(a.level, listener, here, 2));
                FluctlightMod.LOGGER.info("[valley] built and manned in {} ms", (System.nanoTime() - t0) / 1_000_000L);
                test.assertTrue(standing == 60, standing + " found a place: " + listener.heard);
                List<String> flaws = flaws(a.level, at);
                test.assertTrue(flaws.isEmpty(), flaws.size() + " blocks are wrong: " + flaws.stream().limit(5).toList());
            }
            if (test.getTick() < 220L) {
                return false;
            }
            // Neither the river nor the armies have changed it
            List<String> flaws = flaws(a.level, at);
            test.assertTrue(flaws.isEmpty(), flaws.size() + " blocks changed: " + flaws.stream().limit(5).toList());
            for (Entity e : cast(a.level)) {
                test.assertTrue(e.getY() > at.getY() - 4.0 && Math.abs(e.getX() - here.x) < 64.0 && Math.abs(e.getZ() - here.z) < 64.0, "left the valley: " + tell(e));
            }
            if (cast(a.level).stream().noneMatch(e -> e instanceof RetainerEntity s && Arena.isHurt(s))) {
                return false; // they have not met yet
            }
            run("fmark battle clear", source(a.level, listener, here, 2));

            // And the way every structure is placed
            BlockPos other = openLand(a, SECOND_VALLEY, 5, true);
            int placed = run("place structure flickermark:twin_gate_valley " + other.getX() + " " + other.getY() + " " + other.getZ(),
                    source(a.level, listener, Vec3.atBottomCenterOf(other), 2));
            test.assertTrue(placed == 1, "cannot be placed: " + listener.heard);
            List<String> wrong = flaws(a.level, other);
            test.assertTrue(wrong.isEmpty(), wrong.size() + " blocks are wrong after /place: " + wrong.stream().limit(5).toList());
            openLand(a, SECOND_VALLEY, 5, false);
            openLand(a, VALLEY, 5, false);
            return true;
        }, () -> tell(cast(a.level)));
    }
}
