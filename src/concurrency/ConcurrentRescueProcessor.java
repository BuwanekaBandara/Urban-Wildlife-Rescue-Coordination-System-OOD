package concurrency;

import model.RescueIncident;
import model.RescueTeam;
import service.IncidentManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class ConcurrentRescueProcessor {
    public static final int DEFAULT_THREADS = 4;

    private final IncidentManager manager;
    private final int threadCount;

    public ConcurrentRescueProcessor(IncidentManager manager) {
        this(manager, DEFAULT_THREADS);
    }

    public ConcurrentRescueProcessor(IncidentManager manager, int threadCount) {
        this.manager = manager;
        this.threadCount = Math.max(1, threadCount);
    }

    public List<RescueIncident> processReports(List<ReportProcessor> reports, List<String> errors) {
        List<RescueIncident> created = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<RescueIncident>> futures = pool.invokeAll(reports);
            for (Future<RescueIncident> future : futures) {
                try {
                    created.add(future.get());
                } catch (ExecutionException e) {
                    errors.add(reasonFor(e));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errors.add("Report processing was interrupted.");
        } finally {
            shutdown(pool);
        }
        return created;
    }

    public void recalculatePriorities(List<RescueIncident> incidents, List<String> errors) {
        List<PriorityTask> tasks = new ArrayList<>();
        for (RescueIncident incident : incidents) {
            tasks.add(new PriorityTask(manager.getPriorityCalculator(), incident));
        }
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<Integer>> futures = pool.invokeAll(tasks);
            for (int i = 0; i < futures.size(); i++) {
                try {
                    futures.get(i).get();
                } catch (ExecutionException e) {
                    errors.add(incidents.get(i).getIncidentId() + ": " + reasonFor(e));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errors.add("Priority calculation was interrupted.");
        } finally {
            shutdown(pool);
        }
    }

    public Map<RescueIncident, List<RescueTeam>> searchTeamsForPendingIncidents(List<String> errors) {
        List<RescueIncident> pending = manager.getPendingIncidents();
        Map<RescueIncident, List<RescueTeam>> results = new LinkedHashMap<>();
        List<TeamSearchTask> tasks = new ArrayList<>();
        for (RescueIncident incident : pending) {
            tasks.add(new TeamSearchTask(manager, incident.getIncidentId()));
        }
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        try {
            List<Future<List<RescueTeam>>> futures = pool.invokeAll(tasks);
            for (int i = 0; i < futures.size(); i++) {
                try {
                    results.put(pending.get(i), futures.get(i).get());
                } catch (ExecutionException e) {
                    errors.add(pending.get(i).getIncidentId() + ": " + reasonFor(e));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            errors.add("Team search was interrupted.");
        } finally {
            shutdown(pool);
        }
        return results;
    }

    private static String reasonFor(ExecutionException e) {
        return e.getCause() == null ? e.getMessage() : e.getCause().getMessage();
    }

    private static void shutdown(ExecutorService pool) {
        pool.shutdown();
        try {
            if (!pool.awaitTermination(10, TimeUnit.SECONDS)) {
                pool.shutdownNow();
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
