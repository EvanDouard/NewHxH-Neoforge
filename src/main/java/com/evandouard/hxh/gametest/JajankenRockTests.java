package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHGameRules;
import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.JajankenRock;
import com.evandouard.hxh.hatsu.Techniques;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Jajanken : Pierre (nouvelle version) : charge, dégâts, portée de 2 blocs, destruction de l'ultime seule. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class JajankenRockTests {
    private JajankenRockTests() {}

    private static JajankenRock.Tech classic() {
        return (JajankenRock.Tech) Techniques.GON_ROCK_NEW;
    }

    private static JajankenRock.Tech epic() {
        return (JajankenRock.Tech) Techniques.GON_ROCK_NEW_EPIC;
    }

    @GameTest(template = "empty")
    public static void newJajankenRockExistsInTwoVersionsAndTheUltimateChargesLonger(GameTestHelper helper) {
        helper.assertTrue(HatsuKits.GON.techniques().contains(Techniques.GON_ROCK_NEW.id()), "la nouvelle Pierre est dans le kit de Gon");
        helper.assertTrue(HatsuKits.GON.techniques().contains(Techniques.GON_ROCK_NEW_EPIC.id()), "la version ultime aussi");
        helper.assertTrue(!classic().isEpic() && epic().isEpic(), "classique / ultime");
        helper.assertTrue(epic().chargeTicks() > classic().chargeTicks(), "l'ultime charge plus longtemps");
        helper.assertTrue(JajankenRock.REACH == 2.0, "le poing frappe à 2 blocs");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jajankenRockHitsHarderWhenChargedLonger(GameTestHelper helper) {
        helper.assertTrue(JajankenRock.damage(classic(), 1f) > JajankenRock.damage(classic(), 0.5f)
                && JajankenRock.damage(classic(), 0.5f) > JajankenRock.damage(classic(), 0f), "plus la charge est longue, plus c'est fort");
        helper.assertTrue(JajankenRock.damage(epic(), 1f) > JajankenRock.damage(classic(), 1f), "l'ultime frappe plus fort");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jajankenRockPunchReachesTwoBlocksOnly(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk near = helper.spawn(EntityType.HUSK, 4, 1, 3);
        Husk far = helper.spawn(EntityType.HUSK, 1, 1, 6);
        float nearHp = near.getHealth(), farHp = far.getHealth();
        JajankenRock.strike(gon, classic(), 1f, 1f);
        helper.assertTrue(near.getHealth() < nearHp, "l'ennemi à 2 blocs est touché");
        helper.assertTrue(far.getHealth() == farHp, "celui qui est loin ne l'est pas");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jajankenRockMainTargetTakesFullDamageAndOthersHalf(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk main = helper.spawn(EntityType.HUSK, 4, 1, 3);
        Husk behind = helper.spawn(EntityType.HUSK, 4, 1, 3);
        main.setNoAi(true);
        behind.setNoAi(true);
        main.setPos(main.getX(), main.getY(), main.getZ() - 0.4);
        float m0 = main.getHealth(), b0 = behind.getHealth();
        JajankenRock.strike(gon, classic(), 1f, 1f);
        float lostMain = m0 - main.getHealth(), lostOther = b0 - behind.getHealth();
        helper.assertTrue(lostMain > 0 && lostOther > 0, "les deux sont touchés (" + lostMain + " / " + lostOther + ")");
        helper.assertTrue(lostOther < lostMain - 1f, "la cible secondaire prend nettement moins (" + lostOther + " contre " + lostMain + ")");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void jajankenRockPunchToleratesAStepInHeight(GameTestHelper helper) {
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk up = helper.spawn(EntityType.HUSK, 4, 2, 3);
        up.setNoAi(true);
        up.setNoGravity(true);
        float hp = up.getHealth();
        JajankenRock.strike(gon, classic(), 1f, 1f);
        helper.assertTrue(up.getHealth() < hp, "une cible un peu plus haute (marche, pente) est quand même touchée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chargingJajankenRockSlowsButDoesNotFreeze(GameTestHelper helper) {
        var holder = helper.spawn(EntityType.HUSK, 2, 1, 2);
        holder.setNoAi(true);
        double base = holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        classic().perform(holder, 1f);
        helper.runAfterDelay(2, () -> {
            double now = holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(now > 0.01 * base && now < base * 0.35, "marche lente : " + now + " pour une base de " + base);
            helper.assertTrue(holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) < 0.01, "pas de saut");
            JajankenRock.interrupt(holder);
            helper.assertTrue(Math.abs(holder.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - base) < 1e-6,
                    "la vitesse revient à la normale");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void chargingJajankenRockLowersProtection(GameTestHelper helper) {
        // des husks : un zombie brûle au soleil, et les dégâts de feu interrompent la charge au hasard
        var holder = helper.spawn(EntityType.HUSK, 2, 1, 2);
        var other = helper.spawn(EntityType.HUSK, 6, 1, 2);
        classic().perform(holder, 1f);
        helper.assertTrue(JajankenRock.isHolding(holder), "la charge démarre");
        // un mob relâche seul à 80 % de la charge (12 ticks) : on mesure bien avant (marge si le serveur de test prend du retard)
        helper.runAfterDelay(6, () -> {
            helper.assertTrue(JajankenRock.isHolding(holder) && JajankenRock.retreat(holder) >= 0.15f, "l'aura quitte le corps");
            float h0 = holder.getHealth(), o0 = other.getHealth();
            var src = helper.getLevel().damageSources().generic();
            holder.hurt(src, 10f);
            other.hurt(src, 10f);
            helper.assertTrue(h0 - holder.getHealth() > o0 - other.getHealth() + 0.5f,
                    "sans aura, les coups font plus mal (" + (h0 - holder.getHealth()) + " contre " + (o0 - other.getHealth()) + ")");
            helper.succeed();
        });
    }

    /** Mur de pierre devant le lanceur (3 à 9 blocs), sur toute la hauteur de la zone. */
    private static void wall(GameTestHelper helper, int from, int to) {
        for (int x = 0; x <= 8; x++) for (int y = 1; y <= 4; y++) for (int z = from; z <= to; z++)
            helper.setBlock(x, y, z, Blocks.STONE);
    }

    private static int air(GameTestHelper helper, int from, int to) {
        int n = 0;
        for (int x = 0; x <= 8; x++) for (int y = 1; y <= 4; y++) for (int z = from; z <= to; z++)
            if (helper.getBlockState(new BlockPos(x, y, z)).isAir()) n++;
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ultimateJajankenRockDigsWithOrWithoutAnEnemyAndClassicDoesNot(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        wall(helper, 5, 8);
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        // classique : aucun bloc ne casse
        JajankenRock.strike(gon, classic(), 1f, 1f);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(air(helper, 5, 8) == 0, "la version classique ne détruit rien");
            // ultime sans ennemi devant : le coin se creuse quand même
            JajankenRock.strike(gon, epic(), 1f, 1f);
            helper.runAfterDelay(40, () -> {
                int dug = air(helper, 5, 8);
                helper.assertTrue(dug > 20, "l'ultime creuse même sans ennemi (" + dug + " blocs)");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ultimateJajankenRockDigsTheSameWithAnEnemy(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        wall(helper, 5, 8);
        Zombie gon = helper.spawn(EntityType.ZOMBIE, 4, 1, 1);
        Husk enemy = helper.spawn(EntityType.HUSK, 4, 1, 3);
        float hp = enemy.getHealth();
        JajankenRock.strike(gon, epic(), 1f, 1f);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(enemy.getHealth() < hp || !enemy.isAlive(), "l'ennemi est touché");
            int dug = air(helper, 5, 8);
            helper.assertTrue(dug > 20, "le creusement derrière l'ennemi a lieu (" + dug + " blocs)");
            helper.succeed();
        });
    }
}
