package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.combat.Impacts;
import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.combat.CombatAnimations;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.nen.Targeting;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Kick &amp; Jajanken (Gon adulte contre Pitou, épisode 131) : une seule attaque cinématique, en deux versions
 * (classique et ultime) qui diffèrent par la durée de charge, la puissance et l'aura.
 * <p>Le serveur mène toute la séquence (cible, dégâts, déplacements, validation) ; le client ne fait que jouer les
 * poses, les effets et la caméra, calés sur les étapes {@link Stage} que le serveur lui envoie.</p>
 * <pre>
 *  t=0        Gon se tourne vers la cible, coup de pied qui se prépare (KICK_JAJANKEN_START)
 *  t=6/8      extension de la jambe (HIT) ; contact : petit choc, la cible est lancée très haut
 *  t=8…30     la cible monte, entièrement tenue par le serveur (plus aucune IA, aucune action, aucune chute)
 *  t=34       coupe sur Gon : la charge du Jajanken commence, durée = vrai temps de charge de la version
 *  …          la cible monte en ralentissant, sans palier : son sommet est l'instant où elle commence à redescendre ;
 *             elle redescend en tournant pour arriver devant Gon pile à la fin de la charge
 *  fin charge le poing part (PUNCH), contact quelques ticks plus tard : flash, onde de choc, cible projetée au loin
 *  ensuite    classique : la cible file jusqu'au terrain (poussière, débris). Ultime : même creusement que le Jajanken
 *             ultime, et la cible file en rasant le sol sur ~46 blocs en perçant ce qui est sur son chemin, avec un
 *             sillon qui s'élargit, jusqu'à un gros cratère
 * </pre>
 * Pendant toute la séquence (et un court instant après), le lanceur et la cible n'écrasent ni ne cassent le terrain
 * par une chute, et la cible ne peut ni attaquer ni lancer de technique.
 */
public final class KickJajanken {
    /** Étapes envoyées au client (taille du {@link NenFx.Kind#KICK_STAGE}). */
    public enum Stage { ACTION, PROJECTION, CHARGE, FALL, CHARGE_END, IMPACT, FOLLOW, END }

    static final int KICK_CONTACT = 8, RECOVER_AT = 26, CHARGE_AT = 34;
    /** Descente de la cible (ticks), pile avant la fin de la charge. */
    public static final int FALL_TICKS = 30; // plan de coupe sur la cible en apesanteur : 1,5 s
    /** Dernier plan de la charge : les ticks avant le coup de poing. */
    public static final int CHARGE_END_TICKS = 10;
    /** Le poing touche quelques ticks après le début de l'animation (bras tendu). */
    public static final int PUNCH_REACH = 3;
    /** Arrêt sur image au contact du poing : la cible reste figée dans le poing avant d'être éjectée. */
    public static final int HITSTOP = 4;
    /** Traînée de fumée et d'étincelles derrière la cible éjectée. */
    static final int TRAIL_TICKS = 20;
    static final int MAX_FLIGHT = 50, END_HOLD = 14, GRACE_TICKS = 60;
    public static final double CONTACT_DISTANCE = 2.0;
    /** Hauteur du lancer (classique / ultime : la charge de l'ultime est plus longue, la cible monte plus haut). */
    static final double RISE_HEIGHT = 13.0, RISE_HEIGHT_EPIC = 18.0;
    /** Version ultime : distance de projection (blocs), durée max du vol (ticks), profondeur max du sillon sous le point de départ. */
    static final double FLIGHT_DISTANCE = 46.0, MAX_GROOVE = 1.0;
    static final int MAX_EPIC_FLIGHT = 40;
    /** Gros cratère final (rayon de la cuvette, de la sphère ouverte au-dessus). */
    static final float BIG_BOWL = 5.0f, BIG_OPEN = 3.2f;

    private static final ResourceLocation ROOT_SPEED = HxHMod.id("kick_jajanken_root_speed");
    private static final ResourceLocation ROOT_JUMP = HxHMod.id("kick_jajanken_root_jump");

    /** Séquence en cours pour un lanceur. */
    private static final class Seq {
        final Tech tech;
        final LivingEntity target;
        final Vec3 dir;          // direction horizontale du coup, figée au départ
        final float yaw;
        final float power;
        final boolean hadNoGravity, hadNoAi;
        final int punchAt, fallStart;
        long t = 0;
        long crashAt = -1;
        boolean hit, held;
        Vec3 hang, apex, contact; // point où la cible est lancée, sommet, point de contact du poing
        int blockedTicks;
        Vec3 flightFrom;          // version ultime : où la projection rasante commence

        Seq(LivingEntity caster, Tech tech, LivingEntity target, float power) {
            this.tech = tech;
            this.target = target;
            this.power = power;
            Vec3 d = target.position().subtract(caster.position());
            d = new Vec3(d.x, 0, d.z);
            this.dir = d.lengthSqr() < 1e-6 ? JajankenRock.flatLook(caster) : d.normalize();
            this.yaw = (float) (Math.toDegrees(Math.atan2(-dir.x, dir.z)));
            this.hadNoGravity = target.isNoGravity();
            this.hadNoAi = target instanceof Mob m && m.isNoAi();
            this.punchAt = CHARGE_AT + tech.chargeTicks;
            this.fallStart = punchAt - FALL_TICKS;
        }
    }

    private static final Map<LivingEntity, Seq> ACTIVE = new WeakHashMap<>();
    /** Cibles tenues par une séquence (cible → lanceur). */
    private static final Map<LivingEntity, LivingEntity> HELD = new WeakHashMap<>();
    /** Entités encore protégées des chutes destructrices un moment après la fin (heure de jeu de fin de protection). */
    private static final Map<LivingEntity, Long> GRACE = new WeakHashMap<>();

    private KickJajanken() {}

    public static boolean isActive(LivingEntity entity) {
        return ACTIVE.containsKey(entity);
    }

    /** La cible est tenue en l'air : plus d'IA, d'attaque ni de technique. */
    public static boolean isHeld(LivingEntity entity) {
        return HELD.containsKey(entity);
    }

    /** Lanceur ou cible de la cinématique (jusqu'à un moment après) : ni chute destructrice ni crevasse d'impact. */
    public static boolean shielded(LivingEntity entity) {
        if (ACTIVE.containsKey(entity) || HELD.containsKey(entity)) return true;
        Long until = GRACE.get(entity);
        return until != null && entity.level().getGameTime() <= until;
    }

    public static void registerEvents(net.neoforged.bus.api.IEventBus bus) {
        // la cible tenue ne peut rien faire : aucun coup donné pendant la mise en scène
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            if (e.getSource().getEntity() instanceof LivingEntity src && isHeld(src)) e.setCanceled(true);
        });
    }

    /** La technique (deux versions) : refuse de partir sans cible valide devant le lanceur. */
    public static final class Tech extends Technique {
        final boolean epic;
        final int chargeTicks;
        final float kickDamage, punchDamage;

        Tech(String id, boolean epic, int cost, int cooldown, int chargeTicks, float kickDamage, float punchDamage) {
            super(id, NenType.ENHANCER, cost, cooldown);
            this.epic = epic;
            this.chargeTicks = chargeTicks;
            this.kickDamage = kickDamage;
            this.punchDamage = punchDamage;
        }

        /** Durée de la charge du Jajanken (ticks), la même que la technique seule de cette version. */
        public int chargeTicks() {
            return chargeTicks;
        }

        public boolean isEpic() {
            return epic;
        }

        @Override
        public double aiRange() {
            return 3.5;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.kick_jajanken");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (isActive(caster) || isHeld(caster) || !(caster.level() instanceof ServerLevel)) return false;
            LivingEntity target = findTarget(caster);
            if (target == null) {
                HxHMod.LOGGER.info("[HxH] Kick & Jajanken : aucune cible valide devant {} (pos {} regard {}) ; proches : {}", caster.getName().getString(), caster.position(),
                        caster.getLookAngle(), caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(6), e -> e != caster).stream()
                                .map(e -> e.getName().getString() + "@" + e.position() + (Kinds.isAlly(caster, e) ? " allié" : "")).toList());
                if (caster instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("message.hxh.hatsu_no_target"), true);
                return false;
            }
            start(caster, this, target, power);
            HunterStats.get(caster).setReadyAt(id(), caster.level().getGameTime() + cooldownTicks());
            com.evandouard.hxh.nen.NenProgress.addNenXp(caster, Math.max(1, auraCost() / 4));
            return true;
        }
    }

    /** Cible valide : ennemi vivant, pas un allié ni un PNJ, devant le lanceur à moins de 4 blocs. */
    static LivingEntity findTarget(LivingEntity caster) {
        LivingEntity t = Targeting.inFront(caster, 4.0, 0.55);
        if (t == null || Kinds.isAlly(caster, t) || t instanceof com.evandouard.hxh.npc.NpcEntity || isActive(t) || isHeld(t)) return null;
        return t;
    }

    private static void start(LivingEntity caster, Tech tech, LivingEntity target, float power) {
        Seq s = new Seq(caster, tech, target, power);
        ACTIVE.put(caster, s);
        root(caster, true);
        face(caster, s);
        CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_START);
        stage(caster, s, Stage.ACTION, 0);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    // ---------- Aides ----------

    private static void root(LivingEntity e, boolean on) {
        modifier(e.getAttribute(Attributes.MOVEMENT_SPEED), ROOT_SPEED, on);
        modifier(e.getAttribute(Attributes.JUMP_STRENGTH), ROOT_JUMP, on);
    }

    private static void modifier(AttributeInstance a, ResourceLocation id, boolean on) {
        if (a == null) return;
        a.removeModifier(id);
        if (on) a.addTransientModifier(new AttributeModifier(id, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Tourne le lanceur vers la cible (et verrouille son regard pour un joueur : la souris ne dévie pas le coup). */
    private static void face(LivingEntity caster, Seq s) {
        caster.setYRot(s.yaw);
        caster.setYHeadRot(s.yaw);
        caster.yBodyRot = s.yaw;
        caster.setXRot(0f);
        if (caster instanceof ServerPlayer p && p.connection != null) {
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), s.yaw, 0f);
        }
    }

    private static void stage(LivingEntity caster, Seq s, Stage st, int duration) {
        if (caster.level() instanceof ServerLevel level) {
            NenFx.send(level, NenFx.Kind.KICK_STAGE, caster, s.target, s.target.position().add(caster.position()).scale(0.5), st.ordinal(), 0xFFFFFFFF, duration);
        }
    }

    /** Met la cible exactement à cet endroit, immobile (le serveur est seul maître de sa position). */
    private static void holdAt(Seq s, Vec3 pos, float yaw) {
        LivingEntity t = s.target;
        t.fallDistance = 0;
        t.setDeltaMovement(Vec3.ZERO);
        t.setYRot(yaw);
        t.setYHeadRot(yaw);
        t.yBodyRot = yaw;
        if (t instanceof ServerPlayer p && p.connection != null) {
            p.connection.teleport(pos.x, pos.y, pos.z, yaw, 0f);
        } else {
            t.setPos(pos.x, pos.y, pos.z);
            t.hurtMarked = true;
        }
    }

    private static void grab(LivingEntity caster, Seq s) {
        LivingEntity t = s.target;
        s.held = true;
        HELD.put(t, caster);
        t.setNoGravity(true);
        if (t instanceof Mob m) {
            m.setNoAi(true);
            m.getNavigation().stop();
            m.setTarget(null);
        }
    }

    private static void release(Seq s) {
        LivingEntity t = s.target;
        if (!s.held) return;
        s.held = false;
        HELD.remove(t);
        t.setNoGravity(s.hadNoGravity);
        if (t instanceof Mob m) m.setNoAi(s.hadNoAi);
    }

    private static double ease3(double x) {
        x = Math.max(0, Math.min(1, x));
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static double smooth(double x) {
        x = Math.max(0, Math.min(1, x));
        return x * x * (3 - 2 * x);
    }

    // ---------- Séquence (chaque tick, serveur) ----------

    public static void tickAll() {
        if (ACTIVE.isEmpty()) return;
        List<LivingEntity> done = new ArrayList<>();
        for (Map.Entry<LivingEntity, Seq> e : ACTIVE.entrySet()) {
            LivingEntity caster = e.getKey();
            Seq s = e.getValue();
            // annulation propre : lanceur ou cible morts, disparus (déconnexion) ou changés de monde
            if (!caster.isAlive() || caster.isRemoved() || s.target.isRemoved() || s.target.level() != caster.level()
                    || (!s.target.isAlive() && !s.hit) || (caster instanceof ServerPlayer sp && sp.hasDisconnected())) {
                done.add(caster);
                continue;
            }
            step(caster, s);
            if (s.crashAt >= 0 && s.t >= s.crashAt + END_HOLD) done.add(caster);
            s.t++;
        }
        for (LivingEntity c : done) finish(c);
    }

    private static void step(LivingEntity caster, Seq s) {
        ServerLevel level = (ServerLevel) caster.level();
        long t = s.t;
        Tech tech = s.tech;
        long hitAt = s.punchAt + PUNCH_REACH;
        // Gon reste planté au sol
        caster.setDeltaMovement(0, Math.min(0, caster.getDeltaMovement().y), 0);
        caster.fallDistance = 0;

        if (t == 6) CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_HIT);
        if (t == KICK_CONTACT) kickContact(caster, s, level);
        if (t == KICK_CONTACT + 1) stage(caster, s, Stage.PROJECTION, 0);
        if (t == RECOVER_AT) CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_RECOVER);
        if (t == CHARGE_AT) { // coupe : retour sur Gon, garde, charge complète du Jajanken
            face(caster, s);
            CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_CHARGE);
            stage(caster, s, Stage.CHARGE, tech.chargeTicks - FALL_TICKS);
            NenFx.send(level, NenFx.Kind.JAJANKEN_CHARGE, caster, null, caster.position(), tech.epic ? 3f : 1f, 0xFFFFFFFF, tech.chargeTicks + 40);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
        if (t == s.fallStart) stage(caster, s, Stage.FALL, FALL_TICKS);
        if (t == s.punchAt - CHARGE_END_TICKS) stage(caster, s, Stage.CHARGE_END, CHARGE_END_TICKS + PUNCH_REACH);
        if (t == s.punchAt) {
            NenFx.clearFx(caster);
            face(caster, s);
            CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_PUNCH);
        }

        long launchAt = hitAt + HITSTOP;
        if (s.held && t > KICK_CONTACT && t < hitAt) controlTarget(caster, s, t);
        else if (s.held && t >= hitAt && t < launchAt) { // hitstop : tout est figé au contact
            holdAt(s, s.contact, s.yaw + 180f);
            s.target.setDeltaMovement(Vec3.ZERO);
        }
        if (t == hitAt) punchContact(caster, s, level);
        if (t == launchAt) launch(caster, s, level);
        if (s.hit && t >= launchAt && (tech.epic || t - launchAt < TRAIL_TICKS) && s.crashAt < 0) trail(level, s.target); // traînée sur tout le vol
        if (s.hit && t >= launchAt && s.crashAt < 0) {
            if (tech.epic) epicFlight(caster, s, level);
            else trackFlight(caster, s, level);
        }
    }

    /** Lecture du choc au sol : couronne de poussière et débris du bloc sous le point de contact (aucun bloc n'est détruit). */
    private static void groundImpact(ServerLevel level, LivingEntity caster, Seq s) {
        Vec3 c = s.contact;
        BlockPos below = BlockPos.containing(c.x, caster.getY() - 0.5, c.z);
        BlockState st = level.getBlockState(below);
        if (st.isAir()) return;
        Vec3 at = new Vec3(c.x, below.getY() + 1.05, c.z);
        int color = st.getMapColor(level, below).col;
        NenFx.send(level, NenFx.Kind.DEBRIS, null, null, at, 28f, 0xFF000000 | color, 24);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 90, 1.4, 0.15, 1.4, 0.45);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.1, at.z, 40, 1.8, 0.05, 1.8, 0.12);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.1, at.z, 30, 1.6, 0.1, 1.6, 0.08);
    }

    /** Coup de pied : petit choc, dégâts modestes, la cible est saisie et lancée très haut. */
    private static void kickContact(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        Kinds.hurt(caster, target, s.tech.kickDamage * s.power);
        grab(caster, s);
        s.hang = target.position();
        // sommet : très haut, sans traverser un plafond
        double rise = s.tech.epic ? RISE_HEIGHT_EPIC : RISE_HEIGHT;
        double top = s.hang.y + rise;
        var hit = level.clip(new net.minecraft.world.level.ClipContext(s.hang.add(0, target.getBbHeight(), 0),
                s.hang.add(0, target.getBbHeight() + rise, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, target));
        // si le monde est destructible, la cible perce les plafonds en montant ; sinon elle s'arrête sous le plafond
        if (!HxHGameRules.canDestroy(level) && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) top = Math.max(s.hang.y + 0.8, hit.getLocation().y - target.getBbHeight() - 0.3);
        s.apex = new Vec3(s.hang.x, top, s.hang.z);
        // point de contact du poing : devant Gon, le milieu du corps de la cible à hauteur du poing
        Vec3 g = caster.position();
        double feet = g.y + 1.1 - target.getBbHeight() * 0.5;
        s.contact = new Vec3(g.x + s.dir.x * CONTACT_DISTANCE, feet, g.z + s.dir.z * CONTACT_DISTANCE);
        Vec3 at = target.getBoundingBox().getCenter();
        NenFx.send(level, NenFx.Kind.JAJANKEN_STRIKE, caster, target, at, 10f, NenFx.ENHANCER, 10); // petit contact, pas de grosse aura
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    /**
     * Cible entièrement tenue : elle monte très haut, ralentie sans jamais s'arrêter (comme un objet lancé), atteint son
     * sommet à l'instant où la descente commence, puis redescend en tournant pour arriver devant Gon pile à la fin de la
     * charge. Aucun palier en l'air, aucune autre force ne s'exerce sur elle.
     */
    private static void controlTarget(LivingEntity caster, Seq s, long t) {
        if (t < s.fallStart) { // montée : décélération continue, vitesse nulle au sommet
            double u = (t - KICK_CONTACT + 1) / (double) (s.fallStart - KICK_CONTACT);
            // décollage très vif puis ralentissement exponentiel jusqu'au sommet ; la trajectoire est un arc (la cible est
            // d'abord chassée en arrière puis revient au-dessus du point de départ), pas une verticale
            double k = (1 - Math.exp(-4.0 * u)) / (1 - Math.exp(-4.0));
            double arc = Math.sin(Math.PI * Math.min(1.0, k * 1.0)) * 1.6;
            Vec3 at = s.hang.lerp(s.apex, k).add(s.dir.x * arc, 0, s.dir.z * arc);
            holdAt(s, at, s.yaw + 180f);
            // la cible défonce ce qui se trouve au-dessus d'elle (plafonds, branches, toits) ; pas le sol de départ
            if (caster.level() instanceof ServerLevel lv && HxHGameRules.canDestroy(lv) && at.y > s.hang.y + 1.5)
                Impacts.crater(lv, at.add(0, s.target.getBbHeight() * 0.5, 0), 1.7f, caster);
        } else { // redescente accélérée, en tournant, jusqu'au point de contact
            double f = (t - s.fallStart + 1) / (double) FALL_TICKS;
            double y = s.apex.y + (s.contact.y - s.apex.y) * f * f;
            double h = smooth(f * 1.15);
            double x = s.apex.x + (s.contact.x - s.apex.x) * h;
            double z = s.apex.z + (s.contact.z - s.apex.z) * h;
            float turn = (float) (720.0 * (1.0 - smooth(f)));
            holdAt(s, new Vec3(x, y, z), s.yaw + 180f - turn);
        }
    }

    /** Le poing touche : dégâts, flash, onde de choc, cible projetée à l'horizontale. */
    private static void punchContact(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        // le poing touche physiquement : la cible est déjà pile à portée (fin de la descente)
        holdAt(s, s.contact, s.yaw + 180f);
        Kinds.hurt(caster, target, s.tech.punchDamage * s.power);
        // pas de creusement « classique » : la destruction vient uniquement de l'éjection (cratères le long de la trajectoire)
        s.hit = true;
        Vec3 at = target.getBoundingBox().getCenter();
        NenFx.send(level, NenFx.Kind.JAJANKEN_STRIKE, caster, target, at, s.tech.epic ? 13f : 11f, 0xFFFFFFFF, 26); // flash, rayons courts, onde, particules
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.4f, 0.55f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6f, 0.7f);
        groundImpact(level, caster, s);
        stage(caster, s, Stage.IMPACT, 0);
        NenTasks.later(10, () -> {
            if (ACTIVE.get(caster) == s) stage(caster, s, Stage.FOLLOW, 0);
        });
    }

    /** Fin du hitstop : la cible est éjectée (vitesse posée directement, hurt() seul serait écrasé par la friction). */
    private static void launch(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        Impacts.cancelFreeze(target); // l'image d'impact du coup (palier dévastateur) clouerait la cible sur place
        Impacts.cancelFreeze(caster);
        if (!target.isAlive()) { // morte pendant le hitstop : rien à éjecter, la séquence se termine
            s.crashAt = s.t;
            return;
        }
        if (s.tech.epic) {
            // ultime : le serveur mène la cible position par position (la physique, le recul et les règles de stats ne comptent plus)
            s.flightFrom = target.position();
            s.blockedTicks = 0;
            HxHMod.LOGGER.info("[HxH] Kick & Jajanken : éjection de {} depuis {} vers {}", target.getName().getString(), s.flightFrom, s.dir);
        } else {
            release(s);
            target.setDeltaMovement(s.dir.x * 2.8, 0.45, s.dir.z * 2.8);
        }
        target.hurtMarked = true;
    }

    /** Traînée de la cible éjectée : fumée blanche et étincelles dorées (sans elle, la cible disparaît trop vite de l'écran). */
    private static void trail(ServerLevel level, LivingEntity target) {
        Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 5, 0.25, 0.3, 0.25, 0.02);
        level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0.01);
        level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y, c.z, 6, 0.35, 0.35, 0.35, 0.4);
    }

    /** Suit la cible projetée jusqu'à sa collision avec le terrain, puis poussière et débris (une seule fois). */
    private static void trackFlight(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        long since = s.t - (s.punchAt + PUNCH_REACH + HITSTOP);
        if (Impacts.isFrozen(target)) Impacts.cancelFreeze(target);
        target.fallDistance = 0;
        boolean crashed = since >= 3 && (target.horizontalCollision || target.onGround() || target.verticalCollision);
        if (!crashed && since < MAX_FLIGHT) return;
        s.crashAt = s.t;
        crashEffects(level, target, s, 1f);
    }

    /**
     * Version ultime : la cible file droit devant en rasant le sol, comme une météorite qui s'écrase presque à
     * l'horizontale. Elle est menée position par position (comme pendant la montée et la chute) : ni friction, ni recul
     * annulé par une règle, ni gel ne peuvent la retenir. Devant elle, le conduit est creusé (blocs détruits à hauteur du
     * corps, de plus en plus large) ; un obstacle qui résiste l'arrête. Au bout, un gros cratère.
     */
    private static void epicFlight(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity t = s.target;
        long since = s.t - (s.punchAt + PUNCH_REACH + HITSTOP);
        if (Impacts.isFrozen(t)) Impacts.cancelFreeze(t); // jamais figée pendant le vol
        t.fallDistance = 0;
        Vec3 pos = t.position();
        double traveled = pos.subtract(s.flightFrom).dot(s.dir);
        double p = Math.max(0, Math.min(1, traveled / FLIGHT_DISTANCE));
        double v = 3.6 - 1.8 * p; // elle ralentit en frottant
        Vec3 step = s.dir.scale(v);
        if (HxHGameRules.canDestroy(level)) {
            Vec3 body = pos.add(0, t.getBbHeight() * 0.5, 0);
            float r = (float) (1.5 + 0.7 * p);
            int broken = 0;
            for (double d = 0; d <= v + 1.5; d += 1.0) broken += Impacts.crater(level, body.add(s.dir.scale(d)), r, caster);
            if (broken >= 10 && since % 4 == 0) { // choc localisé : la cible vient d'enfoncer une paroi, un arbre, un toit
                Vec3 hit = body.add(s.dir.scale(1.5));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(hit).below())), hit.x, hit.y, hit.z, 40, 1.0, 1.0, 1.0, 0.3);
                level.sendParticles(ParticleTypes.POOF, hit.x, hit.y, hit.z, 14, 1.0, 1.0, 1.0, 0.1);
                level.playSound(null, hit.x, hit.y, hit.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2f, 1.0f);
            }
        }
        boolean free = level.noCollision(t, t.getBoundingBox().move(step));
        s.blockedTicks = free ? 0 : s.blockedTicks + 1;
        if (since % 3 == 0) {
            HxHMod.LOGGER.info("[HxH] Kick & Jajanken : vol +{} pos={} parcouru={} libre={} bloqué={}", since, pos, String.format("%.1f", traveled), free, s.blockedTicks);
        }
        // un obstacle qui résiste (ou une destruction interdite) arrête le vol ; un obstacle en cours de destruction, non
        if (traveled >= FLIGHT_DISTANCE || s.blockedTicks >= 5 || since >= MAX_EPIC_FLIGHT) {
            s.crashAt = s.t;
            // cratère seulement si la cible touche réellement le sol (ou une paroi qui résiste) ; en plein vol, au-dessus du vide
            // ou de l'eau, rien n'est creusé : simple nuage de poussière. Jamais sous les pieds de Gon.
            boolean ground = false;
            for (int dy = 0; dy <= 3 && !ground; dy++) {
                BlockState below = level.getBlockState(BlockPos.containing(pos.x, pos.y - dy - 0.1, pos.z));
                ground = !below.isAir() && below.getFluidState().isEmpty();
            }
            boolean far = pos.distanceTo(caster.position()) > 12;
            if (HxHGameRules.canDestroy(level) && far && ground) {
                Impacts.bowl(level, pos, BIG_BOWL, caster);
                Impacts.crater(level, pos.add(0, t.getBbHeight() * 0.5 + 0.5, 0), BIG_OPEN, caster);
            }
            crashEffects(level, t, s, ground ? 2.5f : s.blockedTicks >= 5 ? 1.8f : 1.0f);
            return;
        }
        if (free) holdAt(s, new Vec3(pos.x + step.x, s.flightFrom.y, pos.z + step.z), s.yaw + 180f);
        BlockState st = level.getBlockState(t.blockPosition().below());
        if (!st.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), t.getX(), t.getY() + 0.2, t.getZ(), 14, 0.8, 0.3, 0.8, 0.25);
            level.sendParticles(ParticleTypes.POOF, t.getX(), t.getY() + 0.3, t.getZ(), 3, 0.6, 0.2, 0.6, 0.05);
        }
    }

    /** Poussière, débris, sons et cloche du point d'écrasement ({@code scale} : 1 = normal, plus = cratère plus gros). */
    private static void crashEffects(ServerLevel level, LivingEntity target, Seq s, float scale) {
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.4, 0);
        BlockPos pos = BlockPos.containing(target.getX() + s.dir.x * 0.8, target.getY() + target.getBbHeight() * 0.4, target.getZ() + s.dir.z * 0.8);
        BlockState st = level.getBlockState(pos);
        if (st.isAir()) st = level.getBlockState(target.blockPosition().below());
        if (st.isAir()) st = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        int color = st.getMapColor(level, pos).col;
        NenFx.send(level, NenFx.Kind.DEBRIS, null, null, at, 60f * scale, 0xFF000000 | color, 30);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, (int) (120 * scale), 1.2 * scale, 0.8 * scale, 1.2 * scale, 0.35);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, (int) (50 * scale), 1.0 * scale, 0.5, 1.0 * scale, 0.25);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, (int) (40 * scale), 1.4 * scale, 0.6, 1.4 * scale, 0.15);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2f, 0.6f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1f, 0.5f);
        target.setDeltaMovement(Vec3.ZERO);
        target.hurtMarked = true;
    }

    /** Fin (normale ou annulée) : tout est remis en état, la caméra revient. */
    private static void finish(LivingEntity caster) {
        Seq s = ACTIVE.remove(caster);
        if (s == null) return;
        root(caster, false);
        release(s);
        s.target.fallDistance = 0;
        long until = caster.level().getGameTime() + GRACE_TICKS;
        GRACE.put(caster, until);
        GRACE.put(s.target, until);
        NenFx.clearFx(caster);
        if (caster.isAlive()) CombatAnimations.play(caster, CombatAnim.STOP);
        if (caster.level() instanceof ServerLevel level) {
            NenFx.send(level, NenFx.Kind.KICK_STAGE, caster, s.target, caster.position(), Stage.END.ordinal(), 0xFFFFFFFF, 0);
        }
    }

    /** Arrêt immédiat (techniques annulées par ailleurs). */
    public static void cancel(LivingEntity caster) {
        finish(caster);
    }
}
