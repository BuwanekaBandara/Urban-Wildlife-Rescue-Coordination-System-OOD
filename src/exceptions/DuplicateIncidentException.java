package exceptions;

public class DuplicateIncidentException extends RescueSystemException {

    public DuplicateIncidentException(String message) {
        super(message);
    }

    public DuplicateIncidentException(String message, Throwable cause) {
        super(message, cause);
    }
}
