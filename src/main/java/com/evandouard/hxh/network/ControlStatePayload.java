package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Serveur → client : progression de l'évasion d'un contrôle (needed = 0 : plus contrôlé, la barre disparaît). */
public record ControlStatePayload(int progress, int needed) implements CustomPacketPayload {
    public static final Type<ControlStatePayload> TYPE = new Type<>(HxHMod.id("control_state"));
    public static final StreamCodec<ByteBuf, ControlStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ControlStatePayload::progress,
            ByteBufCodecs.VAR_INT, ControlStatePayload::needed,
            ControlStatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.evandouard.hxh.client.ControlBarHud.update(payload.progress(), payload.needed()));
    }
}
