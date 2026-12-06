package model;

import exceptions.InvalidIncidentDataException;

import java.util.Collections;
import java.util.List;

public class Bird extends Animal {
    private final boolean canFly;
    private final double rescueHeight;

    public Bird(String species, AnimalCondition condition, int count, List<String> specialRequirements,boolean canFly, double rescueHeight) throws InvalidIncidentDataException {
        super(species, condition, count, specialRequirements);
        if (Double.isNaN(rescueHeight) || rescueHeight < 0) {
            throw new InvalidIncidentDataException("Rescue height must not be less than 0 metres.");
        }
        this.canFly = canFly;
        this.rescueHeight = rescueHeight;
    }

    public boolean canFly() {
        return canFly;
    }

    public double getRescueHeight() {
        return rescueHeight;
    }

    @Override
    public String getAnimalType() {
        return "Bird";
    }

    @Override
    public int calculateRiskFactor() {
        int score = 10;
        if (!canFly) {
            score += 10;
        }
        if (rescueHeight > 5) {
            score += 5;
        }
        return score;
    }

    @Override
    public List<String> getRequiredSkills() {
        if (rescueHeight > 5) {
            return Collections.singletonList("Climbing");
        }
        return Collections.emptyList();
    }

    @Override
    public String getAttributesCsv() {
        return canFly + ";" + rescueHeight;
    }

    @Override
    public String describeAttributes() {
        return "Can fly: " + (canFly ? "Yes" : "No") + ", Rescue height: " + rescueHeight + " m";
    }
}
