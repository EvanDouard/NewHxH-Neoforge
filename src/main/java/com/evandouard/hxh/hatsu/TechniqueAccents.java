package com.evandouard.hxh.hatsu;

import com.evandouard.hxh.fx.NenFx;
import com.evandouard.hxh.nen.Targeting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Touches visuelles propres à chaque technique, par-dessus l'effet de son genre (frappe, onde, renforcement…) : deux
 * techniques du même genre ne se ressemblent plus. Joué par {@link Hatsu#cast} après la technique, côté serveur.
 */
public final class TechniqueAccents {
    private TechniqueAccents() {}

    @FunctionalInterface
    interface Accent {
        void play(ServerLevel level, LivingEntity caster, @Nullable LivingEntity target, boolean hit);
    }

    private static final Map<String, Accent> ACCENTS = new HashMap<>();

    private static void on(String id, Accent a) {
        ACCENTS.put(id, a);
    }

    /** Animation du corps jouée au lancement (lancers, bond, griffes) : le lanceur fait visiblement le geste. */
    private static final Map<String, com.evandouard.hxh.combat.CombatAnim> BODY_ANIMS = Map.of(
            "killua_thunderbolt", com.evandouard.hxh.combat.CombatAnim.THUNDER_HOLD,
            "illumi_needle", com.evandouard.hxh.combat.CombatAnim.THROW,
            "illumi_needle_barrage", com.evandouard.hxh.combat.CombatAnim.THROW,
            "pitou_claws", com.evandouard.hxh.combat.CombatAnim.CLAWS,
            "pitou_pounce", com.evandouard.hxh.combat.CombatAnim.POUNCE);

    public static void play(Technique t, LivingEntity caster, boolean hit) {
        var body = BODY_ANIMS.get(t.id());
        if (body != null) com.evandouard.hxh.combat.CombatAnimations.play(caster, body);
        Accent a = ACCENTS.get(t.id());
        if (a == null || !(caster.level() instanceof ServerLevel level)) return;
        LivingEntity target = Targeting.inFront(caster, 16, 0.8);
        a.play(level, caster, target, hit);
    }

    public static boolean has(String id) {
        return ACCENTS.containsKey(id);
    }

    private static Vec3 ahead(LivingEntity c, double d) {
        return c.getEyePosition().add(c.getLookAngle().scale(d)).add(0, -0.3, 0);
    }

    private static Vec3 at(@Nullable LivingEntity t, LivingEntity c, double fallback) {
        return t != null ? t.getBoundingBox().getCenter() : ahead(c, fallback);
    }

    static {
        // ---- Renforcements (avant : tous la même montée d'aura) ----
        on("tsezguerra_instant_guard", (l, c, t, h) -> {
            NenFx.shockwave(c, 1.4f, 0xFFD8D8D8);
            NenFx.debris(l, c.position(), 10, 0x8A8A8A); // il plante ses pieds, le sol cède
        });
        on("nobunaga_stance", (l, c, t, h) -> {
            NenFx.shockwave(c, 4f, 0xFFF4F4F4); // le cercle de son En, 4 blocs
            NenFx.slashAt(l, ahead(c, 0.9), 0.7f, 0xFFFFFFFF); // éclat de la lame au fourreau
        });
        on("nobunaga_sword_step", (l, c, t, h) -> {
            NenFx.slashAt(l, ahead(c, 2.5), 1.4f, 0xFFFFFFFF);
            NenFx.impactAt(l, c.position().add(0, 0.2, 0), 0.6f, 0xFFBFBFBF); // poussière du pas
        });
        on("uvogin_charge", (l, c, t, h) -> {
            NenFx.quake(l, c.position(), 3f);
            NenFx.shockwave(c, 3f, 0xFFFF7A30);
        });
        on("palm_black_widow", (l, c, t, h) -> NenFx.needleCrown(c, 0xFF1A1A2E, 400)); // cheveux en lames noires
        on("meruem_royal_speed", (l, c, t, h) -> NenFx.crackle(c, 0xFF8FE3C8, 120));
        on("youpi_metamorphosis", (l, c, t, h) -> {
            NenFx.quake(l, c.position(), 2.5f);
            NenFx.debris(l, c.position(), 14, 0x6B4A3A);
        });
        on("youpi_wings", (l, c, t, h) -> NenFx.sprite(l, NenFx.Sprite.WINGS, c, c.position(), 2.2f, 0xFFB04A4A, 160));
        on("pitou_pounce", (l, c, t, h) -> {
            // le bond éclair : traînée de griffes derrière Pitou et le sol qui éclate à l'atterrissage
            Vec3 back = c.getLookAngle().multiply(1, 0, 1).normalize();
            for (int i = 1; i <= 3; i++) NenFx.slashAt(l, c.position().add(0, 1, 0).subtract(back.scale(i * 1.8)), 1.1f, 0xFFE8D8F0);
            NenFx.quake(l, c.position(), 1.6f);
            NenFx.debris(l, c.position(), 10, 0x7A6A5A);
        });
        on("shalnark_black_voice", (l, c, t, h) -> {
            if (t != null) {
                NenFx.needle(c, t, t.getBoundingBox().getCenter(), 60); // l'antenne plantée
                NenFx.mark(c, t, 0xFF3A3A4A, 100);
            }
        });
        on("feitan_phantom_step", (l, c, t, h) -> NenFx.cardBurst(c));
        on("menchi_gourmet_meal", (l, c, t, h) -> NenFx.shockwave(c, 6f, 0xFFFFC46B));
        on("biscuit_esthetician", (l, c, t, h) -> NenFx.sprite(l, NenFx.Sprite.COOKIE, c, c.position(), 1.6f, 0xFFFFFFFF, 80));
        on("uvogin_big_bang_impact", (l, c, t, h) -> NenFx.debris(l, ahead(c, 2), 20, 0x7A6A5A));
        // ---- Frappes (avant : toutes la même étoile d'impact) ----
        on("leorio_inner_blow", (l, c, t, h) -> {
            if (t != null) {
                NenFx.shockwave(t, 1.2f, 0xFFFF5FA8); // l'onde traverse le corps
                NenFx.crackle(t, 0xFFFF5FA8, 30);
            }
        });
        on("tsezguerra_charged_strike", (l, c, t, h) -> {
            if (t != null && h) NenFx.impactFrame(c, t, 6);
            NenFx.quake(l, c.position().add(c.getLookAngle().scale(2)), 1.6f);
        });
        on("silva_patriarch_strike", (l, c, t, h) -> NenFx.orb(c, t, at(t, c, 3), 0.6f, 0xFFB57AFF));
        on("razor_smash", (l, c, t, h) -> NenFx.orb(c, t, at(t, c, 4), 0.9f, 0xFFFFE070)); // le ballon d'aura
        on("meruem_king_strike", (l, c, t, h) -> {
            if (t != null && h) NenFx.impactFrame(c, t, 8);
            if (t != null) NenFx.debris(l, t.position(), 12, 0x5A5A5A);
        });
        on("youpi_giant_fist", (l, c, t, h) -> {
            NenFx.quake(l, at(t, c, 3), 3f);
            if (t != null && h) NenFx.impactFrame(c, t, 6);
        });
        on("zushi_ren_punch", (l, c, t, h) -> NenFx.flare(c, 1.2f, NenFx.MANIPULATOR)); // le Ren monte avant le coup
        on("biscuit_big_punch", (l, c, t, h) -> {
            if (t != null && h) NenFx.impactFrame(c, t, 8);
            NenFx.quake(l, at(t, c, 3), 2.2f);
        });
        on("phinks_ram", (l, c, t, h) -> NenFx.palmWave(c, 3.5, 0xFFFF8A3C)); // la charge d'épaule
        on("knuckle_toritaten", (l, c, t, h) -> {
            if (t != null) NenFx.shockwave(t, 1.4f, 0xFF7FB8FF);
        });
        on("botobai_pressure", (l, c, t, h) -> NenFx.quake(l, c.position(), 6f));
        on("pouf_spiritual_message", (l, c, t, h) -> {
            NenFx.shockwave(c, 8f, 0xFFFFD86B);
            for (LivingEntity e : Kinds.enemiesAround(c, c.position(), 8)) NenFx.flare(e, 0.6f, 0xFFFFD86B); // poudre dorée
        });
        // ---- Ondes (avant : toutes le même anneau) ----
        on("leorio_shockwave", (l, c, t, h) -> NenFx.quake(l, c.position(), 4f));
        on("leorio_ultrasound", (l, c, t, h) -> {
            for (int k = 1; k <= 3; k++) {
                float r = 5.5f * k;
                NenTasks.later(k * 4, () -> NenFx.shockwave(c, r, 0x80FF5FA8)); // échos successifs
            }
        });
        on("morel_blinding_cloud", (l, c, t, h) -> {
            for (int k = 0; k < 4; k++) {
                float r = 2f + k * 1.4f;
                NenTasks.later(k * 3, () -> NenFx.shockwave(c, r, 0xB0B4A8C8)); // la fumée s'étale par bouffées
            }
            NenFx.flare(c, 1.6f, 0xFF9C94B0);
        });
        on("zeno_aura_blast", (l, c, t, h) -> NenFx.impactAt(l, ahead(c, 4), 3.2f, NenFx.GOLD));
        on("meruem_rage_blast", (l, c, t, h) -> {
            NenFx.quake(l, c.position(), 7f);
            NenFx.flare(c, 2f, 0xFF2A1A3A);
        });
        on("youpi_rage_blast", (l, c, t, h) -> {
            NenFx.quake(l, c.position(), 6f);
            NenFx.flare(c, 2f, 0xFFD02020);
        });
        on("feitan_heat_wave", (l, c, t, h) -> NenFx.sprite(l, NenFx.Sprite.SUN, c, c.position().add(0, 3, 0), 1.6f, 0xFFFFFFFF, 30));
        on("meruem_pressure", (l, c, t, h) -> {
            for (int k = 0; k < 3; k++) {
                int d = k * 5;
                NenTasks.later(d, () -> NenFx.shockwave(c, 8f, 0xC02A1A3A)); // vagues d'oppression
            }
        });
        // ---- Coupes (avant : toutes le même croissant) ----
        on("pitou_claws", (l, c, t, h) -> {
            Vec3 p = at(t, c, 2.5);
            for (int k = 1; k <= 2; k++) {
                Vec3 q = p.add(0, 0.25 * k - 0.25, 0);
                NenTasks.later(k * 3, () -> NenFx.slashAt(l, q, 1f, NenFx.SPECIALIST)); // trois griffures
            }
        });
        on("kalluto_razor_fan", (l, c, t, h) -> NenFx.sprite(l, NenFx.Sprite.PAPER, null, at(t, c, 4), 1.2f, 0xFFFFFFFF, 30));
        on("nobunaga_iai", (l, c, t, h) -> {
            NenFx.shockwave(c, 4f, 0xFFFFFFFF);
            for (LivingEntity e : Kinds.enemiesAround(c, c.position(), 4)) NenFx.slashAt(l, e.getBoundingBox().getCenter(), 1.2f, 0xFFFFFFFF);
        });
        on("nobunaga_quick_cut", (l, c, t, h) -> NenFx.slashAt(l, ahead(c, 2), 2.2f, 0xFFFFFFFF));
        on("meruem_tail", (l, c, t, h) -> NenFx.quake(l, at(t, c, 3), 1.8f));
        on("youpi_blades", (l, c, t, h) -> {
            Vec3 p = at(t, c, 2.5);
            NenTasks.later(3, () -> NenFx.slashAt(l, p, 1.3f, 0xFF7AC74F)); // seconde lame, empoisonnée
        });
        // ---- Divers ----
        on("pouf_cocoon", (l, c, t, h) -> {
            if (t != null) NenFx.chain(c, t, t.getBoundingBox().getCenter(), 0xFFF4EED8, 60, NenFx.THREAD);
        });
        on("feitan_solar_burst", (l, c, t, h) -> NenFx.sprite(l, NenFx.Sprite.SUN, null, ahead(c, 4), 1.2f, 0xFFFFFFFF, 16));
        on("pakunoda_memory_bomb", (l, c, t, h) -> {
            if (t != null && h) NenFx.impactFrame(c, t, 5);
        });
        on("franklin_double_machine_gun", (l, c, t, h) -> NenFx.flare(c, 0.8f, NenFx.EMITTER));
    }
}
