package com.chillpavz.dynamicnutrition.effect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The extra attributes a nutrient effect gives, from one config list per effect. Plain Java, so it is
 * the same on every band and is tested without the game.
 *
 * <p>One entry per line: {@code <attribute id> <amount at 100%> <add|multiply_base|multiply_total> [@group]},
 * for example {@code ranged_weapon:haste 10 add @draw}. The effect's own strength slider scales every
 * entry, so 0 still switches the whole effect off.
 *
 * <h2>Groups</h2>
 * Entries of one effect that end in the same {@code @group} share ONE total: when n of their attributes
 * exist in the game, each applies its share of that one total (see {@link #shares}). So three mods that each boost the same arrow add
 * up to the same bonus as one of them alone, however many a pack installs. Entries without a
 * group stack in full. Groups are per effect: Strength's {@code @ranged} and Weakness's are counted
 * separately.
 *
 * <p>A bad line is skipped and reported, never fatal: the rest of the list still applies.
 */
public final class ExtraAttributes {

    /** The three vanilla modifier operations, under the names the config uses. */
    public enum Op {
        ADD, MULTIPLY_BASE, MULTIPLY_TOTAL;

        static Op parse(String word) {
            switch (word.toLowerCase(Locale.ROOT)) {
                case "add":
                case "add_value":
                    return ADD;
                case "multiply_base":
                case "add_multiplied_base":
                    return MULTIPLY_BASE;
                case "multiply_total":
                case "add_multiplied_total":
                    return MULTIPLY_TOTAL;
                default:
                    return null;
            }
        }
    }

    /** One parsed line. {@code group} is null when the line has none. */
    public record Entry(String attribute, double amount, Op op, String group) {
    }

    /** A list, parsed: the good entries in order, and one message per line that was skipped or odd. */
    public record Parsed(List<Entry> entries, List<String> problems) {
    }

    private ExtraAttributes() {
    }

    /**
     * Parse one effect's list.
     *
     * @param debuff true for a debuff (Weakness, Slowness, ...): a positive amount there is reported,
     *               because it turns a deficiency into a bonus. It is still applied, as written.
     */
    public static Parsed parse(List<String> lines, boolean debuff) {
        List<Entry> entries = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        if (lines == null) {
            return new Parsed(entries, problems);
        }
        for (String raw : lines) {
            String line = raw == null ? "" : raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\\s+");
            if (parts.length < 3 || parts.length > 4) {
                problems.add("'" + line + "': expected <attribute id> <amount> <add|multiply_base|multiply_total> [@group]");
                continue;
            }
            String id = parts[0].toLowerCase(Locale.ROOT);
            if (!validId(id)) {
                problems.add("'" + line + "': '" + parts[0] + "' is not an attribute id");
                continue;
            }
            double amount;
            try {
                amount = Double.parseDouble(parts[1]);
            } catch (NumberFormatException e) {
                problems.add("'" + line + "': '" + parts[1] + "' is not a number");
                continue;
            }
            if (Double.isNaN(amount) || Double.isInfinite(amount)) {
                problems.add("'" + line + "': '" + parts[1] + "' is not a number");
                continue;
            }
            Op op = Op.parse(parts[2]);
            if (op == null) {
                problems.add("'" + line + "': '" + parts[2] + "' is not add, multiply_base or multiply_total");
                continue;
            }
            String group = null;
            if (parts.length == 4) {
                if (!parts[3].startsWith("@") || parts[3].length() < 2) {
                    problems.add("'" + line + "': '" + parts[3] + "' is not a group; groups start with @");
                    continue;
                }
                group = parts[3].substring(1).toLowerCase(Locale.ROOT);
            }
            if (amount == 0.0) {
                continue;
            }
            if (debuff && amount > 0) {
                problems.add("'" + line + "': a positive amount on a debuff makes the deficiency a bonus");
            } else if (!debuff && amount < 0) {
                problems.add("'" + line + "': a negative amount on a buff makes a good diet a penalty");
            }
            entries.add(new Entry(id, amount, op, group));
        }
        return new Parsed(entries, problems);
    }

    /**
     * The amount each entry applies at this strength, given which attributes exist: 0 for an absent
     * attribute, the full {@code amount * fraction} for an entry without a group, and for a member of a
     * group with n present members its share of ONE total. Multiplying members (multiply_base,
     * multiply_total) multiply on the same hit, so each takes the n-th root of the total and together
     * they give exactly {@code amount * fraction}; an {@code add} member takes {@code 1/n} of it. Same
     * order as {@code entries}.
     */
    public static double[] shares(List<Entry> entries, Predicate<String> present, double fraction) {
        Map<String, Integer> counts = new HashMap<>();
        boolean[] here = new boolean[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            here[i] = present.test(entry.attribute());
            if (here[i] && entry.group() != null) {
                counts.merge(entry.group(), 1, Integer::sum);
            }
        }
        double[] out = new double[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (!here[i] || fraction <= 0) {
                continue;
            }
            double total = entry.amount() * fraction;
            int n = entry.group() == null ? 1 : counts.get(entry.group());
            out[i] = n == 1 ? total : share(total, n, entry.op());
        }
        return out;
    }

    /** One of n members' part of a group total. */
    static double share(double total, int n, Op op) {
        if (op == Op.ADD) {
            return total / n;
        }
        // (1 + s)^n = 1 + total. A total at or below -100% cannot be split this way; keep it whole on one.
        return total <= -1.0 ? total / n : Math.pow(1.0 + total, 1.0 / n) - 1.0;
    }

    /** {@code namespace:path} or {@code path}, in the characters an identifier allows. */
    static boolean validId(String id) {
        int colon = id.indexOf(':');
        if (colon != id.lastIndexOf(':') || colon == 0 || colon == id.length() - 1 || id.isEmpty()) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean path = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.';
            if (!path && c != ':' && !(c == '/' && i > colon)) {
                return false;
            }
        }
        return true;
    }
}
