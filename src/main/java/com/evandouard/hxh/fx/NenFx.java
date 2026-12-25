package com.evandouard.hxh.fx;

import com.evandouard.hxh.HxHMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * Effets visuels du Nen dessinés par le mod (direction artistique : traits noirs, formes dessinées, pas de
 * particules de Minecraft). Le serveur décide de l'effet ; les clients proches le dessinent et le font suivre
 * les entités concernées (une chaîne reste accrochée à la cible qui bouge).
 */
public final class NenFx {
    /** Les sortes d'effets. */
    public enum Kind {
        /** Étoile d'impact manga au point visé. */
        IMPACT,
        /** Croissant de coupure (Ciseaux, coups tranchants). */
        SLASH,
        /** Anneau qui s'élargit au sol. */
        SHOCKWAVE,
        /** Boule d'aura qui file du lanceur vers la cible (ou le point visé), puis impact. */
        ORB,
        /** Éclair dentelé du lanceur à la cible. */
        BOLT,
        /** Arcs électriques autour du corps pendant la durée (Godspeed). */
        CRACKLE,
        /** Chaîne de la main du lanceur jusqu'à la cible, qui s'enroule autour d'elle (Chain Jail). */
        CHAIN,
        /** Chaîne à croix enroulée autour de la main du lanceur (Holy Chain). */
        HOLY_CHAIN,
        /** Aiguille lancée qui reste plantée dans la cible. */
        NEEDLE,
        /** Montée d'aura : anneau qui remonte le long du corps et lueur (renforcements, transformations). */
        FLARE,
        /** Boule d'aura qui grossit à côté du lanceur pendant une charge (Pierre de Gon). */
        CHARGE_ORB,
        /** Efface les effets en cours du lanceur (fin de charge). */
        CLEAR,
        /** Les blocs du sol sautent en vague autour du point (coup lourd). Taille = rayon. */
        QUAKE,
        /** Image d'impact plein écran (éclair, lignes de vitesse) pour les joueurs proches de la cible. */
        IMPACT_FRAME,
        /** Papier : vague d'aura en cône qui part de la paume. Point = bout du cône, taille = longueur. */
        PALM_WAVE,
        /** Poing de Leorio : il frappe dans un portail près de sa main, le poing ressort d'un portail à côté de la cible. */
        WARP_FIST,
        /** Illumi se transforme : aiguilles plantées dans sa propre tête, aura sombre qui palpite (toute la durée). */
        NEEDLE_CROWN,
        /** Terpsichora de Pitou : des fils d'aura tirent le corps d'en haut, comme une marionnette (toute la durée). */
        PUPPET_STRINGS,
        /** Bungee Gum : bande élastique rose entre Hisoka (source) et sa cible, toute la durée du lien. */
        GUM_LINK,
        /** Docteur Blythe : la poupée-chirurgienne flotte au-dessus du patient (cible) et recoud, reliée à Pitou. */
        DOLL,
        /** Texture Surprise : une gerbe de cartes à jouer s'envole autour d'Hisoka quand il disparaît. */
        CARD_BURST,
        /**
         * Image dessinée ({@link Sprite}, numéro passé dans « cible ») : derrière le lanceur (statue de Kannon), au
         * point visé, ou au-dessus d'une tête ; apparaît puis s'efface. Taille = hauteur en blocs.
         */
        SPRITE,
        /**
         * Repérage (remplace la lueur de Minecraft) : crochets de visée et pointe au-dessus de la cible, vus à travers
         * les murs, envoyés au seul joueur qui a repéré (source). Un nouveau repérage de la même cible remplace l'ancien.
         */
        MARK,
        /** Mort d'un mob (remplace le nuage blanc de Minecraft) : giclée d'encre qui se disperse. Taille = hauteur. */
        DISSOLVE,
        /**
         * Réaction du verre de divination (point = fond du verre, taille = numéro du type de Nen) : l'eau déborde,
         * change de couleur, des cristaux apparaissent, le goût change (bulles), la feuille tourne, ou elle se fane.
         */
        DIVINATION,
        /** Éclats du sol arrachés par un coup (remplace les particules de blocs de Minecraft). Taille = nombre, couleur = celle du bloc. */
        DEBRIS,
        /**
         * Temps ralenti autour du lanceur (Prière de Netero contre une cible très rapide) : dôme gris et cadran autour
         * de lui, et pour les joueurs dedans l'écran passe en sépia, avec des aiguilles d'horloge au bord. Taille = rayon.
         */
        TIME_SLOW,
        /** Bulle de Killua (Faster ! Faster !) : sphère bleue fixe au point où elle a été ouverte. */
        TIME_SPHERE,
        /** Poing électrique de Killua : une boule de foudre crépitante dans la main (façon Chidori), arcs jaillissant vers l'avant. */
        SHIDORI,
        /** Jajanken ultime : sphère blanche éblouissante qui s'étend très vite jusqu'au rayon de l'explosion puis disparaît. Taille = rayon. */
        BLAST_SPHERE,
        /** Jajanken Pierre (nouvelle version), charge : l'aura quitte le corps pour un petit cercle dans le poing. Taille 1 = classique, 2 = ultime. */
        JAJANKEN_CHARGE,
        /** Jajanken Pierre (nouvelle version), frappe : éclat au point touché, ondes, lignes du creusement. Taille : charge (0-1), +2 pour l'ultime. */
        JAJANKEN_STRIKE,
        /** Kick & Jajanken : étape de la cinématique (taille = numéro d'étape, voir KickJajanken.Stage) ; la caméra du lanceur la suit. */
        KICK_STAGE,
        /** Jajanken : Pierre (boule lancée), libération : éclair et pointes d'énergie au départ du coup. Taille 1 = classique, 2 = ultime. */
        GON_BURST,
        /** Frappe chargée parfaite : disque d'énergie vertical, face tournée vers la cible, qui avance dans la direction du coup (attaquant → cible). */
        STRIKE_WAVE,
        /** Coup de pied de base : petit plan de caméra sur le joueur qui frappe (aucun effet visible). */
        KICK_CAM
    }

    /** Images dessinées des techniques (textures {@code textures/fx/sprite_<nom>.png}). Ajouter à la fin seulement. */
    public enum Sprite {
        /** Statue de Kannon aux mille mains, derrière Netero. */
        KANNON,
        /** Mains dorées de Kannon autour des poings de Netero. */
        KANNON_HANDS,
        /** Soleil de feu au-dessus de Feitan (Soleil levant). */
        SUN,
        /** Pot-Clean, le petit génie de Knuckle, au-dessus de sa cible. */
        POT_CLEAN,
        /** Marque de Knov sur une porte (vue au Gyo). */
        DOOR_MARK,
        /** Ailes de papillon de Shaiapouf, dans son dos en vol. */
        WINGS,
        /** Dragon d'aura de Zeno qui file du lanceur vers le point visé. */
        DRAGON,
        /** Petit dragon qui pique du ciel sur le point (Plongée du dragon). */
        DRAGON_DIVE,
        /** Cookie, la masseuse de Biscuit, à côté d'elle. */
        COOKIE,
        /** Démon d'aura de Razor, posé au point. */
        DEMON,
        /** Soldat de fumée de Morel, posé au point. */
        SMOKE_SOLDIER,
        /** Blinky, l'aspirateur de Shizuku, devant elle. */
        BLINKY,
        /** Livre de Chrollo, ouvert dans sa main. */
        BOOK,
        /** Clown-roulette de Kite, au-dessus de lui. */
        CLOWN,
        /** Cœur rose de Pariston, au-dessus de la cible. */
        HEART,
        /** Note de musique de Senritsu, au point. */
        NOTE,
        /** Feuille de papier de Kalluto, qui virevolte au point. */
        PAPER,
        /** Bombe de Genthru collée à la cible, compte à rebours en chiffres (durée = délai). */
        BOMB,
        /** Faux de Kite, dans sa main (fauche). */
        SCYTHE,
        /** Fusil de Kite, dans sa main. */
        RIFLE,
        /** Bâton de Kite, dans sa main. */
        STAFF,
        /** Peur : goutte de sueur et traits de tremblement au-dessus de la tête (taille = niveau de peur). */
        FEAR
    }

    /**
     * Données d'un effet : sorte, entité source et cible (-1 = aucune), point visé, taille, couleur ARGB, durée.
     */
    public record Payload(int kind, int source, int target, double x, double y, double z, float size, int color,
                          int duration) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(HxHMod.id("nen_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> STREAM_CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.kind);
                    buf.writeVarInt(p.source);
                    buf.writeVarInt(p.target);
                    buf.writeDouble(p.x);
                    buf.writeDouble(p.y);
                    buf.writeDouble(p.z);
                    buf.writeFloat(p.size);
                    buf.writeInt(p.color);
                    buf.writeVarInt(p.duration);
                },
                buf -> new Payload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readDouble(),
                        buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readInt(), buf.readVarInt()));

        public Kind kindEnum() {
            Kind[] all = Kind.values();
            return kind >= 0 && kind < all.length ? all[kind] : Kind.IMPACT;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(Payload payload, IPayloadContext context) {
            context.enqueueWork(() -> clientHandler.accept(payload));
        }
    }

    /** Rempli par le client au démarrage. */
    public static Consumer<Payload> clientHandler = p -> {};

    /** Distance à laquelle les joueurs voient les effets. */
    public static final double VIEW_RANGE = 64;

    private NenFx() {}

    // ---------- Couleurs (aura par type) ----------
    public static final int ENHANCER = 0xFFFF8A3C, TRANSMUTER = 0xFF7FD8FF, EMITTER = 0xFFFF5FA8,
            CONJURER = 0xFFC9D4E6, MANIPULATOR = 0xFFB06BFF, SPECIALIST = 0xFF8A3CFF,
            WHITE = 0xFFFFFFFF, GOLD = 0xFFFFD23F, HEAL = 0xFF52D273, DARK = 0xFF5A2A7A,
            HISOKA = 0xFFFF6FB5;

    /** Envoie l'effet aux joueurs proches. */
    public static void send(ServerLevel level, Kind kind, Entity source, Entity target, Vec3 at, float size, int color,
                            int duration) {
        Payload p = new Payload(kind.ordinal(), source == null ? -1 : source.getId(), target == null ? -1 : target.getId(),
                at.x, at.y, at.z, size, color, duration);
        // Seulement aux joueurs proches qui ont le mod (pas aux faux joueurs des tests)
        for (net.minecraft.server.level.ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= VIEW_RANGE * VIEW_RANGE) com.evandouard.hxh.network.HxHNetwork.sendTo(player, p);
        }
    }

    // ---------- Raccourcis ----------

    /**
     * Image dessinée {@code sprite}. Accrochée à {@code anchor} (suit l'entité) si non nul, sinon posée en {@code at}.
     */
    /**
     * Les créatures invoquées ont un modèle GeckoLib (voir {@link com.evandouard.hxh.summon.NenSummons}) : au lieu de
     * l'image, on pose l'invocation au bon endroit (à côté, devant, au-dessus du lanceur ou de la cible, ou au point).
     */
    private static boolean summonInstead(ServerLevel level, Sprite sprite, Entity anchor, Vec3 at, float size, int color, int duration) {
        com.evandouard.hxh.summon.NenSummonEntity.Anchor A;
        String model;
        float scale, off;
        switch (sprite) {
            case COOKIE -> { model = com.evandouard.hxh.summon.NenSummons.COOKIE; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.BESIDE; scale = size * 0.9f; off = 1.1f; }
            case BLINKY -> { model = com.evandouard.hxh.summon.NenSummons.BLINKY; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.FRONT; scale = size * 0.5f; off = 1.3f; }
            case CLOWN -> { model = com.evandouard.hxh.summon.NenSummons.CLOWN; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.ABOVE; scale = size * 0.62f; off = 0.3f; }
            case BOMB -> { model = com.evandouard.hxh.summon.NenSummons.BOMB; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.ABOVE; scale = size * 0.55f; off = 0.35f; }
            case DEMON -> { model = com.evandouard.hxh.summon.NenSummons.DEMON; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.FIXED; scale = size * 0.45f; off = 1.2f; }
            case SMOKE_SOLDIER -> { model = com.evandouard.hxh.summon.NenSummons.SMOKE_SOLDIER; A = com.evandouard.hxh.summon.NenSummonEntity.Anchor.FIXED; scale = size * 0.48f; off = 1.0f; }
            default -> { return false; }
        }
        int tint = 0xF0FFFFFF;
        if (A != com.evandouard.hxh.summon.NenSummonEntity.Anchor.FIXED) {
            if (anchor == null) return false;
            if (sprite == Sprite.BOMB || sprite == Sprite.CLOWN)
                com.evandouard.hxh.summon.NenSummons.dismiss(level, model, anchor);
            com.evandouard.hxh.summon.NenSummons.keep(level, anchor, model, anchor, A, scale, off, tint, duration);
            return true;
        }
        // posé au point (pieds au sol sous le point de l'image), tourné vers l'entité vivante la plus proche
        Vec3 base = at.subtract(0, off, 0);
        com.evandouard.hxh.summon.NenSummonEntity e = com.evandouard.hxh.summon.NenSummons.spawnAt(level, null, model, null,
                base, A, scale, 0f, sprite == Sprite.SMOKE_SOLDIER ? 0xD0FFFFFF : tint, duration + 10);
        if (e == null) return true;
        net.minecraft.world.entity.LivingEntity near = level.getNearestEntity(net.minecraft.world.entity.LivingEntity.class,
                net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight(), null,
                base.x, base.y, base.z, new net.minecraft.world.phys.AABB(base, base).inflate(12));
        if (near != null) {
            Vec3 d = near.position().subtract(base);
            e.face(new Vec3(d.x, 0, d.z));
        }
        e.actLater("strike", 6);
        return true;
    }

    public static void sprite(ServerLevel level, Sprite sprite, Entity anchor, Vec3 at, float size, int color, int duration) {
        // les dragons de Zeno sont des modèles GeckoLib qui volent jusqu'au point (plus des images)
        if (sprite == Sprite.DRAGON) {
            Vec3 from = anchor != null ? anchor.getEyePosition() : at.add(0, 3, 0);
            com.evandouard.hxh.summon.NenSummonEntity d = com.evandouard.hxh.summon.NenSummons.fly(level, anchor,
                    com.evandouard.hxh.summon.NenSummons.DRAGON, from, at, Math.max(4, duration / 2), 1.6f, size / 3.5f,
                    0xF0FFFFFF, duration + 6);
            if (d != null) d.actLater("strike", Math.max(3, duration / 2 - 2));
            return;
        }
        if (summonInstead(level, sprite, anchor, at, size, color, duration)) return;
        if (sprite == Sprite.DRAGON_DIVE) {
            com.evandouard.hxh.summon.NenSummons.fly(level, anchor, com.evandouard.hxh.summon.NenSummons.DRAGON,
                    at.add(0.6, 7, 0.6), at, Math.max(3, duration - 2), 0f, size / 4.5f, 0xE8FFFFFF, duration + 4);
            return;
        }
        Payload p = new Payload(Kind.SPRITE.ordinal(), anchor == null ? -1 : anchor.getId(), sprite.ordinal(),
                at.x, at.y, at.z, size, color, duration);
        for (net.minecraft.server.level.ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= VIEW_RANGE * VIEW_RANGE) com.evandouard.hxh.network.HxHNetwork.sendTo(player, p);
        }
    }

    public static void impactAt(ServerLevel level, Vec3 at, float size, int color) {
        send(level, Kind.IMPACT, null, null, at, size, color, 9);
    }

    public static void slashAt(ServerLevel level, Vec3 at, float size, int color) {
        send(level, Kind.SLASH, null, null, at, size, color, 7);
    }

    /** Sphère blanche éblouissante qui précède la déflagration du Jajanken ultime (8 ticks). */
    public static void blastSphereAt(ServerLevel level, Vec3 at, float radius) {
        send(level, Kind.BLAST_SPHERE, null, null, at, radius, 0xFFFFFFFF, 8);
    }

    public static void shockwaveAt(ServerLevel level, Vec3 at, float radius, int color) {
        send(level, Kind.SHOCKWAVE, null, null, at, radius, color, 14);
    }

    /** Masse d'aura tenue entre les mains pendant {@code ticks} (Renvoi de projectile d'Hisoka). */
    public static void auraMass(LivingEntity caster, int color, int ticks) {
        if (caster.level() instanceof ServerLevel s) send(s, Kind.CHARGE_ORB, caster, null, caster.position(), 3f, color, ticks);
    }

    /** Boule de la Pierre à côté du lanceur pendant la charge (jusqu'à {@code maxTicks}). */
    public static void chargeOrb(LivingEntity caster, int color, int maxTicks, boolean epic) {
        // taille : 1 = Pierre normale (demi-joueur, couleurs), 2 = sans retenue (enfle puis se recondense, aveuglante)
        if (caster.level() instanceof ServerLevel s) {
            send(s, Kind.CHARGE_ORB, caster, null, caster.position(), epic ? 2f : 1f, color, maxTicks);
        }
    }

    /** Annonce un coup de pied de base au client du lanceur (caméra). */
    public static void kickCam(LivingEntity attacker) {
        if (attacker.level() instanceof ServerLevel s && attacker instanceof net.minecraft.server.level.ServerPlayer)
            send(s, Kind.KICK_CAM, attacker, null, attacker.position(), 0f, 0xFFFFFFFF, 16);
    }

    /** Onde de choc frontale du coup : disque perpendiculaire à la direction attaquant → cible (voir {@link Kind#STRIKE_WAVE}). */
    public static void strikeWave(LivingEntity attacker, LivingEntity target, float size, int color) {
        if (attacker.level() instanceof ServerLevel s) send(s, Kind.STRIKE_WAVE, attacker, target, target.getBoundingBox().getCenter(), size, color, 18);
    }

    /** Explosion lumineuse au départ de la boule de Gon (libération de la charge). */
    public static void gonBurst(LivingEntity caster, boolean epic) {
        if (caster.level() instanceof ServerLevel s) send(s, Kind.GON_BURST, caster, null, caster.position(), epic ? 2f : 1f, 0xFFFFFFFF, 8);
    }

    /** Retire tous les effets accrochés au lanceur (changement de kit). */
    public static void clearAll(Entity caster) {
        if (caster.level() instanceof ServerLevel s) send(s, Kind.CLEAR, caster, null, caster.position(), 2f, 0, 1);
    }

    /** Efface seulement les effets visuels en cours du lanceur (sans renvoyer ses invocations). */
    public static void clearFx(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel s) send(s, Kind.CLEAR, entity, null, entity.position(), 1f, 0, 1);
    }

    /** Retire sur-le-champ les chaînes de ce lanceur (Chain Jail lancée, évadée ou relâchée). */
    public static void clearChains(Entity owner) {
        if (owner.level() instanceof ServerLevel s) send(s, Kind.CLEAR, owner, null, owner.position(), 3f, 0, 1);
    }

    public static void clear(LivingEntity caster) {
        if (caster.level() instanceof ServerLevel s) {
            send(s, Kind.CLEAR, caster, null, caster.position(), 1f, 0, 1);
            com.evandouard.hxh.summon.NenSummons.dismissOwned(s, caster);
        }
    }

    public static void impact(LivingEntity source, Vec3 at, float size, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.IMPACT, source, null, at, size, color, 8);
    }

    public static void impactOn(LivingEntity source, LivingEntity target, float size, int color) {
        impact(source, target.getBoundingBox().getCenter(), size, color);
    }

    public static void slash(LivingEntity source, Vec3 at, float size, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.SLASH, source, null, at, size, color, 7);
    }

    public static void shockwave(LivingEntity source, float radius, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.SHOCKWAVE, source, null, source.position(), radius, color, 12);
    }

    /** Boule d'aura vers la cible (ou vers {@code at} si pas de cible). */
    public static void orb(LivingEntity source, LivingEntity target, Vec3 at, float size, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.ORB, source, target, at, size, color, 30);
    }

    public static void bolt(LivingEntity source, LivingEntity target, Vec3 at, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.BOLT, source, target, at, 1f, color, 8);
    }

    public static void crackle(LivingEntity entity, int color, int duration) {
        if (entity.level() instanceof ServerLevel s) send(s, Kind.CRACKLE, entity, null, entity.position(), 1f, color, duration);
    }

    public static void timeSlow(LivingEntity source, float radius, int duration) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.TIME_SLOW, source, null, source.position(), radius, 0xFFE8D9A8, duration);
    }

    public static void timeSphere(LivingEntity source, float radius, int duration) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.TIME_SPHERE, source, null, source.position(), radius, 0xFF4AA8FF, duration);
    }

    public static void shidori(LivingEntity caster, int color, int duration) {
        if (caster.level() instanceof ServerLevel s) send(s, Kind.SHIDORI, caster, null, caster.position(), 1f, color, duration);
    }

    /** Variantes de {@link Kind#CHAIN} (passées dans la taille) : chaque chaîne de Kurapika a sa pointe et sa fin. */
    public static final int CHAIN_JAIL = 1, CHAIN_THROW = 2, CHAIN_STEAL = 3, CHAIN_JUDGMENT = 4, THREAD = 5, YOYO = 6, CHAIN_SWEEP = 7, CHAIN_BIND = 8, CHAIN_HOLY = 9;

    public static void chain(LivingEntity source, LivingEntity target, Vec3 at, int color, int duration) {
        chain(source, target, at, color, duration, CHAIN_JAIL);
    }

    public static void chain(LivingEntity source, LivingEntity target, Vec3 at, int color, int duration, int variant) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.CHAIN, source, target, at, variant, color, duration);
    }

    public static void holyChain(LivingEntity source, int color, int duration) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.HOLY_CHAIN, source, null, source.position(), 1f, color, duration);
    }

    public static void needle(LivingEntity source, LivingEntity target, Vec3 at, int duration) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.NEEDLE, source, target, at, 1f, WHITE, duration);
    }

    public static void warpFist(LivingEntity source, LivingEntity target, Vec3 at, float size, int color) {
        if (source.level() instanceof ServerLevel s) send(s, Kind.WARP_FIST, source, target, at, size, color, 16);
    }

    public static void needleCrown(LivingEntity entity, int color, int duration) {
        if (entity.level() instanceof ServerLevel s) send(s, Kind.NEEDLE_CROWN, entity, null, entity.position(), 1f, color, duration);
    }

    public static void puppetStrings(LivingEntity entity, int color, int duration) {
        puppetStrings(entity, color, duration, 0f);
    }

    /** Comme {@link #puppetStrings(LivingEntity, int, int)}, avec une taille minimale du marionnettiste (petits mobs). */
    public static void puppetStrings(LivingEntity entity, int color, int duration, float minScale) {
        if (entity.level() instanceof ServerLevel s) {
            send(s, Kind.PUPPET_STRINGS, entity, null, entity.position(), 1f, color, duration);
            // la marionnette Terpsichora (modèle GeckoLib) se tient derrière et tient les fils
            com.evandouard.hxh.summon.NenSummonEntity puppet = com.evandouard.hxh.summon.NenSummons.spawn(s, entity,
                    com.evandouard.hxh.summon.NenSummons.TERPSICHORA, entity, com.evandouard.hxh.summon.NenSummonEntity.Anchor.BEHIND,
                    Math.max(minScale, entity.getBbHeight() / 1.8f), 0.9f, 0xC0000000 | (color & 0xFFFFFF), duration);
            if (puppet != null) puppet.actLater("pull", 4);
        }
    }

    public static void gumLink(LivingEntity owner, LivingEntity target, int duration) {
        if (owner.level() instanceof ServerLevel s) send(s, Kind.GUM_LINK, owner, target, target.position(), 1f, HISOKA, duration);
    }

    public static void doll(LivingEntity caster, LivingEntity patient, int duration) {
        if (caster.level() instanceof ServerLevel s) {
            send(s, Kind.DOLL, caster, patient, patient.position(), 1f, SPECIALIST, duration);
            // Docteur Blythe elle-même : modèle GeckoLib qui flotte au-dessus du patient
            com.evandouard.hxh.summon.NenSummons.dismiss(s, com.evandouard.hxh.summon.NenSummons.DOCTOR_BLYTHE, patient);
            com.evandouard.hxh.summon.NenSummons.spawn(s, caster, com.evandouard.hxh.summon.NenSummons.DOCTOR_BLYTHE, patient,
                    com.evandouard.hxh.summon.NenSummonEntity.Anchor.ABOVE, 1.2f, 0.35f, 0xF8FFFFFF, duration);
        }
    }

    public static void cardBurst(LivingEntity caster) {
        if (caster.level() instanceof ServerLevel s) {
            send(s, Kind.CARD_BURST, caster, null, caster.getBoundingBox().getCenter(), 1f, HISOKA, 24);
        }
    }

    public static void palmWave(LivingEntity caster, double length, int color) {
        if (caster.level() instanceof ServerLevel s) {
            Vec3 end = caster.getEyePosition().add(caster.getLookAngle().scale(length));
            send(s, Kind.PALM_WAVE, caster, null, end, (float) length, color, 12);
        }
    }

    public static void quake(ServerLevel level, Vec3 at, float radius) {
        send(level, Kind.QUAKE, null, null, at, radius, WHITE, (int) (radius * 2 + 10));
    }

    /** Image d'impact : vue par les joueurs à moins de 24 blocs de la cible. */
    public static void impactFrame(LivingEntity source, LivingEntity target, int duration) {
        if (source.level() instanceof ServerLevel s) {
            send(s, Kind.IMPACT_FRAME, source, target, target.getBoundingBox().getCenter(), 1f, WHITE, duration);
        }
    }

    public static void flare(LivingEntity entity, float size, int color) {
        if (entity.level() instanceof ServerLevel s) send(s, Kind.FLARE, entity, null, entity.position(), size, color, 16);
    }

    /**
     * Repère {@code target} pour {@code spotter} pendant {@code duration} ticks : seul ce joueur le voit, à travers les
     * murs (un mob qui repère n'a pas besoin d'image). Remplace l'effet Lueur de Minecraft, visible par tout le monde.
     */
    public static void mark(LivingEntity spotter, Entity target, int color, int duration) {
        if (!(spotter instanceof net.minecraft.server.level.ServerPlayer player) || target == null) return;
        com.evandouard.hxh.network.HxHNetwork.sendTo(player, new Payload(Kind.MARK.ordinal(), spotter.getId(), target.getId(),
                target.getX(), target.getY(), target.getZ(), target.getBbHeight(), color, duration));
    }

    /** Éclats du sol sous un coup : morceaux de la couleur du bloc qui sautent et retombent. */
    public static void debris(ServerLevel level, Vec3 at, int count, int blockColor) {
        send(level, Kind.DEBRIS, null, null, at, count, 0xFF000000 | blockColor, 26);
    }

    /** Mort d'un mob : giclée d'encre à sa place (le mob est retiré juste avant le nuage de Minecraft). */
    public static void dissolve(ServerLevel level, LivingEntity dead) {
        send(level, Kind.DISSOLVE, null, null, dead.position(), Math.max(0.4f, dead.getBbHeight()), 0xFF26262E, 18);
    }
}
