package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Schedule;

/**
 * Optimisation goal that spreads exams as evenly as possible across the
 * available exam days.
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class BalancedSpreadGoal implements OptimizationGoal {

    @Override
    public String getName() {
        throw new UnsupportedOperationException("TODO");
    }

    @Override
    public double score(Schedule s) {
        throw new UnsupportedOperationException("TODO");
    }

    @Override
    public RoomPreference roomPreference() {
        throw new UnsupportedOperationException("TODO");
    }
}
