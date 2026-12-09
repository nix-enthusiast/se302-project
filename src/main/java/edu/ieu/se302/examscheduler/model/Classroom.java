package edu.ieu.se302.examscheduler.model;

/**
 * Represents a physical classroom that can host an exam.
 *
 * <p>Design Document: Section 5.1 — Domain Model<br>
 * Owner: Fatih</p>
 */
public class Classroom {

    private String roomId;
    private final int capacity;
    private String buildingBlock;
    /** Optional floor information (OFR1). */
    private int floor;

    /**
     * Creates a new Classroom.
     *
     * @param roomId   unique room identifier
     * @param capacity maximum number of seats
     */
    public Classroom(String roomId, int capacity) {
        this.roomId = roomId;
        this.capacity = capacity;
    }

    // -------------------------------------------------------------------------
    // Getters / setters
    // -------------------------------------------------------------------------

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getBuildingBlock() {
        return buildingBlock;
    }

    public void setBuildingBlock(String buildingBlock) {
        this.buildingBlock = buildingBlock;
    }

    public int getFloor() {
        return floor;
    }

    public void setFloor(int floor) {
        this.floor = floor;
    }

    // -------------------------------------------------------------------------
    // Computed
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if this classroom is in the same building block
     * and on the same floor as {@code c}.
     *
     * @param c the other classroom to compare
     */
    public boolean isSameBlockAndFloor(Classroom c) {
        throw new UnsupportedOperationException("TODO");
    }
}
