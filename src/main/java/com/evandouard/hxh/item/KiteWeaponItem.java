package com.evandouard.hxh.item;

import com.evandouard.hxh.client.geo.KiteWeaponRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * Arme de Crazy Slots : un vrai objet tenu en main (modèle GeckoLib {@code summon_kw_<nom>}), donné à Kite à la fin du tirage
 * et repris quand il s'en sert. Ses animations {@code appear}, {@code idle} et {@code attack} sont déclenchées par le serveur
 * ({@link com.evandouard.hxh.hatsu.KiteSlots}). L'objet n'existe pas en créatif et ne sort jamais de la main de Kite.
 */
public class KiteWeaponItem extends Item implements GeoItem {
    /** Noms des dix armes, dans l'ordre de {@code KiteSlots.WEAPONS} (modèles {@code summon_kw_<nom>}). */
    public static final String[] NAMES = {"scepter", "scythe", "mace", "rifle", "sword", "bow", "mystery", "shield", "hammer", "bazooka"};
    public static final String CONTROLLER = "action";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation APPEAR = RawAnimation.begin().thenPlay("appear");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("attack");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final int index;

    public KiteWeaponItem(int index) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.index = index;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    /** Numéro d'arme (0 à 9) dans {@code KiteSlots.WEAPONS}. */
    public int index() {
        return index;
    }

    public String modelName() {
        return NAMES[index];
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private KiteWeaponRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (renderer == null) renderer = new KiteWeaponRenderer();
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // « base » : l'arme flotte doucement ; « action » : gestes déclenchés par le serveur (la prédicat s'arrête pour les laisser jouer)
        controllers.add(new AnimationController<KiteWeaponItem>(this, "base", 0, state -> state.setAndContinue(IDLE)));
        controllers.add(new AnimationController<KiteWeaponItem>(this, CONTROLLER, 2, state -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("appear", APPEAR).triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
