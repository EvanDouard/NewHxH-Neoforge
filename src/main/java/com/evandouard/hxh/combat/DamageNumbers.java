package com.evandouard.hxh.combat;

import com.evandouard.hxh.network.DamageNumberPayload;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/**
 * Chiffres flottants : « -10 » en rouge quand une entité prend des dégâts, « +1 » en vert quand elle se soigne.
 * Le serveur envoie l'info aux joueurs qui voient l'entité ; le client les affiche au-dessus d'elle.
 */
public final class DamageNumbers {
    private DamageNumbers() {}

    /** Au-delà, ce n'est pas un coup mais un /kill ou le vide : pas de chiffre. */
    static final float MAX_SHOWN = 100000f;

    public static void send(LivingEntity entity, float amount, boolean heal) {
        if (entity.level().isClientSide() || amount < 0.05f || amount > MAX_SHOWN) return;
        com.evandouard.hxh.network.HxHNetwork.sendToTrackingAndSelf(entity, new DamageNumberPayload(entity.getId(), amount, heal, 0f, 0f, 0f));
    }

    /** Dégâts reçus : part physique (rouge), part du Nen (bleu), et ce que la défense a encaissé. */
    public static void sendHit(LivingEntity entity, float physical, float nen, float blocked) {
        sendHit(entity, physical, nen, blocked, 0f);
    }

    /** Idem, avec la part due à un passif (rose), déjà retirée de la part physique. */
    public static void sendHit(LivingEntity entity, float physical, float nen, float blocked, float passive) {
        float total = physical + nen + passive;
        if (entity.level().isClientSide() || total < 0.05f && blocked < 0.5f || total > MAX_SHOWN) return;
        com.evandouard.hxh.network.HxHNetwork.sendToTrackingAndSelf(entity,
                new DamageNumberPayload(entity.getId(), physical, false, nen, blocked, passive));
    }

    /** Dégâts en plus apportés par un passif sur le prochain coup reçu par la cible (affichés en rose). */
    private static final java.util.Map<LivingEntity, Float> PASSIVE = new java.util.WeakHashMap<>();

    public static void notePassive(LivingEntity target, float amount) {
        if (amount > 0f) PASSIVE.merge(target, amount, Float::sum);
    }

    /** Retire et rend la part de passif notée pour cette cible (0 s'il n'y en a pas). */
    public static float takePassive(LivingEntity target) {
        Float v = PASSIVE.remove(target);
        return v == null ? 0f : v;
    }

    /** « -10 », « -2.5 », « +1 » : entier au-dessus de 10, sinon une décimale (sans « .0 »). */
    public static String format(float amount, boolean heal) {
        String sign = heal ? "+" : "-";
        if (amount >= 10) return sign + Math.round(amount);
        float rounded = Math.round(amount * 10) / 10f;
        String n = rounded == (int) rounded ? Integer.toString((int) rounded) : String.format(Locale.ROOT, "%.1f", rounded);
        return sign + n;
    }
}
