package ro.unibuc.essenza.article.repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The ordered perfumes of an article (article_perfume). */
@Repository
public class ArticlePerfumeRepository {

    private final JdbcTemplate jdbc;

    public ArticlePerfumeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void replace(long articleId, List<Long> perfumeIds) {
        jdbc.update("DELETE FROM article_perfume WHERE article_id = ?", articleId);
        for (int i = 0; i < perfumeIds.size(); i++) {
            jdbc.update("INSERT INTO article_perfume (article_id, perfume_id, position) VALUES (?, ?, ?)",
                    articleId, perfumeIds.get(i), i + 1);
        }
    }

    public List<Long> perfumes(long articleId) {
        return jdbc.queryForList("SELECT perfume_id FROM article_perfume WHERE article_id = ? ORDER BY position",
                Long.class, articleId);
    }

    public Map<Long, Integer> counts(Collection<Long> articleIds) {
        Map<Long, Integer> counts = new HashMap<>();
        if (articleIds.isEmpty()) {
            return counts;
        }
        jdbc.query("SELECT article_id, count(*) FROM article_perfume WHERE article_id = ANY (?) GROUP BY article_id",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("bigint", articleIds.toArray())),
                rs -> {
                    counts.put(rs.getLong(1), rs.getInt(2));
                });
        return counts;
    }
}
