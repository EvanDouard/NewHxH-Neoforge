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
 *   <li>B, projection : contre-plongée depuis le sol qui recule, la cible monte dans le ciel ;</li>
 *   <li>C, charge : coupe sur Gon, cadrage bas et de côté, qui se rapproche du poing ;</li>
 *   <li>F, descente : plan large de loin qui montre toute la hauteur de la chute, la cible retombe en tournant (rotation jouée pour tout le monde) ;</li>
 *   <li>E, fin de charge : plan serré sur le poing, jusqu'au coup ;</li>
 *   <li>D, impact : vue de côté sur le contact, puis G : la caméra file derrière la cible propulsée au loin.</li>
 * </ol>
 * La caméra ne traverse pas les blocs (lancer de rayon), les transitions sont adoucies sauf la coupe A/B → C, et tout
 * s'arrête proprement (étape de fin, déconnexion, lanceur mort, plus d'étape reçue depuis 10 s).
 */
public final class KickJajankenClient {
    private KickJajankenClient() {}

    private static boolean active;
    private static KickJajanken.Stage stage = KickJajanken.Stage.END;
    private static long stageStart, lastSignal;
    private static int stageLen = 1;
    private static int casterId = -1, targetId = -1;
    private static Vec3 dir = new Vec3(0, 0, 1);
    private static CameraType saved;
    private static Vec3 camPos, lookPos;
    private static boolean snap, blendIn;
    // retour en douceur vers la caméra du joueur après la fin de la cinématique
    private static boolean returning;
    private static long retStart;
    private static Vec3 retPos;
    private static float retYaw, retPitch, lastPt;
    private static final int RETURN_TICKS = 28;
    private static long lastFrame, lastLog = -1;
    // rotation de la cible pendant la descente (jouée chez tous les clients qui reçoivent l'étape)
    private static int spinId = -1, flyId = -1, riseId = -1;
    private static long riseStart;
    private static long spinStart;
    private static Vec3 spinAxis = new Vec3(1, 0, 0);

    /** Aucune cinématique Kick & Jajanken en cours (ni retour de caméra). */
    static boolean idle() {
        return !active && !returning;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, KickJajankenClient::onAngles);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, KickJajankenClient::onFov);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderGuiEvent.Post.class, KickJajankenClient::onGui);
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
        if (st == KickJajanken.Stage.PROJECTION) {
            Entity c = mc.level.getEntity(p.source()), t = mc.level.getEntity(p.target());
            if (c != null && t != null) {
                Vec3 d = t.position().subtract(c.position());
                d = new Vec3(d.x, 0, d.z);
                d = d.lengthSqr() > 1e-6 ? d.normalize() : new Vec3(0, 0, 1);
                spinAxis = new Vec3(-d.z, 0, d.x);
                riseId = p.target();
                riseStart = mc.level.getGameTime();
            }
        } else if (st == KickJajanken.Stage.FALL || st == KickJajanken.Stage.IMPACT || st == KickJajanken.Stage.END) riseId = -1;
        if (st == KickJajanken.Stage.IMPACT) {
            flyId = p.target();
            Entity c = mc.level.getEntity(p.source()), t = mc.level.getEntity(p.target());
            if (c != null && t != null) {
                Vec3 d = t.position().subtract(c.position());
                d = new Vec3(d.x, 0, d.z);
                if (d.lengthSqr() > 1e-6) d = d.normalize();
                else d = new Vec3(0, 0, 1);
                spinAxis = new Vec3(-d.z, 0, d.x);
            }
        } else if (st == KickJajanken.Stage.END) flyId = -1;
        if (p.source() != mc.player.getId()) return;
        if (st == KickJajanken.Stage.END) {
            endSmoothly();
            return;
        }
        long now = mc.level.getGameTime();
        if (returning) { // nouveau lancer pendant le retour : on reprend la main sans perdre la vue d'origine
            returning = false;
            active = true;
            camPos = null;
            lookPos = null;
        }
        if (!active) {
            active = true;
            saved = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); // le corps de Gon est dessiné
            // à la première personne, la caméra part des yeux du joueur et glisse vers le premier plan au lieu de sauter
            camPos = saved.isFirstPerson() ? mc.player.getEyePosition() : null;
            lookPos = saved.isFirstPerson() ? mc.player.getEyePosition().add(mc.player.getLookAngle().scale(6)) : null;
            blendIn = saved.isFirstPerson();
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
        snap = !blendIn && (st == KickJajanken.Stage.CHARGE || st == KickJajanken.Stage.IMPACT || st == KickJajanken.Stage.ACTION
                || st == KickJajanken.Stage.FALL || st == KickJajanken.Stage.CHARGE_END);
        if (st != KickJajanken.Stage.ACTION && st != KickJajanken.Stage.PROJECTION) blendIn = false;
        stage = st;
        stageLen = Math.max(1, p.duration());
        stageStart = now;
        lastSignal = now;
    }

    /** Fin normale : la caméra glisse de sa dernière position vers celle du joueur au lieu de sauter. */
    private static void endSmoothly() {
        Minecraft mc = Minecraft.getInstance();
        if (!active || camPos == null || lookPos == null || mc.level == null) {
            stop();
            return;
        }
        Vec3 v = lookPos.subtract(camPos);
        retYaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
        retPitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
        retPos = camPos;
        retStart = mc.level.getGameTime();
        returning = true;
        active = false;
        spinId = -1;
        flyId = -1;
        riseId = -1;
    }

    private static void finishReturn() {
        returning = false;
        Minecraft mc = Minecraft.getInstance();
        if (saved != null) mc.options.setCameraType(saved);
        saved = null;
        retPos = null;
        camPos = null;
        lookPos = null;
    }

    static void stop() {
        if (returning) finishReturn();
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getInstance();
        if (saved != null) mc.options.setCameraType(saved);
        saved = null;
        camPos = null;
        lookPos = null;
        spinId = -1;
        flyId = -1;
        riseId = -1;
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
            case PROJECTION -> { // B : contre-plongée depuis le sol, qui recule peu à peu pour suivre la cible dans le ciel
                look[0] = tp;
                float back = 8.0f + 0.9f * Math.min(st, 16f); // large : la cible dans le ciel ET l'horizon / le sol restent dans le champ
                return g.add(side.scale(back)).add(dir.scale(-3.0f)).add(0, 1.4f + 0.14f * Math.min(st, 16f), 0);
            }
            case CHARGE -> { // C : bas, de côté, qui se rapproche du poing
                float k = Mth.clamp(st / (float) stageLen, 0f, 1f);
                float e = k * k * (3f - 2f * k);
                Vec3 fist = g.add(dir.scale(0.35)).add(0, 1.05, 0); // la position est désormais réellement appliquée : cadrage large (Gon en pied puis buste)
                look[0] = fist;
                return g.add(side.scale(Mth.lerp(e, 4.6f, 3.1f))).add(dir.scale(Mth.lerp(e, -0.4f, 0.4f))).add(0, Mth.lerp(e, 0.6f, 1.1f), 0);
            }
            case FALL -> { // F : on ne voit que la cible qui retombe en tournoyant : la caméra, devant elle, descend avec elle
                // (toujours à ~9 blocs de la cible, un peu plus bas qu'elle : contre-plongée qui s'aplatit à mesure qu'elle tombe)
                look[0] = tp;
                Vec3 flat = new Vec3(tp.x, 0, tp.z);
                float camY = (float) Math.max(g.y + 1.0, tp.y - 3.5);
                return new Vec3(flat.x + dir.x * 6.5 + side.x * 1.6, camY, flat.z + dir.z * 6.5 + side.z * 1.6);
            }
            case CHARGE_END -> { // E : plan serré sur le poing jusqu'au coup, qui se resserre encore
                float k = Mth.clamp(st / (float) stageLen, 0f, 1f);
                Vec3 fist = g.add(dir.scale(0.55)).add(0, 1.1, 0);
                look[0] = fist;
                return g.add(side.scale(Mth.lerp(k, 3.0f, 2.3f))).add(dir.scale(Mth.lerp(k, 0.3f, 0.2f))).add(0, Mth.lerp(k, 1.0f, 1.1f), 0);
            }
            case IMPACT -> { // D : plan large (~5 blocs) de côté, sur le point de contact
                Vec3 contact = g.add(dir.scale(KickJajanken.CONTACT_DISTANCE)).add(0, 1.1, 0);
                look[0] = contact;
                return contact.add(side.scale(5.0f)).add(dir.scale(-1.2f)).add(0, 0.6f, 0); // plan large de trois quarts : poing et cible dans le champ
            }
            default -> { // D : la caméra file derrière la cible projetée
                look[0] = tp;
                return tp.add(dir.scale(-5.0f)).add(side.scale(2.6f)).add(0, 1.2f, 0);
            }
        }
    }

    private static Vec3 pendingPos;

    /** Appelé en fin de {@code Camera.setup} (voir CameraMixin) : impose la position calculée pendant l'événement d'angles. */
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
        if (returning) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) { finishReturn(); return; }
            if (mc.level.getGameTime() - retStart >= RETURN_TICKS) { finishReturn(); return; }
            float k = returnProgress(mc);
            event.setYaw(Mth.rotLerp(k, retYaw, event.getYaw()));
            event.setPitch(Mth.lerp(k, retPitch, event.getPitch()));
            return;
        }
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
                double d = Math.max(stage == KickJajanken.Stage.FALL ? 3.5 : 0.4, hit.getLocation().distanceTo(focus) - 0.3);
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
            float kf = 1f - (float) Math.exp(-dt * (stage == KickJajanken.Stage.FOLLOW ? 10f : stage == KickJajanken.Stage.FALL ? 30f : 9f));
            camPos = camPos.lerp(want, kf);
            lookPos = lookPos.lerp(look[0], 1f - (float) Math.exp(-dt * (stage == KickJajanken.Stage.FALL ? 40f : 12f)));
        }
        if (stage == KickJajanken.Stage.FALL && mc.level.getGameTime() % 4 == 0 && mc.level.getGameTime() != lastLog) {
            lastLog = mc.level.getGameTime();
            Entity tt = mc.level.getEntity(targetId);
            com.evandouard.hxh.HxHMod.LOGGER.info("[HxH] caméra chute : t={} cible={} pos cible={} caméra={} visée={}", String.format("%.1f", st),
                    tt == null ? "ABSENTE" : tt.getName().getString(), tt == null ? "-" : tt.position(), camPos, lookPos);
        }
        pendingPos = camPos; // NeoForge appelle cet événement DANS Camera.setup, qui replace ensuite la caméra : la position est appliquée par un mixin en fin de setup
        Vec3 v = lookPos.subtract(camPos);
        double h = Math.sqrt(v.x * v.x + v.z * v.z);
        event.setYaw((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        event.setPitch((float) -Math.toDegrees(Math.atan2(v.y, h)));
        // petit roulis sur l'impact, comme un coup de caméra
        // hitstop : image immobile ; puis secousse décroissante sur 8 ticks (2° au départ)
        if (stage == KickJajanken.Stage.IMPACT && st > KickJajanken.HITSTOP) {
            float a = Math.max(0f, 1f - (st - KickJajanken.HITSTOP) / 8f);
            event.setRoll(Mth.sin(st * 3.1f) * 2.0f * a);
            event.setPitch(event.getPitch() + Mth.cos(st * 2.3f) * 1.0f * a);
        }
    }

    /** Culbute de la cible pendant sa descente : deux tours autour du centre du corps, qui s'achèvent debout. */
    private static void onRenderLiving(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (flyId >= 0 && event.getEntity().getId() == flyId) { // éjectée : le corps se renverse vers l'arrière tant qu'elle file vite
            var en = event.getEntity(); // vitesse lue sur le déplacement réel (la cible est menée par position : sa vitesse propre est nulle)
            double ddx = en.getX() - en.xo, ddz = en.getZ() - en.zo;
            float sp = (float) Math.sqrt(ddx * ddx + ddz * ddz);
            if (sp > 0.6f) {
                float mid = event.getEntity().getBbHeight() * 0.5f;
                var ps = event.getPoseStack();
                ps.translate(0, mid, 0);
                ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(70f * Mth.clamp((sp - 0.6f) / 0.6f, 0f, 1f)), (float) spinAxis.x, 0f, (float) spinAxis.z));
                ps.translate(0, -mid, 0);
            }
            return;
        }
        if (riseId >= 0 && event.getEntity().getId() == riseId) { // décollage : le corps est cambré par le coup, puis se redresse en montant
            float t = mc.level.getGameTime() - riseStart + event.getPartialTick();
            float ang = 60f * (float) Math.exp(-t / 10f) + 8f * Mth.sin(t * 0.12f) * (1f - (float) Math.exp(-t / 20f)) * (float) Math.exp(-t / 70f);
            float mid = event.getEntity().getBbHeight() * 0.5f;
            var ps = event.getPoseStack();
            ps.translate(0, mid, 0);
            ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(ang), (float) spinAxis.x, 0f, (float) spinAxis.z));
            ps.translate(0, -mid, 0);
            return;
        }
        if (spinId < 0 || event.getEntity().getId() != spinId) return;
        float f = Mth.clamp((mc.level.getGameTime() - spinStart + event.getPartialTick()) / (float) KickJajanken.FALL_TICKS, 0f, 1f);
        float ang = 720f * f * f * (3f - 2f * f);
        float mid = event.getEntity().getBbHeight() * 0.5f;
        var ps = event.getPoseStack();
        ps.translate(0, mid, 0);
        ps.mulPose(new org.joml.Quaternionf().rotationAxis((float) Math.toRadians(ang), (float) spinAxis.x, 0f, (float) spinAxis.z));
        ps.translate(0, -mid, 0);
    }

    /**
     * Zoom modéré (jamais d'effet tunnel) : -12 % au plus pendant la charge, puis -15 % au plus sur le poing. À l'impact,
     * pas de zoom avant mais au contraire un FOV ouvert (+14 %, environ +10°) pendant le hitstop, qui revient en douceur.
     */
    private static void onFov(ViewportEvent.ComputeFov event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float st = mc.level.getGameTime() - stageStart + (float) event.getPartialTick();
        float k = switch (stage) {
            case CHARGE -> 1f - 0.12f * Mth.clamp(st / (float) stageLen, 0f, 1f);
            case CHARGE_END -> 0.88f - 0.03f * Mth.clamp(st / (float) stageLen, 0f, 1f);
            case IMPACT -> {
                float open = 1.14f;
                if (st < KickJajanken.HITSTOP + 1) yield Mth.lerp(Mth.clamp(st / 2f, 0f, 1f), 0.85f, open);
                yield Mth.lerp(Mth.clamp((st - KickJajanken.HITSTOP - 1) / 8f, 0f, 1f), open, 1f);
            }
            case FALL -> 1.08f; // un peu plus large pour embrasser la chute
            default -> 1f;
        };
        event.setFOV(event.getFOV() * k);
    }

    /** Traits de vitesse : 6 ticks pile au contact, centre vide pour ne pas masquer la collision. */
    private static void onGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (System.getProperty("hxh.ci.scenario") != null) { // diagnostic des captures de la CI : étape et positions à l'écran
            Entity gg = mc.level.getEntity(casterId), tt = mc.level.getEntity(targetId);
            String txt = "KJ " + stage + " st=" + (mc.level.getGameTime() - stageStart) + " cam=" + (camPos == null ? "-" : String.format("%.1f,%.1f,%.1f", camPos.x, camPos.y, camPos.z))
                    + " gon=" + (gg == null ? "-" : String.format("%.1f,%.1f,%.1f", gg.getX(), gg.getY(), gg.getZ()))
                    + " cible=" + (tt == null ? "-" : String.format("%.1f,%.1f,%.1f", tt.getX(), tt.getY(), tt.getZ()));
            event.getGuiGraphics().drawString(mc.font, txt, 4, 4, 0xFFFFFF00, true);
            Vec3 rp = mc.gameRenderer.getMainCamera().getPosition();
            event.getGuiGraphics().drawString(mc.font, String.format("camera reelle %.1f,%.1f,%.1f yaw=%.0f pitch=%.0f", rp.x, rp.y, rp.z,
                    mc.gameRenderer.getMainCamera().getYRot(), mc.gameRenderer.getMainCamera().getXRot()), 4, 16, 0xFF00FFFF, true);
        }
        if (stage != KickJajanken.Stage.IMPACT) return;
        float st = mc.level.getGameTime() - stageStart + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (st < 0 || st > 6) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        float alpha = 1f - st / 6f;
        int col = ((int) (alpha * 150) << 24) | 0xFFFFFF;
        float cx = w / 2f, cy = h / 2f, diag = (float) Math.sqrt(cx * cx + cy * cy);
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < 46; i++) {
            float ang = rnd.nextFloat() * Mth.TWO_PI;
            float r0 = diag * (0.42f + 0.3f * rnd.nextFloat()), len = diag * (0.15f + 0.3f * rnd.nextFloat());
            if (r0 + len > diag * 1.05f) len = diag * 1.05f - r0;
            var ps = g.pose();
            ps.pushPose();
            ps.translate(cx, cy, 0);
            ps.mulPose(com.mojang.math.Axis.ZP.rotation(ang));
            g.fill((int) r0, 0, (int) (r0 + len), 1 + (i % 3 == 0 ? 1 : 0), col);
            ps.popPose();
        }
    }
}
