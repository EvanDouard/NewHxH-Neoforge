package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.combat.CombatAnimations;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Jajanken : Pierre, nouvelle version. Une technique de corps à corps, sans projectile.
 * <ul>
 *   <li><b>Charge</b> : on maintient la touche. L'aura du corps descend (et avec elle la protection : les coups
 *   reçus font plus mal), puis un petit cercle d'aura apparaît dans le poing. On avance seulement à pas lents, en garde, prêt à frapper.</li>
 *   <li><b>Frappe</b> : au relâchement, le poing part tout droit devant ({@link #REACH} blocs). Plus la charge a duré,
 *   plus les dégâts sont forts.</li>
 *   <li><b>Version ultime</b> : la charge est plus longue, la sphère devient blanche et éblouissante, et la frappe
 *   creuse le sol et tout ce qui est derrière en un long coin (avec ou sans ennemi touché). La version classique ne
 *   détruit rien pour le moment.</li>
 * </ul>
 */
public final class JajankenRock {
    /** Portée du poing, en blocs. */
    public static final double REACH = 2.0;
    /** Ticks pendant lesquels l'aura du corps se retire vers le poing (et la protection avec elle). */
    public static final int RETREAT_TICKS = 24;
    /** Surcroît de dégâts reçus quand l'aura est entièrement partie dans le poing. */
    static final float EXPOSED = 0.4f;
    /** Part des dégâts reçue par les cibles secondaires (la cible principale prend le plein tarif). */
    /** Part de vitesse perdue pendant la charge : marche lente (25 % de la vitesse), jamais de sprint ni de saut. */
    static final double SLOW = 0.75;
    static final float SECONDARY_SHARE = 0.5f;

    private static final ResourceLocation ROOT_SPEED = HxHMod.id("jajanken_root_speed");
    private static final ResourceLocation ROOT_JUMP = HxHMod.id("jajanken_root_jump");

    private record Hold(Tech technique, float power, long start) {}

    private static final Map<LivingEntity, Hold> HOLDING = new WeakHashMap<>();

    private JajankenRock() {}

    /** La technique (classique ou ultime). */
    public static final class Tech extends Technique {
        final boolean epic;
        /** Main du Jajanken : Pierre (coup de poing) ou Ciseaux (fil à travers l'adversaire). Même charge pour les deux. */
        final Jajanken.Hand hand;
        /** Durée de charge complète (ticks), dégâts sans charge et à charge pleine. */
        final int chargeTicks;
        final float minDamage, maxDamage;

        Tech(String id, Jajanken.Hand hand, NenType category, boolean epic, int cost, int cooldown, int chargeTicks, float minDamage, float maxDamage) {
            super(id, category, cost, cooldown);
            this.hand = hand;
            this.epic = epic;
            this.chargeTicks = chargeTicks;
            this.minDamage = minDamage;
            this.maxDamage = maxDamage;
        }

        public boolean isEpic() {
            return epic;
        }

        public int chargeTicks() {
            return chargeTicks;
        }

        @Override
        public boolean isUltimate() {
            return epic || super.isUltimate();
        }

        @Override
        public boolean isCharged() {
            return true;
        }

        public Jajanken.Hand hand() {
            return hand;
        }

        @Override
        public double aiRange() {
            return hand == Jajanken.Hand.SCISSORS ? 5.0 : REACH + 0.6;
        }

        @Override
        public Component conditions() {
            if (hand == Jajanken.Hand.SCISSORS) {
                return Component.translatable("technique.hxh.cond.dash", chargeTicks / 20,
                        (int) JajankenScissors.distance(epic, 0f), (int) JajankenScissors.distance(epic, 1f));
            }
            return Component.translatable("technique.hxh.cond.fist", chargeTicks / 20, (int) REACH);
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            start(caster, this, power);
            return true;
        }
    }

    // ---------- Charge ----------

    public static boolean isHolding(LivingEntity entity) {
        return HOLDING.containsKey(entity);
    }

    /** Charge en cours de 0 à 1, ou -1 sans charge. */
    public static float charge(LivingEntity entity) {
        Hold h = HOLDING.get(entity);
        if (h == null) return -1f;
        return Math.min(1f, (entity.level().getGameTime() - h.start()) / (float) h.technique().chargeTicks);
    }

    /** Part d'aura déjà retirée du corps (0 à 1) : la protection baisse d'autant. */
    public static float retreat(LivingEntity entity) {
        Hold h = HOLDING.get(entity);
        if (h == null) return 0f;
        return Math.min(1f, (entity.level().getGameTime() - h.start()) / (float) RETREAT_TICKS);
    }

    private static void start(LivingEntity entity, Tech tech, float power) {
        if (HOLDING.containsKey(entity)) return;
        HOLDING.put(entity, new Hold(tech, power, entity.level().getGameTime()));
        root(entity, true);
        Jajanken.begin(entity, tech.hand(), tech.epic, tech.chargeTicks + 40); // même début pour tous les Jajanken : voix, garde, aura au poing
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 0.6f, tech.epic ? 0.8f : 1.5f);
    }

    /** Fige sur place : vitesse et saut à zéro. */
    private static void root(LivingEntity entity, boolean on) {
        modifier(entity.getAttribute(Attributes.MOVEMENT_SPEED), ROOT_SPEED, on, -SLOW);
        modifier(entity.getAttribute(Attributes.JUMP_STRENGTH), ROOT_JUMP, on, -1.0);
    }

    private static void modifier(AttributeInstance a, ResourceLocation id, boolean on, double amount) {
        if (a == null) return;
        a.removeModifier(id);
        if (on) a.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Chaque tick (serveur) : le corps reste figé, le coup part tout seul un peu après la charge pleine. */
    public static void tickAll() {
        if (HOLDING.isEmpty()) return;
        List<LivingEntity> done = new ArrayList<>();
        for (Map.Entry<LivingEntity, Hold> e : HOLDING.entrySet()) {
            LivingEntity entity = e.getKey();
            Hold h = e.getValue();
            if (!entity.isAlive()) {
                done.add(entity);
                continue;
            }
            long held = entity.level().getGameTime() - h.start();
            entity.setSprinting(false);
            entity.setDeltaMovement(entity.getDeltaMovement().x, Math.min(0, entity.getDeltaMovement().y), entity.getDeltaMovement().z);
            if (held % 12 == 0 && held > 0) {
                float k = Math.min(1f, held / (float) h.technique().chargeTicks);
                entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(),
                        SoundSource.PLAYERS, 0.35f, 0.6f + 1.2f * k);
            }
            boolean mobDone = !(entity instanceof Player) && held >= h.technique().chargeTicks * 0.8f;
            if (held >= h.technique().chargeTicks + 20 || mobDone) done.add(entity);
        }
        for (LivingEntity entity : done) release(entity);
    }

    /** Frappé (dégâts réels) pendant la charge : elle s'interrompt, rien n'est frappé, la recharge démarre à moitié. */
    public static void interrupt(LivingEntity entity) {
        Hold h = HOLDING.remove(entity);
        if (h == null) return;
        root(entity, false);
        NenFx.clearFx(entity);
        HunterStats.get(entity).setReadyAt(h.technique().id(), entity.level().getGameTime() + h.technique().cooldownTicks() / 2);
        CombatAnimations.play(entity, CombatAnim.STOP);
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.7f, 1.2f);
        if (entity instanceof Player p) p.displayClientMessage(Component.translatable("message.hxh.charge_interrupted"), true);
    }

    public static void registerEvents(net.neoforged.bus.api.IEventBus bus) {
        // l'aura est dans le poing : la protection du corps baisse tant que dure la charge
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            LivingEntity v = e.getEntity();
            if (v.level().isClientSide() || !isHolding(v)) return;
            e.setAmount(e.getAmount() * (1f + EXPOSED * retreat(v)));
        });
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, e -> {
            if (e.getNewDamage() > 0f && !e.getEntity().level().isClientSide()) interrupt(e.getEntity());
        });
    }

    /** Touche relâchée : le poing part. */
    public static void release(LivingEntity entity) {
        Hold h = HOLDING.remove(entity);
        if (h == null) return;
        root(entity, false);
        NenFx.clearFx(entity);
        if (!entity.isAlive()) return;
        Tech t = h.technique();
        float c = Math.min(1f, (entity.level().getGameTime() - h.start()) / (float) t.chargeTicks);
        HunterStats.get(entity).setReadyAt(t.id(), entity.level().getGameTime() + t.cooldownTicks());
        com.evandouard.hxh.nen.NenProgress.addNenXp(entity, Math.max(1, Math.round((t.auraCost() + c * 20) / 5)));
        strike(entity, t, h.power(), c);
    }

    // ---------- Frappe ----------

    /** Direction horizontale du regard. */
    static Vec3 flatLook(LivingEntity e) {
        Vec3 l = e.getLookAngle();
        Vec3 d = new Vec3(l.x, 0, l.z);
        return d.lengthSqr() < 1e-6 ? Vec3.directionFromRotation(0, e.getYRot()) : d.normalize();
    }

    /** Dégâts selon la charge (0 à 1) : de {@code minDamage} à {@code maxDamage}. */
    public static float damage(Tech t, float charge) {
        return t.minDamage + (t.maxDamage - t.minDamage) * Math.max(0f, Math.min(1f, charge));
    }

    /** Le poing part : touche ce qui est à {@link #REACH} blocs, et la version ultime creuse, qu'il y ait une cible ou non. */
    public static void strike(LivingEntity caster, Tech t, float power, float charge) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        if (t.hand == Jajanken.Hand.SCISSORS) {
            JajankenScissors.dash(level, caster, t, power, charge);
            return;
        }
        Jajanken.voice(caster, Jajanken.Hand.ROCK);
        Vec3 d = flatLook(caster);
        CombatAnimations.play(caster, t.epic ? CombatAnim.JAJANKEN_STRIKE_EPIC : CombatAnim.JAJANKEN_STRIKE);
        float dmg = damage(t, charge) * power;
        AABB box = caster.getBoundingBox().expandTowards(d.scale(REACH)).inflate(0.55, 0.6, 0.55);
        Vec3 impact = caster.position().add(d.scale(REACH)).add(0, caster.getBbHeight() * 0.55, 0);
        LivingEntity first = null;
        java.util.List<LivingEntity> hit = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e != caster && e.isAlive() && !e.isSpectator() && !Kinds.isAlly(caster, e) && !(e instanceof com.evandouard.hxh.npc.NpcEntity)));
        hit.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(caster)));
        for (LivingEntity e : hit) {
            Kinds.hurt(caster, e, first == null ? dmg : dmg * SECONDARY_SHARE);
            double k = (0.7 + 1.5 * charge) * (t.epic ? 1.7 : 1.0);
            e.setDeltaMovement(d.x * k, 0.2 + (t.epic ? 0.25 : 0.1), d.z * k);
            e.hurtMarked = true;
            if (first == null) first = e;
        }
        if (first != null) impact = first.getBoundingBox().getCenter();
        // image du coup : éclat, ondes et (ultime) lignes du creusement ; ralenti + plan serré chez ceux qui sont proches
        NenFx.send(level, NenFx.Kind.JAJANKEN_STRIKE, caster, first, impact, (t.epic ? 2f : 0f) + charge,
                t.epic ? 0xFFFFFFFF : NenFx.ENHANCER, t.epic ? 26 : 16);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.2f, 0.6f);
        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                t.epic ? 1.6f : 0.7f, t.epic ? 0.7f : 1.3f);
        if (t.epic && HxHGameRules.canDestroy(level)) carve(level, caster, d, charge);
    }

    // ---------- Creusement (ultime) ----------

    /** Longueur du coin creusé (blocs) à charge nulle et à charge pleine. */
    static final float CARVE_MIN = 14f, CARVE_MAX = 24f;

    /**
     * Creuse devant le lanceur, à partir du point frappé : le sol descend en pente de plus en plus profond, et le
     * volume au-dessus s'ouvre en arc de plus en plus haut, de plus en plus large (comme sur le croquis). Ne dépend ni de
     * la cible ni de ce qui est touché : même résultat dans tous les cas. Tranche par tranche (l'onde avance).
     */
    static void carve(ServerLevel level, LivingEntity caster, Vec3 d, float charge) {
        float length = CARVE_MIN + (CARVE_MAX - CARVE_MIN) * charge;
        int groundY = caster.blockPosition().getY() - 1; // dernier bloc sous les pieds
        Vec3 origin = caster.position().add(d.scale(REACH));
        Vec3 side = new Vec3(-d.z, 0, d.x);
        int steps = (int) Math.ceil(length / 0.75f);
        for (int i = 0; i <= steps; i++) {
            final float s = i * 0.75f;
            NenTasks.later(1 + (int) (s / 3f), () -> carveSlice(level, origin, d, side, groundY, s));
        }
    }

    /** Une tranche du coin à la distance {@code s} du point frappé. */
    private static void carveSlice(ServerLevel level, Vec3 origin, Vec3 d, Vec3 side, int groundY, float s) {
        float w = 1.5f + 0.2f * s;
        float depth = 1.0f + 0.4f * s;
        float up = 1.5f + 0.3f * s;
        Vec3 center = origin.add(d.scale(s));
        float cy = (up - depth) / 2f, half = (up + depth) / 2f;
        Set<Long> seen = new HashSet<>();
        BlockState sample = null;
        int broken = 0;
        for (float u = -w; u <= w; u += 0.75f) {
            for (int dy = (int) Math.floor(-depth); dy <= (int) Math.ceil(up); dy++) {
                float uu = u / w, vv = (dy - cy) / half;
                if (uu * uu + vv * vv > 1f) continue;
                BlockPos p = BlockPos.containing(center.x + side.x * u, groundY + 1 + dy, center.z + side.z * u);
                if (!seen.add(p.asLong())) continue;
                BlockState st = level.getBlockState(p);
                if (st.isAir() || !NenProjectile.breakable(level, p, st)) continue;
                if (sample == null) sample = st;
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                broken++;
            }
        }
        if (broken > 0 && sample != null) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, sample),
                    center.x, groundY + 1.2, center.z, Math.min(30, 4 + broken / 3), w * 0.5, 0.5, w * 0.5, 0.2);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, center.x, groundY + 1.2, center.z, 3, w * 0.4, 0.3, w * 0.4, 0.05);
        }
    }
}
