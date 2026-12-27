package com.kragnoth.creativeengineering.content.shared;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.simibubi.create.foundation.recipe.CreateRecipeAccess;
import java.util.Collection;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

/**
 * Our machines' recipes on either side. 26.1.2 keeps recipes on the server, but hand use, goggles and JEI look them up
 * on the client: our types are sent with the data packs, and Create's port keeps what arrives (all mods' types).
 */
@EventBusSubscriber(modid = CreativeEngineering.MODID)
public final class MachineRecipes {
    private MachineRecipes() {}

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.sendRecipes(ModRecipes.COKING_TYPE.get(), ModRecipes.BLAST_SMELTING_TYPE.get(), ModRecipes.FERMENTING_TYPE.get(),
                ModRecipes.DISTILLING_TYPE.get(), ModRecipes.DIE_PRESSING_TYPE.get());
    }

    public static <I extends RecipeInput, T extends Recipe<I>> Collection<RecipeHolder<T>> all(@Nullable Level level, RecipeType<T> type) {
        if (level instanceof ServerLevel server) {
            return server.recipeAccess().recipeMap().byType(type);
        }
        return CreateRecipeAccess.clientByType(type);
    }

    /** The first recipe that matches (old RecipeManager.getRecipeFor). */
    public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> find(@Nullable Level level, RecipeType<T> type, I input) {
        if (level == null || input.isEmpty()) {
            return Optional.empty();
        }
        return all(level, type).stream().filter(h -> h.value().matches(input, level)).findFirst();
    }

    /** As above for a machine that asks every tick: on the server {@code last} tries the recipe it found before first. */
    public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> find(@Nullable Level level, RecipeType<T> type, I input,
            RecipeManager.CachedCheck<I, T> last) {
        return level instanceof ServerLevel server && !input.isEmpty() ? last.getRecipeFor(input, server) : find(level, type, input);
    }

    /** The recipe with this id if it is a {@code kind}, else null. */
    @Nullable
    public static <T extends Recipe<?>> T byId(@Nullable Level level, @Nullable Identifier id, Class<T> kind) {
        if (level == null || id == null) {
            return null;
        }
        RecipeHolder<?> h = level instanceof ServerLevel server
                ? server.recipeAccess().recipeMap().byKey(ResourceKey.create(Registries.RECIPE, id))
                : CreateRecipeAccess.clientByKey(id);
        return h != null && kind.isInstance(h.value()) ? kind.cast(h.value()) : null;
    }
}
