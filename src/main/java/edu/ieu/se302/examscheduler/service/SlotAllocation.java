package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Maps each course scheduled in a particular time slot to the list of
 * room assignments covering its students.
 *
 * <p>Instances are produced by {@link RoomAssigner#assignSlot} and are
 * treated as read-only afterwards.</p>
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class SlotAllocation {

    private Map<Course, List<ExamAssignment>> assignments;

    /** Creates an empty allocation (no course in the slot). */
    public SlotAllocation() {
        this(new LinkedHashMap<>());
    }

    /**
     * Creates an allocation from the given course-to-rooms map.
     *
     * @param assignments room assignments per course; copied defensively
     */
    public SlotAllocation(Map<Course, List<ExamAssignment>> assignments) {
        this.assignments = Collections.unmodifiableMap(new LinkedHashMap<>(assignments));
    }

    public Map<Course, List<ExamAssignment>> getAssignments() {
        return assignments;
    }

    /** Returns the room assignments of {@code course}, or an empty list. */
    public List<ExamAssignment> assignmentsOf(Course course) {
        return assignments.getOrDefault(course, List.of());
    }

    /** Returns the total number of classrooms used in this slot. */
    public int roomCount() {
        return assignments.values().stream().mapToInt(List::size).sum();
    }
}
