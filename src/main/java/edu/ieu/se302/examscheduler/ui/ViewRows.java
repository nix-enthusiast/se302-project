package edu.ieu.se302.examscheduler.ui;

import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Schedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Pure static row-data builders for the four timetable views.
 *
 * <p>No JavaFX types are used here, so every method is testable without a
 * JavaFX toolkit on the class-path.</p>
 *
 * <p>Owner: Deniz</p>
 */
class ViewRows {

    record ClassroomRow(LocalDate date, int slot, LocalTime start, String courseCode, int assigned) {}

    record StudentRow(LocalDate date, LocalTime start, String courseCode, String roomId) {}

    record CourseRow(String courseCode, LocalDate date, LocalTime start, String rooms, int assigned) {}

    record DayRow(LocalTime start, String courseCode, String rooms, int assigned) {}

    private ViewRows() {}

    // -------------------------------------------------------------------------
    // Classroom view
    // -------------------------------------------------------------------------

    static List<String> classroomsInSchedule(Schedule schedule) {
        return schedule.getExams().stream()
                .flatMap(e -> e.getAssignments().stream())
                .filter(a -> a.getClassroom() != null)
                .map(a -> a.getClassroom().getRoomId())
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    static List<ClassroomRow> classroomRows(Schedule schedule, String roomId) {
        return schedule.getExamsByClassroom(roomId).stream()
                .map(e -> new ClassroomRow(
                        e.getTimeSlot().getDate(),
                        e.getTimeSlot().getSlotIndex(),
                        e.getTimeSlot().getStartTime(),
                        e.getCourse().getCourseCode(),
                        e.getAssignments().stream()
                                .filter(a -> a.getClassroom() != null
                                        && roomId.equals(a.getClassroom().getRoomId()))
                                .mapToInt(ExamAssignment::getAssignedCount).sum()))
                .sorted(Comparator.comparing(ClassroomRow::date).thenComparing(ClassroomRow::start))
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Student view
    // -------------------------------------------------------------------------

    static List<String> studentsInSchedule(Schedule schedule) {
        return schedule.getExams().stream()
                .flatMap(e -> e.getAssignments().stream())
                .flatMap(a -> a.getAssignedStudents().stream())
                .filter(s -> s != null)
                .map(s -> s.getStudentId())
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    static List<StudentRow> studentRows(Schedule schedule, String studentId) {
        return schedule.getExamsByStudent(studentId).stream()
                .map(e -> {
                    String roomId = e.getAssignments().stream()
                            .filter(a -> a.getClassroom() != null
                                    && a.getAssignedStudents().stream()
                                           .anyMatch(s -> s != null
                                                   && studentId.equals(s.getStudentId())))
                            .map(a -> a.getClassroom().getRoomId())
                            .findFirst().orElse("\u2014");
                    return new StudentRow(
                            e.getTimeSlot().getDate(),
                            e.getTimeSlot().getStartTime(),
                            e.getCourse().getCourseCode(),
                            roomId);
                })
                .sorted(Comparator.comparing(StudentRow::date).thenComparing(StudentRow::start))
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Course view
    // -------------------------------------------------------------------------

    static List<CourseRow> courseRows(Schedule schedule) {
        return schedule.getExams().stream()
                .map(e -> new CourseRow(
                        e.getCourse().getCourseCode(),
                        e.getTimeSlot().getDate(),
                        e.getTimeSlot().getStartTime(),
                        rooms(e),
                        e.getTotalAssignedSeats()))
                .sorted(Comparator.comparing(CourseRow::date)
                        .thenComparing(CourseRow::start)
                        .thenComparing(CourseRow::courseCode))
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Day / time view
    // -------------------------------------------------------------------------

    static List<LocalDate> datesInSchedule(Schedule schedule) {
        return schedule.getExams().stream()
                .map(e -> e.getTimeSlot().getDate())
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    static List<DayRow> dayRows(Schedule schedule, LocalDate date) {
        return schedule.getExams().stream()
                .filter(e -> date.equals(e.getTimeSlot().getDate()))
                .map(e -> new DayRow(
                        e.getTimeSlot().getStartTime(),
                        e.getCourse().getCourseCode(),
                        rooms(e),
                        e.getTotalAssignedSeats()))
                .sorted(Comparator.comparing(DayRow::start).thenComparing(DayRow::courseCode))
                .collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static String rooms(Exam exam) {
        return exam.getAssignments().stream()
                .filter(a -> a.getClassroom() != null)
                .map(a -> a.getClassroom().getRoomId())
                .sorted()
                .collect(Collectors.joining(", "));
    }
}
