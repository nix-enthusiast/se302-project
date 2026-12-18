package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ConflictGraphBuilder} and {@link ConflictGraph}
 * (Design Document 9.3, FR13).
 *
 * <p>Owner: Hüseyin</p>
 */
class ConflictGraphBuilderTest {

    private final ConflictGraphBuilder builder = new ConflictGraphBuilder();

    private static Course course(String code, Student... students) {
        Course c = new Course(code);
        for (Student s : students) c.addStudent(s);
        return c;
    }

    /** The example of Section 9.3: s1 = {A, B, C}, s2 = {C, D}. */
    @Test
    void designExample_buildsExpectedEdges() {
        Student s1 = new Student("s1");
        Student s2 = new Student("s2");
        Course a = course("A", s1);
        Course b = course("B", s1);
        Course c = course("C", s1, s2);
        Course d = course("D", s2);

        ConflictGraph g = builder.build(List.of(a, b, c, d));

        assertTrue(g.areInConflict(a, b));
        assertTrue(g.areInConflict(a, c));
        assertTrue(g.areInConflict(b, c));
        assertTrue(g.areInConflict(c, d));
        assertFalse(g.areInConflict(a, d));
        assertFalse(g.areInConflict(b, d));

        assertEquals(Set.of(c), g.neighbours(d));
        assertEquals(3, g.degree(c));
        assertEquals(1, g.degree(d));
        assertEquals(4, g.courses().size());
    }

    @Test
    void sharedStudents_countsEveryCommonStudent() {
        Student s1 = new Student("s1");
        Student s2 = new Student("s2");
        Student s3 = new Student("s3");
        Course a = course("A", s1, s2, s3);
        Course b = course("B", s1, s2);

        ConflictGraph g = builder.build(List.of(a, b));

        assertEquals(2, g.sharedStudents(a, b));
        assertEquals(2, g.sharedStudents(b, a));
    }

    @Test
    void courseWithoutSharedStudents_isIsolatedNode() {
        Course a = course("A", new Student("s1"));
        Course b = course("B", new Student("s2"));

        ConflictGraph g = builder.build(List.of(a, b));

        assertEquals(0, g.degree(a));
        assertTrue(g.neighbours(a).isEmpty());
        assertFalse(g.areInConflict(a, b));
        assertEquals(2, g.courses().size());
    }

    @Test
    void unknownCourse_hasNoNeighbours() {
        ConflictGraph g = builder.build(List.of(course("A", new Student("s1"))));
        Course other = new Course("X");

        assertEquals(0, g.degree(other));
        assertTrue(g.neighbours(other).isEmpty());
        assertEquals(0, g.sharedStudents(other, other));
    }

    @Test
    void enrolmentsInCoursesOutsideTheList_areIgnored() {
        Student s1 = new Student("s1");
        Course a = course("A", s1);
        course("OUTSIDE", s1);           // s1 also takes a course that is not scheduled

        ConflictGraph g = builder.build(List.of(a));

        assertEquals(0, g.degree(a));
    }

    @Test
    void emptyOrNullInput_givesEmptyGraph() {
        assertTrue(builder.build(List.of()).courses().isEmpty());
        assertTrue(builder.build(null).courses().isEmpty());
    }

    @Test
    void greedyClique_findsTheTriangle() {
        Student s1 = new Student("s1");
        Student s2 = new Student("s2");
        Course a = course("A", s1);
        Course b = course("B", s1);
        Course c = course("C", s1, s2);
        Course d = course("D", s2);

        List<Course> clique = builder.build(List.of(a, b, c, d)).greedyClique();

        assertEquals(3, clique.size());
        assertTrue(clique.containsAll(List.of(a, b, c)));
    }

    @Test
    void greedyClique_isAlwaysPairwiseConflicting() {
        // Ring of 8 courses where each student links course i and i+1, plus one hub student.
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 8; i++) courses.add(new Course("C" + i));
        for (int i = 0; i < 8; i++) {
            Student s = new Student("ring" + i);
            courses.get(i).addStudent(s);
            courses.get((i + 1) % 8).addStudent(s);
        }
        Student hub = new Student("hub");
        courses.get(0).addStudent(hub);
        courses.get(2).addStudent(hub);
        courses.get(4).addStudent(hub);

        ConflictGraph g = builder.build(courses);
        List<Course> clique = g.greedyClique();

        assertFalse(clique.isEmpty());
        for (Course x : clique) {
            for (Course y : clique) {
                if (x != y) assertTrue(g.areInConflict(x, y), x.getCourseCode() + "-" + y.getCourseCode());
            }
        }
        assertEquals(3, clique.size());   // {C0, C2, C4} via the hub student
    }

    @Test
    void completeGraph_cliqueContainsEveryCourse() {
        Student everyone = new Student("all");
        List<Course> courses = new ArrayList<>();
        for (int i = 0; i < 25; i++) courses.add(course(String.format("C%02d", i), everyone));

        assertEquals(25, builder.build(courses).greedyClique().size());
    }
}
