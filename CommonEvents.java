package de.sandwelt;

import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
import net.minecraft.core.BlockPos;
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

    /** Eine Erntemaschine mit Frachtraum, Truhen und Wachen. */
    public static class HarvesterFeature extends Feature<NoneFeatureConfiguration> {
        public HarvesterFeature() {
            super(NoneFeatureConfiguration.CODEC);
        }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            WorldGenLevel level = context.level();
            BlockPos o = context.origin();
            BlockState metal = SandWelt.DARK_METAL.get().defaultBlockState();

            // Raupenketten mit Stuetzen bis zum Boden
            for (int x = -5; x <= 5; x++) {
                for (int z : new int[]{-3, 3}) {
                    for (int y = -4; y <= 1; y++) set(level, o, x, y, z, metal);
                }
            }
            // Hohler Rumpf
            for (int x = -4; x <= 4; x++) {
                for (int y = 2; y <= 5; y++) {
                    for (int z = -2; z <= 2; z++) {
                        boolean wall = x == -4 || x == 4 || y == 2 || y == 5 || Math.abs(z) == 2;
                        set(level, o, x, y, z, wall ? metal : Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // Eingang hinten mit Stufen
            set(level, o, -4, 3, 0, Blocks.AIR.defaultBlockState());
            set(level, o, -4, 4, 0, Blocks.AIR.defaultBlockState());
            set(level, o, -5, 0, 0, metal);
            set(level, o, -5, 1, 0, metal);
            set(level, o, -6, 0, 0, metal);
            // Fuehrerkanzel, Schornsteine, Schaufel
            for (int x = 2; x <= 4; x++) {
                for (int z = -1; z <= 1; z++) set(level, o, x, 6, z, Blocks.TINTED_GLASS.defaultBlockState());
            }
            for (int y = 6; y <= 8; y++) {
                set(level, o, -3, y, -1, metal);
                set(level, o, -3, y, 1, metal);
            }
            for (int z = -3; z <= 3; z++) {
                set(level, o, 5, 2, z, metal);
                set(level, o, 6, 1, z, Blocks.IRON_BARS.defaultBlockState());
            }
            set(level, o, 0, 4, 0, Blocks.AIR.defaultBlockState());
            set(level, o, 0, 5, 0, Blocks.SEA_LANTERN.defaultBlockState());

            for (int z : new int[]{-1, 1}) {
                BlockPos chest = o.offset(3, 3, z);
                level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 2);
                RandomizableContainerBlockEntity.setLootTable(level, context.random(), chest,
                        new ResourceLocation(SandWelt.ID, "chests/harvester"));
            }

            // Wachen
            int[][] guards = {{7, 0}, {-7, 2}, {0, 5}, {0, -5}};
            for (int[] g : guards) {
                BlockPos pos = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, o.offset(g[0], 0, g[1]));
                DesertSoldier soldier = SandWelt.SOLDIER.get().create(level.getLevel());
                if (soldier == null) continue;
                soldier.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                soldier.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
                soldier.setPersistenceRequired();
                level.addFreshEntityWithPassengers(soldier);
            }
            return true;
        }

        private static void set(WorldGenLevel level, BlockPos origin, int x, int y, int z, BlockState state) {
            level.setBlock(origin.offset(x, y, z), state, 2);
        }
    }
}
