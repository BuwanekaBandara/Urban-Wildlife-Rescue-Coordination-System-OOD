package service;

import exceptions.InvalidPriorityException;
import exceptions.RescueSystemException;
import model.Animal;
import model.AnimalCondition;
import model.Mammal;
import model.PriorityLevel;
import model.RescueIncident;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import testsupport.TestData;

import static org.junit.jupiter.api.Assertions.*;

class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();

    private static RescueIncident incident(AnimalCondition condition, int count, boolean aggressive,
                                           String location, boolean danger) throws RescueSystemException {
        Animal animal = new Mammal("Dog", condition, count, null, aggressive, 10);
        return new RescueIncident("INC-1000", animal, location, danger, TestData.reporter());
    }

    @ParameterizedTest
    @CsvSource({"INJURED,30", "TRAPPED,25", "ABANDONED,20", "DISPLACED,15"})
    void conditionAddsItsWeight(AnimalCondition condition, int expected) throws Exception {
        assertEquals(expected, calculator.calculateScore(incident(condition, 1, false, "Forest", false)));
    }

    @ParameterizedTest
    @CsvSource({"1,15", "2,19", "9,33", "10,35", "100,35"})
    void countAddsPointsUpToTheMaximum(int count, int expected) throws Exception {
        assertEquals(expected,
                calculator.calculateScore(incident(AnimalCondition.DISPLACED, count, false, "Forest", false)));
    }

    @Test
    void dangerAddsFortyPoints() throws Exception {
        assertEquals(55, calculator.calculateScore(incident(AnimalCondition.DISPLACED, 1, false, "Forest", true)));
    }

    @ParameterizedTest
    @CsvSource({"Galle Road,20", "near the SCHOOLS,20", "School office,20", "Private house,15",
            "Old building,15", "Forest,0", "Broadway,0", "Parking lot,0", "12345,0"})
    void locationRiskUsesWholeWords(String location, int expected) {
        assertEquals(expected, calculator.getLocationRisk(location));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {""})
    void missingLocationHasNoRisk(String location) {
        assertEquals(0, calculator.getLocationRisk(location));
    }

    @Test
    void assessStoresScoreAndLevelOnTheIncident() throws Exception {
        RescueIncident worst = incident(AnimalCondition.INJURED, 10, true, "Main Road", true);
        assertEquals(PriorityLevel.CRITICAL, calculator.assess(worst));
        assertEquals(130, worst.getPriorityScore());
        assertEquals(PriorityLevel.CRITICAL, worst.getPriorityLevel());

        RescueIncident mild = incident(AnimalCondition.DISPLACED, 1, false, "Forest", false);
        assertEquals(PriorityLevel.LOW, calculator.assess(mild));
    }

    @Test
    void nullIncidentIsRejected() {
        assertThrows(InvalidPriorityException.class, () -> calculator.assess(null));
    }
}
