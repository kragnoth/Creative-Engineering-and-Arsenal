package com.kragnoth.creativeengineering.content.cokeoven;

import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * {@code creativeengineering:coking}: one item in, one item out, plus creosote (mB) as a bonus that is vented when
 * the oven's tank is full (docs/steelworks-spec.md 3). {@code time} is ticks per coking slot at x1 heat.
 */
public record CokingRecipe(Ingredient ingredient, ItemStackTemplate result, int creosote, int time) implements Recipe<SingleRecipeInput> {

    public static final MapCodec<CokingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(CokingRecipe::ingredient),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CokingRecipe::result),
            Codec.INT.optionalFieldOf("creosote", 0).forGetter(CokingRecipe::creosote),
            Codec.INT.optionalFieldOf("time", 400).forGetter(CokingRecipe::time)
    ).apply(i, CokingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CokingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, CokingRecipe::ingredient,
            ItemStackTemplate.STREAM_CODEC, CokingRecipe::result,
            ByteBufCodecs.VAR_INT, CokingRecipe::creosote,
            ByteBufCodecs.VAR_INT, CokingRecipe::time,
            CokingRecipe::new);

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean isSpecial() {
        return true; // not shown in the vanilla recipe book
    }

    @Override
    public RecipeSerializer<CokingRecipe> getSerializer() {
        return ModRecipes.COKING_SERIALIZER.get();
    }

    @Override
    public RecipeType<CokingRecipe> getType() {
        return ModRecipes.COKING_TYPE.get();
    }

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
