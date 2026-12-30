package com.evandouard.hxh.client;

import com.evandouard.hxh.item.KiteWeaponItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.KeyMapping;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import com.evandouard.hxh.fx.NenFx;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Outil de réglage des poses (touche {@code ]}) : décale en direct la rotation et la position de la tête, du buste, des bras,
 * des jambes et de l'arme de Crazy Slots tenue, puis exporte les valeurs (presse-papiers + fichier {@code hxh_pose_export.txt})
 * pour qu'on les intègre au code. Les valeurs s'AJOUTENT à la pose du code ; elles ne touchent que le joueur local.
 * Cet outil n'écrit rien dans le monde : c'est un outil de développement, pas une fonction de jeu.
 */
public final class PoseEditor {
    public static final KeyMapping KEY = new KeyMapping("key.hxh.pose_editor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "key.categories.hxh");

    /** Onglets : 0-5 = parties du corps (tête, buste, bras D/G, jambes D/G), 6 = arme 3e personne, 7 = arme 1re personne, 8 = effets (FX), 9 = lame des Ciseaux (position et orientation par rapport à la main). */
    public static final String[] TABS = {"head", "body", "rarm", "larm", "rleg", "lleg", "item3", "item1", "fx", "blade"};
    /** Par onglet : rotation X, Y, Z (degrés) puis position X, Y, Z (pixels du modèle ; blocs pour l'arme). */
    public static final float[][] V = new float[TABS.length][6];
    /** Dernière rotation ABSOLUE (degrés) de chaque partie du corps après application, pour l'export. */
    private static final float[][] LAST = new float[6][3];

    // ---------- Effets (onglet FX) ----------

    /** Un effet lançable : sorte (ordinal de {@link NenFx.Kind}), numéro d'image pour les SPRITE (sinon -1) et nom affiché. */
    public record FxEntry(int kind, int target, String name) {}

    private static List<FxEntry> fxEntries;
    public static int fxIndex = 0;
    public static float fxSize = 2f;

    public static List<FxEntry> fxEntries() {
        if (fxEntries == null) {
            fxEntries = new ArrayList<>();
            for (NenFx.Kind k : NenFx.Kind.values()) {
                if (k == NenFx.Kind.CLEAR || k == NenFx.Kind.IMPACT_FRAME) continue;
                if (k == NenFx.Kind.SPRITE) {
                    for (NenFx.Sprite sp : NenFx.Sprite.values()) fxEntries.add(new FxEntry(k.ordinal(), sp.ordinal(), "SPRITE:" + sp.name()));
                } else {
                    fxEntries.add(new FxEntry(k.ordinal(), -1, k.name()));
                }
            }
        }
        return fxEntries;
    }

    // ---------- Choix par personnage / technique (onglet FX) ----------
    public static int kitIndex = 0;
    public static int techIndex = 0;

    public static com.evandouard.hxh.hatsu.HatsuKit kit() {
        var all = com.evandouard.hxh.hatsu.HatsuKits.all();
        kitIndex = Math.floorMod(kitIndex, all.size());
        return all.get(kitIndex);
    }

    public static String technique() {
        var l = kit().techniques();
        if (l.isEmpty()) return "";
        techIndex = Math.floorMod(techIndex, l.size());
        return l.get(techIndex);
    }

    /** Sélectionne dans la liste des effets celui qui porte ce nom. */
    public static void selectFx(String kindName) {
        List<FxEntry> l = fxEntries();
        for (int i = 0; i < l.size(); i++) if (l.get(i).name().equals(kindName)) fxIndex = i;
    }

    /** Réglage de la lame des Ciseaux pour le joueur local (sinon null). */
    public static float[] bladeAdjust(int sourceId) {
        var p = Minecraft.getInstance().player;
        return p != null && p.getId() == sourceId ? V[9] : null;
    }

    public static FxEntry fxCurrent() {
        List<FxEntry> l = fxEntries();
        fxIndex = Math.floorMod(fxIndex, l.size());
        return l.get(fxIndex);
    }

    /** Lance l'effet choisi (côté client seulement) à 3,5 blocs devant le joueur, rattaché à lui. */
    public static void spawnFx() {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        FxEntry e = fxCurrent();
        Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(3.5)).add(0, 1.0, 0);
        NenFxClient.preview(new NenFx.Payload(e.kind(), p.getId(), e.target(), at.x, at.y, at.z, fxSize, NenFx.ENHANCER, 120));
    }

    public static void clearFx() {
        var p = Minecraft.getInstance().player;
        if (p != null) NenFxClient.clearFrom(p.getId());
    }

    /** Vrai si cet effet (par son entité source) subit le réglage de l'onglet FX. */
    public static boolean fxApplies(int sourceId) {
        var p = Minecraft.getInstance().player;
        if (p == null || p.getId() != sourceId) return false;
        for (float f : V[8]) if (f != 0f) return true;
        return false;
    }

    /**
     * Déplace puis fait pivoter tout ce qui se dessine ensuite : décalage dans le repère du joueur (x droite, y haut, z avant),
     * rotation autour du centre de son corps (X = tangage, Y = lacet, Z = roulis, dans ce même repère).
     */
    public static void applyFx(PoseStack pose, Vec3 cam, float pt) {
        var p = Minecraft.getInstance().player;
        float[] v = V[8];
        Quaternionf pq = new Quaternionf().rotateY(-Mth.rotLerp(pt, p.yRotO, p.getYRot()) * Mth.DEG_TO_RAD);
        Vector3f d = pq.transform(new Vector3f(-v[3], v[4], v[5]));
        Vec3 c = p.getPosition(pt).add(0, 0.9, 0).subtract(cam);
        pose.translate(d.x, d.y, d.z);
        pose.translate(c.x, c.y, c.z);
        pose.mulPose(pq);
        pose.mulPose(new Quaternionf().rotateX(v[0] * Mth.DEG_TO_RAD).rotateY(v[1] * Mth.DEG_TO_RAD).rotateZ(v[2] * Mth.DEG_TO_RAD));
        pose.mulPose(new Quaternionf(pq).conjugate());
        pose.translate(-c.x, -c.y, -c.z);
    }

    private PoseEditor() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            while (KEY.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new PoseEditorScreen());
            }
        });
    }

    public static boolean active() {
        for (float[] row : V) for (float f : row) if (f != 0f) return true;
        return false;
    }

    public static void reset(int tab) {
        java.util.Arrays.fill(V[tab], 0f);
    }

    public static void resetAll() {
        for (int i = 0; i < V.length; i++) reset(i);
    }

    /** Arme tenue (index 0-9) ou -1. */
    public static int heldIndex() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getMainHandItem().getItem() instanceof KiteWeaponItem w ? w.index() : -1;
    }

    /** Pour chaque partie : réglage appliqué à l'image précédente et valeurs obtenues après, pour pouvoir le retirer proprement. */
    private static final float[][] PREV_DELTA = new float[6][6];
    private static final float[][] PREV_AFTER = new float[6][6];

    private static float get(ModelPart p, int k) {
        return switch (k) {
            case 0 -> p.xRot;
            case 1 -> p.yRot;
            case 2 -> p.zRot;
            case 3 -> p.x;
            case 4 -> p.y;
            default -> p.z;
        };
    }

    private static void set(ModelPart p, int k, float v) {
        switch (k) {
            case 0 -> p.xRot = v;
            case 1 -> p.yRot = v;
            case 2 -> p.zRot = v;
            case 3 -> p.x = v;
            case 4 -> p.y = v;
            default -> p.z = v;
        }
    }

    /**
     * Appelé à la fin de {@code HumanoidModel.setupAnim} : décale les parties du corps du joueur local. Minecraft ne remet pas
     * toutes les valeurs à zéro à chaque image (position X/Z de la tête, roulis…) : on retire d'abord notre réglage de l'image
     * précédente si la valeur n'a pas été réécrite, sinon il s'ajouterait en boucle.
     */
    public static void applyToModel(HumanoidModel<?> m, LivingEntity entity) {
        if (entity != Minecraft.getInstance().player) return;
        ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            float[] v = V[i];
            ModelPart p = parts[i];
            for (int k = 0; k < 6; k++) {
                float cur = get(p, k);
                float base = cur == PREV_AFTER[i][k] ? cur - PREV_DELTA[i][k] : cur;
                float delta = k < 3 ? v[k] * Mth.DEG_TO_RAD : v[k];
                float after = base + delta;
                set(p, k, after);
                PREV_DELTA[i][k] = delta;
                PREV_AFTER[i][k] = after;
            }
            LAST[i][0] = p.xRot * Mth.RAD_TO_DEG;
            LAST[i][1] = p.yRot * Mth.RAD_TO_DEG;
            LAST[i][2] = p.zRot * Mth.RAD_TO_DEG;
        }
        m.hat.copyFrom(m.head);
    }

    private static String f(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    /** Texte exporté : décalages réglés + rotations absolues des parties du corps à cet instant. */
    public static String export() {
        StringBuilder s = new StringBuilder("# Pose HxH — réglages (rotations en degrés, positions en pixels du modèle ; arme : en blocs)\n");
        int idx = heldIndex();
        s.append("arme tenue : ").append(idx < 0 ? "aucune" : "n°" + (idx + 1)).append("\n");
        s.append("# DELTAS à ajouter à la pose actuelle du code ; « absolu » = rotation finale de la partie (convention Minecraft, comme rArm(x,y,z) en radians)\n");
        String[] names = {"tête", "buste", "bras droit", "bras gauche", "jambe droite", "jambe gauche", "arme 3e personne (repère main : x extérieur, y avant, z épaule)", "arme 1re personne", "effets FX (repère joueur : x droite, y haut, z avant ; rotation autour du centre du corps ; effets lancés par toi seulement)", "lame des Ciseaux (repère de la vue : x droite, y haut, z avant ; position en blocs, rotation = tangage X / lacet Y)"};
        for (int i = 0; i < TABS.length; i++) {
            float[] v = V[i];
            boolean zero = true;
            for (float x : v) if (x != 0f) zero = false;
            if (zero) continue;
            s.append(names[i]).append(" : rot(").append(f(v[0])).append(", ").append(f(v[1])).append(", ").append(f(v[2]))
                    .append(") pos(").append(f(v[3])).append(", ").append(f(v[4])).append(", ").append(f(v[5])).append(")");
            if (i < 6) s.append("  absolu(").append(f(LAST[i][0])).append(", ").append(f(LAST[i][1])).append(", ").append(f(LAST[i][2])).append(")");
            s.append("\n");
        }
        FxEntry fx = fxCurrent();
        s.append("effet FX sélectionné : ").append(fx.name()).append(" (taille ").append(f(fxSize)).append(")\n");
        if (!active()) s.append("(aucun réglage)\n");
        return s.toString();
    }
}
