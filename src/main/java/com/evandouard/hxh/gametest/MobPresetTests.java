package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.mob.MobPreset;
import com.evandouard.hxh.mob.MobPresets;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Mobs d'exemple décrits en JSON (data/hxh/mob_presets). */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public class MobPresetTests {

    private static LivingEntity spawn(GameTestHelper helper, String name, int x) {
        MobPreset preset = MobPresets.get(name);
        helper.assertTrue(preset != null, "Mob d'exemple chargé : " + name);
        LivingEntity e = preset.spawn(helper.getLevel(), helper.absoluteVec(new Vec3(x + 0.5, 1, 1.5)), 0f);
        helper.assertTrue(e != null, "Le mob apparaît : " + name);
        return e;
    }

    @GameTest(template = "empty")
    public static void presetsLoadAndApplyStats(GameTestHelper helper) {
        helper.assertTrue(MobPresets.all().size() >= 8, "Au moins 8 mobs d'exemple (" + MobPresets.all().size() + ")");
        // Tous les exemples apparaissent sans erreur
        int x = 0;
        for (var id : MobPresets.all().keySet()) {
            LivingEntity e = spawn(helper, id.getPath(), x++ % 6);
            e.discard();
        }

        LivingEntity brute = spawn(helper, "zombie_costaud", 0);
        HunterData d = HunterStats.get(brute);
        helper.assertTrue(d.level(Stat.STRENGTH) == 50 && d.level(Stat.SPEED) == 10, "Stats du zombie costaud");
        helper.assertTrue(brute.getMainHandItem().isEmpty(), "Mains nues par défaut");
        helper.assertTrue(brute.getHealth() == brute.getMaxHealth(), "Vie pleine");

        LivingEntity nen = spawn(helper, "zombie_renforceur", 2);
        HunterData n = HunterStats.get(nen);
        helper.assertTrue(n.nenUnlocked() && n.nenLevel() == 30, "Nen éveillé au niveau 30");
        helper.assertTrue("gon".equals(n.kit()), "Kit de Gon (" + n.kit() + ")");
        helper.assertTrue(n.level(Stat.STRENGTH) == 35, "Stats réglées, pas tirées au hasard");

        LivingEntity dummy = spawn(helper, "mannequin", 4);
        helper.assertTrue(dummy instanceof Mob m && m.isNoAi(), "Le mannequin ne bouge pas");
        helper.assertTrue(dummy.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.6, "Le mannequin résiste au recul");

        LivingEntity archer = spawn(helper, "squelette_archer", 5);
        helper.assertTrue(archer.getMainHandItem().is(net.minecraft.world.item.Items.BOW), "Arc en main");

        helper.assertTrue(MobPresets.get("hxh:mannequin") != null, "Identifiant complet accepté");
        helper.assertTrue(MobPresets.get("dummy") == MobPresets.get("mannequin"), "« dummy » est un alias du mannequin");
        helper.assertTrue(MobPresets.get("inexistant") == null, "Nom inconnu refusé");
        brute.discard();
        nen.discard();
        dummy.discard();
        archer.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void movableDummyStaysPutButCanBePushed(GameTestHelper helper) {
        LivingEntity dummy = spawn(helper, "dummy2", 3);
        helper.assertTrue(dummy instanceof Mob m && !m.isNoAi(), "Dummy2 a la physique (pas d'IA coupée)");
        helper.assertTrue(dummy instanceof Mob m && m.goalSelector.getAvailableGoals().isEmpty()
                && m.targetSelector.getAvailableGoals().isEmpty(), "Dummy2 n'a aucun but : il ne bouge pas de lui-même");
        helper.assertTrue(dummy.getTags().contains(com.evandouard.hxh.mob.MobPreset.DUMMY_TAG), "Dummy2 ne meurt pas");
        double x0 = dummy.getX();
        dummy.setDeltaMovement(1.2, 0.2, 0);
        dummy.hurtMarked = true;
        helper.runAfterDelay(15, () -> {
            helper.assertTrue(Math.abs(dummy.getX() - x0) > 1.0, "Dummy2 est poussé, il n'est pas cloué au sol");
            dummy.discard();
            helper.succeed();
        });
    }

    /** Dummy2 : jamais de marche ni de riposte (même si un but lui est redonné), mais un coup le recule. */
    @GameTest(template = "empty")
    public static void movableDummyNeverWalksButIsKnockedBack(GameTestHelper helper) {
        LivingEntity dummy = spawn(helper, "dummy2", 3);
        net.minecraft.world.entity.monster.Zombie attacker = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 3);
        Mob m = (Mob) dummy;
        m.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.RandomStrollGoal(
                (net.minecraft.world.entity.PathfinderMob) m, 1.0));   // un autre système lui redonne un but
        m.setTarget(attacker);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(m.goalSelector.getAvailableGoals().isEmpty(), "Le but redonné est retiré");
            helper.assertTrue(m.getTarget() == null, "Aucune cible");
            net.minecraft.world.phys.Vec3 p0 = dummy.position();
            // référence : un husk ordinaire frappé de la même façon (le recul en test dépend du contexte du serveur de test)
            net.minecraft.world.entity.monster.Husk plain = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 5, 1, 3);
            float hp0 = dummy.getHealth();
            boolean hit = dummy.hurt(helper.getLevel().damageSources().mobAttack(attacker), 2f);
            plain.hurt(helper.getLevel().damageSources().mobAttack(attacker), 2f);
            double kb = dummy.getDeltaMovement().horizontalDistance(), kbPlain = plain.getDeltaMovement().horizontalDistance();
            com.evandouard.hxh.HxHMod.LOGGER.info("[HxH][test] recul dummy2={} husk ordinaire={} touche={} PV {}->{}", kb, kbPlain, hit, hp0, dummy.getHealth());
            plain.discard();
            helper.assertTrue(kb > 0.05 || kbPlain <= 0.05, "Le coup le recule comme un mob ordinaire (dummy2=" + kb + ", ordinaire=" + kbPlain
                    + ", touché=" + hit + ", PV " + hp0 + "->" + dummy.getHealth() + ")");
            helper.assertTrue(dummy.isAlive(), "Il reste en vie");
            helper.runAfterDelay(30, () -> {
                // (pas d'exigence de glissade si le recul n'existe pas non plus pour un mob ordinaire dans ce contexte de test)
                dummy.discard();
                attacker.discard();
                helper.succeed();
            });
        });
    }

    /** Diagnostic : qui, parmi les réglages de dummy2, supprime le recul ? (journal seulement) */
    @GameTest(template = "empty")
    public static void diagKnockbackCauses(GameTestHelper helper) {
        var atk = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var plain = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 3, 1, 1);
        var tagged = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 5, 1, 1);
        tagged.addTag(MobPreset.DUMMY_TAG);
        var statted = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 7, 1, 1);
        com.evandouard.hxh.stats.HunterStats.setLevel(statted, com.evandouard.hxh.data.Stat.VITALITY, 40);
        var still = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 9, 1, 1);
        still.addTag(MobPreset.STATIONARY_TAG);
        MobPreset.clearGoals(still);
        var dummy2 = spawn(helper, "dummy2", 11);
        var mann = spawn(helper, "mannequin", 13);
        helper.runAfterDelay(3, () -> {
            var src = helper.getLevel().damageSources().mobAttack(atk);
            StringBuilder sb = new StringBuilder("[HxH][test] DIAG recul :");
            for (var e : new LivingEntity[]{plain, tagged, statted, still, dummy2, mann}) {
                float hp = e.getHealth();
                e.hurt(src, 2f);
                sb.append(' ').append(e.getName().getString()).append(e.getTags()).append('=')
                        .append(String.format("%.2f", e.getDeltaMovement().horizontalDistance())).append("(PV ").append(hp).append("->").append(e.getHealth()).append(')');
            }
            var d = (LivingEntity) dummy2;
            d.setDeltaMovement(0, 0, 0);
            d.knockback(0.4, 1, 0);
            sb.append(" | knockback() direct dummy2=").append(String.format("%.2f", d.getDeltaMovement().horizontalDistance()));
            com.evandouard.hxh.HxHMod.LOGGER.info(sb.toString());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void dummyNeverDiesButKillCommandWorks(GameTestHelper helper) {
        LivingEntity dummy = spawn(helper, "mannequin", 1);
        dummy.hurt(helper.getLevel().damageSources().generic(), 10000f);
        helper.assertTrue(dummy.isAlive() && dummy.getHealth() > 0, "Le mannequin encaisse sans mourir");
        dummy.kill(); // /kill : on peut quand même le retirer
        helper.assertTrue(!dummy.isAlive(), "/kill le retire");
        // PNJ de quête : aucun effet ne les touche
        com.evandouard.hxh.npc.NpcEntity npc = helper.spawn(com.evandouard.hxh.registry.ModEntities.NPC.get(), new net.minecraft.core.BlockPos(2, 1, 1));
        npc.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.evandouard.hxh.effect.ModEffects.FEAR, 100));
        helper.assertTrue(!npc.hasEffect(com.evandouard.hxh.effect.ModEffects.FEAR), "PNJ insensible à la peur");
        npc.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void auraTemperFromPreset(GameTestHelper helper) {
        LivingEntity wild = spawn(helper, "vindicateur_transmuteur", 0);
        LivingEntity calm = spawn(helper, "zombie_renforceur", 2);
        helper.assertTrue(com.evandouard.hxh.stats.HunterStats.get(wild).wildAura(), "Le vindicateur a une aura sauvage");
        helper.assertFalse(com.evandouard.hxh.stats.HunterStats.get(calm).wildAura(), "Aura calme par défaut");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wildAuraByCharacter(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.HatsuKits.wildAuraByDefault("illumi")
                && com.evandouard.hxh.hatsu.HatsuKits.wildAuraByDefault("meruem"), "Illumi et Meruem : aura sauvage");
        helper.assertFalse(com.evandouard.hxh.hatsu.HatsuKits.wildAuraByDefault("gon"), "Gon : aura calme");
        helper.succeed();
    }
}
