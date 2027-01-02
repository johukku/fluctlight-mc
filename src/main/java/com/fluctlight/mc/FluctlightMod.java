package com.fluctlight.mc;

import com.fluctlight.mc.client.atmosphere.AtmosphereConfig;
import com.fluctlight.mc.command.FmarkCommand;
import com.fluctlight.mc.attachment.FluctlightAttachments;
import com.fluctlight.mc.network.FluctlightNetworking;
import com.fluctlight.mc.registry.ModBlockEntities;
import com.fluctlight.mc.registry.ModBlocks;
import com.fluctlight.mc.registry.ModCreativeTabs;
import com.fluctlight.mc.registry.ModEntities;
import com.fluctlight.mc.registry.ModItems;
import com.fluctlight.mc.registry.ModSounds;
import com.fluctlight.mc.registry.ModStructures;
import com.fluctlight.mc.server.FluctlightServerHandler;
import com.fluctlight.mc.society.RealmTreaties;
import com.fluctlight.mc.world.frontier.FrontierWorld;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

@Mod(FluctlightMod.MOD_ID)
public class FluctlightMod {
    public static final String MOD_ID = "flickermark";
    /** The name up to v0.6.5, still found in worlds and configs of that time. */
    public static final String LEGACY_MOD_ID = "fluctlight";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FluctlightMod(IEventBus modEventBus, ModContainer modContainer) {
        LegacyNames.alias(FluctlightAttachments.ATTACHMENT_TYPES);
        LegacyNames.alias(ModBlocks.BLOCKS);
        LegacyNames.alias(ModBlockEntities.BLOCK_ENTITIES);
        LegacyNames.alias(ModEntities.ENTITY_TYPES);
        LegacyNames.alias(ModItems.ITEMS);
        LegacyNames.alias(ModCreativeTabs.CREATIVE_MODE_TABS);
        LegacyNames.alias(ModSounds.SOUNDS);

        FluctlightAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModStructures.register(modEventBus);

        LegacyNames.adoptServerConfig(FMLPaths.CONFIGDIR.get());
        modContainer.registerConfig(ModConfig.Type.SERVER, FluctlightConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modContainer.registerConfig(ModConfig.Type.CLIENT, AtmosphereConfig.SPEC);
        }
        modEventBus.addListener(FluctlightNetworking::registerPayloads);
        modEventBus.addListener(ModEntities::createAttributes);
        NeoForge.EVENT_BUS.register(new FluctlightServerHandler());
        NeoForge.EVENT_BUS.addListener(FmarkCommand::register);
        FrontierWorld.register(NeoForge.EVENT_BUS);
        // The next world opened in the same session begins with treaties of its own
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> RealmTreaties.ledger().reset());

        LOGGER.info("Flickermark initialized.");
    }
}
