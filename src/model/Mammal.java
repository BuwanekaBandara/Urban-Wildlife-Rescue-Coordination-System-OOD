package model;

import exceptions.InvalidIncidentDataException;

import java.util.Collections;
import java.util.List;

public class Mammal extends Animal { ;

    private final boolean aggressive;
    private final double weight;

    public Mammal(String species, AnimalCondition condition, int count, List<String> specialRequirements,boolean aggressive, double weight) throws InvalidIncidentDataException {
        super(species, condition, count, specialRequirements);
        if (Double.isNaN(weight) || weight < 0) {
            throw new InvalidIncidentDataException("Weight must not be less than 0.0 kg.");
        }
        this.aggressive = aggressive;
        this.weight = weight;
    }

    public boolean isAggressive() {
        return aggressive;
    }

    public double getWeight() {
        return weight;
    }

    @Override
    public String getAnimalType() {
        return "Mammal";
    }

    @Override
    public int calculateRiskFactor() {
        int score = 10;
        if (aggressive) {
            score += 20;
        }
        if (weight > 15) {
            score += 15;
        }
        return score;
    }

    @Override
    public List<String> getRequiredSkills() {
        if (aggressive) {
            return Collections.singletonList("Animal Restraint");
        }
        return Collections.emptyList();
    }

    @Override
    public String getAttributesCsv() {
        return aggressive + ";" + weight;
    }

    @Override
    public String describeAttributes() {
        return "Aggressive: " + (aggressive ? "Yes" : "No") + ", Weight: " + weight + " kg";
    }
}
