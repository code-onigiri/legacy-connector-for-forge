package legacyconnector.v1_12_2.net.minecraftforge.common.model;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.UnmodifiableIterator;

/**
 * Forge 1.12.2's model part helpers. An OBJ model (Forge's or a mod's copy of it) asks its state about each group through the part
 * {@link #getHiddenModelPart} makes of the group's path, and a state reads the path back with {@link #getParts}; any other part has none.
 */
public enum Models {
    ;

    public static IModelPart getHiddenModelPart(ImmutableList<String> path) {
        return new HiddenModelPart(path);
    }

    public static UnmodifiableIterator<String> getParts(IModelPart part) {
        if (part instanceof HiddenModelPart hidden) return hidden.path.iterator();
        return ImmutableSet.<String>of().iterator();
    }

    private static final class HiddenModelPart implements IModelPart {
        private final ImmutableList<String> path;

        private HiddenModelPart(ImmutableList<String> path) {
            this.path = path == null ? ImmutableList.of() : path;
        }
    }
}
