package ro.unibuc.essenza.moderation.repository;

import java.sql.Array;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ro.unibuc.essenza.moderation.domain.ReportTarget;

@Repository
public class ContentReportRepository {

    public record OpenReports(ReportTarget target, long targetId, int count, List<String> reasons, Instant last) {
    }

    private final JdbcTemplate jdbc;

    public ContentReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A member reports the same content once; reporting it again only refreshes the reason. */
    public void report(long reporterId, ReportTarget target, long targetId, String reason, Instant at) {
        jdbc.update("""
                INSERT INTO content_report (reporter_id, target_type, target_id, reason, created_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (reporter_id, target_type, target_id)
                DO UPDATE SET reason = coalesce(EXCLUDED.reason, content_report.reason),
                              created_at = EXCLUDED.created_at, resolved_at = NULL
                """, reporterId, target.name(), targetId, reason, Timestamp.from(at));
    }

    public List<OpenReports> open(int limit) {
        return jdbc.query("""
                SELECT target_type, target_id, count(*) AS n, max(created_at) AS last,
                       array_remove(array_agg(reason ORDER BY created_at DESC), NULL) AS reasons
                  FROM content_report
                 WHERE resolved_at IS NULL
                 GROUP BY target_type, target_id
                 ORDER BY n DESC, last DESC
                 LIMIT ?
                """, (rs, row) -> new OpenReports(ReportTarget.valueOf(rs.getString("target_type")),
                rs.getLong("target_id"), rs.getInt("n"), strings(rs.getArray("reasons")),
                rs.getTimestamp("last").toInstant()), limit);
    }

    public int openCount(ReportTarget target, long targetId) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM content_report WHERE target_type = ? AND target_id = ? AND resolved_at IS NULL
                """, Integer.class, target.name(), targetId);
        return count == null ? 0 : count;
    }

    /** Closes the open reports of the content and returns who had reported it. */
    public List<Long> resolve(ReportTarget target, long targetId, Instant at) {
        return jdbc.queryForList("""
                UPDATE content_report SET resolved_at = ?
                 WHERE target_type = ? AND target_id = ? AND resolved_at IS NULL
                RETURNING reporter_id
                """, Long.class, Timestamp.from(at), target.name(), targetId);
    }

    private static List<String> strings(Array array) throws java.sql.SQLException {
        return array == null ? List.of() : Arrays.stream((Object[]) array.getArray()).map(String::valueOf).toList();
    }
}
