package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import java.util.UUID;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Value Object: identity of a match. A record gives value equality for free and the compact
 * canonical constructor is the single place where the "never blank" invariant is enforced.
 */
public record MatchId(String value) {
    public MatchId {
        if (value == null || value.isBlank()) {
            throw new DomainException("INVALID_MATCH_ID", "MatchId cannot be null or blank");
        }
        value = value.trim();
    }

    public static MatchId generate() {
        return new MatchId(UUID.randomUUID().toString());
    }
}
