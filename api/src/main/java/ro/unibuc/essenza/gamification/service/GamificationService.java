package ro.unibuc.essenza.gamification.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.gamification.domain.Streak;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.LevelProgress;
import ro.unibuc.essenza.gamification.dto.RewardSummary;
import ro.unibuc.essenza.gamification.repository.GamificationRepository;
import ro.unibuc.essenza.gamification.repository.GamificationRepository.Badge;
import ro.unibuc.essenza.gamification.repository.GamificationRepository.Quest;

/**
 * The single XP award operation of the design report (3.5, steps 4–7 and 14), plus badge evaluation
 * (step 10). Always called inside the transaction of the action that earns the points, so a rolled
 * back action leaves no XP behind.
 */
@Service
public class GamificationService {

    public static final String REF_PERFUME = "PERFUME";
    private static final String REF_QUEST = "QUEST_PROGRESS";
    private static final String REF_STREAK = "STREAK";
    /** Days, bonus XP and whether a badge comes with it (STREAK_7, STREAK_30). */
    private static final int[][] STREAK_MILESTONES = {{7, 25, 1}, {30, 100, 1}, {100, 300, 0}};

    private final GamificationRepository repository;
    private final ZoneId zone;
    private final Clock clock;

    public GamificationService(GamificationRepository repository, EssenzaProperties properties, Clock clock) {
        this.repository = repository;
        this.zone = properties.timezone();
        this.clock = clock;
    }

    /** True when the event was recorded; false at the daily limit or for a duplicate reference. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean award(Rewards rewards, long userId, XpType type, String refType, long refId, Instant at) {
        LocalDate day = localDay(at);
        repository.lockUser(userId);
        if (type.dailyLimit() > 0 && repository.countOnDay(userId, type, day) >= type.dailyLimit()) {
            return false;
        }
        if (!record(rewards, userId, type, refType, refId, type.points(), day, at)) {
            return false;
        }
        advanceQuests(rewards, userId, type, day, at);
        if (repository.countAllOnDay(userId, day) == 1) {
            extendStreak(rewards, userId, day, at);
        }
        return true;
    }

    /** For rewards whose value isn't fixed by the type (streak milestones, hunt, quests); no quest progress. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean awardPoints(Rewards rewards, long userId, XpType type, String refType, long refId, int points,
                               Instant at) {
        repository.lockUser(userId);
        return record(rewards, userId, type, refType, refId, points, localDay(at), at);
    }

    /** A badge granted by a feature rather than by a metric (streaks, the weekly hunt). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void grantBadge(Rewards rewards, long userId, String code) {
        if (repository.grantBadge(userId, code, clock.instant())) {
            repository.badgeName(code).ifPresent(rewards::addBadge);
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void highlight(Rewards rewards, String text) {
        rewards.addHighlight(text);
    }

    public Streak streak(long userId) {
        LocalDate today = localDay(clock.instant());
        return Streak.of(repository.activeDays(userId, today.minusDays(Streak.MAX_DAYS)), today);
    }

    // Runs on the day's first event: the streak grows by one, and the milestones pay once per streak.
    private void extendStreak(Rewards rewards, long userId, LocalDate day, Instant at) {
        Streak streak = Streak.of(repository.activeDays(userId, day.minusDays(Streak.MAX_DAYS)), day);
        rewards.streak(streak.current());
        for (int[] milestone : STREAK_MILESTONES) {
            int days = milestone[0];
            if (streak.current() >= days && record(rewards, userId, XpType.STREAK_BONUS, REF_STREAK,
                    streak.start().toEpochDay() * 1000 + days, milestone[1], day, at)) {
                rewards.addHighlight("Serie de " + days + " zile la rând! +" + milestone[1] + " XP");
                if (milestone[2] == 1) {
                    grantBadge(rewards, userId, "STREAK_" + days);
                }
            }
        }
    }

    /** Grants the badges whose thresholds are now reached; badges never give XP. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void evaluateBadges(Rewards rewards, long userId, BadgeMetric... metrics) {
        List<Badge> missing = repository.missingBadges(userId, List.of(metrics));
        Map<BadgeMetric, Integer> values = new EnumMap<>(BadgeMetric.class);
        Instant now = clock.instant();
        for (Badge badge : missing) {
            int value = values.computeIfAbsent(badge.metric(), m -> repository.metric(userId, m));
            if (value >= badge.threshold() && repository.grantBadge(userId, badge.code(), now)) {
                rewards.addBadge(badge.name());
            }
        }
    }

    public RewardSummary summary(Rewards rewards, long userId) {
        int xpTotal = repository.xpTotal(userId);
        int level = Levels.level(xpTotal);
        int previousLevel = Levels.level(xpTotal - rewards.xp());
        List<String> unlockedAvatars = level > previousLevel
                ? repository.avatarsUnlockedBetween(previousLevel, level) : List.of();
        LevelProgress progress = LevelProgress.of(xpTotal, repository.avatarOfLevel(level + 1).orElse(null));
        return new RewardSummary(rewards.xp(), level, rewards.newBadges(), rewards.completedQuests(), unlockedAvatars,
                progress, rewards.highlights(), rewards.streak());
    }

    public LocalDate today() {
        return localDay(clock.instant());
    }

    public LocalDate localDay(Instant at) {
        return LocalDate.ofInstant(at, zone);
    }

    public static LocalDate weekStart(LocalDate day) {
        return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private boolean record(Rewards rewards, long userId, XpType type, String refType, long refId, int points,
                           LocalDate day, Instant at) {
        if (!repository.insertEvent(userId, type, refType, refId, points, day, at)) {
            return false;
        }
        repository.addXp(userId, points);
        rewards.addXp(points);
        return true;
    }

    // QUEST_REWARD events never advance quests, so rewards can't chain.
    private void advanceQuests(Rewards rewards, long userId, XpType type, LocalDate day, Instant at) {
        if (type == XpType.QUEST_REWARD) {
            return;
        }
        for (Quest quest : repository.activeQuests(type)) {
            LocalDate periodStart = "WEEKLY".equals(quest.period()) ? weekStart(day) : day;
            repository.advance(userId, quest, periodStart, at)
                    .filter(GamificationRepository.ProgressStep::completed)
                    .ifPresent(step -> {
                        if (record(rewards, userId, XpType.QUEST_REWARD, REF_QUEST, step.id(), quest.rewardXp(),
                                day, at)) {
                            rewards.addQuest(quest.title());
                        }
                    });
        }
    }
}
