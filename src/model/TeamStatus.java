package model;

import exceptions.InvalidTeamException;

public enum TeamStatus {
    AVAILABLE("Available"),
    ASSIGNED("Assigned"),
    UNAVAILABLE("Unavailable");

    private final String displayName;

    TeamStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static TeamStatus fromString(String text) throws InvalidTeamException {
        if (text != null) {
            String value = text.trim();
            for (TeamStatus status : values()) {
                if (status.displayName.equalsIgnoreCase(value)) {
                    return status;
                }
            }
        }
        throw new InvalidTeamException("Invalid team status");
    }

    @Override
    public String toString() {
        return displayName;
    }
}
