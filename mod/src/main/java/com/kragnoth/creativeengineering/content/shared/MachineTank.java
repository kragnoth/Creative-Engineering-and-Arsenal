package com.kragnoth.creativeengineering.content.shared;

import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * One block's own tank: Create's journaled tank ({@code changed} runs after the outermost transaction committed), saved
 * in the 1.21.1 FluidTank layout ({@code Fluid}), so old worlds load.
 */
public class MachineTank extends SmartFluidTank {
    public MachineTank(int capacity, Runnable changed) {
        super(capacity, fluid -> changed.run());
    }

    @Override
    public void serialize(ValueOutput output) {
        if (!isEmpty()) {
            output.store("Fluid", FluidStack.CODEC, getFluid());
        }
    }

    @Override
    public void deserialize(ValueInput input) {
        stacks.set(0, input.read("Fluid", FluidStack.CODEC).orElse(FluidStack.EMPTY));
    }
}
