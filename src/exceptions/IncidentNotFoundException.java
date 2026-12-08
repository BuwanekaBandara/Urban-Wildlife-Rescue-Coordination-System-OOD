package exceptions;

public class IncidentNotFoundException extends RescueSystemException {

    public IncidentNotFoundException(String message) {
        super(message);
    }

    public IncidentNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
