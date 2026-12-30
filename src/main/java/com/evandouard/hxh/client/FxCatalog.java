package com.evandouard.hxh.client;

import java.util.List;
import java.util.Map;

/**
 * Quels effets (sortes de {@link com.evandouard.hxh.fx.NenFx.Kind}) chaque technique utilise : sert au menu de réglage
 * (onglet FX) pour choisir un personnage, puis une technique, et voir tout de suite les effets à régler.
 * Pour l'instant : le kit de Gon (le reste des kits viendra au fur et à mesure).
 */
public final class FxCatalog {
    private FxCatalog() {}

    private static final List<String> JAJANKEN_COMMON = List.of("JAJANKEN_CHARGE", "JAJANKEN_STRIKE");

    private static final Map<String, List<String>> BY_TECHNIQUE = Map.ofEntries(
            Map.entry("gon_rock", List.of("JAJANKEN_CHARGE", "JAJANKEN_STRIKE", "IMPACT")),
            Map.entry("gon_rock_epic", List.of("JAJANKEN_CHARGE", "JAJANKEN_STRIKE", "IMPACT", "SHOCKWAVE", "QUAKE")),
            Map.entry("gon_scissors", List.of("JAJANKEN_CHARGE", "SLASH", "IMPACT")),
            Map.entry("gon_scissors_epic", List.of("JAJANKEN_CHARGE", "SLASH", "IMPACT")),
            Map.entry("gon_paper", List.of("CHARGE_ORB", "GON_BURST", "IMPACT", "SHOCKWAVE")),
            Map.entry("gon_paper_epic", List.of("CHARGE_ORB", "GON_BURST", "BLAST_SPHERE", "IMPACT", "SHOCKWAVE", "QUAKE")),
            Map.entry("gon_kick_jajanken", List.of("KICK_STAGE", "JAJANKEN_CHARGE", "JAJANKEN_STRIKE", "DEBRIS")));

    /** Noms des effets de cette technique, ou liste vide si on ne les connaît pas encore. */
    public static List<String> kinds(String techniqueId) {
        return BY_TECHNIQUE.getOrDefault(techniqueId, List.of());
    }
}
