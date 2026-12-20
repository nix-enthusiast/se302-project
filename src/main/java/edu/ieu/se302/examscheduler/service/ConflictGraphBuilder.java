package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a {@link ConflictGraph} from a list of courses by analysing shared
 * student enrolments.
 *
 * <p>Design Document: Section 5.2, 9.3 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class ConflictGraphBuilder {

    /**
     * Constructs the conflict graph for the given course list.
     *
     * <p>Algorithm 9.3: every course becomes a node; for every student, each
     * unordered pair of the courses they take (among {@code courses}) adds 1
     * to the weight of that edge. Only the given courses are considered, so
     * enrolments in courses outside the list are ignored. The time is the sum
     * over all students of (courses of the student)<sup>2</sup>.</p>
     *
     * @param courses list of all courses to include in the graph
     * @return the populated conflict graph
     */
    public ConflictGraph build(List<Course> courses) {
        return build(courses, () -> false);
    }

    ConflictGraph build(List<Course> courses, java.util.function.BooleanSupplier stopped) {
        ConflictGraph graph = new ConflictGraph();
        if (courses == null) return graph;

        // student -> the courses of the list that the student takes, in list order
        Map<Student, List<Course>> coursesOfStudent = new LinkedHashMap<>();
        for (Course c : courses) {
            if (stopped.getAsBoolean()) return graph;
            if (c == null) continue;
            graph.addNode(c);
            for (Student s : c.getEnrolledStudents()) {
                List<Course> taken = coursesOfStudent.computeIfAbsent(s, k -> new ArrayList<>());
                if (!taken.contains(c)) taken.add(c);
            }
        }

        for (List<Course> taken : coursesOfStudent.values()) {
            for (int i = 0; i < taken.size(); i++) {
                if (stopped.getAsBoolean()) return graph;
                for (int j = i + 1; j < taken.size(); j++) {
                    graph.addWeight(taken.get(i), taken.get(j), 1);
                }
            }
        }
        return graph;
    }
}
