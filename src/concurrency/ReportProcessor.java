package concurrency;

import exceptions.RescueSystemException;
import model.Animal;
import model.AnimalCondition;
import model.AnimalFactory;
import model.Reporter;
import model.RescueIncident;
import service.IncidentManager;

import java.util.List;
import java.util.concurrent.Callable;

public class ReportProcessor implements Callable<RescueIncident> {
    private final IncidentManager manager;
    private final String animalType;
    private final String species;
    private final AnimalCondition condition;
    private final int count;
    private final List<String> specialRequirements;
    private final String animalAttributes;
    private final String location;
    private final boolean immediateDanger;
    private final Reporter reporter;

    public ReportProcessor(IncidentManager manager, String animalType, String species, AnimalCondition condition,
                           int count, List<String> specialRequirements, String animalAttributes,
                           String location, boolean immediateDanger, Reporter reporter) {
        this.manager = manager;
        this.animalType = animalType;
        this.species = species;
        this.condition = condition;
        this.count = count;
        this.specialRequirements = specialRequirements;
        this.animalAttributes = animalAttributes;
        this.location = location;
        this.immediateDanger = immediateDanger;
        this.reporter = reporter;
    }

    @Override
    public RescueIncident call() throws RescueSystemException {
        String thread = Thread.currentThread().getName();
        System.out.println("  [" + thread + "] processing report: " + species + " at " + location);
        Animal animal = AnimalFactory.create(animalType, species, condition, count, specialRequirements, animalAttributes);
        RescueIncident incident = manager.reportIncident(animal, location, immediateDanger, reporter);
        System.out.println("  [" + thread + "] created " + incident.getIncidentId()
                + " with priority " + incident.getPriorityText());
        return incident;
    }
}
