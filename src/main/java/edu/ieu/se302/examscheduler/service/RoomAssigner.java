package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;

import java.util.List;
import java.util.Optional;

/**
 * Assigns classrooms to the courses scheduled in a single time slot.
 *
 * <p>Design Document: Section 5.2, 9.6 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class RoomAssigner {

    /**
     * Attempts to assign classrooms for all courses in a single slot.
     *
     * @param coursesInSlot     courses that need rooms in this slot
     * @param classrooms        all available classrooms
     * @param sameBlockAndFloor if {@code true}, all rooms for the same slot
     *                          must share building block and floor (OFR1)
     * @param preference        room-selection strategy
     * @return an {@link Optional} containing a {@link SlotAllocation} on
     *         success, or empty if no feasible assignment exists
     */
    public Optional<SlotAllocation> assignSlot(List<Course> coursesInSlot,
                                               List<Classroom> classrooms,
                                               boolean sameBlockAndFloor,
                                               RoomPreference preference) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns {@code true} if the total capacity of {@code classrooms} is
     * sufficient to seat all students in {@code coursesInSlot}.
     */
    public boolean roomsSuffice(List<Course> coursesInSlot,
                                List<Classroom> classrooms) {
        throw new UnsupportedOperationException("TODO");
    }
}
