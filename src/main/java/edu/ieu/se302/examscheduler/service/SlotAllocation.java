package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.ExamAssignment;

import java.util.List;
import java.util.Map;

/**
 * Maps each course scheduled in a particular time slot to the list of
 * room assignments covering its students.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class SlotAllocation {

    private Map<Course, List<ExamAssignment>> assignments;

    public Map<Course, List<ExamAssignment>> getAssignments() {
        return assignments;
    }
}
