package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.npc.NpcEntity;
import com.evandouard.hxh.quest.Quest;
import com.evandouard.hxh.quest.QuestData;
import com.evandouard.hxh.quest.QuestManager;
import com.evandouard.hxh.quest.QuestRegistry;
import com.evandouard.hxh.registry.ModEntities;
import com.evandouard.hxh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Examen Hunter v1 joué de bout en bout par un joueur factice : dialogues, plaque, marathon derrière Satotz,
 * chasse pour Buhara, licence remise par Netero.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class QuestTests {

    private static NpcEntity npc(GameTestHelper helper, String id, int x) {
        NpcEntity npc = helper.spawn(ModEntities.NPC.get(), new BlockPos(x, 1, 1));
        npc.setNpcId(id);
        npc.setNoGravity(true);
        npc.setHome(npc.blockPosition());
        return npc;
    }

    /** Rang d'une étape de l'Examen (les épreuves s'ajoutent au fil du temps : on ne compte pas en dur). */
    private static int idx(String id) {
        java.util.List<Quest.Step> steps = QuestRegistry.get(QuestRegistry.HUNTER_EXAM).steps();
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).id().equals(id)) return i;
        throw new IllegalStateException("Étape inconnue : " + id);
    }

    @GameTest(template = "empty")
    public static void darkContinentKnowledgeIsSaved(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        helper.assertFalse(d.darkContinentKnown(), "Inconnu par défaut : carte classique");
        d.setDarkContinentKnown(true);
        var tag = d.serializeNBT(player.registryAccess());
        QuestData copy = new QuestData();
        copy.deserializeNBT(player.registryAccess(), tag);
        helper.assertTrue(copy.darkContinentKnown(), "Le savoir sur le Continent Noir est sauvegardé");
        d.reset();
        helper.assertFalse(d.darkContinentKnown(), "Remis à zéro avec la quête");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void coordinatesComeWithRegionName(GameTestHelper helper) {
        var m = com.evandouard.hxh.world.HxHWorldMap.get();
        helper.assertTrue(com.evandouard.hxh.quest.QuestManager.regionTail(-100000, -100000).getString().isEmpty(), "Hors carte : pas de région");
        int found = 0;
        for (int x = 0; x < m.widthBlocks() && found < 1; x += 256)
            for (int z = 0; z < m.heightBlocks(); z += 256)
                if ("mksKobprhweng".indexOf(m.cellAt(x, z)) >= 0) {
                    String tail = com.evandouard.hxh.quest.QuestManager.regionTail(x, z).toString();
                    helper.assertTrue(tail.contains("airship.hxh.region." + m.cellAt(x, z)), "Région attendue pour " + x + "," + z);
                    found++;
                    break;
                }
        helper.assertTrue(found == 1, "Au moins une case de région trouvée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void examQuestIsLoaded(GameTestHelper helper) {
        Quest exam = QuestRegistry.get(QuestRegistry.HUNTER_EXAM);
        helper.assertTrue(exam != null, "La quête hxh:hunter_exam doit être chargée depuis le datapack");
        helper.assertTrue(exam.steps().size() == 34, "34 étapes attendues, obtenu " + exam.steps().size());
        helper.assertTrue(exam.trials().size() == 12 && exam.minTrials() == 5 && exam.maxTrials() == 7, "12 épreuves, 5 à 7 tirées");
        helper.succeed();
    }

    /** Toutes les épreuves, dans l'ordre du fichier (le parcours est alors identique au fichier). */
    private static final java.util.List<String> ALL_TRIALS = java.util.List.of("dolle", "kiriko", "zaban", "numele", "ko288", "biska", "menchi", "balle", "tour", "ile", "zevil", "tournoi");

    @GameTest(template = "empty")
    public static void trialDrawsStayCoherent(GameTestHelper helper) {
        Quest exam = QuestRegistry.get(QuestRegistry.HUNTER_EXAM);
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(42);
        java.util.Set<java.util.List<String>> seen = new java.util.HashSet<>();
        for (int n = 0; n < 300; n++) {
            java.util.List<String> t = com.evandouard.hxh.quest.TrialPlan.draw(exam, random);
            seen.add(t);
            helper.assertTrue(t.size() >= 5 && t.size() <= 7, "5 à 7 épreuves : " + t);
            helper.assertTrue(new java.util.HashSet<>(t).size() == t.size(), "Pas deux fois la même épreuve : " + t);
            helper.assertTrue(t.get(t.size() - 1).equals("tournoi") && t.get(t.size() - 2).equals("zevil"),
                    "Toujours les badges de Zevil puis le tournoi final : " + t);
            int lastPhase = -1;
            for (int i = 0; i < t.size(); i++) {
                Quest.Trial tr = exam.trials().get(t.get(i));
                if (!tr.follows().isEmpty())
                    helper.assertTrue(i > 0 && t.get(i - 1).equals(tr.follows()), tr.id() + " doit suivre " + tr.follows() + " : " + t);
                int phase = tr.follows().isEmpty() ? tr.phase() : exam.trials().get(tr.follows()).phase();
                helper.assertTrue(phase >= lastPhase, "Phases dans l'ordre : " + t);
                lastPhase = phase;
            }
        }
        helper.assertTrue(seen.size() >= 5, "Les tirages varient : " + seen.size() + " parcours différents");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void questCompassPointsAtTheStepTarget(GameTestHelper helper) {
        // Angle à l'écran selon le regard : 0 = droit devant, π/2 = à droite
        float south = com.evandouard.hxh.network.QuestStatusPayload.compassAngle(0f, 0, 10);
        helper.assertTrue(Math.abs(south) < 0.01f, "Regard au sud, cible au sud : flèche en haut (" + south + ")");
        float right = com.evandouard.hxh.network.QuestStatusPayload.compassAngle(0f, -10, 0);
        helper.assertTrue(Math.abs(right - Math.PI / 2) < 0.01f, "Regard au sud, cible à l'ouest : flèche à droite (" + right + ")");
        float behind = com.evandouard.hxh.network.QuestStatusPayload.compassAngle(90f, 10, 0);
        helper.assertTrue(Math.abs(Math.abs(behind) - Math.PI) < 0.01f, "Regard à l'ouest, cible à l'est : flèche en bas (" + behind + ")");
        // L'étape « reach » de la quête d'exemple donne sa position à la boussole
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Quest q = QuestRegistry.get(HxHMod.id("exemple_pecheur"));
        helper.assertTrue(q != null, "Quête d'exemple chargée");
        Quest.Step reach = q.steps().stream().filter(st -> st.type().equals("reach")).findFirst().orElseThrow();
        long target = QuestManager.compassTarget(player, reach);
        helper.assertTrue(target == new BlockPos(0, 70, 0).asLong(), "Boussole vers le phare : " + BlockPos.of(target));
        Quest.Step talk = q.steps().get(0);
        helper.assertTrue(QuestManager.compassTarget(player, talk) == com.evandouard.hxh.network.QuestStatusPayload.NO_TARGET
                || talk.type().equals("reach"), "Pas de boussole sans coordonnées");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void eachOrganizationHasAThirdQuest(GameTestHelper helper) {
        for (String id : new String[]{"org_association_examinateur", "org_ryodan_meteor", "org_bombers_greed_island", "org_zodiaques_conseil"}) {
            Quest q = QuestRegistry.get(HxHMod.id(id));
            helper.assertTrue(q != null && q.problems().isEmpty(), id + " chargée sans erreur");
            helper.assertTrue(q.requires().stream().anyMatch(r -> r.startsWith("org:")), id + " réservée à son organisation");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyNpcSpeaksAndEveryTextIsTranslated(GameTestHelper helper) {
        com.google.gson.JsonObject fr, en;
        try (var a = QuestTests.class.getResourceAsStream("/assets/hxh/lang/fr_fr.json");
             var b = QuestTests.class.getResourceAsStream("/assets/hxh/lang/en_us.json")) {
            fr = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(a, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            en = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(b, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            throw new net.minecraft.gametest.framework.GameTestAssertException("Fichiers de langue illisibles : " + e);
        }
        java.util.List<String> mute = new java.util.ArrayList<>(), untranslated = new java.util.ArrayList<>();
        for (String k : fr.keySet()) {
            if (k.startsWith("npc.hxh.") && k.chars().filter(c -> c == '.').count() == 2
                    && !fr.has("dialog.hxh." + k.substring(8) + ".idle")) mute.add(k.substring(8));
            if (!en.has(k)) untranslated.add(k);
        }
        for (var key : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (key.getNamespace().equals(HxHMod.MODID) && !fr.has("entity.hxh." + key.getPath())) mute.add("entité " + key);
        }
        for (var key : net.minecraft.core.registries.BuiltInRegistries.ITEM.keySet()) {
            if (key.getNamespace().equals(HxHMod.MODID) && !fr.has("item.hxh." + key.getPath())
                    && !fr.has("block.hxh." + key.getPath())) mute.add("objet " + key);
        }
        for (var entry : com.evandouard.hxh.client.Bestiary.ENTRIES) {
            if (!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(HxHMod.id(entry.id()))
                    || !fr.has("bestiary.hxh." + entry.id() + ".desc") || !fr.has("bestiary.hxh." + entry.id() + ".where"))
                mute.add("bestiaire " + entry.id());
        }
        // Chaque PNJ qui donne une quête a une réplique quand il n'a plus rien à proposer
        for (Quest q : QuestRegistry.all()) {
            if (!q.startNpc().isEmpty() && !fr.has("dialog.hxh." + q.startNpc() + ".idle")) mute.add("PNJ de quête " + q.startNpc());
        }
        for (var preset : com.evandouard.hxh.mob.MobPresets.all().values()) {
            if (!fr.has(preset.nameKey())) mute.add("nom du mob " + preset.nameKey());
        }
        helper.assertTrue(mute.isEmpty(), "PNJ sans réplique par défaut ou mob sans nom : " + mute);
        helper.assertTrue(untranslated.isEmpty(), "Textes sans traduction anglaise : " + untranslated);
        // La licence de Hunter vaut l'Examen réussi (quêtes qui le demandent)
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(p);
        helper.assertFalse(QuestManager.requirementMet(d, "hxh:hunter_exam"), "Sans licence : Examen pas fait");
        d.setHunter(true);
        helper.assertTrue(QuestManager.requirementMet(d, "hxh:hunter_exam"), "Avec la licence : Examen réussi");
        d.setHunter(false);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void unmaskedKirikoTransformsAndFliesAway(GameTestHelper helper) {
        NpcEntity husband = npc(helper, "husband_2", 2);
        var kiriko = com.evandouard.hxh.exam.KirikoForest.reveal(helper.getLevel(), husband);
        helper.assertTrue(kiriko != null && kiriko.isAlive() && kiriko.isLeaving(), "Un Kiriko apparaît à la place du mari");
        helper.assertTrue(husband.isInvisible(), "Le faux mari a disparu");
        helper.runAfterDelay(com.evandouard.hxh.exam.KirikoForest.KIRIKO_LEAVES + 10, () -> {
            helper.assertFalse(kiriko.isAlive(), "Le Kiriko s'est envolé");
            helper.runAfterDelay(com.evandouard.hxh.exam.KirikoForest.HIDDEN_TICKS - com.evandouard.hxh.exam.KirikoForest.KIRIKO_LEAVES, () -> {
                helper.assertFalse(husband.isInvisible(), "Le PNJ revient pour les candidats suivants");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void firstQuestIsBecomingAHunter(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        QuestManager.startFirstQuest(player);
        helper.assertTrue(d.isRunning(QuestRegistry.HUNTER_EXAM.toString()), "L'Examen démarre dès l'arrivée");
        helper.assertTrue(QuestManager.currentStep(d).id().equals("guide"), "Première étape : trouver un guide");
        int trials = d.planTrials(QuestRegistry.HUNTER_EXAM.toString()).size();
        helper.assertTrue(trials >= 5 && trials <= 7, "Parcours tiré : " + trials + " épreuves");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hunterExamFromStartToLicense(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        NpcEntity navigator = npc(helper, "navigator", 0);
        NpcEntity beans = npc(helper, "beans", 1);
        NpcEntity satotz = npc(helper, "satotz", 2);
        NpcEntity buhara = npc(helper, "buhara", 0);
        NpcEntity netero = npc(helper, "netero", 2);
        NpcEntity cook = npc(helper, "cook", 1);
        NpcEntity captain = npc(helper, "captain", 0);
        NpcEntity granny = npc(helper, "quiz_granny", 1);
        NpcEntity menchi = npc(helper, "menchi", 2);
        Vec3 near = satotz.position();
        player.moveTo(near.x, near.y, near.z);
        QuestData d = QuestManager.data(player);

        QuestManager.onTalk(player, beans);
        helper.assertTrue(d.active().isEmpty(), "Parler à Beans d'abord ne lance rien");
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = ALL_TRIALS;
        QuestManager.onTalk(player, navigator);
        helper.assertTrue(!d.active().isEmpty() && d.step() == idx("captain"), "Le guide envoie au bateau");
        helper.assertTrue(player.getInventory().contains(ModItems.EXAM_BADGE.get().getDefaultInstance()), "Le guide remet la plaque de candidat");
        // Le capitaine : toute réponse convient
        QuestManager.onTalk(player, captain);
        helper.assertTrue(QuestManager.answer(player, 2), "Le capitaine accepte toute réponse");
        helper.assertTrue(d.step() == idx("storm"), "Puis la tempête");
        for (int i = 0; i < 40 * 20 && d.step() == idx("storm"); i++) QuestManager.tick(player);
        helper.assertTrue(d.step() == idx("granny"), "La tempête passée, la Mamie de Dolle");
        // La Mamie : se taire 5 s, c'est gagner (répondre élimine : voir wrongAnswerAtTheExamEliminates)
        QuestManager.onTalk(player, granny);
        for (int i = 0; i < 14 * 20 && d.step() == idx("granny"); i++) QuestManager.tick(player);
        helper.assertTrue(d.step() == idx("kiriko_intro"), "Le silence était la bonne réponse");
        // Forêt des Kiriko : examiner les deux maris, puis désigner la bête
        NpcEntity wife = npc(helper, "kiriko_wife", 0);
        NpcEntity husband1 = npc(helper, "husband_1", 1);
        NpcEntity husband2 = npc(helper, "husband_2", 2);
        QuestManager.onTalk(player, wife);
        QuestManager.onTalk(player, husband1);
        QuestManager.onTalk(player, husband2);
        helper.assertTrue(d.step() == idx("kiriko_accuse"), "Parler aux maris ne valide rien : il faut désigner");
        QuestManager.onTalk(player, wife);
        helper.assertTrue(QuestManager.answer(player, com.evandouard.hxh.exam.KirikoForest.fakeIndex(player)), "Le Kiriko démasqué");
        helper.assertTrue(d.step() == idx("cook"), "En route pour Zaban");

        QuestManager.onTalk(player, cook);
        helper.assertTrue(d.step() == idx("register"), "Le cuisinier de Zaban fait descendre au hall");
        QuestManager.onTalk(player, beans);
        helper.assertTrue(d.step() == idx("satotz"), "Inscription auprès de Beans");
        QuestManager.onTalk(player, satotz);
        helper.assertTrue(d.step() == idx("marathon"), "Étape du marathon attendue");
        // Marathon puis marais de Numele : rester près de Satotz
        for (String leg : java.util.List.of("marathon", "numele")) {
            for (int i = 0; i < 60 * 20 && d.step() == idx(leg); i++) {
                player.moveTo(satotz.getX(), satotz.getY(), satotz.getZ());
                QuestManager.tick(player);
            }
            helper.assertTrue(d.step() == idx(leg) + 1, "Étape réussie : " + leg);
        }
        // 288e Examen : Beans, puis assommer les dix candidats
        QuestManager.onTalk(player, beans);
        helper.assertTrue(d.step() == idx("ko"), "La meute arrive");
        for (int i = 0; i < 10; i++) QuestManager.knockedOut(player);
        helper.assertTrue(d.step() == idx("buhara"), "Plus personne debout");

        QuestManager.onTalk(player, buhara);
        for (int i = 0; i < 2; i++) {
            Pig pig = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
            QuestManager.onKill(player, pig);
        }
        helper.assertTrue(d.step() == idx("buhara_done"), "La chasse aurait dû être validée");
        QuestManager.onTalk(player, buhara);
        // Menchi : le sushi est refusé (pour tout le monde), Netero propose le mont Split
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SALMON));
        QuestManager.onTalk(player, menchi);
        helper.assertTrue(d.step() == idx("netero_split"), "Sushi apporté à Menchi");
        QuestManager.onTalk(player, netero);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.SPIDER_EAGLE_EGG.get()));
        QuestManager.onTalk(player, menchi);
        helper.assertTrue(d.step() == idx("ball_intro"), "Œuf d'aigle-araignée accepté");
        // Jeu de la balle dans le dirigeable : Netero esquive, puis on le touche trois fois
        QuestManager.onTalk(player, netero);
        int jenny = d.jenny();
        com.evandouard.hxh.exam.NeteroBall.touch(player, netero, true);
        helper.assertTrue(d.progress() == 0, "Une esquive ne compte pas");
        for (int i = 0; i < 3; i++) com.evandouard.hxh.exam.NeteroBall.touch(player, netero, false);
        helper.assertTrue(d.step() == idx("tower_intro") && d.jenny() == jenny + 500, "Trois touches : prime de Netero");
        helper.assertTrue(!player.getInventory().contains(ModItems.NETERO_BALL.get().getDefaultInstance()), "La balle reste à Netero");
        // Tour de Trick : Lippo, la trappe, le vote de la majorité, un prisonnier, la sortie
        helper.assertTrue(d.step() == idx("tower_intro"), "Puis la Tour de Trick");
        NpcEntity lippo = npc(helper, "lippo", 0);
        NpcEntity tonpa = npc(helper, "tonpa", 1);
        QuestManager.onTalk(player, lippo);
        helper.assertTrue(d.step() == idx("tower_roof"), "Lippo annonce l'épreuve");
        QuestManager.advance(player); // la trappe (atteindre l'étage : voir trickTowerHasOneRealTrapdoor)
        QuestManager.onTalk(player, tonpa);
        helper.assertTrue(QuestManager.answer(player, 1), "Le vote est toujours accepté");
        helper.assertTrue(d.step() == idx("tower_fight"), "Puis le prisonnier");
        QuestManager.duelWon(player);
        helper.assertTrue(d.step() == idx("tower_exit"), "Prisonnier vaincu");
        QuestManager.advance(player);
        helper.assertTrue(d.step() == idx("island_manager"), "Sortie de la tour");
        // Île-hôtel : payer la chambre avec les pièces de l'épave, tenir face à la vague
        NpcEntity manager = npc(helper, "hotel_manager", 0);
        QuestManager.onTalk(player, manager);
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.SUNKEN_COIN.get(), 3));
        QuestManager.onTalk(player, manager);
        helper.assertTrue(d.step() == idx("island_wave"), "Chambre payée");
        for (int i = 0; i < 31 * 20 && d.step() == idx("island_wave"); i++) QuestManager.tick(player);
        QuestManager.onTalk(player, manager);
        helper.assertTrue(d.step() == idx("zevil"), "La vague passée");
        // Zevil : sa plaque (3) + celle de sa cible (3)
        player.getInventory().add(new net.minecraft.world.item.ItemStack(ModItems.TARGET_PLATE.get()));
        player.tickCount = 0;
        QuestManager.tick(player);
        helper.assertTrue(d.step() == idx("tournament"), "6 points de badges");
        // Tournoi final : Netero l'annonce, puis deux adversaires abandonnent
        QuestManager.onTalk(player, netero);
        helper.assertTrue(d.step() == idx("duels"), "Le tournoi commence");
        QuestManager.duelWon(player);
        helper.assertTrue(d.step() == idx("duels") && d.progress() == 1, "Une victoire sur deux");
        QuestManager.duelWon(player);
        helper.assertTrue(d.step() == idx("netero"), "Tournoi gagné");
        QuestManager.onTalk(player, netero);
        helper.assertTrue(d.isHunter(), "Le joueur doit être Hunter");
        helper.assertTrue(d.isCompleted(QuestRegistry.HUNTER_EXAM.toString()) && d.active().isEmpty(), "Examen terminé");
        helper.assertTrue(player.getInventory().contains(ModItems.HUNTER_CARD.get().getDefaultInstance()), "Carte Hunter reçue");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void platePointsCountLikeOnZevil(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var inv = player.getInventory();
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.EXAM_PLATE.get(), 2));
        helper.assertTrue(com.evandouard.hxh.exam.ExamHazards.platePoints(player) == 2, "Deux plaques ordinaires : 2 points");
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.EXAM_BADGE.get()));
        inv.add(new net.minecraft.world.item.ItemStack(ModItems.TARGET_PLATE.get()));
        helper.assertTrue(com.evandouard.hxh.exam.ExamHazards.platePoints(player) == 8, "Sa plaque et celle de sa cible valent 3");
        // Un candidat de Zevil lâche sa plaque à coup sûr
        var v = com.evandouard.hxh.exam.ExamHazards.candidateForTests(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)), true);
        helper.assertTrue(v != null && v.getOffhandItem().is(ModItems.TARGET_PLATE.get()) && v.getTags().contains("hxh_target"),
                "La cible tient la plaque de cible");
        v.discard();
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zevilCandidatesHuntEachOtherForPlates(GameTestHelper helper) {
        var level = helper.getLevel();
        var a = com.evandouard.hxh.exam.ExamHazards.candidateForTests(level, helper.absolutePos(new BlockPos(1, 1, 1)), false);
        var b = com.evandouard.hxh.exam.ExamHazards.candidateForTests(level, helper.absolutePos(new BlockPos(3, 1, 1)), false);
        helper.assertTrue(com.evandouard.hxh.exam.ZevilHunt.rivals(a, b), "Deux candidats de Zevil sont rivaux");
        helper.assertFalse(com.evandouard.hxh.exam.ZevilHunt.rivals(a, a), "Pas contre soi-même");
        helper.assertTrue(com.evandouard.hxh.exam.ZevilHunt.plates(a) == 1, "Un candidat commence avec sa plaque");
        b.getPersistentData().putInt(com.evandouard.hxh.exam.ZevilHunt.PLATES, 2);
        b.hurt(level.damageSources().mobAttack(a), 1000f);
        helper.assertTrue(com.evandouard.hxh.exam.ZevilHunt.plates(a) == 4,
                "Le vainqueur prend toutes les plaques du vaincu (sa plaque + 2) : " + com.evandouard.hxh.exam.ZevilHunt.plates(a));
        helper.assertTrue(com.evandouard.hxh.exam.ZevilHunt.plates(a) >= com.evandouard.hxh.exam.ZevilHunt.NPC_GOAL, "Assez pour se qualifier");
        // vaincu par le joueur : ses plaques ramassées tombent au sol
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        a.hurt(level.damageSources().playerAttack(player), 1000f);
        int onGround = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, a.getBoundingBox().inflate(4),
                e -> e.getItem().is(ModItems.EXAM_PLATE.get())).stream().mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(onGround >= 3, "Ses plaques tombent pour le joueur (ramassées + la sienne), obtenu " + onGround);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fallingBehindFailsTheExam(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        NpcEntity navigator = npc(helper, "navigator", 0);
        NpcEntity satotz = npc(helper, "satotz", 1);
        QuestData d = QuestManager.data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("zaban", "biska", "menchi", "zevil");
        QuestManager.onTalk(player, navigator);
        helper.assertTrue(d.isRunning(exam), "Le guide lance l'examen");
        helper.assertTrue(d.examInstance("hall") == 0, "Premier essai : premier exemplaire du hall");
        while (!QuestManager.currentStep(d).id().equals("marathon")) QuestManager.advance(player);
        player.moveTo(satotz.getX(), satotz.getY(), satotz.getZ());
        for (int i = 0; i < 40; i++) QuestManager.tick(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("marathon"), "Tant qu'on suit, l'épreuve continue");
        // Distancé trop longtemps : échec, retour à « trouver un guide » avec un nouveau tirage
        player.moveTo(satotz.getX() + 60, satotz.getY(), satotz.getZ());
        int limit = com.evandouard.hxh.HxHConfig.EXAM_LOST_SECONDS.get() * 20;
        for (int i = 0; i < limit - 2; i++) QuestManager.tick(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("marathon"), "Un court retard est toléré");
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("dolle", "zaban", "biska", "zevil");
        for (int i = 0; i < 4; i++) QuestManager.tick(player);
        helper.assertTrue(d.isRunning(exam) && QuestManager.currentStep(d).id().equals("guide"), "Échec : il faut retrouver un guide");
        helper.assertTrue(d.examInstance("hall") == 1 && d.examInstance("zaban") == 1, "Le tunnel déjà vu est remplacé par un autre exemplaire");
        helper.assertTrue(d.examInstance("boat") == 0, "Un lieu jamais vu : premier exemplaire");
        // Le guide reprend le candidat tout de suite, vers les nouvelles épreuves
        QuestManager.onTalk(player, navigator);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("captain"), "Nouveau parcours : le bateau pour Dolle");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tournamentGivesASecondChanceThenEliminates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (!QuestManager.currentStep(d).id().equals("duels")) QuestManager.advance(player);
        player.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        QuestManager.tick(player);
        player.tickCount = 0;
        QuestManager.tick(player);
        var opponent = com.evandouard.hxh.exam.ExamTournament.opponent(player);
        helper.assertTrue(opponent != null && opponent.getTags().contains("hxh_duel"), "Un adversaire entre en lice");
        com.evandouard.hxh.exam.ExamTournament.opponentGivesUp(player, opponent);
        helper.assertTrue(d.progress() == 1, "L'adversaire abandonne : une victoire");
        com.evandouard.hxh.exam.ExamTournament.playerGivesUp(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("duels"), "Premier abandon : repêché");
        com.evandouard.hxh.exam.ExamTournament.playerGivesUp(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("guide"), "Second abandon : Examen raté, retour au guide");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void followTrialDoesNotFailBeforeBoarding(GameTestHelper helper) {
        // Marais de Numele (suivre Satotz) : tant que le candidat marche vers son dirigeable, il n'est pas « distancé »
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("numele", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        QuestManager.advance(player);
        // le guide donne le point de départ (dirigeable loin d'ici)
        d.setExamDeparture(player.blockPosition().offset(80, 0, 0).asLong());
        helper.assertTrue(QuestManager.awaitingDeparture(player, d), "Candidat pas encore embarqué");
        int limit = com.evandouard.hxh.HxHConfig.EXAM_LOST_SECONDS.get() * 20;
        for (int i = 0; i < limit + 40; i++) QuestManager.tick(player);
        helper.assertTrue(d.examDeparture() != Long.MIN_VALUE && d.step() > 0, "Pas d'échec avant d'avoir pris le dirigeable");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void guideGivesADepartureTheFerrymanBoards(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("dolle", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        QuestManager.advance(player);
        helper.assertTrue(com.evandouard.hxh.exam.ExamDeparture.pendingSite(d) == com.evandouard.hxh.exam.ExamSite.BOAT, "Départ vers le bateau");
        NpcEntity near = npc(helper, "passeur", 1);
        NpcEntity far = npc(helper, "passeur", 2);
        far.setHome(far.blockPosition().offset(100, 0, 0));
        d.setExamDeparture(near.home().asLong());
        helper.assertTrue(!com.evandouard.hxh.exam.ExamDeparture.talk(player, far), "Une autre hôtesse ne t'attend pas");
        helper.assertTrue(com.evandouard.hxh.exam.ExamDeparture.talk(player, near), "Ton hôtesse te propose d'embarquer");
        helper.assertTrue(com.evandouard.hxh.exam.ExamDeparture.board(player), "Embarquement accepté");
        helper.assertTrue(d.examDeparture() == Long.MIN_VALUE && d.examUses("boat") == 1, "Départ utilisé, bateau visité");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void neteroBallIsNotEliminatory(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("balle", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (!QuestManager.currentStep(d).id().equals("ball")) QuestManager.advance(player);
        for (int i = 0; i < 36 * 20 && QuestManager.currentStep(d).id().equals("ball"); i++) QuestManager.tick(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("zevil"), "Temps écoulé : on continue sans élimination");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void trickTowerHasOneRealTrapdoor(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel exam = com.evandouard.hxh.exam.ExamWorld.level(helper.getLevel().getServer());
        if (exam == null) exam = helper.getLevel();
        com.evandouard.hxh.exam.ExamWorld.Site tower = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.TOWER);
        helper.assertTrue(tower.npcs().containsKey("lippo") && tower.npcs().containsKey("tonpa") && tower.route().size() == 4,
                "Lippo, Tonpa, et quatre points (étage, 2e étage, sortie, long chemin)");
        net.minecraft.core.BlockPos longStart = tower.route().get(3);
        helper.assertTrue(exam.getBlockState(longStart).isAir() && !exam.getBlockState(longStart.below()).isAir(), "Le long chemin est praticable");
        net.minecraft.core.BlockPos c = com.evandouard.hxh.exam.ExamWorld.center(com.evandouard.hxh.exam.ExamSite.TOWER);
        int open = 0;
        for (int[] t : new int[][]{{-4, -4}, {4, -4}, {0, 0}, {-4, 3}, {4, 3}}) {
            net.minecraft.core.BlockPos trap = c.offset(t[0], 39, t[1]);
            helper.assertTrue(exam.getBlockState(trap).getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock, "Trappe au toit");
            if (exam.getBlockState(trap.below()).isAir()) open++;
        }
        helper.assertTrue(open == 1, "Une seule trappe s'ouvre sur le vide : " + open);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        net.minecraft.core.BlockPos pool = tower.route().get(0);
        player.moveTo(pool.getX() + 0.5, pool.getY(), pool.getZ() + 0.5);
        if (player.level() == exam) helper.assertTrue(com.evandouard.hxh.exam.TrickTower.reached(player, 0), "Le bassin sous la trappe compte");
        helper.assertTrue(!com.evandouard.hxh.exam.TrickTower.reached(player, 2) || player.level() != exam, "La sortie est ailleurs");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lerouteBetsTimeInsteadOfFighting(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("tour", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (!QuestManager.currentStep(d).id().equals("tower_roof")) QuestManager.advance(player);
        helper.assertTrue(com.evandouard.hxh.exam.TrickTower.elapsedTicks(player) >= 0, "L'horloge de la tour tourne depuis Lippo");
        while (!QuestManager.currentStep(d).id().equals("tower_fight")) QuestManager.advance(player);
        com.evandouard.hxh.exam.TrickTower.forcedForTests = com.evandouard.hxh.exam.TrickTower.Prisoner.LEROUTE;
        try {
            player.tickCount = 0;
            QuestManager.tick(player);
            helper.assertTrue(com.evandouard.hxh.exam.ExamTournament.opponent(player) == null, "Leroute ne se bat pas");
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(QuestManager.currentStep(d).id().equals("tower_fight"), "Pari " + (i + 1));
                player.tickCount = 0;
                QuestManager.tick(player);
                com.evandouard.hxh.exam.TrickTower.bet(player, 1);
            }
            int lost = com.evandouard.hxh.exam.TrickTower.penaltySeconds(player);
            helper.assertTrue(QuestManager.currentStep(d).id().equals("tower_exit"), "Trois paris : Leroute laisse passer");
            helper.assertTrue(lost % 25 == 0 && lost <= 75, "Chaque pari perdu coûte 25 s : " + lost);
        } finally {
            com.evandouard.hxh.exam.TrickTower.forcedForTests = null;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void accusingTheRealHusbandEliminates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        NpcEntity wife = npc(helper, "kiriko_wife", 0);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("dolle", "kiriko", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (!QuestManager.currentStep(d).id().equals("kiriko_accuse")) QuestManager.advance(player);
        QuestManager.onTalk(player, wife);
        int real = 3 - com.evandouard.hxh.exam.KirikoForest.fakeIndex(player);
        helper.assertTrue(!QuestManager.answer(player, real), "Désigner le vrai mari est une erreur");
        helper.assertTrue(QuestManager.currentStep(d).id().equals("guide"), "Éliminé : retour au guide");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void exam288PackMustAllFallInTime(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.moveTo(helper.absoluteVec(new Vec3(1.5, 1, 1.5)));
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("ko288", "zevil", "tournoi");
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (!QuestManager.currentStep(d).id().equals("ko")) QuestManager.advance(player);
        QuestManager.tick(player);
        helper.assertTrue(com.evandouard.hxh.exam.Exam288.remaining(player) == 10, "Dix candidats entrent");
        var one = player.serverLevel().getEntitiesOfClass(com.evandouard.hxh.exam.ExamCandidate.class,
                player.getBoundingBox().inflate(16), v -> v.getTags().contains(com.evandouard.hxh.exam.Exam288.TAG)).get(0);
        com.evandouard.hxh.exam.Exam288.knockOut(player, one);
        helper.assertTrue(d.progress() == 1 && com.evandouard.hxh.exam.Exam288.remaining(player) == 9, "Un assommé (pas tué)");
        for (int i = 0; i < 61 * 20 && QuestManager.currentStep(d).id().equals("ko"); i++) QuestManager.tick(player);
        helper.assertTrue(QuestManager.currentStep(d).id().equals("guide"), "Temps écoulé : éliminé");
        helper.assertTrue(com.evandouard.hxh.exam.Exam288.remaining(player) == 0, "La meute est repartie");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wrongAnswerAtTheExamEliminates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        NpcEntity navigator = npc(helper, "navigator", 0);
        NpcEntity captain = npc(helper, "captain", 1);
        NpcEntity granny = npc(helper, "quiz_granny", 2);
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = java.util.List.of("dolle", "zaban", "biska", "zevil");
        QuestManager.onTalk(player, navigator);
        QuestManager.onTalk(player, captain);
        QuestManager.answer(player, 3);
        while (!QuestManager.currentStep(d).id().equals("granny")) QuestManager.advance(player);
        QuestManager.onTalk(player, granny);
        helper.assertTrue(!QuestManager.answer(player, 1), "Répondre à la Mamie est une erreur");
        helper.assertTrue(QuestManager.currentStep(d).id().equals("guide"), "Éliminé : retour au guide");
        helper.assertTrue(d.examInstance("boat") == 1 || !d.planTrials(QuestRegistry.HUNTER_EXAM.toString()).contains("dolle"),
                "Un autre bateau si Dolle revient au tirage");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void satotzFollowsHisCourse(GameTestHelper helper) {
        for (int x = 0; x <= 5; x++) for (int z = 0; z <= 6; z++)
            helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        NpcEntity satotz = helper.spawn(ModEntities.NPC.get(), new BlockPos(1, 2, 1));
        satotz.setNpcId("satotz");
        satotz.setHome(satotz.blockPosition());
        satotz.setRoute(java.util.List.of(helper.absolutePos(new BlockPos(3, 2, 1)), helper.absolutePos(new BlockPos(3, 2, 4))));
        QuestData d = QuestManager.data(player);
        com.evandouard.hxh.quest.TrialPlan.forcedForTests = ALL_TRIALS;
        QuestManager.start(player, QuestRegistry.HUNTER_EXAM);
        while (d.step() < idx("marathon")) QuestManager.advance(player);
        int marathon = idx("marathon");
        helper.onEachTick(() -> {
            if (d.step() != marathon) return;
            player.moveTo(satotz.getX(), satotz.getY(), satotz.getZ());
            QuestManager.tick(player);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(d.step() == marathon + 1, "Satotz doit atteindre la fin de son parcours (point " + satotz.routeIndex() + ")");
        });
    }

    @GameTest(template = "empty")
    public static void questsRunInParallelAndCanBeTracked(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.quest.QuestData d = com.evandouard.hxh.quest.QuestManager.data(player);
        String exam = com.evandouard.hxh.quest.QuestRegistry.HUNTER_EXAM.toString();
        String arena = com.evandouard.hxh.quest.QuestRegistry.HEAVENS_ARENA.toString();
        com.evandouard.hxh.quest.QuestManager.start(player, com.evandouard.hxh.quest.QuestRegistry.HUNTER_EXAM);
        helper.assertTrue(com.evandouard.hxh.quest.QuestManager.start(player, com.evandouard.hxh.quest.QuestRegistry.HEAVENS_ARENA),
                "Une 2e quête peut démarrer pendant la 1re");
        helper.assertTrue(d.runningQuests().size() == 2, "Deux quêtes en cours");
        helper.assertTrue(arena.equals(d.active()), "La quête qu'on vient de commencer passe en suivi");
        helper.assertTrue(d.track(exam), "On peut revenir à l'Examen");

        // La quête de la Tour avance même si elle n'est pas suivie
        com.evandouard.hxh.npc.NpcEntity hostess = helper.spawn(com.evandouard.hxh.registry.ModEntities.NPC.get(), new net.minecraft.core.BlockPos(1, 1, 1));
        hostess.setNpcId("receptionist");
        hostess.setNoGravity(true);
        com.evandouard.hxh.quest.QuestManager.onTalk(player, hostess);
        helper.assertTrue(d.stateOf(arena)[0] == 1, "L'étape « parler à l'hôtesse » de la quête non suivie est validée");
        helper.assertTrue(d.stateOf(exam)[0] == 0, "L'Examen n'a pas bougé");
        helper.assertTrue(arena.equals(d.active()) && d.step() == 1, "Parler au PNJ d'une quête la fait suivre");

        helper.assertTrue(d.track(exam), "On peut suivre l'autre quête");
        helper.assertTrue(exam.equals(d.active()) && d.step() == 0, "Le curseur suit l'Examen");
        helper.assertTrue(!d.track("hxh:inconnue"), "Impossible de suivre une quête qui n'est pas en cours");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void questFilesHaveNoProblems(GameTestHelper helper) {
        helper.assertTrue(QuestRegistry.problems().isEmpty(), "Erreurs dans les quêtes : " + QuestRegistry.problems());
        // Un fichier mal écrit est signalé
        Quest broken = Quest.parse(HxHMod.id("test_cassee"), com.google.gson.JsonParser.parseString(
                "{\"steps\":[{\"id\":\"a\",\"type\":\"voler\"},{\"id\":\"b\",\"type\":\"bring\",\"item\":\"minecraft:inexistant\"}]}"));
        helper.assertTrue(broken.problems().size() >= 3, "Problèmes repérés : " + broken.problems());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void exampleQuestWithInlineTexts(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        net.minecraft.resources.ResourceLocation id = HxHMod.id("exemple_pecheur");
        Quest q = QuestRegistry.get(id);
        helper.assertTrue(q != null, "Quête d'exemple chargée");
        helper.assertTrue(q.title(player).getString().contains("pêcheur") || q.title(player).getString().contains("fisherman"),
                "Titre écrit dans le JSON : " + q.title(player).getString());
        helper.assertTrue(QuestRegistry.npcName("pecheur").getString().contains("cheur")
                || QuestRegistry.npcName("pecheur").getString().contains("isherman"), "Nom du PNJ déclaré dans la quête");

        // Parler au PNJ qui la donne la démarre
        NpcEntity fisher = npc(helper, "pecheur", 1);
        QuestManager.onTalk(player, fisher);
        helper.assertTrue(d.isRunning(id.toString()), "Le PNJ (start_npc) lance la quête");
        d.track(id.toString());

        // Apporter : pas assez → rien ; assez → objets pris et étape suivante
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 2));
        QuestManager.onTalk(player, fisher);
        helper.assertTrue(d.stateOf(id.toString())[0] == 0, "2 morues sur 3 : l'étape reste");
        player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COD, 2));
        QuestManager.onTalk(player, fisher);
        helper.assertTrue(d.stateOf(id.toString())[0] == 1, "3 morues apportées : étape suivante");
        helper.assertTrue(player.getInventory().countItem(net.minecraft.world.item.Items.COD) == 1, "Seules 3 morues sont prises");

        // Aller quelque part, puis étape « custom » validée par la commande / le futur code
        QuestManager.advance(player);
        helper.assertTrue(!QuestManager.completeCustom(player, HxHMod.id("inconnue")), "Quête absente : refus");
        helper.assertTrue(QuestManager.completeCustom(player, id), "Étape custom validée");
        helper.assertTrue(d.stateOf(id.toString())[0] == 3, "Dernière étape : revenir au pêcheur");
        QuestManager.onTalk(player, fisher);
        helper.assertTrue(d.isCompleted(id.toString()), "Quête terminée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nenMustBeLearnedFromWing(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
        com.evandouard.hxh.nen.NenModes.unlock(player);
        com.evandouard.hxh.nen.NenLearning.forceInTests = true;
        try {
            helper.assertTrue(com.evandouard.hxh.nen.NenModes.trySetMode(player, com.evandouard.hxh.data.NenMode.TEN) != null,
                    "Ten pas appris : refusé");
            helper.assertTrue(com.evandouard.hxh.nen.NenSenses.setGyo(player, true) != null, "Gyo pas appris : refusé");
            // Wing donne la première leçon ; l'éveil est déjà fait, l'étape suivante apprend le Ten
            NpcEntity wing = npc(helper, "wing", 1);
            QuestManager.onTalk(player, wing);
            QuestData d = QuestManager.data(player);
            net.minecraft.resources.ResourceLocation ten = HxHMod.id("nen_1_ten");
            helper.assertTrue(d.isRunning(ten.toString()), "Wing lance la leçon du Ten");
            d.track(ten.toString());
            player.tickCount = 20;
            QuestManager.tick(player); // déjà éveillé : l'étape du sanctuaire est validée
            player.tickCount = 40;
            QuestManager.tick(player); // éveil déjà fait : étape validée
            QuestManager.onTalk(player, wing);
            helper.assertTrue(h.learned("ten"), "Leçon écoutée : Ten appris");
            helper.assertTrue(com.evandouard.hxh.nen.NenModes.trySetMode(player, com.evandouard.hxh.data.NenMode.TEN) == null,
                    "Ten utilisable une fois appris");
            // Entraînement : il faut atteindre le niveau 1 du Ten ; Wing le dit si on revient trop tôt
            player.tickCount = 60;
            QuestManager.tick(player);
            QuestManager.onTalk(player, wing);
            helper.assertTrue(d.isRunning(ten.toString()) && d.stateOf(ten.toString())[0] == 3,
                    "Pas encore niveau 1 : Wing demande de s'entraîner encore");
            h.setMasteryLevel(com.evandouard.hxh.data.Mastery.TEN, 1);
            player.tickCount = 80;
            QuestManager.tick(player);
            QuestManager.onTalk(player, wing);
            helper.assertTrue(d.isCompleted(ten.toString()), "Ten niveau 1 puis retour à Wing : leçon terminée");
            // Leçons bout à bout : Wing propose l'In (et pas le Ren, ni le Ken)
            QuestManager.onTalk(player, wing);
            helper.assertTrue(d.isRunning(HxHMod.id("nen_2_in").toString()), "Après le Ten : l'In");
            helper.assertTrue(!d.isRunning(HxHMod.id("nen_4_ren").toString()), "Le Ren attend la fin de l'In");
            helper.assertTrue(HxHMod.id("nen_2_in").toString().equals(d.active()), "La leçon commencée passe en suivi");
            // /hunter max : tout est su
            com.evandouard.hxh.nen.NenLearning.learnAll(player);
            helper.assertTrue(com.evandouard.hxh.nen.NenSenses.setGyo(player, true) == null, "Tout appris : Gyo accepté");
            helper.assertTrue(QuestRegistry.problems().isEmpty(), "Leçons sans erreur : " + QuestRegistry.problems());
        } finally {
            com.evandouard.hxh.nen.NenLearning.forceInTests = false;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wingLessonsAreChainedAndZetsuIsTheInTier(GameTestHelper helper) {
        // Bases enseignées une à une : Ten → In → Ren → Hatsu ; le reste (Zetsu, Shu, Ken, En, Gyo, Ko, Ryu) vient du graphe
        String[][] chain = {{"nen_2_in", "nen_1_ten"}, {"nen_4_ren", "nen_2_in"}, {"nen_4b_hatsu", "nen_4_ren"}};
        for (String[] link : chain) {
            Quest q = QuestRegistry.get(HxHMod.id(link[0]));
            helper.assertTrue(q != null && q.requires().equals(java.util.List.of("hxh:" + link[1])),
                    link[0] + " doit demander " + link[1] + " : " + (q == null ? "absente" : q.requires()));
        }
        for (String adv : new String[]{"zetsu", "shu", "ken", "en", "gyo", "ko", "ryu"}) {
            Quest q = QuestRegistry.get(HxHMod.id("nen_adv_" + adv));
            helper.assertTrue(q != null && q.batch() && q.requires().equals(java.util.List.of("hxh:nen_4b_hatsu"))
                            && q.steps().size() == 1 && q.steps().get(0).type().equals("nen_tree")
                            && q.steps().get(0).mode().equals(adv),
                    "nen_adv_" + adv + " : quête en lot, donnée après le Hatsu, terminée par le graphe");
        }
        // In et Zetsu partagent la même XP
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
        for (int i = 0; i < com.evandouard.hxh.data.Mastery.xpToNext(0); i++) h.addMasteryXp(com.evandouard.hxh.data.Mastery.ZETSU, 1);
        helper.assertTrue(h.masteryLevel(com.evandouard.hxh.data.Mastery.IN) == 1
                && h.masteryLevel(com.evandouard.hxh.data.Mastery.ZETSU) == 1, "Le Zetsu fait monter l'In (même XP)");
        h.setMasteryLevel(com.evandouard.hxh.data.Mastery.IN, 7);
        helper.assertTrue(h.masteryLevel(com.evandouard.hxh.data.Mastery.ZETSU) == 7, "Niveau partagé");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void advancedTechniquesUnlockFromTheGraph(GameTestHelper helper) {
        com.evandouard.hxh.nen.NenLearning.forceInTests = true;
        try {
            net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
            com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
            QuestData d = QuestManager.data(player);
            com.evandouard.hxh.data.Mastery TEN = com.evandouard.hxh.data.Mastery.TEN, IN = com.evandouard.hxh.data.Mastery.IN,
                    REN = com.evandouard.hxh.data.Mastery.REN, GYO = com.evandouard.hxh.data.Mastery.GYO,
                    KO = com.evandouard.hxh.data.Mastery.KO, KEN = com.evandouard.hxh.data.Mastery.KEN;
            // Le joueur n'a jamais vu Wing pour les techniques avancées : seuls les niveaux comptent
            h.learn("ten");
            h.learn("in");
            h.learn("ren");
            player.tickCount = 27;
            h.setMasteryLevel(IN, 4);
            QuestManager.tick(player);
            helper.assertTrue(!h.learned("zetsu"), "In 4 : pas encore de Zetsu");
            h.setMasteryLevel(IN, com.evandouard.hxh.HxHConfig.ZETSU_UNLOCK_IN_LEVEL.get());
            QuestManager.tick(player);
            helper.assertTrue(h.learned("zetsu"), "In au palier : Zetsu débloqué sans voir Wing");
            helper.assertTrue(d.isCompleted(HxHMod.id("nen_adv_zetsu").toString()), "La quête du Zetsu est terminée d'office");
            h.setMasteryLevel(IN, 2);
            h.setMasteryLevel(REN, 5);
            QuestManager.tick(player);
            helper.assertTrue(!h.learned("gyo"), "Ren 5 mais In 2 : pas de Gyo (le Gyo révèle l'In)");
            h.setMasteryLevel(IN, com.evandouard.hxh.HxHConfig.ZETSU_UNLOCK_IN_LEVEL.get());
            QuestManager.tick(player);
            helper.assertTrue(h.learned("gyo") && !h.learned("en"), "Ren 5 : Gyo, mais pas encore En");
            h.setMasteryLevel(TEN, 10);
            h.setMasteryLevel(REN, 10);
            h.setMasteryLevel(IN, 10);
            QuestManager.tick(player);
            helper.assertTrue(h.learned("ken") && h.learned("en") && h.learned("shu"), "Ten 10 / Ren 10 : Ken, En, Shu");
            helper.assertTrue(!h.learned("ko"), "Ko : il manque le Gyo 5 et le Hatsu");
            h.setMasteryLevel(GYO, 5);
            QuestManager.tick(player);
            helper.assertTrue(!h.learned("ko"), "Ko : le Hatsu n'est pas appris");
            h.learn("hatsu");
            QuestManager.tick(player);
            helper.assertTrue(h.learned("ko"), "Ko : conditions et Hatsu réunis");
            helper.assertTrue(!h.learned("ryu"), "Ryu : pas encore");
            h.setMasteryLevel(GYO, 15);
            h.setMasteryLevel(KO, 10);
            h.setMasteryLevel(KEN, 10);
            QuestManager.tick(player);
            helper.assertTrue(h.learned("ryu"), "Ryu : Gyo 15, Ko 10, Ken 10");
            // Les progrès sont mesurés pour l'écran du graphe
            helper.assertTrue(com.evandouard.hxh.nen.NenTree.progress(h, com.evandouard.hxh.nen.NenTree.node(
                    com.evandouard.hxh.nen.NenLearning.Ability.RYU)) == 1f, "Technique apprise : progression pleine");
        } finally {
            com.evandouard.hxh.nen.NenLearning.forceInTests = false;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nenGraphPayloadCarriesLevelAndCap(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
        h.setNenLevel(12);
        var lines = com.evandouard.hxh.nen.NenTree.encode(player);
        helper.assertTrue(lines.get(0).startsWith("meta|12|12|"), "En-tête : niveau de Nen et plafond (" + lines.get(0) + ")");
        helper.assertTrue(lines.size() == 1 + com.evandouard.hxh.nen.NenTree.nodes().size(), "Un nœud par ligne après l'en-tête");
        // Le passage de niveau est annoncé (message + toast) : un gain d'XP de Nen suffisant monte le niveau
        h.setNenLevel(0);
        h.setNenUnlocked(true);
        com.evandouard.hxh.nen.NenProgress.addNenXp(player, com.evandouard.hxh.data.Mastery.nenXpToNext(0) * 2);
        helper.assertTrue(h.nenLevel() >= 1, "Niveau de Nen gagné");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void profileDetailsShowEffectsAndEfficiencyPerLevel(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
        h.setNenLevel(12);
        var lines = com.evandouard.hxh.stats.ProfileDetails.encode(player);
        for (String id : new String[]{"strength", "speed", "endurance", "vitality", "willpower", "ten", "in", "zetsu", "ren", "ken", "gyo",
                "en", "ko", "ryu", "shu", "hatsu", "nen", "aura", "heal", "regen"}) {
            helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("D|" + id + "|")), "En-tête de la fiche « " + id + " »");
            helper.assertTrue(lines.stream().filter(l -> l.startsWith("M|" + id + "|")).count() >= 5, "Paliers de la fiche « " + id + " »");
        }
        helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("D|nen|1|12|")), "Niveau de Nen dans la fiche (" + lines.stream().filter(l -> l.startsWith("D|nen|")).findFirst().orElse("") + ")");
        // L'efficacité en aura est signalée et s'améliore avec le niveau
        String ren0 = lines.stream().filter(l -> l.startsWith("M|ren|0|")).findFirst().orElse("");
        String ren20 = lines.stream().filter(l -> l.startsWith("M|ren|20|")).findFirst().orElse("");
        helper.assertTrue(ren0.contains("!cost_mult=") && ren20.contains("!cost_mult="), "Le coût en aura est marqué « efficacité » (" + ren0 + ")");
        double c0 = Double.parseDouble(ren0.substring(ren0.indexOf("!cost_mult=") + 11).split(";")[0]);
        double c20 = Double.parseDouble(ren20.substring(ren20.indexOf("!cost_mult=") + 11).split(";")[0]);
        helper.assertTrue(c0 > c20 && c20 == 1.0, "Coût du Ren : ×" + c0 + " au niveau 0, ×" + c20 + " au niveau 20");
        helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("M|ten|0|") && l.contains("!posture_drain=")), "Le Ten coûte de l'aura à tenir au niveau 0");
        helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("M|ten|5|") && l.contains("!posture_free")), "… et plus rien dès le niveau 5");
        helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("M|gyo|35|") && l.contains("gyo_type")), "Le Gyo voit le type de Nen au niveau 35");
        helper.assertTrue(lines.stream().anyMatch(l -> l.startsWith("M|strength|") && l.contains("+str_strong")), "Palier du coup de pied fort");
        // Le paquet du carnet passe par le réseau sans rien perdre
        var payload = com.evandouard.hxh.network.ProfilePayload.of(player);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), player.registryAccess());
        com.evandouard.hxh.network.ProfilePayload.STREAM_CODEC.encode(buf, payload);
        var back = com.evandouard.hxh.network.ProfilePayload.STREAM_CODEC.decode(buf);
        helper.assertTrue(back.details().equals(payload.details()) && back.graph().equals(payload.graph())
                && back.extra().identity().size() == payload.extra().identity().size(), "Paquet du carnet : aller-retour identique");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wingGivesAllAdvancedQuestsAtOnceAfterHatsu(GameTestHelper helper) {
        com.evandouard.hxh.nen.NenLearning.forceInTests = true;
        try {
            net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
            QuestData d = QuestManager.data(player);
            for (String q : new String[]{"nen_1_ten", "nen_2_in", "nen_4_ren"}) QuestManager.completeSilently(player, HxHMod.id(q));
            NpcEntity wing = npc(helper, "wing", 1);
            QuestManager.onTalk(player, wing);
            helper.assertTrue(d.isRunning(HxHMod.id("nen_4b_hatsu").toString()), "Wing demande le Hatsu");
            helper.assertTrue(!d.isRunning(HxHMod.id("nen_adv_ken").toString()), "Les avancées attendent le Hatsu");
            QuestManager.completeSilently(player, HxHMod.id("nen_4b_hatsu"));
            QuestManager.onTalk(player, wing);
            for (String adv : new String[]{"zetsu", "shu", "ken", "en", "gyo", "ko", "ryu"})
                helper.assertTrue(d.isRunning(HxHMod.id("nen_adv_" + adv).toString()), "Quête " + adv + " donnée en même temps");
            // Ancienne sauvegarde : la leçon du Ko d'avant vaut la quête du Ko
            QuestData old = new QuestData();
            old.markCompleted("hxh:nen_8_ko");
            helper.assertTrue(QuestManager.requirementMet(old, "hxh:nen_adv_ko"), "Alias de l'ancienne leçon du Ko");
        } finally {
            com.evandouard.hxh.nen.NenLearning.forceInTests = false;
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void examSitesAreBuiltWithNpcsAndCourse(GameTestHelper helper) {
        // Le serveur de tests n'a pas toujours les dimensions du mod : on construit alors dans son monde
        net.minecraft.server.level.ServerLevel exam = com.evandouard.hxh.exam.ExamWorld.level(helper.getLevel().getServer());
        if (exam == null) exam = helper.getLevel();
        com.evandouard.hxh.exam.ExamWorld.Site hall = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.HALL);
        helper.assertTrue(hall.npcs().containsKey("beans") && hall.npcs().containsKey("satotz"), "Beans et Satotz dans le hall");
        helper.assertTrue(hall.route().size() >= 5, "Parcours du marathon dans le tunnel : " + hall.route().size() + " points");
        helper.assertTrue(!exam.getBlockState(hall.arrival().below()).isAir(), "On arrive sur un sol");
        com.evandouard.hxh.exam.ExamWorld.Site biska = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.BISKA);
        helper.assertTrue(biska.npcs().containsKey("buhara") && !biska.prey().isEmpty(), "Buhara et des proies à Biska");
        for (com.evandouard.hxh.exam.ExamSite s : com.evandouard.hxh.exam.ExamSite.values())
            helper.assertTrue(!com.evandouard.hxh.exam.ExamWorld.ensure(exam, s).npcs().isEmpty(), "PNJ présents : " + s.id());
        com.evandouard.hxh.exam.ExamWorld.Site split = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.MOUNT_SPLIT);
        helper.assertTrue(split.prey().size() >= 3, "Des nids d'œufs dans la faille du mont Split");
        helper.assertTrue(exam.getBlockState(split.prey().get(0).below()).is(net.minecraft.world.level.block.Blocks.COBWEB), "Les œufs pendent sur des fils");
        com.evandouard.hxh.exam.ExamWorld.Site island = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.ISLAND_HOTEL);
        helper.assertTrue(island.prey().size() >= 3 && island.prey().get(0).getY() < com.evandouard.hxh.exam.ExamWorld.FLOOR_Y - 4,
                "Des pièces d'or au fond de la baie");
        com.evandouard.hxh.exam.ExamWorld.Site zevil = com.evandouard.hxh.exam.ExamWorld.ensure(exam, com.evandouard.hxh.exam.ExamSite.ZEVIL);
        helper.assertTrue(zevil.prey().size() >= 3, "Des candidats à traquer sur Zevil");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void neteroQuestUnlocksHealing(GameTestHelper helper) {
        // Quête de Netero : prière de gratitude (coups de base en Ten), paumes de Kannon (jamais fatales),
        // méditation blessé, puis le soin par le Nen
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var h = com.evandouard.hxh.stats.HunterStats.get(player);
        com.evandouard.hxh.nen.NenModes.unlock(player);
        h.setNenLevel(60);
        h.setAura(h.auraMax());
        helper.assertTrue(QuestRegistry.get(HxHMod.id("netero_soin")) != null, "Quête de Netero chargée");
        helper.assertTrue(QuestRegistry.get(HxHMod.id("netero_soin")).problems().isEmpty(), "Quête valide");
        QuestData d = QuestManager.data(player);
        QuestManager.start(player, HxHMod.id("netero_soin"));
        QuestManager.advance(player); // a écouté Netero
        // hors Ten, un coup de base ne compte pas
        QuestManager.onBaseStrike(player);
        helper.assertTrue(d.progress() == 0, "Prière seulement en Ten ou Ken");
        com.evandouard.hxh.nen.NenModes.trySetMode(player, com.evandouard.hxh.data.NenMode.TEN);
        for (int i = 0; i < 300; i++) QuestManager.onBaseStrike(player);
        helper.assertTrue(d.step() == 2, "300 coups en Ten : prière finie");
        QuestManager.advance(player); // Netero : « encaisse »
        // immobile sous les paumes : touché encore et encore, mais jamais tué, et l'épreuve repart
        for (int i = 0; i < 260; i++) QuestManager.tick(player);
        helper.assertTrue(player.isAlive() && player.getHealth() >= 1f, "Netero ne tue pas");
        helper.assertTrue(d.step() == 3, "Toujours sous les paumes (l'épreuve a recommencé)");
        QuestManager.advance(player);
        // méditation : blessé, accroupi, immobile, en Ten
        player.setHealth(player.getMaxHealth() * 0.4f);
        player.setShiftKeyDown(true);
        com.evandouard.hxh.nen.NenModes.trySetMode(player, com.evandouard.hxh.data.NenMode.TEN);
        helper.assertTrue(!h.healUnlocked(), "Pas encore de soin");
        for (int i = 0; i < 20 * 32; i++) {
            player.tickCount++;
            QuestManager.tick(player);
        }
        helper.assertTrue(d.step() == 5, "Méditation finie");
        QuestManager.advance(player);
        helper.assertTrue(h.healUnlocked(), "Soin par le Nen débloqué par Netero");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void airportsOpenWhenVisitedAndCostJenny(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var all = com.evandouard.hxh.travel.Airports.get(helper.getLevel().getServer());
        String dim = helper.getLevel().dimension().location().toString();
        var a = all.at(dim, new net.minecraft.core.BlockPos(100000, 70, 0), "A");
        var b = all.at(dim, new net.minecraft.core.BlockPos(102000, 70, 0), "B");
        helper.assertTrue(all.at(dim, new net.minecraft.core.BlockPos(100001, 70, 1), "X") == a, "Même guichet = même aéroport");
        helper.assertTrue(all.destinations(player.getUUID(), a).stream().noneMatch(x -> x == b), "B pas encore visité");
        all.visit(b, player.getUUID());
        helper.assertTrue(all.destinations(player.getUUID(), a).contains(b), "B visité : destination ouverte");
        helper.assertTrue(com.evandouard.hxh.travel.AirTravel.price(player, a, b) == 200, "2000 blocs = 200 Jenny");
        QuestManager.data(player).setHunter(true);
        helper.assertTrue(com.evandouard.hxh.travel.AirTravel.price(player, a, b) == 0, "Gratuit avec la licence");
        all.remove(a);
        all.remove(b);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void organizationsMakeEnemiesHittable(GameTestHelper helper) {
        // Brigade Fantôme contre Association : leurs techniques se touchent ; même organisation : jamais
        helper.assertTrue(com.evandouard.hxh.org.Organizations.get("ryodan") != null
                && com.evandouard.hxh.org.Organizations.get("association") != null, "Organisations chargées");
        for (String q : java.util.List.of("org_association", "org_ryodan", "org_bombers")) {
            var quest = QuestRegistry.get(HxHMod.id(q));
            helper.assertTrue(quest != null && quest.problems().isEmpty(), "Quête de recrutement valide : " + q);
        }
        ServerPlayer a = helper.makeMockServerPlayerInLevel();
        ServerPlayer b = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(com.evandouard.hxh.hatsu.Kinds.isAlly(a, b), "Sans organisation, les joueurs sont alliés");
        com.evandouard.hxh.org.Organizations.join(a, "association");
        com.evandouard.hxh.org.Organizations.join(b, "ryodan");
        helper.assertTrue(QuestManager.data(a).organization().equals("association"), "A a rejoint l'Association");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Kinds.isAlly(a, b) && !com.evandouard.hxh.hatsu.Kinds.isAlly(b, a), "Ennemis : les techniques touchent");
        com.evandouard.hxh.org.Organizations.join(b, "zodiaques");
        helper.assertTrue(QuestManager.data(b).organizations().size() == 2, "Plusieurs organisations à la fois");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Kinds.isAlly(a, b), "Toujours dans la Brigade : toujours ennemis");
        com.evandouard.hxh.org.Organizations.leave(b, "ryodan");
        helper.assertTrue(com.evandouard.hxh.hatsu.Kinds.isAlly(a, b), "Association et Zodiaques sont alliés");
        com.evandouard.hxh.org.Organizations.leave(b);
        helper.assertTrue(QuestManager.data(b).organization().isEmpty(), "B a quitté son organisation");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void kurapikaAttacksTheTroupeOnSightButNotTheOtherWay(GameTestHelper helper) {
        var kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        var hisoka = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        kurapika.setNoAi(true); hisoka.setNoAi(true);
        com.evandouard.hxh.stats.HunterStats.get(kurapika).setKit("kurapika");
        com.evandouard.hxh.stats.HunterStats.get(hisoka).setKit("hisoka");
        var orgs = com.evandouard.hxh.org.Organizations.class;
        helper.assertTrue(com.evandouard.hxh.org.Organizations.attacksOnSight(kurapika, hisoka), "Kurapika attaque la Brigade à vue");
        helper.assertTrue(!com.evandouard.hxh.org.Organizations.attacksOnSight(hisoka, kurapika), "À sens unique : la Brigade n'attaque pas Kurapika à vue");
        // Illumi déguisé en membre de la Brigade : pris pour tel
        var illumi = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        illumi.setNoAi(true);
        var tag = illumi.getPersistentData();
        tag.putString(com.evandouard.hxh.hatsu.Disguise.KEY, "minecraft:zombie");
        tag.putLong(com.evandouard.hxh.hatsu.Disguise.UNTIL, helper.getLevel().getGameTime() + 100);
        var list = new net.minecraft.nbt.ListTag();
        list.add(net.minecraft.nbt.StringTag.valueOf("ryodan"));
        tag.put(com.evandouard.hxh.hatsu.Disguise.ORGS, list);
        helper.assertTrue(com.evandouard.hxh.org.Organizations.attacksOnSight(kurapika, illumi), "Déguisé en Brigade : Kurapika l'attaque à vue");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void nenUsersAreHuntedByChimeraAnts(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.org.Organizations.get("nen_user") != null && com.evandouard.hxh.org.Organizations.get("fourmis_chimeres") != null, "Organisations chargées");
        net.minecraft.world.entity.player.Player p = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); // le joueur factice « serveur » est toujours créatif : jamais attaqué à vue
        helper.assertTrue(!com.evandouard.hxh.org.Organizations.memberships(p).contains("nen_user"), "Sans Nen : pas utilisateur de Nen");
        p.getData(com.evandouard.hxh.data.ModAttachments.HUNTER).setNenUnlocked(true);
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(p).contains("nen_user"), "Avec le Nen : utilisateur de Nen automatiquement");
        var ant = helper.spawn(ModEntities.CHIMERA_ANT.get(), new BlockPos(2, 1, 2));
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(ant).contains("fourmis_chimeres"), "La fourmi est de la colonie");
        helper.assertTrue(com.evandouard.hxh.org.Organizations.hostile(ant, p) && com.evandouard.hxh.org.Organizations.hostile(p, ant), "Hostilité dans les deux sens");
        helper.assertTrue(com.evandouard.hxh.org.Organizations.attacksOnSight(ant, p), "La fourmi attaque l'utilisateur de Nen à vue");
        helper.assertTrue(!com.evandouard.hxh.org.Organizations.attacksOnSight(p, ant), "Le joueur n'est pas forcé d'attaquer");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void organizationMembersDefendTheirOwn(GameTestHelper helper) {
        // Brigade : Chrollo est attaqué, Nobunaga (neutre jusque-là) se retourne contre l'agresseur
        var chrollo = helper.spawn(ModEntities.CHROLLO.get(), new BlockPos(2, 1, 2));
        var nobunaga = helper.spawn(ModEntities.NOBUNAGA.get(), new BlockPos(4, 1, 2));
        var bystander = helper.spawn(ModEntities.GON.get(), new BlockPos(2, 1, 4));
        chrollo.prepare();
        nobunaga.prepare();
        bystander.prepare();
        net.minecraft.world.entity.player.Player attacker = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        helper.assertTrue(nobunaga.getTarget() == null, "Nobunaga est neutre au départ");
        chrollo.hurt(attacker.damageSources().playerAttack(attacker), 1f);
        helper.assertTrue(nobunaga.getTarget() == attacker, "Nobunaga défend Chrollo");
        helper.assertTrue(bystander.getTarget() == null, "Un autre personnage, hors de la Brigade, reste neutre");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void familiesGiveTheirInheritance(GameTestHelper helper) {
        // Zoldyck : poison refusé, foudre réduite ; Kurta : yeux écarlates sous 40 % de vie ; Freecss : XP de Force bonus
        helper.assertTrue(com.evandouard.hxh.family.Families.all().size() >= 5, "Familles chargées");
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.family.Families.set(p, "zoldyck");
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200));
        helper.assertTrue(!p.hasEffect(net.minecraft.world.effect.MobEffects.POISON), "Zoldyck : immunisé au poison");
        com.evandouard.hxh.family.Families.set(p, "kurta");
        p.setHealth(p.getMaxHealth());
        helper.assertTrue(com.evandouard.hxh.family.Families.powerMultiplier(p) == 1f, "Kurta en pleine forme : puissance normale");
        p.setHealth(p.getMaxHealth() * 0.3f);
        helper.assertTrue(com.evandouard.hxh.family.Families.powerMultiplier(p) > 1.25f, "Kurta blessé : yeux écarlates");
        com.evandouard.hxh.family.Families.set(p, "freecss");
        helper.assertTrue(com.evandouard.hxh.family.Families.xpMultiplier(p, com.evandouard.hxh.data.Stat.STRENGTH) > 1.15, "Freecss : Force +20 %");
        int none = 0;
        java.util.Random r = new java.util.Random(42);
        for (int i = 0; i < 1000; i++) if (com.evandouard.hxh.family.Families.draw(r) == null) none++;
        helper.assertTrue(none > 600 && none < 800, "Environ 70 % sans famille au tirage (" + none + "/1000)");
        com.evandouard.hxh.family.Families.set(p, ""); // les joueurs factices partagent leurs données : on nettoie
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void familySecretMovesWork(GameTestHelper helper) {
        // Chaque famille donne son coup secret, placé juste avant les coups de base, lançable sans Nen
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        var d = com.evandouard.hxh.stats.HunterStats.get(p);
        com.evandouard.hxh.family.Families.set(p, "zoldyck");
        helper.assertTrue(d.familyMove().equals("family_zoldyck_claw"), "Zoldyck : Main-griffe donnée (" + d.familyMove() + ")");
        var ids = com.evandouard.hxh.hatsu.Hatsu.techniqueIds(d);
        helper.assertTrue(ids.indexOf("family_zoldyck_claw") == ids.size() - 1 && ids.indexOf("basic_attack") == 0, "Coups de base en tête, coup secret en dernier");
        helper.assertTrue(!d.nenUnlocked(), "Pas de Nen pour ce test");
        // Main-griffe : une cible devant, 8 blocs
        net.minecraft.world.entity.monster.Zombie z = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.HUSK, new net.minecraft.core.BlockPos(5, 1, 1));
        p.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5)));
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, z.getEyePosition());
        com.evandouard.hxh.hatsu.Hatsu.select(p, "family_zoldyck_claw");
        float before = z.getHealth();
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.cast(p) == null, "Main-griffe lancée sans Nen");
        helper.assertTrue(z.getHealth() < before - 5, "Main-griffe : gros dégâts (" + before + " -> " + z.getHealth() + ")");
        helper.assertTrue("message.hxh.hatsu_cooldown".equals(com.evandouard.hxh.hatsu.Hatsu.cast(p)), "Recharge après le coup");
        // Ni copiable (Ging) ni volable (Chrollo)
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.get("family_zoldyck_claw").needsNoNen(), "Sans Nen");
        // Kurta : Colère écarlate
        com.evandouard.hxh.family.Families.set(p, "kurta");
        helper.assertTrue(d.familyMove().equals("family_kurta_scarlet"), "Kurta : Colère écarlate");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Hatsu.techniqueIds(d).contains("family_zoldyck_claw"), "L'ancien coup disparaît");
        com.evandouard.hxh.hatsu.Hatsu.select(p, "family_kurta_scarlet");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.cast(p) == null, "Colère écarlate lancée");
        helper.assertTrue(p.hasEffect(com.evandouard.hxh.effect.ModEffects.SCARLET_EYES), "Colère écarlate : yeux écarlates");
        // Paladiknight : Premiers soins sur soi
        com.evandouard.hxh.family.Families.set(p, "paladiknight");
        p.setHealth(6f);
        p.setXRot(-90f); // personne devant : on se soigne soi-même
        com.evandouard.hxh.hatsu.Hatsu.select(p, "family_paladiknight_first_aid");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.cast(p) == null, "Premiers soins lancés");
        helper.assertTrue(p.getHealth() >= 9.9f, "Premiers soins : +4 PV au moins (" + p.getHealth() + ")");
        // Freecss : Instinct du chasseur repère le husk
        com.evandouard.hxh.family.Families.set(p, "freecss");
        com.evandouard.hxh.hatsu.Hatsu.select(p, "family_freecss_instinct");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.cast(p) == null, "Instinct : une créature autour, réussi");
        // Sans famille : plus de coup secret
        com.evandouard.hxh.family.Families.set(p, "");
        helper.assertTrue(d.familyMove().isEmpty(), "Sans famille : pas de coup secret");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zoldyckContractsPayTheHolder(GameTestHelper helper) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.family.Families.set(p, "");
        QuestData d = QuestManager.data(p);
        d.setHunter(false); // pas d'étoile du rang Hunter pendant le test
        d.addJenny(-d.jenny());
        var c = com.evandouard.hxh.contract.Contracts.get("garde_du_corps");
        helper.assertTrue(c != null && com.evandouard.hxh.contract.Contracts.all().size() >= 4, "Contrats chargés");
        var target = com.evandouard.hxh.contract.Contracts.start(p, c, helper.absoluteVec(new Vec3(3.5, 1, 3.5)));
        helper.assertTrue(target != null && com.evandouard.hxh.contract.Contracts.hasContract(p), "Contrat ouvert, cible posée");
        helper.assertTrue(target.hasCustomName(), "La cible porte le nom du contrat");
        helper.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "La cible ne brûle pas au soleil");
        target.invulnerableTime = 0;
        target.hurt(p.damageSources().playerAttack(p), 10000f);
        helper.assertTrue(!target.isAlive(), "Cible éliminée");
        helper.assertTrue(d.jenny() == c.reward(), "Récompense versée : " + d.jenny());
        helper.assertTrue(!com.evandouard.hxh.contract.Contracts.hasContract(p), "Contrat clos");
        // Délai dépassé : contrat raté, la cible s'en va
        var t2 = com.evandouard.hxh.contract.Contracts.start(p, c, helper.absoluteVec(new Vec3(5.5, 1, 3.5)));
        p.getPersistentData().getCompound("hxh_contract").putLong("deadline", p.level().getGameTime() - 1);
        com.evandouard.hxh.contract.Contracts.expireIfLate(p);
        helper.assertTrue(!com.evandouard.hxh.contract.Contracts.hasContract(p) && t2.isRemoved(), "Délai dépassé : contrat annulé, cible partie");
        helper.assertTrue(d.jenny() == c.reward(), "Rien de plus");
        // Un Zoldyck touche 50 % de plus
        com.evandouard.hxh.family.Families.set(p, "zoldyck");
        helper.assertTrue(com.evandouard.hxh.contract.Contracts.rewardFor(p, c) == Math.round(c.reward() * 1.5f), "Bonus Zoldyck");
        com.evandouard.hxh.family.Families.set(p, "");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void hunterStarsAndBlacklist(GameTestHelper helper) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.family.Families.set(p, "");
        QuestData d = QuestManager.data(p);
        var h = com.evandouard.hxh.stats.HunterStats.get(p);
        d.setHunter(false);
        d.setHunterStars(0);
        var easy = com.evandouard.hxh.contract.Contracts.get("bl_pilleur_de_tombes");
        var hard = com.evandouard.hxh.contract.Contracts.get("bl_tueur_en_serie");
        helper.assertTrue(easy != null && hard != null && easy.blacklist(), "Blacklist chargée");
        helper.assertTrue("message.hxh.blacklist_license".equals(com.evandouard.hxh.contract.Contracts.blacklistRefusal(p, easy)), "Licence exigée");
        // Sans licence : jamais d'étoile, même au 200e
        d.setRegistered200(true);
        com.evandouard.hxh.contract.HunterStars.update(p);
        helper.assertTrue(d.hunterStars() == 0, "Pas d'étoile sans licence");
        d.setHunter(true);
        d.addJenny(-d.jenny());
        com.evandouard.hxh.contract.HunterStars.update(p);
        helper.assertTrue(d.hunterStars() == 1 && d.jenny() == 1000, "Licence + 200e : une étoile et 1000 J (" + d.hunterStars() + ", " + d.jenny() + ")");
        helper.assertTrue(com.evandouard.hxh.contract.Contracts.blacklistRefusal(p, hard) == null, "Une étoile ouvre le tueur en série");
        helper.assertTrue("message.hxh.blacklist_stars".equals(com.evandouard.hxh.contract.Contracts.blacklistRefusal(p,
                com.evandouard.hxh.contract.Contracts.get("bl_suspect_brigade"))), "La Brigade demande deux étoiles");
        // Une traque de la Blacklist compte pour le rang
        var target = com.evandouard.hxh.contract.Contracts.start(p, easy, helper.absoluteVec(new Vec3(3.5, 1, 3.5)));
        helper.assertTrue("message.hxh.blacklist_busy".equals(com.evandouard.hxh.contract.Contracts.blacklistRefusal(p, hard)), "Une traque à la fois");
        target.invulnerableTime = 0;
        target.hurt(p.damageSources().playerAttack(p), 10000f);
        helper.assertTrue(d.blacklistCaught() == 1, "Criminel capturé compté");
        helper.assertTrue(d.jenny() == 1000 + easy.reward(), "Prime de la Blacklist versée, sans bonus de famille");
        // Niveau de Nen 60 : deuxième étoile ; trois captures : troisième
        h.setNenLevel(60);
        d.addBlacklistCaught();
        d.addBlacklistCaught();
        com.evandouard.hxh.contract.HunterStars.update(p);
        helper.assertTrue(d.hunterStars() == 3, "Trois domaines : trois étoiles (" + d.hunterStars() + ")");
        // Une étoile ne se perd pas
        d.setRegistered200(false);
        d.setArenaFloor(1);
        com.evandouard.hxh.contract.HunterStars.update(p);
        helper.assertTrue(d.hunterStars() == 3, "Les étoiles restent");
        d.setHunter(false);
        d.setHunterStars(0);
        h.setNenLevel(0);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void organizationQuestsFollowMembership(GameTestHelper helper) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(p);
        for (String id : new String[]{"org_association_traque", "org_zodiaques", "org_ryodan_encheres", "org_bombers_masadora"}) {
            helper.assertTrue(QuestRegistry.get(net.minecraft.resources.ResourceLocation.parse("hxh:" + id)) != null, "Quête chargée : " + id);
        }
        // Prérequis « org: » : il faut être membre
        d.setOrganization("");
        helper.assertTrue(!QuestManager.requirementMet(d, "org:association"), "Pas membre : prérequis non rempli");
        d.setOrganization("association");
        helper.assertTrue(QuestManager.requirementMet(d, "org:association"), "Membre : prérequis rempli");
        helper.assertTrue(!QuestManager.requirementMet(d, "org:ryodan"), "Une autre organisation ne compte pas");
        // Étape « blacklist_catch » : chaque capture compte
        String q = "hxh:org_association_traque";
        QuestManager.start(p, net.minecraft.resources.ResourceLocation.parse(q));
        d.setQuestStep(q, 1);
        QuestManager.onHuntDone(p, false);
        helper.assertTrue(d.stateOf(q)[0] == 1 && d.stateOf(q)[1] == 0, "Un contrat Zoldyck ne compte pas pour la Blacklist");
        QuestManager.onHuntDone(p, true);
        helper.assertTrue(d.stateOf(q)[1] == 1, "Première capture comptée");
        QuestManager.onHuntDone(p, true);
        helper.assertTrue(d.stateOf(q)[0] == 2, "Deux captures : étape suivante (rapport à Beans)");
        d.setOrganization("");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void discoverArenaQuestCompletesOnceTheDeskIsPassed(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        QuestData d = QuestManager.data(player);
        net.minecraft.resources.ResourceLocation q = com.evandouard.hxh.quest.QuestRegistry.DISCOVER_ARENA;
        helper.assertTrue(QuestManager.start(player, q), "La quête « Découvrir la Heaven Arena » existe et démarre");
        helper.assertTrue(d.isRunning(q.toString()), "Elle est en cours");
        QuestManager.completeSilently(player, HxHMod.id("heavens_arena")); // guichet franchi = Tour découverte
        player.tickCount = 20;
        QuestManager.tick(player);
        helper.assertTrue(d.isCompleted(q.toString()), "Tour découverte : quête terminée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stoneMeditationStepSkipsWhenNenAlreadyAwake(GameTestHelper helper) {
        com.evandouard.hxh.nen.NenLearning.forceInTests = true;
        try {
            net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
            QuestData d = QuestManager.data(player);
            net.minecraft.resources.ResourceLocation ten = HxHMod.id("nen_1_ten");
            helper.assertTrue(QuestManager.start(player, ten), "La leçon du Ten démarre");
            helper.assertTrue(d.stateOf(ten.toString())[0] == 0, "Première étape : trouver un sanctuaire où méditer");
            player.tickCount = 20;
            QuestManager.tick(player);
            helper.assertTrue(d.stateOf(ten.toString())[0] == 0, "Sans méditer près d'une pierre : on n'avance pas");
            com.evandouard.hxh.stats.HunterStats.get(player).setNenUnlocked(true);
            player.tickCount = 40;
            QuestManager.tick(player);
            helper.assertTrue(d.stateOf(ten.toString())[0] >= 1, "Nen éveillé : l'étape du sanctuaire est passée");
            helper.succeed();
        } finally {
            com.evandouard.hxh.nen.NenLearning.forceInTests = false;
        }
    }

    @GameTest(template = "empty")
    public static void npcExpressionIsSavedAndFallsBackToAutomatic(GameTestHelper helper) {
        NpcEntity killua = npc(helper, "killua", 1);
        helper.assertTrue(killua.expression().isEmpty(), "Expression habituelle par défaut");
        killua.setExpression("froid");
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        killua.addAdditionalSaveData(tag);
        helper.assertTrue("froid".equals(tag.getString("expression")), "L'expression forcée est sauvegardée");
        NpcEntity copy = npc(helper, "gon", 2);
        copy.readAdditionalSaveData(tag);
        helper.assertTrue("froid".equals(copy.expression()), "L'expression forcée est relue");
        copy.setExpression("");
        helper.assertTrue(copy.expression().isEmpty(), "Sans expression forcée ni combat : visage habituel");
        helper.succeed();
    }
}
