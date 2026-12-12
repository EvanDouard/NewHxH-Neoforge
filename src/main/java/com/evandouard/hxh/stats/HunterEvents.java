package com.evandouard.hxh.stats;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.network.HxHNetwork;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.nen.NenAwakening;
import com.evandouard.hxh.nen.NenDefense;
import com.evandouard.hxh.nen.NenMobAI;
import com.evandouard.hxh.nen.NenHealing;
import com.evandouard.hxh.nen.NenModes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Événements de jeu liés aux stats : gain d'XP par l'usage, effets, synchro.
 */
public final class HunterEvents {
    /** Dégâts contre lesquels le Nen et l'Endurance ne protègent pas (data/hxh/tags/damage_type/bypasses_nen.json). */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> BYPASSES_NEN =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    com.evandouard.hxh.HxHMod.id("bypasses_nen"));

    private HunterEvents() {}

    public static void register(IEventBus gameBus) {
        gameBus.addListener(HunterEvents::onJoinLevel);
        gameBus.addListener(HunterEvents::onLogin);
        gameBus.addListener(HunterEvents::onRespawn);
        gameBus.addListener(HunterEvents::onLogout);
        gameBus.addListener(HunterEvents::onChangeDimension);
        gameBus.addListener(HunterEvents::onPlayerTick);
        gameBus.addListener(HunterEvents::onIncomingDamage);
        gameBus.addListener(HunterEvents::onDamageDealt);
        gameBus.addListener(HunterEvents::onKnockback);
        gameBus.addListener(com.evandouard.hxh.combat.FallImpact::onFall);
        gameBus.addListener(HunterEvents::onHeal);
        gameBus.addListener(HunterEvents::onStartTracking);
        gameBus.addListener(HunterEvents::onEntityTick);
        gameBus.addListener(HunterEvents::onBreakSpeed);
        gameBus.addListener(HunterEvents::onBlockBreak);
    }

    /** Réapplique les effets des stats à chaque arrivée dans un monde (connexion, réapparition, dimension). */
    /** Retire l'effet Peur d'un nuage persistant (via ses données sauvegardées, stables d'une version à l'autre). */
    public static void stripFear(net.minecraft.world.entity.AreaEffectCloud cloud) {
        var tag = new net.minecraft.nbt.CompoundTag();
        cloud.saveWithoutId(tag);
        if (!tag.contains("potion_contents", 10)) return;
        var contents = tag.getCompound("potion_contents");
        if (!contents.contains("custom_effects", 9)) return;
        var list = contents.getList("custom_effects", 10);
        var kept = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < list.size(); i++)
            if (!"hxh:fear".equals(list.getCompound(i).getString("id"))) kept.add(list.get(i));
        if (kept.size() == list.size()) return;
        contents.put("custom_effects", kept);
        cloud.load(tag);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        // Un creeper qui explose laisse un nuage avec ses effets actifs : la Peur ne doit pas s'y propager
        if (event.getEntity() instanceof net.minecraft.world.entity.AreaEffectCloud cloud) stripFear(cloud);
        if (event.getEntity() instanceof LivingEntity living
                && (living instanceof Player || living.hasData(ModAttachments.HUNTER))) {
            HunterStats.applyAttributes(living);
            // Un mob à Nen rechargé du disque retrouve son comportement de combat
            if (living instanceof net.minecraft.world.entity.Mob mob && HunterStats.get(mob).nenUnlocked()) {
                mob.setPersistenceRequired();
                NenMobAI.ensureGoals(mob);
            }
        }
    }

    /** Toutes les recettes du mod (ordinateur Hunter compris) apparaissent dans le livre de recettes dès le départ. */
    public static void unlockModRecipes(ServerPlayer player) {
        java.util.List<net.minecraft.world.item.crafting.RecipeHolder<?>> mine = new java.util.ArrayList<>();
        for (var h : player.server.getRecipeManager().getRecipes()) {
            if (h.id().getNamespace().equals(com.evandouard.hxh.HxHMod.MODID)) mine.add(h);
        }
        player.awardRecipes(mine);
    }

    /**
     * Type de Nen (si la règle de partie le veut) et talent, tirés une fois pour toutes : à la première connexion,
     * et de nouveau après un {@code /hunter reset} qui les a effacés.
     */
    public static void rollIdentity(ServerPlayer player) {
        HunterData data = HunterStats.get(player);
        // Tirage indépendant du joueur (le générateur de l'entité donnait toujours le même résultat au 1er tirage)
        net.minecraft.util.RandomSource roll = net.minecraft.util.RandomSource.create(System.nanoTime()
                ^ player.getUUID().getLeastSignificantBits() ^ player.serverLevel().getSeed());
        if (data.nenType() == null && player.serverLevel().getGameRules().getBoolean(HxHGameRules.RANDOM_NEN_TYPE)) {
            data.setNenType(NenType.random(roll));
        }
        if (data.talent() == null) data.setTalent(com.evandouard.hxh.data.NenTalent.roll(roll));
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        HunterData data = HunterStats.get(player);
        rollIdentity(player);
        unlockModRecipes(player);
        restoreHealthLater(player, data.lastHealth());
        HxHNetwork.syncFull(player);
        com.evandouard.hxh.airship.Airship.welcome(player);
    }

    /** À la déconnexion : on retient la vie (les PV bonus de Vitalité ou de personnage ne sont rendus qu'après le chargement). */
    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) rememberHealth(player);
    }

    public static void rememberHealth(ServerPlayer player) {
        HunterStats.get(player).setLastHealth(player.isAlive() ? player.getHealth() : -1f);
    }

    /**
     * À la connexion, Minecraft charge la vie avant que les PV max bonus soient revenus et la rabote à 20 :
     * on la rend quand les modificateurs sont de nouveau posés (les passifs de personnage le font dans la seconde).
     */
    private static void restoreHealthLater(ServerPlayer player, float saved) {
        float atLogin = player.getHealth();
        if (saved <= atLogin + 0.01f) return;
        com.evandouard.hxh.hatsu.NenTasks.later(30, () -> {
            if (player.isAlive() && !player.hasDisconnected() && player.getHealth() >= atLogin - 0.01f && player.getHealth() < saved)
                player.setHealth(Math.min(saved, player.getMaxHealth()));
        });
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) HxHNetwork.syncFull(player);
    }

    private static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) HxHNetwork.syncFull(player);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % 100 == 11) rememberHealth(player); // reprise même si le serveur plante
        // Vitesse : 1 XP par seconde de sprint au sol
        if (player.tickCount % 20 == 0 && player.isSprinting() && player.onGround()) {
            HunterStats.addXp(player, Stat.SPEED, 1);
        }
        NenModes.tick(player);
        NenHealing.tick(player);
        NenAwakening.tickMeditation(player);
        com.evandouard.hxh.nen.NenSenses.tick(player);
        com.evandouard.hxh.combat.Combat.tickFear(player);
        Hatsu.tickPassives(player);
        HxHNetwork.syncDirty(player);
    }

    /** Les mobs avec des données Hunter gèrent aussi leur aura. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        // Peur : tous les mobs, même ordinaires (un zombie fuit aussi le Roi)
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && !mob.level().isClientSide()) {
            com.evandouard.hxh.combat.Combat.tickFear(mob);
        }
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)
                && !living.level().isClientSide() && living.hasData(ModAttachments.HUNTER)) {
            if (living instanceof net.minecraft.world.entity.Mob mob) NenMobAI.tick(mob);
            // entrée ou sortie de combat : la vitesse du mob suit (vérifié deux fois par seconde)
            if (living.tickCount % 10 == 0) {
                boolean fighting = HunterStats.inCombat(living);
                if (fighting != living.getPersistentData().getBoolean("hxh_in_combat")) {
                    living.getPersistentData().putBoolean("hxh_in_combat", fighting);
                    HunterStats.applyAttributes(living);
                }
            }
            // Les mobs à Nen (Meruem, Kite…) renvoient leurs données complètes toutes les 5 s : un joueur qui les a vus
            // apparaître avant la synchro initiale (ou qui l'a ratée) ne restait sinon jamais au courant de leur aura
            if (living.tickCount % 100 == 7 && HunterStats.get(living).nenUnlocked()) {
                HxHNetwork.sendToTrackingAndSelf(living, new com.evandouard.hxh.network.SyncHunterPayload(living.getId(), HunterStats.get(living).writeAll()));
            }
            NenModes.tick(living);
            NenHealing.tick(living);
            NenAwakening.tickMeditation(living);
            com.evandouard.hxh.nen.NenSenses.tick(living);
            Hatsu.tickPassives(living);
            HxHNetwork.syncDirty(living);
        }
    }

    /** Un joueur commence à voir une entité : on lui envoie ses données (pour afficher son aura). */
    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof LivingEntity target) {
            HxHNetwork.syncTo(viewer, target);
        }
    }

    /**
     * Calcul des dégâts d'une attaque :
     * <ol>
     *     <li>bonus de l'attaquant au corps à corps (Ren, Ken, Ko — le Ko est dépensé) ;</li>
     *     <li>passifs du personnage (immunités de la victime, bonus de l'attaquant) ;</li>
     *     <li>réduction plate : Endurance + résistance de Nen de la posture, contre presque tout (coups,
     *         projectiles, explosions, chute, feu…) sauf les dégâts « internes » listés dans le tag
     *         {@code hxh:bypasses_nen} (noyade, faim, poison, /kill…), complétable par datapack.</li>
     * </ol>
     */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        Entity attacker = event.getSource().getEntity();
        boolean melee = attacker instanceof LivingEntity && attacker == event.getSource().getDirectEntity();
        float amount = event.getAmount();
        float physical = com.evandouard.hxh.hatsu.NenDamageSource.isNen(event.getSource()) ? 0f : amount;
        if (melee) {
            amount *= com.evandouard.hxh.combat.Combat.onMeleeHit((LivingEntity) attacker, victim);
            amount *= NenDefense.outgoingFactor((LivingEntity) attacker, true);
            amount *= com.evandouard.hxh.nen.NenSenses.shuDamageFactor((LivingEntity) attacker);
        }

        // Ko porté : un coup destructeur, rendu selon sa force (blocs qui sautent, image d'impact…)
        Long ko = melee ? NenDefense.KO_LANDED.remove(attacker) : null;
        if (ko != null && ko == victim.level().getGameTime()) {
            LivingEntity striker = (LivingEntity) attacker;
            com.evandouard.hxh.combat.Impacts.Tier tier = amount >= 25 ? com.evandouard.hxh.combat.Impacts.Tier.DEVASTATING
                    : amount >= 12 ? com.evandouard.hxh.combat.Impacts.Tier.HEAVY : com.evandouard.hxh.combat.Impacts.Tier.MEDIUM;
            com.evandouard.hxh.combat.Impacts.land(striker, victim, tier,
                    () -> com.evandouard.hxh.hatsu.NenTasks.later(1, () -> victim.knockback(0.6 + tier.ordinal() * 0.4,
                            striker.getX() - victim.getX(), striker.getZ() - victim.getZ())));
        }

        amount = Hatsu.modifyIncoming(victim, event.getSource(), amount);
        if (melee) amount = Hatsu.modifyOutgoingMelee((LivingEntity) attacker, victim, amount);

        float beforeDefense = amount;
        if (!event.getSource().is(BYPASSES_NEN) && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount = Math.max(0f, amount - NenDefense.totalResistance(victim));
        }
        if (amount != event.getAmount()) event.setAmount(amount);
        // Chiffres : part de la Force et part du Nen (Ren, Ko, Hatsu…), et ce que la défense a encaissé
        float nenShare = beforeDefense <= 0 ? 0f : Math.max(0f, Math.min(1f, (beforeDefense - Math.min(physical, beforeDefense)) / beforeDefense));
        SPLIT.put(victim, new float[]{nenShare, beforeDefense - amount});
        if (amount <= 0f) NO_KNOCKBACK.put(victim, victim.level().getGameTime());
    }

    /** Dernier coup reçu : part du Nen dans les dégâts, et dégâts encaissés par la défense (pour les chiffres). */
    private static final java.util.Map<LivingEntity, float[]> SPLIT = new java.util.WeakHashMap<>();
    /** Coup sans dégâts à ce tick : pas de recul. */
    private static final java.util.Map<LivingEntity, Long> NO_KNOCKBACK = new java.util.WeakHashMap<>();
    /** Dernier tick où l'entité a vraiment perdu des PV. */
    private static final java.util.Map<LivingEntity, Long> LAST_HURT = new java.util.WeakHashMap<>();

    /**
     * Un coup qui ne fait pas de dégâts ne fait pas reculer : le recul n'est accepté que si la cible vient de perdre
     * des PV (dans les 2 dernières secondes), et jamais quand son dernier coup a été entièrement encaissé.
     */
    private static void onKnockback(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide()) return;
        long now = e.level().getGameTime();
        Long hurt = LAST_HURT.get(e);
        Long none = NO_KNOCKBACK.get(e);
        // fenêtre large : la projection d'un coup dévastateur part après l'image d'impact
        boolean recentlyHurt = hurt != null && now - hurt <= 40;
        boolean blockedNow = none != null && (hurt == null || hurt < none);
        if (!recentlyHurt || blockedNow) event.setCanceled(true);
    }

    /** Force (attaquant au corps à corps) et Endurance (victime) gagnent de l'XP. Joueurs seulement. */
    private static void onDamageDealt(LivingDamageEvent.Post event) {
        float damage = event.getNewDamage();
        if (event.getEntity().level().isClientSide()) return;
        float[] split = SPLIT.remove(event.getEntity());
        float passive = com.evandouard.hxh.combat.DamageNumbers.takePassive(event.getEntity());
        if (damage <= 0) {
            if (split != null && split[1] >= 0.5f) com.evandouard.hxh.combat.DamageNumbers.sendHit(event.getEntity(), 0f, 0f, split[1]);
            return;
        }
        LAST_HURT.put(event.getEntity(), event.getEntity().level().getGameTime());
        float nenShare = split == null ? 0f : split[0];
        float physical = damage * (1 - nenShare);
        float passiveShown = Math.min(passive, physical);
        com.evandouard.hxh.combat.DamageNumbers.sendHit(event.getEntity(), physical - passiveShown, damage * nenShare,
                split == null ? 0f : split[1], passiveShown);
        Entity attacker = event.getSource().getEntity();
        boolean melee = attacker != null && attacker == event.getSource().getDirectEntity();
        if (melee && attacker instanceof LivingEntity livingAttacker && trains(livingAttacker)) {
            HunterStats.addXp(livingAttacker, Stat.STRENGTH, damage);
            com.evandouard.hxh.nen.NenSenses.shuProtectTool(livingAttacker);
            // Ryu : se battre avec une répartition non équilibrée entraîne la maîtrise
            if (HunterStats.get(livingAttacker).ryuAttack() != 50) {
                com.evandouard.hxh.nen.NenProgress.train(livingAttacker, com.evandouard.hxh.data.Mastery.RYU, 1);
            }
        }
        // Un mob passif qui a le Nen devient neutre : il riposte contre son agresseur
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob victimMob
                && !(victimMob instanceof net.minecraft.world.entity.monster.Enemy)
                && attacker instanceof LivingEntity livingAggressor && livingAggressor != victimMob
                && !victimMob.isAlliedTo(livingAggressor) && trains(victimMob)) {
            victimMob.setTarget(livingAggressor);
        }
        if (!(event.getEntity() instanceof Player) && trains(event.getEntity())) {
            HunterStats.addXp(event.getEntity(), Stat.ENDURANCE, damage); // les mobs à Nen progressent aussi
        }
        if (event.getEntity() instanceof Player victim) {
            HunterStats.addXp(victim, Stat.ENDURANCE, damage);
            // Frappé par un utilisateur de Nen : ses pores peuvent s'ouvrir par accident
            if (attacker instanceof LivingEntity livingAttacker) {
                NenAwakening.tryAccidentalAwakening(livingAttacker, victim, victim.getRandom());
            }
        }
    }

    /** Shu : on mine plus vite avec un outil quand l'aura est active. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        float factor = com.evandouard.hxh.nen.NenSenses.shuMiningFactor(event.getEntity());
        if (factor != 1f) event.setNewSpeed(event.getNewSpeed() * factor);
    }

    /** Shu : l'outil s'use moins et la maîtrise progresse. */
    private static void onBlockBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!event.getLevel().isClientSide()) com.evandouard.hxh.nen.NenSenses.shuProtectTool(event.getPlayer());
    }

    /** Vitalité : gagne de l'XP en se soignant. */
    private static void onHeal(LivingHealEvent event) {
        LivingEntity e = event.getEntity();
        // Seulement le soin réel (pas au-delà de la vie max)
        float real = Math.min(event.getAmount(), e.getMaxHealth() - e.getHealth());
        if (!e.level().isClientSide() && real > 0) com.evandouard.hxh.combat.DamageNumbers.send(e, real, true);
        if (!e.level().isClientSide() && event.getAmount() > 0 && trains(e)) {
            HunterStats.addXp(e, Stat.VITALITY, event.getAmount());
        }
    }

    /** Qui gagne de l'XP de stats par l'usage : les joueurs et les mobs qui ont le Nen. */
    private static boolean trains(LivingEntity e) {
        return e instanceof Player || (e.hasData(ModAttachments.HUNTER) && HunterStats.get(e).nenUnlocked());
    }
}
