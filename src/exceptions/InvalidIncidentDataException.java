package exceptions;

public class InvalidIncidentDataException extends RescueSystemException {

    public InvalidIncidentDataException(String message) {
        super(message);
    }

    public InvalidIncidentDataException(String message, Throwable cause) {
        super(message, cause);
    }
}
