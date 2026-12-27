package com.kragnoth.creativeengineering.content.distilling;

import com.kragnoth.creativeengineering.content.shared.FlatIngredients;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * {@code creativeengineering:distilling} (docs/distilling-spec.md): one fluid boiled in the column's bottom layer splits
 * into {@code fractions}, listed bottom (heaviest) to top (lightest); fraction i collects in layer i + 1, so the column
 * must be at least fractions + 1 tall. Optional {@code residue} item with a {@code chance} stays in the boiler.
 * {@code heat}: minimum heat (1 passive, 2 lit Blaze Burner, 3 superheated); {@code time}: ticks per batch at x1.
 * <pre>{"input":{"fluid":"creativeengineering:hooch","amount":250},
 *  "fractions":[{"id":"minecraft:water","amount":150},{"id":"creativeengineering:vodka","amount":100}],
 *  "heat":1, "time":200}</pre>
 */
public record DistillingRecipe(SizedFluidIngredient input, List<FluidStackTemplate> fractions, Optional<ItemStackTemplate> residue, float chance,
        int heat, int time) implements Recipe<RecipeInput> {

    public static final MapCodec<DistillingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            FlatIngredients.FLUID.fieldOf("input").forGetter(DistillingRecipe::input),
            FluidStackTemplate.CODEC.listOf(1, 7).fieldOf("fractions").forGetter(DistillingRecipe::fractions),
            ItemStackTemplate.CODEC.optionalFieldOf("residue").forGetter(DistillingRecipe::residue),
            Codec.floatRange(0, 1).optionalFieldOf("chance", 1F).forGetter(DistillingRecipe::chance),
            Codec.intRange(1, 3).optionalFieldOf("heat", 1).forGetter(DistillingRecipe::heat),
            Codec.INT.optionalFieldOf("time", 200).forGetter(DistillingRecipe::time)
    ).apply(i, DistillingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedFluidIngredient.STREAM_CODEC, DistillingRecipe::input,
            FluidStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list()), DistillingRecipe::fractions,
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), DistillingRecipe::residue,
            ByteBufCodecs.FLOAT, DistillingRecipe::chance,
            ByteBufCodecs.VAR_INT, DistillingRecipe::heat,
            ByteBufCodecs.VAR_INT, DistillingRecipe::time,
            DistillingRecipe::new);

    /** Layers the column needs: the boiler plus one per fraction. */
    public int minHeight() {
        return fractions.size() + 1;
    }

    @Override public boolean matches(RecipeInput input, Level level) { return false; } // matched by the column
    @Override public ItemStack assemble(RecipeInput input) { return ItemStack.EMPTY; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<DistillingRecipe> getSerializer() { return ModRecipes.DISTILLING_SERIALIZER.get(); }
    @Override public RecipeType<DistillingRecipe> getType() { return ModRecipes.DISTILLING_TYPE.get(); }

    // 26.1.2: recipes declare placement / book category / notification / group themselves.
    @Override
    public net.minecraft.world.item.crafting.PlacementInfo placementInfo() {
        return net.minecraft.world.item.crafting.PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public net.minecraft.world.item.crafting.RecipeBookCategory recipeBookCategory() {
        return net.minecraft.world.item.crafting.RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }
}
