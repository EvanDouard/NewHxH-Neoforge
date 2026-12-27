package com.evandouard.hxh.client;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.client.ci.CiAutopilot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Point d'entrée côté client uniquement.
 */
@Mod(value = HxHMod.MODID, dist = Dist.CLIENT)
public final class HxHClient {
    public HxHClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, HxHClientConfig.SPEC);
        NenClient.register(modEventBus);
        MinimapClient.register(modEventBus);
        PoseEditor.register(modEventBus);
        Studio.register(modEventBus);
        LevelTagRenderer.register();
        JajankenFx.register();
        KickJajankenClient.register();
        KickCamClient.register();
        GyoBrightness.register();
        DisguiseClient.register();
        DamageNumberRenderer.register();
        CombatAnimClient.register();
        FearClient.register();
        FearClient.registerLayers(modEventBus);
        ControlBarHud.register(modEventBus);
        StateHud.register(modEventBus);
        AirJumpClient.register();
        ControlStruggleClient.register();
        NenFxClient.register();
        CiAutopilot.initIfRequested();
    }
}
