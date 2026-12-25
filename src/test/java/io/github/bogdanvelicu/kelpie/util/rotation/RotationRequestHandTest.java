package io.github.bogdanvelicu.kelpie.util.rotation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Task 6: HAND is an optional easing and keeps the manager's existing ownership/priority/cancel contract. */
class RotationRequestHandTest {
    private final Object ownerA = new Object();
    private final Object ownerB = new Object();

    @AfterEach
    void cleanUp() {
        RotationManager.reset();
    }

    @Test
    void ownerReplacementAndCancelSemanticsSurviveForHandRequests() {
        RotationRequest first = RotationManager.request(ownerA, RotationTarget.angles(30, 5), 10, 8f)
                .easing(RotationRequest.Easing.HAND);
        assertEquals(RotationRequest.Easing.HAND, first.easing());
        assertTrue(first.isActive());
        RotationRequest replacement = RotationManager.request(ownerA, RotationTarget.angles(60, -4), 50, 12f)
                .easing(RotationRequest.Easing.HAND);
        assertFalse(first.isActive(), "same owner's new request must replace the old one");
        assertTrue(replacement.isActive());
        RotationRequest other = RotationManager.request(ownerB, RotationTarget.angles(-20, 0), 50, 12f)
                .easing(RotationRequest.Easing.HAND);
        RotationManager.cancelAll(ownerA);
        assertFalse(replacement.isActive());
        assertTrue(other.isActive(), "cancelling one owner must not cancel another owner");
        other.cancel();
        assertFalse(other.isActive());
    }

    @Test
    void priorityWinsAndNewestHandRequestWinsTies() {
        RotationRequest low = new RotationRequest(ownerA, RotationTarget.angles(10, 0), 10, 8f, 99);
        RotationRequest highOld = new RotationRequest(ownerB, RotationTarget.angles(20, 0), 50, 8f, 1);
        RotationRequest highNew = new RotationRequest(ownerA, RotationTarget.angles(30, 0), 50, 8f, 2);
        assertSame(highNew, RotationManager.selectBest(List.of(low, highOld, highNew)));
        highNew.cancel();
        assertSame(highOld, RotationManager.selectBest(List.of(low, highOld, highNew)),
                "cancelled newest request must be skipped");
        low.cancel();
        highOld.cancel();
        assertSame(null, RotationManager.selectBest(List.of(low, highOld, highNew)));
    }

    @Test
    void handRequestKeepsExpiryAndOnTargetSettings() {
        RotationRequest r = RotationManager.request(ownerA, RotationTarget.angles(45, 10), 50, 10f)
                .easing(RotationRequest.Easing.HAND)
                .expireAfter(7)
                .cancelOnTarget(1.25f)
                .acceleration(2.5f);
        assertEquals(7, r.ticksLeft);
        assertEquals(1.25f, r.cancelOnTargetTolerance);
        assertEquals(2.5f, r.acceleration());
        assertEquals(10f, r.speed);
        assertEquals(50, r.priority());
        assertSame(ownerA, r.owner());
    }
}
