package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.mob.CharacterEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * Modèle des personnages en mob : mêmes fichiers que le PNJ du même nom (voir {@link NpcGeoModel}). En combat,
 * texture d'expression {@code <id>_froid} si elle existe (regard d'assassin de Killua).
 */
public class CharacterGeoModel extends GeoModel<CharacterEntity> {
    private static final java.util.Map<ResourceLocation, Boolean> NEON = new java.util.HashMap<>();

    @Override
    public ResourceLocation getModelResource(CharacterEntity e) {
        return NpcGeoModel.geo(e.modelId());
    }

    @Override
    public ResourceLocation getTextureResource(CharacterEntity e) {
        // Godspeed : variante néon du modèle (même modèle, contours et lignes de néon bleu), si le personnage en a une
        var speed = e.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
        if (speed != null && speed.getAmplifier() >= 2) {
            ResourceLocation neon = NpcGeoModel.texture(e.modelId() + "_neon");
            if (NEON.computeIfAbsent(neon, r -> Minecraft.getInstance().getResourceManager().getResource(r).isPresent())) return neon;
        }
        if (e.isAggressive()) {
            ResourceLocation cold = NpcGeoModel.texture(e.modelId() + "_froid");
            if (Minecraft.getInstance().getResourceManager().getResource(cold).isPresent()) return cold;
        }
        return NpcGeoModel.texture(e.modelId());
    }

    @Override
    public ResourceLocation getAnimationResource(CharacterEntity e) {
        return HxHMod.id("animations/entity/npc/" + e.modelId() + ".animation.json");
    }

    @Override
    public void setCustomAnimations(CharacterEntity e, long instanceId, AnimationState<CharacterEntity> state) {
        GeoBone head = getAnimationProcessor().getBone("head");
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (data == null) return;
        // coup en cours (poses à la Epic Fight) : il oriente aussi la tête
        if (com.evandouard.hxh.client.CombatAnimClient.applyToBones(getAnimationProcessor(), e, state.getPartialTick(),
                data.headPitch(), data.netHeadYaw())) return;
        // méditation / prière : la tête suit l'animation (inclinaison), pas le regard
        if (com.evandouard.hxh.mob.HeldPoses.of(e) != null) return;
        if (head != null) {
            head.setRotX(Mth.wrapDegrees(data.headPitch()) * Mth.DEG_TO_RAD);
            head.setRotY(Mth.wrapDegrees(data.netHeadYaw()) * Mth.DEG_TO_RAD); // jamais plus d'un demi-tour
        }
    }
}
