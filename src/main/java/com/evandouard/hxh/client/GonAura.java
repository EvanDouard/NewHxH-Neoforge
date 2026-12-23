package com.evandouard.hxh.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Aura de Gon pour le Jajanken : Pierre (versions classique et ultime de la boule lancée), en formes 3D.
 * Rien de géométrique : ni cercle, ni anneau, ni tirets. Une masse dense au cœur blanc-jaune, des flammes d'énergie
 * tordues et toutes différentes, des fragments qui se détachent, et deux ou trois rubans d'aura qui tournent en arcs
 * irréguliers.
 * <ul>
 *   <li><b>Concentration</b> ({@code conc} 0→1) : l'aura apparaît, des particules convergent vers le poing.</li>
 *   <li><b>Compression</b> ({@code comp} 0→1) : le cœur blanchit, les rubans accélèrent, l'aura se contracte d'un coup
 *   à la fin ({@code peak}).</li>
 *   <li><b>Libération</b> ({@link #burst}) : éclair très court, pointes qui jaillissent, fragments projetés.</li>
 * </ul>
 */
final class GonAura {
    private GonAura() {}

    static final int HOT = 0xFFF6C8, WHITE = 0xFFFFFF, YELLOW = 0xFFD52E, GOLD = 0xFFE680, AMBER = 0xFFA024, ORANGE = 0xFF8A12;

    // ---------- Aides ----------

    private static float h(int n) {
        float s = Mth.sin(n * 12.9898f) * 43758.5453f;
        return s - (float) Math.floor(s);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private static float easeOut(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return 1f - (1f - x) * (1f - x) * (1f - x);
    }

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

    /**
     * Langue d'énergie qui part de {@code from} dans la direction {@code dir} : elle se tord (le virage tourne avec le
     * temps) et s'effile. Chaque appel a ses propres paramètres : jamais deux flammes pareilles.
     */
    private static List<Vec3> flamePath(Vec3 from, Vec3 dir, float length, float age, int seed, int pts, float twist) {
        List<Vec3> path = new ArrayList<>();
        Vec3 p = from, d = dir;
        float seg = length / (pts - 1);
        path.add(p);
        for (int i = 1; i < pts; i++) {
            Vec3 wob = new Vec3(Mth.sin(age * 0.31f + seed + i * 1.3f), Mth.cos(age * 0.27f + seed * 2f + i), Mth.sin(age * 0.21f - seed + i * 1.7f));
            d = d.add(randDir(seed * 7 + i).scale(0.45f * twist)).add(wob.scale(0.4f * twist)).normalize();
            p = p.add(d.scale(seg));
            path.add(p);
        }
        return path;
    }

    // ---------- Poing en charge ----------

    /**
     * Aura dans le poing. {@code r} = rayon du cœur au repos. {@code additive} : lumière additive (vue subjective), sinon
     * mélange translucide (sur ciel clair la lumière additive sature en blanc). {@code conc}, {@code comp}, {@code peak}
     * : voir la classe. {@code epic} : plus de flammes, plus longues.
     */
    static void fist(Mesh3D.Ctx mm, boolean additive, Vec3 at, float r, float age, float conc, float comp, float peak, boolean epic) {
        VertexConsumer vc = additive ? Mesh3D.glow(mm) : Mesh3D.solid(mm);
        float a = additive ? 0.55f : 0.85f;
        float heat = Mth.clamp(0.2f + 0.45f * conc + 0.5f * comp + 0.3f * peak, 0f, 1f);
        float contract = smooth(peak);                          // contraction brutale juste avant le départ
        float spread = (0.45f + 0.55f * conc) * (1f - 0.45f * contract) * (epic ? 1.15f : 1f);
        float pulse = 1f + 0.05f * Mth.sin(age * 1.3f) + 0.05f * comp * Mth.sin(age * 3.1f);

        // cœur : presque blanc au centre, jaune vif, puis orangé ; bosselé, jamais un contour régulier
        int core = mix(HOT, WHITE, heat);
        int mid = mix(YELLOW, GOLD, heat * 0.6f);
        float rc = r * (0.42f + 0.09f * comp + 0.1f * contract) * pulse;
        Mesh3D.sphere(mm, vc, at, rc, core, (0.7f + 0.3f * heat) * a, 8, 14, lumpy(0.12f, age, 3), false, false);
        Mesh3D.sphere(mm, vc, at, r * 0.68f * pulse, mid, 0.6f * a, 8, 14, lumpy(0.2f, age * 1.2f, 7), false, false);
        Mesh3D.sphere(mm, vc, at, r * (0.9f - 0.1f * contract) * pulse, ORANGE, 0.55f * a, 10, 16, lumpy(0.32f, age * 0.8f, 11), false, true);
        // petites extensions courtes qui jaillissent de la surface, chacune à son rythme
        for (int k = 0; k < 7; k++) {
            float cyc = age / (5f + 6f * h(k + 21)) + h(k * 3 + 22);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            Vec3 dir = randDir(k * 11 + gen * 7 + 300);
            float grow = Mth.sin(Mth.PI * ph);
            Vec3 b0 = at.add(dir.scale(r * 0.62f));
            Mesh3D.cone(mm, vc, b0, b0.add(dir.scale(r * (0.25f + 0.5f * h(k + gen)) * grow)), r * (0.07f + 0.05f * h(k + 5)),
                    k % 2 == 0 ? YELLOW : AMBER, 0.85f * grow * a, 4, false);
        }

        // particules qui convergent vers le poing (surtout pendant la concentration)
        float pull = (1f - 0.65f * comp) * (0.35f + 0.65f * conc);
        int np = 12;
        for (int k = 0; k < np; k++) {
            float cyc = age * (0.05f + 0.03f * comp) * (0.8f + 0.4f * h(k + 5)) + h(k * 7 + 1);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            Vec3 dir = randDir(k * 13 + gen * 29 + 400);
            Vec3 pos = at.add(dir.scale(r * (1.1f + 4.2f * (1f - ph) * (1f - ph))));
            float al = Mth.sin(Mth.PI * ph) * pull * a;
            if (al > 0.02f) Mesh3D.sphere(mm, vc, pos, r * (0.03f + 0.025f * h(k + gen)), mix(GOLD, WHITE, 0.4f), al, 4, 6, null, false, false);
        }

        // flammes d'énergie : toutes différentes, fines et longues ou épaisses et courtes, qui se tordent
        int nf = Math.round((9 + 6 * conc) * (epic ? 1.4f : 1f));
        for (int k = 0; k < nf; k++) {
            float period = 9f + 14f * h(k * 3 + 1);
            float cyc = age / period + h(k * 5 + 2);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            int seed = k * 31 + gen * 17;
            Vec3 dir = randDir(seed).add(0, 0.28f, 0).normalize();
            boolean thin = h(seed + 4) < 0.45f;
            float len = r * (thin ? 1.8f + 2.4f * h(seed + 5) : 0.7f + 0.9f * h(seed + 6)) * spread * (epic ? 0.85f : 1f);
            float w = r * (thin ? 0.045f + 0.03f * h(seed + 8) : 0.13f + 0.07f * h(seed + 9));
            float env = (float) Math.pow(Mth.sin(Mth.PI * ph), 0.6);
            List<Vec3> path = flamePath(at.add(dir.scale(r * 0.7f)), dir, Math.max(0.02f, len * (0.4f + 0.6f * env)), age, seed, 7, 0.6f + 0.7f * h(seed + 3));
            int col = thin ? mix(GOLD, WHITE, 0.3f * h(seed + 2)) : mix(ORANGE, AMBER, h(seed + 1));
            final float ww = w;
            Mesh3D.tube(mm, vc, path, t -> ww * (1f - 0.92f * t), col, 0.85f * env * a, 5, false);
        }

        // fragments d'énergie qui se détachent et s'éloignent
        int nfr = 7;
        for (int k = 0; k < nfr; k++) {
            float cyc = age / (13f + 11f * h(k + 40)) + h(k * 3 + 41);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            int seed = k * 19 + gen * 23 + 600;
            Vec3 dir = randDir(seed);
            Vec3 from = at.add(dir.scale(r * (1.15f + 2.6f * ph * spread))).add(randDir(seed + 1).scale(r * 0.25f * ph));
            Mesh3D.cone(mm, vc, from, from.add(dir.scale(r * 0.26f * (1f - 0.5f * ph))), r * 0.05f, k % 2 == 0 ? YELLOW : AMBER,
                    0.8f * Mth.sin(Mth.PI * ph) * (0.4f + 0.6f * conc) * a, 4, false);
        }

        ribbons(mm, vc, at, r, age, conc, comp, contract, a);
    }

    /** Deux ou trois rubans d'aura semi-transparents : arcs courbes et irréguliers (jamais un cercle complet), épaisseur et éclat qui varient. */
    private static void ribbons(Mesh3D.Ctx mm, VertexConsumer vc, Vec3 at, float r, float age, float conc, float comp, float contract, float a) {
        for (int k = 0; k < 3; k++) {
            // axe de l'arc incliné et qui dérive : la courbe passe devant puis derrière la sphère
            Vec3 axis = randDir(k * 13 + 100).add(new Vec3(Mth.sin(age * 0.045f + k * 2f), Mth.cos(age * 0.038f + k), 0).scale(0.45f)).normalize();
            Vec3[] b = Mesh3D.basis(axis);
            // vitesse irrégulière : jamais une orbite régulière
            float speed = (0.075f + 0.04f * k) * (1f + 2.4f * comp) * (k % 2 == 0 ? 1f : -1f);
            float start = age * speed + 0.35f * Mth.sin(age * 0.11f + k * 1.7f) + k * 2.1f;
            float span = 2.0f + 1.3f * h(k + 5) + 0.5f * Mth.sin(age * 0.07f + k);   // arc de 115° à 220° : jamais fermé
            float rad0 = r * (1.25f - 0.3f * contract);
            List<Vec3> path = new ArrayList<>();
            for (int i = 0; i <= 16; i++) {
                float t = i / 16f;
                float ang = start + span * t;
                float rad = rad0 * (1f + 0.3f * Mth.sin(ang * 1.7f + k) + 0.18f * Mth.sin(ang * 3.1f + age * 0.1f));
                float lift = r * 0.7f * Mth.sin(ang * 1.9f + k * 1.3f + age * 0.05f);
                path.add(at.add(b[0].scale(Mth.cos(ang) * rad)).add(b[1].scale(Mth.sin(ang) * rad)).add(axis.scale(lift)));
            }
            final float thick = r * (0.14f + 0.12f * (0.5f + 0.5f * Mth.sin(age * 0.17f + k * 1.9f)));
            final float wob = k * 1.3f;
            // largeur variable le long du ruban, fine aux bouts ; transparence qui varie aussi
            float light = 0.34f + 0.22f * Mth.sin(age * 0.13f + k * 2f);
            Mesh3D.tube(mm, vc, path, t -> thick * (0.25f + 0.75f * (float) Math.pow(Mth.sin(Mth.PI * Mth.clamp(t, 0.02f, 0.98f)), 0.7f))
                            * (0.8f + 0.35f * Mth.sin(t * 7f + wob)) + r * 0.005f,
                    mix(YELLOW, ORANGE, 0.2f + 0.25f * k), light * (0.4f + 0.6f * Math.max(conc, 0.25f)) * (1f + 0.4f * comp) * a, 8, false);
        }
    }

    // ---------- Libération ----------

    /**
     * Explosion lumineuse très courte au départ du coup : éclair presque blanc, pointes d'énergie qui jaillissent vers
     * l'extérieur, fragments projetés. {@code u} va de 0 à 1.
     */
    static void burst(Mesh3D.Ctx mm, Vec3 at, float r, float u, boolean epic) {
        VertexConsumer vc = Mesh3D.glow(mm);
        float fade = 1f - u;
        float e = easeOut(u);
        // flash blanc : 3 ticks sur 8 au maximum, petit (le personnage reste visible), puis les couleurs jaune/orangé reviennent
        float flash = Mth.clamp(1f - u * 8f / 3f, 0f, 1f);
        float hot = Mth.clamp(1f - u * 1.6f, 0f, 1f);
        Mesh3D.sphere(mm, vc, at, r * (0.6f + 0.7f * e), mix(YELLOW, WHITE, flash), (0.35f + 0.5f * flash) * hot, 8, 14, lumpy(0.25f, u * 20f, 2), false, false);
        Mesh3D.sphere(mm, vc, at, r * (0.8f + 1.1f * e), AMBER, 0.4f * fade, 8, 14, lumpy(0.35f, u * 14f, 5), false, true);
        // onde de choc transparente, fine, qui se propage vite et reste modeste
        float wave = easeOut(Math.min(1f, u * 1.8f));
        if (wave < 1f) Mesh3D.sphere(mm, vc, at, r * (0.8f + 2.2f * wave), GOLD, 0.2f * (1f - wave), 14, 26, lumpy(0.12f, u * 9f, 4), false, true);
        // pointes irrégulières qui jaillissent radialement du poing
        int n = epic ? 16 : 11;
        for (int k = 0; k < n; k++) {
            Vec3 dir = randDir(k + 900);
            float len = r * (0.9f + 2.4f * h(k + 3)) * easeOut(Math.min(1f, u * 1.8f)) * (epic ? 1.25f : 1f);
            Vec3 base = at.add(dir.scale(r * (0.4f + 0.9f * u)));
            Mesh3D.cone(mm, vc, base, base.add(dir.scale(len)), r * (0.05f + 0.08f * h(k + 7)), k % 3 == 0 ? GOLD : (k % 3 == 1 ? YELLOW : AMBER),
                    0.9f * fade, 4, false);
        }
        for (int k = 0; k < 6; k++) {
            Vec3 dir = randDir(k + 950);
            Vec3 p = at.add(dir.scale(r * (1.0f + 3.0f * e * (0.5f + h(k + 11)))));
            Mesh3D.sphere(mm, vc, p, r * 0.05f * (1f - 0.5f * u), YELLOW, 0.85f * fade * fade, 4, 6, null, false, false);
        }
    }

    // ---------- Boule lancée ----------

    /**
     * Boule lancée, centrée sur l'origine du repère de {@code mm} : cœur blanc-jaune, enveloppe jaune-orangé
     * irrégulière, flammes qui s'étirent derrière, traînée qui s'estompe, particules qui se détachent. {@code back}
     * = direction opposée au vol.
     */
    static void orb(Mesh3D.Ctx mm, float r, float age, Vec3 back, boolean epic) {
        r *= 0.5f + 0.5f * smooth(age / 8f);   // elle part petite, du poing, et grossit jusqu'à sa taille en quelques ticks
        VertexConsumer vc = Mesh3D.glow(mm);
        float pulse = 1f + 0.06f * Mth.sin(age * 1.2f);
        Vec3 o = Vec3.ZERO;
        float ramp = smooth(age / 10f);   // au départ la queue n'existe pas encore : elle se déploie en quelques ticks (rien de géant devant la caméra)
        Mesh3D.sphere(mm, vc, o, r * 0.42f * pulse, epic ? WHITE : HOT, 0.7f, 8, 14, lumpy(0.12f, age, 3), false, false);
        vc = Mesh3D.solid(mm);   // le reste en mélange translucide : sur ciel clair la lumière additive vire au blanc
        Mesh3D.sphere(mm, vc, o, r * 0.72f * pulse, YELLOW, 0.6f, 8, 14, lumpy(0.2f, age * 1.2f, 7), false, false);
        Mesh3D.sphere(mm, vc, o, r * pulse, ORANGE, 0.45f, 14, 26, lumpy(0.28f, age * 0.9f, 11), false, true);

        // flammes qui partent de la surface et sont tirées vers l'arrière, toutes différentes
        Vec3[] bs = Mesh3D.basis(back);
        for (int k = 0; k < 11; k++) {
            float period = 8f + 10f * h(k * 3 + 61);
            float cyc = age / period + h(k * 5 + 62);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            int seed = k * 29 + gen * 13 + 700;
            Vec3 side = bs[0].scale(Mth.cos(h(seed) * Mth.TWO_PI)).add(bs[1].scale(Mth.sin(h(seed) * Mth.TWO_PI)));
            Vec3 dir = back.scale(0.55f + 0.9f * h(seed + 1)).add(side.scale(0.8f)).normalize();
            boolean thin = h(seed + 4) < 0.5f;
            float len = r * (thin ? 1.4f + 1.8f * h(seed + 5) : 0.7f + 0.8f * h(seed + 6)) * ramp;
            float env = (float) Math.pow(Mth.sin(Mth.PI * ph), 0.6);
            List<Vec3> path = flamePath(o.add(side.scale(r * 0.75f)), dir, Math.max(0.02f, len * (0.4f + 0.6f * env)), age, seed, 7, 0.7f);
            final float w = r * (thin ? 0.05f : 0.14f);
            Mesh3D.tube(mm, vc, path, t -> w * (1f - 0.92f * t), thin ? mix(GOLD, WHITE, 0.25f) : mix(ORANGE, AMBER, h(seed + 2)), 0.8f * env, 5, false);
        }

        // traînée lumineuse qui s'estompe : plusieurs tronçons de plus en plus fins et transparents
        for (int s = 0; s < 5; s++) {
            List<Vec3> seg = new ArrayList<>();
            for (int i = 0; i <= 3; i++) {
                float d = r * (0.7f + (s + i / 3f) * 0.8f * ramp);
                float w = r * 0.18f * Mth.sin(d * 0.9f - age * 0.4f + s);
                seg.add(back.scale(d).add(bs[0].scale(w)).add(bs[1].scale(w * 0.6f)));
            }
            final float w0 = r * 0.34f * (1f - s / 5.5f);
            final float w1 = r * 0.34f * (1f - (s + 1) / 5.5f);
            Mesh3D.tube(mm, vc, seg, t -> Mth.lerp(t, w0, w1), s < 2 ? GOLD : (s < 4 ? YELLOW : AMBER), 0.45f * (float) Math.pow(1f - s / 5f, 1.5), 6, false);
        }

        // particules qui se détachent en vol
        for (int k = 0; k < 8; k++) {
            float cyc = age / (10f + 8f * h(k + 80)) + h(k * 3 + 81);
            int gen = (int) Math.floor(cyc);
            float ph = cyc - gen;
            int seed = k * 17 + gen * 31 + 800;
            Vec3 p = back.scale(r * (1.0f + 5f * ph)).add(randDir(seed).scale(r * (0.5f + 0.9f * ph)));
            Mesh3D.sphere(mm, vc, p, r * 0.05f * (1f - 0.5f * ph), k % 2 == 0 ? GOLD : AMBER, 0.85f * Mth.sin(Mth.PI * ph), 4, 6, null, false, false);
        }
    }

    static int mix(int a, int b, float t) {
        return AuraOrb3D.mix(a & 0xFFFFFF, b & 0xFFFFFF, Mth.clamp(t, 0f, 1f));
    }
}
