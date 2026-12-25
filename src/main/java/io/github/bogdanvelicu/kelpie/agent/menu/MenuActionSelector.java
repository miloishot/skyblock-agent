package io.github.bogdanvelicu.kelpie.agent.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure verified-menu-click guard. A menu action is allowed only when the observed screen title matches, the named
 * item exists at the expected slot, and that item name is unique in the observed menu. Unknown/changed UI fails closed.
 */
public final class MenuActionSelector {
    public record Decision(boolean allowed, int slot, String reason) { }
    private MenuActionSelector() { }
    public static Decision select(String observedTitle, Map<Integer,String> observedItems, String expectedTitle,
                                  int expectedSlot, String expectedItem) {
        if (observedTitle == null || observedItems == null || expectedTitle == null || expectedItem == null || expectedSlot < 0)
            return new Decision(false, -1, "missing_menu_observation_or_expectation");
        String title = clean(observedTitle), expected = clean(expectedTitle), item = clean(expectedItem);
        if (!title.equalsIgnoreCase(expected)) return new Decision(false, -1, "menu_title_mismatch");
        String atSlot = clean(observedItems.get(expectedSlot));
        if (!atSlot.equalsIgnoreCase(item)) return new Decision(false, -1, "expected_item_not_at_slot");
        List<Integer> matches = new ArrayList<>();
        for (var e : observedItems.entrySet()) if (clean(e.getValue()).equalsIgnoreCase(item)) matches.add(e.getKey());
        if (matches.size() != 1) return new Decision(false, -1, matches.size() > 1 ? "ambiguous_duplicate_item" : "expected_item_missing");
        return new Decision(true, expectedSlot, "verified_menu_title_item_and_unique_slot");
    }
    /** Strip Minecraft legacy color/format codes (§x / &x) and trim for stable expected-text comparison. */
    private static String clean(String s) {
        if (s == null) return "";
        return s.replaceAll("(?i)[§&][0-9a-fk-or]", "").trim();
    }
}
