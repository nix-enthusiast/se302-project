package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Exam;
import edu.ieu.se302.examscheduler.model.ExamAssignment;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Schedule;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Core backtracking scheduler that generates valid exam timetables.
 *
 * <p>Pipeline of {@link #generate} (Design Document 9.7):</p>
 * <ol>
 *   <li>list the available slots of the period in chronological order (9.4);</li>
 *   <li>build the conflict graph (9.3);</li>
 *   <li>run the cheap pre-checks that can <em>prove</em> infeasibility (9.8a);</li>
 *   <li>depth-first search with the "fewest options first" rule: at each node
 *       the unplaced course with the fewest feasible slots is placed next,
 *       trying its slots chronologically and backtracking on dead ends. A slot
 *       is feasible when the student rules hold and {@link RoomAssigner} can
 *       seat every course of that slot;</li>
 *   <li>stop at the first complete timetable, or when the node/time limit of
 *       {@link SchedulingOptions} is hit, or when the caller cancels.</li>
 * </ol>
 *
 * <p>The student rules of Algorithm 9.5 (no overlap, no consecutive slots,
 * at most two exams a day) are tracked incrementally with counters, so a
 * feasibility test is O(1). {@link ConstraintChecker#canPlace} scans every
 * placed course for every student, which made it about 97&nbsp;% of the run
 * time when it was called at every node, so the search does not call it by
 * default; unit tests switch it on with {@link #setCrossCheckPlacements} to
 * prove that the counters and the checker agree. A finished candidate is
 * always run through {@link ConstraintChecker#check} before it is returned,
 * so an engine bug can never surface as an invalid timetable. The returned
 * schedule is still only a <em>candidate</em>: its {@code valid} flag is left
 * {@code false} and must be set by {@link ConstraintChecker#validate}
 * (ASM-08).</p>
 *
 * <p>If the period has no slot configured on any of its days, the engine
 * fills it with the default slots ({@link #fillDefaultSlotsIfEmpty}).</p>
 *
 * <p>Instances hold no per-run state, so one engine can be reused, also from
 * a background thread.</p>
 *
 * <p>Design Document: Sections 5.2, 9.7, 9.8, 9.10 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class SchedulerEngine {

    /** Default first slot start on weekdays (09:00–19:00 window). */
    static final LocalTime WEEKDAY_START = LocalTime.of(9, 0);
    /** Default end of the exam window on weekdays. */
    static final LocalTime WEEKDAY_END = LocalTime.of(19, 0);
    /** Default first slot start on weekends (10:00–18:00 window). */
    static final LocalTime WEEKEND_START = LocalTime.of(10, 0);
    /** Default end of the exam window on weekends. */
    static final LocalTime WEEKEND_END = LocalTime.of(18, 0);

    /** The room-feasibility cache is cleared when it grows beyond this size. */
    private static final int ROOM_CACHE_LIMIT = 200_000;

    /** How many examples a pre-check finding lists before summarising. */
    private static final int MAX_LISTED = 3;

    private final ConflictGraphBuilder graphBuilder;
    private final RoomAssigner roomAssigner;
    private final ConstraintChecker constraintChecker;

    /** If true, every placement is also confirmed with ConstraintChecker.canPlace (slow). */
    private boolean crossCheckPlacements = false;

    /**
     * Creates a SchedulerEngine with its required collaborators.
     *
     * @param gb conflict-graph builder
     * @param ra room assigner
     * @param cc constraint checker
     */
    public SchedulerEngine(ConflictGraphBuilder gb,
                           RoomAssigner ra,
                           ConstraintChecker cc) {
        this.graphBuilder = gb != null ? gb : new ConflictGraphBuilder();
        this.roomAssigner = ra != null ? ra : new RoomAssigner();
        this.constraintChecker = cc != null ? cc : new ConstraintChecker();
    }

    /**
     * Test hook: when {@code true}, every placement is additionally confirmed
     * with {@link ConstraintChecker#canPlace}, and a disagreement with the
     * engine's own counters throws an {@link IllegalStateException}. Off by
     * default because canPlace is slow on large data.
     */
    void setCrossCheckPlacements(boolean on) {
        this.crossCheckPlacements = on;
    }

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Runs the main scheduling search and returns a result object describing
     * the outcome (success, infeasibility, timeout, or cancellation).
     *
     * <p>On success {@code result.candidate} holds a complete timetable whose
     * valid flag is still {@code false}; the caller validates it with
     * {@link ConstraintChecker#validate}. On failure {@code candidate} is
     * {@code null}, so no invalid or partial timetable can be shown (FR18);
     * {@code unscheduledCourses} and {@code reasons} explain the failure.</p>
     *
     * @param data      imported domain data
     * @param period    exam period to schedule within
     * @param options   search and optimisation options ({@code null}: defaults)
     * @param cancelled supplier polled to allow early cancellation
     *                  ({@code null}: never cancelled)
     */
    public SchedulingResult generate(ImportedData data,
                                     ExamPeriod period,
                                     SchedulingOptions options,
                                     BooleanSupplier cancelled) {
        requireInputs(data, period);
        SchedulingOptions opts = options != null ? options : new SchedulingOptions();
        Budget budget = new Budget(opts, cancelled);
        FeasibilityReport invalid = preparePeriod(period, budget);
        if (budget.getAsBoolean()) return budget.failure();
        if (invalid != null) {
            return failure(SchedulingResult.FailureKind.SEARCH_COMPLETED_NO_RESULT,
                    new ArrayList<>(data.courses()), invalid.findings, invalid);
        }
        List<TimeSlot> slots = availableSlots(period);
        ConflictGraph graph = graphBuilder.build(data.courses(), budget);
        if (budget.getAsBoolean()) return budget.failure();
        PreCheck pre = runPreCheck(data, period, opts, graph, slots, budget);
        if (budget.getAsBoolean()) return budget.failure();
        if (pre.report.provenInfeasible) {
            return failure(SchedulingResult.FailureKind.PROVEN_INFEASIBLE,
                    new ArrayList<>(pre.involved), pre.report.findings, pre.report);
        }

        Search search = new Search(data, period, opts, graph, slots, budget, false, 0);
        Outcome outcome = search.run();
        if (outcome == Outcome.FOUND) {
            Schedule candidate = search.buildSchedule();
            ValidationReport selfCheck = constraintChecker.check(candidate, data, opts);
            if (budget.getAsBoolean()) return budget.failure();
            if (!selfCheck.isValid()) {
                // Must never happen; never hand out an invalid timetable (FR18).
                List<String> details = new ArrayList<>();
                details.add("Internal error: the generated timetable failed the final check ("
                        + selfCheck.summary() + "). Please report this as a bug.");
                for (Violation v : selfCheck.getViolations()) {
                    if (details.size() > 1 + MAX_LISTED) break;
                    details.add(v.toString());
                }
                return failure(SchedulingResult.FailureKind.SEARCH_COMPLETED_NO_RESULT,
                        new ArrayList<>(), details, pre.report);
            }
            SchedulingResult r = new SchedulingResult();
            r.status = SchedulingResult.Status.SUCCESS;
            r.candidate = candidate;
            r.failureKind = null;
            r.unscheduledCourses = new ArrayList<>();
            r.reasons = new ArrayList<>();
            r.feasibility = pre.report;
            return r;
        }
        return searchFailure(outcome, search, pre.report);
    }

    /**
     * Runs a lightweight feasibility check before the full search.
     *
     * <p>Each check is a necessary condition (Algorithm 9.8a); if one fails,
     * no valid timetable exists for this period whatever method is used:</p>
     * <ul>
     *   <li>P0 — the period has at least one available slot;</li>
     *   <li>P1 — no course is larger than all rooms together (with OFR1:
     *       than the largest building-block/floor group);</li>
     *   <li>P2 — all slots together offer enough seats;</li>
     *   <li>P3 — no student takes more exams than the period allows
     *       (at most two a day, never in consecutive slots);</li>
     *   <li>P4 — a group of pairwise conflicting courses (greedy clique)
     *       fits into the pairwise non-consecutive slots of the period.</li>
     * </ul>
     * <p>If the period has no slots configured at all, the default slots are
     * filled in first ({@link #fillDefaultSlotsIfEmpty}).</p>
     */
    public FeasibilityReport preCheck(ImportedData data,
                                      ExamPeriod period,
                                      SchedulingOptions options) {
        requireInputs(data, period);
        SchedulingOptions opts = options != null ? options : new SchedulingOptions();
        FeasibilityReport invalid = preparePeriod(period, () -> false);
        if (invalid != null) return invalid;
        List<TimeSlot> slots = availableSlots(period);
        ConflictGraph graph = graphBuilder.build(data.courses());
        return runPreCheck(data, period, opts, graph, slots, () -> false).report;
    }

    /**
     * Searches for up to {@code maxAlternatives} distinct valid schedules
     * (OFR3, Design Document 9.10). Two alternatives differ in the slot of at
     * least one course. Every returned schedule has been validated by
     * {@link ConstraintChecker#validate}.
     *
     * <p>{@code exhaustive} is {@code true} only if the whole search space was
     * explored without hitting a limit, i.e. no further alternative exists.</p>
     *
     * @param maxAlternatives maximum number of alternatives to return
     * @param cancelled       supplier polled to allow early cancellation
     */
    public AlternativeSearchResult generateAlternatives(ImportedData data,
                                                        ExamPeriod period,
                                                        SchedulingOptions options,
                                                        int maxAlternatives,
                                                        BooleanSupplier cancelled) {
        requireInputs(data, period);
        SchedulingOptions opts = options != null ? options : new SchedulingOptions();
        AlternativeSearchResult result = new AlternativeSearchResult();
        result.alternatives = new ArrayList<>();
        if (maxAlternatives <= 0) return result;

        Budget budget = new Budget(opts, cancelled);
        FeasibilityReport invalid = preparePeriod(period, budget);
        if (budget.getAsBoolean()) return result;
        if (invalid != null) {
            result.inputErrors = invalid.findings;
            return result;
        }
        List<TimeSlot> slots = availableSlots(period);
        ConflictGraph graph = graphBuilder.build(data.courses(), budget);
        if (budget.getAsBoolean()) return result;
        PreCheck pre = runPreCheck(data, period, opts, graph, slots, budget);
        if (budget.getAsBoolean()) return result;
        if (pre.report.provenInfeasible) {
            result.exhaustive = true;      // proven: no timetable exists at all
            return result;
        }

        Search search = new Search(data, period, opts, graph, slots, budget, true, maxAlternatives);
        Outcome outcome = search.run();
        result.alternatives = search.found;
        result.exhaustive = outcome == Outcome.EXHAUSTED;
        return result;
    }

    /**
     * Filters {@code alternatives} to those where no exam falls in the
     * interval [{@code from}, {@code to}).
     *
     * <p>An exam "falls in" the interval when its slot's time range
     * intersects it. If {@code from} or {@code to} is {@code null}, or the
     * interval is empty, nothing is blocked and all alternatives are
     * returned.</p>
     */
    public List<Schedule> filterByFreeInterval(List<Schedule> alternatives,
                                               LocalDateTime from,
                                               LocalDateTime to) {
        List<Schedule> result = new ArrayList<>();
        if (alternatives == null) return result;
        if (from == null || to == null || !from.isBefore(to)) {
            result.addAll(alternatives);
            return result;
        }
        for (Schedule s : alternatives) {
            if (s == null) continue;
            boolean free = true;
            for (Exam e : s.getExams()) {
                TimeSlot t = e.getTimeSlot();
                if (t == null || t.getDate() == null || t.getStartTime() == null) continue;
                LocalDateTime start = LocalDateTime.of(t.getDate(), t.getStartTime());
                if (start.isBefore(to) && Duration.between(start, from).toMinutes() < t.getDurationMinutes()) {
                    free = false;
                    break;
                }
            }
            if (free) result.add(s);
        }
        return result;
    }

    // =========================================================================
    // Slot helpers (also used by RelaxationPolicy)
    // =========================================================================

    /**
     * If none of the days of {@code period} has a configured slot, fills every
     * day with the default 120-minute slots and returns {@code true}:
     * weekdays 09:00, 11:00, 13:00, 15:00, 17:00 (window 09:00–19:00),
     * weekends 10:00, 12:00, 14:00, 16:00 (window 10:00–18:00). A period in
     * which at least one day has slots is left untouched, so a layout made in
     * the period dialog is never overridden.
     *
     * @return {@code true} if default slots were added
     */
    public static boolean fillDefaultSlotsIfEmpty(ExamPeriod period) {
        return fillDefaultSlotsIfEmpty(period, () -> false);
    }

    private static boolean fillDefaultSlotsIfEmpty(ExamPeriod period, BooleanSupplier stopped) {
        if (!validDates(period)) return false;
        for (int d = 0; d < period.getNumberOfDays(); d++) {
            if (stopped.getAsBoolean()) return false;
            List<TimeSlot> daySlots = period.getSlotsByDay().get(period.getStartDate().plusDays(d));
            if (daySlots != null && !daySlots.isEmpty()) return false;
        }
        Map<LocalDate, List<TimeSlot>> defaults = new LinkedHashMap<>();
        for (int d = 0; d < period.getNumberOfDays(); d++) {
            if (stopped.getAsBoolean()) return false;
            LocalDate date = period.getStartDate().plusDays(d);
            int idx = 1;
            for (LocalTime t = windowStart(date);
                 !t.plusMinutes(TimeSlot.DURATION_MINUTES).isAfter(windowEnd(date));
                 t = t.plusMinutes(TimeSlot.DURATION_MINUTES)) {
                defaults.computeIfAbsent(date, ignored -> new ArrayList<>()).add(new TimeSlot(date, idx++, t));
            }
        }
        period.getSlotsByDay().putAll(defaults);
        return true;
    }

    /** Start of the default exam window of {@code date}. */
    static LocalTime windowStart(LocalDate date) {
        return isWeekend(date) ? WEEKEND_START : WEEKDAY_START;
    }

    /** End of the default exam window of {@code date}. */
    static LocalTime windowEnd(LocalDate date) {
        return isWeekend(date) ? WEEKEND_END : WEEKDAY_END;
    }

    private static boolean isWeekend(LocalDate date) {
        DayOfWeek d = date.getDayOfWeek();
        return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY;
    }

    /**
     * Available slots of the period in chronological order (Algorithm 9.4):
     * only the days {@code startDate .. startDate + numberOfDays - 1}, and
     * only slots that are available and not listed as unavailable.
     */
    static List<TimeSlot> availableSlots(ExamPeriod period) {
        List<TimeSlot> result = new ArrayList<>();
        if (!validDates(period)) return result;
        record Blocked(LocalDate date, int index, LocalTime start) {
            Blocked(TimeSlot slot) {
                this(slot.getDate(), slot.getSlotIndex(), slot.getStartTime());
            }
        }
        Set<Blocked> blocked = new LinkedHashSet<>();
        for (TimeSlot slot : period.getUnavailableSlots()) blocked.add(new Blocked(slot));
        for (int d = 0; d < period.getNumberOfDays(); d++) {
            LocalDate date = period.getStartDate().plusDays(d);
            List<TimeSlot> daySlots = period.getSlotsByDay().get(date);
            if (daySlots == null) continue;
            List<TimeSlot> sorted = new ArrayList<>(daySlots);
            sorted.sort(Comparator.comparing(TimeSlot::getStartTime, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingInt(TimeSlot::getSlotIndex));
            for (TimeSlot t : sorted) {
                if (t != null && t.isAvailable() && !blocked.contains(new Blocked(t))
                        && t.getStartTime() != null && period.allowsStart(date, t.getStartTime())) result.add(t);
            }
        }
        return result;
    }

    /**
     * Largest number of slots of one day (given in chronological order) that
     * are pairwise neither overlapping nor consecutive. Picking the earliest
     * possible slot each time is optimal on a line of slots.
     */
    static int independentCount(List<TimeSlot> daySlotsChronological) {
        int count = 0;
        TimeSlot last = null;
        for (TimeSlot t : daySlotsChronological) {
            if (last == null || !(t.overlapsWith(last) || t.isConsecutiveTo(last) || last.isConsecutiveTo(t))) {
                count++;
                last = t;
            }
        }
        return count;
    }

    /**
     * A02: Returns a non-empty list of error messages if any two available slots
     * on the same date have overlapping 120-minute intervals. An empty list means
     * no overlaps were found.
     */
    static List<String> detectOverlappingSlots(List<TimeSlot> slots) {
        List<String> errors = new ArrayList<>();
        Map<LocalDate, List<TimeSlot>> byDate = slotsByDate(slots);
        for (Map.Entry<LocalDate, List<TimeSlot>> entry : byDate.entrySet()) {
            List<TimeSlot> daySlots = entry.getValue();
            for (int i = 0; i < daySlots.size(); i++) {
                for (int j = i + 1; j < daySlots.size(); j++) {
                    if (daySlots.get(i).overlapsWith(daySlots.get(j))) {
                        errors.add(edu.ieu.se302.examscheduler.util.Messages.overlappingSlotsInPeriod(
                                entry.getKey(),
                                daySlots.get(i).getStartTime(),
                                daySlots.get(j).getStartTime()));
                    }
                }
            }
        }
        return errors;
    }

    /** Available slots grouped by date, each list chronological. */
    static Map<LocalDate, List<TimeSlot>> slotsByDate(List<TimeSlot> slots) {
        Map<LocalDate, List<TimeSlot>> byDate = new LinkedHashMap<>();
        for (TimeSlot t : slots) byDate.computeIfAbsent(t.getDate(), k -> new ArrayList<>()).add(t);
        return byDate;
    }

    // =========================================================================
    // Pre-check
    // =========================================================================

    /** Pre-check report plus the courses behind its findings. */
    private static final class PreCheck {
        final FeasibilityReport report = new FeasibilityReport();
        final Set<Course> involved = new LinkedHashSet<>();
    }

    private PreCheck runPreCheck(ImportedData data, ExamPeriod period, SchedulingOptions opts,
                                 ConflictGraph graph, List<TimeSlot> slots, BooleanSupplier stopped) {
        PreCheck pc = new PreCheck();
        List<String> findings = new ArrayList<>();
        List<Course> courses = data.courses() == null ? List.of() : data.courses();
        List<Classroom> rooms = data.classrooms() == null ? List.of() : data.classrooms();

        Map<LocalDate, List<TimeSlot>> byDate = slotsByDate(slots);
        int independentTotal = 0;
        int allowedPerStudent = 0;
        for (List<TimeSlot> day : byDate.values()) {
            int ind = independentCount(day);
            independentTotal += ind;
            allowedPerStudent += Math.min(2, ind);
        }
        pc.report.independentSlotCapacity = independentTotal;

        // P0: there must be slots at all
        if (!courses.isEmpty() && slots.isEmpty()) {
            findings.add("The exam period has no available time slots.");
            pc.involved.addAll(courses);
        }

        // P1: a course larger than all rooms (or than one block-and-floor group)
        long totalCapacity = 0;
        for (Classroom r : rooms) totalCapacity += r.getCapacity();
        long limit = opts.isSameBlockAndFloor() ? largestGroupCapacity(rooms) : totalCapacity;
        for (Course c : courses) {
            if (c.getEnrollmentCount() > limit) {
                pc.report.insufficientRoomCapacity = true;
                findings.add(opts.isSameBlockAndFloor()
                        ? "Course " + c.getCourseCode() + " has " + c.getEnrollmentCount()
                          + " students, but the largest group of classrooms on one building block and floor has only "
                          + limit + " seats. Switch off the same-block-and-floor option or add classrooms."
                        : "Course " + c.getCourseCode() + " has " + c.getEnrollmentCount()
                          + " students, but all classrooms together have only " + limit + " seats.");
                pc.involved.add(c);
            }
        }

        // P2: more seats needed than all slots together can offer
        long totalEnrollments = 0;
        for (Course c : courses) totalEnrollments += c.getEnrollmentCount();
        long seatsOffered = totalCapacity > Long.MAX_VALUE / Math.max(1, slots.size())
                ? Long.MAX_VALUE : (long) slots.size() * totalCapacity;
        if (!slots.isEmpty() && totalEnrollments > seatsOffered) {
            findings.add("The exams need " + totalEnrollments + " seats in total, but the " + slots.size()
                    + " available slots offer only " + seatsOffered + " seats.");
        }

        // P3: a student with more exams than the period allows
        if (!slots.isEmpty()) {
            Map<Student, List<Course>> load = new LinkedHashMap<>();
            for (Course c : courses) {
                for (Student s : c.getEnrolledStudents()) load.computeIfAbsent(s, k -> new ArrayList<>()).add(c);
            }
            List<Student> overloaded = new ArrayList<>();
            for (Map.Entry<Student, List<Course>> e : load.entrySet()) {
                if (e.getValue().size() > allowedPerStudent) overloaded.add(e.getKey());
            }
            if (!overloaded.isEmpty()) {
                overloaded.sort(Comparator.comparingInt((Student s) -> load.get(s).size()).reversed()
                        .thenComparing(Student::getStudentId, Comparator.nullsLast(Comparator.naturalOrder())));
                for (int i = 0; i < Math.min(MAX_LISTED, overloaded.size()); i++) {
                    Student s = overloaded.get(i);
                    findings.add("Student " + s.getStudentId() + " takes " + load.get(s).size()
                            + " exams, but at most " + allowedPerStudent
                            + " fit into this period (at most two a day, never in consecutive slots).");
                }
                if (overloaded.size() > MAX_LISTED) {
                    findings.add((overloaded.size() - MAX_LISTED) + " more students have the same problem.");
                }
                for (Student s : overloaded) pc.involved.addAll(load.get(s));
            }
        }

        // P4: pairwise conflicting courses need pairwise non-consecutive slots
        List<Course> clique = graph.greedyClique(stopped);
        pc.report.cliqueSize = clique.size();
        if (!slots.isEmpty() && clique.size() > independentTotal) {
            findings.add(clique.size() + " courses all share students with each other ("
                    + codes(clique) + "), so they need " + clique.size()
                    + " slots that are pairwise not consecutive, but this period offers only "
                    + independentTotal + ".");
            pc.involved.addAll(clique);
        }

        pc.report.findings = findings;
        pc.report.provenInfeasible = !findings.isEmpty();
        return pc;
    }

    /** Largest total capacity of one (building block, floor) group (OFR1). */
    private static long largestGroupCapacity(List<Classroom> rooms) {
        Map<String, Long> groups = new HashMap<>();
        long best = 0;
        for (Classroom r : rooms) {
            String block = r.getBuildingBlock();
            if (block == null || block.isBlank()) {
                best = Math.max(best, r.getCapacity());
                continue;
            }
            long sum = groups.merge(block + "\u0000" + r.getFloor(), (long) r.getCapacity(), Long::sum);
            best = Math.max(best, sum);
        }
        return best;
    }

    private static String codes(List<Course> courses) {
        List<String> codes = new ArrayList<>();
        for (Course c : courses) codes.add(c.getCourseCode());
        if (codes.size() > 10) {
            int more = codes.size() - 10;
            return String.join(", ", codes.subList(0, 10)) + " and " + more + " more";
        }
        return String.join(", ", codes);
    }

    // =========================================================================
    // Results
    // =========================================================================

    private static boolean validDates(ExamPeriod period) {
        return period != null && period.getStartDate() != null && period.getNumberOfDays() > 0
                && period.getStartDate().toEpochDay() + period.getNumberOfDays() - 1 <= LocalDate.MAX.toEpochDay();
    }

    private static FeasibilityReport preparePeriod(ExamPeriod period, BooleanSupplier stopped) {
        fillDefaultSlotsIfEmpty(period, stopped);
        List<String> errors = periodErrors(period, stopped);
        if (errors.isEmpty()) return null;
        FeasibilityReport invalid = new FeasibilityReport();
        invalid.invalidPeriod = true;
        invalid.findings = errors;
        return invalid;
    }

    static List<String> periodErrors(ExamPeriod period, BooleanSupplier stopped) {
        if (!validDates(period)) return List.of("The exam period needs a valid start and end date.");
        if (period.getUnavailableSlots().contains(null)) return List.of("Missing unavailable slot.");
        for (var entry : period.getSlotsByDay().entrySet()) {
            if (stopped.getAsBoolean()) break;
            long offset = entry.getKey().toEpochDay() - period.getStartDate().toEpochDay();
            if (offset < 0 || offset >= period.getNumberOfDays() || entry.getValue() == null) {
                return List.of("Configured slots must belong to the exam period.");
            }
            List<TimeSlot> day = new ArrayList<>(entry.getValue());
            for (TimeSlot slot : day) {
                if (stopped.getAsBoolean()) return List.of();
                if (slot == null || !entry.getKey().equals(slot.getDate()) || slot.getStartTime() == null
                        || slot.getStartTime().isAfter(LocalTime.of(22, 0))
                        || slot.getStartTime().getSecond() != 0 || slot.getStartTime().getNano() != 0) {
                    return List.of("Each slot needs a matching date and a two-hour interval within that day.");
                }
            }
            day.sort(Comparator.comparing(TimeSlot::getStartTime));
            TimeSlot previous = null;
            for (TimeSlot slot : day) {
                if (previous != null && previous.overlapsWith(slot)) {
                    return detectOverlappingSlots(List.of(previous, slot));
                }
                // Count every configured slot, including blocked starts. Older service clients start at zero.
                int index = slot.getSlotIndex();
                if (previous == null ? index < 0 || index > 1 : index != previous.getSlotIndex() + 1) {
                    return List.of("Slot numbers must be consecutive in chronological order.");
                }
                previous = slot;
            }
        }
        if (!stopped.getAsBoolean() && !period.getRestrictions().isEmpty()) {
            try {
                period.effectiveRestrictions();
            } catch (IllegalArgumentException invalid) {
                return List.of(invalid.getMessage());
            }
        }
        return List.of();
    }

    private static void requireInputs(ImportedData data, ExamPeriod period) {
        if (data == null) throw new IllegalArgumentException("Imported data is required.");
        if (period == null) throw new IllegalArgumentException("An exam period is required.");
    }

    private static SchedulingResult failure(SchedulingResult.FailureKind kind, List<Course> unscheduled,
                                            List<String> details, FeasibilityReport report) {
        SchedulingResult r = new SchedulingResult();
        r.status = SchedulingResult.Status.NO_TIMETABLE;
        r.candidate = null;
        r.failureKind = kind;
        r.unscheduledCourses = unscheduled;
        r.reasons = new ArrayList<>();
        r.reasons.add(headline(kind));
        if (details != null) r.reasons.addAll(details);
        r.feasibility = report;
        return r;
    }

    /** User-facing headline for each failure kind (Design Document Table 9.5). */
    static String headline(SchedulingResult.FailureKind kind) {
        return switch (kind) {
            case PROVEN_INFEASIBLE -> "No valid timetable exists for this exam period.";
            case SEARCH_COMPLETED_NO_RESULT -> "No valid timetable was found.";
            case SEARCH_LIMIT_REACHED ->
                    "No valid timetable was found. The search stopped before all possibilities were checked.";
            case CANCELLED -> "Timetable generation was cancelled. The previous timetable is unchanged.";
        };
    }

    private SchedulingResult searchFailure(Outcome outcome, Search search, FeasibilityReport report) {
        SchedulingResult.FailureKind kind = switch (outcome) {
            case LIMIT -> SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED;
            case CANCELLED -> SchedulingResult.FailureKind.CANCELLED;
            default -> SchedulingResult.FailureKind.SEARCH_COMPLETED_NO_RESULT;
        };
        if (kind == SchedulingResult.FailureKind.CANCELLED) {
            return failure(kind, new ArrayList<>(), List.of(), report);
        }
        List<Course> unscheduled = new ArrayList<>();
        if (outcome == Outcome.LIMIT) {
            for (int i = 0; i < search.courses.size(); i++) {
                if (search.bestAssignment == null || search.bestAssignment[i] < 0) unscheduled.add(search.courses.get(i));
            }
            return failure(kind, unscheduled, List.of("Feasibility is still unknown."), report);
        }
        List<String> details = search.explainBest(unscheduled);
        return failure(kind, unscheduled, details, report);
    }

    // =========================================================================
    // Search
    // =========================================================================

    private static final class Budget implements BooleanSupplier {
        private final BooleanSupplier cancelled;
        private final long start = System.nanoTime();
        private long nanos = Long.MAX_VALUE;
        private Outcome stop;

        Budget(SchedulingOptions opts, BooleanSupplier cancelled) {
            this.cancelled = cancelled;
            Duration limit = opts.getMaxSearchTime();
            if (limit != null) {
                try {
                    nanos = Math.max(0, limit.toNanos());
                } catch (ArithmeticException overflow) {
                    if (limit.isNegative()) nanos = 0;
                }
            }
        }

        public boolean getAsBoolean() {
            if (stop == null) {
                if (cancelled != null && cancelled.getAsBoolean()) stop = Outcome.CANCELLED;
                else if (System.nanoTime() - start >= nanos) stop = Outcome.LIMIT;
            }
            return stop != null;
        }

        SchedulingResult failure() {
            return SchedulerEngine.failure(stop == Outcome.CANCELLED ? SchedulingResult.FailureKind.CANCELLED
                    : SchedulingResult.FailureKind.SEARCH_LIMIT_REACHED, List.of(), List.of(), null);
        }
    }

    private enum Outcome { FOUND, EXHAUSTED, LIMIT, CANCELLED }

    /** Why a candidate slot was rejected for a course (for failure reasons). */
    private enum Reject { OVERLAP, CONSECUTIVE, DAILY_LIMIT, ROOMS }

    /**
     * State of one search run. Courses, slots, days and students are mapped
     * to array indices so the student rules can be checked with counters.
     */
    private final class Search {
        // ---- inputs
        final ImportedData data;
        final ExamPeriod period;
        final SchedulingOptions opts;
        final ConflictGraph graph;
        final Budget budget;
        final RoomPreference roomPreference;
        final boolean collectAlternatives;
        final int maxAlternatives;
        final int maxNodes;

        // ---- index structures
        final List<Course> courses;
        final List<TimeSlot> slots;
        final int[] dayOf;                 // slot -> day index
        final int[][] blockedBy;           // slot -> slots it overlaps with or is consecutive to (incl. itself)
        final int[][] neighbours;          // course -> conflicting courses
        final int[][] studentsOf;          // course -> student indices
        final int[][] coursesOfStudent;    // student -> course indices
        final int[] degree;
        final long totalCapacity;
        final boolean[] fitsAlone;         // course -> can be seated in an otherwise empty slot

        // ---- incremental state
        final PartialTimetable state = new PartialTimetable();
        final int[] slotOfCourse;          // -1 if unplaced
        final List<List<Integer>> coursesInSlot;
        final long[] seatsInSlot;
        final int[][] forbidden;           // [course][slot] number of placed neighbours that block it
        final int[][] examsOnDay;          // [student][day]
        final int[][] fullOnDay;           // [course][day] students of the course that already have 2 exams
        int placed;

        // ---- bookkeeping
        final Map<String, Optional<SlotAllocation>> roomCache = new HashMap<>();
        int nodes;
        int[] bestAssignment;
        int bestPlaced = -1;
        final List<Schedule> found = new ArrayList<>();
        // A06: set to true if RoomAssigner hit its node cap (not a proven impossibility)
        boolean roomAssignmentLimited = false;

        Search(ImportedData data, ExamPeriod period, SchedulingOptions opts, ConflictGraph graph,
               List<TimeSlot> slots, Budget budget, boolean collectAlternatives, int maxAlternatives) {
            this.data = data;
            this.period = period;
            this.opts = opts;
            this.graph = graph;
            this.budget = budget;
            this.collectAlternatives = collectAlternatives;
            this.maxAlternatives = maxAlternatives;
            OptimizationGoal goal = opts.getGoal();
            RoomPreference pref = goal != null ? goal.roomPreference() : null;
            this.roomPreference = pref != null ? pref : RoomPreference.MIN_WASTE;
            this.maxNodes = opts.getMaxSearchNodes() <= 0 ? Integer.MAX_VALUE : opts.getMaxSearchNodes();

            this.courses = data.courses() == null ? List.of() : new ArrayList<>(data.courses());
            this.slots = slots;
            int n = courses.size();
            int m = slots.size();

            // days
            Map<LocalDate, Integer> dayIndex = new LinkedHashMap<>();
            dayOf = new int[m];
            for (int j = 0; j < m; j++) {
                dayOf[j] = dayIndex.computeIfAbsent(slots.get(j).getDate(), k -> dayIndex.size());
            }
            int days = dayIndex.size();

            // slot blocking relation (same day only, both directions)
            blockedBy = new int[m][];
            // availableSlots is chronological. Avoid scanning unrelated dates during setup.
            int firstOfDay = 0;
            for (int j = 0; j < m; j++) {
                if (dayOf[j] != dayOf[firstOfDay]) firstOfDay = j;
                List<Integer> list = new ArrayList<>();
                TimeSlot a = slots.get(j);
                for (int u = firstOfDay; u < m && dayOf[u] == dayOf[j]; u++) {
                    TimeSlot b = slots.get(u);
                    if (u == j || a.overlapsWith(b) || a.isConsecutiveTo(b) || b.isConsecutiveTo(a)) list.add(u);
                }
                blockedBy[j] = toArray(list);
            }

            // courses and students
            Map<Course, Integer> courseIndex = new IdentityHashMap<>();
            for (int i = 0; i < n; i++) courseIndex.put(courses.get(i), i);
            Map<Student, Integer> studentIndex = new HashMap<>();
            List<List<Integer>> coursesOfStudentList = new ArrayList<>();
            studentsOf = new int[n][];
            for (int i = 0; i < n; i++) {
                List<Integer> ids = new ArrayList<>();
                for (Student s : courses.get(i).getEnrolledStudents()) {
                    Integer si = studentIndex.get(s);
                    if (si == null) {
                        si = studentIndex.size();
                        studentIndex.put(s, si);
                        coursesOfStudentList.add(new ArrayList<>());
                    }
                    List<Integer> cs = coursesOfStudentList.get(si);
                    if (cs.isEmpty() || cs.get(cs.size() - 1) != i) {
                        ids.add(si);
                        cs.add(i);
                    }
                }
                studentsOf[i] = toArray(ids);
            }
            coursesOfStudent = new int[coursesOfStudentList.size()][];
            for (int s = 0; s < coursesOfStudent.length; s++) coursesOfStudent[s] = toArray(coursesOfStudentList.get(s));

            neighbours = new int[n][];
            degree = new int[n];
            for (int i = 0; i < n; i++) {
                List<Integer> list = new ArrayList<>();
                for (Course nb : graph.neighbours(courses.get(i))) {
                    Integer k = courseIndex.get(nb);
                    if (k != null) list.add(k);
                }
                neighbours[i] = toArray(list);
                degree[i] = neighbours[i].length;
            }

            long cap = 0;
            for (Classroom r : data.classrooms() == null ? List.<Classroom>of() : data.classrooms()) cap += r.getCapacity();
            totalCapacity = cap;

            slotOfCourse = new int[n];
            Arrays.fill(slotOfCourse, -1);
            coursesInSlot = new ArrayList<>();
            for (int j = 0; j < m; j++) coursesInSlot.add(new ArrayList<>());
            seatsInSlot = new long[m];
            forbidden = new int[n][m];
            examsOnDay = new int[coursesOfStudent.length][days];
            fullOnDay = new int[n][days];

            fitsAlone = new boolean[n];
            for (int i = 0; i < n && !budget.getAsBoolean(); i++) fitsAlone[i] = rooms(List.of(i)).isPresent();
        }

        Outcome run() {
            Outcome outcome = search();
            if (budget.getAsBoolean()) return budget.stop;
            // A capped allocation leaves one branch unknown, but other placements may still succeed.
            return roomAssignmentLimited && outcome == Outcome.EXHAUSTED ? Outcome.LIMIT : outcome;
        }

        // ---------------------------------------------------------------------
        // Depth-first search (Algorithm 9.7)
        // ---------------------------------------------------------------------

        private Outcome search() {
            if (placed == courses.size()) {
                if (!collectAlternatives) return Outcome.FOUND;
                Schedule s = buildSchedule();
                if (constraintChecker.validate(s, data, opts)) found.add(s);
                return found.size() >= maxAlternatives ? Outcome.FOUND : Outcome.EXHAUSTED;
            }

            nodes++;
            if (nodes > maxNodes) return Outcome.LIMIT;
            if (budget.getAsBoolean()) return budget.stop;
            if (placed > bestPlaced) {
                bestPlaced = placed;
                bestAssignment = slotOfCourse.clone();
            }

            // Choose the unplaced course with the fewest feasible slots.
            int chosen = -1;
            int[] chosenOpts = null;
            for (int i = 0; i < courses.size(); i++) {
                if (slotOfCourse[i] >= 0) continue;
                int[] opts = options(i, chosenOpts == null ? Integer.MAX_VALUE : chosenOpts.length);
                if (opts == null) continue;                // cannot beat the current choice
                if (chosen < 0 || better(i, opts.length, chosen, chosenOpts.length)) {
                    chosen = i;
                    chosenOpts = opts;
                }
                if (opts.length == 0) return Outcome.EXHAUSTED;   // dead end
            }

            Course course = courses.get(chosen);
            for (int j : chosenOpts) {
                TimeSlot slot = slots.get(j);
                Optional<SlotAllocation> alloc = rooms(withCourse(j, chosen));
                if (budget.getAsBoolean()) return budget.stop;
                if (alloc.isEmpty()) continue;
                if (crossCheckPlacements && !constraintChecker.canPlace(course, slot, state, graph)) {
                    throw new IllegalStateException("ConstraintChecker.canPlace rejects " + course.getCourseCode()
                            + " in " + slot.getDate() + " " + slot.getStartTime()
                            + ", but the engine's counters accept it");
                }

                place(chosen, j, alloc.get());
                Outcome r = search();
                if (r != Outcome.EXHAUSTED) return r;      // FOUND, LIMIT or CANCELLED
                remove(chosen);
            }
            return Outcome.EXHAUSTED;
        }

        /**
         * Tie-break of the "fewest options first" rule: fewer options, then
         * higher degree, then larger enrolment, then course code.
         */
        private boolean better(int a, int optsA, int b, int optsB) {
            if (optsA != optsB) return optsA < optsB;
            if (degree[a] != degree[b]) return degree[a] > degree[b];
            Course ca = courses.get(a), cb = courses.get(b);
            if (ca.getEnrollmentCount() != cb.getEnrollmentCount()) {
                return ca.getEnrollmentCount() > cb.getEnrollmentCount();
            }
            String x = ca.getCourseCode(), y = cb.getCourseCode();
            if (x == null) return false;
            if (y == null) return true;
            return x.compareTo(y) < 0;
        }

        /**
         * Feasible slots of course {@code i} in chronological order. Returns
         * {@code null} as soon as more than {@code bound} options are found,
         * because then the course cannot be chosen anyway (a tie with the
         * current choice is still reported).
         */
        private int[] options(int i, int bound) {
            List<Integer> list = new ArrayList<>();
            for (int j = 0; j < slots.size(); j++) {
                if (budget.getAsBoolean()) return new int[0];
                if (reject(i, j) != null) continue;
                list.add(j);
                if (list.size() > bound) return null;
            }
            return toArray(list);
        }

        /** Why course {@code i} cannot go into slot {@code j}, or {@code null} if it can. */
        private Reject reject(int i, int j) {
            if (forbidden[i][j] > 0) {
                for (int k : coursesInSlot.get(j)) {
                    if (graph.areInConflict(courses.get(i), courses.get(k))) return Reject.OVERLAP;
                }
                return Reject.CONSECUTIVE;
            }
            if (fullOnDay[i][dayOf[j]] > 0) return Reject.DAILY_LIMIT;
            if (!fitsAlone[i]) return Reject.ROOMS;
            if (!coursesInSlot.get(j).isEmpty()) {
                long need = seatsInSlot[j] + courses.get(i).getEnrollmentCount();
                if (need > totalCapacity || rooms(withCourse(j, i)).isEmpty()) return Reject.ROOMS;
            }
            return null;
        }

        private List<Integer> withCourse(int j, int i) {
            List<Integer> list = new ArrayList<>(coursesInSlot.get(j));
            list.add(i);
            return list;
        }

        /** Room allocation for a set of courses sharing one slot (cached). */
        private Optional<SlotAllocation> rooms(List<Integer> courseIds) {
            List<Integer> sorted = new ArrayList<>(courseIds);
            Collections.sort(sorted);
            String key = sorted.toString();
            Optional<SlotAllocation> cached = roomCache.get(key);
            if (cached != null) return cached;
            List<Course> cs = new ArrayList<>();
            for (int k : sorted) cs.add(courses.get(k));
            // A06: track whether the fallback was capped (not proven impossible)
            boolean[] limitHit = {false};
            Optional<SlotAllocation> result = roomAssigner.assignSlot(cs, data.classrooms(),
                    opts.isSameBlockAndFloor(), roomPreference, limitHit, budget);
            if (limitHit[0]) {
                // Capped attempt: do not cache as "impossible"; signal limit to search()
                roomAssignmentLimited = true;
                return Optional.empty();
            }
            if (roomCache.size() >= ROOM_CACHE_LIMIT) roomCache.clear();
            roomCache.put(key, result);
            return result;
        }

        private void place(int i, int j, SlotAllocation alloc) {
            state.place(courses.get(i), slots.get(j), alloc);
            slotOfCourse[i] = j;
            coursesInSlot.get(j).add(i);
            seatsInSlot[j] += courses.get(i).getEnrollmentCount();
            placed++;
            for (int nb : neighbours[i]) {
                for (int u : blockedBy[j]) forbidden[nb][u]++;
            }
            int d = dayOf[j];
            for (int s : studentsOf[i]) {
                if (++examsOnDay[s][d] == 2) {
                    for (int c : coursesOfStudent[s]) fullOnDay[c][d]++;
                }
            }
        }

        private void remove(int i) {
            int j = slotOfCourse[i];
            state.remove(courses.get(i));
            slotOfCourse[i] = -1;
            coursesInSlot.get(j).remove(Integer.valueOf(i));
            seatsInSlot[j] -= courses.get(i).getEnrollmentCount();
            placed--;
            for (int nb : neighbours[i]) {
                for (int u : blockedBy[j]) forbidden[nb][u]--;
            }
            int d = dayOf[j];
            for (int s : studentsOf[i]) {
                if (examsOnDay[s][d]-- == 2) {
                    for (int c : coursesOfStudent[s]) fullOnDay[c][d]--;
                }
            }
        }

        // ---------------------------------------------------------------------
        // Output
        // ---------------------------------------------------------------------

        /**
         * Turns the current complete state into a Schedule. Room assignments
         * are copied, so schedules never share mutable objects. The valid flag
         * is left {@code false} (ASM-08).
         */
        Schedule buildSchedule() {
            Schedule schedule = new Schedule(period);
            for (int i = 0; i < courses.size(); i++) {
                Course c = courses.get(i);
                TimeSlot slot = slots.get(slotOfCourse[i]);
                Exam exam = new Exam(c, slot);
                SlotAllocation alloc = state.rooms.get(slot);
                if (alloc != null) {
                    for (ExamAssignment a : alloc.assignmentsOf(c)) {
                        ExamAssignment copy = new ExamAssignment(a.getClassroom());
                        copy.getAssignedStudents().addAll(a.getAssignedStudents());
                        exam.addAssignment(copy);
                    }
                }
                schedule.getExams().add(exam);
            }
            return schedule;
        }

        /**
         * Restores the deepest partial timetable and explains, for every
         * course that it does not contain, which rule rejected most of its
         * slots (or that slots were still free, but the search stopped or
         * found no combination). Fills {@code unscheduled} and returns the
         * reason lines.
         */
        List<String> explainBest(List<Course> unscheduled) {
            List<String> reasons = new ArrayList<>();
            while (placed > 0) {
                // undo the current state completely (LIFO order via state.slotOf)
                List<Course> order = new ArrayList<>(state.slotOf.keySet());
                Course last = order.get(order.size() - 1);
                remove(indexOf(last));
            }
            if (bestAssignment != null) {
                for (int i = 0; i < courses.size(); i++) {
                    int j = bestAssignment[i];
                    if (j < 0) continue;
                    place(i, j, rooms(withCourse(j, i)).orElse(null));
                }
            }

            int configured = 0;
            for (int d = 0; d < period.getNumberOfDays(); d++) {
                List<TimeSlot> day = period.getSlotsByDay().get(period.getStartDate().plusDays(d));
                if (day != null) configured += day.size();
            }
            int blocked = configured - slots.size();

            for (int i = 0; i < courses.size(); i++) {
                if (slotOfCourse[i] >= 0) continue;
                Course c = courses.get(i);
                unscheduled.add(c);
                Map<Reject, Integer> counts = new LinkedHashMap<>();
                for (int j = 0; j < slots.size(); j++) {
                    Reject r = reject(i, j);
                    if (r != null) counts.merge(r, 1, Integer::sum);
                }
                Reject top = null;
                int topCount = 0;
                for (Map.Entry<Reject, Integer> e : counts.entrySet()) {
                    if (e.getValue() > topCount) {
                        top = e.getKey();
                        topCount = e.getValue();
                    }
                }
                int rejected = 0;
                for (int k : counts.values()) rejected += k;
                int free = slots.size() - rejected;
                String why;
                if (slots.isEmpty()) {
                    why = "the exam period has no available slots";
                } else if (free > 0) {
                    why = "no combination with the other exams was found";
                } else {
                    why = describe(top, c) + " (" + topCount + " of " + slots.size() + " slots)";
                    if (blocked > 0) why += "; " + blocked + " configured slots are blocked";
                }
                reasons.add("Course " + c.getCourseCode() + " could not be scheduled: " + why + ".");
            }
            return reasons;
        }

        private String describe(Reject r, Course c) {
            return switch (r) {
                case OVERLAP -> "a student of the course already has an exam in the same slot";
                case CONSECUTIVE -> "a student of the course would have exams in consecutive slots";
                case DAILY_LIMIT -> "a student of the course would have more than two exams on one day";
                case ROOMS -> opts.isSameBlockAndFloor()
                        ? "there are not enough free classroom seats on one building block and floor"
                          + " (the same-block-and-floor option is on)"
                        : "there are not enough free classroom seats for its " + c.getEnrollmentCount() + " students";
            };
        }

        private int indexOf(Course c) {
            for (int i = 0; i < courses.size(); i++) if (courses.get(i) == c) return i;
            throw new IllegalStateException("Unknown course " + c.getCourseCode());
        }
    }

    private static int[] toArray(List<Integer> list) {
        int[] a = new int[list.size()];
        for (int i = 0; i < a.length; i++) a[i] = list.get(i);
        return a;
    }
}
