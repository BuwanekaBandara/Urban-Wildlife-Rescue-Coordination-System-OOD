package model;

import exceptions.InvalidIncidentDataException;

import java.util.ArrayList;
import java.util.List;

public abstract class Animal {
    private final String species;
    private final AnimalCondition condition;
    private final int count;
    private final List<String> specialRequirements;

    protected Animal(String species, AnimalCondition condition, int count, List<String> specialRequirements)
            throws InvalidIncidentDataException {
        if (species == null || species.trim().isEmpty()) {
            throw new InvalidIncidentDataException("Species cannot be empty.");
        }
        if (condition == null) {
            throw new InvalidIncidentDataException("Animal condition is required.");
        }
        if (count < 1 || count >100) {
            throw new InvalidIncidentDataException("Number of animals must be between 1 and 100.");
        }
        this.species = species.trim();
        this.condition = condition;
        this.count = count;
        List<String> requirements = new ArrayList<>();
        if (specialRequirements != null) {
            for (String requirement : specialRequirements) {
                if (requirement != null && !requirement.trim().isEmpty()) {
                    requirements.add(requirement.trim().toLowerCase());
                }
            }
        }
        this.specialRequirements = requirements;
    }

    public String getSpecies() {
        return species;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    public int getCount() {
        return count;
    }

    public List<String> getSpecialRequirements() {
        return specialRequirements;
    }

    public abstract String getAnimalType();

    public abstract int calculateRiskFactor();

    public abstract List<String> getRequiredSkills();

    public abstract String getAttributesCsv();

    public abstract String describeAttributes();

    @Override
    public String toString() {
        return getAnimalType() + " (" + species + ") x" + count + ", " + condition;
    }
}
