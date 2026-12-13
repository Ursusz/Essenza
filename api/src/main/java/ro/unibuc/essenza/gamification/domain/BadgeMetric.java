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
            """);

    public static final BadgeMetric[] SCAN = {SCAN_CONFIRMED_COUNT, DISTINCT_PERFUMES_CONFIRMED, DISTINCT_BRANDS_CONFIRMED};

    private final String sql;

    BadgeMetric(String sql) {
        this.sql = sql;
    }

    public String sql() {
        return sql;
    }
}
