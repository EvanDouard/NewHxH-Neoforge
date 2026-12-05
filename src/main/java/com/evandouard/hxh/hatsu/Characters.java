package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.hatsu.Techniques.Effect;
import com.evandouard.hxh.hatsu.Techniques.Look;
import com.evandouard.hxh.hatsu.Techniques.Style;
import com.evandouard.hxh.nen.Targeting;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.evandouard.hxh.data.NenType.*;
import static com.evandouard.hxh.hatsu.Techniques.register;

/**
 * Techniques et passifs des personnages de la fiche {@code docs/hatsu-et-techniques.md} qui n'ont pas besoin d'un
 * système à part (Netero, Biscuit, Feitan, Phinks, Shalnark, Knov, Knuckle, Shaiapouf, Chrollo ont leur classe).
 * Première version jouable : formes dessinées existantes ; les rendus sur mesure viendront ensuite.
 */
public final class Characters {
    private Characters() {}

    private static Passive passive(String id) {
        return new Passive(id, true);
    }

    private static HunterData data(LivingEntity e) {
        return HunterStats.get(e);
    }

    // =====================================================================
    // Pariston (Spécialisation*)
    // =====================================================================
    /** Charisme : un monstre qui le prend pour cible a une chance sur trois de l'oublier (toutes les 3 s). */
    public static final Passive PARISTON_CHARISMA = new Passive("pariston_charisma", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 60 != 0) return;
            for (Mob m : owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(16), m -> m.getTarget() == owner)) {
                if (owner.getRandom().nextInt(3) == 0 && m.getLastHurtByMob() != owner) m.setTarget(null);
            }
        }

        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            // Dette d'amour : la moitié des coups d'un débiteur lui revient
            if (source.getEntity() instanceof LivingEntity attacker && LoveDebt.owes(attacker, owner)) {
                Kinds.hurt(owner, attacker, amount * 0.5f);
                NenFx.impactOn(owner, attacker, 0.8f, NenFx.HISOKA);
            }
            return amount;
        }
    };

    /** Dette d'amour : la cible marquée (10 s) rend la moitié des coups qu'elle lui porte. */
    static final class LoveDebt {
        static final String KEY = "hxh_love_debt";

        static boolean owes(LivingEntity debtor, LivingEntity creditor) {
            var t = debtor.getPersistentData();
            return t.hasUUID(KEY) && t.getUUID(KEY).equals(creditor.getUUID()) && t.getLong(KEY + "_until") > debtor.level().getGameTime();
        }
    }

    public static final Technique PARISTON_LOVE_DEBT = register(new Technique("pariston_love_debt", SPECIALIST, 25, 300) {
        @Override
        public double aiRange() {
            return 10;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "10.0");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 10, 0.9);
            if (t == null) return false;
            t.getPersistentData().putUUID(LoveDebt.KEY, caster.getUUID());
            t.getPersistentData().putLong(LoveDebt.KEY + "_until", caster.level().getGameTime() + Math.round(200 * power));
            NenFx.mark(caster, t, NenFx.HISOKA, Math.round(200 * power));
            NenFx.impactOn(caster, t, 1f, NenFx.HISOKA);
            if (caster.level() instanceof ServerLevel lv) NenFx.sprite(lv, NenFx.Sprite.HEART, t, t.position(), 0.9f, NenFx.HISOKA, Math.round(200 * power));
            Kinds.sound(t, SoundEvents.AMETHYST_BLOCK_CHIME);
            return true;
        }
    });

    // =====================================================================
    // Ging (Émission*)
    // =====================================================================
    /** Archéologue : indique le coffre le plus proche (24 blocs) toutes les 10 s. */
    public static final Passive GING_ARCHAEOLOGIST = new Passive("ging_archaeologist", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (!(owner instanceof Player p) || owner.tickCount % 200 != 0) return;
            BlockPos at = owner.blockPosition(), best = null;
            double bestD = Double.MAX_VALUE;
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-24, -8, -24), at.offset(24, 8, 24))) {
                var st = owner.level().getBlockState(q);
                if (!st.is(Blocks.CHEST) && !st.is(Blocks.BARREL) && !st.is(Blocks.TRAPPED_CHEST)) continue;
                double d = q.distSqr(at);
                if (d < bestD) {
                    bestD = d;
                    best = q.immutable();
                }
            }
            if (best != null) p.displayClientMessage(Component.translatable("message.hxh.ging_chest",
                    (int) Math.sqrt(bestD), best.getX(), best.getY(), best.getZ()).withStyle(ChatFormatting.GOLD), true);
        }
    };

    /** Clé des données persistantes : dernière technique vue par Ging (copiable). */
    public static final String GING_SEEN = "hxh_ging_seen";

    /** Un lanceur vient d'utiliser une technique : les Ging à 16 blocs la retiennent. */
    public static void observe(LivingEntity caster, Technique technique) {
        if (!gingCanImitate(technique)) return;
        // Archéologue : Ging imite les frappes qu'il vient de recevoir (ce tick-ci, de ce lanceur)
        for (LivingEntity e : Targeting.around(caster, 16))
            if ("ging".equals(data(e).kit()) && e.getLastHurtByMob() == caster && e.tickCount - e.getLastHurtByMobTimestamp() <= 1)
                e.getPersistentData().putString(GING_SEEN, technique.id());
    }

    /**
     * Ging n'imite que le Nen pur ({@link TechniqueCategory#PURE_NEN} : Jajanken, ondes, boules d'aura…), jamais une
     * technique qui repose sur une propriété, un objet ou une règle propre à son porteur, ni un ultime.
     */
    public static boolean gingCanImitate(Technique t) {
        if (t.needsNoNen() || t.isUltimate() || t.id().startsWith("ging_")) return false;
        return t.kind() == TechniqueCategory.PURE_NEN;
    }

    /** Une copie de Ging frappe un peu moins fort que l'original. */
    public static final float GING_COPY_POWER = 0.8f;

    /**
     * Copies permanentes de Ging, rangées dans ses valeurs de kit : {@code ging_perm_<code>} (copie gardée) et
     * {@code ging_ban_<code>} (copie oubliée et mise sur liste noire : Copie ne la reprend plus).
     */
    public static final String GING_PERM = "ging_perm_", GING_BAN = "ging_ban_";

    /** Nombre de copies que Ging garde selon son niveau de Nen : 2 au début, jusqu'à 8. */
    public static int gingMaxCopies(int nenLevel) {
        return nenLevel >= 80 ? 8 : nenLevel >= 60 ? 6 : nenLevel >= 40 ? 4 : 2;
    }

    /** Techniques copiées de façon permanente par Ging (vide pour un autre personnage). */
    public static List<Technique> gingCopies(com.evandouard.hxh.data.HunterData d) {
        if (!"ging".equals(d.kit())) return List.of();
        List<Technique> out = new java.util.ArrayList<>();
        for (String k : new java.util.TreeSet<>(d.kitKeys()))
            if (k.startsWith(GING_PERM)) {
                Technique t = Techniques.byCode(Integer.parseInt(k.substring(GING_PERM.length())));
                if (t != null) out.add(t);
            }
        return out;
    }

    public static boolean gingHasCopy(com.evandouard.hxh.data.HunterData d, Technique t) {
        return t != null && "ging".equals(d.kit()) && d.kitValue(GING_PERM + Techniques.code(t.id())) > 0;
    }

    public static boolean gingBanned(com.evandouard.hxh.data.HunterData d, Technique t) {
        return d.kitValue(GING_BAN + Techniques.code(t.id())) > 0;
    }

    /** Ging oublie une copie et la met sur liste noire ; {@code ban = false} la retire de la liste noire. */
    public static boolean gingForget(com.evandouard.hxh.data.HunterData d, Technique t, boolean ban) {
        if (t == null || !"ging".equals(d.kit())) return false;
        int code = Techniques.code(t.id());
        if (!ban) {
            boolean was = d.kitValue(GING_BAN + code) > 0;
            d.setKitValue(GING_BAN + code, 0);
            return was;
        }
        boolean had = d.kitValue(GING_PERM + code) > 0;
        d.setKitValue(GING_PERM + code, 0);
        d.setKitValue(GING_BAN + code, 1);
        return had;
    }

    /**
     * Copie : la dernière frappe simple reçue entre pour de bon dans la liste des techniques de Ging (2 copies au
     * début, jusqu'à 8). Une copie oubliée (liste noire) n'est plus reprise.
     */
    public static final Technique GING_COPY = register(new Technique("ging_copy", EMITTER, 20, 200) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.copy");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            Technique seen = Techniques.get(caster.getPersistentData().getString(GING_SEEN));
            var d = data(caster);
            String refusal = seen == null || !seen.implemented() || !gingCanImitate(seen) ? "message.hxh.ging_nothing"
                    : gingBanned(d, seen) ? "message.hxh.ging_banned"
                    : gingHasCopy(d, seen) ? "message.hxh.ging_known"
                    : gingCopies(d).size() >= gingMaxCopies(d.nenLevel()) ? "message.hxh.ging_full" : null;
            if (refusal != null) {
                if (caster instanceof Player p) p.displayClientMessage(seen == null ? Component.translatable(refusal)
                        : Component.translatable(refusal, Component.translatable(seen.translationKey())), true);
                return false;
            }
            d.setKitValue(GING_PERM + Techniques.code(seen.id()), 1);
            NenFx.flare(caster, 1f, 0xFF7FB8FF);
            if (caster instanceof Player p) p.displayClientMessage(Component.translatable("message.hxh.ging_copied",
                    Component.translatable(seen.translationKey()), gingCopies(d).size(), gingMaxCopies(d.nenLevel())), true);
            return true;
        }
    }).requiresNenLevel(20);

    public static final Technique GING_EMISSION_PUNCH = register(new Techniques.Strike("ging_emission_punch", EMITTER, 20, 80,
            10, 0.95, 7f, 1.2f, List.of(), new Look(Style.WARP_FIST, 0xFFFFE060, 1.4f), SoundEvents.PLAYER_ATTACK_KNOCKBACK));

    // =====================================================================
    // Cheadle (Manipulation*)
    // =====================================================================
    /** Secrétaire : recharges −10 % (appliqué par {@link Hatsu#cast}). */
    public static final Passive CHEADLE_SECRETARY = passive("cheadle_secretary");

    /** Règlement : zone de 8 blocs, 8 s : les ennemis ralentis et incapables de se téléporter. */
    public static final Technique CHEADLE_RULES = register(new Technique("cheadle_rules", MANIPULATOR, 35, 500) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.area", "8");
        }

        @Override
        public double aiRange() {
            return 8;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            Vec3 c = caster.position();
            int pulses = 4;
            for (int i = 0; i < pulses; i++) {
                NenTasks.later(i * 40, () -> {
                    if (!(caster.level() instanceof ServerLevel level)) return;
                    NenFx.shockwaveAt(level, c.add(0, 0.1, 0), 8f, 0xFFE8E0C8);
                    for (LivingEntity t : Kinds.enemiesAround(caster, c.add(0, 1, 0), 8)) {
                        t.addEffect(Kinds.quiet(MobEffects.MOVEMENT_SLOWDOWN, 45, 1), caster);
                        t.getPersistentData().putLong(RULES_KEY, level.getGameTime() + 45);
                    }
                });
            }
            Kinds.sound(caster, SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
    }).requiresNenLevel(10);

    /** Données persistantes : tick jusqu'auquel l'entité ne peut pas se téléporter (Règlement). */
    public static final String RULES_KEY = "hxh_no_teleport_until";

    // =====================================================================
    // Botobai (Renforcement*)
    // =====================================================================
    /** Vétéran : résiste au recul ; tant que ses PV sont hauts (70 % ou plus), bonus de résistance et de puissance. */
    public static final Passive BOTOBAI_VETERAN = new Passive("botobai_veteran", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0) return;
            var kb = owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
            if (kb != null && kb.getModifier(VETERAN_KB) == null)
                kb.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(VETERAN_KB, 0.5,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            // En bonne santé (au moins 70 % de vie) : résistance et puissance
            if (owner.getHealth() >= owner.getMaxHealth() * 0.7f) {
                owner.addEffect(Kinds.quiet(MobEffects.DAMAGE_RESISTANCE, 60, 0));
                owner.addEffect(Kinds.quiet(MobEffects.DAMAGE_BOOST, 60, 0));
            }
        }
    };
    static final net.minecraft.resources.ResourceLocation VETERAN_KB = com.evandouard.hxh.HxHMod.id("botobai_veteran");

    public static final Technique BOTOBAI_PRESSURE = register(new Kinds.Pulse("botobai_pressure", ENHANCER, 30, 240,
            6, 3f, 0.3f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), new Effect(MobEffects.WEAKNESS, 80, 0)),
            new Look(Style.IMPACT, 0xFF9A9A9A, 1f), SoundEvents.RAVAGER_ROAR));

    // =====================================================================
    // Menchi (Transformation*)
    // =====================================================================
    /** Gastronome : la nourriture rassasie deux fois plus (appliqué à la fin d'un repas). */
    public static final Passive MENCHI_GASTRONOME = passive("menchi_gastronome");

    public static final Technique MENCHI_GOURMET_MEAL = register(new Kinds.AllyBuff("menchi_gourmet_meal", TRANSMUTER, 30, 600,
            6, 4f, List.of(new Effect(MobEffects.REGENERATION, 200, 1), new Effect(MobEffects.SATURATION, 20, 1),
            new Effect(MobEffects.DAMAGE_BOOST, 400, 0)),
            new Look(Style.FLARE, 0xFFFFB347, 1f), SoundEvents.GENERIC_EAT));

    // =====================================================================
    // Bushidora (Renforcement*)
    // =====================================================================
    public static final Passive BUSHIDORA_SWORDSMAN = new Passive("bushidora_swordsman", true) {
        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            return owner.getMainHandItem().getItem() instanceof SwordItem ? amount * 1.2f : amount;
        }
    };

    public static final Technique BUSHIDORA_AURA_BLADE = register(new Kinds.Sweep("bushidora_aura_blade", ENHANCER, 25, 120,
            6, 70, 9f, 0.6f, 0xFF6FA8FF, SoundEvents.PLAYER_ATTACK_SWEEP));

    // =====================================================================
    // Tsezguerra (Renforcement*)
    // =====================================================================
    /** Meneur : les alliés à 8 blocs gagnent Force I, et il peut sauter en l'air (1 saut de plus par tranche de 20 de Volonté, 5 au plus). */
    public static final Passive TSEZGUERRA_LEADER = new Passive("tsezguerra_leader", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.onGround()) owner.getPersistentData().putInt("hxh_air_jumps", 0);
            if (owner.tickCount % 40 != 0) return;
            for (LivingEntity e : Targeting.around(owner, 8))
                if (Kinds.isAlly(owner, e)) e.addEffect(Kinds.quiet(MobEffects.DAMAGE_BOOST, 60, 0), owner);
        }
    };

    /** Nombre de sauts en l'air permis (Meneur) : 1 + Volonté / 20, 5 au plus. */
    public static int airJumpsAllowed(LivingEntity e) {
        return Math.min(5, 1 + HunterStats.get(e).level(com.evandouard.hxh.data.Stat.WILLPOWER) / 20);
    }

    /** Saut en l'air demandé par le client (ou l'IA) : accordé aux porteurs du Meneur, dans la limite permise. @return vrai si le saut a eu lieu */
    public static boolean airJump(LivingEntity e) {
        if (!"tsezguerra".equals(HunterStats.get(e).kit()) || e.onGround() || e.isInWater() || e.isPassenger()) return false;
        int used = e.getPersistentData().getInt("hxh_air_jumps");
        if (used >= airJumpsAllowed(e)) return false;
        e.getPersistentData().putInt("hxh_air_jumps", used + 1);
        net.minecraft.world.phys.Vec3 v = e.getDeltaMovement();
        e.setDeltaMovement(v.x, 0.55, v.z);
        e.hurtMarked = true;
        e.resetFallDistance();
        NenFx.flare(e, 0.5f, NenFx.ENHANCER);
        return true;
    }

    public static final Technique TSEZGUERRA_CHARGED_STRIKE = register(new Techniques.Strike("tsezguerra_charged_strike", ENHANCER,
            25, 160, 3.5, 0.85, 13f, 1.6f, List.of(), new Look(Style.IMPACT, NenFx.ENHANCER, 2f), SoundEvents.PLAYER_ATTACK_STRONG));

    // =====================================================================
    // Zoldyck : Silva, Zeno, Kalluto
    // =====================================================================
    /** Grande boule : Silva forme vite (1 s) une grosse boule d'aura et la propulse ; comme la Pierre, sans creuser. */
    public static final Technique SILVA_GREAT_ORB = register(new Techniques.ChargedOrb("silva_great_orb", EMITTER, 10, 160,
            4f, 20, 8f, 10f, 0.3f, 0xFF9A5AE0));

    public static final Technique SILVA_EXPLOSIVE_ORBS = register(new Kinds.Burst("silva_explosive_orbs", EMITTER, 35, 200,
            16, 3, 6, 6f, List.of(), new Look(Style.ORB, 0xFF9A5AE0, 1.2f), SoundEvents.GENERIC_EXPLODE.value()));

    /** Tête de dragon : le dragon file de la main de Zeno jusqu'à la cible (14 blocs), puis la frappe. */
    public static final Technique ZENO_DRAGON_HEAD = register(new Technique("zeno_dragon_head", EMITTER, 30, 160) {
        @Override
        public double aiRange() {
            return 14;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "14.0");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!(caster.level() instanceof ServerLevel level)) return false;
            LivingEntity t = Targeting.inFront(caster, 14, 0.93);
            Vec3 end = t != null ? t.getBoundingBox().getCenter() : caster.getEyePosition().add(caster.getLookAngle().scale(14));
            NenFx.sprite(level, NenFx.Sprite.DRAGON, caster, end, 2.6f, NenFx.GOLD, 16);
            Kinds.sound(caster, SoundEvents.ENDER_DRAGON_GROWL);
            if (t == null) return false;
            NenTasks.later(8, () -> {
                if (!t.isAlive()) return;
                Kinds.hurt(caster, t, 10f * power);
                t.knockback(1.4 * power, caster.getX() - t.getX(), caster.getZ() - t.getZ());
                // les mâchoires le retiennent un instant
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 4, false, false, true), caster);
                NenFx.impactAt(level, t.getBoundingBox().getCenter(), 1.6f, NenFx.GOLD);
            });
            return true;
        }
    });

    public static final Technique ZENO_DRAGON_DIVE = register(new Kinds.Rain("zeno_dragon_dive", EMITTER, 60, 600,
            14, 5, 16, 40, 5f, NenFx.GOLD, SoundEvents.ENDER_DRAGON_FLAP).withSprites(NenFx.Sprite.DRAGON_DIVE, null)).requiresNenLevel(30);

    public static final Technique KALLUTO_PAPER_DANCE = register(new Kinds.Storm("kalluto_paper_dance", MANIPULATOR, 35, 300,
            7, 45, 6, 6, 2.5f, List.of(), 0xFFF5F0E6, SoundEvents.BOOK_PAGE_TURN).withSprite(NenFx.Sprite.PAPER));

    // =====================================================================
    // Brigade Fantôme : Nobunaga, Uvogin, Franklin, Machi, Shizuku, Pakunoda, Neon
    // =====================================================================
    /** En permanent (4 blocs) : les ennemis tout proches brillent. */
    public static final Passive NOBUNAGA_EN = new Passive("nobunaga_en", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0) return;
            for (LivingEntity e : Targeting.around(owner, 4))
                if (!Kinds.isAlly(owner, e)) NenFx.mark(owner, e, NenFx.WHITE, 30);
        }
    };

    public static final Technique NOBUNAGA_IAI = register(new Kinds.Pulse("nobunaga_iai", ENHANCER, 25, 140,
            4, 12f, 0.2f, List.of(), new Look(Style.SLASH, NenFx.WHITE, 1.4f), SoundEvents.PLAYER_ATTACK_SWEEP) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            return super.perform(caster, power * iaiBonus(data(caster)));
        }
    });

    /** Iai de Nobunaga : +10 % de dégâts par bloc d'En au-delà de son plafond de 4 blocs. */
    public static float iaiBonus(com.evandouard.hxh.data.HunterData d) {
        double surplus = com.evandouard.hxh.nen.NenSenses.naturalEnRadius(d) - com.evandouard.hxh.nen.NenSenses.NOBUNAGA_EN_MAX;
        return 1f + (float) Math.max(0, surplus) * 0.1f;
    }

    /** Coupe instantanée : un coup de sabre sec et très rapide devant soi. */
    public static final Technique NOBUNAGA_QUICK_CUT = register(new Techniques.Strike("nobunaga_quick_cut", ENHANCER,
            15, 60, 3.5, 0.85, 9f, 0.4f, List.of(), new Look(Style.SLASH, NenFx.WHITE, 1.2f), SoundEvents.PLAYER_ATTACK_SWEEP));

    /** Posture du samouraï : immobile et concentré, Résistance et Force pendant 8 s. */
    public static final Technique NOBUNAGA_STANCE = register(new Techniques.SelfBuff("nobunaga_stance", ENHANCER, 20, 300,
            List.of(new Effect(MobEffects.DAMAGE_RESISTANCE, 160, 0), new Effect(MobEffects.DAMAGE_BOOST, 160, 0)),
            new Look(Style.FLARE, NenFx.WHITE, 1f), SoundEvents.ARMOR_EQUIP_IRON.value()));

    /** Pas du sabreur : fente rapide, Vitesse III pendant 4 s. */
    public static final Technique NOBUNAGA_SWORD_STEP = register(new Techniques.SelfBuff("nobunaga_sword_step", ENHANCER, 15, 200,
            List.of(new Effect(MobEffects.MOVEMENT_SPEED, 80, 2)),
            new Look(Style.FLARE, NenFx.WHITE, 0.8f), SoundEvents.PLAYER_ATTACK_SWEEP));

    /** Corps d'acier : dégâts physiques −25 %. */
    public static final Passive UVOGIN_IRON_BODY = new Passive("uvogin_iron_body", true) {
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            return source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.IS_FIRE) ? amount : amount * 0.75f;
        }
    };

    /**
     * Big Bang Impact : on charge le poing (jusqu'à 2 s) ; relâché, il frappe le sol devant Uvogin. Selon la charge, le
     * coup détruit plus ou moins autour de l'impact (cratère de 1 à 6 blocs, si la règle de destruction le permet),
     * fait plus de dégâts et projette plus loin.
     */
    public static final Technique UVOGIN_BIG_BANG_IMPACT = register(new HeldStrike("uvogin_big_bang_impact", ENHANCER, 30, 400, 40, NenFx.ENHANCER) {
        @Override
        public double aiRange() {
            return 4;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.charge_strike", "4");
        }

        @Override
        protected void strike(LivingEntity caster, float power, float charge) {
            if (!(caster.level() instanceof ServerLevel level)) return;
            LivingEntity t = Targeting.inFront(caster, 4, 0.8);
            Vec3 at = t != null ? t.position() : Kinds.aimPoint(caster, 3.5);
            float radius = 1f + 5f * charge;
            NenFx.quake(level, at, 3f + 5f * charge);
            NenFx.impactAt(level, at.add(0, 0.8, 0), 2f + 3f * charge, NenFx.ENHANCER);
            NenFx.shockwaveAt(level, at.add(0, 0.2, 0), 2f + 6f * charge, NenFx.ENHANCER);
            Kinds.sound(caster, SoundEvents.GENERIC_EXPLODE.value());
            // cratère selon la charge
            if (com.evandouard.hxh.HxHGameRules.canDestroy(level) && charge > 0.15f) {
                net.minecraft.core.BlockPos c = net.minecraft.core.BlockPos.containing(at.add(0, -0.5, 0));
                int ir = (int) Math.ceil(radius);
                for (net.minecraft.core.BlockPos p : net.minecraft.core.BlockPos.betweenClosed(c.offset(-ir, -ir, -ir), c.offset(ir, ir, ir))) {
                    double d = Math.sqrt(p.distSqr(c));
                    if (d > radius || p.getY() > c.getY() + 1 + radius * 0.4) continue;
                    if (d > radius - 1 && level.random.nextFloat() < 0.4f) continue;
                    var st = level.getBlockState(p);
                    if (st.isAir() || level.getBlockEntity(p) != null) continue;
                    float hard = st.getDestroySpeed(level, p);
                    if (hard >= 0 && hard <= 50) level.destroyBlock(p, false, caster);
                }
            }
            for (LivingEntity e : Kinds.enemiesAround(caster, at, 1.5 + 3 * charge)) {
                Kinds.hurt(caster, e, (10f + 18f * charge) * power);
                e.knockback((1 + 2 * charge) * power, caster.getX() - e.getX(), caster.getZ() - e.getZ());
            }
            if (t != null) com.evandouard.hxh.combat.Impacts.land(caster, t,
                    charge > 0.8f ? com.evandouard.hxh.combat.Impacts.Tier.DEVASTATING
                            : charge > 0.4f ? com.evandouard.hxh.combat.Impacts.Tier.HEAVY : com.evandouard.hxh.combat.Impacts.Tier.MEDIUM, () -> {});
        }
    }).requiresNenLevel(20);

    public static final Passive FRANKLIN_STURDY = new Passive("franklin_sturdy", true) {
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            return amount * 0.85f;
        }
    };

    public static final Technique FRANKLIN_DOUBLE_MACHINE_GUN = register(new Kinds.Burst("franklin_double_machine_gun", EMITTER,
            40, 300, 18, 10, 2, 2.2f, List.of(), new Look(Style.ORB, NenFx.EMITTER, 0.6f), SoundEvents.FIREWORK_ROCKET_BLAST));

    /** Tir concentré : une seule balle d'aura, fine et lourde (24 blocs). */
    public static final Technique FRANKLIN_FOCUSED_SHOT = register(new Kinds.Beam("franklin_focused_shot", EMITTER, 25, 160,
            24, 0.5, 14f, NenFx.EMITTER, SoundEvents.FIREWORK_ROCKET_BLAST)).requiresNenLevel(10);

    /** Garde royal : vitesse +20 %, aura qui remonte plus vite (+1,5 par seconde) et résistance physique de 10 %. */
    public static final Passive PITOU_ROYAL_GUARD = new Passive("pitou_royal_guard", true) {
        @Override
        public void tick(LivingEntity owner) {
            Specials.setModifier(owner, net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, com.evandouard.hxh.HxHMod.id("pitou_royal_guard"),
                    0.2, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (owner.tickCount % 20 == 0) {
                var d = data(owner);
                d.setAura(Math.min(d.auraMax(), d.aura() + 1.5f));
            }
        }

        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            return source.is(DamageTypeTags.BYPASSES_ARMOR) ? amount : amount * 0.9f;
        }
    };

    /**
     * Régénération cellulaire de Pouf : il reconstitue son corps (1 PV par seconde, 2 hors combat) tant qu'il lui
     * reste plus d'un dixième de sa vie — en dessous, ses cellules sont trop atteintes.
     */
    public static final Passive POUF_CELL_REGEN = new Passive("pouf_cell_regen", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0 || owner.getHealth() >= owner.getMaxHealth()) return;
            if (owner.getHealth() <= owner.getMaxHealth() * 0.1f) return;
            boolean fighting = owner.getLastHurtByMob() != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100;
            owner.heal(fighting ? 1f : 2f);
        }
    };

    /** Pitou est tombée une fois : Terpsichora anime son corps (plus de Hatsu, stats renforcées). */
    public static final String POST_MORTEM = "hxh_pitou_post_mortem";

    /**
     * Nen post mortem de Pitou : à sa première mort, Terpsichora reprend son corps, pleine vie et plus redoutable
     * (Force, Vitesse, Résistance) ; il faut l'abattre une seconde fois. Renvoie vrai si la mort est annulée.
     */
    public static boolean pitouPostMortem(LivingEntity pitou) {
        if (!"neferpitou".equals(data(pitou).kit()) || pitou.getPersistentData().getBoolean(POST_MORTEM)) return false;
        pitou.getPersistentData().putBoolean(POST_MORTEM, true);
        pitou.setHealth(pitou.getMaxHealth());
        pitou.removeAllEffects();
        pitou.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_BOOST, 6000, 0));
        pitou.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6000, 0));
        pitou.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 6000, 0));
        if (pitou.level() instanceof net.minecraft.server.level.ServerLevel level) {
            NenFx.flare(pitou, 2f, NenFx.SPECIALIST);
            level.playSound(null, pitou.getX(), pitou.getY(), pitou.getZ(), SoundEvents.WITHER_SPAWN,
                    net.minecraft.sounds.SoundSource.HOSTILE, 0.6f, 1.4f);
            for (var p : level.players()) if (p.distanceTo(pitou) < 32)
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.hxh.pitou_post_mortem"), false);
        }
        return true;
    }

    /** Tir perforant : un tir plus large qui traverse tout sur 16 blocs. */
    public static final Technique FRANKLIN_PIERCING_SHOT = register(new Kinds.Beam("franklin_piercing_shot", EMITTER, 35, 240,
            16, 1.0, 10f, NenFx.EMITTER, SoundEvents.FIREWORK_ROCKET_BLAST)).requiresNenLevel(20);

    /** Suture : se soigne d'1 PV toutes les 4 s, et ses alliés à 3 blocs aussi. */
    public static final Passive MACHI_SUTURE = new Passive("machi_suture", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 80 != 0) return;
            owner.heal(1f);
            for (LivingEntity e : Targeting.around(owner, 3)) if (Kinds.isAlly(owner, e)) e.heal(1f);
        }
    };

    public static final Technique MACHI_NEN_THREADS = register(new Techniques.Strike("machi_nen_threads", TRANSMUTER, 25, 200,
            10, 0.95, 2f, 0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 100, 3), new Effect(MobEffects.JUMP, 100, 128)),
            new Look(Style.THREAD, 0xFFE6E6F0, 1f), SoundEvents.SPIDER_AMBIENT));

    /** Ménage : attire les objets au sol à 5 blocs. */
    public static final Passive SHIZUKU_CLEANER = new Passive("shizuku_cleaner", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (!(owner instanceof Player) || owner.tickCount % 5 != 0) return;
            for (ItemEntity it : owner.level().getEntitiesOfClass(ItemEntity.class, owner.getBoundingBox().inflate(5))) {
                Vec3 pull = owner.position().subtract(it.position()).normalize().scale(0.25);
                it.setDeltaMovement(it.getDeltaMovement().add(pull));
            }
        }
    };

    /** Blinky : aspire devant soi les projectiles (détruits), les objets et un peu les ennemis. */
    public static final Technique SHIZUKU_BLINKY = register(new Technique("shizuku_blinky", CONJURER, 30, 240) {
        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.cone", "8", "45");
        }

        @Override
        public double aiRange() {
            return 8;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (caster.level() instanceof ServerLevel lv) NenFx.sprite(lv, NenFx.Sprite.BLINKY, caster, caster.position(), 1.6f, 0xFFB0B0FF, 34);
            for (int w = 0; w < 5; w++) {
                NenTasks.later(w * 6, () -> {
                    if (!caster.isAlive() || !(caster.level() instanceof ServerLevel level)) return;
                    Vec3 mouth = caster.getEyePosition().add(caster.getLookAngle().scale(1.2));
                    AABB box = caster.getBoundingBox().inflate(8);
                    for (Projectile pr : level.getEntitiesOfClass(Projectile.class, box,
                            pr -> pr.getOwner() != caster && pr.position().subtract(caster.getEyePosition()).normalize().dot(caster.getLookAngle()) > 0.7)) {
                        NenFx.impactAt(level, pr.position(), 0.5f, 0xFFB0B0FF);
                        pr.discard();
                    }
                    for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, box))
                        it.setDeltaMovement(mouth.subtract(it.position()).normalize().scale(0.6));
                    for (LivingEntity t : Kinds.Sweep.inArc(caster, 8, 45)) {
                        if (Kinds.isAlly(caster, t)) continue;
                        t.setDeltaMovement(t.getDeltaMovement().add(mouth.subtract(t.position()).normalize().scale(0.25)));
                        t.hurtMarked = true;
                        Kinds.hurt(caster, t, 1.5f * power);
                    }
                    NenFx.shockwaveAt(level, mouth, 1.2f, 0xFFB0B0FF);
                });
            }
            Kinds.sound(caster, SoundEvents.BREEZE_INHALE);
            return true;
        }
    });

    /** Liseuse de pensées : un coup au corps à corps révèle les stats de la cible. */
    public static final Passive PAKUNODA_MIND_READER = new Passive("pakunoda_mind_reader", true) {
        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            if (owner instanceof Player p) {
                HunterData d = data(target);
                p.displayClientMessage(Component.translatable("message.hxh.pakunoda_read", target.getDisplayName(),
                        (int) target.getHealth(), (int) target.getMaxHealth(), d.nenLevel(), com.evandouard.hxh.nen.NenCost.shown(d.aura())).withStyle(ChatFormatting.AQUA), true);
            }
            return amount;
        }
    };

    /** Balles tirées depuis le dernier rechargement, et heure du dernier tir. */
    public static final String MEMORY_SPENT = "memory_bombs_spent", MEMORY_LAST = "memory_bombs_last";
    public static final int MEMORY_BULLETS = 6, MEMORY_IDLE_RELOAD = 1200;

    /**
     * Bombe de mémoire : 6 balles tirées sans recharge ; la 6e déclenche le rechargement (12 s), qui se fait aussi tout
     * seul après 60 s sans tir.
     */
    public static final Technique PAKUNODA_MEMORY_BOMB = register(new Techniques.Strike("pakunoda_memory_bomb", SPECIALIST, 30, 240,
            16, 0.97, 6f, 0.4f, List.of(new Effect(MobEffects.CONFUSION, 100, 0), new Effect(MobEffects.MOVEMENT_SLOWDOWN, 80, 2),
            new Effect(MobEffects.BLINDNESS, 30, 0)), new Look(Style.ORB, 0xFFD8D0FF, 0.7f), SoundEvents.CROSSBOW_SHOOT) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean hit = super.perform(caster, power);
            // une balle ratée part quand même
            HunterData d = data(caster);
            long now = caster.level().getGameTime();
            if (now - (long) d.kitValue(MEMORY_LAST) > MEMORY_IDLE_RELOAD) d.setKitValue(MEMORY_SPENT, 0);
            d.setKitValue(MEMORY_SPENT, d.kitValue(MEMORY_SPENT) + 1);
            d.setKitValue(MEMORY_LAST, now);
            return hit;
        }

        @Override
        public int cooldownFor(HunterData d) {
            if (d.kitValue(MEMORY_SPENT) < MEMORY_BULLETS) return 0;
            d.setKitValue(MEMORY_SPENT, 0);
            return super.cooldownFor(d);
        }
    });

    /** Divination : chaque jour de jeu, une petite chance (Chance I pour la journée). */
    public static final Passive NEON_FORTUNE = new Passive("neon_fortune", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 200 == 0) owner.addEffect(Kinds.quiet(MobEffects.LUCK, 260, 0));
        }
    };

    /** Lovely Ghostwriter : le poème annonce les dangers à 32 blocs (nombre, direction) et les fait briller. */
    public static final Technique NEON_LOVELY_GHOSTWRITER = register(new Technique("neon_lovely_ghostwriter", SPECIALIST, 20, 600) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            List<LivingEntity> danger = caster.level().getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(32),
                    e -> e instanceof Enemy && e.isAlive());
            for (LivingEntity e : danger) {
                NenFx.mark(caster, e, 0xFFE0C8FF, 200);
                // la prophétie révèle les dangers (ils brillent 10 s) : utile aussi à un mob Neon et à ses alliés
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.GLOWING, Math.round(200 * power), 0, false, false, true), caster);
            }
            NenFx.flare(caster, 1f, 0xFFE0C8FF);
            if (caster instanceof Player p) {
                if (danger.isEmpty()) p.displayClientMessage(Component.translatable("message.hxh.neon_calm"), false);
                else {
                    LivingEntity near = danger.stream().min(java.util.Comparator.comparingDouble(caster::distanceToSqr)).get();
                    Vec3 d = near.position().subtract(caster.position());
                    String dir = Math.abs(d.x) > Math.abs(d.z) ? (d.x > 0 ? "east" : "west") : (d.z > 0 ? "south" : "north");
                    p.displayClientMessage(Component.translatable("message.hxh.neon_poem", danger.size(),
                            Component.translatable("message.hxh.dir." + dir)).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC), false);
                }
            }
            Kinds.sound(caster, SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
    });

    // =====================================================================
    // Greed Island : Razor, Genthru
    // =====================================================================
    /** Maître du jeu : +10 % de dégâts au corps à corps. */
    public static final Passive RAZOR_GAME_MASTER = new Passive("razor_game_master", true) {
        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            return amount * 1.1f;
        }
    };

    /** Bombardier : dégâts d'explosion reçus −50 %. */
    public static final Passive GENTHRU_BOMBER = new Passive("genthru_bomber", true) {
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            // Une cible qui a la bombe de Genthru et le touche trop (coups, techniques) la désamorce
            if (source.getEntity() instanceof LivingEntity attacker) {
                var tag = attacker.getPersistentData();
                if (tag.contains(com.evandouard.hxh.nen.Exorcism.BOMB) && tag.hasUUID(Kinds.BOMB_OWNER)
                        && tag.getUUID(Kinds.BOMB_OWNER).equals(owner.getUUID())) {
                    int contacts = tag.getInt(Kinds.BOMB_CONTACTS) + 1;
                    tag.putInt(Kinds.BOMB_CONTACTS, contacts);
                    if (contacts >= Kinds.BOMB_DEFUSE_CONTACTS) {
                        tag.remove(com.evandouard.hxh.nen.Exorcism.BOMB);
                        if (owner instanceof Player p) p.displayClientMessage(Component.translatable("message.hxh.countdown_defused"), true);
                    }
                }
            }
            return source.is(DamageTypeTags.IS_EXPLOSION) ? amount * 0.5f : amount;
        }
    };

    public static final Technique RAZOR_AURA_BALL = register(new Techniques.Strike("razor_aura_ball", EMITTER, 25, 140,
            18, 0.96, 11f, 2.2f, List.of(), new Look(Style.ORB, 0xFFFF7A3C, 1.5f), SoundEvents.SLIME_JUMP));

    public static final Technique RAZOR_FOURTEEN_DEVILS = register(new Kinds.Rain("razor_fourteen_devils", EMITTER, 60, 600,
            12, 4, 14, 42, 5f, 0xFFB03A3A, SoundEvents.SLIME_JUMP).withSprites(null, NenFx.Sprite.DEMON)).requiresNenLevel(30);

    public static final Technique GENTHRU_LITTLE_FLOWER = register(new Technique("genthru_little_flower", CONJURER, 30, 200) {
        @Override
        public double aiRange() {
            return 2.5;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.target", "2.5");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 2.8, 0.7);
            if (t == null) return false;
            Kinds.hurt(caster, t, 15f * power);
            t.knockback(1.2 * power, caster.getX() - t.getX(), caster.getZ() - t.getZ());
            NenFx.impactOn(caster, t, 2.2f, 0xFFFF8A2A);
            NenFx.flare(t, 1.2f, 0xFFFF8A2A);
            // la main de Genthru encaisse un peu le contrecoup
            caster.hurt(caster.damageSources().magic(), 1f);
            Kinds.sound(t, SoundEvents.GENERIC_EXPLODE.value());
            return true;
        }
    });

    public static final Technique GENTHRU_COUNTDOWN = register(new Kinds.TimeBomb("genthru_countdown", CONJURER, 40, 600,
            8, 20, 24f, 3, 0xFFFF5A2A).withJitter(80)).requiresNenLevel(20);

    // =====================================================================
    // Hunters de l'arc des Fourmis : Kite, Morel, Palm
    // =====================================================================
    /** Chasseur : +15 % de dégâts contre les bêtes et les monstres. */
    public static final Passive KITE_HUNTER = new Passive("kite_hunter", true) {
        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            return target instanceof Player ? amount : amount * 1.15f;
        }
    };

    /** Fumée : touché, une chance sur cinq de disparaître 2 s dans un nuage. */
    public static final Passive MOREL_SMOKE = new Passive("morel_smoke", true) {
        /** Capacité pulmonaire : respire sous l'eau. */
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 == 0 && owner.isEyeInFluid(net.minecraft.tags.FluidTags.WATER))
                owner.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false));
        }

        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            if (owner.getRandom().nextInt(5) == 0) {
                com.evandouard.hxh.nen.NenSenses.nenHide(owner, 40);
                NenFx.shockwave(owner, 1.5f, 0xFF8A5AB0);
            }
            return amount;
        }
    };

    /** Crazy Slot : la roulette tire une arme au hasard parmi quatre. */
    public static final Technique KITE_CRAZY_SLOTS = register(new Technique("kite_crazy_slots", CONJURER, 35, 240) {
        private final Technique[] slots = {
                new Kinds.Sweep("kite_slot_scythe", CONJURER, 0, 0, 6, 80, 12f, 0.8f, 0xFFE0E0E0, SoundEvents.PLAYER_ATTACK_SWEEP),
                new Kinds.Burst("kite_slot_rifle", CONJURER, 0, 0, 20, 4, 4, 4f, List.of(), new Look(Style.ORB, 0xFFE0E0E0, 0.5f), SoundEvents.CROSSBOW_SHOOT),
                new Techniques.Strike("kite_slot_staff", CONJURER, 0, 0, 4, 0.8, 8f, 1.5f,
                        List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 2)), new Look(Style.IMPACT, 0xFFE0E0E0, 1.4f), SoundEvents.PLAYER_ATTACK_STRONG),
                new Kinds.Pulse("kite_slot_clown", CONJURER, 0, 0, 5, 6f, 1f, List.of(new Effect(MobEffects.CONFUSION, 80, 0)),
                        new Look(Style.IMPACT, 0xFFFF6FB5, 1f), SoundEvents.NOTE_BLOCK_BELL.value())};

        @Override
        public double aiRange() {
            return 6;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            int n = caster.getRandom().nextInt(slots.length);
            if (caster instanceof Player p) p.displayClientMessage(Component.translatable("message.hxh.kite_slot", n + 1,
                    Component.translatable("message.hxh.kite_slot." + n)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
            NenFx.flare(caster, 0.8f, 0xFFFF6FB5);
            if (caster.level() instanceof ServerLevel lv) {
                NenFx.sprite(lv, NenFx.Sprite.CLOWN, caster, caster.position(), 1.3f, 0xFFFF6FB5, 30);
                // l'arme tirée apparaît dans la main de Kite (le clown, lui, n'a pas d'arme)
                NenFx.Sprite weapon = n == 0 ? NenFx.Sprite.SCYTHE : n == 1 ? NenFx.Sprite.RIFLE : n == 2 ? NenFx.Sprite.STAFF : null;
                if (weapon != null) NenFx.sprite(lv, weapon, caster, caster.position(), n == 1 ? 1.5f : 2.2f, 0xFFE0E0E0, 24);
            }
            return slots[n].perform(caster, power);
        }
    });

    public static final Technique MOREL_DEEP_PURPLE = register(new Kinds.Storm("morel_deep_purple", MANIPULATOR, 45, 400,
            8, 50, 8, 10, 3f, List.of(new Effect(MobEffects.BLINDNESS, 40, 0)), 0xFF8A5AB0, SoundEvents.FIRE_EXTINGUISH) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean ok = super.perform(caster, power);
            if (ok) smokeRefund(caster, this, 8 * 10); // les soldats se dissipent après la dernière vague
            return ok;
        }
    }.withSprite(NenFx.Sprite.SMOKE_SOLDIER))
            .requiresNenLevel(20);

    /** Maître de la fumée : part de l'aura investie que Morel récupère quand sa construction se dissipe. */
    public static final float MOREL_REFUND = 0.3f;

    /** Rend à Morel {@link #MOREL_REFUND} du coût de la technique quand sa fumée se dissipe ({@code afterTicks}). */
    public static void smokeRefund(LivingEntity caster, Technique t, int afterTicks) {
        if (!"morel".equals(data(caster).kit())) return;
        float back = t.auraCost() * MOREL_REFUND;
        NenTasks.later(afterTicks, () -> {
            if (!caster.isAlive()) return;
            var d = data(caster);
            d.setAura(Math.min(d.auraMax(), d.aura() + back));
            NenFx.flare(caster, 0.6f, 0xFF8A5AB0);
        });
    }

    /** Données persistantes de Palm : la cible espionnée (Wink Blue). */
    public static final String PALM_MARK = "hxh_palm_mark";

    /** Wink Blue : suit jusqu'à 3 ennemis observés (frappés) ; ils brillent même à travers les murs. Un nouveau remplace le plus ancien. */
    public static final Passive PALM_WINK_BLUE = new Passive("palm_wink_blue", true) {
        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            palmObserve(owner, target);
            return amount;
        }

        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0 || !(owner.level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
            // l'œil droit : un ennemi regardé 2 s de suite (24 blocs) est observé
            LivingEntity seen = Targeting.inFront(owner, PALM_EYE_RANGE, 0.97);
            var tag = owner.getPersistentData();
            if (seen != null && !Kinds.isAlly(owner, seen)) {
                String id = seen.getUUID().toString();
                int n = id.equals(tag.getString(PALM_GAZE)) ? tag.getInt(PALM_GAZE + "_n") + 1 : 1;
                tag.putString(PALM_GAZE, id);
                tag.putInt(PALM_GAZE + "_n", n);
                if (n >= 2) palmObserve(owner, seen);
            } else tag.remove(PALM_GAZE);
            var list = owner.getPersistentData().getList(PALM_MARK, net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) {
                if (sl.getEntity(java.util.UUID.fromString(list.getString(i))) instanceof LivingEntity t && t.isAlive())
                    t.addEffect(Kinds.quiet(MobEffects.GLOWING, 40, 0), owner);
            }
        }
    };

    static final String PALM_GAZE = "hxh_palm_gaze";
    public static final double PALM_EYE_RANGE = 24;

    /** Wink Blue : ajoute une cible observée (3 au plus, la plus ancienne remplacée). */
    public static void palmObserve(LivingEntity owner, LivingEntity target) {
        var list = owner.getPersistentData().getList(PALM_MARK, net.minecraft.nbt.Tag.TAG_STRING);
        String id = target.getUUID().toString();
        boolean known = false;
        for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(id)) { list.remove(i); known = true; break; }
        list.add(net.minecraft.nbt.StringTag.valueOf(id));
        while (list.size() > 3) list.remove(0);
        owner.getPersistentData().put(PALM_MARK, list);
        if (!known) NenFx.mark(owner, target, 0xFF6FA8FF, 600);
    }

    /** Ennemis suivis par Palm (Wink Blue), du plus ancien au plus récent. */
    public static java.util.List<java.util.UUID> palmTracked(LivingEntity owner) {
        var list = owner.getPersistentData().getList(PALM_MARK, net.minecraft.nbt.Tag.TAG_STRING);
        java.util.List<java.util.UUID> out = new java.util.ArrayList<>();
        for (int i = 0; i < list.size(); i++) out.add(java.util.UUID.fromString(list.getString(i)));
        return out;
    }

    /** Sens du fil : les ennemis pris dans ses fils (ralentis) à 16 blocs brillent ; un ennemi à 4 blocs lui donne des réflexes (Vitesse). */
    public static final Passive MACHI_THREAD_SENSE = new Passive("machi_thread_sense", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0) return;
            boolean near = false;
            for (LivingEntity e : Targeting.around(owner, 16)) {
                if (Kinds.isAlly(owner, e)) continue;
                if (e.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) e.addEffect(Kinds.quiet(MobEffects.GLOWING, 40, 0), owner);
                if (owner.distanceTo(e) <= 4) near = true;
            }
            if (near) owner.addEffect(Kinds.quiet(MobEffects.MOVEMENT_SPEED, 40, 0), owner);
        }
    };

    /** Esprit calculateur : un ennemi observé (qui l'a frappé ou qu'il a frappé) fait 15 % de dégâts en moins ensuite. Retient 8 ennemis. */
    public static final Passive POUF_CALCULATING = new Passive("pouf_calculating", true) {
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            if (source.getEntity() == null) return amount;
            boolean known = observed(owner, source.getEntity().getUUID());
            return known ? amount * 0.85f : amount;
        }

        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            observed(owner, target.getUUID());
            return amount;
        }

        /** Vrai si déjà observé ; sinon le retient. */
        private boolean observed(LivingEntity owner, java.util.UUID id) {
            var list = owner.getPersistentData().getList("hxh_pouf_seen", net.minecraft.nbt.Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(id.toString())) return true;
            list.add(net.minecraft.nbt.StringTag.valueOf(id.toString()));
            while (list.size() > 8) list.remove(0);
            owner.getPersistentData().put("hxh_pouf_seen", list);
            return false;
        }
    };

    public static final Technique PALM_BLACK_WIDOW = register(new Techniques.SelfBuff("palm_black_widow", ENHANCER, 50, 600,
            List.of(new Effect(MobEffects.DAMAGE_BOOST, 400, 1), new Effect(MobEffects.DAMAGE_RESISTANCE, 400, 0),
                    new Effect(MobEffects.MOVEMENT_SPEED, 400, 0)),
            new Look(Style.FLARE, NenFx.DARK, 1.4f), SoundEvents.WITHER_SPAWN)).requiresNenLevel(20);

    // =====================================================================
    // Fourmis-Chimères : Meruem, Youpi
    // =====================================================================
    /** Roi : chaque ennemi vaincu le renforce (+0,5 % de dégâts, 25 % au plus). Compte = ressource « king ». */
    public static final Passive MERUEM_KING = new Passive("meruem_king", true) {
        /** Corps du Roi : régénération naturelle (1 PV toutes les 2 s) et dégâts physiques −15 %. */
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 40 == 0) owner.heal(1f);
        }

        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            return source.is(DamageTypeTags.BYPASSES_ARMOR) ? amount : amount * 0.85f;
        }

        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            float out = amount * (1f + Math.min(0.25f, data(owner).kitValue("king") * 0.005f));
            // Génie du combat : +5 % par coup déjà porté au même ennemi (20 % au plus)
            var study = owner.getPersistentData().getCompound("hxh_meruem_study");
            String id = target.getUUID().toString();
            int seen = study.getInt(id);
            out *= 1f + Math.min(0.2f, seen * 0.05f);
            study.putInt(id, seen + 1);
            if (study.size() > 16) study.remove(study.getAllKeys().iterator().next());
            owner.getPersistentData().put("hxh_meruem_study", study);
            // Synthèse d'aura : achever un utilisateur du Nen rend 25 % d'aura
            if (target.getHealth() - out <= 0 && data(target).nenUnlocked()) {
                var d = data(owner);
                d.setAura(Math.min(d.auraMax(), d.aura() + d.auraMax() * 0.25f));
            }
            return out;
        }
    };

    public static final Technique MERUEM_RAGE_BLAST = register(new Techniques.Blast("meruem_rage_blast", EMITTER, 40, 300,
            7, 12f, 2f, new Look(Style.SHOCKWAVE, NenFx.DARK, 1.4f), SoundEvents.WARDEN_SONIC_BOOM));

    public static final Technique MERUEM_PHOTON = register(new Kinds.Beam("meruem_photon", EMITTER, 50, 400,
            20, 1.2, 18f, NenFx.WHITE, SoundEvents.BEACON_ACTIVATE)).requiresNenLevel(30);

    /** Vague de chaleur : une onde brûlante autour de Feitan (6 blocs), qui enflamme les ennemis. */
    public static final Technique FEITAN_HEAT_WAVE = register(new Kinds.Pulse("feitan_heat_wave", TRANSMUTER, 20, 200,
            6, 5f, 0.4f, List.of(new Effect(MobEffects.WEAKNESS, 60, 0)),
            new Look(Style.SHOCKWAVE, NenFx.TRANSMUTER, 1.2f), SoundEvents.BLAZE_SHOOT) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            for (LivingEntity t : Kinds.enemiesAround(caster, caster.position().add(0, 1, 0), radius)) t.setRemainingFireTicks(100);
            return super.perform(caster, power);
        }
    });

    /** Éclat solaire : une boule de feu explosive devant soi. */
    public static final Technique FEITAN_SOLAR_BURST = register(new Techniques.Blast("feitan_solar_burst", TRANSMUTER, 30, 300,
            6, 10f, 1.2f, new Look(Style.FLARE, NenFx.TRANSMUTER, 1.6f), SoundEvents.FIRECHARGE_USE)).requiresNenLevel(15);

    /** Pas fantôme : Vitesse III et invisibilité pendant 3 s. */
    public static final Technique FEITAN_PHANTOM_STEP = register(new Techniques.SelfBuff("feitan_phantom_step", TRANSMUTER, 20, 240,
            List.of(new Effect(MobEffects.MOVEMENT_SPEED, 60, 2), new Effect(MobEffects.INVISIBILITY, 60, 0)),
            new Look(Style.FLARE, NenFx.WHITE, 0.8f), SoundEvents.ENDERMAN_TELEPORT));

    /** Poing colossal : le bras de Youpi enfle et écrase. */
    public static final Technique YOUPI_GIANT_FIST = register(new Techniques.Strike("youpi_giant_fist", TRANSMUTER, 25, 140,
            3.5, 0.85, 15f, 2.2f, List.of(), new Look(Style.IMPACT, NenFx.TRANSMUTER, 2f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Lames organiques : le bras devient lame ; elle entaille et empoisonne. */
    public static final Technique YOUPI_BLADES = register(new Techniques.Strike("youpi_blades", TRANSMUTER, 20, 100,
            3.5, 0.85, 9f, 0.5f, List.of(new Effect(MobEffects.POISON, 80, 1)),
            new Look(Style.SLASH, NenFx.TRANSMUTER, 1.4f), SoundEvents.PLAYER_ATTACK_SWEEP));

    /** Ailes monstrueuses : Chute lente et Vitesse II pendant 8 s. */
    public static final Technique YOUPI_WINGS = register(new Techniques.SelfBuff("youpi_wings", TRANSMUTER, 25, 300,
            List.of(new Effect(MobEffects.SLOW_FALLING, 160, 0), new Effect(MobEffects.MOVEMENT_SPEED, 160, 1)),
            new Look(Style.FLARE, NenFx.TRANSMUTER, 1.2f), SoundEvents.PHANTOM_FLAP));

    /** Frappe du patriarche : un coup de poing sec de Silva, sans fioriture. */
    public static final Technique SILVA_PATRIARCH_STRIKE = register(new Techniques.Strike("silva_patriarch_strike", EMITTER, 20, 100,
            3.5, 0.85, 13f, 1.6f, List.of(), new Look(Style.IMPACT, NenFx.EMITTER, 1.8f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Aura Blast de Zeno : une explosion d'aura devant lui. */
    public static final Technique ZENO_AURA_BLAST = register(new Techniques.Blast("zeno_aura_blast", EMITTER, 30, 260,
            7, 11f, 1.8f, new Look(Style.SHOCKWAVE, NenFx.EMITTER, 1.4f), SoundEvents.GENERIC_EXPLODE.value()));

    /** Smash de Razor : un coup écrasant. */
    public static final Technique RAZOR_SMASH = register(new Techniques.Strike("razor_smash", EMITTER, 30, 160,
            4.0, 0.85, 14f, 2.4f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 40, 1)),
            new Look(Style.IMPACT, NenFx.EMITTER, 2f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Éventail de papier de Kalluto : une gerbe de lames de papier devant lui. */
    public static final Technique KALLUTO_RAZOR_FAN = register(new Techniques.Strike("kalluto_razor_fan", MANIPULATOR, 20, 120,
            5.0, 0.7, 8f, 0.6f, List.of(new Effect(MobEffects.WEAKNESS, 60, 0)),
            new Look(Style.SLASH, NenFx.MANIPULATOR, 1.4f), SoundEvents.PLAYER_ATTACK_SWEEP));

    /** Bleu néon de l'électricité de Killua (contour de Godspeed, recharge du taser). */
    public static final int NEON_BLUE = 0xFF33CCFF;

    /** Coup de yoyo de Killua : le yoyo file et frappe à 5 blocs. */
    public static final Technique KILLUA_YOYO = register(new Techniques.Strike("killua_yoyo", TRANSMUTER, 10, 60,
            5.0, 0.9, 7f, 0.8f, List.of(), new Look(Style.YOYO, NEON_BLUE, 1f), SoundEvents.PLAYER_ATTACK_KNOCKBACK))
            .costs(KitBars.ELECTRICITY, 10);

    /**
     * Poing électrique de Killua : seulement en Godspeed, la technique charge la main d'électricité (orbe néon dans la
     * main) ; le prochain coup porté la décharge à l'impact (paralysie, image d'impact). Voir {@link LoadedFist}.
     */
    public static final Technique KILLUA_ELECTRIC_FIST = register(new Technique("killua_electric_fist", TRANSMUTER, 20, 140) {
        @Override
        public double aiRange() {
            return 3.5;
        }

        /** Seulement en Godspeed : la paralysie vient de l'électricité accumulée par le réflexe. */
        @Override
        public String entityRefusal(LivingEntity caster) {
            return Techniques.inGodspeed(caster) ? null : "message.hxh.needs_godspeed";
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!Techniques.inGodspeed(caster)) return false;
            LoadedFist.load(caster, NEON_BLUE);
            return true;
        }
    }).costs(KitBars.ELECTRICITY, 25);

    /**
     * Taser de Killua : il se décharge son taser dans le corps (2 PV) pour remplir sa jauge d'électricité. Refusé si
     * la jauge est déjà presque pleine (l'IA ne le gaspille pas).
     */
    public static final Technique KILLUA_TASER = register(new Technique("killua_taser", TRANSMUTER, 0, 200) {
        @Override
        public double aiRange() {
            return 24;
        }

        @Override
        public String extraRefusal(com.evandouard.hxh.data.HunterData d) {
            return d.kitValue(KitBars.ELECTRICITY) >= KitBars.ELECTRICITY_MAX * 0.8f ? "message.hxh.electricity_full" : null;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            caster.hurt(caster.damageSources().magic(), 2f);
            data(caster).setKitValue(KitBars.ELECTRICITY, KitBars.ELECTRICITY_MAX);
            NenFx.flare(caster, 1f, NenFx.TRANSMUTER);
            // la recharge se voit et s'entend : éclairs néon autour du corps pendant 1,5 s et coup de tonnerre
            NenFx.crackle(caster, NEON_BLUE, 30);
            Kinds.sound(caster, SoundEvents.LIGHTNING_BOLT_IMPACT);
            Kinds.sound(caster, SoundEvents.LIGHTNING_BOLT_THUNDER);
            return true;
        }
    });

    /**
     * Corps électrique de Killua : son aura est électrique. Chaque coup au corps à corps dépense 2 d'électricité
     * et frappe +15 % plus fort ; jauge vide, plus de bonus.
     */
    public static final Passive KILLUA_ELECTRIC_BODY = new Passive("killua_electric_body", true) {
        /** Un Killua de l'IA arrive chargé (le joueur, lui, commence par se taser). */
        @Override
        public void tick(LivingEntity owner) {
            if (owner instanceof Player || owner.getPersistentData().getBoolean("hxh_killua_charged")) return;
            owner.getPersistentData().putBoolean("hxh_killua_charged", true);
            data(owner).setKitValue(KitBars.ELECTRICITY, KitBars.ELECTRICITY_MAX);
        }

        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            var d = data(owner);
            if (d.kitValue(KitBars.ELECTRICITY) < 2) return amount;
            d.addKitValue(KitBars.ELECTRICITY, -2, KitBars.ELECTRICITY_MAX);
            // petites étincelles néon sur la cible, comme si elle prenait une décharge
            NenFx.crackle(target, NEON_BLUE, 8);
            return amount * 1.15f;
        }
    };

    /** Griffure de Pitou : trois coups de griffe rapides, qui saignent (Poison). */
    public static final Technique PITOU_CLAWS = register(new Techniques.Strike("pitou_claws", NenType.SPECIALIST, 15, 60,
            3.5, 0.85, 8f, 0.4f, List.of(new Effect(MobEffects.POISON, 60, 0)),
            new Look(Style.SLASH, NenFx.SPECIALIST, 1.4f), SoundEvents.PLAYER_ATTACK_SWEEP));

    /** Pluie d'aiguilles d'Illumi : une salve d'aiguilles devant lui. */
    public static final Technique ILLUMI_NEEDLE_BARRAGE = register(new Kinds.Burst("illumi_needle_barrage", NenType.MANIPULATOR, 35, 240,
            16, 8, 2, 1.6f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 40, 0)),
            new Look(Style.NEEDLE, NenFx.MANIPULATOR, 0.6f), SoundEvents.ARROW_SHOOT));

    /** Percussion interne de Leorio : un coup qui ignore l'armure (nausée et faiblesse). */
    public static final Technique LEORIO_INNER_BLOW = register(new Techniques.Strike("leorio_inner_blow", EMITTER, 20, 120,
            3.5, 0.85, 7f, 0.2f, List.of(new Effect(MobEffects.CONFUSION, 100, 0), new Effect(MobEffects.WEAKNESS, 100, 0)),
            new Look(Style.IMPACT, NenFx.EMITTER, 1.4f), SoundEvents.PLAYER_ATTACK_CRIT));

    /** Poing élastique de Hisoka : le poing part à 6 blocs au bout d'un fil de Bungee Gum. */
    public static final Technique HISOKA_ELASTIC_FIST = register(new Techniques.Strike("hisoka_elastic_fist", TRANSMUTER, 40, 500,
            6.0, 0.9, 9f, 0f, List.of(), new Look(Style.WARP_FIST, NenFx.TRANSMUTER, 1.2f), SoundEvents.SLIME_BLOCK_HIT) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 6.0, 0.9);
            boolean hit = super.perform(caster, power);
            if (hit && t != null && t.isAlive()) {
                // le fil de Bungee Gum ramène la cible vers Hisoka
                net.minecraft.world.phys.Vec3 pull = caster.position().subtract(t.position());
                pull = new net.minecraft.world.phys.Vec3(pull.x, 0, pull.z).normalize().scale(1.1);
                t.setDeltaMovement(pull.x, 0.2, pull.z);
                t.hurtMarked = true;
            }
            return hit;
        }
    }).requiresNenLevel(10);

    /** Cocon de renaissance de Pouf : la cible visée (3 blocs) est enfermée, immobile et protégée, le temps de l'incubation (8 s), et se régénère. */
    public static final Technique POUF_COCOON = register(new Techniques.Strike("pouf_cocoon", MANIPULATOR, 70, 1800,
            3.0, 0.8, 1f, 0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 160, 9), new Effect(MobEffects.DAMAGE_RESISTANCE, 160, 3),
                    new Effect(MobEffects.REGENERATION, 160, 2), new Effect(MobEffects.WEAKNESS, 160, 4)),
            new Look(Style.FLARE, 0xFFE8F4FF, 1.4f), SoundEvents.SILVERFISH_AMBIENT)).requiresNenLevel(30);

    /** Techniques volées par Kurapika : {@code stolen_<code>} = fin du vol (en secondes de jeu) chez le voleur. */
    public static final String STOLEN = "stolen_", STOLEN_LOCK = "stolen_lock_";
    public static final int STEAL_SECONDS = 120;
    /** Part de l'aura de la cible aspirée par la Chaîne voleuse (Yeux écarlates requis). */
    public static final float STEAL_AURA = 0.5f;

    /** Techniques actuellement empruntées par ce hunter (Chaîne voleuse), dans l'ordre. */
    public static List<Technique> stolenTechniques(com.evandouard.hxh.data.HunterData d) {
        List<Technique> out = new java.util.ArrayList<>();
        for (String k : new java.util.TreeSet<>(d.kitKeys()))
            if (k.startsWith(STOLEN) && !k.startsWith(STOLEN_LOCK) && d.kitValue(k) > 0) {
                Technique t = Techniques.byCode(Integer.parseInt(k.substring(STOLEN.length())));
                if (t != null) out.add(t);
            }
        return out;
    }

    /** Cette technique est-elle momentanément volée à ce hunter (il ne peut plus la lancer) ? */
    public static boolean isStolenFrom(com.evandouard.hxh.data.HunterData d, Technique t, long gameTime) {
        return d.kitValue(STOLEN_LOCK + Techniques.code(t.id())) * 20f > gameTime;
    }

    /** Fin des vols arrivés à terme (appelé chaque tick par Hatsu.tickPassives). */
    public static void expireStolen(LivingEntity e) {
        if (!e.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER) || e.tickCount % 10 != 0) return;
        var d = data(e);
        float now = e.level().getGameTime() / 20f;
        for (String k : new java.util.ArrayList<>(d.kitKeys()))
            if (k.startsWith(STOLEN) && d.kitValue(k) > 0 && d.kitValue(k) <= now) d.setKitValue(k, 0);
    }

    /**
     * Vole, pour {@link #STEAL_SECONDS} s, la technique sélectionnée de la cible (sinon la première volable de son
     * kit) : elle entre dans la liste du voleur, et la cible ne peut plus la lancer. Un seul vol à la fois.
     * @return la technique volée, ou null
     */
    public static Technique stealTechnique(LivingEntity thief, LivingEntity victim, long gameTime) {
        var vd = data(victim);
        var td = data(thief);
        if (!vd.hasKit()) return null;
        List<String> own = Hatsu.techniqueIds(td);
        List<Technique> pool = new java.util.ArrayList<>();
        for (String id : Hatsu.techniqueIds(vd)) {
            Technique t = Techniques.get(id);
            if (t == null || !t.implemented() || Techniques.BASE.contains(id) || own.contains(id)) continue;
            if (id.equals("kurapika_steal_chain") || isStolenFrom(vd, t, gameTime)) continue;
            pool.add(t);
        }
        if (pool.isEmpty()) return null;
        Technique sel = Hatsu.selectedTechnique(vd);
        Technique pick = sel != null && pool.contains(sel) ? sel : pool.get(0);
        for (Technique old : stolenTechniques(td)) td.setKitValue(STOLEN + Techniques.code(old.id()), 0); // un seul vol à la fois
        float until = gameTime / 20f + STEAL_SECONDS;
        td.setKitValue(STOLEN + Techniques.code(pick.id()), until);
        vd.setKitValue(STOLEN_LOCK + Techniques.code(pick.id()), until);
        return pick;
    }

    /** Chaîne voleuse de Kurapika (Yeux écarlates) : aspire la moitié de l'aura de la cible et lui vole sa technique pendant 2 min ; cible affaiblie 5 s. */
    public static final Technique KURAPIKA_STEAL_CHAIN = register(new Techniques.Strike("kurapika_steal_chain", CONJURER, 40, 600,
            8.0, 0.95, 3f, 0f, List.of(new Effect(MobEffects.WEAKNESS, 100, 1)),
            new Look(Style.STEAL_CHAIN, NenFx.CONJURER, 1.2f), SoundEvents.CHAIN_PLACE) {
        /** Le vol d'aura est un pouvoir des Yeux écarlates. */
        @Override
        public String entityRefusal(LivingEntity caster) {
            return NenAffinity.scarletEyes(caster) ? null : "message.hxh.needs_scarlet_eyes";
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 8.0, 0.95);
            boolean hit = super.perform(caster, power);
            if (hit && t != null) {
                var td = data(t);
                // Yeux écarlates (requis pour lancer) : la moitié de l'aura de la cible + sa technique sélectionnée
                float taken = td.aura() * STEAL_AURA;
                td.setAura(td.aura() - taken);
                var cd = data(caster);
                cd.setAura(Math.min(cd.auraMax(), cd.aura() + taken));
                if (caster instanceof Player p) {
                    p.displayClientMessage(Component.translatable(taken > 0.5f ? "message.hxh.stole_aura" : "message.hxh.stole_no_aura",
                            (int) taken), true);
                }
                Technique stolen = stealTechnique(caster, t, caster.level().getGameTime());
                if (stolen != null && caster instanceof Player p)
                    p.displayClientMessage(Component.translatable("message.hxh.stole_technique",
                            Component.translatable(stolen.translationKey()), STEAL_SECONDS), true);
            }
            return hit;
        }
    }).requiresNenLevel(20);

    /** Défense instantanée de Tsezguerra : Résistance II pendant 3 s. */
    public static final Technique TSEZGUERRA_INSTANT_GUARD = register(new Techniques.SelfBuff("tsezguerra_instant_guard", ENHANCER, 20, 240,
            List.of(new Effect(MobEffects.DAMAGE_RESISTANCE, 60, 1)),
            new Look(Style.FLARE, NenFx.ENHANCER, 1f), SoundEvents.ARMOR_EQUIP_IRON.value()));

    /** Nuage aveuglant de Morel : un nuage de fumée (6 blocs) qui aveugle et ralentit. */
    public static final Technique MOREL_BLINDING_CLOUD = register(new Kinds.Pulse("morel_blinding_cloud", MANIPULATOR, 30, 300,
            6, 0f, 0f, List.of(new Effect(MobEffects.BLINDNESS, 80, 0), new Effect(MobEffects.MOVEMENT_SLOWDOWN, 80, 1)),
            new Look(Style.SHOCKWAVE, NenFx.MANIPULATOR, 1.2f), SoundEvents.FIRE_EXTINGUISH) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean ok = super.perform(caster, power);
            if (ok) smokeRefund(caster, this, 80); // le nuage tombe avec l'aveuglement
            return ok;
        }
    });

    /** Fil étrangleur de Machi : un fil d'aura qui ralentit et affaiblit à 8 blocs. */
    public static final Technique MACHI_STRANGLE = register(new Techniques.Strike("machi_strangle", TRANSMUTER, 25, 180,
            8.0, 0.95, 6f, 0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 80, 2), new Effect(MobEffects.WEAKNESS, 80, 0)),
            new Look(Style.THREAD, 0xFFE6E6F0, 1f), SoundEvents.SPIDER_AMBIENT));

    /** Gros coup de poing de Biscuit : un seul coup, énorme. */
    public static final Technique BISCUIT_BIG_PUNCH = register(new Techniques.Strike("biscuit_big_punch", TRANSMUTER, 30, 200,
            3.5, 0.85, 16f, 2.6f, List.of(), new Look(Style.IMPACT, NenFx.TRANSMUTER, 2.2f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Coup de bélier de Phinks : un coup d'épaule qui projette. */
    public static final Technique PHINKS_RAM = register(new Techniques.Strike("phinks_ram", ENHANCER, 20, 120,
            3.5, 0.8, 10f, 2.8f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 30, 1)),
            new Look(Style.IMPACT, NenFx.ENHANCER, 1.6f), SoundEvents.PLAYER_ATTACK_KNOCKBACK));

    /** Charge d'Uvogin : Vitesse II et Force II pendant 5 s. */
    public static final Technique UVOGIN_CHARGE = register(new Techniques.SelfBuff("uvogin_charge", ENHANCER, 25, 280,
            List.of(new Effect(MobEffects.MOVEMENT_SPEED, 100, 1), new Effect(MobEffects.DAMAGE_BOOST, 100, 1)),
            new Look(Style.FLARE, NenFx.ENHANCER, 1.2f), SoundEvents.RAVAGER_ROAR));

    /** Toritaten de Knuckle : un coup de poing franc qui étourdit (Lenteur, Nausée). */
    public static final Technique KNUCKLE_TORITATEN = register(new Techniques.Strike("knuckle_toritaten", CONJURER, 20, 140,
            3.5, 0.85, 9f, 1.2f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 40, 1), new Effect(MobEffects.CONFUSION, 80, 0)),
            new Look(Style.IMPACT, NenFx.CONJURER, 1.4f), SoundEvents.PLAYER_ATTACK_CRIT));

    /** Portée du lancer de chaîne (blocs) et demi-angle du balayage (cosinus : environ 70°). */
    public static final double CHAIN_THROW_RANGE = 10.0, CHAIN_SWEEP_COS = 0.34;
    /** Dégâts du tir droit (un seul ennemi, le premier sur la ligne) et du balayage (tout l'arc, plus faible). */
    public static final float CHAIN_STRAIGHT_DAMAGE = 11f, CHAIN_SWEEP_DAMAGE = 5f;
    private static final String CHAIN_THROW_SWEEP = "hxh_chain_throw_sweep";

    /**
     * Lancer de chaîne de Kurapika, deux variantes en alternance. Le tir droit frappe seulement le premier ennemi
     * sur la ligne, fort (11) et sans zone ; le balayage fouette de gauche à droite tout l'arc devant lui (70° de
     * chaque côté, 10 blocs), moins fort (5). Chaque touché est entravé (plus longtemps par le tir droit).
     */
    public static final Technique KURAPIKA_CHAIN_THROW = register(new Technique("kurapika_chain_throw", CONJURER, 20, 120) {
        @Override
        public double aiRange() {
            return CHAIN_THROW_RANGE;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.target", "10.0");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            boolean sweep = !caster.getPersistentData().getBoolean(CHAIN_THROW_SWEEP);
            caster.getPersistentData().putBoolean(CHAIN_THROW_SWEEP, sweep);
            net.minecraft.world.phys.Vec3 eye = caster.getEyePosition(), look = caster.getLookAngle();
            net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z);
            flat = flat.lengthSqr() < 1e-4 ? look : flat.normalize();
            boolean hit = false;
            LivingEntity first = null;
            double firstDist = Double.MAX_VALUE;
            for (LivingEntity t : Kinds.enemiesAround(caster, caster.position(), CHAIN_THROW_RANGE)) {
                net.minecraft.world.phys.Vec3 to = t.getBoundingBox().getCenter().subtract(eye);
                if (to.lengthSqr() < 1e-4) continue;
                if (sweep) {
                    net.minecraft.world.phys.Vec3 dir = to.normalize();
                    net.minecraft.world.phys.Vec3 f = new net.minecraft.world.phys.Vec3(dir.x, 0, dir.z);
                    if (f.lengthSqr() > 1e-4 && f.normalize().dot(flat) >= CHAIN_SWEEP_COS) {
                        whip(caster, t, CHAIN_SWEEP_DAMAGE * power, 40, power);
                        hit = true;
                    }
                } else if (t.getBoundingBox().inflate(0.4, 1.2, 0.4).clip(eye, eye.add(look.scale(CHAIN_THROW_RANGE))).isPresent()
                        && to.lengthSqr() < firstDist) {
                    first = t; // sur la ligne de visée : le plus proche seulement
                    firstDist = to.lengthSqr();
                }
            }
            if (first != null) {
                whip(caster, first, CHAIN_STRAIGHT_DAMAGE * power, 70, power);
                NenFx.chain(caster, first, first.position(), NenFx.CONJURER, 14, NenFx.CHAIN_THROW);
                hit = true;
            }
            if (sweep) {
                // un seul balayage visible, de gauche à droite, quel que soit le nombre de touchés
                NenFx.chain(caster, null, eye.add(flat.scale(CHAIN_THROW_RANGE)), NenFx.CONJURER, 14, NenFx.CHAIN_SWEEP);
            } else if (!hit) {
                // dans le vide : la chaîne claque quand même vers le point visé
                NenFx.chain(caster, null, eye.add(look.scale(CHAIN_THROW_RANGE)), NenFx.CONJURER, 14, NenFx.CHAIN_THROW);
            }
            Kinds.sound(caster, SoundEvents.CHAIN_HIT);
            return true;
        }

        private void whip(LivingEntity caster, LivingEntity t, float damage, int slowTicks, float power) {
            Kinds.hurt(caster, t, damage);
            t.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    Math.round(slowTicks * power), 1), caster);
        }
    });

    /** Détection par ultrasons de Leorio : révèle les êtres vivants dans un rayon de 16 blocs (Lueur 6 s). */
    public static final Technique LEORIO_ULTRASOUND = register(new Kinds.Pulse("leorio_ultrasound", EMITTER, 15, 400,
            16, 0f, 0f, List.of(new Effect(MobEffects.GLOWING, 120, 0)),
            new Look(Style.SHOCKWAVE, NenFx.EMITTER, 1.6f), SoundEvents.AMETHYST_BLOCK_RESONATE));

    /** Toile invisible de Machi : des fils tendus autour d'elle (5 blocs) qui ralentissent fortement. */
    public static final Technique MACHI_INVISIBLE_WEB = register(new Kinds.Pulse("machi_invisible_web", TRANSMUTER, 30, 320,
            5, 2f, 0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 100, 3)),
            new Look(Style.THREAD, 0xFFE6E6F0, 1.2f), SoundEvents.SPIDER_AMBIENT));

    /** Délai maximal (ticks) entre le saut de Pitou et son atterrissage en frappe. */
    public static final int POUNCE_AIR_TICKS = 60;
    /** Poussée verticale du bond : environ 7 blocs de haut ; l'avance horizontale est d'environ 1 bloc. */
    public static final double POUNCE_UP = 1.1, POUNCE_FORWARD = 0.09, POUNCE_DIVE_SPEED = 2.4;
    /** Ruée (sneak + bond) : vitesse (blocs/tick) × ticks ≈ 10 blocs. Dégâts du bond : fall/7, plafonné à ×3. */
    public static final double DASH_SPEED = 1.7, POUNCE_REFERENCE_FALL = 7, POUNCE_MAX_FACTOR = 3;
    public static final int DASH_TICKS = 6;

    /**
     * Direction du plongeon de Pitou : droit vers le point visé ({@code aim}) depuis {@code from}, toujours vers le
     * bas (si le regard est au-dessus, elle plonge à la verticale).
     */
    public static net.minecraft.world.phys.Vec3 diveDirection(net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 aim) {
        net.minecraft.world.phys.Vec3 d = aim.subtract(from);
        if (d.lengthSqr() < 1e-4) return new net.minecraft.world.phys.Vec3(0, -1, 0);
        d = d.normalize();
        if (d.y > -0.5) d = new net.minecraft.world.phys.Vec3(d.x, -0.5, d.z).normalize();
        return d;
    }

    /**
     * Bond de Pitou : un saut de 7 blocs de haut en avançant d'un seul bloc, puis, au sommet, un plongeon droit vers
     * le point visé au curseur. Elle s'écrase avec un impact fort (onde de choc, dégâts de zone, projection) qui
     * fait trembler les blocs alentour.
     */
    public static final Technique PITOU_POUNCE = register(new Technique("pitou_pounce", NenType.SPECIALIST, 20, 140) {
        /** Pas de second bond en l'air : il faut avoir les pieds au sol (ou dans l'eau). */
        @Override
        public String entityRefusal(LivingEntity caster) {
            return caster.onGround() || caster.isInWater() ? null : "message.hxh.needs_ground";
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (caster.isShiftKeyDown()) return dash(caster, power);
            net.minecraft.world.phys.Vec3 look = caster.getLookAngle();
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(look.x, 0, look.z);
            dir = dir.lengthSqr() < 1e-4 ? net.minecraft.world.phys.Vec3.ZERO : dir.normalize();
            data0(caster).putDouble("hxh_pounce_apex", caster.getY());
            caster.setDeltaMovement(dir.x * POUNCE_FORWARD, POUNCE_UP, dir.z * POUNCE_FORWARD);
            caster.hurtMarked = true;
            Kinds.sound(caster, SoundEvents.PHANTOM_SWOOP);
            NenFx.flare(caster, 1f, NenFx.SPECIALIST);
            var data = caster.getPersistentData();
            data.putBoolean("hxh_pounced", false);
            data.putBoolean("hxh_diving", false);
            for (int i = 4; i <= POUNCE_AIR_TICKS; i++) {
                final int k = i;
                NenTasks.later(i, () -> {
                    if (!caster.isAlive() || data.getBoolean("hxh_pounced")) return;
                    caster.fallDistance = 0; // le plongeon ne blesse pas Pitou
                    data.putDouble("hxh_pounce_apex", Math.max(data.getDouble("hxh_pounce_apex"), caster.getY()));
                    if (k >= POUNCE_AIR_TICKS) { // filet de sécurité : l'impact a toujours lieu
                        data.putBoolean("hxh_pounced", true);
                        slamDown(caster, power);
                        return;
                    }
                    if (!data.getBoolean("hxh_diving")) {
                        // au sommet du saut : plongeon vers le curseur
                        if (caster.getDeltaMovement().y <= 0 && !caster.onGround() && k > 6) {
                            net.minecraft.world.phys.Vec3 eye = caster.getEyePosition();
                            net.minecraft.world.phys.Vec3 far = eye.add(caster.getLookAngle().scale(48));
                            var hit = caster.level().clip(new net.minecraft.world.level.ClipContext(eye, far,
                                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, caster));
                            net.minecraft.world.phys.Vec3 v = diveDirection(caster.position(), hit.getLocation()).scale(POUNCE_DIVE_SPEED);
                            caster.setDeltaMovement(v);
                            caster.hurtMarked = true;
                            data.putBoolean("hxh_diving", true);
                            Kinds.sound(caster, SoundEvents.PLAYER_ATTACK_KNOCKBACK);
                        } else if (caster.onGround() && k > 6) {
                            data.putBoolean("hxh_pounced", true); // retombée sans plongeon
                            slamDown(caster, power);
                        }
                        return;
                    }
                    if (caster.onGround() || caster.verticalCollision || caster.horizontalCollision || k >= POUNCE_AIR_TICKS) {
                        data.putBoolean("hxh_pounced", true);
                        slamDown(caster, power);
                    }
                });
            }
            return true;
        }

        private static net.minecraft.nbt.CompoundTag data0(LivingEntity e) {
            return e.getPersistentData();
        }

        /**
         * Ruée : environ 10 blocs en ligne droite devant soi (comme Pitou qui se contracte pour percer le palais),
         * qui défonce ce qu'elle percute (le mur devant) et blesse ceux qu'elle traverse.
         */
        private boolean dash(LivingEntity caster, float power) {
            net.minecraft.world.phys.Vec3 look = caster.getLookAngle();
            net.minecraft.world.phys.Vec3 dir = new net.minecraft.world.phys.Vec3(look.x, 0, look.z);
            if (dir.lengthSqr() < 1e-4) return false;
            final net.minecraft.world.phys.Vec3 step = dir.normalize().scale(DASH_SPEED);
            Kinds.sound(caster, SoundEvents.PHANTOM_SWOOP);
            NenFx.flare(caster, 1f, NenFx.SPECIALIST);
            com.evandouard.hxh.combat.CombatAnimations.play(caster, com.evandouard.hxh.combat.CombatAnim.DASH);
            com.evandouard.hxh.combat.Impacts.watchWallHits(caster, com.evandouard.hxh.combat.Impacts.KICK_DIG_RADIUS,
                    com.evandouard.hxh.combat.Impacts.KICK_DIGS, DASH_TICKS + 4);
            java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
            for (int i = 1; i <= DASH_TICKS; i++) {
                NenTasks.later(i, () -> {
                    if (!caster.isAlive()) return;
                    caster.setDeltaMovement(step.x, 0.0, step.z); // reste à hauteur constante
                    caster.hurtMarked = true;
                    caster.fallDistance = 0;
                    for (LivingEntity t : Kinds.enemiesAround(caster, caster.position().add(0, 1, 0), 2.2)) {
                        if (!hit.add(t.getUUID())) continue;
                        Kinds.hurt(caster, t, 10f * power);
                        t.setDeltaMovement(step.x * 0.8, 0.3, step.z * 0.8);
                        t.hurtMarked = true;
                    }
                });
            }
            NenTasks.later(DASH_TICKS + 1, () -> {
                if (!caster.isAlive()) return;
                caster.setDeltaMovement(step.x * 0.1, Math.min(0, caster.getDeltaMovement().y), step.z * 0.1);
                caster.hurtMarked = true;
            });
            return true;
        }

        private void slamDown(LivingEntity caster, float power) {
            if (!(caster.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
            net.minecraft.world.phys.Vec3 at = caster.position();
            // plus on tombe de haut (depuis le sommet du bond), plus l'impact est fort : x1 sur 7 blocs, plafonné à x3
            double fall = Math.max(0, caster.getPersistentData().getDouble("hxh_pounce_apex") - at.y);
            float heightFactor = (float) Math.max(0.6, Math.min(POUNCE_MAX_FACTOR, fall / POUNCE_REFERENCE_FALL));
            for (LivingEntity t : Kinds.enemiesAround(caster, at.add(0, 1, 0), 4.5)) {
                Kinds.hurt(caster, t, 14f * power * heightFactor);
                net.minecraft.world.phys.Vec3 away = t.position().subtract(at).multiply(1, 0, 1);
                if (away.lengthSqr() > 1e-4) {
                    away = away.normalize().scale(1.2 * power);
                    t.setDeltaMovement(away.x, 0.55, away.z);
                    t.hurtMarked = true;
                }
            }
            caster.setDeltaMovement(0, 0, 0);
            caster.hurtMarked = true;
            caster.fallDistance = 0;
            var below = level.getBlockState(net.minecraft.core.BlockPos.containing(at.x, at.y - 0.5, at.z));
            int color = below.getMapColor(level, net.minecraft.core.BlockPos.containing(at.x, at.y - 0.5, at.z)).col;
            NenFx.impactAt(level, at.add(0, 0.2, 0), 2.6f, NenFx.SPECIALIST);
            NenFx.shockwaveAt(level, at.add(0, 0.1, 0), 6f, NenFx.SPECIALIST);
            NenFx.quake(level, at, 7f); // les blocs alentour tremblent
            NenFx.debris(level, at, 28, color);
            Kinds.sound(caster, SoundEvents.GENERIC_EXPLODE.value());
        }
    });

    /** Frappe du Roi : un coup de poing royal, lourd et précis. */
    public static final Technique MERUEM_KING_STRIKE = register(new Techniques.Strike("meruem_king_strike", EMITTER, 20, 100,
            3.5, 0.85, 14f, 1.8f, List.of(), new Look(Style.IMPACT, NenFx.DARK, 1.8f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Queue du Roi : un coup de queue qui jette l'ennemi en arrière et le ralentit. */
    public static final Technique MERUEM_TAIL = register(new Techniques.Strike("meruem_tail", EMITTER, 25, 160,
            4.0, 0.8, 10f, 3.0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 1)),
            new Look(Style.SLASH, NenFx.DARK, 1.6f), SoundEvents.PLAYER_ATTACK_KNOCKBACK));

    /** Accélération royale : Vitesse III et Force pendant 6 s. */
    public static final Technique MERUEM_ROYAL_SPEED = register(new Techniques.SelfBuff("meruem_royal_speed", EMITTER, 30, 300,
            List.of(new Effect(MobEffects.MOVEMENT_SPEED, 120, 2), new Effect(MobEffects.DAMAGE_BOOST, 120, 0)),
            new Look(Style.FLARE, NenFx.DARK, 1.2f), SoundEvents.WARDEN_ROAR));

    /** Pression royale : une onde d'aura écrasante qui ralentit et affaiblit tout autour (8 blocs). */
    public static final Technique MERUEM_PRESSURE = register(new Kinds.Pulse("meruem_pressure", EMITTER, 30, 260,
            8, 4f, 0.5f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 100, 2), new Effect(MobEffects.WEAKNESS, 100, 1)),
            new Look(Style.SHOCKWAVE, NenFx.DARK, 1.6f), SoundEvents.WARDEN_HEARTBEAT));

    /** Vitalité : +20 PV max. */
    public static final Passive YOUPI_VITALITY = new Passive("youpi_vitality", true) {
        /** Corps monstrueux : dégâts physiques −15 %, explosions −50 %. */
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            if (source.is(DamageTypeTags.IS_EXPLOSION)) return amount * 0.5f;
            return source.is(DamageTypeTags.BYPASSES_ARMOR) ? amount : amount * 0.85f;
        }

        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 != 0) return;
            var hp = owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null && hp.getModifier(YOUPI_HP) == null)
                hp.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(YOUPI_HP, 20,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
    };
    static final net.minecraft.resources.ResourceLocation YOUPI_HP = com.evandouard.hxh.HxHMod.id("youpi_vitality");

    public static final Technique YOUPI_METAMORPHOSIS = register(new Techniques.SelfBuff("youpi_metamorphosis", TRANSMUTER, 40, 500,
            List.of(new Effect(MobEffects.DAMAGE_BOOST, 300, 1), new Effect(MobEffects.DAMAGE_RESISTANCE, 300, 0)),
            new Look(Style.FLARE, 0xFFE0402A, 1.6f), SoundEvents.RAVAGER_ROAR));

    /** Jauge de rage (0–100) : gagnée en encaissant des dégâts, qui retombe doucement ; seuils 20/50/80 → +10/+25/+40 % aux poings. */
    public static final Passive YOUPI_GROWING_RAGE = new Passive("youpi_growing_rage", true) {
        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            addRage(owner, Math.round(amount * 2f));
            return amount;
        }

        @Override
        public float modifyOutgoingMelee(LivingEntity owner, LivingEntity target, float amount) {
            int r = rage(owner);
            return amount * (r >= 80 ? 1.4f : r >= 50 ? 1.25f : r >= 20 ? 1.1f : 1f);
        }

        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 20 == 0 && rage(owner) > 0) addRage(owner, -2);
        }
    };

    /** Rage actuelle de l'entité (0–100). */
    public static int rage(LivingEntity e) {
        return e.getPersistentData().getInt("hxh_rage");
    }

    public static void addRage(LivingEntity e, int delta) {
        e.getPersistentData().putInt("hxh_rage", Math.max(0, Math.min(100, rage(e) + delta)));
    }

    /** Rafale de rage : plus la jauge est haute, plus l'explosion est puissante (jusqu'à ×2) ; la jauge est consommée. */
    public static final Technique YOUPI_RAGE_BLAST = register(new Techniques.Blast("youpi_rage_blast", TRANSMUTER, 45, 400,
            6, 11f, 2.2f, new Look(Style.SHOCKWAVE, 0xFFE0402A, 1.4f), SoundEvents.WARDEN_ROAR) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            int r = rage(caster);
            addRage(caster, -r);
            return super.perform(caster, power * (1f + r / 100f));
        }
    }).requiresNenLevel(20);

    // =====================================================================
    // Autres : Zushi, Senritsu, Wing
    // =====================================================================
    /** Assidu : +25 % d'expérience à l'entraînement (appliqué par HunterStats.addXp). */
    public static final Passive ZUSHI_DILIGENT = passive("zushi_diligent");

    public static final Technique ZUSHI_REN_PUNCH = register(new Techniques.Strike("zushi_ren_punch", MANIPULATOR, 15, 80,
            3, 0.85, 8f, 1f, List.of(), new Look(Style.IMPACT, NenFx.MANIPULATOR, 1.3f), SoundEvents.PLAYER_ATTACK_STRONG));

    /** Battement de cœur : les ennemis cachés (Zetsu, invisibles) à 20 blocs brillent. */
    public static final Passive SENRITSU_HEART_SOUND = new Passive("senritsu_heart_sound", true) {
        @Override
        public void tick(LivingEntity owner) {
            if (owner.tickCount % 40 != 0) return;
            for (LivingEntity e : Targeting.around(owner, 20)) {
                if (Kinds.isAlly(owner, e)) continue;
                boolean hidden = e.isInvisible() || data(e).mode() == com.evandouard.hxh.data.NenMode.ZETSU;
                if (hidden) e.addEffect(Kinds.quiet(MobEffects.GLOWING, 50, 0), owner);
            }
        }
    };

    /** Mélodie : soigne et apaise les alliés, endort à moitié les ennemis (8 blocs). */
    public static final Technique SENRITSU_MELODY = register(new Technique("senritsu_melody", EMITTER, 35, 400) {
        @Override
        public boolean isHeal() {
            return true;
        }

        @Override
        public Component conditions() {
            return Component.translatable("technique.hxh.cond.area", "8");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            caster.heal(6f * power);
            NenFx.flare(caster, 1f, 0xFFFFB6E1);
            if (caster.level() instanceof ServerLevel lv) for (int k = 0; k < 5; k++) {
                double a = k * Math.PI * 2 / 5;
                NenFx.sprite(lv, NenFx.Sprite.NOTE, null, caster.position().add(Math.cos(a) * 1.5, 1.8, Math.sin(a) * 1.5), 0.8f, 0xFFFFB6E1, 30);
            }
            for (LivingEntity e : Targeting.around(caster, 8)) {
                if (Kinds.isAlly(caster, e)) {
                    e.heal(6f * power);
                    e.addEffect(Kinds.quiet(MobEffects.REGENERATION, 100, 0), caster);
                    NenFx.flare(e, 0.8f, 0xFFFFB6E1);
                } else {
                    e.addEffect(Kinds.quiet(MobEffects.MOVEMENT_SLOWDOWN, 120, 3), caster);
                    e.addEffect(Kinds.quiet(MobEffects.WEAKNESS, 120, 1), caster);
                    NenFx.impactOn(caster, e, 0.6f, 0xFFFFB6E1);
                }
            }
            NenFx.shockwave(caster, 8f, 0xFFFFB6E1);
            Kinds.sound(caster, SoundEvents.NOTE_BLOCK_FLUTE.value());
            return true;
        }
    });

    /** Professeur : les alliés à 8 blocs gagnent un peu de Nen (1 point toutes les 30 s). */
    /** Maître de Nen (Wing, Biscuit) : les alliés à 8 blocs qui ont éveillé leur Nen gagnent un peu d'expérience. */
    public static void teachNen(LivingEntity owner) {
        for (LivingEntity e : Targeting.around(owner, 8))
            if (e != owner && Kinds.isAlly(owner, e) && data(e).nenUnlocked()) com.evandouard.hxh.nen.NenProgress.addNenXp(e, 1);
    }

    public static final Passive WING_TEACHER = new Passive("wing_teacher", true) {
        @Override
        public void tick(LivingEntity owner) {
            float guard = data(owner).kitValue("guard");
            if (guard > 0) data(owner).setKitValue("guard", Math.max(0, guard - 1));
            if (owner.tickCount % 600 == 0) teachNen(owner);
        }

        @Override
        public float modifyIncoming(LivingEntity owner, DamageSource source, float amount) {
            // Shingen-ryû : en garde, les coups au corps à corps sont renvoyés en partie
            if (data(owner).kitValue("guard") > 0
                    && source.getDirectEntity() instanceof LivingEntity attacker && attacker == source.getEntity()) {
                Kinds.hurt(owner, attacker, 4f);
                NenFx.impactOn(owner, attacker, 0.9f, NenFx.WHITE);
                return amount * 0.5f;
            }
            return amount;
        }
    };

    /** Shingen-ryû : 10 s de garde : coups reçus réduits de moitié, contre-attaque (4 dégâts) à chaque coup. */
    public static final Technique WING_SHINGEN_RYU = register(new Technique("wing_shingen_ryu", ENHANCER, 25, 300) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            data(caster).setKitValue("guard", Math.round(200 * power));
            caster.addEffect(Kinds.quiet(MobEffects.DAMAGE_RESISTANCE, Math.round(200 * power), 0), caster);
            NenFx.flare(caster, 1.1f, NenFx.WHITE);
            NenFx.shockwave(caster, 2f, NenFx.WHITE);
            Kinds.sound(caster, SoundEvents.ARMOR_EQUIP_IRON.value());
            return true;
        }
    });

    /** Un ennemi vient de mourir : Meruem (le tueur) se renforce. */
    public static void onKill(LivingEntity killer) {
        if ("meruem".equals(data(killer).kit())) data(killer).addKitValue("king", 1, 50);
    }

    /** Fin d'un repas : Menchi est rassasiée deux fois. */
    public static void onEat(LivingEntity eater, net.minecraft.world.item.ItemStack food) {
        if (!(eater instanceof Player p) || !"menchi".equals(data(eater).kit())) return;
        var props = food.getFoodProperties(p);
        if (props != null) p.getFoodData().eat(props.nutrition(), props.saturation());
    }
}
