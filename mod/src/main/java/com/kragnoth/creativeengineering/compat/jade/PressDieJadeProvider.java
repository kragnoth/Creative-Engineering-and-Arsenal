package com.kragnoth.creativeengineering.compat.jade;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.metalworking.DieBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Shows the die fitted in a Create Mechanical Press. */
public enum PressDieJadeProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final Identifier UID = CreativeEngineering.id("press_die");

    @Override
    public void appendServerData(CompoundTag d, BlockAccessor a) {
        DieBehaviour b = DieBehaviour.get(a.getBlockEntity(), DieBehaviour.TYPE);
        if (b != null && !b.getDie().isEmpty()) {
            d.putString("die", BuiltInRegistries.ITEM.getKey(b.getDie().getItem()).toString());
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
            if (a.getServerData().contains("die")) {
                t.add(Component.translatable("creativeengineering.jade.die",
                        JadeData.itemName(BuiltInRegistries.ITEM.getValue(Identifier.parse(a.getServerData().getStringOr("die", "")))))
                        .withStyle(ChatFormatting.GOLD));
            }
        }

        @Override
        public net.minecraft.resources.Identifier getUid() {
            return PressDieJadeProvider.INSTANCE.getUid();
        }
    }
}
