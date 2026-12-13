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
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import testsupport.TestData;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class IncidentManagerTest {
    private IncidentManager manager;

    @BeforeEach
    void setUp() {
        manager = new IncidentManager();
    }

    private RescueIncident report(Animal animal) throws RescueSystemException {
        return manager.reportIncident(animal, "Forest", false, TestData.reporter());
    }

    @Test
    void reportingCreatesAssessedPendingIncidentsWithUniqueIds() throws Exception {
        RescueIncident first = report(TestData.dog());
        RescueIncident second = report(TestData.dog());
        assertEquals("INC-1000", first.getIncidentId());
        assertEquals("INC-1001", second.getIncidentId());
        assertEquals(PriorityLevel.LOW, first.getPriorityLevel());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, first.getStatus());
        assertSame(first, manager.getIncident(" inc-1000 "));
    }

    @Test
    void invalidReportsAreRejectedAndNothingIsStored() {
        assertThrows(InvalidIncidentDataException.class, () -> report(null));
        assertThrows(MissingLocationException.class,
                () -> manager.reportIncident(TestData.dog(), " ", false, TestData.reporter()));
        assertThrows(InvalidIncidentDataException.class,
                () -> manager.reportIncident(TestData.dog(), "Park", false, null));
        assertTrue(manager.getIncidentsByPriority().isEmpty());
    }

    @Test
    void duplicateIncidentIdIsRejected() throws Exception {
        manager.addIncident(TestData.incident("INC-5", TestData.dog()));
        assertThrows(DuplicateIncidentException.class,
                () -> manager.addIncident(TestData.incident("inc-5", TestData.dog())));
        assertThrows(InvalidIncidentDataException.class, () -> manager.addIncident(null));
    }

    @Test
    void newIdsContinueAfterLoadedOnesAndWrapAtTheMaximum() throws Exception {
        manager.addIncident(TestData.incident("INC-2500", TestData.dog()));
        assertEquals("INC-2501", manager.generateIncidentId());
        manager.addIncident(TestData.incident("INC-1000", TestData.dog()));
        manager.addIncident(TestData.incident("INC-999999999", TestData.dog()));
        assertEquals("INC-1001", manager.generateIncidentId(), "1000 is taken, so the next free ID is used");
    }

    @Test
    void incidentsAreOrderedByPriorityThenId() throws Exception {
        RescueIncident low = report(TestData.dog());
        RescueIncident lowLater = report(TestData.dog());
        RescueIncident critical = manager.reportIncident(TestData.cobra(), "School", true, TestData.reporter());
        RescueIncident medium = report(TestData.cobra());
        assertEquals(Arrays.asList(critical, medium, low, lowLater), manager.getIncidentsByPriority());
        assertEquals(critical, manager.getPendingIncidents().get(0));
    }

    @Test
    void unknownIncidentIsReported() {
        assertNull(manager.findIncidentById(null));
        assertThrows(IncidentNotFoundException.class, () -> manager.getIncident("INC-1"));
        assertThrows(IncidentNotFoundException.class, () -> manager.removeIncident("INC-1"));
    }

    @Test
    void removingAnActiveIncidentFreesItsTeam() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 1);
        manager.addTeam(team);
        String id = report(TestData.dog()).getIncidentId();
        manager.assignTeam(id, "TEAM-1");
        manager.removeIncident(id);
        assertEquals(0, team.getCurrentWorkload());
        assertNull(manager.findIncidentById(id));
    }

    @Test
    void invalidTeamsAreRejected() throws Exception {
        manager.addTeam(TestData.team("TEAM-1", 1));
        assertThrows(InvalidTeamException.class, () -> manager.addTeam(null));
        assertThrows(InvalidTeamException.class, () -> manager.addTeam(TestData.team("team-1", 2)));
        assertThrows(InvalidTeamException.class, () -> manager.getTeam("TEAM-9"));
        assertEquals(1, manager.getAllTeams().size());
    }

    @Test
    void returnedListsAreCopies() throws Exception {
        manager.addTeam(TestData.team("TEAM-1", 1));
        report(TestData.dog());
        manager.getAllTeams().clear();
        manager.getIncidentsByPriority().clear();
        assertEquals(1, manager.getAllTeams().size());
        assertEquals(1, manager.getIncidentsByPriority().size());
    }

    @Test
    void assignsASuitableTeamAndCompletesTheRescue() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 1);
        manager.addTeam(team);
        String id = report(TestData.cobra()).getIncidentId();
        assertEquals(Collections.singletonList(team), manager.findSuitableTeams(id));
        manager.assignTeam(id, "team-1");
        assertThrows(InvalidStatusTransitionException.class, () -> manager.findSuitableTeams(id));
        assertThrows(InvalidStatusTransitionException.class, () -> manager.assignTeam(id, "TEAM-1"));
        manager.updateIncidentStatus(id, IncidentStatus.IN_PROGRESS);
        manager.updateIncidentStatus(id, IncidentStatus.COMPLETED);
        assertTrue(team.isAvailable());
        assertTrue(manager.getPendingIncidents().isEmpty());
    }

    @Test
    void unavailableOrFullTeamCannotBeAssigned() throws Exception {
        manager.addTeam(TestData.team("TEAM-1", 1));
        String first = report(TestData.dog()).getIncidentId();
        String second = report(TestData.dog()).getIncidentId();
        manager.setTeamAvailability("TEAM-1", false);
        assertThrows(TeamUnavailableException.class, () -> manager.assignTeam(first, "TEAM-1"));
        manager.setTeamAvailability("TEAM-1", true);
        manager.assignTeam(first, "TEAM-1");
        assertThrows(TeamUnavailableException.class, () -> manager.assignTeam(second, "TEAM-1"));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, manager.getIncident(second).getStatus());
    }

    @Test
    void unsuitableTeamsCannotBeAssigned() throws Exception {
        manager.addTeam(TestData.team("TEAM-1", 1, Collections.singletonList("Bird"),
                Collections.singletonList("First Aid"), null));
        manager.addTeam(TestData.team("TEAM-2", 1, Collections.singletonList("Reptile"),
                Collections.singletonList("First Aid"), null));
        manager.addTeam(TestData.team("TEAM-3", 1, Collections.singletonList("Reptile"),
                Collections.singletonList("Venom Handling"), null));
        String id = report(TestData.cobra()).getIncidentId();
        assertThrows(InvalidTeamException.class, () -> manager.assignTeam(id, "TEAM-1"), "wrong animal");
        assertThrows(InvalidTeamException.class, () -> manager.assignTeam(id, "TEAM-2"), "missing skill");
        assertThrows(MissingEquipmentException.class, () -> manager.assignTeam(id, "TEAM-3"));
        assertThrows(InvalidTeamException.class, () -> manager.assignTeam(id, "TEAM-9"), "unknown team");
        assertTrue(manager.findSuitableTeams(id).isEmpty());
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, manager.getIncident(id).getStatus());
    }

    @Test
    void workloadsAreRebuiltFromActiveIncidents() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 3);
        manager.addTeam(team);
        IncidentStatus[] statuses = {IncidentStatus.ASSIGNED, IncidentStatus.IN_PROGRESS,
                IncidentStatus.COMPLETED, IncidentStatus.CANCELLED};
        for (IncidentStatus status : statuses) {
            report(TestData.dog()).restoreState(status, team);
        }
        manager.recalculateTeamWorkloads();
        assertEquals(2, team.getCurrentWorkload());
    }
}
