package com.evandouard.hxh.client;

import com.evandouard.hxh.network.ControlStrugglePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Évasion d'un contrôle : un joueur contrôlé est spectateur de son corps ; chaque pression de la touche de saut
 * est envoyée au serveur (ignorée s'il n'est pas contrôlé).
 */
public final class ControlStruggleClient {
    private static boolean wasDown;

    private ControlStruggleClient() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null) { wasDown = false; return; }
        boolean down = mc.options.keyJump.isDown();
        if (down && !wasDown && (p.isSpectator() || ControlBarHud.active()) && mc.screen == null) PacketDistributor.sendToServer(ControlStrugglePayload.INSTANCE);
        wasDown = down;
    }
}
