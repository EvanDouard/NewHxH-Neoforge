"""
Le clown de Kite (Crazy Slots) — invocation GeckoLib, version complète.

Petit clown farceur (≈ 1,6 bloc) : grosse tête ronde au visage blanc grimé, sourcils arqués, gros nez rouge, joues roses,
immense sourire plein de dents ; cheveux orange bouffants, chapeau de bouffon à deux cornes et grelots ; collerette à
volants, costume à rayures, gros boutons-pompons, gants blancs et chaussures démesurées. Sa mâchoire s'ouvre et laisse sortir
une langue qui porte la roulette (dix secteurs numérotés 1 à 10, le 7 doré est le numéro mystère) qui tourne devant lui.

Animations :
  appear      il apparaît d'un bond (rebond puis balancement)
  idle        il flotte en gloussant, la mâchoire frémit
  roll_1..10  la bouche s'ouvre, la langue sort, la roulette surgit, tourne très vite puis ralentit et s'arrête sur
              le numéro N sous le repère ; la bouche se referme (2,5 s = 50 ticks)
  strike      éclat de rire en renversant la tête (réaction quand l'arme est lancée)
"""
from __future__ import annotations

import math

from PIL import ImageDraw, ImageFont

from geolib import Model, material, rgb, shade, mix

WHITE = rgb('#fbf8f2')
RED = rgb('#e0303a')
PINK = rgb('#ff6fb5')
BLUE = rgb('#3a6ad8')
YELLOW = rgb('#ffd23a')
ORANGE = rgb('#ff7a2a')
INK = rgb('#1a1418')
GOLD = rgb('#e8b830')
FONT = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'


def mat(c, k=1.0, **kw):
    kw.setdefault('noise', 2)
    return material(shade(c, k), top=1.08, bottom=0.86, edge=0.82, grad=0.12, **kw)


class G:
    """Dessin sur une face en pixels de modèle (x vers la droite, y vers le bas)."""

    def __init__(self, ctx, w, h):
        self.c, self.d = ctx, ctx.draw
        self.sx, self.sy = ctx.w / w, ctx.h / h

    def p(self, x, y):
        return (x * self.sx, y * self.sy)

    def rect(self, x0, y0, x1, y1, col):
        self.d.rectangle([*self.p(x0, y0), *self.p(x1, y1)], fill=rgb(col))

    def ell(self, x0, y0, x1, y1, col, outline=None, width=1):
        self.d.ellipse([*self.p(x0, y0), *self.p(x1, y1)], fill=rgb(col), outline=rgb(outline) if outline else None,
                       width=width)

    def poly(self, pts, col):
        self.d.polygon([self.p(x, y) for x, y in pts], fill=rgb(col))

    def line(self, pts, col, width=1):
        self.d.line([self.p(x, y) for x, y in pts], fill=rgb(col), width=max(1, round(width * self.sx)))


# ---------------------------------------------------------------------------------------------------------------
# Visage

def head_paint(ctx):
    mat(WHITE, 1.02)(ctx)
    if ctx.face == 'up':
        return
    if ctx.face in ('east', 'west'):
        return
    if ctx.face == 'south':
        mat(ORANGE, 1.0, noise=3)(ctx)
        return
    if ctx.face == 'down':                               # palais
        mat(RED, 0.8)(ctx)
        return
    g = G(ctx, 12, 9.3)
    for sx in (-1, 1):                                   # yeux : grands ovales, gros contour, iris bleus, éclat
        cx = 6 + sx * 2.7
        g.ell(cx - 1.9, 3.1, cx + 1.9, 6.4, WHITE, INK, 2)
        g.ell(cx - 0.9 + sx * 0.2, 3.9, cx + 0.9 + sx * 0.2, 5.8, BLUE)
        g.ell(cx - 0.45 + sx * 0.2, 4.35, cx + 0.45 + sx * 0.2, 5.25, INK)
        g.rect(cx - 0.1 + sx * 0.2, 4.2, cx + 0.3 + sx * 0.2, 4.6, (255, 255, 255))
        g.poly([(cx - sx * 2.0, 2.5), (cx + sx * 0.2, 1.4), (cx + sx * 2.1, 2.2), (cx + sx * 0.4, 1.9)], INK)   # sourcil
        g.poly([(cx - 1.3, 7.0), (cx, 7.5), (cx + 1.3, 7.0), (cx, 7.9)], BLUE)                               # losange de fard
    for sx in (-1, 1):                                   # joues rondes
        g.ell(6 + sx * 4.4 - 1.0, 6.6, 6 + sx * 4.4 + 1.0, 8.4, PINK)
    g.rect(0, 8.4, 12, 9.3, RED)                          # lèvre supérieure


def jaw_paint(ctx):
    mat(WHITE, 1.0)(ctx)
    if ctx.face == 'up':                                  # plancher de la bouche
        mat(RED, 0.75)(ctx)
        return
    if ctx.face == 'south':
        mat(ORANGE, 0.95, noise=3)(ctx)
        return
    if ctx.face != 'north':
        return
    g = G(ctx, 10, 3.4)
    g.rect(0, 0, 10, 1.1, RED)
    g.rect(0.3, 0, 9.7, 0.7, (255, 255, 255))             # rangée de dents d'en bas
    for k in range(1, 10):
        g.rect(k - 0.04, 0, k + 0.04, 0.7, shade(WHITE, 0.7))
    g.poly([(2.5, 2.4), (5, 3.4), (7.5, 2.4), (5, 2.9)], PINK)   # fossette du menton


def suit_paint(ctx):
    mat(PINK, 1.0)(ctx)
    if ctx.face in ('up', 'down'):
        return
    g = G(ctx, 8, 8)
    for k in range(0, 8, 2):                               # rayures verticales rose/bleu
        g.rect(k, 0, k + 1, 8, BLUE)
    g.rect(0, 7.3, 8, 8, YELLOW)                            # ourlet


def stripe(a, b, step=1.0):
    def paint(ctx):
        mat(a, 1.0)(ctx)
        if ctx.face in ('up', 'down'):
            return
        g = G(ctx, ctx.w / ctx.density, ctx.h / ctx.density)
        n = max(1, int((ctx.w / ctx.density) / step))
        for k in range(1, n, 2):
            g.rect(k * step, 0, (k + 1) * step, ctx.h / ctx.density, b)
    return paint


# ---------------------------------------------------------------------------------------------------------------
# Roulette : dix secteurs, secteur n centré à (n-1)*36° dans le sens horaire à partir du haut

SECTORS = 10


def wheel_face(ctx, digits=True):
    D = ctx.w
    img, d = ctx.img, ctx.draw
    cx = cy = D / 2
    R = D / 2 - 1
    d.ellipse([1, 1, D - 2, D - 2], fill=rgb('#2a1a22'))
    cols = [rgb('#e0303a'), rgb('#fbf8f2'), rgb('#3a6ad8'), rgb('#fbf8f2'), rgb('#ff6fb5'), rgb('#fbf8f2'),
            GOLD, rgb('#fbf8f2'), rgb('#2fa86a'), rgb('#fbf8f2')]
    for n in range(SECTORS):
        a0 = (n - 0.5) * 36 - 90
        a1 = (n + 0.5) * 36 - 90
        d.pieslice([2, 2, D - 3, D - 3], a0, a1, fill=cols[n])
    d.ellipse([cx - R * 0.26, cy - R * 0.26, cx + R * 0.26, cy + R * 0.26], fill=rgb('#2a1a22'))
    d.ellipse([cx - R * 0.17, cy - R * 0.17, cx + R * 0.17, cy + R * 0.17], fill=GOLD)
    if digits:
        font = ImageFont.truetype(FONT, max(8, int(D * 0.17)))
        for n in range(SECTORS):
            a = math.radians(n * 36 - 90)
            tx, ty = cx + math.cos(a) * R * 0.66, cy + math.sin(a) * R * 0.66
            label = str(n + 1)
            col = rgb('#fbf8f2') if cols[n] in (rgb('#e0303a'), rgb('#3a6ad8'), rgb('#2fa86a')) else rgb('#2a1a22')
            tmp = Image_text(label, font, col)
            tmp = tmp.rotate(-(n * 36), expand=True, resample=3)
            img.alpha_composite(tmp, (int(tx - tmp.width / 2), int(ty - tmp.height / 2))) if False else img.paste(tmp, (int(tx - tmp.width / 2), int(ty - tmp.height / 2)), tmp)
    for k in range(SECTORS):                               # clous dorés sur la jante
        a = math.radians(k * 36 - 90 + 18)
        px, py = cx + math.cos(a) * R * 0.93, cy + math.sin(a) * R * 0.93
        d.ellipse([px - 1, py - 1, px + 1, py + 1], fill=GOLD)
    d.ellipse([1, 1, D - 2, D - 2], outline=GOLD, width=max(2, D // 20))


def Image_text(label, font, col):
    from PIL import Image
    tmp = Image.new('RGBA', (font.size * 3, font.size * 2), (0, 0, 0, 0))
    td = ImageDraw.Draw(tmp)
    bb = td.textbbox((0, 0), label, font=font)
    td.text(((tmp.width - (bb[2] - bb[0])) / 2 - bb[0], (tmp.height - (bb[3] - bb[1])) / 2 - bb[1]), label, font=font, fill=col)
    return tmp.crop(tmp.getbbox() or (0, 0, 1, 1))


def digit_plate(n):
    gold = n == 7

    def paint(ctx):
        bg = rgb('#2a1030')
        if ctx.face != 'north':
            mat(bg, 0.9)(ctx)
            return
        ctx.draw.rectangle([0, 0, ctx.w, ctx.h], fill=bg)
        font = ImageFont.truetype(FONT, int(ctx.h * 0.92))
        label = str(n)
        col = rgb('#fff0a0') if gold else rgb('#ffd23a')
        tmp = Image_text(label, font, col)
        k = min(ctx.w * 0.86 / tmp.width, ctx.h * 0.86 / tmp.height)
        tmp = tmp.resize((max(1, int(tmp.width * k)), max(1, int(tmp.height * k))), 3)
        ctx.img.paste(tmp, (int((ctx.w - tmp.width) / 2), int((ctx.h - tmp.height) / 2)), tmp)
        ctx.draw.rectangle([0, 0, ctx.w - 1, ctx.h - 1], outline=rgb('#6a2a40'), width=max(1, ctx.w // 40))
    return paint


def wheel_paint(ctx):
    if ctx.face in ('north', 'south'):
        wheel_face(ctx, True)
    else:
        mat(GOLD, 0.9)(ctx)


def rim_paint(ctx):
    D = ctx.w
    ctx.draw.ellipse([0, 0, D - 1, D - 1], fill=GOLD)
    ctx.draw.ellipse([D * 0.1, D * 0.1, D * 0.9, D * 0.9], fill=shade(GOLD, 0.7))


# ---------------------------------------------------------------------------------------------------------------

def build(show_wheel=True):
    m = Model('summon_clown', density=7, tex_width=1024)
    m.bone('body', [0, 0, 0])
    # jambes et immenses chaussures
    for sx, side in ((-1, 'r'), (1, 'l')):
        m.bone(f'leg_{side}', [sx * 2.2, 5, 0], 'body')
        m.cube(f'leg_{side}', [sx * 2.2 - 1.3, 2.4, -1.3], [2.6, 3.4, 2.6], stripe(BLUE, YELLOW, 0.65))
        m.cube(f'leg_{side}', [sx * 2.2 - 2.1, 0.8, -6.0], [4.2, 2.6, 8.4], mat(RED, 1.0))
        m.cube(f'leg_{side}', [sx * 2.2 - 2.3, 0.0, -6.2], [4.6, 0.9, 8.8], mat(WHITE, 0.95))
        m.cube(f'leg_{side}', [sx * 2.2 - 1.2, 3.0, -7.4], [2.4, 2.0, 2.4], mat(YELLOW, 1.0), pivot=[sx * 2.2, 4, -6.2], rotation=[0, 0, 0])
        m.cube(f'leg_{side}', [sx * 2.2 - 1.6, 1.4, -7.8], [3.2, 1.8, 2.0], mat(RED, 1.05))
    # torse à rayures, culotte bouffante, boutons-pompons
    m.bone('torso', [0, 6, 0], 'body')
    m.cube('torso', [-4.6, 4.6, -3.6], [9.2, 3.4, 7.2], mat(YELLOW, 0.95))                  # culotte bouffante
    m.cube('torso', [-4.0, 7.6, -3.0], [8.0, 6.4, 6.0], suit_paint)
    for k, y in enumerate((8.4, 10.4, 12.2)):
        m.cube('torso', [-0.9, y, -3.9], [1.8, 1.8, 1.0], mat(RED if k % 2 == 0 else YELLOW, 1.0))
    m.cube('torso', [-3.4, 8.0, 2.8], [6.8, 5.0, 1.2], mat(BLUE, 0.9))                       # nœud/dos
    for i in range(12):                                                                       # collerette à volants
        c = WHITE if i % 2 else PINK
        m.cube('torso', [-2.3, 13.2, -6.2], [4.6, 2.4, 3.2], mat(c, 1.0), pivot=[0, 14.3, 0], rotation=[0, i * 30, 0])   # collerette plus ample
    # tête : crâne, mâchoire, nez, cheveux, chapeau
    m.bone('head', [0, 15, 0], 'torso')
    m.cube('head', [-6.0, 18.4, -5.5], [12, 9.3, 11], head_paint, density=9)
    m.bone('jaw', [0, 18.4, 4.0], 'head')
    m.cube('jaw', [-5.0, 14.9, -5.0], [10, 3.5, 9.4], jaw_paint, density=9)
    m.cube('head', [-1.7, 18.4, -8.2], [3.4, 3.4, 3.2], mat(RED, 1.05))                      # nez
    m.cube('head', [-0.9, 20.2, -8.7], [1.0, 1.0, 1.0], mat(WHITE, 1.1))                     # reflet du nez
    m.cube('head', [-4.4, 18.6, -4.4], [8.8, 2.6, 0.4], mat(RED, 0.7))                       # fond de la bouche (visible mâchoire ouverte)
    # cheveux bouffants sur les côtés et la nuque
    for sx in (-1, 1):
        for k, (y, r) in enumerate(((19.8, 12), (22.6, 4), (25.2, -10))):
            m.cube('head', [sx * 6.0 + (0.1 if sx > 0 else -2.9) + sx * 0.3 * k, y, -2.4], [2.8, 3.0, 5.4], mat(ORANGE, 1.0 + 0.05 * k, noise=4),
                   pivot=[sx * 6.5, y + 1.5, 0], rotation=[0, 0, sx * r])
        m.cube('head', [sx * 7.4 - 0.9, 21.0, -1.4], [1.8, 1.8, 3.4], mat(ORANGE, 1.1), pivot=[sx * 7.4, 22, 0], rotation=[0, 0, sx * 20])
    m.cube('head', [-5.4, 18.6, 4.6], [10.8, 7.8, 1.6], mat(ORANGE, 0.95, noise=4))
    # chapeau de bouffon à deux cornes recourbées (chaîne de cubes le long d'une courbe)
    m.cube('head', [-6.4, 27.4, -5.9], [12.8, 1.6, 11.8], mat(PINK, 0.95))
    m.cube('head', [-5.4, 29.0, -4.9], [10.8, 1.8, 9.8], mat(BLUE, 0.95))
    from kitekit import bezier, chain
    for sx, col in ((-1, YELLOW), (1, BLUE)):
        pts = bezier((sx * 3.4, 30.2, 0), (sx * 8.5, 34.5, 0), (sx * 13.5, 33.0, 0), 9)
        chain(m, 'head', pts, (4.2, 1.2), mat(col, 1.0), thick=(4.2, 1.2))
        bx, by, bz = pts[-1]
        m.cube('head', [bx - 1.3, by - 1.3, -1.3], [2.6, 2.6, 2.6], mat(GOLD, 1.12))
        m.cube('head', [bx - 0.5, by - 0.3, -1.5], [1.0, 0.8, 0.5], mat(INK, 1.0))
    for k in range(8):                                                                    # ressort : spires décalées
        ox = 0.7 * math.sin(k * 1.6) + 0.18 * k
        m.cube('head', [ox - 1.5, 30.4 + k * 0.85, -1.5], [3.0, 0.45, 3.0], mat(PINK if k % 2 == 0 else GOLD, 1.0))
    m.cube('head', [1.4 - 1.3, 37.4, -1.3], [2.6, 2.6, 2.6], mat(RED, 1.0))
    # bouche grande ouverte (comme dans l'anime) : un tambour de chiffres jaunes défile dans la gueule, un seul numéro visible
    LIP = rgb('#9b2a45')
    m.bone('maw', [0, 18.4, -5.5], 'head')
    m.cube('maw', [-5.2, 17.4, -7.0], [10.4, 1.6, 1.5], mat(LIP, 1.0))                        # lèvre du haut
    m.cube('maw', [-4.3, 16.5, -6.9], [8.6, 1.0, 0.5], mat(WHITE, 1.05))                      # rangée de dents
    for sx in (-1, 1):                                                                        # commissures
        m.cube('maw', [sx * 4.6 - 0.9 if sx > 0 else -5.5, 11.0, -7.0], [1.8, 7.4, 1.5], mat(LIP, 0.95))
        m.cube('maw', [sx * 4.2 - 0.7 if sx > 0 else -4.9, 11.4, -6.4], [1.4, 6.0, 9.6], mat(rgb('#4a1226'), 1.0))
    m.cube('maw', [-5.2, 9.8, -7.0], [10.4, 1.8, 1.5], mat(LIP, 1.0))                         # lèvre du bas
    m.cube('maw', [-5.0, 7.2, -6.4], [10.0, 2.8, 9.4], jaw_paint, density=9)                  # menton qui descend
    m.cube('maw', [-3.6, 11.4, -4.9], [7.2, 6.0, 0.4], mat(rgb('#2a1030'), 1.0))               # fond de la gueule
    R, YC, ZC = 6.4, 14.6, 0.1
    m.bone('reel', [0, YC, ZC], 'maw')
    m.cube('reel', [-2.6, YC - 4.6, ZC - 4.6], [5.2, 9.2, 9.2], mat(rgb('#2a1030'), 0.8))
    m.cube('reel', [-2.6, YC - 4.6, ZC - 4.6], [5.2, 9.2, 9.2], mat(rgb('#2a1030'), 0.9), pivot=[0, YC, ZC], rotation=[45, 0, 0])
    h = 2 * R * math.tan(math.radians(18)) + 0.5
    for n in range(1, SECTORS + 1):
        m.cube('reel', [-2.9, YC - h / 2, ZC - R - 0.2], [5.8, h, 0.8], digit_plate(n), density=18,
               pivot=[0, YC, ZC], rotation=[(n - 1) * 36.0, 0, 0])
    # bras : manches bouffantes, gants blancs
    for sx, side in ((-1, 'r'), (1, 'l')):
        m.bone(f'arm_{side}', [sx * 5.0, 13, 0], 'torso', rotation=[0, 0, sx * 28])
        m.cube(f'arm_{side}', [sx * 5.0 - 1.9, 7.8, -1.9], [3.8, 5.2, 3.8], stripe(PINK, BLUE, 0.95))
        m.cube(f'arm_{side}', [sx * 5.0 - 1.4, 5.6, -1.4], [2.8, 2.4, 2.8], mat(WHITE, 1.0))
        m.cube(f'arm_{side}', [sx * 5.0 - 1.8, 3.6, -1.8], [3.6, 2.4, 3.6], mat(WHITE, 1.05))
        m.cube(f'arm_{side}', [sx * 5.0 - 0.5, 3.0, -2.6], [1.0, 1.0, 1.4], mat(WHITE, 1.05))   # pouce
    m.animations = animations()
    # aperçus : au repos (sans roulette), mâchoire ouverte avec roulette, et dos
    rest = {'maw': {'hide': True}, 'reel': {'hide': True}}
    def open_(n):
        return {'jaw': {'hide': True}, 'head': {'rot': [-6, 0, 0]}, 'reel': {'rot': [-(n - 1) * 36.0, 0, 0]}}
    m.views = [(0, -4, 'face repos', rest), (-35, -14, 'trois-quarts repos', rest), (-90, -4, 'profil repos', rest),
               (0, -2, 'gueule 1', open_(1)), (-30, -8, 'gueule 7 3/4', open_(7)), (0, -2, 'gueule 10', open_(10)),
               (-90, -4, 'gueule profil', open_(3)), (180, -4, 'dos', rest)]
    return m


def kfs(d):
    return {('%.2f' % t): v for t, v in d.items()}


def animations():
    A = {}
    hide = {'maw': {'scale': {'0.0': [0, 0, 0]}}}
    A['appear'] = {'loop': False, 'animation_length': 0.6, 'bones': {
        **hide,
        'body': {'scale': kfs({0: [0.05, 0.05, 0.05], 0.2: [1.25, 0.8, 1.25], 0.35: [0.9, 1.15, 0.9], 0.5: [1, 1, 1]}),
                 'rotation': kfs({0: [0, -360, 0], 0.4: [0, 0, 0]}),
                 'position': kfs({0: [0, -6, 0], 0.2: [0, 4, 0], 0.35: [0, -1, 0], 0.5: [0, 0, 0]})},
        'jaw': {'rotation': kfs({0: [0, 0, 0], 0.25: [24, 0, 0], 0.5: [0, 0, 0]})}}}
    A['idle'] = {'loop': True, 'animation_length': 1.6, 'bones': {
        **hide,
        'body': {'position': kfs({0: [0, 0, 0], 0.8: [0, 1.4, 0], 1.6: [0, 0, 0]})},
        'torso': {'rotation': kfs({0: [0, 0, -4], 0.8: [0, 0, 4], 1.6: [0, 0, -4]})},
        'head': {'rotation': kfs({0: [0, 0, 5], 0.8: [0, 0, -5], 1.6: [0, 0, 5]})},
        'jaw': {'rotation': kfs({0: [0, 0, 0], 0.2: [7, 0, 0], 0.4: [0, 0, 0], 0.6: [7, 0, 0], 0.8: [0, 0, 0]})},
        'arm_r': {'rotation': kfs({0: [0, 0, -28], 0.8: [0, 0, -48], 1.6: [0, 0, -28]})},
        'arm_l': {'rotation': kfs({0: [0, 0, 48], 0.8: [0, 0, 28], 1.6: [0, 0, 48]})}}}
    A['strike'] = {'loop': False, 'animation_length': 0.8, 'bones': {
        'head': {'rotation': kfs({0: [0, 0, 0], 0.2: [-24, 0, 0], 0.6: [-24, 0, 0], 0.8: [0, 0, 0]})},
        'jaw': {'rotation': kfs({0: [0, 0, 0], 0.2: [30, 0, 0], 0.6: [30, 0, 0], 0.8: [0, 0, 0]})},
        'torso': {'rotation': kfs({0: [0, 0, 0], 0.2: [-8, 0, 0], 0.4: [4, 0, 0], 0.8: [0, 0, 0]})}}}
    total = 2.5
    for n in range(1, SECTORS + 1):
        end = -(n - 1) * 36.0                                    # le secteur n arrive sous le repère
        # décélération : 4 tours puis arrêt (courbe en t^3)
        spin = {}
        steps = 20
        for i in range(steps + 1):
            t = 0.25 + (total - 0.55 - 0.25) * i / steps
            u = i / steps
            ease = 1 - (1 - u) ** 3
            spin[t] = [round(-4 * 360 * ease + end * ease, 2), 0, 0]
        spin[0.0] = [0, 0, 0]
        spin[total] = spin[0.25 + (total - 0.55 - 0.25)]
        A[f'roll_{n}'] = {'loop': False, 'animation_length': total, 'bones': {
            'jaw': {'scale': kfs({0: [1, 1, 1], 0.12: [1, 1, 1], 0.13: [0, 0, 0], total - 0.3: [0, 0, 0], total - 0.29: [1, 1, 1]}),
                    'rotation': kfs({0: [0, 0, 0], 0.12: [22, 0, 0]})},
            'maw': {'scale': kfs({0: [0, 0, 0], 0.12: [0.2, 0.05, 0.2], 0.3: [1.1, 1.15, 1.05], 0.42: [1, 1, 1],
                                  total - 0.45: [1, 1, 1], total - 0.3: [0.2, 0.05, 0.2], total - 0.29: [0, 0, 0]})},
            'reel': {'rotation': kfs(spin)},
            'head': {'rotation': kfs({0: [0, 0, 0], 0.3: [-6, 0, 0], total - 0.5: [-6, 0, 0], total: [0, 0, 0]})},
            'arm_r': {'rotation': kfs({0: [0, 0, -28], 0.3: [-40, 0, -28], total - 0.5: [-40, 0, -28], total: [0, 0, -28]})},
            'arm_l': {'rotation': kfs({0: [0, 0, 48], 0.3: [-40, 0, 28], total - 0.5: [-40, 0, 28], total: [0, 0, 48]})},
            'body': {'position': kfs({0: [0, 0, 0], 0.3: [0, 2, 0], total - 0.5: [0, 2, 0], total: [0, 0, 0]})}}}
    return A


if __name__ == '__main__':
    mdl = build()
    mdl.save()
