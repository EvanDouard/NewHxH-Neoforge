package com.evandouard.hxh.registry;

import com.evandouard.hxh.HxHMod;
import com.evandouard.hxh.npc.NpcEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, HxHMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<NpcEntity>> NPC = ENTITIES.register("npc",
            () -> EntityType.Builder.of(NpcEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("npc"));

    /** Double d'un joueur contrôlé par une capacité de contrôle (peau, équipement et stats du joueur). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.control.PlayerDoubleEntity>> PLAYER_DOUBLE =
            ENTITIES.register("player_double", () -> EntityType.Builder.of(com.evandouard.hxh.control.PlayerDoubleEntity::new,
                    MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).noSave().build("player_double"));

    /** Projectiles de Nen (boule de la Pierre de Gon, lame des Ciseaux…). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.hatsu.NenProjectile>> NEN_PROJECTILE =
            ENTITIES.register("nen_projectile", () -> EntityType.Builder.<com.evandouard.hxh.hatsu.NenProjectile>of(
                            com.evandouard.hxh.hatsu.NenProjectile::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(10).updateInterval(1).noSave().build("nen_projectile"));

    /** Invocations des techniques en modèle GeckoLib (Kannon, Pot-Clean, Terpsichora, Docteur Blythe). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.summon.NenSummonEntity>> NEN_SUMMON =
            ENTITIES.register("nen_summon", () -> EntityType.Builder.<com.evandouard.hxh.summon.NenSummonEntity>of(
                            com.evandouard.hxh.summon.NenSummonEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(10).updateInterval(1).noSave().build("nen_summon"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.arena.ArenaFighterEntity>> ARENA_FIGHTER =
            ENTITIES.register("arena_fighter", () -> EntityType.Builder.of(com.evandouard.hxh.arena.ArenaFighterEntity::new,
                    MobCategory.MONSTER).sized(0.6f, 1.8f).clientTrackingRange(10).build("arena_fighter"));

    /** Candidats humains de l'Examen (Zevil, 288e Examen, tournoi, prisonniers de la Tour). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.exam.ExamCandidate>> EXAM_CANDIDATE =
            ENTITIES.register("exam_candidate", () -> EntityType.Builder.of(com.evandouard.hxh.exam.ExamCandidate::new,
                    MobCategory.MONSTER).sized(0.6f, 1.8f).clientTrackingRange(10).build("exam_candidate"));

    /** Renard-ours : prédateur des forêts (bestiaire). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.FoxbearEntity>> FOXBEAR =
            ENTITIES.register("foxbear", () -> EntityType.Builder.of(com.evandouard.hxh.beast.FoxbearEntity::new,
                    MobCategory.CREATURE).sized(1.8f, 1.9f).clientTrackingRange(10).build("foxbear"));

    /** Mike : chien géant gardien du domaine Zoldyck. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.MikeEntity>> MIKE =
            ENTITIES.register("mike", () -> EntityType.Builder.of(com.evandouard.hxh.beast.MikeEntity::new,
                    MobCategory.CREATURE).sized(0.6f, 0.85f).clientTrackingRange(10).build("mike"));

    /** Great Stamp : cochon géant de la forêt de Biska (bestiaire). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.GreatStampEntity>> GREAT_STAMP =
            ENTITIES.register("great_stamp", () -> EntityType.Builder.of(com.evandouard.hxh.beast.GreatStampEntity::new,
                    MobCategory.CREATURE).sized(1.9f, 1.9f).clientTrackingRange(10).build("great_stamp"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.SpiderEagleEntity>> SPIDER_EAGLE =
            ENTITIES.register("spider_eagle", () -> EntityType.Builder.of(com.evandouard.hxh.beast.SpiderEagleEntity::new,
                    MobCategory.CREATURE).sized(1.2f, 2.0f).clientTrackingRange(10).build("spider_eagle"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.ManFacedApeEntity>> MAN_FACED_APE =
            ENTITIES.register("man_faced_ape", () -> EntityType.Builder.of(com.evandouard.hxh.beast.ManFacedApeEntity::new,
                    MobCategory.MONSTER).sized(0.6f, 1.95f).clientTrackingRange(8).build("man_faced_ape"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.ChimeraAntEntity>> CHIMERA_ANT =
            ENTITIES.register("chimera_ant", () -> EntityType.Builder.of(com.evandouard.hxh.beast.ChimeraAntEntity::new,
                    MobCategory.MONSTER).sized(2.0f, 1.3f).clientTrackingRange(8).build("chimera_ant"));

    /** Personnages du manga en mob (modèle GeckoLib, stats / Nen / Hatsu depuis data/hxh/mob_presets/<id>.json). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> GON = character("gon");
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KILLUA = character("killua");
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KURAPIKA = character("kurapika", 0.6f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> LEORIO = character("leorio", 0.65f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> HISOKA = character("hisoka", 0.65f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> NETERO = character("netero", 0.6f, 1.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> MERUEM = character("meruem", 0.65f, 2.0f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> NEFERPITOU = character("neferpitou", 0.6f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SHAIAPOUF = character("shaiapouf", 0.6f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> YOUPI = character("youpi", 0.9f, 2.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> CHROLLO = character("chrollo", 0.62f, 1.9f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> UVOGIN = character("uvogin", 0.85f, 2.3f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> ILLUMI = character("illumi", 0.62f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> ZENO = character("zeno", 0.6f, 1.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> BISCUIT = character("biscuit", 0.55f, 1.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> FEITAN = character("feitan", 0.55f, 1.55f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> NOBUNAGA = character("nobunaga", 0.6f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> MACHI = character("machi", 0.55f, 1.75f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SILVA = character("silva", 0.75f, 2.1f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KITE = character("kite", 0.6f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KALLUTO = character("kalluto", 0.5f, 1.35f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SHALNARK = character("shalnark", 0.55f, 1.75f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> PAKUNODA = character("pakunoda", 0.55f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> GING = character("ging", 0.6f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> PHINKS = character("phinks", 0.6f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KNUCKLE = character("knuckle", 0.65f, 1.9f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> WING = character("wing", 0.55f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> ZUSHI = character("zushi", 0.5f, 1.3f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> MENCHI = character("menchi", 0.55f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> CHEADLE = character("cheadle", 0.55f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> PALM = character("palm", 0.55f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> MOREL = character("morel", 0.75f, 2.1f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> NEON = character("neon", 0.5f, 1.6f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> PARISTON = character("pariston", 0.55f, 1.8f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KNOV = character("knov", 0.55f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> RAZOR = character("razor", 0.85f, 2.3f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> GENTHRU = character("genthru", 0.6f, 1.9f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SENRITSU = character("senritsu", 0.55f, 1.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> GOTOH = character("gotoh", 0.55f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SATOTZ = character("satotz", 0.55f, 1.95f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> CANARY = character("canary", 0.5f, 1.55f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> ALLUKA = character("alluka", 0.5f, 1.45f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> HANZO = character("hanzo", 0.55f, 1.7f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> TONPA = character("tonpa", 0.6f, 1.5f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> SHIZUKU = character("shizuku", 0.55f, 1.65f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> FRANKLIN = character("franklin", 0.85f, 2.4f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> TSEZGUERRA = character("tsezguerra", 0.6f, 1.85f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> BOTOBAI = character("botobai", 0.75f, 2.1f);
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> BUSHIDORA = character("bushidora", 0.6f, 1.85f);
    /** Kurapika sans le tabard (tunique blanche et ceinture) : même personnage, même kit. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> KURAPIKA_SANS_TUNIQUE = character("kurapika_sans_tunique", 0.6f, 1.85f);

    /** Gon « ultime » : passe en Gon adulte quand sa vie tombe sous 30 % (stats ×3, Jajanken ultime). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.GonUltimeEntity>> GON_ULTIME =
            ENTITIES.register("gon_ultime", () -> EntityType.Builder.of(com.evandouard.hxh.mob.GonUltimeEntity::new,
                    MobCategory.CREATURE).sized(0.6f, 1.5f).eyeHeight(1.3f).clientTrackingRange(10).build("gon_ultime"));

    private static DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> character(String id) {
        return character(id, 0.6f, 1.5f);
    }

    private static DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.mob.CharacterEntity>> character(String id,
            float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.of(com.evandouard.hxh.mob.CharacterEntity::new,
                MobCategory.CREATURE).sized(width, height).eyeHeight(height * 0.87f).clientTrackingRange(10).build(id));
    }

    public static final DeferredHolder<EntityType<?>, EntityType<com.evandouard.hxh.beast.KirikoEntity>> KIRIKO =
            ENTITIES.register("kiriko", () -> EntityType.Builder.of(com.evandouard.hxh.beast.KirikoEntity::new,
                    MobCategory.CREATURE).sized(1.4f, 2.4f).clientTrackingRange(10).build("kiriko"));

    private ModEntities() {}

    public static void onSpawnPlacements(net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent event) {
        event.register(FOXBEAR.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.evandouard.hxh.beast.FoxbearEntity::canSpawn,
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(SPIDER_EAGLE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                com.evandouard.hxh.beast.SpiderEagleEntity::canSpawn,
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(MAN_FACED_APE.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.evandouard.hxh.beast.ManFacedApeEntity::canSpawn,
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(CHIMERA_ANT.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                com.evandouard.hxh.beast.ChimeraAntEntity::canSpawn,
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(GREAT_STAMP.get(), net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> net.minecraft.world.entity.animal.Animal.checkAnimalSpawnRules(
                        net.minecraft.world.entity.EntityType.PIG, level, reason, pos, random),
                net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(NPC.get(), NpcEntity.createAttributes().build());
        event.put(PLAYER_DOUBLE.get(), com.evandouard.hxh.control.PlayerDoubleEntity.createAttributes().build());
        event.put(ARENA_FIGHTER.get(), com.evandouard.hxh.arena.ArenaFighterEntity.createAttributes().build());
        event.put(EXAM_CANDIDATE.get(), com.evandouard.hxh.exam.ExamCandidate.createAttributes().build());
        event.put(MIKE.get(), com.evandouard.hxh.beast.MikeEntity.createAttributes().build());
        event.put(FOXBEAR.get(), com.evandouard.hxh.beast.FoxbearEntity.createAttributes().build());
        event.put(GREAT_STAMP.get(), com.evandouard.hxh.beast.GreatStampEntity.createAttributes().build());
        event.put(SPIDER_EAGLE.get(), com.evandouard.hxh.beast.SpiderEagleEntity.createAttributes().build());
        event.put(KIRIKO.get(), com.evandouard.hxh.beast.KirikoEntity.createAttributes().build());
        event.put(GON.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KILLUA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(HISOKA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(NETERO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(MERUEM.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(NEFERPITOU.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SHAIAPOUF.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(YOUPI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(CHROLLO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(UVOGIN.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(ILLUMI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(ZENO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(BISCUIT.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(FEITAN.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(NOBUNAGA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(MACHI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SILVA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KITE.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KALLUTO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SHALNARK.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(PAKUNODA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(GING.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(PHINKS.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KNUCKLE.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(WING.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(ZUSHI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(MENCHI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(CHEADLE.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(PALM.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(MOREL.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(NEON.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(PARISTON.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KNOV.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(RAZOR.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(GENTHRU.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SENRITSU.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(GOTOH.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SATOTZ.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(CANARY.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(ALLUKA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(HANZO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(TONPA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(SHIZUKU.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(FRANKLIN.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(TSEZGUERRA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(BOTOBAI.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(BUSHIDORA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(LEORIO.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KURAPIKA.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(KURAPIKA_SANS_TUNIQUE.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(GON_ULTIME.get(), com.evandouard.hxh.mob.CharacterEntity.createAttributes().build());
        event.put(MAN_FACED_APE.get(), com.evandouard.hxh.beast.ManFacedApeEntity.createAttributes().build());
        event.put(CHIMERA_ANT.get(), com.evandouard.hxh.beast.ChimeraAntEntity.createAttributes().build());
    }
}
