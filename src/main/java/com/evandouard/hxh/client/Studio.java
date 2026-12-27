package com.evandouard.hxh.client;

import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.fx.NenFx;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Studio (touche F8) : outil de développement pour voir, rejouer et régler les animations et les effets, à la façon
 * d'un logiciel d'animation. Une frise (timeline) porte des « clips » : un effet visuel ou une animation de combat du
 * joueur, chacun avec son instant de départ, sa durée, sa taille, sa position (droite / haut / avant) et sa direction.
 * On lit, met en pause, ralentit, accélère, saute à un instant précis, et on pose des entités-cibles dans la scène.
 * <p>
 * Tout est local au client : le Studio ne change rien au jeu (hors les entités de test posées par commande, étiquetées
 * {@code hxh_studio}). L'horloge est celle du Studio ({@link #t}, en ticks) : les effets et l'animation du joueur en
 * dérivent leur âge, ce qui permet de lire image par image dans les deux sens.
 */
public final class Studio {
    public static final KeyMapping KEY = new KeyMapping("key.hxh.studio", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, "key.categories.hxh");

    /** Un clip de la frise : un effet ou une animation de combat. */
    public static final class Clip {
        public boolean anim;
        public String name = "";
        public int kind = -1, target = -1;
        public CombatAnim animId;
        public float start, duration = 12f, size = 2f;
        /** Décalage dans le repère de l'ancre : droite, haut, avant (blocs). */
        public final float[] off = {0f, 1f, 2.5f};
        /** Direction de l'effet, relative à l'ancre (degrés). */
        public float yaw, pitch;
        public int color;
    }

    /** Une entité-cible posée dans la scène. */
    public static final class Ent {
        public String type = "minecraft:husk";
        /** Position dans le repère de l'ancre : droite, haut, avant (blocs) ; lacet (degrés). */
        public final float[] off = {0f, 0f, 3f};
        public float yaw;
    }

    public static final int[] PALETTE = {NenFx.WHITE, NenFx.GOLD, NenFx.ENHANCER, NenFx.TRANSMUTER, NenFx.EMITTER, NenFx.HEAL, NenFx.DARK};
    public static final String[] ENTITY_TYPES = {"minecraft:husk", "minecraft:zombie", "minecraft:skeleton", "minecraft:armor_stand",
            "minecraft:villager", "minecraft:iron_golem", "minecraft:pig"};
    public static final float[] SPEEDS = {0.05f, 0.1f, 0.25f, 0.5f, 1f, 2f};

    public static final List<Clip> clips = new ArrayList<>();
    public static final List<Ent> ents = new ArrayList<>();
    /** Horloge du Studio (ticks, fractionnaire). */
    public static volatile double t;
    public static boolean playing, loop = true;
    public static float speed = 1f, length = 60f;
    /** Sélection : indice dans la liste des lignes (clips puis entités), -1 = rien. */
    public static int selected = -1;
    private static Vec3 anchor;
    private static float anchorYaw;
    private static long lastNanos;
    private static boolean seeded;

    private Studio() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            while (KEY.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    open();
                    mc.setScreen(new StudioScreen());
                }
            }
        });
    }

    // ---------- Lignes (clips puis entités) ----------

    public static int rowCount() {
        return clips.size() + ents.size();
    }

    public static Clip selectedClip() {
        return selected >= 0 && selected < clips.size() ? clips.get(selected) : null;
    }

    public static Ent selectedEnt() {
        int i = selected - clips.size();
        return selected >= clips.size() && i < ents.size() ? ents.get(i) : null;
    }

    public static void removeSelected() {
        Clip c = selectedClip();
        Ent e = selectedEnt();
        if (c != null) clips.remove(c);
        else if (e != null) ents.remove(e);
        else return;
        selected = -1;
        rebuild();
    }

    public static void duplicateSelected() {
        Clip c = selectedClip();
        if (c == null) return;
        Clip n = new Clip();
        n.anim = c.anim; n.name = c.name; n.kind = c.kind; n.target = c.target; n.animId = c.animId;
        n.start = c.start + c.duration; n.duration = c.duration; n.size = c.size;
        System.arraycopy(c.off, 0, n.off, 0, 3);
        n.yaw = c.yaw; n.pitch = c.pitch; n.color = c.color;
        clips.add(n);
        selected = clips.size() - 1;
        rebuild();
    }

    public static Clip addFx(PoseEditor.FxEntry e) {
        Clip c = new Clip();
        c.name = e.name();
        c.kind = e.kind();
        c.target = e.target();
        c.start = (float) Math.floor(t);
        c.duration = 20f;
        clips.add(c);
        selected = clips.size() - 1;
        rebuild();
        return c;
    }

    public static Clip addAnim(CombatAnim a) {
        Clip c = new Clip();
        c.anim = true;
        c.name = a.name();
        c.animId = a;
        c.start = (float) Math.floor(t);
        c.duration = Math.min(a.duration, 40);
        clips.add(c);
        selected = clips.size() - 1;
        rebuild();
        return c;
    }

    public static Ent addEntity(String type) {
        Ent e = new Ent();
        e.type = type;
        ents.add(e);
        selected = clips.size() + ents.size() - 1;
        return e;
    }

    // ---------- Ancre et reconstruction ----------

    /** Fixe l'ancre (le repère des positions) sur le joueur, là où il se trouve et regarde. */
    public static void anchorHere() {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        anchor = p.position();
        anchorYaw = p.getYRot();
        rebuild();
    }

    private static Vec3 place(float[] off) {
        Vec3 fwd = Vec3.directionFromRotation(0, anchorYaw);
        Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
        return anchor.add(right.scale(off[0])).add(0, off[1], 0).add(fwd.scale(off[2]));
    }

    /** Recrée les effets du Studio à partir des clips (à chaque réglage). */
    public static void rebuild() {
        NenFxClient.studioClear();
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        if (anchor == null) {
            anchor = p.position();
            anchorYaw = p.getYRot();
        }
        for (Clip c : clips) {
            if (c.anim || c.kind < 0) continue;
            Vec3 at = place(c.off);
            Vec3 dir = Vec3.directionFromRotation(c.pitch, anchorYaw + c.yaw);
            int color = PALETTE[Math.floorMod(c.color, PALETTE.length)];
            NenFxClient.studioAdd(new NenFx.Payload(c.kind, p.getId(), c.target, at.x, at.y, at.z, c.size, color,
                    Math.max(1, (int) Math.ceil(c.duration))), dir, c.start);
        }
    }

    /** Pose l'animation du clip actif sur le joueur (ou rend la main au jeu). */
    private static void applyAnim() {
        Clip best = null;
        for (Clip c : clips) {
            if (c.anim && c.animId != null && t >= c.start && t < c.start + c.duration) best = c;
        }
        CombatAnimClient.studioSet(best == null ? null : best.animId, best == null ? 0f : (float) (t - best.start));
    }

    /** Fait avancer l'horloge (appelé à chaque image par l'écran). */
    public static void advance() {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : (now - lastNanos) / 5.0e7; // 1 tick = 50 ms
        lastNanos = now;
        if (dt > 5) dt = 0;
        if (playing) {
            t += dt * speed;
            if (t >= length) {
                if (loop) t -= length;
                else {
                    t = length;
                    playing = false;
                }
            }
        }
        applyAnim();
    }

    /** À l'ouverture : premier contenu d'exemple, puis reconstruction. */
    public static void open() {
        lastNanos = 0;
        anchorHere();
        if (!seeded && clips.isEmpty() && ents.isEmpty()) {
            seeded = true;
            Clip k = addAnim(CombatAnim.KICK);
            k.start = 0;
            for (PoseEditor.FxEntry e : PoseEditor.fxEntries()) {
                if (e.name().equals("IMPACT")) { Clip c = addFx(e); c.start = 6; c.size = 2f; c.off[2] = 2.2f; }
                if (e.name().equals("STRIKE_WAVE")) { Clip c = addFx(e); c.start = 7; c.duration = 24; c.size = 1.9f; c.off[1] = 1.6f; c.off[2] = 0.3f; }
            }
            addEntity("minecraft:husk");
            selected = -1;
            playing = true;
            rebuild();
        }
        rebuild();
    }

    /** À la fermeture : l'animation et les effets du Studio disparaissent, le joueur reprend sa pose. */
    public static void close() {
        CombatAnimClient.studioSet(null, 0f);
        NenFxClient.studioClear();
        playing = false;
    }

    // ---------- Entités de test (commandes ; il faut être opérateur) ----------

    /** Efface les entités de test puis repose celles de la liste. */
    public static void applyEntities() {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        if (anchor == null) anchorHere();
        p.connection.sendCommand("kill @e[tag=hxh_studio]");
        for (Ent e : ents) {
            Vec3 at = place(e.off);
            p.connection.sendCommand(String.format(Locale.ROOT,
                    "summon %s %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"hxh_studio\"],Rotation:[%.1ff,0.0f]}",
                    e.type, at.x, at.y, at.z, anchorYaw + 180f + e.yaw));
        }
    }

    public static void clearEntities() {
        var p = Minecraft.getInstance().player;
        if (p != null) p.connection.sendCommand("kill @e[tag=hxh_studio]");
    }

    // ---------- Export / sauvegarde ----------

    public static String export() {
        StringBuilder sb = new StringBuilder("# HxH Studio\n");
        for (Clip c : clips) {
            sb.append(String.format(Locale.ROOT, "%s;%s;%.2f;%.2f;%.2f;%.2f;%.2f;%.2f;%.1f;%.1f;%d%n", c.anim ? "anim" : "fx", c.name,
                    c.start, c.duration, c.size, c.off[0], c.off[1], c.off[2], c.yaw, c.pitch, c.color));
        }
        for (Ent e : ents) {
            sb.append(String.format(Locale.ROOT, "ent;%s;%.2f;%.2f;%.2f;%.1f%n", e.type, e.off[0], e.off[1], e.off[2], e.yaw));
        }
        return sb.toString();
    }

    private static Path file() {
        return Path.of(Minecraft.getInstance().gameDirectory.getPath()).resolve("hxh_studio.txt");
    }

    public static void save() {
        try {
            Files.writeString(file(), export());
        } catch (Exception ignored) {
            // outil de développement : pas de message d'erreur
        }
    }

    public static void load() {
        try {
            List<String> lines = Files.readAllLines(file());
            clips.clear();
            ents.clear();
            for (String line : lines) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] a = line.split(";");
                if (a[0].equals("ent") && a.length >= 6) {
                    Ent e = new Ent();
                    e.type = a[1];
                    for (int i = 0; i < 3; i++) e.off[i] = Float.parseFloat(a[2 + i]);
                    e.yaw = Float.parseFloat(a[5]);
                    ents.add(e);
                } else if ((a[0].equals("fx") || a[0].equals("anim")) && a.length >= 11) {
                    Clip c = new Clip();
                    c.anim = a[0].equals("anim");
                    c.name = a[1];
                    if (c.anim) c.animId = CombatAnim.valueOf(a[1]);
                    else {
                        PoseEditor.FxEntry found = null;
                        for (PoseEditor.FxEntry e : PoseEditor.fxEntries()) if (e.name().equals(a[1])) found = e;
                        if (found == null) continue;
                        c.kind = found.kind();
                        c.target = found.target();
                    }
                    c.start = Float.parseFloat(a[2]);
                    c.duration = Float.parseFloat(a[3]);
                    c.size = Float.parseFloat(a[4]);
                    for (int i = 0; i < 3; i++) c.off[i] = Float.parseFloat(a[5 + i]);
                    c.yaw = Float.parseFloat(a[8]);
                    c.pitch = Float.parseFloat(a[9]);
                    c.color = Integer.parseInt(a[10]);
                    clips.add(c);
                }
            }
            selected = -1;
            rebuild();
        } catch (Exception ignored) {
            // fichier absent ou abîmé : on garde ce qu'il y avait
        }
    }
}
