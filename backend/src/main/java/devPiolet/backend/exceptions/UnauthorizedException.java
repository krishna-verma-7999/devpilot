package devPiolet.backend.exceptions;

/** Thrown when the caller is not logged in or not allowed. Mapped to HTTP 401. */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
