package com.evandouard.hxh.client;

import com.evandouard.hxh.fx.NenFx;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;

/**
 * Jajanken : Pierre (nouvelle version) — tout le visuel, écrit pour cette technique seule.
 * <ul>
 *   <li><b>Charge</b> : l'aura quitte le corps (voir {@link AuraClient}), des filets d'aura glissent du corps vers le
 *   poing, puis un petit cercle apparaît dans le poing, grossit avec la charge. En ultime il devient une sphère
 *   blanche éblouissante.</li>
 *   <li><b>Frappe</b> : éclat, onde au sol, traits courts ; en ultime, les deux lignes du creusement (sol qui plonge,
 *   arc au-dessus) filent devant.</li>
 *   <li><b>Plan de l'impact</b> : image d'impact, effets au ralenti, zoom et léger roulis ; en ultime, pour celui qui
 *   frappe, la caméra recule un instant pour montrer le coup.</li>
 * </ul>
 */
final class JajankenFx {
    private JajankenFx() {}

    // ---------- Aides ----------

    private static Entity entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return id < 0 || mc.level == null ? null : mc.level.getEntity(id);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    /** Pseudo-hasard stable entre 0 et 1. */
    private static float h(int n) {
        float s = Mth.sin(n * 12.9898f) * 43758.5453f;
        return s - (float) Math.floor(s);
    }

    /** Direction horizontale du regard de l'entité. */
    private static Vec3 flatLook(Entity e, float pt) {
        Vec3 l = e.getViewVector(pt);
        Vec3 d = new Vec3(l.x, 0, l.z);
        return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
    }

    /** Le poing, vu de l'extérieur : devant le buste, côté droit, à hauteur de poitrine. */
    private static Vec3 fistPoint(Entity src, float pt) {
        Vec3 f = flatLook(src, pt);
        Vec3 r = NenFxClient.horizontalRight(src, pt);
        float height = src.getBbHeight();
        return src.getPosition(pt).add(0, height * 0.6f, 0).add(r.scale(0.3 * Math.max(0.8, height / 1.8))).add(f.scale(0.42 * Math.max(0.8, height / 1.8)));
    }

    // ---------- Charge ----------

    /** Dessine la charge : filets d'aura vers le poing, puis le cercle (ou la sphère) d'aura dans le poing. */
    static void charge(NenFxClient.Ctx c, NenFxClient.Fx f, float age) {
        Entity src = entity(f.source);
        if (src == null) return;
        boolean epic = f.size > 1.5f;
        boolean self = NenFxClient.firstPerson(src);
        float total = Math.max(1f, f.duration - 40f);
        float cg = Mth.clamp(age / total, 0f, 1f);
        float gate = smooth((age - 12f) / 12f); // le cercle apparaît quand l'aura est déjà partie du corps
        float height = src.getBbHeight();
        Vec3 at;
        float r;
        if (self) {
            at = NenFxClient.handOnScreen(c, 0.46, -0.34);
            float hs = NenFxClient.handScale(c);
            r = (epic ? 0.025f + 0.11f * (float) Math.pow(cg, 1.4) : 0.022f + 0.035f * cg) * hs * gate;
        } else {
            at = fistPoint(src, c.pt);
            float body = Math.max(0.8f, height / 1.8f);
            r = (epic ? 0.07f + 0.5f * (float) Math.pow(cg, 1.5) : 0.06f + 0.1f * cg) * body * gate;
        }
        float white = epic ? smooth(cg * 1.35f) : 0f;
        int coreRgb = epic ? 0xFFFFFF : mix(0xFFE9A8, 0xFFFFFF, 0.3f * cg);
        int haloRgb = epic ? mix(0xFFB020, 0xFFFFFF, white) : mix(0xFF8A10, 0xFFC040, cg);
        float pulse = 1f + (epic ? 0.07f : 0.04f) * Mth.sin(age * (epic ? 2.4f : 1.5f));
        if (self && epic) ImpactFrameClient.glare(0.5f * smooth((cg - 0.55f) / 0.45f)); // la sphère éblouit celui qui la porte

        Mesh3D.Ctx mm = NenFxClient.mesh(c);
        // 1) tout ce qui brille (additif) d'abord : on ne reprend pas un tampon après en avoir demandé un autre
        VertexConsumer glow = Mesh3D.glow(mm);
        if (!self && age < 38f) absorb(mm, glow, src, at, age, haloRgb);
        if (gate > 0.01f && r > 0.002f) {
            Mesh3D.sphere(mm, glow, at, r * 0.55f * pulse, coreRgb, 0.85f, 8, 14, null, false, false);
            if (self || epic) Mesh3D.sphere(mm, glow, at, r * pulse, haloRgb, epic ? 0.3f + 0.3f * white : 0.4f, 12, 20, null, false, true);
            // le cercle : un anneau fin qui fait face à la caméra
            Vec3 axis = c.cam.subtract(at);
            ring(mm, glow, at, axis, r * 1.65f * pulse, r * 0.055f, mix(haloRgb, 0xFFFFFF, 0.35f), 0.7f * gate);
            if (epic && cg > 0.6f) ring(mm, glow, at, axis, r * (2.1f + 0.25f * Mth.sin(age * 0.9f)), r * 0.035f, 0xFFFFFF, 0.5f * smooth((cg - 0.6f) / 0.4f));
            sparks(mm, glow, at, r, age, epic ? 12 : 6, haloRgb, gate);
        }
        // 2) puis l'enveloppe translucide de la version classique en vue extérieure (tampon neuf)
        if (!self && !epic && gate > 0.01f && r > 0.002f) {
            Mesh3D.sphere(mm, Mesh3D.solid(mm), at, r * pulse, haloRgb, 0.38f, 12, 20, null, false, true);
        }
    }

    private static void ring(Mesh3D.Ctx mm, VertexConsumer vc, Vec3 center, Vec3 axis, float radius, float thick, int rgb, float alpha) {
        if (alpha <= 0.01f || axis.lengthSqr() < 1e-8) return;
        Vec3[] b = Mesh3D.basis(axis);
        List<Vec3> path = new ArrayList<>();
        for (int i = 0; i <= 28; i++) {
            float a = i * Mth.TWO_PI / 28f;
            path.add(center.add(b[0].scale(Mth.cos(a) * radius)).add(b[1].scale(Mth.sin(a) * radius)));
        }
        Mesh3D.tube(mm, vc, path, thick, thick, rgb, alpha, 5, false);
    }

    /** Petites étincelles qui filent vers le centre. */
    private static void sparks(Mesh3D.Ctx mm, VertexConsumer vc, Vec3 at, float r, float age, int n, int rgb, float gate) {
        for (int k = 0; k < n; k++) {
            float cyc = age * 0.045f + h(k * 7 + 1);
            float ph = cyc - (float) Math.floor(cyc);
            int gen = (int) Math.floor(cyc);
            float th = Mth.TWO_PI * h(k * 13 + gen * 5 + 2), z = 2f * h(k * 17 + gen * 3 + 3) - 1f;
            float rr = (float) Math.sqrt(1f - z * z);
            Vec3 dir = new Vec3(rr * Mth.cos(th), z, rr * Mth.sin(th));
            Vec3 from = at.add(dir.scale(r * (4.2f - 3.4f * ph)));
            Vec3 to = at.add(dir.scale(r * (4.2f - 3.4f * ph - 0.9f)));
            Mesh3D.tube(mm, vc, List.of(from, to), r * 0.025f, r * 0.005f, mix(rgb, 0xFFFFFF, 0.4f), 0.8f * Mth.sin(Mth.PI * ph) * gate, 4, false);
        }
    }

    /** L'aura du corps glisse vers le poing : de fins rubans qui partent des flancs, à toutes les hauteurs. */
    private static void absorb(Mesh3D.Ctx mm, VertexConsumer vc, Entity src, Vec3 fist, float age, int rgb) {
        float height = src.getBbHeight(), width = Math.max(0.5f, src.getBbWidth());
        Vec3 base = src.position();
        float strength = Mth.clamp(1f - (age - 10f) / 28f, 0f, 1f);
        int n = Math.round(10 * strength) + 2;
        for (int k = 0; k < n; k++) {
            float cyc = age * 0.1f + h(k * 11 + 4);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            float ang = Mth.TWO_PI * h(k * 5 + gen * 3 + 6);
            Vec3 start = base.add(Mth.cos(ang) * width * 0.8f, height * (0.05f + 0.9f * h(k * 3 + gen + 8)), Mth.sin(ang) * width * 0.8f);
            List<Vec3> path = new ArrayList<>();
            for (int sgm = 0; sgm <= 5; sgm++) {
                float t = Mth.clamp(ph - (5 - sgm) * 0.06f, 0f, 1f);
                float e = smooth(t);
                Vec3 side = fist.subtract(start).cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
                path.add(start.lerp(fist, e).add(side.scale((1f - e) * e * width * 0.9f * (k % 2 == 0 ? 1 : -1))));
            }
            Mesh3D.tube(mm, vc, path, 0.012f, 0.035f, mix(0xFF9A20, rgb, ph), 0.7f * Mth.sin(Mth.PI * ph) * strength, 4, false);
        }
    }

    // ---------- Frappe ----------

    /** Dessine la frappe au point touché : éclat, onde au sol, traits, et en ultime les lignes du creusement. */
    static void strike(NenFxClient.Ctx c, NenFxClient.Fx f, float age) {
        boolean epic = f.size >= 2f;
        float ch = Mth.clamp(epic ? f.size - 2f : f.size, 0f, 1f);
        float big = epic ? 1.8f : 1f;
        Entity src = entity(f.source);
        Vec3 at = f.at;
        Mesh3D.Ctx mm = NenFxClient.mesh(c);
        VertexConsumer glow = Mesh3D.glow(mm);

        // éclat : une sphère blanche qui s'ouvre vite puis s'éteint
        float open = 1f - (float) Math.pow(1f - Mth.clamp(age / 3.5f, 0f, 1f), 3);
        float fade = 1f - Mth.clamp((age - 1f) / (epic ? 9f : 5f), 0f, 1f);
        float fr = (0.3f + (0.7f + 1.1f * ch) * open) * big;
        if (fade > 0.01f) {
            Mesh3D.sphere(mm, glow, at, fr * 0.6f, 0xFFFFFF, 0.9f * fade, 10, 16, null, false, false);
            Mesh3D.sphere(mm, glow, at, fr, epic ? 0xFFE9A8 : 0xFFA020, 0.4f * fade, 12, 20, null, false, true);
        }
        // traits courts autour du point touché
        float sr = Mth.clamp(age / 3f, 0f, 1f), sf = 1f - Mth.clamp((age - 4f) / 7f, 0f, 1f);
        if (sf > 0.01f) {
            int n = epic ? 16 : 10;
            for (int k = 0; k < n; k++) {
                float th = Mth.TWO_PI * h(k * 3 + 1), z = 2f * h(k * 3 + 2) - 1f, rr = (float) Math.sqrt(1f - z * z);
                Vec3 dir = new Vec3(rr * Mth.cos(th), z, rr * Mth.sin(th));
                float len = (0.9f + 1.0f * ch + h(k + 40)) * big * sr;
                Mesh3D.tube(mm, glow, List.of(at.add(dir.scale(0.25f * big)), at.add(dir.scale(0.25f * big + len))),
                        0.05f * big, 0.004f, epic ? 0xFFFFFF : 0xFFC040, 0.85f * sf, 4, false);
            }
        }
        // onde au sol
        float t = Mth.clamp(age / (f.duration * 0.8f), 0f, 1f);
        if (t < 1f) {
            float groundY = src != null ? (float) src.getY() + 0.06f : (float) at.y - 0.8f;
            float rad = 0.4f + (2.2f + 3.2f * ch) * big * (1f - (float) Math.pow(1f - t, 3));
            List<Vec3> path = new ArrayList<>();
            for (int i = 0; i <= 32; i++) {
                float a = i * Mth.TWO_PI / 32f;
                path.add(new Vec3(at.x + Mth.cos(a) * rad, groundY, at.z + Mth.sin(a) * rad));
            }
            Mesh3D.tube(mm, glow, path, 0.07f * big * (1f - t), 0.07f * big * (1f - t), epic ? 0xFFFFFF : 0xFFC040, 0.8f * (1f - t), 5, false);
        }
        // creusement (ultime) : les deux lignes du profil du coin, qui filent devant
        if (epic && src != null) wedgeLines(mm, glow, src, ch, age, f.duration);
    }

    /** Les deux lignes du croquis : le sol qui plonge, et l'arc au-dessus. */
    private static void wedgeLines(Mesh3D.Ctx mm, VertexConsumer glow, Entity src, float ch, float age, int duration) {
        Vec3 d = flatLook(src, 1f);
        Vec3 origin = new Vec3(src.getX() + d.x * 2.0, src.getY(), src.getZ() + d.z * 2.0);
        float length = 14f + 10f * ch;
        float visible = Math.min(length, age * 3f);
        float fade = 1f - Mth.clamp((age - 8f) / Math.max(1f, duration - 8f), 0f, 1f);
        if (visible < 0.5f || fade <= 0.01f) return;
        List<Vec3> low = new ArrayList<>(), high = new ArrayList<>();
        int steps = Math.max(2, (int) (visible / 0.75f));
        for (int i = 0; i <= steps; i++) {
            float s = visible * i / steps;
            Vec3 p = origin.add(d.scale(s));
            low.add(new Vec3(p.x, src.getY() - (1.0f + 0.4f * s), p.z));
            high.add(new Vec3(p.x, src.getY() + (1.5f + 0.3f * s), p.z));
        }
        Mesh3D.tube(mm, glow, low, t -> 0.09f * (0.4f + 0.6f * t), 0xFFFFFF, 0.9f * fade, 5, false);
        Mesh3D.tube(mm, glow, high, t -> 0.07f * (0.4f + 0.6f * t), 0xFFE9A8, 0.75f * fade, 5, false);
    }

    private static int mix(int a, int b, float k) {
        return AuraOrb3D.mix(a, b, Mth.clamp(k, 0f, 1f));
    }

    // ---------- Plan de l'impact : image d'impact, ralenti, zoom, caméra ----------

    private static long camStart = -1;
    private static int camDur;
    private static boolean camEpic;
    private static CameraType savedCamera;
    private static boolean slowOwned;

    static void register() {
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, JajankenFx::onFov);
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeCameraAngles.class, JajankenFx::onAngles);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    /** La frappe arrive du serveur : image d'impact, ralenti et plan serré pour ceux qui sont près. */
    static void onStrike(NenFx.Payload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 at = new Vec3(p.x(), p.y(), p.z());
        if (mc.player.position().distanceTo(at) > 24) return;
        boolean epic = p.size() >= 2f;
        ImpactFrameClient.trigger(at, epic ? 7 : 3);
        camStart = mc.level.getGameTime();
        camEpic = epic;
        camDur = epic ? 22 : 8;
        // celui qui frappe voit la scène de dehors un instant (ultime seulement)
        if (epic && p.source() == mc.player.getId() && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            savedCamera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        // les effets passent au ralenti (le monde, lui, continue : ce n'est qu'un battement de l'image)
        NenFxClient.timeScale = epic ? 0.22f : 0.5f;
        slowOwned = true;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || camStart < 0) return;
        long age = mc.level.getGameTime() - camStart;
        long slowTicks = camEpic ? 10 : 4;
        if (slowOwned && age >= slowTicks) {
            NenFxClient.timeScale = 1f;
            slowOwned = false;
        }
        if (age > camDur) {
            if (savedCamera != null) {
                mc.options.setCameraType(savedCamera);
                savedCamera = null;
            }
            camStart = -1;
        }
    }

    /** Zoom : le champ de vision se resserre d'un coup sur l'impact, puis revient. */
    private static void onFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || camStart < 0) return;
        float age = mc.level.getGameTime() - camStart + (float) event.getPartialTick();
        float in = camEpic ? 3f : 2f, hold = camEpic ? 9f : 2f, out = camEpic ? 13f : 6f;
        float k = age < in ? smooth(age / in) : age < in + hold ? 1f : 1f - smooth((age - in - hold) / out);
        float zoom = camEpic ? 0.55f : 0.88f;
        event.setFOV(event.getFOV() * Mth.lerp(k, 1f, zoom));
    }

    /** Léger roulis qui s'éteint : le coup secoue l'image. */
    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || camStart < 0) return;
        float age = mc.level.getGameTime() - camStart + (float) event.getPartialTick();
        float decay = Math.max(0f, 1f - age / (camEpic ? 18f : 7f));
        event.setRoll(event.getRoll() + Mth.sin(age * 2.6f) * (camEpic ? 3.5f : 1.2f) * decay);
    }
}
