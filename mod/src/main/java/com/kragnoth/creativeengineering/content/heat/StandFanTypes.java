package com.kragnoth.creativeengineering.content.heat;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Campfire Stands as fan catalysts: air blows through them (create:fan_transparent), a lit campfire smokes and a lit
 * soul campfire haunts. Create's own types go by block tags, which can't see the stand's fire.
 */
public final class StandFanTypes {
    public static final DeferredRegister<FanProcessingType> TYPES =
            DeferredRegister.create(CreateRegistries.FAN_PROCESSING_TYPE, CreativeEngineering.MODID);

    static {
        TYPES.register("stand_smoking", Smoking::new);
        TYPES.register("stand_haunting", Haunting::new);
    }

    private StandFanTypes() {}

    private static boolean burns(Level level, BlockPos pos, CampfireStandBlock.Fire fire) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof CampfireStandBlock && s.getValue(CampfireStandBlock.LIT) && s.getValue(CampfireStandBlock.FIRE) == fire;
    }

    private static final class Smoking extends AllFanProcessingTypes.SmokingType {
        @Override
        public boolean isValidAt(Level level, BlockPos pos) {
            return burns(level, pos, CampfireStandBlock.Fire.CAMPFIRE);
        }
    }

    private static final class Haunting extends AllFanProcessingTypes.HauntingType {
        @Override
        public boolean isValidAt(Level level, BlockPos pos) {
            return burns(level, pos, CampfireStandBlock.Fire.SOUL);
        }
    }
}
