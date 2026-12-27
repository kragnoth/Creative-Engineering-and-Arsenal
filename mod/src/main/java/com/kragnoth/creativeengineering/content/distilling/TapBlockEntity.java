package com.kragnoth.creativeengineering.content.distilling;
import com.kragnoth.creativeengineering.util.Slots;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import com.kragnoth.creativeengineering.content.shared.PipeRuns;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.EmptyResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * The tap's gravity feed: every few ticks it follows the pipe run from its front (PipeRuns) and moves up to RATE mB from
 * the level behind it (that level's drain-only handler) into the run's tanks that the pipe enters at the tap's height
 * or lower, shared out between them. Its front face shows an empty fluid handler so Create pipes connect to it.
 */
public class TapBlockEntity extends SmartBlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation {
    public static final int TICKS = 4, RATE = 50;   // 50 mB every 4 ticks: 250 mB/s per tap
    private static final int RESCAN = 40;
    private final List<PipeRuns.Endpoint> targets = new ArrayList<>();
    private int timer, rescan;

    public TapBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Goggles: open / shut / held by redstone, and what it's pouring (or why it isn't). */
    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        BlockState s = getBlockState();
        tooltip.add(net.minecraft.network.chat.Component.literal("    ").append(net.minecraft.network.chat.Component.translatable("block.creativeengineering.tap"))
                .withStyle(net.minecraft.ChatFormatting.WHITE));
        String state = s.getValue(TapBlock.POWERED) ? "powered" : s.getValue(TapBlock.OPEN) ? "open" : "closed";
        tooltip.add(line(net.minecraft.network.chat.Component.translatable("creativeengineering.tap." + state),
                state.equals("open") ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
        if (state.equals("open")) {
            Direction out = s.getValue(TapBlock.FACING);
            ResourceHandler<FluidResource> source = level == null ? null : level.getCapability(Capabilities.Fluid.BLOCK, worldPosition.relative(out.getOpposite()), out);
            FluidStack behind = source == null ? FluidStack.EMPTY : Slots.drain(source, RATE, true);
            if (s.getValue(TapBlock.FLOWING) && !behind.isEmpty()) {
                tooltip.add(line(net.minecraft.network.chat.Component.translatable("creativeengineering.tap.pouring", behind.getHoverName()), net.minecraft.ChatFormatting.AQUA));
            } else {
                tooltip.add(line(net.minecraft.network.chat.Component.translatable(behind.isEmpty() ? "creativeengineering.tap.dry" : "creativeengineering.tap.no_target"),
                        net.minecraft.ChatFormatting.GRAY));
            }
        }
        return true;
    }

    private static net.minecraft.network.chat.Component line(net.minecraft.network.chat.Component c, net.minecraft.ChatFormatting style) {
        return net.minecraft.network.chat.Component.literal("     ").append(c).withStyle(style);
    }

    /** What pipes see on the front: a connection point, nothing to pull or push (the tap does the moving). */
    public ResourceHandler<FluidResource> frontHandler(Direction side) {
        return side == getBlockState().getValue(TapBlock.FACING) ? EmptyResourceHandler.instance() : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || ++timer < TICKS) {
            return;
        }
        timer = 0;
        BlockState state = getBlockState();
        Direction out = state.getValue(TapBlock.FACING);
        boolean flowing = false;
        if (state.getValue(TapBlock.OPEN) && !state.getValue(TapBlock.POWERED)) {
            if (--rescan <= 0) {
                rescan = RESCAN / TICKS;
                targets.clear();
                for (PipeRuns.Endpoint e : PipeRuns.endpoints(level, worldPosition, out, be -> be == this)) {
                    if (e.pos().getY() <= worldPosition.getY()) {   // gravity: same height or lower
                        targets.add(e);
                    }
                }
            }
            ResourceHandler<FluidResource> source = level.getCapability(Capabilities.Fluid.BLOCK, worldPosition.relative(out.getOpposite()), out);
            if (source != null && !targets.isEmpty()) {
                flowing = feed(source);
            }
        }
        if (flowing != state.getValue(TapBlock.FLOWING)) {
            level.setBlock(worldPosition, state.setValue(TapBlock.FLOWING, flowing), Block.UPDATE_CLIENTS);
        }
    }

    private boolean feed(ResourceHandler<FluidResource> source) {
        FluidStack have = Slots.drain(source, RATE, true);
        if (have.isEmpty()) {
            return false;
        }
        List<ResourceHandler<FluidResource>> live = new ArrayList<>();
        for (PipeRuns.Endpoint e : targets) {   // found up to RESCAN ticks ago: a tank may be gone or re-formed since
            ResourceHandler<FluidResource> h = e.current(level);
            if (h != null) {
                live.add(h);
            }
        }
        if (live.isEmpty()) {
            return false;
        }
        FluidResource kind = FluidResource.of(have);
        int share = Math.max(1, have.getAmount() / live.size()), moved = 0;
        for (ResourceHandler<FluidResource> h : live) {
            if (h == source) {
                continue;
            }
            try (Transaction tx = Slots.open()) {   // both halves or neither
                int fit = h.insert(kind, Math.min(share, have.getAmount() - moved), tx);
                if (fit <= 0 || source.extract(kind, fit, tx) != fit) {
                    continue;
                }
                tx.commit();
                moved += fit;
            }
            if (moved >= have.getAmount()) {
                break;
            }
        }
        return moved > 0;
    }
}
