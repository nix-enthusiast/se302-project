package edu.ieu.se302.examscheduler.service;

import edu.ieu.se302.examscheduler.model.Schedule;

/**
 * Strategy interface for schedule-quality objectives used by
 * {@code ScheduleOptimizer}.
 *
 * <p>Lower scores are better.</p>
 *
 * <p>Design Document: Section 5.2 — Service Layer<br>
 * Owner: Deniz</p>
 */
public interface OptimizationGoal {

    /**
     * Returns the human-readable name of this goal.
     */
    String getName();

    /**
     * Computes a quality score for the given schedule.
     * Lower values indicate a better schedule according to this goal.
     *
     * @param s the schedule to score
     * @return the score (lower is better)
     */
    double score(Schedule s);

    /**
     * Returns the room-assignment preference that pairs best with this goal.
     */
    RoomPreference roomPreference();
}
