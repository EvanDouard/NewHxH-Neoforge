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
 * Menu de réglage des poses (touche ]) : un onglet par partie du corps et par vue de l'arme, six lignes (rotation X/Y/Z,
 * position X/Y/Z) réglables par pas de 1 ou 10, le jeu restant visible à droite (on le regarde en 3e personne).
 */
public class PoseEditorScreen extends Screen {
    private static final int PANEL_W = 196;
    private int tab = 0;

    public PoseEditorScreen() {
        super(Component.translatable("screen.hxh.pose.title"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType() == CameraType.FIRST_PERSON) mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        // onglets : 4 par ligne
        for (int i = 0; i < PoseEditor.TABS.length; i++) {
            final int t = i;
            Button b = Button.builder(Component.translatable("screen.hxh.pose.tab." + PoseEditor.TABS[i]), x -> {
                tab = t;
                rebuildWidgets();
            }).bounds(6 + (i % 4) * 47, 22 + (i / 4) * 20, 46, 18).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }
        // lignes de réglage
        boolean item = tab >= 6;
        for (int r = 0; r < 6; r++) {
            final int row = r;
            float fine = r < 3 ? 1f : item ? 0.01f : 0.5f;
            float coarse = fine * 10f;
            int y = 70 + r * 22 + (r >= 3 ? 6 : 0);
            addRenderableWidget(Button.builder(Component.literal("«"), b -> add(row, -coarse)).bounds(48, y, 22, 20).build());
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> add(row, -fine)).bounds(72, y, 18, 20).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> add(row, fine)).bounds(144, y, 18, 20).build());
            addRenderableWidget(Button.builder(Component.literal("»"), b -> add(row, coarse)).bounds(164, y, 22, 20).build());
        }
        int y = 70 + 6 * 22 + 12;
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.reset_tab"), b -> PoseEditor.reset(tab)).bounds(6, y, 92, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.reset_all"), b -> PoseEditor.resetAll()).bounds(100, y, 90, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.copy"), b -> copy()).bounds(6, y + 22, 92, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.pose.camera"), b -> {
            CameraType c = mc.options.getCameraType();
            mc.options.setCameraType(c == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK
                    : c == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
        }).bounds(100, y + 22, 90, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(6, y + 44, 184, 20).build());
    }

    private void add(int row, float delta) {
        float[] v = PoseEditor.V[tab];
        v[row] = Math.round((v[row] + delta) * 100f) / 100f;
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
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, PANEL_W, height, 0xB0000000);
        g.drawString(font, title, 8, 8, 0xFFFFFF, true);
        boolean item = tab >= 6;
        int idx = PoseEditor.heldIndex();
        String[] axes = {"X", "Y", "Z"};
        for (int r = 0; r < 6; r++) {
            int y = 70 + r * 22 + (r >= 3 ? 6 : 0);
            g.drawString(font, Component.translatable(r < 3 ? "screen.hxh.pose.rot" : "screen.hxh.pose.pos", axes[r % 3]), 6, y + 6, 0xE0E0E0, false);
            float v = PoseEditor.V[tab][r];
            String s = r < 3 ? String.format(Locale.ROOT, "%.0f°", v) : String.format(Locale.ROOT, "%.2f", v);
            g.drawCenteredString(font, s, 117, y + 6, v == 0f ? 0xA0A0A0 : 0xFFE060);
        }
        g.drawString(font, Component.translatable(item ? "screen.hxh.pose.unit_item" : "screen.hxh.pose.unit_part"), 6, 70 + 6 * 22 + 4 + 6, 0x909090, false);
        g.drawString(font, idx < 0 ? Component.translatable("screen.hxh.pose.no_weapon") : Component.translatable("screen.hxh.pose.weapon", idx + 1), 6, height - 12, 0x80FF80, false);
        super.render(g, mouseX, mouseY, partial);
    }
}
