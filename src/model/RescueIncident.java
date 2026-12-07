package model;

import exceptions.InvalidIncidentDataException;
import exceptions.InvalidPriorityException;
import exceptions.InvalidStatusTransitionException;
import exceptions.InvalidTeamException;
import exceptions.MissingLocationException;
import exceptions.RescueSystemException;
import exceptions.TeamUnavailableException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class RescueIncident {
    public static final String ID_PREFIX = "INC-";
    private static final DateTimeFormatter DISPLAY_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final String incidentId;
    private final Animal animal;
    private final String location;
    private final boolean immediateDanger;
    private final Reporter reporter;
    private final LocalDateTime reportedAt;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private RescueTeam assignedTeam;
    private boolean flaggedForReview;

    public RescueIncident(String incidentId, Animal animal, String location, boolean immediateDanger,Reporter reporter) throws RescueSystemException {
        this(incidentId, animal, location, immediateDanger, reporter, LocalDateTime.now());
    }

    public RescueIncident(String incidentId, Animal animal, String location, boolean immediateDanger,Reporter reporter, LocalDateTime reportedAt) throws RescueSystemException {
        if (parseIdNumber(incidentId) < 0) {
            throw new InvalidIncidentDataException("Invalid incident ID: '" + incidentId + "'. Expected the form " + ID_PREFIX + "1000.");
        }
        if (animal == null) {
            throw new InvalidIncidentDataException("An incident must have an animal.");
        }
        if (location == null || location.trim().isEmpty()) {
            throw new MissingLocationException("Location is required for incident " + incidentId + ".");
        }
        if (reporter == null) {
            throw new InvalidIncidentDataException("Reporter details are required.");
        }
        this.incidentId = incidentId.trim().toUpperCase();
        this.animal = animal;
        this.location = location.trim();
        this.immediateDanger = immediateDanger;
        this.reporter = reporter;
        this.reportedAt = (reportedAt == null) ? LocalDateTime.now() : reportedAt;
        this.status = IncidentStatus.PENDING_ASSIGNMENT;
        this.priorityScore = 0;
        this.priorityLevel = null;
    }

    public static int parseIdNumber(String incidentId) {
        if (incidentId == null) {
            return -1;
        }
        String id = incidentId.trim().toUpperCase();
        if (!id.matches(ID_PREFIX + "\\d{1,9}")) {
            return -1;
        }
        return Integer.parseInt(id.substring(4));
    }

    public synchronized void applyPriority(int score, PriorityLevel level) throws InvalidPriorityException {
        if (level == null) {
            throw new InvalidPriorityException("Priority level is required.");
        }
        if (PriorityLevel.fromScore(score) != level) {
            throw new InvalidPriorityException("Priority score " + score + " does not match level " + level + ".");
        }
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    public synchronized void assignTeam(RescueTeam team) throws InvalidStatusTransitionException, TeamUnavailableException, InvalidTeamException {
        if (team == null) {
            throw new InvalidTeamException("No team given for incident " + incidentId + ".");
        }
        if (status != IncidentStatus.PENDING_ASSIGNMENT) {
            throw new InvalidStatusTransitionException("Incident " + incidentId + " is already " + status + ".");
        }
        team.increaseWorkload();
        this.assignedTeam = team;
        this.status = IncidentStatus.ASSIGNED;
    }

    public synchronized void updateStatus(IncidentStatus newStatus) throws InvalidStatusTransitionException {
        if (status.isClosed()) {
            throw new InvalidStatusTransitionException("Incident " + incidentId + " is already " + status + " and cannot be changed.");
        }
        if (assignedTeam == null || !status.isActive()) {
            throw new InvalidStatusTransitionException("Incident " + incidentId + " is " + status + " and has no active team assignment, so its status cannot be updated.");
        }
        if (!status.canChangeTo(newStatus)) {
            throw new InvalidStatusTransitionException("Cannot change incident " + incidentId + " from " + status + " to " + newStatus + ".");
        }
        this.status = newStatus;
        if (newStatus.isClosed()) {
            assignedTeam.decreaseWorkload();
        }
    }

    public synchronized void restoreState(IncidentStatus savedStatus, RescueTeam savedTeam) {
        this.status = savedStatus;
        this.assignedTeam = (savedStatus == IncidentStatus.PENDING_ASSIGNMENT) ? null : savedTeam;
    }

    public synchronized void setFlaggedForReview(boolean flaggedForReview) {
        this.flaggedForReview = flaggedForReview;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public Animal getAnimal() {
        return animal;
    }

    public String getLocation() {
        return location;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public Reporter getReporter() {
        return reporter;
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public synchronized int getPriorityScore() {
        return priorityScore;
    }

    public synchronized PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public synchronized IncidentStatus getStatus() {
        return status;
    }

    public synchronized RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public synchronized boolean isFlaggedForReview() {
        return flaggedForReview;
    }

    public synchronized String getPriorityText() {
        return priorityLevel == null ? "Not assessed" : priorityLevel + " (" + priorityScore + ")";
    }

    public synchronized String toDetailedString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Incident ID      : ").append(incidentId).append('\n');
        sb.append("Reported at      : ").append(reportedAt.format(DISPLAY_FORMAT)).append('\n');
        sb.append("Status           : ").append(status).append('\n');
        sb.append("Priority         : ").append(getPriorityText()).append(flaggedForReview ? "  ** flagged for review **" : "").append('\n');
        sb.append("Animal           : ").append(animal.getAnimalType()).append(" - ").append(animal.getSpecies()).append('\n');
        sb.append("Condition        : ").append(animal.getCondition()).append('\n');
        sb.append("Number of animals: ").append(animal.getCount()).append('\n');
        sb.append("Animal details   : ").append(animal.describeAttributes()).append('\n');
        sb.append("Location         : ").append(location).append('\n');
        sb.append("Immediate danger : ").append(immediateDanger ? "Yes" : "No").append('\n');
        sb.append("Special needs    : ").append(animal.getSpecialRequirements().isEmpty() ? "None" : String.join(", ", animal.getSpecialRequirements())).append('\n');
        sb.append("Skills needed    : ").append(animal.getRequiredSkills().isEmpty() ? "None" : String.join(", ", animal.getRequiredSkills())).append('\n');
        sb.append("Reporter         : ").append(reporter).append('\n');
        sb.append("Assigned team    : ").append(assignedTeam == null ? "None" : assignedTeam.getTeamId());
        return sb.toString();
    }

    @Override
    public synchronized String toString() {
        return incidentId + " | " + getPriorityText() + " | " + status + " | " + animal + " | " + location;
    }
}
