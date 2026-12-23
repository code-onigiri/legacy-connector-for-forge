package legacyconnector.v1_12_2.net.minecraft.client.tutorial;

import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.client.Minecraft;
import legacyconnector.v1_12_2.net.minecraft.util.MouseHelper;
import legacyconnector.v1_12_2.net.minecraft.client.multiplayer.WorldClient;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.MovementInput;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult;
import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;
import legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentKeybind;

/**
 * 1.12.2's tutorial ({@code Minecraft.getTutorial()}), over the modern one. Its step is {@link #tutorialStep}: a vanilla step stands for the
 * modern tutorial's own (its hints are the modern ones), and a mod may put its own step there (by reflection, as VoxelMap's welcome step does).
 * While a mod's step is in place it is the tutorial's step, as in 1.12.2: the modern tutorial ticks it and hands it the player's input instead of
 * its own step ({@code TutorialLegacyStep1122Mixin}). {@link #setStep} sets the step of both and the {@code tutorialStep} option.
 */
public class Tutorial {
    private static Tutorial instance;

    private final Minecraft minecraft;
    /** The current step (1.12.2's private field, which mods replace by reflection). */
    private ITutorialStep tutorialStep;

    public Tutorial(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    /** The client's tutorial. */
    public static synchronized Tutorial mcc$instance() {
        if (instance == null) {
            instance = new Tutorial(Minecraft.getMinecraft());
            instance.tutorialStep = new VanillaStep(dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.currentStep());
        }
        return instance;
    }

    /** The client's tutorial if a mod asked for it, else null (the modern tutorial runs alone). */
    public static Tutorial mcc$existing() {
        return instance;
    }

    /** The step of a mod, while one is in place (the modern tutorial then hands its ticks and input to it); else null. */
    public ITutorialStep mcc$modStep() {
        ITutorialStep step = tutorialStep;
        return step == null || step instanceof VanillaStep ? null : step;
    }

    public void handleMovement(MovementInput input) {
        if (tutorialStep != null) tutorialStep.handleMovement(input);
    }

    public void handleMouse(MouseHelper mouseHelper) {
        if (tutorialStep != null) tutorialStep.handleMouse(mouseHelper);
    }

    public void onMouseHover(WorldClient worldIn, RayTraceResult result) {
        if (tutorialStep != null && result != null && worldIn != null) tutorialStep.onMouseHover(worldIn, result);
    }

    public void onHitBlock(WorldClient worldIn, BlockPos pos, IBlockState state, float diggingStage) {
        if (tutorialStep != null) tutorialStep.onHitBlock(worldIn, pos, state, diggingStage);
    }

    /** The player opened the inventory: the step is told (a vanilla step's is the modern tutorial's). */
    public void openInventory() {
        if (tutorialStep instanceof VanillaStep) dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.openInventory();
        else if (tutorialStep != null) tutorialStep.openInventory();
    }

    /** An item entered a slot of the player's inventory. */
    public void handleSetSlot(ItemStack stack) {
        if (tutorialStep instanceof VanillaStep) dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.getItem(stack);
        else if (tutorialStep != null) tutorialStep.handleSetSlot(stack);
    }

    /** Stops the current step (the world was left). */
    public void stop() {
        if (tutorialStep != null) {
            tutorialStep.onStop();
            tutorialStep = null;
        }
        dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.stop();
    }

    /** Starts the step the options name. */
    public void reload() {
        if (tutorialStep != null) stop();
        tutorialStep = currentOption().create(this);
        dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.start();
    }

    /** One client tick of a mod's step (the modern tutorial ticks its own steps): a step without a world is stopped. */
    public void update() {
        if (tutorialStep != null) {
            if (Minecraft.mcc$get$world(minecraft) != null) tutorialStep.update();
            else stop();
        } else if (Minecraft.mcc$get$world(minecraft) != null) {
            reload();
        }
    }

    /** Sets the step: the option (saved), and a new step in place of the current one, here and in the modern tutorial. */
    public void setStep(TutorialSteps step) {
        dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.setStep(step.getName());
        if (tutorialStep != null) {
            tutorialStep.onStop();
            tutorialStep = step.create(this);
        }
    }

    public Minecraft getMinecraft() {
        return minecraft;
    }

    /** The player's game mode (NOT_SET without a world). */
    public legacyconnector.v1_12_2.net.minecraft.world.GameType getGameType() {
        return dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.gameType();
    }

    /** The key bound to a control, as text (the hints name the player's keys). */
    public static ITextComponent createKeybindComponent(String keybind) {
        TextComponentKeybind out = new TextComponentKeybind(keybind);
        out.getStyle().setBold(true);
        return out;
    }

    static TutorialSteps currentOption() {
        return TutorialSteps.getTutorial(dev.modding.legacyconnector.v1_12_2.client.Tutorials1122.currentStep());
    }

    /** A vanilla step: its hints are the modern tutorial's own step of that name. */
    public static final class VanillaStep implements ITutorialStep {
        private final String name;

        VanillaStep(TutorialSteps step) {
            this(step.getName());
        }

        VanillaStep(String name) {
            this.name = name;
        }

        public String mcc$name() {
            return name;
        }
    }
}
