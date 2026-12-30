package com.fluctlight.mc.gametest;

import com.fluctlight.mc.FluctlightConfig;
import com.fluctlight.mc.FluctlightConfig.WarScale;
import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.LegacyNames;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.block.DeprivationBeaconBlock;
import com.fluctlight.mc.block.DeprivationBeaconBlockEntity;
import com.fluctlight.mc.core.FactType;
import com.fluctlight.mc.core.FluctlightState;
import com.fluctlight.mc.core.social.Allegiance;
import com.fluctlight.mc.core.social.CollectiveKind;
import com.fluctlight.mc.core.social.CollectiveRole;
import com.fluctlight.mc.core.social.MoraleStance;
import com.fluctlight.mc.registry.ModBlockEntities;
import com.fluctlight.mc.registry.ModBlocks;
import com.fluctlight.mc.registry.ModCreativeTabs;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.registry.ModSounds;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/** Whatever was saved while the mod was called fluctlight is still there under the name flickermark. */
@GameTestHolder(FluctlightMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FlickermarkMigrationGameTests {
    private static final String ATTACHMENTS = "neoforge:attachments";
    private static final String OLD_STATE = "fluctlight:fluctlight_state";
    private static final String STATE = "flickermark:fluctlight_state";

    private FlickermarkMigrationGameTests() {
    }

    // ---- Registries -----------------------------------------------------------------------------------

    /**
     * @param saved the paths a world of v0.6.5 may contain, written out: renaming a path later must fail here
     */
    private static <T> void answersToOldNames(GameTestHelper test, DeferredRegister<T> register, String... saved) {
        Registry<T> registry = register.getRegistry().get();
        test.assertFalse(register.getEntries().isEmpty(), "nothing in " + registry.key());
        for (DeferredHolder<T, ? extends T> entry : register.getEntries()) {
            test.assertValueEqual(entry.getId().getNamespace(), "flickermark", "namespace of " + entry.getId());
            resolves(test, registry, entry.getId().getPath());
        }
        for (String path : saved) {
            resolves(test, registry, path);
        }
    }

    private static <T> void resolves(GameTestHelper test, Registry<T> registry, String path) {
        ResourceLocation old = ResourceLocation.fromNamespaceAndPath("fluctlight", path);
        ResourceLocation now = ResourceLocation.fromNamespaceAndPath("flickermark", path);
        String what = registry.key().location() + " " + path;
        test.assertTrue(registry.containsKey(now), "missing: " + what);
        test.assertFalse(registry.containsKey(old), "registered twice: " + what);
        T value = registry.get(now);
        test.assertTrue(registry.get(old) == value, "by name: " + what);
        test.assertTrue(registry.get(ResourceKey.create(registry.key(), old)) == value, "by key: " + what);
        test.assertTrue(registry.getHolder(old).orElseThrow().is(now), "holder: " + what);
    }

    @GameTest(template = Arena.TEMPLATE, batch = "migration_names", timeoutTicks = 100)
    public static void everyOldNameLeadsToTheNewOne(GameTestHelper test) {
        Arena a = new Arena(test);
        test.assertValueEqual(FluctlightMod.MOD_ID, "flickermark", "mod id");
        answersToOldNames(test, FluctlightAttachments.ATTACHMENT_TYPES, "fluctlight_state");
        answersToOldNames(test, ModBlocks.BLOCKS, "deprivation_beacon", "anomaly_prism");
        answersToOldNames(test, ModBlockEntities.BLOCK_ENTITIES, "deprivation_beacon", "anomaly_prism");
        answersToOldNames(test, ModEntities.ENTITY_TYPES, "tossed_item");
        answersToOldNames(test, ModItems.ITEMS, "lambda_injector", "fluctlight_goggles", "gnawed_bone", "memory_anchor",
                "dilemma_tether", "deprivation_beacon", "anomaly_prism");
        answersToOldNames(test, ModCreativeTabs.CREATIVE_MODE_TABS, "fluctlight_tab", "fluctlight_lab_tab");
        answersToOldNames(test, ModSounds.SOUNDS, "society.herd.alarm", "society.garrison.rally");
        a.done();
    }

    /** The same through the ways the game itself reads a world. */
    @GameTest(template = Arena.TEMPLATE, batch = "migration_world", timeoutTicks = 100)
    public static void oldBlocksAndItemsLoad(GameTestHelper test) {
        Arena a = new Arena(test);
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "fluctlight:memory_anchor");
        stack.putInt("count", 1);
        ItemStack anchor = ItemStack.parse(a.level.registryAccess(), stack).orElseThrow();
        test.assertTrue(anchor.is(ModItems.MEMORY_ANCHOR.get()), "item: " + anchor);

        BlockState placed = ModBlocks.DEPRIVATION_BEACON.get().defaultBlockState().setValue(DeprivationBeaconBlock.POWER_LEVEL, 2);
        CompoundTag block = (CompoundTag) BlockState.CODEC.encodeStart(NbtOps.INSTANCE, placed).getOrThrow();
        test.assertValueEqual(block.getString("Name"), "flickermark:deprivation_beacon", "name of the block");
        block.putString("Name", "fluctlight:deprivation_beacon");
        test.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE, block).getOrThrow() == placed, "block state");

        CompoundTag entity = new CompoundTag();
        entity.putString("id", "fluctlight:deprivation_beacon");
        test.assertTrue(BlockEntity.loadStatic(BlockPos.ZERO, placed, entity, a.level.registryAccess())
                instanceof DeprivationBeaconBlockEntity, "block entity");

        test.assertTrue(EntityType.byString("fluctlight:tossed_item").orElseThrow() == ModEntities.TOSSED_ITEM.get(), "entity type");
        a.done();
    }

    // ---- Minds ----------------------------------------------------------------------------------------

    private static Wolf load(Arena a, CompoundTag tag) {
        Entity e = EntityType.WOLF.create(a.level);
        a.test.assertTrue(e != null, "could not create a wolf");
        e.load(tag);
        return (Wolf) e;
    }

    @GameTest(template = Arena.TEMPLATE, batch = "migration_minds", timeoutTicks = 100)
    public static void aMindOfSchemaThreeLosesNothing(GameTestHelper test) {
        Arena a = new Arena(test);
        UUID friend = UUID.randomUUID();
        UUID squad = UUID.randomUUID();
        UUID captain = UUID.randomUUID();
        Wolf wolf = a.dummy(EntityType.WOLF, 10.5, 10.5);
        FluctlightState s = Arena.heart(wolf);
        s.initTemperament(0.81f, 0.32f, 0.63f, 0.74f);
        s.recordEpisode(FactType.HEALED_WOUND, 3, "Alice", true);
        s.recordEpisode(FactType.RALLIED, 5, "", true);
        s.hunger = 0.42f;
        s.allegiance.join(squad.getMostSignificantBits(), squad.getLeastSignificantBits(), CollectiveKind.SQUAD, Allegiance.NEWCOMER);
        s.forceSetGroupLambda(0.55f);
        s.allegiance.role = CollectiveRole.VANGUARD;
        s.allegiance.stance = MoraleStance.AVENGING;
        s.allegiance.grief = 0.37f;
        s.allegiance.follow(captain.getMostSignificantBits(), captain.getLeastSignificantBits());
        s.escapes.learn(1, 1.0, 2.0, 3.0, 4.0, 5.0, 6.0, true, 77L);
        s.forceSetLambda(friend.getMostSignificantBits(), friend.getLeastSignificantBits(), 0.10f, 0.60f);

        // As v0.6.5 wrote it: the old name, schema 3, nothing civic
        CompoundTag old = wolf.saveWithoutId(new CompoundTag());
        CompoundTag attachments = old.getCompound(ATTACHMENTS);
        CompoundTag fields = attachments.getCompound(STATE);
        test.assertValueEqual(fields.getInt("schemaVersion"), 4, "schema written now");
        test.assertTrue(fields.contains("civic"), "no civic part in the save");
        fields.putInt("schemaVersion", 3);
        fields.remove("civic");
        attachments.remove(STATE);
        attachments.put(OLD_STATE, fields);

        Wolf migrated = load(a, old);
        FluctlightState t = Arena.heart(migrated);
        assertSameMind(test, s, t, friend, squad, captain);
        test.assertFalse(t.civic.hasHome() || t.civic.hasPatron() || t.civic.hasCommission(0L), "civic ties from nowhere");

        // From now on it is written under the new name only, and what is civic comes back as well
        t.civic.setHome(11L, -12L);
        t.civic.setPatron("flickermark:lumen");
        t.civic.assignCommission(-9L, 24_000L);
        CompoundTag again = migrated.saveWithoutId(new CompoundTag());
        test.assertTrue(again.getCompound(ATTACHMENTS).contains(STATE), "not saved under the new name");
        test.assertFalse(again.getCompound(ATTACHMENTS).contains(OLD_STATE), "still saved under the old name");
        FluctlightState u = Arena.heart(load(a, again));
        assertSameMind(test, s, u, friend, squad, captain);
        test.assertValueEqual(u.civic.homeSiteMost, 11L, "home, first half");
        test.assertValueEqual(u.civic.homeSiteLeast, -12L, "home, second half");
        test.assertValueEqual(u.civic.patronNation, "flickermark:lumen", "patron");
        test.assertValueEqual(u.civic.commissionId, -9L, "commission");
        test.assertValueEqual(u.civic.commissionExpiry, 24_000L, "end of the commission");

        u.allegiance.leave();
        test.assertTrue(u.civic.hasHome() && u.civic.hasPatron(), "left the squad and forgot its home");
        a.done();
    }

    private static void assertSameMind(GameTestHelper test, FluctlightState was, FluctlightState is, UUID friend, UUID squad, UUID captain) {
        test.assertTrue(is != was && is.initialized == was.initialized, "not a copy");
        test.assertValueEqual(is.getLambda(friend.getMostSignificantBits(), friend.getLeastSignificantBits()), 0.60f, "friend");
        test.assertValueEqual(is.baselineTo(friend.getMostSignificantBits(), friend.getLeastSignificantBits()), 0.10f, "baseline");
        test.assertValueEqual(is.count, was.count, "links");
        test.assertTrue(is.temperamentInitialized, "no temperament");
        test.assertValueEqual(is.boldness, 0.81f, "boldness");
        test.assertValueEqual(is.warmth, 0.32f, "warmth");
        test.assertValueEqual(is.curiosityTrait, 0.63f, "curiosity");
        test.assertValueEqual(is.willTrait, 0.74f, "will");
        test.assertValueEqual(is.factCount, 2, "facts");
        test.assertValueEqual(is.lifeRecordCount, 2, "life records");
        test.assertValueEqual(is.factTypes[0], FactType.HEALED_WOUND.id(), "first fact");
        test.assertValueEqual(is.factDays[0], 3, "day of the first fact");
        test.assertValueEqual(is.factSubjects[0], "Alice", "whom the first fact is about");
        test.assertValueEqual(is.factTypes[1], FactType.RALLIED.id(), "second fact");
        test.assertValueEqual(is.hunger, 0.42f, "hunger");
        Allegiance g = is.allegiance;
        test.assertTrue(g.isIn(squad.getMostSignificantBits(), squad.getLeastSignificantBits()), "squad");
        test.assertValueEqual(g.kind, CollectiveKind.SQUAD, "kind");
        test.assertValueEqual(g.role, CollectiveRole.VANGUARD, "role");
        test.assertValueEqual(g.stance, MoraleStance.AVENGING, "stance");
        test.assertValueEqual(g.groupLambda, 0.55f, "bond to the squad");
        test.assertValueEqual(g.grief, 0.37f, "grief");
        test.assertTrue(g.isCommander(captain.getMostSignificantBits(), captain.getLeastSignificantBits()), "captain");
        test.assertValueEqual(is.escapes.count(), 1, "ways out");
        test.assertValueEqual(is.escapes.get(0).safeZ, 6.0, "way out");
    }

    // ---- Config ---------------------------------------------------------------------------------------

    @GameTest(template = Arena.TEMPLATE, batch = "migration_war_scale", timeoutTicks = 100)
    public static void campaignExistsAndSkirmishIsTheDefault(GameTestHelper test) {
        Arena a = new Arena(test);
        test.assertValueEqual(WarScale.values().length, 3, "scales");
        test.assertValueEqual(WarScale.of("campaign"), WarScale.CAMPAIGN, "campaign");
        test.assertValueEqual(WarScale.of("off"), WarScale.OFF, "off");
        test.assertValueEqual(WarScale.of("skirmish"), WarScale.SKIRMISH, "skirmish");
        Object standard = FluctlightConfig.SPEC.getSpec().get("society.warScale") instanceof
                ModConfigSpec.ValueSpec spec ? spec.getDefault() : null;
        test.assertValueEqual(standard, "skirmish", "default");
        a.done();
    }

    @GameTest(template = Arena.TEMPLATE, batch = "migration_config", timeoutTicks = 100)
    public static void anOldConfigIsTakenOverOnce(GameTestHelper test) throws IOException {
        Arena a = new Arena(test);
        // A relative path, as the serverconfig of a world on a dedicated server has
        Path dir = Files.createTempDirectory(Path.of("."), "flickermark-config");
        Path old = dir.resolve("fluctlight-server.toml");
        Path now = dir.resolve("flickermark-server.toml");
        try {
            test.assertFalse(LegacyNames.adoptServerConfig(dir.resolve("missing")), "from a directory that is not there");
            test.assertFalse(LegacyNames.adoptServerConfig(dir) || Files.exists(now), "from nothing");
            Files.writeString(old, "this is = = no config");
            test.assertFalse(LegacyNames.adoptServerConfig(dir) || Files.exists(now), "from a broken file");
            Files.writeString(old, "[society]\nwarScale = \"off\"\n");
            test.assertTrue(LegacyNames.adoptServerConfig(dir), "not taken over");
            CommentedConfig taken = TomlFormat.instance().createParser().parse(Files.readString(now));
            test.assertValueEqual(taken.get("society.warScale"), "off", "setting");
            test.assertTrue(FluctlightConfig.SPEC.isCorrect(taken), "NeoForge would have to correct it");
            Files.writeString(now, "[society]\nwarScale = \"campaign\"\n");
            test.assertFalse(LegacyNames.adoptServerConfig(dir), "taken over twice");
            test.assertTrue(Files.readString(now).contains("campaign"), "newer settings were overwritten");
            test.assertTrue(Files.exists(old), "the old file is gone");
        } finally {
            Files.deleteIfExists(now);
            Files.deleteIfExists(old);
            Files.deleteIfExists(dir);
        }
        a.done();
    }
}
