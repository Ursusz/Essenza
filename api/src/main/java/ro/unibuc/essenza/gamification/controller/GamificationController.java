package ro.unibuc.essenza.gamification.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.dto.UserView;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.gamification.dto.AvatarRequest;
import ro.unibuc.essenza.gamification.dto.AvatarsView;
import ro.unibuc.essenza.gamification.dto.LeaderboardPeriod;
import ro.unibuc.essenza.gamification.dto.LeaderboardView;
import ro.unibuc.essenza.gamification.dto.ProfileView;
import ro.unibuc.essenza.gamification.dto.QuestView;
import ro.unibuc.essenza.gamification.service.AvatarService;
import ro.unibuc.essenza.gamification.service.GamificationQueryService;

@RestController
public class GamificationController {

    private final GamificationQueryService queries;
    private final AvatarService avatars;
    private final CurrentUser currentUser;

    public GamificationController(GamificationQueryService queries, AvatarService avatars, CurrentUser currentUser) {
        this.queries = queries;
        this.avatars = avatars;
        this.currentUser = currentUser;
    }

    @GetMapping("/leaderboard")
    public LeaderboardView leaderboard(@RequestParam(defaultValue = "WEEK") LeaderboardPeriod period,
                                       @RequestParam(defaultValue = "ALL") String scope) {
        if ("FRIENDS".equals(scope)) {
            return queries.friendsLeaderboard(period, currentUser.requireId());
        }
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

    @GetMapping("/me/avatars")
    public AvatarsView avatars() {
        return avatars.avatars(currentUser.requireId());
    }

    @PutMapping("/me/avatar")
    public UserView chooseAvatar(@Valid @RequestBody AvatarRequest request) {
        return avatars.choose(currentUser.requireId(), request.code());
    }
}
