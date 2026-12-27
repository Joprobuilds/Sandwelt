package de.sandwelt.entity;

import de.sandwelt.SandWelt;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

public class Sandworm extends Monster {
    private static final int EMERGE_TIME = 60;
    private static final EntityDataAccessor<Float> SIZE =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> EMERGE =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TAMED =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.sandwelt.sandworm"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private UUID owner;
    private int suckTicks;

    public Sandworm(EntityType<? extends Sandworm> type, Level level) {
        super(type, level);
        this.xpReward = 100;
        setMaxUpStep(2f);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600)
                .add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SIZE, 1f);
        entityData.define(EMERGE, 0);
        entityData.define(TAMED, false);
    }

    // ---------- Groesse ----------
    public float getWormSize() {
        return entityData.get(SIZE);
    }

    private void applySize(float size) {
        entityData.set(SIZE, size);
        refreshDimensions();
        setMaxUpStep(Math.max(1f, 2f * size));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1024, 500 * size));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12 * size);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return super.getDimensions(pose).scale(getWormSize());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (SIZE.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(7 * getWormSize());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        float roll = random.nextFloat();
        float size;
        if (roll < 0.55f) size = 0.6f + random.nextFloat() * 0.6f;       // klein bis normal
        else if (roll < 0.85f) size = 1.3f + random.nextFloat() * 0.6f;  // gross
        else size = 2.4f + random.nextFloat() * 0.6f;                    // gigantisch
        applySize(size);
        setHealth(getMaxHealth());
        entityData.set(EMERGE, EMERGE_TIME);
        return result;
    }

    // ---------- Auftauchen ----------
    public boolean isEmerging() {
        return entityData.get(EMERGE) > 0;
    }

    /** 1 = noch ganz im Sand, 0 = fertig aufgetaucht */
    public float getEmergeProgress(float partialTick) {
        int left = entityData.get(EMERGE);
        if (left <= 0) return 0f;
        return Math.max(0f, (left - partialTick) / EMERGE_TIME);
    }

    @Override
    protected boolean isImmobile() {
        return isEmerging() || super.isImmobile();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || super.isInvulnerableTo(source);
    }

    // ---------- Angriffe ----------
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false,
                target -> !isTamed()));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, 10, false, false,
                target -> isTamed() && !(target instanceof Sandworm)));
    }

    private boolean canEat(LivingEntity other) {
        if (other == this || !other.isAlive() || other instanceof Sandworm || hasPassenger(other)) return false;
        if (other instanceof Player player) {
            if (player.isCreative() || player.isSpectator()) return false;
            return !isTamed();
        }
        // Ein zahmer Wurm frisst nur Monster
        return !isTamed() || other instanceof Monster;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        float size = getWormSize();

        int emerge = entityData.get(EMERGE);
        if (emerge > 0) {
            entityData.set(EMERGE, emerge - 1);
            getNavigation().stop();
            sand(server, getX(), getY() + 0.2, getZ(), (int) (30 * size), 1.8 * size);
            if (emerge % 10 == 0) playSound(SoundEvents.SAND_BREAK, 4f, 0.5f);
            return;
        }

        if (tickCount % 20 == 0) {
            for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(1.0), this::canEat)) {
                other.hurt(damageSources().mobAttack(this), 6f * size);
            }
        }

        // Ansaugen: alle 8 Sekunden fuer 2 Sekunden
        if (suckTicks == 0 && tickCount % 160 == 0) {
            suckTicks = 40;
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3f, 0.6f);
        }
        if (suckTicks > 0) {
            suckTicks--;
            suck(server, size);
        }
    }

    private void suck(ServerLevel server, float size) {
        Vec3 forward = Vec3.directionFromRotation(0f, yBodyRot);
        Vec3 mouth = position().add(forward.scale(2.5 * size)).add(0, 1.5 * size, 0);
        sand(server, mouth.x, mouth.y, mouth.z, 8, size);
        for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class,
                new AABB(mouth, mouth).inflate(10 * size), this::canEat)) {
            Vec3 pull = mouth.subtract(other.position());
            double distance = pull.length();
            // Nur was vor dem Maul ist
            if (distance > 2 * size && other.position().subtract(position()).normalize().dot(forward) < 0.2) continue;
            other.setDeltaMovement(other.getDeltaMovement().scale(0.8).add(pull.normalize().scale(0.18)));
            other.hurtMarked = true;
            if (distance < 2.5 * size && suckTicks % 10 == 0) {
                other.hurt(damageSources().mobAttack(this), 4f * size);
            }
        }
    }

    private void sand(ServerLevel server, double x, double y, double z, int count, double spread) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()),
                x, y, z, count, spread, 0.4, spread, 0.1);
    }

    // ---------- Zaehmen und Reiten ----------
    public boolean isTamed() {
        return entityData.get(TAMED);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(SandWelt.WORM_HOOK.get()) || isEmerging()) return super.mobInteract(player, hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;

        if (!isTamed()) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            if (random.nextInt(3) == 0) {
                owner = player.getUUID();
                entityData.set(TAMED, true);
                setTarget(null);
                suckTicks = 0;
                bossBar.removeAllPlayers();
                ((ServerLevel) level()).sendParticles(ParticleTypes.HEART,
                        getX(), getY() + getBbHeight(), getZ(), 12, 1.5, 0.5, 1.5, 0);
                player.displayClientMessage(Component.translatable("message.sandwelt.worm_tamed"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.sandwelt.worm_resists"), true);
            }
        } else if (player.getUUID().equals(owner)) {
            player.startRiding(this);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return getBbHeight() * 0.95;
    }

    @Override
    protected void tickRidden(Player player, Vec3 travel) {
        super.tickRidden(player, travel);
        setRot(player.getYRot(), player.getXRot() * 0.5f);
        this.yRotO = this.yBodyRot = this.yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        return new Vec3(0, 0, player.zza > 0 ? 1 : player.zza * 0.3);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.3f;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return !isTamed();
    }

    // ---------- Speichern ----------
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("WormSize", getWormSize());
        if (owner != null) tag.putUUID("WormOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WormSize")) {
            float health = getHealth();
            applySize(tag.getFloat("WormSize"));
            setHealth(tag.contains("Health") ? tag.getFloat("Health") : health);
        }
        if (tag.hasUUID("WormOwner")) {
            owner = tag.getUUID("WormOwner");
            entityData.set(TAMED, true);
        }
    }

    // ---------- Lebensbalken und Beute ----------
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (!isTamed()) bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        int teeth = Math.max(2, Math.round((4 + random.nextInt(3)) * getWormSize()));
        spawnAtLocation(new ItemStack(SandWelt.WORM_TOOTH.get(), teeth));
    }
}
