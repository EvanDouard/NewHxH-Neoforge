package com.evandouard.hxh.client;

import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.KickJajanken;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Caméra cinématique de Kick &amp; Jajanken, côté client et seulement pour le lanceur. Le serveur envoie les étapes
 * ({@link KickJajanken.Stage}) ; la caméra se cale dessus en suivant les vraies positions de Gon et de la cible :
 * <ol>
 *   <li>A, action : Gon et sa cible de trois quarts pendant le coup de pied ;</li>
 *   <li>B, projection : la caméra monte avec la cible, très haut ;</li>
 *   <li>C, charge : coupe sur Gon, cadrage bas et de côté, qui se rapproche du poing ;</li>
 *   <li>F, descente : plan bas sur la cible qui retombe en tournant sur elle-même (la rotation est jouée pour tout le monde) ;</li>
 *   <li>E, fin de charge : plan serré sur le poing, jusqu'au coup ;</li>
 *   <li>D, impact : vue de côté sur le contact, puis G : la caméra file derrière la cible propulsée au loin.</li>
 * </ol>
 * La caméra ne traverse pas les blocs (lancer de rayon), les transitions sont adoucies sauf la coupe A/B → C, et tout
 * s'arrête proprement (étape de fin, déconnexion, lanceur mort, plus d'étape reçue depuis 10 s).
 */
final class KickJajankenClient {
    private KickJajankenClient() {}

    private static boolean active;
    private static KickJajanken.Stage stage = KickJajanken.Stage.END;
    private static long stageStart, lastSignal;
    private static int stageLen = 1;
    private static int casterId = -1, targetId = -1;
    private static Vec3 dir = new Vec3(0, 0, 1);
    private static CameraType saved;
    private static Vec3 camPos, lookPos;
    private static boolean snap;
    private static long lastFrame;
    // rotation de la cible pendant la descente (jouée chez tous les clients qui reçoivent l'étape)
    private static int spinId = -1;
    private static long spinStart;
    private static Vec3 spinAxis = new Vec3(1, 0, 0);

    static void register() {
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, KickJajankenClient::onAngles);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, KickJajankenClient::onFov);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, KickJajankenClient::onRenderLiving);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> stop());
    }

    /** Une étape arrive du serveur : on ne réagit que si c'est notre propre lanceur. */
    static void onStage(NenFx.Payload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        KickJajanken.Stage[] all = KickJajanken.Stage.values();
        if (p.size() < 0 || p.size() >= all.length) return;
        KickJajanken.Stage st = all[(int) p.size()];
        // la cible tourne sur elle-même pendant la descente, pour tous les spectateurs
        if (st == KickJajanken.Stage.FALL) {
            Entity c = mc.level.getEntity(p.source()), t = mc.level.getEntity(p.target());
            if (c != null && t != null) {
                Vec3 d = t.position().subtract(c.position());
                d = new Vec3(d.x, 0, d.z);
                if (d.lengthSqr() > 1e-6) d = d.normalize();
                else d = new Vec3(0, 0, 1);
                spinAxis = new Vec3(-d.z, 0, d.x);
                spinId = p.target();
                spinStart = mc.level.getGameTime();
            }
        } else if (st == KickJajanken.Stage.IMPACT || st == KickJajanken.Stage.END) {
            spinId = -1;
        }
        if (p.source() != mc.player.getId()) return;
        if (st == KickJajanken.Stage.END) {
            stop();
            return;
        }
        long now = mc.level.getGameTime();
        if (!active) {
            active = true;
            saved = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // le corps de Gon est dessiné
            camPos = null;
            lookPos = null;
        }
        if (st == KickJajanken.Stage.ACTION) {
            casterId = p.source();
            targetId = p.target();
            Entity c = mc.level.getEntity(casterId), t = mc.level.getEntity(targetId);
            if (c != null && t != null) {
                Vec3 d = t.position().subtract(c.position());
                d = new Vec3(d.x, 0, d.z);
                if (d.lengthSqr() > 1e-6) dir = d.normalize();
            }
        }
        // la coupe vers Gon (charge) et vers l'impact est volontaire : pas de glissement
        snap = st == KickJajanken.Stage.CHARGE || st == KickJajanken.Stage.IMPACT || st == KickJajanken.Stage.ACTION
                || st == KickJajanken.Stage.FALL || st == KickJajanken.Stage.CHARGE_END;
        stage = st;
        stageLen = Math.max(1, p.duration());
        stageStart = now;
        lastSignal = now;
    }

    static void stop() {
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (saved != null) mc.options.setCameraType(saved);
        saved = null;
        camPos = null;
        lookPos = null;
        spinId = -1;
    }

    private static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.level.getGameTime() - lastSignal > 200) stop();
    }

    // ---------- Cadrages ----------

    private static Vec3 cameraWanted(Minecraft mc, float pt, float st, Vec3[] look) {
        Entity c = mc.level.getEntity(casterId), t = mc.level.getEntity(targetId);
        if (c == null) return null;
        Vec3 g = c.getPosition(pt);
        Vec3 tp = t == null ? g.add(dir.scale(2)) : t.getPosition(pt).add(0, t.getBbHeight() * 0.5, 0);
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        switch (stage) {
            case ACTION -> { // A : Gon et la cible de trois quarts, légèrement en orbite
                Vec3 mid = g.add(0, 1.0, 0).lerp(tp, 0.5);
                float a = 0.3f + 0.012f * st;
                look[0] = mid;
                return mid.add(side.scale(4.6f * Mth.cos(a))).add(dir.scale(-3.2f * Mth.sin(a))).add(0, 1.0, 0);
            }
            case PROJECTION -> { // B : la caméra monte avec la cible, en retrait
                look[0] = tp;
                return tp.add(side.scale(4.6f)).add(dir.scale(-3.2f)).add(0, -0.5f + Math.min(2.2f, 0.12f * st), 0);
            }
            case CHARGE -> { // C : bas, de côté, qui se rapproche du poing
                float k = Mth.clamp(st / (float) stageLen, 0f, 1f);
                float e = k * k * (3f - 2f * k);
                Vec3 fist = g.add(dir.scale(0.5)).add(0, 1.05, 0);
                look[0] = fist;
                return g.add(side.scale(Mth.lerp(e, 3.2f, 1.7f))).add(dir.scale(Mth.lerp(e, 0.2f, 0.6f))).add(0, Mth.lerp(e, 0.5f, 0.85f), 0);
            }
            case FALL -> { // F : plan bas, de côté, sur la cible qui retombe en tournant
                look[0] = tp;
                Vec3 ground = g.add(dir.scale(KickJajanken.CONTACT_DISTANCE));
                return ground.add(side.scale(5.2f)).add(dir.scale(-1.8f)).add(0, 0.9f, 0);
            }
            case CHARGE_END -> { // E : plan serré sur le poing jusqu'au coup, qui se resserre encore
                float k = Mth.clamp(st / (float) stageLen, 0f, 1f);
                Vec3 fist = g.add(dir.scale(0.55)).add(0, 1.1, 0);
                look[0] = fist;
                return g.add(side.scale(Mth.lerp(k, 1.7f, 1.25f))).add(dir.scale(Mth.lerp(k, 1.0f, 0.5f))).add(0, Mth.lerp(k, 0.9f, 1.0f), 0);
            }
            case IMPACT -> { // D : de côté, trois-quarts, sur le point de contact
                Vec3 contact = g.add(dir.scale(KickJajanken.CONTACT_DISTANCE)).add(0, 1.1, 0);
                look[0] = contact;
                return contact.add(side.scale(3.4f)).add(dir.scale(-1.6f)).add(0, 0.5f, 0);
            }
            default -> { // D : la caméra file derrière la cible projetée
                look[0] = tp;
                return tp.add(dir.scale(-5.0f)).add(side.scale(2.6f)).add(0, 1.2f, 0);
            }
        }
    }

    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float pt = (float) event.getPartialTick();
        float st = mc.level.getGameTime() - stageStart + pt;
        Vec3[] look = new Vec3[1];
        Vec3 want = cameraWanted(mc, pt, st, look);
        if (want == null || look[0] == null) return;
        // la caméra ne traverse pas les blocs : on la ramène devant le premier obstacle entre le point regardé et elle
        Vec3 focus = look[0];
        Vec3 dirTo = want.subtract(focus);
        double dist = dirTo.length();
        if (dist > 1e-4) {
            HitResult hit = mc.level.clip(new ClipContext(focus, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = Math.max(0.4, hit.getLocation().distanceTo(focus) - 0.3);
                want = focus.add(dirTo.normalize().scale(d));
            }
        }
        // glissement fluide (sauf coupe) : on se rapproche de la position voulue au fil du temps réel
        long nowNs = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (nowNs - lastFrame) / 1e9f);
        lastFrame = nowNs;
        if (camPos == null || snap) {
            camPos = want;
            lookPos = look[0];
            snap = false;
        } else {
            float kf = 1f - (float) Math.exp(-dt * (stage == KickJajanken.Stage.FOLLOW ? 6f : 9f));
            camPos = camPos.lerp(want, kf);
            lookPos = lookPos.lerp(look[0], 1f - (float) Math.exp(-dt * 12f));
        }
        Camera cam = event.getCamera();
        cam.setPosition(camPos);
        Vec3 v = lookPos.subtract(camPos);
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        event.setYaw((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(v.y, h)));
        // petit roulis sur l'impact, comme un coup de caméra
        if (stage == KickJajanken.Stage.IMPACT) event.setRoll(Mth.sin(st * 2.8f) * 2.2f * Math.max(0f, 1f - st / 8f));
    }

    /** Culbute de la cible pendant sa descente : deux tours autour du centre du corps, qui s'achèvent debout. */
    private static void onRenderLiving(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        if (spinId < 0 || event.getEntity().getId() != spinId) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float f = Mth.clamp((mc.level.getGameTime() - spinStart + event.getPartialTick()) / (float) KickJajanken.FALL_TICKS, 0f, 1f);
        float ang = 720f * f * f * (3f - 2f * f);
        float mid = event.getEntity().getBbHeight() * 0.5f;
        var ps = event.getPoseStack();
        ps.translate(0, mid, 0);
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(ang), (float) spinAxis.x, 0f, (float) spinAxis.z));
        ps.translate(0, -mid, 0);
    }

    /** Zoom : léger resserrement pendant la charge, plus net à l'impact. */
    private static void onFov(ViewportEvent.ComputeFov event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float st = mc.level.getGameTime() - stageStart + (float) event.getPartialTick();
        float k = switch (stage) {
            case CHARGE -> 1f - 0.2f * Mth.clamp(st / (float) stageLen, 0f, 1f);
            case CHARGE_END -> 0.8f - 0.15f * Mth.clamp(st / (float) stageLen, 0f, 1f);
            case IMPACT -> 0.7f + 0.3f * Mth.clamp(st / 10f, 0f, 1f);
            default -> 1f;
        };
        event.setFOV(event.getFOV() * k);
    }
}
