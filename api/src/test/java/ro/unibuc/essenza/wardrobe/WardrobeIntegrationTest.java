package ro.unibuc.essenza.wardrobe;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** The member's wardrobe (design report, 8.5; component Implementare 14). */
class WardrobeIntegrationTest extends IntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Account member;
    private long sauvage;
    private long bleu;

    @BeforeEach
    void setUp() throws Exception {
        member = new Accounts(mvc).member();
        CatalogFixture catalog = new CatalogFixture(jdbc);
        sauvage = catalog.perfume("Sauvage");
        bleu = catalog.perfume("Bleu");
    }

    @Test
    void addsAPerfumeWithItsCard() throws Exception {
        putItem(member, sauvage, "WISHLIST")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.item.perfume.id").value(sauvage))
                .andExpect(jsonPath("$.item.perfume.name").value("Sauvage"))
                .andExpect(jsonPath("$.item.status").value("WISHLIST"))
                .andExpect(jsonPath("$.item.addedAt").isNotEmpty())
                .andExpect(jsonPath("$.xpAwarded").value(5));

        mvc.perform(get("/api/v1/wardrobe").with(member.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].perfume.id").value(sauvage));
    }

    @Test
    void repeatingPutMovesInsteadOfDuplicating() throws Exception {
        putItem(member, sauvage, "WISHLIST");
        putItem(member, sauvage, "OWNED").andExpect(jsonPath("$.item.status").value("OWNED"));
        putItem(member, sauvage, "OWNED").andExpect(status().isOk());

        mvc.perform(get("/api/v1/wardrobe").with(member.bearer()))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("OWNED"));
    }

    @Test
    void listsNewestFirst() throws Exception {
        putItem(member, sauvage, "OWNED");
        putItem(member, bleu, "TESTED");

        mvc.perform(get("/api/v1/wardrobe").with(member.bearer()))
                .andExpect(jsonPath("$[0].perfume.id").value(bleu))
                .andExpect(jsonPath("$[1].perfume.id").value(sauvage));
    }

    @Test
    void removeIsIdempotent() throws Exception {
        putItem(member, sauvage, "OWNED");

        mvc.perform(delete("/api/v1/wardrobe/" + sauvage).with(member.bearer())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/wardrobe/" + sauvage).with(member.bearer())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/wardrobe").with(member.bearer())).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void eachMemberSeesOnlyTheirWardrobe() throws Exception {
        Account other = new Accounts(mvc).member();
        putItem(member, sauvage, "OWNED");

        mvc.perform(get("/api/v1/wardrobe").with(other.bearer())).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unknownPerfumeIsNotFound() throws Exception {
        putItem(member, 999_999_999L, "OWNED").andExpect(status().isNotFound());
    }

    @Test
    void invalidStatusIsBadRequest() throws Exception {
        mvc.perform(put("/api/v1/wardrobe/" + sauvage).with(member.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"FAVORITE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/wardrobe/" + sauvage).with(member.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void visitorsAreUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/wardrobe")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/wardrobe/" + sauvage)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"OWNED\"}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions putItem(Account account, long perfumeId, String status) throws Exception {
        return mvc.perform(put("/api/v1/wardrobe/" + perfumeId).with(account.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"" + status + "\"}"));
    }
}
