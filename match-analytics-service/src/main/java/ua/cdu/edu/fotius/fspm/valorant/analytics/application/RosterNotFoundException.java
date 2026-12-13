package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * roster-service answered 404 for the given roster id.
 */
public class RosterNotFoundException extends MatchRequestException {
    public RosterNotFoundException(String rosterId) {
        super("Roster not found for roster " + rosterId);
    }
}
