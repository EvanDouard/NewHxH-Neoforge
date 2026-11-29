# Hatsu et techniques

Document unique sur les techniques du mod : tout ce qui est **dans le jeu** (principes du Nen, coups de base,
familles et coups secrets, les personnages jouables avec leurs passifs, techniques et serments, serments communs,
Hatsu des mobs, combattants de la Tour Céleste), puis les **pistes pas encore codées**.

- La partie « Dans le jeu » est régénérée depuis le code : `python3 tools/docs/hatsu_doc.py` (noms et descriptions
  des fichiers de langue, coûts et recharges du code). Ne pas la modifier à la main.
- La partie « Pas encore dans le jeu » s'écrit à la main : Evan y dit ce qu'on fait ou non. Pour changer une
  technique qui existe, écrire la demande en partie 8 bis ou 9 (une modification dans les tableaux générés est
  écrasée à la régénération).
- Chaque tableau de techniques a trois colonnes de suivi :
  - **Catégorie** : sur quoi la technique repose (Nen pur, propriété, objet de Nen, contrôle, capacité spéciale,
    corps, arme, soutien). Ging ne copie que le Nen pur. Table : `src/main/resources/data/hxh/technique_categories.json`.
  - **Evan a vérifié** : à remplir à la main en jeu (`[x]`, ou une remarque). Cette colonne est gardée telle quelle
    quand la partie générée est régénérée.
  - **Claude a vérifié** : verdict de Claude d'après la capture CI de la technique (galerie `zg_…` du scénario) :
    elle part, elle fait ce qu'elle dit, et son rendu est propre et propre à elle. Fichier :
    `tools/docs/verifications-claude.json`.

Remplace les anciens `kits-personnages.md` (fiche de conception des 36 personnages, tous jouables aujourd'hui :
leurs descriptions à jour sont ci-dessous) et `propositions-techniques.md` (repris en partie 8).

# Dans le jeu

<!-- DEBUT-GENERE -->
*Généré depuis le code par `tools/docs/hatsu_doc.py` — 185 techniques enregistrées. Aura = coût d'aura au lancement, tel qu'affiché en jeu (×10 par rapport aux unités du code) ; recharge en secondes ; une technique ratée coûte quand même.*

## 1. Principes du Nen

Wing enseigne les bases (Ten → In → Ren → Hatsu). Le reste se débloque **tout seul** quand les maîtrises requises sont atteintes (onglet « Graphe du Nen » du carnet). In et Zetsu partagent la même maîtrise (le Zetsu est un palier de l'In), de même que Ten et Ken.

| Technique | Déblocage (réglages par défaut) | Ce qu'elle fait |
|---|---|---|
| **Ten** | enseigné par Wing | Garder son aura autour du corps : résistance de Nen contre chaque coup reçu. Au début, le tenir coûte beaucoup d'aura ; maîtrisé (niveau 5), il ne coûte plus rien. S'entraîne en le tenant. |
| **In** | enseigné par Wing | Cacher son aura. C'est la même maîtrise que le Zetsu. Au début, tenir l'In coûte beaucoup d'aura. S'entraîne en le tenant. |
| **Zetsu** | In 5 | Fermer les pores : plus de défense de Nen, mais l'aura se régénère bien plus vite. Même maîtrise que l'In. |
| **Ren** | enseigné par Wing | Faire gonfler l'aura : le plafond d'aura monte un moment et les coups font plus mal, mais l'aura se vide. S'entraîne en le tenant (donne aussi de la Volonté). |
| **Ken** | Ten 5 + Ren 3 | Aura de combat constante : bonne résistance et petit bonus de dégâts, mais coût soutenu. S'entraîne en le tenant (donne aussi de la Volonté). |
| **Gyo** | Ren 5 | Concentrer l'aura dans les yeux pour voir ce qui est caché. Plus la maîtrise monte, plus tu perces. |
| **Shu** | Ten 8 | Envelopper une arme ou un outil d'aura : plus de dégâts, minage plus rapide, usure réduite. |
| **En** | Ten 10 + Ren 8 | Étendre l'aura en bulle pour sentir ce qui s'y trouve. Le rayon grandit avec la maîtrise ; la forme se personnalise dès le niveau 50. |
| **Ko** | Ten 10 + In 10 + Ren 10 + Gyo 5 + Hatsu appris | Concentrer toute l'aura dans les poings : un coup dévastateur, mais le corps est découvert. Dure plus longtemps avec la maîtrise. |
| **Ryu** | Gyo 15 + Ko 10 + Ken 10 (lien Ken incertain) | Répartir l'aura entre attaque et défense. La maîtrise amplifie l'effet de la répartition. |
| **Hatsu** | enseigné par Wing (divination puis choix du personnage) | La technique propre à ton type de Nen. Son coût en aura baisse avec le niveau de Nen. |
| **Soin par le Nen** | quête de Netero | Convertit de l'aura en vie tant que la touche est maintenue. Plus le niveau monte, plus c'est rapide et économe. Monte en soignant des PV. |

## 2. Coups de base (sans Nen)

Disponibles dès le début, gratuits, à la fin de la liste des techniques. Type Physique : 100 % pour tout le monde. La recharge baisse avec l'Endurance.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Attaque basique** <br>*Basic attack* | Physique | Coup de base | 0 | 0,6 s | — | Un coup de poing, droit puis gauche. Sans Nen. L'Endurance réduit la recharge. | [ ] | à vérifier |
| **Coup de pied** <br>*Kick* | Physique | Coup de base | 0 | 1,5 s | — | Projette la cible selon ta Force. Sans Nen. L'Endurance réduit la recharge. | [ ] | à vérifier |
| **Frappe chargée** <br>*Charged strike* | Physique | Coup de base | 0 | 2 s | — | Maintiens la touche : la barre monte et redescend ; relâche dans le vert pour une frappe parfaite. L'Endurance réduit la recharge. | [ ] | à vérifier |

## 3. Familles (clans) et coups secrets

La famille est tirée à la création du personnage (poids ci-dessous). Chaque famille a ses bonus et un **coup secret** sans Nen, placé juste avant les coups de base : il se règle sur les stats, ne peut être ni copié par Ging ni volé par Chrollo. Le niveau de clan monte avec l'entraînement et les coups secrets (+30 XP par coup) et renforce les bonus.

| Famille | Tirage | Bonus | Coup secret |
|---|---|---|---|
| **Freecss** | poids 6 | Le sang de Ging et de Gon : Force, Vitesse et Vitalité s'entraînent 20 % plus vite. Coup secret : Instinct du chasseur. | Instinct du chasseur |
| **Kurta** | poids 8 | Clan aux yeux écarlates : sous 40 % de vie, les techniques gagnent 30 % de puissance ; la Volonté s'entraîne plus vite. Coup secret : Colère écarlate, qui dure plus longtemps avec le niveau de clan (15 s → 5 min). | Colère écarlate |
| **Sans famille** | poids 70 |  | — |
| **Paladiknight** | poids 8 | Famille de Leorio, tournée vers la médecine : Endurance et Vitalité s'entraînent plus vite. Coup secret : Premiers soins. | Premiers soins |
| **Zoldyck** | poids 8 | Famille d'assassins de la montagne Kukuro : immunisé au poison, la foudre ne fait que la moitié des dégâts, Vitesse et Endurance s'entraînent plus vite. Coup secret : Main-griffe. | Main-griffe |

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Instinct du chasseur** <br>*Hunter's Instinct* | Physique | Coup de base | 0 | 40 s | — | Coup secret des Freecss : l'odorat et l'ouïe de Gon. Toutes les créatures à 32 blocs sont repérées 12 s, à travers les murs, et tu gagnes Vitesse I. Sans Nen. | [ ] | à vérifier |
| **Colère écarlate** <br>*Scarlet Wrath* | Physique | Coup de base | 0 | 90 s | — | Coup secret des Kurta : tes yeux virent à l'écarlate. Ton Nen devient Spécialisation et toutes les catégories passent à 100 % d'efficacité. Dure 15 s au niveau de clan 0, jusqu'à 5 min au niveau 100 ; la recharge part après. Sans Nen. | [ ] | à vérifier |
| **Premiers soins** <br>*First Aid* | Physique | Coup de base | 0 | 45 s | — | Coup secret des Paladiknight : soigne l'allié devant toi (4 blocs) ou toi-même, 4 PV + un peu selon la Vitalité, et retire poison et faiblesse. Sans Nen. | [ ] | à vérifier |
| **Main-griffe** <br>*Claw Hand* | Physique | Coup de base | 0 | 15 s | — | Coup secret des Zoldyck : la main se raidit en griffe, tu fonds sur la cible (8 blocs) et la lacères. Dégâts selon la Force et la Vitesse, saignement 3 s. Sans Nen. | [ ] | à vérifier |

## 4. Personnages jouables (43)

Choisis une fois pour toutes au Hatsu, parmi les personnages de son type (pastilles de tri). Toutes les techniques marchent aussi pour un mob qui incarne le personnage (déclenchées par son IA). ★ = ultime (Nen 30 et plus) : jamais pour une copie portée par un mob de Minecraft.

### Premier lot (un par type, puis Netero et Hisoka)

#### Gon Freecss — Renforcement

*aura #F5D547, aura calme*  
Garçon de l'île de la Baleine, pur Renforcement. Son Jajanken décline la pierre-feuille-ciseaux.

- **Passif — Instinct sauvage** : +10 % de dégâts au corps à corps.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Jajanken : Pierre** <br>*Jajanken: Rock* | Renforcement | Nen pur | 100 | 8 s | — | Gon charge son aura dans le poing, immobile : une boule d'une demi-taille de joueur brille et change de couleur à chaque palier tant qu'on maintient la touche. Relâcher la lance tout droit : elle creuse sa route, emporte la cible et explose. Plus on charge, plus c'est destructeur. Le Ryu tourné vers l'attaque la rend plus grosse. | [ ] | ok : boule de Pierre orange qui grossit puis explose, propre |
| **Jajanken : Ciseaux** <br>*Jajanken: Scissors* | Transformation + Renforcement | Nen pur | 250 | 5 s | Nen 5 | L'aura prend la forme d'une lame qui file tout droit jusqu'à toucher un bloc ou un ennemi. | [ ] | ok : lame d'aura verte qui file, touche (-91) |
| **Jajanken : Papier** <br>*Jajanken: Paper* | Émission + Renforcement | Nen pur | 300 | 6 s | Nen 10 | Gon ouvre la main et libère son aura d'un coup : un cône d'émission qui frappe tout ce qui est devant lui et le projette loin (catégorie Émission : 80 % pour Gon). | [ ] | ok : cône d'émission rose, rendu distinct |
| **Jajanken : Pierre sans retenue** ★ <br>*Jajanken: Rock, all out* | Renforcement | Nen pur | 400 | 20 s | Nen 60 | Gon met tout dans le poing : la boule enfle jusqu'à deux fois sa taille, puis se recondense, minuscule et aveuglante. Ceux qui la regardent sont éblouis. Coûte deux fois plus d'aura, frappe bien plus fort et creuse un cratère énorme. | [ ] | ok : boule plus grosse et blanche, différente de Pierre |

#### Killua Zoldyck — Transformation

*aura #7FD3FF, aura calme*  
Héritier des Zoldyck : il transforme son aura en électricité.

- **Passif — Corps Zoldyck** : Immunisé à la foudre et au poison.
- **Passif — Aura électrique** : Jauge d'électricité : chaque technique en consomme (Foudre 15, Godspeed 40, yoyo 10, poing électrique 25) et chaque coup 2, pour +15 % de dégâts. Il faut se recharger au taser.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Foudre** <br>*Thunderbolt* | Transformation + Émission | Propriété | 100 + 15 electricity | 6 s | — | Décharge électrique qui paralyse presque complètement la cible. | [ ] | ok : éclairs bleus vers la cible, cible paralysée |
| **Godspeed** | Transformation + Manipulation | Propriété | 500 + 40 electricity | 30 s | Nen 10 | Son corps réagit par réflexe électrique : vitesse III pendant 10 s, et le monde autour de Killua se ralentit (50 blocs), sauf ceux qui sont en Godspeed ou dont la Vitesse est de 90 ou plus. | [ ] | ok : halo électrique autour de Killua |
| **Coup de yoyo** <br>*Yo-yo Strike* | Transformation | Propriété | 100 + 10 electricity | 3 s | — | Le yoyo file et frappe à 5 blocs. | [ ] | ok : éclair + anneau au sol sur la cible |
| **Poing électrique** <br>*Electric Fist* | Transformation | Propriété | 200 + 25 electricity | 7 s | — | Seulement en Godspeed : un coup chargé d'électricité qui paralyse presque l'ennemi 2 s. | [ ] | ok : impact électrique, dôme vert (sous Godspeed) |
| **Taser** | Transformation | Propriété | 0 | 10 s | — | Killua se décharge son taser dans le corps (2 PV) : la jauge d'électricité se remplit. | [ ] | attendu : refusé en galerie (jauge déjà pleine) ; à tester en jeu |

#### Kurapika — Matérialisation

*aura #9AD7FF, aura calme*  
Dernier survivant du clan Kurta : chaînes matérialisées.

- **Passif — Chaîne radiesthésique** : Les monstres à moins de 12 blocs brillent et se voient à travers les murs.
- **Serment — Chaîne-prison : la Brigade seulement** : Comme Kurapika : la Chaîne-prison ×3, mais seulement contre la Brigade Fantôme (joueurs de la Brigade, mobs avec le personnage d'un de ses membres). La lancer sur quelqu'un d'autre : le coup ne porte pas, le serment est rompu et tu meurs.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Prison de chaînes** <br>*Chain Jail* | Matérialisation + Manipulation | Objet de Nen | 450 | 20 s | Nen 5 | La chaîne immobilise la cible (lenteur VII) et l'affaiblit pendant 5 s. | [ ] | ok : chaîne + anneaux qui serrent, griffe en bout |
| **Chaîne sacrée** <br>*Holy Chain* | Matérialisation + Renforcement | Objet de Nen | 350 | 15 s | — | La chaîne du pouce soigne 8 PV. | [ ] | à revoir : la chaîne du pouce était trop petite à distance ; agrandie (maillons +40 %, croix plus grande), à recontrôler |
| **Lancer de chaîne** <br>*Chain Throw* | Matérialisation | Objet de Nen | 200 | 6 s | — | La chaîne file à 10 blocs et entrave la cible. | [ ] | ok : chaîne en fouet, impact sur la cible |
| **Chaîne voleuse** <br>*Stealing Chain* | Matérialisation | Objet de Nen | 400 | 30 s | Nen 20 | Aspire la moitié de l'aura de la cible (8 blocs) pour te la donner ; elle est affaiblie 5 s. | [ ] | ok : chaîne-seringue dans la poitrine, perles qui reviennent |
| **Chaîne du jugement** ★ <br>*Judgment Chain* | Matérialisation | Capacité spéciale | 600 | 60 s | Nen 40 | Sur une cible à 20 % de vie ou moins (8 blocs) : la chaîne se plante dans son cœur et lui impose une règle pendant 60 s. Si elle frappe ou lance une technique, la chaîne l'écrase et elle meurt. Sur une cible encore vaillante, la chaîne ne prend pas. | [ ] | ok : lame dans le cœur, contour sur la cible |

#### Neferpitou — Spécialisation

*aura #7A2E8C, aura sauvage (flammes même au repos)*  
Garde royal du roi des fourmis-chimères, spécialiste félin.

- **Passif — Agilité féline** : Aucun dégât de chute.
- **Passif — Garde royal** : Aura max +20 %, Vitesse +20 %, aura qui remonte de 1,5 par seconde en plus, En ×1,5, dégâts physiques −10 %. Nen post mortem : à sa première mort, Terpsichora reprend son corps (pleine vie, Force, Vitesse et Résistance, plus aucun Hatsu) ; il faut l'abattre une seconde fois.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Terpsichora** | Spécialisation + Manipulation | Contrôle | 600 | 30 s | Nen 10 | Le corps manipulé comme une marionnette : force II, vitesse II et saut II pendant 10 s. | [ ] | ok : marionnettiste violet au-dessus de Pitou, fils |
| **Doctor Blythe** | Spécialisation + Matérialisation | Objet de Nen | 200 | 20 s | — | La poupée-chirurgienne apparaît au-dessus du blessé devant toi (ou de toi-même) et le recoud : 16 PV en 4 s. Tu restes immobile pendant l'opération. | [ ] | à revoir : poupée trop petite ; agrandie (×1,7), à recontrôler |
| **Griffure** <br>*Claws* | Spécialisation | Corps | 150 | 3 s | — | Trois coups de griffe rapides qui font saigner. | [ ] | ok : arcs de griffe sur la cible |
| **Bond** <br>*Pounce* | Spécialisation | Corps | 200 | 7 s | — | Un bond éclair de 6 blocs vers l'avant qui frappe ce qu'il croise. | [ ] | à revoir : aucune traînée ; ajout de griffures derrière Pitou et du sol qui éclate à l'atterrissage, à recontrôler |
| **Marionnette** <br>*Puppeteering* | Spécialisation | Contrôle | 450 | 40 s | Nen 20 | Relève le dernier ennemi que Pitou vient de tuer (dans les 20 s) et le fait combattre pour lui pendant 30 s, suspendu à des fils d'aura. Il se défait quand le contrôle prend fin. Sans cadavre récent, rien ne se relève. | [ ] | attendu : refusé (aucun ennemi tué récemment) |

#### Illumi Zoldyck — Manipulation

*aura #4A3570, aura sauvage (flammes même au repos)*  
Aîné des Zoldyck : aiguilles qui manipulent les corps.

- **Passif — Entraînement Zoldyck** : Immunisé au poison.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Aiguille** <br>*Needle* | Manipulation | Contrôle | 250 | 5 s | — | Une aiguille qui dérègle le corps : lenteur III et nausée pendant 2 s. | [ ] | à revoir : aiguille trop fine à distance ; épaissie et allongée, à recontrôler |
| **Aiguille de métamorphose** <br>*Transformation Needle* | Manipulation + Transformation | Contrôle | 500 | 30 s | Nen 10 | Se plante des aiguilles pour remodeler son corps : résistance et force pendant 15 s. | [ ] | ok : couronne d'aiguilles et anneau violet |
| **Pluie d'aiguilles** <br>*Needle Barrage* | Manipulation | Contrôle | 350 | 12 s | — | Une salve d'aiguilles devant toi (16 blocs) qui ralentit. | [ ] | ok : salve d'aiguilles, cible au sol |

#### Leorio Paladiknight — Émission

*aura #F2A33A, aura calme*  
Futur médecin : il fait voyager ses coups de poing à distance.

- **Passif — Médecin** : Récupère 1 PV toutes les 5 secondes.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Coup à distance** <br>*Remote Punch* | Émission | Nen pur | 300 | 6 s | — | Le poing frappe le sol et ressort sous la cible, jusqu'à 12 blocs. | [ ] | ok : poing rose qui ressort sous la cible |
| **Onde de choc** <br>*Shockwave* | Émission | Nen pur | 400 | 10 s | Nen 5 | Frappe le sol : onde qui blesse et repousse tout autour. | [ ] | ok : le sol se soulève, onde |
| **Percussion interne** <br>*Inner Blow* | Émission | Nen pur | 200 | 6 s | — | Un coup qui donne la nausée et affaiblit. | [ ] | ok : impact rose sur la cible |
| **Détection par ultrasons** <br>*Ultrasound Detection* | Émission | Nen pur | 150 | 20 s | — | Révèle les êtres vivants dans 16 blocs (Lueur 6 s). | [ ] | ok : ondes roses au sol, cible révélée (contour) |

#### Isaac Netero — Renforcement

*aura #FFD966, aura calme*  
Président de l'Association, maître absolu du Renforcement. Sa force vient de la Prière.

- **Passif — Prière** : Une jauge de Prière propre à Netero. « Méditer » devient « Prière » : immobile, mains jointes, la jauge se remplit (pleine en 20 s). Chaque technique de Kannon en consomme une partie.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Bodhisattva aux mille mains** <br>*Hundred-Type Guanyin Bodhisattva* | Renforcement + Émission | Aura façonnée | 300 + 10 Prière | 10 s | Nen 10 | L'immense statue de Kannon surgit derrière Netero et frappe d'une paume géante tout ce qui est devant (12 blocs). Coûte 10 de Prière. | [ ] | ok : Kannon géant derrière Netero, rayon de la paume ; statue très grande à l'écran |
| **Hyakushiki Kannon : Première main** ★ <br>*Hyakushiki Kannon: First Hand* | Renforcement | Aura façonnée | 300 + 3 Prière | 4 s | Nen 30 | Une main géante de Kannon frappe instantanément la cible (10 blocs, 14 dégâts). Recharge courte. | [ ] | ok : impact doré instantané |
| **Hyakushiki Kannon : 99e main** ★ <br>*Hyakushiki Kannon: 99th Hand* | Renforcement | Aura façonnée | 400 + 50 Prière | 12 s | Nen 30 | Deux mains géantes se referment sur la cible (12 blocs) : 18 dégâts et cible immobilisée 2,5 s. | [ ] | ok : impact doré + anneau au sol |
| **Hyakushiki Kannon : Troisième main** ★ <br>*Hyakushiki Kannon: Third Hand* | Renforcement | Capacité spéciale | 200 | 20 s | Nen 30 | Les mains jointes, Netero rassemble sa prière : +50 de Prière d'un coup. | [ ] | ok : anneau de prière doré au sol |
| **Prière rapide** ★ <br>*Quick Prayer* | Renforcement | Capacité spéciale | 200 | 60 s | Nen 30 | Une prière éclair : +50 de Prière et toutes les autres techniques de Netero sont de nouveau prêtes. | [ ] | ok : halo doré autour de Netero |
| **Prière et attaque** ★ <br>*Pray and Strike* | Renforcement | Aura façonnée | 300 | 10 s | Nen 70 | La prière et la frappe en un seul geste, trop vite pour être vus : une main de Kannon frappe la cible devant Netero (12 blocs, 22 dégâts, gros recul). Contre une cible très rapide (Vitesse 90 ou plus), le temps se fige autour de Netero : tout ralentit, puis la statue frappe. | [ ] | ok : image d'impact puis frappe de Kannon |
| **Main zéro** ★ <br>*Zero Hand* | Renforcement + Émission | Aura façonnée | 600 + 100 Prière | 60 s | Nen 40 | Prière pleine : toute l'aura qui reste est dépensée. Un rayon d'aura pure jaillit de la statue (24 blocs) : de 15 à 60 dégâts selon l'aura dépensée, et il détruit les blocs sur son passage. | [ ] | ok : image d'impact puis Kannon qui frappe |

#### Hisoka Morow — Transformation

*aura #FF4FA3, aura sauvage (flammes même au repos)*  
Magicien imprévisible, amoureux des combats.

- **Passif — Frisson du combat** : Plus l'adversaire est robuste (vie max), plus tes coups font mal : +1 % par PV au-delà de 20, jusqu'à +30 %.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Bungee Gum** | Transformation | Propriété | 200 | 1,5 s | — | Colle une aura élastique sur la cible devant toi. Tant que le lien tient (10 s), elle est ramenée vers toi dès qu'elle s'éloigne. Relance la technique : l'élastique se contracte d'un coup et la projette contre toi. | [ ] | ok : la gomme est invisible sans Gyo, comme dans l'anime (la caméra de la galerie n'a pas Gyo) ; seule l'aura rose d'Hisoka se voit |
| **Cartes renforcées** <br>*Reinforced cards* | Transformation + Émission | Arme | 100 | 1,5 s | — | Une carte à jouer renforcée par le Nen, lancée comme une lame. Elle tranche tout ce qu'elle touche. | [ ] | ok : arc de carte qui tranche |
| **Texture surprise** <br>*Texture Surprise* | Transformation | Propriété | 400 | 25 s | Nen 10 | Tu recouvres ton corps d'une fausse texture : tu disparais 8 s dans une gerbe de cartes, et les monstres te perdent de vue. | [ ] | ok : leurre rose (texture) à la place d'Hisoka |
| **Poing élastique** <br>*Elastic Fist* | Transformation | Propriété | 400 | 25 s | Nen 10 | Le poing part à 6 blocs au bout d'un fil de Bungee Gum et ramène l'ennemi vers toi. | [ ] | ok : poing élastique bleu-rose |
| **Piège élastique** <br>*Elastic Trap* | Transformation | Propriété | 400 | 25 s | Nen 10 | Un fil de Bungee Gum sur l'ennemi devant toi (10 blocs) : il est entravé 3 s et tiré vers toi. Sans cible, le fil reste tendu au sol 10 s et prend le premier ennemi qui passe. | [ ] | ok : piège en Bungee Gum, invisible sans Gyo (voulu) |
| **Renvoi de projectile** <br>*Projectile Return* | Transformation | Propriété | 400 | 25 s | Nen 10 | Un écran d'aura élastique devant toi pendant 3 s (Résistance I) : les projectiles qui arrivent sur toi repartent vers leur lanceur. Une boule de Jajanken est trop puissante pour être renvoyée. | [ ] | ok : bouclier de renvoi devant Hisoka |

### Association Hunter et examinateurs

#### Pariston Hill — Spécialisation

*aura #FF9FC8, aura calme*  
Vice-président de l'Association, manipulateur souriant.

- **Passif — Charisme** : Un monstre qui te prend pour cible a une chance sur trois de t'oublier (toutes les 3 s). Un débiteur (Dette d'amour) se blesse de la moitié des coups qu'il te porte.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Dette d'amour** <br>*Love Debt* | Spécialisation | Capacité spéciale | 250 | 15 s | — | Marque une cible (10 blocs) pendant 10 s : la moitié des coups qu'elle te porte lui revient. Un cœur rose la désigne. | [ ] | ok : petit cœur sur la cible, discret |

#### Ging Freecss — Émission

*aura #E4E4E4, aura calme*  
Le père de Gon, Hunter de légende et archéologue.

- **Passif — Archéologue** : Imite les techniques de Nen pur qu'il a reçues (Jajanken, ondes, boules d'aura ; ni propriété, ni objet, ni règle propre, ni ultime) avec « Copie », à 80 % de leur puissance. Toutes les 10 s, indique aussi le coffre le plus proche (24 blocs).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Copie** <br>*Copy* | Émission + Spécialisation | Capacité spéciale | 200 | 10 s | Nen 20 | Garde pour de bon la dernière technique de Nen pur que Ging a reçue (Jajanken, ondes, boules d'aura… ni propriété, ni objet, ni règle propre, ni ultime) : elle entre dans sa liste, à 80 % de sa puissance. 2 copies au début, jusqu'à 8. Le menu des techniques (K) les retire (liste noire) ou les reprend. | [ ] | attendu : refusé (rien à copier en galerie) |

#### Cheadle Yorkshire — Manipulation

*aura #9BC4FF, aura calme*  
Secrétaire puis présidente de l'Association.

- **Passif — Secrétaire** : Recharges des techniques −10 %.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Protocole de quarantaine** ★ <br>*Quarantine Protocol* | Manipulation | Capacité spéciale | 600 | 45 s | Nen 30 | Cheadle s'enferme 15 s avec l'ennemi devant elle (10 blocs) dans un cube de Nen de 4 blocs de rayon. Personne n'en sort, la cible ne peut pas se téléporter, et Cheadle y gagne Force I et Résistance I. | [ ] | ok : bulles de quarantaine ; elles restent longtemps et encombrent les captures suivantes |
| **Soins renforcés** <br>*Enhanced Care* | Manipulation | Soutien | 300 | 20 s | Nen 15 | Cheadle se soigne (8 PV) et reprend un peu d'aura (15). | [ ] | ok : lueur verte de soin |
| **Instruments chirurgicaux** <br>*Surgical Tools* | Manipulation | Objet de Nen | 150 | 6 s | Nen 5 | Cheadle lance un outil de chirurgie en Nen, qui file tout droit et tranche le premier ennemi touché. | [ ] | ok : outils qui tranchent |

#### Botobai Gigante — Renforcement

*aura #B8B8B8, aura calme*  
Membre du Zodiaque, vétéran imposant.

- **Passif — Vétéran** : Résiste au recul ; tant que ses PV sont hauts (70 % ou plus), bonus de résistance et de puissance.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Pression** <br>*Pressure* | Renforcement | Nen pur | 300 | 12 s | — | Une onde de 6 blocs écrase les ennemis : lenteur et faiblesse. | [ ] | ok : onde au sol, pression |

#### Biscuit Krueger — Transformation

*aura #FFB6E1, aura calme*  
Maîtresse du Shingen-ryu, experte en pierres précieuses.

- **Passif — Deux formes** : Biscuit alterne entre deux formes : la grande (2,5 blocs, très musclée) frappe ×1,5 mais est plus lente (Lenteur légère) et son aura s'use ; la petite (1,5 bloc) frappe ×0,8 mais son aura remonte plus vite. Elle enseigne les bases du Nen : toutes les 30 s, ses alliés à 8 blocs gagnent un peu d'expérience de Nen.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Changer de forme** <br>*Switch Form* | Transformation | Corps | 0 | 2 s | — | Passe de la petite à la grande forme, ou l'inverse. | [ ] | ok : anneaux roses, changement de forme |
| **Cookie, la masseuse** <br>*Cookie, the Masseuse* | Transformation + Matérialisation | Objet de Nen | 300 | 20 s | — | Cookie soigne Biscuit et ses alliés à 3 blocs : régénération, un peu de satiété et un petit bonus de dégâts. | [ ] | ok : Cookie, anneau rose |
| **Gros coup de poing** <br>*Big Punch* | Transformation | Nen pur | 300 | 10 s | — | Un seul coup, énorme. | [ ] | ok : impact bleu |

#### Menchi — Transformation

*aura #FF8AA8, aura calme*  
Hunter gastronome, examinatrice de l'Examen Hunter.

- **Passif — Gastronome** : La nourriture te rassasie deux fois plus.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Repas de gourmet** <br>*Gourmet Meal* | Transformation | Soutien | 300 | 30 s | — | Un plat partagé avec les alliés à 6 blocs : soin, régénération, Force. | [ ] | ok : anneau doré au sol |

#### Bushidora Ambitious — Renforcement

*aura #8FBF6F, aura calme*  
Membre du Zodiaque, sabreur.

- **Passif — Bretteur** : +20 % de dégâts à l'épée.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Lame d'aura** <br>*Aura Blade* | Renforcement + Transformation | Aura façonnée | 250 | 6 s | — | La lame s'allonge et tranche en arc tout ce qui est devant (6 blocs). | [ ] | ok : lame d'aura |

#### Tsezguerra — Renforcement

*aura #E0A040, aura calme*  
Hunter chasseur de primes, chef d'équipe à Greed Island.

- **Passif — Meneur** : Les alliés à 8 blocs gagnent Force I. Saute en l'air : 1 saut de plus par tranche de 20 de Volonté (5 au plus).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Frappe chargée** <br>*Charged Strike* | Renforcement | Nen pur | 250 | 8 s | — | Un coup de poing très puissant au corps à corps. | [ ] | ok : impact + sol soulevé |
| **Défense instantanée** <br>*Instant Guard* | Renforcement | Soutien | 200 | 12 s | — | Résistance II pendant 3 s. | [ ] | ok : garde dorée |

### Famille Zoldyck

#### Silva Zoldyck — Émission

*aura #8E6CFF, aura calme*  
Chef de la famille d'assassins Zoldyck.

- **Passif — Corps d'assassin** : Immunisé à la foudre et au poison ; +25 % de dégâts au corps à corps sur une cible isolée (rien d'autre à 6 blocs d'elle).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Grande boule** <br>*Great Orb* | Émission + Transformation | Nen pur | 100 | 8 s | — | Silva forme en une seconde une grosse boule d'aura et la propulse : elle emporte la cible et explose, sans creuser le terrain. | [ ] | ok : grosse orbe violette |
| **Orbes explosifs** <br>*Explosive Orbs* | Émission + Transformation | Nen pur | 350 | 10 s | — | Trois sphères d'aura violettes, l'une après l'autre, vers la cible (16 blocs). | [ ] | ok : orbes, sol soulevé |
| **Frappe du patriarche** <br>*Patriarch's Strike* | Émission | Nen pur | 200 | 5 s | — | Un coup de poing sec et lourd. | [ ] | ok : impact rose |

#### Zeno Zoldyck — Émission

*aura #FFC34D, aura calme*  
Grand-père de Killua, assassin légendaire.

- **Passif — Corps d'assassin** : Immunisé à la foudre et au poison ; +25 % de dégâts au corps à corps sur une cible isolée (rien d'autre à 6 blocs d'elle).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Tête de dragon** <br>*Dragon Head* | Émission + Transformation | Aura façonnée | 300 | 8 s | — | Un dragon d'aura doré jaillit de la main (14 blocs) : il mord la cible, la repousse et la retient un instant (immobilisée environ 2 s). | [ ] | ok : tête de dragon au-dessus de la cible |
| **Plongée du dragon** ★ <br>*Dragon Dive* | Émission + Transformation | Aura façonnée | 600 | 30 s | Nen 30 | Le dragon se scinde en dizaines de petits dragons qui pleuvent autour du point visé. | [ ] | ok : dragons qui plongent, impact |
| **Aura Blast** | Émission | Nen pur | 300 | 13 s | — | Une explosion d'aura devant toi (7 blocs). | [ ] | ok : souffle + onde rose |
| **Lance du dragon** <br>*Dragon Lance* | Émission | Aura façonnée | 400 | 15 s | Nen 20 | Le dragon d'aura file vers la cible visée (24 blocs), la poursuit si elle bouge et la saisit dans ses mâchoires : 12 dégâts, tenue 3 s. | [ ] | ok : lance-dragon dorée |
| **Monture du dragon** ★ <br>*Dragon Rider* | Émission | Aura façonnée | 500 | 60 s | Nen 35 | Zeno chevauche un grand dragon d'aura : il vole, vite (Vitesse III), pendant 30 s, puis redescend en douceur. | [ ] | ok : dragon doré qui s'élève |

#### Kalluto Zoldyck — Manipulation

*aura #D9C9FF, aura calme*  
Le plus jeune Zoldyck, danse des papiers.

- **Passif — Corps d'assassin** : Immunisé à la foudre et au poison ; +25 % de dégâts au corps à corps sur une cible isolée (rien d'autre à 6 blocs d'elle).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Danse des papiers** <br>*Paper Dance* | Manipulation | Contrôle | 350 | 15 s | — | Un tourbillon de papiers coupants balaie l'avant pendant 2 s. | [ ] | ok : papiers qui tourbillonnent |
| **Éventail de papier** <br>*Razor Fan* | Manipulation | Contrôle | 200 | 6 s | — | Une gerbe de lames de papier devant toi (5 blocs) : affaiblit. | [ ] | ok : rafale de fumée/papier |

### Brigade Fantôme

#### Chrollo Lucilfer — Spécialisation

*aura #5B4B8A, aura calme*  
Chef de la Brigade fantôme.

- **Passif — Tête** : La tête de l'araignée : +5 % de dégâts par membre de la Brigade à 16 blocs (40 % au plus).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Chasseur de compétences** <br>*Skill Hunter* | Spécialisation + Matérialisation | Capacité spéciale | 300 | 10 s | Nen 20 | Livre vide : vole la dernière technique lancée par la cible (10 blocs). Page pleine : la lance une fois, puis la page s'efface. | [ ] | attendu : livre ouvert ; refusé faute de technique volée |

#### Feitan Portor — Transformation

*aura #FF4500, aura sauvage (flammes même au repos)*  
Membre de la Brigade, tortionnaire.

- **Passif — Douleur** : Chaque PV perdu remplit la jauge de Douleur ; elle redescend hors combat. Jusqu'à +50 % de dégâts quand elle est pleine.
- **Serment — Soleil levant : seulement blessé** : Comme Feitan : le Soleil levant ×1,8, mais il ne se déclenche que sous la moitié de ta vie (refusé sinon). Le serment ne se rompt pas.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Soleil levant** <br>*Rising Sun* | Transformation + Matérialisation | Propriété | 400 + 100 Douleur | 30 s | Nen 20 | Douleur pleine : un soleil de feu surgit au-dessus de Feitan et brûle tout à 8 blocs. Sa puissance dépend des dégâts reçus depuis le début du combat (de 8 à 48 au total). | [ ] | ok : soleil, cible enflammée |
| **Vague de chaleur** <br>*Heat Wave* | Transformation | Propriété | 200 | 10 s | — | Une onde brûlante (6 blocs) qui enflamme les ennemis. | [ ] | ok : onde de chaleur |
| **Éclat solaire** <br>*Solar Burst* | Transformation | Propriété | 300 | 15 s | Nen 15 | Une boule de feu explosive devant toi. | [ ] | ok : éclat solaire |
| **Pas fantôme** <br>*Phantom Step* | Transformation | Soutien | 200 | 12 s | — | Vitesse III et invisibilité pendant 3 s. | [ ] | ok : rémanence rose à l'ancienne place |

#### Nobunaga Hazama — Renforcement

*aura #E8E8FF, aura calme*  
Membre de la Brigade, samouraï.

- **Passif — En** : Un petit En permanent : les ennemis à 4 blocs brillent. Son En ne dépasse jamais 4 blocs : chaque bloc d'En au-delà donne +10 % de dégâts à son Iai.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Iai** | Renforcement | Arme | 250 | 7 s | — | Une coupe instantanée sur tout ce qui est dans ton En (4 blocs). | [ ] | ok : cercle blanc de iai |
| **Coupe instantanée** <br>*Quick Cut* | Renforcement | Arme | 150 | 3 s | — | Un coup de sabre sec et rapide devant toi. | [ ] | ok : arc de lame |
| **Posture du samouraï** <br>*Samurai Stance* | Renforcement | Soutien | 200 | 15 s | — | Concentré et immobile : Résistance et Force pendant 8 s. | [ ] | ok : cercle vert de garde |
| **Pas du sabreur** <br>*Swordsman's Step* | Renforcement | Soutien | 150 | 10 s | — | Une fente rapide : Vitesse III pendant 4 s. | [ ] | ok : pas de sabre, lueur |

#### Phinks Magcub — Renforcement

*aura #D9A441, aura sauvage (flammes même au repos)*  
Membre de la Brigade, bagarreur.

- **Passif — Bagarreur** : Chaque tour de bras accumulé ajoute +2,5 dégâts au prochain coup de poing. À mains nues : +15 % de dégâts. Résiste mieux au recul.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Ripper Cyclotron** | Renforcement | Capacité spéciale | 40 | 0,3 s | — | Un tour de bras de plus. Maximum : 1 tour par tranche de 10 niveaux de Nen (10 au plus). | [ ] | attendu : refusé (il faut tourner le bras d'abord) |
| **Coup de bélier** <br>*Ram* | Renforcement | Nen pur | 200 | 6 s | — | Un coup d'épaule qui projette et ralentit. | [ ] | ok : image d'impact, charge |

#### Uvogin — Renforcement

*aura #FF6A3D, aura sauvage (flammes même au repos)*  
Membre de la Brigade, force brute pure.

- **Passif — Corps d'acier** : Dégâts physiques reçus −25 %.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Big Bang Impact** | Renforcement | Nen pur | 300 | 20 s | Nen 20 | Uvogin charge son poing (maintenir jusqu'à 2 s) puis frappe le sol devant lui : plus la charge est pleine, plus le cratère est grand (1 à 6 blocs), plus il fait mal et projette loin. | [ ] | ok : cratère et impact énormes |
| **Charge** | Renforcement | Soutien | 250 | 14 s | — | Vitesse II et Force II pendant 5 s. | [ ] | ok : charge, sol labouré |

#### Franklin Bordeau — Émission

*aura #D0703A, aura calme*  
Membre de la Brigade, colosse.

- **Passif — Robuste** : Tous les dégâts reçus −15 %.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Double mitrailleuse** <br>*Double Machine Gun* | Émission | Nen pur | 400 | 15 s | — | Ses dix doigts tirent une rafale d'aura sur la cible (18 blocs). | [ ] | ok : rafale, cible criblée |
| **Tir concentré** <br>*Focused Shot* | Émission | Nen pur | 250 | 8 s | Nen 10 | Une seule balle d'aura, fine et lourde (24 blocs). | [ ] | à revoir : raté en galerie : visée trop basse (les persos visaient les pieds) ; visée corrigée, à recontrôler |
| **Tir perforant** <br>*Piercing Shot* | Émission | Nen pur | 350 | 12 s | Nen 20 | Un tir plus large qui traverse tout sur 16 blocs. | [ ] | ok : impact rouge |

#### Shalnark — Manipulation

*aura #7FE0C0, aura calme*  
Membre de la Brigade, manipulateur par antenne.

- **Passif — Technicien** : Un mob vaincu lâche parfois un objet de plus (une chance sur quatre).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Voix noire** <br>*Black Voice* | Manipulation | Contrôle | 350 | 20 s | Nen 10 | Une antenne plantée dans un mob (8 blocs) : pendant 30 s il attaque tes ennemis. Échoue si la cible a plus de 10 niveaux de Nen de plus que toi. | [ ] | à revoir : antenne trop discrète ; ajout de l'antenne plantée et d'une marque sur la cible, à recontrôler |
| **Pilote automatique** ★ <br>*Autopilot* | Manipulation | Contrôle | 450 | 45 s | Nen 30 | Il se contrôle lui-même : 15 s surpuissant, puis 10 s épuisé. | [ ] | ok : aura sur Shalnark |

#### Machi Komacine — Transformation

*aura #FF7FD0, aura calme*  
Membre de la Brigade, maîtresse des fils.

- **Passif — Suture** : Se soigne d'1 PV toutes les 4 s, et ses alliés à 3 blocs aussi.
- **Passif — Sens du fil** : Les ennemis pris dans ses fils (ralentis) à 16 blocs brillent. Un ennemi à 4 blocs lui donne des réflexes (Vitesse I).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Fils de Nen** <br>*Nen Threads* | Transformation + Manipulation | Propriété | 250 | 10 s | — | Des fils fins enserrent la cible (10 blocs) : très ralentie, ne peut plus sauter. | [ ] | ok : fils fins jusqu'à la cible |
| **Fil étrangleur** <br>*Strangling Thread* | Transformation | Propriété | 250 | 9 s | — | Un fil d'aura qui ralentit et affaiblit à 8 blocs. | [ ] | ok : fils qui étranglent |
| **Toile invisible** <br>*Invisible Web* | Transformation | Propriété | 300 | 16 s | — | Des fils tendus autour de toi (5 blocs) ralentissent fortement. | [ ] | ok : toile en arc au sol |

#### Shizuku Murasaki — Matérialisation

*aura #B6A8FF, aura calme*  
Membre de la Brigade, distraite.

- **Passif — Ménage** : Attire les objets au sol à 5 blocs.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Blinky** | Matérialisation | Objet de Nen | 300 | 12 s | — | L'aspirateur aspire devant toi : projectiles détruits, objets ramassés, ennemis attirés. | [ ] | ok : Blinky aspire (traits blancs) |

#### Pakunoda — Spécialisation

*aura #9F8FFF, aura calme*  
Membre de la Brigade, lit les souvenirs.

- **Passif — Liseuse de pensées** : Un coup au corps à corps révèle la vie, le Nen et l'aura de la cible.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Bombe de mémoire** <br>*Memory Bomb* | Spécialisation | Capacité spéciale | 300 | 12 s | — | Une balle d'aura (16 blocs) : la cible est désorientée, ralentie, aveuglée un instant. 6 balles se tirent sans recharge, puis la capacité se recharge (12 s) ; elle se recharge aussi après 60 s sans tirer. | [ ] | ok : impact de mémoire |

### York Shin et Greed Island

#### Neon Nostrade — Spécialisation

*aura #FFB0E0, aura calme*  
Fille de chef mafieux, voyante.

- **Passif — Divination** : Une petite chance en permanence (Chance I).

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Lovely Ghostwriter** | Spécialisation | Capacité spéciale | 200 | 30 s | — | Un poème annonce les dangers à 32 blocs (nombre, direction) et les fait briller 10 s. | [ ] | ok : aura blanche sur Neon, cible marquée |

#### Razor — Émission

*aura #FF7A3C, aura calme*  
Maître du jeu à Greed Island.

- **Passif — Maître du jeu** : +10 % de dégâts au corps à corps.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Balle d'aura** <br>*Aura Ball* | Émission | Nen pur | 250 | 7 s | — | Un ballon d'aura frappé très fort vers la cible (18 blocs), gros recul. | [ ] | à revoir : balle passée à côté (même souci de visée), à recontrôler |
| **Quatorze démons** ★ <br>*Fourteen Devils* | Émission + Matérialisation | Aura façonnée | 600 | 30 s | Nen 30 | Quatorze démons d'aura bombardent la zone autour du point visé. | [ ] | ok : démons numérotés |
| **Smash** | Émission | Nen pur | 300 | 8 s | — | Un coup écrasant qui ralentit l'ennemi. | [ ] | ok : smash, anneau rose |

#### Genthru (le Bombardier) — Matérialisation

*aura #FF5A2A, aura sauvage (flammes même au repos)*  
Le Bombardier de Greed Island.

- **Passif — Bombardier** : Dégâts d'explosion reçus −50 %.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Petite fleur** <br>*Little Flower* | Matérialisation | Capacité spéciale | 300 | 10 s | — | Il saisit la cible et lui explose au visage (sa main encaisse un peu). | [ ] | ok : explosion orange |
| **Compte à rebours** <br>*Countdown* | Matérialisation + Émission | Capacité spéciale | 400 | 30 s | Nen 20 | Pose une bombe sur la cible : le compte à rebours suit son rythme cardiaque (de 1 à 5 s, au hasard), puis elle explose, extrêmement puissante. Si la cible touche Genthru trois fois avant l'explosion (coups ou techniques), la bombe est désamorcée. | [ ] | ok : bombe qui explose sur la cible |

### Hunters de l'arc des Fourmis

#### Kite — Matérialisation

*aura #E6E6FA, aura calme*  
Disciple de Ging, Hunter des espèces.

- **Passif — Chasseur** : +15 % de dégâts contre les bêtes et les monstres.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Crazy Slot** <br>*Crazy Slots* | Matérialisation + Spécialisation | Objet de Nen | 350 | 12 s | — | La roulette tire une arme au hasard : faux, fusil, bâton ou clown. | [ ] | ok : onde rose de roulette |

#### Knov — Émission

*aura #7AA0D0, aura calme*  
Hunter stratège de l'équipe d'extermination.

- **Passif — Stratège** : Prévenu quand un monstre le prend pour cible. Au Gyo, il voit ses portes marquées.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Marquer une porte** <br>*Mark a Door* | Émission + Matérialisation | Objet de Nen | 100 | 2 s | — | Marque la porte visée (5 blocs). Nombre de marques : 1, plus 1 par tranche de 20 niveaux de Nen (6 au plus) ; la plus ancienne s'efface. | [ ] | ok : porte marquée |
| **Cache-cache** <br>*Hide and Seek* | Émission + Matérialisation | Objet de Nen | 300 | 10 s | Nen 10 | Un portail vers la pièce-refuge (abri, régénération). Dans le refuge : choisir par quelle porte marquée ressortir. | [ ] | attendu : non filmée (téléporte la caméra dans le refuge) |

#### Knuckle Bine — Matérialisation

*aura #F0E060, aura calme*  
Hunter au grand cœur, élève de Morel.

- **Passif — Hakoware** : Pot-Clean suit une cible à la fois : chaque coup de Knuckle lui prête la moitié des dégâts (12 → +6), intérêts composés +10 % toutes les 10 s. Les attaques de Nen du débiteur contre Knuckle remboursent la dette au lieu de le blesser. Dette = aura max de la cible : banqueroute, 20 s de Zetsu forcé, plus aucune protection contre le Nen.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Activer Pot-Clean** <br>*Activate Pot-Clean* | Matérialisation + Renforcement | Capacité spéciale | 150 | 3 s | — | Pot-Clean s'attache à la cible devant toi (10 blocs) ; une seule à la fois. | [ ] | ok : Pot-Clean apparaît au-dessus de la cible |
| **Annuler Pot-Clean** <br>*Cancel Pot-Clean* | Matérialisation | Capacité spéciale | 0 | 1 s | — | Pot-Clean se retire, la dette est effacée. | [ ] | attendu : refusé (aucun Pot-Clean actif) |
| **Toritaten** | Matérialisation | Nen pur | 200 | 7 s | — | Un coup de poing franc qui étourdit. | [ ] | ok : impact et anneau |

#### Morel Mackernasey — Manipulation

*aura #8A5AB0, aura calme*  
Hunter de l'équipe d'extermination, fumeur de pipe.

- **Passif — Fumée** : Touché, une chance sur cinq de disparaître 2 s dans un nuage. Maître de la fumée : quand ses constructions se dissipent, il récupère 30 % de l'aura investie. Capacité pulmonaire : respire sous l'eau.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Deep Purple** | Manipulation + Transformation | Contrôle | 450 | 20 s | Nen 20 | Des soldats de fumée assaillent l'avant : coups et aveuglement. | [ ] | ok : soldat de fumée |
| **Nuage aveuglant** <br>*Blinding Cloud* | Manipulation | Contrôle | 300 | 15 s | — | Un nuage de fumée (6 blocs) qui aveugle et ralentit. | [ ] | ok : nuage aveuglant (la caméra elle-même est aveuglée) |
| **Prison de fumée** ★ <br>*Smoky Jail* | Manipulation | Contrôle | 700 | 60 s | Nen 35 | Un dôme de fumée (5 blocs de rayon) se referme autour de la cible visée pendant 10 s : ce qui est dedans ne peut pas sortir, ce qui est dehors ne peut pas entrer. Morel et ses alliés passent. | [ ] | à revoir : caméra encore aveuglée par le nuage précédent, rendu non vérifiable |

#### Palm Siberia — Renforcement

*aura #6A3A7A, aura calme*  
Élève de Knov, voyante, devenue fourmi-chimère.

- **Passif — Wink Blue** : Suit jusqu'à 3 ennemis observés de l'œil droit (regardés 2 s, ou frappés) : ils brillent à distance. Un nouveau remplace le plus ancien.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Veuve noire** <br>*Black Widow* | Renforcement + Transformation | Corps | 500 | 30 s | Nen 20 | Armure noire, cheveux en lames : Force II, Résistance, vitesse pendant 20 s. | [ ] | à revoir : caméra encore aveuglée, rendu non vérifiable |

### Fourmis-Chimères

#### Meruem — Émission

*aura #6A2C91, aura sauvage (flammes même au repos)*  
Le roi des fourmis-chimères.

- **Passif — Roi** : Chaque ennemi vaincu le renforce (+0,5 % de dégâts, 25 % au plus). Corps du Roi : 1 PV / 2 s, physiques −15 %. Génie du combat : +5 % par coup déjà porté au même ennemi (20 % au plus). Synthèse d'aura : achever un utilisateur du Nen rend 25 % d'aura.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Rafale de rage** <br>*Rage Blast* | Émission + Renforcement | Nen pur | 400 | 15 s | — | Une onde d'aura sombre dévastatrice autour de lui (7 blocs). | [ ] | ok : onde violette |
| **Photon** ★ | Émission + Renforcement | Nen pur | 500 | 20 s | Nen 30 | Un rayon d'aura blanc concentré (20 blocs). | [ ] | ok : éclat blanc |
| **Frappe du Roi** <br>*King's Strike* | Émission | Nen pur | 200 | 5 s | — | Un coup de poing royal, lourd et précis. | [ ] | à revoir : cible introuvable sur la capture (gros gabarit de Meruem ?), à recontrôler |
| **Queue du Roi** <br>*King's Tail* | Émission | Corps | 250 | 8 s | — | Un coup de queue qui projette et ralentit l'ennemi. | [ ] | à revoir : même souci que King strike |
| **Accélération royale** <br>*Royal Acceleration* | Émission | Soutien | 300 | 15 s | — | Vitesse III et Force pendant 6 s. | [ ] | ok : traînée violette |
| **Pression royale** <br>*Royal Pressure* | Émission | Nen pur | 300 | 13 s | — | Une onde d'aura écrasante : ralentit et affaiblit tout autour (8 blocs). | [ ] | ok : onde de pression violette |
| **Métamorphose** ★ <br>*Metamorphosis* | Émission | Corps | 500 | 30 s | Nen 30 | Grâce aux capacités absorbées, des ailes poussent dans le dos du Roi : il vole à très grande vitesse pendant 30 s. | [ ] | ok : ailes et anneaux violets |
| **En du Roi** ★ <br>*King's En* | Émission | Nen pur | 600 | 45 s | Nen 35 | Le Roi déploie un En immense (48 blocs) pendant 30 s : tout être vivant qui y entre est repéré. S'il vient de lancer Photon, chacun est en plus marqué. | [ ] | ok : En royal, cible révélée |

#### Shaiapouf — Manipulation

*aura #C0A0FF, aura calme*  
Garde royal du roi, manipulateur.

- **Passif — Ailes** : Il vole librement avec ses ailes de papillon (pas en Zetsu). Aucun dégât de chute.
- **Passif — Esprit calculateur** : Un ennemi qu'il a observé (frappé ou frappeur) lui fait 15 % de dégâts en moins ensuite. Retient 8 ennemis.
- **Passif — Régénération cellulaire** : Pouf reconstitue son corps : 1 PV par seconde en combat, 2 hors combat, tant qu'il lui reste plus de 10 % de sa vie.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Message spirituel** <br>*Spiritual Message* | Manipulation | Contrôle | 300 | 15 s | — | Une poudre dorée à 8 blocs : les ennemis brillent, ralentis et désorientés. | [ ] | ok : onde dorée |
| **Belzébuth** <br>*Beelzebub* | Manipulation + Transformation | Corps | 450 | 30 s | Nen 20 | Il se divise en nuée : invisible et rapide 6 s, les mini-Pouf harcèlent les ennemis proches. | [ ] | ok : anneau vert de division |
| **Cocon de renaissance** ★ <br>*Rebirth Cocoon* | Manipulation | Corps | 700 | 90 s | Nen 30 | Enferme la cible à 3 blocs dans un cocon : immobile, protégée et régénérée 8 s (incubation). | [ ] | ok : fils de cocon |
| **Hypnose des écailles** <br>*Scale Hypnosis* | Manipulation | Contrôle | 400 | 25 s | Nen 15 | Les ennemis à 8 blocs, envoûtés par les écailles, sont désorientés, ralentis et affaiblis 6 s ; un mob oublie sa cible. Un utilisateur du Nen résiste selon sa Volonté (une chance sur deux à 50). | [ ] | ok : écailles roses en arc |
| **Reconstruction corporelle** <br>*Body Reconstruction* | Manipulation | Corps | 350 | 20 s | Nen 25 | Pouf réorganise ses cellules pour recoudre un allié blessé devant lui, ou lui-même : 10 PV et régénération 5 s. | [ ] | ok : lueur verte |
| **Nuée espionne** <br>*Spy Swarm* | Manipulation | Corps | 200 | 15 s | Nen 15 | De minuscules fragments de Pouf se dispersent : les ennemis à 40 blocs sont repérés (ils brillent) pendant 10 s. | [ ] | à revoir : seulement le contour sur la cible, pas de papillons visibles |
| **En du papillon** <br>*Butterfly En* | Manipulation | Nen pur | 350 | 30 s | Nen 20 | Pouf étend son aura : un En de 24 blocs tenu 30 s. Tout ennemi qui y entre est repéré. | [ ] | à revoir : trait blanc, pas de papillons |

#### Menthuthuyoupi — Transformation

*aura #FF3B3B, aura sauvage (flammes même au repos)*  
Garde royal du roi, monstre de puissance.

- **Passif — Vitalité** : +20 PV max. Corps monstrueux : dégâts physiques −15 %, explosions −50 %.
- **Passif — Colère grandissante** : Plus Youpi encaisse de dégâts, plus sa jauge de rage monte (elle retombe lentement). Dès 20/50/80 : poings +10/+25/+40 %. La Rafale de rage consomme la jauge : jusqu'à ×2 de puissance.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Métamorphose** <br>*Metamorphosis* | Transformation | Corps | 400 | 25 s | — | Bras en armes : Force II et Résistance pendant 15 s. | [ ] | ok : aura rouge, Youpi transformé |
| **Rafale de rage** <br>*Rage Blast* | Transformation + Émission | Nen pur | 450 | 20 s | Nen 20 | Une explosion de colère autour de lui (6 blocs). | [ ] | ok : onde de rage |
| **Poing colossal** <br>*Giant Fist* | Transformation | Corps | 250 | 7 s | — | Le bras enfle et écrase l'ennemi devant toi. | [ ] | ok : poing géant, impact bleu |
| **Lames organiques** <br>*Organic Blades* | Transformation | Corps | 200 | 5 s | — | Le bras devient lame : entaille et empoisonne. | [ ] | ok : arc de lame |
| **Ailes monstrueuses** <br>*Monstrous Wings* | Transformation | Corps | 250 | 15 s | — | Chute lente et Vitesse II pendant 8 s. | [ ] | ok : ailes |
| **Bras tentaculaires** <br>*Tentacle Arms* | Transformation | Corps | 250 | 8 s | Nen 10 | Quatre bras de plus poussent et fouettent tout autour de Youpi (5 blocs) : 9 dégâts à chacun. | [ ] | ok : tentacule en arc |
| **Pointes dorsales** <br>*Dorsal Spikes* | Transformation | Corps | 350 | 18 s | Nen 20 | Des pointes jaillissent de son dos dans toutes les directions (6 blocs) : 11 dégâts, recul et lenteur. | [ ] | ok : pics dorsaux, onde rouge |
| **Rage incarnée** ★ <br>*Rage Incarnate* | Transformation | Corps | 600 | 45 s | Nen 30 | Youpi prend sa forme de centaure monstrueux pendant 30 s : Vitesse II, Force III, Résistance. Ouvre la Faux du Roi et l'Explosion concentrée. | [ ] | ok : anneaux rouges de rage |
| **Faux du Roi** <br>*King's Scythe* | Transformation | Corps | 300 | 7 s | Nen 25 | Forme de Rage incarnée seulement : la faux balaie tout autour (6 blocs), 16 dégâts et gros recul. | [ ] | ok : faux en arc |
| **Explosion concentrée** ★ <br>*Focused Blast* | Transformation | Nen pur | 550 | 30 s | Nen 35 | Forme de Rage incarnée seulement : la rage part en rayon destructeur vers l'avant (30 blocs, 30 dégâts). | [ ] | ok : souffle concentré |

### Autres

#### Zushi — Manipulation

*aura #9FD4FF, aura calme*  
Élève de Wing à la Tour Céleste.

- **Passif — Assidu** : +25 % d'expérience à l'entraînement.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Poing de Ren** <br>*Ren Punch* | Manipulation | Nen pur | 150 | 4 s | — | Un coup renforcé par le Ren au corps à corps. | [ ] | ok : coup de Ren |

#### Senritsu — Émission

*aura #C9A6FF, aura calme*  
Musicienne, entend les battements de cœur.

- **Passif — Battement de cœur** : Elle entend les ennemis cachés (Zetsu, invisibles) à 20 blocs : ils brillent.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Mélodie** <br>*Melody* | Émission + Manipulation | Soutien | 350 | 20 s | — | Sa flûte soigne les alliés à 8 blocs, ralentit et affaiblit les ennemis. | [ ] | ok : notes de musique et onde |

#### Wing — Renforcement

*aura #9FD0FF, aura calme*  
Maître de Gon et Killua, Shingen-ryu.

- **Passif — Professeur** : Les alliés à 8 blocs gagnent un peu de Nen avec le temps.

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Shingen-ryû** <br>*Shingen-ryu* | Renforcement | Soutien | 250 | 15 s | — | 10 s en garde : coups reçus divisés par deux, chaque assaillant reçoit 4 dégâts. | [ ] | ok : halo blanc au sol |

## 5. Serments communs

Accessibles à tous dans l'écran des serments. Rompre un serment scelle le Hatsu. Les serments propres à un personnage sont dans sa fiche (Kurapika, Feitan).

| Serment | Effet |
|---|---|
| **Seulement contre les monstres** | Comme Kurapika et sa chaîne : tes techniques ne visent que des monstres. Puissance et stats ×1,5. Un coup sur un humain, un animal ou un PNJ ne porte pas. Peut se mettre en pause. |
| **Payer de sa vie** | Comme le Temps de l'Empereur : chaque technique coûte 2 PV en plus de l'aura. Puissance et stats ×1,4. Refusée sous 2 PV. |
| **Mains nues** | Aucune technique avec un objet en main principale. Puissance et stats ×1,25. Peut se mettre en pause. |
| **Combat loyal** | Jamais dans le dos : la cible doit te faire face. Puissance et stats ×1,3. Un coup dans le dos ne porte pas. Peut se mettre en pause. |
| **Une seule technique** | Tout sur une technique : celle sélectionnée au moment du serment. Puissance ×1,6 pour elle, les autres techniques de Hatsu sont refusées. |
| **Tout sacrifier** | Comme Gon face à Pitou : tout ×3 pendant 60 s (stats, aura, techniques, même au-delà des limites), puis tout ton Nen est scellé une dizaine de jours de jeu. |
| **Serment du personnage** | Un serment propre à ton personnage. |
| **Heure supplémentaire** | Tu travailles la nuit : tout ×1,3 la nuit (stats, aura, techniques), mais tout ×0,7 le jour. Sans cycle jour/nuit (Tour Céleste), c'est le jour. Ne peut pas être pris en même temps que « Service de jour ». |
| **Service de jour** | L'inverse d'« Heure supplémentaire » : tout ×1,3 le jour, mais tout ×0,7 la nuit. Les deux ne peuvent pas être pris ensemble. |

## 6. Hatsu des mobs

Un mob de Minecraft qui s'éveille au Nen sans incarner de personnage reçoit le Hatsu de son espèce. Jamais proposé au joueur. (Un mob qui reçoit une technique de personnage n'en a qu'une copie affaiblie, sans ultime.)

| Hatsu | Espèces | Type | Technique | Aura | Recharge | Ce qu'elle fait |
|---|---|---|---|---|---|---|
| **Squelette au Nen** | squelette, vagabond, embourbé | Émission | Flèches de Nen | 200 | 4,5 s | Trois flèches d'aura en éventail qui filent droit, sans retomber. |
| **Creeper au Nen** | creeper | Émission | Mines d'aura | 300 | 6 s | Quatre mines autour de la cible éclatent un instant plus tard ; le creeper, lui, n'explose plus. |
| **Zombie au Nen** | zombie, zombie momifié, noyé, zombie villageois | Matérialisation | Horde de Nen | 400 | 20 s | Deux zombies d'aura sortent du sol et attaquent ; ils se dissipent au bout de 15 s. |
| **Araignée au Nen** | araignée, araignée venimeuse | Manipulation | Toile d'aura | 200 | 7 s | Un fil d'aura colle la cible au sol : très ralentie, elle ne peut plus sauter. |
| **Enderman au Nen** | enderman | Spécialisation | Pas éclair | 250 | 6 s | Apparaît dans le dos de la cible et frappe. |
| **Cochon au Nen** | cochon, hoglin | Renforcement | Charge de sanglier | 150 | 5 s | Fonce sur la cible et la renverse. |
| **Vache au Nen** | vache, champimeuh, chèvre | Renforcement | Lait d'aura | 250 | 15 s | Soigne ses alliés autour de lui. |
| **Mouton au Nen** | mouton, lama | Matérialisation | Laine-bouclier | 200 | 15 s | Une laine d'aura protège ses alliés. |
| **Poule au Nen** | poule | Émission | Œufs explosifs | 150 | 6 s | Une volée d'œufs d'aura qui éclatent autour de la cible. |
| **Loup au Nen** | loup, renard, chat, ocelot | Renforcement | Croc d'aura | 150 | 4,5 s | Bond et morsure qui fait saigner. |
| **Slime au Nen** | slime, cube de magma, grenouille | Renforcement | Rebond écrasant | 200 | 6 s | Saute très haut et retombe en onde de choc. |
| **Sorcière au Nen** | sorcière, évocateur | Transformation | Potion de Nen | 250 | 8 s | Affaiblit et ralentit tout ce qui l'entoure. |
| **Golem au Nen** | golem de fer, ravageur | Renforcement | Séisme | 250 | 7 s | Frappe le sol : tout autour est projeté. |
| **Blaze au Nen** | blaze, ghast | Transformation | Pluie de feu | 300 | 8 s | Des boules de feu d'aura tombent autour de la cible. |
| **Gardien au Nen** | guardian, elder_guardian | Émission | Rayon du gardien | 200 | 6 s | Un rayon d'aura qui perce sur 14 blocs. |
| **Shulker au Nen** | shulker | Spécialisation | Projectile lévitant | 150 | 5 s | Un projectile qui soulève la cible dans les airs (12 blocs). |
| **Phantom au Nen** | phantom | Spécialisation | Piqué | 150 | 5 s | Un piqué en rase-mottes sur la cible (8 blocs). |
| **Abeille au Nen** | bee | Renforcement | Dard | 100 | 4 s | Un dard qui empoisonne. |
| **Pillard au Nen** | pillager | Émission | Salve du pillard | 300 | 10 s | Cinq carreaux d'aura en rafale (16 blocs). |
| **Piglin au Nen** | piglin, piglin_brute, zombified_piglin | Renforcement | Cupidité | 200 | 15 s | Force et Vitesse pendant 8 s. |
| **Vex au Nen** | vex | Spécialisation | Lame spectrale | 100 | 3 s | Un coup de lame spectrale rapide. |
| **Warden au Nen** | warden | Émission | Onde sonique | 400 | 15 s | Un rayon sonique qui traverse tout sur 20 blocs. |
| **Wither au Nen** | wither, wither_skeleton | Spécialisation | Dépérissement | 300 | 12 s | Une onde de mort (8 blocs) qui flétrit tout autour. |
| **Ender Dragon au Nen** | ender_dragon | Spécialisation | Souffle du dragon | 400 | 15 s | Un souffle violet (10 blocs) qui blesse et affaiblit. |
| **Tortue au Nen** | turtle | Renforcement | Carapace | 150 | 15 s | Résistance II mais plus lent, pendant 8 s. |
| **Dauphin au Nen** | dolphin | Transformation | Grâce du dauphin | 150 | 12 s | Vitesse III et grâce dans l'eau pendant 6 s. |
| **Panda au Nen** | panda | Renforcement | Roulade | 150 | 6 s | Une roulade qui bouscule la cible. |
| **Poulpe au Nen** | squid, glow_squid | Transformation | Nuage d'encre | 200 | 12 s | Un nuage d'encre (5 blocs) qui aveugle. |
| **Poisson d'argent au Nen** | silverfish, endermite | Renforcement | Frénésie | 100 | 10 s | Vitesse II et Force pendant 5 s. |
| **Chauve-souris au Nen** | bat | Émission | Cri strident | 150 | 10 s | Un cri (8 blocs) qui ralentit et étourdit. |

## 7. Combattants nommés de la Tour Céleste

Au-delà du 200e étage, selon l'étage du combat. Leurs Hatsu ne sont pas proposés au joueur.


**Gido** — Manipulation, étages 200–209

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Toupies tourbillon** <br>*Whirlwind Tops* | Manipulation | Contrôle | 250 | 6 s | — | Une nuée de toupies d'aura balaie tout autour (3,5 blocs) et repousse. | [ ] | à vérifier |
| **Danse de la tornade** <br>*Tornado Dance* | Manipulation | Contrôle | 300 | 20 s | — | Gido tourne sur sa jambe de bois : Résistance et Vitesse 6 s. | [ ] | à vérifier |

**Sadaso** — Émission, étages 210–219

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Main fantôme** <br>*Phantom Hand* | Émission | Nen pur | 250 | 7 s | — | Son bras gauche invisible agrippe la cible à 9 blocs et l'immobilise 3 s. | [ ] | à vérifier |

**Riehlvelt** — Transformation, étages 220–224

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Fouet électrique** <br>*Electric Whip* | Transformation | Propriété | 200 | 5 s | — | Fouet chargé d'électricité (7 blocs) : dégâts et lenteur. | [ ] | à vérifier |
| **Canon à air** <br>*Air Cannon* | Transformation + Émission | Propriété | 300 | 8 s | — | Air comprimé tiré depuis le fauteuil (14 blocs) : gros recul. | [ ] | à vérifier |

**Kastro** — Renforcement, étages 225–234

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Morsure du tigre** <br>*Tiger Bite* | Renforcement | Nen pur | 200 | 4,5 s | — | Mains en gueule de tigre, au corps à corps : très gros dégâts. | [ ] | à vérifier |
| **Double** | Renforcement | Nen pur | 400 | 25 s | — | Son double attire les coups pendant que le vrai Kastro disparaît : Invisibilité et Force 4 s. | [ ] | à vérifier |
- **Hisoka Morow** (étages 235–240) : son vrai kit de personnage (voir sa fiche).

## Techniques présentes dans le code mais rangées nulle part

| Technique | Type | Catégorie | Aura | Recharge | Niveau requis | Ce qu'elle fait | Evan a vérifié | Claude a vérifié |
|---|---|---|---|---|---|---|---|---|
| **Cœur du séisme** <br>*Heart of the Quake* | Renforcement | Nen pur | 400 | 12 s | — | Il frappe le sol : une onde circulaire (7 blocs) projette et ralentit les ennemis. | [ ] | à vérifier |
| **Poing à distance** <br>*Remote Punch* | Émission | Nen pur | 200 | 4 s | — | Un poing d'aura jaillit d'un portail à côté de la cible (10 blocs). | [ ] | à vérifier |
| **Règlement** <br>*Rules* | Manipulation | Contrôle | 350 | 25 s | Nen 10 | Zone de 8 blocs pendant 8 s : les ennemis sont ralentis et ne peuvent plus se téléporter. | [ ] | à vérifier |
| **Pièce lancée** <br>*Coin toss* | Émission | Nen pur | 150 | 3 s | — | Une pièce d'aura file à 16 blocs et perce. | [ ] | à vérifier |
| **Réflexes du majordome** <br>*Butler's reflexes* | Émission | Nen pur | 200 | 15 s | — | Vitesse et Hâte 6 s. | [ ] | à vérifier |
| **Coup de bâton** <br>*Staff strike* | Renforcement | Nen pur | 120 | 3 s | — | 4 blocs, gros recul. | [ ] | à vérifier |
| **Lame cachée** <br>*Hidden blade* | Transformation | Propriété | 120 | 2,5 s | — | Coupe rapide à 3,5 blocs, Faiblesse. | [ ] | à vérifier |
| **Art ninja** <br>*Ninja art* | Transformation | Propriété | 250 | 18 s | — | Invisibilité et Vitesse 4 s. | [ ] | à vérifier |
| **Marathon** | Renforcement | Nen pur | 200 | 20 s | — | Vitesse II et Saut 10 s. | [ ] | à vérifier |
| **Jus amical** <br>*Friendly juice* | Manipulation | Contrôle | 150 | 10 s | — | Boisson piégée : Nausée et Poison 6 s. | [ ] | à vérifier |
| **Vœu de Nanika** <br>*Nanika's wish* | Spécialisation | Capacité spéciale | 400 | 30 s | — | Régénération III et Absorption 6 s. | [ ] | à vérifier |
| **Rayon de Nanika** <br>*Nanika's beam* | Spécialisation | Capacité spéciale | 400 | 20 s | — | Trait d'énergie noire à 12 blocs. | [ ] | à vérifier |
<!-- FIN-GENERE -->

# Pas encore dans le jeu

## 8. Propositions de nouvelles techniques (19 nov) — à valider par Evan

Texte seulement, rien n'est codé. Pour chacune : nom, effet voulu, type de Nen. Avant de coder une proposition
acceptée, vérifier qu'elle ne fait pas doublon avec une technique déjà listée plus haut.
Les doublons éventuels avec les kits existants (docs/hatsu-et-techniques.md) seront vérifiés avant de coder celles qui sont acceptées.

### Gon (Renforcement)
1. **Jajanken : Pierre en rafale** — trois petites boules enchaînées sur 1 s, chacune à 40 % des dégâts : bonne contre plusieurs cibles, mauvaise contre un mur.
2. **Rage de Gon (adulte)** — transformation courte (8 s) : Force et Vitesse ×2, aura rouge sombre, ne peut plus se soigner ; épuisement ensuite (Lenteur 10 s).
3. **Ren du chasseur** — passif : après 5 s sans être touché, le prochain coup de poing fait +25 % de dégâts.

### Killua (Transmutation)
1. **Foudre fatale (Narukami)** — coup électrique à courte portée : étourdit 1,5 s la cible touchée, consomme 40 d'aura.
2. **Godspeed enchaîné** — après un Godspeed réussi, la recharge est coupée de moitié si la cible est touchée dans la seconde.
3. **Yo-yo d'aura** — lance un yo-yo qui revient : dégâts à l'aller et au retour, ricoche une fois sur un mur.

### Kurapika (Matérialisation)
1. **Chaîne du jugement scellante** — la cible est marquée : elle ne peut plus utiliser son Hatsu pendant 10 s ; si Kurapika est touché pendant ce temps, la marque tombe.
2. **Chaîne de l'index : détection** — la chaîne pend, puis s'oriente vers l'ennemi de Nen le plus proche dans 40 blocs.
3. **Empereur du Temps (yeux écarlates)** — les 6 types à 100 % pendant 20 s, puis perte de vie progressive (déjà en partie couvert par la Colère écarlate : à fusionner ?).

### Leorio (Émission)
1. **Poing à distance : tir chargé** — maintenir pour charger un poing d'aura (jusqu'à 3 s) : portée et dégâts croissants.
2. **Sérum d'urgence** — projette un soin sur un allié visé (portée 12 blocs) au lieu de soi.
3. **Diagnostic** — révèle PV et type de Nen de la cible visée pendant 20 s.

### Hisoka (Transformation)
1. **Bungee Gum : trampoline** — pose un fil collant au sol ; qui y marche est projeté en l'air.
2. **Texture Surprise : leurre** — invisible 3 s, laisse un faux Hisoka qui attire les mobs.
3. **Cartes tranchantes en éventail** — gerbe de 5 cartes en cône (6 blocs).

### Chrollo (Spécialisation)
1. **Skill Hunter : copie temporaire** — vole un Hatsu à la cible touchée pendant 60 s, à 60 % de puissance ; la cible l'a toujours.
2. **Livre ouvert** — le livre flotte autour de lui et bloque le premier coup reçu toutes les 10 s.

### Netero (Renforcement)
1. **Souffle de Kannon** — onde sacrée devant lui : repousse tout le monde et soigne un peu les alliés (consomme de la Prière).
2. **Paumes de feu mille fois** — enchaînement de 12 frappes en 2 s sur une même cible (consomme de la Prière).

### Meruem (Émission)
1. **Bouclier de membrane** — enveloppe d'aura absorbant 20 PV pendant 6 s ; une seule à la fois.
2. **Cri royal** — onde de peur : étourdit et fait fuir les mobs à 8 blocs.

### Feitan (Transformation)
1. **Pain Packer : cage** — cercle de flammes noires qui retient une cible 3 s (elle peut le briser en frappant).
2. **Rising Sun : double** — deux soleils au lieu d'un, chacun à 60 %.

### Illumi (Manipulation)
1. **Aiguille de contrôle** — fiche une aiguille : pendant 4 s la cible avance seule vers Illumi.
2. **Visage d'emprunt** — change d'apparence (skin d'un joueur ou PNJ proche) pendant 60 s ; l'attaque la rompt.

### Biscuit (Transformation)
1. **Pierre massue** — en grande forme, un coup de poing au sol qui fait trembler la zone (étourdit 1 s).
2. **Sérénité de Cookie** — Cookie dépose une zone de repos : soin lent des alliés pendant 6 s.

### Pitou (Transformation)
1. **Docteur Blythe : poupée de vie** — la poupée suit son maître et le soigne légèrement tant qu'elle vit.
2. **Aura dormante** — Zetsu parfait de 3 s : invisible au Gyo des mobs, mais plus aucun soin.

### Kite (Matérialisation)
1. **Lance de chasse** — matérialise une lance lancée (portée 25 blocs) qui reste plantée et explose au rappel.
2. **Œil d'aura** — voit les mobs dans 30 blocs à travers les murs pendant 10 s.

### Zeno / Silva (Zoldyck)
1. **Dragon Dive** — frappe à distance : le dragon fonce en ligne droite (20 blocs) et traverse les cibles.
2. **Poids des ancêtres** — alourdit la cible visée : Lenteur II 8 s, saut impossible.

## 8 bis. Fiche d'Evan (20 nov) — encore à coder

Texte d'Evan tel qu'il l'a écrit dans la fiche, pour ce qui n'est pas encore (ou pas entièrement) dans le jeu au 29 nov.
Les tableaux de la partie « Dans le jeu » disent ce qui existe ; cette liste dit ce qui reste. Une ligne de passif
est reprise quand le jeu n'en fait qu'une partie (comparer avec la description du passif plus haut).

### Botobai Gigante
- Souffle draconique : projection d'une vague d'aura.
- Écailles du dragon : renforce temporairement sa défense.
- Morsure du dragon : attaque frontale très puissante.

### Biscuit Krueger
- Magical Esthetician Permet de récupéré totalement tout, vie, faim, fatigue, aura vers la cible ou elle même
- Plusieurs attaques a distances en forme petit (seulement accécible en forme petit) par contre elle consomme de l'aura

### Tsezguerra
- Réflexes du vétéran Augmente temporairement la vitesse de réaction et permet de redistribuer rapidement son aura vers une zone menacée (=plus de défense) effet qui s'active pendant une certaine durée.

### Kalluto Zoldyck
- Dance of the Serpent's Bite Déploie des confettis autour d'un ennemi. Lorsqu'un morceau le touche, il devient une marque. Les autres confettis convergent alors vers cette marque pour infliger des dégâts répétés.
- Surveillance Paper Dolls - Place discrètement une marque de papier sur un joueur ou un PNJ. Permet de suivre sa position et d'entendre les conversations à proximité (voir qui l'entour).
- Paper Storm - Projette une multitude de confettis dans une zone. Les papiers gênent la vision, touchent plusieurs ennemis et peuvent préparer Dance of the Serpent's Bite.
- Paper Cocoon- Enveloppe un adversaire dans une masse de papier pour ralentir ses déplacements et réduire sa capacité à attaquer.

### Chrollo Lucilfer
- Indoor Fish : poissons squelettiques qui dévorent les ennemis dans une pièce fermée.
- Fun Fun Cloth : capture et réduction de taille des ennemis ou objets.
- Order Stamp : création et contrôle de marionnettes.
- Convert Hands : changement d'apparence et échange d'identité visuelle.
- The Sun and Moon : marquage explosif de deux cibles.
- ✍Lovely Ghostwriter : prédictions sur le futur.
- Téléportation : déplacement instantané.
- Love Dial 6700 : recherche d'une capacité correspondant à des critères.

### Feitan Portor
- Pain Packer – Armure Fait apparaître une armure de Nen qui protège le joueur contre les effets de sa propre attaque Rising Sun.

### Phinks Magcub
- Coup dévastateur - Libère toute la puissance accumulée. Dégâts proportionnels au nombre de rotations. Repousse violemment les ennemis. Peut briser certains blocs avec suffisamment de charge. Un coup chargé au maximum peut provoquer une très grosse onde de choc.

### Uvogin
- Cri destructeur - Cri puissant dans un cône devant le joueur.Dégâts aux ennemis proches. Repoussement important. Peut interrompre les attaques adverses. Temps de recharge assez long.
- Force monstrueuse -  +25 en force pendant X temps augmente les dégats à mains nue
- Projeter - Tien un ennemie en main (il ne peut plus lancer quoi que ce soit) puis le projète

### Franklin Bordeau
- Déluge de balles-Déclenche une rafale très rapide. Augmente temporairement la cadence de tir. Permet de couvrir une zone entière. Très forte consommation d'aura. Temps de recharge important.(peut casser des blocs à niveau moyen de willpower (50))

### Machi Komacine
- Marionnettiste - Attache des fils aux ennemis. Immobilise leurs membres. Peut attirer les ennemis vers elle. Peut ralentir ou perturber leurs déplacements. Possibilité de maintenir plusieurs cibles.
- Nen Stitches – Suture de Nen - - Soigne les blessures. Permet de recoudre les membres sectionnés.Peut réparer les blessures graves.Demande au patient de rester immobile.Soins plus efficaces si le patient utilise Zetsu.

### Shizuku Murasaki
- Aspiration massive - Aspire les objets dans un rayon défini.Nettoie les blocs et les objets au sol.Aspire les cadavres et les ressources.Peut aspirer les projectiles physiques.
- Extraction sanguine - Aspire le sang des ennemis blessés. Inflige des dégâts continus. Plus la cible saigne, plus l'aspiration est efficace.
- Frappe de Blinky - Utilise l'aspirateur comme une massue. Inflige des dégâts physiques. Peut repousser les adversaires. Peut provoquer des blessures ouvertes.
- Extraction médicale - Retire le poison du joueur.Élimine certains effets négatifs.Retire les gaz ou matières étrangères.Peut être utilisée sur un allié.
- Restitution - Recrache le dernier objet aspiré.Peut servir à récupérer un objet (sneak clic + utilisation de la technqiue) sinon utilisation classique = peut également projeter un objet comme projectile.
- Ne peut pas aspirer les êtres vivants ni les constructions de Nen.

### Pakunoda
- Lecture mémorielle - Identifier les capacités Nen déjà utilisées par la cible. Détecter certaines informations cachées dans les souvenirs.

### Razor
- Invcation des Quatorze démons - Invocation de combattants de Nen. Ordres simples : attaquer, défendre, suivre, se regrouper. Possibilité de fusionner les diables. Puissance individuelle réduite lorsque plusieurs sont actifs. (Invocations actives	Puissance individuelle
- 1	Très élevée
- 2–4	Élevée
- 5–8	Moyenne
- 9–14	Faible)
- Smash de Razor - Charge une balle d'aura. La frappe violemment dans la direction visée. Très gros dégâts, recul et destruction des blocs.Peut être renforcée par une invocation qui effectue une passe.

### Kite
- La faux géante - Kite matérialise une immense faux à la lame particulièrement tranchante. - Cette arme possède une restriction très particulière : il ne peut pas simplement la ranger ou changer d'arme. Il doit utiliser Silent Waltz pour s'en débarrasser.
-> Silent Waltz — Valse silencieuse - Kite effectue une rotation complète sur lui-même en faisant tournoyer sa faux.La lame produit alors une attaque circulaire extrêmement meurtrière qui tranche les ennemis autour de lui.
- Numéro 3 — Le bâton mystérieux - pour l emoment un simple baton rien de spécial (quelque dégats sur l'arme de abse genre un +4 mais pas plus)
- Numéro 4 — La carabine - Kite peut matérialiser une carabine capable de tirer des projectiles extrêmement puissants. (Tir à distance.Cadence de tir relativement rapide. Puissance suffisante pour pénétrer les corps résistants des fourmis-chimères. Fonctionnement apparemment silencieux ou fortement atténué.))
- Pour les autres slot propose des autres trucs il faut qu'il y ait un total de 10 armes au total dont une qui est la "spécial qui permet àKite de ne pas mourir"

### Kurapika
- Steal chain — Aspirer l'aura et voler un Hatsu (temporairement avec un drawback dès la fin de l'utilisation de la chaine) j'estimerais 2min de vol, pour avoir cette technique il faut pouvoir être en empror time sinon la technique dure simplement 10s

### Morel Mackernasey
- **Passif — Maître de la fumée** : Morel peut récupérer une partie de l'aura investie dans ses constructions lorsqu'il les dissipe. Ses créations peuvent être contrôlées à distance. Sa pipe géante est nécessaire pour produire de nouvelles constructions complexes ; sans elle, il peut encore manipuler la fumée déjà présente.

### Meruem
**Capacités conditionnelles — Meruem post-Rose**
- **Vol royal** : Débloqué après la Métamorphose. Permet de voler librement et d'atteindre une vitesse extrême.
- **Photon avancé** : Améliore la portée et la précision de Photon. Peut repérer les ennemis dissimulés et détecter certaines intentions hostiles.
- **Synthèse supérieure** : Après consommation d'un utilisateur du Nen, augmente temporairement ou définitivement les réserves d'aura selon l'équilibrage du mod.

### Shaiapouf
**Interactions et restrictions**
- **Message spirituel + Hypnose** : les écailles servent à la fois à analyser les émotions et à influencer les personnes qui les inhalent.
- **Belzébuth** : les fragments miniatures sont beaucoup plus fragiles que le corps original. Les fragments microscopiques perdent certaines capacités sensorielles.
- **Belzébuth + Message spirituel** : l'utilisation simultanée de ces deux capacités est à éviter dans le gameplay ; la division complète du corps compromet la dispersion et l'utilisation efficace des écailles.
- **Cocon de renaissance** : la création d'une nouvelle aptitude nécessite du temps. Le processus n'est pas une simple guérison instantanée.

### Menthuthuyoupi
**Capacités spéciales**
- **Contrôle de la rage** : Youpi peut interrompre la préparation de Rage Blast avant l'explosion. Il conserve alors son aura et peut surprendre les adversaires qui s'approchent en pensant qu'il est vulnérable.
- **Adaptation anatomique** : Certaines transformations peuvent être combinées : bras supplémentaires + lames, yeux supplémentaires + tentacules, ailes + forme quadrupède.
- **Corps sacrificiel** : Youpi peut liquéfier et céder une partie de ses cellules à une autre personne. Cette capacité lui permet notamment de nourrir Meruem après l'explosion de la Rose.

## 9. À trancher

- Seconds types des techniques (estimation de départ dans `NenAffinity`, colonne « Type » ci-dessus).
- Clans : part de l'XP de stat qui va au clan (1/5), +30 XP de clan par coup secret, bonus de stats du clan
  (xp_bonus × 50 au niveau 100, réglable par `clan_stats`) ; effets et poids du tirage de chaque famille.
- Aura sauvage par défaut (Hisoka, Illumi, Meruem, Neferpitou, Youpi, Feitan, Uvogin, Phinks, Genthru) : hypothèses
  tirées de l'histoire.
- Types non confirmés dans l'œuvre (hypothèses) : Pariston, Ging, Cheadle, Botobai, Menchi, Bushidora, Tsezguerra, Zushi.
- Ging : ses copies se retirent pour l'instant par commande (`/hunter ging forget <technique>`, qui met aussi sur
  liste noire ; `/hunter ging unban <technique>` pour la reprendre). Un menu dédié reste à faire si on le veut.
- Valeurs proposées par Claude là où la fiche disait « ? » (coûts, recharges, niveaux de Nen des techniques
  ajoutées le 28-29 nov) : à corriger ici, dans le tableau ci-dessus, puis dans le code.
- Retirés des kits pour suivre la fiche, mais toujours dans le code (« rangées nulle part ») : Poing à distance
  (Ging), Règlement (Cheadle, remplacé par le Protocole de quarantaine). À supprimer ou à rendre ?
