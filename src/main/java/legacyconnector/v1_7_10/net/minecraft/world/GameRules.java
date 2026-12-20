package legacyconnector.v1_7_10.net.minecraft.world;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.GameRules.BooleanValue;
import net.minecraft.world.level.GameRules.IntegerValue;
import net.minecraft.world.level.GameRules.Key;
import net.minecraft.world.level.Level;

/**
 * 1.7.10 game rules: string-keyed values. Rules vanilla still has ({@code doDaylightCycle}, {@code keepInventory},
 * ...) read and write the level's real rules; rules mods create ({@code addGameRule}) live in one table per server, shared by
 * every dimension as 1.7.10's were (secondary dimensions read the overworld's rules), and not saved with the world.
 * <p>
 * The modern {@code /gamerule} only knows registered rules, so a player cannot reach a mod's own rule. A mod's rule named after a
 * vanilla one ({@code <prefix>_doWeatherCycle}, {@code <prefix>doMobSpawning}: mods copied rules 1.7.10 lacked) therefore also answers
 * false while that vanilla rule is off: {@code /gamerule doWeatherCycle false} stops a mod's own weather cycle too.
 */
public class GameRules {
    private static final Map<String, Key<BooleanValue>> BOOLEANS = new ConcurrentHashMap<>();
    private static final Map<String, Key<IntegerValue>> INTEGERS = new ConcurrentHashMap<>();
    private static final Map<Level, GameRules> BY_LEVEL = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    static {
        net.minecraft.world.level.GameRules.visitGameRuleTypes(new net.minecraft.world.level.GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(Key<BooleanValue> key, net.minecraft.world.level.GameRules.Type<BooleanValue> type) {
                BOOLEANS.put(key.getId(), key);
            }

            @Override
            public void visitInteger(Key<IntegerValue> key, net.minecraft.world.level.GameRules.Type<IntegerValue> type) {
                INTEGERS.put(key.getId(), key);
            }
        });
    }

    /** Mods' own rules per server; one table for every dimension of it. */
    private static final Map<Object, Map<String, String>> CUSTOM_BY_SERVER = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private final Level level;
    private final Map<String, String> custom;

    public GameRules() {
        this(null);
    }

    private GameRules(Level level) {
        this.level = level;
        Object server = level == null ? null : level.getServer();
        this.custom = server == null ? java.util.Collections.synchronizedMap(new TreeMap<>())
                : CUSTOM_BY_SERVER.computeIfAbsent(server, s -> java.util.Collections.synchronizedMap(new TreeMap<>()));
        // 1.7.10 coremods added their own rules at the end of the constructor
        dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld.gameRulesCreated(this);
    }

    /** The rules of a level (one instance per level so mod-created rules persist across calls). */
    public static GameRules mcc$of(Level level) {
        if (level == null) return new GameRules(null);
        return dev.modding.legacyconnector.core.LevelReleases.view(BY_LEVEL, level, GameRules::new);
    }

    static {
        dev.modding.legacyconnector.core.LevelReleases.onLevelUnload(level -> {
            if (level instanceof Level l) dev.modding.legacyconnector.core.LevelReleases.release(BY_LEVEL, l);
        });
    }

    public void addGameRule(String name, String value) {
        custom.put(name, value);
    }

    public void setOrCreateGameRule(String name, String value) {
        Key<BooleanValue> b = BOOLEANS.get(name);
        Key<IntegerValue> i = INTEGERS.get(name);
        if (level != null && level.getServer() != null && b != null) {
            level.getGameRules().getRule(b).set(Boolean.parseBoolean(value), level.getServer());
        } else if (level != null && level.getServer() != null && i != null) {
            try {
                level.getGameRules().getRule(i).set(Integer.parseInt(value.trim()), level.getServer());
            } catch (NumberFormatException ignored) {
                // as vanilla: an unparsable value leaves the rule alone
            }
        } else {
            custom.put(name, value);
        }
    }

    public String getGameRuleStringValue(String name) {
        Key<BooleanValue> b = BOOLEANS.get(name);
        Key<IntegerValue> i = INTEGERS.get(name);
        if (level != null && b != null) return Boolean.toString(level.getGameRules().getBoolean(b));
        if (level != null && i != null) return Integer.toString(level.getGameRules().getInt(i));
        String v = custom.get(name);
        return v == null ? "" : v;
    }

    public boolean getGameRuleBooleanValue(String name) {
        Key<BooleanValue> b = BOOLEANS.get(name);
        if (level != null && b != null) return level.getGameRules().getBoolean(b);
        if (!Boolean.parseBoolean(custom.get(name))) return false;
        Key<BooleanValue> vanilla = mcc$namesake(name);
        return level == null || vanilla == null || level.getGameRules().getBoolean(vanilla);
    }

    /** The vanilla boolean rule a mod's rule is named after (its name ends with the vanilla name, case ignored), or null. */
    private static Key<BooleanValue> mcc$namesake(String name) {
        if (name == null) return null;
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        for (var e : BOOLEANS.entrySet()) {
            String id = e.getKey().toLowerCase(java.util.Locale.ROOT);
            if (lower.length() > id.length() && lower.endsWith(id)) return e.getValue();
        }
        return null;
    }

    /** Applies the rules saved as strings in a compound (a mod's own save of the rules, or an old level.dat's {@code GameRules}). */
    public void readGameRulesFromNBT(legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag) {
        if (tag == null) return;
        for (String name : tag.getKeySet()) setOrCreateGameRule(name, tag.getString(name));
    }

    /** Every rule and its value, as the strings 1.7.10 saved them. */
    public legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound writeGameRulesToNBT() {
        legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound tag = new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound();
        for (String name : getRules()) tag.setString(name, getGameRuleStringValue(name));
        return tag;
    }

    public boolean hasRule(String name) {
        return BOOLEANS.containsKey(name) || INTEGERS.containsKey(name) || custom.containsKey(name);
    }

    public String[] getRules() {
        java.util.Set<String> names = new java.util.TreeSet<>(custom.keySet());
        names.addAll(BOOLEANS.keySet());
        names.addAll(INTEGERS.keySet());
        return names.toArray(String[]::new);
    }
}
