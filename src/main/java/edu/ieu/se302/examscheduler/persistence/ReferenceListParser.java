package edu.ieu.se302.examscheduler.persistence;

import java.nio.file.Path;
import java.util.Set;

/**
 * Parses a plain-text reference list (one identifier per line) into a
 * {@link Set} of ID strings. Used to load the authoritative student and
 * course code lists before cross-validating the enrolment file.
 *
 * <p>Design Document: Sections 5.3, 6, 10 — Persistence Layer<br>
 * Owner: Fatih</p>
 */
public class ReferenceListParser {

    /**
     * Reads all non-blank, non-comment lines from the file and returns
     * them as a set of identifier strings.
     *
     * @param filePath path to the reference list file
     * @return set of parsed identifiers
     * @throws FileFormatException if the file cannot be read or contains
     *                             malformed lines
     */
    public Set<String> parseIds(Path filePath) throws FileFormatException {
        throw new UnsupportedOperationException("TODO");
    }
}
