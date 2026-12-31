package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.npc.NpcEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Rendu GeckoLib des personnages qui ont un modèle sur mesure (appelé par {@code NpcRenderer}). */
public class NpcGeoRenderer extends GeoEntityRenderer<NpcEntity> {
    public NpcGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new NpcGeoModel());
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(NpcEntity entity, float entityYaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
                       net.minecraft.client.renderer.MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        auraPass(entity, entityYaw, partialTick, poseStack, bufferSource);
    }

    /** Lueur d'aura (voir {@link GeoAura}) : seconde passe sans ombre ni nom. */
    private void auraPass(NpcEntity e, float yaw, float pt, com.mojang.blaze3d.vertex.PoseStack ps,
                          net.minecraft.client.renderer.MultiBufferSource src) {
        float sh = this.shadowRadius;
        this.shadowRadius = 0f;
        GeoAura.render(e, pt, ps, src, buf -> super.render(e, yaw, pt, ps, buf, GeoAura.light()));
        this.shadowRadius = sh;
    }

    @Override
    public net.minecraft.client.renderer.RenderType getRenderType(NpcEntity a, net.minecraft.resources.ResourceLocation tex,
            @org.jetbrains.annotations.Nullable net.minecraft.client.renderer.MultiBufferSource b, float pt) {
        return GeoAura.inPass() ? GeoAura.glowType() : super.getRenderType(a, tex, b, pt);
    }

    @Override
    protected boolean shouldShowName(NpcEntity e) {
        return !GeoAura.inPass() && super.shouldShowName(e);
    }
}
