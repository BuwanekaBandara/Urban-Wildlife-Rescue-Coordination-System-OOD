package exceptions;

public class InvalidTeamException extends RescueSystemException {

    public InvalidTeamException(String message) {
        super(message);
    }

    public InvalidTeamException(String message, Throwable cause) {
        super(message, cause);
    }
}
