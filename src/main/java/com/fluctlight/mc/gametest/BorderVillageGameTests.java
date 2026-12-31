package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.core.FluctlightMath;
import com.fluctlight.mc.core.legion.LegionClass;
import com.fluctlight.mc.core.legion.NationId;
import com.fluctlight.mc.core.realm.BannerStage;
import com.fluctlight.mc.core.realm.Forecast;
import com.fluctlight.mc.core.realm.IncidentKind;
import com.fluctlight.mc.core.realm.PolityLinkTable;
import com.fluctlight.mc.core.realm.RealmAtlas;
import com.fluctlight.mc.core.realm.RealmLedger;
import com.fluctlight.mc.core.realm.SettlementMind;
import com.fluctlight.mc.entity.legion.BannerStandEntity;
import com.fluctlight.mc.entity.legion.RetainerEntity;
import com.fluctlight.mc.entity.legion.Stillness;
import com.fluctlight.mc.realm.RealmDirector;
import com.fluctlight.mc.realm.RealmSavedData;
import com.fluctlight.mc.realm.Settlement;
import com.fluctlight.mc.realm.SettlementSavedData;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.society.RealmTreaties;
import com.fluctlight.mc.society.VillageToss;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Villages in a running world: found without a block being touched, and with a banner of their own choosing. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BorderVillageGameTests {
    private static final double MIDDLE = 10.5;
    /** After a new day, everybody has noticed. */
    private static final long NIGHT = 45L;

    private BorderVillageGameTests() {
    }

    // ---- The cast -------------------------------------------------------------------------------------

    private static Arena stage(GameTestHelper test, long timeout) {
        RealmTreaties.ledger().reset();
        Stillness.clearAll();
        Arena a = new Arena(test);
        a.timeout = timeout;
        leave(a);
        return a;
    }

    /** What stands in the book would go on standing there for the tests that come after. */
    private static void leave(Arena a) {
        SettlementSavedData book = book(a);
        for (Settlement s : List.copyOf(book.all())) {
            book.forget(a.level, s.id());
        }
    }

    private static void done(Arena a) {
        leave(a);
        a.done();
    }

    private static SettlementSavedData book(Arena a) {
        return SettlementSavedData.of(a.level);
    }

    private static BlockPos center(Arena a) {
        return BlockPos.containing(a.at(MIDDLE, Arena.GROUND, MIDDLE));
    }

    private static Settlement village(Arena a, NationId nation, float lambda, float will) {
        return book(a).found(a.level, center(a), nation, lambda, will);
    }

    /** The arenas are somewhere else on the map every time, so whether the others are near has to be arranged. */
    private static void neighbor(Arena a, NationId nation) {
        book(a).found(a.level, center(a).offset(400, 0, 0), nation, 0.6f, 0.5f);
    }

    private static Villager villager(Arena a, double x, double z, float boldness, float warmth, float will) {
        Villager v = a.mob(EntityType.VILLAGER, x, z);
        Arena.heart(v).initTemperament(boldness, warmth, 0.2f, will);
        return v;
    }

    private static RetainerEntity soldier(Arena a, LegionClass c, double x, double z) {
        RetainerEntity soldier = a.dummy(ModEntities.typeOf(c), x, z);
        soldier.outfit();
        return soldier;
    }

    private static int command(Arena a, String command) {
        return BannerAndBattleGameTests.run(command, BannerAndBattleGameTests.director(a.level, a.at(MIDDLE, Arena.GROUND, MIDDLE)));
    }

    private static List<BannerStandEntity> masts(Arena a) {
        return a.level.getEntitiesOfClass(BannerStandEntity.class, new AABB(center(a)).inflate(48.0), e -> !e.isRemoved());
    }

    private static List<ItemEntity> lying(Arena a, Item item) {
        return a.level.getEntitiesOfClass(ItemEntity.class, new AABB(center(a)).inflate(24.0), e -> e.isAlive() && e.getItem().is(item));
    }

    private static void nextDay(Arena a) {
        a.level.setDayTime(a.level.getDayTime() + 24_000L);
    }

    private static long count(Settlement s, IncidentKind kind, NationId nation) {
        return s.mind().ledger().entries().stream().filter(e -> e.incident().kind() == kind && e.incident().nation() == nation).count();
    }

    /** All that a heart consists of, as it would be written. */
    private static String heartOf(Arena a, Villager v) {
        return FluctlightAttachments.writeHeart(v.getData(FluctlightAttachments.FLUCTLIGHT), a.level.registryAccess()).toString();
    }

    private static String written(Arena a) {
        return book(a).save(new CompoundTag(), a.level.registryAccess()).toString();
    }

    private static CompoundTag written(Entity e) {
        CompoundTag tag = new CompoundTag();
        e.saveAsPassenger(tag);
        return tag;
    }

    /** One step after the other, each as soon as the one before is over. */
    private static final class Script {
        private final Arena a;
        private long next = 1L;

        Script(Arena a) {
            this.a = a;
        }

        Script then(long after, Runnable step) {
            next += after;
            a.test.runAtTickTime(next, step);
            return this;
        }
    }

    // ---- 1: Found, and not forgotten ------------------------------------------------------------------

    private static Map<BlockPos, BlockState> blocks(Arena a) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        BlockPos.betweenClosedStream(a.test.getBounds().inflate(3.0)).forEach(p -> out.put(p.immutable(), a.level.getBlockState(p)));
        return out;
    }

    /**
     * Three who meet at a bell are a village. It stays one when they are gone, when the world is written and read, and
     * when nobody is there for days; and not a single block is any different.
     */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_found", timeoutTicks = 900)
    public static void villageIsFoundAndKeepsItselfWithoutTouchingABlock(GameTestHelper test) {
        Arena a = stage(test, 900L);
        BlockPos bell = center(a);
        a.level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
        List<Villager> people = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Villager v = a.dummy(EntityType.VILLAGER, 7.5 + 3.0 * i, 6.5);
            if (i < 2) {
                v.getBrain().setMemory(MemoryModuleType.MEETING_POINT, GlobalPos.of(a.level.dimension(), bell));
            }
            people.add(v);
        }
        Map<BlockPos, BlockState> before = blocks(a);
        String[] kept = new String[2];
        int[] day = new int[1];
        new Script(a).then(130L, () -> {
            test.assertTrue(book(a).all().isEmpty(), "two are no village yet");
            people.get(2).getBrain().setMemory(MemoryModuleType.MEETING_POINT, GlobalPos.of(a.level.dimension(), bell));
        }).then(130L, () -> {
            test.assertValueEqual(book(a).all().size(), 1, "villages found");
            Settlement s = book(a).all().iterator().next();
            test.assertValueEqual(s.center(), bell, "middle of the village");
            test.assertValueEqual(s.id(), RealmAtlas.settlementId(a.level.getSeed(), bell.getX(), bell.getY(), bell.getZ()), "id");
            test.assertValueEqual(masts(a).size(), 1, "masts");
            test.assertTrue(masts(a).getFirst().settlement() == s.id(), "a mast of somebody else");
            test.assertTrue(people.stream().allMatch(v -> Arena.heart(v).civic.homeSiteMost == s.id()), "somebody does not live here");
            RealmDirector.witness(book(a), s, IncidentKind.AID, NationId.ORDVARG, null, 77L);
            kept[0] = s.mind().toString();
            kept[1] = written(a);
            people.forEach(Entity::discard);
        }).then(260L, () -> {
            // Longer than any herd or band would be remembered
            Settlement s = book(a).all().iterator().next();
            test.assertValueEqual(s.mind().toString(), kept[0], "a village without people");
            SettlementSavedData read = SettlementSavedData.load(book(a).save(new CompoundTag(), a.level.registryAccess()), a.level.registryAccess());
            test.assertValueEqual(read.get(s.id()).mind().toString(), kept[0], "read back");
            test.assertValueEqual(read.save(new CompoundTag(), a.level.registryAccess()).toString(), written(a), "written again");
            test.assertValueEqual(written(a), kept[1], "what the book says");
            test.assertValueEqual(RealmSavedData.of(a.level).surveyed(bell), RealmAtlas.SHIRES_IN_MARCH, "shires looked at");
            FluctlightMod.LOGGER.info("Slowest tick of looking at a march: {} microseconds", RealmDirector.slowestSurveyNanos(a.level) / 1000L);
            day[0] = s.mind().day();
            // Everybody leaves, and three days go by without them
            for (ServerPlayer p : List.copyOf(a.level.players())) {
                a.level.removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            }
        }).then(10L, () -> a.level.setDayTime(a.level.getDayTime() + 72_000L)).then(10L, a::addOnlooker).then(60L, () -> {
            Settlement s = book(a).all().iterator().next();
            test.assertValueEqual(s.mind().day(), day[0], "days on which nobody was there");
            nextDay(a);
        }).then(NIGHT, () -> {
            Settlement s = book(a).all().iterator().next();
            test.assertValueEqual(s.mind().day(), day[0] + 1, "the first day after that");
            test.assertValueEqual(book(a).all().size(), 1, "villages");
            test.assertValueEqual(masts(a).size(), 1, "masts at the end");
            blocks(a).forEach((p, state) -> test.assertTrue(before.get(p) == state, "a block has changed at " + p + ": " + state));
            done(a);
        });
    }

    // ---- 2: The mast ----------------------------------------------------------------------------------

    private static void onlyMast(Arena a, Settlement s, String when) {
        List<BannerStandEntity> masts = masts(a);
        a.test.assertTrue(masts.size() == 1 && masts.getFirst().getUUID().equals(s.stand()) && masts.getFirst().count() == s.standCount(),
                when + ": " + masts.size() + " masts, the book knows number " + s.standCount());
    }

    /** From the top of the mast to a bare one, a dawn at a time, and with one mast however often the chunk comes and goes. */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_mast", timeoutTicks = 1200)
    public static void bannerComesDownInFourStagesOnTheOnlyMast(GameTestHelper test) {
        Arena a = stage(test, 1200L);
        Settlement s = village(a, NationId.CANDELIS, 0.6f, 0.55f);
        neighbor(a, NationId.ORDVARG);
        CompoundTag[] page = new CompoundTag[1];
        UUID[] first = new UUID[1];
        List<BannerStage> seen = new ArrayList<>();
        Script script = new Script(a).then(NIGHT, () -> {
            onlyMast(a, s, "at first");
            test.assertTrue(masts(a).getFirst().stage() == BannerStage.HOLD && masts(a).getFirst().nation() == NationId.CANDELIS, "not at full mast");
            // The chunk goes, and comes back as it was written
            BannerStandEntity mast = masts(a).getFirst();
            first[0] = mast.getUUID();
            page[0] = written(mast);
            mast.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            test.assertTrue(a.level.addFreshEntity(EntityType.loadEntityRecursive(page[0], a.level, e -> e)), "not let back in");
        }).then(NIGHT, () -> {
            onlyMast(a, s, "after it was away");
            test.assertTrue(s.stand().equals(first[0]) && s.standCount() == 1, "put up a second one");
            // Somebody with power over everything takes it away. The village puts up another, and an old page turns up
            masts(a).getFirst().kill();
        }).then(NIGHT, () -> {
            onlyMast(a, s, "after it was gone");
            test.assertTrue(!s.stand().equals(first[0]) && s.standCount() == 2, "still the old one");
            a.level.addFreshEntity(EntityType.loadEntityRecursive(page[0], a.level, e -> e));
        }).then(5L, () -> {
            onlyMast(a, s, "after an old page has turned up");
            CompoundTag copy = written(masts(a).getFirst());
            copy.putUUID("UUID", UUID.randomUUID());
            a.level.addFreshEntity(EntityType.loadEntityRecursive(copy, a.level, e -> e));
        }).then(5L, () -> {
            onlyMast(a, s, "after a copy has turned up");
            test.assertTrue(command(a, "fmark village defect ordvarg prepare") == 1, "the director is not heard");
        });
        for (int i = 0; i < 9; i++) {
            script.then(5L, () -> nextDay(a)).then(NIGHT, () -> {
                onlyMast(a, s, "on day " + s.mind().day());
                BannerStandEntity mast = masts(a).getFirst();
                test.assertTrue(mast.stage() == s.mind().stage() && mast.nation() == s.mind().sovereign(), "the mast shows something else");
                if (seen.isEmpty() || !seen.contains(BannerStage.RELEASE)) {
                    seen.add(mast.stage());
                } else if (mast.nation() != NationId.NONE) {
                    test.assertTrue(mast.nation() == NationId.ORDVARG && mast.stage() == BannerStage.HOLD, "raised " + mast.nation());
                }
            });
        }
        script.then(5L, () -> {
            List<BannerStage> order = seen.stream().distinct().toList();
            test.assertValueEqual(order, List.of(BannerStage.HOLD, BannerStage.HESITATE, BannerStage.AVERT, BannerStage.RELEASE), "stages " + seen);
            test.assertTrue(seen.stream().filter(x -> x == BannerStage.AVERT).count() >= 2, "no two days of warning: " + seen);
            test.assertValueEqual(s.mind().sovereign(), NationId.ORDVARG, "banner at the end");
            onlyMast(a, s, "at the end");
            // Taken, but not won
            RealmLedger.occupy(s.mind(), NationId.CANDELIS);
        }).then(NIGHT, () -> {
            BannerStandEntity mast = masts(a).getFirst();
            test.assertTrue(mast.isOccupied() && mast.nation() == NationId.ORDVARG && mast.controller() == NationId.CANDELIS, "nobody sees that it is occupied");
            done(a);
        });
    }

    // ---- 3: Looking ahead -----------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "border_village_preview", timeoutTicks = 1400)
    public static void previewTellsTheDayAndChangesNothing(GameTestHelper test) {
        Arena a = stage(test, 1400L);
        Settlement s = village(a, NationId.CANDELIS, 0.55f, 0.80f);
        neighbor(a, NationId.ORDVARG);
        int[] told = new int[2];
        Forecast[] forecast = new Forecast[1];
        List<BannerStage> lived = new ArrayList<>();
        int[] nights = new int[1];
        Script script = new Script(a).then(NIGHT, () -> {
            String mind = s.mind().toString();
            String book = written(a);
            for (String door : new String[]{"cause", "prepare", "force"}) {
                told[0] = command(a, "fmark village defect ordvarg " + door + " preview");
                test.assertTrue(told[0] >= 0, "no answer for " + door);
                test.assertValueEqual(s.mind().toString(), mind, "mind after a look through " + door);
                test.assertValueEqual(written(a), book, "book after a look through " + door);
                told[1] = door.equals("prepare") ? told[0] : told[1];
            }
            forecast[0] = RealmLedger.preview(s.mind(), RealmLedger.Door.PREPARE, NationId.ORDVARG, RealmDirector.outlook(a.level, s));
            test.assertTrue(told[1] > 3 && told[1] == forecast[0].raiseIn(), "told " + told[1] + ", expected " + forecast[0]);
            test.assertValueEqual(command(a, "fmark village defect ordvarg prepare"), 1, "the real thing");
        });
        for (int i = 0; i < RealmLedger.HORIZON; i++) {
            script.then(5L, () -> {
                if (nights[0] >= 0) {
                    nextDay(a);
                }
            }).then(NIGHT, () -> {
                if (nights[0] < 0) {
                    return;
                }
                nights[0]++;
                lived.add(s.mind().stage());
                if (s.mind().sovereign() == NationId.ORDVARG) {
                    test.assertValueEqual(nights[0], told[1], "dawns until the banner is up");
                    test.assertValueEqual(lived, forecast[0].steps().stream().map(Forecast.Step::stage).toList(), "what every dawn looked like");
                    test.assertValueEqual(lived.indexOf(BannerStage.AVERT) + 1, forecast[0].avertIn(), "dawns until half-mast");
                    test.assertValueEqual(lived.indexOf(BannerStage.RELEASE) + 1, forecast[0].releaseIn(), "dawns until the bare mast");
                    nights[0] = -1;
                    done(a);
                }
            });
        }
        script.then(5L, () -> test.assertTrue(nights[0] < 0, "no banner after " + lived));
    }

    // ---- 4: Those who do not agree --------------------------------------------------------------------

    /** The banner is another one by decree. No heart is; and three of them do not go along. */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_dissent", timeoutTicks = 700)
    public static void decreeFreezesTheVillageAndLeavesHeartsAlone(GameTestHelper test) {
        Arena a = stage(test, 700L);
        test.setDayTime(1000);
        Settlement s = village(a, NationId.CANDELIS, 0.7f, 0.5f);
        List<Villager> people = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            // The last of them has no will of its own, and one more would be too many
            Villager v = villager(a, 4.5 + 3.0 * i, 6.5, 0.2f, 0.5f, i == 4 ? 0.1f : 0.65f + 0.05f * i);
            v.setNoAi(true);
            people.add(v);
        }
        Villager loyal = people.get(3);
        ChunkPos outside = new ChunkPos(s.center().offset(88, 0, 0));
        RetainerEntity old = soldier(a, LegionClass.VIGIL_SHIELD, 13.5, 11.5);
        Arena.inject(loyal, old, 0.8f);
        Arena.heart(loyal).forceSetLambda(PolityLinkTable.nationMost(), PolityLinkTable.nationLeast(NationId.CANDELIS), 0.0f, 0.9f);
        new Script(a).then(NIGHT, () -> {
            List<String> before = people.stream().map(v -> heartOf(a, v)).toList();
            int facts = s.mind().lifeRecords();
            test.assertValueEqual(command(a, "fmark village defect ordvarg force"), 1, "the decree");
            test.assertValueEqual(s.mind().rewardFreeze(), (int) FluctlightMath.REWARD_FREEZE_TICKS, "freeze of the village");
            test.assertValueEqual(s.mind().rewardFreeze(), 20, "freeze of the village in ticks");
            test.assertTrue(s.mind().sovereign() == NationId.ORDVARG && s.mind().controller() == NationId.ORDVARG, "not carried out");
            test.assertValueEqual(people.stream().map(v -> heartOf(a, v)).toList(), before, "hearts after the decree");
            test.assertValueEqual(s.mind().lifeRecords(), facts, "invented memories");
            test.assertValueEqual(command(a, "fmark village defect ordvarg force"), -1, "a second time");
        }).then(NIGHT, () -> {
            SettlementMind mind = s.mind();
            test.assertValueEqual(mind.rewardFreeze(), 0, "freeze after a second");
            test.assertValueEqual(mind.dissenters().size(), SettlementMind.MAX_DISSENTERS, "dissenters");
            test.assertTrue(mind.dissenters().getFirst().least() == loyal.getUUID().getLeastSignificantBits(), "the most loyal one is not among them");
            test.assertTrue(mind.dissenters().stream().noneMatch(d -> d.least() == people.get(4).getUUID().getLeastSignificantBits()), "somebody without a will of its own");
            test.assertTrue(Arena.lambda(loyal, old) > 0.7f, "has forgotten a friend");
            // One of the old ones comes by, hurt; nobody is looking
            old.setHealth(60.0f);
            loyal.getInventory().addItem(new ItemStack(Items.BREAD));
        }).then(60L, () -> {
            test.assertTrue(old.getHealth() > 60.0f, "nobody has left any bread");
            test.assertValueEqual(loyal.getInventory().countItem(Items.BREAD), 0, "bread kept");
            test.assertValueEqual(old.hemStitchColor(), s.mind().stitchColor(), "yarn at the hem");
            // And now one of the new ones, right in front of it
            old.discard();
            RetainerEntity present = soldier(a, LegionClass.OBSIDIAN_VANGUARD, 13.5, 10.5);
            test.assertTrue(present.nation() == NationId.ORDVARG, "wrong army");
            loyal.setYRot(0.0f);
            loyal.setYBodyRot(0.0f);
            loyal.getInventory().addItem(new ItemStack(Items.BREAD));
            present.setHealth(60.0f);
        }).then(NIGHT, () -> {
            float yaw = Math.abs(Mth.wrapDegrees(loyal.getYRot()));
            test.assertTrue(yaw > 120.0f, "looks at the new ones: " + loyal.getYRot());
            test.assertValueEqual(loyal.getInventory().countItem(Items.BREAD), 1, "bread for the new ones");
            // The bold ones do not stay
            loyal.setNoAi(false);
            loyal.getBrain().setMemory(MemoryModuleType.MEETING_POINT, GlobalPos.of(a.level.dimension(), s.center()));
            Arena.heart(loyal).boldness = 0.95f;
            test.setDayTime(14_000);
            a.level.setChunkForced(outside.x, outside.z, true);
        }).then(30L, () -> {
            test.assertFalse(loyal.getBrain().hasMemoryValue(MemoryModuleType.MEETING_POINT), "still has a place to meet");
            loyal.setNoAi(true);
            loyal.moveTo(outside.getMiddleBlockX(), s.center().getY() + 20.0, outside.getMiddleBlockZ());
        }).then(15L, () -> {
            a.level.setChunkForced(outside.x, outside.z, false);
            test.assertTrue(s.mind().dissenters().getFirst().departed(), "has left, and nobody has noticed");
            test.assertFalse(Arena.heart(loyal).civic.hasHome(), "still lives here");
            loyal.discard();
            done(a);
        });
    }

    // ---- 5: Letters and folded cloth ------------------------------------------------------------------

    private static InteractionResult hand(ServerPlayer player, ItemStack stack, RetainerEntity to) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return player.interactOn(to, InteractionHand.MAIN_HAND);
    }

    private static ItemStack pick(Arena a, Item item) {
        List<ItemEntity> lying = lying(a, item);
        a.test.assertTrue(lying.size() == 1 && lying.getFirst().getItem().getCount() == 1, lying.size() + " of " + item);
        ItemStack stack = lying.getFirst().getItem().copy();
        lying.getFirst().discard();
        return stack;
    }

    /** What is handed over is gone, a copy is only paper, and the village knows about it exactly once. */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_letters", timeoutTicks = 700)
    public static void letterAndFoldedBannerAreDeliveredOnce(GameTestHelper test) {
        Arena a = stage(test, 700L);
        Settlement s = village(a, NationId.CANDELIS, 0.5f, 0.5f);
        ServerPlayer player = a.level.players().getFirst();
        RetainerEntity white = soldier(a, LegionClass.VIGIL_SHIELD, 5.5, 5.5);
        RetainerEntity black = soldier(a, LegionClass.OBSIDIAN_VANGUARD, 15.5, 15.5);
        ItemStack[] paper = new ItemStack[2];
        new Script(a).then(NIGHT, () -> {
            // To the homeland
            test.assertValueEqual(command(a, "fmark village writ"), 1, "letters");
            paper[0] = pick(a, ModItems.RELIEF_WRIT.get());
            ItemStack copy = paper[0].copy();
            float before = s.mind().links().lambda(NationId.CANDELIS);
            hand(player, paper[0], white);
            test.assertTrue(player.getMainHandItem().isEmpty(), "the letter is still there");
            test.assertValueEqual(count(s, IncidentKind.HEARD, NationId.CANDELIS), 1L, "letters heard");
            test.assertValueEqual(count(s, IncidentKind.AID, NationId.CANDELIS), 1L, "help that has come");
            test.assertTrue(s.mind().links().lambda(NationId.CANDELIS) > before && s.mind().call() == null, "it made no difference");
            for (RetainerEntity reader : new RetainerEntity[]{white, black}) {
                hand(player, copy, reader);
                test.assertValueEqual(player.getMainHandItem().getCount(), 1, "a copy was taken");
            }
            test.assertValueEqual(s.mind().ledger().entries().size(), 2, "told twice");
            // To the others
            test.assertValueEqual(command(a, "fmark village writ"), 1, "a second letter");
            player.setGameMode(GameType.SURVIVAL);
            hand(player, pick(a, ModItems.RELIEF_WRIT.get()), black);
            player.setGameMode(GameType.CREATIVE);
            test.assertTrue(player.getMainHandItem().isEmpty(), "the second letter is still there");
            test.assertValueEqual(count(s, IncidentKind.HEARD, NationId.ORDVARG), 1L, "letters heard by the others");
            test.assertTrue(s.mind().links().lambda(NationId.ORDVARG) > 0.0f, "strangers as before");
            test.assertTrue(s.mind().sovereign() == NationId.CANDELIS, "a letter alone changes no banner");
            // A promise nobody keeps
            test.assertValueEqual(command(a, "fmark village writ"), 1, "a third letter");
            pick(a, ModItems.RELIEF_WRIT.get());
            RealmLedger.prepare(s.mind(), NationId.ORDVARG, RealmLedger.PREPARED_DAYS);
            int guard = 0;
            while (s.mind().sovereign() == NationId.CANDELIS && guard++ < RealmLedger.HORIZON) {
                RealmLedger.dawn(s.mind(), RealmDirector.outlook(a.level, s));
            }
            test.assertTrue(s.mind().folded() != null && s.mind().folded().due(), "it did not let go");
        }).then(NIGHT, () -> {
            paper[1] = pick(a, ModItems.FOLDED_BANNER.get());
            test.assertTrue(s.mind().fear(NationId.CANDELIS) > 0.0f, "is not afraid of those it has left");
        }).then(NIGHT, () -> {
            test.assertTrue(lying(a, ModItems.FOLDED_BANNER.get()).isEmpty(), "a second banner");
            ItemStack copy = paper[1].copy();
            hand(player, paper[1], black);
            test.assertValueEqual(player.getMainHandItem().getCount(), 1, "taken by those it does not belong to");
            hand(player, paper[1], white);
            test.assertTrue(player.getMainHandItem().isEmpty(), "the banner is still there");
            test.assertValueEqual(count(s, IncidentKind.BANNER_RETURNED, NationId.CANDELIS), 1L, "banners returned");
            test.assertValueEqual(s.mind().fear(NationId.CANDELIS), 0.0f, "fear after that");
            hand(player, copy, white);
            test.assertValueEqual(player.getMainHandItem().getCount(), 1, "a copy of the banner was taken");
            test.assertValueEqual(count(s, IncidentKind.BANNER_RETURNED, NationId.CANDELIS), 1L, "banners returned twice");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            // What the director writes down is an incident like any other, once a day
            test.assertValueEqual(command(a, "fmark village incident food ordvarg"), 1, "an incident");
            test.assertValueEqual(command(a, "fmark village incident food ordvarg"), -1, "the same one again");
            test.assertValueEqual(command(a, "fmark nation list"), 2, "nations");
            test.assertValueEqual(command(a, "fmark nation info " + s.mind().sovereign().key()), s.mind().sovereign() == NationId.NONE ? -1 : 1, "villages under this banner");
            test.assertValueEqual(command(a, "fmark village info"), 1, "what can be said about the village");
            done(a);
        });
    }

    // ---- 6: One stitch --------------------------------------------------------------------------------

    /** Bread from a villager, or a fight for one of them: the cloak is mended, and stays mended. */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_stitch", timeoutTicks = 500)
    public static void stitchAtTheHemOutlastsEveryBanner(GameTestHelper test) {
        Arena a = stage(test, 500L);
        test.setDayTime(1000);
        Settlement s = village(a, NationId.CANDELIS, 0.6f, 0.5f);
        Villager nurse = villager(a, 4.5, 4.5, 0.5f, 0.9f, 0.3f);
        nurse.setNoAi(true);
        RetainerEntity fed = soldier(a, LegionClass.VIGIL_SHIELD, 6.5, 4.5);
        RetainerEntity defender = soldier(a, LegionClass.BELL_ARCHER, 12.5, 12.5);
        RetainerEntity other = soldier(a, LegionClass.OBSIDIAN_VANGUARD, 4.5, 16.5);
        int[] color = new int[1];
        new Script(a).then(NIGHT, () -> {
            color[0] = s.mind().stitchColor();
            test.assertTrue(color[0] != 0 && fed.hemStitchColor() == 0 && defender.hemStitchColor() == 0, "mended before anything has happened");
            nurse.getInventory().addItem(new ItemStack(Items.BREAD, 6));
            fed.setHealth(100.0f);
            other.setHealth(100.0f);
            long now = a.level.getGameTime();
            test.assertFalse(VillageToss.feed(a.level, nurse, other, now), "feeds the soldiers of the others");
            test.assertTrue(VillageToss.feed(a.level, nurse, fed, now), "does not feed its own");
            test.assertValueEqual(fed.hemStitchColor(), color[0], "yarn after a meal");
            test.assertValueEqual(fed.hemOrigin(), s.id(), "the village it is from");
            // Somebody comes for the villagers
            Zombie zombie = a.dummy(EntityType.ZOMBIE, 10.5, 10.5);
            zombie.setHealth(10.0f);
            Arena.strike(nurse, zombie, 1.0f);
            Arena.strike(zombie, defender, 100.0f);
            test.assertFalse(zombie.isAlive(), "the zombie is still there");
            test.assertValueEqual(defender.hemStitchColor(), color[0], "yarn after a fight");
            test.assertValueEqual(count(s, IncidentKind.AID, NationId.CANDELIS), 1L, "what the village knows about it");
            // Everything that can change, does
            test.assertValueEqual(command(a, "fmark village defect ordvarg force"), 1, "another banner");
            for (RetainerEntity soldier : List.of(fed, defender)) {
                soldier.setNation(NationId.ORDVARG);
                soldier.mendHem(12345L);
                test.assertValueEqual(soldier.hemStitchColor(), color[0], "yarn under another banner");
            }
            CompoundTag page = written(fed);
            fed.discard();
            Entity back = EntityType.loadEntityRecursive(page, a.level, e -> e);
            test.assertTrue(back instanceof RetainerEntity r && r.hemStitchColor() == color[0] && r.hemOrigin() == s.id() && r.nation() == NationId.ORDVARG, "lost on the way through the world");
            a.level.addFreshEntity(back);
        }).then(NIGHT, () -> {
            test.assertValueEqual(defender.hemStitchColor(), color[0], "yarn a while later");
            book(a).forget(a.level, s.id());
            test.assertValueEqual(defender.hemStitchColor(), color[0], "yarn of a village that is no more");
            done(a);
        });
    }

    // ---- 7: Without a screen --------------------------------------------------------------------------

    /** Those that are only ever loaded where there is a screen: everything in the client package, and what calls it. */
    private static boolean isForTheScreen(String name) {
        return name.startsWith("com.fluctlight.mc.client.") || name.equals("com.fluctlight.mc.network.FluctlightNetworking$ClientDispatch");
    }

    /** On a server without a screen, no class that runs there so much as mentions one. */
    @GameTest(template = Arena.TEMPLATE, batch = "border_village_server", timeoutTicks = 100)
    public static void nothingOnTheServerKnowsTheScreen(GameTestHelper test) throws IOException {
        Arena a = stage(test, 100L);
        test.assertTrue(FMLEnvironment.dist == Dist.DEDICATED_SERVER, "this is not a server");
        int read = 0;
        List<String> guilty = new ArrayList<>();
        for (var data : ModList.get().getModFileById(FluctlightMod.MOD_ID).getFile().getScanResult().getClasses()) {
            String name = data.clazz().getClassName();
            if (isForTheScreen(name) || name.startsWith("com.fluctlight.mc.gametest.")) {
                continue;
            }
            try (InputStream in = FluctlightMod.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
                test.assertTrue(in != null, "cannot read " + name);
                String text = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
                read++;
                if (text.contains("net/minecraft/client/") || text.contains("com/fluctlight/mc/client/")) {
                    guilty.add(name);
                }
            }
        }
        test.assertTrue(read > 100, "read only " + read);
        test.assertTrue(guilty.isEmpty(), "these mention the client: " + guilty);
        done(a);
    }
}
