package ro.unibuc.essenza.gamification.controller;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.gamification.dto.LeaderboardPeriod;
import ro.unibuc.essenza.gamification.dto.LeaderboardView;
import ro.unibuc.essenza.gamification.dto.ProfileView;
import ro.unibuc.essenza.gamification.dto.QuestView;
import ro.unibuc.essenza.gamification.service.GamificationQueryService;

@RestController
public class GamificationController {

    private final GamificationQueryService queries;
    private final CurrentUser currentUser;

    public GamificationController(GamificationQueryService queries, CurrentUser currentUser) {
        this.queries = queries;
        this.currentUser = currentUser;
    }

    @GetMapping("/leaderboard")
    public LeaderboardView leaderboard(@RequestParam(defaultValue = "WEEK") LeaderboardPeriod period) {
        return queries.leaderboard(period, currentUser.id().orElse(null));
    }

    @GetMapping("/quests")
    public List<QuestView> quests() {
        return queries.quests(currentUser.requireId());
    }

    @GetMapping("/me/profile")
    public ProfileView profile() {
        return queries.profile(currentUser.requireId());
    }
}
