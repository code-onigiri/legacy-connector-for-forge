package dev.modding.legacyconnector.core.swap;

/**
 * The places of the modern player where a legacy method of the player class can be called from: the legacy method an overriding mod class would have
 * run, and the modern method the game calls for it. A slot is generic (named after the legacy behaviour, never a mod); the version adapters map it to the
 * version's method names ({@code PlayerSwaps1122}, {@code PlayerSwaps1710}).
 */
public enum SwapSlot {
    /** Entity.onUpdate: the player's tick ({@code Player.tick}). */
    TICK("onUpdate", "tick"),
    /** EntityLivingBase.onLivingUpdate: movement input and the living update ({@code Player.aiStep}). */
    LIVING_UPDATE("onLivingUpdate", "aiStep"),
    /** Entity.updateRidden: the update while riding ({@code Player.rideTick}). */
    RIDE("updateRidden", "rideTick"),
    /** Entity.dismountRidingEntity / mountEntity(null): leaving the vehicle ({@code Entity.stopRiding}). */
    DISMOUNT("dismountRidingEntity", "stopRiding"),
    /** Entity.startRiding (1.7.10: mountEntity(vehicle)): boarding a vehicle ({@code Entity.startRiding}). */
    MOUNT("startRiding", "startRiding"),
    /** Entity.move / moveEntity ({@code Entity.move}). */
    MOVE("move", "move"),
    /** EntityPlayer.wakeUpPlayer ({@code Player.stopSleepInBed}). */
    WAKE("wakeUpPlayer", "stopSleepInBed"),
    /** Entity.attackEntityFrom ({@code LivingEntity.hurt}). */
    HURT("attackEntityFrom", "hurt"),
    /** EntityLivingBase.knockBack ({@code LivingEntity.knockback}; the attacker is not known there). */
    KNOCKBACK("knockBack", "knockback"),
    /** EntityPlayer.isSpectator ({@code Player.isSpectator}). */
    SPECTATOR("isSpectator", "isSpectator"),
    /** Entity.isSneaking ({@code Entity.isShiftKeyDown}). */
    SNEAKING("isSneaking", "isShiftKeyDown"),
    /** Entity.isEntityInsideOpaqueBlock ({@code Entity.isInWall}). */
    IN_WALL("isEntityInsideOpaqueBlock", "isInWall"),
    /** EntityLivingBase.isServerWorld ({@code Entity.isEffectiveAi}: the side that runs the AI and movement). */
    SERVER_WORLD("isServerWorld", "isEffectiveAi"),
    /** Entity.getEyeHeight ({@code Entity.getEyeHeight}, final in the modern game: the handler sits inside it). */
    EYE_HEIGHT("getEyeHeight", "getEyeHeight"),
    /** EntityPlayer.getBedOrientationInDegrees ({@code LivingEntity.getBedOrientation}, a direction: the degrees are mapped back to the nearest one). */
    BED_ORIENTATION("getBedOrientationInDegrees", "getBedOrientation"),
    /** AbstractClientPlayer.getLocationCape ({@code AbstractClientPlayer.getSkin}: the cape texture of the returned skin is replaced). */
    CAPE("getLocationCape", "getSkin"),
    /** Entity.getBrightnessForRender ({@code EntityRenderer.getPackedLightCoords}: the same sky and block light packing). */
    BRIGHTNESS("getBrightnessForRender", "getPackedLightCoords"),
    /** EntityPlayerMP.clonePlayer: copying the old player into the new one at respawn ({@code ServerPlayer.restoreFrom}, called on the new player). */
    CLONE("clonePlayer", "restoreFrom"),
    /** Entity.setInPortal: standing in a portal block ({@code Entity.setAsInsidePortal}; the shim's super call replays it with the pending arguments). */
    PORTAL("setInPortal", "setAsInsidePortal");

    public final String legacy;
    public final String modern;

    SwapSlot(String legacy, String modern) {
        this.legacy = legacy;
        this.modern = modern;
    }
}
