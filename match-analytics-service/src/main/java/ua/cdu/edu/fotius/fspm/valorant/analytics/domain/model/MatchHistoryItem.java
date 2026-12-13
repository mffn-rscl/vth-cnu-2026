package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import java.util.Objects;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Read model for the match history endpoint. It is intentionally not the {@link Match} aggregate:
 * history only needs a projection of the persisted rows, so it stays a lightweight immutable record.
 */
public record MatchHistoryItem(
    MatchId matchId,
    String mapName,
    MatchResult result,
    int deltaRR,
    String tierStatus
) {
    public MatchHistoryItem {
        Objects.requireNonNull(matchId, "MatchId cannot be null");
        Objects.requireNonNull(result, "MatchResult cannot be null");
        if (mapName == null || mapName.isBlank()) {
            throw new DomainException("INVALID_MAP_NAME", "Map name is required");
        }
        if (tierStatus == null || tierStatus.isBlank()) {
            throw new DomainException("INVALID_TIER_STATUS", "Tier status is required");
        }
        mapName = mapName.trim();
        tierStatus = tierStatus.trim();
    }
}
