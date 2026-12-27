package com.kragnoth.creativeengineering.compat.jade;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.distilling.DistillingTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Distilling Tank in Jade: size, heat, every level top to bottom (the one looked at highlighted), progress, why stopped. */
public enum DistillingTankJadeProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final Identifier UID = CreativeEngineering.id("distilling_tank");

    @Override
    public void appendServerData(CompoundTag d, BlockAccessor a) {
        if (!(a.getBlockEntity() instanceof DistillingTankBlockEntity be)) {
            return;
        }
        var reg = a.getLevel().registryAccess();
        int[] s = be.size();
        d.putIntArray("size", s);
        d.putFloat("speed", be.speed());
        d.putInt("me", be.layer());
        ListTag levels = new ListTag();
        for (int y = 0; y < s[1]; y++) {
            CompoundTag l = new CompoundTag();
            FluidStack f = be.layerFluid(y);
            if (!f.isEmpty()) {
                JadeData.putFluid(l, "f", f, reg);
            }
            l.putInt("cap", be.layerCapacity(y));
            levels.add(l);
        }
        d.put("levels", levels);
        d.putFloat("progress", be.progressFraction());
        d.putInt("batches", be.batchCount());
        Component b = be.blocker();
        if (b != null) {
            JadeData.putText(d, "blocker", b, reg);
        }
    }

    @Override
    public Identifier getUid() {
        return UID;
    }

    /** The tooltip half (Jade 1.21.6+: data and component providers are separate objects, same uid). */
    public enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip t, BlockAccessor a, IPluginConfig config) {
            CompoundTag d = a.getServerData();
            if (!d.contains("size")) {
                return;
            }
            var reg = a.getLevel().registryAccess();
            int[] s = d.getIntArray("size").orElse(new int[]{1, 1, 1});
            t.add(Component.translatable("creativeengineering.coke_oven.size", s[0], s[2], s[1]).withStyle(ChatFormatting.GRAY));
            float speed = d.getFloatOr("speed", 0f);
            t.add(Component.translatable("creativeengineering.vat.heat", String.format("%.2f", speed))
                    .withStyle(speed > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
            ListTag levels = d.getListOrEmpty("levels");
            int me = d.getIntOr("me", 0);
            for (int y = levels.size() - 1; y >= 0; y--) {
                CompoundTag l = levels.getCompoundOrEmpty(y);
                FluidStack f = JadeData.fluid(l, "f", reg);
                Component name = f.isEmpty() ? Component.translatable("creativeengineering.vat.empty") : f.getHoverName();
                t.add(Component.translatable(y == 0 ? "creativeengineering.still.boiler" : "creativeengineering.still.layer", y, name,
                        f.getAmount(), l.getIntOr("cap", 0)).withStyle(y == me ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            }
            if (d.getFloatOr("progress", 0f) >= 0) {
                t.add(Component.translatable("creativeengineering.still.progress", d.getIntOr("batches", 0), Math.round(d.getFloatOr("progress", 0f) * 100))
                        .withStyle(ChatFormatting.GREEN));
            }
            if (d.contains("blocker")) {
                Component b = JadeData.text(d, "blocker", reg);
                if (b != null) {
                    t.add(b.copy().withStyle(ChatFormatting.RED));
                }
            }
        }

        @Override
        public net.minecraft.resources.Identifier getUid() {
            return DistillingTankJadeProvider.INSTANCE.getUid();
        }
    }
}
