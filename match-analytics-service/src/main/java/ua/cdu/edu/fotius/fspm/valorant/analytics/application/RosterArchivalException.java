package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Archiving the roster failed (any response except 409), so the match was not persisted.
 */
public class RosterArchivalException extends MatchRequestException {
    public RosterArchivalException(String rosterId, Throwable cause) {
        super("Failed to archive roster " + rosterId + ": " + cause.getMessage(), cause);
    }
}
