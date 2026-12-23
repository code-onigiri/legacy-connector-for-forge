package legacyconnector.v1_7_10.net.minecraft.entity.player;

import legacyconnector.v1_7_10.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_7_10.net.minecraft.util.IChatComponent;
import legacyconnector.v1_7_10.net.minecraft.world.WorldServer;
import net.minecraft.server.level.ServerPlayer;

public class EntityPlayerMP extends EntityPlayer implements legacyconnector.v1_7_10.net.minecraft.inventory.ICrafting {
    /** The chat setting the player's client reported (full, commands only, hidden). */
    public EntityPlayer.EnumChatVisibility func_147096_v() {
        return EntityPlayer.EnumChatVisibility.mcc$of(mcc$serverPlayer().getChatVisibility());
    }

    /** Resets the idle timer (nothing to do: the modern server tracks activity itself). */
    public void markPlayerActive() {
    }

    public final MinecraftServer mcServer;
    public int ping;
    private legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager mcc$manager;

    /** Phantom: the block interaction manager (redirected to {@code mcc$get$theItemInWorldManager}). */
    @Deprecated
    public legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager theItemInWorldManager;

    public static legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager mcc$get$theItemInWorldManager(EntityPlayerMP p) {
        if (p.mcc$manager == null) {
            p.mcc$manager = new legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager(
                    legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(p.mcc$serverPlayer().serverLevel()), p.mcc$serverPlayer());
        }
        return p.mcc$manager;
    }

    private legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile mcc$stats;

    /** The player's statistics and achievements (its achievements are the player's own, see {@code addStat}). */
    public legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile getStatFile() {
        if (mcc$stats == null) mcc$stats = new legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile(mcc$serverPlayer().getUUID());
        return mcc$stats;
    }

    public EntityPlayerMP(ServerPlayer modern) {
        super(modern);
        this.mcServer = MinecraftServer.mcc$wrap(modern.server);
    }

    /**
     * A server player no client is connected to, as mods built with {@code new EntityPlayerMP(server, world, profile,
     * new ItemInWorldManager(world))} (Thaumcraft reading offline research): backed by NeoForge's fake player.
     */
    public EntityPlayerMP(MinecraftServer server, WorldServer world, com.mojang.authlib.GameProfile profile,
            legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager manager) {
        this(mcc$boundOrFake(world, profile));
    }

    /** The server player a coremod's class swap is constructing this class as a view of, else NeoForge's fake player of the profile. */
    private static ServerPlayer mcc$boundOrFake(WorldServer world, com.mojang.authlib.GameProfile profile) {
        if (dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge.takeViewBinding() instanceof ServerPlayer bound) return bound;
        return dev.modding.legacyconnector.core.LegacyFakePlayers.get((net.minecraft.server.level.ServerLevel) world.mcc$fullLevel(), profile);
    }

    /** 1.6.4 shape {@code new EntityPlayerMP(server, world, name, manager)}: an offline profile of that name. */
    public EntityPlayerMP(MinecraftServer server, legacyconnector.v1_7_10.net.minecraft.world.World world, String name,
            legacyconnector.v1_7_10.net.minecraft.server.management.ItemInWorldManager manager) {
        this(server, (WorldServer) world, new com.mojang.authlib.GameProfile(net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(name == null ? "" : name), name), manager);
    }

    /** {@code (MinecraftServer, WorldServer, GameProfile, ItemInWorldManager)}: the server, the player's world, profile and interaction manager. */
    @Override
    protected Object[] mcc$legacyConstructorArgs() {
        return new Object[] {mcServer, mcc$get$worldObj(this), getGameProfile(), mcc$get$theItemInWorldManager(this)};
    }

    /** 1.6.4 and older: {@code (MinecraftServer, World, String name, ItemInWorldManager)} (Player API 1.6.4 creates its server player state there). */
    @Override
    protected Object[] mcc$legacyConstructorArgs(String desc) {
        Object[] args = mcc$legacyConstructorArgs();
        // 1.7.10's constructor takes a GameProfile there and no String at all
        if (desc != null && desc.contains("Ljava/lang/String;")) args[2] = getGameProfile().getName();
        return args;
    }

    public ServerPlayer mcc$serverPlayer() {
        return (ServerPlayer) mcc$entity;
    }

    @Override
    public void addChatMessage(IChatComponent message) {
        mcc$serverPlayer().sendSystemMessage(message.mcc$toModern());
    }

    public WorldServer getServerForPlayer() {
        return (WorldServer) WorldServer.mcc$wrap(mcc$serverPlayer().serverLevel());
    }

    public String getPlayerIP() {
        return mcc$serverPlayer().getIpAddress();
    }

    /** Has health, food and experience sent again. */
    public void setPlayerHealthUpdated() {
        mcc$serverPlayer().resetSentInfo();
    }

    public void mountEntityAndWakeUp() {
        mcc$serverPlayer().stopSleeping();
    }

    public void closeContainer() {
        mcc$serverPlayer().closeContainer();
    }

    public void sendContainerToPlayer(Object container) {
        sendContainerToPlayer(container instanceof legacyconnector.v1_7_10.net.minecraft.inventory.Container c ? c : null);
    }

    // ICrafting: mods cast the entries of Container.crafters to EntityPlayerMP, so the player is its own container listener.
    /** Called when a container opens, whose menu sends its contents itself; {@link #sendContainerToPlayer} is the resend mods ask for. */
    @Override
    public void sendContainerAndContentsToPlayer(legacyconnector.v1_7_10.net.minecraft.inventory.Container container, java.util.List items) {
    }

    /** A slot shown with something other than what it holds (the menu itself sends what the slots hold). */
    @Override
    public void sendSlotContents(legacyconnector.v1_7_10.net.minecraft.inventory.Container container, int slot, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack) {
        if (container == null || !(mcc$entity instanceof ServerPlayer sp) || sp.connection == null) return;
        if (slot < 0 || slot >= container.inventorySlots.size()) return;
        if (legacyconnector.v1_7_10.net.minecraft.item.ItemStack.areItemStacksEqual(stack, ((legacyconnector.v1_7_10.net.minecraft.inventory.Slot) container.inventorySlots.get(slot)).getStack())) return;
        if (!(container.mcc$menu instanceof net.minecraft.world.inventory.AbstractContainerMenu menu) || sp.containerMenu != menu) return;
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(), slot,
                legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$toModern(stack)));
    }

    @Override
    public void sendProgressBarUpdate(legacyconnector.v1_7_10.net.minecraft.inventory.Container container, int id, int value) {
        if (mcc$entity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            dev.modding.legacyconnector.v1_7_10.bridge.GuiBridge.sendProgressBar(sp, container.windowId, id, value);
        }
    }

    /**
     * Sends every slot of the container again: mods call it when the client predicted something the server refused (an item that seems used up, a
     * block placed for a moment), which a send of the changes alone does not put right, as nothing changed on the server.
     */
    public void sendContainerToPlayer(legacyconnector.v1_7_10.net.minecraft.inventory.Container container) {
        ServerPlayer player = mcc$serverPlayer();
        if (container != null && container.mcc$menu instanceof net.minecraft.world.inventory.AbstractContainerMenu menu && menu == player.containerMenu) menu.sendAllDataToRemote();
        else player.containerMenu.sendAllDataToRemote();
    }

    public void updateHeldItem() {
        mcc$serverPlayer().containerMenu.broadcastChanges();
    }

    public java.util.List loadedChunks = new java.util.ArrayList();

    /**
     * The window id of the container opened last (1-100). 1.7.10 mods that open containers themselves (IndustrialCraft 2's
     * {@code Platform.launchGui}, Forestry, EnderIO) bump it by hand or through {@link #getNextWindowId}, tell the client the number
     * and put it on {@code openContainer.windowId}.
     */
    public int currentWindowId;

    public void getNextWindowId() {
        currentWindowId = currentWindowId % 100 + 1;
    }

    private legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer mcc$netHandler;

    /**
     * The player's connection handler, made on first use (nothing declared it, so it read as null: every mod sending a packet
     * through {@code player.playerNetServerHandler} failed, the CodeChicken mods' and EnderIO's login packets among them).
     * Mods' fake players assign their own.
     */
    public static legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer mcc$get$playerNetServerHandler(EntityPlayerMP p) {
        if (p.mcc$netHandler == null) p.mcc$netHandler = new legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer(p);
        return p.mcc$netHandler;
    }

    public static void mcc$set$playerNetServerHandler(EntityPlayerMP p, legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer handler) {
        p.mcc$netHandler = handler;
        // a mod's handler subclass that overrides a packet method gets the host's packets (1.6.4 mods; HandlerOverrides164)

    }

    /** Whether the player respawns at their spawn point even without a bed or anchor there (the point was set by a command). */
    public boolean isSpawnForced(int dimension) {
        return mcc$serverPlayer().isRespawnForced();
    }

    /** The per-tick update of the player (the host's: containers, health, experience and chunk data are sent). */
    public void onUpdateEntity() {
        mcc$serverPlayer().doTick();
    }

    /** Counts the distance moved into the walking, swimming, climbing and flying statistics. */
    public void addMovementStat(double dx, double dy, double dz) {
        try (var scope = dev.modding.legacyconnector.core.swap.SwapGuard.forward(mcc$serverPlayer(), dev.modding.legacyconnector.core.swap.SwapSlot.MOVEMENT_STAT)) {
            mcc$serverPlayer().checkMovementStatistics(dx, dy, dz);
        }
    }

    /** The time (milliseconds, game clock) of the player's last action, which the idle kick counts from. */
    public long getLastActiveTime() {
        return mcc$serverPlayer().getLastActionTime();
    }
}
