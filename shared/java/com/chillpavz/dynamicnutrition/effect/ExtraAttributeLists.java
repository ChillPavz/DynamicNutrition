package com.chillpavz.dynamicnutrition.effect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.chillpavz.dynamicnutrition.Constants;
import com.chillpavz.dynamicnutrition.config.NutritionConfig;

/**
 * The server's parsed extra attribute lists, one per effect, parsed again only when the config
 * changes ({@link NutritionConfig#revision}). Plain Java, the same on every band; the band's
 * {@code NutrientEffects} resolves the ids and applies the modifiers.
 *
 * <p>Each problem line is logged once per parse, never on the tick. So is one summary of the ids
 * written by hand that no installed mod registers; the shipped defaults name mods a pack may simply
 * not have, so those stay quiet.
 *
 * <p><b>Stale slots.</b> A modifier is keyed by its effect and its line number, so when a list
 * shrinks or a line names another attribute, the old modifier would stay on every player online.
 * Every slot a previous parse used and the current one does not is kept here, and the band removes
 * it from each player it ticks. Transient modifiers are never saved, so a player offline at the time
 * needs nothing.
 */
public final class ExtraAttributeLists {

    /** One modifier position: the attribute it sat on and its line number in the list. */
    public record Slot(String attribute, int index) {
    }

    private static int parsedRevision = Integer.MIN_VALUE;
    private static final Map<String, ExtraAttributes.Parsed> PARSED = new HashMap<>();
    private static final Map<String, Set<Slot>> STALE = new HashMap<>();
    private static boolean absentReported;

    private ExtraAttributeLists() {
    }

    /**
     * The parsed list for an effect at the current config revision.
     *
     * @param registered whether an attribute id exists in this game, for the one summary log line
     */
    public static synchronized ExtraAttributes.Parsed get(NutrientEffects.Spec spec,
                                                          Predicate<String> registered) {
        int revision = NutritionConfig.revision;
        if (revision != parsedRevision) {
            reparse();
            parsedRevision = revision;
            absentReported = false;
        }
        if (!absentReported) {
            absentReported = true;
            reportAbsent(registered);
        }
        return PARSED.getOrDefault(spec.id(), new ExtraAttributes.Parsed(List.of(), List.of()));
    }

    /** Slots an earlier parse of this effect used that the current one does not. */
    public static synchronized Set<Slot> stale(NutrientEffects.Spec spec) {
        return Set.copyOf(STALE.getOrDefault(spec.id(), Set.of()));
    }

    /** The slots a parsed list occupies. */
    public static Set<Slot> slots(ExtraAttributes.Parsed parsed) {
        Set<Slot> out = new HashSet<>();
        List<ExtraAttributes.Entry> entries = parsed.entries();
        for (int i = 0; i < entries.size(); i++) {
            out.add(new Slot(entries.get(i).attribute(), i));
        }
        return out;
    }

    private static void reparse() {
        for (NutrientEffects.Spec spec : NutrientEffects.ALL) {
            ExtraAttributes.Parsed previous = PARSED.get(spec.id());
            ExtraAttributes.Parsed parsed = ExtraAttributes.parse(
                    NutritionConfig.effectExtras(spec.id()), !spec.above());
            for (String problem : parsed.problems()) {
                Constants.LOG.warn("Extra attribute for {}: {}", spec.id(), problem);
            }
            Set<Slot> stale = STALE.computeIfAbsent(spec.id(), k -> new HashSet<>());
            if (previous != null) {
                stale.addAll(slots(previous));
            }
            stale.removeAll(slots(parsed));
            PARSED.put(spec.id(), parsed);
        }
    }

    private static void reportAbsent(Predicate<String> registered) {
        Set<String> defaults = new HashSet<>();
        for (List<String> list : List.of(NutritionConfig.DEFAULT_STRENGTH_EXTRA,
                NutritionConfig.DEFAULT_WEAKNESS_EXTRA, NutritionConfig.DEFAULT_HASTE_EXTRA,
                NutritionConfig.DEFAULT_MINING_FATIGUE_EXTRA)) {
            for (ExtraAttributes.Entry entry : ExtraAttributes.parse(list, false).entries()) {
                defaults.add(entry.attribute());
            }
        }
        Set<String> absent = new LinkedHashSet<>();
        for (ExtraAttributes.Parsed parsed : PARSED.values()) {
            for (ExtraAttributes.Entry entry : parsed.entries()) {
                if (!defaults.contains(entry.attribute()) && !registered.test(entry.attribute())) {
                    absent.add(entry.attribute());
                }
            }
        }
        if (!absent.isEmpty()) {
            Constants.LOG.info("Extra attributes no installed mod registers, skipped: {}",
                    String.join(", ", new ArrayList<>(absent)));
        }
    }
}
