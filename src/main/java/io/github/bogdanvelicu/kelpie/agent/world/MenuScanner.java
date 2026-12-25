package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only, allow-listed menu probe state machine. It only authorizes opening known menus on Private Island/Garden
 * while agent actions are paused, validates the title, caps read ticks and requires closing on any mismatch/unknown
 * screen. It has no click/input method; actual open/read/close wiring is a separate routine-owned action.
 */
public final class MenuScanner {
    public enum Menu {
        SKYBLOCK_MENU("SkyBlock Menu"), SKILLS("Skills"), COLLECTIONS("Collections"), QUESTS("Quests"),
        GARDEN("Garden"), MINIONS("Minions");

        public final String title;

        Menu(String title) {
            this.title = title;
        }
    }

    public enum Status { READY, READING, DENIED, CLOSED, UNKNOWN_STOP }

    public record Probe(Menu menu, String expectedTitle, int maxTicks) {
    }

    public record Decision(Status status, String reason, Probe probe) {
        public boolean allowed() {
            return status == Status.READY;
        }
    }

    public record SlotReading(int index, String title, List<String> lore) {
        public SlotReading {
            title = title == null ? "" : title;
            lore = lore == null ? List.of() : List.copyOf(lore);
        }
    }

    public record ScreenReading(String title, List<SlotReading> slots) {
        public ScreenReading {
            title = title == null ? "" : title;
            slots = slots == null ? null : List.copyOf(slots);
        }
    }

    public record ReadResult(Status status, String reason, List<SlotReading> slots, Map<String, Object> facts,
                             boolean shouldClose) {
        public boolean readable() {
            return status == Status.READING;
        }
    }

    private static final int DEFAULT_MAX_TICKS = 40;
    private Probe active;
    private int ticks;

    /** Ask whether a routine may begin a bounded read-only probe. Never performs the open itself. */
    public Decision begin(String menuId, String worldScope, boolean actionsPaused) {
        if (!actionsPaused) {
            return new Decision(Status.DENIED, "actions_not_paused", null);
        }
        if (!"private_island".equals(worldScope) && !"garden".equals(worldScope)) {
            return new Decision(Status.DENIED, "unsafe_world_scope", null);
        }
        if (menuId == null || menuId.isBlank()) {
            active = null;
            return new Decision(Status.UNKNOWN_STOP, "unknown_menu", null);
        }
        Menu menu;
        try {
            menu = Menu.valueOf(menuId.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            active = null;
            return new Decision(Status.UNKNOWN_STOP, "unknown_menu", null);
        }
        active = new Probe(menu, menu.title, DEFAULT_MAX_TICKS);
        ticks = 0;
        return new Decision(Status.READY, "allowed", active);
    }

    /** Inspect one screen reading. Any mismatch/unreadable/timeout returns UNKNOWN_STOP and mandates closing. */
    public ReadResult observe(ScreenReading reading, boolean actionsPaused) {
        if (active == null) {
            return new ReadResult(Status.UNKNOWN_STOP, "no_active_probe", List.of(), Map.of("stopped", true), false);
        }
        if (!actionsPaused) {
            active = null;
            return new ReadResult(Status.UNKNOWN_STOP, "actions_not_paused", List.of(), Map.of("stopped", true), true);
        }
        if (++ticks > active.maxTicks()) {
            active = null;
            return new ReadResult(Status.UNKNOWN_STOP, "probe_timeout", List.of(), Map.of("stopped", true), true);
        }
        if (reading == null || reading.title() == null || reading.title().isBlank()
                || !normalize(reading.title()).equals(normalize(active.expectedTitle()))) {
            active = null;
            return new ReadResult(Status.UNKNOWN_STOP, "unexpected_screen", List.of(), Map.of("stopped", true), true);
        }
        if (reading.slots() == null) {
            active = null;
            return new ReadResult(Status.UNKNOWN_STOP, "unreadable_slots", List.of(), Map.of("stopped", true), true);
        }
        return new ReadResult(Status.READING, "ok", reading.slots(),
                Map.of("menu", active.menu().name(), "slotCount", reading.slots().size(), "ticks", ticks), false);
    }

    /** End the active probe; the caller must close the screen if it was opened. */
    public ReadResult close() {
        boolean hadActive = active != null;
        active = null;
        ticks = 0;
        return new ReadResult(Status.CLOSED, hadActive ? "closed" : "already_closed", List.of(), Map.of(), hadActive);
    }

    public Probe activeProbe() {
        return active;
    }

    private static String normalize(String title) {
        return title.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
