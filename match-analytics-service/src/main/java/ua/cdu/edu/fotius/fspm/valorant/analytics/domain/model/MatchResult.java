package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

/**
 * Enum instead of a raw boolean/string: the domain can only ever be WIN or LOSS,
 * which makes illegal states unrepresentable.
 */
public enum MatchResult {
    WIN,
    LOSS;

    public static MatchResult from(boolean isWin) {
        return isWin ? WIN : LOSS;
    }
}
