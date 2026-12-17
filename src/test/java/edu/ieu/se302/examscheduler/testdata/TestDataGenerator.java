package edu.ieu.se302.examscheduler.testdata;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Generates reproducible test data sets for integration and end-to-end tests.
 *
 * <p>All data is generated with a fixed seed ({@value #SEED}) so the output
 * files are identical on every run. Run the {@link #main} method (or call
 * {@link #generate(Path)}) once to (re)create the files under
 * {@code src/test/resources/data/}.</p>
 *
 * <h2>Data sets</h2>
 * <dl>
 *   <dt>feasible/</dt>
 *   <dd>30 courses, 300 students, 8 classrooms. A core group of 100 students
 *       shares 11 courses; because each student may sit at most 2 exams per
 *       day, those 11 conflict-linked courses need at least 6 days.
 *       Expected result: <em>no valid timetable with 5 exam days</em>;
 *       <em>a valid timetable exists with 10 exam days</em>.</dd>
 *   <dt>infeasible-capacity/</dt>
 *   <dd>One course (HUGE01) is enrolled by 200 students; the largest classroom
 *       holds only 60 seats.  Therefore <em>no timetable is possible for any
 *       number of days</em>.</dd>
 * </dl>
 *
 * <p>Owner: Deniz</p>
 */
public final class TestDataGenerator {

    /** Fixed random seed — do not change, keeps generated files stable. */
    static final long SEED = 42L;

    private TestDataGenerator() {
    }

    // -------------------------------------------------------------------------
    // Entry point
    // -------------------------------------------------------------------------

    /**
     * Re-generates both data sets under {@code src/test/resources/data/}.
     */
    public static void main(String[] args) throws IOException {
        Path dataRoot = Paths.get("src", "test", "resources", "data");
        generate(dataRoot);
        System.out.println("Test data written to " + dataRoot.toAbsolutePath());
    }

    /**
     * Writes both data sets rooted at {@code dataRoot}.
     * Sub-directories are created when they do not yet exist.
     *
     * @param dataRoot parent directory for {@code feasible/} and
     *                 {@code infeasible-capacity/}
     * @throws IOException if a file cannot be written
     */
    public static void generate(Path dataRoot) throws IOException {
        generateFeasible(dataRoot.resolve("feasible"));
        generateInfeasibleCapacity(dataRoot.resolve("infeasible-capacity"));
    }

    // -------------------------------------------------------------------------
    // Feasible data set
    // -------------------------------------------------------------------------

    private static void generateFeasible(Path dir) throws IOException {
        Files.createDirectories(dir);
        Random rng = new Random(SEED);

        // --- Classrooms (8 rooms, largest = 120 seats) ----------------------
        // Capacities are fixed to ensure reproducibility and that the largest
        // course (100 students) always fits into the largest room (120 seats).
        int[] capacities = {30, 40, 50, 60, 70, 80, 100, 120};
        try (PrintWriter pw = writer(dir.resolve("classrooms.txt"))) {
            pw.println("ClassroomID;Capacity");
            for (int i = 0; i < capacities.length; i++) {
                pw.printf("R%02d;%d%n", i + 1, capacities[i]);
            }
        }

        // --- Students -------------------------------------------------------
        // 300 students total: S001..S300
        // Core group: S001..S100 (enrolled in all 11 core courses)
        final int TOTAL_STUDENTS = 300;
        final int CORE_GROUP_SIZE = 100;
        final int CORE_COURSES = 11;
        final int TOTAL_COURSES = 30;

        // Build student ID list
        List<String> allStudentIds = new ArrayList<>();
        for (int i = 1; i <= TOTAL_STUDENTS; i++) {
            allStudentIds.add(String.format("Std_ID_%03d", i));
        }
        List<String> coreStudents = allStudentIds.subList(0, CORE_GROUP_SIZE);
        List<String> otherStudents = allStudentIds.subList(CORE_GROUP_SIZE, TOTAL_STUDENTS);

        // --- Enrollments ----------------------------------------------------
        // Core courses C01..C11: all 100 core students
        // Other courses C12..C30: randomly sampled subsets from other students
        try (PrintWriter pw = writer(dir.resolve("enrollments.txt"))) {
            // Core courses
            for (int c = 1; c <= CORE_COURSES; c++) {
                pw.printf("C%02d%n", c);
                pw.println(toEnrollmentLine(coreStudents));
            }
            // Other 19 courses — each gets 10–25 randomly chosen other students
            for (int c = CORE_COURSES + 1; c <= TOTAL_COURSES; c++) {
                int size = 10 + rng.nextInt(16); // 10..25
                List<String> pool = new ArrayList<>(otherStudents);
                Collections.shuffle(pool, rng);
                List<String> enrolled = pool.subList(0, Math.min(size, pool.size()));
                pw.printf("C%02d%n", c);
                pw.println(toEnrollmentLine(enrolled));
            }
        }
    }

    // -------------------------------------------------------------------------
    // Infeasible-capacity data set
    // -------------------------------------------------------------------------

    private static void generateInfeasibleCapacity(Path dir) throws IOException {
        Files.createDirectories(dir);

        // --- Classrooms: largest holds 60 seats -----------------------------
        try (PrintWriter pw = writer(dir.resolve("classrooms.txt"))) {
            pw.println("ClassroomID;Capacity");
            pw.println("R01;30");
            pw.println("R02;40");
            pw.println("R03;50");
            pw.println("R04;60");
        }

        // --- Students -------------------------------------------------------
        // 200 students enrolled in HUGE01 (> all classroom capacities)
        // A few other courses to make the data set non-trivial
        try (PrintWriter pw = writer(dir.resolve("enrollments.txt"))) {
            // HUGE01: 200 students — no room can hold this
            List<String> bigGroup = new ArrayList<>();
            for (int i = 1; i <= 200; i++) {
                bigGroup.add(String.format("Std_ID_%03d", i));
            }
            pw.println("HUGE01");
            pw.println(toEnrollmentLine(bigGroup));

            // A normal-sized course for completeness
            List<String> smallGroup = new ArrayList<>();
            for (int i = 201; i <= 220; i++) {
                smallGroup.add(String.format("Std_ID_%03d", i));
            }
            pw.println("SMALL01");
            pw.println(toEnrollmentLine(smallGroup));
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /**
     * Formats a list of student IDs in the enrollment file format:
     * {@code ['Std_ID_001', 'Std_ID_002', ...]}
     */
    static String toEnrollmentLine(List<String> studentIds) {
        String inner = studentIds.stream()
                .map(id -> "'" + id + "'")
                .collect(Collectors.joining(", "));
        return "[" + inner + "]";
    }

    private static PrintWriter writer(Path path) throws IOException {
        return new PrintWriter(Files.newBufferedWriter(path, StandardCharsets.UTF_8));
    }
}
