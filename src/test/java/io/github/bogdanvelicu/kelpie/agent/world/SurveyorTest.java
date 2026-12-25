package io.github.bogdanvelicu.kelpie.agent.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurveyorTest {
    private static final ResourceMap.WorldScope SCOPE = new ResourceMap.WorldScope("hypixel", "The Park", "Park", 101L);
    private static final Surveyor.ChunkKey ORIGIN = new Surveyor.ChunkKey(0, 0);
    private static final long T = 1_800_000_000_000L;

    private static Surveyor.BlockObservation log(int x, int y, int z, String species, boolean observed, boolean loaded,
                                                  boolean accessible, boolean hazard, boolean contested) {
        return new Surveyor.BlockObservation(x, y, z, ResourceNode.Kind.TREE_LOG, species, false, observed, loaded,
                accessible, hazard, contested, 0.9f);
    }

    @Test
    void onlyObservedLoadedCellsBecomeNodesAndUnsafeNodesAreNotTargetable() {
        Surveyor s = new Surveyor();
        List<Surveyor.BlockObservation> blocks = List.of(
                log(1, 64, 1, "OAK", true, true, true, false, false),
                log(2, 64, 1, "OAK", true, false, true, false, false),
                log(3, 64, 1, "OAK", false, true, true, false, false),
                new Surveyor.BlockObservation(4, 64, 1, ResourceNode.Kind.ORE, "coal", false, true, true, true, true, false, 0.9f),
                new Surveyor.BlockObservation(5, 64, 1, ResourceNode.Kind.TREE_LOG, "OAK", true, true, true, false, false, false, 0.9f));
        Surveyor.ChunkSnapshot snap = new Surveyor.ChunkSnapshot(ORIGIN, 1L, blocks);
        List<ResourceNode> changed = s.poll(SCOPE, List.of(snap), T, new SurveyBudget(20));
        assertEquals(2, changed.size(), "loaded observed resource cells only (incl unsafe flagged ore)");
        assertEquals(2, s.map().size());
        assertFalse(s.map().at(2, 64, 1).isPresent());
        assertFalse(s.map().at(3, 64, 1).isPresent());
        assertFalse(s.map().at(5, 64, 1).isPresent(), "observed removed/air is not a resource");
        assertTrue(s.map().at(1, 64, 1).orElseThrow().safeTarget());
        assertFalse(s.map().at(4, 64, 1).orElseThrow().safeTarget(), "hazard/contested node stays flagged, not targetable");
        assertEquals(1, s.map().safeNodes().size());
        assertEquals(0.9f, s.map().at(1, 64, 1).orElseThrow().confidence());
    }

    @Test
    void budgetPausesAndResumesAndUnchangedVersionIsNotRescanned() {
        Surveyor s = new Surveyor();
        List<Surveyor.BlockObservation> blocks = List.of(log(1,64,0,"OAK",true,true,true,false,false),
                log(2,64,0,"OAK",true,true,true,false,false), log(3,64,0,"OAK",true,true,true,false,false),
                log(4,64,0,"OAK",true,true,true,false,false), log(5,64,0,"OAK",true,true,true,false,false));
        Surveyor.ChunkSnapshot snap = new Surveyor.ChunkSnapshot(ORIGIN, 7L, blocks);
        assertEquals(2, s.poll(SCOPE, List.of(snap), T, new SurveyBudget(2)).size());
        assertEquals(2, s.map().size());
        assertEquals(2, s.poll(SCOPE, List.of(snap), T, new SurveyBudget(2)).size());
        assertEquals(4, s.map().size());
        assertEquals(1, s.poll(SCOPE, List.of(snap), T, new SurveyBudget(2)).size());
        assertEquals(5, s.map().size());
        SurveyBudget stale = new SurveyBudget(5);
        assertTrue(s.poll(SCOPE, List.of(snap), T, stale).isEmpty());
        assertEquals(0, stale.used(), "completed unchanged snapshot version is skipped entirely");
        assertEquals(5, s.map().size(), "no duplicate nodes");
        assertEquals(1, s.trackedChunks().size());
    }

    @Test
    void patchesUpdateSingleCellsAndChunkUnloadInvalidatesWholeChunk() {
        Surveyor s = new Surveyor();
        s.poll(SCOPE, List.of(new Surveyor.ChunkSnapshot(ORIGIN, 1L, List.of(
                log(1,64,0,"OAK",true,true,true,false,false),
                log(2,64,0,"OAK",true,true,true,false,false)))), T, new SurveyBudget(10));
        assertEquals(2, s.map().size());
        Surveyor.BlockObservation removed = new Surveyor.BlockObservation(1,64,0,null,"",true,true,true,true,false,false,0.9f);
        Surveyor.BlockObservation added = log(1,65,0,"OAK",true,true,true,false,false);
        s.patch(SCOPE, ORIGIN, List.of(removed, added), T + 1);
        assertFalse(s.map().at(1,64,0).isPresent());
        assertEquals(T + 1, s.map().at(1,65,0).orElseThrow().observedAtMs());
        assertEquals(2, s.map().size());
        s.unload(ORIGIN);
        assertEquals(0, s.map().size());
        assertTrue(s.trackedChunks().isEmpty());
    }

    @Test
    void fingerprintChangeClearsStaleNodesAndUnloadedCellsAreNeverReused() {
        Surveyor s = new Surveyor();
        s.poll(SCOPE, List.of(new Surveyor.ChunkSnapshot(ORIGIN, 1L, List.of(log(1,64,0,"OAK",true,true,true,false,false)))),
                T, new SurveyBudget(5));
        assertEquals(1, s.map().size());
        ResourceMap.WorldScope other = new ResourceMap.WorldScope("hypixel", "The Park", "Park", 202L);
        s.enterWorld(other);
        assertEquals(other, s.map().scope());
        assertEquals(0, s.map().size(), "new world fingerprint must not reuse stale nodes");
        // Same snapshot coordinates in the new scope can be observed fresh.
        assertEquals(1, s.poll(other, List.of(new Surveyor.ChunkSnapshot(ORIGIN, 1L,
                List.of(log(1,64,0,"OAK",true,true,true,false,false)))), T + 5, new SurveyBudget(5)).size());
        assertEquals(1, s.map().size());
    }

    @Test
    void nearestChunksAreSurveyedFirstWithinTheSameBudget() {
        Surveyor s = new Surveyor();
        Surveyor.ChunkSnapshot near = new Surveyor.ChunkSnapshot(new Surveyor.ChunkKey(0, 0), 1L,
                List.of(log(1,64,1,"OAK",true,true,true,false,false)));
        Surveyor.ChunkSnapshot far = new Surveyor.ChunkSnapshot(new Surveyor.ChunkKey(2, 0), 1L,
                List.of(log(40,64,1,"OAK",true,true,true,false,false)));
        List<ResourceNode> changed = s.poll(SCOPE, List.of(far, near), T, new SurveyBudget(1));
        assertEquals(1, changed.size());
        assertEquals(1, changed.get(0).x(), "origin chunk should be surveyed before farther chunk");
        assertEquals(1, s.map().size());
    }
}
