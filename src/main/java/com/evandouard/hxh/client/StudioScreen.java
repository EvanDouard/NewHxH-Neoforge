package com.evandouard.hxh.client;

import com.evandouard.hxh.combat.CombatAnim;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Écran du Studio (F8) : bibliothèque à gauche (effets, animations, entités), réglages du clip choisi à droite,
 * frise et commandes de lecture en bas, la scène restant visible au centre.
 * Raccourcis : Espace lecture/pause · Début recommence · ←/→ image précédente/suivante (Maj : 5) · Suppr retire la
 * sélection · H masque l'interface (la scène seule).
 */
public class StudioScreen extends Screen {
    private static final int LIB_W = 150, PROP_W = 150, ROW_H = 11, TRACK_H = 9, TL_H = 104;
    private static final int TAB_FX = 0, TAB_ANIM = 1, TAB_ENT = 2;
    private static int tab = TAB_FX;
    private static int libScroll, trackScroll;
    private boolean hideUi, dragSeek;
    private Studio.Clip dragClip;
    private float dragGrab;

    private record Row(String label, Supplier<String> value, BiConsumer<Integer, Boolean> adjust) {}

    public StudioScreen() {
        super(Component.translatable("screen.hxh.studio.title"));
    }

    private static Component tr(String k) {
        return Component.translatable("screen.hxh.studio." + k);
    }

    // ---------- Géométrie ----------

    private int tlTop() {
        return height - TL_H;
    }

    private int trackX0() {
        return 66;
    }

    private int trackX1() {
        return width - 8;
    }

    private double ppt() {
        return (trackX1() - trackX0()) / (double) Studio.length;
    }

    private int tracksTop() {
        return tlTop() + 46;
    }

    private int visibleTracks() {
        return Math.max(1, (height - 4 - tracksTop()) / TRACK_H);
    }

    private int listTop() {
        return 40;
    }

    private int listRows() {
        return Math.max(3, (tlTop() - 8 - listTop()) / ROW_H);
    }

    // ---------- Contenu de la bibliothèque ----------

    private List<String> libNames() {
        List<String> l = new ArrayList<>();
        if (tab == TAB_FX) for (PoseEditor.FxEntry e : PoseEditor.fxEntries()) l.add(e.name());
        else if (tab == TAB_ANIM) for (CombatAnim a : CombatAnim.values()) { if (a != CombatAnim.STOP) l.add(a.name()); }
        else for (String s : Studio.ENTITY_TYPES) l.add(s.replace("minecraft:", ""));
        return l;
    }

    private void libClick(int index) {
        if (tab == TAB_FX) Studio.addFx(PoseEditor.fxEntries().get(index));
        else if (tab == TAB_ANIM) {
            int n = 0;
            for (CombatAnim a : CombatAnim.values()) {
                if (a == CombatAnim.STOP) continue;
                if (n++ == index) { Studio.addAnim(a); break; }
            }
        } else Studio.addEntity(Studio.ENTITY_TYPES[index]);
        rebuildWidgets();
    }

    // ---------- Réglages ----------

    private Row num(String key, Supplier<Float> get, java.util.function.Consumer<Float> set, float fine, float coarse, float min, float max, boolean rebuild) {
        return new Row(key, () -> String.format(Locale.ROOT, "%.2f", get.get()), (dir, big) -> {
            float v = get.get() + dir * (big ? coarse : fine);
            set.accept(Math.max(min, Math.min(max, Math.round(v * 100f) / 100f)));
            if (rebuild) Studio.rebuild();
        });
    }

    private List<Row> rows() {
        List<Row> r = new ArrayList<>();
        Studio.Clip c = Studio.selectedClip();
        Studio.Ent e = Studio.selectedEnt();
        if (c != null) {
            r.add(num("start", () -> c.start, v -> c.start = v, 1f, 5f, 0f, 600f, true));
            r.add(num("duration", () -> c.duration, v -> c.duration = v, 1f, 5f, 1f, 600f, true));
            if (!c.anim) {
                r.add(num("size", () -> c.size, v -> c.size = v, 0.1f, 0.5f, 0.2f, 30f, true));
                r.add(num("right", () -> c.off[0], v -> c.off[0] = v, 0.1f, 0.5f, -40f, 40f, true));
                r.add(num("up", () -> c.off[1], v -> c.off[1] = v, 0.1f, 0.5f, -10f, 40f, true));
                r.add(num("forward", () -> c.off[2], v -> c.off[2] = v, 0.1f, 0.5f, -40f, 60f, true));
                r.add(num("yaw", () -> c.yaw, v -> c.yaw = v, 5f, 45f, -360f, 360f, true));
                r.add(num("pitch", () -> c.pitch, v -> c.pitch = v, 5f, 45f, -90f, 90f, true));
                r.add(new Row("color", () -> "#" + Integer.toHexString(Studio.PALETTE[Math.floorMod(c.color, Studio.PALETTE.length)] & 0xFFFFFF),
                        (dir, big) -> { c.color += dir; Studio.rebuild(); }));
            }
        } else if (e != null) {
            r.add(new Row("type", () -> e.type.replace("minecraft:", ""), (dir, big) -> {
                int i = 0;
                for (int k = 0; k < Studio.ENTITY_TYPES.length; k++) if (Studio.ENTITY_TYPES[k].equals(e.type)) i = k;
                e.type = Studio.ENTITY_TYPES[Math.floorMod(i + dir, Studio.ENTITY_TYPES.length)];
            }));
            r.add(num("right", () -> e.off[0], v -> e.off[0] = v, 0.25f, 1f, -40f, 40f, false));
            r.add(num("up", () -> e.off[1], v -> e.off[1] = v, 0.25f, 1f, -10f, 40f, false));
            r.add(num("forward", () -> e.off[2], v -> e.off[2] = v, 0.25f, 1f, -40f, 60f, false));
            r.add(num("yaw", () -> e.yaw, v -> e.yaw = v, 5f, 45f, -360f, 360f, false));
        }
        return r;
    }

    private static int rowY(int i) {
        return 62 + i * 15;
    }

    // ---------- Widgets ----------

    @Override
    protected void init() {
        // bibliothèque : onglets
        String[] tabs = {"fx", "anim", "ent"};
        for (int i = 0; i < 3; i++) {
            final int t = i;
            Button b = Button.builder(tr("tab." + tabs[i]), x -> {
                tab = t;
                libScroll = 0;
                rebuildWidgets();
            }).bounds(4 + i * 50, 22, 48, 14).build();
            b.active = i != tab;
            addRenderableWidget(b);
        }
        // réglages du clip ou de l'entité choisi(e)
        int px = width - PROP_W + 2;
        List<Row> rows = rows();
        for (int i = 0; i < rows.size(); i++) {
            final Row row = rows.get(i);
            int y = rowY(i);
            addRenderableWidget(Button.builder(Component.literal("«"), b -> row.adjust().accept(-1, true)).bounds(px + 40, y, 14, 13).build());
            addRenderableWidget(Button.builder(Component.literal("‹"), b -> row.adjust().accept(-1, false)).bounds(px + 55, y, 12, 13).build());
            addRenderableWidget(Button.builder(Component.literal("›"), b -> row.adjust().accept(1, false)).bounds(px + 112, y, 12, 13).build());
            addRenderableWidget(Button.builder(Component.literal("»"), b -> row.adjust().accept(1, true)).bounds(px + 125, y, 14, 13).build());
        }
        int by = rowY(rows.size()) + 4;
        if (Studio.selectedClip() != null) {
            addRenderableWidget(Button.builder(tr("duplicate"), b -> { Studio.duplicateSelected(); rebuildWidgets(); }).bounds(px, by, 68, 14).build());
            addRenderableWidget(Button.builder(tr("delete"), b -> { Studio.removeSelected(); rebuildWidgets(); }).bounds(px + 71, by, 68, 14).build());
        } else if (Studio.selectedEnt() != null) {
            addRenderableWidget(Button.builder(tr("place"), b -> Studio.applyEntities()).bounds(px, by, 68, 14).build());
            addRenderableWidget(Button.builder(tr("delete"), b -> { Studio.removeSelected(); rebuildWidgets(); }).bounds(px + 71, by, 68, 14).build());
        }
        // transport
        int y0 = tlTop() + 3;
        int x = 4;
        x = btn("⏮", 18, x, y0, b -> { Studio.t = 0; });
        x = btn(Studio.playing ? "⏸" : "▶", 18, x, y0, b -> { Studio.playing = !Studio.playing; rebuildWidgets(); });
        x = btn("■", 18, x, y0, b -> { Studio.playing = false; Studio.t = 0; rebuildWidgets(); });
        x = btn(Studio.loop ? "⟲ ✓" : "⟲", 28, x, y0, b -> { Studio.loop = !Studio.loop; rebuildWidgets(); });
        x += 6;
        x = btn("−", 14, x, y0, b -> { Studio.speed = speed(-1); });
        x += 44;
        x = btn("+", 14, x, y0, b -> { Studio.speed = speed(1); });
        x += 80;
        x = btn("−", 14, x, y0, b -> { Studio.length = Math.max(10f, Studio.length - 10f); Studio.t = Math.min(Studio.t, Studio.length); });
        x += 30;
        btn("+", 14, x, y0, b -> Studio.length = Math.min(600f, Studio.length + 10f));
        // actions
        int y1 = y0 + 18;
        x = 4;
        x = btn(tr("anchor").getString(), 46, x, y1, b -> Studio.anchorHere());
        x = btn(tr("spawn").getString(), 46, x, y1, b -> Studio.applyEntities());
        x = btn(tr("clear").getString(), 46, x, y1, b -> Studio.clearEntities());
        x = btn(tr("cast").getString(), 46, x, y1, b -> {
            if (minecraft.player != null) minecraft.player.connection.sendCommand("hunter hatsu cast");
        });
        x = btn(tr("camera").getString(), 46, x, y1, b -> {
            CameraType c = minecraft.options.getCameraType();
            minecraft.options.setCameraType(c == CameraType.THIRD_PERSON_FRONT ? CameraType.THIRD_PERSON_BACK
                    : c == CameraType.THIRD_PERSON_BACK ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT);
        });
        x = btn(tr("save").getString(), 36, x, y1, b -> Studio.save());
        x = btn(tr("load").getString(), 36, x, y1, b -> { Studio.load(); rebuildWidgets(); });
        x = btn(tr("copy").getString(), 40, x, y1, b -> minecraft.keyboardHandler.setClipboard(Studio.export()));
        x = btn(tr("hide").getString(), 36, x, y1, b -> hideUi = true);
        btn(tr("close").getString(), 40, x, y1, b -> onClose());
    }

    private int btn(String label, int w0, int x, int y, Button.OnPress press) {
        int w = Math.max(w0, font.width(label) + 8);
        addRenderableWidget(Button.builder(Component.literal(label), press).bounds(x, y, w, 14).build());
        return x + w + 2;
    }

    private static float speed(int dir) {
        int i = 0;
        for (int k = 0; k < Studio.SPEEDS.length; k++) if (Math.abs(Studio.SPEEDS[k] - Studio.speed) < 1e-4f) i = k;
        return Studio.SPEEDS[Math.max(0, Math.min(Studio.SPEEDS.length - 1, i + dir))];
    }

    // ---------- Cycle de vie ----------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // ni flou ni voile : la scène doit rester bien visible
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        Studio.close();
        super.removed();
    }

    @Override
    public void onClose() {
        Studio.close();
        super.onClose();
    }

    // ---------- Rendu ----------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        Studio.advance();
        if (hideUi) {
            g.drawString(font, tr("hidden_hint"), 4, 4, 0xB0FFFFFF, true);
            g.drawString(font, String.format(Locale.ROOT, "t = %.1f / %.0f", Studio.t, Studio.length), 4, 16, 0xFFE060, true);
            return;
        }
        // bibliothèque
        g.fill(0, 0, LIB_W + 8, tlTop() - 2, 0xA0000000);
        g.drawString(font, title, 6, 8, 0xFFFFFF, true);
        List<String> names = libNames();
        int rows = listRows();
        libScroll = Math.max(0, Math.min(libScroll, Math.max(0, names.size() - rows)));
        for (int i = 0; i < rows && libScroll + i < names.size(); i++) {
            int y = listTop() + i * ROW_H;
            boolean hover = mouseX >= 4 && mouseX < LIB_W + 4 && mouseY >= y && mouseY < y + ROW_H;
            if (hover) g.fill(4, y, LIB_W + 4, y + ROW_H, 0x60FFFFFF);
            g.drawString(font, names.get(libScroll + i), 8, y + 2, hover ? 0xFFE060 : 0xE0E0E0, false);
        }
        g.drawString(font, tr("lib_hint"), 6, listTop() + rows * ROW_H + 1, 0x909090, false);
        // réglages
        g.fill(width - PROP_W - 2, 0, width, tlTop() - 2, 0xA0000000);
        int px = width - PROP_W + 2;
        Studio.Clip c = Studio.selectedClip();
        Studio.Ent e = Studio.selectedEnt();
        g.drawString(font, c != null ? tr(c.anim ? "props_anim" : "props_fx") : e != null ? tr("props_ent") : tr("props_none"), px, 8, 0xFFFFFF, true);
        if (c != null) g.drawString(font, c.name, px, 22, 0xFFE060, false);
        if (e != null) g.drawString(font, e.type.replace("minecraft:", ""), px, 22, 0xFFE060, false);
        List<Row> rs = rows();
        for (int i = 0; i < rs.size(); i++) {
            int y = rowY(i);
            g.drawString(font, tr("row." + rs.get(i).label()), px, y + 3, 0xE0E0E0, false);
            g.drawCenteredString(font, rs.get(i).value().get(), px + 90, y + 3, 0xFFE060);
        }
        // frise
        int top = tlTop();
        g.fill(0, top - 2, width, height, 0xC0000000);
        int y0 = top + 3;
        g.drawString(font, String.format(Locale.ROOT, "×%.2f", Studio.speed), 4 + 18 * 3 + 30 + 6 + 16 + 4, y0 + 3, 0xFFE060, false);
        g.drawString(font, String.format(Locale.ROOT, "t %.1f / %.0f", Studio.t, Studio.length), 4 + 18 * 3 + 30 + 6 + 16 + 44 + 16 + 6, y0 + 3, 0xFFFFFF, false);
        drawTimeline(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partial);
    }

    private void drawTimeline(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = trackX0(), x1 = trackX1();
        int ruler = tlTop() + 36;
        double ppt = ppt();
        g.fill(x0, ruler, x1, ruler + 8, 0xFF202028);
        int step = ppt * 5 >= 12 ? 5 : 10;
        for (int tk = 0; tk <= Studio.length; tk += step) {
            int xx = x0 + (int) (tk * ppt);
            g.fill(xx, ruler + (tk % 10 == 0 ? 3 : 5), xx + 1, ruler + 8, 0xFFA0A0B0);
            if (tk % 10 == 0) g.drawString(font, Integer.toString(tk), xx + 2, ruler, 0xFF8890A0, false);
        }
        int rows = Studio.rowCount();
        trackScroll = Math.max(0, Math.min(trackScroll, Math.max(0, rows - visibleTracks())));
        for (int i = 0; i < visibleTracks() && trackScroll + i < rows; i++) {
            int idx = trackScroll + i;
            int y = tracksTop() + i * TRACK_H;
            boolean sel = idx == Studio.selected;
            g.fill(x0, y, x1, y + TRACK_H - 1, sel ? 0xFF2A2A38 : 0xFF181820);
            if (idx < Studio.clips.size()) {
                Studio.Clip c = Studio.clips.get(idx);
                g.drawString(font, font.plainSubstrByWidth(c.name, x0 - 8), 4, y + 1, sel ? 0xFFFFFF : 0xB0B0B0, false);
                int bx = x0 + (int) (c.start * ppt);
                int bw = Math.max(3, (int) (c.duration * ppt));
                g.fill(bx, y + 1, Math.min(x1, bx + bw), y + TRACK_H - 2, c.anim ? 0xFF4FA3E0 : 0xFFE0A030);
                if (sel) g.renderOutline(bx, y, Math.min(x1, bx + bw) - bx, TRACK_H - 1, 0xFFFFFFFF);
            } else {
                Studio.Ent e = Studio.ents.get(idx - Studio.clips.size());
                g.drawString(font, font.plainSubstrByWidth(e.type.replace("minecraft:", ""), x0 - 8), 4, y + 1, sel ? 0xFFFFFF : 0x80C080, false);
                g.fill(x0, y + 3, x1, y + 5, 0xFF3A6A3A);
            }
        }
        int hx = x0 + (int) (Studio.t * ppt);
        g.fill(hx, ruler, hx + 1, height - 3, 0xFFFF4040);
        g.fill(hx - 2, ruler, hx + 3, ruler + 2, 0xFFFF4040);
    }

    // ---------- Souris et clavier ----------

    private int trackRowAt(double my) {
        int i = (int) ((my - tracksTop()) / TRACK_H);
        if (my < tracksTop() || i < 0 || i >= visibleTracks()) return -1;
        int idx = trackScroll + i;
        return idx < Studio.rowCount() ? idx : -2;
    }

    private void seek(double mx) {
        Studio.t = Math.max(0, Math.min(Studio.length, (mx - trackX0()) / ppt()));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (hideUi) return false;
        if (super.mouseClicked(mx, my, button)) return true;
        // bibliothèque
        if (mx >= 4 && mx < LIB_W + 4 && my >= listTop() && my < listTop() + listRows() * ROW_H) {
            int i = libScroll + (int) ((my - listTop()) / ROW_H);
            if (i < libNames().size()) {
                libClick(i);
                return true;
            }
        }
        // frise
        int ruler = tlTop() + 36;
        if (mx >= trackX0() - 2 && mx <= trackX1() + 2 && my >= ruler - 2 && my < ruler + 9) {
            dragSeek = true;
            seek(mx);
            return true;
        }
        int row = trackRowAt(my);
        if (row != -1 && mx >= 0 && mx <= trackX1()) {
            if (row >= 0) {
                Studio.selected = row;
                if (row < Studio.clips.size() && mx >= trackX0()) {
                    dragClip = Studio.clips.get(row);
                    dragGrab = (float) ((mx - trackX0()) / ppt() - dragClip.start);
                }
            } else Studio.selected = -1;
            rebuildWidgets();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragSeek) {
            seek(mx);
            return true;
        }
        if (dragClip != null) {
            dragClip.start = Math.max(0, Math.round((float) ((mx - trackX0()) / ppt()) - dragGrab));
            Studio.rebuild();
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        boolean was = dragSeek || dragClip != null;
        dragSeek = false;
        if (dragClip != null) rebuildWidgets();
        dragClip = null;
        return was || super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (hideUi) return false;
        int d = sy > 0 ? -1 : 1;
        if (my >= tlTop()) trackScroll += d;
        else if (mx < LIB_W + 8) libScroll += d * 3;
        else return super.mouseScrolled(mx, my, sx, sy);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean shift = (mods & GLFW.GLFW_MOD_SHIFT) != 0;
        switch (key) {
            case GLFW.GLFW_KEY_SPACE -> {
                Studio.playing = !Studio.playing;
                rebuildWidgets();
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> {
                Studio.t = 0;
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                Studio.playing = false;
                Studio.t = Math.min(Studio.length, Studio.t + (shift ? 5 : 1));
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                Studio.playing = false;
                Studio.t = Math.max(0, Studio.t - (shift ? 5 : 1));
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                Studio.removeSelected();
                rebuildWidgets();
                return true;
            }
            case GLFW.GLFW_KEY_H -> {
                hideUi = !hideUi;
                return true;
            }
            default -> {
                return super.keyPressed(key, scan, mods);
            }
        }
    }
}
