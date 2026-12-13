package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.rest;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Error;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Inject;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchApplicationService;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchPersistenceException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchRequestException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.RosterAlreadyArchivedException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.application.SubmitMatchCommand;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;

/**
 * HTTP adapter. It only: (1) validates the Bearer header, (2) maps DTO ↔ command/result,
 * (3) maps exceptions to HTTP statuses. All orchestration and SQL live in the application
 * and infrastructure layers respectively.
 */
@Controller("/api/v1/matches")
public class MatchController {

    private static final Logger log = LoggerFactory.getLogger(MatchController.class);

    private final MatchApplicationService matchService;

    @Inject
    public MatchController(MatchApplicationService matchService) {
        this.matchService = matchService;
    }

    @Serdeable public record MatchSubmissionRequest(String rosterId, String playerId, String mapName, boolean isWin, int roundMargin, int kills, int deaths, int assists, int combatScore, boolean isAfk) {}
    @Serdeable public record MatchSubmissionResponse(String matchId, int deltaRR, String tierStatus) {}
    @Serdeable public record MatchHistoryItemDto(String matchId, String mapName, String result, int deltaRR, String tierStatus) {}
    @Serdeable public record ErrorDto(String code, String message) {}

    @ExecuteOn(TaskExecutors.BLOCKING)
    @Post("/submit")
    public MatchSubmissionResponse submitMatch(@Body MatchSubmissionRequest request,
                                               @Header("Authorization") Optional<String> authHeader) {
        log.info("POST /matches/submit - rosterId={}, playerId={}, map={}, isWin={}, kills={}, deaths={}, assists={}, combatScore={}",
            request.rosterId(), request.playerId(), request.mapName(), request.isWin(),
            request.kills(), request.deaths(), request.assists(), request.combatScore());

        String token = requireBearerToken(authHeader);

        SubmitMatchCommand command = new SubmitMatchCommand(
            request.rosterId(), request.playerId(), request.mapName(), request.isWin(),
            request.roundMargin(), request.kills(), request.deaths(), request.assists(),
            request.combatScore(), request.isAfk()
        );

        Match match = matchService.submitMatch(command, token);

        return new MatchSubmissionResponse(
            match.getId().value(),
            match.getPlayer().deltaRR(),
            match.getPlayer().tierStatus()
        );
    }

    @Get("/history/{playerId}")
    public HttpResponse<List<MatchHistoryItemDto>> getMatchHistory(String playerId) {
        log.info("GET /matches/history/{}", playerId);
        List<MatchHistoryItemDto> history = matchService.getMatchHistory(new PlayerId(playerId)).stream()
            .map(item -> new MatchHistoryItemDto(
                item.matchId().value(),
                item.mapName(),
                item.result().name(),
                item.deltaRR(),
                item.tierStatus()
            ))
            .toList();
        log.info("GET /matches/history/{} - {} matches found", playerId, history.size());
        return HttpResponse.ok(history);
    }

    /**
     * Header must be present and carry a {@code Bearer } token — unchanged public behaviour.
     */
    private String requireBearerToken(Optional<String> authHeader) {
        return authHeader
            .filter(h -> !h.isBlank() && h.startsWith("Bearer "))
            .orElseThrow(() -> {
                log.warn("POST /matches/submit - missing or invalid Authorization header, rejecting");
                return new HttpStatusException(HttpStatus.UNAUTHORIZED, "Missing or invalid Bearer token");
            });
    }

    @Error(exception = RosterAlreadyArchivedException.class)
    public HttpResponse<ErrorDto> handleAlreadyArchived(RosterAlreadyArchivedException ex) {
        log.warn("Match submission conflict: {}", ex.getMessage());
        return HttpResponse.status(HttpStatus.CONFLICT)
            .body(new ErrorDto("ROSTER_ALREADY_ARCHIVED", ex.getMessage()));
    }

    @Error(exception = MatchRequestException.class)
    public HttpResponse<ErrorDto> handleRequestError(MatchRequestException ex) {
        log.warn("Match submission rejected: {}", ex.getMessage());
        return HttpResponse.badRequest(new ErrorDto("MATCH_REQUEST_REJECTED", ex.getMessage()));
    }

    @Error(exception = DomainException.class)
    public HttpResponse<ErrorDto> handleDomainError(DomainException ex) {
        log.warn("Match domain validation failed: {} - {}", ex.getCode(), ex.getMessage());
        return HttpResponse.badRequest(new ErrorDto(ex.getCode(), ex.getMessage()));
    }

    @Error(exception = MatchPersistenceException.class)
    public HttpResponse<ErrorDto> handlePersistenceError(MatchPersistenceException ex) {
        log.error("Match persistence failed: {}", ex.getMessage());
        return HttpResponse.serverError(new ErrorDto("MATCH_PERSISTENCE_FAILED", ex.getMessage()));
    }
}
