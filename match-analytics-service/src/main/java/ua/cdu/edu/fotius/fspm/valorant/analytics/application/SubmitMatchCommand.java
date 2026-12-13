package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

/**
 * Input command of the "submit match" use case. It is a transport-neutral record:
 * the REST controller maps its DTO into this command, so the application layer
 * never depends on HTTP payloads.
 */
public record SubmitMatchCommand(
    String rosterId,
    String playerId,
    String mapName,
    boolean isWin,
    int roundMargin,
    int kills,
    int deaths,
    int assists,
    int combatScore,
    boolean isAfk
) {
}
