package concurrency;

import exceptions.InvalidPriorityException;
import model.PriorityLevel;
import model.RescueIncident;
import service.PriorityCalculator;

import java.util.concurrent.Callable;

public class PriorityTask implements Callable<Integer> {
    private final PriorityCalculator calculator;
    private final RescueIncident incident;

    public PriorityTask(PriorityCalculator calculator, RescueIncident incident) {
        this.calculator = calculator;
        this.incident = incident;
    }

    @Override
    public Integer call() throws InvalidPriorityException {
        PriorityLevel level = calculator.assess(incident);
        System.out.println("  [" + Thread.currentThread().getName() + "] " + incident.getIncidentId()
                + " -> " + level + " (" + incident.getPriorityScore() + ")");
        return incident.getPriorityScore();
    }
}
