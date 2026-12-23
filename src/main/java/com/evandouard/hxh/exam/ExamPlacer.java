package com.evandouard.hxh.exam;

import com.evandouard.hxh.npc.NpcEntity;
import com.evandouard.hxh.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * En attendant le port de Dolle : le Navigateur attend les candidats près du point d'apparition du monde
 * (une seule fois par monde). {@code /hunter exam where} dit où il est.
 */
public final class ExamPlacer {
    /**
     * Position (absolue, x et z) du Navigateur dans le village de l'île de la Baleine : ancre du lieu + position du PNJ dans
     * world_places/whale_island_village.json. Lue dans les données (elle était écrite en dur avec les coordonnées d'avant l'agrandissement ×20,
     * donc le guide et son waypoint ne correspondaient plus). Repli : l'ancre du lieu ; null si le lieu n'existe pas.
     */
    public static int[] villageGuideXZ() {
        var place = com.evandouard.hxh.world.WorldPlaces.get("hxh:whale_island_village");
        if (place == null) return null;
        var entities = place.json().has("entities") ? place.json().getAsJsonArray("entities") : null;
        if (entities != null) for (var e : entities) {
            var o = e.getAsJsonObject();
            if (o.has("nbt") && o.get("nbt").getAsString().contains("npc:\"navigator\"")) {
                var pos = o.getAsJsonArray("pos");
                return new int[]{place.x() + pos.get(0).getAsInt(), place.z() + pos.get(2).getAsInt()};
            }
        }
        return new int[]{place.x(), place.z()};
    }

    private ExamPlacer() {}

    public static void onServerStarted(ServerStartedEvent event) {
        long t0 = System.currentTimeMillis();
        com.evandouard.hxh.HxHMod.LOGGER.info("[HxH] Démarrage : pose du Navigateur…");
        try {
            placeNavigator(event);
        } finally {
            com.evandouard.hxh.HxHMod.LOGGER.info("[HxH] Navigateur : terminé en {} ms", System.currentTimeMillis() - t0);
        }
    }

    private static void placeNavigator(ServerStartedEvent event) {
        ServerLevel overworld = event.getServer().overworld();
        ExamSavedData d = ExamSavedData.get(overworld);
        // Monde HxH disponible : le Navigateur vit dans le village de l'île de la Baleine (une structure d'Evan le remplacera)
        ServerLevel hxh = event.getServer().getLevel(com.evandouard.hxh.airship.Airship.WORLD);
        // Mondes créés avec les anciennes coordonnées : si le guide enregistré est loin de sa vraie place, on recommence la pose
        int[] expected = villageGuideXZ();
        if (d.navigatorHxh && expected != null && d.navigator != Long.MIN_VALUE) {
            BlockPos saved = BlockPos.of(d.navigator);
            if (Math.abs(saved.getX() - expected[0]) > 48 || Math.abs(saved.getZ() - expected[1]) > 48) {
                d.navigatorHxh = false;
                d.setDirty();
            }
        }
        if (hxh != null && !d.navigatorHxh) {
            if (placeInHxhWorld(overworld, hxh, d)) return;
        }
        if (d.navigator != Long.MIN_VALUE) return;
        BlockPos spawn = overworld.getSharedSpawnPos();
        BlockPos pos = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.offset(-14, 0, 6));
        NpcEntity npc = ModEntities.NPC.get().create(overworld);
        if (npc == null) return;
        npc.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        npc.setNpcId("navigator");
        npc.setHome(pos);
        overworld.addFreshEntity(npc);
        d.navigator = pos.asLong();
        d.setDirty();
    }

    /** Pose de village de l'île de la Baleine (si besoin), retrouve le Navigateur qui y est et retire l'ancien, resté dans le monde normal. */
    private static boolean placeInHxhWorld(ServerLevel overworld, ServerLevel hxh, ExamSavedData d) {
        int[] xz = villageGuideXZ();
        if (xz == null) return false;
        int ax = xz[0], az = xz[1];
        if (!com.evandouard.hxh.world.WorldPlaces.ensureBuilt(hxh, ax, az)) return false;
        var box = new net.minecraft.world.phys.AABB(ax - 6, hxh.getMinBuildHeight(), az - 6, ax + 6, hxh.getMaxBuildHeight(), az + 6);
        NpcEntity guide = null;
        for (NpcEntity n : hxh.getEntitiesOfClass(NpcEntity.class, box)) if (n.npcId().equals("navigator")) guide = n;
        if (guide == null) return false;
        if (d.navigator != Long.MIN_VALUE) {
            BlockPos old = BlockPos.of(d.navigator);
            for (NpcEntity n : overworld.getEntitiesOfClass(NpcEntity.class, new net.minecraft.world.phys.AABB(old).inflate(24, 128, 24)))
                if (n.npcId().equals("navigator")) n.discard();
        }
        d.navigator = guide.blockPosition().asLong();
        d.navigatorHxh = true;
        d.setDirty();
        com.evandouard.hxh.HxHMod.LOGGER.info("[HxH] Le Navigateur attend dans le monde HxH, en {}", guide.blockPosition());
        return true;
    }
}
