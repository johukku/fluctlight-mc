package com.fluctlight.mc.network;

import com.fluctlight.mc.FluctlightMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** S2C: whose ribbon a villager wears, see {@code NationId}. 0 takes it off. */
public record VillagerLiveryPayload(int entityId, byte nation) implements CustomPacketPayload {
    public static final Type<VillagerLiveryPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "villager_livery"));

    public static final StreamCodec<ByteBuf, VillagerLiveryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, VillagerLiveryPayload::entityId,
            ByteBufCodecs.BYTE, VillagerLiveryPayload::nation,
            VillagerLiveryPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
