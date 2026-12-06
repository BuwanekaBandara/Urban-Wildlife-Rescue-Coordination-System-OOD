package model;

import exceptions.InvalidIncidentDataException;

import java.util.Collections;
import java.util.List;

public class Reptile extends Animal {
    private final boolean venomous;

    public Reptile(String species, AnimalCondition condition, int count, List<String> specialRequirements,boolean venomous) throws InvalidIncidentDataException {
        super(species, condition, count, specialRequirements);
        this.venomous = venomous;
    }

    public boolean isVenomous() {
        return venomous;
    }

    @Override
    public String getAnimalType() {
        return "Reptile";
    }

    @Override
    public int calculateRiskFactor() {
        int score = 10;
        if (venomous) {
            score += 20;
        }
        return score;
    }

    @Override
    public List<String> getRequiredSkills() {
        if (venomous) {
            return Collections.singletonList("Venom Handling");
        }
        return Collections.emptyList();
    }

    @Override
    public String getAttributesCsv() {
        return String.valueOf(venomous);
    }

    @Override
    public String describeAttributes() {
        return "Venomous: " + (venomous ? "Yes" : "No");
    }
}
