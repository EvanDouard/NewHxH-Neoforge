package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.nen.Targeting;
import net.minecraft.core.Holder;
import com.evandouard.hxh.fx.NenFx;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registre des techniques. Les effets sont volontairement simples pour l'instant :
 * les visuels détaillés (aura qui grossit dans le poing, souffle au sol…) viendront ensuite.
 */
public final class Techniques {
    private static final Map<String, Technique> ALL = new LinkedHashMap<>();

    private Techniques() {}

    @Nullable
    public static Technique get(String id) {
        return ALL.get(id);
    }

    /** Code numérique stable d'une technique (tient dans un float exact) : pour la synchroniser comme valeur de kit. */
    public static int code(String id) {
        return 1 + Math.floorMod(id.hashCode(), 1 << 22);
    }

    /** Technique dont le code est {@code code}, ou null. */
    public static Technique byCode(int code) {
        if (code <= 0) return null;
        MobTechniques.init();
        for (Technique t : ALL.values()) if (code(t.id()) == code) return t;
        return null;
    }

    public static java.util.Collection<String> allIds() {
        return ALL.keySet();
    }

    public static Map<String, Technique> all() {
        return ALL;
    }

    static <T extends Technique> T register(T technique) {
        ALL.put(technique.id(), technique);
        return technique;
    }

    // ---------- Gon : Jajanken ----------
    // Tout Jajanken commence pareil (voix « Jajanken », pose de garde, même aura au poing) : l'adversaire ne sait pas
    // ce qui vient (Pierre, Ciseaux ou Papier) avant le relâchement. Chaque pierre-feuille-ciseaux a sa version « sans
    // retenue » (all-out), niveau de Nen 60.
    /**
     * Jajanken : Pierre. Corps à corps sans projectile : on charge en garde (l'aura du corps descend dans le poing, la
     * protection avec), puis le poing frappe à 2 blocs, d'autant plus fort que la charge a duré (2,5 s au maximum).
     * Ne détruit rien.
     */
    public static final Technique GON_ROCK = register(new JajankenRock.Tech("gon_rock", Jajanken.Hand.ROCK, NenType.ENHANCER, false, 15, 140, 50, 5f, 20f));
    /**
     * Jajanken : Pierre sans retenue. Charge plus longue (6,5 s) : la sphère du poing devient blanche et
     * éblouissante. La frappe creuse le sol et tout ce qu'il y a derrière en un long coin, avec ou sans ennemi.
     */
    public static final Technique GON_ROCK_EPIC = register(new JajankenRock.Tech("gon_rock_epic", Jajanken.Hand.ROCK, NenType.ENHANCER, true, 45, 400, 130, 16f, 80f)).requiresNenLevel(60);
    /**
     * Jajanken : Ciseaux. L'aura se transforme en lame au bout des doigts (même garde que les autres Jajanken). Au
     * relâchement, Gon file en avant à travers ses adversaires et les tranche au passage : plus la charge a duré, plus il va
     * loin et plus ça coupe. Ne détruit rien.
     */
    public static final Technique GON_SCISSORS = register(new JajankenRock.Tech("gon_scissors", Jajanken.Hand.SCISSORS, NenType.TRANSMUTER, false, 20, 120, 40, 4f, 16f)).requiresNenLevel(5);
    /**
     * Jajanken : Ciseaux sans retenue. Une immense lame d'aura : Gon traverse tout d'un seul trait, très loin, et
     * le trait détruit ce qui l'entoure (sol, murs, arbres), comme une entaille géante.
     */
    public static final Technique GON_SCISSORS_EPIC = register(new JajankenRock.Tech("gon_scissors_epic", Jajanken.Hand.SCISSORS, NenType.TRANSMUTER, true, 50, 400, 110, 14f, 60f)).requiresNenLevel(60);
    /**
     * Jajanken : Papier. Gon ouvre la main et libère son aura d'un coup, après la même garde que les autres Jajanken :
     * un cône d'émission (8 blocs, 35°) qui frappe tout ce qui est devant et le repousse loin, sans creuser.
     */
    public static final Technique GON_PAPER = register(new JajankenPaper("gon_paper", NenType.EMITTER, 30, 120,
            8.0, 35.0, 9f, 2.2f, NenFx.EMITTER)).requiresNenLevel(10);
    /**
     * Jajanken : Papier sans retenue. On charge sur place (aura consommée en continu), la boule enfle puis se
     * recondense, aveuglante, et part tout droit en creusant. Plus besoin de charge minimale : on peut la lancer
     * aussitôt (moins forte, mais toujours sans retenue).
     */
    public static final Technique GON_PAPER_EPIC = register(new ChargedOrb("gon_paper_epic", NenType.EMITTER, 40, 400,
            1.5f, 160, 0f, 10f, 0.25f, NenFx.ENHANCER).epic(1.6f).jajanken()).requiresNenLevel(60);
    /**
     * Kick &amp; Jajanken : Gon adulte envoie sa cible en l'air d'un coup de pied, charge le Jajanken ultime pendant tout
     * son temps de charge, puis la frappe quand elle retombe devant lui : elle est projetée très loin en ligne droite et
     * le décor derrière elle est détruit. Une seule technique (version ultime), cinématique et caméra comprises.
     */
    public static final Technique GON_KICK_JAJANKEN = register(new KickJajanken.Tech("gon_kick_jajanken", true, 140, 600, 130, 8f, 80f)).requiresNenLevel(60);

    // ---------- Killua : électricité ----------
    /** Thunderbolt : maintenu, l'électricité frappe en continu ; plus on tient, plus ça coûte (voir {@link ThunderHold}). */
    public static final Technique KILLUA_THUNDERBOLT = register(new ThunderHold.Technique_("killua_thunderbolt", NenType.TRANSMUTER, 10, 120))
            .costs(KitBars.ELECTRICITY, 15);
    /** Durée du Godspeed : 1 minute. */
    public static final int GODSPEED_TICKS = 1200;
    /** Faster ! Faster ! : rayon (blocs), durée (ticks) et rythme (1 tick sur N) du temps ralenti. */
    public static final double FASTER_RADIUS = 24;
    public static final int FASTER_TICKS = 200, FASTER_PERIOD = 12;

    /**
     * Godspeed : Killua file (Vitesse III) pendant 1 minute, contour bleu néon parcouru d'éclairs et barre de durée à
     * l'écran. Il ouvre l'accès à Faster ! Faster !, au Poing électrique et au Taser.
     */
    public static final Technique KILLUA_GODSPEED = register(new SelfBuff("killua_godspeed", NenType.TRANSMUTER, 50, 600,
            List.of(new Effect(MobEffects.MOVEMENT_SPEED, GODSPEED_TICKS, 2)),
            new Look(Style.CRACKLE, NenFx.TRANSMUTER, 1f), SoundEvents.LIGHTNING_BOLT_THUNDER) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            super.perform(caster, power);
            // contour bleu néon parcouru d'éclairs tant que le Godspeed dure
            NenFx.crackle(caster, Characters.NEON_BLUE, GODSPEED_TICKS);
            com.evandouard.hxh.network.StateHud.show(caster, "godspeed",
                    net.minecraft.network.chat.Component.translatable("hud.hxh.state.godspeed"), GODSPEED_TICKS, Characters.NEON_BLUE & 0xFFFFFF);
            return true;
        }
    }).costs(KitBars.ELECTRICITY, 40).requiresNenLevel(10);

    /**
     * Faster ! Faster ! : seulement en Godspeed. Le temps ralentit autour de Killua pendant 10 s ({@link TimeSlow}) : tout
     * ce qui bouge dans 24 blocs — mobs, entités personnalisées, flèches — n'avance qu'une fois sur quatre. Killua, lui,
     * agit normalement et peut lancer toutes ses techniques.
     */
    public static final Technique KILLUA_FASTER = register(new Technique("killua_faster_faster", NenType.TRANSMUTER, 60, 1200) {
        @Override
        public String entityRefusal(LivingEntity caster) {
            return inGodspeed(caster) ? null : "message.hxh.needs_godspeed";
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.godspeed");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!inGodspeed(caster)) return false;
            TimeSlow.start(caster, FASTER_RADIUS, FASTER_TICKS, FASTER_PERIOD);
            NenFx.timeSphere(caster, (float) FASTER_RADIUS, FASTER_TICKS);
            com.evandouard.hxh.network.StateHud.show(caster, "faster_faster",
                    net.minecraft.network.chat.Component.translatable("hud.hxh.state.faster_faster"), FASTER_TICKS, 0x4AA8FF);
            sound(caster, SoundEvents.BELL_RESONATE);
            return true;
        }
    }).costs(KitBars.ELECTRICITY, 30).requiresNenLevel(20);

    /** Killua est en Godspeed (Vitesse III ou plus). */
    public static boolean inGodspeed(LivingEntity e) {
        var speed = e.getEffect(MobEffects.MOVEMENT_SPEED);
        return speed != null && speed.getAmplifier() >= 2;
    }

    // ---------- Kurapika : chaînes ----------
    /**
     * Chain Jail / Grab Chain : voir {@link com.evandouard.hxh.control.ChainGrip}. À bascule : un second lancement
     * relâche la cible, et la recharge démarre alors.
     */
    public static final Technique KURAPIKA_CHAIN_JAIL = register(new Technique("kurapika_chain_jail", NenType.CONJURER, 45, 400) {
        @Override
        public boolean toggles() {
            return true;
        }

        @Override
        public double aiRange() {
            return com.evandouard.hxh.control.ChainGrip.RANGE;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.chain_grip",
                    Math.round(com.evandouard.hxh.control.ChainGrip.RANGE), Math.round(com.evandouard.hxh.control.ChainGrip.MAX_DISTANCE));
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            sound(caster, SoundEvents.CHAIN_PLACE);
            return com.evandouard.hxh.control.ChainGrip.grab(caster, power);
        }

        @Override
        public void end(LivingEntity caster) {
            super.end(caster);
            com.evandouard.hxh.control.ChainGrip.end(caster);
        }
    }).requiresNenLevel(5);
    /** Portée (blocs) à laquelle la chaîne sainte soigne un mob ou un joueur en face de Kurapika. */
    public static final double HOLY_CHAIN_RANGE = 8;

    /**
     * Chaîne sainte : soigne la cible en face (mob ou joueur, 8 blocs) d'un trait de chaîne ; sans personne en face,
     * Kurapika se soigne lui-même.
     */
    public static final Technique KURAPIKA_HOLY_CHAIN = register(new Technique("kurapika_holy_chain", NenType.CONJURER, 35, 300) {
        @Override
        public boolean isHeal() {
            return true;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.target", "8.0");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, HOLY_CHAIN_RANGE, 0.9);
            if (t == null || t == caster) {
                caster.heal(8f * power);
                showSelf(new Look(Style.HOLY_CHAIN, NenFx.HEAL, 1f), caster, 40);
            } else {
                t.heal(8f * power);
                NenFx.chain(caster, t, t.getBoundingBox().getCenter(), NenFx.HEAL, 24, NenFx.CHAIN_HOLY);
                NenFx.flare(t, 1f, NenFx.CONJURER);
            }
            sound(caster, SoundEvents.CHAIN_PLACE);
            return true;
        }
    });

    // ---------- Leorio : émission ----------
    public static final Technique LEORIO_REMOTE_PUNCH = register(new Strike("leorio_remote_punch", NenType.EMITTER, 30, 120,
            12, 0.97, 7f, 1.0f, List.of(), new Look(Style.WARP_FIST, NenFx.EMITTER, 1.8f), SoundEvents.PLAYER_ATTACK_KNOCKBACK));
    /**
     * Charged Remote Punch : le poing de Leorio, chargé, frappe de haut en bas. Le coup s'abat sur la cible (14 blocs)
     * : gros dégâts, plaquée au sol (poussée vers le bas) et onde de choc au point d'impact qui étourdit un peu
     * tout ce qui est autour.
     */
    public static final Technique LEORIO_CHARGED_PUNCH = register(new HeldStrike("leorio_charged_punch", NenType.EMITTER, 55, 400, 40, NenFx.EMITTER) {
        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.target", "14.0");
        }

        @Override
        public double aiRange() {
            return 14;
        }

        /** Le coup part au relâchement : de 40 % de la force (relâché tout de suite) à 100 % (charge pleine). */
        @Override
        protected void strike(LivingEntity caster, float power, float charge) {
            LivingEntity t = Targeting.inFront(caster, 14, 0.96);
            if (t == null) return;
            slam(caster, t, power * (0.4f + 0.6f * charge));
        }
    }).requiresNenLevel(15);

    /** Le coup de haut en bas sur {@code t} : dégâts, plaquage au sol, onde de choc autour. */
    public static boolean slam(LivingEntity caster, LivingEntity t, float power) {
        // le poing vient de haut : la chaîne de vues part au-dessus de la cible
        Vec3 top = t.position().add(0, t.getBbHeight() + 3, 0);
        NenFx.warpFist(caster, t, top, 2.2f, NenFx.EMITTER);
        t.invulnerableTime = 0;
        t.hurt(damageFrom(caster), 14f * power);
        t.setDeltaMovement(t.getDeltaMovement().x * 0.2, -1.6, t.getDeltaMovement().z * 0.2);
        t.hurtMarked = true;
        NenFx.impactAt((net.minecraft.server.level.ServerLevel) t.level(), t.position().add(0, 0.2, 0), 2.2f, NenFx.EMITTER);
        for (LivingEntity e : t.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(3, 1.5, 3),
                o -> o != caster && o != t && o.isAlive() && !Kinds.isAlly(caster, o))) {
            e.hurt(damageFrom(caster), 4f * power);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), caster);
        }
        sound(t, SoundEvents.GENERIC_EXPLODE.value());
        return true;
    }

    public static final Technique LEORIO_SHOCKWAVE = register(new Blast("leorio_shockwave", NenType.EMITTER, 40, 200,
            4, 4f, 1.2f, new Look(Style.SHOCKWAVE, NenFx.EMITTER, 1f), SoundEvents.GENERIC_EXPLODE.value())).requiresNenLevel(5);

    // ---------- Illumi : aiguilles ----------
    public static final Technique ILLUMI_NEEDLE = register(new Strike("illumi_needle", NenType.MANIPULATOR, 25, 100,
            12, 0.97, 3f, 0f, List.of(new Effect(MobEffects.MOVEMENT_SLOWDOWN, 40, 2), new Effect(MobEffects.CONFUSION, 40, 0)),
            new Look(Style.NEEDLE, NenFx.MANIPULATOR, 1f), SoundEvents.ARROW_HIT));
    /** Charge de la métamorphose d'Illumi accroupi pour prendre l'apparence gardée en mémoire (1,5 s). */
    public static final int DISGUISE_CHARGE_TICKS = 30;

    /**
     * Aiguilles de métamorphose d'Illumi. Normalement : Résistance et Force 15 s. Accroupi, c'est autre chose :
     * <ul>
     *   <li>un appui bref sur un joueur ou une entité visé la <b>copie</b> et la garde en mémoire ;</li>
     *   <li>maintenue jusqu'à la fin de la charge (1,5 s), la technique <b>applique</b> la copie en mémoire : 60 s de
     *       physique et d'organisations copiés, que seul un Gyo très avancé perce ;</li>
     *   <li>un appui bref sans cible, déguisé, reprend sa vraie forme.</li>
     * </ul>
     */
    public static final Technique ILLUMI_TRANSFORM = register(new HeldStrike("illumi_transform", NenType.MANIPULATOR, 50, 600,
            DISGUISE_CHARGE_TICKS, NenFx.DARK) {
        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.disguise", 12, Disguise.TICKS / 20);
        }

        /** Accroupi au début de la charge OU au relâchement : c'est la copie / la métamorphose (pas la technique de base). */
        @Override
        public boolean perform(LivingEntity caster, float power) {
            if (!isHolding(caster)) caster.getPersistentData().putBoolean("hxh_transform_sneak", caster.isShiftKeyDown());
            return super.perform(caster, power);
        }

        @Override
        protected void strike(LivingEntity caster, float power, float charge) {
            var data = com.evandouard.hxh.stats.HunterStats.get(caster);
            boolean sneaking = caster.isShiftKeyDown() || caster.getPersistentData().getBoolean("hxh_transform_sneak");
            caster.getPersistentData().remove("hxh_transform_sneak");
            if (!sneaking) {
                // technique de base : Résistance et Force
                for (Effect e : List.of(new Effect(MobEffects.DAMAGE_RESISTANCE, 300, 0), new Effect(MobEffects.DAMAGE_BOOST, 300, 0)))
                    caster.addEffect(e.create(power), caster);
                showSelf(new Look(Style.NEEDLE_CROWN, NenFx.DARK, 1f), caster, 300);
                sound(caster, SoundEvents.ZOMBIE_VILLAGER_CURE);
                return;
            }
            // accroupi : la copie et la reprise de forme ne coûtent pas de recharge
            data.setReadyAt(id(), caster.level().getGameTime());
            if (charge >= 1f) { // maintenue : on applique ce qui est en mémoire
                if (!Disguise.apply(caster)) {
                    tell(caster, "message.hxh.disguise_nothing_copied");
                    return;
                }
                data.setReadyAt(id(), caster.level().getGameTime() + cooldownTicks());
                showSelf(new Look(Style.NEEDLE_CROWN, NenFx.DARK, 1f), caster, 40);
                sound(caster, SoundEvents.ZOMBIE_VILLAGER_CURE);
                tell(caster, "message.hxh.disguise_on", Disguise.rememberedName(caster));
                return;
            }
            LivingEntity target = Targeting.inFront(caster, 12, 0.9);
            if (target != null && Disguise.remember(caster, target)) {
                NenFx.flare(caster, 0.8f, NenFx.DARK);
                sound(caster, SoundEvents.ARROW_HIT);
                tell(caster, "message.hxh.disguise_copied", Disguise.rememberedName(caster));
            } else if (!Disguise.key(caster).isEmpty()) {
                Disguise.end(caster);
                tell(caster, "message.hxh.disguise_off");
            } else {
                tell(caster, "message.hxh.disguise_no_target");
            }
        }
    }).requiresNenLevel(10);

    private static void tell(LivingEntity caster, String key, Object... args) {
        if (caster instanceof net.minecraft.world.entity.player.Player p)
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable(key, args), true);
    }

    // ---------- Neferpitou : spécialiste ----------
    /** Liste des mobs et joueurs tenus par les fils de Terpsichora (5 au plus). */
    public static final String TERPSICHORA_LIST = "hxh_terpsichora";
    public static final int TERPSICHORA_MAX = 5;
    /** Aura que coûte chaque seconde de Terpsichora sur soi. */
    public static final float TERPSICHORA_DRAIN = 3f;

    /**
     * Terpsichora : sur un mob ou un joueur en face (8 blocs), ses fils le prennent pour toujours (5 au plus, le 6e
     * libère le 1er) ; sans cible, Pitou se manipule elle-même (Force II, Vitesse II, Saut II) tant que l'aura suffit,
     * à bascule : un second lancement coupe, et la recharge démarre alors.
     */
    public static final Technique PITOU_TERPSICHORA = register(new Technique("pitou_terpsichora", NenType.SPECIALIST, 60, 600) {
        private final Look look = new Look(Style.PUPPET, NenFx.SPECIALIST, 1.4f);

        @Override
        public boolean toggles() {
            return true;
        }

        @Override
        public double aiRange() {
            return 8;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.terpsichora", 8, TERPSICHORA_MAX, Math.round(TERPSICHORA_DRAIN));
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity t = Targeting.inFront(caster, 8, 0.92);
            if (t != null) {
                if (!com.evandouard.hxh.control.ControlNeedles.plant(caster, t, TERPSICHORA_LIST, TERPSICHORA_MAX)) {
                    NenFx.impactOn(caster, t, 0.6f, NenFx.SPECIALIST);
                    return false;
                }
                NenFx.flare(t, 1.0f, NenFx.SPECIALIST);
                NenFx.puppetStrings(t, NenFx.SPECIALIST, 36000); // jusqu'à la libération (effacé alors)
                sound(t, SoundEvents.WARDEN_ROAR);
                return true;
            }
            terpsichoraSelf(caster);
            return true;
        }


        @Override
        public void end(LivingEntity caster) {
            super.end(caster);
            caster.removeEffect(MobEffects.DAMAGE_BOOST);
            caster.removeEffect(MobEffects.MOVEMENT_SPEED);
            caster.removeEffect(MobEffects.JUMP);
            NenFx.clear(caster);
        }
    }).requiresNenLevel(10);

    /** Terpsichora sur soi : allume la bascule, applique les renforcements. */
    public static void terpsichoraSelf(LivingEntity caster) {
        com.evandouard.hxh.stats.HunterStats.get(caster).setKitValue(Technique.FLAG_PREFIX + PITOU_TERPSICHORA.id(), 1f);
        applySelf(caster);
        showSelf(new Look(Style.PUPPET, NenFx.SPECIALIST, 1.4f), caster, 80);
        sound(caster, SoundEvents.WARDEN_ROAR);
    }

    /** Renforcements de Terpsichora sur soi (renouvelés chaque seconde tant que la technique dure). */
    static void applySelf(LivingEntity caster) {
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 1, false, false), caster);
        caster.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, false, false), caster);
        caster.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 1, false, false), caster);
    }

    /** Chaque seconde : Terpsichora sur soi coûte de l'aura nette et s'arrête quand elle manque. */
    public static void tickTerpsichora(LivingEntity caster) {
        if (caster.tickCount % 20 != 0 || caster.level().isClientSide()) return;
        var data = com.evandouard.hxh.stats.HunterStats.get(caster);
        if (!PITOU_TERPSICHORA.isOn(data)) return;
        if (data.aura() < TERPSICHORA_DRAIN || data.mode() == com.evandouard.hxh.data.NenMode.ZETSU) {
            PITOU_TERPSICHORA.end(caster);
            data.setReadyAt(PITOU_TERPSICHORA.id(), caster.level().getGameTime() + PITOU_TERPSICHORA.cooldownFor(data));
            return;
        }
        if (!com.evandouard.hxh.HxHGameRules.noAuraCostActive) data.setAura(data.aura() - TERPSICHORA_DRAIN);
        applySelf(caster);
    }

    /**
     * Docteur Blythe, maintenu : la poupée-chirurgienne apparaît au-dessus du blessé devant Pitou (ou de Pitou s'il
     * n'y a personne) et le recoud tant que la touche est tenue (2 PV toutes les 0,5 s), en consommant 0,5 d'aura
     * par tick. Pitou reste immobile pendant l'opération ; la recharge part au relâchement.
     */
    public static final Technique PITOU_DOCTOR_BLYTHE = register(new DollHeal("pitou_doctor_blythe", NenType.SPECIALIST, 20, 400,
            2f, 0.5f));

    // =====================================================================
    // Hisoka (Transmutation)
    // =====================================================================
    /**
     * Bungee Gum : une aura élastique et collante attache la cible (12 blocs). Tant que le lien tient (10 s), elle est
     * ramenée vers Hisoka dès qu'elle s'éloigne de plus de 5 blocs. Relancer : le lien se contracte d'un coup.
     */
    public static final Technique HISOKA_BUNGEE_GUM = register(new BungeeGum("hisoka_bungee_gum", NenType.TRANSMUTER, 20, 30,
            12, 200));
    /** Texture Surprise : Hisoka recouvre son corps d'une fausse texture et disparaît 8 s ; les mobs le perdent de vue. */
    public static final Technique HISOKA_TEXTURE_SURPRISE = register(new TextureSurprise("hisoka_texture_surprise",
            NenType.TRANSMUTER, 40, 500, 160)).requiresNenLevel(10);
    /** Cartes renforcées : une carte à jouer lancée comme une lame (18 blocs). */
    public static final Technique HISOKA_CARDS = register(new CardThrow("hisoka_cards", NenType.TRANSMUTER, 10, 30, 6f));

    // =====================================================================
    // Types de techniques réutilisables
    // =====================================================================

    public record Effect(Holder<MobEffect> effect, int ticks, int amplifier) {
        MobEffectInstance create(float power) {
            // Sans les bulles d'effet de Minecraft (direction artistique : pas de particules vanilla)
            return new MobEffectInstance(effect, Math.round(ticks * Math.max(0.5f, power)), amplifier, false, false, true);
        }
    }

    public static DamageSource damageFrom(LivingEntity caster) {
        DamageSource base = caster instanceof Player player
                ? caster.damageSources().playerAttack(player)
                : caster.damageSources().mobAttack(caster);
        return new NenDamageSource(base.typeHolder(), caster, caster);
    }

    /** Allure d'une technique (direction artistique : formes dessinées, pas de particules de Minecraft). */
    public enum Style {
        IMPACT, SLASH, ORB, BOLT, CHAIN, NEEDLE, SHOCKWAVE, FLARE, CRACKLE, HOLY_CHAIN, WARP_FIST, NEEDLE_CROWN, PUPPET,
        /** Chaîne lancée en fouet, pointe lestée, qui claque puis revient. */
        CHAIN_THROW,
        /** Chaîne à seringue plantée dans la poitrine : l'aura remonte vers le lanceur. */
        STEAL_CHAIN,
        /** Yoyo de Nen : un fil et un disque lumineux qui file vers la cible et revient. */
        YOYO,
        /** Fils de Nen fins (Machi, toiles), sans maillons. */
        THREAD
    }

    /** Allure : style, couleur d'aura, taille. */
    public record Look(Style style, int color, float size) {}

    static void sound(LivingEntity at, SoundEvent sound) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, 0.8f, 1f);
    }

    /** Effet visuel d'une frappe : sur la cible touchée, ou vers le point visé si elle rate. */
    static void showStrike(Look look, LivingEntity caster, @Nullable LivingEntity target, Vec3 end, int holdTicks) {
        Vec3 at = target != null ? target.getBoundingBox().getCenter() : end;
        switch (look.style()) {
            case IMPACT -> {
                NenFx.impact(caster, at, target != null ? look.size() : look.size() * 0.6f, look.color());
                if (target != null && look.size() >= 2f) NenFx.shockwave(target, look.size() * 1.2f, look.color());
            }
            case SLASH -> NenFx.slash(caster, at, look.size(), look.color());
            case ORB -> NenFx.orb(caster, target, end, look.size(), look.color());
            case WARP_FIST -> NenFx.warpFist(caster, target, end, look.size(), look.color());
            case BOLT -> {
                NenFx.bolt(caster, target, end, look.color());
                // La cible reste parcourue d'arcs le temps de la paralysie
                if (target != null) {
                    NenFx.crackle(target, look.color(), Math.max(20, holdTicks));
                    NenFx.shockwave(target, 1.6f, look.color());
                }
            }
            case CHAIN -> NenFx.chain(caster, target, end, look.color(), target != null ? holdTicks : 14, NenFx.CHAIN_JAIL);
            case CHAIN_THROW -> NenFx.chain(caster, target, end, look.color(), 14, NenFx.CHAIN_THROW);
            case STEAL_CHAIN -> NenFx.chain(caster, target, end, look.color(), target != null ? 30 : 14, NenFx.CHAIN_STEAL);
            case THREAD -> NenFx.chain(caster, target, end, look.color(), target != null ? holdTicks : 14, NenFx.THREAD);
            case YOYO -> {
                NenFx.chain(caster, target, end, look.color(), 16, NenFx.YOYO);
                if (target != null) NenFx.crackle(target, look.color(), 20); // l'électricité reste sur la cible touchée
            }
            case NEEDLE -> NenFx.needle(caster, target, end, target != null ? holdTicks : 14);
            default -> NenFx.impact(caster, at, look.size(), look.color());
        }
    }

    /** Effet visuel sur soi (renforcements, soins). */
    static void showSelf(Look look, LivingEntity caster, int holdTicks) {
        switch (look.style()) {
            case CRACKLE -> {
                NenFx.flare(caster, look.size(), look.color());
                NenFx.crackle(caster, look.color(), holdTicks);
            }
            case HOLY_CHAIN -> NenFx.holyChain(caster, look.color(), 50);
            case PUPPET -> {
                NenFx.flare(caster, look.size(), look.color());
                NenFx.puppetStrings(caster, look.color(), holdTicks);
            }
            case NEEDLE_CROWN -> {
                NenFx.flare(caster, look.size(), look.color());
                NenFx.needleCrown(caster, look.color(), holdTicks);
            }
            default -> NenFx.flare(caster, look.size(), look.color());
        }
    }

    // ---------- Coups de base (sans Nen, dès le début, à la fin de la liste du menu) ----------

    /** Identifiants des coups de base, dans l'ordre du menu. */
    public static final List<String> BASE = List.of("basic_attack", "basic_kick", "basic_charged");

    public static final Technique BASIC_ATTACK = register(new BaseMove("basic_attack", 12, 4, 0.08f) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            com.evandouard.hxh.combat.Combat.resetHeldWeapon(caster);
            return com.evandouard.hxh.combat.Combat.basicPunch(caster) != null;
        }
    });
    public static final Technique BASIC_KICK = register(new BaseMove("basic_kick", 30, 10, 0.2f) {
        @Override
        public boolean perform(LivingEntity caster, float power) {
            com.evandouard.hxh.combat.Combat.resetHeldWeapon(caster);
            return com.evandouard.hxh.combat.Combat.kickNow(caster) != null;
        }
    });
    public static final Technique BASIC_CHARGED = register(new BaseMove("basic_charged", 40, 12, 0.28f) {
        @Override
        public boolean isCharged() {
            return true;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.strike");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            com.evandouard.hxh.combat.Combat.resetHeldWeapon(caster);
            com.evandouard.hxh.combat.Combat.startStrike(caster);
            return true;
        }
    });

    /** Coup de base : gratuit, sans Nen ; recharge {@code base} ticks, moins {@code perEndurance} par niveau d'Endurance. */
    public abstract static class BaseMove extends Technique {
        private final int min;
        private final float perEndurance;

        BaseMove(String id, int base, int min, float perEndurance) {
            super(id, NenType.ENHANCER, 0, base);
            this.min = min;
            this.perEndurance = perEndurance;
        }

        @Override
        public boolean isBase() {
            return true;
        }

        @Override
        public int cooldownFor(com.evandouard.hxh.data.HunterData data) {
            int endurance = data.level(com.evandouard.hxh.data.Stat.ENDURANCE);
            return Math.max(min, Math.round(cooldownTicks() - endurance * perEndurance));
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.melee");
        }
    }

    /** Technique qu'on charge en maintenant la touche, puis qu'on lance en boule (voir {@link NenCharge}). */
    public static class ChargedOrb extends Technique {
        final float drainPerTick, minSpent, baseDamage, damagePerAura;
        final int maxTicks, color;
        /** Version sans retenue : la boule enfle une fois puis se recondense, aveuglante. */
        boolean epic;
        /** Multiplie la taille de la trace et de l'explosion. */
        float blastScale = 1f;
        /** Jajanken : même début que les autres (voix, garde). */
        boolean jajanken;

        ChargedOrb(String id, NenType category, int startCost, int cooldown, float drainPerTick, int maxTicks,
                   float minSpent, float baseDamage, float damagePerAura, int color) {
            super(id, category, startCost, cooldown);
            this.drainPerTick = drainPerTick;
            this.maxTicks = maxTicks;
            this.minSpent = minSpent;
            this.baseDamage = baseDamage;
            this.damagePerAura = damagePerAura;
            this.color = color;
        }

        ChargedOrb jajanken() {
            this.jajanken = true;
            return this;
        }

        ChargedOrb epic(float blastScale) {
            this.epic = true;
            this.blastScale = blastScale;
            return this;
        }

        public boolean isEpic() {
            return epic;
        }

        @Override
        public boolean isUltimate() {
            return isEpic() || super.isUltimate();
        }

        @Override
        public boolean isCharged() {
            return true;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.charged",
                    com.evandouard.hxh.nen.NenCost.shown(drainPerTick * 20), maxTicks / 20);
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            NenCharge.start(caster, this, power);
            return true;
        }
    }

    /** Lame d'aura lancée tout droit (voir {@link NenProjectile#BLADE}). */
    public static class Blade extends Technique {
        private final float damage;
        private final int color;

        Blade(String id, NenType category, int cost, int cooldown, float damage, int color) {
            super(id, category, cost, cooldown);
            this.damage = damage;
            this.color = color;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.projectile",
                    (int) NenProjectile.BLADE_RANGE);
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            NenProjectile.launch(caster, NenProjectile.BLADE, power, damage * power, color);
            sound(caster, SoundEvents.PLAYER_ATTACK_SWEEP);
            return true;
        }
    }

    /** Technique décrite mais pas encore jouable (personnages en réflexion). */
    public static final class Idea extends Technique {
        public Idea(String id, NenType category) {
            super(id, category, 0, 0);
        }

        @Override
        public boolean implemented() {
            return false;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.idea");
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            return false;
        }
    }

    /** Enregistre une technique-idée (appelé par HatsuKits pour les personnages à venir). */
    static Technique idea(String id, NenType category) {
        return register(new Idea(id, category));
    }

    /** Frappe une cible devant soi (au corps à corps ou à distance). */
    static class Strike extends Technique {
        private final double range, minDot;
        private final float damage, knockback;
        private final List<Effect> effects;
        private final Look look;
        private final SoundEvent sound;

        Strike(String id, NenType category, int cost, int cooldown, double range, double minDot, float damage,
               float knockback, List<Effect> effects, Look look, SoundEvent sound) {
            super(id, category, cost, cooldown);
            this.range = range;
            this.minDot = minDot;
            this.damage = damage;
            this.knockback = knockback;
            this.effects = effects;
            this.look = look;
            this.sound = sound;
        }

        /** Durée de l'effet le plus long (une chaîne reste enroulée, une aiguille reste plantée, aussi longtemps). */
        private int holdTicks(float power) {
            int t = 20;
            for (Effect e : effects) t = Math.max(t, Math.round(e.ticks() * Math.max(0.5f, power)));
            return t;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.target",
                    String.format(java.util.Locale.ROOT, "%.1f", range));
        }

        @Override
        public double aiRange() {
            return range;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity target = Targeting.inFront(caster, range, minDot);
            if (target == null) {
                // Raté : la technique part quand même vers le point visé et abîme le décor qu'elle percute
                Vec3 end = caster.getEyePosition().add(caster.getLookAngle().scale(range));
                com.evandouard.hxh.combat.Impacts.missedStrike(caster, range, damage * power);
                showStrike(look, caster, null, end, 0);
                caster.level().playSound(null, end.x, end.y, end.z, sound, SoundSource.PLAYERS, 0.8f, 1f);
                return false;
            }
            showStrike(look, caster, target, target.getBoundingBox().getCenter(), holdTicks(power));
            target.invulnerableTime = 0;
            target.hurt(damageFrom(caster), damage * power);
            if (knockback > 0) target.knockback(knockback * power, caster.getX() - target.getX(), caster.getZ() - target.getZ());
            for (Effect e : effects) target.addEffect(e.create(power), caster);
            sound(target, sound);
            return true;
        }
    }

    /** Onde de choc autour du lanceur. */
    static class Blast extends Technique {
        private final double radius;
        private final float damage, knockback;
        private final Look look;
        private final SoundEvent sound;

        Blast(String id, NenType category, int cost, int cooldown, double radius, float damage, float knockback,
              Look look, SoundEvent sound) {
            super(id, category, cost, cooldown);
            this.radius = radius;
            this.damage = damage;
            this.knockback = knockback;
            this.look = look;
            this.sound = sound;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.area",
                    String.format(java.util.Locale.ROOT, "%.0f", radius));
        }

        @Override
        public double aiRange() {
            return radius;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            double radius = this.radius * NenAffinity.sizeFactor(caster, this); // plus petite hors de son type
            List<LivingEntity> targets = Targeting.around(caster, radius);
            for (LivingEntity t : targets) {
                t.invulnerableTime = 0;
                t.hurt(damageFrom(caster), damage * power);
                t.knockback(knockback * power, caster.getX() - t.getX(), caster.getZ() - t.getZ());
            }
            NenFx.shockwave(caster, (float) radius, look.color());
            NenFx.impact(caster, caster.position().add(0, 0.3, 0), 1.6f, look.color());
            for (LivingEntity t : targets) NenFx.impactOn(caster, t, 1f, look.color());
            sound(caster, sound);
            return true; // l'onde part même sans cible
        }
    }

    /**
     * Émission en cône depuis la paume (Papier de Gon) : touche toutes les cibles dans le cône et les projette dans
     * la direction du regard.
     */
    public static class PalmWave extends Technique {
        private final double length, cosHalfAngle, halfAngle;
        private final float damage, push;
        private final int color;

        PalmWave(String id, NenType category, int cost, int cooldown, double length, double halfAngleDeg,
                 float damage, float push, int color) {
            super(id, category, cost, cooldown);
            this.length = length;
            this.halfAngle = halfAngleDeg;
            this.cosHalfAngle = Math.cos(Math.toRadians(halfAngleDeg));
            this.damage = damage;
            this.push = push;
            this.color = color;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.cone",
                    String.format(java.util.Locale.ROOT, "%.0f", length), String.format(java.util.Locale.ROOT, "%.0f", halfAngle));
        }

        @Override
        public double aiRange() {
            return length * 0.8;
        }

        /** Cibles dans le cône devant le regard. */
        public List<LivingEntity> targets(LivingEntity caster) {
            net.minecraft.world.phys.Vec3 eye = caster.getEyePosition();
            net.minecraft.world.phys.Vec3 look = caster.getLookAngle();
            List<LivingEntity> out = new java.util.ArrayList<>();
            for (LivingEntity e : caster.level().getEntitiesOfClass(LivingEntity.class,
                    caster.getBoundingBox().inflate(length), e -> e != caster && e.isAlive() && !e.isSpectator())) {
                net.minecraft.world.phys.Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                double d = to.length();
                if (d < 1e-4 || d > length + e.getBbWidth()) continue;
                // tolérance : la largeur de la cible compte, pour qu'un mob tout proche ne passe pas « à côté »
                double slack = Math.atan2(e.getBbWidth() * 0.6, d);
                if (Math.acos(Math.min(1, to.normalize().dot(look))) > Math.acos(cosHalfAngle) + slack) continue;
                out.add(e);
            }
            return out;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            net.minecraft.world.phys.Vec3 look = caster.getLookAngle();
            List<LivingEntity> hit = targets(caster);
            for (LivingEntity t : hit) {
                t.invulnerableTime = 0;
                t.hurt(damageFrom(caster), damage * power);
                double kb = push * power * (1 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
                t.setDeltaMovement(t.getDeltaMovement().add(look.x * kb, 0.35 + Math.max(0, look.y) * kb, look.z * kb));
                t.hurtMarked = true;
                NenFx.impactOn(caster, t, 1.3f, color);
            }
            NenFx.palmWave(caster, length, color);
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.6f);
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.8f);
            return true; // l'aura part même sans cible
        }
    }

    /**
     * Papier de Gon : même début que tous les Jajanken (voix « Jajanken », garde), puis la paume s'ouvre au bout d'un
     * court instant. L'adversaire ne voit pas encore que ce sera du Papier.
     */
    public static final class JajankenPaper extends PalmWave {
        /** Ticks entre la garde et la vague (courte, pour rester vive). */
        public static final int WINDUP = 12;

        JajankenPaper(String id, NenType category, int cost, int cooldown, double length, double halfAngleDeg,
                      float damage, float push, int color) {
            super(id, category, cost, cooldown, length, halfAngleDeg, damage, push, color);
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            Jajanken.begin(caster, false, WINDUP);
            NenTasks.later(WINDUP, () -> {
                if (caster.isAlive()) {
                    Jajanken.voice(caster, Jajanken.Hand.PAPER);
                    com.evandouard.hxh.combat.CombatAnimations.play(caster, com.evandouard.hxh.combat.CombatAnim.JAJANKEN_STRIKE);
                    performNow(caster, power);
                }
            });
            return true;
        }

        /** La vague elle-même, sans la garde (tests et suite du coup). */
        public boolean performNow(LivingEntity caster, float power) {
            return super.perform(caster, power);
        }
    }

    /** Soin d'un patient par une poupée invoquée (Docteur Blythe). */
    public static final class DollHeal extends Technique {
        private final float perPulse;
        private final float drain;

        DollHeal(String id, NenType category, int cost, int cooldown, float perPulse, float drain) {
            super(id, category, cost, cooldown);
            this.perPulse = perPulse;
            this.drain = drain;
        }

        public float drain() {
            return drain;
        }

        @Override
        public boolean isHeal() {
            return true;
        }

        /** Maintenu : la recharge part au relâchement. */
        @Override
        public boolean isCharged() {
            return true;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.hold_doll",
                    com.evandouard.hxh.nen.NenCost.shownText(drain * 20));
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            // Doctor Blythe soigne un allié devant Pitou, sinon Pitou elle-même ; jamais l'adversaire
            LivingEntity patient = com.evandouard.hxh.nen.Targeting.inFront(caster, 6, 0.8);
            // alliés, et pour un joueur tout être pacifique (animal, villageois…) ; jamais un monstre ni l'adversaire d'un mob
            boolean healable = patient != null && (Kinds.isAlly(caster, patient)
                    || !(caster instanceof net.minecraft.world.entity.Mob) && !(patient instanceof net.minecraft.world.entity.monster.Enemy));
            if (!healable) patient = caster;
            LingeringNen.startHeldDoll(caster, patient, this, perPulse * power, drain);
            caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LingeringNen.DOLL_MAX_HOLD, 6,
                    false, false, false));
            sound(caster, SoundEvents.AMETHYST_BLOCK_CHIME);
            return true;
        }
    }

    /** Bungee Gum d'Hisoka : attacher, puis contracter. */
    public static final class BungeeGum extends Technique {
        private final double range;
        private final int ticks;

        BungeeGum(String id, NenType category, int cost, int cooldown, double range, int ticks) {
            super(id, category, cost, cooldown);
            this.range = range;
            this.ticks = ticks;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.gum", (int) range);
        }

        @Override
        public double aiRange() {
            return range * 0.8;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            LivingEntity held = LingeringNen.gumTarget(caster);
            if (held != null) {
                // second appui : autre mob en face → les deux se rapprochent ; accroupi sur un bloc ou le sol → la
                // cible est attirée vers ce point ; sinon elle revient contre Hisoka
                LivingEntity other = com.evandouard.hxh.nen.Targeting.inFront(caster, range, 0.9);
                if (other != null && other != held && LingeringNen.snapGumTogether(caster, other, power)) {
                    sound(caster, SoundEvents.SLIME_JUMP);
                    return true;
                }
                if (caster.isShiftKeyDown()) {
                    var hit = caster.pick(range, 0f, false);
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                            && LingeringNen.snapGumTo(caster, hit.getLocation(), power)) {
                        sound(caster, SoundEvents.SLIME_JUMP);
                        return true;
                    }
                }
            }
            if (LingeringNen.snapGum(caster, power)) {
                sound(caster, SoundEvents.SLIME_JUMP);
                return true;
            }
            LivingEntity target = com.evandouard.hxh.nen.Targeting.inFront(caster, range, 0.9);
            if (target == null) return false;
            LingeringNen.attachGum(caster, target, ticks);
            sound(caster, SoundEvents.SLIME_SQUISH);
            return true;
        }
    }

    /** Texture Surprise : camouflage. */
    public static final class TextureSurprise extends Technique {
        private final int ticks;

        TextureSurprise(String id, NenType category, int cost, int cooldown, int ticks) {
            super(id, category, cost, cooldown);
            this.ticks = ticks;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            com.evandouard.hxh.nen.NenSenses.nenHide(caster, ticks);
            for (net.minecraft.world.entity.Mob mob : caster.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                    caster.getBoundingBox().inflate(24), m -> m.getTarget() == caster)) {
                mob.setTarget(null);
            }
            NenFx.cardBurst(caster);
            sound(caster, SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
    }

    /** Carte à jouer renforcée lancée comme une lame. */
    public static final class CardThrow extends HeldStrike {
        /** Charge minimale (0..1) pour passer de la carte unique à l'éventail. */
        public static final float FAN_CHARGE = 0.35f;
        public static final int FAN_MIN = 3, FAN_MAX = 7;
        private final float damage;

        CardThrow(String id, NenType category, int cost, int cooldown, float damage) {
            super(id, category, cost, cooldown, 30, NenFx.HISOKA);
            this.damage = damage;
        }

        @Override
        public net.minecraft.network.chat.Component conditions() {
            return net.minecraft.network.chat.Component.translatable("technique.hxh.cond.projectile",
                    (int) NenProjectile.CARD_RANGE);
        }

        /** Nombre de cartes pour une charge donnée : 1 en simple pression, puis 3 à 7 en éventail. */
        public static int cardsFor(float charge) {
            if (charge < FAN_CHARGE) return 1;
            return FAN_MIN + Math.round((FAN_MAX - FAN_MIN) * Math.min(1f, (charge - FAN_CHARGE) / (1f - FAN_CHARGE)));
        }

        @Override
        protected void strike(LivingEntity caster, float power, float charge) {
            int n = cardsFor(charge);
            if (n == 1) {
                NenProjectile.launch(caster, NenProjectile.CARD, power, damage * power, NenFx.HISOKA);
            } else {
                float spread = 40f + 30f * charge; // ouverture totale de l'éventail, en degrés
                for (int i = 0; i < n; i++) {
                    float off = -spread / 2f + spread * i / (n - 1);
                    NenProjectile.launch(caster, NenProjectile.CARD, power, damage * power * 0.8f, NenFx.HISOKA, off);
                }
            }
            sound(caster, SoundEvents.PLAYER_ATTACK_SWEEP);
        }
    }

    /** Renforcement sur soi. */
    static class SelfBuff extends Technique {
        private final List<Effect> effects;
        private final Look look;
        private final SoundEvent sound;

        SelfBuff(String id, NenType category, int cost, int cooldown, List<Effect> effects,
                 Look look, SoundEvent sound) {
            super(id, category, cost, cooldown);
            this.effects = effects;
            this.look = look;
            this.sound = sound;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            int hold = 20;
            for (Effect e : effects) {
                MobEffectInstance inst = e.create(power);
                caster.addEffect(inst, caster);
                hold = Math.max(hold, inst.getDuration());
            }
            showSelf(look, caster, hold);
            sound(caster, sound);
            return true;
        }
    }

    /** Soin instantané sur soi. */
    static final class SelfHeal extends Technique {
        private final float amount;
        private final Look look;
        private final SoundEvent sound;

        SelfHeal(String id, NenType category, int cost, int cooldown, float amount,
                 Look look, SoundEvent sound) {
            super(id, category, cost, cooldown);
            this.amount = amount;
            this.look = look;
            this.sound = sound;
        }

        @Override
        public boolean isHeal() {
            return true;
        }

        @Override
        public boolean perform(LivingEntity caster, float power) {
            caster.heal(amount * power);
            showSelf(look, caster, 40);
            sound(caster, sound);
            return true;
        }
    }

    // Coups secrets de famille (enregistrés après tout le reste)
    static {
        FamilyMoves.init();
        ArenaChallengers.init();
    }
}
