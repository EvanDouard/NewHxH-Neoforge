package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHMod;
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
 * Kick &amp; Jajanken (Gon adulte contre Pitou, épisode 131) : une seule attaque cinématique.
 * <p>Le serveur mène toute la séquence (cible, dégâts, déplacements, validation) ; le client ne fait que jouer les
 * poses, les effets et la caméra, calés sur les étapes {@link Stage} que le serveur lui envoie.</p>
 * <pre>
 *  t=0   Gon se tourne vers la cible, coup de pied qui se prépare (KICK_JAJANKEN_START)
 *  t=6   extension de la jambe (KICK_JAJANKEN_HIT) ; t=8 contact : petit choc, cible projetée vers le haut
 *  t=8…  la cible monte, ralentie et tenue en l'air (caméra qui la suit) ; t=26 pied reposé (RECOVER)
 *  t=34  coupe sur Gon : garde, charge du poing (CHARGE), la cible redescend devant lui, aura qui explose très bref
 *  t=62  poing (PUNCH) ; t=63 contact : flash, onde de choc, cible projetée à l'horizontale
 *  t=63… la cible file jusqu'au terrain : poussière et débris, puis fin de la cinématique
 * </pre>
 */
public final class KickJajanken {
    /** Étapes envoyées au client (taille du {@link NenFx.Kind#KICK_STAGE}). */
    public enum Stage { ACTION, PROJECTION, CHARGE, IMPACT, FOLLOW, END }

    static final int KICK_CONTACT = 8, RECOVER_AT = 26, CHARGE_AT = 34, PUNCH_AT = 62, HIT_AT = 63;
    /** Durée de la charge visible (ticks) : l'aura explose très bref vers la fin. */
    public static final int CHARGE_TICKS = PUNCH_AT - CHARGE_AT;
    static final int MAX_FLIGHT = 50, END_HOLD = 14;
    public static final double CONTACT_DISTANCE = 2.0;
    static final float KICK_DAMAGE = 6f, PUNCH_DAMAGE = 60f;

    private static final ResourceLocation ROOT_SPEED = HxHMod.id("kick_jajanken_root_speed");
    private static final ResourceLocation ROOT_JUMP = HxHMod.id("kick_jajanken_root_jump");

    /** Séquence en cours pour un lanceur. */
    private static final class Seq {
        final LivingEntity target;
        final Vec3 dir;          // direction horizontale du coup, figée au départ
        final float yaw;
        final float power;
        final boolean targetHadNoGravity;
        long t = 0;
        long crashAt = -1;
        boolean hit;
        Vec3 start;

        Seq(LivingEntity caster, LivingEntity target, float power) {
            this.target = target;
            this.power = power;
            Vec3 d = target.position().subtract(caster.position());
            d = new Vec3(d.x, 0, d.z);
            this.dir = d.lengthSqr() < 1e-6 ? JajankenRock.flatLook(caster) : d.normalize();
            this.yaw = (float) (Math.toDegrees(Math.atan2(-dir.x, dir.z)));
            this.targetHadNoGravity = target.isNoGravity();
        }
    }

    private static final Map<LivingEntity, Seq> ACTIVE = new WeakHashMap<>();

    private KickJajanken() {}

    public static boolean isActive(LivingEntity entity) {
        return ACTIVE.containsKey(entity);
    }

    /** La technique : refuse de partir sans cible valide devant le lanceur. */
    public static final class Tech extends Technique {
        Tech(String id, int cost, int cooldown) {
            super(id, NenType.ENHANCER, cost, cooldown);
        }

        @Override
        public boolean isUltimate() {
            return true;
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
            if (isActive(caster) || !(caster.level() instanceof ServerLevel)) return false;
            LivingEntity target = findTarget(caster);
            if (target == null) {
                if (caster instanceof ServerPlayer p) p.displayClientMessage(Component.translatable("message.hxh.hatsu_no_target"), true);
                return false;
            }
            start(caster, target, power);
            HunterStats.get(caster).setReadyAt(id(), caster.level().getGameTime() + cooldownTicks());
            com.evandouard.hxh.nen.NenProgress.addNenXp(caster, Math.max(1, auraCost() / 4));
            return true;
        }
    }

    /** Cible valide : ennemi vivant, pas un allié ni un PNJ, devant le lanceur à moins de 4 blocs. */
    static LivingEntity findTarget(LivingEntity caster) {
        LivingEntity t = Targeting.inFront(caster, 4.0, 0.55);
        if (t == null || Kinds.isAlly(caster, t) || t instanceof com.evandouard.hxh.npc.NpcEntity || isActive(t)) return null;
        return t;
    }

    private static void start(LivingEntity caster, LivingEntity target, float power) {
        Seq s = new Seq(caster, target, power);
        s.start = caster.position();
        ACTIVE.put(caster, s);
        root(caster, true);
        face(caster, s);
        CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_START);
        stage(caster, s, Stage.ACTION);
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

    private static void stage(LivingEntity caster, Seq s, Stage st) {
        if (caster.level() instanceof ServerLevel level) {
            NenFx.send(level, NenFx.Kind.KICK_STAGE, caster, s.target, s.target.position().add(caster.position()).scale(0.5), st.ordinal(), 0xFFFFFFFF, 4);
        }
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
            if (s.t > HIT_AT && s.crashAt >= 0 && s.t >= s.crashAt + END_HOLD) done.add(caster);
            s.t++;
        }
        for (LivingEntity c : done) finish(c);
    }

    private static void step(LivingEntity caster, Seq s) {
        ServerLevel level = (ServerLevel) caster.level();
        LivingEntity target = s.target;
        long t = s.t;
        // Gon reste planté au sol
        caster.setDeltaMovement(0, Math.min(0, caster.getDeltaMovement().y), 0);

        if (t == 6) CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_HIT);
        if (t == KICK_CONTACT) kickContact(caster, s, level);
        if (t == KICK_CONTACT + 1) stage(caster, s, Stage.PROJECTION);
        if (t == RECOVER_AT) CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_RECOVER);
        if (t == CHARGE_AT) { // coupe : retour sur Gon, garde, charge
            face(caster, s);
            CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_CHARGE);
            stage(caster, s, Stage.CHARGE);
            NenFx.send(level, NenFx.Kind.JAJANKEN_CHARGE, caster, null, caster.position(), 3f, 0xFFFFFFFF, CHARGE_TICKS + 40);
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
        if (t == PUNCH_AT) {
            NenFx.clearFx(caster);
            CombatAnimations.play(caster, CombatAnim.KICK_JAJANKEN_PUNCH);
            stage(caster, s, Stage.IMPACT);
        }

        if (t > KICK_CONTACT && t < HIT_AT) controlTarget(caster, s, t);
        if (t == HIT_AT) punchContact(caster, s, level);
        if (s.hit && s.crashAt < 0) trackFlight(caster, s, level);
    }

    /** Coup de pied : petit choc, dégâts modestes, la cible est projetée vers le haut. */
    private static void kickContact(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        Kinds.hurt(caster, target, KICK_DAMAGE * s.power);
        target.setNoGravity(true);
        target.setDeltaMovement(s.dir.x * 0.15, 0.75, s.dir.z * 0.15);
        target.hurtMarked = true;
        Vec3 at = target.getBoundingBox().getCenter();
        NenFx.send(level, NenFx.Kind.JAJANKEN_STRIKE, caster, target, at, 10f, NenFx.ENHANCER, 10); // petit contact, pas de grosse aura
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.2f, 0.7f);
    }

    /**
     * Cible tenue pour la mise en scène : elle monte en ralentissant, flotte, puis redescend en glissant jusqu'à portée de
     * poing devant Gon (milieu du buste à hauteur du poing).
     */
    private static void controlTarget(LivingEntity caster, Seq s, long t) {
        LivingEntity target = s.target;
        target.fallDistance = 0;
        if (t < RECOVER_AT) { // montée : la vitesse décroît jusqu'à presque zéro
            double k = 1.0 - (t - KICK_CONTACT) / (double) (RECOVER_AT - KICK_CONTACT);
            target.setDeltaMovement(target.getDeltaMovement().x * 0.8, 0.02 + 0.55 * k * k, target.getDeltaMovement().z * 0.8);
        } else { // redescente vers le point de contact, devant Gon
            Vec3 p = caster.position().add(s.dir.scale(CONTACT_DISTANCE));
            Vec3 to = p.subtract(target.position());
            double ease = Math.min(1.0, 0.18 + 0.05 * (t - RECOVER_AT));
            Vec3 v = to.scale(ease * 0.4);
            double max = 1.2;
            if (v.length() > max) v = v.normalize().scale(max);
            target.setDeltaMovement(v);
        }
        target.hurtMarked = true;
    }

    /** Le poing touche : dégâts, flash, onde de choc, cible projetée à l'horizontale. */
    private static void punchContact(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        // le poing touche physiquement : on ramène la cible pile à portée si la mise en scène l'a laissée à côté
        Vec3 p = caster.position().add(s.dir.scale(CONTACT_DISTANCE));
        if (target.position().distanceTo(p) > 0.8) {
            Vec3 delta = p.subtract(target.position());
            if (level.noCollision(target, target.getBoundingBox().move(delta))) target.teleportTo(p.x, p.y, p.z);
        }
        target.setNoGravity(s.targetHadNoGravity);
        Kinds.hurt(caster, target, PUNCH_DAMAGE * s.power);
        target.setDeltaMovement(s.dir.x * 3.4, 0.22, s.dir.z * 3.4);
        target.hurtMarked = true;
        s.hit = true;
        Vec3 at = target.getBoundingBox().getCenter();
        NenFx.send(level, NenFx.Kind.JAJANKEN_STRIKE, caster, target, at, 13f, 0xFFFFFFFF, 26); // flash, rayons courts, onde, particules
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.4f, 0.55f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6f, 0.7f);
        NenFx.send(level, NenFx.Kind.KICK_STAGE, caster, target, at, Stage.FOLLOW.ordinal(), 0xFFFFFFFF, 4);
    }

    /** Suit la cible projetée jusqu'à sa collision avec le terrain, puis poussière et débris (une seule fois). */
    private static void trackFlight(LivingEntity caster, Seq s, ServerLevel level) {
        LivingEntity target = s.target;
        long since = s.t - HIT_AT;
        target.fallDistance = 0;
        boolean crashed = since >= 3 && (target.horizontalCollision || target.onGround() || target.verticalCollision);
        if (!crashed && since < MAX_FLIGHT) {
            // la vitesse initiale s'amortit à peine : la cible file droit vers le terrain
            Vec3 v = target.getDeltaMovement();
            if (since > 0 && since < 14) {
                target.setDeltaMovement(v.x * 1.0, v.y - 0.01, v.z * 1.0);
                target.hurtMarked = true;
            }
            return;
        }
        s.crashAt = s.t;
        Vec3 at = target.position().add(0, target.getBbHeight() * 0.4, 0);
        BlockPos pos = BlockPos.containing(target.getX() + s.dir.x * 0.8, target.getY() + target.getBbHeight() * 0.4, target.getZ() + s.dir.z * 0.8);
        BlockState st = level.getBlockState(pos);
        if (st.isAir()) st = level.getBlockState(target.blockPosition().below());
        if (st.isAir()) st = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        int color = st.getMapColor(level, pos).col;
        NenFx.send(level, NenFx.Kind.DEBRIS, null, null, at, 60f, 0xFF000000 | color, 30);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 120, 1.2, 0.8, 1.2, 0.35);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 50, 1.0, 0.5, 1.0, 0.25);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 40, 1.4, 0.6, 1.4, 0.15);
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
        s.target.setNoGravity(s.targetHadNoGravity);
        NenFx.clearFx(caster);
        if (caster.isAlive()) CombatAnimations.play(caster, CombatAnim.STOP);
        if (caster.level() instanceof ServerLevel level) {
            NenFx.send(level, NenFx.Kind.KICK_STAGE, caster, s.target, caster.position(), Stage.END.ordinal(), 0xFFFFFFFF, 4);
        }
    }

    /** Arrêt immédiat (techniques annulées par ailleurs). */
    public static void cancel(LivingEntity caster) {
        finish(caster);
    }
}
