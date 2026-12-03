package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.mob.CharacterEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Rendu GeckoLib des personnages en mob (Gon, Killua…). */
public class CharacterGeoRenderer extends GeoEntityRenderer<CharacterEntity> {
    public CharacterGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new CharacterGeoModel());
        this.shadowRadius = 0.45f;
    }

    /** GeckoLib ne publie pas l'évènement de rendu vanilla : l'étiquette du Gyo (niveau, vie, armure) est dessinée ici. */
    @Override
    public void render(CharacterEntity entity, float entityYaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        com.evandouard.hxh.client.LevelTagRenderer.render(entity, poseStack, bufferSource, packedLight);
        // GeckoLib ne publie pas l'évènement vanilla : sans cet appel, aucun chiffre (-N rouge, +N vert) sur les personnages
        com.evandouard.hxh.client.DamageNumberRenderer.render(entity, poseStack, bufferSource, partialTick);
    }
}
