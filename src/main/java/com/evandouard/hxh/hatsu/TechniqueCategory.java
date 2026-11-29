package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.NenType;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Catégorie d'une technique, visible du joueur (menu K, écran des techniques) et dans le doc. Elle dit sur quoi la
 * technique repose : de l'aura brute (Nen pur, que Ging peut copier), une propriété de l'aura (Bungee Gum,
 * électricité), un objet matérialisé (chaînes), une règle unique (Hakoware)… La table vient de
 * {@code data/hxh/technique_categories.json} ; une technique absente prend une catégorie déduite de son type.
 */
public enum TechniqueCategory {
    /** Aura brute renforcée ou émise, sans forme ni propriété (Jajanken, ondes, boules, rayons) : Ging peut la copier. */
    PURE_NEN("pure_nen", 0xFFFFD27A),
    /** Aura façonnée en une forme qui agit seule (dragons de Zeno, statue de Netero, démons de Razor). */
    SHAPED_AURA("shaped_aura", 0xFFFFB067),
    /** L'aura prend une propriété (élastique, électricité, feu, fils). */
    PROPERTY("property", 0xFF7FD8FF),
    /** Objet ou être matérialisé (chaînes, Blinky, Cookie, Pot-Clean). */
    CONJURATION("conjuration", 0xFFC6A2FF),
    /** Contrôle d'êtres, d'objets ou de son propre corps de l'extérieur (aiguilles, antennes, fumée). */
    MANIPULATION("manipulation", 0xFF9BE59B),
    /** Règle unique au Hatsu de son porteur (Hakoware, Chasseur de compétences, Chaîne du jugement). */
    SPECIAL("special", 0xFFFF7FB8),
    /** Capacité du corps lui-même (griffes, queue, bras-armes des Fourmis-Chimères). */
    BODY("body", 0xFFE0A07A),
    /** Technique d'arme renforcée par le Nen (sabre, cartes). */
    WEAPON("weapon", 0xFFD0D0D0),
    /** Soin ou renforcement de soi ou des alliés. */
    SUPPORT("support", 0xFF8FE3A8),
    /** Coup de base, sans Nen. */
    BASIC("basic", 0xFFBFBFBF),
    /** Coup secret de famille, propre au sang. */
    FAMILY("family", 0xFFE6C36B);

    public final String id;
    public final int color;

    TechniqueCategory(String id, int color) {
        this.id = id;
        this.color = color;
    }

    public Component label() {
        return Component.translatable("category.hxh." + id);
    }

    public Component description() {
        return Component.translatable("category.hxh." + id + ".desc");
    }

    private static Map<String, TechniqueCategory> table;

    private static synchronized Map<String, TechniqueCategory> table() {
        if (table != null) return table;
        Map<String, TechniqueCategory> map = new HashMap<>();
        try (InputStream in = TechniqueCategory.class.getResourceAsStream("/data/hxh/technique_categories.json")) {
            if (in != null) {
                JsonObject cats = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject()
                        .getAsJsonObject("categories");
                for (var e : cats.entrySet()) {
                    TechniqueCategory c = byId(e.getValue().getAsString());
                    if (c != null) map.put(e.getKey(), c);
                    else HxHMod.LOGGER.warn("Catégorie inconnue pour {} : {}", e.getKey(), e.getValue());
                }
            }
        } catch (Exception ex) {
            HxHMod.LOGGER.error("Table des catégories de techniques illisible", ex);
        }
        table = map;
        return table;
    }

    public static TechniqueCategory byId(String id) {
        for (TechniqueCategory c : values()) if (c.id.equals(id)) return c;
        return null;
    }

    /** Catégorie de la technique : celle de la table, sinon déduite. */
    public static TechniqueCategory of(Technique t) {
        if (t.isBase()) return BASIC;
        if (t.isFamily()) return FAMILY;
        TechniqueCategory c = table().get(t.id());
        if (c != null) return c;
        if (t.isHeal()) return SUPPORT;
        NenType type = t.category();
        if (type == null) return PURE_NEN;
        return switch (type) {
            case ENHANCER, EMITTER -> PURE_NEN;
            case TRANSMUTER -> PROPERTY;
            case CONJURER -> CONJURATION;
            case MANIPULATOR -> MANIPULATION;
            default -> SPECIAL;
        };
    }

    /** Vrai si la technique est listée dans la table (les autres ont une catégorie devinée). */
    public static boolean listed(Technique t) {
        return table().containsKey(t.id());
    }
}
