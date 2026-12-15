package ro.unibuc.essenza.review.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.auth.dto.UserCard;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.catalog.service.PerfumeRatingService;
import ro.unibuc.essenza.common.config.ApiPaths;
import ro.unibuc.essenza.common.domain.ContentStatus;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;
import ro.unibuc.essenza.gamification.domain.BadgeMetric;
import ro.unibuc.essenza.gamification.domain.Levels;
import ro.unibuc.essenza.gamification.domain.XpType;
import ro.unibuc.essenza.gamification.dto.RewardSummary;
import ro.unibuc.essenza.gamification.service.GamificationService;
import ro.unibuc.essenza.gamification.service.Rewards;
import ro.unibuc.essenza.gamification.service.ScentService;
import ro.unibuc.essenza.review.repository.ReviewVoteRepository;
import ro.unibuc.essenza.review.domain.Review;
import ro.unibuc.essenza.review.dto.NewReviewRequest;
import ro.unibuc.essenza.review.dto.ReviewAuthor;
import ro.unibuc.essenza.review.dto.ReviewCreated;
import ro.unibuc.essenza.review.dto.ReviewView;
import ro.unibuc.essenza.review.dto.VoteView;
import ro.unibuc.essenza.review.repository.ReviewRepository;
import ro.unibuc.essenza.scan.service.PhotoStorage;
import ro.unibuc.essenza.scan.service.PhotoValidator;
import ro.unibuc.essenza.scan.service.ScanLookupService;

/** Reviews (F-G03, F-M04, F-I01; design report 3.3, 3.5 and 8.3). */
@Service
public class ReviewService {

    static final Duration AFTER_SCAN_WINDOW = Duration.ofHours(24);
    private static final String REF_VOTE = "REVIEW_VOTE";
    // ref_id of a vote: review id * VOTE_SPAN + voter id.
    private static final long VOTE_SPAN = 100_000_000L;
    private static final String REVIEW_PHOTOS = "reviews/";

    private final ReviewRepository reviews;
    private final PerfumeLookupService perfumes;
    private final PerfumeRatingService ratings;
    private final AuthService auth;
    private final GamificationService gamification;
    private final ScanLookupService scans;
    private final PhotoValidator photoValidator;
    private final PhotoStorage storage;
    private final ScentService scent;
    private final ReviewVoteRepository votes;
    private final Clock clock;

    public ReviewService(ReviewRepository reviews, PerfumeLookupService perfumes, PerfumeRatingService ratings,
                         AuthService auth, GamificationService gamification, ScanLookupService scans,
                         PhotoValidator photoValidator, PhotoStorage storage, ScentService scent,
                         ReviewVoteRepository votes, Clock clock) {
        this.scent = scent;
        this.votes = votes;
        this.reviews = reviews;
        this.perfumes = perfumes;
        this.ratings = ratings;
        this.auth = auth;
        this.gamification = gamification;
        this.scans = scans;
        this.photoValidator = photoValidator;
        this.storage = storage;
        this.clock = clock;
    }

    /**
     * Influencers' reviews first, then the others; in each group the most helpful first, then the newest.
     * The season filter applies to both groups.
     */
    @Transactional(readOnly = true)
    public List<ReviewView> list(long perfumeId, Season season, Long viewerId) {
        requirePerfume(perfumeId);
        List<Review> rows = reviews.findByPerfumeIdAndStatusOrderByCreatedAtDesc(perfumeId, ContentStatus.VISIBLE)
                .stream()
                .filter(r -> season == null || r.getSeasons().contains(season.name()))
                .toList();
        Map<Long, UserCard> authors = auth.cards(rows.stream().map(Review::getUserId).distinct().toList());
        List<Long> ids = rows.stream().map(Review::getId).toList();
        Map<Long, Integer> helpful = votes.counts(ids);
        Set<Long> voted = viewerId == null ? Set.of() : votes.votedBy(viewerId, ids);
        return rows.stream()
                .map(r -> view(r, authors.get(r.getUserId()))
                        .withVotes(helpful.getOrDefault(r.getId(), 0), voted.contains(r.getId())))
                .sorted(Comparator.comparing((ReviewView v) -> !v.author().influencer())
                        .thenComparing(Comparator.comparingInt(ReviewView::helpful).reversed()))
                .toList();
    }

    /**
     * "Utilă": the author earns 2 XP per vote (at most 20 a day; voting again after taking the vote back
     * earns nothing), and the HELPFUL badges. Members can't vote their own reviews.
     */
    @Transactional
    public VoteView vote(long userId, long reviewId, boolean helpful) {
        Review review = reviews.findById(reviewId)
                .filter(r -> r.getStatus() == ContentStatus.VISIBLE)
                .orElseThrow(() -> new NotFoundException("Recenzia", reviewId));
        if (review.getUserId() == userId) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OWN_REVIEW", "Nu îți poți vota propria recenzie.");
        }
        Instant now = clock.instant();
        if (!helpful) {
            votes.remove(reviewId, userId);
        } else if (votes.add(reviewId, userId, now)) {
            Rewards rewards = new Rewards();
            gamification.award(rewards, review.getUserId(), XpType.HELPFUL_VOTE, REF_VOTE,
                    reviewId * VOTE_SPAN + userId, now);
            gamification.evaluateBadges(rewards, review.getUserId(), BadgeMetric.HELPFUL_VOTES);
        }
        return new VoteView(reviewId, votes.count(reviewId), helpful);
    }

    /**
     * One transaction: the review, the perfume's aggregates, the XP (with the text, photo and
     * "from shelf to review" bonuses) and the badges. A second review of the same perfume is 409.
     */
    @Transactional
    public ReviewCreated create(long userId, long perfumeId, NewReviewRequest request, byte[] photo) {
        requirePerfume(perfumeId);
        if (reviews.existsByUserIdAndPerfumeId(userId, perfumeId)) {
            throw alreadyReviewed();
        }
        PhotoValidator.ValidPhoto validPhoto = photo == null ? null : photoValidator.validate(photo);
        Instant now = clock.instant();
        String body = request.trimmedBody();
        Review review = new Review(userId, perfumeId, request.rating(), request.longevity(),
                request.seasonsOrEmpty().stream().map(Enum::name).toList(), body, now);
        try {
            review = reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException concurrent) {
            throw alreadyReviewed();
        }
        if (validPhoto != null) {
            String key = REVIEW_PHOTOS + UUID.randomUUID();
            storage.put(key, photo, validPhoto.format().contentType());
            review.attachPhoto(key);
        }
        ratings.recompute(perfumeId);

        Rewards rewards = new Rewards();
        String ref = GamificationService.REF_PERFUME;
        if (gamification.award(rewards, userId, XpType.REVIEW_BASE, ref, perfumeId, now)) {
            if (body != null && body.length() >= NewReviewRequest.BONUS_TEXT_LENGTH) {
                gamification.award(rewards, userId, XpType.REVIEW_TEXT, ref, perfumeId, now);
            }
            if (validPhoto != null) {
                gamification.award(rewards, userId, XpType.REVIEW_PHOTO, ref, perfumeId, now);
            }
            if (scans.confirmedSince(userId, perfumeId, now.minus(AFTER_SCAN_WINDOW))) {
                gamification.award(rewards, userId, XpType.REVIEW_AFTER_SCAN, ref, perfumeId, now);
            }
        }
        scent.discover(rewards, userId, perfumeId, now);
        gamification.evaluateBadges(rewards, userId, BadgeMetric.REVIEW_COUNT);
        RewardSummary summary = gamification.summary(rewards, userId);
        UserCard author = auth.cards(Set.of(userId)).get(userId);
        return new ReviewCreated(view(review, author), summary.xpAwarded(), summary.level(), summary.newBadges(),
                summary.completedQuests(), summary.unlockedAvatars(), summary.progress(), summary.highlights(),
                summary.streak());
    }

    @Transactional(readOnly = true)
    public Optional<PhotoStorage.StoredObject> photo(long reviewId) {
        return reviews.findById(reviewId)
                .filter(r -> r.getStatus() == ContentStatus.VISIBLE && r.getPhotoKey() != null)
                .flatMap(r -> storage.get(r.getPhotoKey()));
    }

    // Moderation (F-A01): hiding a review also takes it out of the perfume's score.

    @Transactional
    public void moderate(long reviewId, ContentStatus status) {
        Review review = reviews.findById(reviewId).orElseThrow(() -> new NotFoundException("Recenzia", reviewId));
        review.moderate(status, clock.instant());
        reviews.flush();
        ratings.recompute(review.getPerfumeId());
    }

    @Transactional(readOnly = true)
    public Map<Long, ReviewView> views(Collection<Long> ids) {
        List<Review> rows = reviews.findAllById(ids);
        Map<Long, UserCard> authors = auth.cards(rows.stream().map(Review::getUserId).distinct().toList());
        return rows.stream().collect(java.util.stream.Collectors.toMap(Review::getId,
                r -> view(r, authors.get(r.getUserId()))));
    }

    @Transactional(readOnly = true)
    public List<ReviewView> hidden() {
        List<Review> rows = reviews.findTop50ByStatusOrderByCreatedAtDesc(ContentStatus.HIDDEN);
        Map<Long, UserCard> authors = auth.cards(rows.stream().map(Review::getUserId).distinct().toList());
        return rows.stream().map(r -> view(r, authors.get(r.getUserId()))).toList();
    }

    private void requirePerfume(long perfumeId) {
        if (perfumes.summaries(Set.of(perfumeId)).isEmpty()) {
            throw new NotFoundException("Parfumul", perfumeId);
        }
    }

    private static ReviewView view(Review review, UserCard author) {
        ReviewAuthor reviewAuthor = author == null
                ? new ReviewAuthor(review.getUserId(), "Utilizator", null, false, null)
                : new ReviewAuthor(author.id(), author.displayName(), Levels.level(author.xpTotal()), author.influencer(),
                        author.avatar());
        String photoUrl = review.getPhotoKey() == null ? null
                : ApiPaths.PUBLIC_V1 + "/reviews/" + review.getId() + "/photo";
        return new ReviewView(review.getId(), review.getPerfumeId(), reviewAuthor, review.getRating(),
                review.getLongevity(), review.getSeasons(), review.getBody(), photoUrl, review.getStatus(),
                review.getCreatedAt(), 0, false);
    }

    private static ApiException alreadyReviewed() {
        return new ApiException(HttpStatus.CONFLICT, "REVIEW_EXISTS", "Ai scris deja o recenzie pentru acest parfum.");
    }
}
