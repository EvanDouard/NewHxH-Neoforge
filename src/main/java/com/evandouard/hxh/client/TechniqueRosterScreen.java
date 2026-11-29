package com.evandouard.hxh.client;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.hatsu.Characters;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.Technique;
import com.evandouard.hxh.hatsu.TechniqueNames;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.network.TechniqueRosterPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Menu des techniques (touche K) : à gauche, les techniques du joueur dans l'ordre où la touche « suivante » les
 * parcourt — choisir l'active, retirer une technique ajoutée ou une copie de Ging, reprendre une copie de la liste
 * noire ; à droite, en créatif, toutes les techniques du jeu avec une recherche, pour en ajouter n'importe laquelle.
 * Le serveur valide chaque action ({@link TechniqueRosterPayload}) ; l'écran se relit à chaque image.
 */
public class TechniqueRosterScreen extends Screen {
    private static final int ROW = 14, TOP = 58, PAD = 10;
    private static final int INK = 0xFF1A1A1A, PAPER = 0xF0F4EEDC, BTN = 0xFF2B2B2B, BTN_HOVER = 0xFF3F76E4;

    private record Hit(int x0, int y0, int x1, int y1, Runnable action) {
        boolean in(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }
    }

    private final List<Hit> hits = new ArrayList<>();
    @Nullable private EditBox search;
    private double scrollMine, scrollAll;
    @Nullable private Technique hovered;

    public TechniqueRosterScreen() {
        super(Component.translatable("screen.hxh.roster.title"));
    }

    private static HunterData data() {
        return Minecraft.getInstance().player.getData(ModAttachments.HUNTER);
    }

    private boolean creative() {
        return minecraft.player != null && minecraft.player.isCreative();
    }

    private int split() {
        return creative() ? width / 2 : width - PAD;
    }

    @Override
    protected void init() {
        if (creative()) {
            search = new EditBox(font, split() + PAD / 2, TOP - 18, width - split() - PAD / 2 - PAD, 14, Component.translatable("screen.hxh.roster.search"));
            search.setHint(Component.translatable("screen.hxh.roster.search").withStyle(ChatFormatting.GRAY));
            search.setResponder(s -> scrollAll = 0);
            addRenderableWidget(search);
        }
    }

    private static void send(String action, String id) {
        PacketDistributor.sendToServer(new TechniqueRosterPayload(action, id));
    }

    /** Petit bouton dessiné à la main ; renvoie sa largeur. */
    private int button(GuiGraphics g, int right, int y, Component label, int mouseX, int mouseY, Runnable action) {
        int w = font.width(label) + 8;
        int x = right - w;
        boolean hover = mouseX >= x && mouseX < right && mouseY >= y && mouseY < y + ROW - 2;
        g.fill(x, y, right, y + ROW - 2, hover ? BTN_HOVER : BTN);
        g.drawString(font, label, x + 4, y + 2, 0xFFFFFFFF, false);
        hits.add(new Hit(x, y, right, y + ROW - 2, action));
        return w + 3;
    }

    private Component name(Technique t) {
        return Component.translatable(t.translationKey());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        hits.clear();
        hovered = null;
        HunterData d = data();
        g.drawCenteredString(font, title.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), width / 2, 6, 0xFFFFFF);

        int left = PAD, right = split() - PAD / 2, bottom = height - 26;
        // ----- mes techniques -----
        g.drawString(font, Component.translatable("screen.hxh.roster.mine").withStyle(ChatFormatting.BOLD), left, TOP - 32, 0xFFFFFFFF, false);
        g.drawString(font, Component.translatable("screen.hxh.roster.mine_order"), left, TOP - 16, 0xFFB0B0B0, false);
        g.fill(left - 2, TOP - 2, right + 2, bottom + 2, PAPER);
        List<String> ids = Hatsu.techniqueIds(d);
        int selected = ids.isEmpty() ? -1 : Math.floorMod(d.selected(), ids.size());
        List<Technique> banned = new ArrayList<>();
        for (String k : d.kitKeys())
            if (k.startsWith(Characters.GING_BAN)) {
                Technique t = Techniques.byCode(Integer.parseInt(k.substring(Characters.GING_BAN.length())));
                if (t != null) banned.add(t);
            }
        int rows = ids.size() + (banned.isEmpty() ? 0 : banned.size() + 2);
        scrollMine = Math.max(0, Math.min(scrollMine, Math.max(0, rows * ROW - (bottom - TOP))));
        g.enableScissor(left - 2, TOP - 2, right + 2, bottom + 2);
        int y = TOP - (int) scrollMine;
        for (int i = 0; i < ids.size(); i++, y += ROW) {
            Technique t = Techniques.get(ids.get(i));
            if (t == null || y < TOP - ROW || y > bottom) continue;
            boolean active = i == selected;
            if (active) g.fill(left, y - 1, right, y + ROW - 2, 0x403F76E4);
            int bx = right - 2;
            String id = t.id();
            if (TechniqueRosterPayload.removable(d, id))
                bx -= button(g, bx, y, Component.translatable("screen.hxh.roster.remove"), mouseX, mouseY, () -> send("remove", id));
            if (!active) bx -= button(g, bx, y, Component.translatable("screen.hxh.roster.select"), mouseX, mouseY, () -> send("select", id));
            Component label = Component.literal(active ? "▶ " : "   ").append(name(t));
            String origin = Characters.gingHasCopy(d, t) ? "screen.hxh.roster.tag_copy"
                    : d.givenTechniques().contains(id) ? "screen.hxh.roster.tag_added" : null;
            g.drawString(font, label, left + 3, y + 2, active ? 0xFF1F4FA8 : INK, false);
            int lw = font.width(label);
            // catégorie (pastille de couleur) puis l'origine si la technique a été ajoutée ou copiée
            Component tagText = origin == null ? t.kind().label()
                    : t.kind().label().copy().append(" · ").append(Component.translatable(origin));
            int tx = left + 9 + lw;
            if (tx + 8 + font.width(tagText) < bx - 4) {
                g.fill(tx, y + 3, tx + 5, y + 8, t.kind().color);
                g.drawString(font, tagText, tx + 8, y + 2, 0xFF8A7F68, false);
            }
            if (mouseX >= left && mouseX < bx && mouseY >= y && mouseY < y + ROW && mouseY >= TOP && mouseY <= bottom) hovered = t;
        }
        if (!banned.isEmpty()) {
            y += ROW;
            if (y > TOP - ROW && y < bottom)
                g.drawString(font, Component.translatable("screen.hxh.roster.banned").withStyle(ChatFormatting.BOLD), left + 3, y + 2, 0xFFA83A3A, false);
            y += ROW;
            for (Technique t : banned) {
                if (y > TOP - ROW && y < bottom) {
                    String id = t.id();
                    button(g, right - 2, y, Component.translatable("screen.hxh.roster.unban"), mouseX, mouseY, () -> send("unban", id));
                    g.drawString(font, name(t), left + 12, y + 2, 0xFF7A6A6A, false);
                }
                y += ROW;
            }
        }
        g.disableScissor();

        // ----- toutes les techniques (créatif) -----
        if (creative() && search != null) {
            int l2 = split() + PAD / 2, r2 = width - PAD;
            g.drawString(font, Component.translatable("screen.hxh.roster.all").withStyle(ChatFormatting.BOLD), l2, TOP - 32, 0xFFFFFFFF, false);
            g.fill(l2 - 2, TOP - 2, r2 + 2, bottom + 2, PAPER);
            String q = TechniqueNames.key(search.getValue());
            List<Technique> all = new ArrayList<>();
            for (Technique t : TechniqueNames.playable()) {
                if (t.isBase() || ids.contains(t.id())) continue;
                if (!q.isEmpty() && !TechniqueNames.key(name(t).getString()).contains(q) && !TechniqueNames.key(t.id()).contains(q)
                        && !TechniqueNames.key(t.kind().label().getString()).contains(q)) continue;
                all.add(t);
            }
            all.sort((a, b) -> name(a).getString().compareToIgnoreCase(name(b).getString()));
            scrollAll = Math.max(0, Math.min(scrollAll, Math.max(0, all.size() * ROW - (bottom - TOP))));
            g.enableScissor(l2 - 2, TOP - 2, r2 + 2, bottom + 2);
            int y2 = TOP - (int) scrollAll;
            for (Technique t : all) {
                if (y2 > TOP - ROW && y2 < bottom) {
                    String id = t.id();
                    int bw = button(g, r2 - 2, y2, Component.translatable("screen.hxh.roster.add"), mouseX, mouseY, () -> send("add", id));
                    g.drawString(font, name(t), l2 + 3, y2 + 2, INK, false);
                    int nx = l2 + 9 + font.width(name(t));
                    if (nx + 8 + font.width(t.kind().label()) < r2 - bw - 4) {
                        g.fill(nx, y2 + 3, nx + 5, y2 + 8, t.kind().color);
                        g.drawString(font, t.kind().label(), nx + 8, y2 + 2, 0xFF8A7F68, false);
                    }
                    if (mouseX >= l2 && mouseX < r2 - bw && mouseY >= y2 && mouseY < y2 + ROW && mouseY >= TOP && mouseY <= bottom) hovered = t;
                }
                y2 += ROW;
            }
            if (all.isEmpty()) g.drawString(font, Component.translatable("screen.hxh.roster.none"), l2 + 3, TOP + 2, 0xFF8A7F68, false);
            g.disableScissor();
        }
        Component hint = Component.translatable(creative() ? "screen.hxh.roster.hint_creative" : "screen.hxh.roster.hint");
        List<FormattedCharSequence> hintLines = font.split(hint, width - 2 * PAD);
        if (!hintLines.isEmpty()) g.drawCenteredString(font, hintLines.get(0), width / 2, height - 17, 0xFFB0B0B0);

        // description de la technique survolée
        if (hovered != null) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(name(hovered).copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
            tip.add(NenBadge.label(hovered).getVisualOrderText());
            tip.add(TechniqueListScreen.kindLine(hovered).getVisualOrderText());
            tip.addAll(font.split(hovered.kind().description().copy().withStyle(ChatFormatting.DARK_GRAY), 220));
            tip.addAll(font.split(Component.translatable(hovered.descriptionKey()), 220));
            g.renderTooltip(font, tip, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Hit h : hits) {
                if (h.in(mouseX, mouseY)) {
                    minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
                    h.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= split()) scrollAll -= scrollY * ROW * 2;
        else scrollMine -= scrollY * ROW * 2;
        scrollAll = Math.max(0, scrollAll);
        scrollMine = Math.max(0, scrollMine);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // la touche du menu le referme (sauf pendant la saisie de la recherche)
        if ((search == null || !search.isFocused()) && NenClient.TECHNIQUES.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
