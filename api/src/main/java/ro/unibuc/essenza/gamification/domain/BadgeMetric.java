package ro.unibuc.essenza.gamification.domain;

/** Badge metrics, computed from existing data rather than separate counters (design report 3.5, step 10). */
public enum BadgeMetric {
    REVIEW_COUNT("SELECT count(*) FROM review WHERE user_id = ?"),
    WARDROBE_OWNED_COUNT("SELECT count(*) FROM wardrobe_item WHERE user_id = ? AND status = 'OWNED'"),
    // The authenticity module counts its finished checks through their XP events.
    AUTH_CHECK_COUNT("SELECT count(*) FROM xp_event WHERE user_id = ? AND type = 'AUTH_CHECK_DONE'"),
    SCAN_CONFIRMED_COUNT("SELECT count(*) FROM scan WHERE user_id = ? AND status = 'CONFIRMED'"),
    DISTINCT_PERFUMES_CONFIRMED(
            "SELECT count(DISTINCT matched_perfume_id) FROM scan WHERE user_id = ? AND status = 'CONFIRMED'"),
    DISTINCT_BRANDS_CONFIRMED("""
            SELECT count(DISTINCT p.brand_id) FROM scan s JOIN perfume p ON p.id = s.matched_perfume_id
             WHERE s.user_id = ? AND s.status = 'CONFIRMED'
            """),

    // Notes of the perfumes the member tried: confirmed by a scan, reviewed, or owned/tested in the wardrobe.
    NOTES_DISCOVERED("""
            WITH me AS (SELECT CAST(? AS bigint) AS id)
            SELECT count(DISTINCT pn.note_id) FROM perfume_note pn
             WHERE pn.perfume_id IN (""" + Tried.SQL + ")"),
    GUESS_WINS("SELECT count(*) FROM guess_attempt WHERE user_id = ? AND correct"),
    HELPFUL_VOTES("""
            SELECT count(*) FROM review_vote v JOIN review r ON r.id = v.review_id WHERE r.user_id = ?
            """),
    /** Badges granted by the feature itself (streaks, the weekly hunt), never evaluated by SQL. */
    AWARDED(null);

    /** The perfumes a member tried, for a query that defines {@code me(id)}. */
    public static final class Tried {
        public static final String SQL = """
                SELECT s.matched_perfume_id FROM scan s, me WHERE s.user_id = me.id AND s.status = 'CONFIRMED'
                UNION SELECT r.perfume_id FROM review r, me WHERE r.user_id = me.id
                UNION SELECT w.perfume_id FROM wardrobe_item w, me WHERE w.user_id = me.id AND w.status <> 'WISHLIST'
                """;

        private Tried() {
        }
    }

    public static final BadgeMetric[] SCAN = {SCAN_CONFIRMED_COUNT, DISTINCT_PERFUMES_CONFIRMED, DISTINCT_BRANDS_CONFIRMED,
        NOTES_DISCOVERED};

    private final String sql;

    BadgeMetric(String sql) {
        this.sql = sql;
    }

    public String sql() {
        return sql;
    }
}
