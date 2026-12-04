package com.evandouard.hxh.client;

import com.evandouard.hxh.hatsu.Disguise;
import com.evandouard.hxh.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Métamorphose d'Illumi, côté client : tant que le serveur annonce un déguisement, le corps de l'entité est dessiné
 * comme celui qu'elle copie (modèle de Gon, de Netero… ou peau d'un joueur), sauf pour qui a un Gyo très avancé.
 */
public final class DisguiseClient {
    private DisguiseClient() {}

    /** Le serveur rafraîchit chaque seconde : au bout de 2,5 s sans nouvelle, l'apparence est rendue. */
    private static final int KEEP_TICKS = 50;

    private record Entry(String key, long expires) {}

    private static final class Dummy {
        String key;
        LivingEntity entity;
        int lastTick = Integer.MIN_VALUE;
    }

    private static final Map<Integer, Entry> ENTRIES = new HashMap<>();
    private static final Map<Integer, Dummy> DUMMIES = new HashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Pre.class, DisguiseClient::onRender);
    }

    /** Appelé à la réception d'un message du serveur ; une clé vide rend la vraie apparence. */
    public static void set(int entityId, String key) {
        var level = Minecraft.getInstance().level;
        if (key.isEmpty() || level == null) {
            ENTRIES.remove(entityId);
            DUMMIES.remove(entityId);
            return;
        }
        ENTRIES.put(entityId, new Entry(key, level.getGameTime() + KEEP_TICKS));
    }

    /** Apparence copiée par cette entité en ce moment, ou null. */
    public static String keyOf(LivingEntity e) {
        Entry en = ENTRIES.get(e.getId());
        if (en == null) return null;
        if (e.level().getGameTime() > en.expires()) {
            ENTRIES.remove(e.getId());
            DUMMIES.remove(e.getId());
            return null;
        }
        return en.key();
    }

    private static void onRender(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        Minecraft mc = Minecraft.getInstance();
        String key = keyOf(e);
        if (key == null || e.isInvisible() || mc.player == null) return;
        if (e != mc.player && Disguise.seesThrough(mc.player)) return; // Gyo très avancé : on voit la vraie forme
        Dummy d = dummy(e, key);
        if (d == null) return;
        float pt = event.getPartialTick();
        copy(e, d, pt);
        @SuppressWarnings("unchecked")
        EntityRenderer<LivingEntity> renderer = (EntityRenderer<LivingEntity>) mc.getEntityRenderDispatcher().getRenderer(d.entity);
        PoseStack pose = event.getPoseStack();
        renderer.render(d.entity, Mth.lerp(pt, e.yRotO, e.getYRot()), pt, pose, event.getMultiBufferSource(), event.getPackedLight());
        event.setCanceled(true);
    }

    /** Identifiant de l'entité réelle que ce double d'apparence représente, ou -1 si ce n'est pas un double. */
    public static int sourceId(LivingEntity maybeDummy) {
        if (DUMMIES.isEmpty()) return -1;
        for (var en : DUMMIES.entrySet()) if (en.getValue().entity == maybeDummy) return en.getKey();
        return -1;
    }

    private static Dummy dummy(LivingEntity e, String key) {
        Dummy d = DUMMIES.get(e.getId());
        if (d != null && d.key.equals(key) && d.entity.level() == e.level()) return d;
        LivingEntity made = create(e, key);
        if (made == null) return null;
        d = new Dummy();
        d.key = key;
        d.entity = made;
        DUMMIES.put(e.getId(), d);
        return d;
    }

    private static LivingEntity create(LivingEntity e, String key) {
        try {
            if (key.startsWith(Disguise.PLAYER)) {
                UUID id = UUID.fromString(key.substring(Disguise.PLAYER.length()));
                var double_ = ModEntities.PLAYER_DOUBLE.get().create(e.level());
                if (double_ == null) return null;
                var connection = Minecraft.getInstance().getConnection();
                var info = connection == null ? null : connection.getPlayerInfo(id);
                double_.setOwner(id, info != null && info.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM);
                return double_;
            }
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(key));
            return type.create(e.level()) instanceof LivingEntity l ? l : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Recopie sur le double ce qui se voit : orientation, pose, marche, coups, objets en main. */
    private static void copy(LivingEntity e, Dummy d, float pt) {
        LivingEntity t = d.entity;
        t.tickCount = e.tickCount;
        t.yRotO = e.yRotO; t.setYRot(e.getYRot());
        t.xRotO = e.xRotO; t.setXRot(e.getXRot());
        t.yBodyRotO = e.yBodyRotO; t.yBodyRot = e.yBodyRot;
        t.yHeadRotO = e.yHeadRotO; t.yHeadRot = e.yHeadRot;
        t.setPose(e.getPose());
        t.setShiftKeyDown(e.isShiftKeyDown());
        t.setSprinting(e.isSprinting());
        t.attackAnim = e.attackAnim; t.oAttackAnim = e.oAttackAnim;
        t.swinging = e.swinging; t.swingTime = e.swingTime; t.swingingArm = e.swingingArm;
        t.hurtTime = e.hurtTime;
        if (d.lastTick != e.tickCount) { // la marche avance une fois par tick, pas à chaque image
            d.lastTick = e.tickCount;
            t.walkAnimation.update(e.walkAnimation.speed(), 1f);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack stack = e.getItemBySlot(slot);
            if (!ItemStack.matches(stack, t.getItemBySlot(slot))) t.setItemSlot(slot, stack.copy());
        }
    }
}
