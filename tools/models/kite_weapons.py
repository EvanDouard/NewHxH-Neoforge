"""
Les dix armes de Crazy Slots de Kite — modèles GeckoLib `summon_kw_<arme>` (tenus en main, repère : la prise est à
l'origine, l'avant de l'arme regarde vers -Z, le haut vers +Y ; 16 px = 1 bloc).

Chaque arme a ses animations : `appear` (elle se matérialise dans un éclat), `idle` (légère oscillation) et `attack`
(le geste propre à l'arme, joué quand la technique est lancée).
"""
from __future__ import annotations

import math
import sys

from geolib import Model, material, rgb, shade, mix, FaceCtx
from kitekit import bezier, chain, steel, blade_edge, wood, leather, painted
from summon_clown import mat, stripe, G, WHITE, RED, PINK, BLUE, YELLOW, ORANGE, INK, GOLD

STEEL = '#c9d1da'
DARK = '#2c3038'
BRASS = '#d9a82e'


def kfs(d):
    return {('%.2f' % t): v for t, v in d.items()}


def new(name, px=10, yoff=12, canvas=(320, 560), density=8):
    m = Model('summon_kw_' + name, density=density, tex_width=512)
    m.px, m.yoff, m.canvas = px, yoff, canvas
    m.bone('weapon', [0, 0, 0])
    return m


def std_anims(m, attack, appear_len=0.6, idle_amp=1.5, extra_bones=None):
    spin = {'rotation': kfs({0: [0, -540, 0], appear_len * 0.7: [0, 0, 0]})}
    m.animations = {
        'appear': {'loop': False, 'animation_length': appear_len, 'bones': {'weapon': {
            'scale': kfs({0: [0.05, 0.05, 0.05], appear_len * 0.5: [1.25, 1.25, 1.25], appear_len * 0.75: [0.94, 0.94, 0.94], appear_len: [1, 1, 1]}),
            **spin}}},
        'idle': {'loop': True, 'animation_length': 2.4, 'bones': {'weapon': {
            'position': kfs({0: [0, 0, 0], 1.2: [0, 0.5, 0], 2.4: [0, 0, 0]}),
            'rotation': kfs({0: [0, 0, 0], 0.6: [0, 0, idle_amp], 1.8: [0, 0, -idle_amp], 2.4: [0, 0, 0]})}}},
        'attack': attack,
    }


# ===============================================================================================================
# 2 : la faux (Silent Waltz) — manche noir, lame argentée immense en croissant

def scythe():
    m = new('scythe', px=7, yoff=14, canvas=(420, 640))
    m.bone('blade', [0, 36, 0], 'weapon')
    # manche : bois sombre, bagues de laiton, poignée gainée de cuir rose, talon ferré
    m.cube('weapon', [-1.4, -12, -1.4], [2.8, 50, 2.8], wood('#241a1c', 0.7, seed=2), density=8)
    m.cube('weapon', [-1.5, -3, -1.5], [3.0, 11, 3.0], leather('#7a2a4a', '#e8c8a0'))
    for y in (-3.4, 7.4, 21):
        m.cube('weapon', [-1.6, y, -1.6], [3.2, 1.0, 3.2], mat(BRASS, 1.0))
    m.cube('weapon', [-1.3, -13.4, -1.3], [2.6, 2.0, 2.6], steel(DARK))
    m.cube('weapon', [-0.5, -16.0, -0.5], [1.0, 2.6, 1.0], steel(STEEL))                 # pointe du talon
    # douille et collerette à la jonction de la lame
    m.cube('blade', [-2.0, 33.0, -2.0], [4.0, 3.0, 4.0], mat(BRASS, 1.05))
    m.cube('blade', [-2.4, 35.8, -2.4], [4.8, 1.2, 4.8], mat(BRASS, 0.9))
    m.cube('blade', [-1.3, 36.5, -3.2], [2.6, 3.0, 2.0], steel(DARK))
    # lame : croissant long, solide (une chaîne le long de la ligne médiane, large près de la douille, effilée en pointe),
    # dos épais en acier sombre, fil clair sur le bord concave
    mid = bezier((0, 36.5, -3), (0, 50.0, -17), (0, 37.0, -45), 20)
    chain(m, 'blade', mid, (2.0, 0.5), blade_edge('#e9eef4', '#ffffff', '#9aa4b0'), thick=(8.0, 0.8), plane='yz', overlap=0.8)
    back = bezier((0, 39.5, -3), (0, 53.5, -17), (0, 37.6, -45.4), 20)
    chain(m, 'blade', back, (2.8, 0.7), steel('#6c7684', seed=4), thick=(1.6, 0.6), plane='yz', overlap=0.8)
    for i in range(4):                                                                      # rivets du dos
        x, y, z = back[2 + i * 3]
        y += 0.4
        m.cube('blade', [-0.5, y + 0.6, z - 0.5], [1.0, 0.8, 1.0], mat(BRASS, 1.1))
    
    std_anims(m, {'loop': False, 'animation_length': 1.4, 'bones': {
        'weapon': {'rotation': kfs({0: [0, 0, 0], 0.3: [-10, 60, 0], 0.9: [0, 900, 0], 1.3: [0, 1080, 0], 1.4: [0, 1080, 0]}),
                   'position': kfs({0: [0, 0, 0], 0.3: [0, 2, 0], 1.3: [0, 0, 0]})},
        'blade': {'scale': kfs({0: [1, 1, 1], 0.3: [1, 1, 1], 0.6: [2.0, 1.45, 2.0], 1.1: [2.0, 1.45, 2.0], 1.4: [1, 1, 1]})}}})
    m.views = [(-35, -12, '3/4', None), (-90, -4, 'profil', None), (0, -4, 'face', None), (180, -4, 'dos', None),
               (-60, -60, 'dessus', None)]
    return m


# ===============================================================================================================
# 3 : la massue (tête de clown cloutée)

def mace():
    m = new('mace', px=11, yoff=12, canvas=(320, 560))
    m.bone('head', [0, 24, 0], 'weapon')
    m.cube('weapon', [-1.5, -10, -1.5], [3.0, 34, 3.0], wood('#4a2c18', 0.72, seed=9))
    m.cube('weapon', [-2.0, -4, -2.0], [4.0, 12, 4.0], leather('#2a2030', '#d9b86a'))
    m.cube('weapon', [-2.4, -11, -2.4], [4.8, 2.2, 4.8], mat(BRASS, 0.95))                 # pommeau
    m.cube('weapon', [-1.4, -13, -1.4], [2.8, 2.0, 2.8], mat(RED, 1.0))
    # collerette à volants sous la tête
    for i in range(10):
        c = WHITE if i % 2 else PINK
        m.cube('head', [-2.2, 21.4, -5.4], [4.4, 1.8, 2.6], mat(c, 1.0), pivot=[0, 22.3, 0], rotation=[0, i * 36, 0])
    # tête ronde : cubes croisés (≈ sphère), visage de clown peint sur l'avant, clous en pointes
    def face(ctx):
        mat(PINK, 1.0)(ctx)
        if ctx.face == 'north':
            g = G(ctx, 11, 11)
            g.ell(0.5, 0.5, 10.5, 10.5, WHITE, INK, 2)
            for sx in (-1, 1):
                g.ell(5.5 + sx * 2.4 - 1.2, 2.8, 5.5 + sx * 2.4 + 1.2, 4.8, BLUE)
                g.ell(5.5 + sx * 2.4 - 0.5, 3.3, 5.5 + sx * 2.4 + 0.5, 4.3, INK)
                g.ell(5.5 + sx * 3.8 - 1.0, 5.2, 5.5 + sx * 3.8 + 1.0, 6.8, PINK)
            g.ell(4.3, 5.0, 6.7, 7.2, RED)
            g.poly([(2.2, 7.8), (5.5, 9.8), (8.8, 7.8), (5.5, 8.7)], RED)
    m.cube('head', [-5.0, 24.0, -5.0], [10, 10, 10], mat(PINK, 1.0), density=10)
    m.cube('head', [-6.0, 25.0, -4.0], [12, 8, 8], mat(PINK, 0.95))
    m.cube('head', [-4.0, 24.0, -6.0], [8, 10, 12], face, density=10)
    m.cube('head', [-4.0, 23.0, -4.0], [8, 12, 8], mat(PINK, 0.92))
    for i, (x, y, z, r) in enumerate(((-7.2, 29, 0, (0, 0, 20)), (7.2, 29, 0, (0, 0, -20)), (0, 29, 6.8, (20, 0, 0)), (0, 33.4, -6.0, (-60, 0, 0)),
                                       (0, 36.5, 0, (0, 0, 0)), (-5.4, 34, -4, (-30, 0, 30)), (5.4, 34, -4, (-30, 0, -30)),
                                       (-5.4, 34, 4, (30, 0, 30)), (5.4, 34, 4, (30, 0, -30)), (0, 22.3, 0, (0, 0, 0)))):
        m.cube('head', [x - 1.0, y - 1.2, z - 1.0], [2.0, 2.4, 2.0], steel(STEEL, seed=i), pivot=[x, y, z], rotation=list(r))
        m.cube('head', [x - 0.5, y + 0.8, z - 0.5], [1.0, 1.2, 1.0], steel('#ffffff', seed=i + 3), pivot=[x, y, z], rotation=list(r))
    # bande métallique et pompons pendants
    m.cube('head', [-5.4, 28.2, -5.4], [10.8, 1.2, 10.8], steel(BRASS))
    for sx in (-1, 1):
        m.cube('head', [sx * 4.4 - 0.5, 19.0, 0.0], [1.0, 3.0, 1.0], mat(YELLOW, 1.0))
        m.cube('head', [sx * 4.4 - 1.2, 17.0, -0.7], [2.4, 2.4, 2.4], mat(RED, 1.0))
    std_anims(m, {'loop': False, 'animation_length': 1.0, 'bones': {
        'weapon': {'rotation': kfs({0: [0, 0, 0], 0.25: [-110, 0, 0], 0.4: [-110, 0, 0], 0.55: [55, 0, 0], 0.8: [40, 0, 0], 1.0: [0, 0, 0]}),
                   'position': kfs({0: [0, 0, 0], 0.25: [0, 3, 3], 0.55: [0, -2, -4], 1.0: [0, 0, 0]})},
        'head': {'scale': kfs({0: [1, 1, 1], 0.55: [1.25, 1.25, 1.25], 0.8: [1, 1, 1]})}}})
    m.views = [(-35, -12, '3/4', None), (-90, -4, 'profil', None), (0, -4, 'face', None), (180, -4, 'dos', None),
               (-60, -60, 'dessus', None)]
    return m


# ===============================================================================================================
# 4 : la carabine (canon long et fin, silencieux, grosse crosse, lunette)

def rifle():
    m = new('rifle', px=9, yoff=14, canvas=(520, 460))
    m.bone('gun', [0, 0, 0], 'weapon')
    D, ST, WD = '#2a2e36', '#5c6470', '#6b3f22'
    # culasse (boîtier) et canon
    m.cube('gun', [-1.7, -1.2, -6.0], [3.4, 4.6, 12.0], steel(ST, seed=1))
    m.cube('gun', [-1.9, 3.0, -5.0], [3.8, 0.8, 9.0], steel(D, seed=2))                    # rail supérieur
    m.cube('gun', [-1.0, 0.8, -26.0], [2.0, 2.0, 20.6], steel(D, seed=3))                  # canon long
    m.cube('gun', [-1.9, -0.2, -34.5], [3.8, 3.8, 9.5], steel('#1b1e24', seed=5))          # silencieux
    for k in range(5):
        m.cube('gun', [-2.1, -0.4, -33.8 + k * 1.8], [4.2, 4.2, 0.5], steel('#3a404a', seed=6))
    m.cube('gun', [-1.2, 0.6, -35.2], [2.4, 2.4, 0.8], mat(INK, 1.0))                      # sortie du silencieux
    # garde-main en bois et bipied
    m.cube('gun', [-2.0, -0.4, -22.0], [4.0, 4.4, 11.0], wood(WD, 0.7, seed=4))
    m.cube('gun', [-2.3, -0.8, -23.0], [4.6, 1.0, 1.2], steel(ST))
    m.cube('gun', [-2.3, -0.8, -12.4], [4.6, 1.0, 1.2], steel(ST))
    for sx in (-1, 1):
        m.cube('gun', [sx * 2.0 - 0.3, -4.2, -17.6], [0.6, 4.2, 0.6], steel(D), pivot=[sx * 2.0, -0.4, -17.6], rotation=[0, 0, sx * 20])
    # lunette
    m.cube('gun', [-1.2, 5.0, -4.0], [2.4, 1.0, 1.2], steel(D))
    m.cube('gun', [-1.2, 5.0, 1.6], [2.4, 1.0, 1.2], steel(D))
    m.cube('gun', [-1.5, 6.0, -8.0], [3.0, 3.0, 14.0], steel('#1d2026', seed=7))
    m.cube('gun', [-2.2, 5.6, -9.4], [4.4, 3.8, 2.4], steel('#2a2e36', seed=8))
    m.cube('gun', [-2.0, 5.8, 5.0], [4.0, 3.4, 2.2], steel('#2a2e36', seed=9))
    m.cube('gun', [-1.4, 6.2, -9.6], [2.8, 2.6, 0.4], material('#6fc3ff', grad=0.3, noise=1))   # lentille bleutée
    # chargeur courbe, pontet, poignée
    mag = bezier((0, -0.8, -1.5), (0, -6.0, -2.0), (0, -9.0, -4.0), 5)
    chain(m, 'gun', mag, (3.0, 3.0), steel(D, seed=11), thick=(3.2, 3.2), plane='yz', overlap=0.4)
    m.cube('gun', [-1.4, -2.4, 4.0], [2.8, 2.0, 2.2], steel(ST))
    m.cube('gun', [-0.6, -1.0, 1.4], [1.2, 0.5, 3.0], steel(D))                              # pontet
    m.cube('gun', [-0.6, -1.0, 1.0], [1.2, 2.2, 0.5], steel(D))
    m.cube('gun', [-0.6, -4.5, 4.0], [1.2, 3.6, 0.5], steel(D))
    grip = bezier((0, -0.2, 3.0), (0, -4.0, 4.0), (0, -8.0, 6.0), 4)
    chain(m, 'gun', grip, (3.0, 3.6), leather('#2a1c1c', '#e8c8a0'), thick=(3.0, 3.6), plane='yz')
    # crosse : large, évidée (trou du pouce), joue rembourrée, talon rose
    stock = bezier((0, 3.0, 5.0), (0, 1.5, 12.0), (0, -3.0, 20.0), 8)
    chain(m, 'gun', stock, (3.4, 3.4), wood(WD, 0.7, seed=6), thick=(6.0, 9.0), plane='yz', overlap=0.5)
    m.cube('gun', [-1.9, 3.6, 8.0], [3.8, 1.4, 8.0], leather('#1f1a22', '#c8b48a'))          # appuie-joue
    m.cube('gun', [-2.2, -7.5, 19.0], [4.4, 9.0, 1.6], mat(PINK, 0.95))                      # plaque de crosse
    m.cube('gun', [-2.2, -7.5, 19.0], [4.4, 1.6, 1.8], mat(RED, 1.0))
    m.cube('gun', [-1.0, 1.5, 6.6], [2.0, 0.8, 2.0], steel(BRASS))                           # pièce dorée / numéro 4
    # levier d'armement
    m.cube('gun', [2.0, 0.4, 0.5], [2.4, 0.9, 0.9], steel(ST))
    m.cube('gun', [4.2, -0.2, 0.0], [1.8, 1.8, 1.8], mat(RED, 1.0))
    # bandoulière : deux anneaux
    m.cube('gun', [-0.6, -3.0, -8.8], [1.2, 1.2, 1.2], steel(BRASS))
    m.cube('gun', [-0.6, -1.0, 14.4], [1.2, 1.2, 1.2], steel(BRASS))
    std_anims(m, {'loop': False, 'animation_length': 1.1, 'bones': {
        'gun': {'rotation': kfs({0: [0, 0, 0], 0.05: [-7, 0, 0], 0.2: [0, 0, 0], 0.3: [-7, 0, 0], 0.45: [0, 0, 0], 0.6: [-8, 0, 0], 0.85: [0, 0, 0]}),
                'position': kfs({0: [0, 0, 0], 0.05: [0, 0, 3], 0.2: [0, 0, 0], 0.3: [0, 0, 3], 0.45: [0, 0, 0], 0.6: [0, 0, 3.4], 0.85: [0, 0, 0]})}}}, idle_amp=0.8)
    m.views = [(-55, -14, '3/4', None), (-90, -4, 'profil', None), (-20, -50, 'dessus', None), (180, -4, 'arrière', None),
               (0, -4, 'face', None)]
    return m


VIEWS = [(-35, -12, '3/4', None), (-90, -4, 'profil', None), (0, -4, 'face', None), (180, -4, 'dos', None), (-60, -60, 'dessus', None)]


def _swing(rot_keys, pos_keys=None, length=1.0, extra=None):
    b = {'weapon': {'rotation': kfs(rot_keys)}}
    if pos_keys:
        b['weapon']['position'] = kfs(pos_keys)
    if extra:
        b.update(extra)
    return {'loop': False, 'animation_length': length, 'bones': b}


# 1 : sceptre de bouffon
def scepter():
    m = new('scepter', px=10, yoff=10, canvas=(320, 520))
    m.bone('head', [0, 26, 0], 'weapon')
    m.cube('weapon', [-1.2, -8, -1.2], [2.4, 34, 2.4], wood('#3a2a4a', 0.8, seed=3))
    for k in range(6):
        m.cube('weapon', [-1.5, -6 + k * 5, -1.5], [3.0, 2.5, 3.0], mat(PINK if k % 2 else BLUE, 1.0))
    m.cube('weapon', [-2.2, -9.4, -2.2], [4.4, 2.0, 4.4], mat(BRASS, 0.95))
    m.cube('weapon', [-3.0, 24.0, -3.0], [6.0, 2.4, 6.0], mat(BRASS, 1.0))
    def face(ctx):
        mat(WHITE, 1.0)(ctx)
        if ctx.face == 'north':
            g = G(ctx, 9, 9)
            for sx in (-1, 1):
                g.ell(4.5 + sx * 1.9 - 1.0, 2.6, 4.5 + sx * 1.9 + 1.0, 4.4, BLUE)
            g.ell(3.6, 4.4, 5.4, 6.2, RED)
            g.poly([(1.8, 6.4), (4.5, 8.2), (7.2, 6.4), (4.5, 7.2)], RED)
    m.cube('head', [-4.0, 26.4, -4.0], [8, 8, 8], mat(WHITE, 1.0), density=10)
    m.cube('head', [-4.6, 27.2, -3.2], [9.2, 6.4, 6.4], mat(WHITE, 0.96))
    m.cube('head', [-3.2, 26.4, -4.6], [6.4, 8, 9.2], face, density=10)
    m.cube('head', [-3.2, 25.8, -3.2], [6.4, 9.2, 6.4], mat(WHITE, 0.95))
    # bonnet à deux cornes à grelots
    for sx in (-1, 1):
        pts = bezier((sx * 3.0, 33.0, 0), (sx * 8.0, 38.0, 0), (sx * 11.0, 34.0, 0), 6)
        chain(m, 'head', pts, (2.6, 1.2), mat(PINK if sx > 0 else BLUE, 1.0), thick=2.6, plane='xy')
        x, y, z = pts[-1]
        m.cube('head', [x - 1.4, y - 3.4, z - 1.4], [2.8, 2.8, 2.8], mat(YELLOW, 1.1))
    std_anims(m, _swing({0: [0, 0, 0], 0.2: [-30, 0, 0], 0.4: [40, 0, 0], 0.6: [0, 0, 0], 0.9: [0, 0, 0]}, length=0.9,
                        extra={'head': {'scale': kfs({0: [1, 1, 1], 0.3: [1.4, 1.4, 1.4], 0.6: [1, 1, 1]})}}) , appear_len=0.6)
    m.views = VIEWS
    return m


# 5 : épée longue
def sword():
    m = new('sword', px=8, yoff=12, canvas=(320, 560))
    m.cube('weapon', [-1.3, -8, -1.3], [2.6, 8, 2.6], leather('#6a1a2e', '#e8c8a0'))
    m.cube('weapon', [-2.2, -10.6, -2.2], [4.4, 2.6, 4.4], mat(BRASS, 1.0))
    m.cube('weapon', [-9.0, 0, -1.6], [18, 2.4, 3.2], mat(BRASS, 1.0))
    for sx in (-1, 1):
        m.cube('weapon', [sx * 9.0 - 1.4 if sx > 0 else -10.4, -1.0, -1.8], [2.8, 4.4, 3.6], mat(BRASS, 0.9))
    m.cube('weapon', [-1.8, 2.4, -1.8], [3.6, 2.4, 3.6], mat(RED, 1.1))
    m.cube('weapon', [-2.8, 2.4, -0.7], [5.6, 2.0, 1.4], mat(PINK, 1.0))
    m.cube('weapon', [-2.4, 4.8, -0.9], [4.8, 38, 1.8], blade_edge('#e9eef4', '#ffffff', '#9aa4b0'), density=8)
    m.cube('weapon', [-0.5, 5.0, -1.2], [1.0, 36, 2.4], steel('#aab4c0'))
    tip = [(-2.4, 42.8), (2.4, 42.8)]
    m.cube('weapon', [-1.7, 42.8, -0.8], [3.4, 3.0, 1.6], blade_edge('#e9eef4', '#ffffff', '#9aa4b0'))
    m.cube('weapon', [-0.9, 45.8, -0.6], [1.8, 2.6, 1.2], steel('#ffffff'))
    m.cube('weapon', [-0.3, 48.2, -0.4], [0.6, 1.6, 0.8], steel('#ffffff'))
    std_anims(m, _swing({0: [0, 0, 0], 0.2: [-70, 0, 20], 0.45: [60, 0, -10], 0.7: [30, 0, 0], 1.0: [0, 0, 0]},
                        {0: [0, 0, 0], 0.3: [0, 2, 2], 0.45: [0, 0, -6], 1.0: [0, 0, 0]}, 1.0))
    m.views = VIEWS
    return m


# 6 : arc
def bow():
    m = new('bow', px=8, yoff=30, canvas=(360, 560))
    m.bone('string', [0, 0, 0], 'weapon')
    m.bone('arrow', [0, 0, 0], 'weapon')
    W = wood('#6b3f22', 0.7, seed=8)
    for sy in (1, -1):
        up = bezier((0, sy * 1.0, 0), (0, sy * 14.0, 3.0), (0, sy * 28.0, -5.0), 8)
        chain(m, 'weapon', up, (2.4, 1.4), W, thick=(3.0, 1.6), plane='yz', overlap=0.6)
        x, y, z = up[-1]
        m.cube('weapon', [-1.2, y - 1.0 if sy > 0 else y - 1.8, z - 1.2], [2.4, 2.8, 2.4], mat(BRASS, 1.0))
        m.cube('weapon', [-0.5, y if sy > 0 else y - 2.2, z - 3.6], [1.0, 1.0, 1.4], mat(PINK, 1.0))
    m.cube('weapon', [-1.6, -4.5, -1.8], [3.2, 9, 3.6], leather('#2a1c3a', '#e8c8a0'))
    m.cube('weapon', [-1.8, 4.6, -1.0], [3.6, 1.0, 2.4], mat(BRASS, 1.0))
    m.cube('weapon', [-1.8, -5.6, -1.0], [3.6, 1.0, 2.4], mat(BRASS, 1.0))
    # corde (z = recul)
    m.cube('string', [-0.25, 27.0, -5.4], [0.5, 1.6, 0.5], mat('#f2e8d0', 1.0))
    for k in range(3):
        m.cube('string', [-0.25, -27.6 + 0.0, -5.4], [0.5, 0.0001 if False else 1.6, 0.5], mat('#f2e8d0', 1.0)) if k == 0 else None
    m.cube('string', [-0.25, -27.6, -5.4], [0.5, 55.2, 0.5], mat('#f2e8d0', 1.0))
    # flèche encochée
    m.cube('arrow', [-0.5, -0.5, -22.0], [1.0, 1.0, 26.0], wood('#d9c08a', 0.8, seed=1))
    m.cube('arrow', [-1.2, -1.2, -25.0], [2.4, 2.4, 3.2], steel('#e8edf2'))
    m.cube('arrow', [-0.7, -0.7, -27.0], [1.4, 1.4, 2.2], steel('#ffffff'))
    for sx in (-1, 1):
        m.cube('arrow', [sx * 1.2 - 0.2, -0.3, 2.0], [0.4, 0.6, 6.0], mat(RED, 1.0))
        m.cube('arrow', [-0.3, sx * 1.2 - 0.2, 2.0], [0.6, 0.4, 6.0], mat(PINK, 1.0))
    m.animations = {
        'appear': {'loop': False, 'animation_length': 0.6, 'bones': {'weapon': {
            'scale': kfs({0: [0.05, 0.05, 0.05], 0.3: [1.25, 1.25, 1.25], 0.45: [0.94, 0.94, 0.94], 0.6: [1, 1, 1]})}}},
        'idle': {'loop': True, 'animation_length': 2.4, 'bones': {'weapon': {
            'rotation': kfs({0: [0, 0, 0], 0.6: [0, 0, 1.2], 1.8: [0, 0, -1.2], 2.4: [0, 0, 0]})}}},
        'attack': {'loop': False, 'animation_length': 1.0, 'bones': {
            'string': {'position': kfs({0: [0, 0, 0], 0.4: [0, 0, 14], 0.5: [0, 0, 14], 0.55: [0, 0, 0], 1.0: [0, 0, 0]})},
            'arrow': {'position': kfs({0: [0, 0, 0], 0.4: [0, 0, 14], 0.5: [0, 0, 14], 0.58: [0, 0, -90], 1.0: [0, 0, -90]}),
                      'scale': kfs({0: [1, 1, 1], 0.58: [1, 1, 1], 0.6: [0, 0, 0]})},
            'weapon': {'rotation': kfs({0: [0, 0, 0], 0.5: [0, 0, 0], 0.55: [4, 0, 0], 0.8: [0, 0, 0]})}}},
    }
    m.views = [(-35, -12, '3/4', None), (-90, -4, 'profil', None), (0, -4, 'face', None), (180, -4, 'dos', None), (-60, -60, 'dessus', None)]
    return m


# 7 : orbe mystère doré
def mystery():
    m = new('mystery', px=11, yoff=14, canvas=(320, 400))
    m.bone('rings', [0, 0, 0], 'weapon')
    m.bone('ring2', [0, 0, 0], 'rings')
    GL = mat(GOLD, 1.05)
    def qface(ctx):
        mat(GOLD, 1.05)(ctx)
        g = G(ctx, 8, 8)
        g.poly([(2, 2), (4, 1), (6, 2), (6, 4), (4, 5), (4, 5.8)], INK)
        g.ell(3.3, 6.2, 4.7, 7.6, INK)
    m.cube('weapon', [-4.5, -4.5, -4.5], [9, 9, 9], qface, density=10)
    m.cube('weapon', [-5.5, -3.5, -3.5], [11, 7, 7], mat(GOLD, 1.0))
    m.cube('weapon', [-3.5, -5.5, -3.5], [7, 11, 7], mat(GOLD, 0.95))
    m.cube('weapon', [-3.5, -3.5, -5.5], [7, 7, 11], qface)
    for rn, rot in (('rings', [0, 0, 0]), ('ring2', [90, 0, 0])):
        for i in range(12):
            a = math.radians(i * 30)
            x, y = 9.0 * math.cos(a), 9.0 * math.sin(a)
            m.cube(rn, [x - 1.6, y - 0.6, -0.6], [3.2, 1.2, 1.2], mat(BRASS if i % 2 else GOLD, 1.0), pivot=[x, y, 0], rotation=[0, 0, i * 30 + 90])
    m.cube('weapon', [-0.7, 11.6, -0.7], [1.4, 1.4, 1.4], mat(WHITE, 1.1))
    m.animations = {
        'appear': {'loop': False, 'animation_length': 0.6, 'bones': {'weapon': {
            'scale': kfs({0: [0.05, 0.05, 0.05], 0.3: [1.25, 1.25, 1.25], 0.45: [0.94, 0.94, 0.94], 0.6: [1, 1, 1]})}}},
        'idle': {'loop': True, 'animation_length': 3.0, 'bones': {
            'rings': {'rotation': kfs({0: [0, 0, 0], 3.0: [0, 360, 0]})},
            'ring2': {'rotation': kfs({0: [90, 0, 0], 3.0: [90, 0, 360]})},
            'weapon': {'position': kfs({0: [0, 0, 0], 1.5: [0, 1.2, 0], 3.0: [0, 0, 0]})}}},
        'attack': {'loop': False, 'animation_length': 1.2, 'bones': {
            'rings': {'rotation': kfs({0: [0, 0, 0], 1.2: [0, 1440, 0]})},
            'ring2': {'rotation': kfs({0: [90, 0, 0], 1.2: [90, 0, 1440]})},
            'weapon': {'scale': kfs({0: [1, 1, 1], 0.5: [1.6, 1.6, 1.6], 1.2: [0.2, 0.2, 0.2]})}}},
    }
    m.views = VIEWS
    return m


# 8 : bouclier de Kite (écu pointu, emblème de clown)
def shield():
    m = new('shield', px=9, yoff=10, canvas=(360, 460))
    def face(ctx):
        mat(PINK, 1.0)(ctx)
        if ctx.face == 'north':
            g = G(ctx, 24, 28)
            g.ell(7, 6, 17, 16, WHITE, INK, 1)
            for sx in (-1, 1):
                g.ell(12 + sx * 2.2 - 1, 9, 12 + sx * 2.2 + 1, 11, BLUE)
            g.ell(11, 11, 13, 13, RED)
            g.poly([(9, 13.2), (12, 15.2), (15, 13.2), (12, 14.2)], RED)
            g.poly([(0, 0), (4, 0), (0, 4)], YELLOW)
            g.poly([(24, 0), (20, 0), (24, 4)], YELLOW)
    m.cube('weapon', [-10, -4, -3.0], [20, 18, 2.4], face, density=10)
    for k in range(7):
        w = 20 - k * 2.6
        m.cube('weapon', [-w / 2, -4 - (k + 1) * 2.2, -3.0], [w, 2.4, 2.4], mat(PINK, 0.95 - k * 0.02))
    m.cube('weapon', [-11.2, -4, -3.4], [1.6, 18.4, 3.2], steel(BRASS))
    m.cube('weapon', [9.6, -4, -3.4], [1.6, 18.4, 3.2], steel(BRASS))
    m.cube('weapon', [-11.2, 14.0, -3.4], [22.4, 1.6, 3.2], steel(BRASS))
    m.cube('weapon', [-2.4, 2.0, -5.0], [4.8, 4.8, 2.4], steel(BRASS))
    m.cube('weapon', [-0.8, -2.4, -0.7], [1.6, 10, 1.6], steel('#444a54'))     # poignée dos
    for sx in (-1, 1):
        m.cube('weapon', [sx * 11.2 - 1.6, 13.0, -4.4], [3.2, 3.2, 3.2], mat(YELLOW, 1.1))
    std_anims(m, _swing({0: [0, 0, 0], 0.15: [0, 0, 0], 0.3: [-8, 0, 0], 0.7: [0, 0, 0]}, {0: [0, 0, 0], 0.25: [0, 0, -9], 0.7: [0, 0, 0]}, 0.8,
                        extra={'weapon': {'rotation': kfs({0: [0, 0, 0], 0.25: [-8, 0, 0], 0.7: [0, 0, 0]}), 'position': kfs({0: [0, 0, 0], 0.25: [0, 0, -9], 0.7: [0, 0, 0]}),
                                          'scale': kfs({0: [1, 1, 1], 0.25: [1.5, 1.5, 1.5], 0.7: [1, 1, 1]})}}))
    m.views = VIEWS
    return m


# 9 : marteau de guerre
def hammer():
    m = new('hammer', px=9, yoff=12, canvas=(360, 560))
    m.bone('head', [0, 34, 0], 'weapon')
    m.cube('weapon', [-1.6, -10, -1.6], [3.2, 46, 3.2], wood('#4a2c18', 0.72, seed=9))
    m.cube('weapon', [-2.1, -4, -2.1], [4.2, 14, 4.2], leather('#2a2030', '#d9b86a'))
    m.cube('weapon', [-2.6, -11.0, -2.6], [5.2, 2.2, 5.2], mat(BRASS, 0.95))
    m.cube('weapon', [-1.8, -13, -1.8], [3.6, 2.0, 3.6], mat(RED, 1.0))
    m.cube('head', [-3.0, 31.0, -3.0], [6.0, 6.0, 6.0], steel(DARK, seed=2))
    m.cube('head', [-4.0, 30.0, -10.0], [8.0, 8.0, 20.0], steel('#7c8694', seed=3))              # masse
    m.cube('head', [-4.6, 29.4, -11.4], [9.2, 9.2, 3.0], steel('#aab4c0', seed=4))               # frappe avant
    m.cube('head', [-4.6, 29.4, 8.4], [9.2, 9.2, 3.0], steel('#aab4c0', seed=5))
    m.cube('head', [-4.3, 33.2, -4.0], [8.6, 1.6, 8.0], mat(PINK, 1.0))
    for sz in (-1, 1):
        for sy in (0, 1):
            m.cube('head', [-1.4, 31.2 + sy * 5.0, sz * 12.2 - 0.6], [2.8, 2.8, 1.2], steel(STEEL))
    for sx in (-1, 1):
        m.cube('head', [sx * 4.6 - 0.6 if sx > 0 else -5.2, 33.0, -0.8], [0.8, 1.6, 1.6], mat(BRASS, 1.0))
    m.cube('head', [-0.7, 38.0, -0.7], [1.4, 3.0, 1.4], steel(STEEL))                           # pointe haute
    std_anims(m, _swing({0: [0, 0, 0], 0.3: [-130, 0, 0], 0.5: [-130, 0, 0], 0.65: [60, 0, 0], 0.9: [40, 0, 0], 1.2: [0, 0, 0]},
                        {0: [0, 0, 0], 0.3: [0, 4, 4], 0.65: [0, -2, -6], 1.2: [0, 0, 0]}, 1.2,
                        extra={'head': {'scale': kfs({0: [1, 1, 1], 0.65: [1.3, 1.3, 1.3], 0.9: [1, 1, 1]})}}))
    m.views = VIEWS
    return m


# 10 : bazooka
def bazooka():
    m = new('bazooka', px=8, yoff=8, canvas=(560, 460))
    m.bone('muzzle', [0, 4, -24], 'weapon')
    G1, D1 = '#4d5a3a', '#2a2e36'
    m.cube('weapon', [-4.4, -0.4, -22.0], [8.8, 8.8, 40.0], steel(G1, seed=3), density=8)         # tube
    m.cube('weapon', [-3.4, 0.6, -22.0], [6.8, 6.8, 40.0], steel('#5e6c46', seed=4))
    for z in (-14.0, -4.0, 6.0, 14.0):
        m.cube('weapon', [-4.8, -0.8, z], [9.6, 9.6, 1.4], steel(D1, seed=5))
    m.cube('muzzle', [-5.4, -1.4, -26.0], [10.8, 10.8, 5.0], steel('#3a404a', seed=6))              # évasement
    m.cube('muzzle', [-4.0, 0.0, -26.4], [8.0, 8.0, 0.6], mat(INK, 1.0))
    m.cube('weapon', [-5.4, -1.4, 17.5], [10.8, 10.8, 5.0], steel('#3a404a', seed=7))               # arrière
    m.cube('weapon', [-4.0, 0.0, 22.2], [8.0, 8.0, 0.6], mat(INK, 1.0))
    m.cube('weapon', [-1.2, 8.4, -9.0], [2.4, 1.6, 6.0], steel(D1))                                 # viseur
    m.cube('weapon', [-2.0, 10.0, -9.0], [4.0, 2.8, 1.0], steel(D1))
    m.cube('weapon', [-1.4, 8.4, 10.0], [2.8, 3.4, 1.0], steel(D1))
    m.cube('weapon', [-1.6, -4.4, -1.0], [3.2, 4.4, 3.4], leather('#2a1c1c', '#e8c8a0'))           # poignée
    m.cube('weapon', [-1.6, -4.4, -11.0], [3.2, 4.0, 3.0], leather('#2a1c1c', '#e8c8a0'))
    m.cube('weapon', [-0.8, -0.6, -2.4], [1.6, 0.6, 3.0], steel(D1))
    m.cube('weapon', [-2.4, 3.0, 9.0], [4.8, 3.0, 6.0], mat(PINK, 1.0))                              # bande rose + 10
    m.cube('weapon', [-4.5, 3.0, -6.0], [9.0, 3.0, 3.0], mat(BRASS, 1.0))
    m.cube('weapon', [-1.0, 8.0, 1.0], [2.0, 2.0, 2.0], mat(RED, 1.0))
    m.cube('weapon', [-0.6, -1.2, -17.4], [1.2, 1.2, 1.2], steel(BRASS))
    m.cube('weapon', [-0.6, -1.2, 14.4], [1.2, 1.2, 1.2], steel(BRASS))
    std_anims(m, {'loop': False, 'animation_length': 1.3, 'bones': {
        'weapon': {'rotation': kfs({0: [0, 0, 0], 0.4: [0, 0, 0], 0.45: [-12, 0, 0], 0.9: [0, 0, 0]}),
                   'position': kfs({0: [0, 0, 0], 0.4: [0, 0, 0], 0.45: [0, 1, 9], 0.9: [0, 0, 0]})},
        'muzzle': {'scale': kfs({0: [1, 1, 1], 0.4: [1, 1, 1], 0.5: [1.4, 1.4, 1.4], 0.8: [1, 1, 1]})}}}, idle_amp=0.7)
    m.views = [(-55, -14, '3/4', None), (-90, -4, 'profil', None), (0, -4, 'face', None), (180, -4, 'dos', None), (-20, -50, 'dessus', None)]
    return m


BUILDERS = {'scepter': scepter, 'scythe': scythe, 'mace': mace, 'rifle': rifle, 'sword': sword, 'bow': bow, 'mystery': mystery,
            'shield': shield, 'hammer': hammer, 'bazooka': bazooka}

if __name__ == '__main__':
    names = sys.argv[1:] or list(BUILDERS)
    for n in names:
        BUILDERS[n]().save()
