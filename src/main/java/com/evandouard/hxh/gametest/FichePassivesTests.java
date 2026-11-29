package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.hatsu.Specials;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Passifs et techniques revus d'après la fiche d'Evan (Hakoware, Doctor Blythe…). */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class FichePassivesTests {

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

    /** Hakoware : une attaque de Nen du débiteur contre Knuckle rembourse la dette au lieu de le blesser. */
    @GameTest(template = "empty")
    public static void hakowareDebtorNenAttackRepaysTheDebt(GameTestHelper helper) {
        Mob knuckle = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob debtor = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(knuckle, NenType.CONJURER, "knuckle");
        HunterData dd = kit(debtor, NenType.ENHANCER, "");
        dd.setMode(NenMode.TEN);
        knuckle.getPersistentData().putUUID(Specials.HAKO_OWNER, debtor.getUUID());
        debtor.getPersistentData().putFloat(Specials.HAKO_DEBT, 30f);
        float before = knuckle.getHealth();
        knuckle.hurt(knuckle.damageSources().mobAttack(debtor), 10f);
        float debt = debtor.getPersistentData().getFloat(Specials.HAKO_DEBT);
        helper.assertTrue(Math.abs(debt - 20f) < 0.01f, "La dette baisse de 10 : " + debt);
        helper.assertTrue(knuckle.getHealth() >= before - 0.01f, "Knuckle n'est pas blessé : " + knuckle.getHealth() + " / " + before);
        // Sans dette restante, le coup porte normalement
        debtor.getPersistentData().putFloat(Specials.HAKO_DEBT, 0f);
        knuckle.invulnerableTime = 0;
        knuckle.hurt(knuckle.damageSources().mobAttack(debtor), 4f);
        helper.assertTrue(knuckle.getHealth() < before, "Dette remboursée : les coups portent de nouveau");
        helper.succeed();
    }

    /** Doctor Blythe : soigne toutes les 10 ticks, et jamais l'adversaire qui se trouve devant Pitou. */
    @GameTest(template = "empty")
    public static void doctorBlytheHealsPitouNotTheEnemy(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob enemy = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.setHealth(pitou.getMaxHealth() * 0.5f);
        enemy.setHealth(enemy.getMaxHealth() * 0.5f);
        float p0 = pitou.getHealth(), e0 = enemy.getHealth();
        helper.assertTrue(Techniques.PITOU_DOCTOR_BLYTHE.perform(pitou, 1f), "La poupée se pose");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(pitou.getHealth() > p0, "Pitou est soignée (un soin toutes les 10 ticks)");
            helper.assertTrue(enemy.getHealth() <= e0, "L'adversaire n'est pas soigné");
            com.evandouard.hxh.hatsu.LingeringNen.releaseDoll(pitou);
            helper.succeed();
        });
    }

    /** Garde royale : +20 % d'aura max, En ×1,5 ; Nen post mortem : la première mort relève Pitou, sans Hatsu. */
    @GameTest(template = "empty")
    public static void pitouRoyalGuardAndPostMortem(GameTestHelper helper) {
        HunterData plain = new HunterData();
        HunterData guard = new HunterData();
        guard.setKit("neferpitou");
        plain.setMasteryLevel(com.evandouard.hxh.data.Mastery.EN, 40);
        guard.setMasteryLevel(com.evandouard.hxh.data.Mastery.EN, 40);
        helper.assertTrue(com.evandouard.hxh.nen.NenModes.computeAuraMax(guard) > com.evandouard.hxh.nen.NenModes.computeAuraMax(plain),
                "Aura max de Pitou plus grande");
        helper.assertTrue(com.evandouard.hxh.nen.NenSenses.enRadius(guard) > com.evandouard.hxh.nen.NenSenses.enRadius(plain),
                "En de Pitou plus grand");
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.hurt(pitou.damageSources().genericKill(), 1000f);
        helper.assertTrue(pitou.isAlive() && pitou.getHealth() == pitou.getMaxHealth(), "Terpsichora relève Pitou : " + pitou.getHealth());
        helper.assertTrue(pitou.getPersistentData().getBoolean(com.evandouard.hxh.hatsu.Characters.POST_MORTEM), "Corps animé");
        helper.assertTrue(pitou.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Plus redoutable (Force)");
        pitou.invulnerableTime = 0;
        pitou.hurt(pitou.damageSources().genericKill(), 1000f);
        helper.assertTrue(pitou.isDeadOrDying(), "Abattue une seconde fois, elle tombe");
        helper.succeed();
    }

    /** En de Nobunaga : jamais au-delà de 4 blocs, le surplus renforce l'Iai. */
    @GameTest(template = "empty")
    public static void nobunagaEnCapFeedsIai(GameTestHelper helper) {
        HunterData d = new HunterData();
        d.setKit("nobunaga");
        d.setMasteryLevel(com.evandouard.hxh.data.Mastery.EN, 40);
        helper.assertTrue(com.evandouard.hxh.nen.NenSenses.enRadius(d) == 4, "En plafonné à 4 : " + com.evandouard.hxh.nen.NenSenses.enRadius(d));
        float bonus = com.evandouard.hxh.hatsu.Characters.iaiBonus(d);
        helper.assertTrue(Math.abs(bonus - 1.8f) < 0.01f, "12 blocs d'En → 8 de surplus → Iai ×1,8 : " + bonus);
        helper.succeed();
    }

    /** Maître de la fumée (Morel), Régénération cellulaire (Pouf), œil droit de Palm. */
    @GameTest(template = "empty")
    public static void smokeRefundCellRegenAndPalmEye(GameTestHelper helper) {
        Mob morel = mob(helper, EntityType.VINDICATOR, 1, -90f);
        HunterData md = kit(morel, NenType.MANIPULATOR, "morel");
        md.setAura(0);
        com.evandouard.hxh.hatsu.Characters.smokeRefund(morel, com.evandouard.hxh.hatsu.Characters.MOREL_DEEP_PURPLE, 80);
        com.evandouard.hxh.hatsu.NenTasks.flushForTests();
        helper.assertTrue(md.aura() > 0, "Morel récupère une part de l'aura de ses soldats : " + md.aura());

        Mob pouf = mob(helper, EntityType.VINDICATOR, 1, -90f);
        kit(pouf, NenType.MANIPULATOR, "shaiapouf");
        pouf.setHealth(pouf.getMaxHealth() * 0.5f);
        float h = pouf.getHealth();
        pouf.tickCount = 20;
        com.evandouard.hxh.hatsu.Characters.POUF_CELL_REGEN.tick(pouf);
        helper.assertTrue(pouf.getHealth() > h, "Pouf se reconstitue");
        pouf.setHealth(pouf.getMaxHealth() * 0.05f);
        h = pouf.getHealth();
        com.evandouard.hxh.hatsu.Characters.POUF_CELL_REGEN.tick(pouf);
        helper.assertTrue(pouf.getHealth() == h, "Cellules trop atteintes : plus de régénération");

        morel.discard();
        pouf.discard();
        Mob palm = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob foe = mob(helper, EntityType.PILLAGER, 6, 90f);
        kit(palm, NenType.ENHANCER, "palm");
        palm.setXRot(0f);
        palm.tickCount = 20;
        com.evandouard.hxh.hatsu.Characters.PALM_WINK_BLUE.tick(palm);
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.palmTracked(palm).contains(foe.getUUID()), "Un regard bref ne suffit pas");
        palm.tickCount = 40;
        com.evandouard.hxh.hatsu.Characters.PALM_WINK_BLUE.tick(palm);
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.palmTracked(palm).contains(foe.getUUID()), "Regardé 2 s : observé par l'œil droit");
        helper.succeed();
    }

    /** Killua : jauge d'électricité, techniques qui la vident, taser qui la remplit, poing électrique en Godspeed. */
    @GameTest(template = "empty")
    public static void killuaElectricityGaugeAndTaser(GameTestHelper helper) {
        Mob killua = mob(helper, EntityType.VINDICATOR, 1, -90f);
        HunterData d = kit(killua, NenType.TRANSMUTER, "killua");
        d.setKitValue(com.evandouard.hxh.hatsu.KitBars.ELECTRICITY, 0);
        com.evandouard.hxh.hatsu.Hatsu.select(killua, "killua_yoyo");
        helper.assertTrue("message.hxh.no_electricity".equals(com.evandouard.hxh.hatsu.Hatsu.cast(killua)), "Sans électricité, le yoyo ne part pas");
        com.evandouard.hxh.hatsu.Hatsu.select(killua, "killua_taser");
        String taser = com.evandouard.hxh.hatsu.Hatsu.cast(killua);
        helper.assertTrue(taser == null, "Le taser part : " + taser);
        helper.assertTrue(d.kitValue(com.evandouard.hxh.hatsu.KitBars.ELECTRICITY) == com.evandouard.hxh.hatsu.KitBars.ELECTRICITY_MAX, "Jauge pleine");
        helper.assertTrue(killua.getHealth() < killua.getMaxHealth(), "Le taser fait mal");
        com.evandouard.hxh.hatsu.Hatsu.select(killua, "killua_yoyo");
        String yoyo = com.evandouard.hxh.hatsu.Hatsu.cast(killua);
        helper.assertTrue(yoyo == null || "message.hxh.hatsu_missed".equals(yoyo), "Chargé : le yoyo part (" + yoyo + ")");
        helper.assertTrue(d.kitValue(com.evandouard.hxh.hatsu.KitBars.ELECTRICITY) == 90f, "Le yoyo coûte 10 : " + d.kitValue(com.evandouard.hxh.hatsu.KitBars.ELECTRICITY));
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.KILLUA_ELECTRIC_FIST.perform(killua, 1f), "Poing électrique : seulement en Godspeed");
        helper.succeed();
    }

    /** Archéologue : Ging retient le Nen pur qu'il reçoit (Jajanken compris), jamais une propriété ni un ultime. */
    @GameTest(template = "empty")
    public static void gingImitatesOnlyReceivedSimpleStrikes(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.gingCanImitate(Techniques.GON_ROCK), "Jajanken : Nen pur, copiable");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.gingCanImitate(com.evandouard.hxh.hatsu.Characters.LEORIO_INNER_BLOW), "Percussion interne : Nen pur");
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.gingCanImitate(Techniques.GON_ROCK_EPIC), "Ultime : jamais");
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.gingCanImitate(com.evandouard.hxh.hatsu.Characters.KILLUA_YOYO), "Électricité : propriété, pas copiable");
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.gingCanImitate(Techniques.HISOKA_BUNGEE_GUM), "Bungee Gum : propriété");
        helper.assertTrue(Techniques.HISOKA_BUNGEE_GUM.kind() == com.evandouard.hxh.hatsu.TechniqueCategory.PROPERTY, "Bungee Gum classé propriété");
        Mob attacker = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob ging = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(ging, NenType.EMITTER, "ging");
        com.evandouard.hxh.hatsu.Characters.observe(attacker, com.evandouard.hxh.hatsu.Characters.LEORIO_INNER_BLOW);
        helper.assertFalse(ging.getPersistentData().contains(com.evandouard.hxh.hatsu.Characters.GING_SEEN), "Vue sans être reçue : rien");
        ging.hurt(ging.damageSources().mobAttack(attacker), 1f);
        com.evandouard.hxh.hatsu.Characters.observe(attacker, com.evandouard.hxh.hatsu.Characters.LEORIO_INNER_BLOW);
        helper.assertTrue("leorio_inner_blow".equals(ging.getPersistentData().getString(com.evandouard.hxh.hatsu.Characters.GING_SEEN)), "Reçue : Ging peut l'imiter");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gingImitatesOnlyReceivedSimpleStrikes(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.gingCanImitate(com.evandouard.hxh.hatsu.Characters.KILLUA_YOYO), "Coup de yoyo : frappe simple");
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.gingCanImitate(Techniques.GON_ROCK_EPIC), "Ultime : jamais");
        helper.assertFalse(com.evandouard.hxh.hatsu.Characters.gingCanImitate(Techniques.KILLUA_GODSPEED), "Renforcement personnel : pas une frappe");
        Mob attacker = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob ging = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(ging, NenType.EMITTER, "ging");
        com.evandouard.hxh.hatsu.Characters.observe(attacker, com.evandouard.hxh.hatsu.Characters.KILLUA_YOYO);
        helper.assertFalse(ging.getPersistentData().contains(com.evandouard.hxh.hatsu.Characters.GING_SEEN), "Vue sans être reçue : rien");
        ging.hurt(ging.damageSources().mobAttack(attacker), 1f);
        com.evandouard.hxh.hatsu.Characters.observe(attacker, com.evandouard.hxh.hatsu.Characters.KILLUA_YOYO);
        helper.assertTrue("killua_yoyo".equals(ging.getPersistentData().getString(com.evandouard.hxh.hatsu.Characters.GING_SEEN)), "Reçue : Ging peut l'imiter");
        helper.succeed();
    }

    /** Hisoka : Piège élastique et Renvoi de projectile. */
    @GameTest(template = "empty")
    public static void hisokaElasticTrapAndProjectileReturn(GameTestHelper helper) {
        Mob hisoka = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob foe = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(hisoka, NenType.TRANSMUTER, "hisoka");
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.HISOKA_ELASTIC_TRAP.perform(hisoka, 1f), "Le fil part");
        helper.assertTrue(foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "L'ennemi est entravé");
        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), foe, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        arrow.setPos(hisoka.getX() + 2, hisoka.getEyeY(), hisoka.getZ());
        arrow.setDeltaMovement(-1, 0, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.reflectAround(hisoka, 3) == 1, "La flèche est renvoyée");
        helper.assertTrue(arrow.getDeltaMovement().x > 0 && arrow.getOwner() == hisoka, "Elle repart vers son lanceur, au compte de Hisoka");
        arrow.discard();
        helper.succeed();
    }

    /** Cheadle : quarantaine (pas de téléportation, Cheadle renforcée), soins renforcés ; En du Roi de Meruem. */
    @GameTest(template = "empty")
    public static void cheadleQuarantineCareAndKingEn(GameTestHelper helper) {
        Mob cheadle = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob foe = mob(helper, EntityType.PILLAGER, 4, 90f);
        HunterData d = kit(cheadle, NenType.MANIPULATOR, "cheadle");
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.CHEADLE_QUARANTINE.perform(cheadle, 1f), "Quarantaine lancée");
        com.evandouard.hxh.hatsu.NenTasks.flushForTests();
        helper.assertTrue(foe.getPersistentData().getLong(com.evandouard.hxh.hatsu.Characters.RULES_KEY) > 0, "La cible ne peut plus se téléporter");
        helper.assertTrue(cheadle.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Cheadle plus forte dans son domaine");
        cheadle.setHealth(10f);
        d.setAura(0);
        com.evandouard.hxh.hatsu.FicheTechniques.CHEADLE_ENHANCED_CARE.perform(cheadle, 1f);
        helper.assertTrue(cheadle.getHealth() > 10f && d.aura() > 0, "Soignée, un peu d'aura rendue");

        Mob meruem = mob(helper, EntityType.EVOKER, 1, -90f);
        kit(meruem, NenType.EMITTER, "meruem");
        foe.removeAllEffects();
        com.evandouard.hxh.hatsu.FicheTechniques.MERUEM_KING_EN.perform(meruem, 1f);
        com.evandouard.hxh.hatsu.NenTasks.flushForTests();
        helper.assertTrue(foe.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "L'En du Roi repère l'ennemi");
        helper.succeed();
    }

    /** Menu des techniques : ajouter en créatif seulement, retirer une technique ajoutée, pas une du personnage. */
    @GameTest(template = "empty")
    public static void techniqueRosterMenuRules(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        HunterData d = HunterStats.get(player);
        d.setKit("gon");
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        helper.assertTrue("message.hxh.roster.creative_only".equals(com.evandouard.hxh.network.TechniqueRosterPayload.apply(player, "add", "killua_godspeed")),
                "En survie : pas d'ajout");
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        helper.assertTrue(com.evandouard.hxh.network.TechniqueRosterPayload.apply(player, "add", "killua_godspeed") == null, "En créatif : ajoutée");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.techniqueIds(d).contains("killua_godspeed"), "Elle est dans la liste");
        helper.assertTrue(com.evandouard.hxh.network.TechniqueRosterPayload.apply(player, "select", "killua_godspeed") == null, "Choisie");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.selectedTechnique(d).id().equals("killua_godspeed"), "Technique active");
        helper.assertTrue("message.hxh.roster.locked".equals(com.evandouard.hxh.network.TechniqueRosterPayload.apply(player, "remove", "gon_rock")),
                "Une technique du personnage ne se retire pas");
        helper.assertTrue(com.evandouard.hxh.network.TechniqueRosterPayload.apply(player, "remove", "killua_godspeed") == null, "Retirée");
        helper.assertFalse(com.evandouard.hxh.hatsu.Hatsu.techniqueIds(d).contains("killua_godspeed"), "Plus dans la liste");
        helper.succeed();
    }

    /** Prière et attaque contre une cible très rapide : le temps ralentit, la main ne frappe qu'après le ralenti. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void neteroSlowsTimeAgainstAFastTarget(GameTestHelper helper) {
        Mob netero = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob fast = mob(helper, EntityType.PILLAGER, 4, 90f);
        kit(netero, NenType.ENHANCER, "netero");
        HunterStats.get(fast).setLevel(com.evandouard.hxh.data.Stat.SPEED, 95);
        float h0 = fast.getHealth();
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.NETERO_PRAY_STRIKE.perform(netero, 1f), "La prière part");
        helper.assertTrue(fast.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "La cible rapide est ralentie");
        helper.assertTrue(netero.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Netero ne bouge plus pendant le ralenti");
        helper.runAfterDelay(15, () -> helper.assertTrue(fast.getHealth() == h0, "Au ralenti : la main n'a pas encore frappé"));
        helper.runAfterDelay(com.evandouard.hxh.hatsu.FicheTechniques.SLOW_STRIKE + 6, () -> {
            helper.assertTrue(fast.getHealth() < h0, "La main de Kannon frappe à la fin du ralenti");
            helper.succeed();
        });
    }

    /** Chaque technique des personnages jouables a une catégorie écrite dans la table (pas devinée). */
    @GameTest(template = "empty")
    public static void everyPlayableTechniqueHasACategory(GameTestHelper helper) {
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (var kit : com.evandouard.hxh.hatsu.HatsuKits.playable())
            for (String id : kit.techniques()) {
                var t = Techniques.get(id);
                if (t != null && !t.needsNoNen() && !com.evandouard.hxh.hatsu.TechniqueCategory.listed(t)) missing.add(id);
            }
        helper.assertTrue(missing.isEmpty(), "Sans catégorie : " + missing);
        helper.assertTrue(Techniques.GON_ROCK.kind() == com.evandouard.hxh.hatsu.TechniqueCategory.PURE_NEN, "Jajanken : Nen pur");
        helper.succeed();
    }
}
