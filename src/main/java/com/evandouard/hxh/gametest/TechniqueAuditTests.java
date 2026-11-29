package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.HatsuKit;
import com.evandouard.hxh.hatsu.HatsuKits;
import com.evandouard.hxh.hatsu.KitBars;
import com.evandouard.hxh.hatsu.NenTasks;
import com.evandouard.hxh.hatsu.Technique;
import com.evandouard.hxh.hatsu.Techniques;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Audit de toutes les techniques de tous les personnages jouables (docs/hatsu-et-techniques.md) : chacune est lancée
 * par un mob sur une cible placée devant lui, et doit produire un effet <b>mesurable</b> — dégâts, soin, effet de
 * statut, déplacement, feu, entité apparue (projectile, invocation, statue…), blocs modifiés, ou changement d'état
 * du lanceur (jauge, posture, forme). Les techniques à charger sont maintenues puis relâchées.
 * <p>
 * Chaque technique écrit une ligne {@code AUDIT kit/technique : effets} dans le journal des tests : c'est le tableau
 * de contrôle remis à Evan. Le test échoue en listant les techniques sans aucun effet ou qui plantent.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class TechniqueAuditTests {

    /** Ticks laissés à chaque technique (charge, vol du projectile, effets différés). */
    private static final int SLOT = 24;
    /** Techniques maintenues : relâchées après ce délai. */
    private static final int HOLD = 12;

    private record Case(HatsuKit kit, Technique technique) {}

    /** Étiquette des entités de l'audit (nettoyées entre deux coups). */
    private static final String AUDIT_TAG = "hxh_audit";

    /** Photo de l'état d'une entité avant le lancer. */
    private record Snap(float health, Vec3 pos, Vec3 motion, Map<String, Integer> effects, int fire, String data,
                        String persistent) {
        static Snap of(LivingEntity e) {
            Map<String, Integer> fx = new HashMap<>();
            for (MobEffectInstance i : e.getActiveEffects()) fx.put(i.getEffect().getRegisteredName(), i.getAmplifier());
            String d = e.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER)
                    ? stateOf(e.getData(com.evandouard.hxh.data.ModAttachments.HUNTER)) : "";
            return new Snap(e.getHealth(), e.position(), e.getDeltaMovement(), fx, e.getRemainingFireTicks(), d,
                    e.getPersistentData().toString());
        }
    }

    /** Données Hunter sans ce que tout lancer change (aura, recharges, XP) : jauges, mode, posture, sceaux… */
    private static String stateOf(HunterData d) {
        var all = d.writeAll();
        var aura = all.getCompound("aura").copy();
        aura.remove("value");
        var hatsu = all.getCompound("hatsu").copy();
        hatsu.remove("readyAt");
        hatsu.remove("clanXp");
        return aura + "|" + hatsu + "|" + all.getCompound("kit_res") + "|" + all.getCompound("meditation");
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, int x, float yaw) {
        Mob m = helper.spawnWithNoFreeWill(type, new BlockPos(x, 2, 2));
        m.setNoGravity(true);
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.yBodyRot = yaw;
        m.setXRot(0f);
        return m;
    }

    private static HunterData prepare(Mob caster, HatsuKit kit) {
        HunterData d = HunterStats.get(caster);
        d.setNenType(kit.type());
        NenModes.unlock(caster);
        d.setNenRevealed(true);
        d.setNenLevel(100);
        d.setKit(kit.id());
        d.setAura(d.auraMax());
        for (var bar : KitBars.of(kit.id())) d.setKitValue(bar.key(), bar.max());
        return d;
    }

    /** Lot à part : l'audit tourne seul, sans entités d'autres tests autour. */
    @GameTest(template = "empty", timeoutTicks = 4000, batch = "audit_techniques")
    public static void everyTechniqueOfEveryCharacterHasAnEffect(GameTestHelper helper) {
        // la petite structure « empty » est entourée de barrières : on ouvre le couloir entre lanceur et cible
        for (BlockPos q : BlockPos.betweenClosed(new BlockPos(-1, 1, -1), new BlockPos(9, 7, 5)))
            if (helper.getBlockState(q).is(net.minecraft.world.level.block.Blocks.BARRIER))
                helper.getLevel().setBlock(helper.absolutePos(q), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        List<Case> cases = new ArrayList<>();
        StringBuilder failures = new StringBuilder();
        for (HatsuKit kit : HatsuKits.playable()) {
            for (String id : kit.techniques()) {
                Technique t = Techniques.get(id);
                if (t == null) failures.append(kit.id()).append('/').append(id).append(" : technique inconnue ; ");
                else if (!t.implemented()) failures.append(kit.id()).append('/').append(id).append(" : pas jouable ; ");
                else if (PLAYER_ONLY.contains(id)) HxHMod.LOGGER.info("AUDIT {}/{} : réservée au joueur (test dédié)", kit.id(), id);
                else cases.add(new Case(kit, t));
            }
        }
        List<String> silent = new ArrayList<>();
        int[] done = {0};
        for (int i = 0; i < cases.size(); i++) {
            Case c = cases.get(i);
            int start = 5 + i * SLOT;
            Object[] state = new Object[6]; // lanceur, cible, photos, entités présentes, blocs, retour
            helper.runAtTickTime(start, () -> {
                // place nette : ce que le coup précédent a fait apparaître disparaît (lot à part : rien d'autre autour)
                AABB zone = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(40);
                for (Entity e : helper.getLevel().getEntities((Entity) null, zone, e -> !(e instanceof net.minecraft.world.entity.player.Player)
                        && e.getTags().contains(AUDIT_TAG)))
                    e.discard();
                // la porte de Knov ne reste pas entre les combattants suivants
                for (int y = 2; y <= 3; y++) if (helper.getBlockState(new BlockPos(2, y, 2)).is(net.minecraft.tags.BlockTags.DOORS))
                    helper.getLevel().setBlock(helper.absolutePos(new BlockPos(2, y, 2)), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                // deux espèces différentes : deux mobs de la même espèce sont alliés (techniques de zone qui épargnent)
                Mob caster = mob(helper, EntityType.VINDICATOR, 1, -90f);   // regarde vers +X
                Mob target = mob(helper, EntityType.PILLAGER, 4, 90f);
                HunterData d = prepare(caster, c.kit());
                // après la préparation du kit (qui soigne) : un soin doit se voir
                caster.setHealth(caster.getMaxHealth() * 0.6f);
                target.setHealth(target.getMaxHealth() * 0.8f);
                prerequisites(c.technique().id(), caster, target);
                state[0] = caster;
                state[1] = target;
                state[2] = new Snap[]{Snap.of(caster), Snap.of(target)};
                caster.addTag(AUDIT_TAG);
                target.addTag(AUDIT_TAG);
                Set<UUID> present = new HashSet<>();
                for (Entity e : helper.getLevel().getEntities((Entity) null, zone, e -> true)) present.add(e.getUUID());
                state[3] = present;
                state[4] = blocks(helper);
                try {
                    com.evandouard.hxh.hatsu.NenProjectile.trace = true;
                    state[5] = c.technique().perform(caster, Hatsu.powerFor(caster, d, c.technique()));
                    NenTasks.flushForTests();
                    for (var p : helper.getLevel().getEntitiesOfClass(com.evandouard.hxh.hatsu.NenProjectile.class, zone, e -> true))
                        HxHMod.LOGGER.info("AUDIT-TRACE {} t+0 : projectile {} vitesse {} | cible {} | lanceur {}", c.technique().id(),
                                p.position(), p.getDeltaMovement(), target.getBoundingBox(), caster.getLookAngle());
                } catch (RuntimeException ex) {
                    state[5] = ex;
                }
            });
            for (int k = 1; k <= 4; k++) {
                int kk = k;
                helper.runAtTickTime(start + k, () -> {
                    if (!(state[1] instanceof LivingEntity target)) return;
                    AABB zone = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(40);
                    for (var p : helper.getLevel().getEntitiesOfClass(com.evandouard.hxh.hatsu.NenProjectile.class, zone, e -> true))
                        HxHMod.LOGGER.info("AUDIT-TRACE {} t+{} : projectile {} vitesse {} | cible {}", c.technique().id(), kk,
                                p.position(), p.getDeltaMovement(), target.getBoundingBox());
                });
            }
            helper.runAtTickTime(start + HOLD, () -> {
                if (state[0] instanceof LivingEntity caster && !(state[5] instanceof RuntimeException)) {
                    try {
                        if (SECOND_CAST.contains(c.technique().id()))
                            c.technique().perform(caster, Hatsu.powerFor(caster, HunterStats.get(caster), c.technique()));
                        Hatsu.releaseCast(caster);
                        NenTasks.flushForTests();
                    } catch (RuntimeException ex) {
                        state[5] = ex;
                    }
                }
            });
            helper.runAtTickTime(start + SLOT - 2, () -> {
                String label = c.kit().id() + "/" + c.technique().id();
                if (state[5] instanceof RuntimeException ex) {
                    failures.append(label).append(" plante : ").append(ex).append(" ; ");
                    HxHMod.LOGGER.info("AUDIT {} : PLANTE {}", label, ex.toString());
                    return;
                }
                List<String> fx = effects(helper, (LivingEntity) state[0], (LivingEntity) state[1], (Snap[]) state[2],
                        (Set<UUID>) state[3], (Map<BlockPos, BlockState>) state[4]);
                boolean returned = Boolean.TRUE.equals(state[5]);
                HxHMod.LOGGER.info("AUDIT {} : {}{}", label, fx.isEmpty() ? "AUCUN EFFET" : String.join(", ", fx),
                        returned ? "" : " (a renvoyé « raté »)");
                if (fx.isEmpty()) silent.add(label + (returned ? "" : " (raté)"));
                done[0]++;
            });
        }
        helper.runAtTickTime(5 + cases.size() * SLOT + 5, () -> {
            HxHMod.LOGGER.info("AUDIT bilan : {} techniques lancées, {} sans effet mesurable, échecs : {}",
                    done[0], silent.size(), failures);
            if (!silent.isEmpty()) failures.append("sans effet mesurable : ").append(String.join(", ", silent));
            helper.assertTrue(failures.isEmpty(), failures.toString());
            helper.succeed();
        });
    }

    /** Ce que certaines techniques demandent pour partir (cible affaiblie, forme, cadavre récent). */
    private static void prerequisites(String id, Mob caster, Mob target) {
        long now = caster.level().getGameTime();
        HunterData d = HunterStats.get(caster);
        switch (id) {
            case "kurapika_judgment_chain" -> target.setHealth(target.getMaxHealth() * 0.1f);
            case "youpi_king_scythe", "youpi_focused_blast" ->
                    caster.getPersistentData().putLong(com.evandouard.hxh.hatsu.FicheTechniques.RAGE_FORM_UNTIL, now + 200);
            case "pitou_puppeteering" -> com.evandouard.hxh.hatsu.FicheTechniques.onKill(caster, target);
            case "netero_quick_prayer", "netero_third_hand" -> d.setKitValue(KitBars.PRAYER, 0);
            case "phinks_ripper_cyclotron" -> d.setKitValue(com.evandouard.hxh.hatsu.Specials.TURNS, 0);
            case "killua_electric_fist" -> caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 200, 2)); // seulement en Godspeed
            case "ging_copy" -> caster.getPersistentData().putString(com.evandouard.hxh.hatsu.Characters.GING_SEEN, "gon_paper");
            case "chrollo_skill_hunter" -> target.getPersistentData().putString(com.evandouard.hxh.hatsu.Specials.LAST_TECHNIQUE, "gon_paper");
            case "knov_mark_door" -> {
                // une porte juste devant Knov (entre lui et la cible)
                // tournée vers +X : le battant fermé barre le regard de Knov (porte vers le nord = battant sur le côté)
                BlockPos door = caster.blockPosition().east();
                var state = net.minecraft.world.level.block.Blocks.OAK_DOOR.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.EAST);
                caster.level().setBlock(door, state, 2);
                caster.level().setBlock(door.above(), state.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
            }
            default -> { }
        }
    }

    /** Techniques qui demandent un second appui (Bungee Gum : s'accroche, puis on tire). */
    private static final Set<String> SECOND_CAST = Set.of("hisoka_bungee_gum");
    /** Techniques réservées au joueur (refuge de Knov : une dimension) : vérifiées par leur propre test. */
    private static final Set<String> PLAYER_ONLY = Set.of("knov_hide_and_seek");

    private static Map<BlockPos, BlockState> blocks(GameTestHelper helper) {
        Map<BlockPos, BlockState> map = new HashMap<>();
        BlockPos o = helper.absolutePos(BlockPos.ZERO);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-6, -2, -6), o.offset(12, 6, 10)))
            map.put(p.immutable(), helper.getLevel().getBlockState(p));
        return map;
    }

    @SuppressWarnings("deprecation")
    private static List<String> effects(GameTestHelper helper, LivingEntity caster, LivingEntity target, Snap[] before,
                                        Set<UUID> present, Map<BlockPos, BlockState> blocksBefore) {
        List<String> out = new ArrayList<>();
        Snap c0 = before[0], t0 = before[1];
        if (target.isRemoved() || target.isDeadOrDying()) out.add("cible vaincue");
        else {
            float dh = target.getHealth() - t0.health();
            if (dh < -0.05f) out.add(String.format("cible −%.1f PV", -dh));
            if (dh > 0.05f) out.add(String.format("cible +%.1f PV", dh));
            diffEffects(target, t0, "cible", out);
            if (target.position().distanceTo(t0.pos()) > 0.3) out.add("cible déplacée");
            else if (target.getDeltaMovement().subtract(t0.motion()).length() > 0.05) out.add("cible poussée");
            if (target.getRemainingFireTicks() > t0.fire()) out.add("cible en feu");
            if (!target.getPersistentData().toString().equals(t0.persistent())) out.add("cible marquée");
            if (target.hasData(com.evandouard.hxh.data.ModAttachments.HUNTER)
                    && !stateOf(target.getData(com.evandouard.hxh.data.ModAttachments.HUNTER)).equals(t0.data()))
                out.add("état Nen de la cible");
        }
        if (!caster.isRemoved()) {
            float dh = caster.getHealth() - c0.health();
            if (dh > 0.05f) out.add(String.format("lanceur +%.1f PV", dh));
            if (dh < -0.05f) out.add(String.format("lanceur −%.1f PV", -dh));
            diffEffects(caster, c0, "lanceur", out);
            if (caster.position().distanceTo(c0.pos()) > 0.3) out.add("lanceur déplacé");
            if (!stateOf(HunterStats.get(caster)).equals(c0.data())) out.add("état du lanceur");
            if (!caster.getPersistentData().toString().equals(c0.persistent())) out.add("lanceur marqué");
        }
        AABB zone = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(40);
        Map<String, Integer> spawned = new HashMap<>();
        for (Entity e : helper.getLevel().getEntities((Entity) null, zone, e -> !present.contains(e.getUUID()))) {
            e.addTag(AUDIT_TAG);
            spawned.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath(), 1, Integer::sum);
        }
        // une entité apparue puis disparue (projectile qui a touché) a laissé d'autres traces ; on note ce qui reste
        spawned.forEach((k, n) -> out.add("apparu : " + k + (n > 1 ? " ×" + n : "")));
        int changed = 0;
        for (var e : blocksBefore.entrySet())
            if (!helper.getLevel().getBlockState(e.getKey()).equals(e.getValue())) changed++;
        if (changed > 0) out.add(changed + " blocs modifiés");
        return out;
    }

    private static void diffEffects(LivingEntity e, Snap before, String who, List<String> out) {
        for (MobEffectInstance i : e.getActiveEffects()) {
            Holder<MobEffect> fx = i.getEffect();
            Integer amp = before.effects().get(fx.getRegisteredName());
            if (amp == null || amp < i.getAmplifier())
                out.add(who + " : " + fx.getRegisteredName().replace("minecraft:", "").replace("hxh:", "") + " " + (i.getAmplifier() + 1));
        }
    }
}
