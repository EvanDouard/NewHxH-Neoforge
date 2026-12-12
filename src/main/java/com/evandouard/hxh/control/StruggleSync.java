package com.evandouard.hxh.control;

import com.evandouard.hxh.hatsu.Specials;
import com.evandouard.hxh.network.ControlTagPayload;
import com.evandouard.hxh.network.StruggleBarPayload;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Diffuse aux joueurs proches ce qui se joue autour d'une entité retenue : barre d'évasion et nom du contrôleur. */
public final class StruggleSync {
    private StruggleSync() {}

    public static final double RADIUS = 48;

    /** Barre d'évasion de {@code e} vue de tous les autres joueurs proches (needed = 0 : la barre disparaît). */
    public static void bar(LivingEntity e, int progress, int needed) {
        send(e, new StruggleBarPayload(e.getId(), progress, needed));
    }

    /** Qui contrôle {@code e} (aiguille, fils, antenne…) : l'étiquette se lit avec le Gyo ou l'En. */
    public static void tag(LivingEntity e, LivingEntity master) {
        String kit = HunterStats.get(master).kit();
        String name = master.getName().getString();
        send(e, new ControlTagPayload(e.getId(), master instanceof ServerPlayer p ? p.getGameProfile().getName() : "", kit, name));
    }

    private static void send(LivingEntity e, net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        if (!(e.level() instanceof ServerLevel level)) return;
        for (ServerPlayer p : level.players()) {
            if (p == e || p.connection == null || !p.connection.hasChannel(payload)) continue;
            if (p.distanceToSqr(e) > RADIUS * RADIUS) continue;
            PacketDistributor.sendToPlayer(p, payload);
        }
    }
}
