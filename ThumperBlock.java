package de.sandwelt;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;

public class ThumperBlock extends Block {
    // 0 = aus, 1 bis 10 = klopft
    public static final IntegerProperty AGE = BlockStateProperties.AGE_15;

    public ThumperBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && state.getValue(AGE) == 0) {
            if (level.getBlockState(pos.below()).is(BlockTags.SAND)) {
                level.setBlock(pos, state.setValue(AGE, 1), 3);
                level.scheduleTick(pos, this, 20);
            } else {
                player.displayClientMessage(Component.translatable("message.sandwelt.need_sand"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age == 0) return;
        level.playSound(null, pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 4f, 0.8f);
        level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.6f, 0.5f);
        if (age < 10) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 3);
            level.scheduleTick(pos, this, 20);
            return;
        }
        level.setBlock(pos, state.setValue(AGE, 0), 3);
        BlockPos target = pos.offset(random.nextBoolean() ? 10 : -10, 0, random.nextBoolean() ? 10 : -10);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target);
        SandWelt.SANDWORM.get().spawn(level, ground, MobSpawnType.EVENT);
        level.playSound(null, ground, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 4f, 0.6f);
    }
}
