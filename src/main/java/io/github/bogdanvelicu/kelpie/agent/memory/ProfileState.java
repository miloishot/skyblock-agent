package io.github.bogdanvelicu.kelpie.agent.memory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Latest compacted continuity snapshot. Plain mutable data for Gson; no secrets or player names are ever written. */
public final class ProfileState {
    public int schemaVersion = 1;
    public long lastSequence;
    public String lastEventAt = "";
    public String currentSessionId = "";
    public String currentSessionStartedAt = "";
    public String lastActionSummary = "";
    public String latestSnapshotRef = "";
    public String lastPlaybookRef = "";
    public String nextNote = "";
    public String chatSummary = "";
    public List<SessionRecord> sessions = new ArrayList<>();
    public List<GoalMemory> goalHistory = new ArrayList<>();
    public Map<String, Object> moodDrive = new LinkedHashMap<>();
    public Map<String, Object> travelPace = new LinkedHashMap<>();
    public List<String> playbookRefs = new ArrayList<>();
    public Map<String, Object> routeCalibrations = new LinkedHashMap<>();
    public List<String> upgradeReasoning = new ArrayList<>();
    public Map<String, Object> budget = new LinkedHashMap<>();
    public List<String> spendLedgerRefs = new ArrayList<>();
    public List<String> safetyIncidents = new ArrayList<>();
    public List<String> approvals = new ArrayList<>();
    public Map<String, Object> marketDecisions = new LinkedHashMap<>();
}
