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
        boolean blade = f.size < 0f; // Ciseaux : une lame au bout des doigts, pas de boule
        boolean epic = f.size > 1.5f || f.size < -1.5f;
        boolean self = NenFxClient.firstPerson(src);
        float total = Math.max(1f, f.duration - 40f);
        float cg = Mth.clamp(age / total, 0f, 1f);
        boolean kick = f.size >= 2.5f; // Kick & Jajanken : l'aura est là tout de suite
        float gate = kick ? smooth(age / 4f) : smooth((age - 12f) / 12f); // le cercle apparaît quand l'aura est déjà partie du corps
        float height = src.getBbHeight();
        Vec3 at;
        float r;
        if (self) {
            // ancré dans le coin du poing, petit : la cible (le centre de l'écran) reste lisible juste avant la frappe
            at = NenFxClient.handOnScreen(c, 0.42, -0.31);
            float hs = NenFxClient.handScale(c);
            r = (epic ? 0.02f + 0.07f * (float) Math.pow(cg, 1.4) : 0.02f + 0.028f * cg) * hs * gate;
        } else {
            at = fistPoint(src, c.pt);
            float body = Math.max(0.8f, height / 1.8f);
            r = (epic ? 0.07f + 0.5f * (float) Math.pow(cg, 1.5) : 0.06f + 0.1f * cg) * body * gate;
        }
        // le coup part : tout se resserre d'un coup sur le poing (avant l'éclat de la frappe)
        r *= 1f - 0.5f * smooth((age - (total - 3f)) / 3f);
        Mesh3D.Ctx mm = NenFxClient.mesh(c);
        if (blade) {
            bladeAura(c, mm, src, at, r, age, cg, gate, self, epic, f.source);
            return;
        }
        if (epic) {
            // ultime : masse irrégulière + rafales d'aura très brèves (rien de lisse, rien de permanent)
            VertexConsumer glow = Mesh3D.glow(mm);
            if (!self && age < 38f) absorb(mm, glow, src, at, age, 0xFFC040);
            if (gate > 0.01f && r > 0.002f) {
                float peak = epicAura(mm, glow, at, r, age, cg, total, gate);
                if (self) ImpactFrameClient.glare(0.7f * peak);
            }
            return;
        }
        int coreRgb = mix(0xFFF6C8, 0xFFFFFF, 0.4f + 0.4f * cg);   // cœur : presque blanc, jaune très pâle
        int midRgb = mix(0xFFD24A, 0xFFE680, cg);                  // couche dorée
        int haloRgb = mix(0xFF8A10, 0xFFA830, cg);                 // bords ambrés / orangés
        float pulse = 1f + 0.04f * Mth.sin(age * 1.5f);
        // 1) tout ce qui brille (additif) d'abord : on ne reprend pas un tampon après en avoir demandé un autre
        VertexConsumer glow = Mesh3D.glow(mm);
        if (!self && age < 38f) absorb(mm, glow, src, at, age, haloRgb);
        if (gate > 0.01f && r > 0.002f) {
            Mesh3D.sphere(mm, glow, at, r * 0.5f * pulse, coreRgb, 0.95f, 8, 14, null, false, false);
            Mesh3D.sphere(mm, glow, at, r * 0.78f * pulse, midRgb, 0.5f, 10, 16, null, false, false);
            Mesh3D.sphere(mm, glow, at, r * pulse, haloRgb, 0.4f, 12, 20, null, false, true);
            Vec3 axis = c.cam.subtract(at);
            // l'aura s'enroule autour du poing puis se contracte (plus d'anneaux concentriques façon viseur)
            Vec3 wrapAxis = self ? axis.cross(new Vec3(0, 1, 0)) : flatLook(src, c.pt);
            wrap(mm, glow, at, wrapAxis, r, age, midRgb, gate);
            crackle(mm, glow, at, r, age, 7, haloRgb, gate);
            sparks(mm, glow, at, r, age, 8, 0xFFFFFF, gate); // étincelles presque blanches vers le centre
        }
        // 2) puis l'enveloppe translucide de la version classique en vue extérieure (tampon neuf)
        if (!self && !epic && gate > 0.01f && r > 0.002f) {
            Mesh3D.sphere(mm, Mesh3D.solid(mm), at, r * pulse, haloRgb, 0.3f, 12, 20, null, false, true);
        }
    }


    /** Rotation de Rodrigues du vecteur v autour de l'axe unitaire k. */
    private static Vec3 rotate(Vec3 v, Vec3 k, float a) {
        double cos = Math.cos(a), sin = Math.sin(a);
        return v.scale(cos).add(k.cross(v).scale(sin)).add(k.scale(k.dot(v) * (1 - cos)));
    }

    /**
     * Ciseaux : l'aura se transforme en lame au bout des doigts. Une lame effilée (losange) prolonge la main vers
     * l'avant, cœur presque blanc et bords dorés, avec des étincelles le long du tranchant. Plus la charge dure,
     * plus elle s'allonge ; en version sans retenue c'est une immense épée.
     */
    private static void bladeAura(NenFxClient.Ctx c, Mesh3D.Ctx mm, Entity src, Vec3 at, float r, float age, float cg,
                                  float gate, boolean self, boolean epic, int sourceId) {
        if (gate < 0.01f || r < 0.002f) return;
        Vec3 dir = src.getViewVector(c.pt);
        if (!self) dir = new Vec3(dir.x, dir.y * 0.5f, dir.z).normalize();
        // réglage à la main (menu de pose, onglet « Lame ») : décalage dans le repère de la vue et orientation de la lame
        float[] adj = PoseEditor.bladeAdjust(sourceId);
        if (adj != null) {
            Vec3 right = dir.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
            Vec3 up = right.cross(dir).normalize();
            double k = self ? NenFxClient.handScale(c) : 1.0;
            at = at.add(right.scale(adj[3] * k)).add(up.scale(adj[4] * k)).add(dir.scale(adj[5] * k));
            dir = rotate(rotate(dir, right, adj[0] * Mth.DEG_TO_RAD), up, adj[1] * Mth.DEG_TO_RAD).normalize();
        }
        float len = r * (epic ? 9f : 8f);
        float wid = r * (epic ? 0.8f : 0.6f);
        float pulse = 1f + 0.05f * Mth.sin(age * 1.7f);
        Vec3 tip = at.add(dir.scale(len * pulse));
        Vec3 mid = at.add(dir.scale(len * 0.22));
        Vec3 back = at.subtract(dir.scale(len * 0.08));
        VertexConsumer glow = Mesh3D.glow(mm);
        if (!self && age < 38f) absorb(mm, glow, src, at, age, 0xFFD24A);
        int core = epic ? 0xFFFFFF : 0xF2FBFF, edge = epic ? 0xFFE9A0 : 0xFFD24A, halo = 0xFF9A20;
        // halo doré, puis lame, puis fil blanc du tranchant
        Mesh3D.cone(mm, glow, mid, tip, wid * 1.9f, halo, 0.30f, 4, false);
        Mesh3D.cone(mm, glow, mid, back, wid * 1.9f, halo, 0.30f, 4, false);
        Mesh3D.cone(mm, glow, mid, tip, wid * 1.15f, edge, 0.65f, 4, false);
        Mesh3D.cone(mm, glow, mid, back, wid * 1.15f, edge, 0.65f, 4, false);
        Mesh3D.cone(mm, glow, mid, tip, wid * 0.5f, core, 0.95f, 4, false);
        Mesh3D.cone(mm, glow, mid, back, wid * 0.5f, core, 0.95f, 4, false);
        sparks(mm, glow, at.add(dir.scale(len * 0.6)), r * 1.4f, age, epic ? 12 : 7, 0xFFFFFF, gate);
        crackle(mm, glow, at.add(dir.scale(len * 0.3)), r, age, 5, halo, gate);
    }

    /** Trois filets d'aura en hélice autour du poing : ils s'enroulent, se resserrent d'un coup, puis recommencent. */
    private static void wrap(Mesh3D.Ctx mm, VertexConsumer glow, Vec3 at, Vec3 axisIn, float r, float age, int rgb, float gate) {
        Vec3 ax = axisIn.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : axisIn.normalize();
        Vec3 ref = Math.abs(ax.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = ax.cross(ref).normalize(), v = ax.cross(u).normalize();
        for (int k = 0; k < 3; k++) {
            float cyc = age * 0.05f + k / 3f;
            float ph = cyc - (float) Math.floor(cyc);
            float tighten = ph * ph;                       // se resserre de plus en plus vite
            float rad = r * (2.6f - 1.5f * tighten);
            float alpha = 0.75f * Mth.sin(Mth.PI * ph) * gate;
            if (alpha < 0.02f) continue;
            List<Vec3> path = new ArrayList<>();
            int pts = 14;
            for (int i = 0; i < pts; i++) {
                float s = i / (float) (pts - 1);
                float ang = k * 2.1f + age * 0.25f + s * Mth.TWO_PI * 1.25f;
                float along = (s - 0.5f) * r * 3.4f;
                float rr = rad * (0.75f + 0.25f * Mth.sin(Mth.PI * s));
                path.add(at.add(ax.scale(along)).add(u.scale(Mth.cos(ang) * rr)).add(v.scale(Mth.sin(ang) * rr)));
            }
            Mesh3D.tube(mm, glow, path, r * 0.15f, r * 0.04f, mix(rgb, 0xFFFFFF, 0.25f * ph), Math.min(1f, alpha * 1.3f), 6, false);
        }
    }

    // ---------- Aura de l'ultime : masse irrégulière + rafales brèves ----------

    private static float easeOut(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }

    /** Direction aléatoire stable pour la graine donnée. */
    private static Vec3 randDir(int seed) {
        float th = Mth.TWO_PI * h(seed * 3 + 1), z = 2f * h(seed * 3 + 2) - 1f, rr = (float) Math.sqrt(1f - z * z);
        return new Vec3(rr * Mth.cos(th), z, rr * Mth.sin(th));
    }

    /** Surface bosselée qui bouge : jamais une sphère lisse. */
    private static Mesh3D.Warp lumpy(float amp, float time, int seed) {
        return d -> 1f + amp * (0.5f * Mth.sin((float) d.x * 3.3f + time * 0.9f + seed)
                + 0.35f * Mth.sin((float) d.y * 4.7f - time * 1.3f + seed * 2f)
                + 0.3f * Mth.sin((float) d.z * 3.9f + time * 1.1f - seed));
    }

    /** Filament courbe et asymétrique qui part de {@code from} dans la direction {@code dir}. */
    private static List<Vec3> filament(Vec3 from, Vec3 dir, float length, int seed, int pts) {
        List<Vec3> path = new ArrayList<>();
        Vec3 p = from, d = dir;
        float seg = length / (pts - 1);
        path.add(p);
        for (int i = 1; i < pts; i++) {
            d = d.add(randDir(seed * 7 + i).scale(1.1f)).normalize(); // virages secs : arcs brisés, anguleux
            p = p.add(d.scale(seg));
            path.add(p);
        }
        return path;
    }

    /**
     * Aura de l'ultime autour du poing. Entre deux rafales : une masse compacte et bosselée (noyau jaune clair,
     * couche orangée, enveloppe dorée, traînées qui tournent). Une rafale dure ~10 ticks : la masse gonfle d'un coup,
     * des filaments jaillissent, un flash presque blanc et de longs rayons apparaissent, puis tout retombe
     * brutalement à la forme compacte. Renvoie l'intensité du flash (0..1).
     */
    private static float epicAura(Mesh3D.Ctx mm, VertexConsumer glow, Vec3 at, float r, float age, float cg, float total, float gate) {
        float t0 = 22f, period = Mth.lerp(cg, 38f, 15f), len = 10f;
        float ba = age - t0;
        int n = -1;
        float u = -1f;
        float inten = 0f;
        if (age >= total - 12f) { // dernier éclat avant le départ : le plus fort
            n = 999;
            u = Mth.clamp((age - (total - 12f)) / 16f, 0f, 0.999f);
            inten = 1f;
        } else if (ba >= 0f) {
            n = (int) Math.floor(ba / period);
            float bp = ba - n * period;
            if (bp < len) {
                u = bp / len;
                inten = 0.4f + 0.6f * cg * (0.6f + 0.4f * h(n * 5 + 3));
            }
        }
        float grow = 0f, rayEnv = 0f, flash = 0f;
        if (u >= 0f) {
            grow = u < 0.18f ? easeOut(u / 0.18f) : u < 0.55f ? 1f : u < 0.68f ? 1f - smooth((u - 0.55f) / 0.13f) : 0f;
            rayEnv = u < 0.2f ? easeOut(u / 0.2f) : u < 0.55f ? 1f : u < 0.6f ? 1f - (u - 0.55f) / 0.05f : 0f; // coupure brutale
            flash = smooth(u / 0.12f) * (1f - smooth((u - 0.4f) / 0.18f));
        }
        float vis = 0.45f + 0.55f * smooth(cg * 3f); // au début le poing reste identifiable
        float S = 1f + inten * 0.8f * grow; // l'éclat gonfle l'orbe sans jamais envelopper Gon
        float R = r * S;
        int seed = n * 11;

        // masse compacte : trois couches bosselées, du noyau clair à l'enveloppe dorée
        int coreRgb = mix(0xFFF0A0, 0xFFFFFF, flash);
        Mesh3D.sphere(mm, glow, at, R * 0.5f, coreRgb, (0.5f + 0.4f * flash) * vis + 0.1f * flash, 8, 14, lumpy(0.12f, age, seed), false, false);
        Mesh3D.sphere(mm, glow, at, R * 0.8f, 0xFF8A1A, 0.4f * vis, 8, 14, lumpy(0.22f, age * 1.2f, seed + 3), false, false);
        Mesh3D.sphere(mm, glow, at, R, 0xFFC040, 0.34f * vis, 10, 16, lumpy(0.3f, age * 0.8f, seed + 7), false, true);
        if (flash > 0.01f) Mesh3D.sphere(mm, glow, at, R * (0.9f + 0.2f * flash), 0xFFFFFF, 0.45f * flash, 8, 14, lumpy(0.2f, age * 2f, seed + 1), false, false);

        // juste avant l'explosion finale : des arcs brisés convergent vers le centre
        float cv = (age - (total - 28f)) / 16f;
        if (cv > 0f && cv < 1f && age < total - 12f) {
            float e = easeOut(cv);
            for (int k = 0; k < 14; k++) {
                Vec3 dir = randDir(k + 500 + (int) (age * 0.3f) * 3);
                Vec3 a = at.add(dir.scale(R * (4.8f - 3.6f * e)));
                Vec3 m = a.add(dir.scale(-R * 0.9f)).add(randDir(k + 520).scale(R * 0.35f));
                Vec3 z = m.add(dir.scale(-R * 0.9f)).add(randDir(k + 540).scale(R * -0.3f));
                Mesh3D.tube(mm, glow, List.of(a, m, z), R * 0.05f, R * 0.01f, k % 2 == 0 ? 0xFFFFFF : 0xFFD060, 0.85f * Mth.sin(Mth.PI * cv), 4, false);
            }
        }

        // traînées internes qui tournent autour du poing
        for (int k = 0; k < 7; k++) {
            Vec3[] b = Mesh3D.basis(randDir(k + 40));
            float a0 = age * 0.55f * (k % 2 == 0 ? 1f : -1.2f) + k * 0.9f;
            float rad = R * (0.78f + 0.2f * h(k + 60));
            List<Vec3> path = new ArrayList<>();
            for (int j = 0; j < 8; j++) {
                float a = a0 + j * 0.32f;
                float rr = rad * (1f + 0.12f * Mth.sin(j * 1.7f + k));
                path.add(at.add(b[0].scale(Mth.cos(a) * rr)).add(b[1].scale(Mth.sin(a) * rr)));
            }
            Mesh3D.tube(mm, glow, path, t -> R * (0.012f + 0.05f * t * (1f - t) * 2f), k % 2 == 0 ? 0xFFA028 : 0xFFD060, 0.7f * vis, 4, false);
        }

        if (u < 0f) return 0f;
        // filaments irréguliers : fins et longs, ou épais et courts
        float fil = grow > 0.02f || u < 0.7f ? easeOut(u / 0.25f) * (1f - smooth((u - 0.5f) / 0.2f)) : 0f;
        if (fil > 0.01f) {
            for (int k = 0; k < 10; k++) {
                boolean thin = k % 3 != 0;
                float lf = r * inten * (thin ? 3.5f + 3.5f * h(k + seed) : 1.2f + 1.3f * h(k + seed + 9)) * fil;
                Vec3 dir = randDir(seed + k + 100);
                List<Vec3> path = filament(at.add(dir.scale(R * 0.75f)), dir, Math.max(lf, 0.01f), seed + k, 7);
                float w = r * (thin ? 0.035f : 0.12f);
                Mesh3D.tube(mm, glow, path, t -> w * (1f - 0.9f * t), mix(0xFFC040, 0xFFFFFF, h(k * 3 + seed) * 0.8f), 0.8f * fil, 4, false);
            }
        }
        // longs rayons radiaux : très rapides, retirés d'un coup
        if (rayEnv > 0.01f) {
            for (int k = 0; k < 18; k++) {
                Vec3 dir = randDir(seed + k + 200);
                float lr = r * inten * (4.5f + 7f * h(k + seed + 30)) * rayEnv;
                Vec3 a = at.add(dir.scale(R * 0.6f));
                Vec3 kink = randDir(seed + k + 300).scale(lr * 0.06f);
                Vec3 m = a.add(dir.scale(lr * 0.5f)).add(kink);
                Vec3 e = a.add(dir.scale(lr)).add(kink.scale(-1.5f));
                float w = r * (0.03f + 0.05f * h(k + 77));
                int col = k % 3 == 0 ? 0xFFFFFF : k % 3 == 1 ? 0xFFE060 : 0xFFB830;
                Mesh3D.tube(mm, glow, List.of(a, m, e), w, w * 0.08f, col, 0.75f * rayEnv, 4, false);
            }
        }
        return flash;
    }

    /** Aura qui reste serrée autour du poing pendant le coup, et courte traînée lumineuse derrière lui. */
    private static void fistAura(Mesh3D.Ctx mm, VertexConsumer glow, Vec3 at, Vec3 look, float age, float ch) {
        float fade = 1f - smooth((age - 2f) / 8f);
        if (fade <= 0.01f) return;
        float R = (0.45f + 0.25f * ch) * (0.8f + 0.2f * easeOut(age / 2f));
        Mesh3D.sphere(mm, glow, at, R * 0.55f, 0xFFF4C0, 0.6f * fade, 8, 14, lumpy(0.15f, age * 2f, 5), false, false);
        Mesh3D.sphere(mm, glow, at, R, 0xFF9A20, 0.4f * fade, 10, 16, lumpy(0.3f, age * 1.5f, 9), false, true);
        // traînée : courte, effilée, derrière le poing
        float tl = (1.2f + 0.8f * ch) * easeOut(age / 1.5f);
        for (int k = 0; k < 3; k++) {
            Vec3 off = randDir(k + 70).scale(R * 0.35f);
            Vec3 a = at.add(off);
            Mesh3D.tube(mm, glow, List.of(a, a.subtract(look.scale(tl * 0.5f)).add(off.scale(0.5f)), a.subtract(look.scale(tl))),
                    R * 0.22f, R * 0.01f, k == 0 ? 0xFFFFFF : 0xFFC040, 0.7f * fade, 4, false);
        }
    }

    /** Petits arcs anguleux (lignes brisées) qui crépitent à la surface de l'aura et changent toutes les 2 images. */
    private static void crackle(Mesh3D.Ctx mm, VertexConsumer vc, Vec3 at, float r, float age, int n, int rgb, float gate) {
        int frame = (int) (age * 0.5f);
        for (int k = 0; k < n; k++) {
            int sd = frame * 31 + k * 17;
            Vec3 dir = randDir(sd);
            Vec3 p = at.add(dir.scale(r * 0.9f));
            List<Vec3> path = new ArrayList<>();
            path.add(p);
            Vec3 d = dir;
            for (int i = 1; i <= 3; i++) {
                d = d.add(randDir(sd * 5 + i).scale(1.2f)).normalize();
                p = p.add(d.scale(r * (0.25f + 0.3f * h(sd + i))));
                path.add(p);
            }
            Mesh3D.tube(mm, vc, path, r * 0.04f, r * 0.008f, k % 3 == 0 ? 0xFFFFFF : mix(rgb, 0xFFE060, 0.4f), 0.8f * gate, 4, false);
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
        boolean kick = f.size >= 10f; // Kick & Jajanken : coup de pied (petit) ou poing final, jamais de creusement
        float sz = kick ? f.size - 10f : f.size;
        boolean epic = sz >= 2f;
        float ch = Mth.clamp(epic ? sz - 2f : sz, 0f, 1f);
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
            Mesh3D.Warp w1 = epic ? lumpy(0.18f, age * 2f, 3) : null, w2 = epic ? lumpy(0.3f, age * 1.5f, 8) : null;
            Mesh3D.sphere(mm, glow, at, fr * 0.6f, 0xFFFFFF, 0.9f * fade, 10, 16, w1, false, false);
            Mesh3D.sphere(mm, glow, at, fr, epic ? 0xFFD870 : 0xFFA020, 0.4f * fade, 12, 20, w2, false, true);
        }
        // traits courts autour du point touché
        float sr = Mth.clamp(age / 3f, 0f, 1f), sf = 1f - Mth.clamp((age - 4f) / 7f, 0f, 1f);
        if (sf > 0.01f) {
            int n = epic ? 26 : 10;
            for (int k = 0; k < n; k++) {
                Vec3 dir = randDir(k + 1);
                // ultime : rayons très courts, très intenses, de longueurs inégales
                float len = epic ? (0.7f + 1.5f * h(k + 40)) * (1f + ch) * sr : (0.9f + 1.0f * ch + h(k + 40)) * big * sr;
                Vec3 a = at.add(dir.scale(0.25f * big));
                Vec3 e = at.add(dir.scale(0.25f * big + len));
                float wd = epic ? 0.07f + 0.06f * h(k + 90) : 0.05f * big;
                int col = !epic ? 0xFFC040 : k % 3 == 0 ? 0xFFFFFF : k % 3 == 1 ? 0xFFE060 : 0xFFB830;
                Mesh3D.tube(mm, glow, List.of(a, e), wd, 0.004f, col, 0.9f * sf, 4, false);
            }
        }
        // onde frontale nette : un cercle qui s'ouvre face au coup, depuis le point d'impact
        if (src != null && !kick) {
            float we = Mth.clamp(age / 5f, 0f, 1f);
            float wr = (0.3f + (1.6f + 1.6f * ch) * big) * (1f - (1f - we) * (1f - we));
            ring(mm, glow, at, flatLook(src, 1f), wr, 0.06f * big * (1f - we * 0.7f), epic ? 0xFFFFFF : 0xFFE9A8, 0.9f * (1f - we));
        }
        // onde au sol
        float t = Mth.clamp(age / (f.duration * 0.8f), 0f, 1f);
        if (t < 1f) {
            float groundY = src != null ? (float) src.getY() + 0.06f : (float) at.y - 0.8f;
            float rad = 0.4f + (2.2f + 3.2f * ch) * big * (1f - (float) Math.pow(1f - t, 3));
            List<Vec3> path = new ArrayList<>();
            for (int i = 0; i <= 32; i++) {
                float a = i * Mth.TWO_PI / 32f;
                float jit = epic ? 1f + 0.18f * Mth.sin(a * 5f + 1.3f) + 0.1f * Mth.sin(a * 11f) : 1f; // onde irrégulière
                path.add(new Vec3(at.x + Mth.cos(a) * rad * jit, groundY, at.z + Mth.sin(a) * rad * jit));
            }
            Mesh3D.tube(mm, glow, path, 0.07f * big * (1f - t), 0.07f * big * (1f - t), epic ? 0xFFFFFF : 0xFFC040, 0.8f * (1f - t), 5, false);
        }
        // creusement (ultime) : les deux lignes du profil du coin, qui filent devant
        if (epic && src != null) {
            fistAura(mm, glow, at, flatLook(src, 1f), age, ch);
            wedgeLines(mm, glow, src, at, ch, age, f.duration); // même cône de destruction pour le Jajanken ultime et le Kick & Jajanken ultime
        }
    }

    /**
     * Cône de destruction : quatre arêtes irrégulières qui partent du point d'impact précis et s'évasent peu à peu
     * (haut, bas, gauche, droite), au rythme de la frappe.
     */
    private static void wedgeLines(Mesh3D.Ctx mm, VertexConsumer glow, Entity src, Vec3 at, float ch, float age, int duration) {
        Vec3 d = flatLook(src, 1f);
        Vec3 right = NenFxClient.horizontalRight(src, 1f);
        float length = 14f + 10f * ch;
        float visible = Math.min(length, age * 3.2f);
        float fade = 1f - Mth.clamp((age - 8f) / Math.max(1f, duration - 8f), 0f, 1f);
        if (visible < 0.5f || fade <= 0.01f) return;
        int steps = Math.max(3, (int) (visible / 0.7f));
        for (int edge = 0; edge < 4; edge++) {
            List<Vec3> path = new ArrayList<>();
            for (int i = 0; i <= steps; i++) {
                float s = visible * i / steps;
                float spread = 0.12f + 0.3f * s;                       // part d'un point, puis s'évase
                float jag = 1f + 0.22f * Mth.sin(s * 2.7f + edge * 1.9f) + 0.12f * Mth.sin(s * 6.1f + edge); // bords irréguliers
                float off = spread * jag * (edge == 1 ? 1.15f : 1f);
                Vec3 p = at.add(d.scale(s));
                switch (edge) {
                    case 0 -> p = p.add(0, off, 0);
                    case 1 -> p = p.add(0, -off, 0);
                    case 2 -> p = p.add(right.scale(off));
                    default -> p = p.add(right.scale(-off));
                }
                path.add(p);
            }
            Mesh3D.tube(mm, glow, path, t -> 0.08f * (0.3f + 0.7f * t), edge < 2 ? 0xFFFFFF : 0xFFE9A8, (edge < 2 ? 0.5f : 0.35f) * fade, 5, false);
        }
    }

    private static int mix(int a, int b, float k) {
        return AuraOrb3D.mix(a, b, Mth.clamp(k, 0f, 1f));
    }

    // ---------- Plan de l'impact : image d'impact, ralenti, zoom, caméra ----------

    private static long camStart = -1;
    private static int camDur;
    private static boolean camEpic, camQuiet;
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
        boolean kick = p.size() >= 10f;
        boolean epic = (kick ? p.size() - 10f : p.size()) >= 2f;
        if (!kick || epic) ImpactFrameClient.trigger(at, epic ? 7 : 3);
        impactParticles(mc, at, epic);
        camQuiet = kick; // la cinématique règle elle-même la caméra : ici seulement l'image d'impact et le ralenti
        camStart = mc.level.getGameTime();
        camEpic = epic;
        camDur = epic ? 22 : 8;
        // celui qui frappe voit la scène de dehors un instant (ultime seulement)
        if (!kick && epic && p.source() == mc.player.getId() && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            savedCamera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        // les effets passent au ralenti (le monde, lui, continue : ce n'est qu'un battement de l'image)
        NenFxClient.timeScale = epic ? 0.22f : 0.5f;
        slowOwned = true;
    }

    /** Poussière, débris du sol et étincelles dorées qui giclent du point touché. */
    private static void impactParticles(Minecraft mc, Vec3 at, boolean epic) {
        var level = mc.level;
        net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(at);
        net.minecraft.world.level.block.state.BlockState st = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (int i = 0; i < 6; i++) {
            var q = level.getBlockState(pos.below(i));
            if (!q.isAir()) { st = q; break; }
        }
        var debris = new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st);
        int n = epic ? 70 : 18;
        for (int i = 0; i < n; i++) {
            Vec3 d = randDir(i + 500);
            double sp = (epic ? 0.5 : 0.25) * (0.4 + h(i + 5));
            level.addParticle(debris, at.x, at.y - 0.3, at.z, d.x * sp, Math.abs(d.y) * sp + 0.15, d.z * sp);
        }
        for (int i = 0; i < (epic ? 30 : 8); i++) {
            Vec3 d = randDir(i + 700);
            double sp = (epic ? 0.7 : 0.35) * (0.3 + h(i + 9));
            level.addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD, at.x, at.y, at.z, d.x * sp, d.y * sp, d.z * sp);
        }
        for (int i = 0; i < (epic ? 24 : 6); i++) {
            Vec3 d = randDir(i + 900);
            level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, at.x, at.y - 0.4, at.z, d.x * 0.35, 0.05 + 0.1 * h(i), d.z * 0.35);
        }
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
        if (mc.level == null || camStart < 0 || camQuiet) return;
        float age = mc.level.getGameTime() - camStart + (float) event.getPartialTick();
        float in = camEpic ? 3f : 2f, hold = camEpic ? 9f : 2f, out = camEpic ? 13f : 6f;
        float k = age < in ? smooth(age / in) : age < in + hold ? 1f : 1f - smooth((age - in - hold) / out);
        float zoom = camEpic ? 0.55f : 0.88f;
        event.setFOV(event.getFOV() * Mth.lerp(k, 1f, zoom));
    }

    /** Léger roulis qui s'éteint : le coup secoue l'image. */
    private static void onAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || camStart < 0 || camQuiet) return;
        float age = mc.level.getGameTime() - camStart + (float) event.getPartialTick();
        float decay = Math.max(0f, 1f - age / (camEpic ? 18f : 7f));
        event.setRoll(event.getRoll() + Mth.sin(age * 2.6f) * (camEpic ? 3.5f : 1.2f) * decay);
    }
}
