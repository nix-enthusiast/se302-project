package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamPeriod;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Suggests and applies relaxations of the exam period when no feasible
 * schedule exists (ASM-10 / Design Document 9.8).
 *
 * <p>The policy only ever proposes changes to the exam period (more days or
 * more slots), as FR7 requires. It never relaxes a student rule or a room
 * rule. The suggestions are starting points; the officer can still edit the
 * period freely before the engine is run again. To leave the accepted period
 * untouched until the officer confirms, apply the option to a copy made with
 * {@link ExamPeriod#ExamPeriod(ExamPeriod)}.</p>
 *
 * <p>Design Document: Sections 5.2, 9.8 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class RelaxationPolicy {

    /**
     * Analyses why {@code failure} occurred and proposes a list of period
     * relaxations that might make scheduling feasible.
     *
     * <p>Algorithm 9.8b, slightly extended:</p>
     * <ul>
     *   <li>{@code ADD_DAY}: the number of days is the larger of what the
     *       clique finding (P4) and the most loaded student (P3) need, and at
     *       least one;</li>
     *   <li>{@code ADD_SLOT}: one extra slot after the last slot of the day
     *       with the fewest slots, if it fits into the default exam window
     *       (09:00–19:00 on weekdays, 10:00–18:00 on weekends).</li>
     * </ul>
     * <p>An empty list is returned when there is nothing to suggest: for a
     * successful or cancelled run, and when a course is larger than every
     * possible room combination, because no change of the period can fix
     * that (the reasons of the failure already name the course).</p>
     *
     * @param failure the failed scheduling result
     * @param period  the original exam period
     * @param data    imported domain data
     * @return ordered list of relaxation suggestions (most promising first)
     */
    public List<RelaxationOption> suggest(SchedulingResult failure,
                                          ExamPeriod period,
                                          ImportedData data) {
        List<RelaxationOption> options = new ArrayList<>();
        if (failure == null || period == null || period.getStartDate() == null) return options;
        if (failure.status == SchedulingResult.Status.SUCCESS) return options;
        if (failure.failureKind == SchedulingResult.FailureKind.CANCELLED) return options;
        if (failure.feasibility != null
                && (failure.feasibility.invalidPeriod || failure.feasibility.insufficientRoomCapacity)) return options;
        if (data != null && hasOversizedCourse(data)) return options;

        List<TimeSlot> slots = SchedulerEngine.availableSlots(period);
        Map<LocalDate, List<TimeSlot>> byDate = SchedulerEngine.slotsByDate(slots);

        // Usable slots of the day that addDay() will copy (the last day).
        LocalDate lastDay = period.getStartDate().plusDays(Math.max(0, period.getNumberOfDays() - 1));
        int perDay = SchedulerEngine.independentCount(byDate.getOrDefault(lastDay, List.of()));

        int days = 1;
        String why = "More days give more room for the exams.";
        if (perDay > 0) {
            FeasibilityReport f = failure.feasibility;
            if (f != null && f.cliqueSize > f.independentSlotCapacity) {
                int extra = ceilDiv(f.cliqueSize - f.independentSlotCapacity, perDay);
                if (extra > days) days = extra;
                why = f.cliqueSize + " courses share students with each other and need "
                        + f.cliqueSize + " non-consecutive slots; the period offers "
                        + f.independentSlotCapacity + ".";
            }
            if (data != null) {
                int allowed = 0;
                for (List<TimeSlot> day : byDate.values()) {
                    allowed += Math.min(2, SchedulerEngine.independentCount(day));
                }
                int maxLoad = maxStudentLoad(data);
                if (maxLoad > allowed) {
                    int extra = ceilDiv(maxLoad - allowed, Math.min(2, perDay));
                    if (extra > days) {
                        days = extra;
                        why = "A student takes " + maxLoad + " exams, but at most " + allowed
                                + " fit into the current period (at most two a day).";
                    }
                }
            }
        }

        if (lastDay.toEpochDay() + days <= LocalDate.MAX.toEpochDay()) {
            RelaxationOption addDays = new RelaxationOption();
            addDays.type = RelaxationOption.Type.ADD_DAY;
            addDays.date = lastDay.plusDays(1);
            addDays.count = days;
            addDays.description = "Add " + days + (days == 1 ? " day" : " days")
                    + " to the end of the exam period (new days copy the slots of the last day). " + why;
            options.add(addDays);
        }

        RelaxationOption addSlot = suggestSlot(period);
        if (addSlot != null) options.add(addSlot);
        return options;
    }

    /**
     * Mutates {@code period} by applying the given {@code option}.
     *
     * <p>{@code ADD_DAY} calls {@link ExamPeriod#addDay()} {@code count} times
     * (at least once); a new day that would have no slots receives the default
     * slots instead. {@code ADD_SLOT} adds one 120-minute slot to
     * {@code option.date} starting at {@code option.startTime}.</p>
     *
     * @param period the exam period to modify
     * @param option the relaxation to apply
     * @throws IllegalArgumentException if an argument is missing or the new
     *                                  slot would overlap an existing slot
     */
    public void apply(ExamPeriod period, RelaxationOption option) {
        if (period == null || option == null || option.type == null) {
            throw new IllegalArgumentException("A period and a relaxation option are required.");
        }
        switch (option.type) {
            case ADD_DAY -> {
                int count = Math.max(1, option.count);
                if (period.getStartDate().toEpochDay() + period.getNumberOfDays() - 1 + count > LocalDate.MAX.toEpochDay()) {
                    throw new IllegalArgumentException("The additional days exceed the calendar range.");
                }
                for (int k = 0; k < count; k++) {
                    period.addDay();
                    LocalDate added = period.getStartDate().plusDays(period.getNumberOfDays() - 1);
                    List<TimeSlot> daySlots = period.getSlotsByDay().get(added);
                    if (daySlots == null || daySlots.isEmpty()) addDefaultSlots(period, added);
                }
            }
            case ADD_SLOT -> {
                if (option.date == null || option.startTime == null) {
                    throw new IllegalArgumentException("A date and a start time are required to add a slot.");
                }
                if (!period.allowsStart(option.date, option.startTime)) {
                    throw new IllegalArgumentException("The proposed start falls in an unavailable period.");
                }
                TimeSlot slot = new TimeSlot(option.date, nextIndex(period, option.date), option.startTime);
                for (TimeSlot existing : period.getSlotsByDay().getOrDefault(option.date, List.of())) {
                    if (slot.overlapsWith(existing)) {
                        throw new IllegalArgumentException("The new slot at " + option.startTime + " on "
                                + option.date + " overlaps an existing slot.");
                    }
                }
                period.addSlotToDay(option.date, slot);
            }
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /** ADD_SLOT suggestion for the day with the fewest available slots, or null. */
    private RelaxationOption suggestSlot(ExamPeriod period) {
        return suggestSlot(period, (date, time) -> true);
    }

    /** Try the next eligible day when a draft interval rules out the first suggestion. */
    public RelaxationOption suggestSlot(ExamPeriod period,
            java.util.function.BiPredicate<LocalDate, LocalTime> allowed) {
        List<LocalDate> days = new ArrayList<>();
        Map<LocalDate, Integer> available = new HashMap<>();
        for (int d = 0; d < period.getNumberOfDays(); d++) {
            LocalDate date = period.getStartDate().plusDays(d);
            days.add(date);
            int n = 0;
            for (TimeSlot t : period.getSlotsByDay().getOrDefault(date, List.of())) {
                if (t.isAvailable() && !period.getUnavailableSlots().contains(t)) n++;
            }
            available.put(date, n);
        }
        days.sort((a, b) -> available.get(a).equals(available.get(b))
                ? a.compareTo(b) : Integer.compare(available.get(a), available.get(b)));

        for (LocalDate date : days) {
            List<TimeSlot> configured = period.getSlotsByDay().getOrDefault(date, List.of());
            LocalTime start = SchedulerEngine.windowStart(date);
            for (TimeSlot t : configured) {
                if (t.getStartTime() == null) continue;
                LocalTime end = t.getStartTime().plusMinutes(t.getDurationMinutes());
                if (end.isBefore(t.getStartTime())) {
                    start = LocalTime.MAX;
                    break;
                }
                if (end.isAfter(start)) start = end;
            }
            LocalTime end = start.plusMinutes(TimeSlot.DURATION_MINUTES);
            if (end.isAfter(SchedulerEngine.windowEnd(date)) || end.isBefore(start)) continue;

            TimeSlot candidate = new TimeSlot(date, 0, start);
            boolean overlaps = false;
            for (TimeSlot t : configured) {
                if (candidate.overlapsWith(t)) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps || !period.allowsStart(date, start) || !allowed.test(date, start)) continue;

            RelaxationOption o = new RelaxationOption();
            o.type = RelaxationOption.Type.ADD_SLOT;
            o.date = date;
            o.startTime = start;
            o.count = 1;
            o.description = "Add a slot at " + start + " on " + date + ".";
            return o;
        }
        return null;
    }

    /** Adds the default slots of the date's exam window (used for new empty days). */
    private static void addDefaultSlots(ExamPeriod period, LocalDate date) {
        int idx = nextIndex(period, date);
        for (LocalTime t = SchedulerEngine.windowStart(date);
             !t.plusMinutes(TimeSlot.DURATION_MINUTES).isAfter(SchedulerEngine.windowEnd(date));
             t = t.plusMinutes(TimeSlot.DURATION_MINUTES)) {
            period.addSlotToDay(date, new TimeSlot(date, idx++, t));
        }
    }

    private static int nextIndex(ExamPeriod period, LocalDate date) {
        int max = 0;
        for (TimeSlot t : period.getSlotsByDay().getOrDefault(date, List.of())) max = Math.max(max, t.getSlotIndex());
        return max + 1;
    }

    /** True if some course cannot be seated even with every classroom. */
    private static boolean hasOversizedCourse(ImportedData data) {
        if (data.courses() == null) return false;
        long capacity = 0;
        if (data.classrooms() != null) {
            for (Classroom r : data.classrooms()) capacity += r.getCapacity();
        }
        for (Course c : data.courses()) {
            if (c.getEnrollmentCount() > capacity) return true;
        }
        return false;
    }

    private static int maxStudentLoad(ImportedData data) {
        if (data.courses() == null) return 0;
        Map<Student, Integer> load = new HashMap<>();
        int max = 0;
        for (Course c : data.courses()) {
            for (Student s : c.getEnrolledStudents()) max = Math.max(max, load.merge(s, 1, Integer::sum));
        }
        return max;
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }
}
