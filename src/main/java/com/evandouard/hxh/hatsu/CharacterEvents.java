package com.evandouard.hxh.hatsu;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** Événements du jeu dont dépendent certains personnages (Règlement de Cheadle, Roi de Meruem, repas de Menchi…). */
public final class CharacterEvents {
    private CharacterEvents() {}

    public static void register(IEventBus bus) {
        // Règlement de Cheadle : pas de téléportation dans la zone (perles, chorus…)
        bus.addListener(EntityTeleportEvent.class, e -> {
            if (e.getEntity() instanceof LivingEntity l
                    && l.getPersistentData().getLong(Characters.RULES_KEY) > l.level().getGameTime()
                    && !(e instanceof EntityTeleportEvent.TeleportCommand) && !(e instanceof EntityTeleportEvent.SpreadPlayersCommand)) {
                e.setCanceled(true);
            }
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            // Nen post mortem de Pitou : la première mort est annulée, Terpsichora reprend le corps
            // (comme un totem : /kill et le vide passent outre)
            if (!e.getEntity().level().isClientSide()
                    && !e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && Characters.pitouPostMortem(e.getEntity())) {
                e.setCanceled(true);
                return;
            }
            if (!e.getEntity().level().isClientSide() && e.getSource().getEntity() instanceof LivingEntity killer)
                Characters.onKill(killer);
            if (!e.getEntity().level().isClientSide() && e.getSource().getEntity() instanceof LivingEntity killer)
                FicheTechniques.onKill(killer, e.getEntity()); // la Marionnette de Pitou relève le dernier tué
        });
        bus.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent.class,
                e -> e.getEntity().getPersistentData().remove(Characters.POST_MORTEM));
        // Chaîne du jugement : la cible jugée qui frappe meurt
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            if (!e.getEntity().level().isClientSide() && e.getSource().getEntity() instanceof LivingEntity attacker
                    && attacker != e.getEntity() && FicheTechniques.breaksJudgment(attacker)) e.setCanceled(true);
        });
        // vol accordé par une technique (Monture du dragon, Métamorphose) ; marionnettes de Pitou défaites
        bus.addListener(net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof LivingEntity l) || l.level().isClientSide()) return;
            FicheTechniques.tickFlight(l);
            Techniques.tickTerpsichora(l);
            Disguise.tick(l);
            if (l.getPersistentData().getBoolean(FicheTechniques.PUPPET) && l.tickCount % 20 == 0
                    && !l.getPersistentData().hasUUID(Specials.CONTROLLED_BY)) {
                if (l.level() instanceof net.minecraft.server.level.ServerLevel level) com.evandouard.hxh.fx.NenFx.dissolve(level, l);
                l.discard();
            }
        });
        // Voix noire de Shalnark : les mobs contrôlés attaquent ses ennemis, jamais lui
        bus.addListener(net.neoforged.neoforge.event.tick.EntityTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.Mob m && !m.level().isClientSide()) Specials.tickControlled(m);
        });
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent.class, e -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.Mob m && Specials.forbiddenTarget(m, e.getNewAboutToBeSetTarget()))
                e.setCanceled(true);
            // Métamorphose d'Illumi : déguisé en créature (n'importe laquelle), il passe pour un des leurs : aucun mob ne
            // l'attaque, sauf s'il vient de les frapper
            var wanted = e.getNewAboutToBeSetTarget();
            if (wanted != null && e.getEntity() instanceof net.minecraft.world.entity.Mob m2) {
                String look = Disguise.key(wanted);
                if (!look.isEmpty() && !look.startsWith(Disguise.PLAYER) && m2.getLastHurtByMob() != wanted) e.setCanceled(true);
            }
        });
        // Technicien (Shalnark) : un objet de plus, parfois
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingDropsEvent.class, e -> {
            if (e.getSource().getEntity() instanceof LivingEntity k && "shalnark".equals(com.evandouard.hxh.stats.HunterStats.get(k).kit())
                    && !e.getDrops().isEmpty() && k.getRandom().nextInt(4) == 0) {
                var copy = e.getDrops().iterator().next();
                e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(copy.level(), copy.getX(), copy.getY(), copy.getZ(),
                        copy.getItem().copyWithCount(1)));
            }
        });
        bus.addListener(LivingEntityUseItemEvent.Finish.class, e -> {
            if (!e.getEntity().level().isClientSide()) Characters.onEat(e.getEntity(), e.getItem());
        });
    }
}
