package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.KickJajanken;
import com.evandouard.hxh.hatsu.Techniques;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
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
        helper.assertTrue(HatsuKits.GON.techniques().contains(Techniques.GON_KICK_JAJANKEN_EPIC.id()), "version ultime dans le kit");
        helper.assertTrue(((KickJajanken.Tech) Techniques.GON_KICK_JAJANKEN).chargeTicks() == 50
                && ((KickJajanken.Tech) Techniques.GON_KICK_JAJANKEN_EPIC).chargeTicks() == 130, "charge = vrai temps du Jajanken (classique / ultime)");
        helper.assertTrue(!Techniques.GON_KICK_JAJANKEN.perform(gon, 1f), "sans cible, la technique ne part pas");
        helper.assertTrue(!KickJajanken.isActive(gon), "et rien ne démarre");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 260)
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
        // immobilisée : en plein milieu de la charge, la cible est figée, sans IA, et ne peut pas blesser le lanceur
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(KickJajanken.isHeld(target), "la cible est tenue");
            helper.assertTrue(target.isNoGravity() && target instanceof net.minecraft.world.entity.Mob m && m.isNoAi(), "plus d'IA ni de gravité");
            double y = target.getY();
            helper.runAfterDelay(3, () -> helper.assertTrue(Math.abs(target.getY() - y) < 1e-6, "figée tout en haut"));
            float g0 = gon.getHealth();
            gon.hurt(helper.getLevel().damageSources().mobAttack(target), 5f);
            helper.assertTrue(gon.getHealth() == g0, "la cible tenue ne peut pas attaquer");
        });
        helper.runAfterDelay(235, () -> {
            helper.assertTrue(!target.isAlive() || target.getHealth() < hp0 * 0.25f, "le poing final la frappe très fort");
            helper.assertTrue(!KickJajanken.isActive(gon), "la cinématique est terminée");
            helper.assertTrue(!target.isNoGravity(), "la gravité de la cible est rétablie");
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
