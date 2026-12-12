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
        if (!(caster.level() instanceof ServerLevel level) || target == caster) return false;
        // déjà sous CETTE aiguille et vraiment tenue : rien à refaire (sans repasser par la règle « jamais deux fois »)
        if (listed(caster, target, listKey) && stillControlled(caster, target)) return true;
        if (!Specials.canControl(caster, target)) return false;
        if (target instanceof ServerPlayer player) {
            if (!PlayerControl.canControl(caster, player)) return false;
        } else if (!(target instanceof Mob)) {
            return false;
        }
        var tag = caster.getPersistentData();
        ListTag list = tag.getList(listKey, Tag.TAG_INT_ARRAY);
        // Déjà sous aiguille (et vraiment contrôlée) : rien à faire. Une entrée périmée (cible libérée entre-temps) est retirée.
        for (int i = list.size() - 1; i >= 0; i--) {
            UUID id = NbtUtils.loadUUID(list.get(i));
            if (!id.equals(target.getUUID())) continue;
            if (stillControlled(caster, target)) return true;
            list.remove(i);
        }
        // on retire d'abord les entrées mortes ou relâchées (une marionnette défaite libère sa place)
        for (int i = list.size() - 1; i >= 0; i--) {
            var e = level.getEntity(NbtUtils.loadUUID(list.get(i)));
            if (!(e instanceof LivingEntity le) || !le.isAlive() || !stillControlled(caster, le)) list.remove(i);
        }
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
            mob.removeEffect(com.evandouard.hxh.effect.ModEffects.FEAR); // sous contrôle, plus de peur de son maître
        }
        list.add(NbtUtils.createUUID(target.getUUID()));
        tag.put(listKey, list);
        return true;
    }

    private static boolean listed(LivingEntity caster, LivingEntity target, String listKey) {
        ListTag list = caster.getPersistentData().getList(listKey, Tag.TAG_INT_ARRAY);
        for (int i = 0; i < list.size(); i++) if (NbtUtils.loadUUID(list.get(i)).equals(target.getUUID())) return true;
        return false;
    }

    /** La cible est-elle réellement tenue par ce lanceur en ce moment (joueur : corps contrôlé ; mob : marque de contrôle) ? */
    static boolean stillControlled(LivingEntity caster, LivingEntity target) {
        if (target instanceof ServerPlayer p) return PlayerControl.isControlled(p);
        var tag = target.getPersistentData();
        return tag.hasUUID(Specials.CONTROLLED_BY) && tag.getUUID(Specials.CONTROLLED_BY).equals(caster.getUUID());
    }

    /** Nombre de cibles sous les aiguilles de ce lanceur. */
    public static int count(LivingEntity caster) {
        return count(caster, LIST);
    }

    public static int count(LivingEntity caster, String listKey) {
        return caster.getPersistentData().getList(listKey, Tag.TAG_INT_ARRAY).size();
    }

    /**
     * Relâche TOUT ce que ce lanceur contrôle (aiguilles, Terpsichora, marionnettes, Voix noire, joueurs tenus) :
     * à sa mort, ou quand il change de technique.
     */
    public static void releaseAll(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        for (String key : new String[] {LIST, com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_LIST, com.evandouard.hxh.hatsu.FicheTechniques.PUPPETS_LIST}) {
            ListTag list = caster.getPersistentData().getList(key, Tag.TAG_INT_ARRAY);
            for (int i = 0; i < list.size(); i++) release(level, NbtUtils.loadUUID(list.get(i)));
            caster.getPersistentData().remove(key);
        }
        PlayerControl.releaseBy(caster.getUUID());
        for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
            if (e instanceof Mob mob && mob != caster) {
                var tag = mob.getPersistentData();
                if (tag.hasUUID(Specials.CONTROLLED_BY) && tag.getUUID(Specials.CONTROLLED_BY).equals(caster.getUUID())) release(level, mob.getUUID());
            }
        }
    }

    /** Relâche une cible (mob ou joueur). */
    public static void release(ServerLevel level, UUID id) {
        var e = level.getEntity(id);
        if (e instanceof ServerPlayer player) PlayerControl.release(player, true);
        else if (e instanceof Mob mob) {
            com.evandouard.hxh.fx.NenFx.clearFx(mob);
            mob.getPersistentData().remove(Specials.CONTROLLED_BY);
            mob.getPersistentData().remove(Specials.CONTROLLED_UNTIL);
            mob.setTarget(null);
        }
    }
}
