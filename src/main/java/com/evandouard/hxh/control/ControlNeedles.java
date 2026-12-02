package com.evandouard.hxh.control;

import com.evandouard.hxh.hatsu.Specials;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.util.UUID;

/**
 * Aiguille de contrôle d'Illumi : contrôle sans limite de durée, au plus {@link #MAX} cibles à la fois (la 6e
 * relâche la 1re). Fonctionne sur les mobs (même mécanisme que la Voix noire) et sur les joueurs ({@link PlayerControl}).
 */
public final class ControlNeedles {
    private ControlNeedles() {}

    public static final int MAX = 5;
    public static final String LIST = "hxh_needles";
    /** « Pour toujours » : assez loin pour ne jamais expirer. */
    public static final long FOREVER = Long.MAX_VALUE / 4;

    /** Plante une aiguille. @return false si la cible ne peut pas être contrôlée. */
    public static boolean plant(LivingEntity caster, LivingEntity target) {
        return plant(caster, target, LIST, MAX);
    }

    /** Comme {@link #plant(LivingEntity, LivingEntity)}, avec sa propre liste et son propre maximum (Terpsichora…). */
    public static boolean plant(LivingEntity caster, LivingEntity target, String listKey, int max) {
        if (!(caster.level() instanceof ServerLevel level) || !Specials.canControl(caster, target) || target == caster) return false;
        if (target instanceof ServerPlayer player) {
            if (!PlayerControl.canControl(caster, player)) return false;
        } else if (!(target instanceof Mob)) {
            return false;
        }
        var tag = caster.getPersistentData();
        ListTag list = tag.getList(listKey, Tag.TAG_INT_ARRAY);
        // Déjà sous aiguille : rien à faire
        for (Tag t : list) if (NbtUtils.loadUUID(t).equals(target.getUUID())) return true;
        while (list.size() >= max) {
            release(level, NbtUtils.loadUUID(list.get(0)));
            list.remove(0);
        }
        if (target instanceof ServerPlayer player) {
            if (!PlayerControl.control(caster, player, FOREVER)) return false;
        } else {
            Mob mob = (Mob) target;
            mob.getPersistentData().putUUID(Specials.CONTROLLED_BY, caster.getUUID());
            mob.getPersistentData().putLong(Specials.CONTROLLED_UNTIL, FOREVER);
            mob.setTarget(null);
        }
        list.add(NbtUtils.createUUID(target.getUUID()));
        tag.put(listKey, list);
        return true;
    }

    /** Nombre de cibles sous les aiguilles de ce lanceur. */
    public static int count(LivingEntity caster) {
        return count(caster, LIST);
    }

    public static int count(LivingEntity caster, String listKey) {
        return caster.getPersistentData().getList(listKey, Tag.TAG_INT_ARRAY).size();
    }

    /** Relâche une cible (mob ou joueur). */
    private static void release(ServerLevel level, UUID id) {
        var e = level.getEntity(id);
        if (e instanceof ServerPlayer player) PlayerControl.release(player, true);
        else if (e instanceof Mob mob) {
            mob.getPersistentData().remove(Specials.CONTROLLED_BY);
            mob.getPersistentData().remove(Specials.CONTROLLED_UNTIL);
            mob.setTarget(null);
        }
    }
}
