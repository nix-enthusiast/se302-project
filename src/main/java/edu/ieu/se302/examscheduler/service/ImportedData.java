package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Classroom;
import edu.ieu.se302.examscheduler.model.Course;
import edu.ieu.se302.examscheduler.model.Student;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Immutable snapshot of all data successfully imported from files.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Fatih</p>
 *
 * @param classrooms       list of parsed classrooms
 * @param courses          list of courses with enrolments populated
 * @param students         list of students
 * @param validStudentIds  set of authoritative student IDs
 * @param validCourseCodes set of authoritative course codes
 * @param classroomFile    path to the classroom file that was imported
 * @param enrollmentFile   path to the enrolment file that was imported
 * @param studentListFile  path to the student reference list that was imported
 * @param courseListFile   path to the course reference list that was imported
 */
public record ImportedData(
        List<Classroom> classrooms,
        List<Course> courses,
        List<Student> students,
        Set<String> validStudentIds,
        Set<String> validCourseCodes,
        Path classroomFile,
        Path enrollmentFile,
        Path studentListFile,
        Path courseListFile) {

    /**
     * Returns the total seat capacity across all classrooms.
     */
    public int totalCapacity() {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Returns the total number of (course, student) enrolment pairs.
     */
    public int totalEnrollments() {
        throw new UnsupportedOperationException("TODO");
    }
}
