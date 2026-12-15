package ro.unibuc.essenza.gamification.service;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.dto.UserView;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.gamification.domain.Streak;
import ro.unibuc.essenza.gamification.dto.StreakView;
import ro.unibuc.essenza.gamification.dto.BadgeView;
import ro.unibuc.essenza.gamification.dto.LeaderboardEntry;
import ro.unibuc.essenza.gamification.dto.LeaderboardPeriod;
import ro.unibuc.essenza.gamification.dto.LeaderboardView;
import ro.unibuc.essenza.gamification.dto.LevelProgress;
import ro.unibuc.essenza.gamification.dto.ProfileView;
import ro.unibuc.essenza.gamification.dto.QuestView;

/** Read side of gamification: leaderboards (step 11), quests (S17) and the profile (S11). */
@Service
public class GamificationQueryService {

    static final int LEADERBOARD_SIZE = 50;

    private static final String PERIOD_RANKING = """
            WITH totals AS (
                SELECT user_id, sum(points)::int AS points, max(created_at) AS last_at
                  FROM xp_event
                 WHERE created_at >= CAST(? AS timestamptz)
                 GROUP BY user_id
                HAVING sum(points) > 0),
            ranked AS (
                SELECT user_id, points,
                       rank() OVER (ORDER BY points DESC) AS rnk,
                       row_number() OVER (ORDER BY points DESC, last_at, user_id) AS rn
                  FROM totals)
            SELECT r.rnk, r.rn, r.user_id, u.display_name, u.avatar_code, u.xp_total, r.points, u.role
              FROM ranked r JOIN app_user u ON u.id = r.user_id
             WHERE r.rn <= ? OR r.user_id = ?
             ORDER BY r.rn
            """;

    private static final String TOTAL_RANKING = """
            WITH ranked AS (
                SELECT id AS user_id, xp_total AS points,
                       rank() OVER (ORDER BY xp_total DESC) AS rnk,
                       row_number() OVER (ORDER BY xp_total DESC, id) AS rn
                  FROM app_user
                 WHERE xp_total > 0)
            SELECT r.rnk, r.rn, r.user_id, u.display_name, u.avatar_code, u.xp_total, r.points, u.role
              FROM ranked r JOIN app_user u ON u.id = r.user_id
             WHERE r.rn <= ? OR r.user_id = ?
             ORDER BY r.rn
            """;

    // The member and the people they follow, all shown even with 0 points.
    private static final String FRIENDS_RANKING = """
            WITH members AS (
                SELECT ? AS user_id
                 UNION SELECT followee_id FROM follow WHERE follower_id = ?),
            totals AS (
                SELECT m.user_id,
                       CASE WHEN ? THEN u.xp_total
                            ELSE coalesce((SELECT sum(e.points) FROM xp_event e
                                            WHERE e.user_id = m.user_id AND e.created_at >= CAST(? AS timestamptz)), 0)
                       END::int AS points
                  FROM members m JOIN app_user u ON u.id = m.user_id),
            ranked AS (
                SELECT user_id, points,
                       rank() OVER (ORDER BY points DESC) AS rnk,
                       row_number() OVER (ORDER BY points DESC, user_id) AS rn
                  FROM totals)
            SELECT r.rnk, r.rn, r.user_id, u.display_name, u.avatar_code, u.xp_total, r.points, u.role
              FROM ranked r JOIN app_user u ON u.id = r.user_id
             ORDER BY r.rn
            """;

    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final ZoneId zone;
    private final Clock clock;

    public GamificationQueryService(JdbcTemplate jdbc, AuthService auth, EssenzaProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.zone = properties.timezone();
        this.clock = clock;
    }

    /** Only the member and the people they follow. */
    @Transactional(readOnly = true)
    public LeaderboardView friendsLeaderboard(LeaderboardPeriod period, long userId) {
        Timestamp since = Timestamp.from(period == LeaderboardPeriod.ALL ? Instant.EPOCH : periodStart(period));
        List<LeaderboardEntry> entries = jdbc.query(FRIENDS_RANKING, (rs, i) -> entry(rs, userId), userId, userId,
                period == LeaderboardPeriod.ALL, since);
        LeaderboardEntry mine = entries.stream().filter(LeaderboardEntry::me).findFirst().orElse(null);
        return new LeaderboardView(period, entries, mine);
    }

    @Transactional(readOnly = true)
    public LeaderboardView leaderboard(LeaderboardPeriod period, Long currentUserId) {
        long me = currentUserId == null ? -1 : currentUserId;
        record Row(long rn, LeaderboardEntry entry) {
        }
        List<Row> rows;
        if (period == LeaderboardPeriod.ALL) {
            rows = jdbc.query(TOTAL_RANKING, (rs, i) -> new Row(rs.getLong("rn"), entry(rs, me)), LEADERBOARD_SIZE, me);
        } else {
            rows = jdbc.query(PERIOD_RANKING, (rs, i) -> new Row(rs.getLong("rn"), entry(rs, me)),
                    Timestamp.from(periodStart(period)), LEADERBOARD_SIZE, me);
        }
        List<LeaderboardEntry> entries = rows.stream().filter(r -> r.rn() <= LEADERBOARD_SIZE).map(Row::entry).toList();
        LeaderboardEntry mine = rows.stream().map(Row::entry).filter(LeaderboardEntry::me).findFirst().orElse(null);
        return new LeaderboardView(period, entries, mine);
    }

    /** Start of the current week (Monday) or month, 00:00 Europe/Bucharest. */
    public Instant periodStart(LeaderboardPeriod period) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate start = period == LeaderboardPeriod.WEEK ? GamificationService.weekStart(today) : today.withDayOfMonth(1);
        return start.atStartOfDay(zone).toInstant();
    }

    /** Active quests with the member's progress in the current period; a missing row means 0. */
    @Transactional(readOnly = true)
    public List<QuestView> quests(long userId) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        return jdbc.query("""
                SELECT q.code, q.title, q.period, q.target, q.reward_xp,
                       coalesce(p.progress, 0) AS progress, p.completed_at
                  FROM quest q
                  LEFT JOIN quest_progress p
                         ON p.quest_code = q.code AND p.user_id = ?
                        AND p.period_start = CASE WHEN q.period = 'WEEKLY' THEN CAST(? AS date) ELSE CAST(? AS date) END
                 WHERE q.active
                 ORDER BY q.period, q.reward_xp, q.code
                """, (rs, i) -> new QuestView(rs.getString("code"), rs.getString("title"), rs.getString("period"),
                        rs.getInt("target"), Math.min(rs.getInt("progress"), rs.getInt("target")),
                        rs.getInt("reward_xp"), instant(rs, "completed_at")),
                userId, Date.valueOf(GamificationService.weekStart(today)), Date.valueOf(today));
    }

    @Transactional(readOnly = true)
    public ProfileView profile(long userId) {
        UserView user = auth.get(userId);
        int level = Levels.level(user.xpTotal());
        String nextAvatar = jdbc.queryForList("SELECT name FROM avatar WHERE min_level = ? ORDER BY code",
                String.class, level + 1).stream().findFirst().orElse(null);
        LevelProgress progress = LevelProgress.of(user.xpTotal(), nextAvatar);
        List<BadgeView> badges = jdbc.query("""
                SELECT b.code, b.name, b.description, ub.awarded_at
                  FROM badge b
                  LEFT JOIN user_badge ub ON ub.badge_code = b.code AND ub.user_id = ?
                 ORDER BY ub.awarded_at IS NULL, ub.awarded_at, b.threshold, b.code
                """, (rs, i) -> new BadgeView(rs.getString(1), rs.getString(2), rs.getString(3),
                instant(rs, "awarded_at")), userId);
        ProfileView.Stats stats = new ProfileView.Stats(
                count("SELECT count(*) FROM review WHERE user_id = ?", userId),
                count("SELECT count(*) FROM scan WHERE user_id = ? AND status = 'CONFIRMED'", userId),
                count("SELECT count(*) FROM wardrobe_item WHERE user_id = ?", userId),
                (int) badges.stream().filter(b -> b.awardedAt() != null).count());
        return new ProfileView(user, level, progress.levelXp(), progress.nextLevelXp(), progress.scansToNextLevel(),
                progress.nextAvatar(), stats, badges, StreakView.of(Streak.of(jdbc.queryForList(
                        "SELECT DISTINCT local_day FROM xp_event WHERE user_id = ?", LocalDate.class, userId)
                        .stream().collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new)),
                        LocalDate.now(clock.withZone(zone)))));
    }

    private int count(String sql, long userId) {
        return jdbc.queryForObject(sql, Integer.class, userId);
    }

    private static LeaderboardEntry entry(ResultSet rs, long me) throws SQLException {
        long userId = rs.getLong("user_id");
        return new LeaderboardEntry(rs.getInt("rnk"), userId, rs.getString("display_name"),
                rs.getString("avatar_code"), Levels.level(rs.getInt("xp_total")), rs.getInt("points"),
                "INFLUENCER".equals(rs.getString("role")), userId == me);
    }

    private static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
