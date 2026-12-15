package ro.unibuc.essenza.gamification.service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.GuessResult;
import ro.unibuc.essenza.gamification.dto.GuessView;

/**
 * "Ghicește parfumul": each day one of the 400 most voted perfumes (with a photo and at least 3 notes)
 * is described by its notes and year, with 3 other perfumes as options. The puzzle depends only on the
 * day. Playing earns 3 XP (and keeps the streak), guessing right 10 more.
 */
@Service
public class GuessService {

    static final int POOL = 400;
    static final int OPTIONS = 4;
    static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 1);
    private static final String REF = "GUESS";

    private record Puzzle(long answerId, List<Long> options) {
    }

    private final JdbcTemplate jdbc;
    private final GamificationService gamification;
    private final ScentService scent;
    private final PerfumeLookupService perfumes;
    private final Clock clock;

    public GuessService(JdbcTemplate jdbc, GamificationService gamification, ScentService scent,
                        PerfumeLookupService perfumes, Clock clock) {
        this.jdbc = jdbc;
        this.gamification = gamification;
        this.scent = scent;
        this.perfumes = perfumes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public GuessView today(Long userId) {
        LocalDate day = gamification.localDay(clock.instant());
        Puzzle puzzle = puzzle(day);
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(puzzle.options());
        List<PerfumeSummary> options = puzzle.options().stream().map(summaries::get).toList();
        Map<String, Object> details = jdbc.queryForMap("SELECT release_year, concentration FROM perfume WHERE id = ?",
                puzzle.answerId());
        GuessView.Clues clues = new GuessView.Clues(scent.notesOf(puzzle.answerId(), "TOP", 3),
                scent.notesOf(puzzle.answerId(), "MIDDLE", 3), scent.notesOf(puzzle.answerId(), "BASE", 3),
                details.get("release_year") == null ? null : ((Number) details.get("release_year")).intValue(),
                (String) details.get("concentration"));
        GuessView.Attempt attempt = null;
        GuessView.Stats stats = new GuessView.Stats(0, 0);
        if (userId != null) {
            attempt = jdbc.query("SELECT perfume_id, correct FROM guess_attempt WHERE user_id = ? AND day = ?",
                    (rs, i) -> new GuessView.Attempt(rs.getLong(1), rs.getBoolean(2), puzzle.answerId()),
                    userId, Date.valueOf(day)).stream().findFirst().orElse(null);
            stats = jdbc.queryForObject("""
                    SELECT count(*), count(*) FILTER (WHERE correct) FROM guess_attempt WHERE user_id = ?
                    """, (rs, i) -> new GuessView.Stats(rs.getInt(1), rs.getInt(2)), userId);
        }
        return new GuessView(day, (int) (day.toEpochDay() - FIRST_DAY.toEpochDay()) + 1, clues, options, attempt, stats);
    }

    @Transactional
    public GuessResult play(long userId, long perfumeId) {
        Instant now = clock.instant();
        LocalDate day = gamification.localDay(now);
        Puzzle puzzle = puzzle(day);
        if (!puzzle.options().contains(perfumeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_AN_OPTION", "Alege unul dintre cele 4 parfumuri.");
        }
        boolean correct = perfumeId == puzzle.answerId();
        int inserted = jdbc.update("""
                INSERT INTO guess_attempt (user_id, day, perfume_id, correct, created_at) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """, userId, Date.valueOf(day), perfumeId, correct, Timestamp.from(now));
        if (inserted == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_PLAYED", "Ai jucat deja azi. Revino mâine!");
        }
        Rewards rewards = new Rewards();
        gamification.award(rewards, userId, XpType.GUESS_PLAYED, REF, day.toEpochDay(), now);
        if (correct) {
            gamification.award(rewards, userId, XpType.GUESS_WIN, REF, day.toEpochDay(), now);
            gamification.evaluateBadges(rewards, userId, BadgeMetric.GUESS_WINS);
        }
        PerfumeSummary answer = perfumes.summaries(List.of(puzzle.answerId())).get(puzzle.answerId());
        return new GuessResult(correct, answer, gamification.summary(rewards, userId));
    }

    private Puzzle puzzle(LocalDate day) {
        List<Long> pool = jdbc.queryForList("""
                SELECT p.id FROM perfume p
                 WHERE p.catalog_votes IS NOT NULL
                   AND EXISTS (SELECT 1 FROM perfume_image i WHERE i.perfume_id = p.id AND i.source = 'CATALOG')
                   AND (SELECT count(*) FROM perfume_note pn WHERE pn.perfume_id = p.id) >= 3
                 ORDER BY p.catalog_votes DESC, p.id
                 LIMIT ?
                """, Long.class, POOL);
        if (pool.size() < OPTIONS) {
            throw new ApiException(HttpStatus.NOT_FOUND, "NO_GUESS_TODAY", "Jocul zilei nu este disponibil.");
        }
        Random random = new Random(day.toEpochDay() * 104_729L);
        List<Long> shuffled = new ArrayList<>(pool);
        Collections.shuffle(shuffled, random);
        List<Long> options = new ArrayList<>(shuffled.subList(0, OPTIONS));
        long answer = options.get(0);
        Collections.shuffle(options, random);
        return new Puzzle(answer, List.copyOf(options));
    }
}
