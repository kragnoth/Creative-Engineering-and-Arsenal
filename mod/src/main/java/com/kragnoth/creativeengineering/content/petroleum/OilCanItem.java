package com.kragnoth.creativeengineering.content.petroleum;

import com.kragnoth.creativeengineering.registry.ModFluids;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.kragnoth.creativeengineering.util.Slots;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.ItemAccessFluidHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * Oil Can (docs/petroleum-spec.md): holds 1 B of lubricant. Use it on any Create kinetic block (by hand or in a
 * Deployer) to lubricate it (Lubrication: a dose of 50 mB, a day of -25% stress). Refill it with a Spout, or by using it
 * on any tank holding lubricant.
 */
public class OilCanItem extends Item {
    public static final int CAPACITY = 1000;

    public OilCanItem(Properties p) {
        super(p);
    }

    /**
     * The can as a tank: lubricant only. Changes go through {@code can}'s own journal, so an aborted transaction leaves
     * the stack as it was. For a loose stack use {@code ItemAccess.forStack}, which writes back to that same stack.
     */
    public static ResourceHandler<FluidResource> handler(ItemAccess can) {
        return new ItemAccessFluidHandler(can, ModItems.CAN_FLUID.get(), CAPACITY) {
            @Override
            public boolean isValid(int index, FluidResource fluid) {
                return super.isValid(index, fluid) && fluid.is(ModFluids.LUBRICANT.source.get());
            }

            /** An emptied can has no fluid component at all, so it equals a newly crafted one. */
            @Override
            protected ItemResource update(ItemResource item, int index, FluidResource fluid, int amount) {
                return amount <= 0 || fluid.isEmpty() ? item.without(component) : super.update(item, index, fluid, amount);
            }
        };
    }

    public static int amount(ItemStack stack) {
        return stack.getOrDefault(ModItems.CAN_FLUID.get(), SimpleFluidContent.EMPTY).getAmount();
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        ItemStack stack = ctx.getItemInHand();
        ResourceHandler<FluidResource> can = handler(ItemAccess.forStack(stack));
        if (level.getBlockEntity(pos) instanceof KineticBlockEntity kbe) {
            if (amount(stack) < Lubrication.DOSE) {
                message(ctx, "creativeengineering.oil_can.empty");
                return InteractionResult.FAIL;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!Lubrication.apply(kbe)) {
                message(ctx, "creativeengineering.oil_can.full");
                return InteractionResult.FAIL;
            }
            if (ctx.getPlayer() == null || !ctx.getPlayer().isCreative()) {
                Slots.drain(can, Lubrication.DOSE, false);
            }
            level.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.8F, 1.3F);
            ((ServerLevel) level).sendParticles(new DustParticleOptions(0xB88C33, 1F),
                    pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0);
            return InteractionResult.CONSUME;
        }
        // refill from any tank holding lubricant
        ResourceHandler<FluidResource> tank = level.getCapability(Capabilities.Fluid.BLOCK, pos, ctx.getClickedFace());
        if (tank != null) {
            int space = CAPACITY - amount(stack);
            FluidStack drawn = Slots.drain(tank, new FluidStack(ModFluids.LUBRICANT.source.get(), space), true);
            if (space > 0 && !drawn.isEmpty()) {
                if (!level.isClientSide()) {
                    ResourceHandlerUtil.move(tank, can, f -> f.is(ModFluids.LUBRICANT.source.get()), drawn.getAmount(), null);
                    level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.6F, 1.4F);
                }
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    private static void message(UseOnContext ctx, String key) {
        if (ctx.getPlayer() != null && !ctx.getLevel().isClientSide()) {
            ctx.getPlayer().sendOverlayMessage(Component.translatable(key));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * amount(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xC99A3C;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("creativeengineering.oil_can.amount", amount(stack), CAPACITY).withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.translatable("creativeengineering.oil_can.doses", amount(stack) / Lubrication.DOSE).withStyle(ChatFormatting.GRAY));
    }

    /** A full can, for the creative tab and tests. */
    public static ItemStack full() {
        ItemStack s = new ItemStack(ModItems.OIL_CAN.get());
        s.set(ModItems.CAN_FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(ModFluids.LUBRICANT.source.get(), CAPACITY)));
        return s;
    }

    static int clamp(int v) {
        return Mth.clamp(v, 0, CAPACITY);
    }
}
