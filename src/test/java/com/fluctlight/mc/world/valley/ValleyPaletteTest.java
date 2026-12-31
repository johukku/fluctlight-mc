package com.fluctlight.mc.world.valley;

import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The layout writes blocks by name; here the game is asked whether it knows them all. */
class ValleyPaletteTest {
    @BeforeAll
    static void wake() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // no mods, but the game asks for the list
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyNameIsABlock() {
        List<String> names = ValleyLayout.get().palette();
        List<String> wrong = new ArrayList<>();
        for (String name : names.subList(1, names.size())) {
            try {
                BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), name, false);
            } catch (Exception e) {
                wrong.add(name + ": " + e.getMessage());
            }
        }
        assertTrue(wrong.isEmpty(), wrong.toString());
    }
}
