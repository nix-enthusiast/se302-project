package edu.ieu.se302.examscheduler.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link Violation}.
 */
class ViolationTest {

    @Test
    void gettersReturnConstructorValues() {
        Object subject = "COURSE_A";
        Violation v = new Violation("FR8", "Student has two exams on the same day", subject);

        assertEquals("FR8", v.getRule());
        assertEquals("Student has two exams on the same day", v.getMessage());
        assertSame(subject, v.getSubject());
    }

    @Test
    void toStringFormatIsRuleInBracketsSpaceMessage() {
        Violation v = new Violation("FR9", "More than two exams per day", null);
        assertEquals("[FR9] More than two exams per day", v.toString());
    }

    @Test
    void equalsAndHashCodeBasedOnAllThreeFields() {
        Violation v1 = new Violation("FR8", "Same message", "OBJ");
        Violation v2 = new Violation("FR8", "Same message", "OBJ");
        Violation differentRule = new Violation("FR9", "Same message", "OBJ");
        Violation differentMsg  = new Violation("FR8", "Different", "OBJ");
        Violation differentSubj = new Violation("FR8", "Same message", "OTHER");

        assertEquals(v1, v2);
        assertEquals(v1.hashCode(), v2.hashCode());

        assertNotEquals(v1, differentRule);
        assertNotEquals(v1, differentMsg);
        assertNotEquals(v1, differentSubj);
    }

    @Test
    void equalsHandlesNullSubject() {
        Violation v1 = new Violation("FR8", "msg", null);
        Violation v2 = new Violation("FR8", "msg", null);
        assertEquals(v1, v2);
    }

    @Test
    void notEqualToNull() {
        Violation v = new Violation("FR8", "msg", null);
        assertNotEquals(null, v);
    }

    @Test
    void notEqualToDifferentType() {
        Violation v = new Violation("FR8", "msg", null);
        assertNotEquals("string", v);
    }
}
