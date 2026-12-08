package service;

import exceptions.FileOperationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ActivityLog {
    public static final String LOG_FILE_NAME = "activity_log.txt";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String SYSTEM_USER = "System";

    private final Path logFile;
    private String currentUser = SYSTEM_USER;
    private String problem;
    private boolean problemShown;

    public ActivityLog(Path dataDirectory) {
        this.logFile = dataDirectory.resolve(LOG_FILE_NAME);
    }

    public Path getLogFile() {
        return logFile;
    }

    public synchronized void setCurrentUser(String user) {
        this.currentUser = (user == null || user.trim().isEmpty()) ? SYSTEM_USER : user.trim();
    }

    public synchronized String getCurrentUser() {
        return currentUser;
    }

    public synchronized void record(String action) {
        String line = LocalDateTime.now().format(TIME) + " | " + currentUser + " | "
                + action.replace('\n', ' ').replace('\r', ' ') + System.lineSeparator();
        try {
            Path folder = logFile.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.write(logFile, line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            if (!problemShown) {
                problem = "The activity log could not be written (" + logFile + "): " + e.getMessage();
            }
        }
    }

    public synchronized String takeProblem() {
        String message = problem;
        if (message != null) {
            problem = null;
            problemShown = true;
        }
        return message;
    }

    public synchronized List<String> readLastEntries(int count) throws FileOperationException {
        if (!Files.exists(logFile)) {
            return Collections.emptyList();
        }
        try {
            List<String> lines = new ArrayList<>();
            for (String line : Files.readAllLines(logFile, StandardCharsets.UTF_8)) {
                if (!line.trim().isEmpty()) {
                    lines.add(line);
                }
            }
            int from = Math.max(0, lines.size() - count);
            return new ArrayList<>(lines.subList(from, lines.size()));
        } catch (IOException e) {
            throw new FileOperationException("Could not read " + logFile + ": " + e.getMessage(), e);
        }
    }
}
