package io.github.bogdanvelicu.kelpie.agent.routines;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Explicit allow-list of verified routines. Unimplemented, duplicate, blank or unknown routines cannot run. */
public final class RoutineRegistry {
    private final Map<String, Routine> routines = new LinkedHashMap<>();

    public synchronized boolean register(Routine routine) {
        if (routine == null || routine.id() == null || routine.id().isBlank() || routine.goalId() == null
                || routine.goalId().isBlank() || !routine.implemented()) {
            return false;
        }
        if (routines.containsKey(routine.id())) {
            return false;
        }
        routines.put(routine.id(), routine);
        return true;
    }

    public synchronized Optional<Routine> find(String id) {
        return Optional.ofNullable(routines.get(id));
    }

    public synchronized Optional<Routine> findForGoal(String goalId) {
        return routines.values().stream().filter(r -> r.goalId().equals(goalId)).findFirst();
    }

    public synchronized List<Routine> all() {
        return List.copyOf(new ArrayList<>(routines.values()));
    }

    public synchronized Map<String, String> goals() {
        Map<String, String> out = new LinkedHashMap<>();
        routines.values().forEach(r -> out.put(r.id(), r.goalId()));
        return Collections.unmodifiableMap(out);
    }
}
