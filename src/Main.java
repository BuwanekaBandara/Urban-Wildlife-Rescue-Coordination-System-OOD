import concurrency.ConcurrentRescueProcessor;
import concurrency.ReportProcessor;
import exceptions.FileOperationException;
import exceptions.InvalidAnimalTypeException;
import exceptions.InvalidIncidentDataException;
import exceptions.RescueSystemException;
import filehandling.FileManager;
import model.Actor;
import model.Animal;
import model.AnimalCondition;
import model.AnimalFactory;
import model.Bird;
import model.Equipment;
import model.IncidentStatus;
import model.Mammal;
import model.Reporter;
import model.Reptile;
import model.RescueIncident;
import model.RescueTeam;
import service.ActivityLog;
import service.IncidentManager;
import service.RescueCoordinator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class Main {
    private static final String BACK = "0";
    private static final int ACTIVITY_LOG_LINES = 20;
    private static final String SEPARATORS = ",;:|";

    private final RescueCoordinator coordinator;
    private final Scanner scanner;
    private Actor actor;
    private String loggedInTeamId;

    public Main(RescueCoordinator coordinator, Scanner scanner) {
        this.coordinator = coordinator;
        this.scanner = scanner;
    }

    public static void main(String[] args) {
        FileManager fileManager = new FileManager(FileManager.resolveDefaultDataDirectory());
        RescueCoordinator coordinator = new RescueCoordinator(new IncidentManager(), fileManager);
        System.out.println("Urban Wildlife Rescue Coordination System");
        System.out.println("Data folder: " + fileManager.getDataDirectory().toAbsolutePath());

        try {
            for (String warning : coordinator.loadData()) {
                System.out.println("WARNING: " + warning);
            }
        } catch (FileOperationException e) {
            System.out.println("ERROR: " + e.getMessage());
            System.out.println("The program will stop so that your data files are not overwritten.");
            coordinator.getActivityLog().record("Program stopped: " + e.getMessage());
            return;
        }

        Main app = new Main(coordinator, new Scanner(System.in));
        try {
            if (app.login()) {
                app.showLogProblem();
                app.run();
            } else {
                System.out.println("Goodbye!");
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed. Goodbye!");
        }
    }

    private boolean login() {
        System.out.println();
        System.out.println("================= LOGIN =================");
        System.out.println("Log in as:");
        Actor[] actors = Actor.values();
        for (int i = 0; i < actors.length; i++) {
            System.out.println("  " + (i + 1) + ". " + actors[i]);
        }
        System.out.println("  0. Exit");
        int choice = askNumber("Choose 0-" + actors.length + ": ", 0, actors.length);
        if (choice == 0) {
            return false;
        }
        actor = actors[choice - 1];

        if (actor == Actor.RESCUE_TEAM) {
            loggedInTeamId = askTeamIdForLogin();
            if (loggedInTeamId == null) {
                return false;
            }
        }
        coordinator.getActivityLog().setCurrentUser(actorLabel());
        coordinator.getActivityLog().record("Logged in");
        System.out.println("\nLogged in as " + actorLabel() + ". To use a different role, exit and start the program again.");
        return true;
    }

    private String askTeamIdForLogin() {
        while (true) {
            String id = ask("Enter your Team ID (or 0 to exit): ");
            if (id.equals(BACK)) {
                return null;
            }
            RescueTeam team = coordinator.getManager().findTeamById(id);
            if (team != null) {
                return team.getTeamId();
            }
            System.out.println("  No team found with ID '" + id + "'. Ask the coordinator to register your team.");
            coordinator.getActivityLog().record("Failed Rescue Team login: no team with ID '" + id + "'");
        }
    }

    private String actorLabel() {
        return loggedInTeamId == null ? actor.toString() : actor + " (" + loggedInTeamId + ")";
    }

    private void run() {
        boolean running = true;
        while (running) {
            try {
                printMenu();
                String choice = ask("Enter choice: ");
                if (choice.equals(BACK)) {
                    running = false;
                } else if (!runOption(choice)) {
                    System.out.println("Invalid choice. Please enter one of the numbers shown.");
                }
                showLogProblem();
            } catch (NoSuchElementException e) {
                System.out.println("\nInput closed.");
                running = false;
            }
        }
        try {
            coordinator.saveAll();
            coordinator.getActivityLog().record("Logged out");
            System.out.println("All data saved. Logged out. Goodbye!");
        } catch (FileOperationException e) {
            coordinator.getActivityLog().record("Logged out, but saving failed: " + e.getMessage());
            System.out.println("ERROR: " + e.getMessage());
        }
        showLogProblem();
    }

    private void showLogProblem() {
        String problem = coordinator.getActivityLog().takeProblem();
        if (problem != null) {
            System.out.println("WARNING: " + problem);
        }
    }

    private List<String> menuOptions() {
        switch (actor) {
            case REPORTER:
                return Arrays.asList("Report Incident");
            case RESCUE_COORDINATOR:
                return Arrays.asList("View Incidents", "Assign Rescue Team", "Register Rescue Team",
                        "View Rescue Teams", "Change Team Availability",
                        "Search Teams for All Pending Incidents (concurrent)", "Concurrent Report Processing Demo",
                        "View Activity Log");
            default:
                return Arrays.asList("Update Incident Status", "Generate Rescue Report");
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("=========== Urban Wildlife Rescue System ===========");
        System.out.println(" Logged in as: " + actorLabel());
        System.out.println("----------------------------------------------------");
        List<String> options = menuOptions();
        for (int i = 0; i < options.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + options.get(i));
        }
        System.out.println("  0. Save & Exit");
        System.out.println("====================================================");
    }

    private boolean runOption(String choice) {
        List<String> options = menuOptions();
        String option = null;
        for (int i = 0; i < options.size(); i++) {
            if (choice.equals(String.valueOf(i + 1))) {
                option = options.get(i);
            }
        }
        if (option == null) {
            return false;
        }
        switch (option) {
            case "Report Incident": reportIncident(); break;
            case "View Incidents": viewIncidents(); break;
            case "Assign Rescue Team": assignTeam(); break;
            case "Register Rescue Team": registerTeam(); break;
            case "View Rescue Teams": viewTeams(); break;
            case "Change Team Availability": changeTeamAvailability(); break;
            case "Search Teams for All Pending Incidents (concurrent)": searchTeamsForAllPending(); break;
            case "Concurrent Report Processing Demo": concurrencyDemo(); break;
            case "View Activity Log": viewActivityLog(); break;
            case "Update Incident Status": updateIncidentStatus(); break;
            case "Generate Rescue Report": generateReport(); break;
            default: return false;
        }
        return true;
    }

    private void printError(RescueSystemException e) {
        if (e instanceof FileOperationException) {
            coordinator.getActivityLog().record("Save failed: " + e.getMessage());
            System.out.println("SAVE ERROR: " + e.getMessage());
            System.out.println("The change is kept in memory and will be saved again on the next change or on exit.");
        } else {
            coordinator.getActivityLog().record("Refused: " + e.getMessage());
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private static void printIncidentTable(List<RescueIncident> incidents) {
        System.out.println(RescueCoordinator.formatIncidentHeader());
        for (RescueIncident incident : incidents) {
            System.out.println(RescueCoordinator.formatIncidentRow(incident));
        }
    }

    private void reportIncident() {
        System.out.println("\n--- Report Incident ---");
        while (true) {
            try {
                String type = askAnimalType();
                String species = askText("Species (e.g. Pigeon, Fox, Cobra): ");
                AnimalCondition condition = askCondition();
                int count = askNumber("Number of animals (1-100): ", 1,100);
                List<String> requirements = askList(
                        "Special requirements, e.g. Climbing Rope, Animal Carrier (comma-separated, Enter for none): ", false);
                Animal animal = askAnimalDetails(type, species, condition, count, requirements);
                String location = askText("Approximate location: ");
                boolean danger = askYesNo("Is the animal in immediate danger?");
                String reporterName = askOptionalText("Reporter name (Enter to stay anonymous): ");
                String phone = askPhoneNumber("Reporter phone number (10 digits): ");

                RescueIncident incident = coordinator.reportIncident(animal, location, danger,
                        new Reporter(reporterName, phone));
                System.out.println("\nIncident reported successfully.");
                System.out.println("Incident ID: " + incident.getIncidentId());
                System.out.println("Priority   : " + incident.getPriorityText());
                System.out.println("Status     : " + incident.getStatus());
                return;
            } catch (FileOperationException e) {
                printError(e);
                return;
            } catch (RescueSystemException e) {
                printError(e);
                if (!askYesNo("Re-enter the incident details?")) {
                    return;
                }
            }
        }
    }

    private String askAnimalType() {
        while (true) {
            try {
                return AnimalFactory.normaliseType(askText("Animal type (Bird / Mammal / Reptile): "));
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private AnimalCondition askCondition() {
        while (true) {
            try {
                return AnimalCondition.fromString(askText("Condition (injured / trapped / displaced / abandoned): "));
            } catch (InvalidIncidentDataException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private Animal askAnimalDetails(String type, String species, AnimalCondition condition, int count,
                                    List<String> requirements) throws InvalidIncidentDataException {
        if (type.equals("Bird")) {
            boolean canFly = askYesNo("Can the bird fly?");
            double height = askDecimal("Rescue height in metres: ", 0);
            return new Bird(species, condition, count, requirements, canFly, height);
        }
        if (type.equals("Mammal")) {
            boolean aggressive = askYesNo("Is the mammal aggressive?");
            double weight = askDecimal("Estimated weight in kg : ", 0.01);
            return new Mammal(species, condition, count, requirements, aggressive, weight);
        }
        boolean venomous = askYesNo("Is the reptile venomous?");
        return new Reptile(species, condition, count, requirements, venomous);
    }

    private void viewIncidents() {
        List<RescueIncident> incidents = coordinator.viewIncidents();
        if (incidents.isEmpty()) {
            System.out.println("No incidents have been reported yet.");
            return;
        }
        System.out.println("\n--- Incidents (Critical first) ---");
        printIncidentTable(incidents);
        while (true) {
            String id = ask("\nEnter an Incident ID to see full details (or 0 to go back): ");
            if (id.equals(BACK) || id.isEmpty()) {
                return;
            }
            try {
                RescueIncident incident = coordinator.viewIncident(id);
                System.out.println();
                System.out.println(incident.toDetailedString());
                if (incident.isFlaggedForReview() && askYesNo("This incident was flagged for review. Mark it as reviewed?")) {
                    coordinator.markIncidentReviewed(incident.getIncidentId());
                    System.out.println("Review flag cleared.");
                }
            } catch (RescueSystemException e) {
                printError(e);
            }
        }
    }

    private void assignTeam() {
        System.out.println("\n--- Assign Rescue Team ---");
        List<RescueIncident> pending = coordinator.getManager().getPendingIncidents();
        if (pending.isEmpty()) {
            System.out.println("There are no incidents waiting for a team.");
            return;
        }
        System.out.println("Incidents waiting for a team (Critical first):");
        printIncidentTable(pending);

        RescueIncident incident = null;
        List<RescueTeam> suitableTeams = null;
        while (incident == null) {
            String id = ask("\nEnter the Incident ID (or 0 to go back): ");
            if (id.equals(BACK)) {
                return;
            }
            try {
                suitableTeams = coordinator.findSuitableTeams(id);
                incident = coordinator.viewIncident(id);
            } catch (RescueSystemException e) {
                printError(e);
            }
        }

        if (suitableTeams.isEmpty()) {
            try {
                System.out.println(coordinator.setAsPendingAssignment(incident.getIncidentId()));
            } catch (RescueSystemException e) {
                printError(e);
            }
            return;
        }

        System.out.println("\nSuitable available teams (lowest workload first):");
        for (int i = 0; i < suitableTeams.size(); i++) {
            System.out.println((i + 1) + ". " + suitableTeams.get(i));
        }
        while (true) {
            String teamId = ask("Enter the Team ID to assign (or 0 to cancel): ");
            if (teamId.equals(BACK)) {
                System.out.println("No team assigned. " + incident.getIncidentId() + " stays in Pending Assignment.");
                return;
            }
            try {
                coordinator.assignTeam(incident.getIncidentId(), teamId);
                RescueTeam team = coordinator.getManager().getTeam(teamId);
                System.out.println("Team " + team.getTeamId() + " assigned to " + incident.getIncidentId()
                        + ". Team status: " + team.getStatus() + " (workload " + team.getWorkloadText() + ").");
                return;
            } catch (FileOperationException e) {
                printError(e);
                return;
            } catch (RescueSystemException e) {
                printError(e);
            }
        }
    }

    private void registerTeam() {
        System.out.println("\n--- Register Rescue Team ---");
        while (true) {
            try {
                String teamId = askNewTeamId();
                if (teamId == null) {
                    return;
                }
                List<String> members = askList("Team members (comma-separated): ", true);
                List<String> animals = askAnimalTypes();
                System.out.println("Skills used for matching: Climbing (birds above 5 m), Venom Handling (venomous reptiles), Animal Restraint (aggressive mammals).");
                List<String> skills = askList("Rescue skills (comma-separated): ", true);
                List<String> equipmentNames = askList(
                        "Available equipment, e.g. Climbing Rope, Animal Carrier (comma-separated): ", true);
                List<Equipment> equipment = new ArrayList<>();
                for (int i = 0; i < equipmentNames.size(); i++) {
                    equipment.add(new Equipment(teamId + "-EQ" + (i + 1), equipmentNames.get(i), true));
                }
                int maxCapacity = askNumber("Maximum simultaneous incidents (1-20): ",
                        1,20);

                RescueTeam team = new RescueTeam(teamId, members, animals, skills, equipment, maxCapacity);
                coordinator.registerTeam(team);
                System.out.println("\nTeam registered and saved:");
                System.out.println(team.toDetailedString());
                return;
            } catch (FileOperationException e) {
                printError(e);
                return;
            } catch (RescueSystemException e) {
                printError(e);
                if (!askYesNo("Re-enter the team details?")) {
                    return;
                }
            }
        }
    }

    private String askNewTeamId() {
        while (true) {
            String id = ask("Team ID, e.g. TEAM-03 (or 0 to go back): ").toUpperCase();
            if (id.equals(BACK)) {
                return null;
            }
            if (!RescueTeam.isValidTeamId(id)) {
                System.out.println("  " + RescueTeam.ID_RULE);
            } else if (coordinator.getManager().findTeamById(id) != null) {
                System.out.println("  Team ID " + id + " already exists. Choose another.");
            } else {
                return id;
            }
        }
    }

    private List<String> askAnimalTypes() {
        while (true) {
            List<String> animals = askList("Animal types the team can handle (Bird, Mammal, Reptile): ", true);
            try {
                List<String> checked = new ArrayList<>();
                for (String animal : animals) {
                    checked.add(AnimalFactory.normaliseType(animal));
                }
                return checked;
            } catch (InvalidAnimalTypeException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private void viewTeams() {
        List<RescueTeam> teams = coordinator.getManager().getAllTeams();
        if (teams.isEmpty()) {
            System.out.println("No rescue teams registered.");
            return;
        }
        System.out.println("\n--- Rescue Teams ---");
        for (RescueTeam team : teams) {
            System.out.println(team.toDetailedString());
            System.out.println();
        }
    }

    private void changeTeamAvailability() {
        System.out.println("\n--- Change Team Availability ---");
        for (RescueTeam team : coordinator.getManager().getAllTeams()) {
            System.out.println("  " + team.getTeamId() + " : " + team.getStatus() + " (workload " + team.getWorkloadText() + ")");
        }
        while (true) {
            String id = ask("Enter Team ID (or 0 to go back): ");
            if (id.equals(BACK)) {
                return;
            }
            try {
                RescueTeam team = coordinator.getManager().getTeam(id);
                int choice = askChoice("Set " + team.getTeamId() + " as:",
                        Arrays.asList("Available (on duty)", "Unavailable (off duty)"));
                boolean available = (choice == 0);
                coordinator.setTeamAvailability(team.getTeamId(), available);
                System.out.println("Team " + team.getTeamId() + " is now " + team.getStatus() + ".");
                return;
            } catch (RescueSystemException e) {
                printError(e);
            }
        }
    }

    private void searchTeamsForAllPending() {
        System.out.println("\n--- Searching teams for all pending incidents on worker threads ---");
        List<String> errors = new ArrayList<>();
        Map<RescueIncident, List<RescueTeam>> results = coordinator.searchTeamsForPendingIncidents(errors);
        if (results.isEmpty() && errors.isEmpty()) {
            System.out.println("There are no incidents waiting for a team.");
            return;
        }
        System.out.println("\nResults (Critical first):");
        for (Map.Entry<RescueIncident, List<RescueTeam>> entry : results.entrySet()) {
            RescueIncident incident = entry.getKey();
            List<String> teamIds = new ArrayList<>();
            for (RescueTeam team : entry.getValue()) {
                teamIds.add(team.getTeamId());
            }
            String teams = teamIds.isEmpty() ? "no suitable team (stays Pending Assignment)" : String.join(", ", teamIds);
            System.out.println("  " + incident.getIncidentId() + " [" + incident.getPriorityText() + "] -> " + teams);
        }
        for (String error : errors) {
            System.out.println("  ERROR: " + error);
        }
        System.out.println("Use option 2 (Assign Rescue Team) to assign one of the suggested teams.");
    }

    private void concurrencyDemo() {
        System.out.println("\n--- Concurrent Report Processing Demo ---");
        System.out.println("Four sample reports (one of them invalid) are processed at the same time on "
                + ConcurrentRescueProcessor.DEFAULT_THREADS + " worker threads.\n");
        IncidentManager manager = coordinator.getManager();
        List<ReportProcessor> reports = new ArrayList<>();
        try {
            reports.add(new ReportProcessor(manager, "Bird", "Falcon", AnimalCondition.INJURED, 1,
                    Collections.singletonList("Climbing Rope"), "false;8.0", "City School Roof", true,
                    new Reporter("Demo Reporter", "0771112222")));
            reports.add(new ReportProcessor(manager, "Reptile", "Cobra", AnimalCondition.TRAPPED, 1,
                    Collections.singletonList("Snake Hook"), "true", "Public Park Drain", true,
                    new Reporter("Demo Reporter", "0773334444")));
            reports.add(new ReportProcessor(manager, "Mammal", "Stray Dog", AnimalCondition.ABANDONED, 3,
                    Collections.<String>emptyList(), "false;12.0", "Residence Garden", false,
                    new Reporter("", "0777778888")));

            reports.add(new ReportProcessor(manager, "Fish", "Goldfish", AnimalCondition.DISPLACED, 1,
                    Collections.<String>emptyList(), "", "Office Pond", false,
                    new Reporter("Demo Reporter", "0775556666")));
        } catch (InvalidIncidentDataException e) {
            printError(e);
            return;
        }

        ConcurrentRescueProcessor processor = coordinator.getConcurrentProcessor();
        List<String> errors = new ArrayList<>();

        System.out.println("Step 1: processing incoming reports concurrently");
        List<RescueIncident> created = processor.processReports(reports, errors);
        coordinator.getActivityLog().record("Concurrency demo: " + created.size() + " sample reports accepted, "
                + errors.size() + " rejected");
        for (String error : errors) {
            System.out.println("  Rejected report: " + error);
        }

        System.out.println("\nStep 2: recalculating the new incidents' priorities concurrently");
        errors.clear();
        processor.recalculatePriorities(created, errors);
        for (String error : errors) {
            System.out.println("  ERROR: " + error);
        }

        System.out.println("\nStep 3: searching suitable teams for every pending incident concurrently");
        searchTeamsForAllPending();

        if (created.isEmpty()) {
            return;
        }
        if (askYesNo("\nKeep the " + created.size() + " sample incidents?")) {
            try {
                coordinator.saveIncidents();
                coordinator.getActivityLog().record("Concurrency demo: kept " + created.size() + " sample incidents");
                System.out.println("Sample incidents saved.");
            } catch (FileOperationException e) {
                printError(e);
            }
        } else {
            for (RescueIncident incident : created) {
                try {
                    manager.removeIncident(incident.getIncidentId());
                } catch (RescueSystemException e) {
                    printError(e);
                }
            }
            coordinator.getActivityLog().record("Concurrency demo: removed the sample incidents");
            System.out.println("Sample incidents removed.");
        }
    }

    private void viewActivityLog() {
        ActivityLog log = coordinator.getActivityLog();
        try {
            List<String> entries = log.readLastEntries(ACTIVITY_LOG_LINES);
            if (entries.isEmpty()) {
                System.out.println("The activity log is empty.");
                return;
            }
            System.out.println("\n--- Activity Log (last " + entries.size() + " entries, oldest first) ---");
            for (String entry : entries) {
                System.out.println(entry);
            }
            System.out.println("Full log: " + log.getLogFile().toAbsolutePath());
        } catch (FileOperationException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private void updateIncidentStatus() {
        System.out.println("\n--- Update Incident Status (" + loggedInTeamId + ") ---");
        List<RescueIncident> myIncidents = coordinator.getActiveIncidentsForTeam(loggedInTeamId);
        if (myIncidents.isEmpty()) {
            System.out.println("Team " + loggedInTeamId + " has no Assigned or In Progress incidents.");
            return;
        }
        System.out.println("Your active incidents:");
        printIncidentTable(myIncidents);

        RescueIncident incident = null;
        while (incident == null) {
            String id = ask("\nEnter your assigned Incident ID (or 0 to go back): ");
            if (id.equals(BACK)) {
                return;
            }
            try {
                incident = coordinator.getActiveIncidentForTeam(id, loggedInTeamId);
            } catch (RescueSystemException e) {
                printError(e);
            }
        }

        System.out.println();
        System.out.println(incident.toDetailedString());
        if (!askYesNo("\nUpdate the status of this incident?")) {
            System.out.println("Status not changed.");
            return;
        }

        List<IncidentStatus> allowed = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (IncidentStatus status : IncidentStatus.values()) {
            if (incident.getStatus().canChangeTo(status)) {
                allowed.add(status);
                labels.add(status.getDisplayName());
            }
        }
        IncidentStatus newStatus = allowed.get(askChoice("New status:", labels));
        try {
            coordinator.updateIncidentStatusForTeam(incident.getIncidentId(), loggedInTeamId, newStatus);
            System.out.println("\nStatus updated and saved.");
        } catch (RescueSystemException e) {
            printError(e);
        }

        System.out.println(incident.toDetailedString());
        RescueTeam team = incident.getAssignedTeam();
        if (team != null) {
            System.out.println("Team " + team.getTeamId() + " is now " + team.getStatus()
                    + " (workload " + team.getWorkloadText() + ").");
        }
    }

    private void generateReport() {
        try {
            System.out.println();
            System.out.println(coordinator.generateReport());
        } catch (FileOperationException e) {
            System.out.println("ERROR: Report could not be saved: " + e.getMessage());
            coordinator.getActivityLog().record("Save failed: report could not be saved: " + e.getMessage());
            System.out.println(coordinator.buildReport());
        }
    }

    private String ask(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim().replaceAll("\\s+", " ");
    }

    private static boolean hasSeparator(String text) {
        for (char c : SEPARATORS.toCharArray()) {
            if (text.indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    private String askText(String prompt) {
        while (true) {
            String answer = ask(prompt);
            if (answer.isEmpty()) {
                System.out.println("  This field cannot be empty.");
            } else if (hasSeparator(answer)) {
                System.out.println("  Please do not use the characters , ; : or |");
            } else {
                return answer;
            }
        }
    }

    private String askOptionalText(String prompt) {
        while (true) {
            String answer = ask(prompt);
            if (answer.isEmpty() || !hasSeparator(answer)) {
                return answer;
            }
            System.out.println("  Please do not use the characters , ; : or |");
        }
    }

    private int askNumber(String prompt, int min, int max) {
        while (true) {
            String answer = ask(prompt);
            try {
                int value = Integer.parseInt(answer);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("  Enter a whole number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  '" + answer + "' is not a whole number. Try again.");
            }
        }
    }

    private double askDecimal(String prompt, double min) {
        while (true) {
            String answer = ask(prompt);
            try {
                double value = Double.parseDouble(answer);
                if (!Double.isNaN(value) && value >= min ) {
                    return value;
                }
                System.out.println("  Enter a number greater than " + min);
            } catch (NumberFormatException e) {
                System.out.println("  '" + answer + "' is not a number. Try again.");
            }
        }
    }

    private boolean askYesNo(String prompt) {
        while (true) {
            String answer = ask(prompt + " (y/n): ").toLowerCase();
            if (answer.equals("y") || answer.equals("yes")) {
                return true;
            }
            if (answer.equals("n") || answer.equals("no")) {
                return false;
            }
            System.out.println("  Please answer y or n.");
        }
    }

    private List<String> askList(String prompt, boolean required) {
        while (true) {
            String answer = ask(prompt);
            if (answer.contains(";") || answer.contains(":") || answer.contains("|")) {
                System.out.println("  Separate items with commas only. Do not use ; : or |");
                continue;
            }
            List<String> items = new ArrayList<>();
            for (String part : answer.split(",")) {
                String item = part.trim();
                if (!item.isEmpty() && !containsIgnoreCase(items, item)) {
                    items.add(item);
                }
            }
            if (required && items.isEmpty()) {
                System.out.println("  Please enter at least one value.");
            } else {
                return items;
            }
        }
    }

    private static boolean containsIgnoreCase(List<String> items, String value) {
        for (String item : items) {
            if (item.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    private String askPhoneNumber(String prompt) {
        while (true) {
            String answer = ask(prompt);
            if (isValidPhoneNumber(answer)) {
                return answer;
            }
            System.out.println("  Enter exactly 10 digits, e.g. 0771234567.");
        }
    }

    private static boolean isValidPhoneNumber(String text) {
        if (text.length() != 10) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    private int askChoice(String title, List<String> options) {
        System.out.println(title);
        for (int i = 0; i < options.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + options.get(i));
        }
        return askNumber("Choose 1-" + options.size() + ": ", 1, options.size()) - 1;
    }
}
