package com.evandouard.hxh.network;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.hatsu.Characters;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.Technique;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * Client → serveur : gestion des techniques depuis le menu (touche K). {@code select} choisit la technique active,
 * {@code remove} retire une technique ajoutée ou une copie de Ging (mise sur liste noire), {@code unban} retire une
 * technique de la liste noire de Ging, {@code add} ajoute n'importe quelle technique — en créatif seulement.
 */
public record TechniqueRosterPayload(String action, String techniqueId) implements CustomPacketPayload {
    public static final Type<TechniqueRosterPayload> TYPE = new Type<>(HxHMod.id("technique_roster"));

    public static final StreamCodec<ByteBuf, TechniqueRosterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, TechniqueRosterPayload::action,
            ByteBufCodecs.STRING_UTF8, TechniqueRosterPayload::techniqueId,
            TechniqueRosterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TechniqueRosterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            String msg = apply(context.player(), payload.action(), payload.techniqueId());
            if (msg != null) context.player().displayClientMessage(Component.translatable(msg), true);
        });
    }

    /** Applique l'action côté serveur. @return clé du message de refus, ou null si c'est fait */
    @Nullable
    public static String apply(Player player, String action, String id) {
        Technique t = Techniques.get(id);
        if (t == null || !t.implemented()) return "message.hxh.roster.unknown";
        HunterData d = HunterStats.get(player);
        switch (action) {
            case "select" -> {
                return Hatsu.select(player, id) ? null : "message.hxh.roster.not_owned";
            }
            case "add" -> {
                if (!player.getAbilities().instabuild) return "message.hxh.roster.creative_only"; // créatif (capacité, pas isCreative : faussée sur les joueurs factices des tests)
                if (Hatsu.techniqueIds(d).contains(id)) return "message.hxh.roster.already";
                d.giveTechnique(id);
                if (!t.needsNoNen() && !d.nenUnlocked()) NenModes.unlock(player);
                return null;
            }
            case "remove" -> {
                String selectedId = Hatsu.techniqueIds(d).get(Math.floorMod(d.selected(), Hatsu.techniqueIds(d).size()));
                boolean done = d.takeTechnique(id) || (Characters.gingHasCopy(d, t) && Characters.gingForget(d, t, true));
                if (!done) return "message.hxh.roster.locked";
                // garde la même technique active si elle est toujours là
                int keep = Hatsu.techniqueIds(d).indexOf(selectedId);
                d.setSelected(Math.max(0, keep));
                return null;
            }
            case "unban" -> {
                return Characters.gingForget(d, t, false) ? null : "message.hxh.roster.not_banned";
            }
            default -> {
                return "message.hxh.roster.unknown";
            }
        }
    }

    /** Une technique du menu que le joueur peut retirer : ajoutée (créatif, commande) ou copiée par Ging. */
    public static boolean removable(HunterData d, String id) {
        return d.givenTechniques().contains(id) || Characters.gingHasCopy(d, Techniques.get(id));
    }
}
