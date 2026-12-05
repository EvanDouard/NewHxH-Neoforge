package com.evandouard.hxh.client.geo;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.item.KiteWeaponItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Modèles des armes de Crazy Slots tenues en main : {@code summon_kw_<nom>} (générés par tools/models/kite_weapons.py). */
public class KiteWeaponModel extends GeoModel<KiteWeaponItem> {
    private static String id(KiteWeaponItem i) {
        return "summon_kw_" + i.modelName();
    }

    @Override
    public ResourceLocation getModelResource(KiteWeaponItem i) {
        return NpcGeoModel.geo(id(i));
    }

    @Override
    public ResourceLocation getTextureResource(KiteWeaponItem i) {
        return NpcGeoModel.texture(id(i));
    }

    @Override
    public ResourceLocation getAnimationResource(KiteWeaponItem i) {
        return HxHMod.id("animations/entity/npc/" + id(i) + ".animation.json");
    }
}
