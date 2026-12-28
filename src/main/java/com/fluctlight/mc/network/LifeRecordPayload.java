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
 * S2C payload sent to a companion's owner when the companion parts ways (farewell) or dies,
 * opening the quiet Life Record chronicle.
 */
public record LifeRecordPayload(
        String companionName,
        String epithetKey,
        int totalDays,
        int temptedNights,
        int keptNights,
        boolean partedByRelease,
        List<FluctlightSyncPayload.FactEntry> entries
) implements CustomPacketPayload {

    public static final Type<LifeRecordPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "life_record"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LifeRecordPayload> STREAM_CODEC =
            StreamCodec.of(LifeRecordPayload::encode, LifeRecordPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, LifeRecordPayload p) {
        buf.writeUtf(FluctlightSyncPayload.clip(p.companionName), FluctlightSyncPayload.MAX_NAME);
        buf.writeUtf(p.epithetKey == null ? "" : p.epithetKey, 128);
        buf.writeVarInt(p.totalDays);
        buf.writeVarInt(p.temptedNights);
        buf.writeVarInt(p.keptNights);
        buf.writeBoolean(p.partedByRelease);

        int count = p.entries == null ? 0 : Math.min(p.entries.size(), FluctlightState.MAX_LIFE_RECORDS);
        buf.writeByte(count);
        for (int i = 0; i < count; i++) {
            FluctlightSyncPayload.FactEntry e = p.entries.get(i);
            buf.writeByte(e.factTypeId());
            buf.writeVarInt(e.day());
            buf.writeUtf(FluctlightSyncPayload.clip(e.subject()), FluctlightSyncPayload.MAX_NAME);
        }
    }

    private static LifeRecordPayload decode(RegistryFriendlyByteBuf buf) {
        String companionName = buf.readUtf(FluctlightSyncPayload.MAX_NAME);
        String epithetKey = buf.readUtf(128);
        int totalDays = buf.readVarInt();
        int temptedNights = buf.readVarInt();
        int keptNights = buf.readVarInt();
        boolean partedByRelease = buf.readBoolean();

        int count = Math.min(buf.readUnsignedByte(), FluctlightState.MAX_LIFE_RECORDS);
        List<FluctlightSyncPayload.FactEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            byte factTypeId = buf.readByte();
            int day = buf.readVarInt();
            String subject = buf.readUtf(FluctlightSyncPayload.MAX_NAME);
            entries.add(new FluctlightSyncPayload.FactEntry(factTypeId, day, subject));
        }

        return new LifeRecordPayload(
                companionName,
                epithetKey,
                totalDays,
                temptedNights,
                keptNights,
                partedByRelease,
                entries
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
