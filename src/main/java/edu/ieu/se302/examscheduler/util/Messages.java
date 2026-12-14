package edu.ieu.se302.examscheduler.util;

/**
 * Central repository for all user-facing English strings in AESS.
 *
 * <p>Static constants are used for fixed texts. Static methods are used for
 * messages that contain runtime-supplied placeholders (file name, line number,
 * etc.). Callers must not hard-code any user-visible string outside this
 * class.</p>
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
    // Hard-rule violation messages (one per rule)
    // -------------------------------------------------------------------------

    /**
     * FR8 violation: a student has two exams scheduled consecutively on the same day.
     *
     * @param studentId the affected student
     * @param date      the date on which consecutive exams occur (e.g. "2026-01-15")
     * @return formatted violation message
     */
    public static String fr8ConsecutiveExams(String studentId, String date) {
        return String.format(
                "FR8: Student '%s' has consecutive exams on %s.", studentId, date);
    }

    /**
     * FR9 violation: a student is enrolled in more than two exams on the same day.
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

    /**
     * Violation: a classroom's seating capacity is exceeded by the enrolled course.
     *
     * @param courseCode the course that overflows the room
     * @param roomId     the assigned classroom
     * @param enrolled   number of enrolled students
     * @param capacity   maximum seats in the room
     * @return formatted violation message
     */
    public static String capacityExceeded(String courseCode, String roomId,
                                          int enrolled, int capacity) {
        return String.format(
                "Capacity exceeded: course '%s' has %d students but room '%s' holds only %d.",
                courseCode, enrolled, roomId, capacity);
    }

    /**
     * Violation: a course appears more than once in the schedule.
     *
     * @param courseCode the duplicated course
     * @return formatted violation message
     */
    public static String courseScheduledMoreThanOnce(String courseCode) {
        return String.format(
                "Course '%s' is scheduled more than once in the timetable.", courseCode);
    }

    /**
     * Violation: a time slot that was marked as unavailable has been used.
     *
     * @param slotDescription human-readable description of the unavailable slot
     * @return formatted violation message
     */
    public static String slotNotAvailable(String slotDescription) {
        return String.format(
                "Time slot '%s' is marked as unavailable but has been assigned an exam.",
                slotDescription);
    }
}
