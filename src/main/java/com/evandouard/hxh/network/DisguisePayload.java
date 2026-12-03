package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Serveur → client : l'entité {@code entityId} a l'apparence {@code key} (type d'entité ou {@code player:<uuid>}) ; « » = vraie apparence. */
public record DisguisePayload(int entityId, String key) implements CustomPacketPayload {
    public static final Type<DisguisePayload> TYPE = new Type<>(HxHMod.id("disguise"));
    public static final StreamCodec<ByteBuf, DisguisePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DisguisePayload::entityId,
            ByteBufCodecs.STRING_UTF8, DisguisePayload::key,
            DisguisePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DisguisePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.evandouard.hxh.client.DisguiseClient.set(payload.entityId(), payload.key()));
    }
}
