package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ViewRows} static data builders.
 *
 * <p>No JavaFX toolkit is required; all methods operate on pure model objects.</p>
 *
 * <p>Owner: Deniz</p>
 */
class ViewDataTest {

    private Schedule schedule;
    private static final LocalDate DAY1 = LocalDate.of(2027, 1, 10);
    private static final LocalDate DAY2 = LocalDate.of(2027, 1, 11);
    private static final LocalTime SLOT1 = LocalTime.of(9, 0);
    private static final LocalTime SLOT2 = LocalTime.of(14, 0);

    @BeforeEach
    void setUp() {
        ExamPeriod period = new ExamPeriod(DAY1, 2);
        schedule = new Schedule(period);

        // Course A: DAY1 / SLOT1 → rooms R01 (s1, s2), R02 (s3)
        Course courseA = new Course("CS101");
        Student s1 = new Student("S001");
        Student s2 = new Student("S002");
        Student s3 = new Student("S003");
        s1.addCourse(courseA);
        s2.addCourse(courseA);
        s3.addCourse(courseA);

        Classroom r01 = new Classroom("R01", 30);
        Classroom r02 = new Classroom("R02", 20);
        TimeSlot ts1 = new TimeSlot(DAY1, 0, SLOT1);
        ts1.setAvailable(true);
        Exam examA = new Exam(courseA, ts1);
        ExamAssignment asgn1 = new ExamAssignment(r01);
        asgn1.getAssignedStudents().add(s1);
        asgn1.getAssignedStudents().add(s2);
        ExamAssignment asgn2 = new ExamAssignment(r02);
        asgn2.getAssignedStudents().add(s3);
        examA.addAssignment(asgn1);
        examA.addAssignment(asgn2);
        schedule.getExams().add(examA);

        // Course B: DAY2 / SLOT2 → room R01 (s4)
        Course courseB = new Course("MATH201");
        Student s4 = new Student("S004");
        s4.addCourse(courseB);
        TimeSlot ts2 = new TimeSlot(DAY2, 1, SLOT2);
        ts2.setAvailable(true);
        Exam examB = new Exam(courseB, ts2);
        ExamAssignment asgn3 = new ExamAssignment(r01);
        asgn3.getAssignedStudents().add(s4);
        examB.addAssignment(asgn3);
        schedule.getExams().add(examB);
    }

    // -------------------------------------------------------------------------
    // classroomsInSchedule
    // -------------------------------------------------------------------------

    @Test
    void classroomsInSchedule_returnsSortedDistinctRoomIds() {
        List<String> rooms = ViewRows.classroomsInSchedule(schedule);
        assertEquals(List.of("R01", "R02"), rooms);
    }

    // -------------------------------------------------------------------------
    // classroomRows
    // -------------------------------------------------------------------------

    @Test
    void classroomRows_R01_returnsBothExamsSorted() {
        List<ViewRows.ClassroomRow> rows = ViewRows.classroomRows(schedule, "R01");
        assertEquals(2, rows.size());
        assertEquals(DAY1, rows.get(0).date());
        assertEquals("CS101", rows.get(0).courseCode());
        assertEquals(2, rows.get(0).assigned()); // s1 + s2
        assertEquals(DAY2, rows.get(1).date());
        assertEquals("MATH201", rows.get(1).courseCode());
        assertEquals(1, rows.get(1).assigned()); // s4
    }

    @Test
    void classroomRows_R02_returnsOnlyExamA() {
        List<ViewRows.ClassroomRow> rows = ViewRows.classroomRows(schedule, "R02");
        assertEquals(1, rows.size());
        assertEquals("CS101", rows.get(0).courseCode());
        assertEquals(1, rows.get(0).assigned()); // s3
    }

    // -------------------------------------------------------------------------
    // studentsInSchedule
    // -------------------------------------------------------------------------

    @Test
    void studentsInSchedule_returnsSortedDistinctStudentIds() {
        List<String> students = ViewRows.studentsInSchedule(schedule);
        assertEquals(List.of("S001", "S002", "S003", "S004"), students);
    }

    // -------------------------------------------------------------------------
    // studentRows
    // -------------------------------------------------------------------------

    @Test
    void studentRows_S001_singleExamInR01() {
        List<ViewRows.StudentRow> rows = ViewRows.studentRows(schedule, "S001");
        assertEquals(1, rows.size());
        assertEquals(DAY1, rows.get(0).date());
        assertEquals("CS101", rows.get(0).courseCode());
        assertEquals("R01", rows.get(0).roomId());
    }

    @Test
    void studentRows_S003_examinedInR02() {
        List<ViewRows.StudentRow> rows = ViewRows.studentRows(schedule, "S003");
        assertEquals(1, rows.size());
        assertEquals("R02", rows.get(0).roomId());
    }

    // -------------------------------------------------------------------------
    // courseRows
    // -------------------------------------------------------------------------

    @Test
    void courseRows_returnsTwoRowsSortedByDateThenCourse() {
        List<ViewRows.CourseRow> rows = ViewRows.courseRows(schedule);
        assertEquals(2, rows.size());
        assertEquals("CS101", rows.get(0).courseCode());
        assertEquals(DAY1, rows.get(0).date());
        assertEquals("R01, R02", rows.get(0).rooms());
        assertEquals(3, rows.get(0).assigned());
        assertEquals("MATH201", rows.get(1).courseCode());
    }

    // -------------------------------------------------------------------------
    // datesInSchedule
    // -------------------------------------------------------------------------

    @Test
    void datesInSchedule_returnsSortedDistinctDates() {
        List<LocalDate> dates = ViewRows.datesInSchedule(schedule);
        assertEquals(List.of(DAY1, DAY2), dates);
    }

    // -------------------------------------------------------------------------
    // dayRows
    // -------------------------------------------------------------------------

    @Test
    void dayRows_DAY1_returnsExamA() {
        List<ViewRows.DayRow> rows = ViewRows.dayRows(schedule, DAY1);
        assertEquals(1, rows.size());
        assertEquals(SLOT1, rows.get(0).start());
        assertEquals("CS101", rows.get(0).courseCode());
        assertEquals("R01, R02", rows.get(0).rooms());
        assertEquals(3, rows.get(0).assigned());
    }

    @Test
    void dayRows_DAY2_returnsExamB() {
        List<ViewRows.DayRow> rows = ViewRows.dayRows(schedule, DAY2);
        assertEquals(1, rows.size());
        assertEquals("MATH201", rows.get(0).courseCode());
    }

    @Test
    void dayRows_unknownDate_returnsEmpty() {
        List<ViewRows.DayRow> rows = ViewRows.dayRows(schedule, LocalDate.of(2030, 1, 1));
        assertTrue(rows.isEmpty());
    }
}
