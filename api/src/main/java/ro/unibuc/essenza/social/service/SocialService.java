package ro.unibuc.essenza.social.service;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.social.dto.Activity;
import ro.unibuc.essenza.social.dto.MemberCard;
import ro.unibuc.essenza.social.dto.MemberProfile;
import ro.unibuc.essenza.social.event.UserFollowed;
import ro.unibuc.essenza.social.repository.SocialRepository;
import ro.unibuc.essenza.social.repository.SocialRepository.ActivityRow;

/** Following other members: search, follow lists, public profiles and the friends' activity. */
@Service
public class SocialService {

    static final int SEARCH_LIMIT = 20;
    static final int FEED_LIMIT = 50;
    static final Duration FEED_WINDOW = Duration.ofDays(30);

    private final SocialRepository social;
    private final PerfumeLookupService perfumes;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public SocialService(SocialRepository social, PerfumeLookupService perfumes, ApplicationEventPublisher events,
                         Clock clock) {
        this.social = social;
        this.perfumes = perfumes;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<MemberCard> search(long viewerId, String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            return List.of();
        }
        String pattern = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return social.search(viewerId, pattern, SEARCH_LIMIT);
    }

    @Transactional
    public void follow(long followerId, long followeeId) {
        if (followerId == followeeId) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FOLLOW_SELF", "Nu te poți urmări pe tine.");
        }
        MemberCard followee = social.card(followerId, followeeId)
                .orElseThrow(() -> new NotFoundException("Utilizatorul", followeeId));
        if (social.follow(followerId, followee.id(), clock.instant())) {
            String name = social.card(followerId, followerId).map(MemberCard::displayName).orElse("Cineva");
            events.publishEvent(new UserFollowed(followerId, name, followeeId));
        }
    }

    @Transactional
    public void unfollow(long followerId, long followeeId) {
        social.unfollow(followerId, followeeId);
    }

    @Transactional(readOnly = true)
    public List<MemberCard> following(long userId) {
        return social.cards(userId, social.followees(userId));
    }

    @Transactional(readOnly = true)
    public List<Activity> feed(long userId) {
        return activities(userId, social.followees(userId));
    }

    @Transactional(readOnly = true)
    public MemberProfile profile(long viewerId, long userId) {
        MemberCard card = social.card(viewerId, userId).orElseThrow(() -> new NotFoundException("Utilizatorul", userId));
        return new MemberProfile(card,
                social.count("SELECT xp_total FROM app_user WHERE id = ?", userId),
                social.count("SELECT count(*) FROM review WHERE user_id = ? AND status = 'VISIBLE'", userId),
                social.count("SELECT count(*) FROM scan WHERE user_id = ? AND status = 'CONFIRMED'", userId),
                social.count("SELECT count(*) FROM wardrobe_item WHERE user_id = ?", userId),
                social.count("SELECT count(*) FROM user_badge WHERE user_id = ?", userId),
                social.followers(userId), social.following(userId), viewerId == userId,
                activities(viewerId, List.of(userId)).stream().limit(10).toList());
    }

    private List<Activity> activities(long viewerId, List<Long> userIds) {
        List<ActivityRow> rows = social.activity(userIds, clock.instant().minus(FEED_WINDOW), FEED_LIMIT);
        Map<Long, MemberCard> members = social.cards(viewerId, rows.stream().map(ActivityRow::userId).distinct().toList())
                .stream().collect(Collectors.toMap(MemberCard::id, Function.identity()));
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(rows.stream().map(ActivityRow::perfumeId).distinct().toList());
        List<Activity> list = new ArrayList<>();
        for (ActivityRow row : rows) {
            if (members.containsKey(row.userId()) && summaries.containsKey(row.perfumeId())) {
                list.add(new Activity(row.kind(), members.get(row.userId()), summaries.get(row.perfumeId()),
                        row.rating(), row.at()));
            }
        }
        return list;
    }
}
