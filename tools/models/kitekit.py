"""Outils communs aux modèles de Crazy Slots : chaînes de cubes le long d'une courbe, matériaux (acier, bois, cuir…)."""
from __future__ import annotations

import math
import random

from geolib import material, rgb, shade, mix, FaceCtx


def bezier(p0, p1, p2, n):
    out = []
    for i in range(n + 1):
        t = i / n
        out.append(tuple((1 - t) ** 2 * p0[k] + 2 * (1 - t) * t * p1[k] + t * t * p2[k] for k in range(3)))
    return out


def chain(m, bone, pts, widths, paint, thick=None, overlap=0.35, plane='xy'):
    """Suite de cubes allant de point en point (courbe) : chaque cube est tourné dans le plan XY vers le point suivant.
    widths : largeur en début et fin (interpolée) ; thick : épaisseur en Z (par défaut = largeur)."""
    n = len(pts) - 1
    for i in range(n):
        (x0, y0, z0), (x1, y1, z1) = pts[i], pts[i + 1]
        dx, dy = x1 - x0, y1 - y0
        L = math.hypot(dx, dy)
        if L < 1e-6:
            continue
        t = (i + 0.5) / n
        w = widths[0] + (widths[1] - widths[0]) * t
        d = (thick if thick is not None else w)
        if isinstance(thick, tuple):
            d = thick[0] + (thick[1] - thick[0]) * t
        cx, cy, cz = (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2
        if plane == 'xy':
            ang = -math.degrees(math.atan2(dx, dy))
            m.cube(bone, [cx - w / 2, cy - L / 2 - overlap / 2, cz - d / 2], [w, L + overlap, d], paint,
                   pivot=[cx, cy, cz], rotation=[0, 0, ang])
        else:   # plan YZ : le cube long suit (dy, dz), tourné autour de X ; w = épaisseur en X, d = hauteur de section
            dz = z1 - z0
            L = math.hypot(dy, dz)
            ang = math.degrees(math.atan2(dz, dy))
            m.cube(bone, [cx - w / 2, cy - L / 2 - overlap / 2, cz - d / 2], [w, L + overlap, d], paint,
                   pivot=[cx, cy, cz], rotation=[ang, 0, 0])


def steel(base='#c9d1da', hi=1.18, lo=0.7, seed=3):
    """Acier brossé : dégradé selon la face, reflet vif sur l'arête haute, fines rayures."""
    base = rgb(base)

    def paint(ctx):
        rnd = random.Random(hash((ctx.face, ctx.w, ctx.h, seed)) & 0xffffffff)
        px = ctx.img.load()
        for y in range(ctx.h):
            for x in range(ctx.w):
                t = y / max(1, ctx.h - 1)
                k = {'up': 1.14, 'down': 0.7, 'north': 1.0, 'south': 0.88, 'east': 0.9, 'west': 1.04}[ctx.face]
                c = shade(base, k * (1.06 - 0.22 * t))
                if x % 3 == 0 and rnd.random() < 0.35:
                    c = shade(c, 1.07)
                if (x == 0 or y == 0) and ctx.face in ('north', 'west', 'up'):
                    c = shade(base, hi)
                if x == ctx.w - 1 or y == ctx.h - 1:
                    c = shade(base, lo)
                px[x, y] = c
    return paint


def blade_edge(base='#d9e1ea', edge='#ffffff', body='#8e99a8'):
    """Lame : fil blanc très clair sur un bord (le haut de la face), gouttière sombre au milieu."""
    base, edge, body = rgb(base), rgb(edge), rgb(body)

    def paint(ctx):
        px = ctx.img.load()
        for y in range(ctx.h):
            for x in range(ctx.w):
                t = y / max(1, ctx.h - 1)
                c = mix(edge, base, min(1, t * 6)) if t < 0.5 else mix(base, body, (t - 0.5) * 1.4)
                if ctx.face in ('up', 'down', 'east', 'west'):
                    c = shade(base, 0.85)
                if ctx.face == 'south':
                    c = shade(c, 0.85)
                if x == 0 or x == ctx.w - 1:
                    c = shade(c, 0.78)
                px[x, y] = c
    return paint


def wood(base='#7a4b24', grain=0.78, seed=5, rings=True):
    base = rgb(base)

    def paint(ctx):
        rnd = random.Random(hash((ctx.face, ctx.w, ctx.h, seed)) & 0xffffffff)
        px = ctx.img.load()
        for y in range(ctx.h):
            for x in range(ctx.w):
                k = {'up': 1.12, 'down': 0.74, 'north': 1.0, 'south': 0.9, 'east': 0.86, 'west': 1.02}[ctx.face]
                c = shade(base, k)
                if ctx.face in ('north', 'south', 'east', 'west'):
                    if (x * 3 + int(math.sin(y * 0.3 + seed) * 2)) % 7 == 0:
                        c = shade(c, grain)
                    elif rnd.random() < 0.08:
                        c = shade(c, 1.1)
                if x == ctx.w - 1 or y == ctx.h - 1:
                    c = shade(c, 0.78)
                px[x, y] = c
    return paint


def leather(base='#3b2a22', stitch='#c8b48a'):
    base, stitch = rgb(base), rgb(stitch)

    def paint(ctx):
        rnd = random.Random(7)
        px = ctx.img.load()
        for y in range(ctx.h):
            for x in range(ctx.w):
                k = {'up': 1.1, 'down': 0.78}.get(ctx.face, 0.96)
                c = shade(base, k + rnd.uniform(-0.04, 0.04))
                if ctx.face in ('north', 'south') and y in (1, ctx.h - 2) and x % 3 != 0:
                    c = stitch
                if x == ctx.w - 1 or y == ctx.h - 1:
                    c = shade(c, 0.75)
                px[x, y] = c
    return paint


def painted(base, trim=None, k=1.0):
    return material(shade(base, k), top=1.1, bottom=0.82, edge=0.78, noise=2, grad=0.14)


def hex_(c):
    return rgb(c)
