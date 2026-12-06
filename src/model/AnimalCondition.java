package model;

import exceptions.InvalidIncidentDataException;

public enum AnimalCondition {
    INJURED("Injured", 20),
    TRAPPED("Trapped", 15),
    ABANDONED("Abandoned", 10),
    DISPLACED("Displaced", 5);

    private final String displayName;
    private final int priorityWeight;

    AnimalCondition(String displayName, int priorityWeight) {
        this.displayName = displayName;
        this.priorityWeight = priorityWeight;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPriorityWeight() {
        return priorityWeight;
    }

    public static AnimalCondition fromString(String text) throws InvalidIncidentDataException {
        if (text != null) {
            String value = text.trim();
            for (AnimalCondition condition : values()) {
                if (condition.displayName.equalsIgnoreCase(value)) {
                    return condition;
                }
            }
        }
        throw new InvalidIncidentDataException("Invalid animal condition: '" + text + "'. Use injured, trapped, displaced or abandoned.");
    }

    @Override
    public String toString() {
        return displayName;
    }
}
