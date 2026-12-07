"""Titre et contexte (lien avec l'anime) de chaque modèle de la revue PDF.

Les personnages viennent du document hatsu-et-techniques.md (nom, type de Nen, groupe, présentation, techniques) ;
les armes, invocations et bêtes sont décrites ici à la main.
"""
import os, re

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
DOC = os.path.join(ROOT, 'docs', 'hatsu-et-techniques.md')

# id de modèle -> début du titre dans le document (#### Titre — Type)
PERSOS = {
    'gon': 'Gon Freecss', 'killua': 'Killua Zoldyck', 'kurapika': 'Kurapika', 'neferpitou': 'Neferpitou',
    'illumi': 'Illumi Zoldyck', 'leorio': 'Leorio Paladiknight', 'netero': 'Isaac Netero', 'hisoka': 'Hisoka Morow',
    'pariston': 'Pariston Hill', 'ging': 'Ging Freecss', 'cheadle': 'Cheadle Yorkshire', 'botobai': 'Botobai Gigante',
    'biscuit': 'Biscuit Krueger', 'menchi': 'Menchi', 'bushidora': 'Bushidora Ambitious', 'tsezguerra': 'Tsezguerra',
    'silva': 'Silva Zoldyck', 'zeno': 'Zeno Zoldyck', 'kalluto': 'Kalluto Zoldyck', 'chrollo': 'Chrollo Lucilfer',
    'feitan': 'Feitan Portor', 'nobunaga': 'Nobunaga Hazama', 'phinks': 'Phinks Magcub', 'uvogin': 'Uvogin',
    'franklin': 'Franklin Bordeau', 'shalnark': 'Shalnark', 'machi': 'Machi Komacine', 'shizuku': 'Shizuku Murasaki',
    'pakunoda': 'Pakunoda', 'neon': 'Neon Nostrade', 'razor': 'Razor', 'genthru': 'Genthru', 'kite': 'Kite',
    'knov': 'Knov', 'knuckle': 'Knuckle Bine', 'morel': 'Morel Mackernasey', 'palm': 'Palm Siberia', 'meruem': 'Meruem',
    'shaiapouf': 'Shaiapouf', 'youpi': 'Menthuthuyoupi', 'zushi': 'Zushi', 'senritsu': 'Senritsu', 'wing': 'Wing',
}

# groupe du document -> contexte dans l'œuvre
GROUPES = {
    'Premier lot': 'personnage principal de l’œuvre',
    'Association Hunter et examinateurs': 'Association des Hunters / Examen des Hunters',
    'Famille Zoldyck': 'famille Zoldyck (assassins)',
    'Brigade Fantôme': 'Brigade Fantôme (arc York Shin)',
    'York Shin et Greed Island': 'arcs York Shin et Greed Island',
    'Hunters de l\'arc des Fourmis': 'arc des Fourmis-Chimères (Hunters)',
    'Fourmis-Chimères': 'arc des Fourmis-Chimères (Fourmis-Chimères)',
    'Autres': 'autres personnages',
}

# Personnages sans fiche de techniques dans le document, bêtes, armes et invocations : (titre, contexte)
A_LA_MAIN = {
    'gon_adulte': ('Gon adulte — forme adulte de Gon', 'Arc des Fourmis-Chimères : Gon, fou de rage après la mort de Kite, passe un pacte (Serment et Limitation) pour affronter Neferpitou ; son aura le fait vieillir. Modèle adulte du personnage Gon Freecss.'),
    'kurapika_sans_tunique': ('Kurapika — tenue sans tunique', 'Même personnage que Kurapika (clan Kuruta, Matérialisation, Chain Jail et Chaînes), version sans la tunique bleue : variante d’apparence du modèle.'),
    'alluka': ('Alluka Zoldyck — Famille Zoldyck', 'Cadet de Killua, frère (ou sœur) qui porte Nanika, être aux pouvoirs sans limite. Apparaît à l’arc de l’Élection (anime : ép. 2011 ~ 136 et plus) et dans l’histoire de la Dark Continent.'),
    'canary': ('Canary — servante des Zoldyck', 'Apprentie majordome de la famille Zoldyck, rencontrée par Gon et ses amis au manoir du mont Kukuroo (arc Zoldyck).'),
    'gotoh': ('Gotoh — majordome des Zoldyck', 'Gardien du portail et chef des majordomes du manoir Zoldyck : il accueille Gon, Kurapika et Leorio quand ils viennent chercher Killua (arc Zoldyck).'),
    'hanzo': ('Hanzo — ninja de l’Examen des Hunters', 'Candidat à l’Examen des Hunters (287e), maître de l’art ninja ; affronte Gon à la 4e épreuve, l’île de Zevil.'),
    'satotz': ('Satotz — examinateur de la 1re épreuve', 'Examinateur de la première phase de l’Examen des Hunters : il mène les candidats dans une longue course, puis à travers le marais de Numele.'),
    'tonpa': ('Tonpa — « le briseur de bleus »', 'Candidat vétéran de l’Examen des Hunters qui piège les novices (première épreuve : le tunnel de Satotz ; il offre à Gon une boisson empoisonnée).'),
    'beast_chimera_ant': ('Fourmi-Chimère (soldat)', 'Arc des Fourmis-Chimères : insectes qui dévorent les humains et héritent de leurs capacités ; le modèle est le soldat standard, avant les Gardes Royaux et le Roi.'),
    'beast_foxbear': ('Ours-renard (Foxbear)', 'Île de la Baleine : Kite sauve Gon d’une mère Ours-renard qui protégeait son petit, puis Gon élève le petit (Kon dans le manga et l’anime de 1999).'),
    'beast_great_stamp': ('Grand Estampeur (Great Stamp)', 'Examen des Hunters, 2e épreuve (Buhara) : le « cochon le plus dangereux du monde », à museau blindé, que les candidats doivent cuire.'),
    'beast_kiriko': ('Kiriko — bête magique métamorphe', 'Examen des Hunters, 3e épreuve (forêt des Kiriko) : les Kiriko se font passer pour un couple en danger pour tester Gon, Kurapika et Leorio.'),
    'beast_man_faced_ape': ('Singe à face humaine', 'Examen des Hunters, 1re épreuve : un homme prétend que Satotz est un singe à face humaine déguisé en examinateur ; Hisoka lance ses cartes pour vérifier.'),
    'beast_mike': ('Mike — chien de garde des Zoldyck', 'Arc Zoldyck, mont Kukuroo : gros chien de garde du manoir, qui dévore les intrus ; Killua l’appelle son ami.'),
    'beast_spider_eagle': ('Aigle-araignée', 'Examen des Hunters, 2e épreuve (Menchi) : les candidats se jettent dans le précipice pour rapporter un œuf d’aigle-araignée à cuire.'),
    'summon_clown': ('Clown — Crazy Slots (Kite)', 'Invocation de Kite, Hatsu « Crazy Slot » (Matérialisation, arc des Fourmis-Chimères) : un clown fait tourner la roulette et donne à Kite une arme au hasard ; son numéro (1 à 10) est celui de l’arme tirée. Le clown est collé à chaque arme.'),
    'summon_kw_scepter': ('Sceptre-clown — Crazy Slots n°1 (Kite)', 'Arme n°1 de la roulette « Crazy Slot » de Kite : sceptre à tête de clown (coup de bâton, pulsation rose). Arme montrée dans l’œuvre.'),
    'summon_kw_scythe': ('Faux « Silent Waltz » — Crazy Slots n°2 (Kite)', 'Arme n°2 de Crazy Slots, vue dans l’œuvre : Kite tourne sur lui-même avec une faux immense, la coupe quasi invisible tranche tout autour. Utilisée à l’arc des Fourmis-Chimères.'),
    'summon_kw_mace': ('Massue — Crazy Slots n°3 (Kite)', 'Arme n°3 de Crazy Slots : massue très lourde (coup latéral, onde de choc). Adaptation du mod : jamais montrée dans l’œuvre.'),
    'summon_kw_rifle': ('Carabine — Crazy Slots n°4 (Kite)', 'Arme n°4 de Crazy Slots, vue dans l’œuvre : fusil de précision à longue portée tenu en diagonale, clown #4 au sommet, tirs silencieux (arc des Fourmis-Chimères).'),
    'summon_kw_sword': ('Épée — Crazy Slots n°5 (Kite)', 'Arme n°5 de Crazy Slots, d’après les théories des fans (la série ne montre que trois armes).'),
    'summon_kw_bow': ('Arc — Crazy Slots n°6 (Kite)', 'Arme n°6 de Crazy Slots, d’après les théories des fans : arc bandé avec flèche de Nen.'),
    'summon_kw_mystery': ('Numéro mystère — Crazy Slots n°7 (Kite)', 'Arme n°7 de Crazy Slots : le « numéro mystère », explosion dorée et affaiblissement. Idée du mod autour de la case inconnue de la roulette.'),
    'summon_kw_shield': ('Bouclier — Crazy Slots n°8 (Kite)', 'Arme n°8 de Crazy Slots, d’après les théories des fans : ruée protégée qui repousse tout sur le passage.'),
    'summon_kw_hammer': ('Marteau — Crazy Slots n°9 (Kite)', 'Arme n°9 de Crazy Slots, d’après les théories des fans : bond et plongeon, le sol est fracassé à l’atterrissage.'),
    'summon_kw_bazooka': ('Bazooka — Crazy Slots n°10 (Kite)', 'Arme n°10 de Crazy Slots, d’après les théories des fans : bazooka sur l’épaule, obus de Nen qui explose à l’impact.'),
    'summon_blinky': ('Blinky — Shizuku Murasaki', 'Brigade Fantôme, arc York Shin : l’aspirateur « Blinky » de Shizuku (Matérialisation), qui aspire tout ce qui est devant lui, projectiles et objets compris.'),
    'summon_bomb': ('Bombe — Genthru (Bombardier)', 'Arc Greed Island : Genthru, le Bombardier, pose la bombe « Compte à rebours » (Matérialisation + Émission) sur sa cible ; le compte suit le rythme cardiaque.'),
    'summon_cookie': ('Cookie — Biscuit Krueger', 'Arcs York Shin et Greed Island : Biscuit invoque sa poupée Cookie, la masseuse (Transformation + Matérialisation), qui soigne ses alliés.'),
    'summon_demon': ('Démon — Quatorze démons (Razor)', 'Arc Greed Island : Razor lance ses Quatorze démons (Émission + Matérialisation) contre les adversaires.'),
    'summon_doctor_blythe': ('Doctor Blythe — Leorio Paladiknight', 'Hatsu de Leorio (Émission) : la poupée-chirurgienne Doctor Blythe surgit au-dessus du blessé et le recoud, pour soigner ses alliés.'),
    'summon_dragon': ('Dragon — Zeno Zoldyck (Dragon Head / Dragon Dive)', 'Arc des Fourmis-Chimères : Zeno, patriarche Zoldyck, façonne un dragon d’aura (Dragon Head, Dragon Dive) pour attaquer Meruem, le roi des Fourmis.'),
    'summon_kannon': ('Kannon — Bodhisattva de Netero', 'Arc des Fourmis-Chimères : Netero invoque la Guanyin Bodhisattva (« Kannon aux cent mains ») dans son combat contre Meruem, au palais des Fourmis.'),
    'summon_pot_clean': ('Pot-Clean — Knuckle Bine', 'Arc des Fourmis-Chimères : Pot-Clean, l’objet de Nen de Knuckle (Matérialisation) qui prête de l’aura à la cible et se fait rembourser avec intérêts (Hakoware).'),
    'summon_smoke_soldier': ('Soldat de fumée — Morel (Deep Purple)', 'Arc des Fourmis-Chimères : Morel façonne des soldats de fumée (Manipulation) avec sa pipe géante, « Deep Purple ».'),
    'summon_terpsichora': ('Terpsichora — Neferpitou', 'Arc des Fourmis-Chimères : Pitou, Garde Royal, manipule un corps comme une marionnette avec « Terpsichora » (la marionnette de Kite).'),
}


def _persos():
    s = open(DOC, encoding='utf-8').read()
    out, groupe = {}, ''
    lines = s.split('\n')
    for i, l in enumerate(lines):
        if l.startswith('### '):
            groupe = l[4:].strip()
        m = re.match(r'#### (.+?) — (.+)$', l)
        if not m or not groupe or i > 700:
            continue
        nom, type_ = m.group(1).strip(), m.group(2).strip()
        desc, techs = '', []
        for l2 in lines[i + 1:i + 40]:
            if l2.startswith('#'):
                break
            if not desc and l2.strip() and not l2.startswith(('*aura', '- ', '|')):
                desc = l2.strip()
            mm = re.match(r'\| \*\*(.+?)\*\*', l2)
            if mm and 'Technique' not in l2:
                techs.append(mm.group(1).replace('★', '').strip())
        out[nom] = (type_, groupe, desc, techs)
    return out


_P = None


def contexte(mid):
    """(titre, contexte) du modèle."""
    global _P
    if mid in A_LA_MAIN:
        return A_LA_MAIN[mid]
    if mid in PERSOS:
        if _P is None:
            _P = _persos()
        nom = PERSOS[mid]
        for k, (t, g, d, techs) in _P.items():
            if k.startswith(nom):
                grp = next((v for kk, v in GROUPES.items() if g.startswith(kk)), g)
                ctx = '%s%s Hatsu : %s.' % (d + ' ' if d else '', '(Nen de type %s ; %s)' % (t, grp), ', '.join(techs[:7]) + ('…' if len(techs) > 7 else ''))
                return ('%s — %s' % (k, t), ctx)
    return (mid.replace('_', ' ').capitalize(), '')
