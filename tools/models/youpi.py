"""
Menthuthuyoupi (anime 2011) — refonte d'après les références : le moins humain des trois gardes royaux.
Colosse (≈ 2,4 blocs) à la musculature énorme et à la tête petite ; peau rouge sombre ; cheveux noirs courts
plaqués vers l'arrière ; oreilles de forme irrégulière ; os du visage saillants (arcades, pommettes), yeux
toujours plissés, dents acérées ; jambes animales (cuisses massives, tibias inclinés vers l'arrière, pieds à deux
gros orteils ronds) ; il ne porte qu'un pantalon noir moulant.
Expression « froid » : rage (bouche ouverte sur les crocs).
"""
from __future__ import annotations

from adult import Body, head_box, skeleton, write_expression
from chibi import FaceGrid, cloth, flat, lock, skin_mat, strand_paint
from geolib import Model, humanoid_animations, material, rgb, shade

SKIN = rgb('#962a26')
SKIN_L = rgb('#b8453a')
SKIN_D = rgb('#4a1414')
HAIR = rgb('#1c1a1e')
HAIR_L = rgb('#3c3a44')
LINE = rgb('#220a0a')
EYE = rgb('#f2d24a')
PANTS = rgb('#141418')
PANTS_L = rgb('#2c2c36')

BODY = Body(head=(7.9, 8.3, 7.7), head_y=29.4, hip_y=15.4, knee_y=7.6, shoulder_y=27.6, arm_x=8.8, leg_x=2.7,
            torso_w=13.8, torso_d=10.0)
FACE_D = 7


def skin(k=1.0):
    return material(shade(SKIN, k), grad=0.12, noise=2, edge=0.86)


def mkh(lit):
    return lambda t: strand_paint(HAIR, HAIR_L, t, lit=lit, rim=rgb('#55525e'))


def build_crest(m):
    """Cheveux noirs courts plaqués vers l'arrière, oreilles irrégulières, arcades saillantes."""
    b = BODY
    top, hx, hz = b.top, b.head[0] / 2, b.head[2] / 2
    m.bone('hair', [0, top, 0], 'head')
    hair = cloth(HAIR, HAIR_L, shade(HAIR, 0.6), seed=190)
    m.cube('hair', [-hx - 0.1, top - 1.2, -hz + 0.5], [b.head[0] + 0.2, 1.0, b.head[2] - 0.2], hair)   # calotte basse
    m.cube('hair', [-hx - 0.2, top - 3.6, hz - 0.8], [b.head[0] + 0.4, 3.0, 1.0], hair)                 # nuque
    for i, x in enumerate((-2.4, -0.8, 0.8, 2.4)):                 # mèches plaquées vers l'arrière
        lock(m, f'y_h{i}', [x, top - 0.3, -hz + 0.3], 7.4, 2.4, 92 + 5 * (i % 2), (x / 2.4) * 8, mkh(0.3 - 0.05 * (i % 2)),
             flat=0.45, curve=(46, (x / 2.4) * 6), segs=4, root=1.15, tip=0.25, taper_pow=0.5)
    # os du visage saillants : arcade lourde qui avance, pommettes hautes, mâchoire plus large que le crâne
    m.cube('head', [-hx - 0.3, b.head_y + 4.6, -hz - 0.9], [b.head[0] + 0.6, 1.2, 1.1], skin(0.82))
    m.cube('head', [-1.0, b.head_y + 4.3, -hz - 1.1], [2.0, 0.8, 0.5], skin(0.78))                    # creux du nez
    m.cube('head', [-hx - 0.45, b.head_y - 0.2, -hz + 0.2], [b.head[0] + 0.9, 2.4, b.head[2] - 0.6], skin(0.9))  # mâchoire
    for sx in (-1, 1):
        m.cube('head', [sx * (hx - 1.3) - 1.1, b.head_y + 2.6, -hz - 0.6], [2.2, 1.3, 0.7], skin(1.1))  # pommettes
        # oreilles irrégulières plaquées au crâne : une masse aplatie, bord déchiqueté (encoches), lobe pendant
        ex = sx * (hx + 0.05)
        bn = f'ear{sx}'
        m.bone(bn, [ex, b.head_y + 3.0, 0.2], 'head', rotation=[0, -sx * 18, sx * 6])
        base = [ex - (0.5 if sx < 0 else 0), b.head_y + 1.4, -0.9]
        m.cube(bn, base, [0.5, 3.6, 2.6], skin(0.9))
        for k, (dy, dz, w, h, d) in enumerate(((2.6, -0.2, 1.4, 1.4, 1.6), (1.0, 0.6, 1.8, 1.6, 1.6),
                                                (-0.4, -0.4, 1.0, 1.5, 1.2), (3.4, 0.9, 0.9, 0.9, 1.0))):
            m.cube(bn, [ex - (w if sx < 0 else 0), b.head_y + 1.4 + dy, -0.9 + dz], [w, h, d],
                   skin(0.86 + 0.05 * (k % 2)), pivot=[ex, b.head_y + 1.4 + dy, 0], rotation=[18 * (k - 1.5), 0, sx * 10 * k])


def face_paint(ctx, mode='calme'):
    rage = mode == 'froid'
    material(SKIN, grad=0.06, noise=2, outline=False)(ctx)
    f = FaceGrid(ctx)
    f.rect(0, 0, 66, 8, HAIR)
    f.rect(6, 16, 60, 22, SKIN_D)                               # arcade sourcilière lourde
    for x0 in (12, 41):                                         # yeux toujours plissés : fentes étroites
        f.rect(x0, 25, x0 + 13, 28, (30, 6, 6))
        f.rect(x0 + 4, 26, x0 + 9, 27, EYE)
    for x0 in (8, 48):                                          # pommettes saillantes
        f.poly((x0, 32, x0 + 10, 36, x0 + 2, 40), SKIN_D)
    f.rect(30, 30, 36, 40, SKIN_D)                              # nez épaté
    f.rect(27, 38, 39, 41, SKIN_D)
    if rage:
        f.rect(16, 45, 50, 56, rgb('#3a0a10'))
        for x in range(18, 48, 5):
            f.poly((x, 45, x + 3, 45, x + 1.5, 49), (240, 236, 220))
            f.poly((x, 56, x + 3, 56, x + 1.5, 52), (240, 236, 220))
    else:                                                       # large bouche serrée : rangée de dents acérées visible
        f.rect(10, 47, 56, 53, rgb('#3a0a0c'))
        for x in range(11, 55, 4):
            f.poly((x, 47, x + 4, 47, x + 2, 51), (240, 236, 220))
            f.poly((x + 2, 53, x + 6, 53, x + 4, 49.5), (226, 220, 204))
        f.rect(9, 46, 10, 54, LINE)
        f.rect(56, 46, 57, 54, LINE)


def head_paint(ctx):
    if ctx.face == 'north':
        face_paint(ctx)
        return
    material(SKIN, grad=0.08, noise=2, edge=0.9)(ctx)
    if ctx.face in ('east', 'west', 'south', 'up'):
        ctx.draw.rectangle([0, 0, ctx.w, int(ctx.h * (1.0 if ctx.face == 'up' else 0.45))], fill=HAIR)


def build_body(m):
    b = BODY
    pants = cloth(PANTS, PANTS_L, shade(PANTS, 0.7), ao_top=0.1, folds=1, seed=201)
    y0, y1 = b.hip_y + 0.2, b.shoulder_y + 0.6
    d2 = b.torso_d / 2
    # torse énorme en V : dorsaux évasés, pectoraux massifs, abdominaux en blocs, trapèzes qui montent au crâne
    m.cube('torso', [-b.torso_w / 2 + 1.4, y0, -d2 + 0.4], [b.torso_w - 2.8, 5.0, b.torso_d - 0.8], skin(0.96))
    m.cube('torso', [-b.torso_w / 2, y0 + 4.8, -d2], [b.torso_w, y1 - y0 - 4.8, b.torso_d], skin())
    for sx in (-1, 1):
        m.cube('torso', [sx * (b.torso_w / 2) - (1.4 if sx > 0 else 0.2), y0 + 5.2, -d2 + 0.6], [1.6, 5.4, b.torso_d - 1.2],
               skin(0.9), pivot=[sx * b.torso_w / 2, y0 + 8, 0], rotation=[0, 0, sx * 8])               # dorsaux
        m.cube('torso', [sx * 3.0 - 2.6, y1 - 5.8, -d2 - 0.9], [5.2, 3.8, 1.0], skin(1.06), pivot=[sx * 3.0, y1 - 4, -d2], rotation=[0, 0, -sx * 12])           # pectoraux inclinés (moins plaque)
        m.cube('torso', [sx * 3.0 - 2.6, y1 - 6.0, -d2 - 0.7], [5.2, 0.4, 0.8], skin(0.78))           # ombre sous le pec
        for k in range(3):
            m.cube('torso', [sx * 1.3 - 1.1, y0 + 0.6 + k * 1.75, -d2 + 0.0], [2.2, 1.5, 0.5], skin(1.04 - 0.02 * k))
    m.cube('torso', [-2.4, y1 - 0.2, -2.2], [4.8, 1.6, 4.4], skin(0.88))                           # cou épais
    # appendices dorsaux organiques (excroissances de chair qui partent des omoplates, pas des plaques)
    for sx, (dx, dy, L, rz) in ((-1, (-3.6, 4.0, 6.0, 26)), (1, (3.6, 4.0, 6.0, -26)), (-1, (-2.0, 1.0, 4.4, 14)), (1, (2.0, 1.0, 4.4, -14))):
        lock(m, f'y_dorsal{dx}', [dx, y1 - dy, d2 + 0.1], L, 2.2, 150, rz, lambda t: skin(0.9 - 0.2 * t), flat=0.8,
             curve=(-24, -rz * 0.5), segs=4, root=1.0, tip=0.1, taper_pow=0.7, parent='torso')
    for sx in (-1, 1):
        m.cube('torso', [sx * 3.6 - 2.6, y1 - 0.6, -2.6], [5.2, 2.6, 5.4], skin(0.94),
               pivot=[sx * 3.4, y1, 0], rotation=[0, 0, -sx * 26])                                 # trapèzes
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.arm_x
        m.box(f'{side}_arm', (cx, 0), b.shoulder_y - 4.2, (7.0, 5.6, 6.8), skin(0.98))           # deltoïde
        m.box(f'{side}_arm', (cx, 0), b.elbow_y, (5.8, b.shoulder_y - b.elbow_y - 3.2, 5.8), skin())
        m.box(f'{side}_arm', (cx, -0.6), b.elbow_y + 1.0, (5.0 + 0.6 * sx, 3.6, 5.6), skin(1.05))            # biceps (asymétrique)
        m.box(f'{side}_forearm', (cx, 0), b.wrist_y + 0.2, (5.6, b.elbow_y - b.wrist_y - 0.2, 5.6), skin(0.97))
        m.box(f'{side}_forearm', (cx, 0), b.elbow_y - 3.6, (6.2, 3.0, 6.0), skin(1.02))          # avant-bras gonflé
        m.box(f'{side}_hand', (cx, 0), b.wrist_y - 3.8, (4.8, 4.0, 4.8), skin(0.95))
        for k in range(4):
            m.cube(f'{side}_hand', [cx - 2.0 + k * 1.05, b.wrist_y - 4.8, -2.2], [0.9, 1.2, 1.0], skin(0.88))
    # pantalon noir moulant (seul vêtement) ; jambes animales : cuisses massives, tibias inclinés vers l'arrière,
    # talon haut, pieds à deux gros orteils ronds
    m.cube('body', [-b.torso_w / 2 + 1.0, b.hip_y - 1.8, -2.9], [b.torso_w - 2.0, 2.4, 5.8], pants)
    for side, sx in (('right', -1), ('left', 1)):
        cx = sx * b.leg_x
        m.cube(f'{side}_leg', [cx - 3.0, b.knee_y - 0.6, -3.6], [6.0, b.hip_y - b.knee_y + 0.8, 7.2], pants,
               pivot=[cx, b.hip_y, 0], rotation=[16, 0, 0])                                        # cuisse massive, genou en avant
        m.cube(f'{side}_leg', [cx - 2.4, b.knee_y - 1.2, -4.8], [4.8, 2.6, 2.6], pants,
               pivot=[cx, b.hip_y, 0], rotation=[16, 0, 0])                                        # genou
        k = 1.0 if sx < 0 else 0.7                                                          # jambes non identiques
        m.cube(f'{side}_leg', [cx - 0.7, b.knee_y + 1.0, -5.6], [1.4, 1.4 + 1.2 * k, 1.6], skin(1.1),
               pivot=[cx, b.hip_y, 0], rotation=[16, 0, 0])                                        # pointe osseuse du genou
        m.cube(f'{side}_leg', [cx - 3.3 * sx - 0.5 + (0.3 if sx > 0 else -0.3), b.knee_y + 2.5, -2.4], [1.0, 3.8 * k, 4.8], skin(0.9),
               pivot=[cx, b.hip_y, 0], rotation=[16, 0, 0])                                        # crête de cuisse
        m.cube(f'{side}_shin', [cx - 2.2, 1.6, -0.6], [4.4, b.knee_y - 0.6, 4.4], pants,
               pivot=[cx, b.knee_y, -2.0], rotation=[-30, 0, 0])                                      # tibia incliné
        m.cube(f'{side}_shin', [cx - 1.8, 0.4, 1.4], [3.6, 3.0, 2.8], skin(0.86))                  # talon haut (jarret)
        m.cube(f'{side}_shin', [cx - 2.4, 0.0, -1.6], [4.8, 1.6, 3.2], skin(0.86))                 # plante lourde
        for k, ox in enumerate((-1.25, 1.25)):                                                     # deux gros orteils ronds
            m.cube(f'{side}_shin', [cx + ox - 1.3, 0.0, -3.4], [2.6, 2.2, 2.6], skin(0.94 + 0.04 * k))
            m.cube(f'{side}_shin', [cx + ox - 1.0, 0.25, -3.9], [2.0, 1.6, 0.6], skin(0.98))       # bout arrondi
            m.cube(f'{side}_shin', [cx + ox - 0.8, 0.0, -4.0], [1.6, 0.5, 0.5], flat(rgb('#3a1210'), 0.9))  # ongle


def build():
    m = Model('youpi', density=4, tex_width=512)
    skeleton(m, BODY, arm_out=8, leg_out=3)
    head_box(m, BODY, head_paint, FACE_D, skin=SKIN, ears=False)
    build_crest(m)
    build_body(m)
    m.animations = humanoid_animations(arm_swing=14, leg_swing=20, breath=1.6)
    return m


if __name__ == '__main__':
    model = build()
    model.save()
    write_expression(model, face_paint, FACE_D)
