package edu.ieu.se302.examscheduler.service;

import java.util.List;

/**
 * Result of the feasibility pre-check performed before the main search.
 * Contains the clique-based lower bound and any structural findings.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class FeasibilityReport {

    /** {@code true} if infeasibility has been proven mathematically. */
    public boolean provenInfeasible;

    /** Input errors require correcting the period, not a proof about the course set. */
    public boolean invalidPeriod;

    /** Adding dates or times cannot fix a course exceeding the applicable room capacity. */
    public boolean insufficientRoomCapacity;

    /** Human-readable explanations for each finding. */
    public List<String> findings;

    /** Size of the largest clique found in the conflict graph. */
    public int cliqueSize;

    /** Total number of independent-slot capacity units available. */
    public int independentSlotCapacity;
}
