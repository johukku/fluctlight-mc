package com.fluctlight.mc.world.arch;

import com.fluctlight.mc.core.arch.ArchStyle;
import com.fluctlight.mc.core.arch.BlockRole;
import com.fluctlight.mc.core.arch.BlockShape;
import com.fluctlight.mc.core.arch.Cell;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.concurrent.atomic.AtomicReferenceArray;

/** What {@link StoneTable} names, as blocks of the game. Everything in {@code core.arch} ends here. */
public final class ArchPalette {
    /** One for every cell there can be. Two threads that look up the same one find the same state. */
    private static final AtomicReferenceArray<BlockState> KNOWN = new AtomicReferenceArray<>(Cell.COUNT);

    private ArchPalette() {
    }

    /** Null where the building has no opinion and the world stays as it is; air where it insists on air. */
    public static BlockState stateOf(int cell) {
        if (cell == Cell.NONE) {
            return null;
        }
        BlockState known = KNOWN.get(cell);
        if (known == null) {
            known = parse(StoneTable.state(cell));
            KNOWN.set(cell, known);
        }
        return known;
    }

    public static BlockState stateOf(BlockRole role, BlockShape shape, ArchStyle style) {
        return stateOf(Cell.of(role, shape, style));
    }

    private static BlockState parse(String name) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), name, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("The palette names a block that does not exist: " + name, e);
        }
    }
}
