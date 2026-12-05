package com.evandouard.hxh.client;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Affiche « Niv. X » au-dessus des entités qui ont des données Hunter (mobs à Nen, autres joueurs).
 * Le niveau est la moyenne des stats ; la couleur dit si l'entité est plus faible ou plus forte que toi.
 * Visible seulement quand le joueur a le Gyo actif.
 */
public final class LevelTagRenderer {
    private static final double MAX_DISTANCE = 32;

    private LevelTagRenderer() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Post.class, LevelTagRenderer::onRender);
    }

    /** Vert : bien plus faible · jaune : à ta portée · orange : plus fort · rouge : dangereux. */
    public static int colorFor(int theirLevel, int myLevel) {
        int diff = theirLevel - myLevel;
        if (diff <= -5) return 0xFF55FF55;
        if (diff <= 5) return 0xFFFFFF55;
        if (diff <= 15) return 0xFFFFAA00;
        return 0xFFFF5555;
    }

    private static void onRender(RenderLivingEvent.Post<?, ?> event) {
        render(event.getEntity(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
    }

    /**
     * Dessine l'étiquette (niveau, vie/armure, durées). Appelé par l'évènement de rendu des entités vanilla, et à la main
     * par le rendu GeckoLib des personnages (Gon, Killua…) qui ne publie pas cet évènement.
     */
    public static void render(LivingEntity entity, PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || entity == mc.player || entity.isInvisible() || mc.options.hideGui) return;
        // Dans l'En : tout ce qui vit est senti, avec son nom et son niveau ; sinon le niveau se lit avec le Gyo
        boolean en = SensesClient.inLocalEn(entity);
        if (!en && !SensesClient.localGyo()) return;
        HunterData data = entity.hasData(ModAttachments.HUNTER) ? entity.getData(ModAttachments.HUNTER) : null;
        boolean gyoHealth = SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_HEALTH;
        // Sans Nen ni niveau, rien à lire au Gyo… sauf sa vie et son armure à partir du Gyo 40
        boolean noLevel = !en && (data == null || !(entity instanceof Player) && !data.nenUnlocked() && data.hunterLevel() == 0);
        if (noLevel && !gyoHealth && SensesClient.localGyoLevel() < com.evandouard.hxh.nen.NenSenses.GYO_SEE_DURATIONS) return;
        if (entity.distanceToSqr(mc.player) > MAX_DISTANCE * MAX_DISTANCE) return;

        int level = data == null ? 0 : data.hunterLevel();
        int mine = mc.player.getData(ModAttachments.HUNTER).hunterLevel();
        Component text = en
                ? Component.translatable("hud.hxh.en_tag", entity.getDisplayName(), level)
                : Component.translatable("hud.hxh.level_tag", level);
        // Gyo 35 : le type de Nen de l'adversaire à côté de son niveau
        if (data != null && data.nenUnlocked() && data.nenType() != null
                && SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_TYPE) {
            text = text.copy().append(" · ").append(Component.translatable(data.nenType().translationKey()));
        }

        // Gyo ou En de haut niveau : vie et armure de la cible
        boolean seeHealth = (en && SensesClient.localEnLevel() >= com.evandouard.hxh.nen.NenSenses.EN_SEE_HEALTH)
                || SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_HEALTH;
        Component health = seeHealth ? Component.translatable("hud.hxh.health_tag",
                (int) Math.ceil(entity.getHealth()), (int) Math.ceil(Math.max(entity.getHealth(), entity.getMaxHealth())), entity.getArmorValue()) : null;

        // Gyo très avancé : les deux effets actifs les plus longs, avec leur temps restant
        Component durations = null;
        if (SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_DURATIONS) {
            var shown = entity.getActiveEffects().stream()
                    .filter(e -> !e.isInfiniteDuration() && e.getDuration() > 0)
                    .sorted((a, b) -> Integer.compare(b.getDuration(), a.getDuration())).limit(2).toList();
            for (var e : shown) {
                Component one = Component.translatable("hud.hxh.duration_tag", e.getEffect().value().getDisplayName(),
                        String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60));
                durations = durations == null ? one : durations.copy().append(" · ").append(one);
            }
        }

        // Gyo au maximum : l'aura actuelle de ceux qui manient le Nen
        Component aura = null;
        if (data != null && data.nenUnlocked() && SensesClient.localGyoLevel() >= com.evandouard.hxh.nen.NenSenses.GYO_SEE_ZETSU) {
            aura = Component.translatable("hud.hxh.aura_tag", (int) Math.ceil(data.aura()), (int) Math.ceil(data.auraMax()));
        }

        PoseStack pose = poseStack;
        pose.pushPose();
        // Au-dessus de la tête et du nom déjà affiché : les lignes se dessinent vers le bas, donc on monte d'autant que de lignes
        int lines = (noLevel ? 0 : 1) + (health != null ? 1 : 0) + (durations != null ? 1 : 0) + (aura != null ? 1 : 0);
        double y = entity.getBbHeight() + 0.5 + (entity.shouldShowName() && !en ? 0.3 : 0) + Math.max(0, lines - 1) * 0.25;
        pose.translate(0, y, 0);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(0.025f, -0.025f, 0.025f);
        Matrix4f matrix = pose.last().pose();
        Font font = mc.font;
        float x = -font.width(text) / 2f;
        int background = (int) (mc.options.getBackgroundOpacity(0.25f) * 255f) << 24;
        if (!noLevel) {
            font.drawInBatch(text, x, 0, colorFor(level, mine), false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, background, packedLight);
            font.drawInBatch(text, x, 0, colorFor(level, mine), false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0, packedLight);
        }
        if (health != null) {
            float hx = -font.width(health) / 2f;
            int hy = noLevel ? 0 : 10;
            font.drawInBatch(health, hx, hy, 0xFFFF6B6B, false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, background, packedLight);
            font.drawInBatch(health, hx, hy, 0xFFFF6B6B, false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0, packedLight);
        }
        if (durations != null) {
            float dx = -font.width(durations) / 2f;
            int dy = (noLevel ? 0 : 10) + (health != null ? 10 : 0);
            font.drawInBatch(durations, dx, dy, 0xFF9AD0FF, false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, background, packedLight);
            font.drawInBatch(durations, dx, dy, 0xFF9AD0FF, false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0, packedLight);
        }
        if (aura != null) {
            float ax = -font.width(aura) / 2f;
            int ay = (noLevel ? 0 : 10) + (health != null ? 10 : 0) + (durations != null ? 10 : 0);
            font.drawInBatch(aura, ax, ay, 0xFF7FE3FF, false, matrix, buffers,
                    Font.DisplayMode.SEE_THROUGH, background, packedLight);
            font.drawInBatch(aura, ax, ay, 0xFF7FE3FF, false, matrix, buffers,
                    Font.DisplayMode.NORMAL, 0, packedLight);
        }
        pose.popPose();
    }
}
