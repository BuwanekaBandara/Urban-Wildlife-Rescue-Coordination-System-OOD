package service;

import exceptions.DuplicateIncidentException;
import exceptions.IncidentNotFoundException;
import exceptions.InvalidIncidentDataException;
import exceptions.InvalidStatusTransitionException;
import exceptions.InvalidTeamException;
import exceptions.MissingEquipmentException;
import exceptions.MissingLocationException;
import exceptions.RescueSystemException;
import exceptions.TeamUnavailableException;
import model.Animal;
import model.IncidentStatus;
import model.PriorityLevel;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;

import java.util.ArrayList;
import java.util.List;

public class IncidentManager {
    private static final int FIRST_ID_NUMBER = 1000;
    private static final int LAST_ID_NUMBER = 999999999;

    private final List<RescueIncident> incidents = new ArrayList<>();
    private final List<RescueTeam> teams = new ArrayList<>();
    private final PriorityCalculator priorityCalculator;
    private final TeamMatcher teamMatcher;
    private int nextIdNumber = FIRST_ID_NUMBER;

    public IncidentManager() {
        this(new PriorityCalculator(), new TeamMatcher());
    }

    public IncidentManager(PriorityCalculator priorityCalculator, TeamMatcher teamMatcher) {
        this.priorityCalculator = priorityCalculator;
        this.teamMatcher = teamMatcher;
    }
    public synchronized String generateIncidentId() {
        if (nextIdNumber > LAST_ID_NUMBER) {
            nextIdNumber = FIRST_ID_NUMBER;
        }
        String id;
        do {
            id = RescueIncident.ID_PREFIX + nextIdNumber;
            nextIdNumber++;
        } while (findIncidentById(id) != null);
        return id;
    }

    public RescueIncident reportIncident(Animal animal, String location, boolean immediateDanger, Reporter reporter)
            throws RescueSystemException {
        if (animal == null) {
            throw new InvalidIncidentDataException("An incident must have an animal.");
        }
        if (location == null || location.trim().isEmpty()) {
            throw new MissingLocationException("Location is required to report an incident.");
        }
        if (reporter == null) {
            throw new InvalidIncidentDataException("Reporter details are required.");
        }
        String id = generateIncidentId();
        RescueIncident incident = new RescueIncident(id, animal, location, immediateDanger, reporter);
        priorityCalculator.assess(incident);
        addIncident(incident);
        return incident;
    }

    public synchronized void addIncident(RescueIncident incident) throws RescueSystemException {
        if (incident == null) {
            throw new InvalidIncidentDataException("Incident cannot be empty.");
        }
        if (incident.getLocation() == null || incident.getLocation().trim().isEmpty()) {
            throw new MissingLocationException("Incident " + incident.getIncidentId() + " has no location.");
        }
        if (findIncidentById(incident.getIncidentId()) != null) {
            throw new DuplicateIncidentException("Duplicate incident ID: " + incident.getIncidentId());
        }
        incidents.add(incident);
        int number = RescueIncident.parseIdNumber(incident.getIncidentId());
        if (number >= nextIdNumber) {
            nextIdNumber = number + 1;
        }
    }

    public synchronized void removeIncident(String incidentId) throws IncidentNotFoundException {
        RescueIncident incident = getIncident(incidentId);
        if (incident.getStatus().isActive() && incident.getAssignedTeam() != null) {
            incident.getAssignedTeam().decreaseWorkload();
        }
        incidents.remove(incident);
    }

    public synchronized RescueIncident findIncidentById(String incidentId) {
        if (incidentId == null) {
            return null;
        }
        for (RescueIncident incident : incidents) {
            if (incident.getIncidentId().equalsIgnoreCase(incidentId.trim())) {
                return incident;
            }
        }
        return null;
    }

    public synchronized RescueIncident getIncident(String incidentId) throws IncidentNotFoundException {
        RescueIncident incident = findIncidentById(incidentId);
        if (incident == null) {
            throw new IncidentNotFoundException("No incident found with ID '" + incidentId + "'.");
        }
        return incident;
    }

    public synchronized List<RescueIncident> getIncidentsByPriority() {
        List<RescueIncident> sorted = new ArrayList<>(incidents);
        sorted.sort(IncidentManager::comparePriority);
        return sorted;
    }

    public synchronized List<RescueIncident> getPendingIncidents() {
        List<RescueIncident> pending = new ArrayList<>();
        for (RescueIncident incident : getIncidentsByPriority()) {
            if (incident.getStatus() == IncidentStatus.PENDING_ASSIGNMENT) {
                pending.add(incident);
            }
        }
        return pending;
    }

    private static int comparePriority(RescueIncident a, RescueIncident b) {
        int byLevel = Integer.compare(levelRank(a), levelRank(b));
        if (byLevel != 0) {
            return byLevel;
        }
        int byScore = Integer.compare(b.getPriorityScore(), a.getPriorityScore());
        if (byScore != 0) {
            return byScore;
        }
        return Integer.compare(RescueIncident.parseIdNumber(a.getIncidentId()),
                RescueIncident.parseIdNumber(b.getIncidentId()));
    }

    private static int levelRank(RescueIncident incident) {
        PriorityLevel level = incident.getPriorityLevel();
        return level == null ? PriorityLevel.values().length : level.ordinal();
    }

    public PriorityCalculator getPriorityCalculator() {
        return priorityCalculator;
    }

    public synchronized void addTeam(RescueTeam team) throws InvalidTeamException {
        if (team == null) {
            throw new InvalidTeamException("Team cannot be empty.");
        }
        if (findTeamById(team.getTeamId()) != null) {
            throw new InvalidTeamException("Duplicate team ID: " + team.getTeamId());
        }
        teams.add(team);
    }

    public synchronized RescueTeam findTeamById(String teamId) {
        if (teamId == null) {
            return null;
        }
        for (RescueTeam team : teams) {
            if (team.getTeamId().equalsIgnoreCase(teamId.trim())) {
                return team;
            }
        }
        return null;
    }

    public synchronized RescueTeam getTeam(String teamId) throws InvalidTeamException {
        RescueTeam team = findTeamById(teamId);
        if (team == null) {
            throw new InvalidTeamException("No team found with ID '" + teamId + "'.");
        }
        return team;
    }

    public synchronized List<RescueTeam> getAllTeams() {
        return new ArrayList<>(teams);
    }

    public synchronized void setTeamAvailability(String teamId, boolean available) throws InvalidTeamException {
        getTeam(teamId).setMarkedUnavailable(!available);
    }

    public synchronized void recalculateTeamWorkloads() {
        for (RescueTeam team : teams) {
            team.resetWorkload();
        }
        for (RescueIncident incident : incidents) {
            RescueTeam team = incident.getAssignedTeam();
            if (team != null && incident.getStatus().isActive()) {
                team.restoreOneIncident();
            }
        }
    }

    public List<RescueTeam> findSuitableTeams(String incidentId)
            throws IncidentNotFoundException, InvalidStatusTransitionException {
        RescueIncident incident;
        List<RescueTeam> teamSnapshot;
        synchronized (this) {
            incident = getIncident(incidentId);
            teamSnapshot = new ArrayList<>(teams);
        }
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId()
                    + " is already " + incident.getStatus() + ".");
        }
        return teamMatcher.findSuitableTeams(incident, teamSnapshot);
    }

    public synchronized void assignTeam(String incidentId, String teamId) throws RescueSystemException {
        RescueIncident incident = getIncident(incidentId);
        RescueTeam team = getTeam(teamId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId()
                    + " is already " + incident.getStatus() + ".");
        }
        if (!team.isAvailable()) {
            throw new TeamUnavailableException("Team " + team.getTeamId() + " is " + team.getStatus()
                    + " (workload " + team.getWorkloadText() + ") and cannot take this incident.");
        }
        Animal animal = incident.getAnimal();
        if (!team.canHandleAnimal(animal.getAnimalType())) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " does not handle "
                    + animal.getAnimalType() + "s.");
        }
        List<String> missingSkills = team.getMissingSkills(animal.getRequiredSkills());
        if (!missingSkills.isEmpty()) {
            throw new InvalidTeamException("Team " + team.getTeamId() + " is missing required skills: "
                    + String.join(", ", missingSkills) + ".");
        }
        List<String> missingEquipment = team.getMissingEquipment(animal.getSpecialRequirements());
        if (!missingEquipment.isEmpty()) {
            throw new MissingEquipmentException("Team " + team.getTeamId()
                    + " does not have working equipment: " + String.join(", ", missingEquipment) + ".");
        }
        incident.assignTeam(team);
    }

    public synchronized void updateIncidentStatus(String incidentId, IncidentStatus newStatus)
            throws IncidentNotFoundException, InvalidStatusTransitionException {
        getIncident(incidentId).updateStatus(newStatus);
    }
}
