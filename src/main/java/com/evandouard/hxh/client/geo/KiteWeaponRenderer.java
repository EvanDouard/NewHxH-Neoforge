package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.item.KiteWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/**
 * Dessine les armes de Crazy Slots tenues en main (première personne, troisième personne, joueur comme mob).
 * Le modèle a la prise à l'origine, le haut vers +Y et l'avant vers -Z ; ici on le met à l'échelle d'une main et on l'incline.
 */
public class KiteWeaponRenderer extends GeoItemRenderer<KiteWeaponItem> {
    /** Taille tenue (en blocs) de chaque arme, et sa longueur dans le modèle (pixels). */
    private static final float[] HELD = {1.0f, 1.8f, 1.1f, 1.0f, 1.1f, 1.1f, 0.5f, 0.9f, 1.2f, 1.1f};
    private static final float[] LENGTH = {50, 58, 54, 46, 58, 56, 24, 40, 60, 48};
    /** Armes à feu : le canon est tenu à l'horizontale, pas debout. */
    private static final boolean[] GUN = {false, false, false, true, false, false, false, false, false, true};

    public KiteWeaponRenderer() {
        super(new KiteWeaponModel());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof KiteWeaponItem w)) {
            super.renderByItem(stack, ctx, ps, buffers, light, overlay);
            return;
        }
        int i = Math.min(w.index(), HELD.length - 1);
        float s = HELD[i] / (LENGTH[i] / 16f); // échelle qui donne la taille tenue voulue
        ps.pushPose();
        ps.translate(0.5, 0.5, 0.5);
        switch (ctx) {
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                // repère de la main : +Y de l'objet va vers l'avant ; X de 90° le met debout, l'avant du modèle vers l'avant
                ps.translate(0, 0, 0);
                ps.mulPose(Axis.XP.rotationDegrees(GUN[i] ? 95f : 62f));
                ps.scale(s, s, s);
            }
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                ps.translate(0.0, GUN[i] ? 0.02 : 0.12, 0.0);
                ps.mulPose(Axis.XP.rotationDegrees(GUN[i] ? 0f : -24f));
                ps.mulPose(Axis.YP.rotationDegrees(GUN[i] ? 8f : 0f));
                s *= 1.15f;
                ps.scale(s, s, s);
            }
            case GUI -> {
                float g = 0.62f / (LENGTH[i] / 16f);
                ps.mulPose(Axis.XP.rotationDegrees(-12f));
                ps.mulPose(Axis.YP.rotationDegrees(GUN[i] ? -90f : -35f));
                ps.mulPose(Axis.ZP.rotationDegrees(GUN[i] ? 0f : 30f));
                ps.scale(g, g, g);
            }
            default -> ps.scale(s * 0.6f, s * 0.6f, s * 0.6f);
        }
        ps.translate(-0.5, -0.5, -0.5);
        super.renderByItem(stack, ctx, ps, buffers, light, overlay);
        ps.popPose();
    }
}
