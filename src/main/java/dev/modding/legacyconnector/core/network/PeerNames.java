package dev.modding.legacyconnector.core.network;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Names that came in packets (channels, message ids) and are logged once each: a bounded number of them, shortened, without control characters. */
public final class PeerNames {
    /** More distinct unknown names than any real set of mods leaves; later ones are not logged. */
    static final int MAX_NAMES = 128;
    static final int MAX_LENGTH = 80;

    private final Set<String> seen = ConcurrentHashMap.newKeySet();

    /** Whether {@code name} is new and to be logged: true once per name, for the first {@value #MAX_NAMES} names. */
    public boolean first(String name) {
        if (seen.size() >= MAX_NAMES) return false;
        return seen.add(shown(name));
    }

    int size() {
        return seen.size();
    }

    /** The name as it may be kept and logged. */
    public static String shown(String name) {
        if (name == null) return "null";
        int length = Math.min(name.length(), MAX_LENGTH);
        StringBuilder out = new StringBuilder(length + 3);
        for (int i = 0; i < length; i++) {
            char c = name.charAt(i);
            int type = Character.getType(c);
            boolean plain = !Character.isISOControl(c) && c != '\u00a7' && type != Character.FORMAT && type != Character.LINE_SEPARATOR
                    && type != Character.PARAGRAPH_SEPARATOR && type != Character.SURROGATE;
            out.append(plain ? c : '?');
        }
        return length < name.length() ? out.append("...").toString() : out.toString();
    }
}
