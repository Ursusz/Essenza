package ro.unibuc.essenza.gamification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ro.unibuc.essenza.IntegrationTest;
import ro.unibuc.essenza.gamification.service.InfluencerService;
import ro.unibuc.essenza.scan.domain.ScanStatus;
import ro.unibuc.essenza.support.Accounts;
import ro.unibuc.essenza.support.Accounts.Account;
import ro.unibuc.essenza.support.CatalogFixture;
import ro.unibuc.essenza.support.Community;
import ro.unibuc.essenza.support.ScanFixture;

/** XP, badges, quests, leaderboards and influencers (design report 3.5 and 8.6). */
class GamificationIntegrationTest extends IntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private InfluencerService influencers;

    private Accounts accounts;
    private Community community;
    private CatalogFixture catalog;
    private ScanFixture scans;

    @BeforeEach
    void setUp() {
        accounts = new Accounts(mvc);
        community = new Community(jdbc);
        catalog = new CatalogFixture(jdbc);
        scans = new ScanFixture(jdbc);
    }

    @Test
    void confirmingAScanEarnsXpTheFirstScanBadgeAndQuestProgress() throws Exception {
        Account member = accounts.member();
        long perfume = catalog.perfume("Scanned");

        // 5 for the scan and 5 for the "Prima scanare a zilei" quest.
        confirm(member, perfume)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xpAwarded").value(10))
                .andExpect(jsonPath("$.completedQuests", contains("Prima scanare a zilei")))
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.newBadges", contains("Prima scanare")))
                .andExpect(jsonPath("$.unlockedAvatars", contains("Trandafir")))
                .andExpect(jsonPath("$.progress.level").value(2))
                .andExpect(jsonPath("$.progress.xp").value(10))
                .andExpect(jsonPath("$.progress.levelXp").value(5))
                .andExpect(jsonPath("$.progress.nextLevelXp").value(25))
                .andExpect(jsonPath("$.progress.scansToNextLevel").value(3))
                .andExpect(jsonPath("$.progress.nextAvatar").value("Floare de cireș"));

        // Same perfume, same day: no XP, but the confirmation still succeeds.
        confirm(member, perfume)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.xpAwarded").value(0))
                .andExpect(jsonPath("$.newBadges", empty()));

        mvc.perform(get("/api/v1/quests").with(member.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'DAILY_SCAN_3')].progress", contains(1)))
                .andExpect(jsonPath("$[?(@.code == 'WEEKLY_SCAN_10')].progress", contains(1)))
                .andExpect(jsonPath("$[?(@.code == 'DAILY_SCAN_1')].completedAt").isNotEmpty())
                .andExpect(jsonPath("$[?(@.code == 'DAILY_REVIEW_1')].progress", contains(0)))
                .andExpect(jsonPath("$[?(@.code == 'WEEKLY_AUTH_2')]").isEmpty());
    }

    @Test
    void thirdPerfumeOfTheDayCompletesTheDailyQuestAndTheLimitIsFive() throws Exception {
        Account member = accounts.member();
        List<Integer> xp = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            JsonNode body = JSON.readTree(confirm(member, catalog.perfume("P" + i)).andReturn().getResponse()
                    .getContentAsString());
            xp.add(body.path("xpAwarded").asInt());
            if (i == 2) {
                assertThat(body.path("completedQuests").toString()).contains("Scanează 3 parfumuri");
            }
        }
        // Quest rewards: first scan of the day +5, the 3rd +10, the 5th +20.
        assertThat(xp).containsExactly(10, 5, 15, 5, 25, 0);
        mvc.perform(get("/api/v1/auth/me").with(member.bearer())).andExpect(jsonPath("$.xpTotal").value(60));
    }

    @Test
    void anonymousScansEarnNothing() throws Exception {
        long perfume = catalog.perfume("Anonymous");
        UUID scan = scans.withResult(ScanStatus.MATCHED, null, perfume, perfume);
        mvc.perform(post("/api/v1/scans/{id}/confirm", scan).with(accounts.member().bearer()))
                .andExpect(jsonPath("$.xpAwarded").value(0))
                .andExpect(jsonPath("$.level").doesNotExist())
                .andExpect(jsonPath("$.progress").doesNotExist());
    }

    @Test
    void wardrobeXpIsEarnedOnceAndFiveOwnedPerfumesGiveTheCollectorBadge() throws Exception {
        Account member = accounts.member();
        long first = catalog.perfume("W0");
        wardrobe(member, first, "WISHLIST").andExpect(jsonPath("$.xpAwarded").value(5));
        wardrobe(member, first, "OWNED").andExpect(jsonPath("$.xpAwarded").value(0));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/api/v1/wardrobe/{id}", first).with(member.bearer()));
        wardrobe(member, first, "OWNED").andExpect(jsonPath("$.xpAwarded").value(0));

        for (int i = 1; i < 4; i++) {
            wardrobe(member, catalog.perfume("W" + i), "OWNED").andExpect(jsonPath("$.newBadges", empty()));
        }
        wardrobe(member, catalog.perfume("W4"), "OWNED")
                .andExpect(jsonPath("$.newBadges", contains("Collector")));
    }

    @Test
    void profileShowsLevelProgressStatsAndBadges() throws Exception {
        Account member = accounts.member();
        community.xp(member.id(), 120, Instant.now());
        confirm(member, catalog.perfume("Profiled"));

        mvc.perform(get("/api/v1/me/profile").with(member.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.xpTotal").value(130))
                .andExpect(jsonPath("$.level").value(5))
                .andExpect(jsonPath("$.levelXp").value(100))
                .andExpect(jsonPath("$.nextLevelXp").value(150))
                .andExpect(jsonPath("$.scansToNextLevel").value(4))
                .andExpect(jsonPath("$.nextAvatar").value("Briză marină"))
                .andExpect(jsonPath("$.stats.scansConfirmed").value(1))
                .andExpect(jsonPath("$.stats.badges").value(1))
                .andExpect(jsonPath("$.badges.length()").value(16))
                .andExpect(jsonPath("$.badges[0].code").value("FIRST_SCAN"))
                .andExpect(jsonPath("$.badges[1].awardedAt").doesNotExist());
    }

    @Test
    void weeklyLeaderboardRanksThisWeeksPointsAndShowsMyRow() throws Exception {
        Account leader = accounts.member();
        Account second = accounts.member();
        Account me = accounts.member();
        Instant now = Instant.now();
        community.xp(leader.id(), 900_000, now);
        community.xp(second.id(), 800_000, now);
        community.xp(second.id(), 5_000_000, now.minusSeconds(40L * 24 * 3600));
        community.xp(me.id(), 1, now);

        mvc.perform(get("/api/v1/leaderboard").param("period", "WEEK").with(me.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].userId").value(leader.id()))
                .andExpect(jsonPath("$.entries[0].points").value(900_000))
                .andExpect(jsonPath("$.entries[1].userId").value(second.id()))
                .andExpect(jsonPath("$.me.userId").value(me.id()))
                .andExpect(jsonPath("$.me.points").value(1))
                .andExpect(jsonPath("$.me.me").value(true));

        mvc.perform(get("/api/v1/leaderboard").param("period", "ALL"))
                .andExpect(jsonPath("$.entries[0].userId").value(second.id()))
                .andExpect(jsonPath("$.me").doesNotExist());
    }

    @Test
    void monthlyJobPromotesTheTopTenAndDemotesTheOthers() throws Exception {
        YearMonth month = YearMonth.of(2020, 1);
        Instant inMonth = month.atDay(15).atStartOfDay(ZoneId.of("Europe/Bucharest")).toInstant();
        List<Long> users = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            long id = accounts.member().id();
            community.xp(id, 1000 - i, inMonth);
            users.add(id);
        }
        Account admin = accounts.admin(ADMIN_EMAIL);
        community.xp(admin.id(), 5000, inMonth);
        long formerInfluencer = accounts.member().id();
        community.role(formerInfluencer, "INFLUENCER");

        InfluencerService.Result result = influencers.run(month);

        assertThat(result.influencers()).containsExactlyElementsOf(users.subList(0, 10));
        assertThat(role(users.get(0))).isEqualTo("INFLUENCER");
        assertThat(role(users.get(9))).isEqualTo("INFLUENCER");
        assertThat(role(users.get(10))).isEqualTo("MEMBER");
        assertThat(role(formerInfluencer)).isEqualTo("MEMBER");
        assertThat(role(admin.id())).isEqualTo("ADMIN");
    }

    @Test
    void onlyAdminsCanRunTheJobOnDemand() throws Exception {
        mvc.perform(post("/api/v1/admin/influencers/run").with(accounts.member().bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/admin/influencers/run").param("month", "2019-05")
                        .with(accounts.admin(ADMIN_EMAIL).bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2019-05"));
    }

    @Test
    void avatarsUnlockWithTheLevelAndOnlyUnlockedOnesCanBeChosen() throws Exception {
        Account member = accounts.member();
        mvc.perform(get("/api/v1/me/avatars").with(member.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.current").doesNotExist())
                .andExpect(jsonPath("$.avatars.length()").value(14))
                .andExpect(jsonPath("$.avatars[?(@.code == 'LAVENDER')].unlocked", contains(true)))
                .andExpect(jsonPath("$.avatars[?(@.code == 'ROSE')].minLevel", contains(2)))
                .andExpect(jsonPath("$.avatars[?(@.code == 'ROSE')].unlocked", contains(false)));

        avatar(member, "\"ROSE\"")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AVATAR_LOCKED"));
        avatar(member, "\"UNICORN\"").andExpect(status().isNotFound());

        avatar(member, "\"LAVENDER\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value("LAVENDER"));
        mvc.perform(get("/api/v1/auth/me").with(member.bearer())).andExpect(jsonPath("$.avatar").value("LAVENDER"));

        community.xp(member.id(), 5, Instant.now());
        avatar(member, "\"ROSE\"").andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/avatars").with(member.bearer()))
                .andExpect(jsonPath("$.level").value(2))
                .andExpect(jsonPath("$.current").value("ROSE"))
                .andExpect(jsonPath("$.avatars[?(@.code == 'ROSE')].unlocked", contains(true)));
        mvc.perform(get("/api/v1/leaderboard").param("period", "ALL").with(member.bearer()))
                .andExpect(jsonPath("$.me.avatar").value("ROSE"));

        avatar(member, "null")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").doesNotExist());
    }

    @Test
    void theScanReaching25XpGivesLevelThreeAndItsAvatar() throws Exception {
        Account member = accounts.member();
        community.xp(member.id(), 20, Instant.now());

        confirm(member, catalog.perfume("LevelUp"))
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.unlockedAvatars", contains("Floare de cireș")))
                .andExpect(jsonPath("$.progress.scansToNextLevel").value(4))
                .andExpect(jsonPath("$.progress.nextAvatar").value("Cafea"));
        confirm(member, catalog.perfume("SameLevel"))
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.unlockedAvatars", empty()));
    }

    @Test
    void questsAndProfileNeedAnAccount() throws Exception {
        mvc.perform(get("/api/v1/quests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/avatars")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/me/avatar").contentType(MediaType.APPLICATION_JSON).content("{\"code\": null}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions confirm(Account member, long perfume) throws Exception {
        UUID scan = scans.withResult(ScanStatus.MATCHED, member.id(), perfume, perfume);
        return mvc.perform(post("/api/v1/scans/{id}/confirm", scan).with(member.bearer()));
    }

    private ResultActions wardrobe(Account member, long perfume, String status) throws Exception {
        return mvc.perform(put("/api/v1/wardrobe/{id}", perfume).with(member.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    private ResultActions avatar(Account member, String codeJson) throws Exception {
        return mvc.perform(put("/api/v1/me/avatar").with(member.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"code\": " + codeJson + "}"));
    }

    private String role(long userId) {
        return jdbc.queryForObject("SELECT role FROM app_user WHERE id = ?", String.class, userId);
    }
}
