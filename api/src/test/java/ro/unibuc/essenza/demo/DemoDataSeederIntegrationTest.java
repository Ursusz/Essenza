package ro.unibuc.essenza.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.article.service.ArticleService;
import ro.unibuc.essenza.auth.service.AuthService;
import ro.unibuc.essenza.catalog.service.PerfumeCatalogService;
import ro.unibuc.essenza.common.config.EssenzaProperties;
import ro.unibuc.essenza.gamification.service.InfluencerService;
import ro.unibuc.essenza.review.service.ReviewService;
import ro.unibuc.essenza.support.Community;
import ro.unibuc.essenza.wardrobe.service.WardrobeService;

class DemoDataSeederIntegrationTest extends IntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private AuthService auth;
    @Autowired private PerfumeCatalogService catalog;
    @Autowired private ReviewService reviews;
    @Autowired private WardrobeService wardrobe;
    @Autowired private InfluencerService influencers;
    @Autowired private ArticleService articles;
    @Autowired private EssenzaProperties properties;
    @Autowired private Clock clock;

    @Test
    void createsTheDemoCommunityOnce() {
        Community community = new Community(jdbc);
        community.perfume("Dior", "Sauvage");
        community.perfume("Chanel", "Bleu de Chanel");
        community.perfume("Creed", "Aventus");
        community.perfume("Giorgio Armani", "Acqua di Gio");
        community.perfume("Lancome", "La Vie Est Belle");
        community.perfume("Yves Saint Laurent", "Black Opium");
        DemoDataSeeder seeder = new DemoDataSeeder(jdbc, auth, catalog, reviews, wardrobe, influencers, articles,
                properties, clock);

        seeder.run(null);
        seeder.run(null);

        assertThat(count("SELECT count(*) FROM app_user WHERE email LIKE 'demo-%@essenza.local'")).isEqualTo(8);
        assertThat(count("""
                SELECT count(*) FROM review r JOIN app_user u ON u.id = r.user_id WHERE u.email LIKE 'demo-%'
                """)).isEqualTo(6 + 6 + 5 + 4 + 3 + 2 + 2 + 2);
        assertThat(count("SELECT count(*) FROM app_user WHERE email LIKE 'demo-%' AND role = 'INFLUENCER'"))
                .isEqualTo(8);
        assertThat(count("""
                SELECT count(*) FROM article a JOIN app_user u ON u.id = a.author_id WHERE u.email LIKE 'demo-%'
                """)).isEqualTo(2);
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
