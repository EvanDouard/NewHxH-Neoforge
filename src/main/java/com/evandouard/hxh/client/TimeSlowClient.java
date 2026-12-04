package com.evandouard.hxh.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Voile du temps ralenti (Prière de Netero) pour le joueur pris dedans : l'écran vire au sépia, un cadran d'horloge
 * dont l'aiguille avance à peine borde l'écran, et l'image « traîne » (bandes horizontales). Mis à jour chaque image
 * par l'effet {@code TIME_SLOW} tant que le joueur est dans le dôme.
 */
public final class TimeSlowClient {
    private static long seenAt = -1;
    private static float strength, left;
    /** Version de Killua : voile bleu et bords sombres, sans le cadran d'horloge de Netero. */
    private static boolean blue;

    private TimeSlowClient() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Pre.class, e -> render(e.getGuiGraphics(),
                e.getPartialTick().getGameTimeDeltaPartialTick(false)));
    }

    /** Le joueur local est dans le dôme (appelé pendant le dessin du monde). */
    static void inside(float ticksLeft, float fade) {
        inside(ticksLeft, fade, false);
    }

    static void inside(float ticksLeft, float fade, boolean blueStyle) {
        blue = blueStyle;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (seenAt < 0 || mc.level.getGameTime() - seenAt > 2) MangaHud.listener.accept("[hud] Temps ralenti");
        seenAt = mc.level.getGameTime();
        strength = fade;
        left = ticksLeft;
    }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return seenAt >= 0 && mc.level != null && mc.level.getGameTime() - seenAt <= 1;
    }

    private static void render(GuiGraphics g, float pt) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        float age = mc.level.getGameTime() + pt;
        int w = g.guiWidth(), h = g.guiHeight();
        float s = Mth.clamp(strength, 0f, 1f);
        if (blue) {
            // bulle de Killua : voile bleu, bords qui s'assombrissent, fines lignes de balayage qui glissent doucement
            g.fill(0, 0, w, h, ((int) (s * 55) << 24) | 0x2A6BD8);
            int edge = Math.max(8, h / 5);
            int dark = ((int) (s * 110) << 24) | 0x0A1E50;
            g.fillGradient(0, 0, w, edge, dark, 0);
            g.fillGradient(0, h - edge, w, h, 0, dark);
            for (int k = 0; k < 5; k++) {
                int y = (int) ((k * h / 5f + age * 0.35f) % h);
                g.fill(0, y, w, y + 1, ((int) (s * 45) << 24) | 0x9CCBFF);
            }
            return;
        }
        // sépia
        g.fill(0, 0, w, h, ((int) (s * 95) << 24) | 0x6B5428);
        // bandes de « traîne » qui descendent lentement
        for (int k = 0; k < 6; k++) {
            int y = (int) ((k * h / 6f + age * 0.6f) % h);
            g.fill(0, y, w, y + 2, ((int) (s * 40) << 24) | 0xF5E6C0);
        }
        // cadran au bord de l'écran
        float cx = w / 2f, cy = h / 2f, r = Math.min(w, h) * 0.46f;
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.gui());
        Matrix4f m = g.pose().last().pose();
        int a = (int) (s * 200) << 24;
        for (int k = 0; k < 60; k++) {
            float ang = k * Mth.TWO_PI / 60;
            float len = k % 5 == 0 ? 14 : 6, wid = k % 5 == 0 ? 0.012f : 0.006f;
            quad(vc, m, cx, cy, ang, r - len, r, wid, a | 0xF5E6C0);
        }
        // aiguilles : elles avancent à peine
        quad(vc, m, cx, cy, -Mth.HALF_PI + age * 0.004f, 0, r * 0.75f, 0.01f, ((int) (s * 120) << 24) | 0xF5E6C0);
        quad(vc, m, cx, cy, -Mth.HALF_PI + age * 0.0004f, 0, r * 0.5f, 0.018f, ((int) (s * 120) << 24) | 0xF5E6C0);
        g.flush();
    }

    /** Trait radial de l'angle {@code ang}, du rayon r0 au rayon r1, demi-largeur angulaire {@code wid}. */
    private static void quad(VertexConsumer vc, Matrix4f m, float cx, float cy, float ang, float r0, float r1, float wid, int argb) {
        float x0 = cx + Mth.cos(ang - wid) * r0, y0 = cy + Mth.sin(ang - wid) * r0;
        float x1 = cx + Mth.cos(ang - wid) * r1, y1 = cy + Mth.sin(ang - wid) * r1;
        float x2 = cx + Mth.cos(ang + wid) * r1, y2 = cy + Mth.sin(ang + wid) * r1;
        float x3 = cx + Mth.cos(ang + wid) * r0, y3 = cy + Mth.sin(ang + wid) * r0;
        vc.addVertex(m, x0, y0, 0).setColor(argb);
        vc.addVertex(m, x1, y1, 0).setColor(argb);
        vc.addVertex(m, x2, y2, 0).setColor(argb);
        vc.addVertex(m, x3, y3, 0).setColor(argb);
        vc.addVertex(m, x3, y3, 0).setColor(argb);
        vc.addVertex(m, x2, y2, 0).setColor(argb);
        vc.addVertex(m, x1, y1, 0).setColor(argb);
        vc.addVertex(m, x0, y0, 0).setColor(argb);
    }
}
