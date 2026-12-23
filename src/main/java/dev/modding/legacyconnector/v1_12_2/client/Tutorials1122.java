package dev.modding.legacyconnector.v1_12_2.client;

import legacyconnector.v1_12_2.net.minecraft.client.tutorial.ITutorialStep;
import legacyconnector.v1_12_2.net.minecraft.client.tutorial.Tutorial;

/** The modern tutorial for 1.12.2's ({@link Tutorial}): its option, its steps and the input a mod's step is handed. Client only. */
public final class Tutorials1122 {
    private static boolean reported;

    private Tutorials1122() {}

    private static net.minecraft.client.Minecraft mc() {
        return net.minecraft.client.Minecraft.getInstance();
    }

    /** The name of the step the options hold. */
    public static String currentStep() {
        try {
            return mc().options.tutorialStep.getName();
        } catch (RuntimeException | LinkageError e) {
            return "none";
        }
    }

    /** Sets the option (saved) and the modern tutorial's step. */
    public static void setStep(String name) {
        mc().getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.getByName(name));
    }

    /** Sets the option only (a mod writes {@code gameSettings.tutorialStep}). */
    public static void setOption(String name) {
        mc().options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.getByName(name);
    }

    public static void stop() {
        mc().getTutorial().stop();
    }

    public static void start() {
        mc().getTutorial().start();
    }

    public static void openInventory() {
        mc().getTutorial().onOpenInventory();
    }

    public static void getItem(legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
        mc().getTutorial().onGetItem(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(stack));
    }

    public static legacyconnector.v1_12_2.net.minecraft.world.GameType gameType() {
        var mode = mc().gameMode;
        return mode == null ? legacyconnector.v1_12_2.net.minecraft.world.GameType.NOT_SET
                : legacyconnector.v1_12_2.net.minecraft.world.GameType.mcc$of(mode.getPlayerMode());
    }

    // ------------------------------------------------------------------ the modern tutorial's calls, while a mod's step is in place

    /** The mod's step in place of the tutorial's own, or null. */
    public static ITutorialStep modStep() {
        Tutorial t = Tutorial.mcc$existing();
        return t == null ? null : t.mcc$modStep();
    }

    /** A tick of the modern tutorial: the mod's step is ticked as 1.12.2 ticked it. */
    public static void tick() {
        Tutorial t = Tutorial.mcc$existing();
        if (t != null) run(t::update);
    }

    public static void input(net.minecraft.client.player.Input input) {
        ITutorialStep step = modStep();
        if (step != null) run(() -> step.handleMovement(legacyconnector.v1_12_2.net.minecraft.util.MovementInput.mcc$of(input)));
    }

    public static void mouse(double dx, double dy) {
        ITutorialStep step = modStep();
        if (step == null) return;
        var helper = new legacyconnector.v1_12_2.net.minecraft.util.MouseHelper();
        helper.deltaX = (int) dx;
        helper.deltaY = (int) dy;
        run(() -> step.handleMouse(helper));
    }

    public static void lookAt(net.minecraft.client.multiplayer.ClientLevel level, net.minecraft.world.phys.HitResult hit) {
        ITutorialStep step = modStep();
        if (step == null || level == null || hit == null) return;
        if (!(dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level) instanceof legacyconnector.v1_12_2.net.minecraft.client.multiplayer.WorldClient world)) return;
        run(() -> step.onMouseHover(world, legacyconnector.v1_12_2.net.minecraft.util.math.RayTraceResult.mcc$of(hit)));
    }

    public static void destroyBlock(net.minecraft.client.multiplayer.ClientLevel level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state, float stage) {
        ITutorialStep step = modStep();
        if (step == null) return;
        var world = dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122.wrap(level) instanceof legacyconnector.v1_12_2.net.minecraft.client.multiplayer.WorldClient w ? w : null;
        var legacyPos = new legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos(pos.getX(), pos.getY(), pos.getZ());
        run(() -> step.onHitBlock(world, legacyPos, dev.modding.legacyconnector.v1_12_2.bridge.StatesBridge1122.toLegacy(state), stage));
    }

    public static void openedInventory() {
        ITutorialStep step = modStep();
        if (step != null) run(step::openInventory);
    }

    public static void gotItem(net.minecraft.world.item.ItemStack stack) {
        ITutorialStep step = modStep();
        if (step != null) run(() -> step.handleSetSlot(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack)));
    }

    private static void run(Runnable r) {
        try {
            r.run();
        } catch (RuntimeException | LinkageError e) {
            if (!reported) {
                reported = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Tutorial").warn("A 1.12.2 tutorial step failed", e);
            }
        }
    }
}
