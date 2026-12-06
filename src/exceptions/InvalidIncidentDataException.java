package exceptions;

public class InvalidIncidentDataException extends RescueSystemException {
    private static final long serialVersionUID = 1L;

    public InvalidIncidentDataException(String message) {
        super(message);
    }

    public InvalidIncidentDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
