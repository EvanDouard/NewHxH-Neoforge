package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Projectile de Nen qui file tout droit.
 * <ul>
 *     <li>{@link #ORB} — Jajanken : Pierre. Boule d'aura dont la taille et la force viennent de l'aura chargée.
 *         Elle creuse sa trace sur ~20 blocs (règle {@code hxhNenDestruction}), emporte la première cible
 *         une seconde, puis explose en bouquet final.</li>
 *     <li>{@link #BLADE} — Jajanken : Ciseaux. Lame d'aura qui file jusqu'à s'épuiser, toucher un bloc ou une cible.</li>
 * </ul>
 */
public class NenProjectile extends Entity {
    public static final int ORB = 0, BLADE = 1, CARD = 2, SCALPEL = 3;
    /** Obus de Nen du bazooka de Kite (explose au premier bloc ou être touché) et balle de sa carabine (très rapide, précise). */
    public static final int SHELL = 4, BULLET = 5;
    static final double SHELL_SPEED = 1.5, SHELL_RANGE = 70, BULLET_SPEED = 4.0, BULLET_RANGE = 64;

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(NenProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> POWER = SynchedEntityData.defineId(NenProjectile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(NenProjectile.class, EntityDataSerializers.INT);

    /** Vitesse (blocs par tick) et portée (blocs). */
    static final double ORB_SPEED = 1.2, ORB_RANGE = 8, BLADE_SPEED = 1.3, BLADE_RANGE = 14, CARD_RANGE = 18;
    /** Temps pendant lequel la boule emporte sa cible avant d'exploser. */
    static final int CARRY_TICKS = 20;

    @Nullable private UUID owner;
    private Vec3 dir = new Vec3(0, 0, 1);
    private double traveled;
    @Nullable private LivingEntity carried;
    private int carryTicks;
    private float damage;
    /** Hauteur des pieds du lanceur au départ : la boule ne creuse pas sous lui (il tomberait dans sa propre trace). */
    private double launchFeetY = Double.NEGATIVE_INFINITY;

    public NenProjectile(EntityType<? extends NenProjectile> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Lance un projectile depuis les yeux du lanceur, dans la direction où il regarde. */
    public static NenProjectile launch(LivingEntity caster, int kind, float power, float damage, int color) {
        return launch(caster, kind, power, damage, color, 0f);
    }

    /** Comme {@link #launch(LivingEntity, int, float, float, int)}, dévié de {@code yawOffsetDeg} degrés à l'horizontale (éventail). */
    public static NenProjectile launch(LivingEntity caster, int kind, float power, float damage, int color, float yawOffsetDeg) {
        NenProjectile p = new NenProjectile(ModEntities.NEN_PROJECTILE.get(), caster.level());
        p.owner = caster.getUUID();
        p.dir = caster.getLookAngle().normalize().yRot(-yawOffsetDeg * net.minecraft.util.Mth.DEG_TO_RAD);
        p.damage = damage;
        p.launchFeetY = caster.getY();
        p.entityData.set(KIND, kind);
        p.entityData.set(POWER, power);
        p.entityData.set(COLOR, color);
        Vec3 start = caster.getEyePosition().add(p.dir.scale(1.0)).add(0, -0.3, 0);
        p.moveTo(start.x, start.y, start.z, caster.getYRot() + yawOffsetDeg, caster.getXRot());
        p.setDeltaMovement(p.dir.scale(kind == ORB ? ORB_SPEED : BLADE_SPEED));
        caster.level().addFreshEntity(p);
        return p;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, ORB);
        builder.define(POWER, 1f);
        builder.define(COLOR, NenFx.ENHANCER);
    }

    public int kind() {
        return entityData.get(KIND);
    }

    /** Aura mise dans le coup (taille de la boule). */
    public float power() {
        return entityData.get(POWER);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    /**
     * Renvoi (Hisoka) : la lame ou la carte repart vers son lanceur, au compte de {@code by}. Une boule (Jajanken)
     * est trop puissante pour être renvoyée.
     */
    public boolean reflect(LivingEntity by) {
        if (kind() == ORB || by.getUUID().equals(owner)) return false;
        owner = by.getUUID();
        dir = dir.scale(-1);
        traveled = 0;
        setDeltaMovement(getDeltaMovement().scale(-1));
        return true;
    }

    /** Rayon de la boule (blocs) selon l'aura chargée. */
    public float radius() {
        if (kind() != ORB) return 0.6f;
        // au-delà de la charge maximale de la Pierre classique (300), seul le Jajanken ultime continue de grossir
        return 0.6f + Math.min(2.4f, power() / 45f) + Math.min(2.4f, Math.max(0f, power() - 300f) / 150f);
    }

    /** Deux boules dont la force diffère de moins de 40 % se percutent de plein fouet. */
    public static final float CLASH_RATIO = 0.6f;

    /** Rang d'une boule dans un choc : l'ultime écrase la Pierre classique. */
    private int rank() {
        return epic ? 2 : 1;
    }

    /**
     * Choc entre Jajanken : l'ultime écrase la Pierre classique ; à rang égal, des forces proches s'annulent dans une
     * explosion commune, sinon la plus forte continue (amputée de la moitié de la force de l'autre).
     * @return true si cette boule a disparu
     */
    private boolean clash(ServerLevel level, @Nullable LivingEntity caster) {
        for (NenProjectile o : level.getEntitiesOfClass(NenProjectile.class, getBoundingBox().inflate(radius() + 3), e -> e != this)) {
            if (o.kind() != ORB || o.isRemoved() || isRemoved() || o.owner == null || o.owner.equals(owner)) continue;
            if (position().distanceTo(o.position()) > radius() + o.radius()) continue;
            LivingEntity oc = level.getEntity(o.owner) instanceof LivingEntity l ? l : null;
            if (rank() != o.rank()) {
                NenProjectile loser = rank() < o.rank() ? this : o, winner = loser == this ? o : this;
                LivingEntity lc = loser == this ? caster : oc;
                loser.explode(level, lc);
                NenFx.shockwaveAt(level, winner.position(), 5f, winner.color());
                return loser == this;
            }
            float hi = Math.max(power(), o.power()), lo = Math.min(power(), o.power());
            if (hi > 0 && lo / hi >= CLASH_RATIO) { // à force égale : les deux boules s'annulent au point de contact
                Vec3 mid = position().add(o.position()).scale(0.5);
                setPos(mid);
                o.setPos(mid);
                o.explode(level, oc);
                explode(level, caster);
                NenFx.shockwaveAt(level, mid, Math.min(18f, 6f + hi / 40f), 0xFFFFFFFF);
                return true;
            }
            NenProjectile loser = power() < o.power() ? this : o, winner = loser == this ? o : this;
            winner.entityData.set(POWER, Math.max(1f, winner.power() - loser.power() * 0.5f));
            loser.explode(level, loser == this ? caster : oc);
            return loser == this;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = getDeltaMovement();
        if (level().isClientSide()) {
            // Le client avance comme le serveur entre deux mises à jour (mouvement fluide)
            setPos(position().add(v));
            return;
        }
        if (dir.lengthSqr() < 1e-6) dir = v.lengthSqr() > 0 ? v.normalize() : new Vec3(0, 0, 1);
        ServerLevel level = (ServerLevel) level();
        LivingEntity caster = owner == null ? null : level.getEntity(owner) instanceof LivingEntity l ? l : null;

        if (kind() == SHELL || kind() == BULLET) {
            tickShot(level, caster);
            return;
        }

        if (carried != null) {
            // La cible est emportée par la boule, puis tout explose
            carryTicks++;
            Vec3 next = position().add(v.scale(0.6));
            setPos(next);
            carried.teleportTo(next.x + dir.x * 0.6, next.y - carried.getBbHeight() * 0.4, next.z + dir.z * 0.6);
            carried.setDeltaMovement(Vec3.ZERO);
            carried.hurtMarked = true;
            digAround(level, radius());
            if (carryTicks >= CARRY_TICKS || !carried.isAlive()) explode(level, caster);
            return;
        }

        if (kind() == ORB && clash(level, caster)) return;
        Vec3 next = position().add(v);
        // Bloc sur le chemin : creusé (Pierre, règle active) ou fin de course
        if (kind() == ORB) {
            if (!digAround(level, radius())) {
                explode(level, caster);
                return;
            }
        } else if (!level.getBlockState(BlockPos.containing(next)).getCollisionShape(level, BlockPos.containing(next)).isEmpty()) {
            NenFx.slashAt(level, next, 1.4f, color());
            discard();
            return;
        }
        // Cible touchée
        float r = radius();
        AABB box = new AABB(next.subtract(r, r, r), next.add(r, r, r));
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != caster
                && !(e instanceof com.evandouard.hxh.npc.NpcEntity))) {
            if (kind() == ORB) {
                carried = target;
                target.hurt(level.damageSources().indirectMagic(this, caster), damage * 0.3f);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1f, 0.6f);
            } else {
                target.invulnerableTime = 0;
                target.hurt(level.damageSources().indirectMagic(this, caster), damage);
                target.knockback(0.5, -dir.x, -dir.z);
                NenFx.slashAt(level, target.getBoundingBox().getCenter(), 1.8f, color());
                discard();
            }
            setPos(next);
            return;
        }
        setPos(next);
        traveled += v.length();
        double range = kind() == ORB ? ORB_RANGE : kind() == CARD ? CARD_RANGE : BLADE_RANGE;
        if (traveled >= range) {
            if (kind() == ORB) explode(level, caster);
            else discard(); // la lame s'épuise
        }
    }


    // ---------- Obus et balle de Kite ------------------------------------------------------------------------------

    /** Tire un obus ou une balle depuis {@code from}, dans la direction {@code dir}, au compte de {@code caster}. */
    public static NenProjectile shoot(LivingEntity caster, int kind, Vec3 from, Vec3 dir, float damage, int color) {
        NenProjectile p = new NenProjectile(ModEntities.NEN_PROJECTILE.get(), caster.level());
        p.owner = caster.getUUID();
        p.dir = dir.normalize();
        p.damage = damage;
        p.launchFeetY = caster.getY();
        p.entityData.set(KIND, kind);
        p.entityData.set(POWER, 1f);
        p.entityData.set(COLOR, color);
        float yaw = (float) (net.minecraft.util.Mth.atan2(-p.dir.x, p.dir.z) * net.minecraft.util.Mth.RAD_TO_DEG);
        float pitch = (float) (-Math.asin(net.minecraft.util.Mth.clamp(p.dir.y, -1, 1)) * net.minecraft.util.Mth.RAD_TO_DEG);
        p.moveTo(from.x, from.y, from.z, yaw, pitch);
        p.setDeltaMovement(p.dir.scale(kind == SHELL ? SHELL_SPEED : BULLET_SPEED));
        caster.level().addFreshEntity(p);
        return p;
    }

    /** Avance par pas d'un bloc au plus (pas de mur ni de cible sautés) ; le premier obstacle déclenche l'impact. */
    private void tickShot(ServerLevel level, @Nullable LivingEntity caster) {
        double speed = kind() == SHELL ? SHELL_SPEED : BULLET_SPEED;
        double range = kind() == SHELL ? SHELL_RANGE : BULLET_RANGE;
        int steps = (int) Math.ceil(speed);
        Vec3 step = dir.scale(speed / steps);
        double reach = kind() == SHELL ? 0.5 : 0.3;
        for (int i = 0; i < steps; i++) {
            Vec3 next = position().add(step);
            BlockPos bp = BlockPos.containing(next);
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                shotImpact(level, caster, position().add(step.scale(0.5)), null, bp);
                return;
            }
            AABB box = new AABB(next, next).inflate(reach);
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != caster
                    && !(e instanceof com.evandouard.hxh.npc.NpcEntity))) {
                shotImpact(level, caster, next, t, null);
                return;
            }
            setPos(next);
            traveled += step.length();
        }
        if (traveled >= range) {
            if (kind() == SHELL) shotImpact(level, caster, position(), null, null);
            else discard();
        }
    }

    private void shotImpact(ServerLevel level, @Nullable LivingEntity caster, Vec3 at, @Nullable LivingEntity target, @Nullable BlockPos block) {
        int col = color();
        if (kind() == SHELL) {
            explodeShell(level, caster, at);
            return;
        }
        // balle : un petit impact, des éclats du bloc touché ou des gouttes de l'ennemi, un claquement sec
        if (target != null) {
            target.invulnerableTime = 0;
            Kinds.hurt(caster != null ? caster : target, target, damage);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.25);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.DAMAGE_INDICATOR, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.1);
        } else if (block != null) {
            BlockState st = level.getBlockState(block);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, st),
                    at.x, at.y, at.z, 14, 0.12, 0.12, 0.12, 0.12);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.01);
        }
        NenFx.impactAt(level, at, 0.7f, col);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, SoundSource.PLAYERS, 0.7f, 1.6f);
        discard();
    }

    /** Rayon de l'explosion de l'obus (blocs) : un cratère de 3 à 4 blocs, bords irréguliers. */
    public static final float SHELL_BLAST = 3.4f;

    private void explodeShell(ServerLevel level, @Nullable LivingEntity caster, Vec3 c) {
        float blast = SHELL_BLAST;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(blast + 0.5),
                e -> e.isAlive() && e != caster && !(e instanceof com.evandouard.hxh.npc.NpcEntity))) {
            double d = e.getBoundingBox().getCenter().distanceTo(c);
            if (d > blast + 0.8) continue;
            float falloff = (float) Math.max(0.4, 1 - d / (blast + 1.5));
            e.invulnerableTime = 0;
            Kinds.hurt(caster != null ? caster : e, e, damage * falloff);
            Vec3 push = e.position().subtract(c);
            push = push.lengthSqr() < 1e-4 ? new Vec3(0, 0, 0) : push.normalize();
            e.knockback(1.2, -push.x, -push.z);
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.45, 0));
            e.hurtMarked = true;
        }
        boolean grief = HxHGameRules.canDestroy(level)
                && (caster instanceof net.minecraft.world.entity.player.Player || level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING));
        int debris = 0;
        if (grief) {
            int ir = (int) Math.ceil(blast);
            BlockPos b = BlockPos.containing(c);
            java.util.List<BlockPos> doomed = new java.util.ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(b.offset(-ir, -ir, -ir), b.offset(ir, ir, ir))) {
                double d = Math.sqrt(p.distToCenterSqr(c));
                if (d > blast) continue;
                if (d > blast - 1 && level.random.nextFloat() < 0.45f) continue;
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && breakable(level, p, s)) doomed.add(p.immutable());
            }
            doomed.sort(java.util.Comparator.comparingDouble(p -> p.distToCenterSqr(c)));
            for (BlockPos p : doomed) {
                if (debris++ % 3 == 0 && debris < 130)
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, level.getBlockState(p)),
                            p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.12);
            }
            clearBlocks(level, doomed, 0);
        } else {
            NenFx.quake(level, c, blast);
        }
        int col = color();
        NenFx.blastSphereAt(level, c, blast * 0.8f);
        NenTasks.later(3, () -> {
            NenFx.impactAt(level, c, 4.2f, col);
            NenFx.shockwaveAt(level, c.add(0, -0.4, 0), blast * 1.7f, col);
        });
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, c.x, c.y, c.z, 40, 1.2, 0.8, 1.2, 0.12);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.4, c.z, 25, 1.0, 0.8, 1.0, 0.04);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, c.x, c.y, c.z, 16, 0.9, 0.4, 0.9, 0.1);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.6f, 0.9f);
        discard();
    }

    /** Jajanken ultime : lui seul creuse sa trace et laisse un vrai cratère (la Pierre classique s'arrête au mur). */
    private boolean epic;

    public void setEpic(boolean epic) {
        this.epic = epic;
    }

    /** La règle de destruction est active, on n'est ni dans la Tour Céleste ni à l'Examen, et c'est l'ultime. */
    private boolean destructive(ServerLevel level) {
        return epic && HxHGameRules.canDestroy(level);
    }

    /**
     * Creuse les blocs autour de la boule. @return false si un bloc l'arrête (règle désactivée, bloc trop dur)
     */
    private boolean digAround(ServerLevel level, float r) {
        boolean destroy = destructive(level);
        BlockPos c = BlockPos.containing(position());
        int ir = (int) Math.ceil(r);
        boolean blocked = false;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-ir, -ir, -ir), c.offset(ir, ir, ir))) {
            if (p.distToCenterSqr(position()) > r * r) continue;
            // Les premiers blocs : on laisse le sol sous les pieds du lanceur
            if (traveled < r + 2.5 && p.getY() < launchFeetY - 0.01) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || s.getCollisionShape(level, p).isEmpty()) continue;
            if (destroy && breakable(level, p, s)) {
                level.destroyBlock(p, false, this);
            } else if (p.distToCenterSqr(position()) < (r * 0.5) * (r * 0.5) + 0.3) {
                blocked = true;
            }
        }
        return !blocked;
    }

    static boolean breakable(ServerLevel level, BlockPos p, BlockState s) {
        float hardness = s.getDestroySpeed(level, p);
        return hardness >= 0 && hardness <= 50 && level.getBlockEntity(p) == null;
    }

    /** Rayon maximal de l'explosion (blocs) et nombre de blocs retirés par tick. */
    public static final float MAX_BLAST = 16f;
    public static final int BLOCKS_PER_TICK = 1500;

    /** Rayon de l'explosion selon l'aura mise dans le coup, plafonné. */
    public static float blastRadius(float power) {
        return Math.min(MAX_BLAST, 2.5f + power / 30f);
    }

    /**
     * Retire des blocs sans les faire tomber ni réagir (pas de particules ni de mise à jour de voisins pour
     * chacun), {@link #BLOCKS_PER_TICK} par tick.
     */
    private static void clearBlocks(ServerLevel level, java.util.List<BlockPos> blocks, int from) {
        int end = Math.min(blocks.size(), from + BLOCKS_PER_TICK);
        for (int i = from; i < end; i++) {
            BlockPos p = blocks.get(i);
            if (!level.getBlockState(p).isAir()) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        if (end < blocks.size()) NenTasks.later(1, () -> clearBlocks(level, blocks, end));
    }

    /** Bouquet final : dégâts et projection selon l'aura chargée, cratère si la règle est active. */
    /** Rayon du cratère : l'ultime creuse tout son rayon d'explosion, la classique une petite cuvette, rien si la destruction est coupée. */
    public static float craterRadius(boolean epic, boolean canDestroy, float blast) {
        if (!canDestroy) return 0f;
        return epic ? blast : Math.min(blast, 1.6f);
    }

    /** Portée (blocs) d'un poing de Jajanken, la même pour la classique et l'ultime. */
    public static double orbRange() {
        return ORB_RANGE;
    }

    private void explode(ServerLevel level, @Nullable LivingEntity caster) {
        float power = power();
        // Rayon plafonné : au-delà, l'aura en plus ne fait qu'ajouter des dégâts (sinon des millions de blocs : lag)
        float blast = blastRadius(power);
        Vec3 c = position();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(blast),
                e -> e.isAlive() && e != caster && !(e instanceof com.evandouard.hxh.npc.NpcEntity))) {
            float falloff = (float) Math.max(0.35, 1 - e.position().distanceTo(c) / (blast + 1));
            e.invulnerableTime = 0;
            e.hurt(level.damageSources().indirectMagic(this, caster), damage * falloff);
            Vec3 push = e.position().subtract(c).normalize();
            e.knockback(Math.min(4.0, 0.6 + power / 60f), -push.x, -push.z);
            e.setDeltaMovement(e.getDeltaMovement().add(0, Math.min(1.5, 0.3 + power / 200f), 0));
            e.hurtMarked = true;
        }
        // Cratère : l'ultime creuse tout le rayon de l'explosion ; la Pierre classique ne fait qu'une petite cuvette
        float craterR = craterRadius(epic, HxHGameRules.canDestroy(level), blast);
        if (craterR > 0f) {
            int ir = (int) Math.ceil(craterR);
            BlockPos b = BlockPos.containing(c);
            java.util.List<BlockPos> doomed = new java.util.ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(b.offset(-ir, -ir, -ir), b.offset(ir, ir, ir))) {
                double d = Math.sqrt(p.distToCenterSqr(c));
                if (d > craterR) continue;
                // Tout disparaît dans le rayon ; seule la dernière couronne est irrégulière
                if (d > craterR - 1 && level.random.nextFloat() < 0.4f) continue;
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && breakable(level, p, s)) doomed.add(p.immutable());
            }
            // Du centre vers l'extérieur, par paquets : un gros cratère ne bloque plus le serveur d'un coup
            doomed.sort(java.util.Comparator.comparingDouble(p -> p.distToCenterSqr(c)));
            clearBlocks(level, doomed, 0);
        }
        // Pierre classique : en plus de sa cuvette, les blocs autour sautent mais restent en place
        if (!destructive(level)) NenFx.quake(level, c, blast);
        float impactSize = Math.min(24f, 2.5f + power / 25f);
        int col = color();
        if (epic) {
            // bref éclat doré d'abord (4 ticks), la déflagration apparaît juste après
            NenFx.blastSphereAt(level, c, blast);
            NenTasks.later(2, () -> {
                NenFx.impactAt(level, c, impactSize, col);
                NenFx.shockwaveAt(level, c.add(0, -0.5, 0), blast * 1.5f, col);
            });
        } else {
            NenFx.impactAt(level, c, impactSize, col);
            NenFx.shockwaveAt(level, c.add(0, -0.5, 0), blast * 1.5f, col);
        }
        // poussière : nuage bas qui roule autour du point d'impact (plus large et plus dense pour l'ultime)
        BlockPos hit = BlockPos.containing(c);
        BlockState hs = level.getBlockState(hit).isAir() ? level.getBlockState(hit.below()) : level.getBlockState(hit);
        if (!hs.isAir()) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, hs),
                c.x, c.y, c.z, epic ? 90 : 35, 0.5, 0.4, 0.5, 0.25); // débris projetés par l'impact
        int dust = epic ? 70 : 24;
        double spread = Math.min(6.0, blast * (epic ? 0.9 : 0.6));
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, c.x, c.y + 0.2, c.z, dust, spread, 0.25, spread, 0.06);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, c.y + 0.3, c.z, dust / 4, spread * 0.6, 0.2, spread * 0.6, 0.02);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f, 0.8f);
        discard();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
