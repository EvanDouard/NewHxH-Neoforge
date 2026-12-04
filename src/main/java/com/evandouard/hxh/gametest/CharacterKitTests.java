package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.data.NenType;
import com.evandouard.hxh.hatsu.Hatsu;
import com.evandouard.hxh.hatsu.KitBars;
import com.evandouard.hxh.hatsu.Netero;
import com.evandouard.hxh.nen.NenModes;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Personnages ajoutés depuis la fiche docs/hatsu-et-techniques.md. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class CharacterKitTests {

    /** Husk immobile, regardant vers +X. */
    static Zombie husk(GameTestHelper helper, int x) {
        Zombie z = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(x, 1, 1));
        z.setNoGravity(true);
        z.setYRot(-90f);
        z.setYHeadRot(-90f);
        z.setXRot(0f);
        return z;
    }

    static HunterData hunter(Zombie z, NenType type, String kit) {
        HunterData d = HunterStats.get(z);
        d.setNenType(type);
        NenModes.unlock(z);
        d.setNenRevealed(true);
        d.setNenLevel(100);
        d.setAura(d.auraMax());
        if (kit != null) d.setKit(kit);
        return d;
    }

    @GameTest(template = "empty")
    public static void neteroPrayerFillsAndZeroHandNeedsIt(GameTestHelper helper) {
        Zombie netero = husk(helper, 0);
        HunterData d = hunter(netero, NenType.ENHANCER, "netero");
        long now = helper.getLevel().getGameTime();
        // Le Bodhisattva aux mille mains et la Prière rapide ont été retirés du kit de Netero
        helper.assertFalse(Hatsu.select(netero, "netero_kannon"), "Bodhisattva retiré du kit");
        helper.assertFalse(Hatsu.select(netero, "netero_quick_prayer"), "Prière rapide retirée du kit");
        // Prier remplit la jauge
        for (int t = 10; t <= 200; t += 10) Netero.prayTick(netero, t);
        helper.assertTrue(Math.abs(d.kitValue(KitBars.PRAYER) - 50f) < 0.01f, "10 s de prière : 50 → " + d.kitValue(KitBars.PRAYER));
        // Main zéro : seulement prière pleine
        d.setAura(d.auraMax());
        helper.assertTrue("message.hxh.no_prayer".equals(Hatsu.castRefusal(d, Netero.ZERO_HAND, now)), "Main zéro : prière pleine requise");
        d.setKitValue(KitBars.PRAYER, KitBars.PRAYER_MAX);
        helper.assertTrue(Hatsu.castRefusal(d, Netero.ZERO_HAND, now) == null, "Prière pleine : Main zéro prête");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zoldyckAssassinHitsIsolatedTargetsHarder(GameTestHelper helper) {
        Zombie silva = husk(helper, 0);
        Zombie target = husk(helper, 2);
        hunter(silva, NenType.EMITTER, "silva");
        float alone = Hatsu.modifyOutgoingMelee(silva, target, 10f);
        helper.assertTrue(alone >= 12.4f, "Cible isolée : +25 % : " + alone);
        Zombie other = husk(helper, 4);
        float crowded = Hatsu.modifyOutgoingMelee(silva, target, 10f);
        helper.assertTrue(crowded <= 10.01f, "Un autre être vivant à côté : pas de bonus : " + crowded);
        other.discard();
        silva.discard();
        Zombie killua = husk(helper, 1);
        hunter(killua, NenType.TRANSMUTER, "killua");
        helper.assertTrue(Hatsu.modifyOutgoingMelee(killua, target, 10f) <= 10.01f, "Killua n'a pas encore le bonus");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void botobaiVeteranIsStrongerWhenHealthy(GameTestHelper helper) {
        Zombie botobai = husk(helper, 0);
        hunter(botobai, NenType.ENHANCER, "botobai");
        botobai.setHealth(botobai.getMaxHealth());
        botobai.tickCount = 20;
        com.evandouard.hxh.hatsu.Characters.BOTOBAI_VETERAN.tick(botobai);
        helper.assertTrue(botobai.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)
                && botobai.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "En forme : puissance et résistance");
        botobai.removeAllEffects();
        botobai.setHealth(botobai.getMaxHealth() * 0.3f);
        com.evandouard.hxh.hatsu.Characters.BOTOBAI_VETERAN.tick(botobai);
        helper.assertTrue(!botobai.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Blessé : pas de bonus");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void zeroHandSpendsAllAura(GameTestHelper helper) {
        Zombie netero = husk(helper, 0);
        HunterData d = hunter(netero, NenType.ENHANCER, "netero");
        d.setAura(d.auraMax());
        helper.assertTrue(Netero.ZERO_HAND.perform(netero, 1f), "La Main zéro part");
        helper.assertTrue(d.aura() < 0.01f, "Toute l'aura est dépensée : " + d.aura());
        helper.succeed();
    }

    /** Godspeed : 1 minute de vitesse, sans plus ralentir le monde (c'est le rôle de Faster ! Faster !). */
    @GameTest(template = "empty")
    public static void godspeedLastsAMinuteAndFasterFasterNeedsIt(GameTestHelper helper) {
        Zombie killua = husk(helper, 0);
        hunter(killua, NenType.TRANSMUTER, "killua");
        Zombie other = husk(helper, 5);
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.KILLUA_FASTER.entityRefusal(killua) != null, "Faster ! Faster ! : refusé hors Godspeed");
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.KILLUA_GODSPEED.perform(killua, 1f), "Le Godspeed part");
        var speed = killua.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED);
        helper.assertTrue(speed != null && speed.getDuration() >= 1100, "Godspeed : une minute (" + (speed == null ? 0 : speed.getDuration()) + ")");
        helper.assertTrue(!other.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Le Godspeed seul ne ralentit plus personne");
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.KILLUA_FASTER.entityRefusal(killua) == null, "Faster ! Faster ! permis en Godspeed");
        helper.succeed();
    }

    /**
     * Vrai ralentissement du temps : mobs, mobs à Nen, entités personnalisées, flèches (de squelette) et joueur — ceux
     * de la bulle sautent des ticks, le lanceur, ses projectiles, les lointains et les joueurs (freinés par effets) non.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void fasterFasterSlowsEverythingInTheBubble(GameTestHelper helper) {
        Zombie killua = husk(helper, 0);
        hunter(killua, NenType.TRANSMUTER, "killua");
        killua.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 200, 2));
        java.util.List<net.minecraft.world.entity.Entity> inside = new java.util.ArrayList<>();
        for (int i = 0; i < 8; i++) inside.add(husk(helper, 3)); // mobs classiques
        Zombie nenMob = husk(helper, 3);
        hunter(nenMob, NenType.ENHANCER, "gon"); // mob avec Nen
        inside.add(nenMob);
        var custom = helper.spawn(net.minecraft.world.entity.EntityType.byString("hxh:gon").orElseThrow(), 3, 1, 3); // entité personnalisée
        inside.add(custom);
        var customNen = helper.spawn(net.minecraft.world.entity.EntityType.byString("hxh:killua").orElseThrow(), 3, 1, 4); // personnalisée avec Nen
        inside.add(customNen);
        var far = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        far.setPos(far.getX() + 60, far.getY(), far.getZ());
        var player = helper.makeMockServerPlayerInLevel();
        player.setPos(killua.getX() + 3, killua.getY(), killua.getZ()); // dans la bulle (le joueur simulé naît loin)
        var skelArrow = helper.spawn(net.minecraft.world.entity.EntityType.ARROW, 4, 2, 4);
        var ownArrow = helper.spawn(net.minecraft.world.entity.EntityType.ARROW, 4, 2, 5);
        ownArrow.setOwner(killua);
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.KILLUA_FASTER.perform(killua, 1f), "Faster ! Faster ! part");
        helper.assertTrue(com.evandouard.hxh.hatsu.TimeSlow.active(killua), "La bulle est ouverte");
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                && player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN), "Un joueur dans la bulle est freiné (Lenteur + Fatigue)");
        // la bulle suit le lanceur : on la met à jour comme le fait le serveur à chaque tick
        helper.assertTrue(!com.evandouard.hxh.hatsu.TimeSlow.skipsTick(killua), "Killua agit normalement");
        helper.assertTrue(!com.evandouard.hxh.hatsu.TimeSlow.skipsTick(far), "Hors du rayon : temps normal");
        helper.assertTrue(!com.evandouard.hxh.hatsu.TimeSlow.skipsTick(player), "Un joueur n'est pas gelé tick par tick");
        helper.assertTrue(!com.evandouard.hxh.hatsu.TimeSlow.skipsTick(ownArrow), "Les projectiles de Killua vont à pleine vitesse");
        int skipped = 0, kept = 0;
        for (var e : inside) { if (com.evandouard.hxh.hatsu.TimeSlow.skipsTick(e)) skipped++; else kept++; }
        helper.assertTrue(skipped > 0 && kept > 0, "Les entités de la bulle sautent des ticks (" + skipped + " sautent, " + kept + " tiquent)");
        // une flèche dans la bulle avance bien plus lentement qu'une flèche hors de la bulle
        skelArrow.setNoGravity(true);
        skelArrow.setDeltaMovement(0.5, 0, 0);
        var freeArrow = helper.spawn(net.minecraft.world.entity.EntityType.ARROW, 4, 2, 6);
        freeArrow.setPos(freeArrow.getX() + 60, freeArrow.getY(), freeArrow.getZ());
        freeArrow.setNoGravity(true);
        freeArrow.setDeltaMovement(0.5, 0, 0);
        double x0 = skelArrow.getX(), x1 = freeArrow.getX();
        helper.runAfterDelay(24, () -> {
            double slow = skelArrow.getX() - x0, free = freeArrow.getX() - x1;
            helper.assertTrue(free > 3 && slow < free * 0.2, "Flèche ralentie dans la bulle : " + slow + " contre " + free + " dehors");
            helper.assertTrue(player.hasEffect(com.evandouard.hxh.effect.ModEffects.TIME_SLOWED), "Le joueur ralenti voit l'effet Temps ralenti");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void memoryBombFiresSixBulletsThenReloads(GameTestHelper helper) {
        Zombie pakunoda = husk(helper, 0);
        Zombie target = husk(helper, 8);
        HunterData d = hunter(pakunoda, NenType.SPECIALIST, "pakunoda");
        var bomb = com.evandouard.hxh.hatsu.Characters.PAKUNODA_MEMORY_BOMB;
        for (int i = 1; i <= 5; i++) {
            bomb.perform(pakunoda, 1f); // la balle part, touchée ou non
            helper.assertTrue(bomb.cooldownFor(d) == 0, "Balle " + i + " : pas de recharge");
        }
        bomb.perform(pakunoda, 1f);
        helper.assertTrue(bomb.cooldownFor(d) > 0, "Après la 6e : rechargement");
        bomb.perform(pakunoda, 1f);
        helper.assertTrue(bomb.cooldownFor(d) == 0, "Rechargé : la série repart");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void risingSunGrowsWithDamageTaken(GameTestHelper helper) {
        Zombie feitan = husk(helper, 0);
        HunterData d = hunter(feitan, NenType.TRANSMUTER, "feitan");
        float calm = com.evandouard.hxh.hatsu.Specials.sunDamage(feitan);
        com.evandouard.hxh.hatsu.Specials.FEITAN_PAIN.modifyIncoming(feitan, feitan.damageSources().generic(), 12f);
        float hurt = com.evandouard.hxh.hatsu.Specials.sunDamage(feitan);
        helper.assertTrue(hurt >= calm + 11.9f, "Le Soleil levant monte avec les dégâts reçus : " + calm + " → " + hurt);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void countdownBombIsRandomAndDefusedByContact(GameTestHelper helper) {
        Zombie genthru = husk(helper, 0);
        Zombie target = husk(helper, 4);
        hunter(genthru, NenType.CONJURER, "genthru");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.GENTHRU_COUNTDOWN.perform(genthru, 1f), "La bombe est posée");
        long now = helper.getLevel().getGameTime();
        long at = target.getPersistentData().getLong(com.evandouard.hxh.nen.Exorcism.BOMB);
        helper.assertTrue(at - now >= 20 && at - now <= 100, "Délai entre 1 et 5 s : " + (at - now));
        var hit = genthru.damageSources().mobAttack(target);
        for (int i = 0; i < com.evandouard.hxh.hatsu.Kinds.BOMB_DEFUSE_CONTACTS; i++) {
            helper.assertTrue(target.getPersistentData().contains(com.evandouard.hxh.nen.Exorcism.BOMB), "Contact " + i + " : encore armée");
            com.evandouard.hxh.hatsu.Characters.GENTHRU_BOMBER.modifyIncoming(genthru, hit, 1f);
        }
        helper.assertTrue(!target.getPersistentData().contains(com.evandouard.hxh.nen.Exorcism.BOMB), "Trois contacts : désamorcée");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot5RoyalPressureStanceAndFocusedShot(GameTestHelper helper) {
        Zombie meruem = husk(helper, 0);
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        near.setNoGravity(true);
        hunter(meruem, NenType.EMITTER, "meruem");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.MERUEM_PRESSURE.perform(meruem, 1f), "Pression royale part");
        helper.assertTrue(near.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "L'ennemi proche est ralenti");
        helper.assertTrue(near.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS), "L'ennemi proche est affaibli");
        Zombie nobunaga = husk(helper, 6);
        hunter(nobunaga, NenType.ENHANCER, "nobunaga");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.NOBUNAGA_STANCE.perform(nobunaga, 1f), "Posture du samouraï part");
        helper.assertTrue(nobunaga.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Résistance en posture");
        helper.assertTrue(nobunaga.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Force en posture");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot6HeatWaveBurnsAndPhantomStepHides(GameTestHelper helper) {
        Zombie feitan = husk(helper, 0);
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        near.setNoGravity(true);
        hunter(feitan, NenType.TRANSMUTER, "feitan");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.FEITAN_HEAT_WAVE.perform(feitan, 1f), "Vague de chaleur part");
        helper.assertTrue(near.getRemainingFireTicks() > 0 || near.isDeadOrDying(), "L'ennemi proche brûle");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.FEITAN_PHANTOM_STEP.perform(feitan, 1f), "Pas fantôme part");
        helper.assertTrue(feitan.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "Feitan est invisible");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot7ElectricFistSlowsAndSmashHits(GameTestHelper helper) {
        Zombie killua = husk(helper, 0);
        hunter(killua, NenType.TRANSMUTER, "killua");
        Zombie close = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        close.setNoGravity(true);
        close.setPos(close.getX(), killua.getY(), close.getZ());
        killua.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 100, 2)); // Godspeed
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.KILLUA_ELECTRIC_FIST.perform(killua, 1f), "Le poing se charge");
        helper.assertTrue(com.evandouard.hxh.hatsu.LoadedFist.isLoaded(killua), "la main est chargée");
        helper.assertFalse(close.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "rien ne part tant qu'on ne frappe pas");
        // le prochain coup décharge à l'impact
        close.hurt(killua.damageSources().mobAttack(killua), 3f);
        helper.assertTrue(close.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) || close.isDeadOrDying(),
                "Le poing électrique paralyse à l'impact");
        helper.assertFalse(com.evandouard.hxh.hatsu.LoadedFist.isLoaded(killua), "la charge est consommée par le coup");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot8CloudBlindsAndGuardResists(GameTestHelper helper) {
        Zombie morel = husk(helper, 0);
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 1, 1));
        near.setNoGravity(true);
        hunter(morel, NenType.MANIPULATOR, "morel");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.MOREL_BLINDING_CLOUD.perform(morel, 1f), "Le nuage part");
        helper.assertTrue(near.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "L'ennemi proche est aveuglé");
        Zombie guard = husk(helper, 6);
        hunter(guard, NenType.ENHANCER, "tsezguerra");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.TSEZGUERRA_INSTANT_GUARD.perform(guard, 1f), "La défense part");
        helper.assertTrue(guard.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Résistance active");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot9ChargeBuffsUvogin(GameTestHelper helper) {
        Zombie uvogin = husk(helper, 0);
        hunter(uvogin, NenType.ENHANCER, "uvogin");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.UVOGIN_CHARGE.perform(uvogin, 1f), "La charge part");
        helper.assertTrue(uvogin.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "Vitesse active");
        helper.assertTrue(uvogin.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "Force active");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lot10UltrasoundRevealsAndPounceLeaps(GameTestHelper helper) {
        Zombie leorio = husk(helper, 0);
        Zombie near = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 1, 1));
        near.setNoGravity(true);
        hunter(leorio, NenType.EMITTER, "leorio");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.LEORIO_ULTRASOUND.perform(leorio, 1f), "Les ultrasons partent");
        helper.assertTrue(near.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "L'ennemi proche est révélé");
        Zombie pitou = husk(helper, 10);
        hunter(pitou, NenType.SPECIALIST, "neferpitou");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.PITOU_POUNCE.perform(pitou, 1f), "Le bond part");
        helper.assertTrue(pitou.getDeltaMovement().x > 0.02 && pitou.getDeltaMovement().x < 0.2,
                "Pitou n'avance que d'un bloc environ (est) : " + pitou.getDeltaMovement().x);
        helper.assertTrue(pitou.getDeltaMovement().y > 1.0, "Grand saut (~7 blocs) : " + pitou.getDeltaMovement().y);
        var dive = com.evandouard.hxh.hatsu.Characters.diveDirection(new net.minecraft.world.phys.Vec3(0, 8, 0), new net.minecraft.world.phys.Vec3(4, 0, 0));
        helper.assertTrue(dive.y < -0.5 && dive.x > 0 && Math.abs(dive.length() - 1) < 1e-6, "plongeon vers le curseur : " + dive);
        var up = com.evandouard.hxh.hatsu.Characters.diveDirection(new net.minecraft.world.phys.Vec3(0, 8, 0), new net.minecraft.world.phys.Vec3(4, 20, 0));
        helper.assertTrue(up.y <= -0.5, "regard vers le haut : plongeon quand même vers le bas : " + up);
        // L'impact a lieu à l'atterrissage, pas au départ
        var victim = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(11, 1, 1)); // pas un zombie : les zombies sont alliés
        victim.setNoGravity(true);
        float before = victim.getHealth();
        pitou.setPos(victim.getX() - 2, victim.getY(), victim.getZ());
        com.evandouard.hxh.hatsu.NenTasks.flushForTests();
        helper.assertTrue(victim.getHealth() < before, "L'atterrissage frappe l'ennemi proche : " + victim.getHealth());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void elasticFistPullsTheTargetBack(GameTestHelper helper) {
        Zombie hisoka = husk(helper, 0);
        Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5, 1, 1));
        target.setNoGravity(true);
        target.setPos(target.getX(), hisoka.getY(), target.getZ());
        hunter(hisoka, NenType.TRANSMUTER, "hisoka");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.HISOKA_ELASTIC_FIST.perform(hisoka, 1f), "Le poing touche à 5 blocs");
        helper.assertTrue(target.getDeltaMovement().x < -0.3, "La cible est ramenée vers Hisoka (ouest) : " + target.getDeltaMovement().x);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void passivesOfTheFileReduceDamageAndBoostFists(GameTestHelper helper) {
        Zombie meruem = husk(helper, 0);
        hunter(meruem, NenType.EMITTER, "meruem");
        float kept = com.evandouard.hxh.hatsu.Characters.MERUEM_KING.modifyIncoming(meruem, helper.getLevel().damageSources().mobAttack(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(8, 1, 1))), 10f);
        helper.assertTrue(Math.abs(kept - 8.5f) < 0.01f, "Corps du Roi : 10 → 8,5 (" + kept + ")");
        float boom = com.evandouard.hxh.hatsu.Characters.YOUPI_VITALITY.modifyIncoming(meruem, helper.getLevel().damageSources().explosion(null, null), 10f);
        helper.assertTrue(Math.abs(boom - 5f) < 0.01f, "Corps monstrueux : explosion 10 → 5 (" + boom + ")");
        Zombie youpi = husk(helper, 10);
        hunter(youpi, NenType.TRANSMUTER, "youpi");
        var rageP = com.evandouard.hxh.hatsu.Characters.YOUPI_GROWING_RAGE;
        rageP.modifyIncoming(youpi, helper.getLevel().damageSources().mobAttack(meruem), 15f);
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.rage(youpi) == 30, "Rage : 15 dégâts → 30 (" + com.evandouard.hxh.hatsu.Characters.rage(youpi) + ")");
        float angry = rageP.modifyOutgoingMelee(youpi, meruem, 10f);
        helper.assertTrue(Math.abs(angry - 11f) < 0.01f, "Rage 30 : poings +10 % (" + angry + ")");
        Zombie foe = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(12, 1, 1));
        var genius = com.evandouard.hxh.hatsu.Characters.MERUEM_KING;
        float first = genius.modifyOutgoingMelee(meruem, foe, 10f);
        genius.modifyOutgoingMelee(meruem, foe, 10f);
        float third = genius.modifyOutgoingMelee(meruem, foe, 10f);
        helper.assertTrue(third > first * 1.09f, "Génie du combat : le 3e coup frappe plus fort (" + first + " → " + third + ")");
        Zombie pouf = husk(helper, 14);
        hunter(pouf, NenType.MANIPULATOR, "shaiapouf");
        var calc = com.evandouard.hxh.hatsu.Characters.POUF_CALCULATING;
        var hitByFoe = helper.getLevel().damageSources().mobAttack(foe);
        float unseen = calc.modifyIncoming(pouf, hitByFoe, 10f);
        float seen = calc.modifyIncoming(pouf, hitByFoe, 10f);
        helper.assertTrue(unseen == 10f && Math.abs(seen - 8.5f) < 0.01f, "Esprit calculateur : 10 puis 8,5 (" + unseen + ", " + seen + ")");
        Zombie palm = husk(helper, 16);
        hunter(palm, NenType.ENHANCER, "palm");
        for (int i = 0; i < 4; i++) {
            Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(18 + i, 1, 1));
            com.evandouard.hxh.hatsu.Characters.PALM_WINK_BLUE.modifyOutgoingMelee(palm, z, 1f);
        }
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.palmTracked(palm).size() == 3, "Wink Blue : 3 cibles suivies au plus");
        Zombie pitou = husk(helper, 6);
        hunter(pitou, NenType.SPECIALIST, "neferpitou");
        float guarded = com.evandouard.hxh.hatsu.Characters.PITOU_ROYAL_GUARD.modifyIncoming(pitou, helper.getLevel().damageSources().mobAttack(foe), 10f);
        helper.assertTrue(Math.abs(guarded - 9f) < 0.01f, "Garde royal : 10 → 9 (" + guarded + ")");
        Zombie phinks = husk(helper, 4);
        hunter(phinks, NenType.ENHANCER, "phinks");
        Zombie dummy = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 1, 1));
        float punch = com.evandouard.hxh.hatsu.Specials.PHINKS_BRAWLER.modifyOutgoingMelee(phinks, dummy, 10f);
        helper.assertTrue(Math.abs(punch - 11.5f) < 0.01f, "Bagarreur à mains nues : 10 → 11,5 (" + punch + ")");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void stealChainDrainsAuraAndCocoonImmobilizes(GameTestHelper helper) {
        Zombie kura = husk(helper, 0);
        HunterData kd = hunter(kura, NenType.CONJURER, "kurapika");
        Zombie victim = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 1, 1));
        victim.setNoGravity(true);
        var vd = com.evandouard.hxh.stats.HunterStats.get(victim);
        vd.setAuraMax(100);
        vd.setAura(80f);
        float before = kd.aura();
        kd.setAura(Math.max(0f, before - 50f));
        float mid = kd.aura();
        boolean ok = com.evandouard.hxh.hatsu.Characters.KURAPIKA_STEAL_CHAIN.perform(kura, 1f);
        helper.assertTrue(ok, "La chaîne voleuse touche la cible");
        helper.assertTrue(vd.aura() < 80f && vd.aura() > 60f, "Sans Temps de l'Empereur : petite part d'aura (" + vd.aura() + ")");
        helper.assertTrue(kd.aura() > mid, "Kurapika en gagne (" + mid + " → " + kd.aura() + ")");
        // Sous Temps de l'Empereur : la moitié de l'aura (et la technique volée 2 min)
        kd.setVow(com.evandouard.hxh.hatsu.Vows.Vow.LIFE_PRICE.id(), "", 0L);
        vd.setAura(80f);
        com.evandouard.hxh.hatsu.Characters.KURAPIKA_STEAL_CHAIN.perform(kura, 1f);
        helper.assertTrue(vd.aura() <= 41f, "Sous Temps de l'Empereur : moitié de l'aura (" + vd.aura() + ")");
        Zombie pouf = husk(helper, 8);
        hunter(pouf, NenType.MANIPULATOR, "shaiapouf");
        Zombie prey = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(10, 1, 1));
        prey.setNoGravity(true);
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.POUF_COCOON.perform(pouf, 1f), "Le cocon part sur la cible");
        helper.assertTrue(prey.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "La cible est immobilisée dans le cocon");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void hisokaIsFearlessAndFansHisCardsWhenCharged(GameTestHelper helper) {
        Zombie hisoka = husk(helper, 1);
        hunter(hisoka, NenType.TRANSMUTER, "hisoka");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.fearImmune(hisoka), "Hisoka est insensible à la peur");
        Zombie other = husk(helper, 4);
        hunter(other, NenType.ENHANCER, "gon");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Hatsu.fearImmune(other), "Gon peut avoir peur");
        var cards = com.evandouard.hxh.hatsu.Techniques.CardThrow.class;
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.CardThrow.cardsFor(0.1f) == 1, "Simple pression : une carte");
        int fan = com.evandouard.hxh.hatsu.Techniques.CardThrow.cardsFor(1f);
        helper.assertTrue(fan == com.evandouard.hxh.hatsu.Techniques.CardThrow.FAN_MAX, "Charge pleine : éventail maximal (" + fan + ")");
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.CardThrow.cardsFor(0.5f) >= 3, "Charge moyenne : éventail");
        helper.assertTrue(cards != null && com.evandouard.hxh.hatsu.Techniques.HISOKA_CARDS.isCharged(), "Les cartes se chargent");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void leaderJumpsInTheAirWithinItsLimit(GameTestHelper helper) {
        Zombie tsez = husk(helper, 2);
        hunter(tsez, NenType.ENHANCER, "tsezguerra");
        tsez.setNoGravity(false);
        tsez.setPos(tsez.getX(), tsez.getY() + 3, tsez.getZ());
        tsez.setOnGround(false);
        int allowed = com.evandouard.hxh.hatsu.Characters.airJumpsAllowed(tsez);
        helper.assertTrue(allowed == 1, "Volonté 0 : un seul saut en l'air (" + allowed + ")");
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.airJump(tsez), "Le premier saut en l'air est accordé");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Characters.airJump(tsez), "Le second est refusé (limite)");
        Zombie other = husk(helper, 4);
        other.setPos(other.getX(), other.getY() + 3, other.getZ());
        other.setOnGround(false);
        helper.assertTrue(!com.evandouard.hxh.hatsu.Characters.airJump(other), "Sans le Meneur : pas de saut en l'air");
        helper.succeed();
    }

    /** Chaque technique de chaque personnage jouable part sans erreur, lancée par un mob sur une cible devant lui. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyTechniqueOfEveryKitRuns(GameTestHelper helper) {
        Zombie caster = husk(helper, 0);
        Zombie target = husk(helper, 2);
        StringBuilder failures = new StringBuilder();
        int cast = 0;
        for (var kit : com.evandouard.hxh.hatsu.HatsuKits.playable()) {
            HunterData d = hunter(caster, kit.type(), kit.id());
            for (String id : kit.techniques()) {
                var t = com.evandouard.hxh.hatsu.Techniques.get(id);
                if (t == null) {
                    failures.append(kit.id()).append(": technique inconnue ").append(id).append("; ");
                    continue;
                }
                if (!t.implemented()) {
                    failures.append(kit.id()).append(": technique non jouable ").append(id).append("; ");
                    continue;
                }
                if (t.isCharged()) continue;
                d.setAura(d.auraMax());
                for (var bar : KitBars.of(kit.id())) d.setKitValue(bar.key(), bar.max());
                target.setHealth(target.getMaxHealth());
                try {
                    t.perform(caster, 1f);
                    com.evandouard.hxh.hatsu.NenTasks.flushForTests();
                    cast++;
                } catch (RuntimeException e) {
                    failures.append(kit.id()).append("/").append(id).append(" : ").append(e).append("; ");
                }
            }
            for (var p : kit.passives()) if (!p.implemented()) failures.append(kit.id()).append(": passif non jouable ").append(p.id()).append("; ");
        }
        helper.assertTrue(failures.length() == 0, failures.toString());
        helper.assertTrue(cast > 50, "Techniques lancées : " + cast);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void specialMechanicsWork(GameTestHelper helper) {
        Zombie a = husk(helper, 0);
        Zombie b = husk(helper, 2);
        long now = helper.getLevel().getGameTime();
        // Biscuit : deux formes, la taille suit, et disparaît quand on change de personnage
        HunterData d = hunter(a, NenType.TRANSMUTER, "biscuit");
        float small = com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(a, b, 10f);
        com.evandouard.hxh.hatsu.Specials.BISCUIT_SWITCH_FORM.perform(a, 1f);
        a.tickCount = 20;
        com.evandouard.hxh.hatsu.Hatsu.tickPassives(a);
        float big = com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(a, b, 10f);
        helper.assertTrue(small < 10f && big > 14.9f, "Petite forme ×0,8, grande ×1,5 : " + small + " / " + big);
        helper.assertTrue(a.getScale() > 1.3f, "Grande forme : plus grande (" + a.getScale() + ")");
        d.setKit("gon");
        com.evandouard.hxh.hatsu.Hatsu.tickPassives(a);
        helper.assertTrue(Math.abs(a.getScale() - 1f) < 0.01f, "Autre personnage : taille normale (" + a.getScale() + ")");
        // Phinks : tours limités par le Nen
        d = hunter(a, NenType.ENHANCER, "phinks");
        d.setNenLevel(25);
        int ok = 0;
        for (int i = 0; i < 4; i++) if (com.evandouard.hxh.hatsu.Specials.PHINKS_RIPPER_CYCLOTRON.perform(a, 1f)) ok++;
        helper.assertTrue(ok == 2, "Nen 25 : 2 tours au plus (obtenu " + ok + ")");
        float punch = com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(a, b, 4f);
        helper.assertTrue(Math.abs(punch - 9.6f) < 0.01f, "Le coup libère les tours : 4 × 1,15 (mains nues) + 2 × 2,5 = 9,6 (" + punch + ")");
        // Feitan : la douleur monte avec les coups reçus
        d = hunter(a, NenType.TRANSMUTER, "feitan");
        a.hurt(helper.getLevel().damageSources().generic(), 4f);
        helper.assertTrue(d.kitValue(KitBars.PAIN) >= 19f, "4 PV perdus : douleur 20 (" + d.kitValue(KitBars.PAIN) + ")");
        helper.assertTrue("message.hxh.no_pain".equals(Hatsu.castRefusal(d, com.evandouard.hxh.hatsu.Specials.FEITAN_RISING_SUN, now)),
                "Soleil levant : douleur pleine requise");
        // Shalnark : pas de contrôle au-delà de 10 niveaux d'écart
        d = hunter(a, NenType.MANIPULATOR, "shalnark");
        d.setNenLevel(20);
        HunterStats.get(b).setNenLevel(35);
        helper.assertTrue(!com.evandouard.hxh.hatsu.Specials.canControl(a, b), "Écart de 15 : l'antenne ne prend pas");
        HunterStats.get(b).setNenLevel(28);
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.canControl(a, b), "Écart de 8 : contrôle possible");
        // Knuckle : 12 dégâts = 6 de dette ; banqueroute = Zetsu forcé
        d = hunter(a, NenType.CONJURER, "knuckle");
        HunterData bd = hunter(b, NenType.ENHANCER, null);
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.KNUCKLE_POT_CLEAN.perform(a, 1f), "Pot-Clean s'attache");
        com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(a, b, 12f);
        float debt = b.getPersistentData().getFloat(com.evandouard.hxh.hatsu.Specials.HAKO_DEBT);
        helper.assertTrue(Math.abs(debt - 6f) < 0.01f, "12 dégâts → dette 6 (" + debt + ")");
        b.getPersistentData().putFloat(com.evandouard.hxh.hatsu.Specials.HAKO_DEBT, bd.auraMax() - 1);
        com.evandouard.hxh.hatsu.Hatsu.modifyOutgoingMelee(a, b, 4f);
        helper.assertTrue(bd.mode() == com.evandouard.hxh.data.NenMode.ZETSU, "Banqueroute : Zetsu");
        helper.assertTrue("message.hxh.bankrupt".equals(com.evandouard.hxh.nen.NenModes.trySetMode(b, com.evandouard.hxh.data.NenMode.REN)),
                "Impossible de quitter le Zetsu en banqueroute");
        // Chrollo : vole puis utilise
        d = hunter(a, NenType.SPECIALIST, "chrollo");
        b.getPersistentData().putString(com.evandouard.hxh.hatsu.Specials.LAST_TECHNIQUE, "leorio_shockwave");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.CHROLLO_SKILL_HUNTER.perform(a, 1f), "Le livre vole la technique");
        helper.assertTrue("leorio_shockwave".equals(a.getPersistentData().getString(com.evandouard.hxh.hatsu.Specials.BOOK)), "Page remplie");
        com.evandouard.hxh.hatsu.Specials.CHROLLO_SKILL_HUNTER.perform(a, 1f);
        helper.assertTrue(a.getPersistentData().getString(com.evandouard.hxh.hatsu.Specials.BOOK).isEmpty(), "Page utilisée puis effacée");
        helper.succeed();
    }

    /** Règle hxhNoResourceCost : la ressource du personnage (ici l'électricité de Killua) n'est ni exigée ni dépensée. */
    @GameTest(template = "empty")
    public static void noResourceCostRuleSkipsKitBars(GameTestHelper helper) {
        Zombie killua = husk(helper, 0);
        HunterData d = hunter(killua, NenType.TRANSMUTER, "killua");
        d.setAura(d.auraMax());
        d.setKitValue(KitBars.ELECTRICITY, 0f);
        var t = new com.evandouard.hxh.hatsu.Technique("test_resource_cost", NenType.TRANSMUTER, 0, 0) {
            @Override
            public boolean perform(net.minecraft.world.entity.LivingEntity caster, float power) {
                return true;
            }
        }.costs(KitBars.ELECTRICITY, 30);
        long now = helper.getLevel().getGameTime();
        try {
            com.evandouard.hxh.HxHGameRules.noResourceCostActive = false;
            helper.assertTrue("message.hxh.no_electricity".equals(Hatsu.castRefusal(d, t, now)), "Sans électricité : refus");
            com.evandouard.hxh.HxHGameRules.noResourceCostActive = true;
            helper.assertTrue(Hatsu.castRefusal(d, t, now) == null, "Règle active : plus de refus pour manque de ressource");
        } finally {
            com.evandouard.hxh.HxHGameRules.noResourceCostActive = false;
        }
        helper.succeed();
    }
}
