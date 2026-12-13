package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * The roster is already ARCHIVED: a match was recorded for it before.
 * Maps to HTTP 409 Conflict.
 */
public class RosterAlreadyArchivedException extends RuntimeException {
    public RosterAlreadyArchivedException(String rosterId) {
        super("Match already submitted for roster " + rosterId);
    }
}
