package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import edu.ieu.se302.examscheduler.model.TimeSlot;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mutable working state used by the backtracking scheduler to track which
 * courses have been placed, the rooms allocated per slot, and the per-student
 * exam count per day (for the daily-limit constraint).
 *
 * <p>{@link #place} and {@link #remove} are exact inverses as long as they
 * are used in last-in-first-out order, which is how the depth-first search
 * uses them. The room allocation of a slot covers all courses of that slot,
 * so {@link #place} replaces it and {@link #remove} restores the allocation
 * the slot had before the matching {@link #place}.</p>
 *
 * <p>The state never leaves the service layer (Design Document 5.2).</p>
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
class PartialTimetable {

    Map<Course, TimeSlot> slotOf;
    Map<TimeSlot, List<Course>> coursesIn;
    Map<Student, Map<LocalDate, Integer>> examsPerDay;
    Map<TimeSlot, SlotAllocation> rooms;

    /** Room allocation of the slot before each course was placed (for undo). */
    private Map<Course, SlotAllocation> roomsBeforePlace;

    /** Creates an empty partial timetable. */
    PartialTimetable() {
        this.slotOf = new LinkedHashMap<>();
        this.coursesIn = new HashMap<>();
        this.examsPerDay = new HashMap<>();
        this.rooms = new HashMap<>();
        this.roomsBeforePlace = new HashMap<>();
    }

    /** Number of courses placed so far. */
    int size() {
        return slotOf.size();
    }

    /** Returns {@code true} if {@code course} has been placed. */
    boolean isPlaced(Course course) {
        return slotOf.containsKey(course);
    }

    /** Courses currently placed in {@code slot} (never {@code null}). */
    List<Course> coursesInSlot(TimeSlot slot) {
        List<Course> list = coursesIn.get(slot);
        return list == null ? List.of() : list;
    }

    /** Number of exams {@code student} has on {@code date}. */
    int examsOn(Student student, LocalDate date) {
        Map<LocalDate, Integer> perDay = examsPerDay.get(student);
        return perDay == null ? 0 : perDay.getOrDefault(date, 0);
    }

    /**
     * Places {@code course} in {@code slot} with the given room allocation
     * and updates all bookkeeping maps.
     *
     * @param allocation the allocation for <em>all</em> courses of the slot
     *                   after {@code course} has been added; may be
     *                   {@code null} if rooms are not tracked
     * @throws IllegalStateException if {@code course} is already placed
     */
    void place(Course course, TimeSlot slot, SlotAllocation allocation) {
        if (course == null || slot == null) throw new IllegalArgumentException("Course and slot are required.");
        if (slotOf.containsKey(course)) {
            throw new IllegalStateException("Course " + course.getCourseCode() + " is already placed.");
        }
        slotOf.put(course, slot);
        coursesIn.computeIfAbsent(slot, k -> new ArrayList<>()).add(course);

        LocalDate date = slot.getDate();
        for (Student s : course.getEnrolledStudents()) {
            examsPerDay.computeIfAbsent(s, k -> new HashMap<>()).merge(date, 1, Integer::sum);
        }

        roomsBeforePlace.put(course, rooms.get(slot));
        if (allocation != null) rooms.put(slot, allocation);
    }

    /**
     * Removes the placement of {@code course} and reverses all bookkeeping
     * changes made by the corresponding {@link #place} call. Does nothing if
     * the course is not placed.
     */
    void remove(Course course) {
        TimeSlot slot = slotOf.remove(course);
        if (slot == null) return;

        List<Course> inSlot = coursesIn.get(slot);
        if (inSlot != null) {
            inSlot.remove(course);
            if (inSlot.isEmpty()) coursesIn.remove(slot);
        }

        LocalDate date = slot.getDate();
        for (Student s : course.getEnrolledStudents()) {
            Map<LocalDate, Integer> perDay = examsPerDay.get(s);
            if (perDay == null) continue;
            int left = perDay.getOrDefault(date, 0) - 1;
            if (left > 0) perDay.put(date, left);
            else perDay.remove(date);
            if (perDay.isEmpty()) examsPerDay.remove(s);
        }

        SlotAllocation before = roomsBeforePlace.remove(course);
        if (before != null) rooms.put(slot, before);
        else rooms.remove(slot);
    }

    /**
     * Returns an independent deep copy of this partial timetable, suitable
     * for passing to a concurrent branch of the search. Domain objects
     * (courses, students, slots, allocations) are shared, the maps and lists
     * are not.
     */
    PartialTimetable copy() {
        PartialTimetable c = new PartialTimetable();
        c.slotOf = new LinkedHashMap<>(slotOf);
        for (Map.Entry<TimeSlot, List<Course>> e : coursesIn.entrySet()) {
            c.coursesIn.put(e.getKey(), new ArrayList<>(e.getValue()));
        }
        for (Map.Entry<Student, Map<LocalDate, Integer>> e : examsPerDay.entrySet()) {
            c.examsPerDay.put(e.getKey(), new HashMap<>(e.getValue()));
        }
        c.rooms = new HashMap<>(rooms);
        c.roomsBeforePlace = new HashMap<>(roomsBeforePlace);
        return c;
    }
}
