package com.evandouard.hxh.combat;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.effect.ModEffects;
import com.evandouard.hxh.nen.Targeting;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Combat au corps à corps, pour joueurs et mobs :
 * <ul>
 *     <li>combos : enchaîner les coups sur la même cible (+5 % par coup, 5e coup = coup final qui projette) ;</li>
 *     <li>coup de pied (appui court sur la touche Frappe) : petite recharge ;</li>
 *     <li>frappe chargée (maintien) : une barre monte et descend, relâcher au sommet = frappe parfaite,
 *         trop bas = frappe ratée ;</li>
 *     <li>peur : rien qu'en regardant une entité bien plus puissante (le loup chimère devant le Roi), ou quand elle
 *         déploie son aura (Ren, Ken) même sans la voir, on est ralenti et la vue se dézoome (panique) ; un mob
 *         terrifié recule.</li>
 * </ul>
 */
public final class Combat {
    public static final int COMBO_WINDOW_TICKS = 24;
    public static final int COMBO_MAX = 5;
    public static final int KICK_COOLDOWN_TICKS = 30;
    /** Maintien plus court que ça : c'est un coup de pied. */
    public static final int CHARGE_MIN_TICKS = 5;
    /** Durée d'un aller-retour de la barre de frappe chargée. */
    public static final int CHARGE_PERIOD_TICKS = 30;
    public static final float CHARGE_FAIL_BELOW = 0.3f;
    public static final float CHARGE_PERFECT_FROM = 0.85f;
    /** Écart de puissance (niveau Hunter + niveau de Nen) qui fait peur quand le plus fort déploie son aura (Ren, Ken). */
    public static final int FEAR_POWER_GAP = 25;
    /** Écart qui fait peur rien qu'à la vue (présence écrasante, aura au repos). */
    public static final int FEAR_PRESENCE_GAP = 40;
    /** Portée de la peur par l'aura déployée (pas besoin de voir), et par la seule présence (il faut la regarder). */
    public static final double FEAR_AURA_RANGE = 16, FEAR_PRESENCE_RANGE = 10;
    /** Écarts à partir desquels la peur s'aggrave (niveau II : on recule ; niveau III : quasi paralysé). */
    public static final int FEAR_STRONG_GAP = 60, FEAR_TERROR_GAP = 100;

    private record Combo(int targetId, int count, long lastTick) {}

    private static final Map<LivingEntity, Combo> COMBOS = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> KICK_READY = new WeakHashMap<>();
    private static final Map<LivingEntity, Long> CHARGE_START = new WeakHashMap<>();

    private Combat() {}

    // ---------- Combos ----------

    /**
     * Un coup au corps à corps vient de toucher : met à jour le combo et renvoie le multiplicateur de dégâts.
     * Le 5e coup est un coup final : recul supplémentaire, puis le combo repart de zéro.
     */
    public static float onMeleeHit(LivingEntity attacker, LivingEntity victim) {
        // Le coup de Minecraft (clic main vide) n'a plus d'animation : l'attaque basique est une capacité du menu.
        // Les mobs, eux, gardent leurs poings animés.
        if (!(attacker instanceof Player)) CombatAnimations.punch(attacker);
        long now = attacker.level().getGameTime();
        Combo previous = COMBOS.get(attacker);
        int count = previous != null && previous.targetId() == victim.getId() && now - previous.lastTick() <= COMBO_WINDOW_TICKS
                ? Math.min(previous.count() + 1, COMBO_MAX) : 1;
        float factor = 1f + 0.05f * (count - 1);
        if (count >= COMBO_MAX) {
            victim.knockback(1.2, attacker.getX() - victim.getX(), attacker.getZ() - victim.getZ());
            com.evandouard.hxh.network.Hud.callout(attacker, Component.translatable("message.hxh.combo_finisher"),
                    com.evandouard.hxh.network.Hud.RED, true);
            COMBOS.remove(attacker);
        } else {
            COMBOS.put(attacker, new Combo(victim.getId(), count, now));
            if (count >= 2) {
                com.evandouard.hxh.network.Hud.callout(attacker, Component.translatable("message.hxh.combo", count),
                        0xFFFFFFFF, false);
            }
        }
        return factor;
    }

    public static int comboCount(LivingEntity attacker) {
        Combo c = COMBOS.get(attacker);
        return c == null ? 0 : c.count();
    }

    // ---------- Coup de pied et frappe chargée ----------

    /** Projection d'un coup de pied ou d'une frappe chargée. */
    public enum Projection { NONE, LIGHT, HEAVY }

    /** Charge du coup : pas chargé (coup de pied), chargé hors de la meilleure zone, chargé dans la meilleure zone. */
    public enum Charge { NONE, GOOD, PERFECT }

    /** « Fort » : Force au moins égale au seuil de la config ({@code combat.strongFromStrength}). */
    public static boolean isStrong(LivingEntity attacker) {
        return attacker.hasData(ModAttachments.HUNTER)
                && HunterStats.get(attacker).level(Stat.STRENGTH) >= com.evandouard.hxh.HxHConfig.COMBAT_STRONG_FROM.get();
    }

    /**
     * Tableau des projections :
     * <pre>
     *                     pas fort   fort
     * pas chargé          aucune     légère
     * chargé (bon)        aucune     légère
     * chargé (parfait)    légère     grosse
     * </pre>
     */
    public static Projection projection(boolean strong, Charge charge) {
        if (charge == Charge.PERFECT) return strong ? Projection.HEAVY : Projection.LIGHT;
        return strong ? Projection.LIGHT : Projection.NONE;
    }

    /** Applique la projection : légère = petit recul, grosse = envol (un peu plus fort avec la Force). */
    private static void project(LivingEntity attacker, LivingEntity target, Projection projection) {
        project(attacker, target, projection, 0);
    }

    /** Part de la résistance au recul de la cible que le coup de pied ignore (0,6 : un boss à 0,9 n'en garde que 0,36). */
    public static final double KICK_RESIST_IGNORED = 0.6;

    /** Résistance au recul qui s'applique vraiment contre un coup de pied (une partie est ignorée). */
    public static double kickResist(LivingEntity target) {
        double resist = target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        return Math.max(0, Math.min(1, resist)) * (1.0 - KICK_RESIST_IGNORED);
    }

    private static void project(LivingEntity attacker, LivingEntity target, Projection projection, double ignored) {
        if (projection == Projection.NONE) return;
        double strength = attacker.hasData(ModAttachments.HUNTER) ? HunterStats.get(attacker).level(Stat.STRENGTH) : 0;
        double push = projection == Projection.HEAVY ? 2.0 + strength * 0.015 : 0.8;
        double vanilla = Math.max(0, Math.min(1, target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
        double effective = vanilla * (1.0 - ignored);
        // knockback() retire déjà la résistance complète : on compense pour n'appliquer que la part non ignorée
        if (vanilla < 1.0) push *= (1.0 - effective) / (1.0 - vanilla);
        target.knockback(push, attacker.getX() - target.getX(), attacker.getZ() - target.getZ());
        if (projection == Projection.HEAVY) {
            double lift = 0.35 * (1.0 - effective);
            if (lift > 0) target.setDeltaMovement(target.getDeltaMovement().add(0, lift, 0));
        }
        target.hurtMarked = true;
    }

    /** Poussée du coup de pied fort : très loin, dans la direction visée (à plat : à l'horizontale), un peu plus avec la Force. */
    public static final double KICK_FAR_BASE = 2.6, KICK_FAR_PER_STRENGTH = 0.02;

    /** Part de la course libre utilisable au Force 100 (toute), et tunnel minimal (blocs). Au contact : voir {@link Impacts#tunnelLength}. */
    public static final double TUNNEL_SHARE = 1.0, TUNNEL_MIN = 3.0;
    /** Au-delà de cette pente vers le bas (composante verticale du regard), un coup de pied fort ne creuse pas de tunnel. */
    public static final double KICK_TUNNEL_MAX_DOWN_AIM = -0.6;

    /**
     * Course libre théorique de la cible projetée (distance qu'elle parcourrait sans rien sur sa route), au niveau 100
     * de Force ; de plus en plus courte en dessous (rien au seuil « fort »). Au premier mur, elle traverse le quart de
     * ce qu'il lui reste de cette course ({@link Impacts#tunnelLength}).
     * À appeler juste après {@link #kickFar} (d'après la vitesse donnée à la cible).
     */
    public static double tunnelBudget(LivingEntity attacker, LivingEntity target) {
        double strength = attacker.hasData(ModAttachments.HUNTER) ? HunterStats.get(attacker).level(Stat.STRENGTH) : 0;
        double from = com.evandouard.hxh.HxHConfig.COMBAT_STRONG_FROM.get();
        double share = Math.max(0, Math.min(1, (strength - from) / Math.max(1, 100 - from)));
        return TUNNEL_SHARE * share * Impacts.freeFlightDistance(target.getDeltaMovement().length());
    }

    public static void kickFar(LivingEntity attacker, LivingEntity target) {
        double strength = attacker.hasData(ModAttachments.HUNTER) ? HunterStats.get(attacker).level(Stat.STRENGTH) : 0;
        double resist = kickResist(target); // le coup de pied ignore une partie de la résistance au recul
        double push = (KICK_FAR_BASE + strength * KICK_FAR_PER_STRENGTH) * Math.max(0.2, 1.0 - resist);
        // La cible part dans la direction visée : viser vers le bas l'enfonce, viser vers le haut l'envoie en l'air
        Vec3 aim = attacker.getLookAngle();
        if (aim.horizontalDistanceSqr() < 1e-4) {
            Vec3 away = target.position().subtract(attacker.position()).multiply(1, 0, 1);
            aim = away.lengthSqr() < 1e-4 ? new Vec3(0, aim.y, 0) : away.normalize().add(0, aim.y, 0).normalize();
        }
        double vertical = aim.y * push;
        if (aim.y > -0.2) vertical = Math.max(vertical, 0) + 0.25; // à plat : le petit saut habituel
        target.setDeltaMovement(aim.x * push, vertical, aim.z * push);
        target.hurtMarked = true;
    }

    private static float baseAttack(LivingEntity entity) {
        return (float) bareHandAttack(entity);
    }

    /**
     * Dégâts d'attaque à mains nues : l'attribut d'attaque sans les bonus de l'objet tenu en main (une hache ou une
     * épée ne renforce pas un coup de poing ou de pied), sauf pour les armes du mod (armes de Nen et autres).
     * Le reste compte : Force, effets, serments.
     */
    public static double bareHandAttack(LivingEntity entity) {
        AttributeInstance attack = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null) return 1;
        net.minecraft.world.item.ItemStack held = entity.getMainHandItem();
        if (held.isEmpty() || modWeapon(held)) return attack.getValue();
        java.util.Set<net.minecraft.resources.ResourceLocation> fromItem = new java.util.HashSet<>();
        held.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (attr.is(Attributes.ATTACK_DAMAGE)) fromItem.add(mod.id());
        });
        if (fromItem.isEmpty()) return attack.getValue();
        double base = attack.getBaseValue(), add = 0, mulBase = 0, mulTotal = 1;
        for (var mod : attack.getModifiers()) {
            if (fromItem.contains(mod.id())) continue;
            switch (mod.operation()) {
                case ADD_VALUE -> add += mod.amount();
                case ADD_MULTIPLIED_BASE -> mulBase += mod.amount();
                case ADD_MULTIPLIED_TOTAL -> mulTotal *= 1 + mod.amount();
            }
        }
        double v = base + add;
        v = v + v * mulBase;
        return attack.getAttribute().value().sanitizeValue(v * mulTotal);
    }

    /** Arme du mod (son objet est enregistré par HxH) : elle garde ses dégâts sur les coups physiques. */
    public static boolean modWeapon(net.minecraft.world.item.ItemStack stack) {
        return com.evandouard.hxh.HxHMod.MODID.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace());
    }

    /**
     * Après un coup physique (poing, pied, coup chargé) : l'arme en main repart de zéro, comme après un coup
     * d'épée. On ne peut plus enchaîner « Attaque basique » puis un coup d'épée chargé.
     */
    public static void resetHeldWeapon(LivingEntity entity) {
        if (entity instanceof Player p) p.resetAttackStrengthTicker();
    }

    private static DamageSource meleeSource(LivingEntity attacker) {
        return attacker instanceof Player p ? attacker.damageSources().playerAttack(p) : attacker.damageSources().mobAttack(attacker);
    }

    /** @return null si le coup de pied part, sinon la clé du refus */
    public static String kick(LivingEntity attacker) {
        long now = attacker.level().getGameTime();
        Long ready = KICK_READY.get(attacker);
        if (isStunned(attacker)) return "message.hxh.kick_cooldown";
        if (ready != null && now < ready) return "message.hxh.kick_cooldown";
        KICK_READY.put(attacker, now + KICK_COOLDOWN_TICKS);
        kickNow(attacker);
        return null;
    }

    /** Portée du pied ; le coup de pied dans le vide ne détruit plus aucun bloc (seule une cible projetée creuse sa route). */
    public static final float KICK_BLOCK_BOOST = 1.8f;
    public static final double KICK_BLOCK_REACH = 3.0;

    /** Un mob (ou joueur) à moins de ce nombre de blocs devant soi est touché par le kick, quelle que soit la hauteur visée. */
    public static final double KICK_CONTACT_REACH = 1.6;
    /** Incapacité de la cible touchée par un kick (ticks) : aucune technique, aucun coup de pied, plus d'objectif d'IA. */
    public static final int KICK_STUN_TICKS = 12;

    private static final Map<LivingEntity, Long> STUNNED_UNTIL = new WeakHashMap<>();

    /** Rend {@code e} incapable de lancer quoi que ce soit pendant {@code ticks} ticks (un mob perd aussi sa cible et son chemin). */
    public static void stun(LivingEntity e, int ticks) {
        STUNNED_UNTIL.merge(e, e.level().getGameTime() + ticks, Math::max);
        if (e instanceof net.minecraft.world.entity.Mob m) {
            m.getNavigation().stop();
            m.setTarget(null);
        }
    }

    public static boolean isStunned(LivingEntity e) {
        Long until = STUNNED_UNTIL.get(e);
        if (until == null) return false;
        if (e.level().getGameTime() >= until) {
            STUNNED_UNTIL.remove(e);
            return false;
        }
        return true;
    }

    /** Le coup de pied lui-même (la recharge est gérée par la technique « coup de pied »). @return la cible ou null */
    public static LivingEntity kickNow(LivingEntity attacker) {
        CombatAnimations.play(attacker, CombatAnim.KICK);
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                com.evandouard.hxh.sound.ModSounds.KICK_WHOOSH.get(), SoundSource.PLAYERS, 1f, 1f); // le souffle du coup, touché ou non
        LivingEntity target = Targeting.melee(attacker, 3.0, KICK_CONTACT_REACH); // touche aussi un mob au contact quand on regarde sa tête
        if (target == null) {
            // Coup dans le vide : raté et mal timé. Le pied part (pose + souffle de coup raté), la recharge est déjà
            // consommée, mais aucun plan de caméra, aucun impact, aucun bloc cassé.
            attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                    SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1f, 0.8f);
            return null;
        }
        // Le plan de caméra n'existe que si le pied touche vraiment quelqu'un (le coup reste droit devant)
        com.evandouard.hxh.fx.NenFx.kickCam(attacker);
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.8f);
        attacker.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                com.evandouard.hxh.sound.ModSounds.KICK_HIT.get(), SoundSource.PLAYERS, 1f, 1f); // l'impact, là où le pied touche
        stun(target, KICK_STUN_TICKS); // plus d'esquive ni de technique pendant le coup
        target.invulnerableTime = 0;
        target.hurt(meleeSource(attacker), baseAttack(attacker) * 0.7f + 1f);
        AreaScaling.baseSplash(attacker, target, baseAttack(attacker) * 0.7f + 1f, meleeSource(attacker));
        com.evandouard.hxh.fx.NenFx.impactOn(attacker, target, 1.2f, com.evandouard.hxh.fx.NenFx.WHITE);
        com.evandouard.hxh.fx.NenFx.strikeWave(attacker, target, 1.4f, com.evandouard.hxh.fx.NenFx.WHITE); // onde dans l'axe du regard
        if (isStrong(attacker)) {
            // Coup de pied fort : la cible part très loin et creuse les murs qu'elle percute
            Vec3 aim = attacker.getLookAngle(); // visée au moment du coup : la ligne de destruction reste droite
            Impacts.land(attacker, target, Impacts.tierOf(attacker).down(), () -> {
                kickFar(attacker, target);
                double budget = tunnelBudget(attacker, target);
                // visé vers le bas : le contact avec le sol est immédiat, donc « la course restante » serait énorme et le
                // tunnel descendrait à des dizaines de blocs. On s'en tient au cratère d'impact au sol.
                boolean downward = aim.y < KICK_TUNNEL_MAX_DOWN_AIM;
                if (!downward && budget * Impacts.TUNNEL_CROSS_SHARE >= TUNNEL_MIN) Impacts.watchKickTunnel(target, budget, Impacts.KICK_WATCH_TICKS * 2, aim);
                else Impacts.watchWallHits(target, Impacts.KICK_DIG_RADIUS, Impacts.KICK_DIGS, Impacts.KICK_WATCH_TICKS);
            });
            return target;
        }
        Projection proj = projection(false, Charge.NONE);
        Impacts.land(attacker, target, Impacts.tierOf(attacker).down(), () -> project(attacker, target, proj, KICK_RESIST_IGNORED));
        return target;
    }

    /** L'attaque basique frappe un peu plus fort qu'un poing normal (même recharge, plus de dégâts : de quoi la préférer). */
    public static final float BASIC_PUNCH_BONUS = 1.25f;

    /** Attaque basique : un poing (droit puis gauche) sur ce qui est devant. @return la cible ou null */
    public static LivingEntity basicPunch(LivingEntity attacker) {
        CombatAnim anim = CombatAnimations.punchAnyway(attacker);
        LivingEntity target = Targeting.inFront(attacker, 3.0, 0.8);
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                target != null ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.9f, 1.1f);
        if (target == null) return null;
        target.invulnerableTime = 0;
        target.hurt(meleeSource(attacker), baseAttack(attacker) * BASIC_PUNCH_BONUS);
        AreaScaling.baseSplash(attacker, target, baseAttack(attacker), meleeSource(attacker));
        com.evandouard.hxh.fx.NenFx.impactOn(attacker, target, 0.8f, com.evandouard.hxh.fx.NenFx.WHITE);
        Impacts.land(attacker, target, Impacts.tierOf(attacker).atMost(Impacts.Tier.MEDIUM),
                () -> target.knockback(0.3, attacker.getX() - target.getX(), attacker.getZ() - target.getZ()));
        return target;
    }

    /** Relâche une frappe chargée par la technique (la barre décide : ratée, chargée ou parfaite). */
    public static boolean releaseChargedTechnique(LivingEntity attacker) {
        Long start = endCharge(attacker);
        if (start == null) return false;
        chargedStrike(attacker, chargeValue(attacker.level().getGameTime() - start));
        return true;
    }

    /** Valeur de la barre (0 à 1) après {@code heldTicks} de maintien : elle monte puis redescend en boucle. */
    public static float chargeValue(long heldTicks) {
        float phase = (heldTicks % CHARGE_PERIOD_TICKS) / (float) CHARGE_PERIOD_TICKS;
        return phase < 0.5f ? phase * 2f : (1f - phase) * 2f;
    }

    public static void startStrike(LivingEntity attacker) {
        if (com.evandouard.hxh.hatsu.KiteSlots.locked(attacker)) { // arme de Crazy Slot : ni coup de pied ni frappe chargée, l'arme frappe
            return; // arme de Crazy Slot : plus de coup de base, la technique-arme se lance à la touche de technique
        }
        CHARGE_START.put(attacker, attacker.level().getGameTime());
        rootWhileCharging(attacker, true); // on ne bouge pas pendant qu'on arme la frappe
        CombatAnimations.play(attacker, CombatAnim.CHARGE); // le bras ne recule qu'après un appui « long »
    }

    private static final net.minecraft.resources.ResourceLocation ROOT_SPEED = com.evandouard.hxh.HxHMod.id("strike_root_speed");
    private static final net.minecraft.resources.ResourceLocation ROOT_JUMP = com.evandouard.hxh.HxHMod.id("strike_root_jump");

    /** Fin de l'armement (relâché ou annulé) : l'attaquant peut de nouveau bouger. */
    private static Long endCharge(LivingEntity attacker) {
        Long start = CHARGE_START.remove(attacker);
        if (start != null) rootWhileCharging(attacker, false);
        return start;
    }

    /** Fige sur place pendant l'armement : vitesse et saut à zéro (par les attributs, donc aussi côté client). */
    private static void rootWhileCharging(LivingEntity e, boolean on) {
        modifier(e.getAttribute(Attributes.MOVEMENT_SPEED), ROOT_SPEED, on);
        modifier(e.getAttribute(Attributes.JUMP_STRENGTH), ROOT_JUMP, on);
    }

    private static void modifier(AttributeInstance a, net.minecraft.resources.ResourceLocation id, boolean on) {
        if (a == null) return;
        a.removeModifier(id);
        if (on) a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, -1.0,
                net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Temps ralenti : la frappe en cours d'armement prend {@code ticks} de retard (la barre avance moins vite). */
    public static void delayCharge(LivingEntity attacker, long ticks) {
        CHARGE_START.computeIfPresent(attacker, (k, v) -> v + ticks);
    }

    /** Ticks de maintien de la frappe en cours d'armement, ou -1. */
    public static long heldTicks(LivingEntity attacker) {
        Long start = CHARGE_START.get(attacker);
        return start == null ? -1 : attacker.level().getGameTime() - start;
    }

    /** Touche Frappe maintenue (frappe en cours d'armement). */
    public static boolean isCharging(LivingEntity attacker) {
        return CHARGE_START.containsKey(attacker);
    }

    /** Touche relâchée : coup de pied si l'appui était court, sinon frappe chargée selon la barre. */
    public static void releaseStrike(LivingEntity attacker) {
        Long start = endCharge(attacker);
        if (start == null) return;
        long held = attacker.level().getGameTime() - start;
        if (held < CHARGE_MIN_TICKS) {
            String refusal = kick(attacker);
            if (refusal != null && attacker instanceof Player p) p.displayClientMessage(Component.translatable(refusal), true);
            return;
        }
        chargedStrike(attacker, chargeValue(held));
    }

    /**
     * Frappe chargée. Sous {@link #CHARGE_FAIL_BELOW} : ratée (on trébuche). Sinon dégâts × (1 + 2 × barre).
     * La projection suit {@link #projection} : à partir de {@link #CHARGE_PERFECT_FROM}, la frappe est parfaite.
     * @return les dégâts infligés (0 si ratée ou sans cible)
     */
    public static float chargedStrike(LivingEntity attacker, float value) {
        if (value < CHARGE_FAIL_BELOW) {
            CombatAnimations.play(attacker, CombatAnim.STOP);
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false, true));
            com.evandouard.hxh.network.Hud.callout(attacker, Component.translatable("message.hxh.strike_failed"), 0xFF9A9A9A, false);
            return 0f;
        }
        boolean perfect = value >= CHARGE_PERFECT_FROM;
        resetHeldWeapon(attacker); // l'arme en main repart de zéro au moment du coup
        CombatAnimations.play(attacker, CombatAnim.CHARGED_PUNCH);
        if (attacker instanceof Player p) {
            com.evandouard.hxh.network.Hud.callout(p, Component.translatable(perfect ? "message.hxh.strike_perfect" : "message.hxh.strike_good"),
                    perfect ? com.evandouard.hxh.network.Hud.GOLD : 0xFFFFFFFF, perfect);
        }
        attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                perfect ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 1f);
        LivingEntity target = Targeting.inFront(attacker, 3.5, 0.85);
        if (target == null) return 0f;
        float damage = baseAttack(attacker) * (1f + 2f * value);
        target.invulnerableTime = 0;
        target.hurt(meleeSource(attacker), damage);
        AreaScaling.baseSplash(attacker, target, damage, meleeSource(attacker));
        // Étoile d'impact : dorée et grosse pour une frappe parfaite, avec onde au sol
        com.evandouard.hxh.fx.NenFx.impactOn(attacker, target, perfect ? 2.4f : 1.6f,
                perfect ? com.evandouard.hxh.fx.NenFx.GOLD : com.evandouard.hxh.fx.NenFx.WHITE);
        // onde de choc manga, toujours dans l'axe du regard : plus grande et dorée si la frappe est parfaite
        com.evandouard.hxh.fx.NenFx.strikeWave(attacker, target, perfect ? 2.6f : 1.9f,
                perfect ? com.evandouard.hxh.fx.NenFx.GOLD : com.evandouard.hxh.fx.NenFx.WHITE);
        // Palier d'impact selon la Force (un de moins si la frappe n'est pas parfaite)
        Projection proj = projection(isStrong(attacker), perfect ? Charge.PERFECT : Charge.GOOD);
        Impacts.Tier tier = perfect ? Impacts.tierOf(attacker) : Impacts.tierOf(attacker).down();
        Impacts.land(attacker, target, tier, () -> project(attacker, target, proj), true); // destruction en cône, jamais sous l'attaquant
        return damage;
    }

    // ---------- Peur ----------

    /** Puissance globale d'une entité : niveau Hunter + niveau de Nen. */
    public static int power(LivingEntity e) {
        if (!e.hasData(ModAttachments.HUNTER)) return 0;
        HunterData d = HunterStats.get(e);
        return d.hunterLevel() + (d.nenUnlocked() ? d.nenLevel() : 0);
    }

    /** Chaque seconde (décalé d'une entité à l'autre) : vérifie si quelque chose de bien plus puissant fait peur. */
    public static void tickFear(LivingEntity entity) {
        if ((entity.tickCount + entity.getId()) % 20 == 0) applyFearIfThreatened(entity);
    }

    /**
     * Source de peur la plus écrasante autour de l'entité, et l'écart de puissance, ou null.
     * <ul>
     *     <li>présence : elle est à moins de 10 blocs, en vue, et on la regarde ; écart ≥ 40 ;</li>
     *     <li>aura déployée (Ren, Ken) : à moins de 16 blocs, même sans la voir ; écart ≥ 25.</li>
     * </ul>
     * En Zetsu ou en In, la présence est masquée : elle ne fait pas peur.
     */
    @org.jetbrains.annotations.Nullable
    public static Map.Entry<LivingEntity, Integer> fearSource(LivingEntity entity) {
        int mine = power(entity);
        LivingEntity best = null;
        int bestGap = 0;
        for (LivingEntity other : Targeting.around(entity, FEAR_AURA_RANGE)) {
            if (!other.hasData(ModAttachments.HUNTER)) continue;
            if (other instanceof Player p && p.isSpectator()) continue;
            HunterData d = HunterStats.get(other);
            NenMode mode = d.nenUnlocked() ? d.mode() : NenMode.NONE;
            if (mode == NenMode.ZETSU || mode == NenMode.IN) continue;
            int gap = power(other) - mine;
            boolean flaring = mode == NenMode.REN || mode == NenMode.KEN;
            boolean scary = flaring && gap >= FEAR_POWER_GAP
                    || gap >= FEAR_PRESENCE_GAP && entity.distanceTo(other) <= FEAR_PRESENCE_RANGE && isLookingAt(entity, other);
            if (scary && gap > bestGap) {
                best = other;
                bestGap = gap;
            }
        }
        return best == null ? null : Map.entry(best, bestGap);
    }

    /** L'entité regarde l'autre (dans un cône devant elle) et la voit (rien entre les deux). */
    public static boolean isLookingAt(LivingEntity viewer, LivingEntity target) {
        Vec3 look = viewer.getViewVector(1f).normalize();
        Vec3 to = target.getEyePosition().subtract(viewer.getEyePosition());
        double dist = to.length();
        if (dist < 1e-3) return true;
        return look.dot(to.scale(1 / dist)) > 0.6 && viewer.hasLineOfSight(target);
    }

    /** @return true si l'entité a peur (voir {@link #fearSource}) ; applique l'effet Peur, plus fort si l'écart est énorme */
    public static boolean applyFearIfThreatened(LivingEntity entity) {
        if (entity instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (entity instanceof com.evandouard.hxh.npc.NpcEntity) return false; // PNJ de quête : imperturbables
        if (entity instanceof com.evandouard.hxh.control.PlayerDoubleEntity) return false; // corps d'un joueur contrôlé : pas de peur
        if (com.evandouard.hxh.hatsu.Hatsu.fearImmune(entity)) return false; // Hisoka : sang-froid
        if (com.evandouard.hxh.hatsu.Specials.masterOf(entity) != null) { // sous contrôle : plus de peur (surtout pas de son maître)
            entity.removeEffect(ModEffects.FEAR);
            return false;
        }
        Map.Entry<LivingEntity, Integer> source = fearSource(entity);
        if (source == null) return false;
        int gap = source.getValue();
        int amplifier = gap >= FEAR_TERROR_GAP ? 2 : gap >= FEAR_STRONG_GAP ? 1 : 0;
        boolean onset = !entity.hasEffect(ModEffects.FEAR);
        entity.addEffect(new MobEffectInstance(ModEffects.FEAR, 60, amplifier, false, false, true));
        LivingEntity scary = source.getKey();
        if (onset && entity instanceof net.minecraft.server.level.ServerPlayer player) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.hxh.fear." + amplifier, scary.getDisplayName()).withStyle(net.minecraft.ChatFormatting.DARK_PURPLE), true);
        }
        // Visible de tous : goutte de sueur et tremblements au-dessus de la tête (renvoyée chaque seconde)
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel lv)
            com.evandouard.hxh.fx.NenFx.sprite(lv, com.evandouard.hxh.fx.NenFx.Sprite.FEAR, entity, entity.position(), amplifier + 1, 0xFF8AC8FF, 24);
        // Un mob qui a peur n'ose plus attaquer ; terrifié, il recule (mobs ordinaires compris)
        if (entity instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == scary
                && (amplifier >= 1 || mob.getRandom().nextInt(3) > 0)) mob.setTarget(null);
        if (amplifier >= 1 && entity instanceof net.minecraft.world.entity.PathfinderMob mob) {
            Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(mob, 10, 5, scary.position());
            if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
        }
        return true;
    }
}
