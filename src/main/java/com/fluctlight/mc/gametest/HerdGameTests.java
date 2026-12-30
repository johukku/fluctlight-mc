package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.ai.body.Cortex;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.mind.MindDecision;
import com.fluctlight.mc.core.mind.MindIntent;
import com.fluctlight.mc.core.mind.MindReason;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.EscapeMemory;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.society.SocialLife;
import com.fluctlight.mc.society.SocietyDirector;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Herds: who keeps watch, how an alarm travels, who stands for the young, which way out is remembered. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HerdGameTests {
    /** By then every mind has been looked at once, and the curiosity about the newcomers has worn off a little. */
    private static final long SETTLED = 60L;
    private static final String ATTACHMENTS = "neoforge:attachments";
    private static final String FLUCTLIGHT = "flickermark:fluctlight_state";

    private HerdGameTests() {
    }

    // ---- Helpers --------------------------------------------------------------------------------------

    /**
     * Keeps everyone in place, each in a cell of stone, until the scene begins: otherwise they would stroll off while
     * they become a herd. They see nothing from in there, but bleating makes them one all the same.
     */
    private static final class Fold {
        private final Arena a;
        private final List<Mob> herd = new ArrayList<>();
        private final Set<BlockPos> stones = new HashSet<>();
        private long openedAt = -1L;

        Fold(Arena a) {
            this.a = a;
        }

        /** In the middle of this block. Cells may share a wall, but must not touch each other. */
        Sheep sheep(int x, int z) {
            Sheep sheep = a.mob(EntityType.SHEEP, x + 0.5, z + 0.5);
            herd.add(sheep);
            for (int y = Arena.GROUND; y < Arena.GROUND + 2; y++) {
                stones.add(new BlockPos(x - 1, y, z));
                stones.add(new BlockPos(x + 1, y, z));
                stones.add(new BlockPos(x, y, z - 1));
                stones.add(new BlockPos(x, y, z + 1));
            }
            return sheep;
        }

        void close() {
            stones.forEach(p -> a.test.setBlock(p, Blocks.STONE));
        }

        /** Lets them out once they are one herd. A single animal needs no company. */
        void openWhenReady() {
            if (openedAt >= 0L || a.test.getTick() < SETTLED || (herd.size() > 1 && !areOneGroup(herd))) {
                return;
            }
            openedAt = a.test.getTick();
            stones.forEach(p -> a.test.setBlock(p, Blocks.AIR));
            herd.forEach(HerdGameTests::losesInterest);
        }

        boolean isOpen() {
            return openedAt >= 0L;
        }
    }

    /** Newcomers make curious, and curiosity leads them to the onlooker. */
    private static void losesInterest(Mob mob) {
        FluctlightState s = Arena.heart(mob);
        s.c = 0.0f;
        s.cPrev = 0.0f;
        s.pendingCuriosity = 0.0f;
    }

    private static boolean areOneGroup(List<? extends Mob> herd) {
        Allegiance first = Arena.heart(herd.get(0)).allegiance;
        return first.belongs() && herd.stream().allMatch(m -> Arena.heart(m).allegiance.sharesGroupWith(first));
    }

    /** Too high to look over. */
    private static void column(GameTestHelper test, int x, int z, Block block) {
        for (int y = Arena.GROUND; y < Arena.GROUND + 3; y++) {
            test.setBlock(new BlockPos(x, y, z), block);
        }
    }

    /** A wall from side to side along x, open only at these places. */
    private static void wallWithGaps(GameTestHelper test, int z, int... gaps) {
        for (int x = 0; x < 21; x++) {
            boolean open = false;
            for (int gap : gaps) {
                open |= gap == x;
            }
            if (!open) {
                column(test, x, z, Blocks.STONE);
            }
        }
    }

    private static Vec3 place(Arena a, Mob mob) {
        return a.test.relativeVec(mob.position());
    }

    private static MindDecision decision(Mob mob) {
        return Cortex.of(mob).decision();
    }

    private static boolean isAlarmed(Arena a, Mob mob) {
        return SocialLife.of(mob).isAlarmed(a.level.getGameTime());
    }

    private static boolean keepsWatch(Mob mob) {
        return Arena.heart(mob).allegiance.role == CollectiveRole.SENTINEL
                && decision(mob).reason == MindReason.KEEPING_WATCH;
    }

    private static int worldId(Arena a) {
        return a.level.dimension().location().hashCode();
    }

    private static String describe(Arena a, String name, Mob mob) {
        Vec3 p = place(a, mob);
        MindDecision d = decision(mob);
        Allegiance g = Arena.heart(mob).allegiance;
        return String.format("%s at (%.1f, %.1f, %.1f) %s because %s, %s%s%s; ", name, p.x, p.y, p.z, d.intent, d.reason,
                g.belongs() ? g.role.toString() : "alone", isAlarmed(a, mob) ? ", alarmed" : "",
                mob.isAlive() ? "" : ", dead");
    }

    private static String describe(Arena a, List<? extends Mob> herd) {
        StringBuilder all = new StringBuilder(areOneGroup(herd) ? "one group: " : "several groups: ");
        for (int i = 0; i < herd.size(); i++) {
            all.append(describe(a, "#" + i, herd.get(i)));
        }
        return all.toString();
    }

    // ---- The watch ------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_watch", timeoutTicks = 700)
    public static void sentinelsTakeTurns(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 700L;
        List<Sheep> herd = List.of(a.mob(EntityType.SHEEP, 12.5, 12.5), a.mob(EntityType.SHEEP, 15.5, 12.5),
                a.mob(EntityType.SHEEP, 12.5, 15.5), a.mob(EntityType.SHEEP, 15.5, 15.5));
        Set<UUID> watched = new HashSet<>();
        a.eachTick(() -> {
            if (!areOneGroup(herd)) {
                return;
            }
            int roles = 0;
            int watching = 0;
            for (Sheep sheep : herd) {
                roles += Arena.heart(sheep).allegiance.role == CollectiveRole.SENTINEL ? 1 : 0;
                watching += decision(sheep).reason == MindReason.KEEPING_WATCH ? 1 : 0;
                if (keepsWatch(sheep)) {
                    watched.add(sheep.getUUID());
                }
            }
            test.assertTrue(roles <= 1 && watching <= 1, "more than one on watch: " + describe(a, herd));
        });
        a.doneWhen(() -> watched.size() >= 2, () -> watched.size() + " had the watch, " + describe(a, herd));
    }

    // ---- The alarm ------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_alarm", timeoutTicks = 400)
    public static void alarmSpreadsThroughTheHerd(GameTestHelper test) {
        Arena a = new Arena(test);
        // Between the wolf and the second sheep; from there it sees the first one well
        for (int z = 3; z <= 7; z++) {
            column(test, 8, z, Blocks.STONE);
        }
        Fold fold = new Fold(a);
        Sheep caller = fold.sheep(8, 10);
        Sheep other = fold.sheep(10, 5);
        fold.close();
        Mob wolf = a.dummy(EntityType.WOLF, 3.5, 10.5);
        double before = other.distanceTo(wolf);
        long[] alarmedAt = {-1L, -1L};
        boolean[] ranWithTheHerd = new boolean[1];
        a.eachTick(() -> {
            fold.openWhenReady();
            if (alarmedAt[0] < 0L && isAlarmed(a, caller)) {
                alarmedAt[0] = test.getTick();
            }
            if (alarmedAt[1] < 0L) {
                if (isAlarmed(a, other)) {
                    alarmedAt[1] = test.getTick();
                    test.assertTrue(alarmedAt[0] >= 0L && alarmedAt[0] < alarmedAt[1], "alarmed before anyone called");
                } else {
                    test.assertFalse(other.hasLineOfSight(wolf), "saw the wolf itself: " + describe(a, "other", other));
                }
            }
            ranWithTheHerd[0] |= decision(other).intent == MindIntent.RETREAT && decision(other).reason == MindReason.HERD_ALARM;
        });
        a.doneWhen(() -> alarmedAt[1] >= 0L && ranWithTheHerd[0] && other.distanceTo(wolf) > before + 2.5,
                () -> "open " + fold.isOpen() + ", alarmed at " + alarmedAt[0] + " and " + alarmedAt[1] + ", "
                        + describe(a, "caller", caller) + describe(a, "other", other));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "herd_bleat", timeoutTicks = 500)
    public static void alarmBehindAWallIsOnlyABleat(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 500L;
        for (int z = 0; z < 21; z++) {
            for (int y = Arena.GROUND; y < 9; y++) {
                test.setBlock(new BlockPos(10, y, z), Blocks.STONE);
            }
        }
        Fold fold = new Fold(a);
        Sheep caller = fold.sheep(7, 10);
        Sheep behindWall = fold.sheep(13, 10);
        fold.close();
        a.dummy(EntityType.WOLF, 7.5, 4.5);
        long[] calledAt = {-1L};
        boolean[] lookedUp = new boolean[1];
        a.eachTick(() -> {
            fold.openWhenReady();
            if (calledAt[0] < 0L && isAlarmed(a, caller)) {
                calledAt[0] = test.getTick();
            }
            lookedUp[0] |= decision(behindWall).reason == MindReason.HEARD_ALARM;
            test.assertFalse(isAlarmed(a, behindWall) || decision(behindWall).intent == MindIntent.RETREAT,
                    "knew through a wall: " + describe(a, "behind the wall", behindWall));
        });
        a.doneWhen(() -> lookedUp[0] && calledAt[0] >= 0L && test.getTick() >= calledAt[0] + 200L,
                () -> "open " + fold.isOpen() + ", called at " + calledAt[0] + ", looked up " + lookedUp[0] + ", "
                        + describe(a, "caller", caller) + describe(a, "behind the wall", behindWall));
    }

    // ---- The young ------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_lamb", timeoutTicks = 400)
    public static void grownSheepShieldsTheLamb(GameTestHelper test) {
        Arena a = new Arena(test);
        Fold fold = new Fold(a);
        Sheep lamb = fold.sheep(9, 10);
        lamb.setBaby(true);
        List<Sheep> grown = List.of(fold.sheep(9, 8), fold.sheep(12, 13));
        fold.close();
        Mob wolf = a.dummy(EntityType.WOLF, 3.5, 10.5);
        double before = lamb.distanceTo(wolf);
        a.eachTick(fold::openWhenReady);
        a.doneWhen(() -> lamb.distanceTo(wolf) > before + 2.5 && grown.stream().anyMatch(g ->
                        SocialLife.of(g).ward() == lamb && decision(g).reason == MindReason.SHEPHERDING
                                && g.distanceTo(wolf) + 0.5 < lamb.distanceTo(wolf)),
                () -> "open " + fold.isOpen() + ", lamb " + before + " -> " + lamb.distanceTo(wolf) + " from the wolf, "
                        + describe(a, "lamb", lamb) + describe(a, grown));
    }

    // ---- Ways out -------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_way_east", timeoutTicks = 400)
    public static void rememberedWayOutIsTakenNextTime(GameTestHelper test) {
        fleesThrough(test, 16);
    }

    /** The control: the same room, the other gap. Only what it remembers makes the difference. */
    @GameTest(template = Arena.TEMPLATE, batch = "herd_way_west", timeoutTicks = 400)
    public static void anotherMemoryLeadsAnotherWay(GameTestHelper test) {
        fleesThrough(test, 4);
    }

    private static void fleesThrough(GameTestHelper test, int known) {
        Arena a = new Arena(test);
        wallWithGaps(test, 12, 4, 16);
        Fold fold = new Fold(a);
        Sheep sheep = fold.sheep(10, 7);
        fold.close();
        Vec3 gate = a.at(known + 0.5, Arena.GROUND, 12.5);
        Vec3 safe = a.at(known + 0.5, Arena.GROUND, 17.5);
        Arena.heart(sheep).escapes.learn(worldId(a), gate.x, gate.y, gate.z, safe.x, safe.y, safe.z, false, a.level.getGameTime());
        a.dummy(EntityType.WOLF, 10.5, 2.5);
        boolean[] remembered = new boolean[1];
        int[] through = {-1};
        a.eachTick(() -> {
            fold.openWhenReady();
            remembered[0] |= decision(sheep).intent == MindIntent.RETREAT && decision(sheep).reason == MindReason.KNOWN_WAY_OUT;
            Vec3 p = place(a, sheep);
            if (through[0] < 0 && p.z >= 12.0) {
                through[0] = (int) Math.floor(p.x);
                test.assertValueEqual(through[0], known, "gap");
            }
        });
        a.doneWhen(() -> remembered[0] && through[0] == known && place(a, sheep).z > 13.5,
                () -> "open " + fold.isOpen() + ", remembered " + remembered[0] + ", through " + through[0]
                        + ", ways known " + Arena.heart(sheep).escapes.count() + ", " + describe(a, "sheep", sheep));
    }

    @GameTest(template = Arena.TEMPLATE, batch = "herd_learns_way", timeoutTicks = 600)
    public static void escapeIsLearnedFromExperience(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        wallWithGaps(test, 12, 10);
        Fold fold = new Fold(a);
        Sheep sheep = fold.sheep(10, 7);
        fold.close();
        Mob wolf = a.dummy(EntityType.WOLF, 10.5, 2.5);
        Vec3 gap = a.at(10.5, Arena.GROUND, 12.5);
        EscapeMemory ways = Arena.heart(sheep).escapes;
        a.eachTick(() -> {
            fold.openWhenReady();
            if (!wolf.isRemoved()) {
                test.assertValueEqual(ways.count(), 0, "ways known while still in danger");
                if (place(a, sheep).z > 14.5) {
                    wolf.discard();
                }
            }
        });
        a.doneWhen(() -> {
            if (ways.count() == 0) {
                return false;
            }
            EscapeMemory.Route way = ways.get(0);
            test.assertTrue(new Vec3(way.gateX, way.gateY, way.gateZ).distanceTo(gap) < 3.0,
                    "remembers another place: " + test.relativeVec(new Vec3(way.gateX, way.gateY, way.gateZ)));
            test.assertTrue(test.relativeVec(new Vec3(way.safeX, way.safeY, way.safeZ)).z > 13.0, "safe on the wrong side");
            test.assertValueEqual(way.world, worldId(a), "world");
            return true;
        }, () -> "open " + fold.isOpen() + ", wolf gone " + wolf.isRemoved() + ", " + describe(a, "sheep", sheep));
    }

    // ---- Death ----------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_death", timeoutTicks = 400)
    public static void deathBehindAWallIsNotGrieved(GameTestHelper test) {
        Arena a = new Arena(test);
        Mob victim = a.dummy(EntityType.SHEEP, 9.5, 10.5);
        Mob witness = a.dummy(EntityType.SHEEP, 9.5, 14.5);
        Mob behindWall = a.dummy(EntityType.SHEEP, 14.5, 10.5);
        Mob killer = a.dummy(EntityType.HUSK, 8.0, 10.5);
        List<Mob> herd = List.of(victim, witness, behindWall);
        long[] walledAt = {-1L};
        long[] diedAt = {-1L};
        a.eachTick(() -> {
            long now = test.getTick();
            if (walledAt[0] < 0L) {
                if (now >= SETTLED && areOneGroup(herd)) {
                    walledAt[0] = now;
                    for (int z = 4; z <= 17; z++) {
                        column(test, 12, z, Blocks.STONE);
                    }
                }
            } else if (diedAt[0] < 0L && now >= walledAt[0] + 5L) {
                diedAt[0] = now;
                test.assertTrue(areOneGroup(herd), "no longer one herd");
                test.assertTrue(witness.hasLineOfSight(victim), "the witness sees nothing");
                test.assertFalse(behindWall.hasLineOfSight(victim), "the wall hides nothing");
                Arena.strike(victim, killer, 1000.0f);
                test.assertFalse(victim.isAlive(), "survived");
            }
            Allegiance unaware = Arena.heart(behindWall).allegiance;
            test.assertTrue(unaware.grief == 0.0f && unaware.losses == 0.0f, "grieves for a death it did not see");
        });
        boolean[] mourned = new boolean[1];
        a.eachTick(() -> mourned[0] |= Arena.heart(witness).allegiance.grief > 0.0f);
        a.doneWhen(() -> mourned[0] && diedAt[0] >= 0L && test.getTick() >= diedAt[0] + 60L,
                () -> "walled at " + walledAt[0] + ", died at " + diedAt[0] + ", mourned " + mourned[0] + ", " + describe(a, herd));
    }

    // ---- What belongs to vanilla ----------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_love", timeoutTicks = 600)
    public static void breedingAndLeashUndisturbed(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 600L;
        // Small enough that lovers always find each other
        for (int i = 10; i <= 18; i++) {
            column(test, i, 10, Blocks.STONE);
            column(test, i, 18, Blocks.STONE);
            column(test, 10, i, Blocks.STONE);
            column(test, 18, i, Blocks.STONE);
        }
        BlockPos post = new BlockPos(14, Arena.GROUND, 14);
        test.setBlock(post, Blocks.OAK_FENCE);
        Sheep leashed = a.mob(EntityType.SHEEP, 16.5, 16.5);
        leashed.setLeashedTo(LeashFenceKnotEntity.getOrCreateKnot(a.level, test.absolutePos(post)), false);
        List<Sheep> free = List.of(a.mob(EntityType.SHEEP, 12.5, 12.5), a.mob(EntityType.SHEEP, 16.5, 12.5),
                a.mob(EntityType.SHEEP, 12.5, 16.5));
        List<Sheep> lovers = new ArrayList<>();
        long[] inLoveSince = {-1L};
        a.eachTick(() -> {
            long now = test.getTick();
            test.assertTrue(leashed.isLeashed(), "the leash is gone");
            if (now >= SETTLED) {
                test.assertTrue(decision(leashed).yields() && decision(leashed).reason == MindReason.OWNER_HOLD,
                        "led by its own mind on a leash: " + describe(a, "leashed", leashed));
            }
            if (inLoveSince[0] < 0L) {
                // Of all of them the one on watch, and whoever is with it
                free.stream().filter(HerdGameTests::keepsWatch).findFirst().ifPresent(sentinel -> {
                    lovers.add(sentinel);
                    free.stream().filter(s -> s != sentinel).findFirst().ifPresent(lovers::add);
                    lovers.forEach(s -> s.setInLove(null));
                    inLoveSince[0] = now;
                });
            } else if (now >= inLoveSince[0] + 10L) {
                for (Sheep lover : lovers) {
                    test.assertTrue(!lover.isInLove() || decision(lover).yields(),
                            "too busy for love: " + describe(a, "lover", lover));
                }
            }
        });
        a.doneWhen(() -> inLoveSince[0] >= 0L && !a.level.getEntitiesOfClass(Sheep.class, test.getBounds(), Sheep::isBaby).isEmpty(),
                () -> "in love since " + inLoveSince[0] + ", " + describe(a, free) + describe(a, "leashed", leashed));
    }

    // ---- Saving ---------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "herd_saving", timeoutTicks = 200)
    public static void societySurvivesSaving(GameTestHelper test) {
        Arena a = new Arena(test);
        a.timeout = 200L;
        UUID group = UUID.randomUUID();
        UUID commander = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        Wolf wolf = a.dummy(EntityType.WOLF, 10.5, 10.5);
        FluctlightState s = Arena.heart(wolf);
        s.hunger = 0.42f;
        s.forceSetLambda(friend.getMostSignificantBits(), friend.getLeastSignificantBits(), 0.0f, 0.60f);
        s.allegiance.join(group.getMostSignificantBits(), group.getLeastSignificantBits(), CollectiveKind.PACK, Allegiance.NEWCOMER);
        s.forceSetGroupLambda(0.55f);
        s.allegiance.role = CollectiveRole.FLANKER;
        s.allegiance.stance = MoraleStance.ROUTED;
        s.allegiance.grief = 0.37f;
        s.allegiance.follow(commander.getMostSignificantBits(), commander.getLeastSignificantBits());
        s.allegiance.commanderLost = true;
        s.allegiance.lostLambda = 0.65f;
        Vec3 gate = a.at(4.5, Arena.GROUND, 12.5);
        Vec3 safe = a.at(4.5, Arena.GROUND, 18.5);
        s.escapes.learn(worldId(a), gate.x, gate.y, gate.z, safe.x, safe.y, safe.z, true, a.level.getGameTime());

        CompoundTag saved = wolf.saveWithoutId(new CompoundTag());
        test.assertTrue(saved.getCompound(ATTACHMENTS).getCompound(FLUCTLIGHT).contains("social"), "no social part in the save");
        Wolf copy = load(a, saved);
        FluctlightState t = Arena.heart(copy);
        test.assertTrue(t != s, "not a copy");
        test.assertValueEqual(t.hunger, 0.42f, "hunger");
        test.assertTrue(t.allegiance.isIn(group.getMostSignificantBits(), group.getLeastSignificantBits()), "lost its pack");
        test.assertValueEqual(t.allegiance.kind, CollectiveKind.PACK, "kind");
        test.assertValueEqual(t.allegiance.role, CollectiveRole.FLANKER, "role");
        test.assertValueEqual(t.allegiance.stance, MoraleStance.ROUTED, "stance");
        test.assertValueEqual(t.allegiance.groupLambda, 0.55f, "bond to the group");
        test.assertValueEqual(t.allegiance.baseline, Allegiance.NEWCOMER, "baseline of the bond");
        test.assertValueEqual(t.allegiance.grief, 0.37f, "grief");
        test.assertTrue(t.allegiance.isCommander(commander.getMostSignificantBits(), commander.getLeastSignificantBits()),
                "forgot its commander");
        test.assertTrue(t.allegiance.commanderLost, "forgot that its commander is dead");
        test.assertValueEqual(t.allegiance.lostLambda, 0.65f, "what the commander meant to it");
        test.assertValueEqual(t.escapes.count(), 1, "ways out");
        EscapeMemory.Route was = s.escapes.get(0);
        EscapeMemory.Route is = t.escapes.get(0);
        test.assertTrue(is.world == was.world && is.gateX == was.gateX && is.gateY == was.gateY && is.gateZ == was.gateZ
                && is.safeX == was.safeX && is.safeY == was.safeY && is.safeZ == was.safeZ
                && is.learnedAt == was.learnedAt && is.trust == was.trust && is.blocked == was.blocked, "another way out");

        // A save of v0.5 knows nothing of all this, but everything else is still there
        CompoundTag old = saved.copy();
        CompoundTag fields = old.getCompound(ATTACHMENTS).getCompound(FLUCTLIGHT);
        fields.putInt("schemaVersion", 2);
        fields.remove("social");
        FluctlightState u = Arena.heart(load(a, old));
        FluctlightState fresh = new FluctlightState();
        test.assertFalse(u.allegiance.belongs(), "belongs to a group from nowhere");
        test.assertFalse(u.allegiance.hasCommander(), "follows someone from nowhere");
        test.assertValueEqual(u.allegiance.stance, MoraleStance.HOLDING, "stance from v0.5");
        test.assertValueEqual(u.allegiance.grief, 0.0f, "grief from v0.5");
        test.assertValueEqual(u.escapes.count(), 0, "ways out from v0.5");
        test.assertValueEqual(u.hunger, fresh.hunger, "hunger from v0.5");
        test.assertTrue(u.initialized && u.temperamentInitialized, "a stranger to itself");
        test.assertValueEqual(u.boldness, s.boldness, "boldness from v0.5");
        test.assertValueEqual(u.warmth, s.warmth, "warmth from v0.5");
        test.assertValueEqual(u.getLambda(friend.getMostSignificantBits(), friend.getLeastSignificantBits()), 0.60f, "friend from v0.5");

        // Back in the world, the pack is there again with its first member
        wolf.discard();
        test.assertTrue(a.level.addFreshEntity(copy), "could not come back");
        a.doneWhen(() -> {
            test.assertTrue(t.allegiance.isIn(group.getMostSignificantBits(), group.getLeastSignificantBits()), "left its pack");
            var pack = SocietyDirector.of(a.level).groupOf(t);
            return test.getTick() >= 40L && pack != null && pack.size() == 1;
        }, () -> describe(a, "wolf", copy));
    }

    private static Wolf load(Arena a, CompoundTag tag) {
        Entity e = EntityType.WOLF.create(a.level);
        a.test.assertTrue(e != null, "could not create a wolf");
        e.load(tag);
        return (Wolf) e;
    }
}
