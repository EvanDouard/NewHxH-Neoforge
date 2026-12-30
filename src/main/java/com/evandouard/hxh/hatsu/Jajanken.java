package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.combat.CombatAnim;
import com.evandouard.hxh.combat.CombatAnimations;
import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.sound.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ce que tous les Jajanken ont en commun. Comme dans le manga, l'adversaire ne sait pas ce qui vient : la voix
 * « Jajanken », la pose de garde et l'aura au poing sont <b>identiques</b> pour Pierre, Ciseaux et Papier, normaux ou
 * sans retenue. Seul le relâchement (et sa voix : « Guu », « Choki », « Paa ») dévoile la technique.
 */
public final class Jajanken {
    private Jajanken() {}

    /** Les trois mains. */
    public enum Hand {
        ROCK, SCISSORS, PAPER;

        SoundEvent sound() {
            return switch (this) {
                case ROCK -> ModSounds.JAJANKEN_ROCK.get();
                case SCISSORS -> ModSounds.JAJANKEN_SCISSORS.get();
                case PAPER -> ModSounds.JAJANKEN_PAPER.get();
            };
        }
    }

    /**
     * Début commun : voix « Jajanken », pose de garde (JAJANKEN_READY, ou sa version ultime) et, si {@code fxTicks > 0},
     * l'aura de garde au poing pendant ce temps.
     */
    public static void begin(LivingEntity entity, Hand hand, boolean epic, int fxTicks) {
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.JAJANKEN_CALL.get(),
                SoundSource.PLAYERS, 1f, 1f);
        CombatAnimations.play(entity, epic ? CombatAnim.JAJANKEN_READY_EPIC : CombatAnim.JAJANKEN_READY);
        if (fxTicks > 0 && entity.level() instanceof ServerLevel level) {
            // Ciseaux : l'aura prend la forme d'une lame au bout des doigts (taille négative), les autres : une boule au poing
            float size = hand == Hand.SCISSORS ? (epic ? -2f : -1f) : (epic ? 2f : 1f);
            NenFx.send(level, NenFx.Kind.JAJANKEN_CHARGE, entity, null, entity.position(), size,
                    epic ? 0xFFFFFFFF : NenFx.ENHANCER, fxTicks);
        }
    }

    /** La voix du relâchement : dit la main choisie. */
    public static void voice(LivingEntity entity, Hand hand) {
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), hand.sound(), SoundSource.PLAYERS, 1f, 1f);
    }
}
