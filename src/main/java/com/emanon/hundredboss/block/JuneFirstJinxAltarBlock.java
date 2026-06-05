package com.emanon.hundredboss.block;

import com.emanon.hundredboss.boss.JuneFirstJinxArena;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class JuneFirstJinxAltarBlock extends Block {
    private static final Direction[] SAPLING_DIRECTIONS = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public JuneFirstJinxAltarBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        return trySummon(level, pos, player) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }

        return trySummon(level, pos, player) ? ItemInteractionResult.CONSUME : ItemInteractionResult.FAIL;
    }

    private boolean trySummon(Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            showMessage(player, "message.hundredbossfight.junefirstjinx_altar.peaceful");
            return false;
        }

        if (pos.getY() + JuneFirstJinxArena.WALL_HEIGHT + 1 >= serverLevel.getMaxBuildHeight()) {
            showMessage(player, "message.hundredbossfight.junefirstjinx_altar.not_enough_height");
            return false;
        }

        if (!hasSaplings(level, pos)) {
            showMessage(player, "message.hundredbossfight.junefirstjinx_altar.missing_saplings");
            return false;
        }

        if (!hasDirtFoundation(level, pos)) {
            showMessage(player, "message.hundredbossfight.junefirstjinx_altar.missing_dirt");
            return false;
        }

        if (JuneFirstJinxArena.hasNearbyEncounter(serverLevel, pos)) {
            showMessage(player, "message.hundredbossfight.junefirstjinx_altar.nearby_encounter");
            return false;
        }

        JuneFirstJinxArena.beginSummon(serverLevel, pos);
        showMessage(player, "message.hundredbossfight.junefirstjinx_altar.success");
        return true;
    }

    private static boolean hasSaplings(Level level, BlockPos pos) {
        for (Direction direction : SAPLING_DIRECTIONS) {
            if (!level.getBlockState(pos.relative(direction)).is(BlockTags.SAPLINGS)) {
                return false;
            }
        }

        return true;
    }

    private static boolean hasDirtFoundation(Level level, BlockPos pos) {
        for (int xOffset = -1; xOffset <= 1; xOffset++) {
            for (int zOffset = -1; zOffset <= 1; zOffset++) {
                if (!isDirtOrGrass(level.getBlockState(pos.offset(xOffset, -1, zOffset)))) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean isDirtOrGrass(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK);
    }

    private static void showMessage(Player player, String translationKey) {
        player.displayClientMessage(Component.translatable(translationKey), true);
    }
}
