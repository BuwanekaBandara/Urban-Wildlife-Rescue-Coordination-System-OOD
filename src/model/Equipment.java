package model;

import exceptions.InvalidTeamException;

public class Equipment {
    private final String equipmentId;
    private final String name;
    private boolean operational;

    public Equipment(String equipmentId, String name, boolean operational) throws InvalidTeamException {
        if (equipmentId == null || equipmentId.trim().isEmpty()) {
            throw new InvalidTeamException("Equipment ID cannot be empty.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidTeamException("Equipment name cannot be empty.");
        }
        this.equipmentId = equipmentId.trim();
        this.name = name.trim();
        this.operational = operational;
    }

    public String getEquipmentId() {
        return equipmentId;
    }

    public String getName() {
        return name;
    }

    public synchronized boolean isOperational() {
        return operational;
    }

    public synchronized void setOperational(boolean operational) {
        this.operational = operational;
    }

    public boolean matches(String requiredName) {
        return requiredName != null && name.equalsIgnoreCase(requiredName.trim()) && isOperational();
    }

    @Override
    public String toString() {
        return name + (isOperational() ? "" : " (out of service)");
    }
}
