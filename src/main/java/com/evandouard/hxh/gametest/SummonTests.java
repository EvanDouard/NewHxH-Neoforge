package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Netero;
import com.evandouard.hxh.hatsu.Specials;
import com.evandouard.hxh.summon.NenSummonEntity;
import com.evandouard.hxh.summon.NenSummons;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Invocations en modèle GeckoLib : Kannon, Pot-Clean, Terpsichora, Docteur Blythe. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class SummonTests {

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void kannonRisesBehindNeteroThenLeaves(GameTestHelper helper) {
        Zombie netero = CharacterKitTests.husk(helper, 2);
        netero.yBodyRot = -90f;
        Netero.kannon(helper.getLevel(), netero, 9f, 0xF0FFFFFF, 20, "strike");
        NenSummonEntity k = NenSummons.find(helper.getLevel(), NenSummons.KANNON, netero);
        helper.assertTrue(k != null, "Kannon apparaît");
        helper.assertTrue(Math.abs(k.scale() - 9f / 4f) < 0.01f, "9 blocs de haut");
        // Netero regarde vers +X : la statue est derrière lui (X plus petit)
        helper.assertTrue(k.getX() < netero.getX() - 1.5, "Derrière Netero : " + (k.getX() - netero.getX()));
        // un second appel remplace la statue au lieu d'en empiler deux
        Netero.kannon(helper.getLevel(), netero, 12f, 0xF0FFFFFF, 20, "zero");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(NenSummonEntity.class, netero.getBoundingBox().inflate(16)).size() == 1,
                "Une seule statue");
        helper.runAfterDelay(25, () -> helper.succeedWhen(() -> helper.assertTrue(
                NenSummons.find(helper.getLevel(), NenSummons.KANNON, netero) == null, "Elle disparaît à la fin")));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void potCleanFloatsOverTheDebtorAndShowsTheDebt(GameTestHelper helper) {
        Zombie knuckle = CharacterKitTests.husk(helper, 0);
        Zombie debtor = CharacterKitTests.husk(helper, 2);
        HunterData d = CharacterKitTests.hunter(knuckle, NenType.CONJURER, "knuckle");
        helper.assertTrue(Specials.KNUCKLE_POT_CLEAN.perform(knuckle, 1f), "Pot-Clean s'attache");
        NenSummonEntity pc = NenSummons.find(helper.getLevel(), NenSummons.POT_CLEAN, debtor);
        helper.assertTrue(pc != null, "Pot-Clean apparaît au-dessus de la cible");
        helper.assertTrue(pc.getY() > debtor.getY() + debtor.getBbHeight(), "Au-dessus de sa tête");
        com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(knuckle, debtor, 12f);
        helper.assertTrue("6".equals(pc.label()), "La pancarte affiche la dette (6) : " + pc.label());
        helper.assertTrue(NenSummons.find(helper.getLevel(), NenSummons.POT_CLEAN, debtor) == pc, "Toujours le même Pot-Clean");
        Specials.KNUCKLE_CANCEL.perform(knuckle, 1f);
        helper.assertTrue(NenSummons.find(helper.getLevel(), NenSummons.POT_CLEAN, debtor) == null, "Annuler le retire");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pitouSummonsTheDollAndThePuppet(GameTestHelper helper) {
        Zombie pitou = CharacterKitTests.husk(helper, 0);
        pitou.yBodyRot = -90f;
        Zombie patient = CharacterKitTests.husk(helper, 2);
        NenFx.doll(pitou, patient, 100);
        NenSummonEntity doll = NenSummons.find(helper.getLevel(), NenSummons.DOCTOR_BLYTHE, patient);
        helper.assertTrue(doll != null && doll.getY() > patient.getY() + patient.getBbHeight(), "Docteur Blythe au-dessus du patient");
        NenFx.puppetStrings(pitou, NenFx.SPECIALIST, 100);
        NenSummonEntity puppet = NenSummons.find(helper.getLevel(), NenSummons.TERPSICHORA, pitou);
        helper.assertTrue(puppet != null && puppet.getX() < pitou.getX(), "Terpsichora derrière Pitou");
        // quand ses effets prennent fin (poupée relâchée), ses invocations s'en vont
        NenFx.clear(pitou);
        helper.assertTrue(NenSummons.find(helper.getLevel(), NenSummons.DOCTOR_BLYTHE, patient) == null
                && NenSummons.find(helper.getLevel(), NenSummons.TERPSICHORA, pitou) == null, "Tout disparaît avec Pitou");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void zenoDragonFliesToTheTarget(GameTestHelper helper) {
        // la structure « empty » a des murs barrière : le dragon, qui se pose 8 blocs plus loin, y serait repoussé
        for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(new net.minecraft.core.BlockPos(-1, 1, -1), new net.minecraft.core.BlockPos(14, 7, 5)))
            if (helper.getBlockState(q).is(net.minecraft.world.level.block.Blocks.BARRIER))
                helper.getLevel().setBlock(helper.absolutePos(q), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        Zombie zeno = CharacterKitTests.husk(helper, 0);
        net.minecraft.world.phys.Vec3 end = zeno.position().add(8, 1, 0);
        NenFx.sprite(helper.getLevel(), NenFx.Sprite.DRAGON, zeno, end, 2.6f, NenFx.GOLD, 16);
        NenSummonEntity d = helper.getLevel().getEntitiesOfClass(NenSummonEntity.class, zeno.getBoundingBox().inflate(12),
                s -> s.model().equals(NenSummons.DRAGON)).stream()
                .min(java.util.Comparator.comparingDouble(s -> s.distanceToSqr(zeno))).orElse(null); // le sien, pas celui d'un test voisin
        helper.assertTrue(d != null, "Le dragon apparaît");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(d.position().distanceTo(end) < 1.0, "Il est arrivé sur la cible : " + d.position().distanceTo(end));
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void creaturesReplaceTheirImages(GameTestHelper helper) {
        var level = helper.getLevel();
        Zombie biscuit = CharacterKitTests.husk(helper, 0);
        biscuit.yBodyRot = -90f;
        Zombie victim = CharacterKitTests.husk(helper, 3);
        // Cookie se tient à droite de Biscuit
        NenFx.sprite(level, NenFx.Sprite.COOKIE, biscuit, biscuit.position(), 1.3f, 0xFFFFB6D9, 80);
        NenSummonEntity cookie = NenSummons.find(level, NenSummons.COOKIE, biscuit);
        helper.assertTrue(cookie != null, "Cookie apparaît");
        double side = Math.hypot(cookie.getX() - biscuit.getX(), cookie.getZ() - biscuit.getZ());
        helper.assertTrue(side > 0.8 && side < 1.4, "À côté de Biscuit : " + side);
        // la bombe de Genthru affiche les secondes restantes
        NenFx.sprite(level, NenFx.Sprite.BOMB, victim, victim.position(), 1.5f, 0xFFFF7A3A, 60);
        NenSummonEntity bomb = NenSummons.find(level, NenSummons.BOMB, victim);
        helper.assertTrue(bomb != null && bomb.getY() > victim.getY() + victim.getBbHeight(), "Bombe au-dessus de la cible");
        // un démon de Razor posé au sol sous le point de l'image
        net.minecraft.world.phys.Vec3 at = biscuit.position().add(0, 1.2, 4);
        NenFx.sprite(level, NenFx.Sprite.DEMON, null, at, 2.2f, 0xFFB03A3A, 40);
        NenSummonEntity demon = level.getEntitiesOfClass(NenSummonEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(3),
                s -> s.model().equals(NenSummons.DEMON)).stream().findFirst().orElse(null);
        helper.assertTrue(demon != null && Math.abs(demon.getY() - (at.y - 1.2)) < 0.1, "Démon posé au sol");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue("3".equals(bomb.label()), "Compte à rebours : " + bomb.label());
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void kiteModelsHaveTheirAnimationsAndTextures(GameTestHelper helper) throws java.io.IOException {
        var cl = SummonTests.class.getClassLoader();
        for (String m : com.evandouard.hxh.item.KiteWeaponItem.NAMES) {
            m = "kw_" + m;
            String id = "summon_" + m;
            for (String path : new String[]{"geo/entity/npc/" + id + ".geo.json", "animations/entity/npc/" + id + ".animation.json",
                    "textures/entity/npc_geo/" + id + ".png"})
                helper.assertTrue(cl.getResource("assets/hxh/" + path) != null, "Ressource manquante : " + path);
            String anims = new String(cl.getResourceAsStream("assets/hxh/animations/entity/npc/" + id + ".animation.json").readAllBytes());
            for (String a : new String[]{"appear", "idle", "attack"}) helper.assertTrue(anims.contains("\"animation.hxh." + id + "." + a + "\"")
                    || anims.contains("\"" + a + "\""), m + " : animation " + a);
        }
        String clown = new String(cl.getResourceAsStream("assets/hxh/animations/entity/npc/summon_clown.animation.json").readAllBytes());
        for (int n = 1; n <= 10; n++) helper.assertTrue(clown.contains("roll_" + n), "Clown : animation roll_" + n);
        for (String a : new String[]{"appear", "idle"}) helper.assertTrue(clown.contains(a), "Clown : " + a);
        helper.succeed();
    }

    private static net.minecraft.server.level.ServerPlayer nenPlayer(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var data = com.evandouard.hxh.stats.HunterStats.get(player);
        data.setNenType(com.evandouard.hxh.data.NenType.CONJURER);
        com.evandouard.hxh.nen.NenModes.unlock(player);
        data.setNenRevealed(true);
        data.setNenLevel(100);
        data.setKit("kite");
        data.setAura(data.auraMax());
        return player;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void kiteWeaponIsAnItemInHandAndReplacesWhatWasThere(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var inv = player.getInventory();
        int slot = inv.selected;
        inv.setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 7); // bouclier : inoffensif pour les tests voisins
        helper.assertTrue(inv.getItem(slot).getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem k && k.index() == 7, "L'arme est l'objet tenu en main");
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 4);
        helper.assertTrue(inv.getItem(slot).getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem k && k.index() == 4, "Une autre arme remplace la première");
        int copies = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem) copies++;
        helper.assertTrue(copies == 1, "Une seule arme dans l'inventaire (" + copies + ")");
        com.evandouard.hxh.hatsu.KiteSlots.reset(player);
        helper.assertTrue(inv.getItem(slot).is(net.minecraft.world.item.Items.DIAMOND), "Ce qu'on tenait revient quand l'arme s'en va");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void kiteWeaponStaysForItsAttackThenGivesBackTheOldItem(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var inv = player.getInventory();
        int slot = inv.selected;
        inv.setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 7);
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.fire(player), "On se sert de l'arme");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "L'arme est consommée");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.releasing(player), "Le geste d'attaque est en cours");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.locked(player), "Toujours verrouillé pendant le geste");
        helper.assertTrue(inv.getItem(slot).getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem, "L'objet reste en main le temps du geste");
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(inv.getItem(slot).is(net.minecraft.world.item.Items.DIAMOND), "Puis l'objet d'avant revient");
            helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.locked(player), "Kite est libre de nouveau");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void kiteWeaponCanBeUsedWithTheUseAction(GameTestHelper helper) {
        var player = nenPlayer(helper);
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 7);
        String refusal = com.evandouard.hxh.hatsu.KiteSlots.use(player); // clic droit ou coup sur un mob : même chemin que la touche de technique
        helper.assertTrue(refusal == null || "message.hxh.hatsu_missed".equals(refusal), "L'usage lance la technique : " + refusal);
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "Arme consommée");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.releasing(player), "Geste d'attaque en cours");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.use(player) != null, "Pas de deuxième usage pendant le geste");
        com.evandouard.hxh.hatsu.KiteSlots.reset(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void kiteMeleeWeaponsAreTheCloseOnes(GameTestHelper helper) {
        for (int n : new int[]{0, 1, 2, 4, 6, 7, 8}) helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.melee(n), "Arme " + (n + 1) + " : corps à corps");
        for (int n : new int[]{3, 5, 9}) helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.melee(n), "Arme " + (n + 1) + " : à distance");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteClownAppearsDuringTheRoulette(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.KITE_CRAZY_SLOTS.perform(player, 1f), "La roulette se lance");
        NenSummonEntity clown = NenSummons.find(helper.getLevel(), NenSummons.CLOWN, player);
        helper.assertTrue(clown != null, "Le clown apparaît");
        helper.assertTrue(clown.anchor() == NenSummonEntity.Anchor.SHOW, "Placé devant Kite, face à lui");
        helper.assertTrue(clown.life() >= com.evandouard.hxh.hatsu.KiteSlots.SPIN_TICKS, "Il reste pendant tout le tirage");
        com.evandouard.hxh.hatsu.KiteSlots.reset(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void kiteWeaponCannotBeDropped(GameTestHelper helper) {
        var player = nenPlayer(helper);
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 1);
        net.minecraft.world.item.ItemStack w = player.getInventory().getItem(player.getInventory().selected).copy();
        helper.assertTrue(w.getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem, "L'arme est en main");
        player.drop(w, false);
        var items = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(8),
                e -> e.getItem().getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem);
        helper.assertTrue(items.isEmpty(), "Aucune arme jetée dans le monde : " + items.size());
        com.evandouard.hxh.hatsu.KiteSlots.reset(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 30)
    public static void kiteShellAndBulletAreRealProjectiles(GameTestHelper helper) {
        var player = nenPlayer(helper);
        var from = player.getEyePosition().add(0, 5, 0);
        var shell = com.evandouard.hxh.hatsu.NenProjectile.shoot(player, com.evandouard.hxh.hatsu.NenProjectile.SHELL, from,
                new net.minecraft.world.phys.Vec3(0, 1, 0), 18f, 0xFFFF8A2A);
        var bullet = com.evandouard.hxh.hatsu.NenProjectile.shoot(player, com.evandouard.hxh.hatsu.NenProjectile.BULLET, from,
                new net.minecraft.world.phys.Vec3(0, 1, 0), 9f, 0xFFFFF1B0);
        helper.assertTrue(shell.kind() == com.evandouard.hxh.hatsu.NenProjectile.SHELL && !shell.isRemoved(), "L'obus est lancé");
        helper.assertTrue(bullet.kind() == com.evandouard.hxh.hatsu.NenProjectile.BULLET && !bullet.isRemoved(), "La balle est lancée");
        shell.discard();
        bullet.discard();
        helper.succeed();
    }
}
