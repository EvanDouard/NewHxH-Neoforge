package com.evandouard.hxh.control;

import com.evandouard.hxh.hatsu.FicheTechniques;
import com.evandouard.hxh.registry.ModBlocks;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Protocole de quarantaine de Cheadle : un cube de vrais blocs de Nen indestructibles (murs, plafond et sol) de
 * {@link #RADIUS} blocs de rayon. Les blocs d'origine sont mémorisés et remis à la fin (fin de durée, second lancement
 * de la technique ou arrêt du serveur). Les blocs qui portent des données (coffres, panneaux…) ne sont pas remplacés.
 */
public final class Quarantine {
    private Quarantine() {}

    public static final int RADIUS = 4;
    /** Le cube va de {@code -1} (sol) à {@code HEIGHT} (plafond) au-dessus des pieds du centre. */
    public static final int HEIGHT = 5;

    private static final class Cube {
        final ResourceKey<Level> dimension;
        final long until;
        final List<BlockPos> positions = new ArrayList<>();
        final List<BlockState> originals = new ArrayList<>();
        final List<UUID> bound = new ArrayList<>(); // ceux qui ne peuvent plus se téléporter

        Cube(ResourceKey<Level> dimension, long until) {
            this.dimension = dimension;
            this.until = until;
        }
    }

    private static final Map<UUID, Cube> CUBES = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(ServerStoppingEvent.class, e -> restoreAll(e.getServer()));
    }

    public static boolean isOpen(LivingEntity caster) {
        return CUBES.containsKey(caster.getUUID());
    }

    /** Nombre de blocs de Nen posés pour ce lanceur (0 si fermée). */
    public static int blockCount(LivingEntity caster) {
        Cube c = CUBES.get(caster.getUUID());
        return c == null ? 0 : c.positions.size();
    }

    /** Dresse le cube autour de {@code center} pour {@code ticks} ticks. Les êtres vivants d'{@code inside} sont ramenés dedans. */
    public static boolean open(LivingEntity caster, Vec3 center, long ticks, List<LivingEntity> inside) {
        if (!(caster.level() instanceof ServerLevel level)) return false;
        close(caster); // une seule quarantaine par lanceur
        Cube cube = new Cube(level.dimension(), level.getGameTime() + ticks);
        int cx = Mth_floor(center.x), cz = Mth_floor(center.z), y0 = Mth_floor(Math.min(caster.getY(), center.y));
        var barrier = ModBlocks.NEN_BARRIER.get().defaultBlockState();
        for (int dx = -RADIUS; dx <= RADIUS; dx++)
            for (int dz = -RADIUS; dz <= RADIUS; dz++)
                for (int dy = -1; dy <= HEIGHT; dy++) {
                    boolean shell = Math.abs(dx) == RADIUS || Math.abs(dz) == RADIUS || dy == -1 || dy == HEIGHT;
                    if (!shell) continue;
                    BlockPos pos = new BlockPos(cx + dx, y0 + dy, cz + dz);
                    BlockState old = level.getBlockState(pos);
                    if (old.is(barrier.getBlock()) || old.hasBlockEntity() || old.getDestroySpeed(level, pos) < 0) continue;
                    cube.positions.add(pos);
                    cube.originals.add(old);
                    level.setBlock(pos, barrier, 3);
                }
        CUBES.put(caster.getUUID(), cube);
        for (LivingEntity e : inside) {
            if (e != caster) { // personne ne s'échappe en se téléportant
                e.getPersistentData().putLong(com.evandouard.hxh.hatsu.Characters.RULES_KEY, cube.until);
                cube.bound.add(e.getUUID());
            }
            double x = Math.max(cx + 0.5 - (RADIUS - 1), Math.min(cx + 0.5 + (RADIUS - 1), e.getX()));
            double z = Math.max(cz + 0.5 - (RADIUS - 1), Math.min(cz + 0.5 + (RADIUS - 1), e.getZ()));
            if (x != e.getX() || z != e.getZ()) e.teleportTo(x, e.getY(), z);
        }
        return true;
    }

    private static int Mth_floor(double v) {
        return (int) Math.floor(v);
    }

    /** Ferme la quarantaine de ce lanceur : les blocs d'origine reviennent. @return true si elle était ouverte. */
    public static boolean close(LivingEntity caster) {
        Cube cube = CUBES.remove(caster.getUUID());
        if (cube == null || !(caster.level() instanceof ServerLevel level)) return false;
        restore(level.getServer().getLevel(cube.dimension), cube);
        return true;
    }

    private static void restore(ServerLevel level, Cube cube) {
        if (level == null) return;
        for (UUID id : cube.bound) {
            var e = level.getEntity(id);
            if (e != null && e.getPersistentData().getLong(com.evandouard.hxh.hatsu.Characters.RULES_KEY) == cube.until)
                e.getPersistentData().remove(com.evandouard.hxh.hatsu.Characters.RULES_KEY);
        }
        var barrier = ModBlocks.NEN_BARRIER.get();
        for (int i = 0; i < cube.positions.size(); i++) {
            BlockPos pos = cube.positions.get(i);
            if (level.getBlockState(pos).is(barrier)) level.setBlock(pos, cube.originals.get(i), 3);
        }
    }

    private static void restoreAll(MinecraftServer server) {
        for (Cube c : CUBES.values()) restore(server.getLevel(c.dimension), c);
        CUBES.clear();
    }

    private static void tick(MinecraftServer server) {
        if (CUBES.isEmpty()) return;
        for (var entry : new ArrayList<>(CUBES.entrySet())) {
            Cube cube = entry.getValue();
            ServerLevel level = server.getLevel(cube.dimension);
            if (level == null) { CUBES.remove(entry.getKey()); continue; }
            var owner = level.getEntity(entry.getKey());
            boolean over = level.getGameTime() >= cube.until || !(owner instanceof LivingEntity l) || !l.isAlive();
            if (!over) continue;
            CUBES.remove(entry.getKey());
            restore(level, cube);
            if (owner instanceof LivingEntity l) { // fin de durée : désactivée, la recharge démarre
                var tech = FicheTechniques.CHEADLE_QUARANTINE;
                var data = HunterStats.get(l);
                tech.end(l);
                data.setReadyAt(tech.id(), level.getGameTime() + tech.cooldownFor(data));
            }
        }
    }
}
