package com.evandouard.hxh.client;

import com.evandouard.hxh.network.ControlTagPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * « Contrôlé Meruem (Pseudo/Illumi) » : avec assez de Gyo ou dans l'En, on lit qui tient une entité sous contrôle.
 * Contrôleur joueur : « (Pseudo/Personnage) » ; contrôleur créature : « (Personnage) ».
 */
public final class ControlTagRenderer {
    private static final int TIMEOUT = 50;

    private record Tag(ControlTagPayload data, long at) {}

    private static final Map<Integer, Tag> TAGS = new HashMap<>();

    private ControlTagRenderer() {}

    public static void update(ControlTagPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) TAGS.put(p.entityId(), new Tag(p, mc.level.getGameTime()));
    }

    /** Le texte du contrôleur, ou null (pas contrôlé, ou pas assez de Gyo / d'En pour le lire). */
    public static Component textFor(LivingEntity entity) {
        Tag t = TAGS.get(entity.getId());
        Minecraft mc = Minecraft.getInstance();
        if (t == null || mc.level == null || mc.player == null) return null;
        if (mc.level.getGameTime() - t.at > TIMEOUT) {
            TAGS.remove(entity.getId());
            return null;
        }
        boolean gyo = SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_CONTROL;
        boolean en = SensesClient.inLocalEn(entity) && SensesClient.localEnLevel() >= com.evandouard.hxh.nen.NenSenses.EN_SEE_CONTROL;
        if (!gyo && !en) return null;
        return label(entity.getName().getString(), t.data());
    }

    /** « Contrôlé X (Pseudo/Personnage) » ; sans personnage connu, le nom de la créature. */
    public static Component label(String victim, ControlTagPayload d) {
        String character = d.kit().isEmpty() ? d.name() : firstWord(Component.translatable("kit.hxh." + d.kit()).getString());
        String who = d.player().isEmpty() ? character : (character.equals(d.player()) ? d.player() : d.player() + "/" + character);
        return Component.translatable("hud.hxh.controlled_tag", victim, who);
    }

    private static String firstWord(String s) {
        int i = s.indexOf(' ');
        return i < 0 ? s : s.substring(0, i);
    }

    public static void render(LivingEntity entity, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || entity == mc.player || mc.options.hideGui || entity.isInvisible()) return;
        Component text = textFor(entity);
        if (text == null || entity.distanceToSqr(mc.player) > 32 * 32) return;
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() + 1.45, 0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.025f, -0.025f, 0.025f);
        Font font = mc.font;
        font.drawInBatch8xOutline(text.getVisualOrderText(), -font.width(text) / 2f, 0, 0xFFD58CFF, 0xFF101018, pose.last().pose(), buffers, light);
        pose.popPose();
    }
}
