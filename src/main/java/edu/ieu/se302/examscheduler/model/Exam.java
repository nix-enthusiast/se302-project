package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents the scheduling of one course's exam: the course being examined,
 * the time slot it occupies, and the room assignments for all sitting students.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class Exam {

    private Course course;
    private final TimeSlot timeSlot;
    private List<ExamAssignment> assignments;

    /**
     * Creates a new Exam.
     *
     * @param course   the course being examined
     * @param timeSlot the fixed time slot for this exam
     */
    public Exam(Course course, TimeSlot timeSlot) {
        this.course = course;
        this.timeSlot = timeSlot;
        this.assignments = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

    public Course getCourse() {
        return course;
    }

    public void setCourse(Course course) {
        this.course = course;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public List<ExamAssignment> getAssignments() {
        return assignments;
    }

    // -------------------------------------------------------------------------
    // Mutations / computed
    // -------------------------------------------------------------------------

    /**
     * Appends a room assignment to this exam.
     *
     * @param ea the assignment to add
     */
    public void addAssignment(ExamAssignment ea) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns the total number of seats assigned across all classrooms.
     */
    public int getTotalAssignedSeats() {
        throw new UnsupportedOperationException("TODO");
    }
}
