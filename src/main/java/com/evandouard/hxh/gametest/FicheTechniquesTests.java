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

    /** Métamorphose d'Illumi accroupi : il copie l'apparence et les organisations de la cible, 60 s, ou jusqu'à ce qu'il se reforme. */
    @GameTest(template = "empty", timeoutTicks = 30)
    public static void illumiDisguiseCopiesTheTargetsOrganizations(GameTestHelper helper) {
        Mob illumi = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(illumi, NenType.MANIPULATOR, "illumi");
        Mob target = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(target, NenType.TRANSMUTER, "feitan"); // membre du Ryodan
        illumi.setInvulnerable(true); // sinon les personnages des tests voisins (Association) les prennent pour cible
        target.setInvulnerable(true);
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(target).contains("ryodan"), "la cible est du Ryodan");
        helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("ryodan"), "Illumi n'en est pas, avant");
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.ILLUMI_TRANSFORM.perform(illumi, 1f), "sans accroupi : les aiguilles de force (inchangé)");
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "debout : pas de déguisement");
        illumi.setShiftKeyDown(true);
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.ILLUMI_TRANSFORM.perform(illumi, 1f), "accroupi : déguisement");
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).equals("minecraft:pillager"),
                "il a l'apparence de la cible : " + com.evandouard.hxh.hatsu.Disguise.key(illumi));
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("ryodan"), "il a copié ses organisations");
        helper.assertTrue(illumi.getPersistentData().getLong(com.evandouard.hxh.hatsu.Disguise.UNTIL) - helper.getLevel().getGameTime() > 1100,
                "pour 60 s");
        // accroupi sous déguisement : il se reforme
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.ILLUMI_TRANSFORM.perform(illumi, 1f), "reprend sa forme");
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "plus déguisé");
        helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("ryodan"), "ses organisations d'origine reviennent");
        // expiration
        com.evandouard.hxh.hatsu.Disguise.start(illumi, target);
        illumi.getPersistentData().putLong(com.evandouard.hxh.hatsu.Disguise.UNTIL, helper.getLevel().getGameTime() - 1);
        helper.assertTrue(com.evandouard.hxh.hatsu.Disguise.key(illumi).isEmpty(), "expiré après 60 s");
        helper.assertFalse(com.evandouard.hxh.org.Organizations.memberships(illumi).contains("ryodan"), "expiré : organisations rendues");
        illumi.discard();
        target.discard();
        helper.succeed();
    }

    /** Marionnette : sans limite de durée, 5 au plus (la 6e défait la 1re). */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void puppeteeringHasNoTimeLimitAndHoldsFive(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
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
        helper.succeed();
    }

    /** Un mob contrôlé qui n'a rien à combattre suit son maître : il marche au-delà de 6 blocs, s'arrête près de lui, le rejoint au-delà de 24. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void controlledMobFollowsItsMaster(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(2 * 2) == com.evandouard.hxh.hatsu.Specials.Follow.STOP, "à 2 blocs : il s'arrête");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(4 * 4) == com.evandouard.hxh.hatsu.Specials.Follow.NONE, "à 4 blocs : il continue ce qu'il fait");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(10 * 10) == com.evandouard.hxh.hatsu.Specials.Follow.WALK, "à 10 blocs : il marche vers son maître");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.followAction(30 * 30) == com.evandouard.hxh.hatsu.Specials.Follow.TELEPORT, "à 30 blocs : il le rejoint");
        // et sans ennemi à portée, le tick ne lui donne aucune cible
        var master = helper.spawn(EntityType.VILLAGER, 1, 1, 1);
        master.setNoAi(true);
        var pig = helper.spawn(EntityType.PIG, 6, 1, 6);
        pig.getPersistentData().putUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY, master.getUUID());
        pig.getPersistentData().putLong(com.evandouard.hxh.hatsu.Specials.CONTROLLED_UNTIL, Long.MAX_VALUE / 4);
        pig.tickCount = 20;
        com.evandouard.hxh.hatsu.Specials.tickControlled(pig);
        helper.assertTrue(pig.getTarget() == null, "il ne vise personne : rien à combattre");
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
