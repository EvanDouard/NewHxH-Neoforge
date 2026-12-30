package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.nen.Targeting;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.evandouard.hxh.data.NenType.EMITTER;
import static com.evandouard.hxh.data.NenType.ENHANCER;
import static com.evandouard.hxh.data.NenType.MANIPULATOR;
import static com.evandouard.hxh.data.NenType.SPECIALIST;
import static com.evandouard.hxh.data.NenType.TRANSMUTER;
import static com.evandouard.hxh.hatsu.Techniques.register;

/**
 * Techniques de la fiche d'Evan (cartes personnages du Trello, mise à jour du 20 nov) qui n'étaient pas encore dans
 * le jeu : Chaîne du jugement, Marionnette de Pitou, mains de Kannon et prières de Netero, Lance et Monture du dragon
 * de Zeno, Prison de fumée de Morel, Métamorphose de Meruem, techniques de Pouf et formes de Youpi.
 * Les valeurs marquées « ? » dans la fiche sont proposées ici (à corriger par Evan).
 */
public final class FicheTechniques {
    private FicheTechniques() {}

    static HunterData data(LivingEntity e) {
        return HunterStats.get(e);
    }

    private static MobEffectInstance fx(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int ticks, int amp) {
        return new MobEffectInstance(e, ticks, amp, false, false, true);
    }

    private static void say(LivingEntity caster, String key, Object... args) {
        if (caster instanceof Player p) p.displayClientMessage(Component.translatable(key, args), true);
    }

    // =====================================================================
    // Kurapika — Chaîne du jugement
    // =====================================================================
    /** Fin de la règle imposée par la Chaîne du jugement (temps de jeu) et lanceur. */
    public static final String JUDGED_UNTIL = "hxh_judged_until", JUDGED_BY = "hxh_judged_by";
    /** Vie maximale (fraction) sous laquelle la cible peut recevoir la Chaîne du jugement. */
    public static final float JUDGMENT_HEALTH = 0.2f;
    /** Durée (ticks) du raccourci « appuie encore pour le jugement » après Chain Jail : 4 s. */
    public static final int JUDGMENT_SHORTCUT_TICKS = 80;
    private static final String JUDGMENT_SHORTCUT = "hxh_judgment_shortcut";

    /**
     * Chain Jail vient de saisir {@code target} : si elle est à {@link #JUDGMENT_HEALTH} ou moins, la touche de
     * technique lance la Chaîne du jugement pendant 4 s (message pour le joueur).
     * @return vrai si le raccourci est ouvert
     */
    public static boolean offerJudgmentShortcut(LivingEntity owner, LivingEntity target) {
        if (target.getHealth() > target.getMaxHealth() * JUDGMENT_HEALTH) return false;
        if (!com.evandouard.hxh.org.Organizations.belongs(target, "ryodan")) return false;
        if (!Hatsu.techniqueIds(data(owner)).contains(KURAPIKA_JUDGMENT.id())) return false;
        owner.getPersistentData().putLong(JUDGMENT_SHORTCUT, owner.level().getGameTime() + JUDGMENT_SHORTCUT_TICKS);
        if (owner instanceof Player p) {
            p.displayClientMessage(Component.translatable("message.hxh.judgment_shortcut",
                    Component.keybind("key.hxh.cast")), true);
        }
        return true;
    }

    public static boolean judgmentShortcutOpen(LivingEntity owner) {
        return owner.getPersistentData().getLong(JUDGMENT_SHORTCUT) > owner.level().getGameTime()
                && Techniques.KURAPIKA_CHAIN_JAIL.isOn(data(owner));
    }

    /** Si le raccourci est ouvert, le referme et renvoie vrai : la touche doit lancer la Chaîne du jugement. */
    public static boolean consumeJudgmentShortcut(LivingEntity owner) {
        boolean open = judgmentShortcutOpen(owner);
        owner.getPersistentData().remove(JUDGMENT_SHORTCUT);
        return open;
    }

    /**
     * Chaîne du jugement : sur une cible à 20 % de vie ou moins, la chaîne se plante dans son cœur et lui impose une
     * règle mortelle pendant 60 s — si elle frappe ou lance une technique, la chaîne l'écrase.
     */
    public static final Technique KURAPIKA_JUDGMENT = register(new Technique("kurapika_judgment_chain", NenType.CONJURER, 60, 1200) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.judgment", 8, Math.round(JUDGMENT_HEALTH * 100));
        }

        @Override
        public double aiRange() {
            return 8;
        }

        /** La chaîne du jugement ne se plante que sur une cible déjà tenue : Chain Jail doit être en cours. */
        @Override
        public String entityRefusal(LivingEntity caster) {
            return Techniques.KURAPIKA_CHAIN_JAIL.isOn(data(caster)) ? null : "message.hxh.needs_chain_jail";
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 8, 0.92);
            if (t == null) return false;
            // la Chaîne du jugement ne vise que la Brigade fantôme
            if (!com.evandouard.hxh.org.Organizations.belongs(t, "ryodan")) {
                say(caster, "message.hxh.judgment_only_ryodan");
                return false;
            }
            if (t.getHealth() > t.getMaxHealth() * JUDGMENT_HEALTH) {
                NenFx.chain(caster, t, t.getBoundingBox().getCenter(), 0xFFB9C6D9, 22, NenFx.CHAIN_JUDGMENT); // la lame rebondit

                say(caster, "message.hxh.judgment_too_healthy", Math.round(JUDGMENT_HEALTH * 100));
                return false;
            }
            t.getPersistentData().putLong(JUDGED_UNTIL, caster.level().getGameTime() + Math.round(1200 * power));
            t.getPersistentData().putUUID(JUDGED_BY, caster.getUUID());
            // la lame se plante dans le cœur ; l'anneau de chaîne y reste toute la durée du jugement
            NenFx.chain(caster, t, t.getBoundingBox().getCenter(), 0xFFB9C6D9, Math.round(1200 * power), NenFx.CHAIN_JUDGMENT);
            NenFx.impactOn(caster, t, 1.0f, 0xFFB9C6D9);
            t.addEffect(fx(MobEffects.GLOWING, Math.round(1200 * power), 0), caster);
            if (t instanceof Player p) p.displayClientMessage(Component.translatable("message.hxh.judgment_rule"), false);
            Kinds.sound(t, SoundEvents.CHAIN_PLACE);
            return true;
        }
    }).requiresNenLevel(40);

    /** La cible jugée vient de frapper ou de lancer une technique : la chaîne se referme sur son cœur. */
    public static boolean breaksJudgment(LivingEntity judged) {
        var tag = judged.getPersistentData();
        if (!tag.contains(JUDGED_UNTIL)) return false;
        if (tag.getLong(JUDGED_UNTIL) < judged.level().getGameTime()) {
            tag.remove(JUDGED_UNTIL);
            tag.remove(JUDGED_BY);
            return false;
        }
        tag.remove(JUDGED_UNTIL);
        tag.remove(JUDGED_BY);
        NenFx.flare(judged, 1.2f, 0xFFB9C6D9);
        judged.invulnerableTime = 0;
        judged.hurt(judged.damageSources().magic(), Float.MAX_VALUE);
        if (judged.isAlive()) judged.kill(); // la règle est absolue
        return true;
    }

    // =====================================================================
    // Neferpitou — Marionnette (Puppeteering)
    // =====================================================================
    /** Dernier mob tué par Pitou : type, position et instant (pour la Marionnette). */
    public static final String LAST_KILL_TYPE = "hxh_last_kill_type", LAST_KILL_AT = "hxh_last_kill_at",
            LAST_KILL_GEAR = "hxh_last_kill_gear", LAST_KILL_X = "hxh_last_kill_x", LAST_KILL_Y = "hxh_last_kill_y", LAST_KILL_Z = "hxh_last_kill_z";
    /** Délai pendant lequel le cadavre peut encore être manipulé (ticks). */
    public static final int PUPPET_WINDOW = 400;

    /** Appelé quand une entité en tue une autre : retient le cadavre pour la Marionnette de Pitou. */
    public static void onKill(LivingEntity killer, LivingEntity dead) {
        if (dead instanceof Player || !(dead instanceof Mob)) return;
        // une marionnette déjà relevée une fois ne se relève plus : on ne peut pas boucler tuer / relever
        if (dead.getPersistentData().getBoolean(PUPPET)) {
            killer.getPersistentData().remove(LAST_KILL_TYPE);
            return;
        }
        var tag = killer.getPersistentData();
        // l'équipement (arme, armure) du mort : il reviendra avec
        var gear = new net.minecraft.nbt.CompoundTag();
        for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            var st = dead.getItemBySlot(slot);
            if (!st.isEmpty()) gear.put(slot.getName(), st.save(dead.registryAccess()));
        }
        tag.put(LAST_KILL_GEAR, gear);
        tag.putString(LAST_KILL_TYPE, net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType()).toString());
        tag.putLong(LAST_KILL_AT, killer.level().getGameTime());
        tag.putDouble(LAST_KILL_X, dead.getX());
        tag.putDouble(LAST_KILL_Y, dead.getY());
        tag.putDouble(LAST_KILL_Z, dead.getZ());
    }

    /**
     * Marionnette : Pitou relève le dernier ennemi qu'il vient de tuer (20 s au plus tôt) et le fait combattre pour
     * lui pendant 30 s, fils d'aura visibles. Sans cadavre récent, rien ne se relève.
     */
    public static final Technique PITOU_PUPPETEERING = register(new Technique("pitou_puppeteering", SPECIALIST, 45, 800) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.puppet", PUPPET_WINDOW / 20);
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            var tag = caster.getPersistentData();
            if (!tag.contains(LAST_KILL_TYPE) || level.getGameTime() - tag.getLong(LAST_KILL_AT) > PUPPET_WINDOW) {
                say(caster, "message.hxh.puppet_no_corpse");
                return false;
            }
            var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                    net.minecraft.resources.ResourceLocation.parse(tag.getString(LAST_KILL_TYPE)));
            var e = type.create(level);
            if (!(e instanceof Mob puppet)) return false;
            puppet.moveTo(tag.getDouble(LAST_KILL_X), tag.getDouble(LAST_KILL_Y), tag.getDouble(LAST_KILL_Z), caster.getYRot(), 0);
            puppet.setPersistenceRequired();
            puppet.getPersistentData().putBoolean(PUPPET, true);
            // il revient avec son arme et son armure
            var gear = tag.getCompound(LAST_KILL_GEAR);
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                if (!gear.contains(slot.getName())) continue;
                net.minecraft.world.item.ItemStack.parse(level.registryAccess(), gear.get(slot.getName()))
                        .ifPresent(st -> puppet.setItemSlot(slot, st));
                puppet.setDropChance(slot, 0f);
            }
            level.addFreshEntity(puppet);
            // contrôle sans limite de durée, 5 marionnettes au plus (la 6e défait la 1re), comme les aiguilles d'Illumi
            if (!com.evandouard.hxh.control.ControlNeedles.plant(caster, puppet, PUPPETS_LIST, PUPPETS_MAX)) {
                puppet.discard();
                return false;
            }
            tag.remove(LAST_KILL_TYPE);
            // marionnette lisible même sur un petit mob (taille minimale), et aura d'éclairs pour la distinguer de Terpsichora
            NenFx.puppetStrings(puppet, NenFx.SPECIALIST, 36000, 1.0f);
            NenFx.crackle(puppet, NenFx.SPECIALIST, 36000);
            NenFx.flare(puppet, 1.0f, NenFx.SPECIALIST);
            Kinds.sound(puppet, SoundEvents.ZOMBIE_VILLAGER_CONVERTED);
            return true;
        }
    }).requiresNenLevel(20);

    /** Marionnette de Pitou : se défait (disparaît) quand le contrôle prend fin. */
    public static final String PUPPET = "hxh_pitou_puppet";
    /** Marionnettes tenues par Pitou : sans limite de durée, 5 au plus. */
    public static final String PUPPETS_LIST = "hxh_puppets";
    public static final int PUPPETS_MAX = 5;

    // =====================================================================
    // Netero — Prière et attaque, mains de Kannon, Prière rapide
    // =====================================================================
    private static void kannonAppears(LivingEntity caster, String action) {
        if (caster.level() instanceof ServerLevel level) Netero.kannon(level, caster, 12f, 0xF0FFFFFF, 30, action);
    }

    /** Temps ralenti : rayon (blocs) et durée avant que la main ne frappe (ticks). */
    public static final float TIME_SLOW_RADIUS = 16;
    public static final int SLOW_STRIKE = 34;

    /** Vitesse (statistique) à partir de laquelle Netero doit ralentir le temps pour suivre sa cible. */
    public static final int FAST_TARGET_SPEED = 90;

    /**
     * Prière et attaque : la prière et la frappe de la statue en un seul geste, trop vite pour être vus. Une main de
     * Kannon au hasard frappe la cible devant Netero ; contre une cible très rapide (Vitesse ≥ 90), le temps se fige
     * autour de lui (tout ralentit) avant le coup.
     */
    public static final Technique NETERO_PRAY_STRIKE = register(new Technique("netero_pray_strike", ENHANCER, 30, 200) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "12.0");
        }

        @Override
        public double aiRange() {
            return 12;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 12, 0.85);
            NenFx.impact(caster, caster.getEyePosition().add(caster.getLookAngle().scale(0.5)).add(0, -0.4, 0), 0.8f, NenFx.WHITE);
            boolean fast = t != null && data(t).level(com.evandouard.hxh.data.Stat.SPEED) >= FAST_TARGET_SPEED;
            // trop vite pour être vu : la statue frappe presque aussitôt ; contre une cible très rapide, la scène
            // passe au ralenti et l'on voit la statue apparaître, puis sa main descendre
            // statue visible seulement si l'adversaire est assez rapide pour la voir ; sinon le coup part sans elle
            if (fast && caster.level() instanceof ServerLevel level)
                Netero.kannon(level, caster, 12f, 0xF0FFFFFF, SLOW_STRIKE + 20, "strike", SLOW_STRIKE - 6);
            if (t == null) return false;
            if (fast) {
                // le temps ralentit autour de Netero : tout ce qui l'entoure se traîne, lui ne bouge plus
                NenFx.timeSlow(caster, TIME_SLOW_RADIUS, SLOW_STRIKE + 6);
                for (LivingEntity e : Kinds.enemiesAround(caster, caster.position(), TIME_SLOW_RADIUS)) {
                    e.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, SLOW_STRIKE + 6, 6), caster);
                    e.addEffect(fx(MobEffects.DIG_SLOWDOWN, SLOW_STRIKE + 6, 3), caster);
                    e.addEffect(fx(MobEffects.JUMP, SLOW_STRIKE + 6, 128), caster); // plus de saut
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.2));
                    e.hurtMarked = true;
                }
                caster.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, SLOW_STRIKE, 9), caster);
            }
            float dmg = 22f * power;
            NenTasks.later(fast ? SLOW_STRIKE : 4, () -> {
                if (!t.isAlive()) return;
                Kinds.hurt(caster, t, dmg);
                t.knockback(2.2 * power, caster.getX() - t.getX(), caster.getZ() - t.getZ());
                NenFx.impactOn(caster, t, 2.2f, NenFx.GOLD);
                NenFx.impactFrame(caster, t, 8);
            });
            Kinds.sound(caster, SoundEvents.BELL_BLOCK);
            return true;
        }
    }).requiresNenLevel(70);

    /** Première main : une main géante frappe instantanément la cible. Gros dégâts, recharge courte. */
    public static final Technique NETERO_FIRST_HAND = register(new Technique("netero_first_hand", ENHANCER, 30, 80) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "10.0");
        }

        @Override
        public double aiRange() {
            return 10;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 10, 0.9);
            kannonAppears(caster, "strike");
            if (t == null) return false;
            // le coup part avec la main de la statue (geste déclenché 8 ticks après son apparition)
            NenTasks.later(8, () -> {
                if (!t.isAlive()) return;
                Kinds.hurt(caster, t, 14f * power);
                t.knockback(1.6 * power, caster.getX() - t.getX(), caster.getZ() - t.getZ());
                NenFx.impactOn(caster, t, 1.8f, NenFx.GOLD);
                Kinds.sound(caster, SoundEvents.IRON_GOLEM_ATTACK);
            });
            return true;
        }
    }).costs(KitBars.PRAYER, 3).requiresNenLevel(30);

    /** Troisième main : les mains jointes, Netero rassemble sa prière (+50 de Prière d'un coup). */
    public static final Technique NETERO_THIRD_HAND = register(new Technique("netero_third_hand", ENHANCER, 20, 400) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            data(caster).addKitValue(KitBars.PRAYER, 50, KitBars.PRAYER_MAX);
            kannonAppears(caster, "strike");
            NenFx.shockwave(caster, 3f, NenFx.GOLD);
            Kinds.sound(caster, SoundEvents.BELL_BLOCK);
            return true;
        }
    }).requiresNenLevel(30);

    /** 99e main : deux mains géantes se referment sur la cible, l'écrasent et l'immobilisent un instant. */
    /** Durée (ticks) pendant laquelle la statue tient sa cible : 2,5 s. */
    public static final int NINETY_NINTH_HOLD = 50;

    public static final Technique NETERO_99TH_HAND = register(new Technique("netero_99th_hand", ENHANCER, 40, 240) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "12.0");
        }

        @Override
        public double aiRange() {
            return 12;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 12, 0.88);
            if (caster.level() instanceof ServerLevel lv)
                Netero.kannon(lv, caster, 12f, 0xF0FFFFFF, NINETY_NINTH_HOLD + 30, "strike");
            if (t == null) return false;
            Kinds.hurt(caster, t, 18f * power);
            t.setDeltaMovement(Vec3.ZERO);
            t.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, NINETY_NINTH_HOLD, 9), caster);
            // La statue referme sa paume : la cible reste clouée sur place 2,5 s.
            final Vec3 anchor = t.position();
            for (int i = 8; i <= NINETY_NINTH_HOLD; i += 2) {
                NenTasks.later(i, () -> {
                    if (t.isAlive()) {
                        t.setDeltaMovement(Vec3.ZERO);
                        t.teleportTo(anchor.x, anchor.y, anchor.z);
                    }
                });
            }
            NenFx.impactOn(caster, t, 2.0f, NenFx.GOLD);
            NenFx.shockwaveAt((ServerLevel) caster.level(), t.position(), 2.5f, NenFx.GOLD);
            Kinds.sound(caster, SoundEvents.ANVIL_LAND);
            return true;
        }
    }).costs(KitBars.PRAYER, 50).requiresNenLevel(30);

    /** Prière rapide : +50 de Prière et toutes les autres techniques de Netero sont prêtes. */
    public static final Technique NETERO_QUICK_PRAYER = register(new Technique("netero_quick_prayer", ENHANCER, 20, 1200) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            HunterData d = data(caster);
            d.addKitValue(KitBars.PRAYER, 50, KitBars.PRAYER_MAX);
            for (String id : Hatsu.techniqueIds(d)) if (!id.equals(id())) d.setReadyAt(id, 0);
            NenFx.flare(caster, 1.4f, NenFx.GOLD);
            NenFx.shockwave(caster, 2f, NenFx.WHITE);
            Kinds.sound(caster, SoundEvents.BELL_RESONATE);
            return true;
        }
    }).requiresNenLevel(30);

    // =====================================================================
    // Zeno — Lance du dragon, Monture du dragon
    // =====================================================================
    /**
     * Lance du dragon : le dragon d'aura file vers la cible visée (24 blocs) et la poursuit si elle bouge, puis la
     * saisit dans ses mâchoires — dégâts et cible tenue 3 s.
     */
    public static final Technique ZENO_DRAGON_LANCE = register(new Technique("zeno_dragon_lance", EMITTER, 40, 300) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "24.0");
        }

        @Override
        public double aiRange() {
            return 24;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            LivingEntity t = Targeting.inFront(caster, 24, 0.9);
            if (t == null) {
                NenFx.sprite(level, NenFx.Sprite.DRAGON, caster, caster.getEyePosition().add(caster.getLookAngle().scale(24)), 2.4f, NenFx.GOLD, 18);
                return false;
            }
            // le dragon suit sa proie : trois relances vers sa position du moment
            for (int i = 0; i < 3; i++) {
                int step = i;
                NenTasks.later(i * 5, () -> {
                    if (t.isAlive()) NenFx.sprite(level, NenFx.Sprite.DRAGON, caster, t.getBoundingBox().getCenter(), 2.4f - step * 0.2f, NenFx.GOLD, 10);
                });
            }
            NenTasks.later(14, () -> {
                if (!t.isAlive()) return;
                Kinds.hurt(caster, t, 12f * power);
                t.setDeltaMovement(Vec3.ZERO);
                t.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, Math.round(60 * power), 9), caster);
                NenFx.impactAt(level, t.getBoundingBox().getCenter(), 1.8f, NenFx.GOLD);
            });
            Kinds.sound(caster, SoundEvents.ENDER_DRAGON_GROWL);
            return true;
        }
    }).requiresNenLevel(20);

    /** Fin du vol accordé par une technique (Monture du dragon, Métamorphose de Meruem). */
    public static final String FLIGHT_UNTIL = "hxh_tech_flight_until";

    /** Accorde le vol pendant {@code ticks} : vrai vol pour un joueur, chute amortie et vitesse pour un mob. */
    static void grantFlight(LivingEntity e, int ticks, NenFx.Sprite sprite, int color) {
        e.getPersistentData().putLong(FLIGHT_UNTIL, e.level().getGameTime() + ticks);
        if (e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        } else {
            e.addEffect(fx(MobEffects.SLOW_FALLING, ticks, 0), e);
        }
        e.addEffect(fx(MobEffects.MOVEMENT_SPEED, ticks, 2), e);
        if (e.level() instanceof ServerLevel level) NenFx.sprite(level, sprite, e, e.position(), 2.6f, color, 30);
    }

    /** Chaque tick : retire le vol accordé quand il expire (sans toucher au vol de Pouf ni au créatif). */
    public static void tickFlight(LivingEntity e) {
        var tag = e.getPersistentData();
        if (!tag.contains(FLIGHT_UNTIL)) return;
        long until = tag.getLong(FLIGHT_UNTIL);
        if (e.level().getGameTime() % 20 == 0 && e.level() instanceof ServerLevel level && e instanceof ServerPlayer p && p.getAbilities().flying)
            NenFx.sprite(level, "zeno".equals(data(e).kit()) ? NenFx.Sprite.DRAGON : NenFx.Sprite.WINGS, e, e.position(), 2.4f,
                    "zeno".equals(data(e).kit()) ? NenFx.GOLD : 0xFF6A2C91, 22);
        if (e.level().getGameTime() < until) return;
        tag.remove(FLIGHT_UNTIL);
        if (e instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()
                && !p.getPersistentData().getBoolean(Specials.POUF_FLIGHT)) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.addEffect(fx(MobEffects.SLOW_FALLING, 100, 0), p); // atterrissage en douceur
        }
    }

    /** Monture du dragon : Zeno chevauche un dragon d'aura et vole vite pendant 30 s. */
    public static final Technique ZENO_DRAGON_RIDER = register(new Technique("zeno_dragon_rider", EMITTER, 50, 1200) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            grantFlight(caster, Math.round(600 * power), NenFx.Sprite.DRAGON, NenFx.GOLD);
            Kinds.sound(caster, SoundEvents.ENDER_DRAGON_FLAP);
            return true;
        }
    }).requiresNenLevel(35);

    // =====================================================================
    // Morel — Prison de fumée
    // =====================================================================
    /**
     * Prison de fumée : un dôme de fumée (rayon 5) se referme autour du point visé pendant 10 s. Ce qui est dedans ne
     * peut pas sortir, ce qui est dehors ne peut pas entrer (Morel et ses alliés passent).
     */
    public static final Technique MOREL_SMOKY_JAIL = register(new Technique("morel_smoky_jail", MANIPULATOR, 70, 1200) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "12.0");
        }

        @Override
        public double aiRange() {
            return 12;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            LivingEntity aimed = Targeting.inFront(caster, 12, 0.9);
            Vec3 center = aimed != null ? aimed.position() : Kinds.aimPoint(caster, 12);
            double r = 5;
            java.util.Set<java.util.UUID> inside = new java.util.HashSet<>();
            for (LivingEntity e : Kinds.enemiesAround(caster, center, r)) inside.add(e.getUUID());
            int life = Math.round(200 * power);
            for (int tick = 0; tick < life; tick += 2) {
                int k = tick;
                NenTasks.later(tick, () -> {
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(center, center).inflate(r + 3),
                            e -> e.isAlive() && !Kinds.isAlly(caster, e))) {
                        Vec3 off = e.position().subtract(center);
                        double d = Math.sqrt(off.x * off.x + off.z * off.z);
                        boolean in = inside.contains(e.getUUID());
                        if (in && d > r - 0.6) pushTo(e, center, off, d, r - 1.0);        // reste dedans
                        else if (!in && d < r + 0.6) pushTo(e, center, off, d, r + 1.0);  // reste dehors
                    }
                    if (k % 10 == 0) {
                        for (int a = 0; a < 16; a++) {
                            double ang = a * Math.PI / 8 + k * 0.05;
                            NenFx.impactAt(level, center.add(Math.cos(ang) * r, 1 + (a % 3), Math.sin(ang) * r), 1.2f, 0xC8B8B8B8);
                        }
                    }
                });
            }
            NenFx.sprite(level, NenFx.Sprite.SMOKE_SOLDIER, caster, center, 3f, 0xFFB8B8B8, 40);
            Kinds.sound(caster, SoundEvents.FIRE_EXTINGUISH);
            if (!inside.isEmpty()) Characters.smokeRefund(caster, this, life); // le dôme dissipé rend une part de l'aura
            return !inside.isEmpty();
        }
    }).requiresNenLevel(35);

    private static void pushTo(LivingEntity e, Vec3 center, Vec3 off, double d, double radius) {
        Vec3 dir = d < 1e-3 ? new Vec3(1, 0, 0) : new Vec3(off.x / d, 0, off.z / d);
        e.teleportTo(center.x + dir.x * radius, e.getY(), center.z + dir.z * radius);
        e.setDeltaMovement(e.getDeltaMovement().multiply(0, 1, 0));
        e.hurtMarked = true;
    }

    // =====================================================================
    // Meruem — Métamorphose
    // =====================================================================
    /** Métamorphose : des ailes poussent dans le dos du Roi, qui vole à très grande vitesse pendant 30 s. */
    public static final Technique MERUEM_METAMORPHOSIS = register(new Technique("meruem_metamorphosis", EMITTER, 50, 600) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            grantFlight(caster, Math.round(600 * power), NenFx.Sprite.WINGS, 0xFF6A2C91);
            caster.addEffect(fx(MobEffects.MOVEMENT_SPEED, Math.round(600 * power), 3), caster);
            NenFx.flare(caster, 1.4f, 0xFF6A2C91);
            Kinds.sound(caster, SoundEvents.PHANTOM_FLAP);
            return true;
        }
    }).requiresNenLevel(30);

    // =====================================================================
    // Shaiapouf — Hypnose des écailles, Reconstruction corporelle, Nuée espionne, En du papillon
    // =====================================================================
    /**
     * Hypnose des écailles : les ennemis à 8 blocs, envoûtés par les écailles, sont désorientés et ralentis ; un mob
     * oublie sa cible. Un utilisateur du Nen résiste selon sa Volonté (une chance sur deux à 50 de Volonté).
     */
    public static final Technique POUF_SCALE_HYPNOSIS = register(new Technique("pouf_scale_hypnosis", MANIPULATOR, 40, 500) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.area", "8");
        }

        @Override
        public double aiRange() {
            return 8;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean any = false;
            for (LivingEntity t : Kinds.enemiesAround(caster, caster.position().add(0, 1, 0), 8)) {
                HunterData td = data(t);
                if (td.nenUnlocked() && caster.getRandom().nextFloat() < td.level(com.evandouard.hxh.data.Stat.WILLPOWER) / 100f) {
                    NenFx.impactOn(caster, t, 0.5f, 0xFFC0A0FF); // il résiste
                    continue;
                }
                int ticks = Math.round(120 * power);
                t.addEffect(fx(MobEffects.CONFUSION, ticks, 0), caster);
                t.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1), caster);
                t.addEffect(fx(MobEffects.WEAKNESS, ticks, 0), caster);
                if (t instanceof Mob m) m.setTarget(null);
                NenFx.flare(t, 0.8f, 0xFFC0A0FF);
                any = true;
            }
            NenFx.shockwave(caster, 8f, 0xFFC0A0FF);
            Kinds.sound(caster, SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM);
            return any;
        }
    }).requiresNenLevel(15);

    /** Reconstruction corporelle : Pouf réorganise ses cellules et recoud un blessé devant lui (ou lui-même) : 10 PV. */
    public static final Technique POUF_RECONSTRUCTION = register(new Technique("pouf_reconstruction", MANIPULATOR, 35, 400) {
        @Override
        public boolean isHeal() {
            return true;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 5, 0.9);
            LivingEntity patient = t != null && Kinds.isAlly(caster, t) ? t : caster;
            patient.heal(10f * power);
            patient.addEffect(fx(MobEffects.REGENERATION, Math.round(100 * power), 0), caster);
            NenFx.flare(patient, 1.0f, NenFx.HEAL);
            Kinds.sound(patient, SoundEvents.SLIME_BLOCK_PLACE);
            return true;
        }
    }).requiresNenLevel(25);

    /** Nuée espionne : de minuscules fragments de Pouf se dispersent ; les ennemis à 40 blocs sont repérés 10 s. */
    public static final Technique POUF_SPY_SWARM = register(new Technique("pouf_spy_swarm", MANIPULATOR, 20, 300) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean any = false;
            for (LivingEntity t : Kinds.enemiesAround(caster, caster.position(), 40)) {
                t.addEffect(fx(MobEffects.GLOWING, Math.round(200 * power), 0), caster);
                NenFx.mark(caster, t, 0xFFC0A0FF, Math.round(200 * power));
                any = true;
            }
            if (caster.level() instanceof ServerLevel level)
                for (int i = 0; i < 6; i++)
                    NenFx.sprite(level, NenFx.Sprite.WINGS, caster, caster.position().add((i % 3 - 1) * 1.5, 1.5 + i * 0.3, (i / 3 - 0.5) * 1.5), 0.5f, 0xFFE8F4FF, 30);
            Kinds.sound(caster, SoundEvents.BEEHIVE_EXIT);
            return any;
        }
    }).requiresNenLevel(15);

    /** En du papillon : En de 24 blocs tenu 30 s ; tout ennemi qui y entre est repéré. */
    public static final Technique POUF_BUTTERFLY_EN = register(new Technique("pouf_butterfly_en", MANIPULATOR, 35, 600) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            int life = Math.round(600 * power);
            for (int tick = 0; tick < life; tick += 20) {
                NenTasks.later(tick, () -> {
                    if (!caster.isAlive()) return;
                    for (LivingEntity t : Kinds.enemiesAround(caster, caster.position(), 24))
                        t.addEffect(fx(MobEffects.GLOWING, 30, 0), caster);
                });
            }
            NenFx.shockwave(caster, 24f, 0x80C0A0FF);
            Kinds.sound(caster, SoundEvents.AMETHYST_BLOCK_RESONATE);
            return true;
        }
    }).requiresNenLevel(20);

    // =====================================================================
    // Menthuthuyoupi — bras, pointes, Rage incarnée et ses coups
    // =====================================================================
    /** Bras tentaculaires : quatre bras de plus fouettent tout autour (5 blocs). */
    public static final Technique YOUPI_TENTACLES = register(new Kinds.Sweep("youpi_tentacles", TRANSMUTER, 25, 160,
            5.0, 180, 9f, 1.2f, 0xFFFF3B3B, SoundEvents.SLIME_ATTACK)).requiresNenLevel(10);

    /** Pointes dorsales : des pointes jaillissent du dos et partent dans toutes les directions (6 blocs). */
    public static final Technique YOUPI_DORSAL_SPIKES = register(new Kinds.Pulse("youpi_dorsal_spikes", TRANSMUTER, 35, 360,
            6.0, 11f, 1.4f, List.of(new Techniques.Effect(MobEffects.MOVEMENT_SLOWDOWN, 40, 1)),
            new Techniques.Look(Techniques.Style.NEEDLE, 0xFFFF3B3B, 1.2f), SoundEvents.TRIDENT_THROW.value())).requiresNenLevel(20);

    /** Forme de Rage incarnée : fin (temps de jeu). Ouvre la Faux du Roi et l'Explosion concentrée. */
    public static final String RAGE_FORM_UNTIL = "hxh_youpi_rage_form";

    public static boolean inRageForm(LivingEntity e) {
        return e.getPersistentData().getLong(RAGE_FORM_UNTIL) > e.level().getGameTime();
    }

    /** Rage incarnée : forme de centaure monstrueux pendant 30 s — vitesse, force et résistance. */
    public static final Technique YOUPI_RAGE_INCARNATE = register(new Technique("youpi_rage_incarnate", TRANSMUTER, 60, 900) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            int ticks = Math.round(600 * power);
            caster.getPersistentData().putLong(RAGE_FORM_UNTIL, caster.level().getGameTime() + ticks);
            caster.addEffect(fx(MobEffects.MOVEMENT_SPEED, ticks, 1), caster);
            caster.addEffect(fx(MobEffects.DAMAGE_BOOST, ticks, 2), caster);
            caster.addEffect(fx(MobEffects.DAMAGE_RESISTANCE, ticks, 0), caster);
            NenFx.flare(caster, 1.8f, 0xFFFF3B3B);
            NenFx.shockwave(caster, 4f, 0xFFFF3B3B);
            Kinds.sound(caster, SoundEvents.RAVAGER_ROAR);
            return true;
        }
    }).requiresNenLevel(30);

    /** Technique réservée à la forme de Rage incarnée. */
    private static final class RageOnly extends Technique {
        private final Technique inner;

        RageOnly(Technique inner) {
            super(inner.id(), inner.category(), inner.auraCost(), inner.cooldownTicks());
            this.inner = inner;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.rage_form").append(" · ").append(inner.conditions());
        }

        @Override
        public double aiRange() {
            return inner.aiRange();
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!inRageForm(caster)) {
                say(caster, "message.hxh.youpi_needs_rage_form");
                return false;
            }
            return inner.perform(caster, power);
        }
    }

    /** Faux du Roi (forme de Rage incarnée) : la faux balaie tout autour, 6 blocs. */
    public static final Technique YOUPI_KING_SCYTHE = register(new RageOnly(new Kinds.Sweep("youpi_king_scythe", TRANSMUTER, 30, 140,
            6.0, 180, 16f, 1.8f, 0xFFFF3B3B, SoundEvents.PLAYER_ATTACK_SWEEP))).requiresNenLevel(25);

    /** Explosion concentrée (forme de Rage incarnée) : la rage part en rayon destructeur vers l'avant, 30 blocs. */
    public static final Technique YOUPI_FOCUSED_BLAST = register(new RageOnly(new Kinds.Beam("youpi_focused_blast", TRANSMUTER, 55, 600,
            30, 1.6, 30f, 0xFFFF3B3B, SoundEvents.GENERIC_EXPLODE.value()))).requiresNenLevel(35);


    // =====================================================================
    // Hisoka — Piège élastique, Renvoi de projectile
    // =====================================================================
    /**
     * Piège élastique : un fil de Bungee Gum sur l'ennemi devant Hisoka (10 blocs) l'entrave et le tire vers lui ;
     * sans cible, le fil est tendu au sol devant lui 10 s et prend le premier ennemi qui passe (1,5 bloc).
     */
    public static final Technique HISOKA_ELASTIC_TRAP = register(new Technique("hisoka_elastic_trap", TRANSMUTER, 40, 500) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "10.0");
        }

        @Override
        public double aiRange() {
            return 10;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            LivingEntity aimed = Targeting.inFront(caster, 10, 0.9);
            if (aimed != null && !Kinds.isAlly(caster, aimed)) {
                snare(caster, aimed, power);
                return true;
            }
            Vec3 spot = Kinds.aimPoint(caster, 10);
            boolean[] sprung = {false};
            for (int tick = 0; tick < 200; tick += 5) {
                int k = tick;
                NenTasks.later(tick, () -> {
                    if (sprung[0] || !caster.isAlive()) return;
                    if (k % 20 == 0) NenFx.impactAt(level, spot.add(0, 0.1, 0), 0.8f, NenFx.HISOKA);
                    for (LivingEntity e : Kinds.enemiesAround(caster, spot, 1.5)) {
                        snare(caster, e, power);
                        sprung[0] = true;
                        return;
                    }
                });
            }
            Kinds.sound(caster, SoundEvents.SLIME_BLOCK_PLACE);
            return true;
        }
    }).requiresNenLevel(10);

    private static void snare(LivingEntity caster, LivingEntity t, float power) {
        t.addEffect(fx(MobEffects.MOVEMENT_SLOWDOWN, Math.round(60 * power), 5), caster);
        Vec3 pull = caster.position().subtract(t.position());
        pull = new Vec3(pull.x, 0, pull.z);
        if (pull.lengthSqr() > 1e-4) pull = pull.normalize().scale(0.8);
        t.setDeltaMovement(pull.x, 0.15, pull.z);
        t.hurtMarked = true;
        NenFx.mark(caster, t, NenFx.HISOKA, 60);
        Kinds.sound(t, SoundEvents.SLIME_BLOCK_HIT);
    }

    /**
     * Renvoi de projectile : un écran d'aura élastique devant Hisoka (3 s, Résistance I). Les projectiles qui
     * arrivent sur lui à moins de 3 blocs repartent vers leur lanceur ; une boule de Jajanken, trop puissante, passe.
     */
    public static final Technique HISOKA_PROJECTILE_RETURN = register(new Technique("hisoka_projectile_return", TRANSMUTER, 40, 500) {
        @Override
        public double aiRange() {
            return 12;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            int life = Math.round(60 * power);
            caster.addEffect(fx(MobEffects.DAMAGE_RESISTANCE, life, 0), caster);
            NenFx.auraMass(caster, NenFx.HISOKA, life); // une masse d'aura élastique tenue entre les mains
            for (int tick = 0; tick < life; tick++) {
                NenTasks.later(tick, () -> {
                    if (!caster.isAlive()) return;
                    if (reflectAround(caster, 3) > 0) // un flash seulement quand quelque chose rebondit
                        NenFx.impactAt(level, caster.getEyePosition().add(caster.getLookAngle().scale(1.2)), 1.4f, NenFx.HISOKA);
                });
            }
            Kinds.sound(caster, SoundEvents.SLIME_BLOCK_PLACE);
            return true;
        }
    }).requiresNenLevel(10);

    /** Un projectile, un projectile de Nen, ou n'importe quel petit objet lancé à bonne vitesse (hors mobs). */
    private static boolean isReflectable(net.minecraft.world.entity.Entity e) {
        if (e instanceof net.minecraft.world.entity.projectile.Projectile || e instanceof NenProjectile) return true;
        if (e instanceof LivingEntity || e instanceof net.minecraft.world.entity.ExperienceOrb) return false;
        return e.getBbWidth() <= 0.6f && e.getBbHeight() <= 0.6f && e.getDeltaMovement().lengthSqr() > 0.09;
    }

    /** Renvoie les projectiles qui foncent sur {@code by} (rayon en blocs). Renvoie leur nombre. */
    public static int reflectAround(LivingEntity by, double radius) {
        int n = 0;
        Vec3 eye = by.getEyePosition();
        var box = by.getBoundingBox().inflate(radius);
        for (var e : by.level().getEntities(by, box, e -> isReflectable(e))) {
            Vec3 v = e.getDeltaMovement();
            if (v.lengthSqr() < 1e-4 || v.dot(eye.subtract(e.position())) <= 0) continue; // ne vient pas sur lui
            if (e instanceof NenProjectile np) {
                if (!np.reflect(by)) continue;
            } else if (e instanceof net.minecraft.world.entity.projectile.Projectile p) {
                if (p.getOwner() == by) continue;
                p.setOwner(by);
                p.setDeltaMovement(v.scale(-1.1));
                p.hurtMarked = true;
            } else {
                e.setDeltaMovement(v.scale(-1.1)); // tout petit projectile qui n'en est pas un (objet, éclat…)
                e.hurtMarked = true;
            }
            n++;
        }
        return n;
    }

    // =====================================================================
    // Cheadle — Protocole de quarantaine, Soins renforcés, Instruments chirurgicaux
    // =====================================================================
    /**
     * Protocole de quarantaine : Cheadle s'enferme 15 s avec l'ennemi devant elle (8 blocs) dans un cube de vrais
     * blocs de Nen indestructibles (murs, plafond et sol ; voir {@link com.evandouard.hxh.control.Quarantine}), et y
     * est plus forte (Force I, Résistance I). À bascule : un second lancement ouvre le cube, les blocs d'origine
     * reviennent et la recharge démarre alors.
     */
    public static final Technique CHEADLE_QUARANTINE = register(new Technique("cheadle_quarantine", MANIPULATOR, 60, 900) {
        @Override
        public boolean toggles() {
            return true;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "8.0");
        }

        @Override
        public double aiRange() {
            return 8;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel)) return false;
            LivingEntity t = Targeting.inFront(caster, 8, 0.9);
            if (t == null || Kinds.isAlly(caster, t)) return false;
            if (!cheadleQuarantine(caster, t, power)) return false;
            int life = Math.round(300 * power);
            caster.addEffect(fx(MobEffects.DAMAGE_BOOST, life, 0), caster);
            caster.addEffect(fx(MobEffects.DAMAGE_RESISTANCE, life, 0), caster);
            Kinds.sound(caster, SoundEvents.IRON_DOOR_CLOSE);
            return true;
        }

        @Override
        public void end(LivingEntity caster) {
            super.end(caster);
            com.evandouard.hxh.control.Quarantine.close(caster);
            caster.removeEffect(MobEffects.DAMAGE_BOOST);
            caster.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            Kinds.sound(caster, SoundEvents.IRON_DOOR_OPEN);
        }
    }).requiresNenLevel(30);

    /** Ouvre la quarantaine de Cheadle sur une cible précise (tests et IA). */
    public static boolean cheadleQuarantine(LivingEntity caster, LivingEntity target, float power) {
        Vec3 center = caster.position().add(target.position()).scale(0.5);
        int life = Math.round(300 * power);
        if (!com.evandouard.hxh.control.Quarantine.open(caster, center, life, List.of(caster, target))) return false;
        data(caster).setKitValue(Technique.FLAG_PREFIX + CHEADLE_QUARANTINE.id(), 1f);
        return true;
    }

    /** Soins renforcés : Cheadle se soigne (8 PV) et reprend un peu d'aura (15). */
    public static final Technique CHEADLE_ENHANCED_CARE = register(new Technique("cheadle_enhanced_care", MANIPULATOR, 30, 400) {
        @Override
        public boolean isHeal() {
            return true;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            caster.heal(8f * power);
            HunterData d = data(caster);
            d.setAura(Math.min(d.auraMax(), d.aura() + 15f * power));
            NenFx.flare(caster, 1f, NenFx.HEAL);
            Kinds.sound(caster, SoundEvents.BREWING_STAND_BREW);
            return true;
        }
    }).requiresNenLevel(15);

    /** Instruments chirurgicaux : Cheadle lance des outils de chirurgie en Nen, qui filent tout droit et tranchent. */
    public static final Technique CHEADLE_SURGICAL_TOOLS = register(new Technique("cheadle_surgical_tools", MANIPULATOR, 15, 120) {
        @Override
        public double aiRange() {
            return 14;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            NenProjectile.launch(caster, NenProjectile.SCALPEL, power, 6f * power, 0xFF9BC4FF);
            Kinds.sound(caster, SoundEvents.TRIDENT_THROW.value());
            return true;
        }
    }).requiresNenLevel(5);

    // =====================================================================
    // Meruem — En du Roi
    // =====================================================================
    /**
     * En du Roi : un En immense (48 blocs, 30 s). Tout être vivant qui y entre est repéré ; si le Roi vient de lancer
     * Photon, chacun est en plus marqué (perception plus précise).
     */
    public static final Technique MERUEM_KING_EN = register(new Technique("meruem_king_en", EMITTER, 60, 900) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            int life = Math.round(600 * power);
            for (int tick = 0; tick < life; tick += 20) {
                NenTasks.later(tick, () -> {
                    if (!caster.isAlive()) return;
                    // Photon lancé juste avant : la perception devient précise
                    boolean photon = "meruem_photon".equals(caster.getPersistentData().getString(Specials.LAST_TECHNIQUE));
                    for (LivingEntity t : Kinds.enemiesAround(caster, caster.position(), 48)) {
                        t.addEffect(fx(MobEffects.GLOWING, 30, 0), caster);
                        if (photon) NenFx.mark(caster, t, 0xFF8FE3C8, 30);
                    }
                });
            }
            NenFx.shockwave(caster, 48f, 0x808FE3C8);
            Kinds.sound(caster, SoundEvents.AMETHYST_BLOCK_RESONATE);
            return true;
        }
    }).requiresNenLevel(35);

    /** Force le chargement de la classe (les techniques s'enregistrent à l'initialisation). */
    public static void init() {}
}
