package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHConfig;
import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.block.WaterDivinationBlock;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.nen.NenDefense;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.registry.ModBlocks;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests de l'aura, des modes Ten / Zetsu / Ren, de l'hexagone et de la divination.
 * Les modes sont testés sur des zombies : un mob doit pouvoir utiliser le Nen comme un joueur.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class NenTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private static Zombie nenZombie(GameTestHelper helper) {
        Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, POS);
        z.setNoGravity(true);
        NenModes.unlock(z);
        return z;
    }

    @GameTest(template = "empty")
    public static void hexagonAffinity(GameTestHelper helper) {
        NenType e = NenType.ENHANCER;
        helper.assertTrue(e.affinity(NenType.ENHANCER) == 1.0f, "Même type : 100 %");
        helper.assertTrue(Math.abs(e.affinity(NenType.TRANSMUTER) - 0.8f) < 1e-4, "Voisin : 80 %");
        helper.assertTrue(Math.abs(e.affinity(NenType.EMITTER) - 0.8f) < 1e-4, "Voisin : 80 %");
        helper.assertTrue(Math.abs(e.affinity(NenType.CONJURER) - 0.6f) < 1e-4, "À deux cases : 60 %");
        helper.assertTrue(Math.abs(e.affinity(NenType.MANIPULATOR) - 0.6f) < 1e-4, "À deux cases : 60 %");
        helper.assertTrue(Math.abs(e.affinity(NenType.SPECIALIST) - 0.4f) < 1e-4, "Opposé : 40 %");
        helper.assertTrue(Math.abs(NenType.CONJURER.affinity(NenType.MANIPULATOR) - 0.6f) < 1e-4,
                "Matérialisation → Manipulation : 60 %");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lockedNenRefusesModes(GameTestHelper helper) {
        Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, POS);
        helper.assertTrue(NenModes.trySetMode(z, NenMode.TEN) != null, "Sans Nen, le Ten doit être refusé");
        helper.assertTrue(HunterStats.get(z).mode() == NenMode.NONE, "Le mode ne doit pas changer");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void auraRegenerates(GameTestHelper helper) {
        Zombie z = nenZombie(helper);
        HunterData data = HunterStats.get(z);
        helper.assertTrue(data.aura() == data.auraMax(), "Aura pleine au déblocage");
        data.setAura(0);
        helper.runAfterDelay(41, () -> {
            double expected = 2 * HxHConfig.AURA_REGEN_PER_SECOND.get();
            helper.assertTrue(data.aura() >= expected * 0.9,
                    "Après 2 s, aura attendue ≈ " + expected + ", obtenue " + data.aura());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void zetsuRegeneratesFaster(GameTestHelper helper) {
        Zombie normal = nenZombie(helper);
        Zombie zetsu = nenZombie(helper);
        HunterStats.get(normal).setAura(0);
        HunterStats.get(zetsu).setAura(0);
        helper.assertTrue(NenModes.trySetMode(zetsu, NenMode.ZETSU) == null, "Zetsu refusé");
        helper.runAfterDelay(41, () -> {
            float a = HunterStats.get(normal).aura();
            float b = HunterStats.get(zetsu).aura();
            helper.assertTrue(b > a * 2, "Zetsu doit régénérer bien plus vite : normal " + a + ", zetsu " + b);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void renRunsOutAndExhausts(GameTestHelper helper) {
        Zombie z = nenZombie(helper);
        HunterData data = HunterStats.get(z);
        data.setAura(2);
        helper.assertTrue(NenModes.trySetMode(z, NenMode.REN) == null, "Ren refusé");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(data.mode() == NenMode.NONE, "À court d'aura, le Ren doit s'arrêter");
            helper.assertTrue(z.hasEffect(MobEffects.WEAKNESS) && z.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "L'épuisement doit donner faiblesse et lenteur");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void renGeneratesMoreAuraFromLevel50(GameTestHelper helper) {
        Zombie z = nenZombie(helper);
        HunterData data = HunterStats.get(z);
        data.setMasteryLevel(com.evandouard.hxh.data.Mastery.REN, 49);
        helper.assertTrue(NenModes.renGeneration(data, 1f) == 0f, "Avant le niveau 50, le Ren ne génère rien");
        data.setMasteryLevel(com.evandouard.hxh.data.Mastery.REN, 50);
        helper.assertTrue(NenModes.renGeneration(data, 1f) > 1f, "Au niveau 50, le Ren génère plus qu'il ne consomme");
        data.setMasteryLevel(com.evandouard.hxh.data.Mastery.REN, 100);
        helper.assertTrue(NenModes.renGeneration(data, 1f) > 2f, "Au niveau 100, la génération est plus forte encore");
        helper.assertTrue(NenModes.trySetMode(z, NenMode.REN) == null, "Ren refusé");
        data.setAura(data.auraMax() * 0.5f);
        float before = data.aura();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(data.mode() == NenMode.REN && data.aura() > before,
                    "Niveau 100 : l'aura doit augmenter en Ren (" + before + " -> " + data.aura() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void modesChangeDamage(GameTestHelper helper) {
        Zombie z = nenZombie(helper);
        float neutral = NenDefense.nenResistance(z);
        NenModes.trySetMode(z, NenMode.TEN);
        float ten = NenDefense.nenResistance(z);
        NenModes.trySetMode(z, NenMode.KEN);
        float ken = NenDefense.nenResistance(z);
        helper.assertTrue(NenDefense.outgoingFactor(z, false) > 1f, "Ken : un peu plus de dégâts infligés");
        NenModes.trySetMode(z, NenMode.ZETSU);
        float zetsu = NenDefense.nenResistance(z);
        helper.assertTrue(zetsu == 0f && neutral < ten && ten < ken,
                "Résistances attendues Zetsu 0 < Neutre < Ten < Ken : " + zetsu + " / " + neutral + " / " + ten + " / " + ken);
        NenModes.trySetMode(z, NenMode.REN);
        helper.assertTrue(NenDefense.outgoingFactor(z, false) > 1f, "Ren : plus de dégâts infligés");

        // En vrai : un zombie en Zetsu perd plus de vie qu'un zombie neutre face à la même attaque
        Zombie attacker = nenZombie(helper);
        Zombie calm = nenZombie(helper);
        Zombie weak = nenZombie(helper);
        NenModes.trySetMode(weak, NenMode.ZETSU);
        float c0 = calm.getHealth();
        float w0 = weak.getHealth();
        calm.hurt(helper.getLevel().damageSources().mobAttack(attacker), 4f);
        weak.hurt(helper.getLevel().damageSources().mobAttack(attacker), 4f);
        helper.assertTrue(w0 - weak.getHealth() > c0 - calm.getHealth(), "Le Zetsu doit rendre vulnérable");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void divinationRevealsType(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.WATER_DIVINATION.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        // Sans Nen : rien ne se passe
        helper.assertTrue(WaterDivinationBlock.divine(helper.getLevel(), abs, player) == null,
                "Sans Nen, la divination ne doit rien révéler");

        // Manipulateur : type révélé et la feuille tourne
        HunterData data = HunterStats.get(player);
        data.setNenType(NenType.MANIPULATOR);
        NenModes.unlock(player);
        Direction before = helper.getLevel().getBlockState(abs).getValue(HorizontalDirectionalBlock.FACING);
        helper.assertTrue(WaterDivinationBlock.divine(helper.getLevel(), abs, player) == NenType.MANIPULATOR,
                "La divination doit révéler Manipulation");
        helper.assertTrue(data.nenRevealed(), "Le type doit être marqué comme révélé");
        Direction after = helper.getLevel().getBlockState(abs).getValue(HorizontalDirectionalBlock.FACING);
        helper.assertTrue(after == before.getClockWise(), "La feuille doit avoir tourné");
        helper.succeed();
    }


    @GameTest(template = "empty")
    public static void costCollapsesBrutallyBeforeLevelFive(GameTestHelper helper) {
        double f0 = com.evandouard.hxh.nen.NenCost.factor(0), f5 = com.evandouard.hxh.nen.NenCost.factor(5),
                f10 = com.evandouard.hxh.nen.NenCost.factor(10), f20 = com.evandouard.hxh.nen.NenCost.factor(20);
        helper.assertTrue(f0 > f5 && f5 > f10 && f10 > f20 && f20 == 1.0, "Le surcoût ne fait que descendre jusqu'à ×1");
        helper.assertTrue(f0 - f5 > f5 - f10, "La baisse est bien plus forte entre 0 et 5 qu'entre 5 et 10 (" + f0 + ", " + f5 + ", " + f10 + ")");
        // Tenir le Ten ou l'In coûte beaucoup à 0, de moins en moins, et plus rien dès le niveau 5
        double d0 = com.evandouard.hxh.nen.NenCost.novicePostureDrain(0), d3 = com.evandouard.hxh.nen.NenCost.novicePostureDrain(3);
        helper.assertTrue(d0 > HxHConfig.AURA_REGEN_PER_SECOND.get(), "Niveau 0 : le Ten coûte plus que la régénération (" + d0 + ")");
        helper.assertTrue(d3 < d0 && d3 > 0, "Niveau 3 : coût en baisse");
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.novicePostureDrain(5) == 0, "Niveau 5 : posture gratuite");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void beginnersPayMoreAura(GameTestHelper helper) {
        double start = HxHConfig.BEGINNER_COST_MULTIPLIER.get();
        int until = HxHConfig.BEGINNER_COST_UNTIL.get();
        helper.assertTrue(Math.abs(com.evandouard.hxh.nen.NenCost.factor(0) - start) < 1e-6, "Maîtrise 0 : coût ×" + start);
        helper.assertTrue(Math.abs(com.evandouard.hxh.nen.NenCost.factor(until) - 1.0) < 1e-6, "Maîtrisé : coût normal");
        helper.assertTrue(com.evandouard.hxh.nen.NenCost.factor(until / 2) > 1.0
                && com.evandouard.hxh.nen.NenCost.factor(until / 2) < start, "Entre les deux : le surcoût diminue");
        // Un débutant épuise son Ren plus vite qu'un utilisateur confirmé
        Zombie rookie = nenZombie(helper);
        Zombie expert = nenZombie(helper);
        HunterData r = HunterStats.get(rookie), e = HunterStats.get(expert);
        e.setMasteryLevel(com.evandouard.hxh.data.Mastery.REN, until);
        NenModes.trySetMode(rookie, NenMode.REN);
        NenModes.trySetMode(expert, NenMode.REN);
        float ra = r.aura(), ea = e.aura();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(ra - r.aura() > (ea - e.aura()) * 1.5f,
                    "Ren débutant : " + (ra - r.aura()) + " contre " + (ea - e.aura()));
            helper.succeed();
        });
    }
}
