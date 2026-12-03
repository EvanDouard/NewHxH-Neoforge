package com.evandouard.hxh.hatsu;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Vrai ralentissement du temps (Faster ! Faster ! de Killua) : dans la bulle qui suit le lanceur, tout ce qui n'est pas
 * un joueur ne « tique » qu'une fois sur {@code period} — mobs (avec ou sans Nen), entités personnalisées, flèches et
 * autres projectiles, objets. Leurs effets, leurs temps de recharge et leurs trajectoires avancent donc au ralenti.
 * Les joueurs, dont le serveur ne peut pas sauter le tick, sont freinés par Lenteur et Fatigue.
 * Le lanceur et ses propres projectiles ne sont pas touchés.
 */
public final class TimeSlow {
    /** Une bulle de temps ralenti. */
    private static final class Zone {
        final UUID owner;
        final ResourceKey<Level> dimension;
        final long end;
        final double radiusSq;
        final int period;
        Vec3 center;

        Zone(UUID owner, ResourceKey<Level> dimension, long end, double radius, int period, Vec3 center) {
            this.owner = owner;
            this.dimension = dimension;
            this.end = end;
            this.radiusSq = radius * radius;
            this.period = period;
            this.center = center;
        }
    }

    private static final List<Zone> ZONES = new ArrayList<>();

    private TimeSlow() {}

    /** Ouvre une bulle autour de {@code caster} pour {@code ticks} ticks ; l'entité ne tique qu'une fois sur {@code period}. */
    public static void start(LivingEntity caster, double radius, int ticks, int period) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        ZONES.removeIf(z -> z.owner.equals(caster.getUUID()));
        ZONES.add(new Zone(caster.getUUID(), level.dimension(), level.getGameTime() + ticks, radius, period, caster.position()));
        // les joueurs pris dedans : freinés (le serveur ne peut pas sauter leur tick)
        for (Player p : level.getEntitiesOfClass(Player.class, caster.getBoundingBox().inflate(radius), x -> x != caster)) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 2, false, false, true), caster);
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 2, false, false, true), caster);
        }
    }

    /** Une bulle de ce lanceur est ouverte. */
    public static boolean active(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel level)) return false;
        for (Zone z : ZONES) if (z.owner.equals(caster.getUUID()) && z.end > level.getGameTime()) return true;
        return false;
    }

    /** Ticks restants de la bulle de ce lanceur (0 sans bulle). */
    public static int ticksLeft(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel level)) return 0;
        for (Zone z : ZONES) if (z.owner.equals(caster.getUUID())) return (int) Math.max(0, z.end - level.getGameTime());
        return 0;
    }

    /** Cette entité doit-elle sauter son tick ce tour-ci ? (décision pure, testable) */
    public static boolean skipsTick(Entity entity) {
        if (ZONES.isEmpty() || entity instanceof Player || entity.level().isClientSide()) return false;
        long now = entity.level().getGameTime();
        for (Zone z : ZONES) {
            if (z.end <= now || !z.dimension.equals(entity.level().dimension())) continue;
            if (entity.getUUID().equals(z.owner)) continue;
            if (entity instanceof Projectile pr && pr.getOwner() != null && pr.getOwner().getUUID().equals(z.owner)) continue;
            if (entity.position().distanceToSqr(z.center) > z.radiusSq) continue;
            if (entity instanceof LivingEntity le && Techniques.inGodspeed(le)) continue; // un autre Godspeed suit le rythme
            if ((now + entity.getId()) % z.period != 0) return true;
        }
        return false;
    }

    public static void registerEvents(IEventBus bus) {
        bus.addListener(EntityTickEvent.Pre.class, e -> {
            if (skipsTick(e.getEntity())) e.setCanceled(true);
        });
        bus.addListener(ServerTickEvent.Post.class, e -> {
            if (ZONES.isEmpty()) return;
            for (Iterator<Zone> it = ZONES.iterator(); it.hasNext(); ) {
                Zone z = it.next();
                ServerLevel level = e.getServer().getLevel(z.dimension);
                if (level == null || z.end <= level.getGameTime()) {
                    it.remove();
                    continue;
                }
                Entity owner = level.getEntity(z.owner);
                if (owner == null || !owner.isAlive()) it.remove();
                else z.center = owner.position();
            }
        });
    }
}
