package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link PartialTimetable}, the mutable search state of the
 * scheduler.
 *
 * <p>Owner: Hüseyin</p>
 */
class PartialTimetableTest {

    private static final LocalDate DAY = LocalDate.of(2027, 1, 11);

    private final Student s1 = new Student("S1");
    private final Student s2 = new Student("S2");
    private final TimeSlot slot1 = new TimeSlot(DAY, 1, LocalTime.of(9, 0));
    private final TimeSlot slot3 = new TimeSlot(DAY, 3, LocalTime.of(13, 0));

    private Course course(String code, Student... students) {
        Course c = new Course(code);
        for (Student s : students) c.addStudent(s);
        return c;
    }

    @Test
    void newState_isEmpty() {
        PartialTimetable t = new PartialTimetable();
        assertEquals(0, t.size());
        assertNotNull(t.slotOf);
        assertNotNull(t.coursesIn);
        assertNotNull(t.examsPerDay);
        assertNotNull(t.rooms);
    }

    @Test
    void place_updatesAllBookkeeping() {
        PartialTimetable t = new PartialTimetable();
        Course a = course("A", s1, s2);
        SlotAllocation alloc = new SlotAllocation();

        t.place(a, slot1, alloc);

        assertSame(slot1, t.slotOf.get(a));
        assertEquals(List.of(a), t.coursesInSlot(slot1));
        assertEquals(1, t.examsOn(s1, DAY));
        assertEquals(1, t.examsOn(s2, DAY));
        assertSame(alloc, t.rooms.get(slot1));
        assertTrue(t.isPlaced(a));
    }

    @Test
    void remove_isExactInverseOfPlace() {
        PartialTimetable t = new PartialTimetable();
        Course a = course("A", s1);
        Course b = course("B", s1);
        SlotAllocation first = new SlotAllocation();
        SlotAllocation second = new SlotAllocation();

        t.place(a, slot1, first);
        t.place(b, slot3, second);
        assertEquals(2, t.examsOn(s1, DAY));

        t.remove(b);
        assertFalse(t.isPlaced(b));
        assertEquals(1, t.examsOn(s1, DAY));
        assertTrue(t.coursesInSlot(slot3).isEmpty());
        assertNull(t.rooms.get(slot3));

        t.remove(a);
        assertEquals(0, t.size());
        assertTrue(t.examsPerDay.isEmpty());
        assertTrue(t.coursesIn.isEmpty());
        assertTrue(t.rooms.isEmpty());
    }

    @Test
    void remove_restoresPreviousAllocationOfTheSlot() {
        PartialTimetable t = new PartialTimetable();
        Course a = course("A", s1);
        Course b = course("B", s2);
        SlotAllocation onlyA = new SlotAllocation();
        SlotAllocation aAndB = new SlotAllocation();

        t.place(a, slot1, onlyA);
        t.place(b, slot1, aAndB);
        assertSame(aAndB, t.rooms.get(slot1));

        t.remove(b);
        assertSame(onlyA, t.rooms.get(slot1));
        assertEquals(List.of(a), t.coursesInSlot(slot1));
    }

    @Test
    void placingTwice_throws() {
        PartialTimetable t = new PartialTimetable();
        Course a = course("A", s1);
        t.place(a, slot1, null);
        assertThrows(IllegalStateException.class, () -> t.place(a, slot3, null));
    }

    @Test
    void removingUnplacedCourse_doesNothing() {
        PartialTimetable t = new PartialTimetable();
        t.remove(course("X", s1));
        assertEquals(0, t.size());
    }

    @Test
    void copy_isIndependent() {
        PartialTimetable t = new PartialTimetable();
        Course a = course("A", s1);
        Course b = course("B", s1);
        t.place(a, slot1, null);

        PartialTimetable c = t.copy();
        c.place(b, slot3, null);
        t.remove(a);

        assertEquals(0, t.size());
        assertEquals(2, c.size());
        assertEquals(2, c.examsOn(s1, DAY));
        assertEquals(0, t.examsOn(s1, DAY));
    }
}
