package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.combat.CombatAnimations;
import com.evandouard.hxh.fx.NenFx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * Jajanken : Ciseaux. L'aura se transforme en lame au bout des doigts ; au relâchement, le lanceur file droit devant,
 * à travers ses adversaires, et les tranche au passage (chacun une fois). Distance et dégâts suivent la charge.
 * <ul>
 *   <li><b>Classique</b> : 4 à 9 blocs, s'arrête devant un mur, ne détruit rien.</li>
 *   <li><b>Sans retenue</b> : 10 à 18 blocs, une entaille géante qui détruit le décor sur son passage (sol, murs,
 *   arbres) : le trait se dessine sur toute la distance.</li>
 * </ul>
 */
public final class JajankenScissors {
    static final double DASH_MIN = 4, DASH_MAX = 9, EPIC_DASH_MIN = 10, EPIC_DASH_MAX = 18;
    /** Pas de calcul du trajet (blocs) et de temps de parcours (ticks par bloc, à peu près). */
    private static final double STEP = 0.5;

    private JajankenScissors() {}

    /** Distance du fil selon la charge (0 à 1). */
    public static double distance(boolean epic, float charge) {
        float c = Math.max(0f, Math.min(1f, charge));
        return epic ? EPIC_DASH_MIN + (EPIC_DASH_MAX - EPIC_DASH_MIN) * c : DASH_MIN + (DASH_MAX - DASH_MIN) * c;
    }

    /** Lance le fil : calcule le trajet tout de suite (blocs, cibles), puis le déroule sur quelques ticks. */
    public static void dash(ServerLevel level, LivingEntity caster, JajankenRock.Tech t, float power, float charge) {
        Vec3 d = JajankenRock.flatLook(caster);
        boolean epic = t.isEpic();
        double max = distance(epic, charge);
        boolean destroy = epic && HxHGameRules.canDestroy(level);
        Vec3 start = caster.position();
        // trajet : on avance par pas tant que la place est libre (la version ultime ouvre le passage)
        double travelled = 0;
        AABB base = caster.getBoundingBox();
        for (double s = STEP; s <= max + 1e-6; s += STEP) {
            AABB box = base.move(d.x * s, 0, d.z * s);
            if (destroy) carve(level, caster, start.add(d.scale(s)));
            if (!level.noBlockCollision(caster, box)) { // les blocs seuls arrêtent le fil : les adversaires se traversent
                final double at = s;
                level.getBlockStates(box).filter(bs -> !bs.isAir()).findFirst().ifPresent(bs ->
                        com.evandouard.hxh.HxHMod.LOGGER.info("JAJANKEN_CISEAUX bloque a s={} par {}", at, bs));
                break;
            }
            travelled = s;
        }
        final double end = travelled;
        com.evandouard.hxh.HxHMod.LOGGER.info("JAJANKEN_CISEAUX dash : max {} parcouru {} direction {} depart {}", max, travelled, d, start);
        final float damage = JajankenRock.damage(t, charge) * power;
        final int ticks = Math.max(3, (int) Math.ceil(end / 2.5));
        Jajanken.voice(caster, Jajanken.Hand.SCISSORS);
        CombatAnimations.play(caster, t.isEpic() ? CombatAnim.JAJANKEN_STRIKE_EPIC : CombatAnim.JAJANKEN_STRIKE);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS,
                1.2f, epic ? 0.5f : 0.8f);
        Set<Integer> cut = new HashSet<>();
        final int color = epic ? 0xFFFFFFFF : NenFx.TRANSMUTER;
        for (int i = 1; i <= ticks; i++) {
            final double s = end * i / ticks, prev = end * (i - 1) / ticks;
            NenTasks.later(i, () -> {
                if (!caster.isAlive()) return;
                Vec3 p = start.add(d.scale(s));
                caster.teleportTo(p.x, p.y, p.z);
                caster.setDeltaMovement(0, Math.min(0, caster.getDeltaMovement().y), 0);
                caster.hurtMarked = true;
                // tout ce qui est entre le point précédent et celui-ci se fait trancher (une seule fois)
                double w = epic ? 1.6 : 0.9;
                AABB zone = new AABB(start.add(d.scale(prev)), start.add(d.scale(s)))
                        .inflate(w, caster.getBbHeight() * 0.5, w).move(0, caster.getBbHeight() * 0.4, 0);
                Vec3 side = new Vec3(-d.z, 0, d.x);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone,
                        e -> e != caster && e.isAlive() && !e.isSpectator() && !Kinds.isAlly(caster, e)
                                && !(e instanceof com.evandouard.hxh.npc.NpcEntity))) {
                    if (!cut.add(e.getId())) continue;
                    Kinds.hurt(caster, e, damage);
                    double sgn = Math.signum(e.position().subtract(p).dot(side));
                    e.setDeltaMovement(side.x * sgn * 0.5 + d.x * 0.3, 0.3, side.z * sgn * 0.5 + d.z * 0.3);
                    e.hurtMarked = true;
                    NenFx.impactOn(caster, e, epic ? 1.6f : 1.1f, color);
                }
                // trace en croissant de coupe tout au long du fil
                NenFx.slash(caster, p.add(0, caster.getBbHeight() * 0.55, 0), epic ? 3.2f : 1.8f, color);
            });
        }
        // le dernier tick : éclat à l'arrivée
        NenTasks.later(ticks + 1, () -> {
            if (!caster.isAlive()) return;
            level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                    epic ? 1.2f : 0.5f, epic ? 0.8f : 1.6f);
            if (epic) NenFx.send(level, NenFx.Kind.IMPACT, caster, null, caster.position().add(0, 1, 0), 2.6f, 0xFFFFFFFF, 14);
        });
    }

    /** Détruit les blocs autour d'un point du trajet (entaille géante) : 5 de large, 4 de haut, un peu sous les pieds. */
    private static void carve(ServerLevel level, LivingEntity caster, Vec3 at) {
        int cx = (int) Math.floor(at.x), cz = (int) Math.floor(at.z), y0 = caster.blockPosition().getY();
        BlockState sample = null;
        int broken = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx * dx + dz * dz > 6) continue; // contour arrondi
                for (int dy = -1; dy <= 3; dy++) {
                    BlockPos p = new BlockPos(cx + dx, y0 + dy, cz + dz);
                    BlockState st = level.getBlockState(p);
                    if (st.isAir() || !NenProjectile.breakable(level, p, st)) continue;
                    if (sample == null) sample = st;
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
                    broken++;
                }
            }
        }
        if (broken > 0 && sample != null) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, sample),
                    at.x, y0 + 1.0, at.z, Math.min(24, 3 + broken / 4), 1.2, 0.8, 1.2, 0.2);
        }
    }
}
