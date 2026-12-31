package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.client.AuraClient;
import com.evandouard.hxh.client.AuraLayer;
import com.evandouard.hxh.client.NenFxClient;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Consumer;

/**
 * Lueur d'aura des modèles GeckoLib (personnages, PNJ, bêtes). Les rendus GeckoLib n'utilisent pas les couches
 * vanilla ({@link AuraLayer}) : on redessine donc le modèle une seconde fois, un peu agrandi, en lumière additive
 * et sans texture. Mêmes réglages que pour les joueurs : mêmes couleurs, mêmes modes (Zetsu, Ten, Ren, Ken, In…).
 */
public final class GeoAura {
    /** Vrai pendant la passe de lueur : le rendu y remplace la texture du modèle par du blanc lumineux. */
    private static boolean pass;

    private GeoAura() {
    }

    public static boolean inPass() {
        return pass;
    }

    public static RenderType glowType() {
        return RenderType.eyes(NenFxClient.WHITE);
    }

    /**
     * Dessine les couches de lueur de {@code e}. {@code draw} redessine le modèle dans le tampon donné (appel du
     * {@code super.render} du rendu, déjà placé dans la pile de poses du modèle).
     */
    public static void render(LivingEntity e, float partialTick, PoseStack pose, MultiBufferSource buffers,
                              Consumer<MultiBufferSource> draw) {
        if (pass || !e.hasData(ModAttachments.HUNTER)) return;
        AuraClient.Look look = AuraClient.look(e);
        if (look == null) return;
        HunterData data = e.getData(ModAttachments.HUNTER);
        float age = e.tickCount + partialTick;
        float cy = e.getBbHeight() / 2f;
        int rgb = look.color();
        pass = true;
        try {
            for (float[] sh : AuraLayer.shells(look, data, age)) {
                float i = sh[0];
                if (i <= 0.01f) continue;
                float r = ((rgb >> 16) & 0xFF) / 255f * i, g = ((rgb >> 8) & 0xFF) / 255f * i, b = (rgb & 0xFF) / 255f * i;
                pose.pushPose();
                pose.translate(0, cy, 0);
                pose.scale(sh[1], sh[1], sh[1]);
                pose.translate(0, -cy, 0);
                draw.accept(type -> new SummonGeoRenderer.Tint(buffers.getBuffer(type), r, g, b, 1f));
                pose.popPose();
            }
        } finally {
            pass = false;
        }
    }

    public static int light() {
        return LightTexture.FULL_BRIGHT;
    }
}
