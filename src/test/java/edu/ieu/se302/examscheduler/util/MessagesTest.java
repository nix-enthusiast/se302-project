package edu.ieu.se302.examscheduler.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link Messages} — verifies that placeholder methods produce
 * strings containing the supplied values.
 */
class MessagesTest {

    @Test
    void importErrorContainsFileNameLineAndDetail() {
        String msg = Messages.importError("classrooms.txt", 7, "missing semicolon");
        assertTrue(msg.contains("classrooms.txt"), "should contain file name");
        assertTrue(msg.contains("7"),              "should contain line number");
        assertTrue(msg.contains("missing semicolon"), "should contain detail");
    }

    @Test
    void invalidFileFormatContainsFileName() {
        String msg = Messages.invalidFileFormat("bad.txt");
        assertTrue(msg.contains("bad.txt"));
    }

    @Test
    void unknownStudentIdContainsId() {
        String msg = Messages.unknownStudentId("Std_ID_999");
        assertTrue(msg.contains("Std_ID_999"));
    }

    @Test
    void unknownCourseIdContainsId() {
        String msg = Messages.unknownCourseId("SE500");
        assertTrue(msg.contains("SE500"));
    }

    @Test
    void emptyCourseContainsCourseCode() {
        String msg = Messages.emptyCourse("SE404");
        assertTrue(msg.contains("SE404"));
    }

    @Test
    void saveErrorContainsDetail() {
        String msg = Messages.saveError("disk full");
        assertTrue(msg.contains("disk full"));
    }

    @Test
    void loadErrorContainsDetail() {
        String msg = Messages.loadError("/path/to/file not found");
        assertTrue(msg.contains("/path/to/file not found"));
    }

    @Test
    void fr8MessageContainsStudentAndDate() {
        String msg = Messages.fr8ConsecutiveExams("Std_001", "2026-01-15");
        assertTrue(msg.contains("Std_001"));
        assertTrue(msg.contains("2026-01-15"));
        assertTrue(msg.contains("FR8"));
    }

    @Test
    void fr9MessageContainsStudentDateAndCount() {
        String msg = Messages.fr9TooManyExamsPerDay("Std_002", "2026-01-16", 3);
        assertTrue(msg.contains("Std_002"));
        assertTrue(msg.contains("2026-01-16"));
        assertTrue(msg.contains("3"));
        assertTrue(msg.contains("FR9"));
    }

    @Test
    void capacityExceededContainsAllValues() {
        String msg = Messages.capacityExceeded("SE302", "R07", 110, 100);
        assertTrue(msg.contains("SE302"));
        assertTrue(msg.contains("R07"));
        assertTrue(msg.contains("110"));
        assertTrue(msg.contains("100"));
    }

    @Test
    void courseScheduledMoreThanOnceContainsCourse() {
        String msg = Messages.courseScheduledMoreThanOnce("CE221");
        assertTrue(msg.contains("CE221"));
    }

    @Test
    void slotNotAvailableContainsSlotDescription() {
        String msg = Messages.slotNotAvailable("2026-01-15 09:00");
        assertTrue(msg.contains("2026-01-15 09:00"));
    }

    @Test
    void constantsAreNonNull() {
        assertNotNull(Messages.APP_TITLE);
        assertNotNull(Messages.NO_VALID_TIMETABLE);
        assertNotNull(Messages.NO_VALID_TIMETABLE_SUGGEST_EXTEND);
        assertNotNull(Messages.IMPORT_FAILED);
        assertNotNull(Messages.SEARCH_LIMIT_REACHED);
    }
}
