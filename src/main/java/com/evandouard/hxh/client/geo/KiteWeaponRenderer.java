package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.client.CombatAnimClient;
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
    private static final float[] HELD = {1.1f, 4.2f, 1.2f, 2.2f, 1.15f, 1.25f, 0.5f, 0.95f, 1.35f, 1.4f};
    private static final float[] LENGTH = {50, 80, 54, 99, 58, 56, 24, 40, 60, 48};
    /** Armes à feu et arc : tenus à l'horizontale (première personne). */
    private static final boolean[] GUN = {false, false, false, true, false, true, false, false, false, true};
    /**
     * Troisième personne : angle d'inclinaison de l'arme dans le repère de la main, réglé avec la pose du bras
     * ({@code CombatAnimClient.held}) : inclinaison dans le monde = cet angle + l'élévation du bras vers l'avant.
     * 0 : l'arme pointe vers l'avant ; 90 : debout, le devant du modèle vers l'avant.
     */
    private static final float[] TILT = {19.5f, 138f, 30f, 50f, 14.5f, 0f, 19.5f, 33f, 34.5f, 64f};
    /** Lacet (degrés) autour de l'axe vertical de la main : négatif = le bout de l'arme part vers l'intérieur. */
    private static final float[] YAW = {0, -38f, 0, -12f, 0, 0, 0, 0, 0, 0};
    /** Décalage de l'arme le long de son axe (px du modèle) : la faux est tenue au tiers de son manche, côté lame. */
    private static final float[] SLIDE = {0, 14f, 0, 0, 0, 0, 0, 0, 0, 0};
    /** Décalage dans le repère de la main (blocs) : x vers l'extérieur, y vers l'avant, z vers l'épaule. */
    private static final float[][] SHIFT = {
            {0, 0, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0.02f, 0.05f}, {0, 0, 0}, {0, 0.05f, 0}, {0, 0, 0}, {0, 0.1f, 0.05f}, {0, 0, 0}, {0.10f, 0.04f, 0.80f}};

    public KiteWeaponRenderer() {
        super(new KiteWeaponModel());
    }

    /** Réglage fixe par arme (3e personne), issu de l'outil de pose : rotation X, Y, Z (degrés) puis décalage x, y, z (blocs, repère main), avant la pose du code. */
    private static final float[][] ADJ3 = {
            {-20f, 0f, 0f, 0f, -0.20f, 0.10f},
            {104f, 60f, 0f, 0.30f, 0f, -0.10f},
            {-30f, 0f, -10f, 0f, 0f, 0.10f},
            {-50f, 0f, 0f, 0f, -0.01f, 0f},
            {0f, 90f, 20f, 0f, 0.04f, 0.10f},
            {0f, 180f, 20f, 0f, 0.04f, 0.10f},
            {0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0},
            {-30f, 0f, 0f, 0f, 0f, 0.10f},
            {58f, 170f, 150f, -0.60f, -0.90f, 0.60f}};

    /** Réglage fixe par arme (1re personne), même format que {@link #ADJ3}. */
    private static final float[][] ADJ1 = {
            {0, 0, 0, 0, 0, 0},
            {-60f, 40f, 0f, 0f, 0.30f, 0.40f},
            {0, 0, 0, 0, 0, 0},
            {0f, -20f, 0f, 0f, 0.20f, 0f},
            {30f, 100f, 0f, 0f, 0.10f, 0.10f},
            {-10f, 180f, 0f, 0f, 0.30f, 0.10f},
            {0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, 0, 0}};

    /** Réglage en direct (outil de pose, touche ]) : décalage puis rotation de l'arme dans le repère de la main, avant la pose du code. */
    private static void applyEditor(PoseStack ps, ItemDisplayContext ctx, int weapon) {
        int tab = switch (ctx) {
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> 6;
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> 7;
            default -> -1;
        };
        if (tab < 0) return;
        if (tab == 7) {
            float[] a = ADJ1[weapon];
            ps.translate(a[3], a[4], a[5]);
            ps.mulPose(Axis.ZP.rotationDegrees(a[2]));
            ps.mulPose(Axis.YP.rotationDegrees(a[1]));
            ps.mulPose(Axis.XP.rotationDegrees(a[0]));
        }
        if (tab == 6) {
            float[] a = ADJ3[weapon];
            ps.translate(a[3], a[4], a[5]);
            ps.mulPose(Axis.ZP.rotationDegrees(a[2]));
            ps.mulPose(Axis.YP.rotationDegrees(a[1]));
            ps.mulPose(Axis.XP.rotationDegrees(a[0]));
            if (weapon == 1) {
                // faux : tenue de repos -> pose finale du geste, dosée par la rotation du bras (voir CombatAnimClient.itemBlend)
                float b = CombatAnimClient.itemBlend;
                // chargement (b = 0,5) : réglage de l'éditeur ajouté en plus ; dosé en triangle 0 -> 1 -> 0 entre repos, chargement et coup final
                float c = 1f - Math.abs(b - 0.5f) * 2f;
                ps.translate(0.52f * c, -0.02f * c, -0.14f * c);
                ps.mulPose(Axis.ZP.rotationDegrees(-40f * c));
                ps.mulPose(Axis.YP.rotationDegrees(-20f * c));
                ps.translate(0.6f * b, 1.1f * b, -0.1f * b);
                ps.mulPose(Axis.ZP.rotationDegrees(20f * (1f - b)));
                ps.mulPose(Axis.YP.rotationDegrees(-20f));
                ps.mulPose(Axis.XP.rotationDegrees(27f * b));
            }
        }
        float[] v = com.evandouard.hxh.client.PoseEditor.V[tab];
        ps.translate(v[3], v[4], v[5]);
        ps.mulPose(Axis.ZP.rotationDegrees(v[2]));
        ps.mulPose(Axis.YP.rotationDegrees(v[1]));
        ps.mulPose(Axis.XP.rotationDegrees(v[0]));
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
        applyEditor(ps, ctx, i);
        switch (ctx) {
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> {
                // repère de la main : +Y de l'objet va vers l'avant ; X de 90° le met debout, l'avant du modèle vers l'avant
                ps.translate(SHIFT[i][0], SHIFT[i][1], SHIFT[i][2]);
                ps.mulPose(Axis.ZP.rotationDegrees(YAW[i]));
                ps.mulPose(Axis.XP.rotationDegrees(TILT[i]));
                ps.scale(s, s, s);
                ps.translate(0.0, SLIDE[i] / 16f, 0.0);
            }
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> {
                ps.translate(0.0, GUN[i] ? 0.02 : 0.12, 0.0);
                ps.mulPose(Axis.XP.rotationDegrees(GUN[i] ? 0f : -24f));
                ps.mulPose(Axis.YP.rotationDegrees(GUN[i] ? 8f : 0f));
                s *= i == 1 ? 0.22f : 0.6f; // la faux est immense : en vue subjective on n'en voit que le manche et un bout de lame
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
