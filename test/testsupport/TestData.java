package testsupport;

import exceptions.RescueSystemException;
import model.Animal;
import model.AnimalCondition;
import model.Bird;
import model.Equipment;
import model.Mammal;
import model.Reporter;
import model.Reptile;
import model.RescueIncident;
import model.RescueTeam;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class TestData {
    private TestData() {
    }

    public static Mammal dog() throws RescueSystemException {
        return new Mammal("Dog", AnimalCondition.DISPLACED, 1, null, false, 10);
    }

    public static Reptile cobra() throws RescueSystemException {
        return new Reptile("Cobra", AnimalCondition.TRAPPED, 1, Collections.singletonList("Snake Hook"), true);
    }

    public static Bird highPigeon() throws RescueSystemException {
        return new Bird("Pigeon", AnimalCondition.TRAPPED, 1, null, true, 12);
    }

    public static Reporter reporter() throws RescueSystemException {
        return new Reporter("Nimal", "0771234567");
    }

    public static RescueIncident incident(String id, Animal animal) throws RescueSystemException {
        return new RescueIncident(id, animal, "Forest", false, reporter());
    }

    public static RescueTeam team(String id, int capacity) throws RescueSystemException {
        return team(id, capacity, Arrays.asList("Bird", "Mammal", "Reptile"),
                Arrays.asList("Climbing", "Venom Handling", "Animal Restraint"),
                Collections.singletonList(new Equipment("EQ-1", "Snake Hook", true)));
    }

    public static RescueTeam team(String id, int capacity, List<String> animals, List<String> skills,
                                  List<Equipment> equipment) throws RescueSystemException {
        return new RescueTeam(id, Arrays.asList("Alice", "Bob"), animals, skills, equipment, capacity);
    }
}
