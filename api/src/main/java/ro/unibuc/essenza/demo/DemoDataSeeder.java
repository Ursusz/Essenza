package ro.unibuc.essenza.demo;

import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.article.domain.ArticleKind;
import ro.unibuc.essenza.article.dto.ArticleRequest;
import ro.unibuc.essenza.article.service.ArticleService;
import ro.unibuc.essenza.auth.dto.RegisterRequest;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.catalog.domain.Season;
import ro.unibuc.essenza.catalog.dto.PerfumeSummary;
import ro.unibuc.essenza.catalog.service.PerfumeCatalogService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.service.InfluencerService;
import ro.unibuc.essenza.review.dto.NewReviewRequest;
import ro.unibuc.essenza.review.service.ReviewService;
import ro.unibuc.essenza.wardrobe.domain.WardrobeStatus;
import ro.unibuc.essenza.wardrobe.service.WardrobeService;

/**
 * Demo community on top of the ingested catalog (DEMO_SEED=true): members with reviews and
 * wardrobes, so the perfume pages, the leaderboard and the influencer features have data. Goes
 * through the services, so scores, XP and badges are computed as for real users. Runs once.
 */
@Component
@ConditionalOnProperty(prefix = "essenza.demo", name = "seed", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    static final String PASSWORD = "essenza-demo";
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final String[] MEMBERS = {"Andreea", "Mihai", "Ioana", "Radu", "Elena", "Vlad", "Ana", "Tudor"};

    private static final String[] PERFUMES = {
        "Dior Sauvage", "Bleu de Chanel", "Creed Aventus", "Acqua di Gio", "La Vie Est Belle", "Black Opium",
        "Good Girl", "Light Blue", "Versace Eros", "1 Million", "Le Male", "Coco Mademoiselle", "J'adore",
        "Baccarat Rouge 540", "Libre", "Terre d'Hermes", "Invictus", "Flowerbomb", "Chanel No 5", "Si Armani"};

    private static final String[] OPENINGS = {
        "Deschiderea este proaspătă și luminoasă, ",
        "Primele minute sunt destul de intense, ",
        "Pe piele pornește dulce și cald, ",
        "Începe citric și foarte curat, ",
        "Prima impresie e elegantă și discretă, "};

    private static final String[] MIDDLES = {
        "apoi se așază într-o notă lemnoasă care ține toată ziua. ",
        "după o oră devine mai pudrat și mai apropiat de piele. ",
        "iar fondul ambrat se simte până seara. ",
        "dar se estompează destul de repede la birou. ",
        "cu o dâră care se simte bine și la câțiva pași. "};

    private static final String[] ENDINGS = {
        "Am primit multe complimente.",
        "Merită testat înainte de cumpărare.",
        "Raport calitate-preț foarte bun.",
        "Îl port mai ales seara.",
        "Nu e pentru oricine, dar mie îmi place mult."};

    private final JdbcTemplate jdbc;
    private final AuthService auth;
    private final PerfumeCatalogService catalog;
    private final ReviewService reviews;
    private final WardrobeService wardrobe;
    private final InfluencerService influencers;
    private final ArticleService articles;
    private final EssenzaProperties properties;
    private final Clock clock;

    public DemoDataSeeder(JdbcTemplate jdbc, AuthService auth, PerfumeCatalogService catalog, ReviewService reviews,
                          WardrobeService wardrobe, InfluencerService influencers, ArticleService articles,
                          EssenzaProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.auth = auth;
        this.catalog = catalog;
        this.reviews = reviews;
        this.wardrobe = wardrobe;
        this.influencers = influencers;
        this.articles = articles;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer existing = jdbc.queryForObject(
                "SELECT count(*) FROM app_user WHERE email LIKE 'demo-%@essenza.local'", Integer.class);
        if (existing != null && existing > 0) {
            log.info("Demo data already present, skipping");
            return;
        }
        List<Long> perfumes = pickPerfumes();
        if (perfumes.size() < 6) {
            log.warn("Demo data skipped: the catalog is empty, run the ingest job first");
            return;
        }
        Random random = new Random(2026);
        List<Long> members = new ArrayList<>();
        for (String name : MEMBERS) {
            String email = "demo-" + name.toLowerCase() + "@essenza.local";
            members.add(auth.register(new RegisterRequest(email, PASSWORD, name)).user().id());
        }
        // The first members are the most active, so they lead the ranking.
        for (int m = 0; m < members.size(); m++) {
            int count = Math.min(Math.max(2, 7 - m), perfumes.size());
            for (int k = 0; k < count; k++) {
                long perfumeId = perfumes.get((m * 3 + k) % perfumes.size());
                reviews.create(members.get(m), perfumeId, review(random), null);
            }
            for (int k = 0; k < 3; k++) {
                long perfumeId = perfumes.get((m * 5 + k + 2) % perfumes.size());
                wardrobe.put(members.get(m), perfumeId, WardrobeStatus.values()[(m + k) % 3]);
            }
        }
        influencers.run(YearMonth.now(clock.withZone(properties.timezone())));
        articles.publish(members.get(0), new ArticleRequest(ArticleKind.SEASON_PICKS, Season.WINTER,
                "Parfumurile mele preferate pentru iarnă",
                "Când se răcește vremea caut parfumuri mai calde, cu vanilie, ambră și lemn. "
                        + "Acestea sunt cele pe care le port cel mai des în sezonul rece și care țin bine pe haine.",
                perfumes.subList(0, 4)));
        articles.publish(members.get(1), new ArticleRequest(ArticleKind.PERFUME_REVIEW, null,
                "De ce merită testat acest parfum",
                "L-am purtat două săptămâni, la birou și seara. Proiecția este moderată, iar longevitatea "
                        + "trece de opt ore pe piele. Recomand să îl testați pe piele, nu doar pe blotter.",
                List.of(perfumes.get(1))));
        log.info("Demo data created: {} members (e-mail demo-<name>@essenza.local, password {})",
                members.size(), PASSWORD);
    }

    private List<Long> pickPerfumes() {
        Set<Long> ids = new LinkedHashSet<>();
        for (String query : PERFUMES) {
            catalog.search(query).stream().findFirst().map(PerfumeSummary::id).ifPresent(ids::add);
        }
        return List.copyOf(ids);
    }

    private static NewReviewRequest review(Random random) {
        List<Season> seasons = new ArrayList<>();
        for (Season season : Season.values()) {
            if (random.nextInt(3) == 0) {
                seasons.add(season);
            }
        }
        if (seasons.isEmpty()) {
            seasons.add(Season.values()[random.nextInt(4)]);
        }
        String body = OPENINGS[random.nextInt(OPENINGS.length)] + MIDDLES[random.nextInt(MIDDLES.length)]
                + ENDINGS[random.nextInt(ENDINGS.length)];
        return new NewReviewRequest(3 + random.nextInt(3), 2 + random.nextInt(4), seasons, body);
    }
}
