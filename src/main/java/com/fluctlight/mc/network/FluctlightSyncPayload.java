package com.fluctlight.mc.network;

import com.fluctlight.mc.FluctlightMod;
import com.fluctlight.mc.core.FluctlightState;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C differential sync payload for a mob's Fluctlight core and active empathy tethers.
 */
public record FluctlightSyncPayload(
        int entityId,
        float x,
        float c,
        float crisisAcc,
        float rewriteThreshold,
        float integrity,
        int intentTargetId,
        short fractureCount,
        byte stigmaLevel,
        byte archetypeId,
        byte commandId,
        List<LinkEntry> links
) implements CustomPacketPayload {

    public static final Type<FluctlightSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "fluctlight_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluctlightSyncPayload> STREAM_CODEC =
            StreamCodec.of(FluctlightSyncPayload::encode, FluctlightSyncPayload::decode);

    public record LinkEntry(int targetEntityId, float lambda, float targetX) {
    }

    private static void encode(RegistryFriendlyByteBuf buf, FluctlightSyncPayload p) {
        buf.writeVarInt(p.entityId);
        buf.writeFloat(p.x);
        buf.writeFloat(p.c);
        buf.writeFloat(p.crisisAcc);
        buf.writeFloat(p.rewriteThreshold);
        buf.writeFloat(p.integrity);
        buf.writeVarInt(p.intentTargetId);
        buf.writeShort(p.fractureCount);
        buf.writeByte(p.stigmaLevel);
        buf.writeByte(p.archetypeId);
        buf.writeByte(p.commandId);
        int count = Math.min(p.links.size(), FluctlightState.MAX_LINKS);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            LinkEntry e = p.links.get(i);
            buf.writeVarInt(e.targetEntityId);
            buf.writeFloat(e.lambda);
            buf.writeFloat(e.targetX);
        }
    }

    private static FluctlightSyncPayload decode(RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        float x = buf.readFloat();
        float c = buf.readFloat();
        float crisisAcc = buf.readFloat();
        float rewriteThreshold = buf.readFloat();
        float integrity = buf.readFloat();
        int intentTargetId = buf.readVarInt();
        short fractureCount = buf.readShort();
        byte stigmaLevel = buf.readByte();
        byte archetypeId = buf.readByte();
        byte commandId = buf.readByte();
        int count = Math.min(buf.readUnsignedByte(), FluctlightState.MAX_LINKS);
        List<LinkEntry> links = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int targetId = buf.readVarInt();
            float lambda = buf.readFloat();
            float targetX = buf.readFloat();
            links.add(new LinkEntry(targetId, lambda, targetX));
        }
        return new FluctlightSyncPayload(
                entityId, x, c, crisisAcc, rewriteThreshold, integrity, intentTargetId,
                fractureCount, stigmaLevel, archetypeId, commandId, links
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
