package de.sandwelt.entity;

import de.sandwelt.SandWelt;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.levelgen.Heightmap;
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
import net.minecraftforge.entity.PartEntity;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class Sandworm extends Monster {
    private static final int EMERGE_TIME = 60;
    private static final EntityDataAccessor<Float> SIZE =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> EMERGE =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURROW =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.INT);
    private static final String STORED = "sandwelt_worms";
    private boolean wasRidden;
    private final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>(); // Weg des Kopfes
    private static final EntityDataAccessor<Boolean> TAMED =
            SynchedEntityData.defineId(Sandworm.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(
            Component.translatable("entity.sandwelt.sandworm"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
    private UUID owner;
    private int suckTicks;
    // Zusaetzliche feste Teile: {Abstand nach vorne, Breite, Hoehe}
    private static final float[][] SHAPE = new float[11][];

    static {
        SHAPE[0] = new float[]{0.9f, 3.4f, 3.75f}; // Kopf
        for (int k = 0; k < 10; k++) {
            SHAPE[k + 1] = new float[]{-2.6f - k * 2.4f, 3.0f - k * 0.13f, 3.1f - k * 0.13f};
        }
    }
    private final WormPart[] parts;

    public Sandworm(EntityType<? extends Sandworm> type, Level level) {
        super(type, level);
        this.xpReward = 100;
        setMaxUpStep(2f);
        setPersistenceRequired();
        parts = new WormPart[SHAPE.length];
        for (int i = 0; i < parts.length; i++) parts[i] = new WormPart(this, i);
        setId(getId());
    }

    // ---------- Fester Koerper ----------
    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts == null) return;
        for (int i = 0; i < parts.length; i++) parts[i].setId(id + (i + 1) * 1000000);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    public boolean canBeCollidedWith() {
        return isAlive() && !isEmerging();
    }

    @Override
    public boolean canCollideWith(Entity other) {
        if (other instanceof WormPart part && part.getParent() == this) return false;
        return super.canCollideWith(other);
    }

    private void record() {
        Vec3 now = position();
        Vec3 last = trail.peekFirst();
        if (last != null && last.distanceToSqr(now) > 400) trail.clear(); // Teleport
        if (trail.isEmpty() || trail.peekFirst().distanceToSqr(now) > 0.25) trail.addFirst(now);
        while (trail.size() > 400) trail.removeLast();
    }

    /** Punkt, der auf dem zurueckgelegten Weg so weit hinter dem Kopf liegt. */
    public Vec3 pointBehind(Vec3 head, float yaw, double distance) {
        Vec3 from = head;
        double left = distance;
        for (Vec3 next : trail) {
            double step = from.distanceTo(next);
            if (step >= left && step > 0.001) return from.add(next.subtract(from).scale(left / step));
            left -= step;
            from = next;
        }
        return from.subtract(Vec3.directionFromRotation(0f, yaw).scale(left));
    }

    private void moveParts() {
        Vec3 forward = Vec3.directionFromRotation(0f, yBodyRot);
        float size = getWormSize();
        for (int i = 0; i < parts.length; i++) {
            parts[i].refreshDimensions();
            double offset = SHAPE[i][0] * size;
            Vec3 spot = offset > 0 ? position().add(forward.scale(offset)) : pointBehind(position(), yBodyRot, -offset);
            parts[i].setPos(spot.x, spot.y, spot.z);
        }
    }

    /** Wer oben auf dem Wurm steht, wird mitgenommen. */
    private void carry() {
        Vec3 step = new Vec3(getX() - xo, 0, getZ() - zo);
        if (step.lengthSqr() < 0.000001) return;
        Set<Entity> done = new HashSet<>();
        for (int i = -1; i < parts.length; i++) {
            AABB box = i < 0 ? getBoundingBox() : parts[i].getBoundingBox();
            AABB top = new AABB(box.minX, box.maxY - 0.2, box.minZ, box.maxX, box.maxY + 0.5, box.maxZ);
            for (Entity other : level().getEntities(this, top,
                    e -> e instanceof LivingEntity && !(e instanceof Sandworm) && !hasPassenger(e))) {
                boolean mine = other instanceof Player player ? player.isLocalPlayer() : !level().isClientSide;
                if (mine && done.add(other)) other.move(MoverType.SELF, step);
            }
        }
    }

    /** Befehl vom Reiter: zubeissen und ansaugen. */
    public void attackCommand() {
        if (!(level() instanceof ServerLevel server)) return;
        float size = getWormSize();
        suckTicks = 40;
        playSound(SoundEvents.WARDEN_ATTACK_IMPACT, 3f, 0.6f);
        Vec3 mouth = position().add(Vec3.directionFromRotation(0f, yBodyRot).scale(2.5 * size));
        for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class,
                new AABB(mouth, mouth).inflate(5 * size), this::canEat)) {
            other.hurt(damageSources().mobAttack(this), 20f * size);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600)
                .add(Attributes.ARMOR, 8)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(SIZE, 1f);
        entityData.define(EMERGE, 0);
        entityData.define(TAMED, false);
        entityData.define(BURROW, 0);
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
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(Math.min(30, 8 * size));
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.38);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float s = Math.min(3f, getWormSize()); // Wegfindung bleibt fluessig, die Teile sind voll gross
        return super.getDimensions(pose).scale(s, s * 0.55f); // halb im Sand
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (SIZE.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(30 * getWormSize());
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        float roll = random.nextFloat();
        float size;
        if (roll < 0.55f) size = 1.4f + random.nextFloat() * 0.6f;       // gross
        else if (roll < 0.85f) size = 2.4f + random.nextFloat() * 0.8f;  // riesig
        else size = 4.0f + random.nextFloat() * 0.8f;                    // gigantisch
        applySize(size);
        setHealth(getMaxHealth());
        entityData.set(EMERGE, EMERGE_TIME);
        return result;
    }

    // ---------- Auftauchen ----------
    public boolean isEmerging() {
        return entityData.get(EMERGE) > 0 || entityData.get(BURROW) > 0;
    }

    /** 1 = noch ganz im Sand, 0 = fertig aufgetaucht */
    public float getEmergeProgress(float partialTick) {
        int sinking = entityData.get(BURROW);
        if (sinking > 0) return Math.min(1f, 1f - (sinking - partialTick) / 40f);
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
        record();
        moveParts();
        carry();
        if (level().isClientSide && !isEmerging() && tickCount % 2 == 0) dust();
        if (!(level() instanceof ServerLevel server)) return;
        float size = getWormSize();

        if (ride(server, size)) return;

        int emerge = entityData.get(EMERGE);
        if (emerge > 0) {
            entityData.set(EMERGE, emerge - 1);
            getNavigation().stop();
            sand(server, getX(), getY() + 0.2, getZ(), (int) (30 * size), 1.8 * size);
            if (emerge % 10 == 0) playSound(SoundEvents.SAND_BREAK, 4f, 0.5f);
            return;
        }

        if (tickCount % (isVehicle() ? 10 : 20) == 0) {
            for (LivingEntity other : server.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(1.0), this::canEat)) {
                other.hurt(damageSources().mobAttack(this), Math.min(16f, 5f * size));
            }
        }

        // Ansaugen: alle 8 Sekunden fuer 2 Sekunden
        if (suckTicks == 0 && tickCount % 160 == 0) {
            suckTicks = 40;
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3f, 0.6f);
        }
        if (suckTicks > 0) {
            suckTicks--;
            suck(server, Math.min(3f, size));
        }
    }

    private void dust() {
        if (getControllingPassenger() instanceof Player rider) {
            // Sandschleier rund um den Reiter
            Vec3 look = Vec3.directionFromRotation(0f, getYRot());
            for (int i = 0; i < 24; i++) {
                double ahead = 1.5 + random.nextDouble() * 7;
                double side = (random.nextDouble() - 0.5) * 12;
                level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                        rider.getX() + look.x * ahead - look.z * side,
                        rider.getY() - 1.5 + random.nextDouble() * 3.5,
                        rider.getZ() + look.z * ahead + look.x * side, 0, 0, 0);
            }
        }
        for (WormPart part : parts) {
            for (int i = 0; i < 3; i++) {
                double w = part.getBbWidth() * 1.3;
                level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                        part.getX() + (random.nextDouble() - 0.5) * w,
                        part.getY() + random.nextDouble() * part.getBbHeight() * 0.5,
                        part.getZ() + (random.nextDouble() - 0.5) * w, 0, 0, 0);
            }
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
                other.hurt(damageSources().mobAttack(this), Math.min(10f, 3f * size));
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

    /** Begleiter aufsteigen lassen und nach dem Absteigen im Sand versinken. true = versinkt gerade. */
    private boolean ride(ServerLevel server, float size) {
        int burrow = entityData.get(BURROW);
        if (burrow > 0) {
            getNavigation().stop();
            sand(server, getX(), getY() + 0.2, getZ(), (int) (30 * Math.min(3f, size)), 1.8 * size);
            entityData.set(BURROW, burrow - 1);
            if (burrow == 1) store();
            return true;
        }
        if (getControllingPassenger() instanceof Player rider) {
            wasRidden = true;
            if (tickCount % 10 == 0) {
                for (DesertNomad nomad : server.getEntitiesOfClass(DesertNomad.class, getBoundingBox().inflate(32))) {
                    if (nomad.follows(rider) && !nomad.isPassenger() && !nomad.isBaby()) nomad.startRiding(this);
                }
            }
        } else if (wasRidden) {
            wasRidden = false;
            Player master = owner == null ? null : server.getPlayerByUUID(owner);
            if (isTamed() && master != null && master.isAlive()) {
                ejectPassengers();
                entityData.set(BURROW, 40);
                master.displayClientMessage(Component.literal("Dein Wurm taucht ab. Rufe ihn mit dem Wurmhaken."), true);
            }
        }
        return false;
    }

    private void store() {
        Player master = owner == null ? null : level().getPlayerByUUID(owner);
        if (master == null) return;
        CompoundTag keep = master.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag worms = keep.getList(STORED, Tag.TAG_COMPOUND);
        CompoundTag worm = new CompoundTag();
        worm.putFloat("Size", getWormSize());
        worm.putFloat("Health", getHealth());
        worms.add(worm);
        keep.put(STORED, worms);
        master.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        discard();
    }

    /** Holt den zuletzt abgetauchten Wurm vor dem Spieler aus dem Boden. */
    public static boolean summonStored(ServerPlayer player) {
        CompoundTag keep = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag worms = keep.getList(STORED, Tag.TAG_COMPOUND);
        if (worms.isEmpty()) return false;
        CompoundTag data = worms.getCompound(worms.size() - 1);
        ServerLevel level = player.serverLevel();
        Sandworm worm = SandWelt.SANDWORM.get().create(level);
        if (worm == null) return false;
        Vec3 spot = player.position().add(Vec3.directionFromRotation(0f, player.getYRot())
                .scale(5 + 2 * data.getFloat("Size")));
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(spot.x), (int) Math.floor(spot.z));
        worm.moveTo(spot.x, y, spot.z, player.getYRot(), 0f);
        worm.applySize(data.getFloat("Size"));
        worm.setHealth(data.getFloat("Health"));
        worm.owner = player.getUUID();
        worm.entityData.set(TAMED, true);
        worm.entityData.set(EMERGE, EMERGE_TIME);
        level.addFreshEntity(worm);
        worms.remove(worms.size() - 1);
        keep.put(STORED, worms);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        if (passenger instanceof Player) return getPassengers().isEmpty();
        return getPassengers().size() < 10 && getFirstPassenger() instanceof Player;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int index = getPassengers().indexOf(passenger);
        if (index <= 0) {
            super.positionRider(passenger, move);
            return;
        }
        float size = getWormSize();
        Vec3 spot = pointBehind(position(), yBodyRot, (1.5 + index * 1.3) * Math.max(1f, size * 0.7f));
        move.accept(passenger, spot.x, spot.y + 1.3 * size, spot.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = Vec3.directionFromRotation(0f, getYRot() + 90f).scale(2.5 * getWormSize() + 1);
        Vec3 spot = position().add(side);
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(spot.x), (int) Math.floor(spot.z));
        return new Vec3(spot.x, y, spot.z);
    }

    @Override
    public double getPassengersRidingOffset() {
        return getWormSize() * 1.9;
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
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.2f;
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
        spawnAtLocation(new ItemStack(SandWelt.WORM_TOOTH.get(), 8 + random.nextInt(5)));
        spawnAtLocation(new ItemStack(SandWelt.RAW_WORM_MEAT.get(), Math.round((3 + random.nextInt(3)) * getWormSize())));
    }

    /** Ein fester Abschnitt des Wurms. Treffer und Klicks gehen an den Wurm weiter. */
    public static class WormPart extends PartEntity<Sandworm> {
        private final int index;

        public WormPart(Sandworm parent, int index) {
            super(parent);
            this.index = index;
            refreshDimensions();
        }

        @Override
        public EntityDimensions getDimensions(Pose pose) {
            float size = getParent().getWormSize();
            return EntityDimensions.scalable(SHAPE[index][1] * size, SHAPE[index][2] * size * 0.5f);
        }

        @Override
        public boolean canBeCollidedWith() {
            return getParent().canBeCollidedWith();
        }

        @Override
        public boolean isPickable() {
            return !getParent().isVehicle();
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            return getParent().hurt(source, amount);
        }

        @Override
        public InteractionResult interact(Player player, InteractionHand hand) {
            return getParent().interact(player, hand);
        }

        @Override
        public boolean is(Entity entity) {
            return this == entity || getParent() == entity;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        protected void defineSynchedData() {
        }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {
        }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {
        }
    }
}
