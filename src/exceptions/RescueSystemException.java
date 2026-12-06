package exceptions;

public class RescueSystemException extends Exception {
    private static final long serialVersionUID = 1L;

    public RescueSystemException(String message) {
        super(message);
    }

    public RescueSystemException(String message, Throwable cause) {
        super(message, cause);
    }
}
