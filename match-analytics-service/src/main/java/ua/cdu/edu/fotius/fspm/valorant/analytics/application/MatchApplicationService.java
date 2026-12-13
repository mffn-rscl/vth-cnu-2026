package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.micronaut.http.client.exceptions.HttpClientResponseException;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerPerformance;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RosterId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

/**
 * Use-case orchestrator for the analytics context.
 *
 * <p>It owns the whole "submit match" flow (verify roster state → calculate rating → archive roster
 * → persist match → compensate on failure) and is free of HTTP types: the controller only maps
 * requests/responses and errors. Following the lab requirements, the two HTTP clients are injected
 * directly (no extra port interfaces — YAGNI).</p>
 */
@Singleton
public class MatchApplicationService {

    private static final Logger log = LoggerFactory.getLogger(MatchApplicationService.class);

    private final MatchRepository matchRepository;
    private final RosterServiceClient rosterClient;
    private final RankCalculatorClient rankClient;

    @Inject
    public MatchApplicationService(MatchRepository matchRepository,
                                   RosterServiceClient rosterClient,
                                   RankCalculatorClient rankClient) {
        this.matchRepository = matchRepository;
        this.rosterClient = rosterClient;
        this.rankClient = rankClient;
    }

    /**
     * Records one match for one player.
     *
     * @param command transport-neutral match data submitted by the client
     * @param token   Bearer token forwarded to roster-service
     * @return the persisted {@link Match} aggregate
     */
    public Match submitMatch(SubmitMatchCommand command, String token) {
        RosterId rosterId = new RosterId(command.rosterId());
        PlayerId playerId = new PlayerId(command.playerId());

        // 1. Fail fast if the roster cannot accept a match.
        verifyRosterIsLocked(rosterId, token);

        // 2. Ask rank-calculator-service for the rating (errors are intentionally not remapped —
        //    the current public behaviour is preserved).
        MatchId matchId = MatchId.generate();
        var rankResponse = rankClient.calculateRating(new RankCalculatorClient.RankCalculationRequest(
            command.isWin(), command.roundMargin(), command.kills(), command.deaths(),
            command.assists(), command.combatScore(), command.isAfk()
        ));
        log.info("submitMatch - rank calc: deltaRR={}, tierStatus={}",
            rankResponse.deltaRR(), rankResponse.tierStatus());

        // 3. Build the aggregate: value objects validate the input here, before anything is archived.
        PlayerPerformance performance = new PlayerPerformance(
            playerId,
            command.kills(),
            command.deaths(),
            command.assists(),
            command.combatScore(),
            rankResponse.deltaRR(),
            rankResponse.tierStatus()
        );
        Match match = Match.record(
            matchId,
            rosterId,
            command.mapName(),
            command.isWin(),
            command.roundMargin(),
            performance
        );

        // 4. Archive the roster BEFORE the DB write, so a failed archive never leaves a match behind.
        archiveRoster(rosterId, token);

        // 5. Persist. On failure compensate by unarchiving, because no match was stored.
        try {
            matchRepository.save(match);
        } catch (MatchPersistenceException e) {
            compensateUnarchive(rosterId, token);
            throw e;
        }

        log.info("submitMatch - match recorded: matchId={}", match.getId().value());
        return match;
    }

    public List<MatchHistoryItem> getMatchHistory(PlayerId playerId) {
        List<MatchHistoryItem> history = matchRepository.findHistoryByPlayerId(playerId);
        log.info("getMatchHistory - player={}, {} matches found", playerId.value(), history.size());
        return history;
    }

    private void verifyRosterIsLocked(RosterId rosterId, String token) {
        try {
            var roster = rosterClient.getRoster(rosterId.value(), token);

            if ("ARCHIVED".equals(roster.status())) {
                log.warn("submitMatch - roster {} is ARCHIVED (already submitted), rejecting", rosterId.value());
                throw new RosterAlreadyArchivedException(rosterId.value());
            }
            if (!"LOCKED".equals(roster.status())) {
                log.warn("submitMatch - roster {} is {} (not LOCKED), rejecting", rosterId.value(), roster.status());
                throw new RosterNotLockedException(roster.status());
            }
        } catch (RosterAlreadyArchivedException | RosterNotLockedException e) {
            throw e;
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 404) {
                log.warn("submitMatch - roster {} not found", rosterId.value());
                throw new RosterNotFoundException(rosterId.value());
            }
            log.warn("submitMatch - failed to verify roster {}: {}", rosterId.value(), e.getMessage());
            throw new RosterVerificationException(rosterId.value(), e);
        } catch (Exception e) {
            log.warn("submitMatch - failed to verify roster {}: {}", rosterId.value(), e.getMessage());
            throw new RosterVerificationException(rosterId.value(), e);
        }
    }

    private void archiveRoster(RosterId rosterId, String token) {
        try {
            rosterClient.archiveRoster(rosterId.value(), token);
            log.info("submitMatch - roster {} archived", rosterId.value());
        } catch (HttpClientResponseException e) {
            if (e.getStatus().getCode() == 409) {
                log.warn("submitMatch - roster {} already archived (409), client inconsistent", rosterId.value());
                throw new RosterAlreadyArchivedException(rosterId.value());
            }
            log.warn("submitMatch - failed to archive roster {}: {}", rosterId.value(), e.getMessage());
            throw new RosterArchivalException(rosterId.value(), e);
        } catch (Exception e) {
            log.warn("submitMatch - failed to archive roster {}: {}", rosterId.value(), e.getMessage());
            throw new RosterArchivalException(rosterId.value(), e);
        }
    }

    /**
     * Best-effort compensation: if unarchive also fails we only log it — the original
     * persistence error is what the caller must see.
     */
    private void compensateUnarchive(RosterId rosterId, String token) {
        try {
            rosterClient.unarchiveRoster(rosterId.value(), token);
            log.info("submitMatch - compensated: roster {} unarchived", rosterId.value());
        } catch (Exception ignored) {
            log.warn("submitMatch - compensation failed for roster {}: {}", rosterId.value(), ignored.getMessage());
        }
    }
}
