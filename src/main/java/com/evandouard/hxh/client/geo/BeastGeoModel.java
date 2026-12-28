package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.HxHMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

/**
 * Modèle d'une bête du bestiaire : {@code beast_<type d'entité>} (géo, animations et texture générées par
 * tools/models/beast_*.py, rangées avec celles des personnages). La tête suit le regard (os {@code head}).
 */
public class BeastGeoModel<T extends LivingEntity & GeoAnimatable> extends GeoModel<T> {
    static String id(LivingEntity e) {
        return "beast_" + BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
    }

    @Override
    public ResourceLocation getModelResource(T e) {
        return NpcGeoModel.geo(id(e));
    }

    @Override
    public ResourceLocation getTextureResource(T e) {
        return NpcGeoModel.texture(id(e));
    }

    @Override
    public ResourceLocation getAnimationResource(T e) {
        return HxHMod.id("animations/entity/npc/" + id(e) + ".animation.json");
    }

    /**
     * Dernier état écrit sur la tête de chaque bête : {rotX, rotY, décalage X, décalage Y}. GeckoLib ne remet pas à
     * zéro un os qui n'a pas de keyframe de rotation dans l'animation en cours : sans ce suivi, le décalage du regard
     * s'ajoutait à chaque image et la tête tournait en boucle dès que la bête marchait (écart corps/tête non nul).
     */
    private final java.util.Map<T, float[]> lastHead = new java.util.WeakHashMap<>();

    @Override
    public void setCustomAnimations(T e, long instanceId, AnimationState<T> state) {
        GeoBone head = getAnimationProcessor().getBone("head");
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        if (head == null || data == null) return;
        // GeckoLib donne tête − corps sans le ramener dans ±180° : au passage ±180° (un chien qui pivote vite sur
        // lui-même), l'écart saute à ~360° et le clamp collait la tête à fond d'un côté. On le ramène d'abord.
        float yaw = Mth.clamp(Mth.wrapDegrees(data.netHeadYaw()), -50f, 50f) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(Mth.wrapDegrees(data.headPitch()), -40f, 40f) * Mth.DEG_TO_RAD * 0.6f;
        float[] last = lastHead.computeIfAbsent(e, k -> new float[4]);
        float rx = head.getRotX(), ry = head.getRotY();
        // os non réécrit par l'animation depuis notre dernier passage : on retire d'abord notre ancien décalage
        if (rx == last[0] && ry == last[1]) {
            rx -= last[2];
            ry -= last[3];
        }
        rx += pitch;
        ry += yaw;
        head.setRotX(rx);
        head.setRotY(ry);
        last[0] = rx;
        last[1] = ry;
        last[2] = pitch;
        last[3] = yaw;
    }
}
