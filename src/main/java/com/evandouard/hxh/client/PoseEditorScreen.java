package com.evandouard.hxh.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Menu de réglage des poses (touche ]) : un onglet par partie du corps, par vue de l'arme et pour les effets (FX), six lignes
 * (rotation X/Y/Z, position X/Y/Z) réglables par pas de 1 ou 10, le jeu restant visible à droite (on le regarde en 3e personne).
 * L'onglet FX ajoute, à droite, de quoi lancer un effet ou la technique choisie pour le déplacer.
 */
public class PoseEditorScreen extends Screen {
    private static final int PANEL_W = 196;
    private static final int FX_TAB = 8;
    private int tab = 0;

    public PoseEditorScreen() {
        super(Component.translatable("screen.hxh.pose.title"));
    }

    private static int rowY(int r) {
        return 68 + r * 16 + (r >= 3 ? 3 : 0);
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        // onglets : 4 par ligne, puis FX en pleine largeur
        for (int i = 0; i < PoseEditor.TABS.length; i++) {
            final int t = i;
            boolean fx = i >= FX_TAB; // FX et Lame : deux boutons larges sur la dernière ligne
            Button b = Button.builder(Component.translatable("screen.hxh.pose.tab." + PoseEditor.TABS[i]), x -> {
                tab = t;
                rebuildWidgets();
            }).bounds(fx ? 6 + (i - FX_TAB) * 94 : 6 + (i % 4) * 47, 18 + (fx ? 2 : i / 4) * 16, fx ? 90 : 46, 15).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }
        // lignes de réglage
        boolean item = tab >= 6;
        for (int r = 0; r < 6; r++) {
            final int row = r;
            float fine = r < 3 ? 1f : tab == FX_TAB ? 0.05f : item ? 0.01f : 0.5f; // la lame (onglet 9) : 1 cm
            float coarse = fine * 10f;
            int y = rowY(r);
            addRenderableWidget(Button.builder(Component.literal("«"), b -> add(row, -coarse)).bounds(60, y, 22, 14).build());
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> add(row, -fine)).bounds(84, y, 18, 14).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> add(row, fine)).bounds(146, y, 18, 14).build());
            addRenderableWidget(Button.builder(Component.literal("»"), b -> add(row, coarse)).bounds(166, y, 22, 14).build());
        }
        int y = 181;
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.reset_tab"), b -> PoseEditor.reset(tab)).bounds(6, y, 92, 15).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.reset_all"), b -> PoseEditor.resetAll()).bounds(100, y, 90, 15).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.copy"), b -> copy()).bounds(6, y + 16, 184, 15).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.camera"), b -> {
            CameraType c = mc.options.getCameraType();
            mc.options.setCameraType(c == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK
                    : c == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
        }).bounds(6, y + 32, 92, 15).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(100, y + 32, 90, 15).build());

        if (tab == FX_TAB) {
            // à gauche du panneau FX : personnage, technique, et les effets qu'elle utilise (un clic = on le sélectionne)
            int kx = width - 290;
            addRenderableWidget(Button.builder(Component.literal("◄"), b -> { PoseEditor.kitIndex--; PoseEditor.techIndex = 0; rebuildWidgets(); }).bounds(kx, 24, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("►"), b -> { PoseEditor.kitIndex++; PoseEditor.techIndex = 0; rebuildWidgets(); }).bounds(kx + 116, 24, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("◄"), b -> { PoseEditor.techIndex--; rebuildWidgets(); }).bounds(kx, 44, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("►"), b -> { PoseEditor.techIndex++; rebuildWidgets(); }).bounds(kx + 116, 44, 20, 16).build());
            int ry = 68;
            for (String kind : FxCatalog.kinds(PoseEditor.technique())) {
                addRenderableWidget(Button.builder(Component.literal(kind), b -> { PoseEditor.selectFx(kind); PoseEditor.spawnFx(); }).bounds(kx, ry, 136, 15).build());
                ry += 17;
            }
            int x = width - 142;
            addRenderableWidget(Button.builder(Component.literal("◄"), b -> PoseEditor.fxIndex--).bounds(x, 24, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("►"), b -> PoseEditor.fxIndex++).bounds(x + 116, 24, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("−"), b -> PoseEditor.fxSize = Math.max(0.5f, PoseEditor.fxSize - 0.5f)).bounds(x, 44, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> PoseEditor.fxSize = Math.min(12f, PoseEditor.fxSize + 0.5f)).bounds(x + 116, 44, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶ FX"), b -> PoseEditor.spawnFx()).bounds(x, 66, 136, 16).build());
            addRenderableWidget(Button.builder(Component.literal("▶ Hatsu"), b -> cast()).bounds(x, 84, 136, 16).build());
            addRenderableWidget(Button.builder(Component.literal("✕ FX"), b -> PoseEditor.clearFx()).bounds(x, 102, 136, 16).build());
            addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.fx_pause"), b -> NenFxClient.paused = !NenFxClient.paused).bounds(x, 124, 136, 16).build());
            addRenderableWidget(Button.builder(Component.literal("◄"), b -> NenFxClient.timeScale = speed(-1)).bounds(x, 144, 20, 16).build());
            addRenderableWidget(Button.builder(Component.literal("►"), b -> NenFxClient.timeScale = speed(1)).bounds(x + 116, 144, 20, 16).build());
        }
    }

    private static final float[] SPEEDS = {0.05f, 0.1f, 0.25f, 0.5f, 1f};

    /** Vitesse suivante ou précédente de la liste (ralenti des effets). */
    private static float speed(int dir) {
        int i = 0;
        for (int k = 0; k < SPEEDS.length; k++) if (Math.abs(SPEEDS[k] - NenFxClient.timeScale) < 1e-4f) i = k;
        return SPEEDS[Math.max(0, Math.min(SPEEDS.length - 1, i + dir))];
    }

    private void add(int row, float delta) {
        float[] v = PoseEditor.V[tab];
        v[row] = Math.round((v[row] + delta) * 100f) / 100f;
    }

    /** Lance la technique de Hatsu sélectionnée (comme la touche d'incantation) : ses effets subissent le réglage FX. */
    private void cast() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand("hunter hatsu cast");
    }

    private void copy() {
        Minecraft mc = Minecraft.getInstance();
        String text = PoseEditor.export();
        mc.keyboardHandler.setClipboard(text);
        try {
            Files.writeString(Path.of(mc.gameDirectory.getPath()).resolve("hxh_pose_export.txt"), text);
        } catch (Exception ignored) {
            // le presse-papiers suffit
        }
        if (mc.player != null) mc.player.displayClientMessage(Component.translatable("screen.hxh.pose.copied"), false);
    }

    /** Pas de flou ni de voile : le personnage doit rester bien visible. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        NenFxClient.resetClock(); // les effets reprennent leur vitesse normale en quittant le menu
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, PANEL_W, height, 0xB0000000);
        g.drawString(font, title, 8, 6, 0xFFFFFF, true);
        boolean item = tab >= 6;
        int idx = PoseEditor.heldIndex();
        String[] axes = {"X", "Y", "Z"};
        for (int r = 0; r < 6; r++) {
            int y = rowY(r);
            g.drawString(font, Component.translatable(r < 3 ? "screen.hxh.pose.rot" : item ? "screen.hxh.pose.pos_item" : "screen.hxh.pose.pos", axes[r % 3]), 6, y + 3, 0xE0E0E0, false);
            float v = PoseEditor.V[tab][r];
            String s = r < 3 ? String.format(Locale.ROOT, "%.0f°", v) : String.format(Locale.ROOT, "%.2f", v);
            g.drawCenteredString(font, s, 124, y + 3, v == 0f ? 0xA0A0A0 : 0xFFE060);
        }
        g.drawString(font, idx < 0 ? Component.translatable("screen.hxh.pose.no_weapon") : Component.translatable("screen.hxh.pose.weapon", idx + 1), 6, 169, 0x80FF80, false);
        if (tab == FX_TAB) {
            int x = width - 142;
            g.fill(x - 4, 4, width - 2, 164, 0xB0000000);
            g.drawString(font, Component.translatable("screen.hxh.pose.fx"), x, 10, 0xFFFFFF, true);
            g.drawCenteredString(font, PoseEditor.fxCurrent().name(), x + 68, 28, 0xFFE060);
            g.drawCenteredString(font, Component.translatable("screen.hxh.pose.fx_size", String.format(Locale.ROOT, "%.1f", PoseEditor.fxSize)), x + 68, 48, 0xE0E0E0);
            int kx = width - 290;
            g.fill(kx - 4, 4, kx + 140, 164, 0xB0000000);
            g.drawString(font, Component.translatable("screen.hxh.pose.fx_by_tech"), kx, 10, 0xFFFFFF, true);
            g.drawCenteredString(font, Component.translatable(PoseEditor.kit().translationKey()), kx + 68, 28, 0xFFE060);
            String tid = PoseEditor.technique();
            g.drawCenteredString(font, tid.isEmpty() ? Component.literal("-") : Component.translatable("technique.hxh." + tid), kx + 68, 48, 0xE0E0E0);
            if (FxCatalog.kinds(tid).isEmpty()) g.drawString(font, Component.translatable("screen.hxh.pose.fx_unknown"), kx, 70, 0xA0A0A0, false);
            g.drawCenteredString(font, Component.translatable("screen.hxh.pose.fx_speed", String.format(Locale.ROOT, "%.2f", NenFxClient.timeScale)), x + 68, 148, NenFxClient.paused ? 0xFF8080 : 0xE0E0E0);
        }
        super.render(g, mouseX, mouseY, partial);
    }
}
