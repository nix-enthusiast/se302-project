package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.util.Messages;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks functional requirements against a (complete or partial) schedule.
 *
 * <p>Rule-ID mapping:
 * <ul>
 *   <li><b>FR8</b> — course scheduled exactly once; exam only in available
 *       slots; room capacity respected, room exclusive per slot, every enrolled
 *       student placed in exactly one room.</li>
 *   <li><b>FR9</b> — student conflicts: no two exams in the same slot; no
 *       exams in consecutive slots on the same day; at most two exams per day.</li>
 *   <li><b>OFR1</b> — when {@link SchedulingOptions#isSameBlockAndFloor()} is
 *       enabled, all rooms of one exam are in the same building block and floor.</li>
 * </ul>
 * </p>
 *
 * <p>{@link #validate} is the <em>only</em> method in the entire codebase that
 * is allowed to call {@link Schedule#setValid} (ASM-08).</p>
 *
 * <p>Design Document: Sections 5.2, 9.5, 9.9 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class ConstraintChecker {

    // -------------------------------------------------------------------------
    // canPlace — fast incremental check used by the backtracking engine
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if placing {@code course} in {@code slot} would
     * not violate any hard constraint given the current partial timetable
     * and conflict graph.
     *
     * <p>Rules checked (first failure stops early):
     * <ol>
     *   <li>Slot is available in the exam period (FR8).</li>
     *   <li>No enrolled student already has an exam in {@code slot} (FR9 same-slot).</li>
     *   <li>No enrolled student has an exam in a slot consecutive to {@code slot}
     *       on the same day (FR9 consecutive-slots).</li>
     *   <li>No enrolled student would exceed two exams on {@code slot}'s day
     *       (FR9 too-many-per-day).</li>
     * </ol>
     * </p>
     */
    public boolean canPlace(Course course,
                            TimeSlot slot,
                            PartialTimetable state,
                            ConflictGraph graph) {
        // Rule: slot must be available (FR8)
        if (slot == null || !slot.isAvailable()) return false;

        List<Student> students = course.getEnrolledStudents();
        if (students == null || students.isEmpty()) return false;

        // Defensive null handling — PartialTimetable is a stub and may have null fields
        Map<TimeSlot, List<Course>> coursesIn =
                state != null && state.coursesIn != null ? state.coursesIn : Map.of();
        Map<Course, TimeSlot> slotOf =
                state != null && state.slotOf != null ? state.slotOf : Map.of();
        Map<Student, Map<LocalDate, Integer>> examsPerDay =
                state != null && state.examsPerDay != null ? state.examsPerDay : Map.of();

        for (Student student : students) {

            // FR9 — same slot: check whether any course already in this slot shares this student
            for (Course placed : coursesIn.getOrDefault(slot, List.of())) {
                if (placed.getEnrolledStudents().contains(student)) return false;
            }

            // FR9 — consecutive slots: check all currently placed courses for this student
            for (Map.Entry<Course, TimeSlot> entry : slotOf.entrySet()) {
                Course placedCourse = entry.getKey();
                TimeSlot placedSlot = entry.getValue();
                if (!placedCourse.getEnrolledStudents().contains(student)) continue;
                if (slot.isConsecutiveTo(placedSlot) || placedSlot.isConsecutiveTo(slot)) {
                    return false;
                }
            }

            // FR9 — too many per day: examsPerDay already has the count for placed courses
            Map<LocalDate, Integer> dayCount =
                    examsPerDay.getOrDefault(student, Map.of());
            if (dayCount.getOrDefault(slot.getDate(), 0) >= 2) return false;
        }

        return true;
    }

    // -------------------------------------------------------------------------
    // check — full independent verification of a finished schedule
    // -------------------------------------------------------------------------

    /**
     * Fully validates {@code schedule} against all hard and soft constraints
     * and returns a report listing every violation found.
     *
     * <p>This method never stops early; it always collects all violations so
     * the user can fix multiple problems at once.</p>
     */
    public ValidationReport check(Schedule schedule,
                                   ImportedData data,
                                   SchedulingOptions options) {
        if (schedule == null) throw new IllegalArgumentException("schedule must not be null");
        if (data == null)     throw new IllegalArgumentException("data must not be null");

        ValidationReport report = new ValidationReport();

        checkFR8CourseScheduling(schedule, data, report);
        checkFR8SlotAvailability(schedule, report);
        checkFR8RoomRules(schedule, data, report);
        checkFR9StudentConflicts(schedule, report);
        if (options != null && options.isSameBlockAndFloor()) {
            checkOFR1SameBlockAndFloor(schedule, report);
        }

        return report;
    }

    // -------------------------------------------------------------------------
    // validate
    // -------------------------------------------------------------------------

    /**
     * Calls {@link #check}, sets the schedule's {@code valid} flag via
     * {@link Schedule#setValid}, and returns {@code true} iff no violations
     * were found.
     *
     * <p>This is the <strong>only</strong> place in the entire codebase that
     * may call {@link Schedule#setValid} (ASM-08).</p>
     */
    public boolean validate(Schedule schedule,
                             ImportedData data,
                             SchedulingOptions options) {
        ValidationReport report = check(schedule, data, options);
        schedule.setValid(report.isValid());
        return report.isValid();
    }

    // =========================================================================
    // Private helpers — one method per rule group
    // =========================================================================

    /**
     * FR8: every course in {@code data} must appear exactly once in the schedule.
     */
    private void checkFR8CourseScheduling(Schedule schedule,
                                           ImportedData data,
                                           ValidationReport report) {
        // Count appearances of each course code
        Map<String, Integer> countByCode = new HashMap<>();
        for (Course course : data.courses()) {
            countByCode.put(course.getCourseCode(), 0);
        }
        for (Exam exam : schedule.getExams()) {
            String code = exam.getCourse().getCourseCode();
            countByCode.merge(code, 1, Integer::sum);
        }
        for (Map.Entry<String, Integer> entry : countByCode.entrySet()) {
            String code = entry.getKey();
            int count = entry.getValue();
            if (count == 0) {
                report.add(new Violation("FR8", Messages.fr8CourseMissing(code), code));
            } else if (count > 1) {
                report.add(new Violation("FR8",
                        Messages.fr8CourseScheduledMoreThanOnce(code), code));
            }
        }
    }

    /**
     * FR8: every exam must be placed in an available time slot.
     */
    private void checkFR8SlotAvailability(Schedule schedule, ValidationReport report) {
        for (Exam exam : schedule.getExams()) {
            TimeSlot slot = exam.getTimeSlot();
            if (slot != null && !slot.isAvailable()) {
                String slotDesc = slot.getDate() + " slot " + slot.getSlotIndex();
                report.add(new Violation("FR8",
                        Messages.fr8SlotNotAvailable(slotDesc), slot));
            }
        }
    }

    /**
     * FR8: room capacity, room exclusivity per slot, and every enrolled student
     * placed in exactly one room.
     */
    private void checkFR8RoomRules(Schedule schedule,
                                    ImportedData data,
                                    ValidationReport report) {
        // Room exclusivity: map "roomId@date#slotIndex" → exams that use it
        Map<String, List<Exam>> roomSlotUsage = new HashMap<>();

        for (Exam exam : schedule.getExams()) {
            TimeSlot slot = exam.getTimeSlot();
            String slotDesc = slot != null
                    ? slot.getDate() + " slot " + slot.getSlotIndex()
                    : "<no slot>";

            // Per-assignment checks
            Map<String, Integer> studentRoomCount = new HashMap<>();
            for (ExamAssignment assignment : exam.getAssignments()) {
                Classroom room = assignment.getClassroom();
                int assigned = assignment.getAssignedCount();

                // Room capacity
                if (assigned > room.getCapacity()) {
                    report.add(new Violation("FR8",
                            Messages.fr8CapacityExceeded(
                                    exam.getCourse().getCourseCode(),
                                    room.getRoomId(), assigned, room.getCapacity()),
                            assignment));
                }

                // Accumulate room exclusivity key
                if (slot != null) {
                    String key = room.getRoomId() + "@" + slotDesc;
                    roomSlotUsage.computeIfAbsent(key, k -> new ArrayList<>()).add(exam);
                }

                // Track how many rooms each student appears in for this exam
                for (Student student : assignment.getAssignedStudents()) {
                    studentRoomCount.merge(student.getStudentId(), 1, Integer::sum);
                }
            }

            // Student placed in exactly one room
            for (Student enrolled : exam.getCourse().getEnrolledStudents()) {
                int count = studentRoomCount.getOrDefault(enrolled.getStudentId(), 0);
                if (count != 1) {
                    report.add(new Violation("FR8",
                            Messages.fr8StudentNotInExactlyOneRoom(
                                    enrolled.getStudentId(),
                                    exam.getCourse().getCourseCode()),
                            enrolled));
                }
            }
        }

        // Room exclusivity violations
        for (Map.Entry<String, List<Exam>> entry : roomSlotUsage.entrySet()) {
            if (entry.getValue().size() > 1) {
                String[] parts = entry.getKey().split("@", 2);
                String roomId   = parts[0];
                String slotDesc = parts.length > 1 ? parts[1] : "?";
                report.add(new Violation("FR8",
                        Messages.fr8RoomUsedByMultipleExams(roomId, slotDesc),
                        entry.getKey()));
            }
        }
    }

    /**
     * FR9: same-slot, consecutive-slot and too-many-per-day student conflicts.
     */
    private void checkFR9StudentConflicts(Schedule schedule, ValidationReport report) {
        // Build student-id → List<Exam>
        Map<String, List<Exam>> examsByStudentId = new HashMap<>();
        for (Exam exam : schedule.getExams()) {
            for (ExamAssignment assignment : exam.getAssignments()) {
                for (Student student : assignment.getAssignedStudents()) {
                    examsByStudentId
                            .computeIfAbsent(student.getStudentId(), k -> new ArrayList<>())
                            .add(exam);
                }
            }
        }

        for (Map.Entry<String, List<Exam>> entry : examsByStudentId.entrySet()) {
            String studentId = entry.getKey();
            List<Exam> studentExams = entry.getValue();

            // Group exams by date
            Map<LocalDate, List<Exam>> byDate = new HashMap<>();
            for (Exam exam : studentExams) {
                TimeSlot slot = exam.getTimeSlot();
                if (slot != null && slot.getDate() != null) {
                    byDate.computeIfAbsent(slot.getDate(), k -> new ArrayList<>()).add(exam);
                }
            }

            for (Map.Entry<LocalDate, List<Exam>> dayEntry : byDate.entrySet()) {
                LocalDate date = dayEntry.getKey();
                List<Exam> dayExams = dayEntry.getValue();

                // FR9: same slot — two or more exams with identical slot index on the same day
                Map<Integer, Integer> slotIndexCount = new HashMap<>();
                for (Exam exam : dayExams) {
                    slotIndexCount.merge(exam.getTimeSlot().getSlotIndex(), 1, Integer::sum);
                }
                for (Map.Entry<Integer, Integer> sc : slotIndexCount.entrySet()) {
                    if (sc.getValue() > 1) {
                        String slotDesc = date + " slot " + sc.getKey();
                        report.add(new Violation("FR9",
                                Messages.fr9SameSlot(studentId, slotDesc),
                                studentId));
                    }
                }

                // FR9: consecutive slots
                boolean consecutiveReported = false;
                outer:
                for (int i = 0; i < dayExams.size(); i++) {
                    TimeSlot a = dayExams.get(i).getTimeSlot();
                    for (int j = i + 1; j < dayExams.size(); j++) {
                        TimeSlot b = dayExams.get(j).getTimeSlot();
                        if (a.isConsecutiveTo(b) || b.isConsecutiveTo(a)) {
                            report.add(new Violation("FR9",
                                    Messages.fr9ConsecutiveExams(studentId, date.toString()),
                                    studentId));
                            consecutiveReported = true;
                            break outer;
                        }
                    }
                }

                // FR9: more than two exams per day
                if (dayExams.size() > 2) {
                    report.add(new Violation("FR9",
                            Messages.fr9TooManyExamsPerDay(
                                    studentId, date.toString(), dayExams.size()),
                            studentId));
                }
            }
        }
    }

    /**
     * OFR1: when the same-block-and-floor option is enabled, all rooms of one
     * exam must be in the same building block and floor.
     */
    private void checkOFR1SameBlockAndFloor(Schedule schedule, ValidationReport report) {
        for (Exam exam : schedule.getExams()) {
            List<ExamAssignment> assignments = exam.getAssignments();
            if (assignments.size() <= 1) continue;
            Classroom first = assignments.get(0).getClassroom();
            boolean allSame = assignments.stream()
                    .map(ExamAssignment::getClassroom)
                    .allMatch(room -> first.isSameBlockAndFloor(room));
            if (!allSame) {
                String courseCode = exam.getCourse().getCourseCode();
                report.add(new Violation("OFR1",
                        Messages.oFr1RoomsNotSameBlockAndFloor(courseCode), exam));
            }
        }
    }
}
