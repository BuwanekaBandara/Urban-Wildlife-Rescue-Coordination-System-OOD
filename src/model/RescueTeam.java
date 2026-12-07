package model;

import exceptions.InvalidAnimalTypeException;
import exceptions.InvalidTeamException;
import exceptions.TeamUnavailableException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RescueTeam {
    public static final String ID_PREFIX = "TEAM";
    public static final String ID_RULE = "Use TEAM followed by digits, e.g. TEAM-03 or TEAM03.";

    private final String teamId;
    private final List<String> members;
    private final List<String> supportedAnimals;
    private final List<String> skills;
    private final List<Equipment> equipment;
    private final int maxCapacity;

    private int currentWorkload;
    private boolean markedUnavailable;

    public RescueTeam(String teamId, List<String> members, List<String> supportedAnimals, List<String> skills,
                      List<Equipment> equipment, int maxCapacity) throws InvalidTeamException {
        if (!isValidTeamId(teamId)) {
            throw new InvalidTeamException("Invalid team ID: '" + teamId + "'. " + ID_RULE);
        }
        this.teamId = teamId.trim().toUpperCase();
        this.members = cleanList(members, "team member");
        this.skills = cleanList(skills, "rescue skill");
        List<String> animals = new ArrayList<>();
        for (String animal : cleanList(supportedAnimals, "supported animal type")) {
            try {
                String type = AnimalFactory.normaliseType(animal);
                if (!animals.contains(type)) {
                    animals.add(type);
                }
            } catch (InvalidAnimalTypeException e) {
                throw new InvalidTeamException("Team " + this.teamId + ": " + e.getMessage(), e);
            }
        }
        this.supportedAnimals = Collections.unmodifiableList(animals);
        this.equipment = new ArrayList<>();
        if (equipment != null) {
            for (Equipment item : equipment) {
                if (item != null) {
                    this.equipment.add(item);
                }
            }
        }
        if (maxCapacity < 1 || maxCapacity > 20) {
            throw new InvalidTeamException("Maximum simultaneous incidents must be between 1 and "+ 20 + ".");
        }
        this.maxCapacity = maxCapacity;
        this.currentWorkload = 0;
        this.markedUnavailable = false;
    }

    public static boolean isValidTeamId(String teamId) {
        return teamId != null && teamId.trim().toUpperCase().matches(ID_PREFIX + "-?\\d{1,9}");
    }

    private static List<String> cleanList(List<String> values, String label) throws InvalidTeamException {
        List<String> cleaned = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.trim().isEmpty()) {
                    cleaned.add(value.trim());
                }
            }
        }
        if (cleaned.isEmpty()) {
            throw new InvalidTeamException("At least one " + label + " is required.");
        }
        return Collections.unmodifiableList(cleaned);
    }

    public synchronized boolean isAvailable() {
        return !markedUnavailable && currentWorkload < maxCapacity;
    }

    public synchronized TeamStatus getStatus() {
        if (markedUnavailable) {
            return TeamStatus.UNAVAILABLE;
        }
        return currentWorkload >= maxCapacity ? TeamStatus.ASSIGNED : TeamStatus.AVAILABLE;
    }

    public synchronized void setMarkedUnavailable(boolean markedUnavailable) {
        this.markedUnavailable = markedUnavailable;
    }

    public boolean canHandleAnimal(String animalType) {
        if (animalType == null) {
            return false;
        }
        for (String animal : supportedAnimals) {
            if (animal.equalsIgnoreCase(animalType.trim())) {
                return true;
            }
        }
        return false;
    }

    public List<String> getMissingSkills(List<String> requiredSkills) {
        List<String> missing = new ArrayList<>();
        if (requiredSkills == null) {
            return missing;
        }
        for (String required : requiredSkills) {
            if (required == null || required.trim().isEmpty()) {
                continue;
            }
            boolean found = false;
            for (String skill : skills) {
                if (skill.equalsIgnoreCase(required.trim())) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                missing.add(required.trim());
            }
        }
        return missing;
    }

    public boolean hasRequiredSkills(List<String> requiredSkills) {
        return getMissingSkills(requiredSkills).isEmpty();
    }

    public List<String> getMissingEquipment(List<String> requiredEquipment) {
        List<String> missing = new ArrayList<>();
        if (requiredEquipment == null) {
            return missing;
        }
        for (String required : requiredEquipment) {
            if (required == null || required.trim().isEmpty()) {
                continue;
            }
            boolean found = false;
            for (Equipment item : equipment) {
                if (item.matches(required)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                missing.add(required.trim());
            }
        }
        return missing;
    }

    public boolean hasRequiredEquipment(List<String> requiredEquipment) {
        return getMissingEquipment(requiredEquipment).isEmpty();
    }

    synchronized void increaseWorkload() throws TeamUnavailableException {
        if (!isAvailable()) {
            throw new TeamUnavailableException("Team " + teamId + " is " + getStatus() + " (" + currentWorkload + "/" + maxCapacity + " incidents).");
        }
        currentWorkload++;
    }

    public synchronized void decreaseWorkload() {
        if (currentWorkload > 0) {
            currentWorkload--;
        }
    }

    public synchronized void resetWorkload() {
        currentWorkload = 0;
    }

    public synchronized void restoreOneIncident() {
        currentWorkload++;
    }

    public String getTeamId() {
        return teamId;
    }

    public List<String> getMembers() {
        return members;
    }

    public List<String> getSupportedAnimals() {
        return supportedAnimals;
    }

    public List<String> getSkills() {
        return skills;
    }

    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }

    public int getMaxCapacity() {
        return maxCapacity;
    }

    public synchronized int getCurrentWorkload() {
        return currentWorkload;
    }

    public synchronized String getWorkloadText() {
        return currentWorkload + "/" + maxCapacity;
    }

    public String toDetailedString() {
        return "Team ID     : " + teamId + '\n'
                + "Status      : " + getStatus() + " (workload " + getWorkloadText() + ")\n"
                + "Members     : " + String.join(", ", members) + '\n'
                + "Animals     : " + String.join(", ", supportedAnimals) + '\n'
                + "Skills      : " + String.join(", ", skills) + '\n'
                + "Equipment   : " + (equipment.isEmpty() ? "None" : equipment.toString().replaceAll("[\\[\\]]", ""));
    }

    @Override
    public String toString() {
        return teamId + " | " + getStatus() + " | workload " + getWorkloadText()+ " | animals " + supportedAnimals + " | skills " + skills;
    }
}
