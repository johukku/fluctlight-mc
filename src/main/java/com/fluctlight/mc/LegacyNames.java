package com.fluctlight.mc;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Up to v0.6.5 this mod was called {@code fluctlight}. Worlds and server configs from that time keep working:
 * every registered name also answers to its old one, and a config under the old name is taken over once.
 *
 * Names that never carried the mod id as a namespace, such as the {@code fluctlight_*} keys in the persistent data
 * of a mob, did not change at all.
 */
public final class LegacyNames {
    static final String OLD_SERVER_CONFIG = FluctlightMod.LEGACY_MOD_ID + "-server.toml";
    static final String SERVER_CONFIG = FluctlightMod.MOD_ID + "-server.toml";
    private static final Logger LOGGER = LogUtils.getLogger();

    private LegacyNames() {
    }

    /** Covers every entry the register has by now, so call it when all of them are declared. */
    static <T> void alias(DeferredRegister<T> register) {
        for (DeferredHolder<T, ? extends T> entry : register.getEntries()) {
            ResourceLocation id = entry.getId();
            register.addAlias(ResourceLocation.fromNamespaceAndPath(FluctlightMod.LEGACY_MOD_ID, id.getPath()), id);
        }
    }

    /**
     * Takes over the settings of the old name if there is no server config of the new name yet. The old file stays
     * where it is, for whoever goes back to an older version. If this fails the game goes on with the defaults.
     *
     * What is written is up to date already. NeoForge would correct an outdated file itself, but crashes doing so if
     * the path is relative, and the serverconfig of a world on a dedicated server is.
     *
     * @return whether a config was taken over
     */
    public static boolean adoptServerConfig(Path directory) {
        Path old = directory.resolve(OLD_SERVER_CONFIG);
        Path current = directory.resolve(SERVER_CONFIG);
        if (!Files.isRegularFile(old) || Files.exists(current)) {
            return false;
        }
        try (Reader reader = Files.newBufferedReader(old)) {
            CommentedConfig settings = TomlFormat.instance().createParser().parse(reader);
            FluctlightConfig.SPEC.correct(settings);
            TomlFormat.instance().createWriter().write(settings, current.toAbsolutePath(), WritingMode.REPLACE_ATOMIC);
            LOGGER.info("Took over the settings of {} as {}", old, SERVER_CONFIG);
            return true;
        } catch (IOException | ParsingException | WritingException e) {
            LOGGER.warn("Could not take over the settings of {}; the defaults apply", old, e);
            return false;
        }
    }
}
