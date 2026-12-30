package com.evandouard.hxh.client;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.NenAffinity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

/**
 * Schéma des affinités de Nen (l'hexagone du manga) : page d'accueil du choix du Hatsu. Chaque catégorie est une
 * pastille ; un clic ouvre la liste des Hatsu de cette catégorie. Si le type du joueur est connu, chaque sommet affiche
 * l'efficacité de cette catégorie pour lui (100 % pour la sienne, 80 %, 60 %, 40 % à l'opposé). Un bouton « Liste »
 * ouvre l'ancienne page (tous les personnages, paginés).
 *
 * Ordre autour de l'hexagone, comme dans le manga : Renforcement en haut, puis (sens horaire) Émission, Manipulation,
 * Spécialisation, Matérialisation, Transformation.
 */
public class NenChartScreen extends Screen {
    private static final int NODE = 30;

    public NenChartScreen() {
        super(Component.translatable("screen.hxh.chart.title"));
    }

    @Nullable
    private static NenType mine() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        HunterData d = mc.player.getData(ModAttachments.HUNTER);
        return d.nenType();
    }

    /** Sommets, sens horaire à partir du haut. */
    private static final NenType[] RING = {NenType.ENHANCER, NenType.EMITTER, NenType.MANIPULATOR,
            NenType.SPECIALIST, NenType.CONJURER, NenType.TRANSMUTER};

    private int cx() { return width / 2; }
    private int cy() { return height / 2 - 4; }
    private int radius() { return Math.max(40, Math.min(height / 2 - 52, width / 2 - 110)); }

    private int[] pos(int i) {
        double a = -Math.PI / 2 + i * Math.PI / 3;
        return new int[]{(int) Math.round(cx() + Math.cos(a) * radius()), (int) Math.round(cy() + Math.sin(a) * radius())};
    }

    @Override
    protected void init() {
        for (int i = 0; i < RING.length; i++) {
            int[] p = pos(i);
            addRenderableWidget(new Node(p[0] - NODE / 2, p[1] - NODE / 2, RING[i]));
        }
        addRenderableWidget(Button.builder(Component.translatable("screen.hxh.chart.list"),
                b -> minecraft.setScreen(new HatsuSelectionScreen())).bounds(width / 2 - 50, height - 26, 100, 20).build());
    }

    private final class Node extends AbstractButton {
        private final NenType type;

        Node(int x, int y, NenType type) {
            super(x, y, NODE, NODE, Component.translatable(type.translationKey()));
            this.type = type;
            long count = HatsuKits.all().stream().filter(k -> k.type() == type).count();
            MutableComponent tip = Component.translatable(type.translationKey()).copy().withStyle(s ->
                    s.withColor(NenAffinity.color(type) & 0xFFFFFF).withBold(true));
            tip.append(Component.literal(" (" + NenAffinity.englishName(type) + ")").withStyle(ChatFormatting.GRAY));
            NenType me = mine();
            if (me != null) {
                tip.append(Component.literal("\n")).append(Component.translatable("screen.hxh.chart.efficiency",
                        Math.round(me.affinity(type) * 100)).withStyle(ChatFormatting.AQUA));
            }
            tip.append(Component.literal("\n")).append(Component.translatable("screen.hxh.chart.count", count).withStyle(ChatFormatting.DARK_GRAY));
            tip.append(Component.literal("\n")).append(Component.translatable("screen.hxh.chart.click").withStyle(ChatFormatting.DARK_GRAY));
            setTooltip(Tooltip.create(tip));
        }

        @Override
        public void onPress() {
            minecraft.setScreen(new HatsuSelectionScreen(type, true));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean me = type == mine();
            int frame = me ? 0xFFFFD23F : isHoveredOrFocused() ? 0xFFFFFFFF : 0;
            if (frame != 0) g.renderOutline(getX() - 3, getY() - 3, NODE + 6, NODE + 6, frame);
            var pose = g.pose();
            pose.pushPose();
            float k = NODE / (float) NenBadge.SIZE;
            pose.translate(getX(), getY(), 0);
            pose.scale(k, k, 1);
            NenBadge.draw(g, Minecraft.getInstance().font, type, 0, 0);
            pose.popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int s = 0; s <= steps; s++) {
            float t = steps == 0 ? 0 : s / (float) steps;
            int x = Math.round(x0 + (x1 - x0) * t), y = Math.round(y0 + (y1 - y0) * t);
            g.fill(x, y, x + 2, y + 2, color);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFF);
        NenType me = mine();
        Component typeLine = me == null ? Component.translatable("nen.hxh.none") : Component.translatable(me.translationKey());
        g.drawCenteredString(font, Component.translatable("screen.hxh.chart.sub", typeLine).withStyle(ChatFormatting.GRAY), width / 2, 20, 0xFFFFFF);

        // contour de l'hexagone puis rayons vers le centre (Spécialisation y est liée comme dans le manga : sommet du bas)
        for (int i = 0; i < 6; i++) {
            int[] a = pos(i), b = pos((i + 1) % 6);
            line(g, a[0], a[1], b[0], b[1], 0xFF8890A8);
        }
        // pourcentages et noms près de chaque sommet
        for (int i = 0; i < 6; i++) {
            int[] p = pos(i);
            NenType t = RING[i];
            Component name = Component.translatable(t.translationKey()).copy().withStyle(s -> s.withColor(NenAffinity.color(t) & 0xFFFFFF).withBold(true));
            int ny = p[1] + NODE / 2 + 5;
            if (i == 0) ny = p[1] - NODE / 2 - 22;
            g.drawCenteredString(font, name, p[0], ny, 0xFFFFFF);
            if (me != null) {
                g.drawCenteredString(font, Component.literal(Math.round(me.affinity(t) * 100) + " %")
                        .withStyle(t == me ? ChatFormatting.GOLD : ChatFormatting.GRAY), p[0], ny + 10, 0xFFFFFF);
            }
        }
        g.drawCenteredString(font, Component.translatable("screen.hxh.chart.center"), cx(), cy() - 8, 0xFFD23F);
        g.drawCenteredString(font, Component.translatable("screen.hxh.chart.center2"), cx(), cy() + 4, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
