package model;

public enum Actor {
    REPORTER("Reporter"),
    RESCUE_COORDINATOR("Rescue Coordinator"),
    RESCUE_TEAM("Rescue Team");

    private final String displayName;

    Actor(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
