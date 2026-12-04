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
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 4, false, false, true), caster);
            p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 3, false, false, true), caster);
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

    /** Zone qui ralentit cette entité (bulle ouverte, dans le rayon, ni lanceur ni ses projectiles), ou null. */
    private static Zone slowingZone(Entity entity) {
        if (ZONES.isEmpty() || entity instanceof Player || entity.level().isClientSide()) return null;
        long now = entity.level().getGameTime();
        for (Zone z : ZONES) {
            if (z.end <= now || !z.dimension.equals(entity.level().dimension())) continue;
            if (entity.getUUID().equals(z.owner)) continue;
            if (entity instanceof Projectile pr && pr.getOwner() != null && pr.getOwner().getUUID().equals(z.owner)) continue;
            if (entity.position().distanceToSqr(z.center) > z.radiusSq) continue;
            if (entity instanceof LivingEntity le && Techniques.inGodspeed(le)) continue;
            return z;
        }
        return null;
    }

    private static final String SAVED_V = "hxh_slow_v", SAVED_GRAVITY = "hxh_slow_nograv";
    private static final java.util.Map<UUID, Double> DEBT = new java.util.HashMap<>();

    /**
     * Un projectile ne saute pas son tick (le client le ferait avancer à pleine vitesse tout seul) : sa vitesse est
     * divisée par la période, sans gravité, et rendue intacte en sortant de la bulle.
     */
    private static void slowProjectile(Projectile p) {
        Zone z = slowingZone(p);
        var data = p.getPersistentData();
        if (z == null) {
            if (data.contains(SAVED_V)) { // sorti de la bulle (ou bulle finie) : vitesse et gravité d'origine
                var v = data.getList(SAVED_V, 6);
                p.setDeltaMovement(v.getDouble(0), v.getDouble(1), v.getDouble(2));
                p.setNoGravity(data.getBoolean(SAVED_GRAVITY));
                data.remove(SAVED_V);
                data.remove(SAVED_GRAVITY);
                p.hurtMarked = true;
            }
            return;
        }
        if (!data.contains(SAVED_V)) {
            Vec3 v = p.getDeltaMovement();
            var list = new net.minecraft.nbt.ListTag();
            list.add(net.minecraft.nbt.DoubleTag.valueOf(v.x));
            list.add(net.minecraft.nbt.DoubleTag.valueOf(v.y));
            list.add(net.minecraft.nbt.DoubleTag.valueOf(v.z));
            data.put(SAVED_V, list);
            data.putBoolean(SAVED_GRAVITY, p.isNoGravity());
            p.setNoGravity(true);
            p.setDeltaMovement(v.scale(1.0 / z.period));
            p.hurtMarked = true;
        } else if (p.getDeltaMovement().lengthSqr() < 1e-8) {
            data.remove(SAVED_V); // planté : plus rien à ralentir
        }
    }

    /** Étire les temps de recharge et la charge en cours de ceux qui sont dans la bulle (ils avancent {@code period} fois moins vite). */
    private static void stretchTimers(ServerLevel level, Zone z, LivingEntity victim) {
        double debt = DEBT.merge(victim.getUUID(), 1.0 - 1.0 / z.period, Double::sum);
        long shift = (long) debt;
        if (shift <= 0) return;
        DEBT.put(victim.getUUID(), debt - shift);
        var data = com.evandouard.hxh.stats.HunterStats.get(victim);
        long now = level.getGameTime();
        for (String id : Techniques.all().keySet()) if (data.readyAt(id) > now) data.setReadyAt(id, data.readyAt(id) + shift);
        HeldStrike.delay(victim, shift);
        com.evandouard.hxh.combat.Combat.delayCharge(victim, shift);
    }

    public static void registerEvents(IEventBus bus) {
        bus.addListener(EntityTickEvent.Pre.class, e -> {
            if (e.getEntity() instanceof Projectile p) {
                if (!p.level().isClientSide()) slowProjectile(p);
                return; // jamais de tick sauté : le client avance seul, d'où la vitesse réduite
            }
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
                if (owner == null || !owner.isAlive()) { it.remove(); continue; }
                // la bulle reste là où elle s'est ouverte (la sphère visible ne bouge pas non plus)
                double r = Math.sqrt(z.radiusSq);
                for (LivingEntity v : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(z.center, z.center).inflate(r),
                        x -> x != owner && x.position().distanceToSqr(z.center) <= z.radiusSq && !Techniques.inGodspeed(x))) {
                    stretchTimers(level, z, v);
                    if (level.getGameTime() % 10 == 0)
                        v.addEffect(new MobEffectInstance(com.evandouard.hxh.effect.ModEffects.TIME_SLOWED, 14, 0, false, true, true), owner);
                }
            }
        });
    }
}
