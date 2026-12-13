package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;

/**
 * Value Object: reference to a roster owned by roster-service. Analytics stores only the id,
 * never the roster aggregate itself (service boundaries stay intact).
 */
public record RosterId(String value) {
    public RosterId {
        if (value == null || value.isBlank()) {
            throw new DomainException("INVALID_ROSTER_ID", "RosterId cannot be null or blank");
        }
        value = value.trim();
    }
}
