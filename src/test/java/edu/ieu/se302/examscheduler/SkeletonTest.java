package edu.ieu.se302.examscheduler;

import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Smoke test that verifies the project skeleton compiles and that the
 * constant fixed in the requirements is correct (ASM-01).
 */
class SkeletonTest {

    @Test
    void durationMinutesIs120() {
        assertEquals(120, TimeSlot.DURATION_MINUTES,
                "TimeSlot.DURATION_MINUTES must equal 120 (ASM-01)");
    }
}
