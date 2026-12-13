package service;

import model.Equipment;
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.Test;
import testsupport.TestData;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TeamMatcherTest {
    private final TeamMatcher matcher = new TeamMatcher();

    @Test
    void onlyAvailableTeamsAreSearched() throws Exception {
        RescueTeam free = TestData.team("TEAM-1", 1);
        RescueTeam off = TestData.team("TEAM-2", 1);
        off.setMarkedUnavailable(true);
        RescueTeam full = TestData.team("TEAM-3", 1);
        TestData.incident("INC-1", TestData.dog()).assignTeam(full);
        assertEquals(Collections.singletonList(free),
                matcher.searchAvailableTeams(Arrays.asList(free, off, full)));
    }

    @Test
    void matchesAnimalTypeSkillsAndEquipment() throws Exception {
        List<String> reptile = Collections.singletonList("Reptile");
        List<String> venom = Collections.singletonList("Venom Handling");
        List<Equipment> hook = Collections.singletonList(new Equipment("E1", "Snake Hook", true));
        RescueTeam good = TestData.team("TEAM-1", 1, reptile, venom, hook);
        RescueTeam wrongAnimal = TestData.team("TEAM-2", 1, Collections.singletonList("Bird"), venom, hook);
        RescueTeam wrongSkill = TestData.team("TEAM-3", 1, reptile, Collections.singletonList("Climbing"), hook);
        RescueTeam noEquipment = TestData.team("TEAM-4", 1, reptile, venom, null);
        RescueTeam brokenEquipment = TestData.team("TEAM-5", 1, reptile, venom,
                Collections.singletonList(new Equipment("E2", "Snake Hook", false)));

        RescueIncident incident = TestData.incident("INC-1", TestData.cobra());
        assertEquals(Collections.singletonList(good), matcher.findSuitableTeams(incident,
                Arrays.asList(wrongAnimal, wrongSkill, noEquipment, brokenEquipment, good)));
    }

    @Test
    void sortsByWorkloadThenTeamId() throws Exception {
        RescueTeam busy = TestData.team("TEAM-01", 5);
        busy.restoreOneIncident();
        busy.restoreOneIncident();
        RescueTeam lightB = TestData.team("TEAM-03", 5);
        RescueTeam lightA = TestData.team("TEAM-02", 5);
        RescueTeam medium = TestData.team("TEAM-04", 5);
        medium.restoreOneIncident();
        assertEquals(Arrays.asList(lightA, lightB, medium, busy), matcher.findSuitableTeams(
                TestData.incident("INC-1", TestData.dog()), Arrays.asList(busy, medium, lightB, lightA)));
    }

    @Test
    void handlesNullInput() throws Exception {
        assertTrue(matcher.findSuitableTeams(null, Collections.emptyList()).isEmpty());
        assertTrue(matcher.findSuitableTeams(TestData.incident("INC-1", TestData.dog()), null).isEmpty());
    }
}
