package model;

import exceptions.InvalidIncidentDataException;
import exceptions.InvalidTeamException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class ReporterAndEquipmentTest {
    @Test
    void reporterTrimsDetails() throws Exception {
        assertEquals("Nimal (077)", new Reporter(" Nimal ", " 077 ").toString());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void reporterNameIsOptionalButContactIsNot(String blank) throws Exception {
        assertEquals("Anonymous", new Reporter(blank, "077").getName());
        assertThrows(InvalidIncidentDataException.class, () -> new Reporter("Nimal", blank));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void equipmentNeedsIdAndName(String blank) {
        assertThrows(InvalidTeamException.class, () -> new Equipment(blank, "Net", true));
        assertThrows(InvalidTeamException.class, () -> new Equipment("EQ-1", blank, true));
    }

    @Test
    void equipmentMatchesByNameOnlyWhileOperational() throws Exception {
        Equipment net = new Equipment("EQ-1", "Bird Net", true);
        assertTrue(net.matches(" bird net "));
        assertFalse(net.matches("net"));
        assertFalse(net.matches(null));
        net.setOperational(false);
        assertFalse(net.matches("Bird Net"));
        assertEquals("Bird Net (out of service)", net.toString());
    }
}
