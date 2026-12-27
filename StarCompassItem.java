package de.sandwelt;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class StarCompassItem extends Item {
    public StarCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            ServerLevel target = serverPlayer.getServer().getLevel(
                    level.dimension() == SandWelt.DESERT_PLANET ? Level.OVERWORLD : SandWelt.DESERT_PLANET);
            if (target != null) {
                int x = player.getBlockX();
                int z = player.getBlockZ();
                target.getChunk(x >> 4, z >> 4);
                int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                serverPlayer.teleportTo(target, x + 0.5, y + 1, z + 0.5, player.getYRot(), player.getXRot());
                player.getCooldowns().addCooldown(this, 100);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
