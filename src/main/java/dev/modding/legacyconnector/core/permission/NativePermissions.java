package dev.modding.legacyconnector.core.permission;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.server.permission.PermissionAPI;
import net.minecraftforge.server.permission.events.PermissionGatherEvent;
import net.minecraftforge.server.permission.nodes.PermissionNode;
import net.minecraftforge.server.permission.nodes.PermissionTypes;
import dev.modding.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Legacy commands and 1.12.2 permission nodes as NeoForge {@link PermissionNode}s, so a permission mod (LuckPerms, FTB Ranks) can grant or
 * deny them. The node's default resolver is the legacy answer (the command's own permission check, a node's {@code DefaultPermissionLevel}),
 * so without a permission mod the NeoForge default handler gives exactly what the legacy check gave.
 *
 * <p>Timing: NeoForge gathers nodes in {@code ServerLifecycleHooks.handleServerStarting}, <em>before</em> the {@code ServerStartingEvent} that
 * runs the legacy mods' {@code serverStarting} handlers, where most legacy commands are registered. A node can only be added in the gather
 * event, so a command registered later has none in that run: its check stays the legacy one, and the command is written to
 * {@code .legacyconnector/permission-nodes.txt}; the next start gathers it as a node. Nodes of 1.12.2 {@code PermissionAPI.registerNode}
 * (mod init) and of commands registered in mod init are there from the first start.
 */
public final class NativePermissions {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Permissions");
    private static final Map<String, String> DESCRIPTIONS = new ConcurrentHashMap<>();
    /** The legacy answer of each declared node (replaced when the command registers again). */
    private static final Map<String, Predicate<ServerPlayer>> LEGACY = new ConcurrentHashMap<>();
    private static final Set<String> LEARNED = ConcurrentHashMap.newKeySet();
    private static volatile Map<String, PermissionNode<Boolean>> nodes = Map.of();
    private static volatile boolean gathered;
    private static boolean listening;

    private NativePermissions() {}

    public static boolean enabled() {
        return LegacyConfig.nativePermissions();
    }

    /** Listens for the node gathering of NeoForge (call once, from the mod constructor). */
    public static synchronized void listen() {
        if (listening || !enabled()) return;
        listening = true;
        MinecraftForge.EVENT_BUS.addListener(NativePermissions::gather);
        if (dev.modding.legacyconnector.core.flags.Flags.PERMISSION_SELF_TEST.on()) {
            declare("legacyconnector.selftest.level2", "self test", p -> p.hasPermissions(2));
            declare("legacyconnector.selftest.level0", "self test", p -> true);
            MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.server.ServerStartedEvent e) -> selfTest(e.getServer()));
        }
    }

    /** {@code -Dlegacyconnector.permissionSelfTest=1}: with the default handler a node answers what its legacy check answers, for an operator and for a player. */
    private static void selfTest(net.minecraft.server.MinecraftServer server) {
        boolean ok = true;
        try {
            var level = server.overworld();
            var opProfile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("lc-op".getBytes(StandardCharsets.UTF_8)), "lcop");
            var userProfile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("lc-user".getBytes(StandardCharsets.UTF_8)), "lcuser");
            server.getPlayerList().op(opProfile);
            var op = new ServerPlayer(server, level, opProfile);
            var user = new ServerPlayer(server, level, userProfile);
            Object[][] cases = {
                    {"op level2", op, "legacyconnector.selftest.level2", true}, {"user level2", user, "legacyconnector.selftest.level2", false},
                    {"op level0", op, "legacyconnector.selftest.level0", true}, {"user level0", user, "legacyconnector.selftest.level0", true}};
            for (Object[] c : cases) {
                Boolean got = query((ServerPlayer) c[1], (String) c[2]);
                boolean pass = got != null && got.equals(c[3]);
                ok &= pass;
                LOG.info("Permission self test {}: {} (expected {}) {}", c[0], got, c[3], pass ? "ok" : "FAILED");
            }
            LOG.info("Permission self test: handler {} has {} node(s); legacy console and command-block sources are not players and keep the legacy check",
                    PermissionAPI.getActivePermissionHandler(), PermissionAPI.getRegisteredNodes().size());
        } catch (RuntimeException | LinkageError e) {
            ok = false;
            LOG.error("Permission self test failed", e);
        }
        LOG.info("Permission self test {}", ok ? "PASSED" : "FAILED");
    }

    /** {@code modId + "." + path}, each part reduced to what a permission mod accepts. */
    public static String nodeName(String modId, String path) {
        return clean(modId) + "." + clean(path);
    }

    static String clean(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) b.append(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '.' || c == '-' ? c : '_');
        return b.toString();
    }

    /** The node name of a 1.12.2 permission node string ({@code ftbutilities.claims.modify} is mod {@code ftbutilities}). */
    public static String legacyNodeName(String node) {
        int dot = node.indexOf('.');
        return dot > 0 ? nodeName(node.substring(0, dot), node.substring(dot + 1)) : nodeName("legacyconnector", node);
    }

    /**
     * Declares a node. {@code legacy} is what the legacy side answers for a player (the default of the node).
     *
     * @return the node name
     */
    public static String declare(String nodeName, String description, Predicate<ServerPlayer> legacy) {
        if (!enabled()) return nodeName;
        LEGACY.put(nodeName, legacy);
        if (description != null && !description.isEmpty()) DESCRIPTIONS.put(nodeName, description);
        if (gathered && !nodes.containsKey(nodeName) && LEARNED.add(nodeName)) {
            LOG.info("Permission node {} is declared after NeoForge gathered the nodes: it is a native node from the next start", nodeName);
            learn(nodeName);
        }
        return nodeName;
    }

    /** The node's answer for a real player, or null when the node is not a native one (use the legacy check). */
    public static Boolean query(ServerPlayer player, String nodeName) {
        if (!gathered || player == null || player instanceof net.minecraftforge.common.util.FakePlayer) return null;
        PermissionNode<Boolean> node = nodes.get(nodeName);
        if (node == null) return null;
        try {
            return PermissionAPI.getPermission(player, node);
        } catch (RuntimeException | LinkageError e) {
            if (FAILED.add(nodeName)) LOG.warn("The permission handler failed for {}; using the legacy check", nodeName, e);
            return null;
        }
    }

    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    public static boolean isNative(String nodeName) {
        return nodes.containsKey(nodeName);
    }

    public static int nativeCount() {
        return nodes.size();
    }

    private static void gather(PermissionGatherEvent.Nodes event) {
        Set<String> names = new LinkedHashSet<>(DESCRIPTIONS.keySet());
        names.addAll(LEGACY.keySet());
        for (String learned : readLearned()) names.add(learned);
        Map<String, PermissionNode<Boolean>> built = new java.util.LinkedHashMap<>();
        for (String name : names) {
            int dot = name.indexOf('.');
            if (dot <= 0) continue;
            PermissionNode<Boolean> node = new PermissionNode<>(name.substring(0, dot), name.substring(dot + 1), PermissionTypes.BOOLEAN,
                    (player, uuid, context) -> {
                        Predicate<ServerPlayer> legacy = LEGACY.get(name);
                        return player != null && legacy != null && legacy.test(player);
                    });
            node.setInformation(Component.literal(name), Component.literal(DESCRIPTIONS.getOrDefault(name, "A legacy mod's permission")));
            built.put(name, node);
        }
        event.addNodes(List.copyOf(built.values()));
        nodes = Map.copyOf(built);
        gathered = true;
        LOG.info("Registered {} legacy permission node(s) with NeoForge's permission API", built.size());
    }

    private static Path learnedFile() {
        return FMLPaths.GAMEDIR.get().resolve(".legacyconnector").resolve("permission-nodes.txt");
    }

    private static Set<String> readLearned() {
        Set<String> out = new LinkedHashSet<>();
        try {
            Path f = learnedFile();
            if (Files.isRegularFile(f)) for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) if (!line.isBlank() && line.indexOf('.') > 0) out.add(line.trim());
        } catch (IOException | RuntimeException e) {
            LOG.debug("Cannot read the learned permission nodes", e);
        }
        return out;
    }

    private static synchronized void learn(String nodeName) {
        try {
            Path f = learnedFile();
            Files.createDirectories(f.getParent());
            Set<String> all = readLearned();
            if (all.add(nodeName)) Files.write(f, all, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            LOG.debug("Cannot write the learned permission nodes", e);
        }
    }
}
