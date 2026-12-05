package com.evandouard.hxh.client;

import com.evandouard.hxh.effect.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Arme de Crazy Slot en main : dessinée à chaque image tant que l'effet {@code KITE_WEAPON} est actif (sur le joueur comme sur un mob),
 * à la main en vue subjective comme à la troisième personne. Le niveau de l'effet est le numéro de l'arme
 * (même ordre que {@code KiteSlots.WEAPONS}).
 */
final class KiteWeapons3D {
    private KiteWeapons3D() {}

    static void renderAll(NenFxClient.Ctx c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity le) || le.isInvisible()) continue;
            var fx = le.getEffect(ModEffects.KITE_WEAPON);
            if (fx == null) continue;
            draw(c, le, fx.getAmplifier());
        }
    }

    private static void draw(NenFxClient.Ctx c, LivingEntity e, int weapon) {
        boolean self = NenFxClient.firstPerson(e);
        Vec3 look = e.getViewVector(c.pt);
        Vec3 fwd = self ? look : new Vec3(look.x, 0, look.z).normalize();
        if (fwd.lengthSqr() < 1e-6) fwd = new Vec3(0, 0, 1);
        Vec3 at;
        float s;
        if (self) {
            at = NenFxClient.handOnScreen(c, 0.5, -0.38);
            s = 0.55f * NenFxClient.handScale(c);
        } else {
            at = NenFxClient.hand(e, c.pt).add(0, 0.1, 0);
            s = 0.55f * Math.max(0.6f, e.getBbHeight() / 1.8f);
        }
        float bob = Mth.sin((c.now + c.pt) * 0.12f) * 0.015f;
        at = at.add(0, bob, 0);
        Mesh3D.Ctx m = NenFxClient.mesh(c);
        Vec3 right = fwd.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        if (!self) { // à la troisième personne : tenue de côté et pointée vers l'extérieur, pour ne pas disparaître derrière le corps
            at = at.add(right.scale(0.22 * s / 0.55f)).add(0, 0.12, 0);
            fwd = fwd.add(right.scale(0.7)).normalize();
            right = fwd.cross(new Vec3(0, 1, 0)).normalize();
        }
        Vec3 up = right.cross(fwd).normalize();
        Frame f = new Frame(at, right, up, fwd, s);
        switch (weapon) {
            case 0 -> clown(m, f);
            case 1 -> Sprites3D.scythe(m, at, s, fwd, 0.3f, 1f);
            case 2 -> Sprites3D.staff(m, at, s, 0.25f, 1f);
            case 3 -> rifle(m, f);
            case 4 -> sword(m, f);
            case 5 -> bow(m, f);
            case 6 -> mystery(m, f, (c.now + c.pt));
            case 7 -> shield(m, f);
            case 8 -> hammer(m, f);
            default -> bazooka(m, f);
        }
    }

    /** Repère local de l'arme : x à droite, y en haut, z devant (en unités de {@code s}). */
    private record Frame(Vec3 o, Vec3 r, Vec3 u, Vec3 f, float s) {
        Vec3 p(double x, double y, double z) {
            return o.add(r.scale(x * s)).add(u.scale(y * s)).add(f.scale(z * s));
        }
        Vec3 d(double x, double y, double z) {
            return r.scale(x * s).add(u.scale(y * s)).add(f.scale(z * s));
        }
    }

    private static void rod(Mesh3D.Ctx m, Frame f, Vec3 a, Vec3 b, float r, int rgb) {
        Mesh3D.tube(m, Mesh3D.solid(m), List.of(a, b), r * f.s, r * f.s, rgb, 1f, 6, true);
    }

    // 1 : le clown (nez rouge, chapeau pointu, pompon)
    private static void clown(Mesh3D.Ctx m, Frame f) {
        Mesh3D.cone(m, Mesh3D.solid(m), f.p(0, 0.05, 0), f.p(0, 1.0, 0), 0.42f * f.s, 0xFF6FB5, 1f, 12, true);
        Mesh3D.sphere(m, Mesh3D.solid(m), f.p(0, 1.05, 0), 0.12f * f.s, 0xFFFFFF, 1f, 6, 8, null, true, false);
        Mesh3D.sphere(m, Mesh3D.solid(m), f.p(0, -0.2, 0.1), 0.22f * f.s, 0xE8283C, 1f, 8, 10, null, true, false);
    }

    // 4 : le fusil
    private static void rifle(Mesh3D.Ctx m, Frame f) {
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0, -0.35), f.d(0.07, 0, 0), f.d(0, 0.12, 0), f.d(0, 0, 0.4), 0x6B4A2B, 1f, true);
        rod(m, f, f.p(0, 0.08, 0.0), f.p(0, 0.08, 1.2), 0.05f, 0x2B2F36);
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0.2, 0.15), f.d(0.03, 0.03, 0), f.d(0, 0.03, 0), f.d(0, 0, 0.2), 0x2B2F36, 1f, true);
    }

    // 5 : l'épée
    private static void sword(Mesh3D.Ctx m, Frame f) {
        rod(m, f, f.p(0, -0.55, 0), f.p(0, -0.15, 0), 0.05f, 0x6B3F22);
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, -0.1, 0), f.d(0.32, 0, 0), f.d(0, 0.05, 0), f.d(0, 0, 0.07), 0xC9A227, 1f, true);
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0.55, 0), f.d(0.07, 0, 0), f.d(0, 0.62, 0), f.d(0, 0, 0.025), 0xE6EAF2, 1f, true);
        Mesh3D.cone(m, Mesh3D.solid(m), f.p(0, 1.15, 0), f.p(0, 1.45, 0), 0.07f * f.s, 0xE6EAF2, 1f, 4, true);
    }

    // 6 : l'arc
    private static void bow(Mesh3D.Ctx m, Frame f) {
        List<Vec3> arc = new ArrayList<>();
        for (int i = 0; i <= 14; i++) {
            double t = -1 + i / 7.0;
            arc.add(f.p(0, t * 0.85, 0.35 * (1 - t * t) * -1 + 0.35));
        }
        Mesh3D.tube(m, Mesh3D.solid(m), arc, 0.04f * f.s, 0.04f * f.s, 0x7A4B24, 1f, 6, true);
        rod(m, f, f.p(0, -0.85, 0.35), f.p(0, 0.85, 0.35), 0.008f, 0xEFE6C8);
        rod(m, f, f.p(0, 0, 0.35), f.p(0, 0, 1.1), 0.015f, 0xB08A55);
    }

    // 7 : le numéro mystère, doré, qui palpite
    private static void mystery(Mesh3D.Ctx m, Frame f, float time) {
        float k = 1f + 0.08f * Mth.sin(time * 0.3f);
        Mesh3D.sphere(m, Mesh3D.glow(m), f.p(0, 0.2, 0), 0.38f * f.s * k, 0xFFD84A, 0.55f, 8, 12, null, false, false);
        Mesh3D.sphere(m, Mesh3D.solid(m), f.p(0, 0.2, 0), 0.22f * f.s, 0xFFF2A8, 1f, 8, 12, null, true, false);
        Mesh3D.torus(m, Mesh3D.glow(m), f.p(0, 0.2, 0), f.u.add(f.r.scale(Mth.sin(time * 0.1f))).normalize(), 0.5f * f.s, 0.03f * f.s,
                0xFFB400, 0.8f, 18, 6, false);
    }

    // 8 : le bouclier
    private static void shield(Mesh3D.Ctx m, Frame f) {
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0.1, 0.1), f.d(0.5, 0, 0), f.d(0, 0.62, 0), f.d(0, 0, 0.05), 0x8FA8D6, 1f, true);
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0.1, 0.1), f.d(0.56, 0, 0), f.d(0, 0.68, 0), f.d(0, 0, 0.03), 0x3A4A6B, 1f, true);
        Mesh3D.sphere(m, Mesh3D.solid(m), f.p(0, 0.1, 0.17), 0.14f * f.s, 0xE6EAF2, 1f, 6, 8, null, true, false);
    }

    // 9 : le marteau
    private static void hammer(Mesh3D.Ctx m, Frame f) {
        rod(m, f, f.p(0, -0.6, 0), f.p(0, 0.7, 0), 0.06f, 0x6B4A2B);
        Mesh3D.box(m, Mesh3D.solid(m), f.p(0, 0.8, 0), f.d(0.1, 0, 0), f.d(0, 0.28, 0), f.d(0, 0, 0.55), 0x9A9AA6, 1f, true);
    }

    // 10 : le bazooka
    private static void bazooka(Mesh3D.Ctx m, Frame f) {
        rod(m, f, f.p(0, 0.05, -0.8), f.p(0, 0.05, 0.9), 0.16f, 0x4B5D3A);
        Mesh3D.cone(m, Mesh3D.solid(m), f.p(0, 0.05, 0.9), f.p(0, 0.05, 1.3), 0.2f * f.s, 0x8B2F2F, 1f, 8, true);
        Mesh3D.torus(m, Mesh3D.solid(m), f.p(0, 0.05, 0.3), f.f, 0.17f * f.s, 0.03f * f.s, 0x2B2F36, 1f, 12, 6, true);
        rod(m, f, f.p(0, -0.1, 0.1), f.p(0, -0.5, 0.1), 0.04f, 0x2B2F36);
    }
}
