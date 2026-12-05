package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.effect.ModEffects;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Techniques.Effect;
import com.evandouard.hxh.hatsu.Techniques.Look;
import com.evandouard.hxh.hatsu.Techniques.Style;
import com.evandouard.hxh.summon.NenSummonEntity;
import com.evandouard.hxh.item.KiteWeaponItem;
import com.evandouard.hxh.registry.ModItems;
import com.evandouard.hxh.summon.NenSummons;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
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
    static final String PREV = "hxh_kite_prev", RELEASE_AT = "hxh_kite_release_at", RELEASE_IDX = "hxh_kite_release_idx";
    static final String SPIN_END = "hxh_kite_spin_end", SPIN_PICK = "hxh_kite_spin_pick", SURVIVE_AT = "hxh_kite_survive_at";

    /** Joue {@code r} dans {@code ticks} ticks si le lanceur est toujours là : le coup part quand le geste atteint son impact. */
    static boolean late(LivingEntity caster, int ticks, Runnable r) {
        NenTasks.later(ticks, () -> {
            if (caster.isAlive() && !caster.isRemoved()) r.run();
        });
        return true;
    }

    /** Direction horizontale du regard (zéro si on regarde droit en haut ou en bas). */
    private static Vec3 flatLook(LivingEntity e) {
        Vec3 l = e.getLookAngle();
        Vec3 f = new Vec3(l.x, 0, l.z);
        return f.lengthSqr() < 1e-4 ? Vec3.ZERO : f.normalize();
    }

    /** Bouche d'une arme à feu : devant l'œil, un peu à droite et plus bas, visant le point que le curseur désigne à 30 blocs. */
    private static Vec3[] muzzle(LivingEntity c, double forward, double side, double down) {
        Vec3 look = c.getLookAngle().normalize();
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 eye = c.getEyePosition();
        Vec3 from = eye.add(look.scale(forward)).add(right.scale(side)).add(0, -down, 0);
        Vec3 target = eye.add(look.scale(30));
        return new Vec3[]{from, target.subtract(from).normalize()};
    }

    /** Dans l'ordre des messages {@code message.hxh.kite_slot.N} et des modèles 3D du client. */
    public static final List<Weapon> WEAPONS = List.of(
            // 1 le sceptre-clown : coup de bâton, pulsation rose au point d'impact du geste
            new Weapon(1, new Kinds.Pulse("kite_slot_clown", CONJURER, 0, 0, 5, 6f, 1f, List.of(new Effect(MobEffects.CONFUSION, 80, 0)),
                    new Look(Style.IMPACT, 0xFFFF6FB5, 1f), SoundEvents.NOTE_BLOCK_BELL.value()) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 6, () -> super.perform(caster, power));
                }
            }, false),
            // Silent Waltz : Kite tourne sur lui-même avec la faux immense, une coupe quasi invisible tranche tout autour (15 blocs) ;
            // l'onde part du tranchant de la faux (à hauteur de la taille), pas des pieds
            new Weapon(2, new Kinds.Pulse("kite_slot_scythe", CONJURER, 0, 0, 15, 28f, 0f, List.of(),
                    new Look(Style.SLASH, 0xFFDDE6F0, 0.8f), SoundEvents.PLAYER_ATTACK_SWEEP) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 9, () -> {
                        double r = this.radius * NenAffinity.sizeFactor(caster, this);
                        for (LivingEntity t : Kinds.enemiesAround(caster, caster.position().add(0, 1, 0), r)) {
                            if (damage > 0) Kinds.hurt(caster, t, damage * power);
                            Techniques.showStrike(look, caster, t, t.getBoundingBox().getCenter(), 40);
                        }
                        if (caster.level() instanceof ServerLevel lv) {
                            NenFx.shockwaveAt(lv, caster.position().add(0, 1.0, 0), (float) r, look.color());
                            cutTrees(lv, caster);
                        }
                        Techniques.sound(caster, sound);
                    });
                }
            }, false),
            // Massue (arme jamais montrée dans l'œuvre : adaptation) : un seul coup très lourd, latéral, avec onde de choc au point d'impact
            new Weapon(3, new Techniques.Strike("kite_slot_staff", CONJURER, 0, 0, 4, 0.8, 18f, 3f,
                    List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)), new Look(Style.IMPACT, 0xFFE0E0E0, 2.2f), SoundEvents.PLAYER_ATTACK_STRONG) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 8, () -> {
                        super.perform(caster, power);
                        Vec3 dir = new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z);
                        Vec3 at = caster.position().add(dir.lengthSqr() < 1e-6 ? Vec3.ZERO : dir.normalize().scale(2.6));
                        for (LivingEntity t : Kinds.enemiesAround(caster, at, 3.5)) {
                            Kinds.hurt(caster, t, 8f * power);
                            t.knockback(1.5, caster.getX() - t.getX(), caster.getZ() - t.getZ());
                        }
                        if (caster.level() instanceof ServerLevel lv) NenFx.shockwaveAt(lv, at, 3.5f, 0xFFE0E0E0);
                    });
                }
            }, false),
            // Carabine : trois balles sombres, très rapides, qui partent de la bouche du canon dans la direction visée
            new Weapon(4, new Kinds.Burst("kite_slot_rifle", CONJURER, 0, 0, 64, 3, 6, 9f, List.of(), new Look(Style.ORB, 0xFFE0E0E0, 0.5f),
                    SoundEvents.CROSSBOW_SHOOT) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    for (int i = 0; i < shots; i++) {
                        late(caster, 5 + i * 7, () -> {
                            if (!(caster.level() instanceof ServerLevel lv)) return;
                            Vec3[] m = muzzle(caster, 1.1, 0.28, 0.32);
                            NenProjectile.shoot(caster, NenProjectile.BULLET, m[0], m[1], damagePer * power, 0xFFFFF1B0);
                            NenFx.impactAt(lv, m[0].add(m[1].scale(0.4)), 0.55f, 0xFFFFF4C0); // éclair blanc-jaune à la bouche
                            lv.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.CROSSBOW_SHOOT, net.minecraft.sounds.SoundSource.PLAYERS, 0.55f, 1.9f);
                        });
                    }
                    return true;
                }
            }, false),
            // armes d'après les théories des fans (la série n'en montre que trois)
            new Weapon(5, new Techniques.Strike("kite_slot_sword", CONJURER, 0, 0, 3.4, 0.85, 14f, 1f, List.of(),
                    new Look(Style.IMPACT, 0xFFD8E8FF, 1.3f), SoundEvents.PLAYER_ATTACK_STRONG) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 6, () -> {
                        super.perform(caster, power);
                        if (caster.level() instanceof ServerLevel lv)
                            NenFx.slashAt(lv, caster.getEyePosition().add(caster.getLookAngle().scale(2.0)).add(0, -0.3, 0), 1.7f, 0xFFD8E8FF);
                    });
                }
            }, false),
            // Arc : la corde est bandée, puis la flèche part
            new Weapon(6, new Kinds.Burst("kite_slot_bow", CONJURER, 0, 0, 32, 1, 1, 16f, List.of(), new Look(Style.ORB, 0xFFD9C27A, 0.6f),
                    SoundEvents.CROSSBOW_SHOOT) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 9, () -> super.perform(caster, power));
                }
            }, false),
            new Weapon(7, new Kinds.Pulse("kite_slot_mystery", CONJURER, 0, 0, 7, 30f, 2.5f, List.of(new Effect(MobEffects.WEAKNESS, 100, 1)),
                    new Look(Style.IMPACT, 0xFFFFD84A, 2.5f), SoundEvents.GENERIC_EXPLODE.value()) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 7, () -> super.perform(caster, power));
                }
            }, true),
            // Bouclier : ruée en avant, protégé, puis le choc repousse tout ce qui est sur le passage
            new Weapon(8, new Kinds.Pulse("kite_slot_shield", CONJURER, 0, 0, 3.2, 5f, 2.2f, List.of(),
                    new Look(Style.IMPACT, 0xFF9FC4FF, 1.4f), SoundEvents.SHIELD_BLOCK) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    caster.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 3));
                    caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1));
                    Vec3 d = flatLook(caster);
                    late(caster, 4, () -> {
                        caster.setDeltaMovement(d.x * 1.5, 0.12, d.z * 1.5);
                        caster.hurtMarked = true;
                        caster.fallDistance = 0;
                    });
                    return late(caster, 10, () -> super.perform(caster, power));
                }
            }, false),
            // Marteau : bond de deux ou trois blocs, plongeon, le sol est fracassé à l'atterrissage
            new Weapon(9, new Kinds.Pulse("kite_slot_hammer", CONJURER, 0, 0, 3.6, 16f, 1.8f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 3)),
                    new Look(Style.IMPACT, 0xFFB0B0B8, 1.8f), SoundEvents.ANVIL_LAND) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    Vec3 d = flatLook(caster);
                    late(caster, 5, () -> {
                        caster.setDeltaMovement(d.x * 0.3, 0.66, d.z * 0.3);
                        caster.hurtMarked = true;
                        caster.fallDistance = 0;
                        slam(caster, power, d, 0);
                    });
                    return true;
                }

                /** Suit le bond : plongeon au sommet, impact dès que les pieds touchent le sol. */
                private void slam(LivingEntity caster, float power, Vec3 d, int t) {
                    NenTasks.later(1, () -> {
                        if (!caster.isAlive() || caster.isRemoved()) return;
                        caster.fallDistance = 0;
                        if (t == 8) {
                            caster.setDeltaMovement(d.x * 0.25, -1.3, d.z * 0.25);
                            caster.hurtMarked = true;
                        }
                        if ((t > 3 && caster.onGround()) || t > 40) {
                            super.perform(caster, power);
                            if (caster.level() instanceof ServerLevel lv) {
                                Vec3 at = caster.position().add(d.scale(1.6));
                                NenFx.shockwaveAt(lv, at, 4.5f, 0xFFB0B0B8);
                                NenFx.quake(lv, at, 4f);
                                lv.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 2, 0.6, 0.1, 0.6, 0);
                                lv.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                                        lv.getBlockState(caster.blockPosition().below())), at.x, at.y + 0.1, at.z, 40, 1.2, 0.2, 1.2, 0.2);
                            }
                            return;
                        }
                        slam(caster, power, d, t + 1);
                    });
                }
            }, false),
            // Bazooka sur l'épaule : un obus de Nen file en ligne droite et explose au premier bloc ou être touché
            new Weapon(10, new Kinds.Burst("kite_slot_bazooka", CONJURER, 0, 0, 28, 1, 1, 18f, List.of(), new Look(Style.ORB, 0xFFFF8A2A, 1.4f),
                    SoundEvents.GENERIC_EXPLODE.value()) {
                @Override
                public boolean perform(LivingEntity caster, float power) {
                    return late(caster, 7, () -> {
                        if (!(caster.level() instanceof ServerLevel lv)) return;
                        Vec3[] m = muzzle(caster, 1.5, 0.3, 0.12);
                        NenProjectile.shoot(caster, NenProjectile.SHELL, m[0], m[1], damagePer * power, 0xFFFF8A2A);
                        NenFx.impactAt(lv, m[0].add(m[1].scale(0.5)), 1.1f, 0xFFFFC070);
                        lv.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, m[0].x, m[0].y, m[0].z, 10, 0.2, 0.2, 0.2, 0.03);
                        lv.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 0.6f);
                    });
                }
            }, false));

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
        e.getPersistentData().remove(RELEASE_AT);
        e.getPersistentData().remove(SPIN_PICK);
        e.getPersistentData().remove(SPIN_END);
    }

    /** Le clown fait tourner la roulette : le résultat est déjà choisi, l'arme n'arrive qu'à la fin du tirage. */
    public static boolean spinning(LivingEntity e) {
        return e.getPersistentData().contains(SPIN_PICK);
    }

    /** Arme en main ou tirage en cours : plus aucun geste ordinaire. */
    public static boolean locked(LivingEntity e) {
        return armed(e) || spinning(e) || releasing(e);
    }

    /** L'arme vient d'être lancée : elle joue son geste d'attaque, puis l'objet d'avant revient dans la main. */
    public static boolean releasing(LivingEntity e) {
        var d = e.getPersistentData();
        return d.contains(RELEASE_AT) && e.level().getGameTime() < d.getLong(RELEASE_AT);
    }

    /** Durée (ticks) du geste d'attaque de chaque arme : l'objet reste en main pendant ce temps. */
    private static final int[] RELEASE_TICKS = {24, 34, 26, 30, 24, 28, 28, 24, 32, 30};
    /** Geste du corps de chaque arme (voir {@code CombatAnimClient}). */
    private static final com.evandouard.hxh.combat.CombatAnim[] ANIMS = {
            com.evandouard.hxh.combat.CombatAnim.KITE_STAFF, com.evandouard.hxh.combat.CombatAnim.KITE_SCYTHE,
            com.evandouard.hxh.combat.CombatAnim.KITE_MACE, com.evandouard.hxh.combat.CombatAnim.KITE_RIFLE,
            com.evandouard.hxh.combat.CombatAnim.KITE_SWORD, com.evandouard.hxh.combat.CombatAnim.KITE_BOW,
            com.evandouard.hxh.combat.CombatAnim.KITE_MYSTERY, com.evandouard.hxh.combat.CombatAnim.KITE_SHIELD,
            com.evandouard.hxh.combat.CombatAnim.KITE_HAMMER, com.evandouard.hxh.combat.CombatAnim.KITE_BAZOOKA};
    /** Armes qui partent aussi en frappant un mob avec (corps à corps) ; les autres, seulement par la technique ou le clic droit. */
    private static final boolean[] MELEE = {true, true, true, false, true, false, true, true, true, false};

    public static boolean melee(int n) {
        return MELEE[n];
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

    /** Le clown apparaît devant et à gauche de Kite, tourné vers lui : la roulette tourne puis s'arrête sur le numéro. */
    private static void showClown(ServerLevel lv, LivingEntity kite, int n) {
        var old = NenSummons.find(lv, NenSummons.CLOWN, kite);
        if (old != null) old.discard();
        var clown = NenSummons.spawn(lv, kite, NenSummons.CLOWN, kite, NenSummonEntity.Anchor.SHOW,
                0.72f * Math.max(0.6f, kite.getBbHeight() / 1.8f), 1.5f, 0xFFFFFFFF, SPIN_TICKS + 30);
        if (clown != null) clown.act("roll_" + (n + 1));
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

    /** Après le lancement de la technique-arme : le geste d'attaque se joue, l'arme est consommée, le menu retrouve Crazy Slots. */
    public static void afterCast(LivingEntity e, Technique t) {
        int n = weapon(e);
        if (n < 0 || WEAPONS.get(n).attack() != t) return;
        consume(e, n);
    }

    /** Geste d'attaque de l'arme (animation de l'objet + coup de bras), puis l'objet d'avant revient dans la main. */
    private static void consume(LivingEntity e, int n) {
        e.removeEffect(ModEffects.KITE_WEAPON);
        com.evandouard.hxh.stats.HunterStats.get(e).setKitValue(KEY, 0f);
        var d = e.getPersistentData();
        long until = e.level().getGameTime() + RELEASE_TICKS[n];
        d.putLong(RELEASE_AT, until);
        d.putInt(RELEASE_IDX, n);
        trigger(e, "attack", e instanceof Player ? 0 : 3);
        com.evandouard.hxh.combat.CombatAnimations.play(e, ANIMS[n]);
        NenFx.flare(e, 0.6f, 0xFFFF6FB5);
        Hatsu.select(e, Characters.KITE_CRAZY_SLOTS.id());
        NenTasks.later(RELEASE_TICKS[n], () -> {
            if (!e.isRemoved() && d.contains(RELEASE_AT) && d.getLong(RELEASE_AT) == until) restoreHand(e);
        });
    }

    /** Joue une animation de l'objet tenu (côté serveur, chez tous les clients qui voient Kite). */
    private static void trigger(LivingEntity e, String anim, int delay) {
        Runnable r = () -> {
            if (!(e.level() instanceof ServerLevel lv) || e.isRemoved()) return;
            ItemStack st = e.getMainHandItem();
            if (st.getItem() instanceof KiteWeaponItem k) {
                try {
                    k.triggerAnim(e, software.bernie.geckolib.animatable.GeoItem.getOrAssignId(st, lv), KiteWeaponItem.CONTROLLER, anim);
                } catch (UnsupportedOperationException ex) {
                    // connexion factice (tests) : rien à envoyer
                }
            }
        };
        if (delay <= 0) r.run();
        else NenTasks.later(delay, r);
    }

    private static void clearWeapon(LivingEntity e) {
        e.removeEffect(ModEffects.KITE_WEAPON);
        com.evandouard.hxh.stats.HunterStats.get(e).setKitValue(KEY, 0f);
        restoreHand(e);
    }

    // ---- l'objet en main : l'arme prend la place de ce que Kite tenait, qui revient après usage ------------------

    private static ItemStack handStack(LivingEntity e) {
        return e instanceof Player p ? p.getInventory().getItem(p.getInventory().selected) : e.getMainHandItem();
    }

    private static int slotOf(Player p) {
        return p.getPersistentData().contains(SLOT_TAG) ? p.getPersistentData().getInt(SLOT_TAG) : p.getInventory().selected;
    }

    private static ItemStack newWeapon(LivingEntity e, int n) {
        ItemStack st = new ItemStack(ModItems.KITE_WEAPONS.get(n).get());
        if (e.level() instanceof ServerLevel lv) software.bernie.geckolib.animatable.GeoItem.getOrAssignId(st, lv);
        return st;
    }

    private static boolean isWeapon(ItemStack st) {
        return st.getItem() instanceof KiteWeaponItem;
    }

    /** Retire toutes les armes de Crazy Slots de l'inventaire (et du curseur) du joueur. */
    private static boolean purge(Player p) {
        boolean any = false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (isWeapon(inv.getItem(i))) {
                inv.setItem(i, ItemStack.EMPTY);
                any = true;
            }
        if (isWeapon(p.containerMenu.getCarried())) {
            p.containerMenu.setCarried(ItemStack.EMPTY);
            any = true;
        }
        return any;
    }

    /** Garde de côté l'objet tenu, puis place l'arme dans la main. */
    private static void giveWeapon(LivingEntity e, int n) {
        var d = e.getPersistentData();
        if (!d.contains(PREV)) { // pas d'écrasement si une arme remplace une autre : on garde le premier objet
            CompoundTag t = new CompoundTag();
            ItemStack cur = handStack(e);
            if (!cur.isEmpty() && !isWeapon(cur)) t.put("stack", cur.save(e.registryAccess()));
            d.put(PREV, t);
        }
        ItemStack w = newWeapon(e, n);
        if (e instanceof Player p) {
            purge(p);
            p.getInventory().setItem(slotOf(p), w);
        } else {
            e.setItemSlot(EquipmentSlot.MAINHAND, w);
            if (e instanceof net.minecraft.world.entity.Mob m) m.setDropChance(EquipmentSlot.MAINHAND, 0f);
        }
    }

    private static ItemStack takePrev(LivingEntity e) {
        var d = e.getPersistentData();
        if (!d.contains(PREV)) return ItemStack.EMPTY;
        CompoundTag t = d.getCompound(PREV);
        d.remove(PREV);
        return t.contains("stack") ? ItemStack.parse(e.registryAccess(), t.get("stack")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
    }

    /** L'arme s'en va, l'objet d'avant revient dans la main. */
    private static void restoreHand(LivingEntity e) {
        var d = e.getPersistentData();
        d.remove(RELEASE_AT);
        d.remove(RELEASE_IDX);
        ItemStack prev = takePrev(e);
        if (e instanceof Player p) {
            int slot = slotOf(p);
            purge(p);
            var inv = p.getInventory();
            if (!prev.isEmpty()) {
                if (inv.getItem(slot).isEmpty()) inv.setItem(slot, prev);
                else if (!inv.add(prev)) p.drop(prev, false);
            }
        } else if (isWeapon(e.getMainHandItem()) || e.getMainHandItem().isEmpty()) {
            e.setItemSlot(EquipmentSlot.MAINHAND, prev);
        } else if (!prev.isEmpty()) {
            e.spawnAtLocation(prev);
        }
    }

    /** Pendant que l'arme est tenue (ou joue son geste) : elle ne quitte pas la case choisie, rien d'autre n'y prend sa place. */
    private static void enforce(ServerPlayer sp) {
        int n = armed(sp) ? weapon(sp) : sp.getPersistentData().getInt(RELEASE_IDX);
        var inv = sp.getInventory();
        int slot = slotOf(sp);
        ItemStack in = inv.getItem(slot);
        boolean ok = in.getItem() instanceof KiteWeaponItem k && k.index() == n;
        int copies = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (isWeapon(inv.getItem(i))) copies++;
        if (ok && copies == 1 && !isWeapon(sp.containerMenu.getCarried())) return;
        ItemStack displaced = ok ? ItemStack.EMPTY : in.copy();
        ItemStack keep = ok ? in : newWeapon(sp, n);
        purge(sp);
        if (!displaced.isEmpty() && !isWeapon(displaced) && !inv.add(displaced)) sp.drop(displaced, false);
        inv.setItem(slot, keep);
    }

    /** Met l'arme {@code n} en main : elle y reste jusqu'à ce qu'on s'en serve. */
    public static void arm(LivingEntity kite, int n) {
        var data = com.evandouard.hxh.stats.HunterStats.get(kite);
        data.setKitValue(KEY, n + 1);
        data.setSelected(0); // le menu ne contient plus que l'arme
        kite.addEffect(new MobEffectInstance(ModEffects.KITE_WEAPON, MobEffectInstance.INFINITE_DURATION, n, false, false, false));
        if (kite instanceof Player p) kite.getPersistentData().putInt(SLOT_TAG, p.getInventory().selected);
        kite.getPersistentData().remove(RELEASE_AT);
        giveWeapon(kite, n);
        trigger(kite, "appear", 3);
    }

    /** Se sert aussitôt de l'arme (mobs) en la consommant. @return false s'il n'y en a pas */
    public static boolean fire(LivingEntity kite) {
        return weapon(kite) >= 0 && useNow(kite, 1f);
    }

    /** Lance la technique de l'arme en main sans passer par le menu (mobs). @return le résultat de la technique */
    public static boolean useNow(LivingEntity kite, float power) {
        int n = weapon(kite);
        if (n < 0) return false;
        consume(kite, n);
        WEAPONS.get(n).attack().perform(kite, power);
        return true;
    }

    /** Sert à un mob : l'arme tirée apparaît dans sa main et part aussitôt. */
    public static boolean mobUse(LivingEntity kite, int n, float power) {
        arm(kite, n);
        int w = weapon(kite);
        consume(kite, w);
        return WEAPONS.get(w).attack().perform(kite, power);
    }

    /**
     * Joueur : se sert de l'arme en main (clic droit, ou coup sur un mob pour le corps à corps), exactement comme avec la touche de
     * technique. @return null si lancée, sinon la clé du refus
     */
    @org.jetbrains.annotations.Nullable
    public static String use(Player p) {
        int n = weapon(p);
        if (n < 0 || releasing(p)) return "message.hxh.kite_weapon_locked";
        return Hatsu.castTechnique(p, WEAPONS.get(n).attack());
    }

    /** Message court quand un geste est refusé à cause de l'arme (pas plus d'un par seconde). */
    private static void warn(Player p) {
        if (p.level().getGameTime() % 20 == 0 && p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.translatable("message.hxh.kite_weapon_locked").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    private static void useOrWarn(Player p) {
        if (p.level().isClientSide || !(p instanceof ServerPlayer sp)) return;
        String refusal = use(sp);
        if (refusal != null) sp.displayClientMessage(Component.translatable(refusal).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    public static void register(IEventBus bus) {
        // Pas de minage, pas de pose, pas d'objet : la seule chose à faire de l'arme est de s'en servir
        bus.addListener(PlayerInteractEvent.LeftClickBlock.class, e -> lock(e.getEntity(), e));
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getHand() == InteractionHand.MAIN_HAND && armed(e.getEntity())) useOrWarn(e.getEntity());
            lock(e.getEntity(), e);
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getHand() == InteractionHand.MAIN_HAND && armed(e.getEntity())) useOrWarn(e.getEntity());
            lock(e.getEntity(), e);
        });
        bus.addListener(BlockEvent.BreakEvent.class, e -> {
            if (locked(e.getPlayer())) e.setCanceled(true);
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getEntity() instanceof Player p && locked(p)) e.setCanceled(true);
        });
        // L'arme n'existe qu'en main : impossible de la jeter (aucune entité-objet), de la ranger dans un coffre ou de la poser dans un cadre
        bus.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            if (e.getEntity() instanceof ItemEntity ie && isWeapon(ie.getItem())) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (locked(e.getEntity()) && isWeapon(e.getEntity().getItemInHand(e.getHand()))) {
                e.setCancellationResult(net.minecraft.world.InteractionResult.PASS);
                e.setCanceled(true);
            }
        });
        // Bouclier en main : il arrête les projectiles (flèches, balles, boules de feu), comme un bouclier tenu
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent.class, e -> {
            LivingEntity v = e.getEntity();
            if (v.level().isClientSide || !armed(v) || !WEAPONS.get(weapon(v)).attack().id().equals("kite_slot_shield")) return;
            if (e.getSource().is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)) {
                e.setCanceled(true);
                v.level().playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.SHIELD_BLOCK, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
            }
        });
        // Coup fatal : la volonté de survivre de Kite
        bus.addListener(net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class, e -> {
            if (!e.getEntity().level().isClientSide && surviveFatal(e.getEntity())) e.setCanceled(true);
        });
        // Mort avec l'arme en main : l'arme ne tombe pas, ce qu'on tenait avant tombe à sa place
        bus.addListener(LivingDropsEvent.class, e -> {
            LivingEntity v = e.getEntity();
            e.getDrops().removeIf(it -> isWeapon(it.getItem()));
            if (v.getPersistentData().contains(PREV)) {
                ItemStack prev = takePrev(v);
                if (!prev.isEmpty()) e.getDrops().add(new ItemEntity(v.level(), v.getX(), v.getY(), v.getZ(), prev));
                v.getPersistentData().remove(RELEASE_AT);
                v.getPersistentData().remove(RELEASE_IDX);
            }
        });
        // Un coup donné à la main : c'est l'arme qui frappe (corps à corps) ; sinon rien, pas de coup de poing
        bus.addListener(AttackEntityEvent.class, e -> {
            Player p = e.getEntity();
            if (!locked(p)) return;
            e.setCanceled(true);
            if (armed(p) && !releasing(p) && MELEE[weapon(p)]) useOrWarn(p);
            else warn(p);
        });
        // La case de la barre reste celle où l'arme est sortie ; l'arme ne bouge pas de sa case
        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            if (spinning(sp)) tickSpin(sp);
            if (!armed(sp) && com.evandouard.hxh.stats.HunterStats.get(sp).kitValue(KEY) > 0) // mort ou effet perdu : plus d'arme au menu
                com.evandouard.hxh.stats.HunterStats.get(sp).setKitValue(KEY, 0f);
            if (armed(sp) || releasing(sp)) {
                enforce(sp);
                for (var slot : sp.containerMenu.slots) // ni coffre, ni grille de fabrication : l'arme ne quitte pas l'inventaire
                    if (slot.container != sp.getInventory() && isWeapon(slot.getItem())) slot.set(ItemStack.EMPTY);
            }
            else if (sp.tickCount % 10 == 0 && (sp.getPersistentData().contains(PREV) || sp.getPersistentData().contains(RELEASE_AT))) restoreHand(sp);
            else if (sp.tickCount % 20 == 0 && purge(sp)) sp.getPersistentData().remove(PREV); // arme égarée (mort sans perte d'inventaire…)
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
        if (!(e instanceof PlayerInteractEvent.RightClickBlock || e instanceof PlayerInteractEvent.RightClickItem)) warn(p);
    }
}
