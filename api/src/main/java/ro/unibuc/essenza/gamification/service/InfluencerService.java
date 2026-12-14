package ro.unibuc.essenza.gamification.service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.event.InfluencersChosen;

/**
 * The first 10 of a month's ranking become the influencers of the next month (design report 3.5,
 * step 12). Depends only on the ranked month, so it can be run again safely; admins are never
 * promoted or demoted.
 */
@Service
public class InfluencerService {

    public static final int INFLUENCERS = 10;
    private static final Logger log = LoggerFactory.getLogger(InfluencerService.class);

    private final JdbcTemplate jdbc;
    private final ZoneId zone;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public InfluencerService(JdbcTemplate jdbc, EssenzaProperties properties, ApplicationEventPublisher events,
                             Clock clock) {
        this.jdbc = jdbc;
        this.zone = properties.timezone();
        this.events = events;
        this.clock = clock;
    }

    public record Result(YearMonth month, List<Long> influencers) {
    }

    @Transactional
    public Result run(YearMonth month) {
        Timestamp from = Timestamp.from(month.atDay(1).atStartOfDay(zone).toInstant());
        Timestamp to = Timestamp.from(month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant());
        // Ties on 10th place go to whoever reached the score first.
        List<Long> top = jdbc.queryForList("""
                SELECT e.user_id
                  FROM xp_event e JOIN app_user u ON u.id = e.user_id
                 WHERE e.created_at >= CAST(? AS timestamptz) AND e.created_at < CAST(? AS timestamptz)
                   AND u.role <> 'ADMIN'
                 GROUP BY e.user_id
                HAVING sum(e.points) > 0
                 ORDER BY sum(e.points) DESC, max(e.created_at), e.user_id
                 LIMIT ?
                """, Long.class, from, to, INFLUENCERS);
        Long[] ids = top.toArray(Long[]::new);
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "UPDATE app_user SET role = 'MEMBER' WHERE role = 'INFLUENCER' AND NOT (id = ANY (?))");
            ps.setArray(1, con.createArrayOf("bigint", ids));
            return ps;
        });
        jdbc.update(con -> {
            var ps = con.prepareStatement("UPDATE app_user SET role = 'INFLUENCER' WHERE role = 'MEMBER' AND id = ANY (?)");
            ps.setArray(1, con.createArrayOf("bigint", ids));
            return ps;
        });
        jdbc.update("""
                INSERT INTO influencer_run (month, ran_at) VALUES (?, ?)
                ON CONFLICT (month) DO UPDATE SET ran_at = EXCLUDED.ran_at
                """, Date.valueOf(month.atDay(1)), Timestamp.from(clock.instant()));
        log.info("Influencers chosen from the ranking of {}: {}", month, top);
        events.publishEvent(new InfluencersChosen(month, top.size()));
        return new Result(month, top);
    }

    /** Day 1 of each month, 00:00 Europe/Bucharest: rank the month that just ended. */
    @Scheduled(cron = "0 0 0 1 * *", zone = "Europe/Bucharest")
    public void monthly() {
        run(previousMonth());
    }

    /** Catches up a missed start of month; skipped when a later month was already ranked (e.g. from the admin page). */
    @EventListener(ApplicationReadyEvent.class)
    public void catchUp() {
        YearMonth previous = previousMonth();
        LocalDate last = jdbc.queryForObject("SELECT max(month) FROM influencer_run", LocalDate.class);
        if (last == null || last.isBefore(previous.atDay(1))) {
            run(previous);
        }
    }

    private YearMonth previousMonth() {
        return YearMonth.now(clock.withZone(zone)).minusMonths(1);
    }
}
