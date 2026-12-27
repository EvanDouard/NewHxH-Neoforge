package com.evandouard.hxh.client;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.fx.NenFx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Dessine les effets du Nen ({@link NenFx}) avec des formes dessinées à la main (contour noir, aplats teintés),
 * sans particules de Minecraft : étoiles d'impact, chaînes maillon par maillon, éclairs, anneaux, aiguilles…
 */
public final class NenFxClient {
    private static ResourceLocation tex(String name) {
        return HxHMod.id("textures/fx/" + name + ".png");
    }

    static final ResourceLocation CARD = tex("card");
    static final ResourceLocation IMPACT = tex("impact"), SLASH = tex("slash"), RING = tex("ring"), ORB = tex("orb"),
            GLOW = tex("glow"), CHAIN = tex("chain_link"), CROSS = tex("cross"), CLAW = tex("claw"),
            NEEDLE = tex("needle"), WHITE = tex("white"), GLOW_HQ = tex("glow_hq"), STAR_HQ = tex("star_hq");
    private static final int LIGHT = 0xF000F0;
    private static final int INK = 0xFF111111;

    /** Un effet en cours. */
    static final class Fx {
        final NenFx.Kind kind;
        final int source, target;
        final Vec3 at;
        final float size;
        final int color, duration;
        final long start;
        final int seed;
        /** Aiguille : décalage du point d'impact sur la cible et direction de vol figés à l'impact. */
        Vec3 offset, dir;
        /** Godspeed : positions récentes du corps (et leur instant), pour des traînées qui suivent la trajectoire. */
        java.util.ArrayDeque<double[]> trail;
        /** Godspeed : images rémanentes (x, y, z, orientation, instant), style Sandevistan. */
        java.util.ArrayDeque<double[]> ghosts;
        boolean impactDone;
        /** Studio : instant (ticks du Studio) où l'effet démarre ; l'âge vient de l'horloge du Studio, pas du monde. */
        float studioStart;

        Fx(NenFx.Payload p, long start) {
            this.kind = p.kindEnum();
            this.source = p.source();
            this.target = p.target();
            this.at = new Vec3(p.x(), p.y(), p.z());
            this.size = p.size();
            this.color = p.color();
            this.duration = Math.max(1, p.duration());
            this.start = start;
            this.seed = (int) (start * 31 + p.source() * 17 + p.target() * 7 + p.kind());
        }
    }

    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static final List<Fx> PENDING = new ArrayList<>();
    /** Effets du Studio (outil de réglage) : dessinés avec l'horloge du Studio, jamais retirés par le jeu. */
    private static final List<Fx> STUDIO = new ArrayList<>();

    /** Studio : vide les effets du Studio. */
    public static void studioClear() {
        STUDIO.clear();
    }

    /** Studio : ajoute un effet qui démarre à l'instant {@code tStart} (ticks du Studio), dans la direction {@code dir} (ou celle du regard si null). */
    public static void studioAdd(NenFx.Payload p, Vec3 dir, float tStart) {
        Fx f = new Fx(p, 0);
        f.studioStart = tStart;
        f.dir = dir;
        STUDIO.add(f);
    }

    private NenFxClient() {}

    public static void register() {
        NenFx.clientHandler = NenFxClient::add;
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, NenFxClient::onRender);
        NeoForge.EVENT_BUS.addListener(RenderGuiLayerEvent.Pre.class, NenFxClient::onHandPass);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> { ACTIVE.clear(); STUDIO.clear(); });
        ImpactFrameClient.register();
        TimeSlowClient.register();
        EnDomeClient.register();
        ExamFogClient.register();
        AuraClient.register();
        PoseAnimClient.register();
    }

    private static void add(NenFx.Payload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (p.kindEnum() == NenFx.Kind.CLEAR) {
            if (p.size() > 2.5f) { // taille 3 : seulement les chaînes du lanceur
                ACTIVE.removeIf(f -> f.kind == NenFx.Kind.CHAIN && f.source == p.source());
                PENDING.removeIf(f -> f.kind == NenFx.Kind.CHAIN && f.source == p.source());
                return;
            }
            // taille 2 : tout ce qui est accroché au lanceur (changement de kit)
            boolean all = p.size() > 1.5f;
            Vec3 where = new Vec3(p.x(), p.y(), p.z());
            ACTIVE.removeIf(f -> (f.source == p.source()
                    && (all ? attachedToBody(f.kind) || f.kind == NenFx.Kind.CHARGE_ORB || f.kind == NenFx.Kind.JAJANKEN_CHARGE || f.kind == NenFx.Kind.SHIDORI || f.kind == NenFx.Kind.GUM_LINK || f.kind == NenFx.Kind.DOLL
                    || f.kind == NenFx.Kind.SPRITE
                    : f.kind == NenFx.Kind.CHARGE_ORB || f.kind == NenFx.Kind.JAJANKEN_CHARGE || f.kind == NenFx.Kind.SHIDORI || f.kind == NenFx.Kind.GUM_LINK || f.kind == NenFx.Kind.DOLL))
                    // changement de kit : les images posées au sol par ce personnage (démons, soldats…) partent aussi
                    || (all && f.kind == NenFx.Kind.SPRITE && f.source < 0 && f.at.distanceToSqr(where) < 30 * 30));
            return;
        }
        if (p.kindEnum() == NenFx.Kind.IMPACT_FRAME) {
            ImpactFrameClient.trigger(new Vec3(p.x(), p.y(), p.z()), p.duration());
            return;
        }
        if (p.kindEnum() == NenFx.Kind.MARK) {
            // repérage renouvelé : il remplace l'ancien au lieu de s'empiler
            ACTIVE.removeIf(f -> f.kind == NenFx.Kind.MARK && f.target == p.target());
            PENDING.removeIf(f -> f.kind == NenFx.Kind.MARK && f.target == p.target());
        }
        if (p.kindEnum() == NenFx.Kind.JAJANKEN_STRIKE) JajankenFx.onStrike(p);
        if (p.kindEnum() == NenFx.Kind.KICK_STAGE) { // pas d'image : seulement la caméra du lanceur
            KickJajankenClient.onStage(p);
            return;
        }
        if (p.kindEnum() == NenFx.Kind.KICK_CAM) { // pas d'image : seulement la caméra du joueur qui frappe
            KickCamClient.onKick(p);
            return;
        }
        ACTIVE.add(new Fx(p, fxNow(mc)));
    }

    /** Outil de réglage : vitesse des effets (1 = normal, 0,1 = dix fois plus lent) et pause. */
    public static float timeScale = 1f;
    public static boolean paused;
    private static double clockOffset, lastReal = -1;

    /** Temps (ticks) des effets : le temps du monde moins le retard accumulé par la pause et le ralenti. */
    private static long fxNow(Minecraft mc) {
        return (long) Math.floor(mc.level.getGameTime() - clockOffset);
    }

    /** Outil de réglage : remet les effets à vitesse normale. */
    public static void resetClock() {
        timeScale = 1f;
        paused = false;
    }

    /** Outil de réglage : lance un effet côté client seulement. */
    public static void preview(NenFx.Payload p) {
        add(p);
    }

    /** Outil de réglage : efface les effets rattachés à cette entité. */
    public static void clearFrom(int sourceId) {
        ACTIVE.removeIf(f -> f.source == sourceId);
        PENDING.removeIf(f -> f.source == sourceId);
    }

    /** Nombre d'effets en cours (client scripté de la CI). */
    public static int activeCount() {
        return ACTIVE.size();
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE.clear();
            return;
        }
        long now = fxNow(mc);
        ACTIVE.removeIf(f -> now - f.start > f.duration);
        if (ACTIVE.isEmpty() && PENDING.isEmpty() && timeScale == 1f && !paused) {
            clockOffset = 0;
            lastReal = -1;
        }
        // Godspeed fini (effet retiré, bu au lait, mort…) : l'électricité, les traînées et les images rémanentes disparaissent pour de bon,
        // même si on regardait en vue subjective à ce moment-là
        ACTIVE.removeIf(f -> f.kind == NenFx.Kind.CRACKLE && f.duration == com.evandouard.hxh.hatsu.Techniques.GODSPEED_TICKS
                && entity(f.source) instanceof LivingEntity le && !com.evandouard.hxh.hatsu.Techniques.inGodspeed(le));
        ACTIVE.addAll(PENDING);
        PENDING.clear();
    }


    // =====================================================================
    // Rendu
    // =====================================================================

    /** Effets tenus en main à dessiner après la main (boule chargée en vue subjective) : {Fx, âge}. */
    private static final List<Object[]> HAND_PASS = new ArrayList<>();
    private static Matrix4f handProj, handView;
    private static Camera handCam;
    private static float handPt;
    private static long handNow;
    private static float handProjX = 1f, handProjY = 1f;

    /**
     * Après la main : minecraft dessine la main par-dessus tout le monde, la boule tenue passait donc dessous.
     * On la redessine ici (premier calque de l'interface), avec la même caméra et la même perspective que le monde,
     * après avoir vidé la profondeur : elle est entièrement devant la main.
     */
    private static void onHandPass(RenderGuiLayerEvent.Pre event) {
        if (!event.getName().equals(VanillaGuiLayers.CAMERA_OVERLAYS) || HAND_PASS.isEmpty() || handCam == null || handProj == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var oldProj = new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix());
        var oldSort = com.mojang.blaze3d.systems.RenderSystem.getVertexSorting();
        com.mojang.blaze3d.systems.RenderSystem.clear(256, Minecraft.ON_OSX);
        com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(handProj, com.mojang.blaze3d.vertex.VertexSorting.DISTANCE_TO_ORIGIN);
        var mv = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.set(handView);
        com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
        try {
            Ctx c = new Ctx(new PoseStack(), mc.renderBuffers().bufferSource(), handCam, handPt, handNow);
            c.projX = handProjX;
            c.projY = handProjY;
            c.eventProj = new Matrix4f(handProj);
            for (Object[] e : HAND_PASS) {
                Fx hf = (Fx) e[0];
                if (hf.kind == NenFx.Kind.JAJANKEN_CHARGE) JajankenFx.charge(c, hf, (Float) e[1]);
                else if (hf.kind == NenFx.Kind.GON_BURST) gonBurst(c, hf, (Float) e[1]);
                else chargeOrb(c, hf, (Float) e[1]);
            }
            c.buffers.endBatch();
        } catch (RuntimeException ex) {
            HxHMod.LOGGER.warn("[HxH] Boule en main ignorée", ex);
        } finally {
            mv.popMatrix();
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            com.mojang.blaze3d.systems.RenderSystem.setProjectionMatrix(oldProj, oldSort);
            HAND_PASS.clear();
        }
    }

    private static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        HAND_PASS.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        // horloge des effets : le retard grandit pendant la pause ou le ralenti (outil de réglage)
        double real = mc.level.getGameTime() + pt;
        double dt = lastReal < 0 ? 0 : real - lastReal;
        lastReal = real;
        if (dt < 0 || dt > 10) dt = 0;
        clockOffset += paused ? dt : dt * (1.0 - timeScale);
        double vt = real - clockOffset;
        long vNow = (long) Math.floor(vt);
        pt = (float) (vt - vNow);
        Ctx c = new Ctx(event.getPoseStack(), mc.renderBuffers().bufferSource(), camera, pt, vNow);
        c.projX = event.getProjectionMatrix().m00();
        c.projY = event.getProjectionMatrix().m11();
        c.eventProj = new Matrix4f(event.getProjectionMatrix());
        c.deferHand = true;
        handProj = new Matrix4f(event.getProjectionMatrix());
        handView = new Matrix4f(event.getModelViewMatrix());
        handCam = camera;
        handPt = pt;
        handNow = vNow;
        handProjX = c.projX;
        handProjY = c.projY;
        Iterator<Fx> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Fx f = it.next();
            float age = c.now - f.start + pt;
            if (age > f.duration) continue;
            boolean edit = PoseEditor.fxApplies(f.source); // outil de réglage (onglet FX)
            if (edit) {
                c.pose.pushPose();
                PoseEditor.applyFx(c.pose, c.cam, pt);
            }
            try {
                draw(c, f, age);
            } catch (RuntimeException ex) {
                HxHMod.LOGGER.warn("[HxH] Effet {} ignoré", f.kind, ex);
                it.remove();
            } finally {
                if (edit) c.pose.popPose();
            }
        }
        // effets du Studio : âge = horloge du Studio − départ ; hors de leur durée, ils ne sont simplement pas dessinés
        for (Fx f : STUDIO) {
            float age = (float) (Studio.t - f.studioStart);
            if (age < 0 || age > f.duration) continue;
            try {
                draw(c, f, age);
            } catch (RuntimeException ex) {
                HxHMod.LOGGER.warn("[HxH] Effet du Studio {} ignoré", f.kind, ex);
            }
        }
        c.buffers.endBatch();
    }

    /** Contexte de dessin d'une image. */
    static final class Ctx {
        final PoseStack pose;
        final MultiBufferSource.BufferSource buffers;
        final Camera camera;
        final Vec3 cam;
        final float pt;
        final long now;
        /** Projection du monde (m00, m11) : dépend du champ de vision (Godspeed l'élargit). */
        float projX = 1f, projY = 1f;
        Matrix4f eventProj = new Matrix4f();
        /** Passe du monde : la boule tenue en vue subjective est dessinée plus tard, par-dessus la main. */
        boolean deferHand;

        Ctx(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float pt, long now) {
            this.pose = pose;
            this.buffers = buffers;
            this.camera = camera;
            this.cam = camera.getPosition();
            this.pt = pt;
            this.now = now;
        }
    }

    private static void draw(Ctx c, Fx f, float age) {
        float t = age / f.duration;
        // Effets accrochés au corps : invisibles quand le lanceur l'est (Texture Surprise, Zetsu…)
        if (attachedToBody(f.kind)) {
            Entity src = entity(f.source);
            if (src != null && src.isInvisible()) return;
        }
        switch (f.kind) {
            case IMPACT -> impact(c, f.at, f.size, f.color, t, f.seed, IMPACT);
            case SLASH -> impact(c, f.at, f.size, f.color, t, f.seed, SLASH);
            case SHOCKWAVE -> shockwave(c, f, t);
            case STRIKE_WAVE -> strikeWave(c, f, t);
            case ORB -> orb(c, f, age);
            case BOLT -> bolt(c, f, age);
            case CRACKLE -> crackle(c, f, age);
            case CHAIN -> chain(c, f, age);
            case HOLY_CHAIN -> holyChain(c, f, age);
            case NEEDLE -> needle(c, f, age);
            case FLARE -> flare(c, f, t);
            case JAJANKEN_CHARGE -> {
                if (c.deferHand && firstPerson(entity(f.source))) HAND_PASS.add(new Object[]{f, age});
                else JajankenFx.charge(c, f, age);
            }
            case JAJANKEN_STRIKE -> JajankenFx.strike(c, f, age);
            case GON_BURST -> {
                if (c.deferHand && firstPerson(entity(f.source))) HAND_PASS.add(new Object[]{f, age});
                else gonBurst(c, f, age);
            }
            case CHARGE_ORB -> {
                if (c.deferHand && firstPerson(entity(f.source))) HAND_PASS.add(new Object[]{f, age});
                else chargeOrb(c, f, age);
            }
            case QUAKE -> quake(c, f, age);
            case PALM_WAVE -> palmWave(c, f, t);
            case WARP_FIST -> warpFist(c, f, age);
            case NEEDLE_CROWN -> needleCrown(c, f, age);
            case PUPPET_STRINGS -> puppetStrings(c, f, age);
            case GUM_LINK -> gumLink(c, f, age);
            case DOLL -> doll(c, f, age);
            case CARD_BURST -> cardBurst(c, f, t);
            case SPRITE -> sprite(c, f, t);
            case MARK -> mark(c, f, age);
            case DISSOLVE -> dissolve(c, f, t);
            case DIVINATION -> divination(c, f, age);
            case DEBRIS -> debris(c, f, age);
            case TIME_SLOW -> timeSlow(c, f, age);
            case TIME_SPHERE -> timeSphere(c, f, age);
            case SHIDORI -> shidori(c, f, age);
            case BLAST_SPHERE -> blastSphere(c, f, age);
            case CLEAR, IMPACT_FRAME -> {}
        }
    }

    /**
     * Repérage : quatre crochets de visée face caméra autour du corps et une pointe qui flotte au-dessus de la tête,
     * en lumière vue à travers les murs. Fondu à l'apparition et dans la dernière seconde.
     */
    private static void mark(Ctx c, Fx f, float age) {
        Entity e = entity(f.target);
        if (!(e instanceof LivingEntity living) || !living.isAlive()) return;
        float alpha = Math.min(1f, age / 4f) * Math.min(1f, (f.duration - age) / 20f);
        if (alpha <= 0.02f) return;
        int rgb = f.color & 0xFFFFFF;
        Mesh3D.Ctx m = mesh(c);
        Vec3 mid = center(e, c.pt);
        Vec3 view = mid.subtract(c.cam);
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 up = new Vec3(0, 1, 0);
        float pulse = 1f + 0.06f * Mth.sin((c.now + c.pt) * 0.3f);
        double w = (e.getBbWidth() * 0.5 + 0.25) * pulse, h = (e.getBbHeight() * 0.5 + 0.2) * pulse;
        double arm = Math.min(w, h) * 0.55;
        // l'épaisseur suit la distance pour rester lisible de loin
        float r = (float) Math.max(0.025, view.length() * 0.0035);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                Vec3 corner = mid.add(right.scale(sx * w)).add(up.scale(sy * h));
                Mesh3D.tube(m, Mesh3D.xray(m), List.of(corner.subtract(right.scale(sx * arm)), corner,
                        corner.subtract(up.scale(sy * arm))), r, r, rgb, alpha, 5, false);
            }
        }
        double bob = 0.12 * Mth.sin((c.now + c.pt) * 0.2f);
        Vec3 tip = mid.add(0, h + 0.25 + bob, 0);
        Mesh3D.cone(m, Mesh3D.xray(m), tip.add(0, 0.4, 0), tip, r * 5f, rgb, alpha, 4, false);
    }

    /**
     * Verre de divination (point = fond du verre, taille = numéro du type) : une réaction par type, comme dans l'anime.
     * Renforcement : l'eau monte et déborde en coulant le long du verre. Émission : l'eau prend une couleur.
     * Matérialisation : des cristaux apparaissent dans l'eau. Transformation : le goût change (bulles qui pétillent).
     * Manipulation : la feuille tourne à la surface. Spécialisation : la feuille se fane et une spirale sombre monte.
     */
    private static void divination(Ctx c, Fx f, float age) {
        Mesh3D.Ctx m = mesh(c);
        int type = Math.round(f.size);
        int aura = f.color & 0xFFFFFF;
        float in = Math.min(1f, age / 15f), out = Math.min(1f, (f.duration - age) / 15f);
        float k = ease(in) * out;
        if (k <= 0.01f) return;
        float r = 0.15f;                          // rayon intérieur du verre (6 px de large)
        Vec3 bottom = f.at.add(0, 0.04, 0);
        double surf = 0.36;                       // hauteur de l'eau au repos
        int water = 0x6FB8FF;
        java.util.Random rnd = new java.util.Random(f.seed);
        switch (type) {
            case 0 -> { // Renforcement : l'eau monte au-dessus du bord et ruisselle
                double rise = surf + 0.16 * ease(in);
                Mesh3D.tube(m, Mesh3D.solid(m), List.of(bottom, bottom.add(0, rise, 0)), r, r, water, 0.55f * out, 14, true);
                Mesh3D.sphere(m, Mesh3D.solid(m), bottom.add(0, rise, 0), r * 1.02f, water, 0.55f * out, 8, 14,
                        d -> d.y > 0 ? 0.45f + 0.05f * Mth.sin(age * 0.5f + (float) d.x * 9) : 0.02f, true, false);
                for (int i = 0; i < 6; i++) {
                    double a = i / 6.0 * Math.PI * 2 + 0.3;
                    float ph = ((age * 0.04f) + i / 6f) % 1f;
                    Vec3 rim = bottom.add(Math.cos(a) * (r + 0.03), 0.44, Math.sin(a) * (r + 0.03));
                    Vec3 drop = rim.add(Math.cos(a) * 0.02, -0.44 * ph, Math.sin(a) * 0.02);
                    Mesh3D.tube(m, Mesh3D.solid(m), List.of(rim, drop), 0.012f, 0.02f, water, 0.6f * out, 5, true);
                }
            }
            case 5 -> { // Émission : la couleur se diffuse depuis le fond
                Mesh3D.tube(m, Mesh3D.solid(m), List.of(bottom, bottom.add(0, surf * ease(in), 0)), r * 0.98f, r * 0.98f, aura, 0.7f * out, 14, true);
                Mesh3D.sphere(m, Mesh3D.glow(m), bottom.add(0, surf * 0.5, 0), r * 1.3f, aura, 0.3f * k, 8, 10, null, false, true);
            }
            case 2 -> { // Matérialisation : cristaux qui se forment et flottent
                for (int i = 0; i < 6; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * r * 0.7;
                    double y = 0.08 + rnd.nextDouble() * 0.24 + 0.02 * Mth.sin(age * 0.1f + i);
                    Vec3 at = bottom.add(Math.cos(a) * d, y, Math.sin(a) * d);
                    Vec3 axis = new Vec3(rnd.nextDouble() - 0.5, 1, rnd.nextDouble() - 0.5).normalize().scale(0.05 * ease(in));
                    Mesh3D.cone(m, Mesh3D.solid(m), at, at.add(axis), 0.022f * ease(in), 0xE8F2FF, 0.95f * out, 4, true);
                    Mesh3D.cone(m, Mesh3D.solid(m), at, at.subtract(axis), 0.022f * ease(in), 0xE8F2FF, 0.95f * out, 4, true);
                }
                Mesh3D.sphere(m, Mesh3D.glow(m), bottom.add(0, surf * 0.5, 0), r * 1.2f, aura, 0.2f * k, 8, 10, null, false, true);
            }
            case 1 -> { // Transformation : le goût change — l'eau pétille de bulles qui montent
                for (int i = 0; i < 14; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * r * 0.8;
                    float ph = (age * (0.02f + 0.02f * rnd.nextFloat()) + rnd.nextFloat()) % 1f;
                    Vec3 at = bottom.add(Math.cos(a) * d, 0.04 + surf * ph, Math.sin(a) * d);
                    Mesh3D.sphere(m, Mesh3D.glow(m), at, 0.012f + 0.012f * rnd.nextFloat(), aura | 0x404040, k * (1 - ph * 0.5f), 4, 5, null, false, false);
                }
                // petites étoiles de goût au-dessus du verre
                for (int i = 0; i < 3; i++) {
                    Vec3 at = bottom.add(Mth.cos(age * 0.08f + i * 2.1f) * 0.22, 0.55 + 0.05 * Mth.sin(age * 0.2f + i), Mth.sin(age * 0.08f + i * 2.1f) * 0.22);
                    Mesh3D.sphere(m, Mesh3D.glow(m), at, 0.03f, aura, k, 4, 6, d -> 0.4f + 0.6f * (float) Math.pow(Math.abs(Math.sin((d.x + d.z) * 6)), 3), false, false);
                }
            }
            case 4, 3 -> { // Manipulation : la feuille tourne ; Spécialisation : elle se fane, spirale sombre
                boolean spec = type == 3;
                float spin = spec ? 0 : age * 0.12f;
                float wilt = spec ? ease(in) : 0f;
                int leaf = spec ? blend(0x4FA83A, 0x5A3A20, wilt) : 0x4FA83A;
                Vec3 centre = bottom.add(0, surf + 0.012 - 0.12 * wilt, 0);
                Vec3 dir = new Vec3(Mth.cos(spin), -0.6 * wilt, Mth.sin(spin)).normalize();
                Vec3 sideV = new Vec3(-dir.z, 0, dir.x);
                Mesh3D.sphere(m, Mesh3D.solid(m), centre, 0.11f, leaf, out, 6, 10,
                        d -> (float) (Math.abs(d.y) > 0.3 ? 0.08 : 1.0) * (1f - 0.55f * (float) Math.abs(d.dot(sideV))), true, false);
                Mesh3D.tube(m, Mesh3D.solid(m), List.of(centre.subtract(dir.scale(0.12)), centre.subtract(dir.scale(0.2))), 0.008f, 0.006f, 0x3A6A28, out, 4, true);
                if (spec) {
                    List<Vec3> spiral = new java.util.ArrayList<>();
                    for (int i = 0; i <= 30; i++) {
                        float q = i / 30f, a = q * Mth.TWO_PI * 2.5f + age * 0.2f;
                        spiral.add(bottom.add(Mth.cos(a) * 0.2 * (1 - q * 0.5), 0.2 + q * 0.7 * ease(in), Mth.sin(a) * 0.2 * (1 - q * 0.5)));
                    }
                    Mesh3D.tube(m, Mesh3D.glow(m), spiral, 0.02f, 0.005f, aura, 0.8f * k, 4, false);
                } else {
                    // remous à la surface autour de la feuille
                    Mesh3D.torus(m, Mesh3D.glow(m), bottom.add(0, surf + 0.01, 0), new Vec3(0, 1, 0), r * 0.85f, 0.006f, aura, 0.6f * k, 20, 4, false);
                }
            }
            default -> {}
        }
    }

    /** Éclats du sol : morceaux anguleux de la couleur du bloc, projetés en gerbe, qui retombent et rebondissent un peu. */
    private static void debris(Ctx c, Fx f, float age) {
        Mesh3D.Ctx m = mesh(c);
        java.util.Random rnd = new java.util.Random(f.seed);
        int n = Math.max(4, Math.round(f.size));
        int rgb = f.color & 0xFFFFFF;
        float fade = Math.min(1f, (f.duration - age) / 8f);
        for (int i = 0; i < n; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, sp = 0.06 + rnd.nextDouble() * 0.12, up = 0.18 + rnd.nextDouble() * 0.22;
            double tt = age;
            double y = up * tt - 0.02 * tt * tt;
            if (y < 0) y = Math.abs(Math.sin(tt * 0.5)) * 0.04; // posé au sol, petit rebond
            Vec3 at = f.at.add(Math.cos(a) * sp * Math.min(tt, up / 0.02 * 1.6), y, Math.sin(a) * sp * Math.min(tt, up / 0.02 * 1.6));
            float r = 0.05f + rnd.nextFloat() * 0.07f;
            float spin = (float) (tt * (0.3 + rnd.nextDouble() * 0.4));
            int shade = blend(rgb, i % 3 == 0 ? 0x000000 : 0xFFFFFF, i % 3 == 0 ? 0.25f : 0.08f);
            Mesh3D.sphere(m, Mesh3D.solid(m), at, r, shade, fade, 3, 4,
                    d -> 0.75f + 0.35f * Mth.sin((float) (d.x * 3 + d.y * 5 + d.z * 4) + spin), true, false);
        }
    }

    private static int blend(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return (r << 16) | (g << 8) | bl;
    }

    /**
     * Mort d'un mob : giclée d'encre (boules sombres qui enflent et s'écartent en se délitant), quelques gouttes qui
     * retombent, et un mince filet clair qui s'élève.
     */
    private static void dissolve(Ctx c, Fx f, float t) {
        Mesh3D.Ctx m = mesh(c);
        java.util.Random rnd = new java.util.Random(f.seed);
        float h = f.size;
        Vec3 mid = f.at.add(0, h * 0.45, 0);
        float fade = (float) Math.pow(1f - t, 1.4);
        float ease = 1f - (1f - t) * (1f - t);
        int puffs = 7;
        for (int i = 0; i < puffs; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, y = rnd.nextDouble() * 2 - 1;
            Vec3 dir = new Vec3(Math.cos(a), y * 0.6 + 0.25, Math.sin(a)).normalize();
            Vec3 at = mid.add(dir.scale(h * (0.15 + 0.45 * ease))).add(0, h * 0.15 * t, 0);
            float rad = h * (0.14f + 0.1f * rnd.nextFloat()) * (0.6f + 0.8f * ease);
            float ph = rnd.nextFloat() * 10f;
            Mesh3D.sphere(m, Mesh3D.solid(m), at, rad, f.color & 0xFFFFFF, 0.85f * fade, 8, 10,
                    d -> 1f + 0.18f * Mth.sin((float) (d.x * 5 + d.y * 4 + ph + t * 6)), true, false);
        }
        for (int i = 0; i < 5; i++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            double speed = h * (0.5 + rnd.nextDouble() * 0.6);
            Vec3 at = mid.add(Math.cos(a) * speed * t, h * 0.4 * t - h * 1.4 * t * t, Math.sin(a) * speed * t);
            Mesh3D.sphere(m, Mesh3D.solid(m), at, h * 0.04f, f.color & 0xFFFFFF, fade, 5, 6, null, true, false);
        }
        Vec3 wisp = mid.add(0, h * 0.9 * ease, 0);
        Mesh3D.sphere(m, Mesh3D.glow(m), wisp, h * 0.12f * (1f - t * 0.5f), 0xDDE6FF, 0.5f * fade, 6, 8, null, false, true);
    }

    // ---------- Positions ----------

    private static Entity entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return id < 0 || mc.level == null ? null : mc.level.getEntity(id);
    }

    private static Vec3 center(Entity e, float pt) {
        return e.getPosition(pt).add(0, e.getBbHeight() * 0.5, 0);
    }

    /** L'entité est celle d'où l'on regarde, en vue subjective. */
    static boolean firstPerson(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
    }

    /** Main droite (approximative) d'une entité : d'où partent chaînes, boules et aiguilles. */
    /** Droite de l'entité à l'horizontale (cap seul) : stable même en regardant droit en haut ou en bas. */
    static Vec3 horizontalRight(Entity e, float pt) {
        double r = e.getViewYRot(pt) * Mth.DEG_TO_RAD;
        return new Vec3(-Math.cos(r), 0, -Math.sin(r));
    }

    static Vec3 hand(Entity e, float pt) {
        if (firstPerson(e)) {
            // Vue subjective : là où l'on voit sa main à l'écran (devant, en bas à droite)
            // la droite vient du cap horizontal seul (pas du produit avec le regard, qui s'annule en visant le ciel ou le sol)
            Vec3 look = e.getViewVector(pt);
            Vec3 right = horizontalRight(e, pt);
            Vec3 up = right.cross(look).normalize();
            return e.getEyePosition(pt).add(look.scale(0.9)).add(right.scale(0.35)).add(up.scale(-0.17));
        }
        float yaw = e instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(pt);
        double r = yaw * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Math.sin(r), 0, Math.cos(r));
        Vec3 right = new Vec3(-Math.cos(r), 0, -Math.sin(r));
        double w = Math.max(0.6, e.getBbWidth());
        return e.getPosition(pt).add(0, e.getBbHeight() * 0.55, 0).add(right.scale(0.35 * w / 0.6)).add(forward.scale(0.3));
    }

    /** Distance de référence (blocs) et projection de référence (champ de vision 70°) du point d'écran de la main. */
    private static final double SCREEN_DEPTH = 0.9, REF_PROJ_Y = 1.428;

    /**
     * Point de la main en vue subjective, défini par sa place à l'ÉCRAN (coordonnées -1..1, x vers la droite, y vers le haut) :
     * il reste au même endroit quel que soit le champ de vision (le Godspeed l'élargit et ramenait l'effet vers le centre).
     */
    static Vec3 handOnScreen(Ctx c, double nx, double ny) {
        // Calcul exact avec les matrices réellement utilisées pour dessiner (modèle-vue : rotation de la caméra, balancement de la marche ;
        // projection : champ de vision du Godspeed) : le point d'écran (nx, ny) -> un point du monde, sans approximation sur les vecteurs de la caméra
        Matrix4f mv = new Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix());
        Matrix4f proj = c.eventProj;
        float px = proj.m00(), py = proj.m11();
        Vector3f view = new Vector3f((float) (nx * SCREEN_DEPTH / px), (float) (ny * SCREEN_DEPTH / py), (float) -SCREEN_DEPTH);
        Vector3f w = mv.invert().transformPosition(view);
        return c.cam.add(w.x(), w.y(), w.z());
    }

    /** Facteur de taille qui garde un effet de la main de la même taille à l'écran quel que soit le champ de vision. */
    static float handScale(Ctx c) {
        return (float) Mth.clamp(REF_PROJ_Y / c.projY, 0.5, 2.5);
    }

    /** Contexte des formes 3D ({@link Mesh3D}) pour ce dessin. */
    static Mesh3D.Ctx mesh(Ctx c) {
        return new Mesh3D.Ctx(c.pose, c.buffers, c.cam);
    }

    // ---------- Primitives ----------

    private static int a(int argb) { return argb >>> 24; }
    private static int r(int argb) { return (argb >> 16) & 255; }
    private static int g(int argb) { return (argb >> 8) & 255; }
    private static int b(int argb) { return argb & 255; }

    private static void vertex(VertexConsumer vc, Ctx c, Vec3 p, int color, float alpha, float u, float v) {
        PoseStack.Pose pose = c.pose.last();
        vc.addVertex(pose.pose(), (float) (p.x - c.cam.x), (float) (p.y - c.cam.y), (float) (p.z - c.cam.z))
                .setColor(r(color), g(color), b(color), Mth.clamp((int) (a(color) * alpha), 0, 255))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LIGHT)
                .setNormal(pose, 0f, 1f, 0f);
    }

    /** Quadrilatère p0 p1 p2 p3 (dans l'ordre), texture entière. */
    private static void quad(Ctx c, RenderType type, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int color, float alpha) {
        VertexConsumer vc = c.buffers.getBuffer(type);
        vertex(vc, c, p0, color, alpha, 0, 1);
        vertex(vc, c, p1, color, alpha, 1, 1);
        vertex(vc, c, p2, color, alpha, 1, 0);
        vertex(vc, c, p3, color, alpha, 0, 0);
    }

    private static final ResourceLocation DIGITS = tex("sprite_digits");

    /** Petit décalage vers la caméra (pour poser une image devant une autre). */
    private static Vec3 towardCam(Ctx c, Vec3 at, double d) {
        Vec3 v = c.cam.subtract(at);
        return v.lengthSqr() < 1e-6 ? Vec3.ZERO : v.normalize().scale(d);
    }

    /** Image face à la caméra prise dans une bande horizontale de texture (u0 → u1). */
    private static void billboardUV(Ctx c, RenderType type, Vec3 at, float half, float u0, float u1, int color, float alpha) {
        Quaternionf q = new Quaternionf(c.camera.rotation());
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        float[][] uv = {{u0, 1}, {u1, 1}, {u1, 0}, {u0, 0}};
        VertexConsumer vc = c.buffers.getBuffer(type);
        for (int i = 0; i < 4; i++) {
            Vector3f v = new Vector3f(corners[i][0] * half, corners[i][1] * half, 0).rotate(q);
            vertex(vc, c, at.add(v.x, v.y, v.z), color, alpha, uv[i][0], uv[i][1]);
        }
    }

    /** Image face à la caméra, tournée de {@code angle}. */
    private static void billboard(Ctx c, RenderType type, Vec3 at, float half, float angle, int color, float alpha) {
        Quaternionf q = new Quaternionf(c.camera.rotation()).rotateZ(angle);
        Vec3[] p = new Vec3[4];
        float[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            Vector3f v = new Vector3f(corners[i][0] * half, corners[i][1] * half, 0).rotate(q);
            p[i] = at.add(v.x, v.y, v.z);
        }
        quad(c, type, p[0], p[1], p[2], p[3], color, alpha);
    }

    /** Ruban face à la caméra de a à b (éclairs). */
    private static void ribbon(Ctx c, RenderType type, Vec3 a, Vec3 b, float width, int color, float alpha) {
        Vec3 d = b.subtract(a);
        Vec3 view = a.add(b).scale(0.5).subtract(c.cam);
        Vec3 side = d.cross(view);
        if (side.lengthSqr() < 1e-8) return;
        side = side.normalize().scale(width / 2);
        quad(c, type, a.subtract(side), b.subtract(side), b.add(side), a.add(side), color, alpha);
    }

    /** Maillon de chaîne centré en {@code at}, allongé selon {@code dir}, dans le plan (dir, n). */
    /** Maillon de chaîne en 3D : un anneau métallique ombré, dans le plan (dir, n). */
    private static void link(Ctx c, Vec3 at, Vec3 dir, Vec3 n, float length, float width, int color, float alpha) {
        Mesh3D.Ctx m = mesh(c);
        Vec3 axis = dir.cross(n);
        if (axis.lengthSqr() < 1e-6) return;
        // maillon allongé : deux demi-anneaux reliés (ici un anneau étiré par deux tores décalés)
        float major = Math.max(0.04f, width * 0.42f), minor = Math.max(0.012f, width * 0.14f);
        Vec3 off = dir.scale(Math.max(0f, length * 0.5f - major));
        int rgb = color & 0xFFFFFF;
        Mesh3D.torus(m, Mesh3D.solid(m), at.add(off), axis, major, minor, rgb, alpha, 12, 5, true);
        Mesh3D.torus(m, Mesh3D.solid(m), at.subtract(off), axis, major, minor, rgb, alpha, 12, 5, true);
    }

    /**
     * Maillon rectangulaire plat (Chain Jail) : un cadre de quatre barres épaisses dans le plan (dir, n) ; deux maillons voisins
     * sont tournés de 90° (l'un de face, l'autre de chant), comme une vraie chaîne à maillons carrés.
     */
    private static void squareLink(Ctx c, Vec3 at, Vec3 dir, Vec3 n, float length, float width, int color, float alpha) {
        Vec3 axis = dir.cross(n);
        if (axis.lengthSqr() < 1e-6) return;
        Vec3 d = dir.normalize(), nn = n.subtract(d.scale(n.dot(d))).normalize(), ax = axis.normalize();
        Mesh3D.Ctx m = mesh(c);
        float t = Math.max(0.025f, width * 0.24f);
        int rgb = color & 0xFFFFFF;
        var vc = Mesh3D.solid(m);
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            Mesh3D.box(m, vc, at.add(nn.scale(sgn * (width / 2 - t / 2))), d.scale(length / 2), nn.scale(t / 2), ax.scale(t / 2), rgb, alpha, true);
            Mesh3D.box(m, vc, at.add(d.scale(sgn * (length / 2 - t / 2))), d.scale(t / 2), nn.scale(width / 2), ax.scale(t / 2), rgb, alpha, true);
        }
    }

    /** Deux vecteurs perpendiculaires à {@code dir}. */
    private static Vec3[] normals(Vec3 dir) {
        Vec3 up = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 n1 = dir.cross(up).normalize();
        Vec3 n2 = dir.cross(n1).normalize();
        return new Vec3[]{n1, n2};
    }

    static float hash(int seed, int i) {
        int h = seed * 0x9E3779B1 + i * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        return (h & 0xFFFFFF) / (float) 0xFFFFFF;
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    // ---------- Effets ----------

    /** Étoile d'impact (ou croissant) : pop rapide puis s'efface, avec un halo coloré. */
    private static void impact(Ctx c, Vec3 at, float size, int color, float t, int seed, ResourceLocation texture) {
        float s = t < 0.25f ? Mth.lerp(t / 0.25f, 0.3f, 1.15f) : Mth.lerp((t - 0.25f) / 0.75f, 1.15f, 1.0f);
        float alpha = t < 0.6f ? 1f : 1f - (t - 0.6f) / 0.4f;
        float half = 0.5f * size * s;
        Mesh3D.Ctx m = mesh(c);
        int rgb = color & 0xFFFFFF, light = AuraOrb3D.mix(rgb, 0xFFFFFF, texture == SLASH ? 0.6f : 0.3f);
        if (texture == SLASH) {
            // coupure en 3D : un croissant effilé qui balaie l'espace, avec une traînée lumineuse
            Vec3 axis = new Vec3(hash(seed, 2) - 0.5, hash(seed, 3) - 0.5, hash(seed, 4) - 0.5);
            if (axis.lengthSqr() < 1e-4) axis = new Vec3(0, 1, 0);
            Vec3[] b = Mesh3D.basis(axis);
            float sweep = ease(Math.min(1f, t * 2.2f));
            float r = half * 1.3f;
            java.util.List<Vec3> arc = new java.util.ArrayList<>();
            int n = 14;
            for (int i = 0; i <= n; i++) {
                float a = -1.4f + 2.8f * sweep * i / n;
                arc.add(at.add(b[0].scale(Mth.cos(a) * r)).add(b[1].scale(Mth.sin(a) * r)));
            }
            Mesh3D.tube(m, Mesh3D.glow(m), arc, k -> (0.04f + 0.16f * size * 0.25f) * Mth.sin(k * Mth.PI), rgb, alpha * 0.8f, 6, false);
            Mesh3D.tube(m, Mesh3D.glow(m), arc, k -> 0.03f * Mth.sin(k * Mth.PI) + 0.005f, light, alpha, 6, false);
            return;
        }
        // impact en 3D : un éclat de pointes qui jaillissent du point, et une bulle de choc qui gonfle
        VertexConsumer g = Mesh3D.glow(m);
        // plus de grands cônes : de fines traînées lumineuses qui jaillissent du point d'impact (courtes, brèves)
        int spikes = 14 + (int) (size * 2);
        float reach = Math.min(half * 1.6f, 1.6f + 0.35f * size);
        for (int i = 0; i < spikes; i++) {
            Vec3 d = new Vec3(hash(seed, i * 3 + 5) - 0.5, hash(seed, i * 3 + 6) - 0.5, hash(seed, i * 3 + 7) - 0.5);
            if (d.lengthSqr() < 1e-4) continue;
            d = d.normalize();
            float out = reach * (0.5f + 0.5f * hash(seed, i + 40)) * ease(Math.min(1f, t * 3f));
            Vec3 p0 = at.add(d.scale(out * 0.45f)), p1 = at.add(d.scale(out));
            Mesh3D.tube(m, g, java.util.List.of(p0, p1), 0.02f + 0.01f * size * 0.25f, 0.004f, i % 3 == 0 ? light : rgb, alpha * 0.8f, 3, false);
        }
        Mesh3D.sphere(m, g, at, half * (0.5f + 0.9f * t), rgb, alpha * 0.7f, 8, 12, null, false, true);
        Mesh3D.sphere(m, g, at, half * 0.3f * (1f - t), light, alpha * 0.85f, 6, 8, null, false, false);
        Mesh3D.sphere(m, g, at, half * (0.35f + 1.5f * t), rgb, alpha * 0.2f, 8, 12, null, false, true);   // boule de feu qui gonfle
    }

    /** Pseudo-aléa stable (0..1) pour la graine donnée. */
    private static float swRand(int seed) {
        float x = Mth.sin(seed * 12.9898f) * 43758.547f;
        return x - (float) Math.floor(x);
    }

    /**
     * Onde de choc de style manga : une file de vrais disques blancs plantés dans le monde, le long de la visée de
     * l'attaquant (pente et inclinaison comprises), de plus en plus larges en s'éloignant. Chacun est une bande
     * blanche épaisse doublée d'un filet intérieur, hérissée de hachures noires sur le bord, et des éclats de roche
     * volent entre eux. Tout est ancré dans le monde : tout le monde les voit, de n'importe quel côté.
     * {@code f.at} = point de départ (yeux de l'attaquant), direction = regard de l'attaquant figé à la première image.
     */
    private static void strikeWave(Ctx c, Fx f, float t) {
        if (f.dir == null) {
            Entity a = entity(f.source);
            f.dir = a != null ? a.getLookAngle().normalize() : new Vec3(0, 0, 1);
        }
        Vec3 dir = f.dir;
        Vec3 up = Math.abs(dir.y) < 0.95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = dir.cross(up).normalize(), v = dir.cross(u).normalize();
        float size = Math.max(0.8f, f.size);
        Mesh3D.Ctx m = mesh(c);
        VertexConsumer solid = Mesh3D.solid(m);
        int rings = 6;
        float[] passT = new float[rings];
        float[] ringDist = new float[rings];
        for (int i = 0; i < rings; i++) {
            float spawn = i * 0.055f;
            passT[i] = spawn;
            float k = (t - spawn) / 0.5f;           // 0 = le disque apparaît, 1 = il a disparu
            float dist0 = 1.6f + i * (1.6f + 0.25f * i) * size * 0.7f;
            ringDist[i] = dist0;
            if (k <= 0 || k >= 1) continue;
            float e = ease(Math.min(1f, k * 2.5f));   // se propage très vite au début
            float dist = dist0 + 2.2f * e;
            float r = size * (0.32f + 0.3f * i) * (0.75f + 0.3f * e);
            Vec3 at = f.at.add(dir.scale(dist));
            float alpha = k < 0.5f ? 1f : (1f - k) / 0.5f;
            float band = 0.06f + r * 0.1f;
            // contour organique : rayon et épaisseur légèrement irréguliers, centre vide
            int n = 44;
            java.util.List<Vec3> loop = new java.util.ArrayList<>();
            float[] wob = new float[n + 1];
            for (int j = 0; j <= n; j++) {
                int jj = j % n;
                wob[j] = 1f + 0.07f * (swRand(jj + i * 71) - 0.5f) * 2f + 0.03f * Mth.sin(jj * 0.7f + i);
                float ang = jj / (float) n * Mth.TWO_PI;
                loop.add(at.add(u.scale(Mth.cos(ang) * r * wob[j])).add(v.scale(Mth.sin(ang) * r * wob[j])));
            }
            Mesh3D.tube(m, solid, loop, tt -> band * (0.8f + 0.5f * swRand((int) (tt * 40) + 300)), 0xFFFFFF, alpha, 7, false);
            // filet intérieur plus fin
            java.util.List<Vec3> inner = new java.util.ArrayList<>();
            for (int j = 0; j <= n; j++) {
                float ang = (j % n) / (float) n * Mth.TWO_PI;
                inner.add(at.subtract(dir.scale(0.04)).add(u.scale(Mth.cos(ang) * r * 0.84f * wob[j])).add(v.scale(Mth.sin(ang) * r * 0.84f * wob[j])));
            }
            Mesh3D.tube(m, solid, inner, band * 0.35f, band * 0.35f, 0xDDE3EC, alpha * 0.9f, 5, false);
            // petites pointes noires irrégulières, surtout sur la partie haute
            int spikes = 40;
            for (int j = 0; j < spikes; j++) {
                float ang = (j + swRand(j + i * 40) * 0.9f) / spikes * Mth.TWO_PI;
                Vec3 radial = u.scale(Mth.cos(ang)).add(v.scale(Mth.sin(ang)));
                float topness = 0.5f + 0.5f * (float) radial.y;
                if (topness < 0.25f && swRand(j * 7 + i) < 0.6f) continue;
                float len = r * (0.05f + 0.3f * swRand(j * 3 + i) * (0.3f + topness * 1.1f));
                Vec3 p0 = at.add(radial.scale(r * wob[Math.min(n, j)] + band * 0.9f));
                Vec3 p1 = p0.add(radial.scale(len)).subtract(dir.scale(len * 0.5f)).add(u.scale((swRand(j + 9) - 0.5f) * len * 0.5f));
                Mesh3D.tube(m, solid, java.util.List.of(p0, p1), 0.014f + 0.012f * size, 0.002f, 0x16161A, alpha, 4, false);
            }
        }
        // lignes de vitesse horizontales (parallèles à la visée), blanches et opaques pour rester lisibles sur ciel clair
        for (int i = 0; i < 16; i++) {
            float ang = swRand(i + 7) * Mth.TWO_PI, rad = (0.2f + 1.5f * swRand(i + 31)) * size;
            Vec3 off = u.scale(Mth.cos(ang) * rad).add(v.scale(Mth.sin(ang) * rad));
            float head = 1.5f + (12f * size) * ease(Math.min(1f, t * 1.4f)) * (0.5f + 0.5f * swRand(i + 55));
            float tail = head - (2f + 4f * swRand(i + 5)) * size;
            Mesh3D.tube(m, solid, java.util.List.of(f.at.add(off).add(dir.scale(Math.max(0.8f, tail))), f.at.add(off).add(dir.scale(head))),
                    0.006f, 0.02f, 0xFFFFFF, (1f - t) * 0.85f, 4, false);
        }
        // débris cubiques : projetés quand l'onde passe à leur hauteur, certains traversent les anneaux
        for (int i = 0; i < 26; i++) {
            float along = 1.6f + (swRand(i + 90) * (rings * 1.8f + 2f)) * size * 0.75f;
            float born = Math.min(0.7f, 0.04f + along / (rings * 3.2f * size + 4f) * 0.5f);
            if (t < born) continue;
            float life = (t - born) / (1f - born);
            float ang = swRand(i + 120) * Mth.TWO_PI;
            float spread = (0.15f + 1.1f * swRand(i + 150)) * size * (0.5f + 1.6f * life);
            float sp = (1.5f + 5f * swRand(i + 210)) * size * life;
            Vec3 pos = f.at.add(dir.scale(along + sp)).add(u.scale(Mth.cos(ang) * spread))
                    .add(v.scale(Mth.sin(ang) * spread + 0.25f - 1.6f * life * life * (0.3f + swRand(i + 240))));
            float sz = (0.03f + 0.11f * swRand(i + 180) * swRand(i + 181) * 2f) * size;
            float spin = life * (3f + 6f * swRand(i + 260)) + i;
            Vec3 hx = u.scale(Mth.cos(spin) * sz).add(v.scale(Mth.sin(spin) * sz));
            Vec3 hy = u.scale(-Mth.sin(spin) * sz).add(v.scale(Mth.cos(spin) * sz));
            Vec3 hz = dir.scale(sz);
            Mesh3D.box(m, solid, pos, hx, hy, hz, i % 3 == 0 ? 0x4E4A44 : (i % 3 == 1 ? 0x8A8478 : 0x6B665E), Math.min(1f, (1f - life) * 2.2f), false);
        }
        // poussière : bouffées grises qui se dispersent autour des disques
        for (int i = 0; i < 12; i++) {
            int ri = i % rings;
            float k = (t - passT[ri]) / 0.6f;
            if (k <= 0 || k >= 1) continue;
            float ang = swRand(i + 330) * Mth.TWO_PI;
            float rr = size * (0.32f + 0.3f * ri) * (0.9f + 0.9f * k);
            Vec3 pos = f.at.add(dir.scale(ringDist[ri] + 2.2f * ease(Math.min(1f, k * 2.5f)))).add(u.scale(Mth.cos(ang) * rr)).add(v.scale(Mth.sin(ang) * rr));
            Mesh3D.sphere(m, solid, pos, (0.12f + 0.2f * k) * size, 0xB9B6AE, (1f - k) * 0.35f, 4, 6, null, false, false);
        }
    }

    /** Anneau au sol (effet SHOCKWAVE) : désactivé partout pour le moment. */
    private static final boolean GROUND_SHOCKWAVE = false;

    /** Anneau au sol qui s'élargit. */
    private static void shockwave(Ctx c, Fx f, float t) {
        if (!GROUND_SHOCKWAVE) return; // retiré pour l'instant (anneau au sol / sous la cible : jugé laid)
        Entity src = entity(f.source);
        Vec3 base = (src != null ? src.getPosition(c.pt) : f.at).add(0, 0.08, 0);
        float radius = Math.max(0.2f, f.size * ease(t * 1.2f));
        float alpha = 1f - t;
        // onde de choc en 3D : un anneau épais qui roule au sol, et un mur d'énergie bas qui s'élargit
        Mesh3D.Ctx m = mesh(c);
        int rgb = f.color & 0xFFFFFF;
        Mesh3D.torus(m, Mesh3D.glow(m), base, new Vec3(0, 1, 0), radius, 0.07f + 0.05f * f.size * (1 - t), rgb, alpha, 40, 6, false);
        Mesh3D.tube(m, Mesh3D.glow(m), java.util.List.of(base, base.add(0, 0.35f * (1 - t) + 0.05f, 0)),
                radius, radius * 1.04f, rgb, alpha * 0.4f, 40, false);
    }

    /**
     * Jajanken ultime : flash doré bref (quelques images) au centre de l'explosion. Ni sphère opaque ni voile blanc
     * prolongé : la sphère est translucide, jaune-or avec un cœur blanc-jaune, et disparaît en 4 ticks pour laisser
     * voir le poing, la cible et le cratère.
     */
    private static void blastSphere(Ctx c, Fx f, float age) {
        float grow = 2f, life = 4f;
        if (age >= life) return;
        float radius = Math.max(0.3f, f.size * 0.8f * ease(Math.min(1f, age / grow)));
        float fade = age < grow ? 1f : Math.max(0f, 1f - (age - grow) / (life - grow));
        if (fade <= 0.01f) return;
        Mesh3D.Ctx m = mesh(c);
        Mesh3D.sphere(m, Mesh3D.glow(m), f.at, radius * 0.55f, 0xFFF0B0, fade * 0.55f, 12, 20, null, false, false);
        Mesh3D.sphere(m, Mesh3D.glow(m), f.at, radius, 0xFFB020, fade * 0.3f, 12, 20, null, false, true);
        billboard(c, RenderType.eyes(GLOW_HQ), f.at, radius * 1.3f, 0, 0xFFFFC040, fade * 0.35f);
        // dedans : un éclat doré très court (2 ticks), jamais un écran blanc
        if (age < 2f && c.cam.distanceToSqr(f.at) < (double) radius * radius) ImpactFrameClient.glare(0.3f * fade);
    }

    /** Boule d'aura avec traînée ; à l'arrivée, impact. */
    private static void orb(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        Vec3 to = tgt != null ? center(tgt, c.pt) : f.at;
        float travel = (float) Math.max(3, from.distanceTo(to) / 1.6);
        float p = Math.min(1f, age / travel);
        if (p >= 1f) {
            if (!f.impactDone) {
                f.impactDone = true;
                PENDING.add(localFx(NenFx.Kind.IMPACT, to, f.size * 1.6f, f.color, 8));
            }
            return;
        }
        float half = 0.25f * f.size;
        for (int k = 5; k >= 1; k--) {
            float q = p - k * 0.05f;
            if (q <= 0) continue;
            billboard(c, RenderType.eyes(GLOW), from.lerp(to, q), half * (1f - k * 0.13f) * 1.4f, 0, f.color, 0.55f - k * 0.09f);
        }
        Vec3 pos = from.lerp(to, p);
        AuraOrb3D.render(mesh(c), pos, half, f.color, age, false);
    }

    private static boolean attachedToBody(NenFx.Kind kind) {
        return switch (kind) {
            case NEEDLE_CROWN, PUPPET_STRINGS, CRACKLE, HOLY_CHAIN, FLARE -> true;
            default -> false;
        };
    }

    /** Mort d'un mob : petite étoile d'encre grise et anneau au sol, à la place de la fumée de Minecraft. */
    public static void deathPoof(LivingEntity e) {
        Vec3 c = e.getBoundingBox().getCenter();
        PENDING.add(localFx(NenFx.Kind.IMPACT, c, Math.max(0.8f, e.getBbHeight() * 0.7f), 0xFFE8E8E8, 10));
        PENDING.add(localFx(NenFx.Kind.SHOCKWAVE, e.position(), Math.max(1f, e.getBbWidth() * 2f), 0xFFBBBBBB, 12));
    }

    /** Effet ajouté côté client (impact d'arrivée d'une boule…). */
    private static Fx localFx(NenFx.Kind kind, Vec3 at, float size, int color, int duration) {
        Minecraft mc = Minecraft.getInstance();
        return new Fx(new NenFx.Payload(kind.ordinal(), -1, -1, at.x, at.y, at.z, size, color, duration),
                fxNow(mc));
    }

    /** Éclair dentelé : la forme change toutes les deux images, cœur blanc et halo coloré. */
    private static void bolt(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        Vec3 to = tgt != null ? center(tgt, c.pt) : f.at;
        float alpha = age > f.duration - 3 ? (f.duration - age) / 3f : 1f;
        int frame = f.seed + (int) (age / 2);
        zigzag(c, from, to, 12, 0.35f, frame, 0.07f, f.color, alpha);
        // Deux fourches qui partent du trait principal (elles changent à chaque image, comme la foudre)
        Vec3 d = to.subtract(from);
        for (int k = 0; k < 2; k++) {
            float t = 0.3f + 0.4f * hash(frame, 40 + k);
            Vec3 start = from.add(d.scale(t));
            Vec3[] n = normals(d.normalize());
            Vec3 end = start.add(d.scale(0.25f)).add(n[k].scale((hash(frame, 50 + k) - 0.5f) * 2.2f))
                    .add(n[1 - k].scale((hash(frame, 60 + k) - 0.5f) * 1.2f));
            zigzag(c, start, end, 5, 0.2f, frame * 3 + k, 0.045f, f.color, alpha * 0.85f);
        }
        // Éclat dans la main
        if (age < 4) billboard(c, RenderType.eyes(GLOW), from, 0.7f, 0, f.color, 1f - age / 4f);
        if (!f.impactDone && age > 1) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.IMPACT, to, 1.2f, f.color, 8));
        }
    }

    private static void zigzag(Ctx c, Vec3 from, Vec3 to, int segments, float jitter, int seed, float width, int color, float alpha) {
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-6) return;
        Vec3[] n = normals(d.normalize());
        // éclair en 3D : un tube brisé, cœur blanc et gaine colorée lumineuse
        java.util.List<Vec3> path = new java.util.ArrayList<>();
        path.add(from);
        for (int i = 1; i <= segments; i++) {
            float t = i / (float) segments;
            Vec3 p = from.add(d.scale(t));
            if (i < segments) {
                float j = jitter * (float) Math.sin(Math.PI * t);
                p = p.add(n[0].scale((hash(seed, i * 2) - 0.5f) * 2 * j)).add(n[1].scale((hash(seed, i * 2 + 1) - 0.5f) * 2 * j));
            }
            path.add(p);
        }
        Mesh3D.Ctx m = mesh(c);
        Mesh3D.tube(m, Mesh3D.glow(m), path, width * 1.1f, width * 0.6f, color & 0xFFFFFF, alpha * 0.7f, 6, false);
        Mesh3D.tube(m, Mesh3D.glow(m), path, width * 0.35f, width * 0.2f, 0xFFFFFF, alpha, 5, false);
    }

    /** Petits arcs électriques autour du corps, renouvelés toutes les deux images. */
    /** Traînées du Godspeed : durée (ticks) et longueur maximale (blocs). */
    private static final float TRAIL_TICKS = 6f;
    private static final double TRAIL_MAX = 2.5;

    private static void crackle(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        boolean godspeedFx = f.duration == com.evandouard.hxh.hatsu.Techniques.GODSPEED_TICKS;
        if (godspeedFx && src instanceof LivingEntity le0 && !com.evandouard.hxh.hatsu.Techniques.inGodspeed(le0)) {
            f.ghosts = null;
            f.trail = null;
            return;
        }
        if (firstPerson(src)) return; // autour de soi : il passerait devant la caméra
        Vec3 base = src.getPosition(c.pt);
        int frame = (int) (age / 2);
        float w = Math.max(0.6f, src.getBbWidth()), h = src.getBbHeight();
        boolean longCharge = f.duration > 60; // corps entièrement électrique
        boolean ghostsOn = godspeedFx; // traînées et images rémanentes : Godspeed seulement
        // Le Godspeed s'est arrêté (effet retiré, mort, etc.) avant la fin de l'effet visuel : plus de traînées ni d'images rémanentes
        // Traînées de vitesse façon Sandevistan (Godspeed) : elles suivent le chemin réellement parcouru (virages
        // compris), courtes, et s'effacent vers l'arrière
        if (ghostsOn) {
            float now = c.now + c.pt;
            if (f.trail == null) f.trail = new java.util.ArrayDeque<>();
            double[] last = f.trail.peekLast();
            if (last == null || Math.abs(last[0] - base.x) + Math.abs(last[1] - base.y) + Math.abs(last[2] - base.z) > 0.08)
                f.trail.addLast(new double[]{base.x, base.y, base.z, now});
            while (!f.trail.isEmpty() && now - f.trail.peekFirst()[3] > TRAIL_TICKS) f.trail.pollFirst();
            // longueur maximale : on coupe au-delà de TRAIL_MAX blocs
            double len = 0;
            java.util.List<double[]> pts = new java.util.ArrayList<>(f.trail);
            int startIdx = 0;
            for (int i = pts.size() - 1; i > 0; i--) {
                double[] a = pts.get(i), b = pts.get(i - 1);
                len += Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
                if (len > TRAIL_MAX) { startIdx = i; break; }
            }
            if (pts.size() - startIdx >= 2) {
                for (int k = 0; k < 4; k++) {
                    double ox = (hash(k, 7) - 0.5) * w * 0.8, oy = h * (0.2 + 0.2 * k), oz = (hash(k, 8) - 0.5) * w * 0.8;
                    for (int i = startIdx; i < pts.size() - 1; i++) {
                        double[] a = pts.get(i), b = pts.get(i + 1);
                        float fade = (float) (i - startIdx + 1) / (pts.size() - startIdx);
                        Vec3 pa = new Vec3(a[0] + ox, a[1] + oy, a[2] + oz), pb = new Vec3(b[0] + ox, b[1] + oy, b[2] + oz);
                        ribbon(c, RenderType.eyes(WHITE), pa, pb, 0.1f * fade, f.color, 0.75f * fade);
                    }
                }
            }
        }
        if (ghostsOn) afterimages(c, f, src, base);
        for (int k = 0; k < (longCharge ? 6 : 3); k++) {
            int s = f.seed + frame * 13 + k * 101;
            Vec3 a = base.add((hash(s, 1) - 0.5) * w * 1.4, hash(s, 2) * h, (hash(s, 3) - 0.5) * w * 1.4);
            Vec3 b = a.add((hash(s, 4) - 0.5) * 0.9, (hash(s, 5) - 0.5) * 0.9, (hash(s, 6) - 0.5) * 0.9);
            zigzag(c, a, b, 4, 0.15f, s, 0.07f, f.color, 0.9f);
        }
    }

    /** Durée de vie (ticks) et nombre maximal des images rémanentes du Godspeed. */
    private static final float GHOST_TICKS = 50f;
    private static final int GHOST_MAX = 9;
    /** Boîtes de la silhouette (centre x, y, z puis demi-arêtes x, y, z), en blocs d'un modèle de joueur : jambes, torse, bras, tête. */
    private static final double[][] GHOST_PARTS = {
            {-0.125, 0.375, 0, 0.125, 0.375, 0.125}, {0.125, 0.375, 0, 0.125, 0.375, 0.125},
            {0, 1.125, 0, 0.25, 0.375, 0.125},
            {-0.375, 1.125, 0, 0.125, 0.375, 0.125}, {0.375, 1.125, 0, 0.125, 0.375, 0.125},
            {0, 1.55, 0, 0.25, 0.25, 0.25}};

    /**
     * Godspeed façon Sandevistan : toutes les quelques ticks de mouvement, une silhouette néon de Killua reste sur
     * place quelques secondes en s'estompant.
     */
    private static void afterimages(Ctx c, Fx f, Entity src, Vec3 base) {
        float now = c.now + c.pt;
        if (f.ghosts == null) f.ghosts = new java.util.ArrayDeque<>();
        double[] last = f.ghosts.peekLast();
        float yawNow = src instanceof LivingEntity l ? Mth.lerp(c.pt, l.yBodyRotO, l.yBodyRot) : src.getYRot();
        if (last == null || (now - last[4] > 2.5f && Math.abs(last[0] - base.x) + Math.abs(last[2] - base.z) > 0.45))
            f.ghosts.addLast(new double[]{base.x, base.y, base.z, yawNow, now});
        while (!f.ghosts.isEmpty() && (now - f.ghosts.peekFirst()[4] > GHOST_TICKS || f.ghosts.size() > GHOST_MAX)) f.ghosts.pollFirst();
        Mesh3D.Ctx m = mesh(c);
        float h = src.getBbHeight();
        int rgb = f.color & 0xFFFFFF;
        boolean spiky = !(src instanceof net.minecraft.world.entity.player.Player) && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(src.getType()).getPath().contains("killua");
        for (double[] g : f.ghosts) {
            float life = 1f - (now - (float) g[4]) / GHOST_TICKS;
            if (life <= 0.02f) continue;
            float alpha = 0.5f * life * life;
            float yaw = (float) g[3] * Mth.DEG_TO_RAD;
            Vec3 o = new Vec3(g[0], g[1], g[2]);
            Vec3 side = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)), fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            var vc = Mesh3D.glow(m);
            // silhouette anguleuse (modèle de joueur : 1,8 bloc) : tête carrée, torse, bras et jambes en rectangles
            float u = h / 1.8f;
            Vec3 up = new Vec3(0, 1, 0);
            for (double[] bx : GHOST_PARTS) {
                Vec3 ctr = o.add(side.scale(bx[0] * u)).add(0, bx[1] * u, 0).add(fwd.scale(bx[2] * u));
                Mesh3D.box(m, vc, ctr, side.scale(bx[3] * u), up.scale(bx[4] * u), fwd.scale(bx[5] * u), rgb, alpha, false);
            }
            if (spiky) { // cheveux en pointes de Killua
                for (int k = -2; k <= 2; k++) {
                    Vec3 root = o.add(side.scale(k * 0.1 * u)).add(0, 1.78 * u, 0);
                    Mesh3D.cone(m, vc, root, root.add(side.scale(k * 0.07 * u)).add(0, 0.3 * u, 0).add(fwd.scale(-0.05 * u)), 0.06f * u, rgb, alpha, 4, false);
                }
            }
        }
    }

    /** Chaîne de la main du lanceur vers la cible ; une fois arrivée, elle s'enroule autour d'elle. */
    /**
     * Chaînes de Kurapika (et fils), selon la variante passée dans la taille ({@link NenFx#CHAIN_JAIL}…) :
     * chacune a sa pointe, sa trajectoire et sa fin propres.
     */
    private static void chain(Ctx c, Fx f, float age) {
        int variant = Math.round(f.size);
        if (variant == NenFx.THREAD) {
            thread(c, f, age);
            return;
        }
        if (variant == NenFx.YOYO) {
            yoyo(c, f, age);
            return;
        }
        if (variant == NenFx.CHAIN_SWEEP) {
            chainSweep(c, f, age);
            return;
        }
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        // Les chaînes de Nen ne se voient qu'avec le Gyo (ou si on est celui qui les tient)
        if (!SensesClient.localGyo() && src != Minecraft.getInstance().player) return;
        // La cible est morte (ou a disparu) : la chaîne disparaît avec elle, elle ne reste pas dans l'air
        if (f.target >= 0 && (tgt == null || tgt instanceof LivingEntity dead && !dead.isAlive())) return;
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        // point d'attache : le corps (prison), la poitrine (vol, jugement)
        Vec3 to = tgt == null ? f.at : variant == NenFx.CHAIN_STEAL || variant == NenFx.CHAIN_JUDGMENT ? chest(tgt, c.pt) : center(tgt, c.pt);
        float fade = age > f.duration - 6 ? (f.duration - age) / 6f : 1f;
        Vec3 d = to.subtract(from);
        double dist = d.length();
        if (dist < 0.05) return;
        Vec3 dir = d.scale(1 / dist);
        Vec3[] n = normals(dir);
        boolean attached = dist < 16;

        // déroulé de la chaîne (0 → 1) et rappel éventuel
        float out = switch (variant) {
            case NenFx.CHAIN_THROW -> ease(age / 3f) * (1f - ease((age - 7f) / 5f)); // claque puis revient
            case NenFx.CHAIN_STEAL -> ease(age / 4f) * (1f - ease((age - (f.duration - 8f)) / 6f));
            case NenFx.CHAIN_JUDGMENT -> ease(age / 5f) * (1f - ease((age - 14f) / 6f)); // se détache, l'anneau reste
            default -> ease(age / 4f);
        };
        if (attached && out > 0.01f) {
            double len = dist * out;
            float linkLen = 0.26f, step = 0.19f;
            int count = (int) (len / step);
            Vec3 prev = from;
            for (int i = 0; i <= count; i++) {
                double s0 = i * step + linkLen / 2;
                if (s0 > len) break;
                Vec3 p = along(from, dir, n, s0, len, dist, variant, age);
                Vec3 tangent = p.subtract(prev);
                tangent = tangent.lengthSqr() < 1e-6 ? dir : tangent.normalize();
                link(c, p, tangent, i % 2 == 0 ? n[0] : n[1], linkLen, 0.13f, f.color, fade);
                prev = p;
            }
            Vec3 tip = along(from, dir, n, len, len, dist, variant, age);
            chainTip(c, variant, tip, dir, f.color, fade, age);
            if (variant == NenFx.CHAIN_STEAL && out > 0.95f && tgt != null) {
                // l'aura volée remonte la chaîne : perles lumineuses de la cible vers Kurapika
                for (int k = 0; k < 5; k++) {
                    double u = 1 - ((age * 0.06 + k / 5.0) % 1.0);
                    Vec3 bead = along(from, dir, n, len * u, len, dist, variant, age);
                    billboard(c, RenderType.eyes(GLOW), bead, 0.13f, 0, 0xFFB6F3FF, fade * 0.9f);
                }
                billboard(c, RenderType.eyes(GLOW), center(tgt, c.pt), tgt.getBbHeight() * 0.5f, 0, 0xFF8FE3FF,
                        fade * (0.25f + 0.15f * Mth.sin(age * 0.6f)));
            }
        }
        if (tgt == null) return;
        if (variant == NenFx.CHAIN_THROW && !f.impactDone && age >= 3f) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.IMPACT, to, 0.7f, f.color, 6));
        }
        if (variant == NenFx.CHAIN_JUDGMENT && age >= 5f) judgmentHeart(c, f, tgt, age);
        if (variant == NenFx.CHAIN_JAIL && age >= 4f) jailWrap(c, f, tgt, age, fade, 3, true);
        if (variant == NenFx.CHAIN_BIND && age >= 4f) jailWrap(c, f, tgt, age, fade, 1, false);
        if (variant == NenFx.CHAIN_HOLY && age >= 3f) holyMotes(c, f, tgt, age, fade);
    }

    /** Chaîne sainte : des particules de lumière montent le long du corps soigné. */
    private static void holyMotes(Ctx c, Fx f, Entity tgt, float age, float fade) {
        Vec3 base = tgt.getPosition(c.pt);
        for (int k = 0; k < 7; k++) {
            double u = (age * 0.05 + k / 7.0) % 1.0;
            double a0 = k * 2.4 + age * 0.2;
            double r = tgt.getBbWidth() * 0.55;
            Vec3 p = base.add(Math.cos(a0) * r, u * tgt.getBbHeight(), Math.sin(a0) * r);
            billboard(c, RenderType.eyes(GLOW), p, 0.1f, 0, NenFx.HEAL, fade * (1f - (float) u) * 0.9f);
        }
        billboard(c, RenderType.eyes(GLOW), center(tgt, c.pt), tgt.getBbHeight() * 0.7f, 0, NenFx.HEAL, fade * 0.25f);
    }

    /** Point de la chaîne à la distance {@code s} : le lancer fouette en arc, les autres filent droit. */
    private static Vec3 along(Vec3 from, Vec3 dir, Vec3[] n, double s, double len, double dist, int variant, float age) {
        Vec3 p = from.add(dir.scale(s));
        if (variant == NenFx.CHAIN_HOLY) { // ondule doucement, comme un ruban de lumière
            double u = len < 1e-3 ? 0 : s / len;
            p = p.add(n[1].scale(Math.sin(u * Math.PI * 3 - age * 0.5) * 0.15 * Math.sin(u * Math.PI)));
        }
        if (variant == NenFx.CHAIN_THROW) {
            double u = len < 1e-3 ? 0 : s / len;
            double whip = Math.sin(u * Math.PI) * Math.min(1.2, dist * 0.18) * (1 - ease(age / 4f) * 0.7);
            p = p.add(n[1].scale(-whip)).add(n[0].scale(Math.sin(u * Math.PI * 2 + age) * 0.08));
        }
        return p;
    }

    /** Pointes : crochet (prison), boule (lancer), aiguille (vol), lame (jugement). */
    private static void chainTip(Ctx c, int variant, Vec3 tip, Vec3 dir, int color, float fade, float age) {
        Mesh3D.Ctx m = mesh(c);
        int rgb = color & 0xFFFFFF;
        switch (variant) {
            case NenFx.CHAIN_THROW -> Mesh3D.sphere(m, Mesh3D.solid(m), tip, 0.1f, 0xD8DCE6, fade, 5, 8, null, true, false);
            case NenFx.CHAIN_STEAL -> {
                // seringue : corps creux lumineux puis aiguille fine
                Vec3 back = tip.subtract(dir.scale(0.32)), mid = tip.subtract(dir.scale(0.14));
                Mesh3D.tube(m, Mesh3D.solid(m), java.util.List.of(back, mid), 0.045f, 0.045f, 0xDDE8F5, fade, 8, true);
                Mesh3D.cone(m, Mesh3D.solid(m), mid, tip.add(dir.scale(0.12)), 0.014f, 0xF2F4FA, fade, 6, true);
                billboard(c, RenderType.eyes(GLOW), back.lerp(mid, 0.5), 0.09f, 0, 0xFF8FE3FF, fade * 0.8f);
            }
            case NenFx.CHAIN_JUDGMENT -> {
                // lame d'épée : base large, pointe longue
                Vec3[] nn = normals(dir);
                Vec3 base = tip.subtract(dir.scale(0.1));
                Mesh3D.cone(m, Mesh3D.solid(m), base, tip.add(dir.scale(0.34)), 0.07f, 0xE9EEF7, fade, 4, true);
                Mesh3D.tube(m, Mesh3D.solid(m), java.util.List.of(base.subtract(nn[0].scale(0.1)), base.add(nn[0].scale(0.1))),
                        0.02f, 0.02f, rgb, fade, 6, true); // garde
            }
            case NenFx.CHAIN_HOLY -> {
                billboard(c, RenderType.eyes(GLOW), tip, 0.36f, 0, NenFx.HEAL, fade * (0.6f + 0.3f * Mth.sin(age * 0.5f)));
                billboard(c, RenderType.entityTranslucent(CROSS), tip, 0.2f, age * 0.1f, 0xFFFFFFFF, fade);
            }
            default -> billboard(c, RenderType.entityTranslucent(CLAW), tip, 0.2f, age * 0.5f, color, fade);
        }
    }

    /** Chain Jail : trois anneaux de maillons qui se serrent autour du corps, et les bras plaqués. */
    private static void jailWrap(Ctx c, Fx f, Entity tgt, float age, float fade, int rings, boolean cage) {
        float wrap = ease((age - 4f) / 5f);
        float tighten = 1.35f - 0.55f * ease((age - 6f) / 8f); // le cercle se resserre
        Vec3 base = tgt.getPosition(c.pt);
        double radius = Math.max(0.3, tgt.getBbWidth() * 0.62) * tighten;
        for (int ring = 0; ring < rings; ring++) {
            double y = tgt.getBbHeight() * (rings == 1 ? 0.5 : 0.32 + 0.2 * ring);
            int links = (int) Math.ceil(Mth.TWO_PI * radius / 0.19);
            int shown = (int) (links * wrap);
            for (int i = 0; i < shown; i++) {
                double a0 = (i + ring * 0.5) * Mth.TWO_PI / links + ring * 0.7;
                Vec3 radial = new Vec3(Math.cos(a0), 0, Math.sin(a0));
                Vec3 tangent = new Vec3(-Math.sin(a0), 0.12 * (ring - 1), Math.cos(a0)).normalize();
                Vec3 p = base.add(radial.scale(radius)).add(0, y, 0);
                squareLink(c, p, tangent, i % 2 == 0 ? new Vec3(0, 1, 0) : radial, 0.24f, 0.18f, f.color, fade);
            }
        }
        if (cage) { // barreaux verticaux de chaîne + lueur violette : la prison
            for (int bar = 0; bar < 6; bar++) {
                double a0 = bar * Mth.TWO_PI / 6 + 0.3;
                Vec3 col = base.add(Math.cos(a0) * radius, 0, Math.sin(a0) * radius);
                for (int i = 0; i < (int) (tgt.getBbHeight() / 0.19 * wrap); i++)
                    squareLink(c, col.add(0, 0.1 + i * 0.19, 0), new Vec3(0, 1, 0), i % 2 == 0 ? new Vec3(Math.cos(a0), 0, Math.sin(a0)) : new Vec3(-Math.sin(a0), 0, Math.cos(a0)), 0.24f, 0.17f, f.color, fade);
            }
            if (!firstPerson(tgt))
                billboard(c, RenderType.eyes(GLOW), center(tgt, c.pt), tgt.getBbHeight() * 0.8f, 0, f.color, fade * (0.22f + 0.1f * Mth.sin(age * 0.3f)));
        }
    }

    /** Judgment Chain : la lame reste plantée, un anneau de chaîne enserre le cœur (toute la durée du jugement). */
    private static void judgmentHeart(Ctx c, Fx f, Entity tgt, float age) {
        float fade = age > f.duration - 10 ? (f.duration - age) / 10f : Math.min(1f, (age - 5f) / 4f);
        Vec3 heart = chest(tgt, c.pt);
        float pulse = 1f + 0.08f * Mth.sin(age * 0.35f);
        double r = 0.17 * pulse;
        int links = 9;
        Vec3 axis = new Vec3(Math.sin(age * 0.03), 1, Math.cos(age * 0.03)).normalize();
        Vec3[] nn = normals(axis);
        for (int i = 0; i < links; i++) {
            double a0 = i * Mth.TWO_PI / links + age * 0.02;
            Vec3 radial = nn[0].scale(Math.cos(a0)).add(nn[1].scale(Math.sin(a0)));
            Vec3 tangent = nn[0].scale(-Math.sin(a0)).add(nn[1].scale(Math.cos(a0)));
            link(c, heart.add(radial.scale(r)), tangent, i % 2 == 0 ? axis : radial, 0.13f, 0.07f, f.color, fade);
        }
        if (!firstPerson(tgt))
            billboard(c, RenderType.eyes(GLOW), heart, 0.16f * pulse, 0, 0xFFB9C6D9, fade * (0.5f + 0.3f * Mth.sin(age * 0.35f)));
    }

    /** Fils de Nen (Machi, toiles) : fils fins et brillants qui se tendent puis enserrent, sans maillons. */
    /** Fait tourner un vecteur horizontal vers la droite de {@code deg} degrés (négatif : vers la gauche). */
    private static Vec3 yawRight(Vec3 v, double deg) {
        double r = Math.toRadians(deg), cs = Math.cos(r), sn = Math.sin(r);
        return new Vec3(v.x * cs - v.z * sn, v.y, v.z * cs + v.x * sn);
    }

    /**
     * Balayage de Chain Throw : la chaîne part sur la gauche du lanceur et fouette vers sa droite (de -70° à +70°),
     * le bout en avance et le reste de la chaîne qui traîne derrière, puis elle revient.
     */
    private static void chainSweep(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (!SensesClient.localGyo() && src != Minecraft.getInstance().player) return;
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        Vec3 d = f.at.subtract(from);
        Vec3 flat = new Vec3(d.x, 0, d.z);
        double len = flat.length();
        if (len < 0.5) return;
        flat = flat.scale(1 / len);
        float fade = age > f.duration - 4 ? Math.max(0, (f.duration - age) / 4f) : 1f;
        float out = ease(age / 2f) * (1f - ease((age - 10f) / 4f));
        if (out < 0.01f) return;
        double angle = -70 + 140 * ease(age / 8f); // la pointe passe de la gauche à la droite
        double reach = len * out;
        float linkLen = 0.26f, step = 0.19f;
        Vec3[] n = normals(flat);
        Vec3 prev = from;
        for (int i = 0; ; i++) {
            double s0 = i * step + linkLen / 2;
            if (s0 > reach) break;
            double u = s0 / len;
            // la chaîne traîne : plus on s'éloigne de la main, plus l'angle est en retard sur la pointe
            Vec3 dir = yawRight(flat, angle - 38 * u * (1 - ease((age - 8f) / 4f)));
            Vec3 p = from.add(dir.scale(s0)).add(0, Math.sin(u * Math.PI) * 0.15, 0);
            Vec3 tangent = p.subtract(prev);
            tangent = tangent.lengthSqr() < 1e-6 ? dir : tangent.normalize();
            link(c, p, tangent, i % 2 == 0 ? n[0] : n[1], linkLen, 0.13f, f.color, fade);
            prev = p;
        }
        Mesh3D.sphere(mesh(c), Mesh3D.solid(mesh(c)), prev, 0.1f, 0xD8DCE6, fade, 5, 8, null, true, false);
        // à l'impact (milieu du balayage), une onde au sol devant le lanceur
        if (!f.impactDone && age >= 4f) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.SHOCKWAVE, from.add(flat.scale(len * 0.6)).add(0, -1.2, 0), 0.9f, f.color, 8));
        }
    }

    /** Yoyo de Nen : le disque file vers la cible, claque, et revient à la main en tirant son fil. */
    private static void yoyo(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        Vec3 to = tgt != null ? center(tgt, c.pt) : f.at;
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-4 || d.length() > 20) return;
        float fade = age > f.duration - 4 ? Math.max(0, (f.duration - age) / 4f) : 1f;
        float out = ease(age / 4f) * (1f - ease((age - 8f) / 6f)); // part, claque, revient
        Vec3 disc = from.add(d.scale(out));
        Vec3 axis = d.normalize();
        Mesh3D.Ctx m = mesh(c);
        int rgb = f.color & 0xFFFFFF;
        // ficelle : un câble fin qui ploie légèrement, plus tendu à mesure que le yoyo file
        List<Vec3> cord = new java.util.ArrayList<>();
        double len = disc.subtract(from).length();
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            double sag = Math.sin(t * Math.PI) * 0.06 * (1 - out) + Math.sin(t * Math.PI) * Math.sin(age * 1.3 + t * 6) * 0.01;
            cord.add(from.lerp(disc, t).add(0, -sag * Math.min(1, len), 0));
        }
        Mesh3D.tube(m, Mesh3D.solid(m), cord, 0.012f, 0.012f, 0xF2F6FF, fade, 4, false);
        Mesh3D.tube(m, Mesh3D.glow(m), cord, 0.03f, 0.03f, rgb, fade * 0.35f, 5, false);
        // le yoyo : deux flasques à rebord lumineux, un axe central, qui tourne autour de la ficelle
        Vec3 side = axis.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = axis.cross(side).normalize();
        double spin = age * 0.9;
        Vec3 spinAxis = side.scale(Math.cos(spin)).add(up.scale(Math.sin(spin))); // l'axe du yoyo roule autour de la ficelle
        Vec3 hub0 = disc.subtract(spinAxis.scale(0.06)), hub1 = disc.add(spinAxis.scale(0.06));
        for (Vec3 face : new Vec3[]{hub0, hub1}) {
            Mesh3D.torus(m, Mesh3D.glow(m), face, spinAxis, 0.17f, 0.035f, rgb, fade * 0.95f, 18, 5, false);
            Mesh3D.torus(m, Mesh3D.solid(m), face, spinAxis, 0.12f, 0.03f, 0xD8E6F2, fade, 14, 5, true);
        }
        Mesh3D.tube(m, Mesh3D.solid(m), List.of(hub0, hub1), 0.05f, 0.05f, 0xFFFFFF, fade, 8, true);
        billboard(c, RenderType.eyes(GLOW), disc, 0.4f, 0, 0xFF8FE3FF, fade * 0.3f);
        if (tgt != null && !f.impactDone && age >= 3f) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.IMPACT, to, 0.8f, f.color, 6));
        }
    }

    private static void thread(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        Vec3 from = src != null ? hand(src, c.pt) : f.at;
        Vec3 to = tgt != null ? center(tgt, c.pt) : f.at;
        float fade = age > f.duration - 6 ? (f.duration - age) / 6f : 1f;
        float out = ease(age / 3f);
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-4 || d.length() > 20) return;
        Vec3[] n = normals(d.normalize());
        for (int k = 0; k < 3; k++) {
            // trois fils légèrement écartés, qui frémissent
            Vec3 off = n[0].scale((k - 1) * 0.05).add(n[1].scale(Math.sin(age * 0.8 + k) * 0.02));
            Vec3 a = from.add(off), b = from.add(d.scale(out)).add(off.scale(0.3));
            ribbon(c, RenderType.eyes(GLOW), a, b, 0.035f, f.color, fade * 0.9f);
        }
        if (tgt == null || out < 1f) return;
        float wrap = ease((age - 3f) / 5f);
        Vec3 base = tgt.getPosition(c.pt);
        double radius = Math.max(0.28, tgt.getBbWidth() * 0.58);
        for (int ring = 0; ring < 5; ring++) {
            double y = tgt.getBbHeight() * (0.15 + 0.17 * ring);
            int seg = 16;
            int shown = (int) (seg * wrap);
            for (int i = 0; i < shown; i++) {
                double a0 = i * Mth.TWO_PI / seg + ring * 0.9, a1 = (i + 1) * Mth.TWO_PI / seg + ring * 0.9;
                Vec3 p0 = base.add(Math.cos(a0) * radius, y + 0.03 * i / seg, Math.sin(a0) * radius);
                Vec3 p1 = base.add(Math.cos(a1) * radius, y + 0.03 * (i + 1) / seg, Math.sin(a1) * radius);
                ribbon(c, RenderType.eyes(GLOW), p0, p1, 0.025f, f.color, fade * 0.85f);
            }
        }
    }

    /** Temps ralenti : dôme sépia autour du lanceur, cadran d'horloge au sol dont l'aiguille avance à peine. */
    private static void timeSlow(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Vec3 base = (src != null ? src.getPosition(c.pt) : f.at).add(0, 0.06, 0);
        float in = ease(age / 6f), fade = age > f.duration - 8 ? (f.duration - age) / 8f : 1f;
        float r = f.size * in;
        Mesh3D.Ctx m = mesh(c);
        int rgb = f.color & 0xFFFFFF;
        // dôme : quelques méridiens et parallèles fins (on voit à travers)
        for (int k = 1; k <= 4; k++) {
            double h = r * k / 5.0, rr = Math.sqrt(Math.max(0, r * r - h * h));
            Mesh3D.torus(m, Mesh3D.glow(m), base.add(0, h, 0), new Vec3(0, 1, 0), (float) rr, 0.03f, rgb, fade * 0.35f, 48, 4, false);
        }
        for (int k = 0; k < 6; k++) {
            double a0 = k * Math.PI / 6 + age * 0.004;
            Mesh3D.torus(m, Mesh3D.glow(m), base, new Vec3(Math.cos(a0), 0, Math.sin(a0)), r, 0.025f, rgb, fade * 0.25f, 48, 4, false);
        }
        // cadran au sol : douze graduations et une aiguille qui avance très lentement
        Mesh3D.torus(m, Mesh3D.glow(m), base, new Vec3(0, 1, 0), r * 0.98f, 0.06f, rgb, fade * 0.7f, 64, 5, false);
        for (int k = 0; k < 12; k++) {
            double a0 = k * Mth.TWO_PI / 12;
            Vec3 dirK = new Vec3(Math.cos(a0), 0, Math.sin(a0));
            ribbon(c, RenderType.eyes(GLOW), base.add(dirK.scale(r * 0.86)), base.add(dirK.scale(r * 0.96)), 0.12f, f.color, fade * 0.8f);
        }
        double hand = -Math.PI / 2 + age * 0.01;
        ribbon(c, RenderType.eyes(GLOW), base, base.add(Math.cos(hand) * r * 0.8, 0, Math.sin(hand) * r * 0.8), 0.1f, f.color, fade * 0.9f);
        // voile pour qui est dedans
        var me = Minecraft.getInstance().player;
        if (me != null && me.position().distanceTo(base) < f.size) TimeSlowClient.inside(f.duration - age, fade);
    }

    /**
     * Bulle de Killua : une sphère bleue, fixe là où elle s'est ouverte (pas de cadran), dont la peau se tend en
     * coquille translucide, traversée de quelques anneaux fins qui dérivent lentement.
     */
    private static void timeSphere(Ctx c, Fx f, float age) {
        Vec3 center = f.at.add(0, 0.2, 0);
        float in = ease(age / 8f), fade = age > f.duration - 10 ? (f.duration - age) / 10f : 1f;
        float r = f.size * in;
        Mesh3D.Ctx m = mesh(c);
        int rgb = f.color & 0xFFFFFF;
        Mesh3D.sphere(m, Mesh3D.glow(m), center, r, rgb, fade * 0.16f, 14, 28, null, false, true);
        for (int k = 0; k < 3; k++) {
            double a0 = age * 0.006 + k * Math.PI / 3, a1 = k * 1.1 + age * 0.004;
            Vec3 axis = new Vec3(Math.cos(a0) * 0.6, Math.sin(a1) * 0.8, Math.sin(a0) * 0.6).normalize();
            Mesh3D.torus(m, Mesh3D.glow(m), center, axis, r, 0.03f, rgb, fade * 0.35f, 64, 4, false);
        }
        Mesh3D.torus(m, Mesh3D.glow(m), f.at.add(0, 0.06, 0), new Vec3(0, 1, 0), r, 0.05f, rgb, fade * 0.5f, 64, 5, false);
        var me = Minecraft.getInstance().player;
        if (me != null && me.position().distanceTo(f.at) < f.size) TimeSlowClient.inside(f.duration - age, fade, true);
    }

    /**
     * Poing électrique : une boule de foudre blanche au cœur bleu dans la main, hérissée d'arcs qui crépitent dans tous
     * les sens (un peu plus vers l'avant), sans rien de la sphère d'aura du Jajanken.
     */
    private static void shidori(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        boolean self = firstPerson(src);
        Vec3 at = self ? handOnScreen(c, 0.55, -0.45) : hand(src, c.pt);
        Vec3 look = src.getViewVector(c.pt);
        float fade = age > f.duration - 6 ? Math.max(0f, (f.duration - age) / 6f) : Math.min(1f, age / 3f);
        float scale = self ? 0.35f * handScale(c) : 1f;
        float pulse = 0.85f + 0.15f * Mth.sin(age * 3.1f);
        int frame = f.seed + (int) (age * 1.5f);
        Mesh3D.Ctx m = mesh(c);
        Mesh3D.sphere(m, Mesh3D.glow(m), at, 0.11f * scale * pulse, 0xFFFFFF, fade * 0.95f, 6, 10, null, false, false);
        Mesh3D.sphere(m, Mesh3D.glow(m), at, 0.26f * scale, f.color & 0xFFFFFF, fade * 0.28f, 6, 12, null, false, true);
        billboard(c, RenderType.eyes(GLOW), at, 0.7f * scale * pulse, 0, f.color, fade * 0.7f);
        // arcs : une dizaine d'éclairs qui changent à chaque image, plus longs vers l'avant
        for (int k = 0; k < 11; k++) {
            int s = frame * 31 + k * 977;
            Vec3 d = new Vec3(hash(s, 1) - 0.5, hash(s, 2) - 0.5, hash(s, 3) - 0.5).normalize().add(look.scale(0.55)).normalize();
            float len = (0.35f + hash(s, 4) * 0.55f) * scale * (self ? 1.5f : 1f);
            Vec3 tip = at.add(d.scale(len));
            zigzag(c, at, tip, 4, 0.2f * scale, s, 0.045f * scale, k % 3 == 0 ? 0xFFFFFFFF : f.color, fade * 0.95f);
            if (k % 2 == 0) { // une fourche à mi-course
                Vec3 mid = at.add(d.scale(len * 0.55));
                Vec3 side = new Vec3(hash(s, 5) - 0.5, hash(s, 6) - 0.5, hash(s, 7) - 0.5).normalize();
                zigzag(c, mid, mid.add(side.scale(len * 0.45f)), 3, 0.15f * scale, s + 7, 0.03f * scale, f.color, fade * 0.8f);
            }
        }
        if (!self) { // vu de l'extérieur : quelques étincelles qui s'échappent vers l'avant
            for (int k = 0; k < 3; k++) {
                int s = frame * 17 + k * 331;
                Vec3 a = at.add(look.scale(0.2 + hash(s, 1) * 0.5)).add((hash(s, 2) - 0.5) * 0.5, (hash(s, 3) - 0.5) * 0.5, (hash(s, 4) - 0.5) * 0.5);
                billboard(c, RenderType.eyes(GLOW), a, 0.1f, 0, 0xFFFFFFFF, fade * 0.8f);
            }
        }
    }

    /** Poitrine (côté cœur) d'une entité. */
    private static Vec3 chest(Entity e, float pt) {
        float yaw = (e instanceof LivingEntity l ? Mth.lerp(pt, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(pt)) * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        return e.getPosition(pt).add(0, e.getBbHeight() * 0.7, 0).add(forward.scale(e.getBbWidth() * 0.45)).add(left.scale(0.08));
    }

    /** Chaîne à croix enroulée autour de la main, croix qui pend et lueur de soin. */
    private static void holyChain(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        Vec3 hand = hand(src, c.pt);
        float fade = age > f.duration - 6 ? (f.duration - age) / 6f : Math.min(1f, age / 3f);
        // Spirale autour du poignet
        int links = 14;
        Vec3 prev = null;
        for (int i = 0; i <= links; i++) {
            double a0 = i * 0.9 + age * 0.15;
            Vec3 p = hand.add(Math.cos(a0) * 0.22, -0.3 + i * 0.04, Math.sin(a0) * 0.22);
            if (prev != null) {
                Vec3 dir = p.subtract(prev).normalize();
                link(c, prev.lerp(p, 0.5), dir, normals(dir)[i % 2], 0.28f, 0.14f, f.color, fade);
            }
            prev = p;
        }
        // Chaîne qui pend, croix au bout, qui se balance
        double swing = Math.sin(age * 0.2) * 0.35;
        Vec3 down = new Vec3(Math.sin(swing) * 0.4, -1, 0).normalize();
        Vec3[] n = normals(down);
        for (int i = 0; i < 6; i++) {
            link(c, hand.add(down.scale(0.14 + i * 0.2)), down, n[i % 2], 0.28f, 0.14f, f.color, fade);
        }
        Vec3 tip = hand.add(down.scale(0.14 + 6 * 0.2 + 0.08));
        billboard(c, RenderType.eyes(GLOW), tip, 0.38f, 0, NenFx.HEAL, fade * (0.6f + 0.3f * Mth.sin(age * 0.5f)));
        billboard(c, RenderType.entityTranslucent(CROSS), tip, 0.18f, (float) swing, 0xFFFFFFFF, fade);
        // Halo de soin sur le corps
        if (!firstPerson(src)) billboard(c, RenderType.eyes(GLOW), center(src, c.pt), src.getBbHeight() * 0.55f, 0, NenFx.HEAL, fade * 0.35f);
    }

    /** Aiguille qui file puis reste plantée dans la cible. */
    /** Point de départ des aiguilles : la main, décalée dans le repère du lanceur (x droite, y haut, z avant), réglé avec l'outil de pose le 6 déc. */
    private static Vec3 needleStart(Entity src, float pt) {
        float yaw = Mth.rotLerp(pt, src.yRotO, src.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        return hand(src, pt).add(right.scale(0.15)).add(0, 0.30, 0).add(fwd.scale(-1.50));
    }

    private static void needle(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        float flight = 2.5f;
        if (f.dir == null) {
            Vec3 from = src != null ? needleStart(src, c.pt) : f.at;
            Vec3 aim = tgt != null ? center(tgt, c.pt) : f.at;
            f.dir = aim.subtract(from).normalize();
            f.offset = tgt == null ? Vec3.ZERO : new Vec3((hash(f.seed, 1) - 0.5) * tgt.getBbWidth() * 0.6,
                    (hash(f.seed, 2) - 0.2) * tgt.getBbHeight() * 0.4, (hash(f.seed, 3) - 0.5) * tgt.getBbWidth() * 0.6);
        }
        Vec3 hit = tgt != null ? center(tgt, c.pt).add(f.offset) : f.at;
        Vec3 pos;
        if (age < flight) {
            Vec3 from = src != null ? needleStart(src, c.pt) : hit.subtract(f.dir.scale(4));
            pos = from.lerp(hit, age / flight);
        } else {
            if (tgt == null && age > flight + 6) return; // dans le vide : elle tombe
            pos = hit.subtract(f.dir.scale(0.12)); // plantée : un bout dépasse
        }
        float fade = age > f.duration - 6 ? (f.duration - age) / 6f : 1f;
        // aiguille d'Illumi en 3D : tige métallique, pointe effilée, petite tête ronde à l'arrière
        float len = 0.75f;
        Mesh3D.Ctx m = mesh(c);
        Vec3 back = pos.subtract(f.dir.scale(len / 2)), tipBase = pos.add(f.dir.scale(len * 0.3f)), tip = pos.add(f.dir.scale(len / 2));
        Mesh3D.tube(m, Mesh3D.solid(m), java.util.List.of(back, tipBase), 0.03f, 0.026f, 0xC9CBD6, fade, 6, true);
        Mesh3D.cone(m, Mesh3D.solid(m), tipBase, tip, 0.026f, 0xE4E6EE, fade, 6, true);
        Mesh3D.sphere(m, Mesh3D.solid(m), back, 0.05f, 0x8A6CC0, fade, 4, 6, null, true, false);
        if (!f.impactDone && age >= flight && tgt != null) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.IMPACT, hit, 0.6f, NenFx.MANIPULATOR, 6));
        }
    }

    /**
     * Boule de la Pierre en charge, à côté du poing.
     * <ul>
     *     <li>Pierre normale : une demi-taille de joueur, qui palpite et change de couleur à chaque palier
     *         (orange → jaune → blanc incandescent), avec un éclat à chaque changement ;</li>
     *     <li>sans retenue : elle enfle une fois jusqu'à deux fois la taille du lanceur, puis se recondense,
     *         minuscule et aveuglante (ceux qui la regardent sont éblouis).</li>
     * </ul>
     */
    /** Âge (ticks) de la charge de Jajanken du lanceur, ou -1 : sert à retirer peu à peu l'aura du corps vers le poing. */
    static float chargeAge(LivingEntity e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return -1f;
        for (Fx f : ACTIVE) if (((f.kind == NenFx.Kind.CHARGE_ORB && f.size <= 2.5f) || f.kind == NenFx.Kind.JAJANKEN_CHARGE) && f.source == e.getId()) return fxNow(mc) - f.start;
        return -1f;
    }

    /** Libération du Jajanken : Pierre (boule lancée) : éclair et pointes d'énergie à la place du poing. */
    private static void gonBurst(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        boolean epic = f.size > 1.5f;
        float half = Math.max(0.3f, src.getBbHeight() * 0.25f) * (epic ? 0.8f : 1f);
        Vec3 look = src.getViewVector(c.pt);
        Vec3 right = horizontalRight(src, c.pt);
        Vec3 at;
        if (firstPerson(src)) {
            at = handOnScreen(c, 0.56, -0.32);
            half *= (epic ? 0.2f : 0.4f) * handScale(c);
        } else {
            at = center(src, c.pt).add(right.scale(0.5 + half)).add(look.scale(0.5)).add(0, half * 0.5, 0);
        }
        GonAura.burst(mesh(c), at, half, Mth.clamp(age / f.duration, 0f, 1f), epic);
    }

    private static void chargeOrb(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        if (f.size > 2.5f) { // masse d'aura tenue entre les mains (Renvoi de projectile) : stable, qui respire doucement
            auraMass(c, f, src, age);
            return;
        }
        boolean epic = f.size > 1.5f;
        // Jajanken : orange → jaune → blanc ; une autre couleur (boule de Silva…) garde la sienne en s'éclaircissant
        boolean gon = (f.color & 0xFFFFFF) == (NenFx.ENHANCER & 0xFFFFFF) || epic;
        int[] colors = gon ? new int[]{NenFx.ENHANCER, 0xFFFFA828, 0xFFFFC84A, 0xFFFFE08C}
                : new int[]{f.color, f.color, 0xFF000000 | AuraOrb3D.mix(f.color, 0xFFFFFF, 0.3f), 0xFF000000 | AuraOrb3D.mix(f.color, 0xFFFFFF, 0.5f)};
        float half, flash = 0f;
        int color;
        float power = 1f;
        if (!epic) {
            float cycle = 26f;
            if (gon) colors = new int[]{NenFx.ENHANCER, 0xFFFFA828, 0xFFFFC84A, 0xFFFFE08C}; // jamais de blanc plein : l'aura se concentre
            int tier = Math.min(colors.length - 1, (int) (age / cycle));
            power = Math.min(1f, age / (cycle * 3f));
            float inCycle = age - tier * cycle;
            half = Math.max(0.3f, src.getBbHeight() * 0.25f) * (1f + 0.06f * Mth.sin(age * 1.1f));
            color = colors[tier];
            if (tier > 0 && inCycle < 4) flash = 1f - inCycle / 4f;
        } else {
            float grow = 20f, squeeze = 5f;
            float maxHalf = Math.max(1.9f, src.getBbHeight() * 1.05f);
            float small = 0.22f;
            if (age < grow) {
                half = 0.2f + (maxHalf - 0.2f) * ease(age / grow);
                color = colors[Math.min(3, (int) (age / grow * 4))];
                power = age / grow;
            } else if (age < grow + squeeze) {
                float k = (age - grow) / squeeze;
                half = maxHalf + (small - maxHalf) * ease(k);
                color = colors[3];
                power = 1f;
                flash = k;
            } else {
                half = small * 1.6f * (1f + 0.12f * Mth.sin(age * 2.3f)); // noyau compact et dense, jamais un disque blanc
                color = colors[3];
                power = 1f;
            }
        }
        Vec3 look = src.getViewVector(c.pt);
        Vec3 right = horizontalRight(src, c.pt);
        Vec3 at;
        boolean self = firstPerson(src);
        if (self) {
            // Dans la main, là où on la voit à l'écran (même repère que les chaînes) : toujours devant le bras, même en
            // regardant le sol (avant, point fixe à 6 blocs dans le regard : il passait sous le terrain et disparaissait)
            at = handOnScreen(c, 0.56, -0.32);
            half *= (epic ? 0.15f : 0.4f) * handScale(c);
        } else {
            at = center(src, c.pt).add(right.scale(0.5 + half)).add(look.scale(0.3)).add(0, half * 0.5, 0);
        }
        // boule d'aura en 3D dans le poing (mêmes couches que la boule lancée)
        float peak = Mth.clamp((age - (f.duration - 16f)) / 14f, 0f, 1f); // dernier instant avant le départ automatique
        if (epic && self) ImpactFrameClient.dim(0.12f + 0.13f * power); // ambiance plus lourde pendant la charge ultime
        if (gon) {
            // Gon : aura organique (flammes, rubans, fragments) ; la charge passe de la concentration à la compression
            float conc, comp;
            if (!epic) {
                conc = Mth.clamp(power / 0.6f, 0f, 1f);
                comp = Mth.clamp((power - 0.6f) / 0.4f, 0f, 1f);
            } else if (age < 20f) {
                conc = age / 20f;
                comp = 0f;
            } else {
                conc = 1f;
                comp = age < 25f ? (age - 20f) / 5f : 1f;
            }
            GonAura.fist(mesh(c), self, at, half, age, conc, comp, peak, epic);
        } else {
            gatherAura(c, at, half, color, age, power, epic ? 2.4f : 1f, self, peak);
        }
        if (!self) {
            if (age < TRANSFER_TICKS + 10f) transferArcs(c, src, at, age, color);
            forearmAura(c, src, at, half, age, power, epic);
        }
    }

    /**
     * L'aura enveloppe le poing et l'avant-bras (le bras entier en ultime), comme une gaine dorée dense, au lieu d'une
     * boule posée à côté de la main.
     */
    private static void forearmAura(Ctx c, Entity src, Vec3 fist, float half, float age, float power, boolean epic) {
        Mesh3D.Ctx mm = mesh(c);
        Vec3 toBody = center(src, c.pt).add(0, src.getBbHeight() * 0.25f, 0).subtract(fist);
        if (toBody.lengthSqr() < 1e-4) return;
        Vec3 dir = toBody.normalize();
        float len = (epic ? 0.95f : 0.45f) * src.getBbHeight() * 0.55f;
        float w = Math.max(0.1f, src.getBbHeight() * (epic ? 0.11f : 0.075f)) * (0.6f + 0.5f * power);
        List<Vec3> path = new ArrayList<>();
        for (int k = 0; k <= 6; k++) {
            float t = k / 6f;
            path.add(fist.add(dir.scale(len * t)).add(0, 0.03f * Mth.sin(age * 0.8f + t * 5f), 0));
        }
        int rgb = epic ? 0xFFC030 : 0xFFA020;
        Mesh3D.tube(mm, Mesh3D.solid(mm), path, t -> w * (1.15f - 0.55f * t) * (1f + 0.08f * Mth.sin(age * 1.4f + t * 9f)), rgb, 0.38f + 0.2f * power, 8, false, true);
    }

    /** Durée (ticks) pendant laquelle l'aura du corps se retire vers le poing. */
    static final float TRANSFER_TICKS = 24f;

    /**
     * L'aura du corps est aspirée : des rubans d'énergie partent des côtés du corps (là où était l'aura), à toutes
     * les hauteurs, et s'incurvent vers le poing droit. Intenses au début, ils s'espacent ensuite.
     */
    private static void transferArcs(Ctx c, Entity src, Vec3 fist, float age, int color) {
        Mesh3D.Ctx mm = mesh(c);
        VertexConsumer glow = Mesh3D.glow(mm);
        float h = src.getBbHeight(), w = Math.max(0.5f, src.getBbWidth());
        float strength = Mth.clamp(1f - (age - TRANSFER_TICKS * 0.5f) / (TRANSFER_TICKS * 0.5f + 10f), 0.15f, 1f);
        Vec3 base = src.getPosition(c.pt);
        int n = Math.round(18 * strength) + 4;
        for (int k = 0; k < n; k++) {
            float cyc = age * 0.09f + k * 0.2f;
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            float ang = (k * 2.399f + gen * 1.3f);
            float hy = h * (0.05f + 0.9f * hash(k * 7 + gen * 3, 11));
            Vec3 start = base.add(Mth.cos(ang) * w * 0.8f, hy, Mth.sin(ang) * w * 0.8f);
            java.util.List<Vec3> path = new java.util.ArrayList<>();
            for (int sgm = 0; sgm <= 6; sgm++) {
                float t = Math.min(1f, Math.max(0f, ph - (6 - sgm) * 0.05f));
                float e = t * t * (3f - 2f * t);
                // trajectoire courbe : droite vers le poing, plus un enroulement qui se résorbe à l'arrivée
                Vec3 p = start.lerp(fist, e);
                float wind = (1f - e) * e * 1.6f;
                Vec3 side = fist.subtract(start).cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
                path.add(p.add(side.scale(wind * w * 0.8f * (k % 2 == 0 ? 1 : -1))).add(0, wind * 0.25f, 0));
            }
            float fade = Mth.sin(Mth.PI * ph) * strength;
            Mesh3D.tube(mm, glow, path, 0.01f, 0.05f, AuraOrb3D.mix(0xFF8A10, 0xFFD050, ph), 0.8f * fade, 5, false);
        }
    }

    /**
     * Charge de la Pierre comme dans l'anime : l'aura de l'environnement converge en spirale vers le poing, qui rougeoie
     * de plus en plus. Un noyau chaud et une enveloppe très translucide (jamais une boule blanche opaque), des traînées
     * qui aspirent vers le centre, plus nombreuses et plus vives à mesure que la charge monte.
     */
    private static void gatherAura(Ctx c, Vec3 at, float r, int color, float age, float power, float boost, boolean additive, float peak) {
        Mesh3D.Ctx mm = mesh(c);
        // 3e personne : sur un ciel clair, la lumière additive sature en blanc ; on mélange en translucide pour garder l'orange
        VertexConsumer glow = additive ? Mesh3D.glow(mm) : Mesh3D.solid(mm);
        final int ORANGE = 0xFF7A10, GOLD = 0xFFD23C, HOT = 0xFFF2B8;
        float pulse = 1f + 0.07f * Mth.sin(age * 1.3f);
        float grow = 0.55f + 0.45f * power + 0.25f * peak;

        // 1. Rubans d'aura en spirale, tous reliés au centre : fins au loin, plus larges au milieu, effilés au cœur
        int ribbons = boost > 1.5f ? 12 : 7;
        for (int k = 0; k < ribbons; k++) {
            float baseAng = k * Mth.TWO_PI / ribbons + age * 0.035f * (k % 2 == 0 ? 1f : 0.8f);
            float tilt = Mth.sin(k * 2.1f) * 0.75f;
            List<Vec3> path = new ArrayList<>();
            int segs = 12;
            for (int sg = 0; sg <= segs; sg++) {
                float t = sg / (float) segs;                       // 0 = loin, 1 = au centre
                float rad = r * (2.6f * boost * 0.6f + 1.0f) * (additive ? 1f : 0.6f) * (float) Math.pow(1f - t, 1.5f) * (0.75f + 0.25f * grow) + r * 0.25f;
                float th = baseAng + (1f - t) * (2.6f + 0.6f * boost) + 0.25f * Mth.sin(age * 0.2f + k);
                float yy = tilt * rad * (1f - t) * 0.8f;
                path.add(at.add(Mth.cos(th) * rad, yy, Mth.sin(th) * rad));
            }
            float wMax = r * (0.07f + 0.025f * boost) * grow * (additive ? 1f : 0.6f);
            int far = additive ? GOLD : AuraOrb3D.mix(HOT, GOLD, 0.4f), near = additive ? AuraOrb3D.mix(GOLD, ORANGE, 0.7f) : AuraOrb3D.mix(GOLD, ORANGE, 0.6f);
            Mesh3D.tube(mm, glow, path, t -> wMax * (float) Math.pow(Mth.sin(Mth.PI * Math.min(1f, t * 0.92f + 0.04f)), 0.8f) + r * 0.006f,
                    k % 2 == 0 ? far : near, (0.35f + 0.4f * power) * (additive ? 0.5f : 1.1f), 5, false);
        }

        // 2. Centre rayonnant à deux couleurs dominantes : cœur jaune-blanc, halo et pointes orange
        Mesh3D.sphere(mm, glow, at, r * (0.30f + 0.12f * peak) * pulse * grow, HOT, 0.65f + 0.3f * peak, 8, 12, null, false, false);
        Mesh3D.sphere(mm, glow, at, r * 0.62f * pulse * grow, ORANGE, 0.35f + 0.15f * power, 10, 16, null, false, true);
        int spikes = Math.round((9 + 7 * power) * (boost > 1.5f ? 1.5f : 1f));
        for (int k = 0; k < spikes; k++) {
            float a1 = k * 2.399f + age * 0.05f, a2 = (k * 0.97f) % 1.6f - 0.8f;
            Vec3 d = new Vec3(Mth.cos(a1) * Mth.cos(a2), Mth.sin(a2), Mth.sin(a1) * Mth.cos(a2));
            boolean longOne = k % 2 == 0;
            float len = r * (longOne ? 1.15f : 0.8f) * grow * (0.85f + 0.15f * Mth.sin(age * 1.7f + k * 1.9f)) * (1f + 0.3f * peak);
            Mesh3D.cone(mm, glow, at.add(d.scale(r * 0.3f)), at.add(d.scale(r * 0.3f + len)), r * 0.09f * grow,
                    longOne ? ORANGE : GOLD, 0.85f, 4, false);
        }

        // 3. Contour du cercle avec de petits traits : ils s'allument un à un, c'est la jauge de la charge
        Vec3 toCam = c.cam.subtract(at);
        Vec3[] bs = Mesh3D.basis(toCam.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : toCam);
        float ringR = r * (1.35f + 0.1f * boost);
        int ticks = 28 + (boost > 1.5f ? 16 : 0);
        int lit = Math.round(ticks * Math.min(1f, power + peak));
        List<Vec3> circle = new ArrayList<>();
        for (int k = 0; k <= 40; k++) {
            float th = Mth.TWO_PI * k / 40f;
            circle.add(at.add(bs[0].scale(Mth.cos(th) * ringR)).add(bs[1].scale(Mth.sin(th) * ringR)));
        }
        Mesh3D.tube(mm, glow, circle, r * 0.01f, r * 0.01f, GOLD, 0.3f, 3, false);
        for (int k = 0; k < ticks; k++) {
            float th = Mth.TWO_PI * k / ticks - Mth.HALF_PI;
            Vec3 dir = bs[0].scale(Mth.cos(th)).add(bs[1].scale(Mth.sin(th)));
            boolean on = k < lit;
            float len = r * (k % 4 == 0 ? 0.3f : 0.17f);
            Mesh3D.tube(mm, glow, List.of(at.add(dir.scale(ringR)), at.add(dir.scale(ringR + len))), r * 0.014f, r * 0.014f,
                    on ? (k % 4 == 0 ? HOT : GOLD) : ORANGE, on ? 0.85f : 0.2f, 3, false);
        }

        // lignes radiales contrastées : claires et sombres (encre) qui foncent vers le poing
        int rays = Math.round((8 + 10 * power + 16 * peak) * (1f + 0.5f * (boost - 1f)));
        for (int k = 0; k < rays; k++) {
            float sp = (0.2f + 0.15f * peak) * boost;
            float cyc = age * sp + k * 0.381f;
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            float a1 = (k * 2.399f + gen * 1.7f), a2 = (k * 1.37f + gen * 0.93f) % 1.4f - 0.7f;
            Vec3 d = new Vec3(Mth.cos(a1) * Mth.cos(a2), Mth.sin(a2), Mth.sin(a1) * Mth.cos(a2));
            float far = r * (3.4f * boost) * (1f - ph * ph) + r * 1.6f;
            float near = Math.max(r * 1.5f, far - r * (0.5f + 0.4f * boost) * (1f - ph * 0.5f));
            float fadeR = Mth.sin(Mth.PI * ph) * (0.4f + 0.6f * power);
            List<Vec3> seg = List.of(at.add(d.scale(far)), at.add(d.scale(near)));
            float wR = 0.0015f + r * (0.004f + 0.003f * peak);
            if (k % 2 == 0) Mesh3D.tube(mm, glow, seg, wR, wR, k % 4 == 0 ? 0xFFF4D0 : GOLD, 0.5f * fadeR, 3, false);
        }
        // micro-lignes verticales pulsées et étincelles dorées autour du poing
        int mic = 6 + Math.round(10 * power);
        for (int k = 0; k < mic; k++) {
            float cyc = age / (5f + 3f * hash(k, 21)) + hash(k, 22);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            float ang = (k + gen * 5) * 2.399f;
            float rr = r * (0.5f + 0.9f * hash(k + gen * 7, 23));
            Vec3 b0 = at.add(Mth.cos(ang) * rr, (hash(k + gen, 24) - 0.5f) * r, Mth.sin(ang) * rr);
            float a = Mth.sin(Mth.PI * ph);
            Mesh3D.sphere(mm, glow, b0.add(0, r * 0.9f * ph, 0), r * 0.025f, 0xFFE090, 0.8f * a, 4, 6, null, false, false);
        }
        // lignes sombres (encre) en dernier : changer de tampon invalide les références précédentes
        int darkRays = Math.round((8 + 10 * power + 16 * peak) * (1f + 0.5f * (boost - 1f)));
        for (int k = 0; k < darkRays; k++) {
            float sp = (0.2f + 0.15f * peak) * boost;
            float cyc = age * sp + k * 0.381f;
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            float a1 = (k * 2.399f + gen * 1.7f), a2 = (k * 1.37f + gen * 0.93f) % 1.4f - 0.7f;
            Vec3 d = new Vec3(Mth.cos(a1) * Mth.cos(a2), Mth.sin(a2), Mth.sin(a1) * Mth.cos(a2));
            float far = r * (3.4f * boost) * (1f - ph * ph) + r * 1.6f;
            float near = Math.max(r * 1.5f, far - r * (0.5f + 0.4f * boost) * (1f - ph * 0.5f));
            float fadeR = Mth.sin(Mth.PI * ph) * (0.4f + 0.6f * power);
            List<Vec3> seg = List.of(at.add(d.scale(far)), at.add(d.scale(near)));
            float wR = 0.0015f + r * (0.004f + 0.003f * peak);
            if (k % 2 != 0) Mesh3D.tube(mm, Mesh3D.solid(mm), seg, wR * 1.3f, wR * 1.3f, 0x1A0C04, 0.75f * fadeR, 3, false);
        }
    }

    /** Grosse masse d'aura élastique devant la poitrine, entre les mains ; elle respire sans clignoter. */
    private static void auraMass(Ctx c, Fx f, Entity src, float age) {
        float breathe = 1f + 0.05f * Mth.sin(age * 0.5f);
        float half = Math.max(0.45f, src.getBbHeight() * 0.3f) * breathe;
        Vec3 look = src.getViewVector(c.pt);
        Vec3 at;
        if (firstPerson(src)) {
            Vec3 right = look.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
            at = src.getEyePosition(c.pt).add(look.scale(5.0)).add(right.scale(1.6)).add(0, -0.6, 0);
            half *= 0.6f;
        } else {
            at = center(src, c.pt).add(look.scale(0.9 + half * 0.5)).add(0, 0.1, 0);
        }
        billboard(c, RenderType.eyes(GLOW), at, half * 3.2f, 0, f.color, 0.35f);
        AuraOrb3D.render(mesh(c), at, half, f.color, age, false);
        billboard(c, RenderType.eyes(GLOW), at, half * 1.6f, 0, 0xFFFFFFFF, 0.25f);
    }

    /** Montée d'aura : deux anneaux qui remontent le long du corps et une lueur. */
    private static void flare(Ctx c, Fx f, float t) {
        Entity src = entity(f.source);
        if (src == null) return;
        Vec3 base = src.getPosition(c.pt);
        float h = src.getBbHeight();
        float radius = Math.max(0.5f, src.getBbWidth()) * 0.95f * f.size;
        for (int k = 0; k < 2; k++) {
            float tk = t * 1.3f - k * 0.3f;
            if (tk < 0 || tk > 1) continue;
            Vec3 p = base.add(0, h * ease(tk), 0);
            float r = radius * (1.1f - 0.3f * tk);
            // anneau d'aura en 3D qui remonte le long du corps
            Mesh3D.Ctx m = mesh(c);
            Mesh3D.torus(m, Mesh3D.glow(m), p, new Vec3(0, 1, 0), r * 0.75f, 0.05f, f.color & 0xFFFFFF, 1f - tk, 28, 5, false);
        }
        // Lueur sur le corps, sauf pour soi en vue subjective (elle teinterait tout l'écran)
        if (!firstPerson(src)) billboard(c, RenderType.eyes(GLOW), base.add(0, h * 0.5, 0), h * 0.8f * f.size, 0, f.color, 0.5f * (1f - t));
    }

    /**
     * Les blocs du sol sautent en vague : chaque anneau (1, 2, 3… blocs du centre) se soulève puis retombe, un peu
     * après le précédent. On dessine une copie du vrai bloc, soulevée et penchée, par-dessus.
     */
    private static void quake(Ctx c, Fx f, float age) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        int radius = Math.max(1, Math.round(f.size));
        net.minecraft.core.BlockPos center = net.minecraft.core.BlockPos.containing(f.at.x, f.at.y - 0.5, f.at.z);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius + 0.3 || d < 0.9) continue;
                float local = age - (float) d * 1.6f;
                if (local < 0 || local > 8) continue;
                net.minecraft.core.BlockPos p = surface(mc.level, center.offset(dx, 0, dz));
                if (p == null) continue;
                net.minecraft.world.level.block.state.BlockState s = mc.level.getBlockState(p);
                if (s.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) continue;
                int h = (p.getX() * 73856093) ^ (p.getZ() * 19349663);
                float lift = Mth.sin(local / 8f * Mth.PI) * (0.45f + 0.3f * ((h >>> 3) & 3) / 3f)
                        * (1f - (float) d / (radius + 1) * 0.5f);
                float tilt = lift * (((h >>> 7) & 1) == 0 ? 25f : -25f);
                c.pose.pushPose();
                c.pose.translate(p.getX() - c.cam.x, p.getY() - c.cam.y + lift, p.getZ() - c.cam.z);
                c.pose.translate(0.5, 0.5, 0.5);
                c.pose.mulPose(com.mojang.math.Axis.of(new Vector3f((float) -dz, 0, (float) dx).normalize()).rotationDegrees(tilt));
                c.pose.translate(-0.5, -0.5, -0.5);
                mc.getBlockRenderer().renderSingleBlock(s, c.pose, c.buffers,
                        net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level, p.above()), OverlayTexture.NO_OVERLAY);
                c.pose.popPose();
            }
        }
    }

    /** Bloc plein dont le dessus est libre, à deux blocs près de la hauteur donnée. */
    private static net.minecraft.core.BlockPos surface(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos start) {
        for (int dy = 2; dy >= -2; dy--) {
            net.minecraft.core.BlockPos p = start.offset(0, dy, 0);
            if (!level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) return p;
        }
        return null;
    }

    /**
     * Papier : la paume s'illumine et une vague d'aura part en cône. Cinq anneaux encrés s'élargissent en filant vers
     * le bout du cône, avec un cœur lumineux qui s'étire puis s'efface.
     */
    // ---------- Images dessinées (Kannon…) ----------

    private static final java.util.Map<NenFx.Sprite, ResourceLocation> SPRITES = new java.util.EnumMap<>(NenFx.Sprite.class);

    private static ResourceLocation spriteTex(NenFx.Sprite s) {
        return SPRITES.computeIfAbsent(s, k -> tex("sprite_" + k.name().toLowerCase(java.util.Locale.ROOT)));
    }

    /**
     * Image dessinée : elle gonfle en apparaissant (15 % du temps) et s'efface à la fin (25 %).
     * <ul>
     *   <li>KANNON : statue 3D derrière le lanceur, tournée comme lui (figée au premier dessin), auréole et nimbe ;</li>
     *   <li>KANNON_HANDS : mains dorées 3D sur les poings du lanceur, doigts vers où il regarde.</li>
     * </ul>
     */
    private static void sprite(Ctx c, Fx f, float t) {
        NenFx.Sprite[] all = NenFx.Sprite.values();
        if (f.target < 0 || f.target >= all.length) return;
        NenFx.Sprite sprite = all[f.target];
        Entity src = entity(f.source);
        float in = Math.min(1f, t / 0.15f), out = Math.min(1f, (1f - t) / 0.25f);
        float alpha = Math.max(0f, Math.min(in, out));
        float scale = 0.6f + 0.4f * ease(in);
        ResourceLocation tex = spriteTex(sprite);
        switch (sprite) {
            case KANNON -> {
                if (f.dir == null) {
                    float yaw = src != null ? src.getYRot() : 0f;
                    f.dir = Vec3.directionFromRotation(0, yaw);
                    f.offset = src != null ? src.position() : f.at;
                }
                Vec3 fwd = f.dir;
                float h = f.size * scale;
                Vec3 base = f.offset.subtract(fwd.scale(2.6)).add(0, (1f - scale) * -0.5, 0);
                // caméra derrière la statue (vue de dos) : elle se fait presque transparente, sans halo
                boolean behind = c.cam.subtract(base).dot(fwd) < 0.5;
                if (behind) alpha *= 0.12f;
                Sprites3D.kannon(mesh(c), base, fwd, h, f.color, c.now + c.pt, alpha, !behind);
            }
            case SUN -> {
                Vec3 at = (src != null ? src.position() : f.at).add(0, (src != null ? src.getBbHeight() : 2) + 2.2, 0);
                float spin = (c.now + c.pt) * 0.05f;
                Sprites3D.sun(mesh(c), at, f.size * 0.45f * scale, f.color, spin, alpha);
            }
            case POT_CLEAN -> {
                Vec3 at = (src != null ? src.position() : f.at).add(0, (src != null ? src.getBbHeight() : 1.8) + 0.9, 0);
                float bob = Mth.sin((c.now + c.pt) * 0.2f) * 0.08f;
                billboard(c, RenderType.entityTranslucent(tex), at.add(0, bob, 0), f.size * 0.6f * scale, 0, 0xFFFFFFFF, alpha);
            }
            case DOOR_MARK -> {
                billboard(c, RenderType.eyes(tex), f.at, f.size * 0.5f, 0, f.color, alpha);
                billboard(c, RenderType.eyes(GLOW), f.at, f.size * 0.7f, 0, f.color, alpha * 0.4f);
            }
            case WINGS -> {
                if (src == null) return;
                float yaw = src instanceof LivingEntity le ? Mth.lerp(c.pt, le.yBodyRotO, le.yBodyRot) : src.getYRot();
                Vec3 fwd = Vec3.directionFromRotation(0, yaw), side = fwd.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 base = src.getPosition(c.pt).add(0, src.getBbHeight() * 0.35, 0).subtract(fwd.scale(0.35));
                float flap = 0.75f + 0.25f * Mth.sin((c.now + c.pt) * 0.6f);
                float h = f.size * 0.75f, w = f.size * flap;
                Vec3 back = fwd.scale(-0.25 * (1 - flap));
                Vec3 p0 = base.add(side.scale(-w)).add(back), p1 = base.add(side.scale(w)).add(back);
                quad(c, RenderType.entityTranslucent(tex), p0, p1, p1.add(0, h, 0), p0.add(0, h, 0), 0xFFFFFFFF, alpha * 0.85f);
                quad(c, RenderType.eyes(tex), p0, p1, p1.add(0, h, 0), p0.add(0, h, 0), f.color, alpha * 0.3f);
            }
            case DRAGON, DEMON, SMOKE_SOLDIER, NOTE, DRAGON_DIVE, COOKIE, BLINKY, BOOK, CLOWN, HEART, PAPER,
                 SCYTHE, RIFLE, STAFF, FEAR -> simpleSprite(c, f, t, sprite, src, tex, alpha, scale);
            case BOMB -> {
                // collée au-dessus de la cible ; pas de fondu de sortie (elle explose)
                Vec3 at = src != null ? src.getPosition(c.pt).add(0, src.getBbHeight() + 0.8, 0) : f.at;
                float a = Math.min(1f, t / 0.1f);
                int left = Mth.clamp((int) Math.ceil((1f - t) * f.duration / 20f), 0, 9);
                float pulse = 1f + 0.12f * Math.max(0f, 1f - ((1f - t) * f.duration % 20f) / 6f);
                float half = f.size * 0.5f * pulse;
                // bombe en 3D : sphère noire, mèche qui crépite, chiffre du compte à rebours face à la caméra
                Mesh3D.Ctx m = mesh(c);
                float r = half * 0.62f;
                Mesh3D.sphere(m, Mesh3D.solid(m), at, r, 0x3A3644, a, 12, 16, null, true, false);
                Vec3 fuseBase = at.add(0, r * 0.95, 0);
                Mesh3D.tube(m, Mesh3D.solid(m), java.util.List.of(fuseBase, fuseBase.add(r * 0.15, r * 0.35, 0), fuseBase.add(r * 0.35, r * 0.5, 0)),
                        r * 0.08f, r * 0.06f, 0x9A6E3C, a, 5, true);
                float spark = 0.7f + 0.3f * Mth.sin((c.now + c.pt) * 2.1f);
                Mesh3D.sphere(m, Mesh3D.glow(m), fuseBase.add(r * 0.35, r * 0.5, 0), r * 0.16f * spark, 0xFFB030, a, 5, 6, null, false, false);
                Mesh3D.sphere(m, Mesh3D.glow(m), at, r * 1.35f, f.color & 0xFFFFFF, a * 0.3f, 8, 10, null, false, true);
                billboard(c, RenderType.entityTranslucent(WHITE), at.add(towardCam(c, at, r + 0.01)), half * 0.32f, 0, 0xFFFFF0DC, a);
                billboardUV(c, RenderType.entityTranslucent(DIGITS), at.add(towardCam(c, at, r + 0.03)),
                        half * 0.3f, left / 10f, (left + 1) / 10f, 0xFFFFFFFF, a);
            }
            case KANNON_HANDS -> {
                if (src != null) {
                    Sprites3D.kannonHand(mesh(c), hand(src, c.pt), src.getViewVector(c.pt), f.size * 0.9f * scale, f.color, alpha);
                } else {
                    // paume de Kannon qui s'abat du ciel (épreuve de Netero) : elle plane, puis tombe d'un coup
                    float fall = t < 0.7f ? 0f : ease((t - 0.7f) / 0.3f);
                    Vec3 at = f.at.add(0, 0.6 * Mth.sin(t * 6f) * (1f - fall) - 3.0 * fall, 0);
                    Sprites3D.kannonHand(mesh(c), at, new Vec3(0, -1, 0.0001), f.size * 0.9f, f.color, alpha);
                }
            }
        }
    }

    /**
     * Images simples, face caméra :
     * DRAGON file du lanceur au point ; DRAGON_DIVE pique du ciel ; DEMON, SMOKE_SOLDIER, NOTE posés au point
     * (léger balancement) ; COOKIE à côté du lanceur ; BLINKY devant lui ; BOOK dans sa main ; CLOWN et HEART
     * au-dessus de l'entité d'attache.
     */
    private static void simpleSprite(Ctx c, Fx f, float t, NenFx.Sprite sprite, Entity src, ResourceLocation tex,
                                     float alpha, float scale) {
        float time = c.now + c.pt;
        Vec3 at;
        float size = f.size * scale, spin = 0;
        switch (sprite) {
            case DRAGON -> {
                Vec3 from = src != null ? src.getEyePosition(c.pt) : f.at;
                float k = ease(Math.min(1f, t * 1.6f));
                // trajectoire en arc (sur le côté et vers le haut) : il ne se cache pas derrière le lanceur
                Vec3 path = f.at.subtract(from);
                Vec3 side = path.cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
                float arc = Mth.sin(k * Mth.PI);
                at = from.lerp(f.at, k).add(side.scale(arc * 2.6)).add(0, arc * 1.4 + Mth.sin(time * 0.5f) * 0.25f, 0);
                alpha = Math.min(alpha, 1f);
            }
            case DRAGON_DIVE -> {
                float k = Math.min(1f, t * 1.8f);
                at = f.at.add(0, 7 * (1 - k * k), 0);
            }
            case COOKIE -> {
                Vec3 base = src != null ? src.getPosition(c.pt) : f.at;
                float yaw = src != null ? src.getYRot() : 0;
                Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
                at = base.add(right.scale(1.1)).add(0, 0.9 + Mth.sin(time * 0.25f) * 0.08f, 0);
            }
            case BLINKY -> {
                at = src != null ? src.getEyePosition(c.pt).add(src.getViewVector(c.pt).scale(1.6)).add(0, -0.5, 0) : f.at;
                spin = Mth.sin(time * 0.8f) * 0.08f;
            }
            case BOOK -> at = src != null ? hand(src, c.pt).add(0, 0.25, 0) : f.at;
            case SCYTHE, RIFLE, STAFF -> {
                at = src != null ? hand(src, c.pt).add(0, 0.2, 0) : f.at;
                // la faux fauche d'un côté à l'autre, le bâton tourne, le fusil recule au tir
                if (sprite == NenFx.Sprite.SCYTHE) spin = 1.2f - 2.4f * ease(Math.min(1f, t * 2f));
                else if (sprite == NenFx.Sprite.STAFF) spin = t * 6.28f;
                else at = at.add(0, Mth.sin(time * 1.5f) * 0.03f, 0);
            }
            case PAPER -> {
                float ph = (float) (f.at.x * 3.1 + f.at.z * 1.7);
                at = f.at.add(Mth.sin(time * 0.15f + ph) * 0.4f, Mth.sin(time * 0.3f + ph) * 0.15f + t * 0.6f,
                        Mth.cos(time * 0.13f + ph) * 0.4f);
                spin = Mth.sin(time * 0.4f + ph) * 0.9f;
            }
            case FEAR -> {
                // plus de goutte : le corps frissonne (traits de tremblement qui vibrent autour) et de la sueur froide
                // perle de la tête et tombe ; plus la peur est forte, plus ça vibre
                if (src == null) return;
                Vec3 base = src.getPosition(c.pt);
                float h = src.getBbHeight(), w = Math.max(0.4f, src.getBbWidth());
                float vib = 0.03f + 0.025f * f.size;
                float a = Math.min(1f, alpha * 1.4f);
                for (int k = 0; k < 6; k++) {
                    double ang = k * Math.PI / 3 + hash(f.seed, k) * 0.8;
                    double rad = w * 0.75 + 0.05 * Mth.sin(time * 1.3f + k);
                    float jit = Mth.sin(time * 9f + k * 2.1f) * vib;
                    double y0 = h * (0.3 + 0.35 * hash(f.seed, k + 9));
                    Vec3 p = base.add(Math.cos(ang) * rad + jit, y0, Math.sin(ang) * rad + jit);
                    ribbon(c, RenderType.eyes(GLOW), p, p.add(0, h * 0.18, 0), 0.025f, 0xFFB4C8FF, a * 0.55f);
                }
                for (int k = 0; k < 2; k++) {
                    float fall = (time * 0.035f + k * 0.5f) % 1f;
                    Vec3 d = base.add(Math.cos(k * 2.6 + 1) * w * 0.35, h * 0.95 - fall * h * 0.45, Math.sin(k * 2.6 + 1) * w * 0.35);
                    billboard(c, RenderType.eyes(GLOW), d, 0.07f, 0, 0xFF8CC8FF, a * (1f - fall));
                }
                return;
            }
            case CLOWN, HEART -> {
                Vec3 base = src != null ? src.getPosition(c.pt).add(0, src.getBbHeight() + 0.7, 0) : f.at;
                at = base.add(0, Mth.sin(time * 0.2f) * 0.07f, 0);
                if (sprite == NenFx.Sprite.CLOWN) spin = Mth.sin(time * 0.6f) * 0.15f;
            }
            default -> {
                at = f.at.add(0, Mth.sin(time * 0.3f + (float) f.at.x) * 0.06f, 0);
                if (sprite == NenFx.Sprite.NOTE) at = at.add(0, t * 0.8, 0);
            }
        }
        // modèle 3D quand il existe (dragon, démon, Cookie, cœur, note, armes…) ; sinon l'image dessinée
        Vec3 heading = sprite == NenFx.Sprite.DRAGON ? f.at.subtract(src != null ? src.getEyePosition(c.pt) : f.at.add(0, 0, -1))
                : sprite == NenFx.Sprite.DRAGON_DIVE ? new Vec3(0, -1, 0.2)
                : src != null ? src.getViewVector(c.pt) : new Vec3(0, 0, 1);
        if (Sprites3D.render(mesh(c), sprite, at, size, f.color, time, alpha, heading, spin)) return;
        boolean glow = sprite == NenFx.Sprite.DRAGON || sprite == NenFx.Sprite.DRAGON_DIVE || sprite == NenFx.Sprite.DEMON;
        if (glow) billboard(c, RenderType.eyes(GLOW), at, size * 1.1f, 0, f.color, alpha * 0.45f);
        float k = sprite == NenFx.Sprite.DRAGON ? 0.8f : 0.5f; // le dragon de Zeno est plus massif
        billboard(c, RenderType.entityTranslucent(tex), at, size * k, spin, 0xFFFFFFFF, alpha * 0.92f);
    }

    private static void palmWave(Ctx c, Fx f, float t) {
        Entity src = entity(f.source);
        if (f.offset == null) {
            // origine et direction figées au premier dessin : la vague ne suit pas la tête ensuite
            Vec3 o = src != null ? hand(src, c.pt) : f.at;
            f.offset = o;
            f.dir = f.at.subtract(o).normalize();
        }
        Vec3 o = f.offset, dir = f.dir;
        Vec3 u = dir.cross(new Vec3(0, 1, 0));
        u = u.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : u.normalize();
        Vec3 v = u.cross(dir).normalize();
        float len = f.size;
        float spread = (float) Math.tan(Math.toRadians(35));
        // éclat de la paume
        if (t < 0.4f) billboard(c, RenderType.eyes(GLOW), o, 1.2f * (1f - t / 0.4f) + 0.3f, 0, 0xFFFFFFFF, 1f - t / 0.4f);
        // un seul front d'onde translucide qui s'élargit (et un écho plus pâle), au lieu de cinq anneaux épais
        for (int i = 0; i < 2; i++) {
            float k = t * 1.5f - i * 0.18f;
            if (k <= 0 || k >= 1) continue;
            float d = len * ease(k);
            float r = 0.35f + d * spread;
            Vec3 at = o.add(dir.scale(d));
            float a = (1f - k) * (i == 0 ? 0.9f : 0.4f);
            Mesh3D.Ctx m = mesh(c);
            Mesh3D.torus(m, Mesh3D.glow(m), at, dir, r, 0.02f + r * 0.012f, f.color & 0xFFFFFF, a * 0.8f, 32, 4, false);
            Mesh3D.tube(m, Mesh3D.glow(m), java.util.List.of(at.subtract(dir.scale(0.9)), at),
                    r * 0.7f, r, f.color & 0xFFFFFF, a * 0.45f, 28, false);
        }
        // quelques stries d'aura dans l'axe
        float streak = len * ease(Math.min(1f, t * 1.6f));
        if (streak > 0.5f && t < 0.9f) {
            Mesh3D.Ctx m = mesh(c);
            for (int i = 0; i < 4; i++) {
                double ang = i * Math.PI / 2 + 0.6;
                Vec3 side = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang))).scale(0.12 + 0.1 * (i % 2));
                Vec3 from = o.add(dir.scale(0.3)).add(side);
                Vec3 to = o.add(dir.scale(streak)).add(side.scale(1 + streak * 0.35));
                Mesh3D.tube(m, Mesh3D.glow(m), java.util.List.of(from, to), 0.015f, 0.03f, f.color & 0xFFFFFF, (1f - t) * 0.6f, 6, false);
            }
        }
        // cœur : chapelet de lueurs le long de l'axe
        float reach = len * ease(Math.min(1f, t * 1.8f));
        for (float d = 0.3f; d < reach; d += 0.6f) {
            float a = (1f - t) * (1f - d / (len + 1f));
            billboard(c, RenderType.eyes(GLOW), o.add(dir.scale(d)), 0.35f + d * spread * 0.5f, 0, f.color, a * 0.7f);
        }
    }

    /** Portail d'émission : anneau encré face à {@code dir}, rayon r. */
    private static void portal(Ctx c, Vec3 at, Vec3 dir, float r, int color, float alpha, float spin) {
        if (r < 0.02f || alpha < 0.02f) return;
        Mesh3D.Ctx m = mesh(c);
        int rgb = color & 0xFFFFFF;
        // bord en anneau épais, voile lumineux à l'intérieur, et spirale qui tourne
        Mesh3D.torus(m, Mesh3D.solid(m), at, dir, r, r * 0.12f, rgb, alpha * 0.9f, 28, 8, true);
        Mesh3D.sphere(m, Mesh3D.glow(m), at, r * 0.9f, rgb, alpha * 0.5f, 8, 14,
                d -> 0.18f + 0.82f * (float) Math.sqrt(Math.max(0, 1 - d.dot(dir) * d.dot(dir))), false, false);
        Vec3[] n = normals(dir);
        List<Vec3> spiral = new java.util.ArrayList<>();
        for (int i = 0; i <= 24; i++) {
            float k = i / 24f, a = spin * 3f + k * Mth.TWO_PI * 1.5f;
            spiral.add(at.add(n[0].scale(Mth.cos(a) * r * 0.85 * (1 - k * 0.8))).add(n[1].scale(Mth.sin(a) * r * 0.85 * (1 - k * 0.8))));
        }
        Mesh3D.tube(m, Mesh3D.glow(m), spiral, r * 0.05f, r * 0.02f, rgb | 0x808080, alpha * 0.8f, 4, false);
    }

    /**
     * Poing de Leorio : il frappe dans un portail qui s'ouvre devant sa main ; un second portail s'ouvre à côté de la
     * cible et un poing d'aura 3D en jaillit (traits de vitesse), puis les deux portails se referment.
     */
    private static void warpFist(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        Entity tgt = entity(f.target);
        if (f.dir == null) {
            Vec3 from = src != null ? hand(src, c.pt) : f.at;
            Vec3 aim = tgt != null ? center(tgt, c.pt) : f.at;
            Vec3 d = aim.subtract(from);
            f.dir = d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
        }
        Vec3 dir = f.dir;
        float open = Math.min(1f, age / 3f);
        float close = age > f.duration - 4 ? (f.duration - age) / 4f : 1f;
        float r = 0.55f * ease(open) * close;
        // portail de départ : petit et décalé à la première personne pour ne pas boucher la vue
        if (src != null) {
            boolean self = firstPerson(src);
            portal(c, hand(src, c.pt).add(dir.scale(self ? 1.2 : 0.3)), dir, self ? r * 0.35f : r, f.color,
                    self ? close * 0.6f : close, age * 0.2f);
        }
        Vec3 hit = tgt != null ? center(tgt, c.pt) : f.at;
        Vec3 exit = hit.subtract(dir.scale(1.3));
        portal(c, exit, dir, r * 1.4f, f.color, close, -age * 0.2f);
        if (age >= 2) {
            float k = Math.min(1f, (age - 2) / 3f);
            Vec3 fist = exit.lerp(hit, ease(k));
            // traits de vitesse du portail vers la cible
            Vec3[] n = normals(dir);
            Mesh3D.Ctx m = mesh(c);
            for (int i = 0; i < 6; i++) {
                float a = i / 6f * Mth.TWO_PI;
                Vec3 off = n[0].scale(Mth.cos(a) * 0.5).add(n[1].scale(Mth.sin(a) * 0.5));
                Mesh3D.tube(m, Mesh3D.solid(m), List.of(exit.add(off), fist.add(off.scale(0.4))), 0.02f, 0.005f,
                        0x111111, close, 4, false);
                Mesh3D.tube(m, Mesh3D.glow(m), List.of(exit.add(off.scale(0.8)), fist.add(off.scale(0.3))), 0.05f, 0.01f,
                        f.color & 0xFFFFFF, close * 0.7f, 4, false);
            }
            Sprites3D.auraFist(m, fist, dir, f.size * (0.55f + 0.45f * k), f.color, close);
        }
        if (!f.impactDone && age >= 5 && tgt != null) {
            f.impactDone = true;
            PENDING.add(localFx(NenFx.Kind.IMPACT, hit, f.size * 1.2f, f.color, 8));
        }
    }

    /**
     * Transformation d'Illumi : une demi-couronne d'aiguilles plantées dans le crâne (on voit les têtes rondes qui
     * dépassent) et un halo sombre qui palpite autour de la tête, pendant toute la durée du renforcement.
     */
    private static void needleCrown(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null || firstPerson(src)) return;
        float fade = age > f.duration - 10 ? (f.duration - age) / 10f : Math.min(1f, age / 6f);
        Vec3 head = src.getEyePosition(c.pt).add(0, 0.05, 0); // centre du crâne
        float yaw = (src instanceof LivingEntity l ? Mth.lerp(c.pt, l.yHeadRotO, l.yHeadRot) : src.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)); // derrière la tête
        Vec3 side = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        float pulse = 0.5f + 0.5f * Mth.sin(age * 0.3f);
        billboard(c, RenderType.entityTranslucent(GLOW), head, 0.75f + 0.1f * pulse, 0, f.color, 0.45f * fade);
        for (int i = 0; i < 7; i++) {
            float t = (i - 3) / 3f;                      // -1 .. 1 de gauche à droite
            // en éventail au-dessus et sur les côtés du crâne : visibles de face comme de dos
            Vec3 out = back.scale(0.15).add(side.scale(t * 0.9)).add(0, 1.0 - Math.abs(t) * 0.45, 0).normalize();
            Vec3 root = head.add(out.scale(0.18)); // plantée dans le crâne
            Vec3 tip = root.add(out.scale(0.6 + 0.1 * hash(i, 3)));
            Vec3[] n = normals(out);
            for (Vec3 sd : n) {
                Vec3 s2 = sd.scale(0.06);
                // la tête ronde de l'aiguille dépasse : texture retournée (tête vers l'extérieur)
                quad(c, RenderType.entityTranslucent(NEEDLE), tip.subtract(s2), root.subtract(s2), root.add(s2), tip.add(s2),
                        0xFFFFFFFF, fade);
            }
        }
    }

    /**
     * Terpsichora : cinq fils d'aura descendent de haut (tête, mains, pieds) et tirent le corps comme une marionnette.
     * Les fils se balancent doucement ; au-dessus, ils se rejoignent sur une croix de manipulation encrée.
     */
    private static void puppetStrings(Ctx c, Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null || firstPerson(src)) return;
        float fade = age > f.duration - 10 ? (f.duration - age) / 10f : Math.min(1f, age / 6f);
        Vec3 base = src.getPosition(c.pt);
        float h = src.getBbHeight(), w = Math.max(0.6f, src.getBbWidth());
        float yaw = (src instanceof LivingEntity l ? Mth.lerp(c.pt, l.yBodyRotO, l.yBodyRot) : src.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 sway = new Vec3(Mth.sin(age * 0.08f) * 0.25, 0, Mth.cos(age * 0.06f) * 0.25);
        Vec3 bar = base.add(0, h + 1.5, 0).add(sway);
        Vec3[] joints = {
                base.add(0, h, 0),
                base.add(side.scale(w * 0.75)).add(0, h * 0.45, 0), base.add(side.scale(-w * 0.75)).add(0, h * 0.45, 0),
                base.add(side.scale(w * 0.25)).add(0, 0.1, 0), base.add(side.scale(-w * 0.25)).add(0, 0.1, 0)};
        Vec3[] anchors = {bar, bar.add(side.scale(0.7)), bar.add(side.scale(-0.7)), bar.add(side.scale(0.35)), bar.add(side.scale(-0.35))};
        for (int i = 0; i < joints.length; i++) {
            ribbon(c, RenderType.eyes(WHITE), anchors[i], joints[i], 0.06f, f.color, fade * 0.8f);
            ribbon(c, RenderType.entityTranslucent(WHITE), anchors[i], joints[i], 0.018f, INK, fade);
        }
        // plus de croix : les fils partent des doigts de la marionnette Terpsichora (modèle GeckoLib) au-dessus de Pitou
    }

    /**
     * Bungee Gum : une bande rose collante, épaisse et cernée de noir, entre la main d'Hisoka et la cible. Détendue elle
     * pend en arc ; tendue (cible loin) elle devient droite et plus fine. Une tache de gomme reste collée sur la cible.
     */
    private static void gumLink(Ctx c, Fx f, float age) {
        Entity src = entity(f.source), tgt = entity(f.target);
        if (src == null || tgt == null) return;
        // Comme dans l'anime, la gomme est invisible sans Gyo (palier 5) ; Hisoka voit toujours la sienne
        Minecraft mcG = Minecraft.getInstance();
        if (src != mcG.player && SensesClient.localGyoLevel() < com.evandouard.hxh.nen.NenSenses.GYO_SEE_TRAPS) return;
        Vec3 a = hand(src, c.pt);
        Vec3 b = center(tgt, c.pt);
        double dist = a.distanceTo(b);
        float tension = (float) Mth.clamp((dist - 2) / (com.evandouard.hxh.hatsu.LingeringNen.GUM_SLACK + 1), 0, 1);
        float sag = (float) (dist * 0.18 * (1 - tension));
        float width = 0.11f - 0.05f * tension;
        // seulement le fil de gomme, en 3D : il pend quand il est lâche, s'affine quand il est tendu
        int segs = 18;
        java.util.List<Vec3> path = new java.util.ArrayList<>();
        for (int i = 0; i <= segs; i++) {
            float t = (float) i / segs;
            path.add(a.lerp(b, t).add(0, -sag * 4 * t * (1 - t) + Mth.sin(age * 0.4f + t * 6) * 0.03 * (1 - tension), 0));
        }
        Mesh3D.Ctx m = mesh(c);
        Mesh3D.tube(m, Mesh3D.solid(m), path, width * 0.9f, width * 0.9f, f.color & 0xFFFFFF, 1f, 10, true);
    }

    /** Pavé coloré, aligné sur {@code yaw}, avec arêtes encrées. */
    private static void box(Ctx c, Vec3 center, float sx, float sy, float sz, float yaw, int color, float alpha) {
        Vec3 ax = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)).scale(sx / 2), ay = new Vec3(0, sy / 2, 0);
        Vec3 az = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)).scale(sz / 2);
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            v[i] = center.add(ax.scale((i & 1) == 0 ? -1 : 1)).add(ay.scale((i & 2) == 0 ? -1 : 1)).add(az.scale((i & 4) == 0 ? -1 : 1));
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        float[] shade = {0.9f, 0.9f, 0.7f, 1f, 0.8f, 0.8f};
        for (int k = 0; k < 6; k++) {
            int col = shadeColor(color, shade[k]);
            int[] q = faces[k];
            quad(c, RenderType.entityTranslucent(WHITE), v[q[0]], v[q[1]], v[q[2]], v[q[3]], col, alpha);
        }
        int[][] edges = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) ribbon(c, RenderType.entityTranslucent(WHITE), v[e[0]], v[e[1]], 0.018f, INK, alpha);
    }

    private static int shadeColor(int argb, float k) {
        int r = (int) (((argb >> 16) & 255) * k), g = (int) (((argb >> 8) & 255) * k), b = (int) ((argb & 255) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * Docteur Blythe : grande poupée-infirmière en 3D qui flotte au-dessus du patient — tête ronde de porcelaine,
     * coiffe à croix rouge, yeux-boutons noirs, bouche cousue, robe bouffante, bras qui finissent en aiguilles et
     * recousent en piquant — reliée au dos de Pitou par un cordon ombilical d'aura. Points de suture lumineux.
     */
    private static void doll(Ctx c, Fx f, float age) {
        Entity caster = entity(f.source), patient = entity(f.target);
        if (patient == null) return;
        float fade = age > f.duration - 8 ? (f.duration - age) / 8f : Math.min(1f, age / 6f);
        float pop = ease(Math.min(1f, age / 6f));
        float s = 1.1f * pop;
        if (s < 0.05f || fade <= 0.02f) return;
        Mesh3D.Ctx m = mesh(c);
        Vec3 p = patient.getPosition(c.pt);
        float yaw = (patient instanceof LivingEntity l ? Mth.lerp(c.pt, l.yBodyRotO, l.yBodyRot) : patient.getYRot()) * Mth.DEG_TO_RAD;
        float bob = Mth.sin(age * 0.15f) * 0.06f;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 side = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 up = new Vec3(0, 1, 0);
        // la poupée se penche sur le patient, un peu en arrière de lui
        Vec3 body = p.add(0, patient.getBbHeight() + 0.55 + bob, 0).subtract(fwd.scale(0.25));
        // la poupée elle-même est un modèle GeckoLib (NenSummonEntity « doctor_blythe ») posé au-dessus du patient ;
        // l'effet ne dessine plus que les fils d'aura des instruments, les points de suture et le cordon
        Vec3 target = p.add(0, patient.getBbHeight() * 0.6, 0);
        for (int k = -1; k <= 1; k += 2) {
            float stitch = Mth.sin(age * 0.6f + k) * 0.5f + 0.5f;
            Vec3 hand = body.add(side.scale(k * 0.55)).add(fwd.scale(0.5)).add(0, 0.3 - 0.2 * stitch, 0);
            Mesh3D.tube(m, Mesh3D.glow(m), List.of(hand, target.add(side.scale(k * 0.1))), 0.012f, 0.012f, f.color & 0xFFFFFF, fade * 0.8f, 4, false);
        }
        // points de suture lumineux sur le patient
        for (int j = 0; j < 4; j++) {
            float ph = (age * 0.1f + j * 0.25f) % 1f;
            Mesh3D.sphere(m, Mesh3D.glow(m), target.add(side.scale((j - 1.5) * 0.12)), 0.06f, NenFx.HEAL & 0xFFFFFF, fade * (1 - ph), 5, 6, null, false, true);
        }
        // cordon ombilical d'aura, du dos de Pitou au dos de la poupée
        if (caster != null && caster != patient) {
            // le cordon part du dos de Pitou ; en vue subjective il naîtrait dans l'œil de la caméra et boucherait l'écran
            float yawC = (caster instanceof LivingEntity lc ? Mth.lerp(c.pt, lc.yBodyRotO, lc.yBodyRot) : caster.getYRot()) * Mth.DEG_TO_RAD;
            Vec3 from = center(caster, c.pt).add(0, 0.2, 0).add(Mth.sin(yawC) * 0.3, 0, -Mth.cos(yawC) * 0.3);
            Vec3 to = body.add(0, 0.1 * s, 0).subtract(fwd.scale(0.25 * s));
            float start = firstPerson(caster) ? 0.35f : 0f;
            List<Vec3> cord = new java.util.ArrayList<>();
            for (int i = 0; i <= 14; i++) {
                float t = start + (1f - start) * i / 14f;
                cord.add(from.lerp(to, t).add(0, Math.sin(t * Math.PI) * 0.6 + Mth.sin(age * 0.3f + t * 8) * 0.05, 0));
            }
            Mesh3D.tube(m, Mesh3D.solid(m), cord, 0.05f, 0.04f, 0xE8A0C8, fade * 0.9f, 6, true);
            Mesh3D.tube(m, Mesh3D.glow(m), cord, t -> 0.08f - 0.02f * t, f.color & 0xFFFFFF, fade * 0.4f, 6, false, true);
        }
    }

    /** Texture Surprise : une gerbe de cartes à jouer qui tournoient et s'envolent autour d'Hisoka. */
    private static void cardBurst(Ctx c, Fx f, float t) {
        for (int i = 0; i < 14; i++) {
            float ang = i * 2.39996f;
            float speed = 1.2f + 1.3f * hash(f.seed, i);
            float rise = 0.8f * hash(f.seed, i + 20) + 0.6f * t;
            Vec3 at = f.at.add(Mth.cos(ang) * speed * ease(t), (hash(f.seed, i + 40) - 0.4f) + rise * ease(t), Mth.sin(ang) * speed * ease(t));
            float spin = t * 12f + i;
            Vec3 u = new Vec3(Mth.cos(spin), Mth.sin(spin * 0.7f) * 0.4, Mth.sin(spin)).normalize().scale(0.16);
            Vec3 v = new Vec3(0, 0.22, 0);
            quad(c, RenderType.entityTranslucent(CARD), at.subtract(u).subtract(v), at.add(u).subtract(v),
                    at.add(u).add(v), at.subtract(u).add(v), 0xFFFFFFFF, 1f - t * t);
        }
        if (t < 0.3f) billboard(c, RenderType.eyes(GLOW), f.at, 1.4f, 0, f.color, 1f - t / 0.3f);
    }
}
