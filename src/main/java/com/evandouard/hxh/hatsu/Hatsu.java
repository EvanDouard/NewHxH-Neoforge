package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Logique serveur du Hatsu : choix définitif du personnage, technique sélectionnée, lancement.
 * Identique pour un joueur et un mob.
 */
public final class Hatsu {
    private Hatsu() {}

    @Nullable
    public static HatsuKit kitOf(HunterData data) {
        return data.hasKit() ? HatsuKits.get(data.kit()) : null;
    }

    @Nullable
    public static Technique selectedTechnique(HunterData data) {
        java.util.List<String> ids = techniqueIds(data);
        return Techniques.get(ids.get(Math.floorMod(data.selected(), ids.size())));
    }

    /** Menu des pouvoirs : les coups de base en tête, puis les techniques du personnage (toujours là, même sans Nen). */
    public static java.util.List<String> techniqueIds(HunterData data) {
        String held = KiteSlots.heldId(data); // arme de Crazy Slot en main : c'est la seule technique, jusqu'à ce qu'on la lance
        if (held != null) return java.util.List.of(held);
        HatsuKit kit = kitOf(data);
        java.util.List<String> ids = new java.util.ArrayList<>(Techniques.BASE); // coups de base : toujours en tête (1, 2, 3)
        if (kit != null) ids.addAll(kit.techniques());
        // techniques données par commande (/hunter hatsu give), après celles du personnage
        for (String g : data.givenTechniques()) if (!ids.contains(g) && Techniques.get(g) != null) ids.add(g);
        // Ging : ses copies permanentes prennent place dans la liste
        for (Technique copied : Characters.gingCopies(data)) if (!ids.contains(copied.id())) ids.add(copied.id());
        // Chaîne voleuse : techniques empruntées un moment
        for (Technique stolen : Characters.stolenTechniques(data)) if (!ids.contains(stolen.id())) ids.add(stolen.id());
        // Coup secret de la famille, en dernier
        if (!data.familyMove().isEmpty() && Techniques.get(data.familyMove()) != null) ids.add(data.familyMove());
        return ids;
    }

    /**
     * Raison pour laquelle on ne peut pas choisir ce personnage, ou null si c'est possible.
     * Utilisé par le serveur et par l'écran de choix pour griser les boutons.
     */
    @Nullable
    public static String chooseRefusal(HunterData data, HatsuKit kit) {
        return chooseRefusal(data, kit, false);
    }

    /** En créatif ({@code free}) : n'importe quel personnage jouable, à tout moment, même pour en changer. */
    @Nullable
    public static String chooseRefusal(HunterData data, HatsuKit kit, boolean free) {
        if (free) return kit.implemented() ? null : "message.hxh.hatsu_not_available";
        if (!data.nenUnlocked()) return "message.hxh.nen_locked";
        if (!data.nenRevealed() || data.nenType() == null) return "message.hxh.hatsu_need_divination";
        if (data.hasKit()) return "message.hxh.hatsu_already_chosen";
        if (!kit.implemented()) return "message.hxh.hatsu_not_available";
        // Plus de restriction de type : un Hatsu hors de son type reste au choix (efficacité réduite, voir NenAffinity).
        return null;
    }

    /** Choix définitif. @return null si accepté, sinon la clé de traduction du refus */
    @Nullable
    public static String choose(LivingEntity entity, String kitId) {
        HatsuKit kit = HatsuKits.get(kitId);
        if (kit == null || MobKits.get(kitId) != null) return "message.hxh.hatsu_unknown"; // Hatsu de mob : pas au choix
        HunterData data = HunterStats.get(entity);
        boolean free = entity instanceof net.minecraft.world.entity.player.Player p && p.isCreative();
        if (!free && com.evandouard.hxh.nen.NenLearning.refusal(entity, com.evandouard.hxh.nen.NenLearning.Ability.HATSU) != null) {
            return com.evandouard.hxh.nen.NenLearning.refusal(entity, com.evandouard.hxh.nen.NenLearning.Ability.HATSU);
        }
        String refusal = chooseRefusal(data, kit, free);
        if (refusal != null) return refusal;
        if (free) {
            // Créatif : Nen éveillé et type aligné sur le personnage, pour pouvoir l'essayer tout de suite
            if (!data.nenUnlocked()) NenModes.unlock(entity);
            data.setNenType(kit.type());
            data.setNenRevealed(true);
            data.setSelected(Techniques.BASE.size());
        }
        data.setKit(kit.id());
        return null;
    }

    // ---------- Passifs ----------

    /** Passifs actifs : ceux du personnage choisi qui sont jouables (rien en Zetsu : l'aura est coupée). */
    public static java.util.List<Passive> activePassives(LivingEntity entity) {
        if (!entity.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER)) return java.util.List.of();
        HunterData data = HunterStats.get(entity);
        HatsuKit kit = kitOf(data);
        if (kit == null || !data.nenUnlocked() || data.mode() == NenMode.ZETSU) return java.util.List.of();
        return kit.passives().stream().filter(Passive::implemented).toList();
    }

    /** Vrai si le personnage choisi est insensible à la peur (même en Zetsu : c'est le caractère, pas l'aura). */
    public static boolean fearImmune(LivingEntity entity) {
        if (!entity.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER)) return false;
        HunterData data = HunterStats.get(entity);
        HatsuKit kit = kitOf(data);
        if (kit == null) return false;
        for (Passive p : kit.passives()) if (p.implemented() && p.fearImmune()) return true;
        return false;
    }

    public static void tickPassives(LivingEntity entity) {
        // changer de Hatsu (choix, commande, retrait) ou perdre sa capacité de contrôle met fin à tout contrôle exercé
        if (entity.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER) && !entity.level().isClientSide()) {
            String kitNow = HunterStats.get(entity).kit();
            var ptag = entity.getPersistentData();
            if (!ptag.contains(LAST_KIT)) ptag.putString(LAST_KIT, kitNow);
            else if (!ptag.getString(LAST_KIT).equals(kitNow)) {
                ptag.putString(LAST_KIT, kitNow);
                com.evandouard.hxh.control.ControlNeedles.releaseAll(entity);
            }
        }
        Specials.cleanup(entity);
        Characters.expireStolen(entity);
        Vows.tick(entity);
        for (Passive p : activePassives(entity)) p.tick(entity);
    }

    public static float modifyIncoming(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source, float amount) {
        for (Passive p : activePassives(victim)) amount = p.modifyIncoming(victim, source, amount);
        return amount;
    }

    public static float modifyOutgoingMelee(LivingEntity attacker, LivingEntity target, float amount) {
        for (Passive p : activePassives(attacker)) amount = p.modifyOutgoingMelee(attacker, target, amount);
        return amount;
    }

    /** Dernier kit vu sur l'entité (détecte un changement de Hatsu). */
    private static final String LAST_KIT = "hxh_last_kit";

    /** Passe à la technique suivante (boucle), sans délai. */
    public static void cycle(LivingEntity entity) {
        HunterData data = HunterStats.get(entity);
        int before = data.selected();
        data.setSelected((data.selected() + 1) % techniqueIds(data).size());
        if (data.selected() != before) releaseControlled(entity);
    }

    /** Revient à la première technique de la liste (touche « réinitialiser la sélection »). */
    public static void resetSelection(LivingEntity entity) {
        HunterData data = HunterStats.get(entity);
        if (data.selected() == 0) return;
        data.setSelected(0);
        releaseControlled(entity);
    }

    /** Changer de technique (joueur) rend la liberté à tout ce que l'on contrôlait. Les mobs choisissent seuls leurs techniques en plein combat : ils gardent leurs marionnettes. */
    private static void releaseControlled(LivingEntity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer) com.evandouard.hxh.control.ControlNeedles.releaseAll(entity);
    }

    /**
     * Puissance pour ce lanceur. Un mob de Minecraft qui porte la technique d'un personnage (zombie au Jajanken…)
     * n'en a qu'une « fausse » version, affaiblie : le vrai personnage, joueur ou entité du mod, reste meilleur.
     */
    public static float powerFor(LivingEntity entity, HunterData data, Technique technique) {
        if (technique.isFamily()) return 1f; // le coup de famille se règle sur les stats, pas sur l'affinité
        // type(s) de la technique contre le type du lanceur ; Physique et yeux écarlates : 100 %
        float p = NenAffinity.of(entity, data, technique) * (1f + data.level(Stat.WILLPOWER) * 0.01f);
        if (isCopy(entity, data)) p *= MOB_COPY_POWER;
        p *= com.evandouard.hxh.family.Families.powerMultiplier(entity); // yeux écarlates des Kurta
        p *= Vows.powerMultiplier(data, technique); // serment en cours
        if (Characters.gingHasCopy(data, technique)) p *= Characters.GING_COPY_POWER; // imitation de Ging : petit malus
        return p;
    }

    /** Facteur des techniques de personnage portées par un mob de Minecraft. */
    public static final float MOB_COPY_POWER = 0.6f;
    /** Ancien nom (zombies de Gon). */
    public static final float MOB_GON_POWER = MOB_COPY_POWER;

    /**
     * Mob de Minecraft (zombie, squelette…) au kit d'un personnage : version affaiblie et sans ultime. Les kits
     * propres aux espèces ({@code mob_*}) et les entités du mod (candidats, combattants, futurs personnages) ne sont
     * pas concernés.
     */
    public static boolean isCopy(LivingEntity entity, HunterData data) {
        if (entity instanceof Player || data.kit().isEmpty() || data.kit().startsWith("mob_")) return false;
        return "minecraft".equals(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
    }

    /** Puissance hors effets propres à l'entité (yeux écarlates, copie, serment). */
    public static float power(HunterData data, Technique technique) {
        return NenAffinity.of(null, data, technique) * (1f + data.level(Stat.WILLPOWER) * 0.01f);
    }

    /**
     * Raison pour laquelle la technique ne peut pas partir maintenant, ou null si elle est prête.
     * Partagé avec l'encart du HUD côté client.
     */
    @Nullable
    public static String castRefusal(HunterData data, Technique technique, long gameTime) {
        if (technique.isOn(data)) return null; // une technique à bascule en cours se coupe toujours
        if (Characters.isStolenFrom(data, technique, gameTime)) return "message.hxh.technique_stolen";
        if (technique.needsNoNen()) return gameTime < data.readyAt(technique.id()) ? "message.hxh.hatsu_cooldown" : null;
        if (!data.nenUnlocked()) return "message.hxh.nen_locked";
        // la recharge court toujours, Zetsu compris : on l'affiche en premier
        if (gameTime < data.readyAt(technique.id())) return "message.hxh.hatsu_cooldown";
        if (data.mode() == NenMode.ZETSU) return "message.hxh.hatsu_zetsu";
        if (data.nenLevel() < technique.minNenLevel()) return "message.hxh.hatsu_nen_level";
        if (data.aura() < com.evandouard.hxh.nen.NenCost.cost(data, technique)) return "message.hxh.no_aura";
        String vow = Vows.dataRefusal(data, technique, gameTime);
        if (vow != null) return vow;
        return technique.extraRefusal(data);
    }

    /** Lance la technique sélectionnée. @return null si lancée, sinon la clé du refus */
    @Nullable
    public static String cast(LivingEntity entity) {
        // Raccourci de la Chaîne du jugement : juste après Chain Jail sur une cible à l'agonie, la touche la lance
        if (FicheTechniques.consumeJudgmentShortcut(entity)) return castTechnique(entity, FicheTechniques.KURAPIKA_JUDGMENT);
        return castTechnique(entity, selectedTechnique(HunterStats.get(entity)));
    }

    /** Lance {@code technique} (la sélectionnée, ou un raccourci) avec tous les contrôles. @return null si lancée, sinon la clé du refus */
    @Nullable
    public static String castTechnique(LivingEntity entity, @Nullable Technique technique) {
        if (com.evandouard.hxh.combat.Combat.isStunned(entity)) return "message.hxh.hatsu_cooldown"; // touché par un kick : incapable de lancer quoi que ce soit
        HunterData data = HunterStats.get(entity);
        if (technique == null) return "message.hxh.hatsu_none";
        if (KiteSlots.spinning(entity)) return "message.hxh.kite_spinning";
        // Chaîne du jugement : lancer une technique brise la règle imposée par Kurapika
        if (FicheTechniques.breaksJudgment(entity)) return "message.hxh.judgment_broken";
        // corps de Pitou animé par Terpsichora : plus aucun Hatsu
        if (entity.getPersistentData().getBoolean(Characters.POST_MORTEM)) return "message.hxh.pitou_no_hatsu";
        long now = entity.level().getGameTime();
        if (NenCharge.isCharging(entity) || ThunderHold.isHolding(entity) || HeldStrike.isHolding(entity) || JajankenRock.isHolding(entity) || KickJajanken.isActive(entity) || KickJajanken.isHeld(entity)
                || LingeringNen.isHoldingDoll(entity) || com.evandouard.hxh.combat.Combat.isCharging(entity)) return null; // déjà en charge
        if (!technique.needsNoNen() && com.evandouard.hxh.nen.NenLearning.refusal(entity, com.evandouard.hxh.nen.NenLearning.Ability.HATSU) != null) {
            return com.evandouard.hxh.nen.NenLearning.refusal(entity, com.evandouard.hxh.nen.NenLearning.Ability.HATSU);
        }
        // Tour Céleste : pas de technique hors du ring (halls, guichets, chambres)
        if (entity instanceof net.minecraft.server.level.ServerPlayer sp
                && sp.level().dimension().equals(com.evandouard.hxh.arena.ArenaWorld.DIMENSION)
                && !com.evandouard.hxh.arena.ArenaManager.inFight(sp)) return "message.hxh.arena_no_hatsu";
        if (technique.isOn(data)) { // second lancement : on coupe, et la recharge démarre maintenant
            technique.end(entity);
            data.setReadyAt(technique.id(), now + technique.cooldownFor(data));
            return null;
        }
        if (com.evandouard.hxh.control.ChainGrip.holdingTarget(entity) != null) return "message.hxh.chain_held"; // enchaîné : aucune capacité
        String refusal = castRefusal(data, technique, now);
        if (refusal != null) return refusal;
        String stateRefusal = technique.entityRefusal(entity);
        if (stateRefusal != null) return stateRefusal;
        if (technique.isUltimate() && isCopy(entity, data)) return "message.hxh.copy_no_ultimate";
        String vowRefusal = Vows.entityRefusal(entity, data, technique);
        if (vowRefusal != null) return vowRefusal;
        Vows.pay(entity, data, technique); // serment de vie : le prix part au lancement
        if (technique instanceof Techniques.ChargedOrb orb && data.aura() < com.evandouard.hxh.nen.NenCost.cost(data, orb) + orb.minSpent) {
            return "message.hxh.no_aura"; // pas de quoi charger un vrai coup
        }
        com.evandouard.hxh.combat.AreaScaling.casting(entity, technique);
        if (technique.isCharged()) {
            // On commence à charger : la recharge partira au relâchement
            data.setAura(data.aura() - com.evandouard.hxh.nen.NenCost.cost(data, technique));
            if (technique.usesResource(data) && !com.evandouard.hxh.HxHGameRules.noResourceCostActive) data.addKitValue(technique.resource(), -technique.resourceCost(), Float.MAX_VALUE);
            technique.perform(entity, powerFor(entity, data, technique));
            TechniqueAccents.play(technique, entity, true);
            return null;
        }
        // Raté ou pas, l'aura et la recharge partent : lancer dans le vide a un prix
        boolean hit = technique.perform(entity, powerFor(entity, data, technique));
        TechniqueAccents.play(technique, entity, hit); // la touche visuelle propre à la technique
        KiteSlots.afterCast(entity, technique); // technique-arme de Crazy Slot : lancée, donc consommée (touchée ou non)
        if (technique.isBase() && entity instanceof net.minecraft.server.level.ServerPlayer sp) {
            com.evandouard.hxh.quest.QuestManager.onBaseStrike(sp);
        }
        // coup secret lancé : le sang s'éveille (XP de clan)
        if (technique.isFamily() && hit) {
            com.evandouard.hxh.family.Families.addClanXp(entity, com.evandouard.hxh.family.Families.CLAN_XP_PER_SECRET_MOVE);
        }
        data.setAura(data.aura() - com.evandouard.hxh.nen.NenCost.cost(data, technique));
        if (technique.usesResource(data) && !com.evandouard.hxh.HxHGameRules.noResourceCostActive) data.addKitValue(technique.resource(), -technique.resourceCost(), Float.MAX_VALUE);
        int cooldown = technique.isOn(data) ? 0 : technique.cooldownFor(data); // à bascule : la recharge part à l'arrêt
        if ("cheadle".equals(data.kit())) cooldown = Math.round(cooldown * 0.9f); // Secrétaire : recharges −10 %
        data.setReadyAt(technique.id(), now + cooldown);
        Characters.observe(entity, technique); // Ging retient ce qu'il voit
        entity.getPersistentData().putString(Specials.LAST_TECHNIQUE, technique.id()); // Chrollo peut la voler
        com.evandouard.hxh.nen.NenProgress.addNenXp(entity, Math.max(1, technique.auraCost() / 5));
        return hit ? null : "message.hxh.hatsu_missed";
    }

    /** Touche de technique relâchée : lance une technique en charge. */
    public static void releaseCast(LivingEntity entity) {
        NenCharge.release(entity);
        ThunderHold.release(entity);
        HeldStrike.release(entity);
        JajankenRock.release(entity);
        LingeringNen.releaseDoll(entity);
        // Frappe chargée (coup de base) : la recharge part au relâchement
        if (com.evandouard.hxh.combat.Combat.releaseChargedTechnique(entity)) {
            HunterData data = HunterStats.get(entity);
            data.setReadyAt(Techniques.BASIC_CHARGED.id(),
                    entity.level().getGameTime() + Techniques.BASIC_CHARGED.cooldownFor(data));
        }
    }

    /** Sélectionne une technique du menu par identifiant. @return false si absente du menu */
    public static boolean select(LivingEntity entity, String id) {
        HunterData data = HunterStats.get(entity);
        int before = data.selected();
        if (id.matches("\\d+")) {
            data.setSelected(Integer.parseInt(id) % techniqueIds(data).size());
            if (data.selected() != before) releaseControlled(entity);
            return true;
        }
        int i = techniqueIds(data).indexOf(id);
        if (i < 0) return false;
        data.setSelected(i);
        if (i != before) releaseControlled(entity);
        return true;
    }

    public static void requestCast(LivingEntity entity) {
        String refusal = cast(entity);
        // un mob lancé par commande (galerie de la CI) : le refus va au journal pour qu'on sache pourquoi rien ne part
        if (refusal != null && (!(entity instanceof Player) || !"message.hxh.hatsu_missed".equals(refusal))) {
            Technique t = selectedTechnique(HunterStats.get(entity));
            com.evandouard.hxh.HxHMod.LOGGER.info("[hatsu] {} : {} refusé ({})", entity.getName().getString(),
                    t != null ? t.id() : "?", refusal);
        }
        // Un raté n'affiche rien : on voit la technique partir dans le vide
        if (refusal != null && !"message.hxh.hatsu_missed".equals(refusal) && entity instanceof Player player) {
            player.displayClientMessage(Component.translatable(refusal), true);
        }
    }

    public static void requestChoose(LivingEntity entity, String kitId) {
        String refusal = choose(entity, kitId);
        if (entity instanceof Player player) {
            HatsuKit kit = HatsuKits.get(kitId);
            player.displayClientMessage(refusal != null || kit == null
                    ? Component.translatable(refusal == null ? "message.hxh.hatsu_unknown" : refusal)
                    : Component.translatable("message.hxh.hatsu_chosen", Component.translatable(kit.translationKey())), false);
        }
    }
}
