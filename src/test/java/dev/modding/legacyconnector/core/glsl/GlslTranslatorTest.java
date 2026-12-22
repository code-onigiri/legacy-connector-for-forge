package dev.modding.legacyconnector.core.glsl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GlslTranslatorTest {
    @Test
    void uniformArraysSizedByANameAreDeclared() {
        String fragment = """
                #version 120
                #define LAYERS 4
                const int cosmiccount = 10;
                uniform vec2 cosmicuvs[cosmiccount];
                uniform float layers[LAYERS];
                uniform vec3 plain[3];
                uniform float sum[2 + 1];
                uniform float time;
                void main() {
                    gl_FragColor = vec4(cosmicuvs[0] + layers[1], plain[2].x + sum[0], time);
                }
                """;
        var sizes = GlslTranslator.link(null, fragment).uniforms().stream()
                .collect(Collectors.toMap(GlslTranslator.UniformDecl::name, GlslTranslator.UniformDecl::arraySize));
        assertEquals(10, sizes.get("cosmicuvs"));
        assertEquals(4, sizes.get("layers"));
        assertEquals(3, sizes.get("plain"));
        assertEquals(1, sizes.get("sum"));
        assertEquals(0, sizes.get("time"));
    }
}
