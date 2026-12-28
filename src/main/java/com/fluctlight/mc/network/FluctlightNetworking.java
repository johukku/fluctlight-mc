package com.fluctlight.mc.network;

import com.fluctlight.mc.client.FluctlightClientState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class FluctlightNetworking {
    private FluctlightNetworking() {
    }

    public static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                FluctlightSyncPayload.TYPE,
                FluctlightSyncPayload.STREAM_CODEC,
                FluctlightNetworking::handleSync
        );
        registrar.playToClient(
                RewriteEffectPayload.TYPE,
                RewriteEffectPayload.STREAM_CODEC,
                FluctlightNetworking::handleRewriteEffect
        );
    }

    private static void handleSync(final FluctlightSyncPayload payload, final IPayloadContext context) {
        context.enqueueWork(() -> FluctlightClientState.applySync(payload));
    }

    private static void handleRewriteEffect(final RewriteEffectPayload payload, final IPayloadContext context) {
        context.enqueueWork(() -> FluctlightClientState.handleRewriteEffect(payload));
    }
}
