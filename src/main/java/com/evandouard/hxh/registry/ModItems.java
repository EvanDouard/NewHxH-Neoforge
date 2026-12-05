package com.evandouard.hxh.registry;

import com.evandouard.hxh.HxHMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HxHMod.MODID);

    /** Les dix armes de Crazy Slots de Kite (objets tenus en main, jamais en créatif), dans l'ordre de {@code KiteSlots.WEAPONS}. */
    public static final java.util.List<DeferredItem<com.evandouard.hxh.item.KiteWeaponItem>> KITE_WEAPONS = kiteWeapons();

    private static java.util.List<DeferredItem<com.evandouard.hxh.item.KiteWeaponItem>> kiteWeapons() {
        java.util.List<DeferredItem<com.evandouard.hxh.item.KiteWeaponItem>> list = new java.util.ArrayList<>();
        for (int i = 0; i < com.evandouard.hxh.item.KiteWeaponItem.NAMES.length; i++) {
            final int n = i;
            list.add(ITEMS.register("kite_" + com.evandouard.hxh.item.KiteWeaponItem.NAMES[i], () -> new com.evandouard.hxh.item.KiteWeaponItem(n)));
        }
        return java.util.List.copyOf(list);
    }

    /** Carte Hunter : objet provisoire du squelette, sa logique viendra avec l'Examen Hunter. */
    /** Œuf d'apparition du renard-ours (créatif, tests). */
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> FOXBEAR_SPAWN_EGG =
            ITEMS.register("foxbear_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.FOXBEAR, 0x6B4423, 0xE0A060, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GREAT_STAMP_SPAWN_EGG =
            ITEMS.register("great_stamp_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GREAT_STAMP, 0x8A5A44, 0x3A2A22, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SPIDER_EAGLE_SPAWN_EGG =
            ITEMS.register("spider_eagle_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SPIDER_EAGLE, 0x5A5A66, 0xC9B27A, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MAN_FACED_APE_SPAWN_EGG =
            ITEMS.register("man_faced_ape_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MAN_FACED_APE, 0x6E5A3C, 0xD8B48A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CHIMERA_ANT_SPAWN_EGG =
            ITEMS.register("chimera_ant_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.CHIMERA_ANT, 0x2E3A2A, 0x9E2B25, new Item.Properties()));

    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MIKE_SPAWN_EGG =
            ITEMS.register("mike_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MIKE, 0x3A3A3A, 0xC9A878, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NPC_SPAWN_EGG =
            ITEMS.register("npc_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.NPC, 0x4A6FA5, 0xF0E0C0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ARENA_FIGHTER_SPAWN_EGG =
            ITEMS.register("arena_fighter_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ARENA_FIGHTER, 0x8C2F2F, 0xE0E0E0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> EXAM_CANDIDATE_SPAWN_EGG =
            ITEMS.register("exam_candidate_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.EXAM_CANDIDATE, 0x5A5A5A, 0xE8D8A0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GON_SPAWN_EGG =
            ITEMS.register("gon_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GON, 0x3EA64C, 0x141414, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GON_ULTIME_SPAWN_EGG =
            ITEMS.register("gon_ultime_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GON_ULTIME, 0x141414, 0xF5D547, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KURAPIKA_SPAWN_EGG =
            ITEMS.register("kurapika_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KURAPIKA, 0x2F5FB8, 0xE2B545, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KURAPIKA_SANS_TUNIQUE_SPAWN_EGG =
            ITEMS.register("kurapika_sans_tunique_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KURAPIKA_SANS_TUNIQUE, 0xEEF0F5, 0x2F5FB8, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> LEORIO_SPAWN_EGG =
            ITEMS.register("leorio_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.LEORIO, 0x2F3A5E, 0x5B86C9, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> HISOKA_SPAWN_EGG =
            ITEMS.register("hisoka_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.HISOKA, 0xA01F4E, 0xEFE9F1, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NETERO_SPAWN_EGG =
            ITEMS.register("netero_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.NETERO, 0xF2F0EA, 0x2B2B2B, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MERUEM_SPAWN_EGG =
            ITEMS.register("meruem_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MERUEM, 0x4A7A3A, 0xE8D7A0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NEFERPITOU_SPAWN_EGG =
            ITEMS.register("neferpitou_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.NEFERPITOU, 0xF2F2F4, 0x6E5A8E, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SHAIAPOUF_SPAWN_EGG =
            ITEMS.register("shaiapouf_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SHAIAPOUF, 0xE9D27A, 0x2A2A44, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> YOUPI_SPAWN_EGG =
            ITEMS.register("youpi_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.YOUPI, 0x3B4A8A, 0x9E3A3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CHROLLO_SPAWN_EGG =
            ITEMS.register("chrollo_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.CHROLLO, 0x1A1A1E, 0xEDEDED, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> UVOGIN_SPAWN_EGG =
            ITEMS.register("uvogin_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.UVOGIN, 0x6B4A2E, 0x2A2A2A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ILLUMI_SPAWN_EGG =
            ITEMS.register("illumi_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ILLUMI, 0x111114, 0x6A5A8A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ZENO_SPAWN_EGG =
            ITEMS.register("zeno_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ZENO, 0xEDEDED, 0x7A6A4A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BISCUIT_SPAWN_EGG =
            ITEMS.register("biscuit_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.BISCUIT, 0xF2C94C, 0xE87AA4, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> FEITAN_SPAWN_EGG =
            ITEMS.register("feitan_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.FEITAN, 0x1C2030, 0xECEBE4, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NOBUNAGA_SPAWN_EGG =
            ITEMS.register("nobunaga_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.NOBUNAGA, 0xE6DCB0, 0x3A5A8A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MACHI_SPAWN_EGG =
            ITEMS.register("machi_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MACHI, 0xC23A72, 0x2C3266, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SILVA_SPAWN_EGG =
            ITEMS.register("silva_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SILVA, 0xEEF0F6, 0x1E2A44, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KITE_SPAWN_EGG =
            ITEMS.register("kite_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KITE, 0xF2F2F6, 0x283050, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KALLUTO_SPAWN_EGG =
            ITEMS.register("kalluto_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KALLUTO, 0x5A3A7A, 0x121218, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SHALNARK_SPAWN_EGG =
            ITEMS.register("shalnark_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SHALNARK, 0xC99A3A, 0x7A7448, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PAKUNODA_SPAWN_EGG =
            ITEMS.register("pakunoda_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.PAKUNODA, 0xC8B47A, 0x1C1C22, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GING_SPAWN_EGG =
            ITEMS.register("ging_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GING, 0x121214, 0xD8CCB0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PHINKS_SPAWN_EGG =
            ITEMS.register("phinks_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.PHINKS, 0x22305A, 0xA8946A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KNUCKLE_SPAWN_EGG =
            ITEMS.register("knuckle_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KNUCKLE, 0x6A6A72, 0x121216, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> WING_SPAWN_EGG =
            ITEMS.register("wing_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.WING, 0xF2F0EA, 0x2A1E18, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ZUSHI_SPAWN_EGG =
            ITEMS.register("zushi_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ZUSHI, 0xF2F0EA, 0x16161A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MENCHI_SPAWN_EGG =
            ITEMS.register("menchi_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MENCHI, 0x2E7A82, 0x16161A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CHEADLE_SPAWN_EGG =
            ITEMS.register("cheadle_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.CHEADLE, 0x3E7E36, 0xE6DCC4, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PALM_SPAWN_EGG =
            ITEMS.register("palm_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.PALM, 0x141418, 0xF2DDD2, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MOREL_SPAWN_EGG =
            ITEMS.register("morel_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.MOREL, 0x5A4430, 0x18161A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> NEON_SPAWN_EGG =
            ITEMS.register("neon_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.NEON, 0xE07A7A, 0xF6F2F0, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PARISTON_SPAWN_EGG =
            ITEMS.register("pariston_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.PARISTON, 0xD8A84A, 0x8EA0B8, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KNOV_SPAWN_EGG =
            ITEMS.register("knov_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KNOV, 0x1E2840, 0x141418, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> RAZOR_SPAWN_EGG =
            ITEMS.register("razor_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.RAZOR, 0x141418, 0xE8E4DC, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GENTHRU_SPAWN_EGG =
            ITEMS.register("genthru_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GENTHRU, 0x7EC2AE, 0xD8B048, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SENRITSU_SPAWN_EGG =
            ITEMS.register("senritsu_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SENRITSU, 0x1A1A22, 0xE6C2A4, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> GOTOH_SPAWN_EGG =
            ITEMS.register("gotoh_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.GOTOH, 0x16161C, 0xF2F0EC, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SATOTZ_SPAWN_EGG =
            ITEMS.register("satotz_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SATOTZ, 0x5A3A7A, 0x9A7AC8, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> CANARY_SPAWN_EGG =
            ITEMS.register("canary_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.CANARY, 0x1A1A20, 0xF6F4EE, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> ALLUKA_SPAWN_EGG =
            ITEMS.register("alluka_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.ALLUKA, 0xF6C6D6, 0x141218, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> HANZO_SPAWN_EGG =
            ITEMS.register("hanzo_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.HANZO, 0x4A5A6E, 0xE8C4A2, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> TONPA_SPAWN_EGG =
            ITEMS.register("tonpa_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.TONPA, 0x4A7AC0, 0x7A5A3A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SHIZUKU_SPAWN_EGG =
            ITEMS.register("shizuku_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.SHIZUKU, 0x18181C, 0xF4E0D2, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> FRANKLIN_SPAWN_EGG =
            ITEMS.register("franklin_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.FRANKLIN, 0x22283C, 0xD8B496, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> TSEZGUERRA_SPAWN_EGG =
            ITEMS.register("tsezguerra_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.TSEZGUERRA, 0x2A2A32, 0xF4F2EC, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BOTOBAI_SPAWN_EGG =
            ITEMS.register("botobai_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.BOTOBAI, 0x2E4434, 0xC8A888, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> BUSHIDORA_SPAWN_EGG =
            ITEMS.register("bushidora_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.BUSHIDORA, 0x1A1A20, 0x7A7A82, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KILLUA_SPAWN_EGG =
            ITEMS.register("killua_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KILLUA, 0xECEAF2, 0x7B5CC2, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> KIRIKO_SPAWN_EGG =
            ITEMS.register("kiriko_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(
                    ModEntities.KIRIKO, 0x3D5A2A, 0xE8D9B0, new Item.Properties()));

    /** Viande de renard-ours, crue et cuite : ingrédient des recettes du Hunter gourmet. */
    public static final DeferredItem<Item> RAW_FOXBEAR_MEAT = ITEMS.registerSimpleItem("raw_foxbear_meat",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.3f).build()));
    public static final DeferredItem<Item> COOKED_FOXBEAR_MEAT = ITEMS.registerSimpleItem("cooked_foxbear_meat",
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(10).saturationModifier(0.9f).build()));
    /** Carnet de recettes du Hunter gourmet (jamais consommé en cuisinant). */
    public static final DeferredItem<com.evandouard.hxh.training.GourmetRecipeItem> GOURMET_RECIPE = ITEMS.register("gourmet_recipe",
            () -> new com.evandouard.hxh.training.GourmetRecipeItem(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final DeferredItem<Item> HUNTER_CARD =
            ITEMS.registerSimpleItem("hunter_card", new Item.Properties().stacksTo(1));

    /** Plaque numérotée reçue à l'inscription de l'Examen Hunter. */
    public static final DeferredItem<Item> EXAM_BADGE =
            ITEMS.registerSimpleItem("exam_badge", new Item.Properties().stacksTo(1));
    /** Zevil : plaque d'un autre candidat (1 point) et plaque de sa cible (3 points). */
    public static final DeferredItem<Item> EXAM_PLATE =
            ITEMS.registerSimpleItem("exam_plate", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> TARGET_PLATE =
            ITEMS.registerSimpleItem("target_plate", new Item.Properties().stacksTo(1));
    /** Mont Split : œuf d'aigle-araignée (Menchi le veut cuit, mais on le lui rapporte tel quel). */
    /** La balle du jeu de Netero dans le dirigeable (souvenir pour qui l'a fait plier). */
    public static final DeferredItem<Item> NETERO_BALL =
            ITEMS.registerSimpleItem("netero_ball", new Item.Properties().stacksTo(1));
    /** Pièce d'or de l'épave de l'île-hôtel (on paie sa chambre avec). */
    public static final DeferredItem<Item> SUNKEN_COIN =
            ITEMS.registerSimpleItem("sunken_coin", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> SPIDER_EAGLE_EGG =
            ITEMS.registerSimpleItem("spider_eagle_egg", new Item.Properties().stacksTo(4));

    public static final DeferredItem<BlockItem> HUNTER_COMPUTER =
            ITEMS.registerSimpleBlockItem("hunter_computer", ModBlocks.HUNTER_COMPUTER);
    public static final DeferredItem<BlockItem> HEAVY_DOOR =
            ITEMS.registerSimpleBlockItem("heavy_door", ModBlocks.HEAVY_DOOR);
    public static final DeferredItem<BlockItem> AIRSHIP_TERMINAL =
            ITEMS.registerSimpleBlockItem("airship_terminal", ModBlocks.AIRSHIP_TERMINAL);
    public static final DeferredItem<BlockItem> WATER_DIVINATION =
            ITEMS.registerSimpleBlockItem("water_divination", ModBlocks.WATER_DIVINATION);

    public static final DeferredItem<BlockItem> HEAVENS_ARENA_GATE =
            ITEMS.registerSimpleBlockItem("heavens_arena_gate", ModBlocks.HEAVENS_ARENA_GATE);

    public static final DeferredItem<BlockItem> ARENA_ELEVATOR =
            ITEMS.registerSimpleBlockItem("arena_elevator", ModBlocks.ARENA_ELEVATOR);
    public static final DeferredItem<BlockItem> ARENA_EXIT =
            ITEMS.registerSimpleBlockItem("arena_exit", ModBlocks.ARENA_EXIT);
    public static final DeferredItem<BlockItem> MARKER_PLAYER =
            ITEMS.registerSimpleBlockItem("arena_marker_player", ModBlocks.MARKER_PLAYER);
    public static final DeferredItem<BlockItem> MARKER_OPPONENT =
            ITEMS.registerSimpleBlockItem("arena_marker_opponent", ModBlocks.MARKER_OPPONENT);
    public static final DeferredItem<BlockItem> MARKER_NPC =
            ITEMS.registerSimpleBlockItem("arena_marker_npc", ModBlocks.MARKER_NPC);
    public static final DeferredItem<BlockItem> MARKER_RECEPTIONIST =
            ITEMS.registerSimpleBlockItem("arena_marker_receptionist", ModBlocks.MARKER_RECEPTIONIST);
    public static final DeferredItem<BlockItem> MARKER_REFEREE =
            ITEMS.registerSimpleBlockItem("arena_marker_referee", ModBlocks.MARKER_REFEREE);
    public static final DeferredItem<BlockItem> MARKER_ARRIVAL =
            ITEMS.registerSimpleBlockItem("arena_marker_arrival", ModBlocks.MARKER_ARRIVAL);

    /** Haltères I à IV (Force). */
    public static final java.util.List<DeferredItem<com.evandouard.hxh.training.DumbbellItem>> DUMBBELLS =
            java.util.Arrays.stream(com.evandouard.hxh.training.TrainingTier.values())
                    .map(t -> ITEMS.register("dumbbell" + t.suffix(),
                            () -> new com.evandouard.hxh.training.DumbbellItem(t, new Item.Properties())))
                    .toList();

    /** Plats nutritifs I à IV (Vitalité). */
    public static final java.util.List<DeferredItem<com.evandouard.hxh.training.NutritiousDishItem>> DISHES =
            java.util.Arrays.stream(com.evandouard.hxh.training.TrainingTier.values())
                    .map(t -> ITEMS.register("nutritious_dish" + t.suffix(),
                            () -> new com.evandouard.hxh.training.NutritiousDishItem(t, new Item.Properties())))
                    .toList();

    /** Tapis de course I à IV (Vitesse ou Endurance). */
    public static final java.util.List<DeferredItem<BlockItem>> TREADMILLS = java.util.stream.IntStream
            .range(0, ModBlocks.TREADMILLS.size())
            .mapToObj(i -> ITEMS.registerSimpleBlockItem(ModBlocks.TREADMILLS.get(i).getId().getPath(), ModBlocks.TREADMILLS.get(i),
                    new Item.Properties().rarity(com.evandouard.hxh.training.TrainingTier.values()[i].rarity())))
            .toList();

    public static final DeferredItem<BlockItem> STRIKING_DUMMY =
            ITEMS.registerSimpleBlockItem("striking_dummy", ModBlocks.STRIKING_DUMMY);
    public static final DeferredItem<BlockItem> ICE_BATH =
            ITEMS.registerSimpleBlockItem("ice_bath", ModBlocks.ICE_BATH);

    public static final DeferredItem<BlockItem> MARKER_NPC_CHOICE =
            ITEMS.registerSimpleBlockItem("marker_npc", ModBlocks.MARKER_NPC_CHOICE);
    public static final DeferredItem<BlockItem> MARKER_WAYPOINT =
            ITEMS.registerSimpleBlockItem("marker_waypoint", ModBlocks.MARKER_WAYPOINT);
    public static final java.util.List<DeferredItem<BlockItem>> MEDITATION_STONES = ModBlocks.MEDITATION_STONES.stream()
            .map(b -> ITEMS.registerSimpleBlockItem(b.getId().getPath(), b)).toList();
    public static final DeferredItem<BlockItem> ILLUSION_WALL =
            ITEMS.registerSimpleBlockItem("illusion_wall", ModBlocks.ILLUSION_WALL);
    public static final DeferredItem<BlockItem> MARKER_PREY =
            ITEMS.registerSimpleBlockItem("marker_prey", ModBlocks.MARKER_PREY);

    private ModItems() {}
}
