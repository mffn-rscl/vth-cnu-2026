package ua.cdu.edu.fotius.fspm.valorant.analytics.application;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RankCalculatorClient;
import ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.client.RosterServiceClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the use-case orchestrator. Clients and repository are Mockito mocks,
 * so the test is pure Java: no Micronaut context and no database.
 */
@DisplayName("MatchApplicationService: submit match orchestration & compensation")
class MatchApplicationServiceTest {

    private static final String TOKEN = "Bearer jwt-token-for-ProGamer#EUW";
    private static final String ROSTER_ID = "r-101";
    private static final String PLAYER_ID = "p-001";

    private MatchRepository matchRepository;
    private RosterServiceClient rosterClient;
    private RankCalculatorClient rankClient;
    private MatchApplicationService service;

    @BeforeEach
    void setUp() {
        matchRepository = Mockito.mock(MatchRepository.class);
        rosterClient = Mockito.mock(RosterServiceClient.class);
        rankClient = Mockito.mock(RankCalculatorClient.class);
        service = new MatchApplicationService(matchRepository, rosterClient, rankClient);
    }

    private static SubmitMatchCommand command() {
        return new SubmitMatchCommand(ROSTER_ID, PLAYER_ID, "Ascent", true, 5, 22, 12, 5, 310, false);
    }

    private void rosterWithStatus(String status) {
        when(rosterClient.getRoster(anyString(), anyString()))
            .thenReturn(new RosterServiceClient.RosterResponse(ROSTER_ID, PLAYER_ID, "Ascent", status, null, null));
    }

    private void rating(int deltaRR, String tierStatus) {
        when(rankClient.calculateRating(any()))
            .thenReturn(new RankCalculatorClient.RankCalculationResponse(deltaRR, tierStatus));
    }

    @Test
    @DisplayName("GIVEN LOCKED roster WHEN match submitted THEN archive, persist and return aggregate")
    void shouldSubmitMatchSuccessfully() {
        rosterWithStatus("LOCKED");
        rating(25, "PROMOTED");

        Match match = service.submitMatch(command(), TOKEN);

        assertNotNull(match.getId());
        assertEquals(ROSTER_ID, match.getRosterId().value());
        assertEquals("Ascent", match.getMapName());
        assertEquals(MatchResult.WIN, match.getResult());
        assertEquals(PLAYER_ID, match.getPlayer().playerId().value());
        assertEquals(25, match.getPlayer().deltaRR());
        assertEquals("PROMOTED", match.getPlayer().tierStatus());

        verify(rosterClient).archiveRoster(ROSTER_ID, TOKEN);
        verify(matchRepository).save(match);
        verify(rosterClient, never()).unarchiveRoster(anyString(), anyString());
    }

    @Test
    @DisplayName("GIVEN ARCHIVED roster WHEN match submitted THEN 409-style exception, nothing archived")
    void shouldRejectArchivedRoster() {
        rosterWithStatus("ARCHIVED");

        RosterAlreadyArchivedException ex = assertThrows(RosterAlreadyArchivedException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Match already submitted for roster " + ROSTER_ID, ex.getMessage());
        verify(rosterClient, never()).archiveRoster(anyString(), anyString());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN DRAFT roster WHEN match submitted THEN not-locked exception with current status")
    void shouldRejectRosterThatIsNotLocked() {
        rosterWithStatus("DRAFT");

        RosterNotLockedException ex = assertThrows(RosterNotLockedException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Roster must be LOCKED before match submission (current status: DRAFT)", ex.getMessage());
        verify(rosterClient, never()).archiveRoster(anyString(), anyString());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN roster-service returns 404 WHEN match submitted THEN roster-not-found exception")
    void shouldMapRoster404ToNotFoundException() {
        when(rosterClient.getRoster(anyString(), anyString()))
            .thenThrow(new HttpClientResponseException("Not Found", HttpResponse.notFound()));

        RosterNotFoundException ex = assertThrows(RosterNotFoundException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Roster not found for roster " + ROSTER_ID, ex.getMessage());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN unexpected roster-service failure WHEN match submitted THEN verification exception")
    void shouldMapUnexpectedRosterFailure() {
        when(rosterClient.getRoster(anyString(), anyString()))
            .thenThrow(new RuntimeException("Roster service unavailable"));

        RosterVerificationException ex = assertThrows(RosterVerificationException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Could not verify roster status for roster " + ROSTER_ID
            + ": Roster service unavailable", ex.getMessage());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN archive returns 409 WHEN match submitted THEN already-submitted exception")
    void shouldMapArchiveConflictToAlreadyArchived() {
        rosterWithStatus("LOCKED");
        rating(25, "PROMOTED");
        doThrow(new HttpClientResponseException("Already archived", HttpResponse.status(HttpStatus.CONFLICT)))
            .when(rosterClient).archiveRoster(anyString(), anyString());

        RosterAlreadyArchivedException ex = assertThrows(RosterAlreadyArchivedException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Match already submitted for roster " + ROSTER_ID, ex.getMessage());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN archive fails (non-409) WHEN match submitted THEN archival exception")
    void shouldMapArchiveFailure() {
        rosterWithStatus("LOCKED");
        rating(25, "PROMOTED");
        doThrow(new HttpClientResponseException("Server error", HttpResponse.serverError()))
            .when(rosterClient).archiveRoster(anyString(), anyString());

        RosterArchivalException ex = assertThrows(RosterArchivalException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Failed to archive roster " + ROSTER_ID + ": Server error", ex.getMessage());
        verify(matchRepository, never()).save(any());
    }

    @Test
    @DisplayName("GIVEN repository fails WHEN persisting THEN unarchive compensation is called and error rethrown")
    void shouldCompensateWhenPersistenceFails() {
        rosterWithStatus("LOCKED");
        rating(25, "PROMOTED");
        doThrow(new MatchPersistenceException(new RuntimeException("db is down")))
            .when(matchRepository).save(any());

        MatchPersistenceException ex = assertThrows(MatchPersistenceException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Failed to persist match: db is down", ex.getMessage());
        verify(rosterClient).archiveRoster(ROSTER_ID, TOKEN);
        verify(rosterClient).unarchiveRoster(ROSTER_ID, TOKEN);
    }

    @Test
    @DisplayName("GIVEN compensation also fails WHEN persisting THEN original error is still rethrown")
    void shouldIgnoreCompensationFailure() {
        rosterWithStatus("LOCKED");
        rating(25, "PROMOTED");
        doThrow(new MatchPersistenceException(new RuntimeException("db is down")))
            .when(matchRepository).save(any());
        doThrow(new RuntimeException("roster service down"))
            .when(rosterClient).unarchiveRoster(anyString(), anyString());

        MatchPersistenceException ex = assertThrows(MatchPersistenceException.class,
            () -> service.submitMatch(command(), TOKEN));

        assertEquals("Failed to persist match: db is down", ex.getMessage());
        verify(rosterClient).unarchiveRoster(ROSTER_ID, TOKEN);
    }

    @Test
    @DisplayName("GIVEN repository returns history WHEN queried THEN items are returned unchanged")
    void shouldReturnMatchHistory() {
        List<MatchHistoryItem> history = List.of(
            new MatchHistoryItem(new MatchId("m-1"), "Ascent", MatchResult.WIN, 20, "MAINTAINED")
        );
        when(matchRepository.findHistoryByPlayerId(any()))
            .thenReturn(history);

        List<MatchHistoryItem> result = service.getMatchHistory(new PlayerId(PLAYER_ID));

        assertEquals(history, result);
        verify(matchRepository).findHistoryByPlayerId(new PlayerId(PLAYER_ID));
    }
}
