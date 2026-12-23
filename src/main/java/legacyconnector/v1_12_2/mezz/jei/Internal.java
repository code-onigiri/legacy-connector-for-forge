package legacyconnector.v1_12_2.mezz.jei;

/** JEI 4's (1.12.2) internal access point; plugins' own recipe transfer handlers take the stack helper from here. */
public final class Internal {
    private static final legacyconnector.v1_12_2.mezz.jei.startup.StackHelper STACK_HELPER = new legacyconnector.v1_12_2.mezz.jei.startup.StackHelper();
    /** JEI 4's input handler (plugins reach the bookmark list through it by reflection). */
    private static final legacyconnector.v1_12_2.mezz.jei.input.InputHandler inputHandler = new legacyconnector.v1_12_2.mezz.jei.input.InputHandler();

    private Internal() {
    }

    public static legacyconnector.v1_12_2.mezz.jei.input.InputHandler getInputHandler() {
        return inputHandler;
    }

    public static legacyconnector.v1_12_2.mezz.jei.startup.StackHelper getStackHelper() {
        return STACK_HELPER;
    }
}
