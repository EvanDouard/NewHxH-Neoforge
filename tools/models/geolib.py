"""
Générateur de modèles GeckoLib pour les personnages du mod (voir la carte Trello « Modèles, apparences et sons »).

Un modèle = des os (pivot, parent, rotation) portant des cubes ; chaque face de cube est peinte par une fonction à
une densité donnée (pixels de texture par pixel de modèle), puis rangée automatiquement dans la texture. Le script
écrit :
    assets/hxh/geo/entity/npc/<id>.geo.json
    assets/hxh/animations/entity/npc/<id>.animation.json
    assets/hxh/textures/entity/npc_geo/<id>.png
    build/model-previews/<id>.png   (aperçu 3D : face, trois-quarts, profil, dos + texture)

Repère (géométrie Bedrock, comme dans Blockbench) : pixels, Y vers le haut, pieds à y = 0, l'avant regarde vers -Z
(face « north »), le côté gauche du personnage est en +X (comme dans les modèles de référence).
"""
from __future__ import annotations

import json
import math
import os
import random

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'hxh')
PREVIEWS = os.path.join(ROOT, 'build', 'model-previews')

FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def to_geckolib(rot):
    """Rotation de l'aperçu -> rotation écrite dans le fichier. GeckoLib inverse les axes X et Z par rapport à
    notre aperçu (vérifié en jeu sur les mèches de Gon) : on les inverse ici pour que le jeu montre l'aperçu."""
    return [-rot[0], rot[1], -rot[2]]


# ---------------------------------------------------------------------------------------------------------------
# Couleurs

def rgb(c):
    if c is None:
        return None
    if isinstance(c, tuple):
        return c if len(c) == 4 else (*c, 255)
    c = c.lstrip('#')
    if len(c) == 6:
        c += 'ff'
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4, 6))


def shade(c, k):
    r, g, b, a = rgb(c)
    if k >= 1:
        t = k - 1
        return (min(255, int(r + (255 - r) * t)), min(255, int(g + (255 - g) * t)), min(255, int(b + (255 - b) * t)), a)
    return (int(r * k), int(g * k), int(b * k), a)


def mix(a, b, t):
    a, b = rgb(a), rgb(b)
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(4))


# ---------------------------------------------------------------------------------------------------------------
# Peintures de face

class FaceCtx:
    """Contexte d'une face : taille en texels (w, h), dessin PIL dans une image dédiée."""

    def __init__(self, face, w, h, density):
        self.face, self.w, self.h, self.density = face, w, h, density
        self.img = Image.new('RGBA', (w, h), (0, 0, 0, 0))
        self.draw = ImageDraw.Draw(self.img)


def material(base, top=1.12, bottom=0.82, edge=0.78, noise=5, grad=0.16, outline=True, seed=0, side_dark=0.93):
    """Peinture « manga » : dégradé vertical, dessus clair, dessous sombre, bords assombris, grain léger."""
    base = rgb(base)

    def paint(ctx: FaceCtx):
        rnd = random.Random(hash((ctx.face, ctx.w, ctx.h, seed)) & 0xffffffff)
        px = ctx.img.load()
        for y in range(ctx.h):
            for x in range(ctx.w):
                if ctx.face == 'up':
                    c = shade(base, top)
                elif ctx.face == 'down':
                    c = shade(base, bottom)
                else:
                    t = y / max(1, ctx.h - 1)
                    c = shade(base, 1 + grad * (0.5 - t))
                    if ctx.face in ('east', 'west'):
                        c = shade(c, side_dark)
                    if ctx.face == 'south':
                        c = shade(c, 0.95)
                if outline and (x == 0 or x == ctx.w - 1 or y == ctx.h - 1 or (ctx.face in ('up', 'down') and y == 0)):
                    c = shade(c, edge)
                d = rnd.randint(-noise, noise) if noise else 0
                px[x, y] = (max(0, min(255, c[0] + d)), max(0, min(255, c[1] + d)), max(0, min(255, c[2] + d)), c[3])
    return paint


def layered(*painters):
    def paint(ctx):
        for p in painters:
            if p is not None:
                p(ctx)
    return paint


def only(faces, painter):
    def paint(ctx):
        if ctx.face in faces:
            painter(ctx)
    return paint


def clear():
    def paint(ctx):
        ctx.img.paste((0, 0, 0, 0), (0, 0, ctx.w, ctx.h))
    return paint


# ---------------------------------------------------------------------------------------------------------------
# Modèle

class Cube:
    def __init__(self, origin, size, paint, density, inflate=0.0, pivot=None, rotation=None, name=None):
        self.origin, self.size, self.paint, self.density = list(origin), list(size), paint, density
        self.inflate, self.pivot, self.rotation, self.name = inflate, pivot, rotation, name
        self.uv = {}


class Bone:
    def __init__(self, name, pivot, parent=None, rotation=None):
        self.name, self.pivot, self.parent, self.rotation = name, list(pivot), parent, rotation
        self.cubes = []


class Model:
    def __init__(self, ident, density=4, tex_width=512):
        self.id = ident
        self.density = density
        self.tex_width = tex_width
        self.bones = {}
        self.order = []
        self.animations = {}

    def bone(self, name, pivot, parent=None, rotation=None):
        b = Bone(name, pivot, parent, rotation)
        self.bones[name] = b
        self.order.append(name)
        return b

    def cube(self, bone, origin, size, paint, density=None, inflate=0.0, pivot=None, rotation=None, name=None):
        c = Cube(origin, size, paint, density or self.density, inflate, pivot, rotation, name)
        self.bones[bone].cubes.append(c)
        return c

    def box(self, bone, center_xz, y0, size, paint, **kw):
        """Cube décrit par son centre en X/Z et sa base en Y (plus lisible pour un corps)."""
        cx, cz = center_xz
        w, h, d = size
        return self.cube(bone, [cx - w / 2, y0, cz - d / 2], size, paint, **kw)

    # ---- texture : chaque face peinte puis rangée (étagères)
    def _face_dims(self, c, face):
        w, h, d = c.size
        dims = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
        fw, fh = dims[face]
        return max(1, int(round(fw * c.density))), max(1, int(round(fh * c.density)))

    def bake(self):
        items = []
        for bn in self.order:
            for c in self.bones[bn].cubes:
                for f in FACES:
                    w, h = self._face_dims(c, f)
                    items.append((c, f, w, h))
        items.sort(key=lambda it: -it[3])
        W = self.tex_width
        x = y = shelf = 0
        placed = []
        for c, f, w, h in items:
            if x + w > W:
                x, y, shelf = 0, y + shelf, 0
            placed.append((c, f, x, y, w, h))
            x += w
            shelf = max(shelf, h)
        H = y + shelf
        H = 1 << max(4, (H - 1).bit_length())
        tex = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        for c, f, px, py, w, h in placed:
            ctx = FaceCtx(f, w, h, c.density)
            c.paint(ctx)
            tex.paste(ctx.img, (px, py))
            c.uv[f] = (px, py, w, h)
        self.texture = tex
        return tex

    def geo_json(self):
        bones = []
        for bn in self.order:
            b = self.bones[bn]
            jb = {'name': b.name, 'pivot': [round(v, 4) for v in b.pivot]}
            if b.parent:
                jb['parent'] = b.parent
            if b.rotation:
                jb['rotation'] = to_geckolib(b.rotation)
            cubes = []
            for c in b.cubes:
                jc = {'origin': [round(v, 4) for v in c.origin], 'size': [round(v, 4) for v in c.size]}
                if c.inflate:
                    jc['inflate'] = c.inflate
                if c.rotation:
                    jc['pivot'] = [round(v, 4) for v in (c.pivot or [c.origin[i] + c.size[i] / 2 for i in range(3)])]
                    jc['rotation'] = to_geckolib(c.rotation)
                jc['uv'] = {f: {'uv': [c.uv[f][0], c.uv[f][1]], 'uv_size': [c.uv[f][2], c.uv[f][3]]} for f in FACES}
                cubes.append(jc)
            if cubes:
                jb['cubes'] = cubes
            bones.append(jb)
        ys = [c.origin[1] + c.size[1] for b in self.bones.values() for c in b.cubes]
        height = max(ys) / 16
        return {
            'format_version': '1.12.0',
            'minecraft:geometry': [{
                'description': {
                    'identifier': 'geometry.hxh.' + self.id,
                    'texture_width': self.texture.width, 'texture_height': self.texture.height,
                    'visible_bounds_width': round(max(2, height), 1), 'visible_bounds_height': round(height + 1, 1),
                    'visible_bounds_offset': [0, round(height / 2 + 0.25, 2), 0],
                },
                'bones': bones,
            }],
        }

    def save(self):
        self.bake()
        geo = os.path.join(ASSETS, 'geo', 'entity', 'npc', self.id + '.geo.json')
        anim = os.path.join(ASSETS, 'animations', 'entity', 'npc', self.id + '.animation.json')
        tex = os.path.join(ASSETS, 'textures', 'entity', 'npc_geo', self.id + '.png')
        for p in (geo, anim, tex):
            os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(geo, 'w') as f:
            json.dump(self.geo_json(), f, separators=(',', ':'))
        if 'idle' in self.animations:      # personnages humanoïdes : poses tenues communes (méditation, prière)
            from poses import pose_animations
            for k, v in pose_animations(self).items():
                self.animations.setdefault(k, v)
        anims = json.loads(json.dumps(self.animations))
        for a in anims.values():
            for bone in a.get('bones', {}).values():
                if 'rotation' in bone:
                    bone['rotation'] = {t: to_geckolib(v) for t, v in bone['rotation'].items()}
        with open(anim, 'w') as f:
            json.dump({'format_version': '1.8.0', 'animations': anims}, f, indent=1)
        self.texture.save(tex)
        preview(self, os.path.join(PREVIEWS, self.id + '.png'), px=getattr(self, 'px', 11), canvas=getattr(self, 'canvas', (300, 520)))
        if os.environ.get('HXH_REVUE'):
            revue_views(self, os.environ['HXH_REVUE'])
        n = sum(len(b.cubes) for b in self.bones.values())
        print(f'{self.id}: {len(self.bones)} os, {n} cubes, texture {self.texture.size}')


# ---------------------------------------------------------------------------------------------------------------
# Aperçu (rendu logiciel orthographique)

def _rot(rx, ry, rz):
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    m = lambda a, b: [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return m(Rz, m(Ry, Rx))


def _apply(R, p):
    return tuple(sum(R[i][k] * p[k] for k in range(3)) for i in range(3))


def _rotate_about(p, pivot, rot):
    if not rot or not any(rot):
        return p
    R = _rot(*[math.radians(a) for a in rot])
    q = _apply(R, (p[0] - pivot[0], p[1] - pivot[1], p[2] - pivot[2]))
    return (q[0] + pivot[0], q[1] + pivot[1], q[2] + pivot[2])


def _face_quad(c, f):
    i = c.inflate
    x0, y0, z0 = c.origin[0] - i, c.origin[1] - i, c.origin[2] - i
    x1, y1, z1 = c.origin[0] + c.size[0] + i, c.origin[1] + c.size[1] + i, c.origin[2] + c.size[2] + i
    # coins dans l'ordre (haut-gauche, haut-droit, bas-droit, bas-gauche) vus de l'extérieur de la face
    return {
        'north': [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)],
        'south': [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)],
        'east': [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)],
        'west': [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)],
        'up': [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)],
        'down': [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
    }[f]


def _affine(rot, pivot):
    """Matrice 4x4 : rotation (degrés, ordre Z·Y·X) autour d'un pivot."""
    import numpy as np
    R = np.array(_rot(*[math.radians(a) for a in rot]))
    M = np.eye(4)
    M[:3, :3] = R
    pv = np.array(pivot, dtype=float)
    M[:3, 3] = pv - R @ pv
    return M


def render(model, yaw=0, pitch=0, px=11, canvas=(300, 520), pose=None):
    """Rendu orthographique : chaque face est une parallélogramme à l'écran, sa texture y est plaquée par une
    transformation affine (peintre : faces triées de la plus lointaine à la plus proche)."""
    import numpy as np
    pose = pose or {}
    tex = model.texture.convert('RGBA')
    view = np.eye(4)
    view[:3, :3] = np.array(_rot(math.radians(pitch), math.radians(yaw), 0))
    W, H = canvas
    light = np.array((-0.45, 0.7, -0.55))
    light /= np.linalg.norm(light)
    world = {}

    def bone_m(bn):
        if bn in world:
            return world[bn]
        b = model.bones[bn]
        rot = list(b.rotation or [0, 0, 0])
        pos = None
        if b.name in pose:
            pr = pose[b.name]
            if isinstance(pr, dict):          # {'rot': [...], 'pos': [...]} comme une image d'animation
                pos = pr.get('pos')
                pr = pr.get('rot', [0, 0, 0])
            rot = [rot[i] + pr[i] for i in range(3)]
        M = _affine(rot, b.pivot) if any(rot) else np.eye(4)
        if pos and any(pos):
            T = np.eye(4)
            T[:3, 3] = pos
            M = T @ M
        if b.parent:
            M = bone_m(b.parent) @ M
        world[bn] = M
        return M

    faces = []
    for bn in model.order:
        if isinstance(pose.get(bn), dict) and pose[bn].get('hide'):
            continue
        BM = view @ bone_m(bn)
        for c in model.bones[bn].cubes:
            CM = BM
            if c.rotation and any(c.rotation):
                CM = BM @ _affine(c.rotation, c.pivot or [c.origin[i] + c.size[i] / 2 for i in range(3)])
            for f in FACES:
                u, v, w, h = c.uv[f]
                if w <= 0 or h <= 0:
                    continue
                pts = np.array([list(p) + [1.0] for p in _face_quad(c, f)]) @ CM.T
                P = pts[:, :3]
                ax, ay = P[1] - P[0], P[3] - P[0]
                n = np.cross(ax, ay)
                ln = np.linalg.norm(n)
                if ln < 1e-9:
                    continue
                n /= ln
                if n[2] > 0.05:
                    continue
                k = 0.55 + 0.45 * max(0.0, float(n @ light))
                faces.append((-P[:, 2].sum(), P, (u, v, w, h), k))
    faces.sort(key=lambda t: t[0])
    img = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    for _, P, (u, v, w, h), k in faces:
        S = np.stack([W / 2 + P[:, 0] * px, H - 18 - (P[:, 1] + getattr(model, 'yoff', 0)) * px], axis=1)
        e1, e2 = S[1] - S[0], S[3] - S[0]
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 0.05:
            continue
        x0, y0 = np.floor(S.min(axis=0)).astype(int)
        x1, y1 = np.ceil(S.max(axis=0)).astype(int)
        bw, bh = x1 - x0 + 1, y1 - y0 + 1
        if bw <= 0 or bh <= 0 or bw > 4 * W or bh > 4 * H:
            continue
        patch = tex.crop((u, v, u + w, v + h))
        r, g, b, a = patch.split()
        lut = [int(i * k) for i in range(256)]
        a = a.point(lambda q: 255 if q >= 20 else 0)
        patch = Image.merge('RGBA', (r.point(lut), g.point(lut), b.point(lut), a))
        # écran (X, Y) -> texture (tx, ty) : [X - S0] = e1 * tx/w + e2 * ty/h
        inv = np.array([[e2[1], -e2[0]], [-e1[1], e1[0]]]) / det
        A = np.diag([w, h]) @ inv
        o = np.array([x0, y0]) - S[0]
        # échantillonnage au centre des pixels
        o = o + 0.5
        coeffs = (A[0, 0], A[0, 1], A[0, 0] * o[0] + A[0, 1] * o[1],
                  A[1, 0], A[1, 1], A[1, 0] * o[0] + A[1, 1] * o[1])
        out = patch.transform((int(bw), int(bh)), Image.AFFINE, coeffs, resample=Image.NEAREST)
        img.alpha_composite(out, (int(x0), int(y0)))
    return img


VIEWS = ((0, -4, 'face'), (-35, -14, 'trois-quarts'), (-90, -4, 'profil'), (145, -14, 'trois-quarts dos'),
         (180, -4, 'dos'), (0, -70, 'dessus'))


def preview(model, path, px=11, canvas=(300, 520)):
    views = []
    for a, p, label in (getattr(model, 'views', None) or [(a, p, l, None) for a, p, l in VIEWS]) if False else [
            (v[0], v[1], v[2]) for v in (getattr(model, 'views', None) or VIEWS)]:
        pose = None
        if getattr(model, 'views', None):
            pose = [v for v in model.views if v[2] == label][0][3]
        v = render(model, a, p, px=px, canvas=canvas, pose=pose)
        ImageDraw.Draw(v).text((6, 4), label, fill=(230, 230, 230, 255))
        views.append(v)
    W, H = views[0].size
    tw = min(512, model.texture.width)
    th = int(model.texture.height * tw / model.texture.width)
    sheet = Image.new('RGBA', (W * len(views) + tw + 16, max(H, th + 16)), (58, 62, 70, 255))
    for i, v in enumerate(views):
        sheet.alpha_composite(v, (i * W, 0))
    sheet.alpha_composite(model.texture.resize((tw, th), Image.NEAREST), (W * len(views) + 8, 8))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    sheet.save(path)
    import json as _j
    labels = [(v[2]) for v in (getattr(model, 'views', None) or VIEWS)]
    with open(path[:-4] + '.json', 'w') as _f:
        _j.dump({'tile': [W, H], 'labels': labels}, _f)


def revue_views(model, outdir, target=1500):
    """Vues pour la revue en PDF : chaque vue cadrée sur le modèle entier (fond transparent), à une grande taille.
    Une première passe en petit mesure l'étendue, la seconde rend à l'échelle voulue. Écrit <id>__<n>_<vue>.png."""
    os.makedirs(outdir, exist_ok=True)
    spec = getattr(model, 'views', None) or [(a, p, l, None) for a, p, l in VIEWS]
    saved = []
    old = getattr(model, 'yoff', 0)
    try:
        for i, (a, p, label, pose) in enumerate(spec):
            px0, C = 3.0, 3200
            model.yoff = (C / 2 - 18) / px0           # origine au centre de la grande toile
            im = render(model, a, p, px=px0, canvas=(C, C), pose=pose)
            bb = im.getbbox()
            if not bb:
                continue
            ext = max(abs(bb[0] - C / 2), abs(bb[2] - C / 2), abs(bb[1] - C / 2), abs(bb[3] - C / 2)) / px0   # unités du modèle
            size = max(bb[2] - bb[0], bb[3] - bb[1]) / px0
            px = target / max(size, 1e-3)
            side = int(2 * ext * px + 60)
            model.yoff = (side / 2 - 18) / px
            im = render(model, a, p, px=px, canvas=(side, side), pose=pose)
            bb = im.getbbox()
            if not bb:
                continue
            im = im.crop((max(0, bb[0] - 12), max(0, bb[1] - 12), min(side, bb[2] + 12), min(side, bb[3] + 12)))
            f = os.path.join(outdir, '%s__%d_%s.png' % (model.id, i, label.replace('/', '-').replace(' ', '_')))
            im.save(f)
            saved.append(f)
    finally:
        model.yoff = old
    return saved


# ---------------------------------------------------------------------------------------------------------------
# Animations communes (noms attendus par NpcEntity : idle, walk)

def kf(**frames):
    return {('%.2f' % float(k[1:].replace('_', '.'))): v for k, v in frames.items()}


def humanoid_animations(arm_swing=28, leg_swing=30, breath=1.6):
    return {
        'idle': {
            'loop': True, 'animation_length': 3.0,
            'bones': {
                'torso': {'rotation': {'0.0': [0, 0, 0], '1.5': [-breath, 0, 0], '3.0': [0, 0, 0]}},
                'right_arm': {'rotation': {'0.0': [0, 0, 2], '1.5': [0, 0, 4], '3.0': [0, 0, 2]}},
                'left_arm': {'rotation': {'0.0': [0, 0, -2], '1.5': [0, 0, -4], '3.0': [0, 0, -2]}},
            },
        },
        'walk': {
            'loop': True, 'animation_length': 0.8,
            'bones': {
                'right_leg': {'rotation': {'0.0': [leg_swing, 0, 0], '0.4': [-leg_swing, 0, 0], '0.8': [leg_swing, 0, 0]}},
                'left_leg': {'rotation': {'0.0': [-leg_swing, 0, 0], '0.4': [leg_swing, 0, 0], '0.8': [-leg_swing, 0, 0]}},
                'right_shin': {'rotation': {'0.0': [0, 0, 0], '0.2': [-25, 0, 0], '0.4': [0, 0, 0], '0.8': [0, 0, 0]}},
                'left_shin': {'rotation': {'0.0': [0, 0, 0], '0.4': [0, 0, 0], '0.6': [-25, 0, 0], '0.8': [0, 0, 0]}},
                'right_arm': {'rotation': {'0.0': [-arm_swing, 0, 0], '0.4': [arm_swing, 0, 0], '0.8': [-arm_swing, 0, 0]}},
                'left_arm': {'rotation': {'0.0': [arm_swing, 0, 0], '0.4': [-arm_swing, 0, 0], '0.8': [arm_swing, 0, 0]}},
                'right_forearm': {'rotation': {'0.0': [-15, 0, 0], '0.4': [-5, 0, 0], '0.8': [-15, 0, 0]}},
                'left_forearm': {'rotation': {'0.0': [-5, 0, 0], '0.4': [-15, 0, 0], '0.8': [-5, 0, 0]}},
                'torso': {'rotation': {'0.0': [3, 0, 0], '0.8': [3, 0, 0]}},
            },
        },
        # coup de poing du bras droit (joué une fois, déclenché par le serveur quand le mob frappe)
        'attack': {
            'loop': False, 'animation_length': 0.4,
            'bones': {
                'right_arm': {'rotation': {'0.0': [0, 0, 0], '0.12': [85, 0, -8], '0.4': [0, 0, 0]}},
                'right_forearm': {'rotation': {'0.0': [0, 0, 0], '0.12': [5, 0, 0], '0.4': [0, 0, 0]}},
                'left_arm': {'rotation': {'0.0': [0, 0, 0], '0.12': [-20, 0, 0], '0.4': [0, 0, 0]}},
                'torso': {'rotation': {'0.0': [0, 0, 0], '0.12': [6, -16, 0], '0.4': [0, 0, 0]}},
            },
        },
    }
