package ro.unibuc.essenza.article;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.Community;

/** Influencer articles (F-I02, design report 3.5 and 8.5). */
class ArticleIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Accounts accounts;
    private Community community;
    private Account influencer;
    private List<Long> perfumes;

    @BeforeEach
    void setUp() throws Exception {
        accounts = new Accounts(mvc);
        community = new Community(jdbc);
        influencer = accounts.member();
        community.role(influencer.id(), "INFLUENCER");
        CatalogFixture catalog = new CatalogFixture(jdbc);
        perfumes = List.of(catalog.perfume("A"), catalog.perfume("B"), catalog.perfume("C"), catalog.perfume("D"));
    }

    @Test
    void influencerPublishesSeasonPicksVisibleToEveryone() throws Exception {
        String body = publish(influencer, article("SEASON_PICKS", "\"WINTER\"", perfumes.subList(0, 3)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author.id").value(influencer.id()))
                .andExpect(jsonPath("$.perfumes.length()").value(3))
                .andExpect(jsonPath("$.perfumes[0].id").value(perfumes.get(0)))
                .andExpect(jsonPath("$.mine").value(true))
                .andReturn().getResponse().getContentAsString();
        int id = com.jayway.jsonpath.JsonPath.read(body, "$.id");

        mvc.perform(get("/api/v1/articles/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.season").value("WINTER"))
                .andExpect(jsonPath("$.mine").value(false));
        mvc.perform(get("/api/v1/articles").param("kind", "SEASON_PICKS").param("season", "WINTER"))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].perfumeCount").value(3));
        mvc.perform(get("/api/v1/articles").param("season", "SUMMER"))
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
    }

    @Test
    void membersCannotPublish() throws Exception {
        publish(accounts.member(), article("PERFUME_REVIEW", "null", perfumes.subList(0, 1)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("NOT_INFLUENCER"));
    }

    @Test
    void kindRulesAreChecked() throws Exception {
        publish(influencer, article("SEASON_PICKS", "\"SUMMER\"", perfumes.subList(0, 2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ARTICLE"));
        publish(influencer, article("SEASON_PICKS", "null", perfumes.subList(0, 3)))
                .andExpect(status().isBadRequest());
        publish(influencer, article("PERFUME_REVIEW", "null", perfumes.subList(0, 2)))
                .andExpect(status().isBadRequest());
        publish(influencer, article("PERFUME_REVIEW", "\"SUMMER\"", perfumes.subList(0, 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.season").doesNotExist());
    }

    @Test
    void atMostThreeArticlesADay() throws Exception {
        for (int i = 0; i < 3; i++) {
            publish(influencer, article("PERFUME_REVIEW", "null", perfumes.subList(i, i + 1)))
                    .andExpect(status().isCreated());
        }
        publish(influencer, article("PERFUME_REVIEW", "null", perfumes.subList(3, 4)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ARTICLE_DAILY_LIMIT"));
    }

    @Test
    void onlyTheAuthorEditsOrDeletesEvenAfterLosingTheRole() throws Exception {
        String body = publish(influencer, article("PERFUME_REVIEW", "null", perfumes.subList(0, 1)))
                .andReturn().getResponse().getContentAsString();
        int id = com.jayway.jsonpath.JsonPath.read(body, "$.id");
        community.role(influencer.id(), "MEMBER");

        mvc.perform(put("/api/v1/articles/{id}", id).with(accounts.member().bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(article("PERFUME_REVIEW", "null", perfumes.subList(1, 2))))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/articles/{id}", id).with(influencer.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(article("PERFUME_REVIEW", "null", perfumes.subList(1, 2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfumes[0].id").value(perfumes.get(1)));
        mvc.perform(delete("/api/v1/articles/{id}", id).with(influencer.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/articles/{id}", id)).andExpect(status().isNotFound());
    }

    private ResultActions publish(Account author, String json) throws Exception {
        return mvc.perform(post("/api/v1/articles").with(author.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String article(String kind, String season, List<Long> perfumeIds) {
        String ids = perfumeIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        return "{\"kind\": \"" + kind + "\", \"season\": " + season + ", \"title\": \"Titlu\", "
                + "\"body\": \"Text despre parfumuri.\", \"perfumeIds\": [" + ids + "]}";
    }
}
