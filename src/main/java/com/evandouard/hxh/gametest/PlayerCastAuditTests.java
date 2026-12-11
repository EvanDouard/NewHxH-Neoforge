package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.HatsuKit;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.KitBars;
import com.evandouard.hxh.hatsu.NenTasks;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Chemin réel d'un joueur : chaque technique de chaque personnage est lancée par un joueur (factice) via
 * {@link Hatsu#cast}, exactement comme la touche de technique, sur une cible placée devant lui. Rien ne doit planter, et
 * aucun refus ne doit venir du chemin joueur lui-même (Nen non appris, aura, recharge…) : seuls les refus d'état propres
 * à la technique (préalable manquant, tir raté) sont admis. Une ligne {@code PLAYERCAST kit/technique : résultat} par
 * technique va dans le journal.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class PlayerCastAuditTests {
    private static final String TAG = "hxh_playercast";
    /** Refus admis : jauge déjà pleine (Taser), tir raté, préalable propre à la technique (Chain Jail avant Jugement…), Copie sans rien à copier. */
    private static final List<String> ALLOWED = List.of("message.hxh.hatsu_missed", "message.hxh.needs_", "message.hxh.ging_",
            "message.hxh.judgment", "message.hxh.copy_no_ultimate", "message.hxh.pitou_no_hatsu", "message.hxh.electricity_full");

    @GameTest(template = "empty", timeoutTicks = 400, batch = "audit_techniques_joueur")
    public static void everyTechniqueCastsThroughTheRealPlayerPath(GameTestHelper helper) {
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-1, 1, -1), new BlockPos(9, 7, 5)))
            if (helper.getBlockState(q).is(net.minecraft.world.level.block.Blocks.BARRIER))
                helper.getLevel().setBlock(helper.absolutePos(q), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        var player = helper.makeMockServerPlayerInLevel();
        var at = helper.absoluteVec(new Vec3(1.5, 2, 2.5));
        player.moveTo(at.x, at.y, at.z, -90f, 0f); // regarde vers +X
        player.setNoGravity(true);
        List<String> failures = new ArrayList<>();
        int total = 0;
        for (HatsuKit kit : HatsuKits.playable()) {
            var d = HunterStats.get(player);
            d.setNenType(kit.type());
            NenModes.unlock(player);
            d.setNenRevealed(true);
            d.setNenLevel(100);
            d.setKit(kit.id());
            for (String id : kit.techniques()) {
                var t = com.evandouard.hxh.hatsu.Techniques.get(id);
                if (t == null || !t.implemented()) continue;
                total++;
                // place nette
                AABB zone = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(40);
                for (Entity e : helper.getLevel().getEntities((Entity) null, zone, e -> e.getTags().contains(TAG))) e.discard();
                var target = helper.spawnWithNoFreeWill(EntityType.PILLAGER, new BlockPos(4, 2, 2));
                target.setNoGravity(true);
                target.addTag(TAG);
                var result = "?";
                try {
                    if (d.auraMax() < 400) d.setAuraMax(400); // les plus grosses techniques (Kick & Jajanken : 1 400 affichés) dépassent l'aura de base
                    d.setAura(d.auraMax());
                    for (var bar : KitBars.of(kit.id())) d.setKitValue(bar.key(), bar.max());
                    d.setReadyAt(id, 0);
                    player.setHealth(player.getMaxHealth());
                    if (!Hatsu.select(player, id)) {
                        failures.add(kit.id() + "/" + id + " : introuvable dans le menu du joueur");
                        continue;
                    }
                    String refusal = Hatsu.cast(player);
                    Hatsu.releaseCast(player);
                    NenTasks.flushForTests();
                    com.evandouard.hxh.hatsu.KiteSlots.reset(player); // Crazy Slot laisse un tirage en cours : on le vide pour la technique suivante
                    result = refusal == null ? "lancée" : refusal;
                    if (refusal != null && ALLOWED.stream().noneMatch(refusal::startsWith))
                        failures.add(kit.id() + "/" + id + " : refus inattendu " + refusal);
                } catch (RuntimeException ex) {
                    result = "EXCEPTION " + ex;
                    failures.add(kit.id() + "/" + id + " : exception " + ex);
                }
                HxHMod.LOGGER.info("PLAYERCAST {}/{} : {}", kit.id(), id, result);
            }
        }
        helper.assertTrue(failures.isEmpty(), total + " techniques par le chemin joueur, problèmes : " + String.join(" ; ", failures));
        helper.succeed();
    }
}
