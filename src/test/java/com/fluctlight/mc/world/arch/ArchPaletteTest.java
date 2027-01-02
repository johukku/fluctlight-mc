package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.Fixture;
import com.fluctlight.mc.core.arch.FixtureKind;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import com.fluctlight.mc.core.arch.survival.CompactBlackGatehouse;
import com.fluctlight.mc.core.arch.survival.CompactWhiteGatehouse;
import com.fluctlight.mc.core.arch.survival.DenseTownBlock;
import com.fluctlight.mc.core.arch.survival.SurvivalBorderSlice;
import com.fluctlight.mc.core.arch.survival.TwoTierStoneBridge;
import com.fluctlight.mc.core.arch.survival.Works;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The stones are real, and none of them is one the world eats holes into. */
class ArchPaletteTest {
    /** What ores, caves, lakes or the surface of the world replace, and what falls down by itself. */
    private static final Set<String> FORBIDDEN = Set.of("stone", "granite", "diorite", "andesite", "deepslate", "tuff", "dirt", "coarse_dirt", "grass_block",
            "gravel", "sand", "red_sand", "clay", "netherrack", "basalt", "blackstone", "end_stone", "moss_block", "mud", "sandstone", "snow_block", "packed_ice");

    @BeforeAll
    static void wake() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // no mods, but the game asks for the list
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** Our own block is not registered where no mod is loaded: for it the name has to do. */
    private static final String GILT = "flickermark:gilt_stone";

    private static boolean isOurs(BlockRole role, BlockShape shape, ArchStyle style) {
        return StoneTable.state(Cell.of(role, shape, style)).startsWith(GILT);
    }

    private static BlockState parse(String state) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), state, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new AssertionError(state, e);
        }
    }

    private static boolean fits(BlockRole role, BlockShape shape, ArchStyle style) {
        boolean thin = shape == BlockShape.THIN_X || shape == BlockShape.THIN_Z;
        boolean grained = shape == BlockShape.AXIS_X || shape == BlockShape.AXIS_Y || shape == BlockShape.AXIS_Z;
        boolean log = List.of("_log", "_wood", "basalt").stream().anyMatch(end -> StoneTable.state(Cell.of(role, style)).endsWith(end));
        return role != BlockRole.NONE && (!thin || role == BlockRole.BARS) && (role != BlockRole.BARS || thin) && (!grained || log) && (role != BlockRole.ROD || shape == BlockShape.FULL);
    }

    private static String name(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
    }

    @Test
    void everyRoleInEveryShapeIsABlockOfTheGame() {
        for (ArchStyle style : ArchStyle.values()) {
            for (BlockRole role : BlockRole.values()) {
                for (BlockShape shape : BlockShape.values()) {
                    if (!fits(role, shape, style) || isOurs(role, shape, style)) {
                        continue;
                    }
                    BlockState state = ArchPalette.stateOf(role, shape, style);
                    assertNotNull(state);
                    // Turf is turf: it lies on the land, and nobody builds with it
                    assertFalse(role != BlockRole.TURF && FORBIDDEN.contains(name(state)), role + " of " + style + " is " + state);
                }
            }
        }
        assertNull(ArchPalette.stateOf(Cell.NONE));
        assertTrue(ArchPalette.stateOf(Cell.CLEAR).isAir());
        assertSame(Blocks.WATER, ArchPalette.stateOf(BlockRole.WATER, BlockShape.FULL, ArchStyle.CANDELIS).getBlock());
    }

    /** A wall is made of whole blocks, a lamp gives light, and a horse does not fall through a grating. */
    @Test
    void stonesDoWhatTheirRoleSays() {
        for (ArchStyle style : ArchStyle.values()) {
            for (BlockRole role : BlockRole.values()) {
                if (role.kind() != BlockRole.Kind.STONE && role.kind() != BlockRole.Kind.PAVING || isOurs(role, BlockShape.FULL, style)) {
                    continue;
                }
                BlockState state = ArchPalette.stateOf(role, BlockShape.FULL, style);
                assertTrue(state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), role + " of " + style + " is " + state);
                assertEquals(role == BlockRole.LAMP, state.getLightEmission() == 15, role + " of " + style + " is " + state);
            }
        }
    }

    /** Somebody who sees nothing but the stone still knows whose wall it is. */
    @Test
    void theNationsShareNoWallStone() {
        Set<String> white = new HashSet<>();
        Set<String> black = new HashSet<>();
        for (BlockRole role : List.of(BlockRole.PLINTH, BlockRole.ASHLAR, BlockRole.BELT, BlockRole.TRIM, BlockRole.RECESS, BlockRole.PARAPET, BlockRole.ROOF, BlockRole.ACCENT, BlockRole.LAMP,
                BlockRole.GLASS, BlockRole.GLASS_MARK, BlockRole.CLOTH, BlockRole.CLOTH_MARK, BlockRole.CLOTH_DEEP)) {
            white.add(StoneTable.of(role, ArchStyle.CANDELIS).full());
            black.add(StoneTable.of(role, ArchStyle.ORDVARG).full());
        }
        white.retainAll(black);
        assertEquals(Set.of(), white);
    }

    @Test
    void nothingForbiddenStandsInAnyOfTheBuildings() {
        List<ArchBlueprint> plans = new ArrayList<>(MonumentalKit.all());
        survival().forEach(w -> plans.add(w.plan()));
        for (ArchBlueprint plan : plans) {
            ArchGrid grid = ArchGrid.build(plan);
            Set<Integer> cells = new HashSet<>();
            Box b = plan.bounds();
            for (int x = b.x0(); x < b.x1(); x++) {
                for (int z = b.z0(); z < b.z1(); z++) {
                    for (int y = b.y0(); y < b.y1(); y++) {
                        cells.add(grid.cell(x, y, z));
                    }
                }
            }
            cells.remove((int) Cell.NONE);
            cells.removeIf(cell -> StoneTable.state(cell).startsWith(GILT));
            cells.removeIf(cell -> Cell.role(cell) == BlockRole.TURF); // turf lies on the land, where land is
            for (int cell : cells) {
                assertFalse(StoneTable.state(cell).startsWith("gold_block"), "nobody gets rich by taking a gate apart");
                assertFalse(FORBIDDEN.contains(name(ArchPalette.stateOf(cell))), plan.name() + " has " + ArchPalette.stateOf(cell));
            }
        }
    }

    private static List<Works> survival() {
        return List.of(DenseTownBlock.draw(), TwoTierStoneBridge.draw(), CompactWhiteGatehouse.draw(), CompactBlackGatehouse.draw(), SurvivalBorderSlice.draw());
    }

    /** Where people live every day, nothing is there only to be looked at, to be looted or to burn the house down. */
    @Test
    void nobodyGetsRichInASurvivalTown() {
        Set<String> never = Set.of("lava", "lava_cauldron", "fire", "iron_block", "gold_block", "diamond_block", "emerald_block", "netherite_block", "lapis_block", "copper_block", "raw_iron_block",
                "raw_gold_block", "raw_copper_block", "tnt", "chest", "spawner");
        for (Works works : survival()) {
            int beds = 0;
            int bells = 0;
            for (Fixture f : works.plan().fixtures()) {
                for (FixtureTable.Piece piece : FixtureTable.of(f)) {
                    String name = name(parse(piece.state()));
                    assertFalse(never.contains(name) || FORBIDDEN.contains(name), works.plan().name() + " has " + name);
                    assertFalse(name.contains("armor_stand") || name.contains("item_frame"), name);
                    beds += name.endsWith("_bed") ? 1 : 0;
                    bells += name.equals("bell") ? 1 : 0;
                }
            }
            assertEquals(2 * works.beds().size(), beds, "halves of beds");
            assertTrue(works.beds().size() <= DenseTownBlock.MOST_BEDS);
            assertEquals(works.bell() == null ? 0 : 1, bells, works.plan().name());
        }
    }

    /** Whatever a fixture is made of exists, and none of it costs the game an entity or the builder a fortune. */
    @Test
    void everyFixtureIsMadeOfRealBlocks() {
        Set<String> banned = Set.of("lava", "iron_block", "gold_block", "diamond_block", "emerald_block", "netherite_block", "lapis_block", "copper_block");
        for (FixtureKind kind : FixtureKind.values()) {
            for (ArchBlueprint.Side side : ArchBlueprint.Side.values()) {
                for (int tint = Fixture.PLAIN; tint < 16; tint++) {
                    for (FixtureTable.Piece piece : FixtureTable.of(new Fixture(kind, 0, 0, 0, side, tint))) {
                        BlockState state = parse(piece.state());
                        assertFalse(banned.contains(name(state)), kind + " is " + state);
                        assertEquals(kind == FixtureKind.BELL, state.is(Blocks.BELL), kind + " is " + state);
                        assertEquals(kind == FixtureKind.BED, state.getBlock() instanceof BedBlock, kind + " is " + state);
                    }
                }
            }
        }
    }

    /** One such file in the jar, and every old world of every player gets another ground under its feet. */
    @Test
    void theOverworldIsNeverReplaced() throws IOException {
        for (Path root : List.of(Path.of("src/main/resources"), Path.of("src/generated/resources"), Path.of("src/main/templates"))) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(root)) {
                List<String> found = walk.map(p -> root.relativize(p).toString().replace('\\', '/'))
                        .filter(p -> p.matches("(.*/)?data/minecraft/(dimension|dimension_type|worldgen)/.*")).filter(p -> p.endsWith(".json")).toList();
                assertEquals(List.of(), found);
            }
        }
        assertNull(getClass().getResource("/data/minecraft/dimension/overworld.json"));
    }
}
