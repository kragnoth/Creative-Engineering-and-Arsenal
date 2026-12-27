package com.kragnoth.creativeengineering.content.storage;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.kragnoth.creativeengineering.content.shared.TankForming;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Create's tank block entity under our type; exposes the handler Create keeps (Create registers it for its own type only). */
public class SteelTankBlockEntity extends FluidTankBlockEntity {
    public SteelTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ResourceHandler<FluidResource> capability() {
        return currentCapability();
    }

    // Forming as Create does it, but without losing fluid (TankForming): the calls Create's handler makes report this block

    @Override
    protected void updateConnectivity() {
        updateConnectivity = false;
        if (level != null && !level.isClientSide() && isController()) {
            TankForming.form(this);
        } else {
            super.updateConnectivity();   // ponder scenes
        }
    }

    @Override
    public void removeController(boolean keepFluids) {
        TankForming.touch(this, tankInventory, true);
        super.removeController(keepFluids);
    }

    @Override
    public void setController(BlockPos controller) {
        TankForming.touch(this, tankInventory, true);
        super.setController(controller);
    }

    @Override
    public void setTankSize(int tank, int blocks) {
        TankForming.touch(this, tankInventory, true);
        super.setTankSize(tank, blocks);
    }

    @Override
    public SmartFluidTank getTank(int tank) {
        TankForming.touch(this, tankInventory, false);
        return super.getTank(tank);
    }
}
