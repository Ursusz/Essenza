package ro.unibuc.essenza.gamification.controller;

import jakarta.validation.Valid;
import java.sql.Date;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ro.unibuc.essenza.auth.service.CurrentUser;
import ro.unibuc.essenza.gamification.dto.AtlasView;
import ro.unibuc.essenza.gamification.dto.GuessRequest;
import ro.unibuc.essenza.gamification.dto.GuessResult;
import ro.unibuc.essenza.gamification.dto.GuessView;
import ro.unibuc.essenza.gamification.dto.HuntView;
import ro.unibuc.essenza.gamification.dto.MatchView;
import ro.unibuc.essenza.gamification.dto.ScentProfileView;
import ro.unibuc.essenza.gamification.dto.StreakView;
import ro.unibuc.essenza.gamification.dto.TodayView;
import ro.unibuc.essenza.gamification.service.GamificationService;
import ro.unibuc.essenza.gamification.service.GuessService;
import ro.unibuc.essenza.gamification.service.HuntService;
import ro.unibuc.essenza.gamification.service.ScentService;

/** Notes atlas, scent profile and match, streak, the weekly hunt and the daily guess. */
@RestController
public class EngageController {

    private final ScentService scent;
    private final HuntService hunt;
    private final GuessService guess;
    private final GamificationService gamification;
    private final CurrentUser currentUser;
    private final JdbcTemplate jdbc;

    public EngageController(ScentService scent, HuntService hunt, GuessService guess,
                            GamificationService gamification, CurrentUser currentUser, JdbcTemplate jdbc) {
        this.scent = scent;
        this.hunt = hunt;
        this.guess = guess;
        this.gamification = gamification;
        this.currentUser = currentUser;
        this.jdbc = jdbc;
    }

    @GetMapping("/me/atlas")
    public AtlasView atlas() {
        return scent.atlas(currentUser.requireId());
    }

    @GetMapping("/me/scent-profile")
    public ScentProfileView scentProfile() {
        return scent.profile(currentUser.requireId());
    }

    @GetMapping("/me/today")
    public TodayView today() {
        long userId = currentUser.requireId();
        HuntView week = hunt.view(userId);
        Boolean played = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM guess_attempt WHERE user_id = ? AND day = ?)",
                Boolean.class, userId, Date.valueOf(gamification.today()));
        return new TodayView(StreakView.of(gamification.streak(userId)), Boolean.TRUE.equals(played), week.found(),
                week.targets().size());
    }

    @GetMapping("/perfumes/{id}/match")
    public MatchView match(@PathVariable long id) {
        long userId = currentUser.requireId();
        boolean target = hunt.targets(GamificationService.weekStart(gamification.today()))
                .contains(id);
        return new MatchView(scent.match(userId, id), target);
    }

    @GetMapping("/hunt")
    public HuntView hunt() {
        return hunt.view(currentUser.id().orElse(null));
    }

    @GetMapping("/guess")
    public GuessView guess() {
        return guess.today(currentUser.id().orElse(null));
    }

    @PostMapping("/guess")
    public GuessResult play(@Valid @RequestBody GuessRequest request) {
        return guess.play(currentUser.requireId(), request.perfumeId());
    }
}
