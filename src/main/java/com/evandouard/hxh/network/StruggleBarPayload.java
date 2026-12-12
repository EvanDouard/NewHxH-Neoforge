package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Serveur → clients proches : la barre d'évasion d'une entité retenue (chaîne, aiguille, fils…), visible de tous. needed = 0 : plus de barre. */
public record StruggleBarPayload(int entityId, int progress, int needed) implements CustomPacketPayload {
    public static final Type<StruggleBarPayload> TYPE = new Type<>(HxHMod.id("struggle_bar"));
    public static final StreamCodec<ByteBuf, StruggleBarPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StruggleBarPayload::entityId,
            ByteBufCodecs.VAR_INT, StruggleBarPayload::progress,
            ByteBufCodecs.VAR_INT, StruggleBarPayload::needed,
            StruggleBarPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StruggleBarPayload p, IPayloadContext context) {
        context.enqueueWork(() -> com.evandouard.hxh.client.StruggleBars.update(p.entityId(), p.progress(), p.needed()));
    }
}
