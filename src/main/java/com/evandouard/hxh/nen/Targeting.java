package com.evandouard.hxh.nen;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Outils de visée partagés par les joueurs et les mobs.
 */
public final class Targeting {
    private Targeting() {}

    /** Entité vivante la plus proche devant le regard, dans un cône (dot = cos de l'angle max). */
    @Nullable
    public static LivingEntity inFront(LivingEntity source, double range, double minDot) {
        Vec3 eye = source.getEyePosition();
        Vec3 look = source.getLookAngle();
        AABB box = source.getBoundingBox().inflate(range);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : source.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != source && e.isAlive() && !e.isSpectator())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double dist = to.length();
            if (dist > range + e.getBbWidth() || dist < 1e-4) continue;
            if (to.normalize().dot(look) < minDot) continue;
            if (dist < bestDist) {
                bestDist = dist;
                best = e;
            }
        }
        return best;
    }

    /**
     * Cible d'un coup au corps à corps (coup de pied) : la plus proche entité qu'on touche vraiment, sans exiger de la
     * viser au centre. Deux façons d'être touchée : le rayon du regard traverse sa boîte (agrandie de 0,3), ou elle est
     * au contact devant soi (à plat : moins de {@code reach} blocs et dans les 60° de la direction du regard) quelle que
     * soit la hauteur visée : regarder sa tête de tout près suffit. Les murs ne sont pas traversés.
     */
    @Nullable
    public static LivingEntity melee(LivingEntity source, double range, double reach) {
        Vec3 eye = source.getEyePosition();
        Vec3 look = source.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0, look.z);
        boolean hasFlat = flat.lengthSqr() > 1e-4;
        if (hasFlat) flat = flat.normalize();
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity e : source.level().getEntitiesOfClass(LivingEntity.class, source.getBoundingBox().inflate(range + 1),
                e -> e != source && e.isAlive() && !e.isSpectator())) {
            AABB box = e.getBoundingBox();
            Vec3 center = box.getCenter();
            double dist = Math.sqrt(box.distanceToSqr(eye));
            boolean hit = dist <= range && box.inflate(0.3).clip(eye, eye.add(look.scale(range))).isPresent(); // comme le regard : pas de contrôle de mur
            if (!hit && hasFlat) {
                Vec3 to = new Vec3(center.x - source.getX(), 0, center.z - source.getZ());
                double flatDist = to.length() - e.getBbWidth() * 0.5 - source.getBbWidth() * 0.5;
                boolean level = box.maxY > source.getY() - 0.2 && box.minY < source.getY() + source.getBbHeight() + 0.2;
                if (level && flatDist <= reach && (to.lengthSqr() < 1e-4 || to.normalize().dot(flat) >= 0.5)
                        && source.level().clip(new net.minecraft.world.level.ClipContext(eye, center, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                net.minecraft.world.level.ClipContext.Fluid.NONE, source)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) hit = true; // au contact : pas à travers un mur
            }
            if (!hit) continue;
            if (dist < bestDist) {
                bestDist = dist;
                best = e;
            }
        }
        return best;
    }

    /** Toutes les entités vivantes dans un rayon, sauf la source. */
    public static List<LivingEntity> around(LivingEntity source, double radius) {
        return source.level().getEntitiesOfClass(LivingEntity.class, source.getBoundingBox().inflate(radius),
                e -> e != source && e.isAlive() && !e.isSpectator() && e.distanceTo(source) <= radius);
    }
}
