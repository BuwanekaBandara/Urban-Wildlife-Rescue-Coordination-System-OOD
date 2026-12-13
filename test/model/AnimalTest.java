package model;

import exceptions.InvalidAnimalTypeException;
import exceptions.InvalidCsvDataException;
import exceptions.InvalidIncidentDataException;
import exceptions.RescueSystemException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class AnimalTest {
    private static Bird bird(boolean canFly, double height) throws RescueSystemException {
        return new Bird("Crow", AnimalCondition.INJURED, 1, null, canFly, height);
    }

    private static Mammal mammal(boolean aggressive, double weight) throws RescueSystemException {
        return new Mammal("Dog", AnimalCondition.INJURED, 1, null, aggressive, weight);
    }

    @Test
    void trimsSpeciesAndCleansSpecialRequirements() throws Exception {
        Animal animal = new Mammal("  Cat ", AnimalCondition.TRAPPED, 2,
                Arrays.asList(" Animal Carrier ", "", null), false, 4);
        assertEquals("Cat", animal.getSpecies());
        assertEquals(Collections.singletonList("animal carrier"), animal.getSpecialRequirements());
        assertEquals("Mammal (Cat) x2, Trapped", animal.toString());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void rejectsMissingSpecies(String species) {
        assertThrows(InvalidIncidentDataException.class,
                () -> new Reptile(species, AnimalCondition.INJURED, 1, null, false));
    }

    @Test
    void rejectsMissingCondition() {
        assertThrows(InvalidIncidentDataException.class, () -> new Reptile("Gecko", null, 1, null, false));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void rejectsCountOutsideOneToHundred(int count) {
        assertThrows(InvalidIncidentDataException.class,
                () -> new Reptile("Gecko", AnimalCondition.INJURED, count, null, false));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    void acceptsCountAtTheLimits(int count) throws Exception {
        assertEquals(count, new Reptile("Gecko", AnimalCondition.INJURED, count, null, false).getCount());
    }

    @ParameterizedTest
    @CsvSource({"true,0,10", "false,0,20", "true,5,10", "true,5.1,15", "false,12,25"})
    void birdRiskFactor(boolean canFly, double height, int expected) throws Exception {
        assertEquals(expected, bird(canFly, height).calculateRiskFactor());
    }

    @ParameterizedTest
    @CsvSource({"false,10,10", "true,10,30", "false,15,10", "false,15.1,25", "true,40,45"})
    void mammalRiskFactor(boolean aggressive, double weight, int expected) throws Exception {
        assertEquals(expected, mammal(aggressive, weight).calculateRiskFactor());
    }

    @ParameterizedTest
    @CsvSource({"false,10", "true,30"})
    void reptileRiskFactor(boolean venomous, int expected) throws Exception {
        assertEquals(expected,
                new Reptile("Snake", AnimalCondition.INJURED, 1, null, venomous).calculateRiskFactor());
    }

    @Test
    void requiredSkillsDependOnTheAnimal() throws Exception {
        assertEquals(Collections.singletonList("Climbing"), bird(true, 6).getRequiredSkills());
        assertTrue(bird(true, 5).getRequiredSkills().isEmpty());
        assertEquals(Collections.singletonList("Animal Restraint"), mammal(true, 5).getRequiredSkills());
        assertTrue(mammal(false, 50).getRequiredSkills().isEmpty());
        assertEquals(Collections.singletonList("Venom Handling"),
                new Reptile("Cobra", AnimalCondition.INJURED, 1, null, true).getRequiredSkills());
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, Double.NaN})
    void rejectsNegativeOrNaNMeasurements(double value) {
        assertThrows(InvalidIncidentDataException.class, () -> bird(true, value));
        assertThrows(InvalidIncidentDataException.class, () -> mammal(true, value));
    }

    @Test
    void describesAttributes() throws Exception {
        assertEquals("Can fly: No, Rescue height: 3.0 m", bird(false, 3).describeAttributes());
        assertEquals("Aggressive: Yes, Weight: 20.0 kg", mammal(true, 20).describeAttributes());
    }

    @ParameterizedTest
    @CsvSource({"bird,Bird", "' MAMMAL ',Mammal", "Reptile,Reptile"})
    void factoryCreatesTheRightSubclassIgnoringCase(String type, String expected) throws Exception {
        Animal animal = AnimalFactory.create(type, "X", AnimalCondition.INJURED, 1, null, null);
        assertEquals(expected, animal.getAnimalType());
        assertEquals(expected, animal.getClass().getSimpleName());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "Fish", "Birds"})
    void factoryRejectsUnknownTypes(String type) {
        assertThrows(InvalidAnimalTypeException.class,
                () -> AnimalFactory.create(type, "X", AnimalCondition.INJURED, 1, null, null));
    }

    @Test
    void factoryAttributesSurviveARoundTrip() throws Exception {
        Bird original = bird(true, 7.5);
        Bird copy = (Bird) AnimalFactory.create("Bird", "Crow", AnimalCondition.INJURED, 1, null,
                original.getAttributesCsv());
        assertTrue(copy.canFly());
        assertEquals(7.5, copy.getRescueHeight());
    }

    @Test
    void factoryUsesDefaultsForMissingAttributes() throws Exception {
        Mammal mammal = (Mammal) AnimalFactory.create("Mammal", "Dog", AnimalCondition.INJURED, 1, null, "");
        assertFalse(mammal.isAggressive());
        assertEquals(0.0, mammal.getWeight());
    }

    @ParameterizedTest
    @ValueSource(strings = {"maybe;3", "true;tall"})
    void factoryRejectsMalformedAttributes(String attributes) {
        assertThrows(InvalidCsvDataException.class,
                () -> AnimalFactory.create("Bird", "Crow", AnimalCondition.INJURED, 1, null, attributes));
    }
}
