package ua.cdu.edu.fotius.fspm.valorant.analytics.domain.repository;

import java.util.List;

import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.Match;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.MatchHistoryItem;
import ua.cdu.edu.fotius.fspm.valorant.analytics.domain.model.PlayerId;

/**
 * Port (Hexagonal Architecture): the domain declares what it needs from persistence,
 * the infrastructure adapter ({@code JdbiMatchRepository}) decides how it is done.
 */
public interface MatchRepository {
    void save(Match match);
    List<MatchHistoryItem> findHistoryByPlayerId(PlayerId playerId);
}
