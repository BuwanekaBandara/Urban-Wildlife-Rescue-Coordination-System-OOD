package model;

import exceptions.InvalidIncidentDataException;

public enum IncidentStatus {
    PENDING_ASSIGNMENT("Pending Assignment"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String displayName;

    IncidentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isActive() {
        return this == ASSIGNED || this == IN_PROGRESS;
    }

    public boolean isClosed() {
        return this == COMPLETED || this == CANCELLED;
    }

    public boolean canChangeTo(IncidentStatus next) {
        if (next == null || next == this) {
            return false;
        }
        switch (this) {
            case ASSIGNED:
                return next == IN_PROGRESS || next == COMPLETED || next == CANCELLED;
            case IN_PROGRESS:
                return next == COMPLETED || next == CANCELLED;
            default:
                return false;
        }
    }

    public static IncidentStatus fromString(String text) throws InvalidIncidentDataException {
        if (text != null) {
            String value = text.trim();
            for (IncidentStatus status : values()) {
                if (status.displayName.equalsIgnoreCase(value)|| status.name().equalsIgnoreCase(value)) {
                    return status;
                }
            }
        }
        throw new InvalidIncidentDataException("Invalid incident status: '" + text + "'.");
    }

    @Override
    public String toString() {
        return displayName;
    }
}
