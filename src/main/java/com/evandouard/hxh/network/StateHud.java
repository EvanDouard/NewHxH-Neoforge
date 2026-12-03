package com.evandouard.hxh.network;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Côté serveur : barres d'état temporaires (sans effet pour un mob). */
public final class StateHud {
    private StateHud() {}

    /** Affiche (ou renouvelle) la barre {@code id} pour {@code ticks} ticks. */
    public static void show(LivingEntity entity, String id, Component title, int ticks, int color) {
        if (entity instanceof ServerPlayer p && p.connection != null && p.connection.hasChannel(StatePayload.TYPE))
            HxHNetwork.sendTo(p, new StatePayload(id, title, ticks, ticks, color));
    }

    public static void clear(LivingEntity entity, String id) {
        if (entity instanceof ServerPlayer p && p.connection != null && p.connection.hasChannel(StatePayload.TYPE))
            HxHNetwork.sendTo(p, new StatePayload(id, Component.empty(), 0, 0, 0));
    }
}
