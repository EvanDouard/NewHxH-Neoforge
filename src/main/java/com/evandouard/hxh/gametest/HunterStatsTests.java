package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHConfig;
import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests des données Hunter et des stats. On utilise un zombie : les stats doivent
 * marcher sur n'importe quelle entité, pas seulement le joueur.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class HunterStatsTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static Zombie zombie(GameTestHelper helper) {
        Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, POS);
        z.setNoGravity(true);
        return z;
    }

    private static void assertNear(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(Math.abs(expected - actual) < 0.001,
                what + " : attendu " + expected + ", obtenu " + actual);
    }

    @GameTest(template = "empty")
    public static void strengthAddsAttackDamage(GameTestHelper helper) {
        Zombie z = zombie(helper);
        double base = z.getAttributeValue(Attributes.ATTACK_DAMAGE);
        HunterStats.setLevel(z, Stat.STRENGTH, 50);
        assertNear(helper, base + 50 * HxHConfig.STRENGTH_DAMAGE_PER_LEVEL.get(),
                z.getAttributeValue(Attributes.ATTACK_DAMAGE), "Dégâts avec Force 50");
        HunterStats.setLevel(z, Stat.STRENGTH, 0);
        assertNear(helper, base, z.getAttributeValue(Attributes.ATTACK_DAMAGE), "Dégâts après retour à Force 0");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speedAddsMovementSpeed(GameTestHelper helper) {
        Zombie z = zombie(helper);
        double base = z.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double before = z.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // en combat : un mob garde toute sa vitesse (hors combat il n'en garde qu'une part)
        z.setTarget(helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 4));
        HunterStats.setLevel(z, Stat.SPEED, 100);
        assertNear(helper, before + base * HunterStats.speedBonus(100),
                z.getAttributeValue(Attributes.MOVEMENT_SPEED), "Vitesse avec Vitesse 100");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vitalityAddsMaxHealth(GameTestHelper helper) {
        Zombie z = zombie(helper);
        double base = z.getMaxHealth();
        HunterStats.setLevel(z, Stat.VITALITY, 100);
        assertNear(helper, base + 100 * HxHConfig.VITALITY_HEALTH_PER_LEVEL.get(), z.getMaxHealth(),
                "Vie max avec Vitalité 100");
        HunterStats.setLevel(z, Stat.VITALITY, 0);
        helper.assertTrue(z.getHealth() <= z.getMaxHealth(), "La vie ne doit pas dépasser le max après baisse");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void enduranceReducesDamage(GameTestHelper helper) {
        // Réduction plate contre une attaque : on compare à un zombie témoin (même armure naturelle)
        Zombie attacker = zombie(helper);
        Zombie tough = zombie(helper);
        Zombie normal = zombie(helper);
        HunterStats.setLevel(tough, Stat.ENDURANCE, 100);
        float toughBefore = tough.getHealth();
        float normalBefore = normal.getHealth();
        tough.hurt(helper.getLevel().damageSources().mobAttack(attacker), 10f);
        normal.hurt(helper.getLevel().damageSources().mobAttack(attacker), 10f);
        double lostTough = toughBefore - tough.getHealth();
        double lostNormal = normalBefore - normal.getHealth();
        double flat = 100 * HxHConfig.ENDURANCE_FLAT_PER_LEVEL.get();
        helper.assertTrue(lostNormal > 0, "Le zombie témoin aurait dû prendre des dégâts");
        helper.assertTrue(lostTough < lostNormal - flat * 0.5,
                "Endurance 100 : environ " + flat + " PV de moins attendus (" + lostTough + " contre " + lostNormal + ")");
        // Les dégâts « internes » (noyade…) ne sont jamais réduits
        float before = tough.getHealth();
        tough.invulnerableTime = 0;
        tough.hurt(helper.getLevel().damageSources().drown(), 2f);
        helper.assertTrue(tough.getHealth() < before, "La noyade passe à travers l'Endurance et le Nen");
        // La chute, elle, est réduite (comme un coup)
        float beforeFall = tough.getHealth();
        tough.invulnerableTime = 0;
        tough.hurt(helper.getLevel().damageSources().fall(), 2f);
        helper.assertTrue(tough.getHealth() == beforeFall, "Endurance 100 : une petite chute ne fait rien");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void xpLevelsUpAndCarriesOver(GameTestHelper helper) {
        HunterData data = new HunterData();
        int needed = Stat.xpToNext(0) + Stat.xpToNext(1);
        int gained = data.addXp(Stat.SPEED, needed + 3);
        helper.assertTrue(gained == 2, "2 niveaux attendus, obtenu " + gained);
        helper.assertTrue(data.level(Stat.SPEED) == 2, "Niveau 2 attendu");
        helper.assertTrue(data.xp(Stat.SPEED) == 3, "3 XP restants attendus, obtenu " + data.xp(Stat.SPEED));
        data.setLevel(Stat.SPEED, Stat.MAX_LEVEL);
        helper.assertTrue(data.addXp(Stat.SPEED, 1_000_000) == 0, "Aucun gain au niveau max");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void saveAndPartialSync(GameTestHelper helper) {
        HunterData data = new HunterData();
        data.setLevel(Stat.STRENGTH, 42);
        data.setNenType(NenType.EMITTER);
        data.setNenUnlocked(true);

        // Sauvegarde complète puis rechargement
        HunterData loaded = new HunterData();
        loaded.read(data.writeAll());
        helper.assertTrue(loaded.level(Stat.STRENGTH) == 42, "Force non restaurée");
        helper.assertTrue(loaded.nenType() == NenType.EMITTER && loaded.nenUnlocked(), "Nen non restauré");

        // Synchro partielle : seules les clés modifiées partent
        data.writeDirtyAndClear();
        data.setLevel(Stat.SPEED, 7);
        CompoundTag partial = data.writeDirtyAndClear();
        helper.assertTrue(partial.size() == 1 && partial.contains("stat.speed"),
                "Le paquet partiel ne doit contenir que stat.speed : " + partial);
        loaded.read(partial);
        helper.assertTrue(loaded.level(Stat.SPEED) == 7 && loaded.level(Stat.STRENGTH) == 42,
                "La synchro partielle doit fusionner sans écraser le reste");
        helper.assertTrue(!data.isDirty(), "Plus rien à envoyer après l'envoi");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void speedCapAndStepUp(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer p = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.data.HunterData d = HunterStats.get(p);
        double base = p.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        HunterStats.setLevel(p, Stat.SPEED, 100);
        double full = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        helper.assertTrue(full > base * 2.2, "Vitesse max nettement plus haute (" + full / base + "×)");
        helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT) >= 1.0,
                "Très rapide : monte les blocs comme un cheval");
        d.setSpeedCap(0.05f);
        HunterStats.applyAttributes(p);
        double capped = p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        helper.assertTrue(capped < full && capped > base, "Vitesse bridée par le réglage du carnet");
        helper.assertTrue(p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.STEP_HEIGHT) < 1.0,
                "Bridée : plus de montée de blocs");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nenTypeIsRandom(GameTestHelper helper) {
        java.util.Map<com.evandouard.hxh.data.NenType, Integer> count = new java.util.EnumMap<>(com.evandouard.hxh.data.NenType.class);
        net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create();
        for (int i = 0; i < 2000; i++) count.merge(com.evandouard.hxh.data.NenType.random(r), 1, Integer::sum);
        for (com.evandouard.hxh.data.NenType t : com.evandouard.hxh.data.NenType.values()) {
            int n = count.getOrDefault(t, 0);
            boolean ok = t == com.evandouard.hxh.data.NenType.SPECIALIST ? n > 40 && n < 180 : n > 280 && n < 480;
            helper.assertTrue(ok, "Tirage du type " + t + " : " + n + " / 2000");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void auraMaxScalesWithNenTalent(GameTestHelper helper) {
        HunterData data = new HunterData();
        data.setTalent(com.evandouard.hxh.data.NenTalent.PROMISING);
        int x1 = com.evandouard.hxh.nen.NenModes.computeAuraMax(data);
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.shown(x1) >= 1000, "Prometteur (x1) : au moins 1000 d'aura affichée, obtenu " + x1);
        data.setTalent(com.evandouard.hxh.data.NenTalent.PRODIGY);
        helper.assertTrue(com.evandouard.hxh.nen.NenModes.computeAuraMax(data) == 2 * x1, "Prodige (x2) : le double de l'aura");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void auraRegenIsNullBeforeLevelFive(GameTestHelper helper) {
        for (int l = 0; l < com.evandouard.hxh.nen.NenCost.REGEN_FROM; l++)
            helper.assertTrue(com.evandouard.hxh.nen.NenCost.regenFactor(l) == 0, "Aucune régénération au niveau " + l);
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.regenFactor(5) > 0, "La régénération démarre au niveau 5");
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.regenFactor(20) == 1.0, "Régénération normale au niveau 20");
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.regenFactor(100) > com.evandouard.hxh.nen.NenCost.regenFactor(20), "Elle continue de monter");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void strengthIsMuchStrongerAtMaxLevel(GameTestHelper helper) {
        Zombie z = zombie(helper);
        double base = z.getAttributeValue(Attributes.ATTACK_DAMAGE);
        HunterStats.setLevel(z, Stat.STRENGTH, 100);
        helper.assertTrue(z.getAttributeValue(Attributes.ATTACK_DAMAGE) >= base + 40, "Force 100 : au moins +40 de dégâts (Meruem / Gon adulte)");
        helper.succeed();
    }
}
