package com.kragnoth.creativeengineering.registry;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Create's Mechanical Arm has no generic "any inventory" target: each block it can use is a registered point type.
 * The default ArmInteractionPoint goes through the block's item capability, which is our compact oven view.
 */
public final class ModArmPoints {
    private ModArmPoints() {}

    public static final ArmInteractionPointType COKE_OVEN = new ArmInteractionPointType() {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.is(ModBlocks.COKE_OVEN_BRICKS.get());
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new ArmInteractionPoint(this, level, pos, state);
        }
    };

    public static final ArmInteractionPointType BLAST_FURNACE = new ArmInteractionPointType() {
        @Override
        public boolean canCreatePoint(Level level, BlockPos pos, BlockState state) {
            return state.is(ModBlocks.BLAST_FURNACE_BRICKS.get());
        }

        @Override
        public ArmInteractionPoint createPoint(Level level, BlockPos pos, BlockState state) {
            return new ArmInteractionPoint(this, level, pos, state);
        }
    };

    /** Common setup, on the main thread. The ids are what arms save. The port keeps the types in a plain sorted map, not a registry. */
    public static void register() {
        ArmInteractionPointType.register(CreativeEngineering.id("coke_oven"), COKE_OVEN);
        ArmInteractionPointType.register(CreativeEngineering.id("blast_furnace"), BLAST_FURNACE);
        ArmInteractionPointType.init();   // sorts again
    }
}
