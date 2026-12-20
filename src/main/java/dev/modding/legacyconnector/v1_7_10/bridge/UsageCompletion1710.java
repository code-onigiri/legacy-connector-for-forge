package dev.modding.legacyconnector.v1_7_10.bridge;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import legacyconnector.v1_7_10.net.minecraft.command.ICommand;
import legacyconnector.v1_7_10.net.minecraft.command.ICommandSender;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Tab completion for legacy commands that offer none ({@code addTabCompletionOptions} returning null or nothing, as many 1.7.10 mods
 * did: Tab did nothing there either). The command's usage lines are read from its own help text: {@code getCommandUsage} and the string
 * constants of its class that contain {@code /<name or alias> }, such as {@code /thaumcraft research <list|player> <all|reset|<research>>}.
 * Each line is a grammar: plain words are literals, {@code <a|b>} offers its plain alternatives, a slot named like a player offers the
 * online players' names, other slots ({@code <amount>}) offer nothing. A typed word must match a line's literal at its position for that
 * line to count.
 */
final class UsageCompletion1710 {
    private static final Map<Class<?>, List<List<List<String>>>> GRAMMARS = new ConcurrentHashMap<>();
    private static final String PLAYER = "\u0000player";
    private static final List<String> SELECTORS = List.of("@p", "@a", "@r", "@s");

    /** Words of prose around a command name ("use /thaum or /tc instead"), never subcommands. */
    private static final Set<String> PROSE = Set.of("or", "and", "to", "instead", "for", "the", "a", "an", "of", "with", "in", "is", "as", "command");

    private UsageCompletion1710() {}

    static List<String> complete(ICommand command, ICommandSender sender, String[] args) {
        List<List<List<String>>> lines = GRAMMARS.computeIfAbsent(command.getClass(), c -> grammars(command, sender));
        Set<String> out = new LinkedHashSet<>();
        int pos = args.length - 1;
        for (List<List<String>> line : lines) {
            if (pos >= line.size()) continue;
            boolean matches = true;
            for (int i = 0; i < pos && matches; i++) {
                List<String> slot = line.get(i);
                if (slot.isEmpty() || slot.contains(PLAYER)) continue; // free slot: anything typed fits
                String typed = args[i];
                matches = slot.stream().anyMatch(s -> s.equalsIgnoreCase(typed));
            }
            if (!matches) continue;
            for (String option : line.get(pos)) {
                if (option.equals(PLAYER)) {
                    out.addAll(playerNames());
                    // a player slot takes a selector too (PlayerSelector reads the legacy and the modern ones)
                    if (args[pos].startsWith("@")) out.addAll(SELECTORS);
                } else {
                    out.add(option);
                }
            }
        }
        return new ArrayList<>(out);
    }

    private static List<String> playerNames() {
        var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? List.of() : List.of(server.getPlayerNames());
    }

    private static List<List<List<String>>> grammars(ICommand command, ICommandSender sender) {
        Set<String> names = new LinkedHashSet<>();
        names.add(command.getCommandName());
        try {
            List<?> aliases = command.getCommandAliases();
            if (aliases != null) for (Object a : aliases) names.add(String.valueOf(a));
        } catch (RuntimeException | LinkageError ignored) {
            // no aliases
        }
        List<String> texts = new ArrayList<>();
        try {
            texts.add(command.getCommandUsage(sender));
        } catch (RuntimeException | LinkageError ignored) {
            // usage needs a player or a translation: the class constants still count
        }
        texts.addAll(constants(command.getClass()));
        Set<List<List<String>>> lines = new LinkedHashSet<>();
        for (String text : texts) {
            if (text == null) continue;
            String plain = text.replaceAll("§.", "");
            for (String name : names) {
                int at = plain.toLowerCase(Locale.ROOT).indexOf("/" + name.toLowerCase(Locale.ROOT) + " ");
                if (at < 0) continue;
                List<List<String>> line = parse(plain.substring(at + name.length() + 2));
                if (!line.isEmpty()) lines.add(line);
            }
        }
        return List.copyOf(lines);
    }

    /** One usage line after the command name: slots of options (empty = free text). Prose after the grammar is cut off. */
    static List<List<String>> parse(String rest) {
        List<List<String>> out = new ArrayList<>();
        List<String> tokens = tokens(rest);
        boolean sawSlot = false;
        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);
            if (t.startsWith("<") || t.startsWith("[")) {
                sawSlot = true;
                out.add(options(t.substring(1, t.length() - 1)));
            } else if (t.matches("[A-Za-z0-9_:.-]+") && !PROSE.contains(t.toLowerCase(Locale.ROOT))) {
                // literals lead the line; a plain word after the slots, or two in a row, starts prose ("help to get help")
                if (sawSlot || (i + 1 < tokens.size() && !tokens.get(i + 1).matches("[<\\[].*"))) {
                    if (!sawSlot && out.isEmpty()) out.add(List.of(t));
                    break;
                }
                out.add(List.of(t));
            } else {
                break;
            }
        }
        return out;
    }

    /** Splits on spaces outside brackets. */
    private static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '<' || c == '[') depth++;
            if (c == '>' || c == ']') depth = Math.max(0, depth - 1);
            if (c == ' ' && depth == 0) {
                if (b.length() > 0) out.add(b.toString());
                b.setLength(0);
            } else {
                b.append(c);
            }
        }
        if (b.length() > 0 && depth == 0) out.add(b.toString());
        return out;
    }

    /** The alternatives of a slot body: plain words are offered, nested or named slots are free, player slots offer players. */
    private static List<String> options(String body) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        StringBuilder b = new StringBuilder();
        List<String> parts = new ArrayList<>();
        for (char c : body.toCharArray()) {
            if (c == '<' || c == '[') depth++;
            if (c == '>' || c == ']') depth--;
            if (c == '|' && depth == 0) {
                parts.add(b.toString().trim());
                b.setLength(0);
            } else {
                b.append(c);
            }
        }
        parts.add(b.toString().trim());
        if (parts.size() == 1) {
            return isPlayer(parts.get(0)) ? List.of(PLAYER) : List.of(); // a single named slot: <amount>, <player>
        }
        for (String p : parts) {
            if (isPlayer(p)) out.add(PLAYER);
            else if (p.matches("[A-Za-z0-9_:.-]+")) out.add(p);
        }
        return out;
    }

    private static boolean isPlayer(String s) {
        String l = s.replaceAll("[<>\\[\\]]", "").toLowerCase(Locale.ROOT);
        return l.equals("player") || l.equals("playername") || l.equals("username") || l.equals("target") || l.equals("name");
    }

    private static List<String> constants(Class<?> type) {
        List<String> out = new ArrayList<>();
        String resource = "/" + type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getResourceAsStream(resource)) {
            if (in == null) return out;
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitLdcInsn(Object value) {
                            if (value instanceof String s && s.indexOf('/') >= 0) out.add(s);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        } catch (java.io.IOException | RuntimeException e) {
            // unreadable class bytes: no grammar from constants
        }
        return out;
    }
}
