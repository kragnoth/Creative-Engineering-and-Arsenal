package com.kragnoth.creativeengineering.content.metalworking;

import com.kragnoth.creativeengineering.CreativeEngineering;
import com.kragnoth.creativeengineering.content.shared.MachineRecipes;
import com.kragnoth.creativeengineering.registry.ModRecipes;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.api.event.BlockEntityBehaviourEvent;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Press dies (docs/steelworks-spec.md / gap module 4). Right-click a Mechanical Press with a die to fit it (swaps any
 * fitted die back to you); sneak-right-click with an empty hand to take it out. Deployers can do both. While a die is
 * fitted the press only runs die_pressing recipes for that die; without one it is a normal Create press.
 */
@EventBusSubscriber(modid = CreativeEngineering.MODID)
public final class PressDies {
    public static final TagKey<Item> DIES = TagKey.create(Registries.ITEM, CreativeEngineering.id("dies"));

    private static final Map<DiePressingRecipe, PressingRecipe> AS_PRESSING = new WeakHashMap<>();

    private PressDies() {}

    @SubscribeEvent
    static void attach(BlockEntityBehaviourEvent event) {
        event.forType(AllBlockEntityTypes.MECHANICAL_PRESS.get(), be -> event.attach(new DieBehaviour(be)));
    }

    @SubscribeEvent
    static void use(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!(level.getBlockEntity(event.getPos()) instanceof MechanicalPressBlockEntity press)) {
            return;
        }
        DieBehaviour dies = DieBehaviour.get(press, DieBehaviour.TYPE);
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        boolean fit = held.is(DIES);
        boolean remove = held.isEmpty() && player.isShiftKeyDown() && dies != null && !dies.getDie().isEmpty();
        if (dies == null || (!fit && !remove)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) {
            return;
        }
        boolean deployer = player instanceof FakePlayer;
        if (deployer && fit && ItemStack.isSameItemSameComponents(held, dies.getDie())) {
            return;   // its die is in: nothing to do
        }
        ItemStack old = dies.swap(fit ? held : ItemStack.EMPTY);
        if (fit && !player.isCreative()) {
            held.shrink(1);
        }
        if (!old.isEmpty()) {
            giveBack(player, old, deployer);
        }
        level.playSound(null, event.getPos(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.25F, 1.6F);
        player.sendOverlayMessage(fit
                ? Component.translatable("creativeengineering.die.fitted", held.isEmpty() ? dies.getDie().getHoverName() : held.getHoverName())
                : Component.translatable("creativeengineering.die.removed"));
    }

    /**
     * The die that came out. A Deployer doesn't get it into its hand, or it would fit it again on the next stroke, and so on
     * for ever: in another slot it is a leftover, which a Deployer holds ready for a funnel or a player and waits.
     */
    private static void giveBack(Player player, ItemStack old, boolean deployer) {
        Inventory inventory = player.getInventory();
        if (deployer) {
            for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
                if (i != inventory.getSelectedSlot() && inventory.getItem(i).isEmpty()) {
                    inventory.setItem(i, old);
                    return;
                }
            }
        }
        inventory.placeItemBackInInventory(old);
    }

    /** Called from the press mixin. A fitted die decides the recipe; no die = Create's own result. */
    public static Optional<PressingRecipe> override(MechanicalPressBlockEntity press, ItemStack item,
            Optional<PressingRecipe> original) {
        DieBehaviour dies = DieBehaviour.get(press, DieBehaviour.TYPE);
        if (dies == null || dies.getDie().isEmpty() || press.getLevel() == null) {
            return original;
        }
        ItemStack die = dies.getDie();
        for (RecipeHolder<DiePressingRecipe> h : MachineRecipes.all(press.getLevel(), ModRecipes.DIE_PRESSING_TYPE.get())) {
            DiePressingRecipe r = h.value();
            if (r.die().test(die) && r.ingredient().test(item)) {
                return Optional.of(asPressing(r));
            }
        }
        return Optional.empty(); // a die is fitted: no plain pressing (a steel ingot must not become a sheet)
    }

    private static synchronized PressingRecipe asPressing(DiePressingRecipe r) {
        return AS_PRESSING.computeIfAbsent(r, k -> new PressingRecipe(new DieParams(k)));
    }

    /** A die recipe as Create's recipe parameters, chances included (Create's own factory only takes certain results). */
    private static final class DieParams extends ProcessingRecipeParams {
        DieParams(DiePressingRecipe r) {
            ingredients.add(r.ingredient());
            results.addAll(r.results());
        }
    }
}
