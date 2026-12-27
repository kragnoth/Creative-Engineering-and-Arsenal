package com.kragnoth.creativeengineering.content.petroleum;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Walking Beam Bearing: no logic of its own; it carries the beam's drawing and a goggle summary of the rig. */
public class BeamBearingBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    @Nullable
    private PumpjackRig rig;
    private int rescan;

    public BeamBearingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public Direction facing() {
        return getBlockState().getValue(BeamBearingBlock.FACING);
    }

    /** The rig around this bearing. The client keeps what it found for a few ticks: the beam asks every frame. */
    public PumpjackRig rig() {
        if (rig == null || !level.isClientSide()) {
            rig = PumpjackRig.fromBearing(level, worldPosition, facing());
        }
        return rig;
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide() && ++rescan >= PumpjackBlockEntity.CLIENT_RESCAN) {
            rescan = 0;
            rig = PumpjackRig.fromBearing(level, worldPosition, facing());
        }
    }

    /** The crank angle to draw (radians): the gearbox's, or a level beam with no gearbox. */
    public float crankAngle(PumpjackRig rig, float pt) {
        if (rig.gearbox() != null && level.getBlockEntity(rig.gearbox()) instanceof PumpjackBlockEntity g) {
            return g.crankAngle(pt);
        }
        return (float) Math.PI / 2;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        return PumpjackBlockEntity.rigTooltip(tooltip, level, rig());
    }

    /** What the renderer draws around this block (26.1.2 asks the renderer: its getRenderBoundingBox returns this). */
    public AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(7, 1, 7).expandTowards(0, -PumpjackRig.MAX_H - 1, 0);   // beam ends, cranks, rod
    }
}
