package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client → serveur : le joueur contrôlé presse la touche d'évasion. Simple intention ; le serveur compte et décide. */
public record ControlStrugglePayload() implements CustomPacketPayload {
    public static final ControlStrugglePayload INSTANCE = new ControlStrugglePayload();
    public static final Type<ControlStrugglePayload> TYPE = new Type<>(HxHMod.id("control_struggle"));
    public static final StreamCodec<ByteBuf, ControlStrugglePayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlStrugglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) com.evandouard.hxh.control.PlayerControl.struggle(sp);
        });
    }
}
