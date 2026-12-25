package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.combat.Combat;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenMode;
import com.evandouard.hxh.data.Stat;
import com.evandouard.hxh.effect.ModEffects;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Combat : combos, coup de pied, frappe chargée, peur.
 */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class CombatTests {

    private static Zombie husk(GameTestHelper helper, int x) {
        Zombie z = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 1, 1));
        z.setNoGravity(true);
        z.setYRot(-90f);
        z.setYHeadRot(-90f);
        z.setXRot(0f);
        return z;
    }

    @GameTest(template = "empty")
    public static void physicalMovesIgnoreTheHeldTool(GameTestHelper helper) {
        // Une hache en main ne renforce plus le coup de poing / de pied ; et le coup relance la recharge de l'arme
        var player = helper.makeMockServerPlayerInLevel();
        double bare = Combat.bareHandAttack(player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_AXE));
        // le joueur factice ne fait pas de tick : on applique nous-mêmes les bonus de l'objet tenu
        player.getMainHandItem().forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> {
            var inst = player.getAttribute(attr);
            if (inst != null && !inst.hasModifier(mod.id())) inst.addTransientModifier(mod);
        });
        helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) > bare + 5,
                "La hache augmente bien l'attaque à l'épée");
        helper.assertTrue(Math.abs(Combat.bareHandAttack(player) - bare) < 1e-6,
                "Coup physique avec une hache : mêmes dégâts qu'à mains nues (" + Combat.bareHandAttack(player) + " / " + bare + ")");
        Combat.resetHeldWeapon(player);
        helper.assertTrue(player.getAttackStrengthScale(0f) < 0.2f, "Après un coup physique, l'arme repart de zéro");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void comboBuildsUpAndFinishes(GameTestHelper helper) {
        Zombie a = husk(helper, 0);
        Zombie v = husk(helper, 2);
        float[] f = new float[Combat.COMBO_MAX];
        for (int i = 0; i < Combat.COMBO_MAX; i++) f[i] = Combat.onMeleeHit(a, v);
        helper.assertTrue(f[0] == 1f && f[1] > f[0] && f[4] > f[3], "Le combo doit monter : " + java.util.Arrays.toString(f));
        helper.assertTrue(Combat.comboCount(a) == 0, "Après le coup final, le combo repart de zéro");
        Combat.onMeleeHit(a, v);
        Zombie other = husk(helper, 1);
        helper.assertTrue(Combat.onMeleeHit(a, other) == 1f, "Changer de cible remet le combo à 1");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void combatAnimationsAlternateAndCharge(GameTestHelper helper) {
        Zombie a = husk(helper, 0);
        a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, net.minecraft.world.item.ItemStack.EMPTY);
        helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.punch(a) == com.evandouard.hxh.combat.CombatAnim.PUNCH_MAIN,
                "Premier coup : main principale");
        helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.punch(a) == null, "Même tick : pas de double animation");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.punch(a) == com.evandouard.hxh.combat.CombatAnim.PUNCH_OFF,
                    "Deuxième coup : l'autre main");
            Combat.startStrike(a);
            helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.last(a) == com.evandouard.hxh.combat.CombatAnim.CHARGE,
                    "Touche Frappe maintenue : armement");
            Combat.chargedStrike(a, 1.0f);
            helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.last(a) == com.evandouard.hxh.combat.CombatAnim.CHARGED_PUNCH,
                    "Frappe chargée : gros coup de poing");
            Combat.kick(a);
            helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.last(a) == com.evandouard.hxh.combat.CombatAnim.KICK,
                    "Appui court : coup de pied");
            a.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            helper.runAfterDelay(4, () -> {
                helper.assertTrue(com.evandouard.hxh.combat.CombatAnimations.punch(a) == null, "Avec une arme : animation de Minecraft");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void kickPushesAndHasCooldown(GameTestHelper helper) {
        Zombie a = husk(helper, 0);
        Zombie v = husk(helper, 2);
        float before = v.getHealth();
        helper.assertTrue(Combat.kick(a) == null, "Le coup de pied aurait dû partir");
        helper.assertTrue(v.getHealth() < before, "Le coup de pied blesse");
        helper.assertTrue("message.hxh.kick_cooldown".equals(Combat.kick(a)), "Petite recharge entre deux coups de pied");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void projectionDependsOnStrengthAndCharge(GameTestHelper helper) {
        // Le tableau voulu
        helper.assertTrue(Combat.projection(false, Combat.Charge.NONE) == Combat.Projection.NONE, "Pas chargé + pas fort : rien");
        helper.assertTrue(Combat.projection(false, Combat.Charge.GOOD) == Combat.Projection.NONE, "Chargé (bon) + pas fort : rien");
        helper.assertTrue(Combat.projection(true, Combat.Charge.NONE) == Combat.Projection.LIGHT, "Pas chargé + fort : légère");
        helper.assertTrue(Combat.projection(true, Combat.Charge.GOOD) == Combat.Projection.LIGHT, "Chargé (bon) + fort : légère");
        helper.assertTrue(Combat.projection(false, Combat.Charge.PERFECT) == Combat.Projection.LIGHT, "Parfait + pas fort : légère");
        helper.assertTrue(Combat.projection(true, Combat.Charge.PERFECT) == Combat.Projection.HEAVY, "Parfait + fort : grosse");

        // En vrai : un débutant ne projette pas d'un coup de pied, un combattant fort si
        Zombie weak = husk(helper, 0);
        Zombie v1 = husk(helper, 2);
        Combat.kick(weak);
        double weakPush = Math.abs(v1.getDeltaMovement().x);
        Zombie strong = husk(helper, 6);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 60);
        Zombie v2 = husk(helper, 8);
        Combat.kick(strong);
        double strongPush = Math.abs(v2.getDeltaMovement().x);
        helper.assertTrue(strongPush > weakPush + 0.2, "Le coup de pied d'un fort projette plus : " + weakPush + " / " + strongPush);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chargedStrikeRewardsTiming(GameTestHelper helper) {
        helper.assertTrue(Combat.chargeValue(0) == 0f && Combat.chargeValue(Combat.CHARGE_PERIOD_TICKS / 2) == 1f
                && Combat.chargeValue(Combat.CHARGE_PERIOD_TICKS) == 0f, "La barre monte puis redescend");
        Zombie a = husk(helper, 0);
        husk(helper, 2);
        helper.assertTrue(Combat.chargedStrike(a, 0.1f) == 0f, "Trop bas : frappe ratée");
        helper.assertTrue(a.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Frappe ratée : on trébuche");
        float good = Combat.chargedStrike(a, 0.5f);
        float perfect = Combat.chargedStrike(a, 1.0f);
        helper.assertTrue(good > 0 && perfect > good * 1.4f, "Plus la barre est haute, plus ça frappe : " + good + " / " + perfect);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void damageNumbersFormat(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.combat.DamageNumbers.format(10.4f, false).equals("-10"), "-10 attendu");
        helper.assertTrue(com.evandouard.hxh.combat.DamageNumbers.format(2.5f, false).equals("-2.5"), "-2.5 attendu");
        helper.assertTrue(com.evandouard.hxh.combat.DamageNumbers.format(1.0f, true).equals("+1"), "+1 attendu");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void overwhelmingAuraCausesFear(GameTestHelper helper) {
        Zombie weak = husk(helper, 0);
        Zombie strong = husk(helper, 2); // gabarit 3×3×3 entouré de barrières : rester dedans
        weak.setNoAi(true);
        strong.setNoAi(true);
        NenModes.unlock(strong);
        HunterData d = HunterStats.get(strong);
        for (Stat s : Stat.values()) d.setLevel(s, 30);
        d.setNenLevel(20); // puissance 50 : au-dessus de l'écart d'aura (25), en dessous de 60
        // Le faible regarde ailleurs : aura au repos → rien
        faceAway(weak, strong);
        helper.assertTrue(!Combat.applyFearIfThreatened(weak), "Aura au repos, pas regardé : pas de peur");
        // Il le regarde : présence écrasante (écart ≥ 40) → peur, comme le loup chimère devant le Roi
        face(weak, strong);
        net.minecraft.world.phys.Vec3 lv = weak.getViewVector(1f);
        helper.assertTrue(Combat.isLookingAt(weak, strong), "Le faible regarde le fort (vue " + lv + ", yaw " + weak.getYRot()
                + "/" + weak.getYHeadRot() + ", ligne de vue " + weak.hasLineOfSight(strong) + ", vers "
                + strong.getEyePosition().subtract(weak.getEyePosition()) + ")");
        helper.assertTrue(Combat.applyFearIfThreatened(weak), "Rien qu'à la vue : peur");
        weak.removeEffect(ModEffects.FEAR);
        // Zetsu : présence masquée
        d.setMode(NenMode.ZETSU);
        helper.assertTrue(!Combat.applyFearIfThreatened(weak), "En Zetsu : pas de peur");
        // Aura déployée : même sans regarder
        faceAway(weak, strong);
        d.setMode(NenMode.REN);
        helper.assertTrue(Combat.applyFearIfThreatened(weak), "Aura déployée : peur même sans la voir");
        helper.assertTrue(weak.getEffect(ModEffects.FEAR).getAmplifier() == 0, "Écart 50 : peur de niveau I");
        // Écart énorme : terreur
        for (Stat s : Stat.values()) d.setLevel(s, 90);
        d.setNenLevel(90);
        Combat.applyFearIfThreatened(weak);
        helper.assertTrue(weak.getEffect(ModEffects.FEAR).getAmplifier() == 2, "Écart ≥ 100 : terreur (niveau III)");
        helper.succeed();
    }

    private static void face(Zombie viewer, Zombie target) {
        net.minecraft.world.phys.Vec3 d = target.getEyePosition().subtract(viewer.getEyePosition());
        float yaw = (float) (Math.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        viewer.setYRot(yaw);
        viewer.setYHeadRot(yaw);
        viewer.setXRot(0f);
        viewer.yRotO = yaw;
        viewer.yHeadRotO = yaw;
    }

    private static void faceAway(Zombie viewer, Zombie target) {
        face(viewer, target);
        float yaw = viewer.getYRot() + 180f;
        viewer.setYRot(yaw);
        viewer.setYHeadRot(yaw);
        viewer.yRotO = yaw;
        viewer.yHeadRotO = yaw;
    }

    @GameTest(template = "empty")
    public static void maxCommandMaxesEverything(GameTestHelper helper) {
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), "hunter max");
        HunterData d = HunterStats.get(player);
        for (Stat s : Stat.values()) helper.assertTrue(d.level(s) == Stat.MAX_LEVEL, "Stat au max : " + s.id());
        helper.assertTrue(d.nenUnlocked() && d.nenLevel() == 100, "Nen au max");
        helper.assertTrue(d.masteryLevel(com.evandouard.hxh.data.Mastery.KO) == 100, "Maîtrises au max");
        helper.assertTrue(d.aura() >= d.auraMax() && d.auraMax() > 0, "Aura pleine");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void strongKickSendsFarAndDigsWalls(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        // 1) La poussée : très loin, dans l'axe attaquant → cible
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 40);
        Zombie v = husk(helper, 2);
        helper.assertTrue(Combat.isStrong(strong), "Force 40 : « fort »");
        Combat.kickNow(strong);
        var away = v.position().subtract(strong.position()).multiply(1, 0, 1).normalize();
        var vel = v.getDeltaMovement();
        helper.assertTrue(vel.horizontalDistance() > 2.0 && vel.multiply(1, 0, 1).normalize().dot(away) > 0.9,
                "Coup de pied fort : projeté très loin, loin de l'attaquant (" + vel + ")");
        // 2) Le choc contre un mur : trou autour de la cible
        for (int y = 1; y <= 3; y++) for (int z = 0; z <= 2; z++) helper.setBlock(new BlockPos(6, y, z), net.minecraft.world.level.block.Blocks.STONE);
        Zombie t = husk(helper, 5);
        var dir = net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 1, 1))).subtract(t.position()).multiply(1, 0, 1).normalize();
        com.evandouard.hxh.combat.Impacts.wallHit(level, t, dir, com.evandouard.hxh.combat.Impacts.KICK_DIG_RADIUS);
        int air = 0;
        for (int y = 1; y <= 3; y++) for (int z = 0; z <= 2; z++) if (level.getBlockState(helper.absolutePos(new BlockPos(6, y, z))).isAir()) air++;
        helper.assertTrue(air >= 3, "Le choc creuse un trou autour de la cible (" + air + " blocs cassés)");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void strongKickSlamsIntoTheGround(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 40);
        helper.assertTrue(Combat.KICK_BLOCK_REACH <= 3.0, "Coup de pied dans le vide : portée du pied seulement");
        // Écrasé au sol : cuvette dans le sol, plus large avec la vitesse
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++) for (int y = 1; y <= 2; y++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        Zombie t = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 3, 4));
        com.evandouard.hxh.combat.Impacts.floorHit(level, t, 3.0);
        int air = 0;
        for (int x = 0; x <= 8; x++) for (int z = 0; z <= 8; z++)
            if (level.getBlockState(helper.absolutePos(new BlockPos(x, 2, z))).isAir()) air++;
        helper.assertTrue(air >= 5, "L'écrasement au sol creuse une cuvette (" + air + " blocs cassés)");
        helper.assertTrue(com.evandouard.hxh.combat.Impacts.floorRadius(4.0) > com.evandouard.hxh.combat.Impacts.floorRadius(1.0),
                "Plus la chute est rapide, plus le trou est large");
        helper.succeed();
    }

    // Lot à part : le mur de pierre de 40 blocs déborde sur les cases des autres tests, qui tournent en parallèle
    @GameTest(template = "empty", timeoutTicks = 120, batch = "tunnel")
    public static void maxStrengthKickTunnelsThroughHalfTheFlightDistance(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        Zombie weak = husk(helper, 0), max = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(weak, com.evandouard.hxh.data.Stat.STRENGTH, 30);
        com.evandouard.hxh.stats.HunterStats.setLevel(max, com.evandouard.hxh.data.Stat.STRENGTH, 100);
        Zombie t = husk(helper, 6);
        Combat.kickFar(max, t);
        double free = com.evandouard.hxh.combat.Impacts.freeFlightDistance(t.getDeltaMovement().length());
        double budget = Combat.tunnelBudget(max, t);
        helper.assertTrue(Math.abs(budget - free) < 1e-6, "Force 100 : toute la course libre est disponible (" + budget + " pour " + free + ")");
        helper.assertTrue(Math.abs(com.evandouard.hxh.combat.Impacts.tunnelLength(100, 25) - 18.75) < 1e-9, "mur à 25 blocs sur 100 : 18,75 blocs traversés");
        helper.assertTrue(Math.abs(com.evandouard.hxh.combat.Impacts.tunnelLength(100, 50) - 12.5) < 1e-9, "mur à 50 blocs sur 100 : 12,5 blocs traversés");
        Zombie t2 = husk(helper, 6);
        Combat.kickFar(weak, t2);
        helper.assertTrue(Combat.tunnelBudget(weak, t2) < 1e-6, "Au seuil « fort » : pas de tunnel");
        // Tunnel réel : mur de pierre épais, la cible lancée vers lui le traverse sur son budget, pas plus
        for (int x = 3; x <= 40; x++) for (int y = 1; y <= 7; y++) for (int z = 0; z <= 8; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        for (int x = 0; x <= 2; x++) for (int y = 1; y <= 7; y++) for (int z = 0; z <= 8; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
        Zombie shot = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 4, 4));
        shot.setInvulnerable(true); // sinon il meurt étouffé dans la pierre et le tunnel s'arrête
        shot.setNoGravity(true); // pas de frottement du sol : la course ne dépend que de la vitesse de départ
        shot.setDeltaMovement(2.2, 0.0, 0);
        shot.hurtMarked = true;
        com.evandouard.hxh.combat.Impacts.watchTunnel(shot, 10, 80);
        helper.runAfterDelay(60, () -> {
            int dug = 0;
            for (int x = 3; x <= 40; x++)
                if (level.getBlockState(helper.absolutePos(new BlockPos(x, 4, 4))).isAir()) dug++;
            helper.assertTrue(dug >= 3 && dug <= 20, "Le tunnel traverse environ son budget de 10 blocs (" + dug + ")");
            int wide = 0;
            for (int y = 3; y <= 6; y++) for (int z = 3; z <= 6; z++)
                if (level.getBlockState(helper.absolutePos(new BlockPos(6, y, z))).isAir()) wide++;
            helper.assertTrue(wide >= 4, "Le trou est rond, assez large pour la cible (" + wide + " blocs dégagés dans la section)");
            helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(30, 4, 4))).isAir() == false, "Au-delà du budget, la roche tient");
            helper.succeed();
        });
    }

    /** Le plan de caméra du kick n'est qu'un signal client : le coup est identique (même cible touchée, mêmes dégâts). */
    @GameTest(template = "empty")
    public static void kickCamSignalDoesNotChangeTheKick(GameTestHelper helper) {
        Zombie attacker = husk(helper, 0);
        Zombie t = husk(helper, 2);
        t.setInvulnerable(false);
        float before = t.getHealth();
        com.evandouard.hxh.fx.NenFx.kickCam(attacker); // non joueur : aucun envoi, aucune erreur
        net.minecraft.world.entity.LivingEntity hit = Combat.kickNow(attacker);
        helper.assertTrue(hit == t, "Le kick touche toujours la cible devant");
        helper.assertTrue(t.getHealth() < before, "Le kick inflige toujours des dégâts");
        helper.succeed();
    }

    /** Le kick ignore une partie de la résistance au recul : un mob très résistant est tout de même nettement poussé. */
    @GameTest(template = "empty")
    public static void kickIgnoresPartOfKnockbackResistance(GameTestHelper helper) {
        Zombie boss = husk(helper, 1);
        boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.9);
        double eff = Combat.kickResist(boss);
        helper.assertTrue(Math.abs(eff - 0.9 * (1 - Combat.KICK_RESIST_IGNORED)) < 1e-6, "Résistance effective réduite : " + eff);
        helper.assertTrue(eff < 0.9, "Le kick ignore une partie de la résistance");
        boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        helper.assertTrue(Combat.kickResist(boss) < 1.0, "Même une résistance totale est entamée par le kick");
        helper.succeed();
    }

    /** Coup de pied dans le vide : raté (aucune cible), mais la recharge est bien consommée (pas de second kick immédiat). */
    @GameTest(template = "empty")
    public static void kickInTheVoidIsAMissAndStillCostsTheCooldown(GameTestHelper helper) {
        Zombie attacker = husk(helper, 0);
        helper.assertTrue(Combat.kick(attacker) == null, "Le premier kick part (même dans le vide)");
        helper.assertTrue(Combat.kickNow(attacker) == null, "Rien devant : le kick est raté");
        helper.assertTrue("message.hxh.kick_cooldown".equals(Combat.kick(attacker)), "La recharge est consommée par le coup raté");
        helper.succeed();
    }

    /** Mob au contact, regard levé vers sa tête : le kick le touche quand même (et part dans la direction visée). */
    @GameTest(template = "empty")
    public static void kickHitsAMobAtContactEvenWhenLookingAtItsHead(GameTestHelper helper) {
        Zombie attacker = husk(helper, 0);
        Zombie t = husk(helper, 1);
        attacker.setXRot(-55f);
        float before = t.getHealth();
        helper.assertTrue(Combat.kickNow(attacker) == t, "Le mob juste devant est touché malgré le regard levé");
        helper.assertTrue(t.getHealth() < before, "Il subit les dégâts");
        helper.succeed();
    }

    /** Un mob loin devant, hors de la ligne de visée, n'est pas touché. */
    @GameTest(template = "empty")
    public static void kickMissesAMobBehindTheAttacker(GameTestHelper helper) {
        Zombie attacker = husk(helper, 1);
        Zombie t = husk(helper, 0); // derrière (le tueur regarde vers +x)
        helper.assertTrue(Combat.kickNow(attacker) == null, "Rien derrière ne prend le coup");
        helper.succeed();
    }

    /** La cible d'un kick ne peut plus rien lancer pendant un court instant. */
    @GameTest(template = "empty")
    public static void kickedTargetIsStunnedAndCannotCast(GameTestHelper helper) {
        Zombie attacker = husk(helper, 0);
        Zombie t = husk(helper, 2);
        helper.assertTrue(!Combat.isStunned(t), "Pas incapable avant le coup");
        Combat.kickNow(attacker);
        helper.assertTrue(Combat.isStunned(t), "Incapable juste après le coup");
        helper.assertTrue("message.hxh.hatsu_cooldown".equals(com.evandouard.hxh.hatsu.Hatsu.cast(t)), "Une cible touchée ne lance aucune technique");
        helper.runAfterDelay(Combat.KICK_STUN_TICKS + 2, () -> {
            helper.assertTrue(!Combat.isStunned(t), "L'incapacité prend fin");
            helper.succeed();
        });
    }

    /** Un coup de pied dans le vide, même près d'un mur, ne casse jamais rien : seule une cible projetée creuse sa route. */
    @GameTest(template = "empty")
    public static void kickWithoutTargetBreaksNoBlock(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 100);
        for (int x = 1; x <= 2; x++) for (int y = 1; y <= 4; y++) for (int z = 0; z <= 2; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        Combat.kickNow(strong);
        int air = 0;
        for (int x = 1; x <= 2; x++) for (int y = 1; y <= 4; y++) for (int z = 0; z <= 2; z++)
            if (level.getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir()) air++;
        helper.assertTrue(air == 0, "Coup de pied dans le vide : aucun bloc cassé (" + air + ")");
        helper.succeed();
    }

    /** Cible collée à un mur : la ligne de destruction part de la visée, même si la collision a annulé sa vitesse au premier tick. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "tunnel_close")
    public static void kickedTargetRightBeforeAWallStillTunnelsOnTheAimLine(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        for (int x = 3; x <= 40; x++) for (int y = 1; y <= 7; y++) for (int z = 0; z <= 8; z++) // x = 3 : remplace aussi la barrière du bord du test
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 100);
        Zombie t = husk(helper, 2); // à 2 blocs (le cône de visée exige plus d'un bloc), le mur juste derrière
        t.setInvulnerable(true);
        Combat.kickNow(strong);
        helper.runAfterDelay(70, () -> {
            int dug = 0;
            for (int x = 3; x <= 40; x++)
                if (level.getBlockState(helper.absolutePos(new BlockPos(x, 2, 1))).isAir()) dug++;
            helper.assertTrue(dug >= 3, "Cible collée au mur : le tunnel part quand même de la ligne visée (" + dug + " blocs creusés)");
            helper.succeed();
        });
    }

    /** Frappe chargée : cône de destruction vers la cible, rien sous l'attaquant ni derrière lui. */
    @GameTest(template = "empty", timeoutTicks = 60, batch = "cone")
    public static void chargedStrikeConeSparesTheAttackerAndTheBack(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        for (int x = -3; x <= 12; x++) for (int y = 0; y <= 3; y++) for (int z = -3; z <= 5; z++)
            helper.setBlock(new BlockPos(x, y, z), y == 0 || x >= 5 || x <= -1 ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR);
        Zombie a = husk(helper, 0), t = husk(helper, 3);
        int broken = com.evandouard.hxh.combat.Impacts.destroyCone(level, a, t);
        helper.assertTrue(broken > 0, "Le cône détruit des blocs");
        helper.assertTrue(!level.getBlockState(helper.absolutePos(new BlockPos(0, 0, 1))).isAir(), "Le sol sous l'attaquant reste");
        helper.assertTrue(!level.getBlockState(helper.absolutePos(new BlockPos(1, 0, 1))).isAir(), "Zone de sécurité : le sol juste devant reste");
        helper.assertTrue(!level.getBlockState(helper.absolutePos(new BlockPos(-1, 0, 1))).isAir()
                && !level.getBlockState(helper.absolutePos(new BlockPos(-2, 1, 1))).isAir(), "Rien derrière l'attaquant");
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 0, 1))).isAir(), "Le sol vers la cible part");
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(6, 1, 1))).isAir(), "Le mur devant est percé");
        helper.assertTrue(!level.getBlockState(helper.absolutePos(new BlockPos(6, 0, 4))).isAir(), "Hors du cône (côté), le sol reste");
        helper.succeed();
    }

    /** Chaque bloc de roche traversé dans un tunnel fait des dégâts (faibles, cumulatifs) : plus de mob intact après une cave. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "tunnel_damage")
    public static void tunnelCrossingHurtsTheTargetPerBlock(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        helper.assertTrue(Math.abs(com.evandouard.hxh.combat.Impacts.tunnelDamage(10) - 7.5f) < 1e-4, "10 blocs de roche : 7,5 PV");
        for (int x = 3; x <= 40; x++) for (int y = 1; y <= 7; y++) for (int z = 0; z <= 8; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        for (int x = 0; x <= 2; x++) for (int y = 1; y <= 7; y++) for (int z = 0; z <= 8; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.AIR);
        Zombie shot = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 4, 4));
        shot.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        shot.setHealth(200f);
        shot.setNoGravity(true);
        shot.setDeltaMovement(2.2, 0.0, 0);
        shot.hurtMarked = true;
        // même chemin que le vrai coup de pied : ligne de visée fixe (la cible, freinée par la roche, est relancée le long d'elle)
        com.evandouard.hxh.combat.Impacts.watchKickTunnel(shot, 60, 80, new net.minecraft.world.phys.Vec3(1, 0, 0));
        // la cible du test est sans IA (la physique ne l'avance pas) : on la fait avancer à la main le long de la ligne
        int[] ticks = {0};
        helper.onEachTick(() -> {
            if (ticks[0]++ < 30) shot.setPos(shot.getX() + 0.9, shot.getY(), shot.getZ());
        });
        helper.runAfterDelay(60, () -> {
            float lost = 200f - shot.getHealth();
            // choc d'entrée (3) + plusieurs blocs de roche à 0,75 PV : nettement plus que le seul choc d'entrée
            helper.assertTrue(lost >= 3f + 1.5f, "La traversée coûte des PV en plus du choc d'entrée (" + lost + " PV perdus)");
            helper.succeed();
        });
    }

    /** Kick vers le haut : la cible traverse ce qui est sur la ligne visée au lieu de s'arrêter contre. */
    @GameTest(template = "empty", timeoutTicks = 120, batch = "tunnel_up")
    public static void upwardKickTunnelsThroughBlocks(GameTestHelper helper) {
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        for (int x = 3; x <= 30; x++) for (int y = 1; y <= 30; y++) for (int z = 0; z <= 2; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        // plafond de roche au-dessus du départ (remplace aussi la barrière du haut du test)
        for (int x = 0; x <= 2; x++) for (int y = 4; y <= 30; y++) for (int z = 0; z <= 2; z++)
            helper.setBlock(new BlockPos(x, y, z), net.minecraft.world.level.block.Blocks.STONE);
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 100);
        strong.setXRot(-40f);
        var eye = strong.getEyePosition();
        Zombie t = husk(helper, 2);
        t.setInvulnerable(true);
        t.setPos(eye.x + 2.0, eye.y + 2.0 * Math.tan(Math.toRadians(40)) - 0.97, eye.z);
        Combat.kickNow(strong);
        helper.runAfterDelay(70, () -> {
            int dug = 0;
            for (int x = 4; x <= 30; x++) for (int y = 3; y <= 30; y++)
                if (level.getBlockState(helper.absolutePos(new BlockPos(x, y, 1))).isAir()) dug++;
            helper.assertTrue(dug >= 8, "Kick vers le haut : la cible perce la roche sur la ligne visée (" + dug + " blocs creusés)");
            helper.succeed();
        });
    }

    /** On ne bouge pas pendant qu'on arme une frappe chargée. */
    @GameTest(template = "empty")
    public static void chargingAStrikeRootsTheAttacker(GameTestHelper helper) {
        Zombie a = husk(helper, 0);
        double before = a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        Combat.startStrike(a);
        helper.assertTrue(a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 1e-6, "Immobile pendant la charge");
        Combat.releaseStrike(a);
        helper.assertTrue(Math.abs(a.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - before) < 1e-9, "Libre après le coup");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void strongKickFollowsTheAim(GameTestHelper helper) {
        // Viser vers le bas : la cible est enfoncée vers le bas ; viser à plat : elle part à l'horizontale
        Zombie strong = husk(helper, 0);
        com.evandouard.hxh.stats.HunterStats.setLevel(strong, com.evandouard.hxh.data.Stat.STRENGTH, 40);
        Zombie below = husk(helper, 6);
        strong.setXRot(40f);
        var eye = strong.getEyePosition();
        below.setPos(eye.x + 2.0, eye.y - 2.0 * Math.tan(Math.toRadians(40)) - 0.97, eye.z);
        Combat.kickNow(strong);
        helper.assertTrue(below.getDeltaMovement().y < -0.5,
                "Visée vers le bas : la cible s'enfonce (" + below.getDeltaMovement() + ")");
        Zombie flat = husk(helper, 6);
        strong.setXRot(0f);
        flat.setPos(eye.x + 2.0, eye.y - 0.97, eye.z);
        Combat.kickNow(strong);
        helper.assertTrue(flat.getDeltaMovement().y >= 0 && flat.getDeltaMovement().horizontalDistance() > 2.0,
                "Visée à plat : projetée à l'horizontale (" + flat.getDeltaMovement() + ")");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fallDamageMeltsWithWillpowerAndLandingMarksTheGround(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.combat.FallImpact.damageFactor(0) < 1f, "Chute : moins de dégâts que vanilla");
        helper.assertTrue(com.evandouard.hxh.combat.FallImpact.damageFactor(50) < com.evandouard.hxh.combat.FallImpact.damageFactor(10),
                "Plus de Volonté : moins de dégâts de chute");
        helper.assertTrue(com.evandouard.hxh.combat.FallImpact.damageFactor(100) == 0f, "Volonté max : aucun dégât de chute");
        // Atterrissage : de haut, le sol est creusé (règle de destruction active)
        var level = helper.getLevel();
        level.getGameRules().getRule(com.evandouard.hxh.HxHGameRules.NEN_DESTRUCTION).set(true, level.getServer());
        for (int x = 0; x <= 6; x++) for (int z = 0; z <= 6; z++) helper.setBlock(new BlockPos(x, 0, z), net.minecraft.world.level.block.Blocks.STONE);
        Zombie z = husk(helper, 3);
        z.teleportTo(helper.absolutePos(new BlockPos(3, 1, 3)).getX() + 0.5, helper.absolutePos(new BlockPos(3, 1, 3)).getY(),
                helper.absolutePos(new BlockPos(3, 1, 3)).getZ() + 0.5);
        com.evandouard.hxh.combat.FallImpact.impact(level, z, 30f);
        helper.assertTrue(level.getBlockState(helper.absolutePos(new BlockPos(3, 0, 3))).isAir(), "Grosse chute : cratère sous les pieds");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lastHealthSurvivesSaveAndLoad(GameTestHelper helper) {
        // Vie bonus (Vitalité, Youpi…) : la vie est sauvegardée pour être rendue à la reconnexion
        HunterData saved = new HunterData();
        saved.setLastHealth(33.5f);
        HunterData loaded = new HunterData();
        loaded.read(saved.writeAll());
        helper.assertTrue(loaded.lastHealth() == 33.5f, "Vie sauvegardée : " + loaded.lastHealth());
        helper.assertTrue(new HunterData().lastHealth() < 0, "Rien de sauvegardé par défaut");
        // À la déconnexion d'un joueur vivant, sa vie est retenue
        net.minecraft.server.level.ServerPlayer player = helper.makeMockServerPlayerInLevel();
        HunterData d = HunterStats.get(player);
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(60);
        player.setHealth(47f);
        com.evandouard.hxh.stats.HunterEvents.rememberHealth(player);
        helper.assertTrue(d.lastHealth() == 47f, "La vie courante est mémorisée");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void strongFightersHitInAnArea(GameTestHelper helper) {
        Zombie fighter = husk(helper, 0);
        HunterData d = HunterStats.get(fighter);
        net.minecraft.world.entity.animal.Pig target = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 1));
        net.minecraft.world.entity.animal.Pig neighbour = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        // Trop faible : pas de zone
        helper.assertTrue(com.evandouard.hxh.combat.AreaScaling.baseRadius(fighter) == 0, "Pas de zone au départ");
        helper.assertTrue(com.evandouard.hxh.combat.AreaScaling.baseSplash(fighter, target, 6f,
                fighter.damageSources().mobAttack(fighter)) == 0, "Faible : le voisin n'est pas touché");
        // Force + Vitesse + Endurance au maximum : les coups de base débordent
        d.setLevel(Stat.STRENGTH, 100);
        d.setLevel(Stat.SPEED, 100);
        d.setLevel(Stat.ENDURANCE, 100);
        double r = com.evandouard.hxh.combat.AreaScaling.baseRadius(fighter);
        helper.assertTrue(r >= com.evandouard.hxh.combat.AreaScaling.MAX_RADIUS - 0.01, "Rayon maximal : " + r);
        float before = neighbour.getHealth();
        int hit = com.evandouard.hxh.combat.AreaScaling.baseSplash(fighter, target, 6f, fighter.damageSources().mobAttack(fighter));
        helper.assertTrue(hit == 1 && neighbour.getHealth() < before, "Le voisin prend l'éclat (" + hit + ", " + neighbour.getHealth() + ")");
        helper.assertTrue(target.getHealth() == target.getMaxHealth(), "La cible elle-même n'est pas comptée deux fois");
        // Techniques de Nen : Volonté + Nen
        d.setLevel(Stat.WILLPOWER, 100);
        d.setNenLevel(100);
        helper.assertTrue(com.evandouard.hxh.combat.AreaScaling.canSpread(com.evandouard.hxh.hatsu.Techniques.KILLUA_THUNDERBOLT), "Thunderbolt peut déborder");
        helper.assertFalse(com.evandouard.hxh.combat.AreaScaling.canSpread(com.evandouard.hxh.hatsu.Techniques.PITOU_DOCTOR_BLYTHE), "Soin : cible unique");
        helper.assertFalse(com.evandouard.hxh.combat.AreaScaling.canSpread(com.evandouard.hxh.hatsu.Techniques.BASIC_ATTACK), "Coup de base : pas par le Nen");
        helper.runAfterDelay(2, () -> {
            neighbour.setHealth(neighbour.getMaxHealth());
            com.evandouard.hxh.combat.AreaScaling.casting(fighter, com.evandouard.hxh.hatsu.Techniques.KILLUA_THUNDERBOLT);
            target.invulnerableTime = 0;
            target.hurt(com.evandouard.hxh.hatsu.Techniques.damageFrom(fighter), 4f);
            helper.assertTrue(neighbour.getHealth() < neighbour.getMaxHealth(), "Technique de Nen en zone : " + neighbour.getHealth());
            helper.runAfterDelay(2, () -> {
                neighbour.setHealth(neighbour.getMaxHealth());
                target.setHealth(target.getMaxHealth());
                com.evandouard.hxh.combat.AreaScaling.casting(fighter, com.evandouard.hxh.hatsu.Techniques.KILLUA_THUNDERBOLT);
                d.setLevel(Stat.WILLPOWER, 0);
                d.setNenLevel(0);
                target.invulnerableTime = 0;
                target.hurt(com.evandouard.hxh.hatsu.Techniques.damageFrom(fighter), 4f);
                helper.assertTrue(neighbour.getHealth() == neighbour.getMaxHealth(), "Sous le seuil de Nen : pas de zone");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void mobsChooseKicksAndChargedStrikes(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.nen.NenMobAI.chooseMove(2.0, true, true, 0.1f) == com.evandouard.hxh.nen.NenMobAI.Move.KICK, "Au pied : coup de pied");
        helper.assertTrue(com.evandouard.hxh.nen.NenMobAI.chooseMove(3.0, true, true, 0.1f) == com.evandouard.hxh.nen.NenMobAI.Move.STRIKE, "Un peu plus loin : frappe chargée");
        helper.assertTrue(com.evandouard.hxh.nen.NenMobAI.chooseMove(2.0, false, true, 0.1f) == com.evandouard.hxh.nen.NenMobAI.Move.STRIKE, "Pied en recharge : frappe chargée");
        helper.assertTrue(com.evandouard.hxh.nen.NenMobAI.chooseMove(6.0, true, true, 0.0f) == com.evandouard.hxh.nen.NenMobAI.Move.NONE, "Trop loin : rien");
        helper.assertTrue(com.evandouard.hxh.nen.NenMobAI.chooseMove(2.0, true, true, 0.9f) == com.evandouard.hxh.nen.NenMobAI.Move.NONE, "Il ne frappe pas à chaque tick");
        int perfectLo = com.evandouard.hxh.nen.NenMobAI.windupTicks(0.2f), perfectHi = com.evandouard.hxh.nen.NenMobAI.windupTicks(0.99f);
        helper.assertTrue(Combat.chargeValue(perfectLo) >= Combat.CHARGE_PERFECT_FROM && Combat.chargeValue(perfectHi) >= Combat.CHARGE_PERFECT_FROM,
                "Le maintien normal d'un mob tombe sur une frappe parfaite : " + perfectLo + "-" + perfectHi);
        helper.assertTrue(Combat.chargeValue(com.evandouard.hxh.nen.NenMobAI.windupTicks(0.05f)) < Combat.CHARGE_FAIL_BELOW, "Parfois il s'impatiente : frappe ratée");
        // Bout en bout : un personnage au Nen frappe une cible collée à lui
        var gon = helper.spawn(com.evandouard.hxh.registry.ModEntities.GON.get(), new BlockPos(2, 1, 2));
        gon.prepare();
        var dummy = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(3, 1, 2));
        dummy.setNoAi(true);
        float before = dummy.getHealth();
        gon.setTarget(dummy);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(dummy.getHealth() < before, "Le personnage a frappé sa cible (vie " + dummy.getHealth() + "/" + before + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void slowedTimeStretchesTheStrikeBar(GameTestHelper helper) {
        var z = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        Combat.startStrike(z);
        helper.runAfterDelay(12, () -> {
            long before = Combat.heldTicks(z);
            Combat.delayCharge(z, 8);
            helper.assertTrue(Combat.heldTicks(z) == before - 8, "La barre de frappe prend du retard sous le temps ralenti");
            helper.succeed();
        });
    }
}
