package ro.unibuc.essenza.gamification.repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.XpType;

@Repository
public class GamificationRepository {

    public record Quest(String code, String title, String period, int target, int rewardXp) {
    }

    public record Badge(String code, String name, BadgeMetric metric, int threshold) {
    }

    public record ProgressStep(long id, boolean completed) {
    }

    private final JdbcTemplate jdbc;

    public GamificationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Serialises the awards of one user until the end of the transaction (step 4). */
    public void lockUser(long userId) {
        jdbc.query("SELECT id FROM app_user WHERE id = ? FOR UPDATE", rs -> null, userId);
    }

    public int countOnDay(long userId, XpType type, LocalDate day) {
        return jdbc.queryForObject("SELECT count(*) FROM xp_event WHERE user_id = ? AND type = ? AND local_day = ?",
                Integer.class, userId, type.name(), day);
    }

    /** False when the unique key already holds this event (step 6). */
    public boolean insertEvent(long userId, XpType type, String refType, long refId, int points, LocalDate day,
                               Instant at) {
        return jdbc.update("""
                INSERT INTO xp_event (user_id, type, ref_type, ref_id, points, local_day, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """, userId, type.name(), refType, refId, points, day, Timestamp.from(at)) == 1;
    }

    public void addXp(long userId, int points) {
        jdbc.update("UPDATE app_user SET xp_total = xp_total + ? WHERE id = ?", points, userId);
    }

    public List<Quest> activeQuests(XpType type) {
        return jdbc.query("""
                SELECT code, title, period, target, reward_xp FROM quest WHERE active AND event_type = ?
                """, (rs, row) -> new Quest(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                rs.getInt(5)), type.name());
    }

    /** +1 unless the quest is already completed; empty when nothing changed (step 14). */
    public Optional<ProgressStep> advance(long userId, Quest quest, LocalDate periodStart, Instant at) {
        jdbc.update("""
                INSERT INTO quest_progress (user_id, quest_code, period_start) VALUES (?, ?, ?)
                ON CONFLICT DO NOTHING
                """, userId, quest.code(), periodStart);
        return jdbc.query("""
                UPDATE quest_progress
                   SET progress = progress + 1,
                       completed_at = CASE WHEN progress + 1 >= ? THEN CAST(? AS timestamptz) END
                 WHERE user_id = ? AND quest_code = ? AND period_start = ? AND completed_at IS NULL
                RETURNING id, completed_at IS NOT NULL
                """, (rs, row) -> new ProgressStep(rs.getLong(1), rs.getBoolean(2)),
                quest.target(), Timestamp.from(at), userId, quest.code(), periodStart).stream().findFirst();
    }

    public List<Badge> missingBadges(long userId, Collection<BadgeMetric> metrics) {
        return jdbc.query("""
                SELECT b.code, b.name, b.metric, b.threshold FROM badge b
                 WHERE b.metric = ANY (?)
                   AND NOT EXISTS (SELECT 1 FROM user_badge ub WHERE ub.user_id = ? AND ub.badge_code = b.code)
                """, ps -> {
                    ps.setArray(1, ps.getConnection().createArrayOf("varchar",
                            metrics.stream().map(Enum::name).toArray()));
                    ps.setLong(2, userId);
                }, (rs, row) -> new Badge(rs.getString(1), rs.getString(2), BadgeMetric.valueOf(rs.getString(3)),
                rs.getInt(4)));
    }

    public int metric(long userId, BadgeMetric metric) {
        return jdbc.queryForObject(metric.sql(), Integer.class, userId);
    }

    public boolean grantBadge(long userId, String code, Instant at) {
        return jdbc.update("""
                INSERT INTO user_badge (user_id, badge_code, awarded_at) VALUES (?, ?, ?) ON CONFLICT DO NOTHING
                """, userId, code, Timestamp.from(at)) == 1;
    }

    public int xpTotal(long userId) {
        return jdbc.queryForObject("SELECT xp_total FROM app_user WHERE id = ?", Integer.class, userId);
    }
}
