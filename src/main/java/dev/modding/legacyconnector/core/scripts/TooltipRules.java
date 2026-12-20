package dev.modding.legacyconnector.core.scripts;

import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.network.chat.Component;

/**
 * How {@link ScriptTooltips} entries change a tooltip, as CraftTweaker did: {@code clearTooltip} empties it (keeping the name line when
 * asked), {@code removeTooltip} drops the lines matching a regular expression, {@code addTooltip} appends a line and
 * {@code addShiftTooltip} appends its line while shift is held (its hint otherwise); {@code addAdvancedTooltip} and
 * {@code addShiftAdvancedTooltip} do the same with the line a script function returns for the stack ({@code text}, {@code info}: function
 * keys; a function that returns null adds nothing). Clears and removals run first, then plain lines, function lines, shift lines and shift
 * function lines, each in script order, as CraftTweaker's tooltip handler did.
 */
public final class TooltipRules {
    private TooltipRules() {}

    /** An entry with its stack test. */
    public record Rule<S>(Predicate<S> stacks, String kind, String text, String info) {}

    public static <S> void apply(List<Rule<S>> rules, S stack, List<Component> lines, boolean shift) {
        apply(rules, stack, lines, shift, (key, s) -> null);
    }

    /** {@code functions}: the line the script function of a key returns for the stack, or null. */
    public static <S> void apply(List<Rule<S>> rules, S stack, List<Component> lines, boolean shift,
                                 java.util.function.BiFunction<String, S, String> functions) {
        for (Rule<S> r : rules) {
            if (!r.kind().equals("clearTooltip") && !r.kind().equals("removeTooltip") || !r.stacks().test(stack)) continue;
            if (r.kind().equals("clearTooltip")) {
                boolean leaveName = "leaveName".equals(r.info());
                if (leaveName && !lines.isEmpty()) lines.subList(1, lines.size()).clear();
                else lines.clear();
            } else if (r.text() != null) {
                Pattern p;
                try {
                    p = Pattern.compile(r.text());
                } catch (PatternSyntaxException e) {
                    p = Pattern.compile(Pattern.quote(r.text()));
                }
                Pattern regex = p;
                // the name line stays: CraftTweaker matched the lines below it
                for (int i = lines.size() - 1; i >= 1; i--) {
                    if (regex.matcher(lines.get(i).getString()).find()) lines.remove(i);
                }
            }
        }
        for (String kind : List.of("addTooltip", "addAdvancedTooltip", "addShiftTooltip", "addShiftAdvancedTooltip")) {
            for (Rule<S> r : rules) {
                if (!r.kind().equals(kind) || !r.stacks().test(stack)) continue;
                String line = switch (kind) {
                    case "addTooltip" -> r.text();
                    case "addAdvancedTooltip" -> r.text() == null ? null : functions.apply(r.text(), stack);
                    case "addShiftTooltip" -> shift ? r.text() : r.info();
                    default -> {
                        String key = shift ? r.text() : r.info();
                        yield key == null ? null : functions.apply(key, stack);
                    }
                };
                if (line != null) lines.add(Component.literal(line));
            }
        }
    }
}
