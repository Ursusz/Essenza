package ro.unibuc.essenza.wardrobe.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.service.GamificationService;
import ro.unibuc.essenza.gamification.service.Rewards;
import ro.unibuc.essenza.gamification.service.ScentService;
import ro.unibuc.essenza.wardrobe.domain.WardrobeItem;
import ro.unibuc.essenza.wardrobe.domain.WardrobeStatus;
import ro.unibuc.essenza.wardrobe.dto.WardrobeItemView;
import ro.unibuc.essenza.wardrobe.dto.WardrobeUpdateResponse;
import ro.unibuc.essenza.wardrobe.repository.WardrobeItemRepository;

/** The member's wardrobe: Owned, Wishlist, Tested (design report, 8.5). */
@Service
public class WardrobeService {

    private final WardrobeItemRepository items;
    private final PerfumeLookupService perfumes;
    private final GamificationService gamification;
    private final ScentService scent;
    private final Clock clock;

    public WardrobeService(WardrobeItemRepository items, PerfumeLookupService perfumes,
                           GamificationService gamification, ScentService scent, Clock clock) {
        this.scent = scent;
        this.items = items;
        this.perfumes = perfumes;
        this.gamification = gamification;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<WardrobeItemView> list(long userId) {
        List<WardrobeItem> rows = items.findByUserIdOrderByAddedAtDesc(userId);
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(rows.stream().map(WardrobeItem::getPerfumeId).toList());
        return rows.stream()
                .filter(row -> summaries.containsKey(row.getPerfumeId()))
                .map(row -> view(row, summaries.get(row.getPerfumeId())))
                .toList();
    }

    /** Adds the perfume or moves it to another tab; repeating the call never creates duplicates. */
    @Transactional
    public WardrobeUpdateResponse put(long userId, long perfumeId, WardrobeStatus status) {
        PerfumeSummary perfume = perfumes.summaries(Set.of(perfumeId)).get(perfumeId);
        if (perfume == null) {
            throw new NotFoundException("Parfumul", perfumeId);
        }
        Instant now = clock.instant();
        WardrobeItem item = items.findById(new WardrobeItem.Key(userId, perfumeId))
                .orElseGet(() -> new WardrobeItem(userId, perfumeId, status, now));
        item.moveTo(status);
        items.saveAndFlush(item);
        // Only the first addition of a perfume ever earns XP (the event key), moving between tabs never does.
        Rewards rewards = new Rewards();
        gamification.award(rewards, userId, XpType.WARDROBE_ADD, GamificationService.REF_PERFUME, perfumeId, now);
        if (status != WardrobeStatus.WISHLIST) {
            scent.discover(rewards, userId, perfumeId, now);
        }
        gamification.evaluateBadges(rewards, userId, BadgeMetric.WARDROBE_OWNED_COUNT);
        return new WardrobeUpdateResponse(view(item, perfume), rewards.xp(), rewards.newBadges(), rewards.highlights(),
                rewards.streak());
    }

    @Transactional
    public void remove(long userId, long perfumeId) {
        items.deleteById(new WardrobeItem.Key(userId, perfumeId));
    }

    private static WardrobeItemView view(WardrobeItem item, PerfumeSummary perfume) {
        return new WardrobeItemView(perfume, item.getStatus(), item.getAddedAt());
    }
}
