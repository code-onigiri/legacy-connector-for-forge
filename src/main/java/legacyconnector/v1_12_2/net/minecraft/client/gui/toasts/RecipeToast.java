package legacyconnector.v1_12_2.net.minecraft.client.gui.toasts;

/**
 * The "new recipes unlocked" toast. Recipe toasts are the modern game's own; this class is what one is in a mod's own toast stack
 * ({@link GuiToast#mcc$install}), so a mod can tell it apart by class (to hide recipe toasts), and it is drawn as the modern toast.
 */
public class RecipeToast implements IToast {
    private final Object modern;

    private RecipeToast(Object modern) {
        this.modern = modern;
    }

    /** A modern recipe toast as this class. */
    public static RecipeToast mcc$wrap(Object modern) {
        return new RecipeToast(modern);
    }

    public Object mcc$wrapped() {
        return modern;
    }

    @Override
    public Visibility draw(GuiToast toastGui, long delta) {
        return dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.drawModern(modern, delta);
    }
}
