#!/usr/bin/env python3
"""Revue visuelle du mod : un PDF avec les modèles 3D sous plusieurs angles (rendus hors jeu de tools/models) puis les
captures en jeu de la CI (techniques, effets, première personne).

Usage : python3 tools/docs/revue_pdf.py <sortie.pdf> [captures-scenario] [captures-galerie]
Les rendus viennent de build/model-previews (regénérés par `python3 <modele>.py` dans tools/models).
"""
import json, os, re, sys
from PIL import Image
from reportlab.lib.pagesizes import A4, landscape
from reportlab.lib.utils import ImageReader
from reportlab.pdfgen import canvas as cv

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
PREV = os.path.join(ROOT, 'build', 'model-previews')
BG = (58, 62, 70)
PW, PH = landscape(A4)
M = 28


def pretty(n):
    return n.replace('summon_kw_', '').replace('summon_', '').replace('beast_', '').replace('_', ' ').strip().capitalize()


def tiles(name):
    """Découpe la planche d'un modèle en vues recadrées sur le personnage, toutes à la même échelle."""
    img = Image.open(os.path.join(PREV, name + '.png')).convert('RGB')
    meta = json.load(open(os.path.join(PREV, name + '.json')))
    W, H = meta['tile']
    out = []
    for i, label in enumerate(meta['labels']):
        t = img.crop((i * W, 0, (i + 1) * W, H))
        px = t.load()
        # traits noirs de repère du moteur de rendu : effacés (ils étendraient le cadrage)
        for x in range(W):
            if sum(px[x, y] == (0, 0, 0) for y in range(18, H)) > 0.5 * (H - 18):
                for y in range(18, H): px[x, y] = BG
        for y in range(18, H):
            if sum(px[x, y] == (0, 0, 0) for x in range(W)) > 0.5 * W:
                for x in range(W): px[x, y] = BG
        xs, ys = [], []
        for y in range(18, H):  # ignore la ligne de légende
            for x in range(W):
                p = px[x, y]
                if abs(p[0] - BG[0]) + abs(p[1] - BG[1]) + abs(p[2] - BG[2]) > 24:
                    xs.append(x); ys.append(y)
        box = (min(xs), min(ys), max(xs) + 1, max(ys) + 1) if xs else (0, 0, W, H)
        out.append((label, t, box))
    # même hauteur utile pour toutes les vues (échelle commune)
    y0 = min(b[1] for _, _, b in out); y1 = max(b[3] for _, _, b in out)
    res = []
    for l, t, b in out:
        box = (b[0] - 6, y0 - 6, b[2] + 6, y1 + 6)
        pad = Image.new('RGB', (box[2] - box[0], box[3] - box[1]), BG)  # fond uni (un recadrage hors image donnerait du noir)
        pad.paste(t, (-box[0], -box[1]))
        res.append((l, pad))
    return res


def groups():
    names = sorted(f[:-5] for f in os.listdir(PREV) if f.endswith('.json'))
    g = {'Armes de Kite (Crazy Slots)': [], 'Invocations et créations de Nen': [], 'Bêtes': [], 'Personnages': []}
    for n in names:
        if n.startswith('summon_kw_'): g['Armes de Kite (Crazy Slots)'].append(n)
        elif n.startswith('summon_'): g['Invocations et créations de Nen'].append(n)
        elif n.startswith('beast_'): g['Bêtes'].append(n)
        else: g['Personnages'].append(n)
    return g


def dark(c):
    c.setFillColorRGB(*(v / 255 for v in BG)); c.rect(0, 0, PW, PH, fill=1, stroke=0)


def model_page(c, name, title):
    dark(c)
    c.setFillColorRGB(1, 1, 1); c.setFont('Helvetica-Bold', 18); c.drawString(M, PH - M - 6, pretty(name))
    c.setFont('Helvetica', 9); c.setFillColorRGB(.75, .78, .85); c.drawString(M, PH - M - 20, title + '  ·  ' + name)
    c.bookmarkPage(name); c.addOutlineEntry(pretty(name), name, level=1)
    vs = tiles(name)
    n = len(vs); cols = 3 if n > 4 else n; rows = (n + cols - 1) // cols
    ex = os.path.join(PREV, name + '_expressions.png')
    top = PH - M - (96 if os.path.exists(ex) else 30)
    cw = (PW - 2 * M) / cols; ch = (top - M - 14) / rows
    for i, (label, t) in enumerate(vs):
        r, k = divmod(i, cols)
        s = min((cw - 10) / t.width, (ch - 16) / t.height)
        w, h = t.width * s, t.height * s
        x = M + k * cw + (cw - w) / 2; y = top - (r + 1) * ch + 14 + (ch - 16 - h) / 2
        c.drawImage(ImageReader(t), x, y, w, h)
        c.setFillColorRGB(.9, .9, .9); c.setFont('Helvetica', 9); c.drawCentredString(M + k * cw + cw / 2, top - (r + 1) * ch + 3, label)
    if os.path.exists(ex):  # planche d'expressions du visage, en haut à droite
        e = Image.open(ex).convert('RGB'); s = min(230 / e.width, 92 / e.height)
        c.drawImage(ImageReader(e), PW - M - e.width * s, PH - M - e.height * s, e.width * s, e.height * s)
    c.showPage()


def section(c, title, sub=''):
    dark(c); c.setFillColorRGB(1, 1, 1); c.setFont('Helvetica-Bold', 30); c.drawString(M * 2, PH / 2 + 10, title)
    c.setFont('Helvetica', 12); c.setFillColorRGB(.75, .78, .85); c.drawString(M * 2, PH / 2 - 14, sub)
    c.bookmarkPage(title); c.addOutlineEntry(title, title, level=0); c.showPage()


_CACHE = {}


def is_death_screen(im):
    """Écran « Vous êtes mort » : voile rouge presque uniforme (inutile pour la revue)."""
    from PIL import ImageStat
    st = ImageStat.Stat(im.resize((64, 36)))
    r, g, b = st.mean
    return r > g + 25 and r > b + 15 and r > 100 and st.stddev[0] < 45


def jpeg(path, crop=None):
    """Capture réduite en JPEG (le PDF reste d'une taille raisonnable) ; crop = fractions (x0, y0, x1, y1) à garder."""
    im = Image.open(path).convert('RGB')
    if crop:
        w, h = im.size
        im = im.crop((int(w * crop[0]), int(h * crop[1]), int(w * crop[2]), int(h * crop[3])))
    im.thumbnail((560, 380))
    buf = __import__('io').BytesIO()
    im.save(buf, 'JPEG', quality=68, optimize=True)  # JPEG : intégré tel quel dans le PDF (léger)
    buf.seek(0)
    return buf, im.size


def shots_pages(c, d, group_label=None, caption=None, crop=None):
    """Captures en grille 3 x 2, légendées ; un signet toutes les quelques pages (ou par groupe si group_label est donné)."""
    files = sorted(f for f in os.listdir(d) if f.lower().endswith('.png'))
    files = [f for f in files if not is_death_screen(Image.open(os.path.join(d, f)).convert('RGB'))]
    if group_label:  # une page de début pour chaque groupe (ex. un personnage), les captures du groupe à la suite
        groups_ = {}
        for f in files: groups_.setdefault(group_label(f), []).append(f)
        seq = list(groups_.items())
    else:
        seq = [(None, files)]
    cols, rows = 3, 2
    cw = (PW - 2 * M) / cols; ch = (PH - 2 * M - 14) / rows
    first = True
    for label, fs in seq:
        for i in range(0, len(fs), cols * rows):
            dark(c)
            if label and i == 0:
                c.bookmarkPage('g_' + label); c.addOutlineEntry(label, 'g_' + label, level=1)
            elif not label and (i // (cols * rows)) % 10 == 0:
                c.bookmarkPage('s%d' % i); c.addOutlineEntry('Captures %d à %d' % (i + 1, min(len(fs), i + 60)), 's%d' % i, level=1)
            c.setFillColorRGB(1, 1, 1); c.setFont('Helvetica-Bold', 11)
            if label: c.drawString(M, PH - M + 6, label)
            for k, f in enumerate(fs[i:i + cols * rows]):
                buf, (iw, ih) = jpeg(os.path.join(d, f), crop)
                r, q = divmod(k, cols)
                s = min((cw - 8) / iw, (ch - 22) / ih)
                w, h = iw * s, ih * s
                x = M + q * cw + (cw - w) / 2; y = PH - M - 8 - (r + 1) * ch + 18
                c.drawImage(ImageReader(buf), x, y, w, h)
                c.setFillColorRGB(.9, .9, .9); c.setFont('Helvetica', 7)
                t = caption(f) if caption else re.sub(r'\.png$', '', f).replace('_', ' ')
                c.drawString(M + q * cw + 4, y - 10, t[:110])
            c.showPage()


def gal_label(f):
    m = re.match(r'zg_([a-z0-9]+)_', f)
    return pretty(m.group(1)) if m else 'Autres'


def gal_caption(f):
    t = re.sub(r'^zg_', '', re.sub(r'\.png$', '', f))
    return t.replace('_', ' ')


def main():
    out = sys.argv[1]; shots = sys.argv[2] if len(sys.argv) > 2 else None; gallery = sys.argv[3] if len(sys.argv) > 3 else None
    c = cv.Canvas(out, pagesize=(PW, PH)); c.setTitle('HxH Mod — revue des modèles et techniques')
    dark(c); c.setFillColorRGB(1, 1, 1); c.setFont('Helvetica-Bold', 34); c.drawString(M * 2, PH / 2 + 20, 'HxH Mod — revue visuelle')
    c.setFont('Helvetica', 13); c.setFillColorRGB(.75, .78, .85)
    c.drawString(M * 2, PH / 2 - 8, 'Modèles 3D (face, trois-quarts, profil, dos, dessus), puis captures en jeu des techniques et effets.')
    c.drawString(M * 2, PH / 2 - 26, 'Les signets du PDF donnent accès à chaque modèle.'); c.showPage()
    for title, names in groups().items():
        section(c, title, f'{len(names)} modèles')
        for n in names:
            model_page(c, n, title)
    if gallery:
        section(c, 'Galerie des techniques', 'Chaque technique de chaque personnage, lancée par le personnage sur un husk, vue de côté : deux captures (départ puis après relâchement)')
        shots_pages(c, gallery, gal_label, gal_caption, crop=(0.22, 0.28, 0.78, 0.92))
    if shots:
        section(c, 'Captures en jeu : effets, armes, première personne', 'Scénario complet de la CI (ordre alphabétique des fichiers, préfixes numériques ≈ chronologique)')
        shots_pages(c, shots)
    c.save()


if __name__ == '__main__':
    main()
