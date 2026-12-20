package dev.modding.legacyconnector.mixin;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import dev.modding.legacyconnector.core.SectionBottoms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Each section of a chunk learns its bottom block y when the chunk is made ({@link SectionBottoms}: legacy {@code bottomBlockY()}). */
@Mixin(ChunkAccess.class)
public abstract class ChunkAccessSectionBottomMixin {
    /**
     * The sections this constructor made. Not {@code getSections()}: {@link net.minecraft.world.level.chunk.ImposterProtoChunk} answers that from the chunk
     * it wraps, a field its constructor has not set yet when this runs (and whose sections were given their bottoms when that chunk was made).
     */
    @Shadow
    @Final
    protected LevelChunkSection[] sections;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void legacyconnector$sectionBottoms(CallbackInfo ci) {
        ChunkAccess self = (ChunkAccess) (Object) this;
        for (int i = 0; i < sections.length; i++) {
            SectionBottoms.set(sections[i], SectionPos.sectionToBlockCoord(self.getSectionYFromSectionIndex(i)));
        }
    }
}
