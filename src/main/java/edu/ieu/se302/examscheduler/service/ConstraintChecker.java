package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;
import edu.ieu.se302.examscheduler.util.Identifiers;
import edu.ieu.se302.examscheduler.util.Messages;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        if (course == null || slot == null || !slot.isAvailable()
                || slot.getDate() == null || slot.getStartTime() == null) return false;

        List<Student> students = course.getEnrolledStudents();
        if (students == null || students.isEmpty()) return false;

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
                if (slot.overlapsWith(placedSlot) || slot.isConsecutiveTo(placedSlot) || placedSlot.isConsecutiveTo(slot)) {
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

        for (Exam exam : schedule.getExams()) {
            if (exam == null || exam.getCourse() == null || !Identifiers.valid(exam.getCourse().getCourseCode())
                    || exam.getCourse().getEnrolledStudents().stream().anyMatch(ConstraintChecker::invalidStudent)
                    || exam.getAssignments().stream().anyMatch(a -> a == null || a.getClassroom() == null
                    || !Identifiers.valid(a.getClassroom().getRoomId())
                    || a.getAssignedStudents().stream().anyMatch(ConstraintChecker::invalidStudent))) {
                report.add(new Violation("FR8", "Incomplete exam or invalid course, classroom or student ID.", schedule));
                return report;
            }
        }
        checkFR8CourseScheduling(schedule, data, report);
        checkFR8SlotValidity(schedule, report);
        checkFR8RoomRules(schedule, data, report);
        checkFR9StudentConflicts(schedule, report);
        if (options != null && options.isSameBlockAndFloor()) {
            checkOFR1SameBlockAndFloor(schedule, report);
        }

        return report;
    }

    private static boolean invalidStudent(Student student) {
        return student == null || !Identifiers.valid(student.getStudentId());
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
     * FR8: every course in {@code data} must appear exactly once in the schedule,
     * and every course in the schedule must be present in {@code data}.
     */
    private void checkFR8CourseScheduling(Schedule schedule,
                                           ImportedData data,
                                           ValidationReport report) {
        // Count appearances of each imported course code
        Map<String, Integer> countByCode = new HashMap<>();
        for (Course course : data.courses()) {
            countByCode.put(course.getCourseCode(), 0);
        }
        for (Exam exam : schedule.getExams()) {
            String code = exam.getCourse().getCourseCode();
            if (!countByCode.containsKey(code)) {
                // Course in schedule but not in ImportedData (A01)
                report.add(new Violation("FR8", Messages.fr8CourseNotInData(code), code));
            } else {
                countByCode.merge(code, 1, Integer::sum);
            }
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
     * FR8: every exam must be placed in a non-null, available slot that belongs
     * to the schedule's exam period and falls within the period's date range (A01).
     */
    private void checkFR8SlotValidity(Schedule schedule, ValidationReport report) {
        ExamPeriod period = schedule.getExamPeriod();
        List<String> errors = SchedulerEngine.periodErrors(period, () -> false);
        for (String error : errors) report.add(new Violation("FR8", error, schedule));
        if (!errors.isEmpty()) return;

        Set<String> configuredKeys = new HashSet<>();
        for (TimeSlot configured : period.getAllAvailableSlots()) configuredKeys.add(slotKey(configured));
        for (TimeSlot blocked : period.getUnavailableSlots()) configuredKeys.remove(slotKey(blocked));
        LocalDate periodStart = period.getStartDate();
        int numDays = period.getNumberOfDays();

        for (Exam exam : schedule.getExams()) {
            String courseCode = exam.getCourse() != null ? exam.getCourse().getCourseCode() : "<null>";
            TimeSlot slot = exam.getTimeSlot();

            // A01: null slot
            if (slot == null || slot.getDate() == null || slot.getStartTime() == null) {
                report.add(new Violation("FR8", Messages.fr8NullSlot(courseCode), exam));
                continue;
            }

            // A01: slot marked unavailable
            if (!slot.isAvailable()) {
                String slotDesc = slot.getDate() + " slot " + slot.getSlotIndex();
                report.add(new Violation("FR8", Messages.fr8SlotNotAvailable(slotDesc), slot));
            }

            // A01: date outside the period
            long offset = slot.getDate().toEpochDay() - periodStart.toEpochDay();
            if (offset < 0 || offset >= numDays) {
                report.add(new Violation("FR8",
                        Messages.fr8SlotOutsidePeriod(courseCode, slot.getDate().toString()), slot));
            } else if (!configuredKeys.contains(slotKey(slot))) {
                report.add(new Violation("FR8", Messages.fr8SlotNotInPeriod(courseCode,
                        slot.getDate() + " " + slot.getStartTime()), slot));
            }
        }
    }

    private static String slotKey(TimeSlot s) {
        return s.getDate() + "|" + s.getSlotIndex() + "|" + s.getStartTime();
    }

    /**
     * FR8: room capacity (using imported capacity), classroom in ImportedData,
     * room exclusivity by real time interval, and roster equality in both
     * directions (A01).
     */
    private void checkFR8RoomRules(Schedule schedule,
                                    ImportedData data,
                                    ValidationReport report) {
        // Build a lookup from roomId → imported Classroom (A01: use imported capacity)
        Map<String, Course> importedCourses = new HashMap<>();
        for (Course course : data.courses()) importedCourses.put(course.getCourseCode(), course);
        Map<String, Classroom> importedRooms = new HashMap<>();
        for (Classroom r : data.classrooms()) {
            if (r.getRoomId() != null) importedRooms.put(r.getRoomId(), r);
        }

        // For room-exclusivity by time interval: roomId+date → list of exams
        Map<String, List<Exam>> roomDateExams = new HashMap<>();

        for (Exam exam : schedule.getExams()) {
            TimeSlot slot = exam.getTimeSlot();
            String courseCode = exam.getCourse() != null ? exam.getCourse().getCourseCode() : "<null>";

            // Enrolled students set (for roster reverse check, A01)
            Course original = importedCourses.get(courseCode);
            if (original == null) continue; // Reported by the course membership check.
            Set<String> enrolledIds = new HashSet<>();
            for (Student student : original.getEnrolledStudents()) enrolledIds.add(student.getStudentId());
            List<Student> roster = exam.getCourse().getEnrolledStudents();
            if (roster.size() != enrolledIds.size()
                    || !new HashSet<>(roster).equals(new HashSet<>(original.getEnrolledStudents()))) {
                report.add(new Violation("FR8", "Enrollment differs from the import for " + courseCode, exam));
            }

            Map<String, Integer> studentRoomCount = new HashMap<>();
            for (ExamAssignment assignment : exam.getAssignments()) {
                Classroom room = assignment.getClassroom();
                int assigned = assignment.getAssignedCount();

                // A01: classroom must be in ImportedData
                Classroom imported = importedRooms.get(room.getRoomId());
                if (imported != null && (room.getCapacity() != imported.getCapacity()
                        || room.getFloor() != imported.getFloor()
                        || !java.util.Objects.equals(room.getBuildingBlock(), imported.getBuildingBlock()))) {
                    report.add(new Violation("FR8", "Classroom details differ for " + room.getRoomId(), room));
                }
                if (imported == null) {
                    report.add(new Violation("FR8",
                            Messages.fr8ClassroomNotInData(room.getRoomId(), courseCode),
                            assignment));
                }

                // A01: use the imported classroom's capacity (not the assignment's object)
                int capacity = imported != null ? imported.getCapacity() : room.getCapacity();
                if (assigned == 0 || capacity <= 0) {
                    report.add(new Violation("FR8", "Empty or invalid classroom assignment.", assignment));
                }
                if (assigned > capacity) {
                    report.add(new Violation("FR8",
                            Messages.fr8CapacityExceeded(courseCode, room.getRoomId(), assigned, capacity),
                            assignment));
                }

                // Accumulate room+date for interval-based exclusivity check (A01)
                if (slot != null && slot.getDate() != null) {
                    String key = room.getRoomId() + "|" + slot.getDate();
                    roomDateExams.computeIfAbsent(key, k -> new ArrayList<>()).add(exam);
                }

                // Track per-exam student-room assignments
                for (Student student : assignment.getAssignedStudents()) {
                    studentRoomCount.merge(student.getStudentId(), 1, Integer::sum);
                    // A01: student seated but not enrolled
                    if (!enrolledIds.contains(student.getStudentId())) {
                        report.add(new Violation("FR8",
                                Messages.fr8StudentSeatedButNotEnrolled(
                                        student.getStudentId(), courseCode),
                                student));
                    }
                }
            }

            // A01: every enrolled student placed in exactly one room
            for (Student enrolled : original.getEnrolledStudents()) {
                int count = studentRoomCount.getOrDefault(enrolled.getStudentId(), 0);
                if (count != 1) {
                    report.add(new Violation("FR8",
                            Messages.fr8StudentNotInExactlyOneRoom(
                                    enrolled.getStudentId(), courseCode),
                            enrolled));
                }
            }
        }

        // A01: Room exclusivity by real time interval — check every pair in the same room+day
        for (Map.Entry<String, List<Exam>> entry : roomDateExams.entrySet()) {
            List<Exam> examsInRoom = entry.getValue();
            if (examsInRoom.size() <= 1) continue;
            String roomId = entry.getKey().split("\\|", 2)[0];
            String date   = entry.getKey().split("\\|", 2).length > 1 ? entry.getKey().split("\\|", 2)[1] : "?";
            for (int i = 0; i < examsInRoom.size(); i++) {
                for (int j = i + 1; j < examsInRoom.size(); j++) {
                    TimeSlot a = examsInRoom.get(i).getTimeSlot();
                    TimeSlot b = examsInRoom.get(j).getTimeSlot();
                    if (a != null && b != null && a.overlapsWith(b)) {
                        // overlapping intervals → both same-slot and near-miss cases
                        if (a.getSlotIndex() == b.getSlotIndex()) {
                            // existing same-slot key message
                            String slotDesc = date + " slot " + a.getSlotIndex();
                            report.add(new Violation("FR8",
                                    Messages.fr8RoomUsedByMultipleExams(roomId, slotDesc),
                                    entry.getKey()));
                        } else {
                            // overlapping but different indices (e.g. 09:00 and 10:00)
                            report.add(new Violation("FR8",
                                    Messages.fr8RoomUsedByOverlappingExams(roomId, date,
                                            a.getStartTime().toString(),
                                            b.getStartTime().toString()),
                                    entry.getKey()));
                        }
                    }
                }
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

                // FR9: overlapping time intervals on the same day (A01 — real-interval check)
                // This supersedes the old same-slot-index check; it also catches the case
                // where slot indices differ but the 120-minute windows overlap.
                for (int i = 0; i < dayExams.size(); i++) {
                    TimeSlot a = dayExams.get(i).getTimeSlot();
                    for (int j = i + 1; j < dayExams.size(); j++) {
                        TimeSlot b = dayExams.get(j).getTimeSlot();
                        if (a != null && b != null && a.overlapsWith(b)) {
                            if (a.getSlotIndex() == b.getSlotIndex()) {
                                // classic same-slot message
                                String slotDesc = date + " slot " + a.getSlotIndex();
                                report.add(new Violation("FR9",
                                        Messages.fr9SameSlot(studentId, slotDesc), studentId));
                            } else {
                                // different indices but overlapping windows
                                report.add(new Violation("FR9",
                                        Messages.fr9OverlappingIntervals(studentId,
                                                date.toString(),
                                                a.getStartTime().toString(),
                                                b.getStartTime().toString()),
                                        studentId));
                            }
                        }
                    }
                }

                // FR9: consecutive slots (kept as a separate rule per audit)
                outer:
                for (int i = 0; i < dayExams.size(); i++) {
                    TimeSlot a = dayExams.get(i).getTimeSlot();
                    for (int j = i + 1; j < dayExams.size(); j++) {
                        TimeSlot b = dayExams.get(j).getTimeSlot();
                        if (a.isConsecutiveTo(b) || b.isConsecutiveTo(a)) {
                            report.add(new Violation("FR9",
                                    Messages.fr9ConsecutiveExams(studentId, date.toString()),
                                    studentId));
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
