package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import java.util.Objects;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Value Object: one player's statistics inside a match, including the rating results
 * ({@code deltaRR}, {@code tierStatus}) produced by rank-calculator-service.
 *
 * <p>All invariants are checked in the compact canonical constructor, so an instance of this
 * record is always valid — the aggregate never has to re-validate it.</p>
 */
public record PlayerPerformance(
    PlayerId playerId,
    int kills,
    int deaths,
    int assists,
    int combatScore,
    int deltaRR,
    String tierStatus
) {
    public PlayerPerformance {
        Objects.requireNonNull(playerId, "PlayerId cannot be null");
        if (kills < 0) {
            throw new DomainException("INVALID_KILLS", "Kills cannot be negative");
        }
        if (deaths < 0) {
            throw new DomainException("INVALID_DEATHS", "Deaths cannot be negative");
        }
        if (assists < 0) {
            throw new DomainException("INVALID_ASSISTS", "Assists cannot be negative");
        }
        if (combatScore < 0) {
            throw new DomainException("INVALID_COMBAT_SCORE", "Combat score cannot be negative");
        }
        if (tierStatus == null || tierStatus.isBlank()) {
            throw new DomainException("INVALID_TIER_STATUS", "Tier status is required");
        }
        tierStatus = tierStatus.trim();
    }
}
