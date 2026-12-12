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

def clown_face(ctx):
    """Tête de clown peinte sur la face avant (-Z) d'un cube : visage blanc, grand œil sombre, nez rouge, sourire."""
    mat(WHITE, 1.0)(ctx)
    if ctx.face == 'north':
        g = G(ctx, 8, 8)
        g.rect(0, 0, 8, 2.2, BLUE)
        g.ell(0.8, 2.6, 7.2, 7.6, WHITE, INK, 1)
        for sx in (-1, 1):
            g.ell(4 + sx * 1.9 - 0.9, 3.2, 4 + sx * 1.9 + 0.9, 4.8, BLUE)
            g.ell(4 + sx * 1.9 - 0.4, 3.6, 4 + sx * 1.9 + 0.4, 4.4, INK)
        g.ell(3.1, 4.6, 4.9, 6.2, RED)
        g.poly([(1.8, 6.0), (4, 7.4), (6.2, 6.0), (4, 6.7)], RED)
    elif ctx.face == 'south':
        mat(ORANGE, 1.0, noise=3)(ctx)


BLADE_ROLL = -90.0      # roulis de la lame autour de l'axe du manche (0 = bombe vers l'avant-haut, 90 = balayage latéral devant Kite)


def scythe():
    """Silent Waltz, d'après l'animé : un très long manche sombre qu'on tient en son milieu, un petit clown au bout avant, et une
    lame immense, fine, en arc, accrochée au bout arrière et qui court tout le long du manche en s'en écartant (le manche est
    sa corde). Repère : la prise est à l'origine, le clown au bout +Y, la lame bombe vers -Z (devant = vers le bas quand on la tient)."""
    m = new('scythe', px=4, yoff=0, canvas=(560, 720))
    m.bone('blade', [0, -35, 0], 'weapon', rotation=[0, BLADE_ROLL, 0])      # la lame a sa propre orientation autour du manche
    SH = '#20232e'
    # manche : noir bleuté, bagues, poignée gainée au milieu
    m.cube('weapon', [-1.2, -37.0, -1.2], [2.4, 74.0, 2.4], wood(SH, 0.6, seed=2), density=8)
    m.cube('weapon', [-1.6, -6.0, -1.6], [3.2, 12.0, 3.2], leather('#5a2040', '#e8c8a0'))
    for y in (-6.8, 6.4, -24.0, 22.0):
        m.cube('weapon', [-1.7, y, -1.7], [3.4, 0.9, 3.4], mat(BRASS, 1.0))
    # talon arrière : douille de laiton et petit ergot (comme sur l'animé)
    m.cube('blade', [-1.8, -39.0, -1.8], [3.6, 4.2, 3.6], mat(BRASS, 1.0))
    m.cube('blade', [-0.7, -41.0, -0.7], [1.4, 2.4, 1.4], steel(DARK))
    m.cube('weapon', [-0.8, -30.0, -4.4], [1.6, 1.4, 3.6], steel(DARK))                     # ergot
    m.cube('weapon', [-0.8, -32.0, -4.4], [1.6, 3.4, 1.2], steel(DARK))
    # bout avant : cône sarcelle et or qui porte le petit clown
    m.cube('weapon', [-1.9, 36.0, -1.9], [3.8, 2.6, 3.8], mat(BRASS, 1.05))
    m.cube('weapon', [-2.3, 38.4, -2.3], [4.6, 3.0, 4.6], mat('#2e8f86', 1.0))
    m.cube('weapon', [-1.5, 41.2, -1.5], [3.0, 2.0, 3.0], mat('#2e8f86', 0.8))
    # le clown (tête ronde, chapeau bleu, cheveux orange, grelot) regarde vers -Z ; groupe indépendant pour le déplacer
    m.bone('clown_group', [0, 42, 0], 'weapon')
    C = 'clown_group'
    m.cube(C, [-4.3, 40.4, -4.3], [8.6, 2.0, 8.6], mat(WHITE, 0.96))                          # petite collerette
    m.cube('weapon', [-3.2, 37.0, -3.6], [6.4, 4.8, 1.2], _plate('2'))                         # plaque « 2 » sur le cône
    m.cube(C, [-3.6, 42.6, -3.6], [7.2, 6.4, 7.2], clown_face, density=10)
    m.cube(C, [-4.0, 43.4, -3.2], [8.0, 4.6, 6.4], mat(WHITE, 0.98))
    m.cube(C, [-3.8, 42.6, -0.6], [7.6, 6.0, 4.6], mat(ORANGE, 1.0, noise=3))                 # cheveux derrière
    m.cube(C, [-3.9, 48.6, -3.4], [7.8, 2.0, 7.0], mat(BLUE, 1.0))                            # chapeau
    m.cube(C, [-2.4, 50.4, -2.4], [4.8, 1.8, 4.8], mat(BLUE, 0.9))
    m.cube(C, [-0.9, 52.0, -0.9], [1.8, 1.8, 1.8], mat(YELLOW, 1.0))
    # lame : grand croissant régulier dans SON plan (YZ), qui prolonge le talon du manche puis s'ouvre en un arc large et peu profond.
    # La courbure diminue vers la pointe (pointe longue et effilée). Le dos (épine) suit la courbe extérieure ; le corps de lame et le
    # tranchant sont décalés vers l'intérieur. Aucune ondulation en profondeur : l'épaisseur seule donne le volume.
    N = 64
    L_BLADE, A0, TURN = 100.0, 50.0, 170.0           # longueur (px), angle de départ par rapport au prolongement du manche, virage total (°)
    py, pz = -35.5, -1.5
    back, alpha = [(0.0, py, pz)], []
    for i in range(N):
        sfrac = (i + 0.5) / N
        al = math.radians(A0 + TURN * sfrac * (1.35 - 0.35 * sfrac))
        alpha.append(al)
        py += -math.cos(al) * L_BLADE / N
        pz += -math.sin(al) * L_BLADE / N
        back.append((0.0, py, pz))

    def wid(t):
        # large et solide à la base, régulièrement effilé jusqu'à une pointe très fine
        return 0.3 + 9.0 * (1 - t) ** 1.25 * min(1.0, 0.62 + 1.5 * t)

    body, edge, spine = [], [], []
    for i, (x, y, z) in enumerate(back):
        t = i / N
        al = alpha[min(i, N - 1)]
        ny, nz = math.sin(al), -math.cos(al)          # normale intérieure (vers le centre de la courbure)
        w = wid(t)
        body.append((0.0, y + ny * w / 2, z + nz * w / 2))
        edge.append((0.0, y + ny * (w - 0.25), z + nz * (w - 0.25)))
        spine.append((0.0, y, z))
    for i in range(N):
        t0, t1 = i / N, (i + 1) / N
        chain(m, 'blade', body[i:i + 2], (0.95 - 0.55 * t0, 0.95 - 0.55 * t1), steel('#59616f', seed=4),
              thick=(wid(t0), wid(t1)), plane='yz', overlap=0.4)
        chain(m, 'blade', edge[i:i + 2], (0.45 - 0.2 * t0, 0.45 - 0.2 * t1), blade_edge('#c9d3de', '#ffffff', '#6f7a8a'),
              thick=(0.55 * (1 - t0) + 0.18, 0.55 * (1 - t1) + 0.18), plane='yz', overlap=0.4)
        chain(m, 'blade', spine[i:i + 2], (1.35 - 0.85 * t0, 1.35 - 0.85 * t1), steel('#2c323d', seed=6),
              thick=(0.9 * (1 - t0) + 0.25, 0.9 * (1 - t1) + 0.25), plane='yz', overlap=0.4)
    for i in (4, 10, 16):                                                                   # rivets du dos
        x, y, z = spine[i]
        m.cube('blade', [x - 0.6, y - 0.6, z - 0.6], [1.2, 1.2, 1.2], mat(BRASS, 1.1))
    # la lame est attachée au talon : elle grandit depuis lui (Silent Waltz)
    std_anims(m, {'loop': False, 'animation_length': 1.4, 'bones': {
        'weapon': {'position': kfs({0: [0, 0, 0], 0.3: [0, 1, 0], 1.3: [0, 0, 0]})},
        'blade': {'scale': kfs({0: [1, 1, 1], 0.3: [1, 1, 1], 0.6: [1.35, 1.35, 1.35], 1.1: [1.35, 1.35, 1.35], 1.4: [1, 1, 1]})}}})
    m.views = [(-90, -4, 'profil', None), (-35, -12, '3/4', None), (0, -4, 'face', None), (-90, -64, 'dessus', None)]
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

def _plate4(ctx):
    """Plaque rouge sombre portant le chiffre 4 en jaune, bien lisible sur les deux flancs et le dessus."""
    from summon_clown import Image_text, FONT
    from PIL import ImageFont
    bg = rgb('#5a1424')
    if ctx.face not in ('east', 'west', 'up'):
        mat(bg, 0.9)(ctx)
        return
    ctx.draw.rectangle([0, 0, ctx.w, ctx.h], fill=bg)
    font = ImageFont.truetype(FONT, int(ctx.h * 0.92))
    tmp = Image_text('4', font, rgb('#ffd23a'))
    k = min(ctx.w * 0.8 / tmp.width, ctx.h * 0.82 / tmp.height)
    tmp = tmp.resize((max(1, int(tmp.width * k)), max(1, int(tmp.height * k))), 3)
    ctx.img.paste(tmp, (int((ctx.w - tmp.width) / 2), int((ctx.h - tmp.height) / 2)), tmp)
    ctx.draw.rectangle([0, 0, ctx.w - 1, ctx.h - 1], outline=rgb('#2a0a14'), width=max(1, ctx.w // 40))


def _plate(digit):
    """Plaque rouge sombre portant un chiffre jaune sur sa face avant (-Z)."""
    def paint(ctx):
        from summon_clown import Image_text, FONT
        from PIL import ImageFont
        bg = rgb('#5a1424')
        if ctx.face != 'north':
            mat(bg, 0.9)(ctx)
            return
        ctx.draw.rectangle([0, 0, ctx.w, ctx.h], fill=bg)
        font = ImageFont.truetype(FONT, int(ctx.h * 0.92))
        tmp = Image_text(digit, font, rgb('#ffd23a'))
        k = min(ctx.w * 0.7 / tmp.width, ctx.h * 0.85 / tmp.height)
        tmp = tmp.resize((max(1, int(tmp.width * k)), max(1, int(tmp.height * k))), 3)
        ctx.img.paste(tmp, (int((ctx.w - tmp.width) / 2), int((ctx.h - tmp.height) / 2)), tmp)
        ctx.draw.rectangle([0, 0, ctx.w - 1, ctx.h - 1], outline=rgb('#e8c060'), width=max(1, ctx.w // 20))
    return paint


def _clown_side(ctx):
    """Tête de clown vue de profil sur les flancs : fond blanc, très grand œil rond sombre, joue rose, bouche rouge ; cheveux orange dessus."""
    mat(WHITE, 1.0)(ctx)
    if ctx.face in ('east', 'west'):
        g = G(ctx, 8, 8)
        g.rect(0, 0, 8, 1.6, BLUE)
        g.ell(1.0, 1.8, 5.6, 6.4, WHITE, INK, 1)
        g.ell(1.8, 2.5, 4.8, 5.5, INK)                                   # grand œil circulaire sombre
        g.ell(2.4, 3.0, 3.3, 3.9, WHITE)
        g.ell(5.2, 4.6, 7.0, 6.2, PINK)                                  # joue
        g.poly([(0.6, 6.5), (3.0, 7.6), (5.6, 6.8), (3.0, 7.0)], RED)    # sourire
    elif ctx.face in ('up', 'south'):
        mat(ORANGE, 1.0, noise=3)(ctx)


def _hand(m, bone, x, y, z, side):
    """Main gantée blanche en volume qui agrippe : paume, quatre doigts repliés vers l'avant, pouce, manchette."""
    W = mat(WHITE, 1.02)
    m.cube(bone, [x - 1.5, y - 1.5, z - 1.8], [3.0, 3.0, 3.6], W)
    for k in range(3):
        m.cube(bone, [x - 1.5 + side * 0.0, y - 1.5 + k * 1.05, z - 3.6], [3.0, 0.95, 1.9], mat(WHITE, 1.05))
    m.cube(bone, [x - 0.5 + side * 1.2, y + 0.4, z - 1.2], [1.0, 1.2, 2.2], mat(WHITE, 1.08))        # pouce
    m.cube(bone, [x - 1.8, y - 1.8, z + 1.6], [3.6, 3.6, 1.6], mat(RED, 0.95))                      # manchette


def rifle():
    """Carabine n°4, d'après l'animé : longue, noire, un peu anguleuse, canon fin, crosse intégrée ; le clown de Crazy Slots est
    posé à l'arrière du dessus (grand œil sombre, plaque rouge sombre marquée 4) et l'agrippe de ses deux mains blanches."""
    m = new('rifle', px=6, yoff=10, canvas=(640, 520))
    m.bone('gun', [0, 0, 0], 'weapon')
    K, K2, K3 = '#14161c', '#1f222b', '#2b2f3a'
    # corps : long, fin, anguleux ; capot incliné et garde-main plus fin (pas de gros cubes)
    m.cube('gun', [-1.7, -2.0, -12.0], [3.4, 5.0, 31.0], steel(K, seed=1), density=8)
    m.cube('gun', [-2.0, 0.0, -4.0], [4.0, 2.8, 12.0], steel(K2, seed=2))                                               # boîtier de culasse
    m.cube('gun', [-1.2, 3.0, -16.0], [2.4, 0.9, 24.0], steel(K3, seed=3), pivot=[0, 3.4, -16], rotation=[-1.5, 0, 0])   # capot / rail
    m.cube('gun', [-1.6, -2.0, -30.0], [3.2, 4.0, 19.0], steel(K2, seed=4))      # fût affiné                                             # garde-main
    m.cube('gun', [-2.1, -0.6, -29.0], [4.2, 0.8, 15.0], steel(K3, seed=5))
    for k in range(2):
        m.cube('gun', [-2.2, 0.6 + k * 1.2, -27.0], [4.4, 0.4, 10.0], steel(K, seed=6))                                  # fentes de ventilation
    # canon : long, fin, parfaitement droit, bouche propre (frein à deux fentes)
    m.cube('gun', [-0.6, 0.4, -70.0], [1.2, 1.2, 41.0], steel(K3, seed=7))                 # canon allongé et plus fin
    m.cube('gun', [-1.8, -0.4, -73.0], [3.6, 3.0, 7.0], steel(K, seed=8))                  # frein de bouche plus marqué
    for zz in (-71.6, -69.6, -67.6):
        m.cube('gun', [-1.9, 0.9, zz], [3.8, 0.5, 1.0], mat(INK, 1.0))
    m.cube('gun', [-0.8, 0.3, -73.3], [1.6, 1.6, 0.5], mat(INK, 1.0))                                                    # bouche
    m.cube('gun', [-0.5, 2.7, -48.0], [1.0, 1.0, 1.0], steel(K3))                                                         # guidon
    # pontet et poignée (c'est là que la main tient, près de la détente)
    m.cube('gun', [-0.5, -2.2, -3.4], [1.0, 0.5, 5.0], steel(K3))
    m.cube('gun', [-0.5, -3.1, -3.4], [1.0, 1.0, 0.5], steel(K3))
    grip = bezier((0, -2.0, 3.6), (0, -5.2, 4.4), (0, -8.0, 6.4), 4)
    chain(m, 'gun', grip, (2.8, 3.3), leather('#17171d', '#8a7a60'), thick=(3.0, 3.5), plane='yz')
    # chargeur fin
    m.cube('gun', [-1.3, -7.4, -8.0], [2.6, 5.4, 3.6], steel(K2, seed=11))
    # crosse intégrée : prolonge le corps vers l'arrière en pente douce, talon rouge sombre
    stock = bezier((0, 1.0, 17.0), (0, 0.8, 26.0), (0, -3.0, 35.0), 8)
    chain(m, 'gun', stock, (3.0, 3.2), steel(K, seed=12), thick=(4.4, 7.0), plane='yz', overlap=0.6)
    m.cube('gun', [-1.7, -6.8, 33.0], [3.4, 7.4, 1.3], mat('#5a1424', 0.9))
    # le clown : à l'arrière du dessus, tourné pour qu'on voie son visage de chaque côté ; plaque 4 devant lui
    m.cube('gun', [-4.1, 3.6, 5.0], [8.2, 8.0, 8.2], _clown_side, density=10)
    m.cube('gun', [-4.4, 5.4, 5.6], [8.8, 4.6, 7.0], mat(WHITE, 0.98))
    m.cube('gun', [-4.2, 10.0, 5.2], [8.4, 2.6, 7.8], mat(BLUE, 1.0))                  # bonnet bleu
    m.cube('gun', [-2.4, 12.4, 6.6], [4.8, 1.6, 4.8], mat(BLUE, 0.9))
    m.cube('gun', [-1.0, 13.8, 8.0], [2.0, 2.0, 2.0], mat(YELLOW, 1.0))
    m.cube('gun', [-3.2, 3.4, 12.4], [6.4, 5.6, 2.8], mat(ORANGE, 1.0, noise=3))       # touffe de cheveux
    m.cube('gun', [-2.6, 3.0, -8.8], [5.2, 2.6, 13.0], _plate4)                        # plaque rouge sombre « 4 » (bien lisible sur les flancs)
    m.cube('gun', [-2.9, 3.0, -9.2], [5.8, 0.7, 13.8], mat(BRASS, 0.95))               # liseré
    # deux mains blanches agrippant les flancs du clown et de l'arme
    _hand(m, 'gun', 5.2, 7.0, 9.0, 1)
    _hand(m, 'gun', -5.2, 7.0, 9.0, -1)
    # anneaux de bandoulière
    m.cube('gun', [-0.6, -3.2, -10.0], [1.2, 1.2, 1.2], steel(BRASS))
    m.cube('gun', [-0.6, -3.4, 28.6], [1.2, 1.2, 1.2], steel(BRASS))
    std_anims(m, {'loop': False, 'animation_length': 1.1, 'bones': {
        'gun': {'rotation': kfs({0: [0, 0, 0], 0.2: [0, 0, 0], 0.25: [-7, 0, 0], 0.35: [0, 0, 0], 0.55: [0, 0, 0], 0.6: [-7, 0, 0], 0.7: [0, 0, 0], 0.9: [0, 0, 0], 0.95: [-8, 0, 0], 1.1: [0, 0, 0]}),
                'position': kfs({0: [0, 0, 0], 0.2: [0, 0, 0], 0.25: [0, 0, 3], 0.35: [0, 0, 0], 0.55: [0, 0, 0], 0.6: [0, 0, 3], 0.7: [0, 0, 0], 0.9: [0, 0, 0], 0.95: [0, 0, 3.4], 1.1: [0, 0, 0]})}}}, idle_amp=0.8)
    m.views = [(-55, -14, '3/4', None), (-90, -4, 'profil', None), (-20, -50, 'dessus', None), (180, -4, 'arrière', None),
               (35, -14, '3/4 gauche', None)]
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
        elif ctx.face == 'south':                                  # visage aussi au dos (yeux, nez rouge, bouche)
            g = G(ctx, 9, 9)
            for sx in (-1, 1):
                g.ell(4.5 + sx * 1.9 - 1.0, 2.6, 4.5 + sx * 1.9 + 1.0, 4.4, BLUE)
                g.ell(4.5 + sx * 1.9 - 0.4, 3.0, 4.5 + sx * 1.9 + 0.4, 3.9, INK)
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
    m.cube('weapon', [-1.9, 2.8, -3.2], [3.8, 3.8, 2.4], clown_face, density=10)          # mini-clown sur la garde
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
    m.bone('string_a', [0, 27.0, -5.4], 'weapon')     # moitié haute de la corde (pivot : bout du bras supérieur)
    m.bone('string_b', [0, -27.6, -5.4], 'weapon')    # moitié basse
    m.bone('arrow', [0, 0, 0], 'weapon')
    W = wood('#6b3f22', 0.7, seed=8)
    for sy in (1, -1):
        up = bezier((0, sy * 1.0, 0), (0, sy * 14.0, 3.0), (0, sy * 28.0, -5.0), 8)
        chain(m, 'weapon', up, (2.4, 1.4), W, thick=(3.0, 1.6), plane='yz', overlap=0.6)
        x, y, z = up[-1]
        m.cube('weapon', [-1.2, y - 1.0 if sy > 0 else y - 1.8, z - 1.2], [2.4, 2.8, 2.4], mat(BRASS, 1.0))
        m.cube('weapon', [-0.5, y if sy > 0 else y - 2.2, z - 3.6], [1.0, 1.0, 1.4], mat(PINK, 1.0))
    m.cube('weapon', [-1.6, -4.5, -1.8], [3.2, 9, 3.6], leather('#2a1c3a', '#e8c8a0'))
    m.cube('weapon', [-1.9, -1.9, -3.8], [3.8, 3.8, 2.2], clown_face, density=10)        # mini-clown sur la poignée
    m.cube('weapon', [-1.8, 4.6, -1.0], [3.6, 1.0, 2.4], mat(BRASS, 1.0))
    m.cube('weapon', [-1.8, -5.6, -1.0], [3.6, 1.0, 2.4], mat(BRASS, 1.0))
    # corde : deux moitiés qui se rejoignent au milieu, et forment un V quand on la bande
    m.cube('string_a', [-0.25, -0.2, -5.65], [0.5, 27.4, 0.5], mat('#f2e8d0', 1.0))
    m.cube('string_b', [-0.25, -27.6, -5.65], [0.5, 27.4, 0.5], mat('#f2e8d0', 1.0))
    # flèche : absente au repos, elle apparaît encochée quand on bande l'arc, recule avec la corde puis part
    m.cube('arrow', [-0.5, -0.5, -22.0], [1.0, 1.0, 26.0], wood('#d9c08a', 0.8, seed=1))
    m.cube('arrow', [-1.2, -1.2, -25.0], [2.4, 2.4, 3.2], steel('#e8edf2'))
    m.cube('arrow', [-0.7, -0.7, -27.0], [1.4, 1.4, 2.2], steel('#ffffff'))
    for sx in (-1, 1):
        m.cube('arrow', [sx * 1.2 - 0.2, -0.3, 2.0], [0.4, 0.6, 6.0], mat(RED, 1.0))
        m.cube('arrow', [-0.3, sx * 1.2 - 0.2, 2.0], [0.6, 0.4, 6.0], mat(PINK, 1.0))
    th = 27.0   # la corde bandée : 14 px de recul au milieu, soit atan(14/27.6) ≈ 27°
    # arc toujours bandé, flèche encochée : visible aussi en vue subjective
    HIDE = {'string_a': {'rotation': {'0.0': [-th, 0, 0]}}, 'string_b': {'rotation': {'0.0': [th, 0, 0]}}, 'arrow': {'position': {'0.0': [0, 0, 16]}}}
    m.animations = {
        'appear': {'loop': False, 'animation_length': 0.6, 'bones': {**HIDE, 'weapon': {
            'scale': kfs({0: [0.05, 0.05, 0.05], 0.3: [1.25, 1.25, 1.25], 0.45: [0.94, 0.94, 0.94], 0.6: [1, 1, 1]})}}},
        'idle': {'loop': True, 'animation_length': 2.4, 'bones': {**HIDE, 'weapon': {
            'rotation': kfs({0: [0, 0, 0], 0.6: [0, 0, 1.2], 1.8: [0, 0, -1.2], 2.4: [0, 0, 0]})}}},
        # 0,0 à 0,1 s : rien ; la flèche s'encoche (0,1 à 0,18 s), la corde se bande jusqu'à 0,42 s, lâchée à 0,46 s, la flèche file
        'attack': {'loop': False, 'animation_length': 1.0, 'bones': {
            'string_a': {'rotation': kfs({0: [-th, 0, 0], 0.18: [-th, 0, 0], 0.42: [-th, 0, 0], 0.46: [-th, 0, 0], 0.5: [4, 0, 0], 0.56: [0, 0, 0], 1.0: [0, 0, 0]})},
            'string_b': {'rotation': kfs({0: [th, 0, 0], 0.18: [th, 0, 0], 0.42: [th, 0, 0], 0.46: [th, 0, 0], 0.5: [-4, 0, 0], 0.56: [0, 0, 0], 1.0: [0, 0, 0]})},
            'arrow': {'position': kfs({0: [0, 0, 16], 0.18: [0, 0, 16], 0.42: [0, 0, 16], 0.46: [0, 0, 16], 0.58: [0, 0, -110], 1.0: [0, 0, -110]}),
                      'scale': kfs({0: [1, 1, 1], 0.58: [1, 1, 1], 0.6: [0, 0, 0], 1.0: [0, 0, 0]})},
            'weapon': {'rotation': kfs({0: [0, 0, 0], 0.46: [0, 0, 0], 0.5: [3, 0, 0], 0.8: [0, 0, 0]})}}},
    }
    pull = {'string_a': {'rot': [-th, 0, 0]}, 'string_b': {'rot': [th, 0, 0]}, 'arrow': {'pos': [0, 0, 16]}}
    m.views = [(-35, -12, '3/4', None), (-90, -4, 'profil', {'arrow': {'hide': True}}), (-90, -4, 'bandé', pull),
               (0, -4, 'face', {'arrow': {'hide': True}}), (-60, -60, 'dessus', pull)]
    return m


# 7 : orbe mystère doré
def mystery():
    m = new('mystery', px=11, yoff=14, canvas=(320, 400))
    m.bone('rings', [0, 0, 0], 'weapon')
    m.bone('ring2', [0, 0, 0], 'rings')
    GL = mat(GOLD, 1.05)
    def mystery_clown(ctx):                                        # mini-visage de clown à la place du « ? »
        mat(GOLD, 1.05)(ctx)
        if ctx.face in ('north', 'south'):
            g = G(ctx, 8, 8)
            g.ell(1.2, 1.4, 6.8, 7.2, WHITE, INK, 1)
            for sx in (-1, 1):
                g.ell(4 + sx * 1.5 - 0.7, 3.0, 4 + sx * 1.5 + 0.7, 4.2, BLUE)
            g.ell(3.3, 4.3, 4.7, 5.6, RED)
            g.poly([(2.4, 5.8), (4, 6.8), (5.6, 5.8), (4, 6.2)], RED)
    def qface(ctx):
        mat(GOLD, 1.05)(ctx)
        g = G(ctx, 8, 8)
        g.poly([(2, 2), (4, 1), (6, 2), (6, 4), (4, 5), (4, 5.8)], INK)
        g.ell(3.3, 6.2, 4.7, 7.6, INK)
    m.cube('weapon', [-4.5, -4.5, -4.5], [9, 9, 9], qface, density=10)
    m.cube('weapon', [-5.5, -3.5, -3.5], [11, 7, 7], mat(GOLD, 1.0))
    m.cube('weapon', [-3.5, -5.5, -3.5], [7, 11, 7], mat(GOLD, 0.95))
    m.cube('weapon', [-3.5, -3.5, -5.5], [7, 7, 11], mystery_clown)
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
    m.cube('weapon', [-2.4, 2.0, -4.2], [4.8, 4.8, 1.2], steel(BRASS))                 # moyeu : saillie réduite de moitié
    for sx in (-1, 1):
        for yy in (0.0, 4.0, 8.0, 12.0):
            m.cube('weapon', [sx * 10.4 - 0.7, yy, -4.6], [1.4, 1.4, 1.4], steel(BRASS))   # clous du cerclage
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
    m.cube('head', [-2.4, 31.4, -12.8], [4.8, 4.8, 1.6], clown_face, density=10)        # petit visage de clown sur la tête de frappe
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
    m.cube('weapon', [-2.0, 8.8, -17.6], [4.0, 4.0, 2.2], clown_face, density=10)         # tête de clown articulée près du viseur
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
