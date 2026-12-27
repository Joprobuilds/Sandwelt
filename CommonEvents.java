package de.sandwelt;

import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public class CommonEvents {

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

    @Mod.EventBusSubscriber(modid = SandWelt.ID)
    public static class ForgeBus {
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
            if (!fullSuit) {
                player.hurt(player.damageSources().dryOut(), 1f);
            }
        }
    }

    /**
     * Baut Stadt, Hoehlensiedlungen, Erntemaschinen und Trupps.
     * Jeder Chunk zeichnet nur seinen eigenen Ausschnitt, deshalb duerfen die Bauwerke beliebig gross sein.
     */
    public static class WorldFeature extends Feature<NoneFeatureConfiguration> {
        private static final int BASE = 92;

        public WorldFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        private static int nearest(int value, int size, int offset) {
            return Math.floorDiv(value - offset + size / 2, size) * size + offset;
        }

        private static boolean nearCity(int x, int z) {
            return Math.abs(x - nearest(x, 1536, 384)) < 130 && Math.abs(z - nearest(z, 1536, 384)) < 130;
        }

        private static boolean nearCave(int x, int z) {
            return Math.abs(x - nearest(x, 640, 160)) < 80 && Math.abs(z - nearest(z, 640, -288)) < 80;
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            int x0 = context.origin().getX() & ~15;
            int z0 = context.origin().getZ() & ~15;
            boolean built = false;

            for (int x = x0; x < x0 + 16; x++) {
                for (int z = z0; z < z0 + 16; z++) {
                    int cx = nearest(x, 1536, 384), cz = nearest(z, 1536, 384);
                    if (Math.abs(x - cx) <= 64 && Math.abs(z - cz) <= 64) {
                        city(level, x, z, x - cx, z - cz);
                        built = true;
                        continue;
                    }
                    int ax = nearest(x, 640, 160), az = nearest(z, 640, -288);
                    if (!nearCity(ax, az) && (x - ax) * (x - ax) + (z - az) * (z - az) <= 34 * 34) {
                        cave(level, x, z, x - ax, z - az);
                        built = true;
                        continue;
                    }
                    int hx = nearest(x, 768, -256), hz = nearest(z, 768, 192);
                    if (!nearCity(hx, hz) && !nearCave(hx, hz)
                            && Math.abs(x - hx) <= 23 && Math.abs(z - hz) <= 12) {
                        harvester(level, x, z, x - hx, z - hz);
                        built = true;
                    }
                }
            }

            // Seltene Soldaten-Trupps in der freien Wueste
            RandomSource random = context.random();
            if (!built && !nearCity(x0, z0) && !nearCave(x0, z0) && random.nextInt(350) == 0) {
                for (int i = 0; i < 10; i++) {
                    int x = x0 + 3 + (i % 5) * 2;
                    int z = z0 + 5 + (i / 5) * 3;
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    spawn(level, SandWelt.SOLDIER.get(), x, y, z);
                }
            }
            return true;
        }

        // ---------- Stadt und Palast ----------
        private void city(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int r = Math.max(ax, az);
            BlockState concrete = SandWelt.SAND_CONCRETE.get().defaultBlockState();
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            prepare(level, x, z, 60);
            set(level, x, BASE, z, ax <= 3 || az <= 3 ? stone : concrete);

            if (r >= 62) { // Stadtmauer mit vier Toren
                if (Math.min(ax, az) > 3) {
                    for (int h = 1; h <= 9; h++) set(level, x, BASE + h, z, concrete);
                    if ((ax + az) % 3 == 0) set(level, x, BASE + 10, z, stone);
                }
            } else if (r <= 26) {
                palace(level, x, z, dx, dz);
            } else if (ax >= 6 && az >= 6 && ax < 62 && az < 62) {
                int i = (ax - 6) / 14, j = (az - 6) / 14;
                int u = (ax - 6) % 14, v = (az - 6) % 14;
                if (i < 4 && j < 4 && !(i < 2 && j < 2) && u <= 10 && v <= 10) {
                    if (i == 2 && j == 1) flyer(level, x, z, u - 5, v - 5);
                    else house(level, x, z, u, v, 6 + (i * 3 + j * 5) % 5);
                }
            }

            // Laternen an den Hauptstrassen
            if ((ax == 4 && az % 10 == 0 && az > 27) || (az == 4 && ax % 10 == 0 && ax > 27)) {
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 3, z, Blocks.LANTERN.defaultBlockState());
            }
            // Wachen
            boolean gate = (ax == 5 && az == 59) || (az == 5 && ax == 59);
            boolean street = (ax == 2 && az % 16 == 8) || (az == 2 && ax % 16 == 8);
            if (gate || (street && r > 28 && r < 56)) spawn(level, SandWelt.SOLDIER.get(), x, BASE + 1, z);
        }

        private void palace(WorldGenLevel level, int x, int z, int dx, int dz) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            int r = Math.max(ax, az);
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            BlockState concrete = SandWelt.SAND_CONCRETE.get().defaultBlockState();
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            set(level, x, BASE, z, dx % 8 == 0 && dz % 8 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : stone);

            boolean door = dz > 0 && ax <= 3;
            for (int h = 1; h <= 26; h++) {
                int outer = 26 - h * 6 / 10;           // schraege Waende
                if (r > outer) break;
                BlockState state = null;
                if (r >= outer - 2 || h >= 24) {
                    state = h % 6 == 0 ? concrete : stone;
                    // grosse abgedunkelte Panoramafenster
                    if (h >= 8 && h <= 14 && Math.min(ax, az) <= 9 && r >= outer - 2) {
                        state = Math.min(ax, az) % 5 == 0 ? metal : Blocks.TINTED_GLASS.defaultBlockState();
                    }
                    if (door && h <= 7) state = null;
                } else if (ax >= 8 && ax <= 9 && Math.floorMod(dz, 7) <= 1) {
                    state = h == 6 ? Blocks.SHROOMLIGHT.defaultBlockState() : concrete; // Saeulenhalle
                }
                if (state != null) set(level, x, BASE + h, z, state);
            }

            // Teppich, Podest und Thron
            if (ax <= 2 && dz > -7 && dz <= 26) set(level, x, BASE + 1, z, Blocks.RED_CARPET.defaultBlockState());
            if (ax <= 6 && dz >= -17 && dz <= -7) set(level, x, BASE + 1, z, concrete);
            if (ax <= 4 && dz >= -16 && dz <= -9) set(level, x, BASE + 2, z, stone);
            if (ax <= 1 && dz == -13) set(level, x, BASE + 3, z, Blocks.GOLD_BLOCK.defaultBlockState());
            if (ax <= 2 && dz == -14) {
                for (int h = 3; h <= 6; h++) set(level, x, BASE + h, z, metal);
            }
            if (ax == 6 && (dz == 3 || dz == 11 || dz == -3)) spawn(level, SandWelt.SOLDIER.get(), x, BASE + 1, z);
        }

        private void house(WorldGenLevel level, int x, int z, int u, int v, int height) {
            BlockState concrete = SandWelt.SAND_CONCRETE.get().defaultBlockState();
            BlockState stone = SandWelt.PALACE_STONE.get().defaultBlockState();
            boolean wall = u == 0 || u == 10 || v == 0 || v == 10;
            boolean corner = (u == 0 || u == 10) && (v == 0 || v == 10);
            for (int h = 1; h <= height; h++) {
                if (h == height) {
                    set(level, x, BASE + h, z, stone);
                } else if (wall) {
                    boolean door = v == 0 && u >= 4 && u <= 6 && h <= 3;
                    boolean window = (h == 3 || h == 4) && !corner && (u + v) % 4 != 0;
                    if (!door) {
                        set(level, x, BASE + h, z, window ? Blocks.TINTED_GLASS.defaultBlockState() : concrete);
                    }
                }
            }
            if (wall) return;
            if (u >= 3 && u <= 7 && v >= 4 && v <= 8) set(level, x, BASE + 1, z, Blocks.ORANGE_CARPET.defaultBlockState());
            if (u == 2 && v >= 6 && v <= 7) { // Metalltisch
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState());
            }
            if (u == 8 && v == 8) set(level, x, BASE + 1, z, Blocks.BARREL.defaultBlockState());
            if (u == 5 && v == 5) {
                set(level, x, BASE + height - 1, z,
                        Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        /** Insektenartiges Fluggeraet mit vier Libellenfluegeln. */
        private void flyer(WorldGenLevel level, int x, int z, int u, int v) {
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            if (u == 0 && v >= -5 && v <= 4) set(level, x, BASE + 3, z, metal);
            if (Math.abs(u) <= 1 && v >= 0 && v <= 3) set(level, x, BASE + 3, z, metal);
            if (u == 0 && v >= 3 && v <= 4) set(level, x, BASE + 4, z, Blocks.TINTED_GLASS.defaultBlockState());
            if (Math.abs(u) == 1 && (v == 0 || v == 3)) {
                set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
                set(level, x, BASE + 2, z, Blocks.IRON_BARS.defaultBlockState());
            }
            int au = Math.abs(u);
            if (au >= 2 && au <= 5 && (v == au / 2 + 1 || v == -au / 2 || v == au / 2 + 2)) {
                set(level, x, BASE + 4, z, Blocks.IRON_TRAPDOOR.defaultBlockState());
            }
            if (au == 1 && v >= 0 && v <= 2) set(level, x, BASE + 4, z, metal);
        }

        // ---------- Hoehlensiedlung der Nomaden ----------
        private void cave(WorldGenLevel level, int x, int z, int dx, int dz) {
            double d = Math.sqrt(dx * dx + dz * dz);
            int top = (int) Math.round(30 * (1 - Math.pow(d / 34.0, 4))) + Math.floorMod(x * 7 + z * 13, 3) - 1;
            BlockState red = Blocks.RED_SANDSTONE.defaultBlockState();
            prepare(level, x, z, 45);
            set(level, x, BASE, z, red);

            double roof = d < 20 ? 12 - 6 * (d / 20) * (d / 20) : 0;
            boolean tunnel = Math.abs(dx) <= 2 || Math.abs(dz) <= 2;
            for (int h = 1; h <= top; h++) {
                if (h <= roof || (tunnel && h <= 4 && d >= 18)) continue;
                set(level, x, BASE + h, z, h % 7 < 2 ? Blocks.RED_TERRACOTTA.defaultBlockState()
                        : h % 7 == 4 ? Blocks.ORANGE_TERRACOTTA.defaultBlockState() : red);
            }
            if (d >= 19) return;

            int ax = Math.abs(dx), az = Math.abs(dz);
            if (ax >= 7 && ax <= 11 && az >= 7 && az <= 11) { // vier Schlafplaetze
                set(level, x, BASE + 1, z, Blocks.BROWN_CARPET.defaultBlockState());
            }
            if (ax == 12 && az == 9) set(level, x, BASE + 1, z, Blocks.BARREL.defaultBlockState());
            if (ax == 9 && az == 12) set(level, x, BASE + 1, z, Blocks.LANTERN.defaultBlockState());
            if (dx == 0 && dz == 0) set(level, x, BASE + 1, z, Blocks.CAMPFIRE.defaultBlockState());
            if (ax % 8 == 4 && az % 8 == 4) {
                set(level, x, BASE + (int) roof, z,
                        Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
            // Trupp aus 10 Nomaden
            if ((az == 5 && (ax == 0 || ax == 4)) || (az == 0 && (ax == 5 || ax == 14))) {
                spawn(level, SandWelt.NOMAD.get(), x, BASE + 1, z);
            }
        }

        // ---------- Riesige Erntemaschine ----------
        private void harvester(WorldGenLevel level, int x, int z, int dx, int dz) {
            int az = Math.abs(dz);
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();
            BlockState glass = Blocks.TINTED_GLASS.defaultBlockState();
            prepare(level, x, z, 30);

            // Ketten
            if (az >= 7 && az <= 11 && dx >= -18 && dx <= 18) {
                for (int h = 1; h <= 4; h++) {
                    boolean rounded = Math.abs(dx) > 16 && (h == 1 || h == 4);
                    if (!rounded) set(level, x, BASE + h, z, (dx % 4 == 0 && az == 11) ? Blocks.IRON_BLOCK.defaultBlockState() : metal);
                }
            }
            // Hohler Rumpf mit Frachtraum
            if (dx >= -16 && dx <= 16 && az <= 8) {
                for (int h = 4; h <= 11; h++) {
                    boolean wall = dx == -16 || dx == 16 || az == 8 || h == 4 || h == 11;
                    boolean door = dx == -16 && az <= 1 && h >= 5 && h <= 7;
                    boolean window = az == 8 && (h == 7 || h == 8) && Math.floorMod(dx, 6) <= 2;
                    if (wall && !door) set(level, x, BASE + h, z, window ? glass : metal);
                }
                if (dx % 8 == 0 && az == 3) set(level, x, BASE + 11, z, Blocks.SEA_LANTERN.defaultBlockState());
            }
            // Treppe zum Eingang hinten
            if (dx <= -17 && dx >= -20 && az <= 1) {
                for (int h = 1; h <= 21 + dx; h++) set(level, x, BASE + h, z, metal);
            }
            // Fuehrerkanzel
            if (dx >= 6 && dx <= 15 && az <= 5) {
                for (int h = 12; h <= 16; h++) {
                    if (h == 16) set(level, x, BASE + h, z, metal);
                    else if (dx == 6 || dx == 15 || az == 5) set(level, x, BASE + h, z, h >= 13 && h <= 14 ? glass : metal);
                }
            }
            // Schornsteine
            if (dx >= -13 && dx <= -11 && az >= 3 && az <= 5) {
                for (int h = 12; h <= 19; h++) set(level, x, BASE + h, z, metal);
            }
            // Schaufel vorne
            if (dx >= 17 && dx <= 22 && az <= 11) {
                if (dx <= 19) set(level, x, BASE + 5, z, metal);
                if (dx >= 20) set(level, x, BASE + (dx == 20 ? 4 : dx == 21 ? 3 : 2), z, metal);
                if (dx == 22 && az % 2 == 0) set(level, x, BASE + 1, z, Blocks.IRON_BARS.defaultBlockState());
            }
            // Truhen
            if (dx == 14 && az % 2 == 1 && az <= 5) {
                BlockPos chest = new BlockPos(x, BASE + 5, z);
                level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
                RandomizableContainerBlockEntity.setLootTable(level, level.getRandom(), chest,
                        new ResourceLocation(SandWelt.ID, "chests/harvester"));
            }
            // Wachen aussen und im Frachtraum
            if ((az == 12 && Math.floorMod(dx, 10) == 0 && Math.abs(dx) <= 10) || (dx == 23 && az == 4)) {
                spawn(level, SandWelt.SOLDIER.get(), x, BASE + 1, z);
            }
            if (az == 4 && (dx == -6 || dx == 6)) spawn(level, SandWelt.SOLDIER.get(), x, BASE + 5, z);
        }

        // ---------- Hilfen ----------
        /** Fundament bis BASE auffuellen und den Platz darueber freiraeumen. */
        private void prepare(WorldGenLevel level, int x, int z, int clear) {
            for (int y = BASE - 24; y <= BASE; y++) {
                set(level, x, y, z, Blocks.SANDSTONE.defaultBlockState());
            }
            for (int y = BASE + 1; y <= BASE + clear; y++) {
                if (!level.isEmptyBlock(new BlockPos(x, y, z))) set(level, x, y, z, Blocks.AIR.defaultBlockState());
            }
        }

        private static void set(WorldGenLevel level, int x, int y, int z, BlockState state) {
            level.setBlock(new BlockPos(x, y, z), state, 2);
        }

        private static void spawn(WorldGenLevel level, EntityType<? extends Mob> type, int x, int y, int z) {
            Mob mob = type.create(level.getLevel());
            if (mob == null) return;
            BlockPos pos = new BlockPos(x, y, z);
            mob.moveTo(x + 0.5, y, z + 0.5, 0f, 0f);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
            mob.setPersistenceRequired();
            level.addFreshEntityWithPassengers(mob);
        }
    }
}
