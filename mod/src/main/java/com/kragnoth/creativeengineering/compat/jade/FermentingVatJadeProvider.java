package com.kragnoth.creativeengineering.compat.jade;

import com.kragnoth.creativeengineering.util.Slots;
import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.fermenting.FermentingVatBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Fermenting Vat in Jade (any block of it): size, heat, input / product tanks, ingredients, progress, why it's stopped. */
public enum FermentingVatJadeProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final Identifier UID = CreativeEngineering.id("fermenting_vat");

    @Override
    public void appendServerData(CompoundTag d, BlockAccessor a) {
        if (!(a.getBlockEntity() instanceof FermentingVatBlockEntity be)) {
            return;
        }
        var reg = a.getLevel().registryAccess();
        d.putIntArray("size", be.size());
        d.putFloat("speed", be.speed());
        for (int t = 0; t < 2; t++) {
            var fluids = be.tankFluids(t);
            d.putInt("kinds" + t, fluids.size());
            for (int k = 0; k < fluids.size(); k++) {
                JadeData.putFluid(d, "f" + t + "_" + k, fluids.get(k), reg);
            }
            d.putInt("cap" + t, be.tankCapacity());
        }
        d.putInt("items", Slots.stack(be.automationItems(), 0).getCount());
        if (!Slots.stack(be.automationItems(), 0).isEmpty()) {
            JadeData.putText(d, "itemName", Slots.stack(be.automationItems(), 0).getHoverName(), reg);
        }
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
            for (int i = 0; i < 2; i++) {
                for (int k = 0; k < Math.max(1, d.getIntOr("kinds" + i, 0)); k++) {
                    FluidStack f = JadeData.fluid(d, "f" + i + "_" + k, reg);
                    Component name = f.isEmpty() ? Component.translatable("creativeengineering.vat.empty") : f.getHoverName();
                    t.add(Component.translatable("creativeengineering.vat.tank." + i, name, f.getAmount(), d.getIntOr("cap" + i, 0))
                            .withStyle(i == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                }
            }
            if (d.contains("itemName")) {
                Component n = JadeData.text(d, "itemName", reg);
                t.add(Component.translatable("creativeengineering.jade.vat_items", Component.literal(d.getIntOr("items", 0) + " ").append(n))
                        .withStyle(ChatFormatting.GRAY));
            }
            if (d.getFloatOr("progress", 0f) >= 0) {
                t.add(Component.translatable("creativeengineering.vat.progress", d.getIntOr("batches", 0), Math.round(d.getFloatOr("progress", 0f) * 100))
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
            return FermentingVatJadeProvider.INSTANCE.getUid();
        }
    }
}
