package filehandling;

import exceptions.FileOperationException;
import exceptions.RescueSystemException;
import model.Equipment;
import model.IncidentStatus;
import model.PriorityLevel;
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import service.IncidentManager;
import testsupport.TestData;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileManagerTest {
    private static final String GOOD_ROW = "INC-1000,Mammal,Dog,Injured,1,false;10.0,Forest,false,"
            + "Nimal,077,30,Medium,Pending Assignment,NONE,,false,2026-12-01T10:00";

    @TempDir
    Path folder;
    private FileManager files;
    private IncidentManager manager;

    @BeforeEach
    void setUp() {
        files = new FileManager(folder);
        manager = new IncidentManager();
    }

    private void write(String name, String... lines) throws IOException {
        Files.write(folder.resolve(name), Arrays.asList(lines), StandardCharsets.UTF_8);
    }

    private List<RescueIncident> loadRows(String... rows) throws Exception {
        write(FileManager.INCIDENTS_FILE_NAME, rows);
        return files.loadIncidents(manager);
    }

    private RescueIncident saveAndLoad(RescueIncident incident) throws RescueSystemException {
        manager.getPriorityCalculator().assess(incident);
        files.saveIncidents(Collections.singletonList(incident));
        List<RescueIncident> loaded = files.loadIncidents(manager);
        assertEquals(1, loaded.size(), "row was not loaded back: " + files.drainWarnings());
        return loaded.get(0);
    }

    @Test
    void missingFilesGiveEmptyLists() throws Exception {
        assertTrue(files.loadTeams().isEmpty());
        assertTrue(files.loadIncidents(manager).isEmpty());
        assertTrue(files.drainWarnings().isEmpty());
    }

    @Test
    void teamSurvivesSaveAndLoad() throws Exception {
        RescueTeam team = TestData.team("TEAM-01", 3, Arrays.asList("Bird", "Reptile"),
                Arrays.asList("Climbing", "First Aid"),
                Arrays.asList(new Equipment("EQ-1", "Net", true), new Equipment("EQ-2", "Rope", false)));
        team.setMarkedUnavailable(true);
        files.saveTeams(Collections.singletonList(team));
        RescueTeam loaded = files.loadTeams().get(0);
        assertEquals(team.toDetailedString(), loaded.toDetailedString());
        assertEquals("EQ-2", loaded.getEquipment().get(1).getEquipmentId());
        assertFalse(loaded.getEquipment().get(1).isOperational());
    }

    @Test
    void badTeamRowsAreSkippedWithWarningsAndABackup() throws Exception {
        write(FileManager.TEAMS_FILE_NAME, FileManager.TEAMS_HEADER,
                "TEAM-1,Alice,First Aid,Bird,EQ-1:Net:true,2,0,Available",
                "too,few,columns",
                "BAD-ID,Alice,First Aid,Bird,,2,0,Available",
                "TEAM-2,Alice,First Aid,Fish,,2,0,Available",
                "TEAM-3,Alice,First Aid,Bird,EQ-1:Net,2,0,Available",
                "TEAM-4,Alice,First Aid,Bird,,two,0,Available",
                "TEAM-5,Alice,First Aid,Bird,,2,0,Sleeping",
                "");
        assertEquals(1, files.loadTeams().size());
        assertEquals(7, files.drainWarnings().size(), "6 skipped rows + 1 backup message");
        assertTrue(Files.exists(folder.resolve("teams.csv.bak")));
        assertTrue(files.drainWarnings().isEmpty(), "warnings are handed over only once");
    }

    @Test
    void incidentSurvivesSaveAndLoad() throws Exception {
        RescueTeam team = TestData.team("TEAM-01", 3);
        manager.addTeam(team);
        RescueIncident original = new RescueIncident("INC-1234", TestData.cobra(), "Main Road", true,
                TestData.reporter());
        original.setFlaggedForReview(true);
        original.assignTeam(team);
        RescueIncident loaded = saveAndLoad(original);
        assertEquals(original.toDetailedString(), loaded.toDetailedString());
        assertEquals(original.getReportedAt(), loaded.getReportedAt());
        assertSame(team, loaded.getAssignedTeam());
    }

    @Test
    void commasInTextDoNotBreakTheRow() throws Exception {
        RescueIncident loaded = saveAndLoad(new RescueIncident("INC-1", TestData.dog(),
                "Galle Road, Colombo", false, TestData.reporter()));
        assertTrue(loaded.getLocation().startsWith("Galle Road"));
        assertTrue(loaded.getLocation().endsWith("Colombo"));
    }

    @Test
    void nonEnglishTextSurvives() throws Exception {
        assertEquals("කොළඹ", saveAndLoad(new RescueIncident("INC-1", TestData.dog(), "කොළඹ", false,
                TestData.reporter())).getLocation());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "only,three,columns",
            "1000,Mammal,Dog,Injured,1,false;10.0,Forest,false,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Fish,Nemo,Injured,1,,Forest,false,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Hungry,1,false;10.0,Forest,false,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,many,false;10.0,Forest,false,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,1,false;10.0,,false,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,1,false;10.0,Forest,maybe,N,077,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,1,false;10.0,Forest,false,N,,30,Medium,Pending Assignment,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,1,false;10.0,Forest,false,N,077,30,Medium,Unknown,NONE,,false,",
            "INC-1,Mammal,Dog,Injured,1,false;10.0,Forest,false,N,077,30,Medium,Pending Assignment,NONE,,false,today"})
    void badIncidentRowIsSkippedButGoodRowsLoad(String badRow) throws Exception {
        List<RescueIncident> loaded = loadRows(FileManager.INCIDENTS_HEADER, badRow, GOOD_ROW);
        assertEquals(1, loaded.size());
        assertEquals("INC-1000", loaded.get(0).getIncidentId());
        assertTrue(files.drainWarnings().get(0).startsWith("incidents.csv line 2 skipped"));
        assertTrue(Files.exists(folder.resolve("incidents.csv.bak")));
    }

    @Test
    void duplicateIncidentRowIsSkipped() throws Exception {
        assertEquals(1, loadRows(GOOD_ROW, GOOD_ROW).size());
        assertTrue(files.drainWarnings().get(0).contains("duplicate incident ID"));
    }

    @ParameterizedTest
    @ValueSource(strings = {",30,Medium,;,abc,Medium,", ",30,Medium,;,30,Critical,", ",30,Medium,;,-5,Low,",
            ",30,Medium,;,30,,"})
    void invalidPriorityIsRecalculatedAndFlagged(String change) throws Exception {
        String[] parts = change.split(";");
        RescueIncident incident = loadRows(GOOD_ROW.replace(parts[0], parts[1])).get(0);
        assertEquals(30, incident.getPriorityScore());
        assertEquals(PriorityLevel.MEDIUM, incident.getPriorityLevel());
        assertTrue(incident.isFlaggedForReview());
    }

    @Test
    void activeIncidentWithUnknownTeamGoesBackToPending() throws Exception {
        RescueIncident incident = loadRows(GOOD_ROW.replace("Pending Assignment,NONE", "Assigned,TEAM-9")).get(0);
        assertEquals(IncidentStatus.PENDING_ASSIGNMENT, incident.getStatus());
        assertTrue(incident.isFlaggedForReview());
        assertTrue(files.drainWarnings().get(0).contains("TEAM-9"));
    }

    @Test
    void oldThirteenColumnRowsStillLoad() throws Exception {
        RescueIncident incident = loadRows(
                "INC-1,Bird,Crow,Injured,1,true;3.0,Forest,false,077,30,Medium,Pending Assignment,NONE").get(0);
        assertEquals("Anonymous", incident.getReporter().getName());
        assertEquals("077", incident.getReporter().getContactDetails());
        assertEquals(30, incident.getPriorityScore());
    }

    @Test
    void byteOrderMarkFromExcelIsIgnored() throws Exception {
        assertEquals(1, loadRows("﻿" + FileManager.INCIDENTS_HEADER, GOOD_ROW).size());
        assertTrue(files.drainWarnings().isEmpty());
    }

    @Test
    void readAndWriteFailuresBecomeFileOperationExceptions() throws Exception {
        Files.createDirectory(folder.resolve(FileManager.TEAMS_FILE_NAME));
        Files.createDirectory(folder.resolve(FileManager.INCIDENTS_FILE_NAME));
        assertThrows(FileOperationException.class, () -> files.loadTeams());
        assertThrows(FileOperationException.class, () -> files.loadIncidents(manager));
        FileManager blocked = new FileManager(Files.createFile(folder.resolve("not-a-folder")));
        FileOperationException e = assertThrows(FileOperationException.class,
                () -> blocked.saveTeams(Collections.emptyList()));
        assertTrue(e.getCause() instanceof IOException);
    }

    @Test
    void savingCreatesTheFolderAndLeavesNoTempFile() throws Exception {
        Path nested = folder.resolve("a").resolve("b");
        Path report = new FileManager(nested).saveReport("line 1\nline 2");
        assertEquals(Arrays.asList("line 1", "line 2"), Files.readAllLines(report));
        assertFalse(Files.exists(nested.resolve(FileManager.REPORT_FILE_NAME + ".tmp")));
    }
}
