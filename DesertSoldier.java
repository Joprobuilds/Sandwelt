package de.sandwelt.entity;

import de.sandwelt.SandWelt;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import javax.annotation.Nullable;

public class DesertSoldier extends Monster implements RangedAttackMob {
    public DesertSoldier(EntityType<? extends DesertSoldier> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.ATTACK_DAMAGE, 2)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() {
                return !hasCannon() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 50, 20f) {
            @Override
            public boolean canUse() {
                return hasCannon() && super.canUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, DesertNomad.class, true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(
                random.nextInt(3) == 0 ? SandWelt.HAND_CANNON.get() : SandWelt.BLACK_SWORD.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (hasCannon() && random.nextFloat() < 0.1f) spawnAtLocation(new ItemStack(SandWelt.HAND_CANNON.get()));
        float roll = random.nextFloat();
        if (roll < 0.15f) {
            spawnAtLocation(new ItemStack(SandWelt.BLACK_SWORD.get()));
        } else if (roll < 0.35f) {
            Item[] armor = {SandWelt.BLACK_HELMET.get(), SandWelt.BLACK_CHEST.get(),
                    SandWelt.BLACK_LEGS.get(), SandWelt.BLACK_BOOTS.get()};
            spawnAtLocation(new ItemStack(armor[random.nextInt(armor.length)]));
        }
    }

    public boolean hasCannon() {
        return getMainHandItem().is(SandWelt.HAND_CANNON.get());
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (!(level() instanceof ServerLevel server)) return;
        shot(server, getEyePosition().add(0, -0.3, 0), target.getEyePosition());
        if (random.nextFloat() < 0.75f) target.hurt(damageSources().mobAttack(this), 5f);
    }

    private static void shot(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        int steps = (int) (way.length() * 2);
        for (int i = 2; i < steps; i++) {
            Vec3 p = from.add(way.scale(i / (double) steps));
            level.sendParticles(ParticleTypes.SMOKE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 1, 0, 0, 0, 0);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 0.8f, 1.8f);
    }

    /** Die Kanone in Spielerhand: Rechtsklick schiesst. */
    public static class HandCannon extends Item {
        public HandCannon(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel server) {
                Vec3 eye = player.getEyePosition();
                Vec3 end = server.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(32)),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
                EntityHitResult hit = ProjectileUtil.getEntityHitResult(server, player, eye, end,
                        new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e != player);
                if (hit != null) {
                    end = hit.getEntity().getEyePosition();
                    hit.getEntity().hurt(player.damageSources().playerAttack(player), 8f);
                }
                shot(server, eye.add(0, -0.3, 0), end);
                stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                player.getCooldowns().addCooldown(this, 30);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }
}
