package service;

import model.Animal;
import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TeamMatcher {
    public List<RescueTeam> searchAvailableTeams(List<RescueTeam> allTeams) {
        List<RescueTeam> available = new ArrayList<>();
        if (allTeams == null) {
            return available;
        }
        for (RescueTeam team : allTeams) {
            if (team.isAvailable()) {
                available.add(team);
            }
        }
        return available;
    }

    public List<RescueTeam> checkTeamSuitability(RescueIncident incident, List<RescueTeam> availableTeams) {
        List<RescueTeam> suitable = new ArrayList<>();
        if (incident == null || availableTeams == null) {
            return suitable;
        }
        Animal animal = incident.getAnimal();
        Map<RescueTeam, Integer> workloadSnapshot = new HashMap<>();
        for (RescueTeam team : availableTeams) {
            if (team.canHandleAnimal(animal.getAnimalType()) && team.hasRequiredSkills(animal.getRequiredSkills()) && team.hasRequiredEquipment(animal.getSpecialRequirements())) {
                suitable.add(team);
                workloadSnapshot.put(team, team.getCurrentWorkload());
            }
        }
        bubbleSort(suitable, workloadSnapshot);
        return suitable;
    }

    private void bubbleSort(List<RescueTeam> teams, Map<RescueTeam, Integer> workloads) {
        for (int pass = 0; pass < teams.size() - 1; pass++) {
            boolean swapped = false;
            for (int i = 0; i < teams.size() - 1 - pass; i++) {
                RescueTeam left = teams.get(i);
                RescueTeam right = teams.get(i + 1);
                if (shouldSwap(left, right, workloads)) {
                    teams.set(i, right);
                    teams.set(i + 1, left);
                    swapped = true;
                }
            }
            if (!swapped) {
                break;
            }
        }
    }

    private boolean shouldSwap(RescueTeam left, RescueTeam right, Map<RescueTeam, Integer> workloads) {
        int leftWorkload = workloads.get(left);
        int rightWorkload = workloads.get(right);
        if (leftWorkload != rightWorkload) {
            return leftWorkload > rightWorkload;
        }
        return left.getTeamId().compareTo(right.getTeamId()) > 0;
    }

    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> allTeams) {
        return checkTeamSuitability(incident, searchAvailableTeams(allTeams));
    }
}
