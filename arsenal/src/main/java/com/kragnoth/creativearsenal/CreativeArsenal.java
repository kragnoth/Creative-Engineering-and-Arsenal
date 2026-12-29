package com.kragnoth.creativearsenal;

import com.kragnoth.creativearsenal.content.armour.CuriosCompat;
import com.kragnoth.creativearsenal.content.armour.CuriosPresent;
import com.kragnoth.creativearsenal.content.arsenal.ArsenalConfig;
import com.kragnoth.creativearsenal.demo.ArsenalTestCommands;
import com.kragnoth.creativearsenal.registry.ModArsenal;
import com.kragnoth.creativearsenal.content.vanilla.MaceSlam;
import com.kragnoth.creativearsenal.content.vanilla.PlantedThrust;
import com.kragnoth.creativearsenal.content.vanilla.SpearThrow;
import com.kragnoth.creativearsenal.content.vanilla.SpearTuning;
import com.kragnoth.creativearsenal.content.vanilla.VanillaConfig;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Creative Arsenal: guns, ammunition, mech suits and undersuits, an addon to Creative Engineering (split off 2026-12-25).
 * It uses the base's steel parts, oils, press dies and lubrication; the base knows nothing of this mod.
 */
@Mod(CreativeArsenal.MODID)
public final class CreativeArsenal {
    public static final String MODID = "creative_arsenal";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    public CreativeArsenal(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, ArsenalConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> ArsenalTestCommands.register(e.getDispatcher()));   // /test gun, guns, armed, raiders
        ModArsenal.register(modBus);
        container.registerConfig(ModConfig.Type.STARTUP, VanillaConfig.SPEC);
        modBus.addListener(EventPriority.LOWEST, SpearTuning::modify);
        NeoForge.EVENT_BUS.addListener(SpearTuning::use);
        NeoForge.EVENT_BUS.addListener(SpearTuning::ownDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, SpearThrow::use);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, SpearThrow::release);
        NeoForge.EVENT_BUS.addListener(PlantedThrust::tick);
        NeoForge.EVENT_BUS.addListener(PlantedThrust::harder);
        NeoForge.EVENT_BUS.addListener(PlantedThrust::push);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MaceSlam::swing);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            if (CuriosPresent.LOADED) {
                CuriosCompat.init();
            }
        }));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
