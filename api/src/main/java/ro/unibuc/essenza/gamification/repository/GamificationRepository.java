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

    public record Avatar(String code, String name, int minLevel) {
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

    public List<Avatar> avatars() {
        return jdbc.query("SELECT code, name, min_level FROM avatar ORDER BY min_level, code",
                (rs, row) -> new Avatar(rs.getString(1), rs.getString(2), rs.getInt(3)));
    }

    public Optional<Avatar> avatar(String code) {
        return jdbc.query("SELECT code, name, min_level FROM avatar WHERE code = ?",
                (rs, row) -> new Avatar(rs.getString(1), rs.getString(2), rs.getInt(3)), code).stream().findFirst();
    }

    /** Names of the avatars a level-up from {@code fromLevel} to {@code toLevel} unlocks. */
    public List<String> avatarsUnlockedBetween(int fromLevel, int toLevel) {
        return jdbc.queryForList("""
                SELECT name FROM avatar WHERE min_level > ? AND min_level <= ? ORDER BY min_level, code
                """, String.class, fromLevel, toLevel);
    }

    /** Name of the avatar unlocked at exactly this level, if any. */
    public Optional<String> avatarOfLevel(int level) {
        return jdbc.queryForList("SELECT name FROM avatar WHERE min_level = ? ORDER BY code", String.class, level)
                .stream().findFirst();
    }

    /** Any event of the member on that day; 1 right after the day's first event. */
    public int countAllOnDay(long userId, LocalDate day) {
        return jdbc.queryForObject("SELECT count(*) FROM xp_event WHERE user_id = ? AND local_day = ?",
                Integer.class, userId, day);
    }

    /** Days with at least one XP event since {@code since}, for the streak. */
    public java.util.NavigableSet<LocalDate> activeDays(long userId, LocalDate since) {
        return new java.util.TreeSet<>(jdbc.queryForList(
                "SELECT DISTINCT local_day FROM xp_event WHERE user_id = ? AND local_day >= ?",
                LocalDate.class, userId, since));
    }

    public int countEvents(long userId, XpType type, String refType, long fromRef, long toRef) {
        return jdbc.queryForObject("""
                SELECT count(*) FROM xp_event
                 WHERE user_id = ? AND type = ? AND ref_type = ? AND ref_id BETWEEN ? AND ?
                """, Integer.class, userId, type.name(), refType, fromRef, toRef);
    }

    public Optional<String> badgeName(String code) {
        return jdbc.queryForList("SELECT name FROM badge WHERE code = ?", String.class, code).stream().findFirst();
    }

    public void setAvatar(long userId, String code) {
        jdbc.update("UPDATE app_user SET avatar_code = ? WHERE id = ?", code, userId);
    }
}
