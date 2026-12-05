package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.effect.ModEffects;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Techniques.Effect;
import com.evandouard.hxh.hatsu.Techniques.Look;
import com.evandouard.hxh.hatsu.Techniques.Style;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;

import static com.evandouard.hxh.data.NenType.CONJURER;

/**
 * Crazy Slot de Kite : la roulette (1 à 9, plus une arme mystère) donne une arme qu'on ne peut pas choisir ni changer.
 * Tant qu'elle est en main : plus de coup de base, de coup de pied ni de frappe chargée, plus de minage, de pose de bloc ni de
 * changement d'outil. Un seul geste : s'en servir (touche de technique, touche de frappe ou clic sur une cible), ce qui la
 * consomme. Impossible de relancer la roulette en attendant : il faut avoir une cible devant soi quand elle sort.
 */
public final class KiteSlots {
    private KiteSlots() {}

    /** Une arme : son numéro sur la roulette, son attaque, et si elle n'apparaît que quand Kite est à l'agonie. */
    public record Weapon(int number, Technique attack, boolean desperate) {}

    /** Point de vie (part) sous lequel le numéro mystère peut sortir (« un bon numéro » qui n'apparaît qu'en situation désespérée). */
    public static final float DESPERATE_BELOW = 0.35f;
    public static final float MYSTERY_CHANCE = 0.4f;

    /** Dans l'ordre des messages {@code message.hxh.kite_slot.N} et des modèles 3D du client. */
    public static final List<Weapon> WEAPONS = List.of(
            new Weapon(1, new Kinds.Pulse("kite_slot_clown", CONJURER, 0, 0, 5, 6f, 1f, List.of(new Effect(MobEffects.CONFUSION, 80, 0)),
                    new Look(Style.IMPACT, 0xFFFF6FB5, 1f), SoundEvents.NOTE_BLOCK_BELL.value()), false),
            new Weapon(2, new Kinds.Sweep("kite_slot_scythe", CONJURER, 0, 0, 6, 80, 12f, 0.8f, 0xFFE0E0E0, SoundEvents.PLAYER_ATTACK_SWEEP), false),
            new Weapon(3, new Techniques.Strike("kite_slot_staff", CONJURER, 0, 0, 4, 0.8, 8f, 1.5f,
                    List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)), new Look(Style.IMPACT, 0xFFE0E0E0, 1.4f), SoundEvents.PLAYER_ATTACK_STRONG), false),
            new Weapon(4, new Kinds.Burst("kite_slot_rifle", CONJURER, 0, 0, 20, 4, 4, 4f, List.of(), new Look(Style.ORB, 0xFFE0E0E0, 0.5f),
                    SoundEvents.CROSSBOW_SHOOT), false),
            // armes d'après les théories des fans (la série n'en montre que trois)
            new Weapon(5, new Techniques.Strike("kite_slot_sword", CONJURER, 0, 0, 3.4, 0.85, 14f, 1f, List.of(),
                    new Look(Style.IMPACT, 0xFFD8E8FF, 1.3f), SoundEvents.PLAYER_ATTACK_STRONG), false),
            new Weapon(6, new Kinds.Burst("kite_slot_bow", CONJURER, 0, 0, 32, 1, 1, 16f, List.of(), new Look(Style.ORB, 0xFFD9C27A, 0.6f),
                    SoundEvents.CROSSBOW_SHOOT), false),
            new Weapon(7, new Kinds.Pulse("kite_slot_mystery", CONJURER, 0, 0, 7, 30f, 2.5f, List.of(new Effect(MobEffects.WEAKNESS, 100, 1)),
                    new Look(Style.IMPACT, 0xFFFFD84A, 2.5f), SoundEvents.GENERIC_EXPLODE.value()), true),
            new Weapon(8, new Kinds.Pulse("kite_slot_shield", CONJURER, 0, 0, 3.2, 5f, 2.2f, List.of(),
                    new Look(Style.IMPACT, 0xFF9FC4FF, 1.4f), SoundEvents.SHIELD_BLOCK) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    caster.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 3));
                    caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
                    return super.perform(caster, power);
                }
            }, false),
            new Weapon(9, new Kinds.Pulse("kite_slot_hammer", CONJURER, 0, 0, 3.6, 16f, 1.8f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 3)),
                    new Look(Style.IMPACT, 0xFFB0B0B8, 1.8f), SoundEvents.ANVIL_LAND), false),
            new Weapon(10, new Kinds.Burst("kite_slot_bazooka", CONJURER, 0, 0, 28, 1, 1, 18f, List.of(), new Look(Style.ORB, 0xFFFF8A2A, 1.4f),
                    SoundEvents.GENERIC_EXPLODE.value()), false));

    static final String SLOT_TAG = "hxh_kite_slot";

    public static boolean armed(LivingEntity e) {
        return e.hasEffect(ModEffects.KITE_WEAPON);
    }

    /** Index de l'arme en main, ou -1. */
    public static int weapon(LivingEntity e) {
        var fx = e.getEffect(ModEffects.KITE_WEAPON);
        return fx == null ? -1 : Math.min(fx.getAmplifier(), WEAPONS.size() - 1);
    }

    /** Tire une arme au hasard ; le numéro mystère ne sort que quand Kite est à l'agonie. */
    public static int roll(LivingEntity kite) {
        boolean desperate = kite.getHealth() <= kite.getMaxHealth() * DESPERATE_BELOW;
        int mystery = indexOfDesperate();
        if (desperate && kite.getRandom().nextFloat() < MYSTERY_CHANCE) return mystery;
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < WEAPONS.size(); i++) if (!WEAPONS.get(i).desperate()) pool.add(i);
        return pool.get(kite.getRandom().nextInt(pool.size()));
    }

    private static int indexOfDesperate() {
        for (int i = 0; i < WEAPONS.size(); i++) if (WEAPONS.get(i).desperate()) return i;
        return 0;
    }

    /** Met l'arme {@code n} en main : elle y reste jusqu'à ce qu'on s'en serve. */
    public static void arm(LivingEntity kite, int n) {
        kite.addEffect(new MobEffectInstance(ModEffects.KITE_WEAPON, MobEffectInstance.INFINITE_DURATION, n, false, false, false));
        if (kite instanceof Player p) kite.getPersistentData().putInt(SLOT_TAG, p.getInventory().selected);
    }

    /** Se sert de l'arme (et la consomme). @return false s'il n'y en a pas */
    public static boolean fire(LivingEntity kite) {
        int n = weapon(kite);
        if (n < 0) return false;
        kite.removeEffect(ModEffects.KITE_WEAPON);
        WEAPONS.get(n).attack().perform(kite, 1f);
        NenFx.flare(kite, 0.6f, 0xFFFF6FB5);
        return true;
    }

    /** Message court quand un geste est refusé à cause de l'arme (pas plus d'un par seconde). */
    private static void warn(Player p) {
        if (p.level().getGameTime() % 20 == 0 && p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.translatable("message.hxh.kite_weapon_locked").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    public static void register(IEventBus bus) {
        // Pas de minage, pas de pose, pas d'objet : l'arme tirée se joue contre ce qui est devant soi, tout de suite
        bus.addListener(PlayerInteractEvent.LeftClickBlock.class, e -> lock(e.getEntity(), e));
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> lock(e.getEntity(), e));
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> lock(e.getEntity(), e));
        bus.addListener(BlockEvent.BreakEvent.class, e -> {
            if (armed(e.getPlayer())) e.setCanceled(true);
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof Player p && armed(p)) e.setCanceled(true);
        });
        // Un coup donné à la main : c'est l'arme qui frappe, pas le poing
        bus.addListener(AttackEntityEvent.class, e -> {
            Player p = e.getEntity();
            if (!armed(p)) return;
            e.setCanceled(true);
            if (!p.level().isClientSide) fire(p);
        });
        // Pas de changement d'outil : la case de la barre reste celle où l'arme est sortie
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (!armed(sp)) {
                if (sp.getPersistentData().contains(SLOT_TAG)) sp.getPersistentData().remove(SLOT_TAG);
                return;
            }
            int slot = sp.getPersistentData().getInt(SLOT_TAG);
            if (sp.getInventory().selected != slot) {
                sp.getInventory().selected = slot;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
                warn(sp);
            }
        });
    }

    private static void lock(Player p, net.neoforged.bus.api.Event e) {
        if (!armed(p) || !(e instanceof net.neoforged.bus.api.ICancellableEvent c)) return;
        c.setCanceled(true);
        warn(p);
    }
}
