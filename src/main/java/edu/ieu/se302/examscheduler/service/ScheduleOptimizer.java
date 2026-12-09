package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Schedule;

import java.util.function.BooleanSupplier;

/**
 * Post-processes a valid schedule to improve its quality according to a
 * given {@link OptimizationGoal} (optional feature OFR2).
 *
 * <p>Design Document: Section 5.2, 9.9 — Service Layer<br>
 * Owner: Deniz</p>
 */
public class ScheduleOptimizer {

    private final ConstraintChecker checker;

    /**
     * Creates a ScheduleOptimizer backed by the given constraint checker.
     *
     * @param checker used to validate moves during optimisation
     */
    public ScheduleOptimizer(ConstraintChecker checker) {
        this.checker = checker;
    }

    /**
     * Attempts to improve {@code validSchedule} with respect to {@code goal}.
     *
     * @param validSchedule the starting (already valid) schedule
     * @param data          imported domain data
     * @param goal          the quality objective to optimise
     * @param options       scheduling options (search limits etc.)
     * @param cancelled     supplier polled to allow early cancellation
     * @return an improved schedule that is still valid
     */
    public Schedule optimize(Schedule validSchedule,
                             ImportedData data,
                             OptimizationGoal goal,
                             SchedulingOptions options,
                             BooleanSupplier cancelled) {
        throw new UnsupportedOperationException("TODO");
    }
}
