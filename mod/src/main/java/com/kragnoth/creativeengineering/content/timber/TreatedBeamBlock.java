package com.kragnoth.creativeengineering.content.timber;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.girder.GirderBlock;
import com.simibubi.create.foundation.placement.IPlacementHelper;
import com.simibubi.create.foundation.placement.PlacementHelpers;
import net.minecraft.world.item.BlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Creosote-treated timber beam. Uses Create's girder logic as-is (connects along X / Z, stands as a post, grows
 * top/bottom stubs against blocks above and below, joins Create's metal girders), with our own heavy-timber models.
 * Placement helper as on Create's girders: click a beam with a beam to extend the run (ghost preview shown).
 * The one thing it doesn't do is take a shaft: Create would swap it for its metal encased girder.
 */
public class TreatedBeamBlock extends GirderBlock {
    /** Registered once, like Create's own girder helper; also drives the client-side ghost preview. */
    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new TreatedBeamPlacementHelper());

    public TreatedBeamBlock(Properties properties) {
        super(properties);
    }

    /** Create's girder forgets its X run on a quarter turn, so a lying beam in a turned schematic lost its timber. */
    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        BlockState out = super.rotate(state, rotation);
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? out.setValue(Z, state.getValue(X)) : out;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.is(AllBlocks.SHAFT.asItem())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (helper.matchesItem(stack) && stack.getItem() instanceof BlockItem item) {
            return helper.getOffset(player, level, state, pos, hit).placeInWorld(level, item, player, hand, hit);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
}
