package com.kragnoth.creativeengineering.content.shared;

import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The batch a vat or column works on: its ingredients are already used, so losing it loses them. Every block has one of
 * these and saves it, but only the controller's runs. When the controller changes, the new one takes the batch over;
 * {@link #take} empties the giver, so a batch is never in two places. A batch that can't be taken (another recipe is
 * running) waits in its block until the controller is free.
 */
public final class RunningBatch {
    /** Where a broken block looks for a neighbour to pass its batch to: its own level first, that's where the heat is. */
    public static final Direction[] HEIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN};

    @Nullable private Identifier recipe;
    private int count;
    private float progress;

    @Nullable public Identifier recipe() { return recipe; }
    /** How many times the recipe runs at once. */
    public int count() { return count; }
    public float progress() { return progress; }
    public boolean idle() { return recipe == null; }

    public void start(Identifier recipe, int count) {
        this.recipe = recipe;
        this.count = count;
        progress = 0;
    }

    public void clear() {
        recipe = null;
        count = 0;
        progress = 0;
    }

    /** @return true once it's done; it doesn't run on past that while it waits for room */
    public boolean advance(float speed, float time) {
        progress = Math.min(progress + speed, time);
        return progress >= time;
    }

    /** Takes {@code n} finished batches off. */
    public void finish(int n) {
        count -= n;
        if (count <= 0) {
            clear();
        }
    }

    public boolean canTake(RunningBatch other) {
        return other != this && !other.idle() && (idle() || recipe.equals(other.recipe));
    }

    /** Moves {@code other} into this one. Two of the same recipe run on as one, with the average of their progress. */
    public void take(RunningBatch other) {
        int sum = Math.max(1, count + other.count);
        progress = idle() ? other.progress : (progress * count + other.progress * other.count) / sum;
        recipe = other.recipe;
        count = sum;
        other.clear();
    }

    public void write(ValueOutput tag) {
        if (recipe != null) {
            tag.putString("Active", recipe.toString());
        }
        tag.putInt("Batches", count);
        tag.putFloat("Progress", progress);
    }

    public void read(ValueInput tag) {
        recipe = tag.getString("Active").map(Identifier::tryParse).orElse(null);
        count = tag.getIntOr("Batches", 0);
        progress = tag.getFloatOr("Progress", 0f);
    }
}
