package ua.cdu.edu.fotius.fspm.valorant.analytics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.exception.DomainException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerPerformance;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.RosterId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pure domain unit tests: no Micronaut context, no database, no mocks.
 */
@DisplayName("Pure Domain Unit Tests: match Value Objects & Match aggregate")
class MatchAggregateTest {

    private static PlayerPerformance performance(int kills) {
        return new PlayerPerformance(new PlayerId("p-001"), kills, 10, 4, 250, 20, "MAINTAINED");
    }

    @Test
    @DisplayName("GIVEN valid data WHEN Match is recorded THEN aggregate keeps all values and WIN result")
    void shouldCreateMatchWithWinResult() {
        Match match = Match.record(
            new MatchId("m-1"),
            new RosterId("r-1"),
            "Ascent",
            true,
            5,
            performance(22)
        );

        assertEquals(new MatchId("m-1"), match.getId());
        assertEquals(new RosterId("r-1"), match.getRosterId());
        assertEquals("Ascent", match.getMapName());
        assertEquals(MatchResult.WIN, match.getResult());
        assertTrue(match.isWin());
        assertEquals(5, match.getRoundMargin());
        assertEquals("p-001", match.getPlayer().playerId().value());
        assertEquals(22, match.getPlayer().kills());
        assertEquals(20, match.getPlayer().deltaRR());
        assertEquals("MAINTAINED", match.getPlayer().tierStatus());
    }

    @Test
    @DisplayName("GIVEN isWin=false WHEN Match is recorded THEN result is LOSS")
    void shouldCreateLossResult() {
        Match match = Match.record(
            new MatchId("m-2"),
            new RosterId("r-1"),
            "Bind",
            false,
            3,
            performance(11)
        );

        assertEquals(MatchResult.LOSS, match.getResult());
        assertFalse(match.isWin());
    }

    @Test
    @DisplayName("GIVEN MatchResult.from WHEN boolean is passed THEN maps to WIN/LOSS")
    void shouldMapBooleanToMatchResult() {
        assertEquals(MatchResult.WIN, MatchResult.from(true));
        assertEquals(MatchResult.LOSS, MatchResult.from(false));
    }

    @Test
    @DisplayName("GIVEN blank MatchId WHEN created THEN throws INVALID_MATCH_ID")
    void shouldRejectBlankMatchId() {
        DomainException ex = assertThrows(DomainException.class, () -> new MatchId("   "));
        assertEquals("INVALID_MATCH_ID", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN blank RosterId WHEN created THEN throws INVALID_ROSTER_ID")
    void shouldRejectBlankRosterId() {
        DomainException ex = assertThrows(DomainException.class, () -> new RosterId(null));
        assertEquals("INVALID_ROSTER_ID", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN blank PlayerId WHEN created THEN throws INVALID_PLAYER_ID")
    void shouldRejectBlankPlayerId() {
        DomainException ex = assertThrows(DomainException.class, () -> new PlayerId(""));
        assertEquals("INVALID_PLAYER_ID", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN blank map name WHEN Match is created THEN throws INVALID_MAP_NAME")
    void shouldRejectBlankMapName() {
        DomainException ex = assertThrows(DomainException.class, () -> new Match(
            new MatchId("m-1"), new RosterId("r-1"), "  ", MatchResult.WIN, 5, performance(10)));
        assertEquals("INVALID_MAP_NAME", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN negative round margin WHEN Match is created THEN throws INVALID_ROUND_MARGIN")
    void shouldRejectNegativeRoundMargin() {
        DomainException ex = assertThrows(DomainException.class, () -> new Match(
            new MatchId("m-1"), new RosterId("r-1"), "Ascent", MatchResult.WIN, -1, performance(10)));
        assertEquals("INVALID_ROUND_MARGIN", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN negative kills WHEN PlayerPerformance is created THEN throws INVALID_KILLS")
    void shouldRejectNegativeKills() {
        DomainException ex = assertThrows(DomainException.class, () -> performance(-1));
        assertEquals("INVALID_KILLS", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN blank tier status WHEN PlayerPerformance is created THEN throws INVALID_TIER_STATUS")
    void shouldRejectBlankTierStatus() {
        DomainException ex = assertThrows(DomainException.class, () -> new PlayerPerformance(
            new PlayerId("p-001"), 10, 5, 3, 200, 15, " "));
        assertEquals("INVALID_TIER_STATUS", ex.getCode());
    }

    @Test
    @DisplayName("GIVEN valid history row WHEN MatchHistoryItem is created THEN values are trimmed")
    void shouldCreateHistoryItem() {
        MatchHistoryItem item = new MatchHistoryItem(
            new MatchId("m-1"), " Ascent ", MatchResult.WIN, -12, " DEMOTED ");

        assertEquals("Ascent", item.mapName());
        assertEquals("DEMOTED", item.tierStatus());
        assertEquals(-12, item.deltaRR());
        assertEquals(MatchResult.WIN, item.result());
    }

    @Test
    @DisplayName("GIVEN blank map name WHEN MatchHistoryItem is created THEN throws INVALID_MAP_NAME")
    void shouldRejectHistoryItemWithoutMap() {
        DomainException ex = assertThrows(DomainException.class, () -> new MatchHistoryItem(
            new MatchId("m-1"), "", MatchResult.WIN, 10, "MAINTAINED"));
        assertEquals("INVALID_MAP_NAME", ex.getCode());
    }
}
