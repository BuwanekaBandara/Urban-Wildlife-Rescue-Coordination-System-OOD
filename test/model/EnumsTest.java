package model;

import exceptions.InvalidIncidentDataException;
import exceptions.InvalidPriorityException;
import exceptions.InvalidTeamException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EnumsTest {
    @ParameterizedTest
    @CsvSource({"0,LOW", "24,LOW", "25,MEDIUM", "49,MEDIUM", "50,HIGH", "79,HIGH", "80,CRITICAL", "500,CRITICAL"})
    void priorityLevelBoundaries(int score, PriorityLevel expected) throws Exception {
        assertEquals(expected, PriorityLevel.fromScore(score));
    }

    @Test
    void negativePriorityScoreIsRejected() {
        assertThrows(InvalidPriorityException.class, () -> PriorityLevel.fromScore(-1));
    }

    @Test
    void priorityLevelFromText() throws Exception {
        assertEquals(PriorityLevel.CRITICAL, PriorityLevel.fromString(" critical "));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "urgent"})
    void unknownTextIsRejectedByEveryEnum(String text) {
        assertThrows(InvalidPriorityException.class, () -> PriorityLevel.fromString(text));
        assertThrows(InvalidIncidentDataException.class, () -> AnimalCondition.fromString(text));
        assertThrows(InvalidIncidentDataException.class, () -> IncidentStatus.fromString(text));
        assertThrows(InvalidTeamException.class, () -> TeamStatus.fromString(text));
    }

    @Test
    void allFourConditionsFromTheBriefExist() throws Exception {
        for (String text : Arrays.asList("injured", "trapped", "displaced", "abandoned")) {
            assertEquals(text, AnimalCondition.fromString(text).getDisplayName().toLowerCase());
        }
    }

    @Test
    void statusesFromText() throws Exception {
        assertEquals(IncidentStatus.IN_PROGRESS, IncidentStatus.fromString("in progress"));
        assertEquals(IncidentStatus.IN_PROGRESS, IncidentStatus.fromString("IN_PROGRESS"));
        assertEquals(TeamStatus.UNAVAILABLE, TeamStatus.fromString(" unavailable "));
    }

    @Test
    void onlyTheExpectedStatusChangesAreAllowed() {
        Set<String> allowed = new HashSet<>(Arrays.asList(
                "ASSIGNED>IN_PROGRESS", "ASSIGNED>COMPLETED", "ASSIGNED>CANCELLED",
                "IN_PROGRESS>COMPLETED", "IN_PROGRESS>CANCELLED"));
        for (IncidentStatus from : IncidentStatus.values()) {
            assertFalse(from.canChangeTo(null));
            for (IncidentStatus to : IncidentStatus.values()) {
                assertEquals(allowed.contains(from.name() + ">" + to.name()), from.canChangeTo(to),
                        from + " -> " + to);
            }
        }
    }

    @Test
    void activeAndClosedStatuses() {
        assertFalse(IncidentStatus.PENDING_ASSIGNMENT.isActive());
        assertFalse(IncidentStatus.PENDING_ASSIGNMENT.isClosed());
        assertTrue(IncidentStatus.ASSIGNED.isActive());
        assertTrue(IncidentStatus.IN_PROGRESS.isActive());
        assertTrue(IncidentStatus.COMPLETED.isClosed());
        assertTrue(IncidentStatus.CANCELLED.isClosed());
    }

    @Test
    void actorNames() {
        assertEquals("Rescue Coordinator", Actor.RESCUE_COORDINATOR.toString());
    }
}
