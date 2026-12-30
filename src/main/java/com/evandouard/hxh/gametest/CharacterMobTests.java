package com.evandouard.hxh.gametest;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.data.HunterData;
import com.evandouard.hxh.mob.CharacterEntity;
import com.evandouard.hxh.registry.ModEntities;
import com.evandouard.hxh.stats.HunterStats;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Personnages du manga en mob (Gon, Killua) : Hatsu de leur kit, neutres, s'entraident. */
@GameTestHolder(HxHMod.MODID)
@PrefixGameTestTemplate(false)
public final class CharacterMobTests {
    private CharacterMobTests() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void charactersAreFastOnlyInCombat(GameTestHelper helper) {
        CharacterEntity gon = helper.spawn(ModEntities.GON.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> {
            gon.calmWhenIdle();
            double idle = gon.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            Zombie z = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 3, 1, 3);
            gon.setTarget(z);
            gon.calmWhenIdle();
            double fight = gon.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(fight > idle * 2, "Rapide seulement en combat : repos " + idle + ", combat " + fight);
            gon.setTarget(null);
            gon.calmWhenIdle();
            helper.assertTrue(Math.abs(gon.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - idle) < 1e-9, "Retour au calme");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gonAndKilluaGetTheirHatsuAndStayNeutral(GameTestHelper helper) {
        CharacterEntity gon = helper.spawn(ModEntities.GON.get(), 1, 1, 1);
        CharacterEntity killua = helper.spawn(ModEntities.KILLUA.get(), 3, 1, 1);
        Zombie[] attacker = new Zombie[1];
        helper.runAfterDelay(5, () -> {
            for (CharacterEntity c : new CharacterEntity[]{gon, killua}) {
                HunterData data = HunterStats.get(c);
                helper.assertTrue(c.isPrepared(), c.characterId() + " : mob d'exemple appliqué");
                helper.assertTrue(data.nenUnlocked(), c.characterId() + " : maîtrise le Nen");
                helper.assertTrue(data.kit().equals(c.characterId()), c.characterId() + " : kit " + data.kit());
                helper.assertTrue(!(c instanceof Enemy), c.characterId() + " : neutre, pas hostile");
                helper.assertTrue(c.getTarget() == null, c.characterId() + " : n'attaque personne de lui-même");
                helper.assertTrue(c.getCustomName() != null, c.characterId() + " : nom affiché");
            }
            // on frappe Gon : il riposte, et Killua vient l'aider
            Zombie zombie = helper.spawn(EntityType.ZOMBIE, 2, 1, 4);
            attacker[0] = zombie;
            zombie.setNoAi(true);
            // beaucoup de vie (pas invulnérable : un mob invulnérable ne peut pas être pris pour cible)
            zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            zombie.setHealth(1000);
            // le coup peut être entièrement absorbé (Ten, passifs) : on enregistre l'agresseur comme le ferait un
            // coup qui porte, c'est ce que lit l'IA de riposte
            gon.hurt(gon.damageSources().mobAttack(zombie), 2f);
            gon.setLastHurtByMob(zombie);
        });
        helper.runAfterDelay(30, () -> helper.succeedWhen(() -> {
            Zombie zombie = attacker[0]; // (les tests voisins peuvent avoir leurs propres zombies)
            helper.assertTrue(zombie != null && zombie.isAlive(), "Le zombie est là");
            helper.assertTrue(gon.getTarget() == zombie, "Gon riposte (cible : " + gon.getTarget() + ", dernier agresseur : " + gon.getLastHurtByMob() + ")");
            helper.assertTrue(killua.getTarget() == zombie, "Killua vient aider Gon (cible : " + killua.getTarget() + ")");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void playerControlLeavesABodyAndCanBeBrokenByMashing(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET));
        com.evandouard.hxh.stats.HunterStats.get(player).setLevel(com.evandouard.hxh.data.Stat.STRENGTH, 12);
        Zombie master = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 2, 1, 2);
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.control(master, player, 600), "contrôle pris");
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.isControlled(player), "joueur marqué contrôlé");
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(com.evandouard.hxh.control.PlayerDoubleEntity.class,
                new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(8)).isEmpty(), "un corps double existe");
        var body = helper.getLevel().getEntitiesOfClass(com.evandouard.hxh.control.PlayerDoubleEntity.class,
                new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(8)).get(0);
        helper.assertTrue(body.owner().filter(player.getUUID()::equals).isPresent(), "le double porte la peau du joueur");
        helper.assertTrue(body.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.DIAMOND_HELMET),
                "le double porte l'armure du joueur");
        helper.assertTrue(com.evandouard.hxh.stats.HunterStats.get(body).level(com.evandouard.hxh.data.Stat.STRENGTH) == 12,
                "le double a les stats du joueur");
        int needed = com.evandouard.hxh.control.PlayerControl.pressesNeeded(master, player);
        for (int i = 0; i < needed - 1; i++) com.evandouard.hxh.control.PlayerControl.struggle(player);
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.isControlled(player), "pas encore libre avant la dernière pression");
        com.evandouard.hxh.control.PlayerControl.struggle(player);
        helper.assertTrue(!com.evandouard.hxh.control.PlayerControl.isControlled(player), "libre après les pressions");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(com.evandouard.hxh.control.PlayerDoubleEntity.class,
                new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(8)).isEmpty(), "le corps double a disparu");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void controlNeedleHoldsFiveTargetsAndFreesTheFirst(GameTestHelper helper) {
        Zombie illumi = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        Zombie[] targets = new Zombie[6];
        for (int i = 0; i < 6; i++) targets[i] = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 2 + i % 3, 1, 2 + i / 3);
        for (Zombie z : targets)
            helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(illumi, z), "aiguille plantée");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.count(illumi) == com.evandouard.hxh.control.ControlNeedles.MAX,
                "5 cibles au plus");
        helper.assertTrue(!targets[0].getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "la 1re est relâchée");
        helper.assertTrue(targets[5].getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "la 6e est contrôlée");
        helper.assertTrue(targets[5].getPersistentData().getLong(com.evandouard.hxh.hatsu.Specials.CONTROLLED_UNTIL)
                > helper.getLevel().getGameTime() + 1_000_000L, "durée sans limite");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void terpsichoraTogglesOnSelfAndHoldsFiveTargets(GameTestHelper helper) {
        var pitou = helper.makeMockServerPlayerInLevel();
        var data = com.evandouard.hxh.stats.HunterStats.get(pitou);
        var t = com.evandouard.hxh.hatsu.Techniques.PITOU_TERPSICHORA;
        // sans cible : à bascule, la recharge démarre à l'arrêt
        com.evandouard.hxh.hatsu.Techniques.terpsichoraSelf(pitou); // le ciblage est testé à part : ici, uniquement la bascule
        helper.assertTrue(t.isOn(data), "en cours : drapeau allumé");
        helper.assertTrue(pitou.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "en cours : Force II (effets : " + pitou.getActiveEffects() + ")");
        t.end(pitou);
        helper.assertTrue(!t.isOn(data) && !pitou.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "coupée : plus d'effet");
        // sur des mobs : 5 au plus
        Zombie[] z = new Zombie[6];
        for (int i = 0; i < 6; i++) z[i] = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 2 + i % 3, 1, 2 + i / 3);
        for (Zombie m : z)
            helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(pitou, m, com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_LIST,
                    com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_MAX), "fils posés");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.count(pitou, com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_LIST) == 5, "5 au plus");
        helper.assertTrue(!z[0].getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "le 6e libère le 1er");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainedMobEscapesInAboutFiveSecondsAtTenLevelsGap(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.mobEscapeTicks(100, 90) == 100, "100 contre 90 : 5 s");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.mobEscapeTicks(100, 100) == 60, "à égalité : 3 s");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.mobEscapeTicks(0, 100) == 30, "bien plus fort : 1,5 s au plus bas");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.mobEscapeTicks(100, 0) == 400, "bien plus faible : 20 s au plus haut");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void chainedMobBreaksFreeByItself(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setNoAi(true);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 4);
        victim.setNoAi(true);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "prise");
        int expected = com.evandouard.hxh.control.ChainGrip.holding(kurapika).needed;
        helper.assertTrue(expected <= 400, "durée de libération bornée : " + expected);
        helper.succeedWhen(() -> helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) == null, "libéré en " + expected + " ticks"));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainedMobCannotAttackNorShoot(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setNoAi(true);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var skeleton = helper.spawn(net.minecraft.world.entity.EntityType.SKELETON, 1, 1, 4);
        skeleton.setNoAi(true);
        var other = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 4, 1, 4);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "prise");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.isHeld(skeleton), "le squelette est retenu");
        float before = other.getHealth();
        other.hurt(skeleton.damageSources().mobAttack(skeleton), 5f);
        helper.assertTrue(other.getHealth() == before, "un coup du retenu ne fait aucun dégât");
        var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), skeleton,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        helper.assertTrue(!helper.getLevel().addFreshEntity(arrow), "sa flèche n'apparaît pas");
        com.evandouard.hxh.nen.NenMobAI.dash(skeleton, new net.minecraft.world.phys.Vec3(1, 0, 0), 1.2);
        helper.assertTrue(skeleton.getDeltaMovement().lengthSqr() < 1e-6, "ni dash");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void puppetDefendsItsMasterAgainstAnyOpponent(GameTestHelper helper) {
        var master = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var puppet = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 1);
        var gon = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 4, 1, 4);
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(master, puppet), "contrôle");
        master.tickCount = 100;
        master.setLastHurtMob(gon);
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.isMastersOpponent(master, gon), "son adversaire du moment");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Specials.forbiddenTarget(puppet, gon), "la marionnette peut le combattre");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.forbiddenTarget(puppet, master), "jamais son maître");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void controlledMobsAreFreedWhenTheirControllerDies(GameTestHelper helper) {
        var master = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        com.evandouard.hxh.nen.NenModes.unlock(master);
        var puppet = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 1);
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(master, puppet), "contrôle");
        helper.assertTrue(puppet.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "contrôlé");
        master.kill();
        helper.assertTrue(!puppet.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "libéré à la mort du contrôleur");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void releaseAllFreesEverythingTheCasterControls(GameTestHelper helper) {
        var master = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var a = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 1);
        var b = helper.spawn(net.minecraft.world.entity.EntityType.COW, 4, 1, 3);
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(master, a), "aiguille");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(master, b,
                com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_LIST, com.evandouard.hxh.hatsu.Techniques.TERPSICHORA_MAX), "Terpsichora");
        com.evandouard.hxh.control.ControlNeedles.releaseAll(master);
        helper.assertTrue(!a.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY)
                && !b.getPersistentData().hasUUID(com.evandouard.hxh.hatsu.Specials.CONTROLLED_BY), "tout est libéré");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.count(master) == 0, "liste vidée");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainGripCarriesThenThrowsTheTarget(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setNoAi(true);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 4);
        victim.setNoAi(true);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "prise");
        var g = com.evandouard.hxh.control.ChainGrip.holding(kurapika);
        com.evandouard.hxh.control.ChainGrip.carryStep(kurapika, victim, g);
        helper.assertTrue(g.carrying && victim.getDeltaMovement().lengthSqr() > 0, "la cible est tirée vers le point tenu : " + victim.getDeltaMovement());
        helper.assertTrue(g.until > helper.getLevel().getGameTime() + 100000L, "la chaîne n'expire jamais d'elle-même : seule la résistance (ou Kurapika) la brise");
        com.evandouard.hxh.control.ChainGrip.throwHeld(kurapika, victim, g);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) == null, "la prise prend fin au lancer");
        helper.assertTrue(victim.getDeltaMovement().z > 1.0, "projetée vers l'avant avec de l'inertie : " + victim.getDeltaMovement());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainGripEndingWhileCarryingKeepsNoMomentum(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setNoAi(true);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 4);
        victim.setNoAi(true);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "prise");
        var g = com.evandouard.hxh.control.ChainGrip.holding(kurapika);
        kurapika.setXRot(-30f); // il lève le regard une fois la cible prise
        com.evandouard.hxh.control.ChainGrip.carryStep(kurapika, victim, g);
        helper.assertTrue(victim.getDeltaMovement().y > 0, "portée vers le haut : " + victim.getDeltaMovement());
        com.evandouard.hxh.control.ChainGrip.end(kurapika);
        helper.assertTrue(!g.carrying && victim.getDeltaMovement().y <= 0 && victim.getDeltaMovement().horizontalDistanceSqr() < 1e-6,
                "la prise finie, plus d'élan : " + victim.getDeltaMovement());
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.MAX_DISTANCE <= 6, "laisse courte (quelques blocs)");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void stealingChainLendsTheTechniqueForAWhile(GameTestHelper helper) {
        var thief = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 3, 1, 1);
        var td = com.evandouard.hxh.stats.HunterStats.get(thief);
        var vd = com.evandouard.hxh.stats.HunterStats.get(victim);
        td.setKit("kurapika");
        vd.setKit("gon");
        long now = helper.getLevel().getGameTime();
        var stolen = com.evandouard.hxh.hatsu.Characters.stealTechnique(thief, victim, now);
        helper.assertTrue(stolen != null, "une technique de Gon est volée");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.techniqueIds(td).contains(stolen.id()), "elle entre dans la liste du voleur");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.castRefusal(vd, stolen, now) != null
                && com.evandouard.hxh.hatsu.Characters.isStolenFrom(vd, stolen, now), "la victime ne peut plus la lancer");
        // un seul vol à la fois
        var second = com.evandouard.hxh.hatsu.Characters.stealTechnique(thief, victim, now);
        helper.assertTrue(second != null && second != stolen, "second vol : autre technique");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Hatsu.techniqueIds(td).contains(stolen.id()), "le premier vol est remplacé");
        // fin du vol
        long later = now + 20L * (com.evandouard.hxh.hatsu.Characters.STEAL_SECONDS + 1);
        helper.assertTrue(!com.evandouard.hxh.hatsu.Characters.isStolenFrom(vd, second, later), "le blocage prend fin");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bungeeGumCanBeHeldThenHurled(GameTestHelper helper) {
        var hisoka = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        hisoka.setNoAi(true);
        hisoka.setYRot(0f); hisoka.setXRot(0f); hisoka.setYHeadRot(0f);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 5);
        victim.setNoAi(true);
        com.evandouard.hxh.hatsu.LingeringNen.attachGum(hisoka, victim, 200);
        for (int i = 0; i < com.evandouard.hxh.control.ChainGrip.CARRY_MIN_TICKS + 1; i++)
            com.evandouard.hxh.hatsu.LingeringNen.carryOrThrowFor(hisoka, true);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.gumTarget(hisoka) == victim, "le lien tient pendant le port");
        com.evandouard.hxh.hatsu.LingeringNen.carryOrThrowFor(hisoka, false);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.gumTarget(hisoka) == null, "le lien tombe au lancer");
        helper.assertTrue(victim.getDeltaMovement().z > 1.0, "projetée vers l'avant : " + victim.getDeltaMovement());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bungeeGumPlayerBreaksFreeByMashing(GameTestHelper helper) {
        var hisoka = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.hatsu.LingeringNen.attachGum(hisoka, player, 200);
        int needed = com.evandouard.hxh.control.ChainGrip.pressesNeeded(hisoka, player);
        for (int i = 0; i < needed - 1; i++) com.evandouard.hxh.hatsu.LingeringNen.gumStruggle(player);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.gumTarget(hisoka) == player, "pas libre avant la dernière pression");
        com.evandouard.hxh.hatsu.LingeringNen.gumStruggle(player);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.gumTarget(hisoka) == null, "libre après les pressions");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void doctorBlytheHealsAnotherPlayer(GameTestHelper helper) {
        var pitou = helper.makeMockServerPlayerInLevel();
        var patient = helper.makeMockServerPlayerInLevel();
        var a = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 1.5));
        var b = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 4.5));
        pitou.moveTo(a.x, a.y, a.z, 0f, 0f);
        patient.moveTo(b.x, b.y, b.z);
        patient.setHealth(4f);
        var pd = com.evandouard.hxh.stats.HunterStats.get(pitou);
        pd.setNenUnlocked(true);
        pd.setAuraMax(1000);
        pd.setAura(1000);
        float before = patient.getHealth();
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.PITOU_DOCTOR_BLYTHE.perform(pitou, 1f), "poupée lancée");
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(patient.getHealth() > before, "l'autre joueur est soigné : " + before + " -> " + patient.getHealth()
                    + " (pitou " + pitou.getHealth() + ")");
            com.evandouard.hxh.hatsu.LingeringNen.releaseDoll(pitou);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void controlNeedleWorksAgainAfterTheVictimFreedItself(GameTestHelper helper) {
        var illumi = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(illumi, player), "première prise de contrôle");
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.isControlled(player), "contrôlé");
        com.evandouard.hxh.control.PlayerControl.release(player, false);
        helper.assertTrue(!com.evandouard.hxh.control.PlayerControl.isControlled(player), "libéré");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(illumi, player), "seconde prise de contrôle acceptée");
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.isControlled(player), "de nouveau contrôlé après libération");
        com.evandouard.hxh.control.PlayerControl.release(player, false);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void controlledPlayersBodyIsNeverAfraid(GameTestHelper helper) {
        var strong = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var sd = com.evandouard.hxh.stats.HunterStats.get(strong);
        for (var st : com.evandouard.hxh.data.Stat.values()) sd.setLevel(st, com.evandouard.hxh.data.Stat.MAX_LEVEL);
        sd.setNenUnlocked(true);
        sd.setMode(com.evandouard.hxh.data.NenMode.REN);
        var body = com.evandouard.hxh.registry.ModEntities.PLAYER_DOUBLE.get().create(helper.getLevel());
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1, 1.5));
        body.moveTo(at.x, at.y, at.z);
        helper.getLevel().addFreshEntity(body);
        helper.assertTrue(!com.evandouard.hxh.combat.Combat.applyFearIfThreatened(body), "le corps d'un joueur contrôlé n'a pas peur");
        helper.assertTrue(!body.hasEffect(com.evandouard.hxh.effect.ModEffects.FEAR), "aucun effet de peur");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "isolated_leorio_charged")
    public static void leorioChargedPunchChargesThenStrikesOnRelease(GameTestHelper helper) {
        var leorio = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, 1, 1, 1);
        leorio.setNoAi(true);
        leorio.setYRot(0f); leorio.setXRot(0f); leorio.setYHeadRot(0f);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.VILLAGER, 1, 1, 5);
        victim.setNoAi(true);
        float before = victim.getHealth();
        com.evandouard.hxh.hatsu.Techniques.LEORIO_CHARGED_PUNCH.perform(leorio, 1f);
        helper.assertTrue(com.evandouard.hxh.hatsu.HeldStrike.isHolding(leorio), "le coup se charge");
        helper.assertTrue(victim.getHealth() == before, "rien ne part tant que la touche est tenue");
        helper.runAfterDelay(10, () -> {
            com.evandouard.hxh.hatsu.HeldStrike.release(leorio);
            helper.assertTrue(!com.evandouard.hxh.hatsu.HeldStrike.isHolding(leorio), "relâché");
            helper.assertTrue(victim.getHealth() < before, "le coup part au relâchement");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void controlledEntityJoinsTheMastersTeam(GameTestHelper helper) {
        var master = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        com.evandouard.hxh.stats.HunterStats.get(master).setKit("hisoka"); // Brigade Fantôme
        var comrade = helper.spawn(net.minecraft.world.entity.EntityType.SKELETON, 2, 1, 1);
        com.evandouard.hxh.stats.HunterStats.get(comrade).setKit("chrollo"); // Brigade Fantôme aussi
        var stranger = helper.spawn(net.minecraft.world.entity.EntityType.SPIDER, 3, 1, 1);
        var puppet = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 1);
        helper.assertTrue(!com.evandouard.hxh.org.Organizations.memberships(puppet).contains("ryodan"), "libre : pas dans la Brigade");
        helper.assertTrue(com.evandouard.hxh.control.ControlNeedles.plant(master, puppet), "contrôle");
        helper.assertTrue(com.evandouard.hxh.org.Organizations.memberships(puppet).contains("ryodan"),
                "le contrôlé a les organisations de son maître");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.forbiddenTarget(puppet, comrade), "il n'attaque pas la Brigade");
        helper.assertTrue(com.evandouard.hxh.hatsu.Specials.forbiddenTarget(puppet, master), "ni son maître");
        helper.assertTrue(!com.evandouard.hxh.hatsu.Specials.forbiddenTarget(puppet, stranger), "mais bien un inconnu");
        helper.assertTrue(com.evandouard.hxh.hatsu.Kinds.isAlly(master, puppet) && com.evandouard.hxh.hatsu.Kinds.isAlly(puppet, master),
                "alliés pour les techniques");
        com.evandouard.hxh.control.ControlNeedles.release((net.minecraft.server.level.ServerLevel) helper.getLevel(), puppet.getUUID());
        helper.assertTrue(!com.evandouard.hxh.org.Organizations.memberships(puppet).contains("ryodan"), "libéré : plus dans la Brigade");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainGripHoldsBreaksAndJailsInZetsu(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var victim = helper.makeMockServerPlayerInLevel();
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 4.5));
        victim.moveTo(at.x, at.y, at.z);
        // plus de condition sur l'aura ou la vie : toute prise est d'abord normale, la prison vient si la cible ne se libère pas
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "la chaîne attrape une cible sans Nen");
        helper.assertTrue(!com.evandouard.hxh.control.ChainGrip.holding(kurapika).jail, "d'abord une prise normale");
        com.evandouard.hxh.control.ChainGrip.end(kurapika);
        var nd = com.evandouard.hxh.stats.HunterStats.get(victim);
        nd.setNenUnlocked(true);
        nd.setAuraMax(100);
        nd.setAura(100);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "la chaîne attrape la cible en face");
        helper.assertTrue(victim.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "lenteur");
        var g = com.evandouard.hxh.control.ChainGrip.holding(kurapika);
        helper.assertTrue(g != null && !g.jail, "prise normale");
        for (int i = 0; i < g.needed - 1; i++) com.evandouard.hxh.control.ChainGrip.struggle(victim);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) != null, "pas libre avant la dernière pression");
        com.evandouard.hxh.control.ChainGrip.struggle(victim);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) == null, "libre après les pressions");
        helper.assertTrue(!victim.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "la lenteur est nettoyée");
        // pas libérée à temps : prison, Zetsu et chaîne incassable (même avec une aura presque vide : plus aucune condition dessus)
        var vd = com.evandouard.hxh.stats.HunterStats.get(victim);
        vd.setNenUnlocked(true);
        vd.setAuraMax(100);
        vd.setAura(5);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "seconde prise");
        helper.assertTrue(!com.evandouard.hxh.control.ChainGrip.holding(kurapika).jail, "d'abord normale, quelle que soit l'aura");
        com.evandouard.hxh.control.ChainGrip.enterJail(kurapika, victim, com.evandouard.hxh.control.ChainGrip.holding(kurapika));
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika).jail, "prison");
        helper.assertTrue(vd.mode() == com.evandouard.hxh.data.NenMode.ZETSU, "la cible passe en Zetsu");
        helper.assertTrue("message.hxh.jailed_zetsu".equals(com.evandouard.hxh.nen.NenModes.trySetMode(victim, com.evandouard.hxh.data.NenMode.REN)),
                "prisonnière, la cible ne peut pas quitter le Zetsu");
        helper.assertTrue(vd.mode() == com.evandouard.hxh.data.NenMode.ZETSU, "toujours en Zetsu");
        for (int i = 0; i < 100; i++) com.evandouard.hxh.control.ChainGrip.struggle(victim);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) != null, "la prison ne se brise pas en martelant");
        com.evandouard.hxh.control.ChainGrip.end(kurapika);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) == null, "Kurapika la relâche");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainGripJailsLowHpTogglesAndSilencesTheCaptive(GameTestHelper helper) {
        Zombie kurapika = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        kurapika.setYRot(0f); kurapika.setXRot(0f); kurapika.setYHeadRot(0f);
        var victim = helper.makeMockServerPlayerInLevel();
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 4.5));
        victim.moveTo(at.x, at.y, at.z);
        var vd = com.evandouard.hxh.stats.HunterStats.get(victim);
        vd.setNenUnlocked(true);
        vd.setAuraMax(100);
        vd.setAura(100);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "prise");
        helper.assertTrue(!com.evandouard.hxh.control.ChainGrip.holding(kurapika).jail, "PV pleins, aura pleine : prise normale");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holdingTarget(victim) != null, "cible enchaînée (ses capacités sont refusées)");
        // relancer sur la même cible la retire
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "relance");
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holding(kurapika) == null, "relancer sur la cible retire la chaîne");
        // la prison : Zetsu forcé, et aucune aura générée par la cible
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.grab(kurapika, 1f), "nouvelle prise");
        vd.setAura(10);
        com.evandouard.hxh.control.ChainGrip.enterJail(kurapika, victim, com.evandouard.hxh.control.ChainGrip.holding(kurapika));
        helper.assertTrue(vd.mode() == com.evandouard.hxh.data.NenMode.ZETSU, "Zetsu forcé");
        for (int i = 0; i < 40; i++) com.evandouard.hxh.nen.NenModes.tick(victim);
        helper.assertTrue(vd.aura() <= 10f, "en Zetsu forcé, aucune aura générée : " + vd.aura());
        com.evandouard.hxh.control.ChainGrip.end(kurapika);
        helper.assertTrue(com.evandouard.hxh.control.ChainGrip.holdingTarget(victim) == null, "relâchée");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pitouPounceNeedsTheGroundAndSneakDashes(GameTestHelper helper) {
        for (var q : net.minecraft.core.BlockPos.betweenClosed(new net.minecraft.core.BlockPos(-1, 1, -1), new net.minecraft.core.BlockPos(9, 7, 16)))
            if (helper.getBlockState(q).is(net.minecraft.world.level.block.Blocks.BARRIER))
                helper.getLevel().setBlock(helper.absolutePos(q), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        Zombie pitou = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 2, 2, 2);
        pitou.setNoGravity(true);
        pitou.setOnGround(false);
        helper.assertTrue("message.hxh.needs_ground".equals(com.evandouard.hxh.hatsu.Characters.PITOU_POUNCE.entityRefusal(pitou)), "pas de bond en l'air");
        pitou.setOnGround(true);
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.PITOU_POUNCE.entityRefusal(pitou) == null, "bond permis au sol");
        pitou.setYRot(0f); pitou.setYHeadRot(0f);
        pitou.setShiftKeyDown(true);
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.PITOU_POUNCE.perform(pitou, 1f), "la ruée part");
        double z0 = pitou.getZ(), y0 = pitou.getY();
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(pitou.getZ() - z0 > 0.5 || pitou.getDeltaMovement().z > 0.5, "la ruée file droit devant : dz=" + (pitou.getZ() - z0)
                    + " dm=" + pitou.getDeltaMovement() + " sneak=" + pitou.isShiftKeyDown());
            helper.assertTrue(Math.abs(pitou.getY() - y0) < 1.5, "à hauteur constante");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void jajankenOrbsClashAndTheUltimateBeatsTheClassic(GameTestHelper helper) {
        Zombie gon = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        Zombie rival = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 8, 1, 8);
        var orbEpic = com.evandouard.hxh.hatsu.NenProjectile.launch(gon, com.evandouard.hxh.hatsu.NenProjectile.ORB, 60f, 4f, 0xFFFFFFFF);
        orbEpic.setEpic(true);
        var orbClassic = com.evandouard.hxh.hatsu.NenProjectile.launch(rival, com.evandouard.hxh.hatsu.NenProjectile.ORB, 30f, 2f, 0xFFFF8800);
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 12, 4.5));
        orbEpic.setPos(at.x, at.y, at.z);
        orbClassic.setPos(at.x + 0.5, at.y, at.z);
        orbEpic.setDeltaMovement(0, 0, 0);
        orbClassic.setDeltaMovement(0, 0, 0);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(orbClassic.isRemoved(), "la Pierre classique est écrasée par l'ultime");
            helper.assertTrue(!orbEpic.isRemoved(), "l'ultime continue sa route");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void twoEqualJajankenOrbsAnnihilateEachOther(GameTestHelper helper) {
        Zombie gon = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        Zombie rival = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 8, 1, 8);
        var a = com.evandouard.hxh.hatsu.NenProjectile.launch(gon, com.evandouard.hxh.hatsu.NenProjectile.ORB, 30f, 2f, 0xFFFF8800);
        var b = com.evandouard.hxh.hatsu.NenProjectile.launch(rival, com.evandouard.hxh.hatsu.NenProjectile.ORB, 27f, 2f, 0xFFFF8800);
        var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 12, 4.5));
        a.setPos(at.x, at.y, at.z);
        b.setPos(at.x + 0.5, at.y, at.z);
        a.setDeltaMovement(0, 0, 0);
        b.setDeltaMovement(0, 0, 0);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(a.isRemoved() && b.isRemoved(), "deux forces proches : les deux boules s'annulent");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void ultimateJajankenChargesTwiceAsLong(GameTestHelper helper) {
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.GON_PAPER_EPIC instanceof com.evandouard.hxh.hatsu.Techniques.ChargedOrb o
                && o.cooldownTicks() > 0, "technique ultime présente");
        float half = com.evandouard.hxh.hatsu.NenCharge.chargeFactorEpic(80, 160), full = com.evandouard.hxh.hatsu.NenCharge.chargeFactorEpic(160, 160);
        helper.assertTrue(Math.abs(half - 1.5f) < 1e-3, "à 50 % : l'ancien maximum (x1,5)");
        helper.assertTrue(Math.abs(full - 3f) < 1e-3, "à 100 % : le double (x3)");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void cheadleQuarantineBuildsRealBlocksAndRestoresThem(GameTestHelper helper) {
        Zombie cheadle = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 4, 2, 4);
        Zombie target = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 6, 2, 4);
        var level = helper.getLevel();
        var floor = cheadle.blockPosition().below(2); // un bloc de pierre sous le futur sol du cube
        level.setBlock(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.cheadleQuarantine(cheadle, target, 1f), "quarantaine ouverte");
        int n = com.evandouard.hxh.control.Quarantine.blockCount(cheadle);
        helper.assertTrue(n > 150, "des centaines de blocs de Nen posés : " + n);
        var barrier = com.evandouard.hxh.registry.ModBlocks.NEN_BARRIER.get();
        int walls = 0;
        var c = cheadle.blockPosition();
        for (int dy = -1; dy <= com.evandouard.hxh.control.Quarantine.HEIGHT; dy += com.evandouard.hxh.control.Quarantine.HEIGHT + 1)
            if (level.getBlockState(new net.minecraft.core.BlockPos(c.getX() + 1, c.getY() + dy, c.getZ())).is(barrier)) walls++;
        helper.assertTrue(walls == 2, "sol et plafond en blocs de Nen");
        com.evandouard.hxh.hatsu.FicheTechniques.CHEADLE_QUARANTINE.end(cheadle);
        helper.assertTrue(!com.evandouard.hxh.control.Quarantine.isOpen(cheadle), "fermée");
        helper.assertTrue(level.getBlockState(floor).is(net.minecraft.world.level.block.Blocks.STONE) || !level.getBlockState(floor).is(barrier),
                "le décor d'origine est revenu (plus de bloc de Nen)");
        int left = 0;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -3; dy <= 7; dy++)
            if (level.getBlockState(c.offset(dx, dy, dz)).is(barrier)) left++;
        helper.assertTrue(left == 0, "plus aucun bloc de Nen après la fermeture : " + left);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fastMobWalksSlowlyOutOfCombat(GameTestHelper helper) {
        var mob = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var d = com.evandouard.hxh.stats.HunterStats.get(mob);
        d.setLevel(com.evandouard.hxh.data.Stat.SPEED, 100);
        com.evandouard.hxh.stats.HunterStats.applyAttributes(mob);
        double calm = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        var target = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 4, 1, 4);
        mob.setTarget(target);
        com.evandouard.hxh.stats.HunterStats.applyAttributes(mob);
        double fight = mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        helper.assertTrue(fight > calm * 1.5, "en combat le mob est bien plus rapide : " + calm + " → " + fight);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void bungeeGumPullsTwoMobsTogetherOrToAPoint(GameTestHelper helper) {
        var hisoka = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var a = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 1, 1, 5);
        var b = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 7, 1, 5);
        a.setNoAi(true);
        b.setNoAi(true);
        com.evandouard.hxh.hatsu.LingeringNen.attachGum(hisoka, a, 200);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.snapGumTogether(hisoka, b, 1f), "les deux mobs se rapprochent");
        helper.assertTrue(a.getDeltaMovement().x > 0.2 && b.getDeltaMovement().x < -0.2, "chacun est tiré vers l'autre");
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.gumTarget(hisoka) == null, "le lien est consommé");
        com.evandouard.hxh.hatsu.LingeringNen.attachGum(hisoka, a, 200);
        a.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        helper.assertTrue(com.evandouard.hxh.hatsu.LingeringNen.snapGumTo(hisoka, a.position().add(6, 0, 0), 1f), "attirée vers un point");
        helper.assertTrue(a.getDeltaMovement().x > 0.2, "poussée vers le point visé");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chainThrowAlternatesWhipAreaAndStraightSingleTarget(GameTestHelper helper) {
        var kura = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 5, 1, 1);
        var onLine = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 5, 1, 5);
        var behind = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 5, 1, 8);
        var side = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 8, 1, 4);
        onLine.setNoAi(true);
        behind.setNoAi(true);
        side.setNoAi(true);
        kura.setNoAi(true); // sinon il se tourne ou marche pendant l'attente entre les deux tirs
        kura.setYRot(0f); // vers le sud (+z)
        kura.setXRot(0f);
        kura.setYHeadRot(0f);
        var tech = com.evandouard.hxh.hatsu.Characters.KURAPIKA_CHAIN_THROW;
        float a = onLine.getHealth(), b = behind.getHealth(), c = side.getHealth();
        helper.assertTrue(tech.perform(kura, 1f), "fouet lancé");
        helper.assertTrue(onLine.getHealth() < a && side.getHealth() < c && behind.getHealth() < b, "le fouet balaie tout l'arc devant");
        float whipLoss = a - onLine.getHealth();
        onLine.setHealth(a); behind.setHealth(b); side.setHealth(c);
        // le second tir attend la fin de l'invulnérabilité des porcs touchés par le fouet
        var posLine = onLine.position();
        var posBehind = behind.position();
        helper.runAfterDelay(30, () -> {
            // le fouet les a repoussés : on les remet sur la ligne, immobiles
            onLine.setPos(posLine);
            behind.setPos(posBehind);
            onLine.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            behind.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            helper.assertTrue(tech.perform(kura, 1f), "tir droit lancé");
            helper.assertTrue(onLine.getHealth() < a, "le tir droit touche le premier sur la ligne");
            helper.assertTrue(behind.getHealth() == b, "le tir droit ne traverse pas : celui de derrière est épargné");
            helper.assertTrue(a - onLine.getHealth() > whipLoss, "le tir droit fait plus mal que le fouet : " + (a - onLine.getHealth()) + " contre " + whipLoss);
            helper.assertTrue(side.getHealth() == c, "le tir droit ne touche pas ce qui est sur le côté");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void mobMasterWearsControlledBodyDown(GameTestHelper helper) {
        var mob = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.slowKillDamage(mob) > 0, "un mob maître use le corps");
        helper.assertTrue(com.evandouard.hxh.control.PlayerControl.slowKillDamage(player) == 0, "un joueur maître ne tue pas");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void hisokaThrillBonusIsNotedForPinkNumber(GameTestHelper helper) {
        var hisoka = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var big = helper.spawn(net.minecraft.world.entity.EntityType.RAVAGER, 3, 1, 3);
        float out = com.evandouard.hxh.hatsu.Passives.HISOKA_THRILL.modifyOutgoingMelee(hisoka, big, 10f);
        helper.assertTrue(Math.abs(out - 13f) < 0.01f, "+30 % contre un gros adversaire : " + out);
        float noted = com.evandouard.hxh.combat.DamageNumbers.takePassive(big);
        helper.assertTrue(Math.abs(noted - 3f) < 0.01f, "3 points de passif notés pour le chiffre rose : " + noted);
        helper.assertTrue(com.evandouard.hxh.combat.DamageNumbers.takePassive(big) == 0f, "la part notée est consommée");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void holyChainHealsTheAllyInFront(GameTestHelper helper) {
        var kura = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var ally = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 1, 1, 4);
        ally.setNoAi(true);
        kura.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ally.getEyePosition());
        ally.setHealth(2f);
        kura.setHealth(5f);
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.KURAPIKA_HOLY_CHAIN.perform(kura, 1f), "chaîne lancée");
        helper.assertTrue(ally.getHealth() >= 9.9f, "l'allié en face est soigné : " + ally.getHealth());
        helper.assertTrue(kura.getHealth() == 5f, "Kurapika ne se soigne pas quand quelqu'un est en face");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void neteroHandsStrikeWithTheStatueAndHoldTheTarget(GameTestHelper helper) {
        var netero = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        var victim = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 1, 1, 4);
        victim.setNoAi(true);
        netero.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, victim.getEyePosition());
        float before = victim.getHealth();
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.NETERO_FIRST_HAND.perform(netero, 1f), "première main lancée");
        helper.assertTrue(victim.getHealth() == before, "le coup attend le geste de la statue");
        com.evandouard.hxh.hatsu.NenTasks.flushForTests();
        helper.assertTrue(victim.getHealth() < before, "le coup tombe avec la main");
        helper.assertTrue(com.evandouard.hxh.hatsu.FicheTechniques.NINETY_NINTH_HOLD == 50, "la 99e main tient 2,5 s");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void leorioChargedPunchSlamsDownAndShocksNeighbours(GameTestHelper helper) {
        Zombie leorio = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 1);
        Zombie victim = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, 1, 1, 5);
        // un autre type de mob : les zombies sont alliés entre eux, donc épargnés par l'onde de choc
        var bystander = helper.spawn(net.minecraft.world.entity.EntityType.PIG, 2, 1, 5);
        float before = victim.getHealth(), bystanderBefore = bystander.getHealth();
        helper.assertTrue(com.evandouard.hxh.hatsu.Techniques.slam(leorio, victim, 1f), "coup donné");
        helper.assertTrue(victim.getHealth() < before - 10f, "gros dégâts");
        helper.assertTrue(victim.getDeltaMovement().y < -1.0, "plaquée vers le bas");
        helper.assertTrue(bystander.getHealth() < bystanderBefore && bystander.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                "l'onde de choc blesse et ralentit les voisins");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fearDoesNotSpreadThroughCreeperCloud(GameTestHelper helper) {
        var cloud = new net.minecraft.world.entity.AreaEffectCloud(helper.getLevel(), 1, 1, 1);
        cloud.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.evandouard.hxh.effect.ModEffects.FEAR, 100));
        cloud.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100));
        com.evandouard.hxh.stats.HunterEvents.stripFear(cloud);
        var tag = new net.minecraft.nbt.CompoundTag();
        cloud.saveWithoutId(tag);
        var effects = tag.getCompound("potion_contents").getList("custom_effects", 10);
        helper.assertTrue(effects.size() == 1 && effects.getCompound(0).getString("id").equals("minecraft:poison"),
                "le nuage garde le poison mais plus la Peur : " + effects);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kurapikaGetsHisChainsKit(GameTestHelper helper) {
        CharacterEntity kurapika = helper.spawn(ModEntities.KURAPIKA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            HunterData data = HunterStats.get(kurapika);
            helper.assertTrue(kurapika.isPrepared(), "Mob d'exemple appliqué");
            helper.assertTrue("kurapika".equals(data.kit()), "Kit de Kurapika (" + data.kit() + ")");
            helper.assertTrue(!(kurapika instanceof Enemy), "Neutre");
            helper.assertTrue(kurapika.isAlliedTo(helper.spawn(ModEntities.GON.get(), 3, 1, 1)), "Allié de Gon");
            helper.assertTrue(kurapika.getBbHeight() > 1.7f, "Plus grand que Gon et Killua");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kurapikaWithoutTabardIsTheSameCharacter(GameTestHelper helper) {
        CharacterEntity k = helper.spawn(ModEntities.KURAPIKA_SANS_TUNIQUE.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("kurapika".equals(HunterStats.get(k).kit()), "Même kit que Kurapika");
            helper.assertTrue("kurapika_sans_tunique".equals(k.modelId()), "Modèle sans tunique");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void leorioGetsHisKitAndIsTall(GameTestHelper helper) {
        CharacterEntity leorio = helper.spawn(ModEntities.LEORIO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("leorio".equals(HunterStats.get(leorio).kit()), "Kit de Leorio");
            helper.assertTrue(leorio.getBbHeight() > 1.9f, "Grand (" + leorio.getBbHeight() + ")");
            helper.assertTrue(!(leorio instanceof Enemy), "Neutre");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void hisokaGetsHisKitAndStaysNeutral(GameTestHelper helper) {
        CharacterEntity hisoka = helper.spawn(ModEntities.HISOKA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("hisoka".equals(HunterStats.get(hisoka).kit()), "Kit d'Hisoka");
            helper.assertTrue(!(hisoka instanceof Enemy) && hisoka.getTarget() == null, "Neutre pour l'instant");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void neteroIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.NETERO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("netero".equals(HunterStats.get(c).kit()), "Kit de Isaac Netero (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.6f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void meruemIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.MERUEM.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("meruem".equals(HunterStats.get(c).kit()), "Kit de Meruem (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.0f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void neferpitouIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.NEFERPITOU.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("neferpitou".equals(HunterStats.get(c).kit()), "Kit de Neferpitou (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.8f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void shaiapoufIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SHAIAPOUF.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("shaiapouf".equals(HunterStats.get(c).kit()), "Kit de Shaiapouf (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.95f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void youpiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.YOUPI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("youpi".equals(HunterStats.get(c).kit()), "Kit de Menthuthuyoupi (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.4f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chrolloIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.CHROLLO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("chrollo".equals(HunterStats.get(c).kit()), "Kit de Chrollo Lucilfer (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.9f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void uvoginIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.UVOGIN.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("uvogin".equals(HunterStats.get(c).kit()), "Kit de Uvogin (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.3f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void illumiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.ILLUMI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("illumi".equals(HunterStats.get(c).kit()), "Kit de Illumi Zoldyck (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.95f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void zenoIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.ZENO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("zeno".equals(HunterStats.get(c).kit()), "Kit de Zeno Zoldyck (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.6f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void biscuitIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.BISCUIT.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("biscuit".equals(HunterStats.get(c).kit()), "Kit de Biscuit Krueger (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.4f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void feitanIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.FEITAN.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("feitan".equals(HunterStats.get(c).kit()), "Kit de Feitan Portor (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.55f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void nobunagaIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.NOBUNAGA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("nobunaga".equals(HunterStats.get(c).kit()), "Kit de Nobunaga Hazama (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void machiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.MACHI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("machi".equals(HunterStats.get(c).kit()), "Kit de Machi Komacine (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.75f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void silvaIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SILVA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("silva".equals(HunterStats.get(c).kit()), "Kit de Silva Zoldyck (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.1f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.KITE.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("kite".equals(HunterStats.get(c).kit()), "Kit de Kite (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteHasTenCrazySlotWeapons(GameTestHelper helper) {
        var w = com.evandouard.hxh.hatsu.KiteSlots.WEAPONS;
        helper.assertTrue(w.size() == 10, "10 armes (" + w.size() + ")");
        for (int i = 0; i < w.size(); i++) helper.assertTrue(w.get(i).number() == i + 1, "Numéros 1 à 10 dans l'ordre");
        helper.assertTrue(w.stream().filter(x -> x.desperate()).count() == 1, "Un seul numéro mystère");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteCrazySlotArmsAndLocksUntilUsed(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var slots = com.evandouard.hxh.hatsu.Characters.KITE_CRAZY_SLOTS;
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "Pas d'arme au départ");
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 7); // fin du tirage animé ; le bouclier est inoffensif pour les tests voisins
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.armed(player), "Une arme est en main");
        int first = com.evandouard.hxh.hatsu.KiteSlots.weapon(player);
        helper.assertTrue(first == 7, "Numéro d'arme valide (" + first + ")");
        helper.assertTrue(!slots.perform(player, 1f), "On ne relance pas la roulette avec une arme");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.weapon(player) == first, "L'arme n'a pas changé");
        helper.assertTrue("message.hxh.kite_has_weapon".equals(slots.entityRefusal(player)), "Refus explicite");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.fire(player), "On se sert de l'arme");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "L'arme est consommée");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.fire(player), "Rien à tirer sans arme");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteMysteryNumberNeverInTheNormalRoll(GameTestHelper helper) {
        var kite = helper.spawn(ModEntities.KITE.get(), 1, 1, 1);
        kite.setHealth(1f);
        for (int i = 0; i < 300; i++) helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.WEAPONS.get(com.evandouard.hxh.hatsu.KiteSlots.roll(kite)).desperate(),
                "Même à l'agonie, le tirage normal ne donne jamais le numéro mystère");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteSurvivesAFatalBlowOnlyOnce(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        com.evandouard.hxh.stats.HunterStats.get(player).setKit("kite");
        player.setHealth(1f);
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.surviveFatal(player), "Coup fatal : Kite survit");
        helper.assertTrue(player.getHealth() > 0f, "Il lui reste un fil de vie");
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE), "Courte protection");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.weapon(player) == com.evandouard.hxh.hatsu.KiteSlots.mysteryIndex(), "L'arme mystère est en main");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.surviveFatal(player), "Pas deux fois de suite (délai de 5 minutes)");
        var other = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.surviveFatal(other), "Les autres personnages ne survivent pas");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void kiteRouletteSpinsThenRevealsTheWeapon(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(com.evandouard.hxh.hatsu.Characters.KITE_CRAZY_SLOTS.perform(player, 1f), "Le clown lance la roulette");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.spinning(player), "Tirage en cours");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "L'arme n'est pas encore là");
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.locked(player), "Verrouillé pendant le tirage");
        helper.assertTrue("message.hxh.kite_spinning".equals(com.evandouard.hxh.hatsu.Characters.KITE_CRAZY_SLOTS.entityRefusal(player)), "Pas de relance pendant le tirage");
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.fire(player), "Un coup pendant le tirage n'invente pas d'arme");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kiteWeaponIsTheOnlyTechniqueAndCastsWithoutTarget(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var data = com.evandouard.hxh.stats.HunterStats.get(player);
        data.setNenType(com.evandouard.hxh.data.NenType.CONJURER);
        com.evandouard.hxh.nen.NenModes.unlock(player);
        data.setNenRevealed(true);
        data.setNenLevel(100);
        data.setKit("kite");
        data.setAura(data.auraMax());
        com.evandouard.hxh.hatsu.KiteSlots.arm(player, 7); // le bouclier : inoffensif pour les tests voisins
        var ids = com.evandouard.hxh.hatsu.Hatsu.techniqueIds(data);
        helper.assertTrue(ids.equals(java.util.List.of("kite_slot_shield")), "L'arme est la seule technique du menu : " + ids);
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.selectedTechnique(data).id().equals("kite_slot_shield"), "Et elle est sélectionnée");
        com.evandouard.hxh.combat.Combat.startStrike(player);
        helper.assertTrue(com.evandouard.hxh.hatsu.KiteSlots.armed(player), "Un coup de base ne tire pas l'arme");
        String refusal = com.evandouard.hxh.hatsu.Hatsu.cast(player); // aucune cible devant : ça doit partir quand même
        helper.assertTrue(refusal == null || "message.hxh.hatsu_missed".equals(refusal), "La touche de technique la lance sans cible : " + refusal); // « raté » = tir dans le vide, silencieux
        helper.assertTrue(!com.evandouard.hxh.hatsu.KiteSlots.armed(player), "Arme consommée");
        helper.assertTrue(data.kitValue(com.evandouard.hxh.hatsu.KiteSlots.KEY) == 0f, "Plus d'arme au menu");
        helper.assertTrue(com.evandouard.hxh.hatsu.Hatsu.techniqueIds(data).contains("kite_crazy_slots"), "Crazy Slots est de retour");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void kallutoIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.KALLUTO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("kalluto".equals(HunterStats.get(c).kit()), "Kit de Kalluto Zoldyck (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.35f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void shalnarkIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SHALNARK.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("shalnark".equals(HunterStats.get(c).kit()), "Kit de Shalnark (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.75f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void pakunodaIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.PAKUNODA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("pakunoda".equals(HunterStats.get(c).kit()), "Kit de Pakunoda (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void gingIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.GING.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("ging".equals(HunterStats.get(c).kit()), "Kit de Ging Freecss (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.8f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void phinksIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.PHINKS.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("phinks".equals(HunterStats.get(c).kit()), "Kit de Phinks Magcub (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void knuckleIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.KNUCKLE.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("knuckle".equals(HunterStats.get(c).kit()), "Kit de Knuckle Bine (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.9f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void wingIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.WING.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("wing".equals(HunterStats.get(c).kit()), "Kit de Wing (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.8f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void zushiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.ZUSHI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("zushi".equals(HunterStats.get(c).kit()), "Kit de Zushi (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.3f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void menchiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.MENCHI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("menchi".equals(HunterStats.get(c).kit()), "Kit de Menchi (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.7f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void cheadleIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.CHEADLE.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cheadle".equals(HunterStats.get(c).kit()), "Kit de Cheadle Yorkshire (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.7f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void palmIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.PALM.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("palm".equals(HunterStats.get(c).kit()), "Kit de Palm Siberia (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.7f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void morelIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.MOREL.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("morel".equals(HunterStats.get(c).kit()), "Kit de Morel Mackernasey (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.1f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void neonIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.NEON.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("neon".equals(HunterStats.get(c).kit()), "Kit de Neon Nostrad (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.6f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void paristonIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.PARISTON.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("pariston".equals(HunterStats.get(c).kit()), "Kit de Pariston Hill (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.8f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void knovIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.KNOV.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("knov".equals(HunterStats.get(c).kit()), "Kit de Knov (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void razorIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.RAZOR.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("razor".equals(HunterStats.get(c).kit()), "Kit de Razor (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.3f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void genthruIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.GENTHRU.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("genthru".equals(HunterStats.get(c).kit()), "Kit de Genthru (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.9f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void senritsuIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SENRITSU.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("senritsu".equals(HunterStats.get(c).kit()), "Kit de Senritsu (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.4f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void gotohIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.GOTOH.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_gotoh".equals(HunterStats.get(c).kit()), "Kit de Gotoh (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void satotzIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SATOTZ.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_satotz".equals(HunterStats.get(c).kit()), "Kit de Satotz (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.95f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void canaryIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.CANARY.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_canary".equals(HunterStats.get(c).kit()), "Kit de Canary (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.55f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void allukaIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.ALLUKA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_alluka".equals(HunterStats.get(c).kit()), "Kit de Alluka Zoldyck (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.45f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void hanzoIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.HANZO.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_hanzo".equals(HunterStats.get(c).kit()), "Kit de Hanzo (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.7f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void tonpaIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.TONPA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("cast_tonpa".equals(HunterStats.get(c).kit()), "Kit de Tonpa (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.5f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void shizukuIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.SHIZUKU.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("shizuku".equals(HunterStats.get(c).kit()), "Kit de Shizuku Murasaki (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.65f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void franklinIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.FRANKLIN.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("franklin".equals(HunterStats.get(c).kit()), "Kit de Franklin Bordeau (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.4f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void tsezguerraIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.TSEZGUERRA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("tsezguerra".equals(HunterStats.get(c).kit()), "Kit de Tsezguerra (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void botobaiIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.BOTOBAI.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("botobai".equals(HunterStats.get(c).kit()), "Kit de Botobai Gigante (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 2.1f) < 0.01f, "Taille");
        }));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void bushidoraIsInTheGameWithHisKit(GameTestHelper helper) {
        CharacterEntity c = helper.spawn(ModEntities.BUSHIDORA.get(), 1, 1, 1);
        helper.runAfterDelay(5, () -> helper.succeedWhen(() -> {
            helper.assertTrue("bushidora".equals(HunterStats.get(c).kit()), "Kit de Bushidora Ambitious (" + HunterStats.get(c).kit() + ")");
            helper.assertTrue(!(c instanceof Enemy) && (c.getTarget() == null || c.getLastHurtByMob() != null || !(c.getTarget() instanceof net.minecraft.world.entity.player.Player)), "Neutre");
            helper.assertTrue(Math.abs(c.getBbHeight() / c.getScale() - 1.85f) < 0.01f, "Taille");
        }));
    }

    /** Clic molette (créatif) : tout mob du mod, y compris Mike et les PNJ (Gotoh…), donne un œuf ; celui d'un PNJ garde son identifiant. */
    @GameTest(template = "empty")
    public static void middleClickPickGivesAnEgg(net.minecraft.gametest.framework.GameTestHelper helper) {
        var level = helper.getLevel();
        for (var holder : ModEntities.ENTITIES.getEntries()) {
            String id = holder.getId().getPath();
            if (id.equals("nen_projectile") || id.equals("nen_summon") || id.equals("player_double")) continue; // jamais posés à la main
            var e = holder.get().create(level);
            helper.assertTrue(e != null, "Entité créable : " + id);
            helper.assertTrue(!e.getPickResult().isEmpty(), "Le clic molette donne quelque chose sur : " + id);
        }
        var npc = ModEntities.NPC.get().create(level);
        npc.setNpcId("gotoh");
        var stack = npc.getPickResult();
        helper.assertTrue(stack.is(com.evandouard.hxh.registry.ModItems.NPC_SPAWN_EGG.get()), "Œuf de PNJ");
        var data = stack.get(net.minecraft.core.component.DataComponents.ENTITY_DATA);
        helper.assertTrue(data != null && "gotoh".equals(data.copyTag().getString("npc")), "L'œuf garde l'identifiant du PNJ");
        helper.assertTrue(ModEntities.MIKE.get().create(level).getPickResult().is(com.evandouard.hxh.registry.ModItems.MIKE_SPAWN_EGG.get()), "Œuf de Mike");
        helper.succeed();
    }
}
