package ua.cdu.edu.fotius.fspm.valorant.analytics.infrastructure.persistence;

import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jdbi.v3.core.Jdbi;

import ua.cdu.edu.fotius.fspm.valorant.analytics.application.MatchPersistenceException;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchResult;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerPerformance;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository.MatchRepository;

/**
 * Adapter (Hexagonal Architecture) that implements the {@link MatchRepository} port with JDBI 3.
 * All SQL lives here — the domain and the REST layer never see a query.
 */
@Singleton
public class JdbiMatchRepository implements MatchRepository {

    private static final String INSERT_MATCH =
        "INSERT INTO matches (id, roster_id, map_name, result, round_margin) " +
        "VALUES (:id, :rid, :map, :res, :margin)";

    private static final String INSERT_MATCH_PLAYER =
        "INSERT INTO match_players (id, match_id, player_id, kills, deaths, assists, combat_score, delta_rr, tier_status) " +
        "VALUES (:id, :mid, :pid, :k, :d, :a, :score, :rr, :tier)";

    private static final String SELECT_HISTORY =
        "SELECT m.id, m.map_name, m.result, mp.delta_rr, mp.tier_status " +
        "FROM matches m JOIN match_players mp ON m.id = mp.match_id " +
        "WHERE mp.player_id = :pid ORDER BY m.played_at DESC";

    private final Jdbi jdbi;

    @Inject
    public JdbiMatchRepository(Jdbi jdbi) {
        this.jdbi = jdbi;
    }

    @Override
    public void save(Match match) {
        PlayerPerformance player = match.getPlayer();
        try {
            // Both INSERTs must succeed or fail together — hence one transaction.
            jdbi.useTransaction(handle -> {
                handle.createUpdate(INSERT_MATCH)
                    .bind("id", match.getId().value())
                    .bind("rid", match.getRosterId().value())
                    .bind("map", match.getMapName())
                    .bind("res", match.getResult().name())
                    .bind("margin", match.getRoundMargin())
                    .execute();

                handle.createUpdate(INSERT_MATCH_PLAYER)
                    .bind("id", UUID.randomUUID().toString())
                    .bind("mid", match.getId().value())
                    .bind("pid", player.playerId().value())
                    .bind("k", player.kills())
                    .bind("d", player.deaths())
                    .bind("a", player.assists())
                    .bind("score", player.combatScore())
                    .bind("rr", player.deltaRR())
                    .bind("tier", player.tierStatus())
                    .execute();
            });
        } catch (RuntimeException e) {
            // Translate the technical JDBI exception into an application-level one,
            // so callers do not depend on the persistence library.
            throw new MatchPersistenceException(e);
        }
    }

    @Override
    public List<MatchHistoryItem> findHistoryByPlayerId(PlayerId playerId) {
        return jdbi.withHandle(handle ->
            handle.createQuery(SELECT_HISTORY)
                .bind("pid", playerId.value())
                .map((rs, ctx) -> new MatchHistoryItem(
                    new MatchId(rs.getString("id")),
                    rs.getString("map_name"),
                    MatchResult.valueOf(rs.getString("result")),
                    rs.getInt("delta_rr"),
                    rs.getString("tier_status")
                ))
                .list()
        );
    }
}
