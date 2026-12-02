package com.evandouard.hxh.client;

import com.evandouard.hxh.control.PlayerDoubleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;

/** Double d'un joueur contrôlé : modèle du joueur avec sa peau (ou celle par défaut), son armure et ses objets en main. */
public class PlayerDoubleRenderer extends HumanoidMobRenderer<PlayerDoubleEntity, PlayerModel<PlayerDoubleEntity>> {
    private final PlayerModel<PlayerDoubleEntity> wide;
    private final PlayerModel<PlayerDoubleEntity> slim;

    public PlayerDoubleRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.wide = this.model;
        this.slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
    }

    @Override
    public void render(PlayerDoubleEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        var id = entity.owner();
        var connection = Minecraft.getInstance().getConnection();
        var info = id.isEmpty() || connection == null ? null : connection.getPlayerInfo(id.get());
        this.model = info != null && info.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? slim : wide;
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PlayerDoubleEntity entity) {
        var id = entity.owner();
        if (id.isEmpty()) return DefaultPlayerSkin.getDefaultTexture();
        var connection = Minecraft.getInstance().getConnection();
        var info = connection == null ? null : connection.getPlayerInfo(id.get());
        return info != null ? info.getSkin().texture() : DefaultPlayerSkin.get(id.get()).texture();
    }
}
