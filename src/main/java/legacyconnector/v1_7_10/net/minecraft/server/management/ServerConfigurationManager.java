package legacyconnector.v1_7_10.net.minecraft.server.management;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_7_10.net.minecraft.server.MinecraftServer;
import legacyconnector.v1_7_10.net.minecraft.util.IChatComponent;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;

public class ServerConfigurationManager {
    private final MinecraftServer mcc$server;
    /** Phantom: redirected to {@link #mcc$get$playerEntityList}. */
    @Deprecated
    public List playerEntityList;

    public ServerConfigurationManager(MinecraftServer server) {
        this.mcc$server = server;
    }

    /**
     * The modern player list, or null before a server runs: mods read the manager of the stand-in server while they load (Player API lists the
     * server players when a mod registers a player base in init), and 1.7.10 had no players then.
     */
    private net.minecraft.server.players.PlayerList mcc$playerList() {
        var modern = mcc$server.mcc$modern();
        return modern == null ? null : modern.getPlayerList();
    }

    /** The players online; none before a server runs. */
    private List<net.minecraft.server.level.ServerPlayer> mcc$players() {
        var list = mcc$playerList();
        return list == null ? List.of() : list.getPlayers();
    }

    /** The names of the operators (the ops list). */
    public String[] getOppedPlayerNames() {
        var list = mcc$playerList();
        return list == null ? new String[0] : list.getOpNames();
    }

    /** Whether the name is an operator. */
    public boolean func_152596_g(com.mojang.authlib.GameProfile profile) {
        var list = mcc$playerList();
        return list != null && list.isOp(profile);
    }

    public static List mcc$get$playerEntityList(ServerConfigurationManager m) {
        List<EntityPlayerMP> out = new ArrayList<>();
        for (var p : m.mcc$players()) out.add((EntityPlayerMP) EntityBridge.wrap(p));
        return out;
    }

    /** 1.2.5 {@code PlayerManager.sendPacket(name, packet)} (Feather name): sends the packet to the player of that name; false when nobody of that name is online. */
    public boolean mcc125$sendPacket(String name, legacyconnector.v1_7_10.net.minecraft.network.Packet packet) {
        EntityPlayerMP player = getPlayerByUsername(name);
        if (player == null) return false;
        legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayerMP.mcc$get$playerNetServerHandler(player).sendPacket(packet);
        return true;
    }

    /** Minecraft 1.7.2 name of {@link #getPlayerByUsername} (1.7.6 renamed it when player identity moved to UUIDs). */
    public EntityPlayerMP getPlayerForUsername(String name) {
        return getPlayerByUsername(name);
    }

    /** Minecraft 1.7.2: whether the player of that name is an operator (1.7.6 asks with the {@code GameProfile}, {@link #func_152596_g}). */
    public boolean isPlayerOpped(String name) {
        if (name == null) return false;
        for (String op : getOppedPlayerNames()) if (op.equalsIgnoreCase(name)) return true;
        return false;
    }

    public EntityPlayerMP getPlayerByUsername(String name) {
        var list = mcc$playerList();
        var p = list == null ? null : list.getPlayerByName(name);
        return p == null ? null : (EntityPlayerMP) EntityBridge.wrap(p);
    }

    public void sendChatMsg(IChatComponent message) {
        var list = mcc$playerList();
        if (list != null) list.broadcastSystemMessage(message.mcc$toModern(), false);
    }

    public void sendChatMsgImpl(IChatComponent message, boolean system) {
        sendChatMsg(message);
    }

    /**
     * Moves a player to another dimension and lets the teleporter place them there. Coordinates are kept (1.7.10 scaled
     * them by the dimensions' move factors for the nether; mod dimensions do not).
     */
    public void transferPlayerToDimension(EntityPlayerMP player, int dimension) {
        var world = mcc$server.worldServerForDimension(dimension);
        transferPlayerToDimension(player, dimension, world == null ? null : new legacyconnector.v1_7_10.net.minecraft.world.Teleporter(world));
    }

    public void transferPlayerToDimension(EntityPlayerMP player, int dimension, legacyconnector.v1_7_10.net.minecraft.world.Teleporter teleporter) {
        var target = dev.modding.legacyconnector.v1_7_10.bridge.DimensionBridge.level(mcc$server.mcc$modern(), dimension);
        if (target == null) return;
        var sp = player.mcc$serverPlayer();
        if (mcc$afterJoining(sp, () -> transferPlayerToDimension(player, dimension, teleporter))) return;
        var from = sp.serverLevel();
        double x = sp.getX(), z = sp.getZ();
        // 1.7.10 had no positions below 0, and teleporters search a mod dimension's column for ground without a lower bound
        double y = target.dimension().location().getNamespace().equals("minecraft") ? sp.getY() : Math.max(sp.getY(), 1.0);
        float yaw = sp.getYRot();
        // FML posted PlayerChangedDimensionEvent at the end of the transfer, after the teleporter placed the player: handlers that send
        // the player elsewhere (back out of a dimension) must not be undone by the placement that follows
        java.util.List<Runnable> held = new java.util.ArrayList<>();
        var outer = MCC_HELD_EVENTS.get();
        try {
            dev.modding.legacyconnector.core.LegacyTravel.go(target, net.minecraft.server.level.ServerPlayer::serverLevel, () -> {
                MCC_HELD_EVENTS.set(held);
                try {
                    return dev.modding.legacyconnector.core.LegacyTravel.move(sp, target, x, y, z);
                } finally {
                    MCC_HELD_EVENTS.set(outer);
                }
            }, teleporter == null ? null : there -> mcc$placeAndSync(teleporter, player, there, from, x, y, z, yaw),
                    legacyconnector.v1_7_10.net.minecraft.server.management.ServerConfigurationManager::mcc$syncPosition);
        } finally {
            for (Runnable r : held) r.run();
        }
    }

    /** Set while a legacy transfer runs: the dimension change events wait there until the player was placed. */
    public static final ThreadLocal<java.util.List<Runnable>> MCC_HELD_EVENTS = new ThreadLocal<>();

    /** The player whose join event is being handled: it is not in the world's lists yet. */
    public static final ThreadLocal<net.minecraft.server.level.ServerPlayer> MCC_JOINING = new ThreadLocal<>();

    /**
     * Puts {@code transfer} off until the player has joined the world, when a handler of the join event asks for it (Witchery sends players
     * who are not spirit walking back out of its dream world). Done at once, the join that goes on after the event left the player in the
     * lists of both worlds: the client got the chunks of the other one and the server crashed on leaving. Dropped if the player has moved on
     * by then (handlers often ask again when the dimension change is over). False when the player is not joining.
     */
    public static boolean mcc$afterJoining(net.minecraft.server.level.ServerPlayer sp, Runnable transfer) {
        if (MCC_JOINING.get() != sp) return false;
        var level = sp.serverLevel();
        var server = level.getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            if (!sp.isRemoved() && sp.serverLevel() == level) transfer.run();
        }));
        return true;
    }

    private static void mcc$placeAndSync(legacyconnector.v1_7_10.net.minecraft.world.Teleporter teleporter, EntityPlayerMP player,
            net.minecraft.server.level.ServerPlayer sp, net.minecraft.server.level.ServerLevel from, double x, double y, double z, float yaw) {
        if (legacyconnector.v1_7_10.net.minecraft.world.World.mcc$wrap(sp.serverLevel()) instanceof legacyconnector.v1_7_10.net.minecraft.world.WorldServer ws) ws.mcc$rememberTeleporter(teleporter);
        // the transfer called setWorld only after placeInPortal: during it the player's worldObj was still the world they left. A copied
        // teleporter raises the player until nothing in worldObj collides with them, which never ends inside the destination's rock (#388)
        var before = player.mcc$worldOverride;
        player.mcc$worldOverride = from;
        try {
            mcc$place(teleporter, player, x, y, z, yaw);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Dimensions").error("The teleporter {} failed", teleporter.getClass().getName(), e);
        } finally {
            player.mcc$worldOverride = before;
        }
    }

    /** Runs the teleporter with block reads loading the chunks they touch (1.7.10 generated them on demand: portal searches scan 128 blocks). */
    private static void mcc$place(legacyconnector.v1_7_10.net.minecraft.world.Teleporter teleporter,
            legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, double x, double y, double z, float yaw) {
        legacyconnector.v1_7_10.net.minecraft.world.World.mcc$loadingReads(() -> teleporter.placeInPortal(entity, x, y, z, yaw));
    }

    /**
     * Sends the place the teleporter chose to the client, as 1.7.10's transfer ended with {@code setPlayerLocation}: the
     * teleporter only moves the player on the server, and the client's next movement put them back (Extra Utilities'
     * Deep Dark room was built, the player stayed in the rock).
     */
    private static void mcc$syncPosition(net.minecraft.server.level.ServerPlayer sp) {
        if (sp.connection != null) sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot());
    }

    public void transferEntityToWorld(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int fromDimension,
            legacyconnector.v1_7_10.net.minecraft.world.WorldServer from, legacyconnector.v1_7_10.net.minecraft.world.WorldServer to) {
        entity.travelToDimension(legacyconnector.v1_7_10.net.minecraft.world.World.mcc$get$provider(to).dimensionId);
    }

    public int getMaxPlayers() {
        return mcc$server.getMaxPlayers();
    }

    /** The statistics file of a player (a server player's own; any other gets a fresh one). */
    public legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile getPlayerStatsFile(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (player instanceof EntityPlayerMP mp) return mp.getStatFile();
        return new legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile(player == null ? null : player.mcc$player().getUUID());
    }

    /** Minecraft 1.7.2 (and 1.6.4): the names of the operators, in lower case. */
    public java.util.Set getOps() {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (String op : getOppedPlayerNames()) names.add(op.toLowerCase(java.util.Locale.ROOT));
        return names;
    }

    /** Minecraft 1.7.2's statistics file by player name (1.7.6 asks with the player). */
    public legacyconnector.v1_7_10.net.minecraft.stats.StatisticsFile func_148538_i(String name) {
        return getPlayerStatsFile(getPlayerByUsername(name));
    }

    public int getCurrentPlayerCount() {
        return mcc$server.getCurrentPlayerCount();
    }

    public String[] getAllUsernames() {
        return mcc$server.getAllUsernames();
    }

    public boolean canSendCommands(com.mojang.authlib.GameProfile profile) {
        var list = mcc$playerList();
        return list != null && list.isOp(profile);
    }

    public void syncPlayerInventory(EntityPlayerMP player) {
        player.mcc$serverPlayer().inventoryMenu.sendAllDataToRemote();
    }

    public void updateTimeAndWeatherForPlayer(EntityPlayerMP player, legacyconnector.v1_7_10.net.minecraft.world.WorldServer world) {
    }

    public void func_72375_a(EntityPlayerMP player, legacyconnector.v1_7_10.net.minecraft.world.WorldServer world) {
    }

    public MinecraftServer getServerInstance() {
        return mcc$server;
    }

    public void sendPacketToAllPlayers(legacyconnector.v1_7_10.net.minecraft.network.Packet packet) {
        if (packet instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.network.internal.FMLProxyPacket fml) {
            dev.modding.legacyconnector.v1_7_10.bridge.FmlChannelBridge.send(fml,
                    legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLOutboundHandler.OutboundTarget.ALL, null);
        } else if (packet != null) {
            for (var p : mcc$players()) mcc$send(p, packet);
        }
    }

    public void sendPacketToAllPlayersInDimension(legacyconnector.v1_7_10.net.minecraft.network.Packet packet, int dimension) {
        if (packet instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.network.internal.FMLProxyPacket fml) {
            dev.modding.legacyconnector.v1_7_10.bridge.FmlChannelBridge.send(fml,
                    legacyconnector.v1_7_10.cpw.mods.fml.common.network.FMLOutboundHandler.OutboundTarget.DIMENSION, dimension);
        } else if (packet != null) {
            var level = dev.modding.legacyconnector.v1_7_10.bridge.DimensionBridge.loaded(mcc$server.mcc$modern(), dimension);
            for (var p : mcc$players()) if (p.serverLevel() == level) mcc$send(p, packet);
        }
    }

    /** Sends a legacy packet to one player the way their connection would (tile entity data, FML channels, vanilla packets). */
    private static void mcc$send(net.minecraft.server.level.ServerPlayer player, legacyconnector.v1_7_10.net.minecraft.network.Packet packet) {
        if (player.connection == null) return;
        new legacyconnector.v1_7_10.net.minecraft.network.NetHandlerPlayServer((EntityPlayerMP) EntityBridge.wrap(player)).sendPacket(packet);
    }

    /** Sends the packet to every player in the dimension within {@code radius} blocks of the position. */
    public void sendToAllNear(double x, double y, double z, double radius, int dimension, legacyconnector.v1_7_10.net.minecraft.network.Packet packet) {
        sendToAllNearExcept(null, x, y, z, radius, dimension, packet);
    }

    /** As {@link #sendToAllNear}, skipping {@code except} (the player who caused the effect and shows it already). */
    public void sendToAllNearExcept(legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer except, double x, double y, double z,
            double radius, int dimension, legacyconnector.v1_7_10.net.minecraft.network.Packet packet) {
        var level = dev.modding.legacyconnector.v1_7_10.bridge.DimensionBridge.loaded(mcc$server.mcc$modern(), dimension);
        if (level == null || packet == null) return;
        var skip = except == null ? null : except.mcc$player();
        for (var p : mcc$players()) {
            if (p == skip || p.serverLevel() != level) continue;
            double dx = x - p.getX(), dy = y - p.getY(), dz = z - p.getZ();
            if (dx * dx + dy * dy + dz * dz < radius * radius) mcc$send(p, packet);
        }
    }

    /**
     * Moves an entity to another world and lets the teleporter place it (Forge's variant: mods pass their own
     * teleporter). Coordinates are kept, as in {@link #transferPlayerToDimension}; an entity other than a player is
     * re-created in the target world, so the teleporter places the new one.
     */
    public void transferEntityToWorld(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int fromDimension,
            legacyconnector.v1_7_10.net.minecraft.world.WorldServer from, legacyconnector.v1_7_10.net.minecraft.world.WorldServer to,
            legacyconnector.v1_7_10.net.minecraft.world.Teleporter teleporter) {
        if (entity == null || to == null || !(to.mcc$fullLevel() instanceof net.minecraft.server.level.ServerLevel target)) return;
        var m = entity.mcc$entity;
        if (m == null) return;
        double x = m.getX(), y = m.getY(), z = m.getZ();
        float yaw = m.getYRot();
        legacyconnector.v1_7_10.net.minecraft.entity.Entity moved = entity;
        if (m instanceof net.minecraft.server.level.ServerPlayer sp) {
            sp.teleportTo(target, x, y, z, yaw, sp.getXRot());
        } else if (m.level() != target) {
            var copy = m.changeDimension(target, new net.minecraftforge.common.util.ITeleporter() {});
            if (copy == null) return;
            moved = EntityBridge.wrap(copy);
        }
        if (teleporter == null || moved == null) return;
        try {
            mcc$place(teleporter, moved, x, y, z, yaw);
        } catch (RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Dimensions").error("The teleporter {} failed", teleporter.getClass().getName(), e);
        }
        if (moved.mcc$entity instanceof net.minecraft.server.level.ServerPlayer sp) mcc$syncPosition(sp);
    }

    // ------------------------------------------------------------------ user lists

    private UserListOps mcc$ops;
    private UserListBans mcc$bans;
    private UserListWhitelist mcc$whitelist;

    /** The operators (a view of the server's ops list). */
    public UserListOps getOppedPlayers() {
        if (mcc$ops == null) mcc$ops = new UserListOps(mcc$server.mcc$modern().getPlayerList().getOps());
        return mcc$ops;
    }

    /** The banned players (a view of the server's ban list). */
    public UserListBans getBannedPlayers() {
        if (mcc$bans == null) mcc$bans = new UserListBans(mcc$server.mcc$modern().getPlayerList().getBans());
        return mcc$bans;
    }

    /** The whitelisted players (a view of the server's whitelist). */
    public UserListWhitelist getWhitelistedPlayers() {
        if (mcc$whitelist == null) mcc$whitelist = new UserListWhitelist(mcc$server.mcc$modern().getPlayerList().getWhiteList());
        return mcc$whitelist;
    }

    public String[] getWhitelistedPlayerNames() {
        return mcc$server.mcc$modern().getPlayerList().getWhiteListNames();
    }

    public void addWhitelistedPlayer(com.mojang.authlib.GameProfile profile) {
        mcc$server.mcc$modern().getPlayerList().getWhiteList().add(new net.minecraft.server.players.UserWhiteListEntry(profile));
    }

    public void removePlayerFromWhitelist(com.mojang.authlib.GameProfile profile) {
        mcc$server.mcc$modern().getPlayerList().getWhiteList().remove(profile);
    }

    /** Makes the player an operator at the server's op permission level (an online player gets their new commands). */
    public void addOp(com.mojang.authlib.GameProfile profile) {
        mcc$server.mcc$modern().getPlayerList().op(profile);
    }

    public void removeOp(com.mojang.authlib.GameProfile profile) {
        mcc$server.mcc$modern().getPlayerList().deop(profile);
    }

    /** Reads the whitelist file again. */
    public void loadWhiteList() {
        mcc$server.mcc$modern().getPlayerList().reloadWhiteList();
    }

    public void setWhiteListEnabled(boolean enabled) {
        mcc$server.mcc$modern().getPlayerList().setUsingWhiteList(enabled);
    }

    /** Writes every online player's data file. */
    public void saveAllPlayerData() {
        mcc$server.mcc$modern().getPlayerList().saveAll();
    }

    /** The online players connected from that IP address. */
    public List getPlayerList(String ip) {
        List<EntityPlayerMP> out = new ArrayList<>();
        var list = mcc$playerList();
        if (list != null) for (var p : list.getPlayersWithAddress(ip)) out.add((EntityPlayerMP) EntityBridge.wrap(p));
        return out;
    }

    /** The names (uuid file names) of the players with saved data. */
    public String[] getAvailablePlayerDat() {
        java.io.File[] files = mcc$server.mcc$modern().getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).toFile().listFiles();
        List<String> names = new ArrayList<>();
        if (files != null) {
            for (java.io.File f : files) {
                String n = f.getName();
                if (n.endsWith(".dat")) names.add(n.substring(0, n.length() - 4));
            }
        }
        return names.toArray(new String[0]);
    }

    public boolean canJoin(com.mojang.authlib.GameProfile profile) {
        return mcc$server.mcc$modern().getPlayerList().isWhiteListed(profile);
    }

    // ------------------------------------------------------------------ view distance

    /** The view distance in chunks. */
    public int getViewDistance() {
        return mcc$server.mcc$modern().getPlayerList().getViewDistance();
    }

    /** How far (in blocks) entities are tracked: the view distance less one chunk. */
    public int getEntityViewDistance() {
        return getViewDistance() * 16 - 16;
    }

    public void setViewDistance(int distance) {
        mcc$server.mcc$modern().getPlayerList().setViewDistance(distance);
    }

    /**
     * A player entity for a profile, not added to any world (1.7.10 made the one a logging-in player gets; here it serves
     * mods that want an entity for a profile). An online player is returned as is instead of being disconnected for
     * logging in twice, as no second login is taking place.
     */
    public EntityPlayerMP createPlayerForUser(com.mojang.authlib.GameProfile profile) {
        var server = mcc$server.mcc$modern();
        var online = profile.getId() == null ? null : server.getPlayerList().getPlayer(profile.getId());
        if (online != null) return (EntityPlayerMP) EntityBridge.wrap(online);
        var player = new net.minecraft.server.level.ServerPlayer(server, server.overworld(), profile);
        return (EntityPlayerMP) EntityBridge.wrap(player);
    }

    // ------------------------------------------------------------------ player selectors

    /**
     * The players a selector matches (1.7.10 rules): in {@code world} unless null, named {@code name} ("!" negates),
     * on {@code team} ("!" negates), between the ranges from {@code coords}, in {@code gameMode} (-1: any), within the
     * levels and scores; sorted nearest first, reversed for a negative {@code count}, at most |count| (0: all).
     */
    public List findPlayers(legacyconnector.v1_7_10.net.minecraft.util.ChunkCoordinates coords, int minRange, int maxRange, int count, int gameMode,
            int minLevel, int maxLevel, java.util.Map scores, String name, String team, legacyconnector.v1_7_10.net.minecraft.world.World world) {
        var players = mcc$players();
        if (players.isEmpty()) return java.util.Collections.emptyList();
        List<EntityPlayerMP> result = new ArrayList<>();
        boolean reverse = count < 0;
        boolean nameNot = name != null && name.startsWith("!");
        boolean teamNot = team != null && team.startsWith("!");
        int minSq = minRange * minRange;
        int maxSq = maxRange * maxRange;
        count = Math.abs(count);
        if (nameNot) name = name.substring(1);
        if (teamNot) team = team.substring(1);
        var level = world == null ? null : world.mcc$fullLevel();
        for (var p : players) {
            if (level != null && p.level() != level) continue;
            if (name != null && nameNot == name.equalsIgnoreCase(p.getGameProfile().getName())) continue;
            if (team != null) {
                var t = p.getTeam();
                String teamName = t == null ? "" : t.getName();
                if (teamNot == team.equals(teamName)) continue;
            }
            if (coords != null && (minRange > 0 || maxRange > 0)) {
                float d = coords.getDistanceSquared(net.minecraft.util.Mth.floor(p.getX()), net.minecraft.util.Mth.floor(p.getY() + 0.5D),
                        net.minecraft.util.Mth.floor(p.getZ()));
                if (minRange > 0 && d < minSq || maxRange > 0 && d > maxSq) continue;
            }
            if (!mcc$matchesScores(p, scores)) continue;
            if (gameMode != -1 && gameMode != p.gameMode.getGameModeForPlayer().getId()) continue;
            if (minLevel > 0 && p.experienceLevel < minLevel || p.experienceLevel > maxLevel) continue;
            result.add((EntityPlayerMP) EntityBridge.wrap(p));
        }
        if (coords != null) {
            result.sort(java.util.Comparator.comparingDouble(p -> coords.getDistanceSquaredToChunkCoordinates(p.getPlayerCoordinates())));
        }
        if (reverse) java.util.Collections.reverse(result);
        if (count > 0) result = new ArrayList<>(result.subList(0, Math.min(count, result.size())));
        return result;
    }

    /** {@code score_<objective>} (at most) and {@code score_<objective>_min} (at least) of a selector. */
    private static boolean mcc$matchesScores(net.minecraft.server.level.ServerPlayer player, java.util.Map scores) {
        if (scores == null || scores.isEmpty()) return true;
        var scoreboard = player.getScoreboard();
        for (Object o : scores.entrySet()) {
            var e = (java.util.Map.Entry<?, ?>) o;
            String key = String.valueOf(e.getKey());
            boolean min = false;
            if (key.endsWith("_min") && key.length() > 4) {
                min = true;
                key = key.substring(0, key.length() - 4);
            }
            var objective = scoreboard.getObjective(key);
            if (objective == null) return false;
            int score = scoreboard.hasPlayerScore(player.getScoreboardName(), objective)
                    ? scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective).getScore() : 0;
            int value = ((Number) e.getValue()).intValue();
            if (score < value && min) return false;
            if (score > value && !min) return false;
        }
        return true;
    }

    /**
     * Respawns a dead player (1.7.10 {@code respawnPlayer(player, dimension, conqueredEnd)}) and returns the new player entity. The
     * host decides where: the player's bed or respawn anchor, else the world spawn; the dimension argument is not honoured.
     */
    public EntityPlayerMP respawnPlayer(EntityPlayerMP player, int dimension, boolean conqueredEnd) {
        var modern = mcc$server.mcc$modern().getPlayerList().respawn(player.mcc$serverPlayer(), conqueredEnd);
        return (EntityPlayerMP) EntityBridge.wrap(modern);
    }

    /**
     * The saved data of the player ({@code <uuid>.dat} of the world's player data folder), which is also loaded into the entity as
     * 1.7.10's login did; null when the player was never saved.
     */
    public legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound readPlayerDataFromFile(EntityPlayerMP player) {
        var handler = mcc$server.worldServerForDimension(0).getSaveHandler().getSaveHandler();
        return handler == null ? null : handler.readPlayerData(player);
    }

    /** The profiles of the players that are online. */
    public com.mojang.authlib.GameProfile[] getAllProfiles() {
        return mcc$players().stream().map(p -> p.getGameProfile()).toArray(com.mojang.authlib.GameProfile[]::new);
    }

    /** Disconnects every player (the server is shutting down or a mod restarts the world). */
    public void removeAllPlayers() {
        net.minecraft.network.chat.Component reason = net.minecraft.network.chat.Component.translatable("multiplayer.disconnect.server_shutdown");
        for (var p : new ArrayList<>(mcc$players())) p.connection.disconnect(reason);
    }

    /** Sends the player the chunks around their position again (after a teleport the mod did itself). */
    public void updatePlayerPertinentChunks(EntityPlayerMP player) {
        var sp = player.mcc$serverPlayer();
        sp.serverLevel().getChunkSource().move(sp);
    }
}
