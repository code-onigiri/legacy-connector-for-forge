package legacyconnector.v1_12_2.net.minecraft.client.tutorial;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.MouseHelper;
import legacyconnector.v1_12_2.net.minecraft.client.multiplayer.WorldClient;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.MovementInput;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult;

/** 1.12.2's tutorial step: the tutorial ticks the current step and tells it what the player does. Every method does nothing by default. */
public interface ITutorialStep {
    default void onStop() {
    }

    default void update() {
    }

    default void handleMovement(MovementInput input) {
    }

    default void handleMouse(MouseHelper mouseHelper) {
    }

    default void onMouseHover(WorldClient worldIn, RayTraceResult result) {
    }

    default void onHitBlock(WorldClient worldIn, BlockPos pos, IBlockState state, float diggingStage) {
    }

    default void openInventory() {
    }

    default void handleSetSlot(ItemStack stack) {
    }
}
