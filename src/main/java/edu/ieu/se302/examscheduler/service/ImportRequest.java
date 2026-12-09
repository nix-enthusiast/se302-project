package edu.ieu.se302.examscheduler.service;

import java.nio.file.Path;

/**
 * Carries the file paths chosen by the user in the import dialog.
 * Any component may be {@code null} if the user did not submit that file.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Fatih</p>
 *
 * @param classroomFile   path to the classroom definition file, or {@code null}
 * @param enrollmentFile  path to the enrolment file, or {@code null}
 * @param studentListFile path to the student reference list, or {@code null}
 * @param courseListFile  path to the course reference list, or {@code null}
 */
public record ImportRequest(
        java.nio.file.Path classroomFile,
        java.nio.file.Path enrollmentFile,
        java.nio.file.Path studentListFile,
        java.nio.file.Path courseListFile) {
}
