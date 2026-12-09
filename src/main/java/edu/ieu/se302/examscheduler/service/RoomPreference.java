package edu.ieu.se302.examscheduler.service;

/**
 * Governs the room-assignment strategy used by {@code RoomAssigner}.
 *
 * <p>Design Document: Section 5.2 — Service Layer</p>
 */
public enum RoomPreference {
    /** Assign rooms so that the number of unused seats is minimised. */
    MIN_WASTE,
    /** Assign rooms so that the total number of rooms used is minimised. */
    MIN_ROOMS
}
