package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur → clients proches : qui contrôle cette entité. {@code player} : pseudo du contrôleur s'il est joueur (sinon vide) ;
 * {@code name} : nom du personnage du contrôleur (kit) ou, à défaut, de sa créature. Le client n'affiche « Contrôlé X (…) »
 * qu'avec assez de Gyo ou d'En.
 */
public record ControlTagPayload(int entityId, String player, String kit, String name) implements CustomPacketPayload {
    public static final Type<ControlTagPayload> TYPE = new Type<>(HxHMod.id("control_tag"));
    public static final StreamCodec<ByteBuf, ControlTagPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ControlTagPayload::entityId,
            ByteBufCodecs.STRING_UTF8, ControlTagPayload::player,
            ByteBufCodecs.STRING_UTF8, ControlTagPayload::kit,
            ByteBufCodecs.STRING_UTF8, ControlTagPayload::name,
            ControlTagPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ControlTagPayload p, IPayloadContext context) {
        context.enqueueWork(() -> com.evandouard.hxh.client.ControlTagRenderer.update(p));
    }
}
