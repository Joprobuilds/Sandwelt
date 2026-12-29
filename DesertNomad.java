package de.sandwelt.entity;

import de.sandwelt.SandWelt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;
import java.util.UUID;

public class DesertNomad extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> CHILD =
            SynchedEntityData.defineId(DesertNomad.class, EntityDataSerializers.BOOLEAN);
    private boolean chief;
    private UUID leader;      // Spieler, dem dieser Nomade folgt
    private UUID challenger;  // Spieler, der den Anfuehrer herausgefordert hat

    public DesertNomad(EntityType<? extends DesertNomad> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.ATTACK_DAMAGE, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CHILD, false);
    }

    @Override
    public boolean isBaby() {
        return entityData.get(CHILD);
    }

    @Override
    public void setBaby(boolean baby) {
        entityData.set(CHILD, baby);
        refreshDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (CHILD.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    public boolean follows(Player player) {
        return player.getUUID().equals(leader);
    }

    /** Aussehen: 0-2 Krieger, 3-5 Frauen, 6-8 Maenner; aus der ID berechnet, also auf beiden Seiten gleich. */
    public int look() {
        if (hasCustomName()) return Math.floorMod(getUUID().hashCode(), 3);
        if (isBaby()) return 3 + Math.floorMod(getUUID().hashCode(), 6);
        return Math.floorMod(getUUID().hashCode(), 9);
    }

    /** 0 = Nomade, 1 = Anfuehrer, 2 = Kind */
    public int role() {
        return chief ? 1 : isBaby() ? 2 : 0;
    }

    public void applyRole(int role) {
        if (role == 1) {
            chief = true;
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SandWelt.BONE_DAGGER.get()));
            setDropChance(EquipmentSlot.MAINHAND, 0f);
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(120);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(10);
            setHealth(getMaxHealth());
            setCustomName(Component.literal("Nomaden-Anführer"));
            setCustomNameVisible(true);
        } else if (role == 2) {
            setBaby(true);
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.3) {
            @Override
            public boolean canUse() {
                return isBaby() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return !isBaby() && super.canUse();
            }
        });
        goalSelector.addGoal(3, new FollowLeaderGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return chief && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, DesertSoldier.class, true) {
            @Override
            public boolean canUse() {
                return !isBaby() && super.canUse();
            }
        });
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!chief || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            challenger = player.getUUID();
            player.displayClientMessage(Component.literal("Du hast den Anführer herausgefordert!"), false);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (challenger != null) {
            Player player = level().getPlayerByUUID(challenger);
            if (player == null || !player.isAlive() || player.isCreative() || distanceToSqr(player) > 32 * 32) {
                challenger = null;
                setTarget(null);
            } else {
                setTarget(player);
            }
        }
        if (leader != null) {
            Player player = level().getPlayerByUUID(leader);
            if (player == null) return;
            // Wer den Anfuehrer angreift oder von ihm angegriffen wird, ist ein Ziel
            LivingEntity enemy = player.getLastHurtByMob() != null ? player.getLastHurtByMob() : player.getLastHurtMob();
            if (enemy != null && enemy.isAlive() && !(enemy instanceof DesertNomad) && enemy != player
                    && distanceToSqr(enemy) < 24 * 24) {
                setTarget(enemy);
            }
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!chief || level().isClientSide || !(source.getEntity() instanceof Player player)) return;
        for (DesertNomad nomad : level().getEntitiesOfClass(DesertNomad.class, getBoundingBox().inflate(48))) {
            if (nomad != this && !nomad.isBaby() && !nomad.chief) {
                nomad.leader = player.getUUID();
                nomad.setTarget(null);
            }
        }
        player.displayClientMessage(Component.literal("Die Nomaden folgen jetzt dir!"), false);
    }

    private class FollowLeaderGoal extends Goal {
        private Player player;

        @Override
        public boolean canUse() {
            if (leader == null || getTarget() != null) return false;
            player = level().getPlayerByUUID(leader);
            return player != null && !player.isSpectator() && distanceToSqr(player) > 36;
        }

        @Override
        public void tick() {
            if (distanceToSqr(player) > 24 * 24 && player.onGround()) {
                teleportTo(player.getX() + random.nextInt(3) - 1, player.getY(), player.getZ() + random.nextInt(3) - 1);
                getNavigation().stop();
            } else if (tickCount % 10 == 0) {
                getNavigation().moveTo(player, 1.15);
            }
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        if (look() < 3) { // nur die Krieger tragen einen Dolch
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(SandWelt.BONE_DAGGER.get()));
            setDropChance(EquipmentSlot.MAINHAND, 0f);
        }
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Chief", chief);
        tag.putBoolean("Child", isBaby());
        if (leader != null) tag.putUUID("Leader", leader);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        chief = tag.getBoolean("Chief");
        setBaby(tag.getBoolean("Child"));
        if (tag.hasUUID("Leader")) leader = tag.getUUID("Leader");
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
