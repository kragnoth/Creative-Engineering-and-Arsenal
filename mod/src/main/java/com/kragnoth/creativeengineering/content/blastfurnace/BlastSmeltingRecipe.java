package com.kragnoth.creativeengineering.content.blastfurnace;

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
 * {@code creativeengineering:blast_smelting} (docs/steelworks-spec.md 4): one item in; {@code result_cast} without
 * an air blast, {@code result_blast} with one (fans blowing in). {@code iron_units} of fuel are burned per item;
 * {@code slag_chance} gives a bonus slag that never blocks the furnace. {@code time} = ticks at x1.
 */
public record BlastSmeltingRecipe(Ingredient ingredient, ItemStackTemplate resultCast, ItemStackTemplate resultBlast, float ironUnits,
                                  float slagChance, int time) implements Recipe<SingleRecipeInput> {

    public static final MapCodec<BlastSmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(BlastSmeltingRecipe::ingredient),
            ItemStackTemplate.CODEC.fieldOf("result_cast").forGetter(BlastSmeltingRecipe::resultCast),
            ItemStackTemplate.CODEC.fieldOf("result_blast").forGetter(BlastSmeltingRecipe::resultBlast),
            Codec.FLOAT.optionalFieldOf("iron_units", 1F).forGetter(BlastSmeltingRecipe::ironUnits),
            Codec.FLOAT.optionalFieldOf("slag_chance", 0F).forGetter(BlastSmeltingRecipe::slagChance),
            Codec.INT.optionalFieldOf("time", 200).forGetter(BlastSmeltingRecipe::time)
    ).apply(i, BlastSmeltingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlastSmeltingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, BlastSmeltingRecipe::ingredient,
            ItemStackTemplate.STREAM_CODEC, BlastSmeltingRecipe::resultCast,
            ItemStackTemplate.STREAM_CODEC, BlastSmeltingRecipe::resultBlast,
            ByteBufCodecs.FLOAT, BlastSmeltingRecipe::ironUnits,
            ByteBufCodecs.FLOAT, BlastSmeltingRecipe::slagChance,
            ByteBufCodecs.VAR_INT, BlastSmeltingRecipe::time,
            BlastSmeltingRecipe::new);

    public ItemStack result(boolean airBlast) {
        return (airBlast ? resultBlast : resultCast).create();
    }

    @Override public boolean matches(SingleRecipeInput input, Level level) { return ingredient.test(input.item()); }
    @Override public ItemStack assemble(SingleRecipeInput input) { return resultCast.create(); }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<BlastSmeltingRecipe> getSerializer() { return ModRecipes.BLAST_SMELTING_SERIALIZER.get(); }
    @Override public RecipeType<BlastSmeltingRecipe> getType() { return ModRecipes.BLAST_SMELTING_TYPE.get(); }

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
