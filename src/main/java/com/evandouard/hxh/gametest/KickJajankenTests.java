package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.KickJajanken;
import com.evandouard.hxh.hatsu.Techniques;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Kick &amp; Jajanken : validation de la cible, séquence (coup de pied vers le haut puis poing), annulation propre. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class KickJajankenTests {
    private KickJajankenTests() {}

    @GameTest(template = "empty")
    public static void kickJajankenIsInGonsKitAndNeedsATarget(GameTestHelper helper) {
        helper.assertTrue(HatsuKits.GON.techniques().contains(Techniques.GON_KICK_JAJANKEN.id()), "dans le kit de Gon");
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        helper.assertTrue(HatsuKits.GON.techniques().stream().noneMatch(id -> id.endsWith("_epic") && id.contains("kick")), "plus de version « ultime » séparée");
        helper.assertTrue(((KickJajanken.Tech) Techniques.GON_KICK_JAJANKEN).chargeTicks() == 130, "charge = vrai temps du Jajanken ultime");
        helper.assertTrue(!Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "sans cible, la technique ne part pas");
        helper.assertTrue(!KickJajanken.isActive(gon), "et rien ne démarre");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 340)
    public static void kickJajankenKicksUpThenPunchesTheTarget(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk target = helper.spawn(EntityType.HUSK, 4, 1, 3);
        double y0 = target.getY();
        float hp0 = target.getMaxHealth();
        helper.assertTrue(Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "la technique part avec une cible devant");
        helper.assertTrue(KickJajanken.isActive(gon), "la séquence est en cours");
        boolean[] rose = {false};
        for (int t = 9; t <= 30; t++) helper.runAfterDelay(t, () -> {
            // la montée se voit à la hauteur ; si la zone de test n'a pas fait avancer l'entité, à l'impulsion donnée
            if (target.getY() > y0 + 0.5) rose[0] = true;
        });
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(target.getHealth() < hp0, "le coup de pied blesse");
            helper.assertTrue(rose[0], "le coup de pied envoie la cible vers le haut");
        });
        // immobilisée : en pleine montée, la cible est tenue (sans IA ni gravité), continue de monter sans palier, et ne peut pas blesser le lanceur
        double[] yMid = {0};
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(KickJajanken.isHeld(target), "la cible est tenue");
            helper.assertTrue(target.isNoGravity() && target instanceof net.minecraft.world.entity.Mob m && m.isNoAi(), "plus d'IA ni de gravité");
            yMid[0] = target.getY();
            float g0 = gon.getHealth();
            gon.hurt(helper.getLevel().damageSources().mobAttack(target), 5f);
            helper.assertTrue(gon.getHealth() == g0, "la cible tenue ne peut pas attaquer");
        });
        helper.runAfterDelay(48, () -> helper.assertTrue(target.getY() > yMid[0] + 0.05, "elle monte encore (pas de palier immobile en l'air)"));
        double[] yTop = {0};
        // fallStart = 34 + 130 - 30 (descente) : sommet à 134, redescente ensuite
        helper.runAfterDelay(133, () -> yTop[0] = target.getY());
        helper.runAfterDelay(150, () -> helper.assertTrue(target.getY() < yTop[0] - 1.0, "dès le sommet, elle redescend"));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(!target.isAlive() || target.getHealth() < hp0 * 0.25f, "le poing final la frappe très fort");
            helper.assertTrue(!KickJajanken.isActive(gon), "la cinématique est terminée");
            helper.assertTrue(!target.isNoGravity(), "la gravité de la cible est rétablie");
            helper.succeed();
        });
    }

    /** Version ultime : même creusement que le Jajanken ultime (le mur sur la trajectoire part), cible projetée loin. */
    @GameTest(template = "empty", timeoutTicks = 320)
    public static void unleashedKickCarvesTheWallAndSendsTheTargetFar(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        LivingEntity target = com.evandouard.hxh.mob.MobPresets.get("dummy2").spawn(helper.getLevel(),
                helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 3.5)), 180f); // ne meurt pas : le mur doit partir même ainsi
        for (int x = 0; x <= 8; x++) for (int y = 1; y <= 4; y++) for (int z = 7; z <= 9; z++)
            helper.setBlock(x, y, z, net.minecraft.world.level.block.Blocks.STONE);
        double z0 = target.getZ();
        helper.assertTrue(Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "la version ultime part");
        helper.assertTrue(helper.getBlockState(new net.minecraft.core.BlockPos(4, 2, 8)).is(net.minecraft.world.level.block.Blocks.STONE), "le mur est là au départ");
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(!KickJajanken.isActive(gon), "la cinématique est terminée");
            helper.assertTrue(helper.getBlockState(new net.minecraft.core.BlockPos(4, 2, 8)).isAir(), "le mur sur la trajectoire est creusé");
            helper.assertTrue(!target.isAlive() || target.getZ() > z0 + 12, "la cible est partie loin (z " + z0 + " -> " + target.getZ() + ")");
            helper.assertTrue(!target.isNoGravity(), "la gravité de la cible est rétablie");
            helper.succeed();
        });
    }

    /**
     * Régression : un coup « dévastateur » déclenche l'image d'impact du jeu, qui fige la cible et l'attaquant ; la
     * cinématique doit quand même éjecter la cible loin (elle restait clouée devant Gon).
     */
    @GameTest(template = "empty", timeoutTicks = 340)
    public static void unleashedKickIgnoresTheImpactFreeze(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk target = helper.spawn(EntityType.HUSK, 4, 1, 3);
        double z0 = target.getZ();
        helper.assertTrue(Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "la version ultime part");
        // le contact du poing : l'image d'impact du jeu fige les deux
        long hitAt = 34 + ((KickJajanken.Tech) Techniques.GON_KICK_JAJANKEN).chargeTicks() + KickJajanken.PUNCH_REACH;
        helper.runAfterDelay(hitAt + 1, () -> com.evandouard.hxh.combat.Impacts.land(gon, target,
                com.evandouard.hxh.combat.Impacts.Tier.DEVASTATING, () -> {}));
        helper.runAfterDelay(hitAt + 20, () -> helper.assertTrue(target.getZ() > z0 + 8 || !target.isAlive(),
                "20 ticks après le contact la cible a déjà filé (z " + z0 + " -> " + target.getZ() + ")"));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(!target.isAlive() || target.getZ() > z0 + 25, "la cible est partie très loin (z " + z0 + " -> " + target.getZ() + ")");
            helper.succeed();
        });
    }

    /** Le mannequin mobile (« dummy2 », ne meurt jamais) : c'est la cible des essais en jeu ; il doit être éjecté loin et rester en vie. */
    @GameTest(template = "empty", timeoutTicks = 340)
    public static void unleashedKickSendsTheMovableDummyFar(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        com.evandouard.hxh.mob.MobPreset preset = com.evandouard.hxh.mob.MobPresets.get("dummy2");
        helper.assertTrue(preset != null, "dummy2 chargé");
        LivingEntity target = preset.spawn(helper.getLevel(), helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1, 3.5)), 180f);
        helper.assertTrue(target != null, "dummy2 apparaît");
        double z0 = target.getZ();
        double[] maxZ = {z0};
        helper.assertTrue(Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "la technique part");
        for (int t = 5; t < 300; t += 5) helper.runAfterDelay(t, () -> maxZ[0] = Math.max(maxZ[0], target.getZ()));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(target.isAlive(), "le mannequin reste en vie");
            helper.assertTrue(maxZ[0] > z0 + 25, "le mannequin a été projeté loin (z max " + (maxZ[0] - z0) + " blocs devant)");
            helper.assertTrue(!target.isNoGravity(), "la gravité du mannequin est rétablie");
            target.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void kickJajankenCancelsCleanlyWhenTheCasterDies(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk target = helper.spawn(EntityType.HUSK, 4, 1, 3);
        Techniques.GON_KICK_JAJANKEN.perform(gon, 1f);
        helper.runAfterDelay(14, () -> gon.kill());
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!KickJajanken.isActive(gon), "la séquence s'arrête");
            helper.assertTrue(!target.isNoGravity(), "la cible n'est plus suspendue en l'air");
            helper.succeed();
        });
    }
}
