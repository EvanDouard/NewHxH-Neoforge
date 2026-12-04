package com.evandouard.hxh.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Barre d'évasion affichée quand on est contrôlé : se remplit en pressant la touche de saut. */
public final class ControlBarHud {
    private static int progress, needed;
    /** Vue de Kurapika : la barre est celle de sa cible (elle ne se martèle pas). */
    private static boolean captive;

    private ControlBarHud() {}

    public static boolean active() {
        return needed > 0 && !captive;
    }

    public static void update(int progress, int needed) {
        ControlBarHud.progress = progress;
        ControlBarHud.captive = needed < 0; // négatif : barre de la cible, vue du lanceur
        ControlBarHud.needed = Math.abs(needed);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(
                VanillaGuiLayers.CAMERA_OVERLAYS, com.evandouard.hxh.HxHMod.id("control_bar"), ControlBarHud::render));
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        if (needed <= 0) return;
        var font = Minecraft.getInstance().font;
        int w = g.guiWidth(), h = g.guiHeight();
        int barW = 182, x = (w - barW) / 2, y = h / 2 + 40;
        Component title = Component.translatable(captive ? "hud.hxh.captive_bar" : "hud.hxh.control_bar");
        g.drawString(font, title, (w - font.width(title)) / 2, y - 12, 0xFFFFFFFF, true);
        g.fill(x - 1, y - 1, x + barW + 1, y + 9, 0xFF000000);
        g.fill(x, y, x + barW, y + 8, 0xFF2A1A3A);
        int filled = Math.min(barW, Math.round(barW * (progress / (float) needed)));
        g.fill(x, y, x + filled, y + 8, captive ? 0xFFFF8A3C : 0xFFB04CFF);
        if (captive) return;
        Component hint = Component.translatable("hud.hxh.control_hint");
        g.drawString(font, hint, (w - font.width(hint)) / 2, y + 12, 0xFFCCCCCC, true);
    }
}
