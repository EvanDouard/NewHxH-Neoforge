package com.evandouard.hxh.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.LinkedHashMap;
import java.util.Map;

/** Barres d'état temporaires au-dessus de la barre d'objets : nom de l'état, secondes restantes, jauge qui se vide. */
public final class StateHud {
    private record State(Component title, long end, int total, int color) {}

    private static final Map<String, State> STATES = new LinkedHashMap<>();

    private StateHud() {}

    public static void set(String id, Component title, int ticks, int total, int color) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (ticks <= 0) STATES.remove(id);
        else STATES.put(id, new State(title, mc.level.getGameTime() + ticks, Math.max(1, total), color));
    }

    /** Nombre de barres affichées (client scripté de la CI). */
    public static int count() {
        return STATES.size();
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAbove(
                VanillaGuiLayers.CAMERA_OVERLAYS, com.evandouard.hxh.HxHMod.id("state_bars"), StateHud::render));
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || STATES.isEmpty() || mc.options.hideGui) return;
        long now = mc.level.getGameTime();
        STATES.values().removeIf(s -> s.end <= now);
        int w = g.guiWidth(), h = g.guiHeight();
        int barW = 120, y = h - 62;
        for (State s : STATES.values()) {
            float left = Math.max(0, s.end - now - delta.getGameTimeDeltaPartialTick(false));
            Component label = Component.empty().append(s.title).append(Component.literal("  " + (int) Math.ceil(left / 20f) + " s"));
            int x = (w - barW) / 2;
            g.drawString(mc.font, label, (w - mc.font.width(label)) / 2, y - 10, 0xFF000000 | s.color, true);
            g.fill(x - 1, y - 1, x + barW + 1, y + 5, 0xFF000000);
            g.fill(x, y, x + barW, y + 4, 0xFF1A1A22);
            g.fill(x, y, x + Math.round(barW * Math.min(1f, left / s.total)), y + 4, 0xFF000000 | s.color);
            y -= 22;
        }
    }
}
