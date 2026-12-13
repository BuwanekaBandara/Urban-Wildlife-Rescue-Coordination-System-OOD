package service;

import exceptions.FileOperationException;
import exceptions.InvalidStatusTransitionException;
import exceptions.RescueSystemException;
import filehandling.FileManager;
import model.IncidentStatus;
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import testsupport.TestData;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RescueCoordinatorTest {
    private static final String TEAM_HEADER =
            "teamId,members,skills,supportedAnimals,equipment,maxCapacity,currentWorkload,status";

    @TempDir
    Path folder;
    private RescueCoordinator coordinator;

    @BeforeEach
    void setUp() {
        coordinator = newCoordinator();
    }

    private RescueCoordinator newCoordinator() {
        return new RescueCoordinator(new IncidentManager(), new FileManager(folder));
    }

    private RescueIncident report() throws RescueSystemException {
        return coordinator.reportIncident(TestData.dog(), "Forest", false, TestData.reporter());
    }

    private static boolean anyContains(List<String> lines, String text) {
        return lines.stream().anyMatch(line -> line.contains(text));
    }

    @Test
    void firstStartCreatesSampleTeams() throws Exception {
        List<String> warnings = coordinator.loadData();
        assertEquals(2, coordinator.getManager().getAllTeams().size());
        assertTrue(anyContains(warnings, "sample teams"));
    }

    @Test
    void everythingSurvivesARestart() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-05", 2));
        String active = report().getIncidentId();
        String done = report().getIncidentId();
        String pending = report().getIncidentId();
        coordinator.assignTeam(active, "TEAM-05");
        coordinator.updateIncidentStatusForTeam(active, "team-05", IncidentStatus.IN_PROGRESS);
        coordinator.assignTeam(done, "TEAM-05");
        coordinator.updateIncidentStatus(done, IncidentStatus.COMPLETED);

        RescueCoordinator restarted = newCoordinator();
        assertEquals(Collections.emptyList(), restarted.loadData());
        assertEquals(IncidentStatus.IN_PROGRESS, restarted.viewIncident(active).getStatus());
        assertEquals(IncidentStatus.COMPLETED, restarted.viewIncident(done).getStatus());
        assertEquals("TEAM-05", restarted.viewIncident(done).getAssignedTeam().getTeamId());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, restarted.viewIncident(pending).getStatus());
        assertEquals(1, restarted.getManager().getTeam("TEAM-05").getCurrentWorkload());
        assertEquals(1, restarted.getActiveIncidentsForTeam("TEAM-05").size());
        assertEquals("INC-1003", restarted.getManager().generateIncidentId());
    }

    @Test
    void unavailableTeamStaysUnavailableAfterRestart() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-05", 2));
        coordinator.setTeamAvailability("TEAM-05", false);
        RescueCoordinator restarted = newCoordinator();
        restarted.loadData();
        assertFalse(restarted.getManager().getTeam("TEAM-05").isAvailable());
    }

    @Test
    void incidentStaysPendingWhenNoTeamFits() throws Exception {
        RescueIncident incident = report();
        assertTrue(coordinator.findSuitableTeams(incident.getIncidentId()).isEmpty());
        String message = coordinator.setAsPendingAssignment(incident.getIncidentId());
        assertTrue(message.contains("remains in Pending Assignment"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
    }

    @Test
    void teamCanOnlyUpdateItsOwnActiveIncidents() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-1", 1));
        coordinator.registerTeam(TestData.team("TEAM-2", 1));
        String id = report().getIncidentId();
        assertThrows(InvalidStatusTransitionException.class,
                () -> coordinator.updateIncidentStatusForTeam(id, "TEAM-1", IncidentStatus.COMPLETED));
        coordinator.assignTeam(id, "TEAM-1");
        assertThrows(InvalidStatusTransitionException.class,
                () -> coordinator.updateIncidentStatusForTeam(id, "TEAM-2", IncidentStatus.COMPLETED));
        coordinator.updateIncidentStatusForTeam(id, "TEAM-1", IncidentStatus.COMPLETED);
        assertThrows(InvalidStatusTransitionException.class,
                () -> coordinator.getActiveIncidentForTeam(id, "TEAM-1"));
    }

    @Test
    void reportCountsCompletedAndPendingIncidents() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-1", 5));
        IncidentStatus[] ends = {IncidentStatus.COMPLETED, IncidentStatus.CANCELLED, IncidentStatus.IN_PROGRESS};
        for (IncidentStatus end : ends) {
            String id = report().getIncidentId();
            coordinator.assignTeam(id, "TEAM-1");
            coordinator.updateIncidentStatus(id, end);
        }
        report();
        String text = coordinator.generateReport();
        assertTrue(text.contains("Total incidents        : 4"));
        assertTrue(text.contains("Completed              : 1"));
        assertTrue(text.contains("Pending (not completed): 2"));
        assertTrue(text.contains("Cancelled              : 1"));
        List<String> saved = Files.readAllLines(folder.resolve(FileManager.REPORT_FILE_NAME));
        assertTrue(anyContains(saved, "COMPLETED INCIDENTS (1)"));
        assertTrue(anyContains(saved, "INC-1003"));
    }

    @Test
    void reviewFlagIsClearedAndSaved() throws Exception {
        RescueIncident incident = report();
        incident.setFlaggedForReview(true);
        assertTrue(RescueCoordinator.formatIncidentRow(incident).endsWith("[REVIEW]"));
        coordinator.markIncidentReviewed(incident.getIncidentId());
        assertFalse(incident.isFlaggedForReview());
    }

    @Test
    void longTextIsShortenedInTheTable() throws Exception {
        RescueIncident incident = coordinator.reportIncident(TestData.dog(),
                "A very long location description", false, TestData.reporter());
        assertTrue(RescueCoordinator.formatIncidentRow(incident).contains("A very long locatio~"));
    }

    @Test
    void saveFailureIsReportedButTheIncidentIsKept() throws Exception {
        Path blocked = Files.createFile(folder.resolve("not-a-folder"));
        RescueCoordinator broken = new RescueCoordinator(new IncidentManager(), new FileManager(blocked));
        FileOperationException e = assertThrows(FileOperationException.class,
                () -> broken.reportIncident(TestData.dog(), "Forest", false, TestData.reporter()));
        assertTrue(e.getMessage().contains("could not be saved"));
        assertEquals(1, broken.viewIncidents().size());
    }

    @Test
    void overloadedTeamGivesAWarningOnLoad() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-1", 2));
        coordinator.assignTeam(report().getIncidentId(), "TEAM-1");
        coordinator.assignTeam(report().getIncidentId(), "TEAM-1");
        Path teams = folder.resolve(FileManager.TEAMS_FILE_NAME);
        String edited = new String(Files.readAllBytes(teams), StandardCharsets.UTF_8).replace(",2,2,", ",1,2,");
        Files.write(teams, edited.getBytes(StandardCharsets.UTF_8));
        RescueCoordinator restarted = newCoordinator();
        assertTrue(anyContains(restarted.loadData(), "maximum of 1"));
        assertFalse(restarted.getManager().getTeam("TEAM-1").isAvailable());
    }

    @Test
    void concurrentSearchCoversPendingIncidentsAndIsLogged() throws Exception {
        coordinator.registerTeam(TestData.team("TEAM-1", 1));
        report();
        report();
        List<String> errors = new ArrayList<>();
        Map<RescueIncident, List<RescueTeam>> found = coordinator.searchTeamsForPendingIncidents(errors);
        assertEquals(2, found.size());
        assertTrue(errors.isEmpty());
        assertTrue(anyContains(coordinator.getActivityLog().readLastEntries(1), "Searched teams"));
    }
}
