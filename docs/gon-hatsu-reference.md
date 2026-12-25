# Gon — référence complète du Hatsu et des attaques de base (mod HxH, NeoForge 1.21.1)

Document autonome : il décrit tout ce que le mod fait pour Gon, sans avoir besoin du code. Tout est tiré du code source
(état du dépôt au 24 décembre 2026, commit `b8ba6ea` + modifications du jour décrites en section 10). Les valeurs
« affichées » sont celles que voit le joueur ; en interne l'aura est comptée en petits nombres et **multipliée par 10
à l'affichage** (ex. coût interne 10 = « 100 » affiché).

Les images viennent de la CI du mod (client Minecraft sous Xvfb) ; la cible rouge est un husk immobile.

Ce qui n'a **pas** été vérifié visuellement en jeu est signalé par ⚠. La CI ne valide que la compilation, les tests
automatiques (GameTest) et quelques captures.

---

## 0. Principes de conception du mod (pour comprendre le reste)

- Toute capacité (Nen, technique, coup) s'applique à **n'importe quelle entité vivante** : un mob « Gon » utilise exactement
  la même technique que le joueur. Seul le déclenchement diffère (touche pour le joueur, IA pour le mob).
- Le **serveur fait autorité** : le client envoie seulement une intention (touche pressée/relâchée). Le serveur valide, calcule
  dégâts, déplacements, destruction de blocs, et envoie au client des « effets » (paquets `NenFx`) que le client dessine.
- Textes en français et en anglais (`fr_fr.json`, `en_us.json`).
- Règle de jeu `hxhNenDestruction` : tant qu'elle est désactivée (ou dans la Tour Céleste / à l'Examen), **aucun bloc n'est
  jamais détruit** par aucune technique ; les dégâts, projections et effets restent identiques.

## 1. Fiche du personnage

| Élément | Valeur |
|---|---|
| Identifiant du kit | `gon` |
| Type de Nen | **Renforcement** (Enhancer) |
| Couleur d'aura (HUD, aura du corps) | jaune doré `0xF5D547` |
| Passif | **Instinct sauvage** (`gon_wild_instinct`) : **+10 % de dégâts au corps à corps** (×1,10 sur les dégâts de mêlée sortants) |
| Techniques du menu (dans cet ordre) | 1 Pierre · 2 Ciseaux · 3 Papier · 4 Pierre sans retenue · 5 Pierre (nouvelle version) · 6 Pierre sans retenue (nouvelle version) · 7 Kick & Jajanken |
| Coups de base (à la fin du menu, pour tout le monde) | Attaque basique · Coup de pied · Frappe chargée |
| Modèles | « Gon » (enfant, GeckoLib) et « Gon adulte » (plus grand : hitbox 0,95 × 2,5, œil à 2,25) |

**Sélection / lancement** : touche **Technique suivante** (X par défaut) pour changer dans le menu ; touche
**Lancer la technique** (Z par défaut) pour lancer ; touche **Frappe** pour les coups de base ; **K** ouvre le menu des techniques.
Pour une technique « chargée » on **maintient** la touche de lancement et on **relâche** pour frapper/lancer.

**Affinité et puissance** (hexagone : Renforcement → Transformation et Émission voisins, 80 % ; Matérialisation et Manipulation, 60 % ;
Spécialisation opposé, 40 %). Chaque technique a un ou deux types ; l'efficacité est la moyenne :
- Pierre (toutes versions) et Kick & Jajanken : Renforcement seul → **100 %**.
- **Ciseaux** : Transformation + Renforcement → (80 + 100)/2 = **90 %**.
- **Papier** : Émission + Renforcement → (80 + 100)/2 = **90 %** (le texte de description en jeu dit encore « 80 % », c'est périmé).
- Coups de base : **Physique**, 100 % pour tout le monde.

`puissance = affinité × (1 + 0,01 × niveau de Volonté)` (× bonus de serment éventuel). C'est ce `power` qui multiplie les dégâts.
La taille des zones suit `0,5 + 0,5 × affinité`.

**Coût en aura** : le coût de base est multiplié par un malus de débutant : ×2,5 à maîtrise 0, qui s'effondre jusqu'au niveau 5
puis redescend à ×1 au niveau 20 de maîtrise de Hatsu.

**Prérequis de niveau de Nen** : Ciseaux 5 · Papier 10 · les quatre versions « sans retenue »/ultimes et Kick & Jajanken **60**.
Les techniques ultimes ne sont jamais utilisables par une *copie* (mob qui porte le kit, Ging…) : « copy_no_ultimate ».

Récapitulatif (valeurs internes ; entre parenthèses l'affiché ×10) :

| Technique (id) | Coût | Recharge | Niv. Nen | Type |
|---|---|---|---|---|
| Pierre `gon_rock` | 10 (100) + aura chargée | 160 t = 8 s | – | boule chargée |
| Ciseaux `gon_scissors` | 25 (250) | 100 t = 5 s | 5 | projectile |
| Papier `gon_paper` | 30 (300) | 120 t = 6 s | 10 | cône |
| Pierre sans retenue `gon_rock_epic` | 40 (400) + aura chargée | 400 t = 20 s | 60 | boule chargée ultime |
| Pierre (nouvelle version) `gon_rock_new` | 15 (150) | 140 t = 7 s | – | poing chargé |
| Pierre sans retenue (nouvelle) `gon_rock_new_epic` | 45 (450) | 400 t = 20 s | 60 | poing chargé ultime |
| Kick & Jajanken `gon_kick_jajanken` | 140 (1400) | 600 t = 30 s | 60 | cinématique |
| Attaque basique `basic_attack` | 0 | 12 t − 0,08/pt d'Endurance, min 4 | – | physique |
| Coup de pied `basic_kick` | 0 | 30 t − 0,2/pt d'Endurance, min 10 | – | physique |
| Frappe chargée `basic_charged` | 0 | 40 t − 0,28/pt d'Endurance, min 12 | – | physique |

(1 seconde = 20 ticks.) Gagner de l'XP de Nen à chaque lancer : `max(1, coût/5)` (variantes chargées : XP selon l'aura dépensée).

---

## 1b. Récapitulatif : qui détruit des blocs, et comment

Toujours soumis à la règle `hxhNenDestruction` (désactivée ⇒ rien n'est détruit, effets visuels conservés). Détail dans les sections de chaque attaque.

| Attaque | Détruit des blocs ? | Forme exacte de la destruction |
|---|---|---|
| Attaque basique | Non | Débris dessinés seulement (aucun bloc retiré). |
| Coup de pied (dans le vide / sans cible) | **Non** | Rien : coup raté, ni impact, ni caméra. |
| Coup de pied sur une cible (Force ≥ 30) | Oui, **par la cible projetée** | Tunnel en **ligne droite fixe** dans la visée initiale, longueur ≈ 25 % de la course libre restante, cuvette de 1,6 bloc ; visé vers le bas : simple cratère ; palier DÉVASTATEUR : cuvette de 3,2 sous la cible. |
| Frappe chargée (parfaite, palier DÉVASTATEUR) | Oui | **Cône** : portée 10, largeur 1 → 5, hauteur 3, zone de sécurité 1,5 autour du lanceur, rien derrière, zone renforcée de rayon 2 à l'impact. |
| Pierre classique (boule) | **Non** | La boule explose au premier bloc solide, rayon `min(16 ; 2,5 + force/30)`, sans retirer de bloc. |
| Pierre sans retenue (boule, ancienne version) | Oui | Creuse sa trace (dureté ≤ 50) sur 20 blocs + retire une sphère entière à l'explosion (dernière couronne irrégulière). |
| Pierre nouvelle version (poing) classique | Non | Éclat et onde seulement. |
| Pierre nouvelle version sans retenue | Oui | Coin de 14 à 24 blocs devant le point frappé : sol en pente (profondeur 1 + 0,4 par bloc), espace au-dessus ouvert en arc. |
| Ciseaux | Non | La lame s'arrête au premier bloc solide (petite entaille lumineuse, aucun bloc retiré). |
| Papier | Non | Aucune. |
| Kick & Jajanken | Oui | Montée : la cible perce les plafonds sur 18 blocs ; vol rasant de ~46 blocs avec **conduit** de rayon 1,5 → 2,2 ; gros cratère (cuvette 5 + sphère 3,2) si la cible touche le sol à plus de 12 blocs de Gon. |

---

## 2. Coups de base (sans Nen, ni coût)

### 2.1 Attaque basique (`basic_attack`)

![Poing droit (PUNCH_MAIN) : le bras droit part, la cible devant prend l'étoile d'impact blanche et vire au rouge (dégâts).](img/gon/99zzzzG01_poing_droit_sur_cible.png)
*Poing droit (PUNCH_MAIN) : le bras droit part, la cible devant prend l'étoile d'impact blanche et vire au rouge (dégâts).*

![Poing gauche (PUNCH_OFF), enchaîné dans les 30 ticks : petits débris et fumée au point d'impact.](img/gon/99zzzzG02_poing_gauche_sur_cible.png)
*Poing gauche (PUNCH_OFF), enchaîné dans les 30 ticks : petits débris et fumée au point d'impact.*
- **Déclenchement** : technique du menu. Poing sur la cible devant soi : `Targeting.inFront(portée 3, cos min 0,8)` (cible la plus proche dans un cône de ~37° autour du regard, centre de la hitbox).
- **Dégâts** : « attaque à mains nues » = attribut d'attaque **sans** les bonus de l'objet tenu (un outil/une épée ne renforce pas le poing, sauf armes du mod), Force/effets/serments comptent. ×1 (+ passif Instinct sauvage +10 %).
- **Effets** : l'invulnérabilité de la cible est remise à 0 (le coup touche toujours) ; éclats de zone autour de la cible si l'attaquant est assez fort (`AreaScaling.baseSplash`) ; étoile d'impact blanche (taille 0,8) ; « palier d'impact » plafonné à **MOYEN** : petits débris au sol et recul de 0,3.
- **Son** : `PLAYER_ATTACK_STRONG` (vol. 0,9, hauteur 1,1) si touché, sinon `PLAYER_ATTACK_NODAMAGE`.
- **Animation** : alterne **PUNCH_MAIN** (cross du bras droit, 10 ticks) puis **PUNCH_OFF** (direct du bras gauche, 9 ticks) si le coup précédent date de ≤ 30 ticks. Détail section 9.
- **Combos** (coups de mêlée classiques) : même cible dans une fenêtre de 24 ticks ⇒ +5 % de dégâts par coup, **5ᵉ coup = « Coup final ! »** (recul 1,2 supplémentaire, combo remis à 0). Texte « Combo xN ».

### 2.2 Coup de pied (`basic_kick`, ou appui court sur la touche Frappe)

![Kick, contact : la caméra passe en plan trois quarts avant, bas, étoile d'impact blanche sur la cible (qui ne peut plus rien lancer pendant 0,6 s).](img/gon/99zzzzG03_kick_contact_instant.png)
*Kick, contact : la caméra passe en plan trois quarts avant, bas, étoile d'impact blanche sur la cible (qui ne peut plus rien lancer pendant 0,6 s).*

![Kick, projection : la cible est envoyée droit dans la direction visée, des débris jaillissent et le sol cède (cuvette sous la cible).](img/gon/99zzzzG04_kick_cible_projetee.png)
*Kick, projection : la cible est envoyée droit dans la direction visée, des débris jaillissent et le sol cède (cuvette sous la cible).*

![Retour : la caméra revient en douceur à la vue d'origine, la poussière retombe.](img/gon/99zzzzG05_kick_cible_retombee.png)
*Retour : la caméra revient en douceur à la vue d'origine, la poussière retombe.*

![Plan de caméra du kick, contact](img/gon/99zzzzKC1_kick_camera_01.png)
*Autre prise du plan de caméra, au contact : on voit le lanceur de face-trois-quarts, la jambe tendue, la cible projetée et les débris du sol.*

![Plan de caméra du kick, projection](img/gon/99zzzzKC2_kick_camera_02.png)
*Quelques ticks plus tard : la cible s'envole, le sol est fissuré sous elle (cuvette), débris en l'air.*

![Retour à la vue d'origine](img/gon/99zzzzKC4_kick_camera_retour.png)
*Fin du plan : retour à la vue d'origine (1re personne).*

![Kick dans le vide (24 déc., 22 h) : coup raté, jambe qui part, aucune caméra, aucun impact, recharge consommée. Vue d'origine conservée.](img/gon/99zzzzKC5_kick_dans_le_vide_sans_camera.png)
*Kick dans le vide (24 déc., 22 h) : coup raté, jambe qui part, aucune caméra, aucun impact, recharge consommée. Vue d'origine conservée.*
- **Appui court** (< 5 ticks) sur Frappe = coup de pied, recharge fixe 30 ticks. Via le menu : recharge selon l'Endurance.
- **Ciblage (modifié le 24 déc.)** : la cible la plus proche **réellement touchée**, en deux cas : (a) le regard (rayon de 3 blocs, boîte agrandie de 0,3) traverse sa hitbox ; (b) elle est **au contact** devant soi — à moins de **1,6 bloc** à plat, dans les 60° du regard horizontal, à ta hauteur — **quelle que soit la hauteur visée** (regarder sa tête de tout près suffit). Un mur plein entre les deux annule le cas (b). Rien dans le dos.
- **Incapacité de la cible (24 déc.)** : la cible touchée ne peut ni lancer de technique, ni donner de coup de pied, ni agir via l'IA de Nen pendant **12 ticks (0,6 s)** ; un mob perd sa cible d'IA et son chemin. Elle n'est pas figée physiquement.
- **Dégâts** : `attaque à mains nues × 0,7 + 1` + éclats de zone ; étoile d'impact blanche (taille 1,2). Son `PLAYER_ATTACK_KNOCKBACK` (vol. 1, hauteur 0,8).
- **Palier d'impact** selon la **Force** (niveau/100) : < 25 % FAIBLE · 25–50 % MOYEN · 50–75 % FORT · ≥ 75 % DÉVASTATEUR. Le kick prend **un palier de moins** que le maximum.
  - FAIBLE : rien de plus. MOYEN : ~10 débris dessinés au sol. FORT : ~22 débris + secousse (3).
  - DÉVASTATEUR : ~40 débris, secousse (5), explosion sonore, **cuvette** détruite sous la cible (rayon 3,2 si destruction permise), **image d'impact** : attaquant et cible figés 16 ticks (plan « manga »), puis la projection part.
- **Projection** : Force < 30 (seuil `combat.strongFromStrength`, configurable) → **aucune** poussée. Force ≥ 30 → coup de pied **fort** :
  la cible part **très loin, droit dans la direction visée** (pas seulement à plat) à la vitesse `(2,6 + 0,02 × Force) × (1 − résistance au recul)` ; à plat s'ajoute un petit saut (+0,25). Viser vers le bas l'enfonce, vers le haut l'envoie en l'air.
- **Destruction par la cible projetée** (règle active) : **seule une cible projetée détruit des blocs** ; un kick dans le vide ou sans cible ne casse rien. Trajectoire de destruction = **ligne droite fixe** dans la direction visée au moment du coup, indépendante de la gravité ; si la cible est bloquée elle est rattrapée sur la ligne et relancée ; le tunnel fait ≈ 25 % de la course libre restante (jusqu'à Force 100), cuvette de 1,6 bloc ; **chaque bloc de roche traversé inflige 0,75 PV à la cible** (en plus du choc d'entrée de 3 PV), donc un long tunnel s'accumule ; non applicable si visé presque vers le sol (pente < −0,6) → simple cratère. Les mobs percutés repartent à leur tour (dégâts de corps).
- **Animation** : **KICK**, coup de pied circulaire de la jambe droite, 12 ticks (section 9). **Nouveau (24 déc.)** : un petit **plan de caméra** pour le joueur qui frappe, ≈ 0,7 s (14 ticks) : la caméra quitte les yeux, passe de trois quarts avant, bas, sur le corps, puis revient en 8 ticks ; le kick, lui, reste droit. ⚠ non validé en jeu.

### 2.3 Frappe chargée (`basic_charged`, ou maintien de la touche Frappe)

![Armement (CHARGE) : le joueur est figé, bras droit tiré loin derrière, la barre monte.](img/gon/99zzzzG06_frappe_chargee_montee_de_barre.png)
*Armement (CHARGE) : le joueur est figé, bras droit tiré loin derrière, la barre monte.*

![Barre haute (≥ 0,85) : fenêtre « Frappe parfaite ».](img/gon/99zzzzG07_frappe_chargee_barre_haute.png)
*Barre haute (≥ 0,85) : fenêtre « Frappe parfaite ».*

![Relâchement (CHARGED_PUNCH) : fente explosive, la cible est projetée.](img/gon/99zzzzG08_frappe_chargee_impact.png)
*Relâchement (CHARGED_PUNCH) : fente explosive, la cible est projetée.*

![Après l'impact : la cible part en arrière, débris et marque au sol.](img/gon/99zzzzG09_frappe_chargee_onde.png)
*Après l'impact : la cible part en arrière, débris et marque au sol.*

![Fin : retour à la pose neutre.](img/gon/99zzzzG10_frappe_chargee_apres.png)
*Fin : retour à la pose neutre.*
- **Maintenir** ≥ 5 ticks : une barre monte (0→1 en 15 ticks) puis redescend, en boucle (période 30 ticks), au-dessus du viseur. **Relâcher** pour frapper. **Le joueur est figé sur place** (vitesse et saut à 0 par attributs) pendant qu'il arme.
- **Valeur de la barre** : < 0,3 = **Frappe ratée !** (il trébuche : lenteur III pendant 20 ticks, rien ne part) ; 0,3–0,85 = **Frappe chargée !** ; ≥ 0,85 = **Frappe parfaite !** (texte doré, plus gros).
- **Ciblage** : `inFront(3,5 ; cos 0,85)`. **Dégâts** : `attaque à mains nues × (1 + 2 × barre)` + éclats de zone.
- **Effets** : étoile d'impact blanche 1,6 (dorée 2,4 si parfaite) ; si parfaite, **disque d'onde de choc doré** : disque vertical dont la normale est l'axe attaquant→cible, qui avance en s'élargissant (⚠ non vérifié visuellement).
- **Palier** : parfaite = palier de la Force ; sinon un cran de moins. Au palier DÉVASTATEUR et destruction permise : **cône** détruit depuis l'attaquant vers la cible : portée 10, largeur 1 → 5, hauteur 3 au-dessus du sol, **zone de sécurité 1,5 autour de l'attaquant** (jamais détruit, ni le sol sous ses pieds), rien derrière lui, renforcé dans un rayon de 2 autour de la cible (⚠ non vérifié visuellement). Ensuite image d'impact (16 ticks).
- **Projection** : tableau — pas fort/chargé : aucune ; fort : légère (recul 0,8) ; parfaite + pas fort : légère ; parfaite + fort : **grosse** (recul `2,0 + 0,015 × Force`, +0,35 de saut). La recharge démarre au **relâchement**.
- **Animation** : **CHARGE** (armement, garde puis bras droit loin derrière, ≥ 5 ticks pour que le coup de pied reste possible) puis **CHARGED_PUNCH** (fente explosive, 16 ticks).

---

## 3. Jajanken : Pierre — première version (boule lancée) `gon_rock`

**Idée** : on **maintient** la touche, immobile, l'aura part en continu dans le poing ; au relâchement une **boule d'aura** part tout droit, emporte la première cible une seconde, puis explose.

### Charge
- À l'appui : coût de départ 10 (100 affiché) ; vérifie qu'on a de quoi charger (≥ coût + 12 d'aura sinon « Plus assez d'aura ! »).
- Le lanceur est **figé** (vitesse/saut −100 %), ne peut que tomber. **Drain : 2 d'aura par tick** (affiché 400/s), jusqu'à **100 ticks (5 s)**. Le coup part tout seul si : maximum atteint, ou plus assez d'aura. Mob : relâche seul après 35 ticks.
- **Interruption** : tout dégât réel reçu (> 0) annule la charge : rien n'est lancé, **recharge réduite de moitié**, texte « Charge interrompue : tu as été touché ! », son `BEACON_DEACTIVATE`.
- **Trop court** : si l'aura dépensée < 12 (affiché 120), joueur seulement : « Charge trop courte : le poing se relâche. » (aucun projectile, recharge normale, aura perdue).
- Son de début : `BEACON_ACTIVATE` (vol. 0,6, hauteur 1,6).

### Lancement
- Facteur de maintien : `0,5 + (ticks tenus / 100)` plafonné → **×0,5 (relâché aussitôt) à ×1,5 (plein)**.
- Facteur de **Ryu** poussé vers l'attaque (jusqu'à ×1,5 à 100 %).
- **Dégâts** = `(4 + 0,12 × aura dépensée) × puissance × Ryu × facteur`.
- **Force de la boule** = `aura dépensée × puissance × Ryu × facteur`.
- Départ : depuis les yeux, +1 bloc dans le regard, −0,3 en hauteur, **dans l'axe exact du regard (pente comprise)**, vitesse **0,9 bloc/tick** (18 blocs/s), **portée 20 blocs**.
- **Rayon de la boule** = `0,6 + min(2,4 ; force/45) + min(2,4 ; max(0 ; force−300)/150)`.
- Son de lancement : `GENERIC_EXPLODE` (vol. 0,8, hauteur 1,4). Animation : **CHARGED_PUNCH**. Effet : éclat de libération (`gonBurst`, section 7).

### Vol, impact, explosion

![Pierre, concentration (≈ 25 ticks) : l'aura se rassemble en un noyau lumineux dans le poing.](img/gon/99zzzv1_gon_pierre_concentration.png)
*Pierre, concentration (≈ 25 ticks) : l'aura se rassemble en un noyau lumineux dans le poing.*

![Pierre, compression (≈ 80 ticks) : le noyau se tasse, rubans orange irréguliers autour.](img/gon/99zzzv2_gon_pierre_compression.png)
*Pierre, compression (≈ 80 ticks) : le noyau se tasse, rubans orange irréguliers autour.*

![Pierre, libération : flash blanc de 2 à 3 ticks puis gonflement de l'aura autour du lanceur.](img/gon/99zzzv3_gon_pierre_liberation.png)
*Pierre, libération : flash blanc de 2 à 3 ticks puis gonflement de l'aura autour du lanceur.*

![Pierre, la boule part : onde blanche en demi-sphère, le lanceur recule.](img/gon/99zzzv4_gon_pierre_projectile.png)
*Pierre, la boule part : onde blanche en demi-sphère, le lanceur recule.*

![Boule en vol vers la cible : l'aura jaune enveloppe encore le lanceur, filaments dorés.](img/gon/99zzzzG16_pierre_boule_en_vol_vers_cible.png)
*Boule en vol vers la cible : l'aura jaune enveloppe encore le lanceur, filaments dorés.*

![Explosion sur la cible : boule orange et filaments, étincelles.](img/gon/99zzzzG17_pierre_explosion_sur_cible.png)
*Explosion sur la cible : boule orange et filaments, étincelles.*

![Après l'explosion : sol soulevé, éclats et poussière.](img/gon/99zzzzG18_pierre_explosion_apres.png)
*Après l'explosion : sol soulevé, éclats et poussière.*
- La **Pierre classique ne détruit aucun bloc** : si un bloc solide touche la zone centrale de la boule, elle **explose** à cet endroit.
- **Première cible touchée** (hors lanceur, hors PNJ) : subit 30 % des dégâts (`PLAYER_ATTACK_STRONG` grave) et est **emportée** : pendant **20 ticks** elle est téléportée devant la boule (qui avance à 0,6 × sa vitesse) puis tout explose (ou plus tôt si la cible meurt).
- **Explosion** : rayon `min(16 ; 2,5 + force/30)`. Toute entité vivante (hors lanceur et PNJ) dans le rayon : dégâts × `max(0,35 ; 1 − distance/(rayon+1))`, invulnérabilité remise à 0, recul `min(4 ; 0,6 + force/60)` en s'éloignant, + saut vertical `min(1,5 ; 0,3 + force/200)`. Visuel : impact (taille `min(24 ; 2,5 + force/25)`), onde de choc de rayon 1,5 × explosion, secousse des blocs, débris, nuage de poussière (POOF + fumée), son d'explosion (vol. 1,4, hauteur 0,8).
- **Chocs entre boules** : deux boules ennemies qui se touchent : l'**ultime écrase la classique** (la classique explose) ; à rang égal, forces ≥ 60 % l'une de l'autre ⇒ **elles s'annulent** en une explosion commune au point de contact (onde blanche) ; sinon la plus forte continue, amputée de la moitié de la force de l'autre.
- Une boule ne peut pas être renvoyée (Hisoka).

## 4. Jajanken : Pierre sans retenue — première version `gon_rock_epic` (niveau de Nen 60)

![Sans retenue, charge (≈ 40 ticks) : noyau plus grand et plus sombre, rubans plus épais.](img/gon/99zzzv5_gon_pierre_ultime_charge.png)
*Sans retenue, charge (≈ 40 ticks) : noyau plus grand et plus sombre, rubans plus épais.*

![Sans retenue, compression (≈ 160 ticks) : la sphère d'aura remplit presque l'écran du lanceur.](img/gon/99zzzv6_gon_pierre_ultime_compression.png)
*Sans retenue, compression (≈ 160 ticks) : la sphère d'aura remplit presque l'écran du lanceur.*

![Sans retenue, libération : l'aura gonfle autour du corps, rayons dorés.](img/gon/99zzzv7_gon_pierre_ultime_liberation.png)
*Sans retenue, libération : l'aura gonfle autour du corps, rayons dorés.*

![Sans retenue, projectile : noyau lumineux, anneau d'onde et éclats au sol.](img/gon/99zzzv8_gon_pierre_ultime_projectile.png)
*Sans retenue, projectile : noyau lumineux, anneau d'onde et éclats au sol.*

![Vue subjective (1re personne) : le noyau blanc dans le champ de vision du lanceur.](img/gon/99zzzv9_gon_pierre_main_vue_subjective.png)
*Vue subjective (1re personne) : le noyau blanc dans le champ de vision du lanceur.*

Même mécanique, version ultime :
- Coût de départ 40 (400), **drain 1,5/tick** (300/s), maximum **160 ticks (8 s)**, charge minimale 30 (300), recharge 20 s.
- Facteur de maintien **ultime** : `max(0,5 ; 1,5 × min(2 ; ticks/80))` ⇒ à mi-charge (4 s) ×1,5 = ancien maximum ; **à pleine charge ×3**.
- **Dégâts** = `(10 + 0,25 × aura) × puissance × Ryu × facteur` ; force de la boule × **1,6** (taille d'explosion et de trace).
- **Seule version qui détruit** (règle active) : la boule **creuse sa trace** (blocs dont la dureté ≤ 50, sans bloc-entité) sur ses 20 blocs, et son explosion retire **toute la sphère** (la dernière couronne est irrégulière, 40 % ignorée), du centre vers l'extérieur, 1 500 blocs/tick.
- Rang 2 dans les chocs. Couleur : **blanc**. Elle écrase la Pierre classique ; deux ultimes proches s'annulent en une énorme explosion.
- Ambiance plus lourde à l'écran du lanceur pendant la charge (l'écran s'assombrit légèrement : `ImpactFrameClient.dim`) ; la description en jeu annonce que ceux qui la regardent sont éblouis.

---

## 5. Jajanken : Pierre — nouvelle version (poing, corps à corps) `gon_rock_new` / `gon_rock_new_epic`

![Nouvelle version classique, début de charge (1re personne).](img/gon/99zzzzA1_nouv_classique_charge_1re_debut.png)
*Nouvelle version classique, début de charge (1re personne).*

![Nouvelle version classique, cercle d'aura qui se resserre sur la main.](img/gon/99zzzzA2_nouv_classique_charge_1re_cercle.png)
*Nouvelle version classique, cercle d'aura qui se resserre sur la main.*

![Nouvelle version classique, frappe : lumière et anneau à l'endroit de l'impact.](img/gon/99zzzzA5_nouv_classique_frappe_1re.png)
*Nouvelle version classique, frappe : lumière et anneau à l'endroit de l'impact.*

![Nouvelle version classique, frappe en 3e personne : trame de lignes « manga » sur l'image d'impact.](img/gon/99zzzzA6_nouv_classique_frappe_3e.png)
*Nouvelle version classique, frappe en 3e personne : trame de lignes « manga » sur l'image d'impact.*

![Nouvelle version sans retenue, début de charge.](img/gon/99zzzzB1_nouv_ultime_charge_1re_debut.png)
*Nouvelle version sans retenue, début de charge.*

![Nouvelle version sans retenue, charge pleine.](img/gon/99zzzzB4_nouv_ultime_charge_1re_pleine.png)
*Nouvelle version sans retenue, charge pleine.*

![Nouvelle version sans retenue, frappe en 1re personne.](img/gon/99zzzzB6_nouv_ultime_frappe_1re.png)
*Nouvelle version sans retenue, frappe en 1re personne.*

![Nouvelle version sans retenue, frappe : plan de caméra et lignes de vitesse.](img/gon/99zzzzB7_nouv_ultime_frappe_plan_camera.png)
*Nouvelle version sans retenue, frappe : plan de caméra et lignes de vitesse.*

![Nouvelle version sans retenue : le mur est creusé, éclats et poussière autour du lanceur.](img/gon/99zzzzB9_nouv_ultime_creusement.png)
*Nouvelle version sans retenue : le mur est creusé, éclats et poussière autour du lanceur.*

Technique **sans projectile** : on charge en garde puis le poing frappe à **2 blocs**.

| | Classique | Ultime (Nen 60) |
|---|---|---|
| Coût / recharge | 15 (150) / 7 s | 45 (450) / 20 s |
| Charge complète | **50 ticks** (2,5 s) | **130 ticks** (6,5 s) |
| Dégâts (× puissance) | de **5** (sans charge) à **20** (pleine) | de **16** à **80** |
| Départ automatique | 20 ticks après la charge pleine | idem |
| Recul de la cible | `(0,7 + 1,5×charge)` bloc/tick, +0,1 en hauteur | ×1,7, +0,25 en hauteur |
| Destruction | rien | coin creusé (voir ci-dessous) |

- **Charge** : figé sur place ; l'aura du **corps se retire vers le poing en 24 ticks** (visuellement l'aura de Gon s'éteint) et la **protection baisse** d'autant : les dégâts reçus augmentent jusqu'à **×1,6**. Un coup reçu (> 0) **interrompt** (rien frappé, recharge réduite de moitié).
- **Sons** : début `BEACON_ACTIVATE` (hauteur 1,5 classique / 0,8 ultime) ; **un carillon** `NOTE_BLOCK_CHIME` toutes les 12 ticks, de plus en plus aigu (0,6 → 1,8).
- **Frappe** : cible(s) dans la direction **horizontale** du regard sur 2 blocs (boîte élargie de 0,55 en largeur, 0,2 en hauteur). Touche **tous** les ennemis dans cette boîte (pas alliés, pas PNJ). Mobs : relâchent à 80 % de la charge.
- **Effet de frappe** (`JAJANKEN_STRIKE`) : éclat, ondes, traits courts ; ultime : lignes du creusement, ralenti + image d'impact pour ceux à moins de 24 blocs, zoom du champ de vision, léger roulis ; le lanceur voit **la scène de dehors un instant** en ultime. Sons : `PLAYER_ATTACK_STRONG` (1,2 ; 0,6) + `GENERIC_EXPLODE` (0,7 ; 1,3 classique — 1,6 ; 0,7 ultime).
- **Creusement ultime** (règle active, avec ou sans ennemi) : coin de **14 à 24 blocs** de long (selon la charge) devant le point frappé ; le sol descend en pente (profondeur 1 + 0,4 bloc par bloc de distance), l'espace au-dessus s'ouvre en arc (hauteur 1,5 + 0,3 s, largeur 1,5 + 0,2 s), tranche par tranche (une tranche tous les ~3 blocs, comme une onde qui avance), avec poussière et débris.
- Animations : **JAJANKEN_READY / JAJANKEN_READY_EPIC** (garde, tenue) puis **JAJANKEN_STRIKE / JAJANKEN_STRIKE_EPIC** (14 / 18 ticks) — section 9.

---

## 6. Jajanken : Ciseaux (`gon_scissors`) et Papier (`gon_paper`)

### Ciseaux

![Ciseaux, lancement : le lanceur reste en pose neutre (aucune caméra, aucune charge) et son aura jaune reste visible.](img/gon/99zzzzG11_ciseaux_lancee.png)
*Ciseaux, lancement : le lanceur reste en pose neutre (aucune caméra, aucune charge) et son aura jaune reste visible.*

![Ciseaux, en vol : la lame est un arc blanc très fin qui part du poing ; elle est à peine visible à cette distance.](img/gon/99zzzzG12_ciseaux_en_vol.png)
*Ciseaux, en vol : la lame est un arc blanc très fin qui part du poing ; elle est à peine visible à cette distance.*

![Ciseaux, un tick plus tard : la lame a déjà disparu de l'écran (vitesse 1,3 bloc/tick). ⚠ La cible n'est pas visible sur cette capture ; l'impact n'est donc validé que par le test automatique.](img/gon/99zzzzG13_ciseaux_impact.png)
*Ciseaux, un tick plus tard : la lame a déjà disparu de l'écran (vitesse 1,3 bloc/tick). ⚠ La cible n'est pas visible sur cette capture ; l'impact n'est donc validé que par le test automatique.*
- **Coût 25 (250), recharge 5 s, Nen ≥ 5.** Type Transformation (+ Renforcement).
- Lance une **lame d'aura** tout droit dans le regard : vitesse **1,3 bloc/tick**, portée **14 blocs**, **s'arrête au premier bloc solide** (petite entaille lumineuse) ou à la première cible.
- **Dégâts** : 7 × puissance (invulnérabilité remise à 0) ; recul 0,5 ; entaille lumineuse sur la cible. La lame est de couleur Transformation (bleu clair `0x7FD8FF`).
- **Son** : `PLAYER_ATTACK_SWEEP`. Peut être renvoyée par Hisoka.
- **Visuel du projectile** : croissant 3D effilé aux deux bouts, à plat, **pointes vers l'avant**, légèrement incliné ; un trait lumineux épais autour d'un cœur plus clair.

### Papier

![Papier, départ : vagues concentriques roses en demi-cercle devant le lanceur.](img/gon/99zzzzG14_papier_vague_depart.png)
*Papier, départ : vagues concentriques roses en demi-cercle devant le lanceur.*

![Papier, cibles projetées : les mobs du cône sont repoussés sur les côtés, anneau rose qui s'estompe.](img/gon/99zzzzG15_papier_cibles_projetees.png)
*Papier, cibles projetées : les mobs du cône sont repoussés sur les côtés, anneau rose qui s'estompe.*
- **Coût 30 (300), recharge 6 s, Nen ≥ 10.** Type Émission (+ Renforcement).
- Gon **ouvre la main** : **cône de 8 blocs, demi-angle 35°**, depuis les yeux dans le regard. Tolérance : la largeur de la cible compte.
- **Dégâts** : 9 × puissance à chaque cible du cône ; recul `2,2 × puissance × (1 − résistance)` vers l'avant, +0,35 de saut ; invulnérabilité remise à 0. L'aura part **même sans cible**. Rien n'est détruit.
- **Sons** : `FIREWORK_ROCKET_BLAST` (1 ; 0,6) + `BREEZE_WIND_CHARGE_BURST` (1 ; 0,8).
- **Visuel** : éclat blanc à la paume, puis **5 anneaux d'énergie** (tores épais) qui s'évasent le long de l'axe en bande translucide, et un chapelet de lueurs sur l'axe ; couleur Émission (rose `0xFF5FA8`).
- Distance d'IA (mob) : 6,4 blocs.

---

## 7. Aspect visuel de l'aura de Gon (Pierre, boule et poing)

Tout est dessiné en **3D par le mod** (classe `GonAura` et `JajankenFx`), jamais en sprites plats. Palette : cœur chaud `#FFF6C8`, blanc, jaune `#FFD52E`, or `#FFE680`, ambre `#FFA024`, orange `#FF8A12`.

### 7.1 Pierre classique — charge (`gon_rock`)
- Boule d'aura **dans le poing**. Vue à la première personne : ancrée dans le coin bas-droit de l'écran, devant le bras (≈ 40 % de sa taille) ; en vue extérieure : sur le côté droit du buste, avec une **gaine d'aura** sur l'avant-bras (tube translucide) et des **rubans d'aura** qui partent de tout le corps et courbent vers le poing (≈ 34 premiers ticks).
- Taille de base : `max(0,3 ; hauteur du corps × 0,25)`, qui pulse (±6 %).
- **Trois paliers de couleur** toutes les **26 ticks** : orange `FF8A3C` → orange clair `FFA828` → jaune doré `FFC84A` → jaune pâle `FFE08C` ; un flash au début de chaque palier (4 ticks). Jamais de blanc plein.
- **Concentration** : l'aura apparaît, des particules convergent vers le poing. **Compression** : le cœur blanchit, les rubans accélèrent, tout se contracte d'un coup juste avant le départ.
- **Anatomie** : cœur presque blanc, bosselé (jamais une sphère lisse) ; couche jaune ; enveloppe orange translucide (fresnel) ; **petites extensions courtes** (« pointes ») sur la surface ; **flammes d'énergie** tordues toutes différentes ; **fragments** qui se détachent ; **2 à 3 rubans** épais d'épaisseur variable qui passent **devant et derrière** la sphère, en arcs irréguliers (jamais un cercle complet).
- Rendu : lumière **additive** (α 0,55) en 1ʳᵉ personne (le mélange translucide devenait marron et l'additif sature en blanc sur ciel clair ⚠), mélange translucide α 0,85 en vue extérieure.

### 7.2 Pierre sans retenue (ancienne version) — charge
- Orbe qui **enfle** pendant 20 ticks jusqu'à `max(1,9 ; hauteur × 1,05)` de demi-taille, **se comprime en 5 ticks** jusqu'à un noyau de 0,22, puis reste un **noyau compact et dense** (0,35, pulsation) d'une lumière **blanche éblouissante**. 1ʳᵉ personne : taille réduite à 15 %.
- Ambiance plus lourde à l'écran du lanceur pendant la charge (`dim`).

### 7.3 Libération (au départ de la boule) — `GonAura.burst`
- Flash **blanc très bref** (3 ticks sur 8 maximum) puis retour au jaune/orangé ; petite sphère bosselée qui s'ouvre ; **onde de choc fine et transparente** qui se propage vite, restant modeste ; **pointes irrégulières** radiales (cônes courts or/jaune/ambre) ; fragments projetés. **Le personnage reste visible** (rien de grand ni de triangulaire).

### 7.4 Boule lancée — `GonAura.orb`
- Part **petite** (50 % de sa taille) et **grossit sur 8 ticks**. Cœur blanc-jaune (blanc pour l'ultime), couche jaune, enveloppe orange irrégulière, **flammes tirées vers l'arrière**, traînée courte qui s'estompe, particules qui se détachent. Ultime : taille × 1,15.

### 7.5 Pierre nouvelle version (poing) — charge
- **Classique** : un **petit cercle d'aura** dans le poing (noyau presque blanc, couche dorée, halo ambré, anneau fin, 3 anneaux concentriques qui convergent dans l'axe du coup, arcs qui crépitent, étincelles presque blanches) ; grossit avec la charge.
- **Ultime** : **masse irrégulière** bosselée (noyau jaune clair, couche orangée, enveloppe dorée, traînées qui tournent) + **rafales brèves** : environ toutes les 38 → 15 ticks (de plus en plus rapprochées) la masse gonfle d'un coup (jusqu'à +80 %), des **filaments** courbes jaillissent (fins/longs ou épais/courts), un **flash presque blanc** et de **longs rayons dorés** apparaissent puis disparaissent brutalement ; **dernier éclat plus fort** juste avant le départ ; arcs brisés qui convergent dans les ~28 derniers ticks. Le centre de l'écran reste lisible en 1ʳᵉ personne (cercle petit, ancré dans le coin).
- À la libération : « tout se resserre d'un coup sur le poing » (rayon ×0,5 en 3 ticks).

### 7.6 Frappe (`JajankenFx.strike`)
- **Éclat** : sphère blanche qui s'ouvre en 3,5 ticks puis s'éteint ; **traits courts** autour du point touché (10 en classique, 26 en ultime, longueurs inégales) ; **onde frontale** (cercle face au coup) et **onde au sol** (cercle qui s'étend, irrégulier en ultime) ; ultime : aura qui reste serrée autour du poing + courte traînée + **4 arêtes irrégulières** (haut, bas, gauche, droite) qui s'évasent depuis le point d'impact pour montrer le cône de destruction.
- Particules : débris du bloc du sol (la couleur du bloc), `END_ROD`, nuage (`CLOUD`) — 18/8/6 en classique, 70/30/24 en ultime.
- **Image d'impact** (plan « manga ») : classique 3, ultime 7 ; effets des environs au ralenti (×0,5 ; ultime ×0,22 pendant 10 ticks) ; zoom du FOV (classique ×0,88, ultime ×0,55) ; roulis qui s'éteint (±1,2° / ±3,5°).

---

## 8. Kick & Jajanken (`gon_kick_jajanken`) — cinématique

Une **seule** technique (la version « classique » séparée n'existe plus) : c'est l'ancienne version ultime. **Nen 60, coût 140 (1 400), recharge 30 s.**

**Condition** : une cible vivante devant soi (`inFront(4 blocs ; cos 0,55)`), ni alliée, ni PNJ, ni déjà prise dans une séquence ; sinon « Aucune cible » et rien ne part. Tant que la cinématique dure : le lanceur est figé (vitesse/saut à 0, regard verrouillé vers la cible) ; **la cible ne peut ni attaquer ni lancer de technique** (ses dégâts sortants sont annulés).

### Chronologie (ticks depuis le déclenchement ; classique = ancienne version ultime, charge 130)

![Phase ACTION (tick ≈ 5) : le lanceur (à gauche, en aura) fait face à la cible (un villageois immobile) avant le coup de pied. Le texte jaune/bleu en haut est l'overlay de debug de la CI.](img/gon/99zzzzK01_kick_debut_01.png)
*Phase ACTION (tick ≈ 5) : le lanceur (à gauche, en aura) fait face à la cible (un villageois immobile) avant le coup de pied. Le texte jaune/bleu en haut est l'overlay de debug de la CI.*

![Phase CHARGE (tick ≈ 58) : le lanceur, vu de côté, tient un noyau d'aura lumineux dans le poing.](img/gon/99zzzzK05_kick_plan_05.png)
*Phase CHARGE (tick ≈ 58) : le lanceur, vu de côté, tient un noyau d'aura lumineux dans le poing.*

![Phase CHARGE (tick ≈ 73) : le noyau grossit en une boule blanche éblouissante, éclairs dorés.](img/gon/99zzzzK08_kick_plan_08.png)
*Phase CHARGE (tick ≈ 73) : le noyau grossit en une boule blanche éblouissante, éclairs dorés.*

![Phase CHARGE (tick ≈ 94) : boule d'aura gonflée avec halo jaune pâle autour.](img/gon/99zzzzK12_kick_plan_12.png)
*Phase CHARGE (tick ≈ 94) : boule d'aura gonflée avec halo jaune pâle autour.*

![Phase FALL : la cible est en chute libre dans le ciel (vue de dessous).](img/gon/99zzzzK16_kick_plan_16.png)
*Phase FALL : la cible est en chute libre dans le ciel (vue de dessous).*

![Phase IMPACT : image d'impact blanche à lignes « manga » qui remplit l'écran.](img/gon/99zzzzK20_kick_plan_20.png)
*Phase IMPACT : image d'impact blanche à lignes « manga » qui remplit l'écran.*

![Phase FOLLOW : la caméra suit la cible projetée au-dessus de la canopée.](img/gon/99zzzzK24_kick_plan_24.png)
*Phase FOLLOW : la caméra suit la cible projetée au-dessus de la canopée.*

![Plus tard : la cible, très loin, entourée de débris.](img/gon/99zzzzK28_kick_plan_28.png)
*Plus tard : la cible, très loin, entourée de débris.*

![Le mur a été creusé en arche sur la ligne du coup ; la cible n'est plus qu'un point au loin.](img/gon/99zzzzK32_kick_plan_32.png)
*Le mur a été creusé en arche sur la ligne du coup ; la cible n'est plus qu'un point au loin.*

![Fin de séquence en 3e personne : le lanceur devant l'arche creusée.](img/gon/99zzzzKw_kick_cratere_3e.png)
*Fin de séquence en 3e personne : le lanceur devant l'arche creusée.*

![Retour de caméra : l'arche creusée, la cible au loin.](img/gon/99zzzzKz4_kick_retour_4.png)
*Retour de caméra : l'arche creusée, la cible au loin.*

![Retour terminé : vue d'origine.](img/gon/99zzzzKz9_kick_retour_9.png)
*Retour terminé : vue d'origine.*
| t | Événement |
|---|---|
| 0 | Gon se tourne vers la cible. Animation **KICK_JAJANKEN_START** (8 t). Caméra : plan A (action). Son `PLAYER_ATTACK_SWEEP`. |
| 6 | Animation **KICK_JAJANKEN_HIT** (jambe tendue). |
| 8 | **Contact du pied** : dégâts `8 × puissance`, la cible est **saisie** (plus d'IA, de gravité, d'attaque) et **lancée très haut** : **18 blocs** (sans toucher un plafond si la destruction est interdite ; si elle est permise la cible perce les plafonds en montant). Petit choc visuel. |
| 9 | Caméra : plan B (contre-plongée qui suit la cible dans le ciel). |
| 8 → 134 | La cible monte (arc : d'abord chassée vers l'arrière de 1,6 bloc puis revient au-dessus du point de départ, **décélération exponentielle**, vitesse nulle au sommet) et **défonce ce qui se trouve au-dessus** d'elle. |
| 26 | Animation **KICK_JAJANKEN_RECOVER** (pied au sol → garde de Jajanken). |
| 34 | Coupe sur Gon : animation **KICK_JAJANKEN_CHARGE** (garde ultime tenue), **charge du Jajanken ultime de 130 ticks** (effet de charge version ultime, l'aura est là tout de suite), son `BEACON_ACTIVATE` (0,8 ; 0,8). Plan C (bas, de côté, se rapproche du poing, FOV −12 %). |
| 134 | Début de la **descente** (30 ticks) : la cible tombe **en tournant sur elle-même (deux tours, 720°)** et arrive debout devant Gon à 2 blocs, à hauteur du poing, pile à la fin de la charge. Plan F (on ne voit que la cible qui retombe, Gon hors champ ; FOV +8 %). |
| 154 | Plan E (plan serré sur le poing, FOV −15 %). |
| 164 | Animation **KICK_JAJANKEN_PUNCH** (même frappe ultime que la Pierre ultime). |
| 167 | **Contact du poing** : dégâts `80 × puissance`, flash, rayons courts, onde, particules ; poussière/débris du sol sous le contact ; **hitstop de 4 ticks** (tout est figé au contact) ; plan D (impact de côté, FOV ouvert +14 %, traits de vitesse 6 ticks au centre vide, secousse décroissante 2°). |
| 171 | La cible est **éjectée**. Elle est menée **position par position par le serveur** (la physique et la friction ne comptent plus). |
| 171 → ≤ 211 | **Vol rasant** sur ~**46 blocs** à altitude constante, vitesse 3,6 → 1,8 bloc/tick (ralentit en frottant) ; devant elle un **conduit est creusé** (rayon 1,5 → 2,2) ; une traînée de fumée blanche et d'étincelles dorées la suit ; un obstacle qui résiste ≥ 5 ticks l'arrête ; chocs localisés (explosion sonore) quand elle enfonce une paroi. |
| fin du vol | **Gros cratère** (cuvette de 5 + sphère ouverte de 3,2) **seulement** si la cible touche réellement le sol **et** est à plus de 12 blocs de Gon ; sinon simple nuage de poussière. Débris, son d'explosion + `ANVIL_LAND`. |
| +14 | Fin : la caméra revient, tout est remis en état. |

Pendant la séquence et 60 ticks après, ni le lanceur ni la cible ne creusent le terrain par une chute. Annulation propre si Gon meurt, se déconnecte, ou si la cible disparaît.

**Caméra** (côté client, uniquement pour ceux concernés ; fondu entrant depuis les yeux du joueur, retour fluide à la fin, raycast contre les blocs pour ne pas traverser un mur, 10 s sans signal ⇒ arrêt). Cadrages : A trois quarts en orbite · B contre-plongée qui recule · C bas côté qui se rapproche du poing · F plan qui descend avec la cible · E plan serré sur le poing · D plan large 5 blocs de côté · suite : la caméra file derrière la cible éjectée.

---

## 9. Animations du corps (CombatPose) — valeurs exactes

Le mod anime directement les os du modèle (Minecraft + GeckoLib). Une pose = torsion/inclinaison du buste, tête, bras, jambes (rotations x,y,z en **radians**, `x` négatif = vers l'avant, `−π/2` ≈ −1,5708 = horizontal), coudes, genoux, descente (`sink`) et avancée (`lunge`) du corps. Un coup donné du **bras droit** ; l'autre main est un miroir. Chaque animation est une suite de **clés** (temps en ticks, pose, courbe : LINEAR, SMOOTH, SNAP = départ explosif, RECOVER = retour amorti). Un fondu de 2 ticks relie l'animation précédente à la suivante. Durées : PUNCH_MAIN 10, PUNCH_OFF 9, CHARGE jusqu'à 200 (tenue), CHARGED_PUNCH 16, KICK 12, JAJANKEN_READY(+EPIC) 400 (tenue), JAJANKEN_STRIKE 14, JAJANKEN_STRIKE_EPIC 18, KICK_JAJANKEN_START 8, HIT 6, RECOVER 8, CHARGE 220 (tenue), PUNCH 24.

Notation : `body(torsion, inclinaison)`, `nod` = tête baissée, `rArm/lArm(x,y,z)`, `rLeg/lLeg(x,y,z)`, `elbows(droit,gauche)`, `knees(droit,gauche)`, `move(descente, avancée)`, `roll`, `aim(rAim,lAim)` = le bras vise là où on regarde. `HP` = π/2.

**Garde de base** : body(−0,1 ; 0,03) · rArm(−1,25 ; −0,3 ; 0) · lArm(−1,35 ; 0,35 ; 0) · rLeg(0,3 ; 0 ; 0,06) · lLeg(−0,28 ; 0 ; −0,06) · elbows(−1,15 ; −1,25) · knees(0,2 ; 0,3) · move(0,05 ; 0).

- **PUNCH_MAIN (cross, bras droit)** : t0 garde → t1,5 armement court (body −0,24/0,05, rArm −1,0/−0,12/0,25, coudes −1,4/−1,25, genoux 0,3/0,35, move 0,09/−0,02, SMOOTH) → t3 **frappe** (body 0,55/0,14, nod 0,05, rArm −HP−0,08/−0,12/0, aim 1/0, lArm −1,45/0,42/0, rLeg 0,55/0/0,08, lLeg −0,36/0/−0,06, move 0,07/0,16, coudes 0/−1,35, genoux 0,05/0,45, SNAP) → t4,5 prolongement (body 0,62/0,16, rArm −HP−0,12/−0,18/0, move 0,07/0,2, LINEAR) → t10 retour à la garde (RECOVER).
- **PUNCH_OFF (direct, bras gauche)** : t0 garde → t1 (body −0,04/0,04, lArm −1,2/0,3/−0,1, move 0,07/0) → t2,2 **frappe** (body −0,32/0,09, lArm −HP−0,06/0,12/0, aim 0/1, rArm −1,4/−0,36/0, lLeg −0,42/0/−0,06, rLeg 0,36/0/0,06, move 0,06/0,11, coudes −1,3/0, genoux 0,25/0,4, SNAP) → t3,4 prolongement → t9 retour.
- **CHARGE (armement de la frappe chargée / Pierre ancienne)** : garde tenue **5 ticks** (laisse la place au coup de pied), puis en ~8 ticks la **pose d'armement** : body(−0,65 ; 0,1), nod 0,08, rArm(0,55 ; 0,1 ; 0,55) loin derrière, lArm(−1,45 ; 0,25 ; 0) tendu vers la cible, aim(0 ; 0,8), rLeg(0,7 ; 0 ; 0,15), lLeg(−0,55 ; 0 ; −0,12), coudes(−1,5 ; −0,2), genoux(0,55 ; 0,75), move(0,2 ; −0,04). Vue subjective : le bras recule après l'appui court.
- **CHARGED_PUNCH (relâchement)** : de la pose d'armement → t2,5 **fente explosive** (body 0,8/0,28, nod 0,1, rArm −HP−0,05/−0,1/0, aim 1/0, lArm(0,7 ; 0,2 ; −0,35) rejeté en arrière, rLeg 0,85, lLeg −0,7, move 0,14/0,5, coudes 0/−0,5, genoux 0,05/0,8, SNAP) → t5 (body 0,9/0,3, move 0,14/0,58) → t8 → t16 retour amorti.
- **KICK (circulaire, jambe droite)** : t0 garde → t2,5 **jambe armée** sur le côté (body −0,3/−0,12, rLeg(−1,2 ; 0,8 ; 0,5), lLeg(0,05 ; 0 ; −0,08), rArm(0,3 ; 0 ; 0,35), lArm(−1,3 ; 0,4 ; 0), coudes −0,3/−1,3, genoux 1,5/0,15) → t4,5 **extension** (body 0,45/−0,22, roll −0,08, rLeg(−1,5 ; −0,25 ; 0,25), rArm(0,6 ; 0 ; 0,5), lArm(−1,0 ; 0,6 ; −0,2), move −0,03/0,08, genoux 0/0,2, SNAP) → t6,5 (body 0,6/−0,2, rLeg(−1,45 ; −0,5 ; 0,2)) → t12 retour à la garde.
- **JAJANKEN_READY (classique)** : garde → t7 **garde du Jajanken classique** : body(−0,62 ; 0,3), nod 0,16, rArm(−0,15 ; 0,8 ; 0,2) poing serré tiré en arrière à la hanche, lArm(−1,15 ; −0,2 ; 0,05) main ouverte devant, aim(0 ; 0,55), rLeg(0,5 ; 0 ; 0,2), lLeg(−0,55 ; 0 ; −0,14), coudes(−2,4 ; −0,5), genoux(0,6 ; 1,0), move(0,3 ; 0,02). Buste penché, presque bondissant.
- **JAJANKEN_READY_EPIC** : garde → t9 **garde ultime** : body(−0,78 ; 0,42), nod 0,2, rArm(0,25 ; 0,95 ; 0,25) tiré très loin en arrière, lArm(−1,45 ; −0,35 ; 0,1) en contrepoids, aim(0 ; 0,5), rLeg(0,7 ; 0 ; 0,28), lLeg(−0,62 ; 0 ; −0,2), coudes(−2,5 ; −0,2), genoux(0,9 ; 1,15), move(0,42 ; −0,12). Beaucoup plus bas et plus large. Le corps « tremble sous l'aura » pendant la tenue.
- **JAJANKEN_STRIKE** : de la garde classique → t1,6 **fente bondissante** (body 0,8/0,34, nod 0,12, rArm(−HP−0,05 ; −0,05 ; 0) tendu droit, aim 1/0, lArm(0,8 ; 0,25 ; −0,45), rLeg(1,0 ; 0 ; 0,1), lLeg(−0,8 ; 0 ; −0,1), move 0,2/0,72, coudes 0/−0,5, genoux 0,05/0,95, SNAP) → t5,5 → t17 prolongement tenu → t24 retour. (Durée jouée annoncée : 14 ticks côté serveur.)
- **JAJANKEN_STRIKE_EPIC** : de la garde ultime → t2 **frappe lourde** (body 0,85/0,48, nod 0,14, rArm(−HP−0,02 ; −0,05 ; 0), lArm(0,9 ; 0,3 ; −0,5), rLeg(1,05 ; 0 ; 0,12), lLeg(−0,88 ; 0 ; −0,12), move 0,38/0,7, genoux 0,05/1,1, SNAP) → t8 (body 0,9/0,5, move 0,4/0,76) → t18 retour. Tout le poids dans l'axe, très bas, appui avant écrasé, bras libre rejeté en arrière.
- **KICK_JAJANKEN_START/HIT/RECOVER/CHARGE** : jambe armée `kickChambered` (body −0,35/−0,15, rLeg(−1,3 ; 0,8 ; 0,5), rArm(0,3 ; 0 ; 0,35), lArm(−1,3 ; 0,4 ; 0), genoux 1,6/0,15) → `kickExtended` (body 0,65/−0,22, roll −0,1, rLeg(−1,5 ; −0,35 ; 0,2), rArm(0,6 ; 0 ; 0,5), lArm(−1,0 ; 0,6 ; −0,2), move −0,02/0,12) en 2 ticks (SNAP) → retour du pied en 3 ticks (body 0,2/−0,08, rLeg(0,3 ; 0 ; 0,12)) puis garde ultime en 8 ticks → **KICK_JAJANKEN_CHARGE** = garde ultime fixe pendant la charge → **KICK_JAJANKEN_PUNCH** = `JAJANKEN_STRIKE_EPIC`.

**Vue à la première personne** : tout bras est rendu à la main (le coup de pied ne montre pas la jambe) : PUNCH = recul de 0,18 puis sortie explosive, maintien, retour amorti ; CHARGE = bras qui recule après l'appui court ; JAJANKEN_READY = bras à l'écran en 3 ticks ; JAJANKEN_STRIKE = fente explosive.

---

## 10. Ce qui a changé aujourd'hui (24 déc.) — à connaître

- **22 h** : le plan de caméra du kick ne se lance plus que si le pied **touche** quelqu'un. Dans le vide, le coup est raté et mal timé : la jambe part, souffle de coup raté, recharge consommée, mais ni caméra, ni impact, ni bloc cassé (test CI `kickInTheVoidIsAMissAndStillCostsTheCooldown`).

1. **Coup de pied de base** : petite caméra du kick (voir 2.2), ciblage « au contact » même regard levé, incapacité de 12 ticks de la cible.
2. **Aura sauvage** (système d'aura agressive des mobs) : **supprimée** partout.
3. **Kick** : destruction en ligne droite fixe ; rien n'est cassé si le kick ne touche personne ; kick vers le haut qui traverse les blocs.
4. **Frappe chargée** : joueur figé pendant l'armement ; destruction en **cône** ; onde de choc en **disque** orienté dans l'axe du coup.
5. **Pierre (ancienne version)** : refonte visuelle (`GonAura`).

---

## 11. Gon côté mobs

- Les mobs « Gon » (enfant, adulte, zombies à kit Gon…) utilisent **les mêmes techniques** ; l'IA décide par distance (Pierre nouvelle version : 2,6 blocs ; Papier : 6,4 ; Kick & Jajanken : 3,5 ; Pierre ancienne et Ciseaux : portée libre), et pour le corps à corps de base par tirage : **kick** à ≤ 2,8 blocs (35 % par essai, puis 40 à 80 ticks de pause) ou **frappe chargée** à ≤ 3,2 blocs (25 % par essai, pause 100 à 180 ticks, maintenue 14–16 ticks = « parfaite », une fois sur cinq trop tôt = ratée).
- **Gon ultime** (`GonUltimeEntity`) : combat comme Gon enfant jusqu'à passer sous **30 % de ses PV** ; il devient alors **adulte** une seule fois pour toujours : toutes les stats ×3, **Nen 100**, maîtrises ≥ 80, aura et vie pleines, modèle `gon_adulte` plus grand ; la technique sélectionnée devient « Pierre sans retenue » ; explosion d'aura (160 particules dorées, rugissement du Warden, repousse tout dans 5 blocs). Sauvegardé en NBT (`HxhAdult`).
- Une **copie** d'un kit (mob de Minecraft qui porte les techniques de Gon) agit à **0,6 × la puissance** et **ne peut pas lancer d'ultime**.

---

## 12. Limites connues / non vérifié

- ⚠ Disque d'onde de choc et cône de la frappe chargée parfaite : testés par GameTest (blocs), **jamais vus** à l'image.
- ⚠ Aura de Gon en 1ʳᵉ personne sur ciel clair (peut saturer en blanc) et Pierre ultime après les derniers réglages.
- ⚠ Nouveau plan de caméra du coup de pied et incapacité de 0,6 s : à valider en jeu.
- Le texte de description de **Papier** parle de « 80 % » pour Gon (en réalité 90 %).
- Blocage du monde en **création de monde à 100 %** (hors Gon) : non reproduit, en attente des logs.

---

## 13. Annexe : catalogue exhaustif de ce qui apparaît à l'écran et dans les oreilles

Cette annexe liste chaque élément généré par les attaques de Gon. Les durées sont en ticks (20 ticks = 1 s). « t » désigne l'avancement de l'effet de 0 à 1.

### 13.1 Effets dessinés par le mod (rendu 3D côté client, sans texture)

| Effet | Durée | Forme exacte |
|---|---|---|
| **Étoile d'impact** (`IMPACT`) | 8 (sur une cible) ou 9 (à un point) | **14 + 2×taille pointes** : fines traînées lumineuses qui jaillissent d'un point (longueur 50 à 100 % de `min(0,8×taille×échelle ; 1,6 + 0,35×taille)`, une sur trois plus claire). Trois sphères translucides : bulle de choc (rayon `0,5×taille×échelle×(0,5 + 0,9 t)`, opacité 0,7), cœur clair qui rétrécit (0,3 × … × (1 − t), opacité 0,85), boule de feu qui gonfle (`(0,35 + 1,5 t)`, opacité 0,2). Échelle : 0,3 → 1,15 en 25 % du temps, puis 1,0. Opacité pleine jusqu'à 60 %, puis fondu. Le clair est la couleur mélangée à 30 % de blanc. |
| **Croissant** (`SLASH`) | 7 | Arc effilé de 14 segments qui balaie l'espace de −1,4 à +1,4 rad (orientation aléatoire selon la graine), deux tubes : large coloré (opacité 0,8) et fin clair. Utilisé par l'entaille des Ciseaux. |
| **Onde de choc au sol** (`SHOCKWAVE`) | 12 (sur une entité) ou 14 (à un point) | Anneau épais posé à 0,08 bloc du sol, rayon `taille × ease(1,2 t)`, épaisseur `0,07 + 0,05×taille×(1 − t)`, opacité `1 − t`, plus un **mur bas** (hauteur `0,35 (1 − t) + 0,05`, opacité 0,4 × (1 − t)). |
| **Disque d'onde de choc** (`STRIKE_WAVE`) | 14 | Disque dont la normale est la direction du coup (jamais posé au sol). Rayon `taille × 1,6 × ease(1,2 t)` ; centre = point d'impact + direction × `(0,5 + taille × 1,4 × ease)`. Anneau d'épaisseur `0,06 + 0,05×taille×(1 − t)` + face translucide (cylindre de 0,12 bloc, opacité 0,35 × (1 − t)). Utilisé par la frappe chargée parfaite (taille 2,5, or). |
| **Sphère d'éclat** (`BLAST_SPHERE`) | 4 | Flash doré : grossit pendant 2 ticks jusqu'à `taille × 0,8`, puis fond sur 2 ticks. Cœur `0xFFF0B0` (0,55 du rayon, opacité 0,55), coque `0xFFB020` (opacité 0,3), halo plat `0xFFC040` (1,3 × le rayon, opacité 0,35). Si la caméra est dedans : éclat doré de 0,3 pendant 2 ticks (jamais d'écran blanc prolongé). |
| **Éclats de bloc** (`DEBRIS`) | 26 | `max(4, nombre)` éclats de 3×4 facettes, rayon 0,05 à 0,12 bloc, couleur de la carte du bloc touché (un sur trois assombri de 25 %, les autres éclaircis de 8 %). Vitesse horizontale 0,06 à 0,18, vitesse verticale initiale 0,18 à 0,40, gravité 0,02 par tick², petit rebond au sol, rotation continue, fondu sur les 8 derniers ticks. |
| **Secousse du sol** (`QUAKE`) | `2 × rayon + 10` | Les blocs de surface (±2 blocs de hauteur) en anneaux de 1, 2, 3… blocs du centre se soulèvent puis retombent : retard de 1,6 tick par bloc de distance, durée 8 ticks, hauteur `sin(...) × (0,45 à 0,75) × (1 − 0,5 × d/(rayon+1))`, inclinés de ±25° × la hauteur. On dessine une copie du vrai bloc par-dessus. |
| **Image d'impact** (`IMPACT_FRAME`) | 16 | Le ralenti « arrêt sur image » du coup DÉVASTATEUR : attaquant et cible figés 16 ticks (voir 2.3). |
| **Éclat de libération** (`GON_BURST`) | 8 | Voir 7.3. |
| **Orbe de charge** (`CHARGE_ORB`) | durée de la charge | Voir 7.1 et 7.2. |
| **Plan de caméra du kick** (`KICK_CAM`) | 16 (14 + 8 de retour côté client) | Voir 2.2. |

### 13.2 Particules du jeu de base (envoyées par le serveur)

- **Pierre ancienne : explosion de la boule** (`NenProjectile.explode`), en plus des effets 3D :
  - 35 particules de **bloc** (90 pour l'ultime) à l'impact, dispersion 0,5 / 0,4 / 0,5, vitesse 0,25, du bloc touché (ou du dessous si l'impact est en l'air).
  - **POOF** : 24 (70 pour l'ultime), étalement horizontal `min(6 ; rayon × 0,6)` (`× 0,9` pour l'ultime), 0,25 en hauteur, vitesse 0,06, à 0,2 bloc au-dessus du point.
  - **CAMPFIRE_COSY_SMOKE** : le quart du nombre de POOF, étalement × 0,6, hauteur 0,2, vitesse 0,02, à 0,3 bloc au-dessus.
  - Impact : étoile `min(24 ; 2,5 + puissance/25)` à la couleur du type ; onde de choc au sol de rayon `rayon de souffle × 1,5` posée 0,5 bloc plus bas ; **ultime** : d'abord la sphère d'éclat (rayon = rayon de souffle), puis l'étoile et l'onde **2 ticks plus tard**. Classique : tout au même tick.
  - Pierre classique : les blocs autour **sautent** (`QUAKE`, rayon = rayon de souffle) mais ne sont pas détruits.
  - Projection des cibles : recul `min(4 ; 0,6 + puissance/60)`, saut `min(1,5 ; 0,3 + puissance/200)`.
- **Autres explosions de blocs** : 1 particule de bloc sur 3 détruits (jusqu'à 130), 3 particules par bloc, vitesse 0,12 (obus d'autres techniques, pas de Gon).
- Le reste des effets de Gon est dessiné par le mod ; aucune autre particule du jeu de base n'est émise par les coups de base, Ciseaux, Papier, la nouvelle Pierre et Kick & Jajanken.

### 13.3 Sons (tous `SoundSource.PLAYERS`, volume ; hauteur)

| Moment | Son | Vol. ; hauteur |
|---|---|---|
| Attaque basique : touche | `PLAYER_ATTACK_STRONG` | 0,9 ; 1,1 |
| Attaque basique : à vide | `PLAYER_ATTACK_NODAMAGE` | 0,9 ; 1,1 |
| Kick au contact | `PLAYER_ATTACK_KNOCKBACK` | 1 ; 0,8 |
| Kick dans le vide | `PLAYER_ATTACK_NODAMAGE` | 1 ; 0,8 |
| Frappe chargée (normale / parfaite) | `PLAYER_ATTACK_STRONG` / `PLAYER_ATTACK_CRIT` | 1 ; 1 |
| Impact DÉVASTATEUR (kick / frappe) | `GENERIC_EXPLODE` | 0,8 ; 1,4 |
| Tunnel : entrée dans la roche | `GENERIC_EXPLODE` (1 ; 1,2) + `ANVIL_LAND` (0,7 ; 0,5) | |
| Tunnel : traversée (un tick sur trois) | `GENERIC_EXPLODE` | 0,5 ; 1,6 |
| La cible projetée percute un autre mob (étoile 1,8 + onde 1,6) | `PLAYER_ATTACK_KNOCKBACK` (1 ; 0,6) + `GENERIC_EXPLODE` (0,4 ; 1,8) | |
| Cuvette au sol | `GENERIC_EXPLODE` (0,8 ; 1,2) + `ANVIL_LAND` (0,6 ; 0,5) | |
| Trou dans un mur | `GENERIC_EXPLODE` (0,7 ; 1,5) + `ANVIL_LAND` (0,5 ; 0,6) | |
| Début de charge (Pierre/Jajanken) | `BEACON_ACTIVATE` | 0,6 ; 1,6 (classique) ou 0,8 (sans retenue) |
| Charge Pierre : un carillon toutes les 12 ticks | `NOTE_BLOCK_CHIME` | 0,35 ; `0,6 + 1,2 × charge` |
| Charge interrompue | `BEACON_DEACTIVATE` | 0,7 ; 1,2 |
| Boule lancée | `GENERIC_EXPLODE` | 0,8 ; 1,4 |
| Boule : cible emportée | `PLAYER_ATTACK_STRONG` | 1 ; 0,6 |
| Nouvelle Pierre, frappe | `PLAYER_ATTACK_STRONG` (1,2 ; 0,6) + `GENERIC_EXPLODE` (0,7 ; 1,3, ultime 1,6 ; 0,7) | |
| Explosion de la boule (classique / ultime) | `GENERIC_EXPLODE` | 1,4 ; 0,8 |
| Ciseaux | `PLAYER_ATTACK_SWEEP` | 0,8 ; 1 |
| Papier | `FIREWORK_ROCKET_BLAST` (1 ; 0,6) + `BREEZE_WIND_CHARGE_BURST` (1 ; 0,8) | |
| Kick & Jajanken : départ | `PLAYER_ATTACK_SWEEP` | 0,8 ; 0,8 |
| Kick & Jajanken : début de charge | `BEACON_ACTIVATE` | 0,8 ; 0,8 |
| Kick & Jajanken : coup de pied | `PLAYER_ATTACK_KNOCKBACK` | 1,2 ; 0,7 |
| Kick & Jajanken : contact du poing | `PLAYER_ATTACK_STRONG` (1,4 ; 0,55) + `GENERIC_EXPLODE` (1,6 ; 0,7) | |
| Kick & Jajanken : impact au sol / fin du vol | `GENERIC_EXPLODE` (1,2 ; 1,0) ; cratère : `GENERIC_EXPLODE` (2 ; 0,6) + `ANVIL_LAND` (1 ; 0,5) | |

⚠ Les sons des coups de pied et de la frappe ont été relus dans le code le 25 décembre ; aucun n'a été écouté en jeu par moi.
