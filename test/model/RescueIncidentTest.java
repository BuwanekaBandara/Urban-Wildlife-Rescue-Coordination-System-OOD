package model;

import exceptions.InvalidIncidentDataException;
import exceptions.InvalidPriorityException;
import exceptions.InvalidStatusTransitionException;
import exceptions.InvalidTeamException;
import exceptions.MissingLocationException;
import exceptions.TeamUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import testsupport.TestData;

import static org.junit.jupiter.api.Assertions.*;

class RescueIncidentTest {
    private RescueIncident incident;
    private RescueTeam team;

    @BeforeEach
    void setUp() throws Exception {
        incident = TestData.incident("INC-1000", TestData.dog());
        team = TestData.team("TEAM-01", 1);
    }

    @Test
    void newIncidentIsPendingWithNoTeamOrPriority() {
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertNull(incident.getAssignedTeam());
        assertNull(incident.getPriorityLevel());
        assertEquals("Not assessed", incident.getPriorityText());
        assertNotNull(incident.getReportedAt());
    }

    @ParameterizedTest
    @CsvSource({"INC-1000,1000", "' inc-7 ',7", "INC-999999999,999999999"})
    void parsesValidIds(String id, int expected) {
        assertEquals(expected, RescueIncident.parseIdNumber(id));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "1000", "INC1000", "INC-", "INC-12A", "INC--1", "INC-1234567890"})
    void rejectsInvalidIds(String id) {
        assertEquals(-1, RescueIncident.parseIdNumber(id));
        assertThrows(InvalidIncidentDataException.class, () -> TestData.incident(id, TestData.dog()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void rejectsMissingLocation(String location) {
        assertThrows(MissingLocationException.class,
                () -> new RescueIncident("INC-1", TestData.dog(), location, false, TestData.reporter()));
    }

    @Test
    void rejectsMissingAnimalOrReporter() {
        assertThrows(InvalidIncidentDataException.class, () -> TestData.incident("INC-1", null));
        assertThrows(InvalidIncidentDataException.class,
                () -> new RescueIncident("INC-1", TestData.dog(), "Park", false, null));
    }

    @Test
    void priorityScoreAndLevelMustAgree() throws Exception {
        incident.applyPriority(80, PriorityLevel.CRITICAL);
        assertEquals("Critical (80)", incident.getPriorityText());
        assertThrows(InvalidPriorityException.class, () -> incident.applyPriority(10, PriorityLevel.HIGH));
        assertThrows(InvalidPriorityException.class, () -> incident.applyPriority(10, null));
        assertEquals(80, incident.getPriorityScore(), "A rejected priority must not change the old one");
    }

    @Test
    void assigningATeamUpdatesBothSides() throws Exception {
        incident.assignTeam(team);
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
        assertSame(team, incident.getAssignedTeam());
        assertEquals(1, team.getCurrentWorkload());
    }

    @Test
    void cannotAssignNullTeamOrAssignTwice() throws Exception {
        assertThrows(InvalidTeamException.class, () -> incident.assignTeam(null));
        incident.assignTeam(team);
        RescueTeam other = TestData.team("TEAM-02", 1);
        assertThrows(InvalidStatusTransitionException.class, () -> incident.assignTeam(other));
        assertEquals(0, other.getCurrentWorkload());
    }

    @Test
    void failedAssignmentLeavesIncidentPending() throws Exception {
        team.setMarkedUnavailable(true);
        assertThrows(TeamUnavailableException.class, () -> incident.assignTeam(team));
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertNull(incident.getAssignedTeam());
    }

    @ParameterizedTest
    @ValueSource(strings = {"COMPLETED", "CANCELLED"})
    void closingAnIncidentFreesTheTeamAndIsFinal(IncidentStatus closed) throws Exception {
        incident.assignTeam(team);
        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        assertEquals(1, team.getCurrentWorkload());
        incident.updateStatus(closed);
        assertEquals(0, team.getCurrentWorkload());
        assertThrows(InvalidStatusTransitionException.class,
                () -> incident.updateStatus(IncidentStatus.IN_PROGRESS));
        assertEquals(0, team.getCurrentWorkload());
    }

    @Test
    void rejectsInvalidStatusUpdates() throws Exception {
        assertThrows(InvalidStatusTransitionException.class,
                () -> incident.updateStatus(IncidentStatus.IN_PROGRESS), "no team yet");
        incident.assignTeam(team);
        assertThrows(InvalidStatusTransitionException.class, () -> incident.updateStatus(null));
        assertThrows(InvalidStatusTransitionException.class,
                () -> incident.updateStatus(IncidentStatus.PENDING_ASSIGNMENT));
        assertEquals(IncidentStatus.ASSIGNED, incident.getStatus());
    }

    @Test
    void detailedTextShowsTheMainFacts() throws Exception {
        incident.applyPriority(15, PriorityLevel.LOW);
        incident.setFlaggedForReview(true);
        String text = incident.toDetailedString();
        assertTrue(text.contains("INC-1000"));
        assertTrue(text.contains("Low (15)  ** flagged for review **"));
        assertTrue(text.contains("Mammal - Dog"));
        assertTrue(text.contains("Nimal (0771234567)"));
        assertTrue(text.endsWith("None"));
    }
}
