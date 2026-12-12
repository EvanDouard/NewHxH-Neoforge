package com.evandouard.hxh.control;

import com.evandouard.hxh.combat.Combat;
import com.evandouard.hxh.hatsu.Specials;
import com.evandouard.hxh.data.ModAttachments;
import com.evandouard.hxh.stats.HunterStats;
import com.evandouard.hxh.registry.ModEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Contrôle d'un joueur par une capacité de contrôle de mobs (Voix noire de Shalnark…).
 * <p>Le joueur est mis en spectateur de <b>son propre corps</b> : un double (PNJ) qui reprend sa vie, son équipement
 * et sa force, et qui se bat pour le contrôleur. Le joueur peut s'échapper en martelant la touche de saut : il lui faut
 * {@link #pressesNeeded} pressions (plus l'écart de puissance est grand, plus c'est long) ; la progression retombe
 * d'elle-même. À la fin (évasion, durée écoulée, contrôleur vaincu) le joueur reprend la place du corps, avec la vie
 * qu'il lui reste ; si le corps meurt, le joueur meurt. Le serveur décide de tout : le client n'envoie que « j'appuie ».
 */
public final class PlayerControl {
    private PlayerControl() {}

    /** Retombée de la progression de martelage : −1 toutes les 10 ticks. */
    private static final int DECAY_EVERY = 10;

    private static final class Hold {
        final UUID player, controller, body;
        final GameType gameMode;
        final long until;
        final int needed;
        int progress;

        Hold(UUID player, UUID controller, UUID body, GameType gameMode, long until, int needed) {
            this.player = player;
            this.controller = controller;
            this.body = body;
            this.gameMode = gameMode;
            this.until = until;
            this.needed = needed;
        }
    }

    private static final Map<UUID, Hold> HOLDS = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(LivingDeathEvent.class, PlayerControl::onDeath);
        // le contrôleur meurt : tout ce qu'il contrôlait est libéré sur-le-champ (un mob ne restait contrôlé « pour toujours » que si son maître disparaissait du monde)
        bus.addListener(LivingDeathEvent.class, e -> {
            if (e.getEntity().level().isClientSide() || e.getEntity() instanceof PlayerDoubleEntity) return;
            // seuls ceux qui maîtrisent le Nen peuvent contrôler : on évite de balayer le monde à chaque mort de mob ordinaire
            if (e.getEntity().hasData(com.evandouard.hxh.data.ModAttachments.HUNTER)
                    && e.getEntity().getData(com.evandouard.hxh.data.ModAttachments.HUNTER).nenUnlocked()) ControlNeedles.releaseAll(e.getEntity());
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp) release(sp, false);
        });
    }

    public static void reset() {
        HOLDS.clear();
    }

    public static boolean isControlled(LivingEntity e) {
        return e instanceof ServerPlayer sp && HOLDS.containsKey(sp.getUUID());
    }

    /** Pressions nécessaires pour s'échapper : 10 de base, +1 par point de puissance d'écart (au plus +30). */
    public static int pressesNeeded(LivingEntity controller, LivingEntity target) {
        int gap = Math.max(0, Combat.power(controller) - Combat.power(target));
        return 10 + Math.min(30, gap);
    }

    /** Le contrôleur peut-il prendre ce joueur ? Même règle d'écart de niveau que pour les mobs, jamais un spectateur. */
    public static boolean canControl(LivingEntity controller, ServerPlayer target) {
        return !target.isSpectator() && !isControlled(target) && Specials.canControl(controller, target);
    }

    /** Prend le contrôle du joueur pour {@code ticks} ticks. @return false si impossible. */
    public static boolean control(LivingEntity controller, ServerPlayer target, long ticks) {
        if (!(target.level() instanceof ServerLevel level) || !canControl(controller, target)) return false;
        PlayerDoubleEntity body = ModEntities.PLAYER_DOUBLE.get().create(level);
        if (body == null) return false;
        body.setOwner(target.getUUID(), false);
        body.setCustomName(target.getName());
        body.moveTo(target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot());
        body.setYHeadRot(target.getYHeadRot());
        body.setYBodyRot(target.yBodyRot);
        // Le corps reprend l'équipement (armure, armes) et toutes les données Hunter : stats, Nen, kit, techniques
        for (EquipmentSlot slot : EquipmentSlot.values()) body.setItemSlot(slot, target.getItemBySlot(slot).copy());
        var provider = level.registryAccess();
        body.getData(ModAttachments.HUNTER).deserializeNBT(provider, target.getData(ModAttachments.HUNTER).serializeNBT(provider));
        HunterStats.applyAttributes(body);
        body.setHealth(Math.max(1f, Math.min(body.getMaxHealth(), target.getHealth() / target.getMaxHealth() * body.getMaxHealth())));
        body.getPersistentData().putUUID(Specials.CONTROLLED_BY, controller.getUUID());
        body.getPersistentData().putLong(Specials.CONTROLLED_UNTIL, level.getGameTime() + ticks);
        level.addFreshEntity(body);

        Hold hold = new Hold(target.getUUID(), controller.getUUID(), body.getUUID(), target.gameMode.getGameModeForPlayer(),
                level.getGameTime() + ticks, pressesNeeded(controller, target));
        HOLDS.put(target.getUUID(), hold);
        target.setGameMode(GameType.SPECTATOR);
        target.setCamera(body);
        target.displayClientMessage(Component.translatable("message.hxh.control_start", hold.needed), true);
        sync(target, 0, hold.needed);
        StruggleSync.bar(body, 0, hold.needed);
        return true;
    }

    /** PV par seconde que le corps contrôlé perd quand le maître est un mob (0 si c'est un joueur). */
    public static float slowKillDamage(net.minecraft.world.entity.Entity master) {
        return master instanceof net.minecraft.world.entity.Mob ? 1f : 0f;
    }

    /** Une pression de la touche d'évasion (intention du client). */
    public static void struggle(ServerPlayer player) {
        if (ChainGrip.struggle(player)) return; // retenu par une chaîne de Kurapika
        if (com.evandouard.hxh.hatsu.LingeringNen.gumStruggle(player)) return; // collé par un Bungee Gum d'Hisoka
        Hold h = HOLDS.get(player.getUUID());
        if (h == null) return;
        h.progress++;
        if (h.progress >= h.needed) release(player, true);
        else {
            sync(player, h.progress, h.needed);
            barOnBody(player, h);
        }
    }

    public static int progressOf(ServerPlayer player) {
        Hold h = HOLDS.get(player.getUUID());
        return h == null ? 0 : h.progress;
    }

    /** Rend à eux-mêmes tous les joueurs tenus par ce contrôleur. */
    public static void releaseBy(UUID controller) {
        for (Hold h : new ArrayList<>(HOLDS.values())) {
            if (!h.controller.equals(controller)) continue;
            var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null && server.getPlayerList().getPlayer(h.player) instanceof ServerPlayer p) release(p, true);
            else HOLDS.remove(h.player);
        }
    }

    /** Rend le joueur à lui-même. {@code message} : prévenir le joueur. */
    public static void release(ServerPlayer player, boolean message) {
        Hold h = HOLDS.remove(player.getUUID());
        if (h == null) return;
        ServerLevel level = player.serverLevel();
        var found = level.getEntity(h.body);
        player.setCamera(player);
        player.setGameMode(h.gameMode);
        com.evandouard.hxh.fx.NenFx.clearFx(player); // fils de Terpsichora, etc.
        if (found instanceof LivingEntity body) {
            StruggleSync.bar(body, 0, 0);
            player.teleportTo(level, body.getX(), body.getY(), body.getZ(), body.getYRot(), body.getXRot());
            player.setHealth(Math.max(1f, Math.min(player.getMaxHealth(), body.getHealth() / body.getMaxHealth() * player.getMaxHealth())));
            body.discard();
        }
        sync(player, 0, 0);
        if (message) player.displayClientMessage(Component.translatable("message.hxh.control_free"), true);
    }

    /** Les autres joueurs voient la barre d'évasion au-dessus du corps contrôlé. */
    private static void barOnBody(ServerPlayer player, Hold h) {
        if (player.serverLevel().getEntity(h.body) instanceof LivingEntity body) StruggleSync.bar(body, h.progress, h.needed);
    }

    /** Envoie au joueur sa progression d'évasion (needed = 0 : barre masquée). Sans connexion (test), rien n'est envoyé. */
    private static void sync(ServerPlayer player, int progress, int needed) {
        var payload = new com.evandouard.hxh.network.ControlStatePayload(progress, needed);
        if (player.connection == null || !player.connection.hasChannel(payload)) return; // joueur factice (test) : pas de canal
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, payload);
    }

    private static void tick(net.minecraft.server.MinecraftServer server) {
        if (HOLDS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Hold h : new ArrayList<>(HOLDS.values())) {
            ServerPlayer player = server.getPlayerList().getPlayer(h.player);
            if (player == null) { HOLDS.remove(h.player); continue; }
            var body = player.serverLevel().getEntity(h.body);
            var master = player.serverLevel().getEntity(h.controller);
            boolean over = now >= h.until || body == null || !body.isAlive() || master == null || !master.isAlive();
            if (over) {
                release(player, true);
                continue;
            }
            // Un mob qui tient un joueur ne le garde pas pour jouer : il use son corps, 1 PV par seconde
            float slow = slowKillDamage(master);
            if (slow > 0 && player.tickCount % 20 == 0 && body instanceof LivingEntity living) {
                living.invulnerableTime = 0;
                living.hurt(living.damageSources().magic(), slow);
            }
            if (player.tickCount % DECAY_EVERY == 0 && h.progress > 0) {
                h.progress--;
                sync(player, h.progress, h.needed);
                barOnBody(player, h);
            }
            if (player.getCamera() != body) player.setCamera(body);
        }
    }

    /** Le corps meurt : le joueur meurt avec lui. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof PlayerDoubleEntity npc)) return;
        for (Hold h : new ArrayList<>(HOLDS.values())) {
            if (!h.body.equals(npc.getUUID())) continue;
            if (npc.level() instanceof ServerLevel level && level.getServer().getPlayerList().getPlayer(h.player) instanceof ServerPlayer player) {
                release(player, false);
                player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
            } else {
                HOLDS.remove(h.player);
            }
        }
    }
}
