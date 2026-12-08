package filehandling;

import exceptions.DuplicateIncidentException;
import exceptions.FileOperationException;
import exceptions.InvalidCsvDataException;
import exceptions.InvalidPriorityException;
import exceptions.RescueSystemException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalFactory;
import model.Equipment;
import model.IncidentStatus;
import model.PriorityLevel;
import model.Reporter;
import model.RescueIncident;
import model.RescueTeam;
import model.TeamStatus;
import service.IncidentManager;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FileManager {
    public static final String TEAMS_FILE_NAME = "teams.csv";
    public static final String INCIDENTS_FILE_NAME = "incidents.csv";
    public static final String REPORT_FILE_NAME = "rescue_report.txt";

    static final String TEAMS_HEADER =
            "teamId,members,skills,supportedAnimals,equipment,maxCapacity,currentWorkload,status";
    static final String INCIDENTS_HEADER =
            "incidentId,animalType,species,condition,count,animalAttributes,location,immediateDanger,"
                    + "reporterName,reporterContact,priorityScore,priorityLevel,status,assignedTeamId,"
                    + "specialRequirements,flaggedForReview,reportedAt";
    private static final String NO_TEAM = "NONE";
    private static final int TEAM_COLUMNS = 8;
    private static final int INCIDENT_COLUMNS = 17;
    private static final int LEGACY_INCIDENT_COLUMNS = 13;

    private final Path dataDirectory;
    private final List<String> warnings = new ArrayList<>();
    private final Set<String> backedUpFiles = new HashSet<>();

    public FileManager(Path dataDirectory) {
        this.dataDirectory = dataDirectory;
    }

    public static Path resolveDefaultDataDirectory() {
        Path projectData = Paths.get("src", "data");
        if (Files.isDirectory(projectData)) {
            return projectData;
        }
        return Paths.get("data");
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public synchronized List<String> drainWarnings() {
        List<String> copy = new ArrayList<>(warnings);
        warnings.clear();
        return copy;
    }

    private synchronized void warn(String message) {
        warnings.add(message);
    }

    public List<RescueTeam> loadTeams() throws FileOperationException {
        Path file = dataDirectory.resolve(TEAMS_FILE_NAME);
        List<RescueTeam> teams = new ArrayList<>();
        if (!Files.exists(file)) {
            return teams;
        }
        boolean rowsSkipped = false;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = cleanLine(line);
                if (line.trim().isEmpty() || line.startsWith("teamId,")) {
                    continue;
                }
                try {
                    teams.add(parseTeam(line));
                } catch (RescueSystemException e) {
                    rowsSkipped = true;
                    warn(TEAMS_FILE_NAME + " line " + lineNumber + " skipped: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new FileOperationException("Could not read " + file + ": " + e.getMessage(), e);
        }
        if (rowsSkipped) {
            backupFile(TEAMS_FILE_NAME);
        }
        return teams;
    }

    private RescueTeam parseTeam(String line) throws RescueSystemException {
        String[] cols = line.split(",", -1);
        if (cols.length != TEAM_COLUMNS) {
            throw new InvalidCsvDataException("expected " + TEAM_COLUMNS + " columns but found " + cols.length + ".");
        }
        List<Equipment> equipment = new ArrayList<>();
        for (String item : splitList(cols[4])) {
            String[] parts = item.split(":", -1);
            if (parts.length != 3) {
                throw new InvalidCsvDataException("invalid equipment entry '" + item + "'.");
            }
            equipment.add(new Equipment(parts[0], parts[1], parseBoolean(parts[2], "equipment operational flag")));
        }
        int maxCapacity = parseInt(cols[5], "maxCapacity");
        parseInt(cols[6], "currentWorkload");
        TeamStatus status = TeamStatus.fromString(cols[7]);
        RescueTeam team = new RescueTeam(cols[0], splitList(cols[1]), splitList(cols[3]), splitList(cols[2]),
                equipment, maxCapacity);
        team.setMarkedUnavailable(status == TeamStatus.UNAVAILABLE);
        return team;
    }

    public void saveTeams(List<RescueTeam> teams) throws FileOperationException {
        List<String> lines = new ArrayList<>();
        lines.add(TEAMS_HEADER);
        for (RescueTeam team : teams) {
            List<String> equipment = new ArrayList<>();
            for (Equipment item : team.getEquipment()) {
                equipment.add(safe(item.getEquipmentId()) + ":" + safe(item.getName()) + ":" + item.isOperational());
            }
            lines.add(team.getTeamId() + ","
                    + safeList(team.getMembers()) + ","
                    + safeList(team.getSkills()) + ","
                    + String.join(";", team.getSupportedAnimals()) + ","
                    + String.join(";", equipment) + ","
                    + team.getMaxCapacity() + ","
                    + team.getCurrentWorkload() + ","
                    + team.getStatus().getDisplayName());
        }
        writeLines(TEAMS_FILE_NAME, lines);
    }

    public List<RescueIncident> loadIncidents(IncidentManager manager) throws FileOperationException {
        Path file = dataDirectory.resolve(INCIDENTS_FILE_NAME);
        List<RescueIncident> incidents = new ArrayList<>();
        if (!Files.exists(file)) {
            return incidents;
        }
        boolean rowsSkipped = false;
        Set<String> seenIds = new HashSet<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                line = cleanLine(line);
                if (line.trim().isEmpty() || line.startsWith("incidentId,")) {
                    continue;
                }
                try {
                    RescueIncident incident = parseIncident(line, lineNumber, manager);
                    if (!seenIds.add(incident.getIncidentId())) {
                        throw new DuplicateIncidentException("duplicate incident ID " + incident.getIncidentId() + ".");
                    }
                    incidents.add(incident);
                } catch (RescueSystemException e) {
                    rowsSkipped = true;
                    warn(INCIDENTS_FILE_NAME + " line " + lineNumber + " skipped: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new FileOperationException("Could not read " + file + ": " + e.getMessage(), e);
        }
        if (rowsSkipped) {
            backupFile(INCIDENTS_FILE_NAME);
        }
        return incidents;
    }

    private RescueIncident parseIncident(String line, int lineNumber, IncidentManager manager)
            throws RescueSystemException {
        String[] cols = toCurrentFormat(line.split(",", -1));
        String id = cols[0];
        String type = cols[1];
        String species = cols[2];
        String condition = cols[3];
        String count = cols[4];
        String attributes = cols[5];
        String location = cols[6];
        String danger = cols[7];
        String reporterName = cols[8];
        String contact = cols[9];
        String score = cols[10];
        String level = cols[11];
        String status = cols[12];
        String teamId = cols[13];
        String requirements = cols[14];
        String flagged = cols[15];
        String reportedAt = cols[16];

        Animal animal = AnimalFactory.create(type, species, AnimalCondition.fromString(condition),
                parseInt(count, "count"), splitList(requirements), attributes);
        Reporter reporter = new Reporter(reporterName, contact);
        LocalDateTime time = null;
        if (!reportedAt.trim().isEmpty()) {
            try {
                time = LocalDateTime.parse(reportedAt.trim());
            } catch (DateTimeParseException e) {
                throw new InvalidCsvDataException("invalid date '" + reportedAt + "'.", e);
            }
        }
        RescueIncident incident = new RescueIncident(id, animal, location, parseBoolean(danger, "immediateDanger"),
                reporter, time);
        incident.setFlaggedForReview(parseBoolean(flagged, "flaggedForReview"));

        try {
            incident.applyPriority(parseInt(score, "priorityScore"), PriorityLevel.fromString(level));
        } catch (InvalidPriorityException | InvalidCsvDataException e) {
            manager.getPriorityCalculator().assess(incident);
            incident.setFlaggedForReview(true);
            warn(INCIDENTS_FILE_NAME + " line " + lineNumber + ": invalid priority data for " + incident.getIncidentId()
                    + " (" + e.getMessage() + "). Priority recalculated and incident flagged for review.");
        }

        IncidentStatus savedStatus = IncidentStatus.fromString(status);
        RescueTeam team = (teamId.trim().isEmpty() || teamId.trim().equalsIgnoreCase(NO_TEAM))
                ? null : manager.findTeamById(teamId);
        if (savedStatus.isActive() && team == null) {
            savedStatus = IncidentStatus.PENDING_ASSIGNMENT;
            incident.setFlaggedForReview(true);
            warn(INCIDENTS_FILE_NAME + " line " + lineNumber + ": team '" + teamId + "' for " + incident.getIncidentId()
                    + " was not found. Incident set back to Pending Assignment and flagged for review.");
        }
        incident.restoreState(savedStatus, team);
        return incident;
    }

    private static String[] toCurrentFormat(String[] cols) throws InvalidCsvDataException {
        if (cols.length == INCIDENT_COLUMNS) {
            return cols;
        }
        if (cols.length != LEGACY_INCIDENT_COLUMNS && cols.length != LEGACY_INCIDENT_COLUMNS + 1) {
            throw new InvalidCsvDataException("expected " + INCIDENT_COLUMNS + " columns but found " + cols.length + ".");
        }
        String[] current = new String[INCIDENT_COLUMNS];
        System.arraycopy(cols, 0, current, 0, 8);
        current[8] = "";
        System.arraycopy(cols, 8, current, 9, 5);
        current[14] = cols.length > LEGACY_INCIDENT_COLUMNS ? cols[13] : "";
        current[15] = "false";
        current[16] = "";
        return current;
    }

    public void saveIncidents(List<RescueIncident> incidents) throws FileOperationException {
        List<String> lines = new ArrayList<>();
        lines.add(INCIDENTS_HEADER);
        for (RescueIncident incident : incidents) {
            Animal animal = incident.getAnimal();
            RescueTeam team = incident.getAssignedTeam();
            PriorityLevel level = incident.getPriorityLevel();
            lines.add(incident.getIncidentId() + ","
                    + animal.getAnimalType() + ","
                    + safe(animal.getSpecies()) + ","
                    + animal.getCondition().getDisplayName() + ","
                    + animal.getCount() + ","
                    + animal.getAttributesCsv() + ","
                    + safe(incident.getLocation()) + ","
                    + incident.isImmediateDanger() + ","
                    + safe(incident.getReporter().getName()) + ","
                    + safe(incident.getReporter().getContactDetails()) + ","
                    + incident.getPriorityScore() + ","
                    + (level == null ? "" : level.getDisplayName()) + ","
                    + incident.getStatus().getDisplayName() + ","
                    + (team == null ? NO_TEAM : team.getTeamId()) + ","
                    + safeList(animal.getSpecialRequirements()) + ","
                    + incident.isFlaggedForReview() + ","
                    + incident.getReportedAt());
        }
        writeLines(INCIDENTS_FILE_NAME, lines);
    }

    public Path saveReport(String reportText) throws FileOperationException {
        writeLines(REPORT_FILE_NAME, Arrays.asList(reportText.split("\n", -1)));
        return dataDirectory.resolve(REPORT_FILE_NAME);
    }

    private synchronized void writeLines(String fileName, List<String> lines) throws FileOperationException {
        Path target = dataDirectory.resolve(fileName);
        Path temp = dataDirectory.resolve(fileName + ".tmp");
        try {
            Files.createDirectories(dataDirectory);
            try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.newLine();
                }
            }
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
            }
            throw new FileOperationException("Could not write " + target + ": " + e.getMessage(), e);
        }
    }

    public void backupIncidentsFile() {
        backupFile(INCIDENTS_FILE_NAME);
    }

    private synchronized void backupFile(String fileName) {
        if (!Files.exists(dataDirectory.resolve(fileName)) || !backedUpFiles.add(fileName)) {
            return;
        }
        Path source = dataDirectory.resolve(fileName);
        Path backup = dataDirectory.resolve(fileName + ".bak");
        try {
            Files.copy(source, backup, StandardCopyOption.REPLACE_EXISTING);
            warn("The original " + fileName + " was copied to " + backup + " so skipped rows are not lost.");
        } catch (IOException e) {
            warn("Could not back up " + fileName + ": " + e.getMessage());
        }
    }

    private static String cleanLine(String line) {
        if (line.startsWith("\uFEFF")) {
            line = line.substring(1);
        }
        return line.replace("\"", "");
    }

    private static String safe(String text) {
        return text == null ? "" : text.replaceAll("[,;:|\"]", " ").trim();
    }

    private static String safeList(List<String> values) {
        List<String> cleaned = new ArrayList<>();
        for (String value : values) {
            cleaned.add(safe(value));
        }
        return String.join(";", cleaned);
    }

    private static List<String> splitList(String column) {
        if (column == null || column.trim().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> values = new ArrayList<>();
        for (String value : column.split(";")) {
            if (!value.trim().isEmpty()) {
                values.add(value.trim());
            }
        }
        return values;
    }

    private static int parseInt(String value, String field) throws InvalidCsvDataException {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new InvalidCsvDataException("'" + value + "' is not a valid whole number for " + field + ".", e);
        }
    }

    private static boolean parseBoolean(String value, String field) throws InvalidCsvDataException {
        String text = value == null ? "" : value.trim();
        if (text.equalsIgnoreCase("true")) {
            return true;
        }
        if (text.equalsIgnoreCase("false")) {
            return false;
        }
        throw new InvalidCsvDataException("'" + value + "' is not true/false for " + field + ".");
    }
}
