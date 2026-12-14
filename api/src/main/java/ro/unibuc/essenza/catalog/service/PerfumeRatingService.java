package ro.unibuc.essenza.catalog.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recomputes the denormalised score, longevity and season shares of one perfume over its visible
 * reviews, in the transaction of the review change (design report 3.3).
 */
@Service
public class PerfumeRatingService {

    private final JdbcTemplate jdbc;
    private final RatingProperties rating;

    public PerfumeRatingService(JdbcTemplate jdbc, RatingProperties rating) {
        this.jdbc = jdbc;
        this.rating = rating;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recompute(long perfumeId) {
        jdbc.update("""
                WITH s AS (
                    SELECT count(*) AS n, coalesce(sum(rating), 0) AS total, avg(longevity)::float8 AS longevity,
                           count(*) FILTER (WHERE 'SPRING' = ANY (seasons)) AS spring,
                           count(*) FILTER (WHERE 'SUMMER' = ANY (seasons)) AS summer,
                           count(*) FILTER (WHERE 'AUTUMN' = ANY (seasons)) AS autumn,
                           count(*) FILTER (WHERE 'WINTER' = ANY (seasons)) AS winter
                      FROM review
                     WHERE perfume_id = ? AND status = 'VISIBLE')
                UPDATE perfume p
                   SET rating_count = s.n,
                       rating_score = CASE WHEN s.n = 0 THEN NULL ELSE (? * ? + s.total) / (? + s.n) END,
                       longevity_avg = s.longevity,
                       season_share = CASE WHEN s.n = 0 THEN '{}'::jsonb ELSE jsonb_build_object(
                           'SPRING', s.spring::float8 / s.n, 'SUMMER', s.summer::float8 / s.n,
                           'AUTUMN', s.autumn::float8 / s.n, 'WINTER', s.winter::float8 / s.n) END
                  FROM s
                 WHERE p.id = ?
                """, perfumeId, (double) rating.priorWeight(), rating.priorMean(), (double) rating.priorWeight(),
                perfumeId);
    }
}
