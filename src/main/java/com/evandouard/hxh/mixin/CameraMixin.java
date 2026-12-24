package com.evandouard.hxh.mixin;

import com.evandouard.hxh.client.KickJajankenClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cinématique Kick &amp; Jajanken : l'événement d'angles de NeoForge part à l'intérieur de {@code Camera.setup}, qui place ensuite
 * la caméra derrière le joueur et écrase toute position posée dans l'événement. On impose la position en fin de {@code setup}.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Inject(method = "setup", at = @At("TAIL"))
    private void hxh$cinematicPosition(CallbackInfo ci) {
        KickJajankenClient.afterCameraSetup((Camera) (Object) this);
        com.evandouard.hxh.client.KickCamClient.afterCameraSetup((Camera) (Object) this);
    }
}
