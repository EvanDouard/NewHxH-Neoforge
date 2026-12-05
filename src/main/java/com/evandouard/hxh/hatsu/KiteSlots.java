package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.effect.ModEffects;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Techniques.Effect;
import com.evandouard.hxh.hatsu.Techniques.Look;
import com.evandouard.hxh.hatsu.Techniques.Style;
import com.evandouard.hxh.summon.NenSummonEntity;
import com.evandouard.hxh.summon.NenSummons;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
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

    /** Durée du tirage (ticks) : le clown fait tourner la roulette puis annonce le numéro. */
    public static final int SPIN_TICKS = 50;
    /** Délai (ticks) avant que la volonté de survivre puisse se déclencher de nouveau. */
    public static final int SURVIVE_COOLDOWN = 6000;
    static final String SPIN_END = "hxh_kite_spin_end", SPIN_PICK = "hxh_kite_spin_pick", SURVIVE_AT = "hxh_kite_survive_at";

    /** Dans l'ordre des messages {@code message.hxh.kite_slot.N} et des modèles 3D du client. */
    public static final List<Weapon> WEAPONS = List.of(
            new Weapon(1, new Kinds.Pulse("kite_slot_clown", CONJURER, 0, 0, 5, 6f, 1f, List.of(new Effect(MobEffects.CONFUSION, 80, 0)),
                    new Look(Style.IMPACT, 0xFFFF6FB5, 1f), SoundEvents.NOTE_BLOCK_BELL.value()), false),
            // Silent Waltz : la faux grandit, Kite tourne sur lui-même, une coupe quasi invisible tranche tout autour (15 blocs)
            new Weapon(2, new Kinds.Pulse("kite_slot_scythe", CONJURER, 0, 0, 15, 28f, 0f, List.of(),
                    new Look(Style.SLASH, 0xFFDDE6F0, 0.8f), SoundEvents.PLAYER_ATTACK_SWEEP) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    boolean r = super.perform(caster, power);
                    if (caster.level() instanceof ServerLevel lv) {
                        cutTrees(lv, caster);
                    }
                    return r;
                }
            }, false),
            // Massue (arme jamais montrée dans l'œuvre : adaptation) : un seul coup très lourd, avec onde de choc au point d'impact
            new Weapon(3, new Techniques.Strike("kite_slot_staff", CONJURER, 0, 0, 4, 0.8, 18f, 3f,
                    List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)), new Look(Style.IMPACT, 0xFFE0E0E0, 2.2f), SoundEvents.PLAYER_ATTACK_STRONG) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    boolean r = super.perform(caster, power);
                    Vec3 dir = new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z);
                    Vec3 at = caster.position().add(dir.lengthSqr() < 1e-6 ? Vec3.ZERO : dir.normalize().scale(2.6));
                    for (LivingEntity t : Kinds.enemiesAround(caster, at, 3.5)) {
                        Kinds.hurt(caster, t, 8f * power);
                        t.knockback(1.5, caster.getX() - t.getX(), caster.getZ() - t.getZ());
                    }
                    if (caster.level() instanceof ServerLevel lv) NenFx.shockwaveAt(lv, at, 3.5f, 0xFFE0E0E0);
                    return r;
                }
            }, false),
            new Weapon(4, new Kinds.Burst("kite_slot_rifle", CONJURER, 0, 0, 64, 3, 6, 9f, List.of(), new Look(Style.ORB, 0xFFE0E0E0, 0.5f),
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

    static {
        for (Weapon w : WEAPONS) Techniques.register(w.attack()); // chaque arme est une technique du menu tant qu'elle est en main
    }

    /** Valeur de ressource du personnage (synchronisée au client) : numéro d'arme en main + 1, 0 sans arme. */
    public static final String KEY = "kite_weapon";
    static final String SLOT_TAG = "hxh_kite_slot";

    public static boolean armed(LivingEntity e) {
        return e.hasEffect(ModEffects.KITE_WEAPON);
    }

    /** Index de l'arme en main, ou -1. */
    public static int weapon(LivingEntity e) {
        var fx = e.getEffect(ModEffects.KITE_WEAPON);
        return fx == null ? -1 : Math.min(fx.getAmplifier(), WEAPONS.size() - 1);
    }

    /** Tire une arme au hasard, à parts égales ; le numéro mystère n'est jamais dans le tirage (voir {@link #surviveFatal}). */
    public static int roll(LivingEntity kite) {
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < WEAPONS.size(); i++) if (!WEAPONS.get(i).desperate()) pool.add(i);
        return pool.get(kite.getRandom().nextInt(pool.size()));
    }

    public static int mysteryIndex() {
        for (int i = 0; i < WEAPONS.size(); i++) if (WEAPONS.get(i).desperate()) return i;
        return 0;
    }

    /** Remet à zéro tirage et arme en main (tests, ou changement de kit). */
    public static void reset(LivingEntity e) {
        clearWeapon(e);
        e.getPersistentData().remove(SPIN_PICK);
        e.getPersistentData().remove(SPIN_END);
    }

    /** Le clown fait tourner la roulette : le résultat est déjà choisi, l'arme n'arrive qu'à la fin du tirage. */
    public static boolean spinning(LivingEntity e) {
        return e.getPersistentData().contains(SPIN_PICK);
    }

    /** Arme en main ou tirage en cours : plus aucun geste ordinaire. */
    public static boolean locked(LivingEntity e) {
        return armed(e) || spinning(e);
    }

    /** Lance le tirage d'un joueur (le numéro {@code n} est choisi d'avance, la roulette ralentit pour s'y arrêter). */
    public static void startSpin(Player p, int n) {
        var d = p.getPersistentData();
        d.putInt(SPIN_PICK, n);
        d.putLong(SPIN_END, p.level().getGameTime() + SPIN_TICKS);
        d.putInt(SLOT_TAG, p.getInventory().selected);
        if (p.level() instanceof ServerLevel lv) showClown(lv, p, n);
        NenFx.flare(p, 0.8f, 0xFFFF6FB5);
        p.sendSystemMessage(Component.translatable("message.hxh.kite_clown.spin").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
    }

    /** Échelle de chaque arme tenue (le modèle est en pixels : 16 = 1 bloc) pour une main de 1,8 bloc de haut. */
    private static final float[] WEAPON_SCALE = {0.40f, 0.50f, 0.42f, 0.36f, 0.42f, 0.42f, 0.34f, 0.42f, 0.42f, 0.36f};

    /** Le clown apparaît devant et à gauche de Kite, tourné vers lui : la roulette tourne puis s'arrête sur le numéro. */
    private static void showClown(ServerLevel lv, LivingEntity kite, int n) {
        var old = NenSummons.find(lv, NenSummons.CLOWN, kite);
        if (old != null) old.discard();
        var clown = NenSummons.spawn(lv, kite, NenSummons.CLOWN, kite, NenSummonEntity.Anchor.SHOW,
                0.72f * Math.max(0.6f, kite.getBbHeight() / 1.8f), 1.5f, 0xFFFFFFFF, SPIN_TICKS + 30);
        if (clown != null) clown.act("roll_" + (n + 1));
    }

    /** L'arme {@code n} se matérialise dans la main droite de Kite (modèle 3D animé). */
    private static void showWeapon(LivingEntity kite, int n) {
        if (!(kite.level() instanceof ServerLevel lv)) return;
        releaseWeapon(kite, false);
        NenSummons.spawn(lv, kite, NenSummons.KITE_WEAPONS[n], kite, NenSummonEntity.Anchor.HAND,
                WEAPON_SCALE[n] * Math.max(0.6f, kite.getBbHeight() / 1.8f), 0f, 0xFFFFFFFF, 24000);
    }

    /** L'arme en main s'efface : tout de suite, ou après son geste d'attaque. */
    private static void releaseWeapon(LivingEntity kite, boolean attack) {
        if (!(kite.level() instanceof ServerLevel lv)) return;
        for (String model : NenSummons.KITE_WEAPONS) {
            var w = NenSummons.find(lv, model, kite);
            if (w == null) continue;
            if (attack) {
                w.act("attack");
                w.end(34);
            } else w.discard();
        }
    }

    private static void tickSpin(ServerPlayer sp) {
        var d = sp.getPersistentData();
        long now = sp.level().getGameTime(), end = d.getLong(SPIN_END);
        int n = d.getInt(SPIN_PICK);
        if (!sp.isAlive() || now > end + 5) { // mort pendant le tirage : on l'oublie
            d.remove(SPIN_PICK);
            d.remove(SPIN_END);
            return;
        }
        long left = end - now;
        if (left > 0) {
            long elapsed = SPIN_TICKS - left;
            int step = 2 + (int) (elapsed * elapsed * 8 / (SPIN_TICKS * SPIN_TICKS)); // ralentit
            if (elapsed % step == 0) {
                int shown = left < 8 ? n + 1 : (int) (elapsed / step) % 9 + 1; // se fige sur le bon numéro à la fin
                sp.displayClientMessage(Component.translatable("message.hxh.kite_spin", shown).withStyle(ChatFormatting.LIGHT_PURPLE), true);
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.2f + 0.8f * elapsed / SPIN_TICKS);
            }
            return;
        }
        d.remove(SPIN_PICK);
        d.remove(SPIN_END);
        reveal(sp, n);
    }

    /** Le clown annonce le numéro, une explosion de Nen matérialise l'arme dans la main de Kite. */
    private static void reveal(ServerPlayer sp, int n) {
        arm(sp, n);
        var w = WEAPONS.get(n);
        sp.displayClientMessage(Component.translatable("message.hxh.kite_slot", w.number(),
                Component.translatable("message.hxh.kite_slot." + n)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        sp.sendSystemMessage(Component.translatable("message.hxh.kite_clown.reveal." + sp.getRandom().nextInt(3))
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC));
        NenFx.flare(sp, 1.4f, 0xFFFF6FB5);
        NenFx.shockwave(sp, 2.5f, 0xFFFF6FB5);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
    }

    /**
     * Le numéro spécial : un coup fatal alors que Kite refuse de mourir. Il survit avec un fil de vie, une courte protection, et
     * la roulette lui donne aussitôt l'arme mystère. Très rare : une fois toutes les cinq minutes au plus.
     * @return true si la mort est annulée
     */
    public static boolean surviveFatal(LivingEntity e) {
        if (!"kite".equals(com.evandouard.hxh.stats.HunterStats.get(e).kit())) return false;
        long now = e.level().getGameTime();
        var d = e.getPersistentData();
        if (d.contains(SURVIVE_AT) && now - d.getLong(SURVIVE_AT) < SURVIVE_COOLDOWN) return false;
        d.putLong(SURVIVE_AT, now);
        e.setHealth(4f);
        e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, false, false));
        clearWeapon(e);
        d.remove(SPIN_PICK);
        d.remove(SPIN_END);
        NenFx.flare(e, 2f, 0xFFFFD84A);
        NenFx.shockwave(e, 4f, 0xFFFFD84A);
        if (e instanceof Player p) {
            p.sendSystemMessage(Component.translatable("message.hxh.kite_survive").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
            arm(p, mysteryIndex());
            p.displayClientMessage(Component.translatable("message.hxh.kite_slot", WEAPONS.get(mysteryIndex()).number(),
                    Component.translatable("message.hxh.kite_slot." + mysteryIndex())).withStyle(ChatFormatting.GOLD), true);
        } else {
            arm(e, mysteryIndex());
            fire(e);
        }
        return true;
    }

    /** Silent Waltz : la coupe tranche arbres et feuillages sur le passage (liste limitée, 80 blocs au plus). */
    private static void cutTrees(ServerLevel lv, LivingEntity caster) {
        if (!(caster instanceof Player) && !lv.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING)) return;
        int cut = 0, r = 15;
        net.minecraft.core.BlockPos base = caster.blockPosition();
        for (int dy = 0; dy <= 2 && cut < 80; dy++)
            for (int dx = -r; dx <= r && cut < 80; dx++)
                for (int dz = -r; dz <= r && cut < 80; dz++) {
                    if (dx * dx + dz * dz > r * r) continue;
                    var pos = base.offset(dx, dy, dz);
                    var st = lv.getBlockState(pos);
                    if (st.is(net.minecraft.tags.BlockTags.LOGS) || st.is(net.minecraft.tags.BlockTags.LEAVES)) {
                        lv.destroyBlock(pos, true, caster);
                        cut++;
                    }
                }
    }

    /** Identifiant de la technique-arme en main d'après les données (client comme serveur), ou null. */
    @org.jetbrains.annotations.Nullable
    public static String heldId(com.evandouard.hxh.data.HunterData data) {
        int v = (int) data.kitValue(KEY);
        return v > 0 && v <= WEAPONS.size() ? WEAPONS.get(v - 1).attack().id() : null;
    }

    /** Après le lancement de la technique-arme : elle est consommée, le menu retrouve Crazy Slots. */
    public static void afterCast(LivingEntity e, Technique t) {
        int n = weapon(e);
        if (n < 0 || WEAPONS.get(n).attack() != t) return;
        releaseWeapon(e, true);   // le geste d'attaque se joue, puis l'arme s'efface en fondu
        e.removeEffect(ModEffects.KITE_WEAPON);
        com.evandouard.hxh.stats.HunterStats.get(e).setKitValue(KEY, 0f);
        NenFx.flare(e, 0.6f, 0xFFFF6FB5);
        Hatsu.select(e, Characters.KITE_CRAZY_SLOTS.id());
    }

    private static void clearWeapon(LivingEntity e) {
        releaseWeapon(e, false);
        e.removeEffect(ModEffects.KITE_WEAPON);
        com.evandouard.hxh.stats.HunterStats.get(e).setKitValue(KEY, 0f);
    }

    /** Met l'arme {@code n} en main : elle y reste jusqu'à ce qu'on s'en serve. */
    public static void arm(LivingEntity kite, int n) {
        var data = com.evandouard.hxh.stats.HunterStats.get(kite);
        data.setKitValue(KEY, n + 1);
        data.setSelected(0); // le menu ne contient plus que l'arme
        kite.addEffect(new MobEffectInstance(ModEffects.KITE_WEAPON, MobEffectInstance.INFINITE_DURATION, n, false, false, false));
        if (kite instanceof Player p) kite.getPersistentData().putInt(SLOT_TAG, p.getInventory().selected);
        showWeapon(kite, n);
    }

    /** Se sert aussitôt de l'arme (mobs) en la consommant. @return false s'il n'y en a pas */
    public static boolean fire(LivingEntity kite) {
        int n = weapon(kite);
        if (n < 0) return false;
        releaseWeapon(kite, true);
        kite.removeEffect(ModEffects.KITE_WEAPON);
        com.evandouard.hxh.stats.HunterStats.get(kite).setKitValue(KEY, 0f);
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
            if (locked(e.getPlayer())) e.setCanceled(true);
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof Player p && locked(p)) e.setCanceled(true);
        });
        // Coup fatal : la volonté de survivre de Kite
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class, e -> {
            if (!e.getEntity().level().isClientSide && surviveFatal(e.getEntity())) e.setCanceled(true);
        });
        // Un coup donné à la main : c'est l'arme qui frappe, pas le poing
        bus.addListener(AttackEntityEvent.class, e -> {
            Player p = e.getEntity();
            if (!locked(p)) return;
            e.setCanceled(true);
            warn(p); // pas de coup de poing : la technique-arme se lance à la touche de technique
        });
        // Pas de changement d'outil : la case de la barre reste celle où l'arme est sortie
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (spinning(sp)) tickSpin(sp);
            if (!armed(sp) && com.evandouard.hxh.stats.HunterStats.get(sp).kitValue(KEY) > 0) // mort ou effet perdu : plus d'arme au menu
                com.evandouard.hxh.stats.HunterStats.get(sp).setKitValue(KEY, 0f);
            if (!locked(sp)) {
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
        if (!locked(p) || !(e instanceof net.neoforged.bus.api.ICancellableEvent c)) return;
        c.setCanceled(true);
        warn(p);
    }
}
