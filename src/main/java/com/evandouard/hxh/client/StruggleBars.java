package com.evandouard.hxh.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Barre d'évasion d'une entité retenue (Chain Jail de Kurapika, aiguille d'Illumi, fils de Terpsichora…), dessinée
 * au-dessus d'elle : les autres joueurs voient la lutte, et savent quand la cible est sur le point de se libérer.
 */
public final class StruggleBars {
    private static final int CELLS = 20;
    /** Sans nouvelle du serveur depuis ce nombre de ticks, la barre disparaît (cible hors de portée, déconnectée…). */
    private static final int TIMEOUT = 100;

    private record Bar(int progress, int needed, long at) {}

    private static final Map<Integer, Bar> BARS = new HashMap<>();

    private StruggleBars() {}

    public static void update(int entityId, int progress, int needed) {
        Minecraft mc = Minecraft.getInstance();
        if (needed <= 0 || mc.level == null) BARS.remove(entityId);
        else BARS.put(entityId, new Bar(progress, needed, mc.level.getGameTime()));
    }

    /** Fraction remplie de la barre de cette entité, ou -1 s'il n'y en a pas. */
    public static float fraction(int entityId) {
        Bar b = BARS.get(entityId);
        return b == null ? -1f : Math.min(1f, b.progress / (float) b.needed);
    }

    public static void render(LivingEntity entity, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        Bar b = BARS.get(entity.getId());
        Minecraft mc = Minecraft.getInstance();
        if (b == null || mc.level == null || mc.options.hideGui || entity == mc.player) return;
        if (mc.level.getGameTime() - b.at > TIMEOUT) {
            BARS.remove(entity.getId());
            return;
        }
        int filled = Math.min(CELLS, Math.round(CELLS * b.progress / (float) b.needed));
        // plus la cible est proche de la liberté, plus la barre vire du violet au blanc
        int color = filled >= CELLS * 3 / 4 ? 0xFFFFFFFF : 0xFFB04CFF;
        Component bar = Component.literal("|".repeat(filled)).withColor(color)
                .append(Component.literal("|".repeat(CELLS - filled)).withColor(0xFF4A3A5A));
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() + 1.0, 0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.03f, -0.03f, 0.03f);
        Font font = mc.font;
        float x = -font.width(bar) / 2f;
        font.drawInBatch8xOutline(bar.getVisualOrderText(), x, 0, 0xFFFFFFFF, 0xFF101018, pose.last().pose(), buffers, light);
        pose.popPose();
    }
}
