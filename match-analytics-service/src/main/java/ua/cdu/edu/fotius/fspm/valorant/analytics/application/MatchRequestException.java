package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Base class for application errors caused by the submitted data or the roster state.
 * The REST layer maps this family to HTTP 400, but the class itself knows nothing about HTTP.
 */
public class MatchRequestException extends RuntimeException {

    public MatchRequestException(String message) {
        super(message);
    }

    public MatchRequestException(String message, Throwable cause) {
        super(message, cause);
    }
}
