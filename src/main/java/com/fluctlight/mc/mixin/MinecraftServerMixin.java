package com.fluctlight.mc.mixin;

import com.fluctlight.mc.LegacyNames;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge reads {@code <world>/serverconfig} before ServerAboutToStartEvent, and no event with a world comes
 * earlier. So a config of the old mod name has to be taken over here.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Unique
    private static final LevelResource FLUCTLIGHT$SERVERCONFIG = new LevelResource("serverconfig");

    @Inject(method = "runServer", at = @At("HEAD"))
    private void fluctlight$adoptOldServerConfig(CallbackInfo ci) {
        LegacyNames.adoptServerConfig(((MinecraftServer) (Object) this).getWorldPath(FLUCTLIGHT$SERVERCONFIG));
    }
}
