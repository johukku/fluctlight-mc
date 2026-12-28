package com.fluctlight.mc.network;

import com.fluctlight.mc.FluctlightMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C event payload emitted immediately when a mob fractures or crystallizes.
 */
public record RewriteEffectPayload(
        int entityId,
        int targetEntityId,
        double x,
        double y,
        double z,
        boolean crystallized,
        float oldLambda,
        float newLambda,
        short fractureCount,
        byte stigmaLevel
) implements CustomPacketPayload {

    public static final Type<RewriteEffectPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "rewrite_effect"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RewriteEffectPayload> STREAM_CODEC =
            StreamCodec.of(RewriteEffectPayload::encode, RewriteEffectPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, RewriteEffectPayload p) {
        buf.writeVarInt(p.entityId);
        buf.writeVarInt(p.targetEntityId);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeBoolean(p.crystallized);
        buf.writeFloat(p.oldLambda);
        buf.writeFloat(p.newLambda);
        buf.writeShort(p.fractureCount);
        buf.writeByte(p.stigmaLevel);
    }

    private static RewriteEffectPayload decode(RegistryFriendlyByteBuf buf) {
        return new RewriteEffectPayload(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readShort(),
                buf.readByte()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
