# Retours d'Evan du 2 décembre : suivi

Légende : **Fait** (poussé, vérifié par la CI quand c'est écrit), **À faire** (chantier prévu), **À reproduire** (bug à observer en jeu avant de corriger), **Question** (j'ai besoin d'une précision).

## Monde et interface
| # | Demande | État |
|---|---|---|
| 1 | Cratères de lave sur les plages | Les lacs de lave de surface sont retirés depuis le 28 nov (`no_surface_lava_lakes.json`, test `noSurfaceLavaLakes`). **À reproduire** si tu en vois encore après la mise à jour : note les coordonnées. |
| 2 | Plages seulement sur les extrémités (morceaux de plage dans les forêts) | **Fait** : un creux n'est une plage que s'il y a de la mer à moins de 200 blocs (`HxHBiomeSource.nearSea`, test `beachOnlyNearSea`). |
| 3 | Waypoint du guide qui ne correspond pas à son emplacement réel | **Fait** : la position du Navigateur était écrite en dur avec les coordonnées d'avant le ×20 (4354, 4143). Elle est lue dans `whale_island_village.json` (ancre + position du PNJ) ; un monde déjà créé avec l'ancienne position recommence la pose du guide au démarrage. Test `examGuidePositionFollowsVillageData`. Les autres quêtes n'ont aucune coordonnée en dur (vérifié : seule `exemple_pecheur` a une position, c'est un exemple). |
| 4-5 | Minimap : le lieu à la place des coordonnées ; Greed Island région à part ; rien si pays inconnu | **Fait** : la minimap affiche le nom de la région (plus de coordonnées) ; Greed Island est la région `g` (« Île de Greed ») ; hors région connue, rien n'est affiché. |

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
| 6 | Coup de pied qui traverse les blocs : X/2 blocs en vol libre, puis X/4 blocs en détruisant | **À faire** : règle claire, à écrire dans le code du kick avec tests. |
| 9 | Le mob tombe et creuse très profond après un kick en l'air | **À reproduire** en CI (kick en l'air répété, puis mesure de la profondeur du cratère). |
| 10 | Chaînes de Kurapika qui ne disparaissent pas à la mort de l'ennemi (et 49-50 : chaîne qui reste en modèle) | **À faire**. |
| 15 | Creeper qui explose sous Peur : l'explosion propage la Peur | **À reproduire**. |
| 30 | Tête des Chimera Ants qui bouge partout à la marche | **À faire** (animation, à vérifier en jeu). |
| 32 | Vitesse de combat et vitesse hors combat pour les mobs rapides | **À faire**. |
| 34 | Jambes bizarres pendant l'animation de prière | **À vérifier en jeu** (capture CI possible). |

## Informations et interface de combat
| # | Demande | État |
|---|---|---|
| 20 | À partir d'un certain niveau de Gyo, voir les durées (réanimation de Terpsichora, fin de Godspeed…) | **À faire**. |
| 22 | À partir d'un certain niveau de Gyo, voir vie et armure des mobs custom | **À faire**. |

## Contrôle de joueurs (25-27) : gros chantier
Contrôle des joueurs par toutes les capacités qui contrôlent des mobs : règle de niveau inchangée (il faut être bien inférieur), QTE de résistance (barre, difficulté selon l'écart de niveau), y compris quand un mob contrôle un joueur (le mob prend son temps pour le tuer). Deux options d'implémentation : **(a)** QTE sur le joueur réel, qui est immobilisé ou dirigé ; **(b)** corps de remplacement (un mob « joueur » avec ses stats, le joueur ciblé en spectateur dans ce corps). **Question** : tu préfères (a) ou (b) ? (b) est plus fidèle à ce que tu décris mais plus lourd (synchro des stats, de l'inventaire, de la mort).

## Personnages
Killua (36-43) : bruit et éclairs à la recharge d'électricité ; techniques indisponibles en rouge (Electric Fist sans Godspeed) et pas de consommation d'électricité hors Godspeed ; Yoyo Strike en conjuration (yoyo de Nen) au lieu de la foudre ; contour bleu néon avec éclairs quand Godspeed est actif ; meilleurs effets d'électricité sur les coups. **À faire.**

Kurapika (45-62) : Chain Jail renommée **Grab Chain / Chain Jail** (prise tant que la cible a plus de 15 % d'aura, puis prison irréversible en Zetsu, activable/désactivable par Kurapika) ; distance max avec traction ; mode maintenu (déplacer la cible, la projeter avec inertie, impact et blocs détruits à l'atterrissage) ; QTE de martelage pour s'en libérer (force de la cible contre volonté du lanceur) avec nettoyage immédiat de la lenteur et de la faiblesse ; chaîne et effets invisibles si la cible n'a pas son Gyo ; Chain Throw en fouet de gauche à droite, alterné avec le tir droit, qui touche tout sur son passage ; Holy Chain soigne un mob ou un joueur en face ; Stealing Chain vole Hatsu et techniques de façon temporaire, seulement sous Yeux écarlates ; Judgment Chain demande d'être en Chain Jail d'abord. **À faire** (le nom : « Grab Chain / Chain Jail » me va, ou « Chaîne d'emprise »).

Pitou (67-78) : modèle de Terpsichora à refaire (noté dans `docs/modeles-a-refaire.md`) ; Terpsichora sur des mobs (durée infinie, 5 contrôles au maximum, le 6e retire le 1er) ; Terpsichora sur soi activable/désactivable (coût d'aura à l'activation et un peu de temps en temps) ; Doctor Blythe : modèle qui n'apparaît plus, ne marche plus sur les autres mobs, queue du joueur jusqu'à Doctor Blythe à remettre ; Pounce en saut de renard avec impact fort ; Puppeteering : modèle trop petit, fils qui n'arrivent pas, aura pour le distinguer de Terpsichora. **À faire**, Doctor Blythe d'abord (régression).

Illumi (80-82) : technique **Control Needle** (5 contrôles au maximum, durée infinie, joueurs compris). **À faire** (même base que Terpsichora sur mobs).

Leorio (85-87) : **Charged Remote Punch** (version chargée, vers le bas). **À faire.**

Netero (92-101) : modèle de la statue trop petit ; Pray and Strike plus rapide, statue absente si l'adversaire n'est pas assez rapide, animation de prière plus lisible ; Zero Hand en gros rayon déflagrateur scintillant de plusieurs secondes sans coût en plus ; Hyakushiki Kannon Première main : statue plus rapide, coup synchro (ou seulement la main qui sort d'un portail) ; 99e main : l'animation de la statue ne correspond pas, on doit la voir tenir le mob pendant 2,5 s. **À faire.**

Hisoka (103-114) : dégâts du passif affichés « -X » en rose, séparés des dégâts rouges ; Bungee Gum : deuxième clic sur un autre mob pour les rapprocher, sneak sur un bloc ou le sol pour attirer vers lui, QTE de martelage pour les joueurs ciblés, mode maintenu comme Chain Jail ; Projectile Return renvoie plus de choses (chaînes de Kurapika et tout petit projectile) et son rendu devient une masse d'aura entre les mains au lieu d'une boule clignotante. **À faire.**

Cheadle (119-123) : Protocole de quarantaine en vrais blocs indestructibles (murs, plafond et sol), blocs d'origine remis à la fin, activable puis désactivable en recliquant (recharge au moment de la désactivation) ; Outils chirurgicaux : lance les cartes d'Hisoka au lieu d'outils adaptés. **À faire.**
