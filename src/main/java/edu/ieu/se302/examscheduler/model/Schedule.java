package edu.ieu.se302.examscheduler.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * A complete (or partial) exam schedule: a set of {@link Exam} objects
 * placed within a given {@link ExamPeriod}.
 *
 * <p>The {@code valid} flag is set exclusively by {@code ConstraintChecker}
 * (ASM-08); no other class should write it directly.</p>
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class Schedule {

    private final ExamPeriod examPeriod;
    private List<Exam> exams;
    // set only by ConstraintChecker (ASM-08)
    private boolean valid;

    /**
     * Creates an empty schedule for the given exam period.
     *
     * @param examPeriod the period in which exams will be placed
     */
    public Schedule(ExamPeriod examPeriod) {
        this.examPeriod = examPeriod;
        this.exams = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

    public ExamPeriod getExamPeriod() {
        return examPeriod;
    }

    public List<Exam> getExams() {
        return exams;
    }

    public boolean isValid() {
        return valid;
    }

    /** Called only by {@code ConstraintChecker} (ASM-08). */
    public void setValid(boolean v) {
        this.valid = v;
    }

    // -------------------------------------------------------------------------
    // Queries
    // -------------------------------------------------------------------------

    /**
     * Returns all exams assigned to the classroom with the given room ID.
     */
    public List<Exam> getExamsByClassroom(String roomId) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns all exams in which the student with the given ID appears.
     */
    public List<Exam> getExamsByStudent(String studentId) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns the exam for the course identified by {@code courseCode},
     * or {@code null} if not found.
     */
    public Exam getExamsByCourse(String courseCode) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns all exams placed in the slot identified by date and slot index.
     */
    public List<Exam> getExamsBySlot(LocalDate d, int idx) {
        throw new UnsupportedOperationException("TODO");
    }
}
