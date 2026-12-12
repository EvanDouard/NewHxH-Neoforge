"""
Gotoh, majordome en chef des Zoldyck (anime 2011) — même style. Grand, mince et droit (≈ 1,85 bloc) ; cheveux noirs
peignés en arrière avec une ligne de front nette ; lunettes fines et anguleuses ; visage adulte aux yeux étroits,
expression calme et sévère ; barbe courte et taillée ; veste noire ajustée à revers discrets, chemise claire, col
sobre et cravate sombre, poignets blancs, queue-de-pie ; une pièce entre les doigts.
Expression « froid » : regard de tireur (yeux plissés derrière les lunettes).
"""
from __future__ import annotations

import random

from adult import Body, head_box, skeleton, write_expression
from chibi import FaceGrid, cloth, crown_lock, flat, scalp, skin_mat, strand_paint
from geolib import Model, humanoid_animations, material, rgb, shade

SKIN = rgb('#ecceb4')
HAIR = rgb('#141418')
HAIR_L = rgb('#383c4c')
LINE = rgb('#1e1a1c')

BODY = Body(head=(7.6, 8.4, 7.4), head_y=21.6, hip_y=11.8, knee_y=6.0, shoulder_y=20.1, arm_x=4.5, leg_x=1.75,
            torso_w=6.1, torso_d=3.4)
FACE_D = 7


def mk(lit):
    return lambda t: strand_paint(HAIR, HAIR_L, t, lit=lit, rim=rgb('#5a6080'))


def build_hair(m):
    b = BODY
    top = b.top
    m.bone('hair', [0, top, 0], 'head')
    rnd = random.Random(301)
    c, R = (0.0, top - 3.7, 0.35), 4.3
    scalp(m, c, R, lambda k: mk(k - 0.05)(0.5), skip_front=48, front_phi=40)
    rr = R + 0.12
    for i, x_az in enumerate((-34, -20, -6, 8, 22, 36)):          # peigné en arrière, raie à gauche du perso
        crown_lock(m, f'g_t{i}', c, rr, x_az + 6, 140, 11.0, 3.4, mk(0.22 + 0.02 * (2.5 - abs(i - 2.5))), flat=0.22,
                   turn=118, tip=0.5, segs=5, lean=-4)
    for sx in (-1, 1):
        for j, (az, phi, L) in enumerate(((sx * 60, 124, 7.0), (sx * 84, 112, 4.2), (sx * 100, 104, 3.0))):
            crown_lock(m, f'g_s{sx}{j}', c, rr - 0.04 * j, az, phi, L, 3.4, mk(0.12), flat=0.22, turn=100, tip=0.5, segs=4)
    crown_lock(m, 'g_part', c, rr + 0.1, 150, 138, 9.0, 3.2, mk(0.3), flat=0.22, turn=116, tip=0.5, segs=4, lean=-10)
    m.cube('hair', [-2.0, top - 0.25, -3.8], [0.25, 0.3, 4.4], flat(shade(HAIR, 1.6), 0.9))          # ligne de la raie


def face_paint(ctx, mode='calme'):
    aim = mode == 'froid'
    material(SKIN, grad=0.06, noise=2, outline=False)(ctx)
    f = FaceGrid(ctx)
    # ligne de front nette (légère pointe au milieu), tempes dégagées
    f.poly((0, 0, 66, 0, 66, 8, 50, 8, 40, 7, 33, 9, 26, 7, 16, 8, 0, 8), HAIR)
    f.poly((0, 8, 5, 8, 4, 22, 0, 22), HAIR)                       # pattes
    f.poly((66, 8, 61, 8, 62, 22, 66, 22), HAIR)
    for sx in (1, -1):
        def px(x):
            return x if sx == 1 else 66 - x
        f.poly((px(9), 22, px(28), 19.5, px(28), 22, px(9), 25), LINE)          # sourcils droits, sévères
        top = 29 if aim else 28
        f.poly((px(12), top + 1, px(26), top, px(26), 33, px(12), 32.5), (244, 242, 238))   # yeux étroits
        def rx(x0, y0, x1, y1, c):
            f.rect(min(px(x0), px(x1)), y0, max(px(x0), px(x1)), y1, c)
        rx(17, top, 21, 33, rgb('#2a2228'))
        rx(12, top - 1, 26, top, LINE)                                          # paupière supérieure
        rx(12, 33, 26, 33, shade(SKIN, 0.78))
        rx(16, 36, 24, 36, shade(SKIN, 0.9))                                    # cerne léger
    f.rect(32, 35, 33, 42, shade(SKIN, 0.82))
    bd = shade(HAIR, 1.1)                                                    # barbe courte taillée : bande de mâchoire + menton
    f.poly((12, 44, 19, 44, 22, 52, 28, 52, 28, 54, 38, 54, 38, 52, 44, 52, 47, 44, 54, 44, 50, 54, 42, 60, 24, 60, 16, 54), bd)
    f.poly((26, 45, 40, 45, 38, 47, 28, 47), HAIR)                          # moustache fine
    f.rect(28, 49, 38, 49, rgb('#7a4a44'))


def _soft_hair_edge(ctx, frac, color):
    """Cheveux peints sur la tête avec un bord inférieur irrégulier (dégradé) : plus de bande noire carrée sous les mèches 3D."""
    import random
    rnd = random.Random(ctx.w * 13 + ctx.h)
    d = ctx.draw
    base = int(ctx.h * frac)
    d.rectangle([0, 0, ctx.w, max(0, base - 3)], fill=color)
    for x in range(ctx.w):
        for y in range(max(0, base - 3), min(ctx.h, base + 3)):
            if rnd.random() < 1.0 - (y - (base - 3)) / 6.0:
                d.point((x, y), fill=color)


def head_paint(ctx):
    if ctx.face == 'north':
        face_paint(ctx)
        return
    material(SKIN, grad=0.08, noise=2, edge=0.9)(ctx)
    if ctx.face in ('east', 'west', 'south', 'up'):
        _soft_hair_edge(ctx, 0.8 if ctx.face == 'south' else 1 if ctx.face == 'up' else 0.5, HAIR)


def glasses_fines(m, b):
    """Lunettes fines et anguleuses : verres allongés dont le coin extérieur est relevé, monture mince, branches visibles de profil."""
    hx, hz = b.head[0] / 2, b.head[2] / 2
    yl = b.head_y + b.head[1] * (1 - 30.5 / 60)
    fr = flat(rgb('#2a2a30'), 0.9)
    lens = flat(rgb('#d8e6ee'), 0.95)
    w, h = 2.6, 1.2
    for sx in (-1, 1):
        cx = sx * 1.9
        piv = [cx, yl, -hz - 0.3]
        rot = [0, 0, -sx * 9]
        m.cube('head', [cx - w / 2, yl - h / 2, -hz - 0.34], [w, h, 0.1], lens, pivot=piv, rotation=rot)
        m.cube('head', [cx - w / 2 - 0.05, yl + h / 2, -hz - 0.4], [w + 0.1, 0.12, 0.1], fr, pivot=piv, rotation=rot)
        m.cube('head', [cx - w / 2 - 0.05, yl - h / 2 - 0.12, -hz - 0.4], [w + 0.1, 0.12, 0.1], fr, pivot=piv, rotation=rot)
        m.cube('head', [cx - w / 2 - 0.1, yl - h / 2, -hz - 0.4], [0.12, h, 0.1], fr, pivot=piv, rotation=rot)
        m.cube('head', [cx + w / 2 - 0.02, yl - h / 2, -hz - 0.4], [0.12, h, 0.1], fr, pivot=piv, rotation=rot)
        m.cube('head', [sx * (hx + 0.06) - 0.06, yl + 0.1, -hz - 0.2], [0.12, 0.16, hz * 2 + 0.2], fr)    # branche (profil)
    m.cube('head', [-0.5, yl + 0.3, -hz - 0.4], [1.0, 0.12, 0.1], fr)


def beard_relief(m, b):
    hx, hz = b.head[0] / 2, b.head[2] / 2
    bd = flat(HAIR, 0.9)
    m.cube('head', [-2.2, b.head_y - 0.05, -hz - 0.14], [4.4, 1.5, 0.2], bd)                     # menton
    for sx in (-1, 1):
        m.cube('head', [sx * (hx + 0.08) - 0.1, b.head_y, -hz + 0.8], [0.2, 1.6, 2.4], bd)      # mâchoire (trois-quarts / profil)


def suit(m, b):
    sk = skin_mat(SKIN)
    suit_c, suit_l, shirt = rgb('#17171d'), rgb('#2c2c36'), rgb('#f2f0ec')
    sm = cloth(suit_c, suit_l, shade(suit_c, 0.7), folds=0, seed=700)

    def front(ctx):
        cloth(suit_c, suit_l, shade(suit_c, 0.72), ao_bottom=0.1, folds=0, seed=701)(ctx)
        if ctx.face == 'north':
            f = FaceGrid(ctx)
            f.poly((25, 0, 41, 0, 34, 30, 32, 30), shirt)                        # chemise
            f.poly((32, 4, 34, 4, 35, 28, 33, 31, 31, 28), rgb('#2a2a3a'))        # cravate sobre
            f.poly((24, 0, 31, 0, 31, 9), shade(shirt, 0.92))                      # col
            f.poly((42, 0, 35, 0, 35, 9), shade(shirt, 0.92))
            f.poly((19, 0, 25, 0, 33, 34, 29, 36), suit_l)                         # revers discrets
            f.poly((47, 0, 41, 0, 33, 34, 37, 36), suit_l)
            f.rect(33, 34, 33, 60, shade(suit_c, 0.6))                             # fermeture
            for y in (40, 50):
                f.rect(31, y, 32, y + 1, rgb('#3c3c48'))
            f.rect(10, 22, 19, 22, shade(suit_c, 0.55))                            # poche
    y0, y1 = b.hip_y + 0.2, b.shoulder_y + 0.6
    d2 = b.torso_d / 2
    m.cube('torso', [-b.torso_w / 2, y0 - 1.0, -d2], [b.torso_w, y1 - y0 + 1.0, b.torso_d], front)
    m.cube('torso', [-1.2, y1 - 0.2, -1.2], [2.4, 0.6, 2.4], skin_mat(shade(SKIN, 0.92)))
    m.cube('torso', [-1.7, y1 - 0.3, -1.6], [3.4, 0.7, 3.2], cloth(shirt, seed=703))          # col sobre
    m.bone('tails', [0, y0, d2], 'body', rotation=[-5, 0, 0])
    m.cube('tails', [-b.torso_w / 2 + 0.4, b.knee_y + 0.6, d2 - 0.3], [b.torso_w - 0.8, y0 - b.knee_y - 0.6, 0.6], sm)
    m.cube('tails', [-0.1, b.knee_y + 0.6, d2 + 0.25], [0.2, y0 - b.knee_y - 0.6, 0.1], flat(rgb('#0a0a0e'), 0.9))   # fente
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.arm_x
        m.box(f'{side}_arm', (cx, 0), b.elbow_y, (2.8, b.shoulder_y - b.elbow_y + 0.6, 2.9), sm)
        m.box(f'{side}_forearm', (cx, 0), b.wrist_y + 0.6, (2.7, b.elbow_y - b.wrist_y - 0.6, 2.8), sm)
        m.box(f'{side}_forearm', (cx, 0), b.wrist_y - 0.1, (2.9, 0.9, 3.0), cloth(shirt, seed=702))   # poignets blancs
        m.box(f'{side}_hand', (cx, 0), b.wrist_y - 2.3, (2.3, 2.3, 2.3), sk)
    m.cube('body', [-b.torso_w / 2 + 0.3, b.hip_y - 1.2, -1.7], [b.torso_w - 0.6, 1.5, 3.4], sm)
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.leg_x
        m.box(f'{side}_leg', (cx, 0), b.knee_y - 0.2, (2.8, b.hip_y - b.knee_y + 0.2, 2.9), sm)
        m.box(f'{side}_shin', (cx, 0), 1.0, (2.7, b.knee_y - 1.0, 2.8), sm)
        m.box(f'{side}_shin', (cx, -0.4), 0.0, (2.9, 1.1, 3.9), flat(rgb('#0e0e12'), 0.95))


def build():
    m = Model('gotoh', density=4, tex_width=512)
    skeleton(m, BODY, arm_out=3)
    head_box(m, BODY, head_paint, FACE_D, skin=SKIN)
    glasses_fines(m, BODY)
    beard_relief(m, BODY)
    build_hair(m)
    suit(m, BODY)
    m.cube('right_hand', [-BODY.arm_x - 0.6, BODY.wrist_y - 2.6, -1.6], [1.2, 1.2, 0.3], flat(rgb('#e8c860'), 1.0))
    m.animations = humanoid_animations(arm_swing=10, leg_swing=20, breath=1.0)
    return m


if __name__ == '__main__':
    model = build()
    model.save()
    write_expression(model, face_paint, FACE_D)
