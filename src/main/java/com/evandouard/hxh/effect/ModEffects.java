package com.evandouard.hxh.effect;

import com.evandouard.hxh.HxHMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Effets « témoins » : ils ne font rien par eux-mêmes, ils rappellent au joueur que le Gyo ou l'En
 * est actif, avec l'affichage d'effet de potion qu'il connaît déjà.
 */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HxHMod.MODID);

    public static final DeferredHolder<MobEffect, NenEffect> GYO = EFFECTS.register("gyo", () -> new NenEffect(0xFFD27F));
    public static final DeferredHolder<MobEffect, NenEffect> EN = EFFECTS.register("en", () -> new NenEffect(0x7FC8FF));
    /** Ko en cours (durée selon la maîtrise). */
    public static final DeferredHolder<MobEffect, NenEffect> KO = EFFECTS.register("ko", () -> new NenEffect(0xFF8A3C));
    /**
     * Yeux écarlates (Colère écarlate des Kurta) : le Nen devient Spécialisation le temps de l'effet et toutes les
     * catégories passent à 100 % d'efficacité. Rien d'autre (ni Force, ni Résistance). Voir NenAffinity.
     */
    public static final DeferredHolder<MobEffect, NenEffect> SCARLET_EYES = EFFECTS.register("scarlet_eyes", () -> new NenEffect(0xE0263A));
    /** Serment en cours : rappel permanent. */
    public static final DeferredHolder<MobEffect, NenEffect> VOW = EFFECTS.register("vow", () -> new NenEffect(0xFFD23F));

    /** Peur : face à une aura écrasante, on bouge moins vite ; côté client, la vue se dézoome comme une crise de panique. */
    public static final DeferredHolder<MobEffect, MobEffect> FEAR = EFFECTS.register("fear", () -> new FearEffect()
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, HxHMod.id("fear_speed"),
                    -0.15, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Malédiction de Nen : l'aura rancunière d'un manieur vaincu s'accroche. Dégâts −15 %, régénération d'aura
     * divisée par deux. Ni le lait ni le temps ne l'enlèvent vite : il faut un exorciste.
     */
    public static final DeferredHolder<MobEffect, MobEffect> NEN_CURSE = EFFECTS.register("nen_curse", () -> new CurseEffect()
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE, HxHMod.id("nen_curse_damage"),
                    -0.15, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Temps ralenti (Faster ! Faster ! de Killua) : repère visible pour qui est pris dans la bulle, afin de comprendre
     * que c'est Killua qui le freine et non un bug. Le ralentissement lui-même est porté par TimeSlow.
     */
    public static final DeferredHolder<MobEffect, MobEffect> TIME_SLOWED = EFFECTS.register("time_slowed", () -> new MobEffect(MobEffectCategory.HARMFUL, 0x4A8BFF) {}
            .addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, HxHMod.id("time_slowed_speed"),
                    -0.5, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /**
     * Arme de Crazy Slot en main (invisible dans l'inventaire) : le niveau de l'effet est le numéro de l'arme tirée.
     * Synchronisé au client, qui dessine l'arme dans la main et bloque minage, pose et changement d'outil.
     */
    public static final DeferredHolder<MobEffect, MobEffect> KITE_WEAPON = EFFECTS.register("kite_weapon", () -> new MobEffect(MobEffectCategory.NEUTRAL, 0xE6E6FA) {});

    private ModEffects() {}

    public static final class CurseEffect extends MobEffect {
        CurseEffect() {
            super(MobEffectCategory.HARMFUL, 0x8A1A3A);
        }

        /** Aucun remède ordinaire (lait, totem) : seul l'exorcisme l'enlève. */
        @Override
        public void fillEffectCures(java.util.Set<net.neoforged.neoforge.common.EffectCure> cures,
                                    net.minecraft.world.effect.MobEffectInstance instance) {
            cures.clear();
        }
    }

    public static final class FearEffect extends MobEffect {
        FearEffect() {
            super(MobEffectCategory.HARMFUL, 0x3A2A4A);
        }
    }

    public static final class NenEffect extends MobEffect {
        NenEffect(int color) {
            super(MobEffectCategory.BENEFICIAL, color);
        }
    }
}
