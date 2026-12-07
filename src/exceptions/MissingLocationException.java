package exceptions;

public class MissingLocationException extends RescueSystemException {

    public MissingLocationException(String message) {
        super(message);
    }

    public MissingLocationException(String message, Throwable cause) {
        super(message, cause);
    }
}
