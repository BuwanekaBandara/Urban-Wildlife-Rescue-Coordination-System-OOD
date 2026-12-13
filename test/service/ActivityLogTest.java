package service;

import exceptions.FileOperationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ActivityLogTest {
    @TempDir
    Path folder;
    private ActivityLog log;

    @BeforeEach
    void setUp() {
        log = new ActivityLog(folder.resolve("data"));
    }

    @Test
    void emptyWhenNothingWasLogged() throws Exception {
        assertTrue(log.readLastEntries(5).isEmpty());
    }

    @Test
    void recordsTimeUserAndAction() throws Exception {
        log.record("started");
        log.setCurrentUser(" Kamal ");
        log.record("saved\nfile");
        log.setCurrentUser(" ");
        assertEquals("System", log.getCurrentUser());
        List<String> lines = log.readLastEntries(10);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).matches("\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d \\| System \\| started"));
        assertTrue(lines.get(1).endsWith("| Kamal | saved file"));
    }

    @Test
    void returnsOnlyTheLastEntries() throws Exception {
        for (int i = 1; i <= 5; i++) {
            log.record("entry " + i);
        }
        List<String> last = log.readLastEntries(2);
        assertEquals(2, last.size());
        assertTrue(last.get(0).endsWith("entry 4"));
        assertTrue(last.get(1).endsWith("entry 5"));
    }

    @Test
    void writeProblemIsReportedOnceInsteadOfThrown() throws Exception {
        Path blocked = Files.createFile(folder.resolve("not-a-folder"));
        ActivityLog broken = new ActivityLog(blocked);
        assertNull(broken.takeProblem());
        broken.record("x");
        assertNotNull(broken.takeProblem());
        broken.record("y");
        assertNull(broken.takeProblem());
    }

    @Test
    void readFailureBecomesFileOperationException() throws Exception {
        Files.createDirectories(log.getLogFile());
        assertThrows(FileOperationException.class, () -> log.readLastEntries(1));
    }
}
