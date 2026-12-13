package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception;

/**
 * Base exception for every broken domain invariant (invalid value object, illegal match state).
 * It carries a stable machine-readable {@code code} so the REST layer can map it to an HTTP status
 * without the domain knowing anything about HTTP.
 */
public class DomainException extends RuntimeException {
    private final String code;

    public DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
