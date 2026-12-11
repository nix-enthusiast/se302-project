package edu.ieu.se302.examscheduler.model;

public class Classroom {

    private String roomId;
    private final int capacity;
    private String buildingBlock;
    /** optional floor information (OFR1). */
    private int floor;

    public Classroom(String roomId, int capacity) {
        this.roomId = roomId;
        this.capacity = capacity;
    }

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

    public boolean isSameBlockAndFloor(Classroom c) {
        return c != null && buildingBlock != null && !buildingBlock.isBlank()
                && c.buildingBlock != null && !c.buildingBlock.isBlank()
                && buildingBlock.equals(c.buildingBlock) && floor == c.floor;
    }
}
