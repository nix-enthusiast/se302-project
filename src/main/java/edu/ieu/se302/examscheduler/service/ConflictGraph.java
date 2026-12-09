package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;

import java.util.List;
import java.util.Set;

/**
 * Graph whose nodes are courses; two courses are connected by an edge when
 * they share at least one enrolled student (i.e. they cannot be scheduled
 * in the same time slot).
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class ConflictGraph {

    /**
     * Returns all courses that conflict with {@code c} (share at least one
     * student).
     */
    public Set<Course> neighbours(Course c) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns the degree (number of neighbours) of course {@code c}.
     */
    public int degree(Course c) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns the number of students enrolled in both {@code a} and
     * {@code b}.
     */
    public int sharedStudents(Course a, Course b) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns {@code true} if {@code a} and {@code b} share at least one
     * student.
     */
    public boolean areInConflict(Course a, Course b) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns a greedy clique — a maximal set of mutually conflicting courses.
     * Used as a lower bound on the number of slots required.
     */
    public List<Course> greedyClique() {
        throw new UnsupportedOperationException("TODO");
    }
}
