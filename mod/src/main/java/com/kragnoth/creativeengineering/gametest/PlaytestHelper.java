package com.kragnoth.creativeengineering.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.UnknownGameTestException;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps the 1.21.1 meaning of test positions. They counted from the structure block, one below the build, so the
 * playground's two floor layers are y 1 and 2; since 1.21.5 vanilla counts from the build's own corner.
 */
public final class PlaytestHelper extends GameTestHelper {
    PlaytestHelper(GameTestInfo info) {
        super(info);
    }

    @Override
    public BlockPos absolutePos(BlockPos pos) {
        return super.absolutePos(pos.below());
    }

    @Override
    public BlockPos relativePos(BlockPos pos) {
        return super.relativePos(pos).above();
    }

    @Override
    public Vec3 absoluteVec(Vec3 vec) {
        return super.absoluteVec(vec.subtract(0, 1, 0));
    }

    @Override
    public Vec3 relativeVec(Vec3 vec) {
        return super.relativeVec(vec).add(0, 1, 0);
    }

    /** The block entity there, or null (vanilla's own wants its class and fails the test when there is none). */
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> T getBlockEntity(BlockPos pos) {
        return (T) getLevel().getBlockEntity(absolutePos(pos));
    }

    /** Takes down the barrier walls vanilla puts round every test. */
    public void removeBarriers() {
        testInfo.getTestInstanceBlockEntity().removeBarriers();
    }

    /** An exception that isn't a failed check fails the test for good; vanilla lets it take the server down. */
    @Override
    public void succeedWhen(Runnable check) {
        super.succeedWhen(() -> {
            try {
                check.run();
            } catch (GameTestException e) {
                throw e;
            } catch (RuntimeException e) {
                testInfo.fail(new UnknownGameTestException(e));
                throw assertionException(net.minecraft.network.chat.Component.literal(e.toString()));
            }
        });
    }
}
