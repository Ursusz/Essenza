package ro.unibuc.essenza.article.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.unibuc.essenza.article.domain.Article;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.article.dto.ArticleAuthor;
import ro.unibuc.essenza.article.dto.ArticleCard;
import ro.unibuc.essenza.article.dto.ArticleRequest;
import ro.unibuc.essenza.article.dto.ArticleView;
import ro.unibuc.essenza.article.repository.ArticlePerfumeRepository;
import ro.unibuc.essenza.article.repository.ArticleRepository;
import ro.unibuc.essenza.auth.domain.Role;
import ro.unibuc.essenza.auth.dto.UserCard;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeLookupService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.common.domain.ContentStatus;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.common.exception.NotFoundException;

/**
 * Influencer articles (F-I02, design report 3.5 and 8.5). Publishing needs the INFLUENCER role at
 * the time of the request; editing and deleting only need to be the author. Articles earn no XP.
 */
@Service
public class ArticleService {

    static final int MIN_PICKS = 3;
    static final int MAX_PICKS = 10;
    private static final int EXCERPT = 160;

    private final ArticleRepository articles;
    private final ArticlePerfumeRepository articlePerfumes;
    private final PerfumeLookupService perfumes;
    private final AuthService auth;
    private final ArticleProperties properties;
    private final ZoneId zone;
    private final Clock clock;

    public ArticleService(ArticleRepository articles, ArticlePerfumeRepository articlePerfumes,
                          PerfumeLookupService perfumes, AuthService auth, ArticleProperties properties,
                          EssenzaProperties essenza, Clock clock) {
        this.articles = articles;
        this.articlePerfumes = articlePerfumes;
        this.perfumes = perfumes;
        this.auth = auth;
        this.properties = properties;
        this.zone = essenza.timezone();
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ArticleCard> list(ArticleKind kind, Season season) {
        List<Article> rows = articles.findTop50ByStatusOrderByCreatedAtDesc(ContentStatus.VISIBLE).stream()
                .filter(a -> kind == null || a.getKind() == kind)
                .filter(a -> season == null || a.getSeason() == season)
                .toList();
        return cards(rows);
    }

    @Transactional(readOnly = true)
    public ArticleView get(long id, Long viewerId) {
        Article article = find(id);
        boolean mine = viewerId != null && viewerId == article.getAuthorId();
        if (article.getStatus() == ContentStatus.HIDDEN && !mine && !isAdmin(viewerId)) {
            throw new NotFoundException("Articolul", id);
        }
        return view(article, mine);
    }

    @Transactional
    public ArticleView publish(long authorId, ArticleRequest request) {
        if (auth.role(authorId) != Role.INFLUENCER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_INFLUENCER", "Doar influencerii pot publica articole.");
        }
        Instant now = clock.instant();
        Instant dayStart = LocalDate.ofInstant(now, zone).atStartOfDay(zone).toInstant();
        if (articles.countByAuthorIdAndCreatedAtGreaterThanEqual(authorId, dayStart) >= properties.dailyLimit()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "ARTICLE_DAILY_LIMIT",
                    "Poți publica cel mult " + properties.dailyLimit() + " articole pe zi.");
        }
        Article article = new Article(authorId, now);
        return save(article, request, now);
    }

    @Transactional
    public ArticleView update(long authorId, long id, ArticleRequest request) {
        Article article = ownArticle(authorId, id);
        return save(article, request, clock.instant());
    }

    @Transactional
    public void delete(long authorId, long id) {
        articles.delete(ownArticle(authorId, id));
    }

    // Moderation (F-A02).

    @Transactional
    public void moderate(long id, ContentStatus status) {
        find(id).moderate(status, clock.instant());
    }

    @Transactional(readOnly = true)
    public Map<Long, ArticleCard> cards(Collection<Long> ids) {
        return cards(articles.findAllById(ids)).stream().collect(Collectors.toMap(ArticleCard::id, c -> c));
    }

    @Transactional(readOnly = true)
    public boolean visible(long id) {
        return articles.findById(id).filter(a -> a.getStatus() == ContentStatus.VISIBLE).isPresent();
    }

    @Transactional(readOnly = true)
    public List<ArticleCard> hidden() {
        return cards(articles.findTop50ByStatusOrderByCreatedAtDesc(ContentStatus.HIDDEN));
    }

    private ArticleView save(Article article, ArticleRequest request, Instant now) {
        List<Long> perfumeIds = request.perfumeIds().stream().distinct().toList();
        Season season = request.kind() == ArticleKind.SEASON_PICKS ? request.season() : null;
        if (request.kind() == ArticleKind.SEASON_PICKS) {
            if (season == null) {
                throw invalid("Alege sezonul recomandărilor.");
            }
            if (perfumeIds.size() < MIN_PICKS || perfumeIds.size() > MAX_PICKS) {
                throw invalid("Recomandările pe sezon au între " + MIN_PICKS + " și " + MAX_PICKS + " parfumuri.");
            }
        } else if (perfumeIds.size() != 1) {
            throw invalid("Prezentarea unui parfum are exact un parfum.");
        }
        if (perfumes.summaries(perfumeIds).size() != perfumeIds.size()) {
            throw invalid("Unul dintre parfumurile alese nu există.");
        }
        article.write(request.kind(), season, request.title().trim(), request.body().trim(), now);
        article = articles.saveAndFlush(article);
        articlePerfumes.replace(article.getId(), perfumeIds);
        return view(article, true);
    }

    private Article ownArticle(long authorId, long id) {
        Article article = find(id);
        if (article.getAuthorId() != authorId) {
            throw new ApiException(HttpStatus.FORBIDDEN, "NOT_AUTHOR", "Doar autorul poate modifica articolul.");
        }
        return article;
    }

    private Article find(long id) {
        return articles.findById(id).orElseThrow(() -> new NotFoundException("Articolul", id));
    }

    private boolean isAdmin(Long userId) {
        return userId != null && auth.cards(List.of(userId)).values().stream().anyMatch(u -> u.role() == Role.ADMIN);
    }

    private ArticleView view(Article article, boolean mine) {
        List<Long> ids = articlePerfumes.perfumes(article.getId());
        Map<Long, PerfumeSummary> summaries = perfumes.summaries(ids);
        List<PerfumeSummary> ordered = ids.stream().filter(summaries::containsKey).map(summaries::get).toList();
        UserCard author = auth.cards(List.of(article.getAuthorId())).get(article.getAuthorId());
        return new ArticleView(article.getId(), article.getKind(), article.getSeason(), article.getTitle(),
                article.getBody(), author(article.getAuthorId(), author), ordered, article.getStatus(),
                article.getCreatedAt(), article.getUpdatedAt(), mine);
    }

    private List<ArticleCard> cards(List<Article> rows) {
        List<Long> ids = rows.stream().map(Article::getId).toList();
        Map<Long, Integer> counts = articlePerfumes.counts(ids);
        Map<Long, UserCard> authors = auth.cards(rows.stream().map(Article::getAuthorId).distinct().toList());
        return rows.stream().map(a -> new ArticleCard(a.getId(), a.getKind(), a.getSeason(), a.getTitle(),
                excerpt(a.getBody()), author(a.getAuthorId(), authors.get(a.getAuthorId())),
                counts.getOrDefault(a.getId(), 0), a.getCreatedAt())).toList();
    }

    private static ArticleAuthor author(long id, UserCard card) {
        return card == null ? new ArticleAuthor(id, "Utilizator", false)
                : new ArticleAuthor(card.id(), card.displayName(), card.influencer());
    }

    private static String excerpt(String body) {
        String flat = body.replaceAll("\\s+", " ").trim();
        return flat.length() <= EXCERPT ? flat : flat.substring(0, EXCERPT).trim() + "…";
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_ARTICLE", message);
    }
}
