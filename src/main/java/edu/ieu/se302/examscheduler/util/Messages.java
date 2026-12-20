package edu.ieu.se302.examscheduler.util;

/**
 * Central repository for all user-facing English strings in AESS.
 *
 * <p>Static constants are used for fixed texts. Static methods are used for
 * messages that contain runtime-supplied placeholders (file name, line number,
 * etc.). Callers must not hard-code any user-visible string outside this
 * class.</p>
 *
 * <p>Rule-ID mapping (from the submitted SRS):
 * <ul>
 *   <li><b>FR8</b> — course scheduled exactly once; exam only in available
 *       slots; room capacity respected, room exclusive per slot, every enrolled
 *       student placed in exactly one room.</li>
 *   <li><b>FR9</b> — student conflicts: no student has two exams in the same
 *       slot; no student has exams in consecutive slots on the same day; no
 *       student has more than two exams on one day.</li>
 *   <li><b>OFR1</b> — when enabled, all rooms used by one exam are in the same
 *       building block and floor.</li>
 * </ul>
 * </p>
 *
 * <p>Owner: Deniz</p>
 */
public final class Messages {

    private Messages() {
        // utility class
    }

    // -------------------------------------------------------------------------
    // Application title
    // -------------------------------------------------------------------------

    /** Main window title. */
    public static final String APP_TITLE =
            "Automated Exam Scheduling System (AESS)";

    // -------------------------------------------------------------------------
    // Import / file errors
    // -------------------------------------------------------------------------

    /**
     * Error shown when a data file cannot be parsed.
     *
     * @param fileName name or path of the file
     * @param line     1-based line number where the error was detected
     * @param detail   description of the specific format violation
     * @return formatted error string
     */
    public static String importError(String fileName, int line, String detail) {
        return String.format("Import error in '%s' at line %d: %s", fileName, line, detail);
    }

    /**
     * Error shown when a file does not conform to the expected format at all.
     *
     * @param fileName name or path of the rejected file
     * @return formatted error string
     */
    public static String invalidFileFormat(String fileName) {
        return String.format("'%s' is not a valid AESS data file.", fileName);
    }

    /** Shown to the user after an all-or-nothing import failure. */
    public static final String IMPORT_FAILED =
            "The file was rejected. The previous data has been kept.";

    // -------------------------------------------------------------------------
    // Unknown reference errors
    // -------------------------------------------------------------------------

    /**
     * Error shown when an enrolment file references a student ID that does not
     * appear in the student reference list.
     *
     * @param studentId the unrecognised student ID
     * @return formatted error string
     */
    public static String unknownStudentId(String studentId) {
        return String.format("Unknown student ID '%s': not found in the student reference list.",
                studentId);
    }

    /**
     * Error shown when an enrolment file references a course code that does not
     * appear in the course reference list.
     *
     * @param courseId the unrecognised course code
     * @return formatted error string
     */
    public static String unknownCourseId(String courseId) {
        return String.format("Unknown course code '%s': not found in the course reference list.",
                courseId);
    }

    // -------------------------------------------------------------------------
    // Data-quality errors
    // -------------------------------------------------------------------------

    /**
     * Warning shown when a course has no enrolled students (would be skipped
     * during scheduling).
     *
     * @param courseCode the empty course's code
     * @return formatted warning string
     */
    public static String emptyCourse(String courseCode) {
        return String.format("Course '%s' has no enrolled students and will be skipped.", courseCode);
    }

    // -------------------------------------------------------------------------
    // Scheduling outcome messages
    // -------------------------------------------------------------------------

    /** Shown when the scheduler exhausts the search space without finding a timetable. */
    public static final String NO_VALID_TIMETABLE =
            "No valid timetable was found for the selected exam period.";

    /**
     * Shown when no valid timetable is found, with a suggestion to extend the period.
     */
    public static final String NO_VALID_TIMETABLE_SUGGEST_EXTEND =
            "No valid timetable was found. Consider extending the exam period and trying again.";

    /** Shown when the backtracking search stops because a node or time limit was reached. */
    public static final String SEARCH_LIMIT_REACHED =
            "The search limit was reached before a complete timetable could be found. "
            + "Try relaxing constraints or extending the exam period.";

    // -------------------------------------------------------------------------
    // Save / load errors
    // -------------------------------------------------------------------------

    /**
     * Error shown when a schedule file cannot be saved.
     *
     * @param detail cause or path information
     * @return formatted error string
     */
    public static String saveError(String detail) {
        return String.format("Failed to save the timetable: %s", detail);
    }

    /**
     * Error shown when a schedule file cannot be loaded.
     *
     * @param detail cause or path information
     * @return formatted error string
     */
    public static String loadError(String detail) {
        return String.format("Failed to load the timetable: %s", detail);
    }

    // -------------------------------------------------------------------------
    // FR8 violation messages
    // FR8: course scheduled exactly once; available slots only; room capacity,
    //      room exclusivity, student-room assignment
    // -------------------------------------------------------------------------

    /**
     * FR8 violation: a course is not present in the schedule at all.
     *
     * @param courseCode the missing course
     * @return formatted violation message
     */
    public static String fr8CourseMissing(String courseCode) {
        return String.format("FR8: Course '%s' is not scheduled.", courseCode);
    }

    /**
     * FR8 violation: a course appears more than once in the schedule.
     *
     * @param courseCode the duplicated course
     * @return formatted violation message
     */
    public static String fr8CourseScheduledMoreThanOnce(String courseCode) {
        return String.format(
                "FR8: Course '%s' is scheduled more than once in the timetable.", courseCode);
    }

    /**
     * FR8 violation: an exam is placed in a time slot that was marked unavailable.
     *
     * @param slotDescription human-readable description of the unavailable slot
     * @return formatted violation message
     */
    public static String fr8SlotNotAvailable(String slotDescription) {
        return String.format(
                "FR8: Time slot '%s' is marked as unavailable but has been assigned an exam.",
                slotDescription);
    }

    /**
     * FR8 violation: a classroom's seating capacity is exceeded.
     *
     * @param courseCode the course that overflows the room
     * @param roomId     the assigned classroom
     * @param enrolled   number of enrolled students assigned to that room
     * @param capacity   maximum seats in the room
     * @return formatted violation message
     */
    public static String fr8CapacityExceeded(String courseCode, String roomId,
                                              int enrolled, int capacity) {
        return String.format(
                "FR8: Course '%s' has %d students in room '%s' which holds only %d.",
                courseCode, enrolled, roomId, capacity);
    }

    /**
     * FR8 violation: a room is used by more than one exam in the same time slot.
     *
     * @param roomId          the doubly-booked room
     * @param slotDescription human-readable slot description
     * @return formatted violation message
     */
    public static String fr8RoomUsedByMultipleExams(String roomId, String slotDescription) {
        return String.format(
                "FR8: Room '%s' is assigned to more than one exam in slot '%s'.",
                roomId, slotDescription);
    }

    /**
     * FR8 violation: an enrolled student is not placed in exactly one room for their exam.
     *
     * @param studentId  the affected student
     * @param courseCode the course whose exam was not properly assigned
     * @return formatted violation message
     */
    public static String fr8StudentNotInExactlyOneRoom(String studentId, String courseCode) {
        return String.format(
                "FR8: Student '%s' is not placed in exactly one room for exam '%s'.",
                studentId, courseCode);
    }

    // -------------------------------------------------------------------------
    // FR9 violation messages
    // FR9: student conflicts — same slot, consecutive slots, more than 2 per day
    // -------------------------------------------------------------------------

    /**
     * FR9 violation: a student has two exams in the same time slot.
     *
     * @param studentId       the affected student
     * @param slotDescription human-readable slot description
     * @return formatted violation message
     */
    public static String fr9SameSlot(String studentId, String slotDescription) {
        return String.format(
                "FR9: Student '%s' has two exams in slot '%s'.", studentId, slotDescription);
    }

    /**
     * FR9 violation: a student has exams in consecutive slots on the same day.
     *
     * @param studentId the affected student
     * @param date      the date on which the consecutive slots occur (e.g. "2026-01-15")
     * @return formatted violation message
     */
    public static String fr9ConsecutiveExams(String studentId, String date) {
        return String.format(
                "FR9: Student '%s' has exams in consecutive slots on %s.", studentId, date);
    }

    /**
     * FR9 violation: a student has more than two exams on the same day.
     *
     * @param studentId the affected student
     * @param date      the date on which the violation occurs
     * @param count     the actual number of exams on that day
     * @return formatted violation message
     */
    public static String fr9TooManyExamsPerDay(String studentId, String date, int count) {
        return String.format(
                "FR9: Student '%s' has %d exams on %s (maximum is 2).", studentId, count, date);
    }

    // -------------------------------------------------------------------------
    // OFR1 violation message
    // OFR1: all rooms of one exam in the same building block and floor
    // -------------------------------------------------------------------------

    /**
     * OFR1 violation: when the same-block-and-floor option is enabled, the rooms
     * assigned to an exam are not all in the same block and floor.
     *
     * @param courseCode the course whose rooms span multiple blocks or floors
     * @return formatted violation message
     */
    public static String oFr1RoomsNotSameBlockAndFloor(String courseCode) {
        return String.format(
                "OFR1: Rooms assigned to exam '%s' are not all in the same building block and floor.",
                courseCode);
    }

    // -------------------------------------------------------------------------
    // A01 — additional FR8 violation messages
    // -------------------------------------------------------------------------

    public static String fr8NullSlot(String courseCode) {
        return String.format("FR8: Exam for course '%s' has no assigned time slot (null).", courseCode);
    }

    public static String fr8SlotOutsidePeriod(String courseCode, String date) {
        return String.format(
                "FR8: Exam for course '%s' is placed on %s which is outside the exam period.", courseCode, date);
    }

    public static String fr8SlotNotInPeriod(String courseCode, String slotDesc) {
        return String.format(
                "FR8: Exam for course '%s' uses slot '%s' which is not a configured slot of the exam period.",
                courseCode, slotDesc);
    }

    public static String fr8CourseNotInData(String courseCode) {
        return String.format(
                "FR8: Exam references course '%s' which is not present in the imported data.", courseCode);
    }

    public static String fr8ClassroomNotInData(String roomId, String courseCode) {
        return String.format(
                "FR8: Exam for course '%s' is assigned to room '%s' which is not in the imported data.",
                courseCode, roomId);
    }

    public static String fr8StudentSeatedButNotEnrolled(String studentId, String courseCode) {
        return String.format(
                "FR8: Student '%s' is seated in exam '%s' but is not enrolled in that course.", studentId, courseCode);
    }

    public static String fr8RoomUsedByOverlappingExams(String roomId, String date,
                                                        String time1, String time2) {
        return String.format(
                "FR8: Room '%s' is used by two overlapping exams on %s: %s and %s.",
                roomId, date, time1, time2);
    }

    public static String fr9OverlappingIntervals(String studentId, String date,
                                                  String time1, String time2) {
        return String.format(
                "FR9: Student '%s' has overlapping exams on %s: %s and %s overlap within 120 minutes.",
                studentId, date, time1, time2);
    }

    // -------------------------------------------------------------------------
    // A02 — overlapping slots in period
    // -------------------------------------------------------------------------

    public static String overlappingSlotsInPeriod(java.time.LocalDate date,
                                                   java.time.LocalTime t1,
                                                   java.time.LocalTime t2) {
        return String.format(
                "The exam period has overlapping slots on %s: %s and %s both overlap with 120-minute exams. "
                + "Slots on the same day must be at least 120 minutes apart.",
                date, t1, t2);
    }
}
