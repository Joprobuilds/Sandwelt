package de.sandwelt;

import com.mojang.serialization.MapCodec;
import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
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
    static final int CITY = 106;    // halbe Stadtbreite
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
            double mask = fade(cityDistance(x, z), CITY + 8, CITY + 80);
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

    private record Slot(EntityType<? extends Mob> type, int x, int y, int z) {
        // y = 0 bedeutet: auf die Oberflaeche setzen
    }

    @Mod.EventBusSubscriber(modid = SandWelt.ID)
    public static class ForgeBus {
        // Gruppen, die bereits da sind. Sie werden erst neu, wenn alle Spieler weg waren.
        private static final Set<String> ACTIVE = new HashSet<>();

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
            Map<EntityType<?>, Integer> present = new HashMap<>();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, area)) present.merge(mob.getType(), 1, Integer::sum);

            for (Slot slot : slots) {
                int have = present.getOrDefault(slot.type(), 0);
                if (have > 0) {
                    present.put(slot.type(), have - 1);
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
                level.addFreshEntity(mob);
            }
            ACTIVE.add(key);
        }

        /** Stadt in vier Vierteln: jedes dritte Haus hat einen Soldaten und einen Dorfbewohner. */
        private static void city(ServerLevel level, int px, int pz, Set<String> close) {
            int cx = nearest(px, 1536, 384), cz = nearest(pz, 1536, 384);
            if (Math.abs(px - cx) > 400 || Math.abs(pz - cz) > 400) return;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    List<Slot> slots = new ArrayList<>();
                    int house = 0;
                    for (int i = 0; i < 8; i++) {
                        for (int j = 0; j < 8; j++) {
                            if (!isHouse(i, j) || house++ % 3 != 0) continue;
                            int x = cx + sx * (9 + 12 * i), z = cz + sz * (9 + 12 * j);
                            slots.add(new Slot(SandWelt.SOLDIER.get(), x, BASE + 1, cz + sz * (3 + 12 * j)));
                            slots.add(new Slot(EntityType.VILLAGER, x, BASE + 1, z));
                        }
                    }
                    // Palastwache
                    slots.add(new Slot(SandWelt.SOLDIER.get(), cx + sx * 6, BASE + 1, cz + sz * 20));
                    slots.add(new Slot(SandWelt.SOLDIER.get(), cx + sx * 7, BASE + 1, cz + sz * 44));
                    group(level, "city" + cx + "," + cz + "," + sx + "," + sz, px, pz,
                            cx + sx * 53, cz + sz * 53, 110, 210, 54, slots, close);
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
                    for (int n = 0; n < 10; n++) {
                        slots.add(new Slot(SandWelt.NOMAD.get(), c[0] - 8 + (n % 5) * 4, 97, c[1] + (n < 5 ? -5 : 5)));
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
                    if (cityDistance(x, z) < 200 || (h != null && Math.hypot(h[0] - x, h[1] - z) < 100)) continue;
                    List<Slot> slots = new ArrayList<>();
                    for (int n = 0; n < 10; n++) {
                        slots.add(new Slot(SandWelt.SOLDIER.get(), x + (n % 5) * 2, 0, z + (n / 5) * 3));
                    }
                    group(level, "patrol" + i + "," + j, px, pz, x, z, 96, 160, 64, slots, close);
                }
            }
        }
    }

    static boolean isHouse(int i, int j) {
        return i < 8 && j < 8 && !(i < 5 && j < 5) && !(i == 6 && j == 2);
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
                    int[] h = harvesterNear(x, z);
                    if (h != null && Math.abs(x - h[0]) <= 23 && Math.abs(z - h[1]) <= 12) {
                        harvester(level, x, z, x - h[0], z - h[1]);
                        continue;
                    }
                    for (int[] c : caves) cave(level, x, z, x - c[0], z - c[1]);
                }
            }
            return true;
        }

        // ---------- Stadt ----------
        private void city(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int r = Math.max(ax, az);
            BlockState light = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState orange = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
            prepare(level, x, z, 60);
            set(level, x, BASE, z, ax <= 3 || az <= 3 ? orange : light);

            if (r >= CITY - 1) { // Mauer mit vier Toren
                if (Math.min(ax, az) > 3) {
                    for (int h = 1; h <= 9; h++) set(level, x, BASE + h, z, h >= 8 ? orange : light);
                }
            } else if (r <= PALACE) {
                palace(level, x, z, dx, dz);
            } else if (ax >= 5 && az >= 5) {
                int i = (ax - 5) / 12, j = (az - 5) / 12;
                int u = (ax - 5) % 12, v = (az - 5) % 12;
                if (isHouse(i, j) && u <= 8 && v <= 8) {
                    house(level, x, z, u, v, 5 + (i * 3 + j * 5) % 3, dz > 0 ? Direction.SOUTH : Direction.NORTH);
                } else if (i == 6 && j == 2) {
                    flyer(level, x, z, u - 4, v - 4);
                }
            }
            if ((ax == 4 && az % 12 == 0 && az > PALACE) || (az == 4 && ax % 12 == 0 && ax > PALACE)) {
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 3, z, Blocks.LANTERN.defaultBlockState());
            }
        }

        private void house(WorldGenLevel level, int x, int z, int u, int v, int height, Direction inward) {
            BlockState light = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState orange = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
            boolean wall = u == 0 || u == 8 || v == 0 || v == 8;
            boolean window = (v == 0 && u == 2) || (v == 8 && u == 4) || ((u == 0 || u == 8) && v == 4);
            for (int h = 1; h <= height; h++) {
                if (h == height) set(level, x, BASE + h, z, orange);
                else if (wall) set(level, x, BASE + h, z, window && h == 3 ? Blocks.TINTED_GLASS.defaultBlockState() : light);
            }
            if (v == 0 && u == 4) {
                BlockState door = SandWelt.GRAY_DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, inward);
                set(level, x, BASE + 1, z, door);
                set(level, x, BASE + 2, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }
            if (wall) return;
            if (u >= 3 && u <= 5 && v >= 3 && v <= 5) set(level, x, BASE + 1, z, Blocks.ORANGE_CARPET.defaultBlockState());
            if (u == 1 && v >= 5 && v <= 6) table(level, x, BASE + 1, z);
            if (u == 7 && v == 7) set(level, x, BASE + 1, z, Blocks.BARREL.defaultBlockState());
            if (u == 4 && v == 4) {
                set(level, x, BASE + height - 1, z,
                        Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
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
                    boolean way = Math.abs(dz + 28) <= 1 || Math.abs(dz + 4) <= 1
                            || Math.abs(dz - 18) <= 1 || Math.abs(dz - 36) <= 1;
                    if (!way || h > 4) state = stone;
                } else if (ax > 14 && h == 12) {           // Decke der Seitenraeume
                    state = stone;
                } else if (ax > 14 && h < 12 && (dz == -18 || dz == 6 || dz == 28)) {
                    if (ax < 23 || ax > 25 || h > 4) state = stone;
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
            if (ax > 16 && ax < 40) rooms(level, x, z, dx, dz, ax);
        }

        /** Acht verschieden eingerichtete Raeume, je vier pro Seite. */
        private void rooms(WorldGenLevel level, int x, int z, int dx, int dz, int ax) {
            if (dz == -18 || dz == 6 || dz == 28 || dz < -38 || dz > 40) return;
            int room = (dz < -18 ? 0 : dz < 6 ? 1 : dz < 28 ? 2 : 3) + (dx < 0 ? 0 : 4);
            int mid = dz < -18 ? -28 : dz < 6 ? -6 : dz < 28 ? 17 : 34;
            int m = Math.abs(dz - mid);
            int y = BASE + 1;
            if (ax == 24 && m == 0) {
                set(level, x, BASE + 11, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            switch (room) {
                case 0 -> { // Lager
                    if (ax % 4 == 0 && m % 4 >= 2) set(level, x, y, z, Blocks.BARREL.defaultBlockState());
                }
                case 1 -> { // Bibliothek
                    if (ax % 5 == 0 && m >= 3 && m <= 8) {
                        for (int h = 0; h < 3; h++) set(level, x, y + h, z, Blocks.BOOKSHELF.defaultBlockState());
                    }
                }
                case 2 -> { // Speisesaal
                    if (ax >= 21 && ax <= 31 && m == 0) table(level, x, y, z);
                    else if (ax >= 20 && ax <= 32 && m <= 3) set(level, x, y, z, Blocks.BROWN_CARPET.defaultBlockState());
                }
                case 3 -> { // Wachraum
                    if (ax == 36 && m % 2 == 0 && m < 8) {
                        set(level, x, y, z, Blocks.IRON_BARS.defaultBlockState());
                        set(level, x, y + 1, z, Blocks.IRON_BARS.defaultBlockState());
                    }
                    if (ax == 22 && m <= 2) table(level, x, y, z);
                }
                case 4 -> { // Kommandoraum
                    if (ax >= 23 && ax <= 27 && m <= 2) set(level, x, y, z, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
                    if (ax == 34 && m % 3 == 0 && m < 8) table(level, x, y, z);
                }
                case 5 -> { // Ruheraum
                    if (ax >= 20 && ax <= 32 && m <= 6) {
                        set(level, x, y, z, ((ax + m) % 4 < 2 ? Blocks.ORANGE_CARPET : Blocks.RED_CARPET).defaultBlockState());
                    }
                }
                case 6 -> { // Schatzkammer
                    if (ax == 34 && m <= 1) set(level, x, y, z, Blocks.GOLD_BLOCK.defaultBlockState());
                    if (ax == 30 && m == 3) chest(level, x, y, z);
                }
                default -> { // Innengarten
                    if (ax >= 20 && ax <= 30 && m <= 5) {
                        set(level, x, BASE, z, Blocks.SAND.defaultBlockState());
                        if (ax % 4 == 0 && m % 3 == 0) set(level, x, y, z, Blocks.CACTUS.defaultBlockState());
                    }
                }
            }
        }

        private void flyer(WorldGenLevel level, int x, int z, int u, int v) {
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            int au = Math.abs(u);
            if (u == 0 && v >= -4 && v <= 4) set(level, x, BASE + 3, z, metal);
            if (au <= 1 && v >= 0 && v <= 3) set(level, x, BASE + 3, z, metal);
            if (u == 0 && v == 3) set(level, x, BASE + 4, z, Blocks.TINTED_GLASS.defaultBlockState());
            if (au == 1 && (v == 0 || v == 3)) {
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.IRON_BARS.defaultBlockState());
            }
            if (au >= 2 && au <= 4 && (v == au / 2 + 1 || v == -au / 2)) {
                set(level, x, BASE + 4, z, Blocks.IRON_TRAPDOOR.defaultBlockState());
            }
            if (au == 1 && v >= 0 && v <= 2) set(level, x, BASE + 4, z, metal);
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
                if (ax == 11 && az == 8) set(level, x, 97, z, Blocks.BARREL.defaultBlockState());
                if (ax == 8 && az == 11) set(level, x, 97, z, Blocks.LANTERN.defaultBlockState());
                if (dx == 0 && dz == 0) set(level, x, 97, z, Blocks.CAMPFIRE.defaultBlockState());
                if (ax == 6 && az == 6) {
                    set(level, x, 96 + roof, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                }
            } else if ((ax <= 1 || az <= 1) && d < 48) {
                // Gaenge nach draussen, als flache Treppe hinunter
                int floor = Math.max(91, 96 - (int) ((d - 16) / 4));
                set(level, x, floor, z, red);
                for (int h = 1; h <= 4; h++) set(level, x, floor + h, z, air);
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
}
