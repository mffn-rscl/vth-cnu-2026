package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Application-level failure raised when the match could not be written to the database.
 * HTTP-agnostic on purpose: the REST layer decides that it maps to 500.
 */
public class MatchPersistenceException extends RuntimeException {
    public MatchPersistenceException(Throwable cause) {
        super("Failed to persist match: " + cause.getMessage(), cause);
    }
}
