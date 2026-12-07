package model;

import exceptions.InvalidPriorityException;

public enum PriorityLevel {
    CRITICAL("Critical", 80),
    HIGH("High", 50),
    MEDIUM("Medium", 25),
    LOW("Low", 0);

    private final String displayName;
    private final int minimumScore;

    PriorityLevel(String displayName, int minimumScore) {
        this.displayName = displayName;
        this.minimumScore = minimumScore;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getMinimumScore() {
        return minimumScore;
    }

    public static PriorityLevel fromScore(int score) throws InvalidPriorityException {
        if (score < 0) {
            throw new InvalidPriorityException("Priority score cannot be negative: ");
        }
        for (PriorityLevel level : values()) {
            if (score >= level.minimumScore) {
                return level;
            }
        }
        return LOW;
    }

    public static PriorityLevel fromString(String text) throws InvalidPriorityException {
        if (text != null) {
            String value = text.trim();
            for (PriorityLevel level : values()) {
                if (level.displayName.equalsIgnoreCase(value)) {
                    return level;
                }
            }
        }
        throw new InvalidPriorityException("Invalid priority level");
    }

    @Override
    public String toString() {
        return displayName;
    }
}
