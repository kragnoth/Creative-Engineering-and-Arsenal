package com.kragnoth.creativeengineering.content.shared;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Create's {@link ConnectivityHandler#formMulti} without its fluid losses. When a new multiblock takes blocks out of an
 * old one, the handler can leave fluid in a block that is no longer a controller (nobody sees or saves it there), or
 * pour more into the new controller than fits and throw the rest away. This counts what every block involved held
 * before and pours what is missing afterwards into the multiblocks that came out of it.
 * <p>
 * Blocks that use it report themselves with {@link #touch} at the start of removeController, setController, setTankSize
 * and getTank: the handler goes through one of these before it changes a tank.
 */
public final class TankForming {
    /** The forming under way (server thread only; it never nests). */
    @Nullable private static TankForming current;

    private final Map<IMultiBlockEntityContainer.Fluid, FluidStack> before = new LinkedHashMap<>();
    private final Set<IMultiBlockEntityContainer.Fluid> moved = new LinkedHashSet<>();

    private TankForming() {}

    public static <T extends BlockEntity & IMultiBlockEntityContainer.Fluid> void form(T be) {
        TankForming f = new TankForming();
        current = f;
        try {
            ConnectivityHandler.formMulti(be);
        } finally {
            current = null;
        }
        f.settle();
    }

    /** {@code tank}: the block's own. {@code moves}: it changes its multiblock now, rather than just being looked at. */
    public static <T extends BlockEntity & IMultiBlockEntityContainer.Fluid> void touch(T be, SmartFluidTank tank, boolean moves) {
        if (current == null || be.getLevel() == null || be.getLevel().isClientSide()) {
            return;
        }
        current.before.computeIfAbsent(be, b -> tank.getFluid().copy());
        if (moves) {
            current.moved.add(be);
        }
    }

    private void settle() {
        Map<FluidResource, Integer> missing = new LinkedHashMap<>();
        before.values().forEach(f -> count(missing, f, 1));
        for (IMultiBlockEntityContainer.Fluid p : before.keySet()) {
            SmartFluidTank tank = p.getTank(0);
            if (p.isController()) {
                count(missing, tank.getFluid(), -1);
            } else if (!tank.isEmpty()) {
                tank.drain(tank.getFluidAmount(), false);   // stranded: goes to a controller below
            }
        }
        missing.forEach((fluid, amount) -> {
            int left = amount;
            for (IMultiBlockEntityContainer.Fluid p : moved) {
                if (left <= 0) {
                    break;
                }
                BlockEntity c = p.getControllerBE();
                if (c instanceof IMultiBlockEntityContainer.Fluid tanks) {
                    left -= tanks.getTank(0).fill(fluid.toStack(left), false);
                }
            }
        });
    }

    private static void count(Map<FluidResource, Integer> sums, FluidStack fluid, int sign) {
        if (!fluid.isEmpty()) {
            sums.merge(FluidResource.of(fluid), sign * fluid.getAmount(), Integer::sum);
        }
    }
}
