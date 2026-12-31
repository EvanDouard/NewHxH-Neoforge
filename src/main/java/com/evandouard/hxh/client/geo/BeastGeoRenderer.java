package com.evandouard.hxh.client.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Rendu GeckoLib des bêtes (renard-ours, Mike, Great Stamp, aigle-araignée, singe à visage humain, fourmi-chimère,
 * Kiriko). GeckoLib applique déjà l'attribut d'échelle de l'entité ; on ajoute la demi-taille des petits et, au
 * besoin, un facteur propre au modèle (Mike : modèle à taille réelle, compensé de son attribut ×3).
 */
public class BeastGeoRenderer<T extends LivingEntity & GeoAnimatable> extends GeoEntityRenderer<T> {
    private final float modelScale;

    public BeastGeoRenderer(EntityRendererProvider.Context context, float shadow, float modelScale) {
        super(context, new BeastGeoModel<>());
        this.shadowRadius = shadow;
        this.modelScale = modelScale;
    }

    public static <T extends LivingEntity & GeoAnimatable> EntityRendererProvider<T> of(float shadow) {
        return ctx -> new BeastGeoRenderer<>(ctx, shadow, 1f);
    }

    public static <T extends LivingEntity & GeoAnimatable> EntityRendererProvider<T> of(float shadow, float modelScale) {
        return ctx -> new BeastGeoRenderer<>(ctx, shadow, modelScale);
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight) {
        float s = modelScale * (entity.isBaby() ? 0.5f : 1f);
        if (s == 1f) {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            auraPass(entity, entityYaw, partialTick, poseStack, bufferSource);
        } else {
            poseStack.pushPose();
            poseStack.scale(s, s, s);
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            auraPass(entity, entityYaw, partialTick, poseStack, bufferSource);
            poseStack.popPose();
        }
        // GeckoLib ne publie pas l'évènement vanilla : chiffres de dégâts et de soin dessinés ici
        com.evandouard.hxh.client.DamageNumberRenderer.render(entity, poseStack, bufferSource, partialTick);
    }

    /** Lueur d'aura (voir {@link GeoAura}) : seconde passe sans ombre ni nom. */
    private void auraPass(T e, float yaw, float pt, com.mojang.blaze3d.vertex.PoseStack ps,
                          net.minecraft.client.renderer.MultiBufferSource src) {
        float sh = this.shadowRadius;
        this.shadowRadius = 0f;
        GeoAura.render(e, pt, ps, src, buf -> super.render(e, yaw, pt, ps, buf, GeoAura.light()));
        this.shadowRadius = sh;
    }

    @Override
    public net.minecraft.client.renderer.RenderType getRenderType(T a, net.minecraft.resources.ResourceLocation tex,
            @org.jetbrains.annotations.Nullable net.minecraft.client.renderer.MultiBufferSource b, float pt) {
        return GeoAura.inPass() ? GeoAura.glowType() : super.getRenderType(a, tex, b, pt);
    }

    @Override
    protected boolean shouldShowName(T e) {
        return !GeoAura.inPass() && super.shouldShowName(e);
    }
}
