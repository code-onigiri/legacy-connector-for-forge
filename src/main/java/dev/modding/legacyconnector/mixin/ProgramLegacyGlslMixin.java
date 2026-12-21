package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.shaders.Program;
import java.io.InputStream;
import dev.modding.legacyconnector.core.glsl.LegacyShaderSources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * (local 5 of the static method is the source String; an ordinal would pick the String parameters before it.)
 * The GLSL the game is about to compile, a post-processing program or core shader of a legacy mod written for the old compatibility
 * profile (GLSL 1.10/1.20: attribute, varying, texture2D, gl_FragColor), becomes GLSL 1.50 (see {@link LegacyShaderSources}).
 */
@Mixin(Program.class)
public abstract class ProgramLegacyGlslMixin {
    @ModifyVariable(method = "compileShaderInternal", at = @At(value = "INVOKE_ASSIGN",
            target = "Lorg/apache/commons/io/IOUtils;toString(Ljava/io/InputStream;Ljava/nio/charset/Charset;)Ljava/lang/String;", remap = false), index = 5, require = 0)
    private static String legacyconnector$translateLegacyGlsl(String source, Program.Type type, String name, InputStream stream, String sourceName,
            com.mojang.blaze3d.preprocessor.GlslPreprocessor preprocessor) {
        return LegacyShaderSources.translate(type == Program.Type.VERTEX, name, source);
    }
}
