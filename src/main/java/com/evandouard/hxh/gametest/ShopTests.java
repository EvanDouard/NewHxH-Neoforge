package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.quest.QuestData;
import com.evandouard.hxh.quest.QuestManager;
import com.evandouard.hxh.shop.Shop;
import com.evandouard.hxh.shop.ShopRegistry;
import com.evandouard.hxh.shop.Shops;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Marchands : achat avec les Jenny, refus sans assez de Jenny, rachat des objets. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class ShopTests {

    private static Shop towerShop(GameTestHelper helper) {
        Shop shop = ShopRegistry.forNpc("merchant");
        helper.assertTrue(shop != null, "La boutique du marchand de la Tour est chargée");
        return shop;
    }

    @GameTest(template = "empty")
    public static void achievementsAreGrantedFromPlayerState(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(player.server.getAdvancements().get(com.evandouard.hxh.HxHMod.id("root")) != null, "Les succès sont chargés depuis le datapack");
        helper.assertFalse(com.evandouard.hxh.achievement.Achievements.has(player, "hunter_license"), "Pas de licence au départ");
        QuestManager.data(player).setHunter(true);
        com.evandouard.hxh.stats.HunterStats.get(player).setNenUnlocked(true);
        QuestManager.data(player).setArenaFloor(120);
        com.evandouard.hxh.achievement.Achievements.check(player);
        for (String id : new String[]{"hunter_license", "nen_awakened", "tower_floor_50", "tower_floor_100"})
            helper.assertTrue(com.evandouard.hxh.achievement.Achievements.has(player, id), "Succès accordé : " + id);
        helper.assertFalse(com.evandouard.hxh.achievement.Achievements.has(player, "tower_floor_200"), "Étage 200 pas encore atteint");
        // Tous les succès sont visibles : la racine est accordée et chaque succès en est un enfant direct
        helper.assertTrue(com.evandouard.hxh.achievement.Achievements.has(player, "root"), "Racine accordée d'office");
        for (var h : player.server.getAdvancements().getAllAdvancements())
            if (h.id().getNamespace().equals("hxh") && !h.id().getPath().equals("root"))
                helper.assertTrue(h.value().parent().filter(p -> p.equals(com.evandouard.hxh.HxHMod.id("root"))).isPresent(), "Enfant direct de la racine : " + h.id());
        Shops.buy(player, towerShop(helper), 0);
        helper.assertFalse(com.evandouard.hxh.achievement.Achievements.has(player, "first_purchase"), "Achat refusé : pas de succès");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void buyingCostsJennyAndGivesItem(GameTestHelper helper) {
        Shop shop = towerShop(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        d.addJenny(-d.jenny());
        Shop.Offer dumbbell = shop.sells().get(0);
        helper.assertTrue(dumbbell.stack().getItem().toString().contains("dumbbell_3"), "La première offre est l'haltère III");
        helper.assertTrue(Shops.buy(player, shop, 0) == Shops.Result.NOT_ENOUGH_JENNY, "Sans Jenny, pas d'achat");
        helper.assertFalse(player.getInventory().contains(dumbbell.stack()), "Rien reçu");
        d.addJenny(dumbbell.price() + 5);
        helper.assertTrue(Shops.buy(player, shop, 0) == Shops.Result.OK, "Achat accepté");
        helper.assertTrue(d.jenny() == 5, "Le prix est retiré, reste " + d.jenny());
        helper.assertTrue(player.getInventory().countItem(dumbbell.stack().getItem()) == 1, "L'haltère III est dans l'inventaire");
        helper.assertTrue(Shops.buy(player, shop, 99) == Shops.Result.INVALID, "Offre inexistante refusée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void sellingGivesJenny(GameTestHelper helper) {
        Shop shop = towerShop(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        d.addJenny(-d.jenny());
        int boneLine = -1;
        for (int i = 0; i < shop.buys().size(); i++) if (shop.buys().get(i).item() == Items.BONE) boneLine = i;
        helper.assertTrue(boneLine >= 0, "Le marchand rachète les os");
        int price = shop.buys().get(boneLine).price();
        helper.assertTrue(Shops.sell(player, shop, boneLine, false) == Shops.Result.NOTHING_TO_SELL, "Rien à vendre");
        player.getInventory().add(new ItemStack(Items.BONE, 10));
        helper.assertTrue(Shops.sell(player, shop, boneLine, false) == Shops.Result.OK, "Vente d'un os");
        helper.assertTrue(player.getInventory().countItem(Items.BONE) == 9 && d.jenny() == price, "Un os contre son prix");
        Shops.sell(player, shop, boneLine, true);
        helper.assertTrue(player.getInventory().countItem(Items.BONE) == 0 && d.jenny() == price * 10, "Tout vendu : " + d.jenny());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void auctionsOutbidThenSell(GameTestHelper helper) {
        var a = com.evandouard.hxh.auction.Auctions.forNpc("commissaire_priseur");
        helper.assertTrue(a != null, "La vente de York Shin est chargée");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        d.addJenny(-d.jenny());
        long day = com.evandouard.hxh.auction.Auctions.day(player);
        long seed = player.serverLevel().getSeed();
        var lots = com.evandouard.hxh.auction.Auctions.todaysLots(a, day, seed);
        helper.assertTrue(lots.size() == a.lotsPerDay() && new java.util.HashSet<>(lots).size() == lots.size(), "Lots du jour sans doublon");
        helper.assertTrue(lots.equals(com.evandouard.hxh.auction.Auctions.todaysLots(a, day, seed)), "Même tirage pour tout le monde le même jour");
        // Gamme IV : l'haltère IV est bien parmi les lots possibles
        helper.assertTrue(a.lots().stream().anyMatch(l -> l.stack().getItem().toString().contains("dumbbell_4")), "Haltère IV aux enchères");
        helper.assertTrue(com.evandouard.hxh.auction.Auctions.bid(player, a, 0) == com.evandouard.hxh.auction.Auctions.Result.NOT_ENOUGH_JENNY, "Sans Jenny : refus");
        d.addJenny(1_000_000);
        var item = a.lots().get(lots.get(0)).stack().getItem();
        int outbids = 0;
        com.evandouard.hxh.auction.Auctions.Result r;
        int last = 0;
        do {
            int next = com.evandouard.hxh.auction.Auctions.nextBid(player, a, 0);
            helper.assertTrue(next > last, "Chaque mise monte (" + last + " -> " + next + ")");
            last = next;
            r = com.evandouard.hxh.auction.Auctions.bid(player, a, 0);
            if (r == com.evandouard.hxh.auction.Auctions.Result.OUTBID) {
                outbids++;
                helper.assertTrue(player.getInventory().countItem(item) == 0 && d.jenny() == 1_000_000, "Surenchéri : rien payé, rien reçu");
            }
        } while (r == com.evandouard.hxh.auction.Auctions.Result.OUTBID && outbids < 50);
        helper.assertTrue(r == com.evandouard.hxh.auction.Auctions.Result.WON, "Le lot finit adjugé (" + r + ")");
        helper.assertTrue(player.getInventory().countItem(item) >= 1, "Objet reçu");
        helper.assertTrue(d.jenny() == 1_000_000 - last, "Prix payé : la dernière mise (" + last + ")");
        helper.assertTrue(com.evandouard.hxh.auction.Auctions.bid(player, a, 0) == com.evandouard.hxh.auction.Auctions.Result.SOLD, "Un lot adjugé ne se revend pas");
        helper.assertTrue(com.evandouard.hxh.auction.Auctions.bid(player, a, 99) == com.evandouard.hxh.auction.Auctions.Result.INVALID, "Lot inexistant");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gourmetSellsDishThreeAndQuestGivesFour(GameTestHelper helper) {
        Shop shop = ShopRegistry.forNpc("hunter_gourmet");
        helper.assertTrue(shop != null, "Boutique du Hunter gourmet chargée");
        int three = -1;
        for (int i = 0; i < shop.sells().size(); i++) if (shop.sells().get(i).stack().getItem().toString().contains("nutritious_dish_3")) three = i;
        helper.assertTrue(three >= 0, "Plat III à la carte");
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        var d = com.evandouard.hxh.quest.QuestManager.data(p);
        d.addJenny(-d.jenny());
        d.addJenny(900);
        // Avant la première quête : les plats sont verrouillés
        helper.assertTrue(Shops.buy(p, shop, three) == Shops.Result.LOCKED && d.jenny() == 900, "Plats verrouillés avant la quête");
        d.markCompleted("hxh:gourmet_plat_legendaire");
        helper.assertTrue(Shops.buy(p, shop, three) == Shops.Result.OK && d.jenny() == 0, "Après la quête : plat III acheté 900 J");
        // Quêtes : plat légendaire (plat IV), puis recette secrète (carnet), qui demande de la viande de renard-ours
        var q1 = com.evandouard.hxh.quest.QuestRegistry.get(net.minecraft.resources.ResourceLocation.parse("hxh:gourmet_plat_legendaire"));
        var q2 = com.evandouard.hxh.quest.QuestRegistry.get(net.minecraft.resources.ResourceLocation.parse("hxh:gourmet_recette_secrete"));
        helper.assertTrue(q1 != null && q1.problems().isEmpty() && q2 != null && q2.problems().isEmpty(), "Quêtes du gourmet valides");
        helper.assertTrue(q2.steps().stream().anyMatch(st -> st.rewardItem().contains("gourmet_recipe")), "La quête finale donne le carnet");
        helper.assertTrue(q2.steps().stream().anyMatch(st -> st.item().contains("foxbear") || st.entity().contains("foxbear")), "Elle passe par le renard-ours");
        // Le carnet reste dans la grille après avoir cuisiné
        var book = new net.minecraft.world.item.ItemStack(com.evandouard.hxh.registry.ModItems.GOURMET_RECIPE.get());
        helper.assertTrue(book.getItem().hasCraftingRemainingItem(book)
                && book.getItem().getCraftingRemainingItem(book).is(com.evandouard.hxh.registry.ModItems.GOURMET_RECIPE.get()), "Le carnet n'est pas consommé");
        helper.succeed();
    }
}
