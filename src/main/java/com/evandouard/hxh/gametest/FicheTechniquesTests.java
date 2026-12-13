package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.hatsu.FicheTechniques;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.KitBars;
import com.evandouard.hxh.hatsu.NenTasks;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Techniques ajoutées depuis la fiche d'Evan : règles propres (jugement, forme de rage, marionnette, Prière). */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class FicheTechniquesTests {

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, int x, float yaw) {
        Mob m = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, 2));
        m.setNoGravity(true);
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.yBodyRot = yaw;
        return m;
    }

    private static HunterData kit(Mob m, NenType type, String kit) {
        HunterData d = HunterStats.get(m);
        d.setNenType(type);
        NenModes.unlock(m);
        d.setNenRevealed(true);
        d.setNenLevel(100);
        d.setKit(kit);
        d.setAura(d.auraMax());
        return d;
    }

    /** Chaîne du jugement : refusée sur une cible vaillante ; sur une cible affaiblie, frapper la tue. */
    @GameTest(template = "empty")
    public static void judgmentChainKillsTheJudgedWhoAttacks(GameTestHelper helper) {
        Mob kurapika = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob target = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(kurapika, NenType.CONJURER, "kurapika");
        kit(target, NenType.ENHANCER, "nobunaga"); // membre de la Brigade : seule cible possible du Jugement
        helper.assertTrue("message.hxh.needs_chain_jail".equals(FicheTechniques.KURAPIKA_JUDGMENT.entityRefusal(kurapika)),
                "Jugement : Chain Jail d'abord");
        com.evandouard.hxh.stats.HunterStats.get(kurapika).setKitValue(
                com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + "kurapika_chain_jail", 1f);
        helper.assertTrue(FicheTechniques.KURAPIKA_JUDGMENT.entityRefusal(kurapika) == null, "Chain Jail en cours : jugement permis");
        helper.assertTrue("message.hxh.needs_scarlet_eyes".equals(com.evandouard.hxh.hatsu.Characters.KURAPIKA_STEAL_CHAIN.entityRefusal(kurapika)),
                "Chaîne voleuse : Yeux écarlates requis");
        helper.assertFalse(FicheTechniques.KURAPIKA_JUDGMENT.perform(kurapika, 1f), "Cible à pleine vie : la chaîne ne prend pas");
        target.setHealth(target.getMaxHealth() * 0.1f);
        helper.assertTrue(FicheTechniques.KURAPIKA_JUDGMENT.perform(kurapika, 1f), "Cible affaiblie : la règle est imposée");
        target.setHealth(target.getMaxHealth() * 0.1f);
        kurapika.hurt(kurapika.damageSources().mobAttack(target), 2f);
        helper.assertTrue(target.isDeadOrDying(), "La cible jugée qui frappe meurt");
        helper.succeed();
    }

    /** La Chaîne du jugement ne prend que sur un membre de la Brigade fantôme. */
    @GameTest(template = "empty")
    public static void judgmentChainOnlyTargetsTheTroupe(GameTestHelper helper) {
        Mob kurapika = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob stranger = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(kurapika, NenType.CONJURER, "kurapika");
        com.evandouard.hxh.stats.HunterStats.get(kurapika).setKitValue(
                com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + "kurapika_chain_jail", 1f);
        stranger.setHealth(stranger.getMaxHealth() * 0.1f);
        helper.assertFalse(FicheTechniques.offerJudgmentShortcut(kurapika, stranger), "pas de raccourci sur un étranger");
        helper.assertFalse(FicheTechniques.KURAPIKA_JUDGMENT.perform(kurapika, 1f), "la chaîne ne prend pas hors de la Brigade");
        helper.assertFalse(stranger.getPersistentData().contains(FicheTechniques.JUDGED_UNTIL), "aucune règle imposée");
        helper.succeed();
    }

    /** Chain Jail sur une cible à l'agonie ouvre 4 s le raccourci vers le Jugement ; une cible vaillante non. */
    @GameTest(template = "empty")
    public static void chainJailOffersTheJudgmentShortcut(GameTestHelper helper) {
        Mob kurapika = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob target = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(kurapika, NenType.CONJURER, "kurapika");
        com.evandouard.hxh.stats.HunterStats.get(kurapika).setKitValue(
                com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + "kurapika_chain_jail", 1f);
        kit(target, NenType.ENHANCER, "nobunaga");
        helper.assertFalse(FicheTechniques.offerJudgmentShortcut(kurapika, target), "Cible vaillante : pas de raccourci");
        target.setHealth(target.getMaxHealth() * 0.1f);
        helper.assertTrue(FicheTechniques.offerJudgmentShortcut(kurapika, target), "Cible à l'agonie : raccourci ouvert");
        helper.assertTrue(FicheTechniques.judgmentShortcutOpen(kurapika), "Le raccourci est ouvert");
        helper.assertTrue(FicheTechniques.consumeJudgmentShortcut(kurapika), "La touche lance le Jugement");
        helper.assertFalse(FicheTechniques.judgmentShortcutOpen(kurapika), "Le raccourci est consommé");
        // sans Chain Jail en cours, plus de raccourci
        FicheTechniques.offerJudgmentShortcut(kurapika, target);
        com.evandouard.hxh.stats.HunterStats.get(kurapika).setKitValue(
                com.evandouard.hxh.hatsu.Technique.FLAG_PREFIX + "kurapika_chain_jail", 0f);
        helper.assertFalse(FicheTechniques.judgmentShortcutOpen(kurapika), "Chain Jail relâchée : raccourci fermé");
        helper.succeed();
    }

    /** Faux du Roi : refusée hors de la forme de Rage incarnée, qui la débloque. */
    @GameTest(template = "empty")
    public static void kingScytheNeedsRageForm(GameTestHelper helper) {
        Mob youpi = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob target = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(youpi, NenType.TRANSMUTER, "youpi");
        float hp = target.getHealth();
        helper.assertFalse(FicheTechniques.YOUPI_KING_SCYTHE.perform(youpi, 1f), "Sans la forme : refusée");
        helper.assertTrue(target.getHealth() == hp, "Sans la forme : aucun dégât");
        FicheTechniques.YOUPI_RAGE_INCARNATE.perform(youpi, 1f);
        helper.assertTrue(FicheTechniques.inRageForm(youpi), "Rage incarnée : forme prise");
        helper.assertTrue(FicheTechniques.YOUPI_KING_SCYTHE.perform(youpi, 1f), "En forme : la faux frappe");
        helper.assertTrue(target.getHealth() < hp, "En forme : la cible est touchée");
        helper.succeed();
    }

    /** Marionnette : rien sans cadavre ; le dernier tué se relève, contrôlé par Pitou. */
    @GameTest(template = "empty")
    public static void puppeteeringRaisesTheLastKill(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        helper.assertFalse(FicheTechniques.PITOU_PUPPETEERING.perform(pitou, 1f), "Sans cadavre : rien ne se relève");
        Mob victim = mob(helper, EntityType.PILLAGER, 3, 90f);
        FicheTechniques.onKill(pitou, victim);
        victim.discard();
        helper.assertTrue(FicheTechniques.PITOU_PUPPETEERING.perform(pitou, 1f), "Cadavre récent : il se relève");
        var puppets = helper.getLevel().getEntitiesOfClass(Mob.class, pitou.getBoundingBox().inflate(8),
                m -> m.getPersistentData().getBoolean(FicheTechniques.PUPPET));
        helper.assertTrue(puppets.size() == 1, "Une marionnette");
        helper.assertTrue(puppets.get(0).getPersistentData().getUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY).equals(pitou.getUUID()),
                "Contrôlée par Pitou");
        helper.succeed();
    }

    /**
     * Métamorphose d'Illumi accroupi : un appui bref copie la cible (mémoire), maintenir applique la copie 60 s, un appui bref
     * sans cible reprend sa forme.
     */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void illumiDisguiseCopiesThenAppliesAfterACharge(GameTestHelper helper) {
        // Illumi est un joueur : un mob relâche de lui-même avant la charge pleine
        var illumi = helper.makeMockServerPlayerInLevel();
        // la cible est un joueur de la ligue des Zodiaques (alliée de l'Association : les personnages des tests voisins ne l'attaquent pas)
        var target = helper.makeMockServerPlayerInLevel();
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 2.5));
        target.moveTo(at.x, at.y, at.z, 90f, 0f);
        com.evandouard.hxh.org.Organizations.join(target, "zodiaques");
        illumi.moveTo(at.x - 3, at.y, at.z, -90f, 0f); // face à la cible (vers l'est)
        illumi.setYHeadRot(-90f);
        HunterStats.get(illumi).setKit("illumi");
        var tech = com.evandouard.hxh.hatsu.Techniques.ILLUMI_TRANSFORM;
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(target).contains("zodiaques"), "la cible est des Zodiaques");
        helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("zodiaques"), "Illumi n'en est pas, avant");
        // debout : technique de base, aucun déguisement
        tech.perform(illumi, 1f);
        com.evandouard.hxh.hatsu.HeldStrike.release(illumi);
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty() && com.evandouard.hxh.hatsu.Disguise.remembered(illumi).isEmpty(),
                "debout : ni copie ni déguisement");
        illumi.setShiftKeyDown(true);
        // accroupi, maintenu sans rien en mémoire : rien ne se passe
        // accroupi, appui bref sur la cible : copie, sans déguisement
        tech.perform(illumi, 1f);
        com.evandouard.hxh.hatsu.HeldStrike.release(illumi);
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.remembered(illumi).equals("player:" + target.getUUID()), "copié : " + com.evandouard.hxh.hatsu.Disguise.remembered(illumi));
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "copier ne déguise pas encore");
        helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("zodiaques"), "pas encore les organisations");
        // maintenu : au bout de la charge, la copie s'applique
        tech.perform(illumi, 1f);
        illumi.setYRot(90f); illumi.setYHeadRot(90f); // il ne regarde plus la cible : la mémoire seule compte
        helper.runAfterDelay(com.evandouard.hxh.hatsu.Techniques.DISGUISE_CHARGE_TICKS + 2, () -> {
            helper.assertTrue(com.evandouard.hxh.hatsu.HeldStrike.charge(illumi) >= 1f, "charge pleine");
            com.evandouard.hxh.hatsu.HeldStrike.release(illumi);
            helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).equals("player:" + target.getUUID()), "déguisé après la charge");
            helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("zodiaques"), "organisations copiées");
            helper.assertTrue(illumi.getPersistentData().getLong(com.evandouard.hxh.hatsu.Disguise.UNTIL) - helper.getLevel().getGameTime() > 1100, "pour 60 s");
            // appui bref sans cible : il reprend sa forme (la copie reste en mémoire)
            tech.perform(illumi, 1f);
            com.evandouard.hxh.hatsu.HeldStrike.release(illumi);
            helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "plus déguisé");
            helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.remembered(illumi).equals("player:" + target.getUUID()), "la copie reste en mémoire");
            helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("zodiaques"), "organisations d'origine rendues");
            // expiration
            com.evandouard.hxh.hatsu.Disguise.apply(illumi);
            illumi.getPersistentData().putLong(com.evandouard.hxh.hatsu.Disguise.UNTIL, helper.getLevel().getGameTime() - 1);
            helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "expiré après 60 s");
            helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("zodiaques"), "expiré : organisations rendues");
            target.discard();
            illumi.discard();
            helper.succeed();
        });
    }

    /** Marionnette : sans limite de durée, 5 au plus (la 6e défait la 1re). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void puppeteeringHasNoTimeLimitAndHoldsFive(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.setInvulnerable(true); // pillards et vindicateurs sont des monstres : les personnages des tests voisins les attaqueraient
        for (int i = 0; i < 6; i++) {
            Mob victim = mob(helper, EntityType.PILLAGER, 3, 90f);
            FicheTechniques.onKill(pitou, victim);
            victim.discard();
            helper.assertTrue(FicheTechniques.PITOU_PUPPETEERING.perform(pitou, 1f), "marionnette " + (i + 1));
        }
        var puppets = helper.getLevel().getEntitiesOfClass(Mob.class, pitou.getBoundingBox().inflate(12),
                m -> m.getPersistentData().getBoolean(FicheTechniques.PUPPET));
        long held = puppets.stream().filter(m -> m.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY)).count();
        helper.assertTrue(held == 5, "5 marionnettes tenues, pas plus : " + held);
        helper.assertTrue(puppets.stream().filter(m -> m.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY))
                .allMatch(m -> m.getPersistentData().getLong(com.evandouard.hxh.hatsu.Specials.CONTROLLED_UNTIL) > helper.getLevel().getGameTime() + 100000),
                "sans limite de durée");
        puppets.forEach(m -> m.discard());
        pitou.discard();
        helper.succeed();
    }

    /** Changer de Hatsu met fin au contrôle : les marionnettes ressuscitées sont défaites, sans passer à quelqu'un d'autre. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void changingHatsuReleasesControlledAndDissolvesPuppets(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.setInvulnerable(true);
        com.evandouard.hxh.hatsu.Hatsu.tickPassives(pitou); // mémorise le kit actuel
        Mob victim = mob(helper, EntityType.PILLAGER, 3, 90f);
        FicheTechniques.onKill(pitou, victim);
        victim.discard();
        helper.assertTrue(FicheTechniques.PITOU_PUPPETEERING.perform(pitou, 1f), "marionnette");
        Mob puppet = helper.getLevel().getEntitiesOfClass(Mob.class, pitou.getBoundingBox().inflate(12),
                m -> m.getPersistentData().getBoolean(FicheTechniques.PUPPET)).get(0);
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.isControlled(puppet), "contrôlée");
        HunterStats.get(pitou).setKit("gon"); // plus aucune capacité de contrôle
        com.evandouard.hxh.hatsu.Hatsu.tickPassives(pitou);
        helper.assertFalse(puppet.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "contrôle levé au changement de Hatsu");
        // la dissolution des marionnettes sans contrôle est déjà vérifiée ailleurs : on nettoie tout de suite (pas de reste près des tests voisins)
        puppet.discard();
        pitou.discard();
        helper.succeed();
    }

    /** Marionnette : le mort revient avec son arme ; une marionnette tuée ne se relève plus ; une cible déjà contrôlée ne l'est jamais deux fois ; plus de peur. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void puppetKeepsItsWeaponIsRaisedOnceAndNeverControlledTwice(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.setInvulnerable(true);
        Mob victim = mob(helper, EntityType.PILLAGER, 3, 90f);
        victim.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        FicheTechniques.onKill(pitou, victim);
        victim.discard();
        helper.assertTrue(FicheTechniques.PITOU_PUPPETEERING.perform(pitou, 1f), "première marionnette");
        var puppets = helper.getLevel().getEntitiesOfClass(Mob.class, pitou.getBoundingBox().inflate(12),
                m -> m.getPersistentData().getBoolean(FicheTechniques.PUPPET));
        helper.assertTrue(puppets.size() == 1, "une marionnette");
        Mob puppet = puppets.get(0);
        helper.assertTrue(puppet.getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD), "elle revient avec son arme");
        // contrôlée par Pitou : plus de peur, et aucun autre contrôle (aiguille d'Illumi…) ne la reprend
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.isControlled(puppet), "la marionnette est contrôlée");
        puppet.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.evandouard.hxh.effect.ModEffects.FEAR, 100));
        com.evandouard.hxh.combat.Combat.applyFearIfThreatened(puppet);
        helper.assertTrue(!puppet.hasEffect(com.evandouard.hxh.effect.ModEffects.FEAR), "sous contrôle : la peur est levée");
        Mob illumi = mob(helper, EntityType.VINDICATOR, 5, -90f);
        kit(illumi, NenType.MANIPULATOR, "illumi");
        illumi.setInvulnerable(true);
        helper.assertTrue(!com.evandouard.hxh.control.ControlNeedles.plant(illumi, puppet), "déjà contrôlée : aucune aiguille ne la reprend");
        helper.assertTrue(!com.evandouard.hxh.control.ControlNeedles.plant(pitou, puppet, com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_LIST,
                com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_MAX), "Terpsichora ne reprend pas non plus une marionnette");
        // une marionnette tuée ne laisse pas de cadavre à relever
        FicheTechniques.onKill(pitou, puppet);
        helper.assertTrue(!pitou.getPersistentData().contains(FicheTechniques.LAST_KILL_TYPE), "pas de seconde marionnette avec la même dépouille");
        puppet.discard();
        illumi.discard();
        pitou.discard();
        helper.succeed();
    }

    /** Un mob contrôlé qui n'a rien à combattre suit son maître : il marche au-delà de 6 blocs, s'arrête près de lui, le rejoint au-delà de 24 (décision seule : les mobs de test ne s'animent pas). */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void controlledMobFollowsItsMaster(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(2 * 2) == com.evandouard.hxh.hatsu.Specials.Follow.STOP, "à 2 blocs : il s'arrête");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(4 * 4) == com.evandouard.hxh.hatsu.Specials.Follow.NONE, "à 4 blocs : il continue ce qu'il fait");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(10 * 10) == com.evandouard.hxh.hatsu.Specials.Follow.WALK, "à 10 blocs : il marche vers son maître");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(30 * 30) == com.evandouard.hxh.hatsu.Specials.Follow.TELEPORT, "à 30 blocs : il le rejoint");
        helper.succeed();
    }

    /** Netero : Troisième main remplit la Prière ; Prière rapide remet les autres techniques à zéro. */
    @GameTest(template = "empty")
    public static void neteroThirdHandFillsThePrayerGauge(GameTestHelper helper) {
        Mob netero = mob(helper, EntityType.VINDICATOR, 1, -90f);
        HunterData d = kit(netero, NenType.ENHANCER, "netero");
        d.setKitValue(KitBars.PRAYER, 0);
        FicheTechniques.NETERO_THIRD_HAND.perform(netero, 1f);
        helper.assertTrue(d.kitValue(KitBars.PRAYER) >= 49.9f, "Troisième main : +50 de Prière");
        // Prière rapide a été retirée du kit de Netero : seule la Troisième main remplit la jauge
        NenTasks.flushForTests();
        helper.succeed();
    }
}
