package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.network.DisguisePayload;
import com.evandouard.hxh.nen.NenSenses;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Métamorphose d'Illumi : il prend pour {@link #TICKS} le physique et les organisations d'un joueur ou d'une
 * entité (Gon, Netero…). Les organisations sont copiées à l'instant du déguisement ; le physique est affiché par
 * le client (voir {@code DisguiseClient}), sauf à qui a un Gyo de maîtrise {@link #GYO_SEE_THROUGH}.
 */
public final class Disguise {
    private Disguise() {}

    public static final String KEY = "hxh_disguise", UNTIL = "hxh_disguise_until", ORGS = "hxh_disguise_orgs";
    /** Durée du déguisement : 60 s. */
    public static final int TICKS = 1200;
    /** Maîtrise du Gyo qui perce le déguisement (très avancée). */
    public static final int GYO_SEE_THROUGH = 80;
    /** Préfixe de la clé quand on copie un joueur : {@code player:<uuid>} ; sinon c'est l'identifiant du type d'entité. */
    public static final String PLAYER = "player:";

    /** Prend l'apparence de {@code target}. @return false si c'est impossible (soi-même, cible inconnue). */
    public static boolean start(LivingEntity caster, LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel level) || target == null || target == caster) return false;
        String key = key(target);
        if (key.isEmpty()) key = target instanceof net.minecraft.world.entity.player.Player p
                ? PLAYER + p.getUUID() : EntityType.getKey(target.getType()).toString();
        // mêmes organisations que la cible (ou que celle dont elle porte déjà le déguisement)
        Set<String> orgs = orgs(target) != null ? orgs(target) : com.evandouard.hxh.org.Organizations.memberships(target);
        ListTag list = new ListTag();
        for (String o : orgs) list.add(StringTag.valueOf(o));
        var tag = caster.getPersistentData();
        tag.putString(KEY, key);
        tag.putLong(UNTIL, level.getGameTime() + TICKS);
        tag.put(ORGS, list);
        broadcast(caster, key);
        return true;
    }

    /** Reprend sa vraie apparence. */
    public static void end(LivingEntity caster) {
        var tag = caster.getPersistentData();
        if (!tag.contains(KEY)) return;
        tag.remove(KEY);
        tag.remove(UNTIL);
        tag.remove(ORGS);
        broadcast(caster, "");
    }

    /** Clé de l'apparence copiée, ou « » si l'entité n'est pas déguisée (ou si le déguisement a expiré). */
    public static String key(LivingEntity e) {
        var tag = e.getPersistentData();
        if (!tag.contains(KEY) || !(e.level() instanceof ServerLevel level) || level.getGameTime() > tag.getLong(UNTIL)) return "";
        return tag.getString(KEY);
    }

    /** Organisations copiées par le déguisement, ou null si l'entité n'est pas déguisée. */
    public static Set<String> orgs(LivingEntity e) {
        if (key(e).isEmpty()) return null;
        Set<String> out = new LinkedHashSet<>();
        for (Tag t : e.getPersistentData().getList(ORGS, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    /** Chaque seconde : fin à l'expiration, sinon on rafraîchit l'apparence chez les clients (ils en gardent 2,5 s). */
    public static void tick(LivingEntity e) {
        var tag = e.getPersistentData();
        if (!tag.contains(KEY) || e.tickCount % 20 != 0 || !(e.level() instanceof ServerLevel level)) return;
        if (!e.isAlive() || level.getGameTime() > tag.getLong(UNTIL)) {
            end(e);
            return;
        }
        broadcast(e, tag.getString(KEY));
    }

    /** Un Gyo assez avancé perce-t-il le déguisement ? (même seuil côté client) */
    public static boolean seesThrough(LivingEntity viewer) {
        return NenSenses.gyoLevel(viewer) >= GYO_SEE_THROUGH;
    }

    private static void broadcast(LivingEntity e, String key) {
        if (e.level().isClientSide()) return;
        var payload = new DisguisePayload(e.getId(), key);
        if (e instanceof ServerPlayer sp) PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, payload);
        else PacketDistributor.sendToPlayersTrackingEntity(e, payload);
    }
}
