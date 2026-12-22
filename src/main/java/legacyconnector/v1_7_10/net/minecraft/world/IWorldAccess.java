package legacyconnector.v1_7_10.net.minecraft.world;

/** A listener for world changes, registered with {@link World#addWorldAccess}. */
public interface IWorldAccess {
    default void markBlockForUpdate(int x, int y, int z) {
    }
    /** Static entities (paintings, item frames) changed; {@code World.func_147450_X} tells every listener. */
    default void onStaticEntitiesChanged() {
    }
}
