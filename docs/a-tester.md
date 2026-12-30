# À tester (ajouts non vérifiés)

## Semaine du 26 nov au 3 déc (dernier run vert : 2772542f, 356 GameTests + scénario client + monde créé par les menus)
Pour chaque ligne : **quoi faire** → **ce qui doit se passer**.

### Jajanken et village (3 déc, nuit)
- [ ] Jajanken : la boule de charge est dans la main (bas-droite de l'écran), visible même en regardant le sol ; le bras recule pendant la charge (même pose que la frappe chargée).
- [ ] Jajanken : charge pleine = plus de dégâts et explosion plus grosse qu'une demi-charge (×0,5 relâché aussitôt, ×1,5 à pleine charge, en plus de l'aura dépensée). Note : avec 100 d'aura max, la charge s'arrête avant le maximum.
- [ ] Gon (ou n'importe qui) qui charge Pierre / Pierre ultime / coup chargé et prend des dégâts > 0 : la charge est annulée, rien n'est lancé, demi-recharge. Dégâts à 0 : pas d'interruption.
- [ ] Village de l'île de la Baleine : posé sur le relief (30e centile de la hauteur sur l'emprise, fondations jusqu'au sol solide, 16 blocs max) au lieu d'une plateforme flottante. À vérifier aussi pour les autres lieux (Kukuroo, etc.).

### Lot du 3 déc (soir)
- [ ] `/hunter family set ` + Tab : propose les familles (et `none`).
- [ ] Chaîne voleuse : sans serment Temps de l'Empereur, vole seulement ~15 % de l'aura de la cible ; avec le serment, la moitié + une technique pendant 2 min.
- [ ] Hisoka : insensible à la peur (passif « Sang-froid »). Cartes : appui bref = 1 carte ; maintenir puis relâcher = éventail de 3 à 7 cartes.
- [ ] Chain Jail sur une cible à ≤ 20 % de vie : message « Appuie encore sur [touche] pour activer le Jugement » 4 s ; réappuyer lance la Chaîne du jugement (sans la chercher dans la liste).
- [ ] Gon (et tout personnage GeckoLib, Mike) : chiffres rouges/verts maintenant visibles (soins +N verts).
- [ ] Mob sans aura (0) ou en Zetsu / prison Chain Jail : plus d'aura visible autour de lui ; en prison il ne peut pas sortir du Zetsu.
- [ ] Mike : la tête ne doit plus faire de mouvements bizarres (correction du saut ±180° ; non confirmée sans repro, à vérifier en jeu).

### Combat des personnages (2-3 déc)
- **Kurapika, Chain Throw** : lancer plusieurs fois → alterne un *tir droit* (un seul ennemi, 11 dégâts, ne traverse pas) et un *fouet de gauche à droite* (arc de 70°, 5 dégâts à tous, la chaîne balaie visiblement). Chaînes visibles seulement avec le Gyo, sauf pour leur lanceur.
- **Kurapika, Chain Jail / Grab** : appui bref = prise à bascule ; **maintenu accroupi** = on porte la cible, en se relevant on la projette (dégâts au mur). Prison (Zetsu irréversible) sur une cible sans Nen débloqué ou sous 15 % d'aura. Joueur pris : s'évade en martelant.
- **Kurapika, Chaîne voleuse** → vole la technique sélectionnée de la cible 60 s (elle ne peut plus la lancer). **Chaîne sacrée** soigne le mob/joueur en face. **Jugement** exige Chain Jail.
- **Hisoka, Bungee Gum** → second clic sur un autre mob = les relie ; accroupi sur un bloc = ancre ; **maintenu** : porter puis projeter ; un joueur collé se libère en martelant le saut. **Renvoi de projectile** : masse d'aura stable dans les mains, flash seulement quand quelque chose rebondit ; renvoie aussi les petits objets lancés.
- **Leorio, Charged Remote Punch** → maintenir pour charger, relâcher pour frapper (portée 14, plus fort si chargé, plaquage au sol + onde).
- **Netero** → Main zéro en faisceau 5 s ; 99e main : la statue tient la cible 2,5 s ; Pray and Strike sans statue contre une cible lente ; statue agrandie.
- **Killua** → Yoyo Strike en yoyo de Nen (fil + disque) ; éclairs néon + tonnerre à la recharge ; contour bleu néon en Godspeed ; poing électrique refusé hors Godspeed.
- **Cheadle** → Quarantaine : vrais blocs de Nen indestructibles, blocs d'origine restitués, cible sans téléportation tant que le cube tient ; bistouri de Nen.
- **Pitou** → Bond en saut de renard ; **Marionnette** : *durée illimitée, 5 au plus* (la 6e défait la 1re), marionnette plus grande sur petits mobs ; **Terpsichora** (fils d'aura) : 5 cibles, infinie, fils jusqu'à la libération.
- **Doctor Blythe** : un joueur soigne un mob pacifique (capture CI) ; *sur un autre joueur : non reproduit en jeu*, dis-moi les conditions si ça échoue.

### Contrôle et équipes
- **Illumi, aiguille de contrôle** (mobs et joueurs, 5 cibles, durée infinie) : un joueur contrôlé devient spectateur, son corps (double) reste, il se libère en martelant (barre à l'écran) ; le corps s'use (1 PV/s) ; rejouable après libération.
- **Équipe du maître** : l'entité contrôlée *perd ses organisations d'origine* et prend celles du maître ; le maître et sa brigade ne s'attaquent pas ; elle les retrouve à la libération.
- **Mobs contrôlés** : ils suivent leur maître (marchent au-delà de 6 blocs, le rejoignent au-delà de 24), défendent contre ce qui le frappe, sinon attaquent l'hostile le plus proche.
- **Illumi, métamorphose (aiguilles)** : debout = résistance + force 15 s. **Accroupi, appui bref sur une cible = copie en mémoire** (message « Copié »), **accroupi maintenu 1,5 s = applique la copie** 60 s (physique du modèle copié + ses organisations, message « Tu as pris l'apparence de … »). Appui bref sans cible déguisé = reprend sa forme. Un Gyo de maîtrise ≥ 80 voit la vraie forme. *À regarder en jeu : animation de marche du modèle copié, copie d'un joueur (peau).*

### Divers combat / interface
- **Coup de pied** : vers le bas = cratère (pas de tunnel) ; sinon tunnel = un quart de la course restante. *Règle à confirmer : 25 ou 12,5 blocs ?*
- **Mobs rapides** : vitesse réduite hors combat, pleine en combat. Dégâts du passif d'Hisoka en rose. **Gyo 50** : durée restante des effets d'une cible + étiquette (niveau, vie, armure) *aussi sur Gon/Killua et tous les personnages GeckoLib*.
- **Menu des techniques (K)** : choisir la technique active, retirer une technique ajoutée/copiée, liste noire ; en créatif, ajout libre.
- **Animations de combat** à la Epic Fight (joueurs, PNJ, personnages GeckoLib) ; poses de méditation et de prière de Netero.

### Monde HxH (26-28 nov, 2 déc)
- **Plages** : biome `hxh:beach` *sans grottes ni failles* (2-3 déc) ; plages seulement près de la mer.
- **Monde ×20** (échelle unique), îles remodelées (Greed Island, Baleine, Baleine Noire), pas de lacs de lave en surface, biomes d'après les descriptions (désert autour de la Cité Météore, jungle au pied de Kukuroo), plus de structures vanilla.
- **Lieux ébauchés** : QG de la Mafia, Masadora, Padokea, Gorteau Est (palais), village de l'île de la Baleine ; villes de Greed Island, Yorknew résidentiel.
- **Dirigeable** : billets selon la distance, deux cartes (Continent Noir connu), arrivée dans un lieu bâti, sans plateforme parasite. **Minimap** (touche M, zoom +/-, réglages au carnet), région à côté des coordonnées, guide d'examen au village de la Baleine.
- **Commande** `/hunter world hxh|normal` (mémoire de position). **Succès** : licence, monstres, Nen, Tour, régions, fabrication, achat.
- **Organisations** multiples, « Utilisateurs de Nen » automatique, Fourmis-Chimères hostiles à vue, solidarité des membres attaqués. **Peur** : accès de panique (zoom par à-coups, vision en tunnel).

### Personnages et modèles (26-29 nov)
- Modèles GeckoLib : bestiaire (renard-ours, Mike refait d'après l'anime 2011, Great Stamp, aigle-araignée, Kiriko, singe, fourmi), invocations (Cookie, démons de Razor, soldats de fumée, Blinky, clown de Kite, bombe de Genthru), nouveaux PNJ (Shizuku, Franklin, Tsezguerra, Botobai, Bushidora, Gotoh, Satotz, Canary, Alluka, Hanzo, Tonpa), gardes royaux et Roi refaits, passe « ressemblance ≥ 18 » sur ~35 personnages.
- 19 techniques de la fiche d'Evan ajoutées le 29 nov (électricité/taser de Killua, Garde royale et Nen post mortem de Pitou, En de Nobunaga, Archéologue de Ging, Piège élastique, protocole de quarantaine, Soins renforcés…), Hakoware à 10 %. 41 techniques ont un rendu visuel propre.

### Ce que la CI ne prouve pas
Aucune ligne ci-dessus n'est jugée « bonne » par la CI sur le *ressenti* (timings, lisibilité, équilibrage) : les GameTests vérifient les effets mesurables, les captures montrent un instant. Les mobs ne s'animent pas dans les GameTests : le suivi du maître n'est testé que sur sa règle de décision.


Run vert du 14 nov (8afd8ea) : 168 GameTests, formes de l'En depuis l'écran, yeux du Gyo et écarlates, clans, types de Nen.

La CI a été bloquée (facturation) le 12 novembre ; le dépôt est public depuis le soir et elle tourne de nouveau.
Run vert du 13 nov soir (faf9745) : 148 GameTests, gourmet revu, Great Stamp, ratés destructeurs.
Run vert du 13 nov soir (c4cc6d8) : 145 GameTests, Hunter gourmet, Hisoka.
Run vert du 13 nov fin d'après-midi (c291c3d) : 144 GameTests, rang Hunter, Blacklist, quêtes d'organisation.
Run vert du 13 nov après-midi (08c021d) : 142 GameTests, paris, exorcisme, contrats.
Run vert du 13 nov (89b5221) : 139 GameTests et le scénario passent (coups secrets, serments, enchères, combattants du 200e).
Run vert du 12 nov au soir (08913eb) : compilation, tous les GameTests et le scénario passent. Les lignes « CI » sont cochées ;
les lignes « En jeu » restent à regarder à la main.

Légende : **CI** = vérifié par les GameTests ou une capture du scénario · **En jeu** = à regarder à la main.

## Graphe des techniques du Nen, chute, Kick, vie, Jajanken (19 nov)
- **CI** Gyo : demande aussi In 3 (le Gyo révèle l'In), lien In → Gyo dans le graphe ; `advancedTechniquesUnlockFromTheGraph` vérifie « Ren 5 + In 2 : pas de Gyo ». **En jeu** : ouvrir le graphe du Nen, le Gyo a deux parents (Ren et In). Les valeurs à décider sont dans `a-trancher.md`.
- **CI** Les techniques avancées se débloquent toutes seules aux niveaux requis, sans voir Wing (GameTest `advancedTechniquesUnlockFromTheGraph`) : Zetsu = In 5 · Shu = Ten 8 · Ken = Ten 5 + Ren 3 · En = Ten 10 + Ren 8 · Gyo = Ren 5 + In 3 · Ko = Ten 10 + In 10 + Ren 10 + Gyo 5 + Hatsu appris · Ryu = Gyo 15 + Ko 10 + Ken 10.
- **CI** Wing enseigne Ten → In → Ren → Hatsu (divination puis choix du Hatsu), puis donne les 7 quêtes `nen_adv_*` d'un coup (`wingGivesAllAdvancedQuestsAtOnceAfterHatsu`) ; chacune se termine dès que la technique est débloquée, sans retourner voir Wing. Les anciennes sauvegardes (leçon du Ko faite) restent valides.
- **CI** Onglet « Graphe du Nen » du carnet (touche O) : capture `99f_graphe_du_nen` du scénario.
- **CI** Passage de niveau plus visible : message dans le chat (niveau de Nen et plafond des maîtrises ; « plafond atteint » pour une maîtrise), son et onde d'aura aux pieds, et bandeau du graphe (niveau de Nen, plafond, barre d'XP) — `nenGraphPayloadCarriesLevelAndCap`. **En jeu** juger la lisibilité.
- **CI** Examen : 5 à 7 épreuves tirées (au lieu de 4 à 6), toujours en crescendo par phases ; le salon du dirigeable (`lobby_dirigeable`) est bâti avec son hôtesse (test `examSitesAreBuiltWithNpcsAndCourse`). **En jeu** : après une épreuve réussie on revient dans le salon (repos, soin, repas), l'hôtesse propose d'embarquer pour la suivante (lien cliquable) ; la fin de l'Examen ramène toujours chez soi.
- **En jeu** Le graphe : survoler ou cliquer une technique affiche conditions et avancement ; les liens s'allument ; Ken → Ryu en pointillé (incertain).
- **En jeu** Un joueur qui n'a jamais parlé à Wing après le Hatsu débloque quand même le Gyo à Ren 5 (message + bandeau « Technique débloquée »).
- **CI** Coup de pied fort dans la direction visée (`strongKickFollowsTheAim`) ; **En jeu** viser le sol et frapper : la cible s'enfonce.
- **CI** Chute : dégâts × 0,6 × (1 − Volonté/100), nuls à la Volonté 100 (`fallDamageMeltsWithWillpowerAndLandingMarksTheGround`) ; impact au sol selon la hauteur : éclats dès 4 blocs, onde dès 8, secousse dès 14, cratère dès 20 (règle de destruction). **En jeu** sauter de haut avec différentes Volontés.
- **CI** La vie courante est sauvegardée (`lastHealthSurvivesSaveAndLoad`) ; **En jeu** se déconnecter avec Vitalité élevée ou en Youpi (+20 PV) et revenir : la vie n'est plus rabotée à 20.
- **CI** Jajanken ultime : rayon d'explosion plafonné à 16 blocs, blocs retirés par paquets de 1500 par tick (`hugeOrbBlastIsCappedAndSpreadOverTicks`) ; **En jeu** refaire l'ultime avec serments et très grosse aura : plus de lag.

## Recettes dans l'ordinateur et le livre de recettes (14 nov, soir)
- [x] CI (captures `97b`, `97c`, `97d`) : catégorie « Recettes » de l'ordinateur Hunter : grille d'artisanat avec les icônes (variantes qui défilent), flèche, résultat et quantité, info-bulles au survol ; liste des ingrédients comptés dessous ; cuisson : une case et le temps.
- [x] CI : GameTest `modRecipesAreInTheRecipeBook` : toutes les recettes du mod, ordinateur compris, débloquées à la connexion.
- [ ] En jeu : ouvrir le livre de recettes (inventaire ou établi) : l'ordinateur Hunter y est, avec les haltères, tapis, mannequin, bain glacé, plats…

## Retours du 14 nov (fin d'après-midi) : fins d'épreuve, Tour, dirigeable, Zevil, coups physiques
- [x] CI (capture `34_mamie_attente_avant_depart`) : 3,5 s d'attente avant la téléportation de fin d'épreuve, « Départ dans N s… » ; 6 s après avoir démasqué le Kiriko. Pas d'attente pour `/hunter quest skip` ni au premier dirigeable du guide.
- [x] CI : GameTest `overworldTowerIsAvailable` : la tour a un structure_set (générée aussi naturellement, tous les ~1000 blocs, dans les biomes autorisés) en plus de celle posée près du spawn.
- [x] CI : GameTest `zevilCandidatesHuntEachOtherForPlates` ; capture `34f2`.
- [x] CI : GameTest `physicalMovesIgnoreTheHeldTool`.
- [ ] En jeu : `/locate structure hxh:heavens_arena_tower` dans un nouveau monde (la génération naturelle ne vaut que pour les tronçons pas encore générés).
- [ ] En jeu : dirigeable posé sur un sol plat et dégagé, au-dessus des arbres, sans rien couper ; on monte par l'échelle du mât.
- [ ] En jeu : île de Zevil : les candidats se battent entre eux ; « X a ses plaques et quitte l'île (n/4) » ; un nouveau candidat débarque toutes les 25 s (18 au plus) ; à 4 qualifiés, épreuve terminée (éliminé sans ses 6 points). Le porteur de la plaque de ta cible ne se qualifie jamais.
- [ ] En jeu : hache ou épée en main : « Attaque basique », coup de pied, coup chargé font les mêmes dégâts qu'à mains nues (sauf armes du mod) et l'arme repart de zéro (pas de coup d'épée chargé juste après).

## Tri du choix de Hatsu par type, /hunter hatsu give (14 nov, soir)
- [x] CI (capture `16f_filtre_par_type_transformation`) : pastilles des six types en haut à droite ; un clic n'affiche que ce type (cadre doré), un second clic enlève le filtre. Chaque personnage a sa pastille.
- [x] CI : GameTest `anyTechniqueCanBeGivenByName` (nom anglais, français, identifiant ; chaque technique a ses deux noms) ; capture `99e` : Jajanken et Doctor Blythe donnés apparaissent dans la liste.
- [ ] En jeu : survoler une pastille : nom français + anglais.
- [ ] En jeu : `/hunter hatsu give Dev ` puis Tab : la liste propose les techniques par leur nom ; `/hunter hatsu take Dev <technique>` les retire.

## Bestiaire dans l'ordinateur, famille dans le carnet (14 nov, fin d'après-midi)
- [x] CI (capture `97_ordinateur_bestiaire_fourmi_chimere`) : catégorie « Bestiaire » de l'ordinateur Hunter, une fiche par créature (danger, où, description) ; l'onglet Bestiaire du carnet a disparu.
- [x] CI : GameTest : famille, niveau de clan et héritage dans l'onglet Personnage.
- [ ] En jeu : `/hunter max` met le niveau de clan à 100 ; carnet → Personnage, faire défiler sous les stats : famille, niveau de clan, stats offertes, héritage (XP en plus, stats au clan 100, poison, foudre), coup secret.

## Formes de l'En, yeux, Colère écarlate, clans, types de Nen (14 nov, après-midi)
- [x] CI : GameTest `everyEnShapeWorksAtEveryMasteryFrom50` (réglage par défaut faisable pour chaque forme de la maîtrise 50 à 100 ; forme gardée si l'En a grandi).
- [x] CI (captures `74` à `78`) : sphère complète vue d'en haut (dessous visible), écran demi-sphère → cube (réglage par défaut, bouton Appliquer actif), « » » +5, cube, cylindre, demi-sphère appliqués depuis l'écran.
- [x] CI (captures `98a` à `98d`) : yeux du Gyo de face, tête tournée à 45° et 90°, tête baissée.
- [x] CI (captures `99a` à `99d`) : yeux écarlates rouges avec éclairs ; carnet : niveau de clan Kurta 100 et durée 300 s ; Nen affiché « Spécialisation (yeux écarlates) ».
- [x] CI : GameTests `techniqueTypesPhysicalAndScarletEyes` et `kurtaClanLevelLengthensScarletEyes`.
- [ ] En jeu : changer de forme dans l'écran à plusieurs maîtrises ; le texte dit que le volume grandit avec la maîtrise.
- [ ] En jeu : la sphère complète se voit sous soi dans une grotte ou au-dessus du vide.
- [ ] En jeu : Gyo en vue de face (F5 deux fois), tourner la tête : les yeux restent sur le visage. Pareil pour un mob copié.
- [ ] En jeu : Colère écarlate : yeux rouges, éclairs, plus de Force ni de Résistance. `/hunter clan level 100` puis relancer : 5 min.
- [ ] En jeu : pastilles de type dans l'encart de technique (強 vert, 変 violet, 具 rouge, 特 bleu, 操 gris, 放 jaune, 体 marron) et dans la liste des techniques (« Type : … · efficacité pour toi »).
- [ ] À trancher : seconds types des techniques (estimation de départ dans `NenAffinity`), part de l'XP de stat qui va au clan (1/5), +30 XP de clan par coup secret, bonus de stats du clan (xp_bonus × 50 au niveau 100, réglable par `clan_stats`).

## En : cibles en surbrillance (14 nov)
- [x] CI (capture `73_en_niveau_0_cible_en_surbrillance`) : En maîtrise 0, cochon à 2 blocs : contour couleur d'aura.
- [ ] En jeu : En niveau 0 (rayon 2 blocs à l'arrêt), puis plus haut : tout ce qui vit dans l'En brille, à travers les murs. Le Gyo révèle aussi par le contour.

## Coup de pied fort et bras de fer (13 nov, soir)
- [x] CI (capture `64_coup_de_pied_fort_mur_creuse`) : la cible projetée creuse un trou dans le mur, éclats de la couleur des briques.
- [x] CI : GameTest `strongKickSendsFarAndDigsWalls` (poussée loin de l'attaquant > 2 blocs/tick ; le choc contre un mur creuse un trou autour de la cible).
- [x] CI : GameTest `armWrestlingRewardsSkillAndStrength` (suivre la zone = victoire, ne pas pousser = défaite, la Force élargit la zone, mise prise au départ) ; capture `65_bras_de_fer`.
- [ ] En jeu : coup de pied avec Force ≥ 30 : projection très lointaine ; contre un mur, trou autour de la cible puis elle continue (2 murs au plus). Ressenti du son et des effets ?
- [ ] En jeu : poser le PNJ `lutteur` (repère de PNJ), clic droit : bras de fer à 100 J (clic gauche ou Espace maintenu). Victoire = 200 J et 40 XP de Force. Commande admin : `/hunter armwrestle <force>`.

## Retours d'Evan du 13 nov (soir) : gourmet, renard-ours ; Great Stamp, ratés destructeurs
- [x] CI : boutique du gourmet : plats II/III/IV verrouillés « Après sa quête » (capture `61_boutique_hunter_gourmet`), achetables ensuite (GameTest `gourmetSellsDishThreeAndQuestGivesFour`).
- [x] CI : quête finale « La recette secrète » valide (renards-ours, viande cuite, pommes d'or, plats III, cœur de la mer → carnet de recettes) ; le carnet n'est pas consommé à l'établi.
- [x] CI : renard-ours neutre comme l'ours polaire (GameTest `foxbearActsLikeAPolarBear`), donne de la viande de renard-ours.
- [x] CI : GameTest `greatStampHasAnArmoredSnout` (coups de face ÷3, jamais de zoglin) ; capture `63_great_stamp`.
- [x] CI : GameTest `missedTechniquesDamageScenery` (un raté ≥ 15 de dégâts troue le mur, < 8 ne fait rien).
- [ ] En jeu : faire les deux quêtes du gourmet ; cuisiner plats III et IV à l'établi avec le carnet ; cuire la viande de renard-ours (four, fumoir, feu de camp).
- [ ] En jeu : Great Stamp dans les forêts : il charge ; le frapper de côté, de dos ou d'en haut.
- [ ] En jeu : une technique ratée contre un mur (règle hxhNenDestruction) : éclats, trou ou cratère selon les dégâts.
- Valeurs à revoir ensemble : `docs/equilibrage-final.md`.

## Hunter gourmet, Hisoka, renard-ours (13 nov, soir)
- [x] CI : GameTest `gourmetSellsDishThreeAndQuestGivesFour` (plat III en boutique à 900 J, plat IV jamais en boutique mais dans la quête et aux enchères) ; capture `61_boutique_hunter_gourmet`.
- [x] CI : GameTest `namedChallengersAbove200` étendu : Hisoka (son vrai kit) aux 235–240e étages.
- [x] CI : GameTest `foxbearIsAToughPredator` (60 PV, 9 dégâts, petits renards-ours, butin) ; capture `62_renard_ours`.
- [x] Testé par Claude en CI (captures 94–95) : quête « Le plat légendaire » jusqu'au bout, plats débloqués en boutique. Corrigé : la licence vaut l'Examen pour les prérequis ; 14 PNJ affichaient une clé brute au lieu d'une réplique.
- [x] Testé par Claude en CI (capture 85) : renard-ours et son petit, Great Stamp. Modèles et textures à faire (provisoires).
- [x] Testé par Claude en CI (capture 84) : l'arbitre annonce Hisoka au 235e, cote et paris ouverts, combat lancé. Reste à toi : la difficulté.

## Rang Hunter et Blacklist (13 nov, fin d'après-midi)
- [x] CI : GameTest `hunterStarsAndBlacklist` (licence exigée, une étoile par domaine : 200e étage, 3 captures, Nen 60 ; 1000 J × étoile ; étoiles jamais perdues ; traques réservées selon le rang ; une traque à la fois).
- [x] CI : capture `60_blacklist_et_rang` (liste cliquable [Traquer] dans le chat, traques d'un rang supérieur grisées).
- [x] Testé par Claude en CI (capture 93) : traque de la Blacklist prise, bulle + boussole, cible capturée.
- [ ] En jeu : carnet, ligne « Rang Hunter : ★☆☆ · Blacklist · Contrats ».
- Nouvelle commande admin pour tes tests : `/hunter license give|remove`.

## Quêtes propres aux organisations (13 nov, fin d'après-midi)
- [x] CI : GameTest `organizationQuestsFollowMembership` (prérequis `org:`, l'étape `blacklist_catch` compte les captures, pas les contrats).
- [ ] En jeu : après le recrutement, reparler au recruteur : Beans (2 captures de la Blacklist), Chrollo (10 gardes + une étoile du Nether des enchères), Genthru (16 TNT + 3 golems) ; Cheadle (PNJ `cheadle`, à poser) ouvre les Zodiaques après la mission de Beans (230e étage + 1 capture).

## Paris sur les combats de la Tour (13 nov, après-midi)
- [x] CI : GameTest `betsPayWinnersAtFightEnd` (cote bornée, pas de pari contre soi, mise prise tout de suite, fermeture après 20 s, gain versé, pari perdu).
- [x] CI : scénario au 200e : « Guichet des paris », mise de 100 J sur soi, « Pari gagné » à la victoire (capture 45).
- [ ] En jeu : en multijoueur, un spectateur reçoit les liens [100 J] [500 J] [1000 J] et peut parier sur l'adversaire.
- [ ] À juger : la cote (niveau Hunter + ½ niveau de Nen, bornée 15–85 %, 10 % gardés par le guichet).

## Exorcisme de Nen (13 nov, après-midi)
- [x] CI : GameTest `exorcistRemovesForeignAuras` (le lait n'enlève pas la malédiction ; malédiction, dette du Hakoware, bombe de Genthru retirées ; prix payé ; le sceau d'un serment reste).
- [x] CI : captures `58a_malediction_de_nen` (icône d'œil rouge), `58b_exorcisme` (300 J).
- [ ] En jeu : tuer des mobs à Nen (niveau de Nen ≥ 20) : 10 % de chance d'être maudit (dégâts −15 %, régénération d'aura ÷2, une journée).
- [ ] En jeu : poser le PNJ `exorciste` ; désamorcer une bombe de Genthru avant l'explosion.

## Contrats Zoldyck (13 nov, après-midi)
- [x] CI : GameTest `zoldyckContractsPayTheHolder` (cible nommée, récompense au seul titulaire, délai dépassé = cible partie, +50 % pour un Zoldyck).
- [x] CI : capture `59_contrat_zoldyck` (contrat, coordonnées, délai, récompense dans le chat).
- [x] Testé par Claude en CI (captures 73–74) : contrat pris, bulle + boussole, cible rejointe et éliminée. Corrigé : la cible brûlait au soleil ; en Paisible, contrats refusés (la cible disparaissait).

## Coups secrets de famille (13 nov)
- [x] CI : GameTest `familySecretMovesWork` (coup donné avec la famille, juste avant les coups de base, sans Nen, recharge, change avec la famille).
- [x] CI : captures `55a_famille_zoldyck_main_griffe` (encart « Main-griffe » 4/7, griffure) et `55b_famille_freecss_instinct_du_chasseur` (onde verte, vache repérée).
- [ ] En jeu : Main-griffe (bond de 8 blocs + saignement) agréable ou trop fort ? Colère écarlate 15 s / recharge 90 s ; Instinct 32 blocs / 40 s ; Premiers soins 4 PV / 45 s.
- [ ] En jeu : le carnet affiche « Coup secret : … » sous la famille.

## Serments et restrictions (13 nov)
- [x] CI : GameTest `vowsStrengthenAndSeal` (technique unique ×1,6 et refus des autres, rupture = sceau, payer de sa vie −2 PV, monstres seulement rompu sur un cochon, tout sacrifier ×3 puis scellé un jour).
- [x] CI : captures `56a_serments_liste`, `56b_serment_ultime_prete`.
- [ ] En jeu : bouton « Serments » (écran K, fiche de son personnage) → prêter, renoncer (confirmation), sceau affiché.
- [ ] En jeu : « Combat loyal » se rompt bien en frappant de dos, pas de face.

## Enchères de York Shin (13 nov)
- [x] CI : GameTest `auctionsOutbidThenSell` (4 lots par jour sans doublon, surenchères sans rien payer, adjugé à la dernière mise, lot vendu fermé).
- [x] CI : captures `57a_encheres_lots_du_jour`, `57b_encheres_apres_une_mise`.
- [ ] En jeu : poser le PNJ `commissaire_priseur` (repère de PNJ), enchérir jusqu'à l'adjudication ; nouveaux lots le jour suivant.

## Combattants du 200e (13 nov)
- [x] CI : GameTest `namedChallengersAbove200` (Gido 200–209, Sadaso 210–219, Riehlvelt 220–224, Kastro 225–234, kits non proposés au joueur, toupies de Gido qui touchent).
- [x] CI : capture `45_combat_maitre_du_nen_sans_objets` : l'arbitre annonce « Dans ce coin, Gido ! » (vérifié dans le chat).
- [ ] En jeu : combattre Gido, Sadaso, Riehlvelt, Kastro : difficulté, techniques lisibles.

## Gyo par paliers (12 nov)
- [x] CI : GameTest `gyoTiersFollowEvansTable` (paliers 5/10/20/25/35/50/100, invisibilité potion vs Nen, Zetsu au max).
- [x] CI : capture `24b_gyo_50_type_invisible_et_trajectoire` (type de Nen à côté du niveau, contour du momifié invisible, trait rouge devant la flèche).
- [ ] En jeu : Bungee Gum invisible pour les autres sans Gyo 5, toujours visible pour Hisoka.
- [ ] En jeu : In pâle à Gyo 25, net à 50 ; poing chargé en Ryu qui brille à Gyo 20.
- [ ] En jeu : Texture Surprise, nuée de Pouf, fumée de Morel percées seulement à Gyo 50.

## Mobs de Minecraft avec une technique de personnage (12 nov)
- [x] CI : GameTest `vanillaMobsOnlyGetWeakCopiesOfCharacterTechniques` (copie affaiblie, ultime refusé, joueur et kits `mob_*` non touchés).
- [x] CI : GameTest `gonMobsHaveNoUltimateAndWeakerJajanken` toujours vert.
- [ ] En jeu : un zombie au kit de Zeno ne lance jamais la Plongée du dragon.

## Quête de Netero : soin par le Nen (12 nov)
- [x] CI : GameTest `neteroQuestUnlocksHealing` (prière en Ten seulement, paumes jamais fatales, méditation blessé, soin débloqué).
- [x] CI : captures `54a_netero_cercle_et_paume_de_kannon`, `54b_netero_la_paume_s_abat`.
- [ ] En jeu : difficulté des paumes (22 % de la vie, ÷2 en Ken, une paume toutes les 1,2 s) — trop dur, trop facile ?
- [ ] En jeu : poser le PNJ `netero_maitre` avec le repère de PNJ et faire la quête en entier.

## Tour Céleste : Hisoka au 200e (12 nov)
- [x] CI : GameTest `hisokaAuraWallNeedsTen`.
- [ ] En jeu : au 200e, sans Ten, on est repoussé et apeuré près de l'hôtesse ; Hisoka apparaît devant elle ; en Ten on passe.

## Éclats du sol (12 nov)
- [x] CI : captures d'impacts du scénario (`13l…`, `13m…`, coups de pied et frappes chargées) : éclats de la couleur du bloc, plus de particules de Minecraft.

## Éditeur de quêtes (12 nov)
- [x] Testé dans un navigateur (formulaire → JSON, vérifications). Lien : https://claude.ai/artifact/SvjkskuBnnVLBEUYbnoV9G
- [ ] En jeu : une quête générée par l'éditeur passe `/hunter quest check` sans erreur.

## Voyages en dirigeable (12 nov)
- [x] CI : GameTest `airportsOpenWhenVisitedAndCostJenny` (aéroport ouvert à la visite, prix 1 Jenny / 10 blocs, min 50, gratuit avec la licence).
- [x] Testé par Claude en CI (captures 90–92) : deux guichets à 600 blocs, destination listée (60 J), « En vol », arrivée, Jenny débités. Bug corrigé : un guichetier posé par /summon n'avait pas de place (aéroport en 0, 0).
- [x] Testé par Claude en CI : `/hunter airport name Alpha` puis vol vers « Alpha ».

## Plats nutritifs (Vitalité) (12 nov)
- [x] CI : GameTest `nutritiousDishGivesVitalityXp`.
- [ ] En jeu : recettes (I = bol + steak cuit + pomme de terre cuite + carotte + pain ; II = plat I + carotte dorée + saumon cuit + miel), le bol revient après le repas, textures I–IV.

## Sanctuaires de méditation (Volonté) (12 nov)
- [x] CI : GameTest `meditationShrineMultipliesWillpower`.
- [ ] En jeu : explorer de nouvelles terres → des sanctuaires apparaissent (niveau 1 ~1 tronçon sur 120 … niveau 5 ~1 sur 4000) ; pas de lag ni de sanctuaire coupé ou dans l'eau.
- [ ] En jeu : méditer (M) à côté de la pierre : Volonté ×3/×5/×8/×12/×20 selon le niveau.
- [ ] En jeu : PNJ `archeologue` (repère de PNJ) : liste cliquable niveaux 1–4, coordonnées du plus proche, Jenny débités ; niveau 5 jamais vendu.
- [ ] En jeu : `/hunter shrine build <1-5>` (admin) pose un sanctuaire devant soi.

## Organisations (12 nov, soir)
- [x] CI : GameTest `organizationsMakeEnemiesHittable` (Association, Zodiaques, Brigade Fantôme, Bombers ; ennemis = techniques qui touchent).
- [ ] En jeu : quêtes de recrutement — Beans (Association, après l'examen), PNJ `chrollo` (Brigade Fantôme), PNJ `genthru` (Bombers) à poser.
- [ ] En jeu : carnet (organisation affichée), `/hunter org leave`, `/hunter org list`, `/hunter org join <id>` (admin).
- [x] PvP entre organisations ennemies : validé par Evan le 12 nov.

## Familles (12 nov, soir)
- [x] CI : GameTest `familiesGiveTheirInheritance` (Zoldyck poison/foudre, Kurta yeux écarlates, Freecss XP, ~70 % sans famille).
- [ ] En jeu : message de naissance à la première connexion, famille dans le carnet, `/hunter family list`, `/hunter family set <id|none>` (admin), règle `/gamerule randomFamily`.
- [ ] À valider avec Evan : les effets proposés pour chaque famille et les poids du tirage (data/hxh/families).

## Retours du 13 novembre — lot A
- [x] CI : sanctuaires plus rares et espacés, effets de méditation selon le niveau, `/hunter shrine nearest`.
- [x] Testé par Claude en CI (captures 66 et 79) : niveaux 4 et 5, lueur, anneau doré, « +1 Volonté ».
- [x] CI : carnet (O) mis à jour en direct ; Ko persistant (effet « Ko ») ; serments (effet, stats multipliées, pause, coup de dos sans dégâts) ; cratère en demi-sphère ; coup de pied qui envoie la cible sur un autre mob.
- [x] Testé par Claude en CI (capture 76) : « PV · Armure » au-dessus d'un mob ordinaire au Gyo 40 (bug corrigé : ne marchait que sur les mobs à Nen).
- [x] Testé par Claude en CI (capture 78) : serment prêté, mis en pause, écran des serments.

## Retours du 13 novembre — lot B
- [x] CI : GameTest `questCompassPointsAtTheStepTarget` + captures 68/69 (boussole de quête à côté de la bulle).
- [x] Testé par Claude en CI (captures 73–74) : bulle du contrat + boussole, cible rejointe et éliminée, « Contrat rempli ».
- [x] CI : GameTest `doctorBlytheIsHeldAndDrainsAura` (Docteur Blythe maintenu).
- [x] CI : GameTest `strongFightersHitInAnArea` (coups de base et Nen en zone selon les stats).
- [ ] En jeu : sensation des attaques de zone (rayon, onde visible, pas trop fort) ; valider la liste des techniques à cible unique.

## Retours du 13 novembre — lot C (formes de l'En)
- [x] CI : GameTest `enShapesKeepTheSameVolume` (volume gardé, formes impossibles refusées, détection, déblocage à 50) + captures 70 (cube), 71 (cylindre), 72 (écran).
- [x] Testé par Claude en CI (captures 70–72) : cube, cylindre, écran de la forme.
- [ ] À juger : les parois sont discrètes avec une aura claire (arêtes et cercles encrés bien visibles) — plus marquées ?

## Tests en jeu faits par Claude en CI (lot T1, 13 nov)
Scénario « Tests en jeu faits par Claude » dans `ci/scenario-full.txt`, captures 73 à 82 :
contrat Zoldyck (bulle + boussole, cible rejointe, contrat rempli), attaque de zone au poing, Gyo 40 (PV et armure),
Docteur Blythe maintenu, serment en pause (écran), méditation au sanctuaire de niveau 5, PNJ exorciste,
archéologue, Hunter gourmet (boutique), commissaire-priseur (enchères).

## Lot D (13 nov, soir)
- [x] CI : GameTest `characterVowsHaveTheirOwnRules` (Kurapika : Brigade seulement sinon la mort ; Feitan : seulement blessé ; Gon : pas de serment propre).
- [x] CI : GameTest `spiderEagleLaysEggsAndStaysWild` + capture 83 (aigle-araignée).
- [ ] À juger : modèle provisoire de l'aigle-araignée (perroquet gris ×2,5) en attendant le modèle Blockbench.
- [x] CI : GameTest `eachOrganizationHasAThirdQuest` — nouvelles quêtes : Examinateur (Beans : 3 Great Stamp + 3 œufs d'aigle-araignée), Meteor City (Chrollo : 2 renards-ours, 32 or, un totem), Cartes de Greed Island (Genthru : 15 creepers, 16 poudres, 32 papiers), Conseil des Zodiaques (Cheadle : 2 contrats, 3 captures).
- [x] CI : GameTest `dayAndNightVowsSwitchWithTheSun` (Heure supplémentaire et Service de jour, jamais ensemble) + capture 88 (écran des serments sur deux colonnes).
- [x] CI : GameTest `numeleApeAndChimeraAntsHunt` + capture 96 (singe à visage humain, Fourmi-Chimère soldat). GameTest des traductions étendu à toutes les entités, objets et mobs d'exemple (corrigé : « suspect de la Brigade » sans nom).
- [ ] À juger : modèles provisoires (singe : momie ; fourmi : araignée des cavernes ×1,5).
- [x] CI : GameTest `unmaskedKirikoTransformsAndFliesAway` — dans l'épreuve des Kiriko, le faux mari démasqué devient un vrai Kiriko qui s'envole (capture 96). Modèle provisoire : perroquet vert ×3.
- [x] CI : onglet « Bestiaire » du carnet (capture 97) ; GameTest des traductions : chaque créature du bestiaire existe et a sa description.

## Entraînement : mannequin cogneur et bain glacé (14 nov)
- [x] CI : GameTests `strikingDummyHitsAnyCreatureButNeverKills`, `strikingDummyDodgeTrainsSpeed`, `iceBathTrainsWillpowerWithoutFreezeDamage` + captures 48c (objets posés), 48c2 (givre dans le bain), 48c3 (mannequin qui cogne).
- [ ] En jeu : rythme du mannequin (un coup toutes les 1,5 s, 1 cœur, jamais sous 2 cœurs) ; esquiver en s'accroupissant ou au bouclier donne de la Vitesse.
- [ ] À juger : modèles et textures provisoires (mannequin en paille sur pied, cuve en métal) ; recettes (mannequin : botte de foin + bâtons + piston ; bain : chaudron + 2 glaces compactées + seau d'eau).

## Leçons de Wing, maîtrises et coût d'aura (15 nov)
- [x] CI : GameTest `wingLessonsAreChainedAndZetsuIsTheInTier` (chaîne Ten → In → Zetsu → Ren → Gyo → Ken → En → Ko, Hatsu après le Ren ; Zetsu = palier de l'In, Ken = palier du Ten ; In et Zetsu partagent la même XP).
- [x] CI : GameTest `nenMustBeLearnedFromWing` étendu (niveau 1 du Ten requis, Wing dit « entraîne-toi encore » sinon, l'In est proposé ensuite et passe en suivi) + capture 38c.
- [x] CI : GameTest `beginnersPayMoreAura` (×2,5 à la maîtrise 0, normal au niveau 20) ; `questsRunInParallelAndCanBeTracked` : la quête commencée ou continuée chez un PNJ passe en suivi.
- [ ] CI : capture 22n7c (liseré de Gyo, couleur de l'aura, ~10 px qui s'efface vers le centre).
- [ ] En jeu : rythme des leçons (In 2, palier du Zetsu = In 5 ≈ 4 min d'In, palier du Ken = Ten 5 ≈ 4 min de Ten) ; surcoût débutant trop fort ou pas assez ?
- [ ] À juger : intensité du liseré de Gyo (opacité 0xB0 au bord, renforcée après la 1re capture trop pâle).

## Retours du 19 novembre (soir) — carnet, coût d'aura, coup de pied, examen
- [x] CI : GameTests `costCollapsesBrutallyBeforeLevelFive` (coût ×5 à la maîtrise 0, ×2 au niveau 5, ×1 au niveau 20 ; Ten et In coûtent de l'aura à tenir de 0 à 5, rien ensuite), `strongKickSlamsIntoTheGround` (cuvette au sol ; le coup de pied dans le vide n'abîme que les blocs à portée de pied), `profileDetailsShowEffectsAndEfficiencyPerLevel` (fiches par niveau, efficacité marquée, paquet du carnet).
- [x] CI : captures 99g à 99q — fiches Ten, Gyo, Hatsu, Niveau de Nen ; onglet Personnage (cartes de stats), fiches Force, Volonté, Type de Nen ; onglet Aura, fiches Soin et Régénération.
- [ ] En jeu : tenir le Ten au niveau 0 vide l'aura en ≈ 30 s (5/s − 2/s de régénération) ; à 5 il ne coûte plus rien. Trop dur / trop doux ?
- [ ] En jeu : coup de pied fort visé vers le bas → la cible s'écrase et creuse une cuvette ; coup de pied dans le vide vers un mur lointain → éclats, trou à partir d'un certain niveau de Force (règle hxhNenDestruction).
- [ ] En jeu : mourir dans l'Examen → message jaune, on sort au point de départ, aucun objet perdu, l'épreuve est ratée.
- [ ] En jeu : après `/hunter reset`, la divination redonne un type de Nen ; Wing commente ce type avant « choisis ton Hatsu » (Spécialisation : il est surpris).
- [ ] À juger : lisibilité des cartes et de la barre de paliers (survol d'un palier = effets en bas), onglets Nen / Aura.

## Retours du 20 novembre (nuit) — aura ×10, talent, sommeil, quêtes, équilibrage
- **CI** Aura maximale = (base + Volonté) × talent de Nen : Prometteur ×1 = 1000 affichés, Prodige ×2 = 2000 (`auraMaxScalesWithNenTalent`). L'affichage est ×10 (HUD, carnet, `/hunter show`, coûts des techniques) ; les coûts internes ne changent pas.
- **CI** Ten du débutant ≈ 40 aura/s affichés au niveau 0 (≈ 2 barres du niveau 1), nul au niveau 5.
- **CI** Maîtrise « Régénération d'aura » (`mastery regen`) : aucune régénération naturelle de 0 à 4, puis démarre au niveau 5 (`auraRegenIsNullBeforeLevelFive`). Dormir rend 100 % de l'aura et donne de l'XP de régénération ; la méditation aussi. À 0 d'aura : message qui conseille de dormir. **En jeu** vérifier le ressenti (très dur au début, voulu).
- **CI** Quête de départ « Découvrir la Heaven Arena » (`discoverArenaQuestCompletesOnceTheDeskIsPassed`) : donne les coordonnées de la Tour dans le chat ; terminée dès qu'on s'approche à 60 blocs ou qu'on passe au guichet.
- **CI** Wing : nouvelle première étape « trouver un meilleur endroit pour méditer » (30 s de méditation près d'une pierre de sanctuaire, `stone_meditation`), avec sa réplique sur les pores et la survie. Étape sautée si le Nen est déjà éveillé. En méditation avant l'éveil, la pierre accélère le compteur selon son palier.
- **En jeu** La Tour Céleste n'est posée que sur terre ferme (recherche en spirale d'un terrain sec au-dessus du niveau de la mer). Ne s'applique qu'aux nouveaux mondes : une tour déjà posée dans l'eau ne bouge pas.
- **CI** Carte Famille : le coup secret est expliqué (capture `99r_famille_coup_secret_explique`). Boutons Hatsu et Ryu dans leurs fiches, onglet Nen (`99s`, `99t`).
- **CI** Rééquilibrage : Force +0,5 dégât/niveau (+50 au niveau 100), Vitalité +0,4 PV/niveau (+40), Endurance 0,1 (10 PV plats) (`strengthIsMuchStrongerAtMaxLevel`). Attention : un fichier de config existant garde les anciennes valeurs.

## Lot 2 des techniques de ton fichier (20 nov)
- [x] CI : `zoldyckAssassinHitsIsolatedTargetsHarder`, `botobaiVeteranIsStrongerWhenHealthy`, `zeroHandSpendsAllAura` ; `neteroSpendsPrayerOnKannon` mis à jour (Bodhisattva = 10 de Prière, Poings de Kannon retirés).
- [ ] En jeu : Silva, Zeno ou Kalluto frappent +25 % une cible seule (rien d'autre à 6 blocs) ; Killua n'a pas encore ce bonus.
- [ ] En jeu : Netero n'a plus les Poings de Kannon ; Bodhisattva coûte 10 de Prière ; Main zéro : dégâts selon l'aura qui restait (aura vide après), blocs détruits le long du rayon si `hxhNenDestruction`.
- [ ] En jeu : Botobai en forme (≥ 70 % PV) a Force I et Résistance I ; Cookie donne aussi Force I aux alliés ; Pierre sans retenue de Gon demande Nen 60 ; aiguille d'Illumi : 2 s.

## Lot 3 des techniques de ton fichier (20 nov)
- [x] CI : `godspeedSlowsTheWorldExceptFastOnes`, `memoryBombFiresSixBulletsThenReloads`, `risingSunGrowsWithDamageTaken`.
- [ ] En jeu : Godspeed de Killua : tout ce qui est à 50 blocs ralentit 10 s, sauf un autre Godspeed ou une cible de Vitesse 90+ ; plus de minage rapide.
- [ ] En jeu : Tête de dragon de Zeno : la cible est mordue, repoussée puis retenue environ 2 s.
- [ ] En jeu : Bombe de mémoire de Pakunoda : 6 tirs à la suite sans recharge, puis 12 s ; elle se recharge aussi après 60 s sans tir.
- [ ] En jeu : Soleil levant de Feitan : se faire frapper avant le lancer ; plus on a reçu de dégâts, plus le soleil fait mal (8 à 48 au total).
- [ ] En jeu : Biscuit en grande forme est un peu ralentie.
- Déjà dans le jeu comme tu le décris, donc rien à changer : Big Bang Impact (charge, cratère) et Ripper Cyclotron (tours de bras). Pas encore faits : Double mitrailleuse en continu (c'est une rafale fixe), Compte à rebours au hasard avec désamorçage.

## Lot 4 des techniques de ton fichier (20 nov)
- [x] CI : `countdownBombIsRandomAndDefusedByContact`.
- [ ] En jeu : Compte à rebours de Genthru : délai au hasard de 1 à 5 s, explosion plus forte (24) ; si la cible frappe Genthru trois fois avant l'explosion, la bombe est désamorcée (message).

## Lot 5 des techniques de ton fichier (20 nov)
- [x] CI : `lot5RoyalPressureStanceAndFocusedShot` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu, Meruem : Frappe du Roi (20 aura, 5 s), Queue du Roi (25, 8 s, projette + ralentit), Accélération royale (30, 15 s, Vitesse III + Force 6 s), Pression royale (30, 13 s, 8 blocs, ralentit + affaiblit).
- [ ] En jeu, Nobunaga : Coupe instantanée (15, 3 s), Posture du samouraï (20, 15 s, Résistance + Force 8 s), Pas du sabreur (15, 10 s, Vitesse III 4 s).
- [ ] En jeu, Franklin : Tir concentré (25, 8 s, niveau Nen 10), Tir perforant (35, 12 s, niveau Nen 20).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Lot 6 des techniques de ton fichier (20 nov)
- [x] CI : `lot6HeatWaveBurnsAndPhantomStepHides` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu, Feitan : Vague de chaleur (20 aura, 10 s, 6 blocs, enflamme), Éclat solaire (30, 15 s, niveau Nen 15), Pas fantôme (20, 12 s, Vitesse III + invisible 3 s).
- [ ] En jeu, Youpi : Poing colossal (25, 7 s), Lames organiques (20, 5 s, poison), Ailes monstrueuses (25, 15 s, chute lente + Vitesse II 8 s).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Lot 7 des techniques de ton fichier (20 nov)
- [x] CI : `lot7ElectricFistSlowsAndSmashHits` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu : Silva Frappe du patriarche (20 aura, 5 s) ; Zeno Aura Blast (30, 13 s) ; Razor Smash (30, 8 s, ralentit) ; Kalluto Éventail de papier (20, 6 s, affaiblit) ; Killua Coup de yoyo (10, 3 s, 5 blocs) et Poing électrique (20, 7 s, quasi paralysie 2 s).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Lot 8 des techniques de ton fichier (20 nov)
- [x] CI : `lot8CloudBlindsAndGuardResists` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu : Pitou Griffure (15 aura, 3 s) ; Illumi Pluie d'aiguilles (35, 12 s) ; Leorio Percussion interne (20, 6 s) ; Hisoka Poing élastique (20, 5 s, portée 6 blocs) ; Tsezguerra Défense instantanée (20, 12 s, Résistance II 3 s) ; Morel Nuage aveuglant (30, 15 s) ; Machi Fil étrangleur (25, 9 s).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Lot 9 des techniques de ton fichier (20 nov)
- [x] CI : `lot9ChargeBuffsUvogin` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu : Biscuit Gros coup de poing (30 aura, 10 s) ; Phinks Coup de bélier (20, 6 s) ; Uvogin Charge (25, 14 s, Vitesse II + Force II 5 s) ; Knuckle Toritaten (20, 7 s, étourdit).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Lot 10 des techniques de ton fichier (21 nov)
- [x] CI : `lot10UltrasoundRevealsAndPounceLeaps` + `everyTechniqueOfEveryKitRuns`.
- [ ] En jeu : Kurapika Lancer de chaîne (20 aura, 6 s, 10 blocs) ; Leorio Détection par ultrasons (15, 20 s, 16 blocs, Lueur 6 s) ; Machi Toile invisible (30, 16 s, 5 blocs) ; Pitou Bond (20, 7 s, 6 blocs vers l'avant).
- Valeurs proposées par moi : corrige-les dans `docs/a-trancher.md`.

## Hatsu des mobs, lot 1 (21 nov)
- [x] CI : `newSpeciesGetTheirOwnKit` + `eachMobGetsItsOwnHatsu` (lance toutes les techniques de mob).
- [ ] En jeu : 15 nouveaux Hatsu, un par espèce : gardien (Rayon), shulker (Projectile lévitant), phantom (Piqué), abeille (Dard), pillard (Salve), piglin (Cupidité), vex (Lame spectrale), warden (Onde sonique), wither (Dépérissement), Ender Dragon (Souffle), tortue (Carapace), dauphin (Grâce), panda (Roulade), poulpe (Nuage d'encre). Le grand gardien partage celui du gardien.
- Ajoutés ensuite : poisson d'argent (Frénésie) et chauve-souris (Cri strident). Pas encore : warden à deux techniques ; l'araignée des cavernes garde celui de l'araignée. Coûts et recharges proposés par moi : corrige-les dans `docs/a-trancher.md`.

## Poing élastique de Hisoka : ramène la cible (22 nov)
- [x] CI : `elasticFistPullsTheTargetBack`.
- [ ] En jeu : le Poing élastique tire maintenant l'ennemi touché vers Hisoka.

## Passifs de ton fichier, lot 1 (22 nov)
- [x] CI : `passivesOfTheFileReduceDamageAndBoostFists` (inclut la rage de Youpi).
- [ ] En jeu : Phinks Bagarreur (+15 % à mains nues, résistance au recul 0,4) ; Meruem Corps du Roi (1 PV / 2 s, dégâts physiques −15 %) ; Youpi Corps monstrueux (physiques −15 %, explosions −50 %) ; Morel Capacité pulmonaire (respire sous l'eau). Valeurs proposées par moi.
- [ ] En jeu : Youpi Colère grandissante : la jauge de rage monte en encaissant (dégâts ×2, −2/s), poings +10/+25/+40 % dès 20/50/80, la Rafale de rage la consomme (jusqu'à ×2). Valeurs proposées par moi.
- [ ] En jeu (passifs lot 2, valeurs proposées par moi) : Meruem Génie du combat (+5 % par coup déjà porté au même ennemi, 20 % au plus) et Synthèse d'aura (achever un utilisateur du Nen rend 25 % d'aura) ; Pouf Esprit calculateur (ennemi observé : −15 % de dégâts reçus, 8 retenus) ; Machi Sens du fil (ennemis ralentis à 16 blocs brillent, Vitesse I si un ennemi à 4 blocs) ; Palm Wink Blue (3 cibles suivies, la plus ancienne remplacée) ; Neferpitou Garde royal (vitesse +20 %, aura +1,5/s, physiques −10 %).
- Pas encore : récupération des capacités de Pouf et Youpi par Meruem ; +20 % d'aura max, taille de En et Nen post mortem de Pitou.

## Monde créé par les menus (23 nov)
- [x] CI : second client `runCiMenuClient` (ci/scenario-menu.txt) : écran titre → Solo → Créer un monde → Créer un monde, puis surveillance du chargement (capture toutes les 20 s, échec après 150 s). Résultats : `ci-report-menu.txt`, `menu-screenshots/`, `client-menu-latest.log` sur la branche ci-results.
- [ ] Chez toi : si le jeu charge en boucle, dis-moi à quel écran (barre de chargement, « Préparation du monde »…) et colle-moi la fin de `logs/latest.log`.

## Dernières techniques et corrections (23 nov)
- [x] CI : `stealChainDrainsAuraAndCocoonImmobilizes`, `leaderJumpsInTheAirWithinItsLimit`, `newSpeciesGetTheirOwnKit` (Warden à deux Hatsu), `strongKickSlamsIntoTheGround`.
- [ ] En jeu : Cocon de renaissance (Pouf, 3 blocs : cible immobile, protégée et régénérée 8 s) ; Chaîne voleuse (Kurapika, 8 blocs : vole la moitié de l'aura de la cible) ; Cœur du séisme (second Hatsu du Warden, onde de 7 blocs).
- [ ] En jeu : doubles sauts du Meneur (Tsezguerra) : appuie sur saut en l'air ; 1 saut + 1 par 20 de Volonté, 5 au plus ; le compteur revient au sol. Le paquet client n'est testé qu'en jeu.
- [ ] En jeu : coup de pied dans le vide : n'abîme plus que les blocs à portée de pied (3 blocs), plus rien au loin.
- [ ] En jeu : monde créé par le menu : se charge en ~50 s (la Tour Céleste n'est plus cherchée en générant des chunks).
- Pas encore : Cocon (éveil au Nen, hybride), Chaîne voleuse (vol temporaire d'un Hatsu), changement d'apparence de l'Aiguille de métamorphose d'Illumi.
- CI : un run commencé n'est plus annulé par un push suivant (il attend).

## Dirigeable (carte du monde)
- Poser une « Borne du dirigeable » (onglet créatif), clic droit : la carte s'ouvre avec 11 repères (gris = pas assez de Jenny).
- Clic sur un repère → confirmation avec le prix → téléportation sur une plateforme (sol de briques + borne pour repartir). Le billet est retiré des Jenny.
- Sans borne à portée (6 blocs), le serveur refuse ; `/hunter airship` (opérateur) ouvre la carte de n'importe où.
- Pour l'instant la destination est dans le même monde (coordonnées de la carte) ; la dimension « monde HxH » viendra ensuite.
- Le dirigeable mène maintenant dans la dimension « monde HxH » (`/hunter airship <destination>` en opérateur pour y aller directement, ex. `whale_island`). Vérifier : mer autour des îles, plages, biomes par pays, grottes sous terre.
- Règle `hxhSpawnInWorld` (vrai par défaut) : un nouveau joueur apparaît sur l'île de la Baleine dans le monde HxH (et y réapparaît). Faux : il reste dans le monde normal. À tester en créant un monde neuf.
- Montagne Kukuroo : `/hunter airship kukuroo_mountain` puis aller vers le sud-est (domaine Zoldyck). Vérifier la porte de fer fermée, la petite porte des visiteurs (boutons), Zebro et sa maison, Mike (loup géant, enclos à l'ouest), le manoir et ses majordomes, le cimetière. Liste complète : `docs/kukuroo.md`.
- `/hunter place export <nom> <de> <à>` (opérateur) : exporte une construction en fichier de lieu (coin « de » = couche de sol).
- Les 7 portes (Kukuroo) : entrer par la grande porte, clic droit sur chaque porte. Force requise : 4, 10, 18, 28, 42, 60, 80 (portes de 2 à 128 t). Trop faible : message avec le poids ; réussite : toute la plaque s'ouvre 5 s puis se referme, et la Force s'entraîne. `/hunter stat` ou commandes de niveau pour tester.
- Mike (Kukuroo) : il attaque les intrus (150 PV, 14 de dégâts) mais reste près de son enclos. Lui donner de la viande (clic droit) : après 3 offrandes il devient ami et n'attaque plus ce joueur.
- Yorknew City : `/hunter airship yorknew_city` (borne sur une place pavée). Vérifier les deux avenues noires à marquage blanc, les tours de verre de hauteurs variées, la grande maison de ventes au centre (colonnes, tapis rouge, estrade, commissaire-priseur) et, au sud-est, l'entrepôt en ruine de la Brigade Fantôme (13 sièges autour d'un feu). Générateur : `tools/gen_yorknew.py`.
- Tour Céleste : `/hunter airship heavens_arena`. On arrive sur une dalle devant ta tour (`heavens_arena/tour`), sans plateforme provisoire ; plus de hall, ring ni boutiques dessinés par moi.
- Port du Black Whale : `/hunter airship black_whale_port` (petite île). Vérifier le quai, 3 entrepôts, conteneurs, 2 grues, la billetterie (capitaine) et le grand navire noir amarré à l'est (ponton, passerelle, cabine, cheminées rouges). Générateur : `tools/gen_blackwhale.py`.
- Hôtel de l'examen : `/hunter airship hunter_exam_hotel`. Vérifier la façade blanche (6 étages avec chambres), le hall et la réception, et derrière, le pavillon japonais (tatamis verts, table basse, Netero et Beans) relié par un passage. Générateur : `tools/gen_hotel.py`.
- Greed Island (ébauche) : `/hunter airship greed_island`. Petit village (6 maisons, place pavée, pupitre du Livre, guide). Générateur : `tools/gen_greed.py`. Structure volontairement simple : Evan la retouche à la main.
- Forêt de Kite (ébauche) : `/hunter airship kite_forest`. Camp : cabane, feu de camp, 3 nids de foin, entrée de grotte, guide. Générateur : `tools/gen_kite.py`.
- Bras de la Reine (ébauche) : `/hunter airship chimera_ant_queen_arm`. Cratère noir, grand « bras » d'os et de chair rouge au centre, épaves, arbres morts, survivant. Générateur : `tools/gen_queenarm.py`.
- Palais royal de Kakin (ébauche) : `/hunter airship kakin_palace` (1 500 J). Enceinte rouge avec porte dorée et 4 tours d'angle, deux bassins, plateforme à 3 gradins, grande salle du trône (toit à étages, flèche d'or, trône sur estrade, tapis rouge), 2 ailes, chambellan et gardes. Générateur : `tools/gen_kakin_palace.py`.
- Meteor City (ébauche) : `/hunter airship meteor_city` (1 000 J, en (1700, 3900)). 8 montagnes de déchets, tour d'ordures centrale avec entrée de cachette, bidonville de 12 cabanes, marché de récupération, cimetière de véhicules, feux de camp, ferrailleur et habitants. Générateur : `tools/gen_meteor.py`.
- [x] CI : GameTest `nglVillageSketch` (village NGL : borne, cabane, halle, blé, tour de guet, 2 PNJ) + captures `99zv_ngl_arrivee`, `99zw_ngl_vue`.
- [x] CI : GameTest `mafiaHqSketch` (QG de la Mafia : borne, mur, bâtiment, flèche, parrain + gardes) + captures `99zx_mafia_arrivee`, `99zy_mafia_vue`.
- [x] CI : GameTest `masadoraSketch` (Masadora : borne, maison, mairie, flèche, fontaine, 2 PNJ) + captures `99zz_masadora_arrivee`, `99zza_masadora_vue`. Greed Island agrandie à l'est.
- [x] CI : GameTest `padokeaTownSketch` (ville de Padokea : borne, rail, croix rouge, hôtel, centre commercial, 4 PNJ) + captures `99zzb_padokea_arrivee`, `99zzc_padokea_vue`.
- [ ] En jeu : carte du dirigeable nette (plus de flou) ; arrivée directe dans un lieu sans plateforme qui apparaît puis disparaît ; plus d'animaux sauvages autour des lieux à l'arrivée.
- [ ] En jeu : `/hunter world normal` puis `/hunter world hxh` — on retrouve l'endroit quitté dans chaque monde (première fois : île de la Baleine / point d'apparition).
- [ ] En jeu : carte du dirigeable — un seul voile léger, repères discrets ; survol d'une région = nom + bordure blanche ; survol d'un lieu = région, nom, prix.
- [ ] En jeu : le guide de l'Examen est au village de l'île de la Baleine (monde HxH) ; depuis le monde normal, la quête dit d'aller dans le monde HxH (`/hunter world hxh`) au lieu de donner des coordonnées. L'ancien guide du monde normal est retiré au démarrage.
- [ ] En jeu : le prix du billet de dirigeable dépend de la distance depuis l'endroit où on est (hors monde HxH : depuis l'île de la Baleine).
- [ ] En jeu : minimap (touche M, uniquement dans le monde HxH) ; touches « = » / « − » (ou pavé numérique + / −) pour zoomer / dézoomer ; carnet (O) → bouton « Minimap » : glisser pour la déplacer, taille, zoom, remise par défaut. Les touches se changent dans les contrôles (catégorie HxH).
- [ ] En jeu : peur — par à-coups la vue zoome (champ de vision −30 %) et un tunnel sombre aux bords nets se referme (à vérifier : assez « crise de panique » ? intensité, durée du cycle).
- [ ] En jeu : organisations — on peut en avoir plusieurs (`/hunter org leave [id]`, le carnet les liste toutes) ; dès qu'on a le Nen on est « Utilisateurs de Nen » ; les Fourmis-Chimères (mobs et personnages Meruem, Neferpitou, Shaiapouf, Youpi) attaquent à vue les utilisateurs de Nen et l'Association ; si on attaque un membre d'une organisation, ceux qui sont autour (24 blocs) se retournent contre nous.
- [ ] En jeu : les mobs qui maîtrisent le Nen (personnages, mobs éveillés) se battent plus intelligemment : coup de pied à bout portant, frappe chargée (parfois ratée), pas de côté autour de la cible. Réglage dans `NenMobAI.chooseMove` / `windupTicks`.
- [ ] En jeu : les objectifs de quête avec coordonnées (guide, dirigeable de départ) affichent aussi la région (« x 4354, z 4143, Kakin »).
- [ ] En jeu : les personnages (Gon, Killua…) se promènent calmement hors combat et ne sont rapides qu'en combat.
- [ ] En jeu : les attaques de zone liées à la Volonté touchent au plus 12 cibles par éclat (plus de rafales coûteuses en foule).
- [ ] En jeu : succès (touche L) : onglet « Hunter x Hunter » avec licence, monstres vaincus (1/50/500), éveil et niveaux de Nen (10/25/50), étages de la Tour (50/100/200/sommet), régions découvertes (6 + Explorateur), premier objet fabriqué/acheté.
- [ ] En jeu : dans le monde HxH, plus aucun village de villageois, forteresse, épave ni portail en ruine (nouveau monde, ou chunks pas encore générés).
- [ ] En jeu : carte du dirigeable : République de Padokea colorée et nommée (survol), archipel de Mitene (NGL, Rokario, Hass, Gorteau-Ouest/Est) ; NGL est maintenant sur l'île la plus à l'ouest.
- [ ] En jeu : `/hunter darkcontinent known` puis ouvrir la carte du dirigeable : carte « Continent Noir connu » (Nouveau Monde, noms des régions, Lac Mobius, Continent Noir) ; `unknown` : carte classique. Les repères, le survol et le clic marchent comme sur la classique.

## Biomes par lieu (27 nov)
- **CI** `placesOverrideRegionBiome` (disque de lieu, rayon, déclaration au générateur).
- [ ] En jeu : les 12 lieux ont leur biome (herbe/feuillage, ciel), sans coupure trop brutale au bord du disque ; ajuster les rayons dans `data/hxh/dimension/world.json`. Les chunks déjà générés gardent leurs anciens biomes (nouveau monde ou zone neuve).

## Échelle ×20 (27 nov)
- **CI** : taille de la carte, destinations sur la terre, prix du billet (distances ×20), captures des lieux aux nouvelles coordonnées.
- [ ] En jeu : relief et côtes lisibles à cette échelle, lieux bien posés sur la terre (pas dans l'eau), prix des billets cohérents, carte et minimap justes, temps de chargement de chunks loin de l'origine. Anciens mondes : les lieux déjà posés restent à leurs anciennes coordonnées (nouveau monde conseillé).

## Village de l'île de la Baleine, extensions (28 nov)
- **CI** : `whaleIslandVillageIsBuilt` vérifie lanterne du phare, cloche de l'école, comptoir de l'épicerie, feu du campement ; captures 99zzs/99zzt.
- [ ] En jeu : bâtiments lisibles, rien ne flotte ni ne s'enfonce selon le terrain, échelle du phare utilisable, zone d'apparition du Navigateur toujours dégagée.

## Lot du 4 déc : Killua, Kurapika, Pitou, Illumi
- **CI** : Faster ! Faster ! (bulle de temps : mobs classiques, mobs Nen, entités personnalisées, entités Nen, flèches, joueur freiné), Godspeed 1 min, Poing électrique chargé puis déchargé au coup, laisse de Chain Jail et fin du port sans élan, pas de double contrôle (Terpsichora / Marionnette), pas de peur sous contrôle, arme et respawn unique du pantin, direction du plongeon de Pitou ; captures 99zzzi à 99zzzm (métamorphose squelette / Gon, Godspeed, Poing électrique).
- [ ] En jeu — Killua : Godspeed dure 1 min avec une barre « GODSPEED » ; Faster ! Faster ! (seulement en Godspeed) ralentit tout autour pendant 10 s (mobs, flèches de squelettes, joueurs freinés), Killua peut frapper ; images rémanentes bleues en Godspeed ; texture néon du Killua mob en Godspeed ; Poing électrique = orbe dans la main, effet au prochain coup avec image d'impact ; passive électrique = étincelles sur la cible ; yoyo (ficelle, flasques qui tournent) ; geste de lancer à l'éclair.
- [ ] **Son manquant** : un vrai son de taser / décharge électrique (Poing électrique, passive) — pour l'instant tonnerre et impact de foudre vanilla (voir `LoadedFist`).
- [ ] En jeu — Kurapika : laisse de Chain Jail à 6 blocs (la cible suit en même temps, sans décoller) ; sneak + Chain Jail puis la cible se libère : elle ne s'envole plus au relâchement ; chaîne classique (un anneau + crochet) différente de la prison (cage violette, Zetsu / < 15 %) ; Chaîne sainte = ruban de lumière verte qui monte le long du soigné.
- [ ] En jeu — Pitou : Bond = saut de ~7 blocs en avançant d'un bloc, puis plongeon vers le curseur, impact avec tremblement et éclats ; animations Bond / Griffes ; Docteur Blythe : plus de cordon ni de poupée restés après le relâchement ; Marionnette : le mob relevé garde son arme et ne se relève qu'une fois.
- [ ] En jeu — Illumi : métamorphose visible (squelette, Gon…) — si ça ne marche toujours pas, regarder les captures 99zzzi / 99zzzj (commande dev `/hunter disguise <type>`), barre « MÉTAMORPHOSE » ; un mob contrôlé n'a plus peur d'Illumi ; geste de lancer pour les aiguilles.

## Lot du 4 déc (midi) : retours sur Killua, Gon, Kurapika, Pitou, Illumi
- **CI verte** : organisation « Vengeance » de Kurapika (ennemie de la Brigade, à sens unique), Chain Jail (PV < 10 %, relance = retrait, enchaîné sans capacités), ruée de Pitou, chocs de Jajanken (ultime > classique, forces proches s'annulent), charge ultime ×2, Faster ! Faster ! (effet Temps ralenti, flèche 12× plus lente) ; captures 99zzzk à 99zzzo.
- [ ] Divers : la goutte « peur » est plus grosse et décalée (ne cache plus les stats du Gyo) ; Gyo au max : ligne d'aura des mobs à Nen ; `/hunter lowmax` (15 %) et `/hunter midmax` (50 %) ; rayons de trajectoire d'une flèche plantée disparaissent.
- [ ] Malédiction de Nen : seulement après avoir tué un personnage à Nen (nommé), 30 % de chances (effet : régénération d'aura ×0,5, dégâts −15 %, 20 min, seul l'exorciste l'enlève).
- [ ] Kurapika : se déguiser en membre de la Brigade (Illumi) attire Kurapika à vue ; un squelette ne s'attaque plus à Illumi déguisé en squelette.
- [ ] Killua, Faster ! Faster ! : la sphère bleue reste là où elle s'ouvre (la bulle aussi) ; mobs 12× plus lents (un zombie rapide est presque figé), flèches visiblement lentes, recharges et charges étirées ; l'effet « Temps ralenti » apparaît chez les joueurs et mobs pris dedans ; le voile d'écran est bleu, sans cadran d'horloge (le sépia et le cadran restent pour Netero). **Non vérifié en jeu** : la jauge de charge côté client (le curseur de la frappe chargée), qui n'est pas ralentie pour un joueur.
- [ ] Frappe chargée sous Faster ! Faster ! : le curseur de la barre monte 12× plus lentement (client et serveur).
- [ ] Killua : images rémanentes en silhouette de bloc (tête carrée, torse, bras, jambes) ; cheveux en pointes pour le mob Killua ; Poing électrique = boule de foudre façon Chidori dans la main (plus de sphère de Gon) ; Thunderbolt : le bras reste tendu tant que la touche est tenue.
- [ ] Gon : le Jajanken ne part plus en haut à gauche quand on regarde le ciel et se place un peu plus haut en vue normale ; l'ultime se charge jusqu'à 8 s (à mi-charge = l'ancien maximum, à pleine charge ×3) ; deux Jajanken de force proche se percutent (explosion commune), l'ultime écrase le classique.
- [ ] Kurapika, Chain Jail : barre « Résistance de la cible » (orange) qui monte chez Kurapika ; relancer sur la même cible la libère ; cible à PV < 10 % ou aura < 15 % : prison Zetsu ; un enchaîné ne lance plus de capacité ; Chaîne sainte verte sur soi aussi. **Non reproduit** : le cas « Killua se libère mais on peut encore le porter » — j'ai coupé tout port et toute inertie à la libération, à vérifier.
- [ ] Pitou : le bond a des dégâts liés à la hauteur de chute (×1 pour 7 blocs, jusqu'à ×3) ; pas de second bond en l'air (message « il faut avoir les pieds au sol ») ; accroupi + Bond = ruée de ~10 blocs en ligne droite qui défonce le mur devant, avec animation.
- [ ] Peur : plus de goutte, le corps frissonne (traits bleutés qui vibrent) et de la sueur tombe de la tête. Illumi déguisé en n’importe quelle créature : aucun mob ne l’attaque (sauf s’il les frappe).
- [ ] Illumi : les gestes de combat (coups, coup de pied, frappe chargée, lancer d'aiguille) se jouent maintenant sur le modèle emprunté. **Non vérifié en jeu** (pas de capture CI).

- Village de l'île de la Baleine : le sol sous le village est aplani (flats.txt), il ne doit plus être enfoncé de 3 blocs sous le terrain.
- Étiquettes Gyo/En : sur un mob dont le nom est affiché, les lignes (niveau, PV, durées, aura) s'empilent au-dessus du nom sans le chevaucher.
- Godspeed fini : plus d'images rémanentes ni de traînées (même si on a changé de vue entre-temps).
- Poing électrique : dégâts de décharge doublés (24) ; boule de foudre au bon endroit en vue subjective, aussi en Godspeed.
- Jajanken ultime : sphère blanche éblouissante qui gonfle jusqu'au rayon de l'explosion puis disparaît, la déflagration apparaît ensuite ; halo/étoile sans pixels (textures lissées).
- Encart de technique : le nom s'affiche en entier (bandeau élargi).
- Chain Jail : la chaîne n'expire plus (seule la résistance, ou Kurapika, la brise) ; elle disparaît sur-le-champ au lancer / à l'évasion / au relâchement, et reste visible pendant tout le port.
- Chaîne voleuse : condition = Yeux écarlates ; aspire la moitié de l'aura + vole une technique ; message du montant volé.

## Kite : Crazy Slot et ses 10 armes
- Roulette : `/hunter hatsu set kite`, sélectionner Crazy Slot, touche de technique. Une arme tombe (clown, faux, bâton, fusil, épée, arc, bouclier, marteau, bazooka ; le numéro mystère n'apparaît que sous 35 % de vie).
- Tant que l'arme est en main : pas de relance de la roulette (message), plus de coup de base / coup de pied / frappe chargée, plus de minage, de pose de bloc, d'objet ni de changement de case de la barre ; l'arme est dessinée à la main (vue subjective et 3e personne).
- Pour s'en servir : clic sur une cible, touche de frappe ou touche de technique ; elle est alors consommée et la roulette est de nouveau possible.
- Un mob Kite tire et frappe d'un seul geste. À vérifier en jeu : lisibilité des 10 modèles, placement en main, effet du bazooka/arc, bouclier (absorption + résistance).

### Crazy Slot : roulette animée, armes canon, numéro de survie
- Le tirage dure 2,5 s : clown, numéros qui défilent en ralentissant (barre d'action + tics), le résultat est déjà choisi, puis l'arme apparaît dans la main avec une explosion de Nen et une réplique du clown. Verrouillé (pas de coup, minage, pose) pendant le tirage aussi.
- N°2 faux = Silent Waltz : 15 blocs à 360°, gros dégâts, coupe troncs et feuilles (80 blocs max). N°3 massue : coup lourd + onde de choc. N°4 fusil : 3 tirs à 64 blocs.
- Numéro mystère : plus dans le tirage normal ; sort seulement quand un coup fatal frappe Kite (il survit à 2 cœurs, 3 s de protection, arme mystère en main, une fois toutes les 5 min).
- Pas encore fait : zoom/réticule du fusil, posture et grossissement de la faux, dispersion au mouvement.

### Crazy Slot : l'arme est une technique du menu (remplace la règle « frapper pour tirer »)
- Quand le tirage finit, le menu de techniques ne contient plus que l'arme (nom + description propres). Touche de technique = elle part, à tout moment, sans cible (carabine/arc/bazooka vers la visée, faux autour de toi). Elle est consommée même à vide, et Crazy Slots revient au menu.
- Plus aucun coup de base, clic sur mob ou frappe chargée tant qu'elle est en main ; minage, pose et changement d'outil bloqués aussi.

### Crazy Slots en modèles 3D GeckoLib (clown + 10 armes)
- Générateur : `tools/models/summon_clown.py` (clown) et `tools/models/kite_weapons.py` (10 armes `summon_kw_*`) ; les aperçus sortent dans `build/model-previews/`. Les fichiers geo/animation/texture générés sont versionnés.
- Tirage : le clown (jester rose et bleu, bouche articulée, langue, roulette à 10 secteurs numérotés) apparaît devant et à gauche de Kite, tourné vers lui ; la roulette tourne puis s'arrête sur le numéro tiré (animations `roll_1` à `roll_10`), il s'efface en fondu après le résultat.
- Arme : un modèle 3D animé dans la main droite (`Anchor.HAND`), joue `appear` à la matérialisation, `idle` en attendant, `attack` quand la technique part, puis s'efface. Remplace le dessin procédural (`KiteWeapons3D` supprimé).
- À vérifier en jeu : alignement de la roulette sur le bon numéro, placement/échelle de chaque arme en vue subjective et à la 3e personne (la main n'est pas animée : l'arme flotte à droite du corps), taille du clown par rapport à Kite, geste `attack` de chaque arme.

### Crazy Slots : armes en vrais objets tenus en main (remplace les armes « invoquées » devant le joueur)
- `/hunter crazyslot N` (N de 1 à 10, op) : lance toute la technique (clown, roulette, arme en main) avec le numéro N tiré d'office ; repart de zéro à chaque appel.
- L'arme est un objet GeckoLib (`kite_<nom>`) qui prend la place de l'objet tenu ; l'objet d'avant revient dans la même case après l'usage (ou tombe à la mort). Elle ne se jette pas, ne se déplace pas, ne se range pas.
- Usage, au choix : touche de technique, clic droit, et — corps à corps (n°1, 2, 3, 5, 7, 8, 9) — frapper un mob avec. Armes à distance (n°4 carabine, 6 arc, 10 bazooka) : touche ou clic droit. Dans tous les cas l'arme est perdue (même si ça rate), son geste d'attaque se joue (≈ 1 s) puis l'objet d'avant revient.
- Clown : la bouche s'ouvre en grand, un tambour de chiffres jaunes défile et s'arrête sur le numéro tiré (une animation `roll_N` par numéro).
- À vérifier en jeu : position/inclinaison de chaque arme à la 3e personne et à la 1re, geste d'attaque de chaque arme (et que le bras du joueur ne donne qu'un coup de bras générique), lisibilité du numéro dans la bouche, qu'aucun objet ne se perd (mort, déconnexion pendant le tirage, inventaire plein).

## Crazy Slots : tenues en main, gestes du corps et armes à projectile (retours du 5 déc.)
- `/hunter crazyslot N` puis regarder le joueur en vue F5 : chaque arme se tient comme son équivalent classique (bâton/épée/massue/marteau
  comme un outil, arc bandé à bout de bras, carabine à deux mains, bouclier devant la poitrine, bazooka sur l'épaule, faux immense
  bras tendu vers l'arrière).
- Lancer chaque arme : le corps entier suit (faux : tour complet, massue : coup latéral, épée : coup vertical + entaille, arc : corde bandée
  puis flèche qui part, bouclier : ruée, marteau : bond de 2-3 blocs puis slam, mystère : bras levés). La flèche n'est plus dans l'arc au repos.
- Faux : l'onde en cercle part de la hauteur de la lame (pas des pieds). Carabine : 3 balles sombres avec éclair blanc-jaune à la bouche,
  impacts adaptés (bloc / ennemi). Bazooka : obus de Nen visible, explosion au premier bloc ou ennemi, cratère de 3-4 blocs si `hxhNenDestruction`.
- L'arme ne peut plus être jetée (Q, clic hors inventaire), rangée dans un coffre / une grille de fabrication ou posée dans un cadre.
- Bouclier en main : arrête les flèches et projectiles.
- Le clown suit le joueur sans saccades quand on court (position interpolée côté client).
- Icône de l'effet « Arme de Crazy Slot » (plus de texture manquante) ; la fiche Hatsu de Kite décrit les dix armes.

## Faux n°2 (Silent Waltz) : modèle retravaillé
- Lame en croissant plus large (large au tiers, pointe très fine), tranchant clair, dos sombre, pointe libre qui ne traverse plus le clown.
- Clown dans son propre groupe (`clown_group`) avec collerette et plaque « 2 » sur le cône ; bones `weapon` et `blade` inchangés (animations intactes).
- À vérifier en jeu : silhouette en vue de face, de profil, de trois-quarts et de dos ; lame jamais coupée selon l'angle ; manche qui traverse le corps ou non pendant le geste.

## Outil de réglage des poses (touche ])
- En jeu, `]` ouvre un panneau à gauche : onglets Tête, Buste, Bras D/G, Jambe D/G, Arme 3e, Arme 1re ; pour chacun, rotation X/Y/Z et position X/Y/Z par pas de 1 (ou 10 avec « / »).
- Les valeurs s'AJOUTENT à la pose du code et s'appliquent en direct sur ton personnage (les réglages restent après fermeture du menu ; « Tout remettre » les efface). Pour l'arme : prendre un Crazy Slot avec `/hunter crazyslot <1..10>` avant d'ouvrir le menu.
- Bouton « Copier » : copie les réglages dans le presse-papiers et écrit `hxh_pose_export.txt` dans le dossier du jeu ; colle-les dans le chat pour que je les intègre au code.
- Limites : les bras en vue subjective ne sont pas réglables (seulement l'arme, onglet « Arme 1re »).
- Onglet « FX » : à droite, ◄ ► choisit un effet (toutes les sortes d'effets de Nen, et chaque image dessinée), − + règle sa taille, « ▶ FX » le lance devant toi (côté client), « ▶ Hatsu » lance la technique de Hatsu sélectionnée (comme la touche d'incantation), « ✕ FX » efface. Les six lignes de l'onglet décalent (x droite, y haut, z avant, en blocs) et font pivoter (autour du centre de ton corps) tous les effets dont tu es la source, y compris ceux de tes vraies techniques (ex. charge du Jajanken). Le bouton « Copier les changements » ajoute à l'export l'effet sélectionné et sa taille.
- Limites : les projectiles en vol (entités) et les créatures invoquées (clown, démon…) ne sont pas déplacés par ce réglage, seulement les effets dessinés par NenFx.

## Faux n°2 : finition de la lame et pose réglée (6 déc.)
- Manche inchangé (droit). Lame : arc large et peu profond dans son propre plan, pointe longue et effilée, plus aucune ondulation en profondeur, plus fine et plus lisse (64 segments).
- Pose tenue réglée avec l'outil de pose : bras droit levé, tête légèrement baissée, arme tournée/décalée en 3e personne. À vérifier : la lame passe devant Kite, le manche derrière, le raccord manche/lame est naturel.
- Faux n°2 en vue subjective : tenue de repos réglée avec l'outil de pose (rotation -60°/40°, décalage 0,30 / 0,40). À vérifier : on voit le manche et un bout de lame sans que l'arme masque l'écran.

## Fusil Crazy Slots n°4 (6 déc.) — refonte
- Modèle : corps long et fin, canon droit allongé (bouche à frein), clown 3D plus gros au-dessus/arrière avec plaque « 4 », deux petites mains blanches.
- Pose : une seule main sur la poignée, bras devant en diagonale, canon vers le bas, clown vers l'épaule droite. Vérifier visage non masqué, vues face/dos (`99zzzt04e/f`).
- Réglage fin possible avec l'éditeur de pose (`]`, onglets Arme 3P/1P).

## Sceptre n°1 idle + faux n°2 en 3 temps (6 déc.)
- Sceptre : tenue idle réglée (rot -20,0,0 pos 0,-0.2,0.1).
- Faux : repos -> chargement vers l'extérieur (tick 6, rot 0,-20,-40 pos 0.52,-0.02,-0.14) -> coup final sec (tick 9, SNAP). Vérifier la fluidité du geste.

## Tenues idle armes 3, 5, 6, 9, 10 + visée au curseur (6 déc.)
- Réglages éditeur intégrés (ADJ3 : masse, épée, arc, marteau, bazooka). Fusil n°4 et bazooka n°10 : bras et arme suivent le curseur (aim) comme l'arc.

## Tenues 1re personne armes 4/5/6 + arc bandé (6 déc.)
- ADJ1 intégrés (fusil, épée, arc). Arc : flèche encochée et corde tendue en permanence (visible en 1re personne), relâchée à l'attaque.

## Faux plus rapide, fusil n°4, bazooka bras gauche (6 déc.)
- Faux : charge au tick 4, coup final au tick 6, tour fini au tick 18, retour au tick 26 ; la coupe part au tick 6 (avant 9) pour rester synchrone.
- Fusil n°4 : bras droit absolu (-86,48 / 4,34 / 8,59), arme rot(-50,0,0), regard droit devant.
- Bazooka n°10 : bras gauche absolu (-98,74 / 74,89 / 0) et épaule reculée de 2 px.

## Menu de pose : pause et ralenti des effets (6 déc.)
- Onglet FX : bouton « Pause / reprise » et flèches de vitesse (×0,05 à ×1). Lancer un effet, le mettre en pause pour le placer, le ralentir pour caler le geste.

## Chain Jail : maillons rectangulaires (6 déc.)
- Les chaînes du Chain Jail (anneaux autour du corps et barreaux) sont faites de maillons plats rectangulaires alternés de face / de chant, au lieu d'anneaux ronds. Vérifier en vue subjective et en 3e personne (couleur inchangée).

## Aiguilles : point de départ (6 déc.)
- Les aiguilles partent maintenant de la main décalée de (0,15 droite, 0,30 haut, 1,50 derrière) dans le repère du lanceur. Remettre le décalage FX de l'éditeur à zéro avant de revérifier, sinon il s'ajoute.

## Boule chargée devant la main (6 déc.)
- En vue subjective, la boule du Jajanken (et autres boules tenues) est redessinée après la main, profondeur vidée : elle passe devant la main. Vérifier `99zzzf`/`99zzzg` (regard bas) et que rien d'autre dans l'interface n'est perturbé.

## Retouches modèles — audit volume 3 (8 déc.) : Gon, Gon adulte, Ging, Gotoh, Hanzo
- **Gon adulte** : morphologie d'abord — épaules ~30 % plus larges, torse plus profond, bras/cuisses/mollets nettement plus épais, tête un peu plus grande ; cheveux plus larges et plus épais. Vérifier face, profil et dos (le corps ne doit plus paraître minuscule face à la chevelure ; cheveux toujours très sombres).
- **Hanzo** (tenue de l'examen) : haut noir, épaulières matelassées épaisses, foulard rouge noué (nœud + pans), sourcils plumeux effilés, bandelettes crème enroulées aux poignets et chevilles, pantalon gris, bandoulière en diagonale ; lame cachée retirée (aucune arme).
- **Ging** (présentation) : chemise ample à manches longues, pantalon clair ample sur bottes noires hautes étroites, panneau de tissu sans manches en pans (devant/dos), ceinture sombre, écharpe gris-bleu, turban beige relevé (front dégagé, mèches noires), pointes groupées moins nombreuses, barbe courte irrégulière, yeux noisette mi-clos.
- **Gotoh** : ligne de front nette, lunettes fines et anguleuses (branches visibles de profil), barbe courte taillée, veste ajustée avec revers/col/cravate/poignets blancs (moins de bandes verticales), yeux étroits.
- **Gon** : mèches en groupes (3 petites mèches ajoutées), pointes teintées de vert très foncé / base noire, yeux noisette plus grands, joues rosées, mâchoire adoucie, ourlet rouge continu, détails genou/botte simplifiés (bandes + piqûre). Captures : `99zzzx*` (scénario rapide).
- Limites : vues de dessus non captées par l'autopilote ; les mèches de Ging/Gon restent des blocs (pas de tissu souple).

## Retouches modèles — audit volume 4 (9 déc.) : Hisoka, Illumi, Kalluto, Killua, Kite
- **Hisoka** : coiffure réorganisée — masse plaquée au crâne + 6 mèches dominantes larges et longues dirigées vers l'arrière/le haut (longueurs, largeurs et inclinaisons très différentes), 3 petites mèches ; tenue, palette et marques étoile/larme inchangées.
- **Illumi** : chevelure en 5 grandes nappes arrière sur deux plans + 4 mèches fines plus longues, deux sections latérales qui encadrent le visage (épaules et bras lisibles), frange en 6 mèches fines ; longueur conservée.
- **Kalluto** : dessus aplati, mèches plus larges (moins de bandes), bas du carré aux longueurs légèrement inégales, frange en 5 mèches ; kimono : col en V avec pan par-dessus, bas de manches évasés, motifs clairsemés de tailles variées.
- **Killua** : moins de mèches (5 dominantes de directions/tailles variées, 3 intermédiaires, 5 petites), argent légèrement plus foncé/varié, frange irrégulière ; tenue et visages inchangés.
- **Kite** : trois plans de mèches (arrière : 6 nappes larges + 5 mèches fines longues ; latérales le long des épaules ; avant devant le manteau), casquette à calotte bombée en 3 niveaux et visière incurvée.
- Captures : `99zzzy*` (scénario rapide). Limites : vue de dessus non captée en jeu ; le dôme de la coupe de Kalluto reste un peu « casque » (généré par le crâne commun) ; texte logo/accessoire inchangé.

## Charge du Jajanken : plus de gros disque blanc (10 déc.)
- La boule chargée n'est plus une sphère/halo qui sature en blanc : noyau chaud + enveloppe très translucide, et des traînées d'aura qui convergent en spirale vers le poing (plus nombreuses et vives avec les paliers), couleurs orange → ambre → or pâle (jamais blanc plein). Le Jajanken ultime (« epic ») garde l'ancien rendu.
- À tester : tenir la touche de lancement 3 s en vue subjective (regard droit, vers le bas) et en 3e personne ; vérifier que rien ne couvre l'écran. Capture : `99zzzg2`.

## Jajanken : Pierre — chaîne d'animation revue (10 déc., 2)
- **Charge** : plus de flash blanc aux changements de palier : une onde de couleur (anneau) jaillit du poing ; l'aura converge toujours en spirale vers le poing.
- **Vol** : la Pierre lancée est une comète d'aura (cœur chaud, enveloppe translucide, flammes d'aura qui s'enroulent, longue traînée effilée), orange → or. Le Jajanken ultime garde sa sphère blanche.
- **Impact** : pointes et noyau moins blancs (30 % de blanc au lieu de 60 %), boule de feu translucide qui gonfle ; onde de choc au sol inchangée.
- À regarder : charge complète en 1re et 3e personne, lancer (traînée visible derrière la boule), impact sur un mur/un mob. Dis-moi s'il reste un flash blanc et à quel moment (charge / départ / impact).

## Ren et Jajanken « comme l'anime » (10 déc.)
- **Flashs** : l'éclat de l'ultime est une sphère dorée translucide de 4 ticks (éclat d'écran doré ≤ 2 ticks, 30 % max) ; plus aucun disque/voile blanc prolongé. Le voile d'éblouissement est ocre clair.
- **Ren** : aura or (couleur tirée à 60 % vers l'or), cœur blanc-jaune, fines lignes verticales dorées qui pulsent autour du corps et au-dessus de la tête, lueur dorée au sol, décor de l'écran légèrement assombri (joueur local, 20 %).
- **Jajanken classique/ultime** : arcs orange-or qui convergent vers le poing en sphère lumineuse, lignes radiales qui filent vers le poing (plus denses/rapides en ultime : arcs ×1,8, noyau plus gros), anneau de couleur au changement de palier, comète dorée au lancer (plus grosse en ultime), impact + onde de choc, poussière (POOF + fumée) et cratère (ultime).
- Captures : `99zzzz1*` (Ren), `99zzzz2*` (classique), `99zzzz3*` (ultime). Limites : le poing ramené au torse dépend de la pose `CHARGE` existante (non modifiée) ; assombrissement uniquement pour le joueur local.

## Ren : génération d'aura dès le niveau 50 (10 déc.)
- À partir du niveau 50 de maîtrise du Ren, le Ren régénère de l'aura : ×1,2 de sa consommation au niveau 50, +0,02 par niveau (×2,2 au niveau 100), donc le bilan devient positif. Avant le niveau 50, rien ne change.
- À tester : `/hunter` pour mettre Ren à 50 puis 100, passer en Ren et regarder la jauge d'aura monter ; à 49, elle doit descendre.

## Ren / Jajanken : retouches d'après la revue vidéo (10 déc.)
- **Ren** : plus de disque au sol. Flammes plus nombreuses, plus fines et qui ondulent davantage ; 44 fines lignes verticales dorées qui vivent 5-9 ticks puis réapparaissent ailleurs (crépitement) ; silhouette dorée un peu plus lumineuse.
- **Jajanken** : lignes de vitesse fines et courtes qui foncent vers le poing puis réapparaissent dans une autre direction (plus de bâtons plantés) ; deux anneaux d'énergie qui tournent serré autour du noyau ; débris de bloc projetés à l'impact (classique 35, ultime 90) en plus de la poussière.
- Non touché : la pose de charge/frappe (animation existante) et le zoom/FOV (le mod n'en change pas ; les changements vus dans la vidéo viennent probablement du scénario de capture ou de l'image d'impact manga).

## Charge du Jajanken en 1re personne — passe 1 (10 déc.)
- Orbe plus grosse dans la main (classique ×1,7, ultime ×1,9), lignes de vitesse fines et uniformes (plus d'épines), arcs en spirale plus épais orange chaud → or, ultime : arcs ×2,4 et 4 anneaux au lieu de 2.
- Captures décalées : `99zzzz2*` (classique) et `99zzzz3*` (ultime), avant le départ du coup, plus une vue de face.
- Constaté en CI : à ~80 ticks le coup classique est déjà parti ; l'impact contre un mur proche remplit l'écran de grands rayons jaune pâle (à traiter à l'étape impact).

## Jajanken : aucune aura sur le corps pendant la charge ; plus d'anneaux « atome » ; impact sans rayons géants (10 déc.)
- Dès que la boule est dans le poing (classique ou ultime), l'aura du corps (flammes, lueur, vapeur) disparaît pour le lanceur, y compris les autres joueurs qui le regardent ; elle revient au départ du coup.
- Charge : plus d'anneaux orbitaux ni d'anneau de changement de palier ; uniquement noyau, arcs en spirale (plus nombreux) et lignes de tension fines.
- Impact : pointes plafonnées (longueur ≤ 2,2 + 0,5×taille blocs, largeur ≤ 0,14) au lieu de rayons de la taille de l'écran.
- Ren : 72 micro-lignes verticales, du sol jusqu'au-dessus de la tête.

## Jajanken : transfert de l'aura du corps vers le poing (10 déc.)
- Au début de la charge, l'aura du corps se retire **progressivement** (~1,2 s) au lieu de disparaître d'un coup ; en 3e personne, des rubans d'énergie jaune-or → orange partent des côtés du corps, à toutes les hauteurs, et s'incurvent vers le poing droit (intenses au début, plus rares ensuite).
- Lignes radiales contrastées : claires et sombres (encre) en alternance vers le poing ; micro-lignes verticales pulsées et étincelles dorées autour du poing (plus nombreuses avec la charge).
- Pic final : dans les ~16 derniers ticks avant le départ automatique, le noyau grossit/brille (cœur jaune très clair) et les lignes radiales s'intensifient. Un lancer relâché plus tôt n'a pas ce pic.

## Style « anime » : Ren en enveloppe + Jajanken en rubans spiralés (10 déc., soir)
- **Ren** : les pointes fines sont remplacées par une grosse enveloppe d'aura en goutte (large en bas, haute et effilée), trois couches (cœur blanc-jaune, corps jaune dense, bord jaune-or) dont le contour est en dents de scie qui monte et vacille ; micro-lignes verticales conservées. Le contour noir encré de l'anime n'est pas reproduit (seul l'assombrissement de l'écran).
- **Charge du Jajanken** : 7 rubans (12 en ultime) en spirale qui arrivent tous au centre (effilés aux bouts, plus larges au milieu) ; centre à deux couleurs (cœur jaune-blanc, halo et pointes orange) ; cercle de petits traits autour de l'orbe qui s'allument un à un avec la charge (jauge), plus de traits en ultime.

## Jajanken « Razor » / « Gon adulte » : impact sans cônes, ambiance ultime (10 déc., soir)
- Impact : les grands cônes sont remplacés par de fines traînées lumineuses courtes qui jaillissent du point (plafonnées), en plus de la boule de feu translucide, de l'onde de choc, de la poussière et des débris (classique modéré, ultime beaucoup plus large).
- Charge : plus de petits bâtonnets verticaux autour du poing (il reste les étincelles dorées).
- Ultime : l'écran du lanceur s'assombrit peu à peu pendant la charge (jusqu'à 25 %) pour une pression plus lourde.

## Jajanken : poing d'aura plutôt que projectile magique (10 déc., soir)
- Charge (3e personne) : une gaine d'aura dorée enveloppe le poing et l'avant-bras (plus longue et plus épaisse en ultime : presque le bras entier), en plus de la boule compacte.
- Lancer : la boule est moins « comète » (traînée environ deux fois plus courte, flammes plus courtes).
- NON fait : transformer la Pierre en vrai coup de poing instantané (au lieu d'un projectile qui vole et creuse). C'est un changement de mécanique (portée, creusement, portage de la cible, tests) : à valider avant de le faire.

## Jajanken Pierre (nouvelle version) : coup de poing chargé, classique et ultime (10 déc., nuit)
Techniques `gon_rock_new` (classique) et `gon_rock_new_epic` (ultime, niveau de Nen 60), à côté de l'ancien Jajanken qui est inchangé.
- [ ] Maintenir la touche : le joueur prend une pose « prêt à frapper » (bras armé devant lui) et ne bouge plus ; son aura de corps redescend et sa protection baisse (jusqu'à +60 % de dégâts subis), toute attaque reçue interrompt la charge.
- [ ] Un petit cercle d'aura apparaît dans le poing et grossit avec la charge ; en vue subjective le bras et le cercle doivent être visibles en bas à droite, vers le centre.
- [ ] Ultime : charge plus longue ; la sphère devient blanche et éblouissante (voile blanc en vue subjective).
- [ ] Relâcher : coup de poing à 2 blocs devant (portée identique classique/ultime) ; dégâts proportionnels à la durée de charge (classique 5 → 20, ultime 16 → 80).
- [ ] Classique : ne détruit rien. Ultime : tranchée dans le sol et ce qu'il y a derrière la cible (profil du croquis : creusement sous le sol et arc dans le ciel), identique avec ou sans ennemi, seulement si la règle NEN_DESTRUCTION est active.
- [ ] À l'impact : image d'impact (lignes de manga), léger ralenti, zoom/secousse de caméra ; l'ultime passe brièvement en caméra de dos si on est en vue subjective.
- Non vérifié visuellement : la finesse des lignes rouges du profil, le ralenti en vrai jeu (CI uniquement).

## Jajanken ultime (nouvelle version) : aura façon anime, rafales brèves (10 déc., nuit)
- [ ] Entre les rafales, l'aura est une masse compacte et bosselée (noyau jaune clair, couche orangée, enveloppe dorée, traînées qui tournent) ; le poing reste identifiable au début ; plus aucun anneau ni cercle parfait.
- [ ] Rafales : toutes les ~2 s (de plus en plus rapprochées) la masse gonfle d'un coup, des filaments courbes (fins/longs et épais/courts) jaillissent, un flash presque blanc et de longs rayons dorés apparaissent puis disparaissent brutalement ; dernier éclat plus fort juste avant le départ. Les rayons ne restent pas pendant toute la charge.
- [ ] Coup : l'aura reste serrée autour du poing, courte traînée derrière lui ; ce n'est pas un projectile.
- [ ] Impact : flash blanc-jaune bosselé, rayons très courts et intenses, onde de choc irrégulière, nombreuses particules (débris du bloc touché, étincelles dorées, poussière).
- Captures CI : 99zzzzB3a à B3f (rafales vues de face).

## Kick & Jajanken : cinématique de Gon adulte — une seule technique `gon_kick_jajanken` (12 déc.)
Une seule attaque en deux versions : la charge du Jajanken dure le vrai temps de la version (50 ticks pour la classique, 130 pour l'ultime) et la cible revient devant Gon pile quand elle se termine. Cible à moins de 4 blocs devant soi, sinon « Aucune cible » et rien ne part. Classique : coût 60, recharge 20 s, poing 20 ; ultime : coût 140, recharge 30 s, niveau de Nen 60, poing 80.
- [ ] Coup de pied : la cible est lancée très haut (jusqu'à 13 blocs, moins sous un plafond) puis reste totalement figée : plus aucune IA ni gravité, elle ne bouge pas d'un pouce et ne peut ni attaquer ni lancer de technique.
- [ ] Aucune chute pendant la séquence ne crée de crevasse ou ne casse de blocs (ni pour Gon ni pour la cible), ni dans la minute qui suit.
- [ ] Plans : A action → B la caméra monte avec la cible → C coupe sur Gon pendant la charge → F plan bas sur la cible qui retombe en tournant sur elle-même (deux tours, arrive debout) → E plan serré sur le poing à la fin de la charge et pendant le coup → D impact de côté → suivi de la cible propulsée au loin.
- [ ] Charge : à la version ultime, rafales d'aura brèves (flash, filaments, rayons) puis retour compact ; explosion finale juste avant le coup.
- [ ] Le poing touche physiquement (pas de projectile) : flash, rayons courts, onde de choc, particules ; chute de la cible : poussière et débris.
- [ ] Annulation : si Gon meurt ou se déconnecte, la caméra revient et la cible est libérée (gravité et IA rétablies).
- Réglages à ajuster : hauteur (`RISE_HEIGHT`), durées (`FALL_TICKS`, `CHARGE_AT`, `PUNCH_REACH`), distances de caméra (`KickJajankenClient`), dégâts et temps de charge (enregistrement dans `Techniques`).
- Limites : la caméra ne suit que le lanceur ; les autres joueurs voient poses, effets et la rotation de la cible. Un joueur pris pour cible est repositionné chaque tick par le serveur (non testé en vrai multijoueur).

## Dummy2 : ne bouge jamais seul, mais recule quand on le frappe (11 déc.)
À chaque tick, `dummy2` (et tout mob « stationary ») n'a ni but, ni cible, ni consigne de marche/saut, même si un autre système lui redonne un but (riposte, Nen). La vitesse acquise (recul, poussée, chute) n'est pas touchée. Il reste un mannequin : il encaisse (dégâts visibles) mais ne meurt pas et se régénère.
- [ ] `/hunter spawn dummy2` : il ne marche pas, ne se tourne pas vers toi et ne riposte pas, même frappé de nombreuses fois.
- [ ] Un coup / un Jajanken / un Kick le projette comme un autre mob.
- [x] CI : `movableDummyNeverWalksButIsKnockedBack`.

## Kick & Jajanken ultime : même creusement que le Jajanken ultime, vol rasant et gros cratère (11 déc.)
- **Montée/descente** (les deux versions) : la cible monte en ralentissant, sans jamais s'immobiliser en l'air ; son sommet est l'instant où elle commence à redescendre, toujours pile devant Gon à la fin de la charge. Hauteur : 13 blocs (classique), 18 (ultime).
- **Ultime, au poing** : même creusement que le Jajanken ultime (coin dans le sol et les murs, mêmes lignes du cône côté client).
- **Ultime, la cible** : elle file droit devant en rasant le sol sur ~46 blocs (vitesse 3,6 → 1,8 b/tick), perce tout ce qui est sur son chemin (conduit qui s'élargit), vole à altitude constante au-dessus de la tranchée creusée par le poing (elle ne tombe pas dedans, et le vol ne s'arrête plus au premier frottement) et s'écrase dans un gros cratère, seulement s'il est à plus de 12 blocs de Gon (cuvette de 5 blocs + sphère ouverte de 3,2). Rien n'est cassé si la règle de destruction est désactivée (elle s'arrête au premier mur).
- [ ] Ultime contre une plaine : sillon qui s'enfonce en pente douce, gros cratère à environ 46 blocs.
- [ ] Ultime contre une colline ou un mur : le chemin est percé, pas de rebond ni de blocage.
- [ ] Classique : inchangé côté projection (pas de destruction).
- Non vérifié : joueur pris pour cible (position imposée chaque tick), nombre de blocs cassés par tick sur de gros serveurs.
- [x] CI : `unleashedKickCarvesTheWallAndSendsTheTargetFar`, montée sans palier dans `kickJajankenKicksUpThenPunchesTheTarget`.

## Kick & Jajanken : calibration d'après le guide « Gon adulte vs Pitou » (11 déc.)
- Plan de coupe sur la cible en apesanteur allongé : descente de 26 ticks (~1,3 s) au lieu de 22.
- **Hitstop** de 4 ticks au contact : poing, cible et caméra figés, puis éjection. Plan large de trois quarts à ~5 blocs, FOV ouvert (~+10°) au contact au lieu du zoom, secousse décroissante sur 8 ticks (2°). Zoom de charge limité (-12 %, puis -15 % sur le poing).
- **Éjection** (classique) : vitesse horizontale 2,8, verticale 0,45 posée directement ; traînée de fumée blanche et étincelles dorées pendant 20 ticks ; corps renversé de 70° vers l'arrière tant qu'elle file à plus de 0,6 bloc/tick ; traits de vitesse plein écran 6 ticks, centre vide.
- **Follow-through** : pose d'extension tenue ~10 ticks après le contact avant le retour en garde.
- [ ] Le hitstop se lit bien (poing visible au contact, pas de saccade).
- [ ] La traînée suit la cible sans la masquer ; le renversement s'arrête quand elle ralentit.
- [ ] Traits de vitesse : lisibles sans masquer la collision.
- Non appliqué : charge ramenée à 45 ticks (reste le vrai temps du Jajanken : 50 classique, 130 ultime), ralentissement de Gon (il est déjà planté), orbe (déjà refait).
- Non vérifié : fumée d'étincelles « dorées » faite avec l'effet de cire (WAX_ON), à juger à l'écran.

## Kick & Jajanken : caméra sur la chute + aura moins envahissante (11 déc., d'après ta vidéo)
- Constat sur la vidéo : pendant la charge (5 s en unleashed) on ne voit que Gon ; la cible n'apparaît qu'un instant en haut du cadre, et la coupe sur elle est trop près (bras de Gon énorme au premier plan). De grosses bulles blanches translucides enveloppaient Gon à chaque éclat de la charge.
- Montée : contre-plongée depuis le sol, la caméra recule au fil de la montée.
- Descente (1,5 s) : plan large à 6 + 0,7 × hauteur blocs de côté (≈ 18 blocs en unleashed), à hauteur d'homme, visée entre la cible et Gon : on voit toute la hauteur de la chute, la cible tombe vers Gon en bas du cadre. FOV +8 %.
- Aura de charge : les éclats gonflent l'orbe de +80 % au lieu de +170 %, et la bulle blanche est plus petite et nettement plus transparente.
- [ ] La cible reste dans le cadre de son sommet jusqu'au contact (ajuster la distance sinon).
- [ ] Plus de bulle blanche qui masque Gon pendant la charge.
- Non traité : la charge reste longue (130 ticks) avec seulement Gon à l'écran ; une coupe supplémentaire sur la cible en plein milieu est possible.

## Kick & Jajanken ultime : la cible ne partait pas (11 déc., 3e correctif)
- Cause probable : le coup déclenche l'« image d'impact » du jeu (palier dévastateur), qui fige la cible et Gon sur place pendant 16 ticks ; pendant ce temps la vitesse donnée à la cible était écrasée, puis le vol expirait près de Gon. Elle est maintenant annulée à l'éjection et à chaque tick du vol.
- Test de régression : `unleashedKickIgnoresTheImpactFreeze` (fige volontairement les deux au contact, la cible doit filer à plus de 25 blocs).
- [ ] En jeu : la cible part en ligne droite, très loin, dès la fin de l'arrêt sur image.
- Non confirmé : je n'ai pas vu directement le gel dans ta vidéo, c'est la seule cause que j'ai trouvée dans le code qui colle à ce que tu décris.

## Kick & Jajanken ultime : plan de la chute sans Gon (11 déc., nuit)
- Plan de la descente : la caméra est de l'autre côté de la cible (devant elle, à 4 + 0,55 × hauteur blocs de son point d'arrivée), à hauteur d'homme, visée dans la moitié haute du cadre. Gon est derrière la caméra par rapport à la cible, donc hors champ ; il n'apparaît qu'en bas du cadre, au tout dernier moment.
- [ ] On ne voit que la cible qui tourne et tombe ; la coupe suivante revient sur Gon qui finit sa charge.

## Kick & Jajanken : une seule technique (version ultime), vol mené par le serveur, caméra de chute (12 déc.)
- **Une seule technique** : « Kick & Jajanken » = l'ancienne version ultime (charge de 130 ticks, poing ultime, projection rasante, décor détruit, gros cratère). La version classique et la version « sans retenue » séparée n'existent plus (le kit de Gon passe de 12 à 11 techniques, la numérotation du cycle est décalée d'un cran).
- **Projection** : la cible n'est plus poussée par la physique (friction, règles de recul des mobs à stats, gel d'impact pouvaient la retenir). Le serveur la déplace position par position, comme pendant la montée et la chute : 3,6 puis 1,8 bloc/tick sur ~46 blocs, à altitude constante, en perçant ce qui est devant elle. Un obstacle qui résiste 5 ticks de suite l'arrête.
- **Caméra de la chute** : refaite relative à la cible : à ~9 blocs devant elle, un peu plus bas, elle descend avec elle (contre-plongée qui s'aplatit), toujours centrée sur la cible, jamais à moins de 3,5 blocs d'elle même si un bloc gêne. Journaux « [HxH] caméra chute » (client) et « [HxH] Kick & Jajanken : vol » (serveur) pour diagnostiquer.
- [ ] La cible part très loin en ligne droite après l'arrêt sur image (aussi sur le Dummy2 « mobile »).
- [ ] On voit la cible tomber en tournoyant, de son sommet jusqu'à Gon, sans Gon à l'écran.
- [ ] Enchaînement : coup de pied, montée, charge, chute, retour sur le poing, impact, projection, décor détruit.

## Jajanken Pierre : posture, couleurs, lisibilité et formes (retour « anime », 11 déc.)
- **Posture** : deux gardes distinctes. Classique (esprit Gon vs Razor) : buste penché en avant, poing tiré en arrière, main gauche ouverte devant, frappe bondissante avec prolongement net. Ultime (Gon vs Pitou) : garde plus basse et plus large, buste très penché, bras gauche en contrepoids, frappe plus lourde et plus longue (nouvelles animations `JAJANKEN_READY_EPIC` / `JAJANKEN_STRIKE_EPIC`). Le coup final du Kick & Jajanken garde sa pose d'origine.
- **Couleurs (classique)** : cœur presque blanc, couche dorée, bords ambrés qui crépitent (petits arcs brisés), étincelles blanches vers le centre. Le flash blanc 1-2 images à la frappe est l'image d'impact existante.
- **1re personne** : sphère plus petite et ancrée dans le coin du poing (la cible reste lisible), tout se resserre sur le poing dans les 3 derniers ticks de charge.
- **Formes** : classique = anneaux concentriques qui convergent vers le poing + onde frontale nette face au coup ; ultime = arcs plus brisés/anguleux qui convergent vers le centre juste avant l'éclat final, et cône de destruction à 4 arêtes irrégulières qui part du point d'impact et s'évase.
- [ ] Classique en 3e personne : anneaux qui convergent, corps penché, onde frontale au contact.
- [ ] Ultime en 3e personne : garde nettement plus basse que la classique, arcs convergents avant l'éclat, cône qui part bien de la cible.
- [ ] 1re personne : la cible n'est plus cachée par la sphère juste avant la frappe.
- Limites : bras invisible en 1re personne toujours non résolu ; débris en vraies entités (blocs projetés) non faits, ce sont des particules de blocs.

## Coup de pied fort : la cible qui retombe ne creuse plus de puits (11 déc.)
Avant : après un Kick fort, la cible lancée loin puis retombant creusait un puits sans fond (le tunnel continuait vers le bas) et faisait en plus un cratère de chute. Maintenant : le tunnel ne vaut que pour une course à peu près horizontale (il s'arrête dès que la cible pique vers le bas), et une cible projetée n'a qu'un seul effet au sol (cuvette d'écrasement ou trou de mur), jamais le cratère de chute par-dessus.
- [ ] Kick fort vers le haut / à plat sur une grande plaine : la cible retombe loin et fait une seule cuvette, pas de puits.
- [ ] Kick fort contre une montagne : le tunnel horizontal se perce toujours.
- [ ] Une chute normale de très haut (sans coup) creuse toujours son cratère.
- [x] CI : `fallingKickTargetDoesNotDigAShaft`.

## Mannequin mobile : `/hunter spawn dummy2` (11 déc.)
Comme le mannequin d'entraînement (encaisse sans mourir, se soigne vite, accroupi + clic droit pour le ranger) mais sans IA coupée : il ne bouge jamais de lui-même (aucun but, ne vise ni n'attaque), et il est poussé par les coups, la gravité et les projections. Aucune résistance au recul.
- [ ] `/hunter spawn dummy2` : il apparaît, reste immobile.
- [ ] Un coup / un Jajanken le repousse, et il reste là où il atterrit.
- [ ] Après avoir quitté puis rechargé le monde, il ne se met pas à marcher.

## Kick & Jajanken : vraie caméra de cinématique (12 déc.)
Cause trouvée grâce à la surimpression de la CI : NeoForge déclenche l'événement d'angles à l'intérieur de `Camera.setup`, qui replace ensuite la caméra à 4 blocs derrière Gon. Seuls les angles étaient donc appliqués, jamais la position : la caméra « sur la cible qui retombe » regardait dans la bonne direction mais depuis Gon. Un mixin (`CameraMixin`) impose maintenant la position en fin de `setup`.
- [ ] Pendant la chute (≈ 20 ticks avant la fin de la charge) on voit la cible retomber en tournoyant, vue d'en dessous et de loin, **sans Gon à l'écran**.
- [ ] Puis la caméra revient sur Gon qui finit de charger, la cible atterrit devant lui, image d'impact, et le poing l'envoie loin en ligne droite (la caméra de suite la regarde partir).
- [ ] Cible « Movable dummy » (`/hunter spawn dummy2`) : elle est bien projetée (GameTest : plus de 25 blocs), reste en vie, et retombe normalement.
- [ ] Vérifier les autres plans (contre-plongée du coup de pied, plan large de l'impact, suivi) : jusqu'ici ils n'avaient jamais eu la bonne position, leur cadrage est à valider/ajuster.

## Kick & Jajanken : destruction par l'éjection seule + retour caméra en douceur (12 déc.)
- Le creusement « classique » du Jajanken (coin de roche devant Gon) est retiré : seul ce que la cible détruit en volant (cratères le long de la trajectoire + gros cratère d'arrivée) casse des blocs.
- À la fin de la cinématique la caméra ne saute plus sur le joueur : elle glisse de sa dernière position vers la vue normale (≈ 1,4 s, ease in/out), en fondant aussi les angles.
- [ ] Derrière Gon, le décor n'est plus creusé juste après le coup ; seule la trajectoire de la cible l'est.
- [ ] Quand la cible s'écrase, retour sur le joueur sans saut ni à-coup (en 1re comme en 3e personne).

## Gyo, Ren, Kick (13 déc.)
- Gyo actif à partir du niveau 15 : la luminosité du jeu passe à 100 % en fondu, puis revient à ta valeur quand le Gyo s'arrête (restaurée aussi à la déconnexion). Ligne ajoutée dans la fiche du Gyo.
- Ren : le léger assombrissement du décor qui accompagnait le Ren est supprimé ; quand le Ren s'arrête, l'enveloppe se résorbe en 1 s au lieu de disparaître d'un coup.
- Kick & Jajanken : pendant la montée, la cible perce ce qui est au-dessus d'elle (plafonds, toits, arbres) quand le monde est destructible ; sans destruction elle s'arrête toujours sous le plafond.
- [ ] Gyo ≥ 15 : écran en pleine luminosité dans une grotte, retour normal à la désactivation.
- [ ] Kick sous un plafond/toit : le trou est percé sur la hauteur de la montée.
- [ ] Fin de Ren : l'enveloppe dorée rétrécit en douceur.
- [ ] Activation du Ren : l'enveloppe dorée grandit en ~0,5 s (au lieu d'apparaître d'un coup), comme elle se résorbe à la fin.

## Kick & Jajanken : envol en arc (13 déc.)
- Montée exponentielle inversée : décollage très vif (un tiers de la hauteur dans les 10 premiers % du temps), puis ralentissement jusqu'au sommet.
- Trajectoire en arc : la cible est d'abord chassée jusqu'à ~1,6 bloc en arrière puis revient au-dessus du point de départ.
- Le corps est cambré (≈ 60°) au décollage puis se redresse en quelques dixièmes de seconde, avec un léger balancement.
- [ ] L'envol paraît naturel et plus beau (pas de montée linéaire), sans saut brutal au sommet quand la chute commence.

## Grottes inondées sous les îles (13 déc.)
Cause : les réglages de bruit du monde avaient `aquifers_enabled: false`. Sans nappes, tout vide creusé par les carvers de Minecraft sous le niveau de la mer (y 63) est rempli d'eau : sous l'île de la Baleine (relief bas), quasiment toutes les grottes l'étaient. Correction : aquifères activés (le niveau d'eau des nappes est réglé à « sec », donc les grottes sont vides ; l'océan lui-même ne change pas).
- [ ] Dans une zone **jamais explorée** (les chunks déjà générés gardent leurs grottes inondées), les grottes sous l'île de la Baleine sont sèches (air), y compris sous y 63 ; l'océan est inchangé.
- [ ] Pas de bord d'eau étrange à l'entrée des grottes qui débouchent sur la mer, ni de lave inattendue (la lave n'apparaît que sous y -54, comme avant).

## Kick & Jajanken : retours sur la vidéo (13 déc.)
- Caméra : en partant de la première personne, la vue glisse des yeux du joueur vers le premier plan au lieu de sauter (les passages par le menu pause ne dépendent pas du mod).
- Posture : garde de charge et frappe reprennent celles du Jajanken ultime (buste très penché et tourné, appui écrasé, épaule engagée, jambes plus écartées).
- Choc au sol : au contact du poing, couronne de poussière et débris du bloc sous le point d'impact (rien n'est détruit).
- Déjà en place (non modifié) : flash + image d'impact + micro-pause de 4 ticks au contact.
- [ ] La transition 1re → 3e personne au début est fluide ; le buste part vraiment vers l'avant ; le sol autour du coup se soulève (poussière + éclats).

## Kick & Jajanken : 2e retour vidéo (13 déc.)
- Cratère seulement à la réception : le gros cratère n'est creusé que si la cible touche réellement le sol à plus de 12 blocs de Gon ; en plein vol (vide, eau) : simple nuage de poussière. Quand elle enfonce une paroi, un arbre ou un toit en vol : éclats + son localisés à l'endroit du choc.
- Traînée (nuage / poussière / étincelles) sur toute la durée du vol, pas seulement les 20 premiers ticks.
- Pieds : le corps ne descend plus de plus de 0,08 bloc sur le modèle standard (il enfonçait les pieds dans le sol faute de genoux).
- Caméra de la montée : plus large et plus haute, pour garder l'horizon / le sol dans le champ avec la cible.
- Chiffre de dégâts : contour sombre, plus près de l'impact, plus gros au-delà de 200.
- [ ] Cratère seulement au sol ; pas de cratère en plein vol ; pieds posés pendant la charge ; chiffre lisible sur ciel clair.

## Kurapika / Pitou / Illumi : retour du 12 déc.
- **Chain Jail** : un mob retenu ne combat plus du tout (plus de cible, plus d'arc, plus de coup, plus de dash, ses flèches n'apparaissent pas). Un joueur retenu ne peut plus tirer ni frapper non plus (les techniques étaient déjà refusées).
- **Délai de libération des mobs** : 3 s à Volonté égale, +0,2 s par niveau d'avance de Kurapika (100 contre 90 = 5 s), de 1,5 s à 20 s. Les joueurs gardent le martelage de saut (inchangé).
- **Barre d'évasion visible de tous** : au-dessus de la cible (Chain Jail, aiguille d'Illumi, fils de Terpsichora, antenne de Shalnark sur un joueur), les autres joueurs voient la barre monter ; elle blanchit près de la libération.
- **Nom du contrôleur** (Gyo 30 ou En 20 dans l'En) : « Contrôlé Meruem (Pseudo/Illumi) » si le contrôleur est un joueur, « Contrôlé Meruem (Illumi) » si c'est une créature.
- **Marionnette de Pitou (Kite) qui n'aidait pas** : cause probable, l'organisation « tous ceux qui maîtrisent le Nen » la rendait amie de Gon (même organisation que son maître) ; l'adversaire du moment du maître (frappé, frappeur, ou qui le vise) n'est plus jamais épargné.
- [ ] Chain Jail sur un squelette : plus de flèches ni de dash ; Meruem 90 libéré en ~5 s par un niveau 100.
- [ ] À deux joueurs : l'un enchaîné / sous aiguille / sous Terpsichora, l'autre voit la barre au-dessus de lui.
- [ ] Avec Gyo 30 : le nom « Contrôlé … » s'affiche (les deux formats).
- [ ] Marionnette de Kite : elle attaque Gon quand tu le frappes ou qu'il te vise.

## Aura des entités à Nen (12 déc.)
- Règle : ceux qui possèdent le Nen voient l'aura des autres sans activer le Gyo ; sans Nen, on ne la voit pas.
- Les mobs à Nen (Meruem, Kite, tous les personnages) renvoient leurs données complètes toutes les 5 s aux joueurs proches, pour que leur aura s'affiche même si la synchro initiale a été ratée.
- [ ] Avec le Nen débloqué : Meruem, Kite, etc. ont une aura autour d'eux, sans Gyo (capture CI `99zzzzAu`).
- [ ] Sans le Nen : aucune aura visible sur les autres (ni joueurs ni mobs).
- [ ] Zetsu masque toujours l'aura ; l'In reste visible seulement avec le Gyo 25.

## Contrôle levé à la mort ou au changement de technique (12 déc.)
- Quand un contrôleur meurt, tout ce qu'il contrôlait est libéré sur-le-champ (aiguilles, Terpsichora, marionnettes, Voix noire, joueurs tenus). Avant, un mob dont le maître avait disparu du monde restait contrôlé pour toujours.
- Quand un joueur change de technique (touche de cycle ou choix dans le menu), tout ce qu'il contrôlait est aussi libéré. Les mobs qui contrôlent gardent leurs cibles, car ils changent seuls de technique en plein combat.
- [ ] Illumi : une aiguille plantée, puis changement de technique : la cible est libre. Pareil avec Terpsichora de Pitou.
- [ ] Tuer le contrôleur libère immédiatement la cible.

## Chain Jail / Chaîne du jugement (12 déc.)
- **Chaîne du jugement** : ne prend que sur un membre de la Brigade fantôme (joueur Troupe, ou mob d'un personnage de la Troupe). Ailleurs : message, rien n'est imposé, et le raccourci après Chain Jail ne s'ouvre pas.
- **Chain Jail** : plus aucune condition sur l'aura ni la vie de la cible au moment de la prise. Toute prise est d'abord normale (évasion en martelant / seul pour un mob). Si la cible ne s'est pas libérée au bout de 10 s, la chaîne devient une prison : Zetsu forcé, plus d'évasion possible, jusqu'à ce que Kurapika la relâche.
- **Zetsu forcé** : la cible emprisonnée ne génère plus aucune aura (la régénération est coupée).
- [ ] Prise sur un joueur qui reste immobile 10 s : message « une chaîne te lie… », la barre disparaît, sa jauge d'aura ne remonte plus.
- [ ] Chaîne du jugement sur un joueur hors Troupe : refusée ; sur un membre à 20 % de vie : prise.

## Retouches modèles — audit volume 6 (12 déc.) : 26 personnages
- **Cheveux simplifiés** (moins de petites plaques, mèches plus larges et hiérarchisées, dos plus léger pour montrer épaules/bras) : Machi (queue arrière fine, frange claire), Menchi (2 grandes pointes dominantes, grille plus fine), Morel (arrière plus étroit, 5 mèches dessus + 2 derrière les oreilles), Neon (mèches larges, dos allégé, nœud fin à deux boucles), Pakunoda, Palm (rideau étroit en 3 mèches inégales), Phinks (un peu plus de volume), Razor, Satotz (rouleaux latéraux réduits), Senritsu (blocs latéraux réduits, bouche plus discrète), Shaiapouf, Shalnark, Shizuku, Silva, Tonpa, Tsezguerra (cheveux plus courts, front dégagé), Uvogin (mèches plus larges), Wing, Zeno, Zushi (plus bas, pointes variées).
- **Meruem** : tête plus étroite, deux appendices effilés/courbés qui divergent du crâne, cape courte et grise (plus de grande zone violette), queue aux segments variés. **Neferpitou** : oreilles de chat triangulaires inclinées vers l'extérieur, fourrure crème et intérieur sombre (plus d'aspect doré), mèches moins nombreuses, queue plus fine. **Netero** : barbe plus fine en mèches convergentes, moustache/favoris séparés, nez et bouche lisibles, torse un peu plus épais. **Nobunaga** : queue épaisse à la base puis effilée, moustache distincte, ouverture du kimono, katana avec garde/embout, silhouette plus fine. **Pariston** : cheveux peignés (plus de boucles). **Youpi** : tête plus présente, appendices dorsaux organiques, rouge plus profond, biceps asymétriques.
- Captures : `99zzzv*` (3 vues par personnage, scénario rapide).
- Limites : retouches de proportion/corps (Phinks, Uvogin, Tsezguerra, Zeno, Shaiapouf ailes, Palm yeux) volontairement légères — à juger en jeu ; vues de dessus et expressions « froid » non captées par l'autopilote ; Youpi/Meruem à confirmer visuellement (formes organiques approximées en blocs).

## Guide de revue artistique v3 (12 déc.) — priorités « Haute » et quelques « Moyenne »
- **Armes de Kite** : Sceptre #1 (visage de clown aussi au dos), Faux #2 (lame plus large, croissant plus marqué), Arme mystère #7 (mini-clown à la place du « ? »), Bouclier #8 (moyeu à moitié moins saillant, clous sur le cerclage). Non faits : unification clown des #3, #5, #6, #9, #10, carabine #4.
- **Invocations** : Bombe de Genthru (écran noir à liseré rouge, corps plus arrondi), Pot-Clean (« 0 » par défaut sur la pancarte, queue en tire-bouchon), Soldat de fumée (visage lisse sans traits), Blinky (langue rose, tuyau en S). Non faits : Clown (collerette), Doctor Blythe (queue), Dragon de Zeno (museau/barbillons), Kannon.
- **Bêtes** : Mike nettement plus massif (poitrail, épaules, cou, mâchoire, pattes avant écartées). Non faits : Fourmi-Chimère, Kiriko, Foxbear.
- **Personnages** : Hisoka (pointes de chaussures soudées au soulier ; taille/épaules non retouchées), Franklin (mâchoire plus carrée, oreilles/lobes plus grands, brosse plus plate), Illumi (dessus moins épais), Gotoh et Chrollo (bord des cheveux peints adouci), Hanzo (ombrage du crâne). Non faits : Gon adulte (colonne capillaire), Kalluto, Ging, Meruem (cou), Zeno/Silva (mèches).
- Captures : `99zzzu*` (6 personnages). Les armes et invocations n'ont pas de capture automatique : à regarder dans la galerie (workflow manuel) ou en jeu.

## Guide de revue v3 — 2e passe (12 déc.)
- **Shaiapouf** : ailes à contour ondulé, paire basse plus écartée de la paire haute, 5 nervures. **Phinks, Silva, Tsezguerra** : épaules/torse élargis (Tsezguerra : tête réduite). **Clown de Crazy Slots** : collerette plus ample. **Dragon de Zeno** : museau plus fin, moustaches plus longues. **Fourmi-Chimère** : buste redressé. **Kiriko** : torse allongé, serres plus longues.
- À regarder en jeu (pas de capture automatique pour les invocations/bêtes). Toujours non faits : Doctor Blythe (queue), Kannon (lèvres), Foxbear, mini-clowns des armes #3/#5/#6/#9/#10, carabine #4, Gon adulte (colonne), Kalluto, Ging, Hisoka (taille/épaules), Meruem (cou).

## Guide de revue v3 — 3e passe (13 déc.)
- **Armes** : mini-visage de clown sur la garde de l'épée, la poignée de l'arc, la tête de frappe du marteau et près du viseur du bazooka. **Doctor Blythe** : cordon prolongé en zigzag. **Foxbear** : panache blanc plus volumineux. **Hisoka** : épaules un peu plus larges. **Uvogin** : torse plus large.
- Toujours non faits : carabine #4, Kannon (lèvres/lobes), Gon adulte (colonne), Kalluto, Ging, Meruem (cou), Hisoka (taille), visages volume 6 (mâchoires/sourcils), Youpi (plaques).

## Guide de revue v3 — 4e passe (13 déc.)
- **Ging** : pointes dans des directions plus variées (moins symétriques que Gon). **Kalluto** : dessus plus plat, volume arrière réduit. **Meruem** : transition casque/cou adoucie à l'arrière.
- Toujours non faits : carabine #4, Kannon (lèvres/lobes), Gon adulte (colonne), Hisoka (taille), visages volume 6, Youpi (plaques).

## Guide de revue v3 — 5e passe (13 déc.)
- **Carabine #4** : canon plus long et fin, frein de bouche plus marqué, fût affiné. **Kannon** : lèvres sculptées, lobes plus étirés. **Phinks, Uvogin, Razor** : mâchoire plus ferme et arcade marquée (volumes ajoutés sur la tête). **Youpi** : pectoraux inclinés (moins « plaque »).
- Toujours non faits : Gon adulte (colonne), Hisoka (taille), reste des visages du volume 6 (Wing lunettes, Senritsu yeux, Satotz, Tonpa, Zushi), Youpi (armure des jambes/bras).

## Guide de revue v3 — 6e passe
- **Hisoka** : taille et ceinture plus fines. **Wing** : lunettes plus petites.

## Guide de revue v3 — 7e passe
- **Senritsu** : yeux plus ronds (coins coupés, moins carrés). **Satotz** : tête plus étroite et plus haute (visage plus fin).

## Guide de revue v3 — 8e passe
- **Youpi** : pointes osseuses aux genoux et crêtes de cuisse, de taille différente à gauche/droite (jambes non identiques).

## Guide de revue v3 — 9e passe
- **Zushi** : yeux ovales, nez marqué, bouche plus large. **Tonpa** : nez plus petit.

## Guide de revue v3 — 10e passe (retouches mineures)
- **Clown** : la tige du pompon est maintenant un ressort (spires décalées rose/or).
- Non faits (rien à modifier proprement) : transitions Chrollo/Gotoh (déjà adoucies), translucidité du Dragon (pas de mécanisme d'alpha dans le générateur), extras Knuckle/Pot-Clean.

## Changer de Hatsu libère tout ce qu'on contrôle
- Changer de Hatsu (choix, `/hxh kit`, retrait) ou perdre sa capacité de contrôle met fin à tout contrôle exercé (aiguilles, Terpsichora, marionnettes, Voix noire, joueurs tenus) ; rien n'est transféré à quelqu'un d'autre. Les marionnettes ressuscitées de Pitou sont défaites (elles se dissolvent).
- **CI** GameTest `changingHatsuReleasesControlledAndDissolvesPuppets`.
- **À tester** : Pitou lève une marionnette, passe en kit Gon (`/hxh kit gon`) → la marionnette se dissout ; Illumi/Shalnark : les cibles sont libérées.

## Jajanken Pierre (ancienne version, classique et ultime) : nouvelle aura
- Plus de grand cercle, de tirets ni d'anneaux : cœur blanc-jaune bosselé, flammes jaunes/orangées toutes différentes qui se tordent, fragments qui se détachent, particules qui convergent, 2-3 rubans d'aura en arcs ouverts.
- Concentration (l'aura apparaît), compression (cœur plus blanc, rubans plus rapides, contraction brutale juste avant le départ), libération (éclair court + pointes projetées au lancer).
- Le projectile reprend le même langage (cœur blanc-jaune, enveloppe irrégulière, flammes et traînée qui s'estompent, particules). Les autres boules (Silva, Razor…) gardent l'ancien rendu.
- À vérifier en jeu : lisibilité en vue subjective (le bras/poing reste visible), taille de l'ultime, rendu sur ciel clair en 3e personne.

## Aura sauvage supprimée
- Plus d'« aura sauvage » (flammes au repos) : ni pour les mobs, ni pour les personnages (Hisoka, Illumi, Meruem…), ni dans les presets (`"aura"`), ni via `/hunter aura calm|wild` (commande retirée).
- Au repos et au Ten, tout le monde a l'aura calme (vapeur). Les flammes restent réservées au Ren, au Ken et aux techniques.

## Coup de pied : destruction de blocs
- Un coup de pied qui ne touche personne ne casse plus aucun bloc, même collé à un mur. Seule une cible projetée détruit des blocs sur sa route.
- La zone de destruction suit une ligne droite fixe : la direction visée au moment du coup. La gravité ne la courbe pas ; la cible qui retombe ne creuse plus le sol sous sa trajectoire initiale.
- Cible collée à un mur : le tunnel part maintenant de la ligne visée (avant, la collision annulait la vitesse dès le premier tick et le tunnel ne se faisait pas). Visée vers le bas : seuil de « tunnel » passé de -0,35 à -0,6 (regard plus incliné).
- À vérifier en jeu : kick dans le vide près d'un bloc (rien ne casse), kick d'un mob collé à un mur (il le traverse), kick de loin (inchangé), mob qui retombe (pas de trou en dessous).

## Frappe chargée : immobile, cône de destruction, onde de choc frontale
- Pendant que tu maintiens la frappe chargée, impossible de bouger ou de sauter ; tout revient au relâchement.
- Frappe chargée parfaite (Force ≥ 75 %) : la destruction des blocs est un cône qui part de la cible, commence après 1,5 bloc devant toi, s'élargit (1 → 5 blocs sur 10 blocs de portée), couvre le sol et ~3 blocs de haut, plus une destruction renforcée (rayon 2) à l'impact. Rien derrière toi ni sous tes pieds : tu ne tombes plus dans ton trou. Valeurs réglables : constantes `CONE_*` dans `combat/Impacts.java`.
- L'onde de choc est un disque vertical, face tournée vers la cible, qui avance dans la direction du coup (plus un anneau au sol). L'ancien anneau au sol reste pour les autres effets.
- Dégâts et projection inchangés.

## Kick vers le haut
- Une cible bloquée par un plafond ou un mur en montant est relancée le long de la ligne visée (pas seulement à l'horizontale) : elle perce les blocs au lieu de s'y arrêter. À vérifier en jeu avec un kick à ~30-50° vers le haut.

## Kick de base : petit plan de caméra
- Donne un kick (technique « basic_kick » ou appui court sur Frappe) : la caméra quitte tes yeux, passe de trois quarts avant, bas, sur ton corps pendant ~0,7 s (la jambe tendue la rapproche), puis revient en douceur à ta vue d'origine (1re ou 3e personne).
- Le kick lui-même ne change pas : ligne droite dans la visée, mêmes dégâts, même projection, même destruction.
- Le plan de caméra ne se lance que si le pied touche quelqu'un. Kick dans le vide = coup raté et mal timé : la jambe part, souffle de coup raté, la recharge est consommée, mais ni caméra, ni impact, ni bloc cassé (test CI `kickInTheVoidIsAMissAndStillCostsTheCooldown`, capture `KC5`).
- Le plan ne se déclenche que pour le joueur qui frappe (pas pour les mobs), pas pendant la cinématique Kick & Jajanken, et s'arrête si tu meurs ou te déconnectes.
- Un kick enchaîné pendant le plan ou pendant le retour reprend le plan sans à-coup.
- À vérifier en jeu : lisibilité de l'animation, caméra qui ne traverse pas les murs (kick dos au mur), confort en 1re personne.

## Kick : cible au contact et incapacité
- Mob collé devant toi (≈ 1 bloc) : le kick le touche même si tu regardes sa tête (ou ses pieds). Le coup part toujours dans la direction visée. Un mob dans ton dos n'est pas touché.
- La cible touchée est incapable de lancer une technique ou un coup de pied pendant ~0,6 s (`KICK_STUN_TICKS`) et perd sa cible d'IA : plus d'esquive possible sur l'instant du coup.
- Réglages dans `Combat` : `KICK_CONTACT_REACH`, `KICK_STUN_TICKS`.
- Limite : l'incapacité bloque les actions et l'IA de Nen, elle ne fige pas le déplacement physique du mob.

## Kick : dégâts de traversée (24 déc., nuit)
- Une cible projetée qui perce de la roche perd **0,75 PV par bloc de roche traversé** (en plus du choc d'entrée de 3 PV) : un tunnel de 10 blocs coûte ≈ 7,5 PV, un long tunnel peut tuer un mob de 20 PV. Constante `Impacts.TUNNEL_DAMAGE_PER_BLOCK`.
- Test CI : `tunnelCrossingHurtsTheTargetPerBlock`.
- À vérifier en jeu : un zombie kické à travers une cave ne doit plus ressortir presque intact ; ajuster 0,75 si c'est trop fort/faible.

## Kick : ignore une partie de la résistance au recul (25 déc.)
- Le coup de pied ignore 60 % de la résistance au recul de la cible (`Combat.KICK_RESIST_IGNORED`) : un Wither (ou tout mob à forte résistance) est bien plus poussé qu'avant, pour le kick fort (projection lointaine) comme le kick faible. La frappe chargée n'est pas modifiée.
- Test CI : `kickIgnoresPartOfKnockbackResistance`. À valider en jeu sur le Wither ; ajuster 0,6 selon le ressenti.

## Analyse du kit de Gon (25 déc.)
- [ ] Pierre au poing (nouvelle version) : en chargeant, les coups reçus font au plus ×1,4 (avant ×1,6) ; la cible la plus proche prend le plein dégât, les autres dans le poing la moitié ; une cible sur une marche (un bloc plus haut) est touchée. CI : `jajankenRockMainTargetTakesFullDamageAndOthersHalf`, `jajankenRockPunchToleratesAStepInHeight`.
- [ ] Papier (et Paume de Netero / charge de Phinks, même rendu) : un seul front d'onde translucide qui s'élargit + un écho pâle + 4 stries d'aura dans l'axe, plus de cinq anneaux épais. À valider à l'œil en jeu (captures `shot` de la séquence Papier).
- [ ] Texte de Papier : affinité 90 % (et non 80 %).
- [ ] Pierre au poing : pendant la charge on peut marcher très lentement (25 % de la vitesse), sans sprint ni saut (test `chargingJajankenRockSlowsButDoesNotFreeze`). À sentir en jeu : est-ce assez lent / trop lent ?
- [ ] Pierre au poing : l'aura s'enroule en hélice autour du poing et se resserre, plus d'anneaux concentriques (captures `99zzzzW1` à `W6`).
- [ ] Onde de choc : l'anneau au sol « shockwave » est désactivé partout (rien ne s'active plus sous ou à côté de la cible). Seule reste l'onde manga (disques blancs perpendiculaires au regard, hachures noires, éclats) sur le coup de pied et la frappe chargée, qui suit l'inclinaison du regard (captures `99zzzzSW1` à `SW8`).
- [ ] Menu des techniques : les 3 coups de base sont maintenant en tête (1, 2, 3), les techniques du personnage ensuite, le coup secret de famille en dernier. Une sélection enregistrée avant ce changement peut tomber sur une autre technique une fois.
- [ ] Onde manga refaite : 6 vrais disques blancs plantés dans le monde le long du regard (de plus en plus larges), hachures noires, éclats ; visibles par tous les joueurs ; plus de voile/dôme.

## Studio VFX (F8)
- [ ] Ouvrir le Studio : bibliothèque (Effets / Anims / Entités) à gauche, réglages du clip à droite, frise en bas avec les clips d'exemple (coup de pied, impact, onde manga) qui se lisent en boucle.
- [ ] Lecture ▶/⏸, ■, ⏮, boucle, vitesse ×0,05 à ×2, durée totale, clic ou glisser sur la règle pour aller à un instant (la scène suit : effets ET animation du joueur), ←/→ pour avancer d'un tick, Espace.
- [ ] Clic sur un élément de la bibliothèque = nouveau clip ; clic sur un clip = sélection, glisser = changer son début ; réglages (début, durée, taille, droite/haut/avant, lacet, tangage, couleur) avec « ‹ › » et « « » ».
- [ ] Entités : ajoutées à la frise, positionnées (droite/haut/avant, lacet) puis posées par « Poser ent. » (nécessite d'être opérateur, étiquette `hxh_studio`) ; « Effacer » les retire.
- [ ] Ancrer = fixe le repère des positions sur le joueur ; Sauver / Charger (`hxh_studio.txt`), Copier (presse-papiers), Masquer (H) pour voir la scène seule.
- [ ] Hatsu : lance la vraie technique sélectionnée pour comparer avec le clip.

## Têtes des bêtes en marche
- [ ] Renard-ours, fourmi-chimère, etc. : la tête suit le regard avec un décalage limité (±50°) mais ne tourne plus en boucle quand la bête marche ; l'animation d'attaque (tête) reste normale.

## Lot A (coup de pied sonore, touche de réinitialisation, Hatsu au choix)
- [ ] Coup de pied : un souffle d'air au départ du coup (même dans le vide) et un impact sourd quand il touche. Les sons sont des sons de base de Minecraft décrits dans `assets/hxh/sounds.json` : pour mettre les tiens, dépose le .ogg dans `assets/hxh/sounds/` et remplace l'entrée par `{ "name": "hxh:ton_fichier" }`.
- [ ] Touche N (réglable dans Contrôles → HxH) : ramène la sélection à la technique 1.
- [ ] Choix du Hatsu : on peut choisir n'importe quel personnage, quel que soit son type de Nen ; les personnages de son type sont marqués « ✔ recommandé », les autres préviennent d'une efficacité réduite. Les niveaux de Nen requis restent.

## Lot B (schéma des affinités)
- [ ] Carnet (O) → Hatsu : s'ouvre sur l'hexagone des affinités (Renforcement en haut, puis Émission, Manipulation, Spécialisation, Matérialisation, Transformation), ton type entouré d'or avec les pourcentages 100/80/60/40 %.
- [ ] Clic sur une pastille : liste des Hatsu de cette catégorie (bouton « Schéma » pour revenir). Bouton « Liste » en bas : l'ancienne page, tous les personnages.

## Lot C (Jajanken)
- [ ] Kit de Gon : Pierre, Ciseaux, Papier, puis leurs trois versions « sans retenue » (Pierre, Ciseaux, Papier), puis Kick & Jajanken. L'ancien Rock (boule) est supprimé : sa version sans retenue est devenue **Papier sans retenue**, sans charge minimale (lancable aussitôt).
- [ ] Tous les Jajanken démarrent pareil : la même voix (« Jajanken »), la même pose de garde et la même aura au poing ; seul le relâchement dévoile la technique (voix « Guu » / « Choki » / « Paa »). Les sons sont des placeholders de Minecraft : voir `assets/hxh/sounds.json` pour y mettre tes enregistrements (`jajanken_call`, `jajanken_rock`, `jajanken_scissors`, `jajanken_paper`).
- [ ] Papier : une courte garde (~0,6 s) avant la vague, pour garder le début commun.
- [ ] Ciseaux : on charge en garde, au relâchement Gon file droit devant (4 à 9 blocs) à travers les adversaires et les tranche tous, sans rien détruire.
- [ ] Ciseaux sans retenue : charge longue, fil de 10 à 18 blocs qui détruit tout sur son passage (entaille de 5 de large et 4 de haut).
- [ ] Animations : provisoires (réutilisent la garde et la frappe des Jajanken) : à retoucher avec tes éditeurs.
