package ro.unibuc.essenza.gamification.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.HuntView;

/**
 * The weekly hunt: every Monday, 5 perfumes picked from the 300 most voted ones of the catalog (with a
 * photo). The pick depends only on the week, so it needs no table and is the same for everyone. Scanning
 * a target earns 15 XP; all 5 earn 50 XP more and the Vânător badge.
 */
@Service
public class HuntService {

    static final int TARGETS = 5;
    static final int POOL = 300;
    private static final String REF_TARGET = "HUNT";
    private static final String REF_WEEK = "HUNT_WEEK";
    // ref_id of a target: week * WEEK_SPAN + perfume id, so one week's targets form a range.
    private static final long WEEK_SPAN = 10_000_000L;

    private final JdbcTemplate jdbc;
    private final GamificationService gamification;
    private final PerfumeLookupService perfumes;
    private final Clock clock;

    public HuntService(JdbcTemplate jdbc, GamificationService gamification, PerfumeLookupService perfumes,
                       Clock clock) {
        this.jdbc = jdbc;
        this.gamification = gamification;
        this.perfumes = perfumes;
        this.clock = clock;
    }

    public List<Long> targets(LocalDate weekStart) {
        List<Long> pool = new ArrayList<>(jdbc.queryForList("""
                SELECT p.id FROM perfume p
                 WHERE p.catalog_votes IS NOT NULL
                   AND EXISTS (SELECT 1 FROM perfume_image i WHERE i.perfume_id = p.id AND i.source = 'CATALOG')
                 ORDER BY p.catalog_votes DESC, p.id
                 LIMIT ?
                """, Long.class, POOL));
        Collections.shuffle(pool, new Random(weekStart.toEpochDay() * 7919L));
        return List.copyOf(pool.subList(0, Math.min(TARGETS, pool.size())));
    }

    /** Called when a member confirms a scan. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void onScan(Rewards rewards, long userId, long perfumeId, Instant at) {
        LocalDate week = GamificationService.weekStart(gamification.localDay(at));
        List<Long> targets = targets(week);
        if (!targets.contains(perfumeId)) {
            return;
        }
        long base = week.toEpochDay() * WEEK_SPAN;
        if (!gamification.award(rewards, userId, XpType.HUNT_TARGET, REF_TARGET, base + perfumeId, at)) {
            return;
        }
        int found = found(userId, week);
        PerfumeSummary perfume = perfumes.summaries(Set.of(perfumeId)).get(perfumeId);
        gamification.highlight(rewards, "Țintă găsită în vânătoarea săptămânii: " + perfume.name() + " (" + found
                + "/" + targets.size() + ")");
        if (found >= targets.size()
                && gamification.awardPoints(rewards, userId, XpType.HUNT_COMPLETE, REF_WEEK, week.toEpochDay(),
                        XpType.HUNT_COMPLETE.points(), at)) {
            gamification.highlight(rewards, "Ai găsit toate țintele săptămânii! +" + XpType.HUNT_COMPLETE.points() + " XP");
            gamification.grantBadge(rewards, userId, "HUNTER");
        }
    }

    @Transactional(readOnly = true)
    public HuntView view(Long userId) {
        LocalDate week = GamificationService.weekStart(gamification.localDay(clock.instant()));
        List<Long> targets = targets(week);
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(targets);
        Set<Long> found = userId == null ? Set.of() : Set.copyOf(jdbc.queryForList("""
                SELECT ref_id - ? FROM xp_event WHERE user_id = ? AND type = 'HUNT_TARGET' AND ref_type = ?
                   AND ref_id BETWEEN ? AND ?
                """, Long.class, week.toEpochDay() * WEEK_SPAN, userId, REF_TARGET, week.toEpochDay() * WEEK_SPAN,
                week.toEpochDay() * WEEK_SPAN + WEEK_SPAN - 1));
        List<HuntView.Target> list = targets.stream().filter(summaries::containsKey)
                .map(id -> new HuntView.Target(summaries.get(id), found.contains(id))).toList();
        return new HuntView(week, week.plusDays(6), (int) list.stream().filter(HuntView.Target::found).count(),
                XpType.HUNT_TARGET.points(), XpType.HUNT_COMPLETE.points(), list);
    }

    int found(long userId, LocalDate week) {
        long base = week.toEpochDay() * WEEK_SPAN;
        return jdbc.queryForObject("""
                SELECT count(*) FROM xp_event WHERE user_id = ? AND type = 'HUNT_TARGET' AND ref_type = ?
                   AND ref_id BETWEEN ? AND ?
                """, Integer.class, userId, REF_TARGET, base, base + WEEK_SPAN - 1);
    }
}
