package com.evandouard.hxh.summon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Créature ou objet invoqué par une technique (Kannon de Netero, Pot-Clean de Knuckle, Terpsichora et Docteur Blythe
 * de Pitou…) : un vrai modèle GeckoLib animé ({@code geo/entity/npc/summon_<modèle>.geo.json}), et non un effet.
 *
 * <p>Le serveur la crée (voir {@link NenSummons}) et décide de tout : modèle, entité suivie, placement, taille, couleur,
 * durée, gestes (animations déclenchées). Elle ne se sauvegarde pas, ne se touche pas, ne bloque rien, et disparaît
 * à la fin de sa durée ou quand l'entité suivie n'est plus là. Le client ne fait que la dessiner (et la recaler sur
 * l'entité suivie à chaque image pour qu'elle ne traîne pas).</p>
 */
public class NenSummonEntity extends Entity implements GeoEntity {
    /**
     * Placement : derrière l'entité suivie (statue, marionnette), au-dessus d'elle (Pot-Clean, poupée, clown, bombe),
     * fixe, en vol d'un point à un autre (dragon de Zeno, voir {@link #travel}), à sa droite (Cookie) ou devant elle à
     * hauteur de mains (Blinky).
     */
    public enum Anchor { BEHIND, ABOVE, FIXED, TRAVEL, BESIDE, FRONT,
        /** Devant et à gauche de l'entité suivie, tournée vers elle (le clown de Crazy Slots, bien visible à la première personne). */
        SHOW }

    private static final EntityDataAccessor<String> MODEL = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> FOLLOW = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANCHOR = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> OFFSET = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> LABEL = SynchedEntityData.defineId(NenSummonEntity.class, EntityDataSerializers.STRING);

    /** Gestes déclenchables (tous les modèles ne les ont pas tous : chacun n'est joué que sur le sien). */
    public static final String[] ACTIONS = {"strike", "zero", "collect", "pull", "attack",
            "roll_1", "roll_2", "roll_3", "roll_4", "roll_5", "roll_6", "roll_7", "roll_8", "roll_9", "roll_10"};
    /** Durée du fondu d'entrée et de sortie (ticks). */
    public static final int FADE = 8;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int age;
    /** Lanceur (serveur seulement) : ses invocations disparaissent quand ses effets sont effacés. */
    private int owner = -1;
    /** Geste en attente (serveur) : joué quelques ticks après l'apparition, quand les clients ont reçu l'entité. */
    private String pending;
    private int pendingAt;
    /** Vol (serveur) : départ, arrivée, durée du trajet en ticks. */
    private Vec3 from, to;
    private int travelTicks;

    public NenSummonEntity(EntityType<? extends NenSummonEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MODEL, "kannon").define(FOLLOW, -1).define(ANCHOR, Anchor.FIXED.ordinal()).define(SCALE, 1f)
                .define(OFFSET, 0f).define(COLOR, 0xFFFFFFFF).define(LIFE, 40).define(LABEL, "");
    }

    // ---- réglages (côté serveur) -------------------------------------------------------------------------------

    void setup(Entity owner, String model, Entity follow, Anchor anchor, float scale, float offset, int color, int life) {
        this.owner = owner == null ? -1 : owner.getId();
        entityData.set(MODEL, model);
        entityData.set(FOLLOW, follow == null ? -1 : follow.getId());
        entityData.set(ANCHOR, anchor.ordinal());
        entityData.set(SCALE, scale);
        entityData.set(OFFSET, offset);
        entityData.set(COLOR, color);
        entityData.set(LIFE, life);
        snap();
    }

    /** Prolonge l'invocation (elle repart de zéro sans refaire son apparition). */
    public void extend(int life) {
        entityData.set(LIFE, Math.max(entityData.get(LIFE), age + life));
    }

    /** Met fin à l'invocation dans {@code ticks} ticks (elle s'efface en fondu) : arme consommée, clown qui s'en va. */
    public void end(int ticks) {
        entityData.set(LIFE, Math.min(entityData.get(LIFE), age + Math.max(FADE, ticks)));
    }

    public void setLabel(String label) {
        if (!label.equals(entityData.get(LABEL))) entityData.set(LABEL, label);
    }

    /** Joue un geste ({@link #ACTIONS}) chez tous les clients qui la voient. */
    public void act(String action) {
        if (age < 3) actLater(action, 3 - age);
        else trigger(action);
    }

    /** Envoie le geste aux clients ; un joueur factice (tests) ou une connexion sans réseau le refuse : on l'ignore. */
    private void trigger(String action) {
        try {
            triggerAnim("action", action);
        } catch (UnsupportedOperationException ex) {
            // pas de client à qui l'envoyer
        }
    }

    /** Joue un geste dans {@code delay} ticks. */
    public void actLater(String action, int delay) {
        pending = action;
        pendingAt = age + Math.max(1, delay);
    }

    /** Vole de {@code start} à {@code end} en {@code ticks} ticks (arc vers le haut), tête vers l'avant. */
    public void travel(Vec3 start, Vec3 end, int ticks, float arc) {
        entityData.set(ANCHOR, Anchor.TRAVEL.ordinal());
        entityData.set(OFFSET, arc);
        from = start;
        to = end;
        travelTicks = Math.max(1, ticks);
        setPos(start.x, start.y, start.z);
        face(end.subtract(start));
    }

    /** Tourne l'invocation dans la direction donnée (lacet et inclinaison). */
    public void face(Vec3 d) {
        if (d.lengthSqr() < 1e-6) return;
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) (-Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        yRotO = yaw;
        setXRot(pitch);
        xRotO = pitch;
    }

    public boolean ownedBy(Entity e) {
        return e != null && owner == e.getId();
    }

    // ---- lecture ----------------------------------------------------------------------------------------------

    public String model() { return entityData.get(MODEL); }
    public float scale() { return entityData.get(SCALE); }
    public int color() { return entityData.get(COLOR); }
    public String label() { return entityData.get(LABEL); }
    public int age() { return age; }
    public int life() { return entityData.get(LIFE); }
    public Anchor anchor() { return Anchor.values()[Mth.clamp(entityData.get(ANCHOR), 0, Anchor.values().length - 1)]; }

    public Entity followed() {
        int id = entityData.get(FOLLOW);
        return id < 0 ? null : level().getEntity(id);
    }

    /** Opacité du fondu (0 à 1) à l'instant donné. */
    public float alpha(float partialTick) {
        float t = age + partialTick;
        return Mth.clamp(Math.min(t / FADE, (life() - t) / FADE), 0f, 1f);
    }

    // ---- vie --------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        age++;
        snap();
        if (!level().isClientSide) {
            Entity f = followed();
            boolean lost = entityData.get(FOLLOW) >= 0 && (f == null || !f.isAlive());
            if (model().equals("bomb")) setLabel(String.valueOf(Math.max(0, (life() - age + 19) / 20)));
            if (pending != null && age >= pendingAt) {
                trigger(pending);
                pending = null;
            }
            if (age >= life() || lost) discard();
        }
    }

    /** Se recale sur l'entité suivie. */
    public void snap() {
        if (anchor() == Anchor.TRAVEL) {
            if (from == null || level().isClientSide) return;
            float k = Math.min(1f, (float) age / travelTicks);
            float e = 1f - (1f - k) * (1f - k);
            Vec3 p = from.lerp(to, e).add(0, Mth.sin(e * Mth.PI) * entityData.get(OFFSET), 0);
            if (k < 1f) face(p.subtract(position()));
            setPos(p.x, p.y, p.z);
            return;
        }
        Entity f = followed();
        if (f == null) return;
        float yaw = bodyYaw(f, 1f);
        Vec3 p = targetPos(f, f.position(), yaw);
        if (anchor() == Anchor.SHOW) yaw += 180f - 28f;   // face au lanceur, légèrement de trois quarts
        setPos(p.x, p.y, p.z);
        setYRot(yaw);
        yRotO = yaw;
    }

    private static float bodyYaw(Entity f, float pt) {
        return f instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : Mth.rotLerp(pt, f.yRotO, f.getYRot());
    }

    /** Où l'invocation doit être pour une entité suivie à la position {@code fp}, tournée de {@code yaw}. */
    private Vec3 targetPos(Entity f, Vec3 fp, float yaw) {
        float off = entityData.get(OFFSET);
        return switch (anchor()) {
            case BEHIND -> fp.subtract(Vec3.directionFromRotation(0, yaw).scale(off));
            case ABOVE -> fp.add(0, f.getBbHeight() + off, 0);
            case BESIDE -> fp.add(Vec3.directionFromRotation(0, yaw + 90).scale(off)).add(0, f.getBbHeight() * 0.2, 0);
            case FRONT -> fp.add(Vec3.directionFromRotation(0, yaw).scale(off)).add(0, f.getBbHeight() * 0.25, 0);
            case SHOW -> fp.add(Vec3.directionFromRotation(0, yaw).scale(off))
                    .add(Vec3.directionFromRotation(0, yaw - 90).scale(off * 0.8)).add(0, f.getBbHeight() * 0.12, 0);
            case FIXED, TRAVEL -> position();
        };
    }

    private boolean follows() {
        Anchor a = anchor();
        return a != Anchor.FIXED && a != Anchor.TRAVEL && followed() != null;
    }

    /**
     * Client : décalage à ajouter au dessin pour que l'invocation colle à la position <i>interpolée</i> de l'entité suivie à
     * cette image (et non à sa position du dernier tick) : plus de retard ni de saccades quand on court.
     */
    public Vec3 followShift(float pt) {
        if (!level().isClientSide || !follows()) return Vec3.ZERO;
        Entity f = followed();
        Vec3 cur = new Vec3(Mth.lerp(pt, xo, getX()), Mth.lerp(pt, yo, getY()), Mth.lerp(pt, zo, getZ()));
        return targetPos(f, f.getPosition(pt), bodyYaw(f, pt)).subtract(cur);
    }

    /** Client : lacet à l'image {@code pt}, calé sur le corps interpolé de l'entité suivie ({@code fallback} si rien n'est suivi). */
    public float followYaw(float pt, float fallback) {
        if (!level().isClientSide || !follows()) return fallback;
        float yaw = bodyYaw(followed(), pt);
        return anchor() == Anchor.SHOW ? yaw + 180f - 28f : yaw;
    }

    /** Le client place lui-même une invocation qui suit une entité : les positions du serveur (en retard) la feraient sauter. */
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        if (level().isClientSide && follows()) return;
        super.lerpTo(x, y, z, yRot, xRot, steps);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        float s = Math.max(1f, scale());
        return getBoundingBox().inflate(s * 0.8, s * 1.2, s * 0.8).move(0, s * 0.6, 0);
    }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    public boolean isAttackable() { return false; }

    /** Lu seulement par /summon (scénario CI, essais) : Model, Scale, Color, Life, Label. Jamais sauvegardée. */
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Model")) entityData.set(MODEL, tag.getString("Model"));
        if (tag.contains("Scale")) entityData.set(SCALE, tag.getFloat("Scale"));
        if (tag.contains("Color")) entityData.set(COLOR, tag.getInt("Color"));
        if (tag.contains("Life")) entityData.set(LIFE, tag.getInt("Life"));
        if (tag.contains("Label")) entityData.set(LABEL, tag.getString("Label"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) { }

    // ---- animations -------------------------------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation base = RawAnimation.begin().thenPlay("appear").thenLoop("idle");
        controllers.add(new AnimationController<>(this, "base", 0, state -> state.setAndContinue(base)));
        AnimationController<NenSummonEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
        for (String a : ACTIONS) action.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
