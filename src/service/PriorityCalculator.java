package service;

import exceptions.InvalidPriorityException;
import model.Animal;
import model.PriorityLevel;
import model.RescueIncident;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PriorityCalculator {
    public static final int DANGER_POINTS = 40;
    public static final int POINTS_PER_ANIMAL = 2;
    public static final int MAX_COUNT_POINTS = 20;
    public static final int HIGH_RISK_LOCATION_POINTS = 20;
    public static final int MEDIUM_RISK_LOCATION_POINTS = 15;

    private static final List<String> HIGH_RISK_LOCATIONS = Collections.unmodifiableList(Arrays.asList("school", "hospital", "public", "park", "road", "highway", "street", "market", "playground", "station"));
    private static final List<String> MEDIUM_RISK_LOCATIONS = Collections.unmodifiableList(Arrays.asList("residence", "private", "commercial", "house", "home", "office", "building", "construction", "factory"));

    public int calculateScore(RescueIncident incident) throws InvalidPriorityException {
        if (incident == null || incident.getAnimal() == null) {
            throw new InvalidPriorityException("Cannot assess priority: incident or animal details are missing.");
        }
        Animal animal = incident.getAnimal();
        if (animal.getCondition() == null || animal.getCount() < 1) {
            throw new InvalidPriorityException("Cannot assess priority for " + incident.getIncidentId() + ": condition or number of animals is invalid.");
        }
        int score = animal.calculateRiskFactor();
        score += animal.getCondition().getPriorityWeight();
        if (animal.getCount() > 1) {
            score += Math.min(animal.getCount() * POINTS_PER_ANIMAL, MAX_COUNT_POINTS);
        }
        if (incident.isImmediateDanger()) {
            score += DANGER_POINTS;
        }
        score += getLocationRisk(incident.getLocation());
        return score;
    }

    public int getLocationRisk(String location) {
        if (location == null) {
            return 0;
        }

        List<String> words = Arrays.asList(location.toLowerCase().split("[^a-z]+"));
        for (String keyword : HIGH_RISK_LOCATIONS) {
            if (words.contains(keyword) || words.contains(keyword + "s")) {
                return HIGH_RISK_LOCATION_POINTS;
            }
        }
        for (String keyword : MEDIUM_RISK_LOCATIONS) {
            if (words.contains(keyword) || words.contains(keyword + "s")) {
                return MEDIUM_RISK_LOCATION_POINTS;
            }
        }
        return 0;
    }

    public PriorityLevel assess(RescueIncident incident) throws InvalidPriorityException {
        int score = calculateScore(incident);
        PriorityLevel level = PriorityLevel.fromScore(score);
        incident.applyPriority(score, level);
        return level;
    }
}
