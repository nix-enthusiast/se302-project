package edu.ieu.se302.examscheduler.service;

import java.time.Duration;

/**
 * User-configurable options that control the scheduling algorithm's
 * behaviour, including search limits and optimisation goals.
 *
 * <p>Design Document: Section 5.2 — Service Layer</p>
 */
public class SchedulingOptions {

    private boolean sameBlockAndFloor = false;
    private OptimizationGoal goal = null;
    private int maxSearchNodes = 100_000;
    private Duration maxSearchTime = Duration.ofSeconds(30);

    // -------------------------------------------------------------------------
    // Getters / setters — fully implemented
    // -------------------------------------------------------------------------

    public boolean isSameBlockAndFloor() {
        return sameBlockAndFloor;
    }

    public void setSameBlockAndFloor(boolean sameBlockAndFloor) {
        this.sameBlockAndFloor = sameBlockAndFloor;
    }

    public OptimizationGoal getGoal() {
        return goal;
    }

    public void setGoal(OptimizationGoal goal) {
        this.goal = goal;
    }

    public int getMaxSearchNodes() {
        return maxSearchNodes;
    }

    public void setMaxSearchNodes(int maxSearchNodes) {
        this.maxSearchNodes = maxSearchNodes;
    }

    public Duration getMaxSearchTime() {
        return maxSearchTime;
    }

    public void setMaxSearchTime(Duration maxSearchTime) {
        this.maxSearchTime = maxSearchTime;
    }
}
