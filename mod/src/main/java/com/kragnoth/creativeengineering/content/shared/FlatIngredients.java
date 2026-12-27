package com.kragnoth.creativeengineering.content.shared;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.HolderSetCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/**
 * NeoForge 1.21.1's "flat" sized ingredients, which 26.1.2 dropped but our recipe files (and packs') use:
 * {@code {"item": "x", "count": 4}}, {@code {"tag": "c:t", "count": 4}}, {@code {"fluid": "x", "amount": 250}},
 * {@code {"tag": "c:t", "amount": 250}}. The new nested form ({@code "ingredient"} + count / amount) is read too, and is
 * what custom ingredients are written as.
 */
public final class FlatIngredients {
    private FlatIngredients() {}

    private static final Codec<HolderSet<Item>> ITEMS = HolderSetCodec.create(Registries.ITEM, Item.CODEC, false);
    private static final Codec<HolderSet<Fluid>> FLUIDS =
            HolderSetCodec.create(Registries.FLUID, BuiltInRegistries.FLUID.holderByNameCodec(), false);

    public static final Codec<SizedIngredient> ITEM = RecordCodecBuilder.create(i -> i.group(
            ingredient("item", ITEMS, Ingredient.CODEC, Ingredient::of,
                    in -> in.isCustom() ? null : in.getValues()).forGetter(SizedIngredient::ingredient),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(SizedIngredient::count)
    ).apply(i, SizedIngredient::new));

    public static final Codec<SizedFluidIngredient> FLUID = RecordCodecBuilder.create(i -> i.group(
            ingredient("fluid", FLUIDS, FluidIngredient.CODEC, FluidIngredient::of,
                    in -> in instanceof net.neoforged.neoforge.fluids.crafting.SimpleFluidIngredient s ? s.fluidSet() : null)
                    .forGetter(SizedFluidIngredient::ingredient),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("amount", FluidType.BUCKET_VOLUME).forGetter(SizedFluidIngredient::amount)
    ).apply(i, SizedFluidIngredient::new));

    /** {@code "<name>"} (one id) or {@code "tag"}, else {@code "ingredient"}. {@code values}: the plain set, or null if custom. */
    private static <E, G> MapCodec<G> ingredient(String name, Codec<HolderSet<E>> sets, Codec<G> nested,
            java.util.function.Function<HolderSet<E>, G> make, java.util.function.Function<G, HolderSet<E>> values) {
        MapCodec<Either<HolderSet<E>, HolderSet<E>>> flat = Codec.mapEither(sets.fieldOf(name), new BareTag<>(sets).fieldOf("tag"));
        return Codec.mapEither(flat, nested.fieldOf("ingredient")).xmap(
                e -> e.map(f -> make.apply(f.map(s -> s, s -> s)), g -> g),
                g -> {
                    HolderSet<E> set = values.apply(g);
                    if (set == null || set.unwrapKey().isEmpty() && set.size() != 1) {
                        return Either.right(g);
                    }
                    return Either.left(set.unwrapKey().isPresent() ? Either.right(set) : Either.left(set));
                });
    }

    /** A tag written without its '#'. */
    private record BareTag<E>(Codec<HolderSet<E>> sets) implements Codec<HolderSet<E>> {
        @Override
        public <T> DataResult<Pair<HolderSet<E>, T>> decode(DynamicOps<T> ops, T input) {
            return ops.getStringValue(input).flatMap(s -> sets.decode(ops, ops.createString("#" + s)));
        }

        @Override
        public <T> DataResult<T> encode(HolderSet<E> input, DynamicOps<T> ops, T prefix) {
            return sets.encode(input, ops, prefix).flatMap(ops::getStringValue).map(s -> ops.createString(s.substring(1)));
        }
    }
}
