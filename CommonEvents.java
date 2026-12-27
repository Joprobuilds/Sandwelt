package de.sandwelt;

import de.sandwelt.entity.DesertNomad;
import de.sandwelt.entity.DesertSoldier;
import de.sandwelt.entity.Sandworm;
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
}
