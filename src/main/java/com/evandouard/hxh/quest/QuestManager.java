package com.evandouard.hxh.quest;

import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.network.QuestStatusPayload;
import com.evandouard.hxh.npc.NpcEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Fait avancer les quêtes : parler aux PNJ, tuer des mobs, suivre un PNJ. Côté serveur uniquement.
 */
public final class QuestManager {
    private QuestManager() {}

    /**
     * Prérequis d'une quête : une quête terminée ({@code hxh:nen_8_ko}), ou l'appartenance à une organisation
     * ({@code org:ryodan}).
     */
    public static boolean requirementMet(QuestData d, String r) {
        if (r.startsWith("org:")) return d.hasOrganization(r.substring(4));
        String id = ResourceLocation.parse(r).toString();
        // La licence de Hunter vaut l'Examen réussi (licence donnée par un admin, monde repris…)
        if (id.equals(QuestRegistry.HUNTER_EXAM.toString()) && d.isHunter()) return true;
        if (d.completed.contains(id)) return true;
        // Anciennes leçons de Wing (chaîne linéaire) : la leçon du Ko vaut la combinaison Ko débloquée
        return id.equals("hxh:nen_adv_ko") && d.completed.contains("hxh:nen_8_ko");
    }

    public static QuestData data(ServerPlayer player) {
        return player.getData(ModAttachments.QUESTS);
    }

    @Nullable
    public static Quest activeQuest(QuestData d) {
        if (d.active.isEmpty()) return null;
        ResourceLocation id = ResourceLocation.tryParse(d.active);
        return id == null ? null : QuestRegistry.get(id);
    }

    @Nullable
    public static Quest.Step currentStep(QuestData d) {
        Quest q = activeQuest(d);
        if (q == null) return null;
        List<Quest.Step> steps = steps(d, q);
        return d.step >= steps.size() ? null : steps.get(d.step);
    }

    /** Étapes de la quête pour ce joueur : le parcours tiré au sort s'il y en a un, sinon celles du fichier. */
    public static List<Quest.Step> steps(QuestData d, Quest q) {
        int[] plan = q.randomTrials() ? d.plan(q.id().toString()) : null;
        if (plan == null) return q.steps();
        List<Quest.Step> out = new java.util.ArrayList<>(plan.length);
        for (int i : plan) if (i >= 0 && i < q.steps().size()) out.add(q.steps().get(i));
        return out;
    }

    /** Première quête de tout joueur : devenir Hunter (trouver un guide). */
    public static void startFirstQuest(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        startArenaDiscovery(player); // d'abord : la quête de l'Examen reste la quête suivie
        if (d.hunter || d.completed.contains(exam) || d.running.containsKey(exam)) return;
        start(player, QuestRegistry.HUNTER_EXAM);
    }

    /** Quête donnée dès le début : découvrir la Heaven Arena (la Tour Céleste). */
    public static void startArenaDiscovery(ServerPlayer player) {
        QuestData d = data(player);
        String arena = QuestRegistry.HEAVENS_ARENA.toString();
        if (d.running.containsKey(arena) || d.completed.contains(arena)) return; // déjà passé au guichet
        if (!start(player, QuestRegistry.DISCOVER_ARENA)) return;
        net.minecraft.core.BlockPos c = com.evandouard.hxh.arena.TowerPlacer.center(player.server);
        if (c != null) {
            player.sendSystemMessage(Component.translatable("quest.hxh.discover_arena.hint", c.getX(), c.getZ())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /** La Tour est « découverte » : à moins de 60 blocs, ou guichet déjà franchi (quête de la Tour en cours ou faite). */
    static boolean arenaDiscovered(ServerPlayer player) {
        QuestData d = data(player);
        String arena = QuestRegistry.HEAVENS_ARENA.toString();
        if (d.running.containsKey(arena) || d.completed.contains(arena)) return true;
        net.minecraft.core.BlockPos c = com.evandouard.hxh.arena.TowerPlacer.center(player.server);
        return c != null && player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD
                && player.blockPosition().distSqr(new net.minecraft.core.BlockPos(c.getX(), player.getBlockY(), c.getZ())) < 60 * 60;
    }

    /** Une touche sur Netero au jeu de la balle ; renvoie le nombre de touches. */
    public static int ballHit(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        if (!d.running.containsKey(exam)) return 0;
        d.focus(exam);
        Quest.Step step = currentStep(d);
        int hits = 0;
        if (step != null && step.type().equals("ball")) {
            hits = ++d.progress;
            if (hits >= step.count()) {
                com.evandouard.hxh.exam.NeteroBall.won(player);
                advance(player);
            } else sync(player);
        }
        d.refocus();
        return hits;
    }

    /** Un candidat assommé au 288e Examen. */
    public static void knockedOut(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        if (!d.running.containsKey(exam)) return;
        d.focus(exam);
        Quest.Step step = currentStep(d);
        if (step != null && step.type().equals("knockout")) {
            d.progress++;
            if (d.progress >= step.count()) {
                player.sendSystemMessage(Component.translatable("exam.hxh.ko_done").withStyle(ChatFormatting.GREEN));
                advance(player);
            } else sync(player);
        }
        d.refocus();
    }

    /** Un adversaire du tournoi final a abandonné. */
    public static void duelWon(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        if (!d.running.containsKey(exam)) return;
        d.focus(exam);
        Quest.Step step = currentStep(d);
        if (step != null && step.type().equals("duel")) {
            d.progress++;
            if (d.progress >= step.count()) {
                com.evandouard.hxh.exam.ExamTournament.reset(player);
                advance(player);
            } else sync(player);
        }
        d.refocus();
    }

    /** Mort pendant l'Examen (réapparition hors de ses lieux) : l'épreuve est ratée. */
    public static void onRespawn(ServerPlayer player) {
        QuestData d = data(player);
        int[] st = d.stateOf(QuestRegistry.HUNTER_EXAM.toString());
        if (st != null && st[0] > 0 && d.examDeparture() == Long.MIN_VALUE
                && !com.evandouard.hxh.exam.ExamWorld.isExamLevel(player.level())
                && !d.examReturnDimension().isEmpty()) failExam(player);
    }

    /** Nouveau tirage de l'Examen en cours (commande) : retour à « trouver un guide ». */
    public static boolean redrawExam(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        Quest q = QuestRegistry.get(QuestRegistry.HUNTER_EXAM);
        if (q == null || !d.running.containsKey(exam)) return false;
        d.commit();
        drawPlan(player, d, q);
        d.setExamDeparture(Long.MIN_VALUE);
        d.running.put(exam, new int[]{0, 0});
        if (d.active.equals(exam)) {
            d.step = 0;
            d.progress = 0;
        }
        d.refocus();
        sync(player);
        return true;
    }

    /** Tire un nouveau parcours d'épreuves (début de quête, ou nouvel essai après un échec). */
    static void drawPlan(ServerPlayer player, QuestData d, Quest q) {
        List<String> trials = TrialPlan.draw(q, player.getRandom());
        int[] steps = TrialPlan.steps(q, trials);
        java.util.Set<String> sites = new java.util.LinkedHashSet<>();
        for (int i : steps) {
            com.evandouard.hxh.exam.ExamSite site = com.evandouard.hxh.exam.ExamSite.byId(q.steps().get(i).site());
            if (site != null) sites.add(site.id());
        }
        d.setPlan(q.id().toString(), trials, steps, sites);
    }

    /** Applique {@code action} à chaque quête en cours (curseur placé dessus), puis revient sur la quête suivie. */
    private static void forEachQuest(ServerPlayer player, java.util.function.Consumer<QuestData> action) {
        QuestData d = data(player);
        for (String id : new java.util.ArrayList<>(d.running.keySet())) {
            if (!d.running.containsKey(id)) continue;
            d.focus(id);
            action.accept(d);
            d.commit();
        }
        d.refocus();
    }

    /** Termine une quête sans passer par ses étapes (technique débloquée par le graphe) ; elle n'a pas à être commencée. */
    public static void completeSilently(ServerPlayer player, ResourceLocation questId) {
        QuestData d = data(player);
        String id = questId.toString();
        if (d.completed.contains(id) || QuestRegistry.get(questId) == null) return;
        d.commit();
        d.running.remove(id);
        d.completed.add(id);
        d.refocus();
        sync(player);
    }

    /** Démarre une quête si elle n'est ni en cours ni déjà terminée. Elle devient suivie si rien ne l'était. */
    public static boolean start(ServerPlayer player, ResourceLocation questId) {
        QuestData d = data(player);
        Quest q = QuestRegistry.get(questId);
        String id = questId.toString();
        if (q == null || d.running.containsKey(id) || d.completed.contains(id)) return false;
        d.commit();
        if (q.randomTrials()) drawPlan(player, d, q);
        d.running.put(id, new int[]{0, 0});
        d.tracked = id; // une quête qu'on commence passe en quête suivie
        d.refocus();
        player.sendSystemMessage(Component.translatable("message.hxh.quest_started",
                q.title(player)).withStyle(ChatFormatting.GOLD));
        com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.new_quest"),
                q.title(player), "!", com.evandouard.hxh.network.Hud.GOLD);
        sync(player);
        return true;
    }

    private static void say(ServerPlayer player, NpcEntity npc, String line) {
        say(player, npc, Component.translatable(line));
    }

    private static void say(ServerPlayer player, NpcEntity npc, Component line) {
        player.sendSystemMessage(Component.translatable("dialog.hxh.format",
                QuestRegistry.npcName(npc.npcId()).copy().withStyle(ChatFormatting.YELLOW), line));
    }

    /** Quiz posé et en attente de réponse : joueur → « quête#étape ». */
    private static final java.util.Map<java.util.UUID, String> QUIZ_ASKED = new java.util.HashMap<>();

    private static String quizKey(QuestData d) {
        return d.active + "#" + d.step;
    }

    /** Pose la question d'un quiz : réplique du PNJ et choix cliquables dans le chat. */
    private static void askQuiz(ServerPlayer player, NpcEntity npc, Quest q, Quest.Step step, QuestData d) {
        say(player, npc, q.question(step, player));
        for (int i = 0; i < step.options().size(); i++) {
            int n = i + 1;
            Component choice = Component.literal("  [" + n + "] ").withStyle(ChatFormatting.GOLD)
                    .append(q.option(step, i, player).copy().withStyle(ChatFormatting.WHITE))
                    .withStyle(st -> st.withClickEvent(new net.minecraft.network.chat.ClickEvent(
                                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/hunter exam answer " + n))
                            .withHoverEvent(new net.minecraft.network.chat.HoverEvent(
                                    net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT, Component.translatable("quest.hxh.quiz.click"))));
            player.sendSystemMessage(choice);
        }
        QUIZ_ASKED.put(player.getUUID(), quizKey(d));
        d.progress = 0;
        sync(player);
    }

    /**
     * Réponse au quiz en cours (choix n° {@code n}, à partir de 1). Une question « silence » se réussit en ne
     * répondant pas : toute réponse est fausse. Mauvaise réponse : il faut reparler au PNJ.
     */
    public static boolean answer(ServerPlayer player, int n) {
        QuestData d = data(player);
        for (String id : new java.util.ArrayList<>(d.runningQuests())) {
            d.focus(id);
            Quest q = activeQuest(d);
            Quest.Step step = currentStep(d);
            if (q == null || step == null || !step.type().equals("quiz")) continue;
            if (!quizKey(d).equals(QUIZ_ASKED.get(player.getUUID()))) continue;
            QUIZ_ASKED.remove(player.getUUID());
            if (step.answer().equals("kiriko")) {
                // Forêt des Kiriko : désigner la bête ; se tromper élimine
                if (com.evandouard.hxh.exam.KirikoForest.accuse(player, n)) {
                    advance(player);
                    d.refocus();
                    return true;
                }
                d.refocus();
                failExam(player);
                return false;
            }
            if (step.answer().equals("majority")) {
                // Tour de Trick, chemin de la majorité : les cinq votent, la majorité ouvre la porte
                com.evandouard.hxh.exam.TrickTower.vote(player, n);
                advance(player);
                d.refocus();
                return true;
            }
            boolean right = step.answer().equals("any") || step.answer().equals(String.valueOf(n));
            if (right) {
                player.sendSystemMessage(Component.translatable("dialog.hxh.format",
                        QuestRegistry.npcName(step.npc()).copy().withStyle(ChatFormatting.YELLOW), q.dialog(step, player)));
                advance(player);
            } else if (q.id().equals(QuestRegistry.HUNTER_EXAM)) {
                // À l'Examen, une mauvaise réponse élimine
                player.sendSystemMessage(Component.translatable("quest.hxh.quiz.wrong_exam").withStyle(ChatFormatting.RED));
                d.refocus();
                failExam(player);
                return false;
            } else {
                player.sendSystemMessage(Component.translatable("quest.hxh.quiz.wrong").withStyle(ChatFormatting.RED));
                d.progress = 0;
                sync(player);
            }
            d.refocus();
            return right;
        }
        d.refocus();
        return false;
    }

    /** Un message dans le chat pendant un quiz « silence » : c'est une réponse, donc une mauvaise. */
    public static void onChat(ServerPlayer player) {
        if (!QUIZ_ASKED.containsKey(player.getUUID())) return;
        Quest.Step step = currentStep(data(player));
        if (step != null && step.type().equals("quiz") && step.answer().equals("silence")) answer(player, 0);
    }

    /** Ticks passés trop loin du PNJ à suivre (par joueur). */
    private static final java.util.Map<java.util.UUID, Integer> LOST_TICKS = new java.util.HashMap<>();

    /** Un tick passé trop loin du guide : avertit, et renvoie true quand la limite est atteinte. */
    /** Examen : départ donné par le guide mais dirigeable pas encore pris (le candidat est encore hors des lieux). */
    public static boolean awaitingDeparture(ServerPlayer player, QuestData d) {
        // Le dirigeable du monde comme le salon de l'Examen : tant que le candidat n'a pas embarqué, il n'est pas distancé
        return d.examDeparture() != Long.MIN_VALUE;
    }

    private static boolean fallBehind(ServerPlayer player) {
        int lost = LOST_TICKS.merge(player.getUUID(), 1, Integer::sum);
        int limit = com.evandouard.hxh.HxHConfig.EXAM_LOST_SECONDS.get() * 20;
        if (lost >= limit) return true;
        if (lost % 20 == 1) {
            player.displayClientMessage(Component.translatable("message.hxh.quest_left_behind", (limit - lost) / 20 + 1)
                    .withStyle(ChatFormatting.RED), true);
        }
        return false;
    }

    /** Attente avant la téléportation de fin d'épreuve : on lit le message, on voit ce qui se passe (3,5 s). */
    public static final int TRIP_DELAY = 70;
    /** Kiriko démasqué : il faut voir la transformation et l'envol (6 s). */
    public static final int TRIP_DELAY_KIRIKO = 120;

    /**
     * Téléportation de fin d'épreuve après une courte attente, compte à rebours dans la barre d'action. Dans les
     * GameTests, tout de suite. Le joueur est retrouvé par son UUID (il a pu se reconnecter entre-temps).
     */
    /** Vrai pendant {@code /hunter quest skip} : téléportation immédiate. */
    public static boolean instantTrips = false;

    public static void tripLater(ServerPlayer player, int delay, java.util.function.Consumer<ServerPlayer> trip) {
        if (instantTrips || player.server instanceof net.minecraft.gametest.framework.GameTestServer || delay <= 0) {
            trip.accept(player);
            return;
        }
        java.util.UUID id = player.getUUID();
        net.minecraft.server.MinecraftServer server = player.server;
        for (int s = delay / 20; s >= 1; s--) {
            int left = s;
            com.evandouard.hxh.hatsu.NenTasks.later(delay - left * 20 + 1, () -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) p.displayClientMessage(Component.translatable("message.hxh.exam_trip_soon", left)
                        .withStyle(ChatFormatting.GOLD), true);
            });
        }
        com.evandouard.hxh.hatsu.NenTasks.later(delay, () -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) return;
            trip.accept(p);
            sync(p);
        });
    }

    /**
     * Épreuve ratée (distancé, passé par-dessus bord, mauvaise réponse…) : retour au point de départ, et l'examen
     * reprend à « trouver un guide », avec un nouveau tirage d'épreuves dans des lieux jamais vus.
     */
    public static void failExam(ServerPlayer player) {
        QuestData d = data(player);
        String exam = QuestRegistry.HUNTER_EXAM.toString();
        Quest q = QuestRegistry.get(QuestRegistry.HUNTER_EXAM);
        if (!d.running.containsKey(exam) || q == null) return;
        d.commit();
        drawPlan(player, d, q);
        d.setExamDeparture(Long.MIN_VALUE);
        d.running.put(exam, new int[]{0, 0});
        if (d.active.equals(exam)) {
            d.step = 0;
            d.progress = 0;
        }
        d.examFailedCenter = d.examCenter;
        LOST_TICKS.remove(player.getUUID());
        QUIZ_ASKED.remove(player.getUUID());
        com.evandouard.hxh.exam.ExamTournament.reset(player);
        com.evandouard.hxh.exam.TrickTower.stopClock(player);
        com.evandouard.hxh.exam.Exam288.reset(player);
        clearTrialItems(player);
        player.sendSystemMessage(Component.translatable("message.hxh.exam_failed").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.translatable("message.hxh.exam_failed_detail").withStyle(ChatFormatting.GRAY));
        d.refocus();
        tripLater(player, TRIP_DELAY, com.evandouard.hxh.exam.ExamTrips::returnHome);
        sync(player);
    }

    /**
     * Un candidat qui « meurt » dans le monde de l'Examen ne meurt pas : il est soigné, sorti de l'Examen (épreuve
     * ratée) et garde tous ses objets.
     * @return true si la mort doit être annulée
     */
    public static boolean leaveExamInsteadOfDying(ServerPlayer player) {
        if (!com.evandouard.hxh.exam.ExamTrips.enabled(player) || player.isCreative() || player.isSpectator()) return false;
        if (!com.evandouard.hxh.exam.ExamWorld.isExamLevel(player.level())) return false;
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.removeAllEffects();
        player.fallDistance = 0;
        player.setAirSupply(player.getMaxAirSupply());
        player.getFoodData().setFoodLevel(Math.max(player.getFoodData().getFoodLevel(), 10));
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        player.hurtMarked = true;
        player.sendSystemMessage(Component.translatable("message.hxh.exam_death_exit").withStyle(ChatFormatting.YELLOW));
        failExam(player);
        com.evandouard.hxh.exam.ExamTrips.returnHome(player);
        return true;
    }

    /** Clic droit sur un PNJ. */
    public static void onTalk(ServerPlayer player, NpcEntity npc) {
        QuestData d = data(player);
        // Un guide (Navigateur) lance l'Examen Hunter s'il n'est pas déjà en cours
        if (npc.npcId().equals("navigator") && !d.hunter && !d.running.containsKey(QuestRegistry.HUNTER_EXAM.toString())
                && !d.completed.contains(QuestRegistry.HUNTER_EXAM.toString())) {
            if (start(player, QuestRegistry.HUNTER_EXAM)) d.examCenter = npc.home().asLong();
        }
        // Forêt des Kiriko : examiner un des deux maris
        if (npc.npcId().startsWith("husband_")) {
            com.evandouard.hxh.exam.KirikoForest.examine(player, npc);
            return;
        }
        // Archéologue : coordonnées des sanctuaires de méditation
        if (npc.npcId().equals(com.evandouard.hxh.meditation.MeditationShrines.ARCHAEOLOGIST)) {
            com.evandouard.hxh.meditation.MeditationShrines.talk(player, npc);
            return;
        }
        // Guichetier d'aéroport : la destination s'ouvre, puis les vols cliquables
        if (npc.npcId().equals(com.evandouard.hxh.travel.AirTravel.CLERK)) {
            com.evandouard.hxh.travel.AirTravel.talk(player, npc);
            return;
        }
        // Le passeur d'un point de départ embarque le candidat pour son épreuve
        if (npc.npcId().equals("passeur")) {
            com.evandouard.hxh.exam.ExamDeparture.talk(player, npc);
            return;
        }
        // L'arbitre du hall d'une tranche de la Tour Céleste lance les combats
        if (npc.npcId().equals("referee")) {
            com.evandouard.hxh.arena.ArenaManager.talkToReferee(player, npc);
            return;
        }
        // L'hôtesse de la Tour Céleste inscrit (hall d'entrée, chaque tranche, 200e) et donne ses petites quêtes
        if (npc.npcId().equals("receptionist")) {
            com.evandouard.hxh.arena.ArenaManager.talkToReceptionist(player, npc);
        }
        // Une seule réplique par clic : la quête suivie d'abord, puis les autres quêtes en cours
        java.util.List<String> order = new java.util.ArrayList<>(d.runningQuests());
        if (order.remove(d.tracked)) order.add(0, d.tracked);
        for (String id : order) {
            d.focus(id);
            Quest q = activeQuest(d);
            Quest.Step step = currentStep(d);
            if (q != null && step != null && step.type().equals("quiz") && step.npc().equals(npc.npcId())) {
                d.tracked = id; // parler au PNJ d'une quête la fait suivre
                askQuiz(player, npc, q, step, d);
                d.refocus();
                return;
            }
            if (q != null && step != null && step.type().equals("talk") && step.npc().equals(npc.npcId())) {
                d.tracked = id; // parler au PNJ d'une quête la fait suivre
                wingTypeRemark(player, npc, q, step);
                say(player, npc, q.dialog(step, player));
                advance(player);
                d.refocus();
                return;
            }
            // Le maître pendant un entraînement : il dit où on en est et ce qu'il reste à faire
            if (q != null && step != null && q.startNpc().equals(npc.npcId())
                    && java.util.List.of("mastery", "nen_mode", "nen_sense", "nen_tree").contains(step.type())) {
                d.tracked = id;
                if (step.type().equals("mastery") && step.masteryTrained() != null) {
                    com.evandouard.hxh.data.Mastery m = step.masteryTrained();
                    int level = com.evandouard.hxh.stats.HunterStats.get(player).masteryLevel(m);
                    say(player, npc, Component.translatable("dialog.hxh.train_more",
                            Component.translatable(m.translationKey()), level, step.masteryGoal()));
                } else {
                    say(player, npc, Component.translatable("dialog.hxh.train_more_hold", q.objective(step, player)));
                }
                d.refocus();
                return;
            }
            // Apporter des objets au PNJ : ils sont pris de l'inventaire s'il y en a assez
            if (q != null && step != null && step.type().equals("bring") && step.npc().equals(npc.npcId())) {
                d.tracked = id; // parler au PNJ d'une quête la fait suivre
                net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.item()));
                int have = player.getInventory().countItem(item);
                if (have >= step.count()) {
                    int left = step.count();
                    for (int i = 0; i < player.getInventory().getContainerSize() && left > 0; i++) {
                        net.minecraft.world.item.ItemStack s = player.getInventory().getItem(i);
                        if (s.is(item)) {
                            int take = Math.min(left, s.getCount());
                            s.shrink(take);
                            left -= take;
                        }
                    }
                    say(player, npc, q.dialog(step, player));
                    advance(player);
                } else {
                    say(player, npc, Component.translatable("dialog.hxh.bring_missing", step.count() - have,
                            new net.minecraft.world.item.ItemStack(item).getHoverName()));
                }
                d.refocus();
                return;
            }
        }
        d.refocus();
        // Un PNJ qui donne une quête (start_npc) : elle démarre si ses prérequis sont faits
        boolean startedBatch = false;
        for (Quest q : QuestRegistry.all()) {
            String id = q.id().toString();
            if (!q.startNpc().equals(npc.npcId()) || d.running.containsKey(id) || d.completed.contains(id)) continue;
            if (!q.requires().stream().allMatch(r -> requirementMet(d, r))) continue;
            if (!startedBatch) say(player, npc, q.introDialog(player));
            start(player, q.id());
            if (!q.batch()) return;
            startedBatch = true; // Wing donne d'un coup toutes les quêtes de techniques avancées
        }
        if (startedBatch) return;
        String idle = com.evandouard.hxh.arena.ArenaManager.idleDialog(player, npc);
        say(player, npc, idle != null ? idle : "dialog.hxh." + npc.npcId() + ".idle");
    }

    /** La quête du guichet de la Tour Céleste démarre au premier passage. */
    public static void startArenaQuestIfNew(ServerPlayer player) {
        start(player, QuestRegistry.HEAVENS_ARENA);
    }

    /** Un mob tué par le joueur. */
    public static void onKill(ServerPlayer player, Entity killed) {
        forEachQuest(player, d -> killStep(player, d, killed));
    }

    private static void killStep(ServerPlayer player, QuestData d, Entity killed) {
        Quest.Step step = currentStep(d);
        if (step == null || !step.type().equals("kill")) return;
        ResourceLocation type = EntityType.getKey(killed.getType());
        if (!type.toString().equals(step.entity())) return;
        d.progress++;
        if (d.progress >= step.count()) advance(player);
        else sync(player);
    }

    /** Résultat d'un combat de la Tour Céleste (étapes « gagner N combats »). */
    /** Traque ou contrat rempli : étapes « blacklist_catch » / « contract_done ». */
    public static void onHuntDone(ServerPlayer player, boolean blacklist) {
        String type = blacklist ? "blacklist_catch" : "contract_done";
        forEachQuest(player, d -> {
            Quest.Step step = currentStep(d);
            if (step == null || !step.type().equals(type)) return;
            d.progress++;
            if (d.progress >= step.count()) advance(player);
            else sync(player);
        });
    }

    public static void onArenaResult(ServerPlayer player, boolean win) {
        forEachQuest(player, d -> arenaStep(player, d, win));
    }

    private static void arenaStep(ServerPlayer player, QuestData d, boolean win) {
        Quest.Step step = currentStep(d);
        if (step == null) return;
        if (step.type().equals("arena_win") && win) {
            d.progress++;
            if (d.progress >= step.count()) advance(player);
            else sync(player);
        } else if (step.type().equals("arena_floor")) {
            checkFloor(player);
        }
    }

    /** Étape « atteindre l'étage N » : validée dès que l'étage est atteint. */
    private static void checkFloor(ServerPlayer player) {
        QuestData d = data(player);
        Quest.Step step = currentStep(d);
        if (step == null || !step.type().equals("arena_floor")) return;
        if (d.arenaFloor >= step.count()) advance(player);
        else sync(player);
    }

    /** Coup de base donné (attaque basique, coup de pied) : prière de gratitude de la quête de Netero. */
    public static void onBaseStrike(ServerPlayer player) {
        if (data(player).running.isEmpty()) return;
        forEachQuest(player, d -> {
            Quest.Step step = currentStep(d);
            if (step != null && step.type().equals("prayer")) NeteroTraining.prayer(player, step, d);
        });
    }

    /** Chaque tick : étape « suivre un PNJ » (et vérification de l'étage atteint, chaque seconde). */
    public static void tick(ServerPlayer player) {
        com.evandouard.hxh.nen.NenTree.tick(player);
        if (data(player).running.isEmpty()) return;
        forEachQuest(player, d -> tickStep(player, d));
    }

    private static void tickStep(ServerPlayer player, QuestData d) {
        Quest.Step step = currentStep(d);
        if (step == null) return;
        // Ces deux étapes tournent en parallèle de l'Examen : avant les dangers des lieux (qui ne doivent pas être coupés par elles)
        // Découvrir la Tour Céleste : la voir de près (ou avoir déjà franchi son guichet)
        if (step.type().equals("arena_discover")) {
            if (player.tickCount % 20 == 0 && arenaDiscovered(player)) advance(player);
            return;
        }
        // Méditer près d'une pierre de méditation (sanctuaire) : le compteur avance seconde après seconde
        if (step.type().equals("stone_meditation")) {
            if (player.tickCount % 20 != 0) return;
            com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
            if (h.nenUnlocked()) { // déjà éveillé : rien à trouver
                advance(player);
                return;
            }
            if (h.meditating() && com.evandouard.hxh.meditation.MeditationShrines.stoneTier(player) > 0) {
                d.progress++;
                if (d.progress >= step.seconds()) advance(player);
                else sync(player);
            }
            return;
        }
        // Dangers des lieux de l'Examen (tempête, brouillard…)
        if (com.evandouard.hxh.exam.ExamWorld.isExamLevel(player.level()) && com.evandouard.hxh.exam.ExamHazards.tick(player, step, d)) return;
        // Quiz « silence » : la bonne réponse est de ne rien dire pendant le temps donné
        if (step.type().equals("quiz") && step.answer().equals("silence") && quizKey(d).equals(QUIZ_ASKED.get(player.getUUID()))) {
            d.progress++;
            if (d.progress >= Math.max(1, step.seconds()) * 20) {
                QUIZ_ASKED.remove(player.getUUID());
                player.sendSystemMessage(Component.translatable("dialog.hxh.format",
                        QuestRegistry.npcName(step.npc()).copy().withStyle(ChatFormatting.YELLOW), activeQuest(d).dialog(step, player)));
                advance(player);
            } else if (player.tickCount % 20 == 0) sync(player);
            return;
        }
        // Atteindre un point de la route du lieu (Tour de Trick : trappe, sortie) ; avec « seconds », compte à rebours
        if (step.type().equals("waypoint")) {
            d.progress++;
            // l'horloge de la tour court depuis l'annonce de Lippo (paris perdus compris)
            int tower = com.evandouard.hxh.exam.TrickTower.elapsedTicks(player);
            if (tower >= 0 && step.seconds() > 0) d.progress = tower;
            if (com.evandouard.hxh.exam.TrickTower.reached(player, step.count())) {
                if (step.seconds() > 0) com.evandouard.hxh.exam.TrickTower.stopClock(player);
                advance(player);
            } else if (step.seconds() > 0 && d.progress >= step.seconds() * 20) {
                com.evandouard.hxh.exam.TrickTower.stopClock(player);
                player.sendSystemMessage(Component.translatable("exam.hxh.tower_time").withStyle(ChatFormatting.RED));
                failExam(player);
            } else if (d.progress % 20 == 0) sync(player);
            return;
        }
        // 288e Examen : assommer toute la meute avant la fin du temps
        if (step.type().equals("knockout")) {
            com.evandouard.hxh.exam.Exam288.tick(player, step, d);
            return;
        }
        // Jeu de la balle de Netero : le temps est compté
        if (step.type().equals("ball")) {
            com.evandouard.hxh.exam.NeteroBall.tick(player, step);
            return;
        }
        // Quête de Netero (soin) : paumes de Kannon, méditation blessé
        if (step.type().equals("kannon")) {
            NeteroTraining.kannon(player, step, d);
            return;
        }
        if (step.type().equals("wounded_meditation")) {
            if (player.tickCount % 20 == 0) NeteroTraining.woundedMeditation(player, step, d);
            return;
        }
        // Tournoi final : un adversaire après l'autre
        if (step.type().equals("duel")) {
            com.evandouard.hxh.exam.ExamTournament.tick(player, step, d);
            return;
        }
                // Tenir bon (tempête sur le pont…) : le compteur avance tant qu'on reste debout dans le lieu
        if (step.type().equals("survive")) {
            d.progress++;
            if (d.progress >= step.seconds() * 20) advance(player);
            else if (player.tickCount % 20 == 0) sync(player);
            return;
        }
        // Plaques de l'île de Zevil : 3 points pour sa plaque et celle de sa cible, 1 pour les autres
        if (step.type().equals("points") && player.tickCount % 20 == 0) {
            d.progress = com.evandouard.hxh.exam.ExamHazards.platePoints(player);
            if (d.progress >= step.count()) advance(player);
            else sync(player);
            return;
        }
        if (step.type().equals("arena_floor") && player.tickCount % 20 == 0 && d.arenaFloor >= step.count()) {
            advance(player);
            return;
        }
        // Inscription au 200e : validée même si elle a eu lieu avant d'arriver à cette étape
        if (step.type().equals("arena_register_200") && player.tickCount % 20 == 0 && d.registered200()) {
            advance(player);
            return;
        }
        // Technique avancée : la quête se termine dès que le graphe du Nen l'a débloquée
        if (step.type().equals("nen_tree") && player.tickCount % 20 == 0) {
            com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
            if (h.learned(step.mode())) advance(player);
            return;
        }
        // Entraînement au Nen : atteindre un niveau de maîtrise (validé même s'il est déjà atteint)
        if (step.type().equals("mastery") && player.tickCount % 20 == 0) {
            com.evandouard.hxh.data.Mastery m = step.masteryTrained();
            int level = m == null ? 0 : com.evandouard.hxh.stats.HunterStats.get(player).masteryLevel(m);
            int goal = step.masteryGoal();
            if (level >= goal) {
                advance(player);
            } else if (level != d.progress) {
                d.progress = level;
                sync(player);
            }
            return;
        }
        // Entraînement au Nen : tenir une posture / un sens, ou attendre un état (éveil, divination, Hatsu)
        if (player.tickCount % 20 == 0 && (step.type().equals("nen_mode") || step.type().equals("nen_sense")
                || step.type().equals("nen_flag"))) {
            com.evandouard.hxh.data.HunterData h = com.evandouard.hxh.stats.HunterStats.get(player);
            boolean ok = switch (step.type()) {
                case "nen_mode" -> h.mode().id().equals(step.mode());
                case "nen_sense" -> step.mode().equals("gyo") ? h.gyo() : h.en();
                default -> switch (step.mode()) {
                    case "unlocked" -> h.nenUnlocked();
                    case "revealed" -> h.nenRevealed();
                    default -> h.hasKit();
                };
            };
            if (step.type().equals("nen_flag")) {
                if (ok) advance(player);
                return;
            }
            int[] st = d.running.get(d.active);
            if (ok && st != null) {
                d.progress++;
                if (d.progress >= step.seconds()) advance(player);
                else sync(player);
            }
            return;
        }
        // Aller à un endroit
        if (step.type().equals("reach") && step.pos() != null && player.tickCount % 10 == 0) {
            double[] p = step.pos();
            if (player.distanceToSqr(p[0], p[1], p[2]) <= step.radius() * step.radius()) advance(player);
            return;
        }
        // Apporter des objets : le compteur suit l'inventaire
        if (step.type().equals("bring") && player.tickCount % 20 == 0) {
            sync(player);
            return;
        }
        if (!step.type().equals("follow")) return;
        // Pas encore monté dans le dirigeable : l'examinateur n'est pas là, ce n'est pas être distancé
        if (awaitingDeparture(player, d)) {
            LOST_TICKS.remove(player.getUUID());
            return;
        }
        NpcEntity npc = findNpc(player, step.npc(), 96);
        if (npc == null) {
            // Hors de portée : c'est être distancé
            if (fallBehind(player)) failExam(player);
            return;
        }
        // Vitesse réglable (≈ Vitesse I par défaut) : le modificateur de déplacement agit au carré chez les mobs
        double attr = npc.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        double speed = Math.sqrt(com.evandouard.hxh.HxHConfig.EXAM_MARATHON_SPEED.get()) / Math.max(0.01, attr);

        boolean arrived = false;
        if (!npc.route().isEmpty()) {
            // Parcours posé par des repères numérotés : le dernier point est l'arrivée
            int i = Math.min(npc.routeIndex(), npc.route().size() - 1);
            BlockPos target = npc.route().get(i);
            if (npc.blockPosition().distSqr(target) <= 2.5 * 2.5) {
                if (i >= npc.route().size() - 1) arrived = true;
                else npc.setRouteIndex(i + 1);
            }
            if (!arrived && (npc.getNavigation().isDone() || player.tickCount % 20 == 0)) {
                BlockPos t = npc.route().get(Math.min(npc.routeIndex(), npc.route().size() - 1));
                npc.walkTo(Vec3.atBottomCenterOf(t), speed);
            }
        } else if (npc.getNavigation().isDone()) {
            // Sans parcours : il avance vers des points successifs autour de chez lui
            double angle = player.getRandom().nextDouble() * Math.PI * 2;
            double radius = 12 + player.getRandom().nextDouble() * 10;
            Vec3 home = Vec3.atBottomCenterOf(npc.home().equals(BlockPos.ZERO) ? npc.blockPosition() : npc.home());
            npc.walkTo(home.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius), speed);
        }

        if (player.distanceTo(npc) <= step.maxDistance()) {
            LOST_TICKS.remove(player.getUUID());
            d.progress++;
            boolean done = npc.route().isEmpty() ? d.progress >= step.seconds() * 20 : arrived;
            if (done) {
                npc.getNavigation().stop();
                advance(player);
                return;
            }
        } else if (fallBehind(player)) {
            npc.resetRoute();
            failExam(player);
            return;
        }
        if (player.tickCount % 20 == 0) sync(player);
    }

    @Nullable
    public static NpcEntity findNpc(ServerPlayer player, String npcId, double range) {
        List<NpcEntity> list = player.level().getEntitiesOfClass(NpcEntity.class,
                player.getBoundingBox().inflate(range), n -> n.npcId().equals(npcId));
        NpcEntity best = null;
        for (NpcEntity n : list) if (best == null || n.distanceTo(player) < best.distanceTo(player)) best = n;
        return best;
    }

    /**
     * Wing commente le type de Nen qu'on lui annonce (ce que ça implique, et sa surprise pour une Spécialisation)
     * avant de dire que le choix du Hatsu est définitif.
     */
    private static void wingTypeRemark(ServerPlayer player, NpcEntity npc, Quest q, Quest.Step step) {
        if (!q.id().getPath().equals("nen_4b_hatsu") || !step.id().equals("learn")) return;
        com.evandouard.hxh.data.NenType type = com.evandouard.hxh.stats.HunterStats.get(player).nenType();
        if (type == null) return;
        say(player, npc, Component.translatable("dialog.hxh.wing.type_remark." + type.id()));
    }

    /** Termine l'étape en cours (récompenses), passe à la suivante ou termine la quête. */
    public static void advance(ServerPlayer player) {
        QuestData d = data(player);
        Quest q = activeQuest(d);
        Quest.Step step = currentStep(d);
        if (q == null || step == null) return;
        giveRewards(player, d, step);
        if (step.type().equals("duel")) com.evandouard.hxh.exam.ExamTournament.reset(player);
        if (step.type().equals("ball")) com.evandouard.hxh.exam.NeteroBall.drop(player);
        if (step.type().equals("knockout")) com.evandouard.hxh.exam.Exam288.reset(player);
        if (step.trial().equals("tour") && step.npc().equals("lippo")) com.evandouard.hxh.exam.TrickTower.startClock(player);
        d.step++;
        d.progress = 0;
        List<Quest.Step> steps = steps(d, q);
        if (d.step >= steps.size()) {
            d.completed.add(d.active);
            d.running.remove(d.active);
            d.active = "";
            d.step = 0;
            if (!step.trial().isEmpty()) clearTrialItems(player);
            player.sendSystemMessage(Component.translatable("message.hxh.quest_completed",
                    q.title(player)).withStyle(ChatFormatting.GOLD));
            // Fin d'un voyage (Examen) : retour là d'où l'on était parti, après le temps de lire
            tripLater(player, step.trial().isEmpty() ? 0 : TRIP_DELAY, com.evandouard.hxh.exam.ExamTrips::returnHome);
            com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.quest_done"),
                    q.title(player), "★", com.evandouard.hxh.network.Hud.GOLD);
        } else {
            Quest.Step next = steps.get(d.step);
            // Nouvelle épreuve : annoncée, et on y va par son dirigeable (à pied jusqu'à lui)
            boolean newTrial = !next.trial().isEmpty() && !next.trial().equals(step.trial());
            if (newTrial || (!step.trial().isEmpty() && !next.trial().equals(step.trial()))) clearTrialItems(player);
            com.evandouard.hxh.exam.ExamSite site = com.evandouard.hxh.exam.ExamSite.byId(next.site());
            boolean real = com.evandouard.hxh.exam.ExamTrips.enabled(player);
            // En vrai jeu, l'épreuve n'est annoncée qu'à l'embarquement (avant, l'objectif est d'aller au dirigeable)
            boolean deferred = real && newTrial;
            if (newTrial && !deferred) announceTrial(player, d, q, steps, d.step);
            // attente seulement en sortant d'une épreuve (pas quand le guide donne le premier dirigeable)
            int delay = d.step == 1 ? 0 : step.site().equals("kiriko") ? TRIP_DELAY_KIRIKO : TRIP_DELAY;
            if (real && newTrial) {
                // Épreuve réussie : retour au salon du dirigeable, d'où l'hôtesse fait embarquer pour la suivante
                if (d.step == 1) {
                    // Le guide (1re étape de l'Examen) donne le premier dirigeable, dans le monde
                    tripLater(player, delay, p -> {
                        com.evandouard.hxh.exam.ExamTrips.returnHome(p);
                        BlockPos dep = com.evandouard.hxh.exam.ExamDeparture.create(p, p.blockPosition());
                        if (dep != null) p.sendSystemMessage(Component.translatable("exam.hxh.departure", dep.getX(), dep.getZ(),
                                (int) Math.sqrt(dep.distSqr(p.blockPosition()))).withStyle(ChatFormatting.GOLD));
                    });
                } else {
                    tripLater(player, delay, com.evandouard.hxh.exam.ExamDeparture::toLobby);
                }
            } else if (site == com.evandouard.hxh.exam.ExamSite.HALL && step.site().equals("zaban")
                    && com.evandouard.hxh.exam.ExamWorld.isExamLevel(player.level())
                    && com.evandouard.hxh.exam.ExamHazards.siteAt(player.blockPosition()) == com.evandouard.hxh.exam.ExamSite.ZABAN) {
                // Zaban : on descend au hall par la salle qui s'enfonce (ExamHazards), pas par téléportation
            } else if (site != null) {
                // Dans une même épreuve, on passe d'un lieu à l'autre par ses transports (bateau, ascenseur…)
                d.markExamVisited(site.id(), d.examInstance(site.id()));
                int instance = d.examInstance(site.id());
                boolean follow = next.type().equals("follow");
                String guideId = next.npc();
                tripLater(player, delay, p -> {
                    com.evandouard.hxh.exam.ExamTrips.sendTo(p, site, instance);
                    // le guide de l'étape suivante repart de zéro une fois qu'on est arrivé
                    if (follow) {
                        NpcEntity guide = findNpc(p, guideId, 96);
                        if (guide != null) guide.resetRoute();
                        LOST_TICKS.remove(p.getUUID());
                    }
                });
            }
            if (!deferred) com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.new_step"),
                    q.objective(next, player), "!", com.evandouard.hxh.network.Hud.GOLD);
            if (next.type().equals("follow")) {
                NpcEntity guide = findNpc(player, next.npc(), 96);
                if (guide != null) guide.resetRoute();
                LOST_TICKS.remove(player.getUUID());
            }
        }
        sync(player);
    }

    /** Épreuve « intermédiaire » (non comptée) : le jeu de la balle de Netero. */
    public static final String BALL_TRIAL = "balle";

    /** Fin d'une épreuve (réussie, ratée) : on rend ce qui appartient à l'Examen (balle de Netero, or en trop de l'épave). */
    public static void clearTrialItems(ServerPlayer player) {
        com.evandouard.hxh.exam.NeteroBall.takeBack(player);
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(com.evandouard.hxh.registry.ModItems.SUNKEN_COIN.get())) inv.setItem(i, ItemStack.EMPTY);
    }

    /** Embarquement : l'épreuve en cours est annoncée (« Épreuve n/N ») et son objectif affiché. */
    public static void announceCurrentTrial(ServerPlayer player) {
        QuestData d = data(player);
        Quest q = QuestRegistry.get(QuestRegistry.HUNTER_EXAM);
        int[] st = d.stateOf(QuestRegistry.HUNTER_EXAM.toString());
        if (q == null || st == null) return;
        List<Quest.Step> steps = steps(d, q);
        if (st[0] >= steps.size() || steps.get(st[0]).trial().isEmpty()) return;
        announceTrial(player, d, q, steps, st[0]);
        com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.new_step"),
                q.objective(steps.get(st[0]), player), "!", com.evandouard.hxh.network.Hud.GOLD);
    }

    /** « Épreuve n/N : … — lieu (x, z) » au début de chaque épreuve tirée. */
    private static void announceTrial(ServerPlayer player, QuestData d, Quest q, List<Quest.Step> steps, int index) {
        String trial = steps.get(index).trial();
        // Le jeu de la balle de Netero n'est pas une épreuve comptée : une pause dans le dirigeable
        if (trial.equals(BALL_TRIAL)) {
            player.sendSystemMessage(Component.translatable("exam.hxh.trial_special",
                    Component.translatable("exam.hxh.trial." + trial)).withStyle(ChatFormatting.AQUA));
            return;
        }
        List<String> order = new java.util.ArrayList<>(d.planTrials(q.id().toString()));
        order.remove(BALL_TRIAL);
        int n = order.indexOf(trial) + 1;
        com.evandouard.hxh.exam.ExamSite site = null;
        for (int i = index; i < steps.size() && steps.get(i).trial().equals(trial) && site == null; i++)
            site = com.evandouard.hxh.exam.ExamSite.byId(steps.get(i).site());
        Component name = Component.translatable("exam.hxh.trial." + trial);
        Component msg = site == null
                ? Component.translatable("exam.hxh.trial_next", n, order.size(), name)
                : Component.translatable("exam.hxh.trial_next_at", n, order.size(), name,
                        Component.translatable("exam.hxh.site." + site.id()));
        player.sendSystemMessage(msg.copy().withStyle(ChatFormatting.AQUA));
    }

    private static void giveRewards(ServerPlayer player, QuestData d, Quest.Step step) {
        if (!step.rewardItem().isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(step.rewardItem());
            Item item = id == null ? null : BuiltInRegistries.ITEM.get(id);
            if (item != null) {
                ItemStack stack = new ItemStack(item);
                if (!player.getInventory().add(stack)) player.drop(stack, false);
            }
        }
        if (step.rewardJenny() > 0) {
            d.jenny += step.rewardJenny();
            player.sendSystemMessage(Component.translatable("message.hxh.jenny_gained", step.rewardJenny(), d.jenny)
                    .withStyle(ChatFormatting.YELLOW));
        }
        // Capacités du Nen apprises auprès du maître ; « heal » = le soin par le Nen (quête de Netero)
        for (String a : step.rewardLearn()) {
            if (a.startsWith("join:")) {
                // « join:<organisation> » : on rejoint une organisation (Brigade Fantôme, Association…)
                com.evandouard.hxh.org.Organizations.join(player, a.substring(5));
                continue;
            }
            if (a.equals("heal")) {
                com.evandouard.hxh.stats.HunterStats.get(player).setHealUnlocked(true);
                com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.learned"),
                        Component.translatable("ability.hxh.heal"), "★", com.evandouard.hxh.network.Hud.BLUE);
                continue;
            }
            com.evandouard.hxh.nen.NenLearning.Ability ability = com.evandouard.hxh.nen.NenLearning.Ability.byId(a);
            if (ability != null && com.evandouard.hxh.stats.HunterStats.get(player).learn(a)) {
                com.evandouard.hxh.network.Hud.toast(player, Component.translatable("hud.hxh.toast.learned"),
                        Component.translatable(ability.translationKey()), "★", com.evandouard.hxh.network.Hud.BLUE);
            }
        }
        if (step.rewardHunter()) {
            d.hunter = true;
            player.sendSystemMessage(Component.translatable("message.hxh.became_hunter").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
    }

    /** Envoie au client ce qu'il faut afficher dans le suivi de quête. */
    public static void sync(ServerPlayer player) {
        QuestData d = data(player);
        d.commit();
        // Toujours la quête suivie, même pendant le traitement d'une autre quête
        ResourceLocation trackedId = ResourceLocation.tryParse(d.tracked);
        if (!d.running.containsKey(d.tracked)) {
            trackedId = d.running.isEmpty() ? null : ResourceLocation.tryParse(d.running.keySet().iterator().next());
        }
        Quest q = trackedId == null ? null : QuestRegistry.get(trackedId);
        int[] st = q == null ? null : d.running.get(q.id().toString());
        List<Quest.Step> qs = q == null ? List.of() : steps(d, q);
        Quest.Step step = st == null || st[0] >= qs.size() ? null : qs.get(st[0]);
        if (q == null || step == null) {
            // Pas de quête suivie, mais un contrat en cours : bulle du contrat, avec la boussole vers la cible
            String target = com.evandouard.hxh.contract.Contracts.activeName(player);
            BlockPos at = com.evandouard.hxh.contract.Contracts.targetPos(player);
            if (target != null && at != null) {
                boolean bl = com.evandouard.hxh.contract.Contracts.activeIsBlacklist(player);
                com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(
                        Component.translatable(bl ? "hud.hxh.contract_bubble.blacklist" : "hud.hxh.contract_bubble.zoldyck"),
                        Component.translatable("hud.hxh.contract_bubble.step", target), 0, 0, at.asLong()));
                return;
            }
            com.evandouard.hxh.network.HxHNetwork.sendTo(player, QuestStatusPayload.NONE);
            return;
        }
        int progress = switch (step.type()) {
            case "follow", "survive", "kannon" -> st[1] / 20;
            case "quiz" -> step.answer().equals("silence") ? st[1] / 20 : 0;
            case "arena_floor" -> Math.min(d.arenaFloor, step.count());
            case "bring" -> Math.min(step.count(), player.getInventory().countItem(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.item()))));
            default -> st[1];
        };
        // Examen : trouver un guide (on dit où il attend)
        if (q.id().equals(QuestRegistry.HUNTER_EXAM) && step.npc().equals("navigator") && step.type().equals("talk")) {
            var examData = com.evandouard.hxh.exam.ExamSavedData.get(player.server.overworld());
            long nav = examData.navigator();
            if (nav != Long.MIN_VALUE && examData.navigatorHxh() && !player.level().dimension().equals(com.evandouard.hxh.airship.Airship.WORLD)) {
                // Le guide est dans le monde HxH : des coordonnées d'un autre monde ne mèneraient nulle part
                com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(q.title(player),
                        Component.translatable("exam.hxh.guide_other_world"), 0, 0, QuestStatusPayload.NO_TARGET));
                return;
            }
            if (nav != Long.MIN_VALUE) {
                BlockPos g = BlockPos.of(nav);
                com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(q.title(player),
                        Component.translatable("exam.hxh.guide_objective", g.getX(), g.getZ(), regionTail(g.getX(), g.getZ())), 0, 0, g.asLong()));
                return;
            }
        }
        // Examen : point de départ donné par le guide, pas encore rejoint
        if (q.id().equals(QuestRegistry.HUNTER_EXAM) && d.examDeparture() != Long.MIN_VALUE
                && !com.evandouard.hxh.exam.ExamWorld.isExamLevel(player.level())) {
            BlockPos dep = BlockPos.of(d.examDeparture());
            com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(q.title(player),
                    Component.translatable("exam.hxh.departure_objective", dep.getX(), dep.getZ(), regionTail(dep.getX(), dep.getZ())), 0, 0, dep.asLong()));
            return;
        }
        // Inscription en attente : même objectif que le refus de l'arbitre
        String[] pending = isArenaQuest(q) ? com.evandouard.hxh.arena.ArenaManager.pendingObjective(d) : null;
        if (pending != null) {
            Component pend = pending[1].isEmpty() ? Component.translatable(pending[0]) : Component.translatable(pending[0], pending[1]);
            com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(q.title(player), pend, 0, 0));
            return;
        }
        com.evandouard.hxh.network.HxHNetwork.sendTo(player, new QuestStatusPayload(q.title(player), q.objective(step, player), progress, step.goal(),
                compassTarget(player, step)));
    }

    /** « , Région » à coller derrière des coordonnées (vide si le point est en mer ou hors carte). */
    public static Component regionTail(int x, int z) {
        char c = com.evandouard.hxh.world.HxHWorldMap.get().cellAt(x, z);
        if ("mksKobprhweng".indexOf(c) < 0) return Component.empty();
        return Component.literal(", ").append(Component.translatable("airship.hxh.region." + c));
    }

    /** Position que la boussole de quête doit pointer pour cette étape, ou {@link QuestStatusPayload#NO_TARGET}. */
    public static long compassTarget(ServerPlayer player, Quest.Step step) {
        if (step.type().equals("reach") && step.pos() != null) {
            return BlockPos.containing(step.pos()[0], step.pos()[1], step.pos()[2]).asLong();
        }
        if (step.type().equals("contract_done") || step.type().equals("blacklist_catch")) {
            BlockPos c = com.evandouard.hxh.contract.Contracts.targetPos(player);
            if (c != null) return c.asLong();
        }
        return QuestStatusPayload.NO_TARGET;
    }

    /**
     * Valide l'étape « custom » en cours d'une quête (pour le code qui gérera plus tard ces conditions, ou
     * {@code /hunter quest validate}).
     * @return true si l'étape était bien une étape « custom » en cours
     */
    public static boolean completeCustom(ServerPlayer player, ResourceLocation questId) {
        QuestData d = data(player);
        if (!d.running.containsKey(questId.toString())) return false;
        d.focus(questId.toString());
        Quest.Step step = currentStep(d);
        boolean ok = step != null && step.type().equals("custom");
        if (ok) advance(player);
        d.refocus();
        sync(player);
        return ok;
    }

    /** Quête de la Tour Céleste (son objectif peut être remplacé par une inscription en attente). */
    public static boolean isArenaQuest(Quest q) {
        return q.id().getPath().equals("heavens_arena");
    }
}
