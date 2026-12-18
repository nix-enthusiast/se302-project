package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Student;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link RoomAssigner} (Design Document 9.6, FR16, OFR1).
 *
 * <p>Owner: Hüseyin</p>
 */
class RoomAssignerTest {

    private final RoomAssigner assigner = new RoomAssigner();

    private static Course course(String code, int students) {
        Course c = new Course(code);
        for (int i = 0; i < students; i++) c.addStudent(new Student(code + "_S" + String.format("%03d", i)));
        return c;
    }

    private static Classroom room(String id, int capacity) {
        return new Classroom(id, capacity);
    }

    private static Classroom room(String id, int capacity, String block, int floor) {
        Classroom r = new Classroom(id, capacity);
        r.setBuildingBlock(block);
        r.setFloor(floor);
        return r;
    }

    /**
     * Checks the FR16 rules on an allocation: capacity respected, each room
     * used once in the slot, each student of each course seated exactly once.
     */
    private static void assertValidAllocation(SlotAllocation alloc, List<Course> courses) {
        Map<Classroom, Boolean> used = new IdentityHashMap<>();
        for (Course c : courses) {
            List<ExamAssignment> as = alloc.assignmentsOf(c);
            Set<String> seated = new HashSet<>();
            int count = 0;
            for (ExamAssignment a : as) {
                assertTrue(a.getAssignedCount() <= a.getClassroom().getCapacity(), "capacity exceeded");
                assertTrue(a.getAssignedCount() > 0, "empty room assignment");
                assertNull(used.put(a.getClassroom(), true), "room used twice: " + a.getClassroom().getRoomId());
                for (Student s : a.getAssignedStudents()) seated.add(s.getStudentId());
                count += a.getAssignedCount();
            }
            assertEquals(c.getEnrollmentCount(), count, "every student exactly once for " + c.getCourseCode());
            assertEquals(c.getEnrollmentCount(), seated.size());
        }
    }

    /** The example of Section 9.6: 48 + 25 students, all rooms 40 seats. */
    @Test
    void designExample_splitsLargeCourseAndSeatsSmallOne() {
        Course ceng = course("CENG201", 48);
        Course math = course("MATH202", 25);
        List<Classroom> rooms = new ArrayList<>();
        for (int i = 1; i <= 4; i++) rooms.add(room("R" + i, 40));

        Optional<SlotAllocation> alloc = assigner.assignSlot(List.of(ceng, math), rooms, false, RoomPreference.MIN_WASTE);

        assertTrue(alloc.isPresent());
        assertValidAllocation(alloc.get(), List.of(ceng, math));
        List<ExamAssignment> cengRooms = alloc.get().assignmentsOf(ceng);
        assertEquals(2, cengRooms.size());
        assertEquals(40, cengRooms.get(0).getAssignedCount());
        assertEquals(8, cengRooms.get(1).getAssignedCount());
        assertEquals(1, alloc.get().assignmentsOf(math).size());
        assertEquals(3, alloc.get().roomCount());
    }

    @Test
    void singleRoom_smallestThatFitsIsChosen() {
        Course c = course("C", 35);
        Classroom small = room("SMALL", 30);
        Classroom medium = room("MEDIUM", 40);
        Classroom large = room("LARGE", 120);

        SlotAllocation alloc = assigner.assignSlot(List.of(c), List.of(large, small, medium), false, null).orElseThrow();

        assertEquals(1, alloc.assignmentsOf(c).size());
        assertSame(medium, alloc.assignmentsOf(c).get(0).getClassroom());
    }

    @Test
    void minWaste_replacesLastRoomBySmallestCoveringRoom() {
        Course c = course("C", 70);
        List<Classroom> rooms = List.of(room("R60", 60), room("R50", 50), room("R15", 15), room("R10", 10));

        SlotAllocation waste = assigner.assignSlot(List.of(c), rooms, false, RoomPreference.MIN_WASTE).orElseThrow();
        SlotAllocation fewest = assigner.assignSlot(List.of(c), rooms, false, RoomPreference.MIN_ROOMS).orElseThrow();

        assertValidAllocation(waste, List.of(c));
        assertValidAllocation(fewest, List.of(c));
        int wasteSeats = waste.assignmentsOf(c).stream().mapToInt(a -> a.getClassroom().getCapacity()).sum();
        int fewestSeats = fewest.assignmentsOf(c).stream().mapToInt(a -> a.getClassroom().getCapacity()).sum();
        assertEquals(70, wasteSeats);      // 60 + 10
        assertEquals(110, fewestSeats);    // 60 + 50
    }

    @Test
    void notEnoughSeats_returnsEmpty() {
        Course c = course("BIG", 200);
        List<Classroom> rooms = List.of(room("R1", 60), room("R2", 60), room("R3", 60));

        assertTrue(assigner.assignSlot(List.of(c), rooms, false, RoomPreference.MIN_WASTE).isEmpty());
        assertFalse(assigner.roomsSuffice(List.of(c), rooms));
    }

    @Test
    void roomsCannotBeSharedBetweenCourses() {
        // Total capacity 60 >= 30 + 30, but one 40-seat room cannot hold two courses.
        Course a = course("A", 30);
        Course b = course("B", 30);
        List<Classroom> rooms = List.of(room("R40", 40), room("R20", 20));

        assertTrue(assigner.roomsSuffice(List.of(a, b), rooms));
        assertTrue(assigner.assignSlot(List.of(a, b), rooms, false, RoomPreference.MIN_WASTE).isEmpty());
    }

    @Test
    void greedyFailure_isRepairedByExactFallback() {
        // With MIN_ROOMS the greedy pass gives A = {50, 45} and leaves {25, 20} for B (45 < 70).
        // A valid assignment exists: A = {50, 20}, B = {45, 25}.
        Course a = course("A", 70);
        Course b = course("B", 70);
        List<Classroom> rooms = List.of(room("R50", 50), room("R45", 45), room("R25", 25), room("R20", 20));

        Optional<SlotAllocation> alloc = assigner.assignSlot(List.of(a, b), rooms, false, RoomPreference.MIN_ROOMS);

        assertTrue(alloc.isPresent());
        assertValidAllocation(alloc.get(), List.of(a, b));
    }

    @Test
    void sameBlockAndFloor_keepsRoomsOfOneExamTogether() {
        Course c = course("C", 70);
        List<Classroom> rooms = List.of(
                room("A101", 40, "A", 1), room("B201", 40, "B", 2),
                room("C301", 40, "C", 3), room("C302", 40, "C", 3));

        SlotAllocation alloc = assigner.assignSlot(List.of(c), rooms, true, RoomPreference.MIN_WASTE).orElseThrow();

        List<ExamAssignment> as = alloc.assignmentsOf(c);
        assertEquals(2, as.size());
        assertTrue(as.get(0).getClassroom().isSameBlockAndFloor(as.get(1).getClassroom()));
        assertValidAllocation(alloc, List.of(c));
    }

    @Test
    void sameBlockAndFloor_failsWhenNoGroupIsLargeEnough() {
        Course c = course("C", 70);
        List<Classroom> rooms = List.of(room("A101", 40, "A", 1), room("B201", 40, "B", 2));

        assertTrue(assigner.assignSlot(List.of(c), rooms, false, RoomPreference.MIN_WASTE).isPresent());
        assertTrue(assigner.assignSlot(List.of(c), rooms, true, RoomPreference.MIN_WASTE).isEmpty());
    }

    @Test
    void studentsAreSeatedInStudentIdOrder() {
        Course c = new Course("C");
        c.addStudent(new Student("S3"));
        c.addStudent(new Student("S1"));
        c.addStudent(new Student("S2"));

        SlotAllocation alloc = assigner.assignSlot(List.of(c), List.of(room("R2", 2), room("R1", 1)), false,
                RoomPreference.MIN_WASTE).orElseThrow();

        List<ExamAssignment> as = alloc.assignmentsOf(c);
        assertEquals("S1", as.get(0).getAssignedStudents().get(0).getStudentId());
        assertEquals("S2", as.get(0).getAssignedStudents().get(1).getStudentId());
        assertEquals("S3", as.get(1).getAssignedStudents().get(0).getStudentId());
    }

    @Test
    void manyCoursesInOneSlot_allSeatedWithoutConflicts() {
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 6; i++) courses.add(course("C" + i, 20 + 13 * i));
        List<Classroom> rooms = new ArrayList<>();
        for (int i = 0; i < 12; i++) rooms.add(room("R" + i, 30 + 5 * i));

        SlotAllocation alloc = assigner.assignSlot(courses, rooms, false, RoomPreference.MIN_WASTE).orElseThrow();

        assertValidAllocation(alloc, courses);
    }

    @Test
    void emptySlot_givesEmptyAllocation() {
        SlotAllocation alloc = assigner.assignSlot(List.of(), List.of(room("R", 10)), false, null).orElseThrow();
        assertEquals(0, alloc.roomCount());
        assertTrue(assigner.roomsSuffice(List.of(), List.of()));
    }
}
