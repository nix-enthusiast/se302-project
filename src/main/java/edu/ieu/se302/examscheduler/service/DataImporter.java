package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.persistence.ClassroomFileParser;
import edu.ieu.se302.examscheduler.persistence.EnrollmentFileParser;
import edu.ieu.se302.examscheduler.persistence.FileFormatException;
import edu.ieu.se302.examscheduler.persistence.ReferenceListParser;

/**
 * Orchestrates the all-or-nothing import of classroom, enrolment, and
 * reference-list files.
 *
 * <p>If any file fails to parse, the previous {@link ImportedData} snapshot
 * is preserved unchanged (Sections 9.2 and 10.2).</p>
 *
 * <p>Design Document: Section 5.2, 9.2 — Service Layer<br>
 * Owner: Fatih</p>
 */
public class DataImporter {

    private final ClassroomFileParser classroomParser;
    private final EnrollmentFileParser enrollmentParser;
    private final ReferenceListParser referenceListParser;

    /**
     * Creates a DataImporter with the given file-parser collaborators.
     *
     * @param cp classroom file parser
     * @param ep enrolment file parser
     * @param rp reference-list parser
     */
    public DataImporter(ClassroomFileParser cp,
                        EnrollmentFileParser ep,
                        ReferenceListParser rp) {
        this.classroomParser = cp;
        this.enrollmentParser = ep;
        this.referenceListParser = rp;
    }

    /**
     * Attempts to import the files described by {@code request}.
     *
     * <p>This is an all-or-nothing operation: if any file parse fails the
     * method throws {@link FileFormatException} and {@code current} is
     * returned unchanged by the caller (Sections 9.2 and 10.2).</p>
     *
     * @param request import request carrying the file paths to load
     * @param current the existing imported data (kept on failure)
     * @return a new {@link ImportedData} snapshot on success
     * @throws FileFormatException if any file cannot be parsed
     */
    public ImportedData importFiles(ImportRequest request, ImportedData current)
            throws FileFormatException {
        throw new UnsupportedOperationException("TODO");
    }
}
