package dev.modding.legacyconnector.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentPieces;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.MONUMENT_CORE_ROOM}): 1.12.2 coremods add to the ocean monument's core room after its first
 * box (1.21's room is built in the same steps), with a legacy view of the room. A no-op without such a hook.
 */
@CoremodHook
@Mixin(OceanMonumentPieces.OceanMonumentCoreRoom.class)
public abstract class MonumentCoreRoomHookGame1122bMixin {
    @Inject(method = "postProcess", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/structures/OceanMonumentPieces$OceanMonumentCoreRoom;generateBox(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/world/level/levelgen/structure/BoundingBox;IIIIIILnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Z)V",
            ordinal = 0, shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodG2bMonumentCoreRoom(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
            BoundingBox box, ChunkPos chunk, BlockPos pivot, CallbackInfo ci) {
        if (CoremodSitesGame1122b.MONUMENT_CORE_ROOM.listed()) CoremodSitesGame1122b.monumentCoreRoom((StructurePiece) (Object) this, level, box);
    }
}
