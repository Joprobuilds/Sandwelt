package de.sandwelt;

import com.mojang.serialization.MapCodec;
import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.entity.PartEntity;
import net.minecraftforge.event.level.BlockEvent;
import java.util.UUID;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CommonEvents {
    static final int BASE = 92;
    static final int CITY = 150;    // halbe Stadtbreite
    static final int PALACE = 52;   // halbe Palastbreite

    static int nearest(int value, int size, int offset) {
        return Math.floorDiv(value - offset + size / 2, size) * size + offset;
    }

    static int cityDistance(int x, int z) {
        return Math.max(Math.abs(x - nearest(x, 1536, 384)), Math.abs(z - nearest(z, 1536, 384)));
    }

    /** Mittelpunkt der naechsten Erntemaschine oder null, wenn dort die Stadt ist. */
    static int[] harvesterNear(int x, int z) {
        int hx = nearest(x, 768, -256), hz = nearest(z, 768, 192);
        return cityDistance(hx, hz) < 240 ? null : new int[]{hx, hz};
    }

    private static final Map<String, int[]> CAVES = new ConcurrentHashMap<>();

    /** Sucht in einem 256er-Feld eine vorhandene Klippe. Leeres Ergebnis: keine gefunden. */
    static int[] caveSite(ServerLevel level, int cellX, int cellZ) {
        String key = level.getSeed() + ":" + cellX + ":" + cellZ;
        int[] site = CAVES.get(key);
        if (site != null) return site;
        site = new int[0];
        Random random = new Random(level.getSeed() ^ (cellX * 341873128712L + cellZ * 132897987541L));
        search:
        for (int i = 0; i < 30; i++) {
            int x = cellX * 256 + 40 + random.nextInt(176);
            int z = cellZ * 256 + 40 + random.nextInt(176);
            if (cityDistance(x, z) < 240) continue;
            int[] h = harvesterNear(x, z);
            if (h != null && Math.abs(h[0] - x) < 90 && Math.abs(h[1] - z) < 90) continue;
            int[][] checks = {{0, 0}, {14, 0}, {-14, 0}, {0, 14}, {0, -14}};
            for (int[] c : checks) {
                int height = level.getChunkSource().getGenerator().getBaseHeight(x + c[0], z + c[1],
                        Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
                if (height < 110) continue search;
            }
            site = new int[]{x, z};
            break;
        }
        CAVES.put(key, site);
        return site;
    }

    /** Sorgt im Gelaende-Generator fuer ebenen Boden unter Stadt und Erntemaschinen. */
    public record CityMask() implements DensityFunction.SimpleFunction {
        public static final KeyDispatchDataCodec<CityMask> CODEC =
                KeyDispatchDataCodec.of(MapCodec.unit(new CityMask()));

        private static double fade(double distance, double full, double none) {
            double t = Math.max(0, Math.min(1, (none - distance) / (none - full)));
            return t * t * (3 - 2 * t);
        }

        @Override
        public double compute(DensityFunction.FunctionContext context) {
            int x = context.blockX(), z = context.blockZ();
            double mask = fade(cityDistance(x, z), CITY + 36, CITY + 90);
            int[] h = harvesterNear(x, z);
            if (h != null) {
                mask = Math.max(mask, fade(Math.max(Math.abs(x - h[0]), Math.abs(z - h[1])), 30, 60));
            }
            return mask;
        }

        @Override public double minValue() { return 0; }
        @Override public double maxValue() { return 1; }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
    }

    @Mod.EventBusSubscriber(modid = SandWelt.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModBus {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            event.put(SandWelt.SOLDIER.get(), DesertSoldier.createAttributes().build());
            event.put(SandWelt.NOMAD.get(), DesertNomad.createAttributes().build());
            event.put(SandWelt.SANDWORM.get(), Sandworm.createAttributes().build());
            event.put(SandWelt.ORNITHOPTER.get(), Ornithopter.createAttributes().build());
            event.put(SandWelt.WARLORD.get(), Warlord.createAttributes().build());
            event.put(SandWelt.BABY_WORM.get(), BabyWorm.createAttributes().build());
        }

        @SubscribeEvent
        public static void spawnRules(SpawnPlacementRegisterEvent event) {
            event.register(SandWelt.SOLDIER.get(), SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkAnyLightMonsterSpawnRules,
                    SpawnPlacementRegisterEvent.Operation.REPLACE);
            event.register(SandWelt.NOMAD.get(), SpawnPlacements.Type.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules,
                    SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }

    private record Slot(EntityType<? extends Mob> type, int x, int y, int z, int role) {
        Slot(EntityType<? extends Mob> type, int x, int y, int z) {
            this(type, x, y, z, 0);
        }
        // y = 0 bedeutet: auf die Oberflaeche setzen
    }

    @Mod.EventBusSubscriber(modid = SandWelt.ID)
    public static class ForgeBus {
        // Gruppen, die bereits da sind. Sie werden erst neu, wenn alle Spieler weg waren.
        private static final Set<String> ACTIVE = new HashSet<>();

        @SubscribeEvent
        public static void citySoldierDied(LivingDeathEvent event) {
            if (!(event.getEntity() instanceof DesertSoldier soldier)
                    || !(soldier.level() instanceof ServerLevel level)) return;
            String city = soldier.getPersistentData().getString("SandCity");
            if (city.isEmpty()) return;
            WarData data = WarData.get(level);
            data.soldiers.remove(city + "|" + soldier.getUUID());
            data.setDirty();
            long left = data.soldiers.stream().filter(s -> s.startsWith(city + "|")).count();
            long sectors = data.visited.stream().filter(s -> s.startsWith(city + ",")).count();
            String text = left > 0 ? "Noch " + left + " Soldaten in der Stadt" : "Sucht die übrigen Stadtviertel ab";
            if (left > 0 || sectors < 16) {
                if (event.getSource().getEntity() instanceof Player player) {
                    player.displayClientMessage(Component.literal(text), true);
                }
                return;
            }
            if (!data.visited.add("won" + city)) return;
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(soldier) > 350 * 350) continue;
                player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§6Die Stadt ist erobert!")));
                player.sendSystemMessage(Component.literal("§6Alle Soldaten sind besiegt. Arrakeen ist befreit!"));
                player.playNotifySound(SoundEvents.RAID_HORN.value(), SoundSource.MASTER, 1f, 1f);
                player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 1f, 1f);
                level.sendParticles(player, ParticleTypes.TOTEM_OF_UNDYING, true,
                        player.getX(), player.getY() + 3, player.getZ(), 300, 5, 3, 5, 0.4);
            }
        }

        // ===== Kristallstaub-Sucht =====
        @SubscribeEvent
        public static void addiction(TickEvent.PlayerTickEvent event) {
            Player player = event.player;
            if (event.phase != TickEvent.Phase.END || player.level().isClientSide || player.tickCount % 40 != 0) return;
            CompoundTag tag = player.getPersistentData();
            if (tag.getBoolean("SandLife")) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, true, false));
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400, 0, true, false));
                return;
            }
            if (!tag.getBoolean("SandAddicted") || player.isCreative() || player.isSpectator()) return;
            int left = tag.getInt("SandTimer") - 40;
            tag.putInt("SandTimer", Math.max(0, left));
            if (left == 6000) player.displayClientMessage(Component.literal("Du verlangst nach Kristallstaub..."), false);
            if (left <= 0 && player.getHealth() > 2f) {
                player.displayClientMessage(Component.literal("Entzug! Nimm Kristallstaub."), true);
                player.hurt(player.damageSources().magic(), Math.min(1f, player.getHealth() - 2f));
            }
        }

        @SubscribeEvent
        public static void sandDrop(BlockEvent.BreakEvent event) {
            if (!(event.getLevel() instanceof ServerLevel level) || event.getPlayer().isCreative()) return;
            if (event.getState().is(Blocks.SAND) && level.random.nextFloat() < 0.05f) {
                Block.popResource(level, event.getPos(), new ItemStack(SandWelt.IMPURE_DUST.get()));
            }
        }

        @SubscribeEvent
        public static void tribeSummon(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END) TribeData.tickSummons(event.getServer());
        }

        @SubscribeEvent
        public static void thirst(TickEvent.PlayerTickEvent event) {
            Player player = event.player;
            if (event.phase != TickEvent.Phase.END || player.level().isClientSide) return;
            if (player.tickCount % 40 != 0 || player.level().dimension() != SandWelt.DESERT_PLANET) return;
            if (player.isCreative() || player.isSpectator()) return;

            boolean fullSuit = player.getItemBySlot(EquipmentSlot.HEAD).is(SandWelt.SUIT_HELMET.get())
                    && player.getItemBySlot(EquipmentSlot.CHEST).is(SandWelt.SUIT_CHEST.get())
                    && player.getItemBySlot(EquipmentSlot.LEGS).is(SandWelt.SUIT_LEGS.get())
                    && player.getItemBySlot(EquipmentSlot.FEET).is(SandWelt.SUIT_BOOTS.get());
            if (!fullSuit) player.hurt(player.damageSources().dryOut(), 1f);
        }

        @SubscribeEvent
        public static void safeOnWorm(LivingAttackEvent event) {
            if (event.getEntity() instanceof Player player && player.getVehicle() instanceof Sandworm) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void stopped(ServerStoppedEvent event) {
            ACTIVE.clear();
            CAVES.clear();
        }

        @SubscribeEvent
        public static void troops(TickEvent.LevelTickEvent event) {
            if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
            if (level.dimension() != SandWelt.DESERT_PLANET || level.getGameTime() % 40 != 0) return;
            Set<String> close = new HashSet<>();
            for (ServerPlayer player : level.players()) {
                int px = player.getBlockX(), pz = player.getBlockZ();
                city(level, px, pz, close);
                warlord(level, px, pz);
                pads(level, px, pz, close);
                harvester(level, px, pz, close);
                caves(level, px, pz, close);
                patrols(level, px, pz, close);
            }
            // Wer die Gegend verlassen hat, gibt die Gruppe wieder frei
            ACTIVE.retainAll(close);
        }

        /** range = ab hier erscheinen sie, away = erst ab hier gilt die Gegend als verlassen. */
        private static void group(ServerLevel level, String key, int px, int pz, int x, int z,
                                  int range, int away, int radius, List<Slot> slots, Set<String> close) {
            double distance = Math.hypot(px - x, pz - z);
            if (distance > away) return;
            close.add(key);
            if (distance > range || ACTIVE.contains(key)) return;
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    ChunkPos chunk = new ChunkPos(new BlockPos(x + ox * radius / 2, 0, z + oz * radius / 2));
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                }
            }
            AABB area = new AABB(x - radius, -64, z - radius, x + radius, 320, z + radius);
            Map<String, Integer> present = new HashMap<>();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, area)) {
                int role = mob instanceof DesertNomad nomad ? nomad.role() : 0;
                present.merge(mob.getType().getDescriptionId() + role, 1, Integer::sum);
            }

            WarData data = WarData.get(level);
            boolean seen = data.visited.contains(key);
            boolean city = key.startsWith("city");
            String cityKey = city ? key.split(",")[0] + "," + key.split(",")[1] : "";
            for (Slot slot : slots) {
                if (city && slot.type() == SandWelt.SOLDIER.get() && data.visited.contains("won" + cityKey)) continue;
                // Unterworfene Hoehlen bekommen keine neuen Nomaden
                if (slot.type() == SandWelt.NOMAD.get() && data.conqueredNear(slot.x(), slot.z())) continue;
                // Kriegsherr tot: in schon besuchten Gegenden kommen keine Soldaten zurueck
                if (seen && slot.type() == SandWelt.SOLDIER.get() && data.pacified(slot.x(), slot.z())) continue;
                String kind = slot.type().getDescriptionId() + slot.role();
                int have = present.getOrDefault(kind, 0);
                if (have > 0) {
                    present.put(kind, have - 1);
                    continue;
                }
                if (!level.hasChunk(slot.x() >> 4, slot.z() >> 4)) continue;
                int y = slot.y() != 0 ? slot.y()
                        : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, slot.x(), slot.z());
                Mob mob = slot.type().create(level);
                if (mob == null) continue;
                mob.moveTo(slot.x() + 0.5, y, slot.z() + 0.5, 0f, 0f);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()),
                        MobSpawnType.STRUCTURE, null, null);
                mob.setPersistenceRequired();
                if (mob instanceof DesertNomad nomad) nomad.applyRole(slot.role());
                if (city && slot.type() == SandWelt.SOLDIER.get()) {
                    mob.getPersistentData().putString("SandCity", cityKey);
                    data.soldiers.add(cityKey + "|" + mob.getUUID());
                    data.setDirty();
                }
                level.addFreshEntity(mob);
            }
            ACTIVE.add(key);
            if (data.visited.add(key)) data.setDirty();
        }

        private static void pads(ServerLevel level, int px, int pz, Set<String> close) {
            int cx = nearest(px, 1536, 384), cz = nearest(pz, 1536, 384);
            int z = cz + CITY + 20;
            List<Slot> slots = new ArrayList<>();
            slots.add(new Slot(SandWelt.ORNITHOPTER.get(), cx - 20, BASE + 1, z));
            slots.add(new Slot(SandWelt.ORNITHOPTER.get(), cx + 20, BASE + 1, z));
            group(level, "pads" + cx + "," + cz, px, pz, cx, z, 110, 200, 40, slots, close);
        }

        private static void warlord(ServerLevel level, int px, int pz) {
            int cx = nearest(px, 1536, 384), cz = nearest(pz, 1536, 384);
            if (Math.hypot(px - cx, pz - cz) > 90) return;
            BlockPos throne = new BlockPos(cx, BASE + 1, cz - 20);
            WarData data = WarData.get(level);
            String key = cx + "," + cz;
            if (data.bosses.contains(key) || !level.areEntitiesLoaded(new ChunkPos(throne).toLong())) return;
            Warlord boss = SandWelt.WARLORD.get().create(level);
            if (boss == null) return;
            boss.moveTo(cx + 0.5, BASE + 1, cz - 19.5, 0f, 0f);
            boss.setPersistenceRequired();
            level.addFreshEntity(boss);
            data.bosses.add(key);
            data.setDirty();
        }

        /** Stadt in vier Vierteln: jedes dritte Haus hat einen Soldaten und einen Dorfbewohner. */
        private static void city(ServerLevel level, int px, int pz, Set<String> close) {
            int cx = nearest(px, 1536, 384), cz = nearest(pz, 1536, 384);
            if (Math.abs(px - cx) > 400 || Math.abs(pz - cz) > 400) return;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    for (int bi = 0; bi < 2; bi++) {
                        for (int bj = 0; bj < 2; bj++) {
                            List<Slot> slots = new ArrayList<>();
                            for (int i = bi * 6; i < Math.min(11, bi * 6 + 6); i++) {
                                for (int j = bj * 6; j < Math.min(11, bj * 6 + 6); j++) {
                                    House h = house(level.getSeed(), cx, cz, sx, sz, i, j);
                                    if (h == null || h.type() >= 7 || Math.floorMod(i + j * 2, 3) != 0) continue;
                                    int u = 4 + 12 * i + h.u0() + h.w() / 2;
                                    int v = 4 + 12 * j + h.v0();
                                    slots.add(new Slot(SandWelt.SOLDIER.get(), cx + sx * u, BASE + 1, cz + sz * (v - 1)));
                                    slots.add(new Slot(EntityType.VILLAGER, cx + sx * u, BASE + 1, cz + sz * (v + h.d() / 2)));
                                }
                            }
                            if (bi == 0 && bj == 0) { // Palastwache
                                slots.add(new Slot(SandWelt.SOLDIER.get(), cx + sx * 6, BASE + 1, cz + sz * 20));
                                slots.add(new Slot(SandWelt.SOLDIER.get(), cx + sx * 7, BASE + 1, cz + sz * 44));
                            }
                            group(level, "city" + cx + "," + cz + "," + sx + "," + sz + "," + bi + bj, px, pz,
                                    cx + sx * (40 + bi * 72), cz + sz * (40 + bj * 72), 180, 270, 48, slots, close);
                        }
                    }
                }
            }
        }

        private static void harvester(ServerLevel level, int px, int pz, Set<String> close) {
            int[] h = harvesterNear(px, pz);
            if (h == null) return;
            List<Slot> slots = new ArrayList<>();
            for (int i = -1; i <= 1; i++) {
                slots.add(new Slot(SandWelt.SOLDIER.get(), h[0] + i * 10, BASE + 1, h[1] + 13));
                slots.add(new Slot(SandWelt.SOLDIER.get(), h[0] + i * 10, BASE + 1, h[1] - 13));
            }
            for (int i = -1; i <= 1; i += 2) {
                slots.add(new Slot(SandWelt.SOLDIER.get(), h[0] + i * 6, BASE + 5, h[1] + 4));
                slots.add(new Slot(SandWelt.SOLDIER.get(), h[0] + i * 6, BASE + 5, h[1] - 4));
            }
            group(level, "harvester" + h[0] + "," + h[1], px, pz, h[0], h[1], 96, 160, 48, slots, close);
        }

        private static void caves(ServerLevel level, int px, int pz, Set<String> close) {
            int cellX = Math.floorDiv(px, 256), cellZ = Math.floorDiv(pz, 256);
            for (int i = cellX - 1; i <= cellX + 1; i++) {
                for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                    int[] c = caveSite(level, i, j);
                    if (c.length == 0) continue;
                    List<Slot> slots = new ArrayList<>();
                    int[] roles = {0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 3, 3, 3, 3, 4, 4, 4, 2, 2, 2, 2, 2, 2, 5};
                    for (int n = 0; n < roles.length; n++) {
                        int nx = c[0] - 10 + (n % 6) * 4;
                        int nz = c[1] - 7 + (n / 6) * 4 + 1;
                        slots.add(new Slot(SandWelt.NOMAD.get(), nx, 97, nz, roles[n]));
                    }
                    group(level, "cave" + i + "," + j, px, pz, c[0], c[1], 90, 160, 48, slots, close);
                }
            }
        }

        private static void patrols(ServerLevel level, int px, int pz, Set<String> close) {
            int cellX = Math.floorDiv(px, 384), cellZ = Math.floorDiv(pz, 384);
            for (int i = cellX - 1; i <= cellX + 1; i++) {
                for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                    Random random = new Random(level.getSeed() + i * 49632L + j * 325176L);
                    int x = i * 384 + 60 + random.nextInt(264);
                    int z = j * 384 + 60 + random.nextInt(264);
                    int[] h = harvesterNear(x, z);
                    if (cityDistance(x, z) < CITY + 90 || (h != null && Math.hypot(h[0] - x, h[1] - z) < 100)) continue;
                    List<Slot> slots = new ArrayList<>();
                    for (int n = 0; n < 10; n++) {
                        slots.add(new Slot(SandWelt.SOLDIER.get(), x + (n % 5) * 2, 0, z + (n / 5) * 3));
                    }
                    group(level, "patrol" + i + "," + j, px, pz, x, z, 96, 160, 64, slots, close);
                }
            }
        }
    }

    /** Bauplan eines Grundstuecks. type 7 = freier Platz. */
    record House(int u0, int v0, int w, int d, int height, int type, int hash) {
    }

    static House house(long seed, int cx, int cz, int sx, int sz, int i, int j) {
        if (i >= 11 || j >= 11 || (i < 4 && j < 4)) return null;
        if (sx != sz && i >= 7 && i <= 10 && j >= 1 && j <= 4) return null; // Platz fuer die Fabriken
        Random random = new Random(seed ^ (cx * 341873128712L + cz * 132897987541L
                + (sx + 2) * 7919L + (sz + 5) * 104729L + i * 1299709L + j * 15485863L));
        random.nextInt();
        int w = 7 + random.nextInt(4);
        int d = 7 + random.nextInt(4);
        int u0 = 1 + random.nextInt(Math.max(1, 11 - w)); // Spalte 0 bleibt fuer Laternen frei
        int v0 = 1 + random.nextInt(Math.max(1, 11 - d));
        int type = random.nextInt(8);
        int height = random.nextInt(3) == 0 ? 9 : 5 + random.nextInt(2);
        if (i == 0 && sz > 0) return null; // Freiraum um die Palmenallee
        if (i == 4 && j < 4) { // Abstand zum Palast
            u0 = 3;
            w = Math.min(w, 9);
        }
        if (j == 4 && i < 4) {
            v0 = 3;
            d = Math.min(d, 8);
        }
        int hash = random.nextInt(10000);
        if (type == 7 && hash % 4 == 3) type = hash % 7; // statt Kakteengarten ein Haus
        return new House(u0, v0, w, d, height, type, hash);
    }

    /** Kampfgleiter: steht auf seinen Kufen, bis ein Spieler einsteigt und ihn fliegt. */
    public static class Ornithopter extends PathfinderMob implements PlayerRideableJumping {
        private int rocketCooldown;
        private int boost;

        private boolean boosted() {
            return entityData.get(BOOST);
        }

        private static final EntityDataAccessor<Boolean> BOOST =
                SynchedEntityData.defineId(Ornithopter.class, EntityDataSerializers.BOOLEAN);

        @Override
        protected void defineSynchedData() {
            super.defineSynchedData();
            entityData.define(BOOST, false);
        }

        // Leertaste: Minecraft meldet sie wie einen Pferdesprung an das Fahrzeug
        @Override
        public void onPlayerJump(int power) {
        }

        @Override
        public boolean canJump() {
            return isVehicle();
        }

        @Override
        public void handleStartJump(int power) {
            if (rocketCooldown > 0 || !(getControllingPassenger() instanceof Player pilot)) return;
            rocketCooldown = 25;
            Vec3 look = pilot.getLookAngle();
            Vec3 side = Vec3.directionFromRotation(0f, pilot.getYRot() + 90f).scale(3.5);
            for (int s = -1; s <= 1; s += 2) {
                Rocket rocket = SandWelt.ROCKET.get().create(level());
                if (rocket == null) continue;
                Vec3 from = position().add(look.scale(5)).add(side.scale(s)).add(0, 2.0, 0);
                rocket.setPos(from.x, from.y, from.z);
                rocket.setOwner(pilot);
                rocket.setDeltaMovement(look.scale(1.5));
                rocket.xPower = look.x * 0.15;
                rocket.yPower = look.y * 0.15;
                rocket.zPower = look.z * 0.15;
                level().addFreshEntity(rocket);
            }
            playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 3f, 0.7f);
        }

        @Override
        public void handleStopJump() {
        }

        public Ornithopter(EntityType<? extends Ornithopter> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40);
        }

        @Override
        protected void registerGoals() {
        }

        @Override
        protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(SandWelt.FUEL.get())) {
                if (!level().isClientSide) {
                    held.shrink(1);
                    boost = 2400;
                    entityData.set(BOOST, true);
                    player.displayClientMessage(Component.literal("Turbo für 2 Minuten!"), true);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (getPassengers().size() >= 3 || player.isShiftKeyDown()) return InteractionResult.PASS;
            if (!level().isClientSide) player.startRiding(this);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public LivingEntity getControllingPassenger() {
            return getFirstPassenger() instanceof Player player ? player : null;
        }

        @Override
        protected boolean canAddPassenger(Entity passenger) {
            return passenger instanceof Player && getPassengers().size() < 3;
        }

        @Override
        protected void positionRider(Entity passenger, Entity.MoveFunction move) {
            int seat = getPassengers().indexOf(passenger);
            Vec3 back = Vec3.directionFromRotation(0f, getYRot()).scale(-1.6 * Math.max(0, seat));
            move.accept(passenger, getX() + back.x,
                    getY() + getPassengersRidingOffset() + passenger.getMyRidingOffset(), getZ() + back.z);
        }

        @Override
        public double getPassengersRidingOffset() {
            return 4.0; // hoch genug, damit die Kamera ueber den Rumpf blickt
        }

        @Override
        public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
            Vec3 side = Vec3.directionFromRotation(0f, getYRot() + 90f).scale(4.5);
            return position().add(side.x, 0.2, side.z);
        }

        @Override
        public AABB getBoundingBoxForCulling() {
            return getBoundingBox().inflate(9);
        }

        @Override
        public void tick() {
            super.tick();
            setNoGravity(isVehicle());
            if (rocketCooldown > 0) rocketCooldown--;
            if (!level().isClientSide && boost > 0 && --boost == 0) entityData.set(BOOST, false);
            if (isVehicle() && !onGround() && tickCount % 5 == 0) {
                playSound(SoundEvents.PHANTOM_FLAP, 0.8f, 1.8f);
            }
        }

        @Override
        public void travel(Vec3 input) {
            Vec3 motion = getDeltaMovement();
            if (getControllingPassenger() instanceof Player pilot) {
                // W fliegt in Blickrichtung (auch hoch und runter), ohne Taste schwebt er
                float yaw = pilot.getYRot();
                setYRot(yaw);
                yRotO = yBodyRot = yHeadRot = yaw;
                float forward = pilot.zza > 0 ? 1f : pilot.zza < 0 ? -0.4f : 0f;
                motion = motion.scale(0.86).add(pilot.getLookAngle().scale(forward * (boosted() ? 0.32 : 0.17)));
                if (onGround() && motion.y < 0) motion = new Vec3(motion.x * 0.8, 0, motion.z * 0.8);
            } else {
                motion = new Vec3(motion.x * 0.6, onGround() ? 0 : Math.max(-0.5, motion.y - 0.05), motion.z * 0.6);
            }
            setDeltaMovement(motion);
            // Etwas Druck nach unten, damit das Spiel den Boden erkennt
            move(MoverType.SELF, motion.y == 0 ? motion.add(0, -0.04, 0) : motion);
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return !source.isCreativePlayer() && !source.is(DamageTypes.GENERIC_KILL);
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
            return false;
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        public boolean canBeCollidedWith() {
            return isAlive();
        }

        @Override
        public boolean removeWhenFarAway(double distance) {
            return false;
        }
    }

    /** Merkt sich, wo der Kriegsherr schon erschienen und wo er gefallen ist. */
    public static class WarData extends SavedData {
        final Set<String> bosses = new HashSet<>();
        final Set<String> deaths = new HashSet<>();
        final Set<String> visited = new HashSet<>();
        final Set<String> conquered = new HashSet<>();
        final Set<String> soldiers = new HashSet<>();

        public void conquer(int x, int z) {
            if (conquered.add(x + "," + z)) setDirty();
        }

        boolean conqueredNear(int x, int z) {
            for (String cave : conquered) {
                String[] p = cave.split(",");
                if (Math.hypot(x - Integer.parseInt(p[0]), z - Integer.parseInt(p[1])) <= 60) return true;
            }
            return false;
        }

        public static WarData get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(WarData::load, WarData::new, "sandwelt_war");
        }

        private static WarData load(CompoundTag tag) {
            WarData data = new WarData();
            read(tag, "bosses", data.bosses);
            read(tag, "deaths", data.deaths);
            read(tag, "visited", data.visited);
            read(tag, "conquered", data.conquered);
            read(tag, "soldiers", data.soldiers);
            return data;
        }

        private static void read(CompoundTag tag, String name, Set<String> target) {
            ListTag list = tag.getList(name, Tag.TAG_STRING);
            for (int i = 0; i < list.size(); i++) target.add(list.getString(i));
        }

        private static ListTag write(Set<String> source) {
            ListTag list = new ListTag();
            for (String text : source) list.add(StringTag.valueOf(text));
            return list;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.put("bosses", write(bosses));
            tag.put("deaths", write(deaths));
            tag.put("visited", write(visited));
            tag.put("conquered", write(conquered));
            tag.put("soldiers", write(soldiers));
            return tag;
        }

        boolean pacified(int x, int z) {
            for (String death : deaths) {
                String[] p = death.split(",");
                if (Math.hypot(x - Integer.parseInt(p[0]), z - Integer.parseInt(p[1])) <= 500) return true;
            }
            return false;
        }
    }

    /** Der Schwebende Kriegsherr. */
    public static class Warlord extends Monster {
        private final ServerBossEvent bossBar = new ServerBossEvent(
                Component.translatable("entity.sandwelt.warlord"),
                BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        private int cooldown = 60;

        public Warlord(EntityType<? extends Warlord> type, Level level) {
            super(type, level);
            xpReward = 150;
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Monster.createMonsterAttributes()
                    .add(Attributes.MAX_HEALTH, 300)
                    .add(Attributes.ARMOR, 8)
                    .add(Attributes.ATTACK_DAMAGE, 12)
                    .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                    .add(Attributes.MOVEMENT_SPEED, 0.19)
                    .add(Attributes.FOLLOW_RANGE, 40);
        }

        @Override
        public AABB getBoundingBoxForCulling() {
            return getBoundingBox().inflate(2.5);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16f));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            bossBar.setProgress(getHealth() / getMaxHealth());
            if (cooldown > 0) cooldown--;
            LivingEntity target = getTarget();
            if (cooldown > 0 || target == null || distanceToSqr(target) > 24 * 24 || !hasLineOfSight(target)) return;
            cooldown = 70;
            ServerLevel server = (ServerLevel) level();
            Vec3 from = position().add(0, 2.4, 0);
            Vec3 way = target.getEyePosition().subtract(from);
            for (int i = 2; i < 24; i++) {
                Vec3 p = from.add(way.scale(i / 24.0));
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 6, 0.1, 0.1, 0.1, 0);
                server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            playSound(SoundEvents.WARDEN_SONIC_BOOM, 2f, 1.3f);
            if (target.hurt(damageSources().mobAttack(this), 10f)) {
                target.knockback(1.2, getX() - target.getX(), getZ() - target.getZ());
                target.hurtMarked = true;
            }
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) { // Schwebe-Funken
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX() + (random.nextDouble() - 0.5),
                        getY() + 0.1, getZ() + (random.nextDouble() - 0.5), 0, -0.02, 0);
            }
        }

        @Override
        public void die(DamageSource source) {
            super.die(source);
            if (level() instanceof ServerLevel server) {
                WarData data = WarData.get(server);
                if (data.deaths.add(getBlockX() + "," + getBlockZ())) data.setDirty();
            }
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
            return false;
        }

        @Override
        protected boolean shouldDespawnInPeaceful() {
            return false;
        }

        @Override
        public boolean removeWhenFarAway(double distance) {
            return false;
        }

        @Override
        public void startSeenByPlayer(ServerPlayer player) {
            super.startSeenByPlayer(player);
            bossBar.addPlayer(player);
        }

        @Override
        public void stopSeenByPlayer(ServerPlayer player) {
            super.stopSeenByPlayer(player);
            bossBar.removePlayer(player);
        }
    }

    /** Baut Stadt, Hoehlen und Erntemaschinen. Jeder Chunk zeichnet nur seinen eigenen Ausschnitt. */
    public static class WorldFeature extends Feature<NoneFeatureConfiguration> {
        public WorldFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            int x0 = context.origin().getX() & ~15;
            int z0 = context.origin().getZ() & ~15;

            List<int[]> caves = new ArrayList<>();
            for (int i = Math.floorDiv(x0, 256) - 1; i <= Math.floorDiv(x0, 256) + 1; i++) {
                for (int j = Math.floorDiv(z0, 256) - 1; j <= Math.floorDiv(z0, 256) + 1; j++) {
                    int[] c = caveSite(level.getLevel(), i, j);
                    if (c.length > 0 && Math.abs(c[0] - x0) < 70 && Math.abs(c[1] - z0) < 70) caves.add(c);
                }
            }

            for (int x = x0; x < x0 + 16; x++) {
                for (int z = z0; z < z0 + 16; z++) {
                    if (cityDistance(x, z) <= CITY) {
                        city(level, x, z, x - nearest(x, 1536, 384), z - nearest(z, 1536, 384));
                        continue;
                    }
                    int ox = Math.abs(x - nearest(x, 1536, 384)) - 20;
                    int oz = z - nearest(z, 1536, 384) - (CITY + 20);
                    int pad = Math.max(Math.abs(ox), Math.abs(oz));
                    if (pad <= 8) {
                        prepare(level, x, z, 30);
                        set(level, x, BASE, z, (pad == 7 || pad <= 1 ? SandWelt.DARK_METAL : SandWelt.SAND_CONCRETE)
                                .get().defaultBlockState());
                        if (pad == 8 && Math.abs(ox) == 8 && Math.abs(oz) == 8) {
                            set(level, x, BASE + 1, z, Blocks.LANTERN.defaultBlockState());
                        }
                        continue;
                    }
                    int[] h = harvesterNear(x, z);
                    if (h != null && Math.abs(x - h[0]) <= 23 && Math.abs(z - h[1]) <= 12) {
                        harvester(level, x, z, x - h[0], z - h[1]);
                        continue;
                    }
                    for (int[] c : caves) cave(level, x, z, x - c[0], z - c[1]);
                }
            }
            if (cityDistance(x0, z0) > CITY + 50) {
                RandomSource random = context.random();
                if (random.nextInt(9) == 0) oil(level, x0 + 4 + random.nextInt(8), z0 + 4 + random.nextInt(8), random.nextInt(3) == 0);
                if (random.nextInt(45) == 0) {
                    int x = x0 + 8, z = z0 + 8;
                    BabyWorm worm = SandWelt.BABY_WORM.get().create(level.getLevel());
                    if (worm != null) {
                        worm.moveTo(x + 0.5, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), z + 0.5, 0f, 0f);
                        worm.setPersistenceRequired();
                        level.addFreshEntity(worm);
                    }
                }
            }
            return true;
        }

        private static void oil(WorldGenLevel level, int x, int z, boolean seep) {
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            BlockState oil = SandWelt.OIL_DEPOSIT.get().defaultBlockState();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (dx * dx + dz * dz + dy * dy * 3 > 6) continue;
                        BlockPos pos = new BlockPos(x + dx, top - 5 + dy, z + dz);
                        if (!level.isEmptyBlock(pos)) level.setBlock(pos, oil, 2);
                    }
                }
            }
            if (seep) { // Oelfleck an der Oberflaeche verraet das Vorkommen
                for (int y = top - 3; y <= top; y++) level.setBlock(new BlockPos(x, y, z), oil, 2);
            }
        }

        // ---------- Stadt ----------
        private static BlockState stairs(boolean palace, Direction facing, boolean top) {
            Block block = palace ? SandWelt.PALACE_STONE_STAIRS.get() : SandWelt.SAND_CONCRETE_STAIRS.get();
            return block.defaultBlockState().setValue(StairBlock.FACING, facing)
                    .setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
        }

        private void city(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int r = Math.max(ax, az);
            int sx = dx < 0 ? -1 : 1, sz = dz < 0 ? -1 : 1;
            int noise = Math.floorMod(x * 73428767 ^ z * 912931, 97);
            BlockState light = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState orange = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
            BlockState palaceStone = SandWelt.PALACE_STONE.get().defaultBlockState();
            BlockState concrete = SandWelt.SAND_CONCRETE.get().defaultBlockState();
            prepare(level, x, z, 60);
            boolean avenue = ax <= 3 || az <= 3;
            set(level, x, BASE, z, avenue ? (Math.min(ax, az) == 3 ? palaceStone : orange) : noise < 12 ? orange : light);

            int m = Math.min(ax, az);
            if (r >= CITY - 5 && m <= 13) { // Torhaus
                if (m >= 7) {
                    for (int h = 1; h <= 22; h++) set(level, x, BASE + h, z, h % 7 == 0 ? palaceStone : concrete);
                    if ((ax + az) % 2 == 0) set(level, x, BASE + 23, z, palaceStone);
                } else {
                    int arch = m <= 3 ? 11 : 14 - m;
                    for (int h = arch; h <= 15; h++) {
                        set(level, x, BASE + h, z, h == arch ? SandWelt.DARK_METAL.get().defaultBlockState() : palaceStone);
                    }
                    if (m == 4 && r == CITY) set(level, x, BASE + arch - 1, z,
                            Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
                return;
            }
            if (factory(level, x, z, dx, dz)) return;
            if (r >= CITY - 3) { // Mauer mit Tuermen und vier Toren
                boolean tower = (ax >= CITY - 5 && az >= CITY - 5) || Math.floorMod(Math.min(ax, az), 34) <= 3;
                if (Math.min(ax, az) > 4 && (r >= CITY - 1 || tower)) {
                    int top = tower ? 15 : 9;
                    for (int h = 1; h <= top; h++) {
                        set(level, x, BASE + h, z, h == top || h == 7 ? palaceStone : concrete);
                    }
                    if ((ax + az) % 2 == 0) set(level, x, BASE + top + 1, z, palaceStone);
                }
                return;
            }
            if (r <= PALACE) {
                palace(level, x, z, dx, dz);
                return;
            }
            if ((ax == 4 && az % 12 == 0) || (az == 4 && ax % 12 == 0)) { // Laternen
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 3, z, Blocks.LANTERN.defaultBlockState());
                return;
            }
            if (dz > PALACE && ax <= 9) { // Allee zum Palast
                palm(level, x, z, ax - 6, Math.floorMod(dz, 10) - 5);
                if (ax < 8) return;
            }
            if (ax < 4 || az < 4) return;
            int i = (ax - 4) / 12, j = (az - 4) / 12;
            int cu = (ax - 4) % 12, cv = (az - 4) % 12;
            House h = CommonEvents.house(level.getSeed(), x - dx, z - dz, sx, sz, i, j);
            if (h == null) return;
            if (h.type() == 7) {
                plaza(level, x, z, cu - 6, cv - 6, h);
                return;
            }
            Direction east = sx > 0 ? Direction.EAST : Direction.WEST;    // Richtung wachsendes u
            Direction south = sz > 0 ? Direction.SOUTH : Direction.NORTH; // Richtung wachsendes v
            building(level, x, z, cu - h.u0(), cv - h.v0(), h, east, south, noise);
        }

        /** Zwei Fabriken im Osten und Westen. */
        private boolean factory(WorldGenLevel level, int x, int z, int dx, int dz) {
            if (dx == 0 || dz == 0 || (dx > 0) == (dz > 0)) return false;
            int side = dx > 0 ? 1 : -1;
            int u = (Math.abs(dx) - 112) * side, v = Math.abs(dz) - 40;
            if (Math.abs(u) > 18 || Math.abs(v) > 13) return false;
            BlockState brick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            BlockState copper = Blocks.CUT_COPPER.defaultBlockState();
            BlockState basalt = Blocks.POLISHED_BASALT.defaultBlockState();
            int inward = -u * side;       // +18 = Seite zur Stadtmitte
            boolean wall = Math.abs(u) == 18 || Math.abs(v) == 13;
            set(level, x, BASE, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            if (wall) {
                boolean gate = inward == 18 && Math.abs(v) <= 3;
                for (int h = 1; h <= 10; h++) {
                    if (gate && h <= 5) continue;
                    boolean window = h >= 3 && h <= 6 && !gate
                            && Math.floorMod(Math.abs(v) == 13 ? u : v, 6) >= 2 && !(Math.abs(u) == 18 && Math.abs(v) >= 12);
                    BlockState bars = Math.abs(v) == 13
                            ? Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true)
                            : Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true);
                    set(level, x, BASE + h, z, window ? bars : h == 8 || gate ? copper : brick);
                }
                return true;
            }
            set(level, x, BASE + 10, z, Math.abs(u) % 9 == 4 && Math.abs(v) <= 1 ? Blocks.IRON_TRAPDOOR.defaultBlockState() : brick);
            // Schornsteine mit Rauch
            if (Math.abs(Math.abs(u) - 12) <= 1 && Math.abs(v - 8) <= 1) {
                for (int h = 1; h <= 19; h++) {
                    if (u == 12 * Integer.signum(u) && v == 8 && h > 10) continue;
                    set(level, x, BASE + h, z, h % 6 == 0 ? copper : basalt);
                }
                if (Math.abs(u) == 12 && v == 8) {
                    set(level, x, BASE + 18, z, Blocks.HAY_BLOCK.defaultBlockState());
                    set(level, x, BASE + 19, z, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
                }
                return true;
            }
            if (u == 0 && v == 0) {
                set(level, x, BASE + 1, z, SandWelt.REFINERY.get().defaultBlockState());
            } else if (Math.abs(v) == 12) {                         // Rohre
                set(level, x, BASE + 2, z, copper);
                set(level, x, BASE + 7, z, copper);
                if (Math.floorMod(u, 7) == 0) for (int h = 1; h <= 9; h++) set(level, x, BASE + h, z, copper);
            } else if (Math.abs(v) == 8 && Math.abs(u) <= 8 && Math.floorMod(u, 2) == 0) {
                set(level, x, BASE + 1, z, Blocks.BLAST_FURNACE.defaultBlockState());
            }
            int tx = Math.abs(Math.abs(u) - 9), tz = Math.abs(v + 4); // vier Tanks
            if (Math.max(tx, Math.abs(Math.abs(v) - 4)) <= 2) {
                boolean shell = Math.max(tx, Math.abs(Math.abs(v) - 4)) == 2;
                for (int h = 1; h <= 6; h++) {
                    if (shell || h == 6) set(level, x, BASE + h, z, h == 3 ? Blocks.TINTED_GLASS.defaultBlockState() : copper);
                }
            }
            if (Math.floorMod(u, 9) == 0 && Math.abs(v) == 3) {
                set(level, x, BASE + 9, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            return true;
        }

        private void building(WorldGenLevel level, int x, int z, int u, int v, House h,
                              Direction east, Direction south, int noise) {
            int w = h.w(), d = h.d(), height = h.height(), door = w / 2;
            boolean alt = h.hash() % 2 == 0;
            BlockState main = (alt ? SandWelt.PALACE_STONE : SandWelt.SAND_CONCRETE).get().defaultBlockState();
            BlockState trim = (alt ? SandWelt.SAND_CONCRETE : SandWelt.PALACE_STONE).get().defaultBlockState();

            if (u < 0 || v < 0 || u >= w || v >= d) { // Gasse rund ums Haus
                if (v == -1 && Math.abs(u - door) == 1) set(level, x, BASE + 3, z, stairs(!alt, south, true)); // Vordach
                else if (v == -1 && u == door) set(level, x, BASE + 3, z, stairs(!alt, south, true));
                else if (noise == 3) set(level, x, BASE + 1, z, Blocks.BARREL.defaultBlockState());
                else if (noise == 7) set(level, x, BASE + 1, z, Blocks.DECORATED_POT.defaultBlockState());
                return;
            }

            boolean wall = u == 0 || u == w - 1 || v == 0 || v == d - 1;
            boolean corner = (u == 0 || u == w - 1) && (v == 0 || v == d - 1);
            boolean pitched = h.type() == 2 || h.type() == 3;
            set(level, x, BASE, z, wall ? trim : main);

            if (wall) {
                for (int y = 1; y < height; y++) {
                    boolean window = !corner && (y == 2 || y == 7) && Math.floorMod(u * 3 + v * 5 + h.hash(), 7) == 0;
                    set(level, x, BASE + y, z, window ? Blocks.TINTED_GLASS.defaultBlockState()
                            : corner || y == 4 ? trim : main);
                }
                if (corner) set(level, x, BASE + height, z, trim);
            }
            if (v == 0 && u == door) {
                BlockState gray = SandWelt.GRAY_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, south);
                set(level, x, BASE + 1, z, gray);
                set(level, x, BASE + 2, z, gray.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }

            if (pitched) { // Satteldach aus Stufen
                int edge = Math.min(u, w - 1 - u);
                boolean ridge = w % 2 == 1 && u == w / 2;
                if (v == 0 || v == d - 1) {
                    for (int y = 0; y < edge; y++) set(level, x, BASE + height + y, z, main);
                }
                set(level, x, BASE + height + edge, z,
                        ridge ? trim : stairs(!alt, u < w / 2 ? east : east.getOpposite(), false));
            } else {
                set(level, x, BASE + height, z, wall ? trim : main);
                if (wall && !corner) { // Stufenkante auf dem Flachdach
                    Direction inward = u == 0 ? east : u == w - 1 ? east.getOpposite() : v == 0 ? south : south.getOpposite();
                    set(level, x, BASE + height + 1, z, stairs(!alt, inward, false));
                }
                if (h.type() == 4 && u >= 2 && u <= w - 3 && v >= 2 && v <= d - 3) { // Turmaufsatz
                    boolean upper = u == 2 || u == w - 3 || v == 2 || v == d - 3;
                    for (int y = 1; y <= 4; y++) {
                        if (upper) set(level, x, BASE + height + y, z,
                                y == 2 && (u + v) % 3 == 0 ? Blocks.TINTED_GLASS.defaultBlockState() : main);
                    }
                    set(level, x, BASE + height + 5, z, trim);
                }
                if (h.type() == 5 && u == 2 && v == 2) { // Antenne
                    for (int y = 1; y <= 4; y++) set(level, x, BASE + height + y, z, Blocks.IRON_BARS.defaultBlockState());
                    set(level, x, BASE + height + 5, z, Blocks.LANTERN.defaultBlockState());
                }
                if (h.type() == 6 && u == w - 3 && v == d - 3) { // Wassertank
                    set(level, x, BASE + height + 1, z, Blocks.CAULDRON.defaultBlockState());
                }
            }
            if (!wall) interior(level, x, z, u, v, h, east, south, main);
        }

        private void interior(WorldGenLevel level, int x, int z, int u, int v, House h,
                              Direction east, Direction south, BlockState main) {
            int w = h.w(), d = h.d(), y = BASE + 1;
            boolean twoFloors = h.height() >= 8;
            boolean ladder = twoFloors && u == w - 2 && v == d - 2;
            int style = h.hash() % 3;
            if (twoFloors && !ladder) set(level, x, BASE + 5, z, main);
            if (ladder) {
                for (int i = 0; i <= 4; i++) {
                    set(level, x, y + i, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, east.getOpposite()));
                }
            }
            if (u == w / 2 && v == d / 2) {
                int ceiling = twoFloors ? BASE + 4 : BASE + h.height() - 1;
                set(level, x, ceiling, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                if (twoFloors) set(level, x, BASE + 6, z, Blocks.LANTERN.defaultBlockState());
            }
            if (twoFloors) { // Schlafzimmer oben
                if (u == 1 && (v == 1 || v == 2)) bed(level, x, BASE + 6, z, v == 2, south);
                if (u == 1 && v == d - 2) set(level, x, BASE + 6, z, Blocks.BARREL.defaultBlockState());
                if (u == 3 && v == d - 2) table(level, x, BASE + 6, z);
                if (u >= 2 && u <= 3 && v >= 2 && v <= 3) set(level, x, BASE + 6, z, Blocks.RED_CARPET.defaultBlockState());
            }
            if (ladder) return;

            if (u == 1 && v == 2) {
                table(level, x, y, z);
            } else if (u == 2 && v == 2) {
                set(level, x, y, z, stairs(true, east, false)); // Stuhl
            } else if (u == w - 2 && v == 1) {
                set(level, x, y, z, Blocks.DECORATED_POT.defaultBlockState());
            } else if (u == w - 2 && v == 3) {
                set(level, x, y, z, Blocks.CRAFTING_TABLE.defaultBlockState());
            } else if (u == w - 2 && v == 4) {
                set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                set(level, x, y + 1, z, Blocks.LANTERN.defaultBlockState());
            } else if (u == 1 && (v == d - 3 || v == d - 2)) { // Bett in jedem Haus
                bed(level, x, y, z, v == d - 2, south);
            } else if (style == 1 && v == d - 2 && u > 1 && u < w - 3) {
                set(level, x, y, z, Blocks.BOOKSHELF.defaultBlockState());
                set(level, x, y + 1, z, u % 2 == 0 ? Blocks.BOOKSHELF.defaultBlockState()
                        : Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true));
            } else if (style == 2 && v == d - 2 && u > 1 && u < w - 3) {
                set(level, x, y, z, u == 1 ? Blocks.SMOKER.defaultBlockState()
                        : u == 2 ? Blocks.CAULDRON.defaultBlockState() : Blocks.BARREL.defaultBlockState());
            } else if (u >= 2 && u <= w - 3 && v >= 3 && v <= d - 3) {
                set(level, x, y, z, ((u + v) % 2 == 0 || u == 2 ? Blocks.ORANGE_CARPET : Blocks.BROWN_CARPET).defaultBlockState());
            }
        }

        private static void bed(WorldGenLevel level, int x, int y, int z, boolean head, Direction toHead) {
            set(level, x, y, z, Blocks.ORANGE_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, toHead).setValue(BedBlock.PART, head ? BedPart.HEAD : BedPart.FOOT));
        }

        private void palm(WorldGenLevel level, int x, int z, int u, int v) {
            int y = BASE + 1;
            int m = Math.max(Math.abs(u), Math.abs(v));
            if (m == 0) {
                for (int i = 0; i < 8; i++) set(level, x, y + i, z, Blocks.JUNGLE_LOG.defaultBlockState());
            }
            BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            if (m <= 3 && (u == 0 || v == 0 || Math.abs(u) == Math.abs(v))) {
                set(level, x, y + (m == 3 ? 7 : 8), z, leaves);
            }
        }

        /** Freie Plaetze: Brunnen, Marktstand, Palme oder Kakteengarten. */
        private void plaza(WorldGenLevel level, int x, int z, int u, int v, House h) {
            int m = Math.max(Math.abs(u), Math.abs(v));
            int y = BASE + 1;
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            switch (h.hash() % 4) {
                case 0 -> { // Sitzpavillon
                    if (Math.abs(u) == 3 && Math.abs(v) == 3) {
                        for (int i = 0; i < 3; i++) set(level, x, y + i, z, stone);
                    }
                    if (m <= 3) set(level, x, y + 3, z, SandWelt.SAND_CONCRETE.get().defaultBlockState());
                    if (Math.abs(v) == 2 && Math.abs(u) <= 1) {
                        set(level, x, y, z, stairs(true, v > 0 ? Direction.SOUTH : Direction.NORTH, false));
                    }
                    if (m == 0) table(level, x, y, z);
                }
                case 1 -> { // Marktstand mit Stoffdach
                    if (Math.abs(u) == 3 && Math.abs(v) == 2) {
                        for (int i = 0; i < 3; i++) set(level, x, y + i, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                    }
                    if (Math.abs(u) <= 3 && Math.abs(v) <= 2) {
                        set(level, x, y + 3, z, (Math.floorMod(u, 2) == 0 ? Blocks.ORANGE_WOOL : Blocks.WHITE_WOOL).defaultBlockState());
                    }
                    if (v == 1 && Math.abs(u) <= 2) {
                        set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                        if (u % 2 == 0) set(level, x, y + 1, z, Blocks.DECORATED_POT.defaultBlockState());
                    }
                }
                case 2 -> { // Obelisk
                    if (m <= 1) set(level, x, y, z, stone);
                    if (m == 0) {
                        for (int i = 1; i < 7; i++) set(level, x, y + i, z, SandWelt.DARK_METAL.get().defaultBlockState());
                        set(level, x, y + 7, z, Blocks.LANTERN.defaultBlockState());
                    }
                    if (m == 3 && (u == 0 || v == 0)) set(level, x, y, z, Blocks.DECORATED_POT.defaultBlockState());
                }
                default -> {
                }
            }
        }

        // ---------- Palast ----------
        private void palace(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int r = Math.max(ax, az);
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            set(level, x, BASE, z, dx % 8 == 0 && dz % 8 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : stone);

            boolean door = dz > 0 && ax <= 4;
            for (int h = 1; h <= 44; h++) {
                int outer = PALACE - h * 6 / 10;
                if (r > outer) break;
                BlockState state = null;
                if (r >= outer - 2 || h >= 42) {
                    state = stone;
                    if (h >= 15 && h <= 24 && Math.min(ax, az) <= 18 && r >= outer - 2) {
                        state = Math.min(ax, az) % 6 == 0 ? metal : Blocks.TINTED_GLASS.defaultBlockState();
                    }
                    if (door && h <= 9) state = null;
                } else if (ax == 14 && h <= 12) {          // Wand zwischen Halle und Seitenraeumen
                    boolean way = dz >= -44 && dz < 40 && Math.abs(Math.floorMod(dz + 44, 14) - 7) <= 1;
                    if (!way || h > 4) state = stone;
                } else if (ax > 14 && ax <= 42 && dz >= -44 && dz <= 40 && h <= 12) { // 24 Raeume
                    int k = Math.floorMod(dz + 44, 14) - 7;
                    boolean cross = k == -7;
                    boolean vault = dx < 0 && dz < -30 && ax >= 28;
                    BlockState wall = vault ? metal : stone;
                    if (h == 12 || ax == 42 || cross) {
                        state = wall;
                    } else if (ax == 28) {
                        boolean opening = vault ? k == 0 && h <= 2 : Math.abs(k) <= 1 && h <= 4;
                        if (!opening) state = wall;
                    }
                } else if (ax == 14 && h <= 18 && dz >= -30 && dz <= 40) {      // obere Etage: Wand zur Halle
                    if (Math.abs(Math.floorMod(dz + 44, 14) - 7) > 1 || h > 15) state = stone;
                } else if (ax > 14 && ax <= 38 && dz >= -30 && dz <= 40 && h > 12 && h <= 18) {
                    int k = Math.floorMod(dz + 44, 14) - 7;
                    if (h == 18 || ax == 38 || k == -7 || (ax == 28 && (Math.abs(k) > 1 || h > 15))) state = stone;
                } else if (dz == -10 && ax < 14 && h <= 12) { // Tor zum Thronsaal
                    if (ax > 4 || h > 8) state = stone;
                } else if (ax >= 9 && ax <= 10 && Math.floorMod(dz, 8) <= 1) {
                    state = h == 6 ? Blocks.SHROOMLIGHT.defaultBlockState() : stone; // Saeulen
                }
                if (state != null) set(level, x, BASE + h, z, state);
            }
            if (r >= PALACE - 3) return;

            // Mittelgang und Thron
            if (ax <= 2 && dz > -25 && dz < PALACE) set(level, x, BASE + 1, z, Blocks.RED_CARPET.defaultBlockState());
            if (ax <= 8 && dz >= -40 && dz <= -25) set(level, x, BASE + 1, z, stone);
            if (ax <= 5 && dz >= -38 && dz <= -28) set(level, x, BASE + 2, z, stone);
            if (ax <= 1 && dz == -34) set(level, x, BASE + 3, z, Blocks.GOLD_BLOCK.defaultBlockState());
            if (ax <= 2 && dz == -35) {
                for (int h = 3; h <= 8; h++) set(level, x, BASE + h, z, metal);
            }
            if (ax > 14 && ax < 42 && dz > -44 && dz < 40 && Math.floorMod(dz + 44, 14) != 0) {
                rooms(level, x, z, dx, dz, ax);
            }
            if (ax > 14 && ax < 38 && ax != 28 && dz > -30 && dz < 40 && Math.floorMod(dz + 44, 14) != 0) {
                upperRooms(level, x, z, dx, dz, ax);
            }
            if (ax < 14) hall(level, x, z, dx, dz, ax);
            if (ax == 5 && Math.floorMod(dz, 12) == 0 && Math.abs(dz) <= 36) { // Kronleuchter
                set(level, x, BASE + 9, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                // Kette endet an der Schraege, nichts ragt nach aussen
                for (int h = 10; h < 42 && r <= PALACE - h * 6 / 10 - 2; h++) {
                    set(level, x, BASE + h, z, Blocks.CHAIN.defaultBlockState());
                }
            }
        }

        /** Schmuck in Halle und Thronsaal, dazu der einzige Brunnen. */
        private void hall(WorldGenLevel level, int x, int z, int dx, int dz, int ax) {
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            Direction outward = dx > 0 ? Direction.EAST : Direction.WEST;
            int m8 = Math.floorMod(dz, 8);
            boolean doorway = Math.abs(Math.floorMod(dz + 44, 14) - 7) <= 2;
            boolean within = Math.abs(dz) <= 40;
            boolean gate = Math.abs(dz + 10) <= 1;

            if (ax == 5 || ax == 13) set(level, x, BASE, z, metal);            // Bodenintarsien
            if (ax == 2 && dz > -25) set(level, x, BASE + 1, z, Blocks.ORANGE_CARPET.defaultBlockState());

            // Treppe in die obere Etage
            boolean stairwell = dz >= 20 && dz <= 31;
            boolean bridge = Math.abs(dz + 10) <= 1;
            if (ax >= 12 && stairwell) {
                int step = 32 - dz;
                set(level, x, BASE + step, z, stairs(true, Direction.NORTH, false));
                for (int h = 1; h < step; h++) {
                    if (!(ax == 13 && doorway && h <= 4)) set(level, x, BASE + h, z, stone);
                }
            }
            // Galerie mit Gelaender
            if (ax >= 12 && !stairwell && within) set(level, x, BASE + 12, z, stone);
            if (ax == 12 && !stairwell && !bridge && within) set(level, x, BASE + 13, z, Blocks.IRON_BARS.defaultBlockState());
            if (ax == 13 && m8 == 4 && within && !stairwell) set(level, x, BASE + 13, z, Blocks.LANTERN.defaultBlockState());
            // Bruecke quer ueber die Halle
            if (bridge && ax < 12) {
                set(level, x, BASE + 12, z, stone);
                if (dz != -10) set(level, x, BASE + 13, z, Blocks.IRON_BARS.defaultBlockState());
            }

            // Wandbanner und Baenke
            if (ax == 13 && (m8 == 4 || m8 == 5) && !gate && !stairwell) {
                set(level, x, BASE + 8, z, Blocks.RED_WALL_BANNER.defaultBlockState()
                        .setValue(WallBannerBlock.FACING, outward.getOpposite()));
            }
            if (ax == 12 && m8 >= 3 && m8 <= 5 && !doorway && !gate && !stairwell) {
                set(level, x, BASE + 1, z, stairs(true, outward, false));
            }
            // Saeulenkapitelle
            if ((ax == 8 || ax == 11) && m8 <= 1 && !gate) {
                set(level, x, BASE + 1, z, metal);
                if (within) set(level, x, BASE + 12, z, stairs(true, ax == 8 ? outward : outward.getOpposite(), true));
            }
            // Feuerschalen
            if (ax == 7 && Math.floorMod(dz, 16) == 4 && !gate) {
                set(level, x, BASE + 1, z, metal);
                set(level, x, BASE + 2, z, Blocks.CAMPFIRE.defaultBlockState());
            }
            // Thronwand
            if (dz == -39 && ax <= 9) {
                for (int h = 1; h <= 14; h++) {
                    set(level, x, BASE + h, z, ax % 3 == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : metal);
                }
            }
        }

        /** Obere Etage: abwechselnd Bueros und Ausruestungsraeume. */
        private void upperRooms(WorldGenLevel level, int x, int z, int dx, int dz, int ax) {
            int a = ax - (ax < 28 ? 15 : 29);
            int k = Math.floorMod(dz + 44, 14) - 7;
            int room = Math.floorDiv(dz + 44, 14) + (ax < 28 ? 0 : 1) + (dx < 0 ? 0 : 1);
            int y = BASE + 13;
            if (a == 4 && k == 0) set(level, x, BASE + 17, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            if (Math.abs(k) <= 1 && (a <= 1 || a >= (ax < 28 ? 11 : 7))) return;
            if (room % 2 == 0) { // Buero
                if ((a == 3 || a == 7) && Math.abs(k) == 4) table(level, x, y, z);
                if ((a == 3 || a == 7) && Math.abs(k) == 3) {
                    set(level, x, y, z, stairs(true, k > 0 ? Direction.NORTH : Direction.SOUTH, false));
                }
                if (Math.abs(k) == 6 && a >= 1 && a <= 7) {
                    set(level, x, y, z, Blocks.BOOKSHELF.defaultBlockState());
                    set(level, x, y + 1, z, Blocks.BOOKSHELF.defaultBlockState());
                }
                if (a == 5 && k == 0) set(level, x, y, z, Blocks.LECTERN.defaultBlockState());
            } else { // Ausruestungsraum
                if ((a == 2 || a == 4 || a == 6) && Math.abs(k) == 5) armorStand(level, x, y, z, k > 0 ? 180f : 0f);
                if (Math.abs(k) == 6 && a % 2 == 0) set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                if (a == 4 && k == 2) set(level, x, y, z, Blocks.GRINDSTONE.defaultBlockState());
                if (a == 4 && k == -2) set(level, x, y, z, Blocks.SMITHING_TABLE.defaultBlockState());
            }
        }

        private static void armorStand(WorldGenLevel level, int x, int y, int z, float yaw) {
            ArmorStand stand = EntityType.ARMOR_STAND.create(level.getLevel());
            if (stand == null) return;
            stand.moveTo(x + 0.5, y, z + 0.5, yaw, 0f);
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SandWelt.BLACK_HELMET.get()));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SandWelt.BLACK_CHEST.get()));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SandWelt.BLACK_LEGS.get()));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(SandWelt.BLACK_BOOTS.get()));
            level.addFreshEntity(stand);
        }

        /* Raumarten: 0 Schlafzimmer, 1 Bibliothek, 2 Speisesaal, 3 Wachraum, 4 Lager, 5 Kommandoraum,
           6 Ruheraum, 7 Kueche, 8 Schatzkammer, 9 Brunnenraum, 10 Safe, 11 Herrschergemach */
        private static final int[] ROOMS = {
                0, 1, 2, 0, 3, 4,     10, 0, 5, 6, 0, 3,
                11, 5, 0, 9, 1, 0,    8, 7, 0, 2, 6, 0};

        /** 24 Raeume: auf jeder Seite zwei Reihen zu je sechs. */
        private void rooms(WorldGenLevel level, int x, int z, int dx, int dz, int ax) {
            if (ax == 28) {
                vaultDoor(level, x, z, dx, dz);
                return;
            }
            int row = ax < 28 ? 0 : 1;
            int a = ax - (row == 0 ? 15 : 29);              // 0 bis 12 quer durch den Raum
            int k = Math.floorMod(dz + 44, 14) - 7;         // -6 bis 6 entlang des Raums
            int room = ROOMS[(dx < 0 ? 0 : 12) + row * 6 + Math.floorDiv(dz + 44, 14)];
            int y = BASE + 1;
            if (dx < 0 && dz < -30 && row == 0 && ax == 27 && k == 1) button(level, x, y + 1, z, dx > 0 ? Direction.WEST : Direction.EAST);
            if (room == 10 && ax == 29 && k == 1) {
                button(level, x, y + 1, z, Direction.WEST); // Knopf zum Hinausgehen
                return;
            }
            if (a == 6 && k == 0 && room != 9) {
                set(level, x, BASE + 11, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            boolean aisle = Math.abs(k) <= 1 && (a <= 1 || a >= 11);
            if (aisle) return;
            if ((a == 0 || a == 12) && Math.abs(k) == 6) set(level, x, y, z, Blocks.LANTERN.defaultBlockState());

            switch (room) {
                case 0 -> { // Schlafzimmer mit drei Betten
                    if (a % 4 == 2 && (k == -4 || k == -5)) bed(level, x, y, z, k == -5, Direction.NORTH);
                    if (a % 4 == 3 && k == -5) {
                        set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                        set(level, x, y + 1, z, Blocks.LANTERN.defaultBlockState());
                    }
                    if (a % 4 == 2 && (k == -3 || k == -2)) set(level, x, y, z, Blocks.RED_CARPET.defaultBlockState());
                    if (k == 6 && a >= 2 && a <= 10) set(level, x, y, z, Blocks.BOOKSHELF.defaultBlockState());
                    if (a == 6 && k == 3) table(level, x, y, z);
                }
                case 1 -> { // Bibliothek
                    if (a % 3 == 1 && Math.abs(k) >= 2) {
                        for (int h = 0; h < 4; h++) set(level, x, y + h, z, Blocks.BOOKSHELF.defaultBlockState());
                    }
                    if (a == 6 && k == 0) set(level, x, y, z, Blocks.LECTERN.defaultBlockState());
                }
                case 2 -> { // Speisesaal
                    if (a >= 3 && a <= 9 && k == 0) table(level, x, y, z);
                    else if (a >= 3 && a <= 9 && Math.abs(k) == 1) set(level, x, y, z, stairs(true, k > 0 ? Direction.SOUTH : Direction.NORTH, false));
                    else if (a >= 2 && a <= 10 && Math.abs(k) <= 3) set(level, x, y, z, Blocks.BROWN_CARPET.defaultBlockState());
                }
                case 3 -> { // Wachraum
                    if (a % 3 == 1 && k == -5) {
                        set(level, x, y, z, Blocks.GRINDSTONE.defaultBlockState());
                    }
                    if (a % 2 == 0 && k == 5) {
                        set(level, x, y, z, Blocks.IRON_BARS.defaultBlockState());
                        set(level, x, y + 1, z, Blocks.IRON_BARS.defaultBlockState());
                    }
                    if (a == 6 && k == 0) table(level, x, y, z);
                }
                case 4 -> { // Lager
                    if (a % 3 == 1 && Math.abs(k) >= 3) {
                        set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                        if ((a + k) % 2 == 0) set(level, x, y + 1, z, Blocks.BARREL.defaultBlockState());
                    }
                }
                case 5 -> { // Kommandoraum
                    if (a >= 4 && a <= 8 && Math.abs(k) <= 2) set(level, x, y, z, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
                    if (k == -5 && a % 3 == 0) table(level, x, y, z);
                }
                case 6 -> { // Ruheraum
                    if (a >= 2 && a <= 10 && Math.abs(k) <= 4) {
                        set(level, x, y, z, ((a + k + 12) % 4 < 2 ? Blocks.ORANGE_CARPET : Blocks.RED_CARPET).defaultBlockState());
                    }
                    if (Math.abs(k) == 5 && a >= 3 && a <= 9) set(level, x, y, z, stairs(false, k > 0 ? Direction.SOUTH : Direction.NORTH, false));
                }
                case 7 -> { // Kueche
                    if (k == -6) set(level, x, y, z, (a % 3 == 0 ? Blocks.SMOKER : a % 3 == 1 ? Blocks.BARREL : Blocks.CRAFTING_TABLE).defaultBlockState());
                    if (k == 4 && a % 4 == 2) set(level, x, y, z, Blocks.CAULDRON.defaultBlockState());
                    if (k == 0 && a >= 4 && a <= 8) table(level, x, y, z);
                }
                case 8 -> { // Schatzkammer
                    if (Math.abs(a - 6) <= 1 && Math.abs(k) <= 1) set(level, x, y, z, Blocks.GOLD_BLOCK.defaultBlockState());
                    if (a == 6 && k == 0) set(level, x, y + 1, z, Blocks.GOLD_BLOCK.defaultBlockState());
                    if (k == -5 && a % 3 == 0) set(level, x, y, z, Blocks.DECORATED_POT.defaultBlockState());
                }
                case 9 -> { // der einzige Brunnen
                    int m = Math.max(Math.abs(a - 6), Math.abs(k));
                    if (m <= 4) {
                        set(level, x, y, z, m == 4 ? SandWelt.PALACE_STONE.get().defaultBlockState() : Blocks.WATER.defaultBlockState());
                        if (m <= 1) {
                            for (int h = 0; h < (m == 0 ? 4 : 2); h++) set(level, x, y + h, z, SandWelt.PALACE_STONE.get().defaultBlockState());
                            if (m == 0) set(level, x, y + 4, z, Blocks.SEA_LANTERN.defaultBlockState());
                        }
                    }
                }
                case 10 -> { // Safe voller Kristallstaub
                    set(level, x, BASE, z, SandWelt.DARK_METAL.get().defaultBlockState());
                    if ((a == 11 || a == 7 || a == 3) && Math.floorMod(k, 2) == 0) {
                        BlockPos pos = new BlockPos(x, y, z);
                        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 2);
                        RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), pos,
                                new ResourceLocation(SandWelt.ID, "chests/safe"));
                    }
                }
                default -> { // Herrschergemach
                    if ((a == 5 || a == 6) && (k == -4 || k == -5)) bed(level, x, y, z, k == -5, Direction.NORTH);
                    if ((a == 4 || a == 7) && k == -5) {
                        set(level, x, y, z, Blocks.GOLD_BLOCK.defaultBlockState());
                        set(level, x, y + 1, z, Blocks.LANTERN.defaultBlockState());
                    }
                    if (a >= 4 && a <= 7 && k >= -3 && k <= 2) set(level, x, y, z, Blocks.RED_CARPET.defaultBlockState());
                    if (k == 6 && a >= 2 && a <= 10) set(level, x, y, z, Blocks.BOOKSHELF.defaultBlockState());
                    if (a == 10 && k == -4) table(level, x, y, z);
                }
            }
        }

        /** Eiserne Tresortuer mit Knopf auf beiden Seiten. */
        private void vaultDoor(WorldGenLevel level, int x, int z, int dx, int dz) {
            if (dx > 0 || dz >= -30) return;
            int k = Math.floorMod(dz + 44, 14) - 7;
            if (k != 0) return;
            BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.WEST);
            set(level, x, BASE + 1, z, door);
            set(level, x, BASE + 2, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        private static void button(WorldGenLevel level, int x, int y, int z, Direction facing) {
            set(level, x, y, z, Blocks.STONE_BUTTON.defaultBlockState()
                    .setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, facing));
        }

        // ---------- Hoehle in einer vorhandenen Klippe ----------
        private void cave(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            double d = Math.sqrt(dx * dx + dz * dz);
            BlockState red = Blocks.RED_SANDSTONE.defaultBlockState();
            BlockState air = Blocks.AIR.defaultBlockState();
            if (d < 16) {
                int roof = (int) Math.round(10 - 4 * (d / 16) * (d / 16));
                set(level, x, 96, z, red);
                for (int h = 1; h <= roof; h++) set(level, x, 96 + h, z, air);
                if (ax >= 7 && ax <= 10 && az >= 7 && az <= 10) set(level, x, 97, z, Blocks.BROWN_CARPET.defaultBlockState());
                if ((ax == 11 && az == 8) || (ax == 3 && az == 11)) {
                    BlockPos pos = new BlockPos(x, 97, z);
                    level.setBlock(pos, Blocks.BARREL.defaultBlockState(), 2);
                    RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), pos,
                            new ResourceLocation(SandWelt.ID, "chests/bread"));
                    ItemFrame frame = new ItemFrame(level.getLevel(), pos.above(), Direction.UP);
                    frame.setItem(new ItemStack(net.minecraft.world.item.Items.BREAD), false);
                    level.addFreshEntity(frame);
                }
                if (ax == 8 && az == 11) set(level, x, 97, z, Blocks.LANTERN.defaultBlockState());
                if (dx == 0 && dz == 0) set(level, x, 97, z, Blocks.CAMPFIRE.defaultBlockState());
                if (ax == 6 && az == 6) {
                    set(level, x, 96 + roof, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            } else if ((ax <= 1 || az <= 1) && d < 48) {
                // Gaenge nach draussen, als flache Treppe hinunter
                int floor = Math.max(91, 96 - (int) ((d - 16) / 4));
                if (level.isEmptyBlock(new BlockPos(x, floor, z))) return;
                set(level, x, floor, z, red);
                for (int h = 1; h <= 4; h++) {
                    if (!level.isEmptyBlock(new BlockPos(x, floor + h, z))) set(level, x, floor + h, z, air);
                }
            }
        }

        // ---------- Erntemaschine ----------
        private void harvester(WorldGenLevel level, int x, int z, int dx, int dz) {
            int az = Math.abs(dz);
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();
            prepare(level, x, z, 30);
            if (az >= 7 && az <= 11 && dx >= -18 && dx <= 18) {
                for (int h = 1; h <= 4; h++) {
                    if (Math.abs(dx) <= 16 || (h != 1 && h != 4)) {
                        set(level, x, BASE + h, z, dx % 4 == 0 && az == 11 ? Blocks.IRON_BLOCK.defaultBlockState() : metal);
                    }
                }
            }
            if (dx >= -16 && dx <= 16 && az <= 8) {
                for (int h = 4; h <= 11; h++) {
                    boolean wall = dx == -16 || dx == 16 || az == 8 || h == 4 || h == 11;
                    boolean door = dx == -16 && az <= 1 && h >= 5 && h <= 7;
                    boolean window = az == 8 && (h == 7 || h == 8) && Math.floorMod(dx, 6) <= 2;
                    if (wall && !door) set(level, x, BASE + h, z, window ? glass : metal);
                }
                if (dx % 8 == 0 && az == 3) set(level, x, BASE + 11, z, Blocks.SEA_LANTERN.defaultBlockState());
            }
            if (dx <= -17 && dx >= -20 && az <= 1) {
                for (int h = 1; h <= 21 + dx; h++) set(level, x, BASE + h, z, metal);
            }
            if (dx >= 6 && dx <= 15 && az <= 5) {
                for (int h = 12; h <= 16; h++) {
                    if (h == 16) set(level, x, BASE + h, z, metal);
                    else if (dx == 6 || dx == 15 || az == 5) set(level, x, BASE + h, z, h == 13 || h == 14 ? glass : metal);
                }
            }
            if (dx >= -13 && dx <= -11 && az >= 3 && az <= 5) {
                for (int h = 12; h <= 19; h++) set(level, x, BASE + h, z, metal);
            }
            if (dx >= 17 && dx <= 22 && az <= 11) {
                set(level, x, BASE + (dx <= 19 ? 5 : 24 - dx), z, metal);
                if (dx == 22 && az % 2 == 0) set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
            }
            if (dx == 14 && az % 2 == 1 && az <= 5) chest(level, x, BASE + 5, z);
        }

        // ---------- Hilfen ----------
        private void prepare(WorldGenLevel level, int x, int z, int clear) {
            for (int y = BASE - 4; y <= BASE; y++) set(level, x, y, z, Blocks.SANDSTONE.defaultBlockState());
            for (int y = BASE + 1; y <= BASE + clear; y++) {
                if (!level.isEmptyBlock(new BlockPos(x, y, z))) set(level, x, y, z, Blocks.AIR.defaultBlockState());
            }
        }

        private static void table(WorldGenLevel level, int x, int y, int z) {
            set(level, x, y, z, Blocks.IRON_BARS.defaultBlockState());
            set(level, x, y + 1, z, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
        }

        private static void chest(WorldGenLevel level, int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 2);
            RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), pos,
                    new ResourceLocation(SandWelt.ID, "chests/harvester"));
        }

        private static void set(WorldGenLevel level, int x, int y, int z, BlockState state) {
            level.setBlock(new BlockPos(x, y, z), state, 2);
        }
    }

    /** Kampfrakete des Gleiters: explodiert beim Aufprall, trifft Soldaten und Sandwuermer. */
    public static class Rocket extends Fireball {
        public Rocket(EntityType<? extends Rocket> type, Level level) {
            super(type, level);
        }

        @Override
        public ItemStack getItem() {
            return new ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
        }

        @Override
        public void tick() {
            super.tick();
            if (!level().isClientSide && tickCount > 100) discard();
        }

        @Override
        protected boolean shouldBurn() {
            return false;
        }

        @Override
        public boolean isPickable() {
            return false;
        }

        @Override
        protected boolean canHitEntity(Entity entity) {
            return super.canHitEntity(entity) && entity != getOwner() && !(entity instanceof Ornithopter)
                    && !(entity instanceof Rocket);
        }

        @Override
        protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!(level() instanceof ServerLevel server)) return;
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 40, 0.5, 0.5, 0.5, 0.15);
            playSound(SoundEvents.GENERIC_EXPLODE, 4f, 1f);
            Set<Entity> targets = new HashSet<>();
            for (Entity near : server.getEntities(this, getBoundingBox().inflate(4.5))) {
                Entity target = near instanceof PartEntity<?> part ? part.getParent() : near;
                if (target instanceof DesertSoldier || target instanceof Sandworm) targets.add(target);
            }
            for (Entity target : targets) {
                target.hurt(damageSources().explosion(this, getOwner()), target instanceof Sandworm ? 45f : 30f);
            }
            discard();
        }
    }

    /** Grosses Banner. Mit einem Minecraft-Banner anklicken: Muster uebernehmen.
        Leere Hand: Stamm rufen. Schleichen + leere Hand: Umkreis waehlen. */
    public static class TribeBanner extends Block implements net.minecraft.world.level.block.EntityBlock {
        public TribeBanner(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                    context.getHorizontalDirection().getOpposite());
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new BannerEntity(pos, state);
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(5, 0, 5, 11, 16, 11);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            ItemStack held = player.getItemInHand(hand);
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            if (held.getItem() instanceof BannerItem && level.getBlockEntity(pos) instanceof BannerEntity banner) {
                banner.design = held.copyWithCount(1);
                banner.setChanged();
                level.sendBlockUpdated(pos, state, state, 3);
            } else if (server.dimension() != SandWelt.DESERT_PLANET) {
                player.displayClientMessage(Component.literal("Das Banner wirkt nur auf dem Wüstenplaneten."), true);
            } else if (player.isShiftKeyDown()) {
                int radius = TribeData.get(server).nextRadius(player.getUUID());
                player.displayClientMessage(Component.literal("Lager-Umkreis: " + radius + " Blöcke"), true);
            } else {
                int count = TribeData.get(server).summon(server, player.getUUID(), pos);
                player.displayClientMessage(Component.literal(count + " Stammesmitglieder werden gerufen."), false);
            }
            return InteractionResult.CONSUME;
        }
    }

    public static class BannerEntity extends BlockEntity {
        private ItemStack design = ItemStack.EMPTY;

        public BannerEntity(BlockPos pos, BlockState state) {
            super(SandWelt.BANNER_ENTITY.get(), pos, state);
        }

        public ItemStack design() {
            return design;
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.put("Design", design.save(new CompoundTag()));
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            design = ItemStack.of(tag.getCompound("Design"));
        }

        @Override
        public CompoundTag getUpdateTag() {
            return saveWithoutMetadata();
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        public AABB getRenderBoundingBox() {
            return new AABB(worldPosition).inflate(3, 7, 3);
        }
    }

    /** Zeigt den Stamm an. Erst ein Mitglied, dann ein Bett anklicken = festes Bett. */
    public static class TribeBook extends Item {
        public TribeBook(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (level instanceof ServerLevel server) {
                ServerLevel desert = server.getServer().getLevel(SandWelt.DESERT_PLANET);
                if (desert != null && player.isShiftKeyDown()) {
                    int n = server == desert ? TribeData.get(desert).callCaptains(desert, player.getUUID(), player.blockPosition()) : 0;
                    player.displayClientMessage(Component.literal(n + " Vize-Anführer werden zu dir gerufen."), false);
                } else if (desert != null) {
                    player.displayClientMessage(Component.literal(TribeData.get(desert).report(player.getUUID())), false);
                }
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof BedBlock)) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel server) || context.getPlayer() == null) return InteractionResult.SUCCESS;
            if (state.getValue(BedBlock.PART) == BedPart.FOOT) pos = pos.relative(state.getValue(BedBlock.FACING));
            ItemStack book = context.getItemInHand();
            Entity member = book.hasTag() && book.getTag().hasUUID("Nomad") ? server.getEntity(book.getTag().getUUID("Nomad")) : null;
            if (member instanceof DesertNomad nomad) {
                nomad.assignBed(pos);
                book.getTag().remove("Nomad");
                context.getPlayer().displayClientMessage(Component.literal("Bett zugewiesen."), true);
            } else {
                context.getPlayer().displayClientMessage(Component.literal("Klicke zuerst ein Stammesmitglied mit dem Buch an."), true);
            }
            return InteractionResult.CONSUME;
        }
    }

    /** Sieb in der einen, unreiner Staub in der anderen Hand, Rechtsklick: jede Portion hat 50 %. */
    public static class Sieve extends Item {
        public Sieve(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack sieve = player.getItemInHand(hand);
            ItemStack dust = player.getItemInHand(hand == InteractionHand.MAIN_HAND
                    ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!dust.is(SandWelt.IMPURE_DUST.get())) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.literal("Nimm unreinen Kristallstaub in die andere Hand."), true);
                }
                return InteractionResultHolder.fail(sieve);
            }
            if (!level.isClientSide) {
                int pure = 0;
                for (int i = 0; i < dust.getCount(); i++) if (level.random.nextBoolean()) pure++;
                player.displayClientMessage(Component.literal(pure + " von " + dust.getCount() + " wurden rein."), true);
                dust.setCount(0);
                if (pure > 0) {
                    ItemStack result = new ItemStack(SandWelt.ENERGY_DUST.get(), pure);
                    if (!player.getInventory().add(result)) player.drop(result, false);
                }
                player.playSound(SoundEvents.SAND_BREAK, 1f, 1f);
                sieve.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
            return InteractionResultHolder.sidedSuccess(sieve, level.isClientSide);
        }
    }

    /** Stamm: Mitglieder (auch nicht geladene), Lager, Umkreis und Gefallene. */
    public static class TribeData extends SavedData {
        private final Map<UUID, CompoundTag> members = new HashMap<>();
        private final Map<UUID, BlockPos> camps = new HashMap<>();
        private final Map<UUID, Integer> radii = new HashMap<>();
        private final List<CompoundTag> fallen = new ArrayList<>();
        private static final Map<UUID, BlockPos> WAITING = new HashMap<>();
        private static final Map<UUID, BlockPos> CALLED = new HashMap<>();
        private static final Set<Long> FORCED = new HashSet<>();
        private static final int[] RADII = {16, 32, 64, 128, 200, 300, 400, 500};
        private static int timer;

        public static TribeData get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(TribeData::load, TribeData::new, "sandwelt_tribe");
        }

        public BlockPos camp(UUID owner) {
            return camps.get(owner);
        }

        public int radius(UUID owner) {
            return radii.getOrDefault(owner, 32);
        }

        int nextRadius(UUID owner) {
            int next = RADII[0];
            for (int value : RADII) {
                if (value > radius(owner)) {
                    next = value;
                    break;
                }
            }
            radii.put(owner, next);
            setDirty();
            return next;
        }

        public void update(UUID member, UUID owner, int role, String squad, BlockPos pos) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", member);
            tag.putUUID("Owner", owner);
            tag.putInt("Role", role);
            tag.putString("Squad", squad);
            tag.putLong("Pos", pos.asLong());
            members.put(member, tag);
            setDirty();
        }

        public void remove(UUID member) {
            if (members.remove(member) != null) setDirty();
        }

        public void died(UUID owner, int role, String squad, long time) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Owner", owner);
            tag.putInt("Role", role);
            tag.putString("Squad", squad);
            tag.putLong("Time", time);
            fallen.add(tag);
            setDirty();
        }

        public void command(ServerLevel level, UUID owner, String squad, int order, BlockPos camp, int radius) {
            for (CompoundTag tag : members.values()) {
                if (tag.getUUID("Owner").equals(owner) && tag.getString("Squad").equals(squad) && tag.getInt("Role") == 0
                        && level.getEntity(tag.getUUID("Id")) instanceof DesertNomad nomad) {
                    nomad.obey(order, camp, radius);
                }
            }
        }

        String report(UUID owner) {
            int[] count = new int[6];
            int total = 0;
            for (CompoundTag tag : members.values()) {
                if (!tag.getUUID("Owner").equals(owner)) continue;
                count[tag.getInt("Role")]++;
                total++;
            }
            return "Dein Stamm: " + total + " Mitglieder\nKrieger: " + count[0] + ", Vize: " + count[5]
                    + ", Frauen: " + count[3] + ", Männer: " + count[4] + ", Kinder: " + count[2]
                    + "\nSchleichen + Rechtsklick: Vize-Anführer rufen";
        }

        private void fetch(ServerLevel level, UUID member, CompoundTag tag) {
            timer = 200;
            if (level.getEntity(member) != null) return;
            ChunkPos chunk = new ChunkPos(BlockPos.of(tag.getLong("Pos"))); // Gegend kurz laden
            if (!level.getForcedChunks().contains(chunk.toLong())) {
                level.setChunkForced(chunk.x, chunk.z, true);
                FORCED.add(chunk.toLong());
            }
        }

        int summon(ServerLevel level, UUID owner, BlockPos banner) {
            camps.put(owner, banner.immutable());
            setDirty();
            int total = 0;
            for (Map.Entry<UUID, CompoundTag> entry : members.entrySet()) {
                if (!entry.getValue().getUUID("Owner").equals(owner)) continue;
                total++;
                WAITING.put(entry.getKey(), banner);
                fetch(level, entry.getKey(), entry.getValue());
            }
            return total;
        }

        int callCaptains(ServerLevel level, UUID owner, BlockPos target) {
            int total = 0;
            for (Map.Entry<UUID, CompoundTag> entry : members.entrySet()) {
                CompoundTag tag = entry.getValue();
                if (!tag.getUUID("Owner").equals(owner) || tag.getInt("Role") != 5) continue;
                total++;
                CALLED.put(entry.getKey(), target);
                fetch(level, entry.getKey(), tag);
            }
            return total;
        }

        static void tickSummons(MinecraftServer server) {
            ServerLevel level = server.getLevel(SandWelt.DESERT_PLANET);
            if (level == null) return;
            if (level.getGameTime() % 100 == 0) get(level).revive(level);
            if (WAITING.isEmpty() && CALLED.isEmpty() && FORCED.isEmpty()) return;
            TribeData data = get(level);
            WAITING.entrySet().removeIf(entry -> {
                if (!(level.getEntity(entry.getKey()) instanceof DesertNomad nomad)) return false;
                CompoundTag tag = data.members.get(entry.getKey());
                nomad.goHome(entry.getValue(), tag == null ? 32 : data.radius(tag.getUUID("Owner")));
                return true;
            });
            CALLED.entrySet().removeIf(entry -> {
                if (!(level.getEntity(entry.getKey()) instanceof DesertNomad nomad)) return false;
                nomad.comeTo(entry.getValue());
                return true;
            });
            if (--timer <= 0 || (WAITING.isEmpty() && CALLED.isEmpty())) {
                for (long key : FORCED) level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
                FORCED.clear();
                WAITING.clear();
                CALLED.clear();
            }
        }

        /** Gefallene kehren nach 30 Sekunden am Banner zurueck. */
        private void revive(ServerLevel level) {
            fallen.removeIf(tag -> {
                BlockPos camp = camps.get(tag.getUUID("Owner"));
                if (camp == null || level.getGameTime() - tag.getLong("Time") < 600
                        || !level.hasChunk(camp.getX() >> 4, camp.getZ() >> 4)
                        || !level.getBlockState(camp).is(SandWelt.TRIBE_BANNER.get())) return false;
                DesertNomad nomad = SandWelt.NOMAD.get().create(level);
                if (nomad == null) return false;
                nomad.moveTo(camp.getX() + 1.5, camp.getY(), camp.getZ() + 0.5, 0f, 0f);
                nomad.applyRole(tag.getInt("Role"));
                nomad.setPersistenceRequired();
                level.addFreshEntity(nomad);
                nomad.join(tag.getUUID("Owner"), tag.getString("Squad"), 0);
                nomad.goHome(camp, radius(tag.getUUID("Owner")));
                setDirty();
                return true;
            });
        }

        private static TribeData load(CompoundTag tag) {
            TribeData data = new TribeData();
            ListTag list = tag.getList("Members", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) data.members.put(list.getCompound(i).getUUID("Id"), list.getCompound(i));
            ListTag camps = tag.getList("Camps", Tag.TAG_COMPOUND);
            for (int i = 0; i < camps.size(); i++) {
                CompoundTag camp = camps.getCompound(i);
                if (camp.contains("Pos")) data.camps.put(camp.getUUID("Owner"), BlockPos.of(camp.getLong("Pos")));
                if (camp.contains("Radius")) data.radii.put(camp.getUUID("Owner"), camp.getInt("Radius"));
            }
            ListTag dead = tag.getList("Fallen", Tag.TAG_COMPOUND);
            for (int i = 0; i < dead.size(); i++) data.fallen.add(dead.getCompound(i));
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            list.addAll(members.values());
            tag.put("Members", list);
            ListTag places = new ListTag();
            Set<UUID> owners = new HashSet<>(camps.keySet());
            owners.addAll(radii.keySet());
            for (UUID owner : owners) {
                CompoundTag camp = new CompoundTag();
                camp.putUUID("Owner", owner);
                if (camps.containsKey(owner)) camp.putLong("Pos", camps.get(owner).asLong());
                camp.putInt("Radius", radius(owner));
                places.add(camp);
            }
            tag.put("Camps", places);
            ListTag dead = new ListTag();
            dead.addAll(fallen);
            tag.put("Fallen", dead);
            return tag;
        }
    }


    /** Raffinerie: nur in den Stadtfabriken. Rohoel in der Hand, Kristallstaub im Inventar. */
    public static class Refinery extends Block {
        public Refinery(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.AGE_15, 0)
                    .setValue(BlockStateProperties.LEVEL, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.AGE_15, BlockStateProperties.LEVEL);
        }

        private static boolean inFactory(Level level, BlockPos pos) {
            int dx = pos.getX() - (Math.floorDiv(pos.getX() - 384 + 768, 1536) * 1536 + 384);
            int dz = pos.getZ() - (Math.floorDiv(pos.getZ() - 384 + 768, 1536) * 1536 + 384);
            return level.dimension() == SandWelt.DESERT_PLANET && (long) dx * dz < 0
                    && Math.abs(Math.abs(dx) - 112) <= 18 && Math.abs(Math.abs(dz) - 40) <= 13;
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit) {
            if (level.isClientSide) return InteractionResult.SUCCESS;
            ItemStack oil = player.getItemInHand(hand);
            int dust = player.getInventory().countItem(SandWelt.ENERGY_DUST.get());
            String problem = !inFactory(level, pos) ? "Die Raffinerie arbeitet nur in den Fabriken der Stadt."
                    : state.getValue(BlockStateProperties.AGE_15) > 0 ? "Die Maschine läuft bereits."
                    : !oil.is(SandWelt.CRUDE_OIL.get()) || dust == 0 ? "Rohöl in die Hand nehmen, Kristallstaub dabeihaben." : null;
            if (problem != null) {
                player.displayClientMessage(Component.literal(problem), true);
                return InteractionResult.CONSUME;
            }
            int batch = Math.min(8, Math.min(oil.getCount(), dust));
            oil.shrink(batch);
            int open = batch;
            for (int i = 0; i < player.getInventory().getContainerSize() && open > 0; i++) {
                ItemStack stack = player.getInventory().getItem(i);
                if (!stack.is(SandWelt.ENERGY_DUST.get())) continue;
                int take = Math.min(open, stack.getCount());
                stack.shrink(take);
                open -= take;
            }
            level.setBlock(pos, state.setValue(BlockStateProperties.AGE_15, 1).setValue(BlockStateProperties.LEVEL, batch), 3);
            level.scheduleTick(pos, this, 20);
            return InteractionResult.CONSUME;
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            int age = state.getValue(BlockStateProperties.AGE_15);
            if (age == 0) return;
            level.playSound(null, pos, SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 2f, 1f);
            level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.5f, 0.6f);
            double x = pos.getX() + 0.5, y = pos.getY() + 1.1, z = pos.getZ() + 0.5;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 10, 0.3, 0.4, 0.3, 0.02);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 14, 0.4, 0.3, 0.4, 0.1);
            if (age < 10) {
                level.setBlock(pos, state.setValue(BlockStateProperties.AGE_15, age + 1), 3);
                level.scheduleTick(pos, this, 20);
                return;
            }
            popResource(level, pos.above(), new ItemStack(SandWelt.FUEL.get(), Math.max(1, state.getValue(BlockStateProperties.LEVEL))));
            level.setBlock(pos, defaultBlockState(), 3);
        }
    }

    /** Kleiner Sandwurm, den man mit leerer Hand einfangen kann. */
    public static class BabyWorm extends PathfinderMob {
        public BabyWorm(EntityType<? extends BabyWorm> type, Level level) {
            super(type, level);
        }

        public static AttributeSupplier.Builder createAttributes() {
            return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.2);
        }

        @Override
        protected void registerGoals() {
            goalSelector.addGoal(1, new PanicGoal(this, 1.5));
            goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0));
        }

        @Override
        protected InteractionResult mobInteract(Player player, InteractionHand hand) {
            if (!player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
            if (!level().isClientSide) {
                player.setItemInHand(hand, new ItemStack(SandWelt.BABY_WORM_ITEM.get()));
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public boolean removeWhenFarAway(double distance) {
            return false;
        }
    }

    /** Ins Wasser geworfen wird daraus das Wasser des Lebens. */
    public static class BabyWormItem extends Item {
        public BabyWormItem(Properties properties) {
            super(properties);
        }

        @Override
        public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
            if (!entity.level().isClientSide && entity.isInWater()) {
                entity.setItem(new ItemStack(SandWelt.WATER_OF_LIFE.get(), stack.getCount()));
                entity.playSound(SoundEvents.BOTTLE_FILL, 1f, 0.8f);
            }
            return false;
        }
    }

    public static class WaterOfLife extends Item {
        public WaterOfLife(Properties properties) {
            super(properties);
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
        }

        @Override
        public int getUseDuration(ItemStack stack) {
            return 32;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            return ItemUtils.startUsingInstantly(level, player, hand);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
            if (!level.isClientSide && user instanceof Player player) {
                player.getPersistentData().putBoolean("SandLife", true);
                player.getPersistentData().putBoolean("SandAddicted", false);
                player.displayClientMessage(Component.literal("Die Sucht ist gebändigt. Du siehst klar."), false);
                stack.shrink(1);
                if (stack.isEmpty()) return new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE);
                player.getInventory().add(new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE));
            }
            return stack;
        }
    }
}
