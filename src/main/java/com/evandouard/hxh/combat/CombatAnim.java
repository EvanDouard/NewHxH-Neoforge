package com.evandouard.hxh.combat;

/**
 * Animations de combat jouées sur n'importe quelle entité humanoïde (joueur, PNJ, adversaire de la Tour).
 * Le serveur décide quelle animation part ; les clients la jouent sur le modèle (et en vue à la première personne).
 */
public enum CombatAnim {
    /** Coup de poing de la main principale (bras droit pour un droitier). */
    PUNCH_MAIN(10),
    /** Coup de poing de l'autre main : les coups de base alternent droite / gauche. */
    PUNCH_OFF(9),
    /** Armement de la frappe chargée : le bras recule et reste armé tant que la touche est maintenue. */
    CHARGE(200),
    /** Frappe chargée relâchée : gros coup de poing de la main principale. */
    CHARGED_PUNCH(16),
    /** Coup de pied (appui court sur la touche Frappe). */
    KICK(12),
    /** Lancer d'un projectile de Nen (aiguille, éclair) : le bras se lève puis fouette vers l'avant. */
    THROW(9),
    /** Bond de Pitou : accroupie, détente vers le ciel, puis plongeon tête la première. */
    POUNCE(34),
    /** Griffes croisées : les deux bras balaient vers l'intérieur. */
    CLAWS(10),
    /** Ruée de Pitou : corps couché vers l'avant, bras en arrière, jambes tendues, fonce en ligne droite. */
    DASH(14),
    /** Thunderbolt maintenu : le bras reste tendu vers l'avant, éclairs au bout, tant que la touche est tenue. */
    THUNDER_HOLD(120),
    // ---- gestes des armes de Crazy Slot de Kite (le corps entier suit l'arme) ----
    /** Sceptre-clown : coup de bâton de haut en bas devant soi. */
    KITE_STAFF(24),
    /** Silent Waltz : le bras tendu vers l'arrière, tout le corps tourne sur lui-même avec la faux. */
    KITE_SCYTHE(26),
    /** Massue : grand coup latéral de l'arrière vers l'avant, le buste suit. */
    KITE_MACE(26),
    /** Carabine : mise en joue à deux mains et trois reculs. */
    KITE_RIFLE(30),
    /** Épée : estoc net, puis coup vertical qui descend devant soi. */
    KITE_SWORD(24),
    /** Arc : la corde est bandée, puis lâchée. */
    KITE_BOW(28),
    /** Numéro mystère : les deux bras montent au ciel puis frappent. */
    KITE_MYSTERY(28),
    /** Bouclier : le corps plonge en avant, bouclier devant. */
    KITE_SHIELD(24),
    /** Marteau : bond, marteau levé au sommet, plongeon et frappe au sol. */
    KITE_HAMMER(32),
    /** Bazooka : visée sur l'épaule, tir, puis recul du buste. */
    KITE_BAZOOKA(30),
    /** Jajanken Pierre (nouvelle version) : garde basse, poing serré armé devant le buste, tenue tant que la touche est maintenue. */
    JAJANKEN_READY(400),
    /** Jajanken Pierre (nouvelle version) : le poing part droit devant, fente, puis retour à la garde. */
    JAJANKEN_STRIKE(14),
    // ---- Kick & Jajanken (Gon adulte) : les cinq temps de la séquence ----
    /** Préparation : pivot du corps et levée de la jambe. */
    KICK_JAJANKEN_START(8),
    /** Extension de la jambe et impact. */
    KICK_JAJANKEN_HIT(6),
    /** Retour du pied au sol et passage à la posture de Jajanken. */
    KICK_JAJANKEN_RECOVER(8),
    /** Fermeture du poing et concentration. */
    KICK_JAJANKEN_CHARGE(220),
    /** Extension du bras et coup final (torse et épaule compris). */
    KICK_JAJANKEN_PUNCH(24),
    /** Jajanken Pierre ultime (esprit Gon vs Pitou) : garde plus basse, plus lourde, appui ancré, bras libre en contrepoids. */
    JAJANKEN_READY_EPIC(400),
    /** Jajanken Pierre ultime : le poids du corps pousse dans l'axe du coup, plus bas et plus long que la version classique. */
    JAJANKEN_STRIKE_EPIC(18),
    /** Arrête l'animation en cours (frappe ratée). */
    STOP(0);

    /** Durée en ticks, après quoi le modèle revient à sa pose normale. */
    public final int duration;

    CombatAnim(int duration) {
        this.duration = duration;
    }

    public boolean isPunch() {
        return this == PUNCH_MAIN || this == PUNCH_OFF;
    }

    public static CombatAnim byId(int id) {
        CombatAnim[] all = values();
        return id >= 0 && id < all.length ? all[id] : STOP;
    }
}
