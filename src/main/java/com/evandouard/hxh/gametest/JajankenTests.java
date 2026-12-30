package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.combat.CombatAnimations;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.JajankenRock;
import com.evandouard.hxh.hatsu.JajankenScissors;
import com.evandouard.hxh.hatsu.NenTasks;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Jajanken : kit complet (une version sans retenue par main), début commun, Ciseaux en fil à travers l'adversaire. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class JajankenTests {
    private JajankenTests() {}

    /** La petite structure « empty » est entourée de barrières : on ouvre un couloir devant le lanceur. */
    private static void openCorridor(GameTestHelper helper) {
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-1, 1, -1), new BlockPos(30, 7, 5)))
            if (!helper.getBlockState(q).isAir())
                helper.getLevel().setBlock(helper.absolutePos(q), Blocks.AIR.defaultBlockState(), 2 | 16);
    }

    private static net.minecraft.world.entity.Mob gon(GameTestHelper helper, int x) {
        // vrai Gon (espace de noms hxh) : un mob vanille avec le kit d'un autre n'a droit qu'à une copie, sans ultime
        net.minecraft.world.entity.Mob z = helper.spawn(com.evandouard.hxh.registry.ModEntities.GON.get(), new BlockPos(x, 1, 1));
        z.setNoAi(true);
        z.setNoGravity(true);
        z.setYRot(-90f);
        z.setYHeadRot(-90f);
        z.setXRot(0f);
        HunterData d = HunterStats.get(z);
        d.setNenType(NenType.ENHANCER);
        NenModes.unlock(z);
        d.setNenRevealed(true);
        d.setNenLevel(100);
        d.setKit("gon");
        d.setAuraMax(600);
        d.setAura(600);
        return z;
    }

    @GameTest(template = "empty")
    public static void everyHandHasAnAllOutVersion(GameTestHelper helper) {
        var ids = HatsuKits.GON.techniques();
        for (String id : new String[]{"gon_rock", "gon_scissors", "gon_paper", "gon_rock_epic", "gon_scissors_epic", "gon_paper_epic"})
            helper.assertTrue(ids.contains(id), id + " est dans le kit de Gon");
        helper.assertTrue(!ids.contains("gon_rock_new") && !ids.contains("gon_rock_new_epic"), "l'ancien Rock et les « nouvelles » versions n'existent plus");
        helper.assertTrue(Techniques.GON_ROCK_EPIC.isUltimate() && Techniques.GON_SCISSORS_EPIC.isUltimate() && Techniques.GON_PAPER_EPIC.isUltimate(),
                "les trois « sans retenue » sont ultimes");
        helper.assertTrue(!Techniques.GON_SCISSORS.isUltimate() && !Techniques.GON_PAPER.isUltimate() && !Techniques.GON_ROCK.isUltimate(), "les normales non");
        helper.succeed();
    }

    /** Papier sans retenue : plus de charge minimale, on peut la lancer aussitôt. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void paperAllOutNeedsNoMinimumCharge(GameTestHelper helper) {
        var gon = gon(helper, 0);
        Zombie target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 1, 1));
        target.setNoGravity(true);
        HunterData d = HunterStats.get(gon);
        d.setSelected(Hatsu.techniqueIds(d).indexOf("gon_paper_epic"));
        float hp = target.getHealth();
        String r_1 = Hatsu.cast(gon);
        helper.assertTrue(r_1 == null, "le Papier sans retenue démarre" + " (refus : " + r_1 + ")");
        Hatsu.releaseCast(gon); // relâchée aussitôt
        helper.assertTrue(d.readyAt("gon_paper_epic") > helper.getLevel().getGameTime(), "recharge lancée : la technique est partie");
        helper.succeedWhen(() -> helper.assertTrue(target.getHealth() < hp || !helper.getLevel().getEntitiesOfClass(
                com.evandouard.hxh.hatsu.NenProjectile.class, gon.getBoundingBox().inflate(10)).isEmpty(), "la boule est partie"));
    }

    /** Début commun : la même pose de garde pour toutes les mains. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyJajankenStartsWithTheSameStance(GameTestHelper helper) {
        for (String id : new String[]{"gon_rock", "gon_scissors", "gon_paper"}) {
            var gon = gon(helper, 0);
            HunterData d = HunterStats.get(gon);
            d.setSelected(Hatsu.techniqueIds(d).indexOf(id));
            String refus = Hatsu.cast(gon);
            helper.assertTrue(refus == null, id + " démarre (refus : " + refus + ", aura " + d.aura() + ", niveau " + d.nenLevel() + ")");
            helper.assertTrue(CombatAnimations.last(gon) == CombatAnim.JAJANKEN_READY, id + " : même pose de garde, trouvé " + CombatAnimations.last(gon));
            Hatsu.releaseCast(gon);
            NenTasks.flushForTests();
            gon.discard();
        }
        for (String id : new String[]{"gon_rock_epic", "gon_scissors_epic", "gon_paper_epic"}) {
            var gon = gon(helper, 0);
            HunterData d = HunterStats.get(gon);
            d.setSelected(Hatsu.techniqueIds(d).indexOf(id));
            String refus = Hatsu.cast(gon);
            helper.assertTrue(refus == null, id + " démarre (refus : " + refus + ", aura " + d.aura() + ", niveau " + d.nenLevel() + ")");
            helper.assertTrue(CombatAnimations.last(gon) == CombatAnim.JAJANKEN_READY_EPIC, id + " : même pose de garde ultime, trouvé " + CombatAnimations.last(gon));
            Hatsu.releaseCast(gon);
            NenTasks.flushForTests();
            gon.discard();
        }
        helper.succeed();
    }

    /** Ciseaux : Gon file en avant à travers ses adversaires et les tranche tous, sans casser le décor. */
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void scissorsDashesThroughEveryoneInFront(GameTestHelper helper) {
        openCorridor(helper);
        var gon = gon(helper, 0);
        Zombie a = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2, 1, 1));
        Zombie b = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 1, 1));
        a.setNoGravity(true);
        b.setNoGravity(true);
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
        HunterData d = HunterStats.get(gon);
        d.setSelected(Hatsu.techniqueIds(d).indexOf("gon_scissors"));
        float hpA = a.getHealth(), hpB = b.getHealth();
        double x0 = gon.getX();
        String r_2 = Hatsu.cast(gon);
        helper.assertTrue(r_2 == null, "Ciseaux démarre (charge)" + " (refus : " + r_2 + ")");
        helper.assertTrue(JajankenRock.isHolding(gon), "en garde, comme Pierre");
        helper.runAfterDelay(20, () -> Hatsu.releaseCast(gon));
        helper.succeedWhen(() -> {
            helper.assertTrue(a.getHealth() < hpA && b.getHealth() < hpB, "les deux adversaires sur le trajet sont tranchés");
            helper.assertTrue(gon.getX() > x0 + 3.5, "Gon a traversé : il est passé derrière (" + (gon.getX() - x0) + " blocs)");
            helper.assertTrue(helper.getBlockState(new BlockPos(5, 2, 3)).is(Blocks.STONE), "la version normale ne détruit rien");
        });
    }

    @GameTest(template = "empty")
    public static void scissorsDashDistanceGrowsWithChargeAndAllOutGoesFarther(GameTestHelper helper) {
        helper.assertTrue(JajankenScissors.distance(false, 1f) > JajankenScissors.distance(false, 0f), "plus de charge, plus loin");
        helper.assertTrue(JajankenScissors.distance(true, 0f) > JajankenScissors.distance(false, 1f), "sans retenue : plus loin que la normale pleine");
        helper.succeed();
    }

    /** Ciseaux sans retenue : l'entaille détruit les blocs sur le trajet. */
    @GameTest(template = "empty", timeoutTicks = 260)
    public static void scissorsAllOutCutsTheScenery(GameTestHelper helper) {
        openCorridor(helper);
        var gon = gon(helper, 0);
        BlockPos wall = new BlockPos(4, 1, 1);
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(wall.above(), Blocks.STONE);
        HunterData d = HunterStats.get(gon);
        d.setSelected(Hatsu.techniqueIds(d).indexOf("gon_scissors_epic"));
        String r_3 = Hatsu.cast(gon);
        helper.assertTrue(r_3 == null, "Ciseaux sans retenue démarre" + " (refus : " + r_3 + ")");
        helper.runAfterDelay(30, () -> Hatsu.releaseCast(gon));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(wall).isAir() && helper.getBlockState(wall.above()).isAir(), "le mur sur le trajet est détruit");
            helper.assertTrue(gon.getX() > helper.absoluteVec(new net.minecraft.world.phys.Vec3(5, 1, 1)).x, "Gon est passé de l'autre côté du mur");
        });
    }

    /** Le fil suit le regard, y compris vers le haut. */
    @GameTest(template = "empty", timeoutTicks = 160)
    public static void scissorsDashFollowsTheLookUpwards(GameTestHelper helper) {
        openCorridor(helper);
        var gon = gon(helper, 0);
        gon.setXRot(-35f); // regarde en l'air
        HunterData d = HunterStats.get(gon);
        d.setSelected(Hatsu.techniqueIds(d).indexOf("gon_scissors"));
        double y0 = gon.getY();
        helper.assertTrue(Hatsu.cast(gon) == null, "Ciseaux démarre");
        helper.runAfterDelay(20, () -> Hatsu.releaseCast(gon));
        helper.succeedWhen(() -> helper.assertTrue(gon.getY() > y0 + 1.5, "Gon est monté en suivant le regard (" + (gon.getY() - y0) + ")"));
    }

    /** Un mob qui recule en combat ne dépasse pas la vitesse d'un joueur qui recule ; aller vers la cible reste libre. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void mobBackwardSpeedIsCapped(GameTestHelper helper) {
        for (int x = 0; x <= 2; x++) for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); // un sol
        Zombie mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(0, 1, 1));
        Zombie target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(2, 1, 1));
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(mob.onGround(), "au sol");
            Vec3 to = target.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
            mob.setDeltaMovement(to.scale(-0.8)); // recule à fond
            com.evandouard.hxh.nen.NenMobAI.limitSideAndBackSpeed(mob, target);
            double back = -mob.getDeltaMovement().dot(to);
            helper.assertTrue(back < 0.4, "le recul est plafonné (" + back + ")");
            mob.setDeltaMovement(to.scale(0.5)); // avance : libre
            com.evandouard.hxh.nen.NenMobAI.limitSideAndBackSpeed(mob, target);
            helper.assertTrue(mob.getDeltaMovement().dot(to) > 0.49, "l'avance n'est pas freinée");
            helper.succeed();
        });
    }
}
