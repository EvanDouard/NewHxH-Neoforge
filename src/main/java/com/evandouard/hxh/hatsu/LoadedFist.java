package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.fx.NenFx;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Poing chargé (Poing électrique de Killua) : la technique charge la main ; le prochain coup porté (poing, pied ou
 * coup de mob) décharge l'électricité au point d'impact : paralysie, petite image d'impact et crépitement. La charge
 * s'éteint d'elle-même au bout de {@link #TICKS} si rien n'est frappé.
 * <p>
 * TODO son : un vrai son de taser / décharge électrique (pour l'instant : tonnerre et impact de foudre vanilla).
 */
public final class LoadedFist {
    private LoadedFist() {}

    public static final String UNTIL = "hxh_loaded_fist_until";
    /** La charge tient 10 s. */
    public static final int TICKS = 200;
    /** Paralysie de la cible touchée (2 s) et dégâts de la décharge. */
    public static final int PARALYSIS_TICKS = 40;
    public static final float DISCHARGE_DAMAGE = 6f;

    /** Charge la main de {@code entity} : elle se voit (orbe néon dans la main) jusqu'au coup. */
    public static void load(LivingEntity entity, int color) {
        entity.getPersistentData().putLong(UNTIL, entity.level().getGameTime() + TICKS);
        NenFx.clear(entity); // pas de double orbe si on recharge
        NenFx.chargeOrb(entity, color, TICKS, false);
        NenFx.crackle(entity, color, 20);
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    public static boolean isLoaded(LivingEntity entity) {
        return entity.getPersistentData().getLong(UNTIL) > entity.level().getGameTime();
    }

    /** Décharge l'électricité de {@code attacker} dans {@code victim}. @return false si le poing n'était pas chargé. */
    public static boolean discharge(LivingEntity attacker, LivingEntity victim) {
        if (!isLoaded(attacker) || attacker.level().isClientSide()) return false;
        attacker.getPersistentData().remove(UNTIL);
        NenFx.clear(attacker); // l'orbe de la main part avec le coup
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PARALYSIS_TICKS, 4), attacker);
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, PARALYSIS_TICKS, 1), attacker);
        NenFx.impactFrame(attacker, victim, 4);
        NenFx.impactOn(attacker, victim, 1.2f, Characters.NEON_BLUE);
        NenFx.crackle(victim, Characters.NEON_BLUE, PARALYSIS_TICKS);
        NenFx.shockwave(victim, 1.6f, Characters.NEON_BLUE);
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.PLAYERS, 0.9f, 1.6f);
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS, 0.5f, 2f);
        return true;
    }

    public static void registerEvents(IEventBus bus) {
        bus.addListener(LivingDamageEvent.Post.class, e -> {
            if (e.getEntity().level().isClientSide() || e.getNewDamage() <= 0f) return;
            if (e.getSource().getDirectEntity() instanceof LivingEntity attacker && attacker == e.getSource().getEntity()
                    && attacker != e.getEntity()) {
                if (discharge(attacker, e.getEntity())) {
                    // la décharge elle-même blesse un peu (sans reboucler : la charge est déjà consommée)
                    e.getEntity().hurt(attacker.damageSources().magic(), DISCHARGE_DAMAGE);
                }
            }
        });
    }
}
