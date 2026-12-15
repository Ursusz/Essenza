package ro.unibuc.essenza.gamification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.Community;
import ro.unibuc.essenza.support.ScanFixture;

/** Notes atlas, scent profile, streaks, weekly hunt, daily guess, helpful votes and friends. */
class EngagementIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Accounts accounts;
    private Community community;
    private ScanFixture scans;

    @BeforeEach
    void setUp() {
        accounts = new Accounts(mvc);
        community = new Community(jdbc);
        scans = new ScanFixture(jdbc);
    }

    @Test
    void scannedNotesAreDiscoveredOnceAndFillTheAtlas() throws Exception {
        Account member = accounts.member();
        long first = perfume("bergamot:TOP", "rose:MIDDLE", "sandalwood:BASE");
        long second = perfume("bergamot:TOP", "vanilla:BASE");

        confirm(member, first)
                .andExpect(jsonPath("$.highlights", hasItem(containsString("Note noi în atlas"))))
                .andExpect(jsonPath("$.newBadges", hasItem("Prima scanare")));
        confirm(member, second)
                .andExpect(jsonPath("$.highlights", hasItem("Notă nouă în atlas: vanilla")));

        mvc.perform(get("/api/v1/me/atlas").with(member.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discovered").value(4))
                .andExpect(jsonPath("$.families[?(@.family == 'CITRUS')].notes[0]", hasItem("bergamot")))
                .andExpect(jsonPath("$.families[?(@.family == 'GOURMAND')].discovered", hasItem(1)));
    }

    @Test
    void scentProfileFollowsTheWardrobeAndScoresTheMatch() throws Exception {
        Account member = accounts.member();
        wardrobe(member, perfume("cedar:BASE", "vetiver:BASE", "sandalwood:BASE"), "OWNED");
        wardrobe(member, perfume("oud:BASE", "patchouli:MIDDLE", "cedar:BASE"), "OWNED");
        long woody = perfume("cedar:BASE", "vetiver:MIDDLE");
        long citrus = perfume("lemon:TOP", "grapefruit:TOP", "bergamot:TOP");

        mvc.perform(get("/api/v1/me/scent-profile").with(member.bearer()))
                .andExpect(jsonPath("$.ready").value(true))
                .andExpect(jsonPath("$.basedOn").value(2))
                .andExpect(jsonPath("$.families[0].family").value("WOODY"))
                .andExpect(jsonPath("$.topNotes[0]").value("cedar"));

        int woodyMatch = match(member, woody);
        int citrusMatch = match(member, citrus);
        assertThat(woodyMatch).isGreaterThan(80);
        assertThat(citrusMatch).isLessThan(20);
        mvc.perform(get("/api/v1/perfumes/{id}/match", woody)).andExpect(status().isUnauthorized());
    }

    @Test
    void theSeventhDayInARowEarnsTheStreakBonusAndBadge() throws Exception {
        Account member = accounts.member();
        Instant now = Instant.now();
        for (int day = 1; day <= 6; day++) {
            community.xp(member.id(), 1, now.minus(Duration.ofDays(day)));
        }

        wardrobe(member, perfume("pear:TOP"), "WISHLIST")
                .andExpect(jsonPath("$.streak").value(7))
                .andExpect(jsonPath("$.highlights", hasItem("Serie de 7 zile la rând! +25 XP")))
                .andExpect(jsonPath("$.newBadges", hasItem("Flacără")));

        mvc.perform(get("/api/v1/me/today").with(member.bearer()))
                .andExpect(jsonPath("$.streak.current").value(7))
                .andExpect(jsonPath("$.streak.activeToday").value(true));
        mvc.perform(get("/api/v1/me/profile").with(member.bearer()))
                .andExpect(jsonPath("$.streak.best").value(7));
    }

    @Test
    void findingAllFiveHuntTargetsEarnsTheHunterBadge() throws Exception {
        for (int i = 0; i < 6; i++) {
            community.popular(perfume("musk:BASE"), 900_000_000 + i);
        }
        Account member = accounts.member();
        JsonNode hunt = JSON.readTree(mvc.perform(get("/api/v1/hunt").with(member.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(hunt.path("targets")).hasSize(5);

        List<Long> targets = new ArrayList<>();
        hunt.path("targets").forEach(t -> targets.add(t.path("perfume").path("id").asLong()));
        JsonNode last = null;
        for (long target : targets) {
            last = JSON.readTree(confirm(member, target).andReturn().getResponse().getContentAsString());
        }
        assertThat(last.path("highlights").toString()).contains("Ai găsit toate țintele săptămânii");
        assertThat(last.path("newBadges").toString()).contains("Vânător");
        mvc.perform(get("/api/v1/hunt").with(member.bearer())).andExpect(jsonPath("$.found").value(5));
    }

    @Test
    void theDailyGuessIsPlayedOnceAndRevealsTheAnswerAfterwards() throws Exception {
        for (int i = 0; i < 4; i++) {
            community.popular(perfume("iris:TOP", "violet:MIDDLE", "amber:BASE"), 800_000_000 + i);
        }
        JsonNode puzzle = JSON.readTree(mvc.perform(get("/api/v1/guess"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.options.length()").value(4))
                .andExpect(jsonPath("$.attempt").doesNotExist())
                .andReturn().getResponse().getContentAsString());
        long option = puzzle.path("options").get(0).path("id").asLong();

        Account member = accounts.member();
        guess(member, option).andExpect(status().isOk())
                .andExpect(jsonPath("$.answer.id").exists())
                .andExpect(jsonPath("$.rewards.xpAwarded").exists());
        mvc.perform(get("/api/v1/guess").with(member.bearer()))
                .andExpect(jsonPath("$.attempt.chosenId").value(option))
                .andExpect(jsonPath("$.attempt.answerId").exists())
                .andExpect(jsonPath("$.stats.played").value(1));
        guess(member, option).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_PLAYED"));
        guess(accounts.member(), 987654321L).andExpect(status().isBadRequest());
    }

    @Test
    void helpfulVotesRewardTheAuthorAndCountOnce() throws Exception {
        Account author = accounts.member();
        Account reader = accounts.member();
        long perfume = perfume("fig:TOP");
        long review = review(author, perfume);
        int before = xp(author);

        mvc.perform(post("/api/v1/reviews/{id}/helpful", review).with(reader.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.helpful").value(1))
                .andExpect(jsonPath("$.voted").value(true));
        assertThat(xp(author)).isEqualTo(before + 2);

        mvc.perform(get("/api/v1/perfumes/{id}/reviews", perfume).with(reader.bearer()))
                .andExpect(jsonPath("$[0].helpful").value(1))
                .andExpect(jsonPath("$[0].votedByMe").value(true));
        mvc.perform(post("/api/v1/reviews/{id}/helpful", review).with(author.bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OWN_REVIEW"));

        mvc.perform(delete("/api/v1/reviews/{id}/helpful", review).with(reader.bearer()))
                .andExpect(jsonPath("$.helpful").value(0));
        mvc.perform(post("/api/v1/reviews/{id}/helpful", review).with(reader.bearer()))
                .andExpect(jsonPath("$.helpful").value(1));
        assertThat(xp(author)).isEqualTo(before + 2);
    }

    @Test
    void followingShowsFriendsActivityAndTheirLeaderboard() throws Exception {
        Account me = accounts.member();
        Account friend = accounts.member();
        long perfume = perfume("plum:TOP");

        mvc.perform(post("/api/v1/users/{id}/follow", friend.id()).with(me.bearer())).andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/users/{id}/follow", me.id()).with(me.bearer())).andExpect(status().isBadRequest());
        review(friend, perfume);

        mvc.perform(get("/api/v1/me/following").with(me.bearer()))
                .andExpect(jsonPath("$[0].id").value(friend.id()))
                .andExpect(jsonPath("$[0].following").value(true));
        mvc.perform(get("/api/v1/me/feed").with(me.bearer()))
                .andExpect(jsonPath("$[0].kind").value("REVIEW"))
                .andExpect(jsonPath("$[0].member.id").value(friend.id()))
                .andExpect(jsonPath("$[0].perfume.id").value(perfume));
        mvc.perform(get("/api/v1/leaderboard").param("period", "WEEK").param("scope", "FRIENDS").with(me.bearer()))
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.entries[0].userId").value(friend.id()))
                .andExpect(jsonPath("$.me.userId").value(me.id()));
        mvc.perform(get("/api/v1/users/{id}", friend.id()).with(me.bearer()))
                .andExpect(jsonPath("$.followers").value(1))
                .andExpect(jsonPath("$.reviews").value(1))
                .andExpect(jsonPath("$.member.following").value(true));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE user_id = ? AND type = 'NEW_FOLLOWER'",
                Integer.class, friend.id())).isEqualTo(1);

        mvc.perform(delete("/api/v1/users/{id}/follow", friend.id()).with(me.bearer())).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/me/following").with(me.bearer())).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/v1/users").param("query", "Test")).andExpect(status().isUnauthorized());
    }

    /** "note:LAYER" pairs. */
    private long perfume(String... notes) {
        long id = community.perfume("Brand " + UUID.randomUUID(), "Perfume " + UUID.randomUUID());
        for (String note : notes) {
            String[] parts = note.split(":");
            community.note(id, parts[0], parts[1]);
        }
        return id;
    }

    private ResultActions confirm(Account member, long perfume) throws Exception {
        UUID scan = scans.withResult(ScanStatus.MATCHED, member.id(), perfume, perfume);
        return mvc.perform(post("/api/v1/scans/{id}/confirm", scan).with(member.bearer())).andExpect(status().isOk());
    }

    private ResultActions wardrobe(Account member, long perfume, String status) throws Exception {
        return mvc.perform(put("/api/v1/wardrobe/{id}", perfume).with(member.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    private ResultActions guess(Account member, long perfume) throws Exception {
        return mvc.perform(post("/api/v1/guess").with(member.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"perfumeId\": " + perfume + "}"));
    }

    private int match(Account member, long perfume) throws Exception {
        return JSON.readTree(mvc.perform(get("/api/v1/perfumes/{id}/match", perfume).with(member.bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("match").asInt();
    }

    private long review(Account author, long perfume) throws Exception {
        String json = "{\"rating\": 4, \"longevity\": 3, \"seasons\": [], \"body\": \"\"}";
        String body = mvc.perform(multipart("/api/v1/perfumes/{id}/reviews", perfume)
                        .file(new MockMultipartFile("review", "", "application/json", json.getBytes(StandardCharsets.UTF_8)))
                        .with(author.bearer()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).path("review").path("id").asLong();
    }

    private int xp(Account member) throws Exception {
        return JSON.readTree(mvc.perform(get("/api/v1/auth/me").with(member.bearer())).andReturn().getResponse()
                .getContentAsString()).path("xpTotal").asInt();
    }
}
