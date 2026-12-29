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
 * S2C differential sync payload for a mob's Fluctlight core, active empathy tethers,
 * v0.3 gesture/night state, and recent Three Facts.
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
        byte gestureId,
        byte nightOutcomeId,
        boolean castMember,
        List<LinkEntry> links,
        List<FactEntry> recentFacts,
        byte groupKindId,
        byte roleId,
        byte stanceId,
        byte hungerPct
) implements CustomPacketPayload {

    public static final Type<FluctlightSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "fluctlight_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FluctlightSyncPayload> STREAM_CODEC =
            StreamCodec.of(FluctlightSyncPayload::encode, FluctlightSyncPayload::decode);

    static final int MAX_NAME = 64;
    /** For the four social fields: in no group, not in a squad, not a hunter. */
    public static final byte NOTHING = -1;

    /**
     * writeUtf throws (and drops the connection) on longer input; entity names from commands have no limit.
     */
    static String clip(String name) {
        if (name == null) {
            return "";
        }
        return name.length() <= MAX_NAME ? name : name.substring(0, MAX_NAME);
    }

    public record LinkEntry(int targetEntityId, float lambda, float targetX) {
    }

    public record FactEntry(byte factTypeId, int day, String subject) {
    }

    /**
     * Backward-compatible 12-argument constructor (v0.2 callers).
     */
    public FluctlightSyncPayload(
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
    ) {
        this(entityId, x, c, crisisAcc, rewriteThreshold, integrity, intentTargetId,
                fractureCount, stigmaLevel, archetypeId, commandId,
                (byte) 0, (byte) 0, false, links, List.of(),
                NOTHING, NOTHING, NOTHING, NOTHING);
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
        buf.writeByte(p.gestureId);
        buf.writeByte(p.nightOutcomeId);
        buf.writeBoolean(p.castMember);

        int linkCount = p.links == null ? 0 : Math.min(p.links.size(), FluctlightState.MAX_LINKS);
        buf.writeByte(linkCount);
        for (int i = 0; i < linkCount; i++) {
            LinkEntry e = p.links.get(i);
            buf.writeVarInt(e.targetEntityId);
            buf.writeFloat(e.lambda);
            buf.writeFloat(e.targetX);
        }

        int factCount = p.recentFacts == null ? 0 : Math.min(p.recentFacts.size(), FluctlightState.MAX_FACTS);
        buf.writeByte(factCount);
        for (int i = 0; i < factCount; i++) {
            FactEntry f = p.recentFacts.get(i);
            buf.writeByte(f.factTypeId);
            buf.writeVarInt(f.day);
            buf.writeUtf(clip(f.subject), MAX_NAME);
        }

        buf.writeByte(p.groupKindId);
        buf.writeByte(p.roleId);
        buf.writeByte(p.stanceId);
        buf.writeByte(p.hungerPct);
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
        byte gestureId = buf.readByte();
        byte nightOutcomeId = buf.readByte();
        boolean castMember = buf.readBoolean();

        int linkCount = Math.min(buf.readUnsignedByte(), FluctlightState.MAX_LINKS);
        List<LinkEntry> links = new ArrayList<>(linkCount);
        for (int i = 0; i < linkCount; i++) {
            int targetId = buf.readVarInt();
            float lambda = buf.readFloat();
            float targetX = buf.readFloat();
            links.add(new LinkEntry(targetId, lambda, targetX));
        }

        int factCount = Math.min(buf.readUnsignedByte(), FluctlightState.MAX_FACTS);
        List<FactEntry> recentFacts = new ArrayList<>(factCount);
        for (int i = 0; i < factCount; i++) {
            byte factTypeId = buf.readByte();
            int day = buf.readVarInt();
            String subject = buf.readUtf(MAX_NAME);
            recentFacts.add(new FactEntry(factTypeId, day, subject));
        }

        byte groupKindId = buf.readByte();
        byte roleId = buf.readByte();
        byte stanceId = buf.readByte();
        byte hungerPct = buf.readByte();

        return new FluctlightSyncPayload(
                entityId, x, c, crisisAcc, rewriteThreshold, integrity, intentTargetId,
                fractureCount, stigmaLevel, archetypeId, commandId,
                gestureId, nightOutcomeId, castMember, links, recentFacts,
                groupKindId, roleId, stanceId, hungerPct
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
