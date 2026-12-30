package com.evandouard.hxh.sound;

import com.evandouard.hxh.HxHMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Sons du mod. Chaque événement est décrit dans {@code assets/hxh/sounds.json} : tant qu'aucun fichier n'est fourni, il
 * rejoue un son de base de Minecraft (type « event »). Pour mettre un vrai enregistrement : déposer le .ogg dans
 * {@code assets/hxh/sounds/} et remplacer l'entrée correspondante dans sounds.json par {@code {"name": "hxh:<fichier>"}}.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, HxHMod.MODID);

    /** Souffle d'air d'un coup de pied (départ du coup, qu'il touche ou non). */
    public static final DeferredHolder<SoundEvent, SoundEvent> KICK_WHOOSH = reg("kick_whoosh");
    /** Impact sourd d'un coup de pied qui touche. */
    public static final DeferredHolder<SoundEvent, SoundEvent> KICK_HIT = reg("kick_hit");

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HxHMod.id(name)));
    }
}
