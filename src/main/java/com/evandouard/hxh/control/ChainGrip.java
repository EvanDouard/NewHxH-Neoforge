package com.evandouard.hxh.control;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.nen.Targeting;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Prise de la chaîne de Kurapika (Chain Jail / Grab Chain) : la chaîne retient une cible (lenteur VII, faiblesse),
 * la tire vers Kurapika si elle s'éloigne de plus de {@link #MAX_DISTANCE} blocs, et dure jusqu'à ce que Kurapika la
 * relâche (relancer la technique : la recharge démarre alors) ou que la cible s'en libère (aucune limite de durée).
 * <ul>
 *     <li>un joueur se libère en martelant la touche de saut : {@code 8 + (Volonté de Kurapika − Force de la cible)/2}
 *     pressions (entre 5 et 40), la progression retombe d'elle-même ;</li>
 *     <li>un mob se libère tout seul, d'autant plus vite que sa Force dépasse la Volonté de Kurapika ;</li>
 *     <li>se libérer nettoie tout de suite la lenteur et la faiblesse de la chaîne ;</li>
 *     <li>mode maintenu : Kurapika accroupi tient la cible devant lui ; en se relevant il la projette (inertie,
 *     murs et sol défoncés à l'impact) ;</li>
 *     <li>cible pas libérée au bout de {@link #JAIL_AFTER_TICKS} ticks : prison, Zetsu forcé (aucune aura générée) et la
 *     chaîne ne peut plus être brisée, jusqu'à ce que Kurapika la relâche.</li>
 * </ul>
 */
public final class ChainGrip {
    private ChainGrip() {}

    public static final double MAX_DISTANCE = 6;
    public static final double RANGE = 12;
    /** Distance devant Kurapika à laquelle la cible est tenue, force du lancer (blocs/tick) et durée minimale de port. */
    public static final double CARRY_DISTANCE = 3.5, THROW_SPEED = 2.2;
    public static final int CARRY_MIN_TICKS = 6;
    /** Si la cible ne s'est pas libérée au bout de ce temps (10 s), la chaîne devient une prison : Zetsu forcé, plus d'évasion possible. */
    public static final int JAIL_AFTER_TICKS = 200;
    public static final int JAIL_COLOR = 0xFFB35CFF;
    private static final long FOREVER = Long.MAX_VALUE / 4;

    public static final class Grip {
        public final UUID owner, target;
        public boolean jail;
        public final long jailAt;
        public final long until;
        public final int needed;
        public int progress;
        /** Mode maintenu : Kurapika (accroupi) tient la cible en l'air devant lui ; à la fin il la projette. */
        public boolean carrying;
        public int carriedTicks;

        Grip(UUID owner, UUID target, long jailAt, long until, int needed) {
            this.owner = owner;
            this.target = target;
            this.jailAt = jailAt;
            this.until = until;
            this.needed = needed;
        }
    }

    private static final Map<UUID, Grip> BY_OWNER = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        // retenu : aucun coup, aucune flèche (même celles déjà décochées par son arc ou lancées au même tick)
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            if (BY_OWNER.isEmpty() || e.getEntity().level().isClientSide()) return;
            if (e.getSource().getEntity() instanceof LivingEntity a && a != e.getEntity() && isHeld(a)) e.setCanceled(true);
        });
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (BY_OWNER.isEmpty() || e.getLevel().isClientSide()) return;
            if (e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile pr
                    && pr.getOwner() instanceof LivingEntity o && isHeld(o)) e.setCanceled(true);
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (e.getEntity().level().isClientSide()) return;
            for (Grip g : new ArrayList<>(BY_OWNER.values()))
                if (g.owner.equals(e.getEntity().getUUID()) || g.target.equals(e.getEntity().getUUID())) release(e.getEntity().level(), g, false);
        });
    }

    public static void reset() {
        BY_OWNER.clear();
    }

    /** Un mob enchaîné ne se bat plus : plus de cible, plus d'arc bandé, plus de déplacement voulu. */
    static void stopFighting(Mob mob) {
        mob.setTarget(null);
        mob.setAggressive(false);
        mob.getNavigation().stop();
        if (mob.isUsingItem()) mob.stopUsingItem();
    }

    /** Cette entité est-elle retenue par une chaîne (donc incapable d'attaquer, de tirer ou de dasher) ? */
    public static boolean isHeld(LivingEntity e) {
        return holdingTarget(e) != null;
    }

    /** La prise en cours de ce Kurapika, ou null. */
    public static Grip holding(LivingEntity owner) {
        return BY_OWNER.get(owner.getUUID());
    }

    /** La prise qui retient cette cible, ou null. */
    public static Grip holdingTarget(LivingEntity target) {
        for (Grip g : BY_OWNER.values()) if (g.target.equals(target.getUUID())) return g;
        return null;
    }

    public static int pressesNeeded(LivingEntity owner, LivingEntity target) {
        int will = HunterStats.get(owner).level(Stat.WILLPOWER);
        int strength = HunterStats.get(target).level(Stat.STRENGTH);
        return Mth.clamp(8 + (will - strength) / 2, 5, 40);
    }

    /**
     * Temps (ticks) qu'un mob met à se libérer : 3 s à Volonté égale, +0,2 s par niveau d'avance de Kurapika (5 s pour
     * 10 niveaux d'écart), jamais moins de 1,5 s ni plus de 20 s.
     */
    public static int mobEscapeTicks(int will, int strength) {
        double seconds = Mth.clamp(3.0 + (will - strength) * 0.2, 1.5, 20.0);
        return (int) Math.round(seconds * 20);
    }

    /** Lance la chaîne sur la cible en face. @return false si personne n'est à portée. */
    public static boolean grab(LivingEntity owner, float power) {
        if (!(owner.level() instanceof ServerLevel level)) return false;
        LivingEntity target = Targeting.inFront(owner, RANGE, 0.95);
        if (target == null) return false;
        Grip old = holding(owner);
        if (old != null) {
            release(level, old, false);
            if (old.target.equals(target.getUUID())) return true; // relancer la chaîne sur sa cible la retire
        }
        long now = level.getGameTime();
        int needed = target instanceof ServerPlayer ? pressesNeeded(owner, target)
                : mobEscapeTicks(HunterStats.get(owner).level(Stat.WILLPOWER), HunterStats.get(target).level(Stat.STRENGTH));
        Grip g = new Grip(owner.getUUID(), target.getUUID(), now + JAIL_AFTER_TICKS, FOREVER, needed);
        BY_OWNER.put(owner.getUUID(), g);
        HunterStats.get(owner).setKitValue(com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + Techniques.KURAPIKA_CHAIN_JAIL.id(), 1f);
        applyEffects(target);
        com.evandouard.hxh.hatsu.FicheTechniques.offerJudgmentShortcut(owner, target);
        showChain(owner, target, false);
        if (target instanceof Mob m) stopFighting(m);
        StruggleSync.bar(target, 0, g.needed);
        if (target instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.hxh.chain_grab", g.needed), true);
            sync(p, 0, g.needed);
        }
        syncOwner(owner, g);
        return true;
    }

    /** Un tick de port : la cible est tirée vers le point tenu devant Kurapika (suit son regard). */
    public static void carryStep(LivingEntity owner, LivingEntity target, Grip g) {
        g.carrying = true;
        g.carriedTicks++;
        carry(owner, target);
    }

    /** Tient la cible à {@link #CARRY_DISTANCE} blocs devant le regard de {@code owner} (Chain Jail, Bungee Gum). */
    public static void carry(LivingEntity owner, LivingEntity target) {
        Vec3 hold = owner.getEyePosition().add(owner.getLookAngle().scale(CARRY_DISTANCE)).subtract(0, target.getBbHeight() / 2, 0);
        Vec3 v = hold.subtract(target.position()).scale(0.5);
        double max = 1.2;
        if (v.length() > max) v = v.normalize().scale(max);
        target.setDeltaMovement(v);
        target.fallDistance = 0;
        target.hurtMarked = true;
    }

    /**
     * Projette la cible tenue dans le sens du regard de Kurapika, avec de l'inertie : à l'impact elle défonce ce qu'elle
     * percute (murs, sol) et blesse ce qu'elle touche. La prise prend fin (la recharge démarre).
     */
    public static void throwHeld(LivingEntity owner, LivingEntity target, Grip g) {
        release(owner.level(), g, false);
        hurl(owner, target);
    }

    /** Lance la cible dans le sens du regard, avec de l'inertie ; elle creuse murs et sol à l'impact. */
    public static void hurl(LivingEntity owner, LivingEntity target) {
        float power = 0.6f + HunterStats.get(owner).level(Stat.STRENGTH) * 0.02f;
        Vec3 dir = owner.getLookAngle().normalize();
        target.setDeltaMovement(dir.scale(THROW_SPEED * Math.min(1.5f, power)));
        target.hurtMarked = true;
        NenFx.impactOn(owner, target, 1f, NenFx.CONJURER);
        com.evandouard.hxh.combat.Impacts.watchWallHits(target, com.evandouard.hxh.combat.Impacts.KICK_DIG_RADIUS,
                com.evandouard.hxh.combat.Impacts.KICK_DIGS, 60);
    }

    /** Chaîne classique : un anneau et un crochet ; prison (Zetsu) : cage de chaînes violette. */
    private static void showChain(LivingEntity owner, LivingEntity target, boolean jail) {
        NenFx.chain(owner, target, target.getBoundingBox().getCenter(), jail ? JAIL_COLOR : NenFx.CONJURER, 60,
                jail ? NenFx.CHAIN_JAIL : NenFx.CHAIN_BIND);
    }

    private static void applyEffects(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, false, false));
    }

    /**
     * La cible n'a pas réussi à se libérer à temps : la chaîne devient une prison. Zetsu forcé (elle ne génère plus
     * d'aura et ne peut plus quitter cet état) et plus aucune évasion possible, jusqu'à ce que Kurapika la relâche.
     */
    public static void enterJail(LivingEntity owner, LivingEntity target, Grip g) {
        if (g.jail) return;
        g.jail = true;
        HunterData td = HunterStats.get(target);
        if (td.nenUnlocked()) td.setMode(NenMode.ZETSU);
        StruggleSync.bar(target, 0, 0);
        if (target instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable("message.hxh.chain_jail"), true);
            sync(p, 0, 0);
        }
        showChain(owner, target, true);
        syncOwner(owner, g);
    }

    private static void clearEffects(LivingEntity target) {
        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        target.removeEffect(MobEffects.WEAKNESS);
    }

    /** Une pression d'évasion d'un joueur retenu par la chaîne. @return true si ce joueur est retenu (pression consommée). */
    public static boolean struggle(ServerPlayer player) {
        Grip g = holdingTarget(player);
        if (g == null) return false;
        if (g.jail) return true; // Zetsu : rien à faire
        g.progress++;
        if (g.progress >= g.needed) release(player.level(), g, true);
        else {
            sync(player, g.progress, g.needed);
            StruggleSync.bar(player, g.progress, g.needed);
            if (player.level() instanceof ServerLevel sl && sl.getEntity(g.owner) instanceof LivingEntity o) syncOwner(o, g);
        }
        return true;
    }

    /** Arrête la prise de ce Kurapika (relancer la technique). */
    public static void end(LivingEntity owner) {
        Grip g = holding(owner);
        if (g != null) release(owner.level(), g, false);
    }

    /** Fin de la prise. {@code broken} : la cible s'est libérée. La recharge de Kurapika démarre dans tous les cas. */
    private static void release(net.minecraft.world.level.Level level, Grip g, boolean broken) {
        if (BY_OWNER.remove(g.owner, g) && level instanceof ServerLevel sl) {
            var owner = sl.getEntity(g.owner);
            var target = sl.getEntity(g.target);
            if (owner != null) NenFx.clearChains(owner); // la chaîne disparaît sur-le-champ (lancer, évasion, relâchement)
            if (owner instanceof ServerPlayer op) sync(op, 0, 0);
            if (owner instanceof LivingEntity o) {
                HunterData od = HunterStats.get(o);
                od.setKitValue(com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + Techniques.KURAPIKA_CHAIN_JAIL.id(), 0f);
                od.setReadyAt(Techniques.KURAPIKA_CHAIN_JAIL.id(), sl.getGameTime() + Techniques.KURAPIKA_CHAIN_JAIL.cooldownFor(od));
            }
            if (target instanceof LivingEntity t) {
                StruggleSync.bar(t, 0, 0);
                clearEffects(t);
                if (broken) g.carrying = true; // libérée : on coupe aussi tout port et toute inertie héritée
                if (g.carrying) { // plus de port : aucune inertie héritée du port (ne s'envole pas)
                    g.carrying = false;
                    Vec3 dm = t.getDeltaMovement();
                    t.setDeltaMovement(0, Math.min(0, dm.y), 0);
                    t.hurtMarked = true;
                }
                if (t instanceof ServerPlayer p) {
                    sync(p, 0, 0);
                    if (broken) p.displayClientMessage(Component.translatable("message.hxh.chain_broken"), true);
                }
                if (broken) NenFx.impactOn((LivingEntity) (owner instanceof LivingEntity ? owner : t), t, 0.8f, NenFx.CONJURER);
            }
        }
    }

    /** Kurapika (joueur) voit monter la barre de sa cible : besoin négatif = vue du lanceur. */
    private static void syncOwner(LivingEntity owner, Grip g) {
        if (owner instanceof ServerPlayer op) sync(op, g.jail ? 0 : g.progress, g.jail ? 0 : -g.needed);
    }

    public static void sync(ServerPlayer player, int progress, int needed) {
        var payload = new com.evandouard.hxh.network.ControlStatePayload(progress, needed);
        if (player.connection == null || !player.connection.hasChannel(payload)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
    }

    private static void tick(MinecraftServer server) {
        if (BY_OWNER.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Grip g : new ArrayList<>(BY_OWNER.values())) {
            ServerLevel level = null;
            LivingEntity owner = null, target = null;
            for (ServerLevel l : server.getAllLevels()) {
                var o = l.getEntity(g.owner);
                if (o instanceof LivingEntity lo) { owner = lo; level = l; }
            }
            if (owner == null) { BY_OWNER.remove(g.owner); continue; }
            var t = level.getEntity(g.target);
            if (t instanceof LivingEntity lt) target = lt;
            if (target == null || !target.isAlive() || !owner.isAlive() || now >= g.until) {
                release(level, g, false);
                continue;
            }
            // trop loin : la chaîne est tendue, la cible suit Kurapika au même tick (sans décoller)
            double dist = owner.distanceTo(target);
            if (dist > MAX_DISTANCE && !g.carrying) {
                Vec3 off = owner.position().subtract(target.position());
                Vec3 flat = new Vec3(off.x, 0, off.z);
                if (flat.lengthSqr() > 1e-6) {
                    Vec3 step = flat.normalize().scale(Math.min(dist - MAX_DISTANCE, 4));
                    if (target instanceof ServerPlayer tp) tp.teleportTo(target.getX() + step.x, target.getY(), target.getZ() + step.z);
                    else target.move(net.minecraft.world.entity.MoverType.SELF, step);
                    Vec3 dm = target.getDeltaMovement();
                    target.setDeltaMovement(0, Math.min(0, dm.y), 0);
                    target.hurtMarked = true;
                }
            }
            // un mob retenu ne combat plus : ni coups, ni flèches, ni dash
            if (target instanceof Mob held) stopFighting(held);
            // pas libéré à temps : prison (Zetsu forcé, plus d'évasion)
            if (!g.jail && now >= g.jailAt) enterJail(owner, target, g);
            // un mob se débat seul, même porté : en quelques secondes (voir mobEscapeTicks), puis la technique s'arrête net
            if (!g.jail && !(target instanceof ServerPlayer)) {
                g.progress++;
                if (g.progress % 5 == 0) {
                    syncOwner(owner, g);
                    StruggleSync.bar(target, g.progress, g.needed);
                }
                if (g.progress >= g.needed) {
                    release(level, g, true);
                    continue;
                }
            }
            // mode maintenu : Kurapika (joueur) accroupi tient la cible devant lui ; il la lâche en se relevant
            if (owner instanceof ServerPlayer) {
                if (owner.isShiftKeyDown()) {
                    carryStep(owner, target, g);
                    if (now % 40 == 0) showChain(owner, target, g.jail); // la chaîne reste visible pendant tout le port
                    continue;
                } else if (g.carrying) {
                    if (g.carriedTicks >= CARRY_MIN_TICKS) throwHeld(owner, target, g);
                    else g.carrying = false;
                    continue;
                }
            }
            if (now % 20 == 0) applyEffects(target);
            if (now % 40 == 0) showChain(owner, target, g.jail);
            if (g.jail) {
                HunterData td = HunterStats.get(target);
                if (td.nenUnlocked() && td.mode() != NenMode.ZETSU) td.setMode(NenMode.ZETSU);
                continue;
            }
            // la progression retombe ; un mob se débat seul (plus vite s'il est plus fort que la volonté de Kurapika)
            if (now % 10 == 0 && g.progress > 0 && target instanceof ServerPlayer p) {
                g.progress--;
                sync(p, g.progress, g.needed);
                syncOwner(owner, g);
                StruggleSync.bar(p, g.progress, g.needed);
            }
        }
    }
}
