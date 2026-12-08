"""
Gon adulte (Gon-san, après le Serment contre Neferpitou) — même style que Gon enfant, mais proportions d'adulte
géant : épaules très larges, torse nu musclé, short vert déchiré, bottes vertes, et surtout la chevelure noire
qui monte très haut (presque une fois et demie la hauteur de la tête… en plusieurs fois) et retombe dans le dos.
Utilisé par le mob « Gon ultime » une fois transformé (voir mob/GonUltimeEntity).
"""
from __future__ import annotations

from chibi import FaceGrid, arched, lock
from geolib import Model, humanoid_animations, material, mix, rgb, shade
from gon import (BELT, BOOT, BOOT_DARK, BOOT_LIGHT, BUCKLE, BUCKLE_LIGHT, HAIR, LACE, LINE, SHORTS, SKIN, SOLE, cloth,
                 flat, hair_paint, strand_paint)

import gon as _gon
_gon.TIP_BOOST = False          # Gon adulte : cheveux très sombres, pas de teinte aux pointes

SKIN_SHADE = shade(SKIN, 0.82)
SKIN_DEEP = shade(SKIN, 0.7)
SHORTS_DARK = shade(SHORTS, 0.66)
IRIS = rgb('#3a1d0a')

# Proportions (px, pieds à 0)
HEAD_Y, HEAD = 33.0, (8.4, 8.8, 8.2)
TORSO = (17.0, 11.6, 8.6)       # épaules très larges, torse profond (silhouette massive)
WAIST_Y = 21.4
AX = 11.2                        # axe des bras
LX = 3.8                         # axe des jambes


def skin(k=1.0, grad=0.14):
    return material(shade(SKIN, k), grad=grad, noise=2, edge=0.86)


# ---------------------------------------------------------------------------------------------------------------
# Muscles peints (pectoraux, abdominaux, dos)

def torso_paint(ctx):
    skin()(ctx)
    f = FaceGrid(ctx)          # grille 66 × 60 sur la face
    if ctx.face == 'north':
        # pectoraux : ombre sous chaque pectoral, sillon central
        f.poly((4, 22, 31, 25, 31, 28, 4, 25), SKIN_SHADE)
        f.poly((62, 22, 35, 25, 35, 28, 62, 25), SKIN_SHADE)
        f.rect(32, 6, 34, 27, SKIN_SHADE)
        # abdominaux : 3 rangées de 2, ligne blanche centrale
        for row in range(3):
            y = 32 + row * 9
            f.rect(20, y, 31, y + 1, SKIN_SHADE)
            f.rect(35, y, 46, y + 1, SKIN_SHADE)
        f.rect(32, 28, 34, 58, SKIN_SHADE)
        # obliques
        f.poly((10, 30, 13, 30, 19, 60, 15, 60), SKIN_SHADE)
        f.poly((56, 30, 53, 30, 47, 60, 51, 60), SKIN_SHADE)
        f.rect(32, 54, 33, 55, SKIN_DEEP)     # nombril
    elif ctx.face == 'south':
        f.rect(32, 4, 34, 60, SKIN_SHADE)       # colonne
        f.poly((6, 18, 28, 24, 26, 26, 6, 21), SKIN_SHADE)   # omoplates
        f.poly((60, 18, 38, 24, 40, 26, 60, 21), SKIN_SHADE)
        f.poly((8, 34, 30, 50, 28, 52, 8, 38), SKIN_SHADE)   # dorsaux
        f.poly((58, 34, 36, 50, 38, 52, 58, 38), SKIN_SHADE)
    elif ctx.face in ('east', 'west'):
        f.poly((0, 30, 66, 22, 66, 26, 0, 34), SKIN_SHADE)


# ---------------------------------------------------------------------------------------------------------------
# Visage : adulte, regard sombre et déterminé (iris très foncé, paupières lourdes), sourcils épais froncés

def face_paint(ctx):
    material(SKIN, grad=0.06, noise=2, outline=False)(ctx)
    f = FaceGrid(ctx)
    f.rect(0, 54, 66, 60, shade(SKIN, 0.9))
    f.rect(0, 0, 66, 8, HAIR)
    f.rect(0, 8, 66, 10, shade(SKIN, 0.86))
    f.poly((0, 8, 6, 8, 0, 30), HAIR)
    f.poly((66, 8, 60, 8, 66, 30), HAIR)
    f.poly((8, 17, 28, 23, 28, 26, 8, 21), LINE)       # sourcils froncés
    f.poly((58, 17, 38, 23, 38, 26, 58, 21), LINE)
    for x0 in (11, 41):
        x1 = x0 + 14
        f.rect(x0, 27, x1, 36, (246, 244, 240))
        ix = x0 + (5 if x0 < 30 else 2)
        f.rect(ix, 28, ix + 7, 36, IRIS)
        f.rect(ix + 2, 30, ix + 5, 35, (8, 4, 2))
        f.rect(ix + 1, 29, ix + 2, 30, (230, 220, 210))
        f.rect(x0 - 1, 25, x1 + 1, 28, LINE)             # paupière lourde
        f.rect(x0 + 1, 37, x1 - 1, 37, SKIN_DEEP)
    f.rect(32, 40, 33, 46, SKIN_SHADE)                   # nez plus long
    f.rect(31, 46, 35, 47, SKIN_SHADE)
    f.rect(27, 51, 39, 51, rgb('#6a3a2a'))               # bouche serrée
    f.rect(18, 44, 21, 52, shade(SKIN, 0.9))             # pommettes marquées
    f.rect(45, 44, 48, 52, shade(SKIN, 0.9))


def head_paint(ctx):
    if ctx.face == 'north':
        face_paint(ctx)
        return
    skin(grad=0.08)(ctx)
    if ctx.face in ('east', 'west'):
        ctx.draw.rectangle([0, 0, ctx.w, int(ctx.h * 0.34)], fill=HAIR)
        ctx.draw.rectangle([int(ctx.w * 0.6), 0, ctx.w, ctx.h], fill=HAIR)
    elif ctx.face == 'south':
        ctx.draw.rectangle([0, 0, ctx.w, ctx.h], fill=HAIR)


def build_head(m):
    m.box('head', (0, 0), HEAD_Y, HEAD, head_paint, density=7)
    m.box('head', (0, 0), HEAD_Y - 1.6, (5.4, 2.0, 4.8), skin(0.95))           # cou épais
    for sx in (-1, 1):
        m.box('head', (sx * 4.5, 0.4), HEAD_Y + 2.8, (0.7, 2.0, 1.3), skin(0.95), density=7)
        # sourcils en relief
        m.cube('head', [sx * 1.9 - 1.4, HEAD_Y + 5.0, -HEAD[2] / 2 - 0.3], [2.8, 0.6, 0.34], flat(LINE, 0.9),
               pivot=[sx * 1.9, HEAD_Y + 5.3, -HEAD[2] / 2], rotation=[0, 0, -sx * 14])
    m.cube('head', [-0.4, HEAD_Y + 2.6, -HEAD[2] / 2 - 0.3], [0.8, 1.2, 0.34], skin(0.97))   # nez


# ---------------------------------------------------------------------------------------------------------------
# Cheveux : masse qui épouse le crâne, très grandes mèches qui montent très haut et vers l'arrière, longues
# mèches qui retombent dans le dos

STRANDS = []   # (nom, tronçons, longueur) des mèches animées, rempli par build_hair


def hair_idle(period=6.0, step=0.25):
    """animation.gon.hair_idle : mouvement permanent, lent et très rigide (énergie verticale, pas de physique).

    - Racines (<mèche>_0) : jamais animées → la base reste fixée au crâne.
    - Tronçons intermédiaires : oscillation angulaire très faible ; pointe (dernier tronçon) un peu plus mobile.
      Les rotations s'additionnent le long de la chaîne, donc l'amplitude croît naturellement vers la pointe.
    - Chaque mèche a sa phase, son axe (part avant/arrière vs gauche/droite) et une 2e harmonique propre :
      mouvement asymétrique, jamais uniforme, mais toujours lent (boucle parfaite de 6 s).
    - Pointe : très légère respiration d'étirement vertical (échelle Y 1 → 1,012) : les cheveux semblent
      continuer leur ascension sans que la silhouette change.
    N'anime que les tronçons <mèche>_1…n : hair_growth_root et les couches restent libres pour les animations
    à venir (voir docs/apparences-personnages.md, « Animations des cheveux »)."""
    import math
    import random
    rnd = random.Random(5)
    n = int(round(period / step))
    bones = {}
    for name, segs, length in STRANDS:
        phase = rnd.uniform(0, 2 * math.pi)
        phase2 = rnd.uniform(0, 2 * math.pi)
        axis = rnd.uniform(0.35, 0.65)
        amp = 0.45 + min(0.45, length / 120.0)       # degrés par tronçon (pointe), 0,45 à 0,9
        for k in range(1, segs):
            last = k == segs - 1
            a = amp * (k / (segs - 1)) ** 1.5           # milieu presque immobile, pointe un peu plus
            frames, scales = {}, {}
            for i in range(n + 1):
                t = i * step
                w = 2 * math.pi * t / period + phase + 0.5 * k      # léger retard d'un tronçon à l'autre
                wave = math.sin(w) + 0.3 * math.sin(2 * w + phase2)
                wave2 = math.cos(w) + 0.3 * math.cos(2 * w + phase2)
                key = f'{t:.2f}'
                frames[key] = [round(a * axis * wave, 3), 0.0, round(a * (1 - axis) * wave2, 3)]
                if last:
                    sy = 1 + 0.006 * (1 + math.sin(2 * math.pi * t / period + phase2))
                    scales[key] = [1.0, round(sy, 4), 1.0]
            bone = {'rotation': frames}
            if last:
                bone['scale'] = scales
            bones[f'{name}_{k}'] = bone
    return {'loop': True, 'animation_length': period, 'bones': bones}


def mk(lit):
    return lambda t: strand_paint(t, lit)


def build_hair(m):
    top = HEAD_Y + HEAD[1]
    # Rig des cheveux (animation) :
    #   hair_root          base fixe (calotte, frange) — enfant de head
    #   └ hair_growth_root déploiement / croissance (transformation) — échelle et translation globales
    #     ├ hair_back      couche arrière
    #     ├ hair_core      cœur (masse centrale + mèches du milieu)
    #     └ hair_front     couche avant
    # Chaque mèche est une chaîne d'os <nom>_0 (base), <nom>_1… (milieu), dernier (pointe), pivot à son origine.
    m.bone('hair_root', [0, top, 0], 'head')
    m.bone('hair_growth_root', [0, top, 0], 'hair_root')
    for layer in ('hair_back', 'hair_core', 'hair_front'):
        m.bone(layer, [0, top, 0], 'hair_growth_root')
    cap = hair_paint(0.05)
    m.cube('hair_root', [-4.2, top - 2.0, -4.2], [8.4, 2.6, 8.4], cap)
    m.cube('hair_root', [-3.6, top + 0.4, -3.4], [7.2, 1.4, 6.8], hair_paint(0.12))
    m.cube('hair_root', [-4.2, HEAD_Y + 1.0, 1.2], [8.4, 5.4, 3.2], cap)
    for sx in (-1, 1):
        m.cube('hair_root', [sx * 4.1 - 0.5, top - 3.4, -3.0], [1.0, 1.8, 4.4], cap)
    # Colonne de Gon adulte (2e passe) : chevelure qui s'étire vers le ciel. Base plus volumineuse (racines évasées
    # qui penchent vers l'extérieur puis se redressent), partie intermédiaire plus étroite, sommet irrégulier.
    # Trois plans : masse centrale sombre, mèches secondaires en retrait (plus sombres), mèches de premier plan
    # (un peu plus claires, qui débordent du contour). Mèches longitudinales de section presque constante
    # (taper_pow faible), légèrement courbées et déjetées, longueurs variées ; quelques-unes s'étirent bien plus
    # haut que les autres.
    # Dernière passe : des cheveux qui « coulent » vers le ciel, comme une flamme noire. Base large (couronne de
    # mèches qui partent du crâne en s'évasant puis se redressent et rentrent vers l'axe), corps qui s'affine en
    # montant, cœur de mèches très hautes. Chaque mèche : base plus épaisse, pointe effilée, courbure continue
    # (inclinaison vers l'extérieur à la racine, puis virage vers l'axe sur toute sa longueur). Trois plans :
    # arrière (sombre), centre, avant (reflets vert très foncé). Rien de rayonnant : toutes montent.
    import math
    import random
    rnd = random.Random(23)
    m.cube('hair_core', [-3.0, top - 1.2, -2.3], [6.0, 22.0, 4.6], hair_paint(-0.16))      # cœur dense (caché)
    m.cube('hair_core', [-2.2, top + 20.0, -1.6], [4.4, 10.0, 3.2], hair_paint(-0.16))

    def flow(name, x, z, y0, L, W, lean, bend, lit, segs, flat=0.8, twist=0.0, tip=0.05):
        """Mèche ascendante : penche de `lean` degrés vers l'extérieur à la racine (direction du point (x, z)),
        puis tourne de `bend` degrés vers l'axe le long de la mèche (bend > lean : elle finit par rentrer)."""
        x, z = x * 1.12, z * 1.16
        r = math.hypot(x, z) or 1.0
        ux, uz = x / r, z / r
        rz, rx = -lean * ux, lean * uz
        curve = (-bend * uz, -bend * ux)
        layer = 'hair_front' if z < -1.5 else 'hair_back' if z > 1.5 else 'hair_core'
        # faisceaux plus épais (pas des aiguilles), légèrement ondulés (torsion), pointe effilée
        lock(m, name, [x, y0, z], L, W * 1.8, rx + rnd.uniform(-1.5, 1.5), rz + rnd.uniform(-1.5, 1.5), mk(lit),
             ry=twist + rnd.uniform(-14, 14), flat=flat * 0.85, curve=(curve[0] + rnd.uniform(-6, 6), curve[1] + rnd.uniform(-6, 6)), segs=segs, root=1.3, tip=tip, taper_pow=0.42,
             skew=rnd.uniform(-0.05, 0.05), belly=1.08, parent=layer)
        STRANDS.append((name, segs, L))

    # (x, z, longueur, largeur, inclinaison racine, virage, éclairage)
    core = [   # cœur : les plus hautes, presque verticales
        (-0.6, -0.8, 72, 3.2, 2, 3, 0.2), (1.0, 0.4, 66, 3.0, 3, 4, 0.14), (-1.2, 1.2, 62, 3.0, 3, 4, 0.06),
        (0.6, -1.8, 68, 2.8, 3, 4, 0.26), (1.8, 1.8, 58, 2.8, 4, 6, 0.04), (-2.0, -0.2, 64, 2.8, 4, 6, 0.16),
    ]
    middle = [   # anneau intermédiaire : s'inclinent un peu vers l'extérieur puis rentrent vers l'axe
        (-3.2, -2.4, 54, 2.8, 7, 12, 0.24), (-0.8, -3.4, 60, 3.0, 6, 10, 0.3), (1.8, -3.2, 52, 2.8, 7, 12, 0.28),
        (3.4, -1.6, 48, 2.6, 8, 14, 0.18), (3.6, 1.2, 56, 2.8, 7, 12, 0.08), (2.4, 3.2, 50, 2.8, 8, 13, 0.0),
        (-0.2, 3.6, 58, 3.0, 6, 10, -0.04), (-2.6, 3.0, 46, 2.6, 8, 14, -0.02), (-3.8, 0.8, 52, 2.8, 7, 12, 0.1),
        (-3.6, -1.0, 44, 2.6, 9, 15, 0.2),
    ]
    outer = [   # couronne de base : partent du pourtour du crâne en s'évasant (volume), puis se redressent
        (-4.4, -2.8, 34, 2.6, 16, 26, 0.22), (-1.8, -4.0, 30, 2.4, 14, 24, 0.28), (2.6, -3.8, 36, 2.6, 15, 25, 0.24),
        (4.5, -2.2, 30, 2.4, 17, 28, 0.14), (4.6, 0.8, 40, 2.6, 15, 25, 0.06), (4.0, 3.2, 32, 2.4, 16, 27, -0.02),
        (1.2, 4.2, 38, 2.6, 14, 23, -0.06), (-1.8, 4.2, 34, 2.6, 15, 25, -0.04), (-4.0, 2.8, 42, 2.6, 15, 25, 0.0),
        (-4.7, 0.2, 36, 2.4, 17, 28, 0.12),
    ]
    fillers = [   # mèches secondaires plus courtes entre les grandes
        (-2.4, -1.6, 22, 2.2, 6, 9, 0.18), (2.6, -0.4, 18, 2.0, 7, 10, 0.12), (0.4, 2.4, 24, 2.2, 5, 8, 0.02),
        (-1.0, -2.8, 16, 2.0, 8, 12, 0.3), (3.0, 2.4, 20, 2.0, 8, 12, 0.04), (-3.0, 1.8, 18, 2.0, 8, 12, 0.06),
        (1.4, -2.6, 26, 2.2, 6, 9, 0.24), (-0.6, 3.4, 15, 2.0, 9, 13, -0.04),
    ]
    wisps = [   # quelques mèches fines qui s'étirent nettement plus haut que les autres
        (0.2, 0.2, 80, 1.8, 1, 2, 0.18), (-1.6, 0.8, 75, 1.6, 2, 3, 0.1), (1.6, -0.8, 77, 1.6, 2, 3, 0.22),
    ]
    for i, (x, z, L, W, lean, bend, lit) in enumerate(outer):
        front = z < -2.5          # au-dessus du front : plus haut et moins penchées (le visage reste dégagé)
        if front:
            z, lean, bend = max(z, -3.3), lean * 0.5, bend * 0.6
        flow(f'fo_{i}', x, z, (top - 1.0) if front else (top - 2.6 - rnd.uniform(0, 1.4)), L, W, lean,
             bend - 6, lit, 3, flat=0.75,
             twist=rnd.uniform(-12, 12), tip=0.06)
    for i, (x, z, L, W, lean, bend, lit) in enumerate(middle):
        flow(f'fm_{i}', x, z, top - 1.4 - rnd.uniform(0, 1.0), L, W, lean, bend - 4, lit, 4,
             twist=rnd.uniform(-10, 10))
    for i, (x, z, L, W, lean, bend, lit) in enumerate(core):
        flow(f'fc_{i}', x, z, top - 0.6, L, W, lean, bend, lit, 4, twist=rnd.uniform(-8, 8), tip=0.04)
    for i, (x, z, L, W, lean, bend, lit) in enumerate(fillers):
        flow(f'ff_{i}', x, z, top - 0.8, L, W, lean, bend, lit, 2, twist=rnd.uniform(-15, 15), tip=0.08)
    for i, (x, z, L, W, lean, bend, lit) in enumerate(wisps):
        flow(f'fw_{i}', x, z, top - 0.4, L, W, lean, bend, lit, 4, flat=0.9, tip=0.03)
    for name, x, z, L, W, rz, arc, sk, rxb, lt in (('ab_1', -2.6, -4.2, 2.8, 3.2, -22, 10, 0.12, 166, 0.14),
                                                    ('ab_2', -0.4, -4.45, 3.6, 3.4, -6, 12, -0.06, 170, 0.24),
                                                    ('ab_3', 1.8, -4.25, 2.2, 3.0, 14, 8, 0.1, 176, 0.1),
                                                    ('ab_4', 3.4, -4.4, 2.8, 2.6, 28, 10, -0.12, 166, 0.18)):
        lock(m, name, [x, top + 0.2, z], L, W, rxb, rz, mk(lt), flat=0.5, curve=(-arc, arc * (1 if rz > 0 else -1) * 0.5),
             segs=2, root=1.15, tip=0.1, skew=sk, parent='hair_root')


# ---------------------------------------------------------------------------------------------------------------
# Corps : torse nu musclé, épaules très larges, bras épais, short vert déchiré, ceinture, bottes vertes

def build_body(m):
    tw, th, td = TORSO
    m.box('torso', (0, 0), WAIST_Y - 0.4, (tw - 4.0, th, td - 1.8), torso_paint)             # torse (taille plus fine)
    m.box('torso', (0, 0), WAIST_Y + 4.2, (tw, th - 4.2, td), torso_paint)              # cage thoracique / épaules
    m.box('torso', (0, -0.2), WAIST_Y + 6.2, (tw - 3.6, 3.8, td + 0.8), torso_paint)     # pectoraux en relief
    for sx in (-1, 1):                                                                 # trapèzes
        m.cube('torso', [sx * 4.4 - 2.8, WAIST_Y + th - 0.8, -2.8], [5.6, 2.6, 5.6], skin(0.96),
               pivot=[sx * 4.4, WAIST_Y + th, 0], rotation=[0, 0, -sx * 22])                  # trapèzes larges
        m.cube('torso', [sx * (tw / 2) - (1.2 if sx > 0 else 0.4), WAIST_Y + 3.0, -td / 2 + 0.6], [1.6, th - 5.0, td - 1.2],
               skin(0.9), pivot=[sx * tw / 2, WAIST_Y + 6, 0], rotation=[0, 0, sx * 10])         # dorsaux évasés
        m.cube('torso', [sx * 2.2 - 2.0, WAIST_Y + 6.2, -td / 2 - 0.45], [4.0, 0.4, 0.4], skin(0.72))   # ombre sous les pecs
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * AX
        m.box(f'{side}_arm', (cx, 0), 26.2, (7.0, 6.0, 7.0), skin(0.98))                 # deltoïde
        m.box(f'{side}_arm', (cx, 0), 22.4, (6.0, 4.8, 6.0), skin())                     # biceps / triceps
        m.box(f'{side}_arm', (cx, -0.6), 23.2, (4.4, 3.2, 0.8), skin(1.04))              # relief du biceps
        m.box(f'{side}_forearm', (cx, 0), 15.6, (5.4, 6.8, 5.4), skin(0.97))
        m.box(f'{side}_forearm', (cx, 0), 15.6, (5.6, 1.4, 5.6), cloth(shade(BOOT, 0.9), seed=40))   # bande au poignet
        m.box(f'{side}_hand', (cx, 0), 12.0, (4.8, 3.6, 4.8), skin(0.98))
    # ceinture + boucle
    m.box('body', (0, 0), 19.8, (tw - 2.4, 1.5, td - 0.6), flat(BELT, 0.85))
    m.box('body', (0, -(td - 0.6) / 2 - 0.1), 19.7, (2.4, 1.7, 0.3), flat(BUCKLE, 0.9))
    m.box('body', (0, -(td - 0.6) / 2 - 0.25), 20.1, (1.1, 0.9, 0.2), flat(BUCKLE_LIGHT, 0.95))
    shorts = cloth(SHORTS, shade(SHORTS, 1.1), SHORTS_DARK, ao_top=0.2, folds=3, seed=41)
    m.box('body', (0, 0), 16.6, (tw - 2.4, 3.4, td - 0.9), shorts)
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * LX
        m.box(f'{side}_leg', (cx, 0), 12.6, (7.4, 6.6, 7.6), shorts)
        # bas déchiré : dents de tissu de longueurs différentes
        for k, (dx, dz, h) in enumerate(((-2.2, -2.6, 1.6), (-0.6, -2.7, 0.9), (1.2, -2.6, 1.9), (2.3, -1.0, 1.2),
                                         (2.3, 1.4, 1.7), (0.4, 2.7, 1.0), (-1.6, 2.6, 1.8), (-2.4, 0.6, 1.1))):
            m.cube(f'{side}_leg', [cx + dx - 0.55, 12.6 - h, dz - 0.3], [1.1, h, 0.6],
                   cloth(shade(SHORTS, 0.92 - 0.04 * (k % 3)), seed=42 + k))
        m.box(f'{side}_leg', (cx, 0), 11.6, (6.0, 1.2, 6.0), skin(0.92))                 # genou
        m.box(f'{side}_shin', (cx, 0), 7.6, (5.6, 4.2, 5.6), skin(0.96))                 # mollet
        boot = cloth(BOOT, BOOT_LIGHT, BOOT_DARK, ao_bottom=0.15, folds=1, seed=43)
        m.box(f'{side}_shin', (cx, 0.1), 2.0, (5.8, 5.8, 5.8), boot)
        m.box(f'{side}_shin', (cx, 0.1), 7.2, (6.2, 0.9, 6.2), cloth(BOOT_LIGHT, BOOT, BOOT_DARK, seed=44))   # revers
        m.box(f'{side}_shin', (cx, -0.7), 0.6, (5.8, 2.0, 7.4), boot)                    # pied
        m.box(f'{side}_shin', (cx, -3.8), 0.6, (5.4, 1.6, 1.2), cloth(BOOT_LIGHT, seed=45))
        m.box(f'{side}_shin', (cx, -0.7), 0.0, (6.1, 0.7, 7.8), flat(SOLE, 0.9))
        for k in range(3):
            m.cube(f'{side}_shin', [cx - 1.1, 3.0 + k * 1.2, -2.97], [2.2, 0.24, 0.14], flat(LACE, 0.95))


def build():
    STRANDS.clear()
    m = Model('gon_adulte', density=4, tex_width=1024)
    m.bone('body', [0, 19.0, 0])
    m.bone('torso', [0, WAIST_Y, 0], 'body')
    m.bone('head', [0, HEAD_Y, 0], 'torso')
    for side, sx in (('right', -1), ('left', 1)):
        m.bone(f'{side}_arm', [sx * AX, 30.6, 0], 'torso', rotation=[0, 0, -sx * 5])
        m.bone(f'{side}_forearm', [sx * AX, 22.2, 0], f'{side}_arm')
        m.bone(f'{side}_hand', [sx * AX, 15.6, 0], f'{side}_forearm')
        m.bone('item_main' if side == 'right' else 'item_off', [sx * AX, 12.6, -1.4], f'{side}_hand')
        m.bone(f'{side}_leg', [sx * LX, 19.0, 0], 'body', rotation=[0, 0, -sx * 3])
        m.bone(f'{side}_shin', [sx * LX, 11.6, 0], f'{side}_leg', rotation=[0, -sx * 8, 0])
    build_head(m)
    build_hair(m)
    build_body(m)
    m.animations = humanoid_animations(arm_swing=24, leg_swing=26, breath=2.0)
    m.animations['animation.gon.hair_idle'] = hair_idle()
    return m


if __name__ == '__main__':
    build().save()
