package service;

import concurrency.ConcurrentRescueProcessor;
import exceptions.FileOperationException;
import exceptions.IncidentNotFoundException;
import exceptions.InvalidStatusTransitionException;
import exceptions.InvalidTeamException;
import exceptions.RescueSystemException;
import filehandling.FileManager;
import model.Animal;
import model.Equipment;
import model.IncidentStatus;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class RescueCoordinator {
    private static final DateTimeFormatter REPORT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String DOUBLE_LINE = line('=');
    private static final String SINGLE_LINE = line('-');

    private final IncidentManager manager;
    private final FileManager fileManager;
    private final ConcurrentRescueProcessor concurrentProcessor;
    private final ActivityLog activityLog;

    public RescueCoordinator(IncidentManager manager, FileManager fileManager) {
        this.manager = manager;
        this.fileManager = fileManager;
        this.concurrentProcessor = new ConcurrentRescueProcessor(manager);
        this.activityLog = new ActivityLog(fileManager.getDataDirectory());
    }

    public ActivityLog getActivityLog() {
        return activityLog;
    }

    public IncidentManager getManager() {
        return manager;
    }

    public ConcurrentRescueProcessor getConcurrentProcessor() {
        return concurrentProcessor;
    }

    public List<String> loadData() throws FileOperationException {
        List<String> warnings = new ArrayList<>();
        List<RescueTeam> teams = fileManager.loadTeams();
        for (RescueTeam team : teams) {
            try {
                manager.addTeam(team);
            } catch (InvalidTeamException e) {
                warnings.add(FileManager.TEAMS_FILE_NAME + ": " + e.getMessage() + " (row skipped)");
            }
        }
        if (manager.getAllTeams().isEmpty()) {
            addDefaultTeams(warnings);
        }

        boolean incidentSkipped = false;
        for (RescueIncident incident : fileManager.loadIncidents(manager)) {
            try {
                manager.addIncident(incident);
            } catch (RescueSystemException e) {
                incidentSkipped = true;
                warnings.add(FileManager.INCIDENTS_FILE_NAME + ": " + e.getMessage() + " (row skipped)");
            }
        }
        if (incidentSkipped) {
            fileManager.backupIncidentsFile();
        }
        manager.recalculateTeamWorkloads();
        for (RescueTeam team : manager.getAllTeams()) {
            if (team.getCurrentWorkload() > team.getMaxCapacity()) {
                warnings.add("Team " + team.getTeamId() + " has " + team.getCurrentWorkload()
                        + " active incidents but a maximum of " + team.getMaxCapacity()
                        + ". It will not get new incidents until some are completed.");
            }
        }
        warnings.addAll(0, fileManager.drainWarnings());
        activityLog.record("Program started: loaded " + manager.getIncidentsByPriority().size() + " incidents and "
                + manager.getAllTeams().size() + " teams");
        for (String warning : warnings) {
            activityLog.record("Startup warning: " + warning);
        }
        return warnings;
    }

    private void addDefaultTeams(List<String> warnings) {
        try {
            manager.addTeam(new RescueTeam("TEAM-01", Arrays.asList("Alice", "Bob"),
                    Arrays.asList("Bird", "Mammal"), Arrays.asList("Climbing", "First Aid"),
                    Arrays.asList(new Equipment("EQ-1", "Climbing Rope", true),
                            new Equipment("EQ-2", "Bird Net", true),
                            new Equipment("EQ-3", "Animal Carrier", true)), 2));
            manager.addTeam(new RescueTeam("TEAM-02", Arrays.asList("Charlie", "Diana"),
                    Arrays.asList("Reptile", "Mammal"), Arrays.asList("Venom Handling", "Animal Restraint", "Trapping"),
                    Arrays.asList(new Equipment("EQ-4", "Snake Hook", true),
                            new Equipment("EQ-5", "Animal Carrier", true),
                            new Equipment("EQ-6", "Wire Cutter", true)), 2));
            warnings.add("No valid saved teams found, so sample teams TEAM-01 and TEAM-02 were created.");
        } catch (RescueSystemException e) {
            warnings.add("Could not create sample teams: " + e.getMessage());
        }
    }

    public RescueIncident reportIncident(Animal animal, String location, boolean immediateDanger, Reporter reporter)
            throws RescueSystemException {
        RescueIncident incident = manager.reportIncident(animal, location, immediateDanger, reporter);
        activityLog.record("Reported incident " + incident.getIncidentId() + " (" + animal.getAnimalType() + ": "
                + animal.getSpecies() + ", " + incident.getPriorityText() + ")");
        try {
            saveIncidents();
        } catch (FileOperationException e) {
            throw new FileOperationException("Incident " + incident.getIncidentId() + " (" + incident.getPriorityText()
                    + ") was recorded but could not be saved: " + e.getMessage(), e);
        }
        return incident;
    }

    public List<RescueIncident> viewIncidents() {
        return manager.getIncidentsByPriority();
    }

    public RescueIncident viewIncident(String incidentId) throws IncidentNotFoundException {
        return manager.getIncident(incidentId);
    }

    public void markIncidentReviewed(String incidentId) throws RescueSystemException {
        RescueIncident incident = manager.getIncident(incidentId);
        incident.setFlaggedForReview(false);
        activityLog.record("Marked incident " + incident.getIncidentId() + " as reviewed");
        saveIncidents();
    }

    public void registerTeam(RescueTeam team) throws RescueSystemException {
        manager.addTeam(team);
        activityLog.record("Registered team " + team.getTeamId());
        saveTeams();
    }

    public List<RescueTeam> findSuitableTeams(String incidentId) throws RescueSystemException {
        return manager.findSuitableTeams(incidentId);
    }

    public void assignTeam(String incidentId, String teamId) throws RescueSystemException {
        manager.assignTeam(incidentId, teamId);
        activityLog.record("Assigned team " + manager.getTeam(teamId).getTeamId() + " to incident "
                + manager.getIncident(incidentId).getIncidentId());
        saveAll();
    }

    public String setAsPendingAssignment(String incidentId) throws RescueSystemException {
        RescueIncident incident = manager.getIncident(incidentId);
        if (incident.getStatus() != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId()
                    + " is already " + incident.getStatus() + ".");
        }
        activityLog.record("No suitable team for incident " + incident.getIncidentId()
                + ", left in Pending Assignment");
        saveIncidents();
        return "No suitable team is available. Incident " + incident.getIncidentId()
                + " remains in Pending Assignment and is queued by priority (" + incident.getPriorityText() + ").";
    }

    public RescueIncident getActiveIncidentForTeam(String incidentId, String teamId) throws RescueSystemException {
        RescueIncident incident = manager.getIncident(incidentId);
        RescueTeam team = incident.getAssignedTeam();
        if (team == null || !team.getTeamId().equalsIgnoreCase(teamId)) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId()
                    + " is not assigned to team " + teamId + ".");
        }
        if (!incident.getStatus().isActive()) {
            throw new InvalidStatusTransitionException("Incident " + incident.getIncidentId() + " is "
                    + incident.getStatus() + ". Only Assigned or In Progress incidents can be updated.");
        }
        return incident;
    }

    public void updateIncidentStatusForTeam(String incidentId, String teamId, IncidentStatus newStatus)
            throws RescueSystemException {
        getActiveIncidentForTeam(incidentId, teamId);
        updateIncidentStatus(incidentId, newStatus);
    }

    public List<RescueIncident> getActiveIncidentsForTeam(String teamId) {
        List<RescueIncident> result = new ArrayList<>();
        for (RescueIncident incident : manager.getIncidentsByPriority()) {
            RescueTeam team = incident.getAssignedTeam();
            if (team != null && team.getTeamId().equalsIgnoreCase(teamId) && incident.getStatus().isActive()) {
                result.add(incident);
            }
        }
        return result;
    }

    public void updateIncidentStatus(String incidentId, IncidentStatus newStatus) throws RescueSystemException {
        RescueIncident incident = manager.getIncident(incidentId);
        IncidentStatus oldStatus = incident.getStatus();
        manager.updateIncidentStatus(incidentId, newStatus);
        activityLog.record("Changed incident " + incident.getIncidentId() + " from " + oldStatus + " to " + newStatus);
        saveAll();
    }

    public void setTeamAvailability(String teamId, boolean available) throws RescueSystemException {
        manager.setTeamAvailability(teamId, available);
        RescueTeam team = manager.getTeam(teamId);
        activityLog.record("Set team " + team.getTeamId() + " as " + (available ? "Available" : "Unavailable"));
        saveTeams();
    }

    public Map<RescueIncident, List<RescueTeam>> searchTeamsForPendingIncidents(List<String> errors) {
        Map<RescueIncident, List<RescueTeam>> results = concurrentProcessor.searchTeamsForPendingIncidents(errors);
        activityLog.record("Searched teams for all pending incidents on worker threads (" + results.size() + " found)");
        return results;
    }

    public String generateReport() throws FileOperationException {
        String report = buildReport();
        Path path = fileManager.saveReport(report);
        activityLog.record("Generated the rescue report");
        return report + "\nReport saved to " + path.toAbsolutePath();
    }

    public String buildReport() {
        List<RescueIncident> all = manager.getIncidentsByPriority();
        List<RescueIncident> completed = new ArrayList<>();
        List<RescueIncident> pendingAssignment = new ArrayList<>();
        List<RescueIncident> inProgress = new ArrayList<>();
        List<RescueIncident> cancelled = new ArrayList<>();
        for (RescueIncident incident : all) {
            IncidentStatus status = incident.getStatus();
            if (status == IncidentStatus.COMPLETED) {
                completed.add(incident);
            } else if (status == IncidentStatus.PENDING_ASSIGNMENT) {
                pendingAssignment.add(incident);
            } else if (status == IncidentStatus.CANCELLED) {
                cancelled.add(incident);
            } else {
                inProgress.add(incident);
            }
        }
        StringBuilder sb = new StringBuilder();
        String line = DOUBLE_LINE;
        sb.append(line).append('\n');
        sb.append("URBAN WILDLIFE RESCUE REPORT\n");
        sb.append("Generated: ").append(LocalDateTime.now().format(REPORT_TIME)).append('\n');
        sb.append(line).append('\n');
        sb.append("Total incidents        : ").append(all.size()).append('\n');
        sb.append("Completed              : ").append(completed.size()).append('\n');
        sb.append("Pending (not completed): ").append(pendingAssignment.size() + inProgress.size()).append('\n');
        sb.append("   Pending Assignment  : ").append(pendingAssignment.size()).append('\n');
        sb.append("   Assigned/In Progress: ").append(inProgress.size()).append('\n');
        sb.append("Cancelled              : ").append(cancelled.size()).append('\n');
        appendSection(sb, "COMPLETED INCIDENTS", completed);
        appendSection(sb, "PENDING INCIDENTS - AWAITING A TEAM (Pending Assignment)", pendingAssignment);
        appendSection(sb, "PENDING INCIDENTS - TEAM ASSIGNED (Assigned / In Progress)", inProgress);
        appendSection(sb, "CANCELLED INCIDENTS", cancelled);
        sb.append(line);
        return sb.toString();
    }

    private static void appendSection(StringBuilder sb, String title, List<RescueIncident> incidents) {
        sb.append('\n').append(title).append(" (").append(incidents.size()).append(")\n");
        sb.append(SINGLE_LINE).append('\n');
        if (incidents.isEmpty()) {
            sb.append("  None\n");
            return;
        }
        sb.append(formatIncidentHeader()).append('\n');
        for (RescueIncident incident : incidents) {
            sb.append(formatIncidentRow(incident)).append('\n');
        }
    }

    public static String formatIncidentHeader() {
        return String.format("%-9s %-15s %-18s %-22s %-20s %-8s",
                "ID", "Priority", "Status", "Animal", "Location", "Team");
    }

    public static String formatIncidentRow(RescueIncident incident) {
        RescueTeam team = incident.getAssignedTeam();
        return String.format("%-9s %-15s %-18s %-22s %-20s %-8s",
                incident.getIncidentId(),
                fit(incident.getPriorityText(), 15),
                incident.getStatus(),
                fit(incident.getAnimal().getAnimalType() + ": " + incident.getAnimal().getSpecies(), 22),
                fit(incident.getLocation(), 20),
                team == null ? "-" : team.getTeamId())
                + (incident.isFlaggedForReview() ? " [REVIEW]" : "");
    }

    private static String fit(String text, int width) {
        return text.length() <= width ? text : text.substring(0, width - 1) + "~";
    }

    private static String line(char c) {
        char[] chars = new char[96];
        Arrays.fill(chars, c);
        return new String(chars);
    }

    public synchronized void saveIncidents() throws FileOperationException {
        fileManager.saveIncidents(manager.getIncidentsByPriority());
    }

    public synchronized void saveTeams() throws FileOperationException {
        fileManager.saveTeams(manager.getAllTeams());
    }

    public synchronized void saveAll() throws FileOperationException {
        saveTeams();
        saveIncidents();
    }
}
