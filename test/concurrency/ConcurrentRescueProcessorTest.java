package concurrency;

import exceptions.InvalidAnimalTypeException;
import exceptions.MissingLocationException;
import exceptions.RescueSystemException;
import exceptions.TeamUnavailableException;
import filehandling.FileManager;
import model.AnimalCondition;
import model.IncidentStatus;
import model.PriorityLevel;
import model.RescueIncident;
import model.RescueTeam;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import service.ActivityLog;
import service.IncidentManager;
import service.PriorityCalculator;
import service.RescueCoordinator;
import testsupport.TestData;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class ConcurrentRescueProcessorTest {
    private IncidentManager manager;
    private ConcurrentRescueProcessor processor;
    private List<String> errors;

    @BeforeEach
    void setUp() {
        manager = new IncidentManager();
        processor = new ConcurrentRescueProcessor(manager, 8);
        errors = new ArrayList<>();
    }

    private ReportProcessor report(String type, String location) throws RescueSystemException {
        return new ReportProcessor(manager, type, "Animal", AnimalCondition.INJURED, 1, null, null,
                location, false, TestData.reporter());
    }

    private static int runTogether(List<Callable<Void>> actions, Class<? extends Exception> expected)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(actions.size());
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<Exception>> results = new ArrayList<>();
            for (Callable<Void> action : actions) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        action.call();
                        return null;
                    } catch (Exception e) {
                        return e;
                    }
                }));
            }
            start.countDown();
            int succeeded = 0;
            for (Future<Exception> result : results) {
                Exception e = result.get();
                if (e == null) {
                    succeeded++;
                } else {
                    assertInstanceOf(expected, e);
                }
            }
            return succeeded;
        } finally {
            pool.shutdownNow();
        }
    }

    @RepeatedTest(5)
    void simultaneousReportsAllGetUniqueIds() throws Exception {
        List<ReportProcessor> reports = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            reports.add(report("Mammal", "Place " + i));
        }
        List<RescueIncident> created = processor.processReports(reports, errors);
        Set<String> ids = new HashSet<>();
        for (RescueIncident incident : created) {
            ids.add(incident.getIncidentId());
        }
        assertEquals(Collections.emptyList(), errors);
        assertEquals(200, ids.size());
        assertEquals(200, manager.getIncidentsByPriority().size());
    }

    @Test
    void oneBadReportDoesNotStopTheOthers() throws Exception {
        List<RescueIncident> created = processor.processReports(Arrays.asList(
                report("Bird", "Park"), report("Fish", "Park"), report("Bird", ""), report("Reptile", "Park")),
                errors);
        assertEquals(2, created.size());
        assertEquals(2, errors.size());
        assertTrue(errors.get(0).contains("Invalid animal type"));
        assertTrue(errors.get(1).contains("Location is required"));
    }

    @Test
    void tasksPassOnTheOriginalException() {
        assertThrows(InvalidAnimalTypeException.class, () -> report("Fish", "Park").call());
        assertThrows(MissingLocationException.class, () -> report("Bird", null).call());
    }

    @Test
    void prioritiesAreCalculatedForEveryIncident() throws Exception {
        List<RescueIncident> incidents = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            incidents.add(TestData.incident("INC-" + (1000 + i), TestData.cobra()));
        }
        processor.recalculatePriorities(incidents, errors);
        assertTrue(errors.isEmpty());
        for (RescueIncident incident : incidents) {
            assertEquals(45, incident.getPriorityScore());
            assertEquals(PriorityLevel.MEDIUM, incident.getPriorityLevel());
        }
        assertEquals(45, new PriorityTask(new PriorityCalculator(), incidents.get(0)).call());
    }

    @Test
    void teamSearchReturnsResultsInPriorityOrder() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 1);
        manager.addTeam(team);
        RescueIncident low = manager.reportIncident(TestData.dog(), "Forest", false, TestData.reporter());
        RescueIncident critical = manager.reportIncident(TestData.cobra(), "School", true, TestData.reporter());
        Map<RescueIncident, List<RescueTeam>> found = processor.searchTeamsForPendingIncidents(errors);
        assertEquals(Arrays.asList(critical, low), new ArrayList<>(found.keySet()));
        assertEquals(Collections.singletonList(team), found.get(critical));
        assertTrue(errors.isEmpty());
    }

    @Test
    void emptyInputIsFine() {
        assertTrue(processor.processReports(Collections.emptyList(), errors).isEmpty());
        processor.recalculatePriorities(Collections.emptyList(), errors);
        assertTrue(processor.searchTeamsForPendingIncidents(errors).isEmpty());
        assertTrue(errors.isEmpty());
    }

    @Test
    void interruptionIsReportedAndKept() throws Exception {
        Thread.currentThread().interrupt();
        processor.processReports(Collections.singletonList(report("Bird", "Park")), errors);
        assertTrue(Thread.interrupted(), "the interrupt flag must stay set (this call also clears it)");
        assertEquals(Collections.singletonList("Report processing was interrupted."), errors);
    }

    @RepeatedTest(10)
    void teamIsNeverOverbookedByCompetingThreads() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 3);
        manager.addTeam(team);
        List<Callable<Void>> actions = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String id = manager.reportIncident(TestData.dog(), "Forest", false, TestData.reporter()).getIncidentId();
            actions.add(() -> {
                manager.assignTeam(id, "TEAM-1");
                return null;
            });
        }
        assertEquals(3, runTogether(actions, TeamUnavailableException.class));
        assertEquals(3, team.getCurrentWorkload());
        assertEquals(17, manager.getPendingIncidents().size());
    }

    @RepeatedTest(10)
    void incidentIsCompletedOnlyOnce() throws Exception {
        RescueTeam team = TestData.team("TEAM-1", 2);
        manager.addTeam(team);
        String first = manager.reportIncident(TestData.dog(), "Forest", false, TestData.reporter()).getIncidentId();
        String other = manager.reportIncident(TestData.dog(), "Forest", false, TestData.reporter()).getIncidentId();
        manager.assignTeam(first, "TEAM-1");
        manager.assignTeam(other, "TEAM-1");
        Callable<Void> complete = () -> {
            manager.updateIncidentStatus(first, IncidentStatus.COMPLETED);
            return null;
        };
        assertEquals(1, runTogether(Collections.nCopies(10, complete), RescueSystemException.class));
        assertEquals(1, team.getCurrentWorkload(), "the other incident must still count");
    }

    @Test
    void simultaneousSavesAndLogEntriesAreNotLost(@TempDir Path folder) throws Exception {
        RescueCoordinator coordinator = new RescueCoordinator(manager, new FileManager(folder));
        Callable<Void> action = () -> {
            coordinator.reportIncident(TestData.dog(), "Forest", false, TestData.reporter());
            return null;
        };
        assertEquals(20, runTogether(Collections.nCopies(20, action), RescueSystemException.class));
        assertEquals(20, new FileManager(folder).loadIncidents(new IncidentManager()).size());
        assertEquals(20, new ActivityLog(folder).readLastEntries(100).size());
    }
}
