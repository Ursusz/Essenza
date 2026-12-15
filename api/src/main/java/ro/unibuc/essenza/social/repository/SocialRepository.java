package ro.unibuc.essenza.social.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.social.dto.MemberCard;

@Repository
public class SocialRepository {

    /** One scan or review, before the perfume and the member are attached. */
    public record ActivityRow(String kind, long userId, long perfumeId, Integer rating, Instant at) {
    }

    private static final String CARD = """
            SELECT u.id, u.display_name, u.avatar_code, u.xp_total, u.role,
                   EXISTS (SELECT 1 FROM follow f WHERE f.follower_id = ? AND f.followee_id = u.id) AS following
              FROM app_user u
            """;

    private final JdbcTemplate jdbc;

    public SocialRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean follow(long followerId, long followeeId, Instant at) {
        return jdbc.update("INSERT INTO follow (follower_id, followee_id, created_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                followerId, followeeId, Timestamp.from(at)) == 1;
    }

    public void unfollow(long followerId, long followeeId) {
        jdbc.update("DELETE FROM follow WHERE follower_id = ? AND followee_id = ?", followerId, followeeId);
    }

    public List<Long> followees(long userId) {
        return jdbc.queryForList("SELECT followee_id FROM follow WHERE follower_id = ?", Long.class, userId);
    }

    public int followers(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM follow WHERE followee_id = ?", Integer.class, userId);
    }

    public int following(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM follow WHERE follower_id = ?", Integer.class, userId);
    }

    public List<MemberCard> search(long viewerId, String pattern, int limit) {
        return jdbc.query(CARD + " WHERE u.id <> ? AND u.display_name ILIKE ? ORDER BY u.xp_total DESC, u.id LIMIT ?",
                (rs, i) -> card(rs), viewerId, viewerId, pattern, limit);
    }

    public List<MemberCard> cards(long viewerId, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.query(CARD + " WHERE u.id = ANY (?) ORDER BY u.display_name", ps -> {
            ps.setLong(1, viewerId);
            ps.setArray(2, ps.getConnection().createArrayOf("bigint", ids.toArray()));
        }, (rs, i) -> card(rs));
    }

    public java.util.Optional<MemberCard> card(long viewerId, long userId) {
        return jdbc.query(CARD + " WHERE u.id = ?", (rs, i) -> card(rs), viewerId, userId).stream().findFirst();
    }

    public int count(String sql, long userId) {
        return jdbc.queryForObject(sql, Integer.class, userId);
    }

    /** Confirmed scans and visible reviews of these members, newest first. */
    public List<ActivityRow> activity(Collection<Long> userIds, Instant since, int limit) {
        if (userIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT * FROM (
                    SELECT 'SCAN' AS kind, s.user_id, s.matched_perfume_id AS perfume_id, NULL::int AS rating,
                           s.confirmed_at AS at
                      FROM scan s WHERE s.status = 'CONFIRMED' AND s.user_id = ANY (?) AND s.confirmed_at >= ?
                    UNION ALL
                    SELECT 'REVIEW', r.user_id, r.perfume_id, r.rating::int, r.created_at
                      FROM review r WHERE r.status = 'VISIBLE' AND r.user_id = ANY (?) AND r.created_at >= ?) a
                 ORDER BY at DESC LIMIT ?
                """, ps -> {
            java.sql.Array ids = ps.getConnection().createArrayOf("bigint", userIds.toArray());
            ps.setArray(1, ids);
            ps.setTimestamp(2, Timestamp.from(since));
            ps.setArray(3, ids);
            ps.setTimestamp(4, Timestamp.from(since));
            ps.setInt(5, limit);
        }, (rs, i) -> new ActivityRow(rs.getString("kind"), rs.getLong("user_id"), rs.getLong("perfume_id"),
                (Integer) rs.getObject("rating"), rs.getTimestamp("at").toInstant()));
    }

    private static MemberCard card(ResultSet rs) throws SQLException {
        return new MemberCard(rs.getLong("id"), rs.getString("display_name"), rs.getString("avatar_code"),
                Levels.level(rs.getInt("xp_total")), "INFLUENCER".equals(rs.getString("role")),
                rs.getBoolean("following"));
    }
}
