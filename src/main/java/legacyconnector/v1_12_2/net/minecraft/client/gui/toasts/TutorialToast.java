package legacyconnector.v1_12_2.net.minecraft.client.gui.toasts;

import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;

/**
 * A tutorial hint toast (move, look, punch a tree): an icon, a title, an optional subtitle and an optional progress bar. A mod builds one with
 * 1.12.2's constructor and shows it ({@code getToastGui().add}): it is the modern tutorial toast ({@link #mcc$modern}), which {@link #hide} and
 * {@link #setProgress} drive. In a mod's own toast stack ({@link GuiToast#mcc$install}) the game's tutorial toasts are this class too, so a mod
 * can tell them apart by class; both are drawn as the modern toast.
 */
public class TutorialToast implements IToast {
    private final Object modern;

    private TutorialToast(Object modern) {
        this.modern = modern;
    }

    /** 1.12.2's constructor: the toast's icon, title, subtitle (may be null) and whether it shows a progress bar. */
    public TutorialToast(Icons icon, ITextComponent title, ITextComponent subtitle, boolean hasProgressBar) {
        this(dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.tutorial(icon == null ? null : icon.name(),
                title == null ? net.minecraft.network.chat.Component.empty() : title.mcc$modern(),
                subtitle == null ? null : subtitle.mcc$modern(), hasProgressBar));
    }

    /** A modern tutorial toast as this class. */
    public static TutorialToast mcc$wrap(Object modern) {
        return new TutorialToast(modern);
    }

    public Object mcc$wrapped() {
        return modern;
    }

    @Override
    public Visibility draw(GuiToast toastGui, long delta) {
        return dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.drawModern(modern, delta);
    }

    /** Slides the toast out (the hint was followed). */
    public void hide() {
        dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.hideTutorial(modern);
    }

    /** The progress bar's fill, 0 to 1. */
    public void setProgress(float progress) {
        dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.tutorialProgress(modern, progress);
    }

    /** 1.12.2's tutorial icons: the modern toast's icons of the same names. */
    public enum Icons {
        MOVEMENT_KEYS(0, 0),
        MOUSE(1, 0),
        TREE(2, 0),
        RECIPE_BOOK(0, 1),
        WOODEN_PLANKS(1, 1);

        private final int column;
        private final int row;

        Icons(int column, int row) {
            this.column = column;
            this.row = row;
        }

        /** Draws the 20x20 icon at x, y (inside a toast's or a mod's own drawing). */
        public void draw(legacyconnector.v1_12_2.net.minecraft.client.gui.Gui gui, int x, int y) {
            dev.modding.legacyconnector.v1_12_2.client.LegacyToasts1122.drawTutorialIcon(name(), x, y);
        }
    }
}
