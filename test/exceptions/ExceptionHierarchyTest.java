package exceptions;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionHierarchyTest {
    @ParameterizedTest
    @ValueSource(classes = {
            RescueSystemException.class, DuplicateIncidentException.class, FileOperationException.class,
            IncidentNotFoundException.class, InvalidAnimalTypeException.class, InvalidCsvDataException.class,
            InvalidIncidentDataException.class, InvalidPriorityException.class,
            InvalidStatusTransitionException.class, InvalidTeamException.class, MissingEquipmentException.class,
            MissingLocationException.class, TeamUnavailableException.class})
    void keepsMessageAndCause(Class<? extends Exception> type) throws Exception {
        assertTrue(RescueSystemException.class.isAssignableFrom(type));
        assertFalse(RuntimeException.class.isAssignableFrom(type), "must be a checked exception");

        Exception simple = type.getConstructor(String.class).newInstance("problem");
        assertEquals("problem", simple.getMessage());
        assertNull(simple.getCause());

        IOException cause = new IOException("disk");
        Exception wrapped = type.getConstructor(String.class, Throwable.class).newInstance("problem", cause);
        assertEquals("problem", wrapped.getMessage());
        assertSame(cause, wrapped.getCause());
    }
}
