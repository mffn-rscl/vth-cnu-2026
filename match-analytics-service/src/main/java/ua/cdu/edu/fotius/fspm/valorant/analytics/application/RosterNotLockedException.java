package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * The roster exists but is not LOCKED, so a match cannot be submitted yet.
 */
public class RosterNotLockedException extends MatchRequestException {
    public RosterNotLockedException(String currentStatus) {
        super("Roster must be LOCKED before match submission (current status: " + currentStatus + ")");
    }
}
