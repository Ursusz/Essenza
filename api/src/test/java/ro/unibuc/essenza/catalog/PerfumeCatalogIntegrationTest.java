package ro.unibuc.essenza.catalog;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.support.Community;

/** S05 Fișa parfumului and S13 Căutare (F-G02, F-G03; design report 3.3 and 8.5). */
class PerfumeCatalogIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private String brand;
    private String name;
    private long perfume;

    @BeforeEach
    void setUp() {
        Community community = new Community(jdbc);
        String tag = UUID.randomUUID().toString().substring(0, 6);
        brand = "Maison" + tag;
        name = "Velvetwood" + tag;
        perfume = community.perfume(brand, name);
        community.note(perfume, "bergamotă", "TOP");
        community.note(perfume, "iasomie", "MIDDLE");
        community.note(perfume, "santal", "BASE");
        jdbc.update("UPDATE perfume SET release_year = 2019 WHERE id = ?", perfume);
    }

    @Test
    void detailHasTheNotesAndEmptyCommunityData() throws Exception {
        mvc.perform(get("/api/v1/perfumes/{id}", perfume))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.brand").value(brand))
                .andExpect(jsonPath("$.releaseYear").value(2019))
                .andExpect(jsonPath("$.ratingCount").value(0))
                .andExpect(jsonPath("$.ratingScore").doesNotExist())
                .andExpect(jsonPath("$.notes.top[0]").value("bergamotă"))
                .andExpect(jsonPath("$.notes.middle[0]").value("iasomie"))
                .andExpect(jsonPath("$.notes.base[0]").value("santal"));
    }

    @Test
    void detailAndSearchCarryTheCatalogRatingNextToTheCommunityScore() throws Exception {
        jdbc.update("UPDATE perfume SET catalog_rating = 4.01, catalog_votes = 154 WHERE id = ?", perfume);

        mvc.perform(get("/api/v1/perfumes/{id}", perfume))
                .andExpect(jsonPath("$.catalogRating").value(4.01))
                .andExpect(jsonPath("$.catalogVotes").value(154))
                .andExpect(jsonPath("$.ratingScore").doesNotExist());
        mvc.perform(get("/api/v1/perfumes").param("query", name.toLowerCase()))
                .andExpect(jsonPath("$[0].catalogRating").value(4.01))
                .andExpect(jsonPath("$[0].catalogVotes").value(154));
    }

    @Test
    void withoutReviewsTheSearchRanksTheMostVotedInTheCatalogFirst() throws Exception {
        // Names whose only difference shares no trigram with the query, so the text similarity ties;
        // the obscure one has the lower id.
        String tag = UUID.randomUUID().toString().substring(0, 6);
        String house = "Atelier" + tag;
        long obscure = new Community(jdbc).perfume(house, "Nuit " + tag + " X");
        long popular = new Community(jdbc).perfume(house, "Nuit " + tag + " Y");
        jdbc.update("UPDATE perfume SET catalog_votes = 12 WHERE id = ?", obscure);
        jdbc.update("UPDATE perfume SET catalog_votes = 9000 WHERE id = ?", popular);

        mvc.perform(get("/api/v1/perfumes").param("query", house))
                .andExpect(jsonPath("$[0].id").value(popular))
                .andExpect(jsonPath("$[1].id").value(obscure));
    }

    @Test
    void unknownPerfumeIsNotFound() throws Exception {
        mvc.perform(get("/api/v1/perfumes/{id}", 987654321L)).andExpect(status().isNotFound());
    }

    @Test
    void searchFindsByNameByBrandAndNameAndWithATypo() throws Exception {
        mvc.perform(get("/api/v1/perfumes").param("query", name.toLowerCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(perfume));
        mvc.perform(get("/api/v1/perfumes").param("query", brand + " " + name))
                .andExpect(jsonPath("$[0].id").value(perfume));
        mvc.perform(get("/api/v1/perfumes").param("query", brand))
                .andExpect(jsonPath("$[*].id", hasItem((int) perfume)));
        String typo = name.substring(0, 4) + name.substring(5);
        mvc.perform(get("/api/v1/perfumes").param("query", typo))
                .andExpect(jsonPath("$[*].id", hasItem((int) perfume)));
    }

    @Test
    void tooShortQueryReturnsNothing() throws Exception {
        mvc.perform(get("/api/v1/perfumes").param("query", " v "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void perfumeWithoutCatalogImageHasNoImage() throws Exception {
        mvc.perform(get("/api/v1/perfumes/{id}/image", perfume)).andExpect(status().isNotFound());
    }
}
