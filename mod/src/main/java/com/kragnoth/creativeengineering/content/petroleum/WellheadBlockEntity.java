package com.kragnoth.creativeengineering.content.petroleum;

import com.kragnoth.creativeengineering.content.shared.MachineTank;
import com.kragnoth.creativeengineering.content.shared.OutputOnly;
import com.kragnoth.creativeengineering.content.shared.PipeRuns;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * The Wellhead's work: each tick a Pumpjack strokes it (StrokeDriven), it brings up its WellSources yield x power (up to
 * 2 with a long reach) into
 * an 8 B tank, and every PUSH_TICKS it pushes that down any pipe run leaving its four sides (PipeRuns: line pressure,
 * no pump needed). Pumps may also drain it (drain-only capability). Goggles tell what's below and whether it's driven.
 */
public class WellheadBlockEntity extends SmartBlockEntity implements StrokeDriven, IHaveGoggleInformation {
    public static final int CAPACITY = 8000, PUSH_TICKS = 10, PUSH_RATE = 500, RESAMPLE = 100;

    private final MachineTank tank = new MachineTank(CAPACITY, this::setChanged);
    /** Drain-only, on every face; the tank journals what is taken. */
    private final ResourceHandler<FluidResource> output = new OutputOnly<>(() -> tank);
    private final List<PipeRuns.Endpoint> targets = new ArrayList<>();
    private Fluid yieldFluid = Fluids.EMPTY;
    private int yieldRate = -1, pushTimer, rescan, lastSynced = -1, sample;
    private float carry, power, lastPower = -1;
    private boolean strokedThisTick;

    public WellheadBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public MachineTank tank() {
        return tank;
    }

    public ResourceHandler<FluidResource> output() {
        return output;
    }

    @Nullable
    public Fluid yieldFluid() {
        return yieldRate > 0 ? yieldFluid : null;
    }

    public int yieldRate() {
        return Math.max(0, yieldRate);
    }

    /** mB/s at the current stroke power. */
    public float pumpRate() {
        return yieldRate() * power;
    }

    @Override
    public void stroke(float p) {
        power = Math.max(power, p);
        strokedThisTick = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (yieldRate < 0 || --sample <= 0) {
            sample = RESAMPLE;
            WellSources.Yield y = WellSources.at(level, worldPosition);
            Fluid f = y == null ? Fluids.EMPTY : y.fluid();
            int r = y == null ? 0 : y.rate();
            if (f != yieldFluid || r != yieldRate) {
                yieldFluid = f;
                yieldRate = r;
                sendData();
            }
        }
        if (!strokedThisTick) {
            power = 0;
        }
        strokedThisTick = false;
        float rate = pumpRate();
        if (rate > 0 && yieldFluid != Fluids.EMPTY && (tank.isEmpty() || tank.getFluid().is(yieldFluid))) {
            carry += rate / 20F;
            int whole = (int) carry;
            if (whole > 0) {
                tank.fill(new FluidStack(yieldFluid, whole), false);
                carry -= whole;
            }
            if (tank.getSpace() == 0) {
                carry = 0;   // full and nowhere to go: the well waits
            }
        }
        if (++pushTimer >= PUSH_TICKS) {
            pushTimer = 0;
            push();
        }
        if (level.getGameTime() % 20 == 0 && (tank.getFluidAmount() != lastSynced || power != lastPower)) {
            lastSynced = tank.getFluidAmount();
            lastPower = power;
            sendData();   // goggles
        }
    }

    private void push() {
        if (tank.isEmpty()) {
            return;
        }
        if (--rescan <= 0) {
            rescan = 4;
            targets.clear();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                targets.addAll(PipeRuns.endpoints(level, worldPosition, side, be -> be == this));
            }
        }
        if (targets.isEmpty()) {
            return;
        }
        int share = Math.max(1, Math.min(PUSH_RATE, tank.getFluidAmount()) / targets.size());
        for (PipeRuns.Endpoint e : targets) {
            ResourceHandler<FluidResource> h = e.current(level);   // null: that tank is gone since the last rescan
            if (h == null || h == output || tank.isEmpty()) {
                continue;
            }
            ResourceHandlerUtil.move(tank, h, f -> true, share, null);
        }
    }

    @Override
    protected void write(ValueOutput tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.putChild("Tank", tank);
        tag.putFloat("Carry", carry);
        if (clientPacket) {
            tag.putString("Yield", BuiltInRegistries.FLUID.getKey(yieldFluid).toString());
            tag.putInt("Rate", yieldRate);
            tag.putFloat("Power", power);
        }
    }

    @Override
    protected void read(ValueInput tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        tank.deserialize(tag.childOrEmpty("Tank"));
        carry = tag.getFloatOr("Carry", 0f);
        if (clientPacket) {
            yieldFluid = BuiltInRegistries.FLUID.getValue(Identifier.parse(tag.getStringOr("Yield", "")));
            yieldRate = tag.getIntOr("Rate", 0);
            power = tag.getFloatOr("Power", 0f);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.creativeengineering.wellhead")).withStyle(ChatFormatting.WHITE));
        if (yieldRate() <= 0) {
            tooltip.add(line(Component.translatable("creativeengineering.wellhead.dry"), ChatFormatting.RED));
        } else {
            tooltip.add(line(Component.translatable("creativeengineering.wellhead.yield", yieldFluid.getFluidType().getDescription(), yieldRate()), ChatFormatting.GOLD));
            if (power <= 0) {
                tooltip.add(line(Component.translatable("creativeengineering.wellhead.idle"), ChatFormatting.GRAY));
            } else {
                tooltip.add(line(Component.translatable("creativeengineering.wellhead.rate", String.format("%.1f", pumpRate())), ChatFormatting.AQUA));
            }
        }
        FluidStack in = tank.getFluid();
        tooltip.add(line(in.isEmpty() ? Component.translatable("creativeengineering.wellhead.empty", CAPACITY)
                : Component.translatable("creativeengineering.wellhead.tank", in.getHoverName(), in.getAmount(), CAPACITY), ChatFormatting.GRAY));
        return true;
    }

    private static Component line(Component c, ChatFormatting style) {
        return Component.literal("     ").append(c).withStyle(style);
    }
}
