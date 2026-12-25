package com.evandouard.hxh.combat;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Paliers d'impact des coups, d'après la Force en % du niveau max :
 * <pre>
 *   faible       &lt; 25 %   rien de plus que l'étoile d'impact
 *   moyen        25-50 %  éclats du sol (particules de blocs)
 *   lourd        50-75 %  éclats + les blocs autour sautent (vague)
 *   dévastateur  ≥ 75 %   tout + cratère (règle hxhNenDestruction, jamais dans la Tour Céleste)
 *                         + image d'impact : attaquant et cible figés ~0,8 s, éclair et lignes de vitesse,
 *                         puis la projection part ; la cible défonce le mur qu'elle percute.
 * </pre>
 * La frappe chargée parfaite prend le palier de la Force, la frappe chargée « bonne » et le coup de pied un palier
 * de moins, l'attaque basique est plafonnée au palier moyen.
 */
public final class Impacts {
    public enum Tier {
        WEAK, MEDIUM, HEAVY, DEVASTATING;

        public Tier down() {
            return values()[Math.max(0, ordinal() - 1)];
        }

        public Tier atMost(Tier max) {
            return ordinal() > max.ordinal() ? max : this;
        }
    }

    public static final float MEDIUM_FROM = 0.25f, HEAVY_FROM = 0.50f, DEVASTATING_FROM = 0.75f;
    /** Durée de l'image d'impact (attaquant et cible figés). */
    public static final int FREEZE_TICKS = 16;
    /** Après la projection : temps pendant lequel la cible défonce le mur qu'elle percute. */
    public static final int WALL_WATCH_TICKS = 24;
    public static final float CRATER_RADIUS = 1.8f, WALL_RADIUS = 1.3f;

    private record Frozen(LivingEntity attacker, LivingEntity target, Vec3 attackerPos, Vec3 targetPos, long until,
                          Runnable release) {}

    /**
     * Cible projetée qu'on surveille : si elle percute un mur, elle le défonce. {@code digs} = combien de murs elle
     * peut encore creuser (le coup de pied fort continue sa course après le premier), {@code radius} = taille du trou.
     */
    private static final class Flying {
        final LivingEntity target;
        final long until;
        final float radius;
        int digs;
        Vec3 lastVelocity = Vec3.ZERO;
        /** Plus grande vitesse de chute atteinte depuis la projection (pour creuser le sol à l'arrivée). */
        double fallSpeed;
        /** Coup de pied fort : la cible percute aussi les autres mobs sur sa route (chacun une fois). */
        boolean hitsMobs;
        /** Coup de pied niveau max : blocs pleins qu'il lui reste à traverser (0 = pas de tunnel / tunnel fini). */
        double tunnel;
        /** Coup de pied : course libre théorique (blocs) ; le budget se calcule au premier mur (voir {@link #tunnelLength}). -1 = budget fixe. */
        double potential = -1;
        Vec3 origin = Vec3.ZERO;
        /**
         * Coup de pied : ligne de destruction, FIXE, dans la direction visée au départ (indépendante de la trajectoire
         * réelle de la cible, donc de la gravité). Null = ancien comportement (suit la vitesse).
         */
        Vec3 aim;
        Vec3 lineOrigin = Vec3.ZERO;
        double speed0;
        long startTick;
        /** Longueur de roche déjà traversée (le trou est un entonnoir à l'entrée, puis un tunnel régulier). */
        double tunneled;
        boolean entered;
        final java.util.Set<LivingEntity> alreadyHit = new java.util.HashSet<>();

        Flying(LivingEntity target, long until) {
            this(target, until, WALL_RADIUS, 1);
        }

        Flying(LivingEntity target, long until, float radius, int digs) {
            this.target = target;
            this.until = until;
            this.radius = radius;
            this.digs = digs;
        }
    }

    /** Coup de pied fort : la cible part loin et creuse un trou autour d'elle dans les murs qu'elle percute (2 au plus). */
    public static final float KICK_DIG_RADIUS = 1.6f;
    public static final int KICK_DIGS = 2;
    public static final int KICK_WATCH_TICKS = 30;

    /** Surveille une cible qu'on vient de projeter : elle creusera les murs qu'elle percute. */
    public static void watchWallHits(LivingEntity target, float radius, int digs, int ticks) {
        Flying f = new Flying(target, target.level().getGameTime() + ticks, radius, digs);
        f.hitsMobs = true;
        // déjà projetée vers le bas (coup visé vers le sol) : elle s'écrase dès qu'elle touche le sol
        f.fallSpeed = Math.max(0, -target.getDeltaMovement().y);
        PENDING.add(f); // ajouté au prochain passage (on peut être appelé pendant le parcours de FLYING)
    }

    /** Tunnel du coup de pied : rayon du conduit, de l'entonnoir d'entrée (au départ) et de la chambre où la cible s'arrête. */
    public static final float TUNNEL_RADIUS = 1.35f, TUNNEL_FUNNEL = 1.3f, TUNNEL_CHAMBER = 2.4f;
    /** Longueur (en blocs de roche) sur laquelle l'entonnoir se resserre jusqu'au conduit. */
    public static final double TUNNEL_FUNNEL_LENGTH = 3.0;

    /**
     * Coup de pied très fort : au lieu de s'arrêter au premier mur, la cible le traverse sur {@code budget} blocs de
     * roche, en y perçant un tunnel rond (entrée en entonnoir, bords irréguliers) ; au bout, elle s'écrase dans une
     * chambre plus large.
     */
    public static void watchTunnel(LivingEntity target, double budget, int ticks) {
        Flying f = new Flying(target, target.level().getGameTime() + ticks, TUNNEL_CHAMBER, 1);
        f.hitsMobs = true;
        f.tunnel = budget;
        f.fallSpeed = Math.max(0, -target.getDeltaMovement().y);
        PENDING.add(f);
    }

    /** Part de la course restante qu'une cible traverse en roche, une fois au contact du premier mur. */
    public static final double TUNNEL_CROSS_SHARE = 0.25;

    /**
     * Blocs traversés : le quart de la course qu'il restait au premier contact. Course libre de 100 blocs, mur à
     * 25 blocs → il reste 75, on traverse 18,75 ; mur à 50 → il reste 50, on en traverse 12,5.
     */
    public static double tunnelLength(double potential, double traveledAtContact) {
        return Math.max(0, potential - traveledAtContact) * TUNNEL_CROSS_SHARE;
    }

    /** Coup de pied fort : comme {@link #watchTunnel}, mais le budget est calculé quand la cible touche le premier mur. */
    public static void watchKickTunnel(LivingEntity target, double potential, int ticks, Vec3 aim) {
        Flying f = new Flying(target, target.level().getGameTime() + ticks, TUNNEL_CHAMBER, 1);
        f.aim = aim.normalize();
        f.lineOrigin = target.getBoundingBox().getCenter();
        f.speed0 = target.getDeltaMovement().length();
        f.startTick = target.level().getGameTime();
        f.hitsMobs = true;
        f.tunnel = potential * TUNNEL_CROSS_SHARE; // provisoire : recalculé au contact
        f.potential = potential;
        f.origin = target.position();
        f.fallSpeed = Math.max(0, -target.getDeltaMovement().y);
        PENDING.add(f);
    }

    /** Distance qu'une cible lancée à cette vitesse parcourrait librement (traînée de l'air 0,91 par tick). */
    public static double freeFlightDistance(double speed) {
        return speed / 0.09;
    }

    /** Rayon du tunnel après {@code dug} blocs de roche traversés : large à l'entrée, resserré ensuite. */
    public static float tunnelRadius(double dug) {
        double funnel = Math.max(0, 1.0 - dug / TUNNEL_FUNNEL_LENGTH);
        return (float) (TUNNEL_RADIUS + TUNNEL_FUNNEL * funnel);
    }

    /** Pente (composante verticale de la direction) au-delà de laquelle la cible ne creuse plus de tunnel : elle tombe. */
    public static final double TUNNEL_MAX_DOWN = -0.5;

    /**
     * Le tunnel est un effet de projection horizontale : une cible qui retombe (vitesse très inclinée vers le bas) ne
     * perce plus rien devant elle. Sinon elle creuserait un puits sans fin sous elle, en plus du cratère d'atterrissage.
     */
    public static boolean canTunnel(Vec3 velocity) {
        double sp = velocity.length();
        return sp >= 0.4 && velocity.y / sp > TUNNEL_MAX_DOWN;
    }

    /** Entités qui viennent de s'écraser par un effet de projection (cuvette, chambre du tunnel) : pas de second cratère de chute. */
    private static final java.util.Map<LivingEntity, Long> LANDED = new java.util.WeakHashMap<>();
    public static final int LANDED_GRACE_TICKS = 40;

    private static void markLanded(LivingEntity t) {
        LANDED.put(t, t.level().getGameTime() + LANDED_GRACE_TICKS);
    }

    /** Vrai si la chute de {@code e} est déjà prise en charge par une projection (surveillée ou déjà écrasée) : la chute ne creuse pas. */
    public static boolean fallCraterSuppressed(LivingEntity e) {
        long now = e.level().getGameTime();
        Long until = LANDED.get(e);
        if (until != null) {
            if (now <= until) return true;
            LANDED.remove(e);
        }
        for (Flying f : FLYING) if (f.target == e && f.until >= now) return true;
        for (Flying f : PENDING) if (f.target == e) return true;
        return false;
    }

    /** Perce le chemin que la cible va prendre ce tick. Renvoie le nombre de blocs cassés. */
    private static void tunnelStep(ServerLevel level, Flying f) {
        LivingEntity t = f.target;
        Vec3 v = t.getDeltaMovement();
        double sp = v.length();
        Vec3 dir, from;
        double base = 0;
        if (f.aim != null) {
            // Ligne droite fixe dans la direction visée : la gravité ne la courbe pas, et la cible n'a pas besoin d'avoir
            // gardé sa vitesse (au contact d'un mur très proche, la collision l'annule dès le premier tick).
            double expected = f.speed0 * Math.pow(0.91, t.level().getGameTime() - f.startTick);
            Vec3 center = t.getBoundingBox().getCenter();
            double progress = Math.max(0, center.subtract(f.lineOrigin).dot(f.aim));
            Vec3 onLine = f.lineOrigin.add(f.aim.scale(progress));
            // bloquée par une paroi, un plafond ou un sol (la collision a annulé une partie de sa vitesse : elle a pu glisser le
            // long de la paroi) : on la remet sur la ligne visée et on la relance le long de cette ligne, vers le haut comme à
            // l'horizontale. Libre, elle suit la physique (gravité comprise).
            if ((t.horizontalCollision || t.verticalCollision) && expected >= 0.4 && v.dot(f.aim) < expected * 0.8) {
                if (center.distanceTo(onLine) > 0.8) {
                    t.setPos(onLine.x, onLine.y - t.getBbHeight() * 0.5, onLine.z);
                    center = t.getBoundingBox().getCenter();
                }
                t.setDeltaMovement(f.aim.scale(expected));
                t.hurtMarked = true;
            }
            if (expected < 0.4 || center.distanceTo(onLine) > 3.0) { f.tunnel = 0; return; } // freinée, ou sortie de la ligne
            sp = Math.max(sp, expected);
            dir = f.aim;
            from = f.lineOrigin;
            base = progress;
        } else {
            if (!canTunnel(v)) { f.tunnel = 0; return; } // freinée, ou en train de retomber : la course est finie
            dir = v.scale(1 / sp);
            from = t.getBoundingBox().getCenter();
        }
        double reach = base + sp + 1.2;
        int color = -1;
        Vec3 lastSolid = null;
        double rockTraversed = 0; // blocs de roche franchis ce tick (pour les dégâts de traversée)
        // Roche présente sur la ligne AVANT tout creusement du tick : chaque pas de creusement retire une grosse boule de
        // blocs, donc les pas suivants trouveraient déjà de l'air et la traversée serait sous-comptée.
        boolean[] rockAhead = new boolean[(int) Math.ceil((reach - base) / 0.5) + 2];
        for (int i = 0; i < rockAhead.length; i++) {
            BlockState st = level.getBlockState(BlockPos.containing(from.add(dir.scale(base + 0.5 * i))));
            rockAhead[i] = !st.isAir() && st.getFluidState().isEmpty();
        }
        int step = 0;
        for (double d = base; d <= reach && f.tunnel > 0; d += 0.5, step++) {
            Vec3 p = from.add(dir.scale(d));
            BlockPos bp = BlockPos.containing(p);
            BlockState here = level.getBlockState(bp);
            boolean solid = !here.isAir() && here.getFluidState().isEmpty();
            if (solid && !breakable(level, bp, here)) { f.tunnel = 0; break; } // roche inbrisable : on s'y écrase
            if (solid) {
                if (!f.entered) {
                    f.entered = true;
                    if (f.potential >= 0) f.tunnel = tunnelLength(f.potential, f.origin.distanceTo(p));
                    Vec3 at = p;
                    NenFx.debris(level, at, 30, here.getMapColor(level, bp).col);
                    NenFx.impactAt(level, at, 3.0f, NenFx.WHITE);
                    NenFx.shockwaveAt(level, at, tunnelRadius(0) + 1.5f, NenFx.WHITE);
                    level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0f, 1.2f);
                    level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.7f, 0.5f);
                    t.invulnerableTime = 0;
                    t.hurt(t.damageSources().flyIntoWall(), 3f);
                }
                if (d - base <= sp) { f.tunnel -= 0.5; f.tunneled += 0.5; }
                color = here.getMapColor(level, bp).col;
                lastSolid = p;
            }
            if (f.entered && step < rockAhead.length && rockAhead[step]) rockTraversed += 0.5;
            if (f.entered) carveRound(level, p, tunnelRadius(f.tunneled), t);
        }
        if (rockTraversed > 0 && t.isAlive()) {
            // chaque bloc de roche traversé fait mal : faible, mais cumulé sur un long tunnel (une cave entière) il compte
            t.invulnerableTime = 0;
            t.hurt(t.damageSources().flyIntoWall(), tunnelDamage(rockTraversed));
        }
        if (lastSolid != null) {
            NenFx.debris(level, lastSolid, 10, color);
            if (t.tickCount % 3 == 0) level.playSound(null, lastSolid.x, lastSolid.y, lastSolid.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5f, 1.6f);
        }
        if (f.tunnel <= 0) f.tunnel = 0;
    }

    /** Dégâts (PV) infligés à la cible projetée par bloc de roche traversé dans un tunnel (cumulatifs sur toute la traversée). */
    public static final float TUNNEL_DAMAGE_PER_BLOCK = 0.75f;

    /** Dégâts pour {@code blocks} blocs de roche traversés. */
    public static float tunnelDamage(double blocks) {
        return (float) (blocks * TUNNEL_DAMAGE_PER_BLOCK);
    }

    /** Boule de blocs cassés aux bords un peu irréguliers (un vrai trou d'impact, pas un tube lisse). */
    private static void carveRound(ServerLevel level, Vec3 c, float r, LivingEntity breaker) {
        int ir = (int) Math.ceil(r);
        BlockPos o = BlockPos.containing(c);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-ir, -ir, -ir), o.offset(ir, ir, ir))) {
            double d2 = p.distToCenterSqr(c);
            if (d2 > r * r) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !breakable(level, p, s)) continue;
            // bord : un bloc sur trois reste, selon sa position (même résultat à chaque passage)
            if (d2 > (r - 0.55) * (r - 0.55) && Math.floorMod(p.getX() * 31 + p.getY() * 17 + p.getZ() * 7, 3) == 0) continue;
            level.destroyBlock(p, false, breaker);
        }
    }

    /** Dégâts infligés au mob percuté par une cible projetée, et part de la vitesse qui lui est transmise. */
    public static final float BODY_HIT_DAMAGE = 4f, BODY_HIT_TRANSFER = 0.7f;

    /** La cible projetée percute d'autres mobs : comme un mur, mais ce sont eux qui encaissent et s'envolent. */
    static void bodyHits(ServerLevel level, Flying f) {
        LivingEntity t = f.target;
        Vec3 v = t.getDeltaMovement();
        if (v.horizontalDistanceSqr() < 0.09) return;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(0.4),
                e -> e != t && e.isAlive() && !e.isSpectator() && !f.alreadyHit.contains(e))) {
            f.alreadyHit.add(other);
            Vec3 at = other.getBoundingBox().getCenter();
            NenFx.impactAt(level, at, 1.8f, NenFx.WHITE);
            NenFx.shockwaveAt(level, at, 1.6f, NenFx.WHITE);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.6f);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.4f, 1.8f);
            other.invulnerableTime = 0;
            other.hurt(t.damageSources().flyIntoWall(), BODY_HIT_DAMAGE);
            other.setDeltaMovement(v.x * BODY_HIT_TRANSFER, 0.3, v.z * BODY_HIT_TRANSFER);
            other.hurtMarked = true;
            // le mob percuté repart à son tour : il creuse les murs et percute les suivants
            watchWallHits(other, f.radius, 1, KICK_WATCH_TICKS);
            t.setDeltaMovement(v.scale(0.6));
            t.hurtMarked = true;
        }
    }

    private static final List<Frozen> FROZEN = new ArrayList<>();
    private static final List<Flying> FLYING = new ArrayList<>();
    private static final List<Flying> PENDING = new ArrayList<>();

    private Impacts() {}

    /** Force en fraction du niveau max (0 sans statistiques). */
    public static float strengthRatio(LivingEntity e) {
        if (!e.hasData(ModAttachments.HUNTER)) return 0f;
        return HunterStats.get(e).level(Stat.STRENGTH) / (float) Stat.MAX_LEVEL;
    }

    public static Tier tierFor(float ratio) {
        if (ratio >= DEVASTATING_FROM) return Tier.DEVASTATING;
        if (ratio >= HEAVY_FROM) return Tier.HEAVY;
        if (ratio >= MEDIUM_FROM) return Tier.MEDIUM;
        return Tier.WEAK;
    }

    public static Tier tierOf(LivingEntity attacker) {
        return tierFor(strengthRatio(attacker));
    }

    /**
     * Annule l'image d'impact en cours (la cible et l'attaquant ne sont plus figés, la poussée prévue ne part pas).
     * Une cinématique qui mène elle-même la cible l'appelle : sinon l'image d'impact la clouerait sur place.
     */
    public static void cancelFreeze(LivingEntity e) {
        FROZEN.removeIf(f -> f.target == e || f.attacker == e);
    }

    public static boolean isFrozen(LivingEntity e) {
        for (Frozen f : FROZEN) if (f.attacker == e || f.target == e) return true;
        return false;
    }

    /** La règle de destruction est active et on n'est pas dans la Tour Céleste. */
    public static boolean destructive(ServerLevel level) {
        return HxHGameRules.canDestroy(level);
    }

    /**
     * Le coup a touché : effets du palier. {@code projection} est la poussée du coup ; elle part tout de suite,
     * sauf au palier dévastateur où elle attend la fin de l'image d'impact.
     */
    public static void land(LivingEntity attacker, LivingEntity target, Tier tier, Runnable projection) {
        land(attacker, target, tier, projection, false);
    }

    /**
     * @param cone au palier dévastateur : détruit en cône dirigé vers la cible ({@link #destroyCone}) au lieu de la
     *             cuvette sous la cible (frappe chargée parfaite)
     */
    public static void land(LivingEntity attacker, LivingEntity target, Tier tier, Runnable projection, boolean cone) {
        if (!(attacker.level() instanceof ServerLevel level) || tier == Tier.WEAK) {
            projection.run();
            return;
        }
        BlockPos ground = groundUnder(level, target);
        debris(level, target, ground, tier == Tier.MEDIUM ? 10 : tier == Tier.HEAVY ? 22 : 40);
        if (tier == Tier.MEDIUM) {
            projection.run();
            return;
        }
        NenFx.quake(level, Vec3.atBottomCenterOf(ground.above()), tier == Tier.HEAVY ? 3f : 5f);
        if (tier == Tier.HEAVY) {
            projection.run();
            return;
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS, 0.8f, 1.4f);
        if (destructive(level)) {
            if (cone) destroyCone(level, attacker, target);
            else bowl(level, Vec3.atBottomCenterOf(ground.above()), BOWL_RADIUS, attacker);
        }
        NenFx.impactFrame(attacker, target, FREEZE_TICKS);
        FROZEN.removeIf(f -> f.target == target || f.attacker == attacker);
        FROZEN.add(new Frozen(attacker, target, attacker.position(), target.position(),
                level.getGameTime() + FREEZE_TICKS, projection));
    }

    // ---- Frappe chargée parfaite : cône de destruction (valeurs à ajuster ici) ----
    /** Portée du cône (blocs) mesurée depuis l'attaquant, le long de la direction du coup. */
    public static final double CONE_RANGE = 10.0;
    /** Largeur totale à la base (près de l'attaquant) et au bout du cône (blocs). */
    public static final double CONE_START_WIDTH = 1.0, CONE_MAX_WIDTH = 5.0;
    /** Hauteur du cône au-dessus du sol (blocs) ; le sol lui-même est inclus. */
    public static final double CONE_HEIGHT = 3.0;
    /** Zone de sécurité autour de l'attaquant (rayon horizontal, blocs) : rien n'y est détruit, ni le sol sous ses pieds. */
    public static final double CONE_SAFE_RADIUS = 1.5;
    /** Destruction renforcée autour de la cible (rayon, blocs). */
    public static final float CONE_IMPACT_RADIUS = 2.0f;

    /**
     * Détruit un cône de blocs dirigé de l'attaquant vers la cible, calculé d'après la direction initiale du coup :
     * il commence en avant de la zone de sécurité, s'élargit linéairement avec la distance (jusqu'à
     * {@link #CONE_MAX_WIDTH}), couvre le sol et {@link #CONE_HEIGHT} blocs au-dessus ; rien derrière l'attaquant.
     * Autour de la cible, une destruction renforcée (sphère de {@link #CONE_IMPACT_RADIUS}), toujours hors zone de sécurité.
     * @return blocs détruits
     */
    public static int destroyCone(ServerLevel level, LivingEntity attacker, LivingEntity target) {
        Vec3 origin = attacker.position();
        // direction initiale du coup, à plat : le cône reste posé sur le terrain (la hauteur se mesure à la verticale du monde)
        Vec3 f = target.getBoundingBox().getCenter().subtract(attacker.getEyePosition()).multiply(1, 0, 1);
        if (f.lengthSqr() < 1e-6) f = attacker.getLookAngle().multiply(1, 0, 1);
        if (f.lengthSqr() < 1e-6) f = new Vec3(0, 0, 1);
        f = f.normalize();
        Vec3 right = f.cross(new Vec3(0, 1, 0)).normalize();
        int reach = (int) Math.ceil(CONE_RANGE) + 2;
        int top = 6;
        int broken = 0;
        BlockPos o = BlockPos.containing(origin);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-reach, -2, -reach), o.offset(reach, top, reach))) {
            Vec3 c = Vec3.atCenterOf(p);
            if (inSafeZone(origin, c)) continue;
            BlockState st = level.getBlockState(p);
            if (st.isAir() || !breakable(level, p, st)) continue;
            Vec3 v = c.subtract(origin);
            double s = v.dot(f);
            if (s < CONE_SAFE_RADIUS || s > CONE_RANGE) continue; // rien derrière, rien avant la zone de sécurité
            double k = s / CONE_RANGE;
            double half = (CONE_START_WIDTH + (CONE_MAX_WIDTH - CONE_START_WIDTH) * k) * 0.5;
            double lateral = v.dot(right);
            // hauteur : de la rangée du sol (centre à -0,5 sous les pieds) jusqu'à CONE_HEIGHT au-dessus, qui s'ouvre avec la distance
            double vert = v.y;
            double ceil = -1.0 + CONE_HEIGHT * (0.5 + 0.5 * k);
            if (Math.abs(lateral) > half || vert < -1.0 || vert > ceil) continue;
            level.destroyBlock(p, false, attacker);
            broken++;
        }
        // destruction renforcée à l'impact (hors zone de sécurité)
        Vec3 impact = target.getBoundingBox().getCenter();
        int ir = (int) Math.ceil(CONE_IMPACT_RADIUS);
        BlockPos ic = BlockPos.containing(impact);
        for (BlockPos p : BlockPos.betweenClosed(ic.offset(-ir, -ir, -ir), ic.offset(ir, ir, ir))) {
            Vec3 c = Vec3.atCenterOf(p);
            if (c.distanceToSqr(impact) > CONE_IMPACT_RADIUS * CONE_IMPACT_RADIUS || inSafeZone(origin, c)) continue;
            if (c.subtract(origin).dot(f) < 0) continue; // jamais derrière l'attaquant
            BlockState st = level.getBlockState(p);
            if (st.isAir() || !breakable(level, p, st)) continue;
            level.destroyBlock(p, false, attacker);
            broken++;
        }
        return broken;
    }

    /** Zone de sécurité : disque de {@link #CONE_SAFE_RADIUS} autour de l'attaquant, du sol sous ses pieds jusqu'au-dessus de sa tête. */
    static boolean inSafeZone(Vec3 attackerFeet, Vec3 blockCenter) {
        double dx = blockCenter.x - attackerFeet.x, dz = blockCenter.z - attackerFeet.z;
        return dx * dx + dz * dz <= CONE_SAFE_RADIUS * CONE_SAFE_RADIUS && blockCenter.y <= attackerFeet.y + 3.0;
    }

    /** Seuils de dégâts (un seul coup, avant défense) d'une technique ratée qui frappe le décor. */
    public static final float MISS_DEBRIS = 8f, MISS_CRACK = 15f, MISS_CRATER = 25f;

    /**
     * Une technique ratée part quand même : si elle percute un bloc sur sa trajectoire, le décor encaisse selon ses
     * dégâts. Éclats dès 8, petit trou (rayon 1) dès 15, cratère dès 25 ; la casse demande la règle
     * hxhNenDestruction (jamais dans la Tour Céleste). @return blocs cassés
     */
    public static int missedStrike(LivingEntity caster, double range, float damage) {
        if (!(caster.level() instanceof ServerLevel level) || damage < MISS_DEBRIS) return 0;
        Vec3 eye = caster.getEyePosition();
        Vec3 end = eye.add(caster.getLookAngle().scale(range));
        var hit = level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return 0;
        BlockPos pos = hit.getBlockPos();
        BlockState s = level.getBlockState(pos);
        NenFx.debris(level, hit.getLocation(), damage >= MISS_CRACK ? 18 : 10, s.getMapColor(level, pos).col);
        if (damage < MISS_CRACK || !destructive(level)) return 0;
        return crater(level, Vec3.atCenterOf(pos), damage >= MISS_CRATER ? CRATER_RADIUS : 1.0f, caster);
    }

    /** Bloc plein sous les pieds de la cible (jusqu'à 3 blocs plus bas). */
    private static BlockPos groundUnder(ServerLevel level, LivingEntity target) {
        BlockPos p = BlockPos.containing(target.getX(), target.getY() - 0.2, target.getZ());
        for (int i = 0; i < 3 && level.getBlockState(p).getCollisionShape(level, p).isEmpty(); i++) p = p.below();
        return p;
    }

    /** Éclats du sol : particules de blocs autour des pieds (rien sous un mob en l'air). */
    private static void debris(ServerLevel level, LivingEntity target, BlockPos ground, int count) {
        BlockState s = level.getBlockState(ground);
        if (s.isAir()) return;
        // éclats dessinés par le mod, de la couleur du bloc (pas de particules de Minecraft)
        int color = s.getMapColor(level, ground).col;
        NenFx.debris(level, new Vec3(target.getX(), ground.getY() + 1.0, target.getZ()), Math.min(24, count / 2 + 4), color);
    }

    /** Rayon du cratère de la frappe parfaite (demi-sphère sous la cible). */
    public static final float BOWL_RADIUS = 3.2f;

    /**
     * Cratère propre en demi-sphère : tout ce qui est sous la surface, dans un rayon {@code r} autour du point
     * d'impact (posé sur le sol), part ; rien au-dessus du sol. Les bords sont lissés (centre des blocs).
     */
    public static int bowl(ServerLevel level, Vec3 surface, float r, LivingEntity breaker) {
        int ir = (int) Math.ceil(r), broken = 0;
        BlockPos c = BlockPos.containing(surface);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-ir, -ir, -ir), c.offset(ir, -1, ir))) {
            Vec3 center = Vec3.atCenterOf(p);
            if (center.distanceToSqr(surface) > r * r) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !breakable(level, p, s)) continue;
            level.destroyBlock(p, false, breaker);
            broken++;
        }
        return broken;
    }

    /** Sphère de blocs cassés (blocs pas trop durs, sans bloc-entité). */
    public static int crater(ServerLevel level, Vec3 center, float r, LivingEntity breaker) {
        int ir = (int) Math.ceil(r), broken = 0;
        BlockPos c = BlockPos.containing(center);
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-ir, -ir, -ir), c.offset(ir, ir, ir))) {
            if (p.distToCenterSqr(center) > r * r) continue;
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !breakable(level, p, s)) continue;
            level.destroyBlock(p, false, breaker);
            broken++;
        }
        return broken;
    }

    static boolean breakable(ServerLevel level, BlockPos p, BlockState s) {
        float hardness = s.getDestroySpeed(level, p);
        return hardness >= 0 && hardness <= 50 && level.getBlockEntity(p) == null;
    }

    /** Chaque tick serveur : garde les figés en place, puis lâche la projection ; défonce les murs percutés. */
    public static void tickAll() {
        if (!FROZEN.isEmpty()) {
            List<Frozen> done = new ArrayList<>();
            for (Frozen f : FROZEN) {
                long now = f.target.level().getGameTime();
                if (now >= f.until || !f.target.isAlive() || !f.attacker.isAlive()) {
                    done.add(f);
                    continue;
                }
                hold(f.attacker, f.attackerPos);
                hold(f.target, f.targetPos);
            }
            for (Frozen f : done) {
                FROZEN.remove(f);
                if (!f.target.isAlive()) continue;
                f.release.run();
                FLYING.add(new Flying(f.target, f.target.level().getGameTime() + WALL_WATCH_TICKS));
            }
        }
        if (!PENDING.isEmpty()) {
            for (Flying p : PENDING) FLYING.removeIf(f -> f.target == p.target);
            FLYING.addAll(PENDING);
            PENDING.clear();
        }
        if (!FLYING.isEmpty()) {
            Iterator<Flying> it = FLYING.iterator();
            while (it.hasNext()) {
                Flying f = it.next();
                LivingEntity t = f.target;
                if (!t.isAlive() || !(t.level() instanceof ServerLevel level) || level.getGameTime() > f.until) {
                    it.remove();
                    continue;
                }
                if (f.hitsMobs) bodyHits(level, f);
                // Projetée vers le bas : à l'arrivée au sol, elle y creuse un cratère (selon sa vitesse de chute)
                if (t.getDeltaMovement().y < -0.3) f.fallSpeed = Math.max(f.fallSpeed, -t.getDeltaMovement().y);
                if (f.hitsMobs && f.aim == null && f.fallSpeed >= FLOOR_MIN_SPEED && t.onGround()) { // ligne fixe : la retombée ne creuse rien
                    floorHit(level, t, f.fallSpeed);
                    // Un seul cratère de sol par projection : sinon la cible retombe au fond de sa cuvette, reprend de la
                    // vitesse et creuse encore, de plus en plus profond (kick en l'air répété)
                    it.remove();
                    continue;
                }
                if (f.tunnel > 0) {
                    if (!destructive(level)) f.tunnel = 0;
                    else {
                        tunnelStep(level, f);
                        if (f.tunnel > 0) {
                            if (t.getDeltaMovement().horizontalDistanceSqr() > 0.01) f.lastVelocity = t.getDeltaMovement();
                            continue; // pas de mur à défoncer : le chemin est dégagé devant elle
                        }
                    }
                }
                if (!t.horizontalCollision) {
                    if (t.getDeltaMovement().horizontalDistanceSqr() > 0.01) f.lastVelocity = t.getDeltaMovement();
                    continue;
                }
                Vec3 v = f.lastVelocity.horizontalDistanceSqr() > 1e-4 ? f.lastVelocity : t.getDeltaMovement();
                Vec3 dir = v.horizontalDistanceSqr() > 1e-4 ? new Vec3(v.x, 0, v.z).normalize() : Vec3.ZERO;
                wallHit(level, t, dir, f.radius);
                f.digs--;
                if (f.digs <= 0 || !destructive(level)) {
                    it.remove();
                } else if (v.horizontalDistanceSqr() > 0.04) {
                    // le trou est fait : la cible continue sa course, un peu freinée, et peut creuser plus loin
                    t.setDeltaMovement(v.x * 0.7, Math.max(v.y, 0.1), v.z * 0.7);
                    t.hurtMarked = true;
                }
            }
        }
    }

    /** Vitesse de chute (blocs/tick) à partir de laquelle une cible projetée creuse le sol, et agrandissement par bloc/tick en plus. */
    public static final double FLOOR_MIN_SPEED = 0.8;

    /** Rayon du trou au sol pour une vitesse de chute donnée (borné au rayon du cratère de la frappe parfaite). */
    public static float floorRadius(double speed) {
        return (float) Math.min(BOWL_RADIUS, 1.0 + Math.max(0, speed - FLOOR_MIN_SPEED) * 1.2);
    }

    /** La cible s'écrase au sol après avoir été projetée vers le bas : éclats, onde de choc, cuvette (règle hxhNenDestruction). */
    public static void floorHit(ServerLevel level, LivingEntity t, double speed) {
        markLanded(t);
        BlockPos ground = groundUnder(level, t);
        Vec3 surface = new Vec3(t.getX(), ground.getY() + 1.0, t.getZ());
        float r = floorRadius(speed);
        debris(level, t, ground, (int) (16 + speed * 8));
        if (destructive(level)) bowl(level, surface, r, t);
        NenFx.impactAt(level, surface, 2.4f, NenFx.WHITE);
        NenFx.shockwaveAt(level, surface, r + 1.2f, NenFx.WHITE);
        level.playSound(null, surface.x, surface.y, surface.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        level.playSound(null, surface.x, surface.y, surface.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.6f, 0.5f);
        t.invulnerableTime = 0;
        t.hurt(t.damageSources().flyIntoWall(), 3f);
    }

    /**
     * La cible percute un mur : trou autour d'elle (règle hxhNenDestruction), éclats de la couleur du bloc, étoile
     * d'impact, onde de choc, son d'explosion sourd, et dégâts de choc.
     */
    public static void wallHit(ServerLevel level, LivingEntity t, Vec3 dir, float radius) {
        markLanded(t);
        Vec3 at = t.getBoundingBox().getCenter().add(dir.scale(0.6));
        BlockPos wall = BlockPos.containing(t.getBoundingBox().getCenter().add(dir.scale(1.0)));
        BlockState s = level.getBlockState(wall);
        if (!s.isAir()) NenFx.debris(level, at, 24, s.getMapColor(level, wall).col);
        if (destructive(level)) crater(level, at, radius, t);
        NenFx.impactAt(level, at, 2.4f, NenFx.WHITE);
        NenFx.shockwaveAt(level, at, radius + 1.2f, NenFx.WHITE);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 0.6f);
        t.invulnerableTime = 0;
        t.hurt(t.damageSources().flyIntoWall(), 3f);
    }

    private static void hold(LivingEntity e, Vec3 pos) {
        e.setDeltaMovement(Vec3.ZERO);
        if (e.position().distanceToSqr(pos) > 1e-4) {
            if (e instanceof ServerPlayer p) p.connection.teleport(pos.x, pos.y, pos.z, p.getYRot(), p.getXRot());
            else e.teleportTo(pos.x, pos.y, pos.z);
        }
        e.hurtMarked = true;
    }
}
