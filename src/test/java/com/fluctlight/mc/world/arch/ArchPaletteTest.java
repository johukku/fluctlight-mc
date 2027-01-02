package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.ArchBlueprint;
import com.fluctlight.mc.core.arch.ArchGrid;
import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Box;
import com.fluctlight.mc.core.arch.Cell;
import com.fluctlight.mc.core.arch.kit.MonumentalKit;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

    private static String name(BlockState state) {
        assertEquals("minecraft", BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
    }

    @Test
    void everyRoleInEveryShapeIsABlockOfTheGame() {
        for (ArchStyle style : ArchStyle.values()) {
            for (BlockRole role : BlockRole.values()) {
                for (BlockShape shape : BlockShape.values()) {
                    boolean thin = shape == BlockShape.THIN_X || shape == BlockShape.THIN_Z;
                    if (role == BlockRole.NONE || (role == BlockRole.BARS) != thin) {
                        continue;
                    }
                    BlockState state = ArchPalette.stateOf(role, shape, style);
                    assertNotNull(state);
                    assertFalse(FORBIDDEN.contains(name(state)), role + " of " + style + " is " + state);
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
                if (role.kind() != BlockRole.Kind.STONE && role.kind() != BlockRole.Kind.PAVING) {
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
        for (BlockRole role : List.of(BlockRole.PLINTH, BlockRole.ASHLAR, BlockRole.BELT, BlockRole.TRIM, BlockRole.RECESS, BlockRole.PARAPET, BlockRole.ROOF, BlockRole.ACCENT, BlockRole.LAMP)) {
            white.add(name(ArchPalette.stateOf(role, BlockShape.FULL, ArchStyle.CANDELIS)));
            black.add(name(ArchPalette.stateOf(role, BlockShape.FULL, ArchStyle.ORDVARG)));
        }
        white.retainAll(black);
        assertEquals(Set.of(), white);
    }

    @Test
    void nothingForbiddenStandsInAnyOfTheBuildings() {
        for (ArchBlueprint plan : MonumentalKit.all()) {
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
            for (int cell : cells) {
                assertFalse(FORBIDDEN.contains(name(ArchPalette.stateOf(cell))), plan.name() + " has " + ArchPalette.stateOf(cell));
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
