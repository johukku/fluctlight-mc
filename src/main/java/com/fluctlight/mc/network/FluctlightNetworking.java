package com.fluctlight.mc.network;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers S2C Fluctlight payloads with a strict Dist.CLIENT dispatch boundary
 * so Dedicated Servers never load client-only classes.
 */
public final class FluctlightNetworking {
    private FluctlightNetworking() {
    }

    public static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        // 2: the sync payload also tells group, role, stance and hunger. 3: villagers wear ribbons
        final PayloadRegistrar registrar = event.registrar("3");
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
        registrar.playToClient(
                LifeRecordPayload.TYPE,
                LifeRecordPayload.STREAM_CODEC,
                FluctlightNetworking::handleLifeRecord
        );
        registrar.playToClient(
                VillagerLiveryPayload.TYPE,
                VillagerLiveryPayload.STREAM_CODEC,
                FluctlightNetworking::handleLivery
        );
    }

    private static void handleSync(final FluctlightSyncPayload payload, final IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            context.enqueueWork(() -> ClientDispatch.onSync(payload));
        }
    }

    private static void handleRewriteEffect(final RewriteEffectPayload payload, final IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            context.enqueueWork(() -> ClientDispatch.onRewriteEffect(payload));
        }
    }

    private static void handleLifeRecord(final LifeRecordPayload payload, final IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            context.enqueueWork(() -> ClientDispatch.onLifeRecord(payload));
        }
    }

    private static void handleLivery(final VillagerLiveryPayload payload, final IPayloadContext context) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            context.enqueueWork(() -> ClientDispatch.onLivery(payload));
        }
    }

    /**
     * Isolated client-only dispatch class; never loaded by the JVM on a Dedicated Server.
     */
    private static final class ClientDispatch {
        private static void onSync(FluctlightSyncPayload payload) {
            com.fluctlight.mc.client.FluctlightClientState.applySync(payload);
        }

        private static void onRewriteEffect(RewriteEffectPayload payload) {
            com.fluctlight.mc.client.FluctlightClientState.handleRewriteEffect(payload);
        }

        private static void onLifeRecord(LifeRecordPayload payload) {
            com.fluctlight.mc.client.FluctlightClientState.handleLifeRecord(payload);
        }

        private static void onLivery(VillagerLiveryPayload payload) {
            com.fluctlight.mc.client.legion.VillagerLiveryLayer.wear(payload.entityId(), payload.nation());
        }
    }
}
