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
from reportlab.lib.utils import simpleSplit

sys.path.insert(0, os.path.dirname(__file__))
from contexte_modeles import contexte

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
PREV = os.path.join(ROOT, 'build', 'model-previews')
BG = (58, 62, 70)
PW, PH = landscape(A4)
M = 28


def pretty(n):
    return n.replace('summon_kw_', '').replace('summon_', '').replace('beast_', '').replace('_', ' ').strip().capitalize()


RV = os.environ.get('HXH_REVUE', '/tmp/rv')   # vues en grand rendues par geolib.revue_views (HXH_REVUE=<dossier> python3 <modele>.py)
LIGHT = (244, 246, 249)


def views_of(name):
    """Vues en grand d'un modèle : [(label, image RGBA)] dans l'ordre de rendu."""
    fs = sorted((f for f in os.listdir(RV) if f.startswith(name + '__')), key=lambda f: int(f.split('__')[1].split('_')[0]))
    return [(re.sub(r'^\d+_', '', f.split('__')[1][:-4]).replace('_', ' '), Image.open(os.path.join(RV, f))) for f in fs]


def groups():
    names = sorted({f.split('__')[0] for f in os.listdir(RV)})
    g = {'Armes de Kite (Crazy Slots)': [], 'Invocations et créations de Nen': [], 'Bêtes': [], 'Personnages': []}
    for n in names:
        if n.startswith('summon_kw_'): g['Armes de Kite (Crazy Slots)'].append(n)
        elif n.startswith('summon_'): g['Invocations et créations de Nen'].append(n)
        elif n.startswith('beast_'): g['Bêtes'].append(n)
        else: g['Personnages'].append(n)
    return g


def dark(c):
    c.setFillColorRGB(*(v / 255 for v in BG)); c.rect(0, 0, PW, PH, fill=1, stroke=0)


def light(c):
    c.setFillColorRGB(*(v / 255 for v in LIGHT)); c.rect(0, 0, PW, PH, fill=1, stroke=0)


def to_jpeg(im, maxside=1100):
    """RGBA transparent -> JPEG sur fond clair (léger dans le PDF)."""
    bg = Image.new('RGB', im.size, LIGHT); bg.paste(im, (0, 0), im)
    bg.thumbnail((maxside, maxside))
    buf = __import__('io').BytesIO(); bg.save(buf, 'JPEG', quality=80, optimize=True); buf.seek(0)
    return buf, bg.size


def model_pages(c, name, title):
    """Un modèle : 2 ou 3 vues par page, chacune aussi grande que possible (fond clair). Plusieurs pages si besoin."""
    vs = views_of(name)
    if not vs:
        return
    aspect = sum(im.width / im.height for _, im in vs) / len(vs)
    per = 2 if aspect > 0.75 else 3                     # modèles larges ou longs : moins de vues par page, donc plus grandes
    ex = os.path.join(PREV, name + '_expressions.png')
    pages = [vs[i:i + per] for i in range(0, len(vs), per)]
    for pi, chunk in enumerate(pages):
        light(c)
        titre, ctx = contexte(name)
        c.setFillColorRGB(.1, .12, .16); c.setFont('Helvetica-Bold', 17); c.drawString(M, PH - M - 6, titre)
        c.setFont('Helvetica', 9.5); c.setFillColorRGB(.28, .31, .38)
        lines = simpleSplit(ctx, 'Helvetica', 9.5, PW - 2 * M - 230)[:4]
        for li, t in enumerate(lines):
            c.drawString(M, PH - M - 22 - 12 * li, t)
        c.setFont('Helvetica', 8); c.setFillColorRGB(.5, .53, .6)
        c.drawString(M, PH - M - 24 - 12 * len(lines), '%s  ·  %s  ·  page %d/%d' % (title, name, pi + 1, len(pages)))
        if pi == 0:
            c.bookmarkPage(name); c.addOutlineEntry(titre, name, level=1)
        top = PH - M - 30 - 12 * len(lines)
        cw = (PW - 2 * M) / len(chunk); ch = top - M - 14
        for k, (label, im) in enumerate(chunk):
            buf, (iw, ih) = to_jpeg(im)
            s = min((cw - 14) / iw, ch / ih)
            w, h = iw * s, ih * s
            x = M + k * cw + (cw - w) / 2; y = M + 14 + (ch - h) / 2
            c.drawImage(ImageReader(buf), x, y, w, h)
            c.setFillColorRGB(.25, .28, .35); c.setFont('Helvetica-Bold', 10); c.drawCentredString(M + k * cw + cw / 2, M + 2, label)
        if pi == len(pages) - 1 and os.path.exists(ex):  # expressions du visage, en haut à droite de la dernière page
            e = Image.open(ex).convert('RGB'); s = min(210 / e.width, 80 / e.height)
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
            model_pages(c, n, title)
    if gallery:
        section(c, 'Galerie des techniques', 'Chaque technique de chaque personnage, lancée par le personnage sur un husk, vue de côté : deux captures (départ puis après relâchement)')
        shots_pages(c, gallery, gal_label, gal_caption, crop=(0.22, 0.28, 0.78, 0.92))
    if shots:
        section(c, 'Captures en jeu : effets, armes, première personne', 'Scénario complet de la CI (ordre alphabétique des fichiers, préfixes numériques ≈ chronologique)')
        shots_pages(c, shots)
    c.save()


if __name__ == '__main__':
    main()
