"""
Hanzo, ninja de Jappon (tenue de l'examen des Hunters, 287e) — même style. Taille moyenne (≈ 1,7 bloc) ; crâne
entièrement rasé et luisant, sourcils plumeux effilés, yeux ronds vifs, sourire fier ; haut noir moulant à épaulières
matelassées épaisses, foulard rouge noué au cou, bandelettes crème aux poignets et chevilles (tissu enroulé),
bandoulière en diagonale, pantalon gris, chaussures sombres ; aucune arme.
Expression « froid » : sérieux du ninja (yeux plissés, bouche serrée).
"""
from __future__ import annotations

from adult import Body, head_box, skeleton, write_expression
from chibi import FaceGrid, cloth, flat, skin_mat
from geolib import Model, humanoid_animations, material, rgb, shade

SKIN = rgb('#e8c4a2')
LINE = rgb('#22181a')
NINJA = rgb('#1c1c22')
NINJA_L = rgb('#34343e')
WRAP = rgb('#ece4cc')
GREY = rgb('#7c8088')
GREY_L = rgb('#9498a0')
RED = rgb('#c4262e')
RED_D = rgb('#8a1a22')

BODY = Body(head=(7.8, 8.2, 7.6), head_y=19.8, hip_y=10.8, knee_y=5.5, shoulder_y=18.4, arm_x=4.4, leg_x=1.7,
            torso_w=6.2, torso_d=3.4)
FACE_D = 7


def face_paint(ctx, mode='calme'):
    ser = mode == 'froid'
    material(SKIN, grad=0.05, noise=2, outline=False)(ctx)
    f = FaceGrid(ctx)
    f.rect(16, 2, 50, 6, shade(SKIN, 1.12))                         # reflet du crâne
    for sx in (1, -1):                                              # sourcils plumeux : base épaisse, pointe effilée
        def px(x):
            return x if sx == 1 else 66 - x
        f.poly((px(26), 19, px(18), 17, px(10), 18, px(8), 20, px(18), 20, px(26), 23), LINE)
        f.poly((px(14), 17, px(11), 14, px(15), 16.5), LINE)
        f.poly((px(21), 17.5, px(19), 14.5, px(23), 17), LINE)
        f.poly((px(9), 20, px(6), 22, px(9), 22), LINE)
    for x0 in (12, 40):
        top = 28 if ser else 25
        f.rect(x0, top, x0 + 14, 34, (246, 244, 240))
        f.rect(x0 + 5, top + 1, x0 + 10, 33, (14, 10, 8))
        f.rect(x0 + 6, top + 1, x0 + 7, top + 2, (255, 255, 255))
    f.rect(31, 35, 34, 42, shade(SKIN, 0.84))
    if ser:
        f.rect(27, 49, 39, 49, rgb('#7a4a40'))
    else:
        f.poly((24, 46, 42, 46, 39, 50, 27, 50), rgb('#6a2a28'))
        f.rect(25, 46, 41, 47, (250, 250, 250))


def head_paint(ctx):
    if ctx.face == 'north':
        face_paint(ctx)
        return
    material(SKIN, grad=0.1, noise=2, edge=0.9)(ctx)
    if ctx.face == 'up':
        f = FaceGrid(ctx)
        f.rect(18, 18, 40, 30, shade(SKIN, 1.14))
    elif ctx.face in ('east', 'west', 'south'):                   # ombrage du crâne (moins lisse/cubique de profil)
        f = FaceGrid(ctx)
        f.rect(0, 0, 66, 6, shade(SKIN, 0.9))
        f.rect(0, 6, 66, 10, shade(SKIN, 0.95))


def build():
    m = Model('hanzo', density=4, tex_width=512)
    b = BODY
    skeleton(m, b, arm_out=3)
    head_box(m, b, head_paint, FACE_D, skin=SKIN)
    hx, hz, top = b.head[0] / 2, b.head[2] / 2, b.top
    # crâne arrondi (bords du cube adoucis)
    m.cube('head', [-hx + 0.6, top - 0.2, -hz + 0.6], [b.head[0] - 1.2, 0.7, b.head[2] - 1.2], skin_mat(shade(SKIN, 1.05)))
    m.cube('head', [-hx - 0.3, b.head_y + 2.0, -hz + 0.8], [b.head[0] + 0.6, b.head[1] - 3.2, b.head[2] - 1.6], skin_mat(shade(SKIN, 0.98)))
    m.cube('head', [-hx + 0.8, b.head_y + 2.0, hz - 0.3], [b.head[0] - 1.6, b.head[1] - 3.2, 0.6], skin_mat(shade(SKIN, 0.96)))
    ninja = cloth(NINJA, NINJA_L, shade(NINJA, 0.7), folds=2, seed=730)
    pad = cloth(shade(NINJA, 1.15), NINJA_L, shade(NINJA, 0.6), folds=3, seed=735)
    wrap = cloth(WRAP, shade(WRAP, 1.05), shade(WRAP, 0.75), folds=6, seed=731)
    pants = cloth(GREY, GREY_L, shade(GREY, 0.7), ao_top=0.1, folds=3, seed=736)
    scarf = cloth(RED, shade(RED, 1.15), RED_D, folds=4, seed=737)
    dark = cloth(rgb('#2a3240'), seed=732)
    y0, y1 = b.hip_y + 0.2, b.shoulder_y + 0.6
    d2 = b.torso_d / 2
    m.cube('torso', [-b.torso_w / 2, y0, -d2], [b.torso_w, y1 - y0, b.torso_d], ninja)
    m.cube('torso', [-1.6, y1 - 0.6, -1.6], [3.2, 1.2, 3.2], ninja)
    m.cube('torso', [-b.torso_w / 2 - 0.15, y0 - 0.2, -d2 - 0.15], [b.torso_w + 0.3, 1.4, b.torso_d + 0.3], dark)
    # bandoulière en diagonale (épaule droite -> hanche gauche), sur le devant et le dos
    m.cube('torso', [-b.torso_w / 2 - 0.1, y1 - 4.6, -d2 - 0.12], [b.torso_w + 0.2, 0.8, b.torso_d + 0.24], cloth(rgb('#3a2a24'), seed=733),
           pivot=[0, y1 - 4.2, 0], rotation=[0, 0, 30])
    # foulard rouge noué : tour de cou souple, nœud sur le côté et deux pans qui flottent (pas un col rigide)
    m.cube('torso', [-2.1, y1 - 0.5, -2.1], [4.2, 1.5, 4.2], scarf, pivot=[0, y1 + 0.2, 0], rotation=[0, 0, 3])
    m.cube('torso', [-2.3, y1 - 0.9, -2.3], [4.6, 0.7, 4.6], scarf, pivot=[0, y1, 0], rotation=[0, 0, -6])
    m.cube('torso', [0.9, y1 - 1.5, -2.6], [1.6, 1.6, 1.0], scarf, pivot=[1.7, y1 - 0.7, -2.1], rotation=[0, 0, 20])     # nœud
    m.cube('torso', [0.5, y1 - 4.2, -2.55], [0.9, 2.8, 0.45], scarf, pivot=[1.0, y1 - 1.4, -2.3], rotation=[0, 0, 10])
    m.cube('torso', [1.7, y1 - 3.6, -2.5], [0.9, 2.2, 0.45], scarf, pivot=[2.0, y1 - 1.4, -2.3], rotation=[0, 0, -18])
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.arm_x
        m.box(f'{side}_arm', (cx, 0), b.elbow_y, (2.7, b.shoulder_y - b.elbow_y + 0.6, 2.8), ninja)
        # épaulière matelassée épaisse : coque + rebord + coussin, déborde au-dessus et à l'extérieur
        m.box(f'{side}_arm', (cx + sx * 0.5, 0), b.shoulder_y - 1.4, (4.0, 2.6, 4.2), pad)
        m.box(f'{side}_arm', (cx + sx * 0.8, 0), b.shoulder_y - 0.4, (3.4, 0.9, 3.6), pad)
        m.box(f'{side}_arm', (cx + sx * 0.5, 0), b.shoulder_y - 1.6, (4.2, 0.5, 4.4), dark)
        m.box(f'{side}_forearm', (cx, 0), b.wrist_y + 2.0, (2.8, b.elbow_y - b.wrist_y - 2.0, 2.9), ninja)
        # bandelette de poignet : tours de tissu qui se chevauchent légèrement
        for k in range(4):
            m.cube(f'{side}_forearm', [cx - 1.5 - 0.02 * k, b.wrist_y + 0.1 + k * 0.52, -1.5], [3.0 + 0.04 * k, 0.62, 3.0], wrap,
                   pivot=[cx, b.wrist_y + 0.4 + k * 0.52, 0], rotation=[0, 0, (4 if k % 2 else -4)])
        m.box(f'{side}_hand', (cx, 0), b.wrist_y - 2.2, (2.3, 2.2, 2.3), skin_mat(SKIN))
    m.cube('body', [-b.torso_w / 2 + 0.3, b.hip_y - 1.2, -1.6], [b.torso_w - 0.6, 1.4, 3.2], pants)
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.leg_x
        m.box(f'{side}_leg', (cx, 0), b.knee_y - 0.2, (2.8, b.hip_y - b.knee_y + 0.2, 2.9), pants)
        m.box(f'{side}_shin', (cx, 0), 1.9, (2.7, b.knee_y - 1.9, 2.8), pants)
        for k in range(4):                                            # bandelette de cheville
            m.cube(f'{side}_shin', [cx - 1.45 - 0.02 * k, 0.9 + k * 0.5, -1.5], [2.9 + 0.04 * k, 0.6, 3.0], wrap,
                   pivot=[cx, 1.2 + k * 0.5, 0], rotation=[0, 0, (-4 if k % 2 else 4)])
        m.box(f'{side}_shin', (cx, -0.3), 0.0, (2.7, 0.9, 3.5), cloth(rgb('#26262c'), seed=734))
    m.animations = humanoid_animations(arm_swing=16, leg_swing=24, breath=1.0)
    return m


if __name__ == '__main__':
    model = build()
    model.save()
    write_expression(model, face_paint, FACE_D)
