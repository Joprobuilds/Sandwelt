package de.sandwelt.entity;

import de.sandwelt.CommonEvents;
import de.sandwelt.SandWelt;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.UUID;

public class DesertNomad extends PathfinderMob {
    // Rollen: 0 Krieger, 1 Anfuehrer, 2 Kind, 3 Frau, 4 Mann
    private static final EntityDataAccessor<Integer> ROLE =
            SynchedEntityData.defineId(DesertNomad.class, EntityDataSerializers.INT);
    // Befehle
    private static final int FOLLOW = 0, GUARD = 1, HOME = 2;

    private UUID leader;
    private UUID challenger;
    private int order = FOLLOW;
    private BlockPos post;  // Wachposten oder Stammeslager
    private BlockPos bed;
    private int campRadius = 32;
    private String squad = "";  // Hoehle, zu der der Nomade gehoert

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
        entityData.define(ROLE, 0);
    }

    public int role() {
        return entityData.get(ROLE);
    }

    private boolean fighter() {
        return role() == 0 || role() == 1 || role() == 5;
    }

    @Override
    public boolean isBaby() {
        return role() == 2;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (ROLE.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    /** Aussehen: 0-2 Krieger, 3-5 Frauen/Maedchen, 6-8 Maenner, 9-11 Jungen (ohne Bart). */
    public int look() {
        int hash = getUUID().hashCode();
        int tone = Math.floorMod(hash, 3);
        return switch (role()) {
            case 2 -> ((hash >> 4) & 1) == 0 ? 3 + tone : 9 + tone;
            case 3 -> 3 + tone;
            case 4 -> 6 + tone;
            default -> tone;
        };
    }

    public void applyRole(int role) {
        entityData.set(ROLE, role);
        refreshDimensions();
        boolean armed = role == 0 || role == 1 || role == 5;
        if (role == 5) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
            setHealth(getMaxHealth());
            setCustomName(Component.literal("Vize-Anführer"));
            setCustomNameVisible(true);
        }
        setItemSlot(EquipmentSlot.MAINHAND, armed ? new ItemStack(SandWelt.BONE_DAGGER.get()) : ItemStack.EMPTY);
        setDropChance(EquipmentSlot.MAINHAND, 0f);
        if (role == 1) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(120);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(10);
            setHealth(getMaxHealth());
            setCustomName(Component.literal("Nomaden-Anführer"));
            setCustomNameVisible(true);
        }
    }

    /** Fuer den Wurm: folgt als Krieger diesem Spieler. */
    public boolean follows(Player player) {
        return role() == 0 && order == FOLLOW && player.getUUID().equals(leader);
    }

    public void assignBed(BlockPos pos) {
        bed = pos.immutable();
    }

    /** Teleport ins Lager: verteilt im Umkreis, nicht dicht am Banner. */
    public void goHome(BlockPos banner, int radius) {
        order = HOME;
        post = banner.immutable();
        campRadius = radius;
        int spread = Math.min(radius, 40);
        int x = banner.getX() + random.nextInt(spread * 2 + 1) - spread;
        int z = banner.getZ() + random.nextInt(spread * 2 + 1) - spread;
        int y = level().hasChunk(x >> 4, z >> 4)
                ? level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) : banner.getY();
        moveNow(x + 0.5, y, z + 0.5);
    }

    public void comeTo(BlockPos pos) {
        order = FOLLOW;
        moveNow(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    private void moveNow(double x, double y, double z) {
        stopSleeping();
        stopRiding();
        setTarget(null);
        teleportTo(x, y, z);
        getNavigation().stop();
        remember();
    }

    public void join(UUID owner, String squadKey, int newOrder) {
        leader = owner;
        squad = squadKey;
        order = newOrder;
        post = blockPosition();
        setTarget(null);
        remember();
    }

    /** Befehl ueber den Vize-Anfuehrer. */
    public void obey(int newOrder, BlockPos camp, int radius) {
        order = newOrder;
        stopRiding();
        getNavigation().stop();
        campRadius = radius;
        if (newOrder == GUARD) post = blockPosition();
        if (newOrder == HOME && camp != null) post = camp;
    }

    private void remember() {
        if (leader != null && level() instanceof ServerLevel server) {
            CommonEvents.TribeData.get(server).update(getUUID(), leader, role(), squad, blockPosition());
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.3) {
            @Override
            public boolean canUse() {
                return !fighter() && super.canUse();
            }
        });
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return fighter() && super.canUse();
            }
        });
        goalSelector.addGoal(3, new OrderGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override
            public boolean canUse() {
                return (leader == null || order != GUARD) && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role() == 1 && super.canUse();
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, DesertSoldier.class, true) {
            @Override
            public boolean canUse() {
                return fighter() && super.canUse();
            }
        });
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        boolean member = player.getUUID().equals(leader);
        if (role() != 1 && !member) return super.mobInteract(player, hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;

        ItemStack held = player.getItemInHand(hand);
        if (member && held.is(SandWelt.TRIBE_BOOK.get())) {
            held.getOrCreateTag().putUUID("Nomad", getUUID());
            player.displayClientMessage(Component.literal("Ausgewählt. Klicke jetzt ein Bett mit dem Buch an."), true);
        } else if (member) {
            int next = (order + 1) % 3;
            BlockPos camp = null;
            int radius = 32;
            if (level() instanceof ServerLevel server) {
                CommonEvents.TribeData data = CommonEvents.TribeData.get(server);
                camp = data.camp(leader);
                radius = data.radius(leader);
                if (role() == 5) data.command(server, leader, squad, next, camp, radius);
            }
            obey(next, camp, radius);
            String text = next == GUARD ? "Ich bleibe hier und halte Wache." : next == FOLLOW ? "Ich folge dir."
                    : camp == null ? "Stelle erst ein Stammes-Banner auf." : "Zurück ins Lager.";
            if (role() == 5) text = "Trupp: " + text;
            player.displayClientMessage(Component.literal(text), true);
        } else {
            challenger = player.getUUID();
            player.displayClientMessage(Component.literal("Du hast den Anführer herausgefordert!"), false);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean isImmobile() {
        return isSleeping() || super.isImmobile();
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
        if (leader == null || !fighter()) return;
        Player player = level().getPlayerByUUID(leader);
        if (player == null) return;
        LivingEntity enemy = player.getLastHurtByMob() != null ? player.getLastHurtByMob() : player.getLastHurtMob();
        if (enemy != null && enemy.isAlive() && !(enemy instanceof DesertNomad) && enemy != player
                && distanceToSqr(enemy) < 24 * 24) {
            setTarget(enemy);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (tickCount % 40 == 0) remember();
        // Nachts ins zugewiesene Bett
        boolean night = !level().isDay();
        if (isSleeping()) {
            if (!night || getTarget() != null) stopSleeping();
        } else if (bed != null && night && getTarget() == null && !isPassenger()
                && (order != FOLLOW || leader == null) && tickCount % 20 == 0
                && level().isLoaded(bed) && level().getBlockState(bed).getBlock() instanceof BedBlock) {
            if (distanceToSqr(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5) < 6) {
                getNavigation().stop();
                startSleeping(bed);
            } else {
                getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 1.0);
            }
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel server)) return;
        CommonEvents.TribeData tribe = CommonEvents.TribeData.get(server);
        tribe.remove(getUUID());
        if (leader != null && role() != 1) tribe.died(leader, role(), squad, server.getGameTime());
        if (role() != 1 || !(source.getEntity() instanceof Player player)) return;
        CommonEvents.WarData.get(server).conquer(getBlockX(), getBlockZ());
        String cave = getBlockX() + "," + getBlockZ();
        for (DesertNomad nomad : server.getEntitiesOfClass(DesertNomad.class, getBoundingBox().inflate(48))) {
            if (nomad == this || nomad.role() == 1) continue;
            // Krieger und Vize folgen, alle anderen bleiben in der Hoehle
            nomad.join(player.getUUID(), cave, nomad.fighter() ? FOLLOW : GUARD);
        }
        player.displayClientMessage(Component.literal("Die Höhle gehört jetzt zu deinem Stamm!"), false);
    }

    private class OrderGoal extends Goal {
        OrderGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (leader == null || getTarget() != null || isPassenger() || isSleeping()) return false;
            if (order == FOLLOW) {
                Player player = level().getPlayerByUUID(leader);
                return player != null && !player.isSpectator() && distanceToSqr(player) > 36;
            }
            double limit = order == GUARD ? 4 : (double) campRadius * campRadius;
            return post != null && distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) > limit
                    && !(bed != null && !level().isDay());
        }

        @Override
        public void tick() {
            if (order == FOLLOW) {
                Player player = level().getPlayerByUUID(leader);
                if (player == null) return;
                if (distanceToSqr(player) > 24 * 24 && player.onGround()) {
                    teleportTo(player.getX() + random.nextInt(3) - 1, player.getY(), player.getZ() + random.nextInt(3) - 1);
                    getNavigation().stop();
                } else if (tickCount % 10 == 0) {
                    getNavigation().moveTo(player, 1.15);
                }
            } else if (tickCount % 10 == 0) {
                getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 1.0);
            }
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data, tag);
        applyRole(0);
        return result;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Role", role());
        tag.putInt("Order", order);
        tag.putString("Squad", squad);
        tag.putInt("Camp", campRadius);
        if (leader != null) tag.putUUID("Leader", leader);
        if (post != null) tag.putLong("Post", post.asLong());
        if (bed != null) tag.putLong("Bed", bed.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int role = tag.getInt("Role");
        if (!tag.contains("Role")) { // Nomaden aus frueheren Versionen
            role = tag.getBoolean("Chief") ? 1 : tag.getBoolean("Child") ? 2 : 0;
        }
        entityData.set(ROLE, role);
        refreshDimensions();
        order = tag.getInt("Order");
        squad = tag.getString("Squad");
        if (tag.contains("Camp")) campRadius = tag.getInt("Camp");
        if (tag.hasUUID("Leader")) leader = tag.getUUID("Leader");
        if (tag.contains("Post")) post = BlockPos.of(tag.getLong("Post"));
        if (tag.contains("Bed")) bed = BlockPos.of(tag.getLong("Bed"));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
