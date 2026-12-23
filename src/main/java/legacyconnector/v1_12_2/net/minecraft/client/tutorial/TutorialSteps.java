package legacyconnector.v1_12_2.net.minecraft.client.tutorial;

/**
 * 1.12.2's tutorial steps, the modern ones of the same names. The vanilla steps' hints are the modern tutorial's own: {@link #create} gives the
 * step that stands for it in {@link Tutorial#tutorialStep}.
 */
public enum TutorialSteps {
    MOVEMENT("movement"),
    FIND_TREE("find_tree"),
    PUNCH_TREE("punch_tree"),
    OPEN_INVENTORY("open_inventory"),
    CRAFT_PLANKS("craft_planks"),
    NONE("none");

    private final String name;

    TutorialSteps(String name) {
        this.name = name;
    }

    public ITutorialStep create(Tutorial tutorial) {
        return new Tutorial.VanillaStep(this);
    }

    public String getName() {
        return name;
    }

    /** The step of this name, or NONE. */
    public static TutorialSteps getTutorial(String name) {
        for (TutorialSteps step : values()) {
            if (step.name.equals(name)) return step;
        }
        return NONE;
    }
}
