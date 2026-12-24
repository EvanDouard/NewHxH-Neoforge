package com.evandouard.hxh.client;

import com.evandouard.hxh.fx.NenFx;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Petite caméra du coup de pied de base : à chaque kick, la caméra quitte les yeux du joueur, passe de trois quarts
 * avant sur son corps pendant l'animation (environ 0,8 s), puis revient en douceur. Le kick lui-même ne change pas :
 * il part toujours droit devant, d'après la visée. Réservé au joueur qui frappe ; ne s'enclenche pas pendant la
 * cinématique Kick &amp; Jajanken (qui a sa propre caméra).
 */
public final class KickCamClient {
    private KickCamClient() {}

    /** Durée du plan (ticks) et du retour (ticks). */
    static final int SHOT_TICKS = 14, RETURN_TICKS = 8;

    private static boolean active, returning;
    private static long start, retStart;
    private static int casterId = -1;
    private static Vec3 dir = new Vec3(0, 0, 1);
    private static Vec3 camPos, lookPos, pendingPos, retPos;
    private static float retYaw, retPitch, lastPt;
    private static CameraType saved;
    private static long lastFrame;

    static void register() {
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, KickCamClient::onAngles);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> stop());
    }

    /** Le serveur annonce un coup de pied : seul le joueur qui frappe déclenche la caméra. */
    static void onKick(NenFx.Payload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || p.source() != mc.player.getId()) return;
        if (!KickJajankenClient.idle()) return;
        casterId = p.source();
        Vec3 look = mc.player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        dir = flat.lengthSqr() > 1e-6 ? flat.normalize() : new Vec3(0, 0, 1); // direction du coup, figée au départ
        start = mc.level.getGameTime();
        if (returning) { // nouveau coup pendant le retour : on reprend la main sans sauter
            returning = false;
            active = true;
            return;
        }
        if (!active) {
            active = true;
            saved = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // le corps du joueur est dessiné pendant le plan
            camPos = saved.isFirstPerson() ? mc.player.getEyePosition() : null;
            lookPos = saved.isFirstPerson() ? mc.player.getEyePosition().add(look.scale(4)) : null;
        }
    }

    private static void finishReturn() {
        returning = false;
        restore();
        retPos = null;
    }

    private static void restore() {
        Minecraft mc = Minecraft.getInstance();
        if (saved != null) mc.options.setCameraType(saved);
        saved = null;
        camPos = null;
        lookPos = null;
    }

    static void stop() {
        returning = false;
        if (!active) return;
        active = false;
        restore();
    }

    /** Fin du plan : on glisse de la dernière position vers la caméra du joueur. */
    private static void endShot(Minecraft mc) {
        active = false;
        if (camPos == null || lookPos == null) {
            restore();
            return;
        }
        Vec3 v = lookPos.subtract(camPos);
        retYaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
        retPitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
        retPos = camPos;
        retStart = mc.level.getGameTime();
        returning = true;
    }

    /** Appelé en fin de {@code Camera.setup} (voir CameraMixin). */
    public static void afterCameraSetup(Camera cam) {
        Vec3 p = pendingPos;
        pendingPos = null;
        if (p != null && active) cam.setPosition(p);
        else if (returning && retPos != null) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            float k = returnProgress(mc);
            Vec3 target = saved != null && saved.isFirstPerson() ? mc.player.getEyePosition(lastPt) : cam.getPosition();
            cam.setPosition(retPos.lerp(target, k));
        }
    }

    private static float returnProgress(Minecraft mc) {
        float t = Mth.clamp((mc.level.getGameTime() - retStart + lastPt) / (float) RETURN_TICKS, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        pendingPos = null;
        lastPt = (float) event.getPartialTick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        if (returning) {
            if (mc.level.getGameTime() - retStart >= RETURN_TICKS) { finishReturn(); return; }
            float k = returnProgress(mc);
            event.setYaw(Mth.rotLerp(k, retYaw, event.getYaw()));
            event.setPitch(Mth.lerp(k, retPitch, event.getPitch()));
            return;
        }
        if (!active) return;
        if (!mc.player.isAlive() || !KickJajankenClient.idle()) { stop(); return; }
        float pt = (float) event.getPartialTick();
        float st = mc.level.getGameTime() - start + pt;
        if (st >= SHOT_TICKS) { endShot(mc); return; }
        Vec3 g = mc.player.getPosition(pt);
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        // plan de trois quarts avant, bas, qui tourne un peu vers le profil et se rapproche au moment de la jambe tendue
        float k = Mth.clamp(st / SHOT_TICKS, 0f, 1f);
        float ang = Mth.lerp(k, 0.75f, 0.2f);      // de l'avant-côté vers le profil
        float dist = Mth.lerp(Mth.sin(k * Mth.PI), 3.6f, 2.9f);
        Vec3 focus = g.add(dir.scale(0.7)).add(0, 0.95, 0);
        Vec3 want = focus.add(side.scale(dist * Mth.cos(ang))).add(dir.scale(dist * Mth.sin(ang))).add(0, 0.35, 0);
        HitResult hit = mc.level.clip(new ClipContext(focus, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS) {
            Vec3 d = want.subtract(focus);
            want = focus.add(d.normalize().scale(Math.max(0.5, hit.getLocation().distanceTo(focus) - 0.3)));
        }
        long nowNs = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (nowNs - lastFrame) / 1e9f);
        lastFrame = nowNs;
        if (camPos == null) {
            camPos = want;
            lookPos = focus;
        } else {
            camPos = camPos.lerp(want, 1f - (float) Math.exp(-dt * 12f));
            lookPos = lookPos.lerp(focus, 1f - (float) Math.exp(-dt * 16f));
        }
        pendingPos = camPos;
        Vec3 v = lookPos.subtract(camPos);
        event.setYaw((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z))));
    }
}
