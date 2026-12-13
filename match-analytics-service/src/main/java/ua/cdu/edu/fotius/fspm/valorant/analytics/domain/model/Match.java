package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import java.util.Objects;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Aggregate root of the analytics bounded context: one recorded match of one player.
 *
 * <p>Following the roster-service reference, the aggregate is a plain class with getters and a
 * validating constructor; it knows nothing about Micronaut, JDBI or HTTP. Persistence is a
 * separate concern behind {@code MatchRepository} (Hexagonal "port").</p>
 */
public class Match {

    private final MatchId id;
    private final RosterId rosterId;
    private final String mapName;
    private final MatchResult result;
    private final int roundMargin;
    private final PlayerPerformance player;

    public Match(MatchId id,
                 RosterId rosterId,
                 String mapName,
                 MatchResult result,
                 int roundMargin,
                 PlayerPerformance player) {
        this.id = Objects.requireNonNull(id, "MatchId cannot be null");
        this.rosterId = Objects.requireNonNull(rosterId, "RosterId cannot be null");
        this.result = Objects.requireNonNull(result, "MatchResult cannot be null");
        this.player = Objects.requireNonNull(player, "PlayerPerformance cannot be null");

        if (mapName == null || mapName.isBlank()) {
            throw new DomainException("INVALID_MAP_NAME", "Map name is required");
        }
        if (roundMargin < 0) {
            throw new DomainException("INVALID_ROUND_MARGIN", "Round margin cannot be negative");
        }
        this.mapName = mapName.trim();
        this.roundMargin = roundMargin;
    }

    /**
     * Named factory documenting intent: "record this match with these stats".
     */
    public static Match record(MatchId id,
                               RosterId rosterId,
                               String mapName,
                               boolean isWin,
                               int roundMargin,
                               PlayerPerformance player) {
        return new Match(id, rosterId, mapName, MatchResult.from(isWin), roundMargin, player);
    }

    public boolean isWin() {
        return result == MatchResult.WIN;
    }

    public MatchId getId() { return id; }
    public RosterId getRosterId() { return rosterId; }
    public String getMapName() { return mapName; }
    public MatchResult getResult() { return result; }
    public int getRoundMargin() { return roundMargin; }
    public PlayerPerformance getPlayer() { return player; }
}
