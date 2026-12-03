package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur → client : un état temporaire à afficher en barre (Godspeed, Faster ! Faster !, transformation d'Illumi…).
 * {@code ticks} = durée restante ; 0 efface la barre {@code id}.
 */
public record StatePayload(String id, Component title, int ticks, int total, int color) implements CustomPacketPayload {
    public static final Type<StatePayload> TYPE = new Type<>(HxHMod.id("state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StatePayload::id,
            ComponentSerialization.TRUSTED_STREAM_CODEC, StatePayload::title,
            ByteBufCodecs.VAR_INT, StatePayload::ticks,
            ByteBufCodecs.VAR_INT, StatePayload::total,
            ByteBufCodecs.INT, StatePayload::color,
            StatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StatePayload p, IPayloadContext context) {
        context.enqueueWork(() -> com.evandouard.hxh.client.StateHud.set(p.id(), p.title(), p.ticks(), p.total(), p.color()));
    }
}
