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

    /** Doctor Blythe : soigne dès la pose, et jamais l'adversaire qui se trouve devant Pitou. */
    @GameTest(template = "empty")
    public static void doctorBlytheHealsPitouNotTheEnemy(GameTestHelper helper) {
        Mob pitou = mob(helper, EntityType.VINDICATOR, 1, -90f);
        Mob enemy = mob(helper, EntityType.PILLAGER, 3, 90f);
        kit(pitou, NenType.SPECIALIST, "neferpitou");
        pitou.setHealth(pitou.getMaxHealth() * 0.5f);
        enemy.setHealth(enemy.getMaxHealth() * 0.5f);
        float p0 = pitou.getHealth(), e0 = enemy.getHealth();
        helper.assertTrue(Techniques.PITOU_DOCTOR_BLYTHE.perform(pitou, 1f), "La poupée se pose");
        helper.assertTrue(pitou.getHealth() > p0, "Pitou est soignée tout de suite");
        helper.assertTrue(enemy.getHealth() <= e0, "L'adversaire n'est pas soigné");
        com.evandouard.hxh.hatsu.LingeringNen.releaseDoll(pitou);
        helper.succeed();
    }
}
