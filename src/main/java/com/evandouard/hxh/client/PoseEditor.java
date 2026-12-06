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

import java.util.Locale;

/**
 * Outil de réglage des poses (touche {@code ]}) : décale en direct la rotation et la position de la tête, du buste, des bras,
 * des jambes et de l'arme de Crazy Slots tenue, puis exporte les valeurs (presse-papiers + fichier {@code hxh_pose_export.txt})
 * pour qu'on les intègre au code. Les valeurs s'AJOUTENT à la pose du code ; elles ne touchent que le joueur local.
 * Cet outil n'écrit rien dans le monde : c'est un outil de développement, pas une fonction de jeu.
 */
public final class PoseEditor {
    public static final KeyMapping KEY = new KeyMapping("key.hxh.pose_editor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, "key.categories.hxh");

    /** Onglets : 0-5 = parties du corps (têtes, buste, bras D/G, jambes D/G), 6 = arme 3e personne, 7 = arme 1re personne. */
    public static final String[] TABS = {"head", "body", "rarm", "larm", "rleg", "lleg", "item3", "item1"};
    /** Par onglet : rotation X, Y, Z (degrés) puis position X, Y, Z (pixels du modèle ; blocs pour l'arme). */
    public static final float[][] V = new float[TABS.length][6];
    /** Dernière rotation ABSOLUE (degrés) de chaque partie du corps après application, pour l'export. */
    private static final float[][] LAST = new float[6][3];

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

    /** Appelé à la fin de {@code HumanoidModel.setupAnim} : décale les parties du corps du joueur local. */
    public static void applyToModel(HumanoidModel<?> m, LivingEntity entity) {
        if (entity != Minecraft.getInstance().player) return;
        ModelPart[] parts = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        for (int i = 0; i < parts.length; i++) {
            float[] v = V[i];
            ModelPart p = parts[i];
            p.xRot += v[0] * Mth.DEG_TO_RAD;
            p.yRot += v[1] * Mth.DEG_TO_RAD;
            p.zRot += v[2] * Mth.DEG_TO_RAD;
            p.x += v[3];
            p.y += v[4];
            p.z += v[5];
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
        String[] names = {"tête", "buste", "bras droit", "bras gauche", "jambe droite", "jambe gauche", "arme 3e personne (repère main : x extérieur, y avant, z épaule)", "arme 1re personne"};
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
        if (!active()) s.append("(aucun réglage)\n");
        return s.toString();
    }
}
