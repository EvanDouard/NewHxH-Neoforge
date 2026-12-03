# Retours d'Evan du 2 décembre : suivi

Légende : **Fait** (poussé, vérifié par la CI quand c'est écrit), **À faire** (chantier prévu), **À reproduire** (bug à observer en jeu avant de corriger), **Question** (j'ai besoin d'une précision).

## Monde et interface
| # | Demande | État |
|---|---|---|
| 1 | Cratères de lave sur les plages | Les lacs de lave de surface sont retirés depuis le 28 nov (`no_surface_lava_lakes.json`, test `noSurfaceLavaLakes`). **À reproduire** si tu en vois encore après la mise à jour : note les coordonnées. |
| 2 | Plages seulement sur les extrémités (morceaux de plage dans les forêts) | **Fait** : un creux n'est une plage que s'il y a de la mer à moins de 200 blocs (`HxHBiomeSource.nearSea`, test `beachOnlyNearSea`). |
| 3 | Waypoint du guide qui ne correspond pas à son emplacement réel | **Fait** : la position du Navigateur était écrite en dur avec les coordonnées d'avant le ×20 (4354, 4143). Elle est lue dans `whale_island_village.json` (ancre + position du PNJ) ; un monde déjà créé avec l'ancienne position recommence la pose du guide au démarrage. Test `examGuidePositionFollowsVillageData`. Les autres quêtes n'ont aucune coordonnée en dur (vérifié : seule `exemple_pecheur` a une position, c'est un exemple). |
| 4-5 | Minimap : le lieu à la place des coordonnées ; Greed Island région à part ; rien si pays inconnu | **Fait** : la minimap affiche le nom de la région (plus de coordonnées) ; Greed Island est la région `g` (« Greed Island ») ; hors région connue, rien n'est affiché. |

## Retraits et réglages rapides
| # | Demande | État |
|---|---|---|
| 11 | Advancements tous visibles | **Fait** : racine accordée d'office et tous les succès deviennent ses enfants directs (vanilla cache un succès tant que son parent ou grand-parent n'est pas obtenu). `tools/gen_achievements.py` regénère. |
| 13 | Gamerule pour ne pas dépenser les ressources de personnage | **Fait** : `/gamerule hxhNoResourceCost true` (électricité, Prière, douleur : ni exigées ni dépensées par les techniques). `hxhNoAuraCost` existait déjà pour l'aura. |
| 18 | Ne plus afficher « Ging ne peut pas la copier » partout | **Fait** : seul « Ging peut la copier » reste, sur les techniques copiables. |
| 46 | Retirer le passif de Kurapika | **Fait** (kit sans passif). |
| 68 | Pitou n'a pas de genre (« her ») | **Fait** : description anglaise corrigée, docs aussi. À toi de me signaler un autre « elle/her » si tu en vois. |
| 90, 97 | Netero : retirer Prière rapide et Bodhisattva aux mille mains | **Fait** (techniques retirées du kit). |
| 111 | Hisoka : retirer Poing élastique | **Fait**. |
| 117 | Ging : désactiver « pointe le coffre le plus proche » | **Fait** (passif retiré du kit). |

## Bugs de combat
| # | Demande | État |
|---|---|---|
| 6 | Coup de pied qui traverse les blocs : un quart de la course restante au premier contact | **Fait** : course libre de 100 blocs, mur à 25 → 75 restants → 18,75 blocs traversés (`Impacts.tunnelLength`, testé). Ton premier exemple (mur à 50 → 25 blocs) donnerait 12,5 avec cette règle : à confirmer. |
| 9 | Le mob tombe et creuse très profond après un kick en l'air | **Corrigé (cause probable)** : après un cratère de sol la cible retombait dans sa cuvette et creusait encore à chaque chute ; il n'y a plus qu'un cratère de sol par projection. À confirmer en jeu. |
| 10 | Chaînes de Kurapika qui ne disparaissent pas à la mort de l'ennemi | **Fait** (la chaîne n'est plus dessinée quand sa cible est morte ou a disparu). Le reste du chantier Chain Jail est plus bas. |
| 15 | Creeper qui explose sous Peur : l'explosion propage la Peur | **Fait** : le creeper laisse un nuage persistant avec ses effets actifs ; la Peur en est retirée (test `fearDoesNotSpreadThroughCreeperCloud`). |
| 30 | Tête des Chimera Ants qui bouge partout à la marche | **À faire** (animation, à vérifier en jeu). |
| 32 | Vitesse de combat et vitesse hors combat pour les mobs rapides | **Fait** (hors combat un mob garde 35 % de son bonus de vitesse ; avec une cible ou frappé il le retrouve). |
| 34 | Jambes bizarres pendant l'animation de prière | **À vérifier en jeu** (capture CI possible). |

## Informations et interface de combat
| # | Demande | État |
|---|---|---|
| 20 | À partir d'un certain niveau de Gyo, voir les durées (réanimation de Terpsichora, fin de Godspeed…) | **Fait** : au Gyo 50, les deux effets actifs les plus longs d'une cible avec leur temps restant (m:ss) sous son niveau et sa vie. |
| 22 | À partir d'un certain niveau de Gyo, voir vie et armure des mobs custom | **Fait** (existait : Gyo 40 / En 30, vie et armure, même sans données Hunter). |

## Contrôle de joueurs (25-28)
Choix d'Evan : option (b), le joueur est spectateur de son propre corps et peut essayer de s'en échapper.
- **Fait** : `control/PlayerControl` (double `PlayerDoubleEntity` avec peau, armure, stats, Nen et kit du joueur ; évasion en martelant la touche de saut, difficulté selon l'écart de puissance ; barre d'évasion à l'écran ; la mort du double tue le joueur ; libération à la mort du contrôleur ou à la déconnexion).
- **Branché** : Voix noire de Shalnark, Aiguille de contrôle d'Illumi (5 cibles, durée infinie), Terpsichora de Pitou (sur mobs et joueurs, 5 cibles).
- **Fait** : un mob maître use le corps contrôlé (1 PV/s, le joueur meurt avec son corps). **À faire** : Puppeteering sur cibles vivantes ; vérifier en jeu que le double lance bien les techniques du joueur.

## Personnages
Killua (36-43) : bruit et éclairs à la recharge d'électricité ; techniques indisponibles en rouge (Electric Fist sans Godspeed) et pas de consommation d'électricité hors Godspeed ; Yoyo Strike en conjuration (yoyo de Nen) au lieu de la foudre ; contour bleu néon avec éclairs quand Godspeed est actif ; meilleurs effets d'électricité sur les coups. **Partiel** : fait = Poing électrique rouge et gratuit hors Godspeed, éclairs + tonnerre à la recharge, contour néon en Godspeed. Yoyo Strike est un yoyo de Nen (disque lumineux + fil, éclairs sur la cible touchée). Reste : meilleurs effets d'électricité sur les autres coups (à juger en jeu).

Kurapika (45-62) : Chain Jail renommée **Grab Chain / Chain Jail** (prise tant que la cible a plus de 15 % d'aura, puis prison irréversible en Zetsu, activable/désactivable par Kurapika) ; distance max avec traction ; mode maintenu (déplacer la cible, la projeter avec inertie, impact et blocs détruits à l'atterrissage) ; QTE de martelage pour s'en libérer (force de la cible contre volonté du lanceur) avec nettoyage immédiat de la lenteur et de la faiblesse ; chaîne et effets invisibles si la cible n'a pas son Gyo ; Chain Throw en fouet de gauche à droite, alterné avec le tir droit, qui touche tout sur son passage ; Holy Chain soigne un mob ou un joueur en face ; Stealing Chain vole Hatsu et techniques de façon temporaire, seulement sous Yeux écarlates ; Judgment Chain demande d'être en Chain Jail d'abord. **Partiel** : fait = Jugement exige Chain Jail en cours, Chaîne voleuse seulement sous Yeux écarlates. Holy Chain soigne la cible en face. Chain Throw : tir droit puis fouet gauche→droite en alternance, frappe tout sur son passage (testé). Chaînes visibles seulement avec le Gyo (ou pour celui qui les tient). Mode maintenu fait (accroupi : la cible est tenue devant Kurapika ; en se relevant elle est projetée, murs/sol défoncés). Vol temporaire fait (Chaîne voleuse : technique sélectionnée de la cible volée 60 s, bloquée chez elle). (le nom : « Grab Chain / Chain Jail » me va, ou « Chaîne d'emprise »).

Pitou (67-78) : modèle de Terpsichora à refaire (noté dans `docs/modeles-a-refaire.md`) ; Terpsichora sur des mobs et joueurs (durée infinie, 5 au maximum, le 6e retire le 1er) et sur soi à bascule (coût d'aura chaque seconde ; la recharge démarre à l'arrêt) : **fait** ;  Doctor Blythe : modèle qui n'apparaît plus, ne marche plus sur les autres mobs, queue du joueur jusqu'à Doctor Blythe à remettre ; Pounce en saut de renard avec impact fort : **fait** (arc haut, frappe à l'atterrissage, onde de choc) ; Puppeteering : modèle trop petit, fils qui n'arrivent pas, aura pour le distinguer de Terpsichora. Doctor Blythe : un joueur soigne maintenant aussi un mob pacifique (avant : seulement les alliés, sinon lui-même) ; la poupée opère bien (l'aura se vide en CI) mais je n'ai pas pu la voir sur une capture : **à vérifier en jeu** (modèle absent, queue du joueur). Puppeteering : marionnette de taille minimale 1 et aura d'éclairs (distincte de Terpsichora) **fait** ; fils qui n'arrivent pas à vérifier en jeu. **À faire** : modèle de Terpsichora.

Illumi (80-82) : technique **Control Needle** (5 contrôles au maximum, durée infinie, joueurs compris). **Fait** (`illumi_control_needle`, test `controlNeedleHoldsFiveTargetsAndFreesTheFirst`).

Leorio (85-87) : **Charged Remote Punch** (version chargée, vers le bas). **Fait** (Charged Remote Punch, testé).

Netero (92-101) : modèle de la statue trop petit ; Pray and Strike plus rapide, statue absente si l'adversaire n'est pas assez rapide, animation de prière plus lisible ; Zero Hand en gros rayon déflagrateur scintillant de plusieurs secondes sans coût en plus ; Hyakushiki Kannon Première main : statue plus rapide, coup synchro (ou seulement la main qui sort d'un portail) ; 99e main : l'animation de la statue ne correspond pas, on doit la voir tenir le mob pendant 2,5 s. **Fait** (statue agrandie, Main zéro soutenue 5 s, 99e main tenue 2,5 s, Première main synchro, Pray and Strike sans statue si cible lente).

Hisoka (103-114) : dégâts du passif affichés « -X » en rose, séparés des dégâts rouges ; Bungee Gum : deuxième clic sur un autre mob pour les rapprocher, sneak sur un bloc ou le sol pour attirer vers lui, QTE de martelage pour les joueurs ciblés, mode maintenu comme Chain Jail ; Projectile Return renvoie plus de choses (chaînes de Kurapika et tout petit projectile) et son rendu devient une masse d'aura entre les mains au lieu d'une boule clignotante. **Partiel** : fait = dégâts du Frisson en rose "-X" à part. Bungee Gum : 2e clic sur un autre mob (rapprochés), accroupi sur un bloc (cible attirée). QTE de martelage joueurs et mode maintenu faits (accroupi : porter, se relever : projeter). Projectile Return : masse d'aura tenue entre les mains (plus de boule qui clignote), flash seulement au rebond ; renvoie déjà tout petit projectile ; les chaînes de Kurapika (instantanées) n'ont rien à renvoyer.

Cheadle (119-123) : Protocole de quarantaine en vrais blocs indestructibles (murs, plafond et sol), blocs d'origine remis à la fin, activable puis désactivable en recliquant (recharge au moment de la désactivation) ; Outils chirurgicaux : lance les cartes d'Hisoka au lieu d'outils adaptés. **À faire.**

## Retours du 3 déc (nuit)
| Retour | Statut |
|---|---|
| Kick qui enfonce très profond, pas toujours pareil | **Fait** : visé vers le bas (pente > 20°), plus de tunnel (le contact est immédiat, la « course restante » donnait ~25 blocs) ; cratère au sol seulement. |
| Kurapika sur les mobs sans Nen débloqué | **Fait** : prison (irréversible) dès que le Nen n'est pas débloqué, comme sous 15 % d'aura. |
| Charged Remote Punch pas chargé | **Fait** : maintenir pour charger (2 s), relâcher pour frapper (40 % → 100 % de la force). |
| Clone du joueur contrôlé en mode peur | **Fait** : le corps d'un joueur contrôlé n'a jamais peur. |
| Impossible d'être recontrôlé (après reset, après libération) | **Fait** : cause = l'aiguille gardait la cible dans sa liste après libération et répondait « déjà contrôlée » sans rien faire. Test `controlNeedleWorksAgainAfterTheVictimFreedItself`. |
| Fils de Terpsichora qui disparaissent | **Fait** : ils durent jusqu'à la libération (capture CI à 15 s). |
| Doctor Blythe ne soigne pas un autre joueur | **Non reproduit** : test à deux joueurs vert (`doctorBlytheHealsAnotherPlayer`) ; à revérifier en jeu (conditions : distance, vie de la cible). |
| CI complète | **Fait** : `PlayerCastAuditTests` (128 techniques lancées par un joueur via la vraie touche), nouveaux GameTests, captures Terpsichora et Renvoi de projectile. |
