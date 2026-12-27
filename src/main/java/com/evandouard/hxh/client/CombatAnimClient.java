package com.evandouard.hxh.client;

import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.network.CombatAnimPayload;
import com.evandouard.hxh.network.PunchPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

/**
 * Animations de combat côté client, à la manière d'Epic Fight : chaque coup est une suite de poses du corps entier
 * ({@link CombatPose}) — anticipation, impact explosif avec torsion du buste et appui des jambes, prolongement du
 * geste, retour amorti à la garde — et un nouveau coup part de la pose où l'on se trouve (enchaînements sans saut).
 * <ul>
 *     <li>en vue extérieure (autres joueurs, PNJ, F5) : pose du modèle humanoïde, appliquée après l'animation de
 *         Minecraft ({@code HumanoidModelMixin}), plus la descente et l'avancée du corps au rendu ;</li>
 *     <li>en vue à la première personne : les bras du joueur sont dessinés par nous pendant l'animation.</li>
 * </ul>
 */
public final class CombatAnimClient {
    /** Animation en cours, son départ (temps de jeu) et la pose d'où elle part (fin du coup précédent). */
    private record Playing(CombatAnim anim, long start, CombatPose from) {}

    /** Durée du fondu depuis la pose précédente quand un coup en remplace un autre (ticks). */
    private static final float CROSSFADE = 2.0f;

    private static final Map<Integer, Playing> PLAYING = new HashMap<>();

    /** Studio (outil de réglage) : animation imposée au joueur local, à l'instant {@code studioT} (ticks depuis son début). */
    private static CombatAnim studioAnim;
    private static float studioT;
    private static Playing studioPlaying;

    public static void studioSet(CombatAnim anim, float t) {
        studioT = t;
        if (anim != studioAnim) {
            studioAnim = anim;
            studioPlaying = anim == null ? null : new Playing(anim, 0, null);
        }
    }

    private static boolean studioFor(LivingEntity e) {
        return studioPlaying != null && e == Minecraft.getInstance().player;
    }

    private CombatAnimClient() {}

    public static void register() {
        CombatAnimPayload.clientHandler = CombatAnimClient::onPayload;
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, CombatAnimClient::onRenderHand);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, false,
                net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, CombatAnimClient::onPre);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,
                net.neoforged.neoforge.client.event.RenderLivingEvent.Post.class, CombatAnimClient::onPost);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> PLAYING.clear());
    }

    private static void onPayload(CombatAnimPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        CombatAnim anim = CombatAnim.byId(payload.anim());
        // la pose actuelle (coup précédent en cours) devient le point de départ du nouveau coup
        CombatPose from = null;
        Playing prev = PLAYING.get(payload.entityId());
        if (prev != null && mc.level.getEntity(payload.entityId()) instanceof LivingEntity e) {
            from = evaluate(prev, e, mc.level.getGameTime() - prev.start());
        }
        if (anim == CombatAnim.STOP) PLAYING.remove(payload.entityId());
        else PLAYING.put(payload.entityId(), new Playing(anim, mc.level.getGameTime(), from));
    }

    /** Animation en cours d'une entité, ou null. */
    private static Playing current(LivingEntity entity) {
        if (studioFor(entity)) return studioPlaying;
        int id = entity.getId();
        Playing p = PLAYING.get(id);
        if (p == null) { // sous une apparence empruntée (Illumi en squelette…), le double rendu porte les gestes de l'original
            id = DisguiseClient.sourceId(entity);
            p = id < 0 ? null : PLAYING.get(id);
        }
        if (p == null || entity.level() == null) return null;
        if (entity.level().getGameTime() - p.start() > p.anim().duration) {
            PLAYING.remove(id);
            return null;
        }
        return p;
    }

    /** Dernière animation reçue pour une entité (tests du client scripté). */
    public static CombatAnim playing(int entityId) {
        Playing p = PLAYING.get(entityId);
        return p == null ? null : p.anim();
    }

    // ---------- Les coups ----------

    private static final float HP = Mth.HALF_PI;

    /** Garde de base (droitier) : poings devant le menton, pied gauche devant, genoux souples. */
    private static CombatPose guard() {
        return new CombatPose().body(-0.1f, 0.03f)
                .rArm(-1.25f, -0.3f, 0f).lArm(-1.35f, 0.35f, 0f)
                .rLeg(0.3f, 0f, 0.06f).lLeg(-0.28f, 0f, -0.06f)
                .elbows(-1.15f, -1.25f).knees(0.2f, 0.3f)
                .move(0.05f, 0f);
    }

    private static CombatPose.Key key(float t, CombatPose p, CombatPose.Ease e) {
        return new CombatPose.Key(t, p, e);
    }

    /** Cross du bras arrière (droit) : armement court, rotation des hanches et des épaules, appui arrière qui pivote. */
    private static final CombatPose.Key[] CROSS = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(1.5f, guard().body(-0.24f, 0.05f).rArm(-1.0f, -0.12f, 0.25f).elbows(-1.4f, -1.25f).knees(0.3f, 0.35f).move(0.09f, -0.02f), CombatPose.Ease.SMOOTH),
            key(3.0f, guard().body(0.55f, 0.14f).nod(0.05f).rArm(-HP - 0.08f, -0.12f, 0f).aim(1f, 0f)
                    .lArm(-1.45f, 0.42f, 0f).rLeg(0.55f, 0f, 0.08f).lLeg(-0.36f, 0f, -0.06f).move(0.07f, 0.16f)
                    .elbows(0f, -1.35f).knees(0.05f, 0.45f),
                    CombatPose.Ease.SNAP),
            key(4.5f, guard().body(0.62f, 0.16f).nod(0.05f).rArm(-HP - 0.12f, -0.18f, 0f).aim(1f, 0f)
                    .lArm(-1.45f, 0.42f, 0f).rLeg(0.6f, 0f, 0.08f).lLeg(-0.38f, 0f, -0.06f).move(0.07f, 0.2f)
                    .elbows(0f, -1.35f).knees(0.05f, 0.5f),
                    CombatPose.Ease.LINEAR),
            key(10f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Direct du bras avant (gauche) : rapide, presque sans armement, l'épaule avant pousse. */
    private static final CombatPose.Key[] JAB = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(1.0f, guard().body(-0.04f, 0.04f).lArm(-1.2f, 0.3f, -0.1f).move(0.07f, 0f), CombatPose.Ease.SMOOTH),
            key(2.2f, guard().body(-0.32f, 0.09f).lArm(-HP - 0.06f, 0.12f, 0f).aim(0f, 1f)
                    .rArm(-1.4f, -0.36f, 0f).lLeg(-0.42f, 0f, -0.06f).rLeg(0.36f, 0f, 0.06f).move(0.06f, 0.11f)
                    .elbows(-1.3f, 0f).knees(0.25f, 0.4f),
                    CombatPose.Ease.SNAP),
            key(3.4f, guard().body(-0.36f, 0.1f).lArm(-HP - 0.1f, 0.16f, 0f).aim(0f, 1f)
                    .rArm(-1.4f, -0.36f, 0f).lLeg(-0.42f, 0f, -0.06f).rLeg(0.36f, 0f, 0.06f).move(0.06f, 0.13f)
                    .elbows(-1.3f, 0f).knees(0.25f, 0.4f),
                    CombatPose.Ease.LINEAR),
            key(9f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Frappe armée : garde basse et large, bras droit loin derrière, bras gauche tendu vers la cible. */
    private static CombatPose windUp() {
        return new CombatPose().body(-0.65f, 0.1f).nod(0.08f)
                .rArm(0.55f, 0.1f, 0.55f).lArm(-1.45f, 0.25f, 0f).aim(0f, 0.8f)
                .rLeg(0.7f, 0f, 0.15f).lLeg(-0.55f, 0f, -0.12f)
                .elbows(-1.5f, -0.2f).knees(0.55f, 0.75f)
                .move(0.2f, -0.04f);
    }

    private static final CombatPose.Key[] CHARGE = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS + 2.5f, guard().move(0.09f, 0f), CombatPose.Ease.SMOOTH),
            key(com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS + 8f, windUp(), CombatPose.Ease.SMOOTH),
    };

    /** Frappe chargée relâchée : fente explosive, rotation complète, bras gauche rejeté en arrière, long prolongement. */
    private static final CombatPose.Key[] CHARGED = {
            key(0f, windUp(), CombatPose.Ease.LINEAR),
            key(2.5f, new CombatPose().body(0.8f, 0.28f).nod(0.1f)
                    .rArm(-HP - 0.05f, -0.1f, 0f).aim(1f, 0f).lArm(0.7f, 0.2f, -0.35f)
                    .rLeg(0.85f, 0f, 0.1f).lLeg(-0.7f, 0f, -0.1f).move(0.14f, 0.5f).elbows(0f, -0.5f).knees(0.05f, 0.8f), CombatPose.Ease.SNAP),
            key(5f, new CombatPose().body(0.9f, 0.3f).nod(0.1f)
                    .rArm(-HP - 0.15f, -0.14f, 0f).aim(1f, 0f).lArm(0.8f, 0.2f, -0.4f)
                    .rLeg(0.9f, 0f, 0.1f).lLeg(-0.72f, 0f, -0.1f).move(0.14f, 0.58f).elbows(0f, -0.5f).knees(0.05f, 0.85f), CombatPose.Ease.LINEAR),
            key(8f, new CombatPose().body(0.85f, 0.26f).nod(0.08f)
                    .rArm(-HP - 0.1f, -0.12f, 0f).aim(1f, 0f).lArm(0.6f, 0.2f, -0.3f)
                    .rLeg(0.85f, 0f, 0.1f).lLeg(-0.7f, 0f, -0.1f).move(0.13f, 0.58f).elbows(-0.2f, -0.6f).knees(0.1f, 0.8f), CombatPose.Ease.LINEAR),
            key(16f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /**
     * Jajanken Pierre (nouvelle version), garde : appui bas et large, buste tourné, poing droit serré devant le buste,
     * bras gauche tendu devant pour viser. Tenue tant que la touche est maintenue (le corps tremble sous l'aura).
     */
    private static CombatPose jajanken() {
        return new CombatPose().body(-0.5f, 0.14f).nod(0.12f)
                .rArm(-0.55f, 0.6f, 0.1f).lArm(-1.3f, -0.1f, 0f).aim(0f, 0.7f)
                .rLeg(0.55f, 0f, 0.18f).lLeg(-0.45f, 0f, -0.14f)
                .elbows(-2.2f, -0.25f).knees(0.7f, 0.9f)
                .move(0.25f, -0.05f);
    }

    /**
     * Garde du Jajanken classique (esprit Gon vs Razor) : buste penché en avant et tourné, pied d'appui ancré derrière,
     * poing droit serré tiré en arrière à hauteur de hanche, main gauche ouverte devant qui accompagne la concentration.
     * Presque bondissante : le corps est déjà lancé vers l'avant.
     */
    private static CombatPose jajankenClassic() {
        return new CombatPose().body(-0.62f, 0.3f).nod(0.16f)
                .rArm(-0.15f, 0.8f, 0.2f).lArm(-1.15f, -0.2f, 0.05f).aim(0f, 0.55f)
                .rLeg(0.5f, 0f, 0.2f).lLeg(-0.55f, 0f, -0.14f)
                .elbows(-2.4f, -0.5f).knees(0.6f, 1.0f)
                .move(0.3f, 0.02f);
    }

    /**
     * Garde du Jajanken ultime (esprit Gon vs Pitou) : beaucoup plus bas, plus large, buste très penché et tourné,
     * poing tiré loin en arrière, bras gauche tendu en contrepoids : le corps entier va pousser dans l'axe du coup.
     */
    private static CombatPose jajankenEpic() {
        return new CombatPose().body(-0.78f, 0.42f).nod(0.2f)
                .rArm(0.25f, 0.95f, 0.25f).lArm(-1.45f, -0.35f, 0.1f).aim(0f, 0.5f)
                .rLeg(0.7f, 0f, 0.28f).lLeg(-0.62f, 0f, -0.2f)
                .elbows(-2.5f, -0.2f).knees(0.9f, 1.15f)
                .move(0.42f, -0.12f);
    }

    private static final CombatPose.Key[] JAJANKEN_READY = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(7f, jajankenClassic(), CombatPose.Ease.SMOOTH),
    };

    private static final CombatPose.Key[] JAJANKEN_READY_EPIC = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(9f, jajankenEpic(), CombatPose.Ease.SMOOTH),
    };

    /** Frappe classique : fente bondissante, hanches qui claquent, poing droit tendu droit devant, prolongement net, retour amorti. */
    private static final CombatPose.Key[] JAJANKEN_STRIKE = {
            key(0f, jajankenClassic(), CombatPose.Ease.LINEAR),
            key(1.6f, new CombatPose().body(0.8f, 0.34f).nod(0.12f)
                    .rArm(-HP - 0.05f, -0.05f, 0f).aim(1f, 0f).lArm(0.8f, 0.25f, -0.45f)
                    .rLeg(1.0f, 0f, 0.1f).lLeg(-0.8f, 0f, -0.1f).move(0.2f, 0.72f).elbows(0f, -0.5f).knees(0.05f, 0.95f), CombatPose.Ease.SNAP),
            key(5.5f, new CombatPose().body(0.85f, 0.36f).nod(0.12f)
                    .rArm(-HP - 0.1f, -0.07f, 0f).aim(1f, 0f).lArm(0.85f, 0.25f, -0.45f)
                    .rLeg(1.02f, 0f, 0.1f).lLeg(-0.82f, 0f, -0.1f).move(0.2f, 0.78f).elbows(0f, -0.5f).knees(0.05f, 0.95f), CombatPose.Ease.LINEAR),
            key(17f, new CombatPose().body(0.8f, 0.27f).nod(0.1f)
                    .rArm(-HP - 0.1f, -0.07f, 0f).aim(1f, 0f).lArm(0.75f, 0.2f, -0.4f)
                    .rLeg(0.92f, 0f, 0.1f).lLeg(-0.78f, 0f, -0.1f).move(0.18f, 0.64f).elbows(0f, -0.5f).knees(0.05f, 0.9f), CombatPose.Ease.LINEAR), // follow-through tenu
            key(24f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Frappe ultime : tout le poids dans l'axe, très bas, appui avant écrasé, bras libre rejeté en arrière, long maintien. */
    private static final CombatPose.Key[] JAJANKEN_STRIKE_EPIC = {
            key(0f, jajankenEpic(), CombatPose.Ease.LINEAR),
            key(2f, new CombatPose().body(0.85f, 0.48f).nod(0.14f)
                    .rArm(-HP - 0.02f, -0.05f, 0f).aim(1f, 0f).lArm(0.9f, 0.3f, -0.5f)
                    .rLeg(1.05f, 0f, 0.12f).lLeg(-0.88f, 0f, -0.12f).move(0.38f, 0.7f).elbows(0f, -0.55f).knees(0.05f, 1.1f), CombatPose.Ease.SNAP),
            key(8f, new CombatPose().body(0.9f, 0.5f).nod(0.14f)
                    .rArm(-HP - 0.08f, -0.07f, 0f).aim(1f, 0f).lArm(0.95f, 0.3f, -0.5f)
                    .rLeg(1.08f, 0f, 0.12f).lLeg(-0.9f, 0f, -0.12f).move(0.4f, 0.76f).elbows(0f, -0.55f).knees(0.05f, 1.1f), CombatPose.Ease.LINEAR),
            key(18f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Coup final du Kick & Jajanken : départ de la garde de ce combo, même frappe que la première version du coup. */
    private static final CombatPose.Key[] KICK_STRIKE_POSE = {
            key(0f, jajankenEpic(), CombatPose.Ease.LINEAR),
            key(1.6f, new CombatPose().body(0.75f, 0.25f).nod(0.1f)
                    .rArm(-HP - 0.05f, -0.05f, 0f).aim(1f, 0f).lArm(0.7f, 0.2f, -0.4f)
                    .rLeg(0.9f, 0f, 0.1f).lLeg(-0.75f, 0f, -0.1f).move(0.18f, 0.6f).elbows(0f, -0.5f).knees(0.05f, 0.9f), CombatPose.Ease.SNAP),
            key(5.5f, new CombatPose().body(0.8f, 0.27f).nod(0.1f)
                    .rArm(-HP - 0.1f, -0.07f, 0f).aim(1f, 0f).lArm(0.75f, 0.2f, -0.4f)
                    .rLeg(0.92f, 0f, 0.1f).lLeg(-0.78f, 0f, -0.1f).move(0.18f, 0.64f).elbows(0f, -0.5f).knees(0.05f, 0.9f), CombatPose.Ease.LINEAR),
            key(14f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Coup de pied circulaire (jambe droite) : jambe armée sur le côté, hanches qui tournent, buste en contrepoids. */
    private static final CombatPose.Key[] KICK = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(2.5f, guard().body(-0.3f, -0.12f).rLeg(-1.2f, 0.8f, 0.5f).lLeg(0.05f, 0f, -0.08f)
                    .rArm(0.3f, 0f, 0.35f).lArm(-1.3f, 0.4f, 0f).move(-0.02f, 0f)
                    .elbows(-0.3f, -1.3f).knees(1.5f, 0.15f), CombatPose.Ease.SMOOTH),
            key(4.5f, guard().body(0.45f, -0.22f).roll(-0.08f).rLeg(-1.5f, -0.25f, 0.25f).lLeg(0.1f, 0f, -0.1f)
                    .rArm(0.6f, 0f, 0.5f).lArm(-1.0f, 0.6f, -0.2f).move(-0.03f, 0.08f)
                    .elbows(-0.2f, -1.1f).knees(0f, 0.2f), CombatPose.Ease.SNAP),
            key(6.5f, guard().body(0.6f, -0.2f).roll(-0.08f).rLeg(-1.45f, -0.5f, 0.2f).lLeg(0.1f, 0f, -0.1f)
                    .rArm(0.6f, 0f, 0.5f).lArm(-1.0f, 0.6f, -0.2f).move(-0.02f, 0.1f)
                    .elbows(-0.2f, -1.1f).knees(0.1f, 0.2f), CombatPose.Ease.LINEAR),
            key(12f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    // ---- Kick & Jajanken : coup de pied (bassin, torse, épaules, jambes), retour au sol, puis garde de Jajanken ----
    /** Jambe armée sur le côté, hanches pivotées, buste en contrepoids. */
    private static CombatPose kickChambered() {
        return guard().body(-0.35f, -0.15f).rLeg(-1.3f, 0.8f, 0.5f).lLeg(0.05f, 0f, -0.08f)
                .rArm(0.3f, 0f, 0.35f).lArm(-1.3f, 0.4f, 0f).move(-0.03f, 0f)
                .elbows(-0.3f, -1.3f).knees(1.6f, 0.15f);
    }

    /** Jambe tendue, hanches qui claquent vers l'avant, tout le buste suit. */
    private static CombatPose kickExtended() {
        return guard().body(0.65f, -0.22f).roll(-0.1f).rLeg(-1.5f, -0.35f, 0.2f).lLeg(0.1f, 0f, -0.1f)
                .rArm(0.6f, 0f, 0.5f).lArm(-1.0f, 0.6f, -0.2f).move(-0.02f, 0.12f)
                .elbows(-0.2f, -1.1f).knees(0.05f, 0.2f);
    }

    private static final CombatPose.Key[] KICK_JAJANKEN_START = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(4f, kickChambered(), CombatPose.Ease.SMOOTH),
            key(8f, kickChambered().move(-0.05f, -0.02f), CombatPose.Ease.LINEAR),
    };
    private static final CombatPose.Key[] KICK_JAJANKEN_HIT = {
            key(0f, kickChambered(), CombatPose.Ease.LINEAR),
            key(2f, kickExtended(), CombatPose.Ease.SNAP),
            key(6f, kickExtended(), CombatPose.Ease.LINEAR),
    };
    private static final CombatPose.Key[] KICK_JAJANKEN_RECOVER = {
            key(0f, kickExtended(), CombatPose.Ease.LINEAR),
            key(3f, guard().body(0.2f, -0.08f).rLeg(0.3f, 0f, 0.12f).lLeg(-0.1f, 0f, -0.1f).rArm(0.2f, 0f, 0.2f).lArm(-0.6f, 0.3f, 0f)
                    .knees(0.4f, 0.3f), CombatPose.Ease.SMOOTH),
            key(8f, jajankenEpic(), CombatPose.Ease.SMOOTH),
    };
    private static final CombatPose.Key[] KICK_JAJANKEN_CHARGE = {
            key(0f, jajankenEpic(), CombatPose.Ease.LINEAR),
            key(220f, jajankenEpic(), CombatPose.Ease.LINEAR),
    };

    /** Lancer : le bras se lève derrière l'épaule puis fouette devant, poignet détendu. */
    private static final CombatPose.Key[] THROW = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(2f, guard().body(-0.18f, 0.22f).rArm(-2.5f, -0.1f, 0.25f).elbows(-1.6f, -1.2f).lArm(-1.3f, 0.45f, 0f)
                    .rLeg(0.3f, 0f, 0.08f).lLeg(-0.3f, 0f, -0.08f).move(0.05f, -0.03f), CombatPose.Ease.SMOOTH),
            key(3.4f, guard().body(0.4f, -0.2f).rArm(-HP - 0.12f, -0.05f, 0f).aim(1f, 0f).elbows(0f, -1.2f)
                    .lArm(0.5f, 0.3f, -0.3f).rLeg(0.4f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f).move(0.05f, 0.12f), CombatPose.Ease.SNAP),
            key(5f, guard().body(0.4f, -0.2f).rArm(-HP - 0.15f, -0.05f, 0f).aim(1f, 0f).elbows(0f, -1.2f)
                    .lArm(0.5f, 0.3f, -0.3f).move(0.05f, 0.13f), CombatPose.Ease.LINEAR),
            key(9f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Bond de Pitou : détente, montée bras levés, puis plongeon tête la première, bras devant. */
    private static final CombatPose.Key[] POUNCE = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(3f, guard().body(-0.4f, 0f).rArm(0.8f, 0f, 0.4f).lArm(0.8f, 0f, -0.4f).rLeg(0.5f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .elbows(-0.4f, -0.4f).knees(1.2f, 1.2f).move(0.25f, -0.05f), CombatPose.Ease.SMOOTH),
            key(8f, guard().body(-0.15f, 0f).rArm(-2.6f, 0.5f, 0.4f).lArm(-2.6f, -0.5f, -0.4f).rLeg(-0.7f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .elbows(-0.3f, -0.3f).knees(1.0f, 0.8f), CombatPose.Ease.SMOOTH),
            key(13f, guard().body(-0.4f, 0f).rArm(-2.9f, 0.6f, 0.5f).lArm(-2.9f, -0.6f, -0.5f).rLeg(-0.5f, 0f, 0.1f).lLeg(-0.3f, 0f, -0.1f)
                    .elbows(-0.2f, -0.2f).knees(0.8f, 0.6f), CombatPose.Ease.SMOOTH),
            key(15f, guard().body(1.1f, 0f).nod(0.1f).rArm(-HP - 0.7f, -0.3f, 0f).lArm(-HP - 0.7f, 0.3f, 0f).rLeg(0.7f, 0f, 0.1f).lLeg(0.5f, 0f, -0.1f)
                    .elbows(0f, 0f).knees(0.2f, 0.4f).move(0f, 0.2f), CombatPose.Ease.SNAP),
            key(26f, guard().body(1.1f, 0f).nod(0.1f).rArm(-HP - 0.7f, -0.3f, 0f).lArm(-HP - 0.7f, 0.3f, 0f).rLeg(0.7f, 0f, 0.1f).lLeg(0.5f, 0f, -0.1f)
                    .elbows(0f, 0f).knees(0.2f, 0.4f).move(0f, 0.2f), CombatPose.Ease.LINEAR),
            key(34f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Thunderbolt tenu : le bras part en arrière puis reste tendu devant, légèrement tremblant, jusqu'au relâchement. */
    private static final CombatPose.Key[] THUNDER_HOLD = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(2f, guard().body(-0.18f, 0.22f).rArm(-2.5f, -0.1f, 0.25f).elbows(-1.6f, -1.2f).lArm(-1.3f, 0.45f, 0f)
                    .rLeg(0.3f, 0f, 0.08f).lLeg(-0.3f, 0f, -0.08f).move(0.05f, -0.03f), CombatPose.Ease.SMOOTH),
            key(4f, guard().body(0.4f, -0.2f).rArm(-HP - 0.12f, -0.05f, 0f).aim(1f, 0f).elbows(0f, -1.2f)
                    .lArm(0.5f, 0.3f, -0.3f).rLeg(0.4f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f).move(0.05f, 0.12f), CombatPose.Ease.SNAP),
            key(116f, guard().body(0.4f, -0.2f).rArm(-HP - 0.12f, -0.05f, 0f).aim(1f, 0f).elbows(0f, -1.2f)
                    .lArm(0.5f, 0.3f, -0.3f).rLeg(0.4f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f).move(0.05f, 0.12f), CombatPose.Ease.LINEAR),
            key(120f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Ruée de Pitou : contraction puis jambes tendues, corps à l'horizontale, bras repliés en arrière. */
    private static final CombatPose.Key[] DASH = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(2f, guard().body(0.5f, 0f).rArm(0.6f, 0f, 0.3f).lArm(0.6f, 0f, -0.3f).rLeg(0.5f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .elbows(-0.5f, -0.5f).knees(1.3f, 1.3f).move(0.2f, -0.05f), CombatPose.Ease.SMOOTH),
            key(4f, guard().body(1.3f, 0f).nod(0.15f).rArm(1.2f, 0f, 0.35f).lArm(1.2f, 0f, -0.35f).rLeg(0.15f, 0f, 0.05f).lLeg(0.1f, 0f, -0.05f)
                    .elbows(0f, 0f).knees(0f, 0f).move(0f, 0.2f), CombatPose.Ease.SNAP),
            key(10f, guard().body(1.3f, 0f).nod(0.15f).rArm(1.2f, 0f, 0.35f).lArm(1.2f, 0f, -0.35f).rLeg(0.15f, 0f, 0.05f).lLeg(0.1f, 0f, -0.05f)
                    .move(0f, 0.2f), CombatPose.Ease.LINEAR),
            key(14f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };

    /** Griffes : les deux bras s'écartent puis balaient en croix vers l'avant. */
    private static final CombatPose.Key[] CLAWS = {
            key(0f, guard().weight(0f), CombatPose.Ease.LINEAR),
            key(2f, guard().body(-0.15f, 0f).rArm(-1.3f, 0.9f, 0.3f).lArm(-1.3f, -0.9f, -0.3f).elbows(-0.8f, -0.8f)
                    .knees(0.3f, 0.3f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            key(4f, guard().body(0.4f, 0f).rArm(-1.4f, -0.7f, 0f).lArm(-1.4f, 0.7f, 0f).elbows(0f, 0f)
                    .rLeg(0.4f, 0f, 0.08f).lLeg(-0.3f, 0f, -0.08f).move(0.05f, 0.14f), CombatPose.Ease.SNAP),
            key(6f, guard().body(0.4f, 0f).rArm(-1.4f, -0.7f, 0f).lArm(-1.4f, 0.7f, 0f).move(0.05f, 0.14f), CombatPose.Ease.LINEAR),
            key(10f, guard().weight(0f), CombatPose.Ease.RECOVER),
    };


    // ---------- Gestes des armes de Crazy Slot (Kite) ----------
    // Rappel : bras / jambes x négatif = vers l'avant (-HP = horizontal) ; torsion positive = l'épaule droite avance ; l'arme tient à
    // la main droite et pointe vers le haut ou vers l'avant selon l'angle du bras (voir KiteWeaponRenderer).

    /** Pose de base tenue (identique à la pose tenue de l'arme) : sert de point de départ et d'arrivée des gestes. */
    private static CombatPose kiteBase(int idx) {
        return held(idx).weight(1f);
    }

    /** Sceptre : le bâton se lève derrière l'épaule, puis s'abat devant. */
    private static final CombatPose.Key[] KITE_STAFF = {
            key(0f, kiteBase(0), CombatPose.Ease.LINEAR),
            key(5f, guard().body(-0.35f, -0.05f).rArm(-2.5f, -0.1f, 0.3f).lArm(-0.3f, 0.2f, -0.2f).rLeg(0.3f, 0f, 0.06f).lLeg(-0.3f, 0f, -0.06f)
                    .move(0.04f, -0.03f), CombatPose.Ease.SMOOTH),
            key(8f, guard().body(0.45f, 0.2f).rArm(-1.0f, -0.1f, 0.1f).lArm(0.3f, 0.2f, -0.3f).rLeg(0.5f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f)
                    .move(0.1f, 0.12f), CombatPose.Ease.SNAP),
            key(14f, guard().body(0.45f, 0.2f).rArm(-0.95f, -0.1f, 0.1f).lArm(0.3f, 0.2f, -0.3f).rLeg(0.5f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f)
                    .move(0.1f, 0.12f), CombatPose.Ease.LINEAR),
            key(24f, kiteBase(0), CombatPose.Ease.RECOVER),
    };

    /** Silent Waltz : bras tendu en arrière, tout le corps tourne de plus de 360° sur lui-même, la faux entraînée à bout de bras. */
    /** Rotation finale du bras de la faux autour de la verticale (-240°). */
    private static final float SCYTHE_FINAL_YAW = -4.1888f;

    private static final CombatPose.Key[] KITE_SCYTHE = {
            key(0f, kiteBase(1), CombatPose.Ease.LINEAR),
            // le bras monte vers la pose finale (rotation de -240° autour de la verticale, réglée avec l'outil de pose) pendant l'armement
            key(4f, guard().body(-0.9f, 0.05f).rArm(1.51f, -2.1f, 0.1f).lArm(-0.2f, 0.3f, -0.8f).rLeg(0.3f, 0f, 0.12f).lLeg(-0.3f, 0f, -0.12f)
                    .move(0.1f, 0f), CombatPose.Ease.SMOOTH),
            key(6f, guard().body(1.6f, 0.08f).rArm(1.51f, SCYTHE_FINAL_YAW, 0.1f).lArm(-0.2f, 0.3f, -1.0f).rLeg(0.3f, 0f, 0.12f).lLeg(-0.3f, 0f, -0.12f)
                    .move(0.06f, 0f), CombatPose.Ease.SNAP),
            key(12f, guard().body(4.2f, 0.08f).rArm(1.51f, SCYTHE_FINAL_YAW, 0.1f).lArm(-0.2f, 0.3f, -1.1f).rLeg(0.3f, 0f, 0.12f).lLeg(-0.3f, 0f, -0.12f)
                    .move(0.06f, 0f), CombatPose.Ease.LINEAR),
            key(18f, guard().body(6.2832f, 0.06f).rArm(1.51f, SCYTHE_FINAL_YAW, 0.1f).lArm(-0.2f, 0.3f, -1.0f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            // fin : un tour complet est fait, on revient doucement à la pose de repos (même position visuelle, sans contre-rotation)
            key(26f, spun(kiteBase(1)), CombatPose.Ease.RECOVER),
    };

    /** Pose donnée avec la torsion du buste à un tour complet (équivalente à 0 à l'écran). */
    private static CombatPose spun(CombatPose p) {
        CombatPose q = p.copy();
        q.twist = 6.2832f;
        return q;
    }

    /** Dosage 0 (repos) à 1 (pose finale) de la tenue de l'arme de Crazy Slot, lu par son rendu juste après la pose du corps. */
    public static float itemBlend = 0f;

    /** Massue : grand coup latéral, de la droite vers la gauche, le buste tourne derrière le bras. */
    private static final CombatPose.Key[] KITE_MACE = {
            key(0f, kiteBase(2), CombatPose.Ease.LINEAR),
            key(6f, guard().body(-1.0f, 0.1f).rArm(-0.5f, 0.8f, 0.9f).lArm(-0.4f, 0.4f, -0.3f).rLeg(0.4f, 0f, 0.14f).lLeg(-0.4f, 0f, -0.14f)
                    .move(0.12f, -0.05f), CombatPose.Ease.SMOOTH),
            key(9f, guard().body(1.1f, 0.14f).rArm(-0.9f, -0.9f, 0.2f).lArm(-0.4f, 0.4f, -0.5f).rLeg(0.6f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .move(0.1f, 0.2f), CombatPose.Ease.SNAP),
            key(15f, guard().body(1.15f, 0.14f).rArm(-0.9f, -0.95f, 0.2f).lArm(-0.4f, 0.4f, -0.5f).rLeg(0.6f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .move(0.1f, 0.2f), CombatPose.Ease.LINEAR),
            key(26f, kiteBase(2), CombatPose.Ease.RECOVER),
    };

    /** Carabine : à deux mains, trois petits reculs de l'épaule. */
    private static final CombatPose.Key[] KITE_RIFLE = {
            key(0f, kiteBase(3), CombatPose.Ease.LINEAR),
            key(4f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            key(5f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, -0.04f), CombatPose.Ease.SNAP),
            key(8f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            key(12f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, -0.04f), CombatPose.Ease.SNAP),
            key(15f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            key(19f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, -0.04f), CombatPose.Ease.SNAP),
            key(22f, kiteBase(3).body(0.1f, 0.03f).aim(0.6f, 0.6f).move(0.06f, 0f), CombatPose.Ease.SMOOTH),
            key(30f, kiteBase(3), CombatPose.Ease.RECOVER),
    };

    /** Épée : l'épée recule à hauteur d'épaule, puis un coup net descend devant. */
    private static final CombatPose.Key[] KITE_SWORD = {
            key(0f, kiteBase(4), CombatPose.Ease.LINEAR),
            key(4f, guard().body(-0.4f, -0.08f).rArm(-2.2f, -0.05f, 0.25f).lArm(-0.3f, 0.3f, -0.2f).rLeg(0.4f, 0f, 0.08f).lLeg(-0.4f, 0f, -0.08f)
                    .move(0.06f, -0.03f), CombatPose.Ease.SMOOTH),
            key(6.5f, guard().body(0.5f, 0.2f).rArm(-1.0f, -0.08f, 0.05f).lArm(0.4f, 0.3f, -0.3f).aim(0.5f, 0f).rLeg(0.6f, 0f, 0.08f).lLeg(-0.5f, 0f, -0.08f)
                    .move(0.12f, 0.22f), CombatPose.Ease.SNAP),
            key(12f, guard().body(0.5f, 0.2f).rArm(-0.95f, -0.08f, 0.05f).lArm(0.4f, 0.3f, -0.3f).aim(0.5f, 0f).rLeg(0.6f, 0f, 0.08f).lLeg(-0.5f, 0f, -0.08f)
                    .move(0.12f, 0.22f), CombatPose.Ease.LINEAR),
            key(24f, kiteBase(4), CombatPose.Ease.RECOVER),
    };

    /** Arc : l'archer garde l'arc tendu, le bras gauche tire la corde en arrière puis la lâche. */
    private static final CombatPose.Key[] KITE_BOW = {
            key(0f, kiteBase(5), CombatPose.Ease.LINEAR),
            key(8f, kiteBase(5).body(0.15f, 0.02f).lArm(-1.45f, 0.95f, 0f).elbows(0f, -0.9f), CombatPose.Ease.SMOOTH),
            key(9.5f, kiteBase(5).body(0.15f, 0.02f).lArm(-1.45f, 0.95f, 0f).elbows(0f, -0.9f), CombatPose.Ease.LINEAR),
            key(11f, kiteBase(5).body(0.05f, 0f).lArm(-1.5f, 0.35f, 0.2f).move(0.02f, -0.03f), CombatPose.Ease.SNAP),
            key(28f, kiteBase(5), CombatPose.Ease.RECOVER),
    };

    /** Numéro mystère : les deux bras montent, puis frappent le sol d'un coup. */
    private static final CombatPose.Key[] KITE_MYSTERY = {
            key(0f, kiteBase(6), CombatPose.Ease.LINEAR),
            key(6f, guard().body(-0.2f, -0.2f).rArm(-3.0f, -0.1f, 0.3f).lArm(-3.0f, 0.1f, -0.3f).rLeg(0.3f, 0f, 0.1f).lLeg(-0.3f, 0f, -0.1f)
                    .move(0.05f, 0f), CombatPose.Ease.SMOOTH),
            key(9f, guard().body(0.1f, 0.5f).rArm(-1.2f, -0.2f, 0f).lArm(-1.2f, 0.2f, 0f).rLeg(0.6f, 0f, 0.1f).lLeg(-0.5f, 0f, -0.1f)
                    .move(0.18f, 0.1f), CombatPose.Ease.SNAP),
            key(16f, guard().body(0.1f, 0.5f).rArm(-1.2f, -0.2f, 0f).lArm(-1.2f, 0.2f, 0f).move(0.18f, 0.1f), CombatPose.Ease.LINEAR),
            key(28f, kiteBase(6), CombatPose.Ease.RECOVER),
    };

    /** Bouclier : accroupi derrière le bouclier, puis le corps plonge vers l'avant. */
    private static final CombatPose.Key[] KITE_SHIELD = {
            key(0f, kiteBase(7), CombatPose.Ease.LINEAR),
            key(4f, kiteBase(7).body(-0.1f, 0.1f).move(0.2f, -0.1f), CombatPose.Ease.SMOOTH),
            key(7f, kiteBase(7).body(0.2f, 0.45f).rLeg(0.9f, 0f, 0.1f).lLeg(-0.9f, 0f, -0.1f).knees(0.1f, 0.5f).move(0.12f, 0.45f), CombatPose.Ease.SNAP),
            key(14f, kiteBase(7).body(0.2f, 0.45f).rLeg(0.9f, 0f, 0.1f).lLeg(-0.9f, 0f, -0.1f).knees(0.1f, 0.5f).move(0.12f, 0.45f), CombatPose.Ease.LINEAR),
            key(24f, kiteBase(7), CombatPose.Ease.RECOVER),
    };

    /** Marteau : accroupi, bond, marteau tenu à deux mains au-dessus de la tête, plongeon et frappe au sol. */
    private static final CombatPose.Key[] KITE_HAMMER = {
            key(0f, kiteBase(8), CombatPose.Ease.LINEAR),
            key(4f, guard().body(-0.1f, 0.25f).rArm(-1.0f, 0.1f, 0.1f).lArm(-1.0f, 0.2f, -0.1f).rLeg(0.9f, 0f, 0.1f).lLeg(-0.9f, 0f, -0.1f)
                    .knees(1.1f, 1.1f).move(0.3f, -0.05f), CombatPose.Ease.SMOOTH),
            key(8f, guard().body(0f, -0.1f).rArm(-2.9f, 0.1f, 0.15f).lArm(-2.9f, 0.1f, -0.15f).rLeg(-0.4f, 0f, 0.1f).lLeg(-0.2f, 0f, -0.1f)
                    .knees(0.6f, 0.6f), CombatPose.Ease.SMOOTH),
            key(13f, guard().body(0f, -0.15f).rArm(-3.0f, 0.1f, 0.15f).lArm(-3.0f, 0.1f, -0.15f).rLeg(-0.3f, 0f, 0.1f).lLeg(-0.2f, 0f, -0.1f)
                    .knees(0.5f, 0.5f), CombatPose.Ease.LINEAR),
            key(16f, guard().body(0.2f, 0.65f).rArm(-1.1f, 0f, 0.1f).lArm(-1.1f, 0.1f, -0.1f).rLeg(0.5f, 0f, 0.1f).lLeg(-0.4f, 0f, -0.1f)
                    .knees(0.4f, 0.8f).move(0.28f, 0.25f), CombatPose.Ease.SNAP),
            key(24f, guard().body(0.2f, 0.65f).rArm(-1.1f, 0f, 0.1f).lArm(-1.1f, 0.1f, -0.1f).knees(0.4f, 0.8f).move(0.28f, 0.25f), CombatPose.Ease.LINEAR),
            key(32f, kiteBase(8), CombatPose.Ease.RECOVER),
    };

    /** Bazooka : le tube sur l'épaule, tir, puis le buste recule sous le choc. */
    private static final CombatPose.Key[] KITE_BAZOOKA = {
            key(0f, kiteBase(9), CombatPose.Ease.LINEAR),
            key(6f, kiteBase(9).body(0.12f, 0.02f).aim(0.5f, 0.5f), CombatPose.Ease.SMOOTH),
            key(8f, kiteBase(9).body(-0.15f, -0.18f).aim(0.5f, 0.5f).move(0.03f, -0.1f), CombatPose.Ease.SNAP),
            key(16f, kiteBase(9).body(-0.05f, -0.08f).aim(0.5f, 0.5f).move(0.03f, -0.05f), CombatPose.Ease.SMOOTH),
            key(30f, kiteBase(9), CombatPose.Ease.RECOVER),
    };

    // ---------- Pose tenue des armes de Crazy Slot ----------

    /**
     * Pose tenue de l'arme {@code idx} (pour une main droite), à la manière de ce qu'on tient en vrai : bâton, masse, épée et
     * marteau comme un outil de Minecraft (bras plié devant, arme penchée vers l'avant), arc bandé à bout de bras, carabine à deux
     * mains, bouclier devant la poitrine, bazooka sur l'épaule, faux immense tenue à bout de bras tendu vers l'arrière.
     * L'orientation de l'arme dépend de l'angle du bras (voir {@code KiteWeaponRenderer}) : les deux sont réglés ensemble.
     */
    private static CombatPose held(int idx) {
        CombatPose p = new CombatPose().weight(1f);
        // jambes et buste au repos (les poses tenues ne touchent que les bras ; les gestes, eux, remplacent tout)
        p.rLeg(0f, 0f, 0.04f).lLeg(0f, 0f, -0.04f);
        switch (idx) {
            case 0, 4, 6 -> p.rArm(-0.62f, -0.12f, 0.1f).lArm(0.1f, 0.05f, -0.1f);                 // outil : bras plié devant
            case 1 -> p.rArm(1.51f, 0f, 0.1f).lArm(0.08f, 0.05f, -0.12f).body(-0.2f, 0f).nod(0.19f); // faux : bras levé, réglé avec l'outil de pose (]) le 6 déc.
            case 2, 8 -> p.rArm(-0.62f, -0.12f, 0.1f).lArm(-0.2f, 0.2f, -0.2f);                    // masse / marteau : un peu plus lourd
            case 3 -> p.rArm(-1.5095f, 0.0757f, 0.15f).lArm(0.1f, 0.05f, -0.1f).aim(1f, 0f).body(0.05f, 0f);       // fusil : une main, en diagonale devant le buste, canon vers le bas
            case 5 -> p.rArm(-HP, -0.1f, 0.05f).lArm(-HP + 0.05f, 0.5f, 0f).aim(1f, 1f).body(0.15f, 0f); // arc bandé
            case 7 -> p.rArm(-1.0f, -0.55f, 0f).lArm(0.1f, 0.05f, -0.1f);                           // bouclier devant la poitrine
            case 9 -> p.rArm(-2.544f, 0.424f, -0.025f).lArm(-1.7233f, 1.307f, 0f).aim(1f, 1f).body(0.1f, 0f); // bazooka sur l'épaule
            default -> p.rArm(-0.62f, -0.12f, 0.1f);
        }
        return p;
    }

    /** Index de l'arme de Crazy Slot tenue en main principale, ou -1. */
    private static int heldWeapon(LivingEntity e) {
        return e.getMainHandItem().getItem() instanceof com.evandouard.hxh.item.KiteWeaponItem k ? k.index() : -1;
    }

    private static CombatPose.Key[] kiteKeys(CombatAnim a) {
        return switch (a) {
            case KITE_STAFF -> KITE_STAFF;
            case KITE_SCYTHE -> KITE_SCYTHE;
            case KITE_MACE -> KITE_MACE;
            case KITE_RIFLE -> KITE_RIFLE;
            case KITE_SWORD -> KITE_SWORD;
            case KITE_BOW -> KITE_BOW;
            case KITE_MYSTERY -> KITE_MYSTERY;
            case KITE_SHIELD -> KITE_SHIELD;
            case KITE_HAMMER -> KITE_HAMMER;
            case KITE_BAZOOKA -> KITE_BAZOOKA;
            default -> null;
        };
    }

    /** Pose du coup {@code p} à l'instant {@code t}, dans le bon sens pour l'entité (droitier / gaucher). */
    private static CombatPose evaluate(Playing p, LivingEntity entity, float t) {
        boolean rightMain = entity.getMainArm() == HumanoidArm.RIGHT;
        CombatPose pose = switch (p.anim()) {
            // le coup de la main principale est le cross ; l'autre main lance le direct
            case PUNCH_MAIN -> CombatPose.sample(CROSS, t);
            case PUNCH_OFF -> CombatPose.sample(JAB, t);
            case CHARGE -> CombatPose.sample(CHARGE, t);
            case CHARGED_PUNCH -> CombatPose.sample(CHARGED, t);
            case JAJANKEN_READY -> CombatPose.sample(JAJANKEN_READY, t);
            case JAJANKEN_READY_EPIC -> CombatPose.sample(JAJANKEN_READY_EPIC, t);
            case JAJANKEN_STRIKE -> CombatPose.sample(JAJANKEN_STRIKE, t);
            case JAJANKEN_STRIKE_EPIC -> CombatPose.sample(JAJANKEN_STRIKE_EPIC, t);
            case KICK_JAJANKEN_PUNCH -> CombatPose.sample(JAJANKEN_STRIKE_EPIC, t); // même frappe ultime : buste très penché, appui écrasé, épaule engagée
            case KICK_JAJANKEN_START -> CombatPose.sample(KICK_JAJANKEN_START, t);
            case KICK_JAJANKEN_HIT -> CombatPose.sample(KICK_JAJANKEN_HIT, t);
            case KICK_JAJANKEN_RECOVER -> CombatPose.sample(KICK_JAJANKEN_RECOVER, t);
            case KICK_JAJANKEN_CHARGE -> CombatPose.sample(KICK_JAJANKEN_CHARGE, t);
            case KICK -> CombatPose.sample(KICK, t);
            case THROW -> CombatPose.sample(THROW, t);
            case POUNCE -> CombatPose.sample(POUNCE, t);
            case CLAWS -> CombatPose.sample(CLAWS, t);
            case DASH -> CombatPose.sample(DASH, t);
            case THUNDER_HOLD -> CombatPose.sample(THUNDER_HOLD, t);
            case KITE_STAFF, KITE_SCYTHE, KITE_MACE, KITE_RIFLE, KITE_SWORD, KITE_BOW, KITE_MYSTERY, KITE_SHIELD, KITE_HAMMER,
                 KITE_BAZOOKA -> CombatPose.sample(kiteKeys(p.anim()), t);
            default -> guard().weight(0f);
        };
        if (!rightMain) pose = pose.mirror();
        if (p.from() != null && t < CROSSFADE) pose = CombatPose.lerp(p.from(), pose, CombatPose.Ease.SMOOTH.apply(t / CROSSFADE));
        return pose;
    }

    private static float time(Playing p, LivingEntity entity, float ageInTicks) {
        if (studioFor(entity)) return studioT;
        return entity.level().getGameTime() - p.start() + (ageInTicks - entity.tickCount);
    }

    // ---------- Vue extérieure ----------

    /** Appelé à la fin de {@code HumanoidModel.setupAnim} pour toute entité humanoïde. */
    public static void applyToModel(HumanoidModel<?> model, LivingEntity entity, float ageInTicks, float headPitch) {
        itemBlend = 0f;
        Playing p = current(entity);
        CombatPose pose;
        boolean armsOnly = false; // arme de Crazy Slot tenue : seuls les bras (et le buste) bougent, les jambes marchent normalement
        if (p == null) {
            int idx = heldWeapon(entity);
            if (idx < 0) return;
            pose = held(idx);
            if (entity.getMainArm() != HumanoidArm.RIGHT) pose = pose.mirror();
            armsOnly = true;
        } else {
            float t = time(p, entity, ageInTicks);
            pose = evaluate(p, entity, t);
            if ((p.anim() == CombatAnim.CHARGE && t > com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS + 8f) || ((p.anim() == CombatAnim.JAJANKEN_READY || p.anim() == CombatAnim.JAJANKEN_READY_EPIC || p.anim() == CombatAnim.KICK_JAJANKEN_CHARGE) && t > 8f)) {
                // armé et tendu : le corps tremble sous l'aura contenue
                pose = pose.copy();
                pose.twist += Mth.sin(ageInTicks * 2.3f) * 0.02f;
                float sh = Mth.sin(ageInTicks * 3.1f) * 0.035f;
                pose.rArm[0] += sh;
                pose.lArm[0] += sh;
            }
        }
        itemBlend = heldWeapon(entity) == 1 ? Mth.clamp(Math.abs(pose.rArm[1]) / -SCYTHE_FINAL_YAW, 0f, 1f) : 0f;
        float w = Mth.clamp(pose.weight, 0f, 1f);
        if (w <= 0.001f) return;
        float pitch = headPitch * Mth.DEG_TO_RAD;
        float look = model.head.yRot;

        // buste : torsion, inclinaison (avec le décalage des membres, comme l'accroupi de Minecraft), roulis
        float lean = pose.lean * w;
        float twist = pose.twist * w;
        model.body.yRot = twist;
        model.body.xRot = Mth.lerp(w, model.body.xRot, pose.lean);
        model.body.zRot = Mth.lerp(w, model.body.zRot, pose.roll);
        model.body.y += 6.4f * lean;
        model.head.y += 8.4f * lean;
        model.head.xRot += pose.nod * w;
        model.rightArm.y = 2f + 6.4f * lean;
        model.leftArm.y = 2f + 6.4f * lean;
        model.rightLeg.z += 8f * lean;
        model.leftLeg.z += 8f * lean;
        model.rightLeg.y += 0.4f * lean;
        model.leftLeg.y += 0.4f * lean;

        limb(model.rightArm, pose.rArm, w, pose.rAim, pitch, look);
        limb(model.leftArm, pose.lArm, w, pose.lAim, pitch, look);
        if (!armsOnly) {
            limb(model.rightLeg, pose.rLeg, w, 0f, 0f, 0f);
            limb(model.leftLeg, pose.lLeg, w, 0f, 0f, 0f);
        }
        shoulder(model, twist);
        // un bras qui vise garde sa direction : il compense la torsion du buste (le poing va droit sur la cible)
        model.rightArm.yRot -= pose.rAim * twist;
        model.leftArm.yRot -= pose.lAim * twist;
        if (armsOnly && heldWeapon(entity) == 9) model.leftArm.z -= 2f * w; // bazooka : l'épaule gauche reculée de 2 px (réglage de l'éditeur)
    }

    private static void limb(ModelPart part, float[] r, float w, float aim, float pitch, float look) {
        part.xRot = Mth.lerp(w, part.xRot, r[0] + aim * pitch);
        part.yRot = Mth.lerp(w, part.yRot, r[1] + aim * look);
        part.zRot = Mth.lerp(w, part.zRot, r[2]);
    }

    /** Replace les épaules quand le buste pivote (comme le fait Minecraft pour son animation d'attaque). */
    private static void shoulder(HumanoidModel<?> model, float bodyYaw) {
        model.rightArm.z = Mth.sin(bodyYaw) * 5f;
        model.rightArm.x = -Mth.cos(bodyYaw) * 5f;
        model.leftArm.z = -Mth.sin(bodyYaw) * 5f;
        model.leftArm.x = Mth.cos(bodyYaw) * 5f;
        model.rightArm.yRot += bodyYaw;
        model.leftArm.yRot += bodyYaw;
    }

    // ---------- Personnages GeckoLib (os : torse, bras, avant-bras, jambes, tibias) ----------

    /**
     * Applique le coup en cours aux os d'un personnage GeckoLib (appelé depuis {@code setCustomAnimations}, après
     * les contrôleurs) : torsion et inclinaison du torse, bras et coudes, jambes et genoux, descente et avancée du
     * corps. Les bras et la tête étant enfants du torse, un bras qui vise et la tête compensent sa torsion.
     * Repère : GeckoLib a l'axe Y vers le haut, le modèle de Minecraft vers le bas ; les rotations X et Z changent
     * donc de signe (Y reste le même) — vérifié en jeu (le poing partait en arrière sans cette conversion).
     *
     * @return vrai si un coup est en cours (la tête a alors déjà été orientée)
     */
    public static boolean applyToBones(software.bernie.geckolib.animation.AnimationProcessor<?> bones, LivingEntity entity,
                                       float partialTick, float headPitchDeg, float netHeadYawDeg) {
        Playing p = current(entity);
        CombatPose pose;
        boolean armsOnly = false;
        if (p == null) {
            int idx = heldWeapon(entity);
            if (idx < 0) return false;
            pose = held(idx);
            if (entity.getMainArm() != HumanoidArm.RIGHT) pose = pose.mirror();
            armsOnly = true;
        } else {
            float t = studioFor(entity) ? studioT : entity.level().getGameTime() - p.start() + partialTick;
            pose = evaluate(p, entity, t);
            if ((p.anim() == CombatAnim.CHARGE && t > com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS + 8f) || ((p.anim() == CombatAnim.JAJANKEN_READY || p.anim() == CombatAnim.JAJANKEN_READY_EPIC || p.anim() == CombatAnim.KICK_JAJANKEN_CHARGE) && t > 8f)) {
                pose = pose.copy();
                float age = entity.tickCount + partialTick;
                pose.twist += Mth.sin(age * 2.3f) * 0.02f;
                pose.rArm[0] += Mth.sin(age * 3.1f) * 0.035f;
            }
        }
        float w = Mth.clamp(pose.weight, 0f, 1f);
        if (w <= 0.001f) return false;
        float pitch = headPitchDeg * Mth.DEG_TO_RAD, look = netHeadYawDeg * Mth.DEG_TO_RAD;
        var torso = bones.getBone("torso");
        var body = bones.getBone("body");
        var head = bones.getBone("head");
        float twist = pose.twist;
        if (torso != null) {
            torso.setRotY(Mth.lerp(w, torso.getRotY(), twist));
            torso.setRotX(Mth.lerp(w, torso.getRotX(), -pose.lean));
            torso.setRotZ(Mth.lerp(w, torso.getRotZ(), -pose.roll));
        }
        if (head != null) {
            // même convention de regard que NpcGeoModel ; l'inclinaison ajoutée suit le repère GeckoLib
            head.setRotX(pitch - pose.nod * w + pose.lean * w);
            head.setRotY(look - twist * w);
        }
        if (body != null) {
            body.setPosY(Mth.lerp(w, body.getPosY(), -pose.sink * 16f));
            body.setPosZ(Mth.lerp(w, body.getPosZ(), -pose.lunge * 16f));
        }
        geoArm(bones, "right", pose.rArm, pose.rElbow, pose.rAim, pitch, look - twist, w);
        geoArm(bones, "left", pose.lArm, pose.lElbow, pose.lAim, pitch, look - twist, w);
        if (!armsOnly) {
            geoLeg(bones, "right", pose.rLeg, pose.rKnee, w);
            geoLeg(bones, "left", pose.lLeg, pose.lKnee, w);
        }
        return true;
    }

    private static void geoArm(software.bernie.geckolib.animation.AnimationProcessor<?> bones, String side, float[] r,
                               float elbow, float aim, float pitch, float lookRel, float w) {
        var arm = bones.getBone(side + "_arm");
        var fore = bones.getBone(side + "_forearm");
        if (arm == null) return;
        // un coude plié abaisse le bras : la main reste à la même hauteur que le bras tendu du modèle simple
        float x = r[0] + aim * pitch + 0.5f * Math.abs(elbow);
        float rest = arm.getInitialSnapshot().getRotZ();
        arm.setRotX(Mth.lerp(w, arm.getRotX(), -x));
        arm.setRotY(Mth.lerp(w, arm.getRotY(), r[1] + aim * lookRel));
        arm.setRotZ(Mth.lerp(w, arm.getRotZ(), rest - r[2]));
        if (fore != null) fore.setRotX(Mth.lerp(w, fore.getRotX(), -elbow));
    }

    private static void geoLeg(software.bernie.geckolib.animation.AnimationProcessor<?> bones, String side, float[] r,
                               float knee, float w) {
        var leg = bones.getBone(side + "_leg");
        var shin = bones.getBone(side + "_shin");
        if (leg == null) return;
        float rest = leg.getInitialSnapshot().getRotZ();
        // un genou plié fait avancer la cuisse d'autant pour garder le pied sous le corps
        leg.setRotX(Mth.lerp(w, leg.getRotX(), -(r[0] - 0.5f * knee)));
        leg.setRotY(Mth.lerp(w, leg.getRotY(), r[1]));
        leg.setRotZ(Mth.lerp(w, leg.getRotZ(), rest - r[2]));
        if (shin != null) shin.setRotX(Mth.lerp(w, shin.getRotX(), -knee));
    }

    // ---------- Descente et avancée du corps au rendu ----------

    private static final Map<Integer, Boolean> PUSHED = new HashMap<>();

    private static void onPre(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?>)) return;
        Playing p = current(e);
        if (p == null) return;
        float t = time(p, e, e.tickCount + event.getPartialTick());
        CombatPose pose = evaluate(p, e, t);
        float w = Mth.clamp(pose.weight, 0f, 1f);
        if (w <= 0.001f || (Math.abs(pose.sink) < 1e-3f && Math.abs(pose.lunge) < 1e-3f)) return;
        float yaw = Mth.rotLerp(event.getPartialTick(), e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
        float s = e.getScale() * w;
        event.getPoseStack().pushPose();
        // le modèle de Minecraft n'a pas de genoux : descendre tout le corps enfoncerait les pieds dans le sol, on plafonne
        float sink = Math.min(pose.sink, 0.08f);
        event.getPoseStack().translate(-Mth.sin(yaw) * pose.lunge * s, -sink * s, Mth.cos(yaw) * pose.lunge * s);
        PUSHED.put(e.getId(), true);
    }

    private static void onPost(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> event) {
        if (PUSHED.remove(event.getEntity().getId()) != null) event.getPoseStack().popPose();
    }

    // ---------- Courbes de la vue subjective ----------

    /** Coup en vue subjective : léger recul ({@code wind} ticks), sortie explosive, maintien, retour amorti. */
    private static float strike(float t, float wind, float out, float hold, float back) {
        if (t < wind) return -0.18f * CombatPose.Ease.SMOOTH.apply(t / wind);
        t -= wind;
        if (t < out) return Mth.lerp(CombatPose.Ease.SNAP.apply(t / out), -0.18f, 1f);
        if (t < out + hold) return 1f;
        return 1f - CombatPose.Ease.RECOVER.apply((t - out - hold) / back);
    }

    /** Armement : rien pendant l'appui court (coup de pied possible), puis le bras recule. */
    private static float armed(float t) {
        return CombatPose.Ease.SMOOTH.apply((t - com.evandouard.hxh.combat.Combat.CHARGE_MIN_TICKS) / 8f);
    }

    // ---------- Vue à la première personne ----------

    private static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        AbstractClientPlayer player = mc.player;
        if (player == null || player.isInvisible()) return;
        Playing p = current(player);
        if (p == null) return;
        event.setCanceled(true);
        float t = studioFor(player) ? studioT : player.level().getGameTime() - p.start() + event.getPartialTick();
        HumanoidArm mainSide = player.getMainArm();
        HumanoidArm offSide = mainSide.getOpposite();
        var renderer = mc.getEntityRenderDispatcher().getItemInHandRenderer();
        PoseStack pose = event.getPoseStack();

        switch (p.anim()) {
            case PUNCH_MAIN, PUNCH_OFF -> {
                float k = p.anim() == CombatAnim.PUNCH_MAIN ? strike(t, 1.5f, 1.5f, 1.5f, 5.5f) : strike(t, 1f, 1.2f, 1.2f, 5.6f);
                HumanoidArm hit = p.anim() == CombatAnim.PUNCH_MAIN ? mainSide : offSide;
                arm(renderer, event, hit, k, 0f, 0.45f);
                if (hit == offSide) arm(renderer, event, mainSide, 0f, 0f, 0f);
            }
            case CHARGE -> arm(renderer, event, mainSide, 0f, armed(t), 0f);
            case CHARGED_PUNCH -> {
                float k = Math.max(0f, strike(t, 0f, 2.5f, 5.5f, 8f));
                arm(renderer, event, mainSide, k, Math.max(0f, 1f - t / 2f), 0.7f);
            }
            case JAJANKEN_READY, JAJANKEN_READY_EPIC -> arm(renderer, event, mainSide, Math.min(1f, Math.max(0f, t / 3f)), 0f, 0.6f);
            case JAJANKEN_STRIKE, JAJANKEN_STRIKE_EPIC -> arm(renderer, event, mainSide, Math.max(0f, strike(t, 0f, 1.5f, 4f, 6f)), 0f, 0.95f);
            case KICK -> arm(renderer, event, mainSide, 0f, 0f, 0f); // la jambe ne se voit pas en vue subjective
            case THROW -> arm(renderer, event, mainSide, Math.max(0f, strike(t, 1.5f, 1.5f, 2f, 5f)), 0f, 0.6f);
            case THUNDER_HOLD -> arm(renderer, event, mainSide, Math.min(1f, Math.max(0f, t / 3f)) * (1f - CombatPose.Ease.RECOVER.apply((t - 116f) / 4f)), 0f, 0.6f);
            case CLAWS -> {
                arm(renderer, event, mainSide, Math.max(0f, strike(t, 1f, 1.2f, 1.2f, 4f)), 0f, 0.5f);
                arm(renderer, event, offSide, Math.max(0f, strike(t - 1f, 1f, 1.2f, 1.2f, 4f)), 0f, 0.5f);
            }
            case POUNCE -> {
                float k = CombatPose.Ease.SMOOTH.apply((t - 12f) / 3f) * (1f - CombatPose.Ease.RECOVER.apply((t - 26f) / 8f));
                arm(renderer, event, mainSide, Math.max(0f, k), 0f, 0.6f);
                arm(renderer, event, offSide, Math.max(0f, k), 0f, 0.6f);
            }
            default -> {}
        }
    }

    /**
     * Dessine un bras en vue subjective. {@code thrust} : coup vers l'avant (0 → 1), {@code back} : bras armé en
     * arrière (0 → 1), {@code reach} : distance du coup.
     */
    private static void arm(net.minecraft.client.renderer.ItemInHandRenderer renderer, RenderHandEvent event,
                            HumanoidArm side, float thrust, float back, float reach) {
        PoseStack pose = event.getPoseStack();
        float f = side == HumanoidArm.RIGHT ? 1f : -1f;
        pose.pushPose();
        // coup : le poing part vers le centre de l'écran et vers l'avant
        pose.translate(-f * 0.22f * thrust, 0.12f * thrust, -reach * thrust);
        pose.mulPose(Axis.YP.rotationDegrees(f * 12f * thrust));
        // armement : le bras recule et descend, avec un léger tremblement quand la barre tourne
        float shake = back >= 1f ? Mth.sin((Minecraft.getInstance().player.tickCount + event.getPartialTick()) * 2.2f) * 0.01f : 0f;
        pose.translate(f * 0.1f * back + shake, -0.18f * back, 0.28f * back);
        pose.mulPose(Axis.XP.rotationDegrees(25f * back));
        renderer.renderPlayerArm(pose, event.getMultiBufferSource(), event.getPackedLight(), 0f, 0f, side);
        pose.popPose();
    }
}
