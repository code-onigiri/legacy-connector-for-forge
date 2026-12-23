package legacyconnector.v1_7_10.net.minecraft.client.entity;

import legacyconnector.v1_7_10.net.minecraft.util.MovementInput;
import net.minecraft.world.entity.player.Player;

public class EntityPlayerSP extends AbstractClientPlayer {
    /** The field-of-view multiplier of the player's speed and effects (1 when standing still). */
    public float getFOVMultiplier() {
        return mcc$entity instanceof net.minecraft.client.player.LocalPlayer p ? p.getFieldOfViewModifier() : 1.0F;
    }

    public MovementInput movementInput = new MovementInput();

    public EntityPlayerSP(Player modern) {
        super(modern);
        // 1.7.10's client player stood at eye level: posY = feet + yOffset, and its eye height above posY was 0.12
        this.yOffset = (float) mcc$EYE;
        this.mcc$posYShift = mcc$EYE;
    }

    /** 1.7.10's constructor of the client player: mods subclass it for camera stand-ins (MCHeli's view entity); a remote player is the host. */
    public EntityPlayerSP(legacyconnector.v1_7_10.net.minecraft.client.Minecraft mc, legacyconnector.v1_7_10.net.minecraft.world.World world,
            legacyconnector.v1_7_10.net.minecraft.util.Session session, int dimension) {
        super(world, session != null && session.getProfile() != null ? session.getProfile()
                : new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("legacy-view-entity".getBytes()), "ViewEntity"));
        this.yOffset = (float) mcc$EYE;
        this.mcc$posYShift = mcc$EYE;
        this.mcc$constructedWith = new Object[] {mc, world, session, dimension};
    }

    private Object[] mcc$constructedWith;

    /** {@code (Minecraft, World, Session, int dimension)}: the arguments given, or for a view of the game's player the game, its world and session. */
    @Override
    protected Object[] mcc$legacyConstructorArgs() {
        if (mcc$constructedWith != null) return mcc$constructedWith;
        var mc = legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft();
        return new Object[] {mc, mcc$get$worldObj(this), mc == null ? null : mc.getSession(), mcc$get$dimension(this)};
    }

    /** 1.7.10's eye level above the feet: posY of the client player outside a frame's world render. */
    public static final double mcc$EYE = 1.62;

    /**
     * During a frame's world render: posY (and yOffset, so posY - yOffset is still the feet) at the eye height the camera really has. The
     * modern camera lowers the eye when the player sneaks (1.27), swims or crawls (0.4) or sleeps, where 1.7.10's view stayed at 1.62; legacy
     * renderers that place things relative to the player's interpolated posY (particle renderers that set their own camera offset,
     * world-space effects translated by -posY) drew everything that much too low. {@link #mcc$unpinEye} puts 1.62 back for game logic.
     */
    public void mcc$pinEye(double eye) {
        this.mcc$posYShift = eye;
        this.yOffset = (float) eye;
    }

    public void mcc$unpinEye() {
        if (this.mcc$posYShift == mcc$EYE) return;
        this.mcc$posYShift = mcc$EYE;
        this.yOffset = (float) mcc$EYE;
    }

    @Override
    public float getEyeHeight() {
        return Float.isNaN(mcc$eyeHeightOverride) ? 0.12F : mcc$eyeHeightOverride;
    }

    /** Phantom: the game (1.7.10 set it in the constructor; Player API's {@code getMcField} and its mods read it every tick). */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.client.Minecraft mc;

    public static legacyconnector.v1_7_10.net.minecraft.client.Minecraft mcc$get$mc(EntityPlayerSP p) {
        return legacyconnector.v1_7_10.net.minecraft.client.Minecraft.getMinecraft();
    }

    public static void mcc$set$mc(EntityPlayerSP p, legacyconnector.v1_7_10.net.minecraft.client.Minecraft v) {
        // there is one game
    }

    /** Phantom: the nether portal's screen effect, the modern spinning effect. */
    @Deprecated
    public float timeInPortal;
    /** Phantom: the last tick's {@link #timeInPortal}. */
    @Deprecated
    public float prevTimeInPortal;

    public static float mcc$get$timeInPortal(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.spinningEffectIntensity : 0.0F;
    }

    public static void mcc$set$timeInPortal(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.spinningEffectIntensity = v;
    }

    public static float mcc$get$prevTimeInPortal(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.oSpinningEffectIntensity : 0.0F;
    }

    public static void mcc$set$prevTimeInPortal(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.oSpinningEffectIntensity = v;
    }

    /** Phantom: how far the horse jump bar is charged (read only in the modern player; a write is dropped). */
    @Deprecated
    public float horseJumpPower;

    public static float mcc$get$horseJumpPower(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.getJumpRidingScale() : 0.0F;
    }

    public static void mcc$set$horseJumpPower(EntityPlayerSP p, float v) {
        // the modern player charges it from the jump key itself
    }

    // 1.7.10's first-person arm sway (the lagging copy of the view angles the held item swings by), read from the modern
    // player's xBob/yBob: Thaumcraft's Thaumometer undoes the sway with them, and with zeros it tilted by a tenth of the
    // player's pitch and yaw
    public static float mcc$get$renderArmPitch(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.xBob : 0.0F;
    }

    public static void mcc$set$renderArmPitch(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.xBob = v;
    }

    public static float mcc$get$prevRenderArmPitch(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.xBobO : 0.0F;
    }

    public static void mcc$set$prevRenderArmPitch(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.xBobO = v;
    }

    public static float mcc$get$renderArmYaw(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.yBob : 0.0F;
    }

    public static void mcc$set$renderArmYaw(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.yBob = v;
    }

    public static float mcc$get$prevRenderArmYaw(EntityPlayerSP p) {
        return p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l ? l.yBobO : 0.0F;
    }

    public static void mcc$set$prevRenderArmYaw(EntityPlayerSP p, float v) {
        if (p.mcc$player() instanceof net.minecraft.client.player.LocalPlayer l) l.yBobO = v;
    }

    public void closeScreen() {
        mcc$player().closeContainer();
    }

    /**
     * 1.7.10 turned the keyboard input into the living entity's movement here every tick. The modern player already moves
     * by its input; a mod calling it (a player subclass chaining to super) gets the input copied over again.
     */
    public void updateEntityActionState() {
        // inside a coremod's override (swap slot): the modern serverAiStep copies the input into the move fields and the jump flag first
        mcc$forwardActionState();
        mcc$syncInput();
        mcc$set$moveStrafing(this, movementInput.moveStrafe);
        mcc$set$moveForward(this, movementInput.moveForward);
    }

    /** Copies the modern keyboard input into {@link #movementInput}, which legacy code reads as plain fields. */
    public void mcc$syncInput() {
        if (mcc$player() instanceof net.minecraft.client.player.LocalPlayer local) {
            var in = local.input;
            movementInput.moveForward = in.forwardImpulse;
            movementInput.moveStrafe = in.leftImpulse;
            movementInput.jump = in.jumping;
            movementInput.sneak = in.shiftKeyDown;
        }
    }

    // Members125 batch 1

    /** 1.2.5 {@code ClientPlayerEntity.sendChat(text)}: sends a chat line (or, starting with a slash, a command) to the server. */
    public void mcc125$sendChat(String text) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection == null || text == null) return;
        if (text.startsWith("/")) connection.sendCommand(text.substring(1));
        else connection.sendChat(text);
    }

    /** 1.0 {@code getPlayerArmorValue()}: the armour the bar above the hearts shows (0 to 20). */
    public int mcc125$getDisplayArmorProtection() {
        return getTotalArmorValue();
    }
}
