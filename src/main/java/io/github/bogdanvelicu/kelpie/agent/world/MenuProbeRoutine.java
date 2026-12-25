package io.github.bogdanvelicu.kelpie.agent.world;

import java.util.List;
import java.util.Map;

/**
 * Bounded, owned open-read-close menu routine. Input is abstracted behind {@link Access}; this class has no direct
 * Minecraft/input call. It authorizes via {@link MenuScanner}, requests one allow-listed menu open, reads at most a
 * fixed number of ticks, always requests close on success or any anomaly, and finishes only after the access reports
 * the screen closed (or its close-wait bound expires).
 */
public final class MenuProbeRoutine {
    public interface Access {
        boolean actionsPaused();
        String worldScope();
        void requestOpen(MenuScanner.Menu menu);
        MenuScanner.ScreenReading readScreen();
        boolean isScreenClosed();
        void requestClose();
    }

    public enum State { IDLE, OPENING, CLOSING, DONE, DENIED, STOPPED }

    public record Outcome(State state, String reason, List<MenuScanner.SlotReading> slots, Map<String, Object> facts) {
        public boolean done() {
            return state == State.DONE;
        }

        public boolean stopped() {
            return state == State.STOPPED || state == State.DENIED;
        }
    }

    private static final int CLOSE_WAIT_TICKS = 20;
    private final MenuScanner scanner = new MenuScanner();
    private State state = State.IDLE;
    private String reason = "idle";
    private MenuScanner.Probe probe;
    private int ticks;
    private int closeTicks;
    private List<MenuScanner.SlotReading> slots = List.of();
    private Map<String, Object> facts = Map.of();

    public synchronized Outcome start(String menuId, Access access) {
        if (state == State.OPENING || state == State.CLOSING) {
            return outcome();
        }
        if (access == null) {
            state = State.DENIED;
            reason = "no_access";
            return outcome();
        }
        MenuScanner.Decision d = scanner.begin(menuId, access.worldScope(), access.actionsPaused());
        if (!d.allowed()) {
            state = d.status() == MenuScanner.Status.DENIED ? State.DENIED : State.STOPPED;
            reason = d.reason();
            probe = null;
            slots = List.of();
            facts = Map.of();
            return outcome();
        }
        probe = d.probe();
        state = State.OPENING;
        reason = "opening";
        ticks = 0;
        closeTicks = 0;
        slots = List.of();
        facts = Map.of();
        access.requestOpen(probe.menu());
        return outcome();
    }

    /** Advance one client tick. Must be called by the owning routine while it remains in control. */
    public synchronized Outcome tick(Access access) {
        if (state == State.OPENING) {
            if (access == null || !access.actionsPaused()) {
                return stop(access, "actions_not_paused");
            }
            ticks++;
            if (ticks > probe.maxTicks()) {
                return stop(access, "probe_timeout");
            }
            MenuScanner.ReadResult rr = scanner.observe(access.readScreen(), access.actionsPaused());
            if (rr.shouldClose()) {
                return stop(access, rr.reason());
            }
            if (rr.readable()) {
                slots = rr.slots();
                facts = rr.facts();
                access.requestClose();
                state = State.CLOSING;
                reason = "closing";
                closeTicks = 0;
            }
            return outcome();
        }
        if (state == State.CLOSING) {
            closeTicks++;
            if (access == null || access.isScreenClosed()) {
                state = State.DONE;
                reason = "read_complete_closed";
                return outcome();
            }
            if (closeTicks > CLOSE_WAIT_TICKS) {
                state = State.STOPPED;
                reason = "close_timeout";
                return outcome();
            }
            return outcome();
        }
        return outcome();
    }

    private Outcome stop(Access access, String why) {
        if (access != null) {
            access.requestClose();
        }
        scanner.close();
        state = State.STOPPED;
        reason = why;
        slots = List.of();
        facts = Map.of();
        return outcome();
    }

    public synchronized Outcome outcome() {
        return new Outcome(state, reason, slots, facts);
    }
}
