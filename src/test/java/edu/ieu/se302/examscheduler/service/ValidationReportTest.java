package edu.ieu.se302.examscheduler.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ValidationReport}.
 */
class ValidationReportTest {

    private static final Violation V_FR8_A = new Violation("FR8", "Consecutive exams on same day", "C01");
    private static final Violation V_FR8_B = new Violation("FR8", "Consecutive exams on same day", "C02");
    private static final Violation V_FR9   = new Violation("FR9", "More than two exams per day", "STU01");

    @Test
    void emptyReportIsValid() {
        ValidationReport r = new ValidationReport();
        assertTrue(r.isValid());
        assertEquals(0, r.size());
    }

    @Test
    void addViolationMakesReportInvalid() {
        ValidationReport r = new ValidationReport();
        r.add(V_FR8_A);
        assertFalse(r.isValid());
        assertEquals(1, r.size());
    }

    @Test
    void listConstructorCopiesDefensively() {
        List<Violation> original = new java.util.ArrayList<>(List.of(V_FR8_A));
        ValidationReport r = new ValidationReport(original);
        original.add(V_FR9); // should NOT affect r
        assertEquals(1, r.size());
    }

    @Test
    void getViolationsIsUnmodifiable() {
        ValidationReport r = new ValidationReport(List.of(V_FR8_A));
        List<Violation> view = r.getViolations();
        assertThrows(UnsupportedOperationException.class, () -> view.add(V_FR9));
    }

    @Test
    void byRuleFiltersCorrectly() {
        ValidationReport r = new ValidationReport(List.of(V_FR8_A, V_FR8_B, V_FR9));
        List<Violation> fr8 = r.byRule("FR8");
        assertEquals(2, fr8.size());
        assertTrue(fr8.contains(V_FR8_A));
        assertTrue(fr8.contains(V_FR8_B));

        List<Violation> fr9 = r.byRule("FR9");
        assertEquals(1, fr9.size());

        List<Violation> none = r.byRule("FR1");
        assertTrue(none.isEmpty());
    }

    @Test
    void summaryWhenValid() {
        ValidationReport r = new ValidationReport();
        assertEquals("Timetable is valid.", r.summary());
    }

    @Test
    void summaryWithOneViolation() {
        ValidationReport r = new ValidationReport(List.of(V_FR8_A));
        assertEquals("1 violation found: FR8 (1)", r.summary());
    }

    @Test
    void summaryWithMultipleViolationsMultipleRules() {
        ValidationReport r = new ValidationReport(List.of(V_FR8_A, V_FR8_B, V_FR9));
        assertEquals("3 violations found: FR8 (2), FR9 (1)", r.summary());
    }
}
