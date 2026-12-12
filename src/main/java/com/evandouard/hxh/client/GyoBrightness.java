package com.evandouard.hxh.client;

import com.evandouard.hxh.nen.NenSenses;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Gyo actif à partir du niveau {@link NenSenses#GYO_FULL_BRIGHTNESS} : l'option « luminosité » du jeu passe à 100 %
 * (en fondu), puis revient à la valeur du joueur quand le Gyo s'arrête. La valeur d'origine est rétablie aussi à la déconnexion.
 */
public final class GyoBrightness {
    private GyoBrightness() {}

    private static Double original;
    private static double current;

    static void register() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> restoreNow());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean on = SensesClient.localGyoLevel() >= NenSenses.GYO_FULL_BRIGHTNESS;
        if (on && original == null) {
            original = mc.options.gamma().get();
            current = original;
        }
        if (original == null) return;
        double goal = on ? 1.0 : original;
        current = Math.abs(goal - current) <= 0.08 ? goal : current + Math.signum(goal - current) * 0.08;
        mc.options.gamma().set(current);
        if (!on && Math.abs(current - original) < 1e-4) {
            mc.options.gamma().set(original);
            original = null;
        }
    }

    private static void restoreNow() {
        if (original == null) return;
        Minecraft.getInstance().options.gamma().set(original);
        original = null;
    }
}
