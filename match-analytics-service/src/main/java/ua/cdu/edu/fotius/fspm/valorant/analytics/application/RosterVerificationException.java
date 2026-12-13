package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * The roster state could not be verified at all (service down, timeout, unexpected error).
 */
public class RosterVerificationException extends MatchRequestException {
    public RosterVerificationException(String rosterId, Throwable cause) {
        super("Could not verify roster status for roster " + rosterId + ": " + cause.getMessage(), cause);
    }
}
