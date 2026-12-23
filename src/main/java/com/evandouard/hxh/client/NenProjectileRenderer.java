package com.evandouard.hxh.client;

import com.evandouard.hxh.hatsu.NenProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Dessine les projectiles de Nen : boule d'aura cernée de noir (Pierre), lame en croissant (Ciseaux). */
public class NenProjectileRenderer extends EntityRenderer<NenProjectile> {
    public NenProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(NenProjectile e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = e.tickCount + pt;
        float r = e.radius();
        int color = e.color();
        pose.pushPose();
        pose.translate(0, e.getBbHeight() / 2, 0);
        if (e.kind() == NenProjectile.ORB) {
            // boule d'aura en 3D (noyau, sphère interne, enveloppe, anneaux, ondes)
            net.minecraft.world.phys.Vec3 eye = entityRenderDispatcher.camera.getPosition()
                    .subtract(e.getPosition(pt).add(0, e.getBbHeight() / 2, 0));
            Mesh3D.Ctx ctx = new Mesh3D.Ctx(pose, buffers, net.minecraft.world.phys.Vec3.ZERO, eye);
            boolean white = (color & 0xFFFFFF) == 0xFFFFFF;
            boolean gon = white || (color & 0xFFFFFF) == (com.evandouard.hxh.fx.NenFx.ENHANCER & 0xFFFFFF);
            if (gon) {
                // Jajanken : Pierre (classique et ultime) : même langage que la charge, boule irrégulière et traînée qui s'estompe
                net.minecraft.world.phys.Vec3 v = e.position().subtract(new net.minecraft.world.phys.Vec3(e.xo, e.yo, e.zo));
                if (v.lengthSqr() < 1e-6) v = e.getDeltaMovement();
                if (v.lengthSqr() < 1e-6) v = net.minecraft.world.phys.Vec3.directionFromRotation(e.getXRot(), e.getYRot());
                GonAura.orb(ctx, white ? r * 1.15f : r, age, v.normalize().scale(-1), white);
            } else comet(e, pt, ctx, r, color, age);
        } else if (e.kind() == NenProjectile.CARD) {
            // Carte à jouer qui tournoie à plat, avec une traînée rose
            pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(90 + e.getXRot()));
            quad(pose, buffers.getBuffer(RenderType.eyes(NenFxClient.GLOW)), 0.6f, 0, color, 140);
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(age * 40f));
            cardQuad(pose, buffers.getBuffer(RenderType.entityTranslucent(NenFxClient.CARD)));
            cardEdges(pose, buffers.getBuffer(RenderType.entityTranslucent(NenFxClient.WHITE)));
            pose.popPose();
        } else if (e.kind() == NenProjectile.SHELL || e.kind() == NenProjectile.BULLET) {
            // Obus de Nen (ogive sombre cernée d'aura, longue traînée) et balle (petit projectile sombre au reflet clair)
            boolean shell = e.kind() == NenProjectile.SHELL;
            net.minecraft.world.phys.Vec3 center = e.getPosition(pt).add(0, e.getBbHeight() / 2, 0);
            net.minecraft.world.phys.Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(center);
            Mesh3D.Ctx ctx = new Mesh3D.Ctx(pose, buffers, net.minecraft.world.phys.Vec3.ZERO, eye);
            net.minecraft.world.phys.Vec3 dir = e.getDeltaMovement().lengthSqr() > 1e-6 ? e.getDeltaMovement().normalize()
                    : net.minecraft.world.phys.Vec3.directionFromRotation(e.getXRot(), e.getYRot());
            float len = shell ? 0.8f : 0.45f, rad = shell ? 0.17f : 0.035f;
            java.util.List<net.minecraft.world.phys.Vec3> body = new java.util.ArrayList<>(), trail = new java.util.ArrayList<>();
            for (int i = 0; i <= 8; i++) body.add(dir.scale(-len * 0.5 + len * i / 8.0));
            double trailLen = shell ? 2.6 : 2.2;
            for (int i = 0; i <= 8; i++) trail.add(dir.scale(-len * 0.5 - trailLen * (1.0 - i / 8.0)));
            int rgb = color & 0xFFFFFF;
            int hot = shell ? AuraOrb3D.mix(rgb, 0xFFFFFF, 0.35f) : 0xFFF1B0;
            Mesh3D.tube(ctx, Mesh3D.glow(ctx), trail, t -> (shell ? 0.16f : 0.045f) * t, hot, shell ? 0.5f : 0.4f, 6, false);
            Mesh3D.tube(ctx, Mesh3D.glow(ctx), body, t -> rad * 1.9f * (1f - 0.55f * t * t), rgb, 0.45f, 8, false);
            Mesh3D.tube(ctx, Mesh3D.solid(ctx), body, t -> t < 0.78f ? rad : rad * Math.max(0.12f, (1f - t) / 0.22f), shell ? 0x2B2F3A : 0x1A1C22, 1f, 8, true);
            // reflet : filet clair le long du dessus de l'ogive
            Mesh3D.tube(ctx, Mesh3D.glow(ctx), body, t -> rad * 0.3f * (1f - t * 0.5f), 0xFFFFFF, 0.8f, 5, false);
        } else if (e.kind() == NenProjectile.SCALPEL) {
            // Bistouri de Nen : manche bleuté et lame d'argent effilée, pointe vers l'avant, qui tourne sur son axe
            net.minecraft.world.phys.Vec3 center = e.getPosition(pt).add(0, e.getBbHeight() / 2, 0);
            net.minecraft.world.phys.Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(center);
            Mesh3D.Ctx ctx = new Mesh3D.Ctx(pose, buffers, net.minecraft.world.phys.Vec3.ZERO, eye);
            net.minecraft.world.phys.Vec3 dir = e.getDeltaMovement().lengthSqr() > 1e-6 ? e.getDeltaMovement().normalize()
                    : net.minecraft.world.phys.Vec3.directionFromRotation(e.getXRot(), e.getYRot());
            java.util.List<net.minecraft.world.phys.Vec3> handle = new java.util.ArrayList<>(), blade = new java.util.ArrayList<>();
            for (int i = 0; i <= 4; i++) handle.add(dir.scale(-0.5 + 0.4 * i / 4.0));
            for (int i = 0; i <= 8; i++) blade.add(dir.scale(-0.1 + 0.55 * i / 8.0));
            int rgb = color & 0xFFFFFF;
            Mesh3D.tube(ctx, Mesh3D.glow(ctx), blade, t -> 0.07f * (1f - t) + 0.01f, rgb, 0.45f, 6, false);
            Mesh3D.tube(ctx, Mesh3D.solid(ctx), handle, t -> 0.032f, AuraOrb3D.mix(rgb, 0xFFFFFF, 0.3f), 1f, 6, true);
            Mesh3D.tube(ctx, Mesh3D.solid(ctx), blade, t -> 0.03f * (1f - t * t) + 0.004f, 0xE8EEF4, 1f, 6, true);
        } else {
            // Ciseaux : lame d'aura en croissant, en 3D (effilée aux deux bouts), à plat, pointes vers l'avant
            net.minecraft.world.phys.Vec3 center = e.getPosition(pt).add(0, e.getBbHeight() / 2, 0);
            net.minecraft.world.phys.Vec3 eye = entityRenderDispatcher.camera.getPosition().subtract(center);
            Mesh3D.Ctx ctx = new Mesh3D.Ctx(pose, buffers, net.minecraft.world.phys.Vec3.ZERO, eye);
            net.minecraft.world.phys.Vec3 dir = e.getDeltaMovement().lengthSqr() > 1e-6 ? e.getDeltaMovement().normalize()
                    : net.minecraft.world.phys.Vec3.directionFromRotation(e.getXRot(), e.getYRot());
            net.minecraft.world.phys.Vec3[] b = Mesh3D.basis(dir);
            // plan de la lame légèrement incliné (comme un coup de ciseaux en biais)
            net.minecraft.world.phys.Vec3 side = b[0].scale(0.85).add(b[1].scale(0.5)).normalize();
            float R = 0.7f;
            java.util.List<net.minecraft.world.phys.Vec3> arc = new java.util.ArrayList<>();
            for (int i = 0; i <= 16; i++) {
                float a = -1.25f + 2.5f * i / 16f;
                arc.add(side.scale(Mth.sin(a) * R).add(dir.scale((Mth.cos(a) - 0.6f) * R)));
            }
            int rgb = color & 0xFFFFFF;
            Mesh3D.tube(ctx, Mesh3D.glow(ctx), arc, t -> 0.11f * Mth.sin(t * Mth.PI) + 0.01f, rgb, 0.55f, 8, false);
            Mesh3D.tube(ctx, Mesh3D.solid(ctx), arc, t -> 0.055f * Mth.sin(t * Mth.PI) + 0.004f,
                    AuraOrb3D.mix(rgb, 0xFFFFFF, 0.55f), 1f, 8, true);
        }
        pose.popPose();
        super.render(e, yaw, pt, pose, buffers, light);
    }

    /** Carte : rectangle 0,3 × 0,4, double face. */
    private static void cardQuad(PoseStack pose, VertexConsumer vc) {
        Matrix4f m = pose.last().pose();
        float w = 0.3f, h = 0.4f;
        float[][] c = {{-w, -h, 0, 1}, {w, -h, 1, 1}, {w, h, 1, 0}, {-w, h, 0, 0}};
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                float[] p = c[side == 0 ? i : 3 - i];
                vc.addVertex(m, p[0], p[1], 0).setColor(255, 255, 255, 255).setUv(p[2], p[3])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose.last(), 0, 0, 1);
            }
        }
    }

    /** Tranche de la carte (épaisseur) : elle a du volume quand elle tournoie. */
    private static void cardEdges(PoseStack pose, VertexConsumer vc) {
        Matrix4f m = pose.last().pose();
        float w = 0.3f, h = 0.4f, d = 0.012f;
        float[][][] edges = {
                {{-w, -h, -d}, {w, -h, -d}, {w, -h, d}, {-w, -h, d}},
                {{-w, h, d}, {w, h, d}, {w, h, -d}, {-w, h, -d}},
                {{-w, -h, d}, {-w, h, d}, {-w, h, -d}, {-w, -h, -d}},
                {{w, -h, -d}, {w, h, -d}, {w, h, d}, {w, -h, d}}};
        for (float[][] q : edges)
            for (float[] p : q)
                vc.addVertex(m, p[0], p[1], p[2]).setColor(235, 230, 220, 255).setUv(0.5f, 0.5f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose.last(), 0, 1, 0);
    }

    private static void quad(PoseStack pose, VertexConsumer vc, float half, float angle, int color, int alpha) {
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotation(angle));
        Matrix4f m = pose.last().pose();
        int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
        float[][] c = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
        for (float[] p : c) {
            vc.addVertex(m, p[0] * half, p[1] * half, 0).setColor(r, g, b, alpha).setUv(p[2], p[3])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose.last(), 0, 0, 1);
        }
        pose.popPose();
    }

    /**
     * Pierre lancée comme dans l'anime : une boule d'aura dense au cœur chaud, enveloppée de flammes d'aura qui
     * s'enroulent, et une longue traînée effilée derrière elle. Jamais de blanc plein : orange → or.
     */
    private static void comet(NenProjectile e, float pt, Mesh3D.Ctx ctx, float r, int color, float age) {
        net.minecraft.world.phys.Vec3 v = e.position().subtract(new net.minecraft.world.phys.Vec3(e.xo, e.yo, e.zo));
        if (v.lengthSqr() < 1e-6) v = e.getDeltaMovement();
        if (v.lengthSqr() < 1e-6) v = net.minecraft.world.phys.Vec3.directionFromRotation(e.getXRot(), e.getYRot());
        net.minecraft.world.phys.Vec3 back = v.normalize().scale(-1);
        int rgb = color & 0xFFFFFF;
        int hot = AuraOrb3D.mix(rgb, 0xFFFFFF, 0.3f);
        VertexConsumer glow = Mesh3D.glow(ctx);
        float pulse = 1f + 0.06f * Mth.sin(age * 1.2f);
        Mesh3D.sphere(ctx, glow, net.minecraft.world.phys.Vec3.ZERO, r * 0.45f * pulse, hot, 0.85f, 8, 14, null, false, false);
        Mesh3D.sphere(ctx, glow, net.minecraft.world.phys.Vec3.ZERO, r * pulse, rgb, 0.4f, 12, 20,
                d -> 1f + 0.12f * Mth.sin((float) (d.y * 6 + age * 0.7f)) * Mth.cos((float) (Math.atan2(d.z, d.x) * 3 - age * 0.5f)), false, true);
        // flammes d'aura qui s'enroulent autour de la boule et filent vers l'arrière
        net.minecraft.world.phys.Vec3[] bs = Mesh3D.basis(back);
        for (int k = 0; k < 9; k++) {
            float ph = k / 9f;
            float ang = age * 0.35f + k * 2.4f;
            float len = r * (2.0f + 1.8f * ((k * 37) % 10) / 10f); // traînée courte : un poing d'aura, pas une comète
            java.util.List<net.minecraft.world.phys.Vec3> path = new java.util.ArrayList<>();
            for (int sgm = 0; sgm <= 6; sgm++) {
                float t = sgm / 6f;
                float rad = r * (0.85f - 0.55f * t);
                float a2 = ang + t * 1.6f;
                path.add(back.scale(len * t).add(bs[0].scale(Mth.cos(a2) * rad)).add(bs[1].scale(Mth.sin(a2) * rad)));
            }
            Mesh3D.tube(ctx, glow, path, t -> r * 0.11f * (1f - t), AuraOrb3D.mix(rgb, 0xFFFFFF, 0.15f + 0.3f * ph), 0.55f, 5, false);
        }
        // longue traînée centrale qui s'effile
        java.util.List<net.minecraft.world.phys.Vec3> tail = new java.util.ArrayList<>();
        for (int sgm = 0; sgm <= 8; sgm++) tail.add(back.scale(r * 4.2f * sgm / 8f));
        Mesh3D.tube(ctx, glow, tail, t -> r * 0.8f * (1f - t), rgb, 0.35f, 8, false, true);
    }

    @Override
    public ResourceLocation getTextureLocation(NenProjectile entity) {
        return NenFxClient.ORB;
    }
}
