package com.kragnoth.creativeengineering.compat.jei;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.shared.MachineRecipes;
import com.kragnoth.creativeengineering.registry.ModItems;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** JEI integration. Only loaded by JEI itself, so nothing here runs without it. */
@JeiPlugin
public class CEJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return CreativeEngineering.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new CokingCategory(registration.getJeiHelpers().getGuiHelper()),
                new BlastSmeltingCategory(registration.getJeiHelpers().getGuiHelper()),
                new DiePressingCategory(registration.getJeiHelpers().getGuiHelper()),
                new EngineFuelCategory(registration.getJeiHelpers().getGuiHelper()),
                new FermentingCategory(registration.getJeiHelpers().getGuiHelper()),
                new DistillingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        registration.addRecipes(CokingCategory.TYPE, MachineRecipes.all(level, ModRecipes.COKING_TYPE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(BlastSmeltingCategory.TYPE, MachineRecipes.all(level, ModRecipes.BLAST_SMELTING_TYPE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(EngineFuelCategory.TYPE, EngineFuelCategory.entries());
        registration.addRecipes(DistillingCategory.TYPE, MachineRecipes.all(level, ModRecipes.DISTILLING_TYPE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(FermentingCategory.TYPE, MachineRecipes.all(level, ModRecipes.FERMENTING_TYPE.get()).stream().map(RecipeHolder::value).toList());
        registration.addRecipes(DiePressingCategory.TYPE, MachineRecipes.all(level, ModRecipes.DIE_PRESSING_TYPE.get()).stream().map(RecipeHolder::value).toList());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.COKE_OVEN_BRICKS.get()), CokingCategory.TYPE);
        // Looking up a Blaze Burner's uses shows coking too: it's the oven's heat source.
        registration.addRecipeCatalyst(CokingCategory.createItem("blaze_burner"), CokingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BLAST_FURNACE_BRICKS.get()), BlastSmeltingCategory.TYPE);
        registration.addRecipeCatalyst(CokingCategory.createItem("encased_fan"), BlastSmeltingCategory.TYPE);
        registration.addRecipeCatalyst(CokingCategory.createItem("mechanical_press"), DiePressingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DIESEL_CRANKCASE.get()), EngineFuelCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FERMENTING_VAT.get()), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DISTILLING_TANK.get()), DistillingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(net.minecraft.world.item.Items.CAMPFIRE), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ANDESITE_CAMPFIRE_STAND.get()), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BRASS_CAMPFIRE_STAND.get()), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.COPPER_CAMPFIRE_STAND.get()), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(CokingCategory.createItem("blaze_burner"), FermentingCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DIESEL_CYLINDER.get()), EngineFuelCategory.TYPE);
    }

    /** Every fluid a sized ingredient takes, with its amount. */
    static java.util.List<net.neoforged.neoforge.fluids.FluidStack> fluids(net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient in) {
        return in.ingredient().fluids().stream().map(f -> new net.neoforged.neoforge.fluids.FluidStack(f, in.amount())).toList();
    }
}
