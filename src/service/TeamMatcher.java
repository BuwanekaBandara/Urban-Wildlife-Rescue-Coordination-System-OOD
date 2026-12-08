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
        final Map<RescueTeam, Integer> workloadSnapshot = new HashMap<>();
        for (RescueTeam team : availableTeams) {
            if (team.canHandleAnimal(animal.getAnimalType()) && team.hasRequiredSkills(animal.getRequiredSkills()) && team.hasRequiredEquipment(animal.getSpecialRequirements())) {
                suitable.add(team);
                workloadSnapshot.put(team, team.getCurrentWorkload());
            }
        }
        suitable.sort((a, b) -> {
            int byWorkload = Integer.compare(workloadSnapshot.get(a), workloadSnapshot.get(b));
            return byWorkload != 0 ? byWorkload : a.getTeamId().compareTo(b.getTeamId());
        });
        return suitable;
    }

    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> allTeams) {
        return checkTeamSuitability(incident, searchAvailableTeams(allTeams));
    }
}
