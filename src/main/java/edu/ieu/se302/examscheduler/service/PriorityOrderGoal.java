package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Schedule;

/**
 * Optimisation goal that schedules higher-priority courses earlier in the
 * exam period (OFR2).
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class PriorityOrderGoal implements OptimizationGoal {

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
