package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Schedule;

import java.util.List;

/**
 * Result returned by the alternative-schedule search.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class AlternativeSearchResult {

    /** The alternative schedules found. */
    public List<Schedule> alternatives;

    /**
     * {@code true} if the search space was fully explored (i.e. no more
     * alternatives exist beyond this list).
     */
    public boolean exhaustive;
    public List<String> inputErrors = List.of();
}
