package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.ExamPeriod;

import java.util.List;

/**
 * Suggests and applies relaxations of the exam period when no feasible
 * schedule exists (ASM-10 / Design Document 9.8).
 *
 * <p>Design Document: Sections 5.2, 9.8 — Service Layer<br>
 * Owner: Hüseyin</p>
 */
public class RelaxationPolicy {

    /**
     * Analyses why {@code failure} occurred and proposes a list of period
     * relaxations that might make scheduling feasible.
     *
     * @param failure the failed scheduling result
     * @param period  the original exam period
     * @param data    imported domain data
     * @return ordered list of relaxation suggestions (most promising first)
     */
    public List<RelaxationOption> suggest(SchedulingResult failure,
                                          ExamPeriod period,
                                          ImportedData data) {
        throw new UnsupportedOperationException("TODO");
    }

    /**
     * Mutates {@code period} by applying the given {@code option}.
     *
     * @param period the exam period to modify
     * @param option the relaxation to apply
     */
    public void apply(ExamPeriod period, RelaxationOption option) {
        throw new UnsupportedOperationException("TODO");
    }
}
