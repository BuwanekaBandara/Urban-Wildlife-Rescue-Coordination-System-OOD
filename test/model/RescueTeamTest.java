package model;

import exceptions.InvalidTeamException;
import exceptions.RescueSystemException;
import exceptions.TeamUnavailableException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import testsupport.TestData;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RescueTeamTest {
    private static final List<String> ONE = Collections.singletonList("First Aid");
    private static final List<String> BIRD = Collections.singletonList("Bird");

    @ParameterizedTest
    @ValueSource(strings = {"TEAM-01", "TEAM01", " team-7 "})
    void acceptsValidIds(String id) throws Exception {
        assertEquals(id.trim().toUpperCase(), TestData.team(id, 1).getTeamId());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "01", "TEAM", "TEAM-", "TEAM-A", "TEAM--1"})
    void rejectsInvalidIds(String id) {
        assertThrows(InvalidTeamException.class, () -> TestData.team(id, 1));
    }

    @Test
    void rejectsEmptyMembersAnimalsOrSkills() {
        List<String> blank = Arrays.asList(" ", null);
        assertThrows(InvalidTeamException.class, () -> new RescueTeam("TEAM-1", blank, BIRD, ONE, null, 1));
        assertThrows(InvalidTeamException.class, () -> new RescueTeam("TEAM-1", ONE, null, ONE, null, 1));
        assertThrows(InvalidTeamException.class, () -> new RescueTeam("TEAM-1", ONE, BIRD, blank, null, 1));
    }

    @Test
    void rejectsUnknownAnimalTypeAndRemovesDuplicates() throws Exception {
        assertThrows(InvalidTeamException.class,
                () -> new RescueTeam("TEAM-1", ONE, Collections.singletonList("Fish"), ONE, null, 1));
        RescueTeam team = new RescueTeam("TEAM-1", ONE, Arrays.asList("bird", "BIRD"), ONE, null, 1);
        assertEquals(BIRD, team.getSupportedAnimals());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 21})
    void rejectsCapacityOutsideOneToTwenty(int capacity) {
        assertThrows(InvalidTeamException.class, () -> TestData.team("TEAM-1", capacity));
    }

    @Test
    void statusFollowsWorkloadAndAvailabilityFlag() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 2);
        assertEquals(TeamStatus.AVAILABLE, team.getStatus());
        team.increaseWorkload();
        assertEquals(TeamStatus.AVAILABLE, team.getStatus(), "still has one free slot");
        team.increaseWorkload();
        assertEquals(TeamStatus.ASSIGNED, team.getStatus());
        assertFalse(team.isAvailable());
        assertThrows(TeamUnavailableException.class, team::increaseWorkload);
        assertEquals("2/2", team.getWorkloadText());
        team.decreaseWorkload();
        assertTrue(team.isAvailable());
        team.setMarkedUnavailable(true);
        assertEquals(TeamStatus.UNAVAILABLE, team.getStatus());
        assertFalse(team.isAvailable());
    }

    @Test
    void workloadNeverDropsBelowZero() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 1);
        team.decreaseWorkload();
        assertEquals(0, team.getCurrentWorkload());
    }

    @Test
    void findsMissingSkillsAndEquipment() throws RescueSystemException {
        Equipment hook = new Equipment("EQ-1", "Snake Hook", true);
        RescueTeam team = TestData.team("TEAM-1", 1, BIRD, ONE, Collections.singletonList(hook));
        assertTrue(team.canHandleAnimal("bird"));
        assertFalse(team.canHandleAnimal("Reptile"));
        assertFalse(team.canHandleAnimal(null));
        assertEquals(Collections.singletonList("Climbing"),
                team.getMissingSkills(Arrays.asList("first aid", "Climbing")));
        assertTrue(team.hasRequiredEquipment(Collections.singletonList("snake hook")));
        hook.setOperational(false);
        assertEquals(Collections.singletonList("snake hook"),
                team.getMissingEquipment(Collections.singletonList("snake hook")),
                "broken equipment does not count");
        assertTrue(team.hasRequiredSkills(null));
        assertTrue(team.hasRequiredEquipment(null));
    }

    @Test
    void listsCannotBeChangedFromOutside() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 1);
        assertThrows(UnsupportedOperationException.class, () -> team.getMembers().add("Eve"));
        assertThrows(UnsupportedOperationException.class, () -> team.getSkills().clear());
        assertThrows(UnsupportedOperationException.class, () -> team.getSupportedAnimals().clear());
        assertThrows(UnsupportedOperationException.class, () -> team.getEquipment().clear());
    }
}
