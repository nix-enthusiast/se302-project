package edu.ieu.se302.examscheduler.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Associates a classroom with the subset of students sitting the exam there.
 * A single {@link Exam} may have multiple ExamAssignments when students are
 * spread across several rooms.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class ExamAssignment {

    private final Classroom classroom;
    private List<Student> assignedStudents;

    /**
     * Creates a new ExamAssignment for the given classroom.
     *
     * @param classroom the room allocated for this portion of the exam
     */
    public ExamAssignment(Classroom classroom) {
        this.classroom = classroom;
        this.assignedStudents = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

    public Classroom getClassroom() {
        return classroom;
    }

    public List<Student> getAssignedStudents() {
        return assignedStudents;
    }

    // -------------------------------------------------------------------------
    // Computed
    // -------------------------------------------------------------------------

    /**
     * Returns the number of students currently assigned to this room.
     */
    public int getAssignedCount() {
        throw new UnsupportedOperationException("TODO");
    }
}
