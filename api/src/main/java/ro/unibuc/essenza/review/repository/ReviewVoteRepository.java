package ro.unibuc.essenza.review.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** "Utilă" votes on reviews: one per member and review. */
@Repository
public class ReviewVoteRepository {

    private final JdbcTemplate jdbc;

    public ReviewVoteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean add(long reviewId, long userId, Instant at) {
        return jdbc.update("INSERT INTO review_vote (review_id, user_id, created_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                reviewId, userId, Timestamp.from(at)) == 1;
    }

    public void remove(long reviewId, long userId) {
        jdbc.update("DELETE FROM review_vote WHERE review_id = ? AND user_id = ?", reviewId, userId);
    }

    public int count(long reviewId) {
        return jdbc.queryForObject("SELECT count(*) FROM review_vote WHERE review_id = ?", Integer.class, reviewId);
    }

    public Map<Long, Integer> counts(Collection<Long> reviewIds) {
        Map<Long, Integer> counts = new HashMap<>();
        if (!reviewIds.isEmpty()) {
            jdbc.query("SELECT review_id, count(*) FROM review_vote WHERE review_id = ANY (?) GROUP BY review_id",
                    ps -> ps.setArray(1, ps.getConnection().createArrayOf("bigint", reviewIds.toArray())),
                    rs -> {
                        counts.put(rs.getLong(1), rs.getInt(2));
                    });
        }
        return counts;
    }

    public Set<Long> votedBy(long userId, Collection<Long> reviewIds) {
        Set<Long> voted = new HashSet<>();
        if (!reviewIds.isEmpty()) {
            jdbc.query("SELECT review_id FROM review_vote WHERE user_id = ? AND review_id = ANY (?)", ps -> {
                ps.setLong(1, userId);
                ps.setArray(2, ps.getConnection().createArrayOf("bigint", reviewIds.toArray()));
            }, rs -> {
                voted.add(rs.getLong(1));
            });
        }
        return voted;
    }
}
