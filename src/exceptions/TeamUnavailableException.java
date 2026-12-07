package exceptions;

public class TeamUnavailableException extends RescueSystemException {

    public TeamUnavailableException(String message) {
        super(message);
    }

    public TeamUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
